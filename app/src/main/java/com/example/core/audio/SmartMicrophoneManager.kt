package com.example.core.audio

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.MediaRecorder
import android.media.MicrophoneInfo
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.sqrt

private const val TAG = "SmartMicManager"
private const val CAPTURE_SAMPLE_RATE = 16_000
private const val CAPTURE_CHANNEL_CONFIG = AudioFormat.CHANNEL_IN_MONO
private const val CAPTURE_AUDIO_FORMAT = AudioFormat.ENCODING_PCM_16BIT

enum class MicHealthStatus(val label: String) {
    UNTESTED("Untested"),
    WORKING("Working"),
    LOW_SIGNAL("Quiet / Weak"),
    DEAD_OR_SILENT("No Signal"),
    ERROR("Unavailable"),
}

data class MicCandidateInfo(
    val id: String,
    val label: String,
    val deviceId: Int?,
    val deviceTypeLabel: String,
    val audioSource: Int,
    val audioSourceLabel: String,
    val isExternal: Boolean,
    val status: MicHealthStatus = MicHealthStatus.UNTESTED,
    val rmsDb: Float = -96f,
    val peakNormalized: Float = 0f,
    val isSelected: Boolean = false,
)

data class SmartMicState(
    val candidates: List<MicCandidateInfo> = emptyList(),
    val activeMic: MicCandidateInfo? = null,
    val isScanning: Boolean = false,
    val lastScanTimestamp: Long = 0L,
    val statusMessage: String = "Auto-detect ready · Will pick a working mic automatically",
    val manualOverrideId: String? = null,
)

data class SignalMetrics(
    val rmsNormalized: Float,
    val rmsDb: Float,
    val peakNormalized: Float,
    val nonZeroRatio: Float,
    val variance: Double,
    val health: MicHealthStatus,
)

/**
 * Hardware-aware microphone selector and PCM capture engine.
 * Probes all physical microphones and alternate Android audio routing sources
 * (MIC, CAMCORDER, VOICE_RECOGNITION, UNPROCESSED, Bluetooth, USB, Wired Headset)
 * so devices with a physically broken primary mic automatically switch to a working mic.
 */
class SmartMicrophoneManager(
    context: Context,
) {
    private val appContext = context.applicationContext
    private val audioManager = runCatching {
        appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    }.getOrNull()

    private val _state = MutableStateFlow(SmartMicState())
    val state: StateFlow<SmartMicState> = _state.asStateFlow()

    private val deviceCallback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) {
            if (addedDevices?.any { it.isSource } == true) {
                refreshDeviceList()
            }
        }

        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) {
            if (removedDevices?.any { it.isSource } == true) {
                val currentOverride = _state.value.manualOverrideId
                if (currentOverride != null) {
                    val stillPresent = listRawCandidates().any { it.id == currentOverride }
                    if (!stillPresent) {
                        _state.update { it.copy(manualOverrideId = null) }
                    }
                }
                refreshDeviceList()
            }
        }
    }

    init {
        runCatching {
            audioManager?.registerAudioDeviceCallback(deviceCallback, Handler(Looper.getMainLooper()))
        }
        refreshDeviceList()
    }

    fun release() {
        runCatching { audioManager?.unregisterAudioDeviceCallback(deviceCallback) }
    }

    fun hasMicPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.RECORD_AUDIO,
        ) == PackageManager.PERMISSION_GRANTED
    }

    private fun resolveDeviceMap(): Map<Int, AudioDeviceInfo> {
        val devices = runCatching {
            audioManager?.getDevices(AudioManager.GET_DEVICES_INPUTS).orEmpty()
        }.getOrDefault(emptyArray())
        return devices.associateBy { it.id }
    }

    fun listRawCandidates(): List<MicCandidateInfo> {
        val devices = runCatching {
            audioManager?.getDevices(AudioManager.GET_DEVICES_INPUTS).orEmpty()
        }.getOrDefault(emptyArray())

        val micLocationLabels = buildMicrophoneLocationMap()
        val result = mutableListOf<MicCandidateInfo>()

        // 1. Prioritize external mics (wired headset, USB, Bluetooth)
        val externalDevices = devices.filter { isExternalMicType(it.type) }
        for (dev in externalDevices) {
            val typeLabel = describeDeviceType(dev.type, dev)
            val source = if (dev.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO) {
                MediaRecorder.AudioSource.VOICE_COMMUNICATION
            } else {
                MediaRecorder.AudioSource.MIC
            }
            result += MicCandidateInfo(
                id = "dev_${dev.id}_src_$source",
                label = typeLabel,
                deviceId = dev.id,
                deviceTypeLabel = typeLabel,
                audioSource = source,
                audioSourceLabel = describeAudioSource(source),
                isExternal = true,
            )
        }

        // 2. Enumerate every built-in microphone with multiple hardware routing sources.
        // On dual/triple-mic phones where the primary bottom mic is dead, CAMCORDER or a
        // secondary AudioDeviceInfo frequently routes directly to the healthy top/rear mic!
        val builtInDevices = devices.filter { it.type == AudioDeviceInfo.TYPE_BUILTIN_MIC }
        if (builtInDevices.isNotEmpty()) {
            builtInDevices.forEachIndexed { idx, dev ->
                val locLabel = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    micLocationLabels[dev.address].takeUnless { it.isNullOrBlank() }
                } else {
                    null
                }
                    ?: when {
                        builtInDevices.size == 1 -> "Built-in Mic"
                        idx == 0 -> "Built-in Mic #1 (Primary)"
                        idx == 1 -> "Built-in Mic #2 (Secondary)"
                        else -> "Built-in Mic #${idx + 1}"
                    }
                val sources = listOf(
                    MediaRecorder.AudioSource.MIC,
                    MediaRecorder.AudioSource.CAMCORDER,
                    MediaRecorder.AudioSource.VOICE_RECOGNITION,
                )
                for (src in sources) {
                    val srcLabel = describeAudioSource(src)
                    result += MicCandidateInfo(
                        id = "dev_${dev.id}_src_$src",
                        label = "$locLabel · $srcLabel",
                        deviceId = dev.id,
                        deviceTypeLabel = locLabel,
                        audioSource = src,
                        audioSourceLabel = srcLabel,
                        isExternal = false,
                    )
                }
            }
        } else {
            // Device list unavailable (e.g., older ROMs or restricted virtual devices): probe sources directly.
            val fallbackSources = listOf(
                MediaRecorder.AudioSource.MIC,
                MediaRecorder.AudioSource.CAMCORDER,
                MediaRecorder.AudioSource.VOICE_RECOGNITION,
                MediaRecorder.AudioSource.DEFAULT,
            )
            for (src in fallbackSources) {
                val srcLabel = describeAudioSource(src)
                result += MicCandidateInfo(
                    id = "auto_src_$src",
                    label = "Auto Route · $srcLabel",
                    deviceId = null,
                    deviceTypeLabel = "Auto Route",
                    audioSource = src,
                    audioSourceLabel = srcLabel,
                    isExternal = false,
                )
            }
        }

        // 3. Also include UNPROCESSED / CAMCORDER auto-route fallback if not already added
        val unprocessedId = "auto_src_${MediaRecorder.AudioSource.UNPROCESSED}"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && result.none { it.id == unprocessedId }) {
            result += MicCandidateInfo(
                id = unprocessedId,
                label = "Secondary Fallback · Raw Mic",
                deviceId = null,
                deviceTypeLabel = "Raw Fallback",
                audioSource = MediaRecorder.AudioSource.UNPROCESSED,
                audioSourceLabel = "Raw / Unprocessed",
                isExternal = false,
            )
        }

        return result.distinctBy { it.id }
    }

    private fun buildMicrophoneLocationMap(): Map<String, String> {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return emptyMap()
        return runCatching {
            val mics = audioManager?.microphones.orEmpty()
            mics.associate { info ->
                val loc = when (info.location) {
                    MicrophoneInfo.LOCATION_MAINBODY -> {
                        val pos = info.position
                        when {
                            pos != null && pos.y > 0.05f -> "Top / Secondary Mic"
                            pos != null && pos.y < -0.05f -> "Bottom / Primary Mic"
                            pos != null && pos.z < -0.01f -> "Rear / Back Mic"
                            info.description.contains("back", ignoreCase = true) ||
                                info.description.contains("rear", ignoreCase = true) -> "Rear / Back Mic"
                            info.description.contains("top", ignoreCase = true) ||
                                info.description.contains("sec", ignoreCase = true) -> "Top / Secondary Mic"
                            else -> "Built-in Mic (${info.description.ifBlank { "Body" }})"
                        }
                    }
                    MicrophoneInfo.LOCATION_MAINBODY_MOVABLE -> "Movable Mic"
                    MicrophoneInfo.LOCATION_PERIPHERAL -> "External Peripheral Mic"
                    else -> info.description.ifBlank { "Built-in Mic" }
                }
                info.address to loc
            }
        }.getOrDefault(emptyMap())
    }

    fun refreshDeviceList() {
        val fresh = listRawCandidates()
        val prevMap = _state.value.candidates.associateBy { it.id }
        val overrideId = _state.value.manualOverrideId
        val prevActiveId = _state.value.activeMic?.id

        val merged = fresh.map { cand ->
            val prev = prevMap[cand.id]
            if (prev != null) {
                cand.copy(
                    status = prev.status,
                    rmsDb = prev.rmsDb,
                    peakNormalized = prev.peakNormalized,
                )
            } else {
                cand
            }
        }

        val activeId = when {
            overrideId != null && merged.any { it.id == overrideId } -> overrideId
            prevActiveId != null && merged.any { it.id == prevActiveId } -> prevActiveId
            else -> merged.firstOrNull()?.id
        }

        val finalized = merged.map { it.copy(isSelected = it.id == activeId) }
        val active = finalized.firstOrNull { it.isSelected }
        _state.update {
            it.copy(
                candidates = finalized,
                activeMic = active,
            )
        }
    }

    fun selectManualMic(candidateId: String?) {
        _state.update { cur ->
            val nextOverride = candidateId?.takeIf { id -> cur.candidates.any { it.id == id } }
            val updated = cur.candidates.map { c ->
                c.copy(isSelected = if (nextOverride != null) c.id == nextOverride else c.id == cur.activeMic?.id)
            }
            val active = updated.firstOrNull { it.isSelected } ?: updated.firstOrNull()
            cur.copy(
                candidates = updated,
                activeMic = active,
                manualOverrideId = nextOverride,
                statusMessage = if (nextOverride != null && active != null) {
                    "Pinned mic: ${active.label}"
                } else {
                    "Auto-detect enabled"
                },
            )
        }
    }

    /**
     * Actively opens and samples every candidate microphone to detect dead/zero/stuck mics
     * and automatically locks onto the healthiest working microphone.
     */
    suspend fun scanAndSelectBestMic(): MicCandidateInfo? = withContext(Dispatchers.IO) {
        if (!hasMicPermission()) {
            _state.update {
                it.copy(
                    isScanning = false,
                    statusMessage = "Grant microphone permission to scan hardware mics",
                )
            }
            return@withContext null
        }

        _state.update {
            it.copy(
                isScanning = true,
                statusMessage = "Testing every microphone on this device...",
            )
        }

        val deviceMap = resolveDeviceMap()
        val rawCandidates = listRawCandidates()
        val probed = mutableListOf<MicCandidateInfo>()

        for (candidate in rawCandidates) {
            currentCoroutineContext().ensureActive()
            val result = probeCandidate(candidate, deviceMap[candidate.deviceId])
            probed += result
        }

        val overrideId = _state.value.manualOverrideId
        val best = if (overrideId != null) {
            probed.firstOrNull { it.id == overrideId && it.status != MicHealthStatus.ERROR }
                ?: pickBestCandidate(probed)
        } else {
            pickBestCandidate(probed)
        }

        val finalized = probed.map { it.copy(isSelected = it.id == best?.id) }
        val workingCount = finalized.count { it.status == MicHealthStatus.WORKING }
        val quietCount = finalized.count { it.status == MicHealthStatus.LOW_SIGNAL }
        val deadCount = finalized.count { it.status == MicHealthStatus.DEAD_OR_SILENT || it.status == MicHealthStatus.ERROR }

        val summary = when {
            best == null -> "No working microphone detected"
            best.status == MicHealthStatus.WORKING ->
                "Auto-selected: ${best.label} ($workingCount working · $deadCount silent/off)"
            best.status == MicHealthStatus.LOW_SIGNAL ->
                "Auto-selected quiet mic: ${best.label} ($quietCount weak · $deadCount silent)"
            else ->
                "Fallback active: ${best.label} (no live signal detected yet — speak louder or check headset)"
        }

        Log.i(TAG, summary)
        _state.update {
            it.copy(
                candidates = finalized,
                activeMic = finalized.firstOrNull { c -> c.isSelected },
                isScanning = false,
                lastScanTimestamp = System.currentTimeMillis(),
                statusMessage = summary,
            )
        }
        return@withContext finalized.firstOrNull { it.isSelected }
    }

    @SuppressLint("MissingPermission")
    private fun probeCandidate(
        candidate: MicCandidateInfo,
        device: AudioDeviceInfo?,
    ): MicCandidateInfo {
        if (!hasMicPermission()) return candidate.copy(status = MicHealthStatus.ERROR)

        val minBuf = AudioRecord.getMinBufferSize(
            CAPTURE_SAMPLE_RATE,
            CAPTURE_CHANNEL_CONFIG,
            CAPTURE_AUDIO_FORMAT,
        )
        if (minBuf <= 0) return candidate.copy(status = MicHealthStatus.ERROR)
        val bufferSize = (minBuf * 2).coerceAtLeast(4096)

        var recorder: AudioRecord? = null
        return try {
            recorder = AudioRecord(
                candidate.audioSource,
                CAPTURE_SAMPLE_RATE,
                CAPTURE_CHANNEL_CONFIG,
                CAPTURE_AUDIO_FORMAT,
                bufferSize,
            )
            if (recorder.state != AudioRecord.STATE_INITIALIZED) {
                return candidate.copy(status = MicHealthStatus.ERROR)
            }
            if (device != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                recorder.setPreferredDevice(device)
            }

            recorder.startRecording()
            if (recorder.recordingState != AudioRecord.RECORDSTATE_RECORDING) {
                return candidate.copy(status = MicHealthStatus.ERROR)
            }

            // Sample ~260ms (~4,160 samples at 16kHz), discarding the first warm-up read.
            val chunk = ShortArray(1024)
            val collected = mutableListOf<Short>()
            val deadline = System.currentTimeMillis() + 280L
            var warmed = false

            while (System.currentTimeMillis() < deadline && collected.size < 4096) {
                val read = recorder.read(chunk, 0, chunk.size)
                if (read < 0) break
                if (read > 0) {
                    if (!warmed) {
                        warmed = true
                        continue
                    }
                    for (i in 0 until read) {
                        collected.add(chunk[i])
                    }
                }
            }

            val metrics = analyzePcmSamples(collected.toShortArray())
            Log.d(
                TAG,
                "Probe [${candidate.label}] -> ${metrics.health} (db=${metrics.rmsDb}, peak=${metrics.peakNormalized}, nz=${metrics.nonZeroRatio})",
            )
            candidate.copy(
                status = metrics.health,
                rmsDb = metrics.rmsDb,
                peakNormalized = metrics.peakNormalized,
            )
        } catch (e: Exception) {
            Log.w(TAG, "Probe failed for [${candidate.label}]: ${e.message}")
            candidate.copy(status = MicHealthStatus.ERROR)
        } finally {
            runCatching {
                recorder?.stop()
                recorder?.release()
            }
        }
    }

    /**
     * Captures a single spoken utterance as 16kHz mono WAV bytes using the best working mic.
     * If the current mic emits dead/flatline signal or fails, automatically marks it dead,
     * switches to the next healthy microphone on the device, and continues seamlessly!
     */
    @SuppressLint("MissingPermission")
    suspend fun captureUtteranceWav(
        onLevelChanged: (Float) -> Unit,
        onActiveMicChanged: (MicCandidateInfo) -> Unit,
        shouldStop: () -> Boolean,
        maxDurationMs: Long = 24_000L,
        speechWaitTimeoutMs: Long = 6_500L,
        endSilenceMs: Long = 850L,
    ): ByteArray? = withContext(Dispatchers.IO) {
        if (!hasMicPermission()) return@withContext null

        val currentState = _state.value
        if (currentState.lastScanTimestamp == 0L || currentState.candidates.isEmpty()) {
            scanAndSelectBestMic()
        }

        val deviceMap = resolveDeviceMap()
        val orderedCandidates = buildCaptureOrder()
        if (orderedCandidates.isEmpty()) return@withContext null

        val triedIds = mutableSetOf<String>()
        for (candidate in orderedCandidates) {
            currentCoroutineContext().ensureActive()
            if (shouldStop()) return@withContext null
            if (!triedIds.add(candidate.id)) continue

            onActiveMicChanged(candidate)
            markActiveMic(candidate.id)

            val attempt = captureFromSingleCandidate(
                candidate = candidate,
                device = deviceMap[candidate.deviceId],
                onLevelChanged = onLevelChanged,
                shouldStop = shouldStop,
                maxDurationMs = maxDurationMs,
                speechWaitTimeoutMs = speechWaitTimeoutMs,
                endSilenceMs = endSilenceMs,
            )

            when (attempt) {
                is SingleCaptureResult.SpeechWav -> {
                    updateCandidateHealth(candidate.id, MicHealthStatus.WORKING, attempt.avgDb, attempt.peak)
                    return@withContext attempt.wavBytes
                }
                is SingleCaptureResult.ValidSilenceTimeout -> {
                    // Mic is alive (receiving real noise floor) but user simply stayed quiet.
                    updateCandidateHealth(candidate.id, MicHealthStatus.WORKING, attempt.avgDb, attempt.peak)
                    return@withContext null
                }
                is SingleCaptureResult.DeadMicOrError -> {
                    Log.w(TAG, "Mic [${candidate.label}] produced dead/error signal (${attempt.reason}); auto-switching!")
                    updateCandidateHealth(
                        candidate.id,
                        if (attempt.isHardwareError) MicHealthStatus.ERROR else MicHealthStatus.DEAD_OR_SILENT,
                        -96f,
                        0f,
                    )
                    // Loop immediately tries the next mic on the phone!
                }
            }
        }
        return@withContext null
    }

    private sealed interface SingleCaptureResult {
        data class SpeechWav(val wavBytes: ByteArray, val avgDb: Float, val peak: Float) : SingleCaptureResult
        data class ValidSilenceTimeout(val avgDb: Float, val peak: Float) : SingleCaptureResult
        data class DeadMicOrError(val reason: String, val isHardwareError: Boolean) : SingleCaptureResult
    }

    @SuppressLint("MissingPermission")
    private suspend fun captureFromSingleCandidate(
        candidate: MicCandidateInfo,
        device: AudioDeviceInfo?,
        onLevelChanged: (Float) -> Unit,
        shouldStop: () -> Boolean,
        maxDurationMs: Long,
        speechWaitTimeoutMs: Long,
        endSilenceMs: Long,
    ): SingleCaptureResult {
        val minBuf = AudioRecord.getMinBufferSize(
            CAPTURE_SAMPLE_RATE,
            CAPTURE_CHANNEL_CONFIG,
            CAPTURE_AUDIO_FORMAT,
        )
        if (minBuf <= 0) return SingleCaptureResult.DeadMicOrError("Invalid min buffer", true)
        val bufferSize = (minBuf * 3).coerceAtLeast(8192)

        var recorder: AudioRecord? = null
        try {
            recorder = AudioRecord(
                candidate.audioSource,
                CAPTURE_SAMPLE_RATE,
                CAPTURE_CHANNEL_CONFIG,
                CAPTURE_AUDIO_FORMAT,
                bufferSize,
            )
            if (recorder.state != AudioRecord.STATE_INITIALIZED) {
                return SingleCaptureResult.DeadMicOrError("Init failed", true)
            }
            if (device != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                recorder.setPreferredDevice(device)
            }

            recorder.startRecording()
            if (recorder.recordingState != AudioRecord.RECORDSTATE_RECORDING) {
                return SingleCaptureResult.DeadMicOrError("Recording state inactive", true)
            }

            val pcmOut = ByteArrayOutputStream(CAPTURE_SAMPLE_RATE * 6)
            val chunk = ShortArray(1024)
            val byteBuf = ByteBuffer.allocate(chunk.size * 2).order(ByteOrder.LITTLE_ENDIAN)

            val startMs = System.currentTimeMillis()
            var detectedSpeech = false
            var lastVoiceMs = startMs
            var noiseFloorRms = 0.004f
            var peakOverall = 0f
            var sumNonZeroRatio = 0f
            var reads = 0
            var totalVariance = 0.0
            var lastDb = -96f

            while (!shouldStop()) {
                currentCoroutineContext().ensureActive()
                val now = System.currentTimeMillis()
                val elapsed = now - startMs
                if (elapsed >= maxDurationMs) break

                val read = recorder.read(chunk, 0, chunk.size)
                if (read < 0) {
                    return SingleCaptureResult.DeadMicOrError("Read error $read", true)
                }
                if (read == 0) continue

                val slice = if (read == chunk.size) chunk else chunk.copyOf(read)
                val metrics = analyzePcmSamples(slice)
                reads++
                sumNonZeroRatio += metrics.nonZeroRatio
                totalVariance += metrics.variance
                lastDb = metrics.rmsDb
                if (metrics.peakNormalized > peakOverall) peakOverall = metrics.peakNormalized

                val normalizedMeter = ((metrics.rmsDb + 58f) / 48f).coerceIn(0f, 1f)
                onLevelChanged(normalizedMeter)

                // Check for a physically dead/stuck mic after ~1.1s of capture!
                if (!detectedSpeech && elapsed >= 1_100L && reads >= 8) {
                    val avgNz = sumNonZeroRatio / reads
                    val avgVar = totalVariance / reads
                    if (avgNz < 0.04f || avgVar < 0.5 || peakOverall < 0.0005f) {
                        return SingleCaptureResult.DeadMicOrError(
                            reason = "Flatline/dead mic (nz=$avgNz, var=$avgVar, peak=$peakOverall)",
                            isHardwareError = false,
                        )
                    }
                }

                // Append raw little-endian 16-bit PCM
                byteBuf.clear()
                for (i in 0 until read) {
                    byteBuf.putShort(slice[i])
                }
                pcmOut.write(byteBuf.array(), 0, read * 2)

                // Adaptive noise-floor VAD
                if (!detectedSpeech) {
                    if (elapsed < 450L) {
                        noiseFloorRms = (noiseFloorRms * 0.7f + metrics.rmsNormalized * 0.3f).coerceIn(0.002f, 0.08f)
                    }
                    val speechThreshold = (noiseFloorRms * 2.6f).coerceIn(0.015f, 0.09f)
                    if (metrics.rmsNormalized >= speechThreshold || metrics.peakNormalized >= 0.14f) {
                        detectedSpeech = true
                        lastVoiceMs = now
                    } else if (elapsed >= speechWaitTimeoutMs) {
                        return SingleCaptureResult.ValidSilenceTimeout(lastDb, peakOverall)
                    }
                } else {
                    val holdThreshold = (noiseFloorRms * 1.9f).coerceIn(0.011f, 0.07f)
                    if (metrics.rmsNormalized >= holdThreshold || metrics.peakNormalized >= 0.10f) {
                        lastVoiceMs = now
                    } else if (now - lastVoiceMs >= endSilenceMs) {
                        break
                    }
                }
            }

            onLevelChanged(0f)
            val pcmBytes = pcmOut.toByteArray()
            if (detectedSpeech && pcmBytes.size >= CAPTURE_SAMPLE_RATE) {
                return SingleCaptureResult.SpeechWav(
                    wavBytes = wrapPcmAsWav(pcmBytes, CAPTURE_SAMPLE_RATE, 1, 16),
                    avgDb = lastDb,
                    peak = peakOverall,
                )
            }
            return SingleCaptureResult.ValidSilenceTimeout(lastDb, peakOverall)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            return SingleCaptureResult.DeadMicOrError(e.message ?: "Capture exception", true)
        } finally {
            onLevelChanged(0f)
            runCatching {
                recorder?.stop()
                recorder?.release()
            }
        }
    }

    private fun buildCaptureOrder(): List<MicCandidateInfo> {
        val current = _state.value
        val candidates = current.candidates
        if (candidates.isEmpty()) return listRawCandidates()

        val pinned = current.manualOverrideId?.let { id -> candidates.firstOrNull { it.id == id } }
        val active = current.activeMic

        val healthyRest = candidates
            .sortedByDescending { candidatePriorityScore(it) }

        return buildList {
            if (pinned != null) add(pinned)
            if (active != null && active.id != pinned?.id) add(active)
            healthyRest.forEach { c -> if (none { it.id == c.id }) add(c) }
        }
    }

    private fun markActiveMic(id: String) {
        _state.update { cur ->
            val updated = cur.candidates.map { it.copy(isSelected = it.id == id) }
            val active = updated.firstOrNull { it.isSelected }
            cur.copy(
                candidates = updated,
                activeMic = active,
                statusMessage = active?.let { "Active mic: ${it.label}" } ?: cur.statusMessage,
            )
        }
    }

    private fun updateCandidateHealth(id: String, status: MicHealthStatus, db: Float, peak: Float) {
        _state.update { cur ->
            val updated = cur.candidates.map { c ->
                if (c.id == id) c.copy(status = status, rmsDb = db, peakNormalized = peak) else c
            }
            cur.copy(
                candidates = updated,
                activeMic = updated.firstOrNull { it.isSelected },
            )
        }
    }

    private fun isExternalMicType(type: Int): Boolean = when (type) {
        AudioDeviceInfo.TYPE_WIRED_HEADSET,
        AudioDeviceInfo.TYPE_USB_DEVICE,
        AudioDeviceInfo.TYPE_USB_HEADSET,
        AudioDeviceInfo.TYPE_BLUETOOTH_SCO,
        AudioDeviceInfo.TYPE_BLE_HEADSET -> true
        else -> false
    }

    private fun describeDeviceType(type: Int, dev: AudioDeviceInfo): String = when (type) {
        AudioDeviceInfo.TYPE_WIRED_HEADSET -> "Wired Headset Mic"
        AudioDeviceInfo.TYPE_USB_HEADSET, AudioDeviceInfo.TYPE_USB_DEVICE ->
            dev.productName?.toString()?.takeIf { it.isNotBlank() } ?: "USB Microphone"
        AudioDeviceInfo.TYPE_BLUETOOTH_SCO ->
            dev.productName?.toString()?.takeIf { it.isNotBlank() } ?: "Bluetooth Mic"
        AudioDeviceInfo.TYPE_BLE_HEADSET ->
            dev.productName?.toString()?.takeIf { it.isNotBlank() } ?: "LE Audio Headset Mic"
        else -> "Built-in Mic"
    }

    private fun describeAudioSource(source: Int): String = when (source) {
        MediaRecorder.AudioSource.MIC -> "Primary"
        MediaRecorder.AudioSource.CAMCORDER -> "Rear/Alt"
        MediaRecorder.AudioSource.VOICE_RECOGNITION -> "Voice Rec"
        MediaRecorder.AudioSource.VOICE_COMMUNICATION -> "Comm"
        MediaRecorder.AudioSource.UNPROCESSED -> "Raw"
        else -> "Auto"
    }

    companion object {
        fun candidatePriorityScore(c: MicCandidateInfo): Int {
            var score = when (c.status) {
                MicHealthStatus.WORKING -> 1_000
                MicHealthStatus.LOW_SIGNAL -> 450
                MicHealthStatus.UNTESTED -> 200
                MicHealthStatus.DEAD_OR_SILENT -> -800
                MicHealthStatus.ERROR -> -1_500
            }
            if (c.isExternal) score += 220
            // Slight bonus for healthy signal level within normal ambient range (-60dB..-12dB)
            if (c.status == MicHealthStatus.WORKING || c.status == MicHealthStatus.LOW_SIGNAL) {
                score += ((c.rmsDb + 70f) * 2.5f).toInt().coerceIn(0, 120)
            }
            // Prefer dedicated speech/camcorder routes slightly on ties
            score += when (c.audioSource) {
                MediaRecorder.AudioSource.VOICE_RECOGNITION -> 18
                MediaRecorder.AudioSource.CAMCORDER -> 14
                MediaRecorder.AudioSource.MIC -> 12
                else -> 5
            }
            return score
        }

        fun pickBestCandidate(candidates: List<MicCandidateInfo>): MicCandidateInfo? {
            return candidates.maxByOrNull { candidatePriorityScore(it) }
        }

        fun analyzePcmSamples(samples: ShortArray): SignalMetrics {
            if (samples.isEmpty()) {
                return SignalMetrics(0f, -96f, 0f, 0f, 0.0, MicHealthStatus.DEAD_OR_SILENT)
            }
            var sum = 0.0
            var sumSq = 0.0
            var peak = 0
            var nonZero = 0
            for (s in samples) {
                val v = s.toDouble()
                sum += v
                sumSq += v * v
                val a = abs(s.toInt())
                if (a > peak) peak = a
                if (a > 2) nonZero++
            }
            val n = samples.size.toDouble()
            val mean = sum / n
            val variance = (sumSq / n) - (mean * mean)
            val rms = sqrt(sumSq / n)
            val rmsNorm = (rms / 32768.0).toFloat().coerceIn(0f, 1f)
            val peakNorm = (peak / 32768.0).toFloat().coerceIn(0f, 1f)
            val rmsDb = if (rmsNorm > 1e-6f) (20.0 * log10(rmsNorm.toDouble())).toFloat() else -96f
            val nonZeroRatio = (nonZero / n).toFloat()

            // A physically dead mic emits digital zero or a frozen DC rail with almost zero variance.
            val health = when {
                nonZeroRatio < 0.05f || variance < 1.5 || peak < 4 -> MicHealthStatus.DEAD_OR_SILENT
                rmsDb > -68f && variance >= 12.0 -> MicHealthStatus.WORKING
                else -> MicHealthStatus.LOW_SIGNAL
            }
            return SignalMetrics(
                rmsNormalized = rmsNorm,
                rmsDb = rmsDb,
                peakNormalized = peakNorm,
                nonZeroRatio = nonZeroRatio,
                variance = variance,
                health = health,
            )
        }

        fun wrapPcmAsWav(
            pcmData: ByteArray,
            sampleRate: Int,
            channels: Int,
            bitsPerSample: Int,
        ): ByteArray {
            val totalAudioLen = pcmData.size
            val totalDataLen = totalAudioLen + 36
            val byteRate = sampleRate * channels * bitsPerSample / 8
            val blockAlign = (channels * bitsPerSample / 8).toShort()
            val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
                put('R'.code.toByte())
                put('I'.code.toByte())
                put('F'.code.toByte())
                put('F'.code.toByte())
                putInt(totalDataLen)
                put('W'.code.toByte())
                put('A'.code.toByte())
                put('V'.code.toByte())
                put('E'.code.toByte())
                put('f'.code.toByte())
                put('m'.code.toByte())
                put('t'.code.toByte())
                put(' '.code.toByte())
                putInt(16) // PCM chunk size
                putShort(1.toShort()) // AudioFormat PCM
                putShort(channels.toShort())
                putInt(sampleRate)
                putInt(byteRate)
                putShort(blockAlign)
                putShort(bitsPerSample.toShort())
                put('d'.code.toByte())
                put('a'.code.toByte())
                put('t'.code.toByte())
                put('a'.code.toByte())
                putInt(totalAudioLen)
            }
            return ByteArray(44 + totalAudioLen).also {
                header.array().copyInto(it, 0)
                pcmData.copyInto(it, 44)
            }
        }
    }
}
