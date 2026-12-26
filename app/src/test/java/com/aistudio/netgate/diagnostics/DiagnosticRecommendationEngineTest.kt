package com.aistudio.netgate.diagnostics

import com.aistudio.netgate.data.model.AdBlockProvenance
import com.aistudio.netgate.data.model.AdRuleSource
import com.aistudio.netgate.data.model.DiagnosticEvidenceCategory
import com.aistudio.netgate.service.AppAttribution
import com.aistudio.netgate.service.AppAttributionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class DiagnosticRecommendationEngineTest {

    private fun knownAttribution(
        packageName: String = "com.example.app"
    ): AppAttribution =
        AppAttribution(
            uid = 1,
            type = AppAttributionType.EXACT,
            packages = listOf(packageName),
            primaryPackage = packageName,
            resolved = true
        )

    private fun knownProvenance(
        sourceListId: String = "list-id",
        sourceListTitle: String = "List title",
        matchedRuleDomain: String = "rule.example",
        ruleIdentifier: String = "rule-id"
    ): AdBlockProvenance =
        AdBlockProvenance(
            source = AdRuleSource.FILTER_LIST,
            sourceListId = sourceListId,
            sourceListTitle = sourceListTitle,
            matchedRuleDomain = matchedRuleDomain,
            ruleIdentifier = ruleIdentifier
        )

    private fun event(
        id: Long = 1L,
        timestampMs: Long = 1000L,
        source: DiagnosticEvidenceSource = DiagnosticEvidenceSource.ADBLOCK,
        domain: String? = "example.com",
        decision: DiagnosticDecision = DiagnosticDecision.BLOCKED,
        decisionSource: String? = "source",
        matchedRule: String? = "rule.example",
        ruleListIdentity: String? = "list-id",
        exception: String? = null,
        appAttribution: AppAttribution? = knownAttribution(),
        provenance: AdBlockProvenance? = knownProvenance(),
        completeness: DiagnosticEvidenceCompleteness = DiagnosticEvidenceCompleteness.COMPLETE,
        enforcementOutcome: DiagnosticEnforcementOutcome = DiagnosticEnforcementOutcome.BLOCK_DECISION_MADE,
        sourceDetails: Map<String, String> = emptyMap()
    ): DiagnosticEvidenceEvent =
        DiagnosticEvidenceEvent(
            id = id,
            timestampMs = timestampMs,
            source = source,
            category = DiagnosticEvidenceCategory.UNKNOWN_UNAVAILABLE,
            domain = domain,
            appAttribution = appAttribution,
            decision = decision,
            decisionSource = decisionSource,
            matchedRule = matchedRule,
            ruleListIdentity = ruleListIdentity,
            precedence = "first",
            exception = exception,
            provenance = provenance,
            completeness = completeness,
            enforcementOutcome = enforcementOutcome,
            sourceDetails = sourceDetails
        )

    private fun sourceSnapshot(
        source: DiagnosticEvidenceSource,
        availability: DiagnosticEvidenceAvailability,
        events: List<DiagnosticEvidenceEvent> = emptyList(),
        collectionSucceeded: Boolean = true
    ): DiagnosticEvidenceSourceSnapshot =
        DiagnosticEvidenceSourceSnapshot(
            source = source,
            availability = availability,
            events = events,
            status = null,
            collectionTimestampMs = 12345L,
            collectionSucceeded = collectionSucceeded
        )

    private fun snapshotOf(
        vararg sourceSnapshots: DiagnosticEvidenceSourceSnapshot,
        collectedAtMs: Long = 12345L
    ): DiagnosticEvidenceSnapshot =
        DiagnosticEvidenceSnapshot(
            collectedAtMs = collectedAtMs,
            sourceSnapshots = sourceSnapshots.toList()
        )

    private fun structuredSnapshot(
        events: List<DiagnosticEvidenceEvent> = listOf(event()),
        collectedAtMs: Long = 12345L
    ): DiagnosticEvidenceSnapshot =
        snapshotOf(
            sourceSnapshot(
                source = DiagnosticEvidenceSource.ADBLOCK,
                availability = DiagnosticEvidenceAvailability.STRUCTURED_AVAILABLE,
                events = events,
                collectionSucceeded = true
            ),
            collectedAtMs = collectedAtMs
        )

    private fun failedDnsSnapshot(): DiagnosticEvidenceSnapshot =
        snapshotOf(
            sourceSnapshot(
                source = DiagnosticEvidenceSource.DNS,
                availability = DiagnosticEvidenceAvailability.UNKNOWN_OR_FAILED,
                events = emptyList(),
                collectionSucceeded = false
            )
        )

    private fun statusOnlyDnsSnapshot(): DiagnosticEvidenceSnapshot =
        snapshotOf(
            sourceSnapshot(
                source = DiagnosticEvidenceSource.DNS,
                availability = DiagnosticEvidenceAvailability.STATUS_ONLY,
                events = emptyList(),
                collectionSucceeded = true
            )
        )

    private fun reportFor(
        snapshot: DiagnosticEvidenceSnapshot
    ): DiagnosticRecommendationReport =
        DiagnosticRecommendationEngine.generate(snapshot)

    private fun idsOf(report: DiagnosticRecommendationReport): List<DiagnosticRecommendationId> =
        report.recommendations.map { it.id }

    @Test
    fun failedSourceCollectionTriggersVerificationSuggestion() {
        val report = reportFor(failedDnsSnapshot())
        val recommendation = report.recommendations.firstOrNull {
            it.id == DiagnosticRecommendationId.SOURCE_COLLECTION_FAILED
        }

        assertNotNull(recommendation)
        assertEquals(DiagnosticRecommendationCategory.SOURCE_HEALTH, recommendation!!.category)
        assertEquals(
            DiagnosticRecommendationKind.USER_VERIFICATION_SUGGESTION,
            recommendation.kind
        )
        assertTrue(recommendation.requiresUserVerification)
        assertFalse(recommendation.actionable)
        assertTrue(
            recommendation.supportingEvidence.any {
                it.source == DiagnosticEvidenceSource.DNS
            }
        )
        assertTrue(report.limitations.any { it.contains("withheld") } == false)
    }

    @Test
    fun failedSourceWithNoEventsDoesNotFabricateEnforcementOrAttributionConclusions() {
        val report = reportFor(failedDnsSnapshot())

        assertEquals(
            listOf(
                DiagnosticRecommendationId.SOURCE_COLLECTION_FAILED,
                DiagnosticRecommendationId.INSUFFICIENT_STRUCTURED_EVIDENCE
            ),
            idsOf(report)
        )
    }

    @Test
    fun allRulesKeepLimitationsAndStayNonActionable() {
        val snapshot = snapshotOf(
            sourceSnapshot(
                source = DiagnosticEvidenceSource.ADBLOCK,
                availability = DiagnosticEvidenceAvailability.STRUCTURED_AVAILABLE,
                events = listOf(
                    event(
                        completeness = DiagnosticEvidenceCompleteness.PARTIAL,
                        appAttribution = null,
                        matchedRule = null,
                        provenance = AdBlockProvenance(source = AdRuleSource.UNKNOWN),
                        enforcementOutcome = DiagnosticEnforcementOutcome.BLOCK_DECISION_MADE
                    )
                )
            ),
            sourceSnapshot(
                source = DiagnosticEvidenceSource.DNS,
                availability = DiagnosticEvidenceAvailability.UNKNOWN_OR_FAILED,
                collectionSucceeded = false
            )
        )

        val report = reportFor(snapshot)

        assertEquals(4, report.recommendations.size)
        report.recommendations.forEach { recommendation ->
            assertFalse(recommendation.actionable)
            assertTrue(recommendation.title.isNotBlank())
            assertTrue(recommendation.explanation.isNotBlank())
            assertTrue(recommendation.supportingEvidence.isNotEmpty())
            assertTrue(recommendation.limitations.isNotEmpty())
            recommendation.supportingEvidence.forEach { evidence ->
                assertTrue(evidence.observedCount >= 0)
                assertTrue(evidence.denominatorCount == null || evidence.denominatorCount >= 0)
                assertTrue(evidence.description.isNotBlank())
            }
        }
        assertTrue(
            report.recommendations
                .filter { it.kind == DiagnosticRecommendationKind.USER_VERIFICATION_SUGGESTION }
                .all { it.requiresUserVerification }
        )
    }

    @Test
    fun statusOnlySourceIsNotTreatedAsFailedSource() {
        val report = reportFor(statusOnlyDnsSnapshot())

        assertFalse(idsOf(report).contains(DiagnosticRecommendationId.SOURCE_COLLECTION_FAILED))
        val insufficient = report.recommendations.first {
            it.id == DiagnosticRecommendationId.INSUFFICIENT_STRUCTURED_EVIDENCE
        }
        assertEquals(DiagnosticRecommendationKind.INSUFFICIENT_EVIDENCE, insufficient.kind)
        assertFalse(insufficient.requiresUserVerification)
        assertTrue(
            insufficient.supportingEvidence.any {
                it.description == "Status-only sources." &&
                    it.observedCount == 1 &&
                    it.denominatorCount == 1
            }
        )
    }

    @Test
    fun incompleteStructuredEvidenceTriggersForPartialAndUnknownCompleteness() {
        listOf(
            DiagnosticEvidenceCompleteness.PARTIAL,
            DiagnosticEvidenceCompleteness.UNKNOWN
        ).forEach { completeness ->
            val report = reportFor(
                structuredSnapshot(listOf(event(completeness = completeness)))
            )
            val recommendation = report.recommendations.firstOrNull {
                it.id == DiagnosticRecommendationId.INCOMPLETE_STRUCTURED_EVIDENCE
            }

            assertNotNull(recommendation)
            assertEquals(
                DiagnosticRecommendationKind.EVIDENCE_BACKED_INTERPRETATION,
                recommendation!!.kind
            )
            assertFalse(recommendation.requiresUserVerification)
            assertTrue(
                recommendation.supportingEvidence.any {
                    it.observedCount == 1 && it.denominatorCount == 1
                }
            )
        }
    }

    @Test
    fun completeStructuredEvidenceDoesNotTriggerIncompleteEvidence() {
        val report = reportFor(
            structuredSnapshot(listOf(event(completeness = DiagnosticEvidenceCompleteness.COMPLETE)))
        )

        assertFalse(idsOf(report).contains(DiagnosticRecommendationId.INCOMPLETE_STRUCTURED_EVIDENCE))
    }

    @Test
    fun enforcementDistinguishesRuleMatchBlockAttemptAndConfirmation() {
        val nonConfirmedOutcomes = listOf(
            DiagnosticEnforcementOutcome.RULE_MATCHED,
            DiagnosticEnforcementOutcome.BLOCK_DECISION_MADE,
            DiagnosticEnforcementOutcome.ENFORCEMENT_ATTEMPTED,
            DiagnosticEnforcementOutcome.OUTCOME_UNAVAILABLE
        )

        nonConfirmedOutcomes.forEach { outcome ->
            val report = reportFor(
                structuredSnapshot(listOf(event(enforcementOutcome = outcome)))
            )
            val recommendation = report.recommendations.firstOrNull {
                it.id == DiagnosticRecommendationId.ENFORCEMENT_OUTCOMES_NOT_CONFIRMED
            }

            assertNotNull("Outcome $outcome should expose an unconfirmed gap", recommendation)
            assertEquals(
                DiagnosticRecommendationKind.EVIDENCE_BACKED_INTERPRETATION,
                recommendation!!.kind
            )
            assertFalse(recommendation.requiresUserVerification)
            assertFalse(recommendation.actionable)
            val descriptions = recommendation.supportingEvidence.map { it.description }
            assertTrue(descriptions.contains("Events with a rule matched outcome."))
            assertTrue(descriptions.contains("Events with a block decision made outcome."))
            assertTrue(
                descriptions.contains("Events with an enforcement attempt or confirmed enforcement.")
            )
            assertTrue(descriptions.contains("Events with confirmed enforcement."))
            assertTrue(descriptions.contains("Events with an unavailable enforcement outcome."))
            assertTrue(descriptions.contains("Events without confirmed enforcement."))
        }

        val confirmedReport = reportFor(
            structuredSnapshot(
                listOf(
                    event(
                        enforcementOutcome = DiagnosticEnforcementOutcome.ENFORCEMENT_CONFIRMED
                    )
                )
            )
        )
        assertFalse(
            idsOf(confirmedReport).contains(
                DiagnosticRecommendationId.ENFORCEMENT_OUTCOMES_NOT_CONFIRMED
            )
        )
    }

    @Test
    fun insufficientStructuredEvidenceTriggersWhenNoStructuredSourceExists() {
        val report = reportFor(statusOnlyDnsSnapshot())
        val recommendation = report.recommendations.firstOrNull {
            it.id == DiagnosticRecommendationId.INSUFFICIENT_STRUCTURED_EVIDENCE
        }

        assertNotNull(recommendation)
        assertEquals(DiagnosticRecommendationCategory.COVERAGE, recommendation!!.category)
        assertEquals(DiagnosticRecommendationKind.INSUFFICIENT_EVIDENCE, recommendation.kind)
        assertTrue(
            recommendation.limitations.any {
                it.contains("not a recommendation to review or change a setting")
            }
        )
    }

    @Test
    fun insufficientStructuredEvidenceTriggersWhenStructuredSourceHasNoEvents() {
        val report = reportFor(structuredSnapshot(events = emptyList()))

        assertTrue(
            idsOf(report).contains(DiagnosticRecommendationId.INSUFFICIENT_STRUCTURED_EVIDENCE)
        )
    }

    @Test
    fun structuredEventRemovesInsufficientStructuredEvidence() {
        val report = reportFor(structuredSnapshot(listOf(event())))

        assertFalse(
            idsOf(report).contains(DiagnosticRecommendationId.INSUFFICIENT_STRUCTURED_EVIDENCE)
        )
    }

    @Test
    fun unknownAttributionTriggersAttributionInformationRecommendation() {
        val report = reportFor(
            structuredSnapshot(listOf(event(appAttribution = null)))
        )
        val recommendation = report.recommendations.firstOrNull {
            it.id == DiagnosticRecommendationId.UNKNOWN_ATTRIBUTION_OR_RULE_INFORMATION
        }

        assertNotNull(recommendation)
        assertEquals(DiagnosticRecommendationCategory.ATTRIBUTION_QUALITY, recommendation!!.category)
        assertEquals(
            DiagnosticRecommendationKind.EVIDENCE_BACKED_INTERPRETATION,
            recommendation.kind
        )
        assertTrue(
            recommendation.supportingEvidence.any {
                it.description == "Events with unknown app attribution." &&
                    it.observedCount == 1 &&
                    it.denominatorCount == 1
            }
        )
    }

    @Test
    fun missingMatchedRuleTriggersAttributionInformationRecommendation() {
        val report = reportFor(
            structuredSnapshot(listOf(event(matchedRule = null)))
        )

        val recommendation = report.recommendations.firstOrNull {
            it.id == DiagnosticRecommendationId.UNKNOWN_ATTRIBUTION_OR_RULE_INFORMATION
        }
        assertNotNull(recommendation)
        assertTrue(
            recommendation!!.supportingEvidence.any {
                it.description == "Events without matched-rule information." &&
                    it.observedCount == 1
            }
        )
    }

    @Test
    fun unknownProvenanceTriggersAttributionInformationRecommendation() {
        val report = reportFor(
            structuredSnapshot(
                listOf(
                    event(
                        provenance = AdBlockProvenance(source = AdRuleSource.UNKNOWN)
                    )
                )
            )
        )

        val recommendation = report.recommendations.firstOrNull {
            it.id == DiagnosticRecommendationId.UNKNOWN_ATTRIBUTION_OR_RULE_INFORMATION
        }
        assertNotNull(recommendation)
        assertTrue(
            recommendation!!.supportingEvidence.any {
                it.description == "Events without identified provenance information." &&
                    it.observedCount == 1
            }
        )
    }

    @Test
    fun fullyKnownEventDoesNotTriggerAttributionInformationRecommendation() {
        val report = reportFor(structuredSnapshot(listOf(event())))

        assertFalse(
            idsOf(report).contains(
                DiagnosticRecommendationId.UNKNOWN_ATTRIBUTION_OR_RULE_INFORMATION
            )
        )
    }

    @Test
    fun invalidCollectionTimestampWithholdsRecommendationsAndExplainsLimitation() {
        val snapshot = snapshotOf(
            sourceSnapshot(
                source = DiagnosticEvidenceSource.ADBLOCK,
                availability = DiagnosticEvidenceAvailability.STRUCTURED_AVAILABLE,
                events = listOf(
                    event(
                        completeness = DiagnosticEvidenceCompleteness.PARTIAL,
                        enforcementOutcome = DiagnosticEnforcementOutcome.BLOCK_DECISION_MADE
                    )
                )
            ),
            sourceSnapshot(
                source = DiagnosticEvidenceSource.DNS,
                availability = DiagnosticEvidenceAvailability.UNKNOWN_OR_FAILED,
                collectionSucceeded = false
            ),
            collectedAtMs = 0L
        )

        val report = reportFor(snapshot)

        assertEquals(0L, report.snapshotCollectedAtMs)
        assertTrue(report.recommendations.isEmpty())
        assertTrue(report.isWithheld)
        assertEquals(
            DiagnosticRecommendationWithholdingReason.INVALID_COLLECTION_TIMESTAMP,
            report.withholdingReason
        )
        assertTrue(
            report.limitations.any {
                it.contains("timestamp") && it.contains("withheld")
            }
        )
    }

    @Test
    fun inconsistentCountersWithholdRecommendationsAndExplainLimitation() {
        val snapshot = structuredSnapshot(listOf(event()))
        val intelligence = DiagnosticEvidenceIntelligenceEngine.analyze(snapshot)
        val explainability = DiagnosticExplainabilityAggregator.aggregate(snapshot)
        val inconsistent = explainability.copy(
            totalEventInstances = intelligence.totalEventInstances + 1
        )

        val report = DiagnosticRecommendationEngine.generate(intelligence, inconsistent)

        assertTrue(report.recommendations.isEmpty())
        assertTrue(report.isWithheld)
        assertEquals(
            DiagnosticRecommendationWithholdingReason.INCONSISTENT_COUNTERS,
            report.withholdingReason
        )
        assertTrue(
            report.limitations.any {
                it.contains("inconsistent") && it.contains("withheld")
            }
        )
    }

    @Test
    fun inconsistentTimestampBetweenAggregatesWithholdsRecommendations() {
        val snapshot = structuredSnapshot(listOf(event()))
        val intelligence = DiagnosticEvidenceIntelligenceEngine.analyze(snapshot)
        val explainability = DiagnosticExplainabilityAggregator.aggregate(snapshot)
        val inconsistent = explainability.copy(snapshotCollectedAtMs = 999L)

        val report = DiagnosticRecommendationEngine.generate(intelligence, inconsistent)

        assertTrue(report.recommendations.isEmpty())
        assertTrue(report.isWithheld)
        assertEquals(
            DiagnosticRecommendationWithholdingReason.INCONSISTENT_COUNTERS,
            report.withholdingReason
        )
        assertTrue(report.limitations.any { it.contains("inconsistent") && it.contains("withheld") })
    }

    @Test
    fun genuinelyEmptyReportIsNotMarkedAsWithheld() {
        val report = reportFor(
            structuredSnapshot(
                listOf(
                    event(
                        completeness = DiagnosticEvidenceCompleteness.COMPLETE,
                        enforcementOutcome = DiagnosticEnforcementOutcome.ENFORCEMENT_CONFIRMED
                    )
                )
            )
        )

        assertTrue(report.recommendations.isEmpty())
        assertFalse(report.isWithheld)
        assertEquals(null, report.withholdingReason)
    }

    @Test
    fun recommendationsAreDeterministicallyOrderedAndRepeatedGenerationIsEqual() {
        val snapshot = snapshotOf(
            sourceSnapshot(
                source = DiagnosticEvidenceSource.ADBLOCK,
                availability = DiagnosticEvidenceAvailability.STRUCTURED_AVAILABLE,
                events = listOf(
                    event(
                        completeness = DiagnosticEvidenceCompleteness.PARTIAL,
                        appAttribution = null,
                        matchedRule = null,
                        provenance = AdBlockProvenance(source = AdRuleSource.UNKNOWN),
                        enforcementOutcome = DiagnosticEnforcementOutcome.BLOCK_DECISION_MADE
                    )
                )
            ),
            sourceSnapshot(
                source = DiagnosticEvidenceSource.DNS,
                availability = DiagnosticEvidenceAvailability.UNKNOWN_OR_FAILED,
                collectionSucceeded = false
            )
        )

        val first = reportFor(snapshot)
        val second = reportFor(snapshot)
        val ids = idsOf(first)

        assertEquals(
            listOf(
                DiagnosticRecommendationId.SOURCE_COLLECTION_FAILED,
                DiagnosticRecommendationId.INCOMPLETE_STRUCTURED_EVIDENCE,
                DiagnosticRecommendationId.ENFORCEMENT_OUTCOMES_NOT_CONFIRMED,
                DiagnosticRecommendationId.UNKNOWN_ATTRIBUTION_OR_RULE_INFORMATION
            ),
            ids
        )
        assertEquals(first, second)
        assertEquals(ids.distinct().size, ids.size)
        assertTrue(first.recommendations.all { !it.actionable })
    }

    @Test
    fun snapshotAndAggregateEntryPointsAgree() {
        val snapshot = structuredSnapshot(listOf(event()))
        val intelligence = DiagnosticEvidenceIntelligenceEngine.analyze(snapshot)
        val explainability = DiagnosticExplainabilityAggregator.aggregate(snapshot)

        assertEquals(
            DiagnosticRecommendationEngine.generate(snapshot),
            DiagnosticRecommendationEngine.generate(intelligence, explainability)
        )
    }

    @Test
    fun outputCollectionsAreImmutable() {
        val report = reportFor(structuredSnapshot(listOf(event())))
        val recommendation = report.recommendations.first()

        assertUnmodifiable {
            @Suppress("UNCHECKED_CAST")
            (report.recommendations as MutableList<DiagnosticRecommendation>).clear()
        }
        assertUnmodifiable {
            @Suppress("UNCHECKED_CAST")
            (report.limitations as MutableList<String>).clear()
        }
        assertUnmodifiable {
            @Suppress("UNCHECKED_CAST")
            (recommendation.supportingEvidence as MutableList<DiagnosticRecommendationEvidence>).clear()
        }
        assertUnmodifiable {
            @Suppress("UNCHECKED_CAST")
            (recommendation.limitations as MutableList<String>).clear()
        }
    }

    @Test
    fun inputSnapshotAndEventsAreNotMutated() {
        val sourceEvent = event()
        val snapshot = structuredSnapshot(listOf(sourceEvent))
        val eventsBefore = snapshot.events.toList()
        val sourceSnapshotsBefore = snapshot.sourceSnapshots.toList()
        val eventBefore = snapshot.events.first()

        DiagnosticRecommendationEngine.generate(snapshot)

        assertEquals(eventsBefore, snapshot.events)
        assertEquals(sourceSnapshotsBefore, snapshot.sourceSnapshots)
        assertEquals(eventBefore, snapshot.events.first())
        assertSame(sourceEvent, snapshot.events.first())
    }

    @Test
    fun privacySentinelsDoNotAppearInReportFieldsOrToString() {
        val sentinelDomain = "SENTINEL_DOMAIN_123"
        val sentinelPackage = "SENTINEL_PACKAGE_456"
        val sentinelFilter = "SENTINEL_FILTER_789"
        val sentinelProvenance = "SENTINEL_PROVENANCE_012"
        val sentinelUrl = "https://SENTINEL_URL_345.example"
        val sentinelException = "SENTINEL_EXCEPTION_678"
        val sentinelRule = "SENTINEL_RULE_901"

        val sentinelEvent = event(
            id = 1L,
            domain = sentinelDomain,
            matchedRule = sentinelRule,
            ruleListIdentity = sentinelFilter,
            exception = sentinelException,
            appAttribution = knownAttribution(sentinelPackage),
            provenance = knownProvenance(
                sourceListId = sentinelProvenance,
                sourceListTitle = sentinelProvenance,
                matchedRuleDomain = sentinelRule,
                ruleIdentifier = sentinelProvenance
            ),
            sourceDetails = mapOf("sourceUrl" to sentinelUrl)
        )
        val unknownEvent = event(
            id = 2L,
            appAttribution = null,
            matchedRule = null,
            provenance = AdBlockProvenance(source = AdRuleSource.UNKNOWN)
        )
        val snapshot = structuredSnapshot(listOf(sentinelEvent, unknownEvent))

        val report = reportFor(snapshot)
        val allOutput = buildString {
            append(report.toString()).append(' ')
            append(report.snapshotCollectedAtMs).append(' ')
            append(report.limitations.joinToString(" ")).append(' ')
            report.recommendations.forEach { recommendation ->
                append(recommendation.id).append(' ')
                append(recommendation.category).append(' ')
                append(recommendation.kind).append(' ')
                append(recommendation.title).append(' ')
                append(recommendation.explanation).append(' ')
                append(recommendation.limitations.joinToString(" ")).append(' ')
                append(recommendation.requiresUserVerification).append(' ')
                append(recommendation.actionable).append(' ')
                recommendation.supportingEvidence.forEach { evidence ->
                    append(evidence.source).append(' ')
                    append(evidence.observedCount).append(' ')
                    append(evidence.denominatorCount).append(' ')
                    append(evidence.description).append(' ')
                }
            }
        }

        listOf(
            sentinelDomain,
            sentinelPackage,
            sentinelFilter,
            sentinelProvenance,
            sentinelUrl,
            sentinelException,
            sentinelRule
        ).forEach { sentinel ->
            assertFalse("Sentinel leaked: $sentinel", allOutput.contains(sentinel))
        }
    }

    private fun assertUnmodifiable(block: () -> Unit) {
        try {
            block()
            fail("Expected UnsupportedOperationException")
        } catch (_: UnsupportedOperationException) {
            // Expected.
        }
    }
}
