package com.aistudio.netgate.service

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Behavioural coverage for the allocation-free TUN header parse that replaced the per-packet
 * [ParsedIpPacket] construction in both read loops.
 */
class IpHeaderParseTest {

    @Test
    fun `header view matches the value object for IPv4 TCP`() {
        val packet = buildIpv4TcpPacket(srcPort = 44100, dstPort = 443, flags = 0x18)
        val parsed = TunPacketInspector.parseIpPacket(packet, packet.size)!!
        val header = IpHeaderView()
        assertTrue(TunPacketInspector.parseIpHeader(packet, packet.size, header))

        assertTrue(header.isValid)
        assertEquals(parsed.version, header.version)
        assertEquals(parsed.protocol, header.protocol)
        assertEquals(parsed.srcPort, header.srcPort)
        assertEquals(parsed.dstPort, header.dstPort)
        assertEquals(parsed.totalLength, header.totalLength)
        assertEquals(parsed.isTcpSyn, header.isTcpSyn)
        assertEquals(4, header.ipAddressLength)

        val fromHeader = TunPacketInspector.toParsedIpPacket(packet, header)
        assertEquals(parsed.version, fromHeader.version)
        assertEquals(parsed.protocol, fromHeader.protocol)
        assertEquals(parsed.protocolName, fromHeader.protocolName)
        assertEquals(parsed.srcIpText, fromHeader.srcIpText)
        assertEquals(parsed.dstIpText, fromHeader.dstIpText)
        assertEquals(parsed.srcPort, fromHeader.srcPort)
        assertEquals(parsed.dstPort, fromHeader.dstPort)
        assertEquals(parsed.isTcpSyn, fromHeader.isTcpSyn)
        assertEquals(parsed.totalLength, fromHeader.totalLength)
        assertArrayEquals(parsed.srcIp, fromHeader.srcIp)
        assertArrayEquals(parsed.dstIp, fromHeader.dstIp)
    }

    @Test
    fun `header view matches the value object for IPv6 UDP`() {
        val packet = buildIpv6UdpPacket(dstPort = 53, payloadLength = 12)
        val parsed = TunPacketInspector.parseIpPacket(packet, packet.size)!!
        val header = IpHeaderView()
        assertTrue(TunPacketInspector.parseIpHeader(packet, packet.size, header))

        assertEquals(6, header.version)
        assertEquals(TunPacketInspector.IPPROTO_UDP, header.protocol)
        assertEquals(53, header.dstPort)
        assertEquals(16, header.ipAddressLength)
        val fromHeader = TunPacketInspector.toParsedIpPacket(packet, header)
        assertEquals(parsed.protocolName, fromHeader.protocolName)
        assertEquals(parsed.srcIpText, fromHeader.srcIpText)
        assertEquals(parsed.dstIpText, fromHeader.dstIpText)
        assertEquals(parsed.totalLength, fromHeader.totalLength)
        assertArrayEquals(parsed.srcIp, fromHeader.srcIp)
        assertArrayEquals(parsed.dstIp, fromHeader.dstIp)
        assertTrue(parsed.dstIpText.isNotEmpty())
    }

    @Test
    fun `ipv4 options shift the transport header`() {
        val packet = buildIpv4TcpPacket(srcPort = 1111, dstPort = 22, flags = 0x02, ipOptionsBytes = 8)
        val header = IpHeaderView()
        assertTrue(TunPacketInspector.parseIpHeader(packet, packet.size, header))
        assertEquals(28, header.headerLength)
        assertEquals(1111, header.srcPort)
        assertEquals(22, header.dstPort)
        assertTrue(header.isTcpSyn)
    }

    @Test
    fun `malformed and truncated packets are rejected without touching the previous view`() {
        val good = buildIpv4TcpPacket(srcPort = 1234, dstPort = 80, flags = 0x02)
        val header = IpHeaderView()
        assertTrue(TunPacketInspector.parseIpHeader(good, good.size, header))

        // Truncated: shorter than the IP header it claims.
        assertFalse(TunPacketInspector.parseIpHeader(good, 10, header))
        assertFalse(header.isValid)
        assertEquals(0, header.protocol)
        assertEquals(0, header.dstPort)

        // Non-IP version.
        val bogus = good.copyOf()
        bogus[0] = 0x50
        val fresh = IpHeaderView()
        assertFalse(TunPacketInspector.parseIpHeader(bogus, bogus.size, fresh))
        assertNull(TunPacketInspector.parseIpPacket(bogus, bogus.size))

        // Total length larger than the bytes actually read.
        val lying = good.copyOf()
        lying[3] = (lying.size + 10).toByte()
        assertFalse(TunPacketInspector.parseIpHeader(lying, lying.size, fresh))
        assertNull(TunPacketInspector.parseIpPacket(lying, lying.size))
    }

    @Test
    fun `icmp and unknown protocols classify as silent drops`() {
        val udp = buildIpv4UdpPacket(dstPort = 443)
        val icmp = udp.copyOf()
        icmp[9] = TunPacketInspector.IPPROTO_ICMP.toByte()
        val header = IpHeaderView()
        assertTrue(TunPacketInspector.parseIpHeader(icmp, icmp.size, header))
        // Ports are not parsed for ICMP, exactly like the value object path.
        assertEquals(0, header.srcPort)
        assertEquals(0, header.dstPort)
        assertEquals(
            BlockedPacketAction.DROP_SILENTLY,
            PerAppFirewallEngine.classifySinkholePacket(
                TunPacketInspector.toParsedIpPacket(icmp, header)
            )
        )
    }

    @Test
    fun `classifier primitive form agrees with the value object form`() {
        val dns = buildIpv4UdpPacket(dstPort = 53)
        val quic = buildIpv4UdpPacket(dstPort = 443)
        val tcp = buildIpv4TcpPacket(srcPort = 51000, dstPort = 443, flags = 0x02)
        for (packet in listOf(dns, quic, tcp)) {
            val header = IpHeaderView()
            assertTrue(TunPacketInspector.parseIpHeader(packet, packet.size, header))
            assertEquals(
                PerAppFirewallEngine.classifySinkholePacket(
                    TunPacketInspector.parseIpPacket(packet, packet.size)!!
                ),
                PerAppFirewallEngine.classifySinkholePacket(header.protocol, header.dstPort)
            )
        }
    }

    @Test
    fun `parsed dns query does not alias the shared read buffer`() {
        // runDnsProxyLoop no longer copies each packet before parsing. That is only safe because the
        // parser copies everything it keeps: prove it by scribbling over the buffer afterwards.
        val buffer = ByteArray(512)
        val length = writeDnsQueryPacket(buffer, domain = "ads.example.com", dstPort = 53)
        val parsed = DnsPacketFilter.parseUdpDnsQuery(buffer, length)
        assertNotNull(parsed)
        assertEquals("ads.example.com", parsed!!.domain)

        java.util.Arrays.fill(buffer, 0xFF.toByte())
        assertEquals("ads.example.com", parsed.domain)
        assertTrue(parsed.dnsPayload.isNotEmpty())

        // The retained payload still describes the original query once rewrapped on its own.
        val rebuilt = ByteArray(28 + parsed.dnsPayload.size)
        writeIpv4UdpPacket(rebuilt, parsed.dnsPayload, dstPort = 53)
        assertEquals("ads.example.com", DnsPacketFilter.parseUdpDnsQuery(rebuilt, rebuilt.size)!!.domain)
    }

    // ---- packet builders --------------------------------------------------------------------

    private fun buildIpv4TcpPacket(
        srcIp: ByteArray = byteArrayOf(10, 1, 10, 1),
        dstIp: ByteArray = byteArrayOf(93.toByte(), 184.toByte(), 216.toByte(), 34),
        srcPort: Int,
        dstPort: Int,
        flags: Int,
        ipOptionsBytes: Int = 0
    ): ByteArray {
        val ihl = 20 + ipOptionsBytes
        val size = ihl + 20
        val packet = ByteArray(size)
        packet[0] = (0x45 or (ipOptionsBytes / 4)).toByte()
        packet[2] = (size ushr 8).toByte()
        packet[3] = size.toByte()
        packet[6] = 0x40
        packet[8] = 64
        packet[9] = TunPacketInspector.IPPROTO_TCP.toByte()
        System.arraycopy(srcIp, 0, packet, 12, 4)
        System.arraycopy(dstIp, 0, packet, 16, 4)
        val tcp = ihl
        packet[tcp] = (srcPort ushr 8).toByte()
        packet[tcp + 1] = srcPort.toByte()
        packet[tcp + 2] = (dstPort ushr 8).toByte()
        packet[tcp + 3] = dstPort.toByte()
        packet[tcp + 12] = 0x50
        packet[tcp + 13] = flags.toByte()
        return packet
    }

    private fun buildIpv4UdpPacket(
        srcPort: Int = 51234,
        dstPort: Int
    ): ByteArray {
        val size = 28
        val packet = ByteArray(size)
        packet[0] = 0x45
        packet[2] = 0
        packet[3] = size.toByte()
        packet[8] = 64
        packet[9] = TunPacketInspector.IPPROTO_UDP.toByte()
        packet[12] = 10; packet[13] = 1; packet[14] = 10; packet[15] = 1
        packet[16] = 1; packet[17] = 1; packet[18] = 1; packet[19] = 1
        packet[20] = (srcPort ushr 8).toByte()
        packet[21] = srcPort.toByte()
        packet[22] = (dstPort ushr 8).toByte()
        packet[23] = dstPort.toByte()
        packet[24] = 0
        packet[25] = 8
        return packet
    }

    private fun buildIpv6UdpPacket(dstPort: Int, payloadLength: Int): ByteArray {
        val size = 48 + payloadLength
        val packet = ByteArray(size)
        packet[0] = 0x60
        packet[4] = ((8 + payloadLength) ushr 8).toByte()
        packet[5] = (8 + payloadLength).toByte()
        packet[6] = TunPacketInspector.IPPROTO_UDP.toByte()
        packet[7] = 64
        packet[8] = 0xFD.toByte(); packet[23] = 1
        packet[24] = 0x20; packet[25] = 0x01; packet[39] = 0x88.toByte()
        packet[40] = 0x12; packet[41] = 0x34
        packet[42] = (dstPort ushr 8).toByte()
        packet[43] = dstPort.toByte()
        packet[44] = 0
        packet[45] = (8 + payloadLength).toByte()
        return packet
    }

    /** Writes an IPv4/UDP/53 DNS ``A`` query into [buffer] and returns the packet length. */
    private fun writeDnsQueryPacket(buffer: ByteArray, domain: String, dstPort: Int): Int {
        val labels = domain.split('.')
        val dnsLength = 12 + labels.sumOf { it.length + 1 } + 1 + 4
        val payload = ByteArray(dnsLength)
        payload[0] = 0x12; payload[1] = 0x34
        payload[2] = 0x01 // flags: recursion desired, query
        payload[5] = 1 // qdcount
        var pos = 12
        for (label in labels) {
            payload[pos] = label.length.toByte()
            pos++
            for (ch in label) payload[pos++] = ch.code.toByte()
        }
        payload[pos] = 0 // root label
        payload[pos + 2] = 1 // qtype A
        payload[pos + 4] = 1 // qclass IN
        val length = writeIpv4UdpPacket(buffer, payload, dstPort)
        return length
    }

    private fun writeIpv4UdpPacket(target: ByteArray, payload: ByteArray, dstPort: Int): Int {
        val size = 28 + payload.size
        target.fill(0)
        target[0] = 0x45
        target[2] = (size ushr 8).toByte()
        target[3] = size.toByte()
        target[8] = 64
        target[9] = TunPacketInspector.IPPROTO_UDP.toByte()
        target[12] = 10; target[13] = 1; target[14] = 10; target[15] = 1
        target[16] = 1; target[17] = 1; target[18] = 1; target[19] = 1
        target[20] = 0xC0.toByte(); target[21] = 0x0A.toByte()
        target[22] = (dstPort ushr 8).toByte()
        target[23] = dstPort.toByte()
        val udpLen = 8 + payload.size
        target[24] = (udpLen ushr 8).toByte()
        target[25] = udpLen.toByte()
        System.arraycopy(payload, 0, target, 28, payload.size)
        return size
    }
}
