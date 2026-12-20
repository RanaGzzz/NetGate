package com.aistudio.netgate.ui

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.aistudio.netgate.data.model.DailyTrafficHistoryPoint
import com.aistudio.netgate.data.model.HistoricalUsageTotals
import com.aistudio.netgate.data.model.formatDataBytes
import com.aistudio.netgate.ui.components.HistoricalTrafficChartCard
import com.aistudio.netgate.ui.theme.NetGateTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class HistoricalTrafficChartSelectionTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `empty history does not crash or select an invalid day`() {
        composeRule.setContent {
            NetGateTheme(dynamicColor = false) {
                HistoricalTrafficChartCard(
                    dailyHistory = emptyList(),
                    historicalTotals = HistoricalUsageTotals(),
                    onClearHistory = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("No historical days saved yet").assertIsDisplayed()
    }

    @Test
    fun `selection resets to latest day when contents change but size stays same`() {
        val history = mutableStateOf(
            listOf(
                DailyTrafficHistoryPoint(10L, 10L, 0L, 0L, 0L, 1),
                DailyTrafficHistoryPoint(11L, 20L, 0L, 0L, 0L, 1)
            )
        )
        composeRule.setContent {
            NetGateTheme(dynamicColor = false) {
                HistoricalTrafficChartCard(
                    dailyHistory = history.value,
                    historicalTotals = HistoricalUsageTotals(daysTrackedCount = 2, totalWifiRxBytes = 30L),
                    onClearHistory = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText(formatDataBytes(20L), substring = true).assertIsDisplayed()

        history.value = listOf(
            DailyTrafficHistoryPoint(12L, 30L, 0L, 0L, 0L, 1),
            DailyTrafficHistoryPoint(13L, 40L, 0L, 0L, 0L, 1)
        )
        composeRule.waitForIdle()
        composeRule.onNodeWithText(formatDataBytes(40L), substring = true).assertIsDisplayed()
    }

    @Test
    fun `selection stays stable across unrelated recompositions`() {
        val history = listOf(
            DailyTrafficHistoryPoint(10L, 10L, 0L, 0L, 0L, 1),
            DailyTrafficHistoryPoint(11L, 20L, 0L, 0L, 0L, 1)
        )
        val trigger = mutableStateOf(0)
        composeRule.setContent {
            val currentTrigger = trigger.value
            NetGateTheme(dynamicColor = false) {
                HistoricalTrafficChartCard(
                    dailyHistory = history,
                    historicalTotals = HistoricalUsageTotals(daysTrackedCount = 2, totalWifiRxBytes = 30L),
                    onClearHistory = {}
                )
                androidx.compose.material3.Text("trigger=$currentTrigger")
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText(formatDataBytes(20L), substring = true).assertIsDisplayed()

        trigger.value = 1
        composeRule.waitForIdle()
        composeRule.onNodeWithText(formatDataBytes(20L), substring = true).assertIsDisplayed()
    }
}
