package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material.icons.outlined.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.audio.MicHealthStatus
import com.example.core.audio.SmartMicState
import com.example.core.audio.VOICE_PREVIEW_ITEM_PREFIX
import com.example.domain.model.DeviceCapability
import com.example.domain.model.LiveVoicePersona
import com.example.domain.model.ProviderHealth
import com.example.domain.model.ProviderSelectionMode
import com.example.domain.model.ProviderStatus
import com.example.domain.model.ReasoningMode
import com.example.domain.model.ResponseTone
import com.example.domain.model.SyncSummary
import com.example.domain.model.UserPreferences
import com.example.ui.components.StudioSignalLed
import com.example.ui.components.StudioAtmosphericBackdrop
import com.example.ui.components.SectionHeaderCard
import com.example.ui.components.formatRelativeTimestamp
import com.example.ui.theme.AmberStatus
import com.example.ui.theme.AshText
import com.example.ui.theme.CrimsonContainer
import com.example.ui.theme.CrimsonHover
import com.example.ui.theme.CrimsonPrimary
import com.example.ui.theme.EmeraldStatus
import com.example.ui.theme.ErrorCrimson
import com.example.ui.theme.GraphiteElevated
import com.example.ui.theme.GraphiteOutline
import com.example.ui.theme.GraphiteOutlineStrong
import com.example.ui.theme.GraphiteSurface
import com.example.ui.theme.PlatinumText
import com.example.ui.theme.SteelText

@Composable
fun SettingsScreen(
    preferences: UserPreferences,
    providerStatuses: List<ProviderStatus>,
    deviceCapabilities: List<DeviceCapability>,
    syncSummary: SyncSummary,
    isAuthLoading: Boolean,
    onSetReasoningMode: (ReasoningMode) -> Unit,
    onSetResponseTone: (ResponseTone) -> Unit,
    onSetAllowDisagreement: (Boolean) -> Unit,
    onSetHighlightUncertainty: (Boolean) -> Unit,
    onSetIncludeMemoryContext: (Boolean) -> Unit,
    onSetProviderSelectionMode: (ProviderSelectionMode) -> Unit,
    onRefreshDiagnostics: () -> Unit,
    onSignInClick: () -> Unit,
    onSignOutClick: () -> Unit,
    onSetCloudSyncEnabled: (Boolean) -> Unit,
    onSetSyncConversations: (Boolean) -> Unit,
    onSetSyncApprovedMemoriesOnly: (Boolean) -> Unit,
    onSetSyncProjects: (Boolean) -> Unit,
    onSyncNow: () -> Unit,
    onDeleteCloudBackup: () -> Unit,
    onExportAllData: () -> Unit,
    onDeleteAllLocalData: () -> Unit,
    onSetSoundEffectsEnabled: ((Boolean) -> Unit)? = null,
    onSetHapticsEnabled: ((Boolean) -> Unit)? = null,
    onSetAutoSpeakResponses: ((Boolean) -> Unit)? = null,
    onSelectVoicePersona: ((LiveVoicePersona) -> Unit)? = null,
    onSetCustomVoiceId: ((String) -> Unit)? = null,
    onPreviewVoicePersona: ((LiveVoicePersona) -> Unit)? = null,
    playingItemId: String? = null,
    onReplayLoadingScreen: (() -> Unit)? = null,
    smartMicState: SmartMicState? = null,
    onScanWorkingMic: (() -> Unit)? = null,
    onSelectManualMic: ((String?) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    var confirmDeleteLocal by remember { mutableStateOf(false) }
    var confirmDeleteCloud by remember { mutableStateOf(false) }

    StudioAtmosphericBackdrop(
        modifier = modifier.fillMaxSize(),
        intensity = 0.85f,
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.TopCenter,
        ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 820.dp)
                .fillMaxSize()
                .testTag("settings_list"),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                SectionHeaderCard(
                    title = "System & Preferences",
                    subtitle = "Personality calibration, provider abstraction, local data ownership & optional sync",
                    trailing = if (onReplayLoadingScreen != null) {
                        {
                            OutlinedButton(
                                onClick = onReplayLoadingScreen,
                                border = BorderStroke(1.dp, CrimsonPrimary.copy(alpha = 0.6f)),
                                modifier = Modifier.testTag("replay_loading_screen_button"),
                            ) {
                                Text("Replay Intro", color = PlatinumText)
                            }
                        }
                    } else {
                        null
                    },
                )
            }

            // 1. Reasoning & Personality
            item {
                SettingsGroupCard(title = "Personality & Reasoning") {
                    Text("Default Reasoning Mode", style = MaterialTheme.typography.labelLarge, color = PlatinumText)
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        ReasoningMode.entries.forEach { mode ->
                            val selected = preferences.reasoningMode == mode
                            FilterChip(
                                selected = selected,
                                onClick = { onSetReasoningMode(mode) },
                                label = { Text(mode.label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = CrimsonContainer,
                                    selectedLabelColor = PlatinumText,
                                ),
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Text("Conversational Tone", style = MaterialTheme.typography.labelLarge, color = PlatinumText)
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        ResponseTone.entries.forEach { tone ->
                            val selected = preferences.responseTone == tone
                            FilterChip(
                                selected = selected,
                                onClick = { onSetResponseTone(tone) },
                                label = { Text(tone.label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = CrimsonContainer,
                                    selectedLabelColor = PlatinumText,
                                ),
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    SettingSwitchRow(
                        title = "Respectful Disagreement",
                        subtitle = "Challenge flawed assumptions instead of blindly agreeing",
                        checked = preferences.allowRespectfulDisagreement,
                        onCheckedChange = onSetAllowDisagreement,
                    )
                    SettingSwitchRow(
                        title = "Explicit Uncertainty",
                        subtitle = "Clarify confidence boundaries and unknowns",
                        checked = preferences.highlightUncertainty,
                        onCheckedChange = onSetHighlightUncertainty,
                    )
                    SettingSwitchRow(
                        title = "Include Local Memory Context",
                        subtitle = "Ground replies in saved memories and active projects",
                        checked = preferences.includeMemoryContext,
                        onCheckedChange = onSetIncludeMemoryContext,
                    )
                }
            }

            if (smartMicState != null) {
                item {
                    SettingsGroupCard(title = "Smart Microphone Auto-Detection") {
                        Text(
                            text = smartMicState.statusMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = AshText,
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Button(
                                onClick = { onScanWorkingMic?.invoke() },
                                enabled = !smartMicState.isScanning,
                                colors = ButtonDefaults.buttonColors(containerColor = CrimsonPrimary),
                                modifier = Modifier.testTag("scan_working_mic_button"),
                            ) {
                                if (smartMicState.isScanning) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        color = Color.White,
                                        strokeWidth = 2.dp,
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Scanning...")
                                } else {
                                    Icon(Icons.Outlined.Mic, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Scan & Pick Working Mic")
                                }
                            }
                            if (smartMicState.manualOverrideId != null && onSelectManualMic != null) {
                                OutlinedButton(
                                    onClick = { onSelectManualMic(null) },
                                    border = BorderStroke(1.dp, GraphiteOutlineStrong),
                                    modifier = Modifier.testTag("auto_mic_mode_button"),
                                ) {
                                    Text("Auto", color = PlatinumText)
                                }
                            }
                        }
                        if (smartMicState.candidates.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                smartMicState.candidates.forEach { mic ->
                                    val healthColor = when (mic.status) {
                                        MicHealthStatus.WORKING -> EmeraldStatus
                                        MicHealthStatus.LOW_SIGNAL -> AmberStatus
                                        MicHealthStatus.DEAD_OR_SILENT, MicHealthStatus.ERROR -> ErrorCrimson
                                        MicHealthStatus.UNTESTED -> SteelText
                                    }
                                    Surface(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .minimumInteractiveComponentSize()
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable(enabled = onSelectManualMic != null) {
                                                onSelectManualMic?.invoke(mic.id)
                                            },
                                        color = if (mic.isSelected) CrimsonContainer.copy(alpha = 0.35f) else GraphiteElevated,
                                        shape = RoundedCornerShape(10.dp),
                                        border = BorderStroke(
                                            1.dp,
                                            if (mic.isSelected) CrimsonHover else GraphiteOutline,
                                        ),
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 12.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        ) {
                                            StudioSignalLed(color = healthColor, pulse = mic.isSelected, size = 7.dp)
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = mic.label,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = PlatinumText,
                                                )
                                                val dbText = if (mic.status == MicHealthStatus.UNTESTED) {
                                                    "Tap Scan to measure signal"
                                                } else {
                                                    String.format(java.util.Locale.US, "Signal %.0f dB", mic.rmsDb)
                                                }
                                                Text(
                                                    text = if (mic.isSelected) "ACTIVE · $dbText" else dbText,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = if (mic.isSelected) CrimsonHover else AshText,
                                                )
                                            }
                                            Text(
                                                text = mic.status.label,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = healthColor,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (onSetSoundEffectsEnabled != null || onSetHapticsEnabled != null || onSetAutoSpeakResponses != null || onSelectVoicePersona != null) {
                item {
                    SettingsGroupCard(title = "Experience & Sound") {
                        if (onSelectVoicePersona != null) {
                            val selectedVoice = preferences.liveVoicePersona
                            val previewId = "$VOICE_PREVIEW_ITEM_PREFIX${selectedVoice.name}"
                            val isPreviewing = playingItemId == previewId
                            Text(
                                text = "Neural Voice Persona",
                                style = MaterialTheme.typography.titleSmall,
                                color = PlatinumText,
                            )
                            Text(
                                text = "${selectedVoice.label} · ${selectedVoice.description}",
                                style = MaterialTheme.typography.bodySmall,
                                color = AshText,
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                LiveVoicePersona.entries.forEach { persona ->
                                    val isSelected = persona == selectedVoice
                                    FilterChip(
                                        selected = isSelected,
                                        onClick = { onSelectVoicePersona(persona) },
                                        label = { Text(persona.label) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = CrimsonContainer,
                                            selectedLabelColor = PlatinumText,
                                        ),
                                        modifier = Modifier.testTag("settings_voice_${persona.name.lowercase()}"),
                                    )
                                }
                            }
                            if (onSetCustomVoiceId != null) {
                                Spacer(modifier = Modifier.height(10.dp))
                                var customVoiceDraft by remember(preferences.customVoiceId) {
                                    mutableStateOf(preferences.customVoiceId)
                                }
                                Text(
                                    text = "Custom Cloned Voice ID (Optional)",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = PlatinumText,
                                )
                                Text(
                                    text = "Paste a custom voice ID (voice_... or voicekey_...) to respond in your replicated voice. Leave blank to use ${selectedVoice.voiceId}.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = AshText,
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                OutlinedTextField(
                                    value = customVoiceDraft,
                                    onValueChange = { customVoiceDraft = it },
                                    singleLine = true,
                                    placeholder = { Text("voice_...", color = SteelText) },
                                    trailingIcon = if (customVoiceDraft.isNotEmpty()) {
                                        {
                                            IconButton(
                                                onClick = {
                                                    customVoiceDraft = ""
                                                    onSetCustomVoiceId("")
                                                },
                                                modifier = Modifier.testTag("clear_custom_voice_id_button"),
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Outlined.Close,
                                                    contentDescription = "Clear custom voice ID",
                                                    tint = AshText,
                                                )
                                            }
                                        }
                                    } else {
                                        null
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("custom_voice_id_input"),
                                )
                                if (customVoiceDraft.trim() != preferences.customVoiceId.trim()) {
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Button(
                                        onClick = { onSetCustomVoiceId(customVoiceDraft.trim()) },
                                        colors = ButtonDefaults.buttonColors(containerColor = CrimsonPrimary),
                                        modifier = Modifier.testTag("save_custom_voice_id_button"),
                                    ) {
                                        Text("Apply Voice ID")
                                    }
                                }
                            }
                            if (onPreviewVoicePersona != null) {
                                Spacer(modifier = Modifier.height(8.dp))
                                val previewLabel = preferences.customVoiceId.trim()
                                    .takeIf { it.isNotEmpty() }
                                    ?.let { "Custom Voice" }
                                    ?: selectedVoice.voiceId
                                OutlinedButton(
                                    onClick = { onPreviewVoicePersona(selectedVoice) },
                                    border = BorderStroke(1.dp, if (isPreviewing) CrimsonPrimary else GraphiteOutline),
                                    modifier = Modifier.testTag("preview_voice_button"),
                                ) {
                                    Icon(
                                        imageVector = if (isPreviewing) Icons.Outlined.Stop else Icons.Outlined.VolumeUp,
                                        contentDescription = if (isPreviewing) "Stop voice preview" else "Preview selected voice",
                                        tint = if (isPreviewing) CrimsonPrimary else PlatinumText,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = if (isPreviewing) "Stop Preview" else "Preview $previewLabel",
                                        color = PlatinumText,
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                        }
                        if (onSetAutoSpeakResponses != null) {
                            SettingSwitchRow(
                                title = "Auto-Speak Text Replies",
                                subtitle = "Read Red's text dialogue responses aloud with Gemini 3.8 Neural Voice",
                                checked = preferences.autoSpeakResponses,
                                onCheckedChange = onSetAutoSpeakResponses,
                                switchTestTag = "auto_speak_switch",
                            )
                        }
                        if (onSetSoundEffectsEnabled != null) {
                            SettingSwitchRow(
                                title = "Tactile Studio Sound",
                                subtitle = "Soft synthesized acoustic chimes on boot, messages & renders",
                                checked = preferences.soundEffectsEnabled,
                                onCheckedChange = { enabled ->
                                    onSetSoundEffectsEnabled(enabled)
                                    if (enabled) com.example.core.audio.RedsSoundEngine.playTap()
                                },
                            )
                        }
                        if (onSetHapticsEnabled != null) {
                            SettingSwitchRow(
                                title = "Haptic Micro-Feedback",
                                subtitle = "Crisp vibration response for edge dock and primary controls",
                                checked = preferences.hapticsEnabled,
                                onCheckedChange = onSetHapticsEnabled,
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        OutlinedButton(
                            onClick = { com.example.core.audio.RedsSoundEngine.playComplete() },
                            border = BorderStroke(1.dp, GraphiteOutline),
                            modifier = Modifier.testTag("test_sound_chime_button"),
                        ) {
                            Text("Preview Sound Chime", color = PlatinumText)
                        }
                    }
                }
            }

            // 2. Optional Cloud Sync & Google Sign-In
            item {
                SettingsGroupCard(title = "Optional Cloud Synchronization") {
                    Text(
                        text = syncSummary.statusMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (syncSummary.lastError != null) ErrorCrimson else AshText,
                    )
                    if (syncSummary.lastSyncAt > 0L) {
                        Text(
                            text = "Last synced: ${formatRelativeTimestamp(syncSummary.lastSyncAt)} · ${syncSummary.pendingCount} pending local items",
                            style = MaterialTheme.typography.labelSmall,
                            color = SteelText,
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))

                    if (!syncSummary.isSignedIn) {
                        Button(
                            onClick = onSignInClick,
                            enabled = !isAuthLoading,
                            colors = ButtonDefaults.buttonColors(containerColor = CrimsonPrimary),
                            modifier = Modifier.testTag("google_sign_in_button"),
                        ) {
                            if (isAuthLoading) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    color = Color.White,
                                    strokeWidth = 2.dp,
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                            }
                            Text(stringResource(id = R.string.sign_in_google))
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = syncSummary.accountDisplayName ?: "Signed-in Account",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = PlatinumText,
                                )
                                Text(
                                    text = syncSummary.accountEmail ?: "",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = AshText,
                                )
                            }
                            OutlinedButton(
                                onClick = onSignOutClick,
                                border = BorderStroke(1.dp, GraphiteOutline),
                                modifier = Modifier.testTag("google_sign_out_button"),
                            ) {
                                Text(stringResource(id = R.string.sign_out), color = PlatinumText)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    SettingSwitchRow(
                        title = "Enable Cloud Sync",
                        subtitle = "Optional backup & cross-device continuity (never required for local use)",
                        checked = preferences.cloudSyncEnabled,
                        onCheckedChange = onSetCloudSyncEnabled,
                        enabled = syncSummary.isSignedIn,
                    )
                    SettingSwitchRow(
                        title = "Sync Conversations",
                        subtitle = "Include dialogue threads and messages",
                        checked = preferences.syncConversations,
                        onCheckedChange = onSetSyncConversations,
                        enabled = preferences.cloudSyncEnabled && syncSummary.isSignedIn,
                    )
                    SettingSwitchRow(
                        title = "Sync Approved Memories Only",
                        subtitle = "Only memories marked Sync Approved leave this device",
                        checked = preferences.syncApprovedMemoriesOnly,
                        onCheckedChange = onSetSyncApprovedMemoriesOnly,
                        enabled = preferences.cloudSyncEnabled && syncSummary.isSignedIn,
                    )
                    SettingSwitchRow(
                        title = "Sync Projects",
                        subtitle = "Include project context records",
                        checked = preferences.syncProjects,
                        onCheckedChange = onSetSyncProjects,
                        enabled = preferences.cloudSyncEnabled && syncSummary.isSignedIn,
                    )

                    if (syncSummary.isSignedIn) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = onSyncNow,
                                enabled = preferences.cloudSyncEnabled && !syncSummary.isSyncing,
                                colors = ButtonDefaults.buttonColors(containerColor = CrimsonPrimary),
                                modifier = Modifier.testTag("sync_now_button"),
                            ) {
                                if (syncSummary.isSyncing) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        color = Color.White,
                                        strokeWidth = 2.dp,
                                    )
                                } else {
                                    Icon(Icons.Outlined.CloudSync, contentDescription = null, modifier = Modifier.size(18.dp))
                                }
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Sync Now")
                            }
                            OutlinedButton(
                                onClick = { confirmDeleteCloud = true },
                                border = BorderStroke(1.dp, ErrorCrimson.copy(alpha = 0.5f)),
                            ) {
                                Text("Delete Cloud Data", color = ErrorCrimson)
                            }
                        }
                    }
                }
            }

            // 3. AI Provider Abstraction & Monitoring
            item {
                SettingsGroupCard(
                    title = "AI Provider Abstraction & Health",
                    headerAction = {
                        IconButton(onClick = onRefreshDiagnostics) {
                            Icon(Icons.Outlined.Refresh, contentDescription = "Refresh provider health", tint = AshText)
                        }
                    },
                ) {
                    Text("Provider Selection Policy", style = MaterialTheme.typography.labelLarge, color = PlatinumText)
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        ProviderSelectionMode.entries.forEach { mode ->
                            val selected = preferences.providerSelectionMode == mode
                            FilterChip(
                                selected = selected,
                                onClick = { onSetProviderSelectionMode(mode) },
                                label = { Text(mode.label, style = MaterialTheme.typography.labelSmall) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = CrimsonContainer,
                                    selectedLabelColor = PlatinumText,
                                ),
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        providerStatuses.forEach { status ->
                            val dotColor = when (status.health) {
                                ProviderHealth.READY -> EmeraldStatus
                                ProviderHealth.DEGRADED -> AmberStatus
                                ProviderHealth.ERROR -> ErrorCrimson
                                ProviderHealth.OFFLINE, ProviderHealth.PLANNED -> SteelText
                            }
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                color = GraphiteElevated,
                                shape = MaterialTheme.shapes.medium,
                                border = BorderStroke(1.dp, GraphiteOutline),
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    StudioSignalLed(
                                        color = dotColor,
                                        pulse = status.health == ProviderHealth.READY || status.health == ProviderHealth.DEGRADED,
                                        size = 8.dp,
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = status.capability.label,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = PlatinumText,
                                        )
                                        Text(
                                            text = "${status.activeTierLabel} · ${status.statusDetail}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = AshText,
                                        )
                                    }
                                    Text(
                                        text = status.health.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = dotColor,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 4. Device Capability Detection
            item {
                SettingsGroupCard(title = "Device Capability Detection") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        deviceCapabilities.forEach { cap ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(cap.name, style = MaterialTheme.typography.bodyMedium, color = PlatinumText)
                                    Text(cap.detail, style = MaterialTheme.typography.bodySmall, color = AshText)
                                }
                                Text(
                                    text = if (cap.permissionOrReady) "Ready" else if (cap.hardwareAvailable) "Standby" else "Absent",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (cap.permissionOrReady) EmeraldStatus else SteelText,
                                )
                            }
                        }
                    }
                }
            }

            // 5. Local Data Export & Deletion
            item {
                SettingsGroupCard(title = "Local Data Portability & Control") {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = onExportAllData,
                            border = BorderStroke(1.dp, GraphiteOutline),
                            modifier = Modifier.testTag("export_data_button"),
                        ) {
                            Icon(Icons.Outlined.Download, contentDescription = null, tint = PlatinumText, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Export JSON", color = PlatinumText)
                        }
                        OutlinedButton(
                            onClick = { confirmDeleteLocal = true },
                            border = BorderStroke(1.dp, ErrorCrimson.copy(alpha = 0.5f)),
                            modifier = Modifier.testTag("delete_local_data_button"),
                        ) {
                            Icon(Icons.Outlined.DeleteForever, contentDescription = null, tint = ErrorCrimson, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Clear Local Data", color = ErrorCrimson)
                        }
                    }
                }
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
    }

    if (confirmDeleteLocal) {
        AlertDialog(
            onDismissRequest = { confirmDeleteLocal = false },
            containerColor = GraphiteElevated,
            title = { Text("Delete All Local Data?", color = PlatinumText) },
            text = { Text("This removes all local conversations, memories, projects, and visual observations from this device.", color = AshText) },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteAllLocalData()
                        confirmDeleteLocal = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CrimsonPrimary),
                ) { Text("Delete All") }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeleteLocal = false }) { Text("Cancel", color = AshText) }
            },
        )
    }

    if (confirmDeleteCloud) {
        AlertDialog(
            onDismissRequest = { confirmDeleteCloud = false },
            containerColor = GraphiteElevated,
            title = { Text("Delete Cloud Backup?", color = PlatinumText) },
            text = { Text("This deletes your synced data from the cloud while preserving your local database on this device.", color = AshText) },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteCloudBackup()
                        confirmDeleteCloud = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CrimsonPrimary),
                ) { Text("Delete Cloud Backup") }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeleteCloud = false }) { Text("Cancel", color = AshText) }
            },
        )
    }
}

@Composable
private fun SettingsGroupCard(
    title: String,
    headerAction: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit,
) {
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
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = PlatinumText,
                )
                if (headerAction != null) {
                    headerAction()
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            content()
        }
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean = true,
    switchTestTag: String? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, color = if (enabled) PlatinumText else SteelText)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = if (enabled) AshText else SteelText)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = enabled,
            modifier = if (switchTestTag != null) Modifier.testTag(switchTestTag) else Modifier,
        )
    }
}
