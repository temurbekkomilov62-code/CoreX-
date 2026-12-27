package com.example.ai

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.provider.AlarmClock
import android.provider.CalendarContract
import android.provider.Settings
import android.util.Log
import com.example.accessibility.ScreenAgentBridge
import com.example.connectors.ConnectorActionResult
import com.example.connectors.ConnectorClients
import com.example.data.ChatRepository
import com.example.data.PreferencesRepository
import com.example.media.KeylessMediaGenerators
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.FunctionCallPart
import com.google.firebase.ai.type.FunctionDeclaration
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val TAG = "UltronToolExecutor"

data class ToolExecutionOutcome(
    val responseJson: JsonObject,
    val log: ToolStepLog,
    val createdArtifactId: Long? = null,
    val generatedImagePath: String? = null,
    val generatedAttachmentPath: String? = null,
    val generatedAttachmentName: String? = null,
    val generatedAttachmentMimeType: String? = null
)

class UltronToolExecutor(
    private val context: Context,
    private val repository: ChatRepository,
    private val preferences: PreferencesRepository
) {
    private val webSearchClient by lazy { WebSearchClient() }

    @Volatile
    var lastActiveImagePath: String? = null
        private set

    fun setActiveContextImagePath(path: String?) {
        if (!path.isNullOrBlank()) {
            lastActiveImagePath = path
        }
    }

    val declarations: List<FunctionDeclaration> = listOf(
        FunctionDeclaration(
            name = "get_device_status",
            description = "Returns the current local date/time, battery percentage, charging status, free storage space in GB, device model, and internet connection status on this Android phone.",
            parameters = emptyMap()
        ),
        FunctionDeclaration(
            name = "list_installed_apps",
            description = "Lists installed launchable Android apps on the phone (optionally filtered by search keyword) so you can find exact app names before launching.",
            parameters = mapOf(
                "filter" to Schema.string(description = "Optional keyword to filter app names")
            ),
            optionalParameters = listOf("filter")
        ),
        FunctionDeclaration(
            name = "open_installed_app",
            description = "Finds and launches an installed Android app on the user's phone by its name.",
            parameters = mapOf(
                "appName" to Schema.string(description = "Name or partial name of the app to open")
            )
        ),
        FunctionDeclaration(
            name = "set_timer_or_alarm",
            description = "Sets an Android timer (in seconds) or an alarm (hour and minute) using the system clock app.",
            parameters = mapOf(
                "kind" to Schema.enumeration(
                    values = listOf("timer", "alarm"),
                    description = "Whether to set a countdown timer or a daily alarm"
                ),
                "seconds" to Schema.integer(description = "Duration in seconds for timer"),
                "hour" to Schema.integer(description = "Hour in 24h format (0-23) for alarm"),
                "minute" to Schema.integer(description = "Minute (0-59) for alarm"),
                "label" to Schema.string(description = "Short label/message for the timer or alarm")
            ),
            optionalParameters = listOf("seconds", "hour", "minute", "label")
        ),
        FunctionDeclaration(
            name = "open_system_settings",
            description = "Opens a specific Android system settings screen such as wifi, bluetooth, sound, display, battery, location, or general settings.",
            parameters = mapOf(
                "section" to Schema.enumeration(
                    values = listOf("general", "wifi", "bluetooth", "sound", "display", "battery", "location"),
                    description = "Which settings screen to open"
                )
            )
        ),
        FunctionDeclaration(
            name = "open_web_search",
            description = "Opens the browser to search the web or open a specific URL.",
            parameters = mapOf(
                "queryOrUrl" to Schema.string(description = "Search query or full https:// URL")
            )
        ),
        FunctionDeclaration(
            name = "open_maps_navigation",
            description = "Opens maps/navigation for a place, address, or search query (e.g., Toshkent Chorsu, eng yaqin dorixona).",
            parameters = mapOf(
                "destination" to Schema.string(description = "Place name or address to locate or navigate to")
            )
        ),
        FunctionDeclaration(
            name = "open_dialer",
            description = "Opens the phone dialer screen with the given phone number pre-filled.",
            parameters = mapOf(
                "phoneNumber" to Schema.string(description = "Phone number to pre-fill in the dialer")
            )
        ),
        FunctionDeclaration(
            name = "send_sms_draft",
            description = "Opens the SMS messaging app with a pre-filled phone number and message body ready for the user to send.",
            parameters = mapOf(
                "phoneNumber" to Schema.string(description = "Recipient phone number (can be empty if user will pick contact)"),
                "message" to Schema.string(description = "SMS text body")
            )
        ),
        FunctionDeclaration(
            name = "send_email_draft",
            description = "Opens the email app with recipient, subject, and body pre-filled.",
            parameters = mapOf(
                "to" to Schema.string(description = "Recipient email address (optional)"),
                "subject" to Schema.string(description = "Email subject"),
                "body" to Schema.string(description = "Email body text")
            ),
            optionalParameters = listOf("to")
        ),
        FunctionDeclaration(
            name = "add_calendar_event",
            description = "Opens the Android Calendar app to create a new event with a title and optional description/location.",
            parameters = mapOf(
                "title" to Schema.string(description = "Event title"),
                "description" to Schema.string(description = "Event details or notes"),
                "location" to Schema.string(description = "Optional event location")
            ),
            optionalParameters = listOf("description", "location")
        ),
        FunctionDeclaration(
            name = "copy_to_clipboard",
            description = "Copies useful text directly to the Android system clipboard.",
            parameters = mapOf(
                "label" to Schema.string(description = "Short label for the copied content"),
                "text" to Schema.string(description = "Text to copy to clipboard")
            )
        ),
        FunctionDeclaration(
            name = "share_text",
            description = "Opens the Android Share sheet so the user can send text to Telegram, WhatsApp, or any other app.",
            parameters = mapOf(
                "title" to Schema.string(description = "Title for sharing"),
                "text" to Schema.string(description = "Text content to share")
            )
        ),
        FunctionDeclaration(
            name = "save_memory_fact",
            description = "Saves an important personal preference, goal, or fact about the user into persistent local OpenJarvis memory.",
            parameters = mapOf(
                "category" to Schema.string(description = "Short category like Ism, Kasb, Afzallik, Maqsad"),
                "fact" to Schema.string(description = "Concise fact to remember")
            )
        ),
        FunctionDeclaration(
            name = "recall_memory_facts",
            description = "Reads all saved OpenJarvis long-term memory facts with their IDs.",
            parameters = emptyMap()
        ),
        FunctionDeclaration(
            name = "delete_memory_fact",
            description = "Deletes an outdated or unwanted OpenJarvis memory fact by its numeric ID.",
            parameters = mapOf(
                "factId" to Schema.integer(description = "ID of the memory fact to delete")
            )
        ),
        FunctionDeclaration(
            name = "create_artifact",
            description = "Creates a dedicated interactive Claude/FreeBuff Artifact card in the chat for long code, live HTML/CSS/JS web apps, structured Markdown documents, or interactive checklists.",
            parameters = mapOf(
                "title" to Schema.string(description = "Concise artifact title"),
                "type" to Schema.enumeration(
                    values = listOf("code", "markdown", "html", "checklist"),
                    description = "Type of artifact"
                ),
                "language" to Schema.string(description = "Language if code/html, e.g., kotlin, python, html, json"),
                "content" to Schema.string(description = "Full artifact content")
            ),
            optionalParameters = listOf("language")
        ),
        FunctionDeclaration(
            name = "web_search",
            description = "Searches the live internet for up-to-date news, facts, weather, exchange rates, docs, or answers and returns structured snippets and source URLs directly into the chat.",
            parameters = mapOf(
                "query" to Schema.string(description = "Search query in Uzbek, Russian, or English")
            )
        ),
        FunctionDeclaration(
            name = "fetch_webpage",
            description = "Downloads and reads the clean text content of an https:// webpage URL so you can summarize or analyze it.",
            parameters = mapOf(
                "url" to Schema.string(description = "Full https:// URL to fetch")
            )
        ),
        FunctionDeclaration(
            name = "create_reminder",
            description = "Creates a persistent CoreX reminder with a scheduled Android notification after the requested number of minutes from now.",
            parameters = mapOf(
                "title" to Schema.string(description = "Short reminder title"),
                "minutesFromNow" to Schema.integer(description = "Minutes from now until the reminder notification fires (minimum 1)"),
                "notes" to Schema.string(description = "Optional extra details for the reminder")
            ),
            optionalParameters = listOf("notes")
        ),
        FunctionDeclaration(
            name = "list_reminders",
            description = "Lists all saved CoreX reminders and their completion status.",
            parameters = emptyMap()
        ),
        FunctionDeclaration(
            name = "delete_reminder",
            description = "Deletes a saved reminder by its numeric ID.",
            parameters = mapOf(
                "reminderId" to Schema.integer(description = "ID of the reminder to delete")
            )
        ),
        FunctionDeclaration(
            name = "google_drive_list",
            description = "Lists recent files from the user's connected Google Drive (with optional filename search query).",
            parameters = mapOf(
                "query" to Schema.string(description = "Optional filename search filter")
            ),
            optionalParameters = listOf("query")
        ),
        FunctionDeclaration(
            name = "google_gmail_list",
            description = "Reads recent emails from the user's connected Gmail inbox (optional Gmail search query).",
            parameters = mapOf(
                "query" to Schema.string(description = "Optional Gmail query e.g. from: or subject:")
            ),
            optionalParameters = listOf("query")
        ),
        FunctionDeclaration(
            name = "google_gmail_send",
            description = "Sends an email directly through the user's connected Gmail account.",
            parameters = mapOf(
                "to" to Schema.string(description = "Recipient email address"),
                "subject" to Schema.string(description = "Email subject"),
                "body" to Schema.string(description = "Email plain text body")
            )
        ),
        FunctionDeclaration(
            name = "google_calendar_list",
            description = "Lists upcoming events from the user's connected Google Calendar.",
            parameters = emptyMap()
        ),
        FunctionDeclaration(
            name = "google_calendar_create",
            description = "Creates a new event in the user's connected Google Calendar.",
            parameters = mapOf(
                "summary" to Schema.string(description = "Event title"),
                "description" to Schema.string(description = "Optional details"),
                "minutesFromNow" to Schema.integer(description = "Start offset in minutes from now (default 60)"),
                "durationMinutes" to Schema.integer(description = "Event duration in minutes (default 60)")
            ),
            optionalParameters = listOf("description", "minutesFromNow", "durationMinutes")
        ),
        FunctionDeclaration(
            name = "github_list_repos",
            description = "Lists GitHub repositories for the connected GitHub account or username.",
            parameters = emptyMap()
        ),
        FunctionDeclaration(
            name = "telegram_send_message",
            description = "Sends a message via the configured Telegram Bot API to the saved chat ID or provided chat ID.",
            parameters = mapOf(
                "text" to Schema.string(description = "Message text to send via Telegram Bot"),
                "chatId" to Schema.string(description = "Optional target Telegram chat ID override")
            ),
            optionalParameters = listOf("chatId")
        ),
        FunctionDeclaration(
            name = "trigger_webhook",
            description = "Triggers a configured HTTPS webhook by its name with an optional JSON payload.",
            parameters = mapOf(
                "webhookName" to Schema.string(description = "Saved webhook name or partial name"),
                "payloadJson" to Schema.string(description = "Optional JSON payload string")
            ),
            optionalParameters = listOf("payloadJson")
        ),
        FunctionDeclaration(
            name = "screen_agent_status",
            description = "Checks whether the SkyDive CoreX Accessibility Screen Agent is enabled in Android Settings and returns the active foreground app package.",
            parameters = emptyMap()
        ),
        FunctionDeclaration(
            name = "screen_read_elements",
            description = "Reads the currently visible UI elements (buttons, inputs, labels with [index] and screen coordinates) on the phone screen via SkyDive Accessibility. Set visualAnalysis=true or provide a question to also inspect a live screenshot visually on Android 11+.",
            parameters = mapOf(
                "visualAnalysis" to Schema.boolean(description = "True to also capture and describe a live screenshot visually"),
                "question" to Schema.string(description = "Optional question about what is visible on screen")
            ),
            optionalParameters = listOf("visualAnalysis", "question")
        ),
        FunctionDeclaration(
            name = "screen_click_element",
            description = "Taps/clicks an interactive element on the current Android screen by its [index] from screen_read_elements, by its visible text/label, or by exact (x, y) pixel coordinates.",
            parameters = mapOf(
                "index" to Schema.integer(description = "Element index returned by screen_read_elements"),
                "text" to Schema.string(description = "Visible text or contentDescription of the button/item to click"),
                "x" to Schema.integer(description = "Optional X screen coordinate in pixels"),
                "y" to Schema.integer(description = "Optional Y screen coordinate in pixels")
            ),
            optionalParameters = listOf("index", "text", "x", "y")
        ),
        FunctionDeclaration(
            name = "screen_type_text",
            description = "Types text into an editable field on the current screen (identified by element index, hint/label, or currently focused field) and optionally submits with Enter/Search.",
            parameters = mapOf(
                "text" to Schema.string(description = "Text to type into the input field"),
                "index" to Schema.integer(description = "Optional element index of the input field"),
                "fieldHint" to Schema.string(description = "Optional hint/label/id of the input field"),
                "submit" to Schema.boolean(description = "True to press Enter/Search after typing")
            ),
            optionalParameters = listOf("index", "fieldHint", "submit")
        ),
        FunctionDeclaration(
            name = "screen_scroll",
            description = "Scrolls/swipes the active Android screen in the specified direction.",
            parameters = mapOf(
                "direction" to Schema.enumeration(
                    values = listOf("down", "up", "left", "right"),
                    description = "Scroll direction"
                )
            )
        ),
        FunctionDeclaration(
            name = "screen_global_action",
            description = "Performs an Android system navigation action: back, home, recents, or notifications.",
            parameters = mapOf(
                "action" to Schema.enumeration(
                    values = listOf("back", "home", "recents", "notifications"),
                    description = "Global system action"
                )
            )
        ),
        FunctionDeclaration(
            name = "generate_image",
            description = "Generates a new AI image or edits the last attached/generated image using CoreX's keyless image model (works regardless of which text API provider is active) and displays it directly in the chat with Gallery save.",
            parameters = mapOf(
                "prompt" to Schema.string(description = "Detailed visual prompt describing the image to generate or edit"),
                "editLastImage" to Schema.boolean(description = "Set true to edit the most recent image in the conversation instead of generating from scratch"),
                "aspectRatio" to Schema.enumeration(
                    values = listOf("1:1", "16:9", "9:16", "4:3", "3:4"),
                    description = "Desired aspect ratio"
                )
            ),
            optionalParameters = listOf("editLastImage", "aspectRatio")
        ),
        FunctionDeclaration(
            name = "create_export_file",
            description = "Creates a real downloadable file (PDF, Word .doc, HTML, Markdown, TXT, CSV, JSON, XML, or source code) and attaches it directly to the chat message so the user can download, open, or share it.",
            parameters = mapOf(
                "filename" to Schema.string(description = "File name with or without extension, e.g., hisobot.pdf, shartnoma.doc, script.py"),
                "format" to Schema.enumeration(
                    values = listOf("pdf", "doc", "html", "md", "txt", "csv", "json", "xml", "code"),
                    description = "Target output file format"
                ),
                "title" to Schema.string(description = "Document title shown in PDF/Word/HTML header"),
                "content" to Schema.string(description = "Full text, markdown, CSV rows, or source code content to write into the file")
            )
        ),
        FunctionDeclaration(
            name = "create_video",
            description = "Creates a real playable MP4 video (H.264 encoded on-device, works keyless across any API provider) from scene headlines and captions, optionally incorporating the active image or generating an AI backdrop, and attaches the MP4 player card in chat.",
            parameters = mapOf(
                "title" to Schema.string(description = "Main video title"),
                "scenes" to Schema.string(description = "Either a JSON array of objects [{\"headline\":\"...\",\"caption\":\"...\",\"durationSec\":3}] or newline-separated scenes in 'Headline | Caption' format"),
                "orientation" to Schema.enumeration(
                    values = listOf("portrait", "landscape"),
                    description = "portrait (9:16 Shorts/Reels) or landscape (16:9)"
                ),
                "generateAiVisuals" to Schema.boolean(description = "True to attempt generating an AI background artwork when no photo is attached")
            ),
            optionalParameters = listOf("orientation", "generateAiVisuals")
        )
    )

    suspend fun execute(sessionId: Long, call: FunctionCallPart): ToolExecutionOutcome {
        val startedAt = System.currentTimeMillis()
        var createdArtifactId: Long? = null
        var generatedImagePath: String? = null
        var generatedAttachmentPath: String? = null
        var generatedAttachmentName: String? = null
        var generatedAttachmentMimeType: String? = null
        var summary: String
        var success = true

        val responseJson: JsonObject = try {
            when (call.name) {
                "get_device_status" -> {
                    summary = "Qurilma, batareya va xotira holati tekshirildi"
                    getDeviceStatusJson()
                }
                "list_installed_apps" -> {
                    val filter = argString(call, "filter").orEmpty()
                    val result = listInstalledApps(filter)
                    summary = result.first
                    success = result.second
                    result.third
                }
                "open_installed_app" -> {
                    val appName = argString(call, "appName").orEmpty()
                    val result = launchAppByName(appName)
                    summary = result.first
                    success = result.second
                    result.third
                }
                "set_timer_or_alarm" -> {
                    val result = handleTimerOrAlarm(call)
                    summary = result.first
                    success = result.second
                    result.third
                }
                "open_system_settings" -> {
                    val section = argString(call, "section") ?: "general"
                    val result = openSystemSettings(section)
                    summary = result.first
                    success = result.second
                    result.third
                }
                "open_web_search" -> {
                    val q = argString(call, "queryOrUrl").orEmpty()
                    val result = openWebSearch(q)
                    summary = result.first
                    success = result.second
                    result.third
                }
                "open_maps_navigation" -> {
                    val dest = argString(call, "destination").orEmpty()
                    val result = openMaps(dest)
                    summary = result.first
                    success = result.second
                    result.third
                }
                "open_dialer" -> {
                    val phone = argString(call, "phoneNumber").orEmpty()
                    val result = openDialer(phone)
                    summary = result.first
                    success = result.second
                    result.third
                }
                "send_sms_draft" -> {
                    val phone = argString(call, "phoneNumber").orEmpty()
                    val msg = argString(call, "message").orEmpty()
                    val result = openSmsDraft(phone, msg)
                    summary = result.first
                    success = result.second
                    result.third
                }
                "send_email_draft" -> {
                    val to = argString(call, "to").orEmpty()
                    val subject = argString(call, "subject").orEmpty()
                    val body = argString(call, "body").orEmpty()
                    val result = openEmailDraft(to, subject, body)
                    summary = result.first
                    success = result.second
                    result.third
                }
                "add_calendar_event" -> {
                    val title = argString(call, "title").orEmpty()
                    val desc = argString(call, "description").orEmpty()
                    val loc = argString(call, "location").orEmpty()
                    val result = addCalendarEvent(title, desc, loc)
                    summary = result.first
                    success = result.second
                    result.third
                }
                "copy_to_clipboard" -> {
                    val label = argString(call, "label") ?: "CoreX"
                    val text = argString(call, "text").orEmpty()
                    withContext(Dispatchers.Main) {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText(label, text))
                    }
                    summary = "Buferga nusxalandi (${text.length} belgi)"
                    buildJsonObject {
                        put("status", "copied")
                        put("characters", text.length)
                    }
                }
                "share_text" -> {
                    val title = argString(call, "title") ?: "CoreX"
                    val text = argString(call, "text").orEmpty()
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_SUBJECT, title)
                        putExtra(Intent.EXTRA_TEXT, text)
                    }
                    val chooser = Intent.createChooser(intent, title).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    if (startIntentSafely(chooser)) {
                        summary = "Ulashish oynasi ochildi"
                        buildJsonObject { put("status", "opened_share_sheet") }
                    } else {
                        success = false
                        summary = "Ulashish oynasini ochib bo'lmadi"
                        buildJsonObject { put("status", "share_failed") }
                    }
                }
                "save_memory_fact" -> {
                    val category = argString(call, "category") ?: "Umumiy"
                    val fact = argString(call, "fact").orEmpty()
                    if (fact.isNotBlank()) {
                        val id = repository.addMemoryFact(category, fact)
                        summary = "Xotiraga saqlandi: $category"
                        buildJsonObject {
                            put("status", "saved")
                            put("id", id)
                            put("category", category)
                            put("fact", fact)
                        }
                    } else {
                        success = false
                        summary = "Bo'sh fakt saqlanmadi"
                        buildJsonObject { put("status", "error"); put("message", "Fact was blank") }
                    }
                }
                "recall_memory_facts" -> {
                    val facts = repository.getLatestMemoryFacts()
                    summary = "Xotiradan ${facts.size} ta fakt o'qildi"
                    buildJsonObject {
                        put("count", facts.size)
                        put(
                            "facts",
                            buildJsonArray {
                                facts.forEach { f ->
                                    add(
                                        buildJsonObject {
                                            put("id", f.id)
                                            put("category", f.category)
                                            put("content", f.content)
                                        }
                                    )
                                }
                            }
                        )
                    }
                }
                "delete_memory_fact" -> {
                    val id = argLong(call, "factId")
                    if (id != null) {
                        repository.deleteMemoryFact(id)
                        summary = "Xotira fakti o'chirildi (#$id)"
                        buildJsonObject { put("status", "deleted"); put("id", id) }
                    } else {
                        success = false
                        summary = "Fakt ID si topilmadi"
                        buildJsonObject { put("status", "invalid_id") }
                    }
                }
                "create_artifact" -> {
                    val title = argString(call, "title") ?: "Artefakt"
                    val type = argString(call, "type") ?: "markdown"
                    val language = argString(call, "language").orEmpty()
                    val content = argString(call, "content").orEmpty()
                    val artifactId = repository.createArtifact(
                        sessionId = sessionId,
                        title = title,
                        type = type,
                        language = language,
                        content = content
                    )
                    createdArtifactId = artifactId
                    summary = "Artefakt yaratildi: $title"
                    buildJsonObject {
                        put("status", "created")
                        put("artifactId", artifactId)
                        put("title", title)
                        put("type", type)
                    }
                }
                "web_search" -> {
                    val query = argString(call, "query").orEmpty()
                    val result = runWebSearch(query)
                    summary = result.first
                    success = result.second
                    result.third
                }
                "fetch_webpage" -> {
                    val url = argString(call, "url").orEmpty()
                    val result = runFetchWebpage(url)
                    summary = result.first
                    success = result.second
                    result.third
                }
                "create_reminder" -> {
                    val title = argString(call, "title").orEmpty()
                    val minutes = (argInt(call, "minutesFromNow") ?: 10).coerceAtLeast(1)
                    val notes = argString(call, "notes").orEmpty()
                    val result = createReminderTool(title, minutes, notes)
                    summary = result.first
                    success = result.second
                    result.third
                }
                "list_reminders" -> {
                    val reminders = repository.getRemindersSnapshot()
                    summary = "${reminders.size} ta eslatma o'qildi"
                    val fmt = SimpleDateFormat("dd.MM HH:mm", Locale.getDefault())
                    buildJsonObject {
                        put("count", reminders.size)
                        put(
                            "reminders",
                            buildJsonArray {
                                reminders.forEach { r ->
                                    add(
                                        buildJsonObject {
                                            put("id", r.id)
                                            put("title", r.title)
                                            put("notes", r.notes)
                                            put("dueTime", fmt.format(Date(r.triggerAtMillis)))
                                            put("completed", r.isCompleted)
                                        }
                                    )
                                }
                            }
                        )
                    }
                }
                "delete_reminder" -> {
                    val id = argLong(call, "reminderId")
                    if (id != null) {
                        repository.deleteReminder(id)
                        summary = "Eslatma o'chirildi (#$id)"
                        buildJsonObject { put("status", "deleted"); put("id", id) }
                    } else {
                        success = false
                        summary = "Eslatma ID si berilmadi"
                        buildJsonObject { put("status", "invalid_id") }
                    }
                }
                "google_drive_list" -> {
                    val token = preferences.currentSettingsSnapshot().googleAccessToken
                    val q = argString(call, "query").orEmpty()
                    val res = ConnectorClients.listDriveFiles(token, q)
                    summary = res.summary
                    success = res.success
                    connectorResultToJson(res)
                }
                "google_gmail_list" -> {
                    val token = preferences.currentSettingsSnapshot().googleAccessToken
                    val q = argString(call, "query").orEmpty()
                    val res = ConnectorClients.listGmailMessages(token, q)
                    summary = res.summary
                    success = res.success
                    connectorResultToJson(res)
                }
                "google_gmail_send" -> {
                    val token = preferences.currentSettingsSnapshot().googleAccessToken
                    val to = argString(call, "to").orEmpty()
                    val subject = argString(call, "subject").orEmpty()
                    val body = argString(call, "body").orEmpty()
                    val res = ConnectorClients.sendGmailMessage(token, to, subject, body)
                    summary = res.summary
                    success = res.success
                    connectorResultToJson(res)
                }
                "google_calendar_list" -> {
                    val token = preferences.currentSettingsSnapshot().googleAccessToken
                    val res = ConnectorClients.listCalendarEvents(token)
                    summary = res.summary
                    success = res.success
                    connectorResultToJson(res)
                }
                "google_calendar_create" -> {
                    val token = preferences.currentSettingsSnapshot().googleAccessToken
                    val sum = argString(call, "summary").orEmpty()
                    val desc = argString(call, "description").orEmpty()
                    val mins = argInt(call, "minutesFromNow") ?: 60
                    val dur = argInt(call, "durationMinutes") ?: 60
                    val res = ConnectorClients.createCalendarEvent(token, sum, desc, mins, dur)
                    summary = res.summary
                    success = res.success
                    connectorResultToJson(res)
                }
                "github_list_repos" -> {
                    val s = preferences.currentSettingsSnapshot()
                    val res = ConnectorClients.listGitHubRepositories(s.githubToken, s.githubUsername)
                    summary = res.summary
                    success = res.success
                    connectorResultToJson(res)
                }
                "telegram_send_message" -> {
                    val s = preferences.currentSettingsSnapshot()
                    val text = argString(call, "text").orEmpty()
                    val chatId = argString(call, "chatId")?.takeIf { it.isNotBlank() } ?: s.telegramChatId
                    val res = ConnectorClients.sendTelegramMessage(s.telegramBotToken, chatId, text)
                    summary = res.summary
                    success = res.success
                    connectorResultToJson(res)
                }
                "trigger_webhook" -> {
                    val s = preferences.currentSettingsSnapshot()
                    val nameQuery = argString(call, "webhookName").orEmpty().trim().lowercase(Locale.getDefault())
                    val payload = argString(call, "payloadJson") ?: "{}"
                    val hook = s.webhooks.firstOrNull {
                        it.name.lowercase(Locale.getDefault()).contains(nameQuery)
                    } ?: s.webhooks.firstOrNull()
                    if (hook == null) {
                        success = false
                        summary = "Saqlangan webhook topilmadi"
                        buildJsonObject { put("status", "no_webhook") }
                    } else {
                        val res = ConnectorClients.triggerWebhook(hook, payload)
                        summary = res.summary
                        success = res.success
                        connectorResultToJson(res)
                    }
                }
                "screen_agent_status" -> {
                    val result = getScreenAgentStatus()
                    summary = result.first
                    success = result.second
                    result.third
                }
                "screen_read_elements" -> {
                    val visual = argBoolean(call, "visualAnalysis") ?: false
                    val question = argString(call, "question").orEmpty()
                    val result = readScreenElementsTool(visualAnalysis = visual, question = question)
                    summary = result.first
                    success = result.second
                    result.third
                }
                "screen_click_element" -> {
                    val idx = argInt(call, "index")
                    val text = argString(call, "text")
                    val x = argInt(call, "x")
                    val y = argInt(call, "y")
                    val result = clickScreenElementTool(idx, text, x, y)
                    summary = result.first
                    success = result.second
                    result.third
                }
                "screen_type_text" -> {
                    val text = argString(call, "text").orEmpty()
                    val idx = argInt(call, "index")
                    val hint = argString(call, "fieldHint")
                    val submit = argBoolean(call, "submit") ?: false
                    val result = typeScreenTextTool(text, idx, hint, submit)
                    summary = result.first
                    success = result.second
                    result.third
                }
                "screen_scroll" -> {
                    val dir = argString(call, "direction") ?: "down"
                    val result = scrollScreenTool(dir)
                    summary = result.first
                    success = result.second
                    result.third
                }
                "screen_global_action" -> {
                    val action = argString(call, "action") ?: "back"
                    val result = globalScreenActionTool(action)
                    summary = result.first
                    success = result.second
                    result.third
                }
                "generate_image" -> {
                    val prompt = argString(call, "prompt").orEmpty()
                    val editLast = argBoolean(call, "editLastImage") ?: false
                    val aspect = argString(call, "aspectRatio") ?: "1:1"
                    val settings = preferences.currentSettingsSnapshot()
                    val openAiKey = settings.apiKeysByProvider[AiProvider.OPENAI.id].orEmpty()
                    val res = KeylessMediaGenerators.generateOrEditImageKeyless(
                        context = context,
                        prompt = prompt,
                        sourceImagePath = if (editLast) lastActiveImagePath else null,
                        aspectHint = aspect,
                        openAiFallbackKey = openAiKey
                    )
                    success = res.success
                    summary = res.message
                    if (res.success && res.filePath != null) {
                        generatedImagePath = res.filePath
                        lastActiveImagePath = res.filePath
                    }
                    buildJsonObject {
                        put("success", res.success)
                        put("message", res.message)
                        res.displayName?.let { put("filename", it) }
                        if (res.modelUsed.isNotBlank()) put("modelUsed", res.modelUsed)
                        if (res.width > 0) put("width", res.width)
                        if (res.height > 0) put("height", res.height)
                    }
                }
                "create_export_file" -> {
                    val filename = argString(call, "filename") ?: "corex_hujjat"
                    val format = argString(call, "format") ?: "pdf"
                    val title = argString(call, "title") ?: "CoreX Hujjat"
                    val contentText = argString(call, "content").orEmpty()
                    val res = KeylessMediaGenerators.createExportFile(
                        context = context,
                        filename = filename,
                        format = format,
                        title = title,
                        content = contentText
                    )
                    success = res.success
                    summary = res.message
                    if (res.success && res.filePath != null) {
                        generatedAttachmentPath = res.filePath
                        generatedAttachmentName = res.displayName
                        generatedAttachmentMimeType = res.mimeType
                    }
                    buildJsonObject {
                        put("success", res.success)
                        put("message", res.message)
                        res.displayName?.let { put("filename", it) }
                        res.mimeType?.let { put("mimeType", it) }
                        put("sizeBytes", res.sizeBytes)
                        if (res.pageCount > 0) put("pages", res.pageCount)
                    }
                }
                "create_video" -> {
                    val title = argString(call, "title") ?: "CoreX Video"
                    val rawScenes = argString(call, "scenes").orEmpty()
                    val orientation = argString(call, "orientation") ?: "portrait"
                    val genVisuals = argBoolean(call, "generateAiVisuals") ?: false
                    val scenes = KeylessMediaGenerators.parseVideoScenesInput(rawScenes, title)
                        .mapIndexed { idx, scene ->
                            if (idx == 0 && scene.backgroundImagePath == null && lastActiveImagePath != null) {
                                scene.copy(backgroundImagePath = lastActiveImagePath)
                            } else {
                                scene
                            }
                        }
                    val res = KeylessMediaGenerators.createMp4Video(
                        context = context,
                        title = title,
                        scenes = scenes,
                        orientation = orientation,
                        generateAiVisuals = genVisuals
                    )
                    success = res.success
                    summary = res.message
                    if (res.success && res.filePath != null) {
                        generatedAttachmentPath = res.filePath
                        generatedAttachmentName = res.displayName
                        generatedAttachmentMimeType = res.mimeType
                    }
                    buildJsonObject {
                        put("success", res.success)
                        put("message", res.message)
                        res.displayName?.let { put("filename", it) }
                        put("mimeType", res.mimeType)
                        put("durationSec", res.durationSec)
                        put("sceneCount", res.sceneCount)
                        put("resolution", "${res.width}x${res.height}")
                    }
                }
                else -> {
                    success = false
                    summary = "Noma'lum vosita: ${call.name}"
                    buildJsonObject {
                        put("status", "unsupported_tool")
                        put("tool", call.name)
                    }
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Tool execution error for ${call.name}", e)
            success = false
            summary = "Xatolik: ${e.localizedMessage ?: "Bajarilmadi"}"
            buildJsonObject {
                put("status", "error")
                put("message", e.localizedMessage ?: "Execution failed")
            }
        }

        val durationMs = (System.currentTimeMillis() - startedAt).coerceAtLeast(1L)
        return ToolExecutionOutcome(
            responseJson = responseJson,
            log = ToolStepLog(
                toolName = call.name,
                summary = summary,
                durationMs = durationMs,
                success = success
            ),
            createdArtifactId = createdArtifactId,
            generatedImagePath = generatedImagePath,
            generatedAttachmentPath = generatedAttachmentPath,
            generatedAttachmentName = generatedAttachmentName,
            generatedAttachmentMimeType = generatedAttachmentMimeType
        )
    }

    private fun getDeviceStatusJson(): JsonObject {
        val batteryIntent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
        val batteryPct = if (level >= 0 && scale > 0) (level * 100) / scale else -1
        val status = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL

        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val caps = cm.getNetworkCapabilities(cm.activeNetwork)
        val networkType = when {
            caps == null -> "Offline"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Mobil internet"
            else -> "Ulangan"
        }

        val stat = StatFs(Environment.getDataDirectory().path)
        val freeGb = (stat.availableBytes / (1024.0 * 1024.0 * 1024.0))
        val totalGb = (stat.totalBytes / (1024.0 * 1024.0 * 1024.0))

        val nowFormatted = SimpleDateFormat("yyyy-MM-dd HH:mm:ss (EEEE)", Locale("uz", "UZ"))
            .format(Date())

        return buildJsonObject {
            put("localDateTime", nowFormatted)
            put("batteryPercent", batteryPct)
            put("isCharging", isCharging)
            put("network", networkType)
            put("freeStorageGb", String.format(Locale.US, "%.1f", freeGb))
            put("totalStorageGb", String.format(Locale.US, "%.1f", totalGb))
            put("deviceModel", "${Build.MANUFACTURER} ${Build.MODEL}")
            put("androidSdk", Build.VERSION.SDK_INT)
        }
    }

    private fun listInstalledApps(filter: String): Triple<String, Boolean, JsonObject> {
        val pm = context.packageManager
        val mainIntent = Intent(Intent.ACTION_MAIN, null).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val query = filter.trim().lowercase(Locale.getDefault())
        val labels = pm.queryIntentActivities(mainIntent, PackageManager.MATCH_ALL)
            .map { it.loadLabel(pm).toString() }
            .distinct()
            .filter { query.isBlank() || it.lowercase(Locale.getDefault()).contains(query) }
            .sorted()
            .take(40)

        return Triple(
            "${labels.size} ta ilova topildi",
            true,
            buildJsonObject {
                put("count", labels.size)
                put(
                    "apps",
                    buildJsonArray {
                        labels.forEach { add(JsonPrimitive(it)) }
                    }
                )
            }
        )
    }

    private suspend fun handleTimerOrAlarm(call: FunctionCallPart): Triple<String, Boolean, JsonObject> {
        val kind = argString(call, "kind") ?: "timer"
        val label = argString(call, "label") ?: "CoreX"
        return withContext(Dispatchers.Main) {
            if (kind == "alarm") {
                val hour = argInt(call, "hour") ?: 8
                val minute = argInt(call, "minute") ?: 0
                val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
                    putExtra(AlarmClock.EXTRA_HOUR, hour.coerceIn(0, 23))
                    putExtra(AlarmClock.EXTRA_MINUTES, minute.coerceIn(0, 59))
                    putExtra(AlarmClock.EXTRA_MESSAGE, label)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                if (startIntentSafely(intent)) {
                    Triple(
                        "Budilnik o'rnatildi: %02d:%02d".format(hour, minute),
                        true,
                        buildJsonObject {
                            put("status", "launched_alarm_ui")
                            put("hour", hour)
                            put("minute", minute)
                        }
                    )
                } else {
                    Triple("Soat ilovasi topilmadi", false, buildJsonObject { put("status", "no_clock_app") })
                }
            } else {
                val seconds = (argInt(call, "seconds") ?: 60).coerceAtLeast(1)
                val intent = Intent(AlarmClock.ACTION_SET_TIMER).apply {
                    putExtra(AlarmClock.EXTRA_LENGTH, seconds)
                    putExtra(AlarmClock.EXTRA_MESSAGE, label)
                    putExtra(AlarmClock.EXTRA_SKIP_UI, false)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                if (startIntentSafely(intent)) {
                    Triple(
                        "Taymer o'rnatildi: ${seconds}s",
                        true,
                        buildJsonObject {
                            put("status", "launched_timer_ui")
                            put("seconds", seconds)
                        }
                    )
                } else {
                    Triple("Taymer ilovasi topilmadi", false, buildJsonObject { put("status", "no_clock_app") })
                }
            }
        }
    }

    private suspend fun openSystemSettings(section: String): Triple<String, Boolean, JsonObject> {
        val action = when (section) {
            "wifi" -> Settings.ACTION_WIFI_SETTINGS
            "bluetooth" -> Settings.ACTION_BLUETOOTH_SETTINGS
            "sound" -> Settings.ACTION_SOUND_SETTINGS
            "display" -> Settings.ACTION_DISPLAY_SETTINGS
            "battery" -> Intent.ACTION_POWER_USAGE_SUMMARY
            "location" -> Settings.ACTION_LOCATION_SOURCE_SETTINGS
            else -> Settings.ACTION_SETTINGS
        }
        val intent = Intent(action).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
        return if (startIntentSafely(intent)) {
            Triple(
                "Sozlamalar ochildi: $section",
                true,
                buildJsonObject { put("status", "opened_settings"); put("section", section) }
            )
        } else {
            val fallback = Intent(Settings.ACTION_SETTINGS).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
            if (startIntentSafely(fallback)) {
                Triple("Umumiy sozlamalar ochildi", true, buildJsonObject { put("status", "opened_general_settings") })
            } else {
                Triple("Sozlamalarni ochib bo'lmadi", false, buildJsonObject { put("status", "failed") })
            }
        }
    }

    private suspend fun launchAppByName(appName: String): Triple<String, Boolean, JsonObject> {
        val query = appName.trim().lowercase(Locale.getDefault())
        if (query.isBlank()) {
            return Triple("Ilova nomi berilmadi", false, buildJsonObject { put("status", "empty_name") })
        }

        val currentSettings = preferences.currentSettingsSnapshot()
        val blockedKeywords = currentSettings.blockedAppKeywords
        if (blockedKeywords.any { kw -> kw.isNotBlank() && query.contains(kw.lowercase(Locale.getDefault())) }) {
            preferences.recordBlockedAttempt(appName)
            return Triple(
                "Xavfsizlik: $appName bloklangan ilovalar ro'yxatida",
                false,
                buildJsonObject {
                    put("status", "blocked_by_security_policy")
                    put("appName", appName)
                    put("reason", "Bank va to'lov ilovalari xavfsizlik sababli bloklangan.")
                }
            )
        }

        val pm = context.packageManager
        val mainIntent = Intent(Intent.ACTION_MAIN, null).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val apps = pm.queryIntentActivities(mainIntent, PackageManager.MATCH_ALL)
        val matched = apps.firstOrNull { resolve ->
            val label = resolve.loadLabel(pm).toString().lowercase(Locale.getDefault())
            val pkg = resolve.activityInfo.packageName.lowercase(Locale.getDefault())
            label.contains(query) || pkg.contains(query)
        }
        return if (matched != null) {
            val pkgName = matched.activityInfo.packageName
            val label = matched.loadLabel(pm).toString()
            val labelLower = label.lowercase(Locale.getDefault())
            val pkgLower = pkgName.lowercase(Locale.getDefault())
            if (blockedKeywords.any { kw ->
                    val k = kw.lowercase(Locale.getDefault())
                    k.isNotBlank() && (labelLower.contains(k) || pkgLower.contains(k))
                }
            ) {
                preferences.recordBlockedAttempt("$label ($pkgName)")
                return Triple(
                    "Xavfsizlik: $label bloklangan ilova",
                    false,
                    buildJsonObject {
                        put("status", "blocked_by_security_policy")
                        put("appName", label)
                        put("packageName", pkgName)
                        put("reason", "Bank va to'lov ilovalarini ochish taqiqlangan.")
                    }
                )
            }

            val launch = pm.getLaunchIntentForPackage(pkgName)?.apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (launch != null && startIntentSafely(launch)) {
                delay(650)
                Triple(
                    "Ilova ochildi: $label",
                    true,
                    buildJsonObject {
                        put("status", "launched")
                        put("appName", label)
                        put("packageName", pkgName)
                    }
                )
            } else {
                Triple(
                    "Ilovani ochib bo'lmadi: $label",
                    false,
                    buildJsonObject { put("status", "launch_failed"); put("appName", label) }
                )
            }
        } else {
            Triple(
                "Ilova topilmadi: $appName",
                false,
                buildJsonObject { put("status", "not_found"); put("query", appName) }
            )
        }
    }

    private suspend fun runWebSearch(query: String): Triple<String, Boolean, JsonObject> {
        val currentSettings = preferences.currentSettingsSnapshot()
        val outcome = webSearchClient.search(
            query = query,
            tavilyApiKey = currentSettings.tavilyApiKey,
            allowKeyless = currentSettings.keylessWebSearchEnabled
        )
        return Triple(
            "Veb-qidiruv: ${outcome.hits.size} ta natija (${outcome.providerUsed})",
            true,
            buildJsonObject {
                put("provider", outcome.providerUsed)
                put("directAnswer", outcome.directAnswer)
                put(
                    "results",
                    buildJsonArray {
                        outcome.hits.forEach { hit ->
                            add(
                                buildJsonObject {
                                    put("title", hit.title)
                                    put("url", hit.url)
                                    put("snippet", hit.snippet)
                                }
                            )
                        }
                    }
                )
            }
        )
    }

    private suspend fun runFetchWebpage(url: String): Triple<String, Boolean, JsonObject> {
        val (title, text) = webSearchClient.fetchReadablePage(url)
        return Triple(
            "Sahifa o'qildi: ${title.take(40)}",
            true,
            buildJsonObject {
                put("title", title)
                put("url", url)
                put("content", text)
            }
        )
    }

    private suspend fun createReminderTool(
        title: String,
        minutesFromNow: Int,
        notes: String
    ): Triple<String, Boolean, JsonObject> {
        if (title.isBlank()) {
            return Triple("Eslatma nomi bo'sh", false, buildJsonObject { put("status", "empty_title") })
        }
        val triggerAt = System.currentTimeMillis() + minutesFromNow.toLong() * 60_000L
        val id = repository.addReminder(title = title, notes = notes, triggerAtMillis = triggerAt)
        val formatted = SimpleDateFormat("dd.MM HH:mm", Locale.getDefault()).format(Date(triggerAt))
        return Triple(
            "Eslatma qo'yildi: $title ($formatted)",
            true,
            buildJsonObject {
                put("status", "scheduled")
                put("reminderId", id)
                put("title", title)
                put("dueTime", formatted)
            }
        )
    }

    private suspend fun openWebSearch(queryOrUrl: String): Triple<String, Boolean, JsonObject> {
        val trimmed = queryOrUrl.trim()
        val uri = if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
            Uri.parse(trimmed)
        } else {
            val encoded = URLEncoder.encode(trimmed, "UTF-8")
            Uri.parse("https://www.google.com/search?q=$encoded")
        }
        val intent = Intent(Intent.ACTION_VIEW, uri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return if (startIntentSafely(intent)) {
            Triple(
                "Brauzerda ochildi: $trimmed",
                true,
                buildJsonObject { put("status", "opened"); put("url", uri.toString()) }
            )
        } else {
            Triple("Brauzer topilmadi", false, buildJsonObject { put("status", "no_browser") })
        }
    }

    private suspend fun openMaps(destination: String): Triple<String, Boolean, JsonObject> {
        val encoded = URLEncoder.encode(destination.trim(), "UTF-8")
        val uri = Uri.parse("geo:0,0?q=$encoded")
        val intent = Intent(Intent.ACTION_VIEW, uri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return if (startIntentSafely(intent)) {
            Triple(
                "Xaritada ochildi: $destination",
                true,
                buildJsonObject { put("status", "opened_maps"); put("destination", destination) }
            )
        } else {
            openWebSearch("https://www.google.com/maps/search/?api=1&query=$encoded")
        }
    }

    private suspend fun openDialer(phoneNumber: String): Triple<String, Boolean, JsonObject> {
        val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${phoneNumber.trim()}")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return if (startIntentSafely(intent)) {
            Triple(
                "Telefon terish oynasi ochildi: $phoneNumber",
                true,
                buildJsonObject { put("status", "opened_dialer"); put("phone", phoneNumber) }
            )
        } else {
            Triple("Telefon ilovasi topilmadi", false, buildJsonObject { put("status", "no_dialer") })
        }
    }

    private suspend fun openSmsDraft(phoneNumber: String, message: String): Triple<String, Boolean, JsonObject> {
        val uri = Uri.parse("smsto:${phoneNumber.trim()}")
        val intent = Intent(Intent.ACTION_SENDTO, uri).apply {
            putExtra("sms_body", message)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return if (startIntentSafely(intent)) {
            Triple(
                "SMS oynasi tayyorlandi",
                true,
                buildJsonObject { put("status", "opened_sms"); put("phone", phoneNumber) }
            )
        } else {
            Triple("SMS ilovasi topilmadi", false, buildJsonObject { put("status", "no_sms_app") })
        }
    }

    private suspend fun openEmailDraft(
        to: String,
        subject: String,
        body: String
    ): Triple<String, Boolean, JsonObject> {
        val intent = Intent(Intent.ACTION_SENDTO).apply {
            data = Uri.parse("mailto:")
            if (to.isNotBlank()) putExtra(Intent.EXTRA_EMAIL, arrayOf(to.trim()))
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, body)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return if (startIntentSafely(intent)) {
            Triple(
                "Email oynasi tayyorlandi",
                true,
                buildJsonObject { put("status", "opened_email"); put("subject", subject) }
            )
        } else {
            Triple("Email ilovasi topilmadi", false, buildJsonObject { put("status", "no_email_app") })
        }
    }

    private suspend fun addCalendarEvent(
        title: String,
        description: String,
        location: String
    ): Triple<String, Boolean, JsonObject> {
        val intent = Intent(Intent.ACTION_INSERT).apply {
            data = CalendarContract.Events.CONTENT_URI
            putExtra(CalendarContract.Events.TITLE, title)
            if (description.isNotBlank()) putExtra(CalendarContract.Events.DESCRIPTION, description)
            if (location.isNotBlank()) putExtra(CalendarContract.Events.EVENT_LOCATION, location)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return if (startIntentSafely(intent)) {
            Triple(
                "Taqvim tadbir oynasi ochildi: $title",
                true,
                buildJsonObject { put("status", "opened_calendar"); put("title", title) }
            )
        } else {
            Triple("Taqvim ilovasi topilmadi", false, buildJsonObject { put("status", "no_calendar") })
        }
    }

    private suspend fun startIntentSafely(intent: Intent): Boolean = withContext(Dispatchers.Main) {
        try {
            context.startActivity(intent)
            true
        } catch (e: Exception) {
            Log.w(TAG, "Unable to start intent: ${intent.action}", e)
            false
        }
    }

    private suspend fun getScreenAgentStatus(): Triple<String, Boolean, JsonObject> {
        val currentSettings = preferences.currentSettingsSnapshot()
        ScreenAgentBridge.updateBlockedKeywords(currentSettings.blockedAppKeywords)
        val connected = ScreenAgentBridge.activeService() != null
        val enabledInSystem = ScreenAgentBridge.isServiceEnabled(context)
        val status = ScreenAgentBridge.status.value
        val summaryText = when {
            connected -> "Ekran agenti faol (${status.activePackageName.ifBlank { "tayyor" }})"
            enabledInSystem -> "Xizmat yoqilgan, tizim bog'lanishi kutilmoqda"
            else -> "Ekran agenti o'chirilgan — Accessibility ruxsati kerak"
        }
        return Triple(
            summaryText,
            true,
            buildJsonObject {
                put("connected", connected)
                put("enabledInSettings", enabledInSystem)
                put("activePackageName", status.activePackageName)
                put("lastActionSummary", status.lastActionSummary)
                if (!connected) {
                    put("hint", "Foydalanuvchiga Agentlar xonasi -> Ekran agenti bo'limidan Accessibility ruxsatini yoqishni ayting.")
                }
            }
        )
    }

    private suspend fun readScreenElementsTool(
        visualAnalysis: Boolean,
        question: String
    ): Triple<String, Boolean, JsonObject> {
        val currentSettings = preferences.currentSettingsSnapshot()
        ScreenAgentBridge.updateBlockedKeywords(currentSettings.blockedAppKeywords)
        val outcome = ScreenAgentBridge.readScreenElements()
        if (outcome.blockedByPolicy) {
            preferences.recordBlockedAttempt("ScreenRead: ${outcome.packageName}")
        }

        var visualNote: String? = null
        if (outcome.success && (visualAnalysis || question.isNotBlank())) {
            val (bitmap, captureErr) = ScreenAgentBridge.captureScreenshotBitmap()
            if (bitmap != null) {
                visualNote = try {
                    val promptText = question.ifBlank {
                        "Telefondagi ushbu skrinshotda nima ko'rinayotganini, asosiy tugmalar va holatni qisqacha o'zbek tilida tushuntir."
                    }
                    val visionModel = Firebase.ai.generativeModel(
                        modelName = "gemini-3.5-flash-lite",
                        generationConfig = generationConfig {
                            thinkingConfig = thinkingConfig {
                                thinkingLevel = ThinkingLevel.MINIMAL
                            }
                        }
                    )
                    val resp = withTimeout(18_000L) {
                        visionModel.generateContent(
                            content {
                                image(bitmap)
                                text(promptText)
                            }
                        )
                    }
                    resp.text?.trim()
                } catch (e: Exception) {
                    Log.w(TAG, "Visual screen analysis failed", e)
                    null
                } finally {
                    bitmap.recycle()
                }
            } else if (!captureErr.isNullOrBlank()) {
                visualNote = captureErr
            }
        }

        return Triple(
            outcome.summary,
            outcome.success,
            buildJsonObject {
                put("success", outcome.success)
                put("blockedByPolicy", outcome.blockedByPolicy)
                put("packageName", outcome.packageName)
                put("summary", outcome.summary)
                if (!visualNote.isNullOrBlank()) {
                    put("visualDescription", visualNote)
                }
                put(
                    "elements",
                    buildJsonArray {
                        outcome.elements.forEach { el ->
                            add(
                                buildJsonObject {
                                    put("index", el.index)
                                    put("class", el.className)
                                    if (el.text.isNotBlank()) put("text", el.text)
                                    if (el.contentDescription.isNotBlank()) put("desc", el.contentDescription)
                                    if (el.viewId.isNotBlank()) put("viewId", el.viewId)
                                    put("clickable", el.clickable)
                                    put("editable", el.editable)
                                    if (el.scrollable) put("scrollable", true)
                                    el.checked?.let { put("checked", it) }
                                    put("x", el.centerX)
                                    put("y", el.centerY)
                                }
                            )
                        }
                    }
                )
            }
        )
    }

    private suspend fun clickScreenElementTool(
        index: Int?,
        text: String?,
        x: Int?,
        y: Int?
    ): Triple<String, Boolean, JsonObject> {
        val currentSettings = preferences.currentSettingsSnapshot()
        ScreenAgentBridge.updateBlockedKeywords(currentSettings.blockedAppKeywords)
        val outcome = ScreenAgentBridge.clickElement(index = index, textQuery = text, x = x, y = y)
        if (outcome.blockedByPolicy) {
            preferences.recordBlockedAttempt("ScreenClick: ${outcome.packageName}")
        }
        if (outcome.success) delay(450)
        return Triple(
            outcome.message,
            outcome.success,
            buildJsonObject {
                put("success", outcome.success)
                put("blockedByPolicy", outcome.blockedByPolicy)
                put("packageName", outcome.packageName)
                put("message", outcome.message)
            }
        )
    }

    private suspend fun typeScreenTextTool(
        text: String,
        index: Int?,
        fieldHint: String?,
        submit: Boolean
    ): Triple<String, Boolean, JsonObject> {
        val currentSettings = preferences.currentSettingsSnapshot()
        ScreenAgentBridge.updateBlockedKeywords(currentSettings.blockedAppKeywords)
        val outcome = ScreenAgentBridge.typeText(
            inputText = text,
            index = index,
            fieldHint = fieldHint,
            submit = submit
        )
        if (outcome.blockedByPolicy) {
            preferences.recordBlockedAttempt("ScreenType: ${outcome.packageName}")
        }
        if (outcome.success) delay(350)
        return Triple(
            outcome.message,
            outcome.success,
            buildJsonObject {
                put("success", outcome.success)
                put("blockedByPolicy", outcome.blockedByPolicy)
                put("packageName", outcome.packageName)
                put("message", outcome.message)
            }
        )
    }

    private suspend fun scrollScreenTool(direction: String): Triple<String, Boolean, JsonObject> {
        val currentSettings = preferences.currentSettingsSnapshot()
        ScreenAgentBridge.updateBlockedKeywords(currentSettings.blockedAppKeywords)
        val outcome = ScreenAgentBridge.scrollScreen(direction)
        if (outcome.blockedByPolicy) {
            preferences.recordBlockedAttempt("ScreenScroll: ${outcome.packageName}")
        }
        if (outcome.success) delay(400)
        return Triple(
            outcome.message,
            outcome.success,
            buildJsonObject {
                put("success", outcome.success)
                put("blockedByPolicy", outcome.blockedByPolicy)
                put("message", outcome.message)
            }
        )
    }

    private suspend fun globalScreenActionTool(action: String): Triple<String, Boolean, JsonObject> {
        val outcome = ScreenAgentBridge.performGlobalAction(action)
        if (outcome.success) delay(400)
        return Triple(
            outcome.message,
            outcome.success,
            buildJsonObject {
                put("success", outcome.success)
                put("message", outcome.message)
            }
        )
    }

    private fun argString(call: FunctionCallPart, key: String): String? =
        call.args[key]?.let { (it as? JsonPrimitive)?.contentOrNull ?: it.jsonPrimitive.contentOrNull }

    private fun argInt(call: FunctionCallPart, key: String): Int? =
        call.args[key]?.let { (it as? JsonPrimitive)?.intOrNull ?: it.jsonPrimitive.intOrNull }

    private fun argLong(call: FunctionCallPart, key: String): Long? =
        call.args[key]?.let { (it as? JsonPrimitive)?.longOrNull ?: it.jsonPrimitive.longOrNull }

    private fun argBoolean(call: FunctionCallPart, key: String): Boolean? =
        call.args[key]?.let { (it as? JsonPrimitive)?.booleanOrNull ?: it.jsonPrimitive.booleanOrNull }

    private fun connectorResultToJson(res: ConnectorActionResult): JsonObject = buildJsonObject {
        put("success", res.success)
        put("summary", res.summary)
        if (res.details.isNotBlank()) put("details", res.details)
        if (res.items.isNotEmpty()) {
            put("items", buildJsonArray { res.items.forEach { add(JsonPrimitive(it)) } })
        }
    }
}
