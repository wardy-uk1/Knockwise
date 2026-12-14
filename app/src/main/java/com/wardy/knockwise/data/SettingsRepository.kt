package com.wardy.knockwise.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class SettingsRepository(private val dataStore: DataStore<Preferences>) {
    private val modelKey = stringPreferencesKey("model_name")
    private val secondsKey = intPreferencesKey("max_seconds")

    val modelName: Flow<String> = dataStore.data.map { it[modelKey]?.takeIf(String::isNotBlank) ?: DEFAULT_MODEL }
    val maxSeconds: Flow<Int> = dataStore.data.map { (it[secondsKey] ?: DEFAULT_SECONDS).coerceIn(MIN_SECONDS, MAX_SECONDS) }

    suspend fun setModelName(name: String) {
        dataStore.edit { if (name.isBlank()) it.remove(modelKey) else it[modelKey] = name.trim() }
    }

    suspend fun setMaxSeconds(seconds: Int) {
        dataStore.edit { it[secondsKey] = seconds.coerceIn(MIN_SECONDS, MAX_SECONDS) }
    }

    companion object {
        const val DEFAULT_MODEL = "gemini-flash-latest"
        const val DEFAULT_SECONDS = 20
        const val MIN_SECONDS = 5
        const val MAX_SECONDS = 30
    }
}
