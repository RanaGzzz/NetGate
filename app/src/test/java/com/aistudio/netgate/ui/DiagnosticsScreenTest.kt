package com.aistudio.netgate.ui

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import android.os.Looper
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.aistudio.netgate.R
import com.aistudio.netgate.diagnostics.DiagnosticEvidenceAvailability
import com.aistudio.netgate.diagnostics.DiagnosticEvidenceCompleteness
import com.aistudio.netgate.diagnostics.DiagnosticEvidenceEvent
import com.aistudio.netgate.diagnostics.DiagnosticEvidenceIntelligenceEngine
import com.aistudio.netgate.diagnostics.DiagnosticEvidenceSnapshot
import com.aistudio.netgate.diagnostics.DiagnosticEvidenceSource
import com.aistudio.netgate.diagnostics.DiagnosticEvidenceSourceSnapshot
import com.aistudio.netgate.diagnostics.DiagnosticEvidenceSummary
import com.aistudio.netgate.diagnostics.DiagnosticExceptionEvidence
import com.aistudio.netgate.diagnostics.DiagnosticDecision
import com.aistudio.netgate.diagnostics.DiagnosticEnforcementOutcome
import com.aistudio.netgate.diagnostics.DiagnosticPresentationPrivacy
import com.aistudio.netgate.data.model.AdBlockDiagnosticDecision
import com.aistudio.netgate.data.model.AdBlockDiagnosticEvent
import com.aistudio.netgate.data.model.AdBlockDiagnosticOrigin
import com.aistudio.netgate.data.model.AdBlockReason
import com.aistudio.netgate.service.AdBlockDiagnosticsHub
import com.aistudio.netgate.service.policy.PolicyDecisionEvidence
import com.aistudio.netgate.service.policy.PolicyExceptionEvidence
import com.aistudio.netgate.service.policy.PolicyExceptionKind
import com.aistudio.netgate.service.policy.PolicyStage
import com.aistudio.netgate.diagnostics.DiagnosticRecommendation
import com.aistudio.netgate.diagnostics.DiagnosticRecommendationCategory
import com.aistudio.netgate.diagnostics.DiagnosticRecommendationEngine
import com.aistudio.netgate.diagnostics.DiagnosticRecommendationEvidence
import com.aistudio.netgate.diagnostics.DiagnosticRecommendationId
import com.aistudio.netgate.diagnostics.DiagnosticRecommendationKind
import com.aistudio.netgate.diagnostics.DiagnosticRecommendationReport
import com.aistudio.netgate.diagnostics.DiagnosticRecommendationWithholdingReason
import com.aistudio.netgate.ui.theme.NetGateTheme
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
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
    fun `evidence intelligence section is visible`() {
        composeRule.setContent {
            NetGateTheme { ToolsContent() }
        }
        composeRule.onNodeWithTag("tools_tab_diagnostics").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("diagnostics_evidence_section").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("diagnostics_evidence_total").assertIsDisplayed()
        composeRule.onNodeWithTag("diagnostics_evidence_refresh_button").assertIsDisplayed()
    }

    @Test
    fun `evidence privacy notice is visible`() {
        composeRule.setContent {
            NetGateTheme { ToolsContent() }
        }
        composeRule.onNodeWithTag("tools_tab_diagnostics").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("diagnostics_evidence_privacy").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `evidence refresh button works`() {
        composeRule.setContent {
            NetGateTheme { ToolsContent() }
        }
        composeRule.onNodeWithTag("tools_tab_diagnostics").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("diagnostics_evidence_refresh_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("diagnostics_evidence_section").assertIsDisplayed()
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
    fun `evidence summary details render`() {
        composeRule.setContent {
            NetGateTheme { ToolsContent() }
        }
        composeRule.onNodeWithTag("tools_tab_diagnostics").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("diagnostics_evidence_summary_heading").assertExists()
        composeRule.onAllNodesWithTag("diagnostics_evidence_summary_detail")[0].assertExists()
    }

    @Test
    fun `evidence summary heading is localized`() {
        composeRule.setContent {
            NetGateTheme { ToolsContent() }
        }
        composeRule.onNodeWithTag("tools_tab_diagnostics").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Summary details").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `redundant aggregate count blocks are not rendered`() {
        composeRule.setContent {
            NetGateTheme { ToolsContent() }
        }
        composeRule.onNodeWithTag("tools_tab_diagnostics").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("diagnostics_evidence_decision_BLOCKED").assertDoesNotExist()
        composeRule.onNodeWithTag("diagnostics_evidence_enforcement_ENFORCEMENT_CONFIRMED").assertDoesNotExist()
        composeRule.onNodeWithTag("diagnostics_evidence_source_DNS").assertDoesNotExist()
        composeRule.onNodeWithTag("diagnostics_evidence_attributed").assertDoesNotExist()
        composeRule.onNodeWithTag("diagnostics_evidence_completeness_COMPLETE").assertDoesNotExist()
    }

    @Test
    fun `evidence sentinel does not appear in summary detail`() {
        val sentinelDomain = "SENTINEL_DOMAIN_123"
        val sentinelPackage = "SENTINEL_PACKAGE_456"
        val sentinelFilter = "SENTINEL_FILTER_789"
        val sentinelProvenance = "SENTINEL_PROVENANCE_012"
        val sentinelUrl = "https://SENTINEL_URL_345.example"
        val sentinelException = "SENTINEL_EXCEPTION_678"
        val sentinelRule = "SENTINEL_RULE_901"
        val vm = DiagnosticsEvidenceViewModel(snapshotBuilder = {
            DiagnosticEvidenceSnapshot(
                collectedAtMs = 12345L,
                sourceSnapshots = listOf(
                    DiagnosticEvidenceSourceSnapshot(
                        source = DiagnosticEvidenceSource.ADBLOCK,
                        availability = DiagnosticEvidenceAvailability.STRUCTURED_AVAILABLE,
                        events = listOf(
                            DiagnosticEvidenceEvent(
                                id = 1L,
                                timestampMs = 1000L,
                                source = DiagnosticEvidenceSource.ADBLOCK,
                                category = com.aistudio.netgate.data.model.DiagnosticEvidenceCategory.UNKNOWN_UNAVAILABLE,
                                domain = sentinelDomain,
                                decision = DiagnosticDecision.BLOCKED,
                                decisionSource = "source",
                                matchedRule = sentinelRule,
                                ruleListIdentity = sentinelFilter,
                                precedence = "first",
                                exception = sentinelException,
                                provenance = com.aistudio.netgate.data.model.AdBlockProvenance(
                                    source = com.aistudio.netgate.data.model.AdRuleSource.FILTER_LIST,
                                    sourceListId = sentinelProvenance,
                                    sourceListTitle = sentinelProvenance,
                                    matchedRuleDomain = sentinelRule,
                                    ruleIdentifier = sentinelProvenance
                                ),
                                completeness = DiagnosticEvidenceCompleteness.COMPLETE,
                                enforcementOutcome = DiagnosticEnforcementOutcome.BLOCK_DECISION_MADE,
                                appAttribution = com.aistudio.netgate.service.AppAttribution(
                                    uid = 1,
                                    type = com.aistudio.netgate.service.AppAttributionType.EXACT,
                                    packages = listOf(sentinelPackage),
                                    primaryPackage = sentinelPackage,
                                    resolved = true
                                ),
                                sourceDetails = mapOf("sourceUrl" to sentinelUrl)
                            )
                        ),
                        status = null,
                        collectionTimestampMs = 12345L,
                        collectionSucceeded = true
                    )
                )
            )
        })
        composeRule.setContent {
            NetGateTheme { DiagnosticsContent(evidenceViewModel = vm) }
        }
        waitForTag("diagnostics_evidence_summary_detail")
        val texts = textsOfTag("diagnostics_evidence_summary_detail")
        org.junit.Assert.assertTrue(texts.isNotEmpty())
        val allText = texts.joinToString(" ")
        listOf(
            sentinelDomain,
            sentinelPackage,
            sentinelFilter,
            sentinelProvenance,
            sentinelUrl,
            sentinelException,
            sentinelRule
        ).forEach { sentinel ->
            org.junit.Assert.assertFalse(allText.contains(sentinel))
        }
    }

    @Test
    fun `evidence loading state shows loading indicator and text`() {
        val started = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        val vm = DiagnosticsEvidenceViewModel(snapshotBuilder = {
            runBlocking {
                started.complete(Unit)
                release.await()
            }
            structuredSnapshot()
        })
        try {
            composeRule.setContent {
                NetGateTheme { DiagnosticsContent(evidenceViewModel = vm) }
            }
            waitForState { started.isCompleted && vm.state.value.isLoading }
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("diagnostics_evidence_loading").assertExists()
            composeRule.onNodeWithText("Collecting diagnostic evidence…").assertExists()
        } finally {
            release.complete(Unit)
        }
        composeRule.waitForIdle()
        waitForState { vm.state.value.hasData && !vm.state.value.isLoading }
    }

    @Test
    fun `evidence empty state shows zero total and empty limitation`() {
        val vm = DiagnosticsEvidenceViewModel(snapshotBuilder = { structuredSnapshot() })
        composeRule.setContent {
            NetGateTheme { DiagnosticsContent(evidenceViewModel = vm) }
        }
        waitForTag("diagnostics_evidence_total")
        org.junit.Assert.assertEquals(
            "Total observed event instances: 0",
            textOfTag("diagnostics_evidence_total")
        )
        val limitations = textsOfTag("diagnostics_evidence_limitation").joinToString(" ")
        org.junit.Assert.assertTrue(
            limitations.contains("No diagnostic activity was observed in this snapshot.")
        )
    }

    @Test
    fun `evidence unavailable state shows failed source and limitation`() {
        val vm = DiagnosticsEvidenceViewModel(snapshotBuilder = { failedSnapshot() })
        composeRule.setContent {
            NetGateTheme { DiagnosticsContent(evidenceViewModel = vm) }
        }
        waitForTag("diagnostics_evidence_total")
        composeRule.onNodeWithTag("diagnostics_evidence_failed_source_DNS").assertExists()
        org.junit.Assert.assertEquals(
            "Failed or unavailable source",
            textOfTag("diagnostics_evidence_failed_source_DNS")
        )
        val limitations = textsOfTag("diagnostics_evidence_limitation").joinToString(" ")
        org.junit.Assert.assertTrue(
            limitations.contains("Some source evidence is unavailable or incomplete.")
        )
    }

    @Test
    fun `evidence partial state shows incomplete limitation and partial count`() {
        val vm = DiagnosticsEvidenceViewModel(snapshotBuilder = {
            structuredSnapshot(events = listOf(partialEvent()))
        })
        composeRule.setContent {
            NetGateTheme { DiagnosticsContent(evidenceViewModel = vm) }
        }
        waitForTag("diagnostics_evidence_summary_detail")
        val details = textsOfTag("diagnostics_evidence_summary_detail").joinToString(" ")
        org.junit.Assert.assertTrue(details.contains("partial 1"))
        val limitations = textsOfTag("diagnostics_evidence_limitation").joinToString(" ")
        org.junit.Assert.assertTrue(limitations.contains("Some evidence is incomplete."))
    }

    @Test
    fun `evidence error state shows generic error and clears loading indicators`() {
        val vm = DiagnosticsEvidenceViewModel(snapshotBuilder = {
            throw IllegalStateException("boom")
        })
        composeRule.setContent {
            NetGateTheme { DiagnosticsContent(evidenceViewModel = vm) }
        }
        waitForState { !vm.state.value.isLoading && vm.state.value.error != null }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("diagnostics_evidence_error").assertExists()
        org.junit.Assert.assertEquals(
            "Unable to collect diagnostic evidence.",
            textOfTag("diagnostics_evidence_error")
        )
        composeRule.onNodeWithTag("diagnostics_evidence_loading").assertDoesNotExist()
        composeRule.onNodeWithTag("diagnostics_evidence_total").assertDoesNotExist()
        composeRule.onNodeWithTag("diagnostics_evidence_refresh_progress").assertDoesNotExist()
    }

    @Test
    fun `evidence summary null does not render summary heading or detail nodes`() {
        val snapshot = structuredSnapshot()
        val intelligence = DiagnosticEvidenceIntelligenceEngine.analyze(snapshot)
        val state = DiagnosticsEvidenceUiState(
            isLoading = false,
            isRefreshing = false,
            snapshot = snapshot,
            intelligence = intelligence,
            summary = null,
            error = null
        )
        composeRule.setContent {
            NetGateTheme { EvidenceIntelligenceSection(state = state, onRefresh = {}) }
        }
        composeRule.onNodeWithTag("diagnostics_evidence_total").assertExists()
        composeRule.onNodeWithTag("diagnostics_evidence_summary_heading").assertDoesNotExist()
        composeRule.onNodeWithTag("diagnostics_evidence_summary_detail").assertDoesNotExist()
    }

    @Test
    fun `evidence summary with empty details does not render summary heading or detail nodes`() {
        val snapshot = structuredSnapshot()
        val intelligence = DiagnosticEvidenceIntelligenceEngine.analyze(snapshot)
        val summary = DiagnosticEvidenceSummary(
            headline = "No diagnostic events observed.",
            timeRange = "Time range: unavailable (no valid event timestamps).",
            freshness = "Evidence collection timestamp: unavailable (invalid collection timestamp).",
            details = emptyList(),
            limitations = listOf("Counts reflect observed diagnostic evidence only.")
        )
        val state = DiagnosticsEvidenceUiState(
            isLoading = false,
            isRefreshing = false,
            snapshot = snapshot,
            intelligence = intelligence,
            summary = summary,
            error = null
        )
        composeRule.setContent {
            NetGateTheme { EvidenceIntelligenceSection(state = state, onRefresh = {}) }
        }
        composeRule.onNodeWithTag("diagnostics_evidence_total").assertExists()
        composeRule.onNodeWithTag("diagnostics_evidence_summary_heading").assertDoesNotExist()
        composeRule.onNodeWithTag("diagnostics_evidence_summary_detail").assertDoesNotExist()
        org.junit.Assert.assertTrue(textsOfTag("diagnostics_evidence_limitation").isNotEmpty())
    }

    @Test
    fun `evidence refresh keeps section visible`() {
        composeRule.setContent {
            NetGateTheme { ToolsContent() }
        }
        composeRule.onNodeWithTag("tools_tab_diagnostics").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("diagnostics_evidence_refresh_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("diagnostics_evidence_section").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `legacy exception is hidden in default and shown in detailed card lines`() {
        val ev = DiagnosticEvidenceEvent(
            id = 1L,
            timestampMs = 1L,
            source = DiagnosticEvidenceSource.DNS,
            category = com.aistudio.netgate.data.model.DiagnosticEvidenceCategory.UNKNOWN_UNAVAILABLE,
            exception = "SENTINEL_LEGACY_EXCEPTION"
        )
        val defaultLines = diagnosticExceptionLines(ev, DiagnosticPresentationPrivacy.DEFAULT)
        org.junit.Assert.assertTrue(defaultLines.none { it.contains("SENTINEL_LEGACY_EXCEPTION") })
        org.junit.Assert.assertTrue(defaultLines.any { it.contains("Exceptions recorded: 1") })
        val detailedLines = diagnosticExceptionLines(ev, DiagnosticPresentationPrivacy.DETAILED)
        org.junit.Assert.assertTrue(detailedLines.any { it.contains("SENTINEL_LEGACY_EXCEPTION") })
    }

    @Test
    fun `legacy exception card hides identifier in default and shows it in detailed`() {
        val sentinel = "SENTINEL_LEGACY_EXCEPTION"
        val ev = DiagnosticEvidenceEvent(
            id = 1L,
            timestampMs = 1L,
            source = DiagnosticEvidenceSource.DNS,
            category = com.aistudio.netgate.data.model.DiagnosticEvidenceCategory.UNKNOWN_UNAVAILABLE,
            exception = sentinel
        )
        val privacy = mutableStateOf(DiagnosticPresentationPrivacy.DEFAULT)
        composeRule.setContent {
            NetGateTheme { DiagnosticEventCard(ev, privacy.value) }
        }
        composeRule.waitForIdle()
        org.junit.Assert.assertTrue(
            composeRule.onAllNodesWithText(sentinel, substring = true)
                .fetchSemanticsNodes().isEmpty()
        )
        org.junit.Assert.assertTrue(
            composeRule.onAllNodesWithText("Exceptions recorded: 1", substring = true)
                .fetchSemanticsNodes().isNotEmpty()
        )
        composeRule.runOnIdle { privacy.value = DiagnosticPresentationPrivacy.DETAILED }
        composeRule.waitForIdle()
        org.junit.Assert.assertTrue(
            composeRule.onAllNodesWithText(sentinel, substring = true)
                .fetchSemanticsNodes().isNotEmpty()
        )
    }

    @Test
    fun `structured exception identifiers are default hidden and detailed visible`() {
        val sentinelDomain = "SENTINEL_STRUCTURED_EXCEPTION_DOMAIN"
        AdBlockDiagnosticsHub.clear()
        AdBlockDiagnosticsHub.recordEvent(
            AdBlockDiagnosticEvent(
                id = 501L,
                timestampMs = System.currentTimeMillis(),
                origin = AdBlockDiagnosticOrigin.DNS,
                domain = "safe.example.com",
                decision = AdBlockDiagnosticDecision.ALLOWED,
                blockReason = AdBlockReason.NONE,
                evidence = PolicyDecisionEvidence(
                    stage = PolicyStage.ADULT_CONTENT,
                    exceptions = listOf(
                        PolicyExceptionEvidence(
                            PolicyExceptionKind.ADULT_CONTENT_EXCEPTION,
                            sentinelDomain
                        )
                    )
                )
            )
        )
        try {
            composeRule.setContent {
                NetGateTheme { ToolsContent() }
            }
            composeRule.onNodeWithTag("tools_tab_diagnostics").performClick()
            composeRule.onNodeWithTag("diagnostics_details_DNS").performScrollTo().performClick()
            composeRule.onNodeWithTag("diagnostics_detail").assertIsDisplayed()
            composeRule.waitForIdle()
            val kindName = PolicyExceptionKind.ADULT_CONTENT_EXCEPTION.name
            org.junit.Assert.assertTrue(
                composeRule.onAllNodesWithText(sentinelDomain, substring = true)
                    .fetchSemanticsNodes().isEmpty()
            )
            org.junit.Assert.assertTrue(
                composeRule.onAllNodesWithText(kindName, substring = true)
                    .fetchSemanticsNodes().isEmpty()
            )
            composeRule.onAllNodesWithText("Exceptions recorded: 1", substring = true)[0].assertExists()

            composeRule.onNodeWithText("Show technical details").performScrollTo().performClick()
            composeRule.onNodeWithText("Reveal sensitive diagnostic details").performScrollTo().performClick()
            composeRule.waitForIdle()
            org.junit.Assert.assertTrue(
                composeRule.onAllNodesWithText(sentinelDomain, substring = true)
                    .fetchSemanticsNodes().isNotEmpty()
            )
            org.junit.Assert.assertTrue(
                composeRule.onAllNodesWithText(kindName, substring = true)
                    .fetchSemanticsNodes().isNotEmpty()
            )
        } finally {
            AdBlockDiagnosticsHub.clear()
        }
    }

    @Test
    fun `diagnostic event card hides app and matched rule sentinels by default`() {
        val sentinelPackage = "SENTINEL_CARD_APP_PACKAGE"
        val sentinelRule = "SENTINEL_CARD_MATCHED_RULE"
        val ev = DiagnosticEvidenceEvent(
            id = 1L,
            timestampMs = 1L,
            source = DiagnosticEvidenceSource.DNS,
            category = com.aistudio.netgate.data.model.DiagnosticEvidenceCategory.UNKNOWN_UNAVAILABLE,
            decision = DiagnosticDecision.BLOCKED,
            matchedRule = sentinelRule,
            enforcementOutcome = DiagnosticEnforcementOutcome.BLOCK_DECISION_MADE,
            appAttribution = com.aistudio.netgate.service.AppAttribution(
                uid = 1,
                type = com.aistudio.netgate.service.AppAttributionType.EXACT,
                packages = listOf(sentinelPackage),
                primaryPackage = sentinelPackage,
                resolved = true
            )
        )
        val privacy = mutableStateOf(DiagnosticPresentationPrivacy.DEFAULT)
        composeRule.setContent {
            NetGateTheme { DiagnosticEventCard(ev, privacy.value) }
        }
        composeRule.waitForIdle()
        org.junit.Assert.assertTrue(
            composeRule.onAllNodesWithText(sentinelPackage, substring = true)
                .fetchSemanticsNodes().isEmpty()
        )
        org.junit.Assert.assertTrue(
            composeRule.onAllNodesWithText(sentinelRule, substring = true)
                .fetchSemanticsNodes().isEmpty()
        )
        org.junit.Assert.assertTrue(
            composeRule.onAllNodesWithText("App: [redacted]", substring = true)
                .fetchSemanticsNodes().isNotEmpty()
        )
        org.junit.Assert.assertTrue(
            composeRule.onAllNodesWithText("Matched rule: [redacted]", substring = true)
                .fetchSemanticsNodes().isNotEmpty()
        )
        org.junit.Assert.assertTrue(
            composeRule.onAllNodesWithText("Decision: ${DiagnosticDecision.BLOCKED}", substring = true)
                .fetchSemanticsNodes().isNotEmpty()
        )
        org.junit.Assert.assertTrue(
            composeRule.onAllNodesWithText(
                "Enforcement: ${DiagnosticEnforcementOutcome.BLOCK_DECISION_MADE}",
                substring = true
            ).fetchSemanticsNodes().isNotEmpty()
        )
    }

    @Test
    fun `diagnostic event card reveals available app and rule details when detailed`() {
        val sentinelPackage = "SENTINEL_CARD_APP_PACKAGE_DETAILED"
        val sentinelRule = "SENTINEL_CARD_MATCHED_RULE_DETAILED"
        val ev = DiagnosticEvidenceEvent(
            id = 2L,
            timestampMs = 1L,
            source = DiagnosticEvidenceSource.DNS,
            category = com.aistudio.netgate.data.model.DiagnosticEvidenceCategory.UNKNOWN_UNAVAILABLE,
            decision = DiagnosticDecision.BLOCKED,
            matchedRule = sentinelRule,
            enforcementOutcome = DiagnosticEnforcementOutcome.BLOCK_DECISION_MADE,
            appAttribution = com.aistudio.netgate.service.AppAttribution(
                uid = 1,
                type = com.aistudio.netgate.service.AppAttributionType.EXACT,
                packages = listOf(sentinelPackage),
                primaryPackage = sentinelPackage,
                resolved = true
            )
        )
        val privacy = mutableStateOf(DiagnosticPresentationPrivacy.DEFAULT)
        composeRule.setContent {
            NetGateTheme { DiagnosticEventCard(ev, privacy.value) }
        }
        composeRule.waitForIdle()
        composeRule.runOnIdle { privacy.value = DiagnosticPresentationPrivacy.DETAILED }
        composeRule.waitForIdle()
        org.junit.Assert.assertTrue(
            composeRule.onAllNodesWithText(sentinelPackage, substring = true)
                .fetchSemanticsNodes().isNotEmpty()
        )
        org.junit.Assert.assertTrue(
            composeRule.onAllNodesWithText(sentinelRule, substring = true)
                .fetchSemanticsNodes().isNotEmpty()
        )
    }

    @Test
    fun `diagnostic event card keeps missing attribution safely represented`() {
        val sentinelPackage = "SENTINEL_MISSING_CARD_ATTRIBUTION_PACKAGE"
        val ev = DiagnosticEvidenceEvent(
            id = 3L,
            timestampMs = 1L,
            source = DiagnosticEvidenceSource.DNS,
            category = com.aistudio.netgate.data.model.DiagnosticEvidenceCategory.UNKNOWN_UNAVAILABLE,
            decision = DiagnosticDecision.BLOCKED,
            matchedRule = null,
            enforcementOutcome = DiagnosticEnforcementOutcome.BLOCK_DECISION_MADE,
            appAttribution = null,
            sourceDetails = mapOf("appPackage" to sentinelPackage)
        )
        val privacy = mutableStateOf(DiagnosticPresentationPrivacy.DEFAULT)
        composeRule.setContent {
            NetGateTheme { DiagnosticEventCard(ev, privacy.value) }
        }
        composeRule.waitForIdle()
        org.junit.Assert.assertTrue(
            composeRule.onAllNodesWithText(sentinelPackage, substring = true)
                .fetchSemanticsNodes().isEmpty()
        )
        org.junit.Assert.assertTrue(
            composeRule.onAllNodesWithText("App: unknown", substring = true)
                .fetchSemanticsNodes().isNotEmpty()
        )
        org.junit.Assert.assertTrue(
            composeRule.onAllNodesWithText("Matched rule: unavailable", substring = true)
                .fetchSemanticsNodes().isNotEmpty()
        )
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

    private fun recommendation(
        id: DiagnosticRecommendationId = DiagnosticRecommendationId.INCOMPLETE_STRUCTURED_EVIDENCE,
        category: DiagnosticRecommendationCategory = DiagnosticRecommendationCategory.EVIDENCE_QUALITY,
        kind: DiagnosticRecommendationKind =
            DiagnosticRecommendationKind.EVIDENCE_BACKED_INTERPRETATION,
        title: String = "Safe recommendation title",
        explanation: String = "Safe recommendation explanation",
        supportingEvidence: List<DiagnosticRecommendationEvidence> = listOf(
            DiagnosticRecommendationEvidence(
                source = null,
                observedCount = 1,
                denominatorCount = 2,
                description = "Aggregate evidence."
            )
        ),
        limitations: List<String> = listOf("Safe recommendation limitation."),
        requiresUserVerification: Boolean = false
    ): DiagnosticRecommendation =
        DiagnosticRecommendation(
            id = id,
            category = category,
            kind = kind,
            title = title,
            explanation = explanation,
            supportingEvidence = supportingEvidence,
            limitations = limitations,
            requiresUserVerification = requiresUserVerification
        )

    private fun reportOf(
        recommendations: List<DiagnosticRecommendation>,
        limitations: List<String> = listOf("Report limitation.")
    ): DiagnosticRecommendationReport =
        DiagnosticRecommendationReport(
            snapshotCollectedAtMs = 12345L,
            recommendations = recommendations,
            limitations = limitations
        )

    private fun recommendationsState(
        report: DiagnosticRecommendationReport? = null,
        recommendationsUnavailable: Boolean = false,
        isLoading: Boolean = false,
        isRefreshing: Boolean = false,
        error: String? = null
    ): DiagnosticsEvidenceUiState {
        val snapshot = structuredSnapshot()
        return DiagnosticsEvidenceUiState(
            isLoading = isLoading,
            isRefreshing = isRefreshing,
            snapshot = if (isLoading) null else snapshot,
            intelligence = if (isLoading) null else DiagnosticEvidenceIntelligenceEngine.analyze(snapshot),
            summary = null,
            recommendations = report,
            recommendationsUnavailable = recommendationsUnavailable,
            error = error
        )
    }

    @Test
    fun `recommendations render all four kinds and all categories`() {
        val report = reportOf(
            listOf(
                recommendation(
                    id = DiagnosticRecommendationId.SOURCE_COLLECTION_FAILED,
                    category = DiagnosticRecommendationCategory.SOURCE_HEALTH,
                    kind = DiagnosticRecommendationKind.CONFIRMED_OBSERVATION,
                    title = "Confirmed title"
                ),
                recommendation(
                    id = DiagnosticRecommendationId.INCOMPLETE_STRUCTURED_EVIDENCE,
                    category = DiagnosticRecommendationCategory.EVIDENCE_QUALITY,
                    kind = DiagnosticRecommendationKind.EVIDENCE_BACKED_INTERPRETATION
                ),
                recommendation(
                    id = DiagnosticRecommendationId.ENFORCEMENT_OUTCOMES_NOT_CONFIRMED,
                    category = DiagnosticRecommendationCategory.ENFORCEMENT_VERIFICATION,
                    kind = DiagnosticRecommendationKind.USER_VERIFICATION_SUGGESTION,
                    requiresUserVerification = true
                ),
                recommendation(
                    id = DiagnosticRecommendationId.INSUFFICIENT_STRUCTURED_EVIDENCE,
                    category = DiagnosticRecommendationCategory.COVERAGE,
                    kind = DiagnosticRecommendationKind.INSUFFICIENT_EVIDENCE
                ),
                recommendation(
                    id = DiagnosticRecommendationId.UNKNOWN_ATTRIBUTION_OR_RULE_INFORMATION,
                    category = DiagnosticRecommendationCategory.ATTRIBUTION_QUALITY,
                    kind = DiagnosticRecommendationKind.EVIDENCE_BACKED_INTERPRETATION
                )
            )
        )
        composeRule.setContent {
            NetGateTheme {
                DiagnosticRecommendationsSection(state = recommendationsState(report = report))
            }
        }
        DiagnosticRecommendationKind.entries.forEach { kind ->
            org.junit.Assert.assertTrue(
                "Missing kind node: ${kind.name}",
                composeRule.onAllNodesWithTag("diagnostics_recommendation_kind_${kind.name}")
                    .fetchSemanticsNodes().isNotEmpty()
            )
        }
        listOf(
            "Confirmed observation",
            "Evidence-backed interpretation",
            "User verification suggestion",
            "Insufficient evidence",
            "Category: Source health",
            "Category: Evidence quality",
            "Category: Enforcement verification",
            "Category: Coverage",
            "Category: Attribution quality",
            "User verification suggested."
        ).forEach { label ->
            org.junit.Assert.assertTrue(
                "Missing label: $label",
                composeRule.onAllNodesWithText(label).fetchSemanticsNodes().isNotEmpty()
            )
        }
        composeRule.onNodeWithTag("diagnostics_recommendations_title").assertExists()
        composeRule.onNodeWithTag("diagnostics_recommendations_read_only").assertExists()
        DiagnosticRecommendationKind.entries.forEach { kind ->
            org.junit.Assert.assertTrue(
                "Kind enum leaked: ${kind.name}",
                composeRule.onAllNodesWithText(kind.name, substring = true)
                    .fetchSemanticsNodes().isEmpty()
            )
        }
        DiagnosticRecommendationCategory.entries.forEach { category ->
            org.junit.Assert.assertTrue(
                "Category enum leaked: ${category.name}",
                composeRule.onAllNodesWithText(category.name, substring = true)
                    .fetchSemanticsNodes().isEmpty()
            )
        }
        DiagnosticRecommendationId.entries.forEach { id ->
            org.junit.Assert.assertTrue(
                "ID enum leaked: ${id.name}",
                composeRule.onAllNodesWithText(id.name, substring = true)
                    .fetchSemanticsNodes().isEmpty()
            )
        }
    }

    @Test
    fun `every recommendation id renders localized title and explanation`() {
        val rawTitle = "RAW_ENGINE_TITLE_SENTINEL"
        val rawExplanation = "RAW_ENGINE_EXPLANATION_SENTINEL"
        val expectedTitles = mapOf(
            DiagnosticRecommendationId.SOURCE_COLLECTION_FAILED to
                "Source collection did not complete",
            DiagnosticRecommendationId.INCOMPLETE_STRUCTURED_EVIDENCE to
                "Structured evidence is incomplete",
            DiagnosticRecommendationId.ENFORCEMENT_OUTCOMES_NOT_CONFIRMED to
                "Enforcement is not confirmed in this snapshot",
            DiagnosticRecommendationId.INSUFFICIENT_STRUCTURED_EVIDENCE to
                "Structured evidence is insufficient",
            DiagnosticRecommendationId.UNKNOWN_ATTRIBUTION_OR_RULE_INFORMATION to
                "App attribution or rule information is incomplete"
        )
        val expectedExplanationPrefixes = mapOf(
            DiagnosticRecommendationId.SOURCE_COLLECTION_FAILED to
                "Some diagnostic sources did not complete collection",
            DiagnosticRecommendationId.INCOMPLETE_STRUCTURED_EVIDENCE to
                "Some structured events have partial or unknown completeness.",
            DiagnosticRecommendationId.ENFORCEMENT_OUTCOMES_NOT_CONFIRMED to
                "Some events in this snapshot do not have confirmed enforcement.",
            DiagnosticRecommendationId.INSUFFICIENT_STRUCTURED_EVIDENCE to
                "This snapshot does not contain enough structured diagnostic evidence",
            DiagnosticRecommendationId.UNKNOWN_ATTRIBUTION_OR_RULE_INFORMATION to
                "Some structured events have unknown app attribution"
        )
        org.junit.Assert.assertEquals(
            DiagnosticRecommendationId.entries.toSet(),
            expectedTitles.keys
        )
        org.junit.Assert.assertEquals(
            DiagnosticRecommendationId.entries.toSet(),
            expectedExplanationPrefixes.keys
        )
        val report = reportOf(
            recommendations = DiagnosticRecommendationId.entries.map { id ->
                recommendation(id = id, title = rawTitle, explanation = rawExplanation)
            }
        )
        composeRule.setContent {
            NetGateTheme {
                DiagnosticRecommendationsSection(state = recommendationsState(report = report))
            }
        }
        val expectedTitleResources = mapOf(
            DiagnosticRecommendationId.SOURCE_COLLECTION_FAILED to
                R.string.diagnostics_recommendation_title_source_collection_failed,
            DiagnosticRecommendationId.INCOMPLETE_STRUCTURED_EVIDENCE to
                R.string.diagnostics_recommendation_title_incomplete_structured_evidence,
            DiagnosticRecommendationId.ENFORCEMENT_OUTCOMES_NOT_CONFIRMED to
                R.string.diagnostics_recommendation_title_enforcement_outcomes_not_confirmed,
            DiagnosticRecommendationId.INSUFFICIENT_STRUCTURED_EVIDENCE to
                R.string.diagnostics_recommendation_title_insufficient_structured_evidence,
            DiagnosticRecommendationId.UNKNOWN_ATTRIBUTION_OR_RULE_INFORMATION to
                R.string.diagnostics_recommendation_title_unknown_attribution_or_rule_information
        )
        val expectedExplanationResources = mapOf(
            DiagnosticRecommendationId.SOURCE_COLLECTION_FAILED to
                R.string.diagnostics_recommendation_explanation_source_collection_failed,
            DiagnosticRecommendationId.INCOMPLETE_STRUCTURED_EVIDENCE to
                R.string.diagnostics_recommendation_explanation_incomplete_structured_evidence,
            DiagnosticRecommendationId.ENFORCEMENT_OUTCOMES_NOT_CONFIRMED to
                R.string.diagnostics_recommendation_explanation_enforcement_outcomes_not_confirmed,
            DiagnosticRecommendationId.INSUFFICIENT_STRUCTURED_EVIDENCE to
                R.string.diagnostics_recommendation_explanation_insufficient_structured_evidence,
            DiagnosticRecommendationId.UNKNOWN_ATTRIBUTION_OR_RULE_INFORMATION to
                R.string.diagnostics_recommendation_explanation_unknown_attribution_or_rule_information
        )
        org.junit.Assert.assertEquals(
            DiagnosticRecommendationId.entries.toSet(),
            expectedTitleResources.keys
        )
        org.junit.Assert.assertEquals(
            DiagnosticRecommendationId.entries.toSet(),
            expectedExplanationResources.keys
        )
        DiagnosticRecommendationId.entries.forEach { id ->
            org.junit.Assert.assertEquals(
                expectedTitleResources[id],
                recommendationTitleResource(id)
            )
            org.junit.Assert.assertEquals(
                expectedExplanationResources[id],
                recommendationExplanationResource(id)
            )
        }
        val titles = textsOfTag("diagnostics_recommendation_title")
        org.junit.Assert.assertEquals(expectedTitles.size, titles.size)
        expectedTitles.values.forEach { title ->
            org.junit.Assert.assertTrue("Missing title: $title", titles.contains(title))
        }
        val explanations = textsOfTag("diagnostics_recommendation_explanation")
        org.junit.Assert.assertEquals(expectedExplanationPrefixes.size, explanations.size)
        expectedExplanationPrefixes.values.forEach { prefix ->
            org.junit.Assert.assertTrue(
                "Missing explanation prefix: $prefix",
                explanations.any { it.startsWith(prefix) }
            )
        }
        titles.forEach { org.junit.Assert.assertFalse(it.contains(rawTitle)) }
        explanations.forEach { org.junit.Assert.assertFalse(it.contains(rawExplanation)) }
    }

    @Test
    fun `recommendations render supporting aggregate evidence and multiple limitations`() {
        val report = reportOf(
            recommendations = listOf(
                recommendation(
                    supportingEvidence = listOf(
                        DiagnosticRecommendationEvidence(
                            source = DiagnosticEvidenceSource.ADBLOCK,
                            observedCount = 1,
                            denominatorCount = 2,
                            description = "Events with confirmed enforcement."
                        ),
                        DiagnosticRecommendationEvidence(
                            source = null,
                            observedCount = 3,
                            denominatorCount = null,
                            description = "Structured events observed."
                        )
                    ),
                    limitations = listOf(
                        "Unconfirmed enforcement is an evidence gap and does not show that protection failed.",
                        "Incomplete fields do not prove that a rule failed or that protection is absent."
                    )
                )
            ),
            limitations = listOf(
                "Recommendations reflect observed diagnostic evidence only.",
                "Missing evidence is not proof that protection failed or that no activity occurred."
            )
        )
        composeRule.setContent {
            NetGateTheme {
                DiagnosticRecommendationsSection(state = recommendationsState(report = report))
            }
        }
        val evidenceItems = textsOfTag("diagnostics_recommendation_evidence_item")
        org.junit.Assert.assertEquals(2, evidenceItems.size)
        org.junit.Assert.assertTrue(evidenceItems[0].contains("Events with confirmed enforcement."))
        org.junit.Assert.assertTrue(evidenceItems[0].contains("Observed 1 of 2."))
        org.junit.Assert.assertTrue(evidenceItems[0].contains("Source: Ad Block."))
        org.junit.Assert.assertTrue(evidenceItems[1].contains("Structured events observed."))
        org.junit.Assert.assertTrue(evidenceItems[1].contains("Observed 3."))
        val recommendationLimitations = textsOfTag("diagnostics_recommendation_limitation")
        org.junit.Assert.assertEquals(2, recommendationLimitations.size)
        org.junit.Assert.assertTrue(
            recommendationLimitations.joinToString(" ")
                .contains("Unconfirmed enforcement is an evidence gap")
        )
        val reportLimitations = textsOfTag("diagnostics_recommendations_report_limitation")
        org.junit.Assert.assertEquals(2, reportLimitations.size)
        org.junit.Assert.assertTrue(
            reportLimitations.joinToString(" ").contains("Missing evidence is not proof")
        )
    }

    @Test
    fun `empty recommendation report shows empty state and report limitations`() {
        val report = reportOf(
            emptyList(),
            limitations = listOf("Recommendations reflect observed diagnostic evidence only.")
        )
        composeRule.setContent {
            NetGateTheme {
                DiagnosticRecommendationsSection(state = recommendationsState(report = report))
            }
        }
        composeRule.onNodeWithTag("diagnostics_recommendations_empty").assertExists()
        composeRule.onNodeWithTag("diagnostics_recommendations_withheld").assertDoesNotExist()
        composeRule.onNodeWithTag("diagnostics_recommendations_unavailable").assertDoesNotExist()
        org.junit.Assert.assertTrue(
            textsOfTag("diagnostics_recommendations_report_limitation")
                .any { it.contains("Recommendations reflect observed diagnostic evidence only.") }
        )
        org.junit.Assert.assertTrue(
            textOfTag("diagnostics_recommendations_empty")
                .contains("does not prove that protection is working")
        )
    }

    @Test
    fun `unavailable recommendations show unavailable state`() {
        composeRule.setContent {
            NetGateTheme {
                DiagnosticRecommendationsSection(
                    state = recommendationsState(
                        report = null,
                        recommendationsUnavailable = true
                    )
                )
            }
        }
        composeRule.onNodeWithTag("diagnostics_recommendations_unavailable").assertExists()
        composeRule.onNodeWithTag("diagnostics_recommendations_empty").assertDoesNotExist()
        composeRule.onNodeWithTag("diagnostics_recommendations_section").assertIsDisplayed()
    }

    @Test
    fun `withheld recommendations show withheld state and limitations`() {
        val report = DiagnosticRecommendationEngine.generate(
            structuredSnapshot(collectedAtMs = 0L)
        )
        composeRule.setContent {
            NetGateTheme {
                DiagnosticRecommendationsSection(state = recommendationsState(report = report))
            }
        }
        composeRule.onNodeWithTag("diagnostics_recommendations_withheld").assertExists()
        composeRule.onNodeWithTag("diagnostics_recommendations_empty").assertDoesNotExist()
        org.junit.Assert.assertEquals(
            "Recommendations were withheld because the snapshot collection timestamp is invalid.",
            textOfTag("diagnostics_recommendations_withheld")
        )
        val limitations = textsOfTag("diagnostics_recommendations_report_limitation").joinToString(" ")
        org.junit.Assert.assertTrue(limitations.contains("withheld"))
    }

    @Test
    fun `withheld counters report shows counters withholding message`() {
        val report = DiagnosticRecommendationReport(
            snapshotCollectedAtMs = 12345L,
            recommendations = emptyList(),
            limitations = listOf(
                "Evidence counters are internally inconsistent; recommendations were withheld.",
                "Recommendations reflect observed diagnostic evidence only."
            ),
            withholdingReason = DiagnosticRecommendationWithholdingReason.INCONSISTENT_COUNTERS
        )
        composeRule.setContent {
            NetGateTheme {
                DiagnosticRecommendationsSection(state = recommendationsState(report = report))
            }
        }
        composeRule.onNodeWithTag("diagnostics_recommendations_withheld").assertExists()
        composeRule.onNodeWithTag("diagnostics_recommendations_empty").assertDoesNotExist()
        val withheldText = textOfTag("diagnostics_recommendations_withheld")
        org.junit.Assert.assertTrue(withheldText.contains("evidence counters are inconsistent"))
        org.junit.Assert.assertFalse(withheldText.contains("timestamp"))
        val limitations = textsOfTag("diagnostics_recommendations_report_limitation").joinToString(" ")
        org.junit.Assert.assertTrue(limitations.contains("Evidence counters are internally inconsistent"))
        org.junit.Assert.assertTrue(limitations.contains("Recommendations reflect observed diagnostic evidence only."))
    }

    @Test
    fun `every source has a localized label and unknown source falls back`() {
        val expected = mapOf(
            DiagnosticEvidenceSource.ADBLOCK to R.string.diagnostics_source_label_adblock,
            DiagnosticEvidenceSource.DNS to R.string.diagnostics_source_label_dns,
            DiagnosticEvidenceSource.FIREWALL to R.string.diagnostics_source_label_firewall,
            DiagnosticEvidenceSource.SNI to R.string.diagnostics_source_label_sni,
            DiagnosticEvidenceSource.VPN to R.string.diagnostics_source_label_vpn,
            DiagnosticEvidenceSource.DPI to R.string.diagnostics_source_label_dpi,
            DiagnosticEvidenceSource.HOTSPOT to R.string.diagnostics_source_label_hotspot
        )
        org.junit.Assert.assertEquals(
            DiagnosticEvidenceSource.entries.toSet(),
            expected.keys
        )
        expected.forEach { (source, resource) ->
            org.junit.Assert.assertEquals(resource, sourceLabelResource(source))
            org.junit.Assert.assertNotEquals(
                R.string.diagnostics_source_label_unknown,
                sourceLabelResource(source)
            )
        }
        org.junit.Assert.assertEquals(
            R.string.diagnostics_source_label_unknown,
            sourceLabelResource(null)
        )

        composeRule.setContent {
            NetGateTheme { ToolsContent() }
        }
        composeRule.onNodeWithTag("tools_tab_diagnostics").performClick()
        composeRule.waitForIdle()
        waitForTag("diagnostics_recommendations_section")
        listOf("ADBLOCK", "FIREWALL", "HOTSPOT").forEach { enumName ->
            org.junit.Assert.assertTrue(
                "Source enum leaked: $enumName",
                composeRule.onAllNodesWithText(enumName, substring = true)
                    .fetchSemanticsNodes().isEmpty()
            )
        }
        listOf("Ad Block", "Firewall", "Hotspot").forEach { label ->
            org.junit.Assert.assertTrue(
                "Missing source label: $label",
                composeRule.onAllNodesWithText(label, substring = true)
                    .fetchSemanticsNodes().isNotEmpty()
            )
        }
        org.junit.Assert.assertTrue(
            composeRule.onAllNodesWithText("Unknown source", substring = true)
                .fetchSemanticsNodes().isEmpty()
        )
    }

    @Test
    fun `recommendations loading state shows loading indicator`() {
        composeRule.setContent {
            NetGateTheme {
                DiagnosticRecommendationsSection(
                    state = recommendationsState(report = null, isLoading = true)
                )
            }
        }
        composeRule.onNodeWithTag("diagnostics_recommendations_loading").assertExists()
        composeRule.onNodeWithTag("diagnostics_recommendations_loading_indicator").assertExists()
        composeRule.onNodeWithTag("diagnostics_recommendations_unavailable").assertDoesNotExist()
    }

    @Test
    fun `recommendations refreshing state keeps existing recommendations visible`() {
        val report = reportOf(
            limitations = listOf("Report limitation."),
            recommendations = listOf(
                recommendation(id = DiagnosticRecommendationId.INCOMPLETE_STRUCTURED_EVIDENCE)
            )
        )
        composeRule.setContent {
            NetGateTheme {
                DiagnosticRecommendationsSection(
                    state = recommendationsState(report = report, isRefreshing = true)
                )
            }
        }
        composeRule.onNodeWithTag("diagnostics_recommendations_refreshing").assertExists()
        composeRule.onNodeWithTag(
            "diagnostics_recommendation_${DiagnosticRecommendationId.INCOMPLETE_STRUCTURED_EVIDENCE.name}"
        ).assertExists()
    }

    @Test
    fun `failed refresh retains previous recommendations without unavailable state`() {
        val report = reportOf(
            recommendations = listOf(
                recommendation(id = DiagnosticRecommendationId.SOURCE_COLLECTION_FAILED)
            )
        )
        composeRule.setContent {
            NetGateTheme {
                DiagnosticRecommendationsSection(
                    state = recommendationsState(
                        report = report,
                        error = "Diagnostic evidence collection failed."
                    )
                )
            }
        }
        composeRule.onNodeWithTag("diagnostics_recommendations_refresh_failed").assertExists()
        composeRule.onNodeWithTag(
            "diagnostics_recommendation_${DiagnosticRecommendationId.SOURCE_COLLECTION_FAILED.name}"
        ).assertExists()
        composeRule.onNodeWithTag("diagnostics_recommendations_unavailable").assertDoesNotExist()
    }

    @Test
    fun `recommendation privacy sentinels do not appear in UI or state`() {
        val sentinels = listOf(
            "SENTINEL_DOMAIN_123",
            "SENTINEL_PACKAGE_456",
            "SENTINEL_FILTER_789",
            "SENTINEL_PROVENANCE_012",
            "https://SENTINEL_URL_345.example",
            "SENTINEL_EXCEPTION_678",
            "SENTINEL_RULE_901"
        )
        val vm = DiagnosticsEvidenceViewModel(snapshotBuilder = {
            DiagnosticEvidenceSnapshot(
                collectedAtMs = 12345L,
                sourceSnapshots = listOf(
                    DiagnosticEvidenceSourceSnapshot(
                        source = DiagnosticEvidenceSource.ADBLOCK,
                        availability = DiagnosticEvidenceAvailability.STRUCTURED_AVAILABLE,
                        events = listOf(
                            DiagnosticEvidenceEvent(
                                id = 1L,
                                timestampMs = 1000L,
                                source = DiagnosticEvidenceSource.ADBLOCK,
                                category = com.aistudio.netgate.data.model.DiagnosticEvidenceCategory.UNKNOWN_UNAVAILABLE,
                                domain = sentinels[0],
                                decision = DiagnosticDecision.BLOCKED,
                                decisionSource = "source",
                                matchedRule = sentinels[6],
                                ruleListIdentity = sentinels[2],
                                precedence = "first",
                                exception = sentinels[5],
                                provenance = com.aistudio.netgate.data.model.AdBlockProvenance(
                                    source = com.aistudio.netgate.data.model.AdRuleSource.FILTER_LIST,
                                    sourceListId = sentinels[3],
                                    sourceListTitle = sentinels[3],
                                    matchedRuleDomain = sentinels[6],
                                    ruleIdentifier = sentinels[3]
                                ),
                                completeness = DiagnosticEvidenceCompleteness.PARTIAL,
                                enforcementOutcome = DiagnosticEnforcementOutcome.BLOCK_DECISION_MADE,
                                appAttribution = com.aistudio.netgate.service.AppAttribution(
                                    uid = 1,
                                    type = com.aistudio.netgate.service.AppAttributionType.EXACT,
                                    packages = listOf(sentinels[1]),
                                    primaryPackage = sentinels[1],
                                    resolved = true
                                ),
                                sourceDetails = mapOf("sourceUrl" to sentinels[4])
                            )
                        ),
                        status = null,
                        collectionTimestampMs = 12345L,
                        collectionSucceeded = true
                    )
                )
            )
        })
        composeRule.setContent {
            NetGateTheme { DiagnosticsContent(evidenceViewModel = vm) }
        }
        waitForTag("diagnostics_recommendations_section")
        waitForTag(
            "diagnostics_recommendation_${DiagnosticRecommendationId.INCOMPLETE_STRUCTURED_EVIDENCE.name}"
        )
        composeRule.waitForIdle()
        val state = vm.state.value
        val recommendationText = buildString {
            append(state.recommendations.toString()).append(' ')
            append(state.recommendationsUnavailable).append(' ')
            state.recommendations?.recommendations?.forEach { recommendation ->
                append(recommendation.title).append(' ')
                append(recommendation.explanation).append(' ')
                append(recommendation.limitations.joinToString(" ")).append(' ')
                recommendation.supportingEvidence.forEach { evidence ->
                    append(evidence.description).append(' ')
                    append(evidence.source).append(' ')
                }
            }
        }
        sentinels.forEach { sentinel ->
            org.junit.Assert.assertFalse(
                "State leaked: $sentinel",
                recommendationText.contains(sentinel)
            )
            org.junit.Assert.assertTrue(
                "UI leaked: $sentinel",
                composeRule.onAllNodesWithText(sentinel, substring = true)
                    .fetchSemanticsNodes().isEmpty()
            )
        }
        org.junit.Assert.assertFalse(state.recommendations?.recommendations?.isEmpty() ?: true)
    }

    @Test
    fun `partial evidence recommendations render through real view model pipeline`() {
        val vm = DiagnosticsEvidenceViewModel(
            snapshotBuilder = { structuredSnapshot(events = listOf(partialEvent())) }
        )
        composeRule.setContent {
            NetGateTheme { DiagnosticsContent(evidenceViewModel = vm) }
        }
        waitForTag(
            "diagnostics_recommendation_${DiagnosticRecommendationId.INCOMPLETE_STRUCTURED_EVIDENCE.name}"
        )
        val titles = textsOfTag("diagnostics_recommendation_title")
        org.junit.Assert.assertTrue(
            titles.contains("Structured evidence is incomplete")
        )
        val categories = textsOfTag("diagnostics_recommendation_category")
        org.junit.Assert.assertTrue(categories.contains("Category: Evidence quality"))
        val evidenceItems = textsOfTag("diagnostics_recommendation_evidence_item")
        org.junit.Assert.assertTrue(
            evidenceItems.any { it.contains("Structured events with partial completeness.") && it.contains("Observed 1 of 1.") }
        )
        val limitations = textsOfTag("diagnostics_recommendation_limitation").joinToString(" ")
        org.junit.Assert.assertTrue(
            limitations.contains("Incomplete fields do not prove that a rule failed or that protection is absent.")
        )
        org.junit.Assert.assertTrue(
            evidenceItems.none { it.contains("example.com") }
        )
    }

    @Test
    fun `recommendation failure keeps evidence visible and shows unavailable`() {
        val sentinel = "SENTINEL_ENGINE_EXCEPTION"
        val vm = DiagnosticsEvidenceViewModel(
            snapshotBuilder = { structuredSnapshot(events = listOf(partialEvent())) },
            recommendationGenerator = { _, _ -> throw IllegalStateException(sentinel) }
        )
        composeRule.setContent {
            NetGateTheme { DiagnosticsContent(evidenceViewModel = vm) }
        }
        waitForTag("diagnostics_recommendations_unavailable")
        waitForTag("diagnostics_evidence_total")
        org.junit.Assert.assertEquals(
            "Total observed event instances: 1",
            textOfTag("diagnostics_evidence_total")
        )
        composeRule.onNodeWithTag("diagnostics_recommendations_unavailable").assertExists()
        composeRule.onNodeWithTag("diagnostics_recommendations_empty").assertDoesNotExist()
        org.junit.Assert.assertTrue(
            composeRule.onAllNodesWithText(sentinel, substring = true)
                .fetchSemanticsNodes().isEmpty()
        )
    }

    @Test
    fun `long localized recommendation explanation renders in full`() {
        val longExplanation = "Some events in this snapshot do not have confirmed enforcement. " +
            "A rule match or block decision is not proof that enforcement occurred; only a " +
            "confirmed enforcement outcome shows observed enforcement."
        val report = reportOf(
            recommendations = listOf(
                recommendation(
                    id = DiagnosticRecommendationId.ENFORCEMENT_OUTCOMES_NOT_CONFIRMED,
                    explanation = "RAW_ENGINE_LONG_EXPLANATION_SENTINEL"
                )
            )
        )
        composeRule.setContent {
            NetGateTheme {
                DiagnosticRecommendationsSection(state = recommendationsState(report = report))
            }
        }
        val explanations = textsOfTag("diagnostics_recommendation_explanation")
        org.junit.Assert.assertEquals(listOf(longExplanation), explanations)
        org.junit.Assert.assertTrue(
            composeRule.onAllNodesWithText("RAW_ENGINE_LONG_EXPLANATION_SENTINEL", substring = true)
                .fetchSemanticsNodes().isEmpty()
        )
    }

    private fun structuredSnapshot(
        events: List<DiagnosticEvidenceEvent> = emptyList(),
        collectedAtMs: Long = 12345L
    ): DiagnosticEvidenceSnapshot =
        DiagnosticEvidenceSnapshot(
            collectedAtMs = collectedAtMs,
            sourceSnapshots = listOf(
                DiagnosticEvidenceSourceSnapshot(
                    source = DiagnosticEvidenceSource.ADBLOCK,
                    availability = DiagnosticEvidenceAvailability.STRUCTURED_AVAILABLE,
                    events = events,
                    status = null,
                    collectionTimestampMs = collectedAtMs,
                    collectionSucceeded = true
                )
            )
        )

    private fun failedSnapshot(): DiagnosticEvidenceSnapshot =
        DiagnosticEvidenceSnapshot(
            collectedAtMs = 12345L,
            sourceSnapshots = listOf(
                DiagnosticEvidenceSourceSnapshot(
                    source = DiagnosticEvidenceSource.DNS,
                    availability = DiagnosticEvidenceAvailability.UNKNOWN_OR_FAILED,
                    events = emptyList(),
                    status = null,
                    collectionTimestampMs = 12345L,
                    collectionSucceeded = false
                )
            )
        )

    private fun partialEvent(): DiagnosticEvidenceEvent =
        DiagnosticEvidenceEvent(
            id = 1L,
            timestampMs = 1000L,
            source = DiagnosticEvidenceSource.ADBLOCK,
            category = com.aistudio.netgate.data.model.DiagnosticEvidenceCategory.UNKNOWN_UNAVAILABLE,
            domain = "example.com",
            decision = DiagnosticDecision.BLOCKED,
            ruleListIdentity = "",
            provenance = com.aistudio.netgate.data.model.AdBlockProvenance(
                source = com.aistudio.netgate.data.model.AdRuleSource.UNKNOWN
            ),
            completeness = DiagnosticEvidenceCompleteness.PARTIAL,
            enforcementOutcome = DiagnosticEnforcementOutcome.BLOCK_DECISION_MADE
        )

    private fun waitForState(timeoutMs: Long = 10_000L, condition: () -> Boolean) {
        composeRule.waitUntil(timeoutMs) {
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            condition()
        }
    }

    private fun waitForTag(tag: String, timeoutMs: Long = 10_000L) {
        waitForState(timeoutMs) {
            composeRule.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.waitForIdle()
    }

    private fun textsOfTag(tag: String): List<String> =
        composeRule.onAllNodesWithTag(tag).fetchSemanticsNodes().map { node ->
            node.config[SemanticsProperties.Text].joinToString(" ") { it.text }
        }

    private fun textOfTag(tag: String): String =
        composeRule.onNodeWithTag(tag).fetchSemanticsNode()
            .config[SemanticsProperties.Text].joinToString(" ") { it.text }
}