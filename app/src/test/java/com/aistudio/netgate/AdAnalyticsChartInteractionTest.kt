package com.aistudio.netgate

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.aistudio.netgate.data.model.AdAnalyticsSummary
import com.aistudio.netgate.data.model.UsageTimeRange
import com.aistudio.netgate.ui.components.AdAnalyticsDashboardCard
import com.aistudio.netgate.ui.components.bucketAnalyticsTimestamps
import com.aistudio.netgate.ui.theme.NetGateTheme
import com.aistudio.netgate.data.model.NetGateThemeStyle
import com.aistudio.netgate.data.model.ThemeMode
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class AdAnalyticsChartInteractionTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `bucket helper counts requests and blocks per bucket`() {
        val now = 1_000_000_000L
        val start = now - 24L * 60L * 60L * 1000L
        val requests = listOf(start + 1_000L, start + 70 * 60 * 1000L, now - 1_000L)
        val blocked = listOf(start + 1_000L, now - 1_000L)
        val result = bucketAnalyticsTimestamps(requests, blocked, UsageTimeRange.LAST_24H, now)
        assertEquals(24, result.buckets.size)
        assertEquals(1L, result.buckets[0].requestCount)
        assertEquals(1L, result.buckets[0].blockedCount)
        assertEquals(1L, result.buckets[1].requestCount)
        assertEquals(0L, result.buckets[1].blockedCount)
        assertEquals(1L, result.buckets[23].requestCount)
        assertEquals(1L, result.buckets[23].blockedCount)
    }

    @Test
    fun `bucket helper ignores timestamps outside selected range`() {
        val now = 1_000_000_000L
        val requests = listOf(now - 30L * 24L * 60L * 60L * 1000L)
        val result = bucketAnalyticsTimestamps(requests, emptyList(), UsageTimeRange.LAST_24H, now)
        assertEquals(24, result.buckets.size)
        assertEquals(0L, result.buckets.sumOf { it.requestCount })
    }

    @Test
    fun `chart shows tooltip after tapping a bar`() {
        val now = System.currentTimeMillis()
        val start = now - 24L * 60L * 60L * 1000L
        val analytics = AdAnalyticsSummary(
            totalRequests = 2L,
            totalBlockedRequests = 1L,
            requestTimestamps = listOf(start + 1_000L, now - 1_000L),
            blockedTimestamps = listOf(start + 1_000L)
        )
        composeRule.setContent {
            NetGateTheme(themeMode = ThemeMode.DARK, themeStyle = NetGateThemeStyle.NETGATE_DEFAULT) {
                AdAnalyticsDashboardCard(analytics = analytics)
            }
        }
        composeRule.onNodeWithContentDescription("Bucket 1: 1 requests, 1 blocked").performClick()
        composeRule.onNodeWithText("Bucket 1: 1 requests, 1 blocked").assertIsDisplayed()
    }

    @Test
    fun `thirty day selection labels limited session history`() {
        val now = System.currentTimeMillis()
        val start = now - 24L * 60L * 60L * 1000L
        val analytics = AdAnalyticsSummary(
            totalRequests = 1L,
            totalBlockedRequests = 0L,
            requestTimestamps = listOf(start + 1_000L),
            blockedTimestamps = emptyList()
        )
        composeRule.setContent {
            NetGateTheme(themeMode = ThemeMode.DARK, themeStyle = NetGateThemeStyle.NETGATE_DEFAULT) {
                AdAnalyticsDashboardCard(analytics = analytics)
            }
        }
        composeRule.onNodeWithText("30 Days (session)").performClick()
        composeRule.onNodeWithText("Available session history only: 1 of 30 days.").assertIsDisplayed()
    }
}
