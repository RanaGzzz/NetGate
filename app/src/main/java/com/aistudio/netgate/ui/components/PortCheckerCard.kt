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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Router
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aistudio.netgate.R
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
    val defaultAccent = MaterialTheme.colorScheme.primary
    val hasError = state.inputError != null || state.result?.error != null
    val accent = when (state.result?.outcome) {
        PortCheckOutcome.OPEN -> ToolsNeonEmerald
        PortCheckOutcome.CLOSED -> BlockedRed
        PortCheckOutcome.FILTERED -> BlockedRed
        null -> if (hasError) BlockedRed else defaultAccent
    }
    val reducedMotion = LocalReducedMotion.current

    val resultChipText = state.result?.outcome?.let { outcome ->
        val base = when (outcome) {
            PortCheckOutcome.OPEN -> stringResource(R.string.portchecker_status_open)
            PortCheckOutcome.CLOSED -> stringResource(R.string.portchecker_status_closed)
            PortCheckOutcome.FILTERED -> stringResource(R.string.portchecker_status_filtered)
        }
        state.result?.rttMs?.let { rtt ->
            stringResource(R.string.portchecker_status_with_rtt, base, rtt)
        } ?: base
    }

    ToolsMockupCardShell(
        title = stringResource(R.string.portchecker_title),
        description = stringResource(R.string.portchecker_description),
        accent = accent,
        isActive = state.isRunning,
        hasError = hasError,
        cardTestTag = "port_checker_card",
        icon = Icons.Rounded.Router,
        headerTrailing = if (resultChipText != null) {
            {
                ToolsMockupStatusChip(
                    label = resultChipText,
                    accent = accent,
                    modifier = Modifier.testTag("port_checker_status")
                )
            }
        } else null,
        modifier = modifier
    ) {
        ToolsCompactInputPill(
            value = state.hostInput,
            onValueChange = viewModel::onHostChanged,
            prefix = stringResource(R.string.portchecker_host_prefix),
            placeholder = stringResource(R.string.portchecker_host_placeholder),
            accent = accent,
            inputTestTag = "port_checker_host_input",
            isError = state.inputError != null,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
            modifier = Modifier.fillMaxWidth()
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ToolsCompactInputPill(
                value = state.portInput,
                onValueChange = viewModel::onPortChanged,
                prefix = stringResource(R.string.portchecker_port_prefix),
                placeholder = stringResource(R.string.portchecker_port_placeholder),
                accent = accent,
                inputTestTag = "port_checker_port_input",
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Number,
                    imeAction = ImeAction.Go
                ),
                keyboardActions = KeyboardActions(onGo = { viewModel.check() }),
                modifier = Modifier.weight(1f)
            )
            ToolsVibrantActionPill(
                label = if (state.isRunning) {
                    stringResource(R.string.portchecker_action_cancel)
                } else {
                    stringResource(R.string.portchecker_action_check)
                },
                onClick = { if (state.isRunning) viewModel.cancel() else viewModel.check() },
                accent = if (state.isRunning) WarningAmber else defaultAccent,
                modifier = Modifier.testTag("port_checker_action")
            )
        }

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

        val unknownHost = stringResource(R.string.portchecker_unknown_host)
        val note = when (result.outcome) {
            PortCheckOutcome.OPEN -> stringResource(
                R.string.portchecker_note_open,
                result.address ?: unknownHost,
                result.port
            )
            PortCheckOutcome.CLOSED -> stringResource(R.string.portchecker_note_closed, result.port)
            PortCheckOutcome.FILTERED -> stringResource(R.string.portchecker_note_filtered, result.port)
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
