package com.example.ai

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.Locale
import java.util.concurrent.TimeUnit

data class HttpToolResult(
    val success: Boolean,
    val statusCode: Int = 0,
    val body: String = "",
    val summary: String = ""
)

/**
 * Safe HTTP/REST client tool for developer API queries and OpenJarvis-style integrations.
 */
object HttpToolClient {

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .followRedirects(true)
            .build()
    }

    suspend fun execute(
        url: String,
        method: String = "GET",
        body: String = "",
        headersJson: String = ""
    ): HttpToolResult = withContext(Dispatchers.IO) {
        val cleanUrl = url.trim()
        if (!cleanUrl.startsWith("https://", ignoreCase = true) &&
            !cleanUrl.startsWith("http://", ignoreCase = true)
        ) {
            return@withContext HttpToolResult(
                success = false,
                summary = "Faqat http:// yoki https:// URL ga ruxsat beriladi."
            )
        }

        val upperMethod = method.trim().uppercase(Locale.US).ifBlank { "GET" }
        if (upperMethod !in setOf("GET", "POST", "PUT", "DELETE", "PATCH")) {
            return@withContext HttpToolResult(
                success = false,
                summary = "Qo'llab-quvvatlanmaydigan HTTP metod: $upperMethod"
            )
        }

        try {
            val reqBuilder = Request.Builder().url(cleanUrl)
            if (headersJson.isNotBlank()) {
                runCatching {
                    val obj = JSONObject(headersJson)
                    val keys = obj.keys()
                    while (keys.hasNext()) {
                        val k = keys.next()
                        reqBuilder.addHeader(k, obj.optString(k))
                    }
                }
            }

            val mediaType = "application/json; charset=utf-8".toMediaType()
            when (upperMethod) {
                "GET" -> reqBuilder.get()
                "DELETE" -> {
                    if (body.isNotBlank()) reqBuilder.delete(body.toRequestBody(mediaType))
                    else reqBuilder.delete()
                }
                else -> reqBuilder.method(upperMethod, body.toRequestBody(mediaType))
            }

            client.newCall(reqBuilder.build()).execute().use { resp ->
                val rawBody = resp.body?.string().orEmpty().take(5000)
                val ok = resp.isSuccessful
                HttpToolResult(
                    success = ok,
                    statusCode = resp.code,
                    body = rawBody,
                    summary = "HTTP $upperMethod -> ${resp.code} (${rawBody.length} belgi)"
                )
            }
        } catch (e: Exception) {
            HttpToolResult(
                success = false,
                summary = "HTTP xatosi: ${e.localizedMessage ?: "So'rov bajarilmadi"}"
            )
        }
    }
}
