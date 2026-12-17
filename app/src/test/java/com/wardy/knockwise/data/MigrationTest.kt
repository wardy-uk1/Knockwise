package com.wardy.knockwise.data

import androidx.room.testing.MigrationTestHelper
import androidx.test.platform.app.InstrumentationRegistry
import com.wardy.knockwise.data.db.AppDatabase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class MigrationTest {
    @get:Rule val helper = MigrationTestHelper(InstrumentationRegistry.getInstrumentation(), AppDatabase::class.java)

    @Test fun migrate1To2_keepsRowsAndDefaultsOpen() {
        helper.createDatabase("mig.db", 1).apply {
            execSQL("INSERT INTO recordings (id, createdAt, audioPath, durationMs, contextJson, status, diagnosisJson, errorKind) " +
                "VALUES (7, 1000, '/x.aac', 5000, '{}', 'DONE', '{\"summary\":\"s\"}', NULL)")
            close()
        }
        val db = helper.runMigrationsAndValidate("mig.db", 2, true, AppDatabase.MIGRATION_1_2)
        db.query("SELECT id, diagnosisJson, fixStatus, parentId, checkedJson FROM recordings").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals(7L, c.getLong(0))
            assertEquals("{\"summary\":\"s\"}", c.getString(1))
            assertEquals("OPEN", c.getString(2))
            assertTrue(c.isNull(3))
            assertTrue(c.isNull(4))
        }
    }

    @Test fun migrate2To3_addsErrorDetail() {
        helper.createDatabase("mig3.db", 2).apply {
            execSQL("INSERT INTO recordings (id, createdAt, audioPath, durationMs, contextJson, status, fixStatus) VALUES (1, 1, '/a.aac', 1, '{}', 'FAILED', 'OPEN')")
            close()
        }
        val db = helper.runMigrationsAndValidate("mig3.db", 3, true, AppDatabase.MIGRATION_2_3)
        db.query("SELECT id, errorDetail FROM recordings").use { c -> assertTrue(c.moveToFirst()); assertTrue(c.isNull(1)) }
    }
}
