package com.aistudio.netgate

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.aistudio.netgate.data.model.DpiBypassMode
import com.aistudio.netgate.service.DpiBypassConfig
import com.aistudio.netgate.service.DpiBypassEngine
import com.aistudio.netgate.service.DpiStrategy
import com.aistudio.netgate.service.DpiTelemetry
import com.aistudio.netgate.service.DpiTelemetryBuffer
import com.aistudio.netgate.service.DpiTelemetryProtocol
import com.aistudio.netgate.service.DpiTelemetryRecorder
import com.aistudio.netgate.service.DpiTelemetryTraffic
import com.aistudio.netgate.service.LocalFilteringProxyServer
import com.aistudio.netgate.service.NetGateVpnService
import com.aistudio.netgate.service.ProxyFilterDecision
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.OutputStream
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import kotlin.concurrent.thread

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class DpiTelemetryTest {

    @Before
    fun setUp() {
        DpiBypassEngine.clearAutopilotCache()
        DpiTelemetry.resetForTest()
    }

    @After
    fun tearDown() {
        DpiBypassEngine.clearAutopilotCache()
        DpiTelemetry.resetForTest()
    }

    @Test
    fun `empty telemetry returns an empty snapshot and zero totals`() {
        val buffer = DpiTelemetryBuffer(
            capacity = 4,
            retentionMs = 5_000L,
            clockMs = { 1_000L }
        )

        val snapshot = buffer.snapshot()
        assertTrue(snapshot.isEmpty)
        assertEquals(0, snapshot.sampleCount)
        assertEquals(0L, snapshot.splitBytes)
        assertEquals(0L, snapshot.originalBytes)
        assertEquals(0L, snapshot.splitSegments)
        assertEquals(0L, snapshot.originalSegments)
        assertNull(snapshot.latestSampleTimestampMs)
        assertTrue(snapshot.aggregate().isEmpty())
        assertEquals(0, buffer.size)
    }

    @Test
    fun `bounded buffer evicts the oldest sample at capacity and clear resets the ring`() {
        val now = AtomicLong(1_000L)
        val buffer = DpiTelemetryBuffer(
            capacity = 3,
            retentionMs = 60_000L,
            clockMs = { now.addAndGet(100L) }
        )

        for (i in 1..4) {
            buffer.record(
                protocol = DpiTelemetryProtocol.TLS,
                strategy = DpiStrategy.SNI_MIDPOINT_SPLIT,
                traffic = DpiTelemetryTraffic.SPLIT,
                bytes = i * 10,
                segmentCount = 2,
                minSegmentBytes = 2,
                maxSegmentBytes = i * 10 - 2
            )
        }

        val snapshot = buffer.snapshot()
        assertEquals(3, snapshot.sampleCount)
        assertEquals(listOf(20, 30, 40), snapshot.samples.map { it.bytes })
        assertEquals(4L, snapshot.totalRecorded)
        assertEquals(1L, snapshot.evictedSamples)
        assertEquals(3, snapshot.capacity)

        buffer.clear()
        val cleared = buffer.snapshot()
        assertTrue(cleared.isEmpty)
        assertEquals(0L, cleared.totalRecorded)
        assertEquals(0L, cleared.evictedSamples)
    }

    @Test
    fun `concurrent recording and reading stay consistent and bounded`() {
        val clock = AtomicLong(10_000L)
        val capacity = 2048
        val buffer = DpiTelemetryBuffer(
            capacity = capacity,
            retentionMs = 60_000L,
            clockMs = { clock.incrementAndGet() }
        )
        val writers = 4
        val perWriter = 150
        val start = CountDownLatch(1)
        val writersDone = CountDownLatch(writers)
        val errors = AtomicInteger(0)
        val readersStop = AtomicBoolean(false)

        val writerThreads = (0 until writers).map {
            thread(start = true) {
                runCatching {
                    start.await()
                    repeat(perWriter) {
                        buffer.record(
                            protocol = DpiTelemetryProtocol.TLS,
                            strategy = DpiStrategy.TLS_RECORD_SPLIT,
                            traffic = DpiTelemetryTraffic.SPLIT,
                            bytes = 100,
                            segmentCount = 2,
                            minSegmentBytes = 50,
                            maxSegmentBytes = 50
                        )
                    }
                }.onFailure { errors.incrementAndGet() }
                writersDone.countDown()
            }
        }

        val readerThreads = (0 until 2).map {
            thread(start = true) {
                while (!readersStop.get()) {
                    runCatching {
                        val snapshot = buffer.snapshot()
                        if (snapshot.sampleCount > capacity) errors.incrementAndGet()
                        if (snapshot.samples.zipWithNext().any { (a, b) -> a.timestampMs > b.timestampMs }) {
                            errors.incrementAndGet()
                        }
                    }.onFailure { errors.incrementAndGet() }
                    Thread.yield()
                }
            }
        }

        start.countDown()
        assertTrue(writersDone.await(10, TimeUnit.SECONDS))
        readersStop.set(true)
        readerThreads.forEach { it.join(5_000) }
        writerThreads.forEach { it.join(5_000) }

        assertEquals(0, errors.get())
        val snapshot = buffer.snapshot()
        assertEquals(writers * perWriter, snapshot.sampleCount)
        assertEquals(writers * perWriter * 100L, snapshot.splitBytes)
        assertEquals(writers * perWriter * 2L, snapshot.splitSegments)
        assertEquals(0L, snapshot.evictedSamples)
    }

    @Test
    fun `stale samples expire and custom snapshot age filters without changing the ring`() {
        val now = AtomicLong(10_000L)
        val buffer = DpiTelemetryBuffer(
            capacity = 8,
            retentionMs = 5_000L,
            clockMs = { now.get() }
        )

        buffer.record(
            DpiTelemetryProtocol.TLS,
            DpiStrategy.SNI_MIDPOINT_SPLIT,
            DpiTelemetryTraffic.SPLIT,
            10,
            2,
            4,
            6
        )
        now.set(14_000L)
        buffer.record(
            DpiTelemetryProtocol.TLS,
            DpiStrategy.SNI_MIDPOINT_SPLIT,
            DpiTelemetryTraffic.SPLIT,
            20,
            2,
            8,
            12
        )

        assertEquals(listOf(10, 20), buffer.snapshot().samples.map { it.bytes })
        assertEquals(listOf(20), buffer.snapshot(maxAgeMs = 2_000L).samples.map { it.bytes })
        assertEquals(2, buffer.size)

        now.set(20_000L)
        assertTrue(buffer.snapshot().isEmpty)
    }

    @Test
    fun `snapshot aggregation groups samples into fixed 250ms buckets`() {
        val now = AtomicLong(1_000L)
        val buffer = DpiTelemetryBuffer(
            capacity = 8,
            retentionMs = 60_000L,
            clockMs = { now.get() }
        )
        buffer.record(
            DpiTelemetryProtocol.TLS,
            DpiStrategy.SNI_MIDPOINT_SPLIT,
            DpiTelemetryTraffic.SPLIT,
            10,
            2,
            4,
            6
        )
        now.set(1_100L)
        buffer.record(
            DpiTelemetryProtocol.TLS,
            DpiStrategy.DIRECT,
            DpiTelemetryTraffic.ORIGINAL,
            20,
            1,
            20,
            20
        )
        now.set(1_260L)
        buffer.record(
            DpiTelemetryProtocol.HTTP,
            DpiStrategy.HTTP_HEADER_DESYNC,
            DpiTelemetryTraffic.SPLIT,
            30,
            2,
            10,
            20
        )

        val buckets = buffer.snapshot().aggregate()
        assertEquals(2, buckets.size)
        assertEquals(1_000L, buckets[0].startMs)
        assertEquals(10L, buckets[0].splitBytes)
        assertEquals(20L, buckets[0].originalBytes)
        assertEquals(2L, buckets[0].splitSegments)
        assertEquals(1L, buckets[0].originalSegments)
        assertEquals(2, buckets[0].sampleCount)
        assertEquals(1_250L, buckets[1].startMs)
        assertEquals(30L, buckets[1].splitBytes)
        assertEquals(0L, buckets[1].originalBytes)
        assertEquals(1, buckets[1].sampleCount)
    }

    @Test
    fun `recorder stops recording after disable and reset until enabled again`() {
        val buffer = DpiTelemetryBuffer(capacity = 8, clockMs = { 2_000L })
        val recorder = DpiTelemetryRecorder(buffer, initiallyEnabled = true)

        recorder.record(
            DpiTelemetryProtocol.TLS,
            DpiStrategy.SNI_MIDPOINT_SPLIT,
            DpiTelemetryTraffic.SPLIT,
            64,
            2,
            20,
            44
        )
        assertEquals(1, recorder.snapshot().sampleCount)

        recorder.disableAndReset()
        assertTrue(recorder.snapshot().isEmpty)

        recorder.record(
            DpiTelemetryProtocol.TLS,
            DpiStrategy.SNI_MIDPOINT_SPLIT,
            DpiTelemetryTraffic.SPLIT,
            64,
            2,
            20,
            44
        )
        assertTrue(recorder.snapshot().isEmpty)

        recorder.setEnabled(true)
        recorder.record(
            DpiTelemetryProtocol.TLS,
            DpiStrategy.SNI_MIDPOINT_SPLIT,
            DpiTelemetryTraffic.SPLIT,
            32,
            2,
            12,
            20
        )
        assertEquals(1, recorder.snapshot().sampleCount)
        assertEquals(32L, recorder.snapshot().splitBytes)
    }

    @Test
    fun `TLS writes record exact bytes segments sizes strategy and traffic class`() {
        val hello = buildSyntheticTlsClientHello("split.example.com")
        val paddedHello = buildSyntheticTlsClientHello("record.example.com", extraExtensionPadding = 24)

        val midpointRecorder = newRecorder()
        val midpointOut = RecordingOutputStream()
        DpiBypassEngine.writeTlsClientHello(
            output = midpointOut,
            packet = hello,
            length = hello.size,
            strategy = DpiStrategy.SNI_MIDPOINT_SPLIT,
            chunkSize = 4,
            fragmentDelayMs = 0,
            telemetry = midpointRecorder
        )
        val midpointSample = midpointRecorder.snapshot().samples.single()
        assertEquals(DpiTelemetryProtocol.TLS, midpointSample.protocol)
        assertEquals(DpiStrategy.SNI_MIDPOINT_SPLIT, midpointSample.strategy)
        assertEquals(DpiTelemetryTraffic.SPLIT, midpointSample.traffic)
        assertEquals(hello.size, midpointSample.bytes)
        assertEquals(2, midpointSample.segmentCount)
        assertEquals(midpointOut.writeSizes.min(), midpointSample.minSegmentBytes)
        assertEquals(midpointOut.writeSizes.max(), midpointSample.maxSegmentBytes)
        assertEquals(hello.size, midpointOut.writeSizes.sum())

        val recordRecorder = newRecorder()
        val recordOut = RecordingOutputStream()
        DpiBypassEngine.writeTlsClientHello(
            output = recordOut,
            packet = paddedHello,
            length = paddedHello.size,
            strategy = DpiStrategy.TLS_RECORD_SPLIT,
            chunkSize = 4,
            fragmentDelayMs = 0,
            telemetry = recordRecorder
        )
        val recordSample = recordRecorder.snapshot().samples.single()
        assertEquals(DpiStrategy.TLS_RECORD_SPLIT, recordSample.strategy)
        assertEquals(DpiTelemetryTraffic.SPLIT, recordSample.traffic)
        assertEquals(paddedHello.size + 5, recordSample.bytes)
        assertEquals(recordOut.writeSizes.sum(), recordSample.bytes)
        assertEquals(2, recordSample.segmentCount)
        assertEquals(recordOut.writeSizes.min(), recordSample.minSegmentBytes)
        assertEquals(recordOut.writeSizes.max(), recordSample.maxSegmentBytes)

        val chunkRecorder = newRecorder()
        val chunkOut = RecordingOutputStream()
        DpiBypassEngine.writeTlsClientHello(
            output = chunkOut,
            packet = hello,
            length = hello.size,
            strategy = DpiStrategy.MICRO_CHUNKS,
            chunkSize = 4,
            fragmentDelayMs = 0,
            telemetry = chunkRecorder
        )
        val chunkSample = chunkRecorder.snapshot().samples.single()
        assertEquals(DpiStrategy.MICRO_CHUNKS, chunkSample.strategy)
        assertEquals(DpiTelemetryTraffic.SPLIT, chunkSample.traffic)
        assertEquals(hello.size, chunkSample.bytes)
        assertEquals(chunkOut.writeSizes.size, chunkSample.segmentCount)
        assertEquals(chunkOut.writeSizes.min(), chunkSample.minSegmentBytes)
        assertEquals(chunkOut.writeSizes.max(), chunkSample.maxSegmentBytes)
        assertEquals(hello.size, chunkOut.writeSizes.sum())

        val directRecorder = newRecorder()
        val directOut = RecordingOutputStream()
        DpiBypassEngine.writeTlsClientHello(
            output = directOut,
            packet = hello,
            length = hello.size,
            strategy = DpiStrategy.DIRECT,
            chunkSize = 4,
            fragmentDelayMs = 0,
            telemetry = directRecorder
        )
        val directSample = directRecorder.snapshot().samples.single()
        assertEquals(DpiStrategy.DIRECT, directSample.strategy)
        assertEquals(DpiTelemetryTraffic.ORIGINAL, directSample.traffic)
        assertEquals(hello.size, directSample.bytes)
        assertEquals(1, directSample.segmentCount)
        assertEquals(hello.size, directSample.minSegmentBytes)
        assertEquals(hello.size, directSample.maxSegmentBytes)
    }

    @Test
    fun `HTTP writes record one sample with exact split and original accounting`() {
        val headerBytes = (
            "GET /watch?v=123 HTTP/1.1\r\n" +
                "Host: video.example.org\r\n" +
                "Connection: keep-alive\r\n\r\n"
            ).toByteArray(Charsets.ISO_8859_1)

        val splitRecorder = newRecorder()
        val splitOut = RecordingOutputStream()
        DpiBypassEngine.writeHttpRequest(
            output = splitOut,
            headerBytes = headerBytes,
            strategy = DpiStrategy.HTTP_HEADER_DESYNC,
            chunkSize = 4,
            fragmentDelayMs = 0,
            telemetry = splitRecorder
        )
        val splitSample = splitRecorder.snapshot().samples.single()
        assertEquals(DpiTelemetryProtocol.HTTP, splitSample.protocol)
        assertEquals(DpiStrategy.HTTP_HEADER_DESYNC, splitSample.strategy)
        assertEquals(DpiTelemetryTraffic.SPLIT, splitSample.traffic)
        assertEquals(headerBytes.size, splitSample.bytes)
        assertEquals(splitOut.writeSizes.sum(), splitSample.bytes)
        assertEquals(2, splitSample.segmentCount)
        assertEquals(splitOut.writeSizes.min(), splitSample.minSegmentBytes)
        assertEquals(splitOut.writeSizes.max(), splitSample.maxSegmentBytes)

        val directRecorder = newRecorder()
        val directOut = RecordingOutputStream()
        DpiBypassEngine.writeHttpRequest(
            output = directOut,
            headerBytes = headerBytes,
            strategy = DpiStrategy.DIRECT,
            chunkSize = 4,
            fragmentDelayMs = 0,
            telemetry = directRecorder
        )
        val directSample = directRecorder.snapshot().samples.single()
        assertEquals(DpiTelemetryProtocol.HTTP, directSample.protocol)
        assertEquals(DpiStrategy.DIRECT, directSample.strategy)
        assertEquals(DpiTelemetryTraffic.ORIGINAL, directSample.traffic)
        assertEquals(headerBytes.size, directSample.bytes)
        assertEquals(1, directSample.segmentCount)
        assertEquals(headerBytes.size, directSample.minSegmentBytes)
        assertEquals(headerBytes.size, directSample.maxSegmentBytes)
    }

    @Test
    fun `autopilot proxy records one real TLS write and the callback does not double count`() {
        val recorder = newRecorder()
        val applied = AtomicInteger(0)

        runTlsProxy(DpiBypassMode.AUTOPILOT, recorder, applied)

        assertEquals(1, applied.get())
        val snapshot = recorder.snapshot()
        assertEquals(1, snapshot.sampleCount)
        val sample = snapshot.samples.single()
        assertEquals(DpiTelemetryProtocol.TLS, sample.protocol)
        assertEquals(DpiStrategy.SNI_MIDPOINT_SPLIT, sample.strategy)
        assertEquals(DpiTelemetryTraffic.SPLIT, sample.traffic)
        assertTrue(sample.bytes > 0)
        assertEquals(2, sample.segmentCount)
    }

    @Test
    fun `proxy records no telemetry when DPI mode is off`() {
        val recorder = newRecorder()
        val applied = AtomicInteger(0)

        runTlsProxy(DpiBypassMode.OFF, recorder, applied)

        assertEquals(0, applied.get())
        assertTrue(recorder.snapshot().isEmpty)
    }

    @Test
    fun `DPI telemetry clears on OFF and service stop but survives DNS and autopilot flush`() {
        DpiTelemetry.onDpiModeChanged(DpiBypassMode.AUTOPILOT)
        DpiTelemetry.record(
            DpiTelemetryProtocol.TLS,
            DpiStrategy.SNI_MIDPOINT_SPLIT,
            DpiTelemetryTraffic.SPLIT,
            120,
            2,
            50,
            70
        )
        assertEquals(1, DpiTelemetry.snapshot().sampleCount)

        DpiBypassEngine.clearAutopilotCache()
        NetGateVpnService.flushDnsAndAutopilotCache(ApplicationProvider.getApplicationContext<Context>())
        assertEquals(1, DpiTelemetry.snapshot().sampleCount)

        DpiTelemetry.onDpiModeChanged(DpiBypassMode.OFF)
        assertTrue(DpiTelemetry.snapshot().isEmpty)

        DpiTelemetry.record(
            DpiTelemetryProtocol.TLS,
            DpiStrategy.SNI_MIDPOINT_SPLIT,
            DpiTelemetryTraffic.SPLIT,
            120,
            2,
            50,
            70
        )
        assertTrue(DpiTelemetry.snapshot().isEmpty)

        DpiTelemetry.onDpiModeChanged(DpiBypassMode.AUTOPILOT)
        DpiTelemetry.record(
            DpiTelemetryProtocol.TLS,
            DpiStrategy.SNI_MIDPOINT_SPLIT,
            DpiTelemetryTraffic.SPLIT,
            120,
            2,
            50,
            70
        )
        assertEquals(1, DpiTelemetry.snapshot().sampleCount)

        DpiTelemetry.onServiceStopped()
        assertTrue(DpiTelemetry.snapshot().isEmpty)
    }

    @Test
    fun `partial TLS write failure records only completed segments`() {
        val hello = buildSyntheticTlsClientHello("partial.example.com", extraExtensionPadding = 24)

        val recorder = newRecorder()
        val failingOut = FailingAfterNWritesOutputStream(successWrites = 1)
        val failure = runCatching {
            DpiBypassEngine.writeTlsClientHello(
                output = failingOut,
                packet = hello,
                length = hello.size,
                strategy = DpiStrategy.SNI_MIDPOINT_SPLIT,
                chunkSize = 4,
                fragmentDelayMs = 0,
                telemetry = recorder
            )
        }
        assertTrue(failure.exceptionOrNull() is IOException)
        val sample = recorder.snapshot().samples.single()
        assertEquals(DpiTelemetryProtocol.TLS, sample.protocol)
        assertEquals(DpiStrategy.SNI_MIDPOINT_SPLIT, sample.strategy)
        assertEquals(DpiTelemetryTraffic.ORIGINAL, sample.traffic)
        assertEquals(failingOut.writeSizes.single(), sample.bytes)
        assertEquals(1, sample.segmentCount)
        assertEquals(sample.bytes, sample.minSegmentBytes)
        assertEquals(sample.bytes, sample.maxSegmentBytes)

        val immediateRecorder = newRecorder()
        val immediateFailure = runCatching {
            DpiBypassEngine.writeTlsClientHello(
                output = FailingAfterNWritesOutputStream(successWrites = 0),
                packet = hello,
                length = hello.size,
                strategy = DpiStrategy.SNI_MIDPOINT_SPLIT,
                chunkSize = 4,
                fragmentDelayMs = 0,
                telemetry = immediateRecorder
            )
        }
        assertTrue(immediateFailure.exceptionOrNull() is IOException)
        assertTrue(immediateRecorder.snapshot().isEmpty)
    }

    @Test
    fun `partial HTTP write failure records only completed segments`() {
        val headerBytes = (
            "GET /watch?v=123 HTTP/1.1\r\n" +
                "Host: video.example.org\r\n" +
                "Connection: keep-alive\r\n\r\n"
            ).toByteArray(Charsets.ISO_8859_1)
        val recorder = newRecorder()
        val failingOut = FailingAfterNWritesOutputStream(successWrites = 1)

        val failure = runCatching {
            DpiBypassEngine.writeHttpRequest(
                output = failingOut,
                headerBytes = headerBytes,
                strategy = DpiStrategy.HTTP_HEADER_DESYNC,
                chunkSize = 4,
                fragmentDelayMs = 0,
                telemetry = recorder
            )
        }

        assertTrue(failure.exceptionOrNull() is IOException)
        val sample = recorder.snapshot().samples.single()
        assertEquals(DpiTelemetryProtocol.HTTP, sample.protocol)
        assertEquals(DpiStrategy.HTTP_HEADER_DESYNC, sample.strategy)
        assertEquals(DpiTelemetryTraffic.ORIGINAL, sample.traffic)
        assertEquals(failingOut.writeSizes.single(), sample.bytes)
        assertEquals(1, sample.segmentCount)
        assertEquals(sample.bytes, sample.minSegmentBytes)
        assertEquals(sample.bytes, sample.maxSegmentBytes)
    }

    @Test
    fun `interrupted TLS write records only emitted segments`() {
        val hello = buildSyntheticTlsClientHello("interrupt.example.com", extraExtensionPadding = 24)
        val recorder = newRecorder()
        val interruptingOut = object : OutputStream() {
            val writeSizes = mutableListOf<Int>()

            override fun write(b: Int) {
                write(byteArrayOf(b.toByte()), 0, 1)
            }

            override fun write(b: ByteArray, off: Int, len: Int) {
                writeSizes.add(len)
                Thread.currentThread().interrupt()
            }
        }

        try {
            DpiBypassEngine.writeTlsClientHello(
                output = interruptingOut,
                packet = hello,
                length = hello.size,
                strategy = DpiStrategy.SNI_MIDPOINT_SPLIT,
                chunkSize = 4,
                fragmentDelayMs = 5,
                telemetry = recorder
            )
        } finally {
            Thread.interrupted()
        }

        val sample = recorder.snapshot().samples.single()
        assertEquals(DpiTelemetryProtocol.TLS, sample.protocol)
        assertEquals(DpiTelemetryTraffic.ORIGINAL, sample.traffic)
        assertEquals(interruptingOut.writeSizes.single(), sample.bytes)
        assertEquals(1, sample.segmentCount)
    }

    @Test
    fun `concurrent disableAndReset leaves no samples and stops recording`() {
        val buffer = DpiTelemetryBuffer(capacity = 64, retentionMs = 60_000L, clockMs = { 7_000L })
        val recorder = DpiTelemetryRecorder(buffer, initiallyEnabled = true)
        val writers = 4
        val start = CountDownLatch(1)
        val writersDone = CountDownLatch(writers)
        val errors = AtomicInteger(0)

        val writerThreads = (0 until writers).map {
            thread(start = true) {
                runCatching {
                    start.await()
                    repeat(500) {
                        recorder.record(
                            DpiTelemetryProtocol.TLS,
                            DpiStrategy.TLS_RECORD_SPLIT,
                            DpiTelemetryTraffic.SPLIT,
                            100,
                            2,
                            40,
                            60
                        )
                    }
                }.onFailure { errors.incrementAndGet() }
                writersDone.countDown()
            }
        }
        val resetters = (0 until 2).map {
            thread(start = true) {
                runCatching {
                    start.await()
                    repeat(50) {
                        recorder.disableAndReset()
                        if (recorder.snapshot().sampleCount > 64) errors.incrementAndGet()
                        Thread.yield()
                    }
                }.onFailure { errors.incrementAndGet() }
            }
        }

        start.countDown()
        assertTrue(writersDone.await(10, TimeUnit.SECONDS))
        resetters.forEach { it.join(5_000) }
        writerThreads.forEach { it.join(5_000) }
        recorder.disableAndReset()

        assertEquals(0, errors.get())
        assertTrue(recorder.snapshot().isEmpty)
        recorder.record(
            DpiTelemetryProtocol.TLS,
            DpiStrategy.TLS_RECORD_SPLIT,
            DpiTelemetryTraffic.SPLIT,
            100,
            2,
            40,
            60
        )
        assertTrue(recorder.snapshot().isEmpty)
    }

    @Test
    fun `autopilot proxy records failed first probe and escalated retry`() {
        val recorder = newRecorder()
        val appliedStrategies = mutableListOf<DpiStrategy>()

        runAutopilotProxy(recorder, appliedStrategies, connectionCount = 2) { index, socket ->
            readTlsClientHello(socket)
            if (index == 1) {
                socket.getOutputStream().write(
                    byteArrayOf(0x16, 0x03, 0x03, 0x00, 0x02, 0x02, 0x00)
                )
                socket.getOutputStream().flush()
                Thread.sleep(200)
            }
        }

        assertEquals(listOf(DpiStrategy.MICRO_CHUNKS), appliedStrategies)
        val snapshot = recorder.snapshot()
        assertEquals(2, snapshot.sampleCount)
        val first = snapshot.samples[0]
        assertEquals(DpiStrategy.SNI_MIDPOINT_SPLIT, first.strategy)
        assertEquals(DpiTelemetryTraffic.SPLIT, first.traffic)
        assertEquals(2, first.segmentCount)
        val second = snapshot.samples[1]
        assertEquals(DpiStrategy.MICRO_CHUNKS, second.strategy)
        assertEquals(DpiTelemetryTraffic.SPLIT, second.traffic)
        assertTrue(second.segmentCount > 2)
    }

    @Test
    fun `autopilot proxy records DIRECT fallback as original traffic`() {
        val recorder = newRecorder()
        val appliedStrategies = mutableListOf<DpiStrategy>()

        runAutopilotProxy(recorder, appliedStrategies, connectionCount = 3) { _, socket ->
            readTlsClientHello(socket)
        }

        assertTrue(appliedStrategies.isEmpty())
        val snapshot = recorder.snapshot()
        assertEquals(3, snapshot.sampleCount)
        assertEquals(DpiStrategy.SNI_MIDPOINT_SPLIT, snapshot.samples[0].strategy)
        assertEquals(DpiTelemetryTraffic.SPLIT, snapshot.samples[0].traffic)
        assertEquals(DpiStrategy.MICRO_CHUNKS, snapshot.samples[1].strategy)
        assertEquals(DpiTelemetryTraffic.SPLIT, snapshot.samples[1].traffic)
        val fallback = snapshot.samples[2]
        assertEquals(DpiTelemetryProtocol.TLS, fallback.protocol)
        assertEquals(DpiStrategy.DIRECT, fallback.strategy)
        assertEquals(DpiTelemetryTraffic.ORIGINAL, fallback.traffic)
        assertEquals(1, fallback.segmentCount)
    }

    private fun readTlsClientHello(socket: Socket) {
        val input = socket.getInputStream()
        val header = ByteArray(5)
        var got = 0
        while (got < 5) {
            val read = input.read(header, got, 5 - got)
            if (read <= 0) return
            got += read
        }
        val length = ((header[3].toInt() and 0xFF) shl 8) or (header[4].toInt() and 0xFF)
        val body = ByteArray(length)
        var filled = 0
        while (filled < length) {
            val read = input.read(body, filled, length - filled)
            if (read <= 0) return
            filled += read
        }
    }

    private fun runAutopilotProxy(
        telemetry: DpiTelemetryRecorder,
        appliedStrategies: MutableList<DpiStrategy>,
        connectionCount: Int,
        handler: (connectionIndex: Int, socket: Socket) -> Unit
    ) {
        val upstream = ServerSocket(0, 16, InetAddress.getByName("127.0.0.1"))
        val serverThread = thread(isDaemon = true) {
            runCatching {
                upstream.use { server ->
                    for (index in 0 until connectionCount) {
                        val sock = runCatching { server.accept() }.getOrNull() ?: break
                        runCatching { handler(index, sock) }
                        runCatching { sock.close() }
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
                DpiBypassConfig(
                    mode = DpiBypassMode.AUTOPILOT,
                    fragmentDelayMs = 0,
                    splitTlsRecords = false
                )
            },
            onDpiBypassApplied = { _, strategy -> appliedStrategies.add(strategy) },
            dpiTelemetry = telemetry,
            onRequestLogged = { _, _ -> }
        )
        assertTrue(proxy.start())
        try {
            val hello = buildSyntheticTlsClientHello("autopilot.example.com", extraExtensionPadding = 24)
            Socket("127.0.0.1", proxy.boundPort).use { client ->
                client.soTimeout = 4_000
                val out = client.getOutputStream()
                val input = client.getInputStream()
                out.write(
                    (
                        "CONNECT autopilot.example.com:${upstream.localPort} HTTP/1.1\r\n" +
                            "Host: autopilot.example.com\r\n\r\n"
                        ).toByteArray()
                )
                out.flush()
                val response = ByteArray(512)
                val headerLen = input.read(response)
                assertTrue(String(response, 0, headerLen).contains("200"))
                out.write(hello)
                out.flush()
                if (appliedStrategies.isNotEmpty()) {
                    val reply = ByteArray(64)
                    assertEquals(7, input.read(reply))
                } else {
                    Thread.sleep(300)
                }
            }
        } finally {
            proxy.stop()
            runCatching { upstream.close() }
            serverThread.join(2_000)
        }
    }

    private class FailingAfterNWritesOutputStream(private val successWrites: Int) : OutputStream() {
        val writeSizes = mutableListOf<Int>()
        private var writes = 0

        override fun write(b: Int) {
            write(byteArrayOf(b.toByte()), 0, 1)
        }

        override fun write(b: ByteArray, off: Int, len: Int) {
            if (writes >= successWrites) throw IOException("synthetic write failure")
            writes++
            writeSizes.add(len)
        }
    }

    private fun newRecorder(): DpiTelemetryRecorder = DpiTelemetryRecorder(
        buffer = DpiTelemetryBuffer(capacity = 16, retentionMs = 60_000L, clockMs = { 5_000L }),
        initiallyEnabled = true
    )

    private fun runTlsProxy(
        mode: DpiBypassMode,
        telemetry: DpiTelemetryRecorder,
        applied: AtomicInteger
    ) {
        val upstream = ServerSocket(0, 8, InetAddress.getByName("127.0.0.1"))
        val serverThread = thread(isDaemon = true) {
            runCatching {
                upstream.use { server ->
                    server.accept().use { sock ->
                        val input = sock.getInputStream()
                        val header = ByteArray(5)
                        var got = 0
                        while (got < 5) {
                            val read = input.read(header, got, 5 - got)
                            if (read <= 0) break
                            got += read
                        }
                        val length = ((header[3].toInt() and 0xFF) shl 8) or
                            (header[4].toInt() and 0xFF)
                        val rest = ByteArray(length)
                        var filled = 0
                        while (filled < length) {
                            val read = input.read(rest, filled, length - filled)
                            if (read <= 0) break
                            filled += read
                        }
                        sock.getOutputStream().write(
                            byteArrayOf(0x16, 0x03, 0x03, 0x00, 0x02, 0x02, 0x00)
                        )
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
                DpiBypassConfig(
                    mode = mode,
                    fragmentDelayMs = 0,
                    splitTlsRecords = false
                )
            },
            onDpiBypassApplied = { _, _ -> applied.incrementAndGet() },
            dpiTelemetry = telemetry,
            onRequestLogged = { _, _ -> }
        )
        assertTrue(proxy.start())
        try {
            val hello = buildSyntheticTlsClientHello("proxy.example.com", extraExtensionPadding = 24)
            Socket("127.0.0.1", proxy.boundPort).use { client ->
                client.soTimeout = 4_000
                val out = client.getOutputStream()
                val input = client.getInputStream()
                out.write(
                    (
                        "CONNECT proxy.example.com:${upstream.localPort} HTTP/1.1\r\n" +
                            "Host: proxy.example.com\r\n\r\n"
                        ).toByteArray()
                )
                out.flush()
                val response = ByteArray(512)
                val headerLen = input.read(response)
                assertTrue(String(response, 0, headerLen).contains("200"))
                out.write(hello)
                out.flush()
                val reply = ByteArray(64)
                assertEquals(7, input.read(reply))
            }
        } finally {
            proxy.stop()
            runCatching { upstream.close() }
            serverThread.join(2_000)
        }
    }

    private class RecordingOutputStream : OutputStream() {
        private val buffer = ByteArrayOutputStream()
        val writeSizes = mutableListOf<Int>()

        override fun write(b: Int) {
            writeSizes.add(1)
            buffer.write(b)
        }

        override fun write(b: ByteArray, off: Int, len: Int) {
            writeSizes.add(len)
            buffer.write(b, off, len)
        }

        fun toByteArray(): ByteArray = buffer.toByteArray()
    }

    private fun buildSyntheticTlsClientHello(
        hostname: String,
        extraExtensionPadding: Int = 0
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
            write(0x00)
            write(0x00)
            write((sniExtData.size shr 8) and 0xFF)
            write(sniExtData.size and 0xFF)
            write(sniExtData)
            if (extraExtensionPadding > 0) {
                write(0x00)
                write(0x15)
                write((extraExtensionPadding shr 8) and 0xFF)
                write(extraExtensionPadding and 0xFF)
                write(ByteArray(extraExtensionPadding))
            }
        }.toByteArray()

        val body = ByteArrayOutputStream().apply {
            write(0x03)
            write(0x03)
            repeat(32) { write(0x11) }
            write(0x00)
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
