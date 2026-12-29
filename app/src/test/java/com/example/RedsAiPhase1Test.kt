package com.example

import android.content.Context
import android.os.Looper
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import org.robolectric.Shadows.shadowOf
import com.example.core.device.DeviceCapabilityDetector
import com.example.core.network.ConnectivityMonitor
import com.example.data.ai.DefaultProviderAvailabilityMonitor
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
import com.example.domain.model.MemoryCategory
import com.example.domain.model.Message
import com.example.domain.model.MessageRole
import com.example.domain.model.ProviderSelectionMode
import com.example.domain.model.ReasoningMode
import com.example.domain.model.ResponseTone
import com.example.domain.model.UserPreferences
import com.example.ui.RedsAiApp
import com.example.ui.theme.RedsAiTheme
import com.example.ui.viewmodel.RedsAiViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.util.UUID

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RedsAiPhase1Test {

    @get:Rule
    val composeRule = createComposeRule()

    private class FakeConnectivityMonitor(initialOnline: Boolean = true) : ConnectivityMonitor {
        val mutableOnline = MutableStateFlow(initialOnline)
        override val isOnline: StateFlow<Boolean> = mutableOnline
        override fun currentNetworkLabel(): String = if (mutableOnline.value) "Wi-Fi Connected" else "Offline"
    }

    private class FakeAuthAdapter : AuthenticationServiceAdapter {
        private val state = MutableStateFlow<AuthenticatedUser?>(null)
        override fun observeAuthState(): Flow<AuthenticatedUser?> = state
        override fun currentUser(): AuthenticatedUser? = state.value
        override suspend fun signInWithGoogle(activityContext: Context): AuthResult = AuthResult.Cancelled
        override suspend fun attemptSilentSignIn(activityContext: Context): Boolean = false
        override suspend fun signOut(activityContext: Context) {
            state.value = null
        }
    }

    private class FakeCloudSyncAdapter : CloudSyncAdapter {
        override suspend fun synchronize(
            localRepository: LocalMemoryRepository,
            preferences: UserPreferences,
        ): Result<CloudSyncOutcome> = Result.failure(IllegalStateException("Not signed in"))

        override suspend fun deleteCloudData(): Result<Int> = Result.success(0)
    }

    private fun buildTestRouter(
        connectivity: FakeConnectivityMonitor,
        shouldFail: () -> Boolean = { false },
    ): AiProviderRouter {
        val monitor = DefaultProviderAvailabilityMonitor(connectivity)
        val dialogueAdapter = object : ConversationalIntelligenceAdapter {
            override val adapterId: String = "test-dialogue"
            override fun streamDialogue(
                request: ConversationRequest,
                selectionMode: ProviderSelectionMode,
            ): Flow<AiStreamEvent> = flow {
                emit(AiStreamEvent.Started)
                if (!connectivity.isOnline.value) {
                    emit(AiStreamEvent.Error("Offline mode active", isRecoverable = true, isOffline = true))
                    return@flow
                }
                if (shouldFail()) {
                    emit(AiStreamEvent.Error("Transient gateway error", isRecoverable = true))
                    return@flow
                }
                val reply = "Red's AI reflection on: ${request.userPrompt}"
                emit(AiStreamEvent.Delta(reply.take(12), adapterId))
                emit(AiStreamEvent.Completed(reply, adapterId, latencyMs = 42L, usedFallback = false))
            }
        }
        val reasoningAdapter = object : AdvancedReasoningAdapter {
            override val adapterId: String = "test-reasoning"
            override fun streamDeepReasoning(
                request: ConversationRequest,
                selectionMode: ProviderSelectionMode,
            ): Flow<AiStreamEvent> = flow {
                emit(AiStreamEvent.Started)
                val reply = "Deep structured analysis: ${request.userPrompt}"
                emit(AiStreamEvent.Delta(reply, adapterId))
                emit(AiStreamEvent.Completed(reply, adapterId, latencyMs = 85L, usedFallback = false))
            }
        }
        return AiProviderRouter(
            conversationalAdapter = dialogueAdapter,
            reasoningAdapter = reasoningAdapter,
            availabilityMonitor = monitor,
            liveAudioAdapter = PreparedLiveAudioAdapter(),
            speechSynthesisAdapter = PreparedSpeechSynthesisAdapter(),
            visionAdapter = PreparedVisionAdapter(),
            internetResearchAdapter = PreparedInternetResearchAdapter(),
            imageGenerationAdapter = PreparedImageGenerationAdapter(),
        )
    }

    private fun createLocalRepo(db: RedsAiDatabase) = LocalMemoryRepository(
        conversationDao = db.conversationDao(),
        memoryDao = db.memoryDao(),
        projectDao = db.projectDao(),
        visualObservationDao = db.visualObservationDao(),
    )

    @Test
    fun `conversations memories and projects persist across database close and reopen`() {
        runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "reload_test_${UUID.randomUUID()}.db"
        context.deleteDatabase(dbName)

        // Session 1: Create conversation, messages, memory, project, visual observation
        val db1 = Room.databaseBuilder(context, RedsAiDatabase::class.java, dbName)
            .allowMainThreadQueries()
            .build()
        val repo1 = createLocalRepo(db1)

        val conv = repo1.createConversation("Architecture Debate")
        val now = System.currentTimeMillis()
        repo1.saveMessageAndUpdateConversation(
            Message(
                id = "m1",
                conversationId = conv.id,
                role = MessageRole.USER,
                content = "Should we prioritize Room or remote-only state?",
                createdAt = now,
                updatedAt = now,
            ),
        )
        repo1.saveMessageAndUpdateConversation(
            Message(
                id = "m2",
                conversationId = conv.id,
                role = MessageRole.ASSISTANT,
                content = "Local-first with Room ensures zero offline lockouts.",
                createdAt = now + 10,
                updatedAt = now + 10,
            ),
        )
        repo1.saveMemory(
            title = "Architectural Principle",
            content = "Always keep user data accessible offline.",
            category = MemoryCategory.PRINCIPLE,
            approvedForCloudSync = true,
        )
        repo1.saveProject("Red's AI Phase 1", "Core local-first foundation")
        repo1.saveVisualObservation("Graphite Palette", "Dark obsidian surface contrast check")
        db1.close()

        // Session 2: Simulate closing and reopening the application
        val db2 = Room.databaseBuilder(context, RedsAiDatabase::class.java, dbName)
            .allowMainThreadQueries()
            .build()
        val repo2 = createLocalRepo(db2)

        val loadedConvs = repo2.getAllConversationsOnce()
        assertEquals(1, loadedConvs.size)
        assertEquals("Architecture Debate", loadedConvs.first().title)

        val loadedMsgs = repo2.getMessagesOnce(conv.id)
        assertEquals(2, loadedMsgs.size)
        assertEquals("Local-first with Room ensures zero offline lockouts.", loadedMsgs[1].content)

        val searchMatches = repo2.observeConversations("Room").first()
        assertEquals(1, searchMatches.size)

        val memories = repo2.getAllMemoriesOnce()
        assertEquals(1, memories.size)
        assertTrue(memories.first().approvedForCloudSync)

        val projects = repo2.getAllProjectsOnce()
        assertEquals(1, projects.size)
        assertEquals("Red's AI Phase 1", projects.first().name)

        val exportedJson = JSONObject(repo2.exportAllAsJson())
        assertEquals("Red's AI", exportedJson.getString("app"))
        assertEquals(1, exportedJson.getJSONArray("conversations").length())
        assertEquals(2, exportedJson.getJSONArray("messages").length())

        db2.close()
        context.deleteDatabase(dbName)
        }
    }

    @Test
    fun `personality prompt preserves independent Red identity and preferences`() {
        val prefs = UserPreferences(
            reasoningMode = ReasoningMode.DEEP_REASONING,
            responseTone = ResponseTone.ANALYTICAL,
            allowRespectfulDisagreement = true,
            highlightUncertainty = true,
            includeMemoryContext = true,
        )
        val instruction = RedsPersonalityPrompt.buildSystemInstruction(
            ConversationRequest(
                userPrompt = "Evaluate this plan",
                history = emptyList(),
                preferences = prefs,
                relevantMemories = emptyList(),
                activeProjects = emptyList(),
            ),
        )
        assertTrue(instruction.contains("Red's AI"))
        assertTrue(instruction.contains("Respectful disagreement"))
        assertTrue(instruction.contains("Recognition of uncertainty"))
        assertTrue(instruction.contains("Deep Reasoning"))
    }

    @Test
    fun `viewmodel handles dialogue streaming offline fallback and error retry`() {
        runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, RedsAiDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val repo = createLocalRepo(db)
        val prefsFile = File(context.filesDir, "prefs_test_${UUID.randomUUID()}.preferences_pb")
        val dataStore = PreferenceDataStoreFactory.create(produceFile = { prefsFile })
        val prefsRepo = UserPreferencesRepository(dataStore)
        val connectivity = FakeConnectivityMonitor(initialOnline = true)
        var failNext = false

        val vm = RedsAiViewModel(
            localRepository = repo,
            preferencesRepository = prefsRepo,
            aiRouter = buildTestRouter(connectivity) { failNext },
            connectivityMonitor = connectivity,
            capabilityDetector = DeviceCapabilityDetector(context, connectivity),
            authAdapter = FakeAuthAdapter(),
            cloudSyncAdapter = FakeCloudSyncAdapter(),
        )

        fun pumpMainAndWait(condition: suspend () -> Boolean) {
            runBlocking {
                repeat(40) {
                    shadowOf(Looper.getMainLooper()).idle()
                    if (condition()) return@runBlocking
                    delay(25)
                }
            }
        }

        // 1. Send normal message
        vm.sendMessage("How should I structure local memory?")
        pumpMainAndWait {
            val id = vm.chatState.value.activeConversationId
            id != null && !vm.chatState.value.isStreaming && repo.getMessagesOnce(id).size >= 2
        }
        val convId = vm.chatState.value.activeConversationId!!
        var msgs = repo.getMessagesOnce(convId)
        assertEquals(2, msgs.size)
        assertTrue(msgs[1].content.contains("Red's AI reflection"))
        assertFalse(msgs[1].isError)

        // 2. Simulate offline behavior
        connectivity.mutableOnline.value = false
        pumpMainAndWait { false }
        vm.sendMessage("Can you reach cloud now?")
        pumpMainAndWait {
            !vm.chatState.value.isStreaming && repo.getMessagesOnce(convId).size >= 4
        }
        msgs = repo.getMessagesOnce(convId)
        assertEquals(4, msgs.size)
        assertTrue(msgs[3].isError)
        assertTrue(msgs[3].content.contains("Offline"))

        // 3. Recover online and test transient failure + retry
        connectivity.mutableOnline.value = true
        failNext = true
        vm.sendMessage("Retryable question")
        pumpMainAndWait {
            !vm.chatState.value.isStreaming && vm.chatState.value.lastFailedPrompt == "Retryable question"
        }
        assertEquals("Retryable question", vm.chatState.value.lastFailedPrompt)

        failNext = false
        vm.retryLastFailedPrompt()
        pumpMainAndWait {
            !vm.chatState.value.isStreaming && repo.getMessagesOnce(convId).size >= 8
        }
        msgs = repo.getMessagesOnce(convId)
        assertTrue(msgs.last().content.contains("Red's AI reflection on: Retryable question"))
        assertFalse(msgs.last().isError)

        db.close()
        prefsFile.delete()
        }
    }

    @Test
    fun `compose navigation works across dialogue history memory and system screens`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, RedsAiDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val repo = createLocalRepo(db)
        val prefsFile = File(context.filesDir, "ui_prefs_${UUID.randomUUID()}.preferences_pb")
        val dataStore = PreferenceDataStoreFactory.create(produceFile = { prefsFile })
        val prefsRepo = UserPreferencesRepository(dataStore)
        val connectivity = FakeConnectivityMonitor(initialOnline = true)

        val vm = RedsAiViewModel(
            localRepository = repo,
            preferencesRepository = prefsRepo,
            aiRouter = buildTestRouter(connectivity),
            connectivityMonitor = connectivity,
            capabilityDetector = DeviceCapabilityDetector(context, connectivity),
            authAdapter = FakeAuthAdapter(),
            cloudSyncAdapter = FakeCloudSyncAdapter(),
        )

        composeRule.setContent {
            RedsAiTheme {
                RedsAiApp(
                    viewModel = vm,
                    showLoadingOnLaunch = false,
                )
            }
        }
        composeRule.waitForIdle()

        // Verify Dialogue landing screen
        composeRule.onNodeWithTag("chat_input_field").assertIsDisplayed()

        // Navigate to History
        composeRule.onNodeWithTag("nav_history").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("history_search_input").assertIsDisplayed()

        // Navigate to Memory and add a memory
        composeRule.onNodeWithTag("nav_memory").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("memory_add_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("dialog_memory_title").performTextInput("Critical Thinking")
        composeRule.onNodeWithTag("dialog_memory_content").performTextInput("Surface edge cases early.")
        composeRule.onNodeWithTag("dialog_memory_save").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Critical Thinking").assertIsDisplayed()

        // Navigate to System Settings and scroll to controls
        composeRule.onNodeWithTag("nav_settings").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_list").performScrollToNode(hasTestTag("google_sign_in_button"))
        composeRule.onNodeWithTag("google_sign_in_button").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_list").performScrollToNode(hasTestTag("export_data_button"))
        composeRule.onNodeWithTag("export_data_button").assertIsDisplayed()

        db.close()
        prefsFile.delete()
    }

    @Test
    @Config(qualifiers = "w960dp-h600dp")
    fun `expanded tablet layout renders navigation rail and recent dialogues sidebar`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, RedsAiDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val repo = createLocalRepo(db)
        val prefsFile = File(context.filesDir, "tablet_prefs_${UUID.randomUUID()}.preferences_pb")
        val dataStore = PreferenceDataStoreFactory.create(produceFile = { prefsFile })
        val prefsRepo = UserPreferencesRepository(dataStore)
        val connectivity = FakeConnectivityMonitor(initialOnline = true)

        val vm = RedsAiViewModel(
            localRepository = repo,
            preferencesRepository = prefsRepo,
            aiRouter = buildTestRouter(connectivity),
            connectivityMonitor = connectivity,
            capabilityDetector = DeviceCapabilityDetector(context, connectivity),
            authAdapter = FakeAuthAdapter(),
            cloudSyncAdapter = FakeCloudSyncAdapter(),
        )

        composeRule.setContent {
            RedsAiTheme {
                RedsAiApp(
                    viewModel = vm,
                    showLoadingOnLaunch = false,
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("rail_nav_dialogue").assertIsDisplayed()
        composeRule.onNodeWithTag("rail_nav_history").assertIsDisplayed()
        composeRule.onNodeWithText("Recent Dialogues").assertIsDisplayed()

        db.close()
        prefsFile.delete()
    }
}
