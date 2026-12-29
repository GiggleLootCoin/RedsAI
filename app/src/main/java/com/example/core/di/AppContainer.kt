package com.example.core.di

import android.content.Context
import com.example.core.audio.AndroidVoiceIoBridge
import com.example.core.audio.GeminiNeuralTtsEngine
import com.example.core.audio.SmartMicrophoneManager
import com.example.core.audio.VoiceIoBridge
import com.example.core.device.DeviceCapabilityDetector
import com.example.core.network.AndroidConnectivityMonitor
import com.example.core.network.ConnectivityMonitor
import com.example.data.ai.DefaultProviderAvailabilityMonitor
import com.example.data.ai.FirebaseAiInferenceEngine
import com.example.data.ai.GeminiImageGeneratorEngine
import com.example.data.ai.GeminiSpeechTranscriber
import com.example.data.ai.GeminiVisionAnalyzer
import com.example.data.ai.GeminiWebResearchEngine
import com.example.data.ai.HybridEdgeFunctionExecutor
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
import com.example.data.media.OnDeviceVideoGeneratorAdapter
import com.example.data.sync.AuthenticationServiceAdapter
import com.example.data.sync.CloudSyncAdapter
import com.example.data.sync.FirebaseGoogleAuthAdapter
import com.example.data.sync.FirestoreCloudSyncAdapter
import com.example.domain.ai.AiProviderRouter
import com.example.domain.ai.ProviderAvailabilityMonitor

class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val connectivityMonitor: ConnectivityMonitor by lazy {
        AndroidConnectivityMonitor(appContext)
    }

    val deviceCapabilityDetector: DeviceCapabilityDetector by lazy {
        DeviceCapabilityDetector(appContext, connectivityMonitor)
    }

    private val database: RedsAiDatabase by lazy {
        RedsAiDatabase.getInstance(appContext)
    }

    val localMemoryRepository: LocalMemoryRepository by lazy {
        LocalMemoryRepository(
            conversationDao = database.conversationDao(),
            memoryDao = database.memoryDao(),
            projectDao = database.projectDao(),
            visualObservationDao = database.visualObservationDao(),
            generatedMediaDao = database.generatedMediaDao(),
        )
    }

    val userPreferencesRepository: UserPreferencesRepository by lazy {
        UserPreferencesRepository(appContext)
    }

    val providerAvailabilityMonitor: ProviderAvailabilityMonitor by lazy {
        DefaultProviderAvailabilityMonitor(connectivityMonitor)
    }

    private val aiInferenceEngine: FirebaseAiInferenceEngine by lazy {
        FirebaseAiInferenceEngine(
            connectivityMonitor = connectivityMonitor,
            availabilityMonitor = providerAvailabilityMonitor,
        )
    }

    val gifGeneratorAdapter: OnDeviceGifGeneratorAdapter by lazy {
        OnDeviceGifGeneratorAdapter(appContext)
    }

    val videoGeneratorAdapter: OnDeviceVideoGeneratorAdapter by lazy {
        OnDeviceVideoGeneratorAdapter(appContext)
    }

    val storyboardDirectorAdapter: HybridStoryboardDirectorAdapter by lazy {
        HybridStoryboardDirectorAdapter(connectivityMonitor)
    }

    val edgeFunctionExecutor: HybridEdgeFunctionExecutor by lazy {
        HybridEdgeFunctionExecutor(connectivityMonitor)
    }

    val aiProviderRouter: AiProviderRouter by lazy {
        AiProviderRouter(
            conversationalAdapter = aiInferenceEngine,
            reasoningAdapter = aiInferenceEngine,
            availabilityMonitor = providerAvailabilityMonitor,
            liveAudioAdapter = PreparedLiveAudioAdapter(),
            speechSynthesisAdapter = PreparedSpeechSynthesisAdapter(),
            visionAdapter = PreparedVisionAdapter(),
            internetResearchAdapter = PreparedInternetResearchAdapter(),
            imageGenerationAdapter = PreparedImageGenerationAdapter(),
            gifGeneratorAdapter = gifGeneratorAdapter,
            videoGeneratorAdapter = videoGeneratorAdapter,
            storyboardDirectorAdapter = storyboardDirectorAdapter,
            edgeFunctionExecutor = edgeFunctionExecutor,
        )
    }

    val authAdapter: AuthenticationServiceAdapter by lazy {
        FirebaseGoogleAuthAdapter()
    }

    val cloudSyncAdapter: CloudSyncAdapter by lazy {
        FirestoreCloudSyncAdapter(appContext)
    }

    private val neuralTtsEngine: GeminiNeuralTtsEngine by lazy {
        GeminiNeuralTtsEngine()
    }

    val smartMicrophoneManager: SmartMicrophoneManager by lazy {
        SmartMicrophoneManager(appContext)
    }

    private val speechTranscriber: GeminiSpeechTranscriber by lazy {
        GeminiSpeechTranscriber()
    }

    val visionAnalyzer: GeminiVisionAnalyzer by lazy {
        GeminiVisionAnalyzer()
    }

    val webResearchEngine: GeminiWebResearchEngine by lazy {
        GeminiWebResearchEngine()
    }

    val imageGeneratorEngine: GeminiImageGeneratorEngine by lazy {
        GeminiImageGeneratorEngine()
    }

    val voiceIoBridge: VoiceIoBridge by lazy {
        AndroidVoiceIoBridge(
            context = appContext,
            neuralTts = neuralTtsEngine,
            isOnlineProvider = { connectivityMonitor.isOnline.value },
            smartMic = smartMicrophoneManager,
            speechTranscriber = speechTranscriber,
        )
    }
}

object AppContainerHolder {
    @Volatile
    private var instance: AppContainer? = null

    fun get(context: Context): AppContainer {
        return instance ?: synchronized(this) {
            instance ?: AppContainer(context.applicationContext).also { instance = it }
        }
    }
}
