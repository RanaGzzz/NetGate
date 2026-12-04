package com.aistudio.netgate.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.aistudio.netgate.health.HealthAction
import com.aistudio.netgate.health.HealthCheckItem
import com.aistudio.netgate.health.HealthReport
import com.aistudio.netgate.health.HealthSeverity
import com.aistudio.netgate.ui.theme.BlockedRed
import com.aistudio.netgate.ui.theme.EmeraldPrimary
import com.aistudio.netgate.ui.theme.WarningAmber
import com.aistudio.netgate.ui.theme.WifiAccent
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Health assessment card shown at the top of the Services tab.
 *
 * Shows the overall verdict, the timestamp of the last evaluation and one compact row per check
 * with its observed explanation and (where safe) a recommended action. Checks that are "not
 * checked" / "not supported" stay visible so the verdict is never over-read.
 */
@Composable
internal fun HealthCheckCard(
    report: HealthReport?,
    onRecheck: () -> Unit,
    onAction: (HealthAction) -> Unit,
    modifier: Modifier = Modifier
) {
    val overall = report?.overall ?: HealthSeverity.NOT_CHECKED
    val accent = severityColor(overall)
    val ordered = report?.items?.sortedBy { severityRank(it.severity) }

    FrostedSurface(
        shape = RoundedCornerShape(22.dp),
        borderAccent = accent.copy(alpha = 0.55f),
        modifier = modifier
            .fillMaxWidth()
            .testTag("sysperf_health_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(
                        imageVector = Icons.Rounded.FavoriteBorder,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "NetGate Health",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = when {
                                report == null -> "Evaluating…"
                                else -> "${report.actionRequiredCount} action(s) needed"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                SysPerfStatusPill(label = overall.label, accent = accent)
            }

            if (report == null) {
                Text(
                    text = "Collecting runtime state, permissions and database access…",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                val healthy = report.count(HealthSeverity.HEALTHY)
                val warnings = report.count(HealthSeverity.WARNING)
                val critical = report.count(HealthSeverity.CRITICAL)
                val unchecked = report.count(HealthSeverity.NOT_CHECKED)
                val unsupported = report.count(HealthSeverity.NOT_SUPPORTED)
                Text(
                    text = "$healthy healthy • $warnings warning • $critical critical • " +
                        "$unchecked not checked • $unsupported not supported",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                ordered.orEmpty().forEach { item ->
                    HealthRow(item = item, onAction = onAction)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = report?.let {
                        "Checked ${formatCheckedAt(it.checkedAtMs)}"
                    } ?: "",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                TextButton(
                    onClick = onRecheck,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier.testTag("sysperf_health_recheck")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Re-check", style = MaterialTheme.typography.labelMedium)
                }
            }

            Text(
                text = "Healthy means a runtime signal was observed (tunnel active, engine counters " +
                    "moving, proxy listening or database read). A preference being on is never counted.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun HealthRow(item: HealthCheckItem, onAction: (HealthAction) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("sysperf_health_item_${item.id}"),
        verticalAlignment = Alignment.Top
    ) {
        Box(
            modifier = Modifier
                .padding(top = 5.dp)
                .size(8.dp)
                .clip(CircleShape)
                .background(severityColor(item.severity))
        )
        Spacer(modifier = Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = item.severity.label,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = severityColor(item.severity)
                )
            }
            Spacer(modifier = Modifier.height(1.dp))
            Text(
                text = item.explanation,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            item.action?.let { action ->
                Spacer(modifier = Modifier.height(4.dp))
                OutlinedButton(
                    onClick = { onAction(action) },
                    shape = CircleShape,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 2.dp),
                    modifier = Modifier
                        .height(34.dp)
                        .testTag("sysperf_health_action_${item.id}")
                ) {
                    Text(action.label, style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}

private fun severityRank(severity: HealthSeverity): Int = when (severity) {
    HealthSeverity.CRITICAL -> 0
    HealthSeverity.WARNING -> 1
    HealthSeverity.NOT_SUPPORTED -> 2
    HealthSeverity.NOT_CHECKED -> 3
    HealthSeverity.HEALTHY -> 4
}

internal fun severityColor(severity: HealthSeverity): Color = when (severity) {
    HealthSeverity.HEALTHY -> EmeraldPrimary
    HealthSeverity.WARNING -> WarningAmber
    HealthSeverity.CRITICAL -> BlockedRed
    HealthSeverity.NOT_CHECKED -> WifiAccent
    HealthSeverity.NOT_SUPPORTED -> WifiAccent
}

private fun formatCheckedAt(timestampMs: Long): String =
    runCatching {
        SimpleDateFormat("HH:mm:ss", Locale.US).format(Date(timestampMs))
    }.getOrDefault("just now")
