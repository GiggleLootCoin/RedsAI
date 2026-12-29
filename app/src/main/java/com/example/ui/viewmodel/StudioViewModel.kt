package com.example.ui.viewmodel

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.core.audio.RedsSoundEngine
import com.example.core.network.ConnectivityMonitor
import com.example.data.ai.GeminiImageGeneratorEngine
import com.example.data.ai.GeneratedImageResult
import com.example.data.local.LocalMemoryRepository
import com.example.data.media.DeviceMediaExporter
import com.example.domain.ai.AiProviderRouter
import com.example.domain.model.GeneratedMediaRecord
import com.example.domain.model.MediaOutputFormat
import com.example.domain.model.MotionProjectSpec
import com.example.domain.model.MotionVisualStyle
import com.example.domain.model.SceneMotionPattern
import com.example.domain.model.SceneTransition
import com.example.domain.model.StoryboardScene
import com.example.domain.model.StudioAspectRatio
import com.example.domain.model.StudioGenerationState
import com.example.domain.model.StudioInputMode
import com.example.domain.model.StudioQualityPreset
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID

private const val TAG = "StudioViewModel"

data class StudioUiState(
    val title: String = "Red's AI Motion",
    val prompt: String = "Personal intelligence that thinks clearly, remembers locally, and creates without limits.",
    val format: MediaOutputFormat = MediaOutputFormat.GIF,
    val inputMode: StudioInputMode = StudioInputMode.PROMPT_STORYBOARD,
    val aspectRatio: StudioAspectRatio = StudioAspectRatio.SQUARE_1_1,
    val qualityPreset: StudioQualityPreset = StudioQualityPreset.HD_720,
    val fps: Int = 15,
    val gifLoopInfinite: Boolean = true,
    val visualStyle: MotionVisualStyle = MotionVisualStyle.CRIMSON_NOIR,
    val transition: SceneTransition = SceneTransition.CROSSFADE,
    val scenes: List<StoryboardScene> = defaultStarterScenes(),
    val generationState: StudioGenerationState = StudioGenerationState.Idle,
    val statusMessage: String? = null,
) {
    fun toProjectSpec(): MotionProjectSpec = MotionProjectSpec(
        title = title,
        prompt = prompt,
        format = format,
        inputMode = inputMode,
        aspectRatio = aspectRatio,
        qualityPreset = qualityPreset,
        fps = fps,
        gifLoopInfinite = gifLoopInfinite,
        visualStyle = visualStyle,
        transition = transition,
        scenes = scenes,
    )
}

private fun defaultStarterScenes(): List<StoryboardScene> = listOf(
    StoryboardScene(
        headline = "Red's AI Motion Studio",
        subcaption = "Unrestricted · Free · Zero Watermarks",
        durationMs = 2200L,
        motionPattern = SceneMotionPattern.ORBIT_PULSE,
    ),
    StoryboardScene(
        headline = "Create GIFs & HD Videos",
        subcaption = "Kinetic typography, storyboards, and photo reels",
        durationMs = 2200L,
        motionPattern = SceneMotionPattern.WAVE_HORIZON,
    ),
    StoryboardScene(
        headline = "Rendered Locally On Device",
        subcaption = "Export directly to your gallery anytime",
        durationMs = 2200L,
        motionPattern = SceneMotionPattern.PARTICLE_DRIFT,
    ),
)

sealed interface AiImageGenUiState {
    data object Idle : AiImageGenUiState
    data object Loading : AiImageGenUiState
    data class Success(val bitmap: Bitmap, val prompt: String) : AiImageGenUiState
    data class Error(val message: String) : AiImageGenUiState
}

class StudioViewModel(
    private val localRepository: LocalMemoryRepository,
    private val aiRouter: AiProviderRouter,
    private val connectivityMonitor: ConnectivityMonitor,
    private val imageGeneratorEngine: GeminiImageGeneratorEngine? = null,
) : ViewModel() {

    private val _uiState = MutableStateFlow(StudioUiState())
    val uiState: StateFlow<StudioUiState> = _uiState.asStateFlow()

    private val _aiImageState = MutableStateFlow<AiImageGenUiState>(AiImageGenUiState.Idle)
    val aiImageState: StateFlow<AiImageGenUiState> = _aiImageState.asStateFlow()

    val isOnline: StateFlow<Boolean> = connectivityMonitor.isOnline

    fun generateAiImage(prompt: String) {
        val engine = imageGeneratorEngine ?: run {
            _aiImageState.value = AiImageGenUiState.Error("AI Image Studio is not configured.")
            return
        }
        if (!connectivityMonitor.isOnline.value) {
            _aiImageState.value = AiImageGenUiState.Error("AI image generation requires an internet connection.")
            return
        }
        if (prompt.isBlank()) {
            _aiImageState.value = AiImageGenUiState.Error("Describe the image you want to create.")
            return
        }
        viewModelScope.launch {
            _aiImageState.value = AiImageGenUiState.Loading
            when (val res = engine.generate(prompt)) {
                is GeneratedImageResult.Success -> {
                    RedsSoundEngine.playComplete()
                    _aiImageState.value = AiImageGenUiState.Success(res.bitmap, prompt.trim())
                }
                is GeneratedImageResult.Error -> {
                    RedsSoundEngine.playError()
                    _aiImageState.value = AiImageGenUiState.Error(res.message)
                }
            }
        }
    }

    fun clearAiImage() {
        _aiImageState.value = AiImageGenUiState.Idle
    }

    val galleryRecords: StateFlow<List<GeneratedMediaRecord>> = localRepository.observeGeneratedMedia()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = emptyList(),
        )

    private var activeJob: Job? = null

    fun setTitle(title: String) {
        _uiState.update { it.copy(title = title) }
    }

    fun setPrompt(prompt: String) {
        _uiState.update { it.copy(prompt = prompt) }
    }

    fun setFormat(format: MediaOutputFormat) {
        _uiState.update { state ->
            val adjustedFps = when (format) {
                MediaOutputFormat.GIF -> state.fps.coerceIn(8, 24)
                MediaOutputFormat.MP4_VIDEO -> if (state.fps < 24) 24 else state.fps.coerceIn(12, 60)
            }
            state.copy(format = format, fps = adjustedFps)
        }
    }

    fun setInputMode(mode: StudioInputMode) {
        _uiState.update { it.copy(inputMode = mode) }
    }

    fun setAspectRatio(ratio: StudioAspectRatio) {
        _uiState.update { it.copy(aspectRatio = ratio) }
    }

    fun setQualityPreset(preset: StudioQualityPreset) {
        _uiState.update { it.copy(qualityPreset = preset) }
    }

    fun setFps(fps: Int) {
        val maxFps = if (_uiState.value.format == MediaOutputFormat.GIF) 30 else 60
        _uiState.update { it.copy(fps = fps.coerceIn(6, maxFps)) }
    }

    fun setGifLoopInfinite(loop: Boolean) {
        _uiState.update { it.copy(gifLoopInfinite = loop) }
    }

    fun setVisualStyle(style: MotionVisualStyle) {
        _uiState.update { it.copy(visualStyle = style) }
    }

    fun setTransition(transition: SceneTransition) {
        _uiState.update { it.copy(transition = transition) }
    }

    fun clearStatusMessage() {
        _uiState.update { it.copy(statusMessage = null) }
    }

    fun addEmptyScene() {
        _uiState.update { state ->
            val nextIdx = state.scenes.size + 1
            val pattern = SceneMotionPattern.entries[state.scenes.size % SceneMotionPattern.entries.size]
            state.copy(
                scenes = state.scenes + StoryboardScene(
                    headline = "Scene $nextIdx",
                    subcaption = "Tap edit to customize motion & copy",
                    durationMs = 2000L,
                    motionPattern = pattern,
                ),
            )
        }
    }

    fun updateScene(updated: StoryboardScene) {
        _uiState.update { state ->
            state.copy(
                scenes = state.scenes.map { if (it.id == updated.id) updated else it },
            )
        }
    }

    fun removeScene(sceneId: String) {
        _uiState.update { state ->
            if (state.scenes.size <= 1) {
                return@update state.copy(statusMessage = "At least one scene is required.")
            }
            state.copy(scenes = state.scenes.filterNot { it.id == sceneId })
        }
    }

    fun addPhotosAsScenes(uris: List<Uri>) {
        if (uris.isEmpty()) return
        _uiState.update { state ->
            val newScenes = uris.mapIndexed { idx, uri ->
                StoryboardScene(
                    headline = state.title.ifBlank { "Frame ${state.scenes.size + idx + 1}" },
                    subcaption = if (idx == 0) state.prompt.take(56) else "",
                    durationMs = 2200L,
                    motionPattern = SceneMotionPattern.ORBIT_PULSE,
                    photoUriString = uri.toString(),
                )
            }
            val shouldReplaceStarter = state.scenes.none { it.photoUriString != null }
            val merged = if (shouldReplaceStarter) newScenes else state.scenes + newScenes
            state.copy(
                inputMode = StudioInputMode.PHOTO_SLIDESHOW,
                scenes = merged,
                statusMessage = "Added ${uris.size} photo(s) with no quantity limit.",
            )
        }
    }

    fun draftStoryboard(preferOnlineAi: Boolean) {
        val director = aiRouter.storyboardDirectorAdapter ?: return
        val rawPrompt = _uiState.value.prompt.trim()
        if (rawPrompt.isBlank()) {
            _uiState.update { it.copy(statusMessage = "Enter a prompt or idea first.") }
            return
        }

        activeJob?.cancel()
        activeJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    generationState = StudioGenerationState.DraftingStoryboard(
                        if (preferOnlineAi && connectivityMonitor.isOnline.value) {
                            "Directing animated scenes with Red's AI..."
                        } else {
                            "Building instant offline storyboard..."
                        },
                    ),
                )
            }
            try {
                val suggestion = director.createStoryboard(
                    prompt = rawPrompt,
                    preferOnlineAi = preferOnlineAi,
                )
                _uiState.update {
                    it.copy(
                        title = suggestion.title,
                        visualStyle = suggestion.style,
                        scenes = suggestion.scenes,
                        inputMode = StudioInputMode.PROMPT_STORYBOARD,
                        generationState = StudioGenerationState.Idle,
                        statusMessage = if (suggestion.usedAiDirector) {
                            "AI Director crafted ${suggestion.scenes.size} scenes."
                        } else {
                            "Built ${suggestion.scenes.size} scenes locally (offline-ready)."
                        },
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Storyboard drafting failed", e)
                _uiState.update {
                    it.copy(
                        generationState = StudioGenerationState.Error(
                            e.localizedMessage ?: "Failed to draft storyboard.",
                        ),
                    )
                }
            }
        }
    }

    fun generateMedia(appFilesDir: File) {
        val current = _uiState.value
        if (current.generationState is StudioGenerationState.Rendering) return

        val spec = current.toProjectSpec()
        RedsSoundEngine.playSend()
        activeJob?.cancel()
        activeJob = viewModelScope.launch {
            val mediaDir = File(appFilesDir, "generated_media").apply { mkdirs() }
            val fileName = "reds_${spec.format.name.lowercase()}_${System.currentTimeMillis()}.${spec.format.extension}"
            val outFile = File(mediaDir, fileName)

            _uiState.update {
                it.copy(
                    generationState = StudioGenerationState.Rendering(
                        progress = 0f,
                        currentFrame = 0,
                        totalFrames = 1,
                        stageLabel = "Preparing ${spec.format.label} renderer...",
                    ),
                )
            }

            try {
                val record = when (spec.format) {
                    MediaOutputFormat.GIF -> {
                        val adapter = aiRouter.gifGeneratorAdapter
                            ?: error("GIF generator adapter is not configured.")
                        adapter.generateGif(spec, outFile) { progress ->
                            _uiState.update {
                                it.copy(
                                    generationState = StudioGenerationState.Rendering(
                                        progress = progress.fraction,
                                        currentFrame = progress.currentFrame,
                                        totalFrames = progress.totalFrames,
                                        stageLabel = progress.stageLabel,
                                    ),
                                )
                            }
                        }
                    }
                    MediaOutputFormat.MP4_VIDEO -> {
                        val adapter = aiRouter.videoGeneratorAdapter
                            ?: error("MP4 video generator adapter is not configured.")
                        adapter.generateVideo(spec, outFile) { progress ->
                            _uiState.update {
                                it.copy(
                                    generationState = StudioGenerationState.Rendering(
                                        progress = progress.fraction,
                                        currentFrame = progress.currentFrame,
                                        totalFrames = progress.totalFrames,
                                        stageLabel = progress.stageLabel,
                                    ),
                                )
                            }
                        }
                    }
                }

                localRepository.saveGeneratedMedia(record)
                RedsSoundEngine.playComplete()
                _uiState.update {
                    it.copy(
                        generationState = StudioGenerationState.Completed(record),
                        statusMessage = "${spec.format.label} generated (${record.width}x${record.height}, ${record.frameCount} frames).",
                    )
                }
            } catch (e: CancellationException) {
                runCatching { if (outFile.exists()) outFile.delete() }
                _uiState.update {
                    it.copy(
                        generationState = StudioGenerationState.Idle,
                        statusMessage = "Generation cancelled.",
                    )
                }
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Media generation failed", e)
                RedsSoundEngine.playError()
                runCatching { if (outFile.exists()) outFile.delete() }
                _uiState.update {
                    it.copy(
                        generationState = StudioGenerationState.Error(
                            e.localizedMessage ?: "Unable to render ${spec.format.label}.",
                        ),
                    )
                }
            }
        }
    }

    fun cancelGeneration() {
        activeJob?.cancel()
    }

    fun loadPromptIntoStudio(text: String) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        _uiState.update { it.copy(prompt = clean) }
        draftStoryboard(preferOnlineAi = connectivityMonitor.isOnline.value)
    }

    fun dismissGenerationResult() {
        _uiState.update { it.copy(generationState = StudioGenerationState.Idle) }
    }

    fun saveRecordToGallery(
        context: Context,
        record: GeneratedMediaRecord,
        onRequireSafExport: (GeneratedMediaRecord) -> Unit,
    ) {
        viewModelScope.launch {
            val result = DeviceMediaExporter.saveToDeviceGallery(context, record)
            result.onSuccess { msg ->
                _uiState.update { it.copy(statusMessage = msg) }
            }.onFailure { err ->
                if (err.message == "USE_SAF_EXPORT") {
                    onRequireSafExport(record)
                } else {
                    _uiState.update {
                        it.copy(statusMessage = err.localizedMessage ?: "Failed to save to gallery.")
                    }
                }
            }
        }
    }

    fun deleteRecord(record: GeneratedMediaRecord) {
        viewModelScope.launch {
            localRepository.deleteGeneratedMedia(record)
            _uiState.update { state ->
                val resetCompleted = (state.generationState as? StudioGenerationState.Completed)?.record?.id == record.id
                state.copy(
                    generationState = if (resetCompleted) StudioGenerationState.Idle else state.generationState,
                    statusMessage = "Deleted ${record.title}.",
                )
            }
        }
    }

    companion object {
        fun factory(
            localRepository: LocalMemoryRepository,
            aiRouter: AiProviderRouter,
            connectivityMonitor: ConnectivityMonitor,
            imageGeneratorEngine: GeminiImageGeneratorEngine? = null,
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return StudioViewModel(
                    localRepository = localRepository,
                    aiRouter = aiRouter,
                    connectivityMonitor = connectivityMonitor,
                    imageGeneratorEngine = imageGeneratorEngine,
                ) as T
            }
        }
    }
}
