package com.aistudio.netgate.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import com.aistudio.netgate.data.model.DataUsageSummary
import com.aistudio.netgate.data.model.UsageChartMode
import com.aistudio.netgate.data.model.UsageFilterCategory
import com.aistudio.netgate.ui.components.BlockedVsAllowedBarChart
import com.aistudio.netgate.ui.theme.LocalReducedMotion
import com.aistudio.netgate.ui.theme.NetGateTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class BlockedVsAllowedReducedMotionTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val summary = DataUsageSummary(
        blockedTotalBytes = 100L,
        blockedWifiBytes = 60L,
        blockedMobileBytes = 40L,
        allowedTotalBytes = 200L,
        allowedWifiBytes = 120L,
        allowedMobileBytes = 80L
    )

    @Test
    fun `chart renders values under reduced motion`() {
        composeRule.setContent {
            CompositionLocalProvider(LocalReducedMotion provides true) {
                NetGateTheme(dynamicColor = false) {
                    BlockedVsAllowedBarChart(
                        summary = summary,
                        chartMode = UsageChartMode.TOTAL,
                        selectedCategory = UsageFilterCategory.ALL,
                        periodLabel = "Today",
                        onChartModeChange = {},
                        onSelectCategory = {}
                    )
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("blocked_vs_allowed_canvas").assertIsDisplayed()
    }

    @Test
    fun `chart renders values when reduced motion is disabled`() {
        composeRule.setContent {
            CompositionLocalProvider(LocalReducedMotion provides false) {
                NetGateTheme(dynamicColor = false) {
                    BlockedVsAllowedBarChart(
                        summary = summary,
                        chartMode = UsageChartMode.TOTAL,
                        selectedCategory = UsageFilterCategory.ALL,
                        periodLabel = "Today",
                        onChartModeChange = {},
                        onSelectCategory = {}
                    )
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("blocked_vs_allowed_canvas").assertIsDisplayed()
    }
}
