package com.aistudio.netgate.testcenter.runtime

import com.aistudio.netgate.service.TunPacketInspector
import com.aistudio.netgate.service.dns.DnsRecordType
import java.io.ByteArrayOutputStream

/**
 * Deterministic byte builders for synthetic DNS and TLS ClientHello inputs.
 *
 * These builders only create inert packet bytes for the production parsers and inspectors.
 * They never open sockets, resolve names, or send traffic.
 */
internal object SyntheticPacketFixtures {

    fun buildDnsUdpQueryPacket(
        domain: String,
        qType: Int = DnsRecordType.A,
        isIpv6: Boolean = false,
        dstPort: Int = 53,
        txId: Int = 0x1234
    ): ByteArray {
        val dns = ByteArrayOutputStream()
        dns.write((txId ushr 8) and 0xFF)
        dns.write(txId and 0xFF)
        dns.write(0x01); dns.write(0x00) // RD
        dns.write(0x00); dns.write(0x01) // QDCOUNT
        dns.write(ByteArray(6))
        for (label in domain.split('.').filter { it.isNotEmpty() }) {
            val bytes = label.toByteArray(Charsets.US_ASCII)
            dns.write(bytes.size)
            dns.write(bytes)
        }
        dns.write(0x00)
        dns.write((qType ushr 8) and 0xFF); dns.write(qType and 0xFF)
        dns.write(0x00); dns.write(0x01) // IN
        val query = dns.toByteArray()

        val srcPort = 53535
        return if (isIpv6) {
            val header = 40
            val udpLen = 8 + query.size
            val packet = ByteArray(header + udpLen)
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
            // src 192.168.1.50, dst 10.1.10.2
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

    fun buildClientHello(
        host: String? = null,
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
                // ECH-like extension (0xfe0d) with no server_name extension.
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

    fun buildIpv4TcpPacket(
        payload: ByteArray,
        dstPort: Int = 443,
        srcPort: Int = 40000,
        fragmented: Boolean = false
    ): ByteArray {
        val tcpHeaderLen = 20
        val ipHeaderLen = 20
        val total = ipHeaderLen + tcpHeaderLen + payload.size
        val packet = ByteArray(total)
        packet[0] = 0x45
        packet[2] = (total ushr 8).toByte(); packet[3] = total.toByte()
        if (fragmented) packet[6] = 0x20 // More Fragments flag
        packet[8] = 64
        packet[9] = TunPacketInspector.IPPROTO_TCP.toByte()
        System.arraycopy(byteArrayOf(10, 0, 0, 1), 0, packet, 12, 4)
        System.arraycopy(byteArrayOf(93.toByte(), 184.toByte(), 216.toByte(), 34), 0, packet, 16, 4)
        val tcp = ipHeaderLen
        packet[tcp] = ((srcPort ushr 8) and 0xFF).toByte()
        packet[tcp + 1] = (srcPort and 0xFF).toByte()
        packet[tcp + 2] = (dstPort ushr 8).toByte(); packet[tcp + 3] = dstPort.toByte()
        packet[tcp + 12] = 0x50; packet[tcp + 13] = 0x02
        System.arraycopy(payload, 0, packet, tcp + tcpHeaderLen, payload.size)
        return packet
    }

    fun buildIpv4UdpPacket(protocol: Int = 17, dstPort: Int = 443): ByteArray {
        val payload = byteArrayOf(0x01, 0x02, 0x03, 0x04)
        val packet = ByteArray(20 + 8 + payload.size)
        packet[0] = 0x45
        packet[2] = 0; packet[3] = packet.size.toByte()
        packet[8] = 64
        packet[9] = protocol.toByte()
        System.arraycopy(byteArrayOf(10, 0, 0, 1), 0, packet, 12, 4)
        System.arraycopy(byteArrayOf(93.toByte(), 184.toByte(), 216.toByte(), 34), 0, packet, 16, 4)
        packet[20] = 0x9C.toByte(); packet[21] = 0x40
        packet[22] = (dstPort ushr 8).toByte(); packet[23] = dstPort.toByte()
        packet[24] = 0; packet[25] = (8 + payload.size).toByte()
        System.arraycopy(payload, 0, packet, 28, payload.size)
        return packet
    }
}
