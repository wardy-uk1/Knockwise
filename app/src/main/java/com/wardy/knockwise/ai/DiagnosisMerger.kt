package com.wardy.knockwise.ai

import com.wardy.knockwise.fault.FaultType
import com.wardy.knockwise.fault.resolvedType
import com.wardy.knockwise.model.Cause
import com.wardy.knockwise.model.Diagnosis
import com.wardy.knockwise.model.Opinion

/** A provider's failure, so the app can say which AI went wrong. */
class ProviderFailure(
    val provider: AiProvider,
    val error: DiagnosisError,
    /** With "Ask all AIs", one line per AI that failed. */
    val notes: List<String> = emptyList(),
) : Exception("${provider.name}: ${error.kind}")

/** Short words for "X failed: ..." notes. */
fun DiagnosisError.shortText(): String = when (this) {
    DiagnosisError.NoApiKey -> "no key"
    DiagnosisError.BadApiKey -> "key rejected"
    DiagnosisError.Network -> "no connection"
    is DiagnosisError.Server -> "server error"
    DiagnosisError.Unreadable -> "unreadable reply"
    DiagnosisError.ModelNotFound -> "model not found"
    DiagnosisError.RateLimited -> "free limit reached"
    DiagnosisError.ClipUnreadable -> "couldn't process the recording"
    DiagnosisError.Timeout -> "took too long"
}

fun failureNote(p: AiProvider, e: DiagnosisError) = "${p.displayName} failed: ${e.shortText()}"

/** Combines several AIs' results: causes grouped by fault type and ranked by agreement; the most serious severity wins. */
object DiagnosisMerger {
    private fun key(c: Cause): String = c.resolvedType().let { if (it == FaultType.OTHER) "name:" + c.name.trim().lowercase() else it.name }

    fun merge(results: List<Pair<AiProvider, Diagnosis>>, failures: List<Pair<AiProvider, DiagnosisError>>): Diagnosis {
        val n = results.size
        data class Group(val key: String, val best: MutableMap<AiProvider, Cause> = linkedMapOf())
        val groups = linkedMapOf<String, Group>()
        for ((p, d) in results) for (c in d.causes) {
            val g = groups.getOrPut(key(c)) { Group(key(c)) }
            val prev = g.best[p]
            if (prev == null || c.confidence > prev.confidence) g.best[p] = c
        }
        val order = results.map { it.first }
        val causes = groups.values.map { g ->
            val top = g.best.values.maxBy { it.confidence }
            val agreed = order.filter { it in g.best }
            Cause(top.name, g.best.values.sumOf { it.confidence.toDouble() }.toFloat() / n, top.reason,
                top.faultType ?: top.resolvedType().takeIf { it != FaultType.OTHER }, agreed.map { it.displayName })
        }.sortedWith(compareByDescending<Cause> { it.agreedBy.size }.thenByDescending { it.confidence }).take(5)

        val topKey = causes.firstOrNull()?.let(::key)
        val summary = results.firstOrNull { (_, d) -> d.causes.firstOrNull()?.let(::key) == topKey }?.second?.summary
            ?: results.first().second.summary
        val checks = LinkedHashMap<String, String>()
        results.flatMap { it.second.nextChecks }.forEach { checks.putIfAbsent(it.trim().lowercase(), it.trim()) }
        val notes = failures.map { (p, e) -> failureNote(p, e) } +
            results.flatMap { (p, d) -> d.notes.map { "${p.displayName}: $it" } }

        return SafetyRules.applyFloor(
            Diagnosis(
                summary = summary,
                severity = results.maxOf { it.second.severity },
                causes = causes,
                nextChecks = checks.values.take(5),
                provider = "Asked ${n + failures.size} AIs",
                opinions = results.map { (p, d) -> Opinion(p.displayName, d.severity, d.summary, d.causes.take(3).map { it.name }) },
                notes = notes,
            )
        )
    }
}
