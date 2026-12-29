package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.core.audio.VoiceIoBridge
import com.example.core.network.ConnectivityMonitor
import com.example.data.ai.LiveChatUiState
import com.example.data.ai.LiveVoiceSessionEngine
import com.example.data.ai.MemoryLearningEngine
import com.example.data.local.LocalMemoryRepository
import com.example.data.local.UserPreferencesRepository
import com.example.domain.ai.AiProviderRouter
import com.example.domain.model.LiveVoicePersona
import com.example.domain.model.Message
import com.example.domain.model.UserPreferences
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

class LiveChatViewModel(
    private val localRepository: LocalMemoryRepository,
    private val preferencesRepository: UserPreferencesRepository,
    private val aiRouter: AiProviderRouter,
    private val connectivityMonitor: ConnectivityMonitor,
    private val voiceIo: VoiceIoBridge,
    allowDuplexHardwareSession: Boolean = true,
) : ViewModel() {

    private val learningEngine = MemoryLearningEngine(localRepository, connectivityMonitor)

    private val engine = LiveVoiceSessionEngine(
        localRepository = localRepository,
        aiRouter = aiRouter,
        connectivityMonitor = connectivityMonitor,
        voiceIo = voiceIo,
        learningEngine = learningEngine,
        scope = viewModelScope,
        allowDuplexHardwareSession = allowDuplexHardwareSession,
    )

    val liveState: StateFlow<LiveChatUiState> = engine.state
    val playingEntryId: StateFlow<String?> = voiceIo.playingItemId

    fun startSession(
        conversationId: String?,
        existingMessages: List<Message>,
        preferences: UserPreferences,
        userIdentityHint: String?,
    ) {
        engine.startSession(conversationId, existingMessages, preferences, userIdentityHint)
    }

    fun onMicPermissionUpdated(granted: Boolean) {
        engine.refreshPermissionStatus()
        if (granted && liveState.value.isActive && !liveState.value.isPaused) {
            engine.beginAdaptiveListeningCycle()
        }
    }

    fun pauseSession() = engine.pauseSession()

    fun resumeSession() = engine.resumeSession()

    fun interruptAssistant() = engine.interruptAssistant()

    fun triggerCheckIn() = engine.triggerNaturalCheckIn()

    fun beginListeningTurn() = engine.beginAdaptiveListeningCycle()

    fun toggleHandsFreeLoop(enabled: Boolean) = engine.toggleHandsFreeLoop(enabled)

    fun sendTurn(text: String) = engine.sendSpokenOrTypedTurn(text)

    fun toggleEntryPlayback(entry: com.example.data.ai.LiveTranscriptEntry) = engine.toggleEntryPlayback(entry)

    fun selectPersona(persona: LiveVoicePersona) {
        viewModelScope.launch { preferencesRepository.setLiveVoicePersona(persona) }
        engine.updatePersona(persona)
    }

    fun selectCustomVoiceId(voiceId: String) {
        val cleaned = voiceId.trim()
        viewModelScope.launch { preferencesRepository.setCustomVoiceId(cleaned) }
        engine.updateCustomVoiceId(cleaned)
    }

    fun endSession(): String? {
        val activeConvId = liveState.value.conversationId
        engine.endSession()
        return activeConvId
    }

    override fun onCleared() {
        super.onCleared()
        engine.endSession()
    }

    companion object {
        fun factory(
            localRepository: LocalMemoryRepository,
            preferencesRepository: UserPreferencesRepository,
            aiRouter: AiProviderRouter,
            connectivityMonitor: ConnectivityMonitor,
            voiceIo: VoiceIoBridge,
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return LiveChatViewModel(
                    localRepository = localRepository,
                    preferencesRepository = preferencesRepository,
                    aiRouter = aiRouter,
                    connectivityMonitor = connectivityMonitor,
                    voiceIo = voiceIo,
                ) as T
            }
        }
    }
}
