package com.aistudio.netgate

import com.aistudio.netgate.service.DpiBypassConfig
import com.aistudio.netgate.service.DpiBypassEngine
import com.aistudio.netgate.service.DpiStrategy
import com.aistudio.netgate.service.LocalFilteringProxyServer
import com.aistudio.netgate.service.ProxyFilterDecision
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.OutputStream
import java.lang.management.ManagementFactory
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlin.concurrent.thread

/**
 * Cost and correctness of the DPI segmenter.
 *
 * The interesting properties are wire behaviour (the exact bytes and the exact TCP segment
 * boundaries) and the per-connection work that produces them: ClientHello parses, write syscalls,
 * allocations and wall-clock gaps.
 */
class DpiEnginePerformanceTest {

    // ---------------------------------------------------------------- segmentation identity

    @Test
    fun `micro chunks emit exactly the computed segment layout`() {
        val hello = buildClientHello("video.example.org", padding = 1_800)
        for (chunkSize in intArrayOf(1, 2, 4, 8, 16, 32)) {
            val recorder = RecordingOutputStream()
            DpiBypassEngine.writeTlsClientHello(
                output = recorder,
                packet = hello,
                length = hello.size,
                strategy = DpiStrategy.MICRO_CHUNKS,
                chunkSize = chunkSize,
                fragmentDelayMs = 0
            )
            val sniRange = DpiBypassEngine.locateTlsSniRange(hello, hello.size)
            val expected = DpiBypassEngine.computeTlsSegmentSizes(
                hello.size,
                sniRange,
                DpiStrategy.MICRO_CHUNKS,
                chunkSize
            )
            assertEquals("chunk $chunkSize", expected, recorder.writeSizes)
            assertEquals("chunk $chunkSize", expected.size, recorder.flushCount)
            assertArrayEquals("chunk $chunkSize", hello, recorder.toByteArray())
        }
    }

    @Test
    fun `every strategy is byte identical across packet sizes`() {
        val hello = buildClientHello("host.example", padding = 1_500)
        val lengths = intArrayOf(1, 2, 5, 42, 43, 64, 100, 512, 513, 1_500, hello.size)
        for (length in lengths) {
            val expected = hello.copyOf(length)
            for (strategy in DpiStrategy.entries) {
                for (chunkSize in intArrayOf(1, 4, 32)) {
                    val recorder = RecordingOutputStream()
                    DpiBypassEngine.writeTlsClientHello(
                        output = recorder,
                        packet = hello,
                        length = length,
                        strategy = strategy,
                        chunkSize = chunkSize,
                        fragmentDelayMs = 0
                    )
                    val written = recorder.toByteArray()
                    // Re-framing splits one record into two, which adds exactly one more 5-byte header.
                    val reframed = strategy == DpiStrategy.TLS_RECORD_SPLIT && written.size == length + 5
                    if (reframed) {
                        // Re-framed into two TLS records: strip the two 5-byte headers again.
                        val firstLen = ((written[3].toInt() and 0xFF) shl 8) or (written[4].toInt() and 0xFF)
                        val secondStart = 5 + firstLen
                        val rebuilt = written.copyOfRange(5, secondStart) +
                            written.copyOfRange(secondStart + 5, written.size)
                        assertArrayEquals("$strategy/$length", expected.copyOfRange(5, expected.size), rebuilt)
                    } else {
                        assertArrayEquals("$strategy/$length/$chunkSize", expected, written)
                    }
                    assertTrue("$strategy/$length wrote nothing", recorder.writeSizes.isNotEmpty())
                }
            }
        }
    }

    @Test
    fun `an SNI past the fixed prefix is still fragmented through`() {
        // A 640-byte extension before server_name pushes the hostname past the 512-byte prefix.
        val hello = buildClientHello("late.sni.example", padding = 900, preSniPadding = 640)
        val sniRange = DpiBypassEngine.locateTlsSniRange(hello, hello.size)!!
        assertTrue("test fixture must place the SNI past 512", sniRange.first > 512)

        val sizes = DpiBypassEngine.computeTlsSegmentSizes(
            hello.size,
            sniRange,
            DpiStrategy.MICRO_CHUNKS,
            4
        )
        var fragmentedThrough = 0
        var offset = 0
        for (seg in sizes) {
            if (seg > 4) break
            offset += seg
            fragmentedThrough = offset
        }
        assertTrue(
            "every byte through the hostname must be chunked, reached $fragmentedThrough",
            fragmentedThrough > sniRange.last
        )
    }

    // ---------------------------------------------------------------- spacing budget

    @Test
    fun `micro chunk spacing is bounded instead of once per chunk`() {
        val hello = buildClientHello("stream.example.net", padding = 1_800)
        val delayMs = 15L

        val legacyOut = CountingOutputStream(recordSizes = true)
        val legacyStart = System.nanoTime()
        val legacyGaps = legacyMicroChunkGaps(hello, 4, delayMs, legacyOut)
        val legacyMs = (System.nanoTime() - legacyStart) / 1_000_000

        val recorder = RecordingOutputStream()
        val start = System.nanoTime()
        DpiBypassEngine.writeTlsClientHello(
            output = recorder,
            packet = hello,
            length = hello.size,
            strategy = DpiStrategy.MICRO_CHUNKS,
            chunkSize = 4,
            fragmentDelayMs = delayMs.toInt()
        )
        val elapsedMs = (System.nanoTime() - start) / 1_000_000

        // The reference loop is the previous implementation: one gap before every chunk end.
        assertTrue("legacy loop should have slept per chunk", legacyGaps >= 100)
        assertEquals("segment layout is unchanged", legacyOut.writeSizes, recorder.writeSizes)
        assertArrayEquals("bytes are unchanged", hello, recorder.toByteArray())

        // This hostname spans about five chunks, so pacing must cost about that many 15 ms gaps;
        // the old loop paid ~128 of them no matter where the hostname sat.
        assertTrue("gaps must be bounded, took ${elapsedMs}ms", elapsedMs < 8 * delayMs + 250)
        assertTrue(
            "must be far cheaper than the per-chunk loop (${elapsedMs}ms vs ${legacyMs}ms)",
            elapsedMs * 3 < legacyMs
        )
        println(
            "micro chunk gaps: legacy=$legacyGaps gaps (${legacyMs}ms) | bounded=${elapsedMs / delayMs} " +
                "gaps (${elapsedMs}ms) for ${hello.size}B, ${recorder.writeSizes.size} segments"
        )
    }

    @Test
    fun `micro chunk spacing only happens across the hostname`() {
        val hello = buildClientHello("tiny.example", padding = 200)
        val sniRange = DpiBypassEngine.locateTlsSniRange(hello, hello.size)!!
        val recorder = RecordingOutputStream()
        val start = System.nanoTime()
        DpiBypassEngine.writeTlsClientHello(
            output = recorder,
            packet = hello,
            length = hello.size,
            strategy = DpiStrategy.MICRO_CHUNKS,
            chunkSize = 4,
            fragmentDelayMs = 15
        )
        val elapsedMs = (System.nanoTime() - start) / 1_000_000
        val sniChunks = (sniRange.count() + 3) / 4 + 1
        assertTrue(
            "gaps ($elapsedMs ms) should stay inside the ~$sniChunks hostname chunks",
            elapsedMs < sniChunks * 15L + 250L
        )
    }

    @Test
    fun `an interrupted write aborts instead of sleeping through every gap`() {
        val hello = buildClientHello("stream.example.net", padding = 1_800)
        val done = CountDownLatch(1)
        val recorder = RecordingOutputStream()
        val worker = thread(start = true) {
            try {
                DpiBypassEngine.writeTlsClientHello(
                    output = recorder,
                    packet = hello,
                    length = hello.size,
                    strategy = DpiStrategy.MICRO_CHUNKS,
                    chunkSize = 4,
                    fragmentDelayMs = 15
                )
            } finally {
                done.countDown()
            }
        }
        Thread.sleep(5)
        val interruptedAt = System.nanoTime()
        worker.interrupt()
        assertTrue("write must stop when interrupted", done.await(1, TimeUnit.SECONDS))
        val stopMs = (System.nanoTime() - interruptedAt) / 1_000_000
        worker.join(1_000)
        // The old loop swallowed the interrupt inside runCatching and kept writing all ~128 gaps.
        assertTrue("interrupt should abort promptly, took ${stopMs}ms", stopMs < 400)
    }

    // ---------------------------------------------------------------- single-pass inspection

    @Test
    fun `one parse answers both the hostname and the byte range`() {
        val hello = buildClientHello("Mixed.Case.Example", padding = 64)
        val info = DpiBypassEngine.parseTlsClientHello(hello, hello.size)!!
        assertEquals("mixed.case.example", info.sniHost)
        assertEquals(DpiBypassEngine.locateTlsSniRange(hello, hello.size), info.sniRange)
        assertEquals(
            LocalFilteringProxyServer.extractTlsSniHostname(hello, hello.size),
            info.sniHost
        )
        val range = info.sniRange!!
        assertEquals("Mixed.Case.Example", String(hello, range.first, range.count(), Charsets.US_ASCII))
    }

    @Test
    fun `parse distinguishes not tls from tls without sni`() {
        assertNull("too short", DpiBypassEngine.parseTlsClientHello(ByteArray(20), 20))
        val appData = buildClientHello("example.com").also { it[0] = 0x17 }
        assertNull("not a handshake record", DpiBypassEngine.parseTlsClientHello(appData, appData.size))
        val notHello = buildClientHello("example.com").also { it[5] = 0x02 }
        assertNull("not a ClientHello", DpiBypassEngine.parseTlsClientHello(notHello, notHello.size))

        val noSni = buildClientHelloWithoutSni(padding = 64)
        val info = DpiBypassEngine.parseTlsClientHello(noSni, noSni.size)
        assertTrue("still a ClientHello", info != null)
        assertNull("but no hostname", info!!.sniRange)
        assertNull(info.sniHost)
    }

    @Test
    fun `truncated hellos never read past the declared length`() {
        val hello = buildClientHello("example.com", padding = 1_000)
        for (length in 43 until 200) {
            DpiBypassEngine.parseTlsClientHello(hello, length)
            DpiBypassEngine.locateTlsSniRange(hello, length)
        }
        // A length larger than the buffer must clamp, not throw.
        assertNull(DpiBypassEngine.parseTlsClientHello(ByteArray(10), 4_000)?.sniHost)
    }

    // ---------------------------------------------------------------- HTTP header handling

    @Test
    fun `http split point and desync are unchanged by the byte scanner`() {
        val headers = listOf(
            "GET / HTTP/1.1\r\nHost: example.org\r\nConnection: close\r\n\r\n",
            "GET /watch?v=1 HTTP/1.1\r\nhOsT: video.example.org\r\n\r\n",
            "GET / HTTP/1.1\r\nX-Forwarded-Host: not-a-host\r\nHOST: real.example\r\n\r\n",
            "GET / HTTP/1.1\r\nConnection: close\r\n\r\n",
            "GET / HTTP/1.1\r\nHost: \r\n\r\n"
        )
        for (text in headers) {
            val bytes = text.toByteArray(Charsets.ISO_8859_1)
            val recorder = RecordingOutputStream()
            DpiBypassEngine.writeHttpRequest(
                output = recorder,
                headerBytes = bytes,
                strategy = DpiStrategy.SNI_MIDPOINT_SPLIT,
                chunkSize = 4,
                fragmentDelayMs = 0
            )
            assertEquals(2, recorder.writeSizes.size)
            assertEquals(referenceSplitPoint(bytes), recorder.writeSizes[0])
            assertArrayEquals(bytes, recorder.toByteArray())
        }
    }

    @Test
    fun `http micro chunk spacing is bounded too`() {
        val body = StringBuilder("GET /watch?v=abc HTTP/1.1\r\nHost: video.example.org\r\n")
        repeat(30) { body.append("X-Pad-$it: ") .append("p".repeat(20)).append("\r\n") }
        body.append("\r\n")
        val bytes = body.toString().toByteArray(Charsets.ISO_8859_1)
        val recorder = RecordingOutputStream()
        val start = System.nanoTime()
        DpiBypassEngine.writeHttpRequest(
            output = recorder,
            headerBytes = bytes,
            strategy = DpiStrategy.MICRO_CHUNKS,
            chunkSize = 4,
            fragmentDelayMs = 15
        )
        val elapsedMs = (System.nanoTime() - start) / 1_000_000
        assertArrayEquals(bytes, recorder.toByteArray())
        // ~200 chunks at 15 ms would be 3 s; only the hostname span may be paced.
        assertTrue("took ${elapsedMs}ms", elapsedMs < 8 * 15L + 250L)
    }

    // ---------------------------------------------------------------- concurrency

    @Test
    fun `concurrent writes stay independent and correct`() {
        val strategies = DpiStrategy.entries.toTypedArray()
        val failures = AtomicInteger(0)
        val start = CountDownLatch(1)
        val workers = (0 until 16).map { index ->
            thread(start = true) {
                val strategy = strategies[index % strategies.size]
                val hello = buildClientHello("host$index.example", padding = 300 + index * 40)
                start.await()
                repeat(20) {
                    val recorder = RecordingOutputStream()
                    DpiBypassEngine.writeTlsClientHello(
                        output = recorder,
                        packet = hello,
                        length = hello.size,
                        strategy = strategy,
                        chunkSize = (1 + index % 8),
                        fragmentDelayMs = 0
                    )
                    val written = recorder.toByteArray()
                    val ok = if (strategy == DpiStrategy.TLS_RECORD_SPLIT && recorder.writeSizes.size == 2) {
                        val firstLen = ((written[3].toInt() and 0xFF) shl 8) or (written[4].toInt() and 0xFF)
                        val rebuilt = written.copyOfRange(5, 5 + firstLen) +
                            written.copyOfRange(5 + firstLen + 5, written.size)
                        rebuilt.contentEquals(hello.copyOfRange(5, hello.size))
                    } else {
                        written.contentEquals(hello)
                    }
                    if (!ok) failures.incrementAndGet()
                }
            }
        }
        start.countDown()
        workers.forEach { it.join(20_000) }
        assertEquals(0, failures.get())
    }

    // ---------------------------------------------------------------- cost report

    @Test
    fun `report per connection cost`() {
        val threads = ManagementFactory.getThreadMXBean() as com.sun.management.ThreadMXBean
        val hello = buildClientHello("stream.example.net", padding = 1_800)
        val sink = CountingOutputStream()
        val iterations = 500

        // Warm up both paths before measuring.
        repeat(50) {
            DpiBypassEngine.parseTlsClientHello(hello, hello.size)
            DpiBypassEngine.writeTlsClientHello(
                sink, hello, hello.size, DpiStrategy.MICRO_CHUNKS, 4, 0
            )
        }

        val measured = CountingOutputStream()
        val beforeBytes = threads.currentThreadAllocatedBytes
        val beforeCpu = threads.currentThreadCpuTime
        val start = System.nanoTime()
        repeat(iterations) {
            val info = DpiBypassEngine.parseTlsClientHello(hello, hello.size)
            DpiBypassEngine.writeTlsClientHello(
                output = measured,
                packet = hello,
                length = hello.size,
                strategy = DpiStrategy.MICRO_CHUNKS,
                chunkSize = 4,
                fragmentDelayMs = 0,
                hello = info
            )
        }
        val elapsed = System.nanoTime() - start
        val cpu = threads.currentThreadCpuTime - beforeCpu
        val allocated = threads.currentThreadAllocatedBytes - beforeBytes

        // One parse now: the same walk answers both the hostname and the byte range.
        val parseBefore = threads.currentThreadCpuTime
        repeat(iterations) { DpiBypassEngine.parseTlsClientHello(hello, hello.size) }
        val parseCpu = threads.currentThreadCpuTime - parseBefore

        // Reference for the old inspection path: three separate walks of the same buffer.
        val legacyBefore = threads.currentThreadCpuTime
        repeat(iterations) {
            DpiBypassEngine.locateTlsSniRange(hello, hello.size)
            LocalFilteringProxyServer.extractTlsSniHostname(hello, hello.size)
            DpiBypassEngine.locateTlsSniRange(hello, hello.size)
        }
        val legacyCpu = threads.currentThreadCpuTime - legacyBefore

        // The segment list the streaming writer replaced: one boxed int per chunk, per connection.
        val listBefore = threads.currentThreadAllocatedBytes
        repeat(iterations) { segmentSink = legacySegmentList(hello.size) }
        val listAlloc = (threads.currentThreadAllocatedBytes - listBefore) / iterations

        println(
            ("dpi per connection: %.1f us cpu, %.1f us wall, %.0f B allocated, %d segments | " +
                "inspection: 1 walk %.1f us vs 3 walks %.1f us | removed segment list: %.0f B")
                .format(
                    cpu / iterations / 1_000.0,
                    elapsed / iterations / 1_000.0,
                    allocated.toDouble() / iterations,
                    (minOf(hello.size, 512) + 3) / 4 + if (hello.size > 512) 1 else 0,
                    parseCpu / iterations / 1_000.0,
                    legacyCpu / iterations / 1_000.0,
                    listAlloc.toDouble()
                )
        )
        assertEquals("every byte is still delivered", hello.size.toLong() * iterations, measured.bytes)
    }

    // ---------------------------------------------------------------- proxy integration

    @Test
    fun `proxy forwards a hello that arrives in many fragments byte for byte`() {
        val upstream = ServerSocket(0, 8, InetAddress.getByName("127.0.0.1"))
        val received = AtomicInteger(0)
        val applied = AtomicInteger(0)
        val serverThread = thread(isDaemon = true) {
            runCatching {
                upstream.use { srv ->
                    srv.accept().use { sock ->
                        val input = sock.getInputStream()
                        val head = ByteArray(5)
                        var got = 0
                        while (got < 5) {
                            val r = input.read(head, got, 5 - got)
                            if (r <= 0) break
                            got += r
                        }
                        val len = ((head[3].toInt() and 0xFF) shl 8) or (head[4].toInt() and 0xFF)
                        val rest = ByteArray(len)
                        var filled = 0
                        while (filled < len) {
                            val r = input.read(rest, filled, len - filled)
                            if (r <= 0) break
                            filled += r
                        }
                        received.set(got + filled)
                        sock.getOutputStream().write(byteArrayOf(0x16, 0x03, 0x03, 0x00, 0x02, 0x02, 0x00))
                        sock.getOutputStream().flush()
                    }
                }
            }
        }

        val proxy = LocalFilteringProxyServer(
            port = 0,
            stripTrackingParams = false,
            protectSocket = { true },
            evaluateRequest = { _, _ -> ProxyFilterDecision(allow = true, reason = "OK") },
            resolveTargetAddresses = { listOf(InetAddress.getByName("127.0.0.1")) },
            dpiBypassConfigProvider = {
                DpiBypassConfig(mode = com.aistudio.netgate.data.model.DpiBypassMode.SNI_CHUNKS, fragmentDelayMs = 0)
            },
            onDpiBypassApplied = { _, _ -> applied.incrementAndGet() },
            onRequestLogged = { _, _ -> }
        )
        assertTrue(proxy.start())
        try {
            val hello = buildClientHello("fragmented.example.org", padding = 1_400)
            Socket("127.0.0.1", proxy.boundPort).use { client ->
                client.soTimeout = 4_000
                val out = client.getOutputStream()
                val inp = client.getInputStream()
                out.write(
                    (
                        "CONNECT fragmented.example.org:${upstream.localPort} HTTP/1.1\r\n" +
                            "Host: fragmented.example.org\r\n\r\n"
                        ).toByteArray()
                )
                out.flush()
                val resp = ByteArray(512)
                val respLen = inp.read(resp)
                assertTrue(String(resp, 0, respLen).contains("200"))

                // Deliberately awkward boundaries: 7, 1, 300, then the rest.
                val cuts = intArrayOf(7, 8, 308, hello.size)
                var offset = 0
                for (cut in cuts) {
                    out.write(hello, offset, cut - offset)
                    out.flush()
                    offset = cut
                    Thread.sleep(5)
                }

                val reply = ByteArray(64)
                assertEquals(7, inp.read(reply))
                assertEquals(hello.size, received.get())
                assertEquals(1, applied.get())
            }
        } finally {
            proxy.stop()
            runCatching { upstream.close() }
            serverThread.join(2_000)
        }
    }

    // ---------------------------------------------------------------- fixtures

    private class RecordingOutputStream : OutputStream() {
        private val buffer = ByteArrayOutputStream()
        val writeSizes = mutableListOf<Int>()
        var flushCount = 0

        override fun write(b: Int) {
            writeSizes.add(1)
            buffer.write(b)
        }

        override fun write(b: ByteArray, off: Int, len: Int) {
            writeSizes.add(len)
            buffer.write(b, off, len)
        }

        override fun flush() {
            flushCount++
        }

        fun toByteArray(): ByteArray = buffer.toByteArray()
    }

    /**
     * Counts bytes without buffering, so a benchmark measures the writer and not the recorder.
     * Segment sizes are opt-in: recording them allocates a list of boxed ints per connection and
     * would be attributed to the engine.
     */
    private class CountingOutputStream(private val recordSizes: Boolean = false) : OutputStream() {
        var bytes = 0L
        val writeSizes = ArrayList<Int>()

        override fun write(b: Int) {
            bytes++
            if (recordSizes) writeSizes.add(1)
        }

        override fun write(b: ByteArray, off: Int, len: Int) {
            bytes += len
            if (recordSizes) writeSizes.add(len)
        }
    }

    /**
     * The previous micro-chunk writer: one gap before every remaining chunk. Returns the number of
     * gaps it slept, which is the cost this phase removed.
     */
    private fun legacyMicroChunkGaps(
        packet: ByteArray,
        chunkSize: Int,
        delayMs: Long,
        out: OutputStream
    ): Int {
        val step = chunkSize.coerceIn(1, 32)
        val prefix = minOf(packet.size, 512)
        var offset = 0
        var gaps = 0
        while (offset < prefix) {
            val seg = minOf(step, prefix - offset)
            out.write(packet, offset, seg)
            out.flush()
            offset += seg
            if (offset < packet.size) {
                Thread.sleep(delayMs)
                gaps++
            }
        }
        if (offset < packet.size) {
            out.write(packet, offset, packet.size - offset)
            out.flush()
        }
        return gaps
    }

    /** Independent reference for the plain-HTTP split point, mirroring the pre-B4 String version. */
    private fun referenceSplitPoint(bytes: ByteArray): Int {
        val text = String(bytes, Charsets.ISO_8859_1)
        val hostIdx = text.indexOf("host:", ignoreCase = true)
        return if (hostIdx >= 0) {
            val lineEnd = text.indexOf("\r\n", startIndex = hostIdx).let { if (it < 0) bytes.size else it }
            val valueStart = (hostIdx + 5).coerceAtMost(lineEnd)
            ((valueStart + lineEnd) / 2).coerceIn(1, bytes.size - 1)
        } else {
            minOf(bytes.size / 2, 16).coerceIn(1, bytes.size - 1)
        }
    }

    /** The per-chunk `ArrayList<Int>` the streaming writer removed, kept to measure its cost. */
    private fun legacySegmentList(size: Int): List<Int> {
        val segments = ArrayList<Int>()
        val prefix = minOf(size, 512)
        var offset = 0
        while (offset < prefix) {
            val seg = minOf(4, prefix - offset)
            segments.add(seg)
            offset += seg
        }
        if (offset < size) segments.add(size - offset)
        return segments
    }

    @Volatile
    private var segmentSink: List<Int> = emptyList()

    private fun buildClientHello(
        hostname: String,
        padding: Int = 0,
        preSniPadding: Int = 0
    ): ByteArray {
        val hostBytes = hostname.toByteArray(Charsets.US_ASCII)
        val sniEntryLen = 1 + 2 + hostBytes.size
        val sniExtData = ByteArrayOutputStream().apply {
            write((sniEntryLen shr 8) and 0xFF)
            write(sniEntryLen and 0xFF)
            write(0x00)
            write((hostBytes.size shr 8) and 0xFF)
            write(hostBytes.size and 0xFF)
            write(hostBytes)
        }.toByteArray()

        val extensions = ByteArrayOutputStream().apply {
            if (preSniPadding > 0) {
                write(0x00)
                write(0x15) // padding extension ahead of the hostname
                write((preSniPadding shr 8) and 0xFF)
                write(preSniPadding and 0xFF)
                write(ByteArray(preSniPadding))
            }
            write(0x00)
            write(0x00)
            write((sniExtData.size shr 8) and 0xFF)
            write(sniExtData.size and 0xFF)
            write(sniExtData)
            if (padding > 0) {
                write(0x00)
                write(0x15) // trailing padding extension
                write((padding shr 8) and 0xFF)
                write(padding and 0xFF)
                write(ByteArray(padding))
            }
        }.toByteArray()

        val body = ByteArrayOutputStream().apply {
            write(0x03)
            write(0x03)
            repeat(32) { write(0x11) }
            write(0x00) // empty session id
            write(0x00)
            write(0x02)
            write(0x13)
            write(0x01)
            write(0x01)
            write(0x00)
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
            write(0x16)
            write(0x03)
            write(0x01)
            write((handshake.size shr 8) and 0xFF)
            write(handshake.size and 0xFF)
            write(handshake)
        }.toByteArray()
    }

    private fun buildClientHelloWithoutSni(padding: Int = 0): ByteArray {
        val extensions = ByteArrayOutputStream().apply {
            write(0x00)
            write(0x15)
            write((padding shr 8) and 0xFF)
            write(padding and 0xFF)
            write(ByteArray(padding))
        }.toByteArray()

        val body = ByteArrayOutputStream().apply {
            write(0x03)
            write(0x03)
            repeat(32) { write(0x11) }
            write(0x00) // no session id
            write(0x00)
            write(0x02)
            write(0x13)
            write(0x01)
            write(0x01)
            write(0x00)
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
            write(0x16)
            write(0x03)
            write(0x01)
            write((handshake.size shr 8) and 0xFF)
            write(handshake.size and 0xFF)
            write(handshake)
        }.toByteArray()
    }
}
