package com.wardy.knockwise.audio

import kotlin.math.sqrt

object RecordingRules {
    const val MIN_MS = 3_000L
    const val HARD_CAP_SECONDS = 30

    fun shouldAutoStop(elapsedMs: Long, maxSeconds: Int): Boolean =
        elapsedMs >= maxSeconds.coerceAtMost(HARD_CAP_SECONDS) * 1_000L

    fun isTooShort(durationMs: Long): Boolean = durationMs < MIN_MS

    /** MediaRecorder.maxAmplitude (0..32767) to a 0..1 meter value; sqrt so quiet sounds still show. */
    fun normaliseLevel(maxAmplitude: Int): Float = sqrt(maxAmplitude / 32767f).coerceIn(0f, 1f)
}
