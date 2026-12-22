package com.aistudio.netgate.system

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CpuPercentageConsistencyTest {

    private fun sample(ts: Long, cpu: Long) = SystemHistorySample(
        timestampMs = ts,
        batteryPercent = 80,
        batteryTempC = 30f,
        thermalStatus = 0,
        processMemoryBytes = 100L * 1024L * 1024L,
        cpuTimeMs = cpu
    )

    @Test
    fun `total capacity normalizes by core count`() {
        // 500 ms cpu over 1000 ms wall on 4 cores => 12.5% total capacity
        assertEquals(12.5f, totalCpuCapacityPercent(500L, 1000L, 4)!!, 0.01f)
    }

    @Test
    fun `one core versus total capacity semantics`() {
        val history = listOf(sample(1_000L, 1_000L), sample(3_000L, 3_000L))
        // cpu delta 2000 over 2000 ms wall = 100% of one core
        assertEquals(100f, CpuEstimate.oneCorePercent(history)!!, 0.01f)
        // on 4 cores that is 25% total capacity
        assertEquals(25f, CpuEstimate.percent(history, 4)!!, 0.01f)
    }

    @Test
    fun `zero or invalid preceding sample returns null`() {
        val history = listOf(sample(1_000L, 0L), sample(3_000L, 500L))
        assertNull(CpuEstimate.percent(history))
        assertNull(totalCpuCapacityPercent(-1L, 2000L, 4))
    }

    @Test
    fun `widened last valid pair handling`() {
        val history = listOf(
            sample(1_000L, 1_000L),
            sample(2_000L, 0L),       // unusable
            sample(4_000L, 2_000L)    // uses 1_000 -> 2_000 over 3_000 ms
        )
        val (prev, last) = CpuEstimate.lastValidPair(history)!!
        assertEquals(1_000L, prev.timestampMs)
        assertEquals(4_000L, last.timestampMs)
        // cpu delta 1000 over 3000 ms = 33.33% one core
        assertEquals(33.33f, CpuEstimate.oneCorePercent(history)!!, 0.1f)
    }

    @Test
    fun `clamping at 100 percent`() {
        // 5000 ms cpu over 1000 ms wall on 1 core would be 500%, clamped to 100
        assertEquals(100f, totalCpuCapacityPercent(5000L, 1000L, 1)!!, 0.01f)
    }

    @Test
    fun `invalid wall or negative cpu returns null`() {
        assertNull(totalCpuCapacityPercent(100L, 0L, 2))
        assertNull(totalCpuCapacityPercent(-1L, 1000L, 2))
    }

    @Test
    fun `agreement between wave style calculation and CpuEstimate`() {
        val history = listOf(sample(1_000L, 1_000L), sample(3_000L, 1_840L))
        val cores = 4
        // wave-style per-interval using widened/adjacent pair
        val prev = history[0]; val curr = history[1]
        val dt = curr.timestampMs - prev.timestampMs
        val dCpu = curr.cpuTimeMs - prev.cpuTimeMs
        val waveValue = totalCpuCapacityPercent(dCpu, dt, cores)
        val estimate = CpuEstimate.percent(history, cores)
        assertEquals(estimate, waveValue)
    }

    @Test
    fun `sustained detection uses total capacity basis`() {
        // Verify calculateCpuPercent semantics directly (sustained now uses coreCount, not 1).
        val total = CpuDiagnosticEngine.calculateCpuPercent(1000L, 1000L, 2)
        assertEquals(50f, total!!, 0.01f)
        val oneCore = CpuDiagnosticEngine.calculateCpuPercent(1000L, 1000L, 1)
        assertEquals(100f, oneCore!!, 0.01f)
        // Total (50) >= 35 threshold; one-core (100) also >= 35 but basis differs on multi-core.
        assertTrue(total >= CpuDiagnosticEngine.SUSTAINED_CPU_THRESHOLD_PERCENT)
    }
}
