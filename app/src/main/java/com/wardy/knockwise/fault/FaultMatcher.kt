package com.wardy.knockwise.fault

/** Keyword fallback for causes without a fault type (older results, or an unknown type from Gemini). */
object FaultMatcher {
    // Order matters: more specific phrases first ("timing chain tensioner" before "tensioner", "brake disc" before "brake").
    private val rules: List<Pair<FaultType, (String) -> Boolean>> = listOf(
        FaultType.TIMING_CHAIN to has("timing chain", "timing belt", "cam chain", "cambelt", "cam belt"),
        FaultType.DMF_RATTLE to has("flywheel", "dmf", "dual mass", "dual-mass"),
        FaultType.HEAT_SHIELD to has("heat shield", "heatshield"),
        FaultType.TURBO_WHINE to has("turbo"),
        FaultType.AC_CLUTCH to has("compressor", "a/c", "air con", "air-con", "aircon", "ac clutch", "air conditioning"),
        FaultType.CLUTCH_RELEASE_BEARING to has("release bearing", "clutch"),
        FaultType.BRAKE_DISC_GRIND to { s -> "brake disc" in s ||
            (("brake" in s || "caliper" in s) && listOf("disc", "rotor", "grind", "scored", "warp", "stick", "seiz", "piston").any { it in s }) },
        FaultType.BRAKE_PAD_SQUEAL to has("brake", " pad", "caliper"),
        FaultType.PULLEY_BEARING to has("tensioner", "idler"),
        FaultType.BELT_SLIP to has("belt"),
        FaultType.ALTERNATOR_BEARING to has("alternator"),
        FaultType.WATER_PUMP_BEARING to has("water pump", "coolant pump"),
        FaultType.PS_PUMP_WHINE to has("power steering", "steering pump"),
        FaultType.STEERING_RACK to has("steering rack", "tie rod", "track rod", "rack bush", "rack end"),
        FaultType.LIFTER_TICK to has("lifter", "tappet", "lash adjuster", "valve clearance", "valve spring", "rocker arm", "cam follower"),
        FaultType.INJECTOR_TICK to has("injector"),
        FaultType.ROD_KNOCK to has("rod knock", "big end", "big-end", "connecting rod", "rod bearing", "crank bearing"),
        FaultType.PISTON_SLAP to has("piston"),
        FaultType.VACUUM_LEAK to has("pcv", "vacuum", "intake manifold", "inlet manifold", "intake leak", "air leak", "diaphragm", "breather", "boost leak"),
        FaultType.EXHAUST_MANIFOLD_LEAK to has("manifold"),
        FaultType.WHEEL_BEARING to has("wheel bearing", "hub bearing", "wheel hub"),
        FaultType.CV_JOINT to has("cv joint", "cv boot", "driveshaft", "drive shaft", " cv "),
        FaultType.SUSPENSION_CLUNK to has("drop link", "bush", "strut", "shock", "anti-roll", "ball joint", "top mount", "suspension", "wishbone", "coil spring", "road spring", "control arm"),
        FaultType.GEARBOX_WHINE to has("gearbox", "transmission", "differential", "diff "),
        FaultType.STARTER_MOTOR to has("starter"),
        FaultType.WEAK_BATTERY to has("battery", "terminal"),
        FaultType.EXHAUST_BLOW to has("exhaust", "silencer", "back box", "centre box", "center box", "catalytic", "flexi"),
        FaultType.PULLEY_BEARING to has("pulley"),
    )

    private fun has(vararg words: String): (String) -> Boolean = { s -> words.any { it in s } }

    fun match(name: String, reason: String = ""): FaultType {
        fun find(text: String) = " ${text.lowercase()} ".let { s -> rules.firstOrNull { it.second(s) }?.first }
        return find(name) ?: find(reason) ?: FaultType.OTHER
    }
}
