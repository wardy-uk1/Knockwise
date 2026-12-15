package com.wardy.knockwise.report

import android.graphics.Bitmap
import android.graphics.Color
import com.wardy.knockwise.audio.Spectrogram

/** Draws a spectrogram as an amber-on-black heat map, low frequencies at the bottom. */
object SpectrogramImage {
    private const val TOP_DB = -20f

    fun render(frames: Array<FloatArray>, width: Int = 1200, height: Int = 400): Bitmap? {
        if (frames.isEmpty()) return null
        val bins = frames[0].size
        val pixels = IntArray(width * height)
        for (x in 0 until width) {
            val frame = frames[(x.toLong() * frames.size / width).toInt().coerceAtMost(frames.size - 1)]
            for (y in 0 until height) {
                val bin = ((height - 1 - y).toLong() * bins / height).toInt()
                val t = ((frame[bin] - Spectrogram.FLOOR_DB) / (TOP_DB - Spectrogram.FLOOR_DB)).coerceIn(0f, 1f)
                pixels[y * width + x] = ramp(t * t)
            }
        }
        return Bitmap.createBitmap(pixels, width, height, Bitmap.Config.ARGB_8888)
    }

    /** Black → deep red → amber → pale yellow. */
    private fun ramp(t: Float): Int {
        val r = (t * 3f).coerceAtMost(1f)
        val g = ((t - 0.33f) * 1.6f).coerceIn(0f, 1f) * 0.85f
        val b = ((t - 0.75f) * 3f).coerceIn(0f, 1f) * 0.7f
        return Color.rgb((r * 255).toInt(), (g * 255).toInt(), (b * 255).toInt())
    }
}
