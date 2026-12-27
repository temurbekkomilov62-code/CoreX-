package com.example.briefing

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.data.PreferencesRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class BriefingReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pendingResult = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val prefs = PreferencesRepository(appContext)
                val settings = prefs.currentSettingsSnapshot()
                if (settings.morningBriefingEnabled) {
                    val summary = MorningBriefingManager.generateAndSaveBriefing(appContext, prefs)
                    MorningBriefingManager.showBriefingNotification(appContext, summary)
                    MorningBriefingManager.scheduleDailyBriefing(
                        appContext,
                        settings.morningBriefingTime,
                        true
                    )
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
