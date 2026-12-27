package com.aistudio.netgate.diagnostics

import com.aistudio.netgate.data.model.AdBlockDiagnosticOrigin
import com.aistudio.netgate.data.model.AdBlockProvenance
import com.aistudio.netgate.data.model.AdBlockReason
import com.aistudio.netgate.data.model.DnsQueryStatus
import com.aistudio.netgate.data.model.EnforcementOutcome
import com.aistudio.netgate.service.AdBlockDiagnosticsHub
import com.aistudio.netgate.service.AppAttribution
import com.aistudio.netgate.service.NetGateVpnService
import com.aistudio.netgate.service.dns.CnameObservation
import com.aistudio.netgate.service.policy.PolicyDecisionEvidence
import com.aistudio.netgate.service.policy.PolicyExceptionEvidence
import com.aistudio.netgate.service.policy.PolicyExceptionKind
import com.aistudio.netgate.service.policy.PolicyStage
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DnsPolicyEvidencePropagationTest {

    @After
    fun tearDown() {
        AdBlockDiagnosticsHub.clear()
    }

    @Test
    fun `dns logging propagates policy evidence and keeps legacy signature`() {
        AdBlockDiagnosticsHub.clear()
        val service = Robolectric.buildService(NetGateVpnService::class.java).create().get()
        val legacyMethod = NetGateVpnService::class.java.getDeclaredMethod(
            "recordDnsLog",
            String::class.java,
            DnsQueryStatus::class.java,
            String::class.java,
            String::class.java,
            String::class.java,
            String::class.java,
            String::class.java,
            AdBlockReason::class.java,
            Long::class.javaPrimitiveType,
            AdBlockProvenance::class.java,
            AdBlockDiagnosticOrigin::class.java,
            CnameObservation::class.java,
            AppAttribution::class.java,
            EnforcementOutcome::class.java
        )
        assertNotNull(legacyMethod)

        val evidence = PolicyDecisionEvidence(
            stage = PolicyStage.ADULT_CONTENT,
            exceptions = listOf(
                PolicyExceptionEvidence(PolicyExceptionKind.AD_FILTER_EXCEPTION, "safe.example.com"),
                PolicyExceptionEvidence(PolicyExceptionKind.ADULT_CONTENT_EXCEPTION, "safe.example.com")
            )
        )
        val method = NetGateVpnService::class.java.getDeclaredMethod(
            "recordDnsLog",
            String::class.java,
            DnsQueryStatus::class.java,
            String::class.java,
            String::class.java,
            String::class.java,
            String::class.java,
            String::class.java,
            AdBlockReason::class.java,
            Long::class.javaPrimitiveType,
            AdBlockProvenance::class.java,
            AdBlockDiagnosticOrigin::class.java,
            CnameObservation::class.java,
            AppAttribution::class.java,
            EnforcementOutcome::class.java,
            PolicyDecisionEvidence::class.java
        )
        method.isAccessible = true
        method.invoke(
            service,
            "safe.example.com",
            DnsQueryStatus.ALLOWED,
            "allowed",
            "",
            "",
            "",
            "Test",
            AdBlockReason.NONE,
            0L,
            AdBlockProvenance.UNKNOWN,
            AdBlockDiagnosticOrigin.DNS,
            CnameObservation.unavailable(""),
            null,
            EnforcementOutcome.NOT_APPLICABLE,
            evidence
        )

        val stored = AdBlockDiagnosticsHub.snapshot().last()
        assertEquals(evidence, stored.evidence)

        val event = DnsDiagnosticSourceAdapter().collect().single()
        assertEquals("POLICY_STAGE_ADULT_CONTENT", event.precedence)
        assertEquals(
            listOf(
                DiagnosticExceptionEvidence(PolicyExceptionKind.AD_FILTER_EXCEPTION, "safe.example.com"),
                DiagnosticExceptionEvidence(PolicyExceptionKind.ADULT_CONTENT_EXCEPTION, "safe.example.com")
            ),
            event.exceptions
        )
    }
}
