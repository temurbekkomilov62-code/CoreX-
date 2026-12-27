package com.example.accessibility

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Rect
import android.provider.Settings
import android.text.TextUtils
import com.example.data.DEFAULT_BLOCKED_APP_KEYWORDS
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.lang.ref.WeakReference
import java.util.Locale

data class ScreenElementSnapshot(
    val index: Int,
    val className: String,
    val text: String,
    val contentDescription: String,
    val viewId: String,
    val clickable: Boolean,
    val editable: Boolean,
    val scrollable: Boolean,
    val checked: Boolean?,
    val centerX: Int,
    val centerY: Int,
    val bounds: Rect
)

data class ScreenReadOutcome(
    val success: Boolean,
    val blockedByPolicy: Boolean = false,
    val packageName: String = "",
    val elements: List<ScreenElementSnapshot> = emptyList(),
    val summary: String = ""
)

data class ScreenActionOutcome(
    val success: Boolean,
    val blockedByPolicy: Boolean = false,
    val packageName: String = "",
    val message: String
)

data class ScreenAgentStatus(
    val isServiceConnected: Boolean = false,
    val activePackageName: String = "",
    val lastActionSummary: String = "",
    val lastElementCount: Int = 0,
    val isWatching: Boolean = false,
    val watchIntervalMs: Long = 1000L,
    val watchTickCount: Int = 0,
    val lastCaptureAtMs: Long = 0L
)

object ScreenAgentBridge {
    private var serviceRef: WeakReference<CoreXAccessibilityService>? = null
    private var watchJob: Job? = null

    @Volatile
    private var blockedKeywords: List<String> = DEFAULT_BLOCKED_APP_KEYWORDS

    @Volatile
    var onBlockedAccessDetected: ((String) -> Unit)? = null

    @Volatile
    var latestElementContext: String = ""
        private set

    fun updateLatestElementContext(context: String) {
        if (context.isNotBlank()) {
            latestElementContext = context
        }
    }

    private val _status = MutableStateFlow(ScreenAgentStatus())
    val status: StateFlow<ScreenAgentStatus> = _status.asStateFlow()

    internal fun attach(service: CoreXAccessibilityService) {
        serviceRef = WeakReference(service)
        _status.value = _status.value.copy(
            isServiceConnected = true,
            lastActionSummary = "Ekran agenti faol"
        )
    }

    internal fun detach() {
        stopAutoWatch()
        serviceRef = null
        _status.value = _status.value.copy(
            isServiceConnected = false,
            isWatching = false,
            lastActionSummary = "Ekran agenti o'chirildi"
        )
    }

    fun startAutoWatch(
        scope: CoroutineScope,
        intervalMs: Long,
        onTick: ((ScreenReadOutcome) -> Unit)? = null
    ) {
        val safeInterval = intervalMs.coerceIn(500L, 2000L)
        watchJob?.cancel()
        _status.value = _status.value.copy(
            isWatching = true,
            watchIntervalMs = safeInterval
        )
        watchJob = scope.launch {
            while (isActive) {
                val svc = activeService()
                if (svc != null) {
                    val outcome = svc.captureScreenElements(maxElements = 45)
                    val now = System.currentTimeMillis()
                    if (outcome.success) {
                        latestElementContext = formatCompactScreenContext(outcome)
                    }
                    _status.value = _status.value.copy(
                        isWatching = true,
                        watchIntervalMs = safeInterval,
                        watchTickCount = _status.value.watchTickCount + 1,
                        lastCaptureAtMs = now,
                        activePackageName = outcome.packageName.ifBlank { _status.value.activePackageName },
                        lastElementCount = outcome.elements.size,
                        lastActionSummary = outcome.summary
                    )
                    onTick?.invoke(outcome)
                }
                delay(safeInterval)
            }
        }
    }

    fun stopAutoWatch() {
        watchJob?.cancel()
        watchJob = null
        _status.value = _status.value.copy(isWatching = false)
    }

    fun formatCompactScreenContext(outcome: ScreenReadOutcome, maxLines: Int = 24): String {
        if (!outcome.success || outcome.elements.isEmpty()) return ""
        val lines = outcome.elements
            .filter { it.text.isNotBlank() || it.contentDescription.isNotBlank() || it.clickable || it.editable }
            .take(maxLines)
            .map { el ->
                val label = el.text.ifBlank { el.contentDescription }.ifBlank { el.viewId }.ifBlank { el.className }
                val flags = buildList {
                    if (el.clickable) add("tap")
                    if (el.editable) add("input")
                    if (el.scrollable) add("scroll")
                }.joinToString(",")
                val suffix = if (flags.isNotBlank()) " [$flags]" else ""
                "#${el.index} $label$suffix"
            }
        return "Faol ilova: ${outcome.packageName}\nElementlar:\n${lines.joinToString("\n")}"
    }

    internal fun updateActivePackage(packageName: String) {
        if (packageName.isNotBlank()) {
            _status.value = _status.value.copy(activePackageName = packageName)
        }
    }

    internal fun recordAction(summary: String, elementCount: Int? = null) {
        _status.value = _status.value.copy(
            lastActionSummary = summary,
            lastElementCount = elementCount ?: _status.value.lastElementCount
        )
    }

    fun updateBlockedKeywords(keywords: List<String>) {
        if (keywords.isNotEmpty()) {
            blockedKeywords = keywords
        }
    }

    fun isPackageBlocked(packageName: String): Boolean {
        val lower = packageName.trim().lowercase(Locale.getDefault())
        if (lower.isBlank()) return false
        return blockedKeywords.any { kw ->
            val clean = kw.trim().lowercase(Locale.getDefault())
            clean.isNotBlank() && lower.contains(clean)
        }
    }

    fun isServiceEnabled(context: Context): Boolean {
        if (serviceRef?.get() != null) return true
        val expected = ComponentName(context, CoreXAccessibilityService::class.java).flattenToString()
        val enabledServices = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false
        val splitter = TextUtils.SimpleStringSplitter(':')
        splitter.setString(enabledServices)
        while (splitter.hasNext()) {
            val component = splitter.next()
            if (component.equals(expected, ignoreCase = true)) {
                return true
            }
        }
        return false
    }

    fun openAccessibilitySettings(context: Context): Boolean {
        return try {
            val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun activeService(): CoreXAccessibilityService? = serviceRef?.get()

    suspend fun readScreenElements(maxElements: Int = 65): ScreenReadOutcome {
        val service = activeService()
            ?: return ScreenReadOutcome(
                success = false,
                summary = "CoreX Ekran Agenti (Accessibility) yoqilmagan. Agentlar xonasidan ruxsat bering."
            )
        return service.captureScreenElements(maxElements)
    }

    suspend fun clickElement(
        index: Int? = null,
        textQuery: String? = null,
        x: Int? = null,
        y: Int? = null
    ): ScreenActionOutcome {
        val service = activeService()
            ?: return ScreenActionOutcome(
                success = false,
                message = "CoreX Ekran Agenti (Accessibility) yoqilmagan."
            )
        return service.clickElement(index = index, textQuery = textQuery, x = x, y = y)
    }

    suspend fun typeText(
        inputText: String,
        index: Int? = null,
        fieldHint: String? = null,
        submit: Boolean = false
    ): ScreenActionOutcome {
        val service = activeService()
            ?: return ScreenActionOutcome(
                success = false,
                message = "CoreX Ekran Agenti (Accessibility) yoqilmagan."
            )
        return service.typeText(
            inputText = inputText,
            index = index,
            fieldHint = fieldHint,
            submit = submit
        )
    }

    suspend fun scrollScreen(direction: String): ScreenActionOutcome {
        val service = activeService()
            ?: return ScreenActionOutcome(
                success = false,
                message = "CoreX Ekran Agenti (Accessibility) yoqilmagan."
            )
        return service.scrollScreen(direction)
    }

    suspend fun longPressElement(
        index: Int? = null,
        textQuery: String? = null,
        x: Int? = null,
        y: Int? = null,
        durationMs: Long = 750L
    ): ScreenActionOutcome {
        val service = activeService()
            ?: return ScreenActionOutcome(
                success = false,
                message = "CoreX Ekran Agenti (Accessibility) yoqilmagan."
            )
        return service.longPressElement(index, textQuery, x, y, durationMs)
    }

    suspend fun swipeCoordinates(
        x1: Float,
        y1: Float,
        x2: Float,
        y2: Float,
        durationMs: Long = 360L
    ): ScreenActionOutcome {
        val service = activeService()
            ?: return ScreenActionOutcome(
                success = false,
                message = "CoreX Ekran Agenti (Accessibility) yoqilmagan."
            )
        return service.swipeCoordinates(x1, y1, x2, y2, durationMs)
    }

    suspend fun waitForText(query: String, timeoutMs: Long = 6000L): ScreenReadOutcome {
        val service = activeService()
            ?: return ScreenReadOutcome(
                success = false,
                summary = "CoreX Ekran Agenti (Accessibility) yoqilmagan."
            )
        return service.waitForTextOnScreen(query, timeoutMs)
    }

    suspend fun performGlobalAction(action: String): ScreenActionOutcome {
        val service = activeService()
            ?: return ScreenActionOutcome(
                success = false,
                message = "CoreX Ekran Agenti (Accessibility) yoqilmagan."
            )
        return service.performGlobalActionByName(action)
    }

    suspend fun captureScreenshotBitmap(): Pair<Bitmap?, String?> {
        val service = activeService()
            ?: return null to "CoreX Ekran Agenti (Accessibility) yoqilmagan."
        return service.captureScreenshotBitmap()
    }
}
