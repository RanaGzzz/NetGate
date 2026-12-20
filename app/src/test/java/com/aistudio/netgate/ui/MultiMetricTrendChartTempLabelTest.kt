package com.aistudio.netgate.ui

import com.aistudio.netgate.system.SystemHistorySample
import com.aistudio.netgate.ui.components.multiMetricTempLabel
import com.aistudio.netgate.ui.components.multiMetricTempValues
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MultiMetricTrendChartTempLabelTest {

    private fun sample(cpu: Float?, batt: Float?) = SystemHistorySample(
        timestampMs = 1_000L,
        batteryPercent = 80,
        batteryTempC = batt,
        thermalStatus = 0,
        processMemoryBytes = 100L * 1024L * 1024L,
        cpuTempC = cpu
    )

    @Test
    fun `cpu temperature available labels cpu`() {
        val samples = listOf(sample(42f, 30f), sample(43f, 31f))
        assertEquals("CPU Temp °C", multiMetricTempLabel(samples))
        assertEquals(listOf(42f, 43f), multiMetricTempValues(samples))
    }

    @Test
    fun `cpu unavailable battery available labels battery`() {
        val samples = listOf(sample(null, 30f), sample(null, 31f))
        assertEquals("Battery Temp °C", multiMetricTempLabel(samples))
        assertEquals(listOf(30f, 31f), multiMetricTempValues(samples))
    }

    @Test
    fun `both unavailable returns null and no values`() {
        val samples = listOf(sample(null, null), sample(null, null))
        assertNull(multiMetricTempLabel(samples))
        assertTrue(multiMetricTempValues(samples).all { it == null })
    }

    @Test
    fun `empty history`() {
        val samples = emptyList<SystemHistorySample>()
        assertNull(multiMetricTempLabel(samples))
        assertTrue(multiMetricTempValues(samples).isEmpty())
    }

    @Test
    fun `no valid temperature values`() {
        val samples = listOf(sample(null, null))
        assertNull(multiMetricTempLabel(samples))
    }

    @Test
    fun `mixed samples with changing fallback availability`() {
        val samples = listOf(sample(42f, 30f), sample(null, 31f))
        // CPU present somewhere -> CPU selected for whole series; missing CPU stays a gap
        assertEquals("CPU Temp °C", multiMetricTempLabel(samples))
        assertEquals(listOf(42f, null), multiMetricTempValues(samples))
    }

    @Test
    fun `label matches plotted source`() {
        val cpuOnly = listOf(sample(50f, null))
        assertEquals("CPU Temp °C", multiMetricTempLabel(cpuOnly))
        val battOnly = listOf(sample(null, 25f))
        assertEquals("Battery Temp °C", multiMetricTempLabel(battOnly))
    }
}
