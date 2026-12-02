package com.aistudio.netgate.data.network

import java.net.InetAddress

/**
 * ICMP echo request/reply wire format for a Linux ping socket.
 *
 * The socket is `SOCK_DGRAM`/`IPPROTO_ICMP`, so the payload starts at the ICMP header and the kernel
 * owns the identifier: it rewrites it on send and filters replies by it. Only the sequence number is
 * ours, so that is what identifies a reply.
 */
object IcmpEcho {

    const val TYPE_ECHO_REQUEST = 8
    const val TYPE_ECHO_REPLY = 0
    const val TYPE_ECHO_REQUEST_V6 = 128
    const val TYPE_ECHO_REPLY_V6 = 129

    private const val HEADER_BYTES = 8

    /** Builds an echo request. [identifier] stays zero: a ping socket replaces it. */
    fun buildRequest(ipv6: Boolean, sequence: Int, payloadSize: Int = 16): ByteArray {
        val sortedSize = payloadSize.coerceAtLeast(8)
        val packet = ByteArray(HEADER_BYTES + sortedSize)
        packet[0] = (if (ipv6) TYPE_ECHO_REQUEST_V6 else TYPE_ECHO_REQUEST).toByte()
        packet[1] = 0
        // Identifier 0 (kernel-assigned), sequence big-endian at bytes 6..7.
        packet[6] = ((sequence ushr 8) and 0xFF).toByte()
        packet[7] = (sequence and 0xFF).toByte()
        for (index in 0 until sortedSize) {
            packet[HEADER_BYTES + index] = (0x40 + (index % 32)).toByte()
        }
        // ICMPv6 checksums are computed by the kernel; ICMPv4 ping sockets recompute it too, but a
        // correct checksum keeps the packet valid if the kernel passes it through unchanged.
        if (!ipv6) {
            val checksum = checksum(packet)
            packet[2] = ((checksum ushr 8) and 0xFF).toByte()
            packet[3] = (checksum and 0xFF).toByte()
        }
        return packet
    }

    /** Sequence number of a received ICMP message, or null when it is too short to carry one. */
    fun sequenceOf(message: ByteArray): Int? {
        if (message.size < HEADER_BYTES) return null
        return ((message[6].toInt() and 0xFF) shl 8) or (message[7].toInt() and 0xFF)
    }

    fun isEchoReply(message: ByteArray, ipv6: Boolean): Boolean {
        if (message.size < HEADER_BYTES) return false
        val type = message[0].toInt() and 0xFF
        return type == if (ipv6) TYPE_ECHO_REPLY_V6 else TYPE_ECHO_REPLY
    }

    /** Internet checksum (RFC 1071) over the whole message. */
    fun checksum(message: ByteArray): Int {
        var sum = 0
        var index = 0
        while (index + 1 < message.size) {
            sum += ((message[index].toInt() and 0xFF) shl 8) or (message[index + 1].toInt() and 0xFF)
            index += 2
        }
        if (index < message.size) sum += (message[index].toInt() and 0xFF) shl 8
        while (sum ushr 16 != 0) sum = (sum and 0xFFFF) + (sum ushr 16)
        return sum.inv() and 0xFFFF
    }
}

/** One decoded `sock_extended_err` from a socket error queue. */
data class IcmpSocketError(
    val origin: Int,
    val icmpType: Int,
    val icmpCode: Int,
    val offenderAddress: String?,
    /** Sequence number of the ICMP echo request that triggered this queued error, or null when the
     *  original packet could not be read. Used to discard stale entries left by earlier probes. */
    val sequence: Int? = null
) {
    /** ICMP Time Exceeded: a router dropped the probe because its TTL ran out. */
    val isTimeExceeded: Boolean
        get() = icmpType == TYPE_TIME_EXCEEDED || icmpType == TYPE_TIME_EXCEEDED_V6

    /** Destination unreachable reported by the path (filtered, no route, administratively denied). */
    val isUnreachable: Boolean
        get() = icmpType == TYPE_DESTINATION_UNREACHABLE || icmpType == TYPE_DESTINATION_UNREACHABLE_V6

    companion object {
        const val ORIGIN_ICMP = 2
        const val TYPE_TIME_EXCEEDED = 11
        const val TYPE_TIME_EXCEEDED_V6 = 3
        const val TYPE_DESTINATION_UNREACHABLE = 3
        const val TYPE_DESTINATION_UNREACHABLE_V6 = 1
    }
}

/**
 * Decoder for the control-message payload of a queued ICMP error.
 *
 * Layout is the kernel's `sock_extended_err` (16 bytes: errno, origin, type, code, pad, info, data)
 * followed by the offender's `sockaddr_in` (address at +20) or `sockaddr_in6` (address at +24).
 * The origin check matters: without it an unrelated local error would be read at the same offsets
 * and produce a plausible but fictitious hop.
 */
object IcmpErrorQueue {

    private const val EXTENDED_ERROR_BYTES = 16
    private const val SOCKADDR_IN_ADDRESS_OFFSET = 4
    private const val SOCKADDR_IN6_ADDRESS_OFFSET = 8
    private const val IPV4_ADDRESS_BYTES = 4
    private const val IPV6_ADDRESS_BYTES = 16

    /** Parses without payload information (sequence stays null). */
    fun parse(controlData: ByteArray, ipv6: Boolean): IcmpSocketError? =
        parse(controlData, null, ipv6)

    /**
     * Parses a queued error, optionally reading the triggering probe's sequence from the original
     * packet payload that [recvmsg] returns alongside the control message. When the payload is
     * unavailable the sequence is null and callers cannot filter by it.
     */
    fun parse(controlData: ByteArray, payloadData: ByteArray?, ipv6: Boolean): IcmpSocketError? {
        if (controlData.size < EXTENDED_ERROR_BYTES) return null
        val origin = controlData[4].toInt() and 0xFF
        if (origin != IcmpSocketError.ORIGIN_ICMP) return null
        val icmpType = controlData[5].toInt() and 0xFF
        val icmpCode = controlData[6].toInt() and 0xFF

        val addressBytes = if (ipv6) IPV6_ADDRESS_BYTES else IPV4_ADDRESS_BYTES
        val addressOffset = EXTENDED_ERROR_BYTES +
            if (ipv6) SOCKADDR_IN6_ADDRESS_OFFSET else SOCKADDR_IN_ADDRESS_OFFSET
        val address = if (controlData.size >= addressOffset + addressBytes) {
            runCatching {
                InetAddress.getByAddress(
                    controlData.copyOfRange(addressOffset, addressOffset + addressBytes)
                ).hostAddress
            }.getOrNull()
        } else null

        // The original ICMP packet's sequence sits at bytes 6..7 of the payload returned by
        // recvmsg; a ping socket operates at ICMP level so there is no IP header in front of it.
        val sequence = if (payloadData != null && payloadData.size >= 8) {
            ((payloadData[6].toInt() and 0xFF) shl 8) or (payloadData[7].toInt() and 0xFF)
        } else null

        return IcmpSocketError(origin, icmpType, icmpCode, address, sequence)
    }
}
