package com.aistudio.netgate.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.onNodeWithTag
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
class DiagnosticsScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `diagnostics tab renders seven sources`() {
        composeRule.setContent {
            NetGateTheme { ToolsContent() }
        }
        composeRule.onNodeWithTag("tools_tab_diagnostics").performClick()
        composeRule.onNodeWithTag("diagnostics_overview").assertIsDisplayed()
        DiagnosticEvidenceSource.entries.forEach { source ->
            composeRule.onNodeWithTag("diagnostics_source_${source.name}").performScrollTo().assertIsDisplayed()
        }
    }

    @Test
    fun `diagnostics detail opens and shows deep link`() {
        composeRule.setContent {
            NetGateTheme { ToolsContent() }
        }
        composeRule.onNodeWithTag("tools_tab_diagnostics").performClick()
        composeRule.onNodeWithTag("diagnostics_source_ADBLOCK").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("diagnostics_details_ADBLOCK").performClick()
        composeRule.onNodeWithTag("diagnostics_detail").assertIsDisplayed()
        composeRule.onNodeWithTag("diagnostics_deeplink_ADBLOCK").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `diagnostics export controls are visible`() {
        composeRule.setContent {
            NetGateTheme { ToolsContent() }
        }
        composeRule.onNodeWithTag("tools_tab_diagnostics").performClick()
        composeRule.onNodeWithTag("diagnostics_export_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("diagnostics_export_profile_detailed").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `detailed diagnostic fields default off`() {
        composeRule.setContent {
            NetGateTheme { ToolsContent() }
        }
        composeRule.onNodeWithTag("tools_tab_diagnostics").performClick()
        val node = composeRule.onNodeWithTag("diagnostics_export_profile_detailed")
            .performScrollTo()
            .fetchSemanticsNode()
        org.junit.Assert.assertEquals(
            "Unchecked",
            node.config[SemanticsProperties.StateDescription]
        )
    }
}