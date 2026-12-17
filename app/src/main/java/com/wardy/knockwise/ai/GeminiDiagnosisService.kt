package com.wardy.knockwise.ai

import com.wardy.knockwise.model.Diagnosis
import com.wardy.knockwise.model.RecordingContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.add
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
import java.util.concurrent.TimeUnit

class GeminiDiagnosisService(
    private val client: OkHttpClient = defaultClient(),
    private val baseUrl: String = "https://generativelanguage.googleapis.com/",
    private val apiKey: suspend () -> String?,
    private val modelName: suspend () -> String,
) : DiagnosisService, ConnectionCheck {

    override suspend fun check(): Result<Unit> {
        val key = apiKey()?.trim().takeUnless { it.isNullOrEmpty() } ?: return Result.failure(DiagnosisError.NoApiKey)
        val body = buildJsonObject {
            putJsonArray("contents") { add(buildJsonObject { putJsonArray("parts") { add(buildJsonObject { put("text", "Reply with OK") }) } }) }
        }
        return AiHttp.post(client, baseUrl.trimEnd('/') + "/v1beta/models/${modelName().trim()}:generateContent",
            mapOf("x-goog-api-key" to key), body).map { }
    }

    override suspend fun diagnose(audio: ByteArray, mimeType: String, ctx: RecordingContext): Result<Diagnosis> {
        val key = apiKey()?.trim()
        if (key.isNullOrEmpty()) return Result.failure(DiagnosisError.NoApiKey)
        val model = modelName().trim()

        return withContext(Dispatchers.IO) {
            val request = Request.Builder()
                .url(baseUrl.trimEnd('/') + "/v1beta/models/$model:generateContent")
                .header("x-goog-api-key", key)
                .post(requestBody(audio, mimeType, ctx).toString().toRequestBody("application/json".toMediaType()))
                .build()
            try {
                client.newCall(request).execute().use { response ->
                    val body = response.body?.string().orEmpty()
                    when {
                        response.code == 401 || response.code == 403 -> Result.failure(DiagnosisError.BadApiKey)
                        response.code == 400 && "API_KEY_INVALID" in body -> Result.failure(DiagnosisError.BadApiKey)
                        response.code == 404 -> Result.failure(DiagnosisError.ModelNotFound)
                        response.code == 429 -> Result.failure(DiagnosisError.RateLimited)
                        !response.isSuccessful -> Result.failure(DiagnosisError.Server(response.code))
                        else -> extractText(body)?.let { DiagnosisParser.parse(it).recoverCatching { throw DiagnosisError.Unreadable } }
                            ?: Result.failure(DiagnosisError.Unreadable)
                    }
                }
            } catch (e: java.io.InterruptedIOException) {
                Result.failure(DiagnosisError.Timeout)
            } catch (e: IOException) {
                Result.failure(DiagnosisError.Network)
            }
        }
    }

    private fun extractText(body: String): String? = runCatching {
        Json.parseToJsonElement(body).jsonObject["candidates"]!!.jsonArray[0].jsonObject["content"]!!
            .jsonObject["parts"]!!.jsonArray.joinToString("") { it.jsonObject["text"]?.jsonPrimitive?.content.orEmpty() }
    }.getOrNull()?.takeIf { it.isNotBlank() }

    private fun requestBody(audio: ByteArray, mimeType: String, ctx: RecordingContext): JsonObject = buildJsonObject {
        putJsonArray("contents") {
            add(buildJsonObject {
                put("role", "user")
                putJsonArray("parts") {
                    add(buildJsonObject { put("text", PromptBuilder.build(ctx)) })
                    add(buildJsonObject {
                        putJsonObject("inline_data") {
                            put("mime_type", mimeType)
                            put("data", Base64.getEncoder().encodeToString(audio))
                        }
                    })
                }
            })
        }
        putJsonObject("generationConfig") {
            put("responseMimeType", "application/json")
            put("responseSchema", RESPONSE_SCHEMA)
            put("temperature", 0.2)
        }
    }

    companion object {
        fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            // Newer models think before answering, which can take well over a minute.
            .readTimeout(150, TimeUnit.SECONDS)
            .writeTimeout(60, TimeUnit.SECONDS)
            // Hard cap for the whole call, so one stuck AI can't hold up "Ask all AIs".
            .callTimeout(180, TimeUnit.SECONDS)
            .build()

        private fun str() = buildJsonObject { put("type", "STRING") }

        val RESPONSE_SCHEMA: JsonObject = buildJsonObject {
            put("type", "OBJECT")
            putJsonObject("properties") {
                put("summary", str())
                putJsonObject("severity") {
                    put("type", "STRING")
                    putJsonArray("enum") { add("GREEN"); add("AMBER"); add("RED") }
                }
                putJsonObject("causes") {
                    put("type", "ARRAY")
                    putJsonObject("items") {
                        put("type", "OBJECT")
                        putJsonObject("properties") {
                            put("name", str())
                            putJsonObject("confidence") { put("type", "NUMBER"); put("minimum", 0); put("maximum", 1) }
                            put("reason", str())
                            putJsonObject("faultType") {
                                put("type", "STRING")
                                putJsonArray("enum") { com.wardy.knockwise.fault.FaultType.entries.forEach { add(it.name) } }
                            }
                        }
                        putJsonArray("required") { add("name"); add("confidence"); add("reason") }
                        // Reason first, then classify: Gemini writes properties in this order.
                        putJsonArray("propertyOrdering") { add("name"); add("confidence"); add("reason"); add("faultType") }
                    }
                    put("minItems", 1)
                }
                putJsonObject("nextChecks") {
                    put("type", "ARRAY")
                    put("items", str())
                }
            }
            putJsonArray("required") { add("summary"); add("severity"); add("causes"); add("nextChecks") }
        }
    }
}
