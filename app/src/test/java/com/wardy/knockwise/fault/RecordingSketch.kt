package com.wardy.knockwise.fault

import kotlin.math.cos
import kotlin.math.sin

/** Test Sketch that records operations (with transforms applied) for counting, bounds and fingerprints. */
class RecordingSketch : Sketch {
    val ops = mutableListOf<String>()
    val points = mutableListOf<Pair<Float, Float>>()
    private var m = floatArrayOf(1f, 0f, 0f, 0f, 1f, 0f) // a b c / d e f

    private fun tx(x: Float, y: Float): Pair<Float, Float> =
        (m[0] * x + m[1] * y + m[2]) to (m[3] * x + m[4] * y + m[5])

    private fun rec(name: String, vararg xy: Float) {
        val pts = xy.toList().chunked(2).map { tx(it[0], it[1]) }
        points += pts
        ops += name + pts.joinToString { "%.1f,%.1f".format(it.first, it.second) }
    }

    override fun line(x1: Float, y1: Float, x2: Float, y2: Float, color: Int, width: Float) = rec("L$color", x1, y1, x2, y2)
    override fun circle(cx: Float, cy: Float, r: Float, color: Int, stroke: Float) = rec("C$color r$r", cx, cy)
    override fun rect(x: Float, y: Float, w: Float, h: Float, color: Int, stroke: Float, corner: Float) = rec("R$color", x, y, x + w, y + h)
    override fun poly(points: FloatArray, color: Int, stroke: Float, closed: Boolean) = rec("P$color", *points)
    override fun arc(cx: Float, cy: Float, r: Float, startDeg: Float, sweepDeg: Float, color: Int, width: Float) =
        rec("A$color s$startDeg w$sweepDeg r$r", cx, cy)

    override fun withTransform(dx: Float, dy: Float, deg: Float, px: Float, py: Float, block: () -> Unit) {
        val saved = m.copyOf()
        // new = old * T(dx,dy) * T(px,py) * R(deg) * T(-px,-py)
        val rad = Math.toRadians(deg.toDouble())
        val c = cos(rad).toFloat(); val s = sin(rad).toFloat()
        val tx = dx + px - c * px + s * py
        val ty = dy + py - s * px - c * py
        val n = floatArrayOf(
            m[0] * c + m[1] * s, -m[0] * s + m[1] * c, m[0] * tx + m[1] * ty + m[2],
            m[3] * c + m[4] * s, -m[3] * s + m[4] * c, m[3] * tx + m[4] * ty + m[5],
        )
        m = n
        try { block() } finally { m = saved }
    }
}
