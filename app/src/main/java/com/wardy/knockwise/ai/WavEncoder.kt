package com.wardy.knockwise.ai

import java.nio.ByteBuffer
import java.nio.ByteOrder

/** 16-bit mono PCM WAV writer (ChatGPT and Mistral take WAV, not AAC). */
object WavEncoder {
    fun encode(samples: FloatArray, sampleRate: Int): ByteArray {
        val dataSize = samples.size * 2
        val b = ByteBuffer.allocate(44 + dataSize).order(ByteOrder.LITTLE_ENDIAN)
        b.put("RIFF".toByteArray()); b.putInt(36 + dataSize); b.put("WAVE".toByteArray())
        b.put("fmt ".toByteArray()); b.putInt(16); b.putShort(1); b.putShort(1)
        b.putInt(sampleRate); b.putInt(sampleRate * 2); b.putShort(2); b.putShort(16)
        b.put("data".toByteArray()); b.putInt(dataSize)
        for (s in samples) b.putShort((s.coerceIn(-1f, 1f) * 32767f).toInt().toShort())
        return b.array()
    }
}

/** Turns the recorded AAC clip into what a provider needs. Returns null if the clip can't be decoded. */
interface ClipConverter {
    fun toWav(aac: ByteArray): ByteArray?
    fun spectrogramPng(aac: ByteArray): ByteArray?
}
