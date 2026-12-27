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
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.device.DeviceCapabilityDetector
import com.example.core.network.ConnectivityMonitor
import com.example.data.ai.DefaultProviderAvailabilityMonitor
import com.example.data.ai.PreparedImageGenerationAdapter
import com.example.data.ai.PreparedInternetResearchAdapter
import com.example.data.ai.PreparedLiveAudioAdapter
import com.example.data.ai.PreparedSpeechSynthesisAdapter
import com.example.data.ai.PreparedVisionAdapter
import com.example.data.local.LocalMemoryRepository
import com.example.data.local.RedsAiDatabase
import com.example.data.local.UserPreferencesRepository
import com.example.data.media.HybridStoryboardDirectorAdapter
import com.example.data.media.OnDeviceGifGeneratorAdapter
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
import com.example.domain.ai.MediaRenderProgress
import com.example.domain.ai.VideoGeneratorAdapter
import com.example.domain.model.GeneratedMediaRecord
import com.example.domain.model.MediaOutputFormat
import com.example.domain.model.MotionProjectSpec
import com.example.domain.model.MotionVisualStyle
import com.example.domain.model.ProviderSelectionMode
import com.example.domain.model.SceneMotionPattern
import com.example.domain.model.SceneTransition
import com.example.domain.model.StoryboardScene
import com.example.domain.model.StudioAspectRatio
import com.example.domain.model.StudioInputMode
import com.example.domain.model.StudioQualityPreset
import com.example.domain.model.UserPreferences
import com.example.ui.RedsAiApp
import com.example.ui.theme.RedsAiTheme
import com.example.ui.viewmodel.RedsAiViewModel
import com.example.ui.viewmodel.StudioViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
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
class RedsStudioAndLoadingTest {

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
        override suspend fun synchronize(localRepository: LocalMemoryRepository, preferences: UserPreferences): Result<CloudSyncOutcome> =
            Result.failure(IllegalStateException("Offline"))
        override suspend fun deleteCloudData(): Result<Int> = Result.success(0)
    }

    private fun createRouter(context: Context, connectivity: ConnectivityMonitor): AiProviderRouter {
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
        val fakeVideoAdapter = object : VideoGeneratorAdapter {
            override val adapterId: String = "test-video-mp4"
            override fun isReady(): Boolean = true
            override suspend fun generateVideo(
                spec: MotionProjectSpec,
                outputFile: File,
                onProgress: (MediaRenderProgress) -> Unit,
            ): GeneratedMediaRecord {
                outputFile.parentFile?.mkdirs()
                outputFile.writeBytes(byteArrayOf(0x00, 0x00, 0x00, 0x18, 0x66, 0x74, 0x79, 0x70)) // ftyp MP4 header stub for JVM unit check
                onProgress(MediaRenderProgress(10, 10, "Done"))
                val (w, h) = spec.qualityPreset.resolveDimensions(spec.aspectRatio, MediaOutputFormat.MP4_VIDEO)
                return GeneratedMediaRecord(
                    id = UUID.randomUUID().toString(),
                    title = spec.title,
                    format = MediaOutputFormat.MP4_VIDEO,
                    filePath = outputFile.absolutePath,
                    width = w,
                    height = h,
                    fps = spec.fps,
                    durationMs = spec.totalDurationMs,
                    frameCount = 24,
                    fileSizeBytes = outputFile.length(),
                    promptOrNotes = spec.prompt,
                    createdAt = System.currentTimeMillis(),
                )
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
            gifGeneratorAdapter = OnDeviceGifGeneratorAdapter(context),
            videoGeneratorAdapter = fakeVideoAdapter,
            storyboardDirectorAdapter = HybridStoryboardDirectorAdapter(connectivity),
        )
    }

    @Test
    fun `unrestricted animated GIF89a encoder creates valid looping GIF and persists in gallery`() {
        runBlocking {
            val context = ApplicationProvider.getApplicationContext<Context>()
            val dbName = "studio_gif_${UUID.randomUUID()}.db"
            context.deleteDatabase(dbName)
            val db = Room.databaseBuilder(context, RedsAiDatabase::class.java, dbName)
                .allowMainThreadQueries()
                .build()
            val repo = LocalMemoryRepository(
                db.conversationDao(),
                db.memoryDao(),
                db.projectDao(),
                db.visualObservationDao(),
                db.generatedMediaDao(),
            )
            val gifAdapter = OnDeviceGifGeneratorAdapter(context)
            val outFile = File(context.cacheDir, "test_unrestricted_${UUID.randomUUID()}.gif")

            val spec = MotionProjectSpec(
                title = "Unrestricted Loop",
                prompt = "No limits",
                format = MediaOutputFormat.GIF,
                inputMode = StudioInputMode.PROMPT_STORYBOARD,
                aspectRatio = StudioAspectRatio.SQUARE_1_1,
                qualityPreset = StudioQualityPreset.SD_480,
                fps = 8,
                gifLoopInfinite = true,
                visualStyle = MotionVisualStyle.CRIMSON_NOIR,
                transition = SceneTransition.CROSSFADE,
                scenes = listOf(
                    StoryboardScene(headline = "Red's AI", subcaption = "Zero Limits", durationMs = 500L, motionPattern = SceneMotionPattern.ORBIT_PULSE),
                    StoryboardScene(headline = "Free Motion", subcaption = "No Watermarks", durationMs = 500L, motionPattern = SceneMotionPattern.WAVE_HORIZON),
                ),
            )

            var progressSteps = 0
            val record = gifAdapter.generateGif(spec, outFile) {
                progressSteps++
            }
            assertTrue(outFile.exists())
            assertTrue(outFile.length() > 500L)
            assertTrue(progressSteps >= 2)
            assertEquals(MediaOutputFormat.GIF, record.format)

            // Verify GIF89a magic bytes + trailer byte
            val bytes = outFile.readBytes()
            val header = String(bytes.copyOfRange(0, 6), Charsets.US_ASCII)
            assertEquals("GIF89a", header)
            assertEquals(0x3B.toByte(), bytes.last())

            // Persist & reload in Room gallery
            repo.saveGeneratedMedia(record)
            db.close()

            val dbReloaded = Room.databaseBuilder(context, RedsAiDatabase::class.java, dbName)
                .allowMainThreadQueries()
                .build()
            val repoReloaded = LocalMemoryRepository(
                dbReloaded.conversationDao(),
                dbReloaded.memoryDao(),
                dbReloaded.projectDao(),
                dbReloaded.visualObservationDao(),
                dbReloaded.generatedMediaDao(),
            )
            val saved = repoReloaded.observeGeneratedMedia().first()
            assertEquals(1, saved.size)
            assertEquals("Unrestricted Loop", saved.first().title)

            dbReloaded.close()
            outFile.delete()
            context.deleteDatabase(dbName)
        }
    }

    @Test
    fun `loading screen animates logo and enters main studio with unlocked GIF and Video modes`() {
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
        val prefsFile = File(context.filesDir, "studio_ui_${UUID.randomUUID()}.preferences_pb")
        val dataStore = PreferenceDataStoreFactory.create(produceFile = { prefsFile })
        val prefsRepo = UserPreferencesRepository(dataStore)
        val connectivity = FakeConnectivity(initial = false) // Test offline unrestricted flow!
        val router = createRouter(context, connectivity)

        val vm = RedsAiViewModel(
            localRepository = repo,
            preferencesRepository = prefsRepo,
            aiRouter = router,
            connectivityMonitor = connectivity,
            capabilityDetector = DeviceCapabilityDetector(context, connectivity),
            authAdapter = FakeAuth(),
            cloudSyncAdapter = FakeSync(),
        )
        val studioVm = StudioViewModel(
            localRepository = repo,
            aiRouter = router,
            connectivityMonitor = connectivity,
        )

        composeRule.setContent {
            RedsAiTheme {
                RedsAiApp(
                    viewModel = vm,
                    studioViewModel = studioVm,
                    showLoadingOnLaunch = true,
                )
            }
        }
        composeRule.waitForIdle()

        // Verify Ultra-HD animated loading page & animated logo appear on launch
        composeRule.onNodeWithTag("reds_loading_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("loading_animated_logo").assertIsDisplayed()
        composeRule.onNodeWithTag("loading_screen_skip_button").performClick()
        composeRule.waitForIdle()

        // Navigate into Motion Studio
        composeRule.onNodeWithTag("nav_studio").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("studio_scroll_list").performScrollToNode(hasTestTag("studio_format_gif"))
        composeRule.onNodeWithTag("studio_format_gif").assertIsDisplayed()
        composeRule.onNodeWithTag("studio_format_mp4_video").assertIsDisplayed()

        // Switch to MP4 Video & verify offline storyboard + unlimited scenes work
        composeRule.onNodeWithTag("studio_format_mp4_video").performClick()
        composeRule.onNodeWithTag("studio_scroll_list").performScrollToNode(hasTestTag("studio_local_storyboard_button"))
        composeRule.onNodeWithTag("studio_local_storyboard_button").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("studio_scroll_list").performScrollToNode(hasTestTag("studio_add_scene_button"))
        composeRule.onNodeWithTag("studio_add_scene_button").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("studio_scroll_list").performScrollToNode(hasTestTag("studio_generate_button"))
        composeRule.onNodeWithTag("studio_generate_button").performClick()

        runBlocking {
            repeat(30) {
                shadowOf(Looper.getMainLooper()).idle()
                if (studioVm.galleryRecords.value.isNotEmpty()) return@runBlocking
                delay(25)
            }
        }
        composeRule.waitForIdle()

        assertTrue(studioVm.galleryRecords.value.isNotEmpty())
        assertEquals(MediaOutputFormat.MP4_VIDEO, studioVm.galleryRecords.value.first().format)

        // Verify 1080p aspect dimensions are 16px-aligned
        val (w1080, h1080) = StudioQualityPreset.FULL_HD_1080.resolveDimensions(
            StudioAspectRatio.LANDSCAPE_16_9,
            MediaOutputFormat.MP4_VIDEO,
        )
        assertEquals(0, w1080 % 16)
        assertEquals(0, h1080 % 16)
        assertTrue(w1080 >= 1920)

        db.close()
        prefsFile.delete()
    }
}
