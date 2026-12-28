package com.aistudio.netgate.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aistudio.netgate.data.model.AdAnalyticsSummary
import com.aistudio.netgate.data.model.AdBlockReason
import com.aistudio.netgate.data.model.AdBlockProvenance
import com.aistudio.netgate.data.model.AdRuleSource
import com.aistudio.netgate.data.model.TopAppStat
import com.aistudio.netgate.data.model.TopDomainStat
import com.aistudio.netgate.diagnostics.DnsQuicCoverageAggregator
import com.aistudio.netgate.diagnostics.SniCoverageAggregator
import com.aistudio.netgate.service.AdBlockDiagnosticsHub
import com.aistudio.netgate.service.BrowserDiagnosticsHub
import com.aistudio.netgate.service.StreamingDiagnosticsHub
import com.aistudio.netgate.service.VpnRuntimeState
import com.aistudio.netgate.service.dns.CnameObservationStatus
import com.aistudio.netgate.service.policy.AdultContentFilterDiagnosticsHub
import com.aistudio.netgate.service.policy.FamilyRewriteDiagnosticsHub
import com.aistudio.netgate.ui.theme.BlockedRed
import com.aistudio.netgate.ui.theme.EmeraldPrimary
import com.aistudio.netgate.ui.theme.LocalIsDarkTheme
import com.aistudio.netgate.ui.theme.WifiAccent
import com.aistudio.netgate.ui.theme.WifiAccentDeep
import java.text.NumberFormat
import java.util.Locale

internal fun formatInsightCount(count: Long): String =
    NumberFormat.getIntegerInstance(Locale.US).format(count.coerceAtLeast(0L))

internal fun timelineBarFractions(
    buckets: List<AnalyticsTimeBucket>,
    useBlocked: Boolean
): List<Float> {
    val values = buckets.map { if (useBlocked) it.blockedCount else it.requestCount }
    val max = values.maxOrNull() ?: 0L
    if (max <= 0L) return values.map { 0f }
    return values.map { (it.toFloat() / max.toFloat()).coerceIn(0f, 1f) }
}

internal fun domainReasonLabel(reason: AdBlockReason): String =
    if (reason == AdBlockReason.NONE) "Policy" else reason.label

@Composable
fun ProtectionInsightsDashboard(
    analytics: AdAnalyticsSummary,
    isThreatShieldActive: Boolean,
    loadIcon: suspend (String) -> ImageBitmap?,
    vpnRuntimeState: VpnRuntimeState?,
    onOpenBlockedActivity: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val accent = if (isDark) WifiAccent else WifiAccentDeep
    val adEvents = remember { AdBlockDiagnosticsHub.snapshot() }
    val familyEvents = remember { FamilyRewriteDiagnosticsHub.snapshot() }
    val adultEvents = remember { AdultContentFilterDiagnosticsHub.snapshot() }
    val streamingEvents = remember { StreamingDiagnosticsHub.snapshot() }
    val browserEvents = remember { BrowserDiagnosticsHub.snapshot() }
    val sni = remember(adEvents) { SniCoverageAggregator.aggregate(adEvents) }
    val dnsQuic = remember(vpnRuntimeState) { DnsQuicCoverageAggregator.aggregate(vpnRuntimeState) }
    val cnameObserved = remember(adEvents) {
        adEvents.count { it.cnameObservation.status == CnameObservationStatus.OBSERVED }
    }
    val totalEvents = adEvents.size + familyEvents.size + adultEvents.size + streamingEvents.size + browserEvents.size
    val blockRate = formatBlockRatePercent(computeBlockRatePercent(analytics.totalRequests, analytics.totalBlockedRequests))
    val categories = buildThreatCategorySlices(analytics)
    val timeline = bucketAnalyticsTimestamps(
        analytics.requestTimestamps,
        analytics.blockedTimestamps,
        com.aistudio.netgate.data.model.UsageTimeRange.LAST_24H
    )
    val requestFractions = timelineBarFractions(timeline.buckets, useBlocked = false)
    val blockedFractions = timelineBarFractions(timeline.buckets, useBlocked = true)
    var showDiagnosticDetails by rememberSaveable { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("protection_insights_dashboard"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // 1. Protection overview
        InsightCard(
            title = "Protection overview",
            subtitle = if (isThreatShieldActive) "Session analytics while protection is active" else "Session analytics only",
            accent = accent
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                InsightStat("Observed events", formatInsightCount(analytics.totalRequests), Modifier.weight(1f))
                InsightStat("Blocked decisions", formatInsightCount(analytics.totalBlockedRequests), Modifier.weight(1f))
                InsightStat("Block rate", blockRate, Modifier.weight(1f))
            }
            Text(
                text = "Blocked decisions are not confirmed prevention. Analytics are session-only and reset when the VPN restarts.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                categories.take(6).forEach { slice ->
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.40f)
                    ) {
                        Text(
                            text = "${slice.label} ${formatInsightCount(slice.count)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }

        // 2. Activity insights
        InsightCard(
            title = "Activity insights",
            subtitle = "Observed events over the retained session window",
            accent = accent
        ) {
            if (analytics.requestTimestamps.isEmpty() && analytics.blockedTimestamps.isEmpty()) {
                Text(
                    text = "No activity recorded yet. Browse with the firewall active to fill this in.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    requestFractions.forEach { fraction ->
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height((4 + (36 * fraction).toInt()).dp)
                                .background(accent.copy(alpha = 0.45f), RoundedCornerShape(2.dp))
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    blockedFractions.forEach { fraction ->
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height((2 + (18 * fraction).toInt()).dp)
                                .background(BlockedRed.copy(alpha = 0.75f), RoundedCornerShape(2.dp))
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("24h ago", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("Now", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(
                    text = "Light bars show observed events. Red bars show blocked decisions. Only retained timestamps are shown.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            TextButton(onClick = onOpenBlockedActivity) {
                Text("Open blocked activity details")
            }
        }

        // 3. Domain insights
        InsightCard(
            title = "Domain insights",
            subtitle = "Top blocked domains with captured reason and provenance",
            accent = accent
        ) {
            if (analytics.topBlockedDomains.isEmpty()) {
                Text(
                    text = "No blocked domains recorded yet.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                analytics.topBlockedDomains.take(5).forEach { domain ->
                    DomainInsightRow(domain)
                }
                Text(
                    text = "Categories are not inferred. Only captured block reasons and list provenance are shown.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (cnameObserved > 0) {
                Text(
                    text = "CNAME observations (diagnostic): ${formatInsightCount(cnameObserved.toLong())}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // 4. Application activity
        InsightCard(
            title = "Application activity",
            subtitle = "Observed requests and blocked decisions per app",
            accent = accent
        ) {
            if (analytics.topApps.isEmpty()) {
                Text(
                    text = "No app activity recorded yet.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                analytics.topApps.take(5).forEach { app ->
                    AppInsightRow(app, loadIcon)
                }
                Text(
                    text = "Counts are observed events. Attribution confidence is not scored. App-specific rules require exact attribution.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // 5. Protection source visibility
        InsightCard(
            title = "Protection source visibility",
            subtitle = "What this device observed and what remains unavailable",
            accent = accent
        ) {
            val dnsAvailable = dnsQuic.dnsObservedQueries != null
            InsightLine(
                "DNS queries observed",
                if (dnsAvailable) formatInsightCount(dnsQuic.dnsObservedQueries ?: 0L) else "Unavailable"
            )
            InsightLine(
                "DNS blocked decisions",
                if (dnsQuic.dnsBlockedQueries != null) formatInsightCount(dnsQuic.dnsBlockedQueries ?: 0L) else "Unavailable"
            )
            InsightLine(
                "TLS/SNI inspections",
                if (sni.inspectionEvents > 0) formatInsightCount(sni.inspectionEvents.toLong()) else "No observed evidence"
            )
            InsightLine(
                "TLS/SNI blocked decisions",
                formatInsightCount(sni.confirmedBlocks.toLong())
            )
            InsightLine(
                "QUIC stripping events",
                if (dnsQuic.quicStrippedEvents != null) formatInsightCount(dnsQuic.quicStrippedEvents ?: 0L) else "Unavailable"
            )
            Text(
                text = "Coverage is limited to observed evidence. QUIC, ECH, non-TLS traffic, and unsupported IPv6 packet forms can fail open. IPv4/IPv6 split is not tracked separately.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // 6. Diagnostic insights (compact, progressive disclosure)
        InsightCard(
            title = "Diagnostic insights",
            subtitle = "Diagnostic evidence, separate from session analytics",
            accent = accent
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                SourcePill("AdBlock", AdBlockDiagnosticsHub.enabled, adEvents.size)
                SourcePill("Family", FamilyRewriteDiagnosticsHub.enabled, familyEvents.size)
                SourcePill("Adult", AdultContentFilterDiagnosticsHub.enabled, adultEvents.size)
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                SourcePill("Streaming", StreamingDiagnosticsHub.enabled, streamingEvents.size)
                SourcePill("Browser", BrowserDiagnosticsHub.enabled, browserEvents.size)
                SourcePill("CNAME", true, cnameObserved)
            }
            Text(
                text = "Diagnostic events: ${formatInsightCount(totalEvents.toLong())}. Diagnostic evidence does not authorize enforcement.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            TextButton(onClick = { showDiagnosticDetails = !showDiagnosticDetails }) {
                Text(if (showDiagnosticDetails) "Hide technical details" else "Show technical details")
            }
            AnimatedVisibility(visible = showDiagnosticDetails) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    InsightLine("SNI hostnames extracted", formatInsightCount(sni.hostnamesExtracted.toLong()))
                    InsightLine("SNI deterministic matches", formatInsightCount(sni.deterministicMatches.toLong()))
                    InsightLine("SNI allows and non-matches", formatInsightCount((sni.explicitAllows + sni.nonMatches).toLong()))
                    InsightLine("SNI fail-open and unsupported", formatInsightCount(sni.failOpen.toLong()))
                    InsightLine("SNI no-SNI observations", formatInsightCount(sni.noSni.toLong()))
                    InsightLine("SNI incomplete or unsupported", formatInsightCount((sni.incomplete + sni.unsupported + sni.notTls).toLong()))
                    Text(
                        text = "Blocked decisions are diagnostic records, not proof of remote delivery prevention.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun InsightCard(
    title: String,
    subtitle: String,
    accent: Color,
    content: @Composable () -> Unit
) {
    FrostedSurface(
        shape = RoundedCornerShape(20.dp),
        borderAccent = accent.copy(alpha = 0.24f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            content()
        }
    }
}

@Composable
private fun InsightStat(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.36f),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun InsightLine(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun SourcePill(label: String, enabled: Boolean, count: Int) {
    val color = if (enabled) EmeraldPrimary else MaterialTheme.colorScheme.onSurfaceVariant
    Surface(
        shape = CircleShape,
        color = color.copy(alpha = 0.12f),
        border = BorderStroke(0.7.dp, color.copy(alpha = 0.32f))
    ) {
        Text(
            text = "$label ${if (enabled) formatInsightCount(count.toLong()) else "off"}",
            style = MaterialTheme.typography.labelSmall,
            color = color,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun DomainInsightRow(domain: TopDomainStat) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = domain.domain,
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = buildString {
                    append(domainReasonLabel(domain.blockReason))
                    if (domain.filterListName.isNotBlank()) append(" • ${domain.filterListName}")
                    if (domain.provenance.source != AdRuleSource.UNKNOWN) append(" • ${domain.provenance.source.name}")
                    when (domain.provenance.ruleScope) {
                        AdBlockProvenance.RuleScope.GLOBAL -> append(" • Global rule")
                        AdBlockProvenance.RuleScope.APP_SPECIFIC -> append(" • App-specific rule")
                        else -> Unit
                    }
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = "${formatInsightCount(domain.hits)} hits",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun AppInsightRow(app: TopAppStat, loadIcon: suspend (String) -> ImageBitmap?) {
    val icon by produceState<ImageBitmap?>(initialValue = null, app.appPackage) {
        value = runCatching { loadIcon(app.appPackage) }.getOrNull()
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(shape = CircleShape, modifier = Modifier.size(28.dp)) {
            if (icon != null) {
                Image(bitmap = icon!!, contentDescription = null)
            } else {
                Box(modifier = Modifier.background(MaterialTheme.colorScheme.surfaceVariant))
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = app.appName.ifBlank { app.appPackage },
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${formatInsightCount(app.totalRequests)} observed • ${formatInsightCount(app.blockedRequests)} blocked",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
