package com.example.terminal

import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.BufferedReader
import java.io.File
import java.io.InputStream
import java.io.InputStreamReader

data class TerminalResult(
    val id: Long = System.nanoTime(),
    val command: String,
    val exitCode: Int,
    val output: String,
    val errorOutput: String,
    val durationMs: Long,
    val isOpenCode: Boolean = false
)

object TerminalExecutor {
    private const val TAG = "TerminalExecutor"
    private const val MAX_OUTPUT_CHARS = 65_536

    suspend fun executeCommand(
        command: String,
        workingDir: File? = null,
        timeoutMs: Long = 10_000L
    ): TerminalResult = withContext(Dispatchers.IO) {
        val start = System.currentTimeMillis()
        var exitCode = -1
        var outputText = ""
        var errorText = ""

        val safeCmd = command.trim()
        if (safeCmd.isEmpty()) {
            return@withContext TerminalResult(
                command = command,
                exitCode = 0,
                output = "",
                errorOutput = "",
                durationMs = 0L
            )
        }

        var process: Process? = null
        try {
            val builder = ProcessBuilder("/system/bin/sh", "-c", safeCmd)
                .redirectErrorStream(false)
            if (workingDir != null && (workingDir.exists() || workingDir.mkdirs())) {
                builder.directory(workingDir)
            }
            process = builder.start()

            val proc = process
            val completed = withTimeoutOrNull(timeoutMs) {
                coroutineScope {
                    val stdoutJob = async(Dispatchers.IO) { readLimited(proc.inputStream) }
                    val stderrJob = async(Dispatchers.IO) { readLimited(proc.errorStream) }
                    val code = proc.waitFor()
                    Triple(code, stdoutJob.await(), stderrJob.await())
                }
            }

            if (completed == null) {
                proc.destroyForcibly()
                errorText = "[Terminal] Buyruq vaqti tugadi (${timeoutMs}ms)"
                exitCode = -999
            } else {
                exitCode = completed.first
                outputText = completed.second
                errorText = completed.third
            }
        } catch (e: Exception) {
            process?.destroyForcibly()
            Log.e(TAG, "Failed to execute shell command: $safeCmd", e)
            errorText = "[Terminal xatosi] ${e.localizedMessage ?: e.javaClass.simpleName}"
            exitCode = -1
        }

        val duration = (System.currentTimeMillis() - start).coerceAtLeast(1L)
        TerminalResult(
            command = safeCmd,
            exitCode = exitCode,
            output = outputText.trim(),
            errorOutput = errorText.trim(),
            durationMs = duration
        )
    }

    private fun readLimited(stream: InputStream): String {
        val sb = StringBuilder()
        var truncated = false
        try {
            BufferedReader(InputStreamReader(stream)).use { reader ->
                val buffer = CharArray(2048)
                while (true) {
                    val count = reader.read(buffer)
                    if (count <= 0) break
                    val remaining = MAX_OUTPUT_CHARS - sb.length
                    if (remaining > 0) {
                        sb.append(buffer, 0, minOf(count, remaining))
                    } else {
                        truncated = true
                    }
                }
            }
        } catch (_: Exception) {
            // Stream closed on timeout or destroy
        }
        if (truncated) {
            sb.append("\n... [chiqish qisqartirildi — 64KB limit]")
        }
        return sb.toString()
    }
}
