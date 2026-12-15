package com.wardy.knockwise.audio

import android.graphics.Bitmap
import com.wardy.knockwise.ai.ClipConverter
import com.wardy.knockwise.ai.WavEncoder
import com.wardy.knockwise.report.SpectrogramImage
import java.io.ByteArrayOutputStream
import java.io.File

/** Decodes the recorded AAC on the phone into WAV (ChatGPT, Mistral) or a spectrogram PNG (Claude). */
class AndroidClipConverter(private val cacheDir: File) : ClipConverter {
    // "Ask all AIs" asks for WAV and a picture of the same clip at once: decode it only once.
    private val lock = Any()
    private var lastInput: ByteArray? = null
    private var lastDecoded: FloatArray? = null

    private fun decode(aac: ByteArray): FloatArray? = synchronized(lock) {
        if (lastInput === aac) return lastDecoded
        decodeUncached(aac).also { lastInput = aac; lastDecoded = it }
    }

    private fun decodeUncached(aac: ByteArray): FloatArray? {
        val tmp = File(cacheDir, "convert-${System.nanoTime()}.aac")
        return try {
            tmp.writeBytes(aac)
            AudioDecoder.decodeMono16k(tmp)
        } finally {
            tmp.delete()
        }
    }

    override fun toWav(aac: ByteArray): ByteArray? = decode(aac)?.let { WavEncoder.encode(it, 16_000) }

    override fun spectrogramPng(aac: ByteArray): ByteArray? {
        val samples = decode(aac) ?: return null
        val bmp = SpectrogramImage.render(Spectrogram.compute(samples), width = 1024, height = 512) ?: return null
        return ByteArrayOutputStream().use { out -> bmp.compress(Bitmap.CompressFormat.PNG, 100, out); out.toByteArray() }
    }
}
