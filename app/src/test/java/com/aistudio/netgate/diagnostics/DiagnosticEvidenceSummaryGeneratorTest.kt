package com.aistudio.netgate.diagnostics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DiagnosticEvidenceSummaryGeneratorTest {

    private fun event(
        id: Long = 1L,
        decision: DiagnosticDecision = DiagnosticDecision.BLOCKED,
        enforcementOutcome: DiagnosticEnforcementOutcome = DiagnosticEnforcementOutcome.BLOCK_DECISION_MADE,
        domain: String? = "example.com",
        timestampMs: Long = 1000L,
        ruleListIdentity: String = "",
        provenanceSource: com.aistudio.netgate.data.model.AdRuleSource = com.aistudio.netgate.data.model.AdRuleSource.UNKNOWN
    ): DiagnosticEvidenceEvent =
        DiagnosticEvidenceEvent(
            id = id,
            timestampMs = timestampMs,
            source = DiagnosticEvidenceSource.ADBLOCK,
            category = com.aistudio.netgate.data.model.DiagnosticEvidenceCategory.UNKNOWN_UNAVAILABLE,
            domain = domain,
            decision = decision,
            ruleListIdentity = ruleListIdentity,
            provenance = com.aistudio.netgate.data.model.AdBlockProvenance(source = provenanceSource),
            completeness = DiagnosticEvidenceCompleteness.COMPLETE,
            enforcementOutcome = enforcementOutcome
        )

    private fun snapshotOf(events: List<DiagnosticEvidenceEvent>): DiagnosticEvidenceSnapshot =
        DiagnosticEvidenceSnapshot(
            collectedAtMs = 12345L,
            sourceSnapshots = listOf(
                DiagnosticEvidenceSourceSnapshot(
                    source = DiagnosticEvidenceSource.ADBLOCK,
                    availability = DiagnosticEvidenceAvailability.STRUCTURED_AVAILABLE,
                    events = events,
                    status = null,
                    collectionTimestampMs = 12345L,
                    collectionSucceeded = true
                )
            )
        )

    @Test
    fun headlineReportsObservedEventCount() {
        val events = listOf(event(id = 1L), event(id = 2L))
        val intelligence = DiagnosticEvidenceIntelligenceEngine.analyze(snapshotOf(events))
        val summary = DiagnosticEvidenceSummaryGenerator.generate(intelligence)

        assertEquals("Observed 2 diagnostic events.", summary.headline)
    }

    @Test
    fun headlineReportsNoEvents() {
        val intelligence = DiagnosticEvidenceIntelligenceEngine.analyze(snapshotOf(emptyList()))
        val summary = DiagnosticEvidenceSummaryGenerator.generate(intelligence)

        assertEquals("No diagnostic events observed.", summary.headline)
    }

    @Test
    fun timeRangeIsFormattedForValidTimestamps() {
        val events = listOf(event(id = 1L, timestampMs = 1000L), event(id = 2L, timestampMs = 2000L))
        val intelligence = DiagnosticEvidenceIntelligenceEngine.analyze(snapshotOf(events))
        val summary = DiagnosticEvidenceSummaryGenerator.generate(intelligence)

        assertTrue(summary.timeRange.startsWith("Time range: "))
        assertTrue(summary.timeRange.contains("1970-01-01T00:00:01Z"))
        assertTrue(summary.timeRange.contains("1970-01-01T00:00:02Z"))
    }

    @Test
    fun timeRangeIsUnavailableForInvalidTimestamps() {
        val events = listOf(event(id = 1L, timestampMs = 0L))
        val intelligence = DiagnosticEvidenceIntelligenceEngine.analyze(snapshotOf(events))
        val summary = DiagnosticEvidenceSummaryGenerator.generate(intelligence)

        assertEquals("Time range: unavailable (no valid event timestamps).", summary.timeRange)
    }

    @Test
    fun freshnessUsesCollectionTimestamp() {
        val intelligence = DiagnosticEvidenceIntelligenceEngine.analyze(snapshotOf(emptyList()))
        val summary = DiagnosticEvidenceSummaryGenerator.generate(intelligence)

        assertEquals(
            "Evidence collection timestamp: 1970-01-01T00:00:12.345Z. " +
                "This is collection time, not event age or current protection status.",
            summary.freshness
        )
    }

    @Test
    fun detailsIncludeDecisionCounts() {
        val events = listOf(
            event(id = 1L, decision = DiagnosticDecision.BLOCKED),
            event(id = 2L, decision = DiagnosticDecision.ALLOWED)
        )
        val intelligence = DiagnosticEvidenceIntelligenceEngine.analyze(snapshotOf(events))
        val summary = DiagnosticEvidenceSummaryGenerator.generate(intelligence)

        assertTrue(summary.details.any { it.contains("blocked: 1") })
        assertTrue(summary.details.any { it.contains("allowed: 1") })
    }

    @Test
    fun detailsIncludeEnforcementCounts() {
        val events = listOf(
            event(id = 1L, enforcementOutcome = DiagnosticEnforcementOutcome.ENFORCEMENT_CONFIRMED)
        )
        val intelligence = DiagnosticEvidenceIntelligenceEngine.analyze(snapshotOf(events))
        val summary = DiagnosticEvidenceSummaryGenerator.generate(intelligence)

        assertTrue(summary.details.any { it.contains("confirmed 1") })
    }

    @Test
    fun distinctDomainsAreCountedWithoutNames() {
        val events = listOf(
            event(id = 1L, domain = "ads.example.com"),
            event(id = 2L, domain = "ads.example.com")
        )
        val snapshot = snapshotOf(events)
        val intelligence = DiagnosticEvidenceIntelligenceEngine.analyze(snapshot)
        val summary = DiagnosticEvidenceSummaryGenerator.generate(snapshot)

        assertTrue(summary.details.any { it.contains("Distinct domains observed: 1") })
        assertFalse(summary.toString().contains("ads.example.com"))
    }

    @Test
    fun noRepeatedDomainsMessageIsReported() {
        val events = listOf(event(id = 1L, domain = "example.com"))
        val intelligence = DiagnosticEvidenceIntelligenceEngine.analyze(snapshotOf(events))
        val summary = DiagnosticEvidenceSummaryGenerator.generate(intelligence)

        assertTrue(summary.details.any { it.contains("Distinct domains observed: 1") })
    }

    @Test
    fun limitationsIncludeUnavailableSource() {
        val sourceSnapshot = DiagnosticEvidenceSourceSnapshot(
            source = DiagnosticEvidenceSource.DNS,
            availability = DiagnosticEvidenceAvailability.UNKNOWN_OR_FAILED,
            events = emptyList(),
            status = null,
            collectionTimestampMs = 12345L,
            collectionSucceeded = false
        )
        val snapshot = DiagnosticEvidenceSnapshot(
            collectedAtMs = 12345L,
            sourceSnapshots = listOf(sourceSnapshot)
        )
        val intelligence = DiagnosticEvidenceIntelligenceEngine.analyze(snapshot)
        val summary = DiagnosticEvidenceSummaryGenerator.generate(intelligence)

        assertTrue(summary.limitations.any { it.contains("unavailable or incomplete") })
    }

    @Test
    fun limitationsIncludeIncompleteEvidence() {
        val eventInstance = event(id = 1L).copy(completeness = DiagnosticEvidenceCompleteness.PARTIAL)
        val intelligence = DiagnosticEvidenceIntelligenceEngine.analyze(snapshotOf(listOf(eventInstance)))
        val summary = DiagnosticEvidenceSummaryGenerator.generate(intelligence)

        assertTrue(summary.limitations.any { it.contains("Some evidence is incomplete") })
    }

    @Test
    fun limitationsIncludeNoEnforcementChange() {
        val intelligence = DiagnosticEvidenceIntelligenceEngine.analyze(snapshotOf(emptyList()))
        val summary = DiagnosticEvidenceSummaryGenerator.generate(intelligence)

        assertTrue(summary.limitations.any { it.contains("No enforcement, policy, or settings were changed") })
    }

    @Test
    fun outputIsDeterministic() {
        val events = listOf(event(id = 2L), event(id = 1L))
        val first = DiagnosticEvidenceSummaryGenerator.generate(
            DiagnosticEvidenceIntelligenceEngine.analyze(snapshotOf(events))
        )
        val second = DiagnosticEvidenceSummaryGenerator.generate(
            DiagnosticEvidenceIntelligenceEngine.analyze(snapshotOf(events))
        )

        assertEquals(first, second)
    }

    @Test
    fun summaryDoesNotMakeUnsupportedClaims() {
        val events = listOf(event(id = 1L))
        val intelligence = DiagnosticEvidenceIntelligenceEngine.analyze(snapshotOf(events))
        val summary = DiagnosticEvidenceSummaryGenerator.generate(intelligence)

        val allText = (listOf(summary.headline, summary.timeRange, summary.freshness) +
            summary.details + summary.limitations).joinToString(" ")
        assertFalse(allText.contains("threat prevented", ignoreCase = true))
        assertFalse(allText.contains("malware stopped", ignoreCase = true))
    }

    @Test
    fun decisionSummaryIncludesUnavailableCount() {
        val events = listOf(event(id = 1L, decision = DiagnosticDecision.UNAVAILABLE))
        val intelligence = DiagnosticEvidenceIntelligenceEngine.analyze(snapshotOf(events))
        val summary = DiagnosticEvidenceSummaryGenerator.generate(intelligence)

        assertTrue(summary.details.any { it.contains("unavailable: 1") })
    }

    @Test
    fun enforcementSummaryIncludesRuleMatchedAndBlockDecisionMade() {
        val events = listOf(
            event(id = 1L, enforcementOutcome = DiagnosticEnforcementOutcome.RULE_MATCHED),
            event(id = 2L, enforcementOutcome = DiagnosticEnforcementOutcome.BLOCK_DECISION_MADE)
        )
        val intelligence = DiagnosticEvidenceIntelligenceEngine.analyze(snapshotOf(events))
        val summary = DiagnosticEvidenceSummaryGenerator.generate(intelligence)

        assertTrue(summary.details.any { it.contains("rule matched 1") })
        assertTrue(summary.details.any { it.contains("block decision made 1") })
    }

    @Test
    fun zeroCountEnumValuesAreRepresented() {
        val intelligence = DiagnosticEvidenceIntelligenceEngine.analyze(snapshotOf(emptyList()))
        val summary = DiagnosticEvidenceSummaryGenerator.generate(intelligence)

        val detailText = summary.details.joinToString(" ")
        assertTrue(detailText.contains("blocked: 0"))
        assertTrue(detailText.contains("allowed: 0"))
        assertTrue(detailText.contains("rule matched 0"))
        assertTrue(detailText.contains("block decision made 0"))
        assertTrue(detailText.contains("confirmed 0"))
        assertTrue(detailText.contains("unavailable: 0"))
    }

    @Test
    fun nonPositiveCollectionTimestampIsUnavailable() {
        val snapshot = DiagnosticEvidenceSnapshot(
            collectedAtMs = 0L,
            sourceSnapshots = listOf(
                DiagnosticEvidenceSourceSnapshot(
                    source = DiagnosticEvidenceSource.ADBLOCK,
                    availability = DiagnosticEvidenceAvailability.STRUCTURED_AVAILABLE,
                    events = emptyList(),
                    status = null,
                    collectionTimestampMs = 0L,
                    collectionSucceeded = true
                )
            )
        )
        val intelligence = DiagnosticEvidenceIntelligenceEngine.analyze(snapshot)
        val summary = DiagnosticEvidenceSummaryGenerator.generate(intelligence)

        assertEquals("Evidence collection timestamp: unavailable (invalid collection timestamp).", summary.freshness)
    }

    @Test
    fun snapshotAndIntelligenceEntryPointsAgreeWhenExplainabilityIsProvided() {
        val events = listOf(event(id = 1L), event(id = 2L))
        val snapshot = snapshotOf(events)
        val intelligence = DiagnosticEvidenceIntelligenceEngine.analyze(snapshot)
        val explainability = DiagnosticExplainabilityAggregator.aggregate(snapshot)

        val fromSnapshot = DiagnosticEvidenceSummaryGenerator.generate(snapshot)
        val fromBoth = DiagnosticEvidenceSummaryGenerator.generate(intelligence, explainability)

        assertEquals(fromSnapshot, fromBoth)
    }

    @Test
    fun privacyScopeLimitationIsReported() {
        val intelligence = DiagnosticEvidenceIntelligenceEngine.analyze(snapshotOf(emptyList()))
        val summary = DiagnosticEvidenceSummaryGenerator.generate(intelligence)

        assertTrue(summary.limitations.any { it.contains("Privacy scope for exposed domain and filter-list names is unresolved") })
    }

    @Test
    fun statusOnlySourcesAreSurfaced() {
        val sourceSnapshot = DiagnosticEvidenceSourceSnapshot(
            source = DiagnosticEvidenceSource.DNS,
            availability = DiagnosticEvidenceAvailability.STATUS_ONLY,
            events = emptyList(),
            status = null,
            collectionTimestampMs = 12345L,
            collectionSucceeded = true
        )
        val snapshot = DiagnosticEvidenceSnapshot(
            collectedAtMs = 12345L,
            sourceSnapshots = listOf(sourceSnapshot)
        )
        val intelligence = DiagnosticEvidenceIntelligenceEngine.analyze(snapshot)
        val summary = DiagnosticEvidenceSummaryGenerator.generate(intelligence)

        assertTrue(summary.limitations.any { it.contains("status-only") })
        assertFalse(summary.limitations.any { it.contains("unavailable or incomplete") })
    }

    @Test
    fun manualPrivacySentinelsDoNotLeak() {
        val sentinelDomain = "SENTINEL_DOMAIN_123"
        val sentinelPackage = "SENTINEL_PACKAGE_456"
        val sentinelFilter = "SENTINEL_FILTER_789"
        val sentinelProvenance = "SENTINEL_PROVENANCE_012"
        val sentinelUrl = "https://SENTINEL_URL_345.example"
        val sentinelException = "SENTINEL_EXCEPTION_678"
        val sentinelRule = "SENTINEL_RULE_901"
        val ev = DiagnosticEvidenceEvent(
            id = 1L,
            timestampMs = 1000L,
            source = DiagnosticEvidenceSource.ADBLOCK,
            category = com.aistudio.netgate.data.model.DiagnosticEvidenceCategory.UNKNOWN_UNAVAILABLE,
            domain = sentinelDomain,
            decision = DiagnosticDecision.BLOCKED,
            decisionSource = "source",
            matchedRule = sentinelRule,
            ruleListIdentity = sentinelFilter,
            precedence = "first",
            exception = sentinelException,
            appAttribution = com.aistudio.netgate.service.AppAttribution(
                uid = 1,
                type = com.aistudio.netgate.service.AppAttributionType.EXACT,
                packages = listOf(sentinelPackage),
                primaryPackage = sentinelPackage,
                resolved = true
            ),
            completeness = DiagnosticEvidenceCompleteness.COMPLETE,
            enforcementOutcome = DiagnosticEnforcementOutcome.ENFORCEMENT_CONFIRMED,
            provenance = com.aistudio.netgate.data.model.AdBlockProvenance(
                source = com.aistudio.netgate.data.model.AdRuleSource.FILTER_LIST,
                sourceListId = sentinelProvenance,
                sourceListTitle = sentinelProvenance,
                matchedRuleDomain = sentinelRule,
                ruleIdentifier = sentinelProvenance
            ),
            sourceDetails = mapOf("sourceUrl" to sentinelUrl)
        )
        val snapshot = DiagnosticEvidenceSnapshot(
            collectedAtMs = 12345L,
            sourceSnapshots = listOf(
                DiagnosticEvidenceSourceSnapshot(
                    source = DiagnosticEvidenceSource.ADBLOCK,
                    availability = DiagnosticEvidenceAvailability.STRUCTURED_AVAILABLE,
                    events = listOf(ev),
                    status = null,
                    collectionTimestampMs = 12345L,
                    collectionSucceeded = true
                )
            )
        )
        val summary = DiagnosticEvidenceSummaryGenerator.generate(snapshot)
        val allText = (listOf(summary.headline, summary.timeRange, summary.freshness) +
            summary.details + summary.limitations).joinToString(" ") + " " + summary.toString()
        listOf(
            sentinelDomain,
            sentinelPackage,
            sentinelFilter,
            sentinelProvenance,
            sentinelUrl,
            sentinelException,
            sentinelRule
        ).forEach { sentinel ->
            assertFalse(allText.contains(sentinel))
        }
    }

    @Test
    fun explicitDenominatorsArePresent() {
        val events = listOf(event(id = 1L), event(id = 2L))
        val snapshot = snapshotOf(events)
        val summary = DiagnosticEvidenceSummaryGenerator.generate(snapshot)
        val details = summary.details.joinToString(" ")
        assertTrue(details.contains("of 2 events") || details.contains("of 2 sources"))
        assertFalse(details.contains("Total observed event instances"))
    }

    @Test
    fun absentExceptionIsNotMissing() {
        val events = listOf(event(id = 1L))
        val snapshot = snapshotOf(events)
        val summary = DiagnosticEvidenceSummaryGenerator.generate(snapshot)
        val details = summary.details.joinToString(" ")
        assertFalse(details.contains("missing exception", ignoreCase = true))
    }

    @Test
    fun resolvedAttributionWithoutPrimaryPackageIsKnownInSummary() {
        val attribution = com.aistudio.netgate.service.AppAttribution(
            uid = 2,
            type = com.aistudio.netgate.service.AppAttributionType.SHARED_UID,
            packages = listOf("pkg-a"),
            primaryPackage = null,
            resolved = true
        )
        val ev = event(id = 1L).copy(appAttribution = attribution)
        val snapshot = snapshotOf(listOf(ev))
        val summary = DiagnosticEvidenceSummaryGenerator.generate(snapshot)
        assertTrue(summary.details.any { it.contains("Events with resolved app attribution: 1 of 1 events") })
        assertTrue(summary.details.any { it.contains("unknown app attribution: 0 of 1 events") })
    }

    @Test
    fun failedCollectionIsDistinctFromEmptyCollection() {
        val failedSource = DiagnosticEvidenceSourceSnapshot(
            source = DiagnosticEvidenceSource.DNS,
            availability = DiagnosticEvidenceAvailability.UNKNOWN_OR_FAILED,
            events = emptyList(),
            status = null,
            collectionTimestampMs = 12345L,
            collectionSucceeded = false
        )
        val snapshot = DiagnosticEvidenceSnapshot(collectedAtMs = 12345L, sourceSnapshots = listOf(failedSource))
        val summary = DiagnosticEvidenceSummaryGenerator.generate(snapshot)
        assertTrue(summary.details.any { it.contains("failed 1") })
        assertTrue(summary.limitations.any { it.contains("unavailable or incomplete") })
    }

    @Test
    fun statusOnlySourceIsNotStructured() {
        val statusSource = DiagnosticEvidenceSourceSnapshot(
            source = DiagnosticEvidenceSource.DNS,
            availability = DiagnosticEvidenceAvailability.STATUS_ONLY,
            events = emptyList(),
            status = null,
            collectionTimestampMs = 12345L,
            collectionSucceeded = true
        )
        val snapshot = DiagnosticEvidenceSnapshot(collectedAtMs = 12345L, sourceSnapshots = listOf(statusSource))
        val summary = DiagnosticEvidenceSummaryGenerator.generate(snapshot)
        assertTrue(summary.details.any { it.contains("status-only 1") })
        assertTrue(summary.details.any { it.contains("structured 0") })
    }

    @Test
    fun noPercentagesOrCausalClaims() {
        val events = listOf(event(id = 1L))
        val snapshot = snapshotOf(events)
        val summary = DiagnosticEvidenceSummaryGenerator.generate(snapshot)
        val allText = (listOf(summary.headline, summary.timeRange, summary.freshness) + summary.details + summary.limitations).joinToString(" ")
        assertFalse(allText.contains("%"))
        assertFalse(allText.contains("caused", ignoreCase = true))
        assertFalse(allText.contains("prevented", ignoreCase = true))
    }

    @Test
    fun summaryInputIsNotMutated() {
        val events = listOf(event(id = 1L), event(id = 2L))
        val snapshot = snapshotOf(events)
        val before = snapshot.events.size
        DiagnosticEvidenceSummaryGenerator.generate(snapshot)
        assertEquals(before, snapshot.events.size)
    }
}
