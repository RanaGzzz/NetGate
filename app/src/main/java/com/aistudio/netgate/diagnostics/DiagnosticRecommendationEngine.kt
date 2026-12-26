package com.aistudio.netgate.diagnostics

/**
 * Deterministic, read-only recommendation generation from one existing
 * diagnostic evidence snapshot.
 *
 * The engine does not collect evidence, persist data, transmit data, run AI,
 * use heuristic correlations, or change policy, settings, or enforcement.
 */
object DiagnosticRecommendationEngine {

    private const val INVALID_TIMESTAMP_LIMITATION =
        "Snapshot collection timestamp is unavailable; recommendations were withheld because freshness cannot be established."
    private const val INCONSISTENT_COUNTERS_LIMITATION =
        "Evidence counters are internally inconsistent; recommendations were withheld."

    private val BASE_LIMITATIONS = listOf(
        "Recommendations are read-only and do not change network policy, enforcement, or settings.",
        "Recommendations reflect observed diagnostic evidence only.",
        "Missing evidence is not proof that protection failed or that no activity occurred.",
        "Heuristic correlation is not used for recommendations."
    )

    fun generate(snapshot: DiagnosticEvidenceSnapshot): DiagnosticRecommendationReport {
        val intelligence = DiagnosticEvidenceIntelligenceEngine.analyze(snapshot)
        val explainability = DiagnosticExplainabilityAggregator.aggregate(snapshot)
        return generate(intelligence, explainability)
    }

    fun generate(
        intelligence: DiagnosticEvidenceIntelligence,
        explainability: DiagnosticExplainabilityAggregate
    ): DiagnosticRecommendationReport {
        if (intelligence.snapshotCollectedAtMs <= 0L ||
            explainability.snapshotCollectedAtMs <= 0L
        ) {
            return withheldReport(
                snapshotCollectedAtMs = intelligence.snapshotCollectedAtMs,
                withholdingReason = DiagnosticRecommendationWithholdingReason.INVALID_COLLECTION_TIMESTAMP,
                limitation = INVALID_TIMESTAMP_LIMITATION
            )
        }

        if (!areCountersConsistent(intelligence, explainability)) {
            return withheldReport(
                snapshotCollectedAtMs = intelligence.snapshotCollectedAtMs,
                withholdingReason = DiagnosticRecommendationWithholdingReason.INCONSISTENT_COUNTERS,
                limitation = INCONSISTENT_COUNTERS_LIMITATION
            )
        }

        val recommendations = buildList {
            failedSourceRecommendation(intelligence)?.let { add(it) }
            incompleteStructuredEvidenceRecommendation(intelligence)?.let { add(it) }
            unconfirmedEnforcementRecommendation(intelligence, explainability)?.let { add(it) }
            insufficientStructuredEvidenceRecommendation(intelligence, explainability)?.let { add(it) }
            unknownAttributionOrRuleInformationRecommendation(intelligence, explainability)?.let { add(it) }
        }.sortedBy { it.id.ordinal }

        return DiagnosticRecommendationReport(
            snapshotCollectedAtMs = intelligence.snapshotCollectedAtMs,
            recommendations = recommendations,
            limitations = BASE_LIMITATIONS
        )
    }

    private fun withheldReport(
        snapshotCollectedAtMs: Long,
        withholdingReason: DiagnosticRecommendationWithholdingReason,
        limitation: String
    ): DiagnosticRecommendationReport =
        DiagnosticRecommendationReport(
            snapshotCollectedAtMs = snapshotCollectedAtMs,
            recommendations = emptyList(),
            limitations = listOf(limitation) + BASE_LIMITATIONS,
            withholdingReason = withholdingReason
        )

    private fun failedSourceRecommendation(
        intelligence: DiagnosticEvidenceIntelligence
    ): DiagnosticRecommendation? {
        val failedSources = intelligence.sourceSummaries.filter {
            it.availability == DiagnosticEvidenceAvailability.UNKNOWN_OR_FAILED ||
                !it.collectionSucceeded
        }
        if (failedSources.isEmpty()) return null

        val totalSources = intelligence.sourceSummaries.size
        val evidence = mutableListOf(
            DiagnosticRecommendationEvidence(
                source = null,
                observedCount = failedSources.size,
                denominatorCount = totalSources,
                description = "Sources with failed or unavailable collection."
            )
        )
        failedSources.forEach { failed ->
            evidence += DiagnosticRecommendationEvidence(
                source = failed.source,
                observedCount = 1,
                denominatorCount = null,
                description = "Source collection was reported as failed or unavailable."
            )
        }

        return DiagnosticRecommendation(
            id = DiagnosticRecommendationId.SOURCE_COLLECTION_FAILED,
            category = DiagnosticRecommendationCategory.SOURCE_HEALTH,
            kind = DiagnosticRecommendationKind.USER_VERIFICATION_SUGGESTION,
            title = "Source collection did not complete",
            explanation = "Some diagnostic sources did not complete collection in this snapshot. " +
                "Retry refresh or inspect the source if you need complete evidence. " +
                "This does not show whether protection is enabled or working.",
            supportingEvidence = evidence,
            limitations = listOf(
                "A collection failure describes this snapshot only and does not prove protection failed."
            ),
            requiresUserVerification = true
        )
    }

    private fun incompleteStructuredEvidenceRecommendation(
        intelligence: DiagnosticEvidenceIntelligence
    ): DiagnosticRecommendation? {
        val structuredSources = intelligence.sourceSummaries.filter {
            it.availability == DiagnosticEvidenceAvailability.STRUCTURED_AVAILABLE &&
                it.collectionSucceeded
        }
        val totalStructuredEvents = structuredSources.sumOf { it.eventCount }
        if (totalStructuredEvents <= 0) return null

        val partialCount = structuredSources.sumOf {
            it.completenessCounts[DiagnosticEvidenceCompleteness.PARTIAL] ?: 0
        }
        val unknownCount = structuredSources.sumOf {
            it.completenessCounts[DiagnosticEvidenceCompleteness.UNKNOWN] ?: 0
        }
        if (partialCount + unknownCount <= 0) return null

        return DiagnosticRecommendation(
            id = DiagnosticRecommendationId.INCOMPLETE_STRUCTURED_EVIDENCE,
            category = DiagnosticRecommendationCategory.EVIDENCE_QUALITY,
            kind = DiagnosticRecommendationKind.EVIDENCE_BACKED_INTERPRETATION,
            title = "Structured evidence is incomplete",
            explanation = "Some structured events have partial or unknown completeness. " +
                "Explanations for those events may be incomplete.",
            supportingEvidence = listOf(
                DiagnosticRecommendationEvidence(
                    source = null,
                    observedCount = partialCount,
                    denominatorCount = totalStructuredEvents,
                    description = "Structured events with partial completeness."
                ),
                DiagnosticRecommendationEvidence(
                    source = null,
                    observedCount = unknownCount,
                    denominatorCount = totalStructuredEvents,
                    description = "Structured events with unknown completeness."
                )
            ),
            limitations = listOf(
                "Incomplete fields do not prove that a rule failed or that protection is absent."
            ),
            requiresUserVerification = false
        )
    }

    private fun unconfirmedEnforcementRecommendation(
        intelligence: DiagnosticEvidenceIntelligence,
        explainability: DiagnosticExplainabilityAggregate
    ): DiagnosticRecommendation? {
        val total = intelligence.totalEventInstances
        if (total <= 0) return null

        val ruleMatched = intelligence.enforcementCounts[
            DiagnosticEnforcementOutcome.RULE_MATCHED
        ] ?: 0
        val blockDecisionMade = intelligence.enforcementCounts[
            DiagnosticEnforcementOutcome.BLOCK_DECISION_MADE
        ] ?: 0
        val attempted = explainability.eventCountWithEnforcementAttempt
        val confirmed = explainability.eventCountWithConfirmedEnforcement
        val unavailable = intelligence.enforcementCounts[
            DiagnosticEnforcementOutcome.OUTCOME_UNAVAILABLE
        ] ?: 0
        val unconfirmed = total - confirmed
        if (unconfirmed <= 0) return null

        return DiagnosticRecommendation(
            id = DiagnosticRecommendationId.ENFORCEMENT_OUTCOMES_NOT_CONFIRMED,
            category = DiagnosticRecommendationCategory.ENFORCEMENT_VERIFICATION,
            kind = DiagnosticRecommendationKind.EVIDENCE_BACKED_INTERPRETATION,
            title = "Enforcement is not confirmed in this snapshot",
            explanation = "Some events in this snapshot do not have confirmed enforcement. " +
                "A rule match or block decision is not proof that enforcement occurred; " +
                "only a confirmed enforcement outcome shows observed enforcement.",
            supportingEvidence = listOf(
                DiagnosticRecommendationEvidence(
                    source = null,
                    observedCount = ruleMatched,
                    denominatorCount = total,
                    description = "Events with a rule matched outcome."
                ),
                DiagnosticRecommendationEvidence(
                    source = null,
                    observedCount = blockDecisionMade,
                    denominatorCount = total,
                    description = "Events with a block decision made outcome."
                ),
                DiagnosticRecommendationEvidence(
                    source = null,
                    observedCount = attempted,
                    denominatorCount = total,
                    description = "Events with an enforcement attempt or confirmed enforcement."
                ),
                DiagnosticRecommendationEvidence(
                    source = null,
                    observedCount = confirmed,
                    denominatorCount = total,
                    description = "Events with confirmed enforcement."
                ),
                DiagnosticRecommendationEvidence(
                    source = null,
                    observedCount = unavailable,
                    denominatorCount = total,
                    description = "Events with an unavailable enforcement outcome."
                ),
                DiagnosticRecommendationEvidence(
                    source = null,
                    observedCount = unconfirmed,
                    denominatorCount = total,
                    description = "Events without confirmed enforcement."
                )
            ),
            limitations = listOf(
                "Unconfirmed enforcement is an evidence gap and does not show that protection failed."
            ),
            requiresUserVerification = false
        )
    }

    private fun insufficientStructuredEvidenceRecommendation(
        intelligence: DiagnosticEvidenceIntelligence,
        explainability: DiagnosticExplainabilityAggregate
    ): DiagnosticRecommendation? {
        val structuredSources = intelligence.sourceSummaries.filter {
            it.availability == DiagnosticEvidenceAvailability.STRUCTURED_AVAILABLE &&
                it.collectionSucceeded
        }
        val structuredEventCount = structuredSources.sumOf { it.eventCount }
        if (explainability.structuredSourceCount > 0 && structuredEventCount > 0) return null

        val totalSources = intelligence.sourceSummaries.size
        val eventDenominator = intelligence.totalEventInstances.takeIf { it > 0 }
        val limitations = mutableListOf(
            "This is insufficient evidence, not a recommendation to review or change a setting."
        )
        if (explainability.statusOnlySourceCount > 0) {
            limitations += "Status-only sources do not provide structured diagnostic events."
        }

        return DiagnosticRecommendation(
            id = DiagnosticRecommendationId.INSUFFICIENT_STRUCTURED_EVIDENCE,
            category = DiagnosticRecommendationCategory.COVERAGE,
            kind = DiagnosticRecommendationKind.INSUFFICIENT_EVIDENCE,
            title = "Structured evidence is insufficient",
            explanation = "This snapshot does not contain enough structured diagnostic evidence " +
                "to assess protection. Missing structured evidence is not proof that protection " +
                "is working or not working.",
            supportingEvidence = listOf(
                DiagnosticRecommendationEvidence(
                    source = null,
                    observedCount = explainability.structuredSourceCount,
                    denominatorCount = totalSources,
                    description = "Structured sources available."
                ),
                DiagnosticRecommendationEvidence(
                    source = null,
                    observedCount = explainability.statusOnlySourceCount,
                    denominatorCount = totalSources,
                    description = "Status-only sources."
                ),
                DiagnosticRecommendationEvidence(
                    source = null,
                    observedCount = structuredEventCount,
                    denominatorCount = eventDenominator,
                    description = "Structured events observed."
                )
            ),
            limitations = limitations,
            requiresUserVerification = false
        )
    }

    private fun unknownAttributionOrRuleInformationRecommendation(
        intelligence: DiagnosticEvidenceIntelligence,
        explainability: DiagnosticExplainabilityAggregate
    ): DiagnosticRecommendation? {
        val total = intelligence.totalEventInstances
        if (total <= 0) return null

        val unknownAttribution = explainability.unknownAttributionCount
        val missingMatchedRule = explainability.missingMatchedRuleCount
        val unknownProvenance = intelligence.unknownProvenanceEventCount
        if (unknownAttribution + missingMatchedRule + unknownProvenance <= 0) return null

        return DiagnosticRecommendation(
            id = DiagnosticRecommendationId.UNKNOWN_ATTRIBUTION_OR_RULE_INFORMATION,
            category = DiagnosticRecommendationCategory.ATTRIBUTION_QUALITY,
            kind = DiagnosticRecommendationKind.EVIDENCE_BACKED_INTERPRETATION,
            title = "App attribution or rule information is incomplete",
            explanation = "Some structured events have unknown app attribution or missing rule " +
                "or provenance information. Per-app and rule-level conclusions are limited for " +
                "those events.",
            supportingEvidence = listOf(
                DiagnosticRecommendationEvidence(
                    source = null,
                    observedCount = unknownAttribution,
                    denominatorCount = total,
                    description = "Events with unknown app attribution."
                ),
                DiagnosticRecommendationEvidence(
                    source = null,
                    observedCount = missingMatchedRule,
                    denominatorCount = total,
                    description = "Events without matched-rule information."
                ),
                DiagnosticRecommendationEvidence(
                    source = null,
                    observedCount = unknownProvenance,
                    denominatorCount = total,
                    description = "Events without identified provenance information."
                )
            ),
            limitations = listOf(
                "Unknown attribution or provenance does not identify a specific app, domain, filter list, or rule."
            ),
            requiresUserVerification = false
        )
    }

    private fun areCountersConsistent(
        intelligence: DiagnosticEvidenceIntelligence,
        explainability: DiagnosticExplainabilityAggregate
    ): Boolean {
        val total = intelligence.totalEventInstances
        if (total < 0) return false
        if (intelligence.snapshotCollectedAtMs != explainability.snapshotCollectedAtMs) return false
        if (intelligence.validTimestampCount < 0 || intelligence.invalidTimestampCount < 0) return false
        if (intelligence.validTimestampCount + intelligence.invalidTimestampCount != total) return false
        if (intelligence.distinctDomainCount < 0) return false
        if (intelligence.attributedEventCount < 0 || intelligence.unknownAttributionEventCount < 0) return false
        if (intelligence.attributedEventCount + intelligence.unknownAttributionEventCount != total) return false
        if (intelligence.unknownFilterListEventCount < 0 || intelligence.unknownFilterListEventCount > total) return false
        if (intelligence.unknownProvenanceEventCount < 0 || intelligence.unknownProvenanceEventCount > total) return false

        if (intelligence.decisionCounts.values.any { it < 0 }) return false
        if (intelligence.sourceCounts.values.any { it < 0 }) return false
        if (intelligence.enforcementCounts.values.any { it < 0 }) return false
        if (intelligence.completenessCounts.values.any { it < 0 }) return false
        if (intelligence.decisionCounts.values.sum() != total) return false
        if (intelligence.sourceCounts.values.sum() != total) return false
        if (intelligence.enforcementCounts.values.sum() != total) return false
        if (intelligence.completenessCounts.values.sum() != total) return false

        if (intelligence.sourceSummaries.any { it.eventCount < 0 }) return false
        if (intelligence.sourceSummaries.any { summary ->
                summary.completenessCounts.values.any { it < 0 }
            }
        ) return false
        if (intelligence.sourceSummaries.sumOf { it.eventCount } != total) return false
        if (intelligence.sourceSummaries.sumOf { summary ->
                summary.completenessCounts.values.sum()
            } != total
        ) return false

        if (explainability.totalEventInstances != total) return false
        if (explainability.denominatorEventCount != total) return false
        if (explainability.sourceSummaries.size != intelligence.sourceSummaries.size) return false

        val explainabilityCounts = listOf(
            explainability.eventCountWithDecisionSource,
            explainability.eventCountWithMatchedRule,
            explainability.eventCountWithPrecedence,
            explainability.eventCountWithException,
            explainability.eventCountWithAppAttribution,
            explainability.eventCountWithEnforcementAttempt,
            explainability.eventCountWithConfirmedEnforcement,
            explainability.unknownAttributionCount,
            explainability.missingDecisionSourceCount,
            explainability.missingMatchedRuleCount,
            explainability.missingPrecedenceCount,
            explainability.missingAppAttributionCount,
            explainability.missingEnforcementOutcomeCount
        )
        if (explainabilityCounts.any { it < 0 || it > total }) return false
        if (explainability.eventCountWithAppAttribution != intelligence.attributedEventCount) return false
        if (explainability.unknownAttributionCount != intelligence.unknownAttributionEventCount) return false
        if (explainability.eventCountWithAppAttribution + explainability.unknownAttributionCount != total) return false
        if (explainability.eventCountWithDecisionSource + explainability.missingDecisionSourceCount != total) return false
        if (explainability.eventCountWithMatchedRule + explainability.missingMatchedRuleCount != total) return false
        if (explainability.eventCountWithPrecedence + explainability.missingPrecedenceCount != total) return false
        if (explainability.eventCountWithConfirmedEnforcement > explainability.eventCountWithEnforcementAttempt) return false

        val expectedAttemptCount =
            (intelligence.enforcementCounts[DiagnosticEnforcementOutcome.ENFORCEMENT_ATTEMPTED] ?: 0) +
                (intelligence.enforcementCounts[DiagnosticEnforcementOutcome.ENFORCEMENT_CONFIRMED] ?: 0)
        if (explainability.eventCountWithEnforcementAttempt != expectedAttemptCount) return false
        if (explainability.eventCountWithConfirmedEnforcement !=
            (intelligence.enforcementCounts[DiagnosticEnforcementOutcome.ENFORCEMENT_CONFIRMED] ?: 0)
        ) return false
        if (explainability.missingEnforcementOutcomeCount !=
            (intelligence.enforcementCounts[DiagnosticEnforcementOutcome.OUTCOME_UNAVAILABLE] ?: 0)
        ) return false

        val structuredSourceCount = intelligence.sourceSummaries.count {
            it.availability == DiagnosticEvidenceAvailability.STRUCTURED_AVAILABLE
        }
        val statusOnlySourceCount = intelligence.sourceSummaries.count {
            it.availability == DiagnosticEvidenceAvailability.STATUS_ONLY
        }
        val failedSourceCount = intelligence.sourceSummaries.count {
            it.availability == DiagnosticEvidenceAvailability.UNKNOWN_OR_FAILED ||
                !it.collectionSucceeded
        }
        if (explainability.structuredSourceCount != structuredSourceCount) return false
        if (explainability.statusOnlySourceCount != statusOnlySourceCount) return false
        if (explainability.failedSourceCount != failedSourceCount) return false

        return true
    }
}
