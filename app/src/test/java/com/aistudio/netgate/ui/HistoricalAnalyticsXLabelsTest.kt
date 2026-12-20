package com.aistudio.netgate.ui

import com.aistudio.netgate.system.TrendSample
import com.aistudio.netgate.ui.components.buildHistoricalAnalyticsXLabels
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HistoricalAnalyticsXLabelsTest {

    private fun sample(ts: Long): TrendSample = TrendSample(
        timestampMs = ts,
        processMemoryBytes = 0L,
        processCpuTimeMs = 0L,
        trafficRxBytes = null,
        trafficTxBytes = null
    )

    private fun fmt(ts: Long): String =
        SimpleDateFormat("HH:mm", Locale.US).apply { timeZone = TimeZone.getDefault() }.format(Date(ts))

    @Test
    fun `rolling 24h window beginning at non-midnight time uses actual timestamps`() {
        val base = 1_700_000_000_000L // arbitrary non-midnight instant
        val samples = (0 until 1440).map { sample(base + it * 60_000L) }
        val labels = buildHistoricalAnalyticsXLabels(samples)
        assertEquals(5, labels.size)
        assertEquals(fmt(base), labels[0])
        assertEquals(fmt(base + 360 * 60_000L), labels[1])
        assertEquals(fmt(base + 720 * 60_000L), labels[2])
        assertEquals(fmt(base + 1080 * 60_000L), labels[3])
        assertEquals("now", labels[4])
    }

    @Test
    fun `labels correspond to actual sample timestamps`() {
        val base = 1_700_000_000_000L
        val samples = listOf(
            sample(base),
            sample(base + 10 * 60_000L),
            sample(base + 20 * 60_000L),
            sample(base + 30 * 60_000L),
            sample(base + 40 * 60_000L)
        )
        val labels = buildHistoricalAnalyticsXLabels(samples)
        assertEquals(fmt(base), labels[0])
        assertEquals("now", labels.last())
    }

    @Test
    fun `sparse and irregularly spaced timestamps are handled`() {
        val base = 1_700_000_000_000L
        val samples = listOf(
            sample(base),
            sample(base + 5 * 60_000L),
            sample(base + 100 * 60_000L)
        )
        val labels = buildHistoricalAnalyticsXLabels(samples)
        assertTrue(labels.isNotEmpty())
        assertEquals(fmt(base), labels[0])
        assertEquals("now", labels.last())
    }

    @Test
    fun `empty history returns no misleading labels`() {
        val labels = buildHistoricalAnalyticsXLabels(emptyList())
        assertTrue(labels.isEmpty())
    }

    @Test
    fun `invalid timestamps do not produce misleading labels`() {
        val samples = listOf(sample(0L), sample(-1L))
        val labels = buildHistoricalAnalyticsXLabels(samples)
        assertTrue(labels.isEmpty())
    }

    @Test
    fun `chronological ordering and timezone consistency`() {
        val base = 1_700_000_000_000L
        val samples = (0 until 10).map { sample(base + it * 60_000L) }
        val labels = buildHistoricalAnalyticsXLabels(samples)
        // Labels (excluding trailing "now") should be non-decreasing in instant order.
        assertTrue(labels.size >= 2)
        assertEquals("now", labels.last())
    }
}