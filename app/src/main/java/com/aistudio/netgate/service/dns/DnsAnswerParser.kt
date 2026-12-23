package com.aistudio.netgate.service.dns

import java.net.InetAddress

/** One resource record from a DNS answer section, formatted for display. */
data class DnsAnswerRecord(
    val name: String,
    val type: Int,
    val typeLabel: String,
    val ttlSeconds: Long,
    val value: String
)

/** Header facts and answers of one DNS response message. */
data class ParsedDnsResponse(
    val rcode: Int,
    val isTruncated: Boolean,
    val isAuthoritative: Boolean,
    val answers: List<DnsAnswerRecord>
)

/**
 * Read-only parser for DNS answer sections.
 *
 * Unlike [DnsPacketParser], which only has to pull A/AAAA addresses out of an upstream reply, this
 * exposes the records themselves for the DNS lookup tool. It never throws: a malformed or truncated
 * message returns null, and an individual record it cannot decode fails the whole message rather
 * than being reported with a wrong value.
 *
 * Name compression pointers are followed with a hop limit, so a hostile or broken message cannot
 * spin the parser.
 */
object DnsAnswerParser {

    private const val HEADER_BYTES = 12
    private const val MAX_POINTER_HOPS = 16

    /** Human label for a record type, falling back to the numeric form. */
    fun typeLabel(type: Int): String = when (type) {
        1 -> "A"
        2 -> "NS"
        5 -> "CNAME"
        6 -> "SOA"
        12 -> "PTR"
        15 -> "MX"
        16 -> "TXT"
        28 -> "AAAA"
        33 -> "SRV"
        64 -> "SVCB"
        65 -> "HTTPS"
        257 -> "CAA"
        else -> "TYPE$type"
    }

    fun parse(message: ByteArray): ParsedDnsResponse? =
        runCatching { parseUnsafe(message) }.getOrNull()

    /** Extracts CNAME relationships from an already parsed response. */
    fun extractCnameLinks(parsed: ParsedDnsResponse): List<CnameLink> {
        return parsed.answers
            .filter { it.type == 5 }
            .map { record ->
                CnameLink(
                    owner = normalizeName(record.name),
                    target = normalizeName(record.value),
                    ttlSeconds = record.ttlSeconds
                )
            }
            .filter { it.owner.isNotEmpty() && it.target.isNotEmpty() }
    }

    private fun normalizeName(name: String): String =
        name.trim().trimEnd('.').lowercase()

    private fun parseUnsafe(message: ByteArray): ParsedDnsResponse? {
        if (message.size < HEADER_BYTES) return null

        val flags = u16(message, 2)
        // QR bit: only a response carries answers.
        if ((flags ushr 15) and 0x1 != 1) return null
        val rcode = flags and 0x0F
        val isTruncated = (flags and 0x0200) != 0
        val isAuthoritative = (flags and 0x0400) != 0
        val questionCount = u16(message, 4)
        val answerCount = u16(message, 6)

        var offset = HEADER_BYTES
        repeat(questionCount) {
            val question = readName(message, offset) ?: return null
            offset = question.second + 4
            if (offset > message.size) return null
        }

        val answers = ArrayList<DnsAnswerRecord>(answerCount)
        repeat(answerCount) {
            val owner = readName(message, offset) ?: return null
            val cursor = owner.second
            if (cursor + 10 > message.size) return null
            val type = u16(message, cursor)
            val ttl = u32(message, cursor + 4)
            val dataLength = u16(message, cursor + 8)
            val dataOffset = cursor + 10
            if (dataOffset + dataLength > message.size) return null
            val value = formatData(message, type, dataOffset, dataLength) ?: return null
            answers += DnsAnswerRecord(
                name = owner.first,
                type = type,
                typeLabel = typeLabel(type),
                ttlSeconds = ttl,
                value = value
            )
            offset = dataOffset + dataLength
        }

        return ParsedDnsResponse(
            rcode = rcode,
            isTruncated = isTruncated,
            isAuthoritative = isAuthoritative,
            answers = answers
        )
    }

    /**
     * Reads a (possibly compressed) name starting at [start]. Returns the decoded name and the offset
     * just past its first encoding, which is where the caller continues reading.
     */
    private fun readName(message: ByteArray, start: Int): Pair<String, Int>? {
        val builder = StringBuilder()
        var cursor = start
        var nextOffset = -1
        var hops = 0

        while (true) {
            if (cursor >= message.size) return null
            val length = message[cursor].toInt() and 0xFF
            when {
                length == 0 -> {
                    cursor += 1
                    if (nextOffset < 0) nextOffset = cursor
                    return builder.toString() to nextOffset
                }

                (length and 0xC0) == 0xC0 -> {
                    if (cursor + 1 >= message.size) return null
                    val pointer = ((length and 0x3F) shl 8) or (message[cursor + 1].toInt() and 0xFF)
                    if (nextOffset < 0) nextOffset = cursor + 2
                    if (pointer >= message.size) return null
                    hops += 1
                    if (hops > MAX_POINTER_HOPS) return null
                    cursor = pointer
                }

                (length and 0xC0) != 0 -> return null

                else -> {
                    if (cursor + 1 + length > message.size) return null
                    if (builder.isNotEmpty()) builder.append('.')
                    builder.append(String(message, cursor + 1, length, Charsets.US_ASCII))
                    cursor += 1 + length
                }
            }
        }
    }

    private fun formatData(message: ByteArray, type: Int, offset: Int, length: Int): String? {
        return when (type) {
            1 -> if (length == 4) addressOf(message, offset, 4) else null
            28 -> if (length == 16) addressOf(message, offset, 16) else null
            2, 5, 12 -> readName(message, offset)?.first
            15 -> {
                if (length < 3) return null
                val preference = u16(message, offset)
                val exchange = readName(message, offset + 2)?.first ?: return null
                "$preference $exchange"
            }
            16 -> textRecord(message, offset, length)
            33 -> {
                if (length < 7) return null
                val priority = u16(message, offset)
                val weight = u16(message, offset + 2)
                val port = u16(message, offset + 4)
                val target = readName(message, offset + 6)?.first ?: return null
                "$priority $weight $port $target"
            }
            6 -> {
                val primary = readName(message, offset) ?: return null
                val mailbox = readName(message, primary.second) ?: return null
                val cursor = mailbox.second
                if (cursor + 20 > message.size) return null
                val serial = u32(message, cursor)
                val refresh = u32(message, cursor + 4)
                val retry = u32(message, cursor + 8)
                val expire = u32(message, cursor + 12)
                val minimum = u32(message, cursor + 16)
                "${primary.first} ${mailbox.first} " +
                    "serial $serial refresh $refresh retry $retry expire $expire minimum $minimum"
            }
            else -> hex(message, offset, length)
        }
    }

    private fun addressOf(message: ByteArray, offset: Int, size: Int): String? = runCatching {
        InetAddress.getByAddress(message.copyOfRange(offset, offset + size)).hostAddress
    }.getOrNull()

    /** TXT records are one or more length-prefixed character strings. */
    private fun textRecord(message: ByteArray, offset: Int, length: Int): String? {
        val end = offset + length
        val parts = mutableListOf<String>()
        var cursor = offset
        while (cursor < end) {
            val size = message[cursor].toInt() and 0xFF
            cursor += 1
            if (cursor + size > end) return null
            parts += printable(message, cursor, size)
            cursor += size
        }
        return parts.joinToString(" ")
    }

    private fun printable(message: ByteArray, offset: Int, size: Int): String = buildString(size) {
        for (index in 0 until size) {
            val byte = message[offset + index].toInt() and 0xFF
            append(if (byte in 32..126) byte.toChar() else '.')
        }
    }

    private fun hex(message: ByteArray, offset: Int, length: Int): String = buildString {
        for (index in 0 until length) {
            if (index > 0 && index % 2 == 0) append(' ')
            val byte = message[offset + index].toInt() and 0xFF
            append(HEX[(byte ushr 4) and 0x0F])
            append(HEX[byte and 0x0F])
        }
    }

    private const val HEX = "0123456789abcdef"

    private fun u16(message: ByteArray, offset: Int): Int =
        ((message[offset].toInt() and 0xFF) shl 8) or (message[offset + 1].toInt() and 0xFF)

    private fun u32(message: ByteArray, offset: Int): Long =
        ((message[offset].toLong() and 0xFF) shl 24) or
            ((message[offset + 1].toLong() and 0xFF) shl 16) or
            ((message[offset + 2].toLong() and 0xFF) shl 8) or
            (message[offset + 3].toLong() and 0xFF)
}
