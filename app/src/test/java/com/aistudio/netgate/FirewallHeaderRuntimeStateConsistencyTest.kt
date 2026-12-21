package com.aistudio.netgate

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onNodeWithTag
import com.aistudio.netgate.data.model.ConnectionDetails
import com.aistudio.netgate.data.model.NetGateThemeStyle
import com.aistudio.netgate.service.FirewallTunnelMode
import com.aistudio.netgate.ui.components.FirewallHeaderCard
import com.aistudio.netgate.ui.theme.NetGateTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h915dp")
class FirewallHeaderRuntimeStateConsistencyTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun renderHeader(
        isFirewallActive: Boolean = false,
        isFirewallEnabled: Boolean = true,
        isServiceRunning: Boolean = true,
        isTunnelActive: Boolean = false,
        tunnelMode: FirewallTunnelMode = FirewallTunnelMode.GLOBAL_WIFI_LOCK,
        isKillSwitchActive: Boolean = false,
        isVpnGuardActive: Boolean = false,
        tunnelError: String? = null
    ) {
        composeRule.setContent {
            NetGateTheme(themeStyle = NetGateThemeStyle.NETGATE_DEFAULT) {
                FirewallHeaderCard(
                    isFirewallActive = isFirewallActive,
                    isFirewallEnabled = isFirewallEnabled,
                    isServiceRunning = isServiceRunning,
                    isTunnelActive = isTunnelActive,
                    tunnelMode = tunnelMode,
                    isKillSwitchActive = isKillSwitchActive,
                    isVpnGuardActive = isVpnGuardActive,
                    tunnelError = tunnelError,
                    connectionDetails = ConnectionDetails(),
                    totalAppsCount = 10,
                    wifiBlockedCount = 0,
                    dataBlockedCount = 0,
                    activeBlockedNowCount = 3,
                    onToggleFirewall = {},
                    onOpenConnectionInfo = {},
                    onOpenDnsProtection = {}
                )
            }
        }
    }

    @Test
    fun `enabled service running required tunnel inactive shows off`() {
        renderHeader(isFirewallActive = true, isTunnelActive = false)
        composeRule.onNodeWithText("Firewall Off").assertIsDisplayed()
        composeRule.onNodeWithText("Firewall Active").assertIsNotDisplayed()
    }

    @Test
    fun `tunnel error remains visible and state stays off`() {
        renderHeader(isFirewallActive = true, isTunnelActive = false, tunnelError = "Firewall tunnel failed")
        composeRule.onNodeWithText("Firewall Off").assertIsDisplayed()
        composeRule.onNodeWithTag("header_tunnel_error").assertIsDisplayed()
        composeRule.onNodeWithText("Firewall Active").assertIsNotDisplayed()
    }

    @Test
    fun `required tunnel active shows active`() {
        renderHeader(isFirewallActive = false, isTunnelActive = true)
        composeRule.onNodeWithText("Firewall Active").assertIsDisplayed()
    }

    @Test
    fun `disabled tunnel mode shows off`() {
        renderHeader(
            isFirewallActive = true,
            isTunnelActive = true,
            tunnelMode = FirewallTunnelMode.DISABLED
        )
        composeRule.onNodeWithText("Firewall Off").assertIsDisplayed()
        composeRule.onNodeWithText("Firewall Active").assertIsNotDisplayed()
    }

    @Test
    fun `kill switch precedence shows kill switch`() {
        renderHeader(
            isFirewallActive = true,
            isTunnelActive = true,
            isKillSwitchActive = true
        )
        composeRule.onNodeWithText("Kill Switch Active").assertIsDisplayed()
        composeRule.onNodeWithText("Firewall Active").assertIsNotDisplayed()
    }

    @Test
    fun `connected vpn guard precedence shows paused`() {
        renderHeader(
            isFirewallActive = true,
            isTunnelActive = true,
            isVpnGuardActive = true
        )
        composeRule.onNodeWithText("Firewall Paused").assertIsDisplayed()
        composeRule.onNodeWithText("Firewall Active").assertIsNotDisplayed()
    }

    @Test
    fun `legacy active flag cannot override inactive tunnel presentation`() {
        renderHeader(isFirewallActive = true, isTunnelActive = false)
        composeRule.onNodeWithText("Firewall Active").assertIsNotDisplayed()
    }
}
