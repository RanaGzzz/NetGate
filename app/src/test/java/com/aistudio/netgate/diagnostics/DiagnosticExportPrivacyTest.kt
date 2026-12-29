package com.aistudio.netgate.diagnostics

import com.aistudio.netgate.service.AppAttribution
import com.aistudio.netgate.service.AppAttributionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DiagnosticExportPrivacyTest {

    private fun event(
        domain: String? = "secret.example.test",
        matchedRule: String? = "tracker.example.test",
        ruleList: String? = "Secret List",
        app: String? = "com.secret.app",
        provenanceTitle: String? = "Secret List Title",
        timestampMs: Long = 123456789L,
        exceptions: List<DiagnosticExceptionEvidence> = emptyList()
    ): DiagnosticEvidenceEvent =
        DiagnosticEvidenceEvent(
            id = 42L,
            timestampMs = timestampMs,
            source = DiagnosticEvidenceSource.ADBLOCK,
            category = com.aistudio.netgate.data.model.DiagnosticEvidenceCategory.UNKNOWN_UNAVAILABLE,
            domain = domain,
            decision = DiagnosticDecision.BLOCKED,
            decisionSource = "FILTER_LIST",
            matchedRule = matchedRule,
            ruleListIdentity = ruleList,
            precedence = "first-match",
            exception = "none",
            appAttribution = if (app.isNullOrBlank()) null else AppAttribution(
                uid = 7,
                type = AppAttributionType.EXACT,
                primaryPackage = app
            ),
            provenance = com.aistudio.netgate.data.model.AdBlockProvenance(
                source = com.aistudio.netgate.data.model.AdRuleSource.FILTER_LIST,
                sourceListTitle = provenanceTitle.orEmpty()
            ),
            completeness = DiagnosticEvidenceCompleteness.COMPLETE,
            enforcementOutcome = DiagnosticEnforcementOutcome.BLOCK_DECISION_MADE,
            exceptions = exceptions
        )

    @Test
    fun defaultProfileRedactsIdentifyingFields() {
        val exported = DiagnosticExportRedactor.redactEvent(event(), DiagnosticExportPrivacyProfile.DEFAULT, "e1")
        assertEquals(DiagnosticExportFieldClassification.REDACTED, exported.domain.classification)
        assertEquals(DiagnosticExportFieldClassification.REDACTED, exported.matchedRule.classification)
        assertEquals(DiagnosticExportFieldClassification.REDACTED, exported.ruleSupplier.classification)
        assertEquals(DiagnosticExportFieldClassification.REDACTED, exported.attributedApp.classification)
        assertEquals(DiagnosticExportFieldClassification.REDACTED, exported.provenanceDetail.classification)
        assertNull(exported.domain.value)
        assertNull(exported.attributedApp.value)
    }

    @Test
    fun defaultProfileKeepsSafeFields() {
        val exported = DiagnosticExportRedactor.redactEvent(event(), DiagnosticExportPrivacyProfile.DEFAULT, "e1")
        assertEquals(DiagnosticDecision.BLOCKED, exported.decision)
        assertEquals(DiagnosticEnforcementOutcome.BLOCK_DECISION_MADE, exported.enforcementOutcome)
        assertEquals(DiagnosticEvidenceCompleteness.COMPLETE, exported.completeness)
        assertEquals(DiagnosticExportFieldClassification.ALLOWED, exported.provenanceSource.classification)
        assertEquals("FILTER_LIST", exported.provenanceSource.value)
    }

    @Test
    fun defaultProfileBucketsTimestamps() {
        val exported = DiagnosticExportRedactor.redactEvent(event(timestampMs = 123456789L), DiagnosticExportPrivacyProfile.DEFAULT, "e1")
        assertEquals(123420000L, exported.timestampMs)
    }

    @Test
    fun detailedProfileIncludesApprovedIdentifiers() {
        val exported = DiagnosticExportRedactor.redactEvent(event(), DiagnosticExportPrivacyProfile.DETAILED, "e1")
        assertEquals("secret.example.test", exported.domain.value)
        assertEquals("tracker.example.test", exported.matchedRule.value)
        assertEquals("Secret List", exported.ruleSupplier.value)
        assertEquals("com.secret.app", exported.attributedApp.value)
        assertEquals(123456789L, exported.timestampMs)
    }

    @Test
    fun missingValuesRemainUnavailable() {
        val exported = DiagnosticExportRedactor.redactEvent(
            event(domain = null, matchedRule = null, ruleList = null, app = null, provenanceTitle = null),
            DiagnosticExportPrivacyProfile.DETAILED,
            "e1"
        )
        assertEquals(DiagnosticExportFieldClassification.UNAVAILABLE, exported.domain.classification)
        assertEquals(DiagnosticExportFieldClassification.UNAVAILABLE, exported.matchedRule.classification)
        assertEquals(DiagnosticExportFieldClassification.UNAVAILABLE, exported.ruleSupplier.classification)
        assertEquals(DiagnosticExportFieldClassification.UNAVAILABLE, exported.attributedApp.classification)
        assertEquals(DiagnosticExportFieldClassification.UNAVAILABLE, exported.provenanceDetail.classification)
    }

    @Test
    fun invalidTimestampIsHandledSafely() {
        val exported = DiagnosticExportRedactor.redactEvent(event(timestampMs = 0L), DiagnosticExportPrivacyProfile.DEFAULT, "e1")
        assertEquals(0L, exported.timestampMs)
        assertEquals(DiagnosticExportFieldClassification.UNAVAILABLE, exported.timestampClassification)
    }

    @Test
    fun extremeTimestampDoesNotOverflow() {
        val exported = DiagnosticExportRedactor.redactEvent(event(timestampMs = Long.MAX_VALUE), DiagnosticExportPrivacyProfile.DEFAULT, "e1")
        assertTrue(exported.timestampMs > 0L)
    }

    @Test
    fun relationshipsRemainIntact() {
        val events = listOf(event(), event(domain = "other.example.test").copy(id = 43L))
        val correlation = DiagnosticCorrelation(
            primaryEvent = events.first(),
            relatedEvents = listOf(events.last()),
            relationships = listOf(
                DiagnosticCorrelationRelationship(
                    fromSource = events.first().source,
                    fromEventId = events.first().id,
                    toSource = events.last().source,
                    toEventId = events.last().id,
                    kind = DiagnosticCorrelationKind.HEURISTIC,
                    rationale = "same domain",
                    timestampMs = events.last().timestampMs
                )
            ),
            chronologicalEvents = events
        )
        val batch = DiagnosticExportRedactor.redactBatch(events, listOf(correlation), emptyList(), DiagnosticExportPrivacyProfile.DEFAULT)
        assertEquals(2, batch.events.size)
        assertEquals(1, batch.correlations.first().relatedExportEventIds.size)
        assertEquals(batch.events.first().exportEventId, batch.correlations.first().primaryExportEventId)
        assertEquals(batch.events.last().exportEventId, batch.correlations.first().relatedExportEventIds.first())
    }

    @Test
    fun originalEvidenceIsNotModified() {
        val original = event()
        val originalDomain = original.domain
        val originalTimestamp = original.timestampMs
        DiagnosticExportRedactor.redactEvent(original, DiagnosticExportPrivacyProfile.DEFAULT, "e1")
        assertEquals(originalDomain, original.domain)
        assertEquals(originalTimestamp, original.timestampMs)
    }

    @Test
    fun distinctEventsWithSameSourceAndIdReceiveDifferentExportIds() {
        val first = event(domain = "first.example.test", timestampMs = 1000L)
        val second = event(domain = "second.example.test", timestampMs = 2000L).copy(id = first.id)
        val exported = DiagnosticExportRedactor.redactEvents(listOf(first, second), DiagnosticExportPrivacyProfile.DEFAULT)
        assertEquals(2, exported.size)
        assertEquals("e1", exported[0].exportEventId)
        assertEquals("e2", exported[1].exportEventId)
    }

    @Test
    fun distinctEventsWithSameTimestampRemainDistinct() {
        val first = event(domain = "first.example.test", timestampMs = 1000L)
        val second = event(domain = "second.example.test", timestampMs = 1000L).copy(id = first.id)
        val exported = DiagnosticExportRedactor.redactEvents(listOf(first, second), DiagnosticExportPrivacyProfile.DEFAULT)
        assertEquals("e1", exported[0].exportEventId)
        assertEquals("e2", exported[1].exportEventId)
    }

    @Test
    fun correlationReferencesIntendedDuplicateEvent() {
        val first = event(domain = "first.example.test", timestampMs = 1000L)
        val second = event(domain = "second.example.test", timestampMs = 2000L).copy(id = first.id)
        val correlation = DiagnosticCorrelation(
            primaryEvent = first,
            relatedEvents = listOf(second),
            relationships = listOf(
                DiagnosticCorrelationRelationship(
                    fromSource = first.source,
                    fromEventId = first.id,
                    toSource = second.source,
                    toEventId = second.id,
                    kind = DiagnosticCorrelationKind.HEURISTIC,
                    rationale = "duplicate source id",
                    timestampMs = second.timestampMs
                )
            ),
            chronologicalEvents = listOf(second, first)
        )
        val timeline = DiagnosticDecisionTimeline(
            event = first,
            steps = listOf(
                com.aistudio.netgate.diagnostics.DiagnosticTimelineStep(
                    stage = com.aistudio.netgate.diagnostics.DiagnosticTimelineStage.OBSERVED_EVENT,
                    available = true,
                    detail = "detail"
                )
            )
        )
        val batch = DiagnosticExportRedactor.redactBatch(
            listOf(first, second),
            listOf(correlation),
            listOf(timeline),
            DiagnosticExportPrivacyProfile.DEFAULT
        )
        assertEquals("e1", batch.correlations.first().primaryExportEventId)
        assertEquals(listOf("e2"), batch.correlations.first().relatedExportEventIds)
        assertEquals(listOf("e2", "e1"), batch.correlations.first().chronologicalExportEventIds)
        assertEquals("e1", batch.timelines.first().exportEventId)
    }

    @Test
    fun repeatedReferencesToSameEventResolveConsistently() {
        val first = event(domain = "first.example.test", timestampMs = 1000L)
        val second = event(domain = "second.example.test", timestampMs = 2000L).copy(id = first.id)
        val correlation = DiagnosticCorrelation(
            primaryEvent = first,
            relatedEvents = listOf(first),
            relationships = emptyList(),
            chronologicalEvents = listOf(first)
        )
        val batch = DiagnosticExportRedactor.redactBatch(
            listOf(first, second),
            listOf(correlation),
            emptyList(),
            DiagnosticExportPrivacyProfile.DEFAULT
        )
        assertEquals("e1", batch.correlations.first().primaryExportEventId)
        assertEquals(listOf("e1"), batch.correlations.first().relatedExportEventIds)
        assertEquals(listOf("e1"), batch.correlations.first().chronologicalExportEventIds)
    }

    @Test
    fun redactedEventOrderingIsDeterministic() {
        val first = event(domain = "first.example.test", timestampMs = 1000L)
        val second = event(domain = "second.example.test", timestampMs = 2000L).copy(id = first.id)
        val firstRun = DiagnosticExportRedactor.redactEvents(listOf(first, second), DiagnosticExportPrivacyProfile.DEFAULT).map { it.exportEventId }
        val secondRun = DiagnosticExportRedactor.redactEvents(listOf(first, second), DiagnosticExportPrivacyProfile.DEFAULT).map { it.exportEventId }
        assertEquals(firstRun, secondRun)
        assertEquals(listOf("e1", "e2"), firstRun)
    }

    @Test
    fun defaultProfileRedactsStructuredExceptionsInOrder() {
        val structured = listOf(
            DiagnosticExceptionEvidence(
                com.aistudio.netgate.service.policy.PolicyExceptionKind.AD_FILTER_EXCEPTION,
                "first.exception.example"
            ),
            DiagnosticExceptionEvidence(
                com.aistudio.netgate.service.policy.PolicyExceptionKind.ADULT_CONTENT_EXCEPTION,
                null
            )
        )
        val exported = DiagnosticExportRedactor.redactEvent(
            event(exceptions = structured),
            DiagnosticExportPrivacyProfile.DEFAULT,
            "e1"
        )
        assertEquals(2, exported.exceptions.size)
        exported.exceptions.forEach { entry ->
            assertEquals(DiagnosticExportFieldClassification.REDACTED, entry.kind.classification)
            assertNull(entry.kind.value)
        }
        assertEquals(DiagnosticExportFieldClassification.REDACTED, exported.exceptions[0].matchedRuleDomain.classification)
        assertNull(exported.exceptions[0].matchedRuleDomain.value)
        assertEquals(DiagnosticExportFieldClassification.UNAVAILABLE, exported.exceptions[1].matchedRuleDomain.classification)
        assertNull(exported.exceptions[1].matchedRuleDomain.value)
        // Legacy exception export field is unchanged.
        assertEquals(DiagnosticExportFieldClassification.REDACTED, exported.exception.classification)
    }

    @Test
    fun detailedProfileIncludesStructuredExceptionsInOrder() {
        val structured = listOf(
            DiagnosticExceptionEvidence(
                com.aistudio.netgate.service.policy.PolicyExceptionKind.AD_FILTER_EXCEPTION,
                "first.exception.example"
            ),
            DiagnosticExceptionEvidence(
                com.aistudio.netgate.service.policy.PolicyExceptionKind.ADULT_CONTENT_EXCEPTION,
                null
            )
        )
        val exported = DiagnosticExportRedactor.redactEvent(
            event(exceptions = structured),
            DiagnosticExportPrivacyProfile.DETAILED,
            "e1"
        )
        assertEquals(2, exported.exceptions.size)
        assertEquals(DiagnosticExportFieldClassification.ALLOWED, exported.exceptions[0].kind.classification)
        assertEquals("AD_FILTER_EXCEPTION", exported.exceptions[0].kind.value)
        assertEquals(DiagnosticExportFieldClassification.ALLOWED, exported.exceptions[0].matchedRuleDomain.classification)
        assertEquals("first.exception.example", exported.exceptions[0].matchedRuleDomain.value)
        assertEquals("ADULT_CONTENT_EXCEPTION", exported.exceptions[1].kind.value)
        assertEquals(DiagnosticExportFieldClassification.UNAVAILABLE, exported.exceptions[1].matchedRuleDomain.classification)
        assertNull(exported.exceptions[1].matchedRuleDomain.value)
    }

    @Test
    fun noArbitraryFieldsExist() {
        val exported = DiagnosticExportRedactor.redactEvent(event(), DiagnosticExportPrivacyProfile.DEFAULT, "e1")
        // Compile-time allowlist: only declared fields can exist.
        assertEquals("e1", exported.exportEventId)
        assertEquals(DiagnosticExportFieldClassification.REDACTED, exported.domain.classification)
    }
}