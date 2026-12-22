package com.aistudio.netgate

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.aistudio.netgate.data.model.ConnectionDetails
import com.aistudio.netgate.data.model.NetGateThemeStyle
import com.aistudio.netgate.data.model.VpnGuardConnectionState
import com.aistudio.netgate.data.model.VpnGuardRuntimeState
import com.aistudio.netgate.service.VpnGuardManager
import com.aistudio.netgate.ui.components.FirewallHeaderCard
import com.aistudio.netgate.ui.theme.NetGateTheme
import com.aistudio.netgate.ui.theme.ProtectionVisualState
import com.aistudio.netgate.ui.theme.resolveFirewallVisualState
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h915dp")
class FirewallStatusVpnConnectionTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `resolver applies strict VPN-connected priority`() {
        assertEquals(
            ProtectionVisualState.OFF,
            resolveFirewallVisualState(isFirewallEnabled = false, isVpnGuardActive = true)
        )
        assertEquals(
            ProtectionVisualState.OFF,
            resolveFirewallVisualState(isFirewallEnabled = false, isVpnGuardActive = false)
        )
        assertEquals(
            ProtectionVisualState.PAUSED,
            resolveFirewallVisualState(
                isFirewallEnabled = true,
                isFirewallActive = true,
                isVpnGuardActive = true
            )
        )
        assertEquals(
            ProtectionVisualState.ON,
            resolveFirewallVisualState(
                isFirewallEnabled = true,
                isFirewallActive = true,
                isVpnGuardActive = false
            )
        )
        assertEquals(
            ProtectionVisualState.OFF,
            resolveFirewallVisualState(
                isFirewallEnabled = true,
                isFirewallActive = false,
                isVpnGuardActive = false
            )
        )
    }

    @Test
    fun `resolver does not treat non-connected VPN states as connected`() {
        val nonConnectedStates = listOf(
            VpnGuardConnectionState.CONNECTING,
            VpnGuardConnectionState.DISCONNECTING,
            VpnGuardConnectionState.ERROR,
            VpnGuardConnectionState.DISCONNECTED
        )
        nonConnectedStates.forEach { state ->
            assertEquals(
                ProtectionVisualState.ON,
                resolveFirewallVisualState(
                    isFirewallEnabled = true,
                    isFirewallActive = true,
                    vpnConnectionState = state
                )
            )
            assertEquals(
                ProtectionVisualState.OFF,
                resolveFirewallVisualState(
                    isFirewallEnabled = true,
                    isFirewallActive = false,
                    vpnConnectionState = state
                )
            )
        }
        assertEquals(
            ProtectionVisualState.PAUSED,
            resolveFirewallVisualState(
                isFirewallEnabled = true,
                isFirewallActive = true,
                vpnConnectionState = VpnGuardConnectionState.CONNECTED
            )
        )
    }

    @Test
    fun `disabled firewall is OFF even when VPN is connected`() {
        composeRule.setContent {
            NetGateTheme(themeStyle = NetGateThemeStyle.NETGATE_DEFAULT) {
                FirewallHeaderCard(
                    isFirewallActive = false,
                    isFirewallEnabled = false,
                    connectionDetails = ConnectionDetails(),
                    totalAppsCount = 10,
                    wifiBlockedCount = 0,
                    dataBlockedCount = 0,
                    activeBlockedNowCount = 0,
                    isVpnGuardActive = true,
                    onToggleFirewall = {},
                    onOpenConnectionInfo = {},
                    onOpenDnsProtection = {}
                )
            }
        }
        composeRule.onNodeWithText("Firewall Off").assertIsDisplayed()
    }

    @Test
    fun `enabled firewall with connected VPN is PAUSED`() {
        composeRule.setContent {
            NetGateTheme(themeStyle = NetGateThemeStyle.NETGATE_DEFAULT) {
                FirewallHeaderCard(
                    isFirewallActive = false,
                    isFirewallEnabled = true,
                    connectionDetails = ConnectionDetails(),
                    totalAppsCount = 10,
                    wifiBlockedCount = 0,
                    dataBlockedCount = 0,
                    activeBlockedNowCount = 0,
                    isVpnGuardActive = true,
                    onToggleFirewall = {},
                    onOpenConnectionInfo = {},
                    onOpenDnsProtection = {}
                )
            }
        }
        composeRule.onNodeWithText("Firewall Paused").assertIsDisplayed()
    }

    @Test
    fun `enabled firewall follows truthful state for non-connected VPN states`() {
        var firewallActive by mutableStateOf(true)
        composeRule.setContent {
            NetGateTheme(themeStyle = NetGateThemeStyle.NETGATE_DEFAULT) {
                FirewallHeaderCard(
                    isFirewallActive = firewallActive,
                    isFirewallEnabled = true,
                    connectionDetails = ConnectionDetails(),
                    totalAppsCount = 10,
                    wifiBlockedCount = 0,
                    dataBlockedCount = 0,
                    activeBlockedNowCount = 0,
                    isVpnGuardActive = false,
                    isVpnGuardConnecting = true,
                    onToggleFirewall = {},
                    onOpenConnectionInfo = {},
                    onOpenDnsProtection = {}
                )
            }
        }
        composeRule.onNodeWithText("Firewall Active").assertIsDisplayed()

        firewallActive = false
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Firewall Off").assertIsDisplayed()
    }

    @Test
    fun `VPN state transition changes Firewall status ON to PAUSED and back`() {
        var vpnState by mutableStateOf(VpnGuardConnectionState.DISCONNECTED)
        composeRule.setContent {
            NetGateTheme(themeStyle = NetGateThemeStyle.NETGATE_DEFAULT) {
                FirewallHeaderCard(
                    isFirewallActive = true,
                    isFirewallEnabled = true,
                    connectionDetails = ConnectionDetails(),
                    totalAppsCount = 10,
                    wifiBlockedCount = 0,
                    dataBlockedCount = 0,
                    activeBlockedNowCount = 0,
                    isVpnGuardActive = vpnState == VpnGuardConnectionState.CONNECTED,
                    isVpnGuardConnecting = vpnState == VpnGuardConnectionState.CONNECTING,
                    onToggleFirewall = {},
                    onOpenConnectionInfo = {},
                    onOpenDnsProtection = {}
                )
            }
        }
        composeRule.onNodeWithText("Firewall Active").assertIsDisplayed()

        vpnState = VpnGuardConnectionState.CONNECTED
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Firewall Paused").assertIsDisplayed()
        composeRule.onNodeWithText("Firewall Active").assertDoesNotExist()

        vpnState = VpnGuardConnectionState.DISCONNECTED
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Firewall Active").assertIsDisplayed()
        composeRule.onNodeWithText("Firewall Paused").assertDoesNotExist()
    }

    @Test
    fun `Firewall card follows actual VPN runtime state propagation`() {
        VpnGuardManager.setRuntimeStateForTesting(
            VpnGuardRuntimeState(connectionState = VpnGuardConnectionState.DISCONNECTED)
        )
        composeRule.setContent {
            NetGateTheme(themeStyle = NetGateThemeStyle.NETGATE_DEFAULT) {
                FirewallHeaderCard(
                    isFirewallActive = true,
                    isFirewallEnabled = true,
                    connectionDetails = ConnectionDetails(),
                    totalAppsCount = 10,
                    wifiBlockedCount = 0,
                    dataBlockedCount = 0,
                    activeBlockedNowCount = 0,
                    isVpnGuardActive = false,
                    onToggleFirewall = {},
                    onOpenConnectionInfo = {},
                    onOpenDnsProtection = {}
                )
            }
        }
        composeRule.onNodeWithText("Firewall Active").assertIsDisplayed()

        VpnGuardManager.setRuntimeStateForTesting(
            VpnGuardRuntimeState(connectionState = VpnGuardConnectionState.CONNECTED)
        )
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Firewall Paused").assertIsDisplayed()
        composeRule.onNodeWithText("Firewall Active").assertDoesNotExist()

        VpnGuardManager.setRuntimeStateForTesting(
            VpnGuardRuntimeState(connectionState = VpnGuardConnectionState.DISCONNECTED)
        )
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Firewall Active").assertIsDisplayed()
        composeRule.onNodeWithText("Firewall Paused").assertDoesNotExist()
    }
}