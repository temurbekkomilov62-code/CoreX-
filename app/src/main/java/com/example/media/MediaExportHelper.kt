package com.example.media

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

private const val TAG = "MediaExportHelper"

data class PublicSaveResult(
    val success: Boolean,
    val message: String,
    val requiresSafFallback: Boolean = false
)

object MediaExportHelper {

    suspend fun saveToDeviceStorage(
        context: Context,
        sourcePath: String,
        displayName: String,
        mimeType: String
    ): PublicSaveResult = withContext(Dispatchers.IO) {
        val sourceFile = File(sourcePath)
        if (!sourceFile.exists() || sourceFile.length() == 0L) {
            return@withContext PublicSaveResult(false, "Fayl topilmadi yoki bo'sh.")
        }

        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            return@withContext PublicSaveResult(
                success = false,
                message = "Faylni saqlash joyini tanlang.",
                requiresSafFallback = true
            )
        }

        try {
            val resolver = context.contentResolver
            val (collectionUri, relativeSubDir) = when {
                mimeType.startsWith("image/", ignoreCase = true) ->
                    MediaStore.Images.Media.EXTERNAL_CONTENT_URI to "${Environment.DIRECTORY_PICTURES}/CoreX"
                mimeType.startsWith("video/", ignoreCase = true) ->
                    MediaStore.Video.Media.EXTERNAL_CONTENT_URI to "${Environment.DIRECTORY_MOVIES}/CoreX"
                else ->
                    MediaStore.Downloads.EXTERNAL_CONTENT_URI to "${Environment.DIRECTORY_DOWNLOADS}/CoreX"
            }

            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, displayName)
                put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
                put(MediaStore.MediaColumns.RELATIVE_PATH, relativeSubDir)
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }

            val targetUri = resolver.insert(collectionUri, values)
                ?: return@withContext PublicSaveResult(false, "MediaStore ga yozib bo'lmadi.")

            try {
                resolver.openOutputStream(targetUri)?.use { out ->
                    sourceFile.inputStream().use { input ->
                        input.copyTo(out)
                    }
                } ?: return@withContext PublicSaveResult(false, "Chiqish oqimini ochib bo'lmadi.")

                values.clear()
                values.put(MediaStore.MediaColumns.IS_PENDING, 0)
                resolver.update(targetUri, values, null, null)

                val folderLabel = when {
                    mimeType.startsWith("image/", ignoreCase = true) -> "Galereya (Pictures/CoreX)"
                    mimeType.startsWith("video/", ignoreCase = true) -> "Galereya (Movies/CoreX)"
                    else -> "Yuklab olishlar (Downloads/CoreX)"
                }
                PublicSaveResult(true, "Saqlandi: $folderLabel/$displayName")
            } catch (e: Exception) {
                runCatching { resolver.delete(targetUri, null, null) }
                throw e
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed saving to MediaStore", e)
            PublicSaveResult(false, "Saqlashda xatolik: ${e.localizedMessage ?: "Bajarilmadi"}")
        }
    }

    suspend fun copyFileToSafUri(
        context: Context,
        sourcePath: String,
        targetUri: Uri
    ): Boolean = withContext(Dispatchers.IO) {
        try {
            val file = File(sourcePath)
            if (!file.exists()) return@withContext false
            context.contentResolver.openOutputStream(targetUri)?.use { out ->
                file.inputStream().use { input -> input.copyTo(out) }
            } != null
        } catch (e: Exception) {
            Log.e(TAG, "Failed copying to SAF uri", e)
            false
        }
    }

    fun openFileWithSystem(
        context: Context,
        filePath: String,
        mimeType: String
    ): Boolean {
        return try {
            val file = File(filePath)
            if (!file.exists()) return false
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val viewIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, mimeType.ifBlank { "*/*" })
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val chooser = Intent.createChooser(viewIntent, "Ochish").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            true
        } catch (e: Exception) {
            Log.w(TAG, "Cannot open file externally", e)
            false
        }
    }

    fun shareFileWithSystem(
        context: Context,
        filePath: String,
        displayName: String,
        mimeType: String
    ): Boolean {
        return try {
            val file = File(filePath)
            if (!file.exists()) return false
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = mimeType.ifBlank { "*/*" }
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, displayName)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(sendIntent, displayName).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            true
        } catch (e: Exception) {
            Log.w(TAG, "Cannot share file", e)
            false
        }
    }

    fun formatFileSize(path: String): String {
        val bytes = File(path).takeIf { it.exists() }?.length() ?: return ""
        return when {
            bytes < 1024L -> "$bytes B"
            bytes < 1024L * 1024L -> String.format(Locale.US, "%.1f KB", bytes / 1024.0)
            else -> String.format(Locale.US, "%.2f MB", bytes / (1024.0 * 1024.0))
        }
    }
}
