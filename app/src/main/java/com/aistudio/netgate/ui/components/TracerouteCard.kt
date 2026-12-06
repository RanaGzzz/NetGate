package com.aistudio.netgate.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aistudio.netgate.data.network.TracerouteFamily
import com.aistudio.netgate.data.network.TracerouteHopOutcome
import com.aistudio.netgate.data.network.TracerouteResult
import com.aistudio.netgate.ui.TracerouteViewModel
import com.aistudio.netgate.ui.theme.BlockedRed
import com.aistudio.netgate.ui.theme.LocalReducedMotion
import com.aistudio.netgate.ui.theme.MotionTokens
import com.aistudio.netgate.ui.theme.WarningAmber

/**
 * Traceroute tool card: ICMP probes with a growing TTL, one row per hop.
 */
@Composable
fun TracerouteCard(
    viewModel: TracerouteViewModel,
    modifier: Modifier = Modifier
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val hasError = state.inputError != null || state.result?.error != null
    val accent = if (hasError) BlockedRed else ToolsNeonCyan
    val reducedMotion = LocalReducedMotion.current

    ToolsMockupCardShell(
        title = "Traceroute",
        description = "Trace network hops with growing TTL",
        accent = accent,
        isActive = state.isRunning,
        hasError = hasError,
        cardTestTag = "traceroute_card",
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            ToolsCompactInputPill(
                value = state.hostInput,
                onValueChange = viewModel::onHostChanged,
                prefix = "Host",
                placeholder = "1.1.1.1",
                accent = accent,
                inputTestTag = "traceroute_host_input",
                isError = state.inputError != null,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                keyboardActions = KeyboardActions(onGo = { viewModel.trace() }),
                modifier = Modifier.weight(1f)
            )
            ToolsCompactSegmentedCapsule(
                options = TracerouteFamily.entries,
                selected = state.family,
                labelFor = { it.label },
                testTagFor = { "traceroute_family_${it.label}" },
                accent = accent,
                onSelect = viewModel::onFamilySelected
            )
            ToolsVibrantActionPill(
                label = if (state.isRunning) "Cancel" else "Trace",
                onClick = { if (state.isRunning) viewModel.cancel() else viewModel.trace() },
                accent = if (state.isRunning) WarningAmber else ToolsNeonCyan,
                modifier = Modifier.testTag("traceroute_action")
            )
        }

        if (state.isRunning) {
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .clip(CircleShape),
                color = ToolsNeonCyan,
                trackColor = ToolsNeonCyan.copy(alpha = 0.16f)
            )
        }

        val statusText = when {
            state.inputError != null -> state.inputError!!
            state.isRunning -> "Tracing…"
            state.result?.error != null -> state.result!!.error!!
            state.result != null -> if (state.result!!.reached) "Destination reached" else "Destination not reached"
            else -> null
        }
        if (statusText != null) {
            Text(
                text = statusText,
                style = MaterialTheme.typography.labelSmall,
                color = if (hasError) BlockedRed else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag("traceroute_status")
            )
        }

        AnimatedVisibility(
            visible = state.result != null,
            enter = fadeIn(MotionTokens.cleanTween(160, isReducedMotion = reducedMotion)) +
                expandVertically(MotionTokens.emphasisSpring(isReducedMotion = reducedMotion)),
            exit = fadeOut(MotionTokens.cleanTween(100, isReducedMotion = reducedMotion)) +
                shrinkVertically(MotionTokens.emphasisSpring(isReducedMotion = reducedMotion))
        ) {
            state.result?.let { result -> TracerouteResultBody(result) }
        }
    }
}

@Composable
private fun TracerouteResultBody(result: TracerouteResult) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("traceroute_result"),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        val error = result.error
        if (error != null) {
            Text(error, style = MaterialTheme.typography.bodySmall, color = BlockedRed)
            return@Column
        }

        result.hops.forEach { hop ->
            val dotColor = when (hop.outcome) {
                TracerouteHopOutcome.DESTINATION -> ToolsNeonEmerald
                TracerouteHopOutcome.HOP -> ToolsNeonEmerald.copy(alpha = 0.85f)
                TracerouteHopOutcome.TIMEOUT -> WarningAmber
            }
            val rttColor = when {
                hop.rttMs == null -> MaterialTheme.colorScheme.onSurfaceVariant
                hop.rttMs <= 80 -> ToolsNeonEmerald
                hop.rttMs <= 160 -> WarningAmber
                else -> BlockedRed
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(dotColor)
                )
                Text(
                    text = "Hop ${hop.ttl}",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.width(48.dp)
                )
                Text(
                    text = when (hop.outcome) {
                        TracerouteHopOutcome.TIMEOUT -> "*"
                        else -> hop.address ?: result.targetAddress ?: "*"
                    },
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = hop.rttMs?.let { "$it ms" } ?: "—",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                    fontWeight = FontWeight.SemiBold,
                    color = rttColor
                )
            }
        }

        result.notes.forEach { note ->
            Text(
                text = note,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
