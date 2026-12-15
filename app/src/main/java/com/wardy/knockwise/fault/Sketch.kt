package com.wardy.knockwise.fault

/**
 * Minimal drawing surface for the fault animations, in a 100×100 virtual canvas.
 * Implemented by Compose in the app and by Java2D in tests (to export previews).
 * Colours are ARGB ints. A stroke of 0 means "filled".
 */
interface Sketch {
    fun line(x1: Float, y1: Float, x2: Float, y2: Float, color: Int, width: Float = 1.5f)
    fun circle(cx: Float, cy: Float, r: Float, color: Int, stroke: Float = 0f)
    fun rect(x: Float, y: Float, w: Float, h: Float, color: Int, stroke: Float = 0f, corner: Float = 0f)
    /** Points as x0, y0, x1, y1, … */
    fun poly(points: FloatArray, color: Int, stroke: Float = 0f, closed: Boolean = true)
    fun arc(cx: Float, cy: Float, r: Float, startDeg: Float, sweepDeg: Float, color: Int, width: Float = 1.5f)
    /** Translate by (dx, dy), then rotate by [deg] around (px, py), for the duration of [block]. */
    fun withTransform(dx: Float = 0f, dy: Float = 0f, deg: Float = 0f, px: Float = 0f, py: Float = 0f, block: () -> Unit)
}

object Palette {
    const val BG = 0xFF0F1113.toInt()
    const val PANEL = 0xFF23272C.toInt()
    const val STRUCT = 0xFF90A4AE.toInt()
    const val DIM = 0xFF546E7A.toInt()
    const val PART = 0xFFFFB300.toInt()
    const val FAULT = 0xFFE53935.toInt()
    const val WAVE = 0xFFECEFF1.toInt()
    const val FLUID = 0xFF4FC3F7.toInt()
    const val SOOT = 0xFF757575.toInt()

    /** Same colour with alpha 0..1. */
    fun alpha(color: Int, a: Float): Int = ((a.coerceIn(0f, 1f) * 255).toInt() shl 24) or (color and 0x00FFFFFF)
}
