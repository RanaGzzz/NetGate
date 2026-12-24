package com.aistudio.netgate

import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.aistudio.netgate.data.model.AdAnalyticsSummary
import com.aistudio.netgate.data.model.AdBlockProvenance
import com.aistudio.netgate.data.model.AdBlockReason
import com.aistudio.netgate.data.model.AdRuleSource
import com.aistudio.netgate.data.model.DnsQueryLogEntry
import com.aistudio.netgate.data.model.DnsQueryStatus
import com.aistudio.netgate.data.model.ThemeMode
import com.aistudio.netgate.data.model.TopDomainStat
import com.aistudio.netgate.ui.components.AdAnalyticsDashboardCard
import com.aistudio.netgate.ui.components.FilterLogEntryCard
import com.aistudio.netgate.ui.theme.NetGateTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h915dp")
class AdBlockDiagnosticUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `expanded filter log shows provenance source and completeness`() {
        val entry = DnsQueryLogEntry(
            id = 42L,
            domain = "ads.tracker.example",
            status = DnsQueryStatus.BLOCKED_AD,
            reason = "EasyPrivacy",
            timestampMs = 1_750_000_005_000L,
            filterListName = "EasyPrivacy",
            blockReason = AdBlockReason.TRACKER,
            provenance = AdBlockProvenance(
                source = AdRuleSource.FILTER_LIST,
                sourceListId = "easylist_privacy",
                sourceListTitle = "EasyPrivacy",
                matchedRuleDomain = "tracker.example"
            )
        )

        composeRule.setContent {
            NetGateTheme(themeMode = ThemeMode.DARK, dynamicColor = false) {
                FilterLogEntryCard(
                    entry = entry,
                    onAllowTemporarily = { _, _ -> },
                    onAllowPermanently = {},
                    onBlockPermanently = {},
                    onReportFalsePositive = {},
                    onNotifyCopied = {}
                )
            }
        }

        composeRule.onNodeWithTag("filter_log_entry_42").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("filter_log_provenance_source_42").assertIsDisplayed()
        composeRule.onNodeWithTag("filter_log_provenance_completeness_42").assertIsDisplayed()
        composeRule.onNodeWithTag("filter_log_evidence_category_42").assertIsDisplayed()
        composeRule.onNodeWithTag("filter_log_explanation_42").assertIsDisplayed()
        composeRule.onNodeWithText("Source: Downloaded filter list").assertIsDisplayed()
    }

    @Test
    fun `dashboard shows provenance indicator for blocked domains`() {
        val analytics = AdAnalyticsSummary(
            totalRequests = 10,
            totalBlockedRequests = 3,
            topBlockedDomains = listOf(
                TopDomainStat(
                    domain = "ads.example.test",
                    hits = 3,
                    blockReason = AdBlockReason.ADS,
                    filterListName = "AdAway Mobile Ads",
                    provenance = AdBlockProvenance(
                        source = AdRuleSource.FILTER_LIST,
                        sourceListId = "adaway_hosts",
                        sourceListTitle = "AdAway Mobile Ads",
                        matchedRuleDomain = "ads.example.test"
                    )
                )
            )
        )

        composeRule.setContent {
            NetGateTheme(themeMode = ThemeMode.DARK, dynamicColor = false) {
                AdAnalyticsDashboardCard(analytics = analytics)
            }
        }

        composeRule.onNodeWithTag("blocked_activity_domain_provenance_0").assertIsDisplayed()
        composeRule.onNodeWithText("AdAway Mobile Ads").assertIsDisplayed()
    }
}
