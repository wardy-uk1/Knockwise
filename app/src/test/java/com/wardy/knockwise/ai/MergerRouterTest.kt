package com.wardy.knockwise.ai

import com.wardy.knockwise.fault.FaultType
import com.wardy.knockwise.model.Cause
import com.wardy.knockwise.model.Diagnosis
import com.wardy.knockwise.model.RecordingContext
import com.wardy.knockwise.model.Severity
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MergerRouterTest {
    private fun dx(sev: Severity, vararg causes: Cause, checks: List<String> = listOf("Check oil"), summary: String = "s") =
        Diagnosis(summary, sev, causes.toList(), checks)
    private fun c(name: String, conf: Float, type: FaultType? = null) = Cause(name, conf, "r", type)

    private val gem = dx(Severity.GREEN, c("Idler pulley bearing", 0.7f, FaultType.PULLEY_BEARING), c("Glazed belt", 0.3f, FaultType.BELT_SLIP),
        checks = listOf("Spin the idler", "Check oil"), summary = "Pulley chirp")
    private val gpt = dx(Severity.AMBER, c("Tensioner bearing", 0.6f, FaultType.PULLEY_BEARING), checks = listOf("check oil", "Look at belt"))
    private val mis = dx(Severity.GREEN, c("Worn belt", 0.8f, FaultType.BELT_SLIP))

    private fun merged() = DiagnosisMerger.merge(listOf(AiProvider.GEMINI to gem, AiProvider.OPENAI to gpt, AiProvider.MISTRAL to mis), emptyList())

    @Test fun merge_groupsByFaultTypeAndCountsAgreement() {
        val m = merged()
        assertEquals(2, m.causes.size)
        assertEquals(FaultType.PULLEY_BEARING, m.causes[0].faultType)
        assertEquals("Idler pulley bearing", m.causes[0].name)
        assertEquals(listOf("Gemini", "ChatGPT"), m.causes[0].agreedBy)
        assertEquals(listOf("Gemini", "Mistral"), m.causes[1].agreedBy)
    }

    @Test fun merge_confidenceAveragedOverAllAIs() {
        assertEquals((0.7f + 0.6f) / 3f, merged().causes[0].confidence, 0.001f)
        assertEquals((0.3f + 0.8f) / 3f, merged().causes[1].confidence, 0.001f)
    }

    @Test fun merge_severityIsMax() = assertEquals(Severity.AMBER, merged().severity)

    @Test fun merge_checksUnionDedupedMax5() {
        val m = merged()
        assertEquals(listOf("Spin the idler", "Check oil", "Look at belt"), m.nextChecks)
        val many = DiagnosisMerger.merge(listOf(AiProvider.GEMINI to dx(Severity.GREEN, c("a", 0.5f), checks = (1..4).map { "g$it" }),
            AiProvider.OPENAI to dx(Severity.GREEN, c("a", 0.5f), checks = (1..4).map { "o$it" })), emptyList())
        assertEquals(5, many.nextChecks.size)
    }

    @Test fun merge_opinionsAndProvider() {
        val m = merged()
        assertEquals(listOf("Gemini", "ChatGPT", "Mistral"), m.opinions.map { it.provider })
        assertEquals(listOf("Idler pulley bearing", "Glazed belt"), m.opinions[0].topCauses)
        assertEquals("Asked 3 AIs", m.provider)
        assertEquals("Pulley chirp", m.summary)
    }

    @Test fun merge_failureNotes() {
        val m = DiagnosisMerger.merge(listOf(AiProvider.GEMINI to gem, AiProvider.OPENAI to gpt), listOf(AiProvider.CLAUDE to DiagnosisError.Network))
        assertTrue(m.notes.contains("Claude failed: no connection"))
    }

    @Test fun merge_safetyFloor() {
        val m = DiagnosisMerger.merge(listOf(AiProvider.GEMINI to dx(Severity.GREEN, c("Brake pad wear", 0.5f)),
            AiProvider.OPENAI to dx(Severity.GREEN, c("Brake pad wear", 0.5f))), emptyList())
        assertEquals(Severity.AMBER, m.severity)
    }

    @Test fun merge_untypedOthersGroupByName() {
        val m = DiagnosisMerger.merge(listOf(AiProvider.GEMINI to dx(Severity.GREEN, c("Mystery hum", 0.5f)),
            AiProvider.OPENAI to dx(Severity.GREEN, c("mystery hum ", 0.4f), c("Odd rattle", 0.3f))), emptyList())
        assertEquals(listOf("Gemini", "ChatGPT"), m.causes[0].agreedBy)
        assertEquals(2, m.causes.size)
    }

    // ---- Router ----

    private class Svc(val result: Result<Diagnosis>, val wait: Long = 0) : DiagnosisService {
        var calls = 0
        override suspend fun diagnose(audio: ByteArray, mimeType: String, ctx: RecordingContext): Result<Diagnosis> {
            calls++; if (wait > 0) delay(wait); return result
        }
    }

    private fun router(services: Map<AiProvider, DiagnosisService>, default: AiProvider = AiProvider.GEMINI, askAll: Boolean = false,
                       keys: Set<AiProvider> = services.keys) =
        ProviderRouter(services, { default }, { askAll }, { it in keys }, timeoutMs = 5_000)

    private suspend fun ProviderRouter.run() = diagnose(byteArrayOf(1), "audio/aac", RecordingContext())

    @Test fun single_usesDefault_andStampsName() = runTest {
        val g = Svc(Result.success(gem)); val o = Svc(Result.success(gpt))
        val r = router(mapOf(AiProvider.GEMINI to g, AiProvider.OPENAI to o), default = AiProvider.OPENAI).run().getOrThrow()
        assertEquals(1, o.calls); assertEquals(0, g.calls)
        assertEquals("ChatGPT", r.provider)
    }

    @Test fun single_noKey_noApiKeyFailureNamesProvider() = runTest {
        val e = router(mapOf(AiProvider.OPENAI to Svc(Result.success(gpt))), default = AiProvider.OPENAI, keys = emptySet()).run().exceptionOrNull()
        assertTrue(e is ProviderFailure)
        assertEquals(AiProvider.OPENAI, (e as ProviderFailure).provider)
        assertEquals(DiagnosisError.NoApiKey, e.error)
    }

    @Test fun ready_followsKeys() = runTest {
        assertTrue(!router(mapOf(AiProvider.GEMINI to Svc(Result.success(gem))), keys = emptySet()).ready())
        assertTrue(router(mapOf(AiProvider.GEMINI to Svc(Result.success(gem)), AiProvider.OPENAI to Svc(Result.success(gpt))),
            askAll = true, keys = setOf(AiProvider.OPENAI)).ready())
    }

    @Test fun askAll_oneKey_actsSingle() = runTest {
        val r = router(mapOf(AiProvider.GEMINI to Svc(Result.success(gem)), AiProvider.OPENAI to Svc(Result.success(gpt))),
            askAll = true, keys = setOf(AiProvider.OPENAI)).run().getOrThrow()
        assertEquals("ChatGPT", r.provider); assertTrue(r.opinions.isEmpty())
    }

    @Test fun askAll_partialFailure_notes() = runTest {
        val r = router(mapOf(AiProvider.GEMINI to Svc(Result.success(gem)), AiProvider.OPENAI to Svc(Result.success(gpt)),
            AiProvider.MISTRAL to Svc(Result.failure(DiagnosisError.RateLimited))), askAll = true).run().getOrThrow()
        assertEquals("Asked 3 AIs", r.provider)
        assertTrue(r.notes.contains("Mistral failed: free limit reached"))
        assertEquals(2, r.opinions.size)
    }

    @Test fun askAll_oneSuccess_isThatResultWithNote() = runTest {
        val r = router(mapOf(AiProvider.GEMINI to Svc(Result.success(gem)), AiProvider.OPENAI to Svc(Result.failure(DiagnosisError.BadApiKey))),
            askAll = true).run().getOrThrow()
        assertEquals("Gemini", r.provider); assertTrue(r.notes.contains("ChatGPT failed: key rejected"))
    }

    @Test fun askAll_allFail_firstError() = runTest {
        val e = router(mapOf(AiProvider.GEMINI to Svc(Result.failure(DiagnosisError.Network)),
            AiProvider.OPENAI to Svc(Result.failure(DiagnosisError.BadApiKey))), askAll = true).run().exceptionOrNull() as ProviderFailure
        assertEquals(AiProvider.GEMINI, e.provider); assertEquals(DiagnosisError.Network, e.error)
    }

    @Test fun askAll_slowProviderTimesOut_othersStillReturn() = runTest {
        val r = router(mapOf(AiProvider.GEMINI to Svc(Result.success(gem)), AiProvider.OPENAI to Svc(Result.success(gpt), wait = 60_000)),
            askAll = true).run().getOrThrow()
        assertEquals("Gemini", r.provider); assertTrue(r.notes.contains("ChatGPT failed: took too long"))
    }

    @Test fun errorText_namesProvider() {
        assertEquals("ChatGPT rejected the API key — check it in Settings",
            com.wardy.knockwise.ui.result.ErrorText.of(DiagnosisError.BadApiKey, AiProvider.OPENAI))
        assertEquals("Add your Claude API key first", com.wardy.knockwise.ui.result.ErrorText.of(DiagnosisError.NoApiKey, AiProvider.CLAUDE))
    }

    @Test fun errorKind_withProvider_roundTrips() {
        assertEquals(DiagnosisError.BadApiKey, DiagnosisError.fromKind("BadApiKey@OPENAI"))
        assertEquals(AiProvider.OPENAI, DiagnosisError.providerFromKind("BadApiKey@OPENAI"))
        assertEquals(AiProvider.MISTRAL, DiagnosisError.providerFromKind("Network@MISTRAL"))
    }

    @Test fun merge_capsAtFiveCauses() {
        val many = (1..4).map { k -> AiProvider.entries[k - 1] to dx(Severity.GREEN, *(1..5).map { c("Odd noise $k-$it", 0.5f) }.toTypedArray()) }
        assertEquals(5, DiagnosisMerger.merge(many, emptyList()).causes.size)
    }

    @Test fun oldFailures_withoutProvider_areGemini() = assertEquals(AiProvider.GEMINI, DiagnosisError.providerFromKind("BadApiKey"))

    @Test fun clipUnreadable_textAndKind() {
        assertEquals("Couldn't process this recording for Claude", com.wardy.knockwise.ui.result.ErrorText.of(DiagnosisError.ClipUnreadable, AiProvider.CLAUDE))
        assertEquals(DiagnosisError.ClipUnreadable, DiagnosisError.fromKind("ClipUnreadable@CLAUDE"))
        assertEquals("couldn't process the recording", DiagnosisError.ClipUnreadable.shortText())
    }

    @Test fun askAll_allFail_listsEveryAi() = runTest {
        val e = router(mapOf(AiProvider.GEMINI to Svc(Result.failure(DiagnosisError.Timeout)),
            AiProvider.OPENAI to Svc(Result.failure(DiagnosisError.ModelNotFound)),
            AiProvider.MISTRAL to Svc(Result.failure(DiagnosisError.BadApiKey))), askAll = true).run().exceptionOrNull() as ProviderFailure
        assertEquals(listOf("Gemini failed: took too long", "ChatGPT failed: model not found", "Mistral failed: key rejected"), e.notes)
    }

    @Test fun timeout_text() {
        assertEquals("Gemini took too long to answer — try again", com.wardy.knockwise.ui.result.ErrorText.of(DiagnosisError.Timeout, AiProvider.GEMINI))
        assertEquals("took too long", DiagnosisError.Timeout.shortText())
    }
}
