package com.aistudio.netgate

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.dp
import com.aistudio.netgate.data.model.AdBlockReason
import com.aistudio.netgate.data.model.DnsQueryLogEntry
import com.aistudio.netgate.data.model.DnsQueryStatus
import com.aistudio.netgate.data.model.VisualPerformancePriority
import com.aistudio.netgate.ui.SniDpiContent
import com.aistudio.netgate.ui.WebsiteBlockerUiState
import com.aistudio.netgate.ui.components.HttpsFilteringProxyCard
import com.aistudio.netgate.ui.components.SniAnalyticsChartAllowedSegmentsKey
import com.aistudio.netgate.ui.components.SniAnalyticsChartBlockedSegmentsKey
import com.aistudio.netgate.ui.components.SniAnalyticsChartMaxHitsKey
import com.aistudio.netgate.ui.components.SniAnalyticsChartPointCountKey
import com.aistudio.netgate.ui.components.SniProxyAnalyticsComputer
import com.aistudio.netgate.ui.components.SniProxyLiveAnalyticsCard
import com.aistudio.netgate.ui.theme.LocalEffectivePerformancePriority
import com.aistudio.netgate.ui.theme.LocalReducedMotion
import com.aistudio.netgate.ui.theme.NetGateTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class SniProxyLiveAnalyticsTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val baseTs = 1_734_700_000_000L

    private fun sampleLog(
        id: Long,
        domain: String,
        status: DnsQueryStatus,
        offsetMs: Long,
        blockReason: AdBlockReason = AdBlockReason.NONE,
        hitCount: Int = 1
    ) = DnsQueryLogEntry(
        id = id,
        domain = domain,
        status = status,
        reason = if (blockReason == AdBlockReason.NONE) "Direct" else blockReason.label,
        timestampMs = baseTs + offsetMs,
        blockReason = blockReason,
        hitCount = hitCount
    )

    @Test
    fun `buildActivitySeries preserves chronological order and genuine gaps without fabricating buckets`() {
        val entries = listOf(
            sampleLog(1, "b.example", DnsQueryStatus.ALLOWED, offsetMs = 25_000L, hitCount = 2),
            sampleLog(2, "a.example", DnsQueryStatus.BLOCKED_AD, offsetMs = 0L, blockReason = AdBlockReason.ADS, hitCount = 3),
            sampleLog(3, "c.example", DnsQueryStatus.ALLOWED, offsetMs = 5_000L, hitCount = 1),
            sampleLog(4, "d.example", DnsQueryStatus.BLOCKED_HTTPS, offsetMs = 30_000L, blockReason = AdBlockReason.TRACKER, hitCount = 1),
            sampleLog(5, "ignored.example", DnsQueryStatus.ALLOWED, offsetMs = -baseTs) // timestampMs = 0
        )

        val series = SniProxyAnalyticsComputer.buildActivitySeries(entries)

        assertTrue(series.hasData)
        assertEquals(5_000L, series.bucketSizeMs)
        // Only populated buckets emitted — intermediate 10s, 15s, 20s quiet gap is NOT zero-filled
        assertEquals(4, series.points.size)
        assertEquals(listOf(0L, 5_000L, 25_000L, 30_000L), series.points.map { it.timestampMs - series.minTimestampMs })
        assertEquals(3, series.maxHits)

        val allowedSegments = SniProxyAnalyticsComputer.buildSeriesSegments(series.points, series.bucketSizeMs) { it.allowedHits }
        val blockedSegments = SniProxyAnalyticsComputer.buildSeriesSegments(series.points, series.bucketSizeMs) { it.blockedHits }
        // Gap between 5s and 25s splits Allowed into two separate segments
        assertEquals(2, allowedSegments.size)
        assertEquals(1, allowedSegments[0].size)
        assertEquals(1, allowedSegments[1].size)
        // Gap between 0s and 30s splits Blocked into two separate segments
        assertEquals(2, blockedSegments.size)
        assertEquals(3, blockedSegments[0].first().blockedHits)
        assertEquals(1, blockedSegments[1].first().blockedHits)
    }

    @Test
    fun `buildActivitySeries handles empty and single timestamp inputs`() {
        assertFalse(SniProxyAnalyticsComputer.buildActivitySeries(emptyList()).hasData)

        val single = SniProxyAnalyticsComputer.buildActivitySeries(
            listOf(sampleLog(1, "solo.example", DnsQueryStatus.ALLOWED, offsetMs = 10_000L, hitCount = 4))
        )
        assertTrue(single.hasData)
        assertEquals(1, single.points.size)
        assertEquals(4, single.maxHits)
        val segs = SniProxyAnalyticsComputer.buildSeriesSegments(single.points, single.bucketSizeMs) { it.allowedHits }
        assertEquals(1, segs.size)
        assertEquals(1, segs[0].size)
    }

    @Test
    fun `category distribution uses only real AdBlockReason values and omits when absent`() {
        val allowedOnly = listOf(
            sampleLog(1, "ok.example", DnsQueryStatus.ALLOWED, offsetMs = 0L, blockReason = AdBlockReason.NONE)
        )
        assertTrue(SniProxyAnalyticsComputer.buildCategoryDistribution(allowedOnly).isEmpty())

        val mixed = listOf(
            sampleLog(1, "ads.example", DnsQueryStatus.BLOCKED_AD, offsetMs = 0L, blockReason = AdBlockReason.ADS, hitCount = 3),
            sampleLog(2, "trk.example", DnsQueryStatus.BLOCKED_HTTPS, offsetMs = 5_000L, blockReason = AdBlockReason.TRACKER, hitCount = 1),
            sampleLog(3, "ok.example", DnsQueryStatus.ALLOWED, offsetMs = 5_000L, blockReason = AdBlockReason.NONE, hitCount = 10)
        )
        val categories = SniProxyAnalyticsComputer.buildCategoryDistribution(mixed)
        assertEquals(2, categories.size)
        assertEquals(AdBlockReason.ADS, categories[0].reason)
        assertEquals(3, categories[0].count)
        assertEquals(0.75f, categories[0].fraction, 0.001f)
        assertEquals(AdBlockReason.TRACKER, categories[1].reason)
        assertEquals(1, categories[1].count)
        assertEquals(0.25f, categories[1].fraction, 0.001f)
    }

    @Test
    fun `top domains aggregates case insensitively sums hitCount and caps limit`() {
        val entries = listOf(
            sampleLog(1, "Ads.Example.com", DnsQueryStatus.BLOCKED_AD, offsetMs = 0L, blockReason = AdBlockReason.ADS, hitCount = 4),
            sampleLog(2, "ads.example.com", DnsQueryStatus.BLOCKED_HTTPS, offsetMs = 5_000L, blockReason = AdBlockReason.ADS, hitCount = 2),
            sampleLog(3, "api.example.com", DnsQueryStatus.ALLOWED, offsetMs = 5_000L, hitCount = 3),
            sampleLog(4, "  ", DnsQueryStatus.ALLOWED, offsetMs = 5_000L, hitCount = 9),
            sampleLog(5, "d1.example.com", DnsQueryStatus.ALLOWED, offsetMs = 5_000L, hitCount = 1),
            sampleLog(6, "d2.example.com", DnsQueryStatus.ALLOWED, offsetMs = 5_000L, hitCount = 1),
            sampleLog(7, "d3.example.com", DnsQueryStatus.ALLOWED, offsetMs = 5_000L, hitCount = 1),
            sampleLog(8, "d4.example.com", DnsQueryStatus.ALLOWED, offsetMs = 5_000L, hitCount = 1)
        )
        val top = SniProxyAnalyticsComputer.buildTopDomains(entries, limit = 5)
        assertEquals(5, top.size)
        assertEquals("ads.example.com", top[0].domain)
        assertEquals(6, top[0].count)
        assertEquals(6, top[0].blockedCount)
        assertEquals("api.example.com", top[1].domain)
        assertEquals(3, top[1].count)
        assertEquals(0.5f, top[1].fractionOfTop, 0.001f)
    }

    @Test
    fun `empty state shows honest placeholder and hides categories and top domains`() {
        composeRule.setContent {
            NetGateTheme {
                SniProxyLiveAnalyticsCard(
                    filteredLogs = emptyList(),
                    totalLogsCount = 0,
                    blockedCount = 0,
                    allowedCount = 0,
                    isFilterActive = false
                )
            }
        }

        composeRule.onNodeWithTag("sni_proxy_live_analytics_card").assertIsDisplayed()
        composeRule.onNodeWithTag("sni_analytics_chart_empty").assertIsDisplayed()
        composeRule.onNodeWithTag("sni_analytics_activity_chart").assertDoesNotExist()
        composeRule.onNodeWithTag("sni_analytics_categories").assertDoesNotExist()
        composeRule.onNodeWithTag("sni_analytics_top_domains").assertDoesNotExist()
        composeRule.onNode(
            hasText("0") and hasAnyAncestor(hasTestTag("sni_analytics_metric_total"))
        ).assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "w1024dp-h900dp-mdpi")
    fun `analytics card renders metrics chart semantics categories top domains under reduced motion`() {
        val logs = listOf(
            sampleLog(1, "ads.bad.example", DnsQueryStatus.BLOCKED_AD, offsetMs = 0L, blockReason = AdBlockReason.ADS, hitCount = 3),
            sampleLog(2, "tracker.bad.example", DnsQueryStatus.BLOCKED_HTTPS, offsetMs = 20_000L, blockReason = AdBlockReason.TRACKER, hitCount = 2),
            sampleLog(3, "cdn.good.example", DnsQueryStatus.ALLOWED, offsetMs = 5_000L, hitCount = 4)
        )

        composeRule.setContent {
            NetGateTheme {
                CompositionLocalProvider(
                    LocalReducedMotion provides true,
                    LocalEffectivePerformancePriority provides VisualPerformancePriority.BATTERY_EFFICIENCY
                ) {
                    Box(modifier = Modifier.size(width = 960.dp, height = 800.dp)) {
                        SniProxyLiveAnalyticsCard(
                            filteredLogs = logs,
                            totalLogsCount = 3,
                            blockedCount = 2,
                            allowedCount = 1,
                            isFilterActive = false,
                            isWide = true
                        )
                    }
                }
            }
        }
        composeRule.waitForIdle()

        val chartNode = composeRule.onNodeWithTag("sni_analytics_activity_chart").fetchSemanticsNode()
        assertEquals(3, chartNode.config[SniAnalyticsChartPointCountKey])
        assertEquals(1, chartNode.config[SniAnalyticsChartAllowedSegmentsKey])
        assertEquals(2, chartNode.config[SniAnalyticsChartBlockedSegmentsKey])
        assertEquals(4, chartNode.config[SniAnalyticsChartMaxHitsKey])

        composeRule.onNode(
            hasText("3") and hasAnyAncestor(hasTestTag("sni_analytics_metric_total"))
        ).assertIsDisplayed()
        composeRule.onNode(
            hasText("1") and hasAnyAncestor(hasTestTag("sni_analytics_metric_allowed"))
        ).assertIsDisplayed()
        composeRule.onNode(
            hasText("2") and hasAnyAncestor(hasTestTag("sni_analytics_metric_blocked"))
        ).assertIsDisplayed()

        composeRule.onNodeWithTag("sni_analytics_categories").assertIsDisplayed()
        composeRule.onNodeWithText("Ads").assertIsDisplayed()
        composeRule.onNodeWithText("3 (60%)").assertIsDisplayed()
        composeRule.onNodeWithText("Tracker").assertIsDisplayed()
        composeRule.onNodeWithText("2 (40%)").assertIsDisplayed()

        composeRule.onNodeWithTag("sni_analytics_top_domains").assertIsDisplayed()
        composeRule.onNodeWithText("cdn.good.example").assertIsDisplayed()
        composeRule.onNodeWithText("ads.bad.example").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "w412dp-h1100dp-mdpi")
    fun `live logs tab preserves header and filter and updates analytics when filter changes`() {
        val logs = listOf(
            sampleLog(1, "ads.example.com", DnsQueryStatus.BLOCKED_AD, offsetMs = 0L, blockReason = AdBlockReason.ADS, hitCount = 2),
            sampleLog(2, "ok.example.com", DnsQueryStatus.ALLOWED, offsetMs = 5_000L, hitCount = 1)
        )

        composeRule.setContent {
            NetGateTheme {
                SniDpiContent(
                    state = WebsiteBlockerUiState(dnsQueryLogs = logs),
                    isFirewallActive = true,
                    onToggleHttpsProxy = {},
                    onSelectProxyPort = {},
                    onToggleProxyStripTracking = {},
                    onSelectSniPreset = {},
                    onSaveCustomSniProxy = { _, _ -> },
                    onSelectDpiMode = {},
                    onSelectDpiChunkSize = {},
                    onToggleDpiIdleKeepAlive = {},
                    onToggleBlockQuic = {},
                    onToggleAntiDnsPoison = {},
                    onSelectDnsTransportMode = {},
                    onFlushDpiCache = {},
                    onCopiedProxyEndpoint = {},
                    onClearDnsLogs = {},
                    onRequestEnableFirewall = {},
                    onOpenDpiLogs = {},
                    onAllowDomainTemporarily = { _, _ -> },
                    onAllowDomainPermanently = {},
                    onBlockDomainPermanently = {},
                    onReportFalsePositive = {},
                    onNotifyCopied = {}
                )
            }
        }

        composeRule.onNodeWithTag("sni_dpi_tab_live_logs").performClick()
        composeRule.waitForIdle()

        // Existing header & filter preserved
        composeRule.onNodeWithTag("live_logs_stream_hero_card").assertIsDisplayed()
        composeRule.onNodeWithTag("dns_log_search_input").assertIsDisplayed()

        // Analytics card sits above log list and starts unfiltered
        composeRule.onNodeWithTag("sni_dpi_live_logs_list")
            .performScrollToNode(hasTestTag("sni_proxy_live_analytics_card"))
        composeRule.onNodeWithTag("sni_proxy_live_analytics_card").assertIsDisplayed()
        composeRule.onNodeWithTag("sni_analytics_categories").assertIsDisplayed()
        composeRule.onNode(
            hasText("ok.example.com") and hasAnyAncestor(hasTestTag("sni_analytics_top_domains"))
        ).assertIsDisplayed()

        // Switch filter to Ads Blocked -> Top Domains excludes ok.example.com and shows FILTERED badge
        composeRule.onNodeWithTag("sni_dpi_live_logs_list")
            .performScrollToNode(hasTestTag("dns_log_filter_ads_blocked"))
        composeRule.onNodeWithTag("dns_log_filter_ads_blocked").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("sni_dpi_live_logs_list")
            .performScrollToNode(hasTestTag("sni_proxy_live_analytics_card"))
        composeRule.onNodeWithText("FILTERED").assertIsDisplayed()
        composeRule.onNode(
            hasText("ads.example.com") and hasAnyAncestor(hasTestTag("sni_analytics_top_domains"))
        ).assertIsDisplayed()
        composeRule.onNode(
            hasText("ok.example.com") and hasAnyAncestor(hasTestTag("sni_analytics_top_domains"))
        ).assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "w412dp-h1200dp-mdpi")
    fun `https filtering proxy card embeds live analytics with empty and populated real data`() {
        var logsState by mutableStateOf<List<DnsQueryLogEntry>>(emptyList())

        composeRule.setContent {
            NetGateTheme {
                CompositionLocalProvider(
                    LocalReducedMotion provides true,
                    LocalEffectivePerformancePriority provides VisualPerformancePriority.BATTERY_EFFICIENCY
                ) {
                    Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                        HttpsFilteringProxyCard(
                            state = WebsiteBlockerUiState(
                                isHttpsProxyEnabled = false,
                                blockedProxyRequestsCount = 7L,
                                allowedProxyRequestsCount = 12L,
                                httpsProxyPort = 8899,
                                dnsQueryLogs = logsState
                            ),
                            isFirewallActive = true,
                            onToggleHttpsProxy = {},
                            onSelectProxyPort = {},
                            onToggleStripTracking = {},
                            onSelectSniPreset = {},
                            onSaveCustomSniProxy = { _, _ -> },
                            onRequestEnableFirewall = {},
                            onCopiedEndpoint = {},
                            collapsibleDetails = true,
                            initiallyExpanded = false
                        )
                    }
                }
            }
        }
        composeRule.waitForIdle()

        // Existing proxy controls & lifetime pills preserved alongside empty analytics state
        composeRule.onNodeWithTag("https_filtering_proxy_card").assertIsDisplayed()
        composeRule.onNodeWithText("PROXY BLOCKED").assertIsDisplayed()
        composeRule.onNodeWithText("RELAYED").assertIsDisplayed()
        composeRule.onNodeWithTag("copy_https_proxy_endpoint").assertIsDisplayed()
        composeRule.onNodeWithTag("https_proxy_live_analytics").assertIsDisplayed()
        composeRule.onNodeWithTag("sni_analytics_chart_empty").assertIsDisplayed()
        composeRule.onNodeWithTag("sni_analytics_categories").assertDoesNotExist()
        composeRule.onNodeWithTag("sni_analytics_top_domains").assertDoesNotExist()
        composeRule.onNodeWithTag("sni_presets_accordion_toggle").assertIsDisplayed()

        // Populate genuine logs -> embedded analytics updates without synthetic points
        logsState = listOf(
            sampleLog(1, "tracker.example.com", DnsQueryStatus.BLOCKED_HTTPS, offsetMs = 0L, blockReason = AdBlockReason.TRACKER, hitCount = 2),
            sampleLog(2, "site.example.com", DnsQueryStatus.ALLOWED, offsetMs = 20_000L, hitCount = 3)
        )
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("sni_analytics_chart_empty").assertDoesNotExist()
        val chartNode = composeRule.onNodeWithTag("sni_analytics_activity_chart").fetchSemanticsNode()
        assertEquals(2, chartNode.config[SniAnalyticsChartPointCountKey])
        assertEquals(1, chartNode.config[SniAnalyticsChartAllowedSegmentsKey])
        assertEquals(1, chartNode.config[SniAnalyticsChartBlockedSegmentsKey])
        assertEquals(3, chartNode.config[SniAnalyticsChartMaxHitsKey])

        composeRule.onNode(
            hasText("2") and hasAnyAncestor(hasTestTag("sni_analytics_metric_total"))
        ).assertIsDisplayed()
        composeRule.onNode(
            hasText("1") and hasAnyAncestor(hasTestTag("sni_analytics_metric_allowed"))
        ).assertIsDisplayed()
        composeRule.onNode(
            hasText("1") and hasAnyAncestor(hasTestTag("sni_analytics_metric_blocked"))
        ).assertIsDisplayed()
        composeRule.onNodeWithTag("sni_analytics_categories").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Tracker").assertIsDisplayed()
        composeRule.onNodeWithTag("sni_analytics_top_domains").performScrollTo().assertIsDisplayed()
        composeRule.onNode(
            hasText("site.example.com") and hasAnyAncestor(hasTestTag("sni_analytics_top_domains"))
        ).assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "w412dp-h1200dp-mdpi")
    fun `both analytics presentations remain available across settings and live logs tabs`() {
        val logs = listOf(
            sampleLog(1, "ads.example.com", DnsQueryStatus.BLOCKED_AD, offsetMs = 0L, blockReason = AdBlockReason.ADS, hitCount = 2),
            sampleLog(2, "ok.example.com", DnsQueryStatus.ALLOWED, offsetMs = 5_000L, hitCount = 1)
        )

        composeRule.setContent {
            NetGateTheme {
                SniDpiContent(
                    state = WebsiteBlockerUiState(dnsQueryLogs = logs),
                    isFirewallActive = true,
                    onToggleHttpsProxy = {},
                    onSelectProxyPort = {},
                    onToggleProxyStripTracking = {},
                    onSelectSniPreset = {},
                    onSaveCustomSniProxy = { _, _ -> },
                    onSelectDpiMode = {},
                    onSelectDpiChunkSize = {},
                    onToggleDpiIdleKeepAlive = {},
                    onToggleBlockQuic = {},
                    onToggleAntiDnsPoison = {},
                    onSelectDnsTransportMode = {},
                    onFlushDpiCache = {},
                    onCopiedProxyEndpoint = {},
                    onClearDnsLogs = {},
                    onRequestEnableFirewall = {},
                    onOpenDpiLogs = {},
                    onAllowDomainTemporarily = { _, _ -> },
                    onAllowDomainPermanently = {},
                    onBlockDomainPermanently = {},
                    onReportFalsePositive = {},
                    onNotifyCopied = {}
                )
            }
        }

        // Presentation 1: embedded inside main HttpsFilteringProxyCard on SETTINGS tab
        composeRule.onNodeWithTag("sni_dpi_settings_list")
            .performScrollToNode(hasTestTag("https_filtering_proxy_card"))
        composeRule.onNodeWithTag("https_proxy_live_analytics").assertIsDisplayed()
        composeRule.onNodeWithTag("sni_proxy_live_analytics_card").assertDoesNotExist()

        // Presentation 2: standalone card inside LIVE_LOGS tab
        composeRule.onNodeWithTag("sni_dpi_tab_live_logs").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("sni_dpi_live_logs_list")
            .performScrollToNode(hasTestTag("sni_proxy_live_analytics_card"))
        composeRule.onNodeWithTag("sni_proxy_live_analytics_card").assertIsDisplayed()
        composeRule.onNodeWithTag("https_proxy_live_analytics").assertDoesNotExist()
    }
}
