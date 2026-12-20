package com.aistudio.netgate.ui

import com.aistudio.netgate.system.TrendSample
import com.aistudio.netgate.ui.components.ChartAxis
import com.aistudio.netgate.ui.components.ChartSeries
import com.aistudio.netgate.ui.components.netChartRange
import com.aistudio.netgate.ui.components.processRamChartRange
import com.aistudio.netgate.ui.components.processRamChartAxisRange
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ProcessRamChartScalingTest {

    private fun ramValues(vararg mb: Float): List<Float?> = mb.toList()

    @Test
    fun `constant RAM range is not pinned to top`() {
        val values = ramValues(146.5f, 146.5f, 146.5f, 146.5f)
        val (minFixed, maxFixed) = processRamChartRange(values)
        assertTrue(minFixed < 146.5f)
        assertTrue(maxFixed > 146.5f)
        val (lo, hi) = processRamChartAxisRange(values)
        val mapped = (146.5f - lo) / (hi - lo)
        assertTrue(mapped in 0.4f..0.6f)
    }

    @Test
    fun `nearly constant RAM uses tightened range`() {
        val values = ramValues(100f, 101f, 100.5f, 100.2f)
        val (minFixed, maxFixed) = processRamChartRange(values)
        // range fraction < 0.02 -> minFixed = max * 0.85
        assertTrue(minFixed > 0f)
        assertTrue(maxFixed > minFixed)
        val (lo, hi) = processRamChartAxisRange(values)
        // value should sit in the middle third
        val midValue = 100.5f
        val mapped = (midValue - lo) / (hi - lo)
        assertTrue(mapped in 0.3f..0.7f)
    }

    @Test
    fun `meaningfully varying RAM scales from zero`() {
        val values = ramValues(80f, 120f, 100f, 110f)
        val (minFixed, maxFixed) = processRamChartRange(values)
        assertEquals(0f, minFixed, 0.001f)
        assertTrue(maxFixed >= 120f)
        val (lo, hi) = processRamChartAxisRange(values)
        assertEquals(0f, lo, 0.001f)
    }

    @Test
    fun `low RAM values handled`() {
        val values = ramValues(1f, 1f, 1f)
        val (minFixed, maxFixed) = processRamChartRange(values)
        assertTrue(maxFixed >= 1f)
        assertTrue(minFixed < maxFixed)
    }

    @Test
    fun `high RAM values handled`() {
        val values = ramValues(680f, 680f, 680f)
        val (minFixed, maxFixed) = processRamChartRange(values)
        assertTrue(minFixed > 0f)
        assertTrue(maxFixed > 680f)
    }

    @Test
    fun `both affected chart configurations stay independent`() {
        val values = ramValues(150f, 150f, 150f)
        // LEFT axis config (HistoricalAnalytics)
        val leftSeries = listOf(
            ChartSeries("Process RAM", com.aistudio.netgate.ui.theme.DataAccent, values, ChartAxis.LEFT,
                minFixed = processRamChartRange(values).first, maxFixed = processRamChartRange(values).second, unit = "MB")
        )
        val (lLo, lHi) = netChartRange(leftSeries, ChartAxis.LEFT)
        // RIGHT axis config (CpuProcessHealth)
        val rightSeries = listOf(
            ChartSeries("Process RAM", com.aistudio.netgate.ui.theme.WifiAccent, values, ChartAxis.RIGHT,
                minFixed = processRamChartRange(values).first, maxFixed = processRamChartRange(values).second, unit = "MB")
        )
        val (rLo, rHi) = netChartRange(rightSeries, ChartAxis.RIGHT)
        assertEquals(lLo, rLo, 0.001f)
        assertEquals(lHi, rHi, 0.001f)
        // CPU axis on LEFT remains separate and unaffected
        val cpuSeries = listOf(
            ChartSeries("CPU delta", com.aistudio.netgate.ui.theme.EmeraldPrimary,
                listOf(0f, 0f, 0f), ChartAxis.LEFT, minFixed = 0f, unit = "ms/2s")
        )
        val (cLo, cHi) = netChartRange(cpuSeries, ChartAxis.LEFT)
        assertEquals(0f, cLo, 0.001f)
        assertEquals(1f, cHi, 0.001f)
    }

    @Test
    fun `unrelated NetChart scaling unchanged for constant cpu deltas`() {
        val series = listOf(
            ChartSeries("CPU delta", com.aistudio.netgate.ui.theme.EmeraldPrimary,
                listOf(5f, 5f, 5f), ChartAxis.LEFT, minFixed = 0f, unit = "ms/2s")
        )
        val (lo, hi) = netChartRange(series, ChartAxis.LEFT)
        // minFixed=0 pinned, all-equal max=6 -> range [0,6]
        assertEquals(0f, lo, 0.001f)
        assertEquals(6f, hi, 0.001f)
    }
}
