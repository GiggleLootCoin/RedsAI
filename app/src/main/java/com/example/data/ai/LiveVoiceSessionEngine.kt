package com.example.data.ai

import android.util.Log
import com.example.core.audio.RedsSoundEngine
import com.example.core.audio.VoiceIoBridge
import com.example.core.network.ConnectivityMonitor
import com.example.data.local.LocalMemoryRepository
import com.example.domain.ai.AiProviderRouter
import com.example.domain.ai.AiStreamEvent
import com.example.domain.ai.ConversationRequest
import com.example.domain.model.LiveVoicePersona
import com.example.domain.model.Message
import com.example.domain.model.MessageRole
import com.example.domain.model.UserPreferences
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.AudioTranscriptionConfig
import com.google.firebase.ai.type.ContextWindowCompressionConfig
import com.google.firebase.ai.type.LiveSession
import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.firebase.ai.type.RealtimeInputConfig
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.SessionResumptionConfig
import com.google.firebase.ai.type.SlidingWindow
import com.google.firebase.ai.type.SpeechConfig
import com.google.firebase.ai.type.Voice
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.liveAudioConversationConfig
import com.google.firebase.ai.type.liveGenerationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

private const val TAG = "LiveVoiceEngine"
private const val LIVE_CONNECT_TIMEOUT_MS = 5_500L
private const val FIRST_TTS_MIN_CHARS = 18
private const val FOLLOWUP_TTS_TARGET_CHARS = 220

enum class LiveVoicePhase(val label: String) {
    READY("Ready to talk"),
    CONNECTING("Tuning natural voice..."),
    LISTENING("Listening naturally"),
    THINKING("Thinking with you..."),
    SPEAKING("Speaking · Tap or talk to interrupt"),
    PAUSED("Paused · Context preserved"),
}

enum class LiveEngineTier(val label: String) {
    GEMINI_DUPLEX_LIVE("Duplex Live Voice"),
    ADAPTIVE_STREAM_VOICE("Adaptive Streaming Voice"),
    OFFLINE_COMPANION_VOICE("Offline Memory Voice"),
}

data class LiveTranscriptEntry(
    val id: String,
    val role: MessageRole,
    val text: String,
    val timestamp: Long,
    val wasInterrupted: Boolean = false,
)

data class LiveChatUiState(
    val isActive: Boolean = false,
    val phase: LiveVoicePhase = LiveVoicePhase.READY,
    val activeTier: LiveEngineTier = LiveEngineTier.GEMINI_DUPLEX_LIVE,
    val conversationId: String? = null,
    val liveTranscript: List<LiveTranscriptEntry> = emptyList(),
    val partialUserSpeech: String = "",
    val streamingReply: String = "",
    val audioEnergy: Float = 0f,
    val isHandsFreeLoop: Boolean = true,
    val isPaused: Boolean = false,
    val statusDetail: String = "Always-on multi-tier voice · Never stops on limits",
    val hasMicPermission: Boolean = false,
)

/**
 * Unbreakable Multi-Tier Live Voice Conversation Engine.
 *
 * Tier 1: Firebase AI Gemini Live Duplex (`gemini-4-live`) with context-window compression,
 *         barge-in interruption (`ActivityHandling.INTERRUPT`), and session resumption.
 * Tier 2: Continuous SpeechRecognizer + Streaming `gemini-4-hydrogen`/`gemini-3.5-flash-lite` +
 *         low-latency sentence-by-sentence `TextToSpeech` (automatically takes over on any limit,
 *         GoAway, quota, or hardware restriction—zero interruption to the user).
 * Tier 3: Offline Memory-Grounded Companion Voice (answers using lifelong local memories & history
 *         spoken via on-device TTS even without any internet access).
 */
@OptIn(PublicPreviewAPI::class)
class LiveVoiceSessionEngine(
    private val localRepository: LocalMemoryRepository,
    private val aiRouter: AiProviderRouter,
    private val connectivityMonitor: ConnectivityMonitor,
    private val voiceIo: VoiceIoBridge,
    private val learningEngine: MemoryLearningEngine,
    private val scope: CoroutineScope,
    private val allowDuplexHardwareSession: Boolean = true,
) {
    private val _state = MutableStateFlow(
        LiveChatUiState(hasMicPermission = voiceIo.hasMicPermission()),
    )
    val state: StateFlow<LiveChatUiState> = _state.asStateFlow()

    private var duplexSession: LiveSession? = null
    private var duplexJob: Job? = null
    private var adaptiveTurnJob: Job? = null
    private var energyMonitorJob: Job? = null

    private var resumptionHandle: String? = null
    private var currentPrefs = UserPreferences()
    private var currentIdentityHint: String? = null

    private var activeDuplexUserMsgId: String? = null
    private var activeDuplexAssistantMsgId: String? = null
    private var lastLearnedDuplexAssistantId: String? = null

    fun refreshPermissionStatus() {
        _state.update { it.copy(hasMicPermission = voiceIo.hasMicPermission()) }
    }

    fun startSession(
        conversationId: String?,
        existingMessages: List<Message>,
        preferences: UserPreferences,
        userIdentityHint: String?,
    ) {
        currentPrefs = preferences
        currentIdentityHint = userIdentityHint
        refreshPermissionStatus()

        val initialTranscript = existingMessages
            .filter { !it.isError && it.content.isNotBlank() }
            .takeLast(30)
            .map {
                LiveTranscriptEntry(
                    id = it.id,
                    role = it.role,
                    text = it.content,
                    timestamp = it.createdAt,
                )
            }

        _state.update {
            it.copy(
                isActive = true,
                isPaused = false,
                conversationId = conversationId,
                liveTranscript = initialTranscript,
                partialUserSpeech = "",
                streamingReply = "",
                phase = LiveVoicePhase.CONNECTING,
                hasMicPermission = voiceIo.hasMicPermission(),
            )
        }

        startTelemetryObservers()
        activateBestAvailableTier(preferences)
    }

    private fun startTelemetryObservers() {
        energyMonitorJob?.cancel()
        energyMonitorJob = scope.launch {
            launch {
                voiceIo.partialTranscript.collect { partial ->
                    if (partial.isNotBlank()) {
                        _state.update { it.copy(partialUserSpeech = partial) }
                    }
                }
            }
            launch {
                voiceIo.listeningStatus.collect { status ->
                    if (status.isNotBlank()) {
                        _state.update { cur ->
                            if (cur.isActive && !cur.isPaused && cur.phase == LiveVoicePhase.LISTENING) {
                                cur.copy(statusDetail = status)
                            } else {
                                cur
                            }
                        }
                    }
                }
            }
            launch {
                voiceIo.inputRmsLevel.collect { rms ->
                    _state.update { it.copy(audioEnergy = rms) }
                }
            }
            launch {
                voiceIo.isSpeaking.collect { speaking ->
                    val current = _state.value
                    if (current.isActive && !current.isPaused && current.activeTier != LiveEngineTier.GEMINI_DUPLEX_LIVE) {
                        if (speaking && current.phase != LiveVoicePhase.SPEAKING) {
                            _state.update { it.copy(phase = LiveVoicePhase.SPEAKING) }
                        }
                    }
                }
            }
        }
    }

    private fun activateBestAvailableTier(preferences: UserPreferences) {
        val online = connectivityMonitor.isOnline.value
        val hasMic = voiceIo.hasMicPermission()

        if (!online) {
            switchToOfflineCompanionTier()
            return
        }

        if (allowDuplexHardwareSession && hasMic) {
            launchDuplexLiveTier(preferences)
        } else {
            switchToAdaptiveVoiceTier(
                reason = if (hasMic) {
                    "Adaptive voice & streaming active"
                } else {
                    "Ready via voice/text · Tap mic anytime to grant voice input"
                },
            )
        }
    }

    private fun launchDuplexLiveTier(preferences: UserPreferences) {
        duplexJob?.cancel()
        duplexJob = scope.launch {
            _state.update {
                it.copy(
                    activeTier = LiveEngineTier.GEMINI_DUPLEX_LIVE,
                    phase = LiveVoicePhase.CONNECTING,
                    statusDetail = "Connecting Gemini Live Duplex (${preferences.liveVoicePersona.label})...",
                )
            }
            try {
                val convId = ensureConversationId("Live Voice Chat")
                val requestContext = buildMemoryGroundedRequest(
                    convId = convId,
                    prompt = _state.value.liveTranscript.lastOrNull()?.text ?: "Live voice conversation start",
                    preferences = preferences,
                )
                val systemPrompt = RedsPersonalityPrompt.buildSystemInstruction(requestContext)
                val liveModel = Firebase.ai.liveModel(
                    modelName = "gemini-4-live",
                    generationConfig = liveGenerationConfig {
                        responseModality = ResponseModality.AUDIO
                        speechConfig = SpeechConfig(voice = Voice(preferences.effectiveVoiceId))
                        inputAudioTranscription = AudioTranscriptionConfig()
                        outputAudioTranscription = AudioTranscriptionConfig()
                        contextWindowCompression = ContextWindowCompressionConfig(
                            slidingWindow = SlidingWindow(),
                        )
                        realtimeInputConfig = RealtimeInputConfig.builder()
                            .setActivityHandling(RealtimeInputConfig.ActivityHandling.INTERRUPT)
                            .build()
                    },
                    systemInstruction = content { text(systemPrompt) },
                )

                val session = withTimeout(LIVE_CONNECT_TIMEOUT_MS) {
                    val handle = resumptionHandle
                    if (!handle.isNullOrBlank()) {
                        liveModel.connect(SessionResumptionConfig(handle))
                    } else {
                        liveModel.connect()
                    }
                }
                duplexSession = session

                _state.update {
                    it.copy(
                        activeTier = LiveEngineTier.GEMINI_DUPLEX_LIVE,
                        phase = LiveVoicePhase.LISTENING,
                        statusDetail = "Duplex Live active · Interrupt or pause naturally anytime",
                    )
                }

                val conversationConfig = liveAudioConversationConfig {
                    enableInterruptions = true
                    transcriptHandler = { userTranscription, modelTranscription ->
                        val userText = userTranscription?.text?.trim().orEmpty()
                        val modelText = modelTranscription?.text?.trim().orEmpty()
                        if (userText.isNotBlank()) {
                            activeDuplexAssistantMsgId = null
                            val userMsgId = activeDuplexUserMsgId ?: UUID.randomUUID().toString().also {
                                activeDuplexUserMsgId = it
                            }
                            _state.update {
                                it.copy(
                                    phase = LiveVoicePhase.THINKING,
                                    partialUserSpeech = userText,
                                )
                            }
                            upsertLiveTurn(convId, userMsgId, MessageRole.USER, userText)
                        }
                        if (modelText.isNotBlank()) {
                            activeDuplexUserMsgId = null
                            val assistantMsgId = activeDuplexAssistantMsgId ?: UUID.randomUUID().toString().also {
                                activeDuplexAssistantMsgId = it
                            }
                            _state.update {
                                it.copy(
                                    phase = LiveVoicePhase.SPEAKING,
                                    partialUserSpeech = "",
                                    streamingReply = modelText,
                                )
                            }
                            upsertLiveTurn(convId, assistantMsgId, MessageRole.ASSISTANT, modelText)
                            val latestUser = _state.value.liveTranscript
                                .lastOrNull { it.role == MessageRole.USER }?.text.orEmpty()
                            if (latestUser.isNotBlank() && lastLearnedDuplexAssistantId != assistantMsgId) {
                                lastLearnedDuplexAssistantId = assistantMsgId
                                scope.launch {
                                    learningEngine.learnFromExchange(convId, latestUser, modelText)
                                }
                            }
                        }
                    }
                    goAwayHandler = {
                        // Seamlessly transition before duplex server closes—zero dropped turns!
                        Log.i(TAG, "LiveServerGoAway received; seamlessly continuing via Adaptive Voice")
                        switchToAdaptiveVoiceTier("Seamless session continuation · Zero interruption")
                    }
                }

                if (!voiceIo.hasMicPermission()) {
                    Log.w(TAG, "Microphone permission missing before Duplex Live audio conversation")
                    runCatching { session.close() }
                    duplexSession = null
                    switchToAdaptiveVoiceTier("Microphone permission required for live voice")
                    return@launch
                }
                try {
                    @Suppress("MissingPermission")
                    session.startAudioConversation(conversationConfig)
                } catch (se: SecurityException) {
                    Log.w(TAG, "RECORD_AUDIO permission revoked during Duplex Live start: ${se.message}")
                    runCatching { session.close() }
                    duplexSession = null
                    switchToAdaptiveVoiceTier("Microphone permission required for live voice")
                    return@launch
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Duplex Live unavailable (${e.message}); switching seamlessly to Adaptive Voice Tier")
                runCatching { duplexSession?.stopAudioConversation() }
                duplexSession = null
                if (connectivityMonitor.isOnline.value) {
                    switchToAdaptiveVoiceTier(
                        reason = "Adaptive Voice + Streaming active (zero limits failover)",
                    )
                } else {
                    switchToOfflineCompanionTier()
                }
            }
        }
    }

    private fun switchToAdaptiveVoiceTier(reason: String) {
        val online = connectivityMonitor.isOnline.value
        val tier = if (online) LiveEngineTier.ADAPTIVE_STREAM_VOICE else LiveEngineTier.OFFLINE_COMPANION_VOICE
        _state.update {
            it.copy(
                activeTier = tier,
                phase = if (it.isPaused) LiveVoicePhase.PAUSED else LiveVoicePhase.READY,
                statusDetail = reason,
            )
        }
        if (!_state.value.isPaused && _state.value.isHandsFreeLoop && voiceIo.hasMicPermission()) {
            beginAdaptiveListeningCycle()
        }
    }

    private fun switchToOfflineCompanionTier() {
        _state.update {
            it.copy(
                activeTier = LiveEngineTier.OFFLINE_COMPANION_VOICE,
                phase = if (it.isPaused) LiveVoicePhase.PAUSED else LiveVoicePhase.READY,
                statusDetail = "Offline Memory Voice · Recalling lifelong local memory & history",
            )
        }
        if (!_state.value.isPaused && _state.value.isHandsFreeLoop && voiceIo.hasMicPermission()) {
            beginAdaptiveListeningCycle()
        }
    }

    fun beginAdaptiveListeningCycle() {
        val cur = _state.value
        if (!cur.isActive || cur.isPaused) return
        if (cur.activeTier == LiveEngineTier.GEMINI_DUPLEX_LIVE && duplexSession != null) return
        if (!voiceIo.hasMicPermission() || !voiceIo.isVoiceInputAvailable()) {
            _state.update { it.copy(phase = LiveVoicePhase.READY) }
            return
        }

        _state.update { it.copy(phase = LiveVoicePhase.LISTENING, partialUserSpeech = "") }
        voiceIo.startListening(
            onFinalSpeech = { spoken ->
                sendSpokenOrTypedTurn(spoken)
            },
            onErrorOrSilence = { _, isRecoverableTimeout ->
                val now = _state.value
                if (now.isActive && !now.isPaused && now.isHandsFreeLoop && isRecoverableTimeout &&
                    now.phase == LiveVoicePhase.LISTENING
                ) {
                    scope.launch {
                        delay(150L)
                        if (_state.value.isActive && !_state.value.isPaused && _state.value.phase == LiveVoicePhase.LISTENING) {
                            beginAdaptiveListeningCycle()
                        }
                    }
                } else if (_state.value.phase == LiveVoicePhase.LISTENING) {
                    _state.update { it.copy(phase = LiveVoicePhase.READY) }
                }
            },
        )
    }

    fun pauseSession() {
        if (_state.value.isPaused) return
        RedsSoundEngine.playTap()
        voiceIo.stopListening()
        voiceIo.stopSpeaking()
        adaptiveTurnJob?.cancel()
        if (_state.value.activeTier == LiveEngineTier.GEMINI_DUPLEX_LIVE) {
            runCatching { duplexSession?.stopAudioConversation() }
        }
        _state.update {
            it.copy(
                isPaused = true,
                phase = LiveVoicePhase.PAUSED,
                statusDetail = "Conversation paused · Context & memory held safely",
            )
        }
    }

    fun resumeSession() {
        if (!_state.value.isPaused) return
        RedsSoundEngine.playEdgeOpen()
        _state.update { it.copy(isPaused = false) }
        if (_state.value.activeTier == LiveEngineTier.GEMINI_DUPLEX_LIVE) {
            activateBestAvailableTier(currentPrefs)
        } else {
            _state.update {
                it.copy(
                    phase = LiveVoicePhase.READY,
                    statusDetail = if (connectivityMonitor.isOnline.value) {
                        "Adaptive Voice resumed · Ready to listen"
                    } else {
                        "Offline Memory Voice resumed"
                    },
                )
            }
            if (_state.value.isHandsFreeLoop && voiceIo.hasMicPermission()) {
                beginAdaptiveListeningCycle()
            }
        }
    }

    /**
     * Interrupts Red immediately mid-sentence or mid-generation, saves partial spoken text cleanly
     * with an interruption marker, and yields the floor back to the user right away.
     */
    fun interruptAssistant() {
        RedsSoundEngine.playTap()
        voiceIo.stopSpeaking()
        val partialReply = _state.value.streamingReply.trim()
        val hadActiveTurn = adaptiveTurnJob?.isActive == true || _state.value.phase == LiveVoicePhase.SPEAKING
        adaptiveTurnJob?.cancel()

        val convId = _state.value.conversationId
        if (partialReply.isNotBlank() && convId != null) {
            val savedPartial = "$partialReply — [interrupted]"
            scope.launch {
                recordLiveTurn(convId, MessageRole.ASSISTANT, savedPartial, interrupted = true)
            }
        }

        _state.update {
            it.copy(
                isPaused = false,
                streamingReply = "",
                phase = if (voiceIo.hasMicPermission()) LiveVoicePhase.LISTENING else LiveVoicePhase.READY,
                statusDetail = if (hadActiveTurn) {
                    "Interrupted · Listening to you now"
                } else {
                    "Go ahead — I'm listening"
                },
            )
        }

        if (_state.value.activeTier != LiveEngineTier.GEMINI_DUPLEX_LIVE && voiceIo.hasMicPermission()) {
            beginAdaptiveListeningCycle()
        }
    }

    /**
     * Triggers a natural brief check-in or continuation if the user pauses and wants Red to chime in.
     */
    fun triggerNaturalCheckIn() {
        val prompt = "Give a brief, warm, natural conversational check-in based on what we were just discussing (1-2 spoken sentences)."
        sendSpokenOrTypedTurn(prompt, recordUserPrompt = false)
    }

    fun toggleHandsFreeLoop(enabled: Boolean) {
        _state.update { it.copy(isHandsFreeLoop = enabled) }
        if (enabled && !_state.value.isPaused && voiceIo.hasMicPermission()) {
            beginAdaptiveListeningCycle()
        } else if (!enabled) {
            voiceIo.stopListening()
        }
    }

    fun updatePersona(persona: LiveVoicePersona) {
        currentPrefs = currentPrefs.copy(liveVoicePersona = persona)
        if (_state.value.isActive && _state.value.activeTier == LiveEngineTier.GEMINI_DUPLEX_LIVE) {
            // Re-tune live voice if active
            launchDuplexLiveTier(currentPrefs)
        } else if (_state.value.isActive) {
            val activeLabel = currentPrefs.customVoiceId.trim().ifBlank { persona.label }
            _state.update { it.copy(statusDetail = "Voice ready ($activeLabel)") }
        }
    }

    fun updateCustomVoiceId(voiceId: String) {
        val cleaned = voiceId.trim()
        currentPrefs = currentPrefs.copy(customVoiceId = cleaned)
        if (_state.value.isActive && _state.value.activeTier == LiveEngineTier.GEMINI_DUPLEX_LIVE) {
            launchDuplexLiveTier(currentPrefs)
        } else if (_state.value.isActive) {
            val activeLabel = cleaned.ifBlank { currentPrefs.liveVoicePersona.label }
            _state.update { it.copy(statusDetail = "Voice ready ($activeLabel)") }
        }
    }

    fun sendSpokenOrTypedTurn(rawInput: String, recordUserPrompt: Boolean = true) {
        val input = rawInput.trim()
        if (input.isEmpty()) return

        // If user starts speaking/sending while AI is speaking, interrupt cleanly first!
        if (_state.value.phase == LiveVoicePhase.SPEAKING || adaptiveTurnJob?.isActive == true) {
            voiceIo.stopSpeaking()
            adaptiveTurnJob?.cancel()
        }
        voiceIo.stopListening()

        // If Gemini Duplex session is live and connected, push real-time text into it too
        val live = duplexSession
        if (_state.value.activeTier == LiveEngineTier.GEMINI_DUPLEX_LIVE && live != null && !live.isClosed()) {
            scope.launch {
                try {
                    val convId = ensureConversationId(deriveLiveTitle(input))
                    if (recordUserPrompt) {
                        recordLiveTurn(convId, MessageRole.USER, input)
                    }
                    _state.update { it.copy(phase = LiveVoicePhase.THINKING, partialUserSpeech = "") }
                    live.send(input)
                    return@launch
                } catch (e: Exception) {
                    Log.w(TAG, "Live WebSocket send failed; seamlessly completing via Adaptive Voice", e)
                    duplexSession = null
                    completeAdaptiveOrOfflineTurn(input, recordUserPrompt)
                }
            }
            return
        }

        completeAdaptiveOrOfflineTurn(input, recordUserPrompt)
    }

    private fun completeAdaptiveOrOfflineTurn(input: String, recordUserPrompt: Boolean) {
        adaptiveTurnJob?.cancel()
        adaptiveTurnJob = scope.launch {
            val convId = ensureConversationId(deriveLiveTitle(input))
            if (recordUserPrompt) {
                recordLiveTurn(convId, MessageRole.USER, input)
            }

            _state.update {
                it.copy(
                    isPaused = false,
                    phase = LiveVoicePhase.THINKING,
                    partialUserSpeech = "",
                    streamingReply = "",
                )
            }

            val online = connectivityMonitor.isOnline.value
            val request = buildMemoryGroundedRequest(convId, input, currentPrefs)

            if (!online) {
                val offlineReply = buildOfflineMemoryResponse(input, request)
                deliverAdaptiveSpokenReply(convId, input, offlineReply, isOffline = true)
                return@launch
            }

            var streamedSoFar = ""
            var spokenCursor = 0
            var flushedFirstChunk = false
            val assistantMsgId = UUID.randomUUID().toString()
            var succeeded = false

            try {
                val activeVoiceLabel = currentPrefs.customVoiceId.trim().ifBlank { currentPrefs.liveVoicePersona.label }
                _state.update {
                    it.copy(
                        activeTier = LiveEngineTier.ADAPTIVE_STREAM_VOICE,
                        statusDetail = "Streaming natural voice ($activeVoiceLabel)",
                    )
                }
                aiRouter.streamResponse(request).collect { event ->
                    when (event) {
                        is AiStreamEvent.Started -> Unit
                        is AiStreamEvent.Delta -> {
                            streamedSoFar = event.accumulatedText
                            _state.update {
                                it.copy(
                                    phase = LiveVoicePhase.SPEAKING,
                                    streamingReply = streamedSoFar,
                                )
                            }
                            val nextCursor = flushCompleteSentencesToTts(
                                fullText = streamedSoFar,
                                cursor = spokenCursor,
                                itemId = assistantMsgId,
                                isFirstChunk = !flushedFirstChunk,
                            )
                            if (nextCursor > spokenCursor) {
                                flushedFirstChunk = true
                                spokenCursor = nextCursor
                            }
                        }
                        is AiStreamEvent.Completed -> {
                            succeeded = true
                            val finalText = event.fullText
                            upsertLiveTurn(convId, assistantMsgId, MessageRole.ASSISTANT, finalText)
                            val remainder = finalText.substring(spokenCursor.coerceAtMost(finalText.length)).trim()
                            val tailText = remainder.ifBlank { if (spokenCursor == 0) finalText else "" }
                            _state.update { it.copy(streamingReply = "") }
                            if (tailText.isNotBlank()) {
                                voiceIo.speak(
                                    text = tailText,
                                    persona = currentPrefs.liveVoicePersona,
                                    flush = false,
                                    itemId = assistantMsgId,
                                    customVoiceId = currentPrefs.customVoiceId,
                                ) {
                                    onReplySpeechFinished()
                                }
                            } else {
                                voiceIo.notifyWhenSpeechIdle {
                                    onReplySpeechFinished()
                                }
                            }
                            if (recordUserPrompt) {
                                scope.launch { learningEngine.learnFromExchange(convId, input, finalText) }
                            }
                        }
                        is AiStreamEvent.Error -> {
                            // Never stop on cloud failure: gracefully pivot to offline memory-grounded voice!
                            val fallback = buildOfflineMemoryResponse(input, request)
                            deliverAdaptiveSpokenReply(convId, input, fallback, isOffline = true)
                            succeeded = true
                        }
                    }
                }
                if (!succeeded && streamedSoFar.isBlank()) {
                    val fallback = buildOfflineMemoryResponse(input, request)
                    deliverAdaptiveSpokenReply(convId, input, fallback, isOffline = true)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Streaming voice turn fallback to offline memory", e)
                val fallback = buildOfflineMemoryResponse(input, request)
                deliverAdaptiveSpokenReply(convId, input, fallback, isOffline = true)
            }
        }
    }

    private fun deliverAdaptiveSpokenReply(
        convId: String,
        userInput: String,
        reply: String,
        isOffline: Boolean,
    ) {
        val replyMsgId = UUID.randomUUID().toString()
        scope.launch {
            upsertLiveTurn(convId, replyMsgId, MessageRole.ASSISTANT, reply)
            learningEngine.learnFromExchange(convId, userInput, reply)
        }
        _state.update {
            it.copy(
                activeTier = if (isOffline) LiveEngineTier.OFFLINE_COMPANION_VOICE else it.activeTier,
                phase = LiveVoicePhase.SPEAKING,
                streamingReply = reply,
                statusDetail = if (isOffline) {
                    "Offline Memory Voice · Grounded in your personal history"
                } else {
                    it.statusDetail
                },
            )
        }
        voiceIo.speak(
            text = reply,
            persona = currentPrefs.liveVoicePersona,
            flush = true,
            itemId = replyMsgId,
            customVoiceId = currentPrefs.customVoiceId,
        ) {
            _state.update { it.copy(streamingReply = "") }
            onReplySpeechFinished()
        }
    }

    private fun onReplySpeechFinished() {
        val current = _state.value
        if (!current.isActive || current.isPaused) return
        if (current.isHandsFreeLoop && voiceIo.hasMicPermission() && voiceIo.isVoiceInputAvailable()) {
            beginAdaptiveListeningCycle()
        } else {
            _state.update { it.copy(phase = LiveVoicePhase.READY) }
        }
    }

    private fun flushCompleteSentencesToTts(
        fullText: String,
        cursor: Int,
        itemId: String,
        isFirstChunk: Boolean,
    ): Int {
        if (cursor >= fullText.length) return cursor
        val pending = fullText.substring(cursor)
        val minChars = if (isFirstChunk) FIRST_TTS_MIN_CHARS else FOLLOWUP_TTS_TARGET_CHARS
        if (pending.length < minChars) return cursor

        // Flush the first natural sentence quickly for low time-to-first-audio,
        // then coalesce follow-up sentences into flowing phrases so prosody stays smooth.
        val matches = Regex("[.!?\\n]+\\s").findAll(pending).toList()
        if (matches.isEmpty()) return cursor
        val chosenMatch = if (isFirstChunk) {
            matches.firstOrNull { it.range.last + 1 >= FIRST_TTS_MIN_CHARS } ?: return cursor
        } else {
            matches.lastOrNull { it.range.last + 1 >= minChars } ?: return cursor
        }
        val endIdx = cursor + chosenMatch.range.last + 1
        val phrase = fullText.substring(cursor, endIdx).trim()
        if (phrase.isNotEmpty()) {
            voiceIo.speak(
                text = phrase,
                persona = currentPrefs.liveVoicePersona,
                flush = false,
                itemId = itemId,
                customVoiceId = currentPrefs.customVoiceId,
                onAllFinished = null,
            )
        }
        return endIdx
    }

    private suspend fun ensureConversationId(defaultTitle: String): String {
        val existing = _state.value.conversationId
        if (existing != null) return existing
        val created = localRepository.createConversation(title = defaultTitle)
        _state.update { it.copy(conversationId = created.id) }
        return created.id
    }

    private suspend fun buildMemoryGroundedRequest(
        convId: String,
        prompt: String,
        preferences: UserPreferences,
    ): ConversationRequest {
        val currentHistory = localRepository.getMessagesOnce(convId)
        val memories = if (preferences.includeMemoryContext) {
            localRepository.getAllMemoriesOnce()
        } else {
            emptyList()
        }
        val projects = if (preferences.includeMemoryContext) {
            localRepository.getAllProjectsOnce().filter { it.status == "ACTIVE" }
        } else {
            emptyList()
        }
        val crossHistory = if (preferences.includeMemoryContext) {
            localRepository.recallCrossConversationContext(convId, prompt)
        } else {
            emptyList()
        }
        return ConversationRequest(
            userPrompt = prompt,
            history = currentHistory,
            preferences = preferences,
            relevantMemories = memories,
            activeProjects = projects,
            recalledPastExchanges = crossHistory,
            isLiveVoiceSession = true,
            userIdentityHint = currentIdentityHint,
        )
    }

    private fun recordLiveTurn(
        convId: String,
        role: MessageRole,
        text: String,
        interrupted: Boolean = false,
    ): String {
        val msgId = UUID.randomUUID().toString()
        upsertLiveTurn(convId, msgId, role, text, interrupted)
        return msgId
    }

    private fun upsertLiveTurn(
        convId: String,
        msgId: String,
        role: MessageRole,
        text: String,
        interrupted: Boolean = false,
    ) {
        val now = System.currentTimeMillis()
        val entry = LiveTranscriptEntry(
            id = msgId,
            role = role,
            text = text,
            timestamp = now,
            wasInterrupted = interrupted,
        )
        _state.update { state ->
            val existingIdx = state.liveTranscript.indexOfFirst { it.id == msgId }
            val updatedList = if (existingIdx >= 0) {
                state.liveTranscript.toMutableList().apply { set(existingIdx, entry) }
            } else {
                (state.liveTranscript + entry).takeLast(60)
            }
            state.copy(liveTranscript = updatedList)
        }
        scope.launch {
            localRepository.saveMessageAndUpdateConversation(
                message = Message(
                    id = msgId,
                    conversationId = convId,
                    role = role,
                    content = text,
                    reasoningMode = currentPrefs.reasoningMode,
                    providerAdapterId = _state.value.activeTier.name.lowercase(),
                    createdAt = now,
                    updatedAt = now,
                ),
                derivedTitleIfDefault = if (role == MessageRole.USER) deriveLiveTitle(text) else null,
            )
        }
    }

    fun toggleEntryPlayback(entry: LiveTranscriptEntry) {
        if (entry.text.isBlank()) return
        val wasPlayingThis = voiceIo.playingItemId.value == entry.id && voiceIo.isSpeaking.value
        if (wasPlayingThis) {
            voiceIo.stopSpeaking()
            return
        }
        voiceIo.stopListening()
        _state.update {
            it.copy(
                phase = LiveVoicePhase.SPEAKING,
                statusDetail = "Playing response audio (${currentPrefs.liveVoicePersona.label})",
            )
        }
        voiceIo.togglePlayback(
            itemId = entry.id,
            text = entry.text,
            persona = currentPrefs.liveVoicePersona,
            customVoiceId = currentPrefs.customVoiceId,
        ) {
            if (_state.value.isActive) {
                onReplySpeechFinished()
            }
        }
    }

    internal fun buildOfflineMemoryResponse(
        userPrompt: String,
        request: ConversationRequest,
    ): String {
        val lower = userPrompt.lowercase()
        val userNameMem = request.relevantMemories.firstOrNull {
            it.title.equals("User Name", ignoreCase = true)
        }
        val nameGreeting = userNameMem?.content
            ?.substringAfter("called ")
            ?.trimEnd('.')
            ?.let { "$it, " }
            ?: ""

        // Search past conversations & memories for matching words
        val queryTokens = lower.split(Regex("[^a-z0-9]+")).filter { it.length >= 4 }
        val matchingExchange = request.recalledPastExchanges.firstOrNull { ex ->
            queryTokens.any { token -> ex.content.lowercase().contains(token) }
        } ?: request.recalledPastExchanges.lastOrNull()

        val matchingMemory = request.relevantMemories.firstOrNull { mem ->
            queryTokens.any { token ->
                mem.content.lowercase().contains(token) || mem.title.lowercase().contains(token)
            }
        } ?: request.relevantMemories.firstOrNull()

        return buildString {
            append("${nameGreeting}I'm right here with you, even offline. ")
            if (matchingExchange != null) {
                val dateStr = SimpleDateFormat("MMMM d, yyyy", Locale.US)
                    .format(Date(matchingExchange.timestamp))
                append(
                    "I still remember our conversation from $dateStr in \"${matchingExchange.conversationTitle}\" where we touched on: ${matchingExchange.content.take(150)}. ",
                )
            } else if (matchingMemory != null) {
                append("Keeping in mind what I know about you (${matchingMemory.title}: ${matchingMemory.content.take(140)}), ")
            }
            if (request.activeProjects.isNotEmpty()) {
                val proj = request.activeProjects.first()
                append("We also still have your ${proj.name} project on deck. ")
            }
            append("Tell me where your head is at right now and we'll keep working through it together.")
        }.trim()
    }

    private fun deriveLiveTitle(text: String): String {
        val clean = text.replace("\n", " ").trim()
        return if (clean.length <= 38) "Live · $clean" else "Live · ${clean.take(35)}..."
    }

    fun endSession() {
        voiceIo.stopListening()
        voiceIo.stopSpeaking()
        adaptiveTurnJob?.cancel()
        duplexJob?.cancel()
        energyMonitorJob?.cancel()
        activeDuplexUserMsgId = null
        activeDuplexAssistantMsgId = null
        lastLearnedDuplexAssistantId = null
        runCatching { duplexSession?.stopAudioConversation() }
        duplexSession = null
        _state.update {
            LiveChatUiState(
                isActive = false,
                conversationId = it.conversationId,
                hasMicPermission = voiceIo.hasMicPermission(),
            )
        }
    }
}
