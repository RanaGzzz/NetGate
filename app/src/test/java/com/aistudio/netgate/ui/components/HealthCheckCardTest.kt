package com.aistudio.netgate.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.aistudio.netgate.health.HealthAction
import com.aistudio.netgate.health.HealthActionKind
import com.aistudio.netgate.health.HealthCheckItem
import com.aistudio.netgate.health.HealthCheckPolicy
import com.aistudio.netgate.health.HealthReport
import com.aistudio.netgate.health.HealthSeverity
import com.aistudio.netgate.health.HealthSnapshot
import com.aistudio.netgate.system.NetGateResourceSnapshot
import com.aistudio.netgate.system.ResourceWarningInput
import com.aistudio.netgate.system.ResourceWarningPolicy
import com.aistudio.netgate.system.SystemHistorySample
import com.aistudio.netgate.ui.theme.NetGateTheme
import androidx.compose.ui.test.onNodeWithText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class HealthCheckCardTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val report = HealthReport.of(
        items = listOf(
            HealthCheckItem(
                id = "tunnel",
                title = "Firewall & tunnel",
                severity = HealthSeverity.CRITICAL,
                explanation = "Firewall is enabled, but the NetGate service is not running.",
                action = HealthAction(HealthActionKind.ENABLE_FIREWALL, "Start firewall")
            ),
            HealthCheckItem(
                id = "dns-filtering",
                title = "DNS & filtering",
                severity = HealthSeverity.WARNING,
                explanation = "The tunnel is up, but no DNS queries have been observed, so the resolver path is not yet confirmed."
            ),
            HealthCheckItem(
                id = "database",
                title = "Database & configuration",
                severity = HealthSeverity.HEALTHY,
                explanation = "The rule database opened and its schema version was readable."
            )
        ),
        checkedAtMs = 1_000L
    )

    @Test
    fun `health card renders verdict items and fires the recommended action`() {
        var clicked: HealthAction? = null
        var rechecked = false

        composeRule.setContent {
            NetGateTheme {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    HealthCheckCard(
                        report = report,
                        onRecheck = { rechecked = true },
                        onAction = { clicked = it }
                    )
                }
            }
        }

        composeRule.onNodeWithTag("sysperf_health_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("sysperf_health_item_tunnel").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("sysperf_health_item_dns-filtering").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("sysperf_health_item_database").performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithTag("sysperf_health_action_tunnel").performScrollTo().performClick()
        assertEquals(HealthActionKind.ENABLE_FIREWALL, clicked?.kind)

        composeRule.onNodeWithTag("sysperf_health_recheck").performScrollTo().performClick()
        assertTrue(rechecked)
    }

    @Test
    fun `health card displays complete resource warnings and all 13 policy options`() {
        val fullReport = HealthCheckPolicy.evaluate(
            HealthSnapshot(
                vpnConsentGranted = true,
                serviceRunning = true,
                tunnelActive = true,
                tunnelError = null,
                notificationsEnabled = true,
                batteryOptimizationExempt = true,
                usageAccessGranted = true,
                deepMonitorEnabled = true,
                firewallEnabled = true,
                killSwitchEnabled = false,
                killSwitchEngaged = false,
                vpnGuardConnected = true,
                vpnGuardPausedFirewall = false,
                vpnGuardError = null,
                websiteFilterEnabled = true,
                adBlockerEnabled = true,
                loadedAdDomains = 12_000,
                dnsQueriesObserved = 42L,
                dohEnabled = true,
                strictPrivateDns = false,
                dpiModeActive = true,
                httpsProxyActive = true,
                hotspotEnabled = false,
                hotspotRunning = false,
                hotspotError = null,
                databaseReadable = true,
                activeWifiTimerExpiresAtMs = 0L,
                globalWifiLocked = false,
                profileLockSsid = "",
                configuredBlockingSsids = emptySet(),
                automationEnabled = false,
                automationOwnsLock = false,
                nowMs = 10_000L
            )
        )
        val memBytes = 750L * 1024L * 1024L
        val warnings = ResourceWarningPolicy.evaluate(
            ResourceWarningInput(
                processMemoryBytes = memBytes,
                cpuEstimatePercent = 42f,
                openFileDescriptorCount = 750,
                recoveries = 3
            )
        )
        val snapshot = NetGateResourceSnapshot(
            processMemoryBytes = memBytes,
            cpuEstimatePercent = 42f,
            cpuWindowMs = 2_000L,
            threadCount = 34,
            openFileDescriptorCount = 750
        )
        val history = listOf(
            SystemHistorySample(
                timestampMs = 1_000L,
                batteryPercent = 82,
                batteryTempC = 32f,
                thermalStatus = 0,
                processMemoryBytes = 680L * 1024L * 1024L,
                cpuTimeMs = 1_000L
            ),
            SystemHistorySample(
                timestampMs = 3_000L,
                batteryPercent = 81,
                batteryTempC = 32.5f,
                thermalStatus = 0,
                processMemoryBytes = memBytes,
                cpuTimeMs = 1_840L
            )
        )

        composeRule.setContent {
            NetGateTheme {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    HealthCheckCard(
                        report = fullReport,
                        onRecheck = {},
                        onAction = {},
                        resourceSnapshot = snapshot,
                        warnings = warnings,
                        recoveries = 3,
                        history = history
                    )
                }
            }
        }

        composeRule.onNodeWithTag("sysperf_resource_warnings_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("High memory use").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("NetGate is using 750 MB of private memory.").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Sustained CPU use").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Many open files").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Repeated VPN Guard recoveries").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Thresholds are NetGate's own; a missing measurement never raises a warning.")
            .performScrollTo()
            .assertIsDisplayed()

        composeRule.onNodeWithText("VPN & VPN slot").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("VPN is connected and reports an active tunnel.").performScrollTo().assertIsDisplayed()

        assertEquals(13, fullReport.items.size)
        fullReport.items.forEach { item ->
            composeRule.onNodeWithTag("sysperf_health_item_${item.id}").performScrollTo().assertIsDisplayed()
        }
    }
}
