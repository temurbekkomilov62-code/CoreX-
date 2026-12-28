package com.example.terminal

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

object TerminalHistoryStore {
    private const val FILE_NAME = "terminal_history.json"
    private const val MAX_ENTRIES = 50
    private const val MAX_TEXT_CHARS = 8_192

    suspend fun load(context: Context): List<TerminalResult> = withContext(Dispatchers.IO) {
        val file = File(context.filesDir, FILE_NAME)
        if (!file.exists()) return@withContext emptyList()
        try {
            val raw = file.readText()
            if (raw.isBlank()) return@withContext emptyList()
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val cmd = obj.optString("command")
                    if (cmd.isBlank()) continue
                    add(
                        TerminalResult(
                            id = obj.optLong("id", System.nanoTime() + i),
                            command = cmd,
                            exitCode = obj.optInt("exitCode", 0),
                            output = obj.optString("output"),
                            errorOutput = obj.optString("errorOutput"),
                            durationMs = obj.optLong("durationMs", 0L),
                            isOpenCode = obj.optBoolean("isOpenCode", false)
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    suspend fun save(context: Context, entries: List<TerminalResult>) = withContext(Dispatchers.IO) {
        try {
            val file = File(context.filesDir, FILE_NAME)
            val arr = JSONArray()
            entries.takeLast(MAX_ENTRIES).forEach { item ->
                arr.put(
                    JSONObject().apply {
                        put("id", item.id)
                        put("command", item.command.take(2_000))
                        put("exitCode", item.exitCode)
                        put("output", item.output.take(MAX_TEXT_CHARS))
                        put("errorOutput", item.errorOutput.take(MAX_TEXT_CHARS))
                        put("durationMs", item.durationMs)
                        put("isOpenCode", item.isOpenCode)
                    }
                )
            }
            file.writeText(arr.toString())
        } catch (_: Exception) {
            // Keep terminal responsive even if disk write fails
        }
    }

    suspend fun clear(context: Context) = withContext(Dispatchers.IO) {
        try {
            val file = File(context.filesDir, FILE_NAME)
            if (file.exists()) file.delete()
        } catch (_: Exception) {
            // Ignore cleanup failure
        }
    }
}
