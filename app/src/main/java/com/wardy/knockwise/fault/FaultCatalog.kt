package com.wardy.knockwise.fault

import com.wardy.knockwise.model.Where

data class FaultInfo(val title: String, val area: CarArea, val why: String, val check: String)

/** Plain-English explanation and location for each fault animation. */
object FaultCatalog {
    private const val ENGINE_OFF = "Engine off and keys out first. "

    private val infos: Map<FaultType, FaultInfo> = mapOf(
        FaultType.BELT_SLIP to FaultInfo("Slipping or glazed drive belt", CarArea.BELT_SIDE,
            "A shiny, hardened or loose belt slips on the pulleys instead of gripping, so it squeals or chirps — worst on cold starts, with the A/C on, or turning the steering.",
            ENGINE_OFF + "Look along the belt for a glassy shine, cracks across the ribs or fraying. Press midway on its longest run — it should only give about 1 cm. A quick spray of water on the belt that briefly silences the noise points to the belt."),
        FaultType.PULLEY_BEARING to FaultInfo("Worn tensioner or idler pulley bearing", CarArea.BELT_SIDE,
            "The bearing inside the pulley has dried out, so its balls rattle and drag as it spins — a chirp, rumble or whirr that follows engine speed.",
            ENGINE_OFF + "With the belt removed, spin each smooth pulley by hand. A good one turns silently; a worn one feels gritty, rumbles, or rocks side to side. Watch the tensioner arm with the engine running — it shouldn't shake."),
        FaultType.ALTERNATOR_BEARING to FaultInfo("Alternator bearing", CarArea.BELT_SIDE,
            "The alternator spins about three times faster than the engine, so a worn bearing gives a high whine or growl that rises with revs and with electrical load.",
            ENGINE_OFF + "Remove the belt and spin the alternator pulley: it should turn smoothly with a soft whirr, no grinding or play. With the engine running, a long screwdriver held to the alternator case (not near the belt) and to your ear will be loudest there."),
        FaultType.WATER_PUMP_BEARING to FaultInfo("Water pump bearing", CarArea.BELT_SIDE,
            "A failing pump bearing lets the pulley wobble and grind; coolant often weeps from the pump's small weep hole at the same time.",
            ENGINE_OFF + "Let the engine cool. Grab the water pump pulley (or belt-driven sprocket) and rock it — any wobble means a worn bearing. Look below the pump for crusty, coloured coolant trails."),
        FaultType.AC_CLUTCH to FaultInfo("A/C compressor or clutch", CarArea.BELT_SIDE,
            "The compressor clutch clicks in and out, and a worn clutch or compressor bearing rattles or grinds — the noise changes as you switch the A/C on and off.",
            "With the engine idling, switch the A/C on and off while listening at the compressor. The front plate should click in and spin with the pulley. Noise only with A/C on points to the compressor; noise with it off points to its pulley bearing."),
        FaultType.PS_PUMP_WHINE to FaultInfo("Power steering pump whine", CarArea.BELT_SIDE,
            "Low or aerated fluid makes the pump cavitate — a whine that gets louder when you turn the steering, especially at full lock.",
            "Check the power steering fluid level and look for foam. With the engine idling, turn the wheel slowly lock to lock: a whine that rises with steering effort points here. Electric steering cars don't have this pump."),
        FaultType.LIFTER_TICK to FaultInfo("Lifter or tappet tick", CarArea.ENGINE_TOP,
            "A hydraulic lifter that isn't pumped up leaves a gap, so the cam hits it each turn — a light, fast tick at half engine speed from the top of the engine.",
            "Check the oil level and condition first — low or old oil is the usual cause. Keep hands, hair and sleeves clear of the belts and fan. With the engine idling, a long screwdriver on the cam cover moved from cylinder to cylinder finds the loudest spot. A tick that fades after warm-up is often a lifter."),
        FaultType.INJECTOR_TICK to FaultInfo("Injector tick or seal leak", CarArea.ENGINE_TOP,
            "Injectors click as they open; a leaking seal lets combustion gas puff past, giving a sharper tick or chuff in time with one cylinder.",
            ENGINE_OFF + "Look round each injector for black, tar-like carbon (‘black death’) — a sign of a blowing seal. With it running, a screwdriver on each injector body compares them; the odd one out stands out."),
        FaultType.ROD_KNOCK to FaultInfo("Rod knock (big-end bearing)", CarArea.ENGINE_LOWER,
            "A worn big-end bearing lets the connecting rod hammer the crank — a deep, heavy knock deep in the engine that gets louder with load and revs.",
            "This can wreck the engine — stop driving and don't keep running it to listen. With the engine off and cool, check the oil level and whether the oil pressure light came on. Have it confirmed by a garage before using the car."),
        FaultType.PISTON_SLAP to FaultInfo("Piston slap", CarArea.ENGINE_LOWER,
            "A worn piston rocks in its bore and slaps the cylinder wall — a hollow, rattly knock when cold that usually fades as the engine warms and the piston expands.",
            "Listen on a cold start and again once warm: slap is loudest cold and fades within a few minutes. It's usually harmless short-term but shows engine wear; a compression test confirms."),
        FaultType.TIMING_CHAIN to FaultInfo("Timing chain or belt", CarArea.BELT_SIDE,
            "A stretched chain or weak tensioner lets the chain slap its guides — a metallic rattle for a few seconds on start-up. A worn timing belt or its tensioner/idler gives a whirr or chirp behind the timing cover instead.",
            "Listen at the timing end of the engine (usually the belt side) on a cold start: a few seconds of rattle is classic chain stretch. For a belt, check the service history for when it was last changed. A scan for cam/crank correlation codes and a garage check are worthwhile — a jumped or snapped chain or belt can wreck the engine."),
        FaultType.EXHAUST_MANIFOLD_LEAK to FaultInfo("Exhaust manifold leak", CarArea.EXHAUST_MANIFOLD,
            "A cracked manifold or blown gasket lets each exhaust pulse puff out — a ticking or chuffing that follows engine speed, often loudest cold before the metal expands.",
            "Keep hands, hair and sleeves clear of the belts and fan. On a cold start, carefully hold a hand near (not on) the manifold joints to feel for puffs, or look for black soot streaks around the studs. Never touch the manifold once the engine has run — it gets extremely hot."),
        FaultType.VACUUM_LEAK to FaultInfo("Vacuum or PCV leak", CarArea.ENGINE_TOP,
            "Air is sucked through a split hose, torn PCV diaphragm or loose seal, so it whistles or hisses at idle; the engine may idle roughly.",
            "With the engine idling, listen round the cam cover, intake and hoses for a hiss. On many engines, removing the oil filler cap should cause a slight suction, not a loud whistle or a cap that's hard to pull off. Check hoses for splits."),
        FaultType.TURBO_WHINE to FaultInfo("Turbo whine", CarArea.EXHAUST_MANIFOLD,
            "A turbo spins very fast; worn bearings or a split boost pipe make a siren-like whine or whistle that rises as boost builds.",
            ENGINE_OFF + "With the engine cold, remove the intake pipe to the turbo and gently feel the shaft — a little end-to-end movement is normal, but the blades must not touch the housing. Don't drop anything into the intake, and refit the pipe before starting. Check boost hoses for splits or oil."),
        FaultType.HEAT_SHIELD to FaultInfo("Loose heat shield", CarArea.UNDERBODY,
            "A thin metal shield above the exhaust has lost its clips or rusted round a bolt, so it buzzes or rattles at certain revs.",
            "With the car cold and safely supported (or parked over a kerb), tap the shields above the exhaust with your hand. A loose one rattles. A large stainless hose clamp often fixes it."),
        FaultType.WHEEL_BEARING to FaultInfo("Wheel bearing", CarArea.FRONT_WHEELS,
            "A worn hub bearing rolls roughly, giving a hum or growl that rises with road speed (not revs), and often changes when you weave left and right.",
            "On a straight road, gently weave: the noise getting louder when turning one way loads the opposite side's bearing. Jack the wheel up safely (axle stands, never just a jack), rock it top-to-bottom and spin it — play or grinding confirms."),
        FaultType.CV_JOINT to FaultInfo("Worn CV joint", CarArea.FRONT_WHEELS,
            "The outer CV joint's balls and cage are worn, so they click as they move under load — a clicking on full lock when pulling away.",
            "In an empty car park, drive slowly in a tight circle on full lock each way. Clicking means a worn outer CV joint on the outside wheel. Look at the rubber boots for splits and flung grease."),
        FaultType.BRAKE_PAD_SQUEAL to FaultInfo("Brake pad squeal", CarArea.FRONT_WHEELS,
            "Worn pads let a small metal wear tab touch the disc, or glazed pads vibrate — a high squeal when braking, or constantly when they're very low.",
            "Look through the wheel spokes at the pads: under about 3 mm of material means they're due. Check for a lip on the disc edge and for any light on the dash. Brakes are safety-critical — get worn pads replaced promptly."),
        FaultType.BRAKE_DISC_GRIND to FaultInfo("Brake disc grinding", CarArea.FRONT_WHEELS,
            "Pads worn to the metal backing, or a stone trapped in the caliper, scrape the disc — a harsh grind, and the disc gets scored.",
            "Stop driving if it's grinding when braking. Look at the disc face for deep grooves or a bright scored ring, and at the pads for no friction material left. Have the brakes checked before using the car."),
        FaultType.SUSPENSION_CLUNK to FaultInfo("Suspension clunk", CarArea.SUSPENSION,
            "A worn drop link, bush or top mount lets metal parts knock together — a clunk over bumps or speed humps.",
            "With the car parked, bounce each corner hard and listen. Raise the front onto axle stands (never work under a car on just a jack), then grab the anti-roll bar drop links and wiggle them; any knock or play shows wear. Look for split rubber bushes."),
        FaultType.STEERING_RACK to FaultInfo("Steering rack knock", CarArea.STEERING,
            "Worn rack bushes or inner tie-rod joints let the rack shift — a knock felt through the steering over bumps or when turning.",
            "With the engine off, have someone rock the steering wheel a little either way while you listen and watch under the front — only go under the car if it's on axle stands. A knock from the rack or play at the tie-rod ends shows wear — steering faults need prompt repair."),
        FaultType.GEARBOX_WHINE to FaultInfo("Gearbox whine", CarArea.GEARBOX,
            "Worn gearbox bearings or low oil make gears whine — the pitch changes with gear and road speed, and may vary on and off the throttle.",
            "Note whether the whine changes between gears and between accelerating and coasting. Check the gearbox oil level if your car has a level plug. A garage can confirm with a stethoscope on a ramp."),
        FaultType.CLUTCH_RELEASE_BEARING to FaultInfo("Clutch release bearing", CarArea.GEARBOX,
            "The release bearing spins whenever the pedal is pressed; when worn it whirrs or squeals — the noise appears or disappears as you press the clutch pedal.",
            "With the engine idling in neutral, slowly press and release the clutch pedal. A noise that changes with pedal position points to the release bearing (or, if it goes away when pressed, the gearbox input bearing)."),
        FaultType.EXHAUST_BLOW to FaultInfo("Exhaust blow", CarArea.UNDERBODY,
            "A hole or failed joint lets exhaust gas escape before the silencer — a deep blowing or puffing, louder under acceleration.",
            "With the car cold, check joints and boxes for black soot, holes or rust. With the engine idling, wear gloves (the tailpipe gets hot) and briefly block it with a thick rag and listen for where gas hisses out. Exhaust gas is poisonous — do this outside only."),
        FaultType.STARTER_MOTOR to FaultInfo("Starter motor", CarArea.GEARBOX,
            "The starter gear isn't meshing cleanly with the flywheel, or keeps spinning after start — a whine, grind or whirr when cranking.",
            "Listen on start: grinding as it engages points to worn teeth; a whirr without the engine turning means the pinion isn't engaging; a whine after the engine catches means it isn't letting go. Check the battery first — low voltage causes similar symptoms."),
        FaultType.WEAK_BATTERY to FaultInfo("Weak battery or poor connection", CarArea.BATTERY,
            "Not enough current reaches the starter, so the solenoid clicks in and drops out — rapid clicking and slow or no cranking.",
            "Check the battery terminals are tight and free of white or green crust. A multimeter should read about 12.6 V engine off and 13.8–14.7 V running. Many motor factors test batteries for free."),
        FaultType.DMF_RATTLE to FaultInfo("Dual-mass flywheel rattle", CarArea.GEARBOX,
            "The springs inside a dual-mass flywheel wear, so its two halves knock together — a rattle at idle that often stops when you press the clutch, and a shudder when stopping the engine.",
            "With the engine idling in neutral, press the clutch pedal: if the rattle stops or changes, the flywheel is a strong suspect. A clunk when switching the engine off is another sign. A garage can measure the flywheel's free play."),
        FaultType.OTHER to FaultInfo("Noise source", CarArea.ENGINE_TOP,
            "The animation shows roughly where the sound seems to come from; this cause doesn't have its own drawing yet.",
            "Use the checks listed under the result, and a long screwdriver held to suspect parts and to your ear (engine running, keep clear of belts and fans) to find where it's loudest."),
    )

    fun info(type: FaultType): FaultInfo = infos.getValue(type)

    /** For OTHER, show the part of the car the user said the noise came from. */
    fun areaFor(type: FaultType, where: Where?): CarArea =
        if (type != FaultType.OTHER) info(type).area else when (where) {
            Where.WHEEL_AREA -> CarArea.FRONT_WHEELS
            Where.UNDER_CAR -> CarArea.UNDERBODY
            else -> CarArea.ENGINE_TOP
        }
}
