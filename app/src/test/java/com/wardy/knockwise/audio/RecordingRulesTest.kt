package com.wardy.knockwise.audio

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RecordingRulesTest {
    @Test fun autoStop_atMax() {
        assertTrue(RecordingRules.shouldAutoStop(30_000, 30))
        assertFalse(RecordingRules.shouldAutoStop(29_999, 30))
    }

    @Test fun autoStop_neverBeyondHardCap() = assertTrue(RecordingRules.shouldAutoStop(30_000, 90))

    @Test fun tooShort_under3s() {
        assertTrue(RecordingRules.isTooShort(2_999))
        assertFalse(RecordingRules.isTooShort(3_000))
    }

    @Test fun normaliseLevel_clamps() {
        assertTrue(RecordingRules.normaliseLevel(0) == 0f)
        assertTrue(RecordingRules.normaliseLevel(40_000) == 1f)
        assertTrue(RecordingRules.normaliseLevel(3_000) in 0.01f..0.99f)
    }
}
