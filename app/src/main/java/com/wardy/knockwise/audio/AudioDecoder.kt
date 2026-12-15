package com.wardy.knockwise.audio

import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import java.io.File
import java.nio.ByteOrder

/** Decodes a recording to 16 kHz mono floats for the spectrogram. Returns null if anything fails. */
object AudioDecoder {
    private const val TIME_LIMIT_NS = 8_000_000_000L

    /** Growable float array without boxing (a 30 s clip is over a million samples). */
    private class FloatBuffer {
        private var data = FloatArray(1 shl 16)
        var size = 0
            private set
        fun add(v: Float) {
            if (size == data.size) data = data.copyOf(size * 2)
            data[size++] = v
        }
        fun toArray(): FloatArray = data.copyOf(size)
    }

    fun decodeMono16k(file: File): FloatArray? = runCatching {
        if (!file.exists() || file.length() == 0L) return null
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        try {
            extractor.setDataSource(file.absolutePath)
            val track = (0 until extractor.trackCount).firstOrNull {
                extractor.getTrackFormat(it).getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true
            } ?: return null
            extractor.selectTrack(track)
            val format = extractor.getTrackFormat(track)
            var rate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            var channels = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
            var pcmFloat = false
            codec = MediaCodec.createDecoderByType(format.getString(MediaFormat.KEY_MIME)!!)
            codec.configure(format, null, null, 0)
            codec.start()
            val out = FloatBuffer()
            val deadline = System.nanoTime() + TIME_LIMIT_NS
            val info = MediaCodec.BufferInfo()
            var inputDone = false
            while (true) {
                // Some vendor decoders never signal end-of-stream on odd clips: give up rather than spin forever.
                if (System.nanoTime() > deadline || Thread.currentThread().isInterrupted) break
                if (!inputDone) {
                    val inIdx = codec.dequeueInputBuffer(10_000)
                    if (inIdx >= 0) {
                        val buf = codec.getInputBuffer(inIdx)!!
                        val size = extractor.readSampleData(buf, 0)
                        if (size < 0) {
                            codec.queueInputBuffer(inIdx, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            inputDone = true
                        } else {
                            codec.queueInputBuffer(inIdx, 0, size, extractor.sampleTime, 0)
                            extractor.advance()
                        }
                    }
                }
                val outIdx = codec.dequeueOutputBuffer(info, 10_000)
                if (outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    val f = codec.outputFormat
                    rate = f.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                    channels = f.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                    pcmFloat = f.containsKey(MediaFormat.KEY_PCM_ENCODING) &&
                        f.getInteger(MediaFormat.KEY_PCM_ENCODING) == AudioFormat.ENCODING_PCM_FLOAT
                } else if (outIdx >= 0) {
                    val buf = codec.getOutputBuffer(outIdx)!!.order(ByteOrder.nativeOrder())
                    buf.position(info.offset); buf.limit(info.offset + info.size)
                    if (pcmFloat) {
                        val fb = buf.asFloatBuffer()
                        while (fb.remaining() >= channels) { var s = 0f; repeat(channels) { s += fb.get() }; out.add(s / channels) }
                    } else {
                        val sb = buf.asShortBuffer()
                        while (sb.remaining() >= channels) { var s = 0f; repeat(channels) { s += sb.get() / 32768f }; out.add(s / channels) }
                    }
                    codec.releaseOutputBuffer(outIdx, false)
                    if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) break
                }
            }
            if (out.size == 0) null else Spectrogram.resample(out.toArray(), rate, 16_000)
        } finally {
            runCatching { codec?.stop() }
            codec?.release()
            extractor.release()
        }
    }.getOrNull()
}
