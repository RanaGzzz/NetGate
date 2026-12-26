package com.aistudio.netgate.diagnostics

import com.aistudio.netgate.ui.theme.NetGateTheme
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.assertNull
import org.junit.Test

class DiagnosticCorrelationD3Test {

    @After
    fun tearDown() {
        com.aistudio.netgate.service.AdBlockDiagnosticsHub.clear()
        com.aistudio.netgate.service.AdBlockDiagnosticsHub.enabled = true
    }

    private fun event(
        source: DiagnosticEvidenceSource,
        id: Long,
        domain: String = "example.test",
        timestampMs: Long = 1000L,
        decision: DiagnosticDecision = DiagnosticDecision.BLOCKED,
        enforcement: DiagnosticEnforcementOutcome = DiagnosticEnforcementOutcome.BLOCK_DECISION_MADE
    ): DiagnosticEvidenceEvent =
        DiagnosticEvidenceEvent(
            id = id,
            timestampMs = timestampMs,
            source = source,
            category = com.aistudio.netgate.data.model.DiagnosticEvidenceCategory.UNKNOWN_UNAVAILABLE,
            domain = domain,
            decision = decision,
            decisionSource = "test",
            matchedRule = "rule",
            ruleListIdentity = "list",
            precedence = "first-match",
            appAttribution = com.aistudio.netgate.service.AppAttribution(uid = 1, type = com.aistudio.netgate.service.AppAttributionType.EXACT, primaryPackage = "pkg"),
            enforcementOutcome = enforcement
        )

    @Test
    fun crossSourceCorrelationGroupsSameDomain() {
        val primary = event(DiagnosticEvidenceSource.ADBLOCK, 1L)
        val related = event(DiagnosticEvidenceSource.SNI, 2L, timestampMs = 1500L)
        val result = DiagnosticCorrelationEngine.correlate(primary, listOf(primary, related))
        assertEquals(1, result.relatedEvents.size)
        assertEquals(DiagnosticEvidenceSource.SNI, result.relatedEvents.first().source)
    }

    @Test
    fun chronologicalOrderIsPreserved() {
        val primary = event(DiagnosticEvidenceSource.ADBLOCK, 1L, timestampMs = 2000L)
        val older = event(DiagnosticEvidenceSource.DNS, 2L, timestampMs = 1000L)
        val newer = event(DiagnosticEvidenceSource.FIREWALL, 3L, timestampMs = 3000L)
        val result = DiagnosticCorrelationEngine.correlate(primary, listOf(primary, older, newer))
        assertEquals(listOf(1000L, 2000L, 3000L), result.chronologicalEvents.map { it.timestampMs })
    }

    @Test
    fun duplicateEventsArePrevented() {
        val primary = event(DiagnosticEvidenceSource.ADBLOCK, 1L)
        val duplicate = event(DiagnosticEvidenceSource.ADBLOCK, 1L)
        val result = DiagnosticCorrelationEngine.correlate(primary, listOf(primary, duplicate))
        assertEquals(0, result.relatedEvents.size)
    }

    @Test
    fun missingEvidenceStaysUnavailable() {
        val ev = DiagnosticEvidenceEvent(
            id = 5L,
            timestampMs = 5L,
            source = DiagnosticEvidenceSource.HOTSPOT,
            category = com.aistudio.netgate.data.model.DiagnosticEvidenceCategory.UNKNOWN_UNAVAILABLE
        )
        val explanation = DiagnosticPolicyExplainer.explain(ev)
        assertTrue(explanation.unavailable.contains("matched rule"))
        assertFalse(explanation.enforcementConfirmed)
    }

    @Test
    fun heuristicVersusConfirmedLabels() {
        val primary = event(DiagnosticEvidenceSource.ADBLOCK, 1L, timestampMs = 1000L)
        val heuristic = event(DiagnosticEvidenceSource.SNI, 2L, timestampMs = 2000L)
        val result = DiagnosticCorrelationEngine.correlate(primary, listOf(primary, heuristic))
        assertEquals(DiagnosticCorrelationKind.HEURISTIC, result.relationships.first().kind)
    }

    @Test
    fun policyPrecedenceAndExceptionExplained() {
        val ev = event(DiagnosticEvidenceSource.ADBLOCK, 1L)
        val explanation = DiagnosticPolicyExplainer.explain(ev)
        assertEquals("first-match", explanation.precedence)
        assertEquals("pkg", explanation.attributedApp)
        assertTrue(explanation.plainLanguage.contains("first-match"))
    }

    @Test
    fun enforcementOutcomeIsNotConfirmedForBlockDecision() {
        val ev = event(DiagnosticEvidenceSource.ADBLOCK, 1L, enforcement = DiagnosticEnforcementOutcome.BLOCK_DECISION_MADE)
        val explanation = DiagnosticPolicyExplainer.explain(ev)
        assertFalse(explanation.enforcementConfirmed)
        val timeline = DiagnosticDecisionTimelineBuilder.build(ev)
        assertFalse(timeline.availableStages.contains(DiagnosticTimelineStage.ENFORCEMENT_RESULT))
    }

    @Test
    fun incompleteAttributionStaysUnknown() {
        val ev = DiagnosticEvidenceEvent(
            id = 9L,
            timestampMs = 9L,
            source = DiagnosticEvidenceSource.DPI,
            category = com.aistudio.netgate.data.model.DiagnosticEvidenceCategory.UNKNOWN_UNAVAILABLE,
            decision = DiagnosticDecision.BLOCKED
        )
        val explanation = DiagnosticPolicyExplainer.explain(ev)
        assertNull(explanation.attributedApp)
        assertTrue(explanation.unavailable.contains("app attribution"))
    }

    @Test
    fun timelineOnlyShowsSupportedStages() {
        val ev = event(DiagnosticEvidenceSource.ADBLOCK, 1L, enforcement = DiagnosticEnforcementOutcome.ENFORCEMENT_CONFIRMED)
        val timeline = DiagnosticDecisionTimelineBuilder.build(ev)
        assertTrue(timeline.availableStages.contains(DiagnosticTimelineStage.ENFORCEMENT_ATTEMPT))
        assertTrue(timeline.availableStages.contains(DiagnosticTimelineStage.ENFORCEMENT_RESULT))
    }
}