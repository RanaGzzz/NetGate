package com.aistudio.netgate

import com.aistudio.netgate.data.model.AdAnalyticsSummary
import com.aistudio.netgate.data.model.UsageTimeRange
import com.aistudio.netgate.ui.components.bucketAnalyticsTimestamps
import com.aistudio.netgate.ui.components.computeBlockRatePercent
import org.junit.Assert.assertEquals
import org.junit.Test

class AdBlockAnalyticsSummarySemanticsTest {

    @Test
    fun `block rate is zero when there are no requests or blocks`() {
        assertEquals(0f, computeBlockRatePercent(0L, 0L), 0.0001f)
    }

    @Test
    fun `block rate handles blocked decisions without requests`() {
        assertEquals(100f, computeBlockRatePercent(0L, 3L), 0.0001f)
    }

    @Test
    fun `block rate computes matched blocked decisions over requests`() {
        assertEquals(25f, computeBlockRatePercent(100L, 25L), 0.0001f)
    }

    @Test
    fun `bucket helper keeps request and blocked series distinct`() {
        val now = 1_000_000_000L
        val start = now - 24L * 60L * 60L * 1000L
        val requests = listOf(start + 1_000L, start + 70 * 60 * 1000L)
        val blocked = listOf(start + 1_000L)
        val result = bucketAnalyticsTimestamps(requests, blocked, UsageTimeRange.LAST_24H, now)
        assertEquals(2, result.buckets.sumOf { it.requestCount })
        assertEquals(1, result.buckets.sumOf { it.blockedCount })
        assertEquals(1L, result.buckets[0].requestCount)
        assertEquals(1L, result.buckets[0].blockedCount)
        assertEquals(1L, result.buckets[1].requestCount)
        assertEquals(0L, result.buckets[1].blockedCount)
    }

    @Test
    fun `bucket helper ignores timestamps outside the current range`() {
        val now = 1_000_000_000L
        val requests = listOf(now - 30L * 24L * 60L * 60L * 1000L)
        val result = bucketAnalyticsTimestamps(requests, emptyList(), UsageTimeRange.LAST_24H, now)
        assertEquals(0L, result.buckets.sumOf { it.requestCount })
        assertEquals(0L, result.buckets.sumOf { it.blockedCount })
    }

    @Test
    fun `empty analytics summary has no session data`() {
        val summary = AdAnalyticsSummary()
        assertEquals(0L, summary.totalRequests)
        assertEquals(0L, summary.totalBlockedRequests)
        assertEquals(0f, computeBlockRatePercent(summary.totalRequests, summary.totalBlockedRequests), 0.0001f)
    }
}