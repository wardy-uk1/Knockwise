package com.wardy.knockwise.ui.record

import com.wardy.knockwise.ai.DiagnosisError
import com.wardy.knockwise.audio.AudioRecorderApi
import com.wardy.knockwise.data.ApiKeyStore
import com.wardy.knockwise.data.FakeCrypto
import com.wardy.knockwise.data.SettingsRepository
import com.wardy.knockwise.data.db.Status
import com.wardy.knockwise.data.sampleDiagnosis
import com.wardy.knockwise.data.tempDataStore
import com.wardy.knockwise.model.RecordingContext
import com.wardy.knockwise.model.Where
import com.wardy.knockwise.ui.DraftHolder
import com.wardy.knockwise.ui.MainDispatcherRule
import com.wardy.knockwise.ui.TestRepo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

class FakeRecorder(var duration: Long = 5_000) : AudioRecorderApi {
    override val level = MutableStateFlow(0f)
    override val elapsedMs = MutableStateFlow(0L)
    var file: File? = null
    var started = 0
    override fun start(out: File) { started++; file = out; out.writeBytes(byteArrayOf(1, 2, 3)) }
    override fun stop(): Long = duration
    override fun cancel() { file?.delete() }
}

private suspend fun RecordViewModel.awaitSettled() = withContext(Dispatchers.Default.limitedParallelism(1)) {
    withTimeout(10_000) { state.first { it.isSettled } }
}

private suspend fun RecordViewModel.awaitReady() = withContext(Dispatchers.Default.limitedParallelism(1)) {
    withTimeout(10_000) { ready.first { it } }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class RecordViewModelTest {
    @get:Rule val main = MainDispatcherRule()
    private val t = TestRepo()
    @After fun tearDown() = t.close()

    private suspend fun vm(
        recorder: FakeRecorder = FakeRecorder(), key: String? = "k", draft: DraftHolder = DraftHolder(),
        settings: SettingsRepository = SettingsRepository(tempDataStore()),
    ): RecordViewModel {
        val keys = ApiKeyStore(tempDataStore(), FakeCrypto()).apply { if (key != null) set(key) }
        return RecordViewModel(recorder, t.repo, settings, { if (keys.get() == null) com.wardy.knockwise.ai.AiProvider.GEMINI else null }, draft, t.dir)
    }

    private fun routerFor(default: com.wardy.knockwise.ai.AiProvider, askAll: Boolean, keyed: Set<com.wardy.knockwise.ai.AiProvider>) =
        com.wardy.knockwise.ai.ProviderRouter(com.wardy.knockwise.ai.AiProvider.entries.associateWith { t.service }, { default }, { askAll }, { it in keyed })

    @Test fun stopUnder3s_givesTooShort_andDeletesTemp() = runTest {
        val rec = FakeRecorder(duration = 2_000)
        val vm = vm(rec)
        vm.start(); vm.stop(); vm.awaitSettled()
        assertEquals(RecordUiState.TooShort, vm.state.value)
        assertFalse(rec.file!!.exists())
        assertTrue(t.repo.observeAll().first().isEmpty())
    }

    @Test fun noKey_savesClip_thenNeedsKey() = runTest {
        val vm = vm(key = null)
        vm.start(); vm.stop(); vm.awaitSettled()
        val s = vm.state.value
        assertTrue(s is RecordUiState.NeedsKey)
        val item = t.repo.observe((s as RecordUiState.NeedsKey).id).first()!!
        assertEquals(Status.PENDING, item.status)
        assertTrue(item.audioFile.exists())
    }

    @Test fun success_goesToDone_withDraftContext() = runTest {
        t.service.results.add(Result.success(sampleDiagnosis))
        val vm = vm(draft = DraftHolder().apply { context = RecordingContext(where = Where.CABIN) })
        vm.start(); vm.stop(); vm.awaitSettled()
        assertTrue(vm.state.value is RecordUiState.Done)
        assertEquals(Where.CABIN, t.service.lastCtx!!.where)
    }

    @Test fun networkError_givesErrorWithSavedId() = runTest {
        t.service.results.add(Result.failure(DiagnosisError.Network))
        val vm = vm()
        vm.start(); vm.stop(); vm.awaitSettled()
        val s = vm.state.value as RecordUiState.Error
        assertEquals(DiagnosisError.Network, s.error)
        assertTrue(t.repo.observe(s.id).first()!!.audioFile.exists())
    }

    @Test fun autoStop_whenElapsedReachesMax() = runTest {
        t.service.results.add(Result.success(sampleDiagnosis))
        val rec = FakeRecorder()
        val vm = vm(rec)
        vm.start()
        rec.elapsedMs.value = 30_000
        vm.awaitSettled()
        assertTrue(vm.state.value is RecordUiState.Done)
    }

    @Test fun backgrounded_whileRecording_cancelsAndDeletes() = runTest {
        val rec = FakeRecorder()
        val vm = vm(rec)
        vm.start()
        vm.onBackgrounded()
        assertEquals(RecordUiState.Interrupted, vm.state.value)
        assertFalse(rec.file!!.exists())
        assertTrue(t.repo.observeAll().first().isEmpty())
    }

    @Test fun firstRecordingState_usesSettingMax() = runTest {
        val settings = SettingsRepository(tempDataStore()).apply { setMaxSeconds(15) }
        val vm = vm(settings = settings)
        vm.awaitReady()
        vm.start()
        assertEquals(15, (vm.state.value as RecordUiState.Recording).maxSeconds)
    }

    @Test fun record_noKeyForDefault_needsKeyNamingIt() = runTest {
        val r = routerFor(com.wardy.knockwise.ai.AiProvider.OPENAI, askAll = false, keyed = setOf(com.wardy.knockwise.ai.AiProvider.GEMINI))
        val vm = RecordViewModel(FakeRecorder(), t.repo, SettingsRepository(tempDataStore()), { r.missingKey() }, DraftHolder(), t.dir)
        vm.start(); vm.stop(); vm.awaitSettled()
        assertEquals(com.wardy.knockwise.ai.AiProvider.OPENAI, (vm.state.value as RecordUiState.NeedsKey).provider)
    }

    @Test fun record_askAllWithOneKey_proceeds() = runTest {
        t.service.results.add(Result.success(sampleDiagnosis))
        val r = routerFor(com.wardy.knockwise.ai.AiProvider.OPENAI, askAll = true, keyed = setOf(com.wardy.knockwise.ai.AiProvider.MISTRAL))
        val vm = RecordViewModel(FakeRecorder(), t.repo, SettingsRepository(tempDataStore()), { r.missingKey() }, DraftHolder(), t.dir)
        vm.start(); vm.stop(); vm.awaitSettled()
        assertTrue(vm.state.value is RecordUiState.Done)
    }
}
