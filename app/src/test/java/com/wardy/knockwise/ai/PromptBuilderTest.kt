package com.wardy.knockwise.ai

import com.wardy.knockwise.model.ChangesWith
import com.wardy.knockwise.model.RecordingContext
import com.wardy.knockwise.model.When
import com.wardy.knockwise.model.Where
import org.junit.Assert.assertTrue
import org.junit.Test

class PromptBuilderTest {
    @Test
    fun build_includesContextLines() {
        val ctx = RecordingContext(Where.WHEEL_AREA, setOf(When.TURNING), ChangesWith.ROAD_SPEED, "worse at 50mph")
        val prompt = PromptBuilder.build(ctx)
        ctx.describe().forEach { assertTrue("missing: $it", prompt.contains(it)) }
    }

    @Test
    fun build_withNoAnswers_saysNoContext() {
        assertTrue(PromptBuilder.build(RecordingContext()).contains("No extra context given"))
    }

    @Test
    fun build_includesUncertaintyAndSafetyInstructions() {
        val prompt = PromptBuilder.build(RecordingContext())
        assertTrue(prompt.contains("If unsure, give low confidence"))
        assertTrue(prompt.contains("brake, steering, wheel bearing or oil pressure"))
    }

    @Test fun build_asksForFaultType() = assertTrue(PromptBuilder.build(RecordingContext()).contains("faultType"))
}
