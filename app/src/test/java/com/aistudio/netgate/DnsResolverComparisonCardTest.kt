package com.aistudio.netgate

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.aistudio.netgate.data.model.DnsProbeState
import com.aistudio.netgate.data.model.DnsResolverPingAllState
import com.aistudio.netgate.data.model.DnsResolverPingResult
import com.aistudio.netgate.data.model.DnsResolverPingStatus
import com.aistudio.netgate.data.model.FirewallPreferencesState
import com.aistudio.netgate.data.model.UpstreamDnsServer
import com.aistudio.netgate.ui.components.DnsResolverComparisonCard
import com.aistudio.netgate.ui.components.resolverRowDisplay
import com.aistudio.netgate.ui.components.verifiedResolverLatencyMs
import com.aistudio.netgate.ui.theme.NetGateTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class DnsResolverComparisonCardTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `latency is attributed only to the verified tested provider`() {
        val measured = DnsProbeState(isTesting = false, latencyMs = 42)

        assertEquals(
            42L,
            verifiedResolverLatencyMs(measured, UpstreamDnsServer.CLOUDFLARE_STANDARD, UpstreamDnsServer.CLOUDFLARE_STANDARD)
        )
        // The measurement must not appear against any other provider.
        assertNull(verifiedResolverLatencyMs(measured, UpstreamDnsServer.CLOUDFLARE_STANDARD, UpstreamDnsServer.GOOGLE_DNS))
        // Unknown provider identity means the measurement cannot be attributed.
        assertNull(verifiedResolverLatencyMs(measured, null, UpstreamDnsServer.CLOUDFLARE_STANDARD))
        // A probe in flight is not a completed measurement.
        assertNull(
            verifiedResolverLatencyMs(
                DnsProbeState(isTesting = true, latencyMs = 42),
                UpstreamDnsServer.CLOUDFLARE_STANDARD,
                UpstreamDnsServer.CLOUDFLARE_STANDARD
            )
        )
    }

    @Test
    fun `card shows not tested for every provider when no measurement exists`() {
        composeRule.setContent {
            NetGateTheme {
                DnsResolverComparisonCard(
                    preferences = FirewallPreferencesState(
                        selectedUpstreamDns = UpstreamDnsServer.CLOUDFLARE_STANDARD
                    ),
                    probeState = DnsProbeState(),
                    onSelectUpstreamDns = {},
                    onSaveCustomDns = { _, _ -> },
                    onTestCloudflareDoh = {}
                )
            }
        }

        listOf("cloudflare_standard", "quad9_security", "adguard_dns", "google_dns").forEach { server ->
            composeRule.onNodeWithTag("resolver_latency_value_$server", useUnmergedTree = true)
                .assertTextEquals("Not tested")
        }
        listOf("14ms", "19ms", "23ms", "28ms").forEach { fake ->
            composeRule.onNodeWithText(fake).assertDoesNotExist()
        }
        composeRule.onNodeWithTag("test_cloudflare_doh_button")
            .assertTextContains("Ping Cloudflare 1.1.1.1 DoH")
    }

    @Test
    fun `probe result appears only for the provider that was tested`() {
        val probeState = mutableStateOf(DnsProbeState())
        composeRule.setContent {
            NetGateTheme {
                DnsResolverComparisonCard(
                    preferences = FirewallPreferencesState(
                        selectedUpstreamDns = UpstreamDnsServer.CLOUDFLARE_STANDARD
                    ),
                    probeState = probeState.value,
                    onSelectUpstreamDns = {},
                    onSaveCustomDns = { _, _ -> },
                    onTestCloudflareDoh = {
                        probeState.value = DnsProbeState(isTesting = false, latencyMs = 42)
                    }
                )
            }
        }

        composeRule.onNodeWithTag("test_cloudflare_doh_button").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("resolver_latency_value_cloudflare_standard", useUnmergedTree = true)
            .assertTextEquals("42ms")
        listOf("quad9_security", "adguard_dns", "google_dns").forEach { server ->
            composeRule.onNodeWithTag("resolver_latency_value_$server", useUnmergedTree = true)
                .assertTextEquals("Not tested")
        }
        composeRule.onNodeWithTag("test_cloudflare_doh_button")
            .assertTextContains("Probe Cloudflare 1.1.1.1 DoH (42 ms) — Retest")
    }

    @Test
    fun `changing provider does not reattribute the previous measurement`() {
        val probeState = mutableStateOf(DnsProbeState())
        val selection = mutableStateOf(UpstreamDnsServer.CLOUDFLARE_STANDARD)
        composeRule.setContent {
            NetGateTheme {
                DnsResolverComparisonCard(
                    preferences = FirewallPreferencesState(selectedUpstreamDns = selection.value),
                    probeState = probeState.value,
                    onSelectUpstreamDns = { selection.value = it },
                    onSaveCustomDns = { _, _ -> },
                    onTestCloudflareDoh = {
                        probeState.value = DnsProbeState(isTesting = false, latencyMs = 42)
                    }
                )
            }
        }

        composeRule.onNodeWithTag("test_cloudflare_doh_button").performClick()
        composeRule.waitForIdle()
        selection.value = UpstreamDnsServer.GOOGLE_DNS
        composeRule.waitForIdle()

        // The measured latency stays with Cloudflare only.
        composeRule.onNodeWithTag("resolver_latency_value_cloudflare_standard", useUnmergedTree = true)
            .assertTextEquals("42ms")
        composeRule.onNodeWithTag("resolver_latency_value_google_dns", useUnmergedTree = true)
            .assertTextEquals("Not tested")
        // The selected provider (Google) has no verified measurement, so the button shows no ms.
        composeRule.onNodeWithTag("test_cloudflare_doh_button")
            .assertTextContains("Ping Google Public DNS (8.8.8.8) DoH")
    }

    @Test
    fun `unattributed latency in probe state is not displayed`() {
        composeRule.setContent {
            NetGateTheme {
                DnsResolverComparisonCard(
                    preferences = FirewallPreferencesState(
                        selectedUpstreamDns = UpstreamDnsServer.CLOUDFLARE_STANDARD
                    ),
                    // A latency exists, but this card never saw the probe start, so the tested
                    // provider is unknown and the value must not be shown.
                    probeState = DnsProbeState(isTesting = false, latencyMs = 16),
                    onSelectUpstreamDns = {},
                    onSaveCustomDns = { _, _ -> },
                    onTestCloudflareDoh = {}
                )
            }
        }

        composeRule.onNodeWithTag("resolver_latency_value_cloudflare_standard", useUnmergedTree = true)
            .assertTextEquals("Not tested")
        composeRule.onNodeWithText("16ms").assertDoesNotExist()
        composeRule.onNodeWithTag("test_cloudflare_doh_button")
            .assertTextContains("Ping Cloudflare 1.1.1.1 DoH")
    }

    @Test
    fun `row display never invents latency for testing timeout failed or missing results`() {
        val server = UpstreamDnsServer.CLOUDFLARE_STANDARD
        val testing = resolverRowDisplay(null, DnsResolverPingResult(server, DnsResolverPingStatus.TESTING))
        assertNull(testing.latencyMs)
        assertEquals("Testing…", testing.statusText)

        val timeout = resolverRowDisplay(null, DnsResolverPingResult(server, DnsResolverPingStatus.TIMEOUT))
        assertNull(timeout.latencyMs)
        assertEquals("Timeout", timeout.statusText)

        val failed = resolverRowDisplay(null, DnsResolverPingResult(server, DnsResolverPingStatus.FAILED))
        assertNull(failed.latencyMs)
        assertEquals("Failed", failed.statusText)

        // A success status without a measured value must not display a number.
        val malformed = resolverRowDisplay(null, DnsResolverPingResult(server, DnsResolverPingStatus.SUCCESS))
        assertNull(malformed.latencyMs)
        assertEquals("Not tested", malformed.statusText)

        val missing = resolverRowDisplay(null, null)
        assertNull(missing.latencyMs)
        assertEquals("Not tested", missing.statusText)

        val success = resolverRowDisplay(null, DnsResolverPingResult(server, DnsResolverPingStatus.SUCCESS, medianLatencyMs = 17))
        assertEquals(17, success.latencyMs)
        assertEquals("17ms", success.statusText)

        // The untouched single-provider probe still works when no ping-all result exists.
        val single = resolverRowDisplay(21, DnsResolverPingResult(server, DnsResolverPingStatus.NOT_TESTED))
        assertEquals(21, single.latencyMs)
        assertEquals("21ms", single.statusText)
    }

    @Test
    fun `ping all shows progress individual statuses and hides fastest while running`() {
        var pingAllClicks = 0
        var selected: UpstreamDnsServer? = null
        val runningState = DnsResolverPingAllState(
            isRunning = true,
            results = mapOf(
                UpstreamDnsServer.CLOUDFLARE_STANDARD to
                    DnsResolverPingResult(UpstreamDnsServer.CLOUDFLARE_STANDARD, DnsResolverPingStatus.TESTING),
                UpstreamDnsServer.QUAD9_SECURITY to
                    DnsResolverPingResult(UpstreamDnsServer.QUAD9_SECURITY, DnsResolverPingStatus.TIMEOUT),
                UpstreamDnsServer.ADGUARD_DNS to
                    DnsResolverPingResult(UpstreamDnsServer.ADGUARD_DNS, DnsResolverPingStatus.FAILED),
                UpstreamDnsServer.GOOGLE_DNS to
                    DnsResolverPingResult(UpstreamDnsServer.GOOGLE_DNS, DnsResolverPingStatus.SUCCESS, medianLatencyMs = 18),
                UpstreamDnsServer.OPENDNS to
                    DnsResolverPingResult(UpstreamDnsServer.OPENDNS, DnsResolverPingStatus.SUCCESS, medianLatencyMs = 24)
            ),
            // Even if set, the fastest badge must not show during a running session.
            fastestServer = UpstreamDnsServer.GOOGLE_DNS
        )
        composeRule.setContent {
            NetGateTheme {
                DnsResolverComparisonCard(
                    preferences = FirewallPreferencesState(
                        selectedUpstreamDns = UpstreamDnsServer.CLOUDFLARE_STANDARD
                    ),
                    probeState = DnsProbeState(),
                    onSelectUpstreamDns = { selected = it },
                    onSaveCustomDns = { _, _ -> },
                    onTestCloudflareDoh = {},
                    benchmarkState = runningState,
                    onPingAllDnsResolvers = { pingAllClicks++ }
                )
            }
        }

        composeRule.onNodeWithTag("resolver_latency_value_cloudflare_standard", useUnmergedTree = true)
            .assertTextEquals("Testing…")
        composeRule.onNodeWithTag("resolver_latency_value_quad9_security", useUnmergedTree = true)
            .assertTextEquals("Timeout")
        composeRule.onNodeWithTag("resolver_latency_value_adguard_dns", useUnmergedTree = true)
            .assertTextEquals("Failed")
        composeRule.onNodeWithTag("resolver_latency_value_google_dns", useUnmergedTree = true)
            .assertTextEquals("18ms")
        composeRule.onNodeWithTag("resolver_latency_value_opendns", useUnmergedTree = true)
            .assertTextEquals("24ms")
        composeRule.onNodeWithTag("resolver_fastest_google_dns", useUnmergedTree = true)
            .assertDoesNotExist()
        composeRule.onNodeWithTag("ping_all_dns_button")
            .assertTextContains("Testing Cloudflare 1.1.1.1… (4/5)")
            .assertIsNotEnabled()
        composeRule.onNodeWithTag("test_cloudflare_doh_button").assertIsNotEnabled()
        // A disabled running button cannot trigger a second session.
        assertEquals(0, pingAllClicks)
        assertNull(selected)
    }

    @Test
    fun `fastest provider indicator appears only after a finished successful comparison`() {
        var pingAllClicks = 0
        val finishedState = DnsResolverPingAllState(
            isRunning = false,
            results = mapOf(
                UpstreamDnsServer.CLOUDFLARE_STANDARD to
                    DnsResolverPingResult(UpstreamDnsServer.CLOUDFLARE_STANDARD, DnsResolverPingStatus.SUCCESS, medianLatencyMs = 20),
                UpstreamDnsServer.GOOGLE_DNS to
                    DnsResolverPingResult(UpstreamDnsServer.GOOGLE_DNS, DnsResolverPingStatus.SUCCESS, medianLatencyMs = 12),
                UpstreamDnsServer.QUAD9_SECURITY to
                    DnsResolverPingResult(UpstreamDnsServer.QUAD9_SECURITY, DnsResolverPingStatus.TIMEOUT),
                UpstreamDnsServer.ADGUARD_DNS to
                    DnsResolverPingResult(UpstreamDnsServer.ADGUARD_DNS, DnsResolverPingStatus.FAILED)
            ),
            fastestServer = UpstreamDnsServer.GOOGLE_DNS
        )
        val selection = mutableStateOf(UpstreamDnsServer.CLOUDFLARE_STANDARD)
        composeRule.setContent {
            NetGateTheme {
                DnsResolverComparisonCard(
                    preferences = FirewallPreferencesState(selectedUpstreamDns = selection.value),
                    probeState = DnsProbeState(),
                    onSelectUpstreamDns = { selection.value = it },
                    onSaveCustomDns = { _, _ -> },
                    onTestCloudflareDoh = {},
                    benchmarkState = finishedState,
                    onPingAllDnsResolvers = { pingAllClicks++ }
                )
            }
        }

        composeRule.onNodeWithTag("resolver_fastest_google_dns", useUnmergedTree = true)
            .assertTextEquals("Fastest")
        listOf("cloudflare_standard", "quad9_security", "adguard_dns", "opendns").forEach { server ->
            composeRule.onNodeWithTag("resolver_fastest_$server", useUnmergedTree = true)
                .assertDoesNotExist()
        }
        composeRule.onNodeWithTag("resolver_latency_value_quad9_security", useUnmergedTree = true)
            .assertTextEquals("Timeout")
        composeRule.onNodeWithTag("resolver_latency_value_adguard_dns", useUnmergedTree = true)
            .assertTextEquals("Failed")
        composeRule.onNodeWithTag("resolver_latency_value_opendns", useUnmergedTree = true)
            .assertTextEquals("Not tested")
        listOf("0ms", "1ms", "2ms").forEach { fake ->
            composeRule.onNodeWithText(fake).assertDoesNotExist()
        }

        composeRule.onNodeWithTag("ping_all_dns_button")
            .assertTextContains("Ping All DNS Resolvers — Retest")
            .assertIsEnabled()
            .performClick()
        composeRule.waitForIdle()
        assertEquals(1, pingAllClicks)
        // Tapping Ping All must never select a provider automatically.
        assertEquals(UpstreamDnsServer.CLOUDFLARE_STANDARD, selection.value)
    }

    @Test
    fun `any supported provider can be selected after benchmarking without automatic switching`() {
        val selection = mutableStateOf(UpstreamDnsServer.CLOUDFLARE_STANDARD)
        val finishedState = DnsResolverPingAllState(
            isRunning = false,
            results = mapOf(
                UpstreamDnsServer.CLOUDFLARE_STANDARD to
                    DnsResolverPingResult(UpstreamDnsServer.CLOUDFLARE_STANDARD, DnsResolverPingStatus.SUCCESS, medianLatencyMs = 20),
                UpstreamDnsServer.GOOGLE_DNS to
                    DnsResolverPingResult(UpstreamDnsServer.GOOGLE_DNS, DnsResolverPingStatus.SUCCESS, medianLatencyMs = 12)
            ),
            fastestServer = UpstreamDnsServer.GOOGLE_DNS
        )
        composeRule.setContent {
            NetGateTheme {
                DnsResolverComparisonCard(
                    preferences = FirewallPreferencesState(selectedUpstreamDns = selection.value),
                    probeState = DnsProbeState(),
                    onSelectUpstreamDns = { selection.value = it },
                    onSaveCustomDns = { _, _ -> },
                    onTestCloudflareDoh = {},
                    benchmarkState = finishedState,
                    onPingAllDnsResolvers = {}
                )
            }
        }

        // Finishing a comparison never switches the active provider on its own.
        assertEquals(UpstreamDnsServer.CLOUDFLARE_STANDARD, selection.value)

        composeRule.onNodeWithTag("resolver_row_google_dns").performClick()
        composeRule.waitForIdle()
        assertEquals(UpstreamDnsServer.GOOGLE_DNS, selection.value)

        composeRule.onNodeWithTag("resolver_row_opendns").performClick()
        composeRule.waitForIdle()
        assertEquals(UpstreamDnsServer.OPENDNS, selection.value)

        // The benchmark result itself is unchanged by provider selection.
        composeRule.onNodeWithTag("resolver_fastest_google_dns", useUnmergedTree = true)
            .assertTextEquals("Fastest")
    }
}
