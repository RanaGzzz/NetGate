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
    val exceptionCount: Int = 0,
    val structuredExceptions: List<DiagnosticExceptionEvidence> = emptyList(),
    val precedence: String? = null,
    val attributedApp: String? = null,
    val enforcementAttempted: DiagnosticEnforcementOutcome = DiagnosticEnforcementOutcome.OUTCOME_UNAVAILABLE,
    val enforcementConfirmed: Boolean = false,
    val unavailable: List<String> = emptyList(),
    val plainLanguage: String,
    val technicalDetails: Map<String, String> = emptyMap()
)

object DiagnosticPolicyExplainer {
    fun explain(
        event: DiagnosticEvidenceEvent,
        privacy: DiagnosticPresentationPrivacy = DiagnosticPresentationPrivacy.DEFAULT
    ): DiagnosticPolicyExplanation {
        val subsystem = event.decisionSource ?: event.source.name
        val ruleSupplier = event.ruleListIdentity
        val enforcementConfirmed = event.enforcementOutcome == DiagnosticEnforcementOutcome.ENFORCEMENT_CONFIRMED
        val legacyExceptionPresent = !event.exception.isNullOrBlank()
        val exceptionCount = event.exceptions.size + if (legacyExceptionPresent) 1 else 0
        val unavailable = buildList {
            if (event.matchedRule.isNullOrBlank()) add("matched rule")
            if (ruleSupplier.isNullOrBlank()) add("rule or list identity")
            if (event.precedence.isNullOrBlank()) add("precedence")
            if (event.appAttribution?.primaryPackage.isNullOrBlank()) add("app attribution")
            if (event.enforcementOutcome == DiagnosticEnforcementOutcome.OUTCOME_UNAVAILABLE) add("enforcement result")
            if (event.provenance == null) add("provenance")
        }
        val plain = buildString {
            append("Subsystem ${subsystem} evaluated this request. ")
            append("Decision: ${event.decision}. ")
            if (privacy == DiagnosticPresentationPrivacy.DETAILED) {
                if (!event.domain.isNullOrBlank()) append("Domain: ${event.domain}. ")
                if (!event.matchedRule.isNullOrBlank()) append("Matched rule: ${event.matchedRule}. ") else append("No matched rule is recorded. ")
                if (!ruleSupplier.isNullOrBlank()) append("Rule supplied by: $ruleSupplier. ")
                if (legacyExceptionPresent) append("Exception or override: ${event.exception}. ")
                event.exceptions.forEach { exception ->
                    append("Structured exception: ${exception.kind.name}")
                    if (!exception.matchedRuleDomain.isNullOrBlank()) {
                        append(" matched domain: ${exception.matchedRuleDomain}")
                    }
                    append(". ")
                }
            } else {
                if (!event.matchedRule.isNullOrBlank()) append("A matched rule is recorded. ") else append("No matched rule is recorded. ")
                if (!ruleSupplier.isNullOrBlank()) append("A rule or list identity is recorded. ")
                if (exceptionCount > 0) append("Exceptions or overrides recorded: $exceptionCount. ")
            }
            if (!event.precedence.isNullOrBlank()) append("Precedence: ${event.precedence}. ")
            val app = event.appAttribution?.primaryPackage
            if (privacy == DiagnosticPresentationPrivacy.DETAILED) {
                if (!app.isNullOrBlank()) append("Attributed app: $app. ") else append("Attributed app: unavailable. ")
            } else {
                if (!app.isNullOrBlank()) append("An attributed app is recorded. ") else append("Attributed app: unavailable. ")
            }
            append("Enforcement attempted: ${event.enforcementOutcome}. ")
            when (event.enforcementOutcome) {
                DiagnosticEnforcementOutcome.ENFORCEMENT_FAILED -> append("The local enforcement operation failed. ")
                DiagnosticEnforcementOutcome.ENFORCEMENT_CONFIRMED -> append("Enforcement was confirmed. ")
                DiagnosticEnforcementOutcome.ENFORCEMENT_ATTEMPTED -> append("This records local write acceptance only, not remote receipt or prevention. ")
                DiagnosticEnforcementOutcome.BLOCK_DECISION_MADE -> append("This is a policy decision, not confirmed enforcement. ")
                else -> append("Enforcement was not confirmed. ")
            }
            if (unavailable.isNotEmpty()) append(" Unavailable: ${unavailable.joinToString()}.")
        }
        return DiagnosticPolicyExplanation(
            source = event.source,
            eventId = event.id,
            subsystem = subsystem,
            matchedRule = event.matchedRule,
            ruleSupplier = ruleSupplier,
            exceptionApplied = if (privacy == DiagnosticPresentationPrivacy.DETAILED) {
                event.exception
            } else {
                null
            },
            exceptionCount = exceptionCount,
            structuredExceptions = if (privacy == DiagnosticPresentationPrivacy.DETAILED) {
                event.exceptions.toList()
            } else {
                emptyList()
            },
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