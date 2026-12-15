package com.wardy.knockwise.fault

import com.wardy.knockwise.fault.Palette.DIM
import com.wardy.knockwise.fault.Palette.FAULT
import com.wardy.knockwise.fault.Palette.FLUID
import com.wardy.knockwise.fault.Palette.PANEL
import com.wardy.knockwise.fault.Palette.PART
import com.wardy.knockwise.fault.Palette.SOOT
import com.wardy.knockwise.fault.Palette.STRUCT
import com.wardy.knockwise.fault.Palette.WAVE
import com.wardy.knockwise.fault.Palette.alpha
import com.wardy.knockwise.fault.Parts.Wheel
import com.wardy.knockwise.fault.Parts.bearing
import com.wardy.knockwise.fault.Parts.belt
import com.wardy.knockwise.fault.Parts.cosd
import com.wardy.knockwise.fault.Parts.faultGlow
import com.wardy.knockwise.fault.Parts.frac
import com.wardy.knockwise.fault.Parts.gear
import com.wardy.knockwise.fault.Parts.puffs
import com.wardy.knockwise.fault.Parts.pulley
import com.wardy.knockwise.fault.Parts.pulse
import com.wardy.knockwise.fault.Parts.sind
import com.wardy.knockwise.fault.Parts.sparks
import com.wardy.knockwise.fault.Parts.spike
import com.wardy.knockwise.fault.Parts.spring
import com.wardy.knockwise.fault.Parts.waves
import com.wardy.knockwise.fault.Parts.wheel
import kotlin.math.sin

/**
 * Looping animations of each fault, drawn in a 100×100 virtual canvas. [t] runs 0..1 per loop;
 * rotations use whole turns per loop so the loop is seamless.
 */
object FaultAnimations {
    fun loopMillis(type: FaultType): Int = when (type) {
        FaultType.ROD_KNOCK, FaultType.PISTON_SLAP, FaultType.SUSPENSION_CLUNK, FaultType.STEERING_RACK,
        FaultType.CV_JOINT, FaultType.CLUTCH_RELEASE_BEARING, FaultType.AC_CLUTCH, FaultType.PS_PUMP_WHINE,
        FaultType.WEAK_BATTERY, FaultType.STARTER_MOTOR -> 2400
        FaultType.TURBO_WHINE, FaultType.ALTERNATOR_BEARING -> 1600
        else -> 2000
    }

    fun draw(type: FaultType, s: Sketch, t: Float) {
        s.rect(0f, 0f, 100f, 100f, Palette.BG)
        when (type) {
            FaultType.BELT_SLIP -> beltSlip(s, t)
            FaultType.PULLEY_BEARING -> pulleyBearing(s, t)
            FaultType.ALTERNATOR_BEARING -> alternator(s, t)
            FaultType.WATER_PUMP_BEARING -> waterPump(s, t)
            FaultType.AC_CLUTCH -> acClutch(s, t)
            FaultType.PS_PUMP_WHINE -> psPump(s, t)
            FaultType.LIFTER_TICK -> lifter(s, t)
            FaultType.INJECTOR_TICK -> injector(s, t)
            FaultType.ROD_KNOCK -> rodKnock(s, t)
            FaultType.PISTON_SLAP -> pistonSlap(s, t)
            FaultType.TIMING_CHAIN -> timingChain(s, t)
            FaultType.EXHAUST_MANIFOLD_LEAK -> manifoldLeak(s, t)
            FaultType.VACUUM_LEAK -> vacuumLeak(s, t)
            FaultType.TURBO_WHINE -> turbo(s, t)
            FaultType.HEAT_SHIELD -> heatShield(s, t)
            FaultType.WHEEL_BEARING -> wheelBearing(s, t)
            FaultType.CV_JOINT -> cvJoint(s, t)
            FaultType.BRAKE_PAD_SQUEAL -> brakePad(s, t)
            FaultType.BRAKE_DISC_GRIND -> brakeDisc(s, t)
            FaultType.SUSPENSION_CLUNK -> suspension(s, t)
            FaultType.STEERING_RACK -> steeringRack(s, t)
            FaultType.GEARBOX_WHINE -> gearbox(s, t)
            FaultType.CLUTCH_RELEASE_BEARING -> releaseBearing(s, t)
            FaultType.EXHAUST_BLOW -> exhaustBlow(s, t)
            FaultType.STARTER_MOTOR -> starter(s, t)
            FaultType.WEAK_BATTERY -> battery(s, t)
            FaultType.DMF_RATTLE -> dmf(s, t)
            FaultType.OTHER -> other(s, t)
        }
    }

    // ---------------- Engine bay ----------------

    private fun beltSlip(s: Sketch, t: Float) {
        val crank = Wheel(50f, 70f, 16f); val alt = Wheel(26f, 28f, 9f); val idler = Wheel(74f, 30f, 8f)
        belt(s, listOf(alt, idler, crank), STRUCT, 3f, highlight = 0)
        pulley(s, crank.x, crank.y, crank.r, 360f * t * 2)
        // The alternator stutters: it lags behind, then catches up.
        val slip = 360f * t * 3 - 50f * pulse(t * 3)
        pulley(s, alt.x, alt.y, alt.r, slip)
        pulley(s, idler.x, idler.y, idler.r, 360f * t * 4, STRUCT, ribbed = false)
        // Glazed shine streaks along the slipping run.
        for (i in 0 until 3) {
            val p = frac(t * 2f + i / 3f)
            val x = 32f + p * 34f; val y = 19.5f + p * 2.4f
            s.line(x, y, x + 4f, y + 0.3f, alpha(WAVE, 1f - p), 1.2f)
        }
        faultGlow(s, 48f, 21f, 4f, t)
        waves(s, 50f, 16f, -90f, t, 0.6f + 0.4f * pulse(t * 3))
    }

    private fun pulleyBearing(s: Sketch, t: Float) {
        // Tensioner arm pivoting on the block, pulley at its end.
        val wob = sin(t * 2 * Math.PI.toFloat() * 4) * 1.6f
        s.circle(26f, 72f, 5f, STRUCT, 1.5f)
        s.line(26f, 72f, 55f + wob * 0.5f, 47f, STRUCT, 5f)
        s.withTransform(dx = wob, dy = -wob * 0.4f, deg = wob * 3f, px = 55f, py = 45f) {
            pulley(s, 55f, 45f, 20f, 360f * t * 2, PART, ribbed = false)
            bearing(s, 55f, 45f, 9f, 360f * t * 1, n = 9, missing = 2)
        }
        belt(s, listOf(Wheel(55f, 45f, 20f), Wheel(88f, 88f, 4f), Wheel(12f, 92f, 4f)), DIM, 2f)
        faultGlow(s, 55f, 45f, 11f, t)
        waves(s, 78f, 26f, -45f, t)
    }

    private fun alternator(s: Sketch, t: Float) {
        // Body with cooling fins, pulley on the front.
        s.rect(38f, 24f, 46f, 52f, PANEL, corner = 10f)
        s.rect(38f, 24f, 46f, 52f, STRUCT, 1.6f, 10f)
        for (i in 0 until 6) s.line(46f + i * 6f, 30f, 46f + i * 6f, 70f, alpha(STRUCT, 0.5f), 1f)
        val wob = sin(t * 2 * Math.PI.toFloat() * 6) * 1.4f
        s.withTransform(dx = wob, dy = wob * 0.6f) {
            pulley(s, 30f, 50f, 13f, 360f * t * 6)
            bearing(s, 30f, 50f, 6f, 360f * t * 3, n = 7, missing = 4)
        }
        faultGlow(s, 30f, 50f, 7.5f, t)
        waves(s, 22f, 30f, -120f, t, count = 4, spread = 60f)
        s.line(84f, 50f, 94f, 50f, PART, 1.4f) // output lead
        s.line(94f, 50f, 94f, 40f, PART, 1.4f)
    }

    private fun waterPump(s: Sketch, t: Float) {
        s.rect(46f, 30f, 34f, 40f, PANEL, corner = 6f)
        s.rect(46f, 30f, 34f, 40f, STRUCT, 1.6f, 6f)
        s.line(80f, 40f, 94f, 40f, STRUCT, 4f) // hose
        s.line(80f, 60f, 94f, 60f, STRUCT, 4f)
        val wob = sin(t * 2 * Math.PI.toFloat() * 4) * 2f
        s.withTransform(deg = wob * 2f, px = 46f, py = 50f) {
            pulley(s, 34f, 50f, 15f, 360f * t * 2)
        }
        faultGlow(s, 46f, 50f, 5f, t)
        // Coolant weeping from the weep hole.
        s.circle(60f, 70f, 1.5f, FLUID)
        for (i in 0 until 2) {
            val p = frac(t * 1.2f + i * 0.5f)
            s.circle(60f, 72f + p * 20f, 1.6f, alpha(FLUID, 1f - p))
        }
        waves(s, 22f, 34f, -135f, t)
    }

    private fun acClutch(s: Sketch, t: Float) {
        // Compressor body.
        s.rect(46f, 28f, 44f, 44f, PANEL, corner = 8f)
        s.rect(46f, 28f, 44f, 44f, STRUCT, 1.6f, 8f)
        s.line(58f, 28f, 58f, 18f, STRUCT, 3f); s.line(76f, 28f, 76f, 18f, STRUCT, 3f) // pipes
        pulley(s, 36f, 50f, 15f, 360f * t * 3, STRUCT)
        // Clutch plate pulled in (engaged) half the time, with a click flash.
        val engaged = t in 0.25f..0.75f
        val plateX = if (engaged) 21f else 15f
        s.rect(plateX, 37f, 3f, 26f, if (engaged) PART else alpha(PART, 0.6f), corner = 1f)
        val flash = maxOf(spike(t, 0.25f), spike(t, 0.75f))
        if (flash > 0f) s.circle(19f, 50f, 6f + 6f * flash, alpha(WAVE, flash * 0.8f), 1.5f)
        if (engaged) {
            faultGlow(s, 36f, 50f, 6f, t)
            waves(s, 36f, 30f, -90f, t)
        }
    }

    private fun psPump(s: Sketch, t: Float) {
        // Steering wheel turning to lock and back.
        val steer = sin(t * 2 * Math.PI.toFloat()) * 90f
        s.withTransform(deg = steer, px = 24f, py = 30f) {
            s.circle(24f, 30f, 14f, STRUCT, 2.5f)
            s.line(10f, 30f, 38f, 30f, STRUCT, 2f); s.line(24f, 30f, 24f, 44f, STRUCT, 2f)
        }
        // Pump and reservoir.
        s.rect(52f, 54f, 30f, 26f, PANEL, corner = 6f); s.rect(52f, 54f, 30f, 26f, STRUCT, 1.6f, 6f)
        pulley(s, 46f, 67f, 9f, 360f * t * 3, PART)
        s.rect(60f, 18f, 22f, 26f, STRUCT, 1.6f, 4f)
        s.rect(61f, 34f, 20f, 9f, alpha(FLUID, 0.6f))
        s.line(71f, 44f, 71f, 54f, STRUCT, 2f)
        // Bubbles = aerated fluid; louder whine at full lock.
        val load = kotlin.math.abs(steer) / 90f
        for (i in 0 until 4) {
            val p = frac(t * 2f + i / 4f)
            s.circle(64f + i * 4f, 42f - p * 7f, 0.9f, alpha(WAVE, (1f - p) * (0.3f + load)))
        }
        faultGlow(s, 67f, 67f, 5f, t)
        waves(s, 84f, 62f, 0f, t, 0.3f + 0.7f * load, count = 4, spread = 60f)
    }

    private fun lifter(s: Sketch, t: Float) {
        // Rotating cam lobe pressing a follower; a red gap = clearance that should be zero.
        val angle = 360f * t * 2
        val pts = FloatArray(36 * 2)
        for (i in 0 until 36) {
            val a = i * 10f
            val rel = ((a - angle) % 360f + 360f) % 360f
            val lobe = maxOf(0f, cosd(rel)).let { it * it * it } * 9f
            val r = 12f + lobe
            pts[i * 2] = 50f + cosd(a + 90f) * r; pts[i * 2 + 1] = 26f + sind(a + 90f) * r
        }
        s.poly(pts, PANEL); s.poly(pts, PART, 1.8f)
        s.circle(50f, 26f, 2f, PART)
        // Lobe height under the cam (pointing down = +90°).
        val rel = ((0f - angle) % 360f + 360f) % 360f
        val lift = maxOf(0f, cosd(rel)).let { it * it * it } * 9f
        val gap = 3f
        val top = 38f + lift + gap
        s.rect(43f, top, 14f, 10f, STRUCT, 1.8f, 2f)       // lifter bucket
        s.line(50f, top + 10f, 50f, 84f, STRUCT, 2.4f)       // valve stem
        spring(s, 50f, top + 12f, 50f, 78f, 4, 5f, DIM)
        s.poly(floatArrayOf(42f, 84f, 58f, 84f, 54f, 88f, 46f, 88f), STRUCT) // valve head
        s.rect(43f, 38f + lift, 14f, gap, alpha(FAULT, 0.7f))
        val hit = spike(t, 0f) + spike(t, 0.5f)
        if (hit > 0f) s.circle(50f, 38f + lift, 4f + 6f * hit, alpha(WAVE, hit), 1.4f)
        waves(s, 66f, 40f, 0f, t * 2f, 0.4f + 0.6f * hit)
    }

    private fun injector(s: Sketch, t: Float) {
        // Cylinder head with injector going down into the chamber.
        s.rect(14f, 56f, 72f, 32f, PANEL); s.rect(14f, 56f, 72f, 32f, STRUCT, 1.6f)
        s.rect(26f, 62f, 48f, 26f, alpha(Palette.BG, 1f)); s.rect(26f, 62f, 48f, 26f, DIM, 1f)
        s.rect(44f, 10f, 12f, 40f, STRUCT, 1.8f, 3f)
        s.rect(46f, 50f, 8f, 10f, STRUCT, 1.6f)
        s.line(50f, 10f, 50f, 4f, STRUCT, 2f)
        val fire = spike(t, 0.15f, 0.12f)
        // Fuel spray.
        if (fire > 0f) {
            s.poly(floatArrayOf(50f, 62f, 38f, 82f, 62f, 82f), alpha(PART, fire * 0.7f))
            s.circle(56f, 30f, 3f + 4f * fire, alpha(WAVE, fire), 1.2f) // click
        }
        // Leaking seal: black combustion gas puffing past the seal, with carbon build-up.
        faultGlow(s, 50f, 55f, 7f, t)
        puffs(s, 56f, 54f, -40f, t, SOOT, 3, 22f)
        puffs(s, 44f, 54f, -140f, t + 0.3f, SOOT, 2, 18f)
        s.circle(57f, 52f, 2f, SOOT); s.circle(43f, 52f, 1.6f, SOOT)
        waves(s, 70f, 30f, -30f, t, 0.5f + 0.5f * fire)
    }

    /** Crank-slider geometry shared by the bottom-end animations. */
    private fun bottomEnd(s: Sketch, t: Float, knockGap: Boolean, slap: Boolean) {
        val angle = 360f * t * 2 - 90f
        val cx = 50f; val cy = 74f; val throwR = 11f
        val px = cx + cosd(angle) * throwR; val py = cy + sind(angle) * throwR
        val rodLen = 34f
        val dx = px - cx
        val pinY = py - kotlin.math.sqrt(rodLen * rodLen - dx * dx)
        val tilt = if (slap) -dx * 0.5f else 0f
        // Cylinder bore.
        s.line(34f, 8f, 34f, 56f, STRUCT, 2.5f); s.line(66f, 8f, 66f, 56f, STRUCT, 2.5f)
        // Piston.
        s.withTransform(deg = tilt, px = 50f, py = pinY) {
            s.rect(36f, pinY - 12f, 28f, 18f, PANEL, corner = 2f)
            s.rect(36f, pinY - 12f, 28f, 18f, PART, 1.8f, 2f)
            s.line(36f, pinY - 8f, 64f, pinY - 8f, alpha(PART, 0.6f), 1f)
        }
        s.circle(50f, pinY, 2f, PART)
        // Rod and crank.
        s.line(50f, pinY, px, py, STRUCT, 4f)
        s.circle(cx, cy, 16f, alpha(STRUCT, 0.5f), 1.2f)
        s.line(cx, cy, px, py, STRUCT, 6f)
        s.circle(cx, cy, 3f, STRUCT)
        if (knockGap) {
            val hit = spike(t, 0.25f) + spike(t, 0.75f)
            s.circle(px, py, 5.5f, FAULT, 1.6f)
            s.circle(px, py, 3f, Palette.BG)
            s.circle(px + 1.5f * hit, py, 2.4f, STRUCT)
            waves(s, 72f, 74f, 0f, t * 2f, 0.3f + 0.7f * hit, spread = 80f)
            if (hit > 0f) faultGlow(s, px, py, 7f, t)
        }
        if (slap) {
            val sideHit = spike(t, 0.0f, 0.12f) + spike(t, 0.5f, 0.12f)
            val wallX = if (tilt > 0) 34f else 66f
            if (sideHit > 0f) faultGlow(s, wallX, pinY - 3f, 4f, t)
            waves(s, if (tilt > 0) 26f else 74f, pinY - 3f, if (tilt > 0) 180f else 0f, t * 2f, 0.3f + 0.7f * sideHit)
        }
    }

    private fun rodKnock(s: Sketch, t: Float) = bottomEnd(s, t, knockGap = true, slap = false)

    private fun pistonSlap(s: Sketch, t: Float) = bottomEnd(s, t, knockGap = false, slap = true)

    private fun timingChain(s: Sketch, t: Float) {
        val cam = Wheel(50f, 20f, 12f); val crank = Wheel(50f, 80f, 8f)
        gear(s, cam.x, cam.y, cam.r, 18, 360f * t)
        gear(s, crank.x, crank.y, crank.r, 12, 360f * t * 2)
        // Tight side (right) straight with its guide.
        s.line(cam.x + cam.r + 1f, cam.y, crank.x + crank.r + 1f, crank.y, STRUCT, 2f)
        s.line(66f, 26f, 61f, 76f, DIM, 3f)
        // Slack side (left) whipping against a worn guide.
        val flap = sin(t * 2 * Math.PI.toFloat() * 3)
        val pts = FloatArray(12 * 2)
        for (i in 0 until 12) {
            val f = i / 11f
            val bow = sin(f * Math.PI.toFloat()) * (4f + 6f * flap)
            pts[i * 2] = (cam.x - cam.r - 1f) + (crank.r - cam.r) * f - bow
            pts[i * 2 + 1] = cam.y + (crank.y - cam.y) * f
        }
        s.poly(pts, STRUCT, 2f, closed = false)
        for (i in 0 until 12 step 2) s.circle(pts[i * 2], pts[i * 2 + 1], 1f, PART)
        s.line(28f, 30f, 30f, 72f, alpha(FAULT, 0.8f), 3f)
        val slapHit = maxOf(0f, flap)
        faultGlow(s, 31f, 50f, 4f + 2f * slapHit, t)
        waves(s, 22f, 50f, 180f, t, 0.3f + 0.7f * slapHit)
    }

    private fun manifoldLeak(s: Sketch, t: Float) {
        // Engine block edge with four exhaust runners merging into a downpipe.
        s.rect(4f, 14f, 22f, 72f, PANEL); s.rect(4f, 14f, 22f, 72f, STRUCT, 1.6f)
        val ys = floatArrayOf(22f, 38f, 54f, 70f)
        for (y in ys) {
            s.poly(floatArrayOf(26f, y - 4f, 26f, y + 4f, 50f, 48f + (y - 46f) * 0.25f, 50f, 42f + (y - 46f) * 0.25f), STRUCT, 1.6f)
        }
        s.rect(50f, 38f, 12f, 16f, STRUCT, 1.6f, 3f)
        s.line(62f, 46f, 92f, 64f, STRUCT, 5f)
        // Crack on the second runner, puffing in time with that cylinder.
        val firing = spike(frac(t * 2f), 0.2f, 0.18f)
        s.line(34f, 34f, 37f, 40f, FAULT, 1.5f); s.line(37f, 40f, 35f, 44f, FAULT, 1.5f)
        puffs(s, 37f, 38f, -60f, t, SOOT, 3, 24f)
        if (firing > 0f) s.circle(37f, 38f, 3f + 5f * firing, alpha(WAVE, firing), 1.3f)
        faultGlow(s, 36f, 39f, 4f, t)
        waves(s, 44f, 22f, -60f, t * 2f, 0.4f + 0.6f * firing)
    }

    private fun vacuumLeak(s: Sketch, t: Float) {
        // Cam cover with PCV valve and a hose; air whistles in through a tear.
        s.rect(8f, 56f, 84f, 20f, PANEL, corner = 6f); s.rect(8f, 56f, 84f, 20f, STRUCT, 1.6f, 6f)
        s.circle(64f, 52f, 9f, STRUCT, 1.8f)
        s.line(57f, 52f, 71f, 52f, STRUCT, 1.2f)
        s.poly(floatArrayOf(64f, 43f, 64f, 30f, 30f, 30f, 30f, 56f), STRUCT, 4f, closed = false)
        // Torn diaphragm on the PCV valve.
        s.line(60f, 49f, 63f, 52f, FAULT, 1.6f); s.line(63f, 52f, 61f, 55f, FAULT, 1.6f)
        faultGlow(s, 62f, 52f, 5f, t)
        // Air streaks being sucked in.
        for (i in 0 until 5) {
            val p = frac(t * 2f + i / 5f)
            val a = -150f + i * 25f
            val d = 26f - p * 20f
            val x = 62f + cosd(a) * d; val y = 52f + sind(a) * d
            s.line(x, y, x - cosd(a) * 3f, y - sind(a) * 3f, alpha(WAVE, p), 1.2f)
        }
        waves(s, 80f, 40f, -40f, t, 0.8f, count = 4, spread = 50f)
    }

    private fun turbo(s: Sketch, t: Float) {
        // Snail-shaped compressor housing.
        val pts = FloatArray(40 * 2)
        for (i in 0 until 40) {
            val a = i * 9f
            val r = 18f + i * 0.35f
            pts[i * 2] = 46f + cosd(a) * r; pts[i * 2 + 1] = 50f + sind(a) * r
        }
        s.poly(pts, PANEL); s.poly(pts, STRUCT, 1.8f)
        s.rect(46f, 20f, 40f, 12f, STRUCT, 1.8f) // outlet
        // Compressor wheel spinning very fast, wobbling on worn bearings.
        val wob = sin(t * 2 * Math.PI.toFloat() * 8) * 1.3f
        s.withTransform(dx = wob, dy = -wob) {
            s.circle(46f, 50f, 13f, alpha(PART, 0.15f))
            for (i in 0 until 8) {
                val a = 360f * t * 8 + i * 45f
                s.line(46f + cosd(a) * 3f, 50f + sind(a) * 3f, 46f + cosd(a + 25f) * 13f, 50f + sind(a + 25f) * 13f, PART, 1.6f)
            }
            s.circle(46f, 50f, 3f, PART)
        }
        faultGlow(s, 46f, 50f, 4f, t)
        waves(s, 76f, 70f, 30f, t * 2f, count = 4, spread = 60f)
    }

    private fun heatShield(s: Sketch, t: Float) {
        // Exhaust pipe with a thin shield above, rattling on a rusted mount.
        s.line(6f, 64f, 94f, 64f, STRUCT, 8f)
        s.line(6f, 64f, 94f, 64f, PANEL, 4f)
        val jitter = sin(t * 2 * Math.PI.toFloat() * 10) * 2.2f * (0.5f + 0.5f * pulse(t * 2))
        s.withTransform(dy = jitter, deg = jitter * 0.8f, px = 20f, py = 46f) {
            s.poly(floatArrayOf(14f, 50f, 86f, 50f, 82f, 44f, 18f, 44f), alpha(STRUCT, 0.35f))
            s.poly(floatArrayOf(14f, 50f, 86f, 50f, 82f, 44f, 18f, 44f), STRUCT, 1.5f)
            for (i in 0 until 6) s.line(24f + i * 10f, 45f, 24f + i * 10f, 49f, DIM, 1f)
        }
        s.line(20f, 30f, 20f, 46f, STRUCT, 1.5f) // good mount
        s.line(80f, 30f, 80f, 40f, STRUCT, 1.5f) // broken mount
        s.circle(80f, 43f + jitter, 2f, FAULT)
        faultGlow(s, 80f, 46f + jitter, 5f, t)
        s.line(0f, 28f, 100f, 28f, DIM, 1.2f) // car floor
        waves(s, 80f, 46f, -90f, t * 2f, 0.4f + 0.6f * pulse(t * 2))
    }

    // ---------------- Driving ----------------

    private fun wheelBearing(s: Sketch, t: Float) {
        Parts.road(s, 88f, t)
        val wob = sin(t * 2 * Math.PI.toFloat() * 3) * 0.8f
        s.withTransform(dx = wob) {
            wheel(s, 50f, 52f, 34f, 360f * t * 2)
            s.circle(50f, 52f, 13f, PANEL)
            bearing(s, 50f, 52f, 9f, 360f * t * 1, n = 10, missing = 3)
        }
        faultGlow(s, 50f, 52f, 12f, t)
        waves(s, 84f, 26f, -40f, t, 0.7f, count = 4)
        waves(s, 16f, 26f, -140f, t, 0.7f, count = 4)
    }

    private fun cvJoint(s: Sketch, t: Float) {
        // Top-down view: driveshaft from gearbox to a steered wheel on full lock.
        s.rect(4f, 40f, 14f, 22f, STRUCT, 1.6f, 3f)
        s.line(18f, 51f, 60f, 51f, STRUCT, 4f)
        s.withTransform(deg = -30f, px = 66f, py = 51f) {
            s.rect(64f, 36f, 26f, 30f, 0xFF1C1F23.toInt(), corner = 4f)
            s.rect(64f, 36f, 26f, 30f, STRUCT, 2.5f, 4f)
            for (i in 0 until 5) {
                val y = 36f + frac(t * 2f + i / 5f) * 30f
                s.line(66f, y, 88f, y, alpha(STRUCT, 0.6f), 1f)
            }
        }
        // Outer joint: ball cage, clicking once per turn.
        val click = spike(frac(t * 2f), 0.5f, 0.1f)
        s.circle(62f, 51f, 7f, PANEL); s.circle(62f, 51f, 7f, PART, 1.6f)
        for (i in 0 until 6) {
            val a = 360f * t * 2 + i * 60f
            s.circle(62f + cosd(a) * 4.5f, 51f + sind(a) * 4.5f, 1.1f, if (i == 0) FAULT else WAVE)
        }
        if (click > 0f) s.circle(62f, 51f, 9f + 8f * click, alpha(WAVE, click), 1.4f)
        faultGlow(s, 62f, 51f, 8f, t)
        waves(s, 62f, 34f, -90f, t * 2f, 0.3f + 0.7f * click)
    }

    /** Brake disc with caliper on top. */
    private fun discAndCaliper(s: Sketch, t: Float, scored: Boolean) {
        val angle = 360f * t * 2
        s.circle(46f, 56f, 32f, PANEL)
        s.circle(46f, 56f, 32f, STRUCT, 2f)
        s.circle(46f, 56f, 14f, STRUCT, 1.5f)
        for (i in 0 until 5) {
            val a = angle + i * 72f
            s.circle(46f + cosd(a) * 9f, 56f + sind(a) * 9f, 1.4f, STRUCT)
        }
        if (scored) for (r in listOf(19f, 23f, 27f)) s.circle(46f, 56f, r, alpha(FAULT, 0.7f), 0.9f)
        else for (i in 0 until 6) {
            val a = angle * 0.5f + i * 60f
            s.line(46f + cosd(a) * 18f, 56f + sind(a) * 18f, 46f + cosd(a) * 30f, 56f + sind(a) * 30f, alpha(STRUCT, 0.35f), 1f)
        }
        // Caliper and pad over the top of the disc.
        s.rect(30f, 14f, 34f, 16f, PART, corner = 4f)
        s.rect(33f, 28f, 28f, 4f, STRUCT)
    }

    private fun brakePad(s: Sketch, t: Float) {
        discAndCaliper(s, t, scored = false)
        // Wear indicator tab scraping the disc.
        s.line(60f, 30f, 63f, 36f, FAULT, 2f)
        faultGlow(s, 62f, 34f, 4f, t)
        waves(s, 70f, 20f, -45f, t * 2f, count = 4, spread = 50f)
    }

    private fun brakeDisc(s: Sketch, t: Float) {
        discAndCaliper(s, t, scored = true)
        s.rect(33f, 28f, 28f, 4f, FAULT) // pad worn to metal
        sparks(s, 60f, 32f, -20f, t, 6)
        sparks(s, 34f, 32f, -160f, t + 0.4f, 4)
        faultGlow(s, 47f, 31f, 6f, t)
        waves(s, 47f, 12f, -90f, t * 2f)
    }

    private fun suspension(s: Sketch, t: Float) {
        // Wheel riding over a bump; worn drop link knocks at the top of travel.
        val p = frac(t)
        val bump = if (p in 0.3f..0.55f) sin((p - 0.3f) / 0.25f * Math.PI.toFloat()) * 10f else 0f
        s.poly(floatArrayOf(0f, 92f, 34f, 92f, 42f, 84f, 52f, 84f, 60f, 92f, 100f, 92f), DIM, 1.5f, closed = false)
        val wy = 66f - bump
        wheel(s, 50f, wy, 20f, 360f * t)
        // Strut and spring.
        s.line(50f, wy, 50f, 10f, STRUCT, 3f)
        spring(s, 50f, wy - 22f, 50f, 14f, 5, 6f, PART)
        // Drop link to anti-roll bar.
        s.line(66f, wy - 8f, 80f, 24f, STRUCT, 2.5f)
        s.line(80f, 24f, 98f, 24f, STRUCT, 3f)
        val knock = spike(p, 0.42f, 0.07f)
        s.circle(80f, 24f, 3f, FAULT)
        if (knock > 0f) s.circle(80f, 24f, 4f + 10f * knock, alpha(WAVE, knock), 1.5f)
        faultGlow(s, 80f, 24f, 4.5f, t)
        waves(s, 84f, 16f, -60f, t, 0.3f + 0.7f * knock)
    }

    private fun steeringRack(s: Sketch, t: Float) {
        // Top-down: rack across the car, tie rods out to both wheels.
        val shift = sin(t * 2 * Math.PI.toFloat()) * 4f
        val knock = maxOf(spike(t, 0.25f), spike(t, 0.75f))
        s.rect(26f, 46f, 48f, 10f, PANEL, corner = 4f); s.rect(26f, 46f, 48f, 10f, STRUCT, 1.6f, 4f)
        s.line(26f + shift - 6f, 51f, 74f + shift + 6f, 51f, STRUCT, 3f)
        s.line(20f + shift, 51f, 12f, 40f, STRUCT, 2.5f)
        s.line(80f + shift, 51f, 88f, 40f, STRUCT, 2.5f)
        val steer = shift * 3f
        s.withTransform(deg = steer, px = 12f, py = 34f) { s.rect(4f, 20f, 14f, 28f, STRUCT, 2.5f, 3f) }
        s.withTransform(deg = steer, px = 88f, py = 34f) { s.rect(82f, 20f, 14f, 28f, STRUCT, 2.5f, 3f) }
        // Column and wheel.
        s.line(50f, 56f, 50f, 78f, STRUCT, 2f)
        s.withTransform(deg = steer * 2f, px = 50f, py = 86f) { s.circle(50f, 86f, 9f, STRUCT, 2f); s.line(41f, 86f, 59f, 86f, STRUCT, 1.5f) }
        // Worn rack bush.
        s.rect(26f, 44f, 6f, 14f, FAULT, corner = 2f)
        if (knock > 0f) s.circle(29f, 51f, 4f + 10f * knock, alpha(WAVE, knock), 1.5f)
        faultGlow(s, 29f, 51f, 6f, t)
        waves(s, 29f, 38f, -90f, t, 0.3f + 0.7f * knock)
    }

    private fun gearbox(s: Sketch, t: Float) {
        s.rect(8f, 14f, 84f, 72f, PANEL, corner = 8f); s.rect(8f, 14f, 84f, 72f, STRUCT, 1.6f, 8f)
        gear(s, 36f, 50f, 20f, 20, 360f * t)
        gear(s, 66f, 50f, 11f, 11, -360f * t * (20f / 11f) + 16f)
        bearing(s, 36f, 50f, 5f, 360f * t, n = 6, missing = 1)
        faultGlow(s, 36f, 50f, 7f, t)
        s.rect(10f, 86f, 80f, 6f, alpha(FLUID, 0.25f)) // low oil
        waves(s, 52f, 22f, -90f, t * 2f, count = 4, spread = 60f)
    }

    private fun releaseBearing(s: Sketch, t: Float) {
        // Clutch pedal pushed and released.
        val press = pulse(t)
        s.withTransform(deg = press * 25f, px = 14f, py = 14f) {
            s.line(14f, 14f, 14f, 40f, STRUCT, 2.5f); s.rect(8f, 40f, 12f, 4f, STRUCT)
        }
        // Pressure plate fingers and the release bearing sliding onto them.
        s.line(70f, 18f, 70f, 82f, STRUCT, 3f)
        for (i in 0 until 5) s.line(70f, 30f + i * 10f, 62f, 44f + i * 3f, alpha(STRUCT, 0.6f), 1.3f)
        s.line(26f, 50f, 96f, 50f, DIM, 2.5f) // input shaft
        val bx = 40f + press * 16f
        s.rect(bx, 40f, 10f, 20f, PART, corner = 2f)
        bearing(s, bx + 5f, 50f, 5f, 360f * t * 3, n = 6, missing = 0)
        if (press > 0.6f) {
            faultGlow(s, bx + 5f, 50f, 7f, t)
            waves(s, bx + 5f, 34f, -90f, t * 2f, press)
        }
    }

    private fun exhaustBlow(s: Sketch, t: Float) {
        // Underneath: pipe running back to a silencer, with a hole before it.
        s.line(4f, 40f, 40f, 40f, STRUCT, 7f)
        s.line(40f, 40f, 58f, 56f, STRUCT, 7f)
        s.rect(58f, 46f, 32f, 20f, STRUCT, 1.8f, 8f)
        s.line(90f, 56f, 98f, 56f, STRUCT, 5f)
        val pulseNow = pulse(t * 3)
        // Gas flow pulses along the pipe.
        for (i in 0 until 4) {
            val p = frac(t * 3f + i / 4f)
            s.circle(4f + p * 36f, 40f, 1.2f, alpha(SOOT, 1f - p))
        }
        s.circle(28f, 37f, 2.4f, FAULT)
        puffs(s, 28f, 35f, -90f, t * 2f, SOOT, 4, 26f)
        faultGlow(s, 28f, 37f, 5f, t)
        waves(s, 28f, 20f, -90f, t * 2f, 0.4f + 0.6f * pulseNow)
        s.circle(98f, 56f, 1f + 3f * pulseNow, alpha(SOOT, 0.6f))
    }

    // ---------------- Starting ----------------

    private fun starter(s: Sketch, t: Float) {
        // Flywheel ring gear and starter pinion sliding in to mesh — grinding.
        gear(s, 34f, 50f, 28f, 36, 360f * t * 0.5f, STRUCT)
        val engage = (pulse(t) * 1.4f).coerceAtMost(1f)
        val px = 77f - engage * 8f
        s.rect(px + 6f, 41f, 16f, 18f, PANEL, corner = 4f); s.rect(px + 6f, 41f, 16f, 18f, PART, 1.6f, 4f)
        gear(s, px, 50f, 7f, 9, -360f * t * 4)
        if (engage > 0.7f) {
            sparks(s, px - 7f, 50f, 180f, t, 6)
            faultGlow(s, px - 7f, 50f, 5f, t)
            waves(s, px - 7f, 32f, -90f, t * 2f, engage)
        }
    }

    private fun battery(s: Sketch, t: Float) {
        s.rect(20f, 36f, 60f, 44f, PANEL, corner = 4f); s.rect(20f, 36f, 60f, 44f, STRUCT, 1.8f, 4f)
        s.rect(30f, 28f, 10f, 8f, STRUCT); s.rect(60f, 28f, 10f, 8f, STRUCT)
        s.line(32f, 22f, 38f, 22f, WAVE, 1.5f); s.line(62f, 22f, 68f, 22f, WAVE, 1.5f); s.line(65f, 19f, 65f, 25f, WAVE, 1.5f)
        // Charge bar sagging each time the starter tries.
        val tries = frac(t * 3f)
        val charge = 0.35f - 0.25f * Parts.spike(tries, 0.2f, 0.2f)
        s.rect(26f, 66f, 48f * charge, 8f, if (charge < 0.2f) FAULT else PART, corner = 2f)
        s.rect(26f, 66f, 48f, 8f, STRUCT, 1f, 2f)
        // Crusty terminal.
        for (i in 0 until 5) s.circle(61f + i * 2f, 34f - (i % 2) * 2f, 1.2f, alpha(WAVE, 0.7f))
        faultGlow(s, 65f, 32f, 6f, t)
        // Rapid solenoid clicks.
        val click = spike(tries, 0.2f, 0.1f)
        if (click > 0f) s.circle(50f, 50f, 4f + 8f * click, alpha(WAVE, click), 1.5f)
        waves(s, 50f, 48f, -90f, tries, click)
    }

    private fun dmf(s: Sketch, t: Float) {
        // Two halves of a dual-mass flywheel joined by arc springs; inner half knocks about.
        s.circle(50f, 50f, 40f, PANEL); s.circle(50f, 50f, 40f, STRUCT, 2f)
        s.circle(50f, 50f, 36f, alpha(STRUCT, 0.5f), 1f)
        val jitter = sin(t * 2 * Math.PI.toFloat() * 6) * 8f
        for (i in 0 until 2) {
            val base = 360f * t + i * 180f
            for (k in 0 until 6) {
                val a1 = base + 20f + k * 22f + jitter * (k / 6f)
                val a2 = a1 + 11f
                s.line(50f + cosd(a1) * 30f, 50f + sind(a1) * 30f, 50f + cosd(a2) * 26f, 50f + sind(a2) * 26f, FAULT, 1.4f)
            }
        }
        s.withTransform(deg = 360f * t + jitter, px = 50f, py = 50f) {
            s.circle(50f, 50f, 18f, PART, 2f)
            for (i in 0 until 4) {
                val a = i * 90f
                s.line(50f + cosd(a) * 6f, 50f + sind(a) * 6f, 50f + cosd(a) * 22f, 50f + sind(a) * 22f, PART, 2f)
            }
        }
        val knock = maxOf(0f, sin(t * 2 * Math.PI.toFloat() * 6))
        faultGlow(s, 50f, 22f, 4f, t)
        waves(s, 50f, 8f, -90f, t * 3f, 0.3f + 0.7f * knock)
    }

    // ---------------- Fallback ----------------

    private fun other(s: Sketch, t: Float) {
        for (i in 0 until 4) {
            val p = frac(t + i / 4f)
            s.circle(50f, 50f, 6f + p * 38f, alpha(WAVE, 1f - p), 1.4f)
        }
        s.circle(50f, 50f, 8f + 2f * pulse(t * 2), FAULT)
        s.circle(50f, 50f, 3f, PART)
        // Crosshair ticks: "the sound is coming from about here".
        for (a in listOf(0f, 90f, 180f, 270f)) {
            s.line(50f + cosd(a) * 14f, 50f + sind(a) * 14f, 50f + cosd(a) * 20f, 50f + sind(a) * 20f, STRUCT, 1.6f)
        }
    }
}
