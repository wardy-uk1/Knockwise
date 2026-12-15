# Knockwise v1.2: Fault Animations, Design

Date: 2026-12-15 · Owner: Alan Ward

## Intent
Each likely cause on a result shows a small looping animation of that fault. Tapping it opens a full-screen view that explains:
- what the fault looks like
- where it is on the car
- why it makes that noise
- how to check it.

Seeing a wobbling pulley beside "Tensioner or idler pulley bearing" makes the result something you can act on.

## Alan's choices
- **Source:** built-in animated diagrams drawn by the app. They work offline, have a consistent look, and are free to use.
- **Layout:** a small looping thumbnail beside each cause; tap to enlarge.
- **Content:** the fault motion, the location on the car, why it makes that noise, and how to check it.
- **Scope:** all 27 types below, plus a fallback.

## Fault types (27 + OTHER)
**Engine bay:**
1. BELT_SLIP
2. PULLEY_BEARING (tensioner or idler)
3. ALTERNATOR_BEARING
4. WATER_PUMP_BEARING
5. AC_CLUTCH
6. PS_PUMP_WHINE
7. LIFTER_TICK
8. INJECTOR_TICK
9. ROD_KNOCK
10. PISTON_SLAP
11. TIMING_CHAIN
12. EXHAUST_MANIFOLD_LEAK
13. VACUUM_LEAK (including PCV)
14. TURBO_WHINE
15. HEAT_SHIELD

**Driving:**
1. WHEEL_BEARING
2. CV_JOINT
3. BRAKE_PAD_SQUEAL
4. BRAKE_DISC_GRIND
5. SUSPENSION_CLUNK
6. STEERING_RACK
7. GEARBOX_WHINE
8. CLUTCH_RELEASE_BEARING
9. EXHAUST_BLOW

**Starting:**
1. STARTER_MOTOR
2. WEAK_BATTERY
3. DMF_RATTLE

**Fallback:** OTHER shows a generic pulsing sound-source graphic at the area of the car you named in your answers, or at the engine.

## Behaviour
- Gemini's schema adds `faultType` (an enum of the names above) to each cause, and the prompt asks it to choose the closest type.
- Causes with no type or an unknown one, including all v1.0/v1.1 saved results, are classified by keyword matching on the name and reason (`FaultMatcher`).
- `FaultCatalog` gives each type:
  - a title
  - an area of the car
  - a short "Why it sounds like this" line
  - a short "How to check it" line, including a safety note where it matters (engine off, belt removal, car on axle stands).
- **Result card:** a 72 dp looping thumbnail sits to the left of the cause name. Tapping it opens a full-screen dialog with:
  - the large animation
  - "Where it is": a generic top-down car outline with the area highlighted, plus a note that it's approximate
  - "Why it sounds like this"
  - "How to check it"
  - a Close button.
- Style: amber parts, grey structure, red highlights on the faulty bit, white sound-wave arcs, on a dark background.

## Builder calls (Claude's)
- The animations are pure functions `draw(sketch, t)` over a small `Sketch` drawing interface in a 100×100 virtual canvas, with `t` running 0..1 in a loop.
- `ComposeSketch` (DrawScope) renders them in the app. `AwtSketch` (Java2D) renders them in JVM tests, so every animation can be exported to a GIF and checked visually before release.
- Unit tests cover:
  - matcher mappings
  - catalogue completeness
  - every type drawing without errors, with frames that change over time
  - parser and schema support for `faultType`.

## Non-goals
- No per-model engine layouts; the location is approximate.
- No video or photos.
- Follow-up chat and spectrogram-to-Gemini move to v1.3.
