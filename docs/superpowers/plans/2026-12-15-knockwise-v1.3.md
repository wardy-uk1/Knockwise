# Knockwise v1.3 Multi-AI Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task.

**Goal:** Gemini, ChatGPT, Claude and Mistral as selectable AIs, plus an "Ask all AIs" merged mode.

**Spec:** `docs/superpowers/specs/2026-12-15-knockwise-v1.3-multi-ai-design.md`

**Architecture:**
- `ai/AiProvider` lists the providers.
- `ai/ProviderClients.kt` holds OpenAI, Claude and Mistral, which share an HTTP and error mapper with Gemini.
- `ai/WavEncoder` and `ClipConverter` turn a clip into WAV or a spectrogram picture.
- `ai/DiagnosisMerger` (pure) and `ai/ProviderRouter` handle combining and routing.
- `data/ApiKeyStore` and `SettingsRepository` are extended per provider.
- The UI changes are in Settings, Result and the report.

## Global Constraints
- The Gemini key keeps its existing preference name (`gemini_api_key_enc`).
- Default models:
  - gemini-flash-latest
  - gpt-audio-1.5
  - claude-sonnet-5-5
  - voxtral-small-latest
- Anthropic headers: `x-api-key`, `anthropic-version: 2023-06-01`. OpenAI and Mistral use `Authorization: Bearer`.
- Error mapping (all providers):
  - 401/403 → BadApiKey
  - 404 → ModelNotFound
  - 429 → RateLimited
  - 400 containing "api key" or "API_KEY_INVALID" → BadApiKey
  - other non-2xx → Server(code)
  - IOException → Network
  - unparsable → Unreadable
- Exact copy:
  - "AI service", "Ask all AIs", "Analysed by %s", "Asked %d AIs", "What each AI said"
  - "%s rejected the API key — check it in Settings"
  - "Looked at the sound's picture — couldn't listen."
  - "%s failed: %s"
- versionCode 4, versionName "1.3".

## Review Focus
1. **An existing Gemini user upgrades:** their key, model setting and results still work, and Gemini stays the default.
2. **"Ask all AIs" with only one key:** it behaves as single mode, with no empty "agreement" UI.
3. **One provider is slow or failing while others succeed:** the result still arrives, and the failure note names the provider. The timeout is per provider, so one stuck provider doesn't block the rest beyond its own timeout.
4. **Claude with a clip that can't be decoded (no spectrogram):** a clear error, not a crash or an empty request.
5. **Old stored diagnoses (no provider/opinions fields)** still render.

### Task 1: AiProvider + per-provider keys and settings
**Tests:**
- `gemini_keepsLegacyPrefName`
- `perProviderKeys_independent`
- `defaultProvider_isGemini`
- `askAll_defaultsOff`
- `modelFor_defaultsPerProvider`
- `modelFor_override`

### Task 2: WavEncoder, prompt variants, OpenAI/Claude/Mistral clients
**Tests:**
- `wav_headerAndLength`
- `prompt_jsonInstructions`
- `prompt_claudeSpectrogram`
- For each client (MockWebServer):
  - request shape (URL, headers, body contains audio/image)
  - success parse
  - 401 → BadApiKey
  - 404 → ModelNotFound
  - 429 → RateLimited
  - garbage → Unreadable
  - converter returns null → Unreadable without a request

### Task 3: DiagnosisMerger + ProviderRouter + error provider plumbing
**Tests:**
- `merge_groupsByFaultTypeAndCountsAgreement`
- `merge_severityIsMax`
- `merge_confidenceAveragedOverAllAIs`
- `merge_checksUnionDedupedMax5`
- `merge_opinionsPerProvider`
- `merge_safetyFloor`
- Router:
  - `single_usesDefault`
  - `single_noKey_NoApiKey`
  - `askAll_oneKey_actsSingle`
  - `askAll_partialFailure_notes`
  - `askAll_allFail_firstError`
  - `askAll_parallel`
- `failedRecording_remembersProvider`
- `errorText_namesProvider`

### Task 4: Android ClipConverter + app wiring + recording readiness
**Tests:**
- `record_noKeyForDefault_needsKey`
- `record_askAllWithOneKey_proceeds`

### Task 5: UI (Settings, Result, report)
**Tests:**
- `reportText_showsProviderAndAgreement`
- settings ViewModel `selectProvider` / `askAll` / `perProviderKey`
- Then `assembleDebug`.

### Task 6: Release prep
- Version, notes and README; full suite + lint + assembleRelease; review; merge.
