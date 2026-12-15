package com.wardy.knockwise.ui

import com.wardy.knockwise.model.RecordingContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File

/**
 * Carries the guided-question answers (and the recording being re-recorded) from Questions to Record.
 * When given a file, it survives Android closing the app.
 */
class DraftHolder(private val file: File? = null) {
    @Serializable
    private data class Saved(val context: RecordingContext = RecordingContext(), val parentId: Long? = null)

    private val json = Json { ignoreUnknownKeys = true }
    private var saved: Saved = file?.let { f -> runCatching { json.decodeFromString(Saved.serializer(), f.readText()) }.getOrNull() } ?: Saved()

    var context: RecordingContext
        get() = saved.context
        set(value) { saved = saved.copy(context = value); persist() }

    var parentId: Long?
        get() = saved.parentId
        set(value) { saved = saved.copy(parentId = value); persist() }

    private fun persist() {
        file?.let { runCatching { it.writeText(json.encodeToString(Saved.serializer(), saved)) } }
    }
}
