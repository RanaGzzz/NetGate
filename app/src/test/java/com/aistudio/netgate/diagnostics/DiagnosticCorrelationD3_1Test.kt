package com.aistudio.netgate.diagnostics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DiagnosticCorrelationD3_1Test {

    private fun event(
        source: DiagnosticEvidenceSource,
        id: Long,
        domain: String? = "example.test",
        timestampMs: Long = 1000L
    ): DiagnosticEvidenceEvent =
        DiagnosticEvidenceEvent(
            id = id,
            timestampMs = timestampMs,
            source = source,
            category = com.aistudio.netgate.data.model.DiagnosticEvidenceCategory.UNKNOWN_UNAVAILABLE,
            domain = domain
        )

    @Test
    fun blankDomainProducesNoRelationships() {
        val primary = event(DiagnosticEvidenceSource.ADBLOCK, 1L, domain = "   ")
        val candidate = event(DiagnosticEvidenceSource.SNI, 2L)
        val result = DiagnosticCorrelationEngine.correlate(primary, listOf(primary, candidate))
        assertTrue(result.relatedEvents.isEmpty())
        assertTrue(result.relationships.isEmpty())
    }

    @Test
    fun missingTimestampProducesNoRelationships() {
        val primary = event(DiagnosticEvidenceSource.ADBLOCK, 1L, timestampMs = 0L)
        val candidate = event(DiagnosticEvidenceSource.SNI, 2L)
        val result = DiagnosticCorrelationEngine.correlate(primary, listOf(primary, candidate))
        assertTrue(result.relatedEvents.isEmpty())
    }

    @Test
    fun zeroCandidateTimestampProducesNoRelationships() {
        val primary = event(DiagnosticEvidenceSource.ADBLOCK, 1L)
        val candidate = event(DiagnosticEvidenceSource.SNI, 2L, timestampMs = 0L)
        val result = DiagnosticCorrelationEngine.correlate(primary, listOf(primary, candidate))
        assertTrue(result.relatedEvents.isEmpty())
    }

    @Test
    fun exactTimestampAndDomainMatchRemainsHeuristic() {
        val primary = event(DiagnosticEvidenceSource.ADBLOCK, 1L, timestampMs = 1000L)
        val candidate = event(DiagnosticEvidenceSource.SNI, 2L, timestampMs = 1000L)
        val result = DiagnosticCorrelationEngine.correlate(primary, listOf(primary, candidate))
        assertEquals(1, result.relationships.size)
        assertEquals(DiagnosticCorrelationKind.HEURISTIC, result.relationships.first().kind)
        assertFalse(result.relationships.first().kind == DiagnosticCorrelationKind.CONFIRMED)
    }

    @Test
    fun exactWindowBoundaryIsIncluded() {
        val primary = event(DiagnosticEvidenceSource.ADBLOCK, 1L, timestampMs = 1000L)
        val candidate = event(DiagnosticEvidenceSource.SNI, 2L, timestampMs = 1000L + 30_000L)
        val result = DiagnosticCorrelationEngine.correlate(primary, listOf(primary, candidate), windowMs = 30_000L)
        assertEquals(1, result.relatedEvents.size)
    }

    @Test
    fun justOutsideWindowIsExcluded() {
        val primary = event(DiagnosticEvidenceSource.ADBLOCK, 1L, timestampMs = 1000L)
        val candidate = event(DiagnosticEvidenceSource.SNI, 2L, timestampMs = 1000L + 30_001L)
        val result = DiagnosticCorrelationEngine.correlate(primary, listOf(primary, candidate), windowMs = 30_000L)
        assertTrue(result.relatedEvents.isEmpty())
    }

    @Test
    fun differentDomainsDoNotCorrelate() {
        val primary = event(DiagnosticEvidenceSource.ADBLOCK, 1L, domain = "a.test")
        val candidate = event(DiagnosticEvidenceSource.SNI, 2L, domain = "b.test")
        val result = DiagnosticCorrelationEngine.correlate(primary, listOf(primary, candidate))
        assertTrue(result.relatedEvents.isEmpty())
    }

    @Test
    fun duplicateEventsArePrevented() {
        val primary = event(DiagnosticEvidenceSource.ADBLOCK, 1L)
        val duplicate = event(DiagnosticEvidenceSource.ADBLOCK, 1L)
        val result = DiagnosticCorrelationEngine.correlate(primary, listOf(primary, duplicate))
        assertTrue(result.relatedEvents.isEmpty())
    }

    @Test
    fun chronologicalOrderingIsStable() {
        val primary = event(DiagnosticEvidenceSource.ADBLOCK, 1L, timestampMs = 2000L)
        val older = event(DiagnosticEvidenceSource.DNS, 2L, timestampMs = 1000L)
        val newer = event(DiagnosticEvidenceSource.FIREWALL, 3L, timestampMs = 3000L)
        val result = DiagnosticCorrelationEngine.correlate(primary, listOf(primary, older, newer))
        assertEquals(listOf(1000L, 2000L, 3000L), result.chronologicalEvents.map { it.timestampMs })
    }

    @Test
    fun validCorrelationStillWorks() {
        val primary = event(DiagnosticEvidenceSource.ADBLOCK, 1L, timestampMs = 1000L)
        val candidate = event(DiagnosticEvidenceSource.SNI, 2L, timestampMs = 1500L)
        val result = DiagnosticCorrelationEngine.correlate(primary, listOf(primary, candidate))
        assertEquals(1, result.relatedEvents.size)
        assertTrue(result.relationships.all { it.kind == DiagnosticCorrelationKind.HEURISTIC })
    }

    @Test
    fun negativePrimaryTimestampProducesNoRelationships() {
        val primary = event(DiagnosticEvidenceSource.ADBLOCK, 1L, timestampMs = -1L)
        val candidate = event(DiagnosticEvidenceSource.SNI, 2L)
        val result = DiagnosticCorrelationEngine.correlate(primary, listOf(primary, candidate))
        assertTrue(result.relatedEvents.isEmpty())
    }

    @Test
    fun negativeCandidateTimestampProducesNoRelationships() {
        val primary = event(DiagnosticEvidenceSource.ADBLOCK, 1L)
        val candidate = event(DiagnosticEvidenceSource.SNI, 2L, timestampMs = -1L)
        val result = DiagnosticCorrelationEngine.correlate(primary, listOf(primary, candidate))
        assertTrue(result.relatedEvents.isEmpty())
    }

    @Test
    fun blankCandidateDomainProducesNoRelationships() {
        val primary = event(DiagnosticEvidenceSource.ADBLOCK, 1L)
        val candidate = event(DiagnosticEvidenceSource.SNI, 2L, domain = "   ")
        val result = DiagnosticCorrelationEngine.correlate(primary, listOf(primary, candidate))
        assertTrue(result.relatedEvents.isEmpty())
    }

    @Test
    fun caseInsensitiveDomainsNormalize() {
        val primary = event(DiagnosticEvidenceSource.ADBLOCK, 1L, domain = "Example.TEST")
        val candidate = event(DiagnosticEvidenceSource.SNI, 2L, domain = "example.test")
        val result = DiagnosticCorrelationEngine.correlate(primary, listOf(primary, candidate))
        assertEquals(1, result.relatedEvents.size)
    }

    @Test
    fun trailingDotNormalizes() {
        val primary = event(DiagnosticEvidenceSource.ADBLOCK, 1L, domain = "example.test.")
        val candidate = event(DiagnosticEvidenceSource.SNI, 2L, domain = "example.test")
        val result = DiagnosticCorrelationEngine.correlate(primary, listOf(primary, candidate))
        assertEquals(1, result.relatedEvents.size)
    }

    @Test
    fun malformedDomainsDoNotMatch() {
        val primary = event(DiagnosticEvidenceSource.ADBLOCK, 1L, domain = "example.test")
        val candidate = event(DiagnosticEvidenceSource.SNI, 2L, domain = "example..test")
        val result = DiagnosticCorrelationEngine.correlate(primary, listOf(primary, candidate))
        assertTrue(result.relatedEvents.isEmpty())
    }

    @Test
    fun nullDomainProducesNoRelationships() {
        val primary = event(DiagnosticEvidenceSource.ADBLOCK, 1L, domain = null)
        val candidate = event(DiagnosticEvidenceSource.SNI, 2L)
        val result = DiagnosticCorrelationEngine.correlate(primary, listOf(primary, candidate))
        assertTrue(result.relatedEvents.isEmpty())
    }

    @Test
    fun overflowSafeDistanceCalculation() {
        val primary = event(DiagnosticEvidenceSource.ADBLOCK, 1L, timestampMs = Long.MAX_VALUE - 5L)
        val candidate = event(DiagnosticEvidenceSource.SNI, 2L, timestampMs = Long.MAX_VALUE)
        val result = DiagnosticCorrelationEngine.correlate(primary, listOf(primary, candidate), windowMs = 10L)
        assertEquals(1, result.relatedEvents.size)
    }

    @Test
    fun exactBoundaryRemainsIncludedAfterHardening() {
        val primary = event(DiagnosticEvidenceSource.ADBLOCK, 1L, timestampMs = 1000L)
        val candidate = event(DiagnosticEvidenceSource.SNI, 2L, timestampMs = 1000L + 30_000L)
        val result = DiagnosticCorrelationEngine.correlate(primary, listOf(primary, candidate), windowMs = 30_000L)
        assertEquals(1, result.relatedEvents.size)
    }

    @Test
    fun justOutsideBoundaryRemainsExcludedAfterHardening() {
        val primary = event(DiagnosticEvidenceSource.ADBLOCK, 1L, timestampMs = 1000L)
        val candidate = event(DiagnosticEvidenceSource.SNI, 2L, timestampMs = 1000L + 30_001L)
        val result = DiagnosticCorrelationEngine.correlate(primary, listOf(primary, candidate), windowMs = 30_000L)
        assertTrue(result.relatedEvents.isEmpty())
    }
}