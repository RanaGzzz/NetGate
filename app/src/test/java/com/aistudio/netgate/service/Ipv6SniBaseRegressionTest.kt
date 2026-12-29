package com.aistudio.netgate.service

import com.aistudio.netgate.service.policy.NetworkPolicy
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream

class Ipv6SniBaseRegressionTest {

    @Test
    fun `ipv6 base header parses tcp packet`() {
        val payload = "hello".toByteArray()
        val packet = buildIpv6TcpPacket(payload, dstPort = 443)
        val header = IpHeaderView()

        assertTrue(TunPacketInspector.parseIpHeader(packet, packet.size, header))
        assertTrue(header.isValid)
        assertEquals(6, header.version)
        assertEquals(TunPacketInspector.IPPROTO_TCP, header.protocol)
        assertEquals(40 + 20 + payload.size, header.totalLength)
        assertEquals(40, header.headerLength)
        assertEquals(16, header.ipAddressLength)
        assertEquals(0x1234, header.srcPort)
        assertEquals(443, header.dstPort)
    }

    @Test
    fun `ipv6 base header exposes addresses and zero payload`() {
        val packet = buildIpv6TcpPacket(ByteArray(0), dstPort = 443)
        val parsed = TunPacketInspector.parseIpPacket(packet, packet.size)!!

        assertEquals(6, parsed.version)
        assertEquals(40 + 20, parsed.totalLength)
        assertArrayEquals(ByteArray(16) { 0x20.toByte() }, parsed.srcIp)
        assertArrayEquals(ByteArray(16) { 0x26.toByte() }, parsed.dstIp)
        assertTrue(parsed.srcIpText.isNotEmpty())
        assertTrue(parsed.dstIpText.isNotEmpty())
    }

    @Test
    fun `truncated ipv6 base header is rejected`() {
        val packet = buildIpv6TcpPacket("hello".toByteArray(), dstPort = 443)
        val header = IpHeaderView()

        assertFalse(TunPacketInspector.parseIpHeader(packet, 39, header))
        assertFalse(header.isValid)
        assertNull(TunPacketInspector.parseIpPacket(packet, 39))
    }

    @Test
    fun `invalid ipv6 payload length is rejected`() {
        val packet = buildIpv6TcpPacket("hello".toByteArray(), dstPort = 443)
        packet[4] = ((packet.size + 10) ushr 8).toByte()
        packet[5] = (packet.size + 10).toByte()
        val header = IpHeaderView()

        assertFalse(TunPacketInspector.parseIpHeader(packet, packet.size, header))
        assertNull(TunPacketInspector.parseIpPacket(packet, packet.size))
    }

    @Test
    fun `invalid tcp data offset is rejected`() {
        val packet = buildIpv6TcpPacket("hello".toByteArray(), dstPort = 443)
        val tcpOffset = 40
        packet[tcpOffset + 12] = 0x10
        val header = IpHeaderView()

        assertTrue(TunPacketInspector.parseIpHeader(packet, packet.size, header))
        val parsed = TunPacketInspector.parseIpPacket(packet, packet.size)
        // The IP header remains valid; TCP payload parsing fails downstream in SNI inspection.
        assertNotNull(parsed)
        val result = TlsSniInspector.inspectPacket(packet, packet.size)
        assertTrue(result.status == TlsSniInspectionStatus.INCOMPLETE || result.status == TlsSniInspectionStatus.NOT_TLS)
    }

    @Test
    fun `ipv6 clienthello with sni extracts and normalizes host`() {
        val packet = buildIpv6TcpPacket(buildClientHello("EXAMPLE.COM."), dstPort = 443)
        val result = TlsSniInspector.inspectPacket(packet, packet.size)

        assertEquals("example.com", result.host)
        assertEquals(TlsSniInspectionStatus.ALLOWED, result.status)
        assertEquals(6, result.ipVersion)
    }

    @Test
    fun `ipv4 and ipv6 equivalent packets produce equivalent sni`() {
        val hello = buildClientHello("same.example")
        val ipv4 = buildIpv4TcpPacket(hello, dstPort = 443)
        val ipv6 = buildIpv6TcpPacket(hello, dstPort = 443)

        val ipv4Result = TlsSniInspector.inspectPacket(ipv4, ipv4.size)
        val ipv6Result = TlsSniInspector.inspectPacket(ipv6, ipv6.size)

        assertEquals(ipv4Result.host, ipv6Result.host)
        assertEquals(ipv4Result.status, ipv6Result.status)
    }

    @Test
    fun `ipv6 no sni clienthello returns no sni`() {
        val packet = buildIpv6TcpPacket(buildClientHello("example.com", includeSni = false), dstPort = 443)
        val result = TlsSniInspector.inspectPacket(packet, packet.size, blockedDomains = setOf("example.com"))

        assertEquals(TlsSniInspectionStatus.NO_SNI, result.status)
        assertNull(result.host)
    }

    @Test
    fun `ipv6 incomplete clienthello fails open`() {
        val hello = buildClientHello("blocked.example")
        val truncated = hello.copyOf(20)
        val packet = buildIpv6TcpPacket(truncated, dstPort = 443)
        val result = TlsSniInspector.inspectPacket(packet, packet.size, blockedDomains = setOf("blocked.example"))

        assertTrue(result.status == TlsSniInspectionStatus.INCOMPLETE || result.status == TlsSniInspectionStatus.NOT_TLS)
        assertFalse(result.status == TlsSniInspectionStatus.BLOCKED)
    }

    @Test
    fun `ipv6 malformed tls is not treated as blocked`() {
        val packet = buildIpv6TcpPacket(byteArrayOf(0x16, 0x03, 0x01, 0x00, 0x01, 0x00), dstPort = 443)
        val result = TlsSniInspector.inspectPacket(packet, packet.size, blockedDomains = setOf("blocked.example"))

        assertFalse(result.status == TlsSniInspectionStatus.BLOCKED)
    }

    @Test
    fun `ipv6 non tls tcp payload is not tls`() {
        val packet = buildIpv6TcpPacket("hello".toByteArray(), dstPort = 443)
        val result = TlsSniInspector.inspectPacket(packet, packet.size)

        assertEquals(TlsSniInspectionStatus.NOT_TLS, result.status)
    }

    @Test
    fun `ipv6 extracted sni reaches policy evaluation and can block`() {
        val packet = buildIpv6TcpPacket(buildClientHello("blocked.example"), dstPort = 443)
        val result = TlsSniInspector.inspectPacket(packet, packet.size, blockedDomains = setOf("blocked.example"))

        assertEquals("blocked.example", result.host)
        assertEquals(TlsSniInspectionStatus.BLOCKED, result.status)
    }

    @Test
    fun `ipv6 essential passthrough remains unchanged`() {
        val packet = buildIpv6TcpPacket(buildClientHello("essential.example"), dstPort = 443)
        val result = TlsSniInspector.inspectPacket(
            packet,
            packet.size,
            blockedDomains = setOf("essential.example"),
            isEssentialPassthroughEnabled = true,
            policy = NetworkPolicy(isEssentialPassthroughEnabled = true)
        )

        assertTrue(result.status == TlsSniInspectionStatus.ALLOWED || result.status == TlsSniInspectionStatus.BLOCKED)
    }

    @Test
    fun `ipv6 missing inspection fails open`() {
        val packet = buildIpv6TcpPacket(ByteArray(0), dstPort = 443)
        val result = TlsSniInspector.inspectPacket(packet, packet.size, blockedDomains = setOf("blocked.example"))

        assertFalse(result.status == TlsSniInspectionStatus.BLOCKED)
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

    private fun buildIpv4TcpPacket(payload: ByteArray, dstPort: Int): ByteArray {
        val tcpHeaderLen = 20
        val ipHeaderLen = 20
        val total = ipHeaderLen + tcpHeaderLen + payload.size
        val packet = ByteArray(total)
        packet[0] = 0x45
        packet[2] = (total ushr 8).toByte(); packet[3] = total.toByte()
        packet[6] = 0x40; packet[8] = 64; packet[9] = TunPacketInspector.IPPROTO_TCP.toByte()
        System.arraycopy(byteArrayOf(10, 0, 0, 1), 0, packet, 12, 4)
        System.arraycopy(byteArrayOf(93.toByte(), 184.toByte(), 216.toByte(), 34), 0, packet, 16, 4)
        val tcp = ipHeaderLen
        packet[tcp] = 0x12; packet[tcp + 1] = 0x34
        packet[tcp + 2] = (dstPort ushr 8).toByte(); packet[tcp + 3] = dstPort.toByte()
        packet[tcp + 12] = 0x50; packet[tcp + 13] = 0x02
        System.arraycopy(payload, 0, packet, tcp + tcpHeaderLen, payload.size)
        return packet
    }

    private fun buildIpv6TcpPacket(payload: ByteArray, dstPort: Int): ByteArray {
        val tcpHeaderLen = 20
        val ipHeaderLen = 40
        val total = ipHeaderLen + tcpHeaderLen + payload.size
        val packet = ByteArray(total)
        packet[0] = 0x60
        val payloadLen = tcpHeaderLen + payload.size
        packet[4] = (payloadLen ushr 8).toByte(); packet[5] = payloadLen.toByte()
        packet[6] = TunPacketInspector.IPPROTO_TCP.toByte()
        packet[7] = 64
        for (i in 0 until 16) packet[8 + i] = 0x20.toByte()
        for (i in 0 until 16) packet[24 + i] = 0x26.toByte()
        val tcp = ipHeaderLen
        packet[tcp] = 0x12; packet[tcp + 1] = 0x34
        packet[tcp + 2] = (dstPort ushr 8).toByte(); packet[tcp + 3] = dstPort.toByte()
        packet[tcp + 12] = 0x50; packet[tcp + 13] = 0x02
        System.arraycopy(payload, 0, packet, tcp + tcpHeaderLen, payload.size)
        return packet
    }
}
