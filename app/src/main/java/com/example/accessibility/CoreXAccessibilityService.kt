package com.example.accessibility

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.app.KeyguardManager
import android.graphics.Bitmap
import android.graphics.Path
import android.graphics.Rect
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.view.Display
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.math.max
import kotlin.math.roundToInt

private const val TAG = "CoreXAccessibility"

class CoreXAccessibilityService : AccessibilityService() {

    @Volatile
    private var latestSnapshot: List<ScreenElementSnapshot> = emptyList()

    override fun onServiceConnected() {
        super.onServiceConnected()
        ScreenAgentBridge.attach(this)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val pkg = event?.packageName?.toString().orEmpty()
        if (pkg.isNotBlank()) {
            ScreenAgentBridge.updateActivePackage(pkg)
        }
    }

    override fun onInterrupt() {
        ScreenAgentBridge.recordAction("Ekran agenti vaqtincha to'xtatildi")
    }

    override fun onDestroy() {
        super.onDestroy()
        ScreenAgentBridge.detach()
    }

    private fun checkBlockedWindow(root: AccessibilityNodeInfo?): ScreenActionOutcome? {
        val keyguard = getSystemService(KeyguardManager::class.java)
        if (keyguard?.isKeyguardLocked == true) {
            ScreenAgentBridge.recordAction("Xavfsizlik: ekran qulflangan")
            return ScreenActionOutcome(
                success = false,
                blockedByPolicy = true,
                message = "Xavfsizlik (Ultron Guard): Qurilma ekrani qulflangan. Avval telefonni oching."
            )
        }
        val pkg = root?.packageName?.toString().orEmpty()
        if (pkg.isNotBlank()) {
            ScreenAgentBridge.updateActivePackage(pkg)
        }
        if (ScreenAgentBridge.isPackageBlocked(pkg)) {
            ScreenAgentBridge.onBlockedAccessDetected?.invoke(pkg)
            ScreenAgentBridge.recordAction("Xavfsizlik: $pkg bloklangan")
            return ScreenActionOutcome(
                success = false,
                blockedByPolicy = true,
                packageName = pkg,
                message = "Xavfsizlik siyosati: '$pkg' bank/to'lov ilovasi bo'lgani uchun ekranni o'qish va bosish bloklangan."
            )
        }
        return null
    }

    suspend fun captureScreenElements(maxElements: Int = 65): ScreenReadOutcome =
        withContext(Dispatchers.Main.immediate) {
            val root = rootInActiveWindow
                ?: return@withContext ScreenReadOutcome(
                    success = false,
                    summary = "Faol oyna topilmadi. Ekranda boshqa ilova ochiq ekanligini tekshiring."
                )

            val blocked = checkBlockedWindow(root)
            if (blocked != null) {
                return@withContext ScreenReadOutcome(
                    success = false,
                    blockedByPolicy = true,
                    packageName = blocked.packageName,
                    summary = blocked.message
                )
            }

            val pkg = root.packageName?.toString().orEmpty()
            val collected = mutableListOf<ScreenElementSnapshot>()
            collectNodes(root, collected, maxElements)
            latestSnapshot = collected
            ScreenAgentBridge.recordAction("Ekran o'qildi ($pkg): ${collected.size} ta element", collected.size)

            ScreenReadOutcome(
                success = true,
                packageName = pkg,
                elements = collected,
                summary = "$pkg ekranidan ${collected.size} ta element o'qildi"
            )
        }

    private fun collectNodes(
        node: AccessibilityNodeInfo,
        out: MutableList<ScreenElementSnapshot>,
        maxElements: Int
    ) {
        if (out.size >= maxElements) return
        if (!node.isVisibleToUser) return

        val rect = Rect()
        node.getBoundsInScreen(rect)
        if (!rect.isEmpty && rect.width() > 2 && rect.height() > 2) {
            val text = node.text?.toString()?.trim().orEmpty().take(160)
            val desc = node.contentDescription?.toString()?.trim().orEmpty().take(120)
            val rawId = node.viewIdResourceName.orEmpty()
            val shortId = rawId.substringAfterLast('/', rawId).take(50)
            val clickable = node.isClickable
            val editable = node.isEditable
            val scrollable = node.isScrollable
            val isMeaningful = text.isNotBlank() || desc.isNotBlank() || editable || clickable

            if (isMeaningful) {
                val cls = node.className?.toString()?.substringAfterLast('.') ?: "View"
                out.add(
                    ScreenElementSnapshot(
                        index = out.size,
                        className = cls,
                        text = text,
                        contentDescription = desc,
                        viewId = shortId,
                        clickable = clickable,
                        editable = editable,
                        scrollable = scrollable,
                        checked = if (node.isCheckable) node.isChecked else null,
                        centerX = rect.centerX(),
                        centerY = rect.centerY(),
                        bounds = rect
                    )
                )
            }
        }

        for (i in 0 until node.childCount) {
            if (out.size >= maxElements) break
            val child = node.getChild(i) ?: continue
            collectNodes(child, out, maxElements)
        }
    }

    suspend fun clickElement(
        index: Int? = null,
        textQuery: String? = null,
        x: Int? = null,
        y: Int? = null
    ): ScreenActionOutcome = withContext(Dispatchers.Main.immediate) {
        val root = rootInActiveWindow
        val blocked = checkBlockedWindow(root)
        if (blocked != null) return@withContext blocked
        val pkg = root?.packageName?.toString().orEmpty()

        // 1. Direct coordinates tap if explicit x/y provided
        if (x != null && y != null && index == null && textQuery.isNullOrBlank()) {
            val ok = dispatchTapGesture(x.toFloat(), y.toFloat())
            val msg = if (ok) "($x, $y) nuqta bosildi" else "($x, $y) nuqtani bosib bo'lmadi"
            ScreenAgentBridge.recordAction(msg)
            return@withContext ScreenActionOutcome(success = ok, packageName = pkg, message = msg)
        }

        // 2. Resolve target snapshot by index if provided
        val snapshotMatch = if (index != null) {
            latestSnapshot.firstOrNull { it.index == index }
        } else {
            null
        }

        if (index != null && snapshotMatch == null && textQuery.isNullOrBlank()) {
            return@withContext ScreenActionOutcome(
                success = false,
                packageName = pkg,
                message = "Element #$index topilmadi. Avval screen_read_elements chaqiring."
            )
        }

        val query = textQuery?.trim().takeIf { !it.isNullOrBlank() }
            ?: snapshotMatch?.text?.takeIf { it.isNotBlank() }
            ?: snapshotMatch?.contentDescription?.takeIf { it.isNotBlank() }

        // 3. Try live accessibility node ACTION_CLICK first
        if (root != null) {
            val liveNode = findLiveNode(
                root = root,
                targetBounds = snapshotMatch?.bounds,
                query = query,
                requireEditable = false
            )
            if (liveNode != null) {
                val clickTarget = findClickableAncestor(liveNode) ?: liveNode
                val performed = clickTarget.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                if (performed) {
                    val label = query ?: snapshotMatch?.viewId ?: "#${index ?: 0}"
                    val msg = "Bosildi: $label"
                    ScreenAgentBridge.recordAction(msg)
                    return@withContext ScreenActionOutcome(success = true, packageName = pkg, message = msg)
                }
                val r = Rect()
                liveNode.getBoundsInScreen(r)
                if (!r.isEmpty) {
                    val tapOk = dispatchTapGesture(r.centerX().toFloat(), r.centerY().toFloat())
                    val label = query ?: "#${index ?: 0}"
                    val msg = if (tapOk) "Tegish orqali bosildi: $label" else "Elementni bosib bo'lmadi: $label"
                    ScreenAgentBridge.recordAction(msg)
                    return@withContext ScreenActionOutcome(success = tapOk, packageName = pkg, message = msg)
                }
            }
        }

        // 4. Fallback to cached snapshot coordinates via gesture tap
        if (snapshotMatch != null) {
            val tapOk = dispatchTapGesture(snapshotMatch.centerX.toFloat(), snapshotMatch.centerY.toFloat())
            val msg = if (tapOk) {
                "Koordinata orqali bosildi: ${snapshotMatch.text.ifBlank { snapshotMatch.className }}"
            } else {
                "Elementni bosib bo'lmadi"
            }
            ScreenAgentBridge.recordAction(msg)
            return@withContext ScreenActionOutcome(success = tapOk, packageName = pkg, message = msg)
        }

        ScreenActionOutcome(
            success = false,
            packageName = pkg,
            message = "Mos element topilmadi (${query ?: index ?: "noma'lum"})."
        )
    }

    suspend fun typeText(
        inputText: String,
        index: Int? = null,
        fieldHint: String? = null,
        submit: Boolean = false
    ): ScreenActionOutcome = withContext(Dispatchers.Main.immediate) {
        val root = rootInActiveWindow
            ?: return@withContext ScreenActionOutcome(
                success = false,
                message = "Faol oyna topilmadi."
            )
        val blocked = checkBlockedWindow(root)
        if (blocked != null) return@withContext blocked
        val pkg = root.packageName?.toString().orEmpty()

        val snapshotTarget = if (index != null) latestSnapshot.firstOrNull { it.index == index } else null
        val targetNode = findLiveNode(
            root = root,
            targetBounds = snapshotTarget?.bounds,
            query = fieldHint?.trim()?.takeIf { it.isNotBlank() },
            requireEditable = true
        ) ?: root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)?.takeIf { it.isEditable }
            ?: findFirstEditable(root)
            ?: return@withContext ScreenActionOutcome(
                success = false,
                packageName = pkg,
                message = "Ekranda matn kiritish maydoni topilmadi. Avval maydonni bosib oching."
            )

        targetNode.performAction(AccessibilityNodeInfo.ACTION_FOCUS)
        targetNode.performAction(AccessibilityNodeInfo.ACTION_CLICK)

        val args = Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, inputText)
        }
        val setOk = targetNode.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)

        if (setOk && submit && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            targetNode.performAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_IME_ENTER.id)
        }

        val msg = if (setOk) {
            "Matn kiritildi (${inputText.take(30)})"
        } else {
            "Maydonga matn yozib bo'lmadi"
        }
        ScreenAgentBridge.recordAction(msg)
        ScreenActionOutcome(success = setOk, packageName = pkg, message = msg)
    }

    suspend fun scrollScreen(direction: String): ScreenActionOutcome =
        withContext(Dispatchers.Main.immediate) {
            val root = rootInActiveWindow
            val blocked = checkBlockedWindow(root)
            if (blocked != null) return@withContext blocked
            val pkg = root?.packageName?.toString().orEmpty()

            val dm = resources.displayMetrics
            val w = dm.widthPixels.toFloat().coerceAtLeast(300f)
            val h = dm.heightPixels.toFloat().coerceAtLeast(500f)

            val (x1, y1, x2, y2) = when (direction.lowercase(Locale.US)) {
                "up" -> listOf(w * 0.5f, h * 0.28f, w * 0.5f, h * 0.78f)
                "left" -> listOf(w * 0.8f, h * 0.5f, w * 0.2f, h * 0.5f)
                "right" -> listOf(w * 0.2f, h * 0.5f, w * 0.8f, h * 0.5f)
                else -> listOf(w * 0.5f, h * 0.78f, w * 0.5f, h * 0.28f) // down (scroll forward)
            }

            val ok = dispatchSwipeGesture(x1, y1, x2, y2, 320L)
            val msg = if (ok) "Ekran aylantirildi: $direction" else "Ekranni aylantirib bo'lmadi"
            ScreenAgentBridge.recordAction(msg)
            ScreenActionOutcome(success = ok, packageName = pkg, message = msg)
        }

    suspend fun longPressElement(
        index: Int? = null,
        textQuery: String? = null,
        x: Int? = null,
        y: Int? = null,
        durationMs: Long = 750L
    ): ScreenActionOutcome = withContext(Dispatchers.Main.immediate) {
        val root = rootInActiveWindow
        val blocked = checkBlockedWindow(root)
        if (blocked != null) return@withContext blocked
        val pkg = root?.packageName?.toString().orEmpty()
        val safeDuration = durationMs.coerceIn(450L, 2500L)

        var targetX = x?.toFloat()
        var targetY = y?.toFloat()
        var label = if (x != null && y != null) "($x, $y)" else textQuery ?: "#${index ?: 0}"

        if (targetX == null || targetY == null) {
            val snap = if (index != null) latestSnapshot.firstOrNull { it.index == index } else null
            if (snap != null) {
                targetX = snap.centerX.toFloat()
                targetY = snap.centerY.toFloat()
                label = snap.text.ifBlank { snap.contentDescription.ifBlank { snap.className } }
            } else if (root != null && !textQuery.isNullOrBlank()) {
                val node = findNodeByText(root, textQuery.lowercase(Locale.getDefault()), false)
                if (node != null) {
                    val r = Rect()
                    node.getBoundsInScreen(r)
                    targetX = r.centerX().toFloat()
                    targetY = r.centerY().toFloat()
                }
            }
        }

        if (targetX == null || targetY == null) {
            return@withContext ScreenActionOutcome(
                success = false,
                packageName = pkg,
                message = "Uzoq bosish uchun element topilmadi ($label)."
            )
        }

        val ok = dispatchSwipeGesture(targetX, targetY, targetX, targetY, safeDuration)
        val msg = if (ok) "Uzoq bosildi (${safeDuration}ms): $label" else "Uzoq bosib bo'lmadi: $label"
        ScreenAgentBridge.recordAction(msg)
        ScreenActionOutcome(success = ok, packageName = pkg, message = msg)
    }

    suspend fun swipeCoordinates(
        x1: Float,
        y1: Float,
        x2: Float,
        y2: Float,
        durationMs: Long = 360L
    ): ScreenActionOutcome = withContext(Dispatchers.Main.immediate) {
        val root = rootInActiveWindow
        val blocked = checkBlockedWindow(root)
        if (blocked != null) return@withContext blocked
        val pkg = root?.packageName?.toString().orEmpty()
        val safeDuration = durationMs.coerceIn(120L, 2000L)
        val ok = dispatchSwipeGesture(x1, y1, x2, y2, safeDuration)
        val msg = if (ok) {
            "Surildi: (${x1.toInt()},${y1.toInt()}) -> (${x2.toInt()},${y2.toInt()})"
        } else {
            "Surish bajarilmadi"
        }
        ScreenAgentBridge.recordAction(msg)
        ScreenActionOutcome(success = ok, packageName = pkg, message = msg)
    }

    suspend fun waitForTextOnScreen(
        query: String,
        timeoutMs: Long = 6000L
    ): ScreenReadOutcome {
        val clean = query.trim().lowercase(Locale.getDefault())
        val safeTimeout = timeoutMs.coerceIn(1000L, 15_000L)
        val deadline = System.currentTimeMillis() + safeTimeout
        while (System.currentTimeMillis() < deadline) {
            val read = captureScreenElements(maxElements = 80)
            if (read.blockedByPolicy) return read
            val hits = read.elements.filter {
                it.text.lowercase(Locale.getDefault()).contains(clean) ||
                    it.contentDescription.lowercase(Locale.getDefault()).contains(clean) ||
                    it.viewId.lowercase(Locale.getDefault()).contains(clean)
            }
            if (hits.isNotEmpty()) {
                return ScreenReadOutcome(
                    success = true,
                    packageName = read.packageName,
                    elements = hits,
                    summary = "'$query' ekranda topildi (${hits.size} ta mos element)"
                )
            }
            delay(450L)
        }
        return ScreenReadOutcome(
            success = false,
            summary = "'$query' ${safeTimeout / 1000}s ichida ekranda paydo bo'lmadi."
        )
    }

    suspend fun performGlobalActionByName(action: String): ScreenActionOutcome =
        withContext(Dispatchers.Main.immediate) {
            val code = when (action.lowercase(Locale.US)) {
                "back" -> GLOBAL_ACTION_BACK
                "home" -> GLOBAL_ACTION_HOME
                "recents" -> GLOBAL_ACTION_RECENTS
                "notifications" -> GLOBAL_ACTION_NOTIFICATIONS
                "quick_settings" -> GLOBAL_ACTION_QUICK_SETTINGS
                "screenshot" -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) GLOBAL_ACTION_TAKE_SCREENSHOT else GLOBAL_ACTION_BACK
                else -> GLOBAL_ACTION_BACK
            }
            val ok = performGlobalAction(code)
            val msg = if (ok) "Tizim tugmasi bajarildi: $action" else "Tizim harakati bajarilmadi: $action"
            ScreenAgentBridge.recordAction(msg)
            ScreenActionOutcome(success = ok, message = msg)
        }

    suspend fun captureScreenshotBitmap(): Pair<Bitmap?, String?> =
        withContext(Dispatchers.Main.immediate) {
            val root = rootInActiveWindow
            val blocked = checkBlockedWindow(root)
            if (blocked != null) return@withContext null to blocked.message

            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
                return@withContext null to "Vizual skrinshot olish Android 11+ qurilmalarda qo'llab-quvvatlanadi; element daraxti o'qildi."
            }

            suspendCancellableCoroutine<Pair<Bitmap?, String?>> { cont ->
                try {
                    takeScreenshot(
                        Display.DEFAULT_DISPLAY,
                        mainExecutor,
                        object : TakeScreenshotCallback {
                            override fun onSuccess(screenshot: ScreenshotResult) {
                                val buffer = screenshot.hardwareBuffer
                                val bitmap = try {
                                    val hwBitmap = Bitmap.wrapHardwareBuffer(buffer, screenshot.colorSpace)
                                    val swBitmap = hwBitmap?.copy(Bitmap.Config.ARGB_8888, false)
                                    hwBitmap?.recycle()
                                    swBitmap?.let { downscaleBitmap(it, 1080) }
                                } catch (e: Exception) {
                                    Log.w(TAG, "Screenshot bitmap decode failed", e)
                                    null
                                } finally {
                                    buffer.close()
                                }
                                if (cont.isActive) {
                                    cont.resume(bitmap to if (bitmap == null) "Skrinshot dekodlashda xatolik" else null)
                                }
                            }

                            override fun onFailure(errorCode: Int) {
                                if (cont.isActive) {
                                    cont.resume(null to "Skrinshot olinmadi (kod: $errorCode)")
                                }
                            }
                        }
                    )
                } catch (e: Exception) {
                    Log.w(TAG, "takeScreenshot failed", e)
                    if (cont.isActive) {
                        cont.resume(null to (e.localizedMessage ?: "Skrinshot xatosi"))
                    }
                }
            }
        }

    private fun downscaleBitmap(src: Bitmap, maxDim: Int): Bitmap {
        val largest = max(src.width, src.height)
        if (largest <= maxDim) return src
        val ratio = maxDim.toFloat() / largest.toFloat()
        val w = (src.width * ratio).roundToInt().coerceAtLeast(1)
        val h = (src.height * ratio).roundToInt().coerceAtLeast(1)
        val scaled = Bitmap.createScaledBitmap(src, w, h, true)
        if (scaled != src) src.recycle()
        return scaled
    }

    private fun findLiveNode(
        root: AccessibilityNodeInfo,
        targetBounds: Rect?,
        query: String?,
        requireEditable: Boolean
    ): AccessibilityNodeInfo? {
        if (targetBounds != null) {
            val byBounds = findNodeByBounds(root, targetBounds, requireEditable)
            if (byBounds != null) return byBounds
        }
        if (!query.isNullOrBlank()) {
            val lower = query.lowercase(Locale.getDefault())
            return findNodeByText(root, lower, requireEditable)
        }
        return null
    }

    private fun findNodeByBounds(
        node: AccessibilityNodeInfo,
        target: Rect,
        requireEditable: Boolean
    ): AccessibilityNodeInfo? {
        val rect = Rect()
        node.getBoundsInScreen(rect)
        if (rect == target && (!requireEditable || node.isEditable)) {
            return node
        }
        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            val hit = findNodeByBounds(child, target, requireEditable)
            if (hit != null) return hit
        }
        return null
    }

    private fun findNodeByText(
        node: AccessibilityNodeInfo,
        queryLower: String,
        requireEditable: Boolean
    ): AccessibilityNodeInfo? {
        if (node.isVisibleToUser && (!requireEditable || node.isEditable)) {
            val text = node.text?.toString()?.lowercase(Locale.getDefault()).orEmpty()
            val desc = node.contentDescription?.toString()?.lowercase(Locale.getDefault()).orEmpty()
            val id = node.viewIdResourceName?.lowercase(Locale.getDefault()).orEmpty()
            if (text.contains(queryLower) || desc.contains(queryLower) || id.contains(queryLower)) {
                return node
            }
        }
        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            val hit = findNodeByText(child, queryLower, requireEditable)
            if (hit != null) return hit
        }
        return null
    }

    private fun findFirstEditable(node: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        if (node.isVisibleToUser && node.isEditable) return node
        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            val hit = findFirstEditable(child)
            if (hit != null) return hit
        }
        return null
    }

    private fun findClickableAncestor(node: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        var cur: AccessibilityNodeInfo? = node
        var depth = 0
        while (cur != null && depth < 5) {
            if (cur.isClickable) return cur
            cur = cur.parent
            depth++
        }
        return null
    }

    private suspend fun dispatchTapGesture(x: Float, y: Float): Boolean =
        dispatchSwipeGesture(x, y, x, y, 55L)

    private suspend fun dispatchSwipeGesture(
        x1: Float,
        y1: Float,
        x2: Float,
        y2: Float,
        durationMs: Long
    ): Boolean = suspendCancellableCoroutine { cont ->
        val path = Path().apply {
            moveTo(x1, y1)
            if (x1 != x2 || y1 != y2) {
                lineTo(x2, y2)
            }
        }
        val stroke = GestureDescription.StrokeDescription(path, 0L, durationMs.coerceAtLeast(30L))
        val gesture = GestureDescription.Builder().addStroke(stroke).build()
        val dispatched = dispatchGesture(
            gesture,
            object : GestureResultCallback() {
                override fun onCompleted(gestureDescription: GestureDescription?) {
                    if (cont.isActive) cont.resume(true)
                }

                override fun onCancelled(gestureDescription: GestureDescription?) {
                    if (cont.isActive) cont.resume(false)
                }
            },
            null
        )
        if (!dispatched && cont.isActive) {
            cont.resume(false)
        }
    }
}
