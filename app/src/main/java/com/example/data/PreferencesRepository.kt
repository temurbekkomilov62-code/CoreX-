package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ai.AiProvider
import com.example.mcp.McpServerConfig
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

private val Context.dataStore by preferencesDataStore(name = "ziyo_settings")

val DEFAULT_BLOCKED_APP_KEYWORDS = listOf(
    "click", "payme", "uzum", "apelsin", "anorbank",
    "tbc", "kapitalbank", "ipak", "hamkor", "nbu",
    "agrobank", "xazna", "humo", "uzcard", "asaka",
    "sqb", "orient", "tenge", "alif", "zood",
    "paypal", "binance", "trust", "metamask", "sberbank"
)

enum class ThemePreference(val labelUz: String) {
    SYSTEM("Tizim bo'yicha"),
    LIGHT("Yorug' rejim"),
    DARK("Qorong'u rejim");

    companion object {
        fun fromName(name: String?): ThemePreference =
            entries.firstOrNull { it.name == name } ?: SYSTEM
    }
}

enum class SpeedPreference(val labelUz: String, val descUz: String) {
    BALANCED("Aqlli (Hydrogen)", "Chuqurroq fikrlash va aniqlik"),
    FAST("Tezkor (Flash-Lite)", "Eng past kutish vaqti");

    companion object {
        fun fromName(name: String?): SpeedPreference =
            entries.firstOrNull { it.name == name } ?: BALANCED
    }
}

enum class AppLanguage(
    val shortLabel: String,
    val displayName: String,
    val localeTag: String,
    val promptInstruction: String
) {
    UZ(
        shortLabel = "UZ",
        displayName = "O'zbekcha",
        localeTag = "uz-UZ",
        promptInstruction = "Javoblarni ravon o'zbek tilida (lotin yozuvida) ber."
    ),
    RU(
        shortLabel = "RU",
        displayName = "Русский",
        localeTag = "ru-RU",
        promptInstruction = "Отвечай на грамотном русском языке."
    ),
    EN(
        shortLabel = "EN",
        displayName = "English",
        localeTag = "en-US",
        promptInstruction = "Respond clearly in natural English."
    );

    companion object {
        fun fromName(name: String?): AppLanguage =
            entries.firstOrNull { it.name == name } ?: UZ
    }
}

enum class TtsEngineMode(val label: String) {
    AUTO("AUTO"),
    GEMINI_KEYLESS("gemini-3.5-flash-lite"),
    SYSTEM("SYSTEM"),
    ELEVENLABS("ELEVENLABS"),
    OPENAI_COMPAT("OPENAI_COMPAT");

    companion object {
        fun fromName(name: String?): TtsEngineMode =
            entries.firstOrNull { it.name == name } ?: AUTO
    }
}

enum class AccentStyle(val label: String, val unlockXp: Int = 0) {
    OBSIDIAN("Obsidian", 0),
    TEAL("Teal", 0),
    EMERALD("Freebuff Green", 0),
    VIOLET("Cursor Violet", 0),
    AMBER("Amber Glow", 0),
    TIDE("Tide Ocean", 25),
    FOREST("Forest Sage", 60),
    SUNSET("Sunset Coral", 120);

    companion object {
        fun fromName(name: String?): AccentStyle =
            entries.firstOrNull { it.name == name } ?: OBSIDIAN
    }
}

data class WebhookConfig(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val url: String,
    val method: String = "POST"
)

data class RecentGoogleAccount(
    val uid: String,
    val displayName: String,
    val email: String,
    val lastUsedAt: Long = System.currentTimeMillis()
)

data class UserSettings(
    val theme: ThemePreference = ThemePreference.SYSTEM,
    val autoSpeakReplies: Boolean = false,
    val speedPreference: SpeedPreference = SpeedPreference.FAST,
    val selectedProvider: AiProvider = AiProvider.COREX_KEYLESS,
    val selectedModel: String = AiProvider.COREX_KEYLESS.defaultModel,
    val customBaseUrl: String = AiProvider.CUSTOM_OPENAI.defaultBaseUrl,
    val customProtocol: String = "OPENAI",
    val apiKeysByProvider: Map<String, String> = emptyMap(),
    val fallbackToKeylessOnError: Boolean = true,
    val keylessWebSearchEnabled: Boolean = true,
    val tavilyApiKey: String = "",
    val blockedAppKeywords: List<String> = DEFAULT_BLOCKED_APP_KEYWORDS,
    val blockedAttemptLogs: List<String> = emptyList(),
    val appLanguage: AppLanguage = AppLanguage.UZ,
    val teamModeEnabled: Boolean = false,
    val ttsMode: TtsEngineMode = TtsEngineMode.AUTO,
    val geminiTtsVoice: String = "Kore",
    val elevenLabsApiKey: String = "",
    val elevenLabsVoiceId: String = "EXAVITQu4vr4xnSDxMaL",
    val openAiTtsBaseUrl: String = "https://api.openai.com/v1",
    val openAiTtsApiKey: String = "",
    val morningBriefingEnabled: Boolean = false,
    val morningBriefingNewsEnabled: Boolean = true,
    val morningBriefingTime: String = "08:00",
    val morningBriefingCity: String = "Tashkent",
    val latestBriefingText: String = "",
    val latestBriefingUpdatedAt: Long = 0L,
    val tokenPromptTotal: Long = 0L,
    val tokenCompletionTotal: Long = 0L,
    val tokenRequestCount: Int = 0,
    val tokenLimit: Long = 0L,
    val accentStyle: AccentStyle = AccentStyle.OBSIDIAN,
    val githubToken: String = "",
    val githubUsername: String = "",
    val telegramBotToken: String = "",
    val telegramChatId: String = "",
    val webhooks: List<WebhookConfig> = emptyList(),
    val mcpServers: List<McpServerConfig> = emptyList(),
    val googleWorkspaceConnected: Boolean = false,
    val googleWorkspaceEmail: String = "",
    val googleAccessToken: String = "",
    val googleTokenObtainedAt: Long = 0L,
    val instagramAccessToken: String = "",
    val instagramUserId: String = "",
    val instagramUsername: String = "",
    val autoDetectedBaseUrl: String = "",
    val autoDetectedProtocol: String = "OPENAI",
    val autoDetectedLabel: String = "",
    val screenAgentIntervalMs: Long = 1000L,
    val screenAgentAutoWatch: Boolean = false,
    val screenAgentOverlayEnabled: Boolean = false,
    val screenAgentTriggerOnVoice: Boolean = true,
    val openCodeEnabled: Boolean = false,
    val openCodeEndpoint: String = "https://api.opencode.ai/v1",
    val openCodeApiKey: String = "",
    val uiScale: Float = 1.0f,
    val executionTarget: String = "LOCAL_DEVICE",
    val recentGoogleAccounts: List<RecentGoogleAccount> = emptyList(),
    val hooksEnabled: Boolean = false,
    val preToolHook: String = "",
    val postToolHook: String = "",
    val privacyLocalWorkspaceOnly: Boolean = true,
    val privacyMaskLogs: Boolean = false,
    val xpPoints: Int = 0,
    val streakDays: Int = 1,
    val lastActiveDate: String = "",
    val completedQuests: Set<String> = emptySet(),
    val archivedSessionIds: Set<Long> = emptySet(),
    val wallpaperPath: String = "",
    val wallpaperScrimAlpha: Float = 0.84f,
    val workspaceMode: String = "CHAT",
    val buffySessionId: Long = -1L
) {
    val totalTokens: Long
        get() = tokenPromptTotal + tokenCompletionTotal

    fun currentApiKey(): String = apiKeysByProvider[selectedProvider.id].orEmpty()

    fun activeModelLabel(): String = selectedModel.ifBlank { selectedProvider.defaultModel }

    fun formattedTotalTokens(): String = formatCompactTokens(totalTokens)

    fun isTokenLimitReached(): Boolean = tokenLimit > 0L && totalTokens >= tokenLimit

    fun activeConnectorsCount(): Int {
        var count = 0
        if (googleWorkspaceConnected && googleAccessToken.isNotBlank()) count++
        if (githubToken.isNotBlank() || githubUsername.isNotBlank()) count++
        if (telegramBotToken.isNotBlank()) count++
        if (instagramAccessToken.isNotBlank()) count++
        if (openCodeEnabled) count++
        count += webhooks.size
        count += mcpServers.size
        return count
    }

    companion object {
        fun formatCompactTokens(value: Long): String {
            return when {
                value >= 1_000_000L -> String.format(Locale.US, "%.1fM", value / 1_000_000.0)
                value >= 1_000L -> String.format(Locale.US, "%.1fK", value / 1_000.0)
                else -> value.toString()
            }
        }
    }
}

class PreferencesRepository(private val context: Context) {
    private object Keys {
        val THEME = stringPreferencesKey("theme_pref")
        val AUTO_SPEAK = booleanPreferencesKey("auto_speak_replies")
        val SPEED = stringPreferencesKey("speed_pref")
        val PROVIDER = stringPreferencesKey("ai_provider")
        val MODEL = stringPreferencesKey("ai_model")
        val CUSTOM_BASE_URL = stringPreferencesKey("custom_base_url")
        val CUSTOM_PROTOCOL = stringPreferencesKey("custom_protocol")
        val FALLBACK_KEYLESS = booleanPreferencesKey("fallback_keyless")
        val KEYLESS_WEB_SEARCH = booleanPreferencesKey("keyless_web_search")
        val TAVILY_API_KEY = stringPreferencesKey("tavily_api_key")
        val BLOCKED_APPS = stringPreferencesKey("blocked_apps_json")
        val BLOCKED_LOGS = stringPreferencesKey("blocked_attempt_logs_json")

        val APP_LANGUAGE = stringPreferencesKey("app_language")
        val TEAM_MODE = booleanPreferencesKey("team_mode_enabled")
        val TTS_MODE = stringPreferencesKey("tts_mode")
        val GEMINI_TTS_VOICE = stringPreferencesKey("gemini_tts_voice")
        val ELEVENLABS_KEY = stringPreferencesKey("elevenlabs_api_key")
        val ELEVENLABS_VOICE = stringPreferencesKey("elevenlabs_voice_id")
        val OPENAI_TTS_URL = stringPreferencesKey("openai_tts_base_url")
        val OPENAI_TTS_KEY = stringPreferencesKey("openai_tts_api_key")

        val BRIEFING_ENABLED = booleanPreferencesKey("morning_briefing_enabled")
        val BRIEFING_NEWS = booleanPreferencesKey("morning_briefing_news")
        val BRIEFING_TIME = stringPreferencesKey("morning_briefing_time")
        val BRIEFING_CITY = stringPreferencesKey("morning_briefing_city")
        val BRIEFING_TEXT = stringPreferencesKey("latest_briefing_text")
        val BRIEFING_UPDATED = longPreferencesKey("latest_briefing_updated_at")

        val TOKEN_PROMPT = longPreferencesKey("token_prompt_total")
        val TOKEN_COMPLETION = longPreferencesKey("token_completion_total")
        val TOKEN_REQUESTS = intPreferencesKey("token_request_count")
        val TOKEN_LIMIT = longPreferencesKey("token_limit")

        val ACCENT_STYLE = stringPreferencesKey("accent_style")
        val GITHUB_TOKEN = stringPreferencesKey("github_token")
        val GITHUB_USERNAME = stringPreferencesKey("github_username")
        val TELEGRAM_BOT_TOKEN = stringPreferencesKey("telegram_bot_token")
        val TELEGRAM_CHAT_ID = stringPreferencesKey("telegram_chat_id")
        val WEBHOOKS_JSON = stringPreferencesKey("webhooks_json")
        val MCP_SERVERS_JSON = stringPreferencesKey("mcp_servers_json")
        val GOOGLE_WS_CONNECTED = booleanPreferencesKey("google_ws_connected")
        val GOOGLE_WS_EMAIL = stringPreferencesKey("google_ws_email")
        val GOOGLE_ACCESS_TOKEN = stringPreferencesKey("google_access_token")
        val GOOGLE_TOKEN_AT = longPreferencesKey("google_token_obtained_at")

        val INSTAGRAM_TOKEN = stringPreferencesKey("instagram_access_token")
        val INSTAGRAM_USER_ID = stringPreferencesKey("instagram_user_id")
        val INSTAGRAM_USERNAME = stringPreferencesKey("instagram_username")

        val AUTO_API_BASE_URL = stringPreferencesKey("auto_api_base_url")
        val AUTO_API_PROTOCOL = stringPreferencesKey("auto_api_protocol")
        val AUTO_API_LABEL = stringPreferencesKey("auto_api_label")

        val SCREEN_AGENT_INTERVAL_MS = longPreferencesKey("screen_agent_interval_ms")
        val SCREEN_AGENT_AUTO_WATCH = booleanPreferencesKey("screen_agent_auto_watch")
        val SCREEN_AGENT_OVERLAY = booleanPreferencesKey("screen_agent_overlay_enabled")
        val SCREEN_AGENT_TRIGGER_VOICE = booleanPreferencesKey("screen_agent_trigger_voice")
        val OPENCODE_ENABLED = booleanPreferencesKey("opencode_enabled")
        val OPENCODE_ENDPOINT = stringPreferencesKey("opencode_endpoint")
        val OPENCODE_API_KEY = stringPreferencesKey("opencode_api_key")
        val UI_SCALE = stringPreferencesKey("ui_scale_factor")
        val EXECUTION_TARGET = stringPreferencesKey("execution_target")
        val RECENT_GOOGLE_ACCOUNTS = stringPreferencesKey("recent_google_accounts_json")
        val HOOKS_ENABLED = booleanPreferencesKey("hooks_enabled")
        val PRE_TOOL_HOOK = stringPreferencesKey("pre_tool_hook")
        val POST_TOOL_HOOK = stringPreferencesKey("post_tool_hook")
        val PRIVACY_LOCAL_WORKSPACE_ONLY = booleanPreferencesKey("privacy_local_workspace_only")
        val PRIVACY_MASK_LOGS = booleanPreferencesKey("privacy_mask_logs")
        val XP_POINTS = intPreferencesKey("rewards_xp_points")
        val STREAK_DAYS = intPreferencesKey("rewards_streak_days")
        val LAST_ACTIVE_DATE = stringPreferencesKey("rewards_last_active_date")
        val COMPLETED_QUESTS = stringPreferencesKey("rewards_completed_quests_json")
        val ARCHIVED_SESSION_IDS = stringPreferencesKey("archived_session_ids_json")
        val WALLPAPER_PATH = stringPreferencesKey("custom_wallpaper_path")
        val WALLPAPER_SCRIM = stringPreferencesKey("custom_wallpaper_scrim")
        val WORKSPACE_MODE = stringPreferencesKey("workspace_mode_chat_code")
        val BUFFY_SESSION_ID = longPreferencesKey("buffy_session_id")

        fun apiKeyFor(providerId: String) = stringPreferencesKey("api_key_$providerId")
    }

    val settings: Flow<UserSettings> = context.dataStore.data.map { prefs ->
        val provider = AiProvider.fromId(prefs[Keys.PROVIDER])
        val model = prefs[Keys.MODEL]?.takeIf { it.isNotBlank() } ?: provider.defaultModel
        val keys = AiProvider.entries.associate { p ->
            p.id to (prefs[Keys.apiKeyFor(p.id)] ?: "")
        }
        val blockedApps = parseJsonStringList(prefs[Keys.BLOCKED_APPS]) ?: DEFAULT_BLOCKED_APP_KEYWORDS
        val blockedLogs = parseJsonStringList(prefs[Keys.BLOCKED_LOGS]) ?: emptyList()

        UserSettings(
            theme = ThemePreference.fromName(prefs[Keys.THEME]),
            autoSpeakReplies = prefs[Keys.AUTO_SPEAK] ?: false,
            speedPreference = SpeedPreference.fromName(prefs[Keys.SPEED]),
            selectedProvider = provider,
            selectedModel = model,
            customBaseUrl = prefs[Keys.CUSTOM_BASE_URL]?.takeIf { it.isNotBlank() }
                ?: AiProvider.CUSTOM_OPENAI.defaultBaseUrl,
            customProtocol = prefs[Keys.CUSTOM_PROTOCOL]?.takeIf { it.isNotBlank() } ?: "OPENAI",
            apiKeysByProvider = keys,
            fallbackToKeylessOnError = prefs[Keys.FALLBACK_KEYLESS] ?: true,
            keylessWebSearchEnabled = prefs[Keys.KEYLESS_WEB_SEARCH] ?: true,
            tavilyApiKey = prefs[Keys.TAVILY_API_KEY].orEmpty(),
            blockedAppKeywords = blockedApps,
            blockedAttemptLogs = blockedLogs,
            appLanguage = AppLanguage.fromName(prefs[Keys.APP_LANGUAGE]),
            teamModeEnabled = prefs[Keys.TEAM_MODE] ?: false,
            ttsMode = TtsEngineMode.fromName(prefs[Keys.TTS_MODE]),
            geminiTtsVoice = prefs[Keys.GEMINI_TTS_VOICE]?.takeIf { it.isNotBlank() } ?: "Kore",
            elevenLabsApiKey = prefs[Keys.ELEVENLABS_KEY].orEmpty(),
            elevenLabsVoiceId = prefs[Keys.ELEVENLABS_VOICE]?.takeIf { it.isNotBlank() }
                ?: "EXAVITQu4vr4xnSDxMaL",
            openAiTtsBaseUrl = prefs[Keys.OPENAI_TTS_URL]?.takeIf { it.isNotBlank() }
                ?: "https://api.openai.com/v1",
            openAiTtsApiKey = prefs[Keys.OPENAI_TTS_KEY].orEmpty(),
            morningBriefingEnabled = prefs[Keys.BRIEFING_ENABLED] ?: false,
            morningBriefingNewsEnabled = prefs[Keys.BRIEFING_NEWS] ?: true,
            morningBriefingTime = prefs[Keys.BRIEFING_TIME]?.takeIf { it.isNotBlank() } ?: "08:00",
            morningBriefingCity = prefs[Keys.BRIEFING_CITY]?.takeIf { it.isNotBlank() } ?: "Tashkent",
            latestBriefingText = prefs[Keys.BRIEFING_TEXT].orEmpty(),
            latestBriefingUpdatedAt = prefs[Keys.BRIEFING_UPDATED] ?: 0L,
            tokenPromptTotal = prefs[Keys.TOKEN_PROMPT] ?: 0L,
            tokenCompletionTotal = prefs[Keys.TOKEN_COMPLETION] ?: 0L,
            tokenRequestCount = prefs[Keys.TOKEN_REQUESTS] ?: 0,
            tokenLimit = prefs[Keys.TOKEN_LIMIT] ?: 0L,
            accentStyle = AccentStyle.fromName(prefs[Keys.ACCENT_STYLE]),
            githubToken = prefs[Keys.GITHUB_TOKEN].orEmpty(),
            githubUsername = prefs[Keys.GITHUB_USERNAME].orEmpty(),
            telegramBotToken = prefs[Keys.TELEGRAM_BOT_TOKEN].orEmpty(),
            telegramChatId = prefs[Keys.TELEGRAM_CHAT_ID].orEmpty(),
            webhooks = parseWebhooksJson(prefs[Keys.WEBHOOKS_JSON]),
            mcpServers = parseMcpServersJson(prefs[Keys.MCP_SERVERS_JSON]),
            googleWorkspaceConnected = prefs[Keys.GOOGLE_WS_CONNECTED] ?: false,
            googleWorkspaceEmail = prefs[Keys.GOOGLE_WS_EMAIL].orEmpty(),
            googleAccessToken = prefs[Keys.GOOGLE_ACCESS_TOKEN].orEmpty(),
            googleTokenObtainedAt = prefs[Keys.GOOGLE_TOKEN_AT] ?: 0L,
            instagramAccessToken = prefs[Keys.INSTAGRAM_TOKEN].orEmpty(),
            instagramUserId = prefs[Keys.INSTAGRAM_USER_ID].orEmpty(),
            instagramUsername = prefs[Keys.INSTAGRAM_USERNAME].orEmpty(),
            autoDetectedBaseUrl = prefs[Keys.AUTO_API_BASE_URL].orEmpty(),
            autoDetectedProtocol = prefs[Keys.AUTO_API_PROTOCOL]?.takeIf { it.isNotBlank() } ?: "OPENAI",
            autoDetectedLabel = prefs[Keys.AUTO_API_LABEL].orEmpty(),
            screenAgentIntervalMs = (prefs[Keys.SCREEN_AGENT_INTERVAL_MS] ?: 1000L).coerceIn(500L, 2000L),
            screenAgentAutoWatch = prefs[Keys.SCREEN_AGENT_AUTO_WATCH] ?: false,
            screenAgentOverlayEnabled = prefs[Keys.SCREEN_AGENT_OVERLAY] ?: false,
            screenAgentTriggerOnVoice = prefs[Keys.SCREEN_AGENT_TRIGGER_VOICE] ?: true,
            openCodeEnabled = prefs[Keys.OPENCODE_ENABLED] ?: false,
            openCodeEndpoint = prefs[Keys.OPENCODE_ENDPOINT]?.takeIf { it.isNotBlank() } ?: "https://api.opencode.ai/v1",
            openCodeApiKey = prefs[Keys.OPENCODE_API_KEY].orEmpty(),
            uiScale = (prefs[Keys.UI_SCALE]?.toFloatOrNull() ?: 1.0f).coerceIn(0.85f, 1.25f),
            executionTarget = prefs[Keys.EXECUTION_TARGET]?.takeIf { it.isNotBlank() } ?: "LOCAL_DEVICE",
            recentGoogleAccounts = parseRecentAccountsJson(prefs[Keys.RECENT_GOOGLE_ACCOUNTS]),
            hooksEnabled = prefs[Keys.HOOKS_ENABLED] ?: false,
            preToolHook = prefs[Keys.PRE_TOOL_HOOK].orEmpty(),
            postToolHook = prefs[Keys.POST_TOOL_HOOK].orEmpty(),
            privacyLocalWorkspaceOnly = prefs[Keys.PRIVACY_LOCAL_WORKSPACE_ONLY] ?: true,
            privacyMaskLogs = prefs[Keys.PRIVACY_MASK_LOGS] ?: false,
            xpPoints = (prefs[Keys.XP_POINTS] ?: 0).coerceAtLeast(0),
            streakDays = (prefs[Keys.STREAK_DAYS] ?: 1).coerceAtLeast(1),
            lastActiveDate = prefs[Keys.LAST_ACTIVE_DATE].orEmpty(),
            completedQuests = (parseJsonStringList(prefs[Keys.COMPLETED_QUESTS]) ?: emptyList()).toSet(),
            archivedSessionIds = (parseJsonStringList(prefs[Keys.ARCHIVED_SESSION_IDS]) ?: emptyList())
                .mapNotNull { it.toLongOrNull() }
                .toSet(),
            wallpaperPath = prefs[Keys.WALLPAPER_PATH].orEmpty(),
            wallpaperScrimAlpha = (prefs[Keys.WALLPAPER_SCRIM]?.toFloatOrNull() ?: 0.84f).coerceIn(0.45f, 0.96f),
            workspaceMode = prefs[Keys.WORKSPACE_MODE]?.takeIf { it == "CODE" || it == "CHAT" } ?: "CHAT",
            buffySessionId = prefs[Keys.BUFFY_SESSION_ID] ?: -1L
        )
    }

    suspend fun currentSettingsSnapshot(): UserSettings = settings.first()

    suspend fun setTheme(theme: ThemePreference) {
        context.dataStore.edit { it[Keys.THEME] = theme.name }
    }

    suspend fun setAutoSpeak(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_SPEAK] = enabled }
    }

    suspend fun setSpeedPreference(speed: SpeedPreference) {
        context.dataStore.edit {
            it[Keys.SPEED] = speed.name
            val activeProvider = AiProvider.fromId(it[Keys.PROVIDER])
            if (activeProvider == AiProvider.COREX_KEYLESS) {
                it[Keys.MODEL] = if (speed == SpeedPreference.FAST) {
                    "gemini-3.5-flash-lite"
                } else {
                    "gemini-4-hydrogen"
                }
            }
        }
    }

    suspend fun setProviderAndModel(provider: AiProvider, model: String? = null) {
        context.dataStore.edit {
            it[Keys.PROVIDER] = provider.id
            it[Keys.MODEL] = model?.takeIf { m -> m.isNotBlank() } ?: provider.defaultModel
        }
    }

    suspend fun setSelectedModel(model: String) {
        if (model.isBlank()) return
        context.dataStore.edit { it[Keys.MODEL] = model.trim() }
    }

    suspend fun setProviderApiKey(provider: AiProvider, apiKey: String) {
        context.dataStore.edit { it[Keys.apiKeyFor(provider.id)] = apiKey.trim() }
    }

    suspend fun setCustomBaseUrl(baseUrl: String) {
        context.dataStore.edit { it[Keys.CUSTOM_BASE_URL] = baseUrl.trim() }
    }

    suspend fun saveManualApiConfig(
        baseUrl: String,
        protocol: String,
        model: String,
        apiKey: String
    ) {
        val cleanProto = protocol.trim().uppercase().ifBlank { "OPENAI" }
        context.dataStore.edit {
            it[Keys.PROVIDER] = AiProvider.CUSTOM_OPENAI.id
            it[Keys.CUSTOM_BASE_URL] = baseUrl.trim()
            it[Keys.CUSTOM_PROTOCOL] = cleanProto
            if (model.isNotBlank()) {
                it[Keys.MODEL] = model.trim()
            }
            it[Keys.apiKeyFor(AiProvider.CUSTOM_OPENAI.id)] = apiKey.trim()
        }
    }

    suspend fun setFallbackToKeyless(enabled: Boolean) {
        context.dataStore.edit { it[Keys.FALLBACK_KEYLESS] = enabled }
    }

    suspend fun setKeylessWebSearch(enabled: Boolean) {
        context.dataStore.edit { it[Keys.KEYLESS_WEB_SEARCH] = enabled }
    }

    suspend fun setTavilyApiKey(apiKey: String) {
        context.dataStore.edit { it[Keys.TAVILY_API_KEY] = apiKey.trim() }
    }

    suspend fun setAppLanguage(language: AppLanguage) {
        context.dataStore.edit { it[Keys.APP_LANGUAGE] = language.name }
    }

    suspend fun setTeamModeEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.TEAM_MODE] = enabled }
    }

    suspend fun setTtsSettings(
        mode: TtsEngineMode,
        elevenLabsKey: String,
        elevenLabsVoiceId: String,
        openAiTtsBaseUrl: String,
        openAiTtsKey: String,
        geminiTtsVoice: String = "Kore"
    ) {
        context.dataStore.edit {
            it[Keys.TTS_MODE] = mode.name
            it[Keys.GEMINI_TTS_VOICE] = geminiTtsVoice.trim().ifBlank { "Kore" }
            it[Keys.ELEVENLABS_KEY] = elevenLabsKey.trim()
            it[Keys.ELEVENLABS_VOICE] = elevenLabsVoiceId.trim().ifBlank { "EXAVITQu4vr4xnSDxMaL" }
            it[Keys.OPENAI_TTS_URL] = openAiTtsBaseUrl.trim().ifBlank { "https://api.openai.com/v1" }
            it[Keys.OPENAI_TTS_KEY] = openAiTtsKey.trim()
        }
    }

    suspend fun setMorningBriefingConfig(
        enabled: Boolean,
        newsEnabled: Boolean,
        time: String,
        city: String
    ) {
        val normalizedTime = normalizeTimeString(time)
        context.dataStore.edit {
            it[Keys.BRIEFING_ENABLED] = enabled
            it[Keys.BRIEFING_NEWS] = newsEnabled
            it[Keys.BRIEFING_TIME] = normalizedTime
            it[Keys.BRIEFING_CITY] = city.trim().ifBlank { "Tashkent" }
        }
    }

    suspend fun saveLatestBriefing(text: String) {
        context.dataStore.edit {
            it[Keys.BRIEFING_TEXT] = text.trim()
            it[Keys.BRIEFING_UPDATED] = System.currentTimeMillis()
        }
    }

    suspend fun recordTokenUsage(promptTokens: Int, completionTokens: Int) {
        if (promptTokens <= 0 && completionTokens <= 0) return
        context.dataStore.edit {
            it[Keys.TOKEN_PROMPT] = (it[Keys.TOKEN_PROMPT] ?: 0L) + promptTokens.coerceAtLeast(0)
            it[Keys.TOKEN_COMPLETION] = (it[Keys.TOKEN_COMPLETION] ?: 0L) + completionTokens.coerceAtLeast(0)
            it[Keys.TOKEN_REQUESTS] = (it[Keys.TOKEN_REQUESTS] ?: 0) + 1
        }
    }

    suspend fun setTokenLimit(limit: Long) {
        context.dataStore.edit { it[Keys.TOKEN_LIMIT] = limit.coerceAtLeast(0L) }
    }

    suspend fun resetTokenUsage() {
        context.dataStore.edit {
            it[Keys.TOKEN_PROMPT] = 0L
            it[Keys.TOKEN_COMPLETION] = 0L
            it[Keys.TOKEN_REQUESTS] = 0
        }
    }

    suspend fun addBlockedAppKeyword(keyword: String) {
        val clean = keyword.trim().lowercase(Locale.getDefault())
        if (clean.isBlank()) return
        context.dataStore.edit { prefs ->
            val current = parseJsonStringList(prefs[Keys.BLOCKED_APPS]) ?: DEFAULT_BLOCKED_APP_KEYWORDS
            if (clean !in current) {
                prefs[Keys.BLOCKED_APPS] = toJsonArrayString(current + clean)
            }
        }
    }

    suspend fun removeBlockedAppKeyword(keyword: String) {
        context.dataStore.edit { prefs ->
            val current = parseJsonStringList(prefs[Keys.BLOCKED_APPS]) ?: DEFAULT_BLOCKED_APP_KEYWORDS
            prefs[Keys.BLOCKED_APPS] = toJsonArrayString(current.filterNot { it == keyword })
        }
    }

    suspend fun resetBlockedAppDefaults() {
        context.dataStore.edit { prefs ->
            prefs[Keys.BLOCKED_APPS] = toJsonArrayString(DEFAULT_BLOCKED_APP_KEYWORDS)
        }
    }

    suspend fun recordBlockedAttempt(appQuery: String) {
        val timeStr = SimpleDateFormat("dd.MM HH:mm", Locale.getDefault()).format(Date())
        val entry = "$timeStr — Bloklangan urinish: $appQuery"
        context.dataStore.edit { prefs ->
            val current = parseJsonStringList(prefs[Keys.BLOCKED_LOGS]) ?: emptyList()
            val updated = (listOf(entry) + current).take(30)
            prefs[Keys.BLOCKED_LOGS] = toJsonArrayString(updated)
        }
    }

    suspend fun clearBlockedLogs() {
        context.dataStore.edit { prefs ->
            prefs[Keys.BLOCKED_LOGS] = toJsonArrayString(emptyList())
        }
    }

    private fun normalizeTimeString(raw: String): String {
        val parts = raw.trim().split(":")
        val h = parts.getOrNull(0)?.trim()?.toIntOrNull()?.coerceIn(0, 23) ?: 8
        val m = parts.getOrNull(1)?.trim()?.toIntOrNull()?.coerceIn(0, 59) ?: 0
        return String.format(Locale.US, "%02d:%02d", h, m)
    }

    private fun parseJsonStringList(raw: String?): List<String>? {
        if (raw.isNullOrBlank()) return null
        return try {
            val arr = JSONArray(raw)
            List(arr.length()) { idx -> arr.optString(idx) }.filter { it.isNotBlank() }
        } catch (_: Exception) {
            null
        }
    }

    suspend fun setAccentStyle(style: AccentStyle) {
        context.dataStore.edit { it[Keys.ACCENT_STYLE] = style.name }
    }

    suspend fun saveGitHubConfig(token: String, username: String) {
        context.dataStore.edit {
            it[Keys.GITHUB_TOKEN] = token.trim()
            it[Keys.GITHUB_USERNAME] = username.trim()
        }
    }

    suspend fun saveTelegramConfig(botToken: String, chatId: String) {
        context.dataStore.edit {
            it[Keys.TELEGRAM_BOT_TOKEN] = botToken.trim()
            it[Keys.TELEGRAM_CHAT_ID] = chatId.trim()
        }
    }

    suspend fun addWebhook(webhook: WebhookConfig) {
        context.dataStore.edit { prefs ->
            val current = parseWebhooksJson(prefs[Keys.WEBHOOKS_JSON])
            val updated = current.filterNot { it.id == webhook.id } + webhook
            prefs[Keys.WEBHOOKS_JSON] = webhooksToJsonString(updated)
        }
    }

    suspend fun removeWebhook(id: String) {
        context.dataStore.edit { prefs ->
            val current = parseWebhooksJson(prefs[Keys.WEBHOOKS_JSON])
            prefs[Keys.WEBHOOKS_JSON] = webhooksToJsonString(current.filterNot { it.id == id })
        }
    }

    suspend fun addMcpServer(server: McpServerConfig) {
        context.dataStore.edit { prefs ->
            val current = parseMcpServersJson(prefs[Keys.MCP_SERVERS_JSON])
            val updated = current.filterNot { it.id == server.id || it.name.equals(server.name, ignoreCase = true) } + server
            prefs[Keys.MCP_SERVERS_JSON] = mcpServersToJsonString(updated)
        }
    }

    suspend fun removeMcpServer(id: String) {
        context.dataStore.edit { prefs ->
            val current = parseMcpServersJson(prefs[Keys.MCP_SERVERS_JSON])
            prefs[Keys.MCP_SERVERS_JSON] = mcpServersToJsonString(current.filterNot { it.id == id })
        }
    }

    suspend fun setMcpServerApproved(id: String, approved: Boolean) {
        context.dataStore.edit { prefs ->
            val current = parseMcpServersJson(prefs[Keys.MCP_SERVERS_JSON])
            val updated = current.map { if (it.id == id) it.copy(approved = approved) else it }
            prefs[Keys.MCP_SERVERS_JSON] = mcpServersToJsonString(updated)
        }
    }

    suspend fun saveGoogleWorkspaceSession(accessToken: String, email: String) {
        context.dataStore.edit {
            it[Keys.GOOGLE_WS_CONNECTED] = accessToken.isNotBlank()
            it[Keys.GOOGLE_ACCESS_TOKEN] = accessToken
            it[Keys.GOOGLE_WS_EMAIL] = email.trim()
            it[Keys.GOOGLE_TOKEN_AT] = System.currentTimeMillis()
        }
    }

    suspend fun disconnectGoogleWorkspace() {
        context.dataStore.edit {
            it[Keys.GOOGLE_WS_CONNECTED] = false
            it[Keys.GOOGLE_ACCESS_TOKEN] = ""
            it[Keys.GOOGLE_WS_EMAIL] = ""
            it[Keys.GOOGLE_TOKEN_AT] = 0L
        }
    }

    suspend fun saveInstagramConfig(accessToken: String, userId: String = "", username: String = "") {
        context.dataStore.edit {
            it[Keys.INSTAGRAM_TOKEN] = accessToken.trim()
            if (userId.isNotBlank() || accessToken.isBlank()) it[Keys.INSTAGRAM_USER_ID] = userId.trim()
            if (username.isNotBlank() || accessToken.isBlank()) it[Keys.INSTAGRAM_USERNAME] = username.trim()
        }
    }

    suspend fun disconnectInstagram() {
        context.dataStore.edit {
            it[Keys.INSTAGRAM_TOKEN] = ""
            it[Keys.INSTAGRAM_USER_ID] = ""
            it[Keys.INSTAGRAM_USERNAME] = ""
        }
    }

    suspend fun saveAutoApiDetection(baseUrl: String, protocol: String, label: String, model: String? = null) {
        context.dataStore.edit {
            it[Keys.AUTO_API_BASE_URL] = baseUrl.trim()
            it[Keys.AUTO_API_PROTOCOL] = protocol.trim().ifBlank { "OPENAI" }
            it[Keys.AUTO_API_LABEL] = label.trim()
            if (!model.isNullOrBlank()) {
                it[Keys.MODEL] = model.trim()
            }
        }
    }

    suspend fun setScreenAgentIntervalMs(intervalMs: Long) {
        context.dataStore.edit {
            it[Keys.SCREEN_AGENT_INTERVAL_MS] = intervalMs.coerceIn(500L, 2000L)
        }
    }

    suspend fun setScreenAgentAutoWatch(enabled: Boolean) {
        context.dataStore.edit { it[Keys.SCREEN_AGENT_AUTO_WATCH] = enabled }
    }

    suspend fun setScreenAgentOverlayEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.SCREEN_AGENT_OVERLAY] = enabled }
    }

    suspend fun setScreenAgentTriggerOnVoice(enabled: Boolean) {
        context.dataStore.edit { it[Keys.SCREEN_AGENT_TRIGGER_VOICE] = enabled }
    }

    suspend fun saveOpenCodeConfig(enabled: Boolean, endpoint: String, apiKey: String) {
        context.dataStore.edit {
            it[Keys.OPENCODE_ENABLED] = enabled
            it[Keys.OPENCODE_ENDPOINT] = endpoint.trim().ifBlank { "https://api.opencode.ai/v1" }
            it[Keys.OPENCODE_API_KEY] = apiKey.trim()
        }
    }

    suspend fun setUiScale(scale: Float) {
        context.dataStore.edit {
            it[Keys.UI_SCALE] = scale.coerceIn(0.85f, 1.25f).toString()
        }
    }

    suspend fun setExecutionTarget(target: String) {
        context.dataStore.edit {
            it[Keys.EXECUTION_TARGET] = target.trim().ifBlank { "LOCAL_DEVICE" }
        }
    }

    suspend fun recordRecentGoogleAccount(uid: String, displayName: String, email: String) {
        if (uid.isBlank()) return
        context.dataStore.edit { prefs ->
            val current = parseRecentAccountsJson(prefs[Keys.RECENT_GOOGLE_ACCOUNTS])
            val updated = (listOf(
                RecentGoogleAccount(
                    uid = uid,
                    displayName = displayName.ifBlank { "CoreX User" },
                    email = email.trim(),
                    lastUsedAt = System.currentTimeMillis()
                )
            ) + current.filterNot { it.uid == uid || (email.isNotBlank() && it.email.equals(email, ignoreCase = true)) }).take(8)
            prefs[Keys.RECENT_GOOGLE_ACCOUNTS] = recentAccountsToJsonString(updated)
        }
    }

    suspend fun clearRecentGoogleAccounts() {
        context.dataStore.edit { it[Keys.RECENT_GOOGLE_ACCOUNTS] = "[]" }
    }

    suspend fun setHooksConfig(enabled: Boolean, preToolHook: String, postToolHook: String) {
        context.dataStore.edit {
            it[Keys.HOOKS_ENABLED] = enabled
            it[Keys.PRE_TOOL_HOOK] = preToolHook.trim()
            it[Keys.POST_TOOL_HOOK] = postToolHook.trim()
        }
    }

    suspend fun setPrivacyConfig(localWorkspaceOnly: Boolean, maskLogs: Boolean) {
        context.dataStore.edit {
            it[Keys.PRIVACY_LOCAL_WORKSPACE_ONLY] = localWorkspaceOnly
            it[Keys.PRIVACY_MASK_LOGS] = maskLogs
        }
    }

    suspend fun awardXp(delta: Int, questId: String? = null) {
        if (delta <= 0 && questId.isNullOrBlank()) return
        val today = java.text.SimpleDateFormat("yyyy-MM-dd", Locale.US).format(java.util.Date())
        val cal = java.util.Calendar.getInstance().apply { add(java.util.Calendar.DAY_OF_YEAR, -1) }
        val yesterday = java.text.SimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.time)
        context.dataStore.edit { prefs ->
            val currentQuests = (parseJsonStringList(prefs[Keys.COMPLETED_QUESTS]) ?: emptyList()).toMutableSet()
            var bonus = delta.coerceAtLeast(0)
            if (!questId.isNullOrBlank() && currentQuests.add(questId)) {
                prefs[Keys.COMPLETED_QUESTS] = JSONArray(currentQuests.toList()).toString()
            } else if (!questId.isNullOrBlank()) {
                bonus = 0
            }
            val currentXp = (prefs[Keys.XP_POINTS] ?: 0).coerceAtLeast(0)
            prefs[Keys.XP_POINTS] = currentXp + bonus

            val prevDate = prefs[Keys.LAST_ACTIVE_DATE].orEmpty()
            val prevStreak = (prefs[Keys.STREAK_DAYS] ?: 1).coerceAtLeast(1)
            when (prevDate) {
                today -> Unit
                yesterday -> {
                    prefs[Keys.STREAK_DAYS] = prevStreak + 1
                    prefs[Keys.LAST_ACTIVE_DATE] = today
                }
                else -> {
                    prefs[Keys.STREAK_DAYS] = 1
                    prefs[Keys.LAST_ACTIVE_DATE] = today
                }
            }
        }
    }

    suspend fun toggleArchiveSession(sessionId: Long, archive: Boolean) {
        context.dataStore.edit { prefs ->
            val current = (parseJsonStringList(prefs[Keys.ARCHIVED_SESSION_IDS]) ?: emptyList()).toMutableSet()
            if (archive) current.add(sessionId.toString()) else current.remove(sessionId.toString())
            prefs[Keys.ARCHIVED_SESSION_IDS] = JSONArray(current.toList()).toString()
        }
    }

    suspend fun setWallpaperConfig(path: String, scrimAlpha: Float = 0.84f) {
        context.dataStore.edit {
            it[Keys.WALLPAPER_PATH] = path
            it[Keys.WALLPAPER_SCRIM] = scrimAlpha.coerceIn(0.45f, 0.96f).toString()
        }
    }

    suspend fun setWorkspaceMode(mode: String) {
        val safe = if (mode.equals("CODE", ignoreCase = true)) "CODE" else "CHAT"
        context.dataStore.edit { it[Keys.WORKSPACE_MODE] = safe }
    }

    suspend fun setBuffySessionId(sessionId: Long) {
        context.dataStore.edit { it[Keys.BUFFY_SESSION_ID] = sessionId }
    }

    suspend fun exportThemeJson(): String {
        val s = currentSettingsSnapshot()
        return JSONObject().apply {
            put("theme", s.theme.name)
            put("accentStyle", s.accentStyle.name)
            put("uiScale", s.uiScale.toDouble())
            put("scrimAlpha", s.wallpaperScrimAlpha.toDouble())
        }.toString(2)
    }

    suspend fun importThemeJson(rawJson: String): Result<String> = runCatching {
        val obj = JSONObject(rawJson.trim())
        val themeName = obj.optString("theme")
        val accentName = obj.optString("accentStyle")
        val scale = obj.optDouble("uiScale", 1.0).toFloat().coerceIn(0.85f, 1.25f)
        val scrim = obj.optDouble("scrimAlpha", 0.84).toFloat().coerceIn(0.45f, 0.96f)
        val theme = ThemePreference.fromName(themeName)
        val accent = AccentStyle.fromName(accentName)
        context.dataStore.edit {
            it[Keys.THEME] = theme.name
            it[Keys.ACCENT_STYLE] = accent.name
            it[Keys.UI_SCALE] = scale.toString()
            it[Keys.WALLPAPER_SCRIM] = scrim.toString()
        }
        "${accent.label} · ${theme.labelUz} (${scale}x)"
    }

    private fun parseWebhooksJson(raw: String?): List<WebhookConfig> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            List(arr.length()) { idx ->
                val obj = arr.getJSONObject(idx)
                WebhookConfig(
                    id = obj.optString("id").ifBlank { UUID.randomUUID().toString() },
                    name = obj.optString("name"),
                    url = obj.optString("url"),
                    method = obj.optString("method", "POST").ifBlank { "POST" }
                )
            }.filter { it.url.isNotBlank() }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun webhooksToJsonString(list: List<WebhookConfig>): String {
        val arr = JSONArray()
        list.forEach { w ->
            arr.put(JSONObject().apply {
                put("id", w.id)
                put("name", w.name)
                put("url", w.url)
                put("method", w.method)
            })
        }
        return arr.toString()
    }

    private fun parseMcpServersJson(raw: String?): List<McpServerConfig> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            List(arr.length()) { idx ->
                val obj = arr.getJSONObject(idx)
                McpServerConfig(
                    id = obj.optString("id").ifBlank { UUID.randomUUID().toString() },
                    name = obj.optString("name"),
                    url = obj.optString("url"),
                    apiKey = obj.optString("apiKey"),
                    approved = obj.optBoolean("approved", true)
                )
            }.filter { it.url.isNotBlank() && it.name.isNotBlank() }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun mcpServersToJsonString(list: List<McpServerConfig>): String {
        val arr = JSONArray()
        list.forEach { s ->
            arr.put(JSONObject().apply {
                put("id", s.id)
                put("name", s.name)
                put("url", s.url)
                put("apiKey", s.apiKey)
                put("approved", s.approved)
            })
        }
        return arr.toString()
    }

    private fun parseRecentAccountsJson(raw: String?): List<RecentGoogleAccount> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            List(arr.length()) { idx ->
                val obj = arr.getJSONObject(idx)
                RecentGoogleAccount(
                    uid = obj.optString("uid"),
                    displayName = obj.optString("displayName"),
                    email = obj.optString("email"),
                    lastUsedAt = obj.optLong("lastUsedAt", 0L)
                )
            }.filter { it.uid.isNotBlank() }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun recentAccountsToJsonString(list: List<RecentGoogleAccount>): String {
        val arr = JSONArray()
        list.forEach { acc ->
            arr.put(JSONObject().apply {
                put("uid", acc.uid)
                put("displayName", acc.displayName)
                put("email", acc.email)
                put("lastUsedAt", acc.lastUsedAt)
            })
        }
        return arr.toString()
    }

    private fun toJsonArrayString(list: List<String>): String {
        val arr = JSONArray()
        list.forEach { arr.put(it) }
        return arr.toString()
    }
}
