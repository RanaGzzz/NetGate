package com.aistudio.netgate.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.aistudio.netgate.system.BatteryMetrics
import com.aistudio.netgate.system.SystemPerformanceState
import com.aistudio.netgate.ui.components.AllVitalsTabContent
import com.aistudio.netgate.ui.theme.NetGateTheme
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class BatteryMonitorClippingTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun batteryState() = SystemPerformanceState(
        battery = BatteryMetrics(
            levelPercent = 76,
            temperatureCelsius = 34.5f,
            voltageMv = 3850,
            chargingStatus = "Charging",
            chargingSource = "AC",
            health = "Good",
            currentMa = 2200,
            isCharging = true
        ),
        monitoringActive = true
    )

    private fun assertAllBatteryTextFits() {
        val expected = listOf(
            "Battery Monitor",
            "Power & sensors",
            "76%",
            "34.5 °C",
            "Charging (AC)",
            "Voltage",
            "3850 mV",
            "Health",
            "Good",
            "Source",
            "AC"
        )
        expected.forEach { text ->
            val nodes = composeRule.onAllNodesWithText(text, useUnmergedTree = true)
                .fetchSemanticsNodes()
            assertTrue("Missing battery text: $text", nodes.isNotEmpty())
            var foundLayout = false
            nodes.forEach { node ->
                val action = node.config
                    .getOrElseNullable(SemanticsActions.GetTextLayoutResult) { null }
                    ?.action
                    ?: return@forEach
                val results = mutableListOf<TextLayoutResult>()
                if (action(results) && results.isNotEmpty()) {
                    foundLayout = true
                    results.forEach { result ->
                        assertFalse(
                            "Battery text is clipped: $text",
                            result.hasVisualOverflow
                        )
                    }
                }
            }
            assertTrue("No text layout result for: $text", foundLayout)
        }
    }

    @Test
    @Config(sdk = [35], qualifiers = "w320dp-h640dp")
    fun `battery monitor labels numbers and units are fully readable on narrow width and large font scale`() {
        composeRule.setContent {
            val baseDensity = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(baseDensity.density, fontScale = 2.5f)
            ) {
                NetGateTheme {
                    LazyColumn {
                        item {
                            Box(modifier = Modifier.width(320.dp).testTag("battery_test_root")) {
                                AllVitalsTabContent(
                                    perfState = batteryState(),
                                    uiState = FirewallUiState(),
                                    onSelectTab = {},
                                    onOpenSelfTest = {}
                                )
                            }
                        }
                    }
                }
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("sysperf_bento_battery_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("sysperf_battery_info_row_voltage").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("sysperf_battery_info_row_health").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("sysperf_battery_info_row_source").performScrollTo().assertIsDisplayed()
        assertAllBatteryTextFits()
    }

    @Test
    @Config(sdk = [35], qualifiers = "w320dp-h640dp")
    fun `battery monitor labels numbers and units fit on narrow width at normal font scale`() {
        composeRule.setContent {
            NetGateTheme {
                LazyColumn {
                    item {
                        Box(modifier = Modifier.width(320.dp)) {
                            AllVitalsTabContent(
                                perfState = batteryState(),
                                uiState = FirewallUiState(),
                                onSelectTab = {},
                                onOpenSelfTest = {}
                            )
                        }
                    }
                }
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("sysperf_bento_battery_card").performScrollTo().assertIsDisplayed()
        assertAllBatteryTextFits()
    }
}
