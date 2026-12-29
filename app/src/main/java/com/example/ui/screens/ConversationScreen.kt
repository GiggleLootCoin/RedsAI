package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.outlined.AddComment
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.StopCircle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.core.audio.SmartMicState
import com.example.domain.model.Conversation
import com.example.domain.model.Message
import com.example.domain.model.MessageRole
import com.example.domain.model.ProviderCapability
import com.example.domain.model.ProviderHealth
import com.example.domain.model.ProviderStatus
import com.example.domain.model.ReasoningMode
import com.example.domain.model.UserPreferences
import com.example.ui.components.StudioAtmosphericBackdrop
import com.example.ui.components.StudioLaserDivider
import com.example.ui.components.StudioLedBarStrip
import com.example.ui.components.StudioSignalLed
import com.example.ui.components.StudioSmartMicPill
import com.example.ui.components.FormattedMessageText
import com.example.ui.components.OfflineLocalBanner
import com.example.ui.components.ProviderStatusChip
import com.example.ui.components.RedsAiEmblem
import com.example.ui.components.formatRelativeTimestamp
import com.example.ui.theme.AshText
import com.example.ui.theme.CrimsonContainer
import com.example.ui.theme.CrimsonHover
import com.example.ui.theme.CrimsonPrimary
import com.example.ui.theme.ErrorContainerDark
import com.example.ui.theme.ErrorCrimson
import com.example.ui.theme.GraphiteDeep
import com.example.ui.theme.GraphiteElevated
import com.example.ui.theme.GraphiteHighest
import com.example.ui.theme.GraphiteOutline
import com.example.ui.theme.GraphiteOutlineStrong
import com.example.ui.theme.GraphiteSurface
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.PlatinumText
import com.example.ui.theme.SteelText
import com.example.ui.theme.TitaniumSpecularTop
import com.example.ui.viewmodel.ChatUiState

private val STARTER_PROMPTS = listOf(
    "Challenge the blind spots in a decision I am considering",
    "Help me reason through an architecture trade-off calmly",
    "Reflect with me on a problem where I feel stuck",
    "Compare two competing ideas and tell me where I might be wrong",
)

@Composable
fun ConversationScreen(
    activeConversation: Conversation?,
    messages: List<Message>,
    chatState: ChatUiState,
    preferences: UserPreferences,
    isOnline: Boolean,
    providerStatuses: List<ProviderStatus>,
    memoryCount: Int,
    projectCount: Int,
    onSendMessage: (String) -> Unit,
    onStopStreaming: () -> Unit,
    onRetry: () -> Unit,
    onNewConversation: () -> Unit,
    onSelectReasoningMode: (ReasoningMode) -> Unit,
    onSaveMemoryFromMessage: (Message) -> Unit,
    onOpenSystemDiagnostics: () -> Unit,
    onOpenEdgeWithText: ((String) -> Unit)? = null,
    onOpenLiveChat: (() -> Unit)? = null,
    playingMessageId: String? = null,
    onTogglePlayAudio: ((Message) -> Unit)? = null,
    onToggleAutoSpeak: ((Boolean) -> Unit)? = null,
    isWebSearchEnabled: Boolean = false,
    onToggleWebSearch: (() -> Unit)? = null,
    isDictating: Boolean = false,
    dictationStatus: String = "",
    attachedPhotoUri: String? = null,
    onAttachPhoto: ((String?) -> Unit)? = null,
    onToggleDictation: (((String) -> Unit) -> Unit)? = null,
    smartMicState: SmartMicState? = null,
    onScanWorkingMic: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    var draftPrompt by rememberSaveable { mutableStateOf("") }
    val listState = rememberLazyListState()
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            onAttachPhoto?.invoke(uri.toString())
        }
    }

    LaunchedEffect(messages.size, chatState.streamingText.length) {
        val total = messages.size + if (chatState.isStreaming) 1 else 0
        if (total > 0) {
            listState.animateScrollToItem(total - 1)
        }
    }

    val dialogueProvider = providerStatuses.firstOrNull {
        it.capability == if (preferences.reasoningMode == ReasoningMode.DEEP_REASONING) {
            ProviderCapability.ADVANCED_REASONING
        } else {
            ProviderCapability.CONVERSATIONAL_INTELLIGENCE
        }
    }

    StudioAtmosphericBackdrop(
        modifier = modifier
            .fillMaxSize()
            .imePadding(),
        intensity = if (chatState.isStreaming || playingMessageId != null) 1.25f else 0.95f,
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Studio Master Deck Header
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = GraphiteDeep.copy(alpha = 0.95f),
                border = BorderStroke(
                    width = 1.dp,
                    brush = Brush.verticalGradient(
                        colors = listOf(TitaniumSpecularTop, GraphiteOutline),
                    ),
                ),
                shadowElevation = 6.dp,
            ) {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RedsAiEmblem(size = 38.dp, glow = true)
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = activeConversation?.title ?: stringResource(id = R.string.app_name),
                                style = MaterialTheme.typography.titleMedium,
                                color = PlatinumText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "${preferences.reasoningMode.label.uppercase()} · LOCAL VAULT",
                                style = MaterialTheme.typography.labelSmall,
                                color = AshText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }

                        ProviderStatusChip(
                            health = dialogueProvider?.health ?: if (isOnline) ProviderHealth.READY else ProviderHealth.OFFLINE,
                            label = dialogueProvider?.health?.label ?: if (isOnline) "Ready" else "Offline",
                            onClick = onOpenSystemDiagnostics,
                            modifier = Modifier.testTag("provider_status_chip"),
                        )

                        if (onOpenLiveChat != null) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Surface(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable(onClick = onOpenLiveChat)
                                    .testTag("live_chat_button"),
                                color = CrimsonContainer,
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(
                                    1.dp,
                                    Brush.horizontalGradient(colors = listOf(CrimsonPrimary, CrimsonHover)),
                                ),
                                shadowElevation = 4.dp,
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    StudioSignalLed(color = CrimsonHover, size = 6.dp)
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Icon(
                                        imageVector = Icons.Filled.GraphicEq,
                                        contentDescription = "Live Chat",
                                        tint = PlatinumText,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(
                                        text = "Live Chat",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = PlatinumText,
                                    )
                                }
                            }
                        }

                        IconButton(
                            onClick = onNewConversation,
                            modifier = Modifier.testTag("new_dialogue_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.AddComment,
                                contentDescription = stringResource(id = R.string.new_conversation),
                                tint = PlatinumText,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                    StudioLaserDivider(accentColor = CrimsonPrimary.copy(alpha = 0.75f))
                }
            }

            OfflineLocalBanner(visible = !isOnline)

            // Centered reading column for phones and tablets
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.TopCenter,
            ) {
                if (messages.isEmpty() && !chatState.isStreaming) {
                    WelcomeDialogueView(
                        preferences = preferences,
                        memoryCount = memoryCount,
                        projectCount = projectCount,
                        onSelectReasoningMode = onSelectReasoningMode,
                        onSelectStarterPrompt = { starter ->
                            draftPrompt = starter
                        },
                        onOpenLiveChat = onOpenLiveChat,
                        onAttachPhotoClick = if (onAttachPhoto != null) {
                            {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                )
                            }
                        } else {
                            null
                        },
                        onEnableWebSearchClick = onToggleWebSearch,
                        modifier = Modifier
                            .widthIn(max = 820.dp)
                            .fillMaxSize(),
                    )
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .widthIn(max = 820.dp)
                            .fillMaxSize()
                            .testTag("message_list"),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(messages, key = { it.id }) { msg ->
                            MessageItemRow(
                                message = msg,
                                isPlayingAudio = playingMessageId == msg.id,
                                onTogglePlayAudio = if (onTogglePlayAudio != null && !msg.isError && msg.content.isNotBlank()) {
                                    { onTogglePlayAudio(msg) }
                                } else {
                                    null
                                },
                                onSaveToMemory = { onSaveMemoryFromMessage(msg) },
                                onRetry = if (msg.isError && chatState.lastFailedPrompt != null) onRetry else null,
                                onSendToEdge = if (onOpenEdgeWithText != null) {
                                    { onOpenEdgeWithText(msg.content) }
                                } else {
                                    null
                                },
                            )
                        }
                        if (chatState.isStreaming) {
                            item(key = "streaming_bubble") {
                                StreamingAssistantBubble(
                                    streamingText = chatState.streamingText,
                                    mode = preferences.reasoningMode,
                                )
                            }
                        }
                    }
                }
            }

            // Studio Console Fader / Composer Deck
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = GraphiteDeep.copy(alpha = 0.96f),
                border = BorderStroke(1.dp, GraphiteOutlineStrong),
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    StudioLaserDivider(accentColor = CrimsonPrimary.copy(alpha = 0.45f))
                    Column(
                        modifier = Modifier
                            .widthIn(max = 820.dp)
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            ReasoningMode.entries.forEach { mode ->
                                val selected = preferences.reasoningMode == mode
                                FilterChip(
                                    selected = selected,
                                    onClick = { onSelectReasoningMode(mode) },
                                    label = {
                                        Text(
                                            text = mode.label,
                                            style = MaterialTheme.typography.labelMedium,
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = CrimsonContainer,
                                        selectedLabelColor = PlatinumText,
                                        containerColor = GraphiteSurface,
                                        labelColor = AshText,
                                    ),
                                    border = FilterChipDefaults.filterChipBorder(
                                        enabled = true,
                                        selected = selected,
                                        borderColor = GraphiteOutline,
                                        selectedBorderColor = CrimsonPrimary,
                                    ),
                                    modifier = Modifier.testTag("mode_chip_${mode.name.lowercase()}"),
                                )
                            }
                            if (onToggleAutoSpeak != null) {
                                val autoRead = preferences.autoSpeakResponses
                                FilterChip(
                                    selected = autoRead,
                                    onClick = { onToggleAutoSpeak(!autoRead) },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = if (autoRead) "Auto-Read On" else "Auto-Read",
                                            style = MaterialTheme.typography.labelMedium,
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = CrimsonContainer,
                                        selectedLabelColor = PlatinumText,
                                        selectedLeadingIconColor = CrimsonHover,
                                        containerColor = GraphiteSurface,
                                        labelColor = AshText,
                                    ),
                                    border = FilterChipDefaults.filterChipBorder(
                                        enabled = true,
                                        selected = autoRead,
                                        borderColor = GraphiteOutline,
                                        selectedBorderColor = CrimsonPrimary,
                                    ),
                                    modifier = Modifier.testTag("composer_auto_speak_chip"),
                                )
                            }
                            if (onToggleWebSearch != null) {
                                FilterChip(
                                    selected = isWebSearchEnabled,
                                    onClick = onToggleWebSearch,
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Outlined.Public,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = if (isWebSearchEnabled) "Web Search On" else "Web Search",
                                            style = MaterialTheme.typography.labelMedium,
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = CrimsonContainer,
                                        selectedLabelColor = PlatinumText,
                                        selectedLeadingIconColor = CrimsonHover,
                                        containerColor = GraphiteSurface,
                                        labelColor = AshText,
                                    ),
                                    border = FilterChipDefaults.filterChipBorder(
                                        enabled = true,
                                        selected = isWebSearchEnabled,
                                        borderColor = GraphiteOutline,
                                        selectedBorderColor = CrimsonPrimary,
                                    ),
                                    modifier = Modifier.testTag("composer_web_search_chip"),
                                )
                            }
                            if (preferences.includeMemoryContext && (memoryCount > 0 || projectCount > 0)) {
                                Surface(
                                    color = GraphiteElevated,
                                    shape = RoundedCornerShape(6.dp),
                                    border = BorderStroke(1.dp, GraphiteOutlineStrong),
                                ) {
                                    Text(
                                        text = "$memoryCount MEM // $projectCount PROJ",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = AshText,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    )
                                }
                            }
                        }

                        AnimatedVisibility(visible = isDictating || attachedPhotoUri != null) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                if (attachedPhotoUri != null) {
                                    Surface(
                                        color = GraphiteElevated,
                                        shape = RoundedCornerShape(10.dp),
                                        border = BorderStroke(1.dp, CrimsonPrimary.copy(alpha = 0.6f)),
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(start = 6.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            AsyncImage(
                                                model = attachedPhotoUri,
                                                contentDescription = "Attached photo preview",
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier
                                                    .size(34.dp)
                                                    .clip(RoundedCornerShape(6.dp)),
                                            )
                                            Text(
                                                text = "Photo ready to analyze",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = PlatinumText,
                                            )
                                            IconButton(
                                                onClick = { onAttachPhoto?.invoke(null) },
                                                modifier = Modifier.testTag("clear_attached_photo_button"),
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.Close,
                                                    contentDescription = "Remove attached photo",
                                                    tint = AshText,
                                                    modifier = Modifier.size(16.dp),
                                                )
                                            }
                                        }
                                    }
                                }
                                if (isDictating) {
                                    Surface(
                                        color = CrimsonContainer.copy(alpha = 0.9f),
                                        shape = RoundedCornerShape(10.dp),
                                        border = BorderStroke(1.dp, CrimsonHover.copy(alpha = 0.7f)),
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            StudioSignalLed(color = CrimsonHover, pulse = true, size = 6.dp)
                                            Text(
                                                text = dictationStatus.ifBlank { "Listening on working mic..." },
                                                style = MaterialTheme.typography.labelSmall,
                                                color = PlatinumText,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                } else if (smartMicState != null && attachedPhotoUri == null) {
                                    StudioSmartMicPill(
                                        micState = smartMicState,
                                        onClick = { onScanWorkingMic?.invoke() },
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            if (onAttachPhoto != null) {
                                IconButton(
                                    onClick = {
                                        photoPickerLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                        )
                                    },
                                    modifier = Modifier.testTag("attach_photo_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.AddPhotoAlternate,
                                        contentDescription = "Attach photo for vision analysis",
                                        tint = if (attachedPhotoUri != null) CrimsonHover else AshText,
                                        modifier = Modifier.size(22.dp),
                                    )
                                }
                            }

                            OutlinedTextField(
                                value = draftPrompt,
                                onValueChange = { draftPrompt = it },
                                placeholder = {
                                    Text(
                                        text = when {
                                            attachedPhotoUri != null -> "Ask about this photo..."
                                            isWebSearchEnabled -> "Ask anything with live web search..."
                                            else -> "Think with Red's AI..."
                                        },
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = SteelText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("chat_input_field"),
                                maxLines = 5,
                                keyboardOptions = KeyboardOptions(
                                    capitalization = KeyboardCapitalization.Sentences,
                                    imeAction = ImeAction.Send,
                                ),
                                keyboardActions = KeyboardActions(
                                    onSend = {
                                        val canSubmit = (draftPrompt.isNotBlank() || attachedPhotoUri != null) && !chatState.isStreaming
                                        if (canSubmit) {
                                            val toSend = draftPrompt
                                            draftPrompt = ""
                                            onSendMessage(toSend)
                                        }
                                    },
                                ),
                                shape = MaterialTheme.shapes.large,
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = GraphiteElevated,
                                    unfocusedContainerColor = GraphiteSurface,
                                    focusedBorderColor = CrimsonPrimary,
                                    unfocusedBorderColor = GraphiteOutline,
                                    focusedTextColor = PlatinumText,
                                    unfocusedTextColor = PlatinumText,
                                    cursorColor = CrimsonPrimary,
                                ),
                            )

                            if (onToggleDictation != null && !chatState.isStreaming) {
                                Surface(
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .size(48.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable {
                                            onToggleDictation { recognized ->
                                                draftPrompt = if (draftPrompt.isBlank()) {
                                                    recognized
                                                } else {
                                                    "${draftPrompt.trimEnd()} $recognized"
                                                }
                                            }
                                        }
                                        .testTag("chat_mic_button"),
                                    color = if (isDictating) CrimsonContainer else GraphiteElevated,
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(
                                        1.dp,
                                        if (isDictating) CrimsonHover else GraphiteOutlineStrong,
                                    ),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = if (isDictating) Icons.Filled.Stop else Icons.Filled.Mic,
                                            contentDescription = if (isDictating) "Stop dictation" else "Speak using auto-detected working mic",
                                            tint = if (isDictating) CrimsonHover else PlatinumText,
                                            modifier = Modifier.size(21.dp),
                                        )
                                    }
                                }
                            }

                            if (chatState.isStreaming) {
                                Surface(
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .size(48.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable(onClick = onStopStreaming)
                                        .testTag("stop_streaming_button"),
                                    color = GraphiteHighest,
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, CrimsonHover),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Outlined.StopCircle,
                                            contentDescription = "Stop generating",
                                            tint = CrimsonHover,
                                            modifier = Modifier.size(24.dp),
                                        )
                                    }
                                }
                            } else {
                                val canSend = draftPrompt.isNotBlank() || attachedPhotoUri != null
                                Surface(
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .size(48.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable(enabled = canSend) {
                                            val toSend = draftPrompt
                                            draftPrompt = ""
                                            onSendMessage(toSend)
                                        }
                                        .testTag("send_message_button"),
                                    color = if (canSend) CrimsonPrimary else GraphiteElevated,
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(
                                        1.dp,
                                        if (canSend) CrimsonHover else GraphiteOutlineStrong,
                                    ),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.Send,
                                            contentDescription = stringResource(id = R.string.send_message),
                                            tint = if (canSend) Color.White else SteelText,
                                            modifier = Modifier.size(21.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WelcomeDialogueView(
    preferences: UserPreferences,
    memoryCount: Int,
    projectCount: Int,
    onSelectReasoningMode: (ReasoningMode) -> Unit,
    onSelectStarterPrompt: (String) -> Unit,
    onOpenLiveChat: (() -> Unit)? = null,
    onAttachPhotoClick: (() -> Unit)? = null,
    onEnableWebSearchClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val heroPreview = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_hero_welcome)
    } else {
        null
    }
    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = GraphiteDeep,
                shape = RoundedCornerShape(22.dp),
                border = BorderStroke(
                    width = 1.dp,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            TitaniumSpecularTop,
                            GraphiteOutlineStrong,
                            CrimsonPrimary.copy(alpha = 0.55f),
                        ),
                    ),
                ),
                shadowElevation = 14.dp,
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(228.dp),
                ) {
                    AsyncImage(
                        model = R.drawable.img_hero_welcome,
                        contentDescription = "Red's AI Studio Hero",
                        placeholder = heroPreview,
                        error = heroPreview,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        ObsidianBlack.copy(alpha = 0.35f),
                                        ObsidianBlack.copy(alpha = 0.72f),
                                        ObsidianBlack.copy(alpha = 0.94f),
                                    ),
                                ),
                            ),
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(20.dp),
                        verticalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            RedsAiEmblem(size = 44.dp, glow = true)
                            Surface(
                                color = CrimsonContainer.copy(alpha = 0.85f),
                                shape = RoundedCornerShape(6.dp),
                                border = BorderStroke(1.dp, CrimsonHover.copy(alpha = 0.65f)),
                            ) {
                                Text(
                                    text = "RED'S AI STUDIO",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = PlatinumText,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                )
                            }
                        }

                        Column {
                            Text(
                                text = "Red's AI",
                                style = MaterialTheme.typography.displaySmall,
                                color = PlatinumText,
                            )
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = "Sharp reasoning, auto-detected voice mics, live web search & visual memory.",
                                style = MaterialTheme.typography.bodySmall,
                                color = AshText,
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                            ) {
                                if (onOpenLiveChat != null) {
                                    Button(
                                        onClick = onOpenLiveChat,
                                        shape = RoundedCornerShape(10.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = CrimsonPrimary),
                                        border = BorderStroke(1.dp, CrimsonHover),
                                        modifier = Modifier.testTag("welcome_live_chat_button"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.GraphicEq,
                                            contentDescription = null,
                                            modifier = Modifier.size(17.dp),
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Live Chat")
                                    }
                                }
                                if (onAttachPhotoClick != null) {
                                    Surface(
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable(onClick = onAttachPhotoClick),
                                        color = GraphiteElevated.copy(alpha = 0.88f),
                                        shape = RoundedCornerShape(10.dp),
                                        border = BorderStroke(1.dp, GraphiteOutlineStrong),
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.AddPhotoAlternate,
                                                contentDescription = null,
                                                tint = CrimsonHover,
                                                modifier = Modifier.size(17.dp),
                                            )
                                            Text("Analyze Photo", style = MaterialTheme.typography.labelMedium, color = PlatinumText)
                                        }
                                    }
                                }
                                if (onEnableWebSearchClick != null) {
                                    Surface(
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable(onClick = onEnableWebSearchClick),
                                        color = GraphiteElevated.copy(alpha = 0.88f),
                                        shape = RoundedCornerShape(10.dp),
                                        border = BorderStroke(1.dp, GraphiteOutlineStrong),
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.Public,
                                                contentDescription = null,
                                                tint = CrimsonHover,
                                                modifier = Modifier.size(17.dp),
                                            )
                                            Text("Web Search", style = MaterialTheme.typography.labelMedium, color = PlatinumText)
                                        }
                                    }
                                }
                            }
                        }
                    }
                    StudioLaserDivider(
                        accentColor = CrimsonPrimary.copy(alpha = 0.82f),
                        modifier = Modifier.align(Alignment.BottomCenter),
                    )
                }
            }
        }

        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = GraphiteSurface.copy(alpha = 0.94f),
                shape = MaterialTheme.shapes.large,
                border = BorderStroke(1.dp, GraphiteOutlineStrong),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Outlined.Psychology,
                                contentDescription = null,
                                tint = CrimsonHover,
                                modifier = Modifier.size(20.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Active Posture: ${preferences.reasoningMode.label}",
                                style = MaterialTheme.typography.titleSmall,
                                color = PlatinumText,
                            )
                        }
                        StudioLedBarStrip(activeSegments = 4, totalSegments = 5)
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "${preferences.reasoningMode.subtitle}. $memoryCount saved memories and $projectCount local projects indexed on device.",
                        style = MaterialTheme.typography.bodySmall,
                        color = AshText,
                    )
                }
            }
        }

        item {
            Text(
                text = "SIGNAL COMMAND PADS",
                style = MaterialTheme.typography.labelMedium,
                color = SteelText,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        items(STARTER_PROMPTS) { prompt ->
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.medium)
                    .clickable { onSelectStarterPrompt(prompt) },
                color = GraphiteSurface.copy(alpha = 0.92f),
                shape = MaterialTheme.shapes.medium,
                border = BorderStroke(1.dp, GraphiteOutlineStrong),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 13.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .width(3.dp)
                            .height(22.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(CrimsonPrimary),
                    )
                    Text(
                        text = prompt,
                        style = MaterialTheme.typography.bodyMedium,
                        color = PlatinumText,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun MessageItemRow(
    message: Message,
    isPlayingAudio: Boolean = false,
    onTogglePlayAudio: (() -> Unit)? = null,
    onSaveToMemory: () -> Unit,
    onRetry: (() -> Unit)?,
    onSendToEdge: (() -> Unit)? = null,
) {
    val isUser = message.role == MessageRole.USER
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start,
    ) {
        Surface(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .then(if (isUser) Modifier.padding(start = 36.dp) else Modifier.padding(end = 16.dp)),
            color = when {
                message.isError -> ErrorContainerDark
                isUser -> GraphiteElevated
                else -> GraphiteSurface
            },
            shape = MaterialTheme.shapes.large,
            border = BorderStroke(
                width = 1.dp,
                color = when {
                    isPlayingAudio -> CrimsonHover
                    message.isError -> ErrorCrimson.copy(alpha = 0.65f)
                    isUser -> CrimsonPrimary.copy(alpha = 0.55f)
                    else -> GraphiteOutlineStrong
                },
            ),
        ) {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = if (isUser) "YOU // INPUT" else "RED'S AI // ${message.reasoningMode.label.uppercase()}",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isUser) CrimsonHover else AshText,
                        )
                        if (isPlayingAudio) {
                            StudioLedBarStrip(activeSegments = 4, totalSegments = 4)
                        }
                    }
                    Text(
                        text = formatRelativeTimestamp(message.createdAt),
                        style = MaterialTheme.typography.labelSmall,
                        color = SteelText,
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                FormattedMessageText(
                    text = message.content,
                    color = if (message.isError) Color(0xFFFFD4D4) else PlatinumText,
                )

                if (!isUser) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        val meta = buildString {
                            if (message.latencyMs != null) {
                                append("${message.latencyMs} ms")
                            }
                            if (message.providerAdapterId == "fallback-tier") {
                                if (isNotEmpty()) append(" · ")
                                append("Fallback tier")
                            }
                        }
                        Text(
                            text = meta,
                            style = MaterialTheme.typography.labelSmall,
                            color = SteelText,
                        )

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (onRetry != null) {
                                TextButton(onClick = onRetry) {
                                    Icon(
                                        imageVector = Icons.Outlined.Refresh,
                                        contentDescription = "Retry",
                                        tint = ErrorCrimson,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Retry", color = ErrorCrimson)
                                }
                            }
                            if (!message.isError && message.content.isNotBlank()) {
                                if (onTogglePlayAudio != null) {
                                    IconButton(
                                        onClick = onTogglePlayAudio,
                                        modifier = Modifier.testTag("play_message_audio_button"),
                                    ) {
                                        Icon(
                                            imageVector = if (isPlayingAudio) {
                                                Icons.Filled.Stop
                                            } else {
                                                Icons.AutoMirrored.Filled.VolumeUp
                                            },
                                            contentDescription = if (isPlayingAudio) {
                                                "Stop response audio"
                                            } else {
                                                "Play response audio"
                                            },
                                            tint = if (isPlayingAudio) CrimsonHover else AshText,
                                            modifier = Modifier.size(20.dp),
                                        )
                                    }
                                }
                                if (onSendToEdge != null) {
                                    IconButton(
                                        onClick = onSendToEdge,
                                        modifier = Modifier.testTag("message_edge_action_button"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Bolt,
                                            contentDescription = "Run Edge Function on message",
                                            tint = CrimsonHover,
                                            modifier = Modifier.size(19.dp),
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = onSaveToMemory,
                                    modifier = Modifier.testTag("save_message_memory_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.BookmarkAdd,
                                        contentDescription = "Save insight to local memory",
                                        tint = AshText,
                                        modifier = Modifier.size(19.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StreamingAssistantBubble(
    streamingText: String,
    mode: ReasoningMode,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(end = 16.dp),
        color = GraphiteSurface,
        shape = MaterialTheme.shapes.large,
        border = BorderStroke(1.dp, CrimsonPrimary.copy(alpha = 0.6f)),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(14.dp),
                    color = CrimsonPrimary,
                    strokeWidth = 2.dp,
                )
                Text(
                    text = "RED'S AI // ${mode.label.uppercase()}",
                    style = MaterialTheme.typography.labelSmall,
                    color = CrimsonHover,
                )
                Spacer(modifier = Modifier.weight(1f))
                StudioLedBarStrip(activeSegments = 4, totalSegments = 4)
            }
            Spacer(modifier = Modifier.height(8.dp))
            AnimatedVisibility(visible = streamingText.isBlank()) {
                Text(
                    text = "Synthesizing response...",
                    style = MaterialTheme.typography.bodyMedium,
                    color = AshText,
                )
            }
            if (streamingText.isNotBlank()) {
                FormattedMessageText(
                    text = streamingText,
                    color = PlatinumText,
                )
            }
        }
    }
}
