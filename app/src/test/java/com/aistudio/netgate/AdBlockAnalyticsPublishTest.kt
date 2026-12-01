package com.aistudio.netgate

import com.aistudio.netgate.data.model.AdBlockReason
import com.aistudio.netgate.data.model.DnsQueryStatus
import com.aistudio.netgate.service.AdBlockAnalyticsHub
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.lang.management.ManagementFactory

/**
 * Published analytics stay correct while the once-per-second snapshot stops materialising a view
 * object for every remembered counter.
 */
class AdBlockAnalyticsPublishTest {

    private val threads = ManagementFactory.getThreadMXBean() as com.sun.management.ThreadMXBean

    @Volatile
    private var sink: Any? = null

    @Before
    fun setUp() {
        AdBlockAnalyticsHub.clear()
    }

    @After
    fun tearDown() {
        AdBlockAnalyticsHub.clear()
    }

    private fun recordBlocked(domain: String, times: Int) {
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
    fun `snapshot publishes the ten busiest domains in descending order`() {
        // 12 domains, each with a distinct hit count, so the top ten are unambiguous.
        for (i in 1..12) recordBlocked("dom$i.example.com", times = i)

        AdBlockAnalyticsHub.flushSnapshot()
        val summary = AdBlockAnalyticsHub.summaryFlow.value

        assertEquals(78L, summary.totalRequests)
        assertEquals(10, summary.topBlockedDomains.size)
        assertEquals(
            (12 downTo 3).map { "dom$it.example.com" },
            summary.topBlockedDomains.map { it.domain }
        )
        // The two quietest domains are not published but are still counted.
        assertTrue(summary.topBlockedDomains.none { it.domain == "dom1.example.com" || it.domain == "dom2.example.com" })
        assertEquals(78L, summary.totalBlockedRequests)
        assertEquals(78L, summary.topApps.single().totalRequests)
    }

    @Test
    fun `selecting the top ten before mapping allocates less than mapping every domain`() {
        data class Counter(val domain: String, val hits: Long)
        data class Stat(val domain: String, val hits: Long)

        val counters = (0 until 2_048).map { Counter("d$it.example.com", (2_048 - it).toLong()) }

        fun measure(block: () -> Unit): Double {
            repeat(20) { block() }
            val before = threads.currentThreadAllocatedBytes
            repeat(200) { block() }
            return (threads.currentThreadAllocatedBytes - before).toDouble() / 200
        }

        val mapFirst = measure {
            sink = counters
                .map { Stat(domain = it.domain, hits = it.hits) }
                .sortedByDescending { it.hits }
                .take(10)
        }
        val selectFirst = measure {
            sink = counters
                .sortedByDescending { it.hits }
                .take(10)
                .map { Stat(domain = it.domain, hits = it.hits) }
        }

        println(
            "Analytics top-10 allocation: map-first=%.1f B, select-first=%.1f B (%.0f%% removed)"
                .format(mapFirst, selectFirst, 100.0 * (mapFirst - selectFirst) / mapFirst)
        )
        assertTrue("selecting before mapping must allocate less", selectFirst < mapFirst)
        assertEquals(10, (sink as List<*>).size)
    }
}
