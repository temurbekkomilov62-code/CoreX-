package com.example.ai

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.util.Log
import com.example.accessibility.ScreenAgentBridge
import com.example.data.PreferencesRepository
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.json.JSONArray
import java.util.Locale
import java.util.TimeZone

private const val SCREEN_DIAG_TAG = "UltronScreenDiag"

/**
 * SkyDive Screen Agent tool handlers and device hardware diagnostics extracted
 * from [UltronToolExecutor] to keep tool execution modular and maintainable.
 */
internal class UltronScreenAndDiagnostics(
    private val context: Context,
    private val preferences: PreferencesRepository
) {
    suspend fun getScreenAgentStatus(): Triple<String, Boolean, JsonObject> {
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

    suspend fun readScreenElementsTool(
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
                    Log.w(SCREEN_DIAG_TAG, "Visual screen analysis failed", e)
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

    suspend fun clickScreenElementTool(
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

    suspend fun typeScreenTextTool(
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

    suspend fun scrollScreenTool(direction: String): Triple<String, Boolean, JsonObject> {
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

    suspend fun globalScreenActionTool(action: String): Triple<String, Boolean, JsonObject> {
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

    suspend fun runScreenMacroTool(stepsJson: String): Triple<String, Boolean, JsonObject> {
        val currentSettings = preferences.currentSettingsSnapshot()
        ScreenAgentBridge.updateBlockedKeywords(currentSettings.blockedAppKeywords)
        val arr = runCatching { JSONArray(stepsJson) }.getOrElse {
            return Triple(
                "Makro JSON noto'g'ri",
                false,
                buildJsonObject { put("success", false); put("error", "stepsJson yaroqli JSON massiv bo'lishi kerak") }
            )
        }
        val logs = mutableListOf<String>()
        var allOk = true
        val maxSteps = arr.length().coerceAtMost(12)
        for (i in 0 until maxSteps) {
            val step = arr.optJSONObject(i) ?: continue
            val act = step.optString("action").lowercase(Locale.US)
            val resMsg: String
            val ok: Boolean
            when (act) {
                "click" -> {
                    val out = ScreenAgentBridge.clickElement(
                        index = if (step.has("index")) step.optInt("index") else null,
                        textQuery = step.optString("text").takeIf { it.isNotBlank() },
                        x = if (step.has("x")) step.optInt("x") else null,
                        y = if (step.has("y")) step.optInt("y") else null
                    )
                    ok = out.success; resMsg = out.message
                    if (out.blockedByPolicy) {
                        logs.add("${i + 1}. BLOKLANDI: $resMsg")
                        allOk = false
                        break
                    }
                }
                "long_press" -> {
                    val out = ScreenAgentBridge.longPressElement(
                        index = if (step.has("index")) step.optInt("index") else null,
                        textQuery = step.optString("text").takeIf { it.isNotBlank() },
                        x = if (step.has("x")) step.optInt("x") else null,
                        y = if (step.has("y")) step.optInt("y") else null,
                        durationMs = step.optLong("durationMs", 750L)
                    )
                    ok = out.success; resMsg = out.message
                    if (out.blockedByPolicy) {
                        logs.add("${i + 1}. BLOKLANDI: $resMsg")
                        allOk = false
                        break
                    }
                }
                "type" -> {
                    val out = ScreenAgentBridge.typeText(
                        inputText = step.optString("text"),
                        index = if (step.has("index")) step.optInt("index") else null,
                        fieldHint = step.optString("fieldHint").takeIf { it.isNotBlank() },
                        submit = step.optBoolean("submit", false)
                    )
                    ok = out.success; resMsg = out.message
                    if (out.blockedByPolicy) {
                        logs.add("${i + 1}. BLOKLANDI: $resMsg")
                        allOk = false
                        break
                    }
                }
                "scroll" -> {
                    val out = ScreenAgentBridge.scrollScreen(step.optString("direction", "down"))
                    ok = out.success; resMsg = out.message
                }
                "wait_for" -> {
                    val out = ScreenAgentBridge.waitForText(
                        query = step.optString("text"),
                        timeoutMs = step.optLong("timeoutMs", 5000L)
                    )
                    ok = out.success; resMsg = out.summary
                    if (out.blockedByPolicy) {
                        logs.add("${i + 1}. BLOKLANDI: $resMsg")
                        allOk = false
                        break
                    }
                }
                "global" -> {
                    val out = ScreenAgentBridge.performGlobalAction(step.optString("key", "back"))
                    ok = out.success; resMsg = out.message
                }
                "delay" -> {
                    val ms = step.optLong("ms", 500L).coerceIn(100L, 4000L)
                    delay(ms)
                    ok = true; resMsg = "Kutildi: ${ms}ms"
                }
                else -> {
                    ok = false; resMsg = "Noma'lum qadam: $act"
                }
            }
            logs.add("${i + 1}. [$act] $resMsg")
            if (!ok) {
                allOk = false
                break
            }
            delay(300L)
        }
        val summary = "Makro (${logs.size}/$maxSteps qadam): " + if (allOk) "bajarildi" else "to'xtatildi"
        return Triple(
            summary,
            allOk,
            buildJsonObject {
                put("success", allOk)
                put("stepsExecuted", logs.size)
                put("logs", buildJsonArray { logs.forEach { add(JsonPrimitive(it)) } })
            }
        )
    }

    fun getDeviceDiagnosticsJson(): JsonObject {
        val am = context.getSystemService(ActivityManager::class.java)
        val memInfo = ActivityManager.MemoryInfo()
        am?.getMemoryInfo(memInfo)
        val totalRamMb = memInfo.totalMem / (1024L * 1024L)
        val availRamMb = memInfo.availMem / (1024L * 1024L)
        val dm = context.resources.displayMetrics
        val battery = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val tempC = (battery?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0) / 10.0
        val voltageMv = battery?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0) ?: 0
        val statFs = runCatching { StatFs(Environment.getDataDirectory().path) }.getOrNull()
        val freeGb = statFs?.let { (it.availableBytes / (1024.0 * 1024.0 * 1024.0)) } ?: 0.0
        val totalGb = statFs?.let { (it.totalBytes / (1024.0 * 1024.0 * 1024.0)) } ?: 0.0

        return buildJsonObject {
            put("model", "${Build.MANUFACTURER} ${Build.MODEL}")
            put("androidVersion", "${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})")
            put("cpuCores", Runtime.getRuntime().availableProcessors())
            put("ramTotalMb", totalRamMb)
            put("ramFreeMb", availRamMb)
            put("storageFreeGb", String.format(Locale.US, "%.1f", freeGb))
            put("storageTotalGb", String.format(Locale.US, "%.1f", totalGb))
            put("batteryTempC", tempC)
            put("batteryVoltageMv", voltageMv)
            put("screenPx", "${dm.widthPixels}x${dm.heightPixels}")
            put("locale", Locale.getDefault().toLanguageTag())
            put("timezone", TimeZone.getDefault().id)
        }
    }
}
