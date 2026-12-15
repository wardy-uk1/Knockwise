# Knockwise v1.1 Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Add reliability fixes, a tickable checklist with Record again, fix-it status tracking, and a share report (PDF, clip, spectrogram PNG, plain text) to Knockwise.

**Architecture:** Extends the v1 structure. Room goes to schema v2 with a migration. The pure logic (FFT/spectrogram maths, report text, status transitions, draft persistence) lives in plain Kotlin classes with JVM or Robolectric tests. Media decoding, PDF drawing and the share intent are thin Android wrappers that are checked on the device.

**Tech Stack:** as v1, plus `androidx.room:room-testing` (test only) and `androidx.core` FileProvider.

**Spec:** `docs/superpowers/specs/2026-12-15-knockwise-v1.1-design.md` (builds on `2026-12-14-knockwise-design.md`)

## Global Constraints
- Same toolchain as v1 (AGP 8.13.2, Kotlin 2.2.21, Gradle 8.14.3, compileSdk 36, minSdk 26). Robolectric tests use `@Config(sdk = [35])`.
- `versionCode = 2`, `versionName = "1.1"`.
- Exact copy:
  - "Recording stopped because you left the app. Tap to try again."
  - "Recording saved — find it in History"
  - "Mark as fixed", "Record again to confirm", "Undo", "Did the noise go away?", "Yes, it's gone", "Still there"
  - "Open", "Fixed", "Confirmed ✓", "All", "Open faults", "Share", "Share as text"
- Fix status values: `OPEN`, `FIXED`, `CONFIRMED`; the default is `OPEN`.
- Spectrogram: 16 kHz mono, 512-point FFT, Hann window, hop 256, 0–8 kHz.
- No change to the Gemini prompt or schema.

## Review Focus
1. **Upgrading from v1.0 with existing recordings**: the migration keeps every row and its result, and new columns default sensibly. The app must not crash or wipe History.
2. **Record again from a recording whose clip or parent was deleted**: no crash. The parent banner is hidden if the parent is gone.
3. **Sharing a recording that has no analysis (PENDING/FAILED)**: the PDF and text still build, saying "Not analysed yet", and the spectrogram still renders.
4. **A clip that can't be decoded (0 bytes, damaged)**: sharing still works without the spectrogram; it doesn't crash.
5. **Draft file missing or corrupt**: the app starts with empty answers.

---

## File Structure (new or changed)
```
ui/DraftHolder.kt                 persisted to filesDir/draft.json; adds parentId
data/TempCleaner.kt               deletes stale cache recordings
data/db/RecordingEntity.kt        + checkedJson, fixStatus, parentId; FixStatus enum
data/db/AppDatabase.kt            version 2 + MIGRATION_1_2
data/db/RecordingDao.kt           (unchanged queries; update() covers new fields)
data/RecordingRepository.kt       + setChecked, markFixed, undoFixed, resolveFollowUp, parentId on saveClip; RecordingItem fields
audio/Spectrogram.kt              pure FFT + spectrogram maths
audio/AudioDecoder.kt             MediaExtractor/MediaCodec → 16 kHz mono FloatArray
report/ReportText.kt              plain-text report
report/SpectrogramImage.kt        magnitudes → Bitmap
report/ReportPdf.kt               PdfDocument writer
report/ShareReport.kt             builds files + share intent (FileProvider)
ui/record/*, ui/result/*, ui/history/*   UI changes
res/xml/file_paths.xml, AndroidManifest.xml (FileProvider)
```

---

### Task 1: Reliability

**Files:** Modify `ui/DraftHolder.kt`, `KnockwiseApp.kt`, `ui/record/RecordViewModel.kt`, `ui/record/RecordScreen.kt`; Create `data/TempCleaner.kt`; Test `ui/DraftHolderTest.kt`, `data/TempCleanerTest.kt`, add to `ui/record/RecordViewModelTest.kt`

**Interfaces — Produces:**
- `class DraftHolder(file: File? = null)` with `var context: RecordingContext` and `var parentId: Long?`. Both are saved to `file` as JSON on every set and loaded in init. A missing or corrupt file gives the defaults. Tests use `DraftHolder()` with no file and no persistence.
- `object TempCleaner { fun clean(cacheDir: File, now: Long = System.currentTimeMillis()): Int }` deletes `recording-*.aac` files, returning the count.
- `RecordViewModel.onBackgrounded()` sets the state to `RecordUiState.Interrupted` (a new state) if recording: it calls `recorder.cancel()` and deletes the temp file.
- `RecordViewModel` reads `settings.maxSeconds` in `init` (stored in a field) and uses it for the first `Recording` state.
- `saveClip` receives `draft.parentId` (Task 2 adds the parameter; Task 1 passes nothing).

- [ ] Step 1: Tests:
  - `draft_persistsAcrossInstances`: set the context with `where=CABIN` and `parentId=5`; a new `DraftHolder(sameFile)` has both.
  - `draft_corruptFile_givesDefaults`.
  - `tempCleaner_deletesOnlyRecordings`: deletes `recording-1.aac`, keeps `other.txt`, returns 1.
  - `backgrounded_whileRecording_cancelsAndDeletes`: state is `Interrupted`, the temp file is gone, and History is empty.
  - `firstRecordingState_usesSettingMax`: set maxSeconds to 15 → after `start()`, state is `Recording(maxSeconds=15)`.
- [ ] Step 2: Run `gradle testDebugUnitTest` → FAIL.
- [ ] Step 3: Implement.
  - App container: `DraftHolder(File(filesDir, "draft.json"))`, and `TempCleaner.clean(cacheDir)` in `onCreate`.
  - RecordScreen:
    - a `LifecycleEventObserver` calls `onBackgrounded()` on `ON_STOP`
    - `Interrupted` shows the exact copy and a Start button
    - a `BackHandler` while Saving/Analysing shows the toast and pops.
  - QuestionsViewModel.skip() also clears parentId? **No.** Skip keeps parentId, because Record again goes through Questions.
- [ ] Step 4: Run → PASS.
- [ ] Step 5: Commit "v1.1 reliability".

### Task 2: Schema v2 + repository status/checklist/parent

**Files:** Modify `data/db/RecordingEntity.kt`, `data/db/AppDatabase.kt`, `data/RecordingRepository.kt`, `app/build.gradle.kts` (room-testing; schemas as test assets); Test `data/MigrationTest.kt`, add to `data/RecordingRepositoryTest.kt`

**Interfaces — Produces:**
- `enum class FixStatus { OPEN, FIXED, CONFIRMED }`
- Entity gains `checkedJson: String? = null`, `fixStatus: FixStatus = FixStatus.OPEN`, `parentId: Long? = null`.
- `AppDatabase.MIGRATION_1_2`: `ALTER TABLE recordings ADD COLUMN checkedJson TEXT`, `ADD COLUMN fixStatus TEXT NOT NULL DEFAULT 'OPEN'`, `ADD COLUMN parentId INTEGER`. `create()` adds the migration.
- `RecordingItem` gains `checked: Set<Int>`, `fixStatus: FixStatus`, `parentId: Long?`.
- Repository:
  - `saveClip(tempFile, durationMs, ctx, parentId: Long? = null)`
  - `setChecked(id: Long, index: Int, checked: Boolean)`
  - `markFixed(id)`: OPEN → FIXED
  - `undoFixed(id)`: FIXED → OPEN
  - `resolveFollowUp(childId: Long, gone: Boolean)`: if the parent exists and is FIXED, `gone` sets parent and child to CONFIRMED; not gone sets the parent to OPEN. A missing parent does nothing.

- [ ] Step 1: Tests:
  - `migrate1To2_keepsRowsAndDefaultsOpen`: uses MigrationTestHelper; inserts a v1 row with a diagnosisJson, migrates, and the row is intact with `fixStatus='OPEN'` and a null parentId.
  - `setChecked_roundTrips`
  - `markFixed_thenUndo`
  - `followUp_gone_confirmsBoth`
  - `followUp_stillThere_reopensParent`
  - `followUp_parentDeleted_noCrash` (Review Focus 2)
  - `saveClip_storesParentId`
- [ ] Step 2: Run → FAIL.
- [ ] Step 3: Implement. Add `testImplementation("androidx.room:room-testing")` and `sourceSets["test"].assets.srcDir("$projectDir/schemas")`.
- [ ] Step 4: Run → PASS. Also confirm that `app/schemas/.../2.json` was generated.
- [ ] Step 5: Commit "schema v2: checklist, fix status, parent link".

### Task 3: Checklist, Record again, fix status UI, History filter

**Files:** Modify `ui/result/ResultViewModel.kt`, `ui/result/ResultScreen.kt`, `ui/history/HistoryViewModel.kt`, `ui/history/HistoryScreen.kt`, `ui/common/Common.kt`, `ui/LaterScreens.kt`; Test add to `ResultViewModelTest`, `HistoryViewModelTest`

**Interfaces:**
- `ResultViewModel(id, repo, draft: DraftHolder)` with:
  - `toggleCheck(index)`, `markFixed()`, `undoFixed()`, `resolve(gone: Boolean)`
  - `prepareRecordAgain()`: `draft.context = item.ctx; draft.parentId = id`
  - `parent: StateFlow<RecordingItem?>`
- `HistoryViewModel.filter: StateFlow<HistoryFilter>` (ALL, OPEN), `setFilter()`, and `visible: StateFlow<List<RecordingItem>>`. OPEN shows items with `fixStatus == OPEN && diagnosis != null`.
- `Routes`: Result's "Record again" goes to `questions`.

- [ ] Step 1: Tests:
  - `toggleCheck_persists`
  - `prepareRecordAgain_setsDraftAndParent`
  - `resolveGone_confirmsParent`
  - `filterOpen_hidesFixedAndUnanalysed`
- [ ] Step 2: Run → FAIL.
- [ ] Step 3: Implement the UI with the exact copy from Global Constraints.
  - Status chip in `RecordingRow`.
  - Filter chips at the top of History.
  - The follow-up banner shows only when the parent exists and is FIXED.
- [ ] Step 4: Run → PASS; `assembleDebug`.
- [ ] Step 5: Commit "checklist, record again, fix tracking".

### Task 4: Spectrogram

**Files:** Create `audio/Spectrogram.kt`, `audio/AudioDecoder.kt`, `report/SpectrogramImage.kt`; Test `audio/SpectrogramTest.kt`

**Interfaces — Produces:**
- `object Spectrogram`:
  - `fun fft(re: DoubleArray, im: DoubleArray)`: in-place radix-2
  - `fun compute(samples: FloatArray, sampleRate: Int = 16_000, size: Int = 512, hop: Int = 256): Array<FloatArray>`: frames × (size/2) log-magnitude values in dB, Hann window
  - `fun resample(samples: FloatArray, fromRate: Int, toRate: Int): FloatArray`: linear
- `object AudioDecoder { fun decodeMono16k(file: File): FloatArray? }` returns null on any failure.
- `object SpectrogramImage { fun render(frames: Array<FloatArray>, width: Int = 1200, height: Int = 400): Bitmap }` draws an amber-on-black ramp with low frequencies at the bottom.

- [ ] Step 1: Tests:
  - `fft_sineHasPeakAtItsBin`: a 1 kHz sine at 16 kHz, size 512 → peak bin 32 ±1.
  - `compute_frameCount`: 16000 samples → `(16000-512)/256+1 = 61` frames, each 256 long.
  - `compute_silence_isLow`.
  - `resample_halvesLength`.
- [ ] Step 2: Run → FAIL.
- [ ] Step 3: Implement. The decoder handles 8/16-bit PCM output, downmixes channels and resamples.
- [ ] Step 4: Run → PASS.
- [ ] Step 5: Commit "spectrogram".

### Task 5: Share report

**Files:** Create `report/ReportText.kt`, `report/ReportPdf.kt`, `report/ShareReport.kt`, `res/xml/file_paths.xml`; Modify the manifest (FileProvider `${applicationId}.files`) and `ResultScreen` (Share and Share as text actions); Test `report/ReportTextTest.kt`

**Interfaces — Produces:**
- `object ReportText { fun build(item: RecordingItem): String }`. It includes:
  - "Knockwise report"
  - the date and fix status
  - the severity label and summary
  - numbered causes with %
  - checks with `[x]`/`[ ]`
  - the answers
  - the disclaimer.
  - With no analysis, it says "Not analysed yet".
- `object ReportPdf { fun write(item: RecordingItem, spectrogram: Bitmap?, out: File) }`
- `class ShareReport(context) { fun shareFull(item: RecordingItem); fun shareText(item: RecordingItem) }`
  - Files go to `cacheDir/share/`, and a missing spectrogram is skipped.
  - Uses `ACTION_SEND_MULTIPLE` with `*/*`, `EXTRA_TEXT` and the grant-read flag.
  - Work runs off the main thread.

- [ ] Step 1: Tests:
  - `text_done_includesSeverityCausesChecks`
  - `text_pending_saysNotAnalysed` (Review Focus 3)
  - `text_checkedMarks`
  - `text_includesDisclaimer`
- [ ] Step 2: Run → FAIL.
- [ ] Step 3: Implement. The PDF is A4, 595×842 pt, multi-page if needed, with the spectrogram scaled to page width.
- [ ] Step 4: Run → PASS; `assembleDebug`.
- [ ] Step 5: Commit "share report".

### Task 6: Release prep

- [ ] Step 1: versionCode 2 / versionName "1.1". Update `.github/release-notes.md` and the README for v1.1.
- [ ] Step 2: `gradle testDebugUnitTest lintDebug assembleRelease` → all pass, 0 lint errors.
- [ ] Step 3: Commit "v1.1".
