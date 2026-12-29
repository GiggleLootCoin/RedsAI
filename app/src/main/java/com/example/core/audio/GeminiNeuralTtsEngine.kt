package com.example.core.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.util.Log
import com.example.domain.model.LiveVoicePersona
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.InlineDataPart
import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.SpeechConfig
import com.google.firebase.ai.type.SpeechMetadata
import com.google.firebase.ai.type.Voice
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

private const val TAG = "GeminiNeuralTts"

// Current Gemini 3.8 TTS models (gemini-3.1-flash-tts-preview shut down Nov 17, 2026).
const val TTS_MODEL_FAST = "gemini-3.8-flash-lite-tts"
const val TTS_MODEL_STUDIO = "gemini-3.8-flash-tts"

private const val TTS_SAMPLE_RATE_HZ = 24_000
private const val TTS_STREAM_TIMEOUT_MS = 90_000L

private val TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "deadline exceeded",
)

interface NeuralSpeechSynthesizer {
    /**
     * Synthesizes and streams natural human speech for [text] using [persona].
     * Calls [onPlaybackStarted] when real audio begins outputting.
     * Returns `true` if audio finished playing naturally, `false` if unavailable/failed
     * so the caller can gracefully fall back to the upgraded on-device voice.
     * Throws [CancellationException] if cancelled by user stop/barge-in.
     */
    suspend fun synthesizeAndPlay(
        text: String,
        persona: LiveVoicePersona,
        studioQuality: Boolean = false,
        customVoiceId: String = "",
        onPlaybackStarted: () -> Unit = {},
    ): Boolean

    fun stopImmediately()
    fun release()
}

class GeminiNeuralTtsEngine : NeuralSpeechSynthesizer {
    @Volatile
    private var activeTrack: AudioTrack? = null

    private val modelCache = ConcurrentHashMap<String, com.google.firebase.ai.GenerativeModel>()

    private fun isTransientFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase(Locale.US)
            if ("app check" in msg || NON_TRANSIENT_HTTP_REGEX.containsMatchIn(msg)) return false
            return TRANSIENT_HTTP_REGEX.containsMatchIn(msg) || TRANSIENT_PHRASES.any { it in msg }
        }
        return false
    }

    private fun resolveLanguageCode(): String? {
        val tag = Locale.getDefault().toLanguageTag()
        return if (tag.isNotBlank() && tag.contains('-')) tag else "en-US"
    }

    override suspend fun synthesizeAndPlay(
        text: String,
        persona: LiveVoicePersona,
        studioQuality: Boolean,
        customVoiceId: String,
        onPlaybackStarted: () -> Unit,
    ): Boolean = withContext(Dispatchers.IO) {
        val cleanText = text.trim()
        if (cleanText.isEmpty()) return@withContext true

        val trimmedCustom = customVoiceId.trim()
        val effectiveVoiceId = trimmedCustom.ifBlank { persona.voiceId }
        val primaryModel = if (studioQuality) TTS_MODEL_STUDIO else TTS_MODEL_FAST
        val fallbackModel = if (studioQuality) TTS_MODEL_FAST else TTS_MODEL_STUDIO

        try {
            val playedPrimary = tryStreamModel(
                modelName = primaryModel,
                text = cleanText,
                voiceId = effectiveVoiceId,
                styleDirective = persona.styleDirective,
                onPlaybackStarted = onPlaybackStarted,
            )
            if (playedPrimary) return@withContext true
        } catch (e: CancellationException) {
            stopImmediately()
            throw e
        } catch (e: Exception) {
            if (!isTransientFailure(e)) {
                // If a custom cloned voice ID was rejected, transparently fall back to the preset persona voice
                // instead of dropping audio completely.
                if (trimmedCustom.isNotEmpty() && effectiveVoiceId != persona.voiceId) {
                    Log.w(TAG, "Custom voice ID '$trimmedCustom' rejected (${e.message}); falling back to ${persona.voiceId}")
                    return@withContext try {
                        tryStreamModel(
                            modelName = primaryModel,
                            text = cleanText,
                            voiceId = persona.voiceId,
                            styleDirective = persona.styleDirective,
                            onPlaybackStarted = onPlaybackStarted,
                        )
                    } catch (ce: CancellationException) {
                        stopImmediately()
                        throw ce
                    } catch (inner: Exception) {
                        Log.w(TAG, "Preset voice fallback after rejected custom ID failed: ${inner.message}")
                        false
                    }
                }
                Log.w(TAG, "Neural TTS primary ($primaryModel) non-transient failure: ${e.message}")
                return@withContext false
            }
            Log.w(TAG, "Neural TTS primary ($primaryModel) transient failure (${e.message}); trying $fallbackModel")
        }

        // Only try secondary TTS model after transient failures (429/503/timeout).
        currentCoroutineContext().ensureActive()
        return@withContext try {
            tryStreamModel(
                modelName = fallbackModel,
                text = cleanText,
                voiceId = effectiveVoiceId,
                styleDirective = persona.styleDirective,
                onPlaybackStarted = onPlaybackStarted,
            )
        } catch (e: CancellationException) {
            stopImmediately()
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Neural TTS fallback ($fallbackModel) failed: ${e.message}")
            false
        }
    }

    @OptIn(PublicPreviewAPI::class)
    private fun getOrCreateModel(
        modelName: String,
        voiceId: String,
        langCode: String?,
    ): com.google.firebase.ai.GenerativeModel {
        val key = "$modelName|$voiceId|${langCode.orEmpty()}"
        return modelCache.getOrPut(key) {
            // Note: TTS models reject systemInstruction, temperature, topP, topK, etc.
            val config = generationConfig {
                responseModalities = listOf(ResponseModality.AUDIO)
                speechConfig = SpeechConfig(
                    voice = Voice(voiceId),
                    languageCode = langCode,
                )
            }
            Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
                modelName = modelName,
                generationConfig = config,
            )
        }
    }

    @OptIn(PublicPreviewAPI::class)
    private suspend fun tryStreamModel(
        modelName: String,
        text: String,
        voiceId: String,
        styleDirective: String,
        onPlaybackStarted: () -> Unit,
    ): Boolean {
        val langCode = resolveLanguageCode()
        val model = getOrCreateModel(modelName = modelName, voiceId = voiceId, langCode = langCode)

        val prompt = content {
            text(
                text = text,
                speechMetadata = SpeechMetadata(style = styleDirective),
            )
        }

        val minBuf = AudioTrack.getMinBufferSize(
            TTS_SAMPLE_RATE_HZ,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        ).coerceAtLeast(4096)
        val bufferSize = (minBuf * 2).coerceAtLeast(8_192)

        var track: AudioTrack? = null
        var startedPlayback = false
        var checkedHeader = false
        var oddTrailingByte: Byte? = null
        var totalBytesWritten = 0L

        try {
            withTimeout(TTS_STREAM_TIMEOUT_MS) {
                var gotFirstAudioChunk = false
                model.generateContentStream(prompt).collect { chunk ->
                    currentCoroutineContext().ensureActive()
                    val parts = chunk.candidates
                        .firstOrNull()
                        ?.content
                        ?.parts
                        .orEmpty()
                        .filterIsInstance<InlineDataPart>()

                    for (part in parts) {
                        if (!part.mimeType.startsWith("audio/", ignoreCase = true)) continue
                        val raw = part.inlineData
                        if (raw.isEmpty()) continue
                        gotFirstAudioChunk = true

                        var pcm = raw
                        if (!checkedHeader) {
                            checkedHeader = true
                            pcm = stripWavHeaderIfPresent(raw)
                        }
                        if (pcm.isEmpty()) continue

                        // Keep 16-bit PCM sample alignment across arbitrary network chunk boundaries.
                        val aligned = alignPcm16Chunk(oddTrailingByte, pcm)
                        oddTrailingByte = aligned.trailingByte
                        val dataToWrite = aligned.alignedBytes
                        if (dataToWrite.isEmpty()) continue

                        if (track == null) {
                            track = createPcmAudioTrack(bufferSize).also {
                                activeTrack = it
                                it.play()
                            }
                        }
                        if (!startedPlayback) {
                            startedPlayback = true
                            onPlaybackStarted()
                        }

                        var offset = 0
                        while (offset < dataToWrite.size) {
                            currentCoroutineContext().ensureActive()
                            val written = track?.write(
                                dataToWrite,
                                offset,
                                dataToWrite.size - offset,
                                AudioTrack.WRITE_BLOCKING,
                            ) ?: -1
                            if (written <= 0) break
                            offset += written
                            totalBytesWritten += written
                        }
                    }
                }
                if (!gotFirstAudioChunk) return@withTimeout false
            }

            // Wait briefly for the hardware AudioTrack buffer to finish draining cleanly.
            val currentTrack = track
            if (currentTrack != null && totalBytesWritten > 0L) {
                val totalFrames = totalBytesWritten / 2L
                val deadlineMs = System.currentTimeMillis() + ((totalFrames * 1000L) / TTS_SAMPLE_RATE_HZ) + 350L
                while (System.currentTimeMillis() < deadlineMs) {
                    currentCoroutineContext().ensureActive()
                    val head = runCatching { currentTrack.playbackHeadPosition.toLong() and 0xFFFF_FFFFL }
                        .getOrDefault(totalFrames)
                    if (head >= totalFrames - 256L) break
                    kotlinx.coroutines.delay(20L)
                }
            }
            return startedPlayback
        } catch (e: TimeoutCancellationException) {
            if (startedPlayback) {
                Log.w(TAG, "Neural TTS stream hit timeout after starting playback ($modelName)")
                return true
            }
            throw e
        } finally {
            track?.let { t ->
                runCatching {
                    t.pause()
                    t.flush()
                    t.stop()
                    t.release()
                }
                if (activeTrack === t) activeTrack = null
            }
        }
    }

    private fun createPcmAudioTrack(bufferSizeBytes: Int): AudioTrack {
        return AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build(),
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(TTS_SAMPLE_RATE_HZ)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build(),
            )
            .setTransferMode(AudioTrack.MODE_STREAM)
            .setBufferSizeInBytes(bufferSizeBytes)
            .build()
    }

    override fun stopImmediately() {
        val t = activeTrack
        activeTrack = null
        if (t != null) {
            runCatching {
                t.pause()
                t.flush()
                t.stop()
                t.release()
            }
        }
    }

    override fun release() {
        stopImmediately()
        modelCache.clear()
    }

    companion object {
        data class AlignedPcmChunk(
            val alignedBytes: ByteArray,
            val trailingByte: Byte?,
        )

        /**
         * Strips a standard RIFF/WAVE header if the backend returns wrapped WAV instead of raw PCM.
         */
        fun stripWavHeaderIfPresent(bytes: ByteArray): ByteArray {
            if (bytes.size >= 44 &&
                bytes[0] == 'R'.code.toByte() &&
                bytes[1] == 'I'.code.toByte() &&
                bytes[2] == 'F'.code.toByte() &&
                bytes[3] == 'F'.code.toByte() &&
                bytes[8] == 'W'.code.toByte() &&
                bytes[9] == 'A'.code.toByte() &&
                bytes[10] == 'V'.code.toByte() &&
                bytes[11] == 'E'.code.toByte()
            ) {
                // Scan subchunks for "data" marker to handle variable-length headers safely.
                var idx = 12
                while (idx + 8 <= bytes.size) {
                    val isData = bytes[idx] == 'd'.code.toByte() &&
                        bytes[idx + 1] == 'a'.code.toByte() &&
                        bytes[idx + 2] == 't'.code.toByte() &&
                        bytes[idx + 3] == 'a'.code.toByte()
                    val chunkSize = (bytes[idx + 4].toInt() and 0xFF) or
                        ((bytes[idx + 5].toInt() and 0xFF) shl 8) or
                        ((bytes[idx + 6].toInt() and 0xFF) shl 16) or
                        ((bytes[idx + 7].toInt() and 0xFF) shl 24)
                    if (isData) {
                        val pcmStart = idx + 8
                        return if (pcmStart < bytes.size) bytes.copyOfRange(pcmStart, bytes.size) else ByteArray(0)
                    }
                    if (chunkSize < 0) break
                    idx += 8 + chunkSize
                }
                return bytes.copyOfRange(44, bytes.size)
            }
            return bytes
        }

        /**
         * Guarantees every chunk written to a 16-bit PCM AudioTrack has an even byte length.
         */
        fun alignPcm16Chunk(carry: Byte?, chunk: ByteArray): AlignedPcmChunk {
            val combined = if (carry != null) {
                ByteArray(1 + chunk.size).also {
                    it[0] = carry
                    chunk.copyInto(it, destinationOffset = 1)
                }
            } else {
                chunk
            }
            return if (combined.size % 2 == 1) {
                AlignedPcmChunk(
                    alignedBytes = combined.copyOfRange(0, combined.size - 1),
                    trailingByte = combined.last(),
                )
            } else {
                AlignedPcmChunk(
                    alignedBytes = combined,
                    trailingByte = null,
                )
            }
        }
    }
}
