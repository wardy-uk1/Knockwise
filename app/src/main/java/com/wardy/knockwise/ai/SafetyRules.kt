package com.wardy.knockwise.ai

import com.wardy.knockwise.model.Diagnosis
import com.wardy.knockwise.model.Severity

object SafetyRules {
    private val keywords = listOf(
        "brak", "caliper", "pad", "disc", "rotor",
        "steering", "track rod", "tie rod", "ball joint", "wishbone",
        "bearing", "hub", "cv joint", "driveshaft", "drive shaft",
        "oil pressure", "oil pump", "low oil", "oil starvation",
    )

    /** Brake, steering, bearing and oil-pressure causes are never reported as green. */
    fun applyFloor(d: Diagnosis): Diagnosis {
        if (d.severity != Severity.GREEN) return d
        val text = (d.causes.joinToString(" ") { "${it.name} ${it.reason}" } + " " + d.summary).lowercase()
        return if (keywords.any { it in text }) d.copy(severity = Severity.AMBER) else d
    }
}
