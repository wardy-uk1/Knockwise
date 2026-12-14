package com.wardy.knockwise.ai

import com.wardy.knockwise.model.Severity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DiagnosisParserTest {
    private fun json(severity: String = "AMBER", causes: String = """[{"name":"Lifter tick","confidence":0.4,"reason":"fast tick"},{"name":"Injector","confidence":0.7,"reason":"ticks with rpm"}]""") =
        """{"summary":"A ticking noise","severity":"$severity","causes":$causes,"nextChecks":["Check oil level","Use a stethoscope"]}"""

    @Test fun parse_valid() {
        val d = DiagnosisParser.parse(json()).getOrThrow()
        assertEquals("A ticking noise", d.summary)
        assertEquals(Severity.AMBER, d.severity)
        assertEquals(2, d.causes.size)
        assertEquals(listOf("Check oil level", "Use a stethoscope"), d.nextChecks)
    }

    @Test fun parse_sortsCausesByConfidenceDesc() =
        assertEquals("Injector", DiagnosisParser.parse(json()).getOrThrow().causes.first().name)

    @Test fun parse_clampsConfidence() {
        val d = DiagnosisParser.parse(json(causes = """[{"name":"A","confidence":1.4,"reason":"r"},{"name":"B","confidence":-0.2,"reason":"r"}]""")).getOrThrow()
        assertEquals(1.0f, d.causes[0].confidence)
        assertEquals(0.0f, d.causes[1].confidence)
    }

    @Test fun parse_unknownSeverity_defaultsAmber() =
        assertEquals(Severity.AMBER, DiagnosisParser.parse(json(severity = "PURPLE")).getOrThrow().severity)

    @Test fun parse_lowercaseSeverity_accepted() =
        assertEquals(Severity.RED, DiagnosisParser.parse(json(severity = "red")).getOrThrow().severity)

    @Test fun parse_malformed_isFailure() = assertTrue(DiagnosisParser.parse("{\"summary\":").isFailure)

    @Test fun parse_noCauses_isFailure() = assertTrue(DiagnosisParser.parse(json(causes = "[]")).isFailure)

    @Test fun parse_ignoresUnknownFields() =
        assertTrue(DiagnosisParser.parse(json().dropLast(1) + ""","extra":42}""").isSuccess)

    @Test fun parse_stripsCodeFences() =
        assertTrue(DiagnosisParser.parse("```json\n${json()}\n```").isSuccess)

    @Test fun parse_appliesSafetyFloor() {
        val d = DiagnosisParser.parse(json(severity = "GREEN", causes = """[{"name":"Brake pad wear","confidence":0.8,"reason":"squeal"}]""")).getOrThrow()
        assertEquals(Severity.AMBER, d.severity)
    }

    @Test fun parse_percentConfidence_scaledDown() {
        val d = DiagnosisParser.parse(json(causes = """[{"name":"A","confidence":85,"reason":"r"},{"name":"B","confidence":0.3,"reason":"r"}]""")).getOrThrow()
        assertEquals(0.85f, d.causes[0].confidence, 0.001f)
    }
}
