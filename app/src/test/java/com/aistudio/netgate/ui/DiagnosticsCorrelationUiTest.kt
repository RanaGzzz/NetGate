package com.aistudio.netgate.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.aistudio.netgate.diagnostics.DiagnosticEvidenceSource
import com.aistudio.netgate.ui.theme.NetGateTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w412dp-h915dp-xxhdpi")
class DiagnosticsCorrelationUiTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun diagnosticsDetailShowsCorrelationExplainabilityAndTimeline() {
        composeRule.setContent {
            NetGateTheme { ToolsContent() }
        }
        composeRule.onNodeWithTag("tools_tab_diagnostics").performClick()
        composeRule.onNodeWithTag("diagnostics_details_ADBLOCK").performClick()
        composeRule.onNodeWithTag("diagnostics_detail").assertIsDisplayed()
        composeRule.onNodeWithTag("diagnostics_policy_explanation").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("diagnostics_decision_timeline").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("diagnostics_correlated_events").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun technicalDetailsInitiallyCollapsed() {
        composeRule.setContent {
            NetGateTheme { ToolsContent() }
        }
        composeRule.onNodeWithTag("tools_tab_diagnostics").performClick()
        composeRule.onNodeWithTag("diagnostics_details_ADBLOCK").performClick()
        composeRule.onNodeWithTag("diagnostics_detail").assertIsDisplayed()
        composeRule.onNodeWithText("Show technical details").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("diagnostics_technical_details").assertDoesNotExist()
    }

    @Test
    fun technicalDetailsToggleExpandsAndCollapses() {
        composeRule.setContent {
            NetGateTheme { ToolsContent() }
        }
        composeRule.onNodeWithTag("tools_tab_diagnostics").performClick()
        composeRule.onNodeWithTag("diagnostics_details_ADBLOCK").performClick()
        composeRule.onNodeWithText("Show technical details").performScrollTo().performClick()
        composeRule.onNodeWithTag("diagnostics_technical_details").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Hide technical details").performScrollTo().performClick()
        composeRule.onNodeWithTag("diagnostics_technical_details").assertDoesNotExist()
    }

    @Test
    fun technicalDetailsToggleExposesAccessibilitySemantics() {
        composeRule.setContent {
            NetGateTheme { ToolsContent() }
        }
        composeRule.onNodeWithTag("tools_tab_diagnostics").performClick()
        composeRule.onNodeWithTag("diagnostics_details_ADBLOCK").performClick()
        composeRule.onNodeWithContentDescription("Show technical details").performScrollTo().assertIsDisplayed()
    }
}