package com.wardy.knockwise.ui.result

import com.wardy.knockwise.ai.DiagnosisError
import com.wardy.knockwise.data.db.Status
import com.wardy.knockwise.data.sampleDiagnosis
import com.wardy.knockwise.model.RecordingContext
import com.wardy.knockwise.ui.MainDispatcherRule
import com.wardy.knockwise.ui.TestRepo
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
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
    @After fun tearDown() = t.close()

    @Test fun resultRetry_reanalyses() = runTest {
        val tmp = File(t.dir, "x.aac").apply { writeBytes(byteArrayOf(1)) }
        val id = t.repo.saveClip(tmp, 5_000, RecordingContext())
        t.service.results.add(Result.failure(DiagnosisError.Network))
        t.repo.analyse(id)
        t.service.results.add(Result.success(sampleDiagnosis))
        val vm = ResultViewModel(id, t.repo)
        vm.retry()
        assertEquals(Status.DONE, t.repo.observe(id).first()!!.status)
        assertEquals(null, vm.retryError.value)
    }

    @Test fun retry_failure_exposesError() = runTest {
        val tmp = File(t.dir, "y.aac").apply { writeBytes(byteArrayOf(1)) }
        val id = t.repo.saveClip(tmp, 5_000, RecordingContext())
        t.service.results.add(Result.failure(DiagnosisError.BadApiKey))
        val vm = ResultViewModel(id, t.repo)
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
}
