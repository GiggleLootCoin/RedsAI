package com.example.data.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.util.Log
import com.example.core.network.ConnectivityMonitor
import com.example.domain.ai.GifGeneratorAdapter
import com.example.domain.ai.MediaRenderProgress
import com.example.domain.ai.StoryboardDirectorAdapter
import com.example.domain.ai.StoryboardSuggestion
import com.example.domain.ai.VideoGeneratorAdapter
import com.example.domain.model.GeneratedMediaRecord
import com.example.domain.model.MediaOutputFormat
import com.example.domain.model.MotionProjectSpec
import com.example.domain.model.MotionVisualStyle
import com.example.domain.model.SceneMotionPattern
import com.example.domain.model.StoryboardScene
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.io.File
import java.util.UUID
import kotlin.math.roundToInt

private const val TAG = "MotionMediaAdapters"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

/**
 * Unrestricted, zero-cost, offline-capable GIF89a generator backed by NeuQuant + LZW.
 */
class OnDeviceGifGeneratorAdapter(
    private val context: Context,
) : GifGeneratorAdapter {
    override val adapterId: String = "on-device-gif89a-unrestricted"

    override fun isReady(): Boolean = true

    override suspend fun generateGif(
        spec: MotionProjectSpec,
        outputFile: File,
        onProgress: (MediaRenderProgress) -> Unit,
    ): GeneratedMediaRecord = withContext(Dispatchers.Default) {
        val (width, height) = spec.qualityPreset.resolveDimensions(spec.aspectRatio, MediaOutputFormat.GIF)
        val safeFps = spec.fps.coerceIn(4, 30)
        val totalDurationMs = spec.totalDurationMs.coerceAtLeast(400L)
        val frameDelayMs = (1000f / safeFps.toFloat()).roundToInt().coerceAtLeast(20)
        val totalFrames = ((totalDurationMs.toFloat() / 1000f) * safeFps.toFloat()).roundToInt().coerceAtLeast(2)

        val photoCache = MotionFrameRenderer.loadSceneBitmaps(context, spec.scenes, width, height)
        val frameBitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(frameBitmap)
        val encoder = AnimatedGifEncoder(
            repeatCount = if (spec.gifLoopInfinite) 0 else -1,
            sampleFactor = 10,
        )

        try {
            encoder.start(outputFile, width, height)
            for (frameIndex in 0 until totalFrames) {
                currentCoroutineContext().ensureActive()
                val elapsedMs = ((frameIndex.toLong() * totalDurationMs) / totalFrames.toLong())
                MotionFrameRenderer.renderFrameAtTime(
                    canvas = canvas,
                    width = width,
                    height = height,
                    spec = spec,
                    elapsedMs = elapsedMs,
                    photoCache = photoCache,
                )
                encoder.addFrame(frameBitmap, frameDelayMs)
                onProgress(
                    MediaRenderProgress(
                        currentFrame = frameIndex + 1,
                        totalFrames = totalFrames,
                        stageLabel = "Encoding GIF frame ${frameIndex + 1} / $totalFrames",
                    ),
                )
            }
            encoder.finish()
        } finally {
            frameBitmap.recycle()
            photoCache.values.forEach { bmp ->
                if (!bmp.isRecycled) bmp.recycle()
            }
        }

        val now = System.currentTimeMillis()
        GeneratedMediaRecord(
            id = UUID.randomUUID().toString(),
            title = spec.title.ifBlank { "Untitled GIF" },
            format = MediaOutputFormat.GIF,
            filePath = outputFile.absolutePath,
            width = width,
            height = height,
            fps = safeFps,
            durationMs = totalDurationMs,
            frameCount = totalFrames,
            fileSizeBytes = outputFile.length(),
            promptOrNotes = spec.prompt.ifBlank { "${spec.scenes.size} scenes · ${spec.visualStyle.label}" },
            createdAt = now,
        )
    }
}

/**
 * Unrestricted, zero-cost, offline-capable H.264 MP4 generator backed by MediaCodec + MediaMuxer.
 */
class OnDeviceVideoGeneratorAdapter(
    private val context: Context,
) : VideoGeneratorAdapter {
    override val adapterId: String = "on-device-mp4-avc-unrestricted"

    private val mp4Encoder = Mp4VideoEncoder()

    override fun isReady(): Boolean = true

    override suspend fun generateVideo(
        spec: MotionProjectSpec,
        outputFile: File,
        onProgress: (MediaRenderProgress) -> Unit,
    ): GeneratedMediaRecord = withContext(Dispatchers.Default) {
        val (width, height) = spec.qualityPreset.resolveDimensions(spec.aspectRatio, MediaOutputFormat.MP4_VIDEO)
        val safeFps = spec.fps.coerceIn(12, 60)
        val totalDurationMs = spec.totalDurationMs.coerceAtLeast(500L)
        val totalFrames = ((totalDurationMs.toFloat() / 1000f) * safeFps.toFloat()).roundToInt().coerceAtLeast(6)

        val photoCache = MotionFrameRenderer.loadSceneBitmaps(context, spec.scenes, width, height)
        try {
            mp4Encoder.encodeFramesToMp4(
                outputFile = outputFile,
                width = width,
                height = height,
                fps = safeFps,
                bitrateBps = spec.qualityPreset.videoBitrateBps,
                totalFrames = totalFrames,
                drawFrame = { frameIndex, canvas ->
                    val elapsedMs = (frameIndex.toLong() * totalDurationMs) / totalFrames.toLong()
                    MotionFrameRenderer.renderFrameAtTime(
                        canvas = canvas,
                        width = width,
                        height = height,
                        spec = spec,
                        elapsedMs = elapsedMs,
                        photoCache = photoCache,
                    )
                },
                onProgress = { current, total ->
                    onProgress(
                        MediaRenderProgress(
                            currentFrame = current,
                            totalFrames = total,
                            stageLabel = "Encoding MP4 frame $current / $total",
                        ),
                    )
                },
            )
        } finally {
            photoCache.values.forEach { bmp ->
                if (!bmp.isRecycled) bmp.recycle()
            }
        }

        val now = System.currentTimeMillis()
        GeneratedMediaRecord(
            id = UUID.randomUUID().toString(),
            title = spec.title.ifBlank { "Untitled Video" },
            format = MediaOutputFormat.MP4_VIDEO,
            filePath = outputFile.absolutePath,
            width = width,
            height = height,
            fps = safeFps,
            durationMs = totalDurationMs,
            frameCount = totalFrames,
            fileSizeBytes = outputFile.length(),
            promptOrNotes = spec.prompt.ifBlank { "${spec.scenes.size} scenes · ${spec.visualStyle.label}" },
            createdAt = now,
        )
    }
}

/**
 * Generates rich animated motion storyboards from any natural-language idea using free-tier
 * Gemini structured JSON when online, with deterministic offline synthesis fallback so there
 * are zero paywalls, zero credit caps, and zero offline lockouts.
 */
class HybridStoryboardDirectorAdapter(
    private val connectivityMonitor: ConnectivityMonitor,
) : StoryboardDirectorAdapter {

    override val adapterId: String = "hybrid-storyboard-director"

    private val storyboardSchema = Schema.obj(
        properties = mapOf(
            "title" to Schema.string(description = "Short punchy project title (2 to 5 words)"),
            "style" to Schema.enumeration(
                values = MotionVisualStyle.entries.map { it.name },
                description = "Visual palette matching the mood of the prompt",
            ),
            "scenes" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "headline" to Schema.string(description = "Crisp on-screen headline (3 to 8 words)"),
                        "subcaption" to Schema.string(description = "Supporting subtitle (0 to 10 words)"),
                        "durationMs" to Schema.integer(description = "Duration in milliseconds between 1200 and 5000"),
                        "motionPattern" to Schema.enumeration(
                            values = SceneMotionPattern.entries.map { it.name },
                            description = "Animated vector backdrop style",
                        ),
                    ),
                ),
                description = "3 to 6 sequential motion scenes",
            ),
        ),
    )

    private fun directorConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = storyboardSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = directorConfig(ThinkingLevel.LOW),
        )
    }

    private val fallbackModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = directorConfig(ThinkingLevel.MINIMAL),
        )
    }

    private fun isTransientFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || Regex("\\b(?:400|401|403)\\b").containsMatchIn(msg)) return false
            return Regex("\\b(?:429|503|504)\\b").containsMatchIn(msg) ||
                "unavailable" in msg || "overloaded" in msg || "quota" in msg
        }
        return false
    }

    override suspend fun createStoryboard(
        prompt: String,
        preferOnlineAi: Boolean,
    ): StoryboardSuggestion {
        val cleanPrompt = prompt.trim().ifBlank { "Red's AI Personal Intelligence" }
        if (!preferOnlineAi || !connectivityMonitor.isOnline.value) {
            return buildLocalDeterministicStoryboard(cleanPrompt)
        }

        val instruction = """
            Turn this idea into a kinetic motion storyboard for a GIF or short MP4 video:
            "$cleanPrompt"
            Create 3 to 5 vivid scenes with short, punchy on-screen headlines and clear subtitles.
        """.trimIndent()

        return try {
            val rawJson = try {
                withTimeout(PRIMARY_TIMEOUT_MS) {
                    collectStream(primaryModel, instruction)
                }
            } catch (e: TimeoutCancellationException) {
                currentCoroutineContext().ensureActive()
                Log.w(TAG, "Primary storyboard director timed out; switching to fast fallback", e)
                withTimeout(FALLBACK_TIMEOUT_MS) {
                    collectStream(fallbackModel, instruction)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (!isTransientFailure(e)) throw e
                Log.w(TAG, "Primary storyboard director transient error; switching to fallback", e)
                withTimeout(FALLBACK_TIMEOUT_MS) {
                    collectStream(fallbackModel, instruction)
                }
            }

            parseAiStoryboard(rawJson, cleanPrompt)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "AI storyboard unavailable; using local deterministic synthesis", e)
            buildLocalDeterministicStoryboard(cleanPrompt)
        }
    }

    private suspend fun collectStream(model: GenerativeModel, prompt: String): String {
        val sb = StringBuilder()
        model.generateContentStream(prompt).collect { chunk ->
            val delta = chunk.text
            if (!delta.isNullOrEmpty()) {
                sb.append(delta)
            }
        }
        return sb.toString()
    }

    private fun parseAiStoryboard(rawJson: String, fallbackPrompt: String): StoryboardSuggestion {
        if (rawJson.isBlank()) return buildLocalDeterministicStoryboard(fallbackPrompt)
        val obj = JSONObject(rawJson)
        val title = obj.optString("title").ifBlank { fallbackPrompt.take(32) }
        val styleName = obj.optString("style")
        val style = enumValues<MotionVisualStyle>().firstOrNull { it.name == styleName }
            ?: MotionVisualStyle.CRIMSON_NOIR
        val arr = obj.optJSONArray("scenes")
        val scenes = mutableListOf<StoryboardScene>()
        if (arr != null) {
            for (i in 0 until arr.length()) {
                val item = arr.optJSONObject(i) ?: continue
                val headline = item.optString("headline").trim()
                if (headline.isEmpty()) continue
                val sub = item.optString("subcaption").trim()
                val dur = item.optLong("durationMs", 2200L).coerceIn(800L, 10_000L)
                val patternName = item.optString("motionPattern")
                val pattern = enumValues<SceneMotionPattern>().firstOrNull { it.name == patternName }
                    ?: SceneMotionPattern.entries[i % SceneMotionPattern.entries.size]
                scenes += StoryboardScene(
                    headline = headline,
                    subcaption = sub,
                    durationMs = dur,
                    motionPattern = pattern,
                )
            }
        }
        if (scenes.isEmpty()) return buildLocalDeterministicStoryboard(fallbackPrompt)
        return StoryboardSuggestion(
            title = title,
            style = style,
            scenes = scenes,
            usedAiDirector = true,
        )
    }

    fun buildLocalDeterministicStoryboard(prompt: String): StoryboardSuggestion {
        val sentences = prompt
            .split(Regex("[.!?\n;]+"))
            .map { it.trim() }
            .filter { it.isNotEmpty() }

        val patterns = SceneMotionPattern.entries
        val scenes = if (sentences.size >= 2) {
            sentences.mapIndexed { idx, line ->
                val words = line.split(Regex("\\s+")).filter { it.isNotBlank() }
                val headline = words.take(6).joinToString(" ")
                val sub = if (words.size > 6) words.drop(6).take(10).joinToString(" ") else "Scene ${idx + 1}"
                StoryboardScene(
                    headline = headline,
                    subcaption = sub,
                    durationMs = 2200L,
                    motionPattern = patterns[idx % patterns.size],
                )
            }
        } else {
            val words = prompt.split(Regex("\\s+")).filter { it.isNotBlank() }
            val titleHeadline = words.take(5).joinToString(" ").ifBlank { "Red's AI Motion" }
            val remainder = words.drop(5).joinToString(" ")
            listOf(
                StoryboardScene(
                    headline = titleHeadline,
                    subcaption = remainder.ifBlank { "Intelligence · Clarity · Motion" },
                    durationMs = 2200L,
                    motionPattern = SceneMotionPattern.ORBIT_PULSE,
                ),
                StoryboardScene(
                    headline = "Built Without Limits",
                    subcaption = "On-device GIF & HD MP4 synthesis",
                    durationMs = 2000L,
                    motionPattern = SceneMotionPattern.WAVE_HORIZON,
                ),
                StoryboardScene(
                    headline = "Red's AI Studio",
                    subcaption = "Free · Private · Zero Watermarks",
                    durationMs = 2000L,
                    motionPattern = SceneMotionPattern.PARTICLE_DRIFT,
                ),
            )
        }

        val inferredStyle = when {
            "neon" in prompt.lowercase() || "cyber" in prompt.lowercase() -> MotionVisualStyle.KINETIC_NEON
            "gold" in prompt.lowercase() || "sun" in prompt.lowercase() -> MotionVisualStyle.SOLAR_AMBER
            "retro" in prompt.lowercase() || "vapor" in prompt.lowercase() -> MotionVisualStyle.VAPOR_HORIZON
            "clean" in prompt.lowercase() || "minimal" in prompt.lowercase() -> MotionVisualStyle.EDITORIAL_MINIMAL
            else -> MotionVisualStyle.CRIMSON_NOIR
        }

        return StoryboardSuggestion(
            title = prompt.take(36).ifBlank { "Red's Motion Clip" },
            style = inferredStyle,
            scenes = scenes,
            usedAiDirector = false,
        )
    }
}
