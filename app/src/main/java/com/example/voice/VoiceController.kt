package com.example.voice

import android.content.Context
import android.content.Intent
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import com.example.data.AppLanguage
import com.example.data.TtsEngineMode
import com.example.data.UserSettings
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.InlineDataPart
import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.SpeechConfig
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.Voice
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Locale
import java.util.concurrent.TimeUnit

private const val TAG = "VoiceController"
private const val GEMINI_TTS_MODEL = "gemini-3.1-flash-tts-preview"
private const val GEMINI_STT_MODEL = "gemini-3.5-flash-lite"

data class VoiceState(
    val isListening: Boolean = false,
    val partialTranscript: String = "",
    val isSpeaking: Boolean = false,
    val isSynthesizingAudio: Boolean = false,
    val isKeylessSttRecording: Boolean = false,
    val speechAvailable: Boolean = true,
    val voiceError: String? = null
)

private data class SynthesizedAudio(
    val bytes: ByteArray,
    val fileExtension: String
)

class VoiceController(context: Context) {
    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var speechRecognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var mediaPlayer: MediaPlayer? = null
    private var ttsJob: Job? = null
    private var sttJob: Job? = null
    private var pendingDoneCallback: (() -> Unit)? = null

    // Fallback keyless voice recording via MediaRecorder + Firebase AI when SpeechRecognizer is unavailable
    private var mediaRecorder: MediaRecorder? = null
    private var recordedAudioFile: File? = null
    private var recorderLanguage: AppLanguage = AppLanguage.UZ
    private var recorderOnFinalResult: ((String) -> Unit)? = null
    private var recorderOnError: ((String) -> Unit)? = null

    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .build()

    private val keylessSttModel by lazy {
        Firebase.ai.generativeModel(
            modelName = GEMINI_STT_MODEL,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.MINIMAL
                }
            }
        )
    }

    private val _state = MutableStateFlow(
        VoiceState(speechAvailable = true)
    )
    val state: StateFlow<VoiceState> = _state.asStateFlow()

    init {
        tts = TextToSpeech(appContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                setTtsLocale(AppLanguage.UZ)
                tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {}

                    override fun onDone(utteranceId: String?) {
                        mainHandler.post {
                            _state.value = _state.value.copy(isSpeaking = false, isSynthesizingAudio = false)
                            val cb = pendingDoneCallback
                            pendingDoneCallback = null
                            cb?.invoke()
                        }
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        mainHandler.post {
                            _state.value = _state.value.copy(isSpeaking = false, isSynthesizingAudio = false)
                            val cb = pendingDoneCallback
                            pendingDoneCallback = null
                            cb?.invoke()
                        }
                    }
                })
                ttsReady = true
            }
        }
    }

    private fun setTtsLocale(language: AppLanguage) {
        val locale = when (language) {
            AppLanguage.UZ -> Locale("uz", "UZ")
            AppLanguage.RU -> Locale("ru", "RU")
            AppLanguage.EN -> Locale.US
        }
        val res = tts?.setLanguage(locale)
        if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
            if (language == AppLanguage.UZ) {
                val fallback = tts?.setLanguage(Locale("tr", "TR"))
                if (fallback == TextToSpeech.LANG_MISSING_DATA || fallback == TextToSpeech.LANG_NOT_SUPPORTED) {
                    tts?.setLanguage(Locale.getDefault())
                }
            } else {
                tts?.setLanguage(Locale.getDefault())
            }
        }
    }

    fun startListening(
        language: AppLanguage = AppLanguage.UZ,
        onError: ((String) -> Unit)? = null,
        onFinalResult: (String) -> Unit
    ) {
        if (!SpeechRecognizer.isRecognitionAvailable(appContext)) {
            startKeylessAudioRecorder(language, onError, onFinalResult)
            return
        }

        stopListening()
        val recognizer = SpeechRecognizer.createSpeechRecognizer(appContext)
        speechRecognizer = recognizer

        recognizer.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                _state.value = _state.value.copy(
                    isListening = true,
                    isKeylessSttRecording = false,
                    partialTranscript = "",
                    voiceError = null
                )
            }

            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {
                _state.value = _state.value.copy(isListening = false)
            }

            override fun onError(error: Int) {
                if (error == SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED ||
                    error == SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE
                ) {
                    // System recognizer lacks Uzbek pack — switch seamlessly to CoreX Keyless audio recording
                    try {
                        recognizer.destroy()
                    } catch (_: Exception) {
                    }
                    speechRecognizer = null
                    startKeylessAudioRecorder(language, onError, onFinalResult)
                    return
                }

                val message = when (error) {
                    SpeechRecognizer.ERROR_NO_MATCH -> when (language) {
                        AppLanguage.UZ -> "Ovoz aniqlanmadi, qayta urinib ko'ring."
                        AppLanguage.RU -> "Речь не распознана, попробуйте снова."
                        AppLanguage.EN -> "No speech matched, please try again."
                    }
                    SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> when (language) {
                        AppLanguage.UZ -> "Ovoz kiritish vaqti tugadi."
                        AppLanguage.RU -> "Время ожидания речи истекло."
                        AppLanguage.EN -> "Listening timed out."
                    }
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ->
                        "Mikrofon ruxsati berilmagan."
                    SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                        "Ovoz tanish uchun internet aloqasi kerak."
                    else -> "Ovozni tanib bo'lmadi."
                }
                _state.value = _state.value.copy(
                    isListening = false,
                    isKeylessSttRecording = false,
                    voiceError = message
                )
                onError?.invoke(message)
            }

            override fun onResults(results: Bundle?) {
                val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                val finalText = matches?.firstOrNull().orEmpty().trim()
                _state.value = _state.value.copy(
                    isListening = false,
                    isKeylessSttRecording = false,
                    partialTranscript = ""
                )
                if (finalText.isNotBlank()) {
                    onFinalResult(finalText)
                } else {
                    onError?.invoke("Bo'sh ovoz natijasi")
                }
            }

            override fun onPartialResults(partialResults: Bundle?) {
                val partial = partialResults
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    .orEmpty()
                if (partial.isNotBlank()) {
                    _state.value = _state.value.copy(partialTranscript = partial)
                }
            }

            override fun onEvent(eventType: Int, params: Bundle?) {}
        })

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, language.localeTag)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        }
        try {
            recognizer.startListening(intent)
        } catch (e: Exception) {
            Log.w(TAG, "SpeechRecognizer start failed; trying keyless audio recorder", e)
            try {
                recognizer.destroy()
            } catch (_: Exception) {
            }
            speechRecognizer = null
            startKeylessAudioRecorder(language, onError, onFinalResult)
        }
    }

    private fun startKeylessAudioRecorder(
        language: AppLanguage,
        onError: ((String) -> Unit)?,
        onFinalResult: (String) -> Unit
    ) {
        stopListeningInternal(discardRecording = true)
        try {
            val dir = File(appContext.cacheDir, "stt").apply { mkdirs() }
            val outFile = File(dir, "voice_${System.currentTimeMillis()}.m4a")
            val recorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(appContext)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            recorder.apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioEncodingBitRate(64_000)
                setAudioSamplingRate(16_000)
                setOutputFile(outFile.absolutePath)
                prepare()
                start()
            }
            mediaRecorder = recorder
            recordedAudioFile = outFile
            recorderLanguage = language
            recorderOnFinalResult = onFinalResult
            recorderOnError = onError

            _state.value = _state.value.copy(
                isListening = true,
                isKeylessSttRecording = true,
                partialTranscript = when (language) {
                    AppLanguage.UZ -> "Gapiring... tugatgach mikrofonni bosing"
                    AppLanguage.RU -> "Говорите... нажмите микрофон по завершении"
                    AppLanguage.EN -> "Speak... tap mic when finished"
                },
                voiceError = null
            )
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start keyless audio recorder", e)
            val msg = "Mikrofonni ishga tushirib bo'lmadi: ${e.localizedMessage ?: "Xatolik"}"
            _state.value = _state.value.copy(
                isListening = false,
                isKeylessSttRecording = false,
                voiceError = msg
            )
            onError?.invoke(msg)
        }
    }

    fun stopListening() {
        if (mediaRecorder != null && _state.value.isKeylessSttRecording) {
            finishKeylessAudioRecordingAndTranscribe()
            return
        }
        stopListeningInternal(discardRecording = true)
    }

    private fun finishKeylessAudioRecordingAndTranscribe() {
        val file = recordedAudioFile
        val lang = recorderLanguage
        val onFinal = recorderOnFinalResult
        val onErr = recorderOnError
        recordedAudioFile = null
        recorderOnFinalResult = null
        recorderOnError = null

        try {
            mediaRecorder?.stop()
        } catch (e: Exception) {
            Log.w(TAG, "MediaRecorder stop warning", e)
        }
        try {
            mediaRecorder?.release()
        } catch (_: Exception) {
        }
        mediaRecorder = null

        _state.value = _state.value.copy(
            isListening = false,
            isKeylessSttRecording = false,
            partialTranscript = when (lang) {
                AppLanguage.UZ -> "Ovoz matnga aylantirilmoqda..."
                AppLanguage.RU -> "Распознавание речи..."
                AppLanguage.EN -> "Transcribing speech..."
            }
        )

        if (file == null || !file.exists() || file.length() < 512L) {
            file?.delete()
            _state.value = _state.value.copy(partialTranscript = "", voiceError = "Ovoz yozilmadi.")
            onErr?.invoke("Ovoz yozilmadi.")
            return
        }

        sttJob?.cancel()
        sttJob = scope.launch {
            try {
                val bytes = withContext(Dispatchers.IO) { file.readBytes() }
                file.delete()
                val langHint = when (lang) {
                    AppLanguage.UZ -> "O'zbek (lotin yozuvida)"
                    AppLanguage.RU -> "Русский"
                    AppLanguage.EN -> "English"
                }
                val promptContent = content {
                    inlineData(bytes, "audio/mp4")
                    text("Ushbu ovozli xabarni ($langHint) so'zma-so'z aniq matnga aylantir. Hech qanday izoh yoki qo'shimcha yozma, faqat aytilgan matnni qaytar.")
                }
                val resp = withTimeout(20_000L) {
                    keylessSttModel.generateContent(promptContent)
                }
                val transcript = resp.text.orEmpty().trim()
                _state.value = _state.value.copy(partialTranscript = "")
                if (transcript.isNotBlank()) {
                    onFinal?.invoke(transcript)
                } else {
                    val msg = "Ovozni matnga aylantirib bo'lmadi."
                    _state.value = _state.value.copy(voiceError = msg)
                    onErr?.invoke(msg)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Keyless Gemini STT failed", e)
                val msg = "Kalitsiz ovoz tanish xatosi: ${e.localizedMessage ?: "Internetni tekshiring"}"
                _state.value = _state.value.copy(partialTranscript = "", voiceError = msg)
                onErr?.invoke(msg)
            }
        }
    }

    private fun stopListeningInternal(discardRecording: Boolean) {
        try {
            speechRecognizer?.stopListening()
            speechRecognizer?.destroy()
        } catch (_: Exception) {
        } finally {
            speechRecognizer = null
        }
        try {
            mediaRecorder?.stop()
        } catch (_: Exception) {
        }
        try {
            mediaRecorder?.release()
        } catch (_: Exception) {
        }
        mediaRecorder = null
        if (discardRecording) {
            recordedAudioFile?.delete()
            recordedAudioFile = null
            recorderOnFinalResult = null
            recorderOnError = null
        }
        _state.value = _state.value.copy(
            isListening = false,
            isKeylessSttRecording = false
        )
    }

    fun speak(text: String) {
        speak(text = text, settings = UserSettings(), onDone = null)
    }

    fun speak(
        text: String,
        settings: UserSettings,
        onDone: (() -> Unit)? = null
    ) {
        val cleanText = cleanTextForSpeech(text)
        if (cleanText.isBlank()) {
            onDone?.invoke()
            return
        }

        stopSpeaking(invokePendingCallback = false)
        pendingDoneCallback = onDone
        _state.value = _state.value.copy(isSpeaking = true, isSynthesizingAudio = false, voiceError = null)

        val mode = settings.ttsMode
        val hasEleven = settings.elevenLabsApiKey.isNotBlank()
        val hasOpenAi = settings.openAiTtsApiKey.isNotBlank()

        when (mode) {
            TtsEngineMode.SYSTEM -> {
                speakWithSystemTts(cleanText, settings.appLanguage)
                return
            }
            TtsEngineMode.ELEVENLABS -> {
                launchRemoteTts(cleanText, settings, allowFallbackToSystem = false) {
                    if (!hasEleven) null else fetchElevenLabsAudio(
                        text = cleanText.take(1800),
                        apiKey = settings.elevenLabsApiKey,
                        voiceId = settings.elevenLabsVoiceId
                    )
                }
                return
            }
            TtsEngineMode.OPENAI_COMPAT -> {
                launchRemoteTts(cleanText, settings, allowFallbackToSystem = false) {
                    if (!hasOpenAi) null else fetchOpenAiCompatibleAudio(
                        text = cleanText.take(1800),
                        baseUrl = settings.openAiTtsBaseUrl,
                        apiKey = settings.openAiTtsApiKey
                    )
                }
                return
            }
            TtsEngineMode.GEMINI_KEYLESS -> {
                launchRemoteTts(cleanText, settings, allowFallbackToSystem = false) {
                    fetchGeminiKeylessAudio(
                        text = cleanText.take(1800),
                        voiceName = settings.geminiTtsVoice
                    )
                }
                return
            }
            TtsEngineMode.AUTO -> {
                launchRemoteTts(cleanText, settings, allowFallbackToSystem = true) {
                    when {
                        hasEleven -> fetchElevenLabsAudio(
                            text = cleanText.take(1800),
                            apiKey = settings.elevenLabsApiKey,
                            voiceId = settings.elevenLabsVoiceId
                        ) ?: fetchGeminiKeylessAudio(
                            text = cleanText.take(1800),
                            voiceName = settings.geminiTtsVoice
                        )
                        hasOpenAi -> fetchOpenAiCompatibleAudio(
                            text = cleanText.take(1800),
                            baseUrl = settings.openAiTtsBaseUrl,
                            apiKey = settings.openAiTtsApiKey
                        ) ?: fetchGeminiKeylessAudio(
                            text = cleanText.take(1800),
                            voiceName = settings.geminiTtsVoice
                        )
                        else -> fetchGeminiKeylessAudio(
                            text = cleanText.take(1800),
                            voiceName = settings.geminiTtsVoice
                        )
                    }
                }
                return
            }
        }
    }

    private fun launchRemoteTts(
        cleanText: String,
        settings: UserSettings,
        allowFallbackToSystem: Boolean,
        fetcher: suspend () -> SynthesizedAudio?
    ) {
        _state.value = _state.value.copy(isSpeaking = true, isSynthesizingAudio = true)
        ttsJob = scope.launch {
            val audio = try {
                withContext(Dispatchers.IO) {
                    fetcher()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "TTS synthesis failed", e)
                null
            }

            _state.value = _state.value.copy(isSynthesizingAudio = false)

            if (audio != null) {
                playAudioBytes(audio.bytes, audio.fileExtension)
            } else if (allowFallbackToSystem) {
                speakWithSystemTts(cleanText, settings.appLanguage)
            } else {
                _state.value = _state.value.copy(
                    isSpeaking = false,
                    voiceError = if (settings.ttsMode == TtsEngineMode.GEMINI_KEYLESS) {
                        "CoreX kalitsiz ovoz sintezida xatolik yuz berdi. Internetni tekshiring yoki AUTO rejimdan foydalaning."
                    } else {
                        "Tashqi ovoz API xatosi. Kalit yoki serverni tekshiring."
                    }
                )
                val cb = pendingDoneCallback
                pendingDoneCallback = null
                cb?.invoke()
            }
        }
    }

    @OptIn(PublicPreviewAPI::class)
    private suspend fun fetchGeminiKeylessAudio(
        text: String,
        voiceName: String
    ): SynthesizedAudio? {
        return try {
            val selectedVoice = voiceName.trim().ifBlank { "Kore" }
            val model = Firebase.ai.generativeModel(
                modelName = GEMINI_TTS_MODEL,
                generationConfig = generationConfig {
                    responseModalities = listOf(ResponseModality.AUDIO)
                    speechConfig = SpeechConfig(voice = Voice(selectedVoice))
                }
            )
            val response = withTimeout(25_000L) {
                model.generateContent(text)
            }
            val inlinePart = response.candidates
                .firstOrNull()
                ?.content
                ?.parts
                ?.filterIsInstance<InlineDataPart>()
                ?.firstOrNull()
                ?: return null

            normalizeAudioPayload(inlinePart.inlineData, inlinePart.mimeType)
        } catch (e: TimeoutCancellationException) {
            Log.w(TAG, "Gemini keyless TTS timed out", e)
            null
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Gemini keyless TTS failed", e)
            null
        }
    }

    private fun normalizeAudioPayload(rawBytes: ByteArray, mimeType: String): SynthesizedAudio? {
        if (rawBytes.isEmpty()) return null
        val lowerMime = mimeType.lowercase(Locale.US)
        val hasRiffHeader = rawBytes.size >= 12 &&
            rawBytes[0] == 'R'.code.toByte() &&
            rawBytes[1] == 'I'.code.toByte() &&
            rawBytes[2] == 'F'.code.toByte() &&
            rawBytes[3] == 'F'.code.toByte()

        if (hasRiffHeader || lowerMime.contains("wav")) {
            return SynthesizedAudio(rawBytes, "wav")
        }
        if (lowerMime.contains("mpeg") || lowerMime.contains("mp3")) {
            return SynthesizedAudio(rawBytes, "mp3")
        }
        if (lowerMime.contains("ogg") || lowerMime.contains("opus")) {
            return SynthesizedAudio(rawBytes, "ogg")
        }

        // Gemini audio/L16 or audio/pcm returns raw 16-bit mono PCM (usually 24000 Hz)
        val sampleRate = Regex("rate=(\\d+)").find(lowerMime)?.groupValues?.getOrNull(1)?.toIntOrNull()
            ?: 24_000
        val wavBytes = wrapPcmAsWav(pcmData = rawBytes, sampleRate = sampleRate, channels = 1, bitsPerSample = 16)
        return SynthesizedAudio(wavBytes, "wav")
    }

    private fun wrapPcmAsWav(
        pcmData: ByteArray,
        sampleRate: Int,
        channels: Int,
        bitsPerSample: Int
    ): ByteArray {
        val byteRate = sampleRate * channels * bitsPerSample / 8
        val blockAlign = channels * bitsPerSample / 8
        val dataSize = pcmData.size
        val chunkSize = 36 + dataSize

        val out = ByteArrayOutputStream(44 + dataSize)
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray(Charsets.US_ASCII))
            putInt(chunkSize)
            put("WAVE".toByteArray(Charsets.US_ASCII))
            put("fmt ".toByteArray(Charsets.US_ASCII))
            putInt(16) // PCM subchunk size
            putShort(1.toShort()) // AudioFormat = 1 (PCM)
            putShort(channels.toShort())
            putInt(sampleRate)
            putInt(byteRate)
            putShort(blockAlign.toShort())
            putShort(bitsPerSample.toShort())
            put("data".toByteArray(Charsets.US_ASCII))
            putInt(dataSize)
        }.array()
        out.write(header)
        out.write(pcmData)
        return out.toByteArray()
    }

    private fun speakWithSystemTts(cleanText: String, language: AppLanguage) {
        if (!ttsReady || tts == null) {
            _state.value = _state.value.copy(isSpeaking = false, isSynthesizingAudio = false)
            val cb = pendingDoneCallback
            pendingDoneCallback = null
            cb?.invoke()
            return
        }
        setTtsLocale(language)
        tts?.speak(cleanText.take(1600), TextToSpeech.QUEUE_FLUSH, null, "corex_tts_${System.currentTimeMillis()}")
    }

    private fun playAudioBytes(bytes: ByteArray, extension: String) {
        try {
            val dir = File(appContext.cacheDir, "tts").apply { mkdirs() }
            val file = File(dir, "speech_${System.currentTimeMillis()}.$extension")
            file.writeBytes(bytes)

            mediaPlayer?.release()
            val player = MediaPlayer().apply {
                setDataSource(file.absolutePath)
                setOnCompletionListener { mp ->
                    mp.release()
                    mediaPlayer = null
                    file.delete()
                    _state.value = _state.value.copy(isSpeaking = false, isSynthesizingAudio = false)
                    val cb = pendingDoneCallback
                    pendingDoneCallback = null
                    cb?.invoke()
                }
                setOnErrorListener { mp, _, _ ->
                    mp.release()
                    mediaPlayer = null
                    file.delete()
                    _state.value = _state.value.copy(isSpeaking = false, isSynthesizingAudio = false)
                    val cb = pendingDoneCallback
                    pendingDoneCallback = null
                    cb?.invoke()
                    true
                }
                prepare()
                start()
            }
            mediaPlayer = player
        } catch (e: Exception) {
            Log.e(TAG, "Failed to play remote TTS audio", e)
            _state.value = _state.value.copy(isSpeaking = false, isSynthesizingAudio = false)
            val cb = pendingDoneCallback
            pendingDoneCallback = null
            cb?.invoke()
        }
    }

    private fun fetchElevenLabsAudio(text: String, apiKey: String, voiceId: String): SynthesizedAudio? {
        return try {
            val id = voiceId.ifBlank { "EXAVITQu4vr4xnSDxMaL" }
            val bodyJson = JSONObject().apply {
                put("text", text)
                put("model_id", "eleven_multilingual_v2")
            }
            val request = Request.Builder()
                .url("https://api.elevenlabs.io/v1/text-to-speech/$id")
                .post(bodyJson.toString().toRequestBody("application/json".toMediaType()))
                .header("xi-api-key", apiKey)
                .header("Accept", "audio/mpeg")
                .build()
            httpClient.newCall(request).execute().use { resp ->
                if (!resp.isSuccessful) return null
                val bytes = resp.body?.bytes() ?: return null
                SynthesizedAudio(bytes, "mp3")
            }
        } catch (e: Exception) {
            Log.w(TAG, "ElevenLabs TTS failed", e)
            null
        }
    }

    private fun fetchOpenAiCompatibleAudio(text: String, baseUrl: String, apiKey: String): SynthesizedAudio? {
        return try {
            val cleanBase = baseUrl.trimEnd('/')
            val url = if (cleanBase.endsWith("/audio/speech")) cleanBase else "$cleanBase/audio/speech"
            val bodyJson = JSONObject().apply {
                put("model", "gpt-4o-mini-tts")
                put("input", text)
                put("voice", "alloy")
            }
            val req = Request.Builder()
                .url(url)
                .post(bodyJson.toString().toRequestBody("application/json".toMediaType()))
                .header("Authorization", "Bearer $apiKey")
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return null
                val bytes = resp.body?.bytes() ?: return null
                SynthesizedAudio(bytes, "mp3")
            }
        } catch (e: Exception) {
            Log.w(TAG, "OpenAI-compat TTS failed", e)
            null
        }
    }

    fun stopSpeaking(invokePendingCallback: Boolean = false) {
        ttsJob?.cancel()
        ttsJob = null
        try {
            tts?.stop()
        } catch (_: Exception) {
        }
        try {
            mediaPlayer?.stop()
            mediaPlayer?.release()
        } catch (_: Exception) {
        } finally {
            mediaPlayer = null
        }
        _state.value = _state.value.copy(isSpeaking = false, isSynthesizingAudio = false)
        val cb = pendingDoneCallback
        pendingDoneCallback = null
        if (invokePendingCallback) {
            cb?.invoke()
        }
    }

    fun clearError() {
        _state.value = _state.value.copy(voiceError = null)
    }

    fun release() {
        sttJob?.cancel()
        stopListeningInternal(discardRecording = true)
        stopSpeaking(invokePendingCallback = false)
        tts?.shutdown()
        tts = null
    }

    private fun cleanTextForSpeech(raw: String): String {
        return raw
            .replace(Regex("```[\\s\\S]*?```"), " Kod bloki. ")
            .replace(Regex("\\[([^\\]]+)\\]\\([^)]+\\)"), "$1")
            .replace(Regex("[#*`>_~]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }
}
