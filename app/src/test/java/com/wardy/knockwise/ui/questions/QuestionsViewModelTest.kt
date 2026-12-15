package com.wardy.knockwise.ui.questions

import com.wardy.knockwise.model.ChangesWith
import com.wardy.knockwise.model.RecordingContext
import com.wardy.knockwise.model.When
import com.wardy.knockwise.model.Where
import com.wardy.knockwise.ui.DraftHolder
import com.wardy.knockwise.ui.MainDispatcherRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test

class QuestionsViewModelTest {
    @get:Rule val main = MainDispatcherRule()

    @Test fun toggleWhen_addsThenRemoves() {
        val vm = QuestionsViewModel(DraftHolder())
        vm.toggleWhen(When.IDLE)
        assertEquals(setOf(When.IDLE), vm.state.value.whenHeard)
        vm.toggleWhen(When.IDLE)
        assertEquals(emptySet<When>(), vm.state.value.whenHeard)
    }

    @Test fun selectWhere_sameAgain_clears() {
        val vm = QuestionsViewModel(DraftHolder())
        vm.selectWhere(Where.CABIN)
        vm.selectWhere(Where.CABIN)
        assertNull(vm.state.value.where)
    }

    @Test fun selectChangesWith_sameAgain_clears() {
        val vm = QuestionsViewModel(DraftHolder())
        vm.selectChangesWith(ChangesWith.ROAD_SPEED)
        vm.selectChangesWith(ChangesWith.ROAD_SPEED)
        assertNull(vm.state.value.changesWith)
    }

    @Test fun confirm_writesDraft() {
        val draft = DraftHolder()
        val vm = QuestionsViewModel(draft)
        vm.selectWhere(Where.UNDER_CAR); vm.setNote("after rain")
        vm.confirm()
        assertEquals(RecordingContext(where = Where.UNDER_CAR, note = "after rain"), draft.context)
    }

    @Test fun skip_writesEmptyDraft() {
        val draft = DraftHolder().apply { context = RecordingContext(note = "old") }
        QuestionsViewModel(draft).skip()
        assertEquals(RecordingContext(), draft.context)
    }

    @Test fun recordAgain_prefillsAnswers() {
        val draft = DraftHolder().apply { context = RecordingContext(where = Where.CABIN); parentId = 3 }
        assertEquals(Where.CABIN, QuestionsViewModel(draft).state.value.where)
    }

    @Test fun freshRecording_startsEmpty() {
        val draft = DraftHolder().apply { context = RecordingContext(where = Where.CABIN) }
        assertNull(QuestionsViewModel(draft).state.value.where)
    }

    @Test fun skip_keepsParentLink() {
        val draft = DraftHolder().apply { parentId = 3 }
        QuestionsViewModel(draft).skip()
        assertEquals(3L, draft.parentId)
    }
}
