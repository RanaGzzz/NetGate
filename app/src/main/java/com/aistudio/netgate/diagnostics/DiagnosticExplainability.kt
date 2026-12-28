package com.aistudio.netgate.diagnostics

/**
 * Deterministic, read-only aggregate explainability derived from an existing
 * [DiagnosticEvidenceSnapshot].
 *
 * This component reuses [DiagnosticPolicyExplainer] for per-event interpretation.
 * It does not collect evidence, persist data, transmit data, run AI, recommend
 * actions, or change enforcement.
 *
 * Aggregate output contains counts and availability information only. It never
 * exposes individual domain names, package names, filter-list identities,
 * provenance identifiers, or source URLs.
 */
data class DiagnosticExplainabilityAggregate(
    val snapshotCollectedAtMs: Long,
    val denominatorEventCount: Int,
    val totalEventInstances: Int,
    val eventCountWithDecisionSource: Int,
    val eventCountWithMatchedRule: Int,
    val eventCountWithPrecedence: Int,
    val eventCountWithException: Int,
    /**
     * Events whose app attribution is resolved according to
     * [DiagnosticEvidenceIntelligenceEngine]. This follows the intelligence
     * model's validity rule: resolved attribution with at least one non-blank
     * package. It is not the same as a usable primary package; a shared-UID
     * attribution can be resolved without a primary package.
     */
    val eventCountWithAppAttribution: Int,
    val eventCountWithEnforcementAttempt: Int,
    val eventCountWithConfirmedEnforcement: Int,
    val eventCountWithFailedEnforcement: Int,
    val unknownAttributionCount: Int,
    val missingDecisionSourceCount: Int,
    val missingMatchedRuleCount: Int,
    val missingPrecedenceCount: Int,
    val missingAppAttributionCount: Int,
    val missingEnforcementOutcomeCount: Int,
    val structuredSourceCount: Int,
    val statusOnlySourceCount: Int,
    val failedSourceCount: Int,
    val sourceSummaries: List<DiagnosticSourceSummary>,
    val limitations: List<String>
)

object DiagnosticExplainabilityAggregator {

    fun aggregate(snapshot: DiagnosticEvidenceSnapshot): DiagnosticExplainabilityAggregate =
        aggregate(DiagnosticEvidenceIntelligenceEngine.analyze(snapshot), snapshot)

    /**
     * Reuses an existing [DiagnosticEvidenceIntelligence] for the same snapshot so
     * callers do not run intelligence analysis a second time.
     */
    fun aggregate(
        intelligence: DiagnosticEvidenceIntelligence,
        snapshot: DiagnosticEvidenceSnapshot
    ): DiagnosticExplainabilityAggregate {
        var withDecisionSource = 0
        var withMatchedRule = 0
        var withPrecedence = 0
        var withException = 0
        var withEnforcementAttempt = 0
        var withConfirmedEnforcement = 0
        var withFailedEnforcement = 0
        var missingEnforcementOutcome = 0

        snapshot.events.forEach { event ->
            val explanation = DiagnosticPolicyExplainer.explain(event)

            if (!event.decisionSource.isNullOrBlank()) withDecisionSource++
            if (!explanation.matchedRule.isNullOrBlank()) withMatchedRule++
            if (!explanation.precedence.isNullOrBlank()) withPrecedence++
            if (!event.exception.isNullOrBlank() || event.exceptions.isNotEmpty()) withException++
            if (event.enforcementOutcome == DiagnosticEnforcementOutcome.ENFORCEMENT_ATTEMPTED ||
                event.enforcementOutcome == DiagnosticEnforcementOutcome.ENFORCEMENT_CONFIRMED
            ) {
                withEnforcementAttempt++
            }
            if (event.enforcementOutcome == DiagnosticEnforcementOutcome.ENFORCEMENT_CONFIRMED) {
                withConfirmedEnforcement++
            }
            if (event.enforcementOutcome == DiagnosticEnforcementOutcome.ENFORCEMENT_FAILED) {
                withFailedEnforcement++
            }
            if (event.enforcementOutcome == DiagnosticEnforcementOutcome.OUTCOME_UNAVAILABLE) {
                missingEnforcementOutcome++
            }
        }

        val total = snapshot.events.size
        val sourceSummaries = intelligence.sourceSummaries
        val structuredSourceCount = sourceSummaries.count {
            it.availability == DiagnosticEvidenceAvailability.STRUCTURED_AVAILABLE
        }
        val statusOnlySourceCount = sourceSummaries.count {
            it.availability == DiagnosticEvidenceAvailability.STATUS_ONLY
        }
        val failedSourceCount = sourceSummaries.count {
            it.availability == DiagnosticEvidenceAvailability.UNKNOWN_OR_FAILED ||
                !it.collectionSucceeded
        }

        val limitations = buildList {
            add("Counts reflect observed diagnostic evidence only.")
            add("Heuristic correlation is not proof of causality.")
            add("Missing evidence is not proof that an activity did not occur.")
            val hasFailedSource = sourceSummaries.any {
                it.availability == DiagnosticEvidenceAvailability.UNKNOWN_OR_FAILED ||
                    !it.collectionSucceeded
            }
            if (hasFailedSource) {
                add("Some source evidence is unavailable or incomplete.")
            }
            val hasStatusOnlySource = sourceSummaries.any {
                it.availability == DiagnosticEvidenceAvailability.STATUS_ONLY
            }
            if (hasStatusOnlySource) {
                add("Some sources are status-only and did not supply structured diagnostic events.")
            }
            val hasIncompleteEvidence = intelligence.completenessCounts.any { (key, value) ->
                value > 0 && key != DiagnosticEvidenceCompleteness.COMPLETE
            }
            if (hasIncompleteEvidence) {
                add("Some evidence is incomplete.")
            }
            if (total == 0) {
                add("No diagnostic activity was observed in this snapshot.")
            }
            add("No enforcement, policy, or settings were changed.")
            add("Privacy scope for exposed domain and filter-list names is unresolved and subject to product approval.")
        }

        return DiagnosticExplainabilityAggregate(
            snapshotCollectedAtMs = snapshot.collectedAtMs,
            denominatorEventCount = total,
            totalEventInstances = total,
            eventCountWithDecisionSource = withDecisionSource,
            eventCountWithMatchedRule = withMatchedRule,
            eventCountWithPrecedence = withPrecedence,
            eventCountWithException = withException,
            eventCountWithAppAttribution = intelligence.attributedEventCount,
            eventCountWithEnforcementAttempt = withEnforcementAttempt,
            eventCountWithConfirmedEnforcement = withConfirmedEnforcement,
            eventCountWithFailedEnforcement = withFailedEnforcement,
            unknownAttributionCount = intelligence.unknownAttributionEventCount,
            missingDecisionSourceCount = total - withDecisionSource,
            missingMatchedRuleCount = total - withMatchedRule,
            missingPrecedenceCount = total - withPrecedence,
            missingAppAttributionCount = total - intelligence.attributedEventCount,
            missingEnforcementOutcomeCount = missingEnforcementOutcome,
            structuredSourceCount = structuredSourceCount,
            statusOnlySourceCount = statusOnlySourceCount,
            failedSourceCount = failedSourceCount,
            sourceSummaries = sourceSummaries,
            limitations = limitations
        )
    }
}