package com.wardy.knockwise.ai

import com.wardy.knockwise.model.Diagnosis
import com.wardy.knockwise.model.RecordingContext

sealed class DiagnosisError(val kind: String) : Exception(kind) {
    data object NoApiKey : DiagnosisError("NoApiKey")
    data object BadApiKey : DiagnosisError("BadApiKey")
    data object Network : DiagnosisError("Network")
    data class Server(val code: Int) : DiagnosisError("Server:$code")
    data object Unreadable : DiagnosisError("Unreadable")
    data object ModelNotFound : DiagnosisError("ModelNotFound")
    data object RateLimited : DiagnosisError("RateLimited")
    /** The recording couldn't be turned into the WAV or picture this AI needs. */
    data object ClipUnreadable : DiagnosisError("ClipUnreadable")
    /** Reached the AI but it didn't answer in time. */
    data object Timeout : DiagnosisError("Timeout")

    companion object {
        /** Rebuilds an error from its stored [kind]; unknown values become [Unreadable]. */
        /** The AI that failed, stored as "<kind>@<PROVIDER>". */
        fun providerFromKind(kind: String?): AiProvider? = when {
            kind == null -> null
            '@' !in kind -> AiProvider.GEMINI // every failure saved before v1.3 was Gemini
            else -> AiProvider.parse(kind.substringAfter('@'))
        }

        fun fromKind(stored: String?): DiagnosisError = stored?.substringBefore('@').let { kind -> when {
            kind == "NoApiKey" -> NoApiKey
            kind == "BadApiKey" -> BadApiKey
            kind == "Network" -> Network
            kind == "ModelNotFound" -> ModelNotFound
            kind == "RateLimited" -> RateLimited
            kind == "ClipUnreadable" -> ClipUnreadable
            kind == "Timeout" -> Timeout
            kind?.startsWith("Server:") == true -> Server(kind.substringAfter(':').toIntOrNull() ?: 0)
            else -> Unreadable
        } }
    }
}

/** A tiny text-only request that checks the key, model and connection. */
interface ConnectionCheck {
    suspend fun check(): Result<Unit>
}

interface DiagnosisService {
    suspend fun diagnose(audio: ByteArray, mimeType: String, ctx: RecordingContext): Result<Diagnosis>
}
