package com.example.accessibility

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import java.util.Locale

/**
 * Lightweight, draggable system-wide floating indicator pill for CoreX Screen Agent.
 * Only displayed when the user explicitly grants SYSTEM_ALERT_WINDOW and enables
 * both auto-watch and the overlay indicator. Always non-focusable so it never
 * interferes with touches in other apps, and provides a clear one-tap stop button.
 */
object ScreenAgentOverlayController {
    private val mainHandler = Handler(Looper.getMainLooper())
    private var windowManager: WindowManager? = null
    private var overlayView: View? = null
    private var labelView: TextView? = null
    private var layoutParams: WindowManager.LayoutParams? = null

    fun canDrawOverlays(context: Context): Boolean {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.M || Settings.canDrawOverlays(context)
    }

    fun openOverlayPermissionSettings(context: Context) {
        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:${context.packageName}")
            )
        } else {
            Intent(Settings.ACTION_SETTINGS)
        }.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(intent)
        } catch (_: Exception) {
            try {
                context.startActivity(
                    Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            } catch (_: Exception) {
                // Ignore if device has no settings handler
            }
        }
    }

    fun showOrUpdate(
        context: Context,
        intervalMs: Long,
        tickCount: Int,
        onStopRequested: () -> Unit
    ) {
        val appCtx = context.applicationContext
        if (!canDrawOverlays(appCtx)) {
            hide()
            return
        }
        mainHandler.post {
            val seconds = String.format(Locale.US, "%.1fs", intervalMs.coerceIn(500L, 2000L) / 1000f)
            val labelText = if (tickCount > 0) "CoreX • $seconds • #$tickCount" else "CoreX • $seconds"

            if (overlayView != null && labelView != null) {
                labelView?.text = labelText
                return@post
            }

            try {
                val wm = appCtx.getSystemService(Context.WINDOW_SERVICE) as WindowManager
                windowManager = wm

                val dp = { v: Int ->
                    TypedValue.applyDimension(
                        TypedValue.COMPLEX_UNIT_DIP,
                        v.toFloat(),
                        appCtx.resources.displayMetrics
                    ).toInt()
                }

                val container = LinearLayout(appCtx).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(dp(12), dp(6), dp(6), dp(6))
                    elevation = dp(6).toFloat()
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.RECTANGLE
                        cornerRadius = dp(24).toFloat()
                        setColor(Color.parseColor("#E60F172A"))
                        setStroke(dp(1), Color.parseColor("#8038BDF8"))
                    }
                }

                val dot = View(appCtx).apply {
                    val size = dp(8)
                    layoutParams = LinearLayout.LayoutParams(size, size).apply {
                        marginEnd = dp(8)
                    }
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.OVAL
                        setColor(Color.parseColor("#22C55E"))
                    }
                }

                val label = TextView(appCtx).apply {
                    text = labelText
                    setTextColor(Color.WHITE)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                    maxLines = 1
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply {
                        marginEnd = dp(8)
                    }
                }

                val stopBtn = TextView(appCtx).apply {
                    text = "✕"
                    contentDescription = "Ekran kuzatishni to'xtatish"
                    setTextColor(Color.parseColor("#F87171"))
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                    gravity = Gravity.CENTER
                    val minSize = dp(32)
                    layoutParams = LinearLayout.LayoutParams(minSize, minSize)
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.OVAL
                        setColor(Color.parseColor("#33F87171"))
                    }
                    setOnClickListener {
                        onStopRequested()
                        hide()
                    }
                }

                container.addView(dot)
                container.addView(label)
                container.addView(stopBtn)

                val overlayType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                } else {
                    @Suppress("DEPRECATION")
                    WindowManager.LayoutParams.TYPE_PHONE
                }

                val params = WindowManager.LayoutParams(
                    WindowManager.LayoutParams.WRAP_CONTENT,
                    WindowManager.LayoutParams.WRAP_CONTENT,
                    overlayType,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                        WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                    PixelFormat.TRANSLUCENT
                ).apply {
                    gravity = Gravity.TOP or Gravity.START
                    x = dp(16)
                    y = dp(96)
                }

                attachDragListener(container, params, wm)
                wm.addView(container, params)
                overlayView = container
                labelView = label
                layoutParams = params
            } catch (_: Exception) {
                hideInternal()
            }
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun attachDragListener(
        view: View,
        params: WindowManager.LayoutParams,
        wm: WindowManager
    ) {
        var initialX = 0
        var initialY = 0
        var initialTouchX = 0f
        var initialTouchY = 0f
        view.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = params.x
                    initialY = params.y
                    initialTouchX = event.rawX
                    initialTouchY = event.rawY
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    params.x = initialX + (event.rawX - initialTouchX).toInt()
                    params.y = initialY + (event.rawY - initialTouchY).toInt()
                    try {
                        wm.updateViewLayout(view, params)
                    } catch (_: Exception) {
                        // View already detached
                    }
                    true
                }
                else -> false
            }
        }
    }

    fun hide() {
        mainHandler.post { hideInternal() }
    }

    private fun hideInternal() {
        val view = overlayView
        val wm = windowManager
        overlayView = null
        labelView = null
        layoutParams = null
        if (view != null && wm != null) {
            try {
                wm.removeView(view)
            } catch (_: Exception) {
                // Already removed
            }
        }
    }
}
