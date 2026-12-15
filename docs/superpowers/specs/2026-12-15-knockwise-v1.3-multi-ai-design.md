# Knockwise v1.3: Choice of AI, Design

Date: 2026-12-15 · Owner: Alan Ward

## Intent
Let the user choose which AI analyses a recording (Gemini, ChatGPT, Claude or Mistral), with an option to ask all of them and see where they agree.

## Alan's choices
- **Providers:** Gemini (current), ChatGPT (OpenAI), Claude (Anthropic), Mistral (Voxtral).
- **Choosing:** a default AI is picked in Settings, and every recording uses it.
- **Combining:** a Settings switch, "Ask all AIs", sends each recording to every AI with a key. The result is merged, causes are ranked by how many AIs agree, and each AI's own view is shown underneath.
- **Severity when combining:** the most serious any AI gave.

## How each provider receives the noise
| Provider | Endpoint | Input | Default model |
|---|---|---|---|
| Gemini | generateContent | AAC clip inline + JSON schema (unchanged) | gemini-flash-latest |
| ChatGPT | /v1/chat/completions | WAV (16 kHz mono) as `input_audio` + text | gpt-audio-1.5 |
| Mistral | /v1/chat/completions | WAV as `input_audio` + text, `response_format: json_object` | voxtral-small-latest |
| Claude | /v1/messages | Spectrogram PNG + text (Claude can't take audio) | claude-sonnet-5-5 |

- Providers without a JSON schema get explicit JSON-format instructions in the prompt.
- Claude's prompt explains the spectrogram (0–8 kHz bottom to top, time left to right, brightness means loudness) and asks for lower confidence.
- A Claude result notes: "Looked at the sound's picture — couldn't listen."

## Behaviour
- **Settings → "AI service":**
  - a radio list with the four providers
  - for each provider: an encrypted key, a "Get a key" link and an optional model override
  - the "Ask all AIs" switch, with a cost note.
- Gemini's existing stored key keeps working.
- **Readiness:** recording needs a key for the default AI, or at least one key when "Ask all AIs" is on. Otherwise it's the existing "add a key" flow, naming the AI.
- **Ask all AIs:** the AIs are called in parallel.
  - If some succeed, the merged result shows a note for each failure, e.g. "ChatGPT failed: no connection".
  - If all fail, the first error is shown.
  - With only one key, it behaves as single mode.
- **Merging:**
  - Causes are grouped by fault type. OTHER causes are grouped by their normalised name.
  - Each group takes the name and reason of its highest-confidence cause, lists the AIs that agree, and gets confidence = (sum of each AI's best confidence in the group) ÷ the number of AIs.
  - Groups are sorted by number of agreeing AIs, then by confidence.
  - Severity is the most serious any AI gave, then the safety floor is applied.
  - Next checks: the deduplicated union of all AIs' checks, up to 5.
  - Summary: from the AI whose top cause matches the merged top cause.
- **Errors** name the AI, e.g. "ChatGPT rejected the API key — check it in Settings". A failed recording remembers which AI failed.
- **The Result screen and reports show:**
  - "Analysed by X", or "Asked N AIs"
  - agreement chips on each cause, e.g. "Gemini ✓ ChatGPT ✓"
  - a "What each AI said" section
  - the notes.

## Non-goals
- No per-recording choice of AI.
- No cost tracking.

## Builder calls (Claude's)
- `DiagnosisService.diagnose(audio, mime, ctx)` is unchanged.
- Providers that need WAV or a PNG get them from an injected `ClipConverter`. On Android this is MediaCodec decode → 16-bit WAV / spectrogram PNG; tests use a fake.
- `ProviderRouter` implements `DiagnosisService` and chooses between single and combined mode.
- The failing AI is stored as `errorKind = "<kind>@<PROVIDER>"`, so no schema change is needed.
- New `Diagnosis` fields (`provider`, `opinions`, `notes`, and `Cause.agreedBy`) have defaults, so stored JSON stays compatible.
