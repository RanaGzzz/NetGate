package com.aistudio.netgate.diagnostics

/**
 * Plain-language and technical explanation of one diagnostic decision.
 */
data class DiagnosticPolicyExplanation(
    val source: DiagnosticEvidenceSource,
    val eventId: Long?,
    val subsystem: String,
    val matchedRule: String? = null,
    val ruleSupplier: String? = null,
    val exceptionApplied: String? = null,
    val precedence: String? = null,
    val attributedApp: String? = null,
    val enforcementAttempted: DiagnosticEnforcementOutcome = DiagnosticEnforcementOutcome.OUTCOME_UNAVAILABLE,
    val enforcementConfirmed: Boolean = false,
    val unavailable: List<String> = emptyList(),
    val plainLanguage: String,
    val technicalDetails: Map<String, String> = emptyMap()
)

object DiagnosticPolicyExplainer {
    fun explain(event: DiagnosticEvidenceEvent): DiagnosticPolicyExplanation {
        val subsystem = event.decisionSource ?: event.source.name
        val ruleSupplier = event.ruleListIdentity
        val enforcementConfirmed = event.enforcementOutcome == DiagnosticEnforcementOutcome.ENFORCEMENT_CONFIRMED
        val unavailable = buildList {
            if (event.matchedRule.isNullOrBlank()) add("matched rule")
            if (ruleSupplier.isNullOrBlank()) add("rule or list identity")
            if (event.precedence.isNullOrBlank()) add("precedence")
            if (event.appAttribution?.primaryPackage.isNullOrBlank()) add("app attribution")
            if (event.enforcementOutcome == DiagnosticEnforcementOutcome.OUTCOME_UNAVAILABLE) add("enforcement result")
            if (event.provenance == null) add("provenance")
        }
        val plain = buildString {
            append("Subsystem ${subsystem} evaluated ${event.domain ?: "this request"}. ")
            append("Decision: ${event.decision}. ")
            if (!event.matchedRule.isNullOrBlank()) append("Matched rule: ${event.matchedRule}. ") else append("No matched rule is recorded. ")
            if (!ruleSupplier.isNullOrBlank()) append("Rule supplied by: $ruleSupplier. ")
            if (!event.exception.isNullOrBlank()) append("Exception or override: ${event.exception}. ")
            if (!event.precedence.isNullOrBlank()) append("Precedence: ${event.precedence}. ")
            val app = event.appAttribution?.primaryPackage
            if (!app.isNullOrBlank()) append("Attributed app: $app. ") else append("Attributed app: unknown. ")
            append("Enforcement attempted: ${event.enforcementOutcome}. ")
            append(if (enforcementConfirmed) "Enforcement was confirmed." else "Enforcement was not confirmed.")
            if (unavailable.isNotEmpty()) append(" Unavailable: ${unavailable.joinToString()}.")
        }
        return DiagnosticPolicyExplanation(
            source = event.source,
            eventId = event.id,
            subsystem = subsystem,
            matchedRule = event.matchedRule,
            ruleSupplier = ruleSupplier,
            exceptionApplied = event.exception,
            precedence = event.precedence,
            attributedApp = event.appAttribution?.primaryPackage,
            enforcementAttempted = event.enforcementOutcome,
            enforcementConfirmed = enforcementConfirmed,
            unavailable = unavailable,
            plainLanguage = plain,
            technicalDetails = linkedMapOf(
                "decision" to event.decision.name,
                "decisionSource" to (event.decisionSource ?: "unknown"),
                "completeness" to event.completeness.name,
                "enforcementOutcome" to event.enforcementOutcome.name,
                "provenance" to (event.provenance?.source?.name ?: "unknown")
            )
        )
    }
}

typealias DiagnosticExplanation = DiagnosticPolicyExplanation
typealias DiagnosticPolicyExplainability = DiagnosticPolicyExplanation