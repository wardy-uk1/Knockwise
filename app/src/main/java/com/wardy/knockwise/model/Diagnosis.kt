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
)

@Serializable
data class Diagnosis(
    val summary: String,
    val severity: Severity,
    val causes: List<Cause>,
    val nextChecks: List<String>,
)
