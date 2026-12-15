package com.wardy.knockwise.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class TempCleanerTest {
    @Test fun tempCleaner_deletesOnlyRecordings() {
        val dir = File(System.getProperty("java.io.tmpdir"), "tc-${System.nanoTime()}").apply { mkdirs() }
        val rec = File(dir, "recording-1.aac").apply { writeText("x") }
        val other = File(dir, "other.txt").apply { writeText("y") }
        assertEquals(1, TempCleaner.clean(dir))
        assertFalse(rec.exists())
        assertTrue(other.exists())
    }
}
