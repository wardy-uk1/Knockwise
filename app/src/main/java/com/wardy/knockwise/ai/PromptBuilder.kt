package com.wardy.knockwise.ai

import com.wardy.knockwise.model.RecordingContext

object PromptBuilder {
    fun build(ctx: RecordingContext): String {
        val lines = ctx.describe()
        val context = if (lines.isEmpty()) "No extra context given." else lines.joinToString("\n") { "- $it" }
        return """
You are an experienced vehicle mechanic diagnosing a car by ear.
Listen carefully to the attached audio clip, recorded on a phone near the noise.
Consider the rhythm (does it follow engine speed or road speed?), pitch, and character (knock, tick, squeal, whine, hum, grind, clunk, rattle, hiss, click).

What the owner told us:
$context

Return JSON only, matching the schema:
- summary: one or two plain sentences describing the noise you hear.
- causes: 1 to 5 likely causes, most likely first. Each has a short name, a confidence between 0 and 1, and a one-line reason linking what you hear to that cause.
- severity: GREEN (monitor it), AMBER (get it checked soon) or RED (stop driving).
- For each cause, faultType: the closest of ${com.wardy.knockwise.fault.FaultType.entries.joinToString(", ")}. Use OTHER only if none fit.
- nextChecks: 2 or 3 practical checks a DIY owner can do to confirm or rule out the top causes.

If unsure, give low confidence. Never sound more certain than the audio allows. If the clip has no clear mechanical noise, say so in the summary and use low confidence.
Anything that could involve brake, steering, wheel bearing or oil pressure problems must be AMBER or RED.
Use RED only for noises that suggest driving on could cause sudden failure or engine damage.
""".trim()
    }
}
