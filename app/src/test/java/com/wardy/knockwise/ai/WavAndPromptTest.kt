package com.wardy.knockwise.ai

import com.wardy.knockwise.model.RecordingContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder

class WavAndPromptTest {
    @Test fun wav_headerAndLength() {
        val wav = WavEncoder.encode(FloatArray(16_000) { 0.5f }, 16_000)
        assertEquals(44 + 32_000, wav.size)
        assertEquals("RIFF", String(wav, 0, 4)); assertEquals("WAVE", String(wav, 8, 4))
        val b = ByteBuffer.wrap(wav).order(ByteOrder.LITTLE_ENDIAN)
        assertEquals(1, b.getShort(22).toInt())          // mono
        assertEquals(16_000, b.getInt(24))                // sample rate
        assertEquals(16, b.getShort(34).toInt())          // bits
        assertEquals(32_000, b.getInt(40))                // data size
        assertEquals(16383, b.getShort(44).toInt())       // 0.5 → half scale
    }

    @Test fun wav_clipsOutOfRange() {
        val b = ByteBuffer.wrap(WavEncoder.encode(floatArrayOf(2f, -2f), 16_000)).order(ByteOrder.LITTLE_ENDIAN)
        assertEquals(32767, b.getShort(44).toInt()); assertEquals(-32767, b.getShort(46).toInt())
    }

    @Test fun prompt_geminiUnchangedInstructions() {
        val p = PromptBuilder.build(RecordingContext(), AiProvider.GEMINI)
        assertTrue(p.contains("Listen carefully"))
        assertFalse(p.contains("Reply with JSON only"))
    }

    @Test fun prompt_jsonInstructionsForSchemaLessProviders() = listOf(AiProvider.OPENAI, AiProvider.MISTRAL, AiProvider.CLAUDE).forEach {
        val p = PromptBuilder.build(RecordingContext(), it)
        assertTrue(it.name, p.contains("Reply with JSON only"))
        assertTrue(it.name, p.contains("\"nextChecks\""))
    }

    @Test fun prompt_claudeSpectrogram() {
        val p = PromptBuilder.build(RecordingContext(), AiProvider.CLAUDE)
        assertTrue(p.contains("spectrogram"))
        assertTrue(p.contains("cannot hear"))
        assertFalse(p.contains("Listen carefully"))
    }
}
