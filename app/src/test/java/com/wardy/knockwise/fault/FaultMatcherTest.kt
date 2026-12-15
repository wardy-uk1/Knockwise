package com.wardy.knockwise.fault

import com.wardy.knockwise.model.Where
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FaultMatcherTest {
    @Test fun alansScreenshotCauses() {
        assertEquals(FaultType.PULLEY_BEARING, FaultMatcher.match("Auxiliary drive belt tensioner or idler pulley bearing"))
        assertEquals(FaultType.BELT_SLIP, FaultMatcher.match("Worn or misaligned auxiliary drive belt"))
        assertEquals(FaultType.VACUUM_LEAK, FaultMatcher.match("Torn PCV valve diaphragm in the cam cover"))
    }

    @Test fun oneExamplePerType() {
        val examples = mapOf(
            "Glazed serpentine belt" to FaultType.BELT_SLIP,
            "Idler pulley bearing" to FaultType.PULLEY_BEARING,
            "Alternator bearing failing" to FaultType.ALTERNATOR_BEARING,
            "Water pump bearing" to FaultType.WATER_PUMP_BEARING,
            "A/C compressor clutch" to FaultType.AC_CLUTCH,
            "Power steering pump whine" to FaultType.PS_PUMP_WHINE,
            "Noisy hydraulic lifter" to FaultType.LIFTER_TICK,
            "Injector seal leak" to FaultType.INJECTOR_TICK,
            "Big end bearing (rod knock)" to FaultType.ROD_KNOCK,
            "Piston slap when cold" to FaultType.PISTON_SLAP,
            "Stretched timing chain" to FaultType.TIMING_CHAIN,
            "Exhaust manifold gasket leak" to FaultType.EXHAUST_MANIFOLD_LEAK,
            "Vacuum hose leak" to FaultType.VACUUM_LEAK,
            "Turbocharger bearing whine" to FaultType.TURBO_WHINE,
            "Loose heat shield" to FaultType.HEAT_SHIELD,
            "Front wheel bearing" to FaultType.WHEEL_BEARING,
            "Worn outer CV joint" to FaultType.CV_JOINT,
            "Brake pad wear indicator squeal" to FaultType.BRAKE_PAD_SQUEAL,
            "Scored brake discs" to FaultType.BRAKE_DISC_GRIND,
            "Worn anti-roll bar drop link" to FaultType.SUSPENSION_CLUNK,
            "Steering rack bush" to FaultType.STEERING_RACK,
            "Gearbox input shaft bearing" to FaultType.GEARBOX_WHINE,
            "Clutch release bearing" to FaultType.CLUTCH_RELEASE_BEARING,
            "Blowing exhaust centre box" to FaultType.EXHAUST_BLOW,
            "Starter motor pinion" to FaultType.STARTER_MOTOR,
            "Weak battery" to FaultType.WEAK_BATTERY,
            "Dual-mass flywheel rattle" to FaultType.DMF_RATTLE,
        )
        assertEquals("every type has an example", FaultType.entries.size - 1, examples.values.toSet().size)
        examples.forEach { (text, type) -> assertEquals(text, type, FaultMatcher.match(text)) }
    }

    @Test fun unknown_isOther() = assertEquals(FaultType.OTHER, FaultMatcher.match("Mystery noise"))

    @Test fun reasonUsedWhenNameUnclear() =
        assertEquals(FaultType.WHEEL_BEARING, FaultMatcher.match("Rumble that rises with speed", "classic worn wheel bearing hum"))

    @Test fun otherArea_followsUsersAnswer() {
        assertEquals(CarArea.FRONT_WHEELS, FaultCatalog.areaFor(FaultType.OTHER, Where.WHEEL_AREA))
        assertEquals(CarArea.UNDERBODY, FaultCatalog.areaFor(FaultType.OTHER, Where.UNDER_CAR))
        assertEquals(CarArea.ENGINE_TOP, FaultCatalog.areaFor(FaultType.OTHER, Where.CABIN))
        assertEquals(CarArea.ENGINE_TOP, FaultCatalog.areaFor(FaultType.OTHER, null))
        assertEquals(CarArea.BELT_SIDE, FaultCatalog.areaFor(FaultType.PULLEY_BEARING, Where.WHEEL_AREA))
    }

    @Test fun catalogue_complete() {
        FaultType.entries.forEach { t ->
            val i = FaultCatalog.info(t)
            assertTrue(t.name, i.title.isNotBlank() && i.why.isNotBlank() && i.check.isNotBlank())
        }
    }

    @Test fun reviewRegressions() {
        val cases = mapOf(
            "Brake caliper piston sticking" to FaultType.BRAKE_DISC_GRIND,
            "Alternator belt" to FaultType.BELT_SLIP,
            "Intake manifold gasket leak" to FaultType.VACUUM_LEAK,
            "Turbocharger compressor wheel" to FaultType.TURBO_WHINE,
            "Air-con clutch" to FaultType.AC_CLUTCH,
            "Aircon clutch" to FaultType.AC_CLUTCH,
            "Exhaust manifold heat shield" to FaultType.HEAT_SHIELD,
            "Broken valve spring" to FaultType.LIFTER_TICK,
            "Roof rack" to FaultType.OTHER,
            "Hubcap loose" to FaultType.OTHER,
            "Worn front brake pads" to FaultType.BRAKE_PAD_SQUEAL,
            "Exhaust back box" to FaultType.EXHAUST_BLOW,
            "Timing belt tensioner" to FaultType.TIMING_CHAIN,
            "Clutch master cylinder" to FaultType.CLUTCH_RELEASE_BEARING,
        )
        cases.forEach { (text, type) -> assertEquals(text, type, FaultMatcher.match(text)) }
    }

    @Test fun rodKnockAdvice_neverSaysUnplugWhileRunning() =
        assertTrue(!FaultCatalog.info(FaultType.ROD_KNOCK).check.contains("unplug", ignoreCase = true))

    @Test fun underCarChecks_mentionAxleStands() = listOf(FaultType.SUSPENSION_CLUNK, FaultType.STEERING_RACK, FaultType.WHEEL_BEARING)
        .forEach { assertTrue(it.name, FaultCatalog.info(it).check.contains("axle stands")) }

    @Test fun runningEngineChecks_warnAboutBelts() = listOf(FaultType.LIFTER_TICK, FaultType.EXHAUST_MANIFOLD_LEAK)
        .forEach { assertTrue(it.name, FaultCatalog.info(it).check.contains("belts")) }

    @Test fun timingEntry_coversBelts() = assertTrue(FaultCatalog.info(FaultType.TIMING_CHAIN).title.contains("belt"))
}
