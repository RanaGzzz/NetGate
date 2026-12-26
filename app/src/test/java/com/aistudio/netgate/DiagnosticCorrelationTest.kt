package com.aistudio.netgate

import com.aistudio.netgate.data.model.AdBlockDiagnosticDecision
import com.aistudio.netgate.data.model.AdBlockDiagnosticEvent
import com.aistudio.netgate.data.model.AdBlockDiagnosticOrigin
import com.aistudio.netgate.data.model.CorrelationState
import com.aistudio.netgate.data.model.DiagnosticSource
import com.aistudio.netgate.data.model.StreamingClassification
import com.aistudio.netgate.data.model.StreamingDiagnosticEvent
import com.aistudio.netgate.data.model.StreamingEvidenceSource
import com.aistudio.netgate.service.AdBlockDiagnosticsHub
import com.aistudio.netgate.service.BrowserDiagnosticsHub
import com.aistudio.netgate.service.DiagnosticCorrelationEngine
import com.aistudio.netgate.service.StreamingDiagnosticsHub
import com.aistudio.netgate.service.TlsSniObservation
import com.aistudio.netgate.service.policy.AdultContentFilterDiagnosticsHub
import com.aistudio.netgate.service.policy.FamilyRewriteDiagnosticsHub
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class DiagnosticCorrelationTest {

    @Before
    fun setUp() {
        FamilyRewriteDiagnosticsHub.clear()
        AdultContentFilterDiagnosticsHub.clear()
        StreamingDiagnosticsHub.clear()
        BrowserDiagnosticsHub.clear()
        FamilyRewriteDiagnosticsHub.enabled = true
        AdultContentFilterDiagnosticsHub.enabled = true
        StreamingDiagnosticsHub.enabled = true
        BrowserDiagnosticsHub.enabled = true
    }

    @After
    fun tearDown() {
        FamilyRewriteDiagnosticsHub.enabled = true
        AdultContentFilterDiagnosticsHub.enabled = true
        StreamingDiagnosticsHub.enabled = true
        BrowserDiagnosticsHub.enabled = true
    }

    private fun primary(domain: String = "example.com", offsetMs: Long = 0L): AdBlockDiagnosticEvent =
        AdBlockDiagnosticEvent(
            id = 42L,
            timestampMs = System.currentTimeMillis() + offsetMs,
            origin = AdBlockDiagnosticOrigin.DNS,
            domain = domain,
            decision = AdBlockDiagnosticDecision.BLOCKED
        )

    @Test
    fun exactMatchWithinWindow() {
        FamilyRewriteDiagnosticsHub.record(
            providerId = "p",
            providerName = "Provider",
            selectedMode = "ON",
            sourceHostname = "example.com",
            aliasDomain = "alias.example",
            state = com.aistudio.netgate.service.policy.FamilyRewriteDiagnosticState.POLICY_SELECTED,
            reason = "selected",
            path = "DNS"
        )
        val result = DiagnosticCorrelationEngine.correlate(primary())
        val match = result.observations.firstOrNull { it.source == com.aistudio.netgate.data.model.DiagnosticSource.FAMILY_REWRITE }
        assertEquals(CorrelationState.MATCH, match?.state)
    }

    @Test
    fun outsideWindowIsNoMatch() {
        FamilyRewriteDiagnosticsHub.record(
            providerId = "p",
            providerName = "Provider",
            selectedMode = "ON",
            sourceHostname = "example.com",
            aliasDomain = "alias.example",
            state = com.aistudio.netgate.service.policy.FamilyRewriteDiagnosticState.POLICY_SELECTED,
            reason = "selected",
            path = "DNS"
        )
        val result = DiagnosticCorrelationEngine.correlate(primary(offsetMs = -10_000L))
        val observation = result.observations.firstOrNull { it.source == com.aistudio.netgate.data.model.DiagnosticSource.FAMILY_REWRITE }
        assertEquals(CorrelationState.NO_MATCH, observation?.state)
    }

    @Test
    fun differentHostnameIsNoMatch() {
        FamilyRewriteDiagnosticsHub.record(
            providerId = "p",
            providerName = "Provider",
            selectedMode = "ON",
            sourceHostname = "other.com",
            aliasDomain = "alias.example",
            state = com.aistudio.netgate.service.policy.FamilyRewriteDiagnosticState.POLICY_SELECTED,
            reason = "selected",
            path = "DNS"
        )
        val result = DiagnosticCorrelationEngine.correlate(primary())
        val observation = result.observations.firstOrNull { it.source == com.aistudio.netgate.data.model.DiagnosticSource.FAMILY_REWRITE }
        assertEquals(CorrelationState.NO_MATCH, observation?.state)
    }

    @Test
    fun disabledSourceReported() {
        FamilyRewriteDiagnosticsHub.enabled = false
        val result = DiagnosticCorrelationEngine.correlate(primary())
        val status = result.sourceStatuses.firstOrNull { it.source == com.aistudio.netgate.data.model.DiagnosticSource.FAMILY_REWRITE }
        assertEquals(CorrelationState.DISABLED, status?.state)
    }

    @Test
    fun noRetainedEventsReportedUnavailable() {
        val result = DiagnosticCorrelationEngine.correlate(primary())
        val status = result.sourceStatuses.firstOrNull { it.source == com.aistudio.netgate.data.model.DiagnosticSource.FAMILY_REWRITE }
        assertEquals(CorrelationState.UNAVAILABLE, status?.state)
    }

    @Test
    fun unusableIdentityReportedUnavailable() {
        FamilyRewriteDiagnosticsHub.record(
            providerId = "p",
            providerName = "Provider",
            selectedMode = "ON",
            sourceHostname = "",
            aliasDomain = "",
            state = com.aistudio.netgate.service.policy.FamilyRewriteDiagnosticState.POLICY_SELECTED,
            reason = "selected",
            path = "DNS"
        )
        val result = DiagnosticCorrelationEngine.correlate(primary())
        val status = result.sourceStatuses.firstOrNull { it.source == com.aistudio.netgate.data.model.DiagnosticSource.FAMILY_REWRITE }
        assertEquals(CorrelationState.UNAVAILABLE, status?.state)
    }

    @Test
    fun tlsSuppliedMatch() {
        val now = System.currentTimeMillis()
        val result = DiagnosticCorrelationEngine.correlate(
            primary(),
            tlsSniObservation = TlsSniObservation(host = "example.com", status = com.aistudio.netgate.service.TlsSniInspectionStatus.ALLOWED, timestampMs = now)
        )
        val observation = result.observations.firstOrNull { it.source == com.aistudio.netgate.data.model.DiagnosticSource.TLS_SNI }
        assertEquals(CorrelationState.MATCH, observation?.state)
    }

    @Test
    fun tlsNotSuppliedUnavailable() {
        val result = DiagnosticCorrelationEngine.correlate(primary())
        val status = result.sourceStatuses.firstOrNull { it.source == com.aistudio.netgate.data.model.DiagnosticSource.TLS_SNI }
        assertEquals(CorrelationState.UNAVAILABLE, status?.state)
    }

    @Test
    fun deterministicTruncation() {
        StreamingDiagnosticsHub.enabled = true
        val now = System.currentTimeMillis()
        for (i in 1..75) {
            StreamingDiagnosticsHub.recordEvent(
                StreamingDiagnosticEvent(
                    id = 0L,
                    timestampMs = now,
                    classification = StreamingClassification.STREAMING_CANDIDATE,
                    evidenceSource = StreamingEvidenceSource.DNS,
                    domain = "example.com"
                )
            )
        }
        val result = DiagnosticCorrelationEngine.correlate(primary(offsetMs = 0))
        // Adjust primary timestamp to now by recreating? primary uses current time; close enough.
        assertEquals(50, result.observations.size)
    }

    @Test
    fun primaryDecisionImmutable() {
        val event = primary()
        val result = DiagnosticCorrelationEngine.correlate(event)
        assertEquals(event.decision.name, result.primaryDecision)
        assertEquals(event.id, result.primaryEventId)
        assertEquals(event.timestampMs, result.primaryTimestampMs)
    }

    @Test
    fun noFabricatedEventIdsForStatuses() {
        val result = DiagnosticCorrelationEngine.correlate(primary())
        val status = result.sourceStatuses.firstOrNull { it.source == com.aistudio.netgate.data.model.DiagnosticSource.TLS_SNI }
        assertEquals(null, status?.eventId)
    }
}
