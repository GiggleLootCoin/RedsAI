package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.core.di.AppContainer
import com.example.core.security.configureAppCheck
import com.example.ui.RedsAiApp
import com.example.ui.theme.RedsAiTheme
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

        val container = AppContainer(applicationContext)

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
                    ),
                )
                val studioViewModel: StudioViewModel = viewModel(
                    factory = StudioViewModel.factory(
                        localRepository = container.localMemoryRepository,
                        aiRouter = container.aiProviderRouter,
                        connectivityMonitor = container.connectivityMonitor,
                    ),
                )
                RedsAiApp(
                    viewModel = viewModel,
                    studioViewModel = studioViewModel,
                    showLoadingOnLaunch = true,
                )
            }
        }
    }
}
