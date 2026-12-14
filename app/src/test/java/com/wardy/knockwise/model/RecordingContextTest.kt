package com.wardy.knockwise.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RecordingContextTest {
    @Test
    fun describe_omitsSkippedAnswers() {
        assertEquals(emptyList<String>(), RecordingContext(null, emptySet(), null, "").describe())
    }

    @Test
    fun describe_listsAnswers() {
        val lines = RecordingContext(
            Where.ENGINE_BAY, setOf(When.IDLE, When.COLD_START), ChangesWith.ENGINE_SPEED, "only when warm"
        ).describe()
        assertTrue(lines.contains("Location: engine bay"))
        assertTrue(lines.contains("Heard when: idle, cold start"))
        assertTrue(lines.contains("Changes with: engine speed"))
        assertTrue(lines.contains("Note: only when warm"))
    }

    @Test
    fun severityLabels_matchSpec() {
        assertEquals("Monitor it", Severity.GREEN.label)
        assertEquals("Get it checked soon", Severity.AMBER.label)
        assertEquals("Stop driving", Severity.RED.label)
    }
}
