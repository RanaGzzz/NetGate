package com.aistudio.netgate.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aistudio.netgate.data.network.ConnectivityCheck
import com.aistudio.netgate.ui.ConnectivityDiagnosticsViewModel
import com.aistudio.netgate.ui.theme.BlockedRed
import com.aistudio.netgate.ui.theme.LocalReducedMotion
import com.aistudio.netgate.ui.theme.MotionTokens
import com.aistudio.netgate.ui.theme.WarningAmber

@Composable
fun ConnectivityDiagnosticsCard(
    viewModel: ConnectivityDiagnosticsViewModel,
    modifier: Modifier = Modifier
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val defaultAccent = MaterialTheme.colorScheme.primary
    val allPassed = state.result?.allPassed == true
    val hasIssues = state.result != null && !allPassed
    val accent = if (hasIssues) WarningAmber else defaultAccent
    val reducedMotion = LocalReducedMotion.current

    val checkLabels = listOf("Gateway", "DNS", "Internet", "VPN", "IPv4", "IPv6")
    val resolvedChecks = state.result?.checks.orEmpty()

    ToolsMockupCardShell(
        title = "Connectivity Diagnostics",
        description = "Verify Gateway, DNS, Internet, VPN & IP",
        accent = accent,
        isActive = state.isRunning,
        hasError = hasIssues,
        cardTestTag = "connectivity_diagnostics_card",
        icon = Icons.Rounded.NetworkCheck,
        modifier = modifier
    ) {
        if (state.isRunning) {
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .clip(CircleShape),
                color = defaultAccent,
                trackColor = defaultAccent.copy(alpha = 0.16f)
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (state.result != null) Modifier.testTag("connectivity_diagnostics_result") else Modifier
                ),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                checkLabels.chunked(3).forEach { rowLabels ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        rowLabels.forEach { label ->
                            val matched: ConnectivityCheck? = resolvedChecks.firstOrNull {
                                it.name.equals(label, ignoreCase = true) ||
                                    it.name.contains(label, ignoreCase = true)
                            }
                            DiagnosticTargetPill(
                                label = label,
                                passed = matched?.passed,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
            ToolsVibrantActionPill(
                label = if (state.isRunning) "Running…" else "Run",
                onClick = { if (!state.isRunning) viewModel.run() },
                enabled = !state.isRunning,
                accent = defaultAccent,
                modifier = Modifier.testTag("connectivity_diagnostics_run")
            )
        }

        AnimatedVisibility(
            visible = state.result != null,
            enter = fadeIn(MotionTokens.cleanTween(160, isReducedMotion = reducedMotion)) +
                expandVertically(MotionTokens.emphasisSpring(isReducedMotion = reducedMotion)),
            exit = fadeOut(MotionTokens.cleanTween(100, isReducedMotion = reducedMotion)) +
                shrinkVertically(MotionTokens.emphasisSpring(isReducedMotion = reducedMotion))
        ) {
            state.result?.let { result ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("connectivity_diagnostics_status"),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = if (allPassed) {
                            "All ${result.checks.size} checks passed"
                        } else {
                            "${result.checks.count { it.passed }} of ${result.checks.size} checks passed"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (allPassed) ToolsNeonEmerald else WarningAmber
                    )
                    result.checks.forEach { check ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = check.name,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = check.detail,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (check.passed) ToolsNeonEmerald else BlockedRed
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DiagnosticTargetPill(
    label: String,
    passed: Boolean?,
    modifier: Modifier = Modifier
) {
    val pillAccent = when (passed) {
        true -> ToolsNeonEmerald
        false -> BlockedRed
        null -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.70f)
    }
    Surface(
        shape = CircleShape,
        color = toolsPillSurfaceColor(),
        border = BorderStroke(
            0.85.dp,
            when (passed) {
                true -> ToolsNeonEmerald.copy(alpha = 0.55f)
                false -> BlockedRed.copy(alpha = 0.55f)
                null -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.40f)
            }
        ),
        modifier = modifier.height(34.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Icon(
                imageVector = when (passed) {
                    true -> Icons.Rounded.Check
                    false -> Icons.Rounded.Close
                    null -> Icons.Rounded.Remove
                },
                contentDescription = null,
                tint = pillAccent,
                modifier = Modifier.size(13.dp)
            )
        }
    }
}