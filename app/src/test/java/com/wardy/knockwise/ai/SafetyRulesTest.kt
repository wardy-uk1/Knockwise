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
}
