package com.example.connectors

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

data class InstagramProfile(
    val userId: String,
    val username: String,
    val accountType: String,
    val mediaCount: Int
)

data class InstagramMediaItem(
    val id: String,
    val mediaType: String,
    val caption: String,
    val timestamp: String,
    val likeCount: Int,
    val commentsCount: Int
)

data class InstagramComment(
    val id: String,
    val username: String,
    val text: String,
    val timestamp: String
)

/**
 * Real Instagram Graph API client (supports Instagram Login Graph API & Meta Business Graph API).
 * All image URLs published via API are SSRF-validated to public https:// addresses.
 * Never logs access tokens.
 */
object InstagramClient {
    private val http: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .build()

    suspend fun verifyAndFetchProfile(
        accessToken: String
    ): Pair<ConnectorActionResult, InstagramProfile?> = withContext(Dispatchers.IO) {
        val cleanToken = accessToken.trim()
        if (cleanToken.isBlank()) {
            return@withContext ConnectorActionResult(
                false,
                "Instagram Access Token kiritilmagan."
            ) to null
        }

        // 1. Try Instagram Graph API (graph.instagram.com/me)
        val igRes = tryFetchInstagramMe(cleanToken)
        if (igRes != null) {
            return@withContext ConnectorActionResult(
                success = true,
                summary = "Instagram ulandi: @${igRes.username}",
                details = "Turi: ${igRes.accountType} • Postlar: ${igRes.mediaCount} • ID: ${igRes.userId}"
            ) to igRes
        }

        // 2. Fallback: Try Facebook Graph API Business Account lookup
        try {
            val encodedToken = URLEncoder.encode(cleanToken, "UTF-8")
            val url = "https://graph.facebook.com/v21.0/me/accounts" +
                "?fields=id,name,instagram_business_account{id,username,media_count}&access_token=$encodedToken"
            val req = Request.Builder().url(url).get().build()
            http.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return@withContext ConnectorActionResult(
                        false,
                        "Instagram ulanish xatosi (${resp.code})",
                        extractError(raw)
                    ) to null
                }
                val data = JSONObject(raw).optJSONArray("data") ?: JSONArray()
                for (i in 0 until data.length()) {
                    val ig = data.getJSONObject(i).optJSONObject("instagram_business_account")
                    if (ig != null) {
                        val profile = InstagramProfile(
                            userId = ig.optString("id"),
                            username = ig.optString("username").ifBlank { "instagram_user" },
                            accountType = "BUSINESS",
                            mediaCount = ig.optInt("media_count", 0)
                        )
                        return@withContext ConnectorActionResult(
                            success = true,
                            summary = "Instagram Business ulandi: @${profile.username}",
                            details = "Postlar: ${profile.mediaCount} • ID: ${profile.userId}"
                        ) to profile
                    }
                }
                ConnectorActionResult(
                    false,
                    "Instagram Business akkaunt topilmadi",
                    "Token Instagram Login yoki Facebook Page'ga ulangan Professional/Business akkauntga tegishli bo'lishi kerak."
                ) to null
            }
        } catch (e: Exception) {
            ConnectorActionResult(false, "Instagram tarmoq xatosi", e.localizedMessage.orEmpty()) to null
        }
    }

    private fun tryFetchInstagramMe(accessToken: String): InstagramProfile? {
        return try {
            val encoded = URLEncoder.encode(accessToken, "UTF-8")
            val url = "https://graph.instagram.com/me?fields=id,username,account_type,media_count&access_token=$encoded"
            val req = Request.Builder().url(url).get().build()
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return null
                val obj = JSONObject(resp.body?.string().orEmpty())
                val id = obj.optString("id")
                val username = obj.optString("username")
                if (id.isBlank() && username.isBlank()) return null
                InstagramProfile(
                    userId = id,
                    username = username.ifBlank { "instagram_user" },
                    accountType = obj.optString("account_type", "PERSONAL").ifBlank { "CREATOR" },
                    mediaCount = obj.optInt("media_count", 0)
                )
            }
        } catch (_: Exception) {
            null
        }
    }

    suspend fun listRecentMedia(
        accessToken: String,
        userId: String = "",
        limit: Int = 8
    ): ConnectorActionResult = withContext(Dispatchers.IO) {
        val cleanToken = accessToken.trim()
        if (cleanToken.isBlank()) {
            return@withContext ConnectorActionResult(false, "Instagram hisobi ulanmagan")
        }
        val targetId = userId.trim().ifBlank { "me" }
        val safeLimit = limit.coerceIn(1, 20)
        val encoded = URLEncoder.encode(cleanToken, "UTF-8")
        val endpoints = listOf(
            "https://graph.instagram.com/$targetId/media?fields=id,caption,media_type,permalink,timestamp,like_count,comments_count&limit=$safeLimit&access_token=$encoded",
            "https://graph.facebook.com/v21.0/$targetId/media?fields=id,caption,media_type,permalink,timestamp,like_count,comments_count&limit=$safeLimit&access_token=$encoded"
        )
        var lastError = ""
        for (url in endpoints) {
            try {
                val req = Request.Builder().url(url).get().build()
                http.newCall(req).execute().use { resp ->
                    val raw = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) {
                        lastError = extractError(raw)
                        return@use
                    }
                    val arr = JSONObject(raw).optJSONArray("data") ?: JSONArray()
                    val items = buildList {
                        for (i in 0 until arr.length()) {
                            val m = arr.getJSONObject(i)
                            val id = m.optString("id")
                            val type = m.optString("media_type", "MEDIA")
                            val caption = m.optString("caption").replace("\n", " ").take(70)
                            val likes = if (m.has("like_count")) " ♥${m.optInt("like_count")}" else ""
                            val comments = if (m.has("comments_count")) " 💬${m.optInt("comments_count")}" else ""
                            val date = m.optString("timestamp").take(10)
                            add("[$type · $date$likes$comments] (ID:$id) ${caption.ifBlank { "(izohsiz)" }}")
                        }
                    }
                    return@withContext ConnectorActionResult(
                        success = true,
                        summary = "Instagram: ${items.size} ta post topildi",
                        details = items.joinToString("\n") { "• $it" },
                        items = items
                    )
                }
            } catch (e: Exception) {
                lastError = e.localizedMessage.orEmpty()
            }
        }
        ConnectorActionResult(false, "Instagram postlar olinmadi", lastError)
    }

    suspend fun fetchRecentMediaItems(
        accessToken: String,
        userId: String = "",
        limit: Int = 10
    ): Pair<ConnectorActionResult, List<InstagramMediaItem>> = withContext(Dispatchers.IO) {
        val cleanToken = accessToken.trim()
        if (cleanToken.isBlank()) {
            return@withContext ConnectorActionResult(false, "Instagram hisobi ulanmagan") to emptyList()
        }
        val targetId = userId.trim().ifBlank { "me" }
        val safeLimit = limit.coerceIn(1, 20)
        val encoded = URLEncoder.encode(cleanToken, "UTF-8")
        val endpoints = listOf(
            "https://graph.instagram.com/$targetId/media?fields=id,caption,media_type,timestamp,like_count,comments_count&limit=$safeLimit&access_token=$encoded",
            "https://graph.facebook.com/v21.0/$targetId/media?fields=id,caption,media_type,timestamp,like_count,comments_count&limit=$safeLimit&access_token=$encoded"
        )
        var lastError = ""
        for (url in endpoints) {
            try {
                val req = Request.Builder().url(url).get().build()
                http.newCall(req).execute().use { resp ->
                    val raw = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) {
                        lastError = extractError(raw)
                        return@use
                    }
                    val arr = JSONObject(raw).optJSONArray("data") ?: JSONArray()
                    val list = buildList {
                        for (i in 0 until arr.length()) {
                            val m = arr.getJSONObject(i)
                            val id = m.optString("id")
                            if (id.isBlank()) continue
                            add(
                                InstagramMediaItem(
                                    id = id,
                                    mediaType = m.optString("media_type", "MEDIA"),
                                    caption = m.optString("caption").replace("\n", " ").take(90),
                                    timestamp = m.optString("timestamp").take(10),
                                    likeCount = m.optInt("like_count", 0),
                                    commentsCount = m.optInt("comments_count", 0)
                                )
                            )
                        }
                    }
                    return@withContext ConnectorActionResult(
                        success = true,
                        summary = "${list.size} ta post yuklandi",
                        details = "Kommentlarni ko'rish uchun postni tanlang"
                    ) to list
                }
            } catch (e: Exception) {
                lastError = e.localizedMessage.orEmpty()
            }
        }
        ConnectorActionResult(false, "Instagram postlar yuklanmadi", lastError) to emptyList()
    }

    suspend fun listMediaComments(
        accessToken: String,
        mediaId: String,
        limit: Int = 25
    ): Pair<ConnectorActionResult, List<InstagramComment>> = withContext(Dispatchers.IO) {
        val cleanToken = accessToken.trim()
        val cleanId = mediaId.trim()
        if (cleanToken.isBlank() || cleanId.isBlank()) {
            return@withContext ConnectorActionResult(false, "Token yoki Media ID kiritilmagan") to emptyList()
        }
        if (!cleanId.all { it.isDigit() || it == '_' }) {
            return@withContext ConnectorActionResult(false, "Media ID noto'g'ri formatda") to emptyList()
        }
        val safeLimit = limit.coerceIn(1, 50)
        val encoded = URLEncoder.encode(cleanToken, "UTF-8")
        val endpoints = listOf(
            "https://graph.instagram.com/$cleanId/comments?fields=id,text,username,timestamp&limit=$safeLimit&access_token=$encoded",
            "https://graph.facebook.com/v21.0/$cleanId/comments?fields=id,text,username,timestamp&limit=$safeLimit&access_token=$encoded"
        )
        var lastError = ""
        for (url in endpoints) {
            try {
                val req = Request.Builder().url(url).get().build()
                http.newCall(req).execute().use { resp ->
                    val raw = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) {
                        lastError = extractError(raw)
                        return@use
                    }
                    val arr = JSONObject(raw).optJSONArray("data") ?: JSONArray()
                    val comments = buildList {
                        for (i in 0 until arr.length()) {
                            val c = arr.getJSONObject(i)
                            val id = c.optString("id")
                            if (id.isBlank()) continue
                            add(
                                InstagramComment(
                                    id = id,
                                    username = c.optString("username").ifBlank { "foydalanuvchi" },
                                    text = c.optString("text"),
                                    timestamp = c.optString("timestamp").take(16).replace("T", " ")
                                )
                            )
                        }
                    }
                    return@withContext ConnectorActionResult(
                        success = true,
                        summary = "${comments.size} ta komment topildi",
                        details = if (comments.isEmpty()) "Bu postda hozircha komment yo'q" else "Javob yozish uchun kommentni tanlang"
                    ) to comments
                }
            } catch (e: Exception) {
                lastError = e.localizedMessage.orEmpty()
            }
        }
        ConnectorActionResult(false, "Kommentlar olinmadi", lastError) to emptyList()
    }

    suspend fun getMediaInsights(
        accessToken: String,
        mediaId: String
    ): ConnectorActionResult = withContext(Dispatchers.IO) {
        val cleanToken = accessToken.trim()
        val cleanId = mediaId.trim()
        if (cleanToken.isBlank() || cleanId.isBlank()) {
            return@withContext ConnectorActionResult(false, "Instagram token yoki Media ID kiritilmagan")
        }
        if (!cleanId.all { it.isDigit() || it == '_' }) {
            return@withContext ConnectorActionResult(false, "Media ID noto'g'ri formatda")
        }
        val encoded = URLEncoder.encode(cleanToken, "UTF-8")
        val url = "https://graph.instagram.com/$cleanId/insights" +
            "?metric=reach,likes,comments,saved,shares&access_token=$encoded"
        try {
            val req = Request.Builder().url(url).get().build()
            http.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return@withContext ConnectorActionResult(
                        false,
                        "Instagram statistika xatosi (${resp.code})",
                        extractError(raw)
                    )
                }
                val arr = JSONObject(raw).optJSONArray("data") ?: JSONArray()
                val items = buildList {
                    for (i in 0 until arr.length()) {
                        val metric = arr.getJSONObject(i)
                        val name = metric.optString("name")
                        val valObj = metric.optJSONArray("values")?.optJSONObject(0)
                        val value = valObj?.optInt("value", 0) ?: 0
                        add("$name: $value")
                    }
                }
                ConnectorActionResult(
                    success = true,
                    summary = "Instagram statistika ($cleanId)",
                    details = items.joinToString("\n") { "• $it" },
                    items = items
                )
            }
        } catch (e: Exception) {
            ConnectorActionResult(false, "Instagram statistika xatosi", e.localizedMessage.orEmpty())
        }
    }

    suspend fun publishImagePost(
        accessToken: String,
        userId: String,
        imageUrl: String,
        caption: String
    ): ConnectorActionResult = withContext(Dispatchers.IO) {
        val cleanToken = accessToken.trim()
        val cleanUserId = userId.trim()
        if (cleanToken.isBlank() || cleanUserId.isBlank()) {
            return@withContext ConnectorActionResult(
                false,
                "Instagram post joylash uchun avval Connectors bo'limida Instagram akkauntni ulang."
            )
        }
        val safeUrl = ConnectorClients.validateSafeWebhookUrl(imageUrl)
        if (safeUrl.isFailure) {
            return@withContext ConnectorActionResult(
                false,
                "Rasm URL noto'g'ri: ${safeUrl.exceptionOrNull()?.message}"
            )
        }
        try {
            // Step 1: Create media container
            val createBody = FormBody.Builder()
                .add("image_url", safeUrl.getOrThrow())
                .add("caption", caption.take(2200))
                .add("access_token", cleanToken)
                .build()
            val createReq = Request.Builder()
                .url("https://graph.instagram.com/$cleanUserId/media")
                .post(createBody)
                .build()
            val creationId = http.newCall(createReq).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return@withContext ConnectorActionResult(
                        false,
                        "Instagram konteyner yaratilmadi (${resp.code})",
                        extractError(raw)
                    )
                }
                JSONObject(raw).optString("id")
            }
            if (creationId.isBlank()) {
                return@withContext ConnectorActionResult(false, "Instagram konteyner ID olinmadi")
            }

            // Step 2: Publish container
            val publishBody = FormBody.Builder()
                .add("creation_id", creationId)
                .add("access_token", cleanToken)
                .build()
            val publishReq = Request.Builder()
                .url("https://graph.instagram.com/$cleanUserId/media_publish")
                .post(publishBody)
                .build()
            http.newCall(publishReq).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return@withContext ConnectorActionResult(
                        false,
                        "Instagram post chop etilmadi (${resp.code})",
                        extractError(raw)
                    )
                }
                val mediaId = JSONObject(raw).optString("id")
                ConnectorActionResult(
                    success = true,
                    summary = "Instagram post chop etildi! (ID: $mediaId)",
                    details = caption.take(120)
                )
            }
        } catch (e: Exception) {
            ConnectorActionResult(false, "Instagram joylash xatosi", e.localizedMessage.orEmpty())
        }
    }

    suspend fun replyToComment(
        accessToken: String,
        commentId: String,
        message: String
    ): ConnectorActionResult = withContext(Dispatchers.IO) {
        val cleanToken = accessToken.trim()
        val cleanId = commentId.trim()
        val cleanMsg = message.trim()
        if (cleanToken.isBlank() || cleanId.isBlank() || cleanMsg.isBlank()) {
            return@withContext ConnectorActionResult(false, "Token, komment ID va xabar kiritilishi shart.")
        }
        try {
            val body = FormBody.Builder()
                .add("message", cleanMsg.take(1000))
                .add("access_token", cleanToken)
                .build()
            val req = Request.Builder()
                .url("https://graph.instagram.com/$cleanId/replies")
                .post(body)
                .build()
            http.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return@withContext ConnectorActionResult(
                        false,
                        "Kommentga javob yozib bo'lmadi (${resp.code})",
                        extractError(raw)
                    )
                }
                val replyId = JSONObject(raw).optString("id")
                ConnectorActionResult(
                    success = true,
                    summary = "Kommentga javob yozildi! (ID: $replyId)",
                    details = cleanMsg.take(100)
                )
            }
        } catch (e: Exception) {
            ConnectorActionResult(false, "Kommentga javob xatosi", e.localizedMessage.orEmpty())
        }
    }

    suspend fun publishReelPost(
        accessToken: String,
        userId: String,
        videoUrl: String,
        caption: String,
        coverUrl: String = ""
    ): ConnectorActionResult = withContext(Dispatchers.IO) {
        val cleanToken = accessToken.trim()
        val cleanUserId = userId.trim()
        if (cleanToken.isBlank() || cleanUserId.isBlank()) {
            return@withContext ConnectorActionResult(false, "Instagram akkaunt ulanmagan.")
        }
        val safeVid = ConnectorClients.validateSafeWebhookUrl(videoUrl)
        if (safeVid.isFailure) {
            return@withContext ConnectorActionResult(false, "Reels video URL noto'g'ri: ${safeVid.exceptionOrNull()?.message}")
        }
        try {
            val formBuilder = FormBody.Builder()
                .add("media_type", "REELS")
                .add("video_url", safeVid.getOrThrow())
                .add("caption", caption.take(2200))
                .add("access_token", cleanToken)
            if (coverUrl.isNotBlank()) {
                val safeCover = ConnectorClients.validateSafeWebhookUrl(coverUrl)
                if (safeCover.isSuccess) {
                    formBuilder.add("cover_url", safeCover.getOrThrow())
                }
            }
            val createReq = Request.Builder()
                .url("https://graph.instagram.com/$cleanUserId/media")
                .post(formBuilder.build())
                .build()
            val creationId = http.newCall(createReq).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return@withContext ConnectorActionResult(
                        false,
                        "Reels konteyner yaratilmadi (${resp.code})",
                        extractError(raw)
                    )
                }
                JSONObject(raw).optString("id")
            }
            if (creationId.isBlank()) {
                return@withContext ConnectorActionResult(false, "Reels konteyner ID olinmadi")
            }

            val publishBody = FormBody.Builder()
                .add("creation_id", creationId)
                .add("access_token", cleanToken)
                .build()
            val publishReq = Request.Builder()
                .url("https://graph.instagram.com/$cleanUserId/media_publish")
                .post(publishBody)
                .build()
            http.newCall(publishReq).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return@withContext ConnectorActionResult(
                        false,
                        "Reels chop etilmadi (${resp.code})",
                        extractError(raw)
                    )
                }
                val mediaId = JSONObject(raw).optString("id")
                ConnectorActionResult(
                    success = true,
                    summary = "Instagram Reels muvaffaqiyatli yuklandi! (ID: $mediaId)",
                    details = caption.take(120)
                )
            }
        } catch (e: Exception) {
            ConnectorActionResult(false, "Reels yuklash xatosi", e.localizedMessage.orEmpty())
        }
    }

    private fun extractError(raw: String): String {
        return try {
            JSONObject(raw).optJSONObject("error")?.optString("message").orEmpty().ifBlank { raw.take(180) }
        } catch (_: Exception) {
            raw.take(180)
        }
    }
}
