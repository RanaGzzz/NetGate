package com.aistudio.netgate

import com.aistudio.netgate.data.model.AdBlockReason
import com.aistudio.netgate.data.model.AdRuleSource
import com.aistudio.netgate.data.model.DnsTransportMode
import com.aistudio.netgate.data.model.EnforcementOutcome
import com.aistudio.netgate.data.model.FirewallPreferencesState
import com.aistudio.netgate.data.model.WebsiteFilterMode
import com.aistudio.netgate.service.AdBlockMatcherSnapshot
import com.aistudio.netgate.service.AdRuleMatchMeta
import com.aistudio.netgate.service.TlsSniInspection
import com.aistudio.netgate.service.TlsSniInspectionStatus
import com.aistudio.netgate.service.TlsSniInspector
import com.aistudio.netgate.service.TunPacketInspector
import com.aistudio.netgate.service.dns.DnsEngine
import com.aistudio.netgate.service.dns.DnsOutcome
import com.aistudio.netgate.service.dns.DnsPacketParser
import com.aistudio.netgate.service.dns.DnsRecordType
import com.aistudio.netgate.service.dns.DnsResolutionContext
import com.aistudio.netgate.service.dns.DnsSocketPolicy
import com.aistudio.netgate.service.policy.NetworkPolicy
import com.aistudio.netgate.service.policy.PolicyContext
import com.aistudio.netgate.service.policy.PolicyDecision
import com.aistudio.netgate.testcenter.runtime.ProtectionTestExecutor
import com.aistudio.netgate.ui.FamilyProtectionUiState
import com.aistudio.netgate.ui.ProtectionTestEvidenceType
import com.aistudio.netgate.ui.ProtectionTestResult
import com.aistudio.netgate.ui.ProtectionTestRunState
import com.aistudio.netgate.ui.WebsiteBlockerUiState
import com.aistudio.netgate.ui.buildProtectionTestCenterState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream

class ProtectionTestDnsSniExecutorTest {

    private val dnsTarget = "ads.synthetic-dns.test"
    private val sniTarget = "tracker.synthetic-sni.test"

    // ---- Production paths --------------------------------------------------------------

    @Test
    fun `dns parser check parses fixed synthetic ipv4 and ipv6 packets`() {
        val engine = DnsEngine()
        val ipv4Packet = buildDnsPacket("ads.synthetic-dns.test", DnsRecordType.A, isIpv6 = false)
        val ipv4 = engine.parseUdpQuery(ipv4Packet, ipv4Packet.size)
        assertNotNull(ipv4)
        assertEquals("ads.synthetic-dns.test", ipv4!!.domain)
        assertEquals(DnsRecordType.A, DnsPacketParser.extractQueryType(ipv4))
        assertFalse(ipv4.isIpv6)
        assertEquals(53, ipv4.dstPort)

        val ipv6Packet = buildDnsPacket("ads.synthetic-dns-v6.test", DnsRecordType.AAAA, isIpv6 = true)
        val ipv6 = engine.parseUdpQuery(ipv6Packet, ipv6Packet.size)
        assertNotNull(ipv6)
        assertEquals("ads.synthetic-dns-v6.test", ipv6!!.domain)
        assertEquals(DnsRecordType.AAAA, DnsPacketParser.extractQueryType(ipv6))
        assertTrue(ipv6.isIpv6)

        val state = ProtectionTestExecutor.execute(ProtectionTestExecutor.DNS_PARSER)
        assertEquals(ProtectionTestResult.PASSED, state.result)
        assertTrue(state.actualObservation.orEmpty().contains("ipv4.domain=ads.synthetic-dns.test"))
        assertTrue(state.actualObservation.orEmpty().contains("ipv6.qtype=28"))
    }

    @Test
    fun `dns block check returns nxdomain without touching transport`() {
        val packet = buildDnsPacket(dnsTarget, DnsRecordType.A)
        val query = requireNotNull(DnsPacketParser.parseUdpDnsQuery(packet, packet.size))
        val policy = NetworkPolicy.fromPreferencesAndRules(
            prefs = FirewallPreferencesState(
                websiteFilterMode = WebsiteFilterMode.BLOCKLIST,
                isAdBlockerEnabled = false,
                isEssentialPassthroughEnabled = true
            ),
            websiteRules = listOf(
                com.aistudio.netgate.data.local.WebsiteRuleEntity(
                    domain = dnsTarget,
                    ruleType = com.aistudio.netgate.data.local.WebsiteRuleType.BLOCK,
                    isEnabled = true,
                    createdAt = 0L,
                    expiresAtMillis = 0L
                )
            ),
            adMatcher = AdBlockMatcherSnapshot.EMPTY,
            nowMillis = 0L
        )
        val outcome = DnsEngine().process(
            query = query,
            policy = policy,
            policyContext = PolicyContext.forFirewall(protocol = "DNS"),
            resolutionContext = throwingDnsContext(),
            quicDowngradeEnabled = false,
            dnsCacheEnabled = false
        )
        assertTrue(outcome is DnsOutcome.Blocked)
        outcome as DnsOutcome.Blocked
        assertEquals(PolicyDecision.BlockCategory.WEBSITE_BLOCKLIST, outcome.category)
        val dnsOffset = 28
        assertEquals(1, (outcome.responsePacket[dnsOffset + 2].toInt() ushr 7) and 0x01)
        assertEquals(3, outcome.responsePacket[dnsOffset + 3].toInt() and 0x0F)

        val state = ProtectionTestExecutor.execute(ProtectionTestExecutor.DNS_BLOCK_POLICY)
        assertEquals(ProtectionTestResult.PASSED, state.result)
        assertTrue(state.actualObservation.orEmpty().contains("response=QR:1/RCODE:3/ANCOUNT:0"))
    }

    @Test
    fun `dns quic downgrade check returns nodata without touching transport`() {
        val packet = buildDnsPacket(dnsTarget, DnsRecordType.SVCB_HTTPS)
        val query = requireNotNull(DnsPacketParser.parseUdpDnsQuery(packet, packet.size))
        val outcome = DnsEngine().process(
            query = query,
            policy = NetworkPolicy.EMPTY,
            policyContext = PolicyContext.forFirewall(protocol = "DNS"),
            resolutionContext = throwingDnsContext(),
            quicDowngradeEnabled = true,
            dnsCacheEnabled = false
        )
        assertTrue(outcome is DnsOutcome.QuicDowngraded)
        outcome as DnsOutcome.QuicDowngraded
        val dnsOffset = 28
        assertEquals(1, (outcome.responsePacket[dnsOffset + 2].toInt() ushr 7) and 0x01)
        assertEquals(0, outcome.responsePacket[dnsOffset + 3].toInt() and 0x0F)
        assertEquals(0, outcome.responsePacket[dnsOffset + 7].toInt() and 0xFF)

        val state = ProtectionTestExecutor.execute(ProtectionTestExecutor.DNS_QUIC_DOWNGRADE)
        assertEquals(ProtectionTestResult.PASSED, state.result)
        assertTrue(state.actualObservation.orEmpty().contains("outcome=QUIC_DOWNGRADED"))
    }

    @Test
    fun `dns malformed input check fails open through production parser`() {
        val valid = buildDnsPacket(dnsTarget)
        val malformed = listOf(
            valid.copyOf(24),
            valid.copyOf().also { it[9] = 6 },
            valid.copyOf().also { it[28 + 2] = 0x80.toByte() },
            valid.copyOf().also { it[28 + 12] = 0xC0.toByte() },
            buildDnsPacket(dnsTarget, dstPort = 5353)
        )
        for (packet in malformed) {
            assertNull(DnsPacketParser.parseUdpDnsQuery(packet, packet.size))
        }

        val state = ProtectionTestExecutor.execute(ProtectionTestExecutor.DNS_FAIL_OPEN)
        assertEquals(ProtectionTestResult.PASSED, state.result)
        assertTrue(state.actualObservation.orEmpty().contains("truncated=rejected"))
        assertTrue(state.actualObservation.orEmpty().contains("wrongPort=rejected"))

        // If a malformed packet were parsed, the check must fail.
        val parsed = requireNotNull(DnsPacketParser.parseUdpDnsQuery(valid, valid.size))
        val failed = ProtectionTestExecutor.classifyDnsFailOpen(listOf("valid" to parsed))
        assertEquals(ProtectionTestResult.FAILED, failed.result)
        // With no cases evaluated, the result is inconclusive.
        val empty = ProtectionTestExecutor.classifyDnsFailOpen(emptyList())
        assertEquals(ProtectionTestResult.INCONCLUSIVE, empty.result)
    }

    @Test
    fun `sni block check returns blocked with filter list provenance`() {
        val snapshot = AdBlockMatcherSnapshot(
            blockedDomains = setOf(sniTarget),
            exceptionDomains = emptySet(),
            domainMeta = mapOf(
                sniTarget to AdRuleMatchMeta("synthetic_sni_list", "Synthetic SNI List", AdBlockReason.TRACKER)
            )
        )
        val policy = NetworkPolicy(
            adMatcherSnapshot = snapshot,
            isAdBlockerEnabled = true,
            isEssentialPassthroughEnabled = false
        )
        val packet = buildIpv4TcpPacket(buildClientHello(sniTarget))
        val inspection = TlsSniInspector.inspectPacket(
            packet = packet,
            length = packet.size,
            snapshot = snapshot,
            policy = policy,
            isEssentialPassthroughEnabled = false
        )
        assertEquals(sniTarget, inspection.host)
        assertEquals(TlsSniInspectionStatus.BLOCKED, inspection.status)
        assertEquals(AdRuleSource.FILTER_LIST, inspection.provenance.source)
        assertEquals("synthetic_sni_list", inspection.provenance.sourceListId)
        assertEquals(4, inspection.ipVersion)

        val state = ProtectionTestExecutor.execute(ProtectionTestExecutor.SNI_BLOCK_MATCH)
        assertEquals(ProtectionTestResult.PASSED, state.result)
        assertTrue(state.actualObservation.orEmpty().contains("status=BLOCKED"))
        assertTrue(state.actualObservation.orEmpty().contains("source=FILTER_LIST"))
    }

    @Test
    fun `sni allow check honors a filter exception`() {
        val snapshot = AdBlockMatcherSnapshot(
            blockedDomains = setOf(sniTarget),
            exceptionDomains = setOf(sniTarget),
            domainMeta = mapOf(
                sniTarget to AdRuleMatchMeta("synthetic_sni_list", "Synthetic SNI List", AdBlockReason.TRACKER)
            )
        )
        val policy = NetworkPolicy(
            adMatcherSnapshot = snapshot,
            isAdBlockerEnabled = true,
            isEssentialPassthroughEnabled = false
        )
        val packet = buildIpv4TcpPacket(buildClientHello(sniTarget))
        val inspection = TlsSniInspector.inspectPacket(
            packet = packet,
            length = packet.size,
            snapshot = snapshot,
            policy = policy,
            isEssentialPassthroughEnabled = false
        )
        assertEquals(sniTarget, inspection.host)
        assertEquals(TlsSniInspectionStatus.ALLOWED, inspection.status)
        assertEquals("Filter exception", inspection.allowReason)

        val state = ProtectionTestExecutor.execute(ProtectionTestExecutor.SNI_ALLOW_MATCH)
        assertEquals(ProtectionTestResult.PASSED, state.result)
        assertTrue(state.actualObservation.orEmpty().contains("allowReason=Filter exception"))
    }

    @Test
    fun `sni fail open check covers absent ech incomplete fragmented udp and non tls inputs`() {
        val snapshot = AdBlockMatcherSnapshot(
            blockedDomains = setOf(sniTarget),
            exceptionDomains = emptySet(),
            domainMeta = mapOf(
                sniTarget to AdRuleMatchMeta("synthetic_sni_list", "Synthetic SNI List", AdBlockReason.TRACKER)
            )
        )
        val policy = NetworkPolicy(
            adMatcherSnapshot = snapshot,
            isAdBlockerEnabled = true,
            isEssentialPassthroughEnabled = false
        )
        val hello = buildClientHello(sniTarget)
        fun inspect(packet: ByteArray) = TlsSniInspector.inspectPacket(
            packet = packet,
            length = packet.size,
            snapshot = snapshot,
            blockedDomains = setOf(sniTarget),
            policy = policy,
            isEssentialPassthroughEnabled = false
        )

        val noSni = inspect(buildIpv4TcpPacket(buildClientHello(null, includeSni = false)))
        val echLike = inspect(buildIpv4TcpPacket(buildClientHello(null, includeSni = false, echOnly = true)))
        val incomplete = inspect(buildIpv4TcpPacket(hello.copyOf(20)))
        val fragmented = inspect(buildIpv4TcpPacket(hello, fragmented = true))
        val udp = inspect(buildIpv4UdpPacket())
        val nonTls = inspect(buildIpv4TcpPacket("hello".toByteArray(Charsets.US_ASCII)))

        assertEquals(TlsSniInspectionStatus.NO_SNI, noSni.status)
        assertEquals(TlsSniInspectionStatus.NO_SNI, echLike.status)
        assertEquals(TlsSniInspectionStatus.INCOMPLETE, incomplete.status)
        assertEquals(TlsSniInspectionStatus.UNSUPPORTED, fragmented.status)
        assertEquals(TlsSniInspectionStatus.UNSUPPORTED, udp.status)
        assertEquals(TlsSniInspectionStatus.NOT_TLS, nonTls.status)
        for (inspection in listOf(noSni, echLike, incomplete, fragmented, udp, nonTls)) {
            assertNull(inspection.host)
        }

        val state = ProtectionTestExecutor.execute(ProtectionTestExecutor.SNI_FAIL_OPEN)
        assertEquals(ProtectionTestResult.PASSED, state.result)
        assertTrue(state.actualObservation.orEmpty().contains("noSni=NO_SNI"))
        assertTrue(state.actualObservation.orEmpty().contains("echLike=NO_SNI"))
        assertTrue(state.actualObservation.orEmpty().contains("fragmented=UNSUPPORTED"))
        assertTrue(state.actualObservation.orEmpty().contains("nonTls=NOT_TLS"))

        // A blocked fail-open input must fail the check.
        val blocked = ProtectionTestExecutor.classifySniFailOpen(
            listOf("noSni" to TlsSniInspection(sniTarget, TlsSniInspectionStatus.BLOCKED))
        )
        assertEquals(ProtectionTestResult.FAILED, blocked.result)
        val empty = ProtectionTestExecutor.classifySniFailOpen(emptyList())
        assertEquals(ProtectionTestResult.INCONCLUSIVE, empty.result)
    }

    @Test
    fun `unexpected or incomplete dns and sni outputs do not pass`() {
        // DNS block classifier: wrong outcome fails, missing provenance is inconclusive.
        val droppedBlock = ProtectionTestExecutor.classifyDnsBlockOutcome(DnsOutcome.Dropped)
        assertEquals(ProtectionTestResult.FAILED, droppedBlock.result)
        val missingProvenance = ProtectionTestExecutor.classifyDnsBlockOutcome(
            DnsOutcome.Blocked(
                category = PolicyDecision.BlockCategory.GENERIC,
                reason = "Blocked",
                responsePacket = ByteArray(0)
            )
        )
        assertEquals(ProtectionTestResult.INCONCLUSIVE, missingProvenance.result)
        val droppedQuic = ProtectionTestExecutor.classifyQuicDowngrade(DnsOutcome.Dropped)
        assertEquals(ProtectionTestResult.FAILED, droppedQuic.result)

        // SNI block classifier: missing host is inconclusive, unsupported status fails.
        val noHost = ProtectionTestExecutor.classifySniBlockMatch(
            TlsSniInspection(null, TlsSniInspectionStatus.ALLOWED)
        )
        assertEquals(ProtectionTestResult.INCONCLUSIVE, noHost.result)
        val unsupported = ProtectionTestExecutor.classifySniBlockMatch(
            TlsSniInspection(sniTarget, TlsSniInspectionStatus.UNSUPPORTED, ipVersion = 4)
        )
        assertEquals(ProtectionTestResult.FAILED, unsupported.result)

        // SNI allow classifier: missing host is inconclusive, missing allow reason is inconclusive.
        val allowNoHost = ProtectionTestExecutor.classifySniAllowMatch(
            TlsSniInspection(null, TlsSniInspectionStatus.ALLOWED)
        )
        assertEquals(ProtectionTestResult.INCONCLUSIVE, allowNoHost.result)
        val allowNoReason = ProtectionTestExecutor.classifySniAllowMatch(
            TlsSniInspection(sniTarget, TlsSniInspectionStatus.ALLOWED, ipVersion = 4)
        )
        assertEquals(ProtectionTestResult.INCONCLUSIVE, allowNoReason.result)
    }

    @Test
    fun `new checks carry accurate synthetic evidence and never claim prevention`() {
        val parserIds = setOf(
            ProtectionTestExecutor.DNS_PARSER,
            ProtectionTestExecutor.DNS_FAIL_OPEN,
            ProtectionTestExecutor.SNI_FAIL_OPEN
        )
        val decisionIds = setOf(
            ProtectionTestExecutor.DNS_BLOCK_POLICY,
            ProtectionTestExecutor.DNS_QUIC_DOWNGRADE,
            ProtectionTestExecutor.SNI_BLOCK_MATCH,
            ProtectionTestExecutor.SNI_ALLOW_MATCH
        )
        for (id in parserIds) {
            val evidence = ProtectionTestExecutor.execute(id).evidence
            assertEquals("$id", ProtectionTestEvidenceType.SYNTHETIC_PARSER, evidence.type)
            assertTrue(evidence.isSynthetic)
            assertEquals(EnforcementOutcome.DECISION_ONLY, evidence.enforcementOutcome)
            assertFalse(evidence.independentConfirmationValidated)
            assertFalse(evidence.establishesConfirmedPrevention)
            assertTrue(evidence.cannotEstablish.contains("does not prove"))
            assertTrue(evidence.explanation.orEmpty().contains("Synthetic"))
            assertTrue(evidence.collected.startsWith("Observed "))
        }
        for (id in decisionIds) {
            val evidence = ProtectionTestExecutor.execute(id).evidence
            assertEquals("$id", ProtectionTestEvidenceType.SYNTHETIC_DECISION, evidence.type)
            assertEquals(EnforcementOutcome.DECISION_ONLY, evidence.enforcementOutcome)
            assertFalse(evidence.independentConfirmationValidated)
            assertFalse(evidence.establishesConfirmedPrevention)
            assertTrue(evidence.cannotEstablish.contains("does not prove"))
            assertTrue(evidence.collected.startsWith("Observed "))
        }
    }

    @Test
    fun `new checks repeat deterministically and replace prior results`() {
        val newIds = listOf(
            ProtectionTestExecutor.DNS_PARSER,
            ProtectionTestExecutor.DNS_BLOCK_POLICY,
            ProtectionTestExecutor.DNS_QUIC_DOWNGRADE,
            ProtectionTestExecutor.DNS_FAIL_OPEN,
            ProtectionTestExecutor.SNI_BLOCK_MATCH,
            ProtectionTestExecutor.SNI_ALLOW_MATCH,
            ProtectionTestExecutor.SNI_FAIL_OPEN
        )
        for (id in newIds) {
            val first = ProtectionTestExecutor.execute(id)
            val second = ProtectionTestExecutor.execute(id)
            assertEquals(first.result, second.result)
            assertEquals(first.actualObservation, second.actualObservation)
            assertEquals(first.evidence, second.evidence)
        }

        val id = ProtectionTestExecutor.SNI_BLOCK_MATCH
        val failed = ProtectionTestRunState(result = ProtectionTestResult.FAILED, reason = "Earlier failure.")
        val before = ProtectionTestCenterState(runStates = mapOf(id to failed))
        assertEquals(ProtectionTestResult.FAILED, before.scenarios.first { it.id == id }.result)

        val replacement = ProtectionTestExecutor.execute(id)
        val after = ProtectionTestCenterState(runStates = mapOf(id to replacement))
        val scenario = after.scenarios.first { it.id == id }
        assertEquals(ProtectionTestResult.PASSED, scenario.result)
        assertEquals(replacement.actualObservation, scenario.actualObservation)
        assertTrue(scenario.evidence.type == ProtectionTestEvidenceType.SYNTHETIC_DECISION)
    }

    @Test
    fun `old placeholder ids remain unsupported`() {
        for (id in listOf("dns_filtering", "sni_filtering")) {
            assertFalse(ProtectionTestExecutor.isExecutable(id))
            val state = ProtectionTestExecutor.execute(id)
            assertEquals(ProtectionTestResult.UNSUPPORTED, state.result)
            assertNull(state.actualObservation)
        }
    }

    // ---- Helpers -----------------------------------------------------------------------

    private fun ProtectionTestCenterState(
        runStates: Map<String, ProtectionTestRunState>
    ) = buildProtectionTestCenterState(
        state = WebsiteBlockerUiState(),
        isFirewallActive = false,
        vpnRuntimeState = null,
        familyProtectionState = FamilyProtectionUiState(),
        customAdRules = emptyList(),
        runStates = runStates
    )

    private fun throwingDnsContext(): DnsResolutionContext = DnsResolutionContext(
        transportMode = DnsTransportMode.UDP_THEN_TCP,
        useDohUpstream = false,
        dohUrl = "",
        upstreamTitle = "test",
        udpDnsServers = emptyList(),
        antiDnsPoisonEnabled = false,
        socketPolicy = DnsSocketPolicy(
            protectSocket = { throw AssertionError("Synthetic DNS check must not open a socket.") },
            protectDatagramSocket = { throw AssertionError("Synthetic DNS check must not open a socket.") },
            selfDisallowedOnTunnel = false
        )
    )

    private fun buildDnsPacket(
        domain: String,
        qType: Int = DnsRecordType.A,
        isIpv6: Boolean = false,
        dstPort: Int = 53
    ): ByteArray {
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
        dns.write((qType ushr 8) and 0xFF); dns.write(qType and 0xFF)
        dns.write(0x00); dns.write(0x01)
        val query = dns.toByteArray()

        val srcPort = 53535
        return if (isIpv6) {
            val udpLen = 8 + query.size
            val packet = ByteArray(40 + udpLen)
            packet[0] = 0x60
            packet[4] = ((udpLen ushr 8) and 0xFF).toByte()
            packet[5] = (udpLen and 0xFF).toByte()
            packet[6] = 17
            packet[7] = 64
            packet[8] = 0xFD.toByte(); packet[23] = 0x01
            val dst = "fd00:0001:fd00:0001:fd00:0001:fd00:0001".replace(":", "")
                .chunked(2).map { it.toInt(16).toByte() }.toByteArray()
            System.arraycopy(dst, 0, packet, 24, 16)
            packet[40] = ((srcPort ushr 8) and 0xFF).toByte()
            packet[41] = (srcPort and 0xFF).toByte()
            packet[42] = ((dstPort ushr 8) and 0xFF).toByte()
            packet[43] = (dstPort and 0xFF).toByte()
            packet[44] = ((udpLen ushr 8) and 0xFF).toByte()
            packet[45] = (udpLen and 0xFF).toByte()
            System.arraycopy(query, 0, packet, 48, query.size)
            packet
        } else {
            val packet = ByteArray(20 + 8 + query.size)
            packet[0] = 0x45
            val total = packet.size
            packet[2] = ((total ushr 8) and 0xFF).toByte()
            packet[3] = (total and 0xFF).toByte()
            packet[8] = 64
            packet[9] = 17
            packet[12] = 192.toByte(); packet[13] = 168.toByte(); packet[14] = 1; packet[15] = 50
            packet[16] = 10; packet[17] = 1; packet[18] = 10; packet[19] = 2
            packet[20] = ((srcPort ushr 8) and 0xFF).toByte()
            packet[21] = (srcPort and 0xFF).toByte()
            packet[22] = ((dstPort ushr 8) and 0xFF).toByte()
            packet[23] = (dstPort and 0xFF).toByte()
            val udpLen = 8 + query.size
            packet[24] = ((udpLen ushr 8) and 0xFF).toByte()
            packet[25] = (udpLen and 0xFF).toByte()
            System.arraycopy(query, 0, packet, 28, query.size)
            packet
        }
    }

    private fun buildClientHello(
        host: String?,
        includeSni: Boolean = true,
        echOnly: Boolean = false
    ): ByteArray {
        val hostBytes = host?.toByteArray(Charsets.US_ASCII) ?: ByteArray(0)
        val extensions = ByteArrayOutputStream().apply {
            if (includeSni && host != null) {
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
            } else if (echOnly) {
                write(0xFE); write(0x0D)
                write(0x00); write(0x04)
                write(0x00); write(0x00); write(0x00); write(0x00)
            } else {
                write(0x00); write(0x00); write(0x00); write(0x00)
            }
        }.toByteArray()

        val body = ByteArrayOutputStream().apply {
            write(0x03); write(0x03)
            repeat(32) { write(0x11) }
            write(0x00)
            write(0x00); write(0x02); write(0x13); write(0x01)
            write(0x01); write(0x00)
            write((extensions.size shr 8) and 0xFF)
            write(extensions.size and 0xFF)
            write(extensions)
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

    private fun buildIpv4TcpPacket(
        payload: ByteArray,
        dstPort: Int = 443,
        fragmented: Boolean = false
    ): ByteArray {
        val tcpHeaderLen = 20
        val ipHeaderLen = 20
        val total = ipHeaderLen + tcpHeaderLen + payload.size
        val packet = ByteArray(total)
        packet[0] = 0x45
        packet[2] = (total ushr 8).toByte(); packet[3] = total.toByte()
        if (fragmented) packet[6] = 0x20
        packet[8] = 64
        packet[9] = TunPacketInspector.IPPROTO_TCP.toByte()
        System.arraycopy(byteArrayOf(10, 0, 0, 1), 0, packet, 12, 4)
        System.arraycopy(byteArrayOf(93.toByte(), 184.toByte(), 216.toByte(), 34), 0, packet, 16, 4)
        val tcp = ipHeaderLen
        packet[tcp] = 0x9C.toByte(); packet[tcp + 1] = 0x40
        packet[tcp + 2] = (dstPort ushr 8).toByte(); packet[tcp + 3] = dstPort.toByte()
        packet[tcp + 12] = 0x50; packet[tcp + 13] = 0x02
        System.arraycopy(payload, 0, packet, tcp + tcpHeaderLen, payload.size)
        return packet
    }

    private fun buildIpv4UdpPacket(): ByteArray {
        val payload = byteArrayOf(0x01, 0x02, 0x03, 0x04)
        val packet = ByteArray(20 + 8 + payload.size)
        packet[0] = 0x45
        packet[3] = packet.size.toByte()
        packet[8] = 64
        packet[9] = 17
        System.arraycopy(byteArrayOf(10, 0, 0, 1), 0, packet, 12, 4)
        System.arraycopy(byteArrayOf(93.toByte(), 184.toByte(), 216.toByte(), 34), 0, packet, 16, 4)
        packet[20] = 0x9C.toByte(); packet[21] = 0x40
        packet[22] = 0x01; packet[23] = 0xBB.toByte()
        packet[25] = (8 + payload.size).toByte()
        System.arraycopy(payload, 0, packet, 28, payload.size)
        return packet
    }
}
