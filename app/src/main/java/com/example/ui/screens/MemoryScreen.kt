package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.MemoryCategory
import com.example.domain.model.MemoryItem
import com.example.domain.model.ProjectRecord
import com.example.domain.model.VisualObservationRecord
import com.example.ui.components.LuxuryBadge
import com.example.ui.components.LuxuryChipShape
import com.example.ui.components.LuxuryDialogShape
import com.example.ui.components.LuxuryGlassCard
import com.example.ui.components.LuxuryInputShape
import com.example.ui.components.LuxuryPrimaryButton
import com.example.ui.components.StudioAtmosphericBackdrop
import com.example.ui.components.StudioHeroArtworkBanner
import com.example.ui.components.formatRelativeTimestamp
import com.example.ui.components.luxuryChipBorder
import com.example.ui.components.luxuryChipColors
import com.example.ui.components.luxuryTextFieldColors
import com.example.ui.theme.AshText
import com.example.ui.theme.CrimsonContainer
import com.example.ui.theme.CrimsonHover
import com.example.ui.theme.CrimsonPrimary
import com.example.ui.theme.EmeraldStatus
import com.example.ui.theme.ErrorCrimson
import com.example.ui.theme.ObsidianDialog
import com.example.ui.theme.PlatinumText
import com.example.ui.theme.SteelText

private enum class MemoryTab(val label: String) {
    MEMORIES("Memories"),
    PROJECTS("Projects"),
    VISUAL("Visual Records"),
}

@Composable
fun MemoryScreen(
    memories: List<MemoryItem>,
    projects: List<ProjectRecord>,
    visualObservations: List<VisualObservationRecord>,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    onSaveMemory: (String, String, MemoryCategory, Boolean) -> Unit,
    onToggleMemoryCloudApproval: (MemoryItem) -> Unit,
    onDeleteMemory: (String) -> Unit,
    onSaveProject: (String, String, String) -> Unit,
    onDeleteProject: (String) -> Unit,
    onSaveVisualObservation: (String, String, String) -> Unit,
    onDeleteVisualObservation: (String) -> Unit,
    isAnalyzingVision: Boolean = false,
    onAnalyzePhoto: ((Uri) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    var activeTab by remember { mutableStateOf(MemoryTab.MEMORIES) }
    var showAddMemoryDialog by remember { mutableStateOf(false) }
    var showAddProjectDialog by remember { mutableStateOf(false) }
    var showAddVisualDialog by remember { mutableStateOf(false) }
    val visionPhotoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            onAnalyzePhoto?.invoke(uri)
        }
    }

    StudioAtmosphericBackdrop(
        modifier = modifier.fillMaxSize(),
        intensity = 0.85f,
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 820.dp)
                    .fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
            ) {
                StudioHeroArtworkBanner(
                    artworkRes = R.drawable.img_memory_vault,
                    title = "Memory Vault",
                    subtitle = "Private memories, projects & visual logs",
                    badgeLabel = "Vault",
                    height = 124.dp,
                    trailing = {
                        LuxuryPrimaryButton(
                            onClick = {
                                when (activeTab) {
                                    MemoryTab.MEMORIES -> showAddMemoryDialog = true
                                    MemoryTab.PROJECTS -> showAddProjectDialog = true
                                    MemoryTab.VISUAL -> showAddVisualDialog = true
                                }
                            },
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                            modifier = Modifier.testTag("memory_add_button"),
                        ) {
                            Icon(Icons.Outlined.Add, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Add", color = Color.White, style = MaterialTheme.typography.labelLarge)
                        }
                    },
                )

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    MemoryTab.entries.forEach { tab ->
                        val selected = activeTab == tab
                        FilterChip(
                            selected = selected,
                            onClick = { activeTab = tab },
                            shape = LuxuryChipShape,
                            border = luxuryChipBorder(selected = selected),
                            label = { Text(tab.label, style = MaterialTheme.typography.labelLarge) },
                            colors = luxuryChipColors(),
                            modifier = Modifier.testTag("memory_tab_${tab.name.lowercase()}"),
                        )
                    }
                }

                if (activeTab == MemoryTab.MEMORIES) {
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = onSearchQueryChange,
                        placeholder = { Text("Search memories & preferences…", color = SteelText) },
                        leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null, tint = AshText) },
                        singleLine = true,
                        shape = LuxuryInputShape,
                        colors = luxuryTextFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("memory_search_input"),
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("memory_list"),
                    contentPadding = PaddingValues(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    when (activeTab) {
                        MemoryTab.MEMORIES -> {
                            if (memories.isEmpty()) {
                                item {
                                    EmptyVaultCard(
                                        title = "No saved memories yet",
                                        body = "Save insights directly from conversations or tap Add to store preferences, facts, and guiding principles locally.",
                                    )
                                }
                            } else {
                                items(memories, key = { it.id }) { item ->
                                    LuxuryGlassCard(
                                        modifier = Modifier.fillMaxWidth(),
                                        contentPadding = PaddingValues(16.dp),
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.Top,
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                LuxuryBadge(
                                                    text = item.category.label,
                                                    accentColor = CrimsonHover,
                                                )
                                                Spacer(modifier = Modifier.height(8.dp))
                                                Text(
                                                    text = item.title,
                                                    style = MaterialTheme.typography.titleMedium,
                                                    color = PlatinumText,
                                                )
                                            }
                                            IconButton(onClick = { onToggleMemoryCloudApproval(item) }) {
                                                Icon(
                                                    imageVector = if (item.approvedForCloudSync) {
                                                        Icons.Outlined.CloudDone
                                                    } else {
                                                        Icons.Outlined.CloudOff
                                                    },
                                                    contentDescription = if (item.approvedForCloudSync) {
                                                        "Approved for cloud sync"
                                                    } else {
                                                        "Local-only memory"
                                                    },
                                                    tint = if (item.approvedForCloudSync) EmeraldStatus else SteelText,
                                                    modifier = Modifier.size(20.dp),
                                                )
                                            }
                                            IconButton(onClick = { onDeleteMemory(item.id) }) {
                                                Icon(
                                                    imageVector = Icons.Outlined.DeleteOutline,
                                                    contentDescription = "Delete memory",
                                                    tint = ErrorCrimson,
                                                    modifier = Modifier.size(20.dp),
                                                )
                                            }
                                        }
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text(
                                            text = item.content,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = AshText,
                                        )
                                        Spacer(modifier = Modifier.height(10.dp))
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text(
                                                text = if (item.approvedForCloudSync) "Sync Approved" else "Local Only",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (item.approvedForCloudSync) EmeraldStatus else SteelText,
                                            )
                                            Text(
                                                text = "Updated ${formatRelativeTimestamp(item.updatedAt)}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = SteelText,
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        MemoryTab.PROJECTS -> {
                            if (projects.isEmpty()) {
                                item {
                                    EmptyVaultCard(
                                        title = "No tracked projects yet",
                                        body = "Add ongoing or past projects so Red's AI keeps long-term context across sessions.",
                                    )
                                }
                            } else {
                                items(projects, key = { it.id }) { proj ->
                                    LuxuryGlassCard(
                                        modifier = Modifier.fillMaxWidth(),
                                        contentPadding = PaddingValues(16.dp),
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                LuxuryBadge(
                                                    text = proj.status.lowercase().replaceFirstChar { it.uppercase() },
                                                    accentColor = if (proj.status.equals("ACTIVE", true)) EmeraldStatus else AshText,
                                                )
                                                Spacer(modifier = Modifier.height(8.dp))
                                                Text(
                                                    text = proj.name,
                                                    style = MaterialTheme.typography.titleMedium,
                                                    color = PlatinumText,
                                                )
                                                if (proj.description.isNotBlank()) {
                                                    Spacer(modifier = Modifier.height(4.dp))
                                                    Text(
                                                        text = proj.description,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = AshText,
                                                    )
                                                }
                                            }
                                            IconButton(onClick = { onDeleteProject(proj.id) }) {
                                                Icon(
                                                    imageVector = Icons.Outlined.DeleteOutline,
                                                    contentDescription = "Delete project",
                                                    tint = ErrorCrimson,
                                                    modifier = Modifier.size(20.dp),
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        MemoryTab.VISUAL -> {
                            if (onAnalyzePhoto != null) {
                                item(key = "vision_action_card") {
                                    LuxuryGlassCard(
                                        modifier = Modifier.fillMaxWidth(),
                                        elevated = true,
                                        highlighted = true,
                                        contentPadding = PaddingValues(16.dp),
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(44.dp)
                                                    .clip(RoundedCornerShape(14.dp))
                                                    .background(CrimsonContainer),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Outlined.AddPhotoAlternate,
                                                    contentDescription = null,
                                                    tint = CrimsonHover,
                                                    modifier = Modifier.size(22.dp),
                                                )
                                            }
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = "Vision Analysis",
                                                    style = MaterialTheme.typography.titleSmall,
                                                    color = PlatinumText,
                                                )
                                                Text(
                                                    text = "Inspect any photo and save insights to your vault.",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = AshText,
                                                )
                                            }
                                            LuxuryPrimaryButton(
                                                onClick = {
                                                    visionPhotoPicker.launch(
                                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                                    )
                                                },
                                                enabled = !isAnalyzingVision,
                                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                                                modifier = Modifier.testTag("analyze_photo_memory_button"),
                                            ) {
                                                if (isAnalyzingVision) {
                                                    CircularProgressIndicator(
                                                        modifier = Modifier.size(16.dp),
                                                        color = Color.White,
                                                        strokeWidth = 2.dp,
                                                    )
                                                } else {
                                                    Text("Analyze", color = Color.White, style = MaterialTheme.typography.labelLarge)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                            if (visualObservations.isEmpty()) {
                                item {
                                    EmptyVaultCard(
                                        title = "No visual records yet",
                                        body = "Tap Analyze above to inspect a photo with Gemini Vision, or tap Add to log a manual visual note.",
                                    )
                                }
                            } else {
                                items(visualObservations, key = { it.id }) { obs ->
                                    LuxuryGlassCard(
                                        modifier = Modifier.fillMaxWidth(),
                                        contentPadding = PaddingValues(16.dp),
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                LuxuryBadge(
                                                    text = obs.sourceLabel,
                                                    accentColor = CrimsonHover,
                                                )
                                                Spacer(modifier = Modifier.height(8.dp))
                                                Text(
                                                    text = obs.title,
                                                    style = MaterialTheme.typography.titleMedium,
                                                    color = PlatinumText,
                                                )
                                                Spacer(modifier = Modifier.height(4.dp))
                                                Text(
                                                    text = obs.observationNotes,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = AshText,
                                                )
                                            }
                                            IconButton(onClick = { onDeleteVisualObservation(obs.id) }) {
                                                Icon(
                                                    imageVector = Icons.Outlined.DeleteOutline,
                                                    contentDescription = "Delete visual observation",
                                                    tint = ErrorCrimson,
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
    }

    if (showAddMemoryDialog) {
        AddMemoryDialog(
            onDismiss = { showAddMemoryDialog = false },
            onConfirm = { title, content, category, syncApproved ->
                onSaveMemory(title, content, category, syncApproved)
                showAddMemoryDialog = false
            },
        )
    }

    if (showAddProjectDialog) {
        AddProjectDialog(
            onDismiss = { showAddProjectDialog = false },
            onConfirm = { name, desc, status ->
                onSaveProject(name, desc, status)
                showAddProjectDialog = false
            },
        )
    }

    if (showAddVisualDialog) {
        AddVisualObservationDialog(
            onDismiss = { showAddVisualDialog = false },
            onConfirm = { title, notes, source ->
                onSaveVisualObservation(title, notes, source)
                showAddVisualDialog = false
            },
        )
    }
}

@Composable
private fun EmptyVaultCard(title: String, body: String) {
    LuxuryGlassCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(28.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(
                imageVector = Icons.Outlined.Memory,
                contentDescription = null,
                tint = SteelText,
                modifier = Modifier.size(36.dp),
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(text = title, style = MaterialTheme.typography.titleMedium, color = PlatinumText)
            Spacer(modifier = Modifier.height(4.dp))
            Text(text = body, style = MaterialTheme.typography.bodySmall, color = AshText)
        }
    }
}

@Composable
private fun AddMemoryDialog(
    onDismiss: () -> Unit,
    onConfirm: (String, String, MemoryCategory, Boolean) -> Unit,
) {
    var title by remember { mutableStateOf("") }
    var content by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(MemoryCategory.PREFERENCE) }
    var syncApproved by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ObsidianDialog,
        shape = LuxuryDialogShape,
        title = { Text("Add Local Memory", color = PlatinumText, style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Title") },
                    singleLine = true,
                    shape = LuxuryInputShape,
                    colors = luxuryTextFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dialog_memory_title"),
                )
                OutlinedTextField(
                    value = content,
                    onValueChange = { content = it },
                    label = { Text("Detail") },
                    minLines = 3,
                    shape = LuxuryInputShape,
                    colors = luxuryTextFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dialog_memory_content"),
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    MemoryCategory.entries.forEach { cat ->
                        val selected = category == cat
                        FilterChip(
                            selected = selected,
                            onClick = { category = cat },
                            shape = LuxuryChipShape,
                            border = luxuryChipBorder(selected = selected),
                            colors = luxuryChipColors(),
                            label = { Text(cat.label, style = MaterialTheme.typography.labelSmall) },
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Approve for cloud sync", style = MaterialTheme.typography.bodySmall, color = AshText)
                    Switch(
                        checked = syncApproved,
                        onCheckedChange = { syncApproved = it },
                        colors = SwitchDefaults.colors(checkedTrackColor = CrimsonPrimary),
                    )
                }
            }
        },
        confirmButton = {
            LuxuryPrimaryButton(
                onClick = { onConfirm(title, content, category, syncApproved) },
                enabled = title.isNotBlank() && content.isNotBlank(),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
                modifier = Modifier.testTag("dialog_memory_save"),
            ) { Text("Save", color = Color.White, style = MaterialTheme.typography.labelLarge) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = AshText) }
        },
    )
}

@Composable
private fun AddProjectDialog(
    onDismiss: () -> Unit,
    onConfirm: (String, String, String) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("ACTIVE") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ObsidianDialog,
        shape = LuxuryDialogShape,
        title = { Text("Add Project Context", color = PlatinumText, style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Project name") },
                    singleLine = true,
                    shape = LuxuryInputShape,
                    colors = luxuryTextFieldColors(),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Goals & notes") },
                    minLines = 3,
                    shape = LuxuryInputShape,
                    colors = luxuryTextFieldColors(),
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("ACTIVE", "PAUSED", "ARCHIVED").forEach { st ->
                        val selected = status == st
                        FilterChip(
                            selected = selected,
                            onClick = { status = st },
                            shape = LuxuryChipShape,
                            border = luxuryChipBorder(selected = selected),
                            colors = luxuryChipColors(),
                            label = { Text(st.lowercase().replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.labelSmall) },
                        )
                    }
                }
            }
        },
        confirmButton = {
            LuxuryPrimaryButton(
                onClick = { onConfirm(name, description, status) },
                enabled = name.isNotBlank(),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
            ) { Text("Save", color = Color.White, style = MaterialTheme.typography.labelLarge) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = AshText) }
        },
    )
}

@Composable
private fun AddVisualObservationDialog(
    onDismiss: () -> Unit,
    onConfirm: (String, String, String) -> Unit,
) {
    var title by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var source by remember { mutableStateOf("Manual Observation") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ObsidianDialog,
        shape = LuxuryDialogShape,
        title = { Text("Log Visual Observation", color = PlatinumText, style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Subject") },
                    singleLine = true,
                    shape = LuxuryInputShape,
                    colors = luxuryTextFieldColors(),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Observation notes") },
                    minLines = 3,
                    shape = LuxuryInputShape,
                    colors = luxuryTextFieldColors(),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = source,
                    onValueChange = { source = it },
                    label = { Text("Source label") },
                    singleLine = true,
                    shape = LuxuryInputShape,
                    colors = luxuryTextFieldColors(),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            LuxuryPrimaryButton(
                onClick = { onConfirm(title, notes, source) },
                enabled = title.isNotBlank() && notes.isNotBlank(),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
            ) { Text("Save", color = Color.White, style = MaterialTheme.typography.labelLarge) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = AshText) }
        },
    )
}
