package com.wardy.knockwise

import android.app.Application
import android.content.Context
import androidx.datastore.preferences.preferencesDataStore
import com.wardy.knockwise.ai.GeminiDiagnosisService
import com.wardy.knockwise.audio.AudioPlayer
import com.wardy.knockwise.audio.AudioRecorder
import com.wardy.knockwise.data.ApiKeyStore
import com.wardy.knockwise.data.RecordingRepository
import com.wardy.knockwise.data.SettingsRepository
import com.wardy.knockwise.data.db.AppDatabase
import com.wardy.knockwise.ui.DraftHolder
import kotlinx.coroutines.flow.first

private val Context.settingsStore by preferencesDataStore("settings")

/** Simple manual dependency container; one per process. */
class AppContainer(context: Context) {
    val apiKeyStore = ApiKeyStore(context.settingsStore)
    val settings = SettingsRepository(context.settingsStore)
    private val service = GeminiDiagnosisService(
        apiKey = { apiKeyStore.get() },
        modelName = { settings.modelName.first() },
    )
    val recordings = RecordingRepository(AppDatabase.create(context).recordingDao(), service, context.filesDir)
    val recorder = AudioRecorder(context)
    val player = AudioPlayer()
    val draft = DraftHolder(java.io.File(context.filesDir, "draft.json"))
    val cacheDir = context.cacheDir
}

class KnockwiseApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        com.wardy.knockwise.data.TempCleaner.clean(cacheDir)
        com.wardy.knockwise.report.ShareReport.clearOld(cacheDir)
    }
}
