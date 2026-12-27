package com.example.core.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * Zero-permission, studio-synthesized tactile UI sound engine using Android AudioTrack.
 * Generates warm acoustic harmonic chimes and micro-clicks in memory without external assets
 * or harsh system beeps, gracefully no-oping in headless test environments.
 */
object RedsSoundEngine {
    private const val SAMPLE_RATE = 44_100
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    @Volatile
    var soundEnabled: Boolean = true

    private val tapBuffer by lazy {
        synthesizeClick(durationMs = 20, freqStart = 580.0, freqEnd = 260.0, gain = 0.22)
    }

    private val edgeOpenBuffer by lazy {
        synthesizeChordSweep(durationMs = 95, baseFreq = 392.0, harmonicFreq = 587.33, gain = 0.20)
    }

    private val sendBuffer by lazy {
        synthesizeTwoNoteChime(note1Hz = 523.25, note2Hz = 783.99, noteMs = 65, gain = 0.24)
    }

    private val completeBuffer by lazy {
        synthesizeChordSweep(durationMs = 210, baseFreq = 440.0, harmonicFreq = 659.25, gain = 0.22)
    }

    private val bootBuffer by lazy {
        synthesizeBootChime(durationMs = 780, gain = 0.24)
    }

    private val errorBuffer by lazy {
        synthesizeTwoNoteChime(note1Hz = 280.0, note2Hz = 210.0, noteMs = 75, gain = 0.22)
    }

    fun playTap() = playAsync { tapBuffer }
    fun playEdgeOpen() = playAsync { edgeOpenBuffer }
    fun playSend() = playAsync { sendBuffer }
    fun playComplete() = playAsync { completeBuffer }
    fun playBootChime() = playAsync { bootBuffer }
    fun playError() = playAsync { errorBuffer }

    private fun playAsync(samplesProvider: () -> ShortArray) {
        if (!soundEnabled) return
        scope.launch {
            runCatching {
                val samples = samplesProvider()
                val byteCount = samples.size * 2
                val attributes = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
                val format = AudioFormat.Builder()
                    .setSampleRate(SAMPLE_RATE)
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()

                val track = AudioTrack.Builder()
                    .setAudioAttributes(attributes)
                    .setAudioFormat(format)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .setBufferSizeInBytes(byteCount)
                    .build()

                try {
                    track.write(samples, 0, samples.size)
                    track.play()
                    val sleepMs = (samples.size * 1000L) / SAMPLE_RATE + 40L
                    Thread.sleep(sleepMs)
                } finally {
                    runCatching { track.stop() }
                    runCatching { track.release() }
                }
            }
        }
    }

    private fun synthesizeClick(
        durationMs: Int,
        freqStart: Double,
        freqEnd: Double,
        gain: Double,
    ): ShortArray {
        val count = (SAMPLE_RATE * durationMs) / 1000
        return ShortArray(count) { i ->
            val t = i.toDouble() / SAMPLE_RATE
            val progress = i.toDouble() / count
            val env = exp(-progress * 7.5) * (1.0 - exp(-progress * 45.0))
            val freq = freqStart + (freqEnd - freqStart) * progress
            val sample = sin(2.0 * PI * freq * t) * env * gain
            (sample * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
    }

    private fun synthesizeTwoNoteChime(
        note1Hz: Double,
        note2Hz: Double,
        noteMs: Int,
        gain: Double,
    ): ShortArray {
        val noteSamples = (SAMPLE_RATE * noteMs) / 1000
        val overlap = noteSamples / 3
        val total = noteSamples * 2 - overlap
        val out = DoubleArray(total)

        for (i in 0 until noteSamples) {
            val t = i.toDouble() / SAMPLE_RATE
            val p = i.toDouble() / noteSamples
            val env = sin(PI * p) * exp(-p * 2.2)
            out[i] += (sin(2.0 * PI * note1Hz * t) + 0.25 * sin(4.0 * PI * note1Hz * t)) * env * gain
        }
        val offset = noteSamples - overlap
        for (i in 0 until noteSamples) {
            val t = i.toDouble() / SAMPLE_RATE
            val p = i.toDouble() / noteSamples
            val env = sin(PI * p) * exp(-p * 2.0)
            out[offset + i] += (sin(2.0 * PI * note2Hz * t) + 0.22 * sin(4.0 * PI * note2Hz * t)) * env * gain
        }
        return ShortArray(total) { idx ->
            (out[idx] * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
    }

    private fun synthesizeChordSweep(
        durationMs: Int,
        baseFreq: Double,
        harmonicFreq: Double,
        gain: Double,
    ): ShortArray {
        val count = (SAMPLE_RATE * durationMs) / 1000
        return ShortArray(count) { i ->
            val t = i.toDouble() / SAMPLE_RATE
            val p = i.toDouble() / count
            val env = (1.0 - exp(-p * 18.0)) * exp(-p * 3.8)
            val wave = 0.65 * sin(2.0 * PI * baseFreq * t) +
                0.35 * sin(2.0 * PI * harmonicFreq * t)
            (wave * env * gain * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
    }

    private fun synthesizeBootChime(
        durationMs: Int,
        gain: Double,
    ): ShortArray {
        val count = (SAMPLE_RATE * durationMs) / 1000
        return ShortArray(count) { i ->
            val t = i.toDouble() / SAMPLE_RATE
            val p = i.toDouble() / count
            val env = (1.0 - exp(-p * 8.0)) * exp(-p * 2.6)
            // Warm obsidian D2/A2/F#3/A3 cinematic chord
            val f1 = 146.83
            val f2 = 220.00
            val f3 = 329.63
            val f4 = 440.00
            val blend = 0.35 * sin(2.0 * PI * f1 * t) +
                0.30 * sin(2.0 * PI * f2 * t) +
                0.20 * sin(2.0 * PI * f3 * t) * (p.coerceAtLeast(0.1)) +
                0.15 * sin(2.0 * PI * f4 * t) * (p * p)
            (blend * env * gain * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
    }
}
