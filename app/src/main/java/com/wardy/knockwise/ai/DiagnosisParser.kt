package com.wardy.knockwise.ai

import com.wardy.knockwise.model.Cause
import com.wardy.knockwise.model.Diagnosis
import com.wardy.knockwise.model.Severity
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

object DiagnosisParser {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    @Serializable
    private data class RawCause(val name: String = "", val confidence: Float = 0f, val reason: String = "")

    @Serializable
    private data class RawDiagnosis(
        val summary: String = "",
        val severity: String = "",
        val causes: List<RawCause> = emptyList(),
        val nextChecks: List<String> = emptyList(),
    )

    fun parse(text: String): Result<Diagnosis> = runCatching {
        val cleaned = text.trim().removePrefix("```json").removePrefix("```").removeSuffix("```").trim()
        val raw = json.decodeFromString<RawDiagnosis>(cleaned)
        val causes = raw.causes
            .filter { it.name.isNotBlank() }
            .map { Cause(it.name.trim(), it.confidence.coerceIn(0f, 1f), it.reason.trim()) }
            .sortedByDescending { it.confidence }
        require(causes.isNotEmpty()) { "No causes in result" }
        val severity = Severity.entries.firstOrNull { it.name.equals(raw.severity.trim(), ignoreCase = true) }
            ?: Severity.AMBER
        SafetyRules.applyFloor(
            Diagnosis(raw.summary.trim(), severity, causes, raw.nextChecks.map { it.trim() }.filter { it.isNotEmpty() })
        )
    }
}
