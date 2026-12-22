package com.aistudio.netgate.ui.components

import androidx.compose.ui.test.assertContentDescriptionContains
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.aistudio.netgate.data.model.DpiBypassMode
import com.aistudio.netgate.data.model.NetGateThemeStyle
import com.aistudio.netgate.data.model.VpnGuardConnectionState
import com.aistudio.netgate.data.model.VpnGuardProtocol
import com.aistudio.netgate.data.model.VpnGuardProviderType
import com.aistudio.netgate.data.model.VpnGuardRoutingMode
import com.aistudio.netgate.data.model.VpnGuardRuntimeState
import com.aistudio.netgate.ui.theme.CloudflareOrange
import com.aistudio.netgate.ui.theme.NetGateTheme
import com.aistudio.netgate.ui.theme.accentColor as providerAccentColor
import kotlin.math.abs
import org.junit.Assert.assertEquals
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
    fun dpiBypassShowsPausedSemanticsWhenVpnConnected() {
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
        composeRule.onNodeWithText("DPI Bypass").assertIsDisplayed()
        composeRule.onNodeWithTag("vpn_dpi_status_pill")
            .assertContentDescriptionContains("paused", substring = true, ignoreCase = true)
    }

    @Test
    fun dpiBypassShowsEnabledSemanticsWhenVpnDisconnected() {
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
        composeRule.onNodeWithText("DPI Bypass").assertIsDisplayed()
        composeRule.onNodeWithTag("vpn_dpi_status_pill")
            .assertContentDescriptionContains("enabled", substring = true, ignoreCase = true)
        composeRule.onNodeWithTag("vpn_firewall_status_pill")
            .assertContentDescriptionContains("active", substring = true, ignoreCase = true)
    }

    @Test
    fun unifiedCardExpandsLiveTelemetryWhenConnected() {
        val now = 1_000_000L
        val runtime = VpnGuardRuntimeState(
            connectionState = VpnGuardConnectionState.CONNECTED,
            protocol = VpnGuardProtocol.WIREGUARD,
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
        composeRule.onNodeWithTag("vpn_dpi_status_pill")
            .assertContentDescriptionContains("paused", substring = true, ignoreCase = true)
    }

    @Test
    fun allThreeProtectionPillsShareSingleRowWithoutInfoIconOrVerboseLabels() {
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
                    killSwitchEnabled = true,
                    dpiBypassMode = DpiBypassMode.AUTOPILOT,
                    isLocalFirewallActive = true
                )
            }
        }
        composeRule.onNodeWithTag("vpn_kill_switch_info_button").assertDoesNotExist()
        composeRule.onNodeWithText("Kill Switch").assertIsDisplayed()
        composeRule.onNodeWithText("DPI Bypass").assertIsDisplayed()
        composeRule.onNodeWithText("Firewall").assertIsDisplayed()
        composeRule.onNodeWithText("Kill Switch: ON").assertDoesNotExist()
        composeRule.onNodeWithText("DPI Bypass Enabled (Autopilot)").assertDoesNotExist()
        composeRule.onNodeWithText("Firewall Bypass ON").assertDoesNotExist()

        composeRule.onNodeWithTag("vpn_ready_kill_switch")
            .assertContentDescriptionContains("ON", substring = true, ignoreCase = true)

        val killBounds = composeRule.onNodeWithTag("vpn_ready_kill_switch").getUnclippedBoundsInRoot()
        val dpiBounds = composeRule.onNodeWithTag("vpn_dpi_status_pill").getUnclippedBoundsInRoot()
        val fwBounds = composeRule.onNodeWithTag("vpn_firewall_status_pill").getUnclippedBoundsInRoot()

        val killCenterY = (killBounds.top.value + killBounds.bottom.value) / 2f
        val dpiCenterY = (dpiBounds.top.value + dpiBounds.bottom.value) / 2f
        val fwCenterY = (fwBounds.top.value + fwBounds.bottom.value) / 2f

        assertTrue("Expected Kill Switch and DPI Bypass on same row ($killCenterY vs $dpiCenterY)", abs(killCenterY - dpiCenterY) < 2f)
        assertTrue("Expected DPI Bypass and Firewall on same row ($dpiCenterY vs $fwCenterY)", abs(dpiCenterY - fwCenterY) < 2f)
    }

    @Test
    fun splitTunnelingPillAlwaysVisibleForWholeSystemAndAppModes() {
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
                    routingMode = VpnGuardRoutingMode.WHOLE_SYSTEM,
                    hasActiveOrSelectedProfile = true
                )
            }
        }
        composeRule.onNodeWithTag("vpn_split_tunneling_pill").assertIsDisplayed()
        composeRule.onNodeWithText("WHOLE SYSTEM").assertIsDisplayed()
    }

    @Test
    fun splitTunnelingPillShowsSelectedAppsCount() {
        composeRule.setContent {
            NetGateTheme(themeStyle = NetGateThemeStyle.AURORA_BUBBLE) {
                SegmentedVpnHeroCard(
                    style = NetGateThemeStyle.AURORA_BUBBLE,
                    darkTheme = true,
                    isConnected = false,
                    selectedTab = VpnEngineTab.WIREGUARD,
                    onSelectTab = {},
                    onPrimaryActionClick = {},
                    onOpenLogsClick = {},
                    routingMode = VpnGuardRoutingMode.SELECTED_APPS,
                    routedPackagesCount = 3
                )
            }
        }
        composeRule.onNodeWithTag("vpn_split_tunneling_pill").assertIsDisplayed()
        composeRule.onNodeWithText("SPLIT TUNNELING • 3 APPS").assertIsDisplayed()
    }

    @Test
    fun splitTunnelingPillShowsExcludedAppsCountWhenConnected() {
        val runtime = VpnGuardRuntimeState(
            connectionState = VpnGuardConnectionState.CONNECTED,
            routingMode = VpnGuardRoutingMode.EXCLUDE_APPS,
            routedPackagesCount = 2
        )
        composeRule.setContent {
            NetGateTheme(themeStyle = NetGateThemeStyle.AURORA_BUBBLE) {
                SegmentedVpnHeroCard(
                    style = NetGateThemeStyle.AURORA_BUBBLE,
                    darkTheme = true,
                    isConnected = true,
                    selectedTab = VpnEngineTab.OPENVPN,
                    onSelectTab = {},
                    onPrimaryActionClick = {},
                    onOpenLogsClick = {},
                    runtime = runtime
                )
            }
        }
        composeRule.onNodeWithTag("vpn_split_tunneling_pill").assertIsDisplayed()
        composeRule.onNodeWithText("ALL APPS • EXCL. 2").assertIsDisplayed()
    }

    @Test
    fun ambientWaveShowsWhenDisconnectedAndLiveWaveWhenConnected() {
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
                    isSplitTunnelingActive = true
                )
            }
        }
        composeRule.onNodeWithTag("vpn_waveform_ambient").assertIsDisplayed()
        composeRule.onNodeWithTag("vpn_shield_status_pill").assertIsDisplayed()
        composeRule.onNodeWithTag("vpn_split_tunneling_pill").assertIsDisplayed()
        composeRule.onNodeWithText("Standby").assertIsDisplayed()
        composeRule.onNodeWithText("READY").assertIsDisplayed()
    }

    @Test
    fun liveWaveShowsWhenVpnConnected() {
        composeRule.setContent {
            NetGateTheme(themeStyle = NetGateThemeStyle.AURORA_BUBBLE) {
                SegmentedVpnHeroCard(
                    style = NetGateThemeStyle.AURORA_BUBBLE,
                    darkTheme = true,
                    isConnected = true,
                    selectedTab = VpnEngineTab.WIREGUARD,
                    onSelectTab = {},
                    onPrimaryActionClick = {},
                    onOpenLogsClick = {}
                )
            }
        }
        composeRule.onNodeWithTag("vpn_waveform_live").assertIsDisplayed()
        composeRule.onNodeWithText("LIVE").assertIsDisplayed()
    }

    @Test
    fun engineAccentColorsMatchNetGateProviderIcons() {
        assertEquals(CloudflareOrange, VpnEngineTab.WARP.accentColor())
        assertEquals(VpnGuardProviderType.CUSTOM_WIREGUARD.providerAccentColor(), VpnEngineTab.WIREGUARD.accentColor())
        assertEquals(VpnGuardProviderType.CUSTOM_OPENVPN.providerAccentColor(), VpnEngineTab.OPENVPN.accentColor())
        assertEquals(VpnGuardProviderType.VPNGATE.providerAccentColor(), VpnEngineTab.VPNGATE.accentColor())
    }

    @Test
    fun dpiPillColorsMatchAllConnectionAndToggleStates() {
        assertEquals(
            com.aistudio.netgate.ui.theme.BlockedRed,
            resolveDpiPillAccent(isVpnConnected = true, isDpiEnabled = false)
        )
        assertEquals(
            com.aistudio.netgate.ui.theme.WarningAmber,
            resolveDpiPillAccent(isVpnConnected = true, isDpiEnabled = true)
        )
        assertEquals(
            com.aistudio.netgate.ui.theme.EmeraldPrimary,
            resolveDpiPillAccent(isVpnConnected = false, isDpiEnabled = true)
        )
        assertEquals(
            com.aistudio.netgate.ui.theme.BlockedRed,
            resolveDpiPillAccent(isVpnConnected = false, isDpiEnabled = false)
        )
    }

    @Test
    fun killSwitchPillColorIsGreenWhenOnAndRedWhenOff() {
        assertEquals(
            com.aistudio.netgate.ui.theme.EmeraldPrimary,
            resolveKillSwitchPillAccent(killSwitchEnabled = true)
        )
        assertEquals(
            com.aistudio.netgate.ui.theme.BlockedRed,
            resolveKillSwitchPillAccent(killSwitchEnabled = false)
        )
    }

    @Test
    fun splitTunnelStatusColorsMatchOffOnWholeSystemAndAllApps() {
        val off = resolveSplitTunnelStatus(
            isSplitTunnelingActive = false,
            routingMode = VpnGuardRoutingMode.WHOLE_SYSTEM,
            routedPackagesCount = 0,
            hasActiveOrSelectedProfile = false
        )
        assertEquals(com.aistudio.netgate.ui.theme.BlockedRed, off.accent)

        val on = resolveSplitTunnelStatus(
            isSplitTunnelingActive = true,
            routingMode = VpnGuardRoutingMode.SELECTED_APPS,
            routedPackagesCount = 3,
            hasActiveOrSelectedProfile = true
        )
        assertEquals(com.aistudio.netgate.ui.theme.EmeraldPrimary, on.accent)

        val wholeSystem = resolveSplitTunnelStatus(
            isSplitTunnelingActive = false,
            routingMode = VpnGuardRoutingMode.WHOLE_SYSTEM,
            routedPackagesCount = 0,
            hasActiveOrSelectedProfile = true
        )
        assertEquals(com.aistudio.netgate.ui.theme.WifiAccent, wholeSystem.accent)

        val allApps = resolveSplitTunnelStatus(
            isSplitTunnelingActive = true,
            routingMode = VpnGuardRoutingMode.EXCLUDE_APPS,
            routedPackagesCount = 2,
            hasActiveOrSelectedProfile = true
        )
        assertEquals(com.aistudio.netgate.ui.theme.DataAccent, allApps.accent)
    }

    @Test
    fun redesignedAddVpnConfigCardInvokesAllActions() {
        var warp = false
        var imported = false
        var pasted = false
        var keypair = false
        composeRule.setContent {
            NetGateTheme(themeStyle = NetGateThemeStyle.AURORA_BUBBLE) {
                AddVpnConfigCard(
                    isGeneratingWarp = false,
                    warpError = null,
                    onGenerateWarpClick = { warp = true },
                    onImportFileClick = { imported = true },
                    onPasteConfigClick = { pasted = true },
                    onGenerateKeypairClick = { keypair = true }
                )
            }
        }
        composeRule.onNodeWithText("Add VPN Config").assertIsDisplayed()
        composeRule.onNodeWithTag("vpn_guard_generate_warp_button").performClick()
        composeRule.onNodeWithTag("vpn_guard_import_conf_button").performClick()
        composeRule.onNodeWithTag("vpn_guard_paste_conf_button").performClick()
        composeRule.onNodeWithTag("vpn_guard_keypair_button").performClick()
        assertTrue(warp && imported && pasted && keypair)
    }
}