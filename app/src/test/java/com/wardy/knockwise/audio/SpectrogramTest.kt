package com.wardy.knockwise.audio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

class SpectrogramTest {
    private fun sine(freq: Double, n: Int, rate: Int = 16_000) =
        FloatArray(n) { (sin(2 * PI * freq * it / rate) * 0.5).toFloat() }

    @Test fun fft_sineHasPeakAtItsBin() {
        val frame = Spectrogram.compute(sine(1000.0, 512))[0]
        val peak = frame.indices.maxBy { frame[it] }
        assertTrue("peak at $peak", abs(peak - 32) <= 1)
    }

    @Test fun compute_frameCount() {
        val frames = Spectrogram.compute(sine(440.0, 16_000))
        assertEquals(61, frames.size)
        assertEquals(256, frames[0].size)
    }

    @Test fun compute_silence_isLow() {
        val frames = Spectrogram.compute(FloatArray(4_096))
        assertTrue(frames.all { f -> f.all { it <= -100f } })
    }

    @Test fun compute_tooShort_givesNoFrames() = assertEquals(0, Spectrogram.compute(FloatArray(100)).size)

    @Test fun resample_halvesLength() = assertEquals(8_000, Spectrogram.resample(FloatArray(16_000), 32_000, 16_000).size)

    @Test fun resample_filtersAboveNewNyquist() {
        // A 10 kHz tone recorded at 48 kHz must not fold down into the 0–8 kHz picture.
        val tone = sine(10_000.0, 48_000, rate = 48_000)
        val down = Spectrogram.resample(tone, 48_000, 16_000)
        val loud = Spectrogram.compute(sine(1_000.0, 16_000)).maxOf { f -> f.max() }
        val folded = Spectrogram.compute(down).maxOf { f -> f.max() }
        assertTrue("folded $folded vs $loud", folded < loud - 20f)
    }
}
