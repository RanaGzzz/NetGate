package com.aistudio.netgate.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import com.aistudio.netgate.data.model.LiveNetworkTelemetry
import com.aistudio.netgate.data.model.StatusBarSpeedStyle
import com.aistudio.netgate.data.network.SpeedTestState
import com.aistudio.netgate.ui.theme.NetGateTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-xxhdpi")
class B1AccessibilityRegressionTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `tools input exposes a content description`() {
        composeRule.setContent {
            NetGateTheme {
                ToolsContent()
            }
        }

        composeRule.onNode(
            hasTestTag("traceroute_host_input") and hasContentDescription("Host: 1.1.1.1")
        ).assertIsDisplayed()
    }

    @Test
    fun `connectivity diagnostics has no result state before a run`() {
        composeRule.setContent {
            NetGateTheme {
                ToolsContent()
            }
        }

        composeRule.onNodeWithTag("connectivity_diagnostics_card")
            .assertIsDisplayed()
        composeRule.onNodeWithTag("connectivity_diagnostics_result")
            .assertIsNotDisplayed()
    }

    @Test
    fun `data usage sync control describes check action without usage access`() {
        composeRule.setContent {
            NetGateTheme {
                DataUsageContent(
                    state = DataUsageUiState(hasUsageAccess = false),
                    liveTelemetry = LiveNetworkTelemetry(),
                    isFirewallActive = true,
                    isDeepMonitorEnabled = false,
                    isHttpsProxyActive = false,
                    isStatusBarSpeedEnabled = false,
                    statusBarSpeedStyle = StatusBarSpeedStyle.DOWNLOAD_UPLOAD,
                    showStatusBarDailyUsage = false,
                    loadIcon = { null },
                    onSelectSubTab = {},
                    onTimeRangeChange = {},
                    onChartModeChange = {},
                    onFilterCategoryChange = {},
                    onRefreshUsage = {},
                    onClearHistory = {},
                    onInspectApp = {},
                    onToggleStatusBarSpeed = {},
                    onSelectStatusBarStyle = {},
                    onToggleShowDailyUsage = {},
                    onResetLiveSession = {},
                    onRequestEnableFirewall = {},
                    onToggleDeepMonitor = {},
                    onSetShowLiveSitesFeed = {},
                    onSiteFilterChange = {},
                    onSiteSearchQueryChange = {},
                    onToggleCountryFilter = {},
                    onClearConnectionHistory = {},
                    onQuickBlockSite = {},
                    onQuickAllowSite = {},
                    onRunSecurityAudit = {},
                    onOpenFlaggedSitesFromAudit = {},
                    speedTestState = SpeedTestState(),
                    activeNetworkLabel = "Wi-Fi",
                    onStartSpeedTest = {},
                    onStopSpeedTest = {},
                    onRunVideoTest = {}
                )
            }
        }

        composeRule.onNodeWithContentDescription("Check usage access")
            .assertIsDisplayed()
    }

    @Test
    @Config(sdk = [35], qualifiers = "w360dp-h640dp-xxhdpi")
    fun `tools screen renders at 360dp without clipping crash`() {
        composeRule.setContent {
            NetGateTheme {
                ToolsContent()
            }
        }

        composeRule.onNodeWithTag("tools_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("tools_tab_strip").assertIsDisplayed()
        composeRule.onNodeWithTag("traceroute_card").assertIsDisplayed()
        composeRule.onNodeWithTag("traceroute_host_input").assertIsDisplayed()
        composeRule.onNodeWithTag("traceroute_action").assertIsDisplayed()
        // Off-screen cards must still compose at 360dp without crashing or clipping.
        composeRule.onNodeWithTag("ping_card").assertExists()
        composeRule.onNodeWithTag("port_checker_card").assertExists()
        composeRule.onNodeWithTag("connectivity_diagnostics_card").assertExists()
    }

    @Test
    @Config(sdk = [35], qualifiers = "w360dp-h640dp-xxhdpi")
    fun `data usage screen renders at 360dp without clipping crash`() {
        composeRule.setContent {
            NetGateTheme {
                DataUsageContent(
                    state = DataUsageUiState(hasUsageAccess = false),
                    liveTelemetry = LiveNetworkTelemetry(),
                    isFirewallActive = true,
                    isDeepMonitorEnabled = false,
                    isHttpsProxyActive = false,
                    isStatusBarSpeedEnabled = false,
                    statusBarSpeedStyle = StatusBarSpeedStyle.DOWNLOAD_UPLOAD,
                    showStatusBarDailyUsage = false,
                    loadIcon = { null },
                    onSelectSubTab = {},
                    onTimeRangeChange = {},
                    onChartModeChange = {},
                    onFilterCategoryChange = {},
                    onRefreshUsage = {},
                    onClearHistory = {},
                    onInspectApp = {},
                    onToggleStatusBarSpeed = {},
                    onSelectStatusBarStyle = {},
                    onToggleShowDailyUsage = {},
                    onResetLiveSession = {},
                    onRequestEnableFirewall = {},
                    onToggleDeepMonitor = {},
                    onSetShowLiveSitesFeed = {},
                    onSiteFilterChange = {},
                    onSiteSearchQueryChange = {},
                    onToggleCountryFilter = {},
                    onClearConnectionHistory = {},
                    onQuickBlockSite = {},
                    onQuickAllowSite = {},
                    onRunSecurityAudit = {},
                    onOpenFlaggedSitesFromAudit = {},
                    speedTestState = SpeedTestState(),
                    activeNetworkLabel = "Wi-Fi",
                    onStartSpeedTest = {},
                    onStopSpeedTest = {},
                    onRunVideoTest = {}
                )
            }
        }

        composeRule.onNodeWithTag("data_usage_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("sync_usage_button").assertIsDisplayed()
    }

}