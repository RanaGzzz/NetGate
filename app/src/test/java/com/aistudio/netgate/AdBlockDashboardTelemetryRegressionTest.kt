package com.aistudio.netgate

import android.app.Application
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ApplicationProvider
import com.aistudio.netgate.data.local.AdvancedPreferences
import com.aistudio.netgate.data.model.AdBlockProvenance
import com.aistudio.netgate.data.model.AdBlockReason
import com.aistudio.netgate.data.model.DnsQueryStatus
import com.aistudio.netgate.data.model.EnforcementOutcome
import com.aistudio.netgate.service.AdBlockAnalyticsHub
import com.aistudio.netgate.service.NetGateVpnService
import com.aistudio.netgate.service.VpnRuntimeState
import com.aistudio.netgate.ui.FirewallViewModel
import com.aistudio.netgate.ui.WebsiteBlockerUiState
import com.aistudio.netgate.ui.components.AdBlockerHeroCard
import com.aistudio.netgate.ui.theme.NetGateTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.util.concurrent.atomic.AtomicLong

/**
 * Guards the AdBlock dashboard telemetry chain: real blocked-ad events recorded by the VPN service
 * must reach the ViewModel state and render as nonzero counts in the hero card.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp")
@GraphicsMode(GraphicsMode.Mode.LEGACY)
class AdBlockDashboardTelemetryRegressionTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Before
    fun setUp() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        runCatching {
            androidx.work.WorkManager.initialize(
                app,
                androidx.work.Configuration.Builder()
                    .setMinimumLoggingLevel(android.util.Log.DEBUG)
                    .build()
            )
        }
        runBlocking { AdvancedPreferences(app).setAutoCheckUpdates(false) }
        AdBlockAnalyticsHub.clear()
        runtimeStateFlow().value = VpnRuntimeState()
    }

    @After
    fun tearDown() {
        runtimeStateFlow().value = VpnRuntimeState()
        AdBlockAnalyticsHub.clear()
        val app = ApplicationProvider.getApplicationContext<Application>()
        Shadows.shadowOf(app).clearNextStartedActivities()
        composeRule.waitForIdle()
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        Shadows.shadowOf(Looper.getMainLooper()).idle()
    }

    @Suppress("UNCHECKED_CAST")
    private fun runtimeStateFlow(): MutableStateFlow<VpnRuntimeState> {
        val field = NetGateVpnService::class.java.getDeclaredField("_runtimeState")
        field.isAccessible = true
        return field.get(null) as MutableStateFlow<VpnRuntimeState>
    }

    private fun recordBlockedAd(service: NetGateVpnService, domain: String) {
        val record = NetGateVpnService::class.java.getDeclaredMethod(
            "recordDnsLog",
            String::class.java,
            DnsQueryStatus::class.java,
            String::class.java,
            String::class.java,
            String::class.java,
            String::class.java,
            String::class.java,
            AdBlockReason::class.java,
            Long::class.javaPrimitiveType,
            AdBlockProvenance::class.java,
            com.aistudio.netgate.data.model.AdBlockDiagnosticOrigin::class.java,
            com.aistudio.netgate.service.dns.CnameObservation::class.java,
            com.aistudio.netgate.service.AppAttribution::class.java,
            com.aistudio.netgate.data.model.EnforcementOutcome::class.java
        )
        record.isAccessible = true
        record.invoke(
            service,
            domain,
            DnsQueryStatus.BLOCKED_AD,
            "Ad shield",
            "",
            "Example",
            "com.example.app",
            "Test",
            AdBlockReason.ADS,
            0L,
            AdBlockProvenance(
                source = com.aistudio.netgate.data.model.AdRuleSource.BUILTIN_CORE,
                matchedRuleDomain = domain
            ),
            com.aistudio.netgate.data.model.AdBlockDiagnosticOrigin.DNS,
            com.aistudio.netgate.service.dns.CnameObservation.unavailable(""),
            null,
            EnforcementOutcome.NOT_APPLICABLE
        )
    }

    @Test
    fun `real service blocked ads publish nonzero session count and analytics flow`() {
        val controller = Robolectric.buildService(NetGateVpnService::class.java).create()
        try {
            val service = controller.get()
            val counterField = NetGateVpnService::class.java.getDeclaredField("blockedAdsCount")
            counterField.isAccessible = true
            val counter = counterField.get(service) as AtomicLong
            counter.set(7L)

            recordBlockedAd(service, "ad.example.com")
            AdBlockAnalyticsHub.flushSnapshot()

            val publish = NetGateVpnService::class.java.getDeclaredMethod("publishDnsStatsNow")
            publish.isAccessible = true
            publish.invoke(service)

            org.junit.Assert.assertEquals(7L, NetGateVpnService.runtimeState.value.blockedAdsCount)
            org.junit.Assert.assertEquals(1L, AdBlockAnalyticsHub.uiSummaryFlow.value.adsBlocked)
            org.junit.Assert.assertEquals(1L, AdBlockAnalyticsHub.uiSummaryFlow.value.totalBlockedRequests)
        } finally {
            controller.destroy()
        }
    }

    @Test
    fun `view model maps live service count and analytics into dashboard state`() {
        runtimeStateFlow().value = VpnRuntimeState(blockedAdsCount = 7L)
        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = FirewallViewModel(app)
        // Subscribe before recording events and run the collect call until its first suspension so
        // the WhileSubscribed upstream is definitely active before the deadline starts.
        val collector = CoroutineScope(Dispatchers.Default).launch(start = CoroutineStart.UNDISPATCHED) {
            vm.uiState.collect { }
        }
        try {
            AdBlockAnalyticsHub.recordEvent(
                domain = "ad.example.com",
                status = DnsQueryStatus.BLOCKED_AD,
                blockReason = AdBlockReason.ADS,
                filterListName = "Test",
                appPackage = "com.example.app",
                appName = "Example"
            )
            // Publish synchronously instead of waiting for the coalesced trailing publish timer.
            AdBlockAnalyticsHub.flushSnapshot()
            val state = awaitWebsiteState(vm) {
                it.blockedAdsCount == 7L && it.analytics.adsBlocked == 1L
            }
            org.junit.Assert.assertEquals(7L, state.blockedAdsCount)
            org.junit.Assert.assertEquals(1L, state.analytics.adsBlocked)
            org.junit.Assert.assertEquals(1L, state.analytics.totalBlockedRequests)

            runtimeStateFlow().value = VpnRuntimeState(blockedAdsCount = 11L)
            AdBlockAnalyticsHub.recordEvent(
                domain = "tracker.example.com",
                status = DnsQueryStatus.BLOCKED_AD,
                blockReason = AdBlockReason.TRACKER,
                filterListName = "Test",
                appPackage = "com.example.app",
                appName = "Example"
            )
            AdBlockAnalyticsHub.flushSnapshot()
            val updated = awaitWebsiteState(vm) {
                it.blockedAdsCount == 11L && it.analytics.trackersBlocked == 1L
            }
            org.junit.Assert.assertEquals(11L, updated.blockedAdsCount)
            org.junit.Assert.assertEquals(1L, updated.analytics.trackersBlocked)
            org.junit.Assert.assertEquals(2L, updated.analytics.totalBlockedRequests)
        } finally {
            collector.cancel()
        }
    }

    /** Pumps the paused main looper until the combined ViewModel state reflects the live inputs. */
    private fun awaitWebsiteState(
        vm: FirewallViewModel,
        timeoutMs: Long = 15_000L,
        predicate: (WebsiteBlockerUiState) -> Boolean
    ): WebsiteBlockerUiState {
        val deadline = System.nanoTime() + timeoutMs * 1_000_000L
        while (true) {
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            val state = vm.uiState.value.websiteBlockerState
            if (predicate(state)) return state
            if (System.nanoTime() >= deadline) {
                org.junit.Assert.fail(
                    "Timed out after ${timeoutMs}ms waiting for dashboard telemetry: " +
                        "blockedAdsCount=${state.blockedAdsCount}, " +
                        "adsBlocked=${state.analytics.adsBlocked}, " +
                        "trackersBlocked=${state.analytics.trackersBlocked}, " +
                        "totalBlockedRequests=${state.analytics.totalBlockedRequests}"
                )
            }
            Thread.sleep(10L)
        }
    }

    @Test
    fun `dashboard card displays nonzero telemetry from real source values`() {
        val controller = Robolectric.buildService(NetGateVpnService::class.java).create()
        try {
            val service = controller.get()
            val counterField = NetGateVpnService::class.java.getDeclaredField("blockedAdsCount")
            counterField.isAccessible = true
            val counter = counterField.get(service) as AtomicLong
            counter.set(7L)
            repeat(3) { recordBlockedAd(service, "ad$it.example.com") }
            repeat(4) {
                AdBlockAnalyticsHub.recordEvent(
                    domain = "allowed$it.example.com",
                    status = DnsQueryStatus.ALLOWED,
                    blockReason = AdBlockReason.NONE,
                    filterListName = "",
                    appPackage = "com.example.app",
                    appName = "Example"
                )
            }
            AdBlockAnalyticsHub.flushSnapshot()
            val publish = NetGateVpnService::class.java.getDeclaredMethod("publishDnsStatsNow")
            publish.isAccessible = true
            publish.invoke(service)

            var state by mutableStateOf(
                WebsiteBlockerUiState(
                    isAdBlockerEnabled = true,
                    blockedAdsCount = NetGateVpnService.runtimeState.value.blockedAdsCount,
                    analytics = AdBlockAnalyticsHub.uiSummaryFlow.value
                )
            )
            composeRule.setContent {
                NetGateTheme(themeMode = com.aistudio.netgate.data.model.ThemeMode.DARK, dynamicColor = false) {
                    AdBlockerHeroCard(
                        state = state,
                        isFirewallActive = true,
                        onToggleAdBlocker = {},
                        onSyncFilterLists = {},
                        onToggleEssentialPassthrough = {},
                        onToggleUseDohUpstream = {},
                        onRequestEnableFirewall = {}
                    )
                }
            }
            composeRule.waitForIdle()
            composeRule.onNodeWithText("Session Ads").assertIsDisplayed()
            // Session Ads (7) and Total Requests (7) both show the real nonzero source values.
            composeRule.onAllNodesWithText("7").assertCountEquals(2)
            // Total Blocked (3) and Ads category (3) both show the real blocked-ad analytics.
            composeRule.onAllNodesWithText("3").assertCountEquals(2)

            state = state.copy(
                blockedAdsCount = 9L,
                analytics = state.analytics.copy(totalRequests = 9L, totalBlockedRequests = 5L, adsBlocked = 5L)
            )
            composeRule.waitForIdle()
            composeRule.onAllNodesWithText("9").assertCountEquals(2)
            composeRule.onAllNodesWithText("5").assertCountEquals(2)
        } finally {
            controller.destroy()
        }
    }
}
