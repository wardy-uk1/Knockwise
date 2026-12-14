# Knockwise Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** A personal Android app that records a car noise, asks a few guided questions, sends both to Gemini, and shows ranked causes, severity and next checks, with a saved history you can compare.

**Architecture:** Single-module Kotlin/Compose app. Pure logic (prompt, parsing, safety floor) lives in plain Kotlin classes with JVM unit tests. Gemini is called over its REST `generateContent` endpoint with OkHttp behind a `DiagnosisService` interface. Room stores results and clips go in app-private storage. One ViewModel per screen and a single NavHost.

**Tech Stack:** Kotlin 2.x, Jetpack Compose + Material 3, Navigation-Compose, Room, DataStore, OkHttp + kotlinx.serialization, JUnit 4, MockWebServer, Robolectric (Room/Keystore tests), Turbine for flows.

**Spec:** `docs/superpowers/specs/2026-12-14-knockwise-design.md`

## Global Constraints

- Package `com.wardy.knockwise`, app name "Knockwise", repo `wardy-uk1/Knockwise`.
- minSdk 26 (Android 8), target/compile latest stable.
- Dark Material 3 theme only; touch targets ≥ 56dp; body text ≥ 16sp ("readable at arm's length").
- Audio: mono AAC in `.m4a`, sample rate ≥ 16 kHz, suggested 10–20 s, hard stop at 30 s.
- Gemini model name is a user setting; default `gemini-2.5-flash` (check it's still current when doing Task 4 and update the default if not).
- Severity is exactly three levels: GREEN "Monitor it", AMBER "Get it checked soon", RED "Stop driving".
- Safety floor: any cause mentioning brake, steering, wheel bearing / hub, or oil pressure → severity at least AMBER.
- Result screen always shows: "A guide, not a mechanic's diagnosis."
- No backend, no accounts, no analytics. API key stored encrypted via Android Keystore.

## Review Focus

1. **No API key set** → Record still works, but Analyse goes to Settings with the message "Add your Gemini API key first" and the clip is kept.
2. **Offline / timeout / 5xx** → the clip and answers are saved as an "unanalysed" history entry with a Retry button, and nothing is lost.
3. **Bad key (400/401/403)** → the message "Gemini rejected the API key — check it in Settings", not a generic error.
4. **Model returns malformed or partial JSON** → the parser returns a failure and the UI says "Couldn't read the result — try again", with no crash.
5. **Recording under 3 s or mic permission denied** → too-short clips are rejected with "Record at least 3 seconds"; a permission denial shows a rationale and a button to open settings.

---

## File Structure

```
app/src/main/java/com/wardy/knockwise/
  model/Diagnosis.kt          Severity, Cause, Diagnosis
  model/RecordingContext.kt   Where, When, ChangesWith enums + RecordingContext
  ai/PromptBuilder.kt         builds the text prompt from RecordingContext
  ai/DiagnosisParser.kt       JSON -> Diagnosis (sort, clamp, validate)
  ai/SafetyRules.kt           severity floor
  ai/DiagnosisService.kt      interface + DiagnosisError
  ai/GeminiDiagnosisService.kt OkHttp implementation + response schema
  data/ApiKeyStore.kt         Keystore-encrypted key in DataStore
  data/SettingsRepository.kt  model name, clip length
  data/db/RecordingEntity.kt, RecordingDao.kt, AppDatabase.kt, Converters.kt
  data/RecordingRepository.kt save/analyse/retry/list/delete
  audio/AudioRecorder.kt      MediaRecorder wrapper + level flow
  audio/AudioPlayer.kt        MediaPlayer wrapper
  ui/theme/*                  dark garage theme
  ui/home, ui/questions, ui/record, ui/result, ui/history, ui/compare, ui/settings
  ui/KnockwiseNavHost.kt, MainActivity.kt, KnockwiseApp.kt (manual DI container)
app/src/test/...              JVM + Robolectric tests mirroring the above
```

---

### Task 1: Project skeleton + domain models

**Files:**
- Create: Gradle files (`settings.gradle.kts`, `build.gradle.kts`, `app/build.gradle.kts`, `gradle/libs.versions.toml`), `AndroidManifest.xml` (RECORD_AUDIO, INTERNET), `MainActivity.kt` (shows "Knockwise" text), `model/Diagnosis.kt`, `model/RecordingContext.kt`, `.gitignore`, `README.md`
- Test: `model/RecordingContextTest.kt`

**Interfaces — Produces:**
- `enum class Severity { GREEN, AMBER, RED }` with `val label: String` holding the exact Global Constraints labels
- `data class Cause(val name: String, val confidence: Float, val reason: String)`
- `data class Diagnosis(val summary: String, val severity: Severity, val causes: List<Cause>, val nextChecks: List<String>)`
- `enum class Where { ENGINE_BAY, WHEEL_AREA, UNDER_CAR, CABIN, NOT_SURE }`, `enum class When { IDLE, REVVING, DRIVING, BRAKING, TURNING, COLD_START, STARTING }`, `enum class ChangesWith { ENGINE_SPEED, ROAD_SPEED, NEITHER, NOT_SURE }`
- `data class RecordingContext(val where: Where?, val whenHeard: Set<When>, val changesWith: ChangesWith?, val note: String)` + `fun describe(): List<String>` (human-readable lines, skipped answers omitted)

- [ ] Step 1: Write the test `describe_omitsSkippedAnswers`: `RecordingContext(null, emptySet(), null, "").describe()` == `emptyList()`; and `describe_listsAnswers`: Where.ENGINE_BAY + {IDLE, COLD_START} + ENGINE_SPEED + "only when warm" → contains "Location: engine bay", "Heard when: idle, cold start", "Changes with: engine speed", "Note: only when warm".
- [ ] Step 2: `./gradlew testDebugUnitTest` → FAIL (unresolved reference).
- [ ] Step 3: Implement the models and the skeleton.
- [ ] Step 4: `./gradlew testDebugUnitTest assembleDebug` → PASS, APK builds.
- [ ] Step 5: `git init`, commit "skeleton and domain models".

### Task 2: PromptBuilder + SafetyRules

**Files:** Create `ai/PromptBuilder.kt`, `ai/SafetyRules.kt`; Test `ai/PromptBuilderTest.kt`, `ai/SafetyRulesTest.kt`

**Interfaces:**
- Consumes: Task 1 models
- Produces: `object PromptBuilder { fun build(ctx: RecordingContext): String }`, `object SafetyRules { fun applyFloor(d: Diagnosis): Diagnosis }`

- [ ] Step 1: Tests:
  - `build_includesContextLines` — the output contains every `ctx.describe()` line.
  - `build_withNoAnswers_saysNoContext` — contains "No extra context given".
  - `build_includesUncertaintyAndSafetyInstructions` — contains "If unsure, give low confidence" and "brake, steering, wheel bearing or oil pressure".
  - `applyFloor_raisesGreenBrakeToAmber` — cause "Worn brake pads", GREEN → AMBER.
  - `applyFloor_keepsRed` — RED stays RED.
  - `applyFloor_caseInsensitive` — "WHEEL BEARING noise" → AMBER.
  - `applyFloor_leavesUnrelatedGreen` — "Loose heat shield" stays GREEN.
  - Keyword list: `brake`, `steering`, `wheel bearing`, `hub bearing`, `oil pressure`.
- [ ] Step 2: Run → FAIL.
- [ ] Step 3: Implement. The prompt: a mechanic role; listen to the attached clip; use the context; return 1–5 causes ranked; confidence 0–1; 2–3 practical next checks a DIYer can do; severity rules; reflect uncertainty.
- [ ] Step 4: Run → PASS.
- [ ] Step 5: Commit "prompt builder and safety floor".

### Task 3: DiagnosisParser

**Files:** Create `ai/DiagnosisParser.kt`; Test `ai/DiagnosisParserTest.kt`

**Interfaces — Produces:** `object DiagnosisParser { fun parse(json: String): Result<Diagnosis> }`. The JSON shape is `{"summary":String,"severity":"GREEN|AMBER|RED","causes":[{"name","confidence","reason"}],"nextChecks":[String]}`.

- [ ] Step 1: Tests:
  - `parse_valid` — fields map correctly.
  - `parse_sortsCausesByConfidenceDesc`.
  - `parse_clampsConfidence` — 1.4 → 1.0, -0.2 → 0.0.
  - `parse_unknownSeverity_defaultsAmber`.
  - `parse_malformed_isFailure` — `"{\"summary\":"` → `isFailure`.
  - `parse_noCauses_isFailure`.
  - `parse_ignoresUnknownFields`.
  - `parse_stripsCodeFences` — input wrapped in ```json fences still parses.
- [ ] Step 2: Run → FAIL.
- [ ] Step 3: Implement with kotlinx.serialization (`ignoreUnknownKeys = true`), then run `SafetyRules.applyFloor` on the result.
- [ ] Step 4: Run → PASS.
- [ ] Step 5: Commit "diagnosis parser".

### Task 4: GeminiDiagnosisService

**Files:** Create `ai/DiagnosisService.kt`, `ai/GeminiDiagnosisService.kt`; Test `ai/GeminiDiagnosisServiceTest.kt` (MockWebServer)

**Interfaces:**
- Produces:
  - `sealed class DiagnosisError : Exception { NoApiKey; BadApiKey; Network; Server(code: Int); Unreadable }`
  - `interface DiagnosisService { suspend fun diagnose(audio: ByteArray, mimeType: String, ctx: RecordingContext): Result<Diagnosis> }`
  - `class GeminiDiagnosisService(client: OkHttpClient, baseUrl: String = "https://generativelanguage.googleapis.com/", apiKey: suspend () -> String?, modelName: suspend () -> String) : DiagnosisService`
- Request: `POST v1beta/models/{model}:generateContent`, header `x-goog-api-key`. The body `contents[0].parts` holds `[{text: prompt}, {inline_data:{mime_type:"audio/aac" or "audio/mp4", data: base64}}]`, and `generationConfig` has `responseMimeType:"application/json"` and a `responseSchema` matching Task 3. Read `candidates[0].content.parts[0].text` and pass it to `DiagnosisParser`.

- [ ] Step 1: Tests:
  - `diagnose_success` — enqueue a valid response → `Result.success`, and the recorded request path contains `models/test-model:generateContent`, has the key header, and its body contains `inline_data` and `responseSchema`.
  - `nullKey_returnsNoApiKey_withoutRequest` — `requestCount == 0`.
  - `403_returnsBadApiKey`, `400_withApiKeyInvalid_returnsBadApiKey`.
  - `500_returnsServer`.
  - `timeout_returnsNetwork` — use `SocketPolicy.NO_RESPONSE` with a short timeout.
  - `garbageText_returnsUnreadable`.
- [ ] Step 2: Run → FAIL.
- [ ] Step 3: Implement. Timeouts: connect 15 s, read 60 s.
- [ ] Step 4: Run → PASS.
- [ ] Step 5: Manual check with Alan's real key, run once via a small instrumented or debug-screen call on a sample clip in `app/src/debug/assets/sample.m4a`; confirm a real JSON result comes back. Update the default model name if the API reports it as unknown.
- [ ] Step 6: Commit "gemini service".

### Task 5: Settings + encrypted API key

**Files:** Create `data/ApiKeyStore.kt`, `data/SettingsRepository.kt`; Test `data/SettingsRepositoryTest.kt` (Robolectric), `data/ApiKeyStoreTest.kt` (Robolectric, crypto behind a `Cipher` seam with a fake in tests)

**Interfaces — Produces:**
- `class ApiKeyStore(context, crypto: KeyCrypto = KeystoreCrypto())` with `suspend fun get(): String?`, `suspend fun set(key: String)`, `suspend fun clear()`. A blank key → `get()` returns null.
- `class SettingsRepository(dataStore)` with `val modelName: Flow<String>` (default from Global Constraints), `val maxSeconds: Flow<Int>` (default 20, clamped 5..30), and setters.

- [ ] Step 1: Tests:
  - `set_then_get_roundTrips`.
  - `storedValue_isNotPlaintext` — the raw DataStore value doesn't contain the key.
  - `blank_isNull`.
  - `maxSeconds_clampedTo30`.
  - `modelName_default`.
- [ ] Step 2: Run → FAIL.
- [ ] Step 3: Implement. KeystoreCrypto uses AES/GCM with key alias `knockwise_api_key`.
- [ ] Step 4: Run → PASS.
- [ ] Step 5: Commit "settings and key store".

### Task 6: Room storage + RecordingRepository

**Files:** Create `data/db/*`, `data/RecordingRepository.kt`; Test `data/RecordingRepositoryTest.kt` (Robolectric, in-memory Room, fake DiagnosisService)

**Interfaces:**
- Consumes: `DiagnosisService`, `Diagnosis`, `RecordingContext`
- Produces:
  - `RecordingEntity(id: Long, createdAt: Long, audioPath: String, durationMs: Long, contextJson: String, status: Status /*PENDING, DONE, FAILED*/, diagnosisJson: String?, errorKind: String?)`
  - `class RecordingRepository(dao, service, filesDir: File, clock)` with:
    - `suspend fun saveClip(tempFile: File, durationMs: Long, ctx: RecordingContext): Long` (moves the file into `filesDir/clips/{id}.m4a`, status PENDING)
    - `suspend fun analyse(id: Long): Result<Diagnosis>` (sets DONE or FAILED + errorKind)
    - `fun observeAll(): Flow<List<RecordingItem>>`
    - `fun observe(id: Long): Flow<RecordingItem?>`
    - `suspend fun delete(id: Long)` (removes the row and the file)
  - `data class RecordingItem(id, createdAt, durationMs, audioFile: File, ctx: RecordingContext, status, diagnosis: Diagnosis?, error: DiagnosisError?)`. The title is the top cause name, or "Unanalysed recording".

- [ ] Step 1: Tests:
  - `saveClip_movesFileAndStoresPending`.
  - `analyse_success_setsDone`.
  - `analyse_networkFailure_keepsClipAndSetsFailed` (Review Focus 2).
  - `analyse_retryAfterFailure_succeeds`.
  - `observeAll_newestFirst`.
  - `delete_removesFile`.
- [ ] Step 2: Run → FAIL.
- [ ] Step 3: Implement.
- [ ] Step 4: Run → PASS.
- [ ] Step 5: Commit "recording storage".

### Task 7: Audio recorder + player

**Files:** Create `audio/AudioRecorder.kt`, `audio/AudioPlayer.kt`; Test `audio/RecordingTimerTest.kt`

**Interfaces — Produces:**
- `interface AudioRecorderApi` (the members below), implemented by `class AudioRecorder(context) : AudioRecorderApi`, with `fun start(out: File)`, `fun stop(): Long` (returns durationMs), `val level: StateFlow<Float>` (0..1, polled from `maxAmplitude` every 50 ms), `val elapsedMs: StateFlow<Long>`. MediaRecorder settings: source `MIC` (fall back from `UNPROCESSED`), output `MPEG_4`, encoder `AAC`, 1 channel, 44100 Hz, 128 kbps.
- `object RecordingRules { const val MIN_MS = 3_000L; fun shouldAutoStop(elapsedMs: Long, maxSeconds: Int): Boolean; fun isTooShort(durationMs: Long): Boolean }`
- `class AudioPlayer` with `play(file)`, `stop()`, `val isPlaying: StateFlow<Boolean>`.

- [ ] Step 1: Tests:
  - `autoStop_atMax` — (30_000, 30) → true; (29_999, 30) → false.
  - `tooShort_under3s` — 2_999 → true; 3_000 → false.
- [ ] Step 2: Run → FAIL.
- [ ] Step 3: Implement. MediaRecorder and MediaPlayer are thin wrappers, checked manually in Task 9.
- [ ] Step 4: Run → PASS.
- [ ] Step 5: Commit "audio record and play".

### Task 8: Theme, navigation, Home, Questions, Settings screens

**Files:** Create `ui/theme/*`, `ui/KnockwiseNavHost.kt`, `KnockwiseApp.kt` (an `AppContainer` holding the repos), `ui/home/*`, `ui/questions/*`, `ui/settings/*`; Test `ui/questions/QuestionsViewModelTest.kt`, `ui/settings/SettingsViewModelTest.kt`

**Interfaces:**
- Routes: `home`, `questions`, `record`, `result/{id}`, `history`, `compare/{a}/{b}`, `settings`
- `QuestionsViewModel` with `state: StateFlow<RecordingContext>`, `selectWhere(Where?)`, `toggleWhen(When)`, `selectChangesWith(ChangesWith?)`, `setNote(String)`. The context is passed to `record` through a shared `DraftHolder` in AppContainer.
- Home: a large Record button (≥ 120dp) and the 5 most recent items (title, date, severity dot), with "See all" going to `history` and a settings icon.
- Questions: chip groups with the exact labels from the spec, a "Skip" link and a "Start recording" button.
- Settings: masked API key field with Save/Clear, model name field, clip-length slider (5–30 s), and a link to aistudio.google.com for getting a key.

- [ ] Step 1: Tests:
  - `toggleWhen_addsThenRemoves`.
  - `selectWhere_sameAgain_clears`.
  - `settings_saveBlankKey_clears`.
- [ ] Step 2: Run → FAIL.
- [ ] Step 3: Implement the screens and theme: near-black background, amber accent, 16sp+ text.
- [ ] Step 4: Run → PASS; `assembleDebug` installs and navigates Home → Questions → Settings on a phone.
- [ ] Step 5: Commit "theme, nav, home, questions, settings".

### Task 9: Record + Result screens

**Files:** Create `ui/record/*`, `ui/result/*`; Test `ui/record/RecordViewModelTest.kt`, `ui/result/ResultViewModelTest.kt`

**Interfaces:**
- `RecordViewModel(recorder: AudioRecorderApi, repo, settings, keyStore)` with `state: StateFlow<RecordUiState>` (Idle, Recording(elapsedMs, level), TooShort, Saving, NeedsKey(id), Analysing(id), Done(id), Error(id, DiagnosisError))
- `ResultViewModel(id, repo, player)` with `state` holding a `RecordingItem` plus `retry()` and `togglePlay()`
- Error copy, exact:
  - NoApiKey → "Add your Gemini API key first"
  - BadApiKey → "Gemini rejected the API key — check it in Settings"
  - Network → "No connection — your recording is saved. Try again when you're online"
  - Server → "Gemini had a problem — try again"
  - Unreadable → "Couldn't read the result — try again"

- [ ] Step 1: Tests (fake recorder, fake service):
  - `stopUnder3s_givesTooShort_andDeletesTemp`.
  - `noKey_savesClip_thenNeedsKey` (Review Focus 1).
  - `success_goesToDone`.
  - `networkError_givesErrorWithSavedId`.
  - `resultRetry_reanalyses`.
- [ ] Step 2: Run → FAIL.
- [ ] Step 3: Implement.
  - Record screen: mic permission request with a rationale, and "Open settings" if it's permanently denied (Review Focus 5). Also a countdown, level bars, a Stop button, and auto-stop at the max.
  - Result screen: severity banner in its colour with the label, causes with confidence bars and reasons, numbered next checks, a play button, the disclaimer line, and Retry when FAILED.
- [ ] Step 4: Run → PASS. Manual check on a phone: record the car (or a YouTube clip of a rod knock) and confirm a sensible result appears and is saved.
- [ ] Step 5: Commit "record and result screens".

### Task 10: History + Compare

**Files:** Create `ui/history/*`, `ui/compare/*`; Test `ui/history/HistoryViewModelTest.kt`

**Interfaces:**
- `HistoryViewModel(repo)` with `items: StateFlow<List<RecordingItem>>`, `selection: StateFlow<Set<Long>>`, `toggleSelect(id)` (max 2; selecting a third replaces the oldest selection), `canCompare` true when exactly 2 are selected, and `delete(id)` behind a confirm dialog.
- Compare screen: two columns (stacked on narrow screens) showing each item's severity, top 3 causes and date, a "Play A then B" button and individual play buttons.

- [ ] Step 1: Tests:
  - `select_maxTwo_replacesOldest`.
  - `canCompare_onlyWithTwo`.
  - `delete_removesFromList`.
- [ ] Step 2: Run → FAIL.
- [ ] Step 3: Implement. "Play A then B" queues the second clip on completion of the first.
- [ ] Step 4: Run → PASS; manual compare of two real recordings.
- [ ] Step 5: Commit "history and compare".

### Task 11: Finish + verify

- [ ] Step 1: App icon (a wrench and sound wave, adaptive icon), with the app label "Knockwise".
- [ ] Step 2: `./gradlew testDebugUnitTest lint assembleRelease` (debug-signed release for sideloading) → all pass, no lint errors.
- [ ] Step 3: Walk the five Review Focus cases on a real phone (airplane mode, cleared key, wrong key, 2 s recording, denied permission) and confirm each message.
- [ ] Step 4: README: what it does, how to get a Gemini key, how to build and install.
- [ ] Step 5: Commit "v1.0"; create `wardy-uk1/Knockwise` and push (only when Alan says so).
