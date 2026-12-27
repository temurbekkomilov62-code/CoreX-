package com.example.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.media.Image
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.util.Base64
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

private const val TAG = "KeylessMediaGenerators"
private const val PRIMARY_IMAGE_MODEL = "gemini-nano-banana-2.1"
private const val FALLBACK_IMAGE_MODEL = "gemini-3.1-flash-lite-image"
private const val IMAGE_TIMEOUT_MS = 60_000L

data class GeneratedImageResult(
    val success: Boolean,
    val filePath: String? = null,
    val displayName: String? = null,
    val mimeType: String? = null,
    val modelUsed: String = "",
    val width: Int = 0,
    val height: Int = 0,
    val message: String = ""
)

data class GeneratedFileResult(
    val success: Boolean,
    val filePath: String? = null,
    val displayName: String? = null,
    val mimeType: String? = null,
    val sizeBytes: Long = 0L,
    val pageCount: Int = 0,
    val message: String = ""
)

data class VideoSceneInput(
    val headline: String,
    val caption: String,
    val durationSec: Int = 3,
    val backgroundImagePath: String? = null
)

data class GeneratedVideoResult(
    val success: Boolean,
    val filePath: String? = null,
    val displayName: String? = null,
    val mimeType: String = "video/mp4",
    val durationSec: Int = 0,
    val sceneCount: Int = 0,
    val width: Int = 0,
    val height: Int = 0,
    val message: String = ""
)

object KeylessMediaGenerators {

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .build()
    }

    private fun outputDir(context: Context): File =
        File(context.filesDir, "generated_media").apply { mkdirs() }

    private fun sanitizeFileBase(raw: String, fallback: String): String {
        val cleaned = raw.trim()
            .replace(Regex("[^a-zA-Z0-9._-]"), "_")
            .replace(Regex("_+"), "_")
            .trim('_')
        return cleaned.ifBlank { fallback }.take(48)
    }

    @OptIn(PublicPreviewAPI::class)
    suspend fun generateOrEditImageKeyless(
        context: Context,
        prompt: String,
        sourceImagePath: String? = null,
        aspectHint: String = "1:1",
        openAiFallbackKey: String = ""
    ): GeneratedImageResult = withContext(Dispatchers.IO) {
        val cleanPrompt = prompt.trim()
        if (cleanPrompt.isBlank()) {
            return@withContext GeneratedImageResult(false, message = "Rasm tavsifi bo'sh.")
        }

        val inputBitmap: Bitmap? = sourceImagePath?.let { path ->
            runCatching {
                val f = File(path)
                if (f.exists()) scaleBitmapDown(BitmapFactory.decodeFile(path), 1024) else null
            }.getOrNull()
        }

        val effectivePrompt = buildString {
            append(cleanPrompt)
            if (aspectHint in listOf("16:9", "9:16", "4:3", "3:4")) {
                append("\nComposition aspect ratio: $aspectHint.")
            }
        }

        val models = listOf(PRIMARY_IMAGE_MODEL, FALLBACK_IMAGE_MODEL)
        var lastError: Exception? = null

        try {
            for (modelName in models) {
                try {
                    val model = Firebase.ai.generativeModel(
                        modelName = modelName,
                        generationConfig = generationConfig {
                            responseModalities = listOf(ResponseModality.IMAGE)
                        }
                    )

                    val inputContent = content {
                        if (inputBitmap != null) {
                            image(inputBitmap)
                        }
                        text(effectivePrompt)
                    }

                    val response = withTimeout(IMAGE_TIMEOUT_MS) {
                        model.generateContent(inputContent)
                    }

                    val imagePart = response.candidates.firstOrNull()
                        ?.content?.parts
                        ?.filterIsInstance<ImagePart>()
                        ?.firstOrNull()
                    val generatedBitmap = imagePart?.image

                    if (generatedBitmap != null) {
                        val ts = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
                        val fileName = "corex_img_$ts.png"
                        val outFile = File(outputDir(context), fileName)
                        FileOutputStream(outFile).use { fos ->
                            generatedBitmap.compress(Bitmap.CompressFormat.PNG, 100, fos)
                        }
                        val w = generatedBitmap.width
                        val h = generatedBitmap.height
                        if (generatedBitmap != inputBitmap) {
                            generatedBitmap.recycle()
                        }
                        return@withContext GeneratedImageResult(
                            success = true,
                            filePath = outFile.absolutePath,
                            displayName = fileName,
                            mimeType = "image/png",
                            modelUsed = modelName,
                            width = w,
                            height = h,
                            message = "Rasm yaratildi ($modelName, ${w}x${h})"
                        )
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    lastError = e
                    Log.w(TAG, "Image generation attempt failed with $modelName", e)
                    if (!isTransientImageError(e)) {
                        break
                    }
                }
            }
        } finally {
            inputBitmap?.recycle()
        }

        // Optional real OpenAI Images API fallback if the user already entered an OpenAI key
        if (openAiFallbackKey.isNotBlank() && sourceImagePath == null) {
            val openAiRes = tryOpenAiImageGeneration(context, cleanPrompt, aspectHint, openAiFallbackKey)
            if (openAiRes.success) return@withContext openAiRes
        }

        val errMsg = lastError?.localizedMessage.orEmpty()
        val friendly = when {
            errMsg.contains("blaze", ignoreCase = true) ||
                errMsg.contains("billing", ignoreCase = true) ||
                errMsg.contains("403", ignoreCase = true) ->
                "Kalitsiz rasm modeli (gemini-nano-banana-2.1) Firebase loyihasida Blaze/quota ruxsatini talab qilmoqda. Firebase Console'da Blaze yoqilsa yoki OpenAI API kaliti kiritilsa real AI rasm yaratadi."
            else -> "AI rasm yaratib bo'lmadi: ${errMsg.ifBlank { "Model rasm qaytarmadi" }}"
        }
        GeneratedImageResult(false, message = friendly)
    }

    private fun isTransientImageError(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase(Locale.US)
            return listOf("429", "503", "504", "unavailable", "overloaded", "quota", "timeout")
                .any { it in msg }
        }
        return false
    }

    private fun tryOpenAiImageGeneration(
        context: Context,
        prompt: String,
        aspectHint: String,
        apiKey: String
    ): GeneratedImageResult {
        return try {
            val size = when (aspectHint) {
                "16:9" -> "1792x1024"
                "9:16" -> "1024x1792"
                else -> "1024x1024"
            }
            val bodyJson = JSONObject().apply {
                put("model", "dall-e-3")
                put("prompt", prompt)
                put("size", size)
                put("response_format", "b64_json")
                put("n", 1)
            }
            val req = Request.Builder()
                .url("https://api.openai.com/v1/images/generations")
                .post(bodyJson.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                .header("Authorization", "Bearer $apiKey")
                .build()
            httpClient.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return GeneratedImageResult(false, message = "OpenAI Image API xatosi (${resp.code})")
                }
                val b64 = JSONObject(raw).optJSONArray("data")
                    ?.optJSONObject(0)?.optString("b64_json").orEmpty()
                if (b64.isBlank()) return GeneratedImageResult(false, message = "Bo'sh rasm javobi")
                val bytes = Base64.decode(b64, Base64.DEFAULT)
                val ts = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
                val fileName = "corex_openai_$ts.png"
                val outFile = File(outputDir(context), fileName)
                outFile.writeBytes(bytes)
                val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(outFile.absolutePath, opts)
                GeneratedImageResult(
                    success = true,
                    filePath = outFile.absolutePath,
                    displayName = fileName,
                    mimeType = "image/png",
                    modelUsed = "OpenAI dall-e-3",
                    width = opts.outWidth.coerceAtLeast(1024),
                    height = opts.outHeight.coerceAtLeast(1024),
                    message = "Rasm yaratildi (OpenAI dall-e-3)"
                )
            }
        } catch (e: Exception) {
            Log.w(TAG, "OpenAI fallback image generation failed", e)
            GeneratedImageResult(false, message = e.localizedMessage ?: "Rasm API xatosi")
        }
    }

    suspend fun createExportFile(
        context: Context,
        filename: String,
        format: String,
        title: String,
        content: String
    ): GeneratedFileResult = withContext(Dispatchers.IO) {
        val normFormat = format.trim().lowercase(Locale.US)
        val ts = SimpleDateFormat("MMdd_HHmm", Locale.US).format(Date())
        val baseWithoutExt = sanitizeFileBase(filename.substringBeforeLast('.'), "corex_hujjat_$ts")
        val requestedExt = filename.substringAfterLast('.', "").lowercase(Locale.US)

        val (finalExt, mimeType) = when (normFormat) {
            "pdf" -> "pdf" to "application/pdf"
            "doc", "docx", "word" -> "doc" to "application/msword"
            "html", "htm" -> "html" to "text/html"
            "md", "markdown" -> "md" to "text/markdown"
            "csv" -> "csv" to "text/csv"
            "json" -> "json" to "application/json"
            "xml" -> "xml" to "application/xml"
            "code" -> {
                val ext = requestedExt.takeIf { it.length in 1..6 && it.all { c -> c.isLetterOrDigit() } } ?: "txt"
                ext to "text/plain"
            }
            else -> "txt" to "text/plain"
        }

        val finalName = "${baseWithoutExt}.$finalExt"
        val outFile = File(outputDir(context), finalName)

        try {
            var pages = 1
            when (finalExt) {
                "pdf" -> {
                    pages = writeStyledPdf(outFile, title.ifBlank { baseWithoutExt }, content)
                }
                "doc" -> {
                    val wordHtml = buildWordDocHtml(title.ifBlank { baseWithoutExt }, content)
                    outFile.writeBytes(byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()) + wordHtml.toByteArray(Charsets.UTF_8))
                }
                "html" -> {
                    val finalHtml = if (content.contains("<html", ignoreCase = true)) {
                        content
                    } else {
                        buildStandaloneHtml(title.ifBlank { baseWithoutExt }, content)
                    }
                    outFile.writeText(finalHtml, Charsets.UTF_8)
                }
                else -> {
                    outFile.writeText(content, Charsets.UTF_8)
                }
            }

            GeneratedFileResult(
                success = true,
                filePath = outFile.absolutePath,
                displayName = finalName,
                mimeType = mimeType,
                sizeBytes = outFile.length(),
                pageCount = pages,
                message = "Fayl yaratildi: $finalName (${MediaExportHelper.formatFileSize(outFile.absolutePath)})"
            )
        } catch (e: Exception) {
            Log.e(TAG, "File export failed for $finalName", e)
            GeneratedFileResult(false, message = "Fayl yaratib bo'lmadi: ${e.localizedMessage ?: "Xato"}")
        }
    }

    private fun writeStyledPdf(outFile: File, title: String, body: String): Int {
        val pageWidth = 595
        val pageHeight = 842
        val marginH = 44
        val contentWidth = pageWidth - marginH * 2
        val topHeaderY = 52f
        val bodyTopFirst = 112f
        val bodyTopNext = 56f
        val bottomMargin = 54f

        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(16, 32, 46)
            textSize = 20f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val metaPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(92, 110, 125)
            textSize = 10f
        }
        val dividerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(14, 165, 160)
            strokeWidth = 2.2f
        }
        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(28, 36, 44)
            textSize = 12f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        }

        val fullLayout = StaticLayout.Builder
            .obtain(body, 0, body.length, bodyPaint, contentWidth)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(4f, 1.15f)
            .setIncludePad(false)
            .build()

        val document = PdfDocument()
        var currentLine = 0
        var pageNum = 0
        val totalLines = fullLayout.lineCount.coerceAtLeast(1)
        val dateStamp = SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault()).format(Date())

        try {
            do {
                pageNum++
                val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create()
                val page = document.startPage(pageInfo)
                val canvas = page.canvas
                canvas.drawColor(Color.WHITE)

                var startY = if (pageNum == 1) {
                    val titleLayout = StaticLayout.Builder
                        .obtain(title, 0, title.length, titlePaint, contentWidth)
                        .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                        .setIncludePad(false)
                        .build()
                    canvas.save()
                    canvas.translate(marginH.toFloat(), topHeaderY)
                    titleLayout.draw(canvas)
                    canvas.restore()

                    val metaY = topHeaderY + titleLayout.height + 10f
                    canvas.drawText("CoreX AI • $dateStamp", marginH.toFloat(), metaY, metaPaint)
                    val lineY = metaY + 10f
                    canvas.drawLine(marginH.toFloat(), lineY, (pageWidth - marginH).toFloat(), lineY, dividerPaint)
                    max(bodyTopFirst, lineY + 18f)
                } else {
                    bodyTopNext
                }

                val maxBodyY = pageHeight - bottomMargin
                val startTopPx = fullLayout.getLineTop(currentLine)
                var endLine = currentLine
                while (endLine < totalLines) {
                    val lineBottomRelative = fullLayout.getLineBottom(endLine) - startTopPx
                    if (startY + lineBottomRelative > maxBodyY && endLine > currentLine) {
                        break
                    }
                    endLine++
                }

                canvas.save()
                canvas.translate(marginH.toFloat(), startY - startTopPx)
                val clipBottom = startTopPx + (maxBodyY - startY)
                canvas.clipRect(0f, startTopPx.toFloat(), contentWidth.toFloat(), clipBottom)
                fullLayout.draw(canvas)
                canvas.restore()

                canvas.drawText(
                    "CoreX • Sahifa $pageNum",
                    marginH.toFloat(),
                    (pageHeight - 24).toFloat(),
                    metaPaint
                )

                document.finishPage(page)
                currentLine = endLine
            } while (currentLine < totalLines)

            FileOutputStream(outFile).use { fos ->
                document.writeTo(fos)
            }
        } finally {
            document.close()
        }
        return pageNum
    }

    private fun buildWordDocHtml(title: String, content: String): String {
        val escapedTitle = escapeHtml(title)
        val paragraphs = content.split("\n").joinToString("\n") { line ->
            val trimmed = line.trim()
            when {
                trimmed.startsWith("### ") -> "<h3>${escapeHtml(trimmed.removePrefix("### "))}</h3>"
                trimmed.startsWith("## ") -> "<h2>${escapeHtml(trimmed.removePrefix("## "))}</h2>"
                trimmed.startsWith("# ") -> "<h1>${escapeHtml(trimmed.removePrefix("# "))}</h1>"
                trimmed.startsWith("- ") || trimmed.startsWith("* ") ->
                    "<p style='margin-left:18pt;'>• ${escapeHtml(trimmed.drop(2))}</p>"
                trimmed.isBlank() -> "<p>&nbsp;</p>"
                else -> "<p>${escapeHtml(line)}</p>"
            }
        }
        return """
            <html xmlns:o="urn:schemas-microsoft-com:office:office"
                  xmlns:w="urn:schemas-microsoft-com:office:word"
                  xmlns="http://www.w3.org/TR/REC-html40">
            <head>
              <meta charset="utf-8" />
              <title>$escapedTitle</title>
              <style>
                body { font-family: Calibri, Arial, sans-serif; color: #16222E; line-height: 1.5; margin: 28pt; }
                h1 { color: #0E7490; border-bottom: 2px solid #14B8A6; padding-bottom: 6pt; }
                h2, h3 { color: #0F4C5C; margin-top: 14pt; }
                p { font-size: 11.5pt; margin: 6pt 0; }
              </style>
            </head>
            <body>
              <h1>$escapedTitle</h1>
              $paragraphs
            </body>
            </html>
        """.trimIndent()
    }

    private fun buildStandaloneHtml(title: String, content: String): String {
        val escapedTitle = escapeHtml(title)
        val escapedBody = escapeHtml(content).replace("\n", "<br/>")
        return """
            <!doctype html>
            <html lang="uz">
            <head>
              <meta charset="utf-8"/>
              <meta name="viewport" content="width=device-width,initial-scale=1"/>
              <title>$escapedTitle</title>
              <style>
                body { font-family: system-ui, -apple-system, sans-serif; max-width: 780px; margin: 32px auto; padding: 0 20px; color: #111827; line-height: 1.65; }
                h1 { color: #0F766E; border-bottom: 2px solid #2DD4BF; padding-bottom: 10px; }
                .card { background: #F8FAFC; border: 1px solid #E2E8F0; border-radius: 16px; padding: 20px; }
              </style>
            </head>
            <body>
              <h1>$escapedTitle</h1>
              <div class="card">$escapedBody</div>
            </body>
            </html>
        """.trimIndent()
    }

    private fun escapeHtml(raw: String): String =
        raw.replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")

    suspend fun createMp4Video(
        context: Context,
        title: String,
        scenes: List<VideoSceneInput>,
        orientation: String = "portrait",
        generateAiVisuals: Boolean = false
    ): GeneratedVideoResult = withContext(Dispatchers.IO) {
        val safeTitle = title.ifBlank { "CoreX Video" }
        val cleanScenes = scenes.ifEmpty {
            listOf(
                VideoSceneInput(safeTitle, "CoreX AI Video Studio", 3),
                VideoSceneInput("Asosiy fikr", "Kalitsiz va istalgan model bilan tayyorlangan lavha", 3)
            )
        }.take(8)

        val isLandscape = orientation.equals("landscape", ignoreCase = true)
        val width = if (isLandscape) 1024 else 576
        val height = if (isLandscape) 576 else 1024
        val fps = 15

        // Load supplied scene bitmaps or optionally generate 1 AI backdrop if enabled
        val sceneBitmaps = mutableListOf<Bitmap?>()
        var generatedBackdropPath: String? = null
        if (generateAiVisuals && cleanScenes.none { !it.backgroundImagePath.isNullOrBlank() }) {
            val aiRes = runCatching {
                generateOrEditImageKeyless(
                    context = context,
                    prompt = "Atmospheric clean cinematic editorial illustration for: $safeTitle. ${cleanScenes.first().headline}. No text.",
                    aspectHint = if (isLandscape) "16:9" else "9:16"
                )
            }.getOrNull()
            if (aiRes?.success == true) {
                generatedBackdropPath = aiRes.filePath
            }
        }

        for ((idx, scene) in cleanScenes.withIndex()) {
            val path = scene.backgroundImagePath ?: if (idx == 0) generatedBackdropPath else null
            val bmp = path?.let {
                runCatching {
                    val f = File(it)
                    if (f.exists()) BitmapFactory.decodeFile(it) else null
                }.getOrNull()
            }
            sceneBitmaps.add(bmp)
        }

        val ts = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val fileName = "corex_video_$ts.mp4"
        val outFile = File(outputDir(context), fileName)

        var codec: MediaCodec? = null
        var muxer: MediaMuxer? = null
        var muxerStarted = false
        val frameBitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val frameCanvas = Canvas(frameBitmap)
        val argbPixels = IntArray(width * height)

        try {
            val format = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, width, height).apply {
                setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Flexible)
                setInteger(MediaFormat.KEY_BIT_RATE, 1_800_000)
                setInteger(MediaFormat.KEY_FRAME_RATE, fps)
                setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
            }

            codec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
            codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            codec.start()

            muxer = MediaMuxer(outFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            var trackIndex = -1
            val bufferInfo = MediaCodec.BufferInfo()

            val totalDurationSec = cleanScenes.sumOf { it.durationSec.coerceIn(2, 6) }
            val totalFrames = totalDurationSec * fps
            var globalFrame = 0

            val drainResult: (Boolean) -> Unit = { endOfStream ->
                if (endOfStream) {
                    val eosIdx = codec.dequeueInputBuffer(15_000L)
                    if (eosIdx >= 0) {
                        codec.queueInputBuffer(
                            eosIdx,
                            0,
                            0,
                            globalFrame.toLong() * 1_000_000L / fps,
                            MediaCodec.BUFFER_FLAG_END_OF_STREAM
                        )
                    }
                }
                var done = false
                while (!done) {
                    val outIdx = codec.dequeueOutputBuffer(bufferInfo, 10_000L)
                    when {
                        outIdx == MediaCodec.INFO_TRY_AGAIN_LATER -> {
                            if (!endOfStream) done = true
                        }
                        outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            if (!muxerStarted) {
                                trackIndex = muxer.addTrack(codec.outputFormat)
                                muxer.start()
                                muxerStarted = true
                            }
                        }
                        outIdx >= 0 -> {
                            val encoded = codec.getOutputBuffer(outIdx)
                            if (encoded != null && bufferInfo.size > 0 &&
                                (bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0 &&
                                muxerStarted
                            ) {
                                encoded.position(bufferInfo.offset)
                                encoded.limit(bufferInfo.offset + bufferInfo.size)
                                muxer.writeSampleData(trackIndex, encoded, bufferInfo)
                            }
                            codec.releaseOutputBuffer(outIdx, false)
                            if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                                done = true
                            }
                        }
                    }
                }
            }

            cleanScenes.forEachIndexed { sceneIdx, scene ->
                val sceneFrames = scene.durationSec.coerceIn(2, 6) * fps
                val bgBmp = sceneBitmaps.getOrNull(sceneIdx)
                for (localFrame in 0 until sceneFrames) {
                    val sceneProgress = localFrame.toFloat() / max(1, sceneFrames - 1).toFloat()
                    val overallProgress = globalFrame.toFloat() / max(1, totalFrames - 1).toFloat()

                    renderVideoFrame(
                        canvas = frameCanvas,
                        width = width,
                        height = height,
                        videoTitle = safeTitle,
                        sceneIndex = sceneIdx,
                        sceneCount = cleanScenes.size,
                        scene = scene,
                        bgBitmap = bgBmp,
                        sceneProgress = sceneProgress,
                        overallProgress = overallProgress
                    )

                    val inIdx = codec.dequeueInputBuffer(20_000L)
                    if (inIdx >= 0) {
                        val ptsUs = globalFrame.toLong() * 1_000_000L / fps
                        frameBitmap.getPixels(argbPixels, 0, width, 0, 0, width, height)
                        val inputImage = runCatching { codec.getInputImage(inIdx) }.getOrNull()
                        if (inputImage != null) {
                            val bytesWritten = writeArgbToYuvImage(argbPixels, width, height, inputImage)
                            inputImage.close()
                            codec.queueInputBuffer(inIdx, 0, bytesWritten, ptsUs, 0)
                        } else {
                            val buf = codec.getInputBuffer(inIdx)
                            if (buf != null) {
                                val size = writeArgbToNv12Buffer(argbPixels, width, height, buf)
                                codec.queueInputBuffer(inIdx, 0, size, ptsUs, 0)
                            } else {
                                codec.queueInputBuffer(inIdx, 0, 0, ptsUs, 0)
                            }
                        }
                    }
                    drainResult(false)
                    globalFrame++
                }
            }

            drainResult(true)

            if (!outFile.exists() || outFile.length() == 0L) {
                return@withContext GeneratedVideoResult(false, message = "MP4 video fayli bo'sh chiqdi.")
            }

            GeneratedVideoResult(
                success = true,
                filePath = outFile.absolutePath,
                displayName = fileName,
                mimeType = "video/mp4",
                durationSec = totalDurationSec,
                sceneCount = cleanScenes.size,
                width = width,
                height = height,
                message = "MP4 video yaratildi: $fileName (${totalDurationSec}s, ${cleanScenes.size} sahna, ${width}x${height})"
            )
        } catch (e: Exception) {
            Log.e(TAG, "MP4 video creation failed", e)
            runCatching { outFile.delete() }
            GeneratedVideoResult(false, message = "Video yaratishda xatolik: ${e.localizedMessage ?: "MediaCodec xatosi"}")
        } finally {
            runCatching { codec?.stop() }
            runCatching { codec?.release() }
            runCatching { if (muxerStarted) muxer?.stop() }
            runCatching { muxer?.release() }
            frameBitmap.recycle()
            sceneBitmaps.forEach { it?.recycle() }
        }
    }

    private fun renderVideoFrame(
        canvas: Canvas,
        width: Int,
        height: Int,
        videoTitle: String,
        sceneIndex: Int,
        sceneCount: Int,
        scene: VideoSceneInput,
        bgBitmap: Bitmap?,
        sceneProgress: Float,
        overallProgress: Float
    ) {
        val palettes = listOf(
            intArrayOf(Color.rgb(9, 20, 38), Color.rgb(12, 74, 110), Color.rgb(15, 118, 110)),
            intArrayOf(Color.rgb(18, 22, 46), Color.rgb(55, 48, 163), Color.rgb(14, 116, 144)),
            intArrayOf(Color.rgb(14, 28, 34), Color.rgb(13, 148, 136), Color.rgb(37, 99, 235)),
            intArrayOf(Color.rgb(25, 21, 40), Color.rgb(109, 40, 217), Color.rgb(8, 145, 178))
        )
        val pal = palettes[sceneIndex % palettes.size]

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, width.toFloat(), height.toFloat(),
                pal, null, Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)

        if (bgBitmap != null && !bgBitmap.isRecycled) {
            val scaleZoom = 1.0f + 0.12f * sceneProgress
            val imgRatio = bgBitmap.width.toFloat() / max(1, bgBitmap.height).toFloat()
            val viewRatio = width.toFloat() / max(1, height).toFloat()
            val baseW: Float
            val baseH: Float
            if (imgRatio > viewRatio) {
                baseH = height * scaleZoom
                baseW = baseH * imgRatio
            } else {
                baseW = width * scaleZoom
                baseH = baseW / imgRatio
            }
            val left = (width - baseW) * 0.5f
            val top = (height - baseH) * 0.5f
            val dest = RectF(left, top, left + baseW, top + baseH)
            canvas.drawBitmap(bgBitmap, null, dest, Paint(Paint.FILTER_BITMAP_FLAG))

            val scrim = Paint().apply {
                shader = LinearGradient(
                    0f, 0f, 0f, height.toFloat(),
                    intArrayOf(Color.argb(110, 8, 15, 28), Color.argb(140, 8, 15, 28), Color.argb(215, 6, 12, 22)),
                    floatArrayOf(0f, 0.45f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), scrim)
        } else {
            // Subtle animated ambient aura circles
            val orbX = width * (0.5f + 0.18f * cos(sceneProgress * 3.14f + sceneIndex))
            val orbY = height * (0.34f + 0.08f * sin(sceneProgress * 3.14f))
            val orbPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(52, 45, 212, 191)
            }
            canvas.drawCircle(orbX, orbY, min(width, height) * 0.34f, orbPaint)
            val orb2 = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(40, 139, 92, 246)
            }
            canvas.drawCircle(width - orbX * 0.6f, height * 0.68f, min(width, height) * 0.28f, orb2)
        }

        val fadeAlpha = when {
            sceneProgress < 0.12f -> ((sceneProgress / 0.12f) * 255).toInt().coerceIn(40, 255)
            sceneProgress > 0.90f -> (((1f - sceneProgress) / 0.10f) * 255).toInt().coerceIn(40, 255)
            else -> 255
        }

        // Top badge pill
        val padH = width * 0.07f
        val pillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb((fadeAlpha * 0.42f).toInt(), 255, 255, 255)
        }
        val pillTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(fadeAlpha, 255, 255, 255)
            textSize = (width * 0.031f).coerceIn(18f, 26f)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val badgeText = "${sceneIndex + 1} / $sceneCount  •  $videoTitle"
        val badgeBounds = Rect()
        pillTextPaint.getTextBounds(badgeText, 0, min(badgeText.length, 32), badgeBounds)
        val badgeDisplay = if (badgeText.length > 34) badgeText.take(33) + "…" else badgeText
        val pillW = min(width - padH * 2, pillTextPaint.measureText(badgeDisplay) + 36f)
        val pillRect = RectF(padH, height * 0.06f, padH + pillW, height * 0.06f + 46f)
        canvas.drawRoundRect(pillRect, 23f, 23f, pillPaint)
        canvas.drawText(badgeDisplay, pillRect.left + 18f, pillRect.centerY() + 8f, pillTextPaint)

        // Headline + caption card
        val textWidth = (width - padH * 2).toInt().coerceAtLeast(100)
        val slideOffset = (1f - min(1f, sceneProgress / 0.18f)) * 22f

        val headlinePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(fadeAlpha, 255, 255, 255)
            textSize = (width * 0.072f).coerceIn(32f, 52f)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            setShadowLayer(8f, 0f, 3f, Color.argb(140, 0, 0, 0))
        }
        val captionPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb((fadeAlpha * 0.92f).toInt(), 226, 232, 240)
            textSize = (width * 0.042f).coerceIn(20f, 30f)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            setShadowLayer(6f, 0f, 2f, Color.argb(120, 0, 0, 0))
        }

        val headlineLayout = StaticLayout.Builder
            .obtain(scene.headline, 0, scene.headline.length, headlinePaint, textWidth)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(4f, 1.08f)
            .setMaxLines(4)
            .build()
        val captionLayout = StaticLayout.Builder
            .obtain(scene.caption, 0, scene.caption.length, captionPaint, textWidth)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(4f, 1.15f)
            .setMaxLines(5)
            .build()

        val blockHeight = headlineLayout.height + 18f + captionLayout.height
        val blockStartY = (height * 0.56f - blockHeight * 0.35f).coerceIn(height * 0.22f, height * 0.78f - blockHeight) + slideOffset

        canvas.save()
        canvas.translate(padH, blockStartY)
        headlineLayout.draw(canvas)
        canvas.translate(0f, headlineLayout.height + 18f)
        captionLayout.draw(canvas)
        canvas.restore()

        // Bottom overall progress bar
        val barTop = height - height * 0.065f
        val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(80, 255, 255, 255)
        }
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(45, 212, 191)
        }
        val trackRect = RectF(padH, barTop, width - padH, barTop + 8f)
        canvas.drawRoundRect(trackRect, 4f, 4f, trackPaint)
        val fillRect = RectF(padH, barTop, padH + (width - padH * 2) * overallProgress.coerceIn(0f, 1f), barTop + 8f)
        canvas.drawRoundRect(fillRect, 4f, 4f, fillPaint)
    }

    private fun writeArgbToYuvImage(
        argb: IntArray,
        width: Int,
        height: Int,
        image: Image
    ): Int {
        val planes = image.planes
        val yBuf = planes[0].buffer
        val uBuf = planes[1].buffer
        val vBuf = planes[2].buffer

        val yRowStride = planes[0].rowStride
        val yPixStride = planes[0].pixelStride
        val uRowStride = planes[1].rowStride
        val uPixStride = planes[1].pixelStride
        val vRowStride = planes[2].rowStride
        val vPixStride = planes[2].pixelStride

        for (j in 0 until height) {
            val yRowOffset = j * yRowStride
            val uvRow = j / 2
            val uRowOffset = uvRow * uRowStride
            val vRowOffset = uvRow * vRowStride
            for (i in 0 until width) {
                val pixel = argb[j * width + i]
                val r = (pixel shr 16) and 0xFF
                val g = (pixel shr 8) and 0xFF
                val b = pixel and 0xFF

                val y = (((66 * r + 129 * g + 25 * b + 128) shr 8) + 16).coerceIn(0, 255)
                yBuf.put(yRowOffset + i * yPixStride, y.toByte())

                if ((j and 1) == 0 && (i and 1) == 0) {
                    val u = (((-38 * r - 74 * g + 112 * b + 128) shr 8) + 128).coerceIn(0, 255)
                    val v = (((112 * r - 94 * g - 18 * b + 128) shr 8) + 128).coerceIn(0, 255)
                    val uvCol = i / 2
                    uBuf.put(uRowOffset + uvCol * uPixStride, u.toByte())
                    vBuf.put(vRowOffset + uvCol * vPixStride, v.toByte())
                }
            }
        }
        return width * height * 3 / 2
    }

    private fun writeArgbToNv12Buffer(
        argb: IntArray,
        width: Int,
        height: Int,
        buffer: java.nio.ByteBuffer
    ): Int {
        buffer.clear()
        val frameSize = width * height
        var yIndex = 0
        var uvIndex = frameSize
        val totalSize = frameSize * 3 / 2
        if (buffer.capacity() < totalSize) return 0

        for (j in 0 until height) {
            for (i in 0 until width) {
                val pixel = argb[j * width + i]
                val r = (pixel shr 16) and 0xFF
                val g = (pixel shr 8) and 0xFF
                val b = pixel and 0xFF

                val y = (((66 * r + 129 * g + 25 * b + 128) shr 8) + 16).coerceIn(0, 255)
                buffer.put(yIndex++, y.toByte())

                if ((j and 1) == 0 && (i and 1) == 0) {
                    val u = (((-38 * r - 74 * g + 112 * b + 128) shr 8) + 128).coerceIn(0, 255)
                    val v = (((112 * r - 94 * g - 18 * b + 128) shr 8) + 128).coerceIn(0, 255)
                    buffer.put(uvIndex++, u.toByte())
                    buffer.put(uvIndex++, v.toByte())
                }
            }
        }
        return totalSize
    }

    private fun scaleBitmapDown(bitmap: Bitmap?, maxDimension: Int): Bitmap? {
        bitmap ?: return null
        val w = bitmap.width
        val h = bitmap.height
        if (w <= maxDimension && h <= maxDimension) return bitmap
        val ratio = w.toFloat() / max(1, h).toFloat()
        val (newW, newH) = if (ratio > 1f) {
            maxDimension to (maxDimension / ratio).toInt().coerceAtLeast(1)
        } else {
            (maxDimension * ratio).toInt().coerceAtLeast(1) to maxDimension
        }
        val scaled = Bitmap.createScaledBitmap(bitmap, newW, newH, true)
        if (scaled != bitmap) bitmap.recycle()
        return scaled
    }

    fun parseVideoScenesInput(raw: String, fallbackTitle: String): List<VideoSceneInput> {
        val trimmed = raw.trim()
        if (trimmed.isBlank()) {
            return listOf(VideoSceneInput(fallbackTitle, "CoreX AI Video Studio", 3))
        }
        if (trimmed.startsWith("[")) {
            runCatching {
                val arr = JSONArray(trimmed)
                val out = mutableListOf<VideoSceneInput>()
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val head = obj.optString("headline").ifBlank { obj.optString("title", "Sahna ${i + 1}") }
                    val cap = obj.optString("caption").ifBlank { obj.optString("text", "") }
                    val dur = obj.optInt("durationSec", 3).coerceIn(2, 6)
                    val img = obj.optString("imagePath").takeIf { it.isNotBlank() }
                    out.add(VideoSceneInput(head, cap, dur, img))
                }
                if (out.isNotEmpty()) return out
            }
        }
        return trimmed.lines()
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .mapIndexed { idx, line ->
                val parts = line.split("|", limit = 2)
                if (parts.size == 2) {
                    VideoSceneInput(parts[0].trim(), parts[1].trim(), 3)
                } else {
                    VideoSceneInput(
                        headline = if (idx == 0) fallbackTitle else "Qadam ${idx + 1}",
                        caption = line,
                        durationSec = 3
                    )
                }
            }
            .ifEmpty { listOf(VideoSceneInput(fallbackTitle, trimmed, 4)) }
    }
}
