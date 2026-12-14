package com.wardy.knockwise.ai

import com.wardy.knockwise.model.Cause
import com.wardy.knockwise.model.Diagnosis
import com.wardy.knockwise.model.Severity
import org.junit.Assert.assertEquals
import org.junit.Test

class SafetyRulesTest {
    private fun dx(cause: String, severity: Severity) =
        Diagnosis("s", severity, listOf(Cause(cause, 0.6f, "r")), listOf("check"))

    @Test fun applyFloor_raisesGreenBrakeToAmber() =
        assertEquals(Severity.AMBER, SafetyRules.applyFloor(dx("Worn brake pads", Severity.GREEN)).severity)

    @Test fun applyFloor_keepsRed() =
        assertEquals(Severity.RED, SafetyRules.applyFloor(dx("Worn brake pads", Severity.RED)).severity)

    @Test fun applyFloor_caseInsensitive() =
        assertEquals(Severity.AMBER, SafetyRules.applyFloor(dx("WHEEL BEARING noise", Severity.GREEN)).severity)

    @Test fun applyFloor_leavesUnrelatedGreen() =
        assertEquals(Severity.GREEN, SafetyRules.applyFloor(dx("Loose heat shield", Severity.GREEN)).severity)

    @Test fun applyFloor_checksReasonsToo() {
        val d = Diagnosis("s", Severity.GREEN, listOf(Cause("Low oil", 0.5f, "can drop oil pressure")), emptyList())
        assertEquals(Severity.AMBER, SafetyRules.applyFloor(d).severity)
    }

    @Test fun applyFloor_catchesBrakingWording() =
        assertEquals(Severity.AMBER, SafetyRules.applyFloor(Diagnosis("s", Severity.GREEN, listOf(Cause("Sticking front caliper", 0.6f, "grinding when braking")), emptyList())).severity)

    @Test fun applyFloor_catchesCommonPartNames() {
        listOf("Worn front pads", "Scored discs", "Worn front bearing", "Track rod end", "Tie rod end", "Ball joint wear",
            "Steering rack knock", "Oil pump failing", "Low oil level", "CV joint clicking").forEach {
            assertEquals(it, Severity.AMBER, SafetyRules.applyFloor(dx(it, Severity.GREEN)).severity)
        }
    }

    @Test fun applyFloor_checksSummary() {
        val d = Diagnosis("Grinding from the brakes at low speed", Severity.GREEN, listOf(Cause("Debris", 0.5f, "stone")), emptyList())
        assertEquals(Severity.AMBER, SafetyRules.applyFloor(d).severity)
    }
}
