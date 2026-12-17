package com.wardy.knockwise.ai

import com.wardy.knockwise.model.RecordingContext
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.concurrent.TimeUnit

class FakeConverter(var wav: ByteArray? = byteArrayOf(9, 9), var png: ByteArray? = byteArrayOf(7, 7)) : ClipConverter {
    override fun toWav(aac: ByteArray) = wav
    override fun spectrogramPng(aac: ByteArray) = png
}

private const val DIAG = """{\"summary\":\"tick\",\"severity\":\"GREEN\",\"causes\":[{\"name\":\"Lifter\",\"confidence\":0.5,\"reason\":\"r\"}],\"nextChecks\":[\"a\"]}"""

class ProviderClientsTest {
    private lateinit var server: MockWebServer
    private val conv = FakeConverter()
    @Before fun up() { server = MockWebServer(); server.start() }
    @After fun down() { server.shutdown() }

    private val http = OkHttpClient.Builder().readTimeout(1, TimeUnit.SECONDS).build()
    private fun url() = server.url("/").toString()

    private fun openai(key: String? = "k") = OpenAiDiagnosisService(http, url(), { key }, { "gpt-audio-1.5" }, conv)
    private fun claude(key: String? = "k") = ClaudeDiagnosisService(http, url(), { key }, { "claude-sonnet-5-5" }, conv)
    private fun mistral(key: String? = "k") = MistralDiagnosisService(http, url(), { key }, { "voxtral-small-latest" }, conv)

    private val openAiOk = """{"choices":[{"message":{"content":"$DIAG"}}]}"""
    private val claudeOk = """{"content":[{"type":"text","text":"$DIAG"}]}"""
    private val mistralOk = openAiOk

    private suspend fun DiagnosisService.run() = diagnose(byteArrayOf(1, 2, 3), "audio/aac", RecordingContext())

    @Test fun openai_requestShapeAndParse() = runTest {
        server.enqueue(MockResponse().setBody(openAiOk))
        assertEquals("Lifter", openai().run().getOrThrow().causes[0].name)
        val r = server.takeRequest()
        assertEquals("/v1/chat/completions", r.path)
        assertEquals("Bearer k", r.getHeader("Authorization"))
        val body = r.body.readUtf8()
        assertTrue(body.contains("\"input_audio\"")); assertTrue(body.contains("\"format\":\"wav\"")); assertTrue(body.contains("CQk=")) // base64 of 9,9
        assertTrue(body.contains("gpt-audio-1.5")); assertTrue(body.contains("\"modalities\":[\"text\"]"))
    }

    @Test fun claude_requestShapeAndParse() = runTest {
        server.enqueue(MockResponse().setBody(claudeOk))
        assertEquals("Lifter", claude().run().getOrThrow().causes[0].name)
        val r = server.takeRequest()
        assertEquals("/v1/messages", r.path)
        assertEquals("k", r.getHeader("x-api-key")); assertEquals("2023-06-01", r.getHeader("anthropic-version"))
        val body = r.body.readUtf8()
        assertTrue(body.contains("\"image/png\"")); assertTrue(body.contains("Bwc=")) // base64 of 7,7
        assertTrue(body.contains("\"max_tokens\":16000"))
    }

    @Test fun mistral_requestShapeAndParse() = runTest {
        server.enqueue(MockResponse().setBody(mistralOk))
        assertEquals("Lifter", mistral().run().getOrThrow().causes[0].name)
        val r = server.takeRequest()
        assertEquals("/v1/chat/completions", r.path)
        assertEquals("Bearer k", r.getHeader("Authorization"))
        val body = r.body.readUtf8()
        assertTrue(body.contains("\"input_audio\":\"CQk=\"")); assertTrue(!body.contains("response_format"))
    }

    private fun all(): List<DiagnosisService> = listOf(openai(), claude(), mistral())

    @Test fun status401_badKey() = runTest { all().forEach { server.enqueue(MockResponse().setResponseCode(401)); assertTrue(it.run().exceptionOrNull() is DiagnosisError.BadApiKey) } }
    @Test fun status404_modelNotFound() = runTest { all().forEach { server.enqueue(MockResponse().setResponseCode(404)); assertTrue(it.run().exceptionOrNull() is DiagnosisError.ModelNotFound) } }
    @Test fun status429_rateLimited() = runTest { all().forEach { server.enqueue(MockResponse().setResponseCode(429)); assertTrue(it.run().exceptionOrNull() is DiagnosisError.RateLimited) } }
    @Test fun status400_invalidKeyMessage_badKey() = runTest {
        all().forEach { server.enqueue(MockResponse().setResponseCode(400).setBody("""{"error":{"message":"Incorrect API key provided"}}""")); assertTrue(it.run().exceptionOrNull() is DiagnosisError.BadApiKey) }
    }
    @Test fun status500_server() = runTest { all().forEach { server.enqueue(MockResponse().setResponseCode(500)); assertTrue(it.run().exceptionOrNull() is DiagnosisError.Server) } }

    @Test fun garbage_unreadable() = runTest {
        server.enqueue(MockResponse().setBody("""{"choices":[{"message":{"content":"sorry"}}]}"""))
        server.enqueue(MockResponse().setBody("""{"content":[{"type":"text","text":"sorry"}]}"""))
        server.enqueue(MockResponse().setBody("""{"choices":[{"message":{"content":"sorry"}}]}"""))
        all().forEach { assertTrue(it.run().exceptionOrNull() is DiagnosisError.Unreadable) }
    }

    @Test fun noKey_noRequest() = runTest {
        listOf<DiagnosisService>(openai(null), claude(null), mistral(null)).forEach { assertTrue(it.run().exceptionOrNull() is DiagnosisError.NoApiKey) }
        assertEquals(0, server.requestCount)
    }

    @Test fun converterFails_clipUnreadableNoRequest() = runTest {
        conv.wav = null; conv.png = null
        all().forEach { assertTrue(it.run().exceptionOrNull() is DiagnosisError.ClipUnreadable) }
        assertEquals(0, server.requestCount)
    }

    @Test fun claudeResult_notesItCouldNotListen() = runTest {
        server.enqueue(MockResponse().setBody(claudeOk))
        assertTrue(claude().run().getOrThrow().notes.contains("Looked at the sound's picture — couldn't listen."))
    }

    @Test fun status400_modelOrAudioProblem_modelNotFound() = runTest {
        all().forEach { server.enqueue(MockResponse().setResponseCode(400).setBody("""{"error":{"message":"Invalid model: foo"}}""")); assertTrue(it.run().exceptionOrNull() is DiagnosisError.ModelNotFound) }
        server.enqueue(MockResponse().setResponseCode(400).setBody("""{"error":{"message":"This model does not support audio input"}}"""))
        assertTrue(openai().run().exceptionOrNull() is DiagnosisError.ModelNotFound)
    }

    @Test fun keyWithHiddenCharacter_badKeyNotCrash() = runTest {
        listOf<DiagnosisService>(openai("sk-\u200Babc"), claude("ant\u200B1"), mistral("m\u200B1")).forEach { assertTrue(it.run().exceptionOrNull() is DiagnosisError.BadApiKey) }
        assertEquals(0, server.requestCount)
    }

    @Test fun claudeTruncated_unreadable() = runTest {
        server.enqueue(MockResponse().setBody("""{"stop_reason":"max_tokens","content":[{"type":"text","text":"{\"summary\":\"tick"}]}"""))
        assertTrue(claude().run().exceptionOrNull() is DiagnosisError.Unreadable)
    }

    @Test fun defaultClient_givesThinkingModelsTime() {
        val c = GeminiDiagnosisService.defaultClient()
        assertEquals(180_000, c.callTimeoutMillis)
        assertEquals(150_000, c.readTimeoutMillis)
    }

    @Test fun readTimeout_isTimeoutNotNetwork() = runTest {
        all().forEach { server.enqueue(MockResponse().setSocketPolicy(okhttp3.mockwebserver.SocketPolicy.NO_RESPONSE)); assertTrue(it.run().exceptionOrNull() is DiagnosisError.Timeout) }
    }

    private fun gemini(key: String? = "k") = GeminiDiagnosisService(http, url(), { key }, { "gemini-flash-latest" })

    @Test fun check_success_eachProvider() = runTest {
        val svcs: List<ConnectionCheck> = listOf(gemini(), openai(), claude(), mistral())
        svcs.forEach { server.enqueue(MockResponse().setBody("{}")); assertTrue(it.check().isSuccess) }
        val paths = (1..4).map { server.takeRequest().path }
        assertEquals(listOf("/v1beta/models/gemini-flash-latest:generateContent", "/v1/chat/completions", "/v1/messages", "/v1/chat/completions"), paths)
    }

    @Test fun check_badKey_eachProvider() = runTest {
        listOf<ConnectionCheck>(gemini(), openai(), claude(), mistral()).forEach {
            server.enqueue(MockResponse().setResponseCode(401)); assertTrue(it.check().exceptionOrNull() is DiagnosisError.BadApiKey)
        }
    }

    @Test fun check_noKey() = runTest {
        listOf<ConnectionCheck>(gemini(null), openai(null), claude(null), mistral(null)).forEach { assertTrue(it.check().exceptionOrNull() is DiagnosisError.NoApiKey) }
        assertEquals(0, server.requestCount)
    }
}
