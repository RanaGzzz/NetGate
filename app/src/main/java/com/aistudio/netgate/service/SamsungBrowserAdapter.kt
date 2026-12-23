package com.aistudio.netgate.service

import com.aistudio.netgate.data.model.AdBlockProvenance
import com.aistudio.netgate.data.model.BrowserCapabilities
import com.aistudio.netgate.data.model.BrowserDiagnosticEvent
import com.aistudio.netgate.data.model.BrowserDiagnosticEventType
import com.aistudio.netgate.data.model.BrowserDiagnosticEvidenceSource
import com.aistudio.netgate.data.model.BrowserRuleCompilationResult
import com.aistudio.netgate.data.model.BrowserTarget
import com.aistudio.netgate.data.model.BrowserRuleUpdateResult
import com.aistudio.netgate.data.model.CompiledBrowserRule
import com.aistudio.netgate.data.model.SharedBrowserRuleSet

/**
 * Samsung Internet adapter.
 *
 * Samsung Internet consumes Adblock Plus filter syntax through a validated
 * content-provider integration. This adapter only generates and manages that
 * filter text. It does not register, enable, or control the browser.
 */
class SamsungBrowserAdapter(
    private val adapterVersion: Int = 1,
    private val nowMs: () -> Long = { System.currentTimeMillis() }
) : BrowserAdapter {

    override val target: BrowserTarget = BrowserTarget.SAMSUNG_INTERNET
    override val interfaceVersion: Int = 1

    private val lock = Any()
    private var appliedVersion: String? = null
    private val knownGoodRules = linkedMapOf<String, String>()
    private var lastKnownGoodVersion: String? = null

    override fun capabilities(): BrowserCapabilities =
        BrowserRuleCompiler.capabilities(target)

    override fun currentRuleSetVersion(): String? = synchronized(lock) { appliedVersion }

    fun exportedFilterText(): String? = synchronized(lock) { knownGoodRules[lastKnownGoodVersion] }

    fun lastKnownGoodVersion(): String? = synchronized(lock) { lastKnownGoodVersion }

    override fun compile(rules: SharedBrowserRuleSet): BrowserRuleCompilationResult =
        BrowserRuleCompiler.compile(rules.rules, target)

    override fun applyRuleSet(
        ruleSet: SharedBrowserRuleSet,
        result: BrowserRuleCompilationResult
    ): BrowserRuleUpdateResult {
        if (result.target != target) {
            recordError(ruleSet.version, "Compilation target mismatch.")
            return BrowserRuleUpdateResult(
                target = target,
                appliedVersion = appliedVersion.orEmpty(),
                ruleCount = synchronized(lock) { knownGoodRules[lastKnownGoodVersion]?.lineCount() ?: 0 },
                success = false,
                message = "Compilation target mismatch."
            )
        }

        val validationMessage = validate(result.rules)
        if (validationMessage != null) {
            recordError(ruleSet.version, validationMessage)
            return BrowserRuleUpdateResult(
                target = target,
                appliedVersion = appliedVersion.orEmpty(),
                ruleCount = synchronized(lock) { knownGoodRules[lastKnownGoodVersion]?.lineCount() ?: 0 },
                success = false,
                message = validationMessage
            )
        }

        val exported = result.rules.joinToString(separator = "\n") { it.rule }
        synchronized(lock) {
            knownGoodRules[ruleSet.version] = exported
            lastKnownGoodVersion = ruleSet.version
            appliedVersion = ruleSet.version
        }

        recordDiagnostics(ruleSet, result)
        return BrowserRuleUpdateResult(
            target = target,
            appliedVersion = ruleSet.version,
            ruleCount = result.rules.size,
            success = true,
            message = "Generated ${result.rules.size} Samsung-compatible rules."
        )
    }

    override fun rollback(previousVersion: String?): BrowserRuleUpdateResult {
        synchronized(lock) {
            val restoreVersion = when {
                previousVersion != null && knownGoodRules.containsKey(previousVersion) -> previousVersion
                previousVersion == null && lastKnownGoodVersion != null -> lastKnownGoodVersion
                else -> null
            }
            if (restoreVersion == null) {
                return BrowserRuleUpdateResult(
                    target = target,
                    appliedVersion = appliedVersion.orEmpty(),
                    ruleCount = knownGoodRules[lastKnownGoodVersion]?.lineCount() ?: 0,
                    success = false,
                    message = "No matching last-known-good rule set."
                )
            }
            appliedVersion = restoreVersion
            lastKnownGoodVersion = restoreVersion
            return BrowserRuleUpdateResult(
                target = target,
                appliedVersion = restoreVersion,
                ruleCount = knownGoodRules[restoreVersion]?.lineCount() ?: 0,
                success = true,
                message = "Restored Samsung rule set $restoreVersion."
            )
        }
    }

    override fun reportUnsupported(result: BrowserRuleCompilationResult) {
        for (issue in result.unsupported) {
            recordEvent(
                BrowserDiagnosticEvent(
                    id = 0L,
                    timestampMs = nowMs(),
                    browser = target,
                    adapterVersion = adapterVersion,
                    type = BrowserDiagnosticEventType.UNSUPPORTED,
                    hostname = "",
                    reason = issue.reason,
                    matchedRuleId = issue.ruleId,
                    unsupportedReason = issue.reason,
                    evidenceSource = BrowserDiagnosticEvidenceSource.COMPILATION
                )
            )
        }
    }

    private fun validate(rules: List<CompiledBrowserRule>): String? {
        if (rules.isEmpty()) return null
        for (rule in rules) {
            if (rule.target != target) return "Unsupported browser target."
            if (rule.rule.isBlank()) return "Empty Samsung rule."
            if (!rule.rule.startsWith("||") && !rule.rule.startsWith("@@||")) {
                return "Samsung rule is not valid Adblock Plus syntax."
            }
            if (rule.rule.contains("*")) return "Samsung rule broadens matching."
            if (rule.rule.contains(" ") || rule.rule.contains("\n")) return "Malformed Samsung rule."
        }
        return null
    }

    private fun recordDiagnostics(
        ruleSet: SharedBrowserRuleSet,
        result: BrowserRuleCompilationResult
    ) {
        for (rule in result.rules) {
            val blocked = !rule.rule.startsWith("@@")
            recordEvent(
                BrowserDiagnosticEvent(
                    id = 0L,
                    timestampMs = nowMs(),
                    browser = target,
                    adapterVersion = adapterVersion,
                    type = if (blocked) BrowserDiagnosticEventType.BLOCKED else BrowserDiagnosticEventType.ALLOWED,
                    hostname = rule.provenance.matchedRuleDomain,
                    reason = if (blocked) "Samsung-compatible rule" else "Samsung-compatible exception",
                    matchedRuleId = rule.id,
                    filterListId = rule.provenance.sourceListId,
                    filterListTitle = rule.provenance.sourceListTitle,
                    provenance = rule.provenance,
                    evidenceSource = if (blocked) BrowserDiagnosticEvidenceSource.RULE_MATCH else BrowserDiagnosticEvidenceSource.EXCEPTION
                )
            )
        }
        reportUnsupported(result)
    }

    private fun recordError(version: String, message: String) {
        recordEvent(
            BrowserDiagnosticEvent(
                id = 0L,
                timestampMs = nowMs(),
                browser = target,
                adapterVersion = adapterVersion,
                type = BrowserDiagnosticEventType.ERROR,
                hostname = "",
                reason = message,
                errorReason = message,
                evidenceSource = BrowserDiagnosticEvidenceSource.ADAPTER
            )
        )
    }

    private fun recordEvent(event: BrowserDiagnosticEvent) {
        BrowserDiagnosticsHub.recordEvent(event)
    }

    private fun String.lineCount(): Int = count { it == '\n' } + 1
}