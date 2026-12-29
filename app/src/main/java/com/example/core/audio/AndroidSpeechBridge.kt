package com.example.core.audio

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice as AndroidTtsVoice
import android.util.Log
import androidx.core.content.ContextCompat
import com.example.data.ai.SpeechToTextEngine
import com.example.domain.model.LiveVoicePersona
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
import java.util.Locale
import java.util.UUID

private const val TAG = "AndroidSpeechBridge"
private const val MAX_TTS_CHUNK_CHARS = 1600
const val VOICE_PREVIEW_ITEM_PREFIX = "voice_preview_"

interface VoiceIoBridge {
    val isSpeaking: StateFlow<Boolean>
    val playingItemId: StateFlow<String?>
    val isListening: StateFlow<Boolean>
    val partialTranscript: StateFlow<String>
    val listeningStatus: StateFlow<String>
        get() = MutableStateFlow("")
    val inputRmsLevel: StateFlow<Float>

    fun hasMicPermission(): Boolean
    fun isSpeechRecognitionAvailable(): Boolean
    fun isVoiceInputAvailable(): Boolean = isSpeechRecognitionAvailable()
    fun startListening(
        onFinalSpeech: (String) -> Unit,
        onErrorOrSilence: (Int, Boolean) -> Unit,
    )
    fun stopListening()
    fun speak(
        text: String,
        persona: LiveVoicePersona,
        flush: Boolean = false,
        itemId: String? = null,
        customVoiceId: String = "",
        onAllFinished: (() -> Unit)? = null,
    )
    fun togglePlayback(
        itemId: String,
        text: String,
        persona: LiveVoicePersona,
        customVoiceId: String = "",
        onFinished: (() -> Unit)? = null,
    )
    fun notifyWhenSpeechIdle(onAllFinished: () -> Unit)
    fun stopSpeaking()
    fun release()
}

class AndroidVoiceIoBridge(
    context: Context,
    private val neuralTts: NeuralSpeechSynthesizer? = null,
    private val isOnlineProvider: () -> Boolean = { true },
    private val smartMic: SmartMicrophoneManager? = null,
    private val speechTranscriber: SpeechToTextEngine? = null,
) : VoiceIoBridge {
    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private val neuralScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var smartListenJob: Job? = null
    @Volatile
    private var stopSmartListenRequested: Boolean = false

    private val _isSpeaking = MutableStateFlow(false)
    override val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    private val _playingItemId = MutableStateFlow<String?>(null)
    override val playingItemId: StateFlow<String?> = _playingItemId.asStateFlow()

    private val _isListening = MutableStateFlow(false)
    override val isListening: StateFlow<Boolean> = _isListening.asStateFlow()

    private val _partialTranscript = MutableStateFlow("")
    override val partialTranscript: StateFlow<String> = _partialTranscript.asStateFlow()

    private val _listeningStatus = MutableStateFlow("")
    override val listeningStatus: StateFlow<String> = _listeningStatus.asStateFlow()

    private val _inputRmsLevel = MutableStateFlow(0f)
    override val inputRmsLevel: StateFlow<Float> = _inputRmsLevel.asStateFlow()

    private data class PendingSpeechRequest(
        val text: String,
        val persona: LiveVoicePersona,
        val itemId: String?,
        val studioQuality: Boolean = false,
        val customVoiceId: String = "",
        val onAllFinished: (() -> Unit)?,
    )

    private var tts: TextToSpeech? = null
    private var ttsReady: Boolean = false
    private var ttsInitializing: Boolean = false
    private val pendingQueue = ArrayDeque<PendingSpeechRequest>()
    private val neuralQueue = ArrayDeque<PendingSpeechRequest>()
    private var neuralJob: Job? = null
    private var activeNeuralItemId: String? = null

    private val activeUtteranceIds = linkedSetOf<String>()
    private val utteranceItemIds = mutableMapOf<String, String>()
    private var completionCallback: (() -> Unit)? = null

    private var recognizer: SpeechRecognizer? = null

    init {
        ensureTtsInitialized()
    }

    private fun ensureTtsInitialized() {
        mainHandler.post {
            if (tts != null || ttsInitializing) return@post
            ttsInitializing = true
            runCatching {
                tts = TextToSpeech(appContext) { status ->
                    ttsInitializing = false
                    ttsReady = status == TextToSpeech.SUCCESS
                    if (ttsReady) {
                        runCatching {
                            val engine = tts ?: return@runCatching
                            engine.language = Locale.getDefault()
                            selectBestNaturalVoice(
                                engine = engine,
                                persona = LiveVoicePersona.AOEDE,
                                allowNetworkVoices = isOnlineProvider(),
                            )?.let { best ->
                                engine.voice = best
                                Log.i(TAG, "Pre-selected natural on-device voice: ${best.name} (quality=${best.quality})")
                            }
                        }
                        tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                            override fun onStart(utteranceId: String?) {
                                mainHandler.post {
                                    if (utteranceId != null && utteranceId in activeUtteranceIds) {
                                        _isSpeaking.value = true
                                        _playingItemId.value = utteranceItemIds[utteranceId]
                                    }
                                }
                            }

                            override fun onDone(utteranceId: String?) {
                                handleUtteranceComplete(utteranceId)
                            }

                            @Deprecated("Deprecated in Java")
                            override fun onError(utteranceId: String?) {
                                handleUtteranceComplete(utteranceId)
                            }

                            override fun onError(utteranceId: String?, errorCode: Int) {
                                handleUtteranceComplete(utteranceId)
                            }
                        })
                        flushPendingSpeech()
                    } else {
                        drainPendingCallbacksOnFailure()
                    }
                }
            }.onFailure {
                ttsInitializing = false
                Log.w(TAG, "On-device TTS unavailable in current environment: ${it.message}")
                drainPendingCallbacksOnFailure()
            }
        }
    }

    private fun isCompletelyIdleOnMain(): Boolean {
        return neuralJob == null &&
            neuralQueue.isEmpty() &&
            activeUtteranceIds.isEmpty() &&
            pendingQueue.isEmpty()
    }

    private fun notifyIdleIfDoneOnMain() {
        if (isCompletelyIdleOnMain()) {
            _isSpeaking.value = false
            _playingItemId.value = null
            activeNeuralItemId = null
            val cb = completionCallback
            completionCallback = null
            cb?.invoke()
        }
    }

    private fun handleUtteranceComplete(utteranceId: String?) {
        mainHandler.post {
            if (utteranceId == null) return@post
            val removed = activeUtteranceIds.remove(utteranceId)
            utteranceItemIds.remove(utteranceId)
            if (!removed) return@post

            val nextActiveId = activeUtteranceIds.firstOrNull()
            if (nextActiveId != null) {
                _playingItemId.value = utteranceItemIds[nextActiveId]
            } else {
                notifyIdleIfDoneOnMain()
            }
        }
    }

    private fun drainPendingCallbacksOnFailure() {
        mainHandler.post {
            while (pendingQueue.isNotEmpty()) {
                pendingQueue.removeFirst().onAllFinished?.invoke()
            }
            notifyIdleIfDoneOnMain()
        }
    }

    private fun flushPendingSpeech() {
        mainHandler.post {
            if (!ttsReady || tts == null) return@post
            while (pendingQueue.isNotEmpty()) {
                val next = pendingQueue.removeFirst()
                enqueueDeviceFallbackOnMain(
                    clean = next.text,
                    persona = next.persona,
                    flush = false,
                    itemId = next.itemId,
                    onAllFinished = next.onAllFinished,
                )
            }
        }
    }

    override fun hasMicPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.RECORD_AUDIO,
        ) == PackageManager.PERMISSION_GRANTED
    }

    override fun isSpeechRecognitionAvailable(): Boolean {
        return runCatching { SpeechRecognizer.isRecognitionAvailable(appContext) }
            .getOrDefault(false)
    }

    override fun isVoiceInputAvailable(): Boolean {
        val smartReady = smartMic != null && speechTranscriber != null && isOnlineProvider()
        return smartReady || isSpeechRecognitionAvailable()
    }

    override fun startListening(
        onFinalSpeech: (String) -> Unit,
        onErrorOrSilence: (Int, Boolean) -> Unit,
    ) {
        if (!hasMicPermission()) {
            onErrorOrSilence(SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS, false)
            return
        }

        val micManager = smartMic
        val transcriber = speechTranscriber
        if (micManager != null && transcriber != null && isOnlineProvider()) {
            mainHandler.post {
                stopSmartListenRequested = false
                smartListenJob?.cancel()
                runCatching { recognizer?.cancel() }
                _isListening.value = true
                _inputRmsLevel.value = 0f
                _partialTranscript.value = ""
                _listeningStatus.value = "Detecting working mic..."

                smartListenJob = neuralScope.launch {
                    try {
                        val wavBytes = micManager.captureUtteranceWav(
                            onLevelChanged = { level ->
                                _inputRmsLevel.value = level
                            },
                            onActiveMicChanged = { mic ->
                                mainHandler.post {
                                    if (_isListening.value) {
                                        _listeningStatus.value = "Listening · ${mic.deviceTypeLabel}"
                                    }
                                }
                            },
                            shouldStop = { stopSmartListenRequested },
                        )

                        _isListening.value = false
                        _inputRmsLevel.value = 0f

                        if (stopSmartListenRequested) {
                            _partialTranscript.value = ""
                            _listeningStatus.value = ""
                            return@launch
                        }

                        if (wavBytes == null) {
                            _partialTranscript.value = ""
                            _listeningStatus.value = ""
                            onErrorOrSilence(SpeechRecognizer.ERROR_NO_MATCH, true)
                            return@launch
                        }

                        _listeningStatus.value = "Transcribing..."
                        val transcript = transcriber.transcribeWav(wavBytes)?.trim().orEmpty()
                        _partialTranscript.value = ""
                        _listeningStatus.value = ""
                        if (transcript.isNotBlank()) {
                            onFinalSpeech(transcript)
                        } else {
                            onErrorOrSilence(SpeechRecognizer.ERROR_NO_MATCH, true)
                        }
                    } catch (e: CancellationException) {
                        _isListening.value = false
                        _inputRmsLevel.value = 0f
                        _partialTranscript.value = ""
                        _listeningStatus.value = ""
                        throw e
                    } catch (e: Exception) {
                        Log.w(TAG, "Smart mic capture failed (${e.message}); falling back to system recognizer")
                        _isListening.value = false
                        _inputRmsLevel.value = 0f
                        _partialTranscript.value = ""
                        _listeningStatus.value = ""
                        onErrorOrSilence(SpeechRecognizer.ERROR_CLIENT, true)
                    }
                }
            }
            return
        }

        mainHandler.post {
            runCatching {
                recognizer?.destroy()
                recognizer = SpeechRecognizer.createSpeechRecognizer(appContext)
                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(
                        RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                        RecognizerIntent.LANGUAGE_MODEL_FREE_FORM,
                    )
                    putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                    putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
                    putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 950L)
                    putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 750L)
                }
                recognizer?.setRecognitionListener(object : RecognitionListener {
                    override fun onReadyForSpeech(params: Bundle?) {
                        _isListening.value = true
                        _partialTranscript.value = ""
                    }

                    override fun onBeginningOfSpeech() {
                        _isListening.value = true
                    }

                    override fun onRmsChanged(rmsdB: Float) {
                        val normalized = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
                        _inputRmsLevel.value = normalized
                    }

                    override fun onBufferReceived(buffer: ByteArray?) {}

                    override fun onEndOfSpeech() {
                        _isListening.value = false
                        _inputRmsLevel.value = 0f
                    }

                    override fun onError(error: Int) {
                        _isListening.value = false
                        _inputRmsLevel.value = 0f
                        val isRecoverableTimeout = error == SpeechRecognizer.ERROR_NO_MATCH ||
                            error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT ||
                            error == SpeechRecognizer.ERROR_RECOGNIZER_BUSY
                        onErrorOrSilence(error, isRecoverableTimeout)
                    }

                    override fun onResults(results: Bundle?) {
                        _isListening.value = false
                        _inputRmsLevel.value = 0f
                        val spoken = results
                            ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                            ?.firstOrNull()
                            .orEmpty()
                            .trim()
                        _partialTranscript.value = ""
                        if (spoken.isNotBlank()) {
                            onFinalSpeech(spoken)
                        } else {
                            onErrorOrSilence(SpeechRecognizer.ERROR_NO_MATCH, true)
                        }
                    }

                    override fun onPartialResults(partialResults: Bundle?) {
                        val partial = partialResults
                            ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                            ?.firstOrNull()
                            .orEmpty()
                        if (partial.isNotBlank()) {
                            _partialTranscript.value = partial
                        }
                    }

                    override fun onEvent(eventType: Int, params: Bundle?) {}
                })
                recognizer?.startListening(intent)
            }.onFailure {
                _isListening.value = false
                onErrorOrSilence(SpeechRecognizer.ERROR_CLIENT, false)
            }
        }
    }

    override fun stopListening() {
        mainHandler.post {
            stopSmartListenRequested = true
            smartListenJob?.cancel()
            smartListenJob = null
            runCatching {
                recognizer?.stopListening()
                recognizer?.cancel()
            }
            _isListening.value = false
            _inputRmsLevel.value = 0f
            _partialTranscript.value = ""
            _listeningStatus.value = ""
        }
    }

    override fun speak(
        text: String,
        persona: LiveVoicePersona,
        flush: Boolean,
        itemId: String?,
        customVoiceId: String,
        onAllFinished: (() -> Unit)?,
    ) {
        val clean = sanitizeForNaturalSpeech(text)
        if (clean.isBlank()) {
            notifyWhenSpeechIdle { onAllFinished?.invoke() }
            return
        }
        val studioQuality = itemId?.startsWith(VOICE_PREVIEW_ITEM_PREFIX) == true
        val useNeural = neuralTts != null && isOnlineProvider()

        mainHandler.post {
            if (flush) {
                cancelAllSpeechOnMain()
            }
            if (onAllFinished != null) {
                val previous = completionCallback
                completionCallback = if (flush || previous == null) {
                    onAllFinished
                } else {
                    {
                        previous.invoke()
                        onAllFinished.invoke()
                    }
                }
            }

            if (useNeural) {
                val chunks = splitIntoSpeechChunks(clean, maxChars = 1200)
                if (chunks.isEmpty()) {
                    notifyIdleIfDoneOnMain()
                    return@post
                }
                chunks.forEach { chunk ->
                    neuralQueue.addLast(
                        PendingSpeechRequest(
                            text = chunk,
                            persona = persona,
                            itemId = itemId,
                            studioQuality = studioQuality,
                            customVoiceId = customVoiceId,
                            onAllFinished = null,
                        ),
                    )
                }
                _isSpeaking.value = true
                _playingItemId.value = itemId
                pumpNeuralQueueOnMain()
            } else {
                enqueueDeviceFallbackWithInitOnMain(clean, persona, flush = false, itemId = itemId, onAllFinished = null)
            }
        }
    }

    private fun pumpNeuralQueueOnMain() {
        if (neuralJob != null) return
        val next = neuralQueue.removeFirstOrNull() ?: run {
            notifyIdleIfDoneOnMain()
            return
        }
        val engine = neuralTts ?: run {
            enqueueDeviceFallbackWithInitOnMain(next.text, next.persona, flush = false, itemId = next.itemId, onAllFinished = null)
            pumpNeuralQueueOnMain()
            return
        }

        activeNeuralItemId = next.itemId
        _isSpeaking.value = true
        _playingItemId.value = next.itemId

        val launched = neuralScope.launch {
            var playedNaturally = false
            try {
                playedNaturally = engine.synthesizeAndPlay(
                    text = next.text,
                    persona = next.persona,
                    studioQuality = next.studioQuality,
                    customVoiceId = next.customVoiceId,
                    onPlaybackStarted = {
                        mainHandler.post {
                            if (activeNeuralItemId == next.itemId) {
                                _isSpeaking.value = true
                                _playingItemId.value = next.itemId
                            }
                        }
                    },
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Neural voice error (${e.message}); falling back to enhanced device voice")
                playedNaturally = false
            }

            mainHandler.post {
                neuralJob = null
                if (!playedNaturally) {
                    Log.i(TAG, "Using upgraded on-device voice fallback for current utterance")
                    enqueueDeviceFallbackWithInitOnMain(
                        clean = next.text,
                        persona = next.persona,
                        flush = false,
                        itemId = next.itemId,
                        onAllFinished = null,
                    )
                }
                if (neuralQueue.isNotEmpty()) {
                    pumpNeuralQueueOnMain()
                } else {
                    notifyIdleIfDoneOnMain()
                }
            }
        }
        neuralJob = launched
    }

    private fun enqueueDeviceFallbackWithInitOnMain(
        clean: String,
        persona: LiveVoicePersona,
        flush: Boolean,
        itemId: String?,
        onAllFinished: (() -> Unit)?,
    ) {
        ensureTtsInitialized()
        if (!ttsReady || tts == null) {
            if (flush) {
                pendingQueue.clear()
                activeUtteranceIds.clear()
                utteranceItemIds.clear()
            }
            pendingQueue.addLast(PendingSpeechRequest(clean, persona, itemId, false, "", onAllFinished))
            _playingItemId.value = itemId
            _isSpeaking.value = true
            return
        }
        enqueueDeviceFallbackOnMain(clean, persona, flush, itemId, onAllFinished)
    }

    override fun togglePlayback(
        itemId: String,
        text: String,
        persona: LiveVoicePersona,
        customVoiceId: String,
        onFinished: (() -> Unit)?,
    ) {
        if (_playingItemId.value == itemId && _isSpeaking.value) {
            stopSpeaking()
        } else {
            speak(
                text = text,
                persona = persona,
                flush = true,
                itemId = itemId,
                customVoiceId = customVoiceId,
                onAllFinished = onFinished,
            )
        }
    }

    override fun notifyWhenSpeechIdle(onAllFinished: () -> Unit) {
        mainHandler.post {
            if (isCompletelyIdleOnMain()) {
                _isSpeaking.value = false
                _playingItemId.value = null
                onAllFinished()
            } else {
                val previous = completionCallback
                completionCallback = {
                    previous?.invoke()
                    onAllFinished()
                }
            }
        }
    }

    private fun enqueueDeviceFallbackOnMain(
        clean: String,
        persona: LiveVoicePersona,
        flush: Boolean,
        itemId: String?,
        onAllFinished: (() -> Unit)?,
    ) {
        runCatching {
            val engine = tts ?: run {
                notifyIdleIfDoneOnMain()
                onAllFinished?.invoke()
                return
            }

            // Pick the highest-quality non-robotic voice available on device for this persona.
            val selectedVoice = selectBestNaturalVoice(
                engine = engine,
                persona = persona,
                allowNetworkVoices = isOnlineProvider(),
            )
            if (selectedVoice != null) {
                engine.voice = selectedVoice
                // Keep pitch gentle on neural/enhanced voices so they stay human-sounding.
                val gentlePitch = if (selectedVoice.quality >= AndroidTtsVoice.QUALITY_HIGH) {
                    persona.ttsPitch.coerceIn(0.93f, 1.05f)
                } else {
                    persona.ttsPitch
                }
                engine.setPitch(gentlePitch)
            } else {
                engine.setPitch(persona.ttsPitch)
            }
            engine.setSpeechRate(persona.ttsRate)

            if (flush) {
                pendingQueue.clear()
                activeUtteranceIds.clear()
                utteranceItemIds.clear()
            }

            if (onAllFinished != null) {
                val previous = completionCallback
                completionCallback = if (previous == null) {
                    onAllFinished
                } else {
                    {
                        previous.invoke()
                        onAllFinished.invoke()
                    }
                }
            }

            val chunks = splitIntoSpeechChunks(clean)
            if (chunks.isEmpty()) {
                notifyIdleIfDoneOnMain()
                return
            }

            _isSpeaking.value = true
            _playingItemId.value = itemId

            chunks.forEachIndexed { index, chunk ->
                val mode = if (flush && index == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
                val utteranceId = UUID.randomUUID().toString()
                activeUtteranceIds.add(utteranceId)
                if (itemId != null) {
                    utteranceItemIds[utteranceId] = itemId
                }
                val result = engine.speak(chunk, mode, null, utteranceId)
                if (result == TextToSpeech.ERROR) {
                    activeUtteranceIds.remove(utteranceId)
                    utteranceItemIds.remove(utteranceId)
                }
            }

            if (activeUtteranceIds.isEmpty()) {
                notifyIdleIfDoneOnMain()
            }
        }.onFailure {
            activeUtteranceIds.clear()
            utteranceItemIds.clear()
            notifyIdleIfDoneOnMain()
            onAllFinished?.invoke()
        }
    }

    private fun cancelAllSpeechOnMain() {
        neuralQueue.clear()
        val running = neuralJob
        neuralJob = null
        activeNeuralItemId = null
        running?.cancel()
        neuralTts?.stopImmediately()

        pendingQueue.clear()
        activeUtteranceIds.clear()
        utteranceItemIds.clear()
        completionCallback = null
        runCatching { tts?.stop() }
        _isSpeaking.value = false
        _playingItemId.value = null
    }

    override fun stopSpeaking() {
        mainHandler.post {
            cancelAllSpeechOnMain()
        }
    }

    override fun release() {
        mainHandler.post {
            stopSmartListenRequested = true
            smartListenJob?.cancel()
            smartListenJob = null
            cancelAllSpeechOnMain()
            neuralTts?.release()
            smartMic?.release()
            neuralScope.cancel()
            runCatching { recognizer?.destroy() }
            recognizer = null
            runCatching { tts?.stop() }
            runCatching { tts?.shutdown() }
            tts = null
            ttsReady = false
            ttsInitializing = false
            _isListening.value = false
        }
    }

    companion object {
        private val PREMIUM_VOICE_TOKENS = listOf(
            "neural",
            "wavenet",
            "studio",
            "natural",
            "enhanced",
            "chirp",
            "journey",
            "hq",
            "hd",
        )
        private val ROBOTIC_VOICE_TOKENS = listOf(
            "espeak",
            "pico",
            "compact",
            "robot",
            "spx",
            "low",
        )
        private val FEMALE_VOICE_TOKENS = listOf(
            "-f-", "_f_", "female", "sfg", "iol", "tpd", "tpc", "samantha", "aria",
            "jenny", "ava", "emma", "sarah", "karen", "moira", "aoede", "kore",
        )
        private val MALE_VOICE_TOKENS = listOf(
            "-m-", "_m_", "male", "iom", "tpf", "gbb", "daniel", "guy", "andrew",
            "brian", "eric", "matthew", "charon", "puck",
        )

        fun scoreTtsVoice(
            name: String,
            localeLanguage: String,
            localeCountry: String,
            quality: Int,
            isNetworkRequired: Boolean,
            preferredLocale: Locale,
            persona: LiveVoicePersona,
            allowNetworkVoices: Boolean,
        ): Int {
            val lower = name.lowercase(Locale.US)
            if (isNetworkRequired && !allowNetworkVoices) return Int.MIN_VALUE / 2

            var score = 0
            // Locale alignment
            val targetLang = preferredLocale.language.lowercase(Locale.US)
            val targetCountry = preferredLocale.country.lowercase(Locale.US)
            val vLang = localeLanguage.lowercase(Locale.US)
            val vCountry = localeCountry.lowercase(Locale.US)
            score += when {
                vLang == targetLang && vCountry == targetCountry && targetCountry.isNotEmpty() -> 260
                vLang == targetLang -> 180
                vLang == "en" -> 60
                else -> -500
            }

            // Quality tier
            score += when {
                quality >= AndroidTtsVoice.QUALITY_VERY_HIGH -> 600
                quality >= AndroidTtsVoice.QUALITY_HIGH -> 420
                quality >= AndroidTtsVoice.QUALITY_NORMAL -> 140
                else -> -250
            }

            // Modern neural/natural indicators
            if (PREMIUM_VOICE_TOKENS.any { it in lower }) score += 280
            if (ROBOTIC_VOICE_TOKENS.any { it in lower }) score -= 450

            // Persona gender/timbre heuristic
            val looksFemale = FEMALE_VOICE_TOKENS.any { it in lower }
            val looksMale = MALE_VOICE_TOKENS.any { it in lower }
            if (persona.preferFemale && looksFemale && !looksMale) score += 90
            if (!persona.preferFemale && looksMale && !looksFemale) score += 90

            // Slight preference for fast local neural voices when tied on quality
            if (!isNetworkRequired) score += 45

            return score
        }

        fun selectBestNaturalVoice(
            engine: TextToSpeech,
            persona: LiveVoicePersona,
            allowNetworkVoices: Boolean,
            preferredLocale: Locale = Locale.getDefault(),
        ): AndroidTtsVoice? {
            return runCatching {
                val voices = engine.voices ?: return@runCatching null
                voices
                    .filter { it.locale != null }
                    .maxByOrNull { v ->
                        scoreTtsVoice(
                            name = v.name.orEmpty(),
                            localeLanguage = v.locale.language.orEmpty(),
                            localeCountry = v.locale.country.orEmpty(),
                            quality = v.quality,
                            isNetworkRequired = v.isNetworkConnectionRequired,
                            preferredLocale = preferredLocale,
                            persona = persona,
                            allowNetworkVoices = allowNetworkVoices,
                        )
                    }
                    ?.takeIf { v ->
                        scoreTtsVoice(
                            name = v.name.orEmpty(),
                            localeLanguage = v.locale.language.orEmpty(),
                            localeCountry = v.locale.country.orEmpty(),
                            quality = v.quality,
                            isNetworkRequired = v.isNetworkConnectionRequired,
                            preferredLocale = preferredLocale,
                            persona = persona,
                            allowNetworkVoices = allowNetworkVoices,
                        ) > 0
                    }
            }.getOrNull()
        }

        fun sanitizeForNaturalSpeech(raw: String): String {
            return raw
                .replace(Regex("```[\\s\\S]*?```"), " code block omitted ")
                .replace(Regex("[*`_#>]"), "")
                .replace(Regex("\\s+"), " ")
                .trim()
        }

        fun splitIntoSpeechChunks(clean: String, maxChars: Int = MAX_TTS_CHUNK_CHARS): List<String> {
            val normalized = clean.trim()
            if (normalized.isEmpty()) return emptyList()
            if (normalized.length <= maxChars) return listOf(normalized)

            val chunks = mutableListOf<String>()
            var start = 0
            while (start < normalized.length) {
                val endLimit = (start + maxChars).coerceAtMost(normalized.length)
                if (endLimit == normalized.length) {
                    val tail = normalized.substring(start).trim()
                    if (tail.isNotEmpty()) chunks.add(tail)
                    break
                }
                val slice = normalized.substring(start, endLimit)
                val sentenceBreak = slice.lastIndexOfAny(charArrayOf('.', '!', '?', '\n'))
                val splitOffset = when {
                    sentenceBreak >= maxChars / 3 -> sentenceBreak + 1
                    slice.lastIndexOf(' ') >= maxChars / 3 -> slice.lastIndexOf(' ') + 1
                    else -> slice.length
                }
                val part = normalized.substring(start, start + splitOffset).trim()
                if (part.isNotEmpty()) chunks.add(part)
                start += splitOffset
                while (start < normalized.length && normalized[start] == ' ') start++
            }
            return chunks
        }
    }
}
