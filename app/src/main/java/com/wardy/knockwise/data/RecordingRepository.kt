package com.wardy.knockwise.data

import com.wardy.knockwise.ai.DiagnosisError
import com.wardy.knockwise.ai.DiagnosisService
import com.wardy.knockwise.data.db.RecordingDao
import com.wardy.knockwise.data.db.RecordingEntity
import com.wardy.knockwise.data.db.Status
import com.wardy.knockwise.model.Diagnosis
import com.wardy.knockwise.model.RecordingContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.io.File

data class RecordingItem(
    val id: Long,
    val createdAt: Long,
    val durationMs: Long,
    val audioFile: File,
    val ctx: RecordingContext,
    val status: Status,
    val diagnosis: Diagnosis?,
    val error: DiagnosisError?,
) {
    val title: String get() = diagnosis?.causes?.firstOrNull()?.name ?: "Unanalysed recording"
}

class RecordingRepository(
    private val dao: RecordingDao,
    private val service: DiagnosisService,
    private val filesDir: File,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val json = Json { ignoreUnknownKeys = true }
    private val clipsDir get() = File(filesDir, "clips").apply { mkdirs() }

    suspend fun saveClip(tempFile: File, durationMs: Long, ctx: RecordingContext): Long = withContext(Dispatchers.IO + NonCancellable) {
        val createdAt = clock()
        val dest = File(clipsDir, "clip-$createdAt-${System.nanoTime()}.aac")
        if (!tempFile.renameTo(dest)) {
            tempFile.copyTo(dest, overwrite = true)
            tempFile.delete()
        }
        dao.insert(
            RecordingEntity(
                createdAt = createdAt, audioPath = dest.absolutePath, durationMs = durationMs,
                contextJson = json.encodeToString(RecordingContext.serializer(), ctx), status = Status.PENDING,
            )
        )
    }

    suspend fun analyse(id: Long): Result<Diagnosis> {
        val entity = dao.get(id) ?: return Result.failure(DiagnosisError.Unreadable)
        val audio = withContext(Dispatchers.IO) { runCatching { File(entity.audioPath).readBytes() }.getOrNull() }
        val result = if (audio == null) Result.failure(DiagnosisError.Unreadable)
        else service.diagnose(audio, MIME_TYPE, decodeCtx(entity.contextJson))
        result.fold(
            onSuccess = { d ->
                dao.update(entity.copy(status = Status.DONE, diagnosisJson = json.encodeToString(Diagnosis.serializer(), d), errorKind = null))
            },
            onFailure = { e ->
                val kind = (e as? DiagnosisError)?.kind ?: DiagnosisError.Unreadable.kind
                dao.update(entity.copy(status = Status.FAILED, errorKind = kind))
            },
        )
        return result.recoverCatching { throw (it as? DiagnosisError ?: DiagnosisError.Unreadable) }
    }

    fun observeAll(): Flow<List<RecordingItem>> = dao.observeAll().map { list -> list.map(::toItem) }

    fun observe(id: Long): Flow<RecordingItem?> = dao.observe(id).map { it?.let(::toItem) }

    suspend fun delete(id: Long) {
        dao.get(id)?.let { withContext(Dispatchers.IO) { File(it.audioPath).delete() } }
        dao.delete(id)
    }

    private fun decodeCtx(s: String) =
        runCatching { json.decodeFromString(RecordingContext.serializer(), s) }.getOrDefault(RecordingContext())

    private fun toItem(e: RecordingEntity) = RecordingItem(
        id = e.id, createdAt = e.createdAt, durationMs = e.durationMs, audioFile = File(e.audioPath),
        ctx = decodeCtx(e.contextJson), status = e.status,
        diagnosis = e.diagnosisJson?.let { runCatching { json.decodeFromString(Diagnosis.serializer(), it) }.getOrNull() },
        error = if (e.status == Status.FAILED) DiagnosisError.fromKind(e.errorKind) else null,
    )

    companion object { const val MIME_TYPE = "audio/aac" }
}
