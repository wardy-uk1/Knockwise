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

    companion object {
        /** Rebuilds an error from its stored [kind]; unknown values become [Unreadable]. */
        fun fromKind(kind: String?): DiagnosisError = when {
            kind == "NoApiKey" -> NoApiKey
            kind == "BadApiKey" -> BadApiKey
            kind == "Network" -> Network
            kind == "ModelNotFound" -> ModelNotFound
            kind == "RateLimited" -> RateLimited
            kind?.startsWith("Server:") == true -> Server(kind.substringAfter(':').toIntOrNull() ?: 0)
            else -> Unreadable
        }
    }
}

interface DiagnosisService {
    suspend fun diagnose(audio: ByteArray, mimeType: String, ctx: RecordingContext): Result<Diagnosis>
}
