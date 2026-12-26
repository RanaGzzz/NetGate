package com.aistudio.netgate

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.aistudio.netgate.data.model.FirewallPreferencesState
import com.aistudio.netgate.data.model.NetGateThemeStyle
import com.aistudio.netgate.service.FirewallTunnelMode
import com.aistudio.netgate.ui.components.BlockingPriorityFlowCard
import com.aistudio.netgate.ui.components.FirewallSettingsSheet
import com.aistudio.netgate.ui.theme.NetGateTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h915dp")
class FirewallPriorityTransparencyRegressionTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun renderCard(blocksFirst: Boolean) {
        composeRule.setContent {
            NetGateTheme(themeStyle = NetGateThemeStyle.NETGATE_DEFAULT) {
                BlockingPriorityFlowCard(
                    blocksFirst = blocksFirst,
                    onToggleBlocksFirst = {}
                )
            }
        }
    }

    @Test
    fun `blocks first tradeoff is displayed`() {
        renderCard(blocksFirst = true)
        composeRule.onNodeWithText("Blocks First prioritizes route-level per-app blocking. DNS and website filtering may be reduced or unavailable.").assertIsDisplayed()
    }

    @Test
    fun `filters first tradeoff is displayed`() {
        renderCard(blocksFirst = false)
        composeRule.onNodeWithText("Filters First prioritizes DNS and proxy filtering. App blocking may be weaker, and raw-IP, QUIC, or custom DoH traffic may bypass it.").assertIsDisplayed()
    }

    @Test
    fun `configured versus applied note is displayed`() {
        renderCard(blocksFirst = true)
        composeRule.onNodeWithText("This is the configured priority. The applied tunnel mode is shown separately and may differ.").assertIsDisplayed()
    }

    @Test
    fun `hybrid limitation explanation is displayed`() {
        renderCard(blocksFirst = false)
        composeRule.onNodeWithText("Hybrid mode provides DNS and proxy filtering, but some app traffic may bypass app blocking. Raw-IP connections, QUIC, and apps using custom DNS-over-HTTPS may not be blocked.").assertIsDisplayed()
    }

    private fun renderSettingsSheet(
        firewallPriority: Boolean,
        isTunnelActive: Boolean,
        tunnelMode: FirewallTunnelMode?
    ) {
        composeRule.setContent {
            NetGateTheme(themeStyle = NetGateThemeStyle.NETGATE_DEFAULT) {
                FirewallSettingsSheet(
                    preferences = FirewallPreferencesState(firewallPriority = firewallPriority),
                    onThemeModeChange = {},
                    onToggleDynamicColor = {},
                    onBlurStyleChange = {},
                    onToggleBlurAnimation = {},
                    onToggleShowSystemApps = {},
                    onToggleShowOfflineApps = {},
                    onToggleStatusBarSpeed = {},
                    onToggleDeepMonitor = {},
                    onClearAllRules = {},
                    onDismiss = {},
                    isTunnelActive = isTunnelActive,
                    tunnelMode = tunnelMode
                )
            }
        }
        composeRule.onNodeWithTag("settings_tab_engine").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_blocking_priority_visual_card").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `settings explanation is present`() {
        renderSettingsSheet(firewallPriority = true, isTunnelActive = false, tunnelMode = null)
        composeRule.onNodeWithText("Hybrid mode provides DNS and proxy filtering, but some app traffic may bypass app blocking. Raw-IP connections, QUIC, and apps using custom DNS-over-HTTPS may not be blocked.").assertIsDisplayed()
    }

    @Test
    fun `configured filters first does not imply active hybrid`() {
        renderSettingsSheet(firewallPriority = false, isTunnelActive = false, tunnelMode = null)
        composeRule.onNodeWithText("Applied mode: Hybrid DNS + app filter").assertDoesNotExist()
    }

    @Test
    fun `configured blocks first does not imply applied sinkhole`() {
        renderSettingsSheet(firewallPriority = true, isTunnelActive = false, tunnelMode = null)
        composeRule.onNodeWithText("Applied mode: Route-level per-app (sinkhole)").assertDoesNotExist()
    }

    @Test
    fun `active runtime hybrid is identified separately in settings`() {
        renderSettingsSheet(firewallPriority = true, isTunnelActive = true, tunnelMode = FirewallTunnelMode.HYBRID_DNS_AND_APP_FILTER)
        composeRule.onNodeWithText("Applied mode: Hybrid DNS + app filter").assertIsDisplayed()
    }
}
