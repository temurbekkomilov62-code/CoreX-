package com.example.briefing

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.ai.WebSearchClient
import com.example.connectors.ConnectorClients
import com.example.data.AppLanguage
import com.example.data.PreferencesRepository
import com.example.data.UserSettings
import com.example.data.ZiyoDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

private const val TAG = "MorningBriefingManager"

object MorningBriefingManager {
    private const val CHANNEL_ID = "corex_briefing"
    private const val NOTIFICATION_ID = 4080
    private const val REQUEST_CODE = 4080

    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "CoreX Ertalabki Brifing",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Kunlik ob-havo, eslatmalar va yangiliklar brifingi"
            }
            val nm = context.getSystemService(NotificationManager::class.java)
            nm?.createNotificationChannel(channel)
        }
    }

    fun scheduleDailyBriefing(context: Context, timeHHMM: String, enabled: Boolean) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(context, BriefingReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        if (!enabled) {
            alarmManager.cancel(pendingIntent)
            return
        }

        val parts = timeHHMM.split(":")
        val hour = parts.getOrNull(0)?.toIntOrNull()?.coerceIn(0, 23) ?: 8
        val minute = parts.getOrNull(1)?.toIntOrNull()?.coerceIn(0, 59) ?: 0

        val target = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= System.currentTimeMillis()) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
        }

        try {
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                target.timeInMillis,
                pendingIntent
            )
        } catch (e: Exception) {
            Log.e(TAG, "Failed to schedule daily briefing", e)
        }
    }

    suspend fun generateAndSaveBriefing(
        context: Context,
        preferences: PreferencesRepository
    ): String = withContext(Dispatchers.IO) {
        val settings = preferences.currentSettingsSnapshot()
        val lang = settings.appLanguage
        val city = settings.morningBriefingCity.ifBlank { "Tashkent" }

        val weatherLine = fetchWeatherLine(city, lang)
        val remindersLine = fetchRemindersLine(context, lang)
        val newsLine = if (settings.morningBriefingNewsEnabled) {
            fetchNewsSnippet(settings, lang)
        } else {
            null
        }
        val workspaceLine = if (settings.googleWorkspaceConnected && settings.googleAccessToken.isNotBlank()) {
            val calRes = ConnectorClients.listCalendarEvents(settings.googleAccessToken, maxResults = 4)
            val mailRes = ConnectorClients.listGmailMessages(settings.googleAccessToken, query = "in:inbox")
            buildString {
                if (calRes.success && calRes.items.isNotEmpty()) {
                    appendLine("Taqvim (Google Calendar):")
                    calRes.items.take(3).forEach { appendLine("• $it") }
                }
                if (mailRes.success && mailRes.items.isNotEmpty()) {
                    if (isNotEmpty()) appendLine()
                    appendLine("Gmail:")
                    mailRes.items.take(3).forEach { appendLine("• $it") }
                }
            }.trim().takeIf { it.isNotBlank() }
        } else {
            null
        }

        val dateStr = SimpleDateFormat("dd.MM.yyyy", Locale.getDefault()).format(Date())
        val summary = buildString {
            val header = when (lang) {
                AppLanguage.UZ -> "Kunlik brifing ($dateStr)"
                AppLanguage.RU -> "Утренний брифинг ($dateStr)"
                AppLanguage.EN -> "Daily Briefing ($dateStr)"
            }
            appendLine(header)
            appendLine()
            appendLine(weatherLine)
            if (!workspaceLine.isNullOrBlank()) {
                appendLine()
                appendLine(workspaceLine)
            }
            appendLine()
            appendLine(remindersLine)
            if (!newsLine.isNullOrBlank()) {
                appendLine()
                appendLine(newsLine)
            }
        }.trim()

        preferences.saveLatestBriefing(summary)
        summary
    }

    fun showBriefingNotification(context: Context, summary: String) {
        ensureChannel(context)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentIntent = PendingIntent.getActivity(
            context,
            NOTIFICATION_ID,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("CoreX • Ertalabki brifing")
            .setContentText(summary.lineSequence().drop(2).firstOrNull()?.take(80) ?: "Bugungi rejalaringiz tayyor")
            .setStyle(NotificationCompat.BigTextStyle().bigText(summary))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(contentIntent)
            .build()

        NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
    }

    private fun fetchWeatherLine(city: String, lang: AppLanguage): String {
        return try {
            val encodedCity = URLEncoder.encode(city, "UTF-8")
            val geoUrl = "https://geocoding-api.open-meteo.com/v1/search?name=$encodedCity&count=1&language=en&format=json"
            val geoReq = Request.Builder().url(geoUrl).header("User-Agent", "CoreX/1.0").build()
            val geoBody = client.newCall(geoReq).execute().use { resp ->
                if (!resp.isSuccessful) return@use ""
                resp.body?.string().orEmpty()
            }
            val results = JSONObject(geoBody).optJSONArray("results")
            if (results == null || results.length() == 0) {
                return when (lang) {
                    AppLanguage.UZ -> "Ob-havo ($city): Shahar topilmadi."
                    AppLanguage.RU -> "Погода ($city): Город не найден."
                    AppLanguage.EN -> "Weather ($city): City not found."
                }
            }
            val first = results.getJSONObject(0)
            val resolvedName = first.optString("name", city)
            val lat = first.getDouble("latitude")
            val lon = first.getDouble("longitude")

            val weatherUrl =
                "https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon" +
                    "&current=temperature_2m,apparent_temperature,weather_code,wind_speed_10m" +
                    "&daily=temperature_2m_max,temperature_2m_min,precipitation_probability_max&timezone=auto"
            val wReq = Request.Builder().url(weatherUrl).header("User-Agent", "CoreX/1.0").build()
            val wBody = client.newCall(wReq).execute().use { resp ->
                if (!resp.isSuccessful) return@use ""
                resp.body?.string().orEmpty()
            }
            val wJson = JSONObject(wBody)
            val current = wJson.getJSONObject("current")
            val temp = current.optDouble("temperature_2m", 0.0)
            val wind = current.optDouble("wind_speed_10m", 0.0)
            val code = current.optInt("weather_code", 0)
            val daily = wJson.optJSONObject("daily")
            val tMax = daily?.optJSONArray("temperature_2m_max")?.optDouble(0, temp) ?: temp
            val tMin = daily?.optJSONArray("temperature_2m_min")?.optDouble(0, temp) ?: temp
            val rainProb = daily?.optJSONArray("precipitation_probability_max")?.optInt(0, 0) ?: 0
            val desc = weatherCodeLabel(code, lang)

            when (lang) {
                AppLanguage.UZ ->
                    "Ob-havo ($resolvedName): ${temp.toInt()}°C ($desc), min ${tMin.toInt()}°C / max ${tMax.toInt()}°C, shamol ${wind.toInt()} km/s, yog'ingarchilik $rainProb%"
                AppLanguage.RU ->
                    "Погода ($resolvedName): ${temp.toInt()}°C ($desc), мин ${tMin.toInt()}°C / макс ${tMax.toInt()}°C, ветер ${wind.toInt()} км/ч, осадки $rainProb%"
                AppLanguage.EN ->
                    "Weather ($resolvedName): ${temp.toInt()}°C ($desc), min ${tMin.toInt()}°C / max ${tMax.toInt()}°C, wind ${wind.toInt()} km/h, precip $rainProb%"
            }
        } catch (e: Exception) {
            Log.w(TAG, "Weather fetch failed", e)
            when (lang) {
                AppLanguage.UZ -> "Ob-havo ($city): Internet aloqasi orqali olishda xatolik."
                AppLanguage.RU -> "Погода ($city): Не удалось загрузить данные."
                AppLanguage.EN -> "Weather ($city): Unable to fetch forecast."
            }
        }
    }

    private suspend fun fetchRemindersLine(context: Context, lang: AppLanguage): String {
        val db = ZiyoDatabase.getInstance(context)
        val pending = db.reminderDao().getAllSnapshot().filter { !it.isCompleted }
        if (pending.isEmpty()) {
            return when (lang) {
                AppLanguage.UZ -> "Reja va eslatmalar: Hozircha faol eslatmalar yo'q."
                AppLanguage.RU -> "Напоминания и планы: Активных напоминаний пока нет."
                AppLanguage.EN -> "Reminders & Plan: No active reminders yet."
            }
        }
        val fmt = SimpleDateFormat("dd.MM HH:mm", Locale.getDefault())
        val itemsText = pending.take(5).joinToString("\n") { r ->
            "• ${r.title} (${fmt.format(Date(r.triggerAtMillis))})"
        }
        val title = when (lang) {
            AppLanguage.UZ -> "Faol eslatmalar (${pending.size}):"
            AppLanguage.RU -> "Активные напоминания (${pending.size}):"
            AppLanguage.EN -> "Active reminders (${pending.size}):"
        }
        return "$title\n$itemsText"
    }

    private suspend fun fetchNewsSnippet(settings: UserSettings, lang: AppLanguage): String? {
        if (!settings.keylessWebSearchEnabled && settings.tavilyApiKey.isBlank()) return null
        return try {
            val query = when (lang) {
                AppLanguage.UZ -> "bugungi asosiy texnologiya va dunyo yangiliklari"
                AppLanguage.RU -> "главные мировые и технологические новости сегодня"
                AppLanguage.EN -> "top world and technology news today"
            }
            val result = WebSearchClient().search(
                query = query,
                tavilyApiKey = settings.tavilyApiKey,
                allowKeyless = settings.keylessWebSearchEnabled
            )
            if (result.hits.isEmpty()) return null
            val header = when (lang) {
                AppLanguage.UZ -> "Qisqa yangiliklar:"
                AppLanguage.RU -> "Короткие новости:"
                AppLanguage.EN -> "News Highlights:"
            }
            val lines = result.hits.take(3).joinToString("\n") { item ->
                "• ${item.title}: ${item.snippet.take(120)}"
            }
            "$header\n$lines"
        } catch (_: Exception) {
            null
        }
    }

    private fun weatherCodeLabel(code: Int, lang: AppLanguage): String = when (code) {
        0 -> when (lang) {
            AppLanguage.UZ -> "Ochiq osmon"
            AppLanguage.RU -> "Ясно"
            AppLanguage.EN -> "Clear sky"
        }
        in 1..3 -> when (lang) {
            AppLanguage.UZ -> "Qisman bulutli"
            AppLanguage.RU -> "Переменная облачность"
            AppLanguage.EN -> "Partly cloudy"
        }
        in 45..48 -> when (lang) {
            AppLanguage.UZ -> "Tuman"
            AppLanguage.RU -> "Туман"
            AppLanguage.EN -> "Fog"
        }
        in 51..67, in 80..82 -> when (lang) {
            AppLanguage.UZ -> "Yomg'ir"
            AppLanguage.RU -> "Дождь"
            AppLanguage.EN -> "Rain"
        }
        in 71..77, in 85..86 -> when (lang) {
            AppLanguage.UZ -> "Qor"
            AppLanguage.RU -> "Снег"
            AppLanguage.EN -> "Snow"
        }
        in 95..99 -> when (lang) {
            AppLanguage.UZ -> "Momaqaldiroq"
            AppLanguage.RU -> "Гроза"
            AppLanguage.EN -> "Thunderstorm"
        }
        else -> when (lang) {
            AppLanguage.UZ -> "O'zgaruvchan"
            AppLanguage.RU -> "Переменчиво"
            AppLanguage.EN -> "Variable"
        }
    }
}
