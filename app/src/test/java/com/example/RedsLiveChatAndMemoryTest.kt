package com.example

import android.content.Context
import android.os.Looper
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.audio.VoiceIoBridge
import com.example.core.device.DeviceCapabilityDetector
import com.example.core.network.ConnectivityMonitor
import com.example.data.ai.DefaultProviderAvailabilityMonitor
import com.example.data.ai.LiveEngineTier
import com.example.data.ai.LiveVoicePhase
import com.example.data.ai.MemoryLearningEngine
import com.example.data.ai.PreparedImageGenerationAdapter
import com.example.data.ai.PreparedInternetResearchAdapter
import com.example.data.ai.PreparedLiveAudioAdapter
import com.example.data.ai.PreparedSpeechSynthesisAdapter
import com.example.data.ai.PreparedVisionAdapter
import com.example.data.ai.RedsPersonalityPrompt
import com.example.data.local.LocalMemoryRepository
import com.example.data.local.RedsAiDatabase
import com.example.data.local.UserPreferencesRepository
import com.example.data.sync.AuthResult
import com.example.data.sync.AuthenticatedUser
import com.example.data.sync.AuthenticationServiceAdapter
import com.example.data.sync.CloudSyncAdapter
import com.example.data.sync.CloudSyncOutcome
import com.example.domain.ai.AdvancedReasoningAdapter
import com.example.domain.ai.AiProviderRouter
import com.example.domain.ai.AiStreamEvent
import com.example.domain.ai.ConversationRequest
import com.example.domain.ai.ConversationalIntelligenceAdapter
import com.example.domain.model.LiveVoicePersona
import com.example.domain.model.Message
import com.example.domain.model.MessageRole
import com.example.domain.model.ProviderSelectionMode
import com.example.domain.model.UserPreferences
import com.example.ui.RedsAiApp
import com.example.ui.theme.RedsAiTheme
import com.example.ui.viewmodel.LiveChatViewModel
import com.example.ui.viewmodel.RedsAiViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.File
import java.util.UUID

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RedsLiveChatAndMemoryTest {

    @get:Rule
    val composeRule = createComposeRule()

    private class FakeConnectivity(initial: Boolean = true) : ConnectivityMonitor {
        val state = MutableStateFlow(initial)
        override val isOnline: StateFlow<Boolean> = state
        override fun currentNetworkLabel(): String = if (state.value) "Wi-Fi" else "Offline"
    }

    private class FakeAuth : AuthenticationServiceAdapter {
        private val state = MutableStateFlow<AuthenticatedUser?>(null)
        override fun observeAuthState(): Flow<AuthenticatedUser?> = state
        override fun currentUser(): AuthenticatedUser? = null
        override suspend fun signInWithGoogle(activityContext: Context): AuthResult = AuthResult.Cancelled
        override suspend fun attemptSilentSignIn(activityContext: Context): Boolean = false
        override suspend fun signOut(activityContext: Context) {}
    }

    private class FakeSync : CloudSyncAdapter {
        override suspend fun synchronize(
            localRepository: LocalMemoryRepository,
            preferences: UserPreferences,
        ): Result<CloudSyncOutcome> = Result.failure(IllegalStateException("Offline"))

        override suspend fun deleteCloudData(): Result<Int> = Result.success(0)
    }

    private class FakeVoiceIoBridge : VoiceIoBridge {
        override val isSpeaking = MutableStateFlow(false)
        override val playingItemId = MutableStateFlow<String?>(null)
        override val isListening = MutableStateFlow(false)
        override val partialTranscript = MutableStateFlow("")
        override val listeningStatus = MutableStateFlow("")
        override val inputRmsLevel = MutableStateFlow(0f)

        val spokenTexts = mutableListOf<String>()
        val spokenItemIds = mutableListOf<String?>()
        val spokenCustomVoiceIds = mutableListOf<String>()
        var stopSpeakingCalls = 0
        var stopListeningCalls = 0
        var keepSpeakingUntilStopped = false

        override fun hasMicPermission(): Boolean = true
        override fun isSpeechRecognitionAvailable(): Boolean = false
        override fun startListening(
            onFinalSpeech: (String) -> Unit,
            onErrorOrSilence: (Int, Boolean) -> Unit,
        ) {
            isListening.value = true
        }

        override fun stopListening() {
            stopListeningCalls++
            isListening.value = false
        }

        override fun speak(
            text: String,
            persona: LiveVoicePersona,
            flush: Boolean,
            itemId: String?,
            customVoiceId: String,
            onAllFinished: (() -> Unit)?,
        ) {
            if (text.isNotBlank()) {
                spokenTexts.add(text)
                spokenItemIds.add(itemId)
                spokenCustomVoiceIds.add(customVoiceId)
            }
            isSpeaking.value = true
            playingItemId.value = itemId
            if (!keepSpeakingUntilStopped) {
                onAllFinished?.invoke()
                isSpeaking.value = false
                playingItemId.value = null
            }
        }

        override fun togglePlayback(
            itemId: String,
            text: String,
            persona: LiveVoicePersona,
            customVoiceId: String,
            onFinished: (() -> Unit)?,
        ) {
            if (playingItemId.value == itemId && isSpeaking.value) {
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
            onAllFinished()
        }

        override fun stopSpeaking() {
            stopSpeakingCalls++
            isSpeaking.value = false
            playingItemId.value = null
        }

        override fun release() {}
    }

    private fun createRouter(
        connectivity: ConnectivityMonitor,
        shouldFailStream: () -> Boolean = { false },
    ): AiProviderRouter {
        val monitor = DefaultProviderAvailabilityMonitor(connectivity)
        val dialogue = object : ConversationalIntelligenceAdapter {
            override val adapterId: String = "test-live-dialogue"
            override fun streamDialogue(
                request: ConversationRequest,
                selectionMode: ProviderSelectionMode,
            ): Flow<AiStreamEvent> = flow {
                emit(AiStreamEvent.Started)
                if (shouldFailStream()) {
                    emit(AiStreamEvent.Error("Simulated transient gateway limit", isRecoverable = true))
                    return@flow
                }
                val reply = "Hey! I remember our earlier conversation. Let's talk about ${request.userPrompt}."
                emit(AiStreamEvent.Delta(reply, adapterId))
                emit(AiStreamEvent.Completed(reply, adapterId, 30L, false))
            }
        }
        val reasoning = object : AdvancedReasoningAdapter {
            override val adapterId: String = "test-reasoning"
            override fun streamDeepReasoning(
                request: ConversationRequest,
                selectionMode: ProviderSelectionMode,
            ): Flow<AiStreamEvent> = flow {
                emit(AiStreamEvent.Started)
                val reply = "Deep live reflection on ${request.userPrompt}"
                emit(AiStreamEvent.Completed(reply, adapterId, 45L, false))
            }
        }
        return AiProviderRouter(
            conversationalAdapter = dialogue,
            reasoningAdapter = reasoning,
            availabilityMonitor = monitor,
            liveAudioAdapter = PreparedLiveAudioAdapter(),
            speechSynthesisAdapter = PreparedSpeechSynthesisAdapter(),
            visionAdapter = PreparedVisionAdapter(),
            internetResearchAdapter = PreparedInternetResearchAdapter(),
            imageGenerationAdapter = PreparedImageGenerationAdapter(),
        )
    }

    @Test
    fun `lifelong memory recalls old chats from months ago and learns user facts automatically`() {
        runBlocking {
            val context = ApplicationProvider.getApplicationContext<Context>()
            val db = Room.inMemoryDatabaseBuilder(context, RedsAiDatabase::class.java)
                .allowMainThreadQueries()
                .build()
            val repo = LocalMemoryRepository(
                db.conversationDao(),
                db.memoryDao(),
                db.projectDao(),
                db.visualObservationDao(),
                db.generatedMediaDao(),
            )
            val connectivity = FakeConnectivity(initial = false)
            val learning = MemoryLearningEngine(repo, connectivity)

            // Simulate a conversation from 180 days ago
            val sixMonthsAgo = System.currentTimeMillis() - (180L * 24L * 60L * 60L * 1000L)
            val oldConv = repo.createConversation("Cabin Solar Blueprint")
            repo.saveMessageAndUpdateConversation(
                Message(
                    id = "old-msg-1",
                    conversationId = oldConv.id,
                    role = MessageRole.USER,
                    content = "My name is Maya and I am building a cedar cabin with solar panels.",
                    createdAt = sixMonthsAgo,
                    updatedAt = sixMonthsAgo,
                ),
            )

            // Automatically learn from that message
            learning.learnFromExchange(
                conversationId = oldConv.id,
                userMessage = "My name is Maya and I am building a cedar cabin with solar panels.",
                assistantReply = "That sounds wonderful, Maya.",
            )
            // Reinforce again without creating duplicate "User Name" entries
            learning.learnFromExchange(
                conversationId = oldConv.id,
                userMessage = "Remember that I prefer silent mornings before 8am.",
                assistantReply = "Noted!",
            )

            val memories = repo.getAllMemoriesOnce()
            assertTrue(memories.any { it.title == "User Name" && it.content.contains("Maya") })
            assertTrue(memories.any { it.content.contains("silent mornings") })

            // Now start a brand new conversation 6 months later asking about the cabin
            val newConv = repo.createConversation("Morning Check-In")
            val recalled = repo.recallCrossConversationContext(newConv.id, "solar cabin power setup")
            assertTrue(recalled.any { it.conversationId == oldConv.id && it.content.contains("cedar cabin") })

            val systemPrompt = RedsPersonalityPrompt.buildSystemInstruction(
                ConversationRequest(
                    userPrompt = "How is the solar cabin plan looking?",
                    history = emptyList(),
                    preferences = UserPreferences(),
                    relevantMemories = memories,
                    activeProjects = emptyList(),
                    recalledPastExchanges = recalled,
                    isLiveVoiceSession = true,
                ),
            )
            assertTrue(systemPrompt.contains("Maya"))
            assertTrue(systemPrompt.contains("cedar cabin"))
            assertTrue(systemPrompt.contains("LIVE REAL-TIME VOICE"))

            db.close()
        }
    }

    @Test
    fun `live chat button launches resilient live voice with pause interrupt and offline failover`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, RedsAiDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val repo = LocalMemoryRepository(
            db.conversationDao(),
            db.memoryDao(),
            db.projectDao(),
            db.visualObservationDao(),
            db.generatedMediaDao(),
        )
        val prefsFile = File(context.filesDir, "live_ui_${UUID.randomUUID()}.preferences_pb")
        val dataStore = PreferenceDataStoreFactory.create(produceFile = { prefsFile })
        val prefsRepo = UserPreferencesRepository(dataStore)
        val connectivity = FakeConnectivity(initial = true)
        var simulateCloudError = false
        val router = createRouter(connectivity) { simulateCloudError }
        val voiceBridge = FakeVoiceIoBridge()

        val vm = RedsAiViewModel(
            localRepository = repo,
            preferencesRepository = prefsRepo,
            aiRouter = router,
            connectivityMonitor = connectivity,
            capabilityDetector = DeviceCapabilityDetector(context, connectivity),
            authAdapter = FakeAuth(),
            cloudSyncAdapter = FakeSync(),
        )
        val liveVm = LiveChatViewModel(
            localRepository = repo,
            preferencesRepository = prefsRepo,
            aiRouter = router,
            connectivityMonitor = connectivity,
            voiceIo = voiceBridge,
            allowDuplexHardwareSession = false, // Exercises Adaptive & Offline resilient engine cleanly in JVM
        )

        composeRule.setContent {
            RedsAiTheme {
                RedsAiApp(
                    viewModel = vm,
                    liveChatViewModel = liveVm,
                    showLoadingOnLaunch = false,
                )
            }
        }
        composeRule.waitForIdle()

        // Verify prominent "Live Chat" button exists on Dialogue screen and launches Live Chat
        composeRule.onNodeWithTag("live_chat_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("live_chat_screen").assertIsDisplayed()

        // Send a conversational turn inside Live Chat
        composeRule.onNodeWithTag("live_text_input").performTextInput("My name is Alex and remember I love jazz.")
        composeRule.onNodeWithTag("live_send_button").performClick()

        runBlocking {
            repeat(30) {
                shadowOf(Looper.getMainLooper()).idle()
                if (liveVm.liveState.value.liveTranscript.size >= 2) return@runBlocking
                delay(25)
            }
        }
        composeRule.waitForIdle()

        assertTrue(liveVm.liveState.value.liveTranscript.any { it.text.contains("I remember our earlier conversation") })
        assertTrue(voiceBridge.spokenTexts.isNotEmpty())

        // Test Pause & Resume
        composeRule.onNodeWithTag("live_pause_button").performClick()
        composeRule.waitForIdle()
        assertTrue(liveVm.liveState.value.isPaused)
        assertEquals(LiveVoicePhase.PAUSED, liveVm.liveState.value.phase)

        composeRule.onNodeWithTag("live_pause_button").performClick()
        composeRule.waitForIdle()
        assertFalse(liveVm.liveState.value.isPaused)

        // Test Interrupt button yields back immediately without error
        composeRule.onNodeWithTag("live_interrupt_button").performClick()
        composeRule.waitForIdle()
        assertTrue(voiceBridge.stopSpeakingCalls >= 1)

        // Test total resilience under simulated stream limit/error AND offline mode: NEVER fails or stops!
        simulateCloudError = true
        connectivity.state.value = false
        composeRule.onNodeWithTag("live_text_input").performTextInput("Are you still here?")
        composeRule.onNodeWithTag("live_send_button").performClick()

        runBlocking {
            repeat(30) {
                shadowOf(Looper.getMainLooper()).idle()
                if (liveVm.liveState.value.liveTranscript.size >= 4) return@runBlocking
                delay(25)
            }
        }
        composeRule.waitForIdle()

        assertEquals(LiveEngineTier.OFFLINE_COMPANION_VOICE, liveVm.liveState.value.activeTier)
        assertTrue(liveVm.liveState.value.liveTranscript.last().text.contains("offline", ignoreCase = true))

        // Switch voice persona
        composeRule.onNodeWithTag("voice_persona_charon").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Red's Live Voice").assertIsDisplayed()

        // Close Live Chat and confirm transcript synced seamlessly back to Dialogue/Room
        composeRule.onNodeWithTag("live_close_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("chat_input_field").assertIsDisplayed()

        val savedMemories = runBlocking { repo.getAllMemoriesOnce() }
        assertTrue(savedMemories.any { it.content.contains("Alex") })

        db.close()
        prefsFile.delete()
    }

    @Test
    fun `text response playback button, live replay, auto-speak, and TTS chunking work end to end`() {
        // 1. Verify long response splitting respects Android TTS max length safely at sentence boundaries
        val longText = buildString {
            repeat(60) { idx ->
                append("Sentence number $idx demonstrates clear, natural speech cadence for Red's AI audio playback. ")
            }
        }
        val chunks = com.example.core.audio.AndroidVoiceIoBridge.splitIntoSpeechChunks(longText, maxChars = 1200)
        assertTrue(chunks.size >= 4)
        assertTrue(chunks.all { it.length <= 1200 })

        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, RedsAiDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val repo = LocalMemoryRepository(
            db.conversationDao(),
            db.memoryDao(),
            db.projectDao(),
            db.visualObservationDao(),
            db.generatedMediaDao(),
        )
        val prefsFile = File(context.filesDir, "playback_ui_${UUID.randomUUID()}.preferences_pb")
        val dataStore = PreferenceDataStoreFactory.create(produceFile = { prefsFile })
        val prefsRepo = UserPreferencesRepository(dataStore)
        val connectivity = FakeConnectivity(initial = true)
        val router = createRouter(connectivity)
        val voiceBridge = FakeVoiceIoBridge().apply { keepSpeakingUntilStopped = true }

        val vm = RedsAiViewModel(
            localRepository = repo,
            preferencesRepository = prefsRepo,
            aiRouter = router,
            connectivityMonitor = connectivity,
            capabilityDetector = DeviceCapabilityDetector(context, connectivity),
            authAdapter = FakeAuth(),
            cloudSyncAdapter = FakeSync(),
            voiceIo = voiceBridge,
        )
        val liveVm = LiveChatViewModel(
            localRepository = repo,
            preferencesRepository = prefsRepo,
            aiRouter = router,
            connectivityMonitor = connectivity,
            voiceIo = voiceBridge,
            allowDuplexHardwareSession = false,
        )

        composeRule.setContent {
            RedsAiTheme {
                RedsAiApp(
                    viewModel = vm,
                    liveChatViewModel = liveVm,
                    showLoadingOnLaunch = false,
                )
            }
        }
        composeRule.waitForIdle()

        // 2. Send a text message and verify playback button starts and stops audio for the AI reply
        composeRule.onNodeWithTag("chat_input_field").performTextInput("Summarize acoustic playback cleanly")
        composeRule.onNodeWithTag("send_message_button").performClick()

        runBlocking {
            repeat(30) {
                shadowOf(Looper.getMainLooper()).idle()
                if (vm.activeMessages.value.size >= 2) return@runBlocking
                delay(25)
            }
        }
        composeRule.waitForIdle()

        val assistantMsg = vm.activeMessages.value.last { it.role == MessageRole.ASSISTANT }
        composeRule.onNodeWithTag("play_message_audio_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        assertEquals(assistantMsg.id, vm.playingItemId.value)
        assertTrue(voiceBridge.spokenTexts.any { it.contains("I remember our earlier conversation") })

        // Clicking again toggles audio playback off cleanly
        composeRule.onNodeWithTag("play_message_audio_button").performClick()
        composeRule.waitForIdle()
        assertEquals(null, vm.playingItemId.value)
        assertTrue(voiceBridge.stopSpeakingCalls >= 1)

        // 3. Toggle Auto-Read chip on composer & verify next reply speaks automatically
        composeRule.onNodeWithTag("composer_auto_speak_chip").assertIsDisplayed().performClick()
        runBlocking {
            repeat(30) {
                shadowOf(Looper.getMainLooper()).idle()
                if (vm.preferences.value.autoSpeakResponses) return@runBlocking
                delay(25)
            }
        }
        composeRule.waitForIdle()
        assertTrue(vm.preferences.value.autoSpeakResponses)

        val beforeAutoCount = voiceBridge.spokenTexts.size
        composeRule.onNodeWithTag("chat_input_field").performTextInput("Speak this automatically")
        composeRule.onNodeWithTag("send_message_button").performClick()
        runBlocking {
            repeat(30) {
                shadowOf(Looper.getMainLooper()).idle()
                if (voiceBridge.spokenTexts.size > beforeAutoCount) return@runBlocking
                delay(25)
            }
        }
        composeRule.waitForIdle()
        assertTrue(voiceBridge.spokenTexts.size > beforeAutoCount)

        // 4. Open Live Chat & verify Replay button on assistant transcript bubble
        composeRule.onNodeWithTag("live_chat_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("live_chat_screen").assertIsDisplayed()

        val beforeReplayCount = voiceBridge.spokenTexts.size
        voiceBridge.stopSpeaking()
        composeRule.waitForIdle()
        // Replay assistant message inside Live Chat transcript
        val replayNodes = composeRule.onAllNodes(androidx.compose.ui.test.hasTestTag("live_replay_audio_button"))
        replayNodes.onLast().performClick()
        shadowOf(Looper.getMainLooper()).idle()
        composeRule.waitForIdle()
        assertTrue(
            "Expected spokenTexts (${voiceBridge.spokenTexts.size}) > $beforeReplayCount; liveState=${liveVm.liveState.value}",
            voiceBridge.spokenTexts.size > beforeReplayCount,
        )

        db.close()
        prefsFile.delete()
    }

    @Test
    fun `live chat triggers dedicated OS activity window intent when launcher is provided`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val launchIntent = LiveChatActivity.createIntent(
            context = context,
            conversationId = "conv-window-123",
            userIdentityHint = "Maya",
        )
        assertEquals("conv-window-123", launchIntent.getStringExtra(LiveChatActivity.EXTRA_CONVERSATION_ID))
        assertEquals("Maya", launchIntent.getStringExtra(LiveChatActivity.EXTRA_USER_IDENTITY_HINT))
        val resolved = context.packageManager.resolveActivity(launchIntent, 0)
        assertTrue("LiveChatActivity must be declared in AndroidManifest.xml", resolved != null)

        val db = Room.inMemoryDatabaseBuilder(context, RedsAiDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val repo = LocalMemoryRepository(
            db.conversationDao(),
            db.memoryDao(),
            db.projectDao(),
            db.visualObservationDao(),
            db.generatedMediaDao(),
        )
        val prefsFile = File(context.filesDir, "window_launch_${UUID.randomUUID()}.preferences_pb")
        val dataStore = PreferenceDataStoreFactory.create(produceFile = { prefsFile })
        val prefsRepo = UserPreferencesRepository(dataStore)
        val connectivity = FakeConnectivity(initial = true)
        val router = createRouter(connectivity)

        val vm = RedsAiViewModel(
            localRepository = repo,
            preferencesRepository = prefsRepo,
            aiRouter = router,
            connectivityMonitor = connectivity,
            capabilityDetector = DeviceCapabilityDetector(context, connectivity),
            authAdapter = FakeAuth(),
            cloudSyncAdapter = FakeSync(),
        )

        var windowLaunchCalls = 0
        var launchedConvId: String? = null
        composeRule.setContent {
            RedsAiTheme {
                RedsAiApp(
                    viewModel = vm,
                    showLoadingOnLaunch = false,
                    onLaunchLiveChatWindow = { convId, _ ->
                        windowLaunchCalls++
                        launchedConvId = convId
                    },
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("live_chat_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        assertEquals(1, windowLaunchCalls)
        assertEquals(vm.chatState.value.activeConversationId, launchedConvId)

        db.close()
        prefsFile.delete()
    }

    @Test
    fun `effectiveVoiceId prefers customVoiceId and falls back to persona voiceId`() {
        val defaultPrefs = UserPreferences(liveVoicePersona = LiveVoicePersona.AOEDE, customVoiceId = "")
        assertEquals("Aoede", defaultPrefs.effectiveVoiceId)

        val customPrefs = UserPreferences(liveVoicePersona = LiveVoicePersona.AOEDE, customVoiceId = "  voice_clone_42  ")
        assertEquals("voice_clone_42", customPrefs.effectiveVoiceId)
    }

    @Test
    fun `provider availability monitor refreshes all cloud capabilities across offline and online transitions`() {
        val connectivity = FakeConnectivity(initial = true)
        val monitor = DefaultProviderAvailabilityMonitor(connectivity)

        connectivity.state.value = false
        monitor.refreshEnvironmentReadiness()
        val offlineMap = monitor.providerStatuses.value.associateBy { it.capability }
        assertEquals(com.example.domain.model.ProviderHealth.OFFLINE, offlineMap[com.example.domain.model.ProviderCapability.VISION]?.health)
        assertEquals(com.example.domain.model.ProviderHealth.OFFLINE, offlineMap[com.example.domain.model.ProviderCapability.INTERNET_RESEARCH]?.health)
        assertEquals(com.example.domain.model.ProviderHealth.OFFLINE, offlineMap[com.example.domain.model.ProviderCapability.IMAGE_GENERATION]?.health)
        assertEquals(com.example.domain.model.ProviderHealth.DEGRADED, offlineMap[com.example.domain.model.ProviderCapability.SPEECH_SYNTHESIS]?.health)
        assertEquals(com.example.domain.model.ProviderHealth.READY, offlineMap[com.example.domain.model.ProviderCapability.LIVE_AUDIO]?.health)

        connectivity.state.value = true
        monitor.refreshEnvironmentReadiness()
        val onlineMap = monitor.providerStatuses.value.associateBy { it.capability }
        assertEquals(com.example.domain.model.ProviderHealth.READY, onlineMap[com.example.domain.model.ProviderCapability.VISION]?.health)
        assertEquals(com.example.domain.model.ProviderHealth.READY, onlineMap[com.example.domain.model.ProviderCapability.INTERNET_RESEARCH]?.health)
        assertEquals(com.example.domain.model.ProviderHealth.READY, onlineMap[com.example.domain.model.ProviderCapability.IMAGE_GENERATION]?.health)
        assertEquals(com.example.domain.model.ProviderHealth.READY, onlineMap[com.example.domain.model.ProviderCapability.SPEECH_SYNTHESIS]?.health)
    }
}
