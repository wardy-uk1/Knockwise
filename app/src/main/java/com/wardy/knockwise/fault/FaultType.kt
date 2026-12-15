package com.wardy.knockwise.fault

import com.wardy.knockwise.model.Cause
import kotlinx.serialization.Serializable

@Serializable
enum class FaultType {
    BELT_SLIP, PULLEY_BEARING, ALTERNATOR_BEARING, WATER_PUMP_BEARING, AC_CLUTCH, PS_PUMP_WHINE,
    LIFTER_TICK, INJECTOR_TICK, ROD_KNOCK, PISTON_SLAP, TIMING_CHAIN, EXHAUST_MANIFOLD_LEAK,
    VACUUM_LEAK, TURBO_WHINE, HEAT_SHIELD,
    WHEEL_BEARING, CV_JOINT, BRAKE_PAD_SQUEAL, BRAKE_DISC_GRIND, SUSPENSION_CLUNK, STEERING_RACK,
    GEARBOX_WHINE, CLUTCH_RELEASE_BEARING, EXHAUST_BLOW,
    STARTER_MOTOR, WEAK_BATTERY, DMF_RATTLE,
    OTHER;

    companion object {
        fun parse(s: String?): FaultType? = s?.trim()?.let { v -> entries.firstOrNull { it.name.equals(v, ignoreCase = true) } }
    }
}

/** Where on the car a fault lives, for the location outline. */
enum class CarArea { BELT_SIDE, ENGINE_TOP, ENGINE_LOWER, EXHAUST_MANIFOLD, GEARBOX, BATTERY, STEERING, FRONT_WHEELS, SUSPENSION, UNDERBODY }

/** The stored type if Gemini gave a specific one; otherwise worked out from the cause's wording. */
fun Cause.resolvedType(): FaultType =
    faultType?.takeIf { it != FaultType.OTHER } ?: FaultMatcher.match(name, reason)
