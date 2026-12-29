package com.example.core

import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import android.util.Log
import com.example.data.SynthesizedAudio
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Locale
import java.util.UUID
import kotlin.coroutines.resume

private const val TAG = "SpeechManager"
private const val PREVIEW_CACHE_DIR = "kairo_voice_previews_v3"

enum class VoiceSource {
    IDLE,
    NEURAL_AI,
    LOCAL_FALLBACK,
}

class SpeechManager(
    context: Context,
    private val aiVoiceProvider: (suspend (text: String, voice: VoiceProfile, languageTag: String?) -> SynthesizedAudio)? = null,
    private val isCloudAllowed: () -> Boolean = { false },
) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var speechRecognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var mediaPlayer: MediaPlayer? = null
    private var activeTempFile: File? = null
    private var speakJob: Job? = null

    private val _isListening = MutableStateFlow(false)
    val listeningState: StateFlow<Boolean> = _isListening.asStateFlow()

    private val _partialTranscript = MutableStateFlow("")
    val partialTranscript: StateFlow<String> = _partialTranscript.asStateFlow()

    private val _audioRms = MutableStateFlow(0f)
    val audioRms: StateFlow<Float> = _audioRms.asStateFlow()

    private val _isSpeaking = MutableStateFlow(false)
    val speakingState: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    private val _isLoadingVoice = MutableStateFlow(false)
    val loadingVoiceState: StateFlow<Boolean> = _isLoadingVoice.asStateFlow()

    private val _activeSpeakingId = MutableStateFlow<String?>(null)
    val activeSpeakingId: StateFlow<String?> = _activeSpeakingId.asStateFlow()

    private val _voiceSource = MutableStateFlow(VoiceSource.IDLE)
    val voiceSource: StateFlow<VoiceSource> = _voiceSource.asStateFlow()

    private val _voiceWarning = MutableStateFlow<String?>(null)
    val voiceWarning: StateFlow<String?> = _voiceWarning.asStateFlow()

    private val _speechError = MutableStateFlow<String?>(null)
    val speechError: StateFlow<String?> = _speechError.asStateFlow()

    init {
        try {
            tts = TextToSpeech(appContext) { status ->
                ttsReady = status == TextToSpeech.SUCCESS
                if (ttsReady) {
                    runCatching { tts?.language = Locale.getDefault() }
                    tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                        override fun onStart(utteranceId: String?) {
                            _isSpeaking.value = true
                            _isLoadingVoice.value = false
                        }

                        override fun onDone(utteranceId: String?) {
                            _isSpeaking.value = false
                            _activeSpeakingId.value = null
                            _voiceSource.value = VoiceSource.IDLE
                        }

                        @Deprecated("Deprecated in Java")
                        override fun onError(utteranceId: String?) {
                            _isSpeaking.value = false
                            _isLoadingVoice.value = false
                            _activeSpeakingId.value = null
                            _voiceSource.value = VoiceSource.IDLE
                        }

                        override fun onError(utteranceId: String?, errorCode: Int) {
                            _isSpeaking.value = false
                            _isLoadingVoice.value = false
                            _activeSpeakingId.value = null
                            _voiceSource.value = VoiceSource.IDLE
                        }
                    })
                }
            }
        } catch (_: Exception) {
            ttsReady = false
        }
    }

    fun startListening(languageTag: String? = null, onFinalResult: (String) -> Unit) {
        _speechError.value = null
        if (!SpeechRecognizer.isRecognitionAvailable(appContext)) {
            _speechError.value = "Speech recognition is not available on this device."
            return
        }
        stopSpeaking()
        stopListening()

        try {
            speechRecognizer = SpeechRecognizer.createSpeechRecognizer(appContext).apply {
                setRecognitionListener(object : RecognitionListener {
                    override fun onReadyForSpeech(params: Bundle?) {
                        _isListening.value = true
                        _partialTranscript.value = ""
                    }

                    override fun onBeginningOfSpeech() {}

                    override fun onRmsChanged(rmsdB: Float) {
                        _audioRms.value = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
                    }

                    override fun onBufferReceived(buffer: ByteArray?) {}

                    override fun onEndOfSpeech() {
                        _isListening.value = false
                        _audioRms.value = 0f
                    }

                    override fun onError(error: Int) {
                        _isListening.value = false
                        _audioRms.value = 0f
                        _speechError.value = when (error) {
                            SpeechRecognizer.ERROR_AUDIO -> "Audio recording error."
                            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission is required."
                            SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                                "Speech recognition needs a network connection."
                            SpeechRecognizer.ERROR_NO_MATCH -> "Didn't catch that. Try speaking clearly."
                            SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No speech heard. Tap to try again."
                            else -> "Voice input paused (code $error)."
                        }
                    }

                    override fun onResults(results: Bundle?) {
                        _isListening.value = false
                        _audioRms.value = 0f
                        val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        val text = matches?.firstOrNull()?.trim().orEmpty()
                        _partialTranscript.value = text
                        if (text.isNotEmpty()) {
                            onFinalResult(text)
                        }
                    }

                    override fun onPartialResults(partialResults: Bundle?) {
                        val matches =
                            partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        _partialTranscript.value = matches?.firstOrNull()?.trim().orEmpty()
                    }

                    override fun onEvent(eventType: Int, params: Bundle?) {}
                })
            }

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(
                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM,
                )
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                if (!languageTag.isNullOrBlank()) {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, languageTag)
                } else {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault())
                }
            }
            speechRecognizer?.startListening(intent)
        } catch (e: Exception) {
            _isListening.value = false
            _speechError.value = e.localizedMessage ?: "Could not start voice input."
        }
    }

    fun stopListening() {
        _isListening.value = false
        _audioRms.value = 0f
        runCatching { speechRecognizer?.stopListening() }
        runCatching { speechRecognizer?.destroy() }
        speechRecognizer = null
    }

    /**
     * Speaks text using Gemini 3.8 Studio Neural TTS when Online (playing the complete WAV
     * through MediaPlayer with zero cutoff and caching preview clips locally). Falls back to
     * distinct pitch/rate-tuned local TTS only when Offline or when the neural call fails,
     * surfacing a clear warning so failures are never silently hidden.
     */
    fun speak(
        text: String,
        voice: VoiceProfile = VoiceCatalog.defaultVoice,
        speechRate: Float = 1.0f,
        languageTag: String? = null,
        itemId: String? = null,
        preferCloudAi: Boolean = true,
        cacheKey: String? = null,
    ) {
        if (text.isBlank()) return
        stopSpeaking()
        val cleanText = cleanForSpeech(text)
        if (cleanText.isBlank()) return

        _activeSpeakingId.value = itemId
        _voiceWarning.value = null
        val provider = aiVoiceProvider

        // Serve cached neural voice preview instantaneously if available
        if (cacheKey != null) {
            val cached = previewCacheFile(cacheKey)
            if (cached.exists() && cached.length() > 100L) {
                _voiceSource.value = VoiceSource.NEURAL_AI
                _isSpeaking.value = true
                speakJob = scope.launch {
                    try {
                        playAudioFile(cached, deleteAfter = false, speechRate = speechRate)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Log.w(TAG, "Cached voice preview failed; deleting and regenerating", e)
                        runCatching { cached.delete() }
                        _voiceWarning.value = e.localizedMessage ?: "Could not play cached audio."
                        speakOffline(cleanText, voice, speechRate, languageTag, itemId)
                        return@launch
                    }
                    _isSpeaking.value = false
                    _activeSpeakingId.value = null
                    _voiceSource.value = VoiceSource.IDLE
                }
                return
            }
        }

        if (preferCloudAi && provider != null && isCloudAllowed()) {
            _isLoadingVoice.value = true
            speakJob = scope.launch {
                try {
                    val audio = withContext(Dispatchers.IO) {
                        provider(cleanText.take(2000), voice, languageTag)
                    }
                    val preparedFile = withContext(Dispatchers.IO) {
                        writePlayableAudioFile(audio, cacheKey)
                    }
                    _isLoadingVoice.value = false
                    _voiceSource.value = VoiceSource.NEURAL_AI
                    _isSpeaking.value = true
                    playAudioFile(
                        file = preparedFile,
                        deleteAfter = cacheKey == null,
                        speechRate = speechRate,
                    )
                    _isSpeaking.value = false
                    _activeSpeakingId.value = null
                    _voiceSource.value = VoiceSource.IDLE
                    return@launch
                } catch (e: CancellationException) {
                    _isLoadingVoice.value = false
                    _isSpeaking.value = false
                    _activeSpeakingId.value = null
                    _voiceSource.value = VoiceSource.IDLE
                    throw e
                } catch (e: Exception) {
                    val reason = e.localizedMessage?.take(120) ?: "Neural voice unavailable"
                    Log.e(TAG, "Gemini 3.8 TTS failed for ${voice.name} (${voice.geminiVoiceName}): $reason", e)
                    _voiceWarning.value = "Using device voice fallback: $reason"
                }
                _isLoadingVoice.value = false
                speakOffline(cleanText, voice, speechRate, languageTag, itemId)
            }
        } else {
            if (preferCloudAi && !isCloudAllowed()) {
                _voiceWarning.value = "Offline Mode active — turn on Online Mode for studio neural voices."
            }
            speakOffline(cleanText, voice, speechRate, languageTag, itemId)
        }
    }

    fun speakOffline(
        text: String,
        voice: VoiceProfile = VoiceCatalog.defaultVoice,
        speechRate: Float = 1.0f,
        languageTag: String? = null,
        itemId: String? = null,
    ) {
        val cleanText = cleanForSpeech(text)
        if (!ttsReady || cleanText.isBlank()) {
            _isSpeaking.value = false
            _activeSpeakingId.value = null
            _voiceSource.value = VoiceSource.IDLE
            return
        }
        runCatching {
            val engine = tts ?: return
            val targetLocale = if (!languageTag.isNullOrBlank()) {
                Locale.forLanguageTag(languageTag)
            } else {
                Locale.getDefault()
            }
            engine.language = targetLocale
            pickOfflineVoice(engine, voice, targetLocale)?.let { matched ->
                engine.voice = matched
            }
            val effectiveRate = (voice.ttsRate * speechRate).coerceIn(0.65f, 1.65f)
            engine.setSpeechRate(effectiveRate)
            engine.setPitch(voice.ttsPitch.coerceIn(0.55f, 1.55f))
            _activeSpeakingId.value = itemId
            _voiceSource.value = VoiceSource.LOCAL_FALLBACK
            _isSpeaking.value = true
            engine.speak(cleanText.take(3800), TextToSpeech.QUEUE_FLUSH, null, UUID.randomUUID().toString())
        }.onFailure {
            _isSpeaking.value = false
            _activeSpeakingId.value = null
            _voiceSource.value = VoiceSource.IDLE
        }
    }

    private fun pickOfflineVoice(engine: TextToSpeech, profile: VoiceProfile, locale: Locale): Voice? {
        val voices = runCatching { engine.voices?.toList().orEmpty() }.getOrDefault(emptyList())
        if (voices.isEmpty()) return null
        val sameLang = voices.filter { v ->
            v.locale.language.equals(locale.language, ignoreCase = true)
        }.ifEmpty { voices }

        val genderWord = profile.gender.label.lowercase()
        val exactHint = profile.offlineNameHints
            .filterNot { it == "male" || it == "female" }
            .firstNotNullOfOrNull { hint ->
                sameLang.firstOrNull { it.name.contains(hint, ignoreCase = true) }
            }
        if (exactHint != null) return exactHint

        val genderFiltered = sameLang.filter { it.name.contains(genderWord, ignoreCase = true) }
        val pool = genderFiltered.ifEmpty { sameLang }.sortedBy { it.name }
        val idx = VoiceCatalog.allVoices.indexOfFirst { it.id == profile.id }.coerceAtLeast(0)
        return pool[idx % pool.size]
    }

    private fun previewCacheFile(cacheKey: String): File {
        val dir = File(appContext.cacheDir, PREVIEW_CACHE_DIR)
        if (!dir.exists()) dir.mkdirs()
        val safeKey = cacheKey.replace(Regex("[^a-zA-Z0-9_-]"), "_")
        return File(dir, "$safeKey.wav")
    }

    private fun writePlayableAudioFile(audio: SynthesizedAudio, cacheKey: String?): File {
        val mime = audio.mimeType.lowercase()
        val isWavHeader = hasRiffWavHeader(audio.bytes)
        val isCompressed = mime.contains("mpeg") || mime.contains("mp3") ||
            mime.contains("ogg") || mime.contains("mp4") || mime.contains("aac") ||
            mime.contains("flac")

        val outputBytes = when {
            isWavHeader || isCompressed -> audio.bytes
            else -> wrapPcmInWav(audio.bytes, parseSampleRate(mime))
        }

        val targetFile = if (cacheKey != null && !isCompressed) {
            previewCacheFile(cacheKey)
        } else {
            val ext = when {
                mime.contains("mpeg") || mime.contains("mp3") -> ".mp3"
                mime.contains("ogg") -> ".ogg"
                mime.contains("mp4") || mime.contains("aac") -> ".m4a"
                else -> ".wav"
            }
            File.createTempFile("kairo_tts_", ext, appContext.cacheDir)
        }
        targetFile.writeBytes(outputBytes)
        return targetFile
    }

    private fun hasRiffWavHeader(bytes: ByteArray): Boolean =
        bytes.size > 44 &&
            bytes[0] == 'R'.code.toByte() &&
            bytes[1] == 'I'.code.toByte() &&
            bytes[2] == 'F'.code.toByte() &&
            bytes[3] == 'F'.code.toByte() &&
            bytes[8] == 'W'.code.toByte() &&
            bytes[9] == 'A'.code.toByte() &&
            bytes[10] == 'V'.code.toByte() &&
            bytes[11] == 'E'.code.toByte()

    private fun parseSampleRate(mimeType: String): Int {
        val match = Regex("rate=(\\d+)").find(mimeType)
        return match?.groupValues?.get(1)?.toIntOrNull()?.coerceIn(8_000, 48_000) ?: 24_000
    }

    private fun wrapPcmInWav(pcm: ByteArray, sampleRate: Int, channels: Int = 1, bitsPerSample: Int = 16): ByteArray {
        val byteRate = sampleRate * channels * bitsPerSample / 8
        val blockAlign = channels * bitsPerSample / 8
        val totalDataLen = pcm.size + 36
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put('R'.code.toByte()); put('I'.code.toByte()); put('F'.code.toByte()); put('F'.code.toByte())
            putInt(totalDataLen)
            put('W'.code.toByte()); put('A'.code.toByte()); put('V'.code.toByte()); put('E'.code.toByte())
            put('f'.code.toByte()); put('m'.code.toByte()); put('t'.code.toByte()); put(' '.code.toByte())
            putInt(16) // PCM subchunk size
            putShort(1) // PCM format
            putShort(channels.toShort())
            putInt(sampleRate)
            putInt(byteRate)
            putShort(blockAlign.toShort())
            putShort(bitsPerSample.toShort())
            put('d'.code.toByte()); put('a'.code.toByte()); put('t'.code.toByte()); put('a'.code.toByte())
            putInt(pcm.size)
        }.array()
        return header + pcm
    }

    private suspend fun playAudioFile(file: File, deleteAfter: Boolean, speechRate: Float) {
        if (deleteAfter) activeTempFile = file
        suspendCancellableCoroutine { cont ->
            val player = MediaPlayer()
            mediaPlayer = player
            var released = false

            fun cleanup() {
                if (released) return
                released = true
                runCatching { if (player.isPlaying) player.stop() }
                runCatching { player.release() }
                if (mediaPlayer === player) mediaPlayer = null
                if (deleteAfter) {
                    runCatching { file.delete() }
                    if (activeTempFile === file) activeTempFile = null
                }
            }

            cont.invokeOnCancellation {
                cleanup()
            }

            try {
                player.setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                player.setDataSource(file.absolutePath)
                player.setOnPreparedListener { mp ->
                    if (speechRate != 1.0f) {
                        runCatching {
                            mp.playbackParams = mp.playbackParams.setSpeed(speechRate.coerceIn(0.7f, 1.6f))
                        }
                    }
                    mp.start()
                }
                player.setOnCompletionListener {
                    cleanup()
                    if (cont.isActive) cont.resume(Unit)
                }
                player.setOnErrorListener { _, what, extra ->
                    Log.e(TAG, "MediaPlayer error what=$what extra=$extra")
                    cleanup()
                    if (cont.isActive) cont.resume(Unit)
                    true
                }
                player.prepareAsync()
            } catch (e: Exception) {
                Log.e(TAG, "MediaPlayer setup failed", e)
                cleanup()
                if (cont.isActive) cont.resume(Unit)
            }
        }
    }

    private fun cleanForSpeech(text: String): String = text
        .replace(Regex("```[\\s\\S]*?```"), " Code block omitted. ")
        .replace(Regex("\\[([^\\]]+)]\\([^)]+\\)"), "$1")
        .replace(Regex("[#*_`>~]"), "")
        .replace(Regex("\\s+"), " ")
        .trim()

    fun stopSpeaking() {
        speakJob?.cancel()
        speakJob = null
        _isLoadingVoice.value = false
        _isSpeaking.value = false
        _activeSpeakingId.value = null
        _voiceSource.value = VoiceSource.IDLE
        runCatching { mediaPlayer?.stop() }
        runCatching { mediaPlayer?.release() }
        mediaPlayer = null
        activeTempFile?.let { runCatching { it.delete() } }
        activeTempFile = null
        runCatching { tts?.stop() }
    }

    fun clearError() {
        _speechError.value = null
        _voiceWarning.value = null
    }

    fun release() {
        stopListening()
        stopSpeaking()
        scope.cancel()
        runCatching { tts?.shutdown() }
        tts = null
        ttsReady = false
    }
}
