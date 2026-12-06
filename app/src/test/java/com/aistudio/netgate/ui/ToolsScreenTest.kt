package com.aistudio.netgate.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.aistudio.netgate.ui.theme.NetGateTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-xxhdpi")
class ToolsScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `tools tab renders all four cards with short descriptions and controls`() {
        composeRule.setContent {
            NetGateTheme {
                ToolsContent()
            }
        }

        composeRule.onNodeWithTag("tools_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("tools_tab_tools").assertIsDisplayed()
        composeRule.onNodeWithTag("tools_tab_discovery").assertIsDisplayed()

        composeRule.onNodeWithTag("traceroute_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Trace network hops with growing TTL").assertIsDisplayed()
        composeRule.onNodeWithTag("traceroute_family_Auto").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("traceroute_family_IPv4").performScrollTo().performClick()
        composeRule.onNodeWithTag("traceroute_action").performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithTag("ping_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Measure ICMP round-trip latency & loss").assertIsDisplayed()
        composeRule.onNodeWithTag("ping_family_IPv6").performScrollTo().performClick()
        composeRule.onNodeWithTag("ping_action").performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithTag("port_checker_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Test TCP reachability on a host & port").assertIsDisplayed()
        composeRule.onNodeWithTag("port_checker_host_input").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("port_checker_port_input").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("port_checker_action").performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithTag("connectivity_diagnostics_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Verify Gateway, DNS, Internet, VPN & IP").assertIsDisplayed()
        composeRule.onNodeWithTag("connectivity_diagnostics_run").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `discovery tab renders all four cards with descriptions and captive portal check button`() {
        composeRule.setContent {
            NetGateTheme {
                ToolsContent()
            }
        }

        composeRule.onNodeWithTag("tools_tab_discovery").performClick()

        composeRule.onNodeWithTag("lan_scanner_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Discover active hosts on your local network").assertIsDisplayed()
        composeRule.onNodeWithTag("lan_scanner_action").performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithTag("wake_on_lan_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Send magic packets to wake saved devices").assertIsDisplayed()
        composeRule.onNodeWithTag("wol_save").performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithTag("captive_portal_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Detect sign-in portals vs. offline links").assertIsDisplayed()
        composeRule.onNodeWithTag("captive_portal_check").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Check").assertIsDisplayed()

        composeRule.onNodeWithTag("bufferbloat_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Measure latency spike under active load").assertIsDisplayed()
        composeRule.onNodeWithTag("bufferbloat_action").performScrollTo().assertIsDisplayed()
    }
}
