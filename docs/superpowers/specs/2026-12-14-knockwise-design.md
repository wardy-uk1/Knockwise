# Knockwise — Car Sound Diagnosis App — Design

Name: **Knockwise** (Alan's choice) · repo: wardy-uk1/Knockwise
Date: 2026-12-14 · Owner: Alan Ward

## Intent
A personal Android app for DIY car fixing. Record a noise the car is making; an AI listens and says what it most likely is, how serious it is, and what to check next. Sound alone can't confirm a fault, so the app narrows it down and points to the next check rather than giving a verdict.

## Goals
- Works on any car (no make/model setup).
- Covers engine bay, driving noises, starting problems, and everything else (rattles, gearbox whine).
- Result = ranked likely causes with confidence, severity (green / amber / red), and 2–3 next checks.
- Saved history: replay and compare recordings over time.
- Usable in the garage: dark theme, big targets, readable at arm's length.

## Non-goals
- No Play Store release, accounts, backend or payments (personal use).
- No OBD/FORScan link and no make/model database (could come later).
- No on-device ML model.

## Anti-goals
- Never sound certain when it isn't — low confidence must be shown as low.
- Never say "safe to drive" for brake, steering, wheel-bearing or oil-pressure type noises without a red/amber caution.

## Decisions (Alan's)
- AI: **Google Gemini**, raw audio sent directly.
- Generic, any car.
- Personal use: user pastes their own Gemini API key.
- Look: clean dark "garage tool" Material design.
- Guided questions before each recording.

## Approaches considered
| Approach | Trade-off | Outcome |
|---|---|---|
| Gemini, raw audio | Cheap, free tier, native audio input | **Picked** |
| OpenAI audio models | Good, but every clip costs | Rejected |
| Hybrid: on-phone spectrogram + rhythm analysis + Gemini | More accurate on ticks/knocks, ~1 week extra | Deferred; code structured so it can be added |

## How it works
1. **Home** — big Record button, recent recordings list below.
2. **Guided questions** (tap chips, all skippable):
   - Where: engine bay / wheel area / under car / inside cabin / not sure
   - When: idle / revving / driving / braking / turning / cold start / starting
   - Changes with: engine speed / road speed / neither / not sure
   - Optional free-text note ("only when warm", car model if they want to add it)
3. **Record** — 10–20 s suggested, 30 s max, live level meter, countdown, retry.
4. **Analyse** — send audio + answers to Gemini; spinner; handles offline/errors with a retry and keeps the clip.
5. **Result** — severity banner (green: monitor / amber: get it checked soon / red: stop driving), ranked causes with confidence bars and a one-line "why it sounds like this", next checks list, playback.
6. **History** — list with date, short title, severity colour; open any to replay; select two to compare (play back to back, results side by side).
7. **Settings** — API key, model name (editable so it can follow Gemini updates), clip length.

## Builder calls (Claude's — check these)
- Kotlin + Jetpack Compose, Material 3 dark theme, min Android 8 (API 26).
- Audio: mono AAC (.m4a), 16 kHz+ via MediaRecorder; sent inline to the Gemini API.
- Gemini asked for structured JSON output (fixed schema: causes[name, confidence, reason], severity, nextChecks[], summary) so results render reliably.
- Prompt tells the model to reflect uncertainty and apply the anti-goal safety rules; app also forces amber minimum for brake/steering/bearing/oil-related causes.
- Storage: Room database for results, clips in app-private storage.
- API key stored encrypted with Android Keystore.
- Short disclaimer on the result screen: a guide, not a mechanic's diagnosis.
- Repo: wardy-uk1/Knockwise on GitHub, like the other projects.

## Left to the builder
Exact prompt wording, icon, colours within the dark theme, error copy.

## Later ideas
Hybrid spectrogram step; car profiles shared with ServiceBook/PSA Scan; OBD live RPM overlay.
