package com.wardy.knockwise.fault

/** Keyword fallback for causes without a fault type (older results, or an unknown type from Gemini). */
object FaultMatcher {
    // Order matters: more specific phrases first ("timing chain tensioner" before "tensioner", "brake disc" before "brake").
    private val rules: List<Pair<FaultType, (String) -> Boolean>> = listOf(
        FaultType.TIMING_CHAIN to has("timing chain", "timing belt", "cam chain"),
        FaultType.DMF_RATTLE to has("flywheel", "dmf", "dual mass", "dual-mass"),
        FaultType.CLUTCH_RELEASE_BEARING to { s -> "release bearing" in s || ("clutch" in s && "compressor" !in s && "a/c" !in s && "air con" !in s && "ac clutch" !in s) },
        FaultType.AC_CLUTCH to has("compressor", "a/c", "air con", "aircon", "ac clutch"),
        FaultType.PULLEY_BEARING to has("tensioner", "idler"),
        FaultType.ALTERNATOR_BEARING to has("alternator"),
        FaultType.WATER_PUMP_BEARING to has("water pump", "coolant pump"),
        FaultType.PS_PUMP_WHINE to has("power steering", "steering pump"),
        FaultType.STEERING_RACK to has("steering rack", "tie rod", "track rod", " rack"),
        FaultType.LIFTER_TICK to has("lifter", "tappet", "lash adjuster", "valve clearance", "rocker", "cam follower"),
        FaultType.INJECTOR_TICK to has("injector"),
        FaultType.ROD_KNOCK to has("rod knock", "big end", "big-end", "connecting rod", "rod bearing", "crank bearing"),
        FaultType.PISTON_SLAP to has("piston"),
        FaultType.EXHAUST_MANIFOLD_LEAK to has("manifold"),
        FaultType.VACUUM_LEAK to has("pcv", "vacuum", "intake leak", "air leak", "diaphragm", "breather", "boost leak"),
        FaultType.TURBO_WHINE to has("turbo"),
        FaultType.HEAT_SHIELD to has("heat shield", "heatshield"),
        FaultType.WHEEL_BEARING to has("wheel bearing", "hub bearing", "hub"),
        FaultType.CV_JOINT to has("cv joint", "cv boot", "driveshaft", "drive shaft", "cv "),
        FaultType.BRAKE_DISC_GRIND to { s -> ("brake" in s || "caliper" in s) && listOf("disc", "rotor", "grind", "scored", "warp").any { it in s } || "brake disc" in s },
        FaultType.BRAKE_PAD_SQUEAL to has("brake", "pad", "caliper"),
        FaultType.SUSPENSION_CLUNK to has("drop link", "bush", "strut", "shock", "anti-roll", "ball joint", "top mount", "suspension", "wishbone", "spring", "control arm"),
        FaultType.GEARBOX_WHINE to has("gearbox", "transmission", "differential", "diff "),
        FaultType.STARTER_MOTOR to has("starter"),
        FaultType.WEAK_BATTERY to has("battery", "terminal"),
        FaultType.EXHAUST_BLOW to has("exhaust", "silencer", "back box", "centre box", "center box", "catalytic", "flexi"),
        FaultType.BELT_SLIP to has("belt"),
        FaultType.PULLEY_BEARING to has("pulley"),
    )

    private fun has(vararg words: String): (String) -> Boolean = { s -> words.any { it in s } }

    fun match(name: String, reason: String = ""): FaultType {
        fun find(text: String) = " ${text.lowercase()} ".let { s -> rules.firstOrNull { it.second(s) }?.first }
        return find(name) ?: find(reason) ?: FaultType.OTHER
    }
}
