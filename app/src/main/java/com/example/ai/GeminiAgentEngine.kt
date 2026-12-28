package com.example.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.data.ChatMessageEntity
import com.example.data.ChatRepository
import com.example.data.MemoryFactEntity
import com.example.data.PreferencesRepository
import com.example.data.SpeedPreference
import com.example.data.UserSettings
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.FunctionCallPart
import com.google.firebase.ai.type.FunctionResponsePart
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.Tool
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout

private const val TAG = "GeminiAgentEngine"
private const val PRIMARY_MODEL = "gemini-3.5-flash-lite"
private const val DEEP_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 20_000L
private const val FALLBACK_TIMEOUT_MS = 30_000L
private const val MAX_TOOL_ROUNDS = 10

private val TOOL_TRIGGER_KEYWORDS = listOf(
    // Web / live info
    "qidir", "search", "google", "internet", "sayt", "link", "url", "http", "yangilik", "news",
    "ob-havo", "weather", "valyuta", "dollar", "kurs", "euro", "so'm", "narx", "bugun", "kecha",
    "hozir", "vaqt", "soat", "sana", "time", "date", "wiki",
    // Device / Ultron / SkyDive
    "och", "open", "ilova", "app", "ekran", "screen", "bos", "click", "scroll", "aylantir",
    "skrinshot", "screenshot", "taymer", "timer", "budilnik", "alarm", "eslatma", "remind",
    "bosib tur", "swipe", "sur", "orqaga", "home", "bosh ekran", "uyga", "kut", "qayt",
    "kalendar", "calendar", "xarita", "map", "yo'nalish", "navigat", "qo'ng'iroq", "call",
    "sms", "email", "pochta", "xabar", "sozlama", "setting", "batareya", "battery", "zaryad",
    "ram", "xotira", "storage", "diagnostik", "telefon", "nusxa", "copy", "clipboard", "ulash",
    "share", "makro", "macro", "yoz", "type", "kirit", "svet", "wifi", "bluetooth", "ovoz",
    // Memory / OpenJarvis
    "eslab qol", "unutma", "remember", "xotirang", "men haqimda", "ismim", "o'chir", "forget",
    "trace", "analitika", "statistika", "optimiz",
    // Media / Files / Workspace / Code
    "rasm", "chiz", "image", "draw", "surat", "foto", "video", "mp4", "pdf", "word", "docx",
    "fayl", "file", "hujjat", "pptx", "slayd", "taqdimot", "artefakt", "artifact", "saqla",
    "workspace", "papka", "o'qi", "yuklab", "generate", "yarat", "kod", "script", "tahrir",
    // Math / Dev / External APIs / Connectors / MCP
    "hisobla", "calc", "konvert", "convert", "base64", "sha256", "md5", "uuid", "json",
    "github", "repo", "telegram", "bot", "drive", "gmail", "sheet", "docs", "webhook",
    "instagram", "insta", "ig", "post", "reel", "reels", "story", "profil", "obunachi",
    "layk", "like", "komment", "comment", "obuna", "sahifa", "stat",
    "mcp", "server", "api", "fetch", "get ", "post ", "vosita"
)

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

data class AgentTurnResult(
    val text: String,
    val trace: AgentTrace,
    val createdArtifactId: Long?,
    val generatedImagePath: String? = null,
    val generatedAttachmentPath: String? = null,
    val generatedAttachmentName: String? = null,
    val generatedAttachmentMimeType: String? = null
)

class GeminiAgentEngine(
    private val repository: ChatRepository,
    private val toolExecutor: UltronToolExecutor,
    private val preferences: PreferencesRepository
) {
    private val externalEngine by lazy { ExternalApiEngine(toolExecutor) }

    private fun thinkingLevelFor(modelName: String): ThinkingLevel = when (modelName) {
        "gemini-3.5-flash-lite" -> ThinkingLevel.MINIMAL
        else -> ThinkingLevel.LOW
    }

    private fun shouldAttachTools(
        userPrompt: String,
        hasAttachment: Boolean,
        isVoiceTurn: Boolean
    ): Boolean {
        if (hasAttachment) return true
        val lower = userPrompt.lowercase()
        if (lower.isBlank()) return false
        if (TOOL_TRIGGER_KEYWORDS.any { it in lower }) return true
        // Explicit math expression check (e.g. "25*14", "1500/3")
        if (Regex("\\d+\\s*[+\\-*/^%]\\s*\\d+").containsMatchIn(lower)) return true
        // Longer multi-clause prompts outside voice calls may benefit from tools
        return !isVoiceTurn && userPrompt.length >= 160
    }

    private fun createModel(
        modelName: String,
        level: ThinkingLevel,
        systemPrompt: String,
        enableTools: Boolean = true
    ): GenerativeModel {
        return Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = content { text(systemPrompt) },
            tools = if (enableTools) listOf(Tool.functionDeclarations(toolExecutor.declarations)) else null
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    suspend fun testConnection(settings: UserSettings): ConnectionTestResult {
        val provider = settings.selectedProvider
        if (provider != AiProvider.COREX_KEYLESS) {
            val base = if (provider == AiProvider.AUTO_API) {
                settings.autoDetectedBaseUrl.ifBlank { settings.customBaseUrl }
            } else {
                settings.customBaseUrl
            }
            return externalEngine.testConnection(
                provider = provider,
                modelName = settings.selectedModel,
                apiKey = settings.currentApiKey(),
                baseUrl = base,
                protocolOverride = when (provider) {
                    AiProvider.AUTO_API -> settings.autoDetectedProtocol
                    AiProvider.CUSTOM_OPENAI -> settings.customProtocol
                    else -> ""
                }
            )
        }
        val modelLabel = settings.selectedModel.ifBlank { PRIMARY_MODEL }
        val start = System.currentTimeMillis()
        return try {
            val model = createModel(
                modelName = modelLabel,
                level = ThinkingLevel.MINIMAL,
                systemPrompt = "Reply with OK only.",
                enableTools = false
            )
            val resp = withTimeout(15_000L) {
                model.generateContent("ping")
            }
            val ms = (System.currentTimeMillis() - start).coerceAtLeast(1L)
            if (!resp.text.isNullOrBlank()) {
                ConnectionTestResult(true, ms, "$modelLabel ulandi ($ms ms)")
            } else {
                ConnectionTestResult(false, ms, "Model bo'sh javob qaytardi.")
            }
        } catch (e: Exception) {
            val ms = (System.currentTimeMillis() - start).coerceAtLeast(1L)
            ConnectionTestResult(false, ms, e.localizedMessage ?: "Firebase AI ulanish xatosi")
        }
    }

    suspend fun discoverModels(settings: UserSettings): List<String> {
        val base = if (settings.selectedProvider == AiProvider.AUTO_API) {
            settings.autoDetectedBaseUrl.ifBlank { settings.customBaseUrl }
        } else {
            settings.customBaseUrl
        }
        return externalEngine.discoverModels(
            provider = settings.selectedProvider,
            apiKey = settings.currentApiKey(),
            baseUrl = base,
            protocolOverride = when (settings.selectedProvider) {
                AiProvider.AUTO_API -> settings.autoDetectedProtocol
                AiProvider.CUSTOM_OPENAI -> settings.customProtocol
                else -> ""
            }
        )
    }

    suspend fun runAgentTurn(
        sessionId: Long,
        baseSystemPrompt: String,
        historyMessages: List<ChatMessageEntity>,
        memoryFacts: List<MemoryFactEntity>,
        userPrompt: String,
        attachedBitmap: Bitmap?,
        attachedFileBytes: ByteArray? = null,
        attachedFileName: String? = null,
        attachedFileMimeType: String? = null,
        attachedImagePath: String? = null,
        settings: UserSettings,
        isVoiceTurn: Boolean = false,
        onToolProgress: (String) -> Unit,
        onTextDelta: (String) -> Unit
    ): AgentTurnResult {
        toolExecutor.setActiveContextImagePath(attachedImagePath)
        if (settings.isTokenLimitReached()) {
            throw IllegalStateException(
                "Token limiti (${UserSettings.formatCompactTokens(settings.tokenLimit)}) to'ldi. Sozlamalardan limitni oshiring yoki nollang."
            )
        }

        val hasAttachment = attachedBitmap != null || attachedFileBytes != null
        val useTools = shouldAttachTools(userPrompt, hasAttachment, isVoiceTurn)
        val fastMode = isVoiceTurn || settings.speedPreference == SpeedPreference.FAST

        val langPrompt = if (!useTools && fastMode) {
            buildString {
                append("Sen CoreX — tezkor, aqlli va samimiy shaxsiy AI yordamchisan. ")
                if (isVoiceTurn) {
                    append("Jonli ovozli suhbat: 1-2 ta qisqa, tabiiy gap bilan darhol javob ber. ")
                } else {
                    append("Aniq, foydali va tez javob ber. ")
                }
                append("MULOQOT TILI: ")
                append(settings.appLanguage.promptInstruction)
            }
        } else {
            "$baseSystemPrompt\n\nMULOQOT TILI: ${settings.appLanguage.promptInstruction}"
        }

        val effectiveSystemPrompt = if (settings.teamModeEnabled && !isVoiceTurn && userPrompt.isNotBlank()) {
            val teamPlan = runTeamPlanningPasses(
                userPrompt = userPrompt,
                memoryFacts = memoryFacts,
                settings = settings,
                onToolProgress = onToolProgress
            )
            if (teamPlan.isNotBlank()) {
                onToolProgress("Jamoa [3/3 Javob]: Yakuniy javob va vositalar bajarilmoqda...")
                "$langPrompt\n\nJAMOA REJIMI (KONTEKST VA REJA):\n$teamPlan"
            } else {
                langPrompt
            }
        } else {
            langPrompt
        }

        val result = executeSingleTurn(
            sessionId = sessionId,
            baseSystemPrompt = effectiveSystemPrompt,
            historyMessages = historyMessages,
            memoryFacts = memoryFacts,
            userPrompt = userPrompt,
            attachedBitmap = attachedBitmap,
            attachedFileBytes = attachedFileBytes,
            attachedFileName = attachedFileName,
            attachedFileMimeType = attachedFileMimeType,
            settings = settings,
            useTools = useTools,
            isVoiceTurn = isVoiceTurn,
            onToolProgress = onToolProgress,
            onTextDelta = onTextDelta
        )

        preferences.recordTokenUsage(
            promptTokens = result.trace.promptTokens,
            completionTokens = result.trace.completionTokens
        )
        return result
    }

    private suspend fun runTeamPlanningPasses(
        userPrompt: String,
        memoryFacts: List<MemoryFactEntity>,
        settings: UserSettings,
        onToolProgress: (String) -> Unit
    ): String {
        return try {
            onToolProgress("Jamoa [1/3 Kontekst]: Maqsad va faktlar ajratilmoqda...")
            val memSummary = memoryFacts.take(8).joinToString("; ") { "${it.category}: ${it.content}" }
            val phasePrompt = """
                Foydalanuvchi so'rovi: "$userPrompt"
                Saqlangan xotira: ${memSummary.ifBlank { "yo'q" }}
                1) Asosiy maqsad va kontekstni 2 qatorda aniqlang.
                2) Kerakli vositalar (veb-qidiruv, eslatma, qurilma, artefakt) va 3 qadamli harakat rejasini tuzing.
                Qisqa, ichki ko'rsatma sifatida yozing.
            """.trimIndent()

            onToolProgress("Jamoa [2/3 Reja]: Harakatlar rejasi tuzilmoqda...")
            if (settings.selectedProvider == AiProvider.COREX_KEYLESS) {
                val plannerModel = createModel(
                    modelName = FALLBACK_MODEL,
                    level = ThinkingLevel.MINIMAL,
                    systemPrompt = "Sen CoreX Team Mode rejalashtiruvchi agentisan. Qisqa va aniq reja yoz.",
                    enableTools = false
                )
                val resp = withTimeout(12_000L) { plannerModel.generateContent(phasePrompt) }
                val planText = resp.text.orEmpty().trim()
                preferences.recordTokenUsage(phasePrompt.length / 4, (planText.length / 4).coerceAtLeast(1))
                planText
            } else {
                val quickRes = withTimeout(14_000L) {
                    externalEngine.runTurn(
                        provider = settings.selectedProvider,
                        modelName = settings.selectedModel,
                        apiKey = settings.currentApiKey(),
                        baseUrl = settings.customBaseUrl,
                        sessionId = -1L,
                        systemPrompt = "Sen CoreX Team Mode rejalashtiruvchi agentisan. Tool chaqirma, faqat qisqa reja yoz.",
                        historyMessages = emptyList(),
                        memoryFacts = emptyList(),
                        userPrompt = phasePrompt,
                        attachedBitmap = null,
                        attachedFileBytes = null,
                        attachedFileName = null,
                        attachedFileMimeType = null,
                        onToolProgress = {},
                        onTextDelta = {}
                    )
                }
                preferences.recordTokenUsage(quickRes.trace.promptTokens, quickRes.trace.completionTokens)
                quickRes.text
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Team planning skipped due to error", e)
            ""
        }
    }

    private suspend fun executeSingleTurn(
        sessionId: Long,
        baseSystemPrompt: String,
        historyMessages: List<ChatMessageEntity>,
        memoryFacts: List<MemoryFactEntity>,
        userPrompt: String,
        attachedBitmap: Bitmap?,
        attachedFileBytes: ByteArray?,
        attachedFileName: String?,
        attachedFileMimeType: String?,
        settings: UserSettings,
        useTools: Boolean,
        isVoiceTurn: Boolean,
        onToolProgress: (String) -> Unit,
        onTextDelta: (String) -> Unit
    ): AgentTurnResult {
        val provider = settings.selectedProvider

        if (provider != AiProvider.COREX_KEYLESS) {
            val apiKey = settings.currentApiKey()
            val canFallbackToKeyless = settings.fallbackToKeylessOnError &&
                (!provider.requiresApiKey || apiKey.isNotBlank())
            val effectiveBase = if (provider == AiProvider.AUTO_API) {
                settings.autoDetectedBaseUrl.ifBlank { settings.customBaseUrl }
            } else {
                settings.customBaseUrl
            }
            try {
                return externalEngine.runTurn(
                    provider = provider,
                    modelName = settings.selectedModel,
                    apiKey = apiKey,
                    baseUrl = effectiveBase,
                    sessionId = sessionId,
                    systemPrompt = baseSystemPrompt,
                    historyMessages = if (isVoiceTurn) historyMessages.takeLast(6) else historyMessages,
                    memoryFacts = memoryFacts,
                    userPrompt = userPrompt,
                    attachedBitmap = attachedBitmap,
                    attachedFileBytes = attachedFileBytes,
                    attachedFileName = attachedFileName,
                    attachedFileMimeType = attachedFileMimeType,
                    protocolOverride = when (provider) {
                        AiProvider.AUTO_API -> settings.autoDetectedProtocol
                        AiProvider.CUSTOM_OPENAI -> settings.customProtocol
                        else -> ""
                    },
                    onToolProgress = onToolProgress,
                    onTextDelta = onTextDelta
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (!canFallbackToKeyless) {
                    throw e
                }
                currentCoroutineContext().ensureActive()
                Log.w(TAG, "External provider ${provider.id} failed; falling back to default model", e)
                onToolProgress("${settings.selectedModel} ishlamadi, $FALLBACK_MODEL zaxira modeliga o'tilmoqda...")
                val fallbackRes = runKeylessFirebaseTurn(
                    sessionId = sessionId,
                    baseSystemPrompt = baseSystemPrompt,
                    historyMessages = historyMessages,
                    memoryFacts = memoryFacts,
                    userPrompt = userPrompt,
                    attachedBitmap = attachedBitmap,
                    attachedFileBytes = attachedFileBytes,
                    attachedFileName = attachedFileName,
                    attachedFileMimeType = attachedFileMimeType,
                    preferredModel = FALLBACK_MODEL,
                    speedPreference = SpeedPreference.FAST,
                    enableTools = useTools,
                    isVoiceTurn = isVoiceTurn,
                    onToolProgress = onToolProgress,
                    onTextDelta = onTextDelta
                )
                return fallbackRes.copy(
                    trace = fallbackRes.trace.copy(usedFallback = true)
                )
            }
        }

        return runKeylessFirebaseTurn(
            sessionId = sessionId,
            baseSystemPrompt = baseSystemPrompt,
            historyMessages = historyMessages,
            memoryFacts = memoryFacts,
            userPrompt = userPrompt,
            attachedBitmap = attachedBitmap,
            attachedFileBytes = attachedFileBytes,
            attachedFileName = attachedFileName,
            attachedFileMimeType = attachedFileMimeType,
            preferredModel = if (isVoiceTurn) FALLBACK_MODEL else settings.selectedModel,
            speedPreference = if (isVoiceTurn) SpeedPreference.FAST else settings.speedPreference,
            enableTools = useTools,
            isVoiceTurn = isVoiceTurn,
            onToolProgress = onToolProgress,
            onTextDelta = onTextDelta
        )
    }

    private suspend fun runKeylessFirebaseTurn(
        sessionId: Long,
        baseSystemPrompt: String,
        historyMessages: List<ChatMessageEntity>,
        memoryFacts: List<MemoryFactEntity>,
        userPrompt: String,
        attachedBitmap: Bitmap?,
        attachedFileBytes: ByteArray?,
        attachedFileName: String?,
        attachedFileMimeType: String?,
        preferredModel: String,
        speedPreference: SpeedPreference,
        enableTools: Boolean,
        isVoiceTurn: Boolean,
        onToolProgress: (String) -> Unit,
        onTextDelta: (String) -> Unit
    ): AgentTurnResult {
        val fullSystemPrompt = buildSystemPrompt(baseSystemPrompt, memoryFacts, includeRoutingHint = enableTools)
        val historyLimit = when {
            isVoiceTurn -> 6
            !enableTools -> 10
            else -> 14
        }
        val history = buildHistory(historyMessages, limit = historyLimit)
        val userContent = content("user") {
            if (attachedBitmap != null) {
                image(attachedBitmap)
            }
            if (attachedFileBytes != null && attachedFileMimeType != null) {
                if (attachedFileMimeType.contains("pdf", ignoreCase = true)) {
                    inlineData(attachedFileBytes, "application/pdf")
                } else {
                    val fileText = attachedFileBytes.toString(Charsets.UTF_8).take(120_000)
                    text("Biriktirilgan fayl (${attachedFileName ?: "hujjat"}):\n```\n$fileText\n```")
                }
            }
            if (userPrompt.isNotBlank()) {
                text(userPrompt)
            } else if (attachedBitmap != null) {
                text("Ushbu rasmni batafsil tahlil qilib, tushuntirib ber.")
            } else if (attachedFileBytes != null) {
                text("Ushbu biriktirilgan faylni tahlil qilib, xulosa va yordam ber.")
            }
        }

        val estimatedPromptChars = fullSystemPrompt.length + userPrompt.length +
            historyMessages.takeLast(historyLimit).sumOf { it.text.length }

        val overallStart = System.currentTimeMillis()
        val effectivePrimary = when {
            isVoiceTurn || speedPreference == SpeedPreference.FAST -> FALLBACK_MODEL
            preferredModel in AiProvider.COREX_KEYLESS.presetModels -> preferredModel
            else -> DEEP_MODEL
        }

        if (effectivePrimary == FALLBACK_MODEL) {
            val fastModel = createModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, fullSystemPrompt, enableTools = enableTools)
            return executeChatWithTools(
                sessionId = sessionId,
                model = fastModel,
                modelName = FALLBACK_MODEL,
                usedFallback = false,
                history = history,
                userContent = userContent,
                estimatedPromptTokens = (estimatedPromptChars / 4).coerceAtLeast(16),
                overallStart = overallStart,
                roundTimeoutMs = FALLBACK_TIMEOUT_MS,
                onToolProgress = onToolProgress,
                onTextDelta = onTextDelta
            )
        }

        val primaryModel = createModel(effectivePrimary, thinkingLevelFor(effectivePrimary), fullSystemPrompt, enableTools = enableTools)
        val fallbackModel = createModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, fullSystemPrompt, enableTools = enableTools)

        try {
            return executeChatWithTools(
                sessionId = sessionId,
                model = primaryModel,
                modelName = effectivePrimary,
                usedFallback = false,
                history = history,
                userContent = userContent,
                estimatedPromptTokens = (estimatedPromptChars / 4).coerceAtLeast(16),
                overallStart = overallStart,
                roundTimeoutMs = PRIMARY_TIMEOUT_MS,
                onToolProgress = onToolProgress,
                onTextDelta = onTextDelta
            )
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }

        return executeChatWithTools(
            sessionId = sessionId,
            model = fallbackModel,
            modelName = FALLBACK_MODEL,
            usedFallback = true,
            history = history,
            userContent = userContent,
            estimatedPromptTokens = (estimatedPromptChars / 4).coerceAtLeast(16),
            overallStart = overallStart,
            roundTimeoutMs = FALLBACK_TIMEOUT_MS,
            onToolProgress = onToolProgress,
            onTextDelta = onTextDelta
        )
    }

    private suspend fun executeChatWithTools(
        sessionId: Long,
        model: GenerativeModel,
        modelName: String,
        usedFallback: Boolean,
        history: List<Content>,
        userContent: Content,
        estimatedPromptTokens: Int,
        overallStart: Long,
        roundTimeoutMs: Long,
        onToolProgress: (String) -> Unit,
        onTextDelta: (String) -> Unit
    ): AgentTurnResult {
        val chat = model.startChat(history = history)
        val toolLogs = mutableListOf<ToolStepLog>()
        var latestArtifactId: Long? = null
        var latestImagePath: String? = null
        var latestAttachmentPath: String? = null
        var latestAttachmentName: String? = null
        var latestAttachmentMimeType: String? = null
        val accumulatedText = StringBuilder()

        var nextInput: Content = userContent
        for (round in 0..MAX_TOOL_ROUNDS) {
            val pendingCalls = mutableListOf<FunctionCallPart>()

            withTimeout(roundTimeoutMs) {
                chat.sendMessageStream(nextInput).collect { chunk ->
                    val calls = chunk.functionCalls
                    if (calls.isNotEmpty()) {
                        pendingCalls.addAll(calls)
                    }
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        accumulatedText.append(delta)
                        onTextDelta(accumulatedText.toString())
                    }
                }
            }

            if (pendingCalls.isEmpty() || round == MAX_TOOL_ROUNDS) {
                break
            }

            val functionResponses = mutableListOf<Pair<FunctionCallPart, ToolExecutionOutcome>>()
            for (call in pendingCalls) {
                onToolProgress("Vosita bajarilmoqda: ${call.name}...")
                val toolTimeout = if (call.name in setOf("generate_image", "create_video")) 90_000L else 35_000L
                val outcome = withTimeout(toolTimeout) {
                    toolExecutor.execute(sessionId, call)
                }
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
                functionResponses.add(call to outcome)
            }

            nextInput = content("function") {
                functionResponses.forEach { (call, outcome) ->
                    part(
                        FunctionResponsePart(
                            name = call.name,
                            response = outcome.responseJson
                        )
                    )
                }
            }
        }

        val totalLatency = (System.currentTimeMillis() - overallStart).coerceAtLeast(1L)
        val finalOut = accumulatedText.toString().trim()
        return AgentTurnResult(
            text = finalOut,
            trace = AgentTrace(
                modelName = modelName,
                totalLatencyMs = totalLatency,
                usedFallback = usedFallback,
                toolSteps = toolLogs,
                promptTokens = estimatedPromptTokens,
                completionTokens = (finalOut.length / 4).coerceAtLeast(1)
            ),
            createdArtifactId = latestArtifactId,
            generatedImagePath = latestImagePath,
            generatedAttachmentPath = latestAttachmentPath,
            generatedAttachmentName = latestAttachmentName,
            generatedAttachmentMimeType = latestAttachmentMimeType
        )
    }

    private fun buildSystemPrompt(
        baseSystemPrompt: String,
        memoryFacts: List<MemoryFactEntity>,
        includeRoutingHint: Boolean = true
    ): String {
        val parts = mutableListOf(baseSystemPrompt)
        if (memoryFacts.isNotEmpty()) {
            val maxFacts = if (includeRoutingHint) memoryFacts.size else 8
            val memorySection = memoryFacts.take(maxFacts).joinToString("\n") { "- [ID:${it.id}, ${it.category}] ${it.content}" }
            parts.add("FOYDALANUVCHI HAQIDA DOIMIY XOTIRA (OpenJarvis Memory):\n$memorySection")
        }
        if (includeRoutingHint) {
            val routingHint = toolExecutor.adaptiveRoutingHint()
            if (routingHint.isNotBlank()) {
                parts.add(routingHint)
            }
        }
        return parts.joinToString("\n\n")
    }

    private fun buildHistory(messages: List<ChatMessageEntity>, limit: Int = 14): List<Content> {
        val recent = messages.takeLast(limit)
        return recent.mapNotNull { msg ->
            if (msg.text.isBlank()) return@mapNotNull null
            content(role = if (msg.role == "user") "user" else "model") {
                text(msg.text)
            }
        }
    }
}
