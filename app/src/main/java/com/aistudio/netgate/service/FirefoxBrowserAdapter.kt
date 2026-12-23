package com.aistudio.netgate.service

import com.aistudio.netgate.data.model.BrowserCapabilities
import com.aistudio.netgate.data.model.BrowserDiagnosticEvent
import com.aistudio.netgate.data.model.BrowserDiagnosticEventType
import com.aistudio.netgate.data.model.BrowserDiagnosticEvidenceSource
import com.aistudio.netgate.data.model.BrowserRuleCompilationResult
import com.aistudio.netgate.data.model.BrowserTarget
import com.aistudio.netgate.data.model.BrowserRuleUpdateResult
import com.aistudio.netgate.data.model.CompiledBrowserRule
import com.aistudio.netgate.data.model.SharedBrowserRuleSet
import org.json.JSONArray
import org.json.JSONObject

/**
 * Firefox for Android adapter.
 *
 * Firefox Android supports event-page WebExtensions with blocking webRequest.
 * This adapter generates and manages verified rule artifacts. It does not
 * install, activate, or control Firefox, and it does not use native messaging.
 */
class FirefoxBrowserAdapter(
    private val adapterVersion: Int = 1,
    private val nowMs: () -> Long = { System.currentTimeMillis() }
) : BrowserAdapter {

    override val target: BrowserTarget = BrowserTarget.FIREFOX_ANDROID
    override val interfaceVersion: Int = 1

    private val lock = Any()
    private var appliedVersion: String? = null
    private val knownGoodRules = linkedMapOf<String, List<CompiledBrowserRule>>()
    private val knownGoodText = linkedMapOf<String, String>()
    private var lastKnownGoodVersion: String? = null

    override fun capabilities(): BrowserCapabilities =
        BrowserRuleCompiler.capabilities(target)

    override fun currentRuleSetVersion(): String? = synchronized(lock) { appliedVersion }

    fun exportedRules(): List<CompiledBrowserRule> =
        synchronized(lock) { knownGoodRules[lastKnownGoodVersion].orEmpty() }

    fun exportedRuleLines(): List<String> =
        synchronized(lock) { knownGoodText[lastKnownGoodVersion].orEmpty().lines().filter { it.isNotBlank() } }

    fun exportedRuleText(): String =
        synchronized(lock) { knownGoodText[lastKnownGoodVersion].orEmpty() }

    /** Compatibility alias for callers that use Samsung-style naming. */
    fun exportedFilterText(): String = exportedRuleText()

    fun exportedArtifactText(): String = exportedRuleText()

    fun exportedRulesJson(): String {
        val array = JSONArray()
        for (rule in exportedRules()) {
            array.put(
                JSONObject()
                    .put("id", rule.id)
                    .put("target", rule.target.name)
                    .put("syntax", rule.syntax)
                    .put("rule", rule.rule)
                    .put("provenance", rule.provenance.toString())
            )
        }
        return array.toString()
    }

    fun lastKnownGoodVersion(): String? = synchronized(lock) { lastKnownGoodVersion }

    override fun compile(rules: SharedBrowserRuleSet): BrowserRuleCompilationResult =
        BrowserRuleCompiler.compile(rules.rules, target)

    override fun applyRuleSet(
        ruleSet: SharedBrowserRuleSet,
        result: BrowserRuleCompilationResult
    ): BrowserRuleUpdateResult {
        if (result.target != target) {
            recordError(ruleSet.version, "Compilation target mismatch.")
            return failure(ruleSet.version, "Compilation target mismatch.")
        }

        val validationMessage = validate(result.rules)
        if (validationMessage != null) {
            recordError(ruleSet.version, validationMessage)
            return failure(ruleSet.version, validationMessage)
        }

        val exported = result.rules.joinToString(separator = "\n") { it.rule }
        synchronized(lock) {
            knownGoodRules[ruleSet.version] = result.rules
            knownGoodText[ruleSet.version] = exported
            lastKnownGoodVersion = ruleSet.version
            appliedVersion = ruleSet.version
        }

        recordDiagnostics(ruleSet, result)
        return BrowserRuleUpdateResult(
            target = target,
            appliedVersion = ruleSet.version,
            ruleCount = result.rules.size,
            success = true,
            message = "Generated ${result.rules.size} Firefox-compatible rules."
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
                    ruleCount = exportedRules().size,
                    success = false,
                    message = "No matching last-known-good rule set."
                )
            }
            appliedVersion = restoreVersion
            lastKnownGoodVersion = restoreVersion
            return BrowserRuleUpdateResult(
                target = target,
                appliedVersion = restoreVersion,
                ruleCount = knownGoodRules[restoreVersion]?.size ?: 0,
                success = true,
                message = "Restored Firefox rule set $restoreVersion."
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
        for (rule in rules) {
            if (rule.target != target) return "Unsupported browser target."
            if (rule.rule.isBlank()) return "Empty Firefox rule."
            if (!rule.rule.startsWith("block|") && !rule.rule.startsWith("allow|")) {
                return "Firefox rule is not valid webRequest syntax."
            }
            val payload = rule.rule.substringAfter("|")
            if (payload.isBlank()) return "Missing Firefox rule target."
            if (rule.rule.contains("*")) return "Firefox rule broadens matching."
            if (rule.rule.contains(" ") || rule.rule.contains("\n")) return "Malformed Firefox rule."
            val payloadTarget = payload.substringBefore(":")
            val slashIndex = payloadTarget.indexOf("/")
            if (slashIndex == 0) return "Firefox rule broadens matching."
            if (slashIndex > 0 && payloadTarget.substring(0, slashIndex).isBlank()) return "Firefox rule broadens matching."
        }
        return null
    }

    private fun failure(version: String, message: String): BrowserRuleUpdateResult {
        return BrowserRuleUpdateResult(
            target = target,
            appliedVersion = appliedVersion.orEmpty(),
            ruleCount = exportedRules().size,
            success = false,
            message = message
        )
    }

    private fun recordDiagnostics(
        ruleSet: SharedBrowserRuleSet,
        result: BrowserRuleCompilationResult
    ) {
        for (rule in result.rules) {
            val allowed = rule.rule.startsWith("allow|")
            recordEvent(
                BrowserDiagnosticEvent(
                    id = 0L,
                    timestampMs = nowMs(),
                    browser = target,
                    adapterVersion = adapterVersion,
                    type = if (allowed) BrowserDiagnosticEventType.ALLOWED else BrowserDiagnosticEventType.BLOCKED,
                    hostname = rule.provenance.matchedRuleDomain,
                    reason = if (allowed) "Firefox-compatible exception" else "Firefox-compatible rule",
                    matchedRuleId = rule.id,
                    filterListId = rule.provenance.sourceListId,
                    filterListTitle = rule.provenance.sourceListTitle,
                    provenance = rule.provenance,
                    evidenceSource = if (allowed) BrowserDiagnosticEvidenceSource.EXCEPTION else BrowserDiagnosticEvidenceSource.RULE_MATCH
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
}