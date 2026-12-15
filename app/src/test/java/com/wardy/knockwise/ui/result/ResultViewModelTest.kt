package com.wardy.knockwise.ui.result

import com.wardy.knockwise.ai.DiagnosisError
import com.wardy.knockwise.data.db.FixStatus
import com.wardy.knockwise.data.db.Status
import com.wardy.knockwise.model.Where
import com.wardy.knockwise.ui.DraftHolder
import com.wardy.knockwise.data.sampleDiagnosis
import com.wardy.knockwise.model.RecordingContext
import com.wardy.knockwise.ui.MainDispatcherRule
import com.wardy.knockwise.ui.TestRepo
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.cancel
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ResultViewModelTest {
    @get:Rule val main = MainDispatcherRule()
    private val t = TestRepo()
    private val vms = mutableListOf<androidx.lifecycle.ViewModel>()
    private fun <T : androidx.lifecycle.ViewModel> T.tracked(): T = also { vms += it }
    @After fun tearDown() { vms.forEach { it.viewModelScope.cancel() }; t.close() }

    @Test fun resultRetry_reanalyses() = runTest {
        val tmp = File(t.dir, "x.aac").apply { writeBytes(byteArrayOf(1)) }
        val id = t.repo.saveClip(tmp, 5_000, RecordingContext())
        t.service.results.add(Result.failure(DiagnosisError.Network))
        t.repo.analyse(id)
        t.service.results.add(Result.success(sampleDiagnosis))
        val vm = ResultViewModel(id, t.repo).tracked()
        vm.retry()
        assertEquals(Status.DONE, t.repo.observe(id).first()!!.status)
        assertEquals(null, vm.retryError.value)
    }

    @Test fun retry_failure_exposesError() = runTest {
        val tmp = File(t.dir, "y.aac").apply { writeBytes(byteArrayOf(1)) }
        val id = t.repo.saveClip(tmp, 5_000, RecordingContext())
        t.service.results.add(Result.failure(DiagnosisError.BadApiKey))
        val vm = ResultViewModel(id, t.repo).tracked()
        vm.retry()
        assertEquals(DiagnosisError.BadApiKey, vm.retryError.value)
    }

    @Test fun errorText_exactCopy() {
        assertEquals("Add your Gemini API key first", ErrorText.of(DiagnosisError.NoApiKey))
        assertEquals("Gemini rejected the API key — check it in Settings", ErrorText.of(DiagnosisError.BadApiKey))
        assertEquals("No connection — your recording is saved. Try again when you're online", ErrorText.of(DiagnosisError.Network))
        assertEquals("Gemini had a problem (error 500) — try again", ErrorText.of(DiagnosisError.Server(500)))
        assertEquals("Gemini doesn't recognise that model — check it in Settings", ErrorText.of(DiagnosisError.ModelNotFound))
        assertEquals("Gemini's free limit reached — wait a minute and try again", ErrorText.of(DiagnosisError.RateLimited))
        assertEquals("Couldn't read the result — try again", ErrorText.of(DiagnosisError.Unreadable))
    }

    private suspend fun saved(ctx: RecordingContext = RecordingContext(), parentId: Long? = null) =
        t.repo.saveClip(File(t.dir, "z${System.nanoTime()}.aac").apply { writeBytes(byteArrayOf(1)) }, 5_000, ctx, parentId)

    @Test fun toggleCheck_persists() = runTest {
        val id = saved()
        val vm = ResultViewModel(id, t.repo).tracked()
        vm.toggleCheckNow(0)
        assertEquals(setOf(0), t.repo.observe(id).first()!!.checked)
        vm.toggleCheckNow(0)
        assertEquals(emptySet<Int>(), t.repo.observe(id).first()!!.checked)
    }

    @Test fun prepareRecordAgain_setsDraftAndParent() = runTest {
        val id = saved(RecordingContext(where = Where.WHEEL_AREA))
        val draft = DraftHolder()
        ResultViewModel(id, t.repo, draft).tracked().prepareRecordAgainNow()
        assertEquals(Where.WHEEL_AREA, draft.context.where)
        assertEquals(id, draft.parentId)
    }

    @Test fun resolveGone_confirmsParent() = runTest {
        val p = saved(); t.repo.markFixed(p)
        Thread.sleep(5)
        val c = saved(parentId = p)
        ResultViewModel(c, t.repo).tracked().resolveNow(gone = true)
        assertEquals(FixStatus.CONFIRMED, t.repo.observe(p).first()!!.fixStatus)
    }

    @Test fun rapidTicks_bothKept() = runTest {
        val id = saved()
        val vm = ResultViewModel(id, t.repo).tracked()
        kotlinx.coroutines.coroutineScope {
            launch { vm.toggleCheckNow(0) }
            launch { vm.toggleCheckNow(1) }
        }
        assertEquals(setOf(0, 1), t.repo.observe(id).first()!!.checked)
    }
}
