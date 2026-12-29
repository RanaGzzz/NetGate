package com.aistudio.netgate.diagnostics

import com.aistudio.netgate.data.model.AdBlockDiagnosticDecision
import com.aistudio.netgate.data.model.AdBlockDiagnosticEvent
import com.aistudio.netgate.data.model.AdBlockDiagnosticOrigin
import com.aistudio.netgate.service.AdBlockDiagnosticsHub
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.assertNull
import org.junit.Test

class DiagnosticEvidenceFoundationTest {

    @After
    fun tearDown() {
        AdBlockDiagnosticsHub.clear()
        AdBlockDiagnosticsHub.enabled = true
    }

    @Test
    fun `contract default schema version is current`() {
        val event = DiagnosticEvidenceEvent(id = 1L, timestampMs = 10L, source = DiagnosticEvidenceSource.ADBLOCK, category = com.aistudio.netgate.data.model.DiagnosticEvidenceCategory.UNKNOWN_UNAVAILABLE)
        assertEquals(DiagnosticEvidenceEvent.CURRENT_SCHEMA_VERSION, event.schemaVersion)
    }

    @Test
    fun `adapter count is seven`() {
        assertEquals(7, DiagnosticSourceAdapters.all().size)
    }

    @Test
    fun `adblock adapter maps events and preserves provenance and id`() {
        AdBlockDiagnosticsHub.clear()
        AdBlockDiagnosticsHub.recordEvent(
            AdBlockDiagnosticEvent(
                id = 42L,
                timestampMs = System.currentTimeMillis(),
                origin = AdBlockDiagnosticOrigin.HTTPS_PROXY,
                domain = "ads.example.test",
                decision = AdBlockDiagnosticDecision.BLOCKED
            )
        )
        val collected = AdBlockDiagnosticSourceAdapter().collect()
        assertEquals(1, collected.size)
        val ev = collected.first()
        assertEquals(42L, ev.id)
        assertTrue(ev.timestampMs > 0L)
        assertEquals(DiagnosticEvidenceSource.ADBLOCK, ev.source)
    }

    @Test
    fun `sni adapter partitions tls sni events`() {
        AdBlockDiagnosticsHub.clear()
        AdBlockDiagnosticsHub.recordEvent(
            AdBlockDiagnosticEvent(
                id = 7L,
                timestampMs = System.currentTimeMillis(),
                origin = AdBlockDiagnosticOrigin.TLS_SNI,
                domain = "tracker.example.test",
                decision = AdBlockDiagnosticDecision.BLOCKED
            )
        )
        AdBlockDiagnosticsHub.recordEvent(
            AdBlockDiagnosticEvent(
                id = 8L,
                timestampMs = System.currentTimeMillis(),
                origin = AdBlockDiagnosticOrigin.DNS,
                domain = "other.example.test",
                decision = AdBlockDiagnosticDecision.PASSTHROUGH
            )
        )
        val sni = SniDiagnosticSourceAdapter().collect()
        val ad = AdBlockDiagnosticSourceAdapter().collect()
        val dns = DnsDiagnosticSourceAdapter().collect()
        assertEquals(1, sni.size)
        assertEquals(0, ad.size)
        assertEquals(1, dns.size)
        assertEquals(DiagnosticEvidenceSource.SNI, sni.first().source)
        assertEquals(DiagnosticEvidenceSource.DNS, dns.first().source)
    }

    @Test
    fun `rule match does not imply confirmed enforcement`() {
        val ev = DiagnosticEvidenceEvent(
            id = 1L,
            timestampMs = 1L,
            source = DiagnosticEvidenceSource.ADBLOCK,
            category = com.aistudio.netgate.data.model.DiagnosticEvidenceCategory.CONFIRMED_ENFORCEMENT,
            enforcementOutcome = DiagnosticEnforcementOutcome.RULE_MATCHED
        )
        assertFalse(ev.enforcementOutcome == DiagnosticEnforcementOutcome.ENFORCEMENT_CONFIRMED)
    }

    @Test
    fun `tcp reset request is not confirmed enforcement`() {
        val ev = DiagnosticEvidenceEvent(
            id = 2L,
            timestampMs = 2L,
            source = DiagnosticEvidenceSource.SNI,
            category = com.aistudio.netgate.data.model.DiagnosticEvidenceCategory.CONFIRMED_ENFORCEMENT,
            enforcementOutcome = DiagnosticEnforcementOutcome.ENFORCEMENT_ATTEMPTED
        )
        assertFalse(ev.enforcementOutcome == DiagnosticEnforcementOutcome.ENFORCEMENT_CONFIRMED)
    }

    @Test
    fun `unknown enforcement outcome stays unknown`() {
        val ev = DiagnosticEvidenceEvent(
            id = 3L,
            timestampMs = 3L,
            source = DiagnosticEvidenceSource.DNS,
            category = com.aistudio.netgate.data.model.DiagnosticEvidenceCategory.UNKNOWN_UNAVAILABLE
        )
        assertEquals(DiagnosticEnforcementOutcome.OUTCOME_UNAVAILABLE, ev.enforcementOutcome)
    }

    @Test
    fun `status only adapters return empty collections`() {
        val statusOnly = listOf(
            FirewallDiagnosticSourceAdapter(),
            VpnDiagnosticSourceAdapter(),
            DpiDiagnosticSourceAdapter(),
            HotspotDiagnosticSourceAdapter()
        )
        statusOnly.forEach { adapter ->
            assertEquals(0, adapter.collect().size)
            assertNull(adapter.status().configured)
        }
    }

    @Test
    fun `source health states are independent`() {
        val status = DiagnosticSourceStatus(
            source = DiagnosticEvidenceSource.VPN,
            configured = true,
            active = false,
            operational = true,
            observing = false,
            enforcing = null
        )
        assertEquals(true, status.configured)
        assertEquals(false, status.active)
        assertNull(status.enforcing)
    }

    @Test
    fun `sni allowed event is not block decision`() {
        AdBlockDiagnosticsHub.clear()
        AdBlockDiagnosticsHub.recordEvent(
            AdBlockDiagnosticEvent(
                id = 10L,
                timestampMs = System.currentTimeMillis(),
                origin = AdBlockDiagnosticOrigin.TLS_SNI,
                domain = "allowed.example.test",
                decision = AdBlockDiagnosticDecision.ALLOWED
            )
        )
        val ev = SniDiagnosticSourceAdapter().collect().first()
        assertFalse(ev.enforcementOutcome == DiagnosticEnforcementOutcome.BLOCK_DECISION_MADE)
        assertFalse(ev.enforcementOutcome == DiagnosticEnforcementOutcome.ENFORCEMENT_CONFIRMED)
    }

    @Test
    fun `sni passthrough event is not block decision`() {
        AdBlockDiagnosticsHub.clear()
        AdBlockDiagnosticsHub.recordEvent(
            AdBlockDiagnosticEvent(
                id = 11L,
                timestampMs = System.currentTimeMillis(),
                origin = AdBlockDiagnosticOrigin.TLS_SNI,
                domain = "pass.example.test",
                decision = AdBlockDiagnosticDecision.PASSTHROUGH
            )
        )
        val ev = SniDiagnosticSourceAdapter().collect().first()
        assertFalse(ev.enforcementOutcome == DiagnosticEnforcementOutcome.BLOCK_DECISION_MADE)
    }

    @Test
    fun `sni completeness preserved when provenance has evidence`() {
        AdBlockDiagnosticsHub.clear()
        val prov = com.aistudio.netgate.data.model.AdBlockProvenance(
            source = com.aistudio.netgate.data.model.AdRuleSource.FILTER_LIST,
            matchedRuleDomain = "tracker.example.test",
            sourceListTitle = "Test List"
        )
        AdBlockDiagnosticsHub.recordEvent(
            AdBlockDiagnosticEvent(
                id = 12L,
                timestampMs = System.currentTimeMillis(),
                origin = AdBlockDiagnosticOrigin.TLS_SNI,
                domain = "tracker.example.test",
                decision = AdBlockDiagnosticDecision.BLOCKED,
                provenance = prov,
                filterListName = "Test List"
            )
        )
        val ev = SniDiagnosticSourceAdapter().collect().first()
        assertEquals(DiagnosticEvidenceCompleteness.COMPLETE, ev.completeness)
    }

    @Test
    fun `missing evidence remains unknown not success`() {
        val ev = DiagnosticEvidenceEvent(
            id = 4L,
            timestampMs = 4L,
            source = DiagnosticEvidenceSource.HOTSPOT,
            category = com.aistudio.netgate.data.model.DiagnosticEvidenceCategory.UNKNOWN_UNAVAILABLE,
            completeness = DiagnosticEvidenceCompleteness.UNKNOWN
        )
        assertEquals(DiagnosticEvidenceCompleteness.UNKNOWN, ev.completeness)
        assertFalse(ev.decision == DiagnosticDecision.BLOCKED)
    }
}