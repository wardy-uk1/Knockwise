package com.wardy.knockwise.ui.fault

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import com.wardy.knockwise.fault.Sketch

/** Draws the 100×100 virtual-canvas animations into a Compose DrawScope. */
class ComposeSketch(private val scope: DrawScope) : Sketch {
    private val path = Path()
    private val strokes = HashMap<Float, Stroke>()
    private fun style(stroke: Float) =
        if (stroke > 0f) strokes.getOrPut(stroke) { Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round) } else Fill

    override fun line(x1: Float, y1: Float, x2: Float, y2: Float, color: Int, width: Float) =
        scope.drawLine(Color(color), Offset(x1, y1), Offset(x2, y2), strokeWidth = width, cap = StrokeCap.Round)

    override fun circle(cx: Float, cy: Float, r: Float, color: Int, stroke: Float) =
        scope.drawCircle(Color(color), radius = maxOf(r, 0f), center = Offset(cx, cy), style = style(stroke))

    override fun rect(x: Float, y: Float, w: Float, h: Float, color: Int, stroke: Float, corner: Float) =
        scope.drawRoundRect(Color(color), Offset(x, y), Size(maxOf(w, 0f), maxOf(h, 0f)), CornerRadius(corner, corner), style(stroke))

    override fun poly(points: FloatArray, color: Int, stroke: Float, closed: Boolean) {
        val p = path.apply {
            reset()
            moveTo(points[0], points[1])
            var i = 2
            while (i < points.size) { lineTo(points[i], points[i + 1]); i += 2 }
            if (closed) close()
        }
        scope.drawPath(p, Color(color), style = style(if (!closed && stroke == 0f) 1f else stroke))
    }

    override fun arc(cx: Float, cy: Float, r: Float, startDeg: Float, sweepDeg: Float, color: Int, width: Float) =
        scope.drawArc(Color(color), startDeg, sweepDeg, useCenter = false, topLeft = Offset(cx - r, cy - r),
            size = Size(2 * r, 2 * r), style = style(width))

    override fun withTransform(dx: Float, dy: Float, deg: Float, px: Float, py: Float, block: () -> Unit) =
        scope.translate(dx, dy) { scope.rotate(deg, Offset(px, py)) { block() } }

    companion object {
        /** Scale the DrawScope to the 100×100 virtual canvas (centred, square) and draw. */
        fun draw(scope: DrawScope, block: (Sketch) -> Unit) {
            val side = minOf(scope.size.width, scope.size.height)
            val k = side / 100f
            scope.translate((scope.size.width - side) / 2f, (scope.size.height - side) / 2f) {
                scope.scale(k, k, pivot = Offset.Zero) { block(ComposeSketch(this)) }
            }
        }
    }
}
