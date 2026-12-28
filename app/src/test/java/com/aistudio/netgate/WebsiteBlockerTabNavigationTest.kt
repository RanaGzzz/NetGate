package com.aistudio.netgate

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.aistudio.netgate.data.model.ConnectionDetails
import com.aistudio.netgate.data.model.NetGateThemeStyle
import com.aistudio.netgate.data.model.ThemeMode
import com.aistudio.netgate.ui.FamilyProtectionUiState
import com.aistudio.netgate.ui.WebsiteBlockerContent
import com.aistudio.netgate.ui.WebsiteBlockerUiState
import com.aistudio.netgate.ui.theme.NetGateTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class WebsiteBlockerTabNavigationTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun setContent() {
        composeRule.setContent {
            NetGateTheme(themeMode = ThemeMode.DARK, themeStyle = NetGateThemeStyle.NETGATE_DEFAULT) {
                WebsiteBlockerContent(
                    state = WebsiteBlockerUiState(),
                    allManagedApps = emptyList(),
                    isFirewallActive = false,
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
                    onOpenDnsProtection = {},
                    familyProtectionState = FamilyProtectionUiState()
                )
            }
        }
    }

    private fun selectTab(tag: String) {
        composeRule.onNodeWithTag(tag).performScrollTo().performClick()
    }

    @Test
    fun `all four tabs exist`() {
        setContent()
        composeRule.onNodeWithTag("ad_blocker_tab_dashboard").assertExists()
        composeRule.onNodeWithTag("ad_blocker_tab_advanced").assertExists()
        composeRule.onNodeWithTag("ad_blocker_tab_analytics").assertExists()
        composeRule.onNodeWithTag("ad_blocker_tab_test_center").assertExists()
    }

    @Test
    fun `test center tab opens existing destination once`() {
        setContent()
        selectTab("ad_blocker_tab_test_center")
        composeRule.onAllNodesWithTag("protection_test_center").assertCountEquals(1)
        composeRule.onNodeWithTag("protection_test_center").assertExists()
    }

    @Test
    fun `dashboard advanced and analytics remain accessible`() {
        setContent()
        selectTab("ad_blocker_tab_advanced")
        composeRule.onNodeWithTag("ad_blocker_advanced_list").assertExists()
        selectTab("ad_blocker_tab_analytics")
        composeRule.onNodeWithTag("ad_blocker_analytics_list").assertExists()
        selectTab("ad_blocker_tab_dashboard")
        composeRule.onNodeWithTag("ad_blocker_dashboard_list").assertExists()
    }

    @Test
    fun `switching tabs works repeatedly without duplicate destinations`() {
        setContent()
        selectTab("ad_blocker_tab_test_center")
        selectTab("ad_blocker_tab_dashboard")
        selectTab("ad_blocker_tab_analytics")
        selectTab("ad_blocker_tab_test_center")
        composeRule.onAllNodesWithTag("protection_test_center").assertCountEquals(1)
        selectTab("ad_blocker_tab_advanced")
        composeRule.onNodeWithTag("ad_blocker_advanced_list").assertExists()
        selectTab("ad_blocker_tab_dashboard")
        composeRule.onNodeWithTag("ad_blocker_dashboard_list").assertExists()
    }
}
