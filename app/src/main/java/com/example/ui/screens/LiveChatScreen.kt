package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.outlined.PanTool
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.core.audio.SmartMicState
import com.example.data.ai.LiveChatUiState
import com.example.data.ai.LiveEngineTier
import com.example.data.ai.LiveTranscriptEntry
import com.example.data.ai.LiveVoicePhase
import com.example.domain.model.LiveVoicePersona
import com.example.domain.model.MessageRole
import com.example.ui.components.StudioAtmosphericBackdrop
import com.example.ui.components.StudioLaserDivider
import com.example.ui.components.StudioLedBarStrip
import com.example.ui.components.StudioSignalLed
import com.example.ui.components.StudioSmartMicPill
import com.example.ui.components.RedsAiEmblem
import com.example.ui.theme.AmberStatus
import com.example.ui.theme.AshText
import com.example.ui.theme.CrimsonAuraBorder
import com.example.ui.theme.CrimsonContainer
import com.example.ui.theme.CrimsonDeep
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
import com.example.ui.theme.TitaniumSpecularTop
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun LiveChatScreen(
    liveState: LiveChatUiState,
    selectedPersona: LiveVoicePersona,
    hapticsEnabled: Boolean,
    onRequestMicPermission: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onInterrupt: () -> Unit,
    onCheckIn: () -> Unit,
    onBeginListen: () -> Unit,
    onToggleHandsFree: (Boolean) -> Unit,
    onSelectPersona: (LiveVoicePersona) -> Unit,
    onSendTypedTurn: (String) -> Unit,
    onClose: () -> Unit,
    playingEntryId: String? = null,
    onTogglePlayEntry: ((LiveTranscriptEntry) -> Unit)? = null,
    smartMicState: SmartMicState? = null,
    onScanWorkingMic: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    var draftSpeechText by rememberSaveable { mutableStateOf("") }
    val listState = rememberLazyListState()

    LaunchedEffect(liveState.liveTranscript.size, liveState.streamingReply.length) {
        val count = liveState.liveTranscript.size + if (liveState.streamingReply.isNotBlank()) 1 else 0
        if (count > 0) {
            listState.animateScrollToItem(count - 1)
        }
    }

    val tierColor = when (liveState.activeTier) {
        LiveEngineTier.GEMINI_DUPLEX_LIVE -> EmeraldStatus
        LiveEngineTier.ADAPTIVE_STREAM_VOICE -> CrimsonHover
        LiveEngineTier.OFFLINE_COMPANION_VOICE -> AmberStatus
    }

    val activeSpectrum = liveState.phase == LiveVoicePhase.SPEAKING ||
        liveState.phase == LiveVoicePhase.LISTENING ||
        liveState.phase == LiveVoicePhase.THINKING ||
        playingEntryId != null

    StudioAtmosphericBackdrop(
        modifier = modifier
            .fillMaxSize()
            .imePadding()
            .testTag("live_chat_screen"),
        intensity = if (activeSpectrum) 1.3f else 0.9f,
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val compactVertical = maxHeight < 620.dp
            val orbSize = if (compactVertical) 86.dp else 132.dp

            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                // Dedicated Live Window Console Header
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = GraphiteDeep.copy(alpha = 0.96f),
                    border = BorderStroke(
                        1.dp,
                        Brush.verticalGradient(colors = listOf(TitaniumSpecularTop, GraphiteOutline)),
                    ),
                    shadowElevation = 6.dp,
                ) {
                    Column {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = if (compactVertical) 6.dp else 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RedsAiEmblem(size = if (compactVertical) 28.dp else 36.dp, glow = true)
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(
                                        text = "Red's Live Voice",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = PlatinumText,
                                    )
                                    Surface(
                                        color = CrimsonContainer,
                                        shape = RoundedCornerShape(4.dp),
                                        border = BorderStroke(1.dp, CrimsonPrimary.copy(alpha = 0.7f)),
                                    ) {
                                        Text(
                                            text = "LIVE DECK",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = PlatinumText,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(2.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    StudioSignalLed(
                                        color = tierColor,
                                        pulse = !liveState.isPaused,
                                        size = 6.dp,
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "${liveState.activeTier.label.uppercase()} · ${liveState.phase.label.uppercase()}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = AshText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            if (!compactVertical) {
                                StudioLedBarStrip(
                                    activeSegments = if (activeSpectrum) 5 else 2,
                                    totalSegments = 6,
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                            }
                            IconButton(
                                onClick = onClose,
                                modifier = Modifier.testTag("live_close_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = "Exit Live Chat",
                                    tint = PlatinumText,
                                )
                            }
                        }
                        StudioLaserDivider(accentColor = CrimsonPrimary)
                    }
                }

                // Voice Persona & Hands-Free Channel Strips
                Row(
                    modifier = Modifier
                        .widthIn(max = 820.dp)
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = if (compactVertical) 2.dp else 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (smartMicState != null) {
                        StudioSmartMicPill(
                            micState = smartMicState,
                            onClick = { onScanWorkingMic?.invoke() },
                            modifier = Modifier.testTag("live_smart_mic_pill"),
                        )
                    }
                    LiveVoicePersona.entries.forEach { persona ->
                        val selected = persona == selectedPersona
                        FilterChip(
                            selected = selected,
                            onClick = { onSelectPersona(persona) },
                            label = { Text(persona.label, style = MaterialTheme.typography.labelSmall) },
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
                            modifier = Modifier.testTag("voice_persona_${persona.name.lowercase()}"),
                        )
                    }
                    FilterChip(
                        selected = liveState.isHandsFreeLoop,
                        onClick = { onToggleHandsFree(!liveState.isHandsFreeLoop) },
                        leadingIcon = {
                            Icon(
                                imageVector = if (liveState.isHandsFreeLoop) Icons.Filled.Mic else Icons.Filled.MicOff,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                        },
                        label = {
                            Text(
                                text = if (liveState.isHandsFreeLoop) "Hands-Free" else "Tap-to-Talk",
                                style = MaterialTheme.typography.labelSmall,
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
                            selected = liveState.isHandsFreeLoop,
                            borderColor = GraphiteOutline,
                            selectedBorderColor = CrimsonPrimary,
                        ),
                        modifier = Modifier.testTag("live_handsfree_chip"),
                    )
                }

                // Non-blocking Mic Permission Rack Alert
                AnimatedVisibility(visible = !liveState.hasMicPermission) {
                    Surface(
                        modifier = Modifier
                            .widthIn(max = 820.dp)
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                        color = GraphiteElevated,
                        shape = MaterialTheme.shapes.medium,
                        border = BorderStroke(1.dp, CrimsonAuraBorder),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                                Text(
                                    text = "Hands-free mic optional · Red speaks & remembers either way",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = PlatinumText,
                                )
                                Text(
                                    text = "Grant microphone access for real-time voice or type naturally below.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = AshText,
                                )
                            }
                            Button(
                                onClick = onRequestMicPermission,
                                colors = ButtonDefaults.buttonColors(containerColor = CrimsonPrimary),
                                modifier = Modifier.testTag("live_grant_mic_button"),
                            ) {
                                Text("Enable Mic")
                            }
                        }
                    }
                }

                // Interactive Studio Harmonic Reactor Core Orb
                Box(
                    modifier = Modifier
                        .padding(vertical = if (compactVertical) 2.dp else 4.dp)
                        .size(orbSize)
                        .clip(CircleShape)
                        .clickable {
                            if (hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            when {
                                liveState.isPaused -> onResume()
                                liveState.phase == LiveVoicePhase.SPEAKING || liveState.phase == LiveVoicePhase.THINKING -> onInterrupt()
                                else -> onBeginListen()
                            }
                        }
                        .testTag("live_voice_orb"),
                    contentAlignment = Alignment.Center,
                ) {
                    StudioSubBassReactorOrb(
                        phase = liveState.phase,
                        energy = liveState.audioEnergy,
                        modifier = Modifier.fillMaxSize(),
                    )
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = when (liveState.phase) {
                                LiveVoicePhase.PAUSED -> Icons.Filled.Pause
                                LiveVoicePhase.SPEAKING -> Icons.Filled.GraphicEq
                                LiveVoicePhase.LISTENING -> Icons.Filled.Mic
                                else -> Icons.Filled.RecordVoiceOver
                            },
                            contentDescription = liveState.phase.label,
                            tint = PlatinumText,
                            modifier = Modifier.size(if (compactVertical) 22.dp else 28.dp),
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = when {
                                liveState.isPaused -> "Tap to Resume"
                                liveState.phase == LiveVoicePhase.SPEAKING -> "Tap to Interrupt"
                                liveState.phase == LiveVoicePhase.LISTENING -> "Listening..."
                                else -> "Tap to Speak"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = PlatinumText,
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .widthIn(max = 820.dp)
                        .padding(horizontal = 20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    StudioSignalLed(
                        color = if (activeSpectrum) CrimsonHover else EmeraldStatus,
                        pulse = activeSpectrum,
                        size = 8.dp,
                    )
                    Text(
                        text = liveState.statusDetail,
                        style = MaterialTheme.typography.bodySmall,
                        color = AshText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Spacer(modifier = Modifier.height(if (compactVertical) 4.dp else 8.dp))

                // Studio Console Transport Deck: Pause/Resume, Interrupt, Chime In
                Row(
                    modifier = Modifier
                        .widthIn(max = 820.dp)
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                ) {
                    OutlinedButton(
                        onClick = {
                            if (hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            if (liveState.isPaused) onResume() else onPause()
                        },
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, if (liveState.isPaused) EmeraldStatus else GraphiteOutlineStrong),
                        modifier = Modifier.testTag("live_pause_button"),
                    ) {
                        Icon(
                            imageVector = if (liveState.isPaused) Icons.Filled.PlayArrow else Icons.Filled.Pause,
                            contentDescription = null,
                            tint = if (liveState.isPaused) EmeraldStatus else PlatinumText,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (liveState.isPaused) "Resume" else "Pause",
                            color = if (liveState.isPaused) EmeraldStatus else PlatinumText,
                        )
                    }

                    Button(
                        onClick = {
                            if (hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onInterrupt()
                        },
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = CrimsonContainer,
                            contentColor = PlatinumText,
                        ),
                        border = BorderStroke(1.dp, CrimsonPrimary),
                        modifier = Modifier.testTag("live_interrupt_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.PanTool,
                            contentDescription = null,
                            tint = CrimsonHover,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Interrupt")
                    }

                    OutlinedButton(
                        onClick = onCheckIn,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, GraphiteOutlineStrong),
                        modifier = Modifier.testTag("live_checkin_button"),
                    ) {
                        Text("Chime In", color = PlatinumText)
                    }
                }

                Spacer(modifier = Modifier.height(if (compactVertical) 4.dp else 8.dp))

                // Real-Time Studio Feed Transcript
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .weight(1f)
                        .widthIn(max = 820.dp)
                        .fillMaxWidth()
                        .testTag("live_transcript_list"),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (liveState.liveTranscript.isEmpty() && liveState.streamingReply.isBlank()) {
                        item {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                color = GraphiteSurface.copy(alpha = 0.92f),
                                shape = MaterialTheme.shapes.large,
                                border = BorderStroke(1.dp, GraphiteOutlineStrong),
                            ) {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        StudioSignalLed(color = CrimsonHover, size = 7.dp)
                                        Text(
                                            text = "VOCAL BOOTH ONLINE // PERSISTENT MEMORY",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = CrimsonHover,
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = "Start speaking or type a thought below. Red remembers past conversations, pauses naturally on command, and adapts cleanly even offline.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = AshText,
                                    )
                                }
                            }
                        }
                    } else {
                        items(liveState.liveTranscript, key = { it.id }) { entry ->
                            LiveTranscriptBubble(
                                entry = entry,
                                isPlayingAudio = playingEntryId == entry.id,
                                onTogglePlay = if (onTogglePlayEntry != null && entry.role == MessageRole.ASSISTANT && entry.text.isNotBlank()) {
                                    { onTogglePlayEntry(entry) }
                                } else {
                                    null
                                },
                            )
                        }
                        if (liveState.partialUserSpeech.isNotBlank()) {
                            item(key = "live_partial_user") {
                                LiveTranscriptBubble(
                                    LiveTranscriptEntry(
                                        id = "partial",
                                        role = MessageRole.USER,
                                        text = "${liveState.partialUserSpeech}...",
                                        timestamp = System.currentTimeMillis(),
                                    ),
                                )
                            }
                        }
                        if (liveState.streamingReply.isNotBlank()) {
                            item(key = "live_streaming_reply") {
                                LiveTranscriptBubble(
                                    LiveTranscriptEntry(
                                        id = "streaming",
                                        role = MessageRole.ASSISTANT,
                                        text = liveState.streamingReply,
                                        timestamp = System.currentTimeMillis(),
                                    ),
                                )
                            }
                        }
                    }
                }

                // Industrial Bottom Live Composer Console
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = GraphiteDeep.copy(alpha = 0.96f),
                    border = BorderStroke(1.dp, GraphiteOutlineStrong),
                ) {
                    Column {
                        StudioLaserDivider(accentColor = CrimsonPrimary.copy(alpha = 0.5f))
                        Row(
                            modifier = Modifier
                                .widthIn(max = 820.dp)
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedTextField(
                                value = draftSpeechText,
                                onValueChange = { draftSpeechText = it },
                                placeholder = {
                                    Text("Speak freely or type mid-conversation...", color = SteelText)
                                },
                                maxLines = 3,
                                keyboardOptions = KeyboardOptions(
                                    capitalization = KeyboardCapitalization.Sentences,
                                    imeAction = ImeAction.Send,
                                ),
                                keyboardActions = KeyboardActions(
                                    onSend = {
                                        if (draftSpeechText.isNotBlank()) {
                                            val txt = draftSpeechText
                                            draftSpeechText = ""
                                            onSendTypedTurn(txt)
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
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("live_text_input"),
                            )
                            val canSend = draftSpeechText.isNotBlank()
                            Surface(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(50.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable(enabled = canSend) {
                                        val txt = draftSpeechText
                                        draftSpeechText = ""
                                        onSendTypedTurn(txt)
                                    }
                                    .testTag("live_send_button"),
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
                                        contentDescription = "Send to Live Voice",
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

@Composable
private fun LiveTranscriptBubble(
    entry: LiveTranscriptEntry,
    isPlayingAudio: Boolean = false,
    onTogglePlay: (() -> Unit)? = null,
) {
    val isUser = entry.role == MessageRole.USER
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start,
    ) {
        Surface(
            modifier = Modifier.widthIn(max = 640.dp),
            color = if (isUser) GraphiteElevated else GraphiteSurface,
            shape = MaterialTheme.shapes.large,
            border = BorderStroke(
                width = 1.dp,
                color = when {
                    isPlayingAudio -> CrimsonHover
                    isUser -> CrimsonPrimary.copy(alpha = 0.55f)
                    else -> GraphiteOutlineStrong
                },
            ),
        ) {
            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = if (isUser) "YOU // MIC" else "RED'S AI // VOICE",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isUser) CrimsonHover else AshText,
                    )
                    StudioLedBarStrip(
                        activeSegments = if (isPlayingAudio) 4 else if (isUser) 3 else 4,
                        totalSegments = 4,
                    )
                    if (onTogglePlay != null) {
                        IconButton(
                            onClick = onTogglePlay,
                            modifier = Modifier.testTag("live_replay_audio_button"),
                        ) {
                            Icon(
                                imageVector = if (isPlayingAudio) Icons.Filled.Stop else Icons.AutoMirrored.Filled.VolumeUp,
                                contentDescription = if (isPlayingAudio) "Stop playback" else "Replay spoken response",
                                tint = if (isPlayingAudio) CrimsonPrimary else AshText,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = entry.text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = PlatinumText,
                )
            }
        }
    }
}

@Composable
private fun StudioSubBassReactorOrb(
    phase: LiveVoicePhase,
    energy: Float,
    modifier: Modifier = Modifier,
) {
    val transition = rememberInfiniteTransition(label = "studio_live_reactor")
    val phaseAngle by transition.animateFloat(
        initialValue = 0f,
        targetValue = (PI * 2.0).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (phase) {
                    LiveVoicePhase.SPEAKING -> 920
                    LiveVoicePhase.LISTENING -> 1400
                    LiveVoicePhase.THINKING -> 1100
                    LiveVoicePhase.PAUSED -> 3800
                    else -> 2400
                },
                easing = FastOutSlowInEasing,
            ),
            repeatMode = RepeatMode.Restart,
        ),
        label = "reactor_phase",
    )
    val sweepAngle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 5200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "reactor_sweep",
    )

    val pulse = (sin(phaseAngle.toDouble()).toFloat() * 0.5f + 0.5f)
    val activeBoost = when (phase) {
        LiveVoicePhase.SPEAKING -> 0.08f * pulse
        LiveVoicePhase.LISTENING -> 0.06f * (pulse + energy.coerceIn(0f, 1f))
        LiveVoicePhase.THINKING -> 0.05f * pulse
        LiveVoicePhase.PAUSED -> 0.01f * pulse
        else -> 0.025f * pulse
    }
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_live_core)
    } else {
        null
    }

    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val baseRadius = size.minDimension * 0.36f

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        CrimsonPrimary.copy(alpha = if (phase == LiveVoicePhase.PAUSED) 0.14f else 0.45f),
                        CrimsonDeep.copy(alpha = 0.20f),
                        Color.Transparent,
                    ),
                    center = center,
                    radius = size.minDimension * (0.49f + activeBoost * 0.35f),
                ),
                center = center,
                radius = size.minDimension * 0.5f,
            )

            val ringRadius = baseRadius * (1.16f + activeBoost * 0.25f)
            drawCircle(
                color = CrimsonPrimary.copy(alpha = if (phase == LiveVoicePhase.PAUSED) 0.18f else 0.42f),
                radius = ringRadius,
                center = center,
                style = Stroke(width = 1.2.dp.toPx()),
            )

            for (i in 0 until 4) {
                val angleDeg = i * 90f + sweepAngle * 0.4f
                val rad = angleDeg * (PI / 180.0)
                val bx = center.x + ringRadius * cos(rad).toFloat()
                val by = center.y + ringRadius * sin(rad).toFloat()
                drawCircle(
                    color = PlatinumText.copy(alpha = 0.9f),
                    radius = 2.dp.toPx(),
                    center = Offset(bx, by),
                )
            }

            rotate(degrees = sweepAngle, pivot = center) {
                drawCircle(
                    brush = Brush.sweepGradient(
                        colors = listOf(
                            CrimsonHover,
                            PlatinumText.copy(alpha = 0.72f),
                            CrimsonPrimary.copy(alpha = 0.55f),
                            CrimsonDeep.copy(alpha = 0.35f),
                            CrimsonHover,
                        ),
                        center = center,
                    ),
                    center = center,
                    radius = baseRadius * (1.06f + activeBoost * 0.3f),
                    style = Stroke(width = 2.dp.toPx()),
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize(0.70f)
                .scale(1f + activeBoost)
                .clip(CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            AsyncImage(
                model = R.drawable.img_live_core,
                contentDescription = "Red's AI Live Voice Core",
                placeholder = previewPainter,
                error = previewPainter,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                Color(0x6606070B),
                                Color(0x9906070B),
                            ),
                        ),
                    ),
            )
        }
    }
}
