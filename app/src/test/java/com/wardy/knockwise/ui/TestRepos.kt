package com.wardy.knockwise.ui

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.wardy.knockwise.data.FakeDiagnosisService
import com.wardy.knockwise.data.RecordingRepository
import com.wardy.knockwise.data.db.AppDatabase
import java.io.File

class TestRepo {
    val db: AppDatabase = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), AppDatabase::class.java)
        .allowMainThreadQueries().build()
    val dir: File = File(System.getProperty("java.io.tmpdir"), "kwui-" + System.nanoTime()).apply { mkdirs() }
    val service = FakeDiagnosisService()
    val repo = RecordingRepository(db.recordingDao(), service, dir)
    fun close() { db.close(); dir.deleteRecursively() }
}
