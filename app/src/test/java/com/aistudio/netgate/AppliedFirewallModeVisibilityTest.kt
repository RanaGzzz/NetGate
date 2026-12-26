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
class AppliedFirewallModeVisibilityTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun renderHeader(
        isServiceRunning: Boolean = true,
        isTunnelActive: Boolean = false,
        tunnelMode: FirewallTunnelMode? = FirewallTunnelMode.DISABLED
    ) {
        composeRule.setContent {
            NetGateTheme(themeStyle = NetGateThemeStyle.NETGATE_DEFAULT) {
                FirewallHeaderCard(
                    isFirewallActive = isTunnelActive,
                    isFirewallEnabled = true,
                    isServiceRunning = isServiceRunning,
                    isTunnelActive = isTunnelActive,
                    tunnelMode = tunnelMode,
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
    fun `active per-app sinkhole shows applied mode`() {
        renderHeader(isTunnelActive = true, tunnelMode = FirewallTunnelMode.PER_APP_SINKHOLE)
        composeRule.onNodeWithText("Applied mode: Route-level per-app (sinkhole)").assertIsDisplayed()
    }

    @Test
    fun `active hybrid shows applied mode`() {
        renderHeader(isTunnelActive = true, tunnelMode = FirewallTunnelMode.HYBRID_DNS_AND_APP_FILTER)
        composeRule.onNodeWithText("Applied mode: Hybrid DNS + app filter").assertIsDisplayed()
    }

    @Test
    fun `inactive tunnel ignores stale non-disabled mode`() {
        renderHeader(isTunnelActive = false, tunnelMode = FirewallTunnelMode.HYBRID_DNS_AND_APP_FILTER)
        composeRule.onNodeWithText("Applied mode: Not established").assertIsDisplayed()
    }

    @Test
    fun `disabled mode shows disabled`() {
        renderHeader(isTunnelActive = true, tunnelMode = FirewallTunnelMode.DISABLED)
        composeRule.onNodeWithText("Applied mode: Disabled").assertIsDisplayed()
    }

    @Test
    fun `service running without tunnel shows not established`() {
        renderHeader(isServiceRunning = true, isTunnelActive = false, tunnelMode = null)
        composeRule.onNodeWithText("Applied mode: Not established").assertIsDisplayed()
    }
}
