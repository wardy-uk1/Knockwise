package com.wardy.knockwise.fault

import com.wardy.knockwise.fault.Palette.DIM
import com.wardy.knockwise.fault.Palette.FAULT
import com.wardy.knockwise.fault.Palette.PANEL
import com.wardy.knockwise.fault.Palette.STRUCT
import com.wardy.knockwise.fault.Palette.alpha
import com.wardy.knockwise.fault.Parts.pulse

/** Generic top-down car (front at the top) with the fault's area highlighted. Approximate by design. */
object LocationMap {
    fun draw(s: Sketch, area: CarArea, t: Float) {
        s.rect(0f, 0f, 100f, 100f, Palette.BG)
        // Body, windscreen and wheels.
        s.rect(26f, 4f, 48f, 92f, PANEL, corner = 14f)
        s.rect(26f, 4f, 48f, 92f, STRUCT, 1.5f, 14f)
        s.poly(floatArrayOf(31f, 46f, 69f, 46f, 66f, 54f, 34f, 54f), alpha(STRUCT, 0.3f))
        s.line(30f, 46f, 70f, 46f, DIM, 1f)
        for ((x, y) in listOf(21f to 16f, 73f to 16f, 21f to 74f, 73f to 74f)) s.rect(x, y, 6f, 14f, STRUCT, corner = 2f)
        // Front arrow.
        s.poly(floatArrayOf(50f, 0.5f, 46f, 4f, 54f, 4f), DIM)
        // Engine-bay parts in outline.
        s.rect(36f, 12f, 26f, 18f, DIM, 1f, 2f)   // engine
        s.rect(62f, 14f, 8f, 14f, DIM, 1f, 2f)    // belt end
        s.rect(28f, 14f, 8f, 14f, DIM, 1f, 2f)    // gearbox
        s.rect(64f, 32f, 6f, 6f, DIM, 1f, 1f)     // battery
        s.line(30f, 36f, 70f, 36f, DIM, 1f)       // steering rack
        s.line(46f, 30f, 46f, 92f, DIM, 1f)       // exhaust line

        val a = 0.45f + 0.45f * pulse(t)
        val hl = alpha(FAULT, a)
        when (area) {
            CarArea.BELT_SIDE -> s.rect(62f, 14f, 8f, 14f, hl, corner = 2f)
            CarArea.ENGINE_TOP -> s.rect(36f, 12f, 26f, 18f, hl, corner = 2f)
            CarArea.ENGINE_LOWER -> s.rect(36f, 22f, 26f, 8f, hl, corner = 2f)
            CarArea.EXHAUST_MANIFOLD -> s.rect(38f, 29f, 22f, 4f, hl, corner = 1f)
            CarArea.GEARBOX -> s.rect(28f, 14f, 8f, 14f, hl, corner = 2f)
            CarArea.BATTERY -> s.rect(64f, 32f, 6f, 6f, hl, corner = 1f)
            CarArea.STEERING -> s.rect(30f, 34.5f, 40f, 3f, hl, corner = 1f)
            CarArea.FRONT_WHEELS -> { s.rect(21f, 16f, 6f, 14f, hl, corner = 2f); s.rect(73f, 16f, 6f, 14f, hl, corner = 2f) }
            CarArea.SUSPENSION -> { s.circle(24f, 23f, 7f, hl); s.circle(76f, 23f, 7f, hl) }
            CarArea.UNDERBODY -> s.rect(44.5f, 32f, 3f, 60f, hl, corner = 1f)
        }
        // Outline ring around the highlighted spot's centre for visibility.
        if (area != CarArea.FRONT_WHEELS && area != CarArea.SUSPENSION) {
            val (cx, cy) = centre(area)
            s.circle(cx, cy, 9f + 4f * pulse(t), alpha(FAULT, 1f - a + 0.2f), 1.2f)
        }
    }

    private fun centre(area: CarArea): Pair<Float, Float> = when (area) {
        CarArea.BELT_SIDE -> 66f to 21f
        CarArea.ENGINE_TOP -> 49f to 21f
        CarArea.ENGINE_LOWER -> 49f to 26f
        CarArea.EXHAUST_MANIFOLD -> 49f to 31f
        CarArea.GEARBOX -> 32f to 21f
        CarArea.BATTERY -> 67f to 35f
        CarArea.STEERING -> 50f to 36f
        CarArea.FRONT_WHEELS -> 50f to 23f
        CarArea.SUSPENSION -> 50f to 23f
        CarArea.UNDERBODY -> 46f to 62f
    }
}
