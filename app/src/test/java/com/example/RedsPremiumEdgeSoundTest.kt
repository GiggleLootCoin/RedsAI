package com.example

import android.content.Context
import android.os.Looper
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.audio.RedsSoundEngine
import com.example.core.device.DeviceCapabilityDetector
import com.example.core.network.ConnectivityMonitor
import com.example.data.ai.DefaultProviderAvailabilityMonitor
import com.example.data.ai.HybridEdgeFunctionExecutor
import com.example.data.ai.PreparedImageGenerationAdapter
import com.example.data.ai.PreparedInternetResearchAdapter
import com.example.data.ai.PreparedLiveAudioAdapter
import com.example.data.ai.PreparedSpeechSynthesisAdapter
import com.example.data.ai.PreparedVisionAdapter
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
import com.example.domain.ai.EdgeFunctionKind
import com.example.domain.model.ProviderSelectionMode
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
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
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
class RedsPremiumEdgeSoundTest {

    @get:Rule
    val composeRule = createComposeRule()

    private class FakeConnectivity(initial: Boolean = false) : ConnectivityMonitor {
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

    private fun createRouter(connectivity: ConnectivityMonitor): AiProviderRouter {
        val monitor = DefaultProviderAvailabilityMonitor(connectivity)
        val dialogue = object : ConversationalIntelligenceAdapter {
            override val adapterId: String = "test"
            override fun streamDialogue(request: ConversationRequest, selectionMode: ProviderSelectionMode): Flow<AiStreamEvent> =
                flow { emit(AiStreamEvent.Completed("ok", adapterId, 10L, false)) }
        }
        val reasoning = object : AdvancedReasoningAdapter {
            override val adapterId: String = "test"
            override fun streamDeepReasoning(request: ConversationRequest, selectionMode: ProviderSelectionMode): Flow<AiStreamEvent> =
                flow { emit(AiStreamEvent.Completed("ok", adapterId, 10L, false)) }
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
            edgeFunctionExecutor = HybridEdgeFunctionExecutor(connectivity),
        )
    }

    @Test
    fun `edge function executor runs all modes deterministically offline`() {
        runBlocking {
            val connectivity = FakeConnectivity(initial = false)
            val executor = HybridEdgeFunctionExecutor(connectivity)

            val emptyRes = executor.execute(EdgeFunctionKind.TEXT_METRICS, "   ")
            assertTrue(emptyRes.outputText.contains("Provide or paste text"))
            assertFalse(emptyRes.usedCloudEdge)

            val sample = "Local-first architecture protects user privacy. Fast edge functions analyze ideas offline. Clear reasoning outperforms generic fluff."

            val metrics = executor.execute(EdgeFunctionKind.TEXT_METRICS, sample)
            assertFalse(metrics.usedCloudEdge)
            assertTrue(metrics.outputText.contains("Words:"))
            assertTrue(metrics.outputText.contains("Sentences:"))
            assertTrue(metrics.outputText.contains("Lexical Variety:"))

            val brief = executor.execute(EdgeFunctionKind.EXECUTIVE_BRIEF, sample)
            assertTrue(brief.outputText.contains("Local-first architecture protects user privacy"))

            val critique = executor.execute(EdgeFunctionKind.CRITIQUE_LOGIC, sample)
            assertTrue(critique.outputText.contains("Offline Edge Critique"))
            assertNotNull(critique.suggestedMemoryContent)

            val distilled = executor.execute(EdgeFunctionKind.DISTILL_MEMORY, sample)
            assertTrue(distilled.outputText.contains("Memory Candidate:"))
        }
    }

    @Test
    fun `sound engine and datastore sound haptics preferences work safely`() {
        runBlocking {
            val context = ApplicationProvider.getApplicationContext<Context>()
            val prefsFile = File(context.filesDir, "sound_prefs_${UUID.randomUUID()}.preferences_pb")
            val dataStore = PreferenceDataStoreFactory.create(produceFile = { prefsFile })
            val prefsRepo = UserPreferencesRepository(dataStore)

            val initial = prefsRepo.preferencesFlow.first()
            assertTrue(initial.soundEffectsEnabled)
            assertTrue(initial.hapticsEnabled)

            prefsRepo.setSoundEffectsEnabled(false)
            prefsRepo.setHapticsEnabled(false)
            val updated = prefsRepo.preferencesFlow.first()
            assertFalse(updated.soundEffectsEnabled)
            assertFalse(updated.hapticsEnabled)

            // Verify studio PCM synthesis methods execute cleanly without crashing in headless test runtime
            RedsSoundEngine.soundEnabled = true
            RedsSoundEngine.playTap()
            RedsSoundEngine.playEdgeOpen()
            RedsSoundEngine.playSend()
            RedsSoundEngine.playComplete()
            RedsSoundEngine.playBootChime()
            RedsSoundEngine.playError()
            RedsSoundEngine.soundEnabled = false
            RedsSoundEngine.playTap()
            RedsSoundEngine.soundEnabled = true

            prefsFile.delete()
        }
    }

    @Test
    fun `edge dock runs compute function saves memory and settings displays sound controls`() {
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
        val prefsFile = File(context.filesDir, "edge_ui_${UUID.randomUUID()}.preferences_pb")
        val dataStore = PreferenceDataStoreFactory.create(produceFile = { prefsFile })
        val prefsRepo = UserPreferencesRepository(dataStore)
        val connectivity = FakeConnectivity(initial = false)

        val vm = RedsAiViewModel(
            localRepository = repo,
            preferencesRepository = prefsRepo,
            aiRouter = createRouter(connectivity),
            connectivityMonitor = connectivity,
            capabilityDetector = DeviceCapabilityDetector(context, connectivity),
            authAdapter = FakeAuth(),
            cloudSyncAdapter = FakeSync(),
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

        // Open Edge Functions Dock via persistent right-edge handle
        composeRule.onNodeWithTag("edge_dock_handle").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("edge_dock_panel").assertIsDisplayed()

        // Type input text & run Edge Text Telemetry
        composeRule.onNodeWithTag("edge_input_field")
            .performScrollTo()
            .performTextInput("Obsidian glass typography and low latency edge functions.")
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("edge_fn_text_metrics")
            .performScrollTo()
            .performClick()

        runBlocking {
            repeat(30) {
                shadowOf(Looper.getMainLooper()).idle()
                if (vm.edgeState.value.lastResult != null && !vm.edgeState.value.isRunning) return@runBlocking
                delay(20)
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("edge_result_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("edge_save_memory_button").performScrollTo().performClick()

        runBlocking {
            repeat(20) {
                shadowOf(Looper.getMainLooper()).idle()
                if (repo.getAllMemoriesOnce().isNotEmpty()) return@runBlocking
                delay(20)
            }
        }
        assertEquals(1, runBlocking { repo.getAllMemoriesOnce().size })

        // Dismiss sheet by pressing New Dialogue shortcut so we inspect Settings cleanly
        composeRule.onNodeWithText("New Dialogue").performScrollTo().performClick()
        composeRule.waitForIdle()

        // Navigate to Settings and verify Experience & Sound controls
        composeRule.onNodeWithTag("nav_settings").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_list").performScrollToNode(hasTestTag("test_sound_chime_button"))
        composeRule.onNodeWithTag("test_sound_chime_button").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        db.close()
        prefsFile.delete()
    }
}
