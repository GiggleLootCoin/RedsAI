package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.MovieCreation
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.audio.RedsSoundEngine
import com.example.domain.ai.EdgeFunctionKind
import com.example.domain.ai.EdgeFunctionResult
import com.example.ui.theme.AshText
import com.example.ui.theme.CrimsonAuraBorder
import com.example.ui.theme.CrimsonContainer
import com.example.ui.theme.CrimsonHover
import com.example.ui.theme.CrimsonPrimary
import com.example.ui.theme.EmeraldStatus
import com.example.ui.theme.GraphiteDeep
import com.example.ui.theme.GraphiteElevated
import com.example.ui.theme.GraphiteOutline
import com.example.ui.theme.GraphiteOutlineStrong
import com.example.ui.theme.GraphiteSurface
import com.example.ui.theme.ObsidianChip
import com.example.ui.theme.ObsidianSheet
import com.example.ui.theme.PlatinumText
import com.example.ui.theme.SteelText

/**
 * Right-screen Studio FX Rack Handle that pulls open the Edge Functions & Command Drawer
 * from anywhere in Red's AI.
 */
@Composable
fun EdgeDockHandle(
    onOpen: () -> Unit,
    hapticsEnabled: Boolean,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    val pulseTransition = rememberInfiniteTransition(label = "edge_handle_glow")
    val glowAlpha by pulseTransition.animateFloat(
        initialValue = 0.45f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "edge_glow_alpha",
    )

    Surface(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(topStart = 18.dp, bottomStart = 18.dp))
            .clickable {
                if (hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                RedsSoundEngine.playEdgeOpen()
                onOpen()
            }
            .testTag("edge_dock_handle"),
        color = ObsidianChip,
        shape = RoundedCornerShape(topStart = 18.dp, bottomStart = 18.dp),
        border = BorderStroke(
            width = 1.dp,
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.24f),
                    CrimsonPrimary.copy(alpha = glowAlpha * 0.78f),
                    Color.White.copy(alpha = 0.08f),
                ),
            ),
        ),
        shadowElevation = 10.dp,
    ) {
        Row(
            modifier = Modifier.padding(start = 7.dp, end = 5.dp, top = 14.dp, bottom = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Outlined.ChevronLeft,
                contentDescription = "Open Edge Functions",
                tint = CrimsonHover,
                modifier = Modifier.size(16.dp),
            )
            Box(
                modifier = Modifier
                    .width(2.5.dp)
                    .height(26.dp)
                    .clip(RoundedCornerShape(50))
                    .background(CrimsonHover.copy(alpha = glowAlpha)),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EdgeFunctionsSheet(
    initialInputText: String,
    isRunning: Boolean,
    lastResult: EdgeFunctionResult?,
    soundEnabled: Boolean,
    hapticsEnabled: Boolean,
    onDismiss: () -> Unit,
    onRunEdgeFunction: (EdgeFunctionKind, String) -> Unit,
    onSaveEdgeMemory: (EdgeFunctionResult) -> Unit,
    onSendToMotionStudio: (String) -> Unit,
    onToggleSound: (Boolean) -> Unit,
    onNewDialogue: () -> Unit,
    onReplayIntro: () -> Unit,
    onOpenLiveChat: (() -> Unit)? = null,
    playingItemId: String? = null,
    onTogglePlayAudio: ((String, String) -> Unit)? = null,
) {
    val clipboard = LocalClipboardManager.current
    val haptic = LocalHapticFeedback.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var edgeInput by remember(initialInputText) { mutableStateOf(initialInputText) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = ObsidianSheet,
        contentColor = PlatinumText,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        modifier = Modifier.testTag("edge_dock_panel"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 640.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(CrimsonContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Bolt,
                            contentDescription = null,
                            tint = CrimsonHover,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "Edge Functions",
                            style = MaterialTheme.typography.titleLarge,
                            color = PlatinumText,
                        )
                        Text(
                            text = "Instant cloud & offline transforms",
                            style = MaterialTheme.typography.bodySmall,
                            color = AshText,
                        )
                    }
                }

                FilterChip(
                    selected = soundEnabled,
                    onClick = {
                        val next = !soundEnabled
                        onToggleSound(next)
                        if (next) RedsSoundEngine.playTap()
                    },
                    shape = LuxuryChipShape,
                    border = luxuryChipBorder(selected = soundEnabled),
                    leadingIcon = {
                        Icon(
                            imageVector = if (soundEnabled) Icons.AutoMirrored.Outlined.VolumeUp else Icons.AutoMirrored.Outlined.VolumeOff,
                            contentDescription = "Toggle UI sound",
                            modifier = Modifier.size(16.dp),
                        )
                    },
                    label = { Text(if (soundEnabled) "Sound" else "Muted") },
                    colors = luxuryChipColors(),
                )
            }

            StudioLaserDivider()

            // Quick Edge Shortcuts
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (onOpenLiveChat != null) {
                    LuxurySecondaryButton(
                        onClick = {
                            RedsSoundEngine.playEdgeOpen()
                            onDismiss()
                            onOpenLiveChat()
                        },
                        accentBorder = CrimsonHover.copy(alpha = 0.45f),
                        modifier = Modifier.testTag("edge_live_chat_button"),
                    ) {
                        Icon(Icons.Filled.GraphicEq, contentDescription = null, tint = CrimsonHover, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Live Chat", color = PlatinumText)
                    }
                }
                LuxurySecondaryButton(
                    onClick = {
                        RedsSoundEngine.playTap()
                        onNewDialogue()
                        onDismiss()
                    },
                ) {
                    Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = CrimsonHover, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("New Dialogue", color = PlatinumText)
                }
                LuxurySecondaryButton(
                    onClick = {
                        RedsSoundEngine.playTap()
                        onSendToMotionStudio(edgeInput)
                        onDismiss()
                    },
                    modifier = Modifier.testTag("edge_send_to_studio"),
                ) {
                    Icon(Icons.Filled.MovieCreation, contentDescription = null, tint = CrimsonHover, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Animate", color = PlatinumText)
                }
                LuxurySecondaryButton(
                    onClick = {
                        RedsSoundEngine.playTap()
                        onDismiss()
                        onReplayIntro()
                    },
                ) {
                    Text("Replay Intro", color = PlatinumText)
                }
            }

            OutlinedTextField(
                value = edgeInput,
                onValueChange = { edgeInput = it },
                label = { Text("Workspace Input") },
                placeholder = { Text("Paste text, a decision, or an idea to transform...", color = SteelText) },
                minLines = 2,
                maxLines = 5,
                shape = LuxuryInputShape,
                trailingIcon = {
                    Surface(
                        color = Color.Transparent,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                clipboard.getText()?.text?.let { pasted ->
                                    edgeInput = pasted
                                    RedsSoundEngine.playTap()
                                }
                            },
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(8.dp)) {
                            Icon(
                                imageVector = Icons.Outlined.ContentPaste,
                                contentDescription = "Paste from clipboard",
                                tint = AshText,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                },
                colors = luxuryTextFieldColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("edge_input_field"),
            )

            // Edge Function Trigger Grid
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                EdgeFunctionKind.entries.chunked(2).forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        pair.forEach { kind ->
                            LuxuryGlassCard(
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("edge_fn_${kind.name.lowercase()}"),
                                shape = RoundedCornerShape(18.dp),
                                contentPadding = androidx.compose.foundation.layout.PaddingValues(14.dp),
                                onClick = if (!isRunning) {
                                    {
                                        if (hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        RedsSoundEngine.playSend()
                                        onRunEdgeFunction(kind, edgeInput)
                                    }
                                } else {
                                    null
                                },
                            ) {
                                Text(
                                    text = kind.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = PlatinumText,
                                )
                                Spacer(modifier = Modifier.height(3.dp))
                                Text(
                                    text = kind.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = AshText,
                                )
                            }
                        }
                    }
                }
            }

            AnimatedVisibility(visible = isRunning) {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(RoundedCornerShape(50)),
                    color = CrimsonHover,
                    trackColor = GraphiteElevated,
                )
            }

            lastResult?.let { res ->
                LuxuryGlassCard(
                    highlighted = true,
                    elevated = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edge_result_card"),
                ) {
                    val edgeAudioId = "edge_${res.kind.name}"
                    val isPlayingEdge = playingItemId == edgeAudioId
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = res.title,
                                style = MaterialTheme.typography.titleSmall,
                                color = PlatinumText,
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "${if (res.usedCloudEdge) "Cloud Edge" else "Local Edge"} · ${res.latencyMs} ms",
                                style = MaterialTheme.typography.labelSmall,
                                color = EmeraldStatus,
                            )
                        }
                        if (onTogglePlayAudio != null && res.outputText.isNotBlank()) {
                            IconButton(
                                onClick = { onTogglePlayAudio(edgeAudioId, res.outputText) },
                                modifier = Modifier.testTag("edge_play_audio_button"),
                            ) {
                                Icon(
                                    imageVector = if (isPlayingEdge) {
                                        Icons.Filled.Stop
                                    } else {
                                        Icons.AutoMirrored.Filled.VolumeUp
                                    },
                                    contentDescription = if (isPlayingEdge) {
                                        "Stop Edge audio"
                                    } else {
                                        "Play Edge result audio"
                                    },
                                    tint = if (isPlayingEdge) CrimsonHover else PlatinumText,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    FormattedMessageText(
                        text = res.outputText,
                        color = PlatinumText,
                    )
                    if (res.suggestedMemoryContent != null) {
                        Spacer(modifier = Modifier.height(14.dp))
                        LuxuryPrimaryButton(
                            onClick = {
                                RedsSoundEngine.playComplete()
                                onSaveEdgeMemory(res)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("edge_save_memory_button"),
                        ) {
                            Icon(Icons.Outlined.BookmarkAdd, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Save Insight to Memory", color = Color.White, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}
