package com.wardy.knockwise.ui.history

import com.wardy.knockwise.data.sampleDiagnosis
import com.wardy.knockwise.model.RecordingContext
import com.wardy.knockwise.ui.MainDispatcherRule
import com.wardy.knockwise.ui.TestRepo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.cancel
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class HistoryViewModelTest {
    @get:Rule val main = MainDispatcherRule()
    private val t = TestRepo()
    private val vms = mutableListOf<androidx.lifecycle.ViewModel>()
    private fun <T : androidx.lifecycle.ViewModel> T.tracked(): T = also { vms += it }
    @After fun tearDown() { vms.forEach { it.viewModelScope.cancel() }; t.close() }

    private suspend fun save(): Long =
        t.repo.saveClip(File(t.dir, "c${System.nanoTime()}.aac").apply { writeBytes(byteArrayOf(1)) }, 5_000, RecordingContext())

    @Test fun select_maxTwo_replacesOldest() {
        val vm = HistoryViewModel(t.repo).tracked()
        vm.toggleSelect(1); vm.toggleSelect(2); vm.toggleSelect(3)
        assertEquals(listOf(2L, 3L), vm.selection.value)
    }

    @Test fun toggle_sameAgain_deselects() {
        val vm = HistoryViewModel(t.repo).tracked()
        vm.toggleSelect(1); vm.toggleSelect(1)
        assertEquals(emptyList<Long>(), vm.selection.value)
    }

    @Test fun canCompare_onlyWithTwo() {
        val vm = HistoryViewModel(t.repo).tracked()
        vm.toggleSelect(1)
        assertFalse(vm.canCompare.value)
        vm.toggleSelect(2)
        assertTrue(vm.canCompare.value)
    }

    @Test fun delete_removesFromList() = runTest {
        val a = save(); val b = save()
        val vm = HistoryViewModel(t.repo).tracked()
        vm.toggleSelect(a)
        vm.delete(a)
        val items = withContext(Dispatchers.Default.limitedParallelism(1)) {
            withTimeout(10_000) { vm.items.first { list -> list.size == 1 } }
        }
        assertEquals(listOf(b), items.map { it.id })
        assertEquals(emptyList<Long>(), vm.selection.value)
    }

    @Test fun filterOpen_hidesFixedAndUnanalysed() = runTest {
        val open = save(); val fixed = save(); save() // third stays unanalysed
        t.service.results.add(Result.success(sampleDiagnosis)); t.repo.analyse(open)
        t.service.results.add(Result.success(sampleDiagnosis)); t.repo.analyse(fixed)
        t.repo.markFixed(fixed)
        val vm = HistoryViewModel(t.repo).tracked()
        vm.setFilter(HistoryFilter.OPEN)
        val shown = withContext(Dispatchers.Default.limitedParallelism(1)) {
            withTimeout(10_000) { vm.visible.first { it.size == 1 } }
        }
        assertEquals(listOf(open), shown.map { it.id })
    }
}
