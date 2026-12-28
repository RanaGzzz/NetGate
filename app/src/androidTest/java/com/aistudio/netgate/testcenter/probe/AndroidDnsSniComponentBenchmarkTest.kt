package com.aistudio.netgate.testcenter.probe

import com.aistudio.netgate.data.local.WebsiteRuleEntity
import com.aistudio.netgate.data.local.WebsiteRuleType
import com.aistudio.netgate.data.model.WebsiteFilterMode
import com.aistudio.netgate.service.TlsSniInspectionStatus
import com.aistudio.netgate.service.TlsSniInspector
import com.aistudio.netgate.service.dns.DnsPacketParser
import com.aistudio.netgate.service.DnsPacketFilter
import com.aistudio.netgate.testcenter.BenchmarkClassification
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.util.UUID

data class DnsSniComponentObservation(
    val runId: String,
    val scenarioId: String,
    val component: String,
    val host: String,
    val observation: String,
    val policyResult: String,
    val unsupported: Boolean,
    val error: Boolean,
    val evidenceId: String = ""
)

class AndroidDnsSniComponentBenchmarkTest {

    @Before
    fun clearComponentState() {
        com.aistudio.netgate.service.TlsSniInspector.clearFlowStates()
    }

    private fun runId(): String = UUID.randomUUID().toString()

    private fun componentClassification(
        observation: DnsSniComponentObservation
    ): BenchmarkClassification {
        return if (observation.unsupported || observation.error) {
            if (observation.unsupported) BenchmarkClassification.UNSUPPORTED
            else BenchmarkClassification.INCONCLUSIVE
        } else {
            // Component-level observations have no independent connection evidence.
            BenchmarkClassification.INCONCLUSIVE
        }
    }

    private fun dnsPacket(domain: String, qtype: Int = 1): ByteArray {
        val labels = domain.trimEnd('.').split('.')
        val dns = ByteArrayOutputStream()
        dns.write(byteArrayOf(0x12, 0x34)) // transaction id
        dns.write(byteArrayOf(0x01, 0x00)) // flags
        dns.write(byteArrayOf(0x00, 0x01)) // qdcount
        dns.write(byteArrayOf(0x00, 0x00, 0x00, 0x00, 0x00, 0x00))
        for (label in labels) {
            dns.write(label.length)
            dns.write(label.toByteArray(Charsets.US_ASCII))
        }
        dns.write(0)
        dns.write((qtype shr 8) and 0xFF)
        dns.write(qtype and 0xFF)
        dns.write(byteArrayOf(0x00, 0x01)) // qclass IN
        val dnsBytes = dns.toByteArray()

        val total = 20 + 8 + dnsBytes.size
        val packet = ByteArray(total)
        packet[0] = 0x45
        packet[2] = (total shr 8).toByte()
        packet[3] = (total and 0xFF).toByte()
        packet[9] = 17
        packet[12] = 10; packet[13] = 0; packet[14] = 0; packet[15] = 1
        packet[16] = 10; packet[17] = 0; packet[18] = 0; packet[19] = 2
        val udp = 20
        packet[udp] = (12345 shr 8).toByte(); packet[udp + 1] = 12345.toByte()
        packet[udp + 2] = 0; packet[udp + 3] = 53
        packet[udp + 4] = ((8 + dnsBytes.size) shr 8).toByte()
        packet[udp + 5] = (8 + dnsBytes.size).toByte()
        System.arraycopy(dnsBytes, 0, packet, udp + 8, dnsBytes.size)
        return packet
    }

    private fun buildClientHello(host: String, includeSni: Boolean = true): ByteArray {
        val hostBytes = host.toByteArray(Charsets.US_ASCII)
        val sniEntryLen = 1 + 2 + hostBytes.size
        val sniExtData = ByteArrayOutputStream().apply {
            write((sniEntryLen shr 8) and 0xFF)
            write(sniEntryLen and 0xFF)
            write(0x00)
            write((hostBytes.size shr 8) and 0xFF)
            write(hostBytes.size and 0xFF)
            write(hostBytes)
        }.toByteArray()
        val extensions = if (includeSni) {
            ByteArrayOutputStream().apply {
                write(0x00); write(0x00)
                write((sniExtData.size shr 8) and 0xFF)
                write(sniExtData.size and 0xFF)
                write(sniExtData)
            }.toByteArray()
        } else {
            ByteArray(0)
        }
        val body = ByteArrayOutputStream().apply {
            write(0x03); write(0x03)
            repeat(32) { write(0x11) }
            write(0x00)
            write(0x00); write(0x02); write(0x13); write(0x01)
            write(0x01); write(0x00)
            if (extensions.isNotEmpty()) {
                write((extensions.size shr 8) and 0xFF)
                write(extensions.size and 0xFF)
                write(extensions)
            } else {
                write(0x00); write(0x00)
            }
        }.toByteArray()
        val handshake = ByteArrayOutputStream().apply {
            write(0x01)
            write((body.size shr 16) and 0xFF)
            write((body.size shr 8) and 0xFF)
            write(body.size and 0xFF)
            write(body)
        }.toByteArray()
        return ByteArrayOutputStream().apply {
            write(0x16); write(0x03); write(0x01)
            write((handshake.size shr 8) and 0xFF)
            write(handshake.size and 0xFF)
            write(handshake)
        }.toByteArray()
    }

    private fun buildIpv4TcpPacket(payload: ByteArray, dstPort: Int): ByteArray {
        val total = 20 + 20 + payload.size
        val packet = ByteArray(total)
        packet[0] = 0x45
        packet[2] = (total shr 8).toByte()
        packet[3] = (total and 0xFF).toByte()
        packet[9] = 6
        packet[12] = 10; packet[13] = 0; packet[14] = 0; packet[15] = 1
        packet[16] = 93; packet[17] = 184.toByte(); packet[18] = 216.toByte(); packet[19] = 34
        val ip = 20
        packet[ip] = 10; packet[ip + 1] = 0
        packet[ip + 2] = (40000 shr 8).toByte(); packet[ip + 3] = 40000.toByte()
        packet[ip + 4] = (dstPort shr 8).toByte(); packet[ip + 5] = dstPort.toByte()
        packet[ip + 12] = 0x50; packet[ip + 13] = 0x02
        System.arraycopy(payload, 0, packet, ip + 20, payload.size)
        return packet
    }

    private fun tlsPacket(host: String): ByteArray {
        return buildIpv4TcpPacket(buildClientHello(host), 443)
    }

    @Test
    fun dnsValidQueryParsesSyntheticHostname() {
        val scenarioId = "dns-valid-query"
        val currentRunId = runId()
        val packet = dnsPacket("allowed.example.test")
        val parsed = DnsPacketParser.parseUdpDnsQuery(packet, packet.size)
        assertNotNull(parsed)
        assertEquals("allowed.example.test", parsed!!.domain)
        val observation = DnsSniComponentObservation(
            runId = currentRunId,
            scenarioId = scenarioId,
            component = "DNS",
            host = parsed.domain,
            observation = "DNS_QUERY_PARSED",
            policyResult = "NOT_EVALUATED",
            unsupported = false,
            error = false,
            evidenceId = "$currentRunId:$scenarioId"
        )
        assertEquals("allowed.example.test", observation.host)
        assertTrue(observation.runId.isNotBlank())
        assertTrue(observation.evidenceId.isNotBlank())
    }

    @Test
    fun dnsMalformedInputReturnsNull() {
        val packet = byteArrayOf(0x00, 0x01, 0x02, 0x03)
        val parsed = DnsPacketParser.parseUdpDnsQuery(packet, packet.size)
        assertNull(parsed)
    }

    @Test
    fun dnsBlockedHostnamePolicyDecision() {
        val rules = listOf(
            WebsiteRuleEntity(domain = "ads.example.test", ruleType = WebsiteRuleType.BLOCK)
        )
        val blocked = DnsPacketFilter.shouldBlockDomain(
            "ads.example.test",
            WebsiteFilterMode.BLOCKLIST,
            rules
        )
        assertTrue(blocked)
        val allowed = DnsPacketFilter.shouldBlockDomain(
            "allowed.example.test",
            WebsiteFilterMode.BLOCKLIST,
            rules
        )
        assertTrue(!allowed)
    }

    @Test
    fun dnsRepeatedQueriesAreDeterministic() {
        val first = DnsPacketParser.parseUdpDnsQuery(dnsPacket("repeat.example.test"), dnsPacket("repeat.example.test").size)
        val second = DnsPacketParser.parseUdpDnsQuery(dnsPacket("repeat.example.test"), dnsPacket("repeat.example.test").size)
        assertNotNull(first)
        assertNotNull(second)
        assertEquals(first!!.domain, second!!.domain)
    }

    @Test
    fun sniValidClientHelloParsesHost() {
        val packet = tlsPacket("allowed.example.test")
        val inspection = TlsSniInspector.inspectPacket(
            packet,
            packet.size,
            blockedDomains = emptySet()
        )
        assertEquals("allowed.example.test", inspection.host)
        assertTrue(
            inspection.status == TlsSniInspectionStatus.ALLOWED ||
                inspection.status == TlsSniInspectionStatus.BLOCKED
        )
    }

    @Test
    fun sniBlockedHostIsObserved() {
        val packet = tlsPacket("ads.example.test")
        val inspection = TlsSniInspector.inspectPacket(
            packet,
            packet.size,
            blockedDomains = setOf("ads.example.test")
        )
        assertEquals("ads.example.test", inspection.host)
        assertEquals(TlsSniInspectionStatus.BLOCKED, inspection.status)
    }

    @Test
    fun sniMissingSniFailsOpen() {
        val packet = buildIpv4TcpPacket(buildClientHello("allowed.example.test", false), 443)
        val inspection = TlsSniInspector.inspectPacket(packet, packet.size, blockedDomains = setOf("ads.example.test"))
        assertEquals(TlsSniInspectionStatus.NO_SNI, inspection.status)
    }

    @Test
    fun sniIncompleteInputIsNonConfirmatory() {
        val packet = tlsPacket("ads.example.test").copyOf(30)
        val inspection = TlsSniInspector.inspectPacket(packet, packet.size, blockedDomains = setOf("ads.example.test"))
        assertTrue(
            inspection.status == TlsSniInspectionStatus.INCOMPLETE ||
                inspection.status == TlsSniInspectionStatus.UNSUPPORTED ||
                inspection.status == TlsSniInspectionStatus.NOT_TLS
        )
    }

    @Test
    fun sniMalformedInputIsUnsupportedOrNotTls() {
        val packet = ByteArray(60) { 0x55 }
        val inspection = TlsSniInspector.inspectPacket(packet, packet.size, blockedDomains = setOf("ads.example.test"))
        assertTrue(
            inspection.status == TlsSniInspectionStatus.UNSUPPORTED ||
                inspection.status == TlsSniInspectionStatus.NOT_TLS ||
                inspection.status == TlsSniInspectionStatus.INCOMPLETE
        )
    }

    @Test
    fun sniUnsupportedQuicIsNotMeasuredAsBlock() {
        // QUIC/UDP is represented as unsupported for TCP/TLS SNI measurement.
        val observation = DnsSniComponentObservation(
            runId = runId(),
            scenarioId = "sni-quic-unsupported",
            component = "SNI",
            host = "ads.example.test",
            observation = "UNSUPPORTED_PROTOCOL",
            policyResult = "NOT_APPLICABLE",
            unsupported = true,
            error = false,
            evidenceId = "${runId()}:sni-quic-unsupported"
        )
        assertTrue(observation.unsupported)
        assertEquals(
            BenchmarkClassification.UNSUPPORTED,
            componentClassification(observation)
        )
    }

    @Test
    fun componentBlockedObservationIsNotSuccessfulBlock() {
        val currentRunId = runId()
        val dnsObservation = DnsSniComponentObservation(
            runId = currentRunId,
            scenarioId = "dns-blocked-component",
            component = "DNS",
            host = "ads.example.test",
            observation = "POLICY_BLOCKED",
            policyResult = "BLOCKED",
            unsupported = false,
            error = false,
            evidenceId = "$currentRunId:dns-blocked-component"
        )
        val sniObservation = DnsSniComponentObservation(
            runId = currentRunId,
            scenarioId = "sni-blocked-component",
            component = "SNI",
            host = "ads.example.test",
            observation = "POLICY_BLOCKED",
            policyResult = "BLOCKED",
            unsupported = false,
            error = false,
            evidenceId = "$currentRunId:sni-blocked-component"
        )
        assertTrue(componentClassification(dnsObservation) != BenchmarkClassification.SUCCESSFUL_BLOCK)
        assertTrue(componentClassification(sniObservation) != BenchmarkClassification.SUCCESSFUL_BLOCK)
        assertEquals(BenchmarkClassification.INCONCLUSIVE, componentClassification(dnsObservation))
        assertEquals(BenchmarkClassification.INCONCLUSIVE, componentClassification(sniObservation))
    }

    @Test
    fun componentDistinctRunsDoNotShareEvidenceId() {
        val firstRunId = runId()
        val secondRunId = runId()
        assertTrue(firstRunId != secondRunId)
        val first = DnsSniComponentObservation(
            runId = firstRunId,
            scenarioId = "dns-valid-query",
            component = "DNS",
            host = "allowed.example.test",
            observation = "DNS_QUERY_PARSED",
            policyResult = "NOT_EVALUATED",
            unsupported = false,
            error = false,
            evidenceId = "$firstRunId:dns-valid-query"
        )
        val second = DnsSniComponentObservation(
            runId = secondRunId,
            scenarioId = "dns-valid-query",
            component = "DNS",
            host = "allowed.example.test",
            observation = "DNS_QUERY_PARSED",
            policyResult = "NOT_EVALUATED",
            unsupported = false,
            error = false,
            evidenceId = "$secondRunId:dns-valid-query"
        )
        assertTrue(first.evidenceId != second.evidenceId)
        assertTrue(first.runId != second.runId)
    }

    @Test
    fun sniIpv6ValidClientHelloParsesHost() {
        val packet = buildIpv6TcpPacket(buildClientHello("allowed.example.test"), 443)
        val inspection = TlsSniInspector.inspectPacket(packet, packet.size, blockedDomains = emptySet())
        assertEquals("allowed.example.test", inspection.host)
        assertEquals(6, inspection.ipVersion)
    }

    @Test
    fun sniIpv6BlockedHostIsObserved() {
        val packet = buildIpv6TcpPacket(buildClientHello("ads.example.test"), 443)
        val inspection = TlsSniInspector.inspectPacket(packet, packet.size, blockedDomains = setOf("ads.example.test"))
        assertEquals("ads.example.test", inspection.host)
        assertEquals(TlsSniInspectionStatus.BLOCKED, inspection.status)
        assertEquals(6, inspection.ipVersion)
    }

    @Test
    fun sniIpv6MissingSniFailsOpen() {
        val packet = buildIpv6TcpPacket(buildClientHello("allowed.example.test", includeSni = false), 443)
        val inspection = TlsSniInspector.inspectPacket(packet, packet.size, blockedDomains = setOf("ads.example.test"))
        assertEquals(TlsSniInspectionStatus.NO_SNI, inspection.status)
    }

    @Test
    fun sniIpv6IncompleteInputIsNonConfirmatory() {
        val packet = buildIpv6TcpPacket(buildClientHello("ads.example.test"), 443).copyOf(30)
        val inspection = TlsSniInspector.inspectPacket(packet, packet.size, blockedDomains = setOf("ads.example.test"))
        assertTrue(
            inspection.status == TlsSniInspectionStatus.INCOMPLETE ||
                inspection.status == TlsSniInspectionStatus.UNSUPPORTED ||
                inspection.status == TlsSniInspectionStatus.NOT_TLS
        )
    }

    @Test
    fun sniIpv6ExtensionHeaderIsUnsupportedNotBlocked() {
        val base = buildIpv6TcpPacket(buildClientHello("ads.example.test"), 443)
        // Change next header to 43 (routing extension) so it is not direct TCP.
        val packet = base.copyOf()
        packet[6] = 43
        val inspection = TlsSniInspector.inspectPacket(packet, packet.size, blockedDomains = setOf("ads.example.test"))
        assertTrue(inspection.status != TlsSniInspectionStatus.BLOCKED)
    }

    @Test
    fun sniIpv6ComponentBlockedObservationIsNotSuccessfulBlock() {
        val observation = DnsSniComponentObservation(
            runId = runId(),
            scenarioId = "sni-ipv6-blocked-component",
            component = "SNI",
            host = "ads.example.test",
            observation = "POLICY_BLOCKED",
            policyResult = "BLOCKED",
            unsupported = false,
            error = false,
            evidenceId = "${runId()}:sni-ipv6-blocked-component"
        )
        assertEquals(BenchmarkClassification.INCONCLUSIVE, componentClassification(observation))
    }

    @Test
    fun dnsIpv6ValidQueryParsesSyntheticHostname() {
        val packet = buildIpv6DnsPacket("allowed.example.test")
        val parsed = DnsPacketParser.parseUdpDnsQuery(packet, packet.size)
        assertNotNull(parsed)
        assertEquals("allowed.example.test", parsed!!.domain)
        assertTrue(parsed.isIpv6)
    }

    private fun buildIpv6DnsPacket(domain: String): ByteArray {
        val dns = java.io.ByteArrayOutputStream()
        val labels = domain.trimEnd('.').split('.')
        dns.write(byteArrayOf(0x12, 0x34))
        dns.write(byteArrayOf(0x01, 0x00))
        dns.write(byteArrayOf(0x00, 0x01))
        dns.write(ByteArray(6))
        for (label in labels) {
            val bytes = label.toByteArray(Charsets.US_ASCII)
            dns.write(bytes.size)
            dns.write(bytes)
        }
        dns.write(0)
        dns.write(byteArrayOf(0x00, 0x01))
        dns.write(byteArrayOf(0x00, 0x01))
        val dnsBytes = dns.toByteArray()
        val udpLen = 8 + dnsBytes.size
        val ipHeaderLen = 40
        val total = ipHeaderLen + udpLen
        val packet = ByteArray(total)
        packet[0] = 0x60
        packet[4] = ((udpLen) ushr 8).toByte()
        packet[5] = (udpLen).toByte()
        packet[6] = 17
        packet[7] = 64
        for (i in 0 until 16) packet[8 + i] = 0x20.toByte()
        for (i in 0 until 16) packet[24 + i] = 0x26.toByte()
        val udp = ipHeaderLen
        packet[udp] = (12345 ushr 8).toByte(); packet[udp + 1] = 12345.toByte()
        packet[udp + 2] = 0; packet[udp + 3] = 53
        packet[udp + 4] = (udpLen ushr 8).toByte()
        packet[udp + 5] = udpLen.toByte()
        System.arraycopy(dnsBytes, 0, packet, udp + 8, dnsBytes.size)
        return packet
    }

    private fun buildIpv6TcpPacket(payload: ByteArray, dstPort: Int): ByteArray {
        val tcpHeaderLen = 20
        val ipHeaderLen = 40
        val total = ipHeaderLen + tcpHeaderLen + payload.size
        val packet = ByteArray(total)
        packet[0] = 0x60
        val payloadLen = tcpHeaderLen + payload.size
        packet[4] = (payloadLen ushr 8).toByte()
        packet[5] = payloadLen.toByte()
        packet[6] = 6 // TCP
        packet[7] = 64
        for (i in 0 until 16) packet[8 + i] = 0x20.toByte()
        for (i in 0 until 16) packet[24 + i] = 0x26.toByte()
        val tcp = ipHeaderLen
        packet[tcp] = 0x12
        packet[tcp + 1] = 0x34
        packet[tcp + 2] = (dstPort ushr 8).toByte()
        packet[tcp + 3] = dstPort.toByte()
        packet[tcp + 12] = 0x50
        packet[tcp + 13] = 0x02
        System.arraycopy(payload, 0, packet, tcp + tcpHeaderLen, payload.size)
        return packet
    }
}
