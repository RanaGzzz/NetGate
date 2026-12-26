package com.aistudio.netgate.diagnostics

import com.aistudio.netgate.service.AppAttribution
import com.aistudio.netgate.service.AppAttributionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DiagnosticEvidenceIntelligenceEngineTest {

    private fun event(
        source: DiagnosticEvidenceSource = DiagnosticEvidenceSource.ADBLOCK,
        id: Long = 1L,
        decision: DiagnosticDecision = DiagnosticDecision.BLOCKED,
        enforcementOutcome: DiagnosticEnforcementOutcome = DiagnosticEnforcementOutcome.BLOCK_DECISION_MADE,
        domain: String? = "example.com",
        timestampMs: Long = 1000L,
        appAttribution: AppAttribution? = null,
        ruleListIdentity: String = "",
        provenanceSource: com.aistudio.netgate.data.model.AdRuleSource = com.aistudio.netgate.data.model.AdRuleSource.UNKNOWN,
        completeness: DiagnosticEvidenceCompleteness = DiagnosticEvidenceCompleteness.COMPLETE
    ): DiagnosticEvidenceEvent =
        DiagnosticEvidenceEvent(
            id = id,
            timestampMs = timestampMs,
            source = source,
            category = com.aistudio.netgate.data.model.DiagnosticEvidenceCategory.UNKNOWN_UNAVAILABLE,
            domain = domain,
            appAttribution = appAttribution,
            decision = decision,
            ruleListIdentity = ruleListIdentity,
            provenance = com.aistudio.netgate.data.model.AdBlockProvenance(source = provenanceSource),
            completeness = completeness,
            enforcementOutcome = enforcementOutcome
        )

    private fun snapshotOf(
        events: List<DiagnosticEvidenceEvent>,
        source: DiagnosticEvidenceSource = DiagnosticEvidenceSource.ADBLOCK
    ): DiagnosticEvidenceSnapshot {
        val sourceSnapshot = DiagnosticEvidenceSourceSnapshot(
            source = source,
            availability = DiagnosticEvidenceAvailability.STRUCTURED_AVAILABLE,
            events = events,
            status = null,
            collectionTimestampMs = 123L,
            collectionSucceeded = true
        )
        return DiagnosticEvidenceSnapshot(
            collectedAtMs = 123L,
            sourceSnapshots = listOf(sourceSnapshot)
        )
    }

    private fun validAttribution(): AppAttribution =
        AppAttribution(
            uid = 10001,
            type = AppAttributionType.EXACT,
            packages = listOf("com.example.app"),
            primaryPackage = "com.example.app",
            resolved = true
        )

    @Test
    fun totalEventInstancesAreCounted() {
        val events = listOf(event(id = 1L), event(id = 2L), event(id = 3L))
        val result = DiagnosticEvidenceIntelligenceEngine.analyze(snapshotOf(events))

        assertEquals(3, result.totalEventInstances)
    }

    @Test
    fun distinctInstancesWithSameSourceAndIdRemainIndependentlyCounted() {
        val events = listOf(event(id = 7L), event(id = 7L))
        val result = DiagnosticEvidenceIntelligenceEngine.analyze(snapshotOf(events))

        assertEquals(2, result.totalEventInstances)
        assertEquals(2, result.sourceCounts[DiagnosticEvidenceSource.ADBLOCK])
    }

    @Test
    fun blockedAndAllowedDecisionsAreSeparated() {
        val events = listOf(
            event(id = 1L, decision = DiagnosticDecision.BLOCKED),
            event(id = 2L, decision = DiagnosticDecision.ALLOWED)
        )
        val result = DiagnosticEvidenceIntelligenceEngine.analyze(snapshotOf(events))

        assertEquals(1, result.decisionCounts[DiagnosticDecision.BLOCKED])
        assertEquals(1, result.decisionCounts[DiagnosticDecision.ALLOWED])
    }

    @Test
    fun unknownAndOtherDecisionsArePreserved() {
        val events = listOf(
            event(id = 1L, decision = DiagnosticDecision.UNKNOWN),
            event(id = 2L, decision = DiagnosticDecision.PASSTHROUGH),
            event(id = 3L, decision = DiagnosticDecision.REWRITTEN)
        )
        val result = DiagnosticEvidenceIntelligenceEngine.analyze(snapshotOf(events))

        assertEquals(1, result.decisionCounts[DiagnosticDecision.UNKNOWN])
        assertEquals(1, result.decisionCounts[DiagnosticDecision.PASSTHROUGH])
        assertEquals(1, result.decisionCounts[DiagnosticDecision.REWRITTEN])
    }

    @Test
    fun dnsAndSniSourcesRemainSeparate() {
        val dnsSnapshot = DiagnosticEvidenceSourceSnapshot(
            source = DiagnosticEvidenceSource.DNS,
            availability = DiagnosticEvidenceAvailability.STATUS_ONLY,
            events = listOf(event(source = DiagnosticEvidenceSource.DNS, id = 1L)),
            status = null,
            collectionTimestampMs = 123L,
            collectionSucceeded = true
        )
        val sniSnapshot = DiagnosticEvidenceSourceSnapshot(
            source = DiagnosticEvidenceSource.SNI,
            availability = DiagnosticEvidenceAvailability.STRUCTURED_AVAILABLE,
            events = listOf(event(source = DiagnosticEvidenceSource.SNI, id = 2L)),
            status = null,
            collectionTimestampMs = 123L,
            collectionSucceeded = true
        )
        val snapshot = DiagnosticEvidenceSnapshot(
            collectedAtMs = 123L,
            sourceSnapshots = listOf(dnsSnapshot, sniSnapshot)
        )

        val result = DiagnosticEvidenceIntelligenceEngine.analyze(snapshot)

        assertEquals(1, result.sourceCounts[DiagnosticEvidenceSource.DNS])
        assertEquals(1, result.sourceCounts[DiagnosticEvidenceSource.SNI])
        assertEquals(2, result.totalEventInstances)
    }

    @Test
    fun enforcementAttemptedAndConfirmedAreSeparated() {
        val events = listOf(
            event(id = 1L, enforcementOutcome = DiagnosticEnforcementOutcome.ENFORCEMENT_ATTEMPTED),
            event(id = 2L, enforcementOutcome = DiagnosticEnforcementOutcome.ENFORCEMENT_CONFIRMED)
        )
        val result = DiagnosticEvidenceIntelligenceEngine.analyze(snapshotOf(events))

        assertEquals(1, result.enforcementCounts[DiagnosticEnforcementOutcome.ENFORCEMENT_ATTEMPTED])
        assertEquals(1, result.enforcementCounts[DiagnosticEnforcementOutcome.ENFORCEMENT_CONFIRMED])
    }

    @Test
    fun blockedDoesNotImplyConfirmedEnforcement() {
        val events = listOf(
            event(id = 1L, decision = DiagnosticDecision.BLOCKED, enforcementOutcome = DiagnosticEnforcementOutcome.BLOCK_DECISION_MADE)
        )
        val result = DiagnosticEvidenceIntelligenceEngine.analyze(snapshotOf(events))

        assertEquals(0, result.enforcementCounts[DiagnosticEnforcementOutcome.ENFORCEMENT_CONFIRMED])
        assertEquals(1, result.decisionCounts[DiagnosticDecision.BLOCKED])
    }

    @Test
    fun outcomeUnavailableIsCounted() {
        val events = listOf(
            event(id = 1L, enforcementOutcome = DiagnosticEnforcementOutcome.OUTCOME_UNAVAILABLE)
        )
        val result = DiagnosticEvidenceIntelligenceEngine.analyze(snapshotOf(events))

        assertEquals(1, result.enforcementCounts[DiagnosticEnforcementOutcome.OUTCOME_UNAVAILABLE])
    }

    @Test
    fun unknownAttributionIsPreserved() {
        val events = listOf(event(id = 1L, appAttribution = null))
        val result = DiagnosticEvidenceIntelligenceEngine.analyze(snapshotOf(events))

        assertEquals(0, result.attributedEventCount)
        assertEquals(1, result.unknownAttributionEventCount)
    }

    @Test
    fun validAttributionIsCounted() {
        val events = listOf(event(id = 1L, appAttribution = validAttribution()))
        val result = DiagnosticEvidenceIntelligenceEngine.analyze(snapshotOf(events))

        assertEquals(1, result.attributedEventCount)
        assertEquals(0, result.unknownAttributionEventCount)
        assertEquals(1, result.attributionTypeCounts[AppAttributionType.EXACT])
    }

    @Test
    fun knownAndUnknownFilterListProvenanceAreSeparated() {
        val events = listOf(
            event(id = 1L, ruleListIdentity = "list-a"),
            event(id = 2L, ruleListIdentity = "")
        )
        val result = DiagnosticEvidenceIntelligenceEngine.analyze(snapshotOf(events))

        assertEquals(1, result.filterListCounts["list-a"])
        assertEquals(1, result.unknownFilterListEventCount)
    }

    @Test
    fun repeatedDomainFrequencyDoesNotDeduplicateEvents() {
        val events = listOf(
            event(id = 1L, domain = "ads.example.com"),
            event(id = 2L, domain = "ads.example.com"),
            event(id = 3L, domain = "tracker.example.com")
        )
        val result = DiagnosticEvidenceIntelligenceEngine.analyze(snapshotOf(events))

        assertEquals(2, result.domainFrequencies.first { it.domain == "ads.example.com" }.eventCount)
        assertEquals(3, result.totalEventInstances)
        assertEquals(2, result.distinctDomainCount)
    }

    @Test
    fun domainNormalizationIsApplied() {
        val events = listOf(
            event(id = 1L, domain = "Ads.Example.COM."),
            event(id = 2L, domain = "ads.example.com")
        )
        val result = DiagnosticEvidenceIntelligenceEngine.analyze(snapshotOf(events))

        assertEquals(1, result.distinctDomainCount)
        assertEquals(2, result.domainFrequencies.first { it.domain == "ads.example.com" }.eventCount)
    }

    @Test
    fun invalidAndMissingTimestampsAreHandledHonestly() {
        val events = listOf(
            event(id = 1L, timestampMs = 0L),
            event(id = 2L, timestampMs = -5L),
            event(id = 3L, domain = "example.com", timestampMs = 2000L)
        )
        val result = DiagnosticEvidenceIntelligenceEngine.analyze(snapshotOf(events))

        assertEquals(1, result.validTimestampCount)
        assertEquals(2, result.invalidTimestampCount)
        assertEquals(2000L, result.earliestValidTimestampMs)
        assertEquals(2000L, result.latestValidTimestampMs)
    }

    @Test
    fun earliestAndLatestValidTimestampsAreCalculated() {
        val events = listOf(
            event(id = 1L, timestampMs = 1000L),
            event(id = 2L, timestampMs = 3000L),
            event(id = 3L, timestampMs = 2000L)
        )
        val result = DiagnosticEvidenceIntelligenceEngine.analyze(snapshotOf(events))

        assertEquals(1000L, result.earliestValidTimestampMs)
        assertEquals(3000L, result.latestValidTimestampMs)
    }

    @Test
    fun emptyStructuredEvidenceIsHandled() {
        val result = DiagnosticEvidenceIntelligenceEngine.analyze(snapshotOf(emptyList()))

        assertEquals(0, result.totalEventInstances)
        assertEquals(0, result.distinctDomainCount)
        assertEquals(null, result.earliestValidTimestampMs)
        assertEquals(null, result.latestValidTimestampMs)
    }

    @Test
    fun statusOnlySourcesArePreserved() {
        val snapshot = DiagnosticEvidenceSnapshot(
            collectedAtMs = 123L,
            sourceSnapshots = listOf(
                DiagnosticEvidenceSourceSnapshot(
                    source = DiagnosticEvidenceSource.DNS,
                    availability = DiagnosticEvidenceAvailability.STATUS_ONLY,
                    events = emptyList(),
                    status = null,
                    collectionTimestampMs = 123L,
                    collectionSucceeded = true
                )
            )
        )
        val result = DiagnosticEvidenceIntelligenceEngine.analyze(snapshot)

        assertEquals(DiagnosticEvidenceAvailability.STATUS_ONLY, result.sourceSummaries.single().availability)
        assertEquals(0, result.sourceSummaries.single().eventCount)
        assertEquals(0, result.totalEventInstances)
    }

    @Test
    fun partialSourceFailuresArePreserved() {
        val eventInstance = event(id = 1L)
        val snapshot = DiagnosticEvidenceSnapshot(
            collectedAtMs = 123L,
            sourceSnapshots = listOf(
                DiagnosticEvidenceSourceSnapshot(
                    source = DiagnosticEvidenceSource.ADBLOCK,
                    availability = DiagnosticEvidenceAvailability.UNKNOWN_OR_FAILED,
                    events = listOf(eventInstance),
                    status = null,
                    collectionTimestampMs = 123L,
                    collectionSucceeded = false
                )
            )
        )
        val result = DiagnosticEvidenceIntelligenceEngine.analyze(snapshot)

        assertEquals(false, result.sourceSummaries.single().collectionSucceeded)
        assertEquals(DiagnosticEvidenceAvailability.UNKNOWN_OR_FAILED, result.sourceSummaries.single().availability)
        assertEquals(1, result.totalEventInstances)
    }

    @Test
    fun incompleteEvidenceIsPreserved() {
        val events = listOf(
            event(id = 1L, completeness = DiagnosticEvidenceCompleteness.PARTIAL)
        )
        val result = DiagnosticEvidenceIntelligenceEngine.analyze(snapshotOf(events))

        assertEquals(1, result.completenessCounts[DiagnosticEvidenceCompleteness.PARTIAL])
        assertEquals(1, result.sourceSummaries.single().completenessCounts[DiagnosticEvidenceCompleteness.PARTIAL])
    }

    @Test
    fun outputIsDeterministic() {
        val events = listOf(
            event(id = 2L, domain = "b.example.com"),
            event(id = 1L, domain = "a.example.com")
        )
        val first = DiagnosticEvidenceIntelligenceEngine.analyze(snapshotOf(events))
        val second = DiagnosticEvidenceIntelligenceEngine.analyze(snapshotOf(events))

        assertEquals(first, second)
        assertEquals(first.domainFrequencies, second.domainFrequencies)
    }

    @Test
    fun sourceSnapshotRemainsUnchangedAfterAggregation() {
        val events = listOf(event(id = 1L), event(id = 2L))
        val snapshot = snapshotOf(events)
        val beforeSize = snapshot.sourceSnapshots.single().events.size
        val beforeIds = snapshot.sourceSnapshots.single().events.map { it.id }

        DiagnosticEvidenceIntelligenceEngine.analyze(snapshot)

        assertEquals(beforeSize, snapshot.sourceSnapshots.single().events.size)
        assertEquals(beforeIds, snapshot.sourceSnapshots.single().events.map { it.id })
    }

    @Test
    fun provenanceSourceCountsAreSeparated() {
        val events = listOf(
            event(id = 1L, provenanceSource = com.aistudio.netgate.data.model.AdRuleSource.FILTER_LIST),
            event(id = 2L, provenanceSource = com.aistudio.netgate.data.model.AdRuleSource.UNKNOWN)
        )
        val result = DiagnosticEvidenceIntelligenceEngine.analyze(snapshotOf(events))

        assertEquals(1, result.provenanceSourceCounts["FILTER_LIST"])
        assertEquals(1, result.unknownProvenanceEventCount)
    }
}