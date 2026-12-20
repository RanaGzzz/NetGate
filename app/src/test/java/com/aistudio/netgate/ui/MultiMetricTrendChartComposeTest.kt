package com.aistudio.netgate.ui

import com.aistudio.netgate.system.SystemHistorySample
import com.aistudio.netgate.ui.components.MultiMetricTrendChart
import com.aistudio.netgate.ui.theme.NetGateTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class MultiMetricTrendChartComposeTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun sample(cpu: Float?, batt: Float?) = SystemHistorySample(
        timestampMs = 1_000L,
        batteryPercent = 80,
        batteryTempC = batt,
        thermalStatus = 0,
        processMemoryBytes = 100L * 1024L * 1024L,
        cpuTempC = cpu
    )

    @Test
    fun `cpu temperature source labels cpu temp`() {
        val samples = listOf(sample(42f, 30f), sample(43f, 31f))
        composeRule.setContent {
            NetGateTheme {
                MultiMetricTrendChart(samples = samples)
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("CPU Temp °C").assertIsDisplayed()
    }

    @Test
    fun `battery fallback labels battery temp`() {
        val samples = listOf(sample(null, 30f), sample(null, 31f))
        composeRule.setContent {
            NetGateTheme {
                MultiMetricTrendChart(samples = samples)
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Battery Temp °C").assertIsDisplayed()
    }

    @Test
    fun `neither source omits temperature label`() {
        val samples = listOf(sample(null, null), sample(null, null))
        composeRule.setContent {
            NetGateTheme {
                MultiMetricTrendChart(samples = samples)
            }
        }
        composeRule.waitForIdle()
        // Temperature series is omitted when neither source has valid data.
        composeRule.onNodeWithText("CPU Temp °C").assertDoesNotExist()
        composeRule.onNodeWithText("Battery Temp °C").assertDoesNotExist()
    }
}
