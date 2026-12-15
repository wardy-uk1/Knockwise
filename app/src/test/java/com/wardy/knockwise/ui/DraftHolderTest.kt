package com.wardy.knockwise.ui

import com.wardy.knockwise.model.RecordingContext
import com.wardy.knockwise.model.Where
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.File

class DraftHolderTest {
    private fun tmp() = File(System.getProperty("java.io.tmpdir"), "draft-${System.nanoTime()}.json")

    @Test fun draft_persistsAcrossInstances() {
        val f = tmp()
        DraftHolder(f).apply { context = RecordingContext(where = Where.CABIN); parentId = 5 }
        val again = DraftHolder(f)
        assertEquals(Where.CABIN, again.context.where)
        assertEquals(5L, again.parentId)
    }

    @Test fun draft_corruptFile_givesDefaults() {
        val f = tmp().apply { writeText("{not json") }
        val d = DraftHolder(f)
        assertEquals(RecordingContext(), d.context)
        assertNull(d.parentId)
    }

    @Test fun draft_missingFile_givesDefaults() = assertEquals(RecordingContext(), DraftHolder(tmp()).context)
}
