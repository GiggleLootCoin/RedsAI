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
import android.util.Log
import androidx.core.content.ContextCompat
import com.example.domain.model.LiveVoicePersona
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import java.util.UUID

private const val TAG = "AndroidSpeechBridge"
private const val MAX_TTS_CHUNK_CHARS = 1600

interface VoiceIoBridge {
    val isSpeaking: StateFlow<Boolean>
    val playingItemId: StateFlow<String?>
    val isListening: StateFlow<Boolean>
    val partialTranscript: StateFlow<String>
    val inputRmsLevel: StateFlow<Float>

    fun hasMicPermission(): Boolean
    fun isSpeechRecognitionAvailable(): Boolean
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
        onAllFinished: (() -> Unit)? = null,
    )
    fun togglePlayback(
        itemId: String,
        text: String,
        persona: LiveVoicePersona,
        onFinished: (() -> Unit)? = null,
    )
    fun notifyWhenSpeechIdle(onAllFinished: () -> Unit)
    fun stopSpeaking()
    fun release()
}

class AndroidVoiceIoBridge(
    context: Context,
) : VoiceIoBridge {
    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())

    private val _isSpeaking = MutableStateFlow(false)
    override val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    private val _playingItemId = MutableStateFlow<String?>(null)
    override val playingItemId: StateFlow<String?> = _playingItemId.asStateFlow()

    private val _isListening = MutableStateFlow(false)
    override val isListening: StateFlow<Boolean> = _isListening.asStateFlow()

    private val _partialTranscript = MutableStateFlow("")
    override val partialTranscript: StateFlow<String> = _partialTranscript.asStateFlow()

    private val _inputRmsLevel = MutableStateFlow(0f)
    override val inputRmsLevel: StateFlow<Float> = _inputRmsLevel.asStateFlow()

    private data class PendingSpeechRequest(
        val text: String,
        val persona: LiveVoicePersona,
        val itemId: String?,
        val onAllFinished: (() -> Unit)?,
    )

    private var tts: TextToSpeech? = null
    private var ttsReady: Boolean = false
    private var ttsInitializing: Boolean = false
    private val pendingQueue = ArrayDeque<PendingSpeechRequest>()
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
                        runCatching { tts?.language = Locale.getDefault() }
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
                Log.w(TAG, "TTS unavailable in current environment: ${it.message}")
                drainPendingCallbacksOnFailure()
            }
        }
    }

    private fun handleUtteranceComplete(utteranceId: String?) {
        mainHandler.post {
            if (utteranceId == null) return@post
            val removed = activeUtteranceIds.remove(utteranceId)
            utteranceItemIds.remove(utteranceId)
            // Ignore stale callbacks from previously flushed/stopped utterances
            if (!removed) return@post

            val nextActiveId = activeUtteranceIds.firstOrNull()
            if (nextActiveId == null && pendingQueue.isEmpty()) {
                _isSpeaking.value = false
                _playingItemId.value = null
                val cb = completionCallback
                completionCallback = null
                cb?.invoke()
            } else if (nextActiveId != null) {
                _playingItemId.value = utteranceItemIds[nextActiveId]
            }
        }
    }

    private fun drainPendingCallbacksOnFailure() {
        mainHandler.post {
            _isSpeaking.value = false
            _playingItemId.value = null
            while (pendingQueue.isNotEmpty()) {
                pendingQueue.removeFirst().onAllFinished?.invoke()
            }
            val cb = completionCallback
            completionCallback = null
            cb?.invoke()
        }
    }

    private fun flushPendingSpeech() {
        mainHandler.post {
            if (!ttsReady || tts == null) return@post
            while (pendingQueue.isNotEmpty()) {
                val next = pendingQueue.removeFirst()
                enqueueCleanSpeechOnMain(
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

    override fun startListening(
        onFinalSpeech: (String) -> Unit,
        onErrorOrSilence: (Int, Boolean) -> Unit,
    ) {
        if (!hasMicPermission()) {
            onErrorOrSilence(SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS, false)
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
                    putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 1500L)
                    putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 1200L)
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
            runCatching {
                recognizer?.stopListening()
                recognizer?.cancel()
            }
            _isListening.value = false
            _inputRmsLevel.value = 0f
            _partialTranscript.value = ""
        }
    }

    override fun speak(
        text: String,
        persona: LiveVoicePersona,
        flush: Boolean,
        itemId: String?,
        onAllFinished: (() -> Unit)?,
    ) {
        val clean = sanitizeForNaturalSpeech(text)
        if (clean.isBlank()) {
            notifyWhenSpeechIdle { onAllFinished?.invoke() }
            return
        }
        ensureTtsInitialized()
        mainHandler.post {
            if (!ttsReady || tts == null) {
                if (flush) {
                    pendingQueue.clear()
                    activeUtteranceIds.clear()
                    utteranceItemIds.clear()
                    completionCallback = null
                }
                pendingQueue.addLast(PendingSpeechRequest(clean, persona, itemId, onAllFinished))
                _playingItemId.value = itemId
                _isSpeaking.value = true
                return@post
            }
            enqueueCleanSpeechOnMain(clean, persona, flush, itemId, onAllFinished)
        }
    }

    override fun togglePlayback(
        itemId: String,
        text: String,
        persona: LiveVoicePersona,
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
                onAllFinished = onFinished,
            )
        }
    }

    override fun notifyWhenSpeechIdle(onAllFinished: () -> Unit) {
        mainHandler.post {
            if (activeUtteranceIds.isEmpty() && pendingQueue.isEmpty()) {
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

    private fun enqueueCleanSpeechOnMain(
        clean: String,
        persona: LiveVoicePersona,
        flush: Boolean,
        itemId: String?,
        onAllFinished: (() -> Unit)?,
    ) {
        runCatching {
            val engine = tts ?: run {
                _isSpeaking.value = false
                _playingItemId.value = null
                onAllFinished?.invoke()
                return
            }
            engine.setPitch(persona.ttsPitch)
            engine.setSpeechRate(persona.ttsRate)

            if (flush) {
                pendingQueue.clear()
                activeUtteranceIds.clear()
                utteranceItemIds.clear()
                completionCallback = null
            }

            if (onAllFinished != null) {
                completionCallback = onAllFinished
            }

            val chunks = splitIntoSpeechChunks(clean)
            if (chunks.isEmpty()) {
                notifyWhenSpeechIdle { onAllFinished?.invoke() }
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
                _isSpeaking.value = false
                _playingItemId.value = null
                val cb = completionCallback
                completionCallback = null
                cb?.invoke()
            }
        }.onFailure {
            activeUtteranceIds.clear()
            utteranceItemIds.clear()
            _isSpeaking.value = false
            _playingItemId.value = null
            onAllFinished?.invoke()
        }
    }

    override fun stopSpeaking() {
        mainHandler.post {
            pendingQueue.clear()
            activeUtteranceIds.clear()
            utteranceItemIds.clear()
            completionCallback = null
            runCatching { tts?.stop() }
            _isSpeaking.value = false
            _playingItemId.value = null
        }
    }

    override fun release() {
        mainHandler.post {
            pendingQueue.clear()
            activeUtteranceIds.clear()
            utteranceItemIds.clear()
            completionCallback = null
            runCatching { recognizer?.destroy() }
            recognizer = null
            runCatching { tts?.stop() }
            runCatching { tts?.shutdown() }
            tts = null
            ttsReady = false
            ttsInitializing = false
            _isListening.value = false
            _isSpeaking.value = false
            _playingItemId.value = null
        }
    }

    companion object {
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
