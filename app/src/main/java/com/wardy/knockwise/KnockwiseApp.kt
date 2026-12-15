package com.wardy.knockwise

import android.app.Application
import android.content.Context
import androidx.datastore.preferences.preferencesDataStore
import com.wardy.knockwise.ai.AiProvider
import com.wardy.knockwise.ai.ClaudeDiagnosisService
import com.wardy.knockwise.ai.GeminiDiagnosisService
import com.wardy.knockwise.ai.MistralDiagnosisService
import com.wardy.knockwise.ai.OpenAiDiagnosisService
import com.wardy.knockwise.ai.ProviderRouter
import com.wardy.knockwise.audio.AndroidClipConverter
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
    private val converter = AndroidClipConverter(context.cacheDir)
    private fun key(p: AiProvider): suspend () -> String? = { apiKeyStore.get(p) }
    private fun model(p: AiProvider): suspend () -> String = { settings.modelFor(p).first() }
    val router = ProviderRouter(
        services = mapOf(
            AiProvider.GEMINI to GeminiDiagnosisService(apiKey = key(AiProvider.GEMINI), modelName = model(AiProvider.GEMINI)),
            AiProvider.OPENAI to OpenAiDiagnosisService(apiKey = key(AiProvider.OPENAI), model = model(AiProvider.OPENAI), converter = converter),
            AiProvider.CLAUDE to ClaudeDiagnosisService(apiKey = key(AiProvider.CLAUDE), model = model(AiProvider.CLAUDE), converter = converter),
            AiProvider.MISTRAL to MistralDiagnosisService(apiKey = key(AiProvider.MISTRAL), model = model(AiProvider.MISTRAL), converter = converter),
        ),
        defaultProvider = { settings.defaultProvider.first() },
        askAll = { settings.askAll.first() },
        hasKey = { apiKeyStore.get(it) != null },
    )
    val recordings = RecordingRepository(AppDatabase.create(context).recordingDao(), router, context.filesDir)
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
