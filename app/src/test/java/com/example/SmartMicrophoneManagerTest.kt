package com.example

import android.media.MediaRecorder
import com.example.core.audio.MicCandidateInfo
import com.example.core.audio.MicHealthStatus
import com.example.core.audio.SmartMicrophoneManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.sin

class SmartMicrophoneManagerTest {

    @Test
    fun analyzePcmSamples_digitalSilence_reportsDeadOrSilent() {
        val silent = ShortArray(1600) { 0 }
        val metrics = SmartMicrophoneManager.analyzePcmSamples(silent)
        assertEquals(MicHealthStatus.DEAD_OR_SILENT, metrics.health)
        assertEquals(0f, metrics.nonZeroRatio, 0.001f)
    }

    @Test
    fun analyzePcmSamples_stuckDcRail_reportsDeadOrSilent() {
        val stuck = ShortArray(1600) { 420 }
        val metrics = SmartMicrophoneManager.analyzePcmSamples(stuck)
        assertEquals(MicHealthStatus.DEAD_OR_SILENT, metrics.health)
        assertTrue(metrics.variance < 1.5)
    }

    @Test
    fun analyzePcmSamples_liveVoiceSine_reportsWorking() {
        val samples = ShortArray(3200) { idx ->
            (sin(2.0 * PI * 440.0 * idx / 16_000.0) * 6000.0).toInt().toShort()
        }
        val metrics = SmartMicrophoneManager.analyzePcmSamples(samples)
        assertEquals(MicHealthStatus.WORKING, metrics.health)
        assertTrue(metrics.rmsDb > -40f)
        assertTrue(metrics.nonZeroRatio > 0.8f)
    }

    @Test
    fun pickBestCandidate_brokenPrimaryMic_selectsWorkingSecondaryMic() {
        val candidates = listOf(
            MicCandidateInfo(
                id = "primary_dead",
                label = "Built-in Mic #1 (Primary) · Primary",
                deviceId = 1,
                deviceTypeLabel = "Built-in Mic #1 (Primary)",
                audioSource = MediaRecorder.AudioSource.MIC,
                audioSourceLabel = "Primary",
                isExternal = false,
                status = MicHealthStatus.DEAD_OR_SILENT,
                rmsDb = -96f,
                peakNormalized = 0f,
            ),
            MicCandidateInfo(
                id = "secondary_working",
                label = "Built-in Mic #2 (Secondary) · Rear/Alt",
                deviceId = 2,
                deviceTypeLabel = "Built-in Mic #2 (Secondary)",
                audioSource = MediaRecorder.AudioSource.CAMCORDER,
                audioSourceLabel = "Rear/Alt",
                isExternal = false,
                status = MicHealthStatus.WORKING,
                rmsDb = -38f,
                peakNormalized = 0.25f,
            ),
        )
        val best = SmartMicrophoneManager.pickBestCandidate(candidates)
        assertNotNull(best)
        assertEquals("secondary_working", best?.id)
    }

    @Test
    fun pickBestCandidate_workingExternalHeadset_outranksWorkingBuiltIn() {
        val candidates = listOf(
            MicCandidateInfo(
                id = "builtin_working",
                label = "Built-in Mic · Primary",
                deviceId = 1,
                deviceTypeLabel = "Built-in Mic",
                audioSource = MediaRecorder.AudioSource.MIC,
                audioSourceLabel = "Primary",
                isExternal = false,
                status = MicHealthStatus.WORKING,
                rmsDb = -40f,
                peakNormalized = 0.2f,
            ),
            MicCandidateInfo(
                id = "headset_working",
                label = "Wired Headset Mic",
                deviceId = 10,
                deviceTypeLabel = "Wired Headset Mic",
                audioSource = MediaRecorder.AudioSource.MIC,
                audioSourceLabel = "Primary",
                isExternal = true,
                status = MicHealthStatus.WORKING,
                rmsDb = -42f,
                peakNormalized = 0.18f,
            ),
        )
        val best = SmartMicrophoneManager.pickBestCandidate(candidates)
        assertEquals("headset_working", best?.id)
    }

    @Test
    fun wrapPcmAsWav_producesValidRiffWaveHeader() {
        val pcm = ByteArray(3200) { (it % 127).toByte() }
        val wav = SmartMicrophoneManager.wrapPcmAsWav(pcm, sampleRate = 16_000, channels = 1, bitsPerSample = 16)
        assertEquals(44 + pcm.size, wav.size)
        assertEquals("RIFF", String(wav, 0, 4, Charsets.US_ASCII))
        assertEquals("WAVE", String(wav, 8, 4, Charsets.US_ASCII))
        assertEquals("fmt ", String(wav, 12, 4, Charsets.US_ASCII))
        assertEquals("data", String(wav, 36, 4, Charsets.US_ASCII))
        val buf = ByteBuffer.wrap(wav).order(ByteOrder.LITTLE_ENDIAN)
        assertEquals(36 + pcm.size, buf.getInt(4))
        assertEquals(16_000, buf.getInt(24))
        assertEquals(pcm.size, buf.getInt(40))
    }
}
