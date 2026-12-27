package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R
import com.example.ui.ACTION_COREX_NEW_CHAT
import com.example.ui.ACTION_COREX_STUDIO
import com.example.ui.ACTION_COREX_VOICE

class CoreXWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        for (appWidgetId in appWidgetIds) {
            updateWidget(context, appWidgetManager, appWidgetId)
        }
    }

    private fun updateWidget(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int
    ) {
        val views = RemoteViews(context.packageName, R.layout.widget_corex_quick)

        views.setOnClickPendingIntent(
            R.id.widget_root_bar,
            buildActionIntent(context, ACTION_COREX_NEW_CHAT, requestCode = 101)
        )
        views.setOnClickPendingIntent(
            R.id.widget_btn_studio,
            buildActionIntent(context, ACTION_COREX_STUDIO, requestCode = 102)
        )
        views.setOnClickPendingIntent(
            R.id.widget_btn_voice,
            buildActionIntent(context, ACTION_COREX_VOICE, requestCode = 103)
        )

        appWidgetManager.updateAppWidget(appWidgetId, views)
    }

    private fun buildActionIntent(
        context: Context,
        action: String,
        requestCode: Int
    ): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            this.action = action
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
