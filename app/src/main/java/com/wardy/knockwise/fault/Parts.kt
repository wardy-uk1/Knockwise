package com.wardy.knockwise.fault

import com.wardy.knockwise.fault.Palette.FAULT
import com.wardy.knockwise.fault.Palette.PART
import com.wardy.knockwise.fault.Palette.STRUCT
import com.wardy.knockwise.fault.Palette.WAVE
import com.wardy.knockwise.fault.Palette.alpha
import kotlin.math.PI
import kotlin.math.acos
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/** Reusable drawing pieces for the fault animations (all in 100×100 virtual units). */
internal object Parts {
    fun rad(deg: Float) = deg * PI.toFloat() / 180f
    fun cosd(deg: Float) = cos(rad(deg))
    fun sind(deg: Float) = sin(rad(deg))
    /** 0..1 → 0..1..0 smooth pulse. */
    fun pulse(t: Float) = (1f - cos(2f * PI.toFloat() * t)) / 2f
    /** Short spike near phase [at] (0..1), width [w]. */
    fun spike(t: Float, at: Float, w: Float = 0.08f): Float {
        var d = kotlin.math.abs(t - at); if (d > 0.5f) d = 1f - d
        return (1f - d / w).coerceIn(0f, 1f)
    }
    fun frac(x: Float) = x - kotlin.math.floor(x)

    /** A belt pulley: rim, hub and spokes turned by [angle]. */
    fun pulley(s: Sketch, cx: Float, cy: Float, r: Float, angle: Float, color: Int = PART, ribbed: Boolean = true) {
        s.circle(cx, cy, r, Palette.PANEL)
        s.circle(cx, cy, r, color, 2f)
        if (ribbed) s.circle(cx, cy, r - 2.2f, alpha(color, 0.5f), 0.8f)
        s.circle(cx, cy, r * 0.28f, color, 1.5f)
        for (i in 0 until 3) {
            val a = angle + i * 120f
            s.line(cx + cosd(a) * r * 0.28f, cy + sind(a) * r * 0.28f, cx + cosd(a) * (r - 3f), cy + sind(a) * (r - 3f), color, 1.6f)
        }
        s.circle(cx, cy, 1.2f, color)
    }

    /** Ring of bearing balls; [missing] index drawn red as the worn ball. */
    fun bearing(s: Sketch, cx: Float, cy: Float, r: Float, angle: Float, n: Int = 8, missing: Int = -1) {
        s.circle(cx, cy, r + 1.6f, STRUCT, 0.8f)
        s.circle(cx, cy, r - 1.6f, STRUCT, 0.8f)
        for (i in 0 until n) {
            val a = angle + i * 360f / n
            val c = if (i == missing) FAULT else WAVE
            s.circle(cx + cosd(a) * r, cy + sind(a) * r, 1.1f, c)
        }
    }

    data class Wheel(val x: Float, val y: Float, val r: Float)

    /** Closed belt around pulleys listed clockwise. */
    fun belt(s: Sketch, wheels: List<Wheel>, color: Int = STRUCT, width: Float = 2.2f, highlight: Int = -1) {
        for (i in wheels.indices) {
            val a = wheels[i]; val b = wheels[(i + 1) % wheels.size]
            val dx = b.x - a.x; val dy = b.y - a.y
            val d = hypot(dx, dy)
            val th = atan2(dy, dx)
            val al = acos(((a.r - b.r) / d).coerceIn(-1f, 1f))
            val ang = th - al
            val c = if (i == highlight) FAULT else color
            s.line(a.x + cos(ang) * a.r, a.y + sin(ang) * a.r, b.x + cos(ang) * b.r, b.y + sin(ang) * b.r, c, width)
        }
    }

    /** Expanding sound arcs from (x, y) towards [dirDeg]; [strength] 0..1 controls brightness. */
    fun waves(s: Sketch, x: Float, y: Float, dirDeg: Float, t: Float, strength: Float = 1f, count: Int = 3, spread: Float = 70f, color: Int = WAVE) {
        for (i in 0 until count) {
            val p = frac(t * 2f + i.toFloat() / count)
            val r = 4f + p * 14f
            s.arc(x, y, r, dirDeg - spread / 2, spread, alpha(color, (1f - p) * strength), 1.4f)
        }
    }

    /** Red pulsing glow marking the faulty spot. */
    fun faultGlow(s: Sketch, x: Float, y: Float, r: Float, t: Float) {
        s.circle(x, y, r * (1f + 0.35f * pulse(t * 2f)), alpha(FAULT, 0.25f + 0.25f * pulse(t * 2f)))
        s.circle(x, y, r, FAULT, 1.5f)
    }

    /** Gear with [teeth] teeth turned by [angle]. */
    fun gear(s: Sketch, cx: Float, cy: Float, r: Float, teeth: Int, angle: Float, color: Int = PART) {
        val pts = FloatArray(teeth * 4 * 2)
        for (i in 0 until teeth) {
            val base = angle + i * 360f / teeth
            val step = 360f / teeth / 4
            val radii = floatArrayOf(r - 2f, r + 1.5f, r + 1.5f, r - 2f)
            for (k in 0 until 4) {
                val a = base + k * step
                pts[(i * 4 + k) * 2] = cx + cosd(a) * radii[k]
                pts[(i * 4 + k) * 2 + 1] = cy + sind(a) * radii[k]
            }
        }
        s.poly(pts, Palette.PANEL)
        s.poly(pts, color, 1.4f)
        s.circle(cx, cy, r * 0.3f, color, 1.4f)
        s.line(cx, cy, cx + cosd(angle) * r * 0.6f, cy + sind(angle) * r * 0.6f, color, 1.2f)
    }

    /** Zig-zag spring between two points. */
    fun spring(s: Sketch, x1: Float, y1: Float, x2: Float, y2: Float, coils: Int, width: Float, color: Int) {
        val n = coils * 2
        val dx = (x2 - x1); val dy = (y2 - y1)
        val len = hypot(dx, dy); val nx = -dy / len; val ny = dx / len
        val pts = FloatArray((n + 2) * 2)
        pts[0] = x1; pts[1] = y1
        for (i in 1..n) {
            val f = i.toFloat() / (n + 1)
            val side = if (i % 2 == 0) -1 else 1
            pts[i * 2] = x1 + dx * f + nx * width * side
            pts[i * 2 + 1] = y1 + dy * f + ny * width * side
        }
        pts[(n + 1) * 2] = x2; pts[(n + 1) * 2 + 1] = y2
        s.poly(pts, color, 1.3f, closed = false)
    }

    /** Puff of gas drifting from (x, y) in direction [dirDeg]. */
    fun puffs(s: Sketch, x: Float, y: Float, dirDeg: Float, t: Float, color: Int, count: Int = 3, dist: Float = 16f) {
        for (i in 0 until count) {
            val p = frac(t * 1.5f + i.toFloat() / count)
            val d = p * dist
            s.circle(x + cosd(dirDeg) * d, y + sind(dirDeg) * d, 1.5f + p * 4f, alpha(color, 0.75f * (1f - p)))
        }
    }

    /** Short spark streaks flying from (x, y). */
    fun sparks(s: Sketch, x: Float, y: Float, dirDeg: Float, t: Float, count: Int = 5) {
        for (i in 0 until count) {
            val p = frac(t * 3f + i * 0.37f)
            val a = dirDeg - 35f + 70f * frac(i * 0.61f)
            val d = 3f + p * 14f
            val c = if (i % 2 == 0) PART else FAULT
            s.line(x + cosd(a) * d, y + sind(a) * d, x + cosd(a) * (d + 3f), y + sind(a) * (d + 3f), alpha(c, 1f - p), 1.2f)
        }
    }

    /** Car wheel seen from the side: tyre, rim and spokes. */
    fun wheel(s: Sketch, cx: Float, cy: Float, r: Float, angle: Float) {
        s.circle(cx, cy, r, 0xFF1C1F23.toInt())
        s.circle(cx, cy, r, STRUCT, 3f)
        s.circle(cx, cy, r * 0.62f, alpha(STRUCT, 0.6f), 1.2f)
        for (i in 0 until 5) {
            val a = angle + i * 72f
            s.line(cx + cosd(a) * r * 0.2f, cy + sind(a) * r * 0.2f, cx + cosd(a) * r * 0.6f, cy + sind(a) * r * 0.6f, alpha(STRUCT, 0.8f), 1.4f)
        }
    }

    /** Moving dashed road under a wheel to show road speed. */
    fun road(s: Sketch, y: Float, t: Float) {
        s.line(4f, y, 96f, y, Palette.DIM, 1.2f)
        for (i in 0 until 6) {
            val x = 96f - frac(t * 2f + i / 6f) * 92f
            s.line(x, y + 3f, (x - 7f).coerceAtLeast(4f), y + 3f, alpha(Palette.DIM, 0.8f), 1f)
        }
    }
}
