package com.wardy.knockwise.ai

/** The AI services Knockwise can ask. [hears] is false when the service only sees the spectrogram picture. */
enum class AiProvider(
    val displayName: String,
    val defaultModel: String,
    val keyUrl: String,
    val hears: Boolean,
    val prefKey: String,
) {
    GEMINI("Gemini", "gemini-flash-latest", "https://aistudio.google.com/apikey", true, "gemini_api_key_enc"),
    OPENAI("ChatGPT", "gpt-audio-1.5", "https://platform.openai.com/api-keys", true, "openai_api_key_enc"),
    CLAUDE("Claude", "claude-sonnet-5-5", "https://console.anthropic.com/settings/keys", false, "claude_api_key_enc"),
    MISTRAL("Mistral", "voxtral-small-latest", "https://console.mistral.ai/api-keys", true, "mistral_api_key_enc");

    companion object {
        fun parse(s: String?): AiProvider? = entries.firstOrNull { it.name == s }
    }
}
