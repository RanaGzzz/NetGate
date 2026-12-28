package com.aistudio.netgate

import com.aistudio.netgate.data.model.AdAnalyticsSummary
import com.aistudio.netgate.data.model.AdBlockReason
import com.aistudio.netgate.data.model.UsageTimeRange
import com.aistudio.netgate.ui.components.AnalyticsTimeBucket
import com.aistudio.netgate.ui.components.bucketAnalyticsTimestamps
import com.aistudio.netgate.ui.components.domainReasonLabel
import com.aistudio.netgate.ui.components.formatInsightCount
import com.aistudio.netgate.ui.components.timelineBarFractions
import org.junit.Assert.assertEquals
import org.junit.Test

class ProtectionInsightsFormattingTest {

    @Test
    fun `count formatting uses grouping and clamps negative values`() {
        assertEquals("0", formatInsightCount(-3L))
        assertEquals("123", formatInsightCount(123L))
        assertEquals("12,345", formatInsightCount(12_345L))
    }

    @Test
    fun `reason label shows allowed reason as policy`() {
        assertEquals("Policy", domainReasonLabel(AdBlockReason.NONE))
        assertEquals("Tracker", domainReasonLabel(AdBlockReason.TRACKER))
    }

    @Test
    fun `timeline fractions normalize against maximum bucket`() {
        val buckets = listOf(
            AnalyticsTimeBucket(requestCount = 0L, blockedCount = 0L),
            AnalyticsTimeBucket(requestCount = 10L, blockedCount = 5L),
            AnalyticsTimeBucket(requestCount = 5L, blockedCount = 0L)
        )
        assertEquals(listOf(0f, 1f, 0.5f), timelineBarFractions(buckets, useBlocked = false))
        assertEquals(listOf(0f, 1f, 0f), timelineBarFractions(buckets, useBlocked = true))
    }

    @Test
    fun `empty timeline produces zero fractions`() {
        val buckets = listOf(AnalyticsTimeBucket(0L, 0L), AnalyticsTimeBucket(0L, 0L))
        assertEquals(listOf(0f, 0f), timelineBarFractions(buckets, useBlocked = false))
    }

    @Test
    fun `timeline uses only retained in-range timestamps`() {
        val now = 1_000_000_000L
        val analytics = AdAnalyticsSummary(
            requestTimestamps = listOf(now - 1_000L, now - 40L * 24 * 60 * 60 * 1000L),
            blockedTimestamps = listOf(now - 1_000L)
        )
        val result = bucketAnalyticsTimestamps(
            analytics.requestTimestamps,
            analytics.blockedTimestamps,
            UsageTimeRange.LAST_24H,
            now
        )
        assertEquals(1L, result.buckets.sumOf { it.requestCount })
        assertEquals(1L, result.buckets.sumOf { it.blockedCount })
    }
}
