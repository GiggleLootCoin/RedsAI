package com.example.ui.screens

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
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.outlined.AddComment
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.StopCircle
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.Conversation
import com.example.domain.model.Message
import com.example.domain.model.MessageRole
import com.example.domain.model.ProviderCapability
import com.example.domain.model.ProviderHealth
import com.example.domain.model.ProviderStatus
import com.example.domain.model.ReasoningMode
import com.example.domain.model.UserPreferences
import com.example.ui.components.FormattedMessageText
import com.example.ui.components.OfflineLocalBanner
import com.example.ui.components.ProviderStatusChip
import com.example.ui.components.RedsAiEmblem
import com.example.ui.components.formatRelativeTimestamp
import com.example.ui.theme.AshText
import com.example.ui.theme.CrimsonContainer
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
    modifier: Modifier = Modifier,
) {
    var draftPrompt by rememberSaveable { mutableStateOf("") }
    val listState = rememberLazyListState()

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

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBlack)
            .imePadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Top Conversation Header
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = GraphiteDeep,
            border = BorderStroke(
                width = 1.dp,
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0x28FFFFFF), GraphiteOutline),
                ),
            ),
            shadowElevation = 4.dp,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RedsAiEmblem(size = 36.dp)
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
                        text = "${preferences.reasoningMode.label} · Local-First",
                        style = MaterialTheme.typography.labelSmall,
                        color = AshText,
                    )
                }

                ProviderStatusChip(
                    health = dialogueProvider?.health ?: if (isOnline) ProviderHealth.READY else ProviderHealth.OFFLINE,
                    label = dialogueProvider?.health?.label ?: if (isOnline) "Ready" else "Offline",
                    onClick = onOpenSystemDiagnostics,
                    modifier = Modifier.testTag("provider_status_chip"),
                )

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

        // Composer area
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = GraphiteDeep,
            border = BorderStroke(1.dp, GraphiteOutline),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Column(modifier = Modifier.widthIn(max = 820.dp)) {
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
                        if (preferences.includeMemoryContext && (memoryCount > 0 || projectCount > 0)) {
                            Surface(
                                color = GraphiteElevated,
                                shape = RoundedCornerShape(16.dp),
                                border = BorderStroke(1.dp, GraphiteOutline),
                            ) {
                                Text(
                                    text = "$memoryCount memories · $projectCount projects",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = AshText,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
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
                        OutlinedTextField(
                            value = draftPrompt,
                            onValueChange = { draftPrompt = it },
                            placeholder = {
                                Text(
                                    text = "Think with Red's AI...",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = SteelText,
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
                                    if (draftPrompt.isNotBlank() && !chatState.isStreaming) {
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

                        if (chatState.isStreaming) {
                            Surface(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(52.dp)
                                    .clip(CircleShape)
                                    .clickable(onClick = onStopStreaming)
                                    .testTag("stop_streaming_button"),
                                color = GraphiteHighest,
                                shape = CircleShape,
                                border = BorderStroke(1.dp, CrimsonPrimary),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Outlined.StopCircle,
                                        contentDescription = "Stop generating",
                                        tint = CrimsonPrimary,
                                        modifier = Modifier.size(24.dp),
                                    )
                                }
                            }
                        } else {
                            val canSend = draftPrompt.isNotBlank()
                            Surface(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(52.dp)
                                    .clip(CircleShape)
                                    .clickable(enabled = canSend) {
                                        val toSend = draftPrompt
                                        draftPrompt = ""
                                        onSendMessage(toSend)
                                    }
                                    .testTag("send_message_button"),
                                color = if (canSend) CrimsonPrimary else GraphiteElevated,
                                shape = CircleShape,
                                border = BorderStroke(
                                    1.dp,
                                    if (canSend) CrimsonPrimary else GraphiteOutline,
                                ),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.Send,
                                        contentDescription = stringResource(id = R.string.send_message),
                                        tint = if (canSend) Color.White else SteelText,
                                        modifier = Modifier.size(22.dp),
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
private fun WelcomeDialogueView(
    preferences: UserPreferences,
    memoryCount: Int,
    projectCount: Int,
    onSelectReasoningMode: (ReasoningMode) -> Unit,
    onSelectStarterPrompt: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 28.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        item {
            Spacer(modifier = Modifier.height(12.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .drawBehind {
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    CrimsonPrimary.copy(alpha = 0.16f),
                                    Color.Transparent,
                                ),
                                center = Offset(size.width / 2f, size.height * 0.35f),
                                radius = size.minDimension * 0.72f,
                            ),
                        )
                    },
                contentAlignment = Alignment.Center,
            ) {
                RedsAiEmblem(size = 92.dp, glow = true)
            }
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "Red's AI",
                style = MaterialTheme.typography.displaySmall,
                color = PlatinumText,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = stringResource(id = R.string.brand_tagline),
                style = MaterialTheme.typography.labelSmall,
                color = CrimsonPrimary,
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "An independent personal companion built for clear reasoning, honest perspective, and local-first memory.",
                style = MaterialTheme.typography.bodyMedium,
                color = AshText,
            )
        }

        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = GraphiteSurface,
                shape = MaterialTheme.shapes.large,
                border = BorderStroke(1.dp, GraphiteOutline),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Outlined.Psychology,
                            contentDescription = null,
                            tint = CrimsonPrimary,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Active Posture: ${preferences.reasoningMode.label}",
                            style = MaterialTheme.typography.titleSmall,
                            color = PlatinumText,
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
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
                text = "SUGGESTED STARTING POINTS",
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
                color = GraphiteSurface,
                shape = MaterialTheme.shapes.medium,
                border = BorderStroke(1.dp, GraphiteOutline),
            ) {
                Text(
                    text = prompt,
                    style = MaterialTheme.typography.bodyMedium,
                    color = PlatinumText,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                )
            }
        }
    }
}

@Composable
private fun MessageItemRow(
    message: Message,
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
                    message.isError -> ErrorCrimson.copy(alpha = 0.6f)
                    isUser -> CrimsonPrimary.copy(alpha = 0.45f)
                    else -> GraphiteOutline
                },
            ),
        ) {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = if (isUser) "YOU" else "RED'S AI · ${message.reasoningMode.label.uppercase()}",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isUser) CrimsonPrimary else AshText,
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
                                if (onSendToEdge != null) {
                                    IconButton(
                                        onClick = onSendToEdge,
                                        modifier = Modifier.testTag("message_edge_action_button"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Bolt,
                                            contentDescription = "Run Edge Function on message",
                                            tint = CrimsonPrimary,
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
        border = BorderStroke(1.dp, CrimsonPrimary.copy(alpha = 0.4f)),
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
                    text = "RED'S AI · ${mode.label.uppercase()}",
                    style = MaterialTheme.typography.labelSmall,
                    color = CrimsonPrimary,
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            AnimatedVisibility(visible = streamingText.isBlank()) {
                Text(
                    text = "Reasoning carefully...",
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
