package com.wardy.knockwise.ui.result

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.wardy.knockwise.ai.DiagnosisError
import com.wardy.knockwise.data.RecordingItem
import com.wardy.knockwise.data.RecordingRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

object ErrorText {
    fun of(e: DiagnosisError): String = when (e) {
        DiagnosisError.NoApiKey -> "Add your Gemini API key first"
        DiagnosisError.BadApiKey -> "Gemini rejected the API key — check it in Settings"
        DiagnosisError.Network -> "No connection — your recording is saved. Try again when you're online"
        is DiagnosisError.Server -> "Gemini had a problem (error ${e.code}) — try again"
        DiagnosisError.ModelNotFound -> "Gemini doesn't recognise that model — check it in Settings"
        DiagnosisError.RateLimited -> "Gemini's free limit reached — wait a minute and try again"
        DiagnosisError.Unreadable -> "Couldn't read the result — try again"
    }
}

class ResultViewModel(private val id: Long, private val repo: RecordingRepository) : ViewModel() {
    val item: StateFlow<RecordingItem?> = repo.observe(id).stateIn(viewModelScope, SharingStarted.Eagerly, null)
    val busy = MutableStateFlow(false)
    val retryError = MutableStateFlow<DiagnosisError?>(null)

    suspend fun retry() {
        if (busy.value) return
        busy.value = true
        retryError.value = repo.analyse(id).exceptionOrNull() as? DiagnosisError
        busy.value = false
    }

    fun onRetry() { viewModelScope.launch { retry() } }

    fun delete(onDone: () -> Unit) { viewModelScope.launch { repo.delete(id); onDone() } }
}
