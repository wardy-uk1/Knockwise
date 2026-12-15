package com.wardy.knockwise.report

import com.wardy.knockwise.data.RecordingItem
import com.wardy.knockwise.data.db.FixStatus
import com.wardy.knockwise.data.db.Status
import com.wardy.knockwise.model.Cause
import com.wardy.knockwise.model.Diagnosis
import com.wardy.knockwise.model.RecordingContext
import com.wardy.knockwise.model.Severity
import com.wardy.knockwise.model.Where
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ReportTextTest {
    private val d = Diagnosis("Fast tick from the top end", Severity.AMBER,
        listOf(Cause("Injector seal leak", 0.62f, "tick per firing"), Cause("Lifter tick", 0.27f, "half speed")),
        listOf("Look for carbon round injectors", "Check oil level"))

    private fun item(diagnosis: Diagnosis? = d, status: Status = Status.DONE, checked: Set<Int> = emptySet()) =
        RecordingItem(1, 1_765_000_000_000, 12_000, File("x.aac"), RecordingContext(where = Where.ENGINE_BAY),
            status, diagnosis, null, checked, FixStatus.FIXED, null)

    @Test fun text_done_includesSeverityCausesChecks() {
        val t = ReportText.build(item())
        assertTrue(t.contains("Knockwise report"))
        assertTrue(t.contains("Get it checked soon"))
        assertTrue(t.contains("1. Injector seal leak — 62%"))
        assertTrue(t.contains("2. Lifter tick — 27%"))
        assertTrue(t.contains("Fast tick from the top end"))
        assertTrue(t.contains("Status: Fixed"))
        assertTrue(t.contains("Location: engine bay"))
    }

    @Test fun text_checkedMarks() {
        val t = ReportText.build(item(checked = setOf(1)))
        assertTrue(t.contains("[ ] Look for carbon round injectors"))
        assertTrue(t.contains("[x] Check oil level"))
    }

    @Test fun text_pending_saysNotAnalysed() =
        assertTrue(ReportText.build(item(diagnosis = null, status = Status.PENDING)).contains("Not analysed yet"))

    @Test fun text_includesDisclaimer() =
        assertTrue(ReportText.build(item()).contains("A guide, not a mechanic's diagnosis."))

    @Test fun reportText_showsProviderAndAgreement() {
        val merged = d.copy(provider = "Asked 3 AIs",
            causes = listOf(d.causes[0].copy(agreedBy = listOf("Gemini", "ChatGPT"))),
            notes = listOf("Mistral failed: no connection"))
        val t = ReportText.build(item(diagnosis = merged))
        assertTrue(t.contains("Asked 3 AIs"))
        assertTrue(t.contains("agreed by Gemini, ChatGPT"))
        assertTrue(t.contains("Mistral failed: no connection"))
    }

    @Test fun reportText_singleProvider() =
        assertTrue(ReportText.build(item(diagnosis = d.copy(provider = "Gemini"))).contains("Analysed by Gemini"))

    @Test fun reportText_whatEachAiSaid() {
        val merged = d.copy(provider = "Asked 2 AIs", opinions = listOf(
            com.wardy.knockwise.model.Opinion("Gemini", Severity.AMBER, "Ticking from the top end", listOf("Injector seal leak")),
            com.wardy.knockwise.model.Opinion("ChatGPT", Severity.GREEN, "Light tick", listOf("Lifter tick"))))
        val t = ReportText.build(item(diagnosis = merged))
        assertTrue(t.contains("What each AI said"))
        assertTrue(t.contains("Gemini (Get it checked soon): Ticking from the top end"))
        assertTrue(t.contains("  1. Lifter tick"))
    }
}
