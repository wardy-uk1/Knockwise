package com.wardy.knockwise.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.wardy.knockwise.data.ApiKeyStore
import com.wardy.knockwise.data.SettingsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SettingsUiState(val hasKey: Boolean = false, val modelName: String = "", val maxSeconds: Int = 20)

class SettingsViewModel(private val keys: ApiKeyStore, private val settings: SettingsRepository) : ViewModel() {
    private val hasKey = MutableStateFlow(false)

    val state: StateFlow<SettingsUiState> = combine(hasKey, settings.modelName, settings.maxSeconds) { k, m, s ->
        SettingsUiState(k, m, s)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, SettingsUiState())

    /** True once the initial key check has finished (lets tests wait for it). */
    val loaded = MutableStateFlow(false)

    init { viewModelScope.launch { hasKey.value = keys.get() != null; loaded.value = true } }

    suspend fun saveKey(key: String) {
        keys.set(key)
        hasKey.value = keys.get() != null
    }

    /** Message shown after a save ("Key saved", or why it failed). */
    val message = MutableStateFlow<String?>(null)

    fun onSaveKey(key: String) {
        viewModelScope.launch {
            message.value = try {
                saveKey(key)
                if (key.isBlank()) "Key cleared" else "Key saved"
            } catch (e: Exception) {
                "Couldn't save the key on this phone"
            }
        }
    }

    fun onSaveModel(name: String) { viewModelScope.launch { saveModel(name); message.value = "Model saved" } }
    fun onSetMaxSeconds(seconds: Int) { viewModelScope.launch { setMaxSeconds(seconds) } }

    suspend fun saveModel(name: String) = settings.setModelName(name)
    suspend fun setMaxSeconds(seconds: Int) = settings.setMaxSeconds(seconds)
}
