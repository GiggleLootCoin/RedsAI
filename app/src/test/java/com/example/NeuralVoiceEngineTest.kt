package com.example

import android.speech.tts.Voice as AndroidTtsVoice
import com.example.core.audio.AndroidVoiceIoBridge
import com.example.core.audio.GeminiNeuralTtsEngine
import com.example.domain.model.LiveVoicePersona
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class NeuralVoiceEngineTest {

    @Test
    fun allVoicePersonas_haveUniqueVoiceIdsAndStyleDirectives() {
        val personas = LiveVoicePersona.entries
        assertTrue(personas.size >= 8)
        assertEquals(personas.size, personas.map { it.voiceId }.toSet().size)
        personas.forEach { persona ->
            assertTrue("Missing voiceId for $persona", persona.voiceId.isNotBlank())
            assertTrue("Missing styleDirective for $persona", persona.styleDirective.isNotBlank())
        }
    }

    @Test
    fun alignPcm16Chunk_preservesOddTrailingByteAcrossChunks() {
        val first = GeminiNeuralTtsEngine.alignPcm16Chunk(null, byteArrayOf(1, 2, 3))
        assertArrayEquals(byteArrayOf(1, 2), first.alignedBytes)
        assertEquals(3.toByte(), first.trailingByte)

        val second = GeminiNeuralTtsEngine.alignPcm16Chunk(first.trailingByte, byteArrayOf(4, 5, 6))
        assertArrayEquals(byteArrayOf(3, 4, 5, 6), second.alignedBytes)
        assertNull(second.trailingByte)
    }

    @Test
    fun stripWavHeaderIfPresent_stripsRiffHeaderAndLeavesRawPcmIntact() {
        val rawPcm = byteArrayOf(10, 20, 30, 40)
        assertArrayEquals(rawPcm, GeminiNeuralTtsEngine.stripWavHeaderIfPresent(rawPcm))

        val wav = ByteArray(44 + rawPcm.size)
        "RIFF".encodeToByteArray().copyInto(wav, 0)
        "WAVE".encodeToByteArray().copyInto(wav, 8)
        "fmt ".encodeToByteArray().copyInto(wav, 12)
        "data".encodeToByteArray().copyInto(wav, 36)
        wav[40] = rawPcm.size.toByte()
        rawPcm.copyInto(wav, 44)
        assertArrayEquals(rawPcm, GeminiNeuralTtsEngine.stripWavHeaderIfPresent(wav))
    }

    @Test
    fun scoreTtsVoice_stronglyPrefersNeuralLocalOverRoboticDefault() {
        val neuralScore = AndroidVoiceIoBridge.scoreTtsVoice(
            name = "en-us-x-sfg-neural-local",
            localeLanguage = "en",
            localeCountry = "US",
            quality = AndroidTtsVoice.QUALITY_VERY_HIGH,
            isNetworkRequired = false,
            preferredLocale = Locale.US,
            persona = LiveVoicePersona.AOEDE,
            allowNetworkVoices = false,
        )
        val roboticScore = AndroidVoiceIoBridge.scoreTtsVoice(
            name = "en-us-espeak-compact",
            localeLanguage = "en",
            localeCountry = "US",
            quality = AndroidTtsVoice.QUALITY_LOW,
            isNetworkRequired = false,
            preferredLocale = Locale.US,
            persona = LiveVoicePersona.AOEDE,
            allowNetworkVoices = false,
        )
        val offlineBlockedNetworkScore = AndroidVoiceIoBridge.scoreTtsVoice(
            name = "en-us-x-sfg-network",
            localeLanguage = "en",
            localeCountry = "US",
            quality = AndroidTtsVoice.QUALITY_VERY_HIGH,
            isNetworkRequired = true,
            preferredLocale = Locale.US,
            persona = LiveVoicePersona.AOEDE,
            allowNetworkVoices = false,
        )
        assertTrue(neuralScore > roboticScore + 500)
        assertTrue(offlineBlockedNetworkScore < 0)
    }
}
