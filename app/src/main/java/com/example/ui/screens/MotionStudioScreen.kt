package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.GifBox
import androidx.compose.material.icons.filled.MovieCreation
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Cancel
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.media.DeviceMediaExporter
import com.example.domain.model.GeneratedMediaRecord
import com.example.domain.model.MediaOutputFormat
import com.example.domain.model.MotionVisualStyle
import com.example.domain.model.SceneMotionPattern
import com.example.domain.model.SceneTransition
import com.example.domain.model.StoryboardScene
import com.example.domain.model.StudioAspectRatio
import com.example.domain.model.StudioGenerationState
import com.example.domain.model.StudioInputMode
import com.example.domain.model.StudioQualityPreset
import com.example.ui.components.LuxuryBadge
import com.example.ui.components.LuxuryChipShape
import com.example.ui.components.LuxuryDialogShape
import com.example.ui.components.LuxuryGlassCard
import com.example.ui.components.LuxuryInputShape
import com.example.ui.components.LuxuryPrimaryButton
import com.example.ui.components.LuxurySecondaryButton
import com.example.ui.components.StudioAtmosphericBackdrop
import com.example.ui.components.StudioHeroArtworkBanner
import com.example.ui.components.StudioPreviewPlayer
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
import com.example.ui.theme.GraphiteElevated
import com.example.ui.theme.ObsidianCardSubtle
import com.example.ui.theme.ObsidianDialog
import com.example.ui.theme.PlatinumText
import com.example.ui.theme.SteelText
import com.example.ui.theme.TitaniumSpecularEdge
import com.example.ui.viewmodel.AiImageGenUiState
import com.example.ui.viewmodel.StudioUiState

@Composable
fun MotionStudioScreen(
    uiState: StudioUiState,
    galleryRecords: List<GeneratedMediaRecord>,
    isOnline: Boolean,
    onSetTitle: (String) -> Unit,
    onSetPrompt: (String) -> Unit,
    onSetFormat: (MediaOutputFormat) -> Unit,
    onSetInputMode: (StudioInputMode) -> Unit,
    onSetAspectRatio: (StudioAspectRatio) -> Unit,
    onSetQualityPreset: (StudioQualityPreset) -> Unit,
    onSetFps: (Int) -> Unit,
    onSetGifLoopInfinite: (Boolean) -> Unit,
    onSetVisualStyle: (MotionVisualStyle) -> Unit,
    onSetTransition: (SceneTransition) -> Unit,
    onDraftStoryboard: (Boolean) -> Unit,
    onAddPhotos: (List<android.net.Uri>) -> Unit,
    onAddEmptyScene: () -> Unit,
    onUpdateScene: (StoryboardScene) -> Unit,
    onRemoveScene: (String) -> Unit,
    onGenerate: () -> Unit,
    onCancelGeneration: () -> Unit,
    onDeleteRecord: (GeneratedMediaRecord) -> Unit,
    onSaveRecordToGallery: (GeneratedMediaRecord, (GeneratedMediaRecord) -> Unit) -> Unit,
    aiImageState: AiImageGenUiState = AiImageGenUiState.Idle,
    onGenerateAiImage: ((String) -> Unit)? = null,
    onClearAiImage: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var editingScene by remember { mutableStateOf<StoryboardScene?>(null) }
    var pendingSafRecord by remember { mutableStateOf<GeneratedMediaRecord?>(null) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(),
    ) { uris ->
        if (uris.isNotEmpty()) {
            onAddPhotos(uris)
        }
    }

    val safCreateGifLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("image/gif"),
    ) { uri ->
        val rec = pendingSafRecord
        pendingSafRecord = null
        if (uri != null && rec != null) {
            runCatching { DeviceMediaExporter.copyRecordToUri(context, rec, uri) }
        }
    }

    val safCreateVideoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("video/mp4"),
    ) { uri ->
        val rec = pendingSafRecord
        pendingSafRecord = null
        if (uri != null && rec != null) {
            runCatching { DeviceMediaExporter.copyRecordToUri(context, rec, uri) }
        }
    }

    fun launchSave(record: GeneratedMediaRecord) {
        onSaveRecordToGallery(record) { fallbackRecord ->
            pendingSafRecord = fallbackRecord
            val fileName = "reds_ai_${fallbackRecord.createdAt}.${fallbackRecord.format.extension}"
            if (fallbackRecord.format == MediaOutputFormat.GIF) {
                safCreateGifLauncher.launch(fileName)
            } else {
                safCreateVideoLauncher.launch(fileName)
            }
        }
    }

    fun launchShare(record: GeneratedMediaRecord) {
        runCatching {
            val intent = DeviceMediaExporter.buildShareIntent(context, record)
            context.startActivity(Intent.createChooser(intent, "Share ${record.format.label}"))
        }
    }

    val spec = uiState.toProjectSpec()

    StudioAtmosphericBackdrop(
        modifier = modifier.fillMaxSize(),
        intensity = 0.95f,
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
        val isWide = maxWidth >= 840.dp

        if (isWide) {
            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Column(
                    modifier = Modifier
                        .weight(0.45f)
                        .fillMaxHeight(),
                ) {
                    StudioHeroArtworkBanner(
                        artworkRes = R.drawable.img_motion_studio,
                        title = "Motion & AI Studio",
                        subtitle = "AI image generation plus unrestricted GIF & MP4 reels",
                        badgeLabel = "STUDIO",
                        height = 118.dp,
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    StudioPreviewPlayer(spec = spec)
                    Spacer(modifier = Modifier.height(12.dp))
                    StudioExportActionCard(
                        uiState = uiState,
                        onGenerate = onGenerate,
                        onCancel = onCancelGeneration,
                        onSaveCompleted = ::launchSave,
                        onShareCompleted = ::launchShare,
                    )
                }

                StudioControlsAndGalleryList(
                    modifier = Modifier
                        .weight(0.55f)
                        .fillMaxHeight(),
                    showTopPreview = false,
                    uiState = uiState,
                    galleryRecords = galleryRecords,
                    isOnline = isOnline,
                    onSetTitle = onSetTitle,
                    onSetPrompt = onSetPrompt,
                    onSetFormat = onSetFormat,
                    onSetInputMode = onSetInputMode,
                    onSetAspectRatio = onSetAspectRatio,
                    onSetQualityPreset = onSetQualityPreset,
                    onSetFps = onSetFps,
                    onSetGifLoopInfinite = onSetGifLoopInfinite,
                    onSetVisualStyle = onSetVisualStyle,
                    onSetTransition = onSetTransition,
                    onDraftStoryboard = onDraftStoryboard,
                    onPickPhotos = {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                        )
                    },
                    onAddEmptyScene = onAddEmptyScene,
                    onEditScene = { editingScene = it },
                    onRemoveScene = onRemoveScene,
                    onGenerate = onGenerate,
                    onCancelGeneration = onCancelGeneration,
                    onSaveRecord = ::launchSave,
                    onShareRecord = ::launchShare,
                    onDeleteRecord = onDeleteRecord,
                    aiImageState = aiImageState,
                    onGenerateAiImage = onGenerateAiImage,
                    onClearAiImage = onClearAiImage,
                )
            }
        } else {
            StudioControlsAndGalleryList(
                modifier = Modifier
                    .widthIn(max = 680.dp)
                    .fillMaxSize()
                    .align(Alignment.TopCenter),
                showTopPreview = true,
                uiState = uiState,
                galleryRecords = galleryRecords,
                isOnline = isOnline,
                onSetTitle = onSetTitle,
                onSetPrompt = onSetPrompt,
                onSetFormat = onSetFormat,
                onSetInputMode = onSetInputMode,
                onSetAspectRatio = onSetAspectRatio,
                onSetQualityPreset = onSetQualityPreset,
                onSetFps = onSetFps,
                onSetGifLoopInfinite = onSetGifLoopInfinite,
                onSetVisualStyle = onSetVisualStyle,
                onSetTransition = onSetTransition,
                onDraftStoryboard = onDraftStoryboard,
                onPickPhotos = {
                    photoPickerLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                    )
                },
                onAddEmptyScene = onAddEmptyScene,
                onEditScene = { editingScene = it },
                onRemoveScene = onRemoveScene,
                onGenerate = onGenerate,
                onCancelGeneration = onCancelGeneration,
                onSaveRecord = ::launchSave,
                onShareRecord = ::launchShare,
                onDeleteRecord = onDeleteRecord,
                aiImageState = aiImageState,
                onGenerateAiImage = onGenerateAiImage,
                onClearAiImage = onClearAiImage,
            )
        }
    }
    }

    editingScene?.let { scene ->
        SceneEditorDialog(
            scene = scene,
            onDismiss = { editingScene = null },
            onSave = { updated ->
                onUpdateScene(updated)
                editingScene = null
            },
        )
    }
}

@Composable
private fun StudioControlsAndGalleryList(
    modifier: Modifier,
    showTopPreview: Boolean,
    uiState: StudioUiState,
    galleryRecords: List<GeneratedMediaRecord>,
    isOnline: Boolean,
    onSetTitle: (String) -> Unit,
    onSetPrompt: (String) -> Unit,
    onSetFormat: (MediaOutputFormat) -> Unit,
    onSetInputMode: (StudioInputMode) -> Unit,
    onSetAspectRatio: (StudioAspectRatio) -> Unit,
    onSetQualityPreset: (StudioQualityPreset) -> Unit,
    onSetFps: (Int) -> Unit,
    onSetGifLoopInfinite: (Boolean) -> Unit,
    onSetVisualStyle: (MotionVisualStyle) -> Unit,
    onSetTransition: (SceneTransition) -> Unit,
    onDraftStoryboard: (Boolean) -> Unit,
    onPickPhotos: () -> Unit,
    onAddEmptyScene: () -> Unit,
    onEditScene: (StoryboardScene) -> Unit,
    onRemoveScene: (String) -> Unit,
    onGenerate: () -> Unit,
    onCancelGeneration: () -> Unit,
    onSaveRecord: (GeneratedMediaRecord) -> Unit,
    onShareRecord: (GeneratedMediaRecord) -> Unit,
    onDeleteRecord: (GeneratedMediaRecord) -> Unit,
    aiImageState: AiImageGenUiState = AiImageGenUiState.Idle,
    onGenerateAiImage: ((String) -> Unit)? = null,
    onClearAiImage: (() -> Unit)? = null,
) {
    val fieldColors = luxuryTextFieldColors()

    LazyColumn(
        modifier = modifier.testTag("studio_scroll_list"),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        contentPadding = PaddingValues(bottom = 24.dp),
    ) {
        if (showTopPreview) {
            item(key = "header") {
                StudioHeroArtworkBanner(
                    artworkRes = R.drawable.img_motion_studio,
                    title = "Motion & AI Studio",
                    subtitle = "Custom artwork & unrestricted GIF / MP4 reels",
                    badgeLabel = "Studio",
                    height = 122.dp,
                )
            }
            item(key = "preview") {
                StudioPreviewPlayer(spec = uiState.toProjectSpec())
            }
        }

        if (onGenerateAiImage != null) {
            item(key = "ai_image_studio") {
                AiImageStudioCard(
                    state = aiImageState,
                    isOnline = isOnline,
                    onGenerate = onGenerateAiImage,
                    onClear = { onClearAiImage?.invoke() },
                    fieldColors = fieldColors,
                )
            }
        }

        // Format + Source Mode Card
        item(key = "format_source") {
            LuxuryGlassCard(contentPadding = PaddingValues(18.dp)) {
                Text("Output Format", style = MaterialTheme.typography.titleSmall, color = PlatinumText)
                Spacer(modifier = Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MediaOutputFormat.entries.forEach { fmt ->
                        val selected = uiState.format == fmt
                        FilterChip(
                            selected = selected,
                            onClick = { onSetFormat(fmt) },
                            shape = LuxuryChipShape,
                            border = luxuryChipBorder(selected = selected),
                            leadingIcon = {
                                Icon(
                                    imageVector = if (fmt == MediaOutputFormat.GIF) Icons.Filled.GifBox else Icons.Filled.MovieCreation,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                            },
                            label = { Text(fmt.label) },
                            colors = luxuryChipColors(),
                            modifier = Modifier.testTag("studio_format_${fmt.name.lowercase()}"),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                Text("Source Mode", style = MaterialTheme.typography.titleSmall, color = PlatinumText)
                Spacer(modifier = Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StudioInputMode.entries.forEach { mode ->
                        val selected = uiState.inputMode == mode
                        FilterChip(
                            selected = selected,
                            onClick = { onSetInputMode(mode) },
                            shape = LuxuryChipShape,
                            border = luxuryChipBorder(selected = selected),
                            label = { Text(mode.label) },
                            colors = luxuryChipColors(),
                            modifier = Modifier.testTag("studio_mode_${mode.name.lowercase()}"),
                        )
                    }
                }

                if (uiState.inputMode == StudioInputMode.PHOTO_SLIDESHOW) {
                    Spacer(modifier = Modifier.height(12.dp))
                    LuxurySecondaryButton(
                        onClick = onPickPhotos,
                        accentBorder = CrimsonHover.copy(alpha = 0.5f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("studio_pick_photos_button"),
                    ) {
                        Icon(Icons.Outlined.PhotoLibrary, contentDescription = null, tint = CrimsonHover, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Pick Photos from Gallery", color = PlatinumText)
                    }
                }
            }
        }

        // Storyboard & Idea Prompt Card
        item(key = "prompt_director") {
            LuxuryGlassCard(contentPadding = PaddingValues(18.dp)) {
                Text("Storyboard Director", style = MaterialTheme.typography.titleSmall, color = PlatinumText)
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = uiState.title,
                    onValueChange = onSetTitle,
                    label = { Text("Clip Title") },
                    singleLine = true,
                    shape = LuxuryInputShape,
                    colors = fieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("studio_title_input"),
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = uiState.prompt,
                    onValueChange = onSetPrompt,
                    label = { Text("Describe the idea, scenes, or captions") },
                    minLines = 2,
                    maxLines = 4,
                    shape = LuxuryInputShape,
                    colors = fieldColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("studio_prompt_input"),
                )
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    LuxuryPrimaryButton(
                        onClick = { onDraftStoryboard(true) },
                        enabled = isOnline && uiState.generationState !is StudioGenerationState.DraftingStoryboard,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("studio_ai_storyboard_button"),
                    ) {
                        Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (isOnline) "AI Storyboard" else "Offline", color = Color.White, style = MaterialTheme.typography.labelLarge)
                    }
                    LuxurySecondaryButton(
                        onClick = { onDraftStoryboard(false) },
                        enabled = uiState.generationState !is StudioGenerationState.DraftingStoryboard,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("studio_local_storyboard_button"),
                    ) {
                        Text("Local Scenes", color = PlatinumText)
                    }
                }
            }
        }

        // Scenes Timeline Card
        item(key = "scenes_timeline") {
            LuxuryGlassCard(contentPadding = PaddingValues(18.dp)) {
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
                            text = "Scenes",
                            style = MaterialTheme.typography.titleSmall,
                            color = PlatinumText,
                        )
                        LuxuryBadge(text = "${uiState.scenes.size}", accentColor = AshText)
                    }
                    TextButton(
                        onClick = onAddEmptyScene,
                        modifier = Modifier.testTag("studio_add_scene_button"),
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = null, tint = CrimsonHover, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Add Scene", color = CrimsonHover)
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    uiState.scenes.forEachIndexed { index, scene ->
                        Surface(
                            color = ObsidianCardSubtle,
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, TitaniumSpecularEdge),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${index + 1}. ${scene.headline}",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = PlatinumText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = buildString {
                                            append(String.format(java.util.Locale.US, "%.1fs", scene.durationMs / 1000f))
                                            append(" · ")
                                            append(if (scene.photoUriString != null) "Photo" else scene.motionPattern.label)
                                            if (scene.subcaption.isNotBlank()) {
                                                append(" · ")
                                                append(scene.subcaption)
                                            }
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = AshText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                IconButton(onClick = { onEditScene(scene) }) {
                                    Icon(Icons.Outlined.Edit, contentDescription = "Edit scene", tint = AshText)
                                }
                                IconButton(onClick = { onRemoveScene(scene.id) }) {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Remove scene", tint = ErrorCrimson)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Unrestricted Encoding & Style Settings Card
        item(key = "encoding_settings") {
            LuxuryGlassCard(contentPadding = PaddingValues(18.dp)) {
                Text("Quality & Style", style = MaterialTheme.typography.titleSmall, color = PlatinumText)
                Spacer(modifier = Modifier.height(12.dp))

                Text("Resolution", style = MaterialTheme.typography.labelMedium, color = AshText)
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    StudioQualityPreset.entries.forEach { preset ->
                        val selected = uiState.qualityPreset == preset
                        FilterChip(
                            selected = selected,
                            onClick = { onSetQualityPreset(preset) },
                            shape = LuxuryChipShape,
                            border = luxuryChipBorder(selected = selected),
                            label = { Text(preset.label) },
                            colors = luxuryChipColors(),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                Text("Aspect Ratio", style = MaterialTheme.typography.labelMedium, color = AshText)
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    StudioAspectRatio.entries.forEach { ratio ->
                        val selected = uiState.aspectRatio == ratio
                        FilterChip(
                            selected = selected,
                            onClick = { onSetAspectRatio(ratio) },
                            shape = LuxuryChipShape,
                            border = luxuryChipBorder(selected = selected),
                            label = { Text(ratio.label) },
                            colors = luxuryChipColors(),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                Text("Frame Rate", style = MaterialTheme.typography.labelMedium, color = AshText)
                Spacer(modifier = Modifier.height(6.dp))
                val fpsOptions = if (uiState.format == MediaOutputFormat.GIF) {
                    listOf(10, 15, 20, 24)
                } else {
                    listOf(15, 24, 30, 60)
                }
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    fpsOptions.forEach { fps ->
                        val selected = uiState.fps == fps
                        FilterChip(
                            selected = selected,
                            onClick = { onSetFps(fps) },
                            shape = LuxuryChipShape,
                            border = luxuryChipBorder(selected = selected),
                            label = { Text("$fps fps") },
                            colors = luxuryChipColors(),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                Text("Visual Theme", style = MaterialTheme.typography.labelMedium, color = AshText)
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    MotionVisualStyle.entries.forEach { style ->
                        val selected = uiState.visualStyle == style
                        FilterChip(
                            selected = selected,
                            onClick = { onSetVisualStyle(style) },
                            shape = LuxuryChipShape,
                            border = luxuryChipBorder(selected = selected),
                            label = { Text(style.label) },
                            colors = luxuryChipColors(),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                Text("Transition", style = MaterialTheme.typography.labelMedium, color = AshText)
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SceneTransition.entries.forEach { tr ->
                        val selected = uiState.transition == tr
                        FilterChip(
                            selected = selected,
                            onClick = { onSetTransition(tr) },
                            shape = LuxuryChipShape,
                            border = luxuryChipBorder(selected = selected),
                            label = { Text(tr.label) },
                            colors = luxuryChipColors(),
                        )
                    }
                }

                if (uiState.format == MediaOutputFormat.GIF) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("Loop GIF Infinitely", style = MaterialTheme.typography.bodyMedium, color = PlatinumText)
                        Switch(
                            checked = uiState.gifLoopInfinite,
                            onCheckedChange = onSetGifLoopInfinite,
                            colors = SwitchDefaults.colors(checkedTrackColor = CrimsonPrimary),
                        )
                    }
                }
            }
        }

        if (showTopPreview) {
            item(key = "export_action") {
                StudioExportActionCard(
                    uiState = uiState,
                    onGenerate = onGenerate,
                    onCancel = onCancelGeneration,
                    onSaveCompleted = onSaveRecord,
                    onShareCompleted = onShareRecord,
                )
            }
        }

        // Creations Gallery Section
        item(key = "gallery_header") {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(top = 6.dp, start = 4.dp),
            ) {
                Text(
                    text = "Saved Creations",
                    style = MaterialTheme.typography.labelLarge,
                    color = AshText,
                )
                LuxuryBadge(text = "${galleryRecords.size}", accentColor = AshText)
            }
        }

        if (galleryRecords.isEmpty()) {
            item(key = "gallery_empty") {
                LuxuryGlassCard(contentPadding = PaddingValues(18.dp)) {
                    Text(
                        text = "No generated GIFs or videos yet. Render your first clip above — no watermarks or limits.",
                        style = MaterialTheme.typography.bodySmall,
                        color = AshText,
                    )
                }
            }
        } else {
            items(galleryRecords, key = { it.id }) { record ->
                GeneratedMediaCard(
                    record = record,
                    onSaveToGallery = { onSaveRecord(record) },
                    onShare = { onShareRecord(record) },
                    onDelete = { onDeleteRecord(record) },
                )
            }
        }
    }
}

@Composable
private fun StudioExportActionCard(
    uiState: StudioUiState,
    onGenerate: () -> Unit,
    onCancel: () -> Unit,
    onSaveCompleted: (GeneratedMediaRecord) -> Unit,
    onShareCompleted: (GeneratedMediaRecord) -> Unit,
) {
    LuxuryGlassCard(
        elevated = true,
        highlighted = true,
        contentPadding = PaddingValues(18.dp),
    ) {
        when (val state = uiState.generationState) {
            is StudioGenerationState.Idle -> {
                LuxuryPrimaryButton(
                    onClick = onGenerate,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("studio_generate_button"),
                ) {
                    Text(
                        text = "Generate ${uiState.format.label} · No Watermark",
                        color = Color.White,
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
            is StudioGenerationState.DraftingStoryboard -> {
                Text(state.message, style = MaterialTheme.typography.bodyMedium, color = PlatinumText)
                Spacer(modifier = Modifier.height(10.dp))
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(RoundedCornerShape(50)),
                    color = CrimsonHover,
                    trackColor = GraphiteElevated,
                )
            }
            is StudioGenerationState.Rendering -> {
                Text(state.stageLabel, style = MaterialTheme.typography.bodyMedium, color = PlatinumText)
                Spacer(modifier = Modifier.height(10.dp))
                LinearProgressIndicator(
                    progress = { state.progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(RoundedCornerShape(50)),
                    color = CrimsonHover,
                    trackColor = GraphiteElevated,
                )
                Spacer(modifier = Modifier.height(10.dp))
                LuxurySecondaryButton(
                    onClick = onCancel,
                    accentBorder = ErrorCrimson.copy(alpha = 0.45f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Outlined.Cancel, contentDescription = null, tint = ErrorCrimson, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Cancel Render", color = ErrorCrimson)
                }
            }
            is StudioGenerationState.Completed -> {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.CheckCircle, contentDescription = null, tint = EmeraldStatus)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Ready: ${state.record.title} (${formatFileSize(state.record.fileSizeBytes)})",
                        style = MaterialTheme.typography.titleSmall,
                        color = PlatinumText,
                        modifier = Modifier.weight(1f),
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LuxuryPrimaryButton(
                        onClick = { onSaveCompleted(state.record) },
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Outlined.Download, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Save", color = Color.White, style = MaterialTheme.typography.labelLarge)
                    }
                    LuxurySecondaryButton(
                        onClick = { onShareCompleted(state.record) },
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Outlined.Share, contentDescription = null, tint = PlatinumText, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Share", color = PlatinumText)
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                TextButton(onClick = onGenerate, modifier = Modifier.fillMaxWidth()) {
                    Text("Render New Version", color = AshText)
                }
            }
            is StudioGenerationState.Error -> {
                Text(state.message, style = MaterialTheme.typography.bodySmall, color = ErrorCrimson)
                Spacer(modifier = Modifier.height(10.dp))
                LuxuryPrimaryButton(
                    onClick = onGenerate,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Retry ${uiState.format.label}", color = Color.White, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
private fun GeneratedMediaCard(
    record: GeneratedMediaRecord,
    onSaveToGallery: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit,
) {
    LuxuryGlassCard(
        shape = RoundedCornerShape(18.dp),
        contentPadding = PaddingValues(14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(CrimsonContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (record.format == MediaOutputFormat.GIF) Icons.Filled.GifBox else Icons.Filled.MovieCreation,
                    contentDescription = record.format.label,
                    tint = CrimsonHover,
                    modifier = Modifier.size(22.dp),
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = record.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = PlatinumText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${record.format.extension.uppercase()} · ${record.width}×${record.height} · ${record.fps}fps · ${formatFileSize(record.fileSizeBytes)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = AshText,
                )
                Text(
                    text = formatRelativeTimestamp(record.createdAt),
                    style = MaterialTheme.typography.labelSmall,
                    color = SteelText,
                )
            }
            IconButton(onClick = onSaveToGallery) {
                Icon(Icons.Outlined.Download, contentDescription = "Save to gallery", tint = PlatinumText)
            }
            IconButton(onClick = onShare) {
                Icon(Icons.Outlined.Share, contentDescription = "Share media", tint = AshText)
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete media", tint = ErrorCrimson)
            }
        }
    }
}

@Composable
private fun SceneEditorDialog(
    scene: StoryboardScene,
    onDismiss: () -> Unit,
    onSave: (StoryboardScene) -> Unit,
) {
    var headline by remember(scene.id) { mutableStateOf(scene.headline) }
    var subcaption by remember(scene.id) { mutableStateOf(scene.subcaption) }
    var durationMs by remember(scene.id) { mutableLongStateOf(scene.durationMs) }
    var pattern by remember(scene.id) { mutableStateOf(scene.motionPattern) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ObsidianDialog,
        shape = LuxuryDialogShape,
        title = { Text("Edit Scene", color = PlatinumText, style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = headline,
                    onValueChange = { headline = it },
                    label = { Text("Headline") },
                    singleLine = true,
                    shape = LuxuryInputShape,
                    colors = luxuryTextFieldColors(),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = subcaption,
                    onValueChange = { subcaption = it },
                    label = { Text("Subcaption") },
                    maxLines = 3,
                    shape = LuxuryInputShape,
                    colors = luxuryTextFieldColors(),
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    text = "Duration: ${String.format(java.util.Locale.US, "%.1fs", durationMs / 1000f)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = AshText,
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(1000L, 1800L, 2500L, 4000L, 6000L).forEach { dur ->
                        val selected = durationMs == dur
                        FilterChip(
                            selected = selected,
                            onClick = { durationMs = dur },
                            shape = LuxuryChipShape,
                            border = luxuryChipBorder(selected = selected),
                            colors = luxuryChipColors(),
                            label = { Text("${dur / 1000f}s") },
                        )
                    }
                }
                Text("Motion Pattern", style = MaterialTheme.typography.labelMedium, color = AshText)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SceneMotionPattern.entries.forEach { p ->
                        val selected = pattern == p
                        FilterChip(
                            selected = selected,
                            onClick = { pattern = p },
                            shape = LuxuryChipShape,
                            border = luxuryChipBorder(selected = selected),
                            colors = luxuryChipColors(),
                            label = { Text(p.label) },
                        )
                    }
                }
            }
        },
        confirmButton = {
            LuxuryPrimaryButton(
                onClick = {
                    onSave(
                        scene.copy(
                            headline = headline.trim().ifBlank { "Scene" },
                            subcaption = subcaption.trim(),
                            durationMs = durationMs,
                            motionPattern = pattern,
                        ),
                    )
                },
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
            ) {
                Text("Save", color = Color.White, style = MaterialTheme.typography.labelLarge)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = AshText)
            }
        },
    )
}

@Composable
private fun AiImageStudioCard(
    state: AiImageGenUiState,
    isOnline: Boolean,
    onGenerate: (String) -> Unit,
    onClear: () -> Unit,
    fieldColors: androidx.compose.material3.TextFieldColors,
) {
    var imagePrompt by remember { mutableStateOf("") }
    LuxuryGlassCard(
        elevated = true,
        highlighted = true,
        contentPadding = PaddingValues(18.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(CrimsonContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Filled.AutoAwesome,
                        contentDescription = null,
                        tint = CrimsonHover,
                        modifier = Modifier.size(18.dp),
                    )
                }
                Text(
                    text = "AI Image Studio",
                    style = MaterialTheme.typography.titleSmall,
                    color = PlatinumText,
                )
            }
            if (state is AiImageGenUiState.Success) {
                IconButton(onClick = onClear) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "Clear generated image",
                        tint = AshText,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "Generate custom high-resolution artwork with Gemini Nano Banana 2.1.",
            style = MaterialTheme.typography.bodySmall,
            color = AshText,
        )
        Spacer(modifier = Modifier.height(10.dp))
        OutlinedTextField(
            value = imagePrompt,
            onValueChange = { imagePrompt = it },
            placeholder = { Text("Describe the scene, lighting, mood, or subject…", color = SteelText) },
            minLines = 2,
            maxLines = 3,
            shape = LuxuryInputShape,
            colors = fieldColors,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("ai_image_prompt_input"),
        )
        Spacer(modifier = Modifier.height(12.dp))
        LuxuryPrimaryButton(
            onClick = { onGenerate(imagePrompt) },
            enabled = isOnline && state !is AiImageGenUiState.Loading && imagePrompt.isNotBlank(),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("ai_image_generate_button"),
        ) {
            if (state is AiImageGenUiState.Loading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    color = Color.White,
                    strokeWidth = 2.dp,
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Generating Artwork…", color = Color.White, style = MaterialTheme.typography.labelLarge)
            } else {
                Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (isOnline) "Generate AI Image" else "Offline — Connect to Generate",
                    color = Color.White,
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }

        when (state) {
            is AiImageGenUiState.Idle -> Unit
            is AiImageGenUiState.Loading -> {
                Spacer(modifier = Modifier.height(10.dp))
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(RoundedCornerShape(50)),
                    color = CrimsonHover,
                    trackColor = GraphiteElevated,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Rendering your image — usually 15–45 seconds.",
                    style = MaterialTheme.typography.labelSmall,
                    color = AshText,
                )
            }
            is AiImageGenUiState.Success -> {
                Spacer(modifier = Modifier.height(14.dp))
                Image(
                    bitmap = state.bitmap.asImageBitmap(),
                    contentDescription = state.prompt,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .clip(RoundedCornerShape(20.dp)),
                )
            }
            is AiImageGenUiState.Error -> {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = state.message,
                    style = MaterialTheme.typography.bodySmall,
                    color = ErrorCrimson,
                )
            }
        }
    }
}

private fun formatFileSize(bytes: Long): String {
    return when {
        bytes < 1024L -> "${bytes} B"
        bytes < 1024L * 1024L -> "${bytes / 1024L} KB"
        else -> String.format(java.util.Locale.US, "%.2f MB", bytes / (1024f * 1024f))
    }
}
