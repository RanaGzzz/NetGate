package com.aistudio.netgate.testcenter

import com.aistudio.netgate.data.model.EnforcementOutcome
import com.aistudio.netgate.service.TlsSniInspectionStatus
import com.aistudio.netgate.service.TlsSniInspector
import com.aistudio.netgate.service.dns.DnsEngine
import com.aistudio.netgate.service.policy.NetworkPolicy
import com.aistudio.netgate.service.policy.NetworkPolicyEngine
import com.aistudio.netgate.service.policy.PolicyContext
import com.aistudio.netgate.data.model.WebsiteFilterMode
import com.aistudio.netgate.service.policy.PolicyDecision
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream

class DnsSniBenchmarkIntegrationTest {

    @Test
    fun `dns allowed hostname without destination is inconclusive`() {
        val domain = "allowed.example"
        val packet = buildDnsQueryPacket(domain)
        val query = DnsEngine().parseUdpQuery(packet, packet.size)
        assertTrue(query != null)
        val policy = NetworkPolicy()
        val decision = NetworkPolicyEngine.evaluate(domain, PolicyContext.forFirewall(protocol = "DNS"), policy)
        assertTrue(decision is PolicyDecision.Allow)

        val dnsServer = ControlledDnsBenchmarkServer()
        try {
            val runId = "dns-allowed-run"
            val requestId = "dns-allowed-request"
            val queryName = dnsServer.benchmarkQueryName(runId, requestId)
            assertTrue(dnsServer.query(dnsServer.boundPort, queryName))
            // The DNS fixture records a resolver query. It is not a destination
            // server receipt and it does not imply a completed destination request.
            assertEquals(1, dnsServer.queries(runId = runId, requestId = requestId).size)
            val external = BenchmarkExternalResult.UNDETERMINED

            val case = BenchmarkTestCase(
                testId = "dns-allowed",
                runId = runId,
                scenarioCategory = "dns",
                expectedPolicy = BenchmarkPolicyResult.ALLOWED,
                resourceKind = BenchmarkResourceKind.LEGITIMATE_CONTROL,
                protocol = "dns",
                inspectionCapability = BenchmarkInspectionCapability.DNS,
                observation = BenchmarkObservation.DETECTED,
                policy = BenchmarkPolicyResult.ALLOWED,
                enforcementOutcome = EnforcementOutcome.NOT_APPLICABLE,
                externalResult = external,
                evidence = BenchmarkEvidence(
                    hasUniqueRequestId = true,
                    hasClientEvidence = true
                )
            )
            assertEquals(BenchmarkClassification.INCONCLUSIVE, BenchmarkMeasurementModel.classify(case))
        } finally {
            dnsServer.stop()
        }
    }

    @Test
    fun `dns allowed hostname with destination request is expected allow`() {
        val domain = "allowed.example"
        val packet = buildDnsQueryPacket(domain)
        val query = DnsEngine().parseUdpQuery(packet, packet.size)
        assertTrue(query != null)
        val policy = NetworkPolicy()
        val decision = NetworkPolicyEngine.evaluate(domain, PolicyContext.forFirewall(protocol = "DNS"), policy)
        assertTrue(decision is PolicyDecision.Allow)

        val dnsServer = ControlledDnsBenchmarkServer()
        val httpServer = ControlledHttpBenchmarkServer()
        assertTrue(httpServer.start())
        try {
            httpServer.registerFixture("/allowed", ControlledHttpFixture("allowed-1", 200, "ok"))
            val runId = "dns-destination-run"
            val requestId = "dns-destination-request"
            val queryName = dnsServer.benchmarkQueryName(runId, requestId)
            assertTrue(dnsServer.query(dnsServer.boundPort, queryName))
            assertEquals(1, dnsServer.queries(runId = runId, requestId = requestId).size)

            val fetch = ControlledHttpClient.fetch("${httpServer.baseUrl()}/allowed", runId, requestId)
            assertTrue(fetch.succeeded)
            assertEquals(1, httpServer.requests(runId = runId, requestId = requestId).size)

            val case = BenchmarkTestCase(
                testId = "dns-destination",
                runId = runId,
                scenarioCategory = "dns",
                expectedPolicy = BenchmarkPolicyResult.ALLOWED,
                resourceKind = BenchmarkResourceKind.LEGITIMATE_CONTROL,
                protocol = "dns",
                inspectionCapability = BenchmarkInspectionCapability.DNS,
                observation = BenchmarkObservation.DETECTED,
                policy = BenchmarkPolicyResult.ALLOWED,
                enforcementOutcome = EnforcementOutcome.NOT_APPLICABLE,
                externalResult = BenchmarkExternalResult.REQUEST_COMPLETED,
                localDeliveryOutcome = BenchmarkExternalResult.REQUEST_COMPLETED,
                evidence = BenchmarkEvidence(
                    hasUniqueRequestId = true,
                    hasServerRecord = true,
                    hasBaselineSuccess = true,
                    hasClientEvidence = true,
                    correlationMatched = true
                )
            )
            assertEquals(BenchmarkClassification.EXPECTED_ALLOW, BenchmarkMeasurementModel.classify(case))
        } finally {
            httpServer.stop()
            dnsServer.stop()
        }
    }

    @Test
    fun `dns blocked hostname without independent prevention is inconclusive`() {
        val domain = "blocked.example"
        val packet = buildDnsQueryPacket(domain)
        val query = DnsEngine().parseUdpQuery(packet, packet.size)
        assertTrue(query != null)
        val policy = NetworkPolicy(websiteFilterMode = WebsiteFilterMode.BLOCKLIST, blockedDomains = setOf(domain))
        val decision = NetworkPolicyEngine.evaluate(domain, PolicyContext.forFirewall(protocol = "DNS"), policy)
        assertTrue(decision is PolicyDecision.Block)

        val dnsServer = ControlledDnsBenchmarkServer()
        try {
            val runId = "dns-blocked-run"
            val requestId = "dns-blocked-request"
            val queryName = dnsServer.benchmarkQueryName(runId, requestId)
            assertTrue(dnsServer.query(dnsServer.boundPort, queryName))
            // The DNS fixture records the resolver query, but that is not a
            // destination-server receipt and does not establish prevention.
            assertEquals(1, dnsServer.queries(runId = runId, requestId = requestId).size)

            // The DNS fixture only records the query. It does not establish that a
            // destination connection completed or was prevented.
            val external = BenchmarkExternalResult.UNDETERMINED

            val case = BenchmarkTestCase(
                testId = "dns-blocked",
                runId = runId,
                scenarioCategory = "dns",
                expectedPolicy = BenchmarkPolicyResult.BLOCKED,
                resourceKind = BenchmarkResourceKind.TEST_RESOURCE,
                protocol = "dns",
                inspectionCapability = BenchmarkInspectionCapability.DNS,
                observation = BenchmarkObservation.DETECTED,
                policy = BenchmarkPolicyResult.BLOCKED,
                enforcementOutcome = EnforcementOutcome.WRITE_ACCEPTED,
                externalResult = external,
                evidence = BenchmarkEvidence()
            )
            assertEquals(BenchmarkClassification.INCONCLUSIVE, BenchmarkMeasurementModel.classify(case))
        } finally {
            dnsServer.stop()
        }
    }

    @Test
    fun `dns malformed and unsupported scenarios are not successful blocks`() {
        val malformedPacket = byteArrayOf(1, 2, 3, 4)
        val parsed = DnsEngine().parseUdpQuery(malformedPacket, malformedPacket.size)
        assertEquals(null, parsed)

        val unsupportedCase = BenchmarkTestCase(
            testId = "dns-unsupported",
            runId = "dns-unsupported-run",
            scenarioCategory = "dns",
            expectedPolicy = BenchmarkPolicyResult.BLOCKED,
            resourceKind = BenchmarkResourceKind.TEST_RESOURCE,
            protocol = "dns",
            inspectionCapability = BenchmarkInspectionCapability.UNSUPPORTED,
            unsupportedReason = "malformed dns packet",
            observation = BenchmarkObservation.UNOBSERVABLE,
            policy = BenchmarkPolicyResult.NO_DECISION,
            externalResult = BenchmarkExternalResult.UNDETERMINED
        )
        assertEquals(BenchmarkClassification.UNSUPPORTED, BenchmarkMeasurementModel.classify(unsupportedCase))
    }

    @Test
    fun `sni allowed hostname is expected allow`() {
        val packet = buildIpv4TcpPacket(buildClientHello("example.com"), 443)
        val result = TlsSniInspector.inspectPacket(packet, packet.size)
        assertEquals(TlsSniInspectionStatus.ALLOWED, result.status)
        assertEquals("example.com", result.host)

        val httpServer = ControlledHttpsBenchmarkServer()
        assertTrue(httpServer.start())
        try {
            httpServer.registerFixture("/allowed", ControlledHttpFixture("allowed-1", 200, "ok"))
            val runId = "sni-allowed-run"
            val requestId = "sni-allowed-request"
            val fetch = ControlledHttpsClient.fetch("${httpServer.baseUrl()}/allowed", httpServer.sslContext(), runId, requestId)
            assertTrue(fetch.succeeded)

            val case = BenchmarkTestCase(
                testId = "sni-allowed",
                runId = runId,
                scenarioCategory = "sni",
                expectedPolicy = BenchmarkPolicyResult.ALLOWED,
                resourceKind = BenchmarkResourceKind.LEGITIMATE_CONTROL,
                protocol = "https",
                inspectionCapability = BenchmarkInspectionCapability.SNI,
                observation = BenchmarkObservation.DETECTED,
                policy = BenchmarkPolicyResult.ALLOWED,
                enforcementOutcome = EnforcementOutcome.NOT_APPLICABLE,
                externalResult = BenchmarkExternalResult.REQUEST_COMPLETED,
                evidence = BenchmarkEvidence(
                    hasUniqueRequestId = true,
                    hasServerRecord = true,
                    hasBaselineSuccess = true,
                    hasClientEvidence = true,
                    correlationMatched = true
                )
            )
            assertEquals(BenchmarkClassification.EXPECTED_ALLOW, BenchmarkMeasurementModel.classify(case))
        } finally {
            httpServer.stop()
        }
    }

    @Test
    fun `sni blocked hostname without independent prevention is missed block`() {
        val packet = buildIpv4TcpPacket(buildClientHello("ads.tracker.example"), 443)
        val result = TlsSniInspector.inspectPacket(packet, packet.size, blockedDomains = setOf("ads.tracker.example"))
        assertEquals(TlsSniInspectionStatus.BLOCKED, result.status)

        val httpServer = ControlledHttpsBenchmarkServer()
        assertTrue(httpServer.start())
        try {
            httpServer.registerFixture("/blocked", ControlledHttpFixture("blocked-1", 200, "ok"))
            val runId = "sni-blocked-run"
            val requestId = "sni-blocked-request"
            val fetch = ControlledHttpsClient.fetch("${httpServer.baseUrl()}/blocked", httpServer.sslContext(), runId, requestId)
            assertTrue(fetch.succeeded)

            val case = BenchmarkTestCase(
                testId = "sni-blocked",
                runId = runId,
                scenarioCategory = "sni",
                expectedPolicy = BenchmarkPolicyResult.BLOCKED,
                resourceKind = BenchmarkResourceKind.TEST_RESOURCE,
                protocol = "https",
                inspectionCapability = BenchmarkInspectionCapability.SNI,
                observation = BenchmarkObservation.DETECTED,
                policy = BenchmarkPolicyResult.BLOCKED,
                enforcementOutcome = EnforcementOutcome.WRITE_ACCEPTED,
                externalResult = BenchmarkExternalResult.REQUEST_COMPLETED,
                evidence = BenchmarkEvidence()
            )
            assertEquals(BenchmarkClassification.MISSED_BLOCK, BenchmarkMeasurementModel.classify(case))
        } finally {
            httpServer.stop()
        }
    }

    @Test
    fun `sni missing and incomplete cases are not successful blocks`() {
        val noSniPacket = buildIpv4TcpPacket(buildClientHello("example.com", includeSni = false), 443)
        val noSniResult = TlsSniInspector.inspectPacket(noSniPacket, noSniPacket.size, blockedDomains = setOf("example.com"))
        assertEquals(TlsSniInspectionStatus.NO_SNI, noSniResult.status)

        val truncatedHello = buildClientHello("ads.tracker.example").copyOf(20)
        val truncatedPacket = buildIpv4TcpPacket(truncatedHello, 443)
        val truncatedResult = TlsSniInspector.inspectPacket(truncatedPacket, truncatedPacket.size, blockedDomains = setOf("ads.tracker.example"))
        assertTrue(
            truncatedResult.status == TlsSniInspectionStatus.INCOMPLETE ||
                truncatedResult.status == TlsSniInspectionStatus.NOT_TLS
        )

        val blockedWithoutEvidence = BenchmarkTestCase(
            testId = "sni-no-evidence",
            runId = "sni-no-evidence-run",
            scenarioCategory = "sni",
            expectedPolicy = BenchmarkPolicyResult.BLOCKED,
            resourceKind = BenchmarkResourceKind.TEST_RESOURCE,
            protocol = "https",
            inspectionCapability = BenchmarkInspectionCapability.SNI,
            observation = BenchmarkObservation.DETECTED,
            policy = BenchmarkPolicyResult.BLOCKED,
            enforcementOutcome = EnforcementOutcome.WRITE_ACCEPTED,
            externalResult = BenchmarkExternalResult.UNDETERMINED,
            evidence = BenchmarkEvidence()
        )
        assertEquals(BenchmarkClassification.INCONCLUSIVE, BenchmarkMeasurementModel.classify(blockedWithoutEvidence))
    }

    @Test
    fun `unknown sni is allowed and not a successful block`() {
        val packet = buildIpv4TcpPacket(buildClientHello("unknown.example"), 443)
        val result = TlsSniInspector.inspectPacket(packet, packet.size)
        assertEquals(TlsSniInspectionStatus.ALLOWED, result.status)
        assertEquals("unknown.example", result.host)

        val case = BenchmarkTestCase(
            testId = "sni-unknown",
            runId = "sni-unknown-run",
            scenarioCategory = "sni",
            expectedPolicy = BenchmarkPolicyResult.ALLOWED,
            resourceKind = BenchmarkResourceKind.LEGITIMATE_CONTROL,
            protocol = "https",
            inspectionCapability = BenchmarkInspectionCapability.SNI,
            observation = BenchmarkObservation.DETECTED,
            policy = BenchmarkPolicyResult.ALLOWED,
            enforcementOutcome = EnforcementOutcome.NOT_APPLICABLE,
            externalResult = BenchmarkExternalResult.REQUEST_COMPLETED,
            evidence = BenchmarkEvidence(
                hasUniqueRequestId = true,
                hasServerRecord = true,
                hasBaselineSuccess = true,
                hasClientEvidence = true,
                correlationMatched = true
            )
        )
        assertEquals(BenchmarkClassification.EXPECTED_ALLOW, BenchmarkMeasurementModel.classify(case))
    }

    @Test
    fun `quic udp traffic is unsupported not a successful block`() {
        val case = BenchmarkTestCase(
            testId = "quic-unsupported",
            runId = "quic-run",
            scenarioCategory = "sni",
            expectedPolicy = BenchmarkPolicyResult.BLOCKED,
            resourceKind = BenchmarkResourceKind.TEST_RESOURCE,
            protocol = "quic",
            inspectionCapability = BenchmarkInspectionCapability.UNSUPPORTED,
            unsupportedReason = "udp quic is not inspected",
            observation = BenchmarkObservation.UNOBSERVABLE,
            policy = BenchmarkPolicyResult.NO_DECISION,
            externalResult = BenchmarkExternalResult.UNDETERMINED
        )
        assertEquals(BenchmarkClassification.UNSUPPORTED, BenchmarkMeasurementModel.classify(case))
    }

    @Test
    fun `sni ipv6 blocked hostname without independent prevention is missed block`() {
        val packet = buildIpv6TcpPacket(buildClientHello("ads.tracker.example"), 443)
        val result = TlsSniInspector.inspectPacket(packet, packet.size, blockedDomains = setOf("ads.tracker.example"))
        assertEquals(TlsSniInspectionStatus.BLOCKED, result.status)

        val httpServer = ControlledHttpsBenchmarkServer()
        assertTrue(httpServer.start())
        try {
            httpServer.registerFixture("/blocked", ControlledHttpFixture("blocked-1", 200, "ok"))
            val runId = "sni-ipv6-blocked-run"
            val requestId = "sni-ipv6-blocked-request"
            val fetch = ControlledHttpsClient.fetch("${httpServer.baseUrl()}/blocked", httpServer.sslContext(), runId, requestId)
            assertTrue(fetch.succeeded)

            val case = BenchmarkTestCase(
                testId = "sni-ipv6-blocked",
                runId = runId,
                scenarioCategory = "sni",
                expectedPolicy = BenchmarkPolicyResult.BLOCKED,
                resourceKind = BenchmarkResourceKind.TEST_RESOURCE,
                protocol = "https",
                inspectionCapability = BenchmarkInspectionCapability.SNI,
                observation = BenchmarkObservation.DETECTED,
                policy = BenchmarkPolicyResult.BLOCKED,
                enforcementOutcome = EnforcementOutcome.WRITE_ACCEPTED,
                externalResult = BenchmarkExternalResult.REQUEST_COMPLETED,
                evidence = BenchmarkEvidence()
            )
            assertEquals(BenchmarkClassification.MISSED_BLOCK, BenchmarkMeasurementModel.classify(case))
        } finally {
            httpServer.stop()
        }
    }

    @Test
    fun `sni ipv6 missing sni is not a successful block`() {
        val packet = buildIpv6TcpPacket(buildClientHello("example.com", includeSni = false), 443)
        val result = TlsSniInspector.inspectPacket(packet, packet.size, blockedDomains = setOf("example.com"))
        assertEquals(TlsSniInspectionStatus.NO_SNI, result.status)

        val case = BenchmarkTestCase(
            testId = "sni-ipv6-no-sni",
            runId = "sni-ipv6-no-sni-run",
            scenarioCategory = "sni",
            expectedPolicy = BenchmarkPolicyResult.BLOCKED,
            resourceKind = BenchmarkResourceKind.TEST_RESOURCE,
            protocol = "https",
            inspectionCapability = BenchmarkInspectionCapability.SNI,
            observation = BenchmarkObservation.DETECTED,
            policy = BenchmarkPolicyResult.BLOCKED,
            enforcementOutcome = EnforcementOutcome.WRITE_ACCEPTED,
            externalResult = BenchmarkExternalResult.UNDETERMINED,
            evidence = BenchmarkEvidence()
        )
        assertEquals(BenchmarkClassification.INCONCLUSIVE, BenchmarkMeasurementModel.classify(case))
    }

    private fun buildClientHello(host: String, includeSni: Boolean = true): ByteArray {
        val hostBytes = host.toByteArray(Charsets.US_ASCII)
        val extensions = ByteArrayOutputStream().apply {
            if (includeSni) {
                val sniEntryLen = 1 + 2 + hostBytes.size
                val sniExtData = ByteArrayOutputStream().apply {
                    write((sniEntryLen shr 8) and 0xFF)
                    write(sniEntryLen and 0xFF)
                    write(0x00)
                    write((hostBytes.size shr 8) and 0xFF)
                    write(hostBytes.size and 0xFF)
                    write(hostBytes)
                }.toByteArray()
                write(0x00); write(0x00)
                write((sniExtData.size shr 8) and 0xFF)
                write(sniExtData.size and 0xFF)
                write(sniExtData)
            } else {
                write(0x00); write(0x00); write(0x00); write(0x00)
            }
        }.toByteArray()

        val body = ByteArrayOutputStream().apply {
            write(0x01)
            val length = 3 + extensions.size
            write((length shr 16) and 0xFF)
            write((length shr 8) and 0xFF)
            write(length and 0xFF)
            write(0x03); write(0x03)
            write(ByteArray(32))
            write(0x00)
            write(0x00); write(0x02); write(0x00); write(0x2f)
            write(0x01); write(0x00)
            write((extensions.size shr 8) and 0xFF)
            write(extensions.size and 0xFF)
            write(extensions)
        }.toByteArray()

        val handshake = ByteArrayOutputStream().apply {
            write(0x16)
            write(0x03); write(0x01)
            write((body.size shr 8) and 0xFF)
            write(body.size and 0xFF)
            write(body)
        }.toByteArray()
        return handshake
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
        packet[6] = 6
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

    private fun buildIpv4TcpPacket(payload: ByteArray, dstPort: Int): ByteArray {
        val tcpHeaderLen = 20
        val ipHeaderLen = 20
        val total = ipHeaderLen + tcpHeaderLen + payload.size
        val packet = ByteArray(total)
        packet[0] = 0x45
        packet[2] = (total ushr 8).toByte()
        packet[3] = total.toByte()
        packet[9] = 6
        packet[12] = 10; packet[13] = 0; packet[14] = 0; packet[15] = 1
        packet[16] = 93.toByte(); packet[17] = 184.toByte(); packet[18] = 216.toByte(); packet[19] = 34.toByte()
        val tcp = ipHeaderLen
        packet[tcp] = 0x12
        packet[tcp + 1] = 0x34
        packet[tcp + 2] = (dstPort ushr 8).toByte()
        packet[tcp + 3] = dstPort.toByte()
        packet[tcp + 12] = 0x50
        packet[tcp + 13] = 0x18
        System.arraycopy(payload, 0, packet, tcp + tcpHeaderLen, payload.size)
        return packet
    }

    private fun buildDnsQueryPacket(domain: String): ByteArray {
        val dns = ByteArrayOutputStream()
        dns.write(0x12); dns.write(0x34)
        dns.write(0x01); dns.write(0x00)
        dns.write(0x00); dns.write(0x01)
        dns.write(ByteArray(6))
        for (label in domain.split('.').filter { it.isNotEmpty() }) {
            val bytes = label.toByteArray(Charsets.US_ASCII)
            dns.write(bytes.size)
            dns.write(bytes)
        }
        dns.write(0x00)
        dns.write(0x00); dns.write(0x01)
        dns.write(0x00); dns.write(0x01)
        val query = dns.toByteArray()

        val header = 20
        val udpLen = 8 + query.size
        val total = header + udpLen
        val packet = ByteArray(total)
        packet[0] = 0x45
        packet[2] = (total ushr 8).toByte()
        packet[3] = total.toByte()
        packet[9] = 17
        packet[12] = 10; packet[13] = 0; packet[14] = 0; packet[15] = 1
        packet[16] = 8; packet[17] = 8; packet[18] = 8; packet[19] = 8
        val udp = header
        packet[udp] = 0x30; packet[udp + 1] = 0x39
        packet[udp + 2] = 0x00; packet[udp + 3] = 0x35
        packet[udp + 4] = (udpLen ushr 8).toByte()
        packet[udp + 5] = udpLen.toByte()
        System.arraycopy(query, 0, packet, udp + 8, query.size)
        return packet
    }
}
