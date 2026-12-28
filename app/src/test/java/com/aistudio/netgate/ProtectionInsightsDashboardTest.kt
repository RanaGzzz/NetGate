package com.aistudio.netgate

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.aistudio.netgate.data.model.AdAnalyticsSummary
import com.aistudio.netgate.data.model.AdBlockDiagnosticDecision
import com.aistudio.netgate.data.model.AdBlockDiagnosticEvent
import com.aistudio.netgate.data.model.AdBlockDiagnosticOrigin
import com.aistudio.netgate.data.model.AdBlockReason
import com.aistudio.netgate.data.model.NetGateThemeStyle
import com.aistudio.netgate.data.model.ThemeMode
import com.aistudio.netgate.data.model.TopAppStat
import com.aistudio.netgate.data.model.TopDomainStat
import com.aistudio.netgate.service.AdBlockDiagnosticsHub
import com.aistudio.netgate.ui.components.ProtectionInsightsDashboard
import com.aistudio.netgate.ui.theme.NetGateTheme
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ProtectionInsightsDashboardTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Before
    fun setUp() {
        AdBlockDiagnosticsHub.clear()
        AdBlockDiagnosticsHub.enabled = true
    }

    @After
    fun tearDown() {
        AdBlockDiagnosticsHub.clear()
    }

    private fun sampleAnalytics() = AdAnalyticsSummary(
        totalRequests = 100L,
        totalBlockedRequests = 25L,
        adsBlocked = 20L,
        trackersBlocked = 5L,
        topBlockedDomains = listOf(
            TopDomainStat("ads.example.com", 10L, AdBlockReason.ADS, "Test List")
        ),
        topApps = listOf(
            TopAppStat("com.example.app", "Example App", 50L, 10L)
        ),
        requestTimestamps = listOf(System.currentTimeMillis() - 1_000L),
        blockedTimestamps = listOf(System.currentTimeMillis() - 1_000L)
    )

    private fun setDashboardContent() {
        composeRule.setContent {
            NetGateTheme(themeMode = ThemeMode.DARK, themeStyle = NetGateThemeStyle.NETGATE_DEFAULT) {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    ProtectionInsightsDashboard(
                        analytics = sampleAnalytics(),
                        isThreatShieldActive = true,
                        loadIcon = { null },
                        vpnRuntimeState = null,
                        onOpenBlockedActivity = {}
                    )
                }
            }
        }
    }

    @Test
    fun `empty diagnostics shows clear empty state and retention disclosure`() {
        setDashboardContent()

        composeRule.onNodeWithText("Direct SNI", substring = true).performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Diagnostic evidence only. Not session analytics. Retained up to 200 events / 24 hours.").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("No diagnostic evidence yet.").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("DNS allowed queries").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Cached-IP, direct-IP and per-connection QUIC inspection: unavailable.").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("No 7-day or 30-day history is stored.", substring = true).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `expanded technical details show separate SNI outcomes and DNS metrics`() {
        setDashboardContent()

        composeRule.onNodeWithText("Show technical details").performScrollTo().performClick()

        composeRule.onNodeWithText("Explicit allows").performScrollTo().assertExists()
        composeRule.onNodeWithText("Non-matches").performScrollTo().assertExists()
        composeRule.onNodeWithText("Incomplete observations").performScrollTo().assertExists()
        composeRule.onNodeWithText("Unsupported observations").performScrollTo().assertExists()
        composeRule.onNodeWithText("Not-TLS observations").performScrollTo().assertExists()
        composeRule.onNodeWithText("No-SNI observations").performScrollTo().assertExists()
        composeRule.onNodeWithText("Fail-open observations").performScrollTo().assertExists()
        composeRule.onNodeWithText("Deterministic matches").performScrollTo().assertExists()
        composeRule.onNodeWithText("Hostnames extracted").performScrollTo().assertExists()
        composeRule.onNodeWithText("Inspection activity").performScrollTo().assertExists()
        composeRule.onAllNodesWithText("Blocked decisions")[0].performScrollTo().assertExists()
    }

    @Test
    fun `populated diagnostics show recent SNI event, categories and correlation`() {
        val now = System.currentTimeMillis()
        AdBlockDiagnosticsHub.recordEvent(
            AdBlockDiagnosticEvent(
                id = 1L,
                timestampMs = now,
                origin = AdBlockDiagnosticOrigin.TLS_SNI,
                domain = "tracker.example.com",
                decision = AdBlockDiagnosticDecision.BLOCKED,
                blockReason = AdBlockReason.TRACKER
            )
        )

        setDashboardContent()

        composeRule.onNodeWithText("Show technical details").performScrollTo().performClick()
        composeRule.onNodeWithText("RECENT SNI EVENTS").performScrollTo().assertExists()
        composeRule.onNodeWithText("tracker.example.com - Blocked").performScrollTo().assertExists()
        composeRule.onNodeWithText("EVIDENCE CATEGORIES (diagnostic)").performScrollTo().assertExists()
        composeRule.onNodeWithText("CROSS-SOURCE CORRELATION").performScrollTo().assertExists()
        composeRule.onNodeWithText("Correlation uses diagnostic evidence only.").performScrollTo().assertExists()
    }
}
