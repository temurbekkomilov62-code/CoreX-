package com.example.ai

import android.content.Context
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.json.JSONObject
import java.io.File
import java.util.Locale

data class ToolTelemetryStat(
    val toolName: String,
    val calls: Int,
    val successes: Int,
    val totalLatencyMs: Long,
    val lastError: String = ""
) {
    val avgLatencyMs: Long get() = if (calls > 0) totalLatencyMs / calls else 0L
    val successRatePct: Int get() = if (calls > 0) ((successes * 100.0) / calls).toInt() else 100
}

/**
 * Pure-Kotlin trace telemetry & spec-search optimization engine ported from OpenJarvis `learning/`.
 * Records per-tool latency, reliability, and generates compact adaptive routing recommendations.
 */
object OpenJarvisLearner {

    private const val FILE_NAME = "openjarvis_tool_telemetry.json"
    private val lock = Any()

    private fun statsFile(context: Context): File = File(context.filesDir, FILE_NAME)

    fun recordToolRun(
        context: Context,
        toolName: String,
        durationMs: Long,
        success: Boolean,
        errorSummary: String = ""
    ) {
        if (toolName.isBlank()) return
        synchronized(lock) {
            try {
                val root = readRawJson(context)
                val toolsObj = root.optJSONObject("tools") ?: JSONObject().also { root.put("tools", it) }
                val entry = toolsObj.optJSONObject(toolName) ?: JSONObject()

                val calls = entry.optInt("calls", 0) + 1
                val successes = entry.optInt("successes", 0) + if (success) 1 else 0
                val totalLatency = entry.optLong("totalLatencyMs", 0L) + durationMs.coerceAtLeast(1L)

                entry.put("calls", calls)
                entry.put("successes", successes)
                entry.put("totalLatencyMs", totalLatency)
                if (!success && errorSummary.isNotBlank()) {
                    entry.put("lastError", errorSummary.take(180))
                }
                entry.put("lastUpdatedAt", System.currentTimeMillis())

                toolsObj.put(toolName, entry)
                root.put("totalRuns", root.optInt("totalRuns", 0) + 1)
                statsFile(context).writeText(root.toString())
            } catch (_: Exception) {
                // Telemetry must never break tool execution
            }
        }
    }

    fun getStats(context: Context): List<ToolTelemetryStat> = synchronized(lock) {
        val root = readRawJson(context)
        val toolsObj = root.optJSONObject("tools") ?: return emptyList()
        val result = mutableListOf<ToolTelemetryStat>()
        val keys = toolsObj.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            val entry = toolsObj.optJSONObject(k) ?: continue
            result.add(
                ToolTelemetryStat(
                    toolName = k,
                    calls = entry.optInt("calls", 0),
                    successes = entry.optInt("successes", 0),
                    totalLatencyMs = entry.optLong("totalLatencyMs", 0L),
                    lastError = entry.optString("lastError", "")
                )
            )
        }
        result.sortedByDescending { it.calls }
    }

    fun buildAnalyticsJson(context: Context): JsonObject {
        val stats = getStats(context)
        val totalCalls = stats.sumOf { it.calls }
        val totalSuccess = stats.sumOf { it.successes }
        val overallRate = if (totalCalls > 0) ((totalSuccess * 100.0) / totalCalls).toInt() else 100
        val avgMs = if (totalCalls > 0) stats.sumOf { it.totalLatencyMs } / totalCalls else 0L

        val toolsArr: JsonArray = buildJsonArray {
            stats.take(25).forEach { s ->
                add(
                    buildJsonObject {
                        put("tool", s.toolName)
                        put("calls", s.calls)
                        put("successRatePct", s.successRatePct)
                        put("avgLatencyMs", s.avgLatencyMs)
                        if (s.lastError.isNotBlank()) put("lastError", s.lastError)
                    }
                )
            }
        }

        return buildJsonObject {
            put("totalToolCalls", totalCalls)
            put("overallSuccessRatePct", overallRate)
            put("averageLatencyMs", avgMs)
            put("trackedTools", stats.size)
            put("tools", toolsArr)
        }
    }

    fun buildSpecOptimizationAdvice(context: Context, goal: String): JsonObject {
        val stats = getStats(context)
        val recommendations = mutableListOf<String>()

        val flaky = stats.filter { it.calls >= 2 && it.successRatePct < 75 }
        val slow = stats.filter { it.calls >= 2 && it.avgLatencyMs > 5000L }

        if (flaky.isNotEmpty()) {
            recommendations.add(
                "Ishonchliligi past vositalar: " + flaky.joinToString(", ") {
                    "${it.toolName} (${it.successRatePct}%)"
                } + ". Ularni ishlatishdan oldin parametr/ruxsatlarni tekshiring."
            )
        }
        if (slow.isNotEmpty()) {
            recommendations.add(
                "Sekin ishlaydigan vositalar: " + slow.joinToString(", ") {
                    "${it.toolName} (${it.avgLatencyMs}ms)"
                } + ". Oddiy vazifalarda Tezkor (Flash-Lite) rejimini tanlash tavsiya etiladi."
            )
        }
        if (recommendations.isEmpty()) {
            recommendations.add("Hozirgi barcha vositalar barqaror ishlamoqda. Maqsad '$goal' uchun bevosita rejalashtirish mumkin.")
        }

        return buildJsonObject {
            put("goal", goal)
            put("trackedTools", stats.size)
            put("recommendations", buildJsonArray { recommendations.forEach { add(JsonPrimitive(it)) } })
            put("routingHint", buildAdaptiveRoutingHint(context))
        }
    }

    fun buildAdaptiveRoutingHint(context: Context): String {
        val stats = getStats(context)
        val flaky = stats.filter { it.calls >= 3 && it.successRatePct < 60 }.map { it.toolName }
        return if (flaky.isEmpty()) {
            ""
        } else {
            val names = flaky.take(4).joinToString(", ")
            "OpenJarvis telemetry note: avoid retrying these recently failing tools without verifying inputs: $names."
        }
    }

    fun formatCompactSummary(context: Context): String {
        val stats = getStats(context)
        if (stats.isEmpty()) return "Hali telemetriya yozilmagan."
        val total = stats.sumOf { it.calls }
        val ok = stats.sumOf { it.successes }
        val pct = if (total > 0) (ok * 100) / total else 100
        return String.format(Locale.US, "%d ta amal • %d%% muvaffaqiyat • %d ta vosita", total, pct, stats.size)
    }

    fun reset(context: Context) {
        synchronized(lock) {
            runCatching { statsFile(context).delete() }
        }
    }

    private fun readRawJson(context: Context): JSONObject {
        val file = statsFile(context)
        if (!file.exists()) return JSONObject()
        return runCatching { JSONObject(file.readText()) }.getOrDefault(JSONObject())
    }
}
