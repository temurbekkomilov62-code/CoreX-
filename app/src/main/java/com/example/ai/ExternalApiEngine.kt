package com.example.ai

import android.graphics.Bitmap
import android.util.Base64
import android.util.Log
import com.example.data.ChatMessageEntity
import com.example.data.MemoryFactEntity
import com.google.firebase.ai.type.FunctionCallPart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.util.concurrent.TimeUnit

private const val TAG = "ExternalApiEngine"
private const val MAX_TOOL_ROUNDS = 10

data class ConnectionTestResult(
    val success: Boolean,
    val latencyMs: Long,
    val message: String
)

class ExternalApiEngine(
    private val toolExecutor: UltronToolExecutor
) {
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()
    private val ktJson = Json { ignoreUnknownKeys = true }

    suspend fun testConnection(
        provider: AiProvider,
        modelName: String,
        apiKey: String,
        baseUrl: String,
        protocolOverride: String = ""
    ): ConnectionTestResult = withContext(Dispatchers.IO) {
        if (provider.requiresApiKey && apiKey.isBlank()) {
            return@withContext ConnectionTestResult(
                success = false,
                latencyMs = 0L,
                message = "${provider.displayName} uchun API kalit kiritilmagan."
            )
        }
        val effectiveProto = when {
            provider == AiProvider.AUTO_API || provider == AiProvider.CUSTOM_OPENAI ->
                protocolOverride.uppercase().ifBlank { "OPENAI" }
            provider == AiProvider.ANTHROPIC -> "ANTHROPIC"
            provider == AiProvider.GEMINI_KEY -> "GEMINI"
            else -> "OPENAI"
        }
        val effectiveBase = (if (provider.supportsCustomBaseUrl) baseUrl else provider.defaultBaseUrl)
            .trimEnd('/')
            .removeSuffix("/chat/completions")
            .removeSuffix("/messages")
        if (effectiveBase.isBlank() && (provider == AiProvider.AUTO_API || provider == AiProvider.CUSTOM_OPENAI)) {
            return@withContext ConnectionTestResult(
                success = false,
                latencyMs = 0L,
                message = if (provider == AiProvider.AUTO_API) {
                    "Avto API URL hali topilmagan. 'URL va modellarni avto-topish' tugmasini bosing."
                } else {
                    "Qo'lda API Base URL kiritilmagan."
                }
            )
        }
        val start = System.currentTimeMillis()
        try {
            when (effectiveProto) {
                "ANTHROPIC" -> {
                    val body = JSONObject().apply {
                        put("model", modelName)
                        put("max_tokens", 16)
                        put("messages", JSONArray().put(JSONObject().apply {
                            put("role", "user")
                            put("content", "ping")
                        }))
                    }
                    val req = Request.Builder()
                        .url("$effectiveBase/messages")
                        .post(body.toString().toRequestBody(jsonMediaType))
                        .header("x-api-key", apiKey)
                        .header("anthropic-version", "2023-06-01")
                        .build()
                    client.newCall(req).execute().use { resp ->
                        val ms = (System.currentTimeMillis() - start).coerceAtLeast(1L)
                        if (resp.isSuccessful) {
                            ConnectionTestResult(true, ms, "$modelName ulandi ($ms ms)")
                        } else {
                            ConnectionTestResult(false, ms, parseErrorMessage(resp.code, resp.body?.string().orEmpty()))
                        }
                    }
                }
                "GEMINI" -> {
                    val url = "$effectiveBase/models/$modelName?key=$apiKey"
                    val req = Request.Builder().url(url).get().build()
                    client.newCall(req).execute().use { resp ->
                        val ms = (System.currentTimeMillis() - start).coerceAtLeast(1L)
                        if (resp.isSuccessful) {
                            ConnectionTestResult(true, ms, "$modelName ulandi ($ms ms)")
                        } else {
                            ConnectionTestResult(false, ms, parseErrorMessage(resp.code, resp.body?.string().orEmpty()))
                        }
                    }
                }
                else -> {
                    val body = JSONObject().apply {
                        put("model", modelName)
                        put("max_tokens", 12)
                        put("messages", JSONArray().put(JSONObject().apply {
                            put("role", "user")
                            put("content", "Say OK")
                        }))
                    }
                    val reqBuilder = Request.Builder()
                        .url("$effectiveBase/chat/completions")
                        .post(body.toString().toRequestBody(jsonMediaType))
                    if (apiKey.isNotBlank()) {
                        reqBuilder.header("Authorization", "Bearer $apiKey")
                    }
                    client.newCall(reqBuilder.build()).execute().use { resp ->
                        val ms = (System.currentTimeMillis() - start).coerceAtLeast(1L)
                        if (resp.isSuccessful) {
                            ConnectionTestResult(true, ms, "$modelName ulandi ($ms ms)")
                        } else {
                            ConnectionTestResult(false, ms, parseErrorMessage(resp.code, resp.body?.string().orEmpty()))
                        }
                    }
                }
            }
        } catch (e: Exception) {
            val ms = (System.currentTimeMillis() - start).coerceAtLeast(1L)
            ConnectionTestResult(false, ms, e.localizedMessage ?: "Tarmoq xatosi")
        }
    }

    suspend fun discoverModels(
        provider: AiProvider,
        apiKey: String,
        baseUrl: String,
        protocolOverride: String = ""
    ): List<String> = withContext(Dispatchers.IO) {
        if (provider == AiProvider.COREX_KEYLESS) return@withContext provider.presetModels
        if (provider == AiProvider.ANTHROPIC) return@withContext provider.presetModels
        if (provider.requiresApiKey && apiKey.isBlank()) {
            throw IllegalStateException("${provider.displayName} uchun API kalit kiriting.")
        }

        if (provider == AiProvider.AUTO_API) {
            val detected = AutoApiDetector.detectAndProbe(apiKey, baseUrl)
            if (detected.discoveredModels.isNotEmpty()) return@withContext detected.discoveredModels
            throw IllegalStateException(detected.statusMessage.ifBlank { "Modellar topilmadi." })
        }

        val effectiveProto = when {
            provider == AiProvider.GEMINI_KEY -> "GEMINI"
            protocolOverride.equals("GEMINI", ignoreCase = true) -> "GEMINI"
            protocolOverride.equals("ANTHROPIC", ignoreCase = true) -> "ANTHROPIC"
            else -> "OPENAI"
        }

        if (effectiveProto == "ANTHROPIC") {
            return@withContext AiProvider.ANTHROPIC.presetModels
        }

        val cleanBase = (if (provider.supportsCustomBaseUrl && baseUrl.isNotBlank()) baseUrl else provider.defaultBaseUrl)
            .trimEnd('/')
            .removeSuffix("/chat/completions")
            .removeSuffix("/messages")

        if (effectiveProto == "GEMINI") {
            val url = "$cleanBase/models?key=$apiKey"
            val req = Request.Builder().url(url).get().build()
            client.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) throw IllegalStateException(parseErrorMessage(resp.code, raw))
                val arr = JSONObject(raw).optJSONArray("models") ?: return@withContext provider.presetModels
                return@withContext buildList {
                    for (i in 0 until arr.length()) {
                        val name = arr.getJSONObject(i).optString("name").removePrefix("models/")
                        if (name.contains("gemini", ignoreCase = true)) add(name)
                    }
                }.distinct().take(25).ifEmpty { provider.presetModels }
            }
        }

        val reqBuilder = Request.Builder().url("$cleanBase/models").get()
        if (apiKey.isNotBlank()) {
            reqBuilder.header("Authorization", "Bearer $apiKey")
        }
        client.newCall(reqBuilder.build()).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) throw IllegalStateException(parseErrorMessage(resp.code, raw))
            val data = JSONObject(raw).optJSONArray("data") ?: return@withContext provider.presetModels
            buildList {
                for (i in 0 until data.length()) {
                    val id = data.getJSONObject(i).optString("id")
                    if (id.isNotBlank()) add(id)
                }
            }.distinct().take(30).ifEmpty { provider.presetModels }
        }
    }

    suspend fun runTurn(
        provider: AiProvider,
        modelName: String,
        apiKey: String,
        baseUrl: String,
        sessionId: Long,
        systemPrompt: String,
        historyMessages: List<ChatMessageEntity>,
        memoryFacts: List<MemoryFactEntity>,
        userPrompt: String,
        attachedBitmap: Bitmap?,
        attachedFileBytes: ByteArray?,
        attachedFileName: String?,
        attachedFileMimeType: String?,
        protocolOverride: String = "",
        onToolProgress: (String) -> Unit,
        onTextDelta: (String) -> Unit
    ): AgentTurnResult = withContext(Dispatchers.IO) {
        if (provider.requiresApiKey && apiKey.isBlank()) {
            throw IllegalStateException(
                "${provider.displayName} uchun API kalit kiritilmagan. Sozlamalarda kalit kiriting yoki standart model (${AiProvider.COREX_KEYLESS.defaultModel}) ga o'ting."
            )
        }

        val fullSystemPrompt = buildSystemPrompt(systemPrompt, memoryFacts)
        val overallStart = System.currentTimeMillis()
        val effectiveProto = when {
            provider == AiProvider.AUTO_API -> protocolOverride.uppercase().ifBlank {
                AutoApiDetector.detectByPrefix(apiKey)?.protocol ?: "OPENAI"
            }
            provider == AiProvider.CUSTOM_OPENAI -> protocolOverride.uppercase().ifBlank { "OPENAI" }
            provider == AiProvider.ANTHROPIC -> "ANTHROPIC"
            provider == AiProvider.GEMINI_KEY -> "GEMINI"
            else -> "OPENAI"
        }
        val effectiveBase = when {
            provider == AiProvider.AUTO_API -> baseUrl.ifBlank {
                AutoApiDetector.detectByPrefix(apiKey)?.baseUrl ?: "https://api.openai.com/v1"
            }
            provider.supportsCustomBaseUrl -> baseUrl
            else -> provider.defaultBaseUrl
        }.trimEnd('/').removeSuffix("/chat/completions").removeSuffix("/messages")

        val result = when (effectiveProto) {
            "ANTHROPIC" -> runAnthropicTurn(
                modelName = modelName,
                apiKey = apiKey,
                baseUrl = effectiveBase,
                sessionId = sessionId,
                systemPrompt = fullSystemPrompt,
                historyMessages = historyMessages,
                userPrompt = userPrompt,
                attachedBitmap = attachedBitmap,
                attachedFileBytes = attachedFileBytes,
                attachedFileName = attachedFileName,
                attachedFileMimeType = attachedFileMimeType,
                overallStart = overallStart,
                onToolProgress = onToolProgress,
                onTextDelta = onTextDelta
            )
            "GEMINI" -> runGeminiRestTurn(
                modelName = modelName,
                apiKey = apiKey,
                baseUrl = effectiveBase,
                sessionId = sessionId,
                systemPrompt = fullSystemPrompt,
                historyMessages = historyMessages,
                userPrompt = userPrompt,
                attachedBitmap = attachedBitmap,
                attachedFileBytes = attachedFileBytes,
                attachedFileName = attachedFileName,
                attachedFileMimeType = attachedFileMimeType,
                overallStart = overallStart,
                onToolProgress = onToolProgress,
                onTextDelta = onTextDelta
            )
            else -> runOpenAiCompatibleTurn(
                provider = provider,
                modelName = modelName,
                apiKey = apiKey,
                baseUrl = effectiveBase,
                sessionId = sessionId,
                systemPrompt = fullSystemPrompt,
                historyMessages = historyMessages,
                userPrompt = userPrompt,
                attachedBitmap = attachedBitmap,
                attachedFileBytes = attachedFileBytes,
                attachedFileName = attachedFileName,
                overallStart = overallStart,
                onToolProgress = onToolProgress,
                onTextDelta = onTextDelta
            )
        }
        result
    }

    private suspend fun runOpenAiCompatibleTurn(
        provider: AiProvider,
        modelName: String,
        apiKey: String,
        baseUrl: String,
        sessionId: Long,
        systemPrompt: String,
        historyMessages: List<ChatMessageEntity>,
        userPrompt: String,
        attachedBitmap: Bitmap?,
        attachedFileBytes: ByteArray?,
        attachedFileName: String?,
        overallStart: Long,
        onToolProgress: (String) -> Unit,
        onTextDelta: (String) -> Unit
    ): AgentTurnResult {
        val cleanBase = baseUrl.trimEnd('/')
        val endpoint = if (cleanBase.endsWith("/chat/completions")) {
            cleanBase
        } else {
            "$cleanBase/chat/completions"
        }

        val messagesArray = JSONArray().apply {
            put(JSONObject().apply {
                put("role", "system")
                put("content", systemPrompt)
            })
            historyMessages.takeLast(14).forEach { msg ->
                if (msg.text.isNotBlank()) {
                    put(JSONObject().apply {
                        put("role", if (msg.role == "user") "user" else "assistant")
                        put("content", msg.text)
                    })
                }
            }
            put(buildOpenAiUserMessage(userPrompt, attachedBitmap, attachedFileBytes, attachedFileName))
        }

        val toolsArray = buildOpenAiToolsSchema()
        val toolLogs = mutableListOf<ToolStepLog>()
        var latestArtifactId: Long? = null
        var latestImagePath: String? = null
        var latestAttachmentPath: String? = null
        var latestAttachmentName: String? = null
        var latestAttachmentMimeType: String? = null
        val fullText = StringBuilder()
        var reportedPromptTokens = 0
        var reportedCompletionTokens = 0
        var includeToolsInRequest = toolsArray.length() > 0

        for (round in 0..MAX_TOOL_ROUNDS) {
            currentCoroutineContext().ensureActive()
            val bodyJson = JSONObject().apply {
                put("model", modelName)
                put("messages", messagesArray)
                put("stream", true)
                if (provider == AiProvider.OPENAI || provider == AiProvider.OPENROUTER) {
                    put("stream_options", JSONObject().put("include_usage", true))
                }
                if (includeToolsInRequest && toolsArray.length() > 0) {
                    put("tools", toolsArray)
                }
            }

            val reqBuilder = Request.Builder()
                .url(endpoint)
                .post(bodyJson.toString().toRequestBody(jsonMediaType))
                .header("Accept", "text/event-stream")

            if (apiKey.isNotBlank()) {
                reqBuilder.header("Authorization", "Bearer $apiKey")
            }
            if (provider == AiProvider.OPENROUTER) {
                reqBuilder.header("X-Title", "CoreX Android")
            }

            val toolCallsAcc = linkedMapOf<Int, MutableToolCall>()
            val roundText = StringBuilder()
            var retryWithoutTools = false

            client.newCall(reqBuilder.build()).execute().use { response ->
                if (!response.isSuccessful) {
                    val errBody = response.body?.string().orEmpty()
                    val lowerErr = errBody.lowercase()
                    if (includeToolsInRequest && round == 0 && (response.code == 400 || response.code == 422) &&
                        ("tool" in lowerErr || "function" in lowerErr)
                    ) {
                        Log.w(TAG, "Provider/model rejected tools param ($modelName); retrying without tools")
                        includeToolsInRequest = false
                        retryWithoutTools = true
                        return@use
                    }
                    throw IllegalStateException(parseErrorMessage(response.code, errBody))
                }
                val source = response.body?.source()
                    ?: throw IllegalStateException("Serverdan bo'sh javob keldi.")

                while (!source.exhausted()) {
                    currentCoroutineContext().ensureActive()
                    val line = source.readUtf8Line() ?: break
                    if (!line.startsWith("data:")) continue
                    val payload = line.removePrefix("data:").trim()
                    if (payload == "[DONE]" || payload.isBlank()) continue

                    val chunk = JSONObject(payload)
                    chunk.optJSONObject("usage")?.let { u ->
                        val p = u.optInt("prompt_tokens", 0)
                        val c = u.optInt("completion_tokens", 0)
                        if (p > 0) reportedPromptTokens += p
                        if (c > 0) reportedCompletionTokens += c
                    }
                    val choices = chunk.optJSONArray("choices") ?: continue
                    if (choices.length() == 0) continue
                    val delta = choices.getJSONObject(0).optJSONObject("delta") ?: continue

                    val contentDelta = delta.optString("content", "")
                    if (contentDelta.isNotEmpty() && contentDelta != "null") {
                        roundText.append(contentDelta)
                        fullText.append(contentDelta)
                        onTextDelta(fullText.toString())
                    }

                    val tcArray = delta.optJSONArray("tool_calls")
                    if (tcArray != null) {
                        for (i in 0 until tcArray.length()) {
                            val tc = tcArray.getJSONObject(i)
                            val idx = tc.optInt("index", i)
                            val acc = toolCallsAcc.getOrPut(idx) { MutableToolCall() }
                            val id = tc.optString("id", "")
                            if (id.isNotBlank() && id != "null") acc.id = id
                            val fn = tc.optJSONObject("function")
                            if (fn != null) {
                                val name = fn.optString("name", "")
                                if (name.isNotBlank() && name != "null") acc.name = name
                                val args = fn.optString("arguments", "")
                                if (args.isNotEmpty() && args != "null") acc.argsBuffer.append(args)
                            }
                        }
                    }
                }
            }

            if (retryWithoutTools) continue
            if (toolCallsAcc.isEmpty() || round == MAX_TOOL_ROUNDS) {
                break
            }

            val assistantMsg = JSONObject().apply {
                put("role", "assistant")
                if (roundText.isNotEmpty()) put("content", roundText.toString()) else put("content", JSONObject.NULL)
                put("tool_calls", JSONArray().apply {
                    toolCallsAcc.values.forEach { tc ->
                        put(JSONObject().apply {
                            put("id", tc.id.ifBlank { "call_${tc.name}" })
                            put("type", "function")
                            put("function", JSONObject().apply {
                                put("name", tc.name)
                                put("arguments", tc.argsBuffer.toString().ifBlank { "{}" })
                            })
                        })
                    }
                })
            }
            messagesArray.put(assistantMsg)

            for (tc in toolCallsAcc.values) {
                onToolProgress("Vosita bajarilmoqda: ${tc.name}...")
                val argsMap = parseJsonArgs(tc.argsBuffer.toString())
                val outcome = toolExecutor.execute(
                    sessionId,
                    FunctionCallPart(name = tc.name, args = argsMap)
                )
                toolLogs.add(outcome.log)
                if (outcome.createdArtifactId != null) {
                    latestArtifactId = outcome.createdArtifactId
                }
                if (outcome.generatedImagePath != null) {
                    latestImagePath = outcome.generatedImagePath
                }
                if (outcome.generatedAttachmentPath != null) {
                    latestAttachmentPath = outcome.generatedAttachmentPath
                    latestAttachmentName = outcome.generatedAttachmentName
                    latestAttachmentMimeType = outcome.generatedAttachmentMimeType
                }
                messagesArray.put(JSONObject().apply {
                    put("role", "tool")
                    put("tool_call_id", tc.id.ifBlank { "call_${tc.name}" })
                    put("content", outcome.responseJson.toString())
                })
            }
        }

        val latency = (System.currentTimeMillis() - overallStart).coerceAtLeast(1L)
        val finalOut = fullText.toString().trim()
        val estPrompt = if (reportedPromptTokens > 0) reportedPromptTokens else ((systemPrompt.length + userPrompt.length) / 4).coerceAtLeast(12)
        val estComp = if (reportedCompletionTokens > 0) reportedCompletionTokens else (finalOut.length / 4).coerceAtLeast(1)
        return AgentTurnResult(
            text = finalOut,
            trace = AgentTrace(
                modelName = "${provider.displayName}: $modelName",
                totalLatencyMs = latency,
                usedFallback = false,
                toolSteps = toolLogs,
                promptTokens = estPrompt,
                completionTokens = estComp
            ),
            createdArtifactId = latestArtifactId,
            generatedImagePath = latestImagePath,
            generatedAttachmentPath = latestAttachmentPath,
            generatedAttachmentName = latestAttachmentName,
            generatedAttachmentMimeType = latestAttachmentMimeType
        )
    }

    private suspend fun runAnthropicTurn(
        modelName: String,
        apiKey: String,
        baseUrl: String,
        sessionId: Long,
        systemPrompt: String,
        historyMessages: List<ChatMessageEntity>,
        userPrompt: String,
        attachedBitmap: Bitmap?,
        attachedFileBytes: ByteArray?,
        attachedFileName: String?,
        attachedFileMimeType: String?,
        overallStart: Long,
        onToolProgress: (String) -> Unit,
        onTextDelta: (String) -> Unit
    ): AgentTurnResult {
        val endpoint = "${baseUrl.trimEnd('/')}/messages"
        val messagesArray = JSONArray().apply {
            historyMessages.takeLast(14).forEach { msg ->
                if (msg.text.isNotBlank()) {
                    put(JSONObject().apply {
                        put("role", if (msg.role == "user") "user" else "assistant")
                        put("content", msg.text)
                    })
                }
            }
            put(
                buildAnthropicUserMessage(
                    userPrompt = userPrompt,
                    attachedBitmap = attachedBitmap,
                    attachedFileBytes = attachedFileBytes,
                    attachedFileName = attachedFileName,
                    attachedFileMimeType = attachedFileMimeType
                )
            )
        }

        val toolsArray = buildAnthropicToolsSchema()
        val toolLogs = mutableListOf<ToolStepLog>()
        var latestArtifactId: Long? = null
        var latestImagePath: String? = null
        var latestAttachmentPath: String? = null
        var latestAttachmentName: String? = null
        var latestAttachmentMimeType: String? = null
        val fullText = StringBuilder()
        var reportedPromptTokens = 0
        var reportedCompletionTokens = 0

        for (round in 0..MAX_TOOL_ROUNDS) {
            currentCoroutineContext().ensureActive()
            val bodyJson = JSONObject().apply {
                put("model", modelName)
                put("max_tokens", 4096)
                put("system", systemPrompt)
                put("messages", messagesArray)
                put("tools", toolsArray)
                put("stream", true)
            }

            val req = Request.Builder()
                .url(endpoint)
                .post(bodyJson.toString().toRequestBody(jsonMediaType))
                .header("x-api-key", apiKey)
                .header("anthropic-version", "2023-06-01")
                .header("Accept", "text/event-stream")
                .build()

            val assistantContentBlocks = mutableListOf<JSONObject>()
            val activeTools = mutableMapOf<Int, MutableToolCall>()
            val roundText = StringBuilder()

            client.newCall(req).execute().use { response ->
                if (!response.isSuccessful) {
                    val errBody = response.body?.string().orEmpty()
                    throw IllegalStateException(parseErrorMessage(response.code, errBody))
                }
                val source = response.body?.source()
                    ?: throw IllegalStateException("Anthropic serveridan bo'sh javob keldi.")

                while (!source.exhausted()) {
                    currentCoroutineContext().ensureActive()
                    val line = source.readUtf8Line() ?: break
                    if (!line.startsWith("data:")) continue
                    val payload = line.removePrefix("data:").trim()
                    if (payload.isBlank()) continue
                    val evt = JSONObject(payload)
                    when (evt.optString("type")) {
                        "message_start" -> {
                            evt.optJSONObject("message")?.optJSONObject("usage")?.let { u ->
                                reportedPromptTokens += u.optInt("input_tokens", 0)
                            }
                        }
                        "message_delta" -> {
                            evt.optJSONObject("usage")?.let { u ->
                                reportedCompletionTokens += u.optInt("output_tokens", 0)
                            }
                        }
                        "content_block_start" -> {
                            val idx = evt.optInt("index", 0)
                            val block = evt.optJSONObject("content_block") ?: continue
                            if (block.optString("type") == "tool_use") {
                                activeTools[idx] = MutableToolCall(
                                    id = block.optString("id"),
                                    name = block.optString("name")
                                )
                            }
                        }
                        "content_block_delta" -> {
                            val idx = evt.optInt("index", 0)
                            val delta = evt.optJSONObject("delta") ?: continue
                            when (delta.optString("type")) {
                                "text_delta" -> {
                                    val t = delta.optString("text", "")
                                    if (t.isNotEmpty()) {
                                        roundText.append(t)
                                        fullText.append(t)
                                        onTextDelta(fullText.toString())
                                    }
                                }
                                "input_json_delta" -> {
                                    val partial = delta.optString("partial_json", "")
                                    activeTools[idx]?.argsBuffer?.append(partial)
                                }
                            }
                        }
                    }
                }
            }

            if (activeTools.isEmpty() || round == MAX_TOOL_ROUNDS) {
                break
            }

            if (roundText.isNotEmpty()) {
                assistantContentBlocks.add(JSONObject().apply {
                    put("type", "text")
                    put("text", roundText.toString())
                })
            }

            val toolResultBlocks = JSONArray()
            for (tc in activeTools.values) {
                val rawArgs = tc.argsBuffer.toString().ifBlank { "{}" }
                val inputObj = try {
                    JSONObject(rawArgs)
                } catch (_: Exception) {
                    JSONObject()
                }
                assistantContentBlocks.add(JSONObject().apply {
                    put("type", "tool_use")
                    put("id", tc.id)
                    put("name", tc.name)
                    put("input", inputObj)
                })

                onToolProgress("Vosita bajarilmoqda: ${tc.name}...")
                val argsMap = parseJsonArgs(rawArgs)
                val outcome = toolExecutor.execute(
                    sessionId,
                    FunctionCallPart(name = tc.name, args = argsMap)
                )
                toolLogs.add(outcome.log)
                if (outcome.createdArtifactId != null) {
                    latestArtifactId = outcome.createdArtifactId
                }
                if (outcome.generatedImagePath != null) {
                    latestImagePath = outcome.generatedImagePath
                }
                if (outcome.generatedAttachmentPath != null) {
                    latestAttachmentPath = outcome.generatedAttachmentPath
                    latestAttachmentName = outcome.generatedAttachmentName
                    latestAttachmentMimeType = outcome.generatedAttachmentMimeType
                }

                toolResultBlocks.put(JSONObject().apply {
                    put("type", "tool_result")
                    put("tool_use_id", tc.id)
                    put("content", outcome.responseJson.toString())
                })
            }

            messagesArray.put(JSONObject().apply {
                put("role", "assistant")
                put("content", JSONArray(assistantContentBlocks))
            })
            messagesArray.put(JSONObject().apply {
                put("role", "user")
                put("content", toolResultBlocks)
            })
        }

        val latency = (System.currentTimeMillis() - overallStart).coerceAtLeast(1L)
        val finalOut = fullText.toString().trim()
        val estPrompt = if (reportedPromptTokens > 0) reportedPromptTokens else ((systemPrompt.length + userPrompt.length) / 4).coerceAtLeast(12)
        val estComp = if (reportedCompletionTokens > 0) reportedCompletionTokens else (finalOut.length / 4).coerceAtLeast(1)
        return AgentTurnResult(
            text = finalOut,
            trace = AgentTrace(
                modelName = "Claude: $modelName",
                totalLatencyMs = latency,
                usedFallback = false,
                toolSteps = toolLogs,
                promptTokens = estPrompt,
                completionTokens = estComp
            ),
            createdArtifactId = latestArtifactId,
            generatedImagePath = latestImagePath,
            generatedAttachmentPath = latestAttachmentPath,
            generatedAttachmentName = latestAttachmentName,
            generatedAttachmentMimeType = latestAttachmentMimeType
        )
    }

    private suspend fun runGeminiRestTurn(
        modelName: String,
        apiKey: String,
        baseUrl: String,
        sessionId: Long,
        systemPrompt: String,
        historyMessages: List<ChatMessageEntity>,
        userPrompt: String,
        attachedBitmap: Bitmap?,
        attachedFileBytes: ByteArray?,
        attachedFileName: String?,
        attachedFileMimeType: String?,
        overallStart: Long,
        onToolProgress: (String) -> Unit,
        onTextDelta: (String) -> Unit
    ): AgentTurnResult {
        val endpoint = "${baseUrl.trimEnd('/')}/models/$modelName:generateContent?key=$apiKey"
        val contents = JSONArray().apply {
            historyMessages.takeLast(14).forEach { msg ->
                if (msg.text.isNotBlank()) {
                    put(JSONObject().apply {
                        put("role", if (msg.role == "user") "user" else "model")
                        put("parts", JSONArray().put(JSONObject().put("text", msg.text)))
                    })
                }
            }
            val userParts = JSONArray().apply {
                if (attachedBitmap != null) {
                    put(JSONObject().apply {
                        put("inlineData", JSONObject().apply {
                            put("mimeType", "image/jpeg")
                            put("data", bitmapToBase64(attachedBitmap))
                        })
                    })
                }
                if (attachedFileBytes != null && attachedFileMimeType != null) {
                    if (attachedFileMimeType.contains("pdf", ignoreCase = true)) {
                        put(JSONObject().apply {
                            put("inlineData", JSONObject().apply {
                                put("mimeType", "application/pdf")
                                put("data", Base64.encodeToString(attachedFileBytes, Base64.NO_WRAP))
                            })
                        })
                    } else {
                        val fileText = attachedFileBytes.toString(Charsets.UTF_8).take(120_000)
                        put(JSONObject().put("text", "Fayl (${attachedFileName ?: "hujjat"}):\n```\n$fileText\n```"))
                    }
                }
                val promptText = when {
                    userPrompt.isNotBlank() -> userPrompt
                    attachedBitmap != null -> "Ushbu rasmni tahlil qilib ber."
                    else -> "Ushbu faylni tahlil qilib ber."
                }
                put(JSONObject().put("text", promptText))
            }
            put(JSONObject().apply {
                put("role", "user")
                put("parts", userParts)
            })
        }

        val toolsArray = JSONArray().put(
            JSONObject().put("functionDeclarations", buildGeminiRestToolDeclarations())
        )
        val toolLogs = mutableListOf<ToolStepLog>()
        var latestArtifactId: Long? = null
        var latestImagePath: String? = null
        var latestAttachmentPath: String? = null
        var latestAttachmentName: String? = null
        var latestAttachmentMimeType: String? = null
        val fullText = StringBuilder()
        var reportedPromptTokens = 0
        var reportedCompletionTokens = 0

        for (round in 0..MAX_TOOL_ROUNDS) {
            currentCoroutineContext().ensureActive()
            val bodyJson = JSONObject().apply {
                put("systemInstruction", JSONObject().put("parts", JSONArray().put(JSONObject().put("text", systemPrompt))))
                put("contents", contents)
                put("tools", toolsArray)
            }
            val req = Request.Builder()
                .url(endpoint)
                .post(bodyJson.toString().toRequestBody(jsonMediaType))
                .build()

            val respObj = client.newCall(req).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    throw IllegalStateException(parseErrorMessage(response.code, body))
                }
                JSONObject(body)
            }

            respObj.optJSONObject("usageMetadata")?.let { u ->
                reportedPromptTokens += u.optInt("promptTokenCount", 0)
                reportedCompletionTokens += u.optInt("candidatesTokenCount", 0)
            }

            val candidates = respObj.optJSONArray("candidates") ?: break
            if (candidates.length() == 0) break
            val contentObj = candidates.getJSONObject(0).optJSONObject("content") ?: break
            val parts = contentObj.optJSONArray("parts") ?: break

            val calls = mutableListOf<Pair<String, String>>()
            for (i in 0 until parts.length()) {
                val p = parts.getJSONObject(i)
                val txt = p.optString("text", "")
                if (txt.isNotEmpty() && txt != "null") {
                    fullText.append(txt)
                    onTextDelta(fullText.toString())
                }
                val fc = p.optJSONObject("functionCall")
                if (fc != null) {
                    calls.add(fc.optString("name") to (fc.optJSONObject("args")?.toString() ?: "{}"))
                }
            }

            if (calls.isEmpty() || round == MAX_TOOL_ROUNDS) {
                break
            }

            contents.put(contentObj)
            val fnParts = JSONArray()
            for ((name, rawArgs) in calls) {
                onToolProgress("Vosita bajarilmoqda: $name...")
                val outcome = toolExecutor.execute(
                    sessionId,
                    FunctionCallPart(name = name, args = parseJsonArgs(rawArgs))
                )
                toolLogs.add(outcome.log)
                if (outcome.createdArtifactId != null) {
                    latestArtifactId = outcome.createdArtifactId
                }
                if (outcome.generatedImagePath != null) {
                    latestImagePath = outcome.generatedImagePath
                }
                if (outcome.generatedAttachmentPath != null) {
                    latestAttachmentPath = outcome.generatedAttachmentPath
                    latestAttachmentName = outcome.generatedAttachmentName
                    latestAttachmentMimeType = outcome.generatedAttachmentMimeType
                }
                fnParts.put(JSONObject().apply {
                    put("functionResponse", JSONObject().apply {
                        put("name", name)
                        put("response", JSONObject(outcome.responseJson.toString()))
                    })
                })
            }
            contents.put(JSONObject().apply {
                put("role", "user")
                put("parts", fnParts)
            })
        }

        val latency = (System.currentTimeMillis() - overallStart).coerceAtLeast(1L)
        val finalOut = fullText.toString().trim()
        val estPrompt = if (reportedPromptTokens > 0) reportedPromptTokens else ((systemPrompt.length + userPrompt.length) / 4).coerceAtLeast(12)
        val estComp = if (reportedCompletionTokens > 0) reportedCompletionTokens else (finalOut.length / 4).coerceAtLeast(1)
        return AgentTurnResult(
            text = finalOut,
            trace = AgentTrace(
                modelName = "Gemini API: $modelName",
                totalLatencyMs = latency,
                usedFallback = false,
                toolSteps = toolLogs,
                promptTokens = estPrompt,
                completionTokens = estComp
            ),
            createdArtifactId = latestArtifactId,
            generatedImagePath = latestImagePath,
            generatedAttachmentPath = latestAttachmentPath,
            generatedAttachmentName = latestAttachmentName,
            generatedAttachmentMimeType = latestAttachmentMimeType
        )
    }

    private fun buildOpenAiUserMessage(
        userPrompt: String,
        attachedBitmap: Bitmap?,
        attachedFileBytes: ByteArray?,
        attachedFileName: String?
    ): JSONObject {
        val textBuffer = StringBuilder()
        if (attachedFileBytes != null) {
            val fileText = attachedFileBytes.toString(Charsets.UTF_8).take(90_000)
            textBuffer.append("Biriktirilgan fayl (${attachedFileName ?: "hujjat"}):\n```\n$fileText\n```\n\n")
        }
        textBuffer.append(
            when {
                userPrompt.isNotBlank() -> userPrompt
                attachedBitmap != null -> "Ushbu rasmni batafsil tahlil qilib, o'zbek tilida tushuntirib ber."
                else -> "Ushbu faylni tahlil qilib ber."
            }
        )

        if (attachedBitmap == null) {
            return JSONObject().apply {
                put("role", "user")
                put("content", textBuffer.toString())
            }
        }

        val contentParts = JSONArray().apply {
            put(JSONObject().apply {
                put("type", "text")
                put("text", textBuffer.toString())
            })
            put(JSONObject().apply {
                put("type", "image_url")
                put("image_url", JSONObject().apply {
                    put("url", "data:image/jpeg;base64,${bitmapToBase64(attachedBitmap)}")
                })
            })
        }
        return JSONObject().apply {
            put("role", "user")
            put("content", contentParts)
        }
    }

    private fun buildAnthropicUserMessage(
        userPrompt: String,
        attachedBitmap: Bitmap?,
        attachedFileBytes: ByteArray?,
        attachedFileName: String?,
        attachedFileMimeType: String?
    ): JSONObject {
        val blocks = JSONArray()
        if (attachedBitmap != null) {
            blocks.put(JSONObject().apply {
                put("type", "image")
                put("source", JSONObject().apply {
                    put("type", "base64")
                    put("media_type", "image/jpeg")
                    put("data", bitmapToBase64(attachedBitmap))
                })
            })
        }
        val textBuffer = StringBuilder()
        if (attachedFileBytes != null) {
            if (attachedFileMimeType?.contains("pdf", ignoreCase = true) == true) {
                blocks.put(JSONObject().apply {
                    put("type", "document")
                    put("source", JSONObject().apply {
                        put("type", "base64")
                        put("media_type", "application/pdf")
                        put("data", Base64.encodeToString(attachedFileBytes, Base64.NO_WRAP))
                    })
                })
            } else {
                val fileText = attachedFileBytes.toString(Charsets.UTF_8).take(90_000)
                textBuffer.append("Biriktirilgan fayl (${attachedFileName ?: "hujjat"}):\n```\n$fileText\n```\n\n")
            }
        }
        textBuffer.append(
            when {
                userPrompt.isNotBlank() -> userPrompt
                attachedBitmap != null -> "Ushbu rasmni tahlil qilib ber."
                else -> "Ushbu faylni tahlil qilib ber."
            }
        )
        blocks.put(JSONObject().apply {
            put("type", "text")
            put("text", textBuffer.toString())
        })

        return JSONObject().apply {
            put("role", "user")
            put("content", blocks)
        }
    }

    private fun buildOpenAiToolsSchema(): JSONArray {
        val arr = JSONArray()
        toolSchemas().forEach { spec ->
            arr.put(JSONObject().apply {
                put("type", "function")
                put("function", JSONObject().apply {
                    put("name", spec.name)
                    put("description", spec.description)
                    put("parameters", spec.parametersSchema)
                })
            })
        }
        return arr
    }

    private fun buildAnthropicToolsSchema(): JSONArray {
        val arr = JSONArray()
        toolSchemas().forEach { spec ->
            arr.put(JSONObject().apply {
                put("name", spec.name)
                put("description", spec.description)
                put("input_schema", spec.parametersSchema)
            })
        }
        return arr
    }

    private fun buildGeminiRestToolDeclarations(): JSONArray {
        val arr = JSONArray()
        toolSchemas().forEach { spec ->
            arr.put(JSONObject().apply {
                put("name", spec.name)
                put("description", spec.description)
                put("parameters", spec.parametersSchema)
            })
        }
        return arr
    }

    private data class JsonToolSpec(
        val name: String,
        val description: String,
        val parametersSchema: JSONObject
    )

    private fun toolSchemas(): List<JsonToolSpec> {
        fun objSchema(
            props: Map<String, JSONObject>,
            required: List<String> = emptyList()
        ): JSONObject = JSONObject().apply {
            put("type", "object")
            put("properties", JSONObject().apply {
                props.forEach { (k, v) -> put(k, v) }
            })
            if (required.isNotEmpty()) {
                put("required", JSONArray(required))
            }
        }

        fun str(desc: String) = JSONObject().apply { put("type", "string"); put("description", desc) }
        fun integer(desc: String) = JSONObject().apply { put("type", "integer"); put("description", desc) }
        fun bool(desc: String) = JSONObject().apply { put("type", "boolean"); put("description", desc) }
        fun enumStr(values: List<String>, desc: String) = JSONObject().apply {
            put("type", "string")
            put("enum", JSONArray(values))
            put("description", desc)
        }

        return listOf(
            JsonToolSpec("get_device_status", "Returns battery, storage, network, and local date/time.", objSchema(emptyMap())),
            JsonToolSpec("list_installed_apps", "Lists launchable installed apps on this phone.", objSchema(mapOf("filter" to str("Optional search filter")))),
            JsonToolSpec("open_installed_app", "Launches an installed app by name.", objSchema(mapOf("appName" to str("App name")), listOf("appName"))),
            JsonToolSpec(
                "set_timer_or_alarm",
                "Sets a timer or alarm on Android.",
                objSchema(
                    mapOf(
                        "kind" to enumStr(listOf("timer", "alarm"), "timer or alarm"),
                        "seconds" to integer("Duration in seconds"),
                        "hour" to integer("Alarm hour 0-23"),
                        "minute" to integer("Alarm minute 0-59"),
                        "label" to str("Short label")
                    ),
                    listOf("kind")
                )
            ),
            JsonToolSpec(
                "open_system_settings",
                "Opens a specific Android settings screen.",
                objSchema(
                    mapOf("section" to enumStr(listOf("general", "wifi", "bluetooth", "sound", "display", "battery", "location"), "Settings section")),
                    listOf("section")
                )
            ),
            JsonToolSpec("open_web_search", "Searches the web or opens a URL.", objSchema(mapOf("queryOrUrl" to str("Query or URL")), listOf("queryOrUrl"))),
            JsonToolSpec("open_maps_navigation", "Opens maps for a place or address.", objSchema(mapOf("destination" to str("Destination")), listOf("destination"))),
            JsonToolSpec("open_dialer", "Opens phone dialer with a number.", objSchema(mapOf("phoneNumber" to str("Phone number")), listOf("phoneNumber"))),
            JsonToolSpec("send_sms_draft", "Opens SMS draft.", objSchema(mapOf("phoneNumber" to str("Phone"), "message" to str("Text")), listOf("phoneNumber", "message"))),
            JsonToolSpec("send_email_draft", "Opens Email draft.", objSchema(mapOf("to" to str("Email"), "subject" to str("Subject"), "body" to str("Body")), listOf("subject", "body"))),
            JsonToolSpec("add_calendar_event", "Creates a calendar event.", objSchema(mapOf("title" to str("Title"), "description" to str("Notes"), "location" to str("Location")), listOf("title"))),
            JsonToolSpec("copy_to_clipboard", "Copies text to clipboard.", objSchema(mapOf("label" to str("Label"), "text" to str("Text")), listOf("label", "text"))),
            JsonToolSpec("share_text", "Opens Android share sheet.", objSchema(mapOf("title" to str("Title"), "text" to str("Text")), listOf("title", "text"))),
            JsonToolSpec("save_memory_fact", "Saves a fact to OpenJarvis memory.", objSchema(mapOf("category" to str("Category"), "fact" to str("Fact")), listOf("category", "fact"))),
            JsonToolSpec("recall_memory_facts", "Reads saved OpenJarvis memory facts.", objSchema(emptyMap())),
            JsonToolSpec("delete_memory_fact", "Deletes a memory fact by ID.", objSchema(mapOf("factId" to integer("Fact ID")), listOf("factId"))),
            JsonToolSpec(
                "create_artifact",
                "Creates an interactive Artifact card (code, markdown, html, checklist).",
                objSchema(
                    mapOf(
                        "title" to str("Title"),
                        "type" to enumStr(listOf("code", "markdown", "html", "checklist"), "Artifact type"),
                        "language" to str("Language"),
                        "content" to str("Full content")
                    ),
                    listOf("title", "type", "content")
                )
            ),
            JsonToolSpec("web_search", "Searches the live internet for facts, news, weather, and answers.", objSchema(mapOf("query" to str("Search query")), listOf("query"))),
            JsonToolSpec("fetch_webpage", "Fetches and reads clean text from an https:// URL.", objSchema(mapOf("url" to str("Full https:// URL")), listOf("url"))),
            JsonToolSpec(
                "create_reminder",
                "Schedules a persistent CoreX reminder notification.",
                objSchema(
                    mapOf(
                        "title" to str("Reminder title"),
                        "minutesFromNow" to integer("Minutes from now (min 1)"),
                        "notes" to str("Optional notes")
                    ),
                    listOf("title", "minutesFromNow")
                )
            ),
            JsonToolSpec("list_reminders", "Lists all saved CoreX reminders.", objSchema(emptyMap())),
            JsonToolSpec("delete_reminder", "Deletes a reminder by numeric ID.", objSchema(mapOf("reminderId" to integer("Reminder ID")), listOf("reminderId"))),
            JsonToolSpec("google_drive_list", "Lists recent files in connected Google Drive.", objSchema(mapOf("query" to str("Optional filename filter")))),
            JsonToolSpec("google_gmail_list", "Reads recent emails from connected Gmail.", objSchema(mapOf("query" to str("Optional search query")))),
            JsonToolSpec("google_gmail_send", "Sends an email via connected Gmail.", objSchema(mapOf("to" to str("Recipient email"), "subject" to str("Subject"), "body" to str("Body")), listOf("to", "subject", "body"))),
            JsonToolSpec("google_calendar_list", "Lists upcoming events in connected Google Calendar.", objSchema(emptyMap())),
            JsonToolSpec("google_calendar_create", "Creates an event in connected Google Calendar.", objSchema(mapOf("summary" to str("Title"), "description" to str("Notes"), "minutesFromNow" to integer("Minutes from now"), "durationMinutes" to integer("Duration minutes")), listOf("summary"))),
            JsonToolSpec("github_list_repos", "Lists GitHub repositories for connected account.", objSchema(emptyMap())),
            JsonToolSpec("telegram_send_message", "Sends a Telegram message via configured Bot API.", objSchema(mapOf("text" to str("Message text"), "chatId" to str("Optional chat ID")), listOf("text"))),
            JsonToolSpec("trigger_webhook", "Triggers a saved HTTPS webhook by name.", objSchema(mapOf("webhookName" to str("Webhook name"), "payloadJson" to str("Optional JSON payload")), listOf("webhookName"))),
            JsonToolSpec("instagram_get_profile", "Fetches connected Instagram profile info (username, account type, media count).", objSchema(emptyMap())),
            JsonToolSpec("instagram_list_media", "Lists recent Instagram posts and Reels with captions, likes, comments, and IDs.", objSchema(mapOf("limit" to integer("Limit 1-20")))),
            JsonToolSpec("instagram_get_insights", "Gets engagement insights (reach, likes, comments, saved, shares) for an Instagram media ID.", objSchema(mapOf("mediaId" to str("Numeric media ID")), listOf("mediaId"))),
            JsonToolSpec("instagram_publish_post", "Publishes an image post to connected Instagram using a public https:// imageUrl and caption.", objSchema(mapOf("imageUrl" to str("Public https:// image URL"), "caption" to str("Post caption")), listOf("imageUrl", "caption"))),
            JsonToolSpec("instagram_reply_comment", "Replies to a specific Instagram comment ID with message text.", objSchema(mapOf("commentId" to str("Instagram comment ID"), "message" to str("Reply text")), listOf("commentId", "message"))),
            JsonToolSpec("instagram_publish_reel", "Publishes an Instagram Reels video post using a public https:// videoUrl, caption, and optional coverUrl.", objSchema(mapOf("videoUrl" to str("Public https:// MP4 video URL"), "caption" to str("Reels caption"), "coverUrl" to str("Optional cover image URL")), listOf("videoUrl", "caption"))),
            JsonToolSpec("screen_agent_status", "Checks if SkyDive CoreX Accessibility Screen Agent is enabled and returns active foreground app.", objSchema(emptyMap())),
            JsonToolSpec(
                "screen_read_elements",
                "Reads visible UI elements ([index], labels, coordinates) on the active phone screen via SkyDive Accessibility. Set visualAnalysis=true to also inspect screenshot on Android 11+.",
                objSchema(mapOf("visualAnalysis" to bool("Capture visual screenshot"), "question" to str("Optional question about screen")))
            ),
            JsonToolSpec(
                "screen_click_element",
                "Taps an element on screen by [index], visible text/label, or (x, y) pixel coordinates.",
                objSchema(mapOf("index" to integer("Element index"), "text" to str("Visible text/label"), "x" to integer("X coordinate"), "y" to integer("Y coordinate")))
            ),
            JsonToolSpec(
                "screen_type_text",
                "Types text into an editable field on screen and optionally submits with Enter/Search.",
                objSchema(mapOf("text" to str("Text to type"), "index" to integer("Element index"), "fieldHint" to str("Input hint/label"), "submit" to bool("Press Enter/Search")), listOf("text"))
            ),
            JsonToolSpec(
                "screen_scroll",
                "Scrolls/swipes the active Android screen in the specified direction.",
                objSchema(mapOf("direction" to enumStr(listOf("down", "up", "left", "right"), "Scroll direction")), listOf("direction"))
            ),
            JsonToolSpec(
                "screen_global_action",
                "Performs system navigation: back, home, recents, notifications, quick_settings, or screenshot.",
                objSchema(mapOf("action" to enumStr(listOf("back", "home", "recents", "notifications", "quick_settings", "screenshot"), "Global action")), listOf("action"))
            ),
            JsonToolSpec(
                "screen_long_press",
                "Long-presses an element on screen by index, text, or coordinates.",
                objSchema(
                    mapOf(
                        "index" to integer("Optional element index"),
                        "text" to str("Optional text"),
                        "x" to integer("Optional X"),
                        "y" to integer("Optional Y"),
                        "durationMs" to integer("Duration in ms")
                    )
                )
            ),
            JsonToolSpec(
                "screen_swipe_coords",
                "Performs a custom swipe/drag gesture from (x1,y1) to (x2,y2).",
                objSchema(
                    mapOf(
                        "x1" to integer("Start X"),
                        "y1" to integer("Start Y"),
                        "x2" to integer("End X"),
                        "y2" to integer("End Y"),
                        "durationMs" to integer("Duration in ms")
                    ),
                    listOf("x1", "y1", "x2", "y2")
                )
            ),
            JsonToolSpec(
                "screen_wait_for_text",
                "Polls screen until text appears (up to timeoutMs).",
                objSchema(
                    mapOf("query" to str("Text to wait for"), "timeoutMs" to integer("Timeout ms")),
                    listOf("query")
                )
            ),
            JsonToolSpec(
                "screen_run_macro",
                "Runs a multi-step Ultron/SkyDive pilot sequence from JSON array of steps (click, long_press, type, scroll, wait_for, global, delay).",
                objSchema(mapOf("stepsJson" to str("JSON array of steps")), listOf("stepsJson"))
            ),
            JsonToolSpec("mcp_list_servers", "Lists saved remote OpenJarvis MCP servers.", objSchema(emptyMap())),
            JsonToolSpec(
                "mcp_list_tools",
                "Discovers tools from a saved remote MCP server via JSON-RPC tools/list.",
                objSchema(mapOf("serverName" to str("Saved MCP server name")), listOf("serverName"))
            ),
            JsonToolSpec(
                "mcp_call_tool",
                "Calls a remote tool on a saved MCP server via JSON-RPC tools/call.",
                objSchema(
                    mapOf(
                        "serverName" to str("Saved MCP server name"),
                        "toolName" to str("Remote MCP tool name"),
                        "argumentsJson" to str("JSON arguments string")
                    ),
                    listOf("serverName", "toolName")
                )
            ),
            JsonToolSpec("jarvis_trace_analytics", "Returns OpenJarvis tool telemetry analytics.", objSchema(emptyMap())),
            JsonToolSpec(
                "jarvis_optimize_spec",
                "Returns OpenJarvis spec-search optimization advice for a goal.",
                objSchema(mapOf("goal" to str("Workflow goal")), listOf("goal"))
            ),
            JsonToolSpec(
                "calculate_math",
                "Evaluates math expressions accurately in Kotlin.",
                objSchema(mapOf("expression" to str("Math expression")), listOf("expression"))
            ),
            JsonToolSpec(
                "convert_units",
                "Converts length, mass, temperature, data, time, speed, or area units.",
                objSchema(
                    mapOf(
                        "value" to str("Numeric value"),
                        "fromUnit" to str("Source unit"),
                        "toUnit" to str("Target unit")
                    ),
                    listOf("value", "fromUnit", "toUnit")
                )
            ),
            JsonToolSpec(
                "text_dev_utility",
                "Runs sha256, md5, base64_encode, base64_decode, uuid, json_format, word_count, or stats.",
                objSchema(
                    mapOf(
                        "operation" to enumStr(listOf("sha256", "md5", "base64_encode", "base64_decode", "uuid", "json_format", "word_count", "stats"), "Operation"),
                        "input" to str("Input text or data")
                    ),
                    listOf("operation", "input")
                )
            ),
            JsonToolSpec("workspace_list_files", "Lists files inside the local sandboxed agent workspace.", objSchema(mapOf("subDir" to str("Optional subdir")))),
            JsonToolSpec("workspace_read_file", "Reads a file from the local agent workspace.", objSchema(mapOf("path" to str("Relative path")), listOf("path"))),
            JsonToolSpec(
                "workspace_write_file",
                "Writes or appends a file in the local agent workspace.",
                objSchema(
                    mapOf("path" to str("Relative path"), "content" to str("Content"), "append" to bool("Append mode")),
                    listOf("path", "content")
                )
            ),
            JsonToolSpec("workspace_delete_file", "Deletes a file from the local agent workspace.", objSchema(mapOf("path" to str("Relative path")), listOf("path"))),
            JsonToolSpec("workspace_search", "Searches files in the local agent workspace.", objSchema(mapOf("query" to str("Search query")), listOf("query"))),
            JsonToolSpec(
                "http_request",
                "Runs a safe HTTP/HTTPS API request (GET/POST/PUT/PATCH/DELETE).",
                objSchema(
                    mapOf(
                        "url" to str("Full http/https URL"),
                        "method" to enumStr(listOf("GET", "POST", "PUT", "PATCH", "DELETE"), "Method"),
                        "body" to str("Optional JSON body"),
                        "headersJson" to str("Optional headers JSON")
                    ),
                    listOf("url")
                )
            ),
            JsonToolSpec("device_diagnostics", "Returns RAM, CPU cores, battery temperature, Android SDK, screen size, locale, and timezone.", objSchema(emptyMap())),
            JsonToolSpec(
                "generate_image",
                "Generates a new AI image or edits the active image using CoreX's keyless image model (works even when the external text model has no image generation).",
                objSchema(
                    mapOf(
                        "prompt" to str("Detailed visual description to generate or edit"),
                        "editLastImage" to bool("True to edit the most recent image instead of generating from scratch"),
                        "aspectRatio" to enumStr(listOf("1:1", "16:9", "9:16", "4:3", "3:4"), "Aspect ratio")
                    ),
                    listOf("prompt")
                )
            ),
            JsonToolSpec(
                "create_export_file",
                "Creates a real downloadable file (pdf, doc, html, md, txt, csv, json, xml, code) attached to the chat message.",
                objSchema(
                    mapOf(
                        "filename" to str("Filename e.g. hisobot.pdf"),
                        "format" to enumStr(listOf("pdf", "doc", "html", "md", "txt", "csv", "json", "xml", "code"), "File format"),
                        "title" to str("Document title"),
                        "content" to str("Full content text or code")
                    ),
                    listOf("filename", "format", "title", "content")
                )
            ),
            JsonToolSpec(
                "create_video",
                "Creates a real playable MP4 video (H.264 on-device, works keyless across any API provider) from scene headlines and captions.",
                objSchema(
                    mapOf(
                        "title" to str("Main video title"),
                        "scenes" to str("JSON array of {headline,caption,durationSec} or newline-separated 'Headline | Caption' lines"),
                        "orientation" to enumStr(listOf("portrait", "landscape"), "portrait or landscape"),
                        "generateAiVisuals" to bool("Try generating an AI backdrop when no photo is attached")
                    ),
                    listOf("title", "scenes")
                )
            ),
            JsonToolSpec(
                "run_terminal_command",
                "Executes a local shell command on the Android device terminal (e.g. uname -a, top -n 1, pm list packages, df).",
                objSchema(
                    mapOf("command" to str("Shell command to run")),
                    listOf("command")
                )
            )
        )
    }

    private fun parseJsonArgs(raw: String): Map<String, kotlinx.serialization.json.JsonElement> {
        return try {
            val element = ktJson.parseToJsonElement(raw.ifBlank { "{}" })
            if (element is JsonObject) element.jsonObject else emptyMap()
        } catch (e: Exception) {
            Log.w(TAG, "Failed to parse tool args: $raw", e)
            emptyMap()
        }
    }

    private fun bitmapToBase64(bitmap: Bitmap): String {
        val out = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, 85, out)
        return Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
    }

    private fun parseErrorMessage(code: Int, body: String): String {
        val extracted = try {
            val root = JSONObject(body)
            root.optJSONObject("error")?.optString("message")
                ?: root.optString("message")
        } catch (_: Exception) {
            null
        }
        return if (!extracted.isNullOrBlank()) {
            "API xatosi ($code): $extracted"
        } else {
            "API xatosi ($code): So'rov bajarilmadi."
        }
    }

    private fun buildSystemPrompt(base: String, facts: List<MemoryFactEntity>): String {
        if (facts.isEmpty()) return base
        val memorySection = facts.joinToString("\n") { "- [ID:${it.id}, ${it.category}] ${it.content}" }
        return "$base\n\nFOYDALANUVCHI HAQIDA DOIMIY XOTIRA (OpenJarvis Memory):\n$memorySection"
    }

    private data class MutableToolCall(
        var id: String = "",
        var name: String = "",
        val argsBuffer: StringBuilder = StringBuilder()
    )
}
