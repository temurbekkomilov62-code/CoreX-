package com.example.terminal

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

object OpenCodeClient {
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()
    private val modelCache = ConcurrentHashMap<String, String>()

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(45, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            .build()
    }

    private fun normalizeBaseUrl(raw: String): String {
        return raw.trim()
            .trimEnd('/')
            .removeSuffix("/chat/completions")
            .removeSuffix("/messages")
            .removeSuffix("/models")
    }

    suspend fun sendPrompt(
        prompt: String,
        endpoint: String,
        apiKey: String,
        preferredModel: String = "",
        recentContext: List<TerminalResult> = emptyList()
    ): TerminalResult = withContext(Dispatchers.IO) {
        val start = System.currentTimeMillis()
        val cleanPrompt = prompt.trim()
        val base = normalizeBaseUrl(endpoint)
        val cleanKey = apiKey.trim()

        if (!base.startsWith("http://", ignoreCase = true) && !base.startsWith("https://", ignoreCase = true)) {
            return@withContext TerminalResult(
                command = cleanPrompt,
                exitCode = -1,
                output = "",
                errorOutput = "[OpenCode] URL http:// yoki https:// bilan boshlanishi kerak. Connectors bo'limida sozlang.",
                durationMs = (System.currentTimeMillis() - start).coerceAtLeast(1L),
                isOpenCode = true
            )
        }

        try {
            val modelId = preferredModel.trim().ifBlank {
                resolveFirstModel(base, cleanKey) ?: "gpt-4o-mini"
            }

            val messages = JSONArray().apply {
                put(
                    JSONObject().apply {
                        put("role", "system")
                        put(
                            "content",
                            "You are OpenCode inside CoreX Android Terminal. Respond concisely with practical code, commands, or debugging help in Uzbek (or the user's language)."
                        )
                    }
                )
                recentContext
                    .filter { it.isOpenCode && it.output.isNotBlank() }
                    .takeLast(4)
                    .forEach { prev ->
                        put(JSONObject().apply {
                            put("role", "user")
                            put("content", prev.command.take(500))
                        })
                        put(JSONObject().apply {
                            put("role", "assistant")
                            put("content", prev.output.take(1200))
                        })
                    }
                put(JSONObject().apply {
                    put("role", "user")
                    put("content", cleanPrompt)
                })
            }

            val bodyJson = JSONObject().apply {
                put("model", modelId)
                put("messages", messages)
                put("temperature", 0.2)
            }

            val reqBuilder = Request.Builder()
                .url("$base/chat/completions")
                .post(bodyJson.toString().toRequestBody(jsonMediaType))
                .header("Content-Type", "application/json")
            if (cleanKey.isNotBlank()) {
                reqBuilder.header("Authorization", "Bearer $cleanKey")
            }

            httpClient.newCall(reqBuilder.build()).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                val duration = (System.currentTimeMillis() - start).coerceAtLeast(1L)
                if (!resp.isSuccessful) {
                    val errDetail = try {
                        val obj = JSONObject(raw)
                        obj.optJSONObject("error")?.optString("message")?.ifBlank { raw } ?: raw
                    } catch (_: Exception) {
                        raw.ifBlank { resp.message }
                    }
                    return@withContext TerminalResult(
                        command = cleanPrompt,
                        exitCode = resp.code,
                        output = "",
                        errorOutput = "[OpenCode HTTP ${resp.code}] ${errDetail.take(600)}",
                        durationMs = duration,
                        isOpenCode = true
                    )
                }

                val parsedText = try {
                    val root = JSONObject(raw)
                    val choices = root.optJSONArray("choices")
                    val first = choices?.optJSONObject(0)
                    val content = first?.optJSONObject("message")?.optString("content")
                        ?: first?.optString("text")
                        ?: ""
                    content.trim()
                } catch (_: Exception) {
                    raw.trim()
                }

                TerminalResult(
                    command = cleanPrompt,
                    exitCode = 0,
                    output = parsedText.ifBlank { "[OpenCode] Bo'sh javob qaytdi (model: $modelId)" },
                    errorOutput = "",
                    durationMs = duration,
                    isOpenCode = true
                )
            }
        } catch (e: Exception) {
            TerminalResult(
                command = cleanPrompt,
                exitCode = -1,
                output = "",
                errorOutput = "[OpenCode xatosi] ${e.localizedMessage ?: e.javaClass.simpleName}",
                durationMs = (System.currentTimeMillis() - start).coerceAtLeast(1L),
                isOpenCode = true
            )
        }
    }

    private fun resolveFirstModel(baseUrl: String, apiKey: String): String? {
        modelCache[baseUrl]?.let { return it }
        return try {
            val reqBuilder = Request.Builder().url("$baseUrl/models").get()
            if (apiKey.isNotBlank()) {
                reqBuilder.header("Authorization", "Bearer $apiKey")
            }
            httpClient.newCall(reqBuilder.build()).execute().use { resp ->
                if (!resp.isSuccessful) return null
                val raw = resp.body?.string().orEmpty()
                val arr = JSONObject(raw).optJSONArray("data") ?: return null
                if (arr.length() == 0) return null
                val id = arr.getJSONObject(0).optString("id").trim()
                if (id.isNotBlank()) {
                    modelCache[baseUrl] = id
                    id
                } else {
                    null
                }
            }
        } catch (_: Exception) {
            null
        }
    }
}
