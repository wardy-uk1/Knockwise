package com.wardy.knockwise.ui.record

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.wardy.knockwise.ai.DiagnosisError
import com.wardy.knockwise.audio.AudioRecorderApi
import com.wardy.knockwise.audio.RecordingRules
import com.wardy.knockwise.ai.AiProvider
import com.wardy.knockwise.data.RecordingRepository
import com.wardy.knockwise.data.SettingsRepository
import com.wardy.knockwise.ui.DraftHolder
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.io.File

sealed interface RecordUiState {
    data object Idle : RecordUiState
    data class Recording(val elapsedMs: Long, val level: Float, val maxSeconds: Int) : RecordUiState
    data object TooShort : RecordUiState
    data object Saving : RecordUiState
    data class NeedsKey(val id: Long, val provider: AiProvider = AiProvider.GEMINI) : RecordUiState
    data class Analysing(val id: Long) : RecordUiState
    data class Done(val id: Long) : RecordUiState
    data class Error(val id: Long, val error: DiagnosisError) : RecordUiState
    data class Failed(val message: String) : RecordUiState
    data object Interrupted : RecordUiState

    /** True once a recording attempt has finished one way or another. */
    val isSettled: Boolean get() = this is TooShort || this is NeedsKey || this is Done || this is Error || this is Failed || this is Interrupted
}

class RecordViewModel(
    private val recorder: AudioRecorderApi,
    private val repo: RecordingRepository,
    private val settings: SettingsRepository,
    /** Returns the AI that still needs a key, or null when a recording can be analysed. */
    private val missingKey: suspend () -> AiProvider?,
    private val draft: DraftHolder,
    private val tempDir: File,
) : ViewModel() {
    private val _state = MutableStateFlow<RecordUiState>(RecordUiState.Idle)
    val state: StateFlow<RecordUiState> = _state
    private var temp: File? = null
    private var ticker: Job? = null
    private var maxSeconds = SettingsRepository.DEFAULT_SECONDS
    /** True once settings have loaded, so the timer shows the right length from the start. */
    val ready = MutableStateFlow(false)

    init {
        viewModelScope.launch {
            maxSeconds = settings.maxSeconds.first()
            ready.value = true
        }
    }

    fun start() {
        if (_state.value is RecordUiState.Recording) return
        val file = File(tempDir, "recording-${System.nanoTime()}.aac")
        try {
            recorder.start(file)
        } catch (e: Exception) {
            file.delete()
            _state.value = RecordUiState.Failed("Couldn't start the microphone")
            return
        }
        temp = file
        val max = maxSeconds
        _state.value = RecordUiState.Recording(0, 0f, max)
        ticker = viewModelScope.launch {
            combine(recorder.elapsedMs, recorder.level) { e, l -> e to l }.collect { (elapsed, level) ->
                if (_state.value !is RecordUiState.Recording) return@collect
                _state.value = RecordUiState.Recording(elapsed, level, max)
                if (RecordingRules.shouldAutoStop(elapsed, max)) stop()
            }
        }
    }

    fun stop() {
        val file = temp ?: return
        if (_state.value !is RecordUiState.Recording) return
        temp = null
        ticker?.cancel()
        val duration = recorder.stop()
        if (RecordingRules.isTooShort(duration)) {
            file.delete()
            _state.value = RecordUiState.TooShort
            return
        }
        _state.value = RecordUiState.Saving
        viewModelScope.launch {
            val id = repo.saveClip(file, duration, draft.context, draft.parentId)
            draft.parentId = null
            val missing = missingKey()
            if (missing != null) {
                _state.value = RecordUiState.NeedsKey(id, missing)
                return@launch
            }
            analyse(id)
        }
    }

    /** Re-run analysis for a saved clip (after adding a key or a failure). */
    fun analyse(id: Long) {
        _state.value = RecordUiState.Analysing(id)
        viewModelScope.launch {
            _state.value = repo.analyse(id).fold(
                onSuccess = { RecordUiState.Done(id) },
                onFailure = { e ->
                    val err = e as? DiagnosisError ?: DiagnosisError.Unreadable
                    if (err is DiagnosisError.NoApiKey) RecordUiState.NeedsKey(id, missingKey() ?: AiProvider.GEMINI) else RecordUiState.Error(id, err)
                },
            )
        }
    }

    /** The app went to the background mid-recording: the mic is silenced, so throw the clip away. */
    fun onBackgrounded() {
        if (_state.value !is RecordUiState.Recording) return
        ticker?.cancel()
        recorder.cancel()
        temp?.delete()
        temp = null
        _state.value = RecordUiState.Interrupted
    }

    fun reset() { _state.value = RecordUiState.Idle }

    override fun onCleared() {
        if (_state.value is RecordUiState.Recording) {
            recorder.cancel()
            temp?.delete()
        }
    }
}
