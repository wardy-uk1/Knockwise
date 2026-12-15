package com.wardy.knockwise.fault

import org.junit.Assert.assertTrue
import org.junit.Test

class FaultAnimationsTest {
    private val ts = listOf(0f, 0.25f, 0.5f, 0.75f)

    private fun frame(type: FaultType, t: Float) = RecordingSketch().also { FaultAnimations.draw(type, it, t) }

    @Test fun everyType_drawsEnough() = FaultType.entries.forEach { type ->
        ts.forEach { t -> assertTrue("$type @ $t", frame(type, t).ops.size >= 10) }
    }

    @Test fun everyType_animates() = FaultType.entries.forEach { type ->
        val prints = ts.map { frame(type, it).ops.joinToString("|") }.toSet()
        assertTrue("$type doesn't move", prints.size >= 2)
    }

    @Test fun everyType_staysInFrame() = FaultType.entries.forEach { type ->
        ts.forEach { t ->
            frame(type, t).points.forEach { (x, y) ->
                assertTrue("$type @ $t out of frame at $x,$y", x in -5f..105f && y in -5f..105f)
            }
        }
    }

    @Test fun everyType_hasLoopLength() = FaultType.entries.forEach { assertTrue(FaultAnimations.loopMillis(it) in 600..4000) }

    @Test fun locationMap_everyArea() = CarArea.entries.forEach { area ->
        val s = RecordingSketch().also { LocationMap.draw(it, area, 0.3f) }
        assertTrue(area.name, s.ops.size >= 8)
        s.points.forEach { (x, y) -> assertTrue(area.name, x in -5f..105f && y in -5f..105f) }
    }
}
