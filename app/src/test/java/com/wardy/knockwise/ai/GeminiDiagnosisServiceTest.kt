package com.wardy.knockwise.ai

import com.wardy.knockwise.model.RecordingContext
import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.SocketPolicy
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.concurrent.TimeUnit

class GeminiDiagnosisServiceTest {
    private lateinit var server: MockWebServer
    private val audio = byteArrayOf(1, 2, 3)

    private val goodBody = """
        {"candidates":[{"content":{"parts":[{"text":"{\"summary\":\"tick\",\"severity\":\"GREEN\",\"causes\":[{\"name\":\"Lifter\",\"confidence\":0.5,\"reason\":\"r\"}],\"nextChecks\":[\"a\",\"b\"]}"}]}}]}
    """.trimIndent()

    @Before fun setUp() { server = MockWebServer(); server.start() }
    @After fun tearDown() { server.shutdown() }

    private fun service(key: String? = "test-key") = GeminiDiagnosisService(
        client = OkHttpClient.Builder().readTimeout(1, TimeUnit.SECONDS).build(),
        baseUrl = server.url("/").toString(),
        apiKey = { key },
        modelName = { "test-model" },
    )

    private fun errorOf(r: Result<*>) = r.exceptionOrNull()

    @Test fun diagnose_success() = runTest {
        server.enqueue(MockResponse().setBody(goodBody))
        val result = service().diagnose(audio, "audio/aac", RecordingContext())
        assertEquals("Lifter", result.getOrThrow().causes.first().name)
        val req = server.takeRequest()
        assertTrue(req.path!!.contains("models/test-model:generateContent"))
        assertEquals("test-key", req.getHeader("x-goog-api-key"))
        val body = req.body.readUtf8()
        assertTrue(body.contains("inline_data"))
        assertTrue(body.contains("responseSchema"))
        assertTrue(body.contains("AQID")) // base64 of 1,2,3
    }

    @Test fun nullKey_returnsNoApiKey_withoutRequest() = runTest {
        assertTrue(errorOf(service(null).diagnose(audio, "audio/aac", RecordingContext())) is DiagnosisError.NoApiKey)
        assertEquals(0, server.requestCount)
    }

    @Test fun blankKey_returnsNoApiKey() = runTest {
        assertTrue(errorOf(service("  ").diagnose(audio, "audio/aac", RecordingContext())) is DiagnosisError.NoApiKey)
    }

    @Test fun status403_returnsBadApiKey() = runTest {
        server.enqueue(MockResponse().setResponseCode(403).setBody("{}"))
        assertTrue(errorOf(service().diagnose(audio, "audio/aac", RecordingContext())) is DiagnosisError.BadApiKey)
    }

    @Test fun status400_withApiKeyInvalid_returnsBadApiKey() = runTest {
        server.enqueue(MockResponse().setResponseCode(400).setBody("""{"error":{"status":"INVALID_ARGUMENT","details":[{"reason":"API_KEY_INVALID"}]}}"""))
        assertTrue(errorOf(service().diagnose(audio, "audio/aac", RecordingContext())) is DiagnosisError.BadApiKey)
    }

    @Test fun status500_returnsServer() = runTest {
        server.enqueue(MockResponse().setResponseCode(500))
        val e = errorOf(service().diagnose(audio, "audio/aac", RecordingContext()))
        assertTrue(e is DiagnosisError.Server)
        assertEquals(500, (e as DiagnosisError.Server).code)
    }

    @Test fun timeout_returnsTimeout() = runTest {
        server.enqueue(MockResponse().setSocketPolicy(SocketPolicy.NO_RESPONSE))
        assertTrue(errorOf(service().diagnose(audio, "audio/aac", RecordingContext())) is DiagnosisError.Timeout)
    }

    @Test fun garbageText_returnsUnreadable() = runTest {
        server.enqueue(MockResponse().setBody("""{"candidates":[{"content":{"parts":[{"text":"I cannot help"}]}}]}"""))
        assertTrue(errorOf(service().diagnose(audio, "audio/aac", RecordingContext())) is DiagnosisError.Unreadable)
    }

    @Test fun errorKind_roundTrips() {
        listOf(DiagnosisError.NoApiKey, DiagnosisError.BadApiKey, DiagnosisError.Network, DiagnosisError.Server(503), DiagnosisError.Unreadable, DiagnosisError.Timeout)
            .forEach { assertEquals(it.kind, DiagnosisError.fromKind(it.kind).kind) }
    }

    @Test fun status404_returnsModelNotFound() = runTest {
        server.enqueue(MockResponse().setResponseCode(404).setBody("{}"))
        assertTrue(errorOf(service().diagnose(audio, "audio/aac", RecordingContext())) is DiagnosisError.ModelNotFound)
    }

    @Test fun status429_returnsRateLimited() = runTest {
        server.enqueue(MockResponse().setResponseCode(429).setBody("{}"))
        assertTrue(errorOf(service().diagnose(audio, "audio/aac", RecordingContext())) is DiagnosisError.RateLimited)
    }

    @Test fun schema_requiresAtLeastOneCause_andBoundsConfidence() {
        val schema = GeminiDiagnosisService.RESPONSE_SCHEMA.toString()
        assertTrue(schema.contains("\"minItems\":1"))
        assertTrue(schema.contains("\"maximum\":1"))
    }

    @Test fun newErrorKinds_roundTrip() {
        listOf(DiagnosisError.ModelNotFound, DiagnosisError.RateLimited)
            .forEach { assertEquals(it, DiagnosisError.fromKind(it.kind)) }
    }

    @Test fun schema_listsEveryFaultType() {
        val schema = GeminiDiagnosisService.RESPONSE_SCHEMA.toString()
        assertTrue(schema.contains("faultType"))
        com.wardy.knockwise.fault.FaultType.entries.forEach { assertTrue(it.name, schema.contains("\"${it.name}\"")) }
    }

    @Test fun schema_ordersCauseFieldsReasonBeforeType() =
        assertTrue(GeminiDiagnosisService.RESPONSE_SCHEMA.toString().contains("\"propertyOrdering\":[\"name\",\"confidence\",\"reason\",\"faultType\"]"))
}
