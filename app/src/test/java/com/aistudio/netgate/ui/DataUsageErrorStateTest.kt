package com.aistudio.netgate.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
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
@Config(sdk = [35])
class DataUsageErrorStateTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    @Config(qualifiers = "w1280dp-h800dp")
    fun `wide overview displays the usage error state`() {
        assertErrorVisible()
    }

    @Test
    @Config(qualifiers = "w411dp-h915dp")
    fun `portrait overview displays the usage error state`() {
        assertErrorVisible()
    }

    private fun assertErrorVisible() {
        composeRule.setContent {
            NetGateTheme(dynamicColor = false) {
                DataUsageTestContent()
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Network unreachable")
            .performScrollTo()
            .assertIsDisplayed()
    }

    @Composable
    private fun DataUsageTestContent() {
        DataUsageContent(
            state = DataUsageUiState(errorMessage = "Network unreachable"),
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
