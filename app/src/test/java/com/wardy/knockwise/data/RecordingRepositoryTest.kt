package com.wardy.knockwise.data

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.wardy.knockwise.ai.DiagnosisError
import com.wardy.knockwise.ai.DiagnosisService
import com.wardy.knockwise.data.db.AppDatabase
import com.wardy.knockwise.data.db.FixStatus
import com.wardy.knockwise.data.db.Status
import com.wardy.knockwise.model.Cause
import com.wardy.knockwise.model.Diagnosis
import com.wardy.knockwise.model.RecordingContext
import com.wardy.knockwise.model.Severity
import com.wardy.knockwise.model.Where
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

class FakeDiagnosisService : DiagnosisService {
    val results = ArrayDeque<Result<Diagnosis>>()
    var lastAudio: ByteArray? = null
    var lastCtx: RecordingContext? = null
    override suspend fun diagnose(audio: ByteArray, mimeType: String, ctx: RecordingContext): Result<Diagnosis> {
        lastAudio = audio; lastCtx = ctx
        return results.removeFirst()
    }
}

val sampleDiagnosis = Diagnosis("tick", Severity.GREEN, listOf(Cause("Lifter tick", 0.7f, "r")), listOf("check oil"))

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class RecordingRepositoryTest {
    private lateinit var db: AppDatabase
    private lateinit var dir: File
    private val service = FakeDiagnosisService()
    private var now = 1_000L
    private lateinit var repo: RecordingRepository

    @Before fun setUp() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), AppDatabase::class.java)
            .allowMainThreadQueries().build()
        dir = File(System.getProperty("java.io.tmpdir"), "kw-" + System.nanoTime()).apply { mkdirs() }
        repo = RecordingRepository(db.recordingDao(), service, dir) { now }
    }

    @After fun tearDown() { db.close(); dir.deleteRecursively() }

    private fun temp(bytes: ByteArray = byteArrayOf(9, 8, 7)) =
        File(dir, "temp-${System.nanoTime()}.aac").apply { writeBytes(bytes) }

    @Test fun saveClip_movesFileAndStoresPending() = runTest {
        val t = temp()
        val id = repo.saveClip(t, 5_000, RecordingContext(where = Where.ENGINE_BAY))
        val item = repo.observe(id).first()!!
        assertFalse(t.exists())
        assertTrue(item.audioFile.exists())
        assertEquals(File(dir, "clips"), item.audioFile.parentFile)
        assertEquals(Status.PENDING, item.status)
        assertEquals(Where.ENGINE_BAY, item.ctx.where)
        assertEquals("Unanalysed recording", item.title)
    }

    @Test fun analyse_success_setsDone() = runTest {
        val id = repo.saveClip(temp(), 5_000, RecordingContext(note = "warm"))
        service.results.add(Result.success(sampleDiagnosis))
        assertTrue(repo.analyse(id).isSuccess)
        val item = repo.observe(id).first()!!
        assertEquals(Status.DONE, item.status)
        assertEquals("Lifter tick", item.title)
        assertEquals(sampleDiagnosis, item.diagnosis)
        assertEquals("warm", service.lastCtx!!.note)
        assertTrue(service.lastAudio!!.contentEquals(byteArrayOf(9, 8, 7)))
    }

    @Test fun analyse_networkFailure_keepsClipAndSetsFailed() = runTest {
        val id = repo.saveClip(temp(), 5_000, RecordingContext())
        service.results.add(Result.failure(DiagnosisError.Network))
        assertTrue(repo.analyse(id).exceptionOrNull() is DiagnosisError.Network)
        val item = repo.observe(id).first()!!
        assertEquals(Status.FAILED, item.status)
        assertEquals(DiagnosisError.Network, item.error)
        assertTrue(item.audioFile.exists())
    }

    @Test fun analyse_retryAfterFailure_succeeds() = runTest {
        val id = repo.saveClip(temp(), 5_000, RecordingContext())
        service.results.add(Result.failure(DiagnosisError.Server(503)))
        service.results.add(Result.success(sampleDiagnosis))
        repo.analyse(id); repo.analyse(id)
        val item = repo.observe(id).first()!!
        assertEquals(Status.DONE, item.status)
        assertNull(item.error)
    }

    @Test fun observeAll_newestFirst() = runTest {
        now = 1_000; val a = repo.saveClip(temp(), 5_000, RecordingContext())
        now = 2_000; val b = repo.saveClip(temp(), 5_000, RecordingContext())
        assertEquals(listOf(b, a), repo.observeAll().first().map { it.id })
    }

    @Test fun delete_removesFile() = runTest {
        val id = repo.saveClip(temp(), 5_000, RecordingContext())
        val file = repo.observe(id).first()!!.audioFile
        repo.delete(id)
        assertFalse(file.exists())
        assertNull(repo.observe(id).first())
    }

    @Test fun analyse_missingClip_failsWithoutCrash() = runTest {
        val id = repo.saveClip(temp(), 5_000, RecordingContext())
        repo.observe(id).first()!!.audioFile.delete()
        assertTrue(repo.analyse(id).exceptionOrNull() is DiagnosisError.Unreadable)
        assertEquals(Status.FAILED, repo.observe(id).first()!!.status)
    }

    @Test fun setChecked_roundTrips() = runTest {
        val id = repo.saveClip(temp(), 5_000, RecordingContext())
        repo.setChecked(id, 1, true); repo.setChecked(id, 2, true); repo.setChecked(id, 1, false)
        assertEquals(setOf(2), repo.observe(id).first()!!.checked)
    }

    @Test fun markFixed_thenUndo() = runTest {
        val id = repo.saveClip(temp(), 5_000, RecordingContext())
        repo.markFixed(id)
        assertEquals(FixStatus.FIXED, repo.observe(id).first()!!.fixStatus)
        repo.undoFixed(id)
        assertEquals(FixStatus.OPEN, repo.observe(id).first()!!.fixStatus)
    }

    @Test fun saveClip_storesParentId() = runTest {
        val p = repo.saveClip(temp(), 5_000, RecordingContext())
        val c = repo.saveClip(temp(), 5_000, RecordingContext(), parentId = p)
        assertEquals(p, repo.observe(c).first()!!.parentId)
    }

    @Test fun followUp_gone_confirmsBoth() = runTest {
        val p = repo.saveClip(temp(), 5_000, RecordingContext()); repo.markFixed(p)
        now += 1
        val c = repo.saveClip(temp(), 5_000, RecordingContext(), parentId = p)
        repo.resolveFollowUp(c, gone = true)
        assertEquals(FixStatus.CONFIRMED, repo.observe(p).first()!!.fixStatus)
        assertEquals(FixStatus.CONFIRMED, repo.observe(c).first()!!.fixStatus)
    }

    @Test fun followUp_stillThere_reopensParent() = runTest {
        val p = repo.saveClip(temp(), 5_000, RecordingContext()); repo.markFixed(p)
        now += 1
        val c = repo.saveClip(temp(), 5_000, RecordingContext(), parentId = p)
        repo.resolveFollowUp(c, gone = false)
        assertEquals(FixStatus.OPEN, repo.observe(p).first()!!.fixStatus)
    }

    @Test fun followUp_parentDeleted_noCrash() = runTest {
        val p = repo.saveClip(temp(), 5_000, RecordingContext())
        val c = repo.saveClip(temp(), 5_000, RecordingContext(), parentId = p)
        repo.delete(p)
        repo.resolveFollowUp(c, gone = true)
        assertEquals(FixStatus.OPEN, repo.observe(c).first()!!.fixStatus)
    }

    @Test fun followUp_childRecordedBeforeFix_isNotEligible() = runTest {
        now = 1_000; val p = repo.saveClip(temp(), 5_000, RecordingContext())
        now = 2_000; val c = repo.saveClip(temp(), 5_000, RecordingContext(), parentId = p)
        now = 3_000; repo.markFixed(p)
        assertFalse(repo.isFollowUpPending(c))
        repo.resolveFollowUp(c, gone = true)
        assertEquals(FixStatus.FIXED, repo.observe(p).first()!!.fixStatus)
    }

    @Test fun followUp_childRecordedAfterFix_isEligible() = runTest {
        now = 1_000; val p = repo.saveClip(temp(), 5_000, RecordingContext())
        now = 2_000; repo.markFixed(p)
        now = 3_000; val c = repo.saveClip(temp(), 5_000, RecordingContext(), parentId = p)
        assertTrue(repo.isFollowUpPending(c))
    }

    @Test fun failedRecording_remembersProvider() = runTest {
        val id = repo.saveClip(temp(), 5_000, RecordingContext())
        service.results.add(Result.failure(com.wardy.knockwise.ai.ProviderFailure(com.wardy.knockwise.ai.AiProvider.OPENAI, DiagnosisError.BadApiKey)))
        assertTrue(repo.analyse(id).exceptionOrNull() is DiagnosisError.BadApiKey)
        val item = repo.observe(id).first()!!
        assertEquals(DiagnosisError.BadApiKey, item.error)
        assertEquals(com.wardy.knockwise.ai.AiProvider.OPENAI, item.errorProvider)
    }

    @Test fun allAisFailed_notesStored() = runTest {
        val id = repo.saveClip(temp(), 5_000, RecordingContext())
        service.results.add(Result.failure(com.wardy.knockwise.ai.ProviderFailure(com.wardy.knockwise.ai.AiProvider.GEMINI,
            DiagnosisError.Timeout, listOf("Gemini failed: took too long", "ChatGPT failed: key rejected"))))
        repo.analyse(id)
        assertEquals(listOf("Gemini failed: took too long", "ChatGPT failed: key rejected"), repo.observe(id).first()!!.errorNotes)
        service.results.add(Result.success(sampleDiagnosis))
        repo.analyse(id)
        assertEquals(emptyList<String>(), repo.observe(id).first()!!.errorNotes)
    }
}
