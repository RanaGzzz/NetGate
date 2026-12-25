package com.aistudio.netgate

import com.aistudio.netgate.service.AdBlockMatcherSnapshot
import com.aistudio.netgate.service.TlsSniInspection
import com.aistudio.netgate.service.TlsSniInspectionStatus
import com.aistudio.netgate.service.TlsSniInspector
import com.aistudio.netgate.service.TunPacketInspector
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Phase 8.5.3 packet and parser boundary tests.
 *
 * These tests feed malformed, truncated, fragmented, and boundary-sized inputs to the
 * SNI inspector and assert that it fails open without throwing. They are JVM-only and
 * do not exercise Android TUN IO.
 */
class Phase853SniBoundaryTest {

    private val blockedDomains = setOf("ads.example.test")

    private fun isFailOpen(status: TlsSniInspectionStatus): Boolean =
        status != TlsSniInspectionStatus.BLOCKED

    // ---------------------------------------------------------------- truncated / invalid

    @Test
    fun `empty and short packets do not crash and fail open`() {
        for (len in 0..40) {
            val packet = ByteArray(40)
            val result = TlsSniInspector.inspectPacket(packet, len, blockedDomains = blockedDomains)
            assertTrue("len=$len must not block", isFailOpen(result.status))
            assertNull(TlsSniInspector.flowKey(packet, len))
        }
    }

    @Test
    fun `length larger than packet size is treated as invalid`() {
        val packet = ByteArray(10)
        val result = TlsSniInspector.inspectPacket(packet, 100, blockedDomains = blockedDomains)
        assertEquals(TlsSniInspectionStatus.UNSUPPORTED, result.status)
        assertNull(TlsSniInspector.flowKey(packet, 100))
    }

    @Test
    fun `invalid tcp data offset fails open`() {
        val hello = buildClientHello("ads.example.test")
        val packet = buildIpv4TcpPacket(hello, 443)
        // Corrupt TCP data offset to 0 (too small) and to 15 (too large).
        val ipHeaderLen = 20
        packet[ipHeaderLen + 12] = 0x00.toByte()
        val r0 = TlsSniInspector.inspectPacket(packet.copyOf(), packet.size, blockedDomains = blockedDomains)
        assertTrue(isFailOpen(r0.status))
        packet[ipHeaderLen + 12] = 0xF0.toByte()
        val r1 = TlsSniInspector.inspectPacket(packet.copyOf(), packet.size, blockedDomains = blockedDomains)
        assertTrue(isFailOpen(r1.status))
    }

    @Test
    fun `truncated ip packet fails open`() {
        val hello = buildClientHello("ads.example.test")
        val packet = buildIpv4TcpPacket(hello, 443)
        for (cut in 20 until packet.size) {
            val truncated = packet.copyOf(cut)
            val result = TlsSniInspector.inspectPacket(truncated, truncated.size, blockedDomains = blockedDomains)
            assertTrue("cut=$cut must not block", isFailOpen(result.status))
        }
    }

    // ---------------------------------------------------------------- TLS record / extension overflow

    @Test
    fun `tls record length mismatch does not crash`() {
        val hello = buildClientHello("ads.example.test")
        // Inflate the TLS record length field.
        val packet = buildIpv4TcpPacket(hello, 443)
        // TLS record length is at bytes ip(20)+tcp(20)+3,4 (0x16 0x03 0x01 lenHi lenLo)
        val tlsLenOffset = 20 + 20 + 3
        packet[tlsLenOffset] = 0x7F
        packet[tlsLenOffset + 1] = 0xFF.toByte()
        val result = TlsSniInspector.inspectPacket(packet, packet.size, blockedDomains = blockedDomains)
        assertNotNull(result)
    }

    @Test
    fun `clienthello extension length overflow fails open`() {
        val hello = buildClientHello("ads.example.test")
        // Corrupt the extensions total length to exceed available bytes.
        val packet = buildIpv4TcpPacket(hello, 443)
        // Find the extensions length field: search for the ClientHello body; simpler: corrupt last 4 bytes length by +0x1000
        // We'll just truncate the TLS payload by a few bytes to create an overflow condition.
        val truncated = packet.copyOf(packet.size - 5)
        val result = TlsSniInspector.inspectPacket(truncated, truncated.size, blockedDomains = blockedDomains)
        assertTrue(isFailOpen(result.status))
    }

    // ---------------------------------------------------------------- SNI hostname length boundaries

    @Test
    fun `sni hostname length boundaries do not crash`() {
        for (hostLen in listOf(1, 2, 253, 255)) {
            val host = "a".repeat(hostLen) + ".example.test"
            val hello = buildClientHello(host)
            val packet = buildIpv4TcpPacket(hello, 443)
            val result = TlsSniInspector.inspectPacket(packet, packet.size, blockedDomains = setOf(host))
            // A valid-length host should be parsed (may be allowed or blocked depending on rules).
            assertNotNull(result)
        }
        // Over-long hostname (256+) must not crash.
        val longHost = "a".repeat(260) + ".example.test"
        val longHello = buildClientHello(longHost)
        val longPacket = buildIpv4TcpPacket(longHello, 443)
        val longResult = TlsSniInspector.inspectPacket(longPacket, longPacket.size, blockedDomains = blockedDomains)
        assertTrue(isFailOpen(longResult.status))
    }

    @Test
    fun `zero length sni entry fails open`() {
        // Build a ClientHello with an SNI entry whose hostname length is 0.
        val hello = buildClientHelloWithZeroSni()
        val packet = buildIpv4TcpPacket(hello, 443)
        val result = TlsSniInspector.inspectPacket(packet, packet.size, blockedDomains = blockedDomains)
        assertTrue(isFailOpen(result.status))
    }

    // ---------------------------------------------------------------- multiple SNI entries

    @Test
    fun `multiple sni entries are parsed without crash`() {
        val hello = buildClientHelloMultiSni(listOf("allowed.example.test", "ads.example.test"))
        val packet = buildIpv4TcpPacket(hello, 443)
        val result = TlsSniInspector.inspectPacket(packet, packet.size, blockedDomains = blockedDomains)
        // Must not crash; host should be one of the entries.
        assertNotNull(result)
        assertTrue(result.host == null || result.host in listOf("allowed.example.test", "ads.example.test"))
    }

    // ---------------------------------------------------------------- fragmentation

    @Test
    fun `ipv4 fragmented packet fails open`() {
        val hello = buildClientHello("ads.example.test")
        val packet = buildIpv4TcpPacket(hello, 443)
        // Set MF bit.
        packet[6] = (packet[6].toInt() or 0x20).toByte()
        val r1 = TlsSniInspector.inspectPacket(packet.copyOf(), packet.size, blockedDomains = blockedDomains)
        assertEquals(TlsSniInspectionStatus.UNSUPPORTED, r1.status)
        // Set fragment offset.
        val packet2 = buildIpv4TcpPacket(hello, 443)
        packet2[6] = 0x00.toByte()
        packet2[7] = 0x08.toByte() // offset 1 (in 8-byte units) -> 8
        val r2 = TlsSniInspector.inspectPacket(packet2, packet2.size, blockedDomains = blockedDomains)
        assertEquals(TlsSniInspectionStatus.UNSUPPORTED, r2.status)
    }

    @Test
    fun `ipv6 packet is parsed when valid tcp tls`() {
        val hello = buildClientHello("ads.example.test")
        val packet = buildIpv6TcpPacket(hello, 443)
        val result = TlsSniInspector.inspectPacket(packet, packet.size, blockedDomains = blockedDomains)
        // IPv6 is supported for non-fragmented packets.
        assertTrue(result.status == TlsSniInspectionStatus.BLOCKED || result.status == TlsSniInspectionStatus.ALLOWED ||
            result.status == TlsSniInspectionStatus.NO_SNI || result.status == TlsSniInspectionStatus.NOT_TLS)
    }

    @Test
    fun `ipv6 blocked sni returns blocked`() {
        val hello = buildClientHello("ads.example.test")
        val packet = buildIpv6TcpPacket(hello, 443)
        val result = TlsSniInspector.inspectPacket(packet, packet.size, blockedDomains = blockedDomains)
        assertEquals(TlsSniInspectionStatus.BLOCKED, result.status)
    }

    @Test
    fun `ipv6 flow key is non null and distinct from ipv4`() {
        val hello = buildClientHello("ads.example.test")
        val v6 = buildIpv6TcpPacket(hello, 443)
        val key = TlsSniInspector.flowKey(v6, v6.size)
        assertNotNull(key)
        val v4 = buildIpv4TcpPacket(hello, 443)
        val v4key = TlsSniInspector.flowKey(v4, v4.size)
        assertNotNull(v4key)
        assertFalse(key == v4key)
    }

    @Test
    fun `ipv6 extension header next-header is unsupported fail open`() {
        // Build an IPv6 packet whose next header is an extension header (43 = routing).
        val hello = buildClientHello("ads.example.test")
        val packet = buildIpv6TcpPacket(hello, 443)
        packet[6] = 43.toByte() // next header = routing extension
        val result = TlsSniInspector.inspectPacket(packet, packet.size, blockedDomains = blockedDomains)
        assertTrue(isFailOpen(result.status))
    }

    @Test
    fun `ipv6 fragmented packet fails open`() {
        // IPv6 fragment header has next header 44.
        val hello = buildClientHello("ads.example.test")
        val packet = buildIpv6TcpPacket(hello, 443)
        packet[6] = 44.toByte() // fragment header
        val result = TlsSniInspector.inspectPacket(packet, packet.size, blockedDomains = blockedDomains)
        assertTrue(isFailOpen(result.status))
    }

    // ---------------------------------------------------------------- non-TLS / UDP

    @Test
    fun `udp packet fails open as unsupported`() {
        val packet = buildUdpPacket(byteArrayOf(0x16, 0x03, 0x01))
        val result = TlsSniInspector.inspectPacket(packet, packet.size, blockedDomains = blockedDomains)
        assertEquals(TlsSniInspectionStatus.UNSUPPORTED, result.status)
    }

    @Test
    fun `ordinary tcp non tls returns not_tls`() {
        val packet = buildIpv4TcpPacket(ByteArray(100) { 'A'.code.toByte() }, 443)
        val result = TlsSniInspector.inspectPacket(packet, packet.size, blockedDomains = blockedDomains)
        assertEquals(TlsSniInspectionStatus.NOT_TLS, result.status)
    }

    // ---------------------------------------------------------------- helpers

    private fun buildClientHello(host: String, includeSni: Boolean = true): ByteArray {
        // Reuse the cost-test style builder (minimal).
        val hostBytes = host.toByteArray(Charsets.US_ASCII)
        val sniExtData = if (includeSni) {
            val sniEntryLen = 1 + 2 + hostBytes.size
            java.io.ByteArrayOutputStream().apply {
                write((sniEntryLen shr 8) and 0xFF)
                write(sniEntryLen and 0xFF)
                write(0x00)
                write((hostBytes.size shr 8) and 0xFF)
                write(hostBytes.size and 0xFF)
                write(hostBytes)
            }.toByteArray()
        } else {
            ByteArray(0)
        }
        val extensions = if (includeSni) {
            java.io.ByteArrayOutputStream().apply {
                write(0x00); write(0x00)
                write((sniExtData.size shr 8) and 0xFF)
                write(sniExtData.size and 0xFF)
                write(sniExtData)
            }.toByteArray()
        } else {
            ByteArray(0)
        }
        val body = java.io.ByteArrayOutputStream().apply {
            write(0x03); write(0x03)
            repeat(32) { write(0x11) }
            write(0x00)
            write(0x00); write(0x02); write(0x13); write(0x01)
            write(0x01); write(0x00)
            if (includeSni) {
                write((extensions.size shr 8) and 0xFF)
                write(extensions.size and 0xFF)
                write(extensions)
            } else {
                write(0x00); write(0x00)
            }
        }.toByteArray()
        val handshake = java.io.ByteArrayOutputStream().apply {
            write(0x01)
            write((body.size shr 16) and 0xFF)
            write((body.size shr 8) and 0xFF)
            write(body.size and 0xFF)
            write(body)
        }.toByteArray()
        return java.io.ByteArrayOutputStream().apply {
            write(0x16); write(0x03); write(0x01)
            write((handshake.size shr 8) and 0xFF)
            write(handshake.size and 0xFF)
            write(handshake)
        }.toByteArray()
    }

    private fun buildClientHelloWithZeroSni(): ByteArray {
        // SNI extension with an entry whose hostname length is 0.
        val sniEntry = byteArrayOf(0x00, 0x00, 0x00, 0x00, 0x00) // type 0, len 0? actually type(1)+len(2)+hostlen(2) with 0
        // Build a minimal extension: SNI type 0x0000, length covering sniEntry
        val extData = sniEntry
        val extension = java.io.ByteArrayOutputStream().apply {
            write(0x00); write(0x00)
            write((extData.size shr 8) and 0xFF)
            write(extData.size and 0xFF)
            write(extData)
        }.toByteArray()
        val body = java.io.ByteArrayOutputStream().apply {
            write(0x03); write(0x03)
            repeat(32) { write(0x11) }
            write(0x00)
            write(0x00); write(0x02); write(0x13); write(0x01)
            write(0x01); write(0x00)
            write((extension.size shr 8) and 0xFF)
            write(extension.size and 0xFF)
            write(extension)
        }.toByteArray()
        val handshake = java.io.ByteArrayOutputStream().apply {
            write(0x01)
            write((body.size shr 16) and 0xFF)
            write((body.size shr 8) and 0xFF)
            write(body.size and 0xFF)
            write(body)
        }.toByteArray()
        return java.io.ByteArrayOutputStream().apply {
            write(0x16); write(0x03); write(0x01)
            write((handshake.size shr 8) and 0xFF)
            write(handshake.size and 0xFF)
            write(handshake)
        }.toByteArray()
    }

    private fun buildClientHelloMultiSni(hosts: List<String>): ByteArray {
        // Build SNI extension containing multiple entries.
        val sniEntries = java.io.ByteArrayOutputStream()
        for (h in hosts) {
            val hb = h.toByteArray(Charsets.US_ASCII)
            sniEntries.write(0x00)
            sniEntries.write((hb.size shr 8) and 0xFF)
            sniEntries.write(hb.size and 0xFF)
            sniEntries.write(hb)
        }
        val entriesBytes = sniEntries.toByteArray()
        // SNI list: 2-byte total length + entries
        val sniList = java.io.ByteArrayOutputStream().apply {
            write((entriesBytes.size shr 8) and 0xFF)
            write(entriesBytes.size and 0xFF)
            write(entriesBytes)
        }.toByteArray()
        val extData = sniList
        val extension = java.io.ByteArrayOutputStream().apply {
            write(0x00); write(0x00)
            write((extData.size shr 8) and 0xFF)
            write(extData.size and 0xFF)
            write(extData)
        }.toByteArray()
        val body = java.io.ByteArrayOutputStream().apply {
            write(0x03); write(0x03)
            repeat(32) { write(0x11) }
            write(0x00)
            write(0x00); write(0x02); write(0x13); write(0x01)
            write(0x01); write(0x00)
            write((extension.size shr 8) and 0xFF)
            write(extension.size and 0xFF)
            write(extension)
        }.toByteArray()
        val handshake = java.io.ByteArrayOutputStream().apply {
            write(0x01)
            write((body.size shr 16) and 0xFF)
            write((body.size shr 8) and 0xFF)
            write(body.size and 0xFF)
            write(body)
        }.toByteArray()
        return java.io.ByteArrayOutputStream().apply {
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
        packet[9] = 6.toByte()
        packet[12] = 10.toByte(); packet[13] = 0.toByte(); packet[14] = 0.toByte(); packet[15] = 1.toByte()
        packet[16] = 93.toByte(); packet[17] = 184.toByte(); packet[18] = 216.toByte(); packet[19] = 34.toByte()
        val ip = 20
        packet[ip] = 10.toByte(); packet[ip + 1] = 0.toByte()
        packet[ip + 2] = (40000 shr 8).toByte(); packet[ip + 3] = 40000.toByte()
        packet[ip + 4] = (dstPort shr 8).toByte(); packet[ip + 5] = dstPort.toByte()
        packet[ip + 12] = 0x50.toByte(); packet[ip + 13] = 0x02.toByte()
        System.arraycopy(payload, 0, packet, ip + 20, payload.size)
        return packet
    }

    private fun buildIpv6TcpPacket(payload: ByteArray, dstPort: Int): ByteArray {
        val total = 40 + 20 + payload.size
        val packet = ByteArray(total)
        packet[0] = 0x60
        val payloadLength = total - 40
        packet[4] = (payloadLength shr 8).toByte()
        packet[5] = (payloadLength and 0xFF).toByte()
        packet[6] = 6.toByte() // TCP
        packet[7] = 64
        for (i in 0 until 16) packet[8 + i] = 0x20.toByte()
        for (i in 0 until 16) packet[24 + i] = 0x26.toByte()
        val tcp = 40
        packet[tcp] = (40000 shr 8).toByte(); packet[tcp + 1] = 40000.toByte()
        packet[tcp + 2] = (dstPort shr 8).toByte(); packet[tcp + 3] = dstPort.toByte()
        packet[tcp + 12] = 0x50.toByte(); packet[tcp + 13] = 0x02.toByte()
        System.arraycopy(payload, 0, packet, tcp + 20, payload.size)
        return packet
    }

    private fun buildUdpPacket(payload: ByteArray): ByteArray {
        val total = 20 + 8 + payload.size
        val packet = ByteArray(total)
        packet[0] = 0x45
        packet[2] = (total shr 8).toByte()
        packet[3] = (total and 0xFF).toByte()
        packet[9] = 17.toByte()
        packet[12] = 10.toByte(); packet[13] = 0.toByte(); packet[14] = 0.toByte(); packet[15] = 1.toByte()
        packet[16] = 93.toByte(); packet[17] = 184.toByte(); packet[18] = 216.toByte(); packet[19] = 34.toByte()
        val ip = 20
        packet[ip] = 0x00; packet[ip + 1] = 0x35
        packet[ip + 2] = 0x00; packet[ip + 3] = 0x35
        packet[ip + 4] = ((8 + payload.size) shr 8).toByte()
        packet[ip + 5] = (8 + payload.size).toByte()
        System.arraycopy(payload, 0, packet, ip + 8, payload.size)
        return packet
    }
}
