package com.aistudio.netgate

import com.aistudio.netgate.data.model.AdBlockProvenance
import com.aistudio.netgate.data.model.AdBlockReason
import com.aistudio.netgate.data.model.AdRuleSource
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
    fun `first established category and source are not overwritten by later events`() {
        AdBlockAnalyticsHub.recordEvent(
            domain = "stable.example.com",
            status = DnsQueryStatus.BLOCKED_AD,
            blockReason = AdBlockReason.ADS,
            filterListName = "AdAway Mobile Ads",
            appPackage = "com.example.app",
            appName = "Example"
        )
        AdBlockAnalyticsHub.recordEvent(
            domain = "stable.example.com",
            status = DnsQueryStatus.BLOCKED_AD,
            blockReason = AdBlockReason.TRACKER,
            filterListName = "EasyPrivacy",
            appPackage = "com.example.app",
            appName = "Example"
        )
        AdBlockAnalyticsHub.recordEvent(
            domain = "stable.example.com",
            status = DnsQueryStatus.BLOCKED_AD,
            blockReason = AdBlockReason.MALWARE,
            filterListName = "URLHaus Malware",
            appPackage = "com.example.app",
            appName = "Example"
        )
        AdBlockAnalyticsHub.flushSnapshot()

        val summary = AdBlockAnalyticsHub.summaryFlow.value
        val stat = summary.topBlockedDomains.single { it.domain == "stable.example.com" }
        assertEquals(AdBlockReason.ADS, stat.blockReason)
        assertEquals("AdAway Mobile Ads", stat.filterListName)
        assertEquals(3L, stat.hits)
        // Per-event category counters still count each event's own category.
        assertEquals(1L, summary.adsBlocked)
        assertEquals(1L, summary.trackersBlocked)
        assertEquals(1L, summary.malwareBlocked)
    }

    @Test
    fun `a NONE reason does not lock the domain category or source`() {
        AdBlockAnalyticsHub.recordEvent(
            domain = "late.example.com",
            status = DnsQueryStatus.BLOCKED_AD,
            blockReason = AdBlockReason.NONE,
            filterListName = "",
            appPackage = "com.example.app",
            appName = "Example"
        )
        AdBlockAnalyticsHub.recordEvent(
            domain = "late.example.com",
            status = DnsQueryStatus.BLOCKED_AD,
            blockReason = AdBlockReason.TRACKER,
            filterListName = "EasyPrivacy",
            appPackage = "com.example.app",
            appName = "Example"
        )
        AdBlockAnalyticsHub.recordEvent(
            domain = "late.example.com",
            status = DnsQueryStatus.BLOCKED_AD,
            blockReason = AdBlockReason.TELEMETRY,
            filterListName = "OEM & Device Telemetry",
            appPackage = "com.example.app",
            appName = "Example"
        )
        AdBlockAnalyticsHub.flushSnapshot()

        val stat = AdBlockAnalyticsHub.summaryFlow.value.topBlockedDomains
            .single { it.domain == "late.example.com" }
        assertEquals(AdBlockReason.TRACKER, stat.blockReason)
        assertEquals("EasyPrivacy", stat.filterListName)
    }

    @Test
    fun `first non-blank filter list name is kept for a domain`() {
        AdBlockAnalyticsHub.recordEvent(
            domain = "source.example.com",
            status = DnsQueryStatus.BLOCKED_AD,
            blockReason = AdBlockReason.ADS,
            filterListName = "",
            appPackage = "com.example.app",
            appName = "Example"
        )
        AdBlockAnalyticsHub.recordEvent(
            domain = "source.example.com",
            status = DnsQueryStatus.BLOCKED_AD,
            blockReason = AdBlockReason.ADS,
            filterListName = "AdAway Mobile Ads",
            appPackage = "com.example.app",
            appName = "Example"
        )
        AdBlockAnalyticsHub.recordEvent(
            domain = "source.example.com",
            status = DnsQueryStatus.BLOCKED_AD,
            blockReason = AdBlockReason.ADS,
            filterListName = "AdGuard DNS Filter",
            appPackage = "com.example.app",
            appName = "Example"
        )
        AdBlockAnalyticsHub.flushSnapshot()

        val stat = AdBlockAnalyticsHub.summaryFlow.value.topBlockedDomains
            .single { it.domain == "source.example.com" }
        assertEquals("AdAway Mobile Ads", stat.filterListName)
    }

    @Test
    fun `reason display title and provenance are captured atomically and stay stable`() {
        val firstProvenance = AdBlockProvenance(
            source = AdRuleSource.FILTER_LIST,
            sourceListId = "adaway_hosts",
            sourceListTitle = "AdAway Mobile Ads",
            matchedRuleDomain = "ads.example.com"
        )
        AdBlockAnalyticsHub.recordEvent(
            domain = "atomic.example.com",
            status = DnsQueryStatus.BLOCKED_AD,
            blockReason = AdBlockReason.ADS,
            filterListName = "AdAway Mobile Ads",
            appPackage = "com.example.app",
            appName = "Example",
            provenance = firstProvenance
        )
        AdBlockAnalyticsHub.recordEvent(
            domain = "atomic.example.com",
            status = DnsQueryStatus.BLOCKED_AD,
            blockReason = AdBlockReason.TRACKER,
            filterListName = "EasyPrivacy",
            appPackage = "com.example.app",
            appName = "Example",
            provenance = AdBlockProvenance(
                source = AdRuleSource.FILTER_LIST,
                sourceListId = "easylist_privacy",
                sourceListTitle = "EasyPrivacy",
                matchedRuleDomain = "atomic.example.com"
            )
        )
        AdBlockAnalyticsHub.recordEvent(
            domain = "atomic.example.com",
            status = DnsQueryStatus.BLOCKED_AD,
            blockReason = AdBlockReason.ADS,
            filterListName = "NetGate URL Path Filter",
            appPackage = "com.example.app",
            appName = "Example",
            provenance = AdBlockProvenance(
                source = AdRuleSource.URL_PATH,
                ruleIdentifier = "ad_tracker_url_path"
            )
        )
        AdBlockAnalyticsHub.flushSnapshot()

        val summary = AdBlockAnalyticsHub.summaryFlow.value
        val stat = summary.topBlockedDomains.single { it.domain == "atomic.example.com" }
        assertEquals(AdBlockReason.ADS, stat.blockReason)
        assertEquals("AdAway Mobile Ads", stat.filterListName)
        assertEquals(firstProvenance, stat.provenance)
        assertEquals(3L, stat.hits)
        // Per-event category counters still count each event's own category.
        assertEquals(2L, summary.adsBlocked)
        assertEquals(1L, summary.trackersBlocked)
    }

    @Test
    fun `non-qualifying event does not split reason title and provenance from later data`() {
        // No category, display title or provenance: must not establish any of the three.
        AdBlockAnalyticsHub.recordEvent(
            domain = "split.example.com",
            status = DnsQueryStatus.BLOCKED_AD,
            blockReason = AdBlockReason.ADS,
            filterListName = "",
            appPackage = "com.example.app",
            appName = "Example"
        )
        val listProvenance = AdBlockProvenance(
            source = AdRuleSource.FILTER_LIST,
            sourceListId = "easylist_privacy",
            sourceListTitle = "EasyPrivacy",
            matchedRuleDomain = "split.example.com"
        )
        AdBlockAnalyticsHub.recordEvent(
            domain = "split.example.com",
            status = DnsQueryStatus.BLOCKED_AD,
            blockReason = AdBlockReason.TRACKER,
            filterListName = "EasyPrivacy",
            appPackage = "com.example.app",
            appName = "Example",
            provenance = listProvenance
        )
        AdBlockAnalyticsHub.flushSnapshot()

        val stat = AdBlockAnalyticsHub.summaryFlow.value.topBlockedDomains
            .single { it.domain == "split.example.com" }
        assertEquals(AdBlockReason.TRACKER, stat.blockReason)
        assertEquals("EasyPrivacy", stat.filterListName)
        assertEquals(listProvenance, stat.provenance)
    }

    @Test
    fun `path rule provenance is kept when a later list event arrives`() {
        val pathProvenance = AdBlockProvenance(
            source = AdRuleSource.URL_PATH,
            ruleIdentifier = "ad_tracker_url_path"
        )
        AdBlockAnalyticsHub.recordEvent(
            domain = "path.example.com",
            status = DnsQueryStatus.BLOCKED_HTTPS,
            blockReason = AdBlockReason.ADS,
            filterListName = "NetGate URL Path Filter",
            appPackage = "com.example.app",
            appName = "Example",
            provenance = pathProvenance
        )
        AdBlockAnalyticsHub.recordEvent(
            domain = "path.example.com",
            status = DnsQueryStatus.BLOCKED_AD,
            blockReason = AdBlockReason.TRACKER,
            filterListName = "EasyPrivacy",
            appPackage = "com.example.app",
            appName = "Example",
            provenance = AdBlockProvenance(
                source = AdRuleSource.FILTER_LIST,
                sourceListId = "easylist_privacy",
                sourceListTitle = "EasyPrivacy",
                matchedRuleDomain = "path.example.com"
            )
        )
        AdBlockAnalyticsHub.flushSnapshot()

        val stat = AdBlockAnalyticsHub.summaryFlow.value.topBlockedDomains
            .single { it.domain == "path.example.com" }
        assertEquals(pathProvenance, stat.provenance)
        assertEquals("NetGate URL Path Filter", stat.filterListName)
        assertEquals(AdBlockReason.ADS, stat.blockReason)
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


    @Test
    fun `NONE reason is not remapped to ads for top domains`() {
        AdBlockAnalyticsHub.recordEvent(
            domain = "none.example.com",
            status = DnsQueryStatus.BLOCKED_AD,
            blockReason = AdBlockReason.NONE,
            filterListName = "",
            appPackage = "com.example.app",
            appName = "Example"
        )
        AdBlockAnalyticsHub.flushSnapshot()

        val stat = AdBlockAnalyticsHub.summaryFlow.value.topBlockedDomains
            .single { it.domain == "none.example.com" }
        assertEquals(AdBlockReason.NONE, stat.blockReason)
    }

    @Test
    fun `timestamp queues are capped while totals keep growing`() {
        repeat(AdBlockAnalyticsHub.MAX_TIMESTAMPS + 1) {
            AdBlockAnalyticsHub.recordEvent(
                domain = "cap$it.example.com",
                status = DnsQueryStatus.BLOCKED_AD,
                blockReason = AdBlockReason.ADS,
                filterListName = "Test",
                appPackage = "com.example.app",
                appName = "Example"
            )
        }
        AdBlockAnalyticsHub.flushSnapshot()

        val summary = AdBlockAnalyticsHub.summaryFlow.value
        assertEquals(AdBlockAnalyticsHub.MAX_TIMESTAMPS + 1L, summary.totalRequests)
        assertEquals(AdBlockAnalyticsHub.MAX_TIMESTAMPS, summary.requestTimestamps.size)
    }
}
