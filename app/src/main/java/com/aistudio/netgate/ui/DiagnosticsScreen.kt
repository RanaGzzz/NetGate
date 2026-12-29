package com.aistudio.netgate.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import android.content.Intent
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.aistudio.netgate.R
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.aistudio.netgate.diagnostics.DiagnosticCorrelationEngine
import com.aistudio.netgate.diagnostics.DiagnosticDecisionTimelineBuilder
import com.aistudio.netgate.diagnostics.DiagnosticExportFileManager
import com.aistudio.netgate.diagnostics.DiagnosticExportPrivacyProfile
import com.aistudio.netgate.diagnostics.DiagnosticPresentationPrivacy
import com.aistudio.netgate.diagnostics.DiagnosticPresentationRedactor
import com.aistudio.netgate.diagnostics.DiagnosticExportRedactor
import com.aistudio.netgate.diagnostics.DiagnosticCorrelationKind
import com.aistudio.netgate.diagnostics.DiagnosticEvidenceAvailability
import com.aistudio.netgate.diagnostics.DiagnosticEvidenceCompleteness
import com.aistudio.netgate.diagnostics.DiagnosticEvidenceSource
import com.aistudio.netgate.diagnostics.DiagnosticDecision
import com.aistudio.netgate.diagnostics.DiagnosticEnforcementOutcome
import com.aistudio.netgate.diagnostics.DiagnosticEvidenceEvent
import com.aistudio.netgate.diagnostics.DiagnosticPolicyExplainer
import com.aistudio.netgate.diagnostics.DiagnosticRecommendation
import com.aistudio.netgate.diagnostics.DiagnosticRecommendationCategory
import com.aistudio.netgate.diagnostics.DiagnosticRecommendationId
import com.aistudio.netgate.diagnostics.DiagnosticRecommendationKind
import com.aistudio.netgate.diagnostics.DiagnosticRecommendationWithholdingReason
import com.aistudio.netgate.diagnostics.DiagnosticSourceAdapters
import androidx.annotation.StringRes
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun DiagnosticsContent(
    modifier: Modifier = Modifier,
    onOpenFeature: (DiagnosticEvidenceSource) -> Unit = {},
    evidenceViewModel: DiagnosticsEvidenceViewModel = viewModel()
) {
    var selected by remember { mutableStateOf<DiagnosticEvidenceSource?>(null) }
    if (selected == null) {
        DiagnosticsOverview(
            modifier = modifier,
            onOpenFeature = onOpenFeature,
            onSelectSource = { selected = it },
            evidenceViewModel = evidenceViewModel
        )
    } else {
        DiagnosticsDetail(
            modifier = modifier,
            source = selected!!,
            onBack = { selected = null },
            onOpenFeature = onOpenFeature
        )
    }
}

@Composable
private fun DiagnosticsOverview(
    modifier: Modifier,
    onOpenFeature: (DiagnosticEvidenceSource) -> Unit,
    onSelectSource: (DiagnosticEvidenceSource) -> Unit,
    evidenceViewModel: DiagnosticsEvidenceViewModel
) {
    val evidenceState by evidenceViewModel.state.collectAsState()
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp)
            .testTag("diagnostics_overview"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("Diagnostics", style = MaterialTheme.typography.headlineSmall)

        val context = LocalContext.current
        val scope = rememberCoroutineScope()
        val allEvents = evidenceState.snapshot?.events ?: emptyList()
        var includeDetailed by remember { mutableStateOf(false) }
        var isExporting by remember { mutableStateOf(false) }
        var exportStatus by remember { mutableStateOf<String?>(null) }
        var exportError by remember { mutableStateOf<String?>(null) }

        val detailedLabel = stringResource(R.string.diagnostics_export_profile_detailed)
        val detailedNote = stringResource(R.string.diagnostics_export_profile_note)
        val emptyMessage = stringResource(R.string.diagnostics_export_empty)
        val tooLargeMessage = stringResource(R.string.diagnostics_export_too_large)
        val failedMessage = stringResource(R.string.diagnostics_export_failed)
        val successMessage = stringResource(R.string.diagnostics_export_success)
        val createdMessage = stringResource(R.string.diagnostics_export_created)
        val inProgressMessage = stringResource(R.string.diagnostics_export_in_progress)
        val exportButtonLabel = stringResource(R.string.diagnostics_export_button)

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
        ) {
            Checkbox(
                checked = includeDetailed,
                onCheckedChange = { includeDetailed = it },
                enabled = !isExporting,
                modifier = Modifier
                    .testTag("diagnostics_export_profile_detailed")
                    .semantics {
                        contentDescription = detailedLabel
                        stateDescription = if (includeDetailed) "Checked" else "Unchecked"
                    }
            )
            Text(
                text = detailedLabel,
                style = MaterialTheme.typography.bodySmall
            )
        }
        Text(
            text = detailedNote,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Button(
            onClick = {
                if (isExporting) return@Button
                isExporting = true
                exportStatus = null
                exportError = null
                scope.launch {
                    try {
                        val events = DiagnosticSourceAdapters.all().flatMap { it.collect() }
                        if (events.isEmpty()) {
                            exportError = emptyMessage
                            return@launch
                        }
                        val batch = withContext(Dispatchers.IO) {
                            val correlations = DiagnosticCorrelationEngine.correlateAll(events)
                            val timelines = events.map { DiagnosticDecisionTimelineBuilder.build(it) }
                            val profile = if (includeDetailed) {
                                DiagnosticExportPrivacyProfile.DETAILED
                            } else {
                                DiagnosticExportPrivacyProfile.DEFAULT
                            }
                            DiagnosticExportRedactor.redactBatch(
                                events,
                                correlations,
                                timelines,
                                profile
                            )
                        }
                        val file = withContext(Dispatchers.IO) {
                            DiagnosticExportFileManager.writeExportFile(context, batch)
                        }
                        val shared = withContext(Dispatchers.IO) {
                            DiagnosticExportFileManager.share(
                                context,
                                file,
                                "Share diagnostics report"
                            )
                        }
                        exportStatus = if (shared) {
                            successMessage
                        } else {
                            createdMessage
                        }
                    } catch (cancellation: CancellationException) {
                        throw cancellation
                    } catch (throwable: Throwable) {
                        val oversized = throwable is IllegalArgumentException &&
                            (throwable.message?.contains("exceeds", ignoreCase = true) == true)
                        exportError = if (oversized) {
                            tooLargeMessage
                        } else {
                            failedMessage
                        }
                    } finally {
                        isExporting = false
                    }
                }
            },
            enabled = !isExporting && allEvents.isNotEmpty(),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("diagnostics_export_button")
        ) {
            if (isExporting) {
                CircularProgressIndicator(
                    modifier = Modifier
                        .padding(end = 8.dp)
                        .testTag("diagnostics_export_progress"),
                    strokeWidth = 2.dp
                )
                Text(inProgressMessage)
            } else {
                Text(exportButtonLabel)
            }
        }

        exportStatus?.let { status ->
            Text(
                text = status,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.testTag("diagnostics_export_status")
            )
        }
        exportError?.let { error ->
            Text(
                text = error,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.testTag("diagnostics_export_error")
            )
        }

        val sourceSnapshots = evidenceState.snapshot?.sourceSnapshots ?: emptyList()
        sourceSnapshots.forEach { sourceSnapshot ->
            val source = sourceSnapshot.source
            val events = sourceSnapshot.events
            val status = sourceSnapshot.status
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("diagnostics_source_${source.name}")
            ) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = stringResource(sourceLabelResource(source)),
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text("Events: ${events.size}")
                    val latest = events.maxByOrNull { it.timestampMs }?.timestampMs
                    Text("Latest: ${latest ?: "none"}")
                    Text("Configured: ${status?.configured ?: "unknown"}")
                    Text("Active: ${status?.active ?: "unknown"}")
                    Text("Operational: ${status?.operational ?: "unknown"}")
                    Text("Observing: ${status?.observing ?: "unknown"}")
                    Text("Enforcing: ${status?.enforcing ?: "unknown"}")
                    Text(
                        text = stringResource(
                            R.string.diagnostics_evidence_source_availability,
                            sourceSnapshot.availability.name
                        )
                    )
                    Text(
                        text = stringResource(
                            R.string.diagnostics_evidence_source_status,
                            if (sourceSnapshot.collectionSucceeded) stringResource(R.string.diagnostics_evidence_status_success) else stringResource(R.string.diagnostics_evidence_status_failed)
                        )
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = { onSelectSource(source) }, modifier = Modifier.testTag("diagnostics_details_${source.name}")) { Text("Details") }
                        Button(onClick = { onOpenFeature(source) }, modifier = Modifier.testTag("diagnostics_deeplink_${source.name}")) {
                            Text("Open feature")
                        }
                    }
                }
            }
        }

        EvidenceIntelligenceSection(
            state = evidenceState,
            onRefresh = evidenceViewModel::refresh
        )

        DiagnosticRecommendationsSection(state = evidenceState)
    }
}

@Composable
internal fun DiagnosticRecommendationsSection(state: DiagnosticsEvidenceUiState) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("diagnostics_recommendations_section")
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = stringResource(R.string.diagnostics_recommendations_title),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.testTag("diagnostics_recommendations_title")
            )
            Text(
                text = stringResource(R.string.diagnostics_recommendations_read_only),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag("diagnostics_recommendations_read_only")
            )

            if (state.isLoading && !state.hasData) {
                CircularProgressIndicator(
                    modifier = Modifier.testTag("diagnostics_recommendations_loading_indicator")
                )
                Text(
                    text = stringResource(R.string.diagnostics_recommendations_loading),
                    modifier = Modifier.testTag("diagnostics_recommendations_loading")
                )
                return@Column
            }

            if (state.isRefreshing) {
                Text(
                    text = stringResource(R.string.diagnostics_recommendations_refreshing),
                    modifier = Modifier.testTag("diagnostics_recommendations_refreshing")
                )
            }

            val report = state.recommendations
            if (report == null) {
                if (state.recommendationsUnavailable || state.hasData) {
                    Text(
                        text = stringResource(R.string.diagnostics_recommendations_unavailable),
                        modifier = Modifier.testTag("diagnostics_recommendations_unavailable")
                    )
                }
                return@Column
            }

            if (state.error != null) {
                Text(
                    text = stringResource(R.string.diagnostics_recommendations_refresh_failed),
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.testTag("diagnostics_recommendations_refresh_failed")
                )
            }

            if (report.recommendations.isEmpty()) {
                val withholdingReason = report.withholdingReason
                if (withholdingReason != null) {
                    Text(
                        text = stringResource(withheldMessageResource(withholdingReason)),
                        modifier = Modifier.testTag("diagnostics_recommendations_withheld")
                    )
                } else {
                    Text(
                        text = stringResource(R.string.diagnostics_recommendations_empty),
                        modifier = Modifier.testTag("diagnostics_recommendations_empty")
                    )
                }
            } else {
                report.recommendations.forEach { recommendation ->
                    DiagnosticRecommendationItem(recommendation)
                }
            }

            if (report.limitations.isNotEmpty()) {
                Text(
                    text = stringResource(R.string.diagnostics_recommendations_limitations),
                    modifier = Modifier.testTag("diagnostics_recommendations_limitations_heading")
                )
                report.limitations.forEach { limitation ->
                    Text(
                        text = stringResource(reportLimitationResource(limitation)),
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.testTag("diagnostics_recommendations_report_limitation")
                    )
                }
            }
        }
    }
}

@Composable
private fun DiagnosticRecommendationItem(recommendation: DiagnosticRecommendation) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("diagnostics_recommendation_${recommendation.id.name}")
    ) {
        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = stringResource(kindLabelResource(recommendation.kind)),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.testTag(
                    "diagnostics_recommendation_kind_${recommendation.kind.name}"
                )
            )
            Text(
                text = stringResource(recommendationTitleResource(recommendation.id)),
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.testTag("diagnostics_recommendation_title")
            )
            Text(
                text = stringResource(recommendationExplanationResource(recommendation.id)),
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.testTag("diagnostics_recommendation_explanation")
            )
            Text(
                text = stringResource(
                    R.string.diagnostics_recommendation_category,
                    stringResource(categoryLabelResource(recommendation.category))
                ),
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.testTag("diagnostics_recommendation_category")
            )
            if (recommendation.requiresUserVerification) {
                Text(
                    text = stringResource(R.string.diagnostics_recommendation_verification_suggested),
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.testTag("diagnostics_recommendation_verification")
                )
            }
            if (recommendation.supportingEvidence.isNotEmpty()) {
                Text(
                    text = stringResource(R.string.diagnostics_recommendations_supporting_evidence),
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.testTag("diagnostics_recommendation_evidence_heading")
                )
                recommendation.supportingEvidence.forEach { evidence ->
                    val counts = if (evidence.denominatorCount != null) {
                        stringResource(
                            R.string.diagnostics_recommendation_evidence_counts,
                            evidence.observedCount,
                            evidence.denominatorCount
                        )
                    } else {
                        stringResource(
                            R.string.diagnostics_recommendation_evidence_count,
                            evidence.observedCount
                        )
                    }
                    val sourceText = evidence.source?.let { source ->
                        stringResource(
                            R.string.diagnostics_recommendation_evidence_source,
                            stringResource(sourceLabelResource(source))
                        )
                    }
                    Text(
                        text = listOfNotNull(
                            stringResource(recommendationEvidenceResource(evidence.description)),
                            counts,
                            sourceText
                        ).joinToString(" "),
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.testTag("diagnostics_recommendation_evidence_item")
                    )
                }
            }
            if (recommendation.limitations.isNotEmpty()) {
                Text(
                    text = stringResource(R.string.diagnostics_recommendation_limitations),
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.testTag("diagnostics_recommendation_limitations_heading")
                )
                recommendation.limitations.forEach { limitation ->
                    Text(
                        text = stringResource(recommendationLimitationResource(limitation)),
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.testTag("diagnostics_recommendation_limitation")
                    )
                }
            }
        }
    }
}

@StringRes
internal fun kindLabelResource(kind: DiagnosticRecommendationKind): Int = when (kind) {
    DiagnosticRecommendationKind.CONFIRMED_OBSERVATION ->
        R.string.diagnostics_recommendation_kind_confirmed_observation
    DiagnosticRecommendationKind.EVIDENCE_BACKED_INTERPRETATION ->
        R.string.diagnostics_recommendation_kind_evidence_backed_interpretation
    DiagnosticRecommendationKind.USER_VERIFICATION_SUGGESTION ->
        R.string.diagnostics_recommendation_kind_user_verification_suggestion
    DiagnosticRecommendationKind.INSUFFICIENT_EVIDENCE ->
        R.string.diagnostics_recommendation_kind_insufficient_evidence
}

@StringRes
internal fun categoryLabelResource(category: DiagnosticRecommendationCategory): Int = when (category) {
    DiagnosticRecommendationCategory.SOURCE_HEALTH ->
        R.string.diagnostics_recommendation_category_source_health
    DiagnosticRecommendationCategory.EVIDENCE_QUALITY ->
        R.string.diagnostics_recommendation_category_evidence_quality
    DiagnosticRecommendationCategory.ENFORCEMENT_VERIFICATION ->
        R.string.diagnostics_recommendation_category_enforcement_verification
    DiagnosticRecommendationCategory.COVERAGE ->
        R.string.diagnostics_recommendation_category_coverage
    DiagnosticRecommendationCategory.ATTRIBUTION_QUALITY ->
        R.string.diagnostics_recommendation_category_attribution_quality
}

@StringRes
internal fun recommendationTitleResource(id: DiagnosticRecommendationId): Int = when (id) {
    DiagnosticRecommendationId.SOURCE_COLLECTION_FAILED ->
        R.string.diagnostics_recommendation_title_source_collection_failed
    DiagnosticRecommendationId.INCOMPLETE_STRUCTURED_EVIDENCE ->
        R.string.diagnostics_recommendation_title_incomplete_structured_evidence
    DiagnosticRecommendationId.ENFORCEMENT_OUTCOMES_NOT_CONFIRMED ->
        R.string.diagnostics_recommendation_title_enforcement_outcomes_not_confirmed
    DiagnosticRecommendationId.INSUFFICIENT_STRUCTURED_EVIDENCE ->
        R.string.diagnostics_recommendation_title_insufficient_structured_evidence
    DiagnosticRecommendationId.UNKNOWN_ATTRIBUTION_OR_RULE_INFORMATION ->
        R.string.diagnostics_recommendation_title_unknown_attribution_or_rule_information
}

@StringRes
internal fun recommendationExplanationResource(id: DiagnosticRecommendationId): Int = when (id) {
    DiagnosticRecommendationId.SOURCE_COLLECTION_FAILED ->
        R.string.diagnostics_recommendation_explanation_source_collection_failed
    DiagnosticRecommendationId.INCOMPLETE_STRUCTURED_EVIDENCE ->
        R.string.diagnostics_recommendation_explanation_incomplete_structured_evidence
    DiagnosticRecommendationId.ENFORCEMENT_OUTCOMES_NOT_CONFIRMED ->
        R.string.diagnostics_recommendation_explanation_enforcement_outcomes_not_confirmed
    DiagnosticRecommendationId.INSUFFICIENT_STRUCTURED_EVIDENCE ->
        R.string.diagnostics_recommendation_explanation_insufficient_structured_evidence
    DiagnosticRecommendationId.UNKNOWN_ATTRIBUTION_OR_RULE_INFORMATION ->
        R.string.diagnostics_recommendation_explanation_unknown_attribution_or_rule_information
}

@StringRes
internal fun recommendationEvidenceResource(description: String): Int = when (description) {
    "Sources with failed or unavailable collection." ->
        R.string.diagnostics_recommendation_evidence_failed_sources
    "Source collection was reported as failed or unavailable." ->
        R.string.diagnostics_recommendation_evidence_source_failed
    "Structured events with partial completeness." ->
        R.string.diagnostics_recommendation_evidence_partial
    "Structured events with unknown completeness." ->
        R.string.diagnostics_recommendation_evidence_unknown_completeness
    "Events with a rule matched outcome." ->
        R.string.diagnostics_recommendation_evidence_rule_matched
    "Events with a block decision made outcome." ->
        R.string.diagnostics_recommendation_evidence_block_decision
    "Events with an enforcement attempt or confirmed enforcement." ->
        R.string.diagnostics_recommendation_evidence_attempt
    "Events with confirmed enforcement." ->
        R.string.diagnostics_recommendation_evidence_confirmed
    "Events with an unavailable enforcement outcome." ->
        R.string.diagnostics_recommendation_evidence_unavailable
    "Events without confirmed enforcement." ->
        R.string.diagnostics_recommendation_evidence_without_confirmed
    "Structured sources available." ->
        R.string.diagnostics_recommendation_evidence_structured_sources
    "Status-only sources." ->
        R.string.diagnostics_recommendation_evidence_status_only_sources
    "Structured events observed." ->
        R.string.diagnostics_recommendation_evidence_structured_events
    "Events with unknown app attribution." ->
        R.string.diagnostics_recommendation_evidence_unknown_attribution
    "Events without matched-rule information." ->
        R.string.diagnostics_recommendation_evidence_missing_rule
    "Events without identified provenance information." ->
        R.string.diagnostics_recommendation_evidence_missing_provenance
    else -> R.string.diagnostics_recommendation_evidence_fallback
}

@StringRes
internal fun recommendationLimitationResource(limitation: String): Int = when (limitation) {
    "A collection failure describes this snapshot only and does not prove protection failed." ->
        R.string.diagnostics_recommendation_limitation_collection_failure
    "Incomplete fields do not prove that a rule failed or that protection is absent." ->
        R.string.diagnostics_recommendation_limitation_incomplete_fields
    "Unconfirmed enforcement is an evidence gap and does not show that protection failed." ->
        R.string.diagnostics_recommendation_limitation_unconfirmed_enforcement
    "This is insufficient evidence, not a recommendation to review or change a setting." ->
        R.string.diagnostics_recommendation_limitation_insufficient
    "Status-only sources do not provide structured diagnostic events." ->
        R.string.diagnostics_recommendation_limitation_status_only
    "Unknown attribution or provenance does not identify a specific app, domain, filter list, or rule." ->
        R.string.diagnostics_recommendation_limitation_unknown_attribution
    else -> R.string.diagnostics_recommendation_limitation_fallback
}

@StringRes
internal fun reportLimitationResource(limitation: String): Int = when (limitation) {
    "Recommendations are read-only and do not change network policy, enforcement, or settings." ->
        R.string.diagnostics_recommendations_report_limitation_read_only
    "Recommendations reflect observed diagnostic evidence only." ->
        R.string.diagnostics_recommendations_report_limitation_observed_only
    "Missing evidence is not proof that protection failed or that no activity occurred." ->
        R.string.diagnostics_recommendations_report_limitation_missing_evidence
    "Heuristic correlation is not used for recommendations." ->
        R.string.diagnostics_recommendations_report_limitation_no_heuristics
    "Snapshot collection timestamp is unavailable; recommendations were withheld because freshness cannot be established." ->
        R.string.diagnostics_recommendations_report_limitation_invalid_timestamp
    "Evidence counters are internally inconsistent; recommendations were withheld." ->
        R.string.diagnostics_recommendations_report_limitation_inconsistent_counters
    else -> R.string.diagnostics_recommendations_report_limitation_fallback
}

@StringRes
internal fun withheldMessageResource(reason: DiagnosticRecommendationWithholdingReason): Int =
    when (reason) {
        DiagnosticRecommendationWithholdingReason.INVALID_COLLECTION_TIMESTAMP ->
            R.string.diagnostics_recommendations_withheld_timestamp
        DiagnosticRecommendationWithholdingReason.INCONSISTENT_COUNTERS ->
            R.string.diagnostics_recommendations_withheld_counters
    }

@StringRes
internal fun sourceLabelResource(source: DiagnosticEvidenceSource?): Int = when (source) {
    DiagnosticEvidenceSource.ADBLOCK -> R.string.diagnostics_source_label_adblock
    DiagnosticEvidenceSource.DNS -> R.string.diagnostics_source_label_dns
    DiagnosticEvidenceSource.FIREWALL -> R.string.diagnostics_source_label_firewall
    DiagnosticEvidenceSource.SNI -> R.string.diagnostics_source_label_sni
    DiagnosticEvidenceSource.VPN -> R.string.diagnostics_source_label_vpn
    DiagnosticEvidenceSource.DPI -> R.string.diagnostics_source_label_dpi
    DiagnosticEvidenceSource.HOTSPOT -> R.string.diagnostics_source_label_hotspot
    null -> R.string.diagnostics_source_label_unknown
    else -> R.string.diagnostics_source_label_unknown
}

@Composable
internal fun EvidenceIntelligenceSection(
    state: DiagnosticsEvidenceUiState,
    onRefresh: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("diagnostics_evidence_section")
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = stringResource(R.string.diagnostics_evidence_title),
                style = MaterialTheme.typography.titleMedium
            )

            Button(
                onClick = onRefresh,
                enabled = !state.isRefreshing,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("diagnostics_evidence_refresh_button")
            ) {
                if (state.isRefreshing) {
                    CircularProgressIndicator(
                        modifier = Modifier
                            .padding(end = 8.dp)
                            .testTag("diagnostics_evidence_refresh_progress"),
                        strokeWidth = 2.dp
                    )
                    Text(stringResource(R.string.diagnostics_evidence_refreshing))
                } else {
                    Text(stringResource(R.string.diagnostics_evidence_refresh))
                }
            }

            if (state.isLoading && !state.hasData) {
                CircularProgressIndicator(
                    modifier = Modifier.testTag("diagnostics_evidence_loading")
                )
                Text(stringResource(R.string.diagnostics_evidence_loading))
                return@Column
            }

            state.error?.let { error ->
                if (!state.hasData) {
                    Text(
                        text = stringResource(R.string.diagnostics_evidence_error),
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.testTag("diagnostics_evidence_error")
                    )
                }
            }

            val intelligence = state.intelligence
            val summary = state.summary
            if (intelligence != null) {
                Text(
                    text = stringResource(R.string.diagnostics_evidence_total, intelligence.totalEventInstances),
                    modifier = Modifier.testTag("diagnostics_evidence_total")
                )
                summary?.freshness?.let { freshness ->
                    Text(
                        text = stringResource(R.string.diagnostics_evidence_collection_timestamp, freshness),
                        modifier = Modifier.testTag("diagnostics_evidence_collection_timestamp")
                    )
                }

                intelligence.sourceSummaries.forEach { sourceSummary ->
                    Text(
                        text = "${stringResource(sourceLabelResource(sourceSummary.source))}: ${sourceSummary.availability.name}, " +
                            if (sourceSummary.collectionSucceeded) stringResource(R.string.diagnostics_evidence_status_success) else stringResource(R.string.diagnostics_evidence_status_failed),
                        modifier = Modifier.testTag("diagnostics_evidence_source_status_${sourceSummary.source.name}")
                    )
                    if (sourceSummary.availability == DiagnosticEvidenceAvailability.STATUS_ONLY) {
                        Text(
                            text = stringResource(R.string.diagnostics_evidence_status_only),
                            modifier = Modifier.testTag("diagnostics_evidence_status_only_${sourceSummary.source.name}")
                        )
                    }
                    if (sourceSummary.availability == DiagnosticEvidenceAvailability.UNKNOWN_OR_FAILED ||
                        !sourceSummary.collectionSucceeded
                    ) {
                        Text(
                            text = stringResource(R.string.diagnostics_evidence_failed_source),
                            modifier = Modifier.testTag("diagnostics_evidence_failed_source_${sourceSummary.source.name}")
                        )
                    }
                }

                summary?.details?.let { details ->
                    if (details.isNotEmpty()) {
                        Text(
                            text = stringResource(R.string.diagnostics_evidence_summary_details),
                            modifier = Modifier.testTag("diagnostics_evidence_summary_heading")
                        )
                        Column(
                            modifier = Modifier.testTag("diagnostics_evidence_summary_details"),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            details.forEach { detail ->
                                Text(
                                    text = detail,
                                    modifier = Modifier.testTag("diagnostics_evidence_summary_detail")
                                )
                            }
                        }
                    }
                }

                Text(stringResource(R.string.diagnostics_evidence_limitations))
                summary?.limitations?.forEach { limitation ->
                    Text(
                        text = limitation,
                        modifier = Modifier.testTag("diagnostics_evidence_limitation")
                    )
                }
                Text(
                    text = stringResource(R.string.diagnostics_evidence_privacy),
                    modifier = Modifier.testTag("diagnostics_evidence_privacy")
                )
            }
        }
    }
}

internal fun diagnosticExceptionLines(
    event: DiagnosticEvidenceEvent,
    privacy: DiagnosticPresentationPrivacy
): List<String> {
    val legacyException = event.exception
    val legacyPresent = !legacyException.isNullOrBlank()
    if (privacy == DiagnosticPresentationPrivacy.DEFAULT) {
        val count = event.exceptions.size + if (legacyPresent) 1 else 0
        return listOf(if (count == 0) "Exception: none" else "Exceptions recorded: $count")
    }
    val lines = mutableListOf("Exception: ${legacyException ?: "none"}")
    event.exceptions.forEach { exception ->
        val domain = exception.matchedRuleDomain
        lines += if (domain.isNullOrBlank()) {
            "Structured exception: ${exception.kind.name}"
        } else {
            "Structured exception: ${exception.kind.name} (matched domain: $domain)"
        }
    }
    return lines
}

@Composable
internal fun DiagnosticEventCard(
    ev: DiagnosticEvidenceEvent,
    privacy: DiagnosticPresentationPrivacy
) {
    Card(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Column(Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text("Decision: ${ev.decision}")
            Text("Decision source: ${ev.decisionSource ?: "unknown"}")
            Text("Matched rule: ${DiagnosticPresentationRedactor.matchedRule(ev.matchedRule, privacy)}")
            diagnosticExceptionLines(ev, privacy).forEach { line ->
                Text(line)
            }
            Text("App: ${DiagnosticPresentationRedactor.app(ev.appAttribution?.primaryPackage, privacy)}")
            Text("Completeness: ${ev.completeness}")
            Text("Enforcement: ${ev.enforcementOutcome}")
            Text("Provenance: ${ev.provenance?.source?.name ?: "unknown"}")
        }
    }
}

@Composable
private fun DiagnosticsDetail(
    modifier: Modifier,
    source: DiagnosticEvidenceSource,
    onBack: () -> Unit,
    onOpenFeature: (DiagnosticEvidenceSource) -> Unit
) {
    val adapter = remember { DiagnosticSourceAdapters.all().first { it.source == source } }
    val events = adapter.collect()
    val allEvents = remember { DiagnosticSourceAdapters.all().flatMap { it.collect() } }
    val status = adapter.status()
    var showTechnical by remember { mutableStateOf(false) }
    var showSensitiveDetails by remember { mutableStateOf(false) }
    androidx.compose.runtime.LaunchedEffect(showTechnical) {
        if (!showTechnical) showSensitiveDetails = false
    }
    val privacy = if (showSensitiveDetails) DiagnosticPresentationPrivacy.DETAILED else DiagnosticPresentationPrivacy.DEFAULT
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp)
            .testTag("diagnostics_detail")
    ) {
        TextButton(onClick = onBack) { Text("Back") }
        Text(stringResource(sourceLabelResource(source)), style = MaterialTheme.typography.headlineSmall)
        Text("Configured: ${status.configured ?: "unknown"}")
        Text("Active: ${status.active ?: "unknown"}")
        Text("Operational: ${status.operational ?: "unknown"}")
        Text("Observing: ${status.observing ?: "unknown"}")
        Text("Enforcing: ${status.enforcing ?: "unknown"}")
        if (events.isEmpty()) {
            Text("No diagnostic events available.")
            Text("Missing evidence is unavailable.")
        }

        events.forEach { ev ->
            DiagnosticEventCard(ev, privacy)
        }

        Column(Modifier.padding(top = 8.dp).testTag("diagnostics_policy_explanation")) {
            if (events.isEmpty()) {
                Text("No policy explanation available.")
            } else {
                events.forEach { ev ->
                    val explanation = remember(ev.id, ev.source, privacy) { DiagnosticPolicyExplainer.explain(ev, privacy) }
                    Text(explanation.plainLanguage, style = MaterialTheme.typography.bodySmall)
                }
            }
        }

        Column(Modifier.padding(top = 8.dp).testTag("diagnostics_decision_timeline")) {
            if (events.isEmpty()) {
                Text("No decision timeline available.")
            } else {
                events.forEach { ev ->
                    val timeline = remember(ev.id, ev.source, privacy) { DiagnosticDecisionTimelineBuilder.build(ev, privacy) }
                    timeline.steps.forEach { step ->
                        Text("${step.stage}: ${step.detail}", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }

        Column(Modifier.padding(top = 8.dp).testTag("diagnostics_correlated_events")) {
            if (events.isEmpty()) {
                Text("No correlated events available.")
            } else {
                events.forEach { ev ->
                    val correlation = remember(ev.id, ev.source, allEvents.size) {
                        DiagnosticCorrelationEngine.correlate(ev, allEvents)
                    }
                    Text("Correlated events: ${correlation.relatedEvents.size}")
                    Text("Chronological events: ${correlation.chronologicalEvents.size}")
                    correlation.chronologicalEvents.forEach { related ->
                        val relationship = correlation.relationships.firstOrNull {
                            it.toSource == related.source && it.toEventId == related.id
                        }
                        val kind = relationship?.kind?.name ?: if (related.source == ev.source && related.id == ev.id) "PRIMARY" else "NONE"
                        Text(
                            "${related.timestampMs} ${stringResource(sourceLabelResource(related.source))} ${related.id} ${related.decision} relationship=$kind",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    if (correlation.relationships.any { it.kind == DiagnosticCorrelationKind.HEURISTIC }) {
                        Text("Heuristic correlation is labelled as heuristic.", style = MaterialTheme.typography.bodySmall)
                    }
                    if (correlation.relatedEvents.isEmpty()) {
                        Text("No related events found.", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }

        TextButton(
            onClick = { showTechnical = !showTechnical },
            modifier = Modifier.semantics {
                contentDescription = if (showTechnical) "Hide technical details" else "Show technical details"
                stateDescription = if (showTechnical) "Expanded" else "Collapsed"
            }
        ) {
            Text(if (showTechnical) "Hide technical details" else "Show technical details")
        }
        if (showTechnical) {
            TextButton(
                onClick = { showSensitiveDetails = !showSensitiveDetails },
                modifier = Modifier.semantics {
                    contentDescription = if (showSensitiveDetails) "Hide sensitive details" else "Reveal sensitive diagnostic details"
                }
            ) {
                Text(if (showSensitiveDetails) "Hide sensitive details" else "Reveal sensitive diagnostic details")
            }
            if (showSensitiveDetails) {
                Text(
                    "This may expose domains, app identifiers and rule information.",
                    style = MaterialTheme.typography.bodySmall
                )
            }
            Column(Modifier.padding(top = 4.dp).testTag("diagnostics_technical_details")) {
                if (events.isEmpty()) {
                    Text("No technical details available.", style = MaterialTheme.typography.bodySmall)
                } else {
                    events.forEach { ev ->
                        val explanation = remember(ev.id, ev.source, privacy) { DiagnosticPolicyExplainer.explain(ev, privacy) }
                        explanation.technicalDetails.forEach { (key, value) ->
                            Text("$key: $value", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }

        Button(onClick = { onOpenFeature(source) }, modifier = Modifier.testTag("diagnostics_deeplink_${source.name}")) {
            Text("Open feature")
        }
    }
}