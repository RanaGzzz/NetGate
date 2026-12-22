package com.aistudio.netgate

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.aistudio.netgate.data.model.ConnectionDetails
import com.aistudio.netgate.data.model.DnsCheckState
import com.aistudio.netgate.data.model.DnsLeakTestState
import com.aistudio.netgate.data.model.DnsProbeState
import com.aistudio.netgate.data.model.DnsResolverPingAllState
import com.aistudio.netgate.data.model.DnsResolverPingResult
import com.aistudio.netgate.data.model.DnsResolverPingStatus
import com.aistudio.netgate.data.model.FirewallPreferencesState
import com.aistudio.netgate.data.model.UpstreamDnsServer
import com.aistudio.netgate.service.VpnRuntimeState
import com.aistudio.netgate.ui.components.DnsProtectionContent
import com.aistudio.netgate.ui.theme.NetGateTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class DnsProtectionPingAllSheetTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `portrait dns sheet forwards ping all and shows provider progress and results`() {
        var pingAllClicks = 0
        var singleProbeClicks = 0
        var selectedUpstream: UpstreamDnsServer? = null
        val initialSelection = UpstreamDnsServer.CLOUDFLARE_STANDARD
        val runningState = DnsResolverPingAllState(
            isRunning = true,
            results = mapOf(
                UpstreamDnsServer.CLOUDFLARE_STANDARD to
                    DnsResolverPingResult(
                        UpstreamDnsServer.CLOUDFLARE_STANDARD,
                        DnsResolverPingStatus.TESTING
                    ),
                UpstreamDnsServer.GOOGLE_DNS to
                    DnsResolverPingResult(
                        UpstreamDnsServer.GOOGLE_DNS,
                        DnsResolverPingStatus.SUCCESS,
                        medianLatencyMs = 12
                    )
            )
        )
        var benchmarkState by mutableStateOf(DnsResolverPingAllState())

        composeRule.setContent {
            NetGateTheme {
                DnsProtectionContent(
                    connectionDetails = ConnectionDetails(),
                    preferences = FirewallPreferencesState(selectedUpstreamDns = initialSelection),
                    isFirewallActive = false,
                    vpnRuntimeState = VpnRuntimeState(),
                    probeState = DnsProbeState(),
                    leakTestState = DnsLeakTestState(),
                    dnsCheckState = DnsCheckState(),
                    onSelectUpstreamDns = { selectedUpstream = it },
                    onSaveCustomDns = { _, _ -> },
                    onToggleDohUpstream = {},
                    onRunDnsCheck = {},
                    onRunDnsLeakTest = {},
                    onTestCloudflareDoh = { singleProbeClicks++ },
                    dnsPingAllState = benchmarkState,
                    onPingAllDnsResolvers = {
                        pingAllClicks++
                        benchmarkState = runningState
                    },
                    onSelectDpiMode = {},
                    onSelectDpiChunkSize = {},
                    onToggleDpiIdleKeepAlive = {},
                    onToggleBlockQuic = {},
                    onToggleAntiDnsPoison = {},
                    onSelectDnsTransportMode = {},
                    onFlushDpiCache = {},
                    onRequestEnableFirewall = {},
                    onCopiedHostname = {}
                )
            }
        }

        // The existing single-provider probe still works in the portrait layout.
        composeRule.onNodeWithTag("test_cloudflare_doh_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(1, singleProbeClicks)

        // Tapping Ping All reaches the callback and the running state is rendered in this layout.
        composeRule.onNodeWithTag("ping_all_dns_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(1, pingAllClicks)

        composeRule.onNodeWithTag("ping_all_dns_button")
            .assertIsDisplayed()
            .assertTextContains("Testing Cloudflare 1.1.1.1… (1/5)")
        composeRule.onNodeWithTag("resolver_latency_value_cloudflare_standard", useUnmergedTree = true)
            .assertTextEquals("Testing…")
        composeRule.onNodeWithTag("resolver_latency_value_google_dns", useUnmergedTree = true)
            .assertTextEquals("12ms")
        assertEquals(null, selectedUpstream)
        assertEquals(UpstreamDnsServer.CLOUDFLARE_STANDARD, initialSelection)
    }
}
