package com.example.ai

enum class AiProvider(
    val id: String,
    val displayName: String,
    val subtitleUz: String,
    val requiresApiKey: Boolean,
    val supportsCustomBaseUrl: Boolean,
    val defaultBaseUrl: String,
    val defaultModel: String,
    val presetModels: List<String>
) {
    COREX_KEYLESS(
        id = "COREX_KEYLESS",
        displayName = "gemini-3.5-flash-lite",
        subtitleUz = "Standart tezkor model • Firebase orqali boshqariladi",
        requiresApiKey = false,
        supportsCustomBaseUrl = false,
        defaultBaseUrl = "",
        defaultModel = "gemini-3.5-flash-lite",
        presetModels = listOf(
            "gemini-3.5-flash-lite",
            "gemini-4-hydrogen",
            "gemini-3.8-flash"
        )
    ),
    AUTO_API(
        id = "AUTO_API",
        displayName = "Avto API (URL avto-topish)",
        subtitleUz = "Faqat API kalitni kiriting — URL va model o'zi topiladi",
        requiresApiKey = true,
        supportsCustomBaseUrl = true,
        defaultBaseUrl = "",
        defaultModel = "gpt-4o-mini",
        presetModels = emptyList()
    ),
    CUSTOM_OPENAI(
        id = "CUSTOM_OPENAI",
        displayName = "Qo'lda API ulash (Manual)",
        subtitleUz = "Base URL, protokol (OpenAI/Claude/Gemini), model va kalit",
        requiresApiKey = false,
        supportsCustomBaseUrl = true,
        defaultBaseUrl = "https://api.openai.com/v1",
        defaultModel = "gpt-4o-mini",
        presetModels = listOf("gpt-4o-mini", "llama3.2", "qwen2.5:14b", "mistral")
    ),
    OPENAI(
        id = "OPENAI",
        displayName = "OpenAI",
        subtitleUz = "GPT-4o, o3-mini va boshqalar",
        requiresApiKey = true,
        supportsCustomBaseUrl = false,
        defaultBaseUrl = "https://api.openai.com/v1",
        defaultModel = "gpt-4o-mini",
        presetModels = listOf("gpt-4o-mini", "gpt-4o", "gpt-4.1", "o3-mini")
    ),
    ANTHROPIC(
        id = "ANTHROPIC",
        displayName = "Anthropic Claude",
        subtitleUz = "Claude Sonnet va Haiku modellari",
        requiresApiKey = true,
        supportsCustomBaseUrl = false,
        defaultBaseUrl = "https://api.anthropic.com/v1",
        defaultModel = "claude-sonnet-4-20250514",
        presetModels = listOf(
            "claude-sonnet-4-20250514",
            "claude-3-7-sonnet-latest",
            "claude-3-5-haiku-latest"
        )
    ),
    OPENROUTER(
        id = "OPENROUTER",
        displayName = "OpenRouter (100+ model)",
        subtitleUz = "Bitta kalit bilan barcha AI modellar",
        requiresApiKey = true,
        supportsCustomBaseUrl = false,
        defaultBaseUrl = "https://openrouter.ai/api/v1",
        defaultModel = "deepseek/deepseek-chat-v3-0324",
        presetModels = listOf(
            "deepseek/deepseek-chat-v3-0324",
            "anthropic/claude-sonnet-4",
            "openai/gpt-4o-mini",
            "qwen/qwen-2.5-72b-instruct",
            "meta-llama/llama-3.3-70b-instruct"
        )
    ),
    DEEPSEEK(
        id = "DEEPSEEK",
        displayName = "DeepSeek",
        subtitleUz = "DeepSeek V3 va R1 Reasoner",
        requiresApiKey = true,
        supportsCustomBaseUrl = false,
        defaultBaseUrl = "https://api.deepseek.com",
        defaultModel = "deepseek-chat",
        presetModels = listOf("deepseek-chat", "deepseek-reasoner")
    ),
    GROQ(
        id = "GROQ",
        displayName = "Groq (Ultra-tezkor)",
        subtitleUz = "Llama 3.3, Qwen, Mixtral yuqori tezlikda",
        requiresApiKey = true,
        supportsCustomBaseUrl = false,
        defaultBaseUrl = "https://api.groq.com/openai/v1",
        defaultModel = "llama-3.3-70b-versatile",
        presetModels = listOf(
            "llama-3.3-70b-versatile",
            "llama-3.1-8b-instant",
            "qwen-qwq-32b"
        )
    ),
    GEMINI_KEY(
        id = "GEMINI_KEY",
        displayName = "Gemini API (O'z kalitingiz)",
        subtitleUz = "Google AI Studio API kaliti orqali",
        requiresApiKey = true,
        supportsCustomBaseUrl = false,
        defaultBaseUrl = "https://generativelanguage.googleapis.com/v1beta",
        defaultModel = "gemini-2.5-flash",
        presetModels = listOf("gemini-2.5-flash", "gemini-2.5-pro")
    );

    companion object {
        fun fromId(id: String?): AiProvider =
            entries.firstOrNull { it.id == id } ?: COREX_KEYLESS
    }
}
