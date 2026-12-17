package com.wardy.knockwise.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.wardy.knockwise.ai.AiProvider
import com.wardy.knockwise.ai.DiagnosisError
import com.wardy.knockwise.ui.result.ErrorText
import com.wardy.knockwise.data.ApiKeyStore
import com.wardy.knockwise.data.SettingsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SettingsUiState(
    val defaultProvider: AiProvider = AiProvider.GEMINI,
    val askAll: Boolean = false,
    val keyed: Set<AiProvider> = emptySet(),
    val models: Map<AiProvider, String> = emptyMap(),
    val maxSeconds: Int = 20,
) {
    /** Whether the default AI has a key (kept for v1.x callers). */
    val hasKey: Boolean get() = defaultProvider in keyed
    val modelName: String get() = models[AiProvider.GEMINI].orEmpty()
}

class SettingsViewModel(
    private val keys: ApiKeyStore,
    private val settings: SettingsRepository,
    private val check: suspend (AiProvider) -> Result<Unit> = { Result.success(Unit) },
) : ViewModel() {
    /** Message shown after a save ("Key saved", or why it failed). */
    val message = MutableStateFlow<String?>(null)

    /** Which AI is being tested right now, if any. */
    val testing = MutableStateFlow<AiProvider?>(null)

    suspend fun testNow(p: AiProvider) {
        testing.value = p
        message.value = "Testing ${p.displayName}…"
        val r = check(p)
        message.value = r.fold(
            onSuccess = { "${p.displayName}: connected ✓" },
            onFailure = { e -> ErrorText.of(e as? DiagnosisError ?: DiagnosisError.Unreadable, p) },
        )
        testing.value = null
    }

    fun onTest(p: AiProvider) { viewModelScope.launch { testNow(p) } }

    private val keyed = MutableStateFlow<Set<AiProvider>>(emptySet())
    private val models = combine(AiProvider.entries.map { p -> settings.modelFor(p) }) { arr ->
        AiProvider.entries.zip(arr.toList()).toMap()
    }

    val state: StateFlow<SettingsUiState> = combine(
        settings.defaultProvider, settings.askAll, keyed, models, settings.maxSeconds,
    ) { p, all, k, m, s -> SettingsUiState(p, all, k, m, s) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, SettingsUiState())

    /** True once the initial key check has finished (lets tests wait for it). */
    val loaded = MutableStateFlow(false)


    init { viewModelScope.launch { refreshKeys(); loaded.value = true } }

    private suspend fun refreshKeys() { keyed.value = keys.configured().toSet() }

    suspend fun saveKey(provider: AiProvider, key: String) {
        // Drop invisible characters that sneak in when pasting.
        keys.set(provider, key.filter { it.code in 0x21..0x7E })
        refreshKeys()
    }

    suspend fun saveModel(provider: AiProvider, name: String) = settings.setModel(provider, name)
    suspend fun selectProviderNow(p: AiProvider) = settings.setDefaultProvider(p)
    suspend fun setAskAllNow(on: Boolean) = settings.setAskAll(on)

    // Gemini shorthands from v1.x.
    suspend fun saveKey(key: String) = saveKey(AiProvider.GEMINI, key)
    suspend fun saveModel(name: String) = saveModel(AiProvider.GEMINI, name)
    suspend fun setMaxSeconds(seconds: Int) = settings.setMaxSeconds(seconds)

    fun onSaveKey(provider: AiProvider, key: String) {
        viewModelScope.launch {
            message.value = try {
                saveKey(provider, key)
                if (key.isBlank()) "${provider.displayName} key cleared" else "${provider.displayName} key saved"
            } catch (e: Exception) {
                "Couldn't save the key on this phone"
            }
        }
    }

    fun onSaveKey(key: String) = onSaveKey(AiProvider.GEMINI, key)
    fun onSaveModel(provider: AiProvider, name: String) {
        viewModelScope.launch { saveModel(provider, name); message.value = "${provider.displayName} model saved" }
    }
    fun onSelectProvider(p: AiProvider) { viewModelScope.launch { selectProviderNow(p) } }
    fun onSetAskAll(on: Boolean) { viewModelScope.launch { setAskAllNow(on) } }
    fun onSetMaxSeconds(seconds: Int) { viewModelScope.launch { setMaxSeconds(seconds) } }
}
