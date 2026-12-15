package com.wardy.knockwise.ai

import com.wardy.knockwise.model.RecordingContext

object PromptBuilder {
    const val CLAUDE_NOTE = "Looked at the sound's picture — couldn't listen."

    private val JSON_SHAPE = """
Reply with JSON only — no markdown, no extra text — in exactly this shape:
{"summary": "...", "severity": "GREEN|AMBER|RED", "causes": [{"name": "...", "confidence": 0.0, "reason": "...", "faultType": "..."}], "nextChecks": ["..."]}
""".trim()

    private val SPECTROGRAM = """
You cannot hear the recording. Instead you are given a spectrogram image of it: time runs left to right, frequency runs from 0 Hz at the bottom to 8 kHz at the top, and brighter means louder.
Read the noise's character from the picture: a steady horizontal line is a whine or hum, evenly spaced vertical streaks are a tick, knock or click (their spacing is the rhythm), a bright high band is a squeal, broad noise is hiss or rumble.
Because you cannot hear it, keep every confidence at 0.6 or below.
""".trim()

    fun build(ctx: RecordingContext, provider: AiProvider = AiProvider.GEMINI): String {
        val base = baseText(ctx, listens = provider.hears)
        return when (provider) {
            AiProvider.GEMINI -> base
            AiProvider.CLAUDE -> SPECTROGRAM + "\n\n" + base + "\n\n" + JSON_SHAPE
            else -> base + "\n\n" + JSON_SHAPE
        }
    }

    private fun baseText(ctx: RecordingContext, listens: Boolean): String {
        val lines = ctx.describe()
        val context = if (lines.isEmpty()) "No extra context given." else lines.joinToString("\n") { "- $it" }
        return """
You are an experienced vehicle mechanic diagnosing a car by ear.
${if (listens) "Listen carefully to the attached audio clip, recorded on a phone near the noise." else "The noise was recorded on a phone near the source."}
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
