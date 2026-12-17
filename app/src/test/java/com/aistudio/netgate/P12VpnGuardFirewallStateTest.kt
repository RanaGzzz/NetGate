package com.aistudio.netgate

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import com.aistudio.netgate.data.model.ConnectionDetails
import com.aistudio.netgate.data.model.DpiBypassMode
import com.aistudio.netgate.data.model.NetGateThemeStyle
import com.aistudio.netgate.data.model.RemoteVpnServer
import com.aistudio.netgate.data.model.VpnGateServer
import com.aistudio.netgate.data.model.VpnGuardConnectionState
import com.aistudio.netgate.data.model.VpnGuardProfile
import com.aistudio.netgate.data.model.VpnGuardProviderType
import com.aistudio.netgate.data.model.VpnGuardRuntimeState
import com.aistudio.netgate.data.model.VpnGuardSubTab
import com.aistudio.netgate.data.model.VpnGuardUiState
import com.aistudio.netgate.service.WireGuardConfigHelper
import com.aistudio.netgate.ui.components.FirewallHeaderCard
import com.aistudio.netgate.ui.components.SegmentedVpnHeroCard
import com.aistudio.netgate.ui.components.VpnEngineTab
import com.aistudio.netgate.ui.components.VpnGuardContent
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
@Config(sdk = [35], qualifiers = "w411dp-h915dp")
class P12VpnGuardFirewallStateTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun sampleProfile(): VpnGuardProfile {
        val (conf, _) = WireGuardConfigHelper.generateTemplateConfig("nl.example.org:51820")
        return WireGuardConfigHelper.parseToProfile(conf, "Proton NL").getOrThrow()
    }

    private fun sampleGateServer(): VpnGateServer = VpnGateServer(
        hostName = "vpn999",
        ip = "203.0.113.99",
        score = 500000L,
        pingMs = 31,
        speedBps = 55_000_000L,
        countryLong = "Germany",
        countryShort = "DE",
        numVpnSessions = 18,
        uptimeMs = 120000L,
        totalUsers = 500L,
        totalTrafficBytes = 1_000_000L,
        logType = "2weeks",
        operatorName = "University Relay",
        message = "",
        ovpnConfig = "client\ndev tun\nremote 203.0.113.99 443"
    )

    private fun setVpnGuardContent(
        state: VpnGuardUiState,
        onDisconnect: (Boolean) -> Unit = {},
        onConnectProfile: (VpnGuardProfile) -> Unit = {},
        onConnectVpnGateServer: ((VpnGateServer) -> Unit)? = null,
        onConnectRiseupServer: ((RemoteVpnServer) -> Unit)? = null
    ) {
        composeRule.setContent {
            NetGateTheme(themeStyle = NetGateThemeStyle.NETGATE_DEFAULT) {
                VpnGuardContent(
                    state = state,
                    allManagedApps = emptyList(),
                    isLocalFirewallActive = false,
                    nowMillis = 1_000_000L,
                    loadIcon = { null },
                    onSelectSubTab = {},
                    onSelectProfile = {},
                    onImportWireGuardConfig = { _, _, _, _ -> },
                    onGenerateWarpProfile = { _, _, _, _ -> },
                    onGenerateKeypairTemplate = {},
                    onUpdateProfileRouting = { _, _, _ -> },
                    onDeleteProfile = {},
                    onConnectProfile = onConnectProfile,
                    onDisconnect = onDisconnect,
                    onRefreshVpnGate = {},
                    onVpnGateSearchChange = {},
                    onVpnGateSortChange = {},
                    onNotifyMessage = {},
                    onConnectVpnGateServer = onConnectVpnGateServer,
                    onConnectRiseupServer = onConnectRiseupServer
                )
            }
        }
    }

    private fun setFirewallHeader(
        isFirewallActive: Boolean = true,
        isFirewallEnabled: Boolean = isFirewallActive,
        isKillSwitchActive: Boolean = false,
        isVpnGuardActive: Boolean = false,
        isVpnGuardConnecting: Boolean = false,
        isVpnGuardDisconnecting: Boolean = false,
        vpnGuardProfileLabel: String = "Test Profile",
        vpnGuardError: String? = null,
        tunnelError: String? = null
    ) {
        composeRule.setContent {
            NetGateTheme(themeStyle = NetGateThemeStyle.NETGATE_DEFAULT) {
                FirewallHeaderCard(
                    isFirewallActive = isFirewallActive,
                    isFirewallEnabled = isFirewallEnabled,
                    isKillSwitchActive = isKillSwitchActive,
                    connectionDetails = ConnectionDetails(),
                    totalAppsCount = 10,
                    wifiBlockedCount = 0,
                    dataBlockedCount = 0,
                    activeBlockedNowCount = 0,
                    isVpnGuardActive = isVpnGuardActive,
                    isVpnGuardConnecting = isVpnGuardConnecting,
                    isVpnGuardDisconnecting = isVpnGuardDisconnecting,
                    vpnGuardProfileLabel = vpnGuardProfileLabel,
                    vpnGuardError = vpnGuardError,
                    tunnelError = tunnelError,
                    onToggleFirewall = {},
                    onOpenConnectionInfo = {},
                    onOpenDnsProtection = {}
                )
            }
        }
    }

    @Test
    fun `hero CTA shows disconnecting state and is disabled while disconnecting`() {
        var actionCount = 0
        composeRule.setContent {
            NetGateTheme(themeStyle = NetGateThemeStyle.AURORA_BUBBLE) {
                SegmentedVpnHeroCard(
                    style = NetGateThemeStyle.AURORA_BUBBLE,
                    darkTheme = true,
                    isConnected = false,
                    selectedTab = VpnEngineTab.WARP,
                    onSelectTab = {},
                    onPrimaryActionClick = { actionCount++ },
                    onOpenLogsClick = {},
                    runtime = VpnGuardRuntimeState(
                        connectionState = VpnGuardConnectionState.DISCONNECTING,
                        activeProfileName = "Cloudflare WARP"
                    )
                )
            }
        }
        composeRule.onNodeWithTag("vpn_hero_primary_cta")
            .assertTextContains("Disconnecting…")
            .assertIsNotEnabled()
        assertEquals(0, actionCount)
    }

    @Test
    fun `hero CTA still cancels a connecting tunnel`() {
        var actionCount = 0
        composeRule.setContent {
            NetGateTheme(themeStyle = NetGateThemeStyle.NETGATE_DEFAULT) {
                SegmentedVpnHeroCard(
                    style = NetGateThemeStyle.NETGATE_DEFAULT,
                    darkTheme = false,
                    isConnected = false,
                    selectedTab = VpnEngineTab.WARP,
                    onSelectTab = {},
                    onPrimaryActionClick = { actionCount++ },
                    onOpenLogsClick = {},
                    runtime = VpnGuardRuntimeState(
                        connectionState = VpnGuardConnectionState.CONNECTING,
                        activeProfileName = "Cloudflare WARP"
                    )
                )
            }
        }
        composeRule.onNodeWithTag("vpn_hero_primary_cta")
            .assertTextContains("Cancel Connecting…")
            .performClick()
        assertEquals(1, actionCount)
    }

    @Test
    fun `profile card shows disconnecting state and disables connect while disconnecting`() {
        val profile = sampleProfile()
        var connectCount = 0
        setVpnGuardContent(
            state = VpnGuardUiState(
                selectedSubTab = VpnGuardSubTab.PROFILES,
                profiles = listOf(profile),
                selectedProfileId = profile.id,
                runtimeState = VpnGuardRuntimeState(
                    connectionState = VpnGuardConnectionState.DISCONNECTING,
                    activeProfileId = profile.id,
                    activeProfileName = profile.name
                )
            ),
            onConnectProfile = { connectCount++ }
        )
        composeRule.onNodeWithTag("vpn_guard_screen")
            .performScrollToNode(hasTestTag("vpn_guard_profile_connect_${profile.id}"))
        composeRule.onNodeWithTag("vpn_guard_profile_connect_${profile.id}")
            .assertTextContains("Disconnecting…")
            .assertIsNotEnabled()
        assertEquals(0, connectCount)
    }

    @Test
    fun `vpngate server card shows disconnecting state and disables connect while disconnecting`() {
        val server = sampleGateServer()
        var connectCount = 0
        setVpnGuardContent(
            state = VpnGuardUiState(
                selectedSubTab = VpnGuardSubTab.VPNGATE,
                vpnGateServers = listOf(server),
                runtimeState = VpnGuardRuntimeState(
                    connectionState = VpnGuardConnectionState.DISCONNECTING,
                    activeServerIp = server.ip
                )
            ),
            onConnectVpnGateServer = { connectCount++ }
        )
        composeRule.onNodeWithTag("vpn_guard_screen")
            .performScrollToNode(hasTestTag("vpngate_connect_${server.ip}"))
        composeRule.onNodeWithText("Disconnecting…").assertIsDisplayed()
        composeRule.onNodeWithTag("vpngate_connect_${server.ip}").assertIsNotEnabled()
        assertEquals(0, connectCount)
    }

    @Test
    fun `remote server card shows disconnecting state and disables connect while disconnecting`() {
        val server = RemoteVpnServer(
            id = "riseup_sea_disconnect",
            title = "RiseupVPN • Seattle (US)",
            hostOrIp = "vpn01-sea.riseup.net",
            endpointSummary = "198.51.100.11:1194 (UDP)",
            subtitle = "LEAP Anonymous Cert • UDP:1194 • vpn01-sea.riseup.net",
            countryShort = "US",
            badgeLabel = "UDP 1194",
            ovpnConfig = "client\ndev tun\nremote 198.51.100.11 1194 udp",
            providerType = VpnGuardProviderType.RISEUP_VPN
        )
        var connectCount = 0
        setVpnGuardContent(
            state = VpnGuardUiState(
                selectedSubTab = VpnGuardSubTab.RISEUP,
                riseupServers = listOf(server),
                runtimeState = VpnGuardRuntimeState(
                    connectionState = VpnGuardConnectionState.DISCONNECTING,
                    activeServerIp = "198.51.100.11"
                )
            ),
            onConnectRiseupServer = { connectCount++ }
        )
        composeRule.onNodeWithTag("vpn_guard_screen")
            .performScrollToNode(hasTestTag("remote_connect_${server.id}"))
        composeRule.onNodeWithTag("remote_connect_${server.id}")
            .assertTextContains("Disconnecting…")
            .assertIsNotEnabled()
        composeRule.onNodeWithText("Disconnecting…").assertIsDisplayed()
        runCatching { composeRule.onNodeWithTag("remote_connect_${server.id}").performClick() }
        assertEquals(0, connectCount)
    }

    @Test
    fun `vpngate shows empty state after loading finishes with no results`() {
        setVpnGuardContent(
            state = VpnGuardUiState(
                selectedSubTab = VpnGuardSubTab.VPNGATE,
                vpnGateServers = emptyList(),
                isLoadingVpnGate = false,
                vpnGateError = null
            )
        )
        composeRule.onNodeWithTag("vpn_guard_screen")
            .performScrollToNode(hasTestTag("vpngate_empty_state"))
        composeRule.onNodeWithTag("vpngate_empty_state").assertIsDisplayed()
        composeRule.onNodeWithText("No VPNGate servers available right now.").assertIsDisplayed()
    }

    @Test
    fun `riseup and public openvpn show empty states after loading finishes with no results`() {
        var subTab by mutableStateOf(VpnGuardSubTab.RISEUP)
        composeRule.setContent {
            NetGateTheme(themeStyle = NetGateThemeStyle.NETGATE_DEFAULT) {
                VpnGuardContent(
                    state = VpnGuardUiState(
                        selectedSubTab = subTab,
                        riseupServers = emptyList(),
                        isLoadingRiseup = false,
                        publicOpenVpnServers = emptyList(),
                        isLoadingPublicOpenVpn = false
                    ),
                    allManagedApps = emptyList(),
                    isLocalFirewallActive = false,
                    nowMillis = 1_000_000L,
                    loadIcon = { null },
                    onSelectSubTab = { subTab = it },
                    onSelectProfile = {},
                    onImportWireGuardConfig = { _, _, _, _ -> },
                    onGenerateWarpProfile = { _, _, _, _ -> },
                    onGenerateKeypairTemplate = {},
                    onUpdateProfileRouting = { _, _, _ -> },
                    onDeleteProfile = {},
                    onConnectProfile = {},
                    onDisconnect = {},
                    onRefreshVpnGate = {},
                    onVpnGateSearchChange = {},
                    onVpnGateSortChange = {},
                    onNotifyMessage = {}
                )
            }
        }
        composeRule.onNodeWithTag("vpn_guard_screen")
            .performScrollToNode(hasTestTag("riseup_empty_state"))
        composeRule.onNodeWithTag("riseup_empty_state").assertIsDisplayed()
        composeRule.onNodeWithText("No RiseupVPN servers available right now.").assertIsDisplayed()

        subTab = VpnGuardSubTab.PUBLIC_OPENVPN
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("vpn_guard_screen")
            .performScrollToNode(hasTestTag("public_openvpn_empty_state"))
        composeRule.onNodeWithTag("public_openvpn_empty_state").assertIsDisplayed()
        composeRule.onNodeWithText("No Public OpenVPN servers available right now.").assertIsDisplayed()
    }

    @Test
    fun `warp generation error is shown inline in add config`() {
        setVpnGuardContent(
            state = VpnGuardUiState(
                selectedSubTab = VpnGuardSubTab.PROFILES,
                warpError = "WARP registration failed"
            )
        )
        composeRule.onNodeWithTag("vpn_guard_tab_add_config").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("vpn_guard_screen")
            .performScrollToNode(hasTestTag("vpn_guard_warp_error"))
        composeRule.onNodeWithTag("vpn_guard_warp_error").assertIsDisplayed()
        composeRule.onNodeWithText("WARP registration failed").assertIsDisplayed()
    }

    @Test
    fun `provider fetch errors are shown inline for each provider`() {
        setVpnGuardContent(
            state = VpnGuardUiState(
                selectedSubTab = VpnGuardSubTab.PROVIDERS,
                warpError = "WARP failed",
                riseupFetchError = "Riseup failed",
                protonFetchError = "Proton failed",
                communityOvpnFetchError = "Community failed"
            )
        )
        listOf(
            "provider_warp_error" to "WARP failed",
            "provider_riseup_error" to "Riseup failed",
            "provider_proton_error" to "Proton failed",
            "provider_community_error" to "Community failed"
        ).forEach { (tag, message) ->
            composeRule.onNodeWithTag("vpn_guard_screen").performScrollToNode(hasTestTag(tag))
            composeRule.onNodeWithTag(tag).assertIsDisplayed()
            composeRule.onNodeWithText(message).assertIsDisplayed()
        }
    }

    @Test
    fun `kill switch active shows distinct status and does not ask to enable firewall again`() {
        setFirewallHeader(
            isFirewallActive = false,
            isFirewallEnabled = true,
            isKillSwitchActive = true
        )
        composeRule.onNodeWithText("Kill Switch Active").assertIsDisplayed()
        composeRule.onNodeWithText("Firewall enabled • traffic blocked while the tunnel recovers")
            .assertIsDisplayed()
        composeRule.onNodeWithText("Firewall Paused").assertDoesNotExist()
        composeRule.onNodeWithText("Enable to enforce rules").assertDoesNotExist()
    }

    @Test
    fun `kill switch active with firewall disabled still shows distinct status`() {
        setFirewallHeader(
            isFirewallActive = false,
            isFirewallEnabled = false,
            isKillSwitchActive = true
        )
        composeRule.onNodeWithText("Kill Switch Active").assertIsDisplayed()
        composeRule.onNodeWithText("Traffic blocked while the tunnel recovers").assertIsDisplayed()
        composeRule.onNodeWithText("Enable to enforce rules").assertDoesNotExist()
    }

    @Test
    fun `firewall header distinguishes connected connecting and disconnecting VPN states`() {
        var state by mutableStateOf(VpnGuardConnectionState.CONNECTED)
        composeRule.setContent {
            NetGateTheme(themeStyle = NetGateThemeStyle.NETGATE_DEFAULT) {
                FirewallHeaderCard(
                    isFirewallActive = true,
                    connectionDetails = ConnectionDetails(),
                    totalAppsCount = 10,
                    wifiBlockedCount = 0,
                    dataBlockedCount = 0,
                    activeBlockedNowCount = 0,
                    isVpnGuardActive = state == VpnGuardConnectionState.CONNECTED,
                    isVpnGuardConnecting = state == VpnGuardConnectionState.CONNECTING,
                    isVpnGuardDisconnecting = state == VpnGuardConnectionState.DISCONNECTING,
                    vpnGuardProfileLabel = "Test Profile",
                    onToggleFirewall = {},
                    onOpenConnectionInfo = {},
                    onOpenDnsProtection = {}
                )
            }
        }
        composeRule.onNodeWithText("VPN • Test Profile Active").assertIsDisplayed()

        state = VpnGuardConnectionState.CONNECTING
        composeRule.waitForIdle()
        composeRule.onNodeWithText("VPN • Test Profile Connecting…").assertIsDisplayed()
        composeRule.onNodeWithText("VPN • Test Profile Active").assertDoesNotExist()

        state = VpnGuardConnectionState.DISCONNECTING
        composeRule.waitForIdle()
        composeRule.onNodeWithText("VPN • Test Profile Disconnecting…").assertIsDisplayed()
        composeRule.onNodeWithText("VPN • Test Profile Active").assertDoesNotExist()
    }

    @Test
    fun `firewall header shows VPN Guard error and tunnel error independently`() {
        setFirewallHeader(
            vpnGuardError = "VPN Guard handshake failed",
            tunnelError = "Firewall tunnel failed"
        )
        composeRule.onNodeWithTag("header_vpn_guard_error").assertIsDisplayed()
        composeRule.onNodeWithText("VPN Guard handshake failed").assertIsDisplayed()
        composeRule.onNodeWithTag("header_tunnel_error").assertIsDisplayed()
        composeRule.onNodeWithText("Firewall tunnel failed").assertIsDisplayed()
    }

    @Test
    fun `firewall header shows only VPN Guard error when tunnel error is absent`() {
        setFirewallHeader(vpnGuardError = "VPN Guard handshake failed", tunnelError = null)
        composeRule.onNodeWithTag("header_vpn_guard_error").assertIsDisplayed()
        composeRule.onNodeWithTag("header_tunnel_error").assertDoesNotExist()
    }

    @Test
    fun `firewall header shows only tunnel error when VPN Guard error is absent`() {
        setFirewallHeader(vpnGuardError = null, tunnelError = "Firewall tunnel failed")
        composeRule.onNodeWithTag("header_vpn_guard_error").assertDoesNotExist()
        composeRule.onNodeWithTag("header_tunnel_error").assertIsDisplayed()
    }

    @Test
    fun `hero CTA does not start a new connection while disconnecting`() {
        var actionCount = 0
        composeRule.setContent {
            NetGateTheme(themeStyle = NetGateThemeStyle.NETGATE_DEFAULT) {
                SegmentedVpnHeroCard(
                    style = NetGateThemeStyle.NETGATE_DEFAULT,
                    darkTheme = false,
                    isConnected = false,
                    selectedTab = VpnEngineTab.WARP,
                    onSelectTab = {},
                    onPrimaryActionClick = { actionCount++ },
                    onOpenLogsClick = {},
                    dpiBypassMode = DpiBypassMode.OFF,
                    runtime = VpnGuardRuntimeState(
                        connectionState = VpnGuardConnectionState.DISCONNECTING
                    )
                )
            }
        }
        composeRule.onNodeWithTag("vpn_hero_primary_cta").assertIsNotEnabled()
        assertFalse(actionCount > 0)
        assertTrue(actionCount == 0)
    }
}
