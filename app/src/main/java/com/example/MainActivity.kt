package com.example

import android.app.Activity
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.core.di.AppContainerHolder
import com.example.core.security.configureAppCheck
import com.example.ui.RedsAiApp
import com.example.ui.theme.RedsAiTheme
import com.example.ui.viewmodel.LiveChatViewModel
import com.example.ui.viewmodel.RedsAiViewModel
import com.example.ui.viewmodel.StudioViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure App Check with launch intent before any UI, ViewModels, or Firebase operations
        configureAppCheck(this, intent)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )

        val container = AppContainerHolder.get(applicationContext)

        setContent {
            RedsAiTheme {
                val viewModel: RedsAiViewModel = viewModel(
                    factory = RedsAiViewModel.factory(
                        localRepository = container.localMemoryRepository,
                        preferencesRepository = container.userPreferencesRepository,
                        aiRouter = container.aiProviderRouter,
                        connectivityMonitor = container.connectivityMonitor,
                        capabilityDetector = container.deviceCapabilityDetector,
                        authAdapter = container.authAdapter,
                        cloudSyncAdapter = container.cloudSyncAdapter,
                        voiceIo = container.voiceIoBridge,
                        smartMicrophoneManager = container.smartMicrophoneManager,
                        visionAnalyzer = container.visionAnalyzer,
                        webResearchEngine = container.webResearchEngine,
                    ),
                )
                val studioViewModel: StudioViewModel = viewModel(
                    factory = StudioViewModel.factory(
                        localRepository = container.localMemoryRepository,
                        aiRouter = container.aiProviderRouter,
                        connectivityMonitor = container.connectivityMonitor,
                        imageGeneratorEngine = container.imageGeneratorEngine,
                    ),
                )
                val liveChatViewModel: LiveChatViewModel = viewModel(
                    factory = LiveChatViewModel.factory(
                        localRepository = container.localMemoryRepository,
                        preferencesRepository = container.userPreferencesRepository,
                        aiRouter = container.aiProviderRouter,
                        connectivityMonitor = container.connectivityMonitor,
                        voiceIo = container.voiceIoBridge,
                    ),
                )

                val liveChatWindowLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.StartActivityForResult(),
                ) { result ->
                    if (result.resultCode == Activity.RESULT_OK) {
                        val returnedConvId = result.data?.getStringExtra(LiveChatActivity.EXTRA_CONVERSATION_ID)
                        if (!returnedConvId.isNullOrBlank()) {
                            viewModel.selectConversation(returnedConvId)
                        }
                    }
                }

                RedsAiApp(
                    viewModel = viewModel,
                    studioViewModel = studioViewModel,
                    liveChatViewModel = liveChatViewModel,
                    showLoadingOnLaunch = true,
                    onLaunchLiveChatWindow = { convId, identityHint ->
                        liveChatWindowLauncher.launch(
                            LiveChatActivity.createIntent(
                                context = this@MainActivity,
                                conversationId = convId,
                                userIdentityHint = identityHint,
                            ),
                        )
                    },
                )
            }
        }
    }
}
