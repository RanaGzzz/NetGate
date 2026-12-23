package com.aistudio.netgate.service

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream

class TlsSniInspectionTest {

    @Test
    fun `ipv4 tls clienthello with blocked sni is blocked`() {
        val packet = buildIpv4TcpPacket(buildClientHello("ads.tracker.example"), dstPort = 443)
        val result = TlsSniInspector.inspectPacket(packet, packet.size, blockedDomains = setOf("ads.tracker.example"))
        assertEquals("ads.tracker.example", result.host)
        assertEquals(TlsSniInspectionStatus.BLOCKED, result.status)
        assertEquals(4, result.ipVersion)
    }

    @Test
    fun `ipv6 tls clienthello with allowed sni is allowed`() {
        val packet = buildIpv6TcpPacket(buildClientHello("example.com"), dstPort = 443)
        val result = TlsSniInspector.inspectPacket(packet, packet.size)
        assertEquals("example.com", result.host)
        assertEquals(TlsSniInspectionStatus.ALLOWED, result.status)
        assertEquals(6, result.ipVersion)
    }

    @Test
    fun `missing sni is not blocked`() {
        val packet = buildIpv4TcpPacket(buildClientHello("example.com", includeSni = false), dstPort = 443)
        val result = TlsSniInspector.inspectPacket(packet, packet.size, blockedDomains = setOf("example.com"))
        assertEquals(TlsSniInspectionStatus.NO_SNI, result.status)
        assertNull(result.host)
    }

    @Test
    fun `non tls tcp traffic is not treated as tls`() {
        val packet = buildIpv4TcpPacket("hello".toByteArray(), dstPort = 443)
        val result = TlsSniInspector.inspectPacket(packet, packet.size)
        assertEquals(TlsSniInspectionStatus.NOT_TLS, result.status)
    }

    @Test
    fun `incomplete clienthello is not blocked`() {
        val hello = buildClientHello("ads.tracker.example")
        val truncated = hello.copyOf(20)
        val packet = buildIpv4TcpPacket(truncated, dstPort = 443)
        val result = TlsSniInspector.inspectPacket(packet, packet.size, blockedDomains = setOf("ads.tracker.example"))
        assertTrue(result.status == TlsSniInspectionStatus.INCOMPLETE || result.status == TlsSniInspectionStatus.NOT_TLS)
    }

    @Test
    fun `exception domain is allowed even when blocked`() {
        val packet = buildIpv4TcpPacket(buildClientHello("allowed.example"), dstPort = 443)
        val result = TlsSniInspector.inspectPacket(
            packet,
            packet.size,
            blockedDomains = setOf("allowed.example"),
            exceptionDomains = setOf("allowed.example")
        )
        assertEquals(TlsSniInspectionStatus.ALLOWED, result.status)
    }

    @Test
    fun `duplicate diagnostics are suppressed`() {
        val packet = buildIpv4TcpPacket(buildClientHello("ads.tracker.example"), dstPort = 443)
        val inspection = TlsSniInspector.inspectPacket(packet, packet.size, blockedDomains = setOf("ads.tracker.example"))
        val key = TlsSniInspector.flowKey(packet, packet.size)!!
        assertTrue(TlsSniInspector.shouldEmitDiagnostic(key, inspection))
        TlsSniInspector.recordFlow(key, inspection)
        assertFalse(TlsSniInspector.shouldEmitDiagnostic(key, inspection))
    }

    @Test
    fun `flow state is bounded and expires`() {
        TlsSniInspector.clearFlowStates()
        for (i in 0 until 1030) {
            val key = TlsSniFlowKey("10.0.0.1", "93.184.216.34", 40000 + i, 443)
            val inspection = TlsSniInspection("host$i.example", TlsSniInspectionStatus.ALLOWED)
            TlsSniInspector.recordFlow(key, inspection, nowMillis = 1000L)
        }
        assertTrue(TlsSniInspector.flowStateCount() <= TlsSniInspector.MAX_FLOW_STATES)
        TlsSniInspector.expireFlows(nowMillis = 1000L + TlsSniInspector.FLOW_EXPIRY_MILLIS + 1)
        assertEquals(0, TlsSniInspector.flowStateCount())
    }

    @Test
    fun `dns packet filter delegates tls sni inspection`() {
        val packet = buildIpv4TcpPacket(buildClientHello("ads.tracker.example"), dstPort = 443)
        val result = DnsPacketFilter.inspectTlsSniPacket(packet, packet.size, setOf("ads.tracker.example"))
        assertEquals(TlsSniInspectionStatus.BLOCKED, result.status)
        assertEquals("ads.tracker.example", DnsPacketFilter.extractTlsSniHostname(packet, packet.size))
    }

    // ---- helpers ---------------------------------------------------------------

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
