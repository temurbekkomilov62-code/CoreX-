package com.example.ai

import android.content.Context
import java.io.File

data class WorkspaceFileInfo(
    val name: String,
    val sizeBytes: Long,
    val lastModified: Long
)

/**
 * Sandboxed local agent workspace inside `context.filesDir/agent_workspace/`.
 * Implements OpenJarvis-style persistent File I/O safely with strict path-traversal guards.
 */
object AgentWorkspace {

    private const val DIR_NAME = "agent_workspace"
    private const val MAX_FILE_BYTES = 512_000 // 500 KB per file safety limit

    private fun rootDir(context: Context): File =
        File(context.filesDir, DIR_NAME).apply { mkdirs() }

    private fun safeResolve(context: Context, relativePath: String): File {
        val cleaned = relativePath.trim().replace('\\', '/').trimStart('/')
        require(cleaned.isNotBlank()) { "Fayl nomi bo'sh bo'lmasligi kerak." }
        require(!cleaned.contains("..")) { "Xavfsizlik: '..' yo'liga ruxsat berilmaydi." }
        val root = rootDir(context).canonicalFile
        val target = File(root, cleaned).canonicalFile
        require(target.path.startsWith(root.path + File.separator) || target.path == root.path) {
            "Xavfsizlik: workspace tashqarisiga chiqish bloklandi."
        }
        return target
    }

    fun listFiles(context: Context, subDir: String = ""): List<WorkspaceFileInfo> {
        val root = rootDir(context)
        val base = if (subDir.isBlank()) root else safeResolve(context, subDir)
        if (!base.exists() || !base.isDirectory) return emptyList()
        return base.walkTopDown()
            .filter { it.isFile }
            .take(100)
            .map { file ->
                WorkspaceFileInfo(
                    name = file.relativeTo(root).path,
                    sizeBytes = file.length(),
                    lastModified = file.lastModified()
                )
            }
            .sortedByDescending { it.lastModified }
            .toList()
    }

    fun writeFile(context: Context, relativePath: String, content: String, append: Boolean = false): Result<File> =
        runCatching {
            val file = safeResolve(context, relativePath)
            file.parentFile?.mkdirs()
            val encoded = content.toByteArray(Charsets.UTF_8)
            val newSize = (if (append && file.exists()) file.length() else 0L) + encoded.size
            require(newSize <= MAX_FILE_BYTES) {
                "Fayl hajmi chegaradan oshdi (maksimal 500 KB)."
            }
            if (append && file.exists()) {
                file.appendText(content, Charsets.UTF_8)
            } else {
                file.writeText(content, Charsets.UTF_8)
            }
            file
        }

    fun readFile(context: Context, relativePath: String, maxChars: Int = 12_000): Result<String> =
        runCatching {
            val file = safeResolve(context, relativePath)
            require(file.exists() && file.isFile) { "Fayl topilmadi: $relativePath" }
            val text = file.readText(Charsets.UTF_8)
            if (text.length > maxChars) {
                text.take(maxChars) + "\n...[qisqartirildi, jami ${text.length} belgi]"
            } else {
                text
            }
        }

    fun deleteFile(context: Context, relativePath: String): Result<Boolean> =
        runCatching {
            val file = safeResolve(context, relativePath)
            require(file.exists()) { "Fayl topilmadi: $relativePath" }
            file.delete()
        }

    fun searchFiles(context: Context, query: String): List<Pair<String, String>> {
        val q = query.trim().lowercase()
        if (q.isBlank()) return emptyList()
        val root = rootDir(context)
        val matches = mutableListOf<Pair<String, String>>()
        root.walkTopDown().filter { it.isFile && it.length() <= MAX_FILE_BYTES }.forEach { file ->
            if (matches.size >= 25) return@forEach
            val rel = file.relativeTo(root).path
            if (rel.lowercase().contains(q)) {
                matches.add(rel to "Fayl nomi mos keldi")
                return@forEach
            }
            runCatching {
                file.useLines(Charsets.UTF_8) { lines ->
                    lines.forEachIndexed { idx, line ->
                        if (matches.size < 25 && line.lowercase().contains(q)) {
                            matches.add(rel to "L${idx + 1}: ${line.trim().take(120)}")
                        }
                    }
                }
            }
        }
        return matches
    }
}
