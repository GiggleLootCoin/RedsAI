package com.example.ui.screens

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.Conversation
import com.example.domain.model.SyncItemStatus
import com.example.ui.components.LuxuryBadge
import com.example.ui.components.LuxuryDialogShape
import com.example.ui.components.LuxuryGlassCard
import com.example.ui.components.LuxuryInputShape
import com.example.ui.components.LuxuryPrimaryButton
import com.example.ui.components.StudioAtmosphericBackdrop
import com.example.ui.components.StudioHeroArtworkBanner
import com.example.ui.components.formatRelativeTimestamp
import com.example.ui.components.luxuryTextFieldColors
import com.example.ui.theme.AshText
import com.example.ui.theme.CrimsonHover
import com.example.ui.theme.EmeraldStatus
import com.example.ui.theme.ErrorCrimson
import com.example.ui.theme.ObsidianDialog
import com.example.ui.theme.PlatinumText
import com.example.ui.theme.SteelText

@Composable
fun HistoryScreen(
    conversations: List<Conversation>,
    activeConversationId: String?,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    onSelectConversation: (String) -> Unit,
    onNewConversation: () -> Unit,
    onTogglePin: (Conversation) -> Unit,
    onRenameConversation: (String, String) -> Unit,
    onDeleteConversation: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var renameTarget by remember { mutableStateOf<Conversation?>(null) }
    var renameText by remember { mutableStateOf("") }
    var deleteTarget by remember { mutableStateOf<Conversation?>(null) }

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
                    artworkRes = R.drawable.img_hero_welcome,
                    title = "Dialogue History",
                    subtitle = "${conversations.size} conversations · Available offline",
                    badgeLabel = "Archive",
                    height = 122.dp,
                    trailing = {
                        LuxuryPrimaryButton(
                            onClick = onNewConversation,
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                            modifier = Modifier.testTag("history_new_dialogue_button"),
                        ) {
                            Icon(Icons.Outlined.Add, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("New", color = Color.White, style = MaterialTheme.typography.labelLarge)
                        }
                    },
                )

                Spacer(modifier = Modifier.height(14.dp))

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = onSearchQueryChange,
                    placeholder = { Text("Search titles and messages…", color = SteelText) },
                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null, tint = AshText) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { onSearchQueryChange("") }) {
                                Icon(Icons.Outlined.Close, contentDescription = "Clear search", tint = AshText)
                            }
                        }
                    },
                    singleLine = true,
                    shape = LuxuryInputShape,
                    colors = luxuryTextFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("history_search_input"),
                )

                Spacer(modifier = Modifier.height(14.dp))

                if (conversations.isEmpty()) {
                    LuxuryGlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(28.dp),
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Forum,
                                contentDescription = null,
                                tint = SteelText,
                                modifier = Modifier.size(38.dp),
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = if (searchQuery.isBlank()) "No saved dialogues yet" else "No matching dialogues",
                                style = MaterialTheme.typography.titleMedium,
                                color = PlatinumText,
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = if (searchQuery.isBlank()) {
                                    "Your conversations are automatically stored locally on this device."
                                } else {
                                    "Try a different keyword across titles or messages."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = AshText,
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("history_list"),
                        contentPadding = PaddingValues(bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        items(conversations, key = { it.id }) { conv ->
                            val isActive = conv.id == activeConversationId
                            LuxuryGlassCard(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("history_item_${conv.id}"),
                                elevated = isActive,
                                highlighted = isActive,
                                contentPadding = PaddingValues(16.dp),
                                onClick = { onSelectConversation(conv.id) },
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = conv.title,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = PlatinumText,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Spacer(modifier = Modifier.height(3.dp))
                                        Text(
                                            text = conv.preview,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = AshText,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    IconButton(onClick = { onTogglePin(conv) }) {
                                        Icon(
                                            imageVector = if (conv.pinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                                            contentDescription = if (conv.pinned) "Unpin dialogue" else "Pin dialogue",
                                            tint = if (conv.pinned) CrimsonHover else AshText,
                                            modifier = Modifier.size(19.dp),
                                        )
                                    }
                                    IconButton(onClick = {
                                        renameTarget = conv
                                        renameText = conv.title
                                    }) {
                                        Icon(
                                            imageVector = Icons.Outlined.Edit,
                                            contentDescription = "Rename dialogue",
                                            tint = AshText,
                                            modifier = Modifier.size(19.dp),
                                        )
                                    }
                                    IconButton(onClick = { deleteTarget = conv }) {
                                        Icon(
                                            imageVector = Icons.Outlined.DeleteOutline,
                                            contentDescription = "Delete dialogue",
                                            tint = ErrorCrimson,
                                            modifier = Modifier.size(19.dp),
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(10.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    val (syncLabel, syncColor) = when (conv.syncStatus) {
                                        SyncItemStatus.SYNCED -> "Synced" to EmeraldStatus
                                        SyncItemStatus.PENDING_SYNC -> "Pending Sync" to AshText
                                        SyncItemStatus.SYNC_ERROR -> "Sync Error" to ErrorCrimson
                                        SyncItemStatus.LOCAL_ONLY -> "Local" to SteelText
                                    }
                                    LuxuryBadge(text = syncLabel, accentColor = syncColor)
                                    Text(
                                        text = formatRelativeTimestamp(conv.updatedAt),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = SteelText,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    renameTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            containerColor = ObsidianDialog,
            shape = LuxuryDialogShape,
            title = { Text("Rename Dialogue", color = PlatinumText, style = MaterialTheme.typography.titleLarge) },
            text = {
                OutlinedTextField(
                    value = renameText,
                    onValueChange = { renameText = it },
                    singleLine = true,
                    shape = LuxuryInputShape,
                    colors = luxuryTextFieldColors(),
                    label = { Text("Title") },
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                LuxuryPrimaryButton(
                    onClick = {
                        onRenameConversation(target.id, renameText)
                        renameTarget = null
                    },
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
                ) { Text("Save", color = Color.White, style = MaterialTheme.typography.labelLarge) }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) { Text("Cancel", color = AshText) }
            },
        )
    }

    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            containerColor = ObsidianDialog,
            shape = LuxuryDialogShape,
            title = { Text("Delete Dialogue?", color = PlatinumText, style = MaterialTheme.typography.titleLarge) },
            text = {
                Text(
                    "\"${target.title}\" and all its local messages will be permanently removed from this device.",
                    color = AshText,
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            confirmButton = {
                LuxuryPrimaryButton(
                    onClick = {
                        onDeleteConversation(target.id)
                        deleteTarget = null
                    },
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
                ) { Text("Delete", color = Color.White, style = MaterialTheme.typography.labelLarge) }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) { Text("Cancel", color = AshText) }
            },
        )
    }
}
