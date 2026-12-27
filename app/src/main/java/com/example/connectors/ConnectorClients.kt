package com.example.connectors

import android.util.Base64
import com.example.data.WebhookConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.net.InetAddress
import java.net.URI
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit

data class ConnectorActionResult(
    val success: Boolean,
    val summary: String,
    val details: String = "",
    val items: List<String> = emptyList()
)

object ConnectorClients {
    private val http: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .build()

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    // region Google Workspace
    suspend fun fetchGoogleProfileEmail(accessToken: String): String = withContext(Dispatchers.IO) {
        if (accessToken.isBlank()) return@withContext ""
        return@withContext try {
            val req = Request.Builder()
                .url("https://gmail.googleapis.com/gmail/v1/users/me/profile")
                .header("Authorization", "Bearer $accessToken")
                .get()
                .build()
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use ""
                val json = JSONObject(resp.body?.string().orEmpty())
                json.optString("emailAddress")
            }
        } catch (_: Exception) {
            ""
        }
    }

    suspend fun listDriveFiles(
        accessToken: String,
        query: String = ""
    ): ConnectorActionResult = withContext(Dispatchers.IO) {
        if (accessToken.isBlank()) {
            return@withContext ConnectorActionResult(false, "Google hisob ulanmagan")
        }
        try {
            val safeQ = query.trim().replace("'", "")
            val qParam = if (safeQ.isNotBlank()) {
                val filter = URLEncoder.encode("trashed = false and name contains '$safeQ'", "UTF-8")
                "&q=$filter"
            } else {
                "&q=" + URLEncoder.encode("trashed = false", "UTF-8")
            }
            val url = "https://www.googleapis.com/drive/v3/files?pageSize=12&orderBy=modifiedTime%20desc" +
                "&fields=files(id,name,mimeType,modifiedTime,webViewLink)$qParam"
            val req = Request.Builder()
                .url(url)
                .header("Authorization", "Bearer $accessToken")
                .get()
                .build()
            http.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return@withContext ConnectorActionResult(false, "Drive xatosi (${resp.code})", extractGoogleError(body))
                }
                val files = JSONObject(body).optJSONArray("files") ?: JSONArray()
                val items = buildList {
                    for (i in 0 until files.length()) {
                        val f = files.getJSONObject(i)
                        val name = f.optString("name")
                        val mime = f.optString("mimeType").substringAfterLast(".")
                        val modified = f.optString("modifiedTime").take(10)
                        add("$name ($mime, $modified)")
                    }
                }
                ConnectorActionResult(
                    success = true,
                    summary = "Drive: ${items.size} ta fayl topildi",
                    details = items.joinToString("\n") { "• $it" },
                    items = items
                )
            }
        } catch (e: Exception) {
            ConnectorActionResult(false, "Drive tarmoq xatosi", e.localizedMessage.orEmpty())
        }
    }

    suspend fun listGmailMessages(
        accessToken: String,
        query: String = ""
    ): ConnectorActionResult = withContext(Dispatchers.IO) {
        if (accessToken.isBlank()) {
            return@withContext ConnectorActionResult(false, "Google hisob ulanmagan")
        }
        try {
            val qPart = if (query.isNotBlank()) "&q=${URLEncoder.encode(query.trim(), "UTF-8")}" else ""
            val listReq = Request.Builder()
                .url("https://gmail.googleapis.com/gmail/v1/users/me/messages?maxResults=6$qPart")
                .header("Authorization", "Bearer $accessToken")
                .get()
                .build()
            val messageIds = http.newCall(listReq).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return@withContext ConnectorActionResult(false, "Gmail xatosi (${resp.code})", extractGoogleError(body))
                }
                val msgs = JSONObject(body).optJSONArray("messages") ?: JSONArray()
                List(msgs.length()) { idx -> msgs.getJSONObject(idx).optString("id") }.filter { it.isNotBlank() }
            }

            val summaries = mutableListOf<String>()
            for (id in messageIds.take(5)) {
                val msgReq = Request.Builder()
                    .url("https://gmail.googleapis.com/gmail/v1/users/me/messages/$id?format=metadata&metadataHeaders=Subject&metadataHeaders=From&metadataHeaders=Date")
                    .header("Authorization", "Bearer $accessToken")
                    .get()
                    .build()
                http.newCall(msgReq).execute().use { mResp ->
                    if (!mResp.isSuccessful) return@use
                    val obj = JSONObject(mResp.body?.string().orEmpty())
                    val headers = obj.optJSONObject("payload")?.optJSONArray("headers") ?: JSONArray()
                    var from = ""
                    var subject = "(Mavzusiz)"
                    for (h in 0 until headers.length()) {
                        val hd = headers.getJSONObject(h)
                        when (hd.optString("name")) {
                            "From" -> from = hd.optString("value").substringBefore("<").trim().ifBlank { hd.optString("value") }
                            "Subject" -> subject = hd.optString("value").ifBlank { "(Mavzusiz)" }
                        }
                    }
                    val snippet = obj.optString("snippet").take(90)
                    summaries.add("$from — $subject: $snippet")
                }
            }
            ConnectorActionResult(
                success = true,
                summary = "Gmail: ${summaries.size} ta xat o'qildi",
                details = summaries.joinToString("\n") { "• $it" },
                items = summaries
            )
        } catch (e: Exception) {
            ConnectorActionResult(false, "Gmail tarmoq xatosi", e.localizedMessage.orEmpty())
        }
    }

    suspend fun sendGmailMessage(
        accessToken: String,
        to: String,
        subject: String,
        bodyText: String
    ): ConnectorActionResult = withContext(Dispatchers.IO) {
        if (accessToken.isBlank()) {
            return@withContext ConnectorActionResult(false, "Google hisob ulanmagan")
        }
        val cleanTo = to.replace("\r", "").replace("\n", "").trim()
        val cleanSubject = subject.replace("\r", "").replace("\n", "").trim()
        if (cleanTo.isBlank() || !cleanTo.contains("@")) {
            return@withContext ConnectorActionResult(false, "Qabul qiluvchi email noto'g'ri")
        }
        try {
            val mime = buildString {
                append("To: ").append(cleanTo).append("\r\n")
                append("Subject: ").append(cleanSubject).append("\r\n")
                append("Content-Type: text/plain; charset=\"UTF-8\"\r\n\r\n")
                append(bodyText)
            }
            val encoded = Base64.encodeToString(
                mime.toByteArray(Charsets.UTF_8),
                Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING
            )
            val payload = JSONObject().put("raw", encoded).toString()
            val req = Request.Builder()
                .url("https://gmail.googleapis.com/gmail/v1/users/me/messages/send")
                .header("Authorization", "Bearer $accessToken")
                .post(payload.toRequestBody(jsonMediaType))
                .build()
            http.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return@withContext ConnectorActionResult(false, "Email yuborilmadi (${resp.code})", extractGoogleError(raw))
                }
                ConnectorActionResult(true, "Email yuborildi: $cleanTo", cleanSubject)
            }
        } catch (e: Exception) {
            ConnectorActionResult(false, "Gmail yuborish xatosi", e.localizedMessage.orEmpty())
        }
    }

    suspend fun listCalendarEvents(
        accessToken: String,
        maxResults: Int = 10
    ): ConnectorActionResult = withContext(Dispatchers.IO) {
        if (accessToken.isBlank()) {
            return@withContext ConnectorActionResult(false, "Google hisob ulanmagan")
        }
        try {
            val isoFormat = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            }
            val nowIso = URLEncoder.encode(isoFormat.format(Date()), "UTF-8")
            val url = "https://www.googleapis.com/calendar/v3/calendars/primary/events" +
                "?maxResults=$maxResults&singleEvents=true&orderBy=startTime&timeMin=$nowIso"
            val req = Request.Builder()
                .url(url)
                .header("Authorization", "Bearer $accessToken")
                .get()
                .build()
            http.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return@withContext ConnectorActionResult(false, "Calendar xatosi (${resp.code})", extractGoogleError(body))
                }
                val arr = JSONObject(body).optJSONArray("items") ?: JSONArray()
                val items = buildList {
                    for (i in 0 until arr.length()) {
                        val ev = arr.getJSONObject(i)
                        val title = ev.optString("summary").ifBlank { "(Nomsiz tadbir)" }
                        val startObj = ev.optJSONObject("start")
                        val startTime = startObj?.optString("dateTime")?.take(16)?.replace("T", " ")
                            ?: startObj?.optString("date").orEmpty()
                        add("$startTime — $title")
                    }
                }
                ConnectorActionResult(
                    success = true,
                    summary = "Calendar: ${items.size} ta yaqin tadbir",
                    details = items.joinToString("\n") { "• $it" },
                    items = items
                )
            }
        } catch (e: Exception) {
            ConnectorActionResult(false, "Calendar tarmoq xatosi", e.localizedMessage.orEmpty())
        }
    }

    suspend fun createCalendarEvent(
        accessToken: String,
        summary: String,
        description: String = "",
        minutesFromNow: Int = 60,
        durationMinutes: Int = 60
    ): ConnectorActionResult = withContext(Dispatchers.IO) {
        if (accessToken.isBlank()) {
            return@withContext ConnectorActionResult(false, "Google hisob ulanmagan")
        }
        try {
            val isoFormat = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            }
            val startMs = System.currentTimeMillis() + minutesFromNow.coerceAtLeast(1) * 60_000L
            val endMs = startMs + durationMinutes.coerceAtLeast(15) * 60_000L
            val bodyJson = JSONObject().apply {
                put("summary", summary)
                if (description.isNotBlank()) put("description", description)
                put("start", JSONObject().put("dateTime", isoFormat.format(Date(startMs))))
                put("end", JSONObject().put("dateTime", isoFormat.format(Date(endMs))))
            }
            val req = Request.Builder()
                .url("https://www.googleapis.com/calendar/v3/calendars/primary/events")
                .header("Authorization", "Bearer $accessToken")
                .post(bodyJson.toString().toRequestBody(jsonMediaType))
                .build()
            http.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return@withContext ConnectorActionResult(false, "Tadbir yaratilmadi (${resp.code})", extractGoogleError(raw))
                }
                val link = JSONObject(raw).optString("htmlLink")
                ConnectorActionResult(true, "Calendar tadbir qo'shildi: $summary", link)
            }
        } catch (e: Exception) {
            ConnectorActionResult(false, "Calendar yaratish xatosi", e.localizedMessage.orEmpty())
        }
    }
    // endregion

    // region GitHub
    suspend fun listGitHubRepositories(
        token: String,
        username: String
    ): ConnectorActionResult = withContext(Dispatchers.IO) {
        val cleanToken = token.trim()
        val cleanUser = username.trim()
        if (cleanToken.isBlank() && cleanUser.isBlank()) {
            return@withContext ConnectorActionResult(false, "GitHub Token yoki Username kiriting")
        }
        try {
            val url = if (cleanToken.isNotBlank()) {
                "https://api.github.com/user/repos?sort=updated&per_page=15"
            } else {
                "https://api.github.com/users/${URLEncoder.encode(cleanUser, "UTF-8")}/repos?sort=updated&per_page=15"
            }
            val reqBuilder = Request.Builder()
                .url(url)
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "CoreX-Android")
                .get()
            if (cleanToken.isNotBlank()) {
                reqBuilder.header("Authorization", "Bearer $cleanToken")
            }
            http.newCall(reqBuilder.build()).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    val msg = try { JSONObject(body).optString("message") } catch (_: Exception) { body }
                    return@withContext ConnectorActionResult(false, "GitHub xatosi (${resp.code})", msg)
                }
                val arr = JSONArray(body)
                val items = buildList {
                    for (i in 0 until arr.length()) {
                        val r = arr.getJSONObject(i)
                        val name = r.optString("full_name")
                        val lang = r.optString("language", "Code").ifBlank { "Code" }
                        val stars = r.optInt("stargazers_count", 0)
                        val vis = if (r.optBoolean("private", false)) "Private" else "Public"
                        add("$name ($lang · ★$stars · $vis)")
                    }
                }
                ConnectorActionResult(
                    success = true,
                    summary = "GitHub: ${items.size} ta repozitoriy",
                    details = items.joinToString("\n") { "• $it" },
                    items = items
                )
            }
        } catch (e: Exception) {
            ConnectorActionResult(false, "GitHub tarmoq xatosi", e.localizedMessage.orEmpty())
        }
    }

    suspend fun readGitHubFile(
        token: String,
        owner: String,
        repo: String,
        path: String
    ): ConnectorActionResult = withContext(Dispatchers.IO) {
        try {
            val cleanPath = path.trimStart('/')
            val url = "https://api.github.com/repos/${owner.trim()}/${repo.trim()}/contents/$cleanPath"
            val reqBuilder = Request.Builder()
                .url(url)
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "CoreX-Android")
                .get()
            if (token.isNotBlank()) {
                reqBuilder.header("Authorization", "Bearer ${token.trim()}")
            }
            http.newCall(reqBuilder.build()).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return@withContext ConnectorActionResult(false, "Fayl o'qilmadi (${resp.code})", raw.take(200))
                }
                val obj = JSONObject(raw)
                val contentB64 = obj.optString("content").replace("\n", "")
                val decoded = if (contentB64.isNotBlank()) {
                    String(Base64.decode(contentB64, Base64.DEFAULT), Charsets.UTF_8).take(12_000)
                } else {
                    raw.take(4000)
                }
                ConnectorActionResult(
                    success = true,
                    summary = "GitHub fayl: $owner/$repo/$cleanPath",
                    details = decoded
                )
            }
        } catch (e: Exception) {
            ConnectorActionResult(false, "GitHub fayl xatosi", e.localizedMessage.orEmpty())
        }
    }
    // endregion

    // region Telegram Bot API
    suspend fun verifyTelegramBot(botToken: String): ConnectorActionResult = withContext(Dispatchers.IO) {
        val clean = botToken.trim()
        if (clean.isBlank()) return@withContext ConnectorActionResult(false, "Telegram Bot token kiritilmagan")
        try {
            val req = Request.Builder()
                .url("https://api.telegram.org/bot$clean/getMe")
                .get()
                .build()
            http.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return@withContext ConnectorActionResult(false, "Telegram Bot xatosi (${resp.code})", body.take(180))
                }
                val result = JSONObject(body).optJSONObject("result")
                val username = result?.optString("username").orEmpty()
                val firstName = result?.optString("first_name").orEmpty()
                ConnectorActionResult(true, "Bot ulandi: $firstName (@$username)")
            }
        } catch (e: Exception) {
            ConnectorActionResult(false, "Telegram tarmoq xatosi", e.localizedMessage.orEmpty())
        }
    }

    suspend fun sendTelegramMessage(
        botToken: String,
        chatId: String,
        text: String
    ): ConnectorActionResult = withContext(Dispatchers.IO) {
        val cleanToken = botToken.trim()
        val cleanChatId = chatId.trim()
        if (cleanToken.isBlank() || cleanChatId.isBlank()) {
            return@withContext ConnectorActionResult(false, "Bot Token va Chat ID kiritilishi kerak")
        }
        try {
            val body = JSONObject().apply {
                put("chat_id", cleanChatId)
                put("text", text)
            }.toString()
            val req = Request.Builder()
                .url("https://api.telegram.org/bot$cleanToken/sendMessage")
                .post(body.toRequestBody(jsonMediaType))
                .build()
            http.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    val desc = try { JSONObject(raw).optString("description") } catch (_: Exception) { raw }
                    return@withContext ConnectorActionResult(false, "Telegram yuborilmadi (${resp.code})", desc)
                }
                ConnectorActionResult(true, "Telegram xabar yuborildi ($cleanChatId)")
            }
        } catch (e: Exception) {
            ConnectorActionResult(false, "Telegram yuborish xatosi", e.localizedMessage.orEmpty())
        }
    }
    // endregion

    // region Webhooks (SSRF-safe)
    fun validateSafeWebhookUrl(rawUrl: String): Result<String> {
        val trimmed = rawUrl.trim()
        if (!trimmed.startsWith("https://", ignoreCase = true)) {
            return Result.failure(IllegalArgumentException("Faqat xavfsiz https:// manzillariga ruxsat beriladi."))
        }
        return try {
            val uri = URI(trimmed)
            val host = uri.host?.lowercase(Locale.US)
                ?: return Result.failure(IllegalArgumentException("Webhook host topilmadi."))
            if (host == "localhost" || host.endsWith(".local") || host.endsWith(".internal")) {
                return Result.failure(IllegalArgumentException("Mahalliy tarmoq manzillariga ruxsat berilmaydi."))
            }
            val addresses = InetAddress.getAllByName(host)
            for (addr in addresses) {
                if (addr.isLoopbackAddress ||
                    addr.isSiteLocalAddress ||
                    addr.isLinkLocalAddress ||
                    addr.isAnyLocalAddress ||
                    addr.isMulticastAddress ||
                    isPrivateOrMetadataIpv4(addr.hostAddress.orEmpty())
                ) {
                    return Result.failure(IllegalArgumentException("Ichki tarmoq IP manzillari bloklangan."))
                }
            }
            Result.success(trimmed)
        } catch (e: Exception) {
            Result.failure(IllegalArgumentException("Noto'g'ri Webhook URL: ${e.localizedMessage ?: "tekshiring"}"))
        }
    }

    private fun isPrivateOrMetadataIpv4(ip: String): Boolean {
        val parts = ip.split(".")
        if (parts.size != 4) return false
        val a = parts[0].toIntOrNull() ?: return false
        val b = parts[1].toIntOrNull() ?: return false
        return when {
            a == 10 -> true
            a == 127 -> true
            a == 0 -> true
            a == 169 && b == 254 -> true
            a == 172 && b in 16..31 -> true
            a == 192 && b == 168 -> true
            a == 100 && b in 64..127 -> true
            else -> false
        }
    }

    suspend fun triggerWebhook(
        webhook: WebhookConfig,
        payloadJson: String = "{}"
    ): ConnectorActionResult = withContext(Dispatchers.IO) {
        val valid = validateSafeWebhookUrl(webhook.url)
        if (valid.isFailure) {
            return@withContext ConnectorActionResult(
                false,
                "Xavfsizlik tekshiruvi: ${valid.exceptionOrNull()?.message}"
            )
        }
        val safeUrl = valid.getOrThrow()
        try {
            val method = webhook.method.uppercase(Locale.US)
            val reqBuilder = Request.Builder().url(safeUrl)
            if (method == "GET") {
                reqBuilder.get()
            } else {
                reqBuilder.method(method, payloadJson.ifBlank { "{}" }.toRequestBody(jsonMediaType))
            }
            http.newCall(reqBuilder.build()).execute().use { resp ->
                val raw = resp.body?.string().orEmpty().take(400)
                if (!resp.isSuccessful) {
                    return@withContext ConnectorActionResult(false, "Webhook xatosi (${resp.code})", raw)
                }
                ConnectorActionResult(true, "Webhook bajarildi: ${webhook.name} (${resp.code})", raw)
            }
        } catch (e: Exception) {
            ConnectorActionResult(false, "Webhook tarmoq xatosi", e.localizedMessage.orEmpty())
        }
    }
    // endregion

    private fun extractGoogleError(raw: String): String {
        return try {
            JSONObject(raw).optJSONObject("error")?.optString("message").orEmpty().ifBlank { raw.take(180) }
        } catch (_: Exception) {
            raw.take(180)
        }
    }
}
