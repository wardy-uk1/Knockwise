package com.wardy.knockwise.fault

import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File

/** Writes SVG frames of every animation when KNOCKWISE_PREVIEW=<dir> is set; skipped otherwise. */
class PreviewExport {
    @Test fun export() {
        val dir = System.getenv("KNOCKWISE_PREVIEW")
        assumeTrue(dir != null)
        fun render(name: String, i: Int, draw: (Sketch) -> Unit) {
            val s = SvgSketch(240)
            draw(s)
            File(dir, name).mkdirs()
            File(File(dir, name), "f%02d.svg".format(i)).writeText(s.svg())
        }
        FaultType.entries.forEach { type ->
            for (i in 0 until 24) render(type.name, i) { FaultAnimations.draw(type, it, i / 24f) }
        }
        CarArea.entries.forEach { area ->
            for (i in 0 until 8) render("MAP_" + area.name, i) { LocationMap.draw(it, area, i / 8f) }
        }
    }
}
