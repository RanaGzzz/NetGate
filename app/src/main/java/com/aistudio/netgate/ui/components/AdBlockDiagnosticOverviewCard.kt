package com.aistudio.netgate.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aistudio.netgate.data.model.AdBlockDiagnosticDecision
import com.aistudio.netgate.data.model.AdBlockDiagnosticEvent
import com.aistudio.netgate.data.model.AdBlockDiagnosticOrigin
import com.aistudio.netgate.data.model.AdBlockReason
import com.aistudio.netgate.data.model.DiagnosticEvidenceCategory
import com.aistudio.netgate.data.model.DiagnosticEvidenceClassifier
import com.aistudio.netgate.service.AdBlockDiagnosticsHub
import com.aistudio.netgate.service.BrowserDiagnosticsHub
import com.aistudio.netgate.service.DiagnosticCorrelationEngine
import com.aistudio.netgate.diagnostics.SniCoverageAggregator
import com.aistudio.netgate.diagnostics.DnsQuicCoverageAggregator
import com.aistudio.netgate.service.StreamingDiagnosticsHub
import com.aistudio.netgate.service.TlsSniInspectionStatus
import com.aistudio.netgate.service.dns.CnameObservationStatus
import com.aistudio.netgate.service.policy.AdultContentFilterDiagnosticsHub
import com.aistudio.netgate.service.policy.FamilyRewriteDiagnosticsHub
import com.aistudio.netgate.ui.theme.BlockedRed
import com.aistudio.netgate.ui.theme.DataAccent
import com.aistudio.netgate.ui.theme.EmeraldPrimary
import com.aistudio.netgate.ui.theme.LocalIsDarkTheme
import com.aistudio.netgate.ui.theme.WarningAmber
import com.aistudio.netgate.ui.theme.WifiAccent
import com.aistudio.netgate.ui.theme.WifiAccentDeep
import io.eyram.iconsax.R as IconsaxR

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdBlockDiagnosticOverviewCard(
    modifier: Modifier = Modifier,
    vpnRuntimeState: com.aistudio.netgate.service.VpnRuntimeState? = null
) {
    val isDark = LocalIsDarkTheme.current
    val adEvents = AdBlockDiagnosticsHub.snapshot()
    val familyEvents = FamilyRewriteDiagnosticsHub.snapshot()
    val adultEvents = AdultContentFilterDiagnosticsHub.snapshot()
    val streamingEvents = StreamingDiagnosticsHub.snapshot()
    val browserEvents = BrowserDiagnosticsHub.snapshot()
    val sniCoverage = SniCoverageAggregator.aggregate(adEvents)
    val sniInspectionCount = sniCoverage.inspectionEvents
    val sniHostnamesExtracted = sniCoverage.hostnamesExtracted
    val sniDeterministicMatches = sniCoverage.deterministicMatches
    val sniConfirmedBlocks = sniCoverage.confirmedBlocks
    val sniExplicitAllows = sniCoverage.explicitAllows
    val sniNonMatches = sniCoverage.nonMatches
    val sniFailOpenCount = sniCoverage.failOpen
    val sniNoSniCount = sniCoverage.noSni
    val sniIncompleteCount = sniCoverage.incomplete
    val sniUnsupportedCount = sniCoverage.unsupported
    val sniNotTlsCount = sniCoverage.notTls
    val dnsQuicCoverage = DnsQuicCoverageAggregator.aggregate(vpnRuntimeState)

    val allEvents = adEvents + familyEvents + adultEvents + streamingEvents + browserEvents
    val maxCategoryCount = DiagnosticEvidenceCategory.values().maxOfOrNull { category ->
        allEvents.count { event -> categoryFor(event) == category }
    }?.coerceAtLeast(1) ?: 1
    val categoryCounts = DiagnosticEvidenceCategory.values().associateWith { category ->
        allEvents.count { event -> categoryFor(event) == category }
    }
    val cnameObservedCount = adEvents.count { it.cnameObservation.status == CnameObservationStatus.OBSERVED }
    val latestAdEvent = adEvents.lastOrNull()
    val correlation = latestAdEvent?.let { DiagnosticCorrelationEngine.correlate(it) }
    val infoAccent = if (isDark) WifiAccent else WifiAccentDeep
    val statusAccent = if (allEvents.isNotEmpty()) EmeraldPrimary else MaterialTheme.colorScheme.onSurfaceVariant
    var expanded by rememberSaveable { mutableStateOf(false) }

    FrostedSurface(
        shape = RoundedCornerShape(20.dp),
        borderAccent = infoAccent.copy(alpha = 0.26f),
        modifier = modifier
            .fillMaxWidth()
            .testTag("ad_block_diagnostic_overview_card")
    ) {
        Column(
            modifier = Modifier.fillMaxWidth()
        ) {
            // Sleek compact collapsible header matching mockup
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 14.dp, end = 14.dp, top = 2.dp, bottom = 10.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clickable { expanded = !expanded }
                        .testTag("diagnostic_overview_header"),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Diagnostic overview",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(statusAccent)
                        )
                        Text(
                            text = if (allEvents.isNotEmpty()) "${allEvents.size} events" else "Idle",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = statusAccent,
                            maxLines = 1
                        )
                        Icon(
                            imageVector = ImageVector.vectorResource(
                                id = if (expanded) IconsaxR.drawable.twotone_arrow_up else IconsaxR.drawable.twotone_arrow_down
                            ),
                            contentDescription = if (expanded) "Collapse diagnostic overview" else "Expand diagnostic overview",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
                Text(
                    text = "Diagnostic evidence only. Not session analytics. Retained up to 200 events / 24 hours.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag("diagnostic_overview_scope")
                )
                if (allEvents.isEmpty()) {
                    Text(
                        text = "No diagnostic evidence yet.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag("diagnostic_overview_empty")
                    )
                } else {
                    Text(
                        text = "Diagnostic events: ${allEvents.size}",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag("diagnostic_overview_total")
                    )
                }
            }

            AnimatedVisibility(
                visible = expanded,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.22f))

                    Text(
                        text = "SOURCE AVAILABILITY",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.6.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                SourceStatusPill("AdBlock", AdBlockDiagnosticsHub.enabled, adEvents.size, isDark)
                SourceStatusPill("Family rewrite", FamilyRewriteDiagnosticsHub.enabled, familyEvents.size, isDark)
                SourceStatusPill("Adult content", AdultContentFilterDiagnosticsHub.enabled, adultEvents.size, isDark)
                SourceStatusPill("Streaming", StreamingDiagnosticsHub.enabled, streamingEvents.size, isDark)
                SourceStatusPill("Browser", BrowserDiagnosticsHub.enabled, browserEvents.size, isDark)
                SourceStatusPill("CNAME (embedded)", true, cnameObservedCount, isDark)
                SourceStatusPill("Direct SNI", true, sniInspectionCount, isDark)
            }
            Text(
                text = "Source availability is diagnostic evidence only. It does not mean enforcement is active.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag("diagnostic_overview_source_scope")
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.24f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "DIRECT SNI PROTECTION",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.6.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag("direct_sni_protection_section")
                )
                Text(
                    text = "TLS ClientHello",
                    style = MaterialTheme.typography.labelSmall,
                    color = infoAccent
                )
            }

            // Sleek 2-column metric tile grid preserving every diagnostic metric and testTag
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    DiagnosticMetricTile(
                        label = "Inspection activity: $sniInspectionCount",
                        accent = infoAccent,
                        isDark = isDark,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("direct_sni_inspection_activity")
                    )
                    DiagnosticMetricTile(
                        label = "Hostnames extracted: $sniHostnamesExtracted",
                        accent = infoAccent,
                        isDark = isDark,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("direct_sni_hostnames_extracted")
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    DiagnosticMetricTile(
                        label = "Deterministic matches: $sniDeterministicMatches",
                        accent = DataAccent,
                        isDark = isDark,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("direct_sni_deterministic_matches")
                    )
                    DiagnosticMetricTile(
                        label = "Blocked decisions: $sniConfirmedBlocks",
                        accent = if (sniConfirmedBlocks > 0) BlockedRed else MaterialTheme.colorScheme.onSurfaceVariant,
                        highlighted = sniConfirmedBlocks > 0,
                        isDark = isDark,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("direct_sni_blocked_decisions")
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    DiagnosticMetricTile(
                        label = "Explicit allows: $sniExplicitAllows",
                        accent = EmeraldPrimary,
                        isDark = isDark,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("direct_sni_explicit_allows")
                    )
                    DiagnosticMetricTile(
                        label = "Non-matches: $sniNonMatches",
                        accent = MaterialTheme.colorScheme.onSurfaceVariant,
                        isDark = isDark,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("direct_sni_non_matches")
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    DiagnosticMetricTile(
                        label = "Allows and non-matches: ${sniExplicitAllows + sniNonMatches}",
                        accent = EmeraldPrimary,
                        isDark = isDark,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("direct_sni_allows_nonmatches")
                    )
                    DiagnosticMetricTile(
                        label = "Fail-open and unsupported: $sniFailOpenCount",
                        accent = if (sniFailOpenCount > 0) WarningAmber else MaterialTheme.colorScheme.onSurfaceVariant,
                        highlighted = sniFailOpenCount > 0,
                        isDark = isDark,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("direct_sni_fail_open")
                    )
                }

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    DiagnosticMetricTile(
                        label = "No SNI: $sniNoSniCount",
                        accent = MaterialTheme.colorScheme.onSurfaceVariant,
                        isDark = isDark,
                        modifier = Modifier.testTag("direct_sni_no_sni")
                    )
                    DiagnosticMetricTile(
                        label = "Incomplete: $sniIncompleteCount",
                        accent = MaterialTheme.colorScheme.onSurfaceVariant,
                        isDark = isDark,
                        modifier = Modifier.testTag("direct_sni_incomplete")
                    )
                    DiagnosticMetricTile(
                        label = "Unsupported: $sniUnsupportedCount",
                        accent = MaterialTheme.colorScheme.onSurfaceVariant,
                        isDark = isDark,
                        modifier = Modifier.testTag("direct_sni_unsupported")
                    )
                    DiagnosticMetricTile(
                        label = "Not TLS: $sniNotTlsCount",
                        accent = MaterialTheme.colorScheme.onSurfaceVariant,
                        isDark = isDark,
                        modifier = Modifier.testTag("direct_sni_not_tls")
                    )
                }
            }

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                DiagnosticMetricTile(
                    label = "DNS allowed queries: ${dnsQuicCoverage.dnsAllowedQueries ?: "unavailable"}",
                    accent = MaterialTheme.colorScheme.onSurfaceVariant,
                    isDark = isDark,
                    modifier = Modifier.testTag("dns_allowed_queries")
                )
                DiagnosticMetricTile(
                    label = "DNS blocked queries: ${dnsQuicCoverage.dnsBlockedQueries ?: "unavailable"}",
                    accent = MaterialTheme.colorScheme.onSurfaceVariant,
                    isDark = isDark,
                    modifier = Modifier.testTag("dns_blocked_queries")
                )
                DiagnosticMetricTile(
                    label = "DNS observed queries: ${dnsQuicCoverage.dnsObservedQueries ?: "unavailable"}",
                    accent = MaterialTheme.colorScheme.onSurfaceVariant,
                    isDark = isDark,
                    modifier = Modifier.testTag("dns_observed_queries")
                )
                DiagnosticMetricTile(
                    label = "QUIC stripping events: ${dnsQuicCoverage.quicStrippedEvents ?: "unavailable"}",
                    accent = MaterialTheme.colorScheme.onSurfaceVariant,
                    isDark = isDark,
                    modifier = Modifier.testTag("quic_stripping_events")
                )
            }
            Text(
                text = "Cached-IP, direct-IP and per-connection QUIC inspection: unavailable.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag("coverage_unavailable_note")
            )

            Text(
                text = "Direct TLS SNI applies only to inspectable TCP TLS ClientHello traffic. Blocked decisions are diagnostic records, not proof of remote delivery prevention.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag("direct_sni_disclosure")
            )
            val sniEvents = adEvents.filter { it.origin == AdBlockDiagnosticOrigin.TLS_SNI }
            if (sniEvents.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (isDark) 0.22f else 0.40f),
                    border = BorderStroke(0.7.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.26f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("direct_sni_recent_events")
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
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
                }
            } else {
                Column(modifier = Modifier.testTag("direct_sni_recent_events")) {}
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.24f))

            Text(
                text = "EVIDENCE CATEGORIES (diagnostic)",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.6.sp
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "Diagnostic events only. Separate from session analytics totals.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag("diagnostic_overview_evidence_scope")
            )
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (isDark) 0.22f else 0.40f),
                border = BorderStroke(0.7.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.26f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    DiagnosticEvidenceCategory.values().forEach { category ->
                        val count = categoryCounts[category] ?: 0
                        val barColor = if (count > 0) infoAccent else DataAccent
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "${category.name.replace('_', ' ')}: $count",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = if (count > 0) FontWeight.SemiBold else FontWeight.Normal
                                ),
                                color = if (count > 0) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.testTag("diagnostic_overview_category_${category.name.lowercase()}")
                            )
                            ProportionalMeterBar(
                                fraction = if (allEvents.isNotEmpty()) count.toFloat() / maxCategoryCount.toFloat() else 0f,
                                startColor = barColor.copy(alpha = 0.72f),
                                endColor = barColor,
                                height = 5.dp
                            )
                        }
                    }
                }
            }

            if (correlation != null) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.24f))
                Text(
                    text = "CROSS-SOURCE CORRELATION",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.6.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (isDark) 0.24f else 0.42f),
                    border = BorderStroke(0.8.dp, infoAccent.copy(alpha = 0.28f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "Primary host: ${correlation.primaryHost}",
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                            modifier = Modifier.testTag("diagnostic_overview_correlation_host")
                        )
                        Text(
                            text = "Correlation uses diagnostic evidence only.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        correlation.sourceStatuses.forEach { status ->
                            Text(
                                text = "${status.source.name}: ${status.state.name}",
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.testTag("diagnostic_overview_correlation_${status.source.name.lowercase()}")
                            )
                        }
                        Text(
                            text = if (sniEvents.isNotEmpty()) {
                                "TLS/SNI observations: ${sniEvents.size}; blocked decisions: $sniConfirmedBlocks"
                            } else {
                                "TLS/SNI: unavailable (no observations)"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.testTag("diagnostic_overview_tls_status")
                        )
                    }
                }
            }
                }
            }
        }
    }
}

@Composable
private fun SourceStatusPill(
    label: String,
    enabled: Boolean,
    count: Int,
    isDark: Boolean
) {
    val dotColor: Color = if (enabled) EmeraldPrimary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
    Surface(
        shape = CircleShape,
        color = dotColor.copy(alpha = if (enabled) (if (isDark) 0.14f else 0.10f) else 0.08f),
        border = BorderStroke(0.75.dp, dotColor.copy(alpha = if (enabled) 0.34f else 0.18f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Text(
                text = "$label · $count",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = if (count > 0) FontWeight.SemiBold else FontWeight.Medium
                ),
                color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun DiagnosticMetricTile(
    label: String,
    accent: Color,
    isDark: Boolean,
    modifier: Modifier = Modifier,
    highlighted: Boolean = false
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (highlighted) {
            accent.copy(alpha = if (isDark) 0.14f else 0.10f)
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (isDark) 0.24f else 0.42f)
        },
        border = BorderStroke(
            0.75.dp,
            if (highlighted) accent.copy(alpha = 0.40f)
            else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.26f)
        ),
        modifier = modifier
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = if (highlighted) FontWeight.SemiBold else FontWeight.Medium
            ),
            color = if (highlighted) accent else MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 8.dp)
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
