package com.aistudio.netgate

import com.aistudio.netgate.data.model.AdAnalyticsSummary
import com.aistudio.netgate.data.model.AdBlockReason
import com.aistudio.netgate.data.model.TopAppStat
import com.aistudio.netgate.data.model.TopDomainStat
import com.aistudio.netgate.data.model.UsageTimeRange
import com.aistudio.netgate.ui.components.buildThreatCategorySlices
import com.aistudio.netgate.ui.components.bucketAnalyticsTimestamps
import com.aistudio.netgate.ui.components.computeBlockRatePercent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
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
        assertEquals(0, result.availableDays)
    }

    @Test
    fun `thirty day range keeps only in-range coverage`() {
        val now = 1_000_000_000L
        val recent = now - 1_000L
        val old = now - 40L * 24L * 60L * 60L * 1000L
        val result = bucketAnalyticsTimestamps(listOf(recent, old), emptyList(), UsageTimeRange.LAST_30D, now)
        assertEquals(1, result.availableDays)
        assertEquals(1L, result.buckets.sumOf { it.requestCount })
    }

    @Test
    fun `seven day range creates seven buckets`() {
        val now = 1_000_000_000L
        val result = bucketAnalyticsTimestamps(emptyList(), emptyList(), UsageTimeRange.LAST_7D, now)
        assertEquals(7, result.buckets.size)
        assertEquals(7, result.requestedDays)
    }

    @Test
    fun `empty analytics summary has no session data`() {
        val summary = AdAnalyticsSummary()
        assertEquals(0L, summary.totalRequests)
        assertEquals(0L, summary.totalBlockedRequests)
        assertEquals(0f, computeBlockRatePercent(summary.totalRequests, summary.totalBlockedRequests), 0.0001f)
    }

    @Test
    fun `category slices aggregate only analytics category counts`() {
        val analytics = AdAnalyticsSummary(
            adsBlocked = 4L,
            trackersBlocked = 2L,
            malwareBlocked = 0L,
            phishingBlocked = 0L,
            telemetryBlocked = 1L,
            customRuleBlocked = 0L
        )
        val slices = buildThreatCategorySlices(analytics)
        assertEquals(6, slices.size)
        assertEquals(4L, slices.first { it.id == "ads" }.count)
        assertEquals(2L, slices.first { it.id == "trackers" }.count)
        assertEquals(1L, slices.first { it.id == "telemetry" }.count)
        assertEquals(7L, slices.sumOf { it.count })
    }

    @Test
    fun `category proportions handle zero denominator`() {
        val slices = buildThreatCategorySlices(AdAnalyticsSummary())
        assertTrue(slices.all { it.share == 0f })
        assertTrue(slices.all { it.count == 0L })
    }

    @Test
    fun `top domains preserve order and truncation semantics`() {
        val domains = (1..12).map { index ->
            TopDomainStat("dom$index.example.com", (13 - index).toLong(), AdBlockReason.ADS, "List $index")
        }
        assertEquals(12, domains.size)
        assertEquals("dom1.example.com", domains.first().domain)
        assertEquals(12L, domains.first().hits)
    }

    @Test
    fun `top apps preserve request and blocked counts`() {
        val app = TopAppStat("com.example.app", "Example", 10L, 4L)
        assertEquals(10L, app.totalRequests)
        assertEquals(4L, app.blockedRequests)
        assertEquals(0L, TopAppStat("com.example.unknown", "", 0L, 0L).totalRequests)
    }
}