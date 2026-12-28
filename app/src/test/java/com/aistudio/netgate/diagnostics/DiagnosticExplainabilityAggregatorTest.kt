package com.aistudio.netgate.diagnostics

import com.aistudio.netgate.service.AppAttribution
import com.aistudio.netgate.service.AppAttributionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DiagnosticExplainabilityAggregatorTest {

    private fun event(
        source: DiagnosticEvidenceSource = DiagnosticEvidenceSource.ADBLOCK,
        id: Long = 1L,
        domain: String = "example.com",
        decision: DiagnosticDecision = DiagnosticDecision.BLOCKED,
        decisionSource: String? = "test",
        matchedRule: String? = "rule",
        ruleListIdentity: String? = "list",
        precedence: String? = "first-match",
        exception: String? = "none",
        appAttribution: AppAttribution? = AppAttribution(
            uid = 1,
            type = AppAttributionType.EXACT,
            primaryPackage = "pkg",
            resolved = true
        ),
        enforcementOutcome: DiagnosticEnforcementOutcome = DiagnosticEnforcementOutcome.BLOCK_DECISION_MADE,
        completeness: DiagnosticEvidenceCompleteness = DiagnosticEvidenceCompleteness.COMPLETE,
        timestampMs: Long = 1000L
    ): DiagnosticEvidenceEvent =
        DiagnosticEvidenceEvent(
            id = id,
            timestampMs = timestampMs,
            source = source,
            category = com.aistudio.netgate.data.model.DiagnosticEvidenceCategory.UNKNOWN_UNAVAILABLE,
            domain = domain,
            decision = decision,
            decisionSource = decisionSource,
            matchedRule = matchedRule,
            ruleListIdentity = ruleListIdentity,
            precedence = precedence,
            exception = exception,
            appAttribution = appAttribution,
            completeness = completeness,
            enforcementOutcome = enforcementOutcome
        )

    private fun snapshot(
        events: List<DiagnosticEvidenceEvent> = emptyList(),
        sourceSnapshots: List<DiagnosticEvidenceSourceSnapshot>? = null,
        collectedAtMs: Long = 12345L
    ): DiagnosticEvidenceSnapshot {
        val sources = sourceSnapshots ?: listOf(
            DiagnosticEvidenceSourceSnapshot(
                source = DiagnosticEvidenceSource.ADBLOCK,
                availability = DiagnosticEvidenceAvailability.STRUCTURED_AVAILABLE,
                events = events,
                status = null,
                collectionTimestampMs = collectedAtMs,
                collectionSucceeded = true
            )
        )
        return DiagnosticEvidenceSnapshot(
            collectedAtMs = collectedAtMs,
            sourceSnapshots = sources
        )
    }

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

    @Test
    fun deterministicOutputForIdenticalInput() {
        val snap = snapshot(listOf(event(), event(id = 2L)))
        val first = DiagnosticExplainabilityAggregator.aggregate(snap)
        val second = DiagnosticExplainabilityAggregator.aggregate(snap)
        assertEquals(first, second)
    }

    @Test
    fun aggregateWithExistingIntelligenceMatchesSnapshotEntryPoint() {
        val snap = snapshot(
            listOf(
                event(),
                event(id = 2L, completeness = DiagnosticEvidenceCompleteness.PARTIAL),
                event(id = 3L, appAttribution = null)
            )
        )
        val intelligence = DiagnosticEvidenceIntelligenceEngine.analyze(snap)

        assertEquals(
            DiagnosticExplainabilityAggregator.aggregate(snap),
            DiagnosticExplainabilityAggregator.aggregate(intelligence, snap)
        )
    }

    @Test
    fun completeEvidenceCountsAllDimensions() {
        val snap = snapshot(listOf(event()))
        val agg = DiagnosticExplainabilityAggregator.aggregate(snap)
        assertEquals(1, agg.totalEventInstances)
        assertEquals(1, agg.eventCountWithDecisionSource)
        assertEquals(1, agg.eventCountWithMatchedRule)
        assertEquals(1, agg.eventCountWithPrecedence)
        assertEquals(1, agg.eventCountWithException)
        assertEquals(1, agg.eventCountWithAppAttribution)
        assertEquals(0, agg.unknownAttributionCount)
    }

    @Test
    fun missingFieldsAreCounted() {
        val ev = event(
            decisionSource = null,
            matchedRule = null,
            precedence = null,
            exception = null,
            appAttribution = null
        )
        val snap = snapshot(listOf(ev))
        val agg = DiagnosticExplainabilityAggregator.aggregate(snap)
        assertEquals(1, agg.missingDecisionSourceCount)
        assertEquals(1, agg.missingMatchedRuleCount)
        assertEquals(1, agg.missingPrecedenceCount)
        assertEquals(1, agg.missingAppAttributionCount)
        assertEquals(1, agg.unknownAttributionCount)
    }

    @Test
    fun unknownAttributionIsCounted() {
        val ev = event(appAttribution = null)
        val snap = snapshot(listOf(ev))
        val agg = DiagnosticExplainabilityAggregator.aggregate(snap)
        assertEquals(1, agg.unknownAttributionCount)
        assertEquals(0, agg.eventCountWithAppAttribution)
    }

    @Test
    fun blockDecisionMadeIsNotConfirmed() {
        val ev = event(enforcementOutcome = DiagnosticEnforcementOutcome.BLOCK_DECISION_MADE)
        val snap = snapshot(listOf(ev))
        val agg = DiagnosticExplainabilityAggregator.aggregate(snap)
        assertEquals(0, agg.eventCountWithConfirmedEnforcement)
        assertEquals(0, agg.eventCountWithEnforcementAttempt)
    }

    @Test
    fun ruleMatchedIsNotConfirmed() {
        val ev = event(enforcementOutcome = DiagnosticEnforcementOutcome.RULE_MATCHED)
        val snap = snapshot(listOf(ev))
        val agg = DiagnosticExplainabilityAggregator.aggregate(snap)
        assertEquals(0, agg.eventCountWithConfirmedEnforcement)
        assertEquals(0, agg.eventCountWithEnforcementAttempt)
    }

    @Test
    fun enforcementConfirmedIsCounted() {
        val ev = event(enforcementOutcome = DiagnosticEnforcementOutcome.ENFORCEMENT_CONFIRMED)
        val snap = snapshot(listOf(ev))
        val agg = DiagnosticExplainabilityAggregator.aggregate(snap)
        assertEquals(1, agg.eventCountWithConfirmedEnforcement)
        assertEquals(1, agg.eventCountWithEnforcementAttempt)
    }

    @Test
    fun attemptedVersusConfirmedAreDistinct() {
        val attempted = event(id = 1L, enforcementOutcome = DiagnosticEnforcementOutcome.ENFORCEMENT_ATTEMPTED)
        val confirmed = event(id = 2L, enforcementOutcome = DiagnosticEnforcementOutcome.ENFORCEMENT_CONFIRMED)
        val snap = snapshot(listOf(attempted, confirmed))
        val agg = DiagnosticExplainabilityAggregator.aggregate(snap)
        assertEquals(2, agg.eventCountWithEnforcementAttempt)
        assertEquals(1, agg.eventCountWithConfirmedEnforcement)
    }

    @Test
    fun successfulEmptyCollectionHasZeroEventCounts() {
        val snap = snapshot(events = emptyList())
        val agg = DiagnosticExplainabilityAggregator.aggregate(snap)
        assertEquals(0, agg.totalEventInstances)
        assertEquals(0, agg.denominatorEventCount)
        assertEquals(1, agg.structuredSourceCount)
        assertEquals(0, agg.failedSourceCount)
    }

    @Test
    fun partialCollectionReportsIncompleteEvidence() {
        val ev = event(completeness = DiagnosticEvidenceCompleteness.PARTIAL)
        val snap = snapshot(listOf(ev))
        val agg = DiagnosticExplainabilityAggregator.aggregate(snap)
        assertTrue(agg.limitations.any { it.contains("incomplete") })
    }

    @Test
    fun failedCollectionDoesNotInflateMissingFieldCounts() {
        val failedSource = sourceSnapshot(
            source = DiagnosticEvidenceSource.DNS,
            availability = DiagnosticEvidenceAvailability.UNKNOWN_OR_FAILED,
            events = emptyList(),
            collectionSucceeded = false
        )
        val snap = snapshot(
            events = emptyList(),
            sourceSnapshots = listOf(failedSource)
        )
        val agg = DiagnosticExplainabilityAggregator.aggregate(snap)
        assertEquals(0, agg.totalEventInstances)
        assertEquals(0, agg.missingDecisionSourceCount)
        assertEquals(1, agg.failedSourceCount)
    }

    @Test
    fun statusOnlySourceDoesNotInflateMissingFieldCounts() {
        val statusSource = sourceSnapshot(
            source = DiagnosticEvidenceSource.DNS,
            availability = DiagnosticEvidenceAvailability.STATUS_ONLY,
            events = emptyList(),
            collectionSucceeded = true
        )
        val snap = snapshot(
            events = emptyList(),
            sourceSnapshots = listOf(statusSource)
        )
        val agg = DiagnosticExplainabilityAggregator.aggregate(snap)
        assertEquals(0, agg.totalEventInstances)
        assertEquals(0, agg.missingDecisionSourceCount)
        assertEquals(1, agg.statusOnlySourceCount)
    }

    @Test
    fun denominatorsMatchTotalEvents() {
        val snap = snapshot(listOf(event(), event(id = 2L)))
        val agg = DiagnosticExplainabilityAggregator.aggregate(snap)
        assertEquals(agg.totalEventInstances, agg.denominatorEventCount)
        assertTrue(agg.eventCountWithDecisionSource <= agg.denominatorEventCount)
    }

    @Test
    fun aggregateOutputHasNoSensitiveIdentifiers() {
        val snap = snapshot(listOf(event()))
        val agg = DiagnosticExplainabilityAggregator.aggregate(snap)
        val text = agg.toString()
        assertFalse(text.contains("example.com"))
        assertFalse(text.contains("pkg"))
        assertFalse(text.contains("first-match"))
    }

    @Test
    fun inputIsNotMutated() {
        val events = listOf(event(), event(id = 2L))
        val snap = snapshot(events)
        val before = snap.events.size
        DiagnosticExplainabilityAggregator.aggregate(snap)
        assertEquals(before, snap.events.size)
    }

    @Test
    fun resolvedAttributionWithoutPrimaryPackageIsKnown() {
        val ev = event(
            appAttribution = AppAttribution(
                uid = 2,
                type = AppAttributionType.SHARED_UID,
                packages = listOf("pkg-a", "pkg-b"),
                primaryPackage = null,
                resolved = true
            )
        )
        val snap = snapshot(listOf(ev))
        val agg = DiagnosticExplainabilityAggregator.aggregate(snap)
        assertEquals(1, agg.eventCountWithAppAttribution)
        assertEquals(0, agg.unknownAttributionCount)
        assertEquals(0, agg.missingAppAttributionCount)
    }

    @Test
    fun knownAndUnknownAttributionCountsAreConsistent() {
        val resolved = event(
            id = 1L,
            appAttribution = AppAttribution(
                uid = 2,
                type = AppAttributionType.SHARED_UID,
                packages = listOf("pkg-a"),
                primaryPackage = null,
                resolved = true
            )
        )
        val unknown = event(id = 2L, appAttribution = null)
        val snap = snapshot(listOf(resolved, unknown))
        val agg = DiagnosticExplainabilityAggregator.aggregate(snap)
        assertEquals(2, agg.denominatorEventCount)
        assertEquals(1, agg.eventCountWithAppAttribution)
        assertEquals(1, agg.unknownAttributionCount)
        assertEquals(1, agg.missingAppAttributionCount)
    }

    @Test
    fun absentExceptionIsNotMissingEvidence() {
        val ev = event(exception = null)
        val snap = snapshot(listOf(ev))
        val agg = DiagnosticExplainabilityAggregator.aggregate(snap)
        assertEquals(0, agg.eventCountWithException)
    }

    @Test
    fun identifiedExceptionIsCounted() {
        val ev = event(exception = "allowlist")
        val snap = snapshot(listOf(ev))
        val agg = DiagnosticExplainabilityAggregator.aggregate(snap)
        assertEquals(1, agg.eventCountWithException)
    }

    @Test
    fun structuredOnlyExceptionsCountEventOnce() {
        val ev = event(exception = null).copy(
            exceptions = listOf(
                DiagnosticExceptionEvidence(
                    com.aistudio.netgate.service.policy.PolicyExceptionKind.AD_FILTER_EXCEPTION,
                    "safe.example.com"
                ),
                DiagnosticExceptionEvidence(
                    com.aistudio.netgate.service.policy.PolicyExceptionKind.ADULT_CONTENT_EXCEPTION,
                    "safe.example.com"
                )
            )
        )
        val agg = DiagnosticExplainabilityAggregator.aggregate(snapshot(listOf(ev)))
        assertEquals(1, agg.eventCountWithException)
    }

    @Test
    fun combinedLegacyAndStructuredExceptionsCountEventOnce() {
        val ev = event(exception = "legacy-exception").copy(
            exceptions = listOf(
                DiagnosticExceptionEvidence(
                    com.aistudio.netgate.service.policy.PolicyExceptionKind.CUSTOM_ALLOW_RULE,
                    "allow.example.com"
                )
            )
        )
        val agg = DiagnosticExplainabilityAggregator.aggregate(snapshot(listOf(ev)))
        assertEquals(1, agg.eventCountWithException)
    }

    @Test
    fun failedEnforcementIsCountedSeparatelyFromMissingAndConfirmed() {
        val failed = event(id = 1L, enforcementOutcome = DiagnosticEnforcementOutcome.ENFORCEMENT_FAILED)
        val unavailable = event(id = 2L, enforcementOutcome = DiagnosticEnforcementOutcome.OUTCOME_UNAVAILABLE)
        val snap = snapshot(listOf(failed, unavailable))
        val agg = DiagnosticExplainabilityAggregator.aggregate(snap)
        assertEquals(1, agg.eventCountWithFailedEnforcement)
        assertEquals(0, agg.eventCountWithConfirmedEnforcement)
        assertEquals(1, agg.missingEnforcementOutcomeCount)
    }
}