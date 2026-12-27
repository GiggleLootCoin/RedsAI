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
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.MovieCreation
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.VolumeOff
import androidx.compose.material.icons.outlined.VolumeUp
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
            .clip(RoundedCornerShape(topStart = 12.dp, bottomStart = 12.dp))
            .clickable {
                if (hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                RedsSoundEngine.playEdgeOpen()
                onOpen()
            }
            .testTag("edge_dock_handle"),
        color = GraphiteElevated.copy(alpha = 0.94f),
        shape = RoundedCornerShape(topStart = 12.dp, bottomStart = 12.dp),
        border = BorderStroke(
            width = 1.dp,
            brush = Brush.verticalGradient(
                colors = listOf(
                    CrimsonPrimary.copy(alpha = glowAlpha),
                    CrimsonHover.copy(alpha = glowAlpha * 0.7f),
                    GraphiteOutlineStrong,
                ),
            ),
        ),
        shadowElevation = 6.dp,
    ) {
        Row(
            modifier = Modifier.padding(start = 6.dp, end = 4.dp, top = 12.dp, bottom = 12.dp),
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
                    .width(3.dp)
                    .height(28.dp)
                    .clip(RoundedCornerShape(1.5.dp))
                    .background(CrimsonPrimary.copy(alpha = glowAlpha)),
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
        containerColor = GraphiteDeep,
        contentColor = PlatinumText,
        modifier = Modifier.testTag("edge_dock_panel"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 620.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.Bolt,
                        contentDescription = null,
                        tint = CrimsonHover,
                        modifier = Modifier.size(22.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = "Edge Functions",
                                style = MaterialTheme.typography.titleLarge,
                                color = PlatinumText,
                            )
                            StudioLedBarStrip(activeSegments = 4, totalSegments = 5)
                        }
                        Text(
                            text = "FX RACK // ONLINE & OFFLINE TRANSFORMS",
                            style = MaterialTheme.typography.labelSmall,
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
                    leadingIcon = {
                        Icon(
                            imageVector = if (soundEnabled) Icons.Outlined.VolumeUp else Icons.Outlined.VolumeOff,
                            contentDescription = "Toggle UI sound",
                            modifier = Modifier.size(16.dp),
                        )
                    },
                    label = { Text(if (soundEnabled) "Sound On" else "Muted") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = CrimsonContainer,
                        selectedLabelColor = PlatinumText,
                    ),
                )
            }

            StudioLaserDivider(accentColor = CrimsonPrimary.copy(alpha = 0.6f))

            // Quick Edge Shortcuts
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (onOpenLiveChat != null) {
                    OutlinedButton(
                        onClick = {
                            RedsSoundEngine.playEdgeOpen()
                            onDismiss()
                            onOpenLiveChat()
                        },
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, CrimsonPrimary.copy(alpha = 0.85f)),
                        modifier = Modifier.testTag("edge_live_chat_button"),
                    ) {
                        Icon(Icons.Filled.GraphicEq, contentDescription = null, tint = CrimsonHover, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Live Chat", color = PlatinumText)
                    }
                }
                OutlinedButton(
                    onClick = {
                        RedsSoundEngine.playTap()
                        onNewDialogue()
                        onDismiss()
                    },
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, GraphiteOutlineStrong),
                ) {
                    Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = CrimsonHover, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("New Dialogue", color = PlatinumText)
                }
                OutlinedButton(
                    onClick = {
                        RedsSoundEngine.playTap()
                        onSendToMotionStudio(edgeInput)
                        onDismiss()
                    },
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, GraphiteOutlineStrong),
                    modifier = Modifier.testTag("edge_send_to_studio"),
                ) {
                    Icon(Icons.Filled.MovieCreation, contentDescription = null, tint = CrimsonHover, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Animate in Studio", color = PlatinumText)
                }
                OutlinedButton(
                    onClick = {
                        RedsSoundEngine.playTap()
                        onDismiss()
                        onReplayIntro()
                    },
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, GraphiteOutlineStrong),
                ) {
                    Text("Replay Intro", color = PlatinumText)
                }
            }

            OutlinedTextField(
                value = edgeInput,
                onValueChange = { edgeInput = it },
                label = { Text("Edge Workspace Input") },
                placeholder = { Text("Paste text, a decision, or an idea to transform...", color = SteelText) },
                minLines = 2,
                maxLines = 5,
                trailingIcon = {
                    Surface(
                        color = Color.Transparent,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(8.dp))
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
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = CrimsonPrimary,
                    unfocusedBorderColor = GraphiteOutline,
                    focusedTextColor = PlatinumText,
                    unfocusedTextColor = PlatinumText,
                    cursorColor = CrimsonPrimary,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("edge_input_field"),
            )

            // Edge Function Trigger Rack
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                EdgeFunctionKind.entries.chunked(2).forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        pair.forEach { kind ->
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .clip(MaterialTheme.shapes.medium)
                                    .clickable(enabled = !isRunning) {
                                        if (hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        RedsSoundEngine.playSend()
                                        onRunEdgeFunction(kind, edgeInput)
                                    }
                                    .testTag("edge_fn_${kind.name.lowercase()}"),
                                color = GraphiteSurface,
                                shape = MaterialTheme.shapes.medium,
                                border = BorderStroke(1.dp, GraphiteOutlineStrong),
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text(
                                        text = kind.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = PlatinumText,
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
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
            }

            AnimatedVisibility(visible = isRunning) {
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth(),
                    color = CrimsonPrimary,
                    trackColor = GraphiteElevated,
                )
            }

            lastResult?.let { res ->
                Surface(
                    color = GraphiteElevated,
                    shape = MaterialTheme.shapes.large,
                    border = BorderStroke(1.dp, CrimsonAuraBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edge_result_card"),
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        val edgeAudioId = "edge_${res.kind.name}"
                        val isPlayingEdge = playingItemId == edgeAudioId
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = res.title,
                                style = MaterialTheme.typography.titleSmall,
                                color = PlatinumText,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = "${if (res.usedCloudEdge) "Cloud Edge" else "Local Edge"} · ${res.latencyMs}ms",
                                style = MaterialTheme.typography.labelSmall,
                                color = EmeraldStatus,
                            )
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
                                        modifier = Modifier.size(19.dp),
                                    )
                                }
                            }
                        }
                        if (isPlayingEdge) {
                            Spacer(modifier = Modifier.height(4.dp))
                            StudioSpectrumEqualizer(barCount = 14, isActive = true, barHeight = 12.dp)
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        FormattedMessageText(
                            text = res.outputText,
                            color = PlatinumText,
                        )
                        if (res.suggestedMemoryContent != null) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Button(
                                onClick = {
                                    RedsSoundEngine.playComplete()
                                    onSaveEdgeMemory(res)
                                },
                                shape = RoundedCornerShape(8.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = CrimsonPrimary),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("edge_save_memory_button"),
                            ) {
                                Icon(Icons.Outlined.BookmarkAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Save Insight to Memory Vault")
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}
