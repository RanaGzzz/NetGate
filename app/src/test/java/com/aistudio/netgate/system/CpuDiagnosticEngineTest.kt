package com.aistudio.netgate.system

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

class CpuDiagnosticEngineTest {

    @Test
    fun `one-core cpu percentage can exceed 100`() {
        val engine = CpuDiagnosticEngine()
        assertEquals(25f, engine.calculateCpuPercent(500L, 2000L)!!, 0.01f)
        assertEquals(200f, engine.calculateCpuPercent(2000L, 1000L)!!, 0.01f)
        assertNull(engine.calculateCpuPercent(10L, 0L))
        assertNull(engine.calculateCpuPercent(-1L, 1000L))
    }

    @Test
    fun `total-capacity cpu percentage normalizes by cores`() {
        val engine = CpuDiagnosticEngine(coreCount = 4)
        assertEquals(25f, engine.calculateCpuPercent(1000L, 1000L, 4)!!, 0.01f)
        assertEquals(100f, engine.calculateCpuPercent(4000L, 1000L, 4)!!, 0.01f)
        assertEquals(25f, engine.calculateTotalCpuPercent(1000L, 1000L)!!, 0.01f)
        assertEquals(200f, engine.calculateOneCoreCpuPercent(2000L, 1000L)!!, 0.01f)
    }

    @Test
    fun `negative and zero deltas are handled safely`() {
        val engine = CpuDiagnosticEngine()
        assertNull(engine.calculateCpuPercent(10L, -5L))
        assertNull(engine.calculateCpuPercent(-10L, 1000L))
        assertEquals(0f, engine.calculateCpuPercent(0L, 1000L)!!, 0.01f)
    }

    @Test
    fun `sustained cpu detection`() {
        val engine = CpuDiagnosticEngine()
        val samples = listOf(10f, 40f, 45f, 50f, 30f)
        assertTrue(engine.isSustainedCpu(samples, 35f, 3))
        assertFalse(engine.isSustainedCpu(samples, 35f, 4))
        assertTrue(engine.isSustainedCpu(samples, 35f, 6000L, 2000L))
    }

    @Test
    fun `invocation and timing are not double counted`() {
        val engine = CpuDiagnosticEngine()
        engine.recordInvocation(CpuDiagnosticEngine.Component.CONNECTION_OWNER_UID)
        engine.recordTiming(CpuDiagnosticEngine.Component.CONNECTION_OWNER_UID, 100L)
        val stats = engine.getStats(CpuDiagnosticEngine.Component.CONNECTION_OWNER_UID)!!
        assertEquals(1L, stats.count)
        assertEquals(100L, stats.totalElapsedNanos)
        assertEquals(100L, stats.totalNanos)
    }

    @Test
    fun `timing-only does not add an invocation`() {
        val engine = CpuDiagnosticEngine()
        engine.recordTiming(CpuDiagnosticEngine.Component.CONNECTION_OWNER_UID, 100L)
        val stats = engine.getStats(CpuDiagnosticEngine.Component.CONNECTION_OWNER_UID)!!
        assertEquals(0L, stats.count)
        assertEquals(100L, stats.totalElapsedNanos)
    }

    @Test
    fun `counter aggregation`() {
        val engine = CpuDiagnosticEngine()
        engine.record(CpuDiagnosticEngine.Component.TUN_PACKET_PROCESSING, 100L)
        engine.record(CpuDiagnosticEngine.Component.TUN_PACKET_PROCESSING, 200L)
        val stats = engine.getStats(CpuDiagnosticEngine.Component.TUN_PACKET_PROCESSING)!!
        assertEquals(2L, stats.count)
        assertEquals(300L, stats.totalElapsedNanos)
        assertEquals(150L, stats.averageElapsedNanos)
        assertTrue(engine.snapshot().isNotEmpty())
    }

    @Test
    fun `classification never claims confirmed component cpu from elapsed duration`() {
        val engine = CpuDiagnosticEngine()
        repeat(2000) { engine.recordInvocation(CpuDiagnosticEngine.Component.ADBLOCK_RECORD_EVENT) }
        engine.recordTiming(CpuDiagnosticEngine.Component.ADBLOCK_RECORD_EVENT, 1_000_000_000L)
        val stats = engine.getStats(CpuDiagnosticEngine.Component.ADBLOCK_RECORD_EVENT)!!
        assertTrue(stats.classification == CpuDiagnosticEngine.Classification.HIGH_FREQUENCY ||
            stats.classification == CpuDiagnosticEngine.Classification.POTENTIAL)
        assertFalse(stats.classification == CpuDiagnosticEngine.Classification.CONFIRMED_EXPENSIVE)
    }

    @Test
    fun `thread safety`() {
        val engine = CpuDiagnosticEngine()
        val threads = 8
        val perThread = 1000
        val latch = CountDownLatch(threads)
        val executor = Executors.newFixedThreadPool(threads)
        val errors = AtomicInteger(0)
        repeat(threads) {
            executor.submit {
                try {
                    repeat(perThread) {
                        engine.record(CpuDiagnosticEngine.Component.CONNECTION_OWNER_UID, 50L)
                        engine.recordInvocation(CpuDiagnosticEngine.Component.OWNER_CACHE_HIT)
                        engine.recordInvocation(CpuDiagnosticEngine.Component.OWNER_CACHE_MISS)
                        engine.recordInvocation(CpuDiagnosticEngine.Component.NEGATIVE_OWNER_LOOKUP)
                    }
                } catch (t: Throwable) {
                    errors.incrementAndGet()
                } finally {
                    latch.countDown()
                }
            }
        }
        assertTrue(latch.await(30, TimeUnit.SECONDS))
        executor.shutdown()
        assertEquals(0, errors.get())
        val stats = engine.getStats(CpuDiagnosticEngine.Component.CONNECTION_OWNER_UID)!!
        assertEquals((threads * perThread).toLong(), stats.count)
        assertEquals((threads * perThread).toLong(), engine.getStats(CpuDiagnosticEngine.Component.OWNER_CACHE_HIT)!!.count)
    }

    @Test
    fun `privacy safe report generation`() {
        val engine = CpuDiagnosticEngine()
        engine.record(CpuDiagnosticEngine.Component.TUN_PACKET_PROCESSING, 10L)
        val text = engine.toText()
        assertFalse(text.contains("192.168."))
        assertFalse(text.contains("@"))
        val report = engine.generateReport()
        assertTrue(report.privacySafe)
        assertNotNull(report.components)
    }

    @Test
    fun `monitoring lifecycle cancellation and repeated stop destroy`() {
        val engine = CpuDiagnosticEngine()
        assertFalse(engine.isMonitoring)
        engine.start(1000L)
        assertTrue(engine.isMonitoring)
        assertNotNull(engine.sampleNow())
        engine.stop()
        assertFalse(engine.isMonitoring)
        engine.stop()
        engine.destroy()
        engine.destroy()
        assertFalse(engine.isMonitoring)
    }

    @Test
    fun `negative cpu provider reading does not become zero percent`() {
        val engine = CpuDiagnosticEngine(cpuTimeProvider = { -1L })
        assertNull(engine.sampleNow().cpuPercent)
        // A later valid reading establishes the baseline instead of reporting 0%.
        var calls = 0
        val validEngine = CpuDiagnosticEngine(cpuTimeProvider = {
            calls++
            if (calls == 1) -1L else 100L
        }, clock = { if (calls <= 1) 1000L else 2000L })
        assertNull(validEngine.sampleNow().cpuPercent)
        assertNull(validEngine.sampleNow().cpuPercent) // first valid reading only establishes baseline
    }

    @Test
    fun `sustained duration is consistent`() {
        val engine = CpuDiagnosticEngine()
        engine.start(1000L)
        engine.stop()
        val first = engine.sustainedDurationMs()
        val second = engine.sustainedDurationMs()
        assertEquals(first, second)
    }

    @Test
    fun repeatedStartKeepsOwnershipCountCorrect() {
        val engine = CpuDiagnosticEngine()
        assertTrue(engine.start())
        assertFalse(engine.start())
        assertFalse(engine.start())
        assertTrue(engine.isMonitoring)
        engine.stop()
        assertTrue(engine.isMonitoring)
        engine.stop()
        assertTrue(engine.isMonitoring)
        engine.stop()
        assertFalse(engine.isMonitoring)
        engine.stop()
        assertFalse(engine.isMonitoring)
    }

    @Test
    fun doubleReleaseDoesNotGoNegativeOrStopOtherConsumer() {
        val engine = CpuDiagnosticEngine()
        assertTrue(engine.start())
        assertFalse(engine.start())
        engine.stop()
        assertTrue(engine.isMonitoring)
        engine.stop()
        assertFalse(engine.isMonitoring)
        engine.stop()
        engine.stop()
        assertFalse(engine.isMonitoring)
    }

    @Test
    fun concurrentStartAndReleaseIsSafe() {
        val engine = CpuDiagnosticEngine()
        val threads = 8
        val latch = CountDownLatch(threads)
        val executor = Executors.newFixedThreadPool(threads)
        val errors = AtomicInteger(0)
        repeat(threads) {
            executor.submit {
                try {
                    repeat(50) {
                        engine.start()
                        engine.stop()
                    }
                } catch (t: Throwable) {
                    errors.incrementAndGet()
                } finally {
                    latch.countDown()
                }
            }
        }
        assertTrue(latch.await(60, TimeUnit.SECONDS))
        executor.shutdown()
        assertEquals(0, errors.get())
        assertFalse(engine.isMonitoring)
    }

    @Test
    fun diagnosticCancellationReleasesOwnership() {
        val engine = CpuDiagnosticEngine()
        assertFalse(engine.isMonitoring)
        engine.startDiagnosticSession(60_000L, 100L)
        assertTrue(waitUntil(3_000L) { engine.isDiagnosticRunning && engine.isMonitoring })
        engine.cancelDiagnosticSession()
        assertTrue(waitUntil(3_000L) { !engine.isDiagnosticRunning })
        assertTrue("cancellation must release monitoring", waitUntil(3_000L) { !engine.isMonitoring })
    }

    @Test
    fun diagnosticExceptionReleasesOwnership() {
        val calls = AtomicInteger(0)
        val engine = CpuDiagnosticEngine(cpuTimeProvider = {
            if (calls.incrementAndGet() >= 2) throw IllegalStateException("boom")
            100L
        })
        engine.startDiagnosticSession(5_000L, 100L)
        assertTrue(waitUntil(3_000L) { !engine.isDiagnosticRunning })
        assertTrue("an exception must release monitoring", waitUntil(3_000L) { !engine.isMonitoring })
    }

    @Test
    fun finalConsumerReleaseStopsSampler() {
        val engine = CpuDiagnosticEngine()
        assertTrue(engine.start())
        assertTrue(engine.isMonitoring)
        engine.stop()
        assertFalse(engine.isMonitoring)
    }

    @Test
    fun oneConsumerReleaseDoesNotStopWhileAnotherOwns() {
        val engine = CpuDiagnosticEngine()
        assertTrue(engine.start())
        assertFalse(engine.start())
        engine.stop()
        assertTrue(engine.isMonitoring)
        engine.stop()
        assertFalse(engine.isMonitoring)
    }

    private fun waitUntil(timeoutMs: Long, condition: () -> Boolean): Boolean {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            if (condition()) return true
            Thread.sleep(10)
        }
        return condition()
    }
}
