package com.wardy.knockwise.report

import com.wardy.knockwise.data.RecordingItem
import com.wardy.knockwise.ui.common.formatDate
import com.wardy.knockwise.ui.common.label
import com.wardy.knockwise.ui.result.DISCLAIMER

/** Plain-text report for WhatsApp, forums or the share sheet's message. */
object ReportText {
    fun build(item: RecordingItem): String = buildString {
        appendLine("Knockwise report")
        appendLine(formatDate(item.createdAt) + " · " + (item.durationMs / 1000) + "s recording")
        val d = item.diagnosis
        if (d == null) {
            appendLine()
            appendLine("Not analysed yet")
        } else {
            appendLine("Status: " + item.fixStatus.label())
            d.provider?.let { appendLine(if (it.startsWith("Asked")) it else "Analysed by $it") }
            appendLine()
            appendLine("Severity: " + d.severity.label)
            if (d.summary.isNotBlank()) appendLine(d.summary)
            appendLine()
            appendLine("Likely causes:")
            d.causes.forEachIndexed { i, c ->
                appendLine("${i + 1}. ${c.name} — ${(c.confidence * 100).toInt()}%" +
                    if (c.agreedBy.isNotEmpty()) " (agreed by ${c.agreedBy.joinToString(", ")})" else "")
                if (c.reason.isNotBlank()) appendLine("   ${c.reason}")
            }
            if (d.nextChecks.isNotEmpty()) {
                appendLine()
                appendLine("Checks:")
                d.nextChecks.forEachIndexed { i, check -> appendLine((if (i in item.checked) "[x] " else "[ ] ") + check) }
            }
        }
        d?.opinions?.takeIf { it.isNotEmpty() }?.let { ops ->
            appendLine()
            appendLine("What each AI said:")
            ops.forEach { o ->
                appendLine("${o.provider} (${o.severity.label}): ${o.summary}")
                o.topCauses.forEachIndexed { k, name -> appendLine("  ${k + 1}. $name") }
            }
        }
        d?.notes?.takeIf { it.isNotEmpty() }?.let { notes ->
            appendLine()
            notes.forEach { appendLine(it) }
        }
        val answers = item.ctx.describe()
        if (answers.isNotEmpty()) {
            appendLine()
            answers.forEach { appendLine(it) }
        }
        appendLine()
        append(DISCLAIMER)
    }
}
