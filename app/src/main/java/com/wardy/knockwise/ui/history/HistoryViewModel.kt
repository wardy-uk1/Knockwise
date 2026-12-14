package com.wardy.knockwise.ui.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.wardy.knockwise.data.RecordingItem
import com.wardy.knockwise.data.RecordingRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class HistoryViewModel(private val repo: RecordingRepository) : ViewModel() {
    val items: StateFlow<List<RecordingItem>> = repo.observeAll().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val _selection = MutableStateFlow<List<Long>>(emptyList())
    /** Selected ids in the order picked (oldest first); at most two. */
    val selection: StateFlow<List<Long>> = _selection
    val canCompare: StateFlow<Boolean> = _selection.map { it.size == 2 }.stateIn(viewModelScope, SharingStarted.Eagerly, false)

    fun toggleSelect(id: Long) = _selection.update { sel ->
        when {
            id in sel -> sel - id
            sel.size >= 2 -> sel.drop(1) + id
            else -> sel + id
        }
    }

    fun clearSelection() { _selection.value = emptyList() }

    fun delete(id: Long) {
        _selection.update { it - id }
        viewModelScope.launch { repo.delete(id) }
    }
}
