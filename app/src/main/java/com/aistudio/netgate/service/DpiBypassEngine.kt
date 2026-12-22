package com.aistudio.netgate.service

import com.aistudio.netgate.data.model.DpiBypassMode
import java.io.OutputStream
import java.net.Socket
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong

enum class DpiStrategy(val title: String) {
    DIRECT("Direct"),
    SNI_MIDPOINT_SPLIT("SNI Split"),
    TLS_RECORD_SPLIT("TLS Record Split"),
    MICRO_CHUNKS("Micro Chunks"),
    HTTP_HEADER_DESYNC("HTTP Host Desync")
}

data class DpiBypassConfig(
    val mode: DpiBypassMode = DpiBypassMode.OFF,
    val chunkSize: Int = 4,
    val fragmentDelayMs: Int = 1,
    val idleKeepAliveEnabled: Boolean = true,
    val splitTlsRecords: Boolean = true
)

/**
 * One parse of an outbound TLS ClientHello, shared by the SNI *filtering* decision and the SNI
 * *segmentation* decision.
 *
 * [sniRange] is the byte span of the hostname inside the buffer (null when the ClientHello carries
 * no usable `server_name`), [sniHost] is that hostname lowercased. Both come from the same walk, so
 * a connection is inspected once instead of once per consumer.
 */
data class TlsClientHelloInfo(
    val sniRange: IntRange?,
    val sniHost: String?
)

/**
 * Stateless + per-host adaptive DPI circumvention engine for Kotlin userspace sockets.
 *
 * - Locates the SNI hostname range inside TLS ClientHello records (RFC 8446 / RFC 6066)
 *   and HTTP Host headers.
 * - Supports TLS record splitting (two handshake records across SNI), TCP segment splitting,
 *   micro-chunking, and HTTP Host header desynchronization.
 * - Tracks per-host Autopilot strategy selection and escalation on connection failure.
 */
object DpiBypassEngine {

    private const val MAX_AUTOPILOT_CACHE = 512

    /**
     * Micro-chunking fragments a fixed prefix of the ClientHello. 512 bytes covers the record
     * header, handshake header, random, session id, cipher suites and every SNI seen in practice.
     */
    private const val MICRO_CHUNK_PREFIX_BYTES = 512

    /**
     * Hard ceiling for the micro-chunked prefix. It is only stretched past [MICRO_CHUNK_PREFIX_BYTES]
     * when the SNI hostname itself starts after that mark (large session IDs, post-quantum key
     * shares, unusual extension order): fragmenting through a name that is left beyond the prefix
     * would hand the DPI the whole hostname in one segment.
     */
    private const val MICRO_CHUNK_MAX_PREFIX_BYTES = 1024

    /**
     * Upper bound on inter-chunk gaps per connection. Chunk boundaries, not wall-clock spacing, are
     * what split the SNI across TCP segments on a `TCP_NODELAY` socket; the configured delay only
     * matters while the hostname is on the wire, so gaps are limited to that span and to this count.
     *
     * 64 covers a maximum-length (253 byte) hostname at the default 4-byte chunk, so the whole SNI
     * span stays paced, while the previous loop spent ~128 gaps on every ClientHello regardless of
     * where the hostname sat.
     */
    private const val MAX_MICRO_CHUNK_DELAYS = 64

    private data class CachedStrategyEntry(
        val strategy: DpiStrategy,
        val lastUsedSeq: Long
    )

    private val seqCounter = AtomicLong(0L)
    private val autopilotCache = ConcurrentHashMap<String, CachedStrategyEntry>()

    fun resolveStrategy(host: String, config: DpiBypassConfig): DpiStrategy {
        val normalized = normalizeHost(host)
        return when (config.mode) {
            DpiBypassMode.OFF -> DpiStrategy.DIRECT
            DpiBypassMode.AUTOPILOT -> {
                val entry = autopilotCache[normalized]
                if (entry != null) {
                    autopilotCache[normalized] = entry.copy(lastUsedSeq = seqCounter.incrementAndGet())
                    entry.strategy
                } else {
                    if (config.splitTlsRecords) DpiStrategy.TLS_RECORD_SPLIT else DpiStrategy.SNI_MIDPOINT_SPLIT
                }
            }
            DpiBypassMode.SNI_SPLIT -> {
                if (config.splitTlsRecords) DpiStrategy.TLS_RECORD_SPLIT else DpiStrategy.SNI_MIDPOINT_SPLIT
            }
            DpiBypassMode.SNI_CHUNKS -> DpiStrategy.MICRO_CHUNKS
            DpiBypassMode.HTTP_DESYNC -> DpiStrategy.HTTP_HEADER_DESYNC
        }
    }

    fun recordSuccess(host: String, strategy: DpiStrategy) {
        val normalized = normalizeHost(host)
        if (normalized.isEmpty() || strategy == DpiStrategy.DIRECT) return
        putCacheEntry(normalized, strategy)
    }

    /**
     * Promotes a failing domain to a stronger strategy under Autopilot.
     * Returns the escalated strategy if available, or null when exhausted.
     */
    fun escalateOnFailure(host: String, current: DpiStrategy): DpiStrategy? {
        val normalized = normalizeHost(host)
        val next = when (current) {
            DpiStrategy.DIRECT -> DpiStrategy.TLS_RECORD_SPLIT
            DpiStrategy.TLS_RECORD_SPLIT -> DpiStrategy.SNI_MIDPOINT_SPLIT
            DpiStrategy.SNI_MIDPOINT_SPLIT -> DpiStrategy.MICRO_CHUNKS
            DpiStrategy.HTTP_HEADER_DESYNC -> DpiStrategy.MICRO_CHUNKS
            DpiStrategy.MICRO_CHUNKS -> null
        } ?: return null

        if (normalized.isNotEmpty()) {
            putCacheEntry(normalized, next)
        }
        return next
    }

    fun getAutopilotLearnedCount(): Int = autopilotCache.size

    fun getCachedStrategy(host: String): DpiStrategy? =
        autopilotCache[normalizeHost(host)]?.strategy

    fun clearAutopilotCache() {
        autopilotCache.clear()
    }

    /**
     * Parses a TLS ClientHello record to return the exact byte range [start until endExclusive]
     * of the SNI `server_name` hostname string.
     */
    fun locateTlsSniRange(packet: ByteArray, length: Int): IntRange? = findSniRange(packet, length)

    /**
     * Parses [packet] once into [TlsClientHelloInfo], or returns null when it is not a ClientHello
     * (record type 0x16, handshake type 0x01, at least 43 bytes).
     *
     * A ClientHello without a usable `server_name` still parses: the result carries a null range, so
     * callers can tell "not TLS" apart from "TLS without SNI". Uses [Charsets.US_ASCII] for the
     * hostname exactly like the proxy's own extractor, so both paths yield the same string.
     */
    fun parseTlsClientHello(packet: ByteArray, length: Int): TlsClientHelloInfo? {
        val safeLen = minOf(length, packet.size)
        if (safeLen < 43) return null
        if ((packet[0].toInt() and 0xFF) != 0x16) return null // TLS Handshake
        if ((packet[5].toInt() and 0xFF) != 0x01) return null // ClientHello
        val range = findSniRange(packet, safeLen)
        val host = range?.let { String(packet, it.first, it.count(), Charsets.US_ASCII).lowercase() }
        return TlsClientHelloInfo(sniRange = range, sniHost = host)
    }

    /**
     * Walks the ClientHello extensions and returns the SNI hostname span. Allocates nothing: this is
     * called on the per-connection path purely to decide where to fragment.
     */
    private fun findSniRange(packet: ByteArray, length: Int): IntRange? {
        val safeLen = minOf(length, packet.size)
        if (safeLen < 43) return null
        if ((packet[0].toInt() and 0xFF) != 0x16) return null // TLS Handshake
        if ((packet[5].toInt() and 0xFF) != 0x01) return null // ClientHello

        // Record header (5) + Handshake header (4) + ClientHello version (2) + Random (32)
        var pos = 5 + 4 + 2 + 32
        if (pos >= safeLen) return null

        val sessionIdLen = packet[pos].toInt() and 0xFF
        pos += 1 + sessionIdLen
        if (pos + 2 > safeLen) return null

        val cipherSuitesLen = ((packet[pos].toInt() and 0xFF) shl 8) or (packet[pos + 1].toInt() and 0xFF)
        pos += 2 + cipherSuitesLen
        if (pos + 1 > safeLen) return null

        val compressionLen = packet[pos].toInt() and 0xFF
        pos += 1 + compressionLen
        if (pos + 2 > safeLen) return null

        val extensionsLen = ((packet[pos].toInt() and 0xFF) shl 8) or (packet[pos + 1].toInt() and 0xFF)
        pos += 2
        val extensionsEnd = minOf(safeLen, pos + extensionsLen)

        while (pos + 4 <= extensionsEnd) {
            val extType = ((packet[pos].toInt() and 0xFF) shl 8) or (packet[pos + 1].toInt() and 0xFF)
            val extLen = ((packet[pos + 2].toInt() and 0xFF) shl 8) or (packet[pos + 3].toInt() and 0xFF)
            pos += 4
            if (pos + extLen > extensionsEnd) break

            if (extType == 0x0000 && extLen >= 5) { // server_name (SNI)
                val sniListLen = ((packet[pos].toInt() and 0xFF) shl 8) or (packet[pos + 1].toInt() and 0xFF)
                var sniPos = pos + 2
                val sniEnd = minOf(pos + extLen, sniPos + sniListLen)
                while (sniPos + 3 <= sniEnd) {
                    val nameType = packet[sniPos].toInt() and 0xFF
                    val nameLen = ((packet[sniPos + 1].toInt() and 0xFF) shl 8) or (packet[sniPos + 2].toInt() and 0xFF)
                    sniPos += 3
                    if (sniPos + nameLen > sniEnd) break
                    if (nameType == 0x00 && nameLen in 1..253) { // host_name
                        return sniPos until (sniPos + nameLen)
                    }
                    sniPos += nameLen
                }
            }
            pos += extLen
        }
        return null
    }

    fun computeTlsSegmentSizes(
        length: Int,
        sniRange: IntRange?,
        strategy: DpiStrategy,
        chunkSize: Int
    ): List<Int> {
        val safeLen = length.coerceAtLeast(0)
        if (safeLen == 0) return emptyList()
        if (safeLen == 1 || strategy == DpiStrategy.DIRECT) {
            return listOf(safeLen)
        }

        return when (strategy) {
            DpiStrategy.TLS_RECORD_SPLIT,
            DpiStrategy.SNI_MIDPOINT_SPLIT,
            DpiStrategy.HTTP_HEADER_DESYNC -> {
                val splitPoint = if (sniRange != null && !sniRange.isEmpty()) {
                    // Split right inside the SNI hostname (e.g., 1 byte after start or near midpoint)
                    val offsetWithinSni = maxOf(1, sniRange.count() / 2)
                    (sniRange.first + offsetWithinSni).coerceIn(1, safeLen - 1)
                } else {
                    minOf(safeLen / 2, 16).coerceIn(1, safeLen - 1)
                }
                listOf(splitPoint, safeLen - splitPoint)
            }
            DpiStrategy.MICRO_CHUNKS -> {
                val step = chunkSize.coerceIn(1, 32)
                // Fragment through the end of the hostname when it starts past the default prefix.
                val prefixTarget = if (sniRange != null) {
                    maxOf(MICRO_CHUNK_PREFIX_BYTES, sniRange.last + 1)
                } else {
                    MICRO_CHUNK_PREFIX_BYTES
                }
                val fragmentedPrefixLimit = minOf(safeLen, minOf(prefixTarget, MICRO_CHUNK_MAX_PREFIX_BYTES))
                val segments = ArrayList<Int>(fragmentedPrefixLimit / step + 2)
                var offset = 0
                while (offset < fragmentedPrefixLimit) {
                    val seg = minOf(step, fragmentedPrefixLimit - offset)
                    segments.add(seg)
                    offset += seg
                }
                if (offset < safeLen) {
                    segments.add(safeLen - offset)
                }
                segments
            }
            DpiStrategy.DIRECT -> listOf(safeLen)
        }
    }

    /**
     * Convenience overload that disables Nagle's algorithm on [socket] before writing.
     * Note: Any outbound [Socket] used by a VpnService app should also be protected via
     * `vpnService.protect(socket)` prior to `connect()` to avoid routing loops.
     */
    fun writeTlsClientHello(
        socket: Socket,
        packet: ByteArray,
        length: Int,
        strategy: DpiStrategy,
        chunkSize: Int,
        fragmentDelayMs: Int,
        hello: TlsClientHelloInfo? = null,
        telemetry: DpiTelemetrySink? = null
    ) {
        runCatching { socket.tcpNoDelay = true }
        writeTlsClientHello(
            output = socket.getOutputStream(),
            packet = packet,
            length = length,
            strategy = strategy,
            chunkSize = chunkSize,
            fragmentDelayMs = fragmentDelayMs,
            hello = hello,
            telemetry = telemetry
        )
    }

    /**
     * Writes an outbound TLS ClientHello buffer to [output] using [strategy].
     * When [strategy] == [DpiStrategy.TLS_RECORD_SPLIT], wraps the handshake into two
     * separate TLS Handshake records (0x16) split inside the SNI field.
     *
     * [hello] is the already-parsed ClientHello from [parseTlsClientHello]. Callers on the hot path
     * (the filtering proxy parses it once for the block decision) pass it so the buffer is not
     * walked a second time; null means "parse it here".
     */
    fun writeTlsClientHello(
        output: OutputStream,
        packet: ByteArray,
        length: Int,
        strategy: DpiStrategy,
        chunkSize: Int,
        fragmentDelayMs: Int,
        hello: TlsClientHelloInfo? = null,
        telemetry: DpiTelemetrySink? = null
    ) {
        val safeLen = minOf(length, packet.size)
        if (safeLen <= 0) return

        val delay = fragmentDelayMs.coerceIn(0, 15).toLong()
        // Both splitting strategies need the hostname span: record split cuts inside it, micro
        // chunks must fragment through it and pace gaps only while it is on the wire.
        val sniRange = if (strategy == DpiStrategy.DIRECT) {
            null
        } else {
            hello?.sniRange ?: findSniRange(packet, safeLen)
        }

        // Check if this is a single TLS Handshake record (content type 0x16)
        val recordPayloadLen = if (safeLen >= 5) {
            ((packet[3].toInt() and 0xFF) shl 8) or (packet[4].toInt() and 0xFF)
        } else {
            -1
        }
        val isSingleTlsHandshakeRecord =
            (packet[0].toInt() and 0xFF) == 0x16 &&
                recordPayloadLen > 0 &&
                (5 + recordPayloadLen) == safeLen &&
                sniRange != null &&
                sniRange.first > 5 &&
                sniRange.last < safeLen - 1

        if (strategy == DpiStrategy.TLS_RECORD_SPLIT && isSingleTlsHandshakeRecord) {
            val splitPos = ((sniRange!!.first + 1).coerceIn(6, safeLen - 2))
            val body1Len = splitPos - 5
            val body2Len = safeLen - splitPos

            val rec1 = ByteArray(5 + body1Len).apply {
                this[0] = 0x16 // Handshake
                this[1] = packet[1]
                this[2] = packet[2]
                this[3] = ((body1Len ushr 8) and 0xFF).toByte()
                this[4] = (body1Len and 0xFF).toByte()
                System.arraycopy(packet, 5, this, 5, body1Len)
            }

            val rec2 = ByteArray(5 + body2Len).apply {
                this[0] = 0x16 // Handshake
                this[1] = packet[1]
                this[2] = packet[2]
                this[3] = ((body2Len ushr 8) and 0xFF).toByte()
                this[4] = (body2Len and 0xFF).toByte()
                System.arraycopy(packet, splitPos, this, 5, body2Len)
            }

            var writtenBytes = 0
            var writtenSegments = 0
            var smallestSegment = Int.MAX_VALUE
            var largestSegment = 0
            try {
                output.write(rec1)
                writtenBytes += rec1.size
                writtenSegments++
                if (rec1.size < smallestSegment) smallestSegment = rec1.size
                if (rec1.size > largestSegment) largestSegment = rec1.size
                output.flush()
                if (delay > 0L && !gap(delay)) return
                output.write(rec2)
                writtenBytes += rec2.size
                writtenSegments++
                if (rec2.size < smallestSegment) smallestSegment = rec2.size
                if (rec2.size > largestSegment) largestSegment = rec2.size
                output.flush()
            } finally {
                recordDpiWrite(
                    telemetry = telemetry,
                    protocol = DpiTelemetryProtocol.TLS,
                    strategy = strategy,
                    bytes = writtenBytes,
                    segmentCount = writtenSegments,
                    minSegmentBytes = smallestSegment,
                    maxSegmentBytes = largestSegment
                )
            }
            return
        }

        if (strategy == DpiStrategy.MICRO_CHUNKS) {
            writeMicroChunks(output, packet, safeLen, sniRange, chunkSize, delay, telemetry)
            return
        }

        // At most two segments here, so the list is a return value and not a hot-path allocation.
        val segments = computeTlsSegmentSizes(safeLen, sniRange, strategy, chunkSize)
        var offset = 0
        var writtenBytes = 0
        var writtenSegments = 0
        var smallestSegment = Int.MAX_VALUE
        var largestSegment = 0
        try {
            for (i in segments.indices) {
                if (Thread.currentThread().isInterrupted) return
                val segLen = segments[i]
                output.write(packet, offset, segLen)
                writtenBytes += segLen
                writtenSegments++
                if (segLen < smallestSegment) smallestSegment = segLen
                if (segLen > largestSegment) largestSegment = segLen
                output.flush()
                offset += segLen
                if (delay > 0L && i < segments.lastIndex) {
                    if (!gap(delay)) return
                }
            }
        } finally {
            recordDpiWrite(
                telemetry = telemetry,
                protocol = DpiTelemetryProtocol.TLS,
                strategy = strategy,
                bytes = writtenBytes,
                segmentCount = writtenSegments,
                minSegmentBytes = smallestSegment,
                maxSegmentBytes = largestSegment
            )
        }
    }

    /**
     * Streams the micro-chunk layout straight into [output].
     *
     * The segments tile `[0, safeLen)` in the exact order [computeTlsSegmentSizes] produces, but
     * without materialising them: the list version boxed every 4-byte chunk into an `Integer` and
     * grew an `ArrayList` on every connection (~130 boxed ints for a typical ClientHello).
     */
    private fun writeMicroChunks(
        output: OutputStream,
        packet: ByteArray,
        safeLen: Int,
        sniRange: IntRange?,
        chunkSize: Int,
        delayMs: Long,
        telemetry: DpiTelemetrySink?
    ) {
        val step = chunkSize.coerceIn(1, 32)
        val prefixTarget = if (sniRange != null) {
            maxOf(MICRO_CHUNK_PREFIX_BYTES, sniRange.last + 1)
        } else {
            MICRO_CHUNK_PREFIX_BYTES
        }
        val prefixLimit = minOf(safeLen, minOf(prefixTarget, MICRO_CHUNK_MAX_PREFIX_BYTES))
        var offset = 0
        var gaps = 0
        var writtenBytes = 0
        var writtenSegments = 0
        var smallestSegment = Int.MAX_VALUE
        var largestSegment = 0
        try {
            while (offset < safeLen) {
                if (Thread.currentThread().isInterrupted) return
                val segLen = if (offset < prefixLimit) {
                    minOf(step, prefixLimit - offset)
                } else {
                    safeLen - offset
                }
                output.write(packet, offset, segLen)
                writtenBytes += segLen
                writtenSegments++
                if (segLen < smallestSegment) smallestSegment = segLen
                if (segLen > largestSegment) largestSegment = segLen
                output.flush()
                val chunkStart = offset
                offset += segLen
                if (delayMs > 0L && offset < safeLen &&
                    shouldGap(DpiStrategy.MICRO_CHUNKS, sniRange, chunkStart, offset, gaps)
                ) {
                    gaps++
                    if (!gap(delayMs)) return
                }
            }
        } finally {
            recordDpiWrite(
                telemetry = telemetry,
                protocol = DpiTelemetryProtocol.TLS,
                strategy = DpiStrategy.MICRO_CHUNKS,
                bytes = writtenBytes,
                segmentCount = writtenSegments,
                minSegmentBytes = smallestSegment,
                maxSegmentBytes = largestSegment
            )
        }
    }

    /**
     * Whether a chunk boundary deserves a wall-clock gap.
     *
     * Two-part splits always do. Micro chunks only do while the SNI hostname is crossing the wire:
     * each chunk is already its own TCP segment (`tcpNoDelay` + per-chunk flush), so spacing the
     * other ~120 chunks of a ClientHello only added latency and thread wake-ups.
     */
    private fun shouldGap(
        strategy: DpiStrategy,
        sniRange: IntRange?,
        chunkStart: Int,
        chunkEnd: Int,
        gapsSoFar: Int
    ): Boolean = when (strategy) {
        DpiStrategy.MICRO_CHUNKS ->
            sniRange != null &&
                gapsSoFar < MAX_MICRO_CHUNK_DELAYS &&
                chunkStart <= sniRange.last &&
                chunkEnd > sniRange.first
        else -> true
    }

    /**
     * Sleeps [ms] unless the thread is being torn down. Returns false when interrupted, so a proxy
     * shutdown aborts the write instead of waiting out the remaining gaps (the old code swallowed
     * the interrupt with `runCatching` and kept writing a ClientHello nobody was listening for).
     */
    private fun gap(ms: Long): Boolean {
        if (ms <= 0L) return true
        return try {
            Thread.sleep(ms)
            true
        } catch (_: InterruptedException) {
            Thread.currentThread().interrupt()
            false
        }
    }

    /**
     * Compiled once: the pattern used to be built on every proxied request.
     * `Regex` is immutable and safe to share across the proxy worker threads.
     */
    private val hostHeaderLinePattern = Regex("(?im)^Host:")

    fun transformPlainHttpHeaders(headerText: String, strategy: DpiStrategy): String {
        if (strategy != DpiStrategy.HTTP_HEADER_DESYNC) return headerText
        return headerText.replace(hostHeaderLinePattern, "hOsT:")
    }

    fun writeHttpRequest(
        socket: Socket,
        headerBytes: ByteArray,
        strategy: DpiStrategy,
        chunkSize: Int,
        fragmentDelayMs: Int,
        telemetry: DpiTelemetrySink? = null
    ) {
        runCatching { socket.tcpNoDelay = true }
        writeHttpRequest(
            output = socket.getOutputStream(),
            headerBytes = headerBytes,
            strategy = strategy,
            chunkSize = chunkSize,
            fragmentDelayMs = fragmentDelayMs,
            telemetry = telemetry
        )
    }

    fun writeHttpRequest(
        output: OutputStream,
        headerBytes: ByteArray,
        strategy: DpiStrategy,
        chunkSize: Int,
        fragmentDelayMs: Int,
        telemetry: DpiTelemetrySink? = null
    ) {
        if (headerBytes.isEmpty()) return
        var writtenBytes = 0
        var writtenSegments = 0
        var smallestSegment = Int.MAX_VALUE
        var largestSegment = 0
        try {
            if (strategy == DpiStrategy.DIRECT) {
                output.write(headerBytes)
                writtenBytes += headerBytes.size
                writtenSegments++
                smallestSegment = headerBytes.size
                largestSegment = headerBytes.size
                output.flush()
                return
            }

            val effectiveBytes = if (strategy == DpiStrategy.HTTP_HEADER_DESYNC) {
                val text = String(headerBytes, Charsets.ISO_8859_1)
                transformPlainHttpHeaders(text, strategy).toByteArray(Charsets.ISO_8859_1)
            } else {
                headerBytes
            }

            val delay = fragmentDelayMs.coerceIn(0, 15).toLong()
            if (strategy == DpiStrategy.MICRO_CHUNKS) {
                val step = chunkSize.coerceIn(1, 32)
                val hostRange = if (delay > 0L) findHostHeaderValueRange(effectiveBytes) else null
                var offset = 0
                var gaps = 0
                while (offset < effectiveBytes.size) {
                    if (Thread.currentThread().isInterrupted) return
                    val seg = minOf(step, effectiveBytes.size - offset)
                    output.write(effectiveBytes, offset, seg)
                    writtenBytes += seg
                    writtenSegments++
                    if (seg < smallestSegment) smallestSegment = seg
                    if (seg > largestSegment) largestSegment = seg
                    output.flush()
                    val chunkStart = offset
                    offset += seg
                    if (delay > 0L && offset < effectiveBytes.size &&
                        shouldGap(DpiStrategy.MICRO_CHUNKS, hostRange, chunkStart, offset, gaps)
                    ) {
                        gaps++
                        if (!gap(delay)) return
                    }
                }
                return
            }

            // Scanned as bytes: the previous version allocated the whole header block as a String just
            // to locate the `Host:` value.
            val hostRange = findHostHeaderValueRange(effectiveBytes)
            val splitPoint = if (hostRange != null) {
                val valueStart = hostRange.first
                val lineEnd = hostRange.last + 1
                ((valueStart + lineEnd) / 2).coerceIn(1, effectiveBytes.size - 1)
            } else {
                minOf(effectiveBytes.size / 2, 16).coerceIn(1, effectiveBytes.size - 1)
            }

            output.write(effectiveBytes, 0, splitPoint)
            writtenBytes += splitPoint
            writtenSegments++
            if (splitPoint < smallestSegment) smallestSegment = splitPoint
            if (splitPoint > largestSegment) largestSegment = splitPoint
            output.flush()
            if (delay > 0L && !gap(delay)) return
            val remaining = effectiveBytes.size - splitPoint
            output.write(effectiveBytes, splitPoint, remaining)
            writtenBytes += remaining
            writtenSegments++
            if (remaining < smallestSegment) smallestSegment = remaining
            if (remaining > largestSegment) largestSegment = remaining
            output.flush()
        } finally {
            recordDpiWrite(
                telemetry = telemetry,
                protocol = DpiTelemetryProtocol.HTTP,
                strategy = strategy,
                bytes = writtenBytes,
                segmentCount = writtenSegments,
                minSegmentBytes = smallestSegment,
                maxSegmentBytes = largestSegment
            )
        }
    }

    /**
     * Returns the span of the first `host:` value in [bytes] (header value only, no line endings).
     *
     * Case-insensitive and position-independent, matching the `indexOf("host:", ignoreCase = true)`
     * it replaces, but without decoding the header block into a String.
     */
    private fun findHostHeaderValueRange(bytes: ByteArray): IntRange? {
        if (bytes.size < 5) return null
        var i = 0
        val limit = bytes.size - 5
        while (i <= limit) {
            if (matchesHostColon(bytes, i)) {
                val valueStart = i + 5
                var end = valueStart
                while (end < bytes.size) {
                    val b = bytes[end].toInt() and 0xFF
                    if (b == '\r'.code || b == '\n'.code) break
                    end++
                }
                return valueStart until end
            }
            i++
        }
        return null
    }

    private fun matchesHostColon(bytes: ByteArray, at: Int): Boolean =
        (bytes[at].toInt() or 0x20) == 'h'.code &&
            (bytes[at + 1].toInt() or 0x20) == 'o'.code &&
            (bytes[at + 2].toInt() or 0x20) == 's'.code &&
            (bytes[at + 3].toInt() or 0x20) == 't'.code &&
            (bytes[at + 4].toInt() and 0xFF) == ':'.code

    fun isLikelyForgedDnsResponse(domain: String, resolvedIps: List<String>): Boolean {
        if (resolvedIps.isEmpty()) return false
        val d = domain.trim().trimEnd('.').lowercase()
        if (d.isEmpty() ||
            d == "localhost" ||
            d.endsWith(".local") ||
            d.endsWith(".lan") ||
            d.endsWith(".home") ||
            d.endsWith(".arpa") ||
            d.endsWith(".internal")
        ) {
            return false
        }
        return resolvedIps.any { ip ->
            val clean = ip.trim().lowercase()
            clean == "0.0.0.0" ||
                clean == "::" ||
                clean == "::1" ||
                clean.startsWith("127.") ||
                clean.startsWith("10.") ||
                clean.startsWith("192.168.") ||
                isRfc172Private(clean)
        }
    }

    private fun isRfc172Private(ip: String): Boolean {
        if (!ip.startsWith("172.")) return false
        val parts = ip.split('.')
        if (parts.size < 2) return false
        val second = parts[1].toIntOrNull() ?: return false
        return second in 16..31
    }

    private fun putCacheEntry(normalizedHost: String, strategy: DpiStrategy) {
        if (autopilotCache.size >= MAX_AUTOPILOT_CACHE && !autopilotCache.containsKey(normalizedHost)) {
            val oldestKey = autopilotCache.entries.minByOrNull { it.value.lastUsedSeq }?.key
            if (oldestKey != null) {
                autopilotCache.remove(oldestKey)
            }
        }
        autopilotCache[normalizedHost] = CachedStrategyEntry(
            strategy = strategy,
            lastUsedSeq = seqCounter.incrementAndGet()
        )
    }

    private fun recordDpiWrite(
        telemetry: DpiTelemetrySink?,
        protocol: DpiTelemetryProtocol,
        strategy: DpiStrategy,
        bytes: Int,
        segmentCount: Int,
        minSegmentBytes: Int,
        maxSegmentBytes: Int
    ) {
        if (telemetry == null || bytes <= 0 || segmentCount <= 0) return
        val traffic = if (segmentCount > 1) {
            DpiTelemetryTraffic.SPLIT
        } else {
            DpiTelemetryTraffic.ORIGINAL
        }
        telemetry.record(
            protocol = protocol,
            strategy = strategy,
            traffic = traffic,
            bytes = bytes,
            segmentCount = segmentCount,
            minSegmentBytes = minSegmentBytes,
            maxSegmentBytes = maxSegmentBytes
        )
    }

    private fun normalizeHost(host: String): String =
        host.trim().trimEnd('.').lowercase()
}
