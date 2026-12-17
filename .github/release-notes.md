Knockwise 1.3.1: connection fixes.

**Install:** download the APK below. It installs straight over 1.2 or 1.3 and keeps your recordings and settings.

**Fixed in 1.3.1**
- Newer AI models think before answering, so they now get up to two and a half minutes instead of one.
- A slow answer now says "took too long" instead of "No connection".
- New **Test connection** button for each AI in Settings → AI service. It checks the key, the model name and the connection in a few seconds.
- If "Ask all AIs" fails completely, you now see the reason for every AI, not just the first.

**New**
- **Pick the AI** that analyses your recordings in Settings → AI service: Gemini, ChatGPT, Claude or Mistral. Each needs its own API key, and there's a "Get a key" link for each one.
  - Gemini, ChatGPT and Mistral listen to the recording.
  - Claude can't take audio, so it looks at a spectrogram picture of the sound plus your answers. Its results say so.
- **Ask all AIs:** turn it on to send each recording to every AI you've added a key for. The result shows:
  - causes ranked by how many AIs agree
  - the most serious severity any of them gave
  - what each AI said on its own.

  If one AI fails, the others still give you an answer.
- Error messages now name the AI involved.

**Good to know:** ChatGPT, Claude and Mistral charge per use, roughly a penny or two per recording. "Ask all AIs" uses credit on each one.

A guide, not a mechanic's diagnosis.
