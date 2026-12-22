package com.aistudio.netgate.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import com.aistudio.netgate.ui.components.PerfMeterBar
import com.aistudio.netgate.ui.components.PerfMetricTile
import com.aistudio.netgate.ui.components.PerfRingGauge
import com.aistudio.netgate.ui.components.PerfSectionCard
import com.aistudio.netgate.ui.components.PerfSegment
import com.aistudio.netgate.ui.components.PerfSeries
import com.aistudio.netgate.ui.components.PerfStackedBar
import com.aistudio.netgate.ui.components.PerfAreaChart
import com.aistudio.netgate.ui.theme.NetGateTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class SystemPerfModernKitTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `modern performance kit renders gauges bars charts and tiles`() {
        composeRule.setContent {
            NetGateTheme {
                PerfSectionCard(accent = Color(0xFF34D399), testTag = "perf_kit_card") {
                    Column {
                        PerfRingGauge(fraction = 0.72f, accent = Color(0xFF34D399), centerText = "72%", caption = "Battery")
                        PerfMeterBar(label = "System RAM in use", valueText = "64%", fraction = 0.64f, accent = Color(0xFFF59E0B))
                        PerfStackedBar(
                            segments = listOf(
                                PerfSegment("Java", 0.4f, Color.Red),
                                PerfSegment("Native", 0.3f, Color.Blue)
                            )
                        )
                        PerfAreaChart(
                            series = listOf(
                                PerfSeries("CPU step", Color.Green, listOf(1f, 4f, 2f, null, 6f, 3f), min = 0f, filled = true)
                            )
                        )
                        PerfMetricTile(label = "Voltage", value = "4200 mV", accent = Color.Cyan)
                    }
                }
            }
        }
        composeRule.onNodeWithTag("perf_kit_card").assertIsDisplayed()
        composeRule.onNodeWithText("72%").assertIsDisplayed()
        composeRule.onNodeWithText("Battery").assertIsDisplayed()
        composeRule.onNodeWithText("System RAM in use").assertIsDisplayed()
        composeRule.onNodeWithText("CPU step").assertIsDisplayed()
        composeRule.onNodeWithText("4200 mV").assertIsDisplayed()
    }

    @Test
    fun `perf area chart renders in reduced motion`() {
        composeRule.setContent {
            NetGateTheme(blurAnimationEnabled = false) {
                PerfAreaChart(
                    series = listOf(
                        PerfSeries("CPU step", Color.Green, listOf(1f, 4f, 2f, 6f, 3f), min = 0f, filled = true)
                    )
                )
            }
        }
        composeRule.onNodeWithText("CPU step").assertIsDisplayed()
    }
}
