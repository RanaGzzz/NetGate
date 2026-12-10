package com.aistudio.netgate.service

import com.aistudio.netgate.selftest.SelfTestReport
import com.aistudio.netgate.selftest.SelfTestRunSummary
import com.aistudio.netgate.selftest.TestResult
import com.aistudio.netgate.selftest.TestSummary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object DiagnosticsReportBuilder {

    fun build(
        logs: List<AppLogEntry> = emptyList(),
        selfTestResults: List<TestResult> = emptyList(),
        selfTestSummary: SelfTestRunSummary? = null,
        backdropCaptureSummary: String? = null,
        nowMs: Long = System.currentTimeMillis()
    ): String {
        val failedNames = selfTestResults.filter { it.isFailing }.map { it.name }
        val selfTestLine = when {
            selfTestResults.isNotEmpty() -> {
                val summary = TestSummary.of(selfTestResults)
                buildString {
                    append("Self-test: ${summary.pass} pass, ${summary.fail} fail, ${summary.warn} warn, ${summary.skip} skip, ${summary.notSupported} n/a")
                    if (failedNames.isNotEmpty()) {
                        append(". Failed: ${failedNames.joinToString(", ")}")
                    }
                }
            }
            selfTestSummary != null -> {
                "Self-test: ${selfTestSummary.pass} pass, ${selfTestSummary.fail} fail, ${selfTestSummary.warn} warn, ${selfTestSummary.skip} skip, ${selfTestSummary.notSupported} n/a"
            }
            else -> "No self-test run yet"
        }

        val formatter = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
        val raw = buildString {
            appendLine("=== NetGate Diagnostics Report ===")
            appendLine(AppLogCollector.deviceAndAppMetadata())
            appendLine("Generated: ${formatter.format(Date(nowMs))}")
            appendLine(selfTestLine)
            if (!backdropCaptureSummary.isNullOrBlank()) {
                appendLine("Backdrop capture:")
                appendLine(backdropCaptureSummary)
            }
            appendLine("=================================")
            appendLine(AppLogCollector.formatForExport(logs))
        }

        return raw.lineSequence().joinToString("\n") { line ->
            AppLogCollector.sanitizeBrowsingHostnames(SelfTestReport.redact(line))
        }
    }
}
