package com.example.data.ai

import android.util.Log
import com.example.core.network.ConnectivityMonitor
import com.example.domain.ai.AdvancedReasoningAdapter
import com.example.domain.ai.AiStreamEvent
import com.example.domain.ai.ConversationRequest
import com.example.domain.ai.ConversationalIntelligenceAdapter
import com.example.domain.ai.ImageGenerationAdapter
import com.example.domain.ai.InternetResearchAdapter
import com.example.domain.ai.LiveAudioAdapter
import com.example.domain.ai.ProviderAvailabilityMonitor
import com.example.domain.ai.SpeechSynthesisAdapter
import com.example.domain.ai.VisionAdapter
import com.example.domain.model.MessageRole
import com.example.domain.model.ProviderCapability
import com.example.domain.model.ProviderHealth
import com.example.domain.model.ProviderSelectionMode
import com.example.domain.model.ProviderStatus
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout

private const val TAG = "RedAiProviders"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

class DefaultProviderAvailabilityMonitor(
    private val connectivityMonitor: ConnectivityMonitor,
) : ProviderAvailabilityMonitor {

    private val _providerStatuses = MutableStateFlow(buildInitialStatuses())
    override val providerStatuses: StateFlow<List<ProviderStatus>> = _providerStatuses.asStateFlow()

    private fun buildInitialStatuses(): List<ProviderStatus> {
        val online = connectivityMonitor.isOnline.value
        val chatHealth = if (online) ProviderHealth.READY else ProviderHealth.OFFLINE
        val detail = if (online) {
            "Server-side attestation & failover ready"
        } else {
            "Offline · Local memory available"
        }
        return listOf(
            ProviderStatus(
                capability = ProviderCapability.CONVERSATIONAL_INTELLIGENCE,
                adapterName = "Red's Dialogue Engine",
                health = chatHealth,
                activeTierLabel = "Primary + Fast Fallback",
                statusDetail = detail,
            ),
            ProviderStatus(
                capability = ProviderCapability.ADVANCED_REASONING,
                adapterName = "Red's Reasoning Engine",
                health = chatHealth,
                activeTierLabel = "Structured Deep Analysis",
                statusDetail = detail,
            ),
            ProviderStatus(
                capability = ProviderCapability.MEMORY,
                adapterName = "Local-First Memory + Optional Sync",
                health = ProviderHealth.READY,
                activeTierLabel = "Room SQLite (On-Device)",
                statusDetail = "Offline-capable local persistence active",
            ),
            ProviderStatus(
                capability = ProviderCapability.AUTHENTICATION,
                adapterName = "Google Sign-In (Credential Manager)",
                health = if (online) ProviderHealth.READY else ProviderHealth.OFFLINE,
                activeTierLabel = "Optional Cloud Identity",
                statusDetail = "Required only if you enable Cloud Sync",
            ),
            ProviderStatus(
                capability = ProviderCapability.LIVE_AUDIO,
                adapterName = "Red's Duplex Voice + Adaptive Failover",
                health = ProviderHealth.READY,
                activeTierLabel = if (online) "Gemini Live + Streaming Voice" else "Offline Voice + Local Memory",
                statusDetail = "Duplex real-time voice with automatic speech+TTS fallback (zero limits)",
            ),
            ProviderStatus(
                capability = ProviderCapability.SPEECH_SYNTHESIS,
                adapterName = "Gemini 3.8 Neural Voice",
                health = if (online) ProviderHealth.READY else ProviderHealth.DEGRADED,
                activeTierLabel = if (online) "Neural 24kHz PCM + Enhanced Offline" else "Enhanced On-Device Voice",
                statusDetail = "10 lifelike human voices with low-latency streaming & instant interruption",
            ),
            ProviderStatus(
                capability = ProviderCapability.VISION,
                adapterName = "Gemini Multimodal Vision",
                health = if (online) ProviderHealth.READY else ProviderHealth.OFFLINE,
                activeTierLabel = if (online) "Zero-Permission Photo Picker" else "Offline · Manual Notes Ready",
                statusDetail = "Analyze photos in chat and auto-log visual observations to Memory Vault",
            ),
            ProviderStatus(
                capability = ProviderCapability.INTERNET_RESEARCH,
                adapterName = "Live Web Search Grounding",
                health = if (online) ProviderHealth.READY else ProviderHealth.OFFLINE,
                activeTierLabel = if (online) "Google Search Grounded" else "Offline",
                statusDetail = "Real-time answers with verifiable web source citations",
            ),
            ProviderStatus(
                capability = ProviderCapability.IMAGE_GENERATION,
                adapterName = "AI Image Studio (Nano Banana 2.1)",
                health = if (online) ProviderHealth.READY else ProviderHealth.OFFLINE,
                activeTierLabel = if (online) "Gemini Image Synthesis" else "Offline",
                statusDetail = "Generate studio-grade images directly inside Motion Studio",
            ),
            ProviderStatus(
                capability = ProviderCapability.GIF_GENERATION,
                adapterName = "Unrestricted GIF89a Engine",
                health = ProviderHealth.READY,
                activeTierLabel = "On-Device · Free & Unlimited",
                statusDetail = "Local NeuQuant + LZW encoder ready offline with no watermarks",
            ),
            ProviderStatus(
                capability = ProviderCapability.VIDEO_GENERATION,
                adapterName = "Unrestricted H.264 MP4 Engine",
                health = ProviderHealth.READY,
                activeTierLabel = "MediaCodec · Free & Unlimited",
                statusDetail = "On-device MP4 synthesizer ready offline up to 1080p @ 60fps",
            ),
        )
    }

    override fun updateStatus(capability: ProviderCapability, status: ProviderStatus) {
        _providerStatuses.value = _providerStatuses.value.map { current ->
            if (current.capability == capability) status else current
        }
    }

    override fun refreshEnvironmentReadiness() {
        val online = connectivityMonitor.isOnline.value
        val now = System.currentTimeMillis()
        _providerStatuses.value = _providerStatuses.value.map { current ->
            when (current.capability) {
                ProviderCapability.CONVERSATIONAL_INTELLIGENCE,
                ProviderCapability.ADVANCED_REASONING,
                ProviderCapability.AUTHENTICATION,
                ProviderCapability.VISION,
                ProviderCapability.INTERNET_RESEARCH,
                ProviderCapability.IMAGE_GENERATION -> {
                    val nextHealth = if (!online) {
                        ProviderHealth.OFFLINE
                    } else if (current.health == ProviderHealth.OFFLINE) {
                        ProviderHealth.READY
                    } else {
                        current.health
                    }
                    current.copy(
                        health = nextHealth,
                        lastCheckedAt = now,
                        activeTierLabel = when (current.capability) {
                            ProviderCapability.VISION ->
                                if (online) "Zero-Permission Photo Picker" else "Offline · Manual Notes Ready"
                            ProviderCapability.INTERNET_RESEARCH ->
                                if (online) "Google Search Grounded" else "Offline"
                            ProviderCapability.IMAGE_GENERATION ->
                                if (online) "Gemini Image Synthesis" else "Offline"
                            else -> current.activeTierLabel
                        },
                        statusDetail = if (!online) {
                            "Offline · Local memory available"
                        } else if (current.health == ProviderHealth.OFFLINE) {
                            "Online · Ready"
                        } else {
                            current.statusDetail
                        },
                    )
                }
                ProviderCapability.LIVE_AUDIO -> {
                    current.copy(
                        health = ProviderHealth.READY,
                        lastCheckedAt = now,
                        activeTierLabel = if (online) "Gemini Live + Streaming Voice" else "Offline Voice + Local Memory",
                    )
                }
                ProviderCapability.SPEECH_SYNTHESIS -> {
                    current.copy(
                        health = if (online) ProviderHealth.READY else ProviderHealth.DEGRADED,
                        lastCheckedAt = now,
                        activeTierLabel = if (online) "Neural 24kHz PCM + Enhanced Offline" else "Enhanced On-Device Voice",
                    )
                }
                else -> current
            }
        }
    }
}

class FirebaseAiInferenceEngine(
    private val connectivityMonitor: ConnectivityMonitor,
    private val availabilityMonitor: ProviderAvailabilityMonitor,
) : ConversationalIntelligenceAdapter, AdvancedReasoningAdapter {

    override val adapterId: String = "server-ai-gateway"

    private fun createModel(
        modelName: String,
        thinkingLevel: ThinkingLevel,
        systemInstructionText: String,
    ): GenerativeModel {
        return Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    this.thinkingLevel = thinkingLevel
                }
            },
            systemInstruction = content { text(systemInstructionText) },
        )
    }

    private fun isTransientFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in message }
        }
        return false
    }

    override fun streamDialogue(
        request: ConversationRequest,
        selectionMode: ProviderSelectionMode,
    ): Flow<AiStreamEvent> = executeInference(
        capability = ProviderCapability.CONVERSATIONAL_INTELLIGENCE,
        primaryThinking = ThinkingLevel.LOW,
        request = request,
        selectionMode = selectionMode,
    )

    override fun streamDeepReasoning(
        request: ConversationRequest,
        selectionMode: ProviderSelectionMode,
    ): Flow<AiStreamEvent> = executeInference(
        capability = ProviderCapability.ADVANCED_REASONING,
        primaryThinking = ThinkingLevel.MEDIUM,
        request = request,
        selectionMode = selectionMode,
    )

    private fun executeInference(
        capability: ProviderCapability,
        primaryThinking: ThinkingLevel,
        request: ConversationRequest,
        selectionMode: ProviderSelectionMode,
    ): Flow<AiStreamEvent> = flow {
        emit(AiStreamEvent.Started)

        if (!connectivityMonitor.isOnline.value) {
            availabilityMonitor.updateStatus(
                capability,
                ProviderStatus(
                    capability = capability,
                    adapterName = capability.label,
                    health = ProviderHealth.OFFLINE,
                    activeTierLabel = "Offline",
                    lastCheckedAt = System.currentTimeMillis(),
                    statusDetail = "No internet connection · Local history & memories remain available",
                ),
            )
            emit(
                AiStreamEvent.Error(
                    message = "You are offline. Red's AI cannot reach the inference gateway right now, but all saved dialogues and memories remain accessible locally.",
                    isRecoverable = true,
                    isOffline = true,
                ),
            )
            return@flow
        }

        val systemInstruction = RedsPersonalityPrompt.buildSystemInstruction(request)
        val historyContent: List<Content> = request.history
            .filter { !it.isError && it.content.isNotBlank() && it.role != MessageRole.SYSTEM }
            .takeLast(60)
            .map { msg ->
                val role = if (msg.role == MessageRole.USER) "user" else "model"
                content(role) { text(msg.content) }
            }

        val primaryModel by lazy {
            createModel("gemini-4-hydrogen", primaryThinking, systemInstruction)
        }
        val fallbackModel by lazy {
            createModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, systemInstruction)
        }

        val startTime = System.currentTimeMillis()
        var usedFallback = false
        var activeTier = "Primary Engine"

        suspend fun streamFromModel(
            model: GenerativeModel,
            tierId: String,
            emitDelta: suspend (String) -> Unit,
        ): String {
            val chat = model.startChat(history = historyContent)
            val accumulated = StringBuilder()
            chat.sendMessageStream(request.userPrompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    accumulated.append(delta)
                    emitDelta(accumulated.toString())
                }
            }
            return accumulated.toString()
        }

        try {
            val fullText = when (selectionMode) {
                ProviderSelectionMode.FAST_ONLY -> {
                    activeTier = "Fast Engine"
                    withTimeout(FALLBACK_TIMEOUT_MS) {
                        streamFromModel(fallbackModel, "fast-tier") { acc ->
                            emit(AiStreamEvent.Delta(acc, "fast-tier"))
                        }
                    }
                }
                ProviderSelectionMode.PRIMARY_ONLY -> {
                    activeTier = "Primary Engine"
                    withTimeout(PRIMARY_TIMEOUT_MS + 10_000L) {
                        streamFromModel(primaryModel, "primary-tier") { acc ->
                            emit(AiStreamEvent.Delta(acc, "primary-tier"))
                        }
                    }
                }
                ProviderSelectionMode.AUTO_WITH_FALLBACK -> {
                    if (request.isLiveVoiceSession) {
                        // Fast-first for live spoken dialogue to slash time-to-first-word.
                        try {
                            activeTier = "Fast Live Voice Engine"
                            withTimeout(10_000L) {
                                streamFromModel(fallbackModel, "fast-voice-tier") { acc ->
                                    emit(AiStreamEvent.Delta(acc, "fast-voice-tier"))
                                }
                            }
                        } catch (e: TimeoutCancellationException) {
                            currentCoroutineContext().ensureActive()
                            Log.w(TAG, "Fast live voice timed out; switching to primary model", e)
                            usedFallback = true
                            activeTier = "Primary Voice Engine"
                            withTimeout(22_000L) {
                                streamFromModel(primaryModel, "primary-tier") { acc ->
                                    emit(AiStreamEvent.Delta(acc, "primary-tier"))
                                }
                            }
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            if (!isTransientFailure(e)) throw e
                            Log.w(TAG, "Fast live voice transient failure; switching to primary model", e)
                            usedFallback = true
                            activeTier = "Primary Voice Engine"
                            withTimeout(22_000L) {
                                streamFromModel(primaryModel, "primary-tier") { acc ->
                                    emit(AiStreamEvent.Delta(acc, "primary-tier"))
                                }
                            }
                        }
                    } else {
                        try {
                            activeTier = "Primary Engine"
                            withTimeout(PRIMARY_TIMEOUT_MS) {
                                streamFromModel(primaryModel, "primary-tier") { acc ->
                                    emit(AiStreamEvent.Delta(acc, "primary-tier"))
                                }
                            }
                        } catch (e: TimeoutCancellationException) {
                            currentCoroutineContext().ensureActive()
                            Log.w(TAG, "Primary engine timed out after ${PRIMARY_TIMEOUT_MS}ms; switching to fallback", e)
                            usedFallback = true
                            activeTier = "Fast Fallback Engine"
                            withTimeout(FALLBACK_TIMEOUT_MS) {
                                streamFromModel(fallbackModel, "fallback-tier") { acc ->
                                    emit(AiStreamEvent.Delta(acc, "fallback-tier"))
                                }
                            }
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            if (!isTransientFailure(e)) throw e
                            Log.w(TAG, "Primary engine hit transient failure; switching to fallback", e)
                            usedFallback = true
                            activeTier = "Fast Fallback Engine"
                            withTimeout(FALLBACK_TIMEOUT_MS) {
                                streamFromModel(fallbackModel, "fallback-tier") { acc ->
                                    emit(AiStreamEvent.Delta(acc, "fallback-tier"))
                                }
                            }
                        }
                    }
                }
            }

            val elapsed = System.currentTimeMillis() - startTime
            if (fullText.isBlank()) {
                availabilityMonitor.updateStatus(
                    capability,
                    ProviderStatus(
                        capability = capability,
                        adapterName = capability.label,
                        health = ProviderHealth.ERROR,
                        activeTierLabel = activeTier,
                        lastLatencyMs = elapsed,
                        lastCheckedAt = System.currentTimeMillis(),
                        statusDetail = "Empty response returned",
                    ),
                )
                emit(
                    AiStreamEvent.Error(
                        message = "No response text was returned. Please retry your message.",
                        isRecoverable = true,
                    ),
                )
            } else {
                availabilityMonitor.updateStatus(
                    capability,
                    ProviderStatus(
                        capability = capability,
                        adapterName = capability.label,
                        health = if (usedFallback) ProviderHealth.DEGRADED else ProviderHealth.READY,
                        activeTierLabel = activeTier,
                        lastLatencyMs = elapsed,
                        lastCheckedAt = System.currentTimeMillis(),
                        statusDetail = if (usedFallback) {
                            "Succeeded via automatic fallback in ${elapsed}ms"
                        } else {
                            "Healthy · Last response in ${elapsed}ms"
                        },
                    ),
                )
                emit(
                    AiStreamEvent.Completed(
                        fullText = fullText,
                        adapterId = if (usedFallback) "fallback-tier" else "primary-tier",
                        latencyMs = elapsed,
                        usedFallback = usedFallback,
                    ),
                )
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Inference timed out", e)
            availabilityMonitor.updateStatus(
                capability,
                ProviderStatus(
                    capability = capability,
                    adapterName = capability.label,
                    health = ProviderHealth.ERROR,
                    activeTierLabel = activeTier,
                    lastCheckedAt = System.currentTimeMillis(),
                    statusDetail = "Inference request timed out",
                ),
            )
            emit(
                AiStreamEvent.Error(
                    message = "The response timed out before completing. Check your connection and tap Retry.",
                    isRecoverable = true,
                ),
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Inference failed", e)
            val errMsg = e.localizedMessage ?: "Unable to complete AI inference."
            availabilityMonitor.updateStatus(
                capability,
                ProviderStatus(
                    capability = capability,
                    adapterName = capability.label,
                    health = ProviderHealth.ERROR,
                    activeTierLabel = activeTier,
                    lastCheckedAt = System.currentTimeMillis(),
                    statusDetail = errMsg,
                ),
            )
            emit(
                AiStreamEvent.Error(
                    message = errMsg,
                    isRecoverable = true,
                ),
            )
        }
    }
}

class PreparedLiveAudioAdapter : LiveAudioAdapter {
    override val adapterId: String = "gemini-live-smart-mic"
    override fun isReady(): Boolean = true
    override fun statusNote(): String = "Real-time live voice active with automatic working-mic detection and failover."
}

class PreparedSpeechSynthesisAdapter : SpeechSynthesisAdapter {
    override val adapterId: String = "gemini-3.8-neural-tts"
    override fun isReady(): Boolean = true
    override fun statusNote(): String = "Gemini 3.8 Neural TTS active with 10 natural human voices and enhanced offline fallback."
}

class PreparedVisionAdapter : VisionAdapter {
    override val adapterId: String = "gemini-multimodal-vision"
    override fun isReady(): Boolean = true
    override fun statusNote(): String = "Gemini Vision active via zero-permission Photo Picker in Chat and Memory Vault."
}

class PreparedInternetResearchAdapter : InternetResearchAdapter {
    override val adapterId: String = "gemini-google-search"
    override fun isReady(): Boolean = true
    override fun statusNote(): String = "Google Search grounding active directly from the chat composer."
}

class PreparedImageGenerationAdapter : ImageGenerationAdapter {
    override val adapterId: String = "gemini-nano-banana-2.1"
    override fun isReady(): Boolean = true
    override fun statusNote(): String = "Gemini Nano Banana 2.1 image studio active inside Motion Studio."
}
