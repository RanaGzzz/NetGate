package com.aistudio.netgate.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.aistudio.netgate.data.model.AdBlockDiagnosticDecision
import com.aistudio.netgate.data.model.AdBlockDiagnosticEvent
import com.aistudio.netgate.data.model.AdBlockDiagnosticOrigin
import com.aistudio.netgate.data.model.AdBlockReason
import com.aistudio.netgate.data.model.DiagnosticEvidenceCategory
import com.aistudio.netgate.data.model.DiagnosticEvidenceClassifier
import com.aistudio.netgate.service.AdBlockDiagnosticsHub
import com.aistudio.netgate.service.TlsSniInspectionStatus
import com.aistudio.netgate.service.BrowserDiagnosticsHub
import com.aistudio.netgate.service.DiagnosticCorrelationEngine
import com.aistudio.netgate.service.StreamingDiagnosticsHub
import com.aistudio.netgate.service.dns.CnameObservationStatus
import com.aistudio.netgate.service.policy.AdultContentFilterDiagnosticsHub
import com.aistudio.netgate.service.policy.FamilyRewriteDiagnosticsHub

@Composable
fun AdBlockDiagnosticOverviewCard(
    modifier: Modifier = Modifier
) {
    val adEvents = AdBlockDiagnosticsHub.snapshot()
    val familyEvents = FamilyRewriteDiagnosticsHub.snapshot()
    val adultEvents = AdultContentFilterDiagnosticsHub.snapshot()
    val streamingEvents = StreamingDiagnosticsHub.snapshot()
    val browserEvents = BrowserDiagnosticsHub.snapshot()
    val sniEvents = adEvents.filter { it.origin == AdBlockDiagnosticOrigin.TLS_SNI }
    val sniInspectionCount = sniEvents.size
    val sniHostnamesExtracted = sniEvents.count { it.domain.isNotBlank() }
    val sniDeterministicMatches = sniEvents.count { it.blockReason != AdBlockReason.NONE || it.provenance.matchedRuleDomain.isNotBlank() }
    val sniConfirmedBlocks = sniEvents.count { it.decision == AdBlockDiagnosticDecision.BLOCKED }
    val sniExplicitAllows = sniEvents.count { it.decision == AdBlockDiagnosticDecision.ALLOWED }
    val sniNonMatches = sniEvents.count { it.decision == AdBlockDiagnosticDecision.PASSTHROUGH && it.domain.isNotBlank() }
    val sniFailOpenCount = sniEvents.count {
        it.tlsSniStatus == TlsSniInspectionStatus.NO_SNI ||
            it.tlsSniStatus == TlsSniInspectionStatus.INCOMPLETE ||
            it.tlsSniStatus == TlsSniInspectionStatus.UNSUPPORTED ||
            it.tlsSniStatus == TlsSniInspectionStatus.NOT_TLS
    }

    val allEvents = adEvents + familyEvents + adultEvents + streamingEvents + browserEvents
    val categoryCounts = DiagnosticEvidenceCategory.values().associateWith { category ->
        allEvents.count { event ->
            categoryFor(event) == category
        }
    }
    val cnameObservedCount = adEvents.count { it.cnameObservation.status == CnameObservationStatus.OBSERVED }
    val latestAdEvent = adEvents.lastOrNull()
    val correlation = latestAdEvent?.let { DiagnosticCorrelationEngine.correlate(it) }

    FrostedSurface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("ad_block_diagnostic_overview_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "Diagnostic overview",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = "Read-only summary of bounded in-memory diagnostic activity.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (allEvents.isEmpty()) {
                Text(
                    text = "No diagnostic activity yet.",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.testTag("diagnostic_overview_empty")
                )
            } else {
                Text(
                    text = "Recent diagnostic events: ${allEvents.size}",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.testTag("diagnostic_overview_total")
                )
            }

            Text(
                text = "Source availability",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Medium
            )
            SourceAvailabilityRow("AdBlock", AdBlockDiagnosticsHub.enabled, adEvents.size)
            SourceAvailabilityRow("Family rewrite", FamilyRewriteDiagnosticsHub.enabled, familyEvents.size)
            SourceAvailabilityRow("Adult content", AdultContentFilterDiagnosticsHub.enabled, adultEvents.size)
            SourceAvailabilityRow("Streaming", StreamingDiagnosticsHub.enabled, streamingEvents.size)
            SourceAvailabilityRow("Browser", BrowserDiagnosticsHub.enabled, browserEvents.size)
            SourceAvailabilityRow("CNAME (embedded)", true, cnameObservedCount)

            Text(
                text = "Direct SNI Protection",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.testTag("direct_sni_protection_section")
            )
            SourceAvailabilityRow("Direct SNI", true, sniInspectionCount)
            Text(
                text = "Inspection activity: $sniInspectionCount",
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.testTag("direct_sni_inspection_activity")
            )
            Text(
                text = "Hostnames extracted: $sniHostnamesExtracted",
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.testTag("direct_sni_hostnames_extracted")
            )
            Text(
                text = "Deterministic matches: $sniDeterministicMatches",
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.testTag("direct_sni_deterministic_matches")
            )
            Text(
                text = "Confirmed NetGate blocks: $sniConfirmedBlocks",
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.testTag("direct_sni_confirmed_blocks")
            )
            Text(
                text = "Explicit allows: $sniExplicitAllows",
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.testTag("direct_sni_explicit_allows")
            )
            Text(
                text = "Non-matches: $sniNonMatches",
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.testTag("direct_sni_non_matches")
            )
            Text(
                text = "Allows and non-matches: ${sniExplicitAllows + sniNonMatches}",
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.testTag("direct_sni_allows_nonmatches")
            )
            Text(
                text = "Fail-open and unsupported: $sniFailOpenCount",
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.testTag("direct_sni_fail_open")
            )
            Text(
                text = "Direct TLS SNI applies only to inspectable TCP TLS ClientHello traffic.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag("direct_sni_disclosure")
            )
            Column(
                modifier = Modifier.testTag("direct_sni_recent_events"),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                sniEvents.takeLast(5).forEach { event ->
                    Text(
                        text = "${event.domain.ifBlank { "unknown" }} - ${event.decision.name.lowercase().replaceFirstChar { it.uppercase() }}",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.testTag("direct_sni_event_${event.id}")
                    )
                }
            }

            Text(
                text = "Evidence categories",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Medium
            )
            DiagnosticEvidenceCategory.values().forEach { category ->
                val count = categoryCounts[category] ?: 0
                Text(
                    text = "${category.name.replace('_', ' ')}: $count",
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.testTag("diagnostic_overview_category_${category.name.lowercase()}")
                )
            }

            if (correlation != null) {
                Text(
                    text = "Cross-source correlation",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = "Primary host: ${correlation.primaryHost}",
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.testTag("diagnostic_overview_correlation_host")
                )
                correlation.sourceStatuses.forEach { status ->
                    Text(
                        text = "${status.source.name}: ${status.state.name}",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.testTag("diagnostic_overview_correlation_${status.source.name.lowercase()}")
                    )
                }
                Text(
                    text = "TLS/SNI: unavailable (no caller-supplied observation)",
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.testTag("diagnostic_overview_tls_status")
                )
            }
        }
    }
}

@Composable
private fun SourceAvailabilityRow(
    label: String,
    enabled: Boolean,
    count: Int
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall
        )
        Text(
            text = if (enabled) "Enabled ($count)" else "Disabled ($count)",
            style = MaterialTheme.typography.bodySmall,
            color = if (enabled) {
                MaterialTheme.colorScheme.onSurface
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            }
        )
    }
}

private fun categoryFor(event: Any): DiagnosticEvidenceCategory =
    when (event) {
        is AdBlockDiagnosticEvent -> DiagnosticEvidenceClassifier.categoryFor(event)
        is com.aistudio.netgate.service.policy.FamilyRewriteDiagnosticEvent ->
            DiagnosticEvidenceClassifier.categoryFor(event)
        is com.aistudio.netgate.service.policy.AdultContentFilterDiagnosticEvent ->
            DiagnosticEvidenceClassifier.categoryFor(event)
        is com.aistudio.netgate.data.model.StreamingDiagnosticEvent ->
            DiagnosticEvidenceClassifier.categoryFor(event)
        is com.aistudio.netgate.data.model.BrowserDiagnosticEvent ->
            DiagnosticEvidenceClassifier.categoryFor(event)
        else -> DiagnosticEvidenceCategory.UNKNOWN_UNAVAILABLE
    }
