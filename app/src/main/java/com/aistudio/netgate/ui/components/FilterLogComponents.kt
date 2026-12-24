package com.aistudio.netgate.ui.components
import io.eyram.iconsax.R as IconsaxR
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.graphics.vector.ImageVector

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.toClipEntry
import kotlinx.coroutines.launch
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aistudio.netgate.data.model.AdBlockDiagnosticCompleteness
import com.aistudio.netgate.data.model.AdBlockDiagnosticEvent
import com.aistudio.netgate.service.DiagnosticCorrelationEngine
import com.aistudio.netgate.data.model.AdBlockDiagnosticOrigin
import com.aistudio.netgate.data.model.DiagnosticEvidenceCategory
import com.aistudio.netgate.data.model.DiagnosticEvidenceClassifier
import com.aistudio.netgate.data.model.AdBlockDiagnosticDecision
import com.aistudio.netgate.data.model.AdBlockProvenance
import com.aistudio.netgate.data.model.AdBlockReason
import com.aistudio.netgate.data.model.AdRuleSource
import com.aistudio.netgate.data.model.DnsQueryLogEntry
import com.aistudio.netgate.service.dns.CnameObservation
import com.aistudio.netgate.service.dns.CnameObservationStatus
import com.aistudio.netgate.data.model.DnsQueryStatus
import com.aistudio.netgate.data.model.TempAllowDuration
import com.aistudio.netgate.ui.theme.BlockedRed
import com.aistudio.netgate.ui.theme.LocalAnimationPolicy
import com.aistudio.netgate.ui.theme.rememberLifecycleMotionProgress
import com.aistudio.netgate.ui.theme.DataAccent
import com.aistudio.netgate.ui.theme.EmeraldPrimary
import com.aistudio.netgate.ui.theme.WarningAmber
import com.aistudio.netgate.ui.theme.WifiAccent
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun FilterLogEntryCard(
    entry: DnsQueryLogEntry,
    onAllowTemporarily: (domain: String, duration: TempAllowDuration) -> Unit,
    onAllowPermanently: (domain: String) -> Unit,
    onBlockPermanently: (domain: String) -> Unit,
    onReportFalsePositive: (domain: String) -> Unit,
    onNotifyCopied: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val clipboard = LocalClipboard.current
    val coroutineScope = rememberCoroutineScope()
    var isExpanded by rememberSaveable { mutableStateOf(false) }
    var isAllowMenuOpen by rememberSaveable { mutableStateOf(false) }
    var showFalsePositiveDialog by rememberSaveable { mutableStateOf(false) }

    val isBlocked = entry.status == DnsQueryStatus.BLOCKED_AD ||
        entry.status == DnsQueryStatus.BLOCKED_WEBSITE ||
        entry.status == DnsQueryStatus.BLOCKED_HTTPS ||
        entry.status == DnsQueryStatus.BLOCKED_APP

    val accent = when {
        entry.blockReason == AdBlockReason.MALWARE || entry.blockReason == AdBlockReason.PHISHING -> BlockedRed
        isBlocked -> BlockedRed
        entry.status == DnsQueryStatus.SAFE_REWRITE -> WifiAccent
        entry.status == DnsQueryStatus.PASSTHROUGH -> DataAccent
        else -> EmeraldPrimary
    }

    FrostedSurface(
        shape = RoundedCornerShape(16.dp),
        borderAccent = accent.copy(alpha = 0.35f),
        enableBackdropBlur = false,
        publishDiagnostics = false,
        pressFeedback = false,
        modifier = modifier
            .fillMaxWidth()
            .testTag("filter_log_entry_${entry.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { isExpanded = !isExpanded },
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = accent.copy(alpha = 0.14f),
                    modifier = Modifier.size(36.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        val filterPolicy = LocalAnimationPolicy.current
                        val filterProgress = rememberLifecycleMotionProgress(
                            active = filterPolicy.infiniteAnimationsEnabled,
                            durationMillis = if (isBlocked) 1200 else 2600,
                            label = "filter_log_entry_scan"
                        ).value
                        IconsaxTwoToneIcon(
                            imageVector = when {
                                isBlocked -> ImageVector.vectorResource(id = IconsaxR.drawable.twotone_forbidden)
                                entry.status == DnsQueryStatus.SAFE_REWRITE -> ImageVector.vectorResource(id = IconsaxR.drawable.twotone_security)
                                else -> ImageVector.vectorResource(id = IconsaxR.drawable.twotone_tick_circle)
                            },
                            contentDescription = if (isBlocked) "Blocked" else "Allowed",
                iconSize = 18.dp,
                            primaryColor = accent, secondaryColor = accent.copy(alpha = 0.5f),
                            modifier = Modifier.size(18.dp)
                        )
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val edge = 2.5.dp.toPx()
                            val scanX = edge + filterProgress * (size.width - edge * 2f)
                            drawLine(
                                color = accent.copy(alpha = if (isBlocked) 0.40f else 0.30f),
                                start = Offset(scanX, edge),
                                end = Offset(scanX, size.height - edge),
                                strokeWidth = 5.dp.toPx(),
                                cap = StrokeCap.Round
                            )
                            drawLine(
                                color = accent.copy(alpha = if (isBlocked) 0.95f else 0.85f),
                                start = Offset(scanX, edge),
                                end = Offset(scanX, size.height - edge),
                                strokeWidth = 2.2.dp.toPx(),
                                cap = StrokeCap.Round
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.width(10.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = entry.domain,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (entry.hitCount > 1) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                            ) {
                                Text(
                                    text = "×${entry.hitCount}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(2.dp))

                    val appBadgeLabel = entry.appName.ifBlank { entry.appPackage }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = accent.copy(alpha = 0.16f)
                        ) {
                            Text(
                                text = if (isBlocked) "BLOCKED" else "ALLOWED",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = accent,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                            )
                        }

                        if (appBadgeLabel.isNotBlank()) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                            ) {
                                Text(
                                    text = appBadgeLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                )
                            }
                        } else if (entry.blockReason != AdBlockReason.NONE) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                            ) {
                                Text(
                                    text = entry.blockReason.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                )
                            }
                        }

                        Text(
                            text = formatTimeHms(entry.timestampMs),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(modifier = Modifier.width(6.dp))

                IconButton(
                    onClick = { isExpanded = !isExpanded },
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    IconsaxTwoToneIcon(
                        imageVector = if (isExpanded) ImageVector.vectorResource(id = IconsaxR.drawable.twotone_arrow_up) else ImageVector.vectorResource(id = IconsaxR.drawable.twotone_arrow_down),
                        contentDescription = if (isExpanded) "Collapse" else "Expand details",
                iconSize = 24.dp,
                        primaryColor = MaterialTheme.colorScheme.onSurfaceVariant, secondaryColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                    )
                }
            }

            // Expanded metadata details
            AnimatedVisibility(visible = isExpanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(6.dp)) {
                            // Full URL
                            if (entry.fullUrl.isNotBlank()) {
                                Row(verticalAlignment = Alignment.Top) {
                                    IconsaxTwoToneIcon(
                                        imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_link),
                                        contentDescription = null,
                iconSize = 14.dp,
                                        primaryColor = MaterialTheme.colorScheme.onSurfaceVariant, secondaryColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                                        modifier = Modifier
                                            .size(14.dp)
                                            .padding(top = 2.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = entry.fullUrl,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                            }

                            // App Name
                            val appLabel = entry.appName.ifBlank { entry.appPackage.ifBlank { "System / Network" } }
                            Text(
                                text = "App: $appLabel",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            // Filter list responsible
                            val listLabel = entry.filterListName.ifBlank { entry.reason }
                            Text(
                                text = "Filter: $listLabel",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            val sourceLabel = when (entry.provenance.source) {
                                AdRuleSource.BUILTIN_CORE -> "Core protection"
                                AdRuleSource.FILTER_LIST -> "Downloaded filter list"
                                AdRuleSource.CUSTOM_RULE -> "Custom rule"
                                AdRuleSource.URL_PATH -> "URL path filter"
                                AdRuleSource.YOUTUBE_RULE -> "YouTube rule"
                                AdRuleSource.UNKNOWN -> "Unknown"
                            }
                            Text(
                                text = "Source: $sourceLabel",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.testTag("filter_log_provenance_source_${entry.id}")
                            )

                            if (entry.provenance.sourceListTitle.isNotBlank()) {
                                Text(
                                    text = "List: ${entry.provenance.sourceListTitle}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            if (entry.provenance.matchedRuleDomain.isNotBlank()) {
                                Text(
                                    text = "Matched rule: ${entry.provenance.matchedRuleDomain}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            if (entry.provenance.ruleIdentifier.isNotBlank()) {
                                Text(
                                    text = "Rule ID: ${entry.provenance.ruleIdentifier}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            val decisionLabel = when {
                                isBlocked -> "Blocked"
                                entry.status == DnsQueryStatus.SAFE_REWRITE -> "Rewritten"
                                entry.status == DnsQueryStatus.PASSTHROUGH -> "Passed through"
                                else -> "Allowed"
                            }
                            Text(
                                text = "Decision: $decisionLabel",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.testTag("filter_log_decision_${entry.id}")
                            )
                            Text(
                                text = "Matched host: ${entry.domain}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "Precedence: $sourceLabel",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "App attribution: ${entry.appAttribution?.type?.name?.lowercase()?.replaceFirstChar { it.uppercase() } ?: "Unknown"}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.testTag("filter_log_app_attribution_${entry.id}")
                            )
                            val evidenceLabel = when {
                                isBlocked && entry.provenance.source != AdRuleSource.UNKNOWN && (
                                    entry.provenance.matchedRuleDomain.isNotBlank() ||
                                        entry.provenance.ruleIdentifier.isNotBlank() ||
                                        entry.filterListName.isNotBlank()
                                ) -> "Confirmed enforcement decision"
                                isBlocked -> "Confirmed block with incomplete provenance"
                                entry.status == DnsQueryStatus.SAFE_REWRITE || entry.status == DnsQueryStatus.PASSTHROUGH -> "Diagnostic observation"
                                entry.cnameObservation.status == CnameObservationStatus.OBSERVED -> "Inferred candidate (CNAME)"
                                else -> "Unknown or unavailable evidence"
                            }
                            Text(
                                text = "Evidence: $evidenceLabel",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.testTag("filter_log_evidence_${entry.id}")
                            )
                            val diagnosticDecision = if (isBlocked) {
                                AdBlockDiagnosticDecision.BLOCKED
                            } else if (entry.status == DnsQueryStatus.SAFE_REWRITE) {
                                AdBlockDiagnosticDecision.REWRITTEN
                            } else if (entry.status == DnsQueryStatus.PASSTHROUGH) {
                                AdBlockDiagnosticDecision.PASSTHROUGH
                            } else {
                                AdBlockDiagnosticDecision.ALLOWED
                            }
                            val diagnosticEvent = AdBlockDiagnosticEvent(
                                id = entry.id,
                                timestampMs = entry.timestampMs,
                                origin = AdBlockDiagnosticOrigin.DNS,
                                domain = entry.domain.trim().trimEnd('.').lowercase(),
                                decision = diagnosticDecision,
                                blockReason = entry.blockReason,
                                provenance = entry.provenance,
                                filterListName = entry.filterListName,
                                appPackage = entry.appPackage,
                                appName = entry.appName,
                                appAttribution = entry.appAttribution,
                                cnameObservation = entry.cnameObservation
                            )
                            val evidenceCategory = DiagnosticEvidenceClassifier.categoryFor(diagnosticEvent)
                            Text(
                                text = "Evidence category: ${evidenceCategory.name.lowercase().replaceFirstChar { it.uppercase() }.replace('_', ' ')}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.testTag("filter_log_evidence_category_${entry.id}")
                            )
                            val explanation = when (evidenceCategory) {
                                DiagnosticEvidenceCategory.CONFIRMED_ENFORCEMENT ->
                                    if (isBlocked) "Confirmed enforcement decision based on the recorded policy and rule evidence."
                                    else "Confirmed policy decision based on the recorded evidence."
                                DiagnosticEvidenceCategory.OBSERVED_BEHAVIOR ->
                                    "Observed network or policy behavior. This is not a confirmed block."
                                DiagnosticEvidenceCategory.INFERRED_CANDIDATE ->
                                    "Inferred candidate evidence only. This is not confirmed."
                                DiagnosticEvidenceCategory.UNKNOWN_UNAVAILABLE ->
                                    "Evidence is unavailable or incomplete. Missing evidence is not proof of absence."
                                DiagnosticEvidenceCategory.UNSUPPORTED_PATH ->
                                    "The inspection path is unsupported for this traffic."
                            }
                            Text(
                                text = "Explanation: $explanation",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.testTag("filter_log_explanation_${entry.id}")
                            )
                            var showCorrelationSheet by remember { mutableStateOf(false) }
                            androidx.compose.material3.TextButton(
                                onClick = { showCorrelationSheet = true },
                                modifier = Modifier.testTag("filter_log_correlation_button_${entry.id}")
                            ) {
                                Text("Diagnostic details")
                            }
                            if (showCorrelationSheet) {
                                val correlationResult = remember(entry.id) {
                                    DiagnosticCorrelationEngine.correlate(diagnosticEvent)
                                }
                                DiagnosticCorrelationBottomSheet(
                                    result = correlationResult,
                                    onDismiss = { showCorrelationSheet = false }
                                )
                            }
                            if (entry.provenance.source == AdRuleSource.UNKNOWN || entry.filterListName.isBlank() && entry.provenance.sourceListTitle.isBlank()) {
                                Text(
                                    text = "Limitation: provenance is unavailable for this entry.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            val completeness = AdBlockDiagnosticCompleteness.classify(
                                decision = diagnosticDecision,
                                blockReason = entry.blockReason,
                                provenance = entry.provenance,
                                filterListName = entry.filterListName
                            )
                            Text(
                                text = "Attribution: ${completeness.name.lowercase().replaceFirstChar { it.uppercase() }}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.testTag("filter_log_provenance_completeness_${entry.id}")
                            )

                            if (entry.latencyMicros > 0L) {
                                val latMs = if (entry.latencyMicros < 1000L) "< 1 ms" else "${entry.latencyMicros / 1000L} ms"
                                Text(
                                    text = "Lookup Latency: $latMs",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = EmeraldPrimary
                                )
                            }

                            // CNAME observation is diagnostic only. It is never a confirmed tracker.
                            val cnameObservation = entry.cnameObservation
                            val cnameText = when (cnameObservation.status) {
                                CnameObservationStatus.OBSERVED -> {
                                    val chain = cnameObservation.chain.joinToString(" -> ")
                                    val ttls = cnameObservation.links.joinToString(", ") { "${it.ttlSeconds}s" }
                                    buildString {
                                        append("CNAME observation: $chain")
                                        if (ttls.isNotBlank()) append(" (TTLs: $ttls)")
                                        cnameObservation.finalTarget?.let { append("; final target: $it") }
                                    }
                                }
                                CnameObservationStatus.NONE -> "CNAME observation: none observed"
                                CnameObservationStatus.UNAVAILABLE -> "CNAME evidence: unavailable"
                            }
                            Text(
                                text = cnameText,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.testTag("filter_log_cname_${entry.id}")
                            )
                            Text(
                                text = "CNAME target is not a confirmed tracker.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Allow / Block are full-size primary actions; the utility icons sit under them.
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                        // Action 1: Allow (Temporary / Permanent)
                        Box(modifier = Modifier.weight(1f)) {
                            OutlinedButton(
                                onClick = { isAllowMenuOpen = true },
                                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                shape = RoundedCornerShape(12.dp),
                                border = androidx.compose.foundation.BorderStroke(1.dp, EmeraldPrimary.copy(alpha = 0.55f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 44.dp)
                                    .testTag("filter_log_action_allow_${entry.domain}")
                            ) {
                                IconsaxTwoToneIcon(
                                    imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_tick_circle),
                                    contentDescription = null,
                iconSize = 18.dp,
                                    modifier = Modifier.size(18.dp),
                                    primaryColor = EmeraldPrimary, secondaryColor = EmeraldPrimary.copy(alpha = 0.5f)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Allow", style = MaterialTheme.typography.labelLarge, color = EmeraldPrimary)
                            }

                            GlassDropdownMenu(
                                expanded = isAllowMenuOpen,
                                onDismissRequest = { isAllowMenuOpen = false }
                            ) {
                                GlassDropdownMenuItem(
                                    text = "Allow for 1 Hour",
                                    leadingIcon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_timer),
                                    leadingIconTint = WifiAccent,
                                    onClick = {
                                        isAllowMenuOpen = false
                                        onAllowTemporarily(entry.domain, TempAllowDuration.ONE_HOUR)
                                    },
                                    modifier = Modifier.testTag("allow_1_hour_${entry.domain}")
                                )
                                GlassDropdownMenuItem(
                                    text = "Allow for 24 Hours",
                                    leadingIcon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_timer),
                                    leadingIconTint = WifiAccent,
                                    onClick = {
                                        isAllowMenuOpen = false
                                        onAllowTemporarily(entry.domain, TempAllowDuration.TWENTY_FOUR_HOURS)
                                    },
                                    modifier = Modifier.testTag("allow_24_hours_${entry.domain}")
                                )
                                GlassDropdownMenuItem(
                                    text = "Allow for 7 Days",
                                    leadingIcon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_timer),
                                    leadingIconTint = WifiAccent,
                                    onClick = {
                                        isAllowMenuOpen = false
                                        onAllowTemporarily(entry.domain, TempAllowDuration.SEVEN_DAYS)
                                    },
                                    modifier = Modifier.testTag("allow_7_days_${entry.domain}")
                                )
                                GlassDropdownMenuItem(
                                    text = "Permanent Allow",
                                    leadingIcon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_tick_circle),
                                    leadingIconTint = EmeraldPrimary,
                                    onClick = {
                                        isAllowMenuOpen = false
                                        onAllowPermanently(entry.domain)
                                    },
                                    modifier = Modifier.testTag("allow_permanent_${entry.domain}")
                                )
                            }
                        }

                        // Action 2: Permanent Block
                        OutlinedButton(
                            onClick = { onBlockPermanently(entry.domain) },
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            shape = RoundedCornerShape(12.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, BlockedRed.copy(alpha = 0.55f)),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 44.dp)
                                .testTag("filter_log_action_block_${entry.domain}")
                        ) {
                            IconsaxTwoToneIcon(
                                imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_forbidden),
                                contentDescription = null,
                iconSize = 18.dp,
                                modifier = Modifier.size(18.dp),
                                primaryColor = BlockedRed, secondaryColor = BlockedRed.copy(alpha = 0.5f)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Block", style = MaterialTheme.typography.labelLarge, color = BlockedRed)
                        }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                        // Action 3: Copy Domain
                        IconButton(
                            onClick = {
                                coroutineScope.launch {
                                    clipboard.setClipEntry(android.content.ClipData.newPlainText("domain", entry.domain).toClipEntry())
                                }
                                onNotifyCopied("Copied ${entry.domain} to clipboard")
                            },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("filter_log_action_copy_${entry.domain}")
                        ) {
                            IconsaxTwoToneIcon(
                                imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_copy),
                                contentDescription = "Copy domain",
                iconSize = 18.dp,
                                primaryColor = MaterialTheme.colorScheme.onSurfaceVariant, secondaryColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        // Action 4: Whois Lookup
                        IconButton(
                            onClick = {
                                openBrowserSafe(context, "https://who.is/whois/${entry.domain}")
                            },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("filter_log_action_whois_${entry.domain}")
                        ) {
                            IconsaxTwoToneIcon(
                                imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_export),
                                contentDescription = "Whois Lookup",
                iconSize = 18.dp,
                                primaryColor = MaterialTheme.colorScheme.onSurfaceVariant, secondaryColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        // Action 5: VirusTotal Scan
                        IconButton(
                            onClick = {
                                openBrowserSafe(context, "https://www.virustotal.com/gui/domain/${entry.domain}")
                            },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("filter_log_action_virustotal_${entry.domain}")
                        ) {
                            IconsaxTwoToneIcon(
                                imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_security),
                                contentDescription = "VirusTotal Scan",
                iconSize = 18.dp,
                                primaryColor = MaterialTheme.colorScheme.onSurfaceVariant, secondaryColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        // Action 6: Report False Positive
                        IconButton(
                            onClick = { showFalsePositiveDialog = true },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("filter_log_action_false_positive_${entry.domain}")
                        ) {
                            IconsaxTwoToneIcon(
                                imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_message),
                                contentDescription = "Report False Positive",
                iconSize = 18.dp,
                                primaryColor = MaterialTheme.colorScheme.onSurfaceVariant, secondaryColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        }
                    }
                }
            }
        }
    }

    if (showFalsePositiveDialog) {
        FrostedAlertDialog(
            onDismissRequest = { showFalsePositiveDialog = false },
            title = { Text("Report False Positive?") },
            text = {
                Text(
                    "Report ${entry.domain} as incorrectly blocked? This will automatically add a permanent allow rule so the site functions normally."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showFalsePositiveDialog = false
                        onReportFalsePositive(entry.domain)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary)
                ) {
                    Text("Report & Allow")
                }
            },
            dismissButton = {
                TextButton(onClick = { showFalsePositiveDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

private fun openBrowserSafe(context: Context, url: String) {
    runCatching {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }.onFailure {
        com.aistudio.netgate.service.NotificationCenter.recordMessage("Unable to open web browser", context)
    }
}

private fun formatTimeHms(millis: Long): String {
    return SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(millis))
}
