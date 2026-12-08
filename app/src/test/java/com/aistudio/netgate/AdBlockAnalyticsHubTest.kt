package com.aistudio.netgate

import com.aistudio.netgate.data.model.AdBlockReason
import com.aistudio.netgate.data.model.DnsQueryStatus
import com.aistudio.netgate.service.AdBlockAnalyticsHub
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors

class AdBlockAnalyticsHubTest {

    @Before
    fun setUp() {
        AdBlockAnalyticsHub.clear()
    }

    @After
    fun tearDown() {
        AdBlockAnalyticsHub.clear()
    }

    private fun record(domain: String, times: Int = 1) {
        repeat(times) {
            AdBlockAnalyticsHub.recordEvent(
                domain = domain,
                status = DnsQueryStatus.BLOCKED_AD,
                blockReason = AdBlockReason.ADS,
                filterListName = "Test",
                appPackage = "com.example.app",
                appName = "Example"
            )
        }
    }

    @Test
    fun `counters and top ten ordering are preserved`() {
        for (i in 1..12) record("dom$i.example.com", times = i)

        AdBlockAnalyticsHub.flushSnapshot()
        val summary = AdBlockAnalyticsHub.summaryFlow.value

        assertEquals(78L, summary.totalRequests)
        assertEquals(78L, summary.totalBlockedRequests)
        assertEquals(78L, summary.adsBlocked)
        assertEquals(10, summary.topBlockedDomains.size)
        assertEquals((12 downTo 3).map { "dom$it.example.com" }, summary.topBlockedDomains.map { it.domain })
    }

    @Test
    fun `hit map trims to bounded size`() {
        repeat(4_200) { index ->
            record("hit$index.example.com")
        }

        AdBlockAnalyticsHub.flushSnapshot()
        val summary = AdBlockAnalyticsHub.summaryFlow.value

        assertEquals(4_200L, summary.totalRequests)
        assertTrue(summary.topBlockedDomains.size <= 10)
    }

    @Test
    fun `domain retention trims lowest hit domains`() {
        for (i in 0 until 2_100) {
            record("domain$i.example.com", times = if (i < 10) 100 else 1)
        }

        AdBlockAnalyticsHub.flushSnapshot()
        val domains = AdBlockAnalyticsHub.summaryFlow.value.topBlockedDomains.map { it.domain }

        assertTrue(domains.all { it.startsWith("domain") && it.removePrefix("domain").removeSuffix(".example.com").toInt() < 10 })
    }

    @Test
    fun `snapshot publishing is coalesced`() {
        record("first.example.com")
        record("second.example.com")

        assertEquals(0L, AdBlockAnalyticsHub.summaryFlow.value.totalRequests)

        AdBlockAnalyticsHub.flushSnapshot()
        assertEquals(2L, AdBlockAnalyticsHub.summaryFlow.value.totalRequests)
    }

    @Test
    fun `concurrent updates preserve counters`() {
        val executor = Executors.newFixedThreadPool(8)
        val latch = CountDownLatch(8)
        repeat(8) { worker ->
            executor.submit {
                try {
                    repeat(1_000) {
                        AdBlockAnalyticsHub.recordEvent(
                            domain = "worker$worker.example.com",
                            status = DnsQueryStatus.BLOCKED_AD,
                            blockReason = AdBlockReason.ADS,
                            filterListName = "Test",
                            appPackage = "com.example.app",
                            appName = "Example"
                        )
                    }
                } finally {
                    latch.countDown()
                }
            }
        }
        latch.await()
        executor.shutdown()

        AdBlockAnalyticsHub.flushSnapshot()
        assertEquals(8_000L, AdBlockAnalyticsHub.summaryFlow.value.totalRequests)
        assertEquals(8_000L, AdBlockAnalyticsHub.summaryFlow.value.totalBlockedRequests)
    }
}
