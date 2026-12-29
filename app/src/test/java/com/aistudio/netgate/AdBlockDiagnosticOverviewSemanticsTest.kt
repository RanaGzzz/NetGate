package com.aistudio.netgate

import com.aistudio.netgate.data.model.AdBlockDiagnosticDecision
import com.aistudio.netgate.data.model.AdBlockDiagnosticEvent
import com.aistudio.netgate.data.model.AdBlockDiagnosticOrigin
import com.aistudio.netgate.data.model.AdBlockProvenance
import com.aistudio.netgate.data.model.AdBlockReason
import com.aistudio.netgate.data.model.AdRuleSource
import com.aistudio.netgate.data.model.ThemeMode
import com.aistudio.netgate.service.AdBlockDiagnosticsHub
import com.aistudio.netgate.service.BrowserDiagnosticsHub
import com.aistudio.netgate.service.StreamingDiagnosticsHub
import com.aistudio.netgate.service.policy.AdultContentFilterDiagnosticsHub
import com.aistudio.netgate.service.policy.FamilyRewriteDiagnosticsHub
import com.aistudio.netgate.ui.components.AdBlockDiagnosticOverviewCard
import com.aistudio.netgate.ui.theme.NetGateTheme
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h915dp")
class AdBlockDiagnosticOverviewSemanticsTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Before
    fun clearHubs() {
        AdBlockDiagnosticsHub.clear()
        FamilyRewriteDiagnosticsHub.clear()
        AdultContentFilterDiagnosticsHub.clear()
        StreamingDiagnosticsHub.clear()
        BrowserDiagnosticsHub.clear()
    }

    @After
    fun clearHubsAfter() {
        AdBlockDiagnosticsHub.clear()
        FamilyRewriteDiagnosticsHub.clear()
        AdultContentFilterDiagnosticsHub.clear()
        StreamingDiagnosticsHub.clear()
        BrowserDiagnosticsHub.clear()
    }

    @Test
    fun `empty diagnostic overview states diagnostic-only scope`() {
        composeRule.setContent {
            NetGateTheme(themeMode = ThemeMode.DARK, dynamicColor = false) {
                AdBlockDiagnosticOverviewCard()
            }
        }

        composeRule.onNodeWithTag("ad_block_diagnostic_overview_card").assertIsDisplayed()
        composeRule.onNodeWithTag("diagnostic_overview_scope").assertIsDisplayed()
        composeRule.onNodeWithTag("diagnostic_overview_empty").assertIsDisplayed()
    }

    @Test
    fun `expanded diagnostic overview shows SNI decision label and scope`() {
        AdBlockDiagnosticsHub.recordEvent(
            AdBlockDiagnosticEvent(
                id = 0L,
                timestampMs = System.currentTimeMillis(),
                origin = AdBlockDiagnosticOrigin.TLS_SNI,
                domain = "ads.example.test",
                decision = AdBlockDiagnosticDecision.BLOCKED,
                blockReason = AdBlockReason.ADS,
                provenance = AdBlockProvenance(
                    source = AdRuleSource.FILTER_LIST,
                    sourceListId = "easylist",
                    sourceListTitle = "EasyList",
                    matchedRuleDomain = "ads.example.test"
                ),
                filterListName = "EasyList"
            )
        )

        composeRule.setContent {
            NetGateTheme(themeMode = ThemeMode.DARK, dynamicColor = false) {
                AdBlockDiagnosticOverviewCard()
            }
        }

        composeRule.onNodeWithTag("diagnostic_overview_header").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("direct_sni_blocked_decisions").assertIsDisplayed()
        composeRule.onNodeWithTag("diagnostic_overview_source_scope").assertIsDisplayed()
        composeRule.onNodeWithTag("diagnostic_overview_evidence_scope").assertIsDisplayed()
        composeRule.onNodeWithText("Blocked decisions: 1").assertIsDisplayed()
    }


}
