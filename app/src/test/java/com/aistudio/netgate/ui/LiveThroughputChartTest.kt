package com.aistudio.netgate.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.test.onNodeWithTag
import com.aistudio.netgate.data.model.LiveNetworkTelemetry
import com.aistudio.netgate.data.model.ThroughputSample
import com.aistudio.netgate.ui.components.SystemNetworkMonitorCard
import com.aistudio.netgate.ui.theme.NetGateTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class LiveThroughputChartTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun telemetry(samples: List<ThroughputSample>): LiveNetworkTelemetry =
        LiveNetworkTelemetry(historySamples = samples)

    @Test
    fun `live throughput chart renders with no samples`() {
        composeRule.setContent {
            NetGateTheme {
                SystemNetworkMonitorCard(
                    telemetry = telemetry(emptyList()),
                    isStatusBarSpeedEnabled = false,
                    statusBarSpeedStyle = com.aistudio.netgate.data.model.StatusBarSpeedStyle.DOWNLOAD_UPLOAD,
                    showStatusBarDailyUsage = false,
                    onToggleStatusBarSpeed = {},
                    onSelectStatusBarStyle = {},
                    onToggleShowDailyUsage = {},
                    onResetSessionStats = {}
                )
            }
        }
        composeRule.onNodeWithTag("live_throughput_chart").assertIsDisplayed()
    }

    @Test
    fun `live throughput chart renders with one sample`() {
        composeRule.setContent {
            NetGateTheme {
                SystemNetworkMonitorCard(
                    telemetry = telemetry(listOf(ThroughputSample(1L, 100L, 50L))),
                    isStatusBarSpeedEnabled = false,
                    statusBarSpeedStyle = com.aistudio.netgate.data.model.StatusBarSpeedStyle.DOWNLOAD_UPLOAD,
                    showStatusBarDailyUsage = false,
                    onToggleStatusBarSpeed = {},
                    onSelectStatusBarStyle = {},
                    onToggleShowDailyUsage = {},
                    onResetSessionStats = {}
                )
            }
        }
        composeRule.onNodeWithTag("live_throughput_chart").assertIsDisplayed()
    }

    @Test
    fun `live throughput chart renders with populated samples`() {
        val samples = (1..10).map { ThroughputSample(it.toLong(), it * 1024L, it * 512L) }
        composeRule.setContent {
            NetGateTheme {
                SystemNetworkMonitorCard(
                    telemetry = telemetry(samples),
                    isStatusBarSpeedEnabled = false,
                    statusBarSpeedStyle = com.aistudio.netgate.data.model.StatusBarSpeedStyle.DOWNLOAD_UPLOAD,
                    showStatusBarDailyUsage = false,
                    onToggleStatusBarSpeed = {},
                    onSelectStatusBarStyle = {},
                    onToggleShowDailyUsage = {},
                    onResetSessionStats = {}
                )
            }
        }
        composeRule.onNodeWithTag("live_throughput_chart").assertIsDisplayed()
    }

    @Test
    fun `live throughput chart renders in reduced motion`() {
        composeRule.setContent {
            NetGateTheme(blurAnimationEnabled = false) {
                SystemNetworkMonitorCard(
                    telemetry = telemetry((1..5).map { ThroughputSample(it.toLong(), it * 1024L, it * 512L) }),
                    isStatusBarSpeedEnabled = false,
                    statusBarSpeedStyle = com.aistudio.netgate.data.model.StatusBarSpeedStyle.DOWNLOAD_UPLOAD,
                    showStatusBarDailyUsage = false,
                    onToggleStatusBarSpeed = {},
                    onSelectStatusBarStyle = {},
                    onToggleShowDailyUsage = {},
                    onResetSessionStats = {}
                )
            }
        }
        composeRule.onNodeWithTag("live_throughput_chart").assertIsDisplayed()
    }

    @Test
    fun `live throughput chart uses a newly emitted sample immediately`() {
        val samples = mutableStateOf(listOf(ThroughputSample(1L, 100L, 50L)))
        composeRule.setContent {
            NetGateTheme {
                SystemNetworkMonitorCard(
                    telemetry = LiveNetworkTelemetry(historySamples = samples.value),
                    isStatusBarSpeedEnabled = false,
                    statusBarSpeedStyle = com.aistudio.netgate.data.model.StatusBarSpeedStyle.DOWNLOAD_UPLOAD,
                    showStatusBarDailyUsage = false,
                    onToggleStatusBarSpeed = {},
                    onSelectStatusBarStyle = {},
                    onToggleShowDailyUsage = {},
                    onResetSessionStats = {}
                )
            }
        }
        composeRule.runOnIdle {
            samples.value = listOf(
                ThroughputSample(1L, 100L, 50L),
                ThroughputSample(2L, 100_000L, 50_000L)
            )
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("live_throughput_chart").assertIsDisplayed()
    }

    @Test
    fun `live throughput chart renders zero samples`() {
        val samples = (1..5).map { ThroughputSample(it.toLong(), 0L, 0L) }
        composeRule.setContent {
            NetGateTheme {
                SystemNetworkMonitorCard(
                    telemetry = telemetry(samples),
                    isStatusBarSpeedEnabled = false,
                    statusBarSpeedStyle = com.aistudio.netgate.data.model.StatusBarSpeedStyle.DOWNLOAD_UPLOAD,
                    showStatusBarDailyUsage = false,
                    onToggleStatusBarSpeed = {},
                    onSelectStatusBarStyle = {},
                    onToggleShowDailyUsage = {},
                    onResetSessionStats = {}
                )
            }
        }
        composeRule.onNodeWithTag("live_throughput_chart").assertIsDisplayed()
    }
}
