package com.aistudio.netgate

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.aistudio.netgate.data.model.AdBlockDiagnosticDecision
import com.aistudio.netgate.data.model.AdBlockDiagnosticOrigin
import com.aistudio.netgate.data.model.AdBlockProvenance
import com.aistudio.netgate.data.model.AdBlockReason
import com.aistudio.netgate.data.model.DnsQueryLogEntry
import com.aistudio.netgate.data.model.DnsQueryStatus
import com.aistudio.netgate.data.model.EnforcementOutcome
import com.aistudio.netgate.service.AdBlockDiagnosticsHub
import com.aistudio.netgate.service.NetGateVpnService
import com.aistudio.netgate.service.dns.CnameObservation
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AdBlockDiagnosticsIntegrationTest {

    @After
    fun tearDown() {
        AdBlockDiagnosticsHub.clear()
    }

    @Test
    fun `recordDnsLog emits one diagnostic event without retaining the full url`() {
        val controller = Robolectric.buildService(NetGateVpnService::class.java).create()
        try {
            val service = controller.get()
            val domain = "diagnostic-log.example.test"
            val fullUrl = "https://diagnostic-log.example.test/path?secret=1"
            val provenance = AdBlockProvenance(
                source = com.aistudio.netgate.data.model.AdRuleSource.FILTER_LIST,
                sourceListId = "adaway_hosts",
                sourceListTitle = "AdAway Mobile Ads",
                matchedRuleDomain = domain
            )

            val record = NetGateVpnService::class.java.getDeclaredMethod(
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
                com.aistudio.netgate.service.AppAttribution::class.java,
                EnforcementOutcome::class.java
            )
            record.isAccessible = true
            record.invoke(
                service,
                domain,
                DnsQueryStatus.BLOCKED_AD,
                "Ad & Tracker Filter",
                fullUrl,
                "Example",
                "com.example.app",
                "AdAway Mobile Ads",
                AdBlockReason.ADS,
                5L,
                provenance,
                AdBlockDiagnosticOrigin.DNS,
                CnameObservation.unavailable(""),
                null,
                EnforcementOutcome.WRITE_ACCEPTED
            )

            val diagnostics = AdBlockDiagnosticsHub.snapshot()
            val event = diagnostics.first { it.domain == domain }
            assertEquals(AdBlockDiagnosticDecision.BLOCKED, event.decision)
            assertEquals(AdBlockDiagnosticOrigin.DNS, event.origin)
            assertEquals(provenance, event.provenance)
            assertFalse(event.toString().contains(fullUrl))
            assertFalse(diagnostics.any { it.decision == AdBlockDiagnosticDecision.ALLOWED })
        } finally {
            controller.destroy()
        }
    }

    @Test
    fun `clearRecentDnsLogs clears diagnostic history`() {
        AdBlockDiagnosticsHub.recordEvent(
            com.aistudio.netgate.data.model.AdBlockDiagnosticEvent(
                id = 1L,
                timestampMs = System.currentTimeMillis(),
                origin = AdBlockDiagnosticOrigin.DNS,
                domain = "clear-test.example",
                decision = AdBlockDiagnosticDecision.BLOCKED
            )
        )
        NetGateVpnService.clearRecentDnsLogs()
        assertTrue(AdBlockDiagnosticsHub.snapshot().isEmpty())
    }

    @Test
    fun `service destruction clears diagnostic history`() {
        AdBlockDiagnosticsHub.recordEvent(
            com.aistudio.netgate.data.model.AdBlockDiagnosticEvent(
                id = 1L,
                timestampMs = System.currentTimeMillis(),
                origin = AdBlockDiagnosticOrigin.DNS,
                domain = "destroy-test.example",
                decision = AdBlockDiagnosticDecision.BLOCKED
            )
        )
        val controller = Robolectric.buildService(NetGateVpnService::class.java).create()
        controller.destroy()
        assertTrue(AdBlockDiagnosticsHub.snapshot().isEmpty())
    }
}
