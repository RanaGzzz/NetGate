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
import org.junit.Assert.assertNull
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
        enforcement: EnforcementOutcome = EnforcementOutcome.WRITE_ACCEPTED,
        evidence: com.aistudio.netgate.service.policy.PolicyDecisionEvidence? = null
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
        enforcementOutcome = enforcement,
        evidence = evidence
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

    private fun evidence(
        stage: com.aistudio.netgate.service.policy.PolicyStage?,
        vararg exceptions: com.aistudio.netgate.service.policy.PolicyExceptionEvidence
    ) = com.aistudio.netgate.service.policy.PolicyDecisionEvidence(
        stage = stage,
        exceptions = exceptions.toList()
    )

    @Test
    fun `explicit stage maps to fixed precedence id`() {
        AdBlockDiagnosticsHub.recordEvent(
            dnsEvent(
                evidence = evidence(com.aistudio.netgate.service.policy.PolicyStage.AD_TRACKER)
            )
        )
        val event = DnsDiagnosticSourceAdapter().collect().first()
        assertEquals("POLICY_STAGE_AD_TRACKER", event.precedence)
        assertTrue(event.exceptions.isEmpty())
    }

    @Test
    fun `every explicit stage maps to a fixed unique precedence id`() {
        val ids = com.aistudio.netgate.service.policy.PolicyStage.entries.map {
            DiagnosticPolicyEvidenceMapper.precedenceId(it)
        }
        assertEquals(
            com.aistudio.netgate.service.policy.PolicyStage.entries.map { "POLICY_STAGE_${it.name}" },
            ids
        )
        assertEquals(ids.size, ids.toSet().size)
        assertNull(DiagnosticPolicyEvidenceMapper.precedenceId(null))
    }

    @Test
    fun `every exception entry survives with kind and domain and stable order`() {
        val policyEvidence = evidence(
            com.aistudio.netgate.service.policy.PolicyStage.ADULT_CONTENT,
            com.aistudio.netgate.service.policy.PolicyExceptionEvidence(
                com.aistudio.netgate.service.policy.PolicyExceptionKind.AD_FILTER_EXCEPTION,
                "safe.example.com"
            ),
            com.aistudio.netgate.service.policy.PolicyExceptionEvidence(
                com.aistudio.netgate.service.policy.PolicyExceptionKind.ADULT_CONTENT_EXCEPTION,
                "safe.example.com"
            )
        )
        AdBlockDiagnosticsHub.recordEvent(dnsEvent(evidence = policyEvidence))
        val first = DnsDiagnosticSourceAdapter().collect().single()
        val second = DnsDiagnosticSourceAdapter().collect().single()
        assertEquals(first, second)
        assertEquals("POLICY_STAGE_ADULT_CONTENT", first.precedence)
        assertEquals(
            listOf(
                DiagnosticExceptionEvidence(
                    com.aistudio.netgate.service.policy.PolicyExceptionKind.AD_FILTER_EXCEPTION,
                    "safe.example.com"
                ),
                DiagnosticExceptionEvidence(
                    com.aistudio.netgate.service.policy.PolicyExceptionKind.ADULT_CONTENT_EXCEPTION,
                    "safe.example.com"
                )
            ),
            first.exceptions
        )
        assertEquals(10L, first.id)
        assertEquals("example.com", first.domain)
    }

    @Test
    fun `null stage stays null and absent exceptions stay empty`() {
        AdBlockDiagnosticsHub.recordEvent(dnsEvent(evidence = evidence(null)))
        val event = DnsDiagnosticSourceAdapter().collect().single()
        assertNull(event.precedence)
        assertTrue(event.exceptions.isEmpty())

        AdBlockDiagnosticsHub.clear()
        AdBlockDiagnosticsHub.recordEvent(dnsEvent())
        val noEvidence = DnsDiagnosticSourceAdapter().collect().single()
        assertNull(noEvidence.precedence)
        assertTrue(noEvidence.exceptions.isEmpty())
    }

    @Test
    fun `legacy exception field remains unchanged`() {
        val legacy = DiagnosticEvidenceEvent(
            id = 1L,
            timestampMs = 1L,
            source = DiagnosticEvidenceSource.DNS,
            category = com.aistudio.netgate.data.model.DiagnosticEvidenceCategory.UNKNOWN_UNAVAILABLE,
            exception = "legacy-exception"
        )
        assertEquals("legacy-exception", legacy.exception)
        assertTrue(legacy.exceptions.isEmpty())
    }

    @Test
    fun `sni and https proxy evidence stays unavailable`() {
        val policyEvidence = evidence(
            com.aistudio.netgate.service.policy.PolicyStage.WEBSITE_RULE,
            com.aistudio.netgate.service.policy.PolicyExceptionEvidence(
                com.aistudio.netgate.service.policy.PolicyExceptionKind.WEBSITE_ALLOW_RULE,
                "example.com"
            )
        )
        AdBlockDiagnosticsHub.recordEvent(
            dnsEvent(origin = AdBlockDiagnosticOrigin.TLS_SNI, evidence = policyEvidence)
        )
        AdBlockDiagnosticsHub.recordEvent(
            dnsEvent(origin = AdBlockDiagnosticOrigin.HTTPS_PROXY, evidence = policyEvidence)
        )
        val sni = SniDiagnosticSourceAdapter().collect().single()
        assertNull(sni.precedence)
        assertTrue(sni.exceptions.isEmpty())
        val proxy = AdBlockDiagnosticSourceAdapter().collect().single()
        assertNull(proxy.precedence)
        assertTrue(proxy.exceptions.isEmpty())
    }

    @Test
    fun `adapter exception list stays ordered and isolated from source event mutation`() {
        val first = com.aistudio.netgate.service.policy.PolicyExceptionEvidence(
            com.aistudio.netgate.service.policy.PolicyExceptionKind.AD_FILTER_EXCEPTION,
            "safe.example.com"
        )
        val second = com.aistudio.netgate.service.policy.PolicyExceptionEvidence(
            com.aistudio.netgate.service.policy.PolicyExceptionKind.ADULT_CONTENT_EXCEPTION,
            "safe.example.com"
        )
        val callerExceptions = mutableListOf(first, second)
        val policyEvidence = com.aistudio.netgate.service.policy.PolicyDecisionEvidence(
            stage = com.aistudio.netgate.service.policy.PolicyStage.ADULT_CONTENT,
            exceptions = callerExceptions
        )
        AdBlockDiagnosticsHub.recordEvent(
            dnsEvent(decision = AdBlockDiagnosticDecision.ALLOWED, evidence = policyEvidence)
        )
        callerExceptions.clear()

        val expected = listOf(
            DiagnosticExceptionEvidence(
                com.aistudio.netgate.service.policy.PolicyExceptionKind.AD_FILTER_EXCEPTION,
                "safe.example.com"
            ),
            DiagnosticExceptionEvidence(
                com.aistudio.netgate.service.policy.PolicyExceptionKind.ADULT_CONTENT_EXCEPTION,
                "safe.example.com"
            )
        )
        val collected = DnsDiagnosticSourceAdapter().collect().single()
        assertEquals(expected, collected.exceptions)

        var sourceMutationRejected = false
        try {
            val sourceEvidence = AdBlockDiagnosticsHub.snapshot().single().evidence!!
            (sourceEvidence.exceptions as MutableList<com.aistudio.netgate.service.policy.PolicyExceptionEvidence>).clear()
        } catch (_: UnsupportedOperationException) {
            sourceMutationRejected = true
        }
        assertTrue(sourceMutationRejected)
        assertEquals(expected, collected.exceptions)

        (collected.exceptions as MutableList<DiagnosticExceptionEvidence>).clear()
        assertTrue(collected.exceptions.isEmpty())
        assertEquals(expected, DnsDiagnosticSourceAdapter().collect().single().exceptions)
    }

    @Test
    fun `blank matched exception domain maps to null in adapter output`() {
        val policyEvidence = com.aistudio.netgate.service.policy.PolicyDecisionEvidence(
            stage = com.aistudio.netgate.service.policy.PolicyStage.ADULT_CONTENT,
            exceptions = listOf(
                com.aistudio.netgate.service.policy.PolicyExceptionEvidence(
                    kind = com.aistudio.netgate.service.policy.PolicyExceptionKind.AD_FILTER_EXCEPTION,
                    matchedRuleDomain = "   "
                ),
                com.aistudio.netgate.service.policy.PolicyExceptionEvidence(
                    kind = com.aistudio.netgate.service.policy.PolicyExceptionKind.ADULT_CONTENT_EXCEPTION,
                    matchedRuleDomain = ""
                )
            )
        )
        AdBlockDiagnosticsHub.recordEvent(dnsEvent(evidence = policyEvidence))
        val collected = DnsDiagnosticSourceAdapter().collect().single()
        assertEquals(2, collected.exceptions.size)
        assertNull(collected.exceptions[0].matchedRuleDomain)
        assertNull(collected.exceptions[1].matchedRuleDomain)
    }

    @Test
    fun `source event evidence is not mutated by collection`() {
        val policyEvidence = evidence(
            com.aistudio.netgate.service.policy.PolicyStage.AD_TRACKER,
            com.aistudio.netgate.service.policy.PolicyExceptionEvidence(
                com.aistudio.netgate.service.policy.PolicyExceptionKind.CUSTOM_ALLOW_RULE,
                "allow.example.com"
            )
        )
        val original = dnsEvent(evidence = policyEvidence)
        AdBlockDiagnosticsHub.recordEvent(original)
        DnsDiagnosticSourceAdapter().collect()
        assertEquals(original, AdBlockDiagnosticsHub.snapshot().first())
    }
}
