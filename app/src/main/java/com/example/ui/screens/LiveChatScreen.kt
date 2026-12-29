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
import com.example.ui.components.LuxuryBadge
import com.example.ui.components.LuxuryChipShape
import com.example.ui.components.LuxuryGlassCard
import com.example.ui.components.LuxuryPrimaryButton
import com.example.ui.components.LuxurySecondaryButton
import com.example.ui.components.RedsAiEmblem
import com.example.ui.components.StudioAtmosphericBackdrop
import com.example.ui.components.StudioLaserDivider
import com.example.ui.components.StudioSignalLed
import com.example.ui.components.StudioSmartMicPill
import com.example.ui.components.luxuryChipBorder
import com.example.ui.components.luxuryChipColors
import com.example.ui.components.luxuryTextFieldColors
import com.example.ui.theme.AmberStatus
import com.example.ui.theme.AshText
import com.example.ui.theme.CrimsonContainer
import com.example.ui.theme.CrimsonDeep
import com.example.ui.theme.CrimsonHover
import com.example.ui.theme.CrimsonPrimary
import com.example.ui.theme.EmeraldStatus
import com.example.ui.theme.GlassSurfaceBottom
import com.example.ui.theme.GlassSurfaceTop
import com.example.ui.theme.GraphiteElevated
import com.example.ui.theme.ObsidianChrome
import com.example.ui.theme.ObsidianChromeDock
import com.example.ui.theme.HairlineBottom
import com.example.ui.theme.PlatinumText
import com.example.ui.theme.RubyGradientEnd
import com.example.ui.theme.RubyGradientStart
import com.example.ui.theme.SteelText
import com.example.ui.theme.TitaniumSpecularEdge
import com.example.ui.theme.TitaniumSpecularTop
import com.example.ui.theme.UserBubbleBottom
import com.example.ui.theme.UserBubbleTop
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
                // Frosted Live Header
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = ObsidianChrome,
                    shadowElevation = 4.dp,
                ) {
                    Column {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = if (compactVertical) 6.dp else 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RedsAiEmblem(size = if (compactVertical) 28.dp else 38.dp, glow = true)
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
                                    LuxuryBadge(text = "Live", accentColor = CrimsonHover)
                                }
                                Spacer(modifier = Modifier.height(2.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    StudioSignalLed(
                                        color = tierColor,
                                        pulse = !liveState.isPaused,
                                        size = 6.dp,
                                    )
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(
                                        text = "${liveState.activeTier.label} · ${liveState.phase.label}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = AshText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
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
                        StudioLaserDivider()
                    }
                }

                // Voice Persona & Hands-Free Pill Strip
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
                            shape = LuxuryChipShape,
                            border = luxuryChipBorder(selected = selected),
                            label = { Text(persona.label, style = MaterialTheme.typography.labelSmall) },
                            colors = luxuryChipColors(),
                            modifier = Modifier.testTag("voice_persona_${persona.name.lowercase()}"),
                        )
                    }
                    FilterChip(
                        selected = liveState.isHandsFreeLoop,
                        onClick = { onToggleHandsFree(!liveState.isHandsFreeLoop) },
                        shape = LuxuryChipShape,
                        border = luxuryChipBorder(selected = liveState.isHandsFreeLoop),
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
                        colors = luxuryChipColors(),
                        modifier = Modifier.testTag("live_handsfree_chip"),
                    )
                }

                // Non-blocking Mic Permission Card
                AnimatedVisibility(visible = !liveState.hasMicPermission) {
                    LuxuryGlassCard(
                        modifier = Modifier
                            .widthIn(max = 820.dp)
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                        highlighted = true,
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                                Text(
                                    text = "Microphone optional",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = PlatinumText,
                                )
                                Text(
                                    text = "Enable mic for hands-free voice, or type naturally below.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = AshText,
                                )
                            }
                            LuxuryPrimaryButton(
                                onClick = onRequestMicPermission,
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                                modifier = Modifier.testTag("live_grant_mic_button"),
                            ) {
                                Text("Enable Mic", color = Color.White, style = MaterialTheme.typography.labelLarge)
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

                // Refined Pill Transport Controls
                Row(
                    modifier = Modifier
                        .widthIn(max = 820.dp)
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                ) {
                    LuxurySecondaryButton(
                        onClick = {
                            if (hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            if (liveState.isPaused) onResume() else onPause()
                        },
                        accentBorder = if (liveState.isPaused) EmeraldStatus.copy(alpha = 0.6f) else null,
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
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

                    LuxurySecondaryButton(
                        onClick = {
                            if (hapticsEnabled) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onInterrupt()
                        },
                        accentBorder = CrimsonHover.copy(alpha = 0.55f),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        modifier = Modifier.testTag("live_interrupt_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.PanTool,
                            contentDescription = null,
                            tint = CrimsonHover,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Interrupt", color = PlatinumText)
                    }

                    LuxurySecondaryButton(
                        onClick = onCheckIn,
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        modifier = Modifier.testTag("live_checkin_button"),
                    ) {
                        Text("Chime In", color = PlatinumText)
                    }
                }

                Spacer(modifier = Modifier.height(if (compactVertical) 4.dp else 8.dp))

                // Real-Time Transcript
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .weight(1f)
                        .widthIn(max = 820.dp)
                        .fillMaxWidth()
                        .testTag("live_transcript_list"),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (liveState.liveTranscript.isEmpty() && liveState.streamingReply.isBlank()) {
                        item {
                            LuxuryGlassCard(
                                modifier = Modifier.fillMaxWidth(),
                                contentPadding = PaddingValues(18.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    StudioSignalLed(color = EmeraldStatus, size = 7.dp)
                                    Text(
                                        text = "Voice ready · Memory active",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = PlatinumText,
                                    )
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "Speak freely or type below. Red remembers past conversations and pauses naturally when you interrupt.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = AshText,
                                )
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
                                        text = "${liveState.partialUserSpeech}…",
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

                // Frosted Live Composer
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = ObsidianChromeDock,
                ) {
                    Column {
                        StudioLaserDivider()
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
                                    Text("Speak or type mid-conversation…", color = SteelText)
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
                                shape = RoundedCornerShape(24.dp),
                                colors = luxuryTextFieldColors(),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("live_text_input"),
                            )
                            val canSend = draftSpeechText.isNotBlank()
                            Surface(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(50))
                                    .clickable(enabled = canSend) {
                                        val txt = draftSpeechText
                                        draftSpeechText = ""
                                        onSendTypedTurn(txt)
                                    }
                                    .testTag("live_send_button"),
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
                                            Brush.linearGradient(listOf(RubyGradientStart, RubyGradientEnd))
                                        } else {
                                            Brush.linearGradient(listOf(GraphiteElevated, GraphiteElevated))
                                        },
                                    ),
                                    contentAlignment = Alignment.Center,
                                ) {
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
    val shape = if (isUser) {
        RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 20.dp, bottomEnd = 6.dp)
    } else {
        RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 6.dp, bottomEnd = 20.dp)
    }
    val brush = if (isUser) {
        Brush.verticalGradient(listOf(UserBubbleTop, UserBubbleBottom))
    } else {
        Brush.verticalGradient(listOf(GlassSurfaceTop, GlassSurfaceBottom))
    }
    val border = when {
        isPlayingAudio -> Brush.verticalGradient(listOf(CrimsonHover, CrimsonPrimary.copy(alpha = 0.4f)))
        isUser -> Brush.verticalGradient(listOf(CrimsonHover.copy(alpha = 0.42f), CrimsonPrimary.copy(alpha = 0.16f)))
        else -> Brush.verticalGradient(listOf(TitaniumSpecularTop, TitaniumSpecularEdge, HairlineBottom))
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start,
    ) {
        Surface(
            modifier = Modifier.widthIn(max = 640.dp),
            color = Color.Transparent,
            shape = shape,
            border = BorderStroke(width = 1.dp, brush = border),
        ) {
            Column(
                modifier = Modifier
                    .background(brush)
                    .padding(horizontal = 15.dp, vertical = 11.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = if (isUser) "You" else "Red's AI",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isUser) CrimsonHover else AshText,
                    )
                    if (onTogglePlay != null) {
                        IconButton(
                            onClick = onTogglePlay,
                            modifier = Modifier.testTag("live_replay_audio_button"),
                        ) {
                            Icon(
                                imageVector = if (isPlayingAudio) Icons.Filled.Stop else Icons.AutoMirrored.Filled.VolumeUp,
                                contentDescription = if (isPlayingAudio) "Stop playback" else "Replay spoken response",
                                tint = if (isPlayingAudio) CrimsonHover else AshText,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(2.dp))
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
                color = CrimsonPrimary.copy(alpha = if (phase == LiveVoicePhase.PAUSED) 0.20f else 0.48f),
                radius = ringRadius,
                center = center,
                style = Stroke(width = 1.2.dp.toPx()),
            )

            // Precision machined titanium calibration ticks
            for (tick in 0 until 24) {
                val rad = (tick * 15.0) * (PI / 180.0)
                val isCardinal = tick % 6 == 0
                val inner = ringRadius + 3.dp.toPx()
                val outer = ringRadius + if (isCardinal) 8.dp.toPx() else 5.dp.toPx()
                drawLine(
                    color = if (isCardinal) CrimsonHover.copy(alpha = 0.85f) else Color.White.copy(alpha = 0.16f),
                    start = Offset(center.x + inner * cos(rad).toFloat(), center.y + inner * sin(rad).toFloat()),
                    end = Offset(center.x + outer * cos(rad).toFloat(), center.y + outer * sin(rad).toFloat()),
                    strokeWidth = if (isCardinal) 1.6.dp.toPx() else 1.dp.toPx(),
                )
            }

            for (i in 0 until 4) {
                val angleDeg = i * 90f + sweepAngle * 0.4f
                val rad = angleDeg * (PI / 180.0)
                val bx = center.x + ringRadius * cos(rad).toFloat()
                val by = center.y + ringRadius * sin(rad).toFloat()
                drawCircle(
                    color = PlatinumText.copy(alpha = 0.92f),
                    radius = 2.dp.toPx(),
                    center = Offset(bx, by),
                )
            }

            rotate(degrees = sweepAngle, pivot = center) {
                drawCircle(
                    brush = Brush.sweepGradient(
                        colors = listOf(
                            CrimsonHover,
                            PlatinumText.copy(alpha = 0.78f),
                            CrimsonPrimary.copy(alpha = 0.62f),
                            CrimsonDeep.copy(alpha = 0.35f),
                            CrimsonHover,
                        ),
                        center = center,
                    ),
                    center = center,
                    radius = baseRadius * (1.06f + activeBoost * 0.3f),
                    style = Stroke(width = 2.2.dp.toPx()),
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
