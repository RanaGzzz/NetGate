package com.aistudio.netgate

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.aistudio.netgate.data.model.ConnectionDetails
import com.aistudio.netgate.data.model.DnsCheckState
import com.aistudio.netgate.data.model.DnsLeakCheckItem
import com.aistudio.netgate.data.model.DnsLeakCheckStatus
import com.aistudio.netgate.data.model.DnsLeakTestState
import com.aistudio.netgate.data.model.DnsLeakVerdict
import com.aistudio.netgate.data.model.DnsProbeState
import com.aistudio.netgate.data.model.DnsServerIdentity
import com.aistudio.netgate.data.model.DnsTransportMode
import com.aistudio.netgate.data.model.DpiBypassMode
import com.aistudio.netgate.data.model.FirewallPreferencesState
import com.aistudio.netgate.data.model.UpstreamDnsServer
import com.aistudio.netgate.service.VpnRuntimeState
import com.aistudio.netgate.ui.components.DnsBentoHeroCard
import com.aistudio.netgate.ui.components.DnsProtectionContent
import com.aistudio.netgate.ui.theme.NetGateTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class DnsBentoPageTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
    }

    @Test
    fun `dns bento page renders all cards, waveforms, comparison bars, buttons and triggers callbacks`() {
        var dnsCheckClicked = false
        var leakTestClicked = false
        var dohProbeClicked = false
        var dohSwitchToggled = false
        var cacheSwitchToggled = false
        var selectedUpstream: UpstreamDnsServer? = null

        val sampleDnsCheck = DnsCheckState(
            isChecking = false,
            connectedProvider = "Cloudflare DoH",
            transportLabel = "DoH (RFC 8484)",
            isEncrypted = true,
            resolvedExitDnsIp = "104.28.19.42",
            resolvedExitDnsFlag = "🇩🇪",
            resolvedExitDnsOrg = "Cloudflare, Inc.",
            resolvedExitDnsLocation = "Frankfurt, Germany",
            resolutionLatencyMs = 14,
            checkedAtMs = 1_700_000_000_000L,
            systemDnsServers = listOf(
                DnsServerIdentity(
                    address = "192.168.1.1",
                    providerName = "Router Gateway",
                    roleLabel = "Interface DNS",
                    isEncrypted = false
                )
            )
        )

        val sampleLeakTest = DnsLeakTestState(
            isRunning = false,
            verdict = DnsLeakVerdict.NO_LEAK,
            summary = "All queries securely encrypted through upstream DoH tunnel.",
            dohLatencyMs = 18,
            egressIp = "104.28.19.42",
            egressColo = "FRA",
            lastTestedAtMs = 1_700_000_000_000L,
            checks = listOf(
                DnsLeakCheckItem("DoH Encrypted Egress", "Queries routed through encrypted tunnel", DnsLeakCheckStatus.PASS),
                DnsLeakCheckItem("ISP Interception Shield", "No transparent DNS proxying detected", DnsLeakCheckStatus.PASS)
            )
        )

        composeRule.setContent {
            NetGateTheme {
                DnsProtectionContent(
                    connectionDetails = ConnectionDetails(isPrivateDnsActive = true),
                    preferences = FirewallPreferencesState(
                        selectedUpstreamDns = UpstreamDnsServer.CLOUDFLARE_STANDARD,
                        useDohUpstream = true,
                        dnsResponseCacheEnabled = true
                    ),
                    isFirewallActive = true,
                    vpnRuntimeState = VpnRuntimeState(isTunnelActive = true),
                    probeState = DnsProbeState(latencyMs = 16),
                    leakTestState = sampleLeakTest,
                    dnsCheckState = sampleDnsCheck,
                    onSelectUpstreamDns = { selectedUpstream = it },
                    onSaveCustomDns = { _, _ -> },
                    onToggleDohUpstream = { dohSwitchToggled = true },
                    onRunDnsCheck = { dnsCheckClicked = true },
                    onRunDnsLeakTest = { leakTestClicked = true },
                    onTestCloudflareDoh = { dohProbeClicked = true },
                    onSelectDpiMode = {},
                    onSelectDpiChunkSize = {},
                    onToggleDpiIdleKeepAlive = {},
                    onToggleBlockQuic = {},
                    onToggleAntiDnsPoison = {},
                    onToggleDnsCache = { cacheSwitchToggled = true },
                    onSelectDnsTransportMode = {},
                    onFlushDpiCache = {},
                    onRequestEnableFirewall = {},
                    onCopiedHostname = {}
                )
            }
        }

        // 1. Bento DNS Hero Card & Connected DNS Button
        composeRule.onNodeWithTag("active_dns_check_card").assertIsDisplayed()
        composeRule.onNodeWithText("Cloudflare DoH").assertIsDisplayed()
        composeRule.onNodeWithText("ENCRYPTED").assertIsDisplayed()
        composeRule.onNodeWithTag("live_verified_exit_resolver_box").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("🇩🇪 104.28.19.42").assertIsDisplayed()
        // The latency tile must show the real measured value, never a fallback or synthetic curve.
        composeRule.onNodeWithTag("dns_latency_value").assertTextEquals("14 ms")
        composeRule.onNodeWithTag("dns_latency_caption").assertTextEquals("Measured lookup RTT")
        composeRule.onNodeWithText("12 ms").assertDoesNotExist()
        composeRule.onNodeWithText("Real-time RTT response curve").assertDoesNotExist()

        composeRule.onNodeWithTag("check_active_dns_button").performScrollTo().performClick()
        assertTrue(dnsCheckClicked)

        // 2. Upstream Latency Comparison Bar Chart & DoH Probe Button
        composeRule.onNodeWithTag("vpn_upstream_dns_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Resolver Latency Comparison").assertIsDisplayed()
        composeRule.onNodeWithText("20ms Target Threshold").assertIsDisplayed()

        composeRule.onNodeWithTag("test_cloudflare_doh_button").performScrollTo().performClick()
        assertTrue(dohProbeClicked)

        composeRule.onNodeWithTag("toggle_upstream_providers").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("upstream_dns_google_dns").performScrollTo().performClick()
        assertEquals(UpstreamDnsServer.GOOGLE_DNS, selectedUpstream)

        // 3. DNS Leak & Encryption Audit Bento Card & Run Leak Test Button
        composeRule.onNodeWithTag("dns_leak_test_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("DNS Leak & Encryption Audit").assertIsDisplayed()
        composeRule.onNodeWithText("No DNS Leaks Detected").assertIsDisplayed()
        composeRule.onNodeWithText("Leak Protection Matrix").assertIsDisplayed()

        composeRule.onNodeWithTag("run_dns_leak_test_button").performScrollTo().performClick()
        assertTrue(leakTestClicked)

        // 4. DNS Domain Lookup Card
        composeRule.onNodeWithTag("dns_lookup_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("dns_lookup_input").assertIsDisplayed()

        // 5. DNS Response Cache Bento Card & Switch
        composeRule.onNodeWithTag("dns_cache_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("DNS Response Cache").assertIsDisplayed()
        composeRule.onNodeWithText("Hit-Rate Efficiency").assertIsDisplayed()
        composeRule.onNodeWithTag("dns_cache_switch").performScrollTo().performClick()
        assertTrue(cacheSwitchToggled)

        // 6. Private DNS DoT Bridge & Presets
        composeRule.onNodeWithTag("copy_and_open_dns_settings_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("toggle_private_dns_hostnames").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("dns_preset_cloudflare_fast").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `dns hero latency tile shows honest empty state when no probe value exists`() {
        composeRule.setContent {
            NetGateTheme {
                DnsBentoHeroCard(
                    dnsCheckState = DnsCheckState(),
                    preferences = FirewallPreferencesState(),
                    isFirewallActive = false,
                    onRunDnsCheck = {},
                    onToggleDohUpstream = {}
                )
            }
        }

        composeRule.onNodeWithTag("dns_latency_value").assertTextEquals("—")
        composeRule.onNodeWithTag("dns_latency_caption").assertTextEquals("No measurement yet")
        composeRule.onNodeWithText("12 ms").assertDoesNotExist()
        composeRule.onNodeWithText("14 ms").assertDoesNotExist()
        composeRule.onNodeWithText("Real-time RTT response curve").assertDoesNotExist()
    }
}
