# Knockwise

Record a noise your car is making, answer a few quick questions, and Google Gemini listens and tells you:

- the most likely causes, ranked with a confidence for each
- how serious it is: **green** (monitor it), **amber** (get it checked soon) or **red** (stop driving)
- two or three checks to do next

Every recording is saved, so you can play it back later or compare two recordings side by side.

Each likely cause has a looping animation of the fault. Tap it to see where the part is, why it makes that noise and how to check it.

You can also:
- tick off the suggested checks as you work through them
- mark a fault as fixed, then record again to confirm the noise has gone
- share a PDF report (with a spectrogram picture and the sound clip), or just the text, with a mechanic or a forum

> A guide, not a mechanic's diagnosis. Brake, steering, wheel bearing and oil pressure noises are always shown as amber or red.

## Choose your AI

Settings → **AI service** lets you pick Gemini (free tier), ChatGPT, Claude or Mistral, each with its own API key. Claude can't take audio, so it looks at a spectrogram picture of the sound instead. **Ask all AIs** sends each recording to every AI you've added a key for and shows where they agree.

## Get a Gemini API key (free)

1. Go to <https://aistudio.google.com/apikey> and sign in with a Google account.
2. Create an API key and copy it.
3. In Knockwise, tap the gear icon on the home screen, paste the key and tap **Save key**.

The key is encrypted on your phone with the Android Keystore and is only ever sent to Google.

## Install

Download the APK from the [Releases page](https://github.com/wardy-uk1/Knockwise/releases), open it on your phone and allow "install unknown apps" when asked. You need Android 8 or newer.

## Build it yourself

Requirements: JDK 17+, Android SDK 36, Gradle 8.14.

```bash
echo "sdk.dir=/path/to/Android/sdk" > local.properties
gradle testDebugUnitTest      # run the tests
gradle assembleRelease        # app/build/outputs/apk/release/app-release.apk
```

## Settings

- **Gemini model**: defaults to `gemini-flash-latest`, which always points at Google's newest Flash model. You can type a fixed model id instead.
- **Recording length**: 5–30 seconds (20 by default).

## Tips for good results

- Hold the phone about a hand's width from the noise and keep it still.
- Answer the questions. "Changes with engine speed or road speed?" helps the most.
- Keep fingers and loose clothing clear of belts, fans and moving parts.
