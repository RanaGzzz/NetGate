package com.aistudio.netgate.service

import java.net.InetAddress

data class ParsedIpPacket(
    val version: Int,
    val protocol: Int,
    val protocolName: String,
    val srcIp: ByteArray,
    val dstIp: ByteArray,
    val srcIpText: String,
    val dstIpText: String,
    val srcPort: Int,
    val dstPort: Int,
    val isTcpSyn: Boolean,
    val totalLength: Int
)

/**
 * Reusable, mutable header view for the TUN read loops.
 *
 * A [ParsedIpPacket] is a value object for logging and for the rare rejection paths: it copies both
 * addresses and formats them as text. The read loops run for *every* packet of the tunnel (in
 * global Wi-Fi lock mode that is all device traffic), and they only need the protocol and the ports
 * to decide what to do, so they parse into one instance of this view that is reused across packets.
 * Nothing here allocates.
 */
class IpHeaderView internal constructor() {

    /** False until the first successful [TunPacketInspector.parseIpHeader] on this instance. */
    var isValid: Boolean = false
        internal set

    var version: Int = 0
        internal set
    var protocol: Int = 0
        internal set
    var headerLength: Int = 0
        internal set
    var totalLength: Int = 0
        internal set
    var srcPort: Int = 0
        internal set
    var dstPort: Int = 0
        internal set
    var isTcpSyn: Boolean = false
        internal set

    /** Offset of the source address inside the packet buffer, and its length (4 or 16). */
    var srcIpOffset: Int = 0
        internal set
    var dstIpOffset: Int = 0
        internal set
    var ipAddressLength: Int = 0
        internal set

    internal fun reset() {
        isValid = false
        version = 0
        protocol = 0
        headerLength = 0
        totalLength = 0
        srcPort = 0
        dstPort = 0
        isTcpSyn = false
        srcIpOffset = 0
        dstIpOffset = 0
        ipAddressLength = 0
    }
}

/**
 * Pure IPv4 / IPv6 packet header inspector for packets read from [android.net.VpnService]'s TUN
 * interface descriptor. Enables immediate TCP RST rejection, DNS NXDOMAIN synthesis, and per-app
 * firewall telemetry without corrupting packet framing.
 *
 * The read loops use [parseIpHeader] with a reused [IpHeaderView] (no allocation per packet) and
 * only materialise a [ParsedIpPacket] for packets that are actually rejected or logged.
 */
object TunPacketInspector {

    const val IPPROTO_ICMP = 1
    const val IPPROTO_TCP = 6
    const val IPPROTO_UDP = 17
    const val IPPROTO_ICMPV6 = 58

    /** Allocating convenience wrapper; allocates one [IpHeaderView] and one [ParsedIpPacket]. */
    fun parseIpPacket(packet: ByteArray, length: Int): ParsedIpPacket? {
        val header = IpHeaderView()
        if (!parseIpHeader(packet, length, header)) return null
        return toParsedIpPacket(packet, header)
    }

    /**
     * Parses the IP (+ transport) header into [out] without allocating. Returns false for
     * truncated, malformed or non-IP packets, leaving [IpHeaderView.isValid] false.
     *
     * Validation is identical to [parseIpPacket]; only the address copying and text formatting are
     * deferred to [toParsedIpPacket].
     */
    fun parseIpHeader(packet: ByteArray, length: Int, out: IpHeaderView): Boolean {
        out.reset()
        if (length < 20 || packet.size < length) return false
        val version = (packet[0].toInt() ushr 4) and 0x0F

        val ipHeaderLen: Int
        val totalLen: Int
        val protocol: Int
        val srcIpOffset: Int
        val dstIpOffset: Int
        val addressLength: Int

        when (version) {
            4 -> {
                val ihl = (packet[0].toInt() and 0x0F) * 4
                if (ihl < 20 || ihl > length) return false
                totalLen = ((packet[2].toInt() and 0xFF) shl 8) or (packet[3].toInt() and 0xFF)
                if (totalLen < ihl || totalLen > length) return false
                protocol = packet[9].toInt() and 0xFF
                ipHeaderLen = ihl
                srcIpOffset = 12
                dstIpOffset = 16
                addressLength = 4
            }
            6 -> {
                if (length < 40) return false
                ipHeaderLen = 40
                val payloadLen = ((packet[4].toInt() and 0xFF) shl 8) or (packet[5].toInt() and 0xFF)
                totalLen = ipHeaderLen + payloadLen
                if (payloadLen < 0 || totalLen > length) return false
                protocol = packet[6].toInt() and 0xFF
                srcIpOffset = 8
                dstIpOffset = 24
                addressLength = 16
            }
            else -> return false
        }

        var srcPort = 0
        var dstPort = 0
        var isTcpSyn = false

        when (protocol) {
            IPPROTO_TCP -> {
                if (ipHeaderLen + 14 <= totalLen) {
                    srcPort = ((packet[ipHeaderLen].toInt() and 0xFF) shl 8) or
                        (packet[ipHeaderLen + 1].toInt() and 0xFF)
                    dstPort = ((packet[ipHeaderLen + 2].toInt() and 0xFF) shl 8) or
                        (packet[ipHeaderLen + 3].toInt() and 0xFF)
                    val tcpFlags = packet[ipHeaderLen + 13].toInt() and 0xFF
                    isTcpSyn = (tcpFlags and 0x02) != 0 && (tcpFlags and 0x04) == 0
                }
            }
            IPPROTO_UDP -> {
                if (ipHeaderLen + 8 <= totalLen) {
                    srcPort = ((packet[ipHeaderLen].toInt() and 0xFF) shl 8) or
                        (packet[ipHeaderLen + 1].toInt() and 0xFF)
                    dstPort = ((packet[ipHeaderLen + 2].toInt() and 0xFF) shl 8) or
                        (packet[ipHeaderLen + 3].toInt() and 0xFF)
                }
            }
        }

        out.version = version
        out.protocol = protocol
        out.headerLength = ipHeaderLen
        out.totalLength = totalLen
        out.srcPort = srcPort
        out.dstPort = dstPort
        out.isTcpSyn = isTcpSyn
        out.srcIpOffset = srcIpOffset
        out.dstIpOffset = dstIpOffset
        out.ipAddressLength = addressLength
        out.isValid = true
        return true
    }

    /**
     * Materialises the value object from a parsed view. This is the only allocating step, and the
     * read loops call it only for packets that get rejected or logged.
     */
    fun toParsedIpPacket(packet: ByteArray, header: IpHeaderView): ParsedIpPacket {
        val srcIp = packet.copyOfRange(header.srcIpOffset, header.srcIpOffset + header.ipAddressLength)
        val dstIp = packet.copyOfRange(header.dstIpOffset, header.dstIpOffset + header.ipAddressLength)
        val protocolName = protocolName(header.protocol)
        val srcIpText = runCatching { InetAddress.getByAddress(srcIp).hostAddress }.getOrNull().orEmpty()
        val dstIpText = runCatching { InetAddress.getByAddress(dstIp).hostAddress }.getOrNull().orEmpty()
        return ParsedIpPacket(
            version = header.version,
            protocol = header.protocol,
            protocolName = protocolName,
            srcIp = srcIp,
            dstIp = dstIp,
            srcIpText = srcIpText,
            dstIpText = dstIpText,
            srcPort = header.srcPort,
            dstPort = header.dstPort,
            isTcpSyn = header.isTcpSyn,
            totalLength = header.totalLength
        )
    }

    fun protocolName(protocol: Int): String = when (protocol) {
        IPPROTO_TCP -> "TCP"
        IPPROTO_UDP -> "UDP"
        IPPROTO_ICMP -> "ICMP"
        IPPROTO_ICMPV6 -> "ICMPv6"
        else -> "IP-$protocol"
    }
}
