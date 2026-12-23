package com.aistudio.netgate.service

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EncryptedDnsPacketEnforcementTest {

    @Test
    fun `tcp 853 generates a reset for ipv4`() {
        val packet = buildIpv4TcpPacket(dstPort = 853)
        assertNotNull(DnsPacketFilter.buildTcpResetPacket(packet, packet.size))
    }

    @Test
    fun `tcp 853 generates a reset for ipv6`() {
        val packet = buildIpv6TcpPacket(dstPort = 853)
        assertNotNull(DnsPacketFilter.buildTcpResetPacket(packet, packet.size))
    }

    @Test
    fun `udp 853 does not generate a tcp reset`() {
        val packet = buildIpv4UdpPacket(dstPort = 853)
        assertNull(DnsPacketFilter.buildTcpResetPacket(packet, packet.size))
    }

    @Test
    fun `ipv4 and ipv6 tcp and udp are identified correctly`() {
        val ipv4Tcp = buildIpv4TcpPacket(dstPort = 443)
        val ipv4Udp = buildIpv4UdpPacket(dstPort = 443)
        val ipv6Tcp = buildIpv6TcpPacket(dstPort = 443)
        val ipv6Udp = buildIpv6UdpPacket(dstPort = 443)

        val h4t = IpHeaderView(); assertTrue(TunPacketInspector.parseIpHeader(ipv4Tcp, ipv4Tcp.size, h4t))
        val h4u = IpHeaderView(); assertTrue(TunPacketInspector.parseIpHeader(ipv4Udp, ipv4Udp.size, h4u))
        val h6t = IpHeaderView(); assertTrue(TunPacketInspector.parseIpHeader(ipv6Tcp, ipv6Tcp.size, h6t))
        val h6u = IpHeaderView(); assertTrue(TunPacketInspector.parseIpHeader(ipv6Udp, ipv6Udp.size, h6u))

        assertEquals(4, h4t.version); assertEquals(TunPacketInspector.IPPROTO_TCP, h4t.protocol)
        assertEquals(4, h4u.version); assertEquals(TunPacketInspector.IPPROTO_UDP, h4u.protocol)
        assertEquals(6, h6t.version); assertEquals(TunPacketInspector.IPPROTO_TCP, h6t.protocol)
        assertEquals(6, h6u.version); assertEquals(TunPacketInspector.IPPROTO_UDP, h6u.protocol)
    }

    @Test
    fun `known DoH discovery hostname is blocked before allowlist checks`() {
        assertTrue(
            DnsPacketFilter.shouldBlockDomain(
                "use-application-dns.net",
                com.aistudio.netgate.data.model.WebsiteFilterMode.BLOCKLIST,
                listOf(
                    com.aistudio.netgate.data.local.WebsiteRuleEntity(
                        domain = "use-application-dns.net",
                        ruleType = com.aistudio.netgate.data.local.WebsiteRuleType.ALLOW,
                        isEnabled = true,
                        expiresAtMillis = 0L
                    )
                )
            )
        )
    }

    @Test
    fun `ordinary https is not classified as encrypted dns`() {
        val result = EncryptedDnsDetector.detect("example.com", 443, "TCP")
        assertEquals(EncryptedDnsStatus.UNKNOWN, result.status)
        assertFalse(DnsPacketFilter.isEncryptedDnsPort(443))
        assertFalse(DnsPacketFilter.isEncryptedDnsPort(443, "example.com"))
    }

    @Test
    fun `allowlist still controls ordinary domains`() {
        assertFalse(
            DnsPacketFilter.shouldBlockDomain(
                "example.com",
                com.aistudio.netgate.data.model.WebsiteFilterMode.BLOCKLIST,
                listOf(
                    com.aistudio.netgate.data.local.WebsiteRuleEntity(
                        domain = "example.com",
                        ruleType = com.aistudio.netgate.data.local.WebsiteRuleType.ALLOW,
                        isEnabled = true,
                        expiresAtMillis = 0L
                    )
                )
            )
        )
    }

    // ---- packet builders ---------------------------------------------------------------

    private fun buildIpv4TcpPacket(dstPort: Int): ByteArray {
        val size = 40
        val packet = ByteArray(size)
        packet[0] = 0x45
        packet[2] = (size ushr 8).toByte(); packet[3] = size.toByte()
        packet[6] = 0x40; packet[8] = 64; packet[9] = TunPacketInspector.IPPROTO_TCP.toByte()
        System.arraycopy(byteArrayOf(10, 0, 0, 1), 0, packet, 12, 4)
        System.arraycopy(byteArrayOf(93.toByte(), 184.toByte(), 216.toByte(), 34), 0, packet, 16, 4)
        packet[20] = 0x12; packet[21] = 0x34
        packet[22] = (dstPort ushr 8).toByte(); packet[23] = dstPort.toByte()
        packet[32] = 0x50; packet[33] = 0x02
        return packet
    }

    private fun buildIpv4UdpPacket(dstPort: Int): ByteArray {
        val size = 28
        val packet = ByteArray(size)
        packet[0] = 0x45
        packet[2] = (size ushr 8).toByte(); packet[3] = size.toByte()
        packet[6] = 0x40; packet[8] = 64; packet[9] = TunPacketInspector.IPPROTO_UDP.toByte()
        System.arraycopy(byteArrayOf(10, 0, 0, 1), 0, packet, 12, 4)
        System.arraycopy(byteArrayOf(93.toByte(), 184.toByte(), 216.toByte(), 34), 0, packet, 16, 4)
        packet[20] = 0x12; packet[21] = 0x34
        packet[22] = (dstPort ushr 8).toByte(); packet[23] = dstPort.toByte()
        packet[24] = 0; packet[25] = 8
        return packet
    }

    private fun buildIpv6TcpPacket(dstPort: Int): ByteArray {
        val size = 60
        val packet = ByteArray(size)
        packet[0] = 0x60
        packet[4] = 0; packet[5] = 20
        packet[6] = TunPacketInspector.IPPROTO_TCP.toByte()
        packet[7] = 64
        for (i in 0 until 16) packet[8 + i] = 0x20.toByte()
        for (i in 0 until 16) packet[24 + i] = 0x26.toByte()
        packet[40] = 0x12; packet[41] = 0x34
        packet[42] = (dstPort ushr 8).toByte(); packet[43] = dstPort.toByte()
        packet[52] = 0x50; packet[53] = 0x02
        return packet
    }

    private fun buildIpv6UdpPacket(dstPort: Int): ByteArray {
        val size = 48
        val packet = ByteArray(size)
        packet[0] = 0x60
        packet[4] = 0; packet[5] = 8
        packet[6] = TunPacketInspector.IPPROTO_UDP.toByte()
        packet[7] = 64
        for (i in 0 until 16) packet[8 + i] = 0x20.toByte()
        for (i in 0 until 16) packet[24 + i] = 0x26.toByte()
        packet[40] = 0x12; packet[41] = 0x34
        packet[42] = (dstPort ushr 8).toByte(); packet[43] = dstPort.toByte()
        packet[44] = 0; packet[45] = 8
        return packet
    }
}
