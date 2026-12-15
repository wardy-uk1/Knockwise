package com.wardy.knockwise.report

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.wardy.knockwise.data.RecordingItem
import java.io.File

/** Writes an A4 PDF report: the plain-text report laid out over pages, with the spectrogram picture. */
object ReportPdf {
    private const val W = 595
    private const val H = 842
    private const val M = 40f

    fun write(item: RecordingItem, spectrogram: Bitmap?, out: File) {
        val doc = PdfDocument()
        try {
            val body = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 11f; color = Color.BLACK }
            val title = Paint(body).apply { textSize = 20f; typeface = Typeface.DEFAULT_BOLD }
            val lines = ReportText.build(item).lines()
            var pageNo = 1
            var page = doc.startPage(PdfDocument.PageInfo.Builder(W, H, pageNo).create())
            var y = M + 20f
            fun newPage() {
                doc.finishPage(page)
                page = doc.startPage(PdfDocument.PageInfo.Builder(W, H, ++pageNo).create())
                y = M + 20f
            }
            lines.forEachIndexed { i, raw ->
                val paint = if (i == 0) title else body
                wrap(raw, paint, W - 2 * M).forEach { line ->
                    if (y > H - M) newPage()
                    page.canvas.drawText(line, M, y, paint)
                    y += paint.textSize * 1.4f
                }
                if (i == 0) y += 6f
            }
            if (spectrogram != null) {
                val h = (W - 2 * M) * spectrogram.height / spectrogram.width
                if (y + h + 30f > H - M) newPage()
                page.canvas.drawText("Spectrogram (0–8 kHz, time left to right)", M, y + 10f, body)
                page.canvas.drawBitmap(spectrogram, null, RectF(M, y + 20f, W - M, y + 20f + h), null)
            }
            doc.finishPage(page)
            out.outputStream().use { doc.writeTo(it) }
        } finally {
            doc.close()
        }
    }

    private fun wrap(text: String, paint: Paint, width: Float): List<String> {
        if (text.isEmpty()) return listOf("")
        val out = mutableListOf<String>()
        var line = ""
        for (word in text.split(" ")) {
            val candidate = if (line.isEmpty()) word else "$line $word"
            if (paint.measureText(candidate) <= width || line.isEmpty()) line = candidate
            else { out += line; line = word }
        }
        out += line
        return out
    }
}
