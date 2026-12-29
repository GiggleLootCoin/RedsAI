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
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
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
import com.example.ui.components.FormattedMessageText
import com.example.ui.components.LuxuryBadge
import com.example.ui.components.LuxuryChipShape
import com.example.ui.components.LuxuryGlassCard
import com.example.ui.components.LuxuryPrimaryButton
import com.example.ui.components.OfflineLocalBanner
import com.example.ui.components.ProviderStatusChip
import com.example.ui.components.RedsAiEmblem
import com.example.ui.components.StudioAtmosphericBackdrop
import com.example.ui.components.StudioLaserDivider
import com.example.ui.components.StudioSignalLed
import com.example.ui.components.StudioSmartMicPill
import com.example.ui.components.formatRelativeTimestamp
import com.example.ui.components.luxuryChipBorder
import com.example.ui.components.luxuryChipColors
import com.example.ui.components.luxuryTextFieldColors
import com.example.ui.theme.AshText
import com.example.ui.theme.CrimsonContainer
import com.example.ui.theme.CrimsonHover
import com.example.ui.theme.CrimsonPrimary
import com.example.ui.theme.ErrorContainerBottom
import com.example.ui.theme.ErrorContainerDark
import com.example.ui.theme.ErrorCrimson
import com.example.ui.theme.ErrorTextTint
import com.example.ui.theme.GlassSurfaceBottom
import com.example.ui.theme.GlassSurfaceTop
import com.example.ui.theme.GraphiteElevated
import com.example.ui.theme.GraphiteHighest
import com.example.ui.theme.GraphiteOutline
import com.example.ui.theme.HairlineBottom
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.ObsidianButtonMuted
import com.example.ui.theme.ObsidianChrome
import com.example.ui.theme.ObsidianChromeDock
import com.example.ui.theme.ObsidianInputFocused
import com.example.ui.theme.ObsidianSheet
import com.example.ui.theme.PlatinumText
import com.example.ui.theme.RubyGradientEnd
import com.example.ui.theme.RubyGradientStart
import com.example.ui.theme.SilverText
import com.example.ui.theme.SteelText
import com.example.ui.theme.TitaniumSpecularEdge
import com.example.ui.theme.TitaniumSpecularTop
import com.example.ui.theme.UserBubbleBottom
import com.example.ui.theme.UserBubbleTop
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
            // Frosted Flagship Header
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = ObsidianChrome,
                shadowElevation = 4.dp,
            ) {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RedsAiEmblem(size = 40.dp, glow = true)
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
                                text = "${preferences.reasoningMode.label} · Local Vault",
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
                            Spacer(modifier = Modifier.width(8.dp))
                            Surface(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(50))
                                    .clickable(onClick = onOpenLiveChat)
                                    .testTag("live_chat_button"),
                                color = Color.Transparent,
                                shape = RoundedCornerShape(50),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.2f)),
                                shadowElevation = 4.dp,
                            ) {
                                Row(
                                    modifier = Modifier
                                        .background(Brush.verticalGradient(listOf(RubyGradientStart, CrimsonPrimary, RubyGradientEnd)))
                                        .padding(horizontal = 13.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.GraphicEq,
                                        contentDescription = "Live Chat",
                                        tint = Color.White,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(
                                        text = "Live",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = Color.White,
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
                                tint = SilverText,
                                modifier = Modifier.size(21.dp),
                            )
                        }
                    }
                    StudioLaserDivider()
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

            // Floating Frosted Composer Dock
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = ObsidianChromeDock,
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    StudioLaserDivider()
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
                                    shape = LuxuryChipShape,
                                    border = luxuryChipBorder(selected = selected),
                                    label = {
                                        Text(
                                            text = mode.label,
                                            style = MaterialTheme.typography.labelMedium,
                                        )
                                    },
                                    colors = luxuryChipColors(),
                                    modifier = Modifier.testTag("mode_chip_${mode.name.lowercase()}"),
                                )
                            }
                            if (onToggleAutoSpeak != null) {
                                val autoRead = preferences.autoSpeakResponses
                                FilterChip(
                                    selected = autoRead,
                                    onClick = { onToggleAutoSpeak(!autoRead) },
                                    shape = LuxuryChipShape,
                                    border = luxuryChipBorder(selected = autoRead),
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
                                    colors = luxuryChipColors(),
                                    modifier = Modifier.testTag("composer_auto_speak_chip"),
                                )
                            }
                            if (onToggleWebSearch != null) {
                                FilterChip(
                                    selected = isWebSearchEnabled,
                                    onClick = onToggleWebSearch,
                                    shape = LuxuryChipShape,
                                    border = luxuryChipBorder(selected = isWebSearchEnabled),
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
                                    colors = luxuryChipColors(),
                                    modifier = Modifier.testTag("composer_web_search_chip"),
                                )
                            }
                            if (preferences.includeMemoryContext && (memoryCount > 0 || projectCount > 0)) {
                                LuxuryBadge(
                                    text = "$memoryCount memories · $projectCount projects",
                                    accentColor = AshText,
                                )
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
                                        color = ObsidianInputFocused,
                                        shape = RoundedCornerShape(14.dp),
                                        border = BorderStroke(1.dp, CrimsonPrimary.copy(alpha = 0.52f)),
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
                                                    .clip(RoundedCornerShape(10.dp)),
                                            )
                                            Text(
                                                text = "Photo attached",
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
                                        color = CrimsonContainer,
                                        shape = RoundedCornerShape(50),
                                        border = BorderStroke(1.dp, CrimsonHover.copy(alpha = 0.55f)),
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            StudioSignalLed(color = CrimsonHover, pulse = true, size = 6.dp)
                                            Text(
                                                text = dictationStatus.ifBlank { "Listening on working mic…" },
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
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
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
                                            attachedPhotoUri != null -> "Ask about this photo…"
                                            isWebSearchEnabled -> "Ask anything with live web search…"
                                            else -> "Message Red's AI…"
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
                                shape = RoundedCornerShape(24.dp),
                                colors = luxuryTextFieldColors(),
                            )

                            if (onToggleDictation != null && !chatState.isStreaming) {
                                Surface(
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .size(48.dp)
                                        .clip(RoundedCornerShape(50))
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
                                    color = if (isDictating) CrimsonContainer else ObsidianInputFocused,
                                    shape = RoundedCornerShape(50),
                                    border = BorderStroke(
                                        1.dp,
                                        if (isDictating) CrimsonPrimary.copy(alpha = 0.85f) else TitaniumSpecularEdge,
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
                                        .clip(RoundedCornerShape(50))
                                        .clickable(onClick = onStopStreaming)
                                        .testTag("stop_streaming_button"),
                                    color = GraphiteHighest,
                                    shape = RoundedCornerShape(50),
                                    border = BorderStroke(1.dp, CrimsonHover.copy(alpha = 0.75f)),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Outlined.StopCircle,
                                            contentDescription = "Stop generating",
                                            tint = CrimsonHover,
                                            modifier = Modifier.size(23.dp),
                                        )
                                    }
                                }
                            } else {
                                val canSend = draftPrompt.isNotBlank() || attachedPhotoUri != null
                                Surface(
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .size(48.dp)
                                        .clip(RoundedCornerShape(50))
                                        .clickable(enabled = canSend) {
                                            val toSend = draftPrompt
                                            draftPrompt = ""
                                            onSendMessage(toSend)
                                        }
                                        .testTag("send_message_button"),
                                    color = Color.Transparent,
                                    shape = RoundedCornerShape(50),
                                    border = BorderStroke(
                                        1.dp,
                                        if (canSend) Color.White.copy(alpha = 0.22f) else TitaniumSpecularEdge,
                                    ),
                                ) {
                                    Box(
                                        modifier = Modifier.background(
                                            if (canSend) {
                                                Brush.verticalGradient(listOf(RubyGradientStart, CrimsonPrimary, RubyGradientEnd))
                                            } else {
                                                Brush.verticalGradient(listOf(GraphiteElevated, GraphiteElevated))
                                            },
                                        ),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.Send,
                                            contentDescription = stringResource(id = R.string.send_message),
                                            tint = if (canSend) Color.White else SteelText,
                                            modifier = Modifier.size(20.dp),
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
                color = ObsidianSheet,
                shape = RoundedCornerShape(28.dp),
                border = BorderStroke(
                    width = 1.dp,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            TitaniumSpecularTop,
                            TitaniumSpecularEdge,
                            HairlineBottom,
                        ),
                    ),
                ),
                shadowElevation = 16.dp,
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(244.dp),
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
                                        ObsidianBlack.copy(alpha = 0.28f),
                                        ObsidianBlack.copy(alpha = 0.68f),
                                        ObsidianBlack.copy(alpha = 0.94f),
                                    ),
                                ),
                            ),
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(22.dp),
                        verticalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            RedsAiEmblem(size = 44.dp, glow = true)
                            Surface(
                                color = ObsidianBlack.copy(alpha = 0.68f),
                                shape = RoundedCornerShape(50),
                                border = BorderStroke(1.dp, CrimsonPrimary.copy(alpha = 0.58f)),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(5.dp)
                                            .clip(CircleShape)
                                            .background(CrimsonHover),
                                    )
                                    Text(
                                        text = "Personal AI Studio",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = PlatinumText,
                                    )
                                }
                            }
                        }

                        Column {
                            Text(
                                text = "Red's AI",
                                style = MaterialTheme.typography.displaySmall,
                                color = PlatinumText,
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Clear thinking, natural voice, live search & lasting memory.",
                                style = MaterialTheme.typography.bodySmall,
                                color = SilverText.copy(alpha = 0.88f),
                            )
                            Spacer(modifier = Modifier.height(14.dp))
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                            ) {
                                if (onOpenLiveChat != null) {
                                    LuxuryPrimaryButton(
                                        onClick = onOpenLiveChat,
                                        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
                                        modifier = Modifier.testTag("welcome_live_chat_button"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.GraphicEq,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(17.dp),
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Live Chat", color = Color.White, style = MaterialTheme.typography.labelLarge)
                                    }
                                }
                                if (onAttachPhotoClick != null) {
                                    Surface(
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .height(48.dp)
                                            .clip(RoundedCornerShape(50))
                                            .clickable(onClick = onAttachPhotoClick),
                                        color = ObsidianButtonMuted,
                                        shape = RoundedCornerShape(50),
                                        border = BorderStroke(1.dp, TitaniumSpecularEdge),
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 15.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.AddPhotoAlternate,
                                                contentDescription = null,
                                                tint = CrimsonHover,
                                                modifier = Modifier.size(17.dp),
                                            )
                                            Text("Photo", style = MaterialTheme.typography.labelLarge, color = PlatinumText)
                                        }
                                    }
                                }
                                if (onEnableWebSearchClick != null) {
                                    Surface(
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .height(48.dp)
                                            .clip(RoundedCornerShape(50))
                                            .clickable(onClick = onEnableWebSearchClick),
                                        color = ObsidianButtonMuted,
                                        shape = RoundedCornerShape(50),
                                        border = BorderStroke(1.dp, TitaniumSpecularEdge),
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 15.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.Public,
                                                contentDescription = null,
                                                tint = CrimsonHover,
                                                modifier = Modifier.size(17.dp),
                                            )
                                            Text("Web Search", style = MaterialTheme.typography.labelLarge, color = PlatinumText)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            LuxuryGlassCard(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(18.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(CrimsonContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Psychology,
                            contentDescription = null,
                            tint = CrimsonHover,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${preferences.reasoningMode.label} Mode",
                            style = MaterialTheme.typography.titleSmall,
                            color = PlatinumText,
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "${preferences.reasoningMode.subtitle}. $memoryCount memories and $projectCount projects saved locally.",
                            style = MaterialTheme.typography.bodySmall,
                            color = AshText,
                        )
                    }
                }
            }
        }

        item {
            Text(
                text = "Try asking",
                style = MaterialTheme.typography.labelLarge,
                color = AshText,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 2.dp),
            )
        }

        items(STARTER_PROMPTS) { prompt ->
            LuxuryGlassCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                onClick = { onSelectStarterPrompt(prompt) },
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(RoundedCornerShape(50))
                            .background(CrimsonHover),
                    )
                    Text(
                        text = prompt,
                        style = MaterialTheme.typography.bodyMedium,
                        color = PlatinumText,
                        modifier = Modifier.weight(1f),
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ArrowForward,
                        contentDescription = null,
                        tint = SteelText,
                        modifier = Modifier.size(16.dp),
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
    val bubbleShape = if (isUser) {
        RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp, bottomStart = 22.dp, bottomEnd = 6.dp)
    } else {
        RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp, bottomStart = 6.dp, bottomEnd = 22.dp)
    }
    val bubbleBrush = when {
        message.isError -> Brush.verticalGradient(listOf(ErrorContainerDark, ErrorContainerBottom))
        isUser -> Brush.verticalGradient(listOf(UserBubbleTop, UserBubbleBottom))
        else -> Brush.verticalGradient(listOf(GlassSurfaceTop, GlassSurfaceBottom))
    }
    val bubbleBorder = when {
        isPlayingAudio -> Brush.verticalGradient(listOf(CrimsonHover, CrimsonPrimary.copy(alpha = 0.45f)))
        message.isError -> Brush.verticalGradient(listOf(ErrorCrimson.copy(alpha = 0.68f), ErrorCrimson.copy(alpha = 0.22f)))
        isUser -> Brush.verticalGradient(listOf(CrimsonPrimary.copy(alpha = 0.56f), CrimsonPrimary.copy(alpha = 0.16f)))
        else -> Brush.verticalGradient(listOf(TitaniumSpecularTop, TitaniumSpecularEdge, HairlineBottom))
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start,
    ) {
        Surface(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .then(if (isUser) Modifier.padding(start = 40.dp) else Modifier.padding(end = 16.dp)),
            color = Color.Transparent,
            shape = bubbleShape,
            border = BorderStroke(width = 1.dp, brush = bubbleBorder),
        ) {
            Column(
                modifier = Modifier
                    .background(bubbleBrush)
                    .padding(horizontal = 16.dp, vertical = 13.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = if (isUser) "You" else "Red's AI · ${message.reasoningMode.label}",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isUser) CrimsonHover else AshText,
                    )
                    Text(
                        text = formatRelativeTimestamp(message.createdAt),
                        style = MaterialTheme.typography.labelSmall,
                        color = SteelText,
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                FormattedMessageText(
                    text = message.content,
                    color = if (message.isError) ErrorTextTint else PlatinumText,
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
                                append("Fallback")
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
    LuxuryGlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(end = 16.dp),
        highlighted = true,
        shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp, bottomStart = 6.dp, bottomEnd = 22.dp),
        contentPadding = PaddingValues(16.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            CircularProgressIndicator(
                modifier = Modifier.size(14.dp),
                color = CrimsonHover,
                strokeWidth = 2.dp,
            )
            Text(
                text = "Red's AI · ${mode.label}",
                style = MaterialTheme.typography.labelSmall,
                color = CrimsonHover,
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        AnimatedVisibility(visible = streamingText.isBlank()) {
            Text(
                text = "Thinking…",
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
