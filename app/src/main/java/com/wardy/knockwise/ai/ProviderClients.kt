package com.wardy.knockwise.ai

import com.wardy.knockwise.model.Diagnosis
import com.wardy.knockwise.model.RecordingContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.add
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.Base64

/** Shared POST + error mapping for the JSON-over-HTTP providers. */
internal object AiHttp {
    suspend fun post(client: OkHttpClient, url: String, headers: Map<String, String>, body: JsonObject): Result<String> =
        withContext(Dispatchers.IO) {
            // A pasted key with a hidden character makes OkHttp reject the header: treat as a bad key.
            val req = try {
                Request.Builder().url(url).apply { headers.forEach { (k, v) -> header(k, v) } }
                    .post(body.toString().toRequestBody("application/json".toMediaType())).build()
            } catch (e: IllegalArgumentException) {
                return@withContext Result.failure(DiagnosisError.BadApiKey)
            }
            try {
                client.newCall(req).execute().use { r ->
                    val text = r.body?.string().orEmpty()
                    when {
                        r.code == 401 || r.code == 403 -> Result.failure(DiagnosisError.BadApiKey)
                        r.code == 400 && (text.contains("api key", ignoreCase = true) || "API_KEY_INVALID" in text) ->
                            Result.failure(DiagnosisError.BadApiKey)
                        r.code == 404 -> Result.failure(DiagnosisError.ModelNotFound)
                        r.code == 400 && (text.contains("model", ignoreCase = true) || text.contains("audio", ignoreCase = true)) ->
                            Result.failure(DiagnosisError.ModelNotFound)
                        r.code == 429 -> Result.failure(DiagnosisError.RateLimited)
                        !r.isSuccessful -> Result.failure(DiagnosisError.Server(r.code))
                        else -> Result.success(text)
                    }
                }
            } catch (e: java.io.InterruptedIOException) {
                Result.failure(DiagnosisError.Timeout)
            } catch (e: IOException) {
                Result.failure(DiagnosisError.Network)
            }
        }

    fun parseOrUnreadable(text: String?): Result<Diagnosis> =
        text?.takeIf { it.isNotBlank() }?.let { t -> DiagnosisParser.parse(t).recoverCatching { throw DiagnosisError.Unreadable } }
            ?: Result.failure(DiagnosisError.Unreadable)

    fun b64(bytes: ByteArray): String = Base64.getEncoder().encodeToString(bytes)

    fun json(text: String) = runCatching { Json.parseToJsonElement(text).jsonObject }.getOrNull()

    /** choices[0].message.content as text (string or list of text parts). */
    fun chatContent(text: String): String? = runCatching {
        val content = json(text)!!["choices"]!!.jsonArray[0].jsonObject["message"]!!.jsonObject["content"]!!
        when (content) {
            is JsonPrimitive -> content.content
            is JsonArray -> content.joinToString("") { it.jsonObject["text"]?.jsonPrimitive?.content.orEmpty() }
            else -> null
        }
    }.getOrNull()
}

/** ChatGPT: audio-capable chat completions with the clip as WAV. */
class OpenAiDiagnosisService(
    private val client: OkHttpClient = GeminiDiagnosisService.defaultClient(),
    private val baseUrl: String = "https://api.openai.com/",
    private val apiKey: suspend () -> String?,
    private val model: suspend () -> String,
    private val converter: ClipConverter,
) : DiagnosisService, ConnectionCheck {
    override suspend fun check(): Result<Unit> {
        val key = apiKey()?.trim().takeUnless { it.isNullOrEmpty() } ?: return Result.failure(DiagnosisError.NoApiKey)
        val body = buildJsonObject {
            put("model", model())
            putJsonArray("modalities") { add("text") }
            putJsonArray("messages") { addJsonObject { put("role", "user"); put("content", "Reply with OK") } }
        }
        return AiHttp.post(client, baseUrl.trimEnd('/') + "/v1/chat/completions", mapOf("Authorization" to "Bearer $key"), body).map { }
    }

    override suspend fun diagnose(audio: ByteArray, mimeType: String, ctx: RecordingContext): Result<Diagnosis> {
        val key = apiKey()?.trim().takeUnless { it.isNullOrEmpty() } ?: return Result.failure(DiagnosisError.NoApiKey)
        val wav = withContext(Dispatchers.IO) { converter.toWav(audio) } ?: return Result.failure(DiagnosisError.ClipUnreadable)
        val body = withContext(Dispatchers.Default) { buildJsonObject {
            put("model", model())
            putJsonArray("modalities") { add("text") }
            putJsonArray("messages") {
                addJsonObject {
                    put("role", "user")
                    putJsonArray("content") {
                        addJsonObject { put("type", "text"); put("text", PromptBuilder.build(ctx, AiProvider.OPENAI)) }
                        addJsonObject {
                            put("type", "input_audio")
                            putJsonObject("input_audio") { put("data", AiHttp.b64(wav)); put("format", "wav") }
                        }
                    }
                }
            }
        } }
        return AiHttp.post(client, baseUrl.trimEnd('/') + "/v1/chat/completions", mapOf("Authorization" to "Bearer $key"), body)
            .mapCatching { AiHttp.parseOrUnreadable(AiHttp.chatContent(it)).getOrThrow() }
            .map { it.copy(provider = AiProvider.OPENAI.displayName) }
    }
}

/** Mistral: Voxtral chat completions with the clip as WAV. */
class MistralDiagnosisService(
    private val client: OkHttpClient = GeminiDiagnosisService.defaultClient(),
    private val baseUrl: String = "https://api.mistral.ai/",
    private val apiKey: suspend () -> String?,
    private val model: suspend () -> String,
    private val converter: ClipConverter,
) : DiagnosisService, ConnectionCheck {
    override suspend fun check(): Result<Unit> {
        val key = apiKey()?.trim().takeUnless { it.isNullOrEmpty() } ?: return Result.failure(DiagnosisError.NoApiKey)
        val body = buildJsonObject {
            put("model", model())
            putJsonArray("messages") { addJsonObject { put("role", "user"); put("content", "Reply with OK") } }
        }
        return AiHttp.post(client, baseUrl.trimEnd('/') + "/v1/chat/completions", mapOf("Authorization" to "Bearer $key"), body).map { }
    }

    override suspend fun diagnose(audio: ByteArray, mimeType: String, ctx: RecordingContext): Result<Diagnosis> {
        val key = apiKey()?.trim().takeUnless { it.isNullOrEmpty() } ?: return Result.failure(DiagnosisError.NoApiKey)
        val wav = withContext(Dispatchers.IO) { converter.toWav(audio) } ?: return Result.failure(DiagnosisError.ClipUnreadable)
        val body = withContext(Dispatchers.Default) { buildJsonObject {
            put("model", model())
            putJsonArray("messages") {
                addJsonObject {
                    put("role", "user")
                    putJsonArray("content") {
                        addJsonObject { put("type", "input_audio"); put("input_audio", AiHttp.b64(wav)) }
                        addJsonObject { put("type", "text"); put("text", PromptBuilder.build(ctx, AiProvider.MISTRAL)) }
                    }
                }
            }
        } }
        return AiHttp.post(client, baseUrl.trimEnd('/') + "/v1/chat/completions", mapOf("Authorization" to "Bearer $key"), body)
            .mapCatching { AiHttp.parseOrUnreadable(AiHttp.chatContent(it)).getOrThrow() }
            .map { it.copy(provider = AiProvider.MISTRAL.displayName) }
    }
}

/** Claude: can't take audio, so it reads the spectrogram picture plus the owner's answers. */
class ClaudeDiagnosisService(
    private val client: OkHttpClient = GeminiDiagnosisService.defaultClient(),
    private val baseUrl: String = "https://api.anthropic.com/",
    private val apiKey: suspend () -> String?,
    private val model: suspend () -> String,
    private val converter: ClipConverter,
) : DiagnosisService, ConnectionCheck {
    override suspend fun check(): Result<Unit> {
        val key = apiKey()?.trim().takeUnless { it.isNullOrEmpty() } ?: return Result.failure(DiagnosisError.NoApiKey)
        val body = buildJsonObject {
            put("model", model())
            put("max_tokens", 1024)
            putJsonArray("messages") { addJsonObject { put("role", "user"); put("content", "Reply with OK") } }
        }
        return AiHttp.post(client, baseUrl.trimEnd('/') + "/v1/messages",
            mapOf("x-api-key" to key, "anthropic-version" to "2023-06-01"), body).map { }
    }

    override suspend fun diagnose(audio: ByteArray, mimeType: String, ctx: RecordingContext): Result<Diagnosis> {
        val key = apiKey()?.trim().takeUnless { it.isNullOrEmpty() } ?: return Result.failure(DiagnosisError.NoApiKey)
        val png = withContext(Dispatchers.IO) { converter.spectrogramPng(audio) } ?: return Result.failure(DiagnosisError.ClipUnreadable)
        val body = withContext(Dispatchers.Default) { buildJsonObject {
            put("model", model())
            // Claude thinks before answering; leave room for that plus the JSON.
            put("max_tokens", 16000)
            putJsonArray("messages") {
                addJsonObject {
                    put("role", "user")
                    putJsonArray("content") {
                        addJsonObject {
                            put("type", "image")
                            putJsonObject("source") { put("type", "base64"); put("media_type", "image/png"); put("data", AiHttp.b64(png)) }
                        }
                        addJsonObject { put("type", "text"); put("text", PromptBuilder.build(ctx, AiProvider.CLAUDE)) }
                    }
                }
            }
        } }
        val headers = mapOf("x-api-key" to key, "anthropic-version" to "2023-06-01")
        return AiHttp.post(client, baseUrl.trimEnd('/') + "/v1/messages", headers, body)
            .mapCatching { text ->
                if (AiHttp.json(text)?.get("stop_reason")?.jsonPrimitive?.content == "max_tokens") throw DiagnosisError.Unreadable
                val reply = runCatching {
                    AiHttp.json(text)!!["content"]!!.jsonArray.joinToString("") { it.jsonObject["text"]?.jsonPrimitive?.content.orEmpty() }
                }.getOrNull()
                AiHttp.parseOrUnreadable(reply).getOrThrow()
            }
            .map { it.copy(provider = AiProvider.CLAUDE.displayName, notes = it.notes + PromptBuilder.CLAUDE_NOTE) }
    }
}
