package com.wardy.knockwise.ui.result

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.wardy.knockwise.ai.AiProvider
import com.wardy.knockwise.ai.DiagnosisError
import com.wardy.knockwise.data.RecordingItem
import com.wardy.knockwise.data.RecordingRepository
import com.wardy.knockwise.ui.DraftHolder
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import com.wardy.knockwise.data.followUpPending
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

object ErrorText {
    fun of(e: DiagnosisError, provider: AiProvider? = AiProvider.GEMINI): String {
        val name = provider?.displayName ?: "The AI service"
        return when (e) {
            DiagnosisError.NoApiKey -> "Add your $name API key first"
            DiagnosisError.BadApiKey -> "$name rejected the API key — check it in Settings"
            DiagnosisError.Network -> "No connection — your recording is saved. Try again when you're online"
            is DiagnosisError.Server -> "$name had a problem (error ${e.code}) — try again"
            DiagnosisError.Unreadable -> "Couldn't read the result — try again"
            DiagnosisError.ModelNotFound -> "$name doesn't recognise that model — check it in Settings"
            DiagnosisError.RateLimited -> "$name's free limit reached — wait a minute and try again"
            DiagnosisError.ClipUnreadable -> "Couldn't process this recording for $name"
            DiagnosisError.Timeout -> "$name took too long to answer — try again"
        }
    }
}

class ResultViewModel(
    private val id: Long,
    private val repo: RecordingRepository,
    private val draft: DraftHolder = DraftHolder(),
) : ViewModel() {
    val item: StateFlow<RecordingItem?> = repo.observe(id).stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** The recording this one re-records, if any and if it still exists. */
    @OptIn(ExperimentalCoroutinesApi::class)
    val parent: StateFlow<RecordingItem?> = repo.observe(id)
        .flatMapLatest { it?.parentId?.let(repo::observe) ?: flowOf(null) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val checkLock = Mutex()

    /** Whether to ask "Did the noise go away?" on this recording. */
    val showFollowUp: StateFlow<Boolean> = combine(item, parent) { me, p ->
        me != null && p != null && followUpPending(me.createdAt, p.fixStatus, p.fixedAt)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, false)

    suspend fun toggleCheckNow(index: Int) = checkLock.withLock {
        val current = repo.observe(id).first() ?: return@withLock
        repo.setChecked(id, index, index !in current.checked)
    }

    suspend fun prepareRecordAgainNow() {
        val current = repo.observe(id).first() ?: return
        draft.context = current.ctx
        draft.parentId = id
    }

    suspend fun resolveNow(gone: Boolean) = repo.resolveFollowUp(id, gone)

    fun toggleCheck(index: Int) { viewModelScope.launch { toggleCheckNow(index) } }
    fun markFixed() { viewModelScope.launch { repo.markFixed(id) } }
    fun undoFixed() { viewModelScope.launch { repo.undoFixed(id) } }
    fun resolve(gone: Boolean) { viewModelScope.launch { resolveNow(gone) } }
    fun recordAgain(then: () -> Unit) { viewModelScope.launch { prepareRecordAgainNow(); then() } }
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
