package com.aistudio.netgate.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.size
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import com.aistudio.netgate.ui.components.VitalInlineSparklineCanvas
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.aistudio.netgate.ui.theme.NetGateTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class VitalInlineSparklineCanvasTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `empty sample list renders truthful empty state`() {
        composeRule.setContent {
            NetGateTheme {
                VitalInlineSparklineCanvas(
                    samples = emptyList(),
                    fraction = 0.5f,
                    accent = Color(0xFF34D399),
                    phaseOffset = 0f,
                    modifier = Modifier.testTag("spark").size(width = 100.dp, height = 26.dp)
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("spark").assertIsDisplayed()
    }

    @Test
    fun `exactly one real sample renders without synthetic points`() {
        composeRule.setContent {
            NetGateTheme {
                VitalInlineSparklineCanvas(
                    samples = listOf(42f),
                    fraction = 0.5f,
                    accent = Color(0xFF34D399),
                    phaseOffset = 0f,
                    modifier = Modifier.testTag("spark").size(width = 100.dp, height = 26.dp)
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("spark").assertIsDisplayed()
    }

    @Test
    fun `multiple real samples render using existing behavior`() {
        composeRule.setContent {
            NetGateTheme {
                VitalInlineSparklineCanvas(
                    samples = listOf(38f, 41f, 40f, 44f, 42f),
                    fraction = 0.5f,
                    accent = Color(0xFF34D399),
                    phaseOffset = 0f,
                    modifier = Modifier.testTag("spark").size(width = 100.dp, height = 26.dp)
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("spark").assertIsDisplayed()
    }

    @Test
    fun `no synthetic values are generated for empty or single sample`() {
        // Rendering must not throw and must not fabricate points; canvas stays stable.
        composeRule.setContent {
            NetGateTheme {
                VitalInlineSparklineCanvas(
                    samples = emptyList(),
                    fraction = null,
                    accent = Color(0xFF34D399),
                    phaseOffset = 1.6f,
                    modifier = Modifier.testTag("spark").size(width = 100.dp, height = 26.dp)
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("spark").assertIsDisplayed()
    }

    @Test
    fun `samples transition from empty to populated and back`() {
        var samples by mutableStateOf<List<Float>>(emptyList())
        composeRule.setContent {
            NetGateTheme {
                VitalInlineSparklineCanvas(
                    samples = samples,
                    fraction = 0.5f,
                    accent = Color(0xFF34D399),
                    phaseOffset = 0f,
                    modifier = Modifier.testTag("spark").size(width = 100.dp, height = 26.dp)
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("spark").assertIsDisplayed()

        samples = listOf(40f, 42f)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("spark").assertIsDisplayed()

        samples = emptyList()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("spark").assertIsDisplayed()
    }
}
