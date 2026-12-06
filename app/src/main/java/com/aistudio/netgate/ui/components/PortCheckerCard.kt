package com.aistudio.netgate.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aistudio.netgate.data.network.PortCheckOutcome
import com.aistudio.netgate.data.network.PortCheckResult
import com.aistudio.netgate.ui.PortCheckerViewModel
import com.aistudio.netgate.ui.theme.BlockedRed
import com.aistudio.netgate.ui.theme.LocalReducedMotion
import com.aistudio.netgate.ui.theme.MotionTokens
import com.aistudio.netgate.ui.theme.WarningAmber

@Composable
fun PortCheckerCard(
    viewModel: PortCheckerViewModel,
    modifier: Modifier = Modifier
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val hasError = state.inputError != null || state.result?.error != null
    val accent = when (state.result?.outcome) {
        PortCheckOutcome.OPEN -> ToolsNeonEmerald
        PortCheckOutcome.CLOSED -> BlockedRed
        PortCheckOutcome.FILTERED -> BlockedRed
        null -> if (hasError) BlockedRed else ToolsNeonCyan
    }
    val reducedMotion = LocalReducedMotion.current

    ToolsMockupCardShell(
        title = "Port Checker",
        description = "Test TCP reachability on a host & port",
        accent = accent,
        isActive = state.isRunning,
        hasError = hasError,
        cardTestTag = "port_checker_card",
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
                inputTestTag = "port_checker_host_input",
                isError = state.inputError != null,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                keyboardActions = KeyboardActions(onGo = { viewModel.check() }),
                modifier = Modifier.weight(1f)
            )
            ToolsCompactInputPill(
                value = state.portInput,
                onValueChange = viewModel::onPortChanged,
                prefix = "Port",
                placeholder = ":443",
                accent = accent,
                inputTestTag = "port_checker_port_input",
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Number,
                    imeAction = ImeAction.Go
                ),
                keyboardActions = KeyboardActions(onGo = { viewModel.check() }),
                modifier = Modifier.width(86.dp)
            )
            val resultChipText = state.result?.outcome?.let { outcome ->
                val base = when (outcome) {
                    PortCheckOutcome.OPEN -> "OPEN"
                    PortCheckOutcome.CLOSED -> "CLOSED"
                    PortCheckOutcome.FILTERED -> "FILTERED"
                }
                state.result?.rttMs?.let { "$base • ${it}ms" } ?: base
            }
            if (resultChipText != null) {
                ToolsMockupStatusChip(
                    label = resultChipText,
                    accent = accent,
                    modifier = Modifier.testTag("port_checker_status")
                )
            }
            ToolsVibrantActionPill(
                label = if (state.isRunning) "Cancel" else "Check",
                onClick = { if (state.isRunning) viewModel.cancel() else viewModel.check() },
                accent = if (state.isRunning) WarningAmber else ToolsNeonCyan,
                modifier = Modifier.testTag("port_checker_action")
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

        state.inputError?.let { message ->
            Text(
                text = message,
                style = MaterialTheme.typography.labelSmall,
                color = BlockedRed,
                modifier = Modifier.testTag("port_checker_status")
            )
        }

        AnimatedVisibility(
            visible = state.result != null,
            enter = fadeIn(MotionTokens.cleanTween(160, isReducedMotion = reducedMotion)) +
                expandVertically(MotionTokens.emphasisSpring(isReducedMotion = reducedMotion)),
            exit = fadeOut(MotionTokens.cleanTween(100, isReducedMotion = reducedMotion)) +
                shrinkVertically(MotionTokens.emphasisSpring(isReducedMotion = reducedMotion))
        ) {
            state.result?.let { result -> PortCheckResultBody(result) }
        }
    }
}

@Composable
private fun PortCheckResultBody(result: PortCheckResult) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("port_checker_result"),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        val error = result.error
        if (error != null) {
            Text(error, style = MaterialTheme.typography.bodySmall, color = BlockedRed)
            return@Column
        }

        val note = when (result.outcome) {
            PortCheckOutcome.OPEN -> "TCP connection accepted on ${result.address ?: "host"}:${result.port}."
            PortCheckOutcome.CLOSED -> "Connection refused on port ${result.port}."
            PortCheckOutcome.FILTERED -> "No response — port ${result.port} may be filtered."
            null -> null
        }
        note?.let {
            Text(
                text = it,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
