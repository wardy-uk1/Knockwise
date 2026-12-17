package com.wardy.knockwise.data

import com.wardy.knockwise.ai.DiagnosisError
import com.wardy.knockwise.ai.AiProvider
import com.wardy.knockwise.ai.DiagnosisService
import com.wardy.knockwise.ai.ProviderFailure
import com.wardy.knockwise.data.db.FixStatus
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
import kotlinx.serialization.builtins.SetSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import java.io.File

/** A re-recording only answers "did the noise go away?" if it was made after the fault was marked fixed. */
fun followUpPending(childCreatedAt: Long, parentStatus: FixStatus, parentFixedAt: Long?): Boolean =
    parentStatus == FixStatus.FIXED && parentFixedAt != null && childCreatedAt > parentFixedAt

data class RecordingItem(
    val id: Long,
    val createdAt: Long,
    val durationMs: Long,
    val audioFile: File,
    val ctx: RecordingContext,
    val status: Status,
    val diagnosis: Diagnosis?,
    val error: DiagnosisError?,
    val checked: Set<Int> = emptySet(),
    val fixStatus: FixStatus = FixStatus.OPEN,
    val parentId: Long? = null,
    val fixedAt: Long? = null,
    val errorProvider: AiProvider? = null,
    val errorNotes: List<String> = emptyList(),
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

    suspend fun saveClip(tempFile: File, durationMs: Long, ctx: RecordingContext, parentId: Long? = null): Long = withContext(Dispatchers.IO + NonCancellable) {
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
                parentId = parentId,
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
                dao.update(entity.copy(status = Status.DONE, diagnosisJson = json.encodeToString(Diagnosis.serializer(), d), errorKind = null, errorDetail = null))
            },
            onFailure = { e ->
                val kind = when (e) {
                    is ProviderFailure -> e.error.kind + "@" + e.provider.name
                    is DiagnosisError -> e.kind
                    else -> DiagnosisError.Unreadable.kind
                }
                val detail = (e as? ProviderFailure)?.notes?.takeIf { it.isNotEmpty() }?.joinToString("\n")
                dao.update(entity.copy(status = Status.FAILED, errorKind = kind, errorDetail = detail))
            },
        )
        return result.recoverCatching { throw ((it as? ProviderFailure)?.error ?: it as? DiagnosisError ?: DiagnosisError.Unreadable) }
    }

    suspend fun setChecked(id: Long, index: Int, checked: Boolean) {
        val e = dao.get(id) ?: return
        val set = decodeChecked(e.checkedJson).let { if (checked) it + index else it - index }
        dao.update(e.copy(checkedJson = json.encodeToString(SetSerializer(Int.serializer()), set)))
    }

    suspend fun markFixed(id: Long) {
        val e = dao.get(id) ?: return
        if (e.fixStatus == FixStatus.OPEN) dao.update(e.copy(fixStatus = FixStatus.FIXED, fixedAt = clock()))
    }

    suspend fun undoFixed(id: Long) {
        val e = dao.get(id) ?: return
        if (e.fixStatus == FixStatus.FIXED) dao.update(e.copy(fixStatus = FixStatus.OPEN, fixedAt = null))
    }

    /** True if this recording re-records a fault marked fixed, and was made after it was marked fixed. */
    suspend fun isFollowUpPending(childId: Long): Boolean {
        val child = dao.get(childId) ?: return false
        val parent = child.parentId?.let { dao.get(it) } ?: return false
        return followUpPending(child.createdAt, parent.fixStatus, parent.fixedAt)
    }

    /** Answer to "Did the noise go away?" on a re-recording of a fault marked fixed. */
    suspend fun resolveFollowUp(childId: Long, gone: Boolean) {
        val child = dao.get(childId) ?: return
        val parent = child.parentId?.let { dao.get(it) } ?: return
        if (!followUpPending(child.createdAt, parent.fixStatus, parent.fixedAt)) return
        if (gone) {
            dao.update(parent.copy(fixStatus = FixStatus.CONFIRMED))
            dao.update(child.copy(fixStatus = FixStatus.CONFIRMED))
        } else {
            dao.update(parent.copy(fixStatus = FixStatus.OPEN))
        }
    }


    private fun decodeChecked(s: String?): Set<Int> =
        s?.let { runCatching { json.decodeFromString(SetSerializer(Int.serializer()), it) }.getOrNull() } ?: emptySet()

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
        checked = decodeChecked(e.checkedJson),
        fixStatus = e.fixStatus,
        parentId = e.parentId,
        fixedAt = e.fixedAt,
        errorProvider = if (e.status == Status.FAILED) DiagnosisError.providerFromKind(e.errorKind) else null,
        errorNotes = if (e.status == Status.FAILED) e.errorDetail?.split("\n")?.filter { it.isNotBlank() }.orEmpty() else emptyList(),
    )

    companion object { const val MIME_TYPE = "audio/aac" }
}
