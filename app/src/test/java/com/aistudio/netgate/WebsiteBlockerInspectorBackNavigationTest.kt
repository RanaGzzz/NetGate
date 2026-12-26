package com.aistudio.netgate

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import com.aistudio.netgate.data.model.AdAnalyticsSummary
import com.aistudio.netgate.data.model.AdBlockReason
import com.aistudio.netgate.data.model.ConnectionDetails
import com.aistudio.netgate.data.model.NetGateThemeStyle
import com.aistudio.netgate.data.model.ThemeMode
import com.aistudio.netgate.data.model.TopAppStat
import com.aistudio.netgate.data.model.TopDomainStat
import com.aistudio.netgate.ui.WebsiteBlockerContent
import com.aistudio.netgate.ui.WebsiteBlockerUiState
import com.aistudio.netgate.ui.theme.NetGateTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
class WebsiteBlockerInspectorBackNavigationTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val sampleAnalytics = AdAnalyticsSummary(
        totalRequests = 9200L,
        totalBlockedRequests = 6400L,
        topBlockedDomains = listOf(
            TopDomainStat("ads.example.com", 2400L, AdBlockReason.ADS, "OISD")
        ),
        topApps = listOf(
            TopAppStat("com.android.chrome", "Chrome", 5400L, 4200L)
        )
    )

    private fun setContent() {
        composeRule.setContent {
            NetGateTheme(themeMode = ThemeMode.DARK, themeStyle = NetGateThemeStyle.CYBER_SLATE) {
                Box(modifier = Modifier.size(width = 410.dp, height = 840.dp)) {
                    WebsiteBlockerContent(
                        state = WebsiteBlockerUiState(
                            isAdBlockerEnabled = true,
                            analytics = sampleAnalytics
                        ),
                        allManagedApps = emptyList(),
                        isFirewallActive = true,
                        connectionDetails = ConnectionDetails(),
                        loadIcon = { null },
                        onSelectFilterMode = {},
                        onAddWebsiteRule = { _, _ -> },
                        onToggleWebsiteRuleEnabled = { _, _ -> },
                        onDeleteWebsiteRule = {},
                        onClearWebsiteRules = {},
                        onToggleBypassApp = {},
                        onClearBypassApps = {},
                        onToggleAdBlocker = {},
                        onToggleAdFilterList = { _, _ -> },
                        onSyncAdFilterLists = {},
                        onToggleEssentialPassthrough = {},
                        onToggleUseDohUpstream = {},
                        onToggleHttpsProxy = {},
                        onSelectProxyPort = {},
                        onToggleProxyStripTracking = {},
                        onToggleSafeSearch = {},
                        onSelectYoutubeMode = {},
                        onToggleYoutubeAdBlock = {},
                        onSelectSniPreset = {},
                        onSaveCustomSniProxy = { _, _ -> },
                        onSelectDpiMode = {},
                        onSelectDpiChunkSize = {},
                        onToggleDpiIdleKeepAlive = {},
                        onToggleBlockQuic = {},
                        onToggleAntiDnsPoison = {},
                        onSelectDnsTransportMode = {},
                        onFlushDpiCache = {},
                        onAddCustomAdFilterList = { _, _, _ -> },
                        onDeleteCustomAdFilterList = {},
                        onCopiedProxyEndpoint = {},
                        onClearDnsLogs = {},
                        onRequestEnableFirewall = {},
                        onOpenDnsProtection = {}
                    )
                }
            }
        }
    }

    private fun openInspector() {
        composeRule.onNodeWithText("Analytics").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("ad_blocker_analytics_list")
            .performScrollToNode(hasTestTag("ad_analytics_dashboard_card"))
        composeRule.onNodeWithTag("ad_analytics_dashboard_card").performClick()
        composeRule.waitForIdle()
    }

    @Test
    fun `back closes inspector first then returns to default tab`() {
        setContent()
        openInspector()
        composeRule.onNodeWithTag("blocked_activity_inspector").assertIsDisplayed()

        (composeRule as androidx.compose.ui.test.junit4.AndroidComposeTestRule<*, *>).activity.onBackPressedDispatcher.onBackPressed()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("blocked_activity_inspector").assertDoesNotExist()

        composeRule.onNodeWithText("Advanced").performClick()
        composeRule.waitForIdle()
        (composeRule as androidx.compose.ui.test.junit4.AndroidComposeTestRule<*, *>).activity.onBackPressedDispatcher.onBackPressed()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Dashboard").assertIsDisplayed()
    }
}
