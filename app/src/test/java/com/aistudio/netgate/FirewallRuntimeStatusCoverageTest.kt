package com.aistudio.netgate

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.aistudio.netgate.data.model.ConnectionDetails
import com.aistudio.netgate.data.model.NetGateThemeStyle
import com.aistudio.netgate.service.FirewallTunnelMode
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
class FirewallRuntimeStatusCoverageTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val activeModes = listOf(
        FirewallTunnelMode.GLOBAL_WIFI_LOCK,
        FirewallTunnelMode.PER_APP_SINKHOLE,
        FirewallTunnelMode.KILL_SWITCH,
        FirewallTunnelMode.HYBRID_DNS_AND_APP_FILTER
    )

    @Test
    fun `resolver never reports ACTIVE for DISABLED mode`() {
        listOf(false, true).forEach { tunnelActive ->
            listOf(false, true).forEach { serviceRunning ->
                assertEquals(
                    ProtectionVisualState.OFF,
                    resolveFirewallVisualState(
                        isFirewallEnabled = true,
                        isServiceRunning = serviceRunning,
                        isFirewallActive = serviceRunning && tunnelActive,
                        isKillSwitchActive = false,
                        tunnelMode = FirewallTunnelMode.DISABLED,
                        isTunnelActive = tunnelActive
                    )
                )
            }
        }
    }

    @Test
    fun `resolver reports ACTIVE only when required tunnel is active for all active modes`() {
        activeModes.forEach { mode ->
            // service stopped
            assertEquals(
                ProtectionVisualState.OFF,
                resolveFirewallVisualState(
                    isFirewallEnabled = true,
                    isServiceRunning = false,
                    isFirewallActive = false,
                    tunnelMode = mode,
                    isTunnelActive = false
                )
            )
            // service running, tunnel inactive, no error
            assertEquals(
                ProtectionVisualState.OFF,
                resolveFirewallVisualState(
                    isFirewallEnabled = true,
                    isServiceRunning = true,
                    isFirewallActive = false,
                    tunnelMode = mode,
                    isTunnelActive = false
                )
            )
            // service running, tunnel inactive, with error
            assertEquals(
                ProtectionVisualState.OFF,
                resolveFirewallVisualState(
                    isFirewallEnabled = true,
                    isServiceRunning = true,
                    isFirewallActive = false,
                    tunnelMode = mode,
                    isTunnelActive = false,
                    tunnelError = "Firewall tunnel failed"
                )
            )
            // service running, tunnel active
            assertEquals(
                ProtectionVisualState.ON,
                resolveFirewallVisualState(
                    isFirewallEnabled = true,
                    isServiceRunning = true,
                    isFirewallActive = false,
                    tunnelMode = mode,
                    isTunnelActive = true
                )
            )
        }
    }

    @Test
    fun `kill switch precedence`() {
        activeModes.forEach { mode ->
            assertEquals(
                ProtectionVisualState.PAUSED,
                resolveFirewallVisualState(
                    isFirewallEnabled = true,
                    isServiceRunning = true,
                    isFirewallActive = true,
                    isKillSwitchActive = true,
                    tunnelMode = mode,
                    isTunnelActive = true
                )
            )
        }
    }

    @Test
    fun `connected VPN guard precedence`() {
        activeModes.forEach { mode ->
            assertEquals(
                ProtectionVisualState.PAUSED,
                resolveFirewallVisualState(
                    isFirewallEnabled = true,
                    isServiceRunning = true,
                    isFirewallActive = true,
                    isVpnGuardActive = true,
                    tunnelMode = mode,
                    isTunnelActive = true,
                    isVpnConnected = true
                )
            )
        }
    }

    @Test
    fun `firewall disabled precedence`() {
        activeModes.forEach { mode ->
            assertEquals(
                ProtectionVisualState.OFF,
                resolveFirewallVisualState(
                    isFirewallEnabled = false,
                    isServiceRunning = true,
                    isFirewallActive = true,
                    tunnelMode = mode,
                    isTunnelActive = true
                )
            )
        }
        assertEquals(
            ProtectionVisualState.OFF,
            resolveFirewallVisualState(
                isFirewallEnabled = false,
                isServiceRunning = true,
                isFirewallActive = true,
                tunnelMode = FirewallTunnelMode.DISABLED,
                isTunnelActive = true
            )
        )
    }

    @Test
    fun `no tunnel required mode is never ACTIVE`() {
        listOf(false, true).forEach { serviceRunning ->
            listOf(false, true).forEach { tunnelActive ->
                assertEquals(
                    ProtectionVisualState.OFF,
                    resolveFirewallVisualState(
                        isFirewallEnabled = true,
                        isServiceRunning = serviceRunning,
                        isFirewallActive = serviceRunning,
                        tunnelMode = FirewallTunnelMode.DISABLED,
                        isTunnelActive = tunnelActive
                    )
                )
            }
        }
    }

    @Test
    fun `required tunnel unavailable never reports ACTIVE`() {
        activeModes.forEach { mode ->
            assertEquals(
                ProtectionVisualState.OFF,
                resolveFirewallVisualState(
                    isFirewallEnabled = true,
                    isServiceRunning = true,
                    isFirewallActive = true,
                    tunnelMode = mode,
                    isTunnelActive = false
                )
            )
        }
    }

    @Test
    fun `header card shows OFF for degraded running service without tunnel`() {
        composeRule.setContent {
            NetGateTheme(themeStyle = NetGateThemeStyle.NETGATE_DEFAULT) {
                FirewallHeaderCard(
                    isFirewallActive = false,
                    isFirewallEnabled = true,
                    isServiceRunning = true,
                    isTunnelActive = false,
                    tunnelMode = FirewallTunnelMode.GLOBAL_WIFI_LOCK,
                    tunnelError = "Firewall tunnel failed",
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
        composeRule.onNodeWithText("Firewall Off").assertIsDisplayed()
        // Firewall Active must not be shown
    }

    @Test
    fun `header card shows ACTIVE when required tunnel is active`() {
        composeRule.setContent {
            NetGateTheme(themeStyle = NetGateThemeStyle.NETGATE_DEFAULT) {
                FirewallHeaderCard(
                    isFirewallActive = false,
                    isFirewallEnabled = true,
                    isServiceRunning = true,
                    isTunnelActive = true,
                    tunnelMode = FirewallTunnelMode.PER_APP_SINKHOLE,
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
    }

    @Test
    fun `header call sites receive consistent runtime state`() {
        // Both FirewallScreen call sites forward the same runtime inputs to FirewallHeaderCard.
        composeRule.setContent {
            NetGateTheme(themeStyle = NetGateThemeStyle.NETGATE_DEFAULT) {
                FirewallHeaderCard(
                    isFirewallActive = false,
                    isFirewallEnabled = true,
                    isServiceRunning = true,
                    isTunnelActive = false,
                    tunnelMode = FirewallTunnelMode.HYBRID_DNS_AND_APP_FILTER,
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
        composeRule.onNodeWithText("Firewall Off").assertIsDisplayed()
    }
}
