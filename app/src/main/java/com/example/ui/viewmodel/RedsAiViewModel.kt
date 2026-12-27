package com.example.ui.viewmodel

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.core.audio.RedsSoundEngine
import com.example.core.audio.VoiceIoBridge
import com.example.core.device.DeviceCapabilityDetector
import com.example.core.network.ConnectivityMonitor
import com.example.data.ai.MemoryLearningEngine
import com.example.data.local.LocalMemoryRepository
import com.example.data.local.UserPreferencesRepository
import com.example.data.sync.AuthResult
import com.example.data.sync.AuthenticatedUser
import com.example.data.sync.AuthenticationServiceAdapter
import com.example.data.sync.CloudSyncAdapter
import com.example.domain.ai.AiProviderRouter
import com.example.domain.ai.AiStreamEvent
import com.example.domain.ai.ConversationRequest
import com.example.domain.ai.EdgeFunctionKind
import com.example.domain.ai.EdgeFunctionResult
import com.example.domain.model.Conversation
import com.example.domain.model.DeviceCapability
import com.example.domain.model.LiveVoicePersona
import com.example.domain.model.MemoryCategory
import com.example.domain.model.MemoryItem
import com.example.domain.model.Message
import com.example.domain.model.MessageRole
import com.example.domain.model.ProjectRecord
import com.example.domain.model.ProviderSelectionMode
import com.example.domain.model.ProviderStatus
import com.example.domain.model.ReasoningMode
import com.example.domain.model.ResponseTone
import com.example.domain.model.SyncSummary
import com.example.domain.model.UserPreferences
import com.example.domain.model.VisualObservationRecord
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

private const val TAG = "RedsAiViewModel"

data class ChatUiState(
    val activeConversationId: String? = null,
    val streamingText: String = "",
    val isStreaming: Boolean = false,
    val activeAdapterId: String? = null,
    val lastErrorMessage: String? = null,
    val lastFailedPrompt: String? = null,
)

data class FeedbackBanner(
    val message: String,
    val isError: Boolean = false,
)

@OptIn(ExperimentalCoroutinesApi::class)
class RedsAiViewModel(
    private val localRepository: LocalMemoryRepository,
    private val preferencesRepository: UserPreferencesRepository,
    private val aiRouter: AiProviderRouter,
    private val connectivityMonitor: ConnectivityMonitor,
    private val capabilityDetector: DeviceCapabilityDetector,
    private val authAdapter: AuthenticationServiceAdapter,
    private val cloudSyncAdapter: CloudSyncAdapter,
    private val voiceIo: VoiceIoBridge? = null,
) : ViewModel() {

    private val _historySearchQuery = MutableStateFlow("")
    val historySearchQuery: StateFlow<String> = _historySearchQuery.asStateFlow()

    private val _memorySearchQuery = MutableStateFlow("")
    val memorySearchQuery: StateFlow<String> = _memorySearchQuery.asStateFlow()

    private val _chatState = MutableStateFlow(ChatUiState())
    val chatState: StateFlow<ChatUiState> = _chatState.asStateFlow()

    private val _feedback = MutableStateFlow<FeedbackBanner?>(null)
    val feedback: StateFlow<FeedbackBanner?> = _feedback.asStateFlow()

    private val _deviceCapabilities = MutableStateFlow<List<DeviceCapability>>(emptyList())
    val deviceCapabilities: StateFlow<List<DeviceCapability>> = _deviceCapabilities.asStateFlow()

    private val _isAuthLoading = MutableStateFlow(false)
    val isAuthLoading: StateFlow<Boolean> = _isAuthLoading.asStateFlow()

    private val _syncRuntimeState = MutableStateFlow(SyncRuntimeState())
    private val _edgeState = MutableStateFlow(EdgeRuntimeState())
    val edgeState: StateFlow<EdgeRuntimeState> = _edgeState.asStateFlow()

    private val learningEngine = MemoryLearningEngine(localRepository, connectivityMonitor)

    private var activeStreamJob: Job? = null

    val isOnline: StateFlow<Boolean> = connectivityMonitor.isOnline

    private val fallbackPlayingItemId = MutableStateFlow<String?>(null)
    val playingItemId: StateFlow<String?> = voiceIo?.playingItemId ?: fallbackPlayingItemId.asStateFlow()

    val preferences: StateFlow<UserPreferences> = preferencesRepository.preferencesFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UserPreferences(),
        )

    val providerStatuses: StateFlow<List<ProviderStatus>> = aiRouter.availabilityMonitor.providerStatuses

    val conversations: StateFlow<List<Conversation>> = _historySearchQuery
        .flatMapLatest { query -> localRepository.observeConversations(query) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = emptyList(),
        )

    val activeMessages: StateFlow<List<Message>> = _chatState
        .flatMapLatest { state ->
            val convId = state.activeConversationId
            if (convId == null) flowOf(emptyList())
            else localRepository.observeMessages(convId)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = emptyList(),
        )

    val memories: StateFlow<List<MemoryItem>> = _memorySearchQuery
        .flatMapLatest { query -> localRepository.observeMemories(query) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = emptyList(),
        )

    val projects: StateFlow<List<ProjectRecord>> = localRepository.observeProjects()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = emptyList(),
        )

    val visualObservations: StateFlow<List<VisualObservationRecord>> =
        localRepository.observeVisualObservations()
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = emptyList(),
            )

    val currentUser: StateFlow<AuthenticatedUser?> = authAdapter.observeAuthState()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = authAdapter.currentUser(),
        )

    val syncSummary: StateFlow<SyncSummary> = combine(
        currentUser,
        preferences,
        _syncRuntimeState,
        conversations,
    ) { user, prefs, runtime, convs ->
        val pending = convs.count { it.syncStatus.name != "SYNCED" }
        SyncSummary(
            isSignedIn = user != null,
            accountEmail = user?.email,
            accountDisplayName = user?.displayName,
            syncEnabled = prefs.cloudSyncEnabled,
            isSyncing = runtime.isSyncing,
            lastSyncAt = prefs.lastSyncTimestamp,
            pendingCount = pending,
            statusMessage = when {
                runtime.isSyncing -> "Synchronizing with cloud..."
                user == null -> "Local-only · Sign in optionally to enable cloud sync"
                !prefs.cloudSyncEnabled -> "Signed in (${user.email ?: "Account"}) · Cloud sync paused"
                runtime.lastOutcomeText != null -> runtime.lastOutcomeText
                else -> "Ready to sync with ${user.email ?: "Google Account"}"
            },
            lastError = runtime.lastError,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = SyncSummary(),
    )

    init {
        refreshSystemDiagnostics()
        viewModelScope.launch {
            // Auto-select most recent conversation on startup if one exists so reloads preserve context
            val existing = localRepository.getAllConversationsOnce()
            if (_chatState.value.activeConversationId == null && existing.isNotEmpty()) {
                _chatState.update { it.copy(activeConversationId = existing.first().id) }
            }
        }
        viewModelScope.launch {
            connectivityMonitor.isOnline.collect {
                aiRouter.availabilityMonitor.refreshEnvironmentReadiness()
                refreshSystemDiagnostics()
            }
        }
        viewModelScope.launch {
            preferencesRepository.preferencesFlow.collect { prefs ->
                RedsSoundEngine.soundEnabled = prefs.soundEffectsEnabled
            }
        }
    }

    fun refreshSystemDiagnostics() {
        aiRouter.availabilityMonitor.refreshEnvironmentReadiness()
        _deviceCapabilities.value = capabilityDetector.detectAll()
    }

    fun clearFeedback() {
        _feedback.value = null
    }

    fun updateHistorySearch(query: String) {
        _historySearchQuery.value = query
    }

    fun updateMemorySearch(query: String) {
        _memorySearchQuery.value = query
    }

    fun startNewConversation() {
        activeStreamJob?.cancel()
        voiceIo?.stopSpeaking()
        _chatState.value = ChatUiState(activeConversationId = null)
    }

    fun selectConversation(conversationId: String) {
        if (_chatState.value.activeConversationId == conversationId) return
        activeStreamJob?.cancel()
        voiceIo?.stopSpeaking()
        _chatState.value = ChatUiState(activeConversationId = conversationId)
    }

    fun stopStreaming() {
        activeStreamJob?.cancel()
        val partial = _chatState.value.streamingText
        val convId = _chatState.value.activeConversationId
        if (partial.isNotBlank() && convId != null) {
            val now = System.currentTimeMillis()
            viewModelScope.launch {
                localRepository.saveMessageAndUpdateConversation(
                    Message(
                        id = UUID.randomUUID().toString(),
                        conversationId = convId,
                        role = MessageRole.ASSISTANT,
                        content = "$partial\n\n[Generation paused by user]",
                        reasoningMode = preferences.value.reasoningMode,
                        providerAdapterId = _chatState.value.activeAdapterId,
                        createdAt = now,
                        updatedAt = now,
                    ),
                )
            }
        }
        _chatState.update { it.copy(isStreaming = false, streamingText = "") }
    }

    fun sendMessage(rawPrompt: String) {
        val prompt = rawPrompt.trim()
        if (prompt.isEmpty() || _chatState.value.isStreaming) return
        RedsSoundEngine.playSend()

        activeStreamJob?.cancel()
        activeStreamJob = viewModelScope.launch {
            val now = System.currentTimeMillis()
            val prefs = preferencesRepository.preferencesFlow.first()
            val convId = _chatState.value.activeConversationId ?: localRepository.createConversation(
                title = deriveConversationTitle(prompt),
            ).id

            _chatState.update {
                it.copy(
                    activeConversationId = convId,
                    isStreaming = true,
                    streamingText = "",
                    lastErrorMessage = null,
                    lastFailedPrompt = null,
                )
            }

            val priorMessages = localRepository.getMessagesOnce(convId)
            val userMessage = Message(
                id = UUID.randomUUID().toString(),
                conversationId = convId,
                role = MessageRole.USER,
                content = prompt,
                reasoningMode = prefs.reasoningMode,
                createdAt = now,
                updatedAt = now,
            )
            localRepository.saveMessageAndUpdateConversation(
                message = userMessage,
                derivedTitleIfDefault = deriveConversationTitle(prompt),
            )

            val allMemories = if (prefs.includeMemoryContext) {
                localRepository.getAllMemoriesOnce()
            } else {
                emptyList()
            }
            val activeProjects = if (prefs.includeMemoryContext) {
                localRepository.getAllProjectsOnce().filter { it.status == "ACTIVE" }
            } else {
                emptyList()
            }
            val recalledCrossChats = if (prefs.includeMemoryContext) {
                localRepository.recallCrossConversationContext(convId, prompt)
            } else {
                emptyList()
            }

            val request = ConversationRequest(
                userPrompt = prompt,
                history = priorMessages,
                preferences = prefs,
                relevantMemories = allMemories,
                activeProjects = activeProjects,
                recalledPastExchanges = recalledCrossChats,
                isLiveVoiceSession = false,
                userIdentityHint = currentUserIdentityHint(),
            )

            try {
                aiRouter.streamResponse(request).collect { event ->
                    when (event) {
                        is AiStreamEvent.Started -> {
                            _chatState.update { it.copy(isStreaming = true) }
                        }
                        is AiStreamEvent.Delta -> {
                            _chatState.update {
                                it.copy(
                                    streamingText = event.accumulatedText,
                                    activeAdapterId = event.adapterId,
                                )
                            }
                        }
                        is AiStreamEvent.Completed -> {
                            RedsSoundEngine.playComplete()
                            val replyTime = System.currentTimeMillis()
                            val assistantMsgId = UUID.randomUUID().toString()
                            localRepository.saveMessageAndUpdateConversation(
                                Message(
                                    id = assistantMsgId,
                                    conversationId = convId,
                                    role = MessageRole.ASSISTANT,
                                    content = event.fullText,
                                    reasoningMode = prefs.reasoningMode,
                                    providerAdapterId = event.adapterId,
                                    latencyMs = event.latencyMs,
                                    createdAt = replyTime,
                                    updatedAt = replyTime,
                                ),
                            )
                            viewModelScope.launch {
                                learningEngine.learnFromExchange(convId, prompt, event.fullText)
                            }
                            if (prefs.autoSpeakResponses && event.fullText.isNotBlank()) {
                                voiceIo?.speak(
                                    text = event.fullText,
                                    persona = prefs.liveVoicePersona,
                                    flush = true,
                                    itemId = assistantMsgId,
                                )
                            }
                            _chatState.update {
                                it.copy(
                                    isStreaming = false,
                                    streamingText = "",
                                    activeAdapterId = event.adapterId,
                                    lastErrorMessage = null,
                                    lastFailedPrompt = null,
                                )
                            }
                        }
                        is AiStreamEvent.Error -> {
                            RedsSoundEngine.playError()
                            val errTime = System.currentTimeMillis()
                            localRepository.saveMessageAndUpdateConversation(
                                Message(
                                    id = UUID.randomUUID().toString(),
                                    conversationId = convId,
                                    role = MessageRole.ASSISTANT,
                                    content = event.message,
                                    reasoningMode = prefs.reasoningMode,
                                    isError = true,
                                    createdAt = errTime,
                                    updatedAt = errTime,
                                ),
                            )
                            _chatState.update {
                                it.copy(
                                    isStreaming = false,
                                    streamingText = "",
                                    lastErrorMessage = event.message,
                                    lastFailedPrompt = prompt,
                                )
                            }
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Unexpected error streaming reply", e)
                _chatState.update {
                    it.copy(
                        isStreaming = false,
                        streamingText = "",
                        lastErrorMessage = e.localizedMessage ?: "Failed to generate reply.",
                        lastFailedPrompt = prompt,
                    )
                }
            }
        }
    }

    fun retryLastFailedPrompt() {
        val failed = _chatState.value.lastFailedPrompt ?: return
        sendMessage(failed)
    }

    fun togglePinConversation(conversation: Conversation) {
        viewModelScope.launch {
            localRepository.togglePinConversation(conversation.id, !conversation.pinned)
        }
    }

    fun renameConversation(conversationId: String, newTitle: String) {
        viewModelScope.launch {
            localRepository.renameConversation(conversationId, newTitle)
        }
    }

    fun deleteConversation(conversationId: String) {
        viewModelScope.launch {
            if (_chatState.value.activeConversationId == conversationId) {
                activeStreamJob?.cancel()
                _chatState.value = ChatUiState(activeConversationId = null)
            }
            localRepository.deleteConversation(conversationId)
            _feedback.value = FeedbackBanner("Dialogue deleted from local storage.")
        }
    }

    fun saveMemoryFromMessage(message: Message) {
        val title = message.content.lineSequence().firstOrNull { it.isNotBlank() }
            ?.take(64)
            ?.trim()
            ?: "Saved Insight"
        saveMemory(
            title = title,
            content = message.content.take(2000),
            category = MemoryCategory.FACT,
            sourceConversationId = message.conversationId,
            approvedForCloudSync = false,
            importance = 3,
        )
    }

    fun saveMemory(
        title: String,
        content: String,
        category: MemoryCategory,
        sourceConversationId: String? = null,
        approvedForCloudSync: Boolean = false,
        importance: Int = 3,
        existingId: String? = null,
    ) {
        if (title.isBlank() || content.isBlank()) return
        viewModelScope.launch {
            localRepository.saveMemory(
                title = title,
                content = content,
                category = category,
                sourceConversationId = sourceConversationId,
                approvedForCloudSync = approvedForCloudSync,
                importance = importance,
                existingId = existingId,
            )
            _feedback.value = FeedbackBanner("Memory saved locally.")
        }
    }

    fun toggleMemoryCloudApproval(memory: MemoryItem) {
        viewModelScope.launch {
            localRepository.setMemoryCloudSyncApproval(memory.id, !memory.approvedForCloudSync)
        }
    }

    fun deleteMemory(memoryId: String) {
        viewModelScope.launch {
            localRepository.deleteMemory(memoryId)
            _feedback.value = FeedbackBanner("Memory deleted.")
        }
    }

    fun saveProject(name: String, description: String, status: String, existingId: String? = null) {
        if (name.isBlank()) return
        viewModelScope.launch {
            localRepository.saveProject(name, description, status, existingId)
            _feedback.value = FeedbackBanner("Project saved locally.")
        }
    }

    fun deleteProject(projectId: String) {
        viewModelScope.launch {
            localRepository.deleteProject(projectId)
            _feedback.value = FeedbackBanner("Project deleted.")
        }
    }

    fun saveVisualObservation(title: String, notes: String, sourceLabel: String) {
        if (title.isBlank() || notes.isBlank()) return
        viewModelScope.launch {
            localRepository.saveVisualObservation(title, notes, sourceLabel)
            _feedback.value = FeedbackBanner("Visual observation logged locally.")
        }
    }

    fun deleteVisualObservation(id: String) {
        viewModelScope.launch {
            localRepository.deleteVisualObservation(id)
        }
    }

    fun setReasoningMode(mode: ReasoningMode) {
        viewModelScope.launch { preferencesRepository.setReasoningMode(mode) }
    }

    fun setResponseTone(tone: ResponseTone) {
        viewModelScope.launch { preferencesRepository.setResponseTone(tone) }
    }

    fun setAllowDisagreement(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setAllowRespectfulDisagreement(enabled) }
    }

    fun setHighlightUncertainty(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setHighlightUncertainty(enabled) }
    }

    fun setIncludeMemoryContext(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setIncludeMemoryContext(enabled) }
    }

    fun setProviderSelectionMode(mode: ProviderSelectionMode) {
        viewModelScope.launch { preferencesRepository.setProviderSelectionMode(mode) }
    }

    fun setCloudSyncEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setCloudSyncEnabled(enabled) }
    }

    fun setSyncConversations(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setSyncConversations(enabled) }
    }

    fun setSyncApprovedMemoriesOnly(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setSyncApprovedMemoriesOnly(enabled) }
    }

    fun setSyncProjects(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setSyncProjects(enabled) }
    }

    fun setSoundEffectsEnabled(enabled: Boolean) {
        RedsSoundEngine.soundEnabled = enabled
        viewModelScope.launch { preferencesRepository.setSoundEffectsEnabled(enabled) }
    }

    fun setHapticsEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setHapticsEnabled(enabled) }
    }

    fun setLiveVoicePersona(persona: LiveVoicePersona) {
        viewModelScope.launch { preferencesRepository.setLiveVoicePersona(persona) }
    }

    fun setAutoSpeakResponses(enabled: Boolean) {
        if (!enabled) voiceIo?.stopSpeaking()
        viewModelScope.launch { preferencesRepository.setAutoSpeakResponses(enabled) }
    }

    fun toggleMessageAudioPlayback(message: Message) {
        toggleTextAudioPlayback(itemId = message.id, text = message.content)
    }

    fun toggleTextAudioPlayback(itemId: String, text: String) {
        if (text.isBlank()) return
        val bridge = voiceIo ?: run {
            _feedback.value = FeedbackBanner("Audio playback unavailable on this device.", isError = true)
            return
        }
        RedsSoundEngine.playTap()
        bridge.togglePlayback(
            itemId = itemId,
            text = text,
            persona = preferences.value.liveVoicePersona,
        )
    }

    fun stopAudioPlayback() {
        voiceIo?.stopSpeaking()
    }

    fun currentUserIdentityHint(): String? {
        val user = currentUser.value ?: return null
        return listOfNotNull(user.displayName, user.email)
            .filter { it.isNotBlank() }
            .joinToString(" · ")
            .takeIf { it.isNotBlank() }
    }

    fun runEdgeFunction(kind: EdgeFunctionKind, inputText: String) {
        val executor = aiRouter.edgeFunctionExecutor ?: return
        viewModelScope.launch {
            _edgeState.update { it.copy(isRunning = true) }
            try {
                val res = executor.execute(kind, inputText)
                RedsSoundEngine.playComplete()
                _edgeState.update { it.copy(isRunning = false, lastResult = res) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                RedsSoundEngine.playError()
                _edgeState.update {
                    it.copy(
                        isRunning = false,
                        lastResult = EdgeFunctionResult(
                            kind = kind,
                            title = kind.title,
                            outputText = e.localizedMessage ?: "Edge function failed.",
                            latencyMs = 0L,
                            usedCloudEdge = false,
                        ),
                    )
                }
            }
        }
    }

    fun saveEdgeMemory(result: EdgeFunctionResult) {
        val title = result.suggestedMemoryTitle ?: result.title
        val content = result.suggestedMemoryContent ?: result.outputText
        val category = result.suggestedMemoryCategory ?: MemoryCategory.FACT
        saveMemory(
            title = title,
            content = content,
            category = category,
            approvedForCloudSync = false,
            importance = 4,
        )
    }

    fun signInWithGoogle(activityContext: Context) {
        if (_isAuthLoading.value) return
        viewModelScope.launch {
            _isAuthLoading.value = true
            when (val res = authAdapter.signInWithGoogle(activityContext)) {
                is AuthResult.Success -> {
                    _feedback.value = FeedbackBanner("Signed in as ${res.user.email ?: res.user.uid}.")
                    _syncRuntimeState.update { it.copy(lastError = null) }
                }
                is AuthResult.Cancelled -> {
                    _feedback.value = FeedbackBanner("Sign-in dismissed. Local mode remains active.")
                }
                is AuthResult.Error -> {
                    _feedback.value = FeedbackBanner(res.message, isError = true)
                    _syncRuntimeState.update { it.copy(lastError = res.message) }
                }
            }
            _isAuthLoading.value = false
        }
    }

    fun signOut(activityContext: Context) {
        viewModelScope.launch {
            preferencesRepository.setCloudSyncEnabled(false)
            authAdapter.signOut(activityContext)
            _syncRuntimeState.value = SyncRuntimeState()
            _feedback.value = FeedbackBanner("Signed out. Local-first data stays on this device.")
        }
    }

    fun synchronizeNow() {
        if (_syncRuntimeState.value.isSyncing) return
        viewModelScope.launch {
            if (!connectivityMonitor.isOnline.value) {
                val msg = "Cannot sync while offline. Local changes are safely stored on device."
                _syncRuntimeState.update { it.copy(lastError = msg) }
                _feedback.value = FeedbackBanner(msg, isError = true)
                return@launch
            }
            _syncRuntimeState.update { it.copy(isSyncing = true, lastError = null) }
            val prefs = preferencesRepository.preferencesFlow.first()
            val result = cloudSyncAdapter.synchronize(localRepository, prefs)
            result.onSuccess { outcome ->
                preferencesRepository.updateLastSyncTimestamp(outcome.syncedAt)
                val summary = "Synced: ${outcome.uploadedCount} up, ${outcome.downloadedCount} down (${outcome.conflictsResolved} resolved)"
                _syncRuntimeState.update {
                    it.copy(
                        isSyncing = false,
                        lastOutcomeText = summary,
                        lastError = null,
                    )
                }
                _feedback.value = FeedbackBanner(summary)
            }.onFailure { err ->
                val msg = err.localizedMessage ?: "Cloud synchronization failed."
                _syncRuntimeState.update { it.copy(isSyncing = false, lastError = msg) }
                _feedback.value = FeedbackBanner(msg, isError = true)
            }
        }
    }

    fun deleteCloudBackup() {
        viewModelScope.launch {
            _syncRuntimeState.update { it.copy(isSyncing = true, lastError = null) }
            val result = cloudSyncAdapter.deleteCloudData()
            result.onSuccess { count ->
                _syncRuntimeState.update {
                    it.copy(
                        isSyncing = false,
                        lastOutcomeText = "Deleted $count cloud records.",
                        lastError = null,
                    )
                }
                _feedback.value = FeedbackBanner("Deleted $count cloud backup records. Local data preserved.")
            }.onFailure { err ->
                val msg = err.localizedMessage ?: "Failed to delete cloud backup."
                _syncRuntimeState.update { it.copy(isSyncing = false, lastError = msg) }
                _feedback.value = FeedbackBanner(msg, isError = true)
            }
        }
    }

    suspend fun generateExportJson(): String = localRepository.exportAllAsJson()

    fun deleteAllLocalData() {
        viewModelScope.launch {
            activeStreamJob?.cancel()
            voiceIo?.stopSpeaking()
            _chatState.value = ChatUiState()
            localRepository.deleteAllLocalData()
            _feedback.value = FeedbackBanner("All local conversations, memories, and projects deleted.")
        }
    }

    override fun onCleared() {
        super.onCleared()
        voiceIo?.stopSpeaking()
    }

    private fun deriveConversationTitle(prompt: String): String {
        val cleaned = prompt.replace("\n", " ").trim()
        return if (cleaned.length <= 42) cleaned else cleaned.take(39).trimEnd() + "..."
    }

    private data class SyncRuntimeState(
        val isSyncing: Boolean = false,
        val lastOutcomeText: String? = null,
        val lastError: String? = null,
    )

    data class EdgeRuntimeState(
        val isRunning: Boolean = false,
        val lastResult: EdgeFunctionResult? = null,
    )

    companion object {
        fun factory(
            localRepository: LocalMemoryRepository,
            preferencesRepository: UserPreferencesRepository,
            aiRouter: AiProviderRouter,
            connectivityMonitor: ConnectivityMonitor,
            capabilityDetector: DeviceCapabilityDetector,
            authAdapter: AuthenticationServiceAdapter,
            cloudSyncAdapter: CloudSyncAdapter,
            voiceIo: VoiceIoBridge? = null,
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return RedsAiViewModel(
                    localRepository = localRepository,
                    preferencesRepository = preferencesRepository,
                    aiRouter = aiRouter,
                    connectivityMonitor = connectivityMonitor,
                    capabilityDetector = capabilityDetector,
                    authAdapter = authAdapter,
                    cloudSyncAdapter = cloudSyncAdapter,
                    voiceIo = voiceIo,
                ) as T
            }
        }
    }
}
