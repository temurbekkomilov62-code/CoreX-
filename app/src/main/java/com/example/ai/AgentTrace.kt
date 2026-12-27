package com.example.ai

import org.json.JSONArray
import org.json.JSONObject

data class ToolStepLog(
    val toolName: String,
    val summary: String,
    val durationMs: Long,
    val success: Boolean
)

data class AgentTrace(
    val modelName: String,
    val totalLatencyMs: Long,
    val usedFallback: Boolean = false,
    val toolSteps: List<ToolStepLog> = emptyList(),
    val promptTokens: Int = 0,
    val completionTokens: Int = 0
) {
    fun toJson(): String {
        val root = JSONObject()
        root.put("modelName", modelName)
        root.put("totalLatencyMs", totalLatencyMs)
        root.put("usedFallback", usedFallback)
        root.put("promptTokens", promptTokens)
        root.put("completionTokens", completionTokens)
        val stepsArray = JSONArray()
        toolSteps.forEach { step ->
            val obj = JSONObject()
            obj.put("toolName", step.toolName)
            obj.put("summary", step.summary)
            obj.put("durationMs", step.durationMs)
            obj.put("success", step.success)
            stepsArray.put(obj)
        }
        root.put("toolSteps", stepsArray)
        return root.toString()
    }

    companion object {
        fun fromJson(raw: String?): AgentTrace? {
            if (raw.isNullOrBlank()) return null
            return try {
                val root = JSONObject(raw)
                val stepsJson = root.optJSONArray("toolSteps")
                val steps = buildList {
                    if (stepsJson != null) {
                        for (i in 0 until stepsJson.length()) {
                            val item = stepsJson.getJSONObject(i)
                            add(
                                ToolStepLog(
                                    toolName = item.optString("toolName"),
                                    summary = item.optString("summary"),
                                    durationMs = item.optLong("durationMs"),
                                    success = item.optBoolean("success", true)
                                )
                            )
                        }
                    }
                }
                AgentTrace(
                    modelName = root.optString("modelName", "gemini-4-hydrogen"),
                    totalLatencyMs = root.optLong("totalLatencyMs", 0L),
                    usedFallback = root.optBoolean("usedFallback", false),
                    toolSteps = steps,
                    promptTokens = root.optInt("promptTokens", 0),
                    completionTokens = root.optInt("completionTokens", 0)
                )
            } catch (_: Exception) {
                null
            }
        }
    }
}
