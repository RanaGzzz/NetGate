package com.aistudio.netgate.ui.components

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.assertIsDisplayed
import com.aistudio.netgate.data.model.DpiBypassMode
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

    @Test
    fun dpiBypassShowsDisconnectedWhenVpnConnected() {
        composeRule.setContent {
            NetGateTheme(themeStyle = NetGateThemeStyle.AURORA_BUBBLE) {
                SegmentedVpnHeroCard(
                    style = NetGateThemeStyle.AURORA_BUBBLE,
                    darkTheme = true,
                    isConnected = true,
                    selectedTab = VpnEngineTab.WARP,
                    onSelectTab = {},
                    onPrimaryActionClick = {},
                    onOpenLogsClick = {},
                    dpiBypassMode = DpiBypassMode.AUTOPILOT
                )
            }
        }
        composeRule.onNodeWithTag("vpn_hero_dpi_status_banner").assertIsDisplayed()
        composeRule.onNodeWithText("DPI Bypass Disconnected").assertIsDisplayed()
    }

    @Test
    fun dpiBypassShowsEnabledWhenVpnDisconnected() {
        composeRule.setContent {
            NetGateTheme(themeStyle = NetGateThemeStyle.AURORA_BUBBLE) {
                SegmentedVpnHeroCard(
                    style = NetGateThemeStyle.AURORA_BUBBLE,
                    darkTheme = true,
                    isConnected = false,
                    selectedTab = VpnEngineTab.WARP,
                    onSelectTab = {},
                    onPrimaryActionClick = {},
                    onOpenLogsClick = {},
                    dpiBypassMode = DpiBypassMode.AUTOPILOT,
                    isLocalFirewallActive = true
                )
            }
        }
        composeRule.onNodeWithTag("vpn_hero_dpi_status_banner").assertIsDisplayed()
        composeRule.onNodeWithText("DPI Bypass Enabled (Autopilot)").assertIsDisplayed()
    }

    @Test
    fun unifiedCardExpandsLiveTelemetryWhenConnected() {
        val now = 1_000_000L
        val runtime = com.aistudio.netgate.data.model.VpnGuardRuntimeState(
            connectionState = com.aistudio.netgate.data.model.VpnGuardConnectionState.CONNECTED,
            protocol = com.aistudio.netgate.data.model.VpnGuardProtocol.WIREGUARD,
            activeProfileId = "warp-1",
            activeProfileName = "Cloudflare WARP",
            endpoint = "engage.cloudflareclient.com:2408",
            tunnelAddresses = "172.16.0.2",
            rxBytes = 12_500_000L,
            txBytes = 2_400_000L,
            rxSpeedBytesPerSec = 420_000L,
            txSpeedBytesPerSec = 95_000L,
            connectedSinceMs = now - 65_000L
        )
        composeRule.setContent {
            NetGateTheme(themeStyle = NetGateThemeStyle.AURORA_BUBBLE) {
                SegmentedVpnHeroCard(
                    style = NetGateThemeStyle.AURORA_BUBBLE,
                    darkTheme = true,
                    isConnected = true,
                    selectedTab = VpnEngineTab.WARP,
                    onSelectTab = {},
                    onPrimaryActionClick = {},
                    onOpenLogsClick = {},
                    dpiBypassMode = DpiBypassMode.SNI_SPLIT,
                    runtime = runtime,
                    nowMillis = now
                )
            }
        }
        composeRule.onNodeWithTag("vpn_live_telemetry_card").assertIsDisplayed()
        composeRule.onNodeWithText("Tunnel IP: 172.16.0.2").assertIsDisplayed()
        composeRule.onNodeWithText("DPI Bypass Disconnected").assertIsDisplayed()
    }

    @Test
    fun dpiAndFirewallStatusAreCombinedIntoSingleCard() {
        composeRule.setContent {
            NetGateTheme(themeStyle = NetGateThemeStyle.AURORA_BUBBLE) {
                SegmentedVpnHeroCard(
                    style = NetGateThemeStyle.AURORA_BUBBLE,
                    darkTheme = true,
                    isConnected = false,
                    selectedTab = VpnEngineTab.WARP,
                    onSelectTab = {},
                    onPrimaryActionClick = {},
                    onOpenLogsClick = {},
                    dpiBypassMode = DpiBypassMode.AUTOPILOT,
                    isLocalFirewallActive = true
                )
            }
        }
        composeRule.onNodeWithTag("vpn_hero_dpi_status_banner").assertIsDisplayed()
        composeRule.onNodeWithText("DPI Bypass Enabled (Autopilot)").assertIsDisplayed()
        composeRule.onNodeWithText("Firewall: Active • Local TUN pauses on VPN connect").assertIsDisplayed()
    }
}