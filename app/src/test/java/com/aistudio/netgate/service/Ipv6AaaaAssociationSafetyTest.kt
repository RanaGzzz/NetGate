package com.aistudio.netgate.service

import com.aistudio.netgate.service.policy.NetworkPolicy
import com.aistudio.netgate.service.policy.NetworkPolicyEngine
import com.aistudio.netgate.service.policy.PolicyContext
import com.aistudio.netgate.service.policy.PolicyDecision
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.After
import org.junit.Test

@org.junit.runner.RunWith(org.robolectric.RobolectricTestRunner::class)
@org.robolectric.annotation.Config(sdk = [36])
class Ipv6AaaaAssociationSafetyTest {

    @Before
    fun setUp() {
        EndpointDomainAssociationCache.clear()
    }

    @After
    fun tearDown() {
        EndpointDomainAssociationCache.clear()
    }

    @Test
    fun `valid aaaa observation creates passive association`() {
        EndpointDomainAssociationCache.record("example.com", "2001:db8::1", blocked = true, ttlMs = 60_000, nowMs = 1000L)

        val association = EndpointDomainAssociationCache.lookup("2001:db8::1", nowMs = 1000L)
        assertTrue(association != null)
        assertTrue(association!!.domains.contains("example.com"))
        assertTrue(association.blockedDomains.contains("example.com"))
    }

    @Test
    fun `bracket and case variants are normalized`() {
        EndpointDomainAssociationCache.record("Example.COM.", "[2001:DB8::1]", blocked = false, ttlMs = 60_000, nowMs = 1000L)

        val association = EndpointDomainAssociationCache.lookup("2001:db8::1", nowMs = 1000L)
        assertTrue(association != null)
        assertTrue(association!!.domains.contains("example.com"))
        assertTrue(association.allowedDomains.contains("example.com"))
    }

    @Test
    fun `multiple domains can associate with one ipv6 address`() {
        EndpointDomainAssociationCache.record("first.example", "2001:db8::2", blocked = true, ttlMs = 60_000, nowMs = 1000L)
        EndpointDomainAssociationCache.record("second.example", "2001:db8::2", blocked = false, ttlMs = 60_000, nowMs = 1000L)

        val association = EndpointDomainAssociationCache.lookup("2001:db8::2", nowMs = 1000L)
        assertTrue(association != null)
        assertEquals(2, association!!.domains.size)
        assertTrue(association.blockedDomains.contains("first.example"))
        assertTrue(association.allowedDomains.contains("second.example"))
    }

    @Test
    fun `invalid observations are ignored`() {
        EndpointDomainAssociationCache.record("", "2001:db8::3", blocked = true, ttlMs = 60_000, nowMs = 1000L)
        EndpointDomainAssociationCache.record("example.com", "", blocked = true, ttlMs = 60_000, nowMs = 1000L)

        assertNull(EndpointDomainAssociationCache.lookup("2001:db8::3", nowMs = 1000L))
        assertNull(EndpointDomainAssociationCache.lookup("", nowMs = 1000L))
    }

    @Test
    fun `association expires deterministically`() {
        EndpointDomainAssociationCache.record("example.com", "2001:db8::4", blocked = true, ttlMs = 1000, nowMs = 1000L)

        assertTrue(EndpointDomainAssociationCache.lookup("2001:db8::4", nowMs = 1500L) != null)
        assertNull(EndpointDomainAssociationCache.lookup("2001:db8::4", nowMs = 2500L))
    }

    @Test
    fun `missing association fails open`() {
        assertNull(EndpointDomainAssociationCache.lookup("2001:db8::5", nowMs = 1000L))
        assertFalse(EndpointDomainAssociationCache.shouldBlock("2001:db8::5", nowMs = 1000L))
    }

    @Test
    fun `blocked association cannot authorize an ip based block`() {
        EndpointDomainAssociationCache.record("blocked.example", "2001:db8::6", blocked = true, ttlMs = 60_000, nowMs = 1000L)

        assertFalse(EndpointDomainAssociationCache.shouldBlock("2001:db8::6", nowMs = 1000L))
        assertFalse(EndpointDomainAssociationCache.isBlockedEndpoint("2001:db8::6", nowMs = 1000L))
    }

    @Test
    fun `cached ipv6 association cannot substitute for sni`() {
        EndpointDomainAssociationCache.record("blocked.example", "2001:db8::7", blocked = true, ttlMs = 60_000, nowMs = 1000L)

        val packet = buildIpv6TcpPacket(ByteArray(0), dstPort = 443)
        val result = TlsSniInspector.inspectPacket(packet, packet.size, blockedDomains = emptySet())

        assertFalse(result.status == com.aistudio.netgate.service.TlsSniInspectionStatus.BLOCKED)
    }

    @Test
    fun `app specific rule still requires exact attribution with ipv6 association`() {
        val snapshot = com.aistudio.netgate.service.AdBlockFilterEngine.buildMatcherSnapshot(
            context = androidx.test.core.app.ApplicationProvider.getApplicationContext(),
            enabledLists = emptyList(),
            customRules = listOf(
                com.aistudio.netgate.data.local.AdCustomRuleEntity(
                    id = "ipv6-app-rule",
                    ruleType = com.aistudio.netgate.data.local.AdCustomRuleType.BLOCK,
                    domain = "app.example",
                    appPackage = "com.example.app",
                    profileId = "BALANCED"
                )
            ),
            activeProfileId = "BALANCED",
            domainBudget = 10_000
        )
        val policy = NetworkPolicy(adMatcherSnapshot = snapshot, isAdBlockerEnabled = true)

        val withoutAttribution = NetworkPolicyEngine.evaluate(
            "app.example",
            PolicyContext.forFirewall(appPackage = null, protocol = "DNS"),
            policy
        )
        assertTrue(withoutAttribution is PolicyDecision.Allow)
    }

    @Test
    fun `invalidation removes ipv6 association`() {
        EndpointDomainAssociationCache.record("example.com", "2001:db8::8", blocked = true, ttlMs = 60_000, nowMs = 1000L)
        EndpointDomainAssociationCache.invalidate("2001:db8::8")

        assertNull(EndpointDomainAssociationCache.lookup("2001:db8::8", nowMs = 1000L))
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
        packet[6] = TunPacketInspector.IPPROTO_TCP.toByte()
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
