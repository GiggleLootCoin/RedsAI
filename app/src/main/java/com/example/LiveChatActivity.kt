package com.example

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.core.di.AppContainerHolder
import com.example.core.security.configureAppCheck
import com.example.domain.model.UserPreferences
import com.example.ui.screens.LiveChatScreen
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.RedsAiTheme
import com.example.ui.viewmodel.LiveChatViewModel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Dedicated Android OS Window for Red's AI Live Voice Console.
 * Launches as a separate top-level window when Live Chat is selected from anywhere in the app.
 */
class LiveChatActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        configureAppCheck(this, intent)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )

        val container = AppContainerHolder.get(applicationContext)
        val initialConversationId = intent.getStringExtra(EXTRA_CONVERSATION_ID)
        val userIdentityHint = intent.getStringExtra(EXTRA_USER_IDENTITY_HINT)
            ?: container.authAdapter.currentUser()?.displayName

        setContent {
            RedsAiTheme {
                val liveChatViewModel: LiveChatViewModel = viewModel(
                    factory = LiveChatViewModel.factory(
                        localRepository = container.localMemoryRepository,
                        preferencesRepository = container.userPreferencesRepository,
                        aiRouter = container.aiProviderRouter,
                        connectivityMonitor = container.connectivityMonitor,
                        voiceIo = container.voiceIoBridge,
                    ),
                )

                val preferences by container.userPreferencesRepository.preferencesFlow
                    .collectAsStateWithLifecycle(initialValue = UserPreferences())
                val liveUiState by liveChatViewModel.liveState.collectAsStateWithLifecycle()
                val playingEntryId by liveChatViewModel.playingEntryId.collectAsStateWithLifecycle()
                val smartMicState by container.smartMicrophoneManager.state.collectAsStateWithLifecycle()
                val micScope = rememberCoroutineScope()

                val micPermissionLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestPermission(),
                ) { granted ->
                    liveChatViewModel.onMicPermissionUpdated(granted)
                    if (granted) {
                        micScope.launch {
                            container.smartMicrophoneManager.scanAndSelectBestMic()
                        }
                    }
                }

                LaunchedEffect(Unit) {
                    val hasMic = ContextCompat.checkSelfPermission(
                        this@LiveChatActivity,
                        Manifest.permission.RECORD_AUDIO,
                    ) == PackageManager.PERMISSION_GRANTED
                    if (!hasMic) {
                        micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    } else if (container.smartMicrophoneManager.state.value.lastScanTimestamp == 0L) {
                        launch { container.smartMicrophoneManager.scanAndSelectBestMic() }
                    }
                    val currentPrefs = runCatching {
                        container.userPreferencesRepository.preferencesFlow.first()
                    }.getOrDefault(UserPreferences())
                    val existingMessages = if (initialConversationId != null) {
                        container.localMemoryRepository.getMessagesOnce(initialConversationId)
                    } else {
                        emptyList()
                    }
                    liveChatViewModel.startSession(
                        conversationId = initialConversationId,
                        existingMessages = existingMessages,
                        preferences = currentPrefs,
                        userIdentityHint = userIdentityHint,
                    )
                }

                fun closeWindow() {
                    val finalConvId = liveChatViewModel.endSession() ?: initialConversationId
                    setResult(
                        Activity.RESULT_OK,
                        Intent().apply {
                            putExtra(EXTRA_CONVERSATION_ID, finalConvId)
                        },
                    )
                    finish()
                }

                BackHandler { closeWindow() }

                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    containerColor = ObsidianBlack,
                    contentWindowInsets = WindowInsets.safeDrawing,
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding),
                    ) {
                        LiveChatScreen(
                            liveState = liveUiState,
                            selectedPersona = preferences.liveVoicePersona,
                            hapticsEnabled = preferences.hapticsEnabled,
                            onRequestMicPermission = {
                                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            },
                            onPause = liveChatViewModel::pauseSession,
                            onResume = liveChatViewModel::resumeSession,
                            onInterrupt = liveChatViewModel::interruptAssistant,
                            onCheckIn = liveChatViewModel::triggerCheckIn,
                            onBeginListen = liveChatViewModel::beginListeningTurn,
                            onToggleHandsFree = liveChatViewModel::toggleHandsFreeLoop,
                            onSelectPersona = liveChatViewModel::selectPersona,
                            onSendTypedTurn = liveChatViewModel::sendTurn,
                            onClose = ::closeWindow,
                            playingEntryId = playingEntryId,
                            onTogglePlayEntry = liveChatViewModel::toggleEntryPlayback,
                            smartMicState = smartMicState,
                            onScanWorkingMic = {
                                micScope.launch {
                                    container.smartMicrophoneManager.scanAndSelectBestMic()
                                }
                            },
                        )
                    }
                }
            }
        }
    }

    companion object {
        const val EXTRA_CONVERSATION_ID = "extra_conversation_id"
        const val EXTRA_USER_IDENTITY_HINT = "extra_user_identity_hint"

        fun createIntent(
            context: Context,
            conversationId: String?,
            userIdentityHint: String? = null,
        ): Intent = Intent(context, LiveChatActivity::class.java).apply {
            if (!conversationId.isNullOrBlank()) {
                putExtra(EXTRA_CONVERSATION_ID, conversationId)
            }
            if (!userIdentityHint.isNullOrBlank()) {
                putExtra(EXTRA_USER_IDENTITY_HINT, userIdentityHint)
            }
        }
    }
}
