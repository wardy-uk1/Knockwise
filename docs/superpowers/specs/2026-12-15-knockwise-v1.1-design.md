# Knockwise v1.1: Garage Release, Design

Date: 2026-12-15 · Owner: Alan Ward · Builds on `2026-12-14-knockwise-design.md`

## Intent
Make Knockwise dependable while you're working on the car. Recordings shouldn't be lost or silently ruined. The suggested checks become something you work through. You can track a fault until it's fixed, and you can send a result to someone else.

## Scope (Alan's choices)
1. **Reliability fixes**
2. **Step-by-step checks**: "what to check next" becomes a tickable checklist, with a **Record again** button that keeps the answers and links the new recording to the old one.
3. **Fix-it tracking**: Open → Fixed → Fixed – confirmed (re-recorded and the noise has gone). History shows the status and can filter to open faults.
4. **Share report**: a PDF summary, the sound clip, a spectrogram picture, and a plain-text option.

**v1.2 (not in this release):** follow-up chat; spectrogram on screen and sent to Gemini; known-sounds library (the source of its clips is still undecided).

**Non-goals:** no change to the Gemini prompt or schema; no cloud sync.

## Behaviour

### Reliability
- If the app goes to the background while recording (switching app, a call, the screen locking), the recording is **cancelled and deleted**. The screen shows "Recording stopped because you left the app. Tap to try again."
- The guided-question answers (and the link to the recording being re-recorded) are kept in a small file, so they survive Android closing the app.
- On launch, leftover temporary recordings in the cache are deleted.
- Pressing Back while saving or analysing shows the toast "Recording saved — find it in History". The recording stays in History as unanalysed.
- The recording timer shows your chosen length from the start, not 0:30.

### Checklist
- On a DONE result, each next check has a checkbox. Ticks are saved per recording.
- The **Record again** button copies this recording's answers into the questions screen, which you can edit. The new recording is saved with `parentId` pointing at this one.

### Fix-it status
- Every analysed recording has a status: `OPEN` (the default), `FIXED`, or `CONFIRMED`.
- The result screen shows:
  - When **OPEN**: a "Mark as fixed" button.
  - When **FIXED**: a "Record again to confirm" button (Record again, with the parent link) and an "Undo" button that goes back to OPEN.
  - When the recording has a parent that is FIXED: the banner "Did the noise go away?" with two buttons:
    - **Yes, it's gone**: parent becomes CONFIRMED, and this recording becomes CONFIRMED.
    - **Still there**: parent goes back to OPEN.
- History shows a status chip (Open / Fixed / Confirmed ✓) and has a filter: **All** or **Open faults**. Open faults means status OPEN with an analysis.

### Share
- The Share button on the result screen opens the Android share sheet with:
  - a PDF (title, date, severity, summary, causes with confidence, checks with their ticks, the answers, the fix status, the spectrogram, and the disclaimer)
  - the `.aac` clip
  - a spectrogram PNG
  - the plain-text summary as message text
- **Share as text** sends only the plain text.
- The spectrogram is a time × frequency heat map, 0–8 kHz, made from the decoded clip.

## Builder calls (Claude's)
- Room schema v2 with a migration that adds `checkedJson TEXT`, `fixStatus TEXT NOT NULL DEFAULT 'OPEN'` and `parentId INTEGER`. Existing rows keep their data.
- `DraftHolder` saves its state to `filesDir/draft.json`.
- The spectrogram:
  - Decoding uses `MediaExtractor` + `MediaCodec`, then mono, then downsampling to 16 kHz.
  - The FFT is written in pure Kotlin: 512-point, Hann window, hop 256, log magnitude, rendered to a Bitmap with an amber-on-black colour ramp.
- The PDF uses `android.graphics.pdf.PdfDocument` on A4 pages and is shared through a `FileProvider`.
- Pure logic (FFT/spectrogram maths, plain-text report, status transitions, migration, draft persistence) has unit tests. Media decoding, PDF drawing and the share intent are checked on the device.
