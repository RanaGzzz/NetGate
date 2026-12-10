package com.aistudio.netgate.ui.components

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.aistudio.netgate.data.model.NetGateThemeStyle
import com.aistudio.netgate.ui.theme.NetGateTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h915dp")
class SegmentedVpnHeroCardKillSwitchTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun killSwitchToggleCallbackIsInvoked() {
        var toggledTo: Boolean? = null
        composeRule.setContent {
            NetGateTheme(themeStyle = NetGateThemeStyle.NETGATE_DEFAULT) {
                SegmentedVpnHeroCard(
                    style = NetGateThemeStyle.NETGATE_DEFAULT,
                    darkTheme = false,
                    isConnected = false,
                    selectedTab = VpnEngineTab.WARP,
                    onSelectTab = {},
                    onPrimaryActionClick = {},
                    onOpenLogsClick = {},
                    killSwitchEnabled = false,
                    onToggleKillSwitch = { toggledTo = it }
                )
            }
        }
        composeRule.onNodeWithTag("vpn_ready_kill_switch").performClick()
        assertTrue(toggledTo == true)
    }

    @Test
    fun killSwitchStatusIsDisplayed() {
        composeRule.setContent {
            NetGateTheme(themeStyle = NetGateThemeStyle.NETGATE_DEFAULT) {
                SegmentedVpnHeroCard(
                    style = NetGateThemeStyle.NETGATE_DEFAULT,
                    darkTheme = false,
                    isConnected = false,
                    selectedTab = VpnEngineTab.WARP,
                    onSelectTab = {},
                    onPrimaryActionClick = {},
                    onOpenLogsClick = {},
                    killSwitchEnabled = true,
                    killSwitchEngaged = true,
                    isVpnServiceRunning = true,
                    isKillSwitchActive = true
                )
            }
        }
        composeRule.onNodeWithText("Kill switch is engaged: traffic is blocked while the tunnel recovers.").assertExists()
    }
}