package com.wardy.knockwise.model

import kotlinx.serialization.Serializable

@Serializable
enum class Severity(val label: String) {
    GREEN("Monitor it"),
    AMBER("Get it checked soon"),
    RED("Stop driving"),
}

@Serializable
data class Cause(
    val name: String,
    val confidence: Float,
    val reason: String,
    val faultType: com.wardy.knockwise.fault.FaultType? = null,
    /** AIs that named this cause (only set when several AIs were asked). */
    val agreedBy: List<String> = emptyList(),
)

/** One AI's own view, kept alongside a merged result. */
@Serializable
data class Opinion(val provider: String, val severity: Severity, val summary: String, val topCauses: List<String>)

@Serializable
data class Diagnosis(
    val summary: String,
    val severity: Severity,
    val causes: List<Cause>,
    val nextChecks: List<String>,
    /** Which AI produced this, e.g. "Gemini"; null for results saved before v1.3. */
    val provider: String? = null,
    val opinions: List<Opinion> = emptyList(),
    val notes: List<String> = emptyList(),
)
