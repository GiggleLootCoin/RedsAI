package com.example.data.ai

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.Tool
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.io.ByteArrayOutputStream
import kotlin.math.max

private const val TAG = "MultimodalAiServices"

interface SpeechToTextEngine {
    suspend fun transcribeWav(wavBytes: ByteArray): String?
}

/**
 * Transcribes 16kHz WAV audio captured by SmartMicrophoneManager using Firebase AI Logic
 * so phones with a broken primary mic work seamlessly with secondary/rear/headset mics.
 */
class GeminiSpeechTranscriber : SpeechToTextEngine {
    private val fastModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.MINIMAL
                }
            },
        )
    }

    private val backupModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.LOW
                }
            },
        )
    }

    override suspend fun transcribeWav(wavBytes: ByteArray): String? = withContext(Dispatchers.IO) {
        if (wavBytes.size < 2000) return@withContext null
        val prompt = content {
            inlineData(wavBytes, "audio/wav")
            text(
                "Transcribe the spoken words verbatim with normal punctuation. " +
                    "Return ONLY the spoken text, nothing else. " +
                    "If there is no intelligible speech, return an empty string.",
            )
        }

        try {
            val result = withTimeout(18_000L) { fastModel.generateContent(prompt) }
            val text = result.text?.trim().orEmpty()
            return@withContext text.ifBlank { null }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Fast STT failed (${e.message}); trying backup model")
        }

        return@withContext try {
            val result = withTimeout(22_000L) { backupModel.generateContent(prompt) }
            result.text?.trim()?.ifBlank { null }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Backup STT failed: ${e.message}")
            null
        }
    }
}

data class VisionAnalysisResult(
    val title: String,
    val description: String,
)

/**
 * Real multimodal Vision Understanding powered by Firebase AI Logic and zero-permission Photo Picker.
 */
class GeminiVisionAnalyzer {
    private val primaryModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.LOW
                }
            },
        )
    }

    private val fallbackModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.MINIMAL
                }
            },
        )
    }

    suspend fun loadScaledBitmap(context: Context, uri: Uri, maxEdgePx: Int = 1280): Bitmap? =
        withContext(Dispatchers.IO) {
            runCatching {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, bounds)
                }
                val longest = max(bounds.outWidth, bounds.outHeight)
                if (longest <= 0) return@runCatching null
                var sample = 1
                while (longest / (sample * 2) >= maxEdgePx) sample *= 2

                val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
                val decoded = context.contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, decodeOpts)
                } ?: return@runCatching null

                val curMax = max(decoded.width, decoded.height)
                if (curMax <= maxEdgePx) {
                    decoded
                } else {
                    val scale = maxEdgePx.toFloat() / curMax.toFloat()
                    val mat = Matrix().apply { postScale(scale, scale) }
                    Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, mat, true).also {
                        if (it !== decoded) decoded.recycle()
                    }
                }
            }.onFailure {
                Log.e(TAG, "Failed to decode image from Photo Picker", it)
            }.getOrNull()
        }

    fun compressBitmapToJpeg(bitmap: Bitmap, quality: Int = 82): ByteArray {
        val out = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, quality, out)
        return out.toByteArray()
    }

    suspend fun analyzeImageForChat(bitmap: Bitmap, userQuestion: String): String =
        withContext(Dispatchers.IO) {
            val question = userQuestion.trim().ifBlank {
                "Describe what you see clearly, noting the key details, text, or anything useful."
            }
            val jpegBytes = compressBitmapToJpeg(bitmap)
            val prompt = content {
                inlineData(jpegBytes, "image/jpeg")
                text(question)
            }
            try {
                val response = withTimeout(28_000L) { primaryModel.generateContent(prompt) }
                response.text?.trim()?.takeIf { it.isNotBlank() }
                    ?: "I looked at the image, but no analysis text was returned."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (e is TimeoutCancellationException || e is RequestTimeoutException || e is QuotaExceededException || e is ServerException) {
                    Log.w(TAG, "Vision primary transient error; switching to fallback")
                    val fb = withTimeout(30_000L) { fallbackModel.generateContent(prompt) }
                    fb.text?.trim()?.takeIf { it.isNotBlank() }
                        ?: "I looked at the image, but no analysis text was returned."
                } else {
                    throw e
                }
            }
        }

    suspend fun analyzeImageForMemoryVault(bitmap: Bitmap): VisionAnalysisResult =
        withContext(Dispatchers.IO) {
            val text = analyzeImageForChat(
                bitmap = bitmap,
                userQuestion = "Summarize this image cleanly for a personal visual observation log. " +
                    "Start the very first line with a short 3-6 word title (no markdown), " +
                    "then write a concise 2-3 sentence observation of key details, objects, or visible text.",
            )
            val lines = text.lines().map { it.trim() }.filter { it.isNotBlank() }
            val title = lines.firstOrNull()?.take(60)?.removePrefix("#")?.trim().orEmpty()
                .ifBlank { "Visual Snapshot" }
            val desc = if (lines.size > 1) lines.drop(1).joinToString(" ") else text
            VisionAnalysisResult(title = title, description = desc)
        }
}

/**
 * Grounded Web Research powered by Firebase AI Logic Google Search tool.
 */
class GeminiWebResearchEngine {
    private val groundedPrimary by lazy {
        Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.LOW
                }
            },
            tools = listOf(Tool.googleSearch()),
        )
    }

    private val groundedFallback by lazy {
        Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.MINIMAL
                }
            },
            tools = listOf(Tool.googleSearch()),
        )
    }

    suspend fun research(query: String, contextNote: String = ""): String = withContext(Dispatchers.IO) {
        val fullPrompt = buildString {
            if (contextNote.isNotBlank()) {
                append(contextNote.trim())
                append("\n\n")
            }
            append(query.trim())
        }

        val response = try {
            withTimeout(30_000L) { groundedPrimary.generateContent(fullPrompt) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Grounded research primary failed (${e.message}); trying fallback")
            withTimeout(32_000L) { groundedFallback.generateContent(fullPrompt) }
        }

        val body = response.text?.trim().orEmpty()
        val sources = response.candidates
            .firstOrNull()
            ?.groundingMetadata
            ?.groundingChunks
            .orEmpty()
            .mapNotNull { chunk ->
                val web = chunk.web
                val uri = web?.uri
                val title = web?.title
                if (!uri.isNullOrBlank()) {
                    val label = title?.takeIf { it.isNotBlank() } ?: uri
                    "- **$label** — $uri"
                } else {
                    null
                }
            }
            .distinct()
            .take(5)

        return@withContext buildString {
            append(body.ifBlank { "No grounded search answer was returned." })
            if (sources.isNotEmpty()) {
                append("\n\n### Sources\n")
                append(sources.joinToString("\n"))
            }
        }
    }
}

sealed interface GeneratedImageResult {
    data class Success(val bitmap: Bitmap) : GeneratedImageResult
    data class Error(val message: String) : GeneratedImageResult
}

/**
 * Runtime AI Image Generation powered by Gemini Nano Banana 2.1.
 * Follows strict 60s timeout and zero-mock error surfacing.
 */
class GeminiImageGeneratorEngine {
    private val imageModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-nano-banana-2.1",
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.IMAGE)
            },
        )
    }

    suspend fun generate(prompt: String): GeneratedImageResult = withContext(Dispatchers.IO) {
        val clean = prompt.trim()
        if (clean.isEmpty()) {
            return@withContext GeneratedImageResult.Error("Enter a description for the image you want to create.")
        }
        return@withContext try {
            val response = withTimeout(60_000L) {
                imageModel.generateContent(clean)
            }
            val bitmap = response.candidates
                .firstOrNull()
                ?.content
                ?.parts
                ?.filterIsInstance<ImagePart>()
                ?.firstOrNull()
                ?.image
            if (bitmap != null) {
                GeneratedImageResult.Success(bitmap)
            } else {
                GeneratedImageResult.Error("No image was returned. Check your project plan or try a different prompt.")
            }
        } catch (e: TimeoutCancellationException) {
            GeneratedImageResult.Error("Image generation timed out after 60 seconds. Try a shorter prompt or retry.")
        } catch (e: QuotaExceededException) {
            GeneratedImageResult.Error("Image generation quota reached. Please try again later or check Firebase Blaze billing.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Image generation failed", e)
            GeneratedImageResult.Error(e.localizedMessage ?: "Image generation failed.")
        }
    }
}
