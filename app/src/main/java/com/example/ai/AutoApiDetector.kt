package com.example.ai

import com.example.connectors.ConnectorClients
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class AutoDetectedApi(
    val detectedLabel: String,
    val baseUrl: String,
    val protocol: String, // "OPENAI", "GEMINI", "ANTHROPIC"
    val suggestedModel: String,
    val discoveredModels: List<String> = emptyList(),
    val verifiedLive: Boolean = false,
    val statusMessage: String = ""
)

/**
 * Automatically detects an AI provider's API Base URL, protocol, and available models
 * from the supplied API key (prefix heuristics + safe HTTPS allowlist probing).
 * Never logs or exposes API keys.
 */
object AutoApiDetector {
    private val probeClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .writeTimeout(6, TimeUnit.SECONDS)
        .build()

    private data class ProbeCandidate(
        val label: String,
        val baseUrl: String,
        val protocol: String,
        val defaultModel: String,
        val modelsPath: String = "/models"
    )

    private val openAiCompatCandidates = listOf(
        ProbeCandidate("OpenAI", "https://api.openai.com/v1", "OPENAI", "gpt-4o-mini"),
        ProbeCandidate("DeepSeek", "https://api.deepseek.com", "OPENAI", "deepseek-chat"),
        ProbeCandidate("xAI Grok", "https://api.x.ai/v1", "OPENAI", "grok-3-mini"),
        ProbeCandidate("SiliconFlow", "https://api.siliconflow.cn/v1", "OPENAI", "deepseek-ai/DeepSeek-V3"),
        ProbeCandidate("Moonshot Kimi", "https://api.moonshot.cn/v1", "OPENAI", "moonshot-v1-8k"),
        ProbeCandidate("Qwen DashScope", "https://dashscope-intl.aliyuncs.com/compatible-mode/v1", "OPENAI", "qwen-plus"),
        ProbeCandidate("Together AI", "https://api.together.xyz/v1", "OPENAI", "meta-llama/Llama-3.3-70B-Instruct-Turbo")
    )

    fun detectByPrefix(apiKey: String): AutoDetectedApi? {
        val key = apiKey.trim()
        if (key.isBlank()) return null
        return when {
            key.startsWith("AIza") -> AutoDetectedApi(
                detectedLabel = "Google Gemini API",
                baseUrl = "https://generativelanguage.googleapis.com/v1beta",
                protocol = "GEMINI",
                suggestedModel = "gemini-2.5-flash",
                statusMessage = "Gemini kaliti aniqlandi"
            )
            key.startsWith("sk-ant-") -> AutoDetectedApi(
                detectedLabel = "Anthropic Claude",
                baseUrl = "https://api.anthropic.com/v1",
                protocol = "ANTHROPIC",
                suggestedModel = "claude-sonnet-4-20250514",
                discoveredModels = listOf(
                    "claude-sonnet-4-20250514",
                    "claude-3-7-sonnet-latest",
                    "claude-3-5-haiku-latest"
                ),
                statusMessage = "Anthropic kaliti aniqlandi"
            )
            key.startsWith("sk-or-") -> AutoDetectedApi(
                detectedLabel = "OpenRouter",
                baseUrl = "https://openrouter.ai/api/v1",
                protocol = "OPENAI",
                suggestedModel = "deepseek/deepseek-chat-v3-0324",
                statusMessage = "OpenRouter kaliti aniqlandi"
            )
            key.startsWith("gsk_") -> AutoDetectedApi(
                detectedLabel = "Groq",
                baseUrl = "https://api.groq.com/openai/v1",
                protocol = "OPENAI",
                suggestedModel = "llama-3.3-70b-versatile",
                statusMessage = "Groq kaliti aniqlandi"
            )
            key.startsWith("sk-proj-") -> AutoDetectedApi(
                detectedLabel = "OpenAI",
                baseUrl = "https://api.openai.com/v1",
                protocol = "OPENAI",
                suggestedModel = "gpt-4o-mini",
                statusMessage = "OpenAI kaliti aniqlandi"
            )
            key.startsWith("xai-") -> AutoDetectedApi(
                detectedLabel = "xAI Grok",
                baseUrl = "https://api.x.ai/v1",
                protocol = "OPENAI",
                suggestedModel = "grok-3-mini",
                statusMessage = "xAI kaliti aniqlandi"
            )
            key.startsWith("pplx-") -> AutoDetectedApi(
                detectedLabel = "Perplexity",
                baseUrl = "https://api.perplexity.ai",
                protocol = "OPENAI",
                suggestedModel = "sonar",
                discoveredModels = listOf("sonar", "sonar-pro"),
                statusMessage = "Perplexity kaliti aniqlandi"
            )
            key.startsWith("hf_") -> AutoDetectedApi(
                detectedLabel = "Hugging Face",
                baseUrl = "https://router.huggingface.co/v1",
                protocol = "OPENAI",
                suggestedModel = "meta-llama/Llama-3.3-70B-Instruct",
                statusMessage = "Hugging Face kaliti aniqlandi"
            )
            else -> null
        }
    }

    suspend fun detectAndProbe(
        apiKey: String,
        hintBaseUrl: String = ""
    ): AutoDetectedApi = withContext(Dispatchers.IO) {
        val cleanKey = apiKey.trim()
        val cleanHint = hintBaseUrl.trim()
            .trimEnd('/')
            .removeSuffix("/chat/completions")
            .removeSuffix("/messages")

        // 1. If user provided a custom HTTPS hint URL, probe it first after SSRF check
        if (cleanHint.isNotBlank() && cleanHint.startsWith("https://", ignoreCase = true)) {
            val safe = ConnectorClients.validateSafeWebhookUrl(cleanHint)
            if (safe.isSuccess) {
                val models = probeOpenAiModels(safe.getOrThrow(), cleanKey)
                if (models != null) {
                    val best = pickPreferredModel(models, "auto")
                    return@withContext AutoDetectedApi(
                        detectedLabel = "Custom HTTPS API",
                        baseUrl = safe.getOrThrow(),
                        protocol = "OPENAI",
                        suggestedModel = best,
                        discoveredModels = models,
                        verifiedLive = true,
                        statusMessage = "URL tasdiqlandi (${models.size} ta model)"
                    )
                }
            }
        }

        // 2. Prefix detection + live model list fetch
        val prefixMatch = detectByPrefix(cleanKey)
        if (prefixMatch != null) {
            return@withContext when (prefixMatch.protocol) {
                "GEMINI" -> {
                    val models = probeGeminiModels(prefixMatch.baseUrl, cleanKey)
                    if (!models.isNullOrEmpty()) {
                        prefixMatch.copy(
                            suggestedModel = pickPreferredModel(models, prefixMatch.suggestedModel),
                            discoveredModels = models,
                            verifiedLive = true,
                            statusMessage = "${prefixMatch.detectedLabel} topildi (${models.size} ta model)"
                        )
                    } else {
                        prefixMatch.copy(
                            statusMessage = "${prefixMatch.detectedLabel} URL o'rnatildi (live ro'yxat olinmadi)"
                        )
                    }
                }
                "OPENAI" -> {
                    val models = probeOpenAiModels(prefixMatch.baseUrl, cleanKey)
                    if (!models.isNullOrEmpty()) {
                        prefixMatch.copy(
                            suggestedModel = pickPreferredModel(models, prefixMatch.suggestedModel),
                            discoveredModels = models,
                            verifiedLive = true,
                            statusMessage = "${prefixMatch.detectedLabel} topildi (${models.size} ta model)"
                        )
                    } else {
                        prefixMatch.copy(
                            statusMessage = "${prefixMatch.detectedLabel} URL o'rnatildi"
                        )
                    }
                }
                else -> prefixMatch.copy(
                    verifiedLive = false,
                    statusMessage = "${prefixMatch.detectedLabel} URL o'rnatildi"
                )
            }
        }

        // 3. Ambiguous key (e.g., generic sk-...): probe official HTTPS providers in parallel
        if (cleanKey.isNotBlank()) {
            val found = coroutineScope {
                openAiCompatCandidates.map { candidate ->
                    async {
                        val models = probeOpenAiModels(candidate.baseUrl, cleanKey)
                        if (!models.isNullOrEmpty()) candidate to models else null
                    }
                }.firstNotNullOfOrNull { it.await() }
            }
            if (found != null) {
                val (cand, models) = found
                return@withContext AutoDetectedApi(
                    detectedLabel = cand.label,
                    baseUrl = cand.baseUrl,
                    protocol = cand.protocol,
                    suggestedModel = pickPreferredModel(models, cand.defaultModel),
                    discoveredModels = models,
                    verifiedLive = true,
                    statusMessage = "${cand.label} avto-topildi (${models.size} ta model)"
                )
            }
        }

        // Fallback if no endpoint matched
        AutoDetectedApi(
            detectedLabel = "Aniqlanmadi",
            baseUrl = cleanHint.ifBlank { "https://api.openai.com/v1" },
            protocol = "OPENAI",
            suggestedModel = "gpt-4o-mini",
            verifiedLive = false,
            statusMessage = "Kalit bo'yicha URL topilmadi. Base URL ni qo'lda kiriting yoki kalitni tekshiring."
        )
    }

    private fun probeGeminiModels(baseUrl: String, apiKey: String): List<String>? {
        return try {
            val req = Request.Builder()
                .url("${baseUrl.trimEnd('/')}/models?key=$apiKey")
                .get()
                .build()
            probeClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return null
                val raw = resp.body?.string().orEmpty()
                val arr = JSONObject(raw).optJSONArray("models") ?: return emptyList()
                buildList {
                    for (i in 0 until arr.length()) {
                        val name = arr.getJSONObject(i).optString("name").removePrefix("models/")
                        if (name.contains("gemini", ignoreCase = true)) add(name)
                    }
                }.distinct().take(25)
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun probeOpenAiModels(baseUrl: String, apiKey: String): List<String>? {
        return try {
            val url = "${baseUrl.trimEnd('/')}/models"
            val reqBuilder = Request.Builder().url(url).get()
            if (apiKey.isNotBlank()) {
                reqBuilder.header("Authorization", "Bearer $apiKey")
            }
            probeClient.newCall(reqBuilder.build()).execute().use { resp ->
                if (!resp.isSuccessful) return null
                val raw = resp.body?.string().orEmpty()
                val data = JSONObject(raw).optJSONArray("data") ?: return emptyList()
                buildList {
                    for (i in 0 until data.length()) {
                        val id = data.getJSONObject(i).optString("id")
                        if (id.isNotBlank()) add(id)
                    }
                }.distinct().take(30)
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun pickPreferredModel(models: List<String>, fallback: String): String {
        if (models.isEmpty()) return fallback
        if (fallback in models) return fallback
        return models.firstOrNull { it.contains("flash-lite", ignoreCase = true) }
            ?: models.firstOrNull { it.contains("flash", ignoreCase = true) }
            ?: models.firstOrNull { it.contains("mini", ignoreCase = true) }
            ?: models.firstOrNull { it.contains("chat", ignoreCase = true) }
            ?: models.first()
    }
}
