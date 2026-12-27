package com.aistudio.netgate.diagnostics

import com.aistudio.netgate.data.model.AdBlockDiagnosticDecision
import com.aistudio.netgate.data.model.AdBlockDiagnosticEvent
import com.aistudio.netgate.data.model.AdBlockDiagnosticOrigin
import com.aistudio.netgate.data.model.AdBlockReason
import com.aistudio.netgate.service.AdBlockDiagnosticsHub
import com.aistudio.netgate.service.AppAttribution
import com.aistudio.netgate.service.AppAttributionType
import com.aistudio.netgate.data.model.EnforcementOutcome
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class DnsDiagnosticSourceAdapterTest {
    @Before
    fun setup() {
        AdBlockDiagnosticsHub.clear()
        AdBlockDiagnosticsHub.enabled = true
    }

    @After
    fun teardown() {
        AdBlockDiagnosticsHub.clear()
    }

    private fun dnsEvent(
        id: Long = 10L,
        origin: AdBlockDiagnosticOrigin = AdBlockDiagnosticOrigin.DNS,
        decision: AdBlockDiagnosticDecision = AdBlockDiagnosticDecision.BLOCKED,
        enforcement: EnforcementOutcome = EnforcementOutcome.WRITE_ACCEPTED
    ): AdBlockDiagnosticEvent = AdBlockDiagnosticEvent(
        id = id,
        timestampMs = System.currentTimeMillis(),
        origin = origin,
        domain = "example.com",
        decision = decision,
        blockReason = AdBlockReason.CUSTOM_RULE,
        provenance = com.aistudio.netgate.data.model.AdBlockProvenance(),
        appPackage = "com.example.app",
        appAttribution = AppAttribution(uid = 1, type = AppAttributionType.EXACT, primaryPackage = "com.example.app", resolved = true),
        filterListName = "Custom Rule",
        enforcementOutcome = enforcement
    )

    @Test
    fun `dns adapter includes dns origin events`() {
        AdBlockDiagnosticsHub.recordEvent(dnsEvent())
        val events = DnsDiagnosticSourceAdapter().collect()
        assertEquals(1, events.size)
        assertEquals(DiagnosticEvidenceSource.DNS, events[0].source)
        assertEquals(10L, events[0].id)
    }

    @Test
    fun `dns adapter excludes sni and other origins`() {
        AdBlockDiagnosticsHub.recordEvent(dnsEvent(origin = AdBlockDiagnosticOrigin.TLS_SNI))
        AdBlockDiagnosticsHub.recordEvent(dnsEvent(origin = AdBlockDiagnosticOrigin.HTTPS_PROXY))
        AdBlockDiagnosticsHub.recordEvent(dnsEvent(origin = AdBlockDiagnosticOrigin.APP_FIREWALL))
        assertEquals(0, DnsDiagnosticSourceAdapter().collect().size)
    }

    @Test
    fun `adblock adapter excludes dns origin events`() {
        AdBlockDiagnosticsHub.recordEvent(dnsEvent())
        val events = AdBlockDiagnosticSourceAdapter().collect()
        assertTrue(events.none { it.domain == "example.com" && it.source == DiagnosticEvidenceSource.ADBLOCK })
    }

    @Test
    fun `sni adapter unchanged`() {
        AdBlockDiagnosticsHub.recordEvent(dnsEvent(origin = AdBlockDiagnosticOrigin.TLS_SNI, id = 20L))
        val events = SniDiagnosticSourceAdapter().collect()
        assertEquals(1, events.size)
        assertEquals(DiagnosticEvidenceSource.SNI, events[0].source)
    }

    @Test
    fun `events retain identity and enforcement outcome`() {
        AdBlockDiagnosticsHub.recordEvent(dnsEvent(enforcement = EnforcementOutcome.WRITE_FAILED))
        val e = DnsDiagnosticSourceAdapter().collect().first()
        assertEquals(10L, e.id)
        assertEquals(DiagnosticEnforcementOutcome.ENFORCEMENT_FAILED, e.enforcementOutcome)
    }

    @Test
    fun `empty input is safe`() {
        assertEquals(0, DnsDiagnosticSourceAdapter().collect().size)
        assertEquals(0, AdBlockDiagnosticSourceAdapter().collect().size)
    }

    @Test
    fun `no source event mutated`() {
        val original = dnsEvent()
        AdBlockDiagnosticsHub.recordEvent(original)
        DnsDiagnosticSourceAdapter().collect()
        val snap = AdBlockDiagnosticsHub.snapshot()
        assertEquals(original.domain, snap.first().domain)
        assertEquals(original.id, snap.first().id)
    }
}
