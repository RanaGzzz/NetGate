package com.aistudio.netgate

import com.aistudio.netgate.data.model.AdBlockDiagnosticDecision
import com.aistudio.netgate.data.model.AdBlockDiagnosticEvent
import com.aistudio.netgate.data.model.AdBlockDiagnosticOrigin
import com.aistudio.netgate.data.model.DiagnosticEvidenceCategory
import com.aistudio.netgate.data.model.EnforcementOutcome
import com.aistudio.netgate.data.model.DiagnosticEvidenceClassifier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class EnforcementOutcomeSemanticsTest {

    @Test
    fun `blocked decision only is not confirmed enforcement`() {
        val event = AdBlockDiagnosticEvent(
            id = 1L,
            timestampMs = 1L,
            origin = AdBlockDiagnosticOrigin.DNS,
            domain = "ads.example.test",
            decision = AdBlockDiagnosticDecision.BLOCKED,
            enforcementOutcome = EnforcementOutcome.DECISION_ONLY
        )
        assertNotEquals(DiagnosticEvidenceCategory.CONFIRMED_ENFORCEMENT, DiagnosticEvidenceClassifier.categoryFor(event))
        assertEquals(DiagnosticEvidenceCategory.OBSERVED_BEHAVIOR, DiagnosticEvidenceClassifier.categoryFor(event))
    }

    @Test
    fun `blocked write accepted reflects successful local handoff only`() {
        val event = AdBlockDiagnosticEvent(
            id = 2L,
            timestampMs = 2L,
            origin = AdBlockDiagnosticOrigin.DNS,
            domain = "ads.example.test",
            decision = AdBlockDiagnosticDecision.BLOCKED,
            enforcementOutcome = EnforcementOutcome.WRITE_ACCEPTED
        )
        assertEquals(DiagnosticEvidenceCategory.CONFIRMED_ENFORCEMENT, DiagnosticEvidenceClassifier.categoryFor(event))
    }

    @Test
    fun `blocked write failed is not successful enforcement`() {
        val event = AdBlockDiagnosticEvent(
            id = 3L,
            timestampMs = 3L,
            origin = AdBlockDiagnosticOrigin.TLS_SNI,
            domain = "tracker.example.test",
            decision = AdBlockDiagnosticDecision.BLOCKED,
            enforcementOutcome = EnforcementOutcome.WRITE_FAILED
        )
        assertNotEquals(DiagnosticEvidenceCategory.CONFIRMED_ENFORCEMENT, DiagnosticEvidenceClassifier.categoryFor(event))
        assertEquals(DiagnosticEvidenceCategory.UNKNOWN_UNAVAILABLE, DiagnosticEvidenceClassifier.categoryFor(event))
    }

    @Test
    fun `cname observed never becomes enforcement`() {
        val blocked = AdBlockDiagnosticEvent(
            id = 4L,
            timestampMs = 4L,
            origin = AdBlockDiagnosticOrigin.DNS,
            domain = "cname.example.test",
            decision = AdBlockDiagnosticDecision.BLOCKED,
            enforcementOutcome = EnforcementOutcome.DECISION_ONLY
        )
        assertNotEquals(DiagnosticEvidenceCategory.CONFIRMED_ENFORCEMENT, DiagnosticEvidenceClassifier.categoryFor(blocked))

        val allowed = AdBlockDiagnosticEvent(
            id = 5L,
            timestampMs = 5L,
            origin = AdBlockDiagnosticOrigin.DNS,
            domain = "cname.example.test",
            decision = AdBlockDiagnosticDecision.ALLOWED
        )
        assertNotEquals(DiagnosticEvidenceCategory.CONFIRMED_ENFORCEMENT, DiagnosticEvidenceClassifier.categoryFor(allowed))
    }

    @Test
    fun `existing event constructor remains compatible`() {
        val event = AdBlockDiagnosticEvent(
            id = 6L,
            timestampMs = 6L,
            origin = AdBlockDiagnosticOrigin.DNS,
            domain = "example.test",
            decision = AdBlockDiagnosticDecision.ALLOWED
        )
        assertEquals(EnforcementOutcome.DECISION_ONLY, event.enforcementOutcome)
    }

    @Test
    fun `dns sni and hotspot write outcomes are represented`() {
        listOf(
            EnforcementOutcome.DECISION_ONLY,
            EnforcementOutcome.WRITE_ACCEPTED,
            EnforcementOutcome.WRITE_FAILED,
            EnforcementOutcome.NOT_APPLICABLE
        ).forEach { outcome ->
            val event = AdBlockDiagnosticEvent(
                id = 7L,
                timestampMs = 7L,
                origin = AdBlockDiagnosticOrigin.DNS,
                domain = "example.test",
                decision = AdBlockDiagnosticDecision.BLOCKED,
                enforcementOutcome = outcome
            )
            assertEquals(outcome, event.enforcementOutcome)
        }
    }

    @Test
    fun `hotspot block successful write is represented`() {
        val event = com.aistudio.netgate.data.model.AdBlockDiagnosticEvent(
            id = 8L,
            timestampMs = 8L,
            origin = com.aistudio.netgate.data.model.AdBlockDiagnosticOrigin.HOTSPOT_PROXY,
            domain = "ads.example.test",
            decision = com.aistudio.netgate.data.model.AdBlockDiagnosticDecision.BLOCKED,
            enforcementOutcome = com.aistudio.netgate.data.model.EnforcementOutcome.WRITE_ACCEPTED
        )
        org.junit.Assert.assertEquals(com.aistudio.netgate.data.model.AdBlockDiagnosticOrigin.HOTSPOT_PROXY, event.origin)
        org.junit.Assert.assertEquals(com.aistudio.netgate.data.model.DiagnosticEvidenceCategory.CONFIRMED_ENFORCEMENT, com.aistudio.netgate.data.model.DiagnosticEvidenceClassifier.categoryFor(event))
    }

    @Test
    fun `hotspot block failed write is not successful enforcement`() {
        val event = com.aistudio.netgate.data.model.AdBlockDiagnosticEvent(
            id = 9L,
            timestampMs = 9L,
            origin = com.aistudio.netgate.data.model.AdBlockDiagnosticOrigin.HOTSPOT_PROXY,
            domain = "ads.example.test",
            decision = com.aistudio.netgate.data.model.AdBlockDiagnosticDecision.BLOCKED,
            enforcementOutcome = com.aistudio.netgate.data.model.EnforcementOutcome.WRITE_FAILED
        )
        org.junit.Assert.assertNotEquals(com.aistudio.netgate.data.model.DiagnosticEvidenceCategory.CONFIRMED_ENFORCEMENT, com.aistudio.netgate.data.model.DiagnosticEvidenceClassifier.categoryFor(event))
    }

    @Test
    fun `hotspot non block decisions are not confirmed enforcement`() {
        listOf(com.aistudio.netgate.data.model.AdBlockDiagnosticDecision.ALLOWED, com.aistudio.netgate.data.model.AdBlockDiagnosticDecision.PASSTHROUGH).forEach { decision ->
            val event = com.aistudio.netgate.data.model.AdBlockDiagnosticEvent(
                id = 10L,
                timestampMs = 10L,
                origin = com.aistudio.netgate.data.model.AdBlockDiagnosticOrigin.HOTSPOT_PROXY,
                domain = "example.test",
                decision = decision
            )
            org.junit.Assert.assertNotEquals(com.aistudio.netgate.data.model.DiagnosticEvidenceCategory.CONFIRMED_ENFORCEMENT, com.aistudio.netgate.data.model.DiagnosticEvidenceClassifier.categoryFor(event))
        }
    }

    @Test
    fun `hotspot event constructor remains compatible`() {
        val event = com.aistudio.netgate.data.model.AdBlockDiagnosticEvent(
            id = 11L,
            timestampMs = 11L,
            origin = com.aistudio.netgate.data.model.AdBlockDiagnosticOrigin.HOTSPOT_PROXY,
            domain = "example.test",
            decision = com.aistudio.netgate.data.model.AdBlockDiagnosticDecision.BLOCKED
        )
        org.junit.Assert.assertEquals(com.aistudio.netgate.data.model.EnforcementOutcome.DECISION_ONLY, event.enforcementOutcome)
    }

}
