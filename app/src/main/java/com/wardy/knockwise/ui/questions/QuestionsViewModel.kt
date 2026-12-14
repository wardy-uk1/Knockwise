package com.wardy.knockwise.ui.questions

import androidx.lifecycle.ViewModel
import com.wardy.knockwise.model.ChangesWith
import com.wardy.knockwise.model.RecordingContext
import com.wardy.knockwise.model.When
import com.wardy.knockwise.model.Where
import com.wardy.knockwise.ui.DraftHolder
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update

class QuestionsViewModel(private val draft: DraftHolder) : ViewModel() {
    private val _state = MutableStateFlow(RecordingContext())
    val state: StateFlow<RecordingContext> = _state

    fun selectWhere(w: Where?) = _state.update { it.copy(where = if (it.where == w) null else w) }
    fun toggleWhen(w: When) = _state.update { it.copy(whenHeard = if (w in it.whenHeard) it.whenHeard - w else it.whenHeard + w) }
    fun selectChangesWith(c: ChangesWith?) = _state.update { it.copy(changesWith = if (it.changesWith == c) null else c) }
    fun setNote(note: String) = _state.update { it.copy(note = note.take(300)) }

    fun confirm() { draft.context = _state.value }
    fun skip() { draft.context = RecordingContext() }
}
