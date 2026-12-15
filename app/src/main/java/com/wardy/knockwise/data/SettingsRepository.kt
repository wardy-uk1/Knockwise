package com.wardy.knockwise.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import com.wardy.knockwise.ai.AiProvider
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class SettingsRepository(private val dataStore: DataStore<Preferences>) {
    private val modelKey = stringPreferencesKey("model_name")
    private val secondsKey = intPreferencesKey("max_seconds")

    private val providerKey = stringPreferencesKey("default_provider")
    private val askAllKey = booleanPreferencesKey("ask_all_ais")
    // Gemini keeps the v1 "model_name" key so existing overrides carry over.
    private fun modelKeyFor(p: AiProvider) = if (p == AiProvider.GEMINI) modelKey else stringPreferencesKey("model_${p.name.lowercase()}")

    val modelName: Flow<String> = modelFor(AiProvider.GEMINI)
    val defaultProvider: Flow<AiProvider> = dataStore.data.map { AiProvider.parse(it[providerKey]) ?: AiProvider.GEMINI }
    val askAll: Flow<Boolean> = dataStore.data.map { it[askAllKey] ?: false }

    fun modelFor(p: AiProvider): Flow<String> =
        dataStore.data.map { it[modelKeyFor(p)]?.takeIf(String::isNotBlank) ?: p.defaultModel }

    suspend fun setModel(p: AiProvider, name: String) {
        dataStore.edit { if (name.isBlank()) it.remove(modelKeyFor(p)) else it[modelKeyFor(p)] = name.trim() }
    }

    suspend fun setDefaultProvider(p: AiProvider) { dataStore.edit { it[providerKey] = p.name } }

    suspend fun setAskAll(on: Boolean) { dataStore.edit { it[askAllKey] = on } }
    val maxSeconds: Flow<Int> = dataStore.data.map { (it[secondsKey] ?: DEFAULT_SECONDS).coerceIn(MIN_SECONDS, MAX_SECONDS) }

    suspend fun setModelName(name: String) = setModel(AiProvider.GEMINI, name)

    suspend fun setMaxSeconds(seconds: Int) {
        dataStore.edit { it[secondsKey] = seconds.coerceIn(MIN_SECONDS, MAX_SECONDS) }
    }

    companion object {
        val DEFAULT_MODEL = AiProvider.GEMINI.defaultModel
        const val DEFAULT_SECONDS = 20
        const val MIN_SECONDS = 5
        const val MAX_SECONDS = 30
    }
}
