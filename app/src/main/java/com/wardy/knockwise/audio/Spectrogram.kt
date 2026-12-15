package com.wardy.knockwise.audio

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.log10
import kotlin.math.sin
import kotlin.math.sqrt

/** Pure-Kotlin short-time FFT used for the spectrogram picture. */
object Spectrogram {
    const val FLOOR_DB = -120f

    /** In-place iterative radix-2 FFT. Array length must be a power of two. */
    fun fft(re: DoubleArray, im: DoubleArray) {
        val n = re.size
        var j = 0
        for (i in 1 until n) {
            var bit = n shr 1
            while (j and bit != 0) { j = j xor bit; bit = bit shr 1 }
            j = j xor bit
            if (i < j) {
                re[i] = re[j].also { re[j] = re[i] }
                im[i] = im[j].also { im[j] = im[i] }
            }
        }
        var len = 2
        while (len <= n) {
            val ang = -2 * PI / len
            val wr = cos(ang); val wi = sin(ang)
            var i = 0
            while (i < n) {
                var cr = 1.0; var ci = 0.0
                for (k in 0 until len / 2) {
                    val ar = re[i + k + len / 2] * cr - im[i + k + len / 2] * ci
                    val ai = re[i + k + len / 2] * ci + im[i + k + len / 2] * cr
                    re[i + k + len / 2] = re[i + k] - ar; im[i + k + len / 2] = im[i + k] - ai
                    re[i + k] += ar; im[i + k] += ai
                    val ncr = cr * wr - ci * wi; ci = cr * wi + ci * wr; cr = ncr
                }
                i += len
            }
            len = len shl 1
        }
    }

    /** Frames × (size/2) magnitudes in dB (floored at [FLOOR_DB]), Hann-windowed. */
    fun compute(samples: FloatArray, sampleRate: Int = 16_000, size: Int = 512, hop: Int = 256): Array<FloatArray> {
        if (samples.size < size) return emptyArray()
        val window = DoubleArray(size) { 0.5 - 0.5 * cos(2 * PI * it / (size - 1)) }
        val count = (samples.size - size) / hop + 1
        return Array(count) { f ->
            val re = DoubleArray(size) { samples[f * hop + it] * window[it] }
            val im = DoubleArray(size)
            fft(re, im)
            FloatArray(size / 2) { k ->
                val mag = sqrt(re[k] * re[k] + im[k] * im[k]) / size
                (20 * log10(mag + 1e-12)).toFloat().coerceAtLeast(FLOOR_DB)
            }
        }
    }

    /** Linear-interpolation resample. */
    fun resample(samples: FloatArray, fromRate: Int, toRate: Int): FloatArray {
        if (fromRate == toRate || samples.isEmpty()) return samples
        val outLen = (samples.size.toLong() * toRate / fromRate).toInt()
        val ratio = fromRate.toDouble() / toRate
        return FloatArray(outLen) { i ->
            val pos = i * ratio
            val a = pos.toInt().coerceAtMost(samples.size - 1)
            val b = (a + 1).coerceAtMost(samples.size - 1)
            val t = (pos - a).toFloat()
            samples[a] * (1 - t) + samples[b] * t
        }
    }
}
