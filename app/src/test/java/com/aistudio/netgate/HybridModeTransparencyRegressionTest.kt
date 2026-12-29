package com.aistudio.netgate

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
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
class HybridModeTransparencyRegressionTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun renderHeader(
        isServiceRunning: Boolean = true,
        isFirewallActive: Boolean = false,
        isTunnelActive: Boolean = false,
        tunnelMode: FirewallTunnelMode? = FirewallTunnelMode.DISABLED,
        tunnelPlanMode: FirewallTunnelMode? = tunnelMode,
        enforcementMode: FirewallTunnelMode? = tunnelMode,
        firewallTunnelMode: FirewallTunnelMode? = tunnelMode,
        mode: FirewallTunnelMode? = tunnelMode,
        tunnelActive: Boolean = isTunnelActive,
        isTunnelEstablished: Boolean = isTunnelActive,
        tunnelEstablished: Boolean = isTunnelActive
    ) {
        composeRule.setContent {
            NetGateTheme(themeStyle = NetGateThemeStyle.NETGATE_DEFAULT) {
                FirewallHeaderCard(
                    isFirewallActive = isFirewallActive,
                    connectionDetails = ConnectionDetails(),
                    totalAppsCount = 10,
                    wifiBlockedCount = 0,
                    dataBlockedCount = 0,
                    activeBlockedNowCount = 3,
                    isServiceRunning = isServiceRunning,
                    isTunnelActive = isTunnelActive,
                    tunnelMode = tunnelMode,
                    tunnelPlanMode = tunnelPlanMode,
                    enforcementMode = enforcementMode,
                    firewallTunnelMode = firewallTunnelMode,
                    mode = mode,
                    tunnelActive = tunnelActive,
                    isTunnelEstablished = isTunnelEstablished,
                    tunnelEstablished = tunnelEstablished,
                    onToggleFirewall = {},
                    onOpenConnectionInfo = {},
                    onOpenDnsProtection = {}
                )
            }
        }
    }

    private val hybridWarning = "Hybrid mode provides DNS and proxy filtering, but some app traffic may bypass app blocking. Raw-IP connections, QUIC, and apps using custom DNS-over-HTTPS may not be blocked."

    @Test
    fun `active hybrid displays warning`() {
        renderHeader(isFirewallActive = true, isTunnelActive = true, tunnelMode = FirewallTunnelMode.HYBRID_DNS_AND_APP_FILTER)
        composeRule.onNodeWithText(hybridWarning).assertIsDisplayed()
    }

    @Test
    fun `inactive stale hybrid does not display warning`() {
        renderHeader(isFirewallActive = false, isTunnelActive = false, tunnelMode = FirewallTunnelMode.HYBRID_DNS_AND_APP_FILTER)
        composeRule.onNodeWithText(hybridWarning).assertDoesNotExist()
    }

    @Test
    fun `active sinkhole does not display hybrid warning`() {
        renderHeader(isFirewallActive = true, isTunnelActive = true, tunnelMode = FirewallTunnelMode.PER_APP_SINKHOLE)
        composeRule.onNodeWithText(hybridWarning).assertDoesNotExist()
    }

    @Test
    fun `active global wifi lock does not display hybrid warning`() {
        renderHeader(isFirewallActive = true, isTunnelActive = true, tunnelMode = FirewallTunnelMode.GLOBAL_WIFI_LOCK)
        composeRule.onNodeWithText(hybridWarning).assertDoesNotExist()
    }

    @Test
    fun `active kill switch does not display hybrid warning`() {
        renderHeader(isFirewallActive = true, isTunnelActive = true, tunnelMode = FirewallTunnelMode.KILL_SWITCH)
        composeRule.onNodeWithText(hybridWarning).assertDoesNotExist()
    }

    @Test
    fun `active disabled does not display hybrid warning`() {
        renderHeader(isFirewallActive = true, isTunnelActive = true, tunnelMode = FirewallTunnelMode.DISABLED)
        composeRule.onNodeWithText(hybridWarning).assertDoesNotExist()
    }

    @Test
    fun `service running without tunnel does not display hybrid warning`() {
        renderHeader(isServiceRunning = true, isFirewallActive = false, isTunnelActive = false, tunnelMode = null)
        composeRule.onNodeWithText(hybridWarning).assertDoesNotExist()
    }

    @Test
    fun `active null mode shows unavailable applied mode`() {
        renderHeader(isFirewallActive = true, isTunnelActive = true, tunnelMode = null)
        composeRule.onNodeWithText("Applied mode: Unavailable").assertIsDisplayed()
        composeRule.onNodeWithText(hybridWarning).assertDoesNotExist()
    }

    @Test
    fun `applied mode uses runtime tunnel state not fallback values`() {
        renderHeader(
            isFirewallActive = true,
            isTunnelActive = true,
            tunnelMode = FirewallTunnelMode.HYBRID_DNS_AND_APP_FILTER,
            tunnelPlanMode = FirewallTunnelMode.PER_APP_SINKHOLE,
            enforcementMode = FirewallTunnelMode.GLOBAL_WIFI_LOCK,
            firewallTunnelMode = FirewallTunnelMode.KILL_SWITCH,
            mode = FirewallTunnelMode.DISABLED
        )
        composeRule.onNodeWithText("Applied mode: Hybrid DNS + app filter").assertIsDisplayed()
    }

    @Test
    fun `stale active flag does not make inactive hybrid established`() {
        renderHeader(
            isFirewallActive = false,
            isTunnelActive = false,
            tunnelActive = true,
            tunnelMode = FirewallTunnelMode.HYBRID_DNS_AND_APP_FILTER
        )
        composeRule.onNodeWithText("Applied mode: Not established").assertIsDisplayed()
        composeRule.onNodeWithText(hybridWarning).assertDoesNotExist()
    }

    @Test
    fun `active sinkhole shows applied mode`() {
        renderHeader(isFirewallActive = true, isTunnelActive = true, tunnelMode = FirewallTunnelMode.PER_APP_SINKHOLE)
        composeRule.onNodeWithText("Applied mode: Route-level per-app (sinkhole)").assertIsDisplayed()
    }

    @Test
    fun `active hybrid shows applied mode`() {
        renderHeader(isFirewallActive = true, isTunnelActive = true, tunnelMode = FirewallTunnelMode.HYBRID_DNS_AND_APP_FILTER)
        composeRule.onNodeWithText("Applied mode: Hybrid DNS + app filter").assertIsDisplayed()
    }

    @Test
    fun `active global wifi lock shows applied mode`() {
        renderHeader(isFirewallActive = true, isTunnelActive = true, tunnelMode = FirewallTunnelMode.GLOBAL_WIFI_LOCK)
        composeRule.onNodeWithText("Applied mode: Global Wi-Fi lock").assertIsDisplayed()
    }

    @Test
    fun `active kill switch shows applied mode`() {
        renderHeader(isFirewallActive = true, isTunnelActive = true, tunnelMode = FirewallTunnelMode.KILL_SWITCH)
        composeRule.onNodeWithText("Applied mode: Kill switch").assertIsDisplayed()
    }

    @Test
    fun `active disabled shows applied mode`() {
        renderHeader(isFirewallActive = true, isTunnelActive = true, tunnelMode = FirewallTunnelMode.DISABLED)
        composeRule.onNodeWithText("Applied mode: Disabled").assertIsDisplayed()
    }

    @Test
    fun `inactive stale hybrid shows not established`() {
        renderHeader(isFirewallActive = false, isTunnelActive = false, tunnelMode = FirewallTunnelMode.HYBRID_DNS_AND_APP_FILTER)
        composeRule.onNodeWithText("Applied mode: Not established").assertIsDisplayed()
    }
}
