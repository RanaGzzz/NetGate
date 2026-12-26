package com.aistudio.netgate.diagnostics

import java.time.Instant

/**
 * Deterministic, user-facing summary derived from evidence intelligence.
 *
 * This is informational only. It does not change enforcement, policy, settings,
 * or evidence.
 */
data class DiagnosticEvidenceSummary private constructor(
    val headline: String,
    val timeRange: String,
    val freshness: String,
    val details: List<String>,
    val limitations: List<String>
) {
    companion object {
        operator fun invoke(
            headline: String,
            timeRange: String,
            freshness: String,
            details: List<String>,
            limitations: List<String>
        ): DiagnosticEvidenceSummary =
            DiagnosticEvidenceSummary(
                headline = headline,
                timeRange = timeRange,
                freshness = freshness,
                details = java.util.Collections.unmodifiableList(details.toList()),
                limitations = java.util.Collections.unmodifiableList(limitations.toList())
            )
    }
}

/**
 * Deterministic summary generator.
 *
 * The generator uses existing intelligence and explainability aggregates. It
 * does not collect evidence, run AI, transmit data, or change enforcement.
 */
object DiagnosticEvidenceSummaryGenerator {

    fun generate(snapshot: DiagnosticEvidenceSnapshot): DiagnosticEvidenceSummary {
        val intelligence = DiagnosticEvidenceIntelligenceEngine.analyze(snapshot)
        val explainability = DiagnosticExplainabilityAggregator.aggregate(snapshot)
        return build(intelligence, explainability)
    }

    fun generate(intelligence: DiagnosticEvidenceIntelligence): DiagnosticEvidenceSummary =
        build(intelligence, null)

    fun generate(
        intelligence: DiagnosticEvidenceIntelligence,
        explainability: DiagnosticExplainabilityAggregate
    ): DiagnosticEvidenceSummary =
        build(intelligence, explainability)

    private fun build(
        intelligence: DiagnosticEvidenceIntelligence,
        explainability: DiagnosticExplainabilityAggregate?
    ): DiagnosticEvidenceSummary {
        val total = intelligence.totalEventInstances
        val headline = if (total == 0) {
            "No diagnostic events observed."
        } else {
            "Observed $total diagnostic event${if (total == 1) "" else "s"}."
        }

        val timeRange = if (intelligence.earliestValidTimestampMs == null ||
            intelligence.latestValidTimestampMs == null
        ) {
            "Time range: unavailable (no valid event timestamps)."
        } else {
            "Time range: ${formatTimestamp(intelligence.earliestValidTimestampMs)} to " +
                "${formatTimestamp(intelligence.latestValidTimestampMs)}."
        }

        val freshness = if (intelligence.snapshotCollectedAtMs > 0L) {
            "Evidence collection timestamp: ${formatTimestamp(intelligence.snapshotCollectedAtMs)}. " +
                "This is collection time, not event age or current protection status."
        } else {
            "Evidence collection timestamp: unavailable (invalid collection timestamp)."
        }

        val details = mutableListOf<String>()

        details += "Observed decisions: " +
            "blocked: ${intelligence.decisionCounts[DiagnosticDecision.BLOCKED] ?: 0}; " +
            "allowed: ${intelligence.decisionCounts[DiagnosticDecision.ALLOWED] ?: 0}; " +
            "passthrough: ${intelligence.decisionCounts[DiagnosticDecision.PASSTHROUGH] ?: 0}; " +
            "rewritten: ${intelligence.decisionCounts[DiagnosticDecision.REWRITTEN] ?: 0}; " +
            "unknown: ${intelligence.decisionCounts[DiagnosticDecision.UNKNOWN] ?: 0}; " +
            "unavailable: ${intelligence.decisionCounts[DiagnosticDecision.UNAVAILABLE] ?: 0} " +
            "(of $total events)."

        val dnsCount = intelligence.sourceCounts[DiagnosticEvidenceSource.DNS] ?: 0
        val sniCount = intelligence.sourceCounts[DiagnosticEvidenceSource.SNI] ?: 0
        val otherSourceCount = intelligence.totalEventInstances - dnsCount - sniCount
        details += "Sources: DNS $dnsCount; SNI $sniCount; " +
            "other (combined sources outside DNS and SNI) $otherSourceCount (of $total events)."

        val enforcementAttempted = explainability?.eventCountWithEnforcementAttempt
            ?: (intelligence.enforcementCounts[DiagnosticEnforcementOutcome.ENFORCEMENT_ATTEMPTED] ?: 0)
        val enforcementConfirmed = explainability?.eventCountWithConfirmedEnforcement
            ?: (intelligence.enforcementCounts[DiagnosticEnforcementOutcome.ENFORCEMENT_CONFIRMED] ?: 0)
        val enforcementUnavailable = explainability?.missingEnforcementOutcomeCount
            ?: (intelligence.enforcementCounts[DiagnosticEnforcementOutcome.OUTCOME_UNAVAILABLE] ?: 0)
        details += "Enforcement outcomes: " +
            "rule matched ${intelligence.enforcementCounts[DiagnosticEnforcementOutcome.RULE_MATCHED] ?: 0}; " +
            "block decision made ${intelligence.enforcementCounts[DiagnosticEnforcementOutcome.BLOCK_DECISION_MADE] ?: 0}; " +
            "attempted $enforcementAttempted; " +
            "confirmed $enforcementConfirmed; " +
            "unavailable $enforcementUnavailable (of $total events)."
        details += "Enforcement attempts: $enforcementAttempted of $total events; " +
            "confirmed enforcement: $enforcementConfirmed of $total events."

        val attributed = explainability?.eventCountWithAppAttribution
            ?: intelligence.attributedEventCount
        val unknownAttribution = explainability?.unknownAttributionCount
            ?: intelligence.unknownAttributionEventCount
        details += "App attribution: attributed $attributed; unknown $unknownAttribution."
        details += "Events with resolved app attribution: $attributed of $total events; " +
            "unknown app attribution: $unknownAttribution of $total events."

        details += "Events with a recorded decision source: " + decisionSourcePhrase(explainability, total)
        details += "Events with a matched rule: " + matchedRulePhrase(explainability, total)
        details += "Events with recorded precedence: " + precedencePhrase(explainability, total)
        details += "Events with an identified exception: " + exceptionPhrase(explainability, total)

        val completeCount = intelligence.completenessCounts[DiagnosticEvidenceCompleteness.COMPLETE] ?: 0
        val partialCount = intelligence.completenessCounts[DiagnosticEvidenceCompleteness.PARTIAL] ?: 0
        val unknownCompletenessCount = intelligence.completenessCounts[DiagnosticEvidenceCompleteness.UNKNOWN] ?: 0
        details += "Evidence completeness: " +
            "complete $completeCount; partial $partialCount; unknown $unknownCompletenessCount " +
            "(of $total events)."

        val structuredSourceCount = explainability?.structuredSourceCount
            ?: intelligence.sourceSummaries.count {
                it.availability == DiagnosticEvidenceAvailability.STRUCTURED_AVAILABLE
            }
        val statusOnlySourceCount = explainability?.statusOnlySourceCount
            ?: intelligence.sourceSummaries.count {
                it.availability == DiagnosticEvidenceAvailability.STATUS_ONLY
            }
        val failedSourceCount = explainability?.failedSourceCount
            ?: intelligence.sourceSummaries.count {
                it.availability == DiagnosticEvidenceAvailability.UNKNOWN_OR_FAILED ||
                    !it.collectionSucceeded
            }
        val sourceTotal = intelligence.sourceSummaries.size
        details += "Source availability: " +
            "structured $structuredSourceCount; status-only $statusOnlySourceCount; " +
            "failed $failedSourceCount (of $sourceTotal sources)."

        details += "Distinct domains observed: ${intelligence.distinctDomainCount}."
        val filterListIdentified = total - intelligence.unknownFilterListEventCount
        val provenanceIdentified = total - intelligence.unknownProvenanceEventCount
        details += "Events with identified filter-list information: $filterListIdentified of $total events."
        details += "Events with identified provenance: $provenanceIdentified of $total events."

        val limitations = mutableListOf<String>()
        limitations += "Counts reflect observed diagnostic evidence only."
        limitations += "Heuristic correlation is not proof of causality."
        limitations += "Missing evidence is not proof that an activity did not occur."

        val hasUnavailableSource = intelligence.sourceSummaries.any {
            it.availability == DiagnosticEvidenceAvailability.UNKNOWN_OR_FAILED ||
                !it.collectionSucceeded
        }
        if (hasUnavailableSource) {
            limitations += "Some source evidence is unavailable or incomplete."
        }

        val hasStatusOnlySource = intelligence.sourceSummaries.any {
            it.availability == DiagnosticEvidenceAvailability.STATUS_ONLY
        }
        if (hasStatusOnlySource) {
            limitations += "Some sources are status-only and did not supply structured diagnostic events."
        }

        val hasIncompleteEvidence = intelligence.completenessCounts.any { (key, value) ->
            value > 0 && key != DiagnosticEvidenceCompleteness.COMPLETE
        }
        if (hasIncompleteEvidence) {
            limitations += "Some evidence is incomplete."
        }

        if (intelligence.totalEventInstances == 0) {
            limitations += "No diagnostic activity was observed in this snapshot."
        }

        limitations += "No enforcement, policy, or settings were changed."
        limitations += "Privacy scope for exposed domain and filter-list names is unresolved and subject to product approval."

        return DiagnosticEvidenceSummary(
            headline = headline,
            timeRange = timeRange,
            freshness = freshness,
            details = details,
            limitations = limitations
        )
    }

    private fun decisionSourcePhrase(
        explainability: DiagnosticExplainabilityAggregate?,
        total: Int
    ): String =
        if (explainability == null) {
            "unavailable (aggregate explainability was not provided)."
        } else {
            "${explainability.eventCountWithDecisionSource} of $total events."
        }

    private fun matchedRulePhrase(
        explainability: DiagnosticExplainabilityAggregate?,
        total: Int
    ): String =
        if (explainability == null) {
            "unavailable (aggregate explainability was not provided)."
        } else {
            "${explainability.eventCountWithMatchedRule} of $total events."
        }

    private fun precedencePhrase(
        explainability: DiagnosticExplainabilityAggregate?,
        total: Int
    ): String =
        if (explainability == null) {
            "unavailable (aggregate explainability was not provided)."
        } else {
            "${explainability.eventCountWithPrecedence} of $total events."
        }

    private fun exceptionPhrase(
        explainability: DiagnosticExplainabilityAggregate?,
        total: Int
    ): String =
        if (explainability == null) {
            "unavailable (aggregate explainability was not provided)."
        } else {
            "${explainability.eventCountWithException} of $total events."
        }

    private fun formatTimestamp(timestampMs: Long): String =
        if (timestampMs <= 0L) "unavailable" else Instant.ofEpochMilli(timestampMs).toString()
}