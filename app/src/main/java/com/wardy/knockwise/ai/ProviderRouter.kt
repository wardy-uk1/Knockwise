package com.wardy.knockwise.ai

import com.wardy.knockwise.model.Diagnosis
import com.wardy.knockwise.model.RecordingContext
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Sends a recording to the default AI, or — with "Ask all AIs" on and two or more keys — to every AI with a key,
 * in parallel, merging the answers. Failures carry the provider so the app can name it.
 */
class ProviderRouter(
    private val services: Map<AiProvider, DiagnosisService>,
    private val defaultProvider: suspend () -> AiProvider,
    private val askAll: suspend () -> Boolean,
    private val hasKey: suspend (AiProvider) -> Boolean,
    private val timeoutMs: Long = 190_000,
) : DiagnosisService {

    private suspend fun keyed() = services.keys.filter { hasKey(it) }

    /** The AI that needs a key before anything can be analysed, or null if ready. */
    suspend fun missingKey(): AiProvider? = if (ready()) null else defaultProvider()

    /** Sends a tiny test message to one AI: checks its key, model name and connection. */
    suspend fun check(p: AiProvider): Result<Unit> {
        val svc = services[p] as? ConnectionCheck ?: return Result.failure(DiagnosisError.NoApiKey)
        return try { svc.check() } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) { Result.failure(DiagnosisError.Unreadable) }
    }

    /** Can a recording be analysed right now? */
    suspend fun ready(): Boolean = if (askAll()) keyed().isNotEmpty() else hasKey(defaultProvider())

    override suspend fun diagnose(audio: ByteArray, mimeType: String, ctx: RecordingContext): Result<Diagnosis> {
        if (askAll()) {
            val ps = keyed()
            if (ps.size >= 2) return askMany(ps, audio, mimeType, ctx)
            if (ps.size == 1) return askOne(ps[0], audio, mimeType, ctx)
        }
        return askOne(defaultProvider(), audio, mimeType, ctx)
    }

    private suspend fun call(p: AiProvider, audio: ByteArray, mimeType: String, ctx: RecordingContext): Result<Diagnosis> {
        if (!hasKey(p)) return Result.failure(DiagnosisError.NoApiKey)
        val svc = services[p] ?: return Result.failure(DiagnosisError.NoApiKey)
        return try {
            withTimeoutOrNull(timeoutMs) { svc.diagnose(audio, mimeType, ctx) } ?: Result.failure(DiagnosisError.Timeout)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(DiagnosisError.Unreadable) // never let one AI's surprise crash the app
        }
    }

    private fun stamp(p: AiProvider, d: Diagnosis) = if (d.provider == null) d.copy(provider = p.displayName) else d

    private suspend fun askOne(p: AiProvider, audio: ByteArray, mimeType: String, ctx: RecordingContext): Result<Diagnosis> =
        call(p, audio, mimeType, ctx).fold(
            onSuccess = { Result.success(stamp(p, it)) },
            onFailure = { Result.failure(ProviderFailure(p, it as? DiagnosisError ?: DiagnosisError.Unreadable)) },
        )

    private suspend fun askMany(ps: List<AiProvider>, audio: ByteArray, mimeType: String, ctx: RecordingContext): Result<Diagnosis> {
        val outcomes = coroutineScope { ps.map { p -> async { p to call(p, audio, mimeType, ctx) } }.awaitAll() }
        val ok = outcomes.mapNotNull { (p, r) -> r.getOrNull()?.let { p to stamp(p, it) } }
        val failed = outcomes.mapNotNull { (p, r) -> r.exceptionOrNull()?.let { p to (it as? DiagnosisError ?: DiagnosisError.Unreadable) } }
        return when {
            ok.isEmpty() -> Result.failure(ProviderFailure(failed.first().first, failed.first().second,
                failed.map { (p, e) -> failureNote(p, e) }))
            ok.size == 1 -> Result.success(ok[0].second.let { d -> d.copy(notes = failed.map { (p, e) -> failureNote(p, e) } + d.notes) })
            else -> Result.success(DiagnosisMerger.merge(ok, failed))
        }
    }
}
