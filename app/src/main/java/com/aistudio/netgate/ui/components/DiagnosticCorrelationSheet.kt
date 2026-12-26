package com.aistudio.netgate.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.aistudio.netgate.data.model.DiagnosticCorrelationResult
import com.aistudio.netgate.data.model.DiagnosticSource

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DiagnosticCorrelationBottomSheet(
    result: DiagnosticCorrelationResult,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("Diagnostic details", fontWeight = FontWeight.Bold)
            Text("Primary decision: ${result.primaryDecision}")
            Text("Primary host: ${result.primaryHost}")
            Text("Provenance: ${result.primaryProvenance}")
            Text("Completeness: ${result.primaryCompleteness}")
            Text("Evidence category: ${result.primaryEvidenceCategory}")
            Spacer(Modifier.height(8.dp))
            Text("Related observations", fontWeight = FontWeight.Bold)
            if (result.observations.isEmpty()) {
                Text("No related observations were found.")
            } else {
                result.observations.forEach { observation ->
                    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                        Text("${observation.source.name}: ${observation.state.name}")
                        Text("Host: ${observation.host}")
                        Text("Time: ${observation.timestampMs ?: "unavailable"}")
                        Text("Relationship: ${observation.relationship}")
                        Text("Rationale: ${observation.rationale}")
                        if (observation.evidenceCategory != null) {
                            Text("Evidence category: ${observation.evidenceCategory}")
                        }
                        if (observation.completeness != null) {
                            Text("Completeness: ${observation.completeness}")
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Text("Source status", fontWeight = FontWeight.Bold)
            result.sourceStatuses.forEach { status ->
                Text("${status.source.name}: ${status.state.name} - ${status.reason}")
            }
            if (result.missingSources.isNotEmpty()) {
                Text("No match: ${result.missingSources.joinToString { it.name }}")
            }
            if (result.unavailableSources.isNotEmpty()) {
                Text("Unavailable: ${result.unavailableSources.joinToString { it.name }}")
            }
            if (result.unsupportedSources.isNotEmpty()) {
                Text("Unsupported: ${result.unsupportedSources.joinToString { it.name }}")
            }
        }
    }
}
