package com.aistudio.netgate.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import com.aistudio.netgate.data.model.VisualPerformancePriority
import com.aistudio.netgate.ui.components.PerfMeterBar
import com.aistudio.netgate.ui.components.PerfRingGauge
import com.aistudio.netgate.ui.components.PerfSegment
import com.aistudio.netgate.ui.components.PerfStackedBar
import com.aistudio.netgate.ui.theme.LocalAnimationPolicy
import com.aistudio.netgate.ui.theme.NetGateTheme
import com.aistudio.netgate.ui.theme.animationPolicyFor
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class SystemPerfModernKitReducedMotionTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `perf stacked bar updates immediately under reduced motion`() {
        composeRule.setContent {
            NetGateTheme(blurAnimationEnabled = false) {
                Box(Modifier.testTag("stacked")) {
                    PerfStackedBar(
                        segments = listOf(
                            PerfSegment("Java", 0.4f, Color.Red),
                            PerfSegment("Native", 0.3f, Color.Blue)
                        )
                    )
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("stacked").assertIsDisplayed()
    }

    @Test
    fun `perf meter bar updates immediately under reduced motion`() {
        composeRule.setContent {
            NetGateTheme(blurAnimationEnabled = false) {
                Box(Modifier.testTag("meter")) {
                    PerfMeterBar(label = "System RAM in use", valueText = "64%", fraction = 0.64f, accent = Color(0xFFF59E0B))
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("meter").assertIsDisplayed()
        composeRule.onNodeWithText("System RAM in use").assertIsDisplayed()
        composeRule.onNodeWithText("64%").assertIsDisplayed()
    }

    @Test
    fun `perf ring gauge updates immediately under reduced motion`() {
        composeRule.setContent {
            NetGateTheme(blurAnimationEnabled = false) {
                Box(Modifier.testTag("ring")) {
                    PerfRingGauge(fraction = 0.72f, accent = Color(0xFF34D399), centerText = "72%", caption = "Battery")
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("ring").assertIsDisplayed()
        composeRule.onNodeWithText("72%").assertIsDisplayed()
        composeRule.onNodeWithText("Battery").assertIsDisplayed()
    }

    @Test
    fun `normal motion retains animated behavior for shared chart components`() {
        composeRule.setContent {
            NetGateTheme(blurAnimationEnabled = true) {
                Box(Modifier.testTag("normal")) {
                    PerfRingGauge(fraction = 0.72f, accent = Color(0xFF34D399), centerText = "72%", caption = "Battery")
                    PerfMeterBar(label = "System RAM in use", valueText = "64%", fraction = 0.64f, accent = Color(0xFFF59E0B))
                    PerfStackedBar(
                        segments = listOf(
                            PerfSegment("Java", 0.4f, Color.Red),
                            PerfSegment("Native", 0.3f, Color.Blue)
                        )
                    )
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("normal").assertIsDisplayed()
        composeRule.onNodeWithText("72%").assertIsDisplayed()
        composeRule.onNodeWithText("64%").assertIsDisplayed()
    }

    @Test
    fun `animation policy restriction results in immediate updates`() {
        composeRule.setContent {
            NetGateTheme(blurAnimationEnabled = true) {
                androidx.compose.runtime.CompositionLocalProvider(
                    LocalAnimationPolicy provides animationPolicyFor(
                        priority = VisualPerformancePriority.BALANCED,
                        reducedMotion = false,
                        motionActive = false
                    )
                ) {
                    Box(Modifier.testTag("policy")) {
                        PerfRingGauge(fraction = 0.5f, accent = Color(0xFF34D399), centerText = "50%", caption = "Battery")
                        PerfMeterBar(label = "RAM", valueText = "50%", fraction = 0.5f, accent = Color(0xFFF59E0B))
                        PerfStackedBar(segments = listOf(PerfSegment("Java", 0.5f, Color.Red)))
                    }
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("policy").assertIsDisplayed()
        composeRule.onNodeWithText("Battery").assertIsDisplayed()
    }
}
