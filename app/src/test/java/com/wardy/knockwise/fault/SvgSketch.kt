package com.wardy.knockwise.fault

/** Sketch that writes SVG, for exporting preview frames from JVM tests (no AWT on the Android test classpath). */
class SvgSketch(private val size: Int) : Sketch {
    private val sb = StringBuilder()
    private fun col(c: Int) = "#%06X".format(c and 0xFFFFFF)
    private fun op(c: Int) = "%.3f".format(((c ushr 24) and 0xFF) / 255f)
    private fun paint(color: Int, stroke: Float) =
        if (stroke > 0f) """fill="none" stroke="${col(color)}" stroke-opacity="${op(color)}" stroke-width="$stroke" stroke-linecap="round" stroke-linejoin="round""""
        else """fill="${col(color)}" fill-opacity="${op(color)}""""

    override fun line(x1: Float, y1: Float, x2: Float, y2: Float, color: Int, width: Float) {
        sb.append("""<line x1="$x1" y1="$y1" x2="$x2" y2="$y2" ${paint(color, width)}/>""")
    }
    override fun circle(cx: Float, cy: Float, r: Float, color: Int, stroke: Float) {
        sb.append("""<circle cx="$cx" cy="$cy" r="${maxOf(r, 0f)}" ${paint(color, stroke)}/>""")
    }
    override fun rect(x: Float, y: Float, w: Float, h: Float, color: Int, stroke: Float, corner: Float) {
        sb.append("""<rect x="$x" y="$y" width="${maxOf(w, 0f)}" height="${maxOf(h, 0f)}" rx="$corner" ${paint(color, stroke)}/>""")
    }
    override fun poly(points: FloatArray, color: Int, stroke: Float, closed: Boolean) {
        val pts = points.toList().chunked(2).joinToString(" ") { "${it[0]},${it[1]}" }
        val tag = if (closed) "polygon" else "polyline"
        sb.append("""<$tag points="$pts" ${paint(color, if (!closed && stroke == 0f) 1f else stroke)}/>""")
    }
    override fun arc(cx: Float, cy: Float, r: Float, startDeg: Float, sweepDeg: Float, color: Int, width: Float) {
        val a0 = Math.toRadians(startDeg.toDouble()); val a1 = Math.toRadians((startDeg + sweepDeg).toDouble())
        val x0 = cx + r * Math.cos(a0); val y0 = cy + r * Math.sin(a0)
        val x1 = cx + r * Math.cos(a1); val y1 = cy + r * Math.sin(a1)
        val large = if (kotlin.math.abs(sweepDeg) > 180f) 1 else 0
        val sweep = if (sweepDeg >= 0) 1 else 0
        sb.append("""<path d="M $x0 $y0 A $r $r 0 $large $sweep $x1 $y1" ${paint(color, width)}/>""")
    }
    override fun withTransform(dx: Float, dy: Float, deg: Float, px: Float, py: Float, block: () -> Unit) {
        sb.append("""<g transform="translate($dx $dy) rotate($deg $px $py)">""")
        block()
        sb.append("</g>")
    }
    fun svg() = """<svg xmlns="http://www.w3.org/2000/svg" width="$size" height="$size" viewBox="0 0 100 100">$sb</svg>"""
}
