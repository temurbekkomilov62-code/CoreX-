package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import com.example.reminders.ReminderScheduler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

class ChatRepository(
    private val context: Context,
    private val database: ZiyoDatabase
) {
    private val projectDao = database.projectDao()
    private val sessionDao = database.chatSessionDao()
    private val messageDao = database.chatMessageDao()
    private val memoryDao = database.memoryFactDao()
    private val artifactDao = database.artifactDao()
    private val reminderDao = database.reminderDao()

    val projects: Flow<List<ProjectEntity>> = projectDao.observeAll()
    val sessions: Flow<List<ChatSessionEntity>> = sessionDao.observeAll()
    val memoryFacts: Flow<List<MemoryFactEntity>> = memoryDao.observeAll()
    val reminders: Flow<List<ReminderEntity>> = reminderDao.observeAll()

    suspend fun ensureBuiltInProjects() {
        if (projectDao.count() == 0) {
            projectDao.insertAll(ZiyoDatabase.builtInProjects)
        }
    }

    fun observeMessages(sessionId: Long): Flow<List<ChatMessageEntity>> =
        messageDao.observeForSession(sessionId)

    fun observeArtifacts(sessionId: Long): Flow<List<ArtifactEntity>> =
        artifactDao.observeForSession(sessionId)

    suspend fun getSession(sessionId: Long): ChatSessionEntity? = sessionDao.getById(sessionId)

    suspend fun getSessionsSnapshot(): List<ChatSessionEntity> = sessionDao.getAllSnapshot()

    suspend fun getMessagesSnapshot(sessionId: Long): List<ChatMessageEntity> =
        messageDao.getForSession(sessionId)

    suspend fun getArtifact(artifactId: Long): ArtifactEntity? = artifactDao.getById(artifactId)

    suspend fun createSession(
        title: String,
        modeKey: String,
        projectId: Long? = null
    ): Long {
        val now = System.currentTimeMillis()
        return sessionDao.insert(
            ChatSessionEntity(
                projectId = projectId,
                title = title,
                modeKey = modeKey,
                createdAt = now,
                updatedAt = now
            )
        )
    }

    suspend fun updateSessionTitle(sessionId: Long, title: String) {
        sessionDao.updateTitle(sessionId, title, System.currentTimeMillis())
    }

    suspend fun updateSessionMode(sessionId: Long, modeKey: String) {
        sessionDao.updateMode(sessionId, modeKey, System.currentTimeMillis())
    }

    suspend fun deleteSession(sessionId: Long) {
        sessionDao.deleteById(sessionId)
    }

    suspend fun insertMessage(
        sessionId: Long,
        role: String,
        text: String,
        imagePath: String? = null,
        attachmentPath: String? = null,
        attachmentName: String? = null,
        attachmentMimeType: String? = null,
        traceJson: String? = null,
        artifactId: Long? = null
    ): Long {
        val now = System.currentTimeMillis()
        val id = messageDao.insert(
            ChatMessageEntity(
                sessionId = sessionId,
                role = role,
                text = text,
                imagePath = imagePath,
                attachmentPath = attachmentPath,
                attachmentName = attachmentName,
                attachmentMimeType = attachmentMimeType,
                traceJson = traceJson,
                artifactId = artifactId,
                createdAt = now
            )
        )
        sessionDao.touch(sessionId, now)
        return id
    }

    suspend fun updateMessageText(messageId: Long, newText: String) {
        messageDao.updateText(messageId, newText)
    }

    suspend fun deleteMessagesAfter(sessionId: Long, afterMessageId: Long) {
        messageDao.deleteAfterInSession(sessionId, afterMessageId)
    }

    suspend fun deleteMessage(messageId: Long) {
        messageDao.deleteById(messageId)
    }

    suspend fun createArtifact(
        sessionId: Long,
        title: String,
        type: String,
        language: String,
        content: String
    ): Long {
        return artifactDao.insert(
            ArtifactEntity(
                sessionId = sessionId,
                title = title,
                type = type,
                language = language,
                content = content
            )
        )
    }

    suspend fun addMemoryFact(category: String, content: String): Long =
        memoryDao.insert(MemoryFactEntity(category = category.trim(), content = content.trim()))

    suspend fun getLatestMemoryFacts(): List<MemoryFactEntity> = memoryDao.getLatest()

    suspend fun deleteMemoryFact(id: Long) = memoryDao.deleteById(id)

    suspend fun clearMemoryFacts() = memoryDao.clearAll()

    suspend fun addReminder(title: String, notes: String, triggerAtMillis: Long): Long {
        val id = reminderDao.insert(
            ReminderEntity(
                title = title.trim(),
                notes = notes.trim(),
                triggerAtMillis = triggerAtMillis,
                isCompleted = false
            )
        )
        ReminderScheduler.scheduleReminder(
            context = context,
            reminderId = id,
            title = title.trim(),
            notes = notes.trim(),
            triggerAtMillis = triggerAtMillis
        )
        return id
    }

    suspend fun getRemindersSnapshot(): List<ReminderEntity> = reminderDao.getAllSnapshot()

    suspend fun getReminder(id: Long): ReminderEntity? = reminderDao.getById(id)

    suspend fun toggleReminderCompleted(id: Long, completed: Boolean) {
        reminderDao.setCompleted(id, completed)
        if (completed) {
            ReminderScheduler.cancelReminder(context, id)
        } else {
            val item = reminderDao.getById(id)
            if (item != null && item.triggerAtMillis > System.currentTimeMillis()) {
                ReminderScheduler.scheduleReminder(
                    context = context,
                    reminderId = item.id,
                    title = item.title,
                    notes = item.notes,
                    triggerAtMillis = item.triggerAtMillis
                )
            }
        }
    }

    suspend fun deleteReminder(id: Long) {
        ReminderScheduler.cancelReminder(context, id)
        reminderDao.deleteById(id)
    }

    suspend fun createCustomProject(
        name: String,
        description: String,
        systemPrompt: String,
        modeKey: String
    ): Long {
        return projectDao.insert(
            ProjectEntity(
                name = name.trim(),
                description = description.trim(),
                systemPrompt = systemPrompt.trim(),
                modeKey = modeKey,
                isBuiltIn = false
            )
        )
    }

    suspend fun deleteCustomProject(id: Long) {
        projectDao.deleteCustomById(id)
    }

    data class BackupImportSummary(
        val sessionsCount: Int,
        val messagesCount: Int,
        val memoryCount: Int,
        val remindersCount: Int
    )

    suspend fun exportBackupJson(): String = withContext(Dispatchers.IO) {
        val projects = projectDao.getAllCustom()
        val sessions = sessionDao.getAllSnapshot()
        val messages = messageDao.getAllSnapshot()
        val artifacts = artifactDao.getAllSnapshot()
        val memories = memoryDao.getLatest()
        val reminders = reminderDao.getAllSnapshot()

        JSONObject().apply {
            put("app", "CoreX")
            put("version", 1)
            put("exportedAt", System.currentTimeMillis())
            put("projects", JSONArray().apply {
                projects.forEach { p ->
                    put(JSONObject().apply {
                        put("id", p.id)
                        put("name", p.name)
                        put("description", p.description)
                        put("systemPrompt", p.systemPrompt)
                        put("modeKey", p.modeKey)
                        put("createdAt", p.createdAt)
                    })
                }
            })
            put("sessions", JSONArray().apply {
                sessions.forEach { s ->
                    put(JSONObject().apply {
                        put("id", s.id)
                        put("projectId", s.projectId ?: JSONObject.NULL)
                        put("title", s.title)
                        put("modeKey", s.modeKey)
                        put("createdAt", s.createdAt)
                        put("updatedAt", s.updatedAt)
                    })
                }
            })
            put("artifacts", JSONArray().apply {
                artifacts.forEach { a ->
                    put(JSONObject().apply {
                        put("id", a.id)
                        put("sessionId", a.sessionId)
                        put("title", a.title)
                        put("type", a.type)
                        put("language", a.language)
                        put("content", a.content)
                        put("createdAt", a.createdAt)
                    })
                }
            })
            put("messages", JSONArray().apply {
                messages.forEach { m ->
                    put(JSONObject().apply {
                        put("sessionId", m.sessionId)
                        put("role", m.role)
                        put("text", m.text)
                        put("traceJson", m.traceJson ?: JSONObject.NULL)
                        put("artifactId", m.artifactId ?: JSONObject.NULL)
                        put("createdAt", m.createdAt)
                    })
                }
            })
            put("memoryFacts", JSONArray().apply {
                memories.forEach { f ->
                    put(JSONObject().apply {
                        put("category", f.category)
                        put("content", f.content)
                        put("createdAt", f.createdAt)
                    })
                }
            })
            put("reminders", JSONArray().apply {
                reminders.forEach { r ->
                    put(JSONObject().apply {
                        put("title", r.title)
                        put("notes", r.notes)
                        put("triggerAtMillis", r.triggerAtMillis)
                        put("isCompleted", r.isCompleted)
                        put("createdAt", r.createdAt)
                    })
                }
            })
        }.toString(2)
    }

    suspend fun importBackupJson(rawJson: String): BackupImportSummary = withContext(Dispatchers.IO) {
        val root = JSONObject(rawJson)
        val projectIdMap = mutableMapOf<Long, Long>()
        val sessionIdMap = mutableMapOf<Long, Long>()
        val artifactIdMap = mutableMapOf<Long, Long>()

        val projArr = root.optJSONArray("projects") ?: JSONArray()
        for (i in 0 until projArr.length()) {
            val obj = projArr.getJSONObject(i)
            val oldId = obj.optLong("id", 0L)
            val newId = projectDao.insert(
                ProjectEntity(
                    name = obj.optString("name", "Loyiha"),
                    description = obj.optString("description", ""),
                    systemPrompt = obj.optString("systemPrompt", ""),
                    modeKey = obj.optString("modeKey", "UNIFIED"),
                    isBuiltIn = false,
                    createdAt = obj.optLong("createdAt", System.currentTimeMillis())
                )
            )
            if (oldId > 0L) projectIdMap[oldId] = newId
        }

        val sessArr = root.optJSONArray("sessions") ?: JSONArray()
        var sessionsImported = 0
        for (i in 0 until sessArr.length()) {
            val obj = sessArr.getJSONObject(i)
            val oldId = obj.optLong("id", 0L)
            val oldProjId = if (obj.isNull("projectId")) null else obj.optLong("projectId")
            val newId = sessionDao.insert(
                ChatSessionEntity(
                    projectId = oldProjId?.let { projectIdMap[it] },
                    title = obj.optString("title", "Tiklangan suhbat"),
                    modeKey = obj.optString("modeKey", "UNIFIED"),
                    createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
                    updatedAt = obj.optLong("updatedAt", System.currentTimeMillis())
                )
            )
            if (oldId > 0L) sessionIdMap[oldId] = newId
            sessionsImported++
        }

        val artArr = root.optJSONArray("artifacts") ?: JSONArray()
        for (i in 0 until artArr.length()) {
            val obj = artArr.getJSONObject(i)
            val oldId = obj.optLong("id", 0L)
            val mappedSessionId = sessionIdMap[obj.optLong("sessionId", 0L)] ?: continue
            val newId = artifactDao.insert(
                ArtifactEntity(
                    sessionId = mappedSessionId,
                    title = obj.optString("title", "Artefakt"),
                    type = obj.optString("type", "markdown"),
                    language = obj.optString("language", ""),
                    content = obj.optString("content", ""),
                    createdAt = obj.optLong("createdAt", System.currentTimeMillis())
                )
            )
            if (oldId > 0L) artifactIdMap[oldId] = newId
        }

        val msgArr = root.optJSONArray("messages") ?: JSONArray()
        var messagesImported = 0
        for (i in 0 until msgArr.length()) {
            val obj = msgArr.getJSONObject(i)
            val mappedSessionId = sessionIdMap[obj.optLong("sessionId", 0L)] ?: continue
            val oldArtId = if (obj.isNull("artifactId")) null else obj.optLong("artifactId")
            messageDao.insert(
                ChatMessageEntity(
                    sessionId = mappedSessionId,
                    role = obj.optString("role", "user"),
                    text = obj.optString("text", ""),
                    traceJson = if (obj.isNull("traceJson")) null else obj.optString("traceJson"),
                    artifactId = oldArtId?.let { artifactIdMap[it] },
                    createdAt = obj.optLong("createdAt", System.currentTimeMillis())
                )
            )
            messagesImported++
        }

        val memArr = root.optJSONArray("memoryFacts") ?: JSONArray()
        var memoriesImported = 0
        for (i in 0 until memArr.length()) {
            val obj = memArr.getJSONObject(i)
            val content = obj.optString("content", "").trim()
            if (content.isNotBlank()) {
                memoryDao.insert(
                    MemoryFactEntity(
                        category = obj.optString("category", "Umumiy"),
                        content = content,
                        createdAt = obj.optLong("createdAt", System.currentTimeMillis())
                    )
                )
                memoriesImported++
            }
        }

        val remArr = root.optJSONArray("reminders") ?: JSONArray()
        var remindersImported = 0
        val now = System.currentTimeMillis()
        for (i in 0 until remArr.length()) {
            val obj = remArr.getJSONObject(i)
            val title = obj.optString("title", "").trim()
            if (title.isNotBlank()) {
                val triggerAt = obj.optLong("triggerAtMillis", now + 60_000L)
                val completed = obj.optBoolean("isCompleted", false)
                val newId = reminderDao.insert(
                    ReminderEntity(
                        title = title,
                        notes = obj.optString("notes", ""),
                        triggerAtMillis = triggerAt,
                        isCompleted = completed,
                        createdAt = obj.optLong("createdAt", now)
                    )
                )
                if (!completed && triggerAt > now) {
                    ReminderScheduler.scheduleReminder(
                        context = context,
                        reminderId = newId,
                        title = title,
                        notes = obj.optString("notes", ""),
                        triggerAtMillis = triggerAt
                    )
                }
                remindersImported++
            }
        }

        BackupImportSummary(
            sessionsCount = sessionsImported,
            messagesCount = messagesImported,
            memoryCount = memoriesImported,
            remindersCount = remindersImported
        )
    }

    /**
     * Copies and downscales a picked/captured image into app-private storage (< 1280px, JPEG)
     * so Room stores a durable local path and Gemini inline bitmap stays well below 20MB.
     */
    suspend fun persistCompressedImage(uri: Uri): String? = withContext(Dispatchers.IO) {
        try {
            val bitmap = context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream)
            } ?: return@withContext null

            val scaled = scaleBitmapDown(bitmap, maxDimension = 1280)
            val dir = File(context.filesDir, "attachments").apply { mkdirs() }
            val outFile = File(dir, "img_${UUID.randomUUID()}.jpg")
            FileOutputStream(outFile).use { fos ->
                scaled.compress(Bitmap.CompressFormat.JPEG, 85, fos)
            }
            if (scaled != bitmap) {
                scaled.recycle()
            }
            bitmap.recycle()
            outFile.absolutePath
        } catch (_: Exception) {
            null
        }
    }

    fun loadBitmapFromPath(path: String): Bitmap? {
        return try {
            val file = File(path)
            if (file.exists()) BitmapFactory.decodeFile(path) else null
        } catch (_: Exception) {
            null
        }
    }

    data class SavedAttachment(
        val path: String,
        val displayName: String,
        val mimeType: String,
        val sizeBytes: Long = 0L
    )

    suspend fun persistDocumentAttachment(uri: Uri): SavedAttachment? = withContext(Dispatchers.IO) {
        try {
            val mimeType = context.contentResolver.getType(uri) ?: "text/plain"
            var displayName = "fayl"
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        displayName = cursor.getString(0) ?: "fayl"
                    }
                }
            val dir = File(context.filesDir, "attachments").apply { mkdirs() }
            val safeExt = displayName.substringAfterLast('.', "txt").take(8)
            val outFile = File(dir, "doc_${UUID.randomUUID()}.$safeExt")
            val maxBytes = 25L * 1024L * 1024L // Freebuff limit: 25 MB per file
            var totalBytes = 0L
            context.contentResolver.openInputStream(uri)?.use { input ->
                outFile.outputStream().use { output ->
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        totalBytes += read
                        if (totalBytes > maxBytes) {
                            outFile.delete()
                            return@withContext null
                        }
                        output.write(buffer, 0, read)
                    }
                }
            } ?: return@withContext null

            SavedAttachment(
                path = outFile.absolutePath,
                displayName = displayName,
                mimeType = mimeType,
                sizeBytes = totalBytes
            )
        } catch (_: Exception) {
            null
        }
    }

    fun readFileBytes(path: String): ByteArray? = try {
        val file = File(path)
        if (file.exists()) file.readBytes() else null
    } catch (_: Exception) {
        null
    }

    private fun scaleBitmapDown(bitmap: Bitmap, maxDimension: Int): Bitmap {
        val width = bitmap.width
        val height = bitmap.height
        if (width <= maxDimension && height <= maxDimension) return bitmap
        val ratio = width.toFloat() / height.toFloat()
        val (newW, newH) = if (ratio > 1f) {
            maxDimension to (maxDimension / ratio).toInt().coerceAtLeast(1)
        } else {
            (maxDimension * ratio).toInt().coerceAtLeast(1) to maxDimension
        }
        return Bitmap.createScaledBitmap(bitmap, newW, newH, true)
    }
}
