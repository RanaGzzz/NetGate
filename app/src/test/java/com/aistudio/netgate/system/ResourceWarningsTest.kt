package com.aistudio.netgate.system

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ResourceWarningsTest {

    private fun sample(timestampMs: Long, cpuTimeMs: Long) = SystemHistorySample(
        timestampMs = timestampMs,
        batteryPercent = 80,
        batteryTempC = 30f,
        thermalStatus = 0,
        processMemoryBytes = 100L * 1024L * 1024L,
        cpuTimeMs = cpuTimeMs
    )

    @Test
    fun `cpu estimate is the cpu delta over the wall window`() {
        val history = listOf(sample(1_000L, 1_000L), sample(3_000L, 1_500L))

        assertEquals(25f, CpuEstimate.oneCorePercent(history)!!, 0.01f)
        assertEquals(25f / Runtime.getRuntime().availableProcessors().coerceAtLeast(1), CpuEstimate.percent(history)!!, 0.01f)
        assertEquals(2_000L, CpuEstimate.windowMs(history))
    }

    @Test
    fun `cpu estimate needs two usable samples`() {
        assertNull(CpuEstimate.percent(emptyList()))
        assertNull(CpuEstimate.percent(listOf(sample(1_000L, 1_000L))))
        assertNull(CpuEstimate.percent(listOf(sample(1_000L, 0L), sample(3_000L, 0L))))
    }

    @Test
    fun `no warnings without measurements or thresholds`() {
        assertTrue(ResourceWarningPolicy.evaluate(ResourceWarningInput()).isEmpty())
        assertTrue(
            ResourceWarningPolicy.evaluate(
                ResourceWarningInput(
                    processMemoryBytes = 300L * 1024L * 1024L,
                    cpuEstimatePercent = 10f,
                    openFileDescriptorCount = 200,
                    recoveries = 1
                )
            ).isEmpty()
        )
    }

    @Test
    fun `memory warnings respect warning and critical thresholds`() {
        val warning = ResourceWarningPolicy.evaluate(
            ResourceWarningInput(processMemoryBytes = ResourceWarningPolicy.MEMORY_WARNING_BYTES)
        ).single()
        assertEquals(ResourceWarningKind.MEMORY, warning.kind)
        assertEquals(ResourceWarningSeverity.WARNING, warning.severity)

        val critical = ResourceWarningPolicy.evaluate(
            ResourceWarningInput(processMemoryBytes = ResourceWarningPolicy.MEMORY_CRITICAL_BYTES)
        ).single()
        assertEquals(ResourceWarningSeverity.CRITICAL, critical.severity)
    }

    @Test
    fun `a missing cpu measurement never warns`() {
        assertTrue(
            ResourceWarningPolicy.evaluate(ResourceWarningInput(cpuEstimatePercent = null)).isEmpty()
        )
    }

    @Test
    fun `cpu warnings use the estimate`() {
        val warning = ResourceWarningPolicy.evaluate(
            ResourceWarningInput(cpuEstimatePercent = ResourceWarningPolicy.CPU_WARNING_PERCENT)
        ).single()
        assertEquals(ResourceWarningKind.CPU, warning.kind)
        assertEquals(ResourceWarningSeverity.WARNING, warning.severity)

        val critical = ResourceWarningPolicy.evaluate(
            ResourceWarningInput(cpuEstimatePercent = ResourceWarningPolicy.CPU_CRITICAL_PERCENT)
        ).single()
        assertEquals(ResourceWarningSeverity.CRITICAL, critical.severity)
    }

    @Test
    fun `descriptor and recovery thresholds warn and escalate`() {
        val fd = ResourceWarningPolicy.evaluate(
            ResourceWarningInput(openFileDescriptorCount = ResourceWarningPolicy.FD_CRITICAL_COUNT)
        ).single()
        assertEquals(ResourceWarningKind.FILE_DESCRIPTORS, fd.kind)
        assertEquals(ResourceWarningSeverity.CRITICAL, fd.severity)

        val restarts = ResourceWarningPolicy.evaluate(
            ResourceWarningInput(recoveries = ResourceWarningPolicy.RECOVERY_WARNING_COUNT)
        ).single()
        assertEquals(ResourceWarningKind.RESTARTS, restarts.kind)
        assertEquals(ResourceWarningSeverity.WARNING, restarts.severity)
    }

    @Test
    fun `critical warnings are listed before warnings`() {
        val warnings = ResourceWarningPolicy.evaluate(
            ResourceWarningInput(
                processMemoryBytes = ResourceWarningPolicy.MEMORY_WARNING_BYTES,
                openFileDescriptorCount = ResourceWarningPolicy.FD_CRITICAL_COUNT
            )
        )

        assertEquals(2, warnings.size)
        assertEquals(ResourceWarningSeverity.CRITICAL, warnings.first().severity)
    }
}
