# Knockwise v1.2 Fault Animations Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Each likely cause shows a looping fault animation. Tapping it opens a full-screen view with the animation, the location on the car, why it sounds like this, and how to check it.

**Architecture:**
- `fault/` holds pure Kotlin code:
  - `FaultType`
  - `FaultCatalog` (texts and area)
  - `FaultMatcher` (keyword fallback)
  - `Sketch` (drawing interface over a 100×100 virtual canvas)
  - `FaultAnimations` (`draw(type, sketch, t)`)
  - `LocationMap` (car outline plus area highlight)
- In the app, `ComposeSketch` adapts DrawScope to `Sketch`. In the tests, `AwtSketch` adapts Graphics2D, so frames can be exported to PNG/GIF for visual checks.

**Tech Stack:** as v1.1.

**Spec:** `docs/superpowers/specs/2026-12-15-knockwise-v1.2-fault-animations-design.md`

## Global Constraints
- 27 fault types plus OTHER, named exactly as in the spec.
- The `Cause` model gains `faultType: FaultType? = null`, so old stored JSON still decodes.
- Animation loop: `t` runs 0..1. All drawing stays within the 100×100 virtual box.
- Colours:
  - background #0F1113
  - structure #90A4AE
  - parts #FFB300
  - fault #E53935
  - sound waves #ECEFF1
- Exact copy: "Why it sounds like this", "How to check it", "Where it is", "Location is approximate — layouts vary between cars.", "Close".
- versionCode 3, versionName "1.2".

## Review Focus
1. **Old results (v1.0/1.1) with no faultType** still show sensible animations through the matcher, not all OTHER.
2. **Gemini returns an unknown or lower-case faultType string:** the parser falls back to the matcher and doesn't fail the whole result.
3. **Many causes on screen:** five thumbnails animating at once must not lag. One shared infinite transition per card, with no allocation-heavy drawing.
4. **Small screens / large font:** the thumbnail must not squash the cause title, and the detail dialog must scroll.
5. **The OTHER fallback** for a wheel-area answer highlights the wheels, not the engine.

---

### Task 1: Fault model, catalogue, matcher, parser/schema/prompt
**Files:** Create `fault/FaultType.kt`, `fault/FaultCatalog.kt`, `fault/FaultMatcher.kt`; Modify `model/Diagnosis.kt`, `ai/DiagnosisParser.kt`, `ai/GeminiDiagnosisService.kt`, `ai/PromptBuilder.kt`; Test `fault/FaultMatcherTest.kt`, `fault/FaultCatalogTest.kt`, additions to the parser, service and prompt tests.

**Interfaces — Produces:**
- `enum class FaultType` (27 + OTHER)
- `enum class CarArea { BELT_SIDE, ENGINE_TOP, ENGINE_LOWER, EXHAUST_MANIFOLD, GEARBOX, BATTERY, STEERING, FRONT_WHEELS, SUSPENSION, UNDERBODY }`
- `data class FaultInfo(val title: String, val area: CarArea, val why: String, val check: String)`
- `FaultCatalog.info(type): FaultInfo`
- `FaultMatcher.match(name: String, reason: String = ""): FaultType`
- `fun Cause.resolvedType(): FaultType`: the stored type if not null and not OTHER, otherwise the matcher.
- `FaultCatalog.areaFor(type, where: Where?)`: for OTHER, maps the user's Where answer (WHEEL_AREA → FRONT_WHEELS, UNDER_CAR → UNDERBODY, CABIN → STEERING, otherwise ENGINE_TOP).

- [ ] Tests:
  - Matcher maps the three causes from Alan's screenshot:
    - "Auxiliary drive belt tensioner or idler pulley bearing" → PULLEY_BEARING
    - "Worn or misaligned auxiliary drive belt" → BELT_SLIP
    - "Torn PCV valve diaphragm in the cam cover" → VACUUM_LEAK
  - Matcher maps one example for each type, and unknown text → OTHER.
  - The catalogue is complete, with no blank strings.
  - The parser reads a valid `faultType`; an unknown string → matcher; it's missing → null.
  - The schema lists every enum name.
  - The prompt mentions faultType.
  - OTHER + WHEEL_AREA → FRONT_WHEELS.
- [ ] RED → implement → GREEN → commit "fault types, catalogue and matcher".

### Task 2: Sketch, parts and all 28 animations
**Files:** Create `fault/Sketch.kt`, `fault/Parts.kt`, `fault/FaultAnimations.kt`, `fault/LocationMap.kt`; Test `fault/FaultAnimationsTest.kt` (uses a RecordingSketch that counts operations and fingerprints them) and `fault/AwtSketch.kt` (test-only), plus `fault/PreviewExport.kt` (runs only when `-Dknockwise.preview=dir` is set).

**Interfaces — Produces:**
- `interface Sketch`:
  - `line`, `circle`, `rect`, `poly`, `arc`
  - `withTransform(dx, dy, deg, px, py, block)`
  - all in virtual units, with ARGB Int colours.
- `object FaultAnimations { fun draw(type: FaultType, s: Sketch, t: Float); fun loopMillis(type): Int }`
- `object LocationMap { fun draw(s: Sketch, area: CarArea, t: Float) }`

- [ ] Tests:
  - Every type draws at t = 0, 0.25, 0.5 and 0.75 without errors and with at least 10 operations.
  - Fingerprints differ between at least two of those t values for each type, so the drawing really animates.
  - Every operation stays within −5..105 virtual units.
  - LocationMap works for every area.
- [ ] RED → implement → GREEN.
- [ ] Export GIFs and a contact sheet; inspect them visually and fix anything unclear.
- [ ] Commit "fault animations".

### Task 3: App UI
**Files:** Create `ui/fault/ComposeSketch.kt`, `ui/fault/FaultThumb.kt`, `ui/fault/FaultDetailDialog.kt`; Modify `ui/result/ResultScreen.kt`

- [ ] Thumbnail: 72 dp, rounded dark box, with one `rememberInfiniteTransition` per thumbnail.
- [ ] Card layout: Row(thumbnail, Column(title row, bar, reason)).
- [ ] Dialog: full screen, scrollable, using the exact copy.
- [ ] `assembleDebug` and the full suite are green → commit "fault animations in results".

### Task 4: Release prep
- [ ] Version 1.2 (code 3), release notes, README; tests + lint + assembleRelease → commit "v1.2".
