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
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.aistudio.netgate.R
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.aistudio.netgate.diagnostics.DiagnosticCorrelationEngine
import com.aistudio.netgate.diagnostics.DiagnosticDecisionTimelineBuilder
import com.aistudio.netgate.diagnostics.DiagnosticExportFileManager
import com.aistudio.netgate.diagnostics.DiagnosticExportPrivacyProfile
import com.aistudio.netgate.diagnostics.DiagnosticExportRedactor
import com.aistudio.netgate.diagnostics.DiagnosticCorrelationKind
import com.aistudio.netgate.diagnostics.DiagnosticEvidenceSource
import com.aistudio.netgate.diagnostics.DiagnosticPolicyExplainer
import com.aistudio.netgate.diagnostics.DiagnosticSourceAdapters
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun DiagnosticsContent(
    modifier: Modifier = Modifier,
    onOpenFeature: (DiagnosticEvidenceSource) -> Unit = {}
) {
    var selected by remember { mutableStateOf<DiagnosticEvidenceSource?>(null) }
    if (selected == null) {
        DiagnosticsOverview(
            modifier = modifier,
            onOpenFeature = onOpenFeature,
            onSelectSource = { selected = it }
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
    onSelectSource: (DiagnosticEvidenceSource) -> Unit
) {
    val adapters = remember { DiagnosticSourceAdapters.all() }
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
        val allEvents = DiagnosticSourceAdapters.all().flatMap { it.collect() }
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

        adapters.forEach { adapter ->
            val events = adapter.collect()
            val status = adapter.status()
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("diagnostics_source_${adapter.source.name}")
            ) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(adapter.source.name, style = MaterialTheme.typography.titleMedium)
                    Text("Events: ${events.size}")
                    val latest = events.maxByOrNull { it.timestampMs }?.timestampMs
                    Text("Latest: ${latest ?: "none"}")
                    Text("Configured: ${status.configured ?: "unknown"}")
                    Text("Active: ${status.active ?: "unknown"}")
                    Text("Operational: ${status.operational ?: "unknown"}")
                    Text("Observing: ${status.observing ?: "unknown"}")
                    Text("Enforcing: ${status.enforcing ?: "unknown"}")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = { onSelectSource(adapter.source) }, modifier = Modifier.testTag("diagnostics_details_${adapter.source.name}")) { Text("Details") }
                        Button(onClick = { onOpenFeature(adapter.source) }, modifier = Modifier.testTag("diagnostics_deeplink_${adapter.source.name}")) {
                            Text("Open feature")
                        }
                    }
                }
            }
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
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp)
            .testTag("diagnostics_detail")
    ) {
        TextButton(onClick = onBack) { Text("Back") }
        Text(source.name, style = MaterialTheme.typography.headlineSmall)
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
            Card(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                Column(Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("Decision: ${ev.decision}")
                    Text("Decision source: ${ev.decisionSource ?: "unknown"}")
                    Text("Matched rule: ${ev.matchedRule ?: "none"}")
                    Text("Exception: ${ev.exception ?: "none"}")
                    Text("App: ${ev.appAttribution?.primaryPackage ?: "unknown"}")
                    Text("Completeness: ${ev.completeness}")
                    Text("Enforcement: ${ev.enforcementOutcome}")
                    Text("Provenance: ${ev.provenance?.source?.name ?: "unknown"}")
                }
            }
        }

        Column(Modifier.padding(top = 8.dp).testTag("diagnostics_policy_explanation")) {
            if (events.isEmpty()) {
                Text("No policy explanation available.")
            } else {
                events.forEach { ev ->
                    val explanation = remember(ev.id, ev.source) { DiagnosticPolicyExplainer.explain(ev) }
                    Text(explanation.plainLanguage, style = MaterialTheme.typography.bodySmall)
                }
            }
        }

        Column(Modifier.padding(top = 8.dp).testTag("diagnostics_decision_timeline")) {
            if (events.isEmpty()) {
                Text("No decision timeline available.")
            } else {
                events.forEach { ev ->
                    val timeline = remember(ev.id, ev.source) { DiagnosticDecisionTimelineBuilder.build(ev) }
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
                            "${related.timestampMs} ${related.source.name} ${related.id} ${related.decision} relationship=$kind",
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
            Column(Modifier.padding(top = 4.dp).testTag("diagnostics_technical_details")) {
                if (events.isEmpty()) {
                    Text("No technical details available.", style = MaterialTheme.typography.bodySmall)
                } else {
                    events.forEach { ev ->
                        val explanation = remember(ev.id, ev.source) { DiagnosticPolicyExplainer.explain(ev) }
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