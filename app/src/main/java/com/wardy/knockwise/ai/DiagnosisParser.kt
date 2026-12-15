package com.wardy.knockwise.ai

import com.wardy.knockwise.fault.FaultType
import com.wardy.knockwise.model.Cause
import com.wardy.knockwise.model.Diagnosis
import com.wardy.knockwise.model.Severity
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

object DiagnosisParser {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    @Serializable
    private data class RawCause(val name: String = "", val confidence: Float = 0f, val reason: String = "", val faultType: String? = null)

    @Serializable
    private data class RawDiagnosis(
        val summary: String = "",
        val severity: String = "",
        val causes: List<RawCause> = emptyList(),
        val nextChecks: List<String> = emptyList(),
    )

    /** Models sometimes answer 85 instead of 0.85; never let that show as 100%. */
    private fun normaliseConfidence(c: Float): Float = (if (c > 1.5f) c / 100f else c).coerceIn(0f, 1f)

    fun parse(text: String): Result<Diagnosis> = runCatching {
        val cleaned = text.trim().removePrefix("```json").removePrefix("```").removeSuffix("```").trim()
        val raw = json.decodeFromString<RawDiagnosis>(cleaned)
        val causes = raw.causes
            .filter { it.name.isNotBlank() }
            .map { Cause(it.name.trim(), normaliseConfidence(it.confidence), it.reason.trim(), FaultType.parse(it.faultType)) }
            .sortedByDescending { it.confidence }
        require(causes.isNotEmpty()) { "No causes in result" }
        val severity = Severity.entries.firstOrNull { it.name.equals(raw.severity.trim(), ignoreCase = true) }
            ?: Severity.AMBER
        SafetyRules.applyFloor(
            Diagnosis(raw.summary.trim(), severity, causes, raw.nextChecks.map { it.trim() }.filter { it.isNotEmpty() })
        )
    }
}
