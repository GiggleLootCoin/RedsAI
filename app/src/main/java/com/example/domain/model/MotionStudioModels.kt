package com.example.domain.model

import java.util.UUID

enum class MediaOutputFormat(
    val label: String,
    val extension: String,
    val mimeType: String,
) {
    GIF("Animated GIF", "gif", "image/gif"),
    MP4_VIDEO("MP4 Video", "mp4", "video/mp4"),
}

enum class StudioInputMode(val label: String) {
    PROMPT_STORYBOARD("Storyboard & Text"),
    PHOTO_SLIDESHOW("Photos to Motion"),
}

enum class StudioAspectRatio(
    val label: String,
    val ratioWidth: Int,
    val ratioHeight: Int,
) {
    SQUARE_1_1("1:1 Square", 1, 1),
    PORTRAIT_9_16("9:16 Vertical", 9, 16),
    LANDSCAPE_16_9("16:9 Wide", 16, 9),
    CLASSIC_4_3("4:3 Classic", 4, 3),
}

enum class StudioQualityPreset(
    val label: String,
    val shortEdgeGif: Int,
    val shortEdgeVideo: Int,
    val videoBitrateBps: Int,
) {
    SD_480("480p Fast", 360, 480, 1_800_000),
    HD_720("720p HD", 480, 720, 4_200_000),
    FULL_HD_1080("1080p Full HD", 640, 1080, 8_000_000),
    ;

    fun resolveDimensions(aspect: StudioAspectRatio, format: MediaOutputFormat): Pair<Int, Int> {
        val base = if (format == MediaOutputFormat.GIF) shortEdgeGif else shortEdgeVideo
        val rawW: Int
        val rawH: Int
        if (aspect.ratioWidth >= aspect.ratioHeight) {
            rawH = base
            rawW = (base * aspect.ratioWidth) / aspect.ratioHeight
        } else {
            rawW = base
            rawH = (base * aspect.ratioHeight) / aspect.ratioWidth
        }
        // Align to even multiples of 16 for universal MediaCodec H.264 compatibility
        val alignedW = ((rawW + 15) / 16) * 16
        val alignedH = ((rawH + 15) / 16) * 16
        return alignedW to alignedH
    }
}

enum class MotionVisualStyle(
    val label: String,
    val bgTopHex: Long,
    val bgBottomHex: Long,
    val accentHex: Long,
    val secondaryAccentHex: Long,
    val textHex: Long,
) {
    CRIMSON_NOIR("Crimson Noir", 0xFF0A0B0E, 0xFF1A090C, 0xFFD92B3A, 0xFFFF5E6C, 0xFFF3F4F7),
    KINETIC_NEON("Kinetic Neon", 0xFF070B16, 0xFF0F1B33, 0xFF22D3EE, 0xFFF43F5E, 0xFFF8FAFC),
    EDITORIAL_MINIMAL("Editorial Ink", 0xFF141519, 0xFF23252C, 0xFFE5E7EB, 0xFFD92B3A, 0xFFFFFFFF),
    SOLAR_AMBER("Solar Amber", 0xFF120C07, 0xFF291808, 0xFFF59E0B, 0xFFEF4444, 0xFFFFFBEB),
    VAPOR_HORIZON("Vapor Horizon", 0xFF110724, 0xFF2B0B3F, 0xFFEC4899, 0xFF38BDF8, 0xFFFDF2F8),
}

enum class SceneTransition(val label: String) {
    CROSSFADE("Crossfade"),
    SLIDE_LEFT("Slide"),
    ZOOM_BURNS("Ken Burns Zoom"),
    HARD_CUT("Crisp Cut"),
}

enum class SceneMotionPattern(val label: String) {
    ORBIT_PULSE("Orbit Pulse"),
    WAVE_HORIZON("Wave Horizon"),
    PARTICLE_DRIFT("Particle Drift"),
    GRID_SCAN("Grid Scan"),
}

data class StoryboardScene(
    val id: String = UUID.randomUUID().toString(),
    val headline: String,
    val subcaption: String = "",
    val durationMs: Long = 2200L,
    val motionPattern: SceneMotionPattern = SceneMotionPattern.ORBIT_PULSE,
    val photoUriString: String? = null,
)

data class MotionProjectSpec(
    val title: String,
    val prompt: String,
    val format: MediaOutputFormat,
    val inputMode: StudioInputMode,
    val aspectRatio: StudioAspectRatio,
    val qualityPreset: StudioQualityPreset,
    val fps: Int,
    val gifLoopInfinite: Boolean = true,
    val visualStyle: MotionVisualStyle = MotionVisualStyle.CRIMSON_NOIR,
    val transition: SceneTransition = SceneTransition.CROSSFADE,
    val scenes: List<StoryboardScene>,
) {
    val totalDurationMs: Long
        get() = scenes.sumOf { it.durationMs.coerceAtLeast(400L) }.coerceAtLeast(400L)
}

data class GeneratedMediaRecord(
    val id: String,
    val title: String,
    val format: MediaOutputFormat,
    val filePath: String,
    val width: Int,
    val height: Int,
    val fps: Int,
    val durationMs: Long,
    val frameCount: Int,
    val fileSizeBytes: Long,
    val promptOrNotes: String,
    val createdAt: Long,
)

sealed interface StudioGenerationState {
    data object Idle : StudioGenerationState
    data class DraftingStoryboard(val message: String) : StudioGenerationState
    data class Rendering(
        val progress: Float,
        val currentFrame: Int,
        val totalFrames: Int,
        val stageLabel: String,
    ) : StudioGenerationState
    data class Completed(val record: GeneratedMediaRecord) : StudioGenerationState
    data class Error(val message: String) : StudioGenerationState
}
