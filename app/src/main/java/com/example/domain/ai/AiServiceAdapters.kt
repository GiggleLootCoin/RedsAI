package com.example.domain.ai

import com.example.domain.model.GeneratedMediaRecord
import com.example.domain.model.MemoryItem
import com.example.domain.model.Message
import com.example.domain.model.MotionProjectSpec
import com.example.domain.model.MotionVisualStyle
import com.example.domain.model.ProjectRecord
import com.example.domain.model.ProviderCapability
import com.example.domain.model.ProviderSelectionMode
import com.example.domain.model.ProviderStatus
import com.example.domain.model.ReasoningMode
import com.example.domain.model.RecalledPastExchange
import com.example.domain.model.StoryboardScene
import com.example.domain.model.UserPreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import java.io.File

data class ConversationRequest(
    val userPrompt: String,
    val history: List<Message>,
    val preferences: UserPreferences,
    val relevantMemories: List<MemoryItem>,
    val activeProjects: List<ProjectRecord>,
    val recalledPastExchanges: List<RecalledPastExchange> = emptyList(),
    val isLiveVoiceSession: Boolean = false,
    val userIdentityHint: String? = null,
)

sealed interface AiStreamEvent {
    data object Started : AiStreamEvent
    data class Delta(val accumulatedText: String, val adapterId: String) : AiStreamEvent
    data class Completed(
        val fullText: String,
        val adapterId: String,
        val latencyMs: Long,
        val usedFallback: Boolean,
    ) : AiStreamEvent
    data class Error(
        val message: String,
        val isRecoverable: Boolean,
        val isOffline: Boolean = false,
    ) : AiStreamEvent
}

interface ConversationalIntelligenceAdapter {
    val adapterId: String
    fun streamDialogue(
        request: ConversationRequest,
        selectionMode: ProviderSelectionMode,
    ): Flow<AiStreamEvent>
}

interface AdvancedReasoningAdapter {
    val adapterId: String
    fun streamDeepReasoning(
        request: ConversationRequest,
        selectionMode: ProviderSelectionMode,
    ): Flow<AiStreamEvent>
}

interface LiveAudioAdapter {
    val adapterId: String
    fun isReady(): Boolean
    fun statusNote(): String
}

interface SpeechSynthesisAdapter {
    val adapterId: String
    fun isReady(): Boolean
    fun statusNote(): String
}

interface VisionAdapter {
    val adapterId: String
    fun isReady(): Boolean
    fun statusNote(): String
}

interface InternetResearchAdapter {
    val adapterId: String
    fun isReady(): Boolean
    fun statusNote(): String
}

interface ImageGenerationAdapter {
    val adapterId: String
    fun isReady(): Boolean
    fun statusNote(): String
}

data class MediaRenderProgress(
    val currentFrame: Int,
    val totalFrames: Int,
    val stageLabel: String,
) {
    val fraction: Float
        get() = if (totalFrames <= 0) 0f else (currentFrame.toFloat() / totalFrames.toFloat()).coerceIn(0f, 1f)
}

interface GifGeneratorAdapter {
    val adapterId: String
    fun isReady(): Boolean
    suspend fun generateGif(
        spec: MotionProjectSpec,
        outputFile: File,
        onProgress: (MediaRenderProgress) -> Unit,
    ): GeneratedMediaRecord
}

interface VideoGeneratorAdapter {
    val adapterId: String
    fun isReady(): Boolean
    suspend fun generateVideo(
        spec: MotionProjectSpec,
        outputFile: File,
        onProgress: (MediaRenderProgress) -> Unit,
    ): GeneratedMediaRecord
}

data class StoryboardSuggestion(
    val title: String,
    val style: MotionVisualStyle,
    val scenes: List<StoryboardScene>,
    val usedAiDirector: Boolean,
)

interface StoryboardDirectorAdapter {
    val adapterId: String
    suspend fun createStoryboard(
        prompt: String,
        preferOnlineAi: Boolean,
    ): StoryboardSuggestion
}

interface ProviderAvailabilityMonitor {
    val providerStatuses: StateFlow<List<ProviderStatus>>
    fun updateStatus(
        capability: ProviderCapability,
        status: ProviderStatus,
    )
    fun refreshEnvironmentReadiness()
}

class AiProviderRouter(
    private val conversationalAdapter: ConversationalIntelligenceAdapter,
    private val reasoningAdapter: AdvancedReasoningAdapter,
    val availabilityMonitor: ProviderAvailabilityMonitor,
    val liveAudioAdapter: LiveAudioAdapter,
    val speechSynthesisAdapter: SpeechSynthesisAdapter,
    val visionAdapter: VisionAdapter,
    val internetResearchAdapter: InternetResearchAdapter,
    val imageGenerationAdapter: ImageGenerationAdapter,
    val gifGeneratorAdapter: GifGeneratorAdapter? = null,
    val videoGeneratorAdapter: VideoGeneratorAdapter? = null,
    val storyboardDirectorAdapter: StoryboardDirectorAdapter? = null,
    val edgeFunctionExecutor: EdgeFunctionExecutor? = null,
) {
    fun streamResponse(request: ConversationRequest): Flow<AiStreamEvent> {
        return when (request.preferences.reasoningMode) {
            ReasoningMode.DEEP_REASONING -> reasoningAdapter.streamDeepReasoning(
                request = request,
                selectionMode = request.preferences.providerSelectionMode,
            )
            ReasoningMode.BALANCED, ReasoningMode.CONCISE -> conversationalAdapter.streamDialogue(
                request = request,
                selectionMode = request.preferences.providerSelectionMode,
            )
        }
    }
}
