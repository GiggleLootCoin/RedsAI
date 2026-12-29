package com.example.ui

import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.MovieCreation
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.MovieCreation
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.R
import com.example.core.audio.RedsSoundEngine
import com.example.ui.components.StudioLaserDivider
import com.example.ui.components.StudioLedBarStrip
import com.example.ui.components.EdgeDockHandle
import com.example.ui.components.EdgeFunctionsSheet
import com.example.ui.components.RedsAiEmblem
import com.example.ui.screens.ConversationScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.LiveChatScreen
import com.example.ui.screens.MemoryScreen
import com.example.ui.screens.MotionStudioScreen
import com.example.ui.screens.RedsLoadingScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.AshText
import com.example.ui.theme.CrimsonContainer
import com.example.ui.theme.CrimsonHover
import com.example.ui.theme.CrimsonPrimary
import com.example.ui.theme.GraphiteDeep
import com.example.ui.theme.GraphiteElevated
import com.example.ui.theme.GraphiteOutline
import com.example.ui.theme.GraphiteSurface
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.PlatinumText
import com.example.ui.theme.SteelText
import com.example.ui.viewmodel.LiveChatViewModel
import com.example.ui.viewmodel.RedsAiViewModel
import com.example.ui.viewmodel.StudioViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

object RedsRoutes {
    const val ROUTE_DIALOGUE = "dialogue"
    const val ROUTE_STUDIO = "studio"
    const val ROUTE_HISTORY = "history"
    const val ROUTE_MEMORY = "memory"
    const val ROUTE_SETTINGS = "settings"
}

private enum class NavDestination(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
) {
    DIALOGUE(RedsRoutes.ROUTE_DIALOGUE, R.string.nav_chat, Icons.Filled.AutoAwesome, Icons.Outlined.AutoAwesome),
    STUDIO(RedsRoutes.ROUTE_STUDIO, R.string.nav_studio, Icons.Filled.MovieCreation, Icons.Outlined.MovieCreation),
    HISTORY(RedsRoutes.ROUTE_HISTORY, R.string.nav_history, Icons.Filled.Forum, Icons.Outlined.Forum),
    MEMORY(RedsRoutes.ROUTE_MEMORY, R.string.nav_memory, Icons.Filled.Memory, Icons.Outlined.Memory),
    SETTINGS(RedsRoutes.ROUTE_SETTINGS, R.string.nav_settings, Icons.Filled.Tune, Icons.Outlined.Tune),
}

@SuppressLint("UnusedBoxWithConstraintsScope")
@Composable
fun RedsAiApp(
    viewModel: RedsAiViewModel,
    studioViewModel: StudioViewModel? = null,
    liveChatViewModel: LiveChatViewModel? = null,
    showLoadingOnLaunch: Boolean = true,
    onLaunchLiveChatWindow: ((conversationId: String?, userIdentityHint: String?) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: RedsRoutes.ROUTE_DIALOGUE
    var showLaunchSplash by remember(showLoadingOnLaunch) { mutableStateOf(showLoadingOnLaunch) }
    var showEdgeSheet by remember { mutableStateOf(false) }
    var edgeSeedText by remember { mutableStateOf("") }
    var showLiveChatDialogWindow by rememberSaveable { mutableStateOf(false) }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val conversations by viewModel.conversations.collectAsStateWithLifecycle()
    val activeMessages by viewModel.activeMessages.collectAsStateWithLifecycle()
    val chatState by viewModel.chatState.collectAsStateWithLifecycle()
    val preferences by viewModel.preferences.collectAsStateWithLifecycle()
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
    val providerStatuses by viewModel.providerStatuses.collectAsStateWithLifecycle()
    val deviceCapabilities by viewModel.deviceCapabilities.collectAsStateWithLifecycle()
    val memories by viewModel.memories.collectAsStateWithLifecycle()
    val projects by viewModel.projects.collectAsStateWithLifecycle()
    val visualObservations by viewModel.visualObservations.collectAsStateWithLifecycle()
    val syncSummary by viewModel.syncSummary.collectAsStateWithLifecycle()
    val isAuthLoading by viewModel.isAuthLoading.collectAsStateWithLifecycle()
    val historyQuery by viewModel.historySearchQuery.collectAsStateWithLifecycle()
    val memoryQuery by viewModel.memorySearchQuery.collectAsStateWithLifecycle()
    val feedback by viewModel.feedback.collectAsStateWithLifecycle()
    val edgeState by viewModel.edgeState.collectAsStateWithLifecycle()
    val playingItemId by viewModel.playingItemId.collectAsStateWithLifecycle()
    val smartMicState by viewModel.smartMicState.collectAsStateWithLifecycle()
    val isWebSearchEnabled by viewModel.isWebSearchEnabled.collectAsStateWithLifecycle()
    val isChatDictating by viewModel.isChatDictating.collectAsStateWithLifecycle()
    val chatDictationStatus by viewModel.chatDictationStatus.collectAsStateWithLifecycle()
    val attachedPhotoUri by viewModel.attachedPhotoUri.collectAsStateWithLifecycle()
    val isAnalyzingVision by viewModel.isAnalyzingVision.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        val hasMic = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO,
        ) == PackageManager.PERMISSION_GRANTED
        if (hasMic && smartMicState.lastScanTimestamp == 0L) {
            viewModel.scanWorkingMic()
        }
    }

    LaunchedEffect(feedback) {
        val current = feedback ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(current.message)
        viewModel.clearFeedback()
    }

    val studioUiStateState = studioViewModel?.uiState?.collectAsStateWithLifecycle()
    val studioGalleryState = studioViewModel?.galleryRecords?.collectAsStateWithLifecycle()
    val studioAiImageState = studioViewModel?.aiImageState?.collectAsStateWithLifecycle()
    val studioStatus = studioUiStateState?.value?.statusMessage
    LaunchedEffect(studioStatus) {
        val msg = studioStatus ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        studioViewModel?.clearStatusMessage()
    }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                try {
                    val json = viewModel.generateExportJson()
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.use { stream ->
                            stream.write(json.toByteArray(Charsets.UTF_8))
                        }
                    }
                    Toast.makeText(context, "Exported Red's AI data to JSON", Toast.LENGTH_SHORT).show()
                } catch (e: Exception) {
                    Toast.makeText(
                        context,
                        "Export failed: ${e.localizedMessage ?: "Unknown error"}",
                        Toast.LENGTH_LONG,
                    ).show()
                }
            }
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        liveChatViewModel?.onMicPermissionUpdated(granted)
        if (granted) {
            viewModel.scanWorkingMic()
        }
    }

    val activeConversation = conversations.firstOrNull { it.id == chatState.activeConversationId }

    fun navigateTo(route: String) {
        if (currentRoute != route) {
            RedsSoundEngine.playTap()
        }
        navController.navigate(route) {
            popUpTo(RedsRoutes.ROUTE_DIALOGUE) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    fun openLiveChat() {
        RedsSoundEngine.playEdgeOpen()
        if (onLaunchLiveChatWindow != null) {
            onLaunchLiveChatWindow(chatState.activeConversationId, viewModel.currentUserIdentityHint())
            return
        }
        val hasMic = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO,
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasMic) {
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
        liveChatViewModel?.startSession(
            conversationId = chatState.activeConversationId,
            existingMessages = activeMessages,
            preferences = preferences,
            userIdentityHint = viewModel.currentUserIdentityHint(),
        )
        showLiveChatDialogWindow = true
    }

    fun closeLiveChatWindow() {
        val convId = liveChatViewModel?.endSession()
        if (convId != null) {
            viewModel.selectConversation(convId)
        }
        showLiveChatDialogWindow = false
    }

    if (currentRoute != RedsRoutes.ROUTE_DIALOGUE && !showLiveChatDialogWindow) {
        BackHandler {
            navigateTo(RedsRoutes.ROUTE_DIALOGUE)
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBlack),
    ) {
        val isCompact = maxWidth < 600.dp
        val isExpanded = maxWidth >= 840.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = ObsidianBlack,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (isCompact) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        StudioLaserDivider(accentColor = CrimsonPrimary.copy(alpha = 0.55f))
                        NavigationBar(
                            containerColor = GraphiteDeep,
                            tonalElevation = 0.dp,
                        ) {
                            NavDestination.entries.forEach { dest ->
                                val selected = currentRoute == dest.route
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateTo(dest.route) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = stringResource(id = dest.labelRes),
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = stringResource(id = dest.labelRes),
                                            style = MaterialTheme.typography.labelSmall,
                                        )
                                    },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = PlatinumText,
                                        selectedTextColor = CrimsonHover,
                                        indicatorColor = CrimsonContainer,
                                        unselectedIconColor = SteelText,
                                        unselectedTextColor = SteelText,
                                    ),
                                    modifier = Modifier.testTag("nav_${dest.route}"),
                                )
                            }
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (!isCompact) {
                    NavigationRail(
                        containerColor = GraphiteDeep,
                        header = {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.padding(vertical = 12.dp),
                            ) {
                                RedsAiEmblem(size = 40.dp, glow = true)
                                Spacer(modifier = Modifier.height(12.dp))
                                FloatingActionButton(
                                    onClick = {
                                        viewModel.startNewConversation()
                                        navigateTo(RedsRoutes.ROUTE_DIALOGUE)
                                    },
                                    containerColor = CrimsonPrimary,
                                    contentColor = Color.White,
                                    modifier = Modifier.testTag("rail_new_dialogue_fab"),
                                ) {
                                    Icon(Icons.Outlined.Add, contentDescription = "New Dialogue")
                                }
                            }
                        },
                    ) {
                        NavDestination.entries.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTo(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(id = dest.labelRes),
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(id = dest.labelRes),
                                        style = MaterialTheme.typography.labelSmall,
                                    )
                                },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = PlatinumText,
                                    selectedTextColor = CrimsonHover,
                                    indicatorColor = CrimsonContainer,
                                    unselectedIconColor = SteelText,
                                    unselectedTextColor = SteelText,
                                ),
                                modifier = Modifier.testTag("rail_nav_${dest.route}"),
                            )
                        }
                    }
                }

                // Expanded tablet / desktop canonical studio rack sidebar when viewing Dialogue
                if (isExpanded && currentRoute == RedsRoutes.ROUTE_DIALOGUE) {
                    Surface(
                        modifier = Modifier
                            .width(284.dp)
                            .fillMaxHeight(),
                        color = GraphiteDeep,
                        border = BorderStroke(1.dp, GraphiteOutline),
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 6.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = "RECENT DIALOGUES",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = AshText,
                                )
                                StudioLedBarStrip(activeSegments = 3, totalSegments = 4)
                            }
                            StudioLaserDivider(accentColor = CrimsonPrimary.copy(alpha = 0.4f))
                            Spacer(modifier = Modifier.height(8.dp))
                            LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(conversations.take(20), key = { it.id }) { conv ->
                                    val isActive = conv.id == chatState.activeConversationId
                                    Surface(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(MaterialTheme.shapes.medium)
                                            .clickable { viewModel.selectConversation(conv.id) },
                                        color = if (isActive) GraphiteElevated else GraphiteSurface,
                                        shape = MaterialTheme.shapes.medium,
                                        border = BorderStroke(
                                            1.dp,
                                            if (isActive) CrimsonPrimary else GraphiteOutline,
                                        ),
                                    ) {
                                        Column(modifier = Modifier.padding(10.dp)) {
                                            Text(
                                                text = conv.title,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = PlatinumText,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Text(
                                                text = conv.preview,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = AshText,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    NavHost(
                        navController = navController,
                        startDestination = RedsRoutes.ROUTE_DIALOGUE,
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        composable(RedsRoutes.ROUTE_DIALOGUE) {
                            ConversationScreen(
                                activeConversation = activeConversation,
                                messages = activeMessages,
                                chatState = chatState,
                                preferences = preferences,
                                isOnline = isOnline,
                                providerStatuses = providerStatuses,
                                memoryCount = memories.size,
                                projectCount = projects.size,
                                onSendMessage = { text -> viewModel.sendChatMessage(context, text) },
                                onStopStreaming = viewModel::stopStreaming,
                                onRetry = viewModel::retryLastFailedPrompt,
                                onNewConversation = viewModel::startNewConversation,
                                onSelectReasoningMode = viewModel::setReasoningMode,
                                onSaveMemoryFromMessage = viewModel::saveMemoryFromMessage,
                                onOpenSystemDiagnostics = { navigateTo(RedsRoutes.ROUTE_SETTINGS) },
                                onOpenEdgeWithText = { text ->
                                    edgeSeedText = text
                                    RedsSoundEngine.playEdgeOpen()
                                    showEdgeSheet = true
                                },
                                onOpenLiveChat = ::openLiveChat,
                                playingMessageId = playingItemId,
                                onTogglePlayAudio = viewModel::toggleMessageAudioPlayback,
                                onToggleAutoSpeak = viewModel::setAutoSpeakResponses,
                                isWebSearchEnabled = isWebSearchEnabled,
                                onToggleWebSearch = viewModel::toggleWebSearch,
                                isDictating = isChatDictating,
                                dictationStatus = chatDictationStatus,
                                attachedPhotoUri = attachedPhotoUri,
                                onAttachPhoto = viewModel::attachPhoto,
                                onToggleDictation = { onTranscriptReady ->
                                    val hasMic = ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.RECORD_AUDIO,
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (!hasMic) {
                                        micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    } else {
                                        viewModel.startOrStopChatDictation(onTranscriptReady)
                                    }
                                },
                                smartMicState = smartMicState,
                                onScanWorkingMic = viewModel::scanWorkingMic,
                            )
                        }

                        composable(RedsRoutes.ROUTE_HISTORY) {
                            HistoryScreen(
                                conversations = conversations,
                                activeConversationId = chatState.activeConversationId,
                                searchQuery = historyQuery,
                                onSearchQueryChange = viewModel::updateHistorySearch,
                                onSelectConversation = { id ->
                                    viewModel.selectConversation(id)
                                    navigateTo(RedsRoutes.ROUTE_DIALOGUE)
                                },
                                onNewConversation = {
                                    viewModel.startNewConversation()
                                    navigateTo(RedsRoutes.ROUTE_DIALOGUE)
                                },
                                onTogglePin = viewModel::togglePinConversation,
                                onRenameConversation = viewModel::renameConversation,
                                onDeleteConversation = viewModel::deleteConversation,
                            )
                        }

                        composable(RedsRoutes.ROUTE_MEMORY) {
                            MemoryScreen(
                                memories = memories,
                                projects = projects,
                                visualObservations = visualObservations,
                                searchQuery = memoryQuery,
                                onSearchQueryChange = viewModel::updateMemorySearch,
                                onSaveMemory = { title, content, cat, syncApproved ->
                                    viewModel.saveMemory(
                                        title = title,
                                        content = content,
                                        category = cat,
                                        approvedForCloudSync = syncApproved,
                                    )
                                },
                                onToggleMemoryCloudApproval = viewModel::toggleMemoryCloudApproval,
                                onDeleteMemory = viewModel::deleteMemory,
                                onSaveProject = { name, desc, status ->
                                    viewModel.saveProject(name, desc, status)
                                },
                                onDeleteProject = viewModel::deleteProject,
                                onSaveVisualObservation = viewModel::saveVisualObservation,
                                onDeleteVisualObservation = viewModel::deleteVisualObservation,
                                isAnalyzingVision = isAnalyzingVision,
                                onAnalyzePhoto = { uri -> viewModel.analyzePhotoToMemoryVault(context, uri) },
                            )
                        }

                        composable(RedsRoutes.ROUTE_STUDIO) {
                            if (studioViewModel != null && studioUiStateState != null && studioGalleryState != null) {
                                MotionStudioScreen(
                                    uiState = studioUiStateState.value,
                                    galleryRecords = studioGalleryState.value,
                                    isOnline = isOnline,
                                    onSetTitle = studioViewModel::setTitle,
                                    onSetPrompt = studioViewModel::setPrompt,
                                    onSetFormat = studioViewModel::setFormat,
                                    onSetInputMode = studioViewModel::setInputMode,
                                    onSetAspectRatio = studioViewModel::setAspectRatio,
                                    onSetQualityPreset = studioViewModel::setQualityPreset,
                                    onSetFps = studioViewModel::setFps,
                                    onSetGifLoopInfinite = studioViewModel::setGifLoopInfinite,
                                    onSetVisualStyle = studioViewModel::setVisualStyle,
                                    onSetTransition = studioViewModel::setTransition,
                                    onDraftStoryboard = studioViewModel::draftStoryboard,
                                    onAddPhotos = studioViewModel::addPhotosAsScenes,
                                    onAddEmptyScene = studioViewModel::addEmptyScene,
                                    onUpdateScene = studioViewModel::updateScene,
                                    onRemoveScene = studioViewModel::removeScene,
                                    onGenerate = { studioViewModel.generateMedia(context.filesDir) },
                                    onCancelGeneration = studioViewModel::cancelGeneration,
                                    onDeleteRecord = studioViewModel::deleteRecord,
                                    onSaveRecordToGallery = { record, onSafFallback ->
                                        studioViewModel.saveRecordToGallery(context, record, onSafFallback)
                                    },
                                    aiImageState = studioAiImageState?.value ?: com.example.ui.viewmodel.AiImageGenUiState.Idle,
                                    onGenerateAiImage = studioViewModel::generateAiImage,
                                    onClearAiImage = studioViewModel::clearAiImage,
                                )
                            }
                        }

                        composable(RedsRoutes.ROUTE_SETTINGS) {
                            SettingsScreen(
                                preferences = preferences,
                                providerStatuses = providerStatuses,
                                deviceCapabilities = deviceCapabilities,
                                syncSummary = syncSummary,
                                isAuthLoading = isAuthLoading,
                                onSetReasoningMode = viewModel::setReasoningMode,
                                onSetResponseTone = viewModel::setResponseTone,
                                onSetAllowDisagreement = viewModel::setAllowDisagreement,
                                onSetHighlightUncertainty = viewModel::setHighlightUncertainty,
                                onSetIncludeMemoryContext = viewModel::setIncludeMemoryContext,
                                onSetProviderSelectionMode = viewModel::setProviderSelectionMode,
                                onRefreshDiagnostics = viewModel::refreshSystemDiagnostics,
                                onSignInClick = { viewModel.signInWithGoogle(context) },
                                onSignOutClick = { viewModel.signOut(context) },
                                onSetCloudSyncEnabled = viewModel::setCloudSyncEnabled,
                                onSetSyncConversations = viewModel::setSyncConversations,
                                onSetSyncApprovedMemoriesOnly = viewModel::setSyncApprovedMemoriesOnly,
                                onSetSyncProjects = viewModel::setSyncProjects,
                                onSyncNow = viewModel::synchronizeNow,
                                onDeleteCloudBackup = viewModel::deleteCloudBackup,
                                onExportAllData = {
                                    exportLauncher.launch("reds-ai-backup-${System.currentTimeMillis()}.json")
                                },
                                onDeleteAllLocalData = viewModel::deleteAllLocalData,
                                onSetSoundEffectsEnabled = viewModel::setSoundEffectsEnabled,
                                onSetHapticsEnabled = viewModel::setHapticsEnabled,
                                onSetAutoSpeakResponses = viewModel::setAutoSpeakResponses,
                                onSelectVoicePersona = { persona ->
                                    viewModel.setLiveVoicePersona(persona)
                                    liveChatViewModel?.selectPersona(persona)
                                },
                                onSetCustomVoiceId = { voiceId ->
                                    viewModel.setCustomVoiceId(voiceId)
                                    liveChatViewModel?.selectCustomVoiceId(voiceId)
                                },
                                onPreviewVoicePersona = viewModel::previewVoicePersona,
                                playingItemId = playingItemId,
                                onReplayLoadingScreen = { showLaunchSplash = true },
                                smartMicState = smartMicState,
                                onScanWorkingMic = viewModel::scanWorkingMic,
                                onSelectManualMic = viewModel::selectManualMic,
                            )
                        }
                    }
                }
            }
        }

        if (!showLaunchSplash && !showLiveChatDialogWindow) {
            EdgeDockHandle(
                onOpen = {
                    val lastAssistant = activeMessages.lastOrNull { !it.isError && it.content.isNotBlank() }?.content.orEmpty()
                    if (edgeSeedText.isBlank() && lastAssistant.isNotBlank()) {
                        edgeSeedText = lastAssistant
                    }
                    showEdgeSheet = true
                },
                hapticsEnabled = preferences.hapticsEnabled,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(bottom = if (isCompact) 48.dp else 0.dp),
            )
        }

        if (showEdgeSheet) {
            EdgeFunctionsSheet(
                initialInputText = edgeSeedText,
                isRunning = edgeState.isRunning,
                lastResult = edgeState.lastResult,
                soundEnabled = preferences.soundEffectsEnabled,
                hapticsEnabled = preferences.hapticsEnabled,
                onDismiss = { showEdgeSheet = false },
                onRunEdgeFunction = { kind, input ->
                    edgeSeedText = input
                    viewModel.runEdgeFunction(kind, input)
                },
                onSaveEdgeMemory = viewModel::saveEdgeMemory,
                onSendToMotionStudio = { text ->
                    studioViewModel?.loadPromptIntoStudio(text)
                    navigateTo(RedsRoutes.ROUTE_STUDIO)
                },
                onToggleSound = viewModel::setSoundEffectsEnabled,
                onNewDialogue = {
                    viewModel.startNewConversation()
                    navigateTo(RedsRoutes.ROUTE_DIALOGUE)
                },
                onReplayIntro = { showLaunchSplash = true },
                onOpenLiveChat = ::openLiveChat,
                playingItemId = playingItemId,
                onTogglePlayAudio = viewModel::toggleTextAudioPlayback,
            )
        }

        // Dedicated full-screen native Window host when launched outside MainActivity (e.g., standalone hosts/tests)
        if (showLiveChatDialogWindow) {
            Dialog(
                onDismissRequest = ::closeLiveChatWindow,
                properties = DialogProperties(
                    usePlatformDefaultWidth = false,
                    decorFitsSystemWindows = false,
                    dismissOnBackPress = true,
                    dismissOnClickOutside = false,
                ),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(ObsidianBlack)
                        .windowInsetsPadding(WindowInsets.safeDrawing),
                ) {
                    val liveVm = liveChatViewModel
                    if (liveVm != null) {
                        val liveUiState by liveVm.liveState.collectAsStateWithLifecycle()
                        val playingEntryId by liveVm.playingEntryId.collectAsStateWithLifecycle()
                        LiveChatScreen(
                            liveState = liveUiState,
                            selectedPersona = preferences.liveVoicePersona,
                            hapticsEnabled = preferences.hapticsEnabled,
                            onRequestMicPermission = {
                                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            },
                            onPause = liveVm::pauseSession,
                            onResume = liveVm::resumeSession,
                            onInterrupt = liveVm::interruptAssistant,
                            onCheckIn = liveVm::triggerCheckIn,
                            onBeginListen = liveVm::beginListeningTurn,
                            onToggleHandsFree = liveVm::toggleHandsFreeLoop,
                            onSelectPersona = { persona ->
                                viewModel.setLiveVoicePersona(persona)
                                liveVm.selectPersona(persona)
                            },
                            onSendTypedTurn = liveVm::sendTurn,
                            onClose = ::closeLiveChatWindow,
                            playingEntryId = playingEntryId,
                            onTogglePlayEntry = liveVm::toggleEntryPlayback,
                            smartMicState = smartMicState,
                            onScanWorkingMic = viewModel::scanWorkingMic,
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(ObsidianBlack)
                                .padding(24.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Surface(
                                color = GraphiteSurface,
                                shape = MaterialTheme.shapes.large,
                                border = BorderStroke(1.dp, GraphiteOutline),
                            ) {
                                Column(
                                    modifier = Modifier.padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    RedsAiEmblem(size = 56.dp, glow = true)
                                    Spacer(modifier = Modifier.height(12.dp))
                                    Text(
                                        text = "Live Voice session is not attached.",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = PlatinumText,
                                    )
                                    Spacer(modifier = Modifier.height(12.dp))
                                    Button(
                                        onClick = ::closeLiveChatWindow,
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = CrimsonPrimary,
                                        ),
                                    ) {
                                        Text("Return to Dialogue")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = showLaunchSplash,
            enter = fadeIn(),
            exit = fadeOut(),
        ) {
            RedsLoadingScreen(
                onFinished = { showLaunchSplash = false },
            )
        }
    }
}
