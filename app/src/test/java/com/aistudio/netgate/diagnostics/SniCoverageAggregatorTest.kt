package com.aistudio.netgate.diagnostics

import com.aistudio.netgate.data.model.AdBlockDiagnosticDecision
import com.aistudio.netgate.data.model.AdBlockDiagnosticEvent
import com.aistudio.netgate.data.model.AdBlockDiagnosticOrigin
import com.aistudio.netgate.data.model.AdBlockReason
import com.aistudio.netgate.service.TlsSniInspectionStatus
import org.junit.Assert.assertEquals
import org.junit.Test

class SniCoverageAggregatorTest {
    private fun event(
        origin: AdBlockDiagnosticOrigin = AdBlockDiagnosticOrigin.TLS_SNI,
        domain: String = "example.com",
        decision: AdBlockDiagnosticDecision = AdBlockDiagnosticDecision.PASSTHROUGH,
        blockReason: AdBlockReason = AdBlockReason.NONE,
        matchedRuleDomain: String = "",
        tlsStatus: TlsSniInspectionStatus? = null
    ): AdBlockDiagnosticEvent {
        return AdBlockDiagnosticEvent(
            id = 1L,
            timestampMs = 1L,
            origin = origin,
            domain = domain,
            decision = decision,
            blockReason = blockReason,
            provenance = com.aistudio.netgate.data.model.AdBlockProvenance(
                source = com.aistudio.netgate.data.model.AdRuleSource.UNKNOWN,
                matchedRuleDomain = matchedRuleDomain
            ),
            tlsSniStatus = tlsStatus
        )
    }

    @Test
    fun `empty snapshot yields zeros`() {
        val c = SniCoverageAggregator.aggregate(emptyList())
        assertEquals(0, c.inspectionEvents)
        assertEquals(0, c.failOpen)
        assertEquals(0, c.noSni)
        assertEquals(0, c.incomplete)
        assertEquals(0, c.unsupported)
        assertEquals(0, c.notTls)
    }

    @Test
    fun `non-SNI events are ignored`() {
        val c = SniCoverageAggregator.aggregate(listOf(event(origin = AdBlockDiagnosticOrigin.DNS)))
        assertEquals(0, c.inspectionEvents)
    }

    @Test
    fun `each fallback status counted independently`() {
        val events = listOf(
            event(tlsStatus = TlsSniInspectionStatus.NO_SNI),
            event(tlsStatus = TlsSniInspectionStatus.INCOMPLETE),
            event(tlsStatus = TlsSniInspectionStatus.UNSUPPORTED),
            event(tlsStatus = TlsSniInspectionStatus.NOT_TLS)
        )
        val c = SniCoverageAggregator.aggregate(events)
        assertEquals(1, c.noSni)
        assertEquals(1, c.incomplete)
        assertEquals(1, c.unsupported)
        assertEquals(1, c.notTls)
        assertEquals(4, c.failOpen)
    }

    @Test
    fun `fail-open aggregate equals sum of reasons`() {
        val events = listOf(
            event(tlsStatus = TlsSniInspectionStatus.NO_SNI),
            event(tlsStatus = TlsSniInspectionStatus.NO_SNI),
            event(tlsStatus = TlsSniInspectionStatus.INCOMPLETE)
        )
        val c = SniCoverageAggregator.aggregate(events)
        assertEquals(c.noSni + c.incomplete + c.unsupported + c.notTls, c.failOpen)
    }

    @Test
    fun `existing metrics unchanged`() {
        val events = listOf(
            event(domain = "a.com", decision = AdBlockDiagnosticDecision.BLOCKED, blockReason = AdBlockReason.ADS, matchedRuleDomain = "rule"),
            event(domain = "b.com", decision = AdBlockDiagnosticDecision.ALLOWED),
            event(domain = "c.com", decision = AdBlockDiagnosticDecision.PASSTHROUGH)
        )
        val c = SniCoverageAggregator.aggregate(events)
        assertEquals(3, c.inspectionEvents)
        assertEquals(3, c.hostnamesExtracted)
        assertEquals(1, c.deterministicMatches)
        assertEquals(1, c.confirmedBlocks)
        assertEquals(1, c.explicitAllows)
        assertEquals(1, c.nonMatches)
    }

    @Test
    fun `null tls status is not counted as fail-open`() {
        val events = listOf(event(tlsStatus = null))
        val c = SniCoverageAggregator.aggregate(events)
        assertEquals(0, c.failOpen)
        assertEquals(0, c.noSni)
    }
}
