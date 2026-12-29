package com.aistudio.netgate.service

import com.aistudio.netgate.data.model.AdBlockDiagnosticOrigin
import com.aistudio.netgate.data.model.AdBlockProvenance
import com.aistudio.netgate.data.model.AdBlockReason
import com.aistudio.netgate.data.model.DnsQueryStatus
import com.aistudio.netgate.data.model.EnforcementOutcome
import com.aistudio.netgate.service.dns.CnameObservation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AppAttributionDiagnosticIntegrationTest {

    @Test
    fun `DNS diagnostic preserves exact attribution`() {
        AdBlockDiagnosticsHub.clear()
        val service = Robolectric.buildService(NetGateVpnService::class.java).create().get()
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
            EnforcementOutcome::class.java
        )
        method.isAccessible = true
        val attribution = AppAttributionResolver.resolve(10101, arrayOf("com.example.exact"))
        method.invoke(
            service,
            "example.com",
            DnsQueryStatus.ALLOWED,
            "allowed",
            "",
            "Exact",
            "com.example.exact",
            "Test",
            AdBlockReason.NONE,
            0L,
            AdBlockProvenance.UNKNOWN,
            AdBlockDiagnosticOrigin.DNS,
            CnameObservation.unavailable(""),
            attribution,
            EnforcementOutcome.NOT_APPLICABLE
        )
        val event = AdBlockDiagnosticsHub.snapshot().last()
        assertEquals(AppAttributionType.EXACT, event.appAttribution?.type)
        assertEquals(10101, event.appAttribution?.uid)
        assertEquals(listOf("com.example.exact"), event.appAttribution?.packages)
        assertEquals("com.example.exact", event.appPackage)
    }

    @Test
    fun `DNS diagnostic preserves shared uid attribution`() {
        AdBlockDiagnosticsHub.clear()
        val service = Robolectric.buildService(NetGateVpnService::class.java).create().get()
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
            EnforcementOutcome::class.java
        )
        method.isAccessible = true
        val packages = listOf("com.example.one", "com.example.two")
        val attribution = AppAttribution(
            uid = 10102,
            type = AppAttributionType.SHARED_UID,
            packages = packages,
            resolved = true
        )
        method.invoke(
            service,
            "shared.example",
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
            attribution,
            EnforcementOutcome.NOT_APPLICABLE
        )
        val event = AdBlockDiagnosticsHub.snapshot().last()
        assertEquals(AppAttributionType.SHARED_UID, event.appAttribution?.type)
        assertEquals(packages, event.appAttribution?.packages)
        assertNull(event.appAttribution?.primaryPackage)
        assertNull(event.appPackage.takeIf { it.isNotEmpty() })
    }

    @Test
    fun `TLS intercepted diagnostic preserves attribution`() {
        AdBlockDiagnosticsHub.clear()
        val service = Robolectric.buildService(NetGateVpnService::class.java).create().get()
        val method = NetGateVpnService::class.java.getDeclaredMethod(
            "emitInterceptedRecord",
            com.aistudio.netgate.service.ParsedIpPacket::class.java,
            String::class.java,
            String::class.java,
            AppAttribution::class.java
        )
        method.isAccessible = true
        val attribution = AppAttributionResolver.resolve(0, null, null).copy(
            uid = 0,
            type = AppAttributionType.SYSTEM,
            packages = listOf("android"),
            resolved = true
        )
        val parsed = com.aistudio.netgate.service.ParsedIpPacket(
            version = 4,
            protocol = 6,
            protocolName = "TCP",
            srcIp = byteArrayOf(127, 0, 0, 1),
            dstIp = byteArrayOf(127, 0, 0, 2),
            srcIpText = "127.0.0.1",
            dstIpText = "127.0.0.2",
            srcPort = 1234,
            dstPort = 443,
            isTcpSyn = false,
            totalLength = 100
        )
        method.invoke(service, parsed, "", "tls.example", attribution)
        val event = AdBlockDiagnosticsHub.snapshot().last()
        assertEquals(AppAttributionType.SYSTEM, event.appAttribution?.type)
        assertEquals(listOf("android"), event.appAttribution?.packages)
    }

    /**
     * The full VPN read loop is not practical to drive in these unit tests. These tests exercise the
     * production diagnostic emission boundary (`recordDnsLog` and `emitInterceptedRecord`) instead.
     */
    @Test
    fun `DNS diagnostic preserves unresolved attribution`() {
        AdBlockDiagnosticsHub.clear()
        val service = Robolectric.buildService(NetGateVpnService::class.java).create().get()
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
            EnforcementOutcome::class.java
        )
        method.isAccessible = true
        val attribution = AppAttribution(
            uid = 0,
            type = AppAttributionType.UNRESOLVED,
            packages = emptyList(),
            labels = emptyMap(),
            resolved = false
        )
        method.invoke(
            service,
            "unresolved.example",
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
            attribution,
            EnforcementOutcome.NOT_APPLICABLE
        )
        val event = AdBlockDiagnosticsHub.snapshot().last()
        assertEquals(AppAttributionType.UNRESOLVED, event.appAttribution?.type)
        assertEquals(0, event.appAttribution?.uid)
        assertEquals(emptyList<String>(), event.appAttribution?.packages)
        assertEquals(emptyMap<String, String>(), event.appAttribution?.labels)
    }

    @Test
    fun `DNS diagnostic preserves unknown attribution`() {
        AdBlockDiagnosticsHub.clear()
        val service = Robolectric.buildService(NetGateVpnService::class.java).create().get()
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
            EnforcementOutcome::class.java
        )
        method.isAccessible = true
        val attribution = AppAttribution(
            uid = 10103,
            type = AppAttributionType.UNKNOWN,
            packages = emptyList(),
            labels = emptyMap(),
            resolved = false
        )
        method.invoke(
            service,
            "unknown.example",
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
            attribution,
            EnforcementOutcome.NOT_APPLICABLE
        )
        val event = AdBlockDiagnosticsHub.snapshot().last()
        assertEquals(AppAttributionType.UNKNOWN, event.appAttribution?.type)
        assertEquals(10103, event.appAttribution?.uid)
        assertEquals(emptyList<String>(), event.appAttribution?.packages)
        assertEquals(emptyMap<String, String>(), event.appAttribution?.labels)
    }

    @Test
    fun `TLS intercepted diagnostic preserves unresolved attribution`() {
        AdBlockDiagnosticsHub.clear()
        val service = Robolectric.buildService(NetGateVpnService::class.java).create().get()
        val method = NetGateVpnService::class.java.getDeclaredMethod(
            "emitInterceptedRecord",
            com.aistudio.netgate.service.ParsedIpPacket::class.java,
            String::class.java,
            String::class.java,
            AppAttribution::class.java
        )
        method.isAccessible = true
        val attribution = AppAttribution(
            uid = 0,
            type = AppAttributionType.UNRESOLVED,
            packages = emptyList(),
            labels = emptyMap(),
            resolved = false
        )
        val parsed = com.aistudio.netgate.service.ParsedIpPacket(
            version = 4,
            protocol = 6,
            protocolName = "TCP",
            srcIp = byteArrayOf(127, 0, 0, 1),
            dstIp = byteArrayOf(127, 0, 0, 2),
            srcIpText = "127.0.0.1",
            dstIpText = "127.0.0.2",
            srcPort = 1234,
            dstPort = 443,
            isTcpSyn = false,
            totalLength = 100
        )
        method.invoke(service, parsed, "", "tls-unresolved.example", attribution)
        val event = AdBlockDiagnosticsHub.snapshot().last()
        assertEquals(AppAttributionType.UNRESOLVED, event.appAttribution?.type)
        assertEquals(0, event.appAttribution?.uid)
        assertEquals(emptyList<String>(), event.appAttribution?.labels?.keys?.toList() ?: emptyList<String>())
    }

    @Test
    fun `TLS intercepted diagnostic preserves unknown attribution`() {
        AdBlockDiagnosticsHub.clear()
        val service = Robolectric.buildService(NetGateVpnService::class.java).create().get()
        val method = NetGateVpnService::class.java.getDeclaredMethod(
            "emitInterceptedRecord",
            com.aistudio.netgate.service.ParsedIpPacket::class.java,
            String::class.java,
            String::class.java,
            AppAttribution::class.java
        )
        method.isAccessible = true
        val attribution = AppAttribution(
            uid = 10104,
            type = AppAttributionType.UNKNOWN,
            packages = emptyList(),
            labels = emptyMap(),
            resolved = false
        )
        val parsed = com.aistudio.netgate.service.ParsedIpPacket(
            version = 4,
            protocol = 6,
            protocolName = "TCP",
            srcIp = byteArrayOf(127, 0, 0, 1),
            dstIp = byteArrayOf(127, 0, 0, 2),
            srcIpText = "127.0.0.1",
            dstIpText = "127.0.0.2",
            srcPort = 1234,
            dstPort = 443,
            isTcpSyn = false,
            totalLength = 100
        )
        method.invoke(service, parsed, "", "tls-unknown.example", attribution)
        val event = AdBlockDiagnosticsHub.snapshot().last()
        assertEquals(AppAttributionType.UNKNOWN, event.appAttribution?.type)
        assertEquals(10104, event.appAttribution?.uid)
        assertEquals(emptyList<String>(), event.appAttribution?.packages)
        assertEquals(emptyMap<String, String>(), event.appAttribution?.labels)
    }

}
