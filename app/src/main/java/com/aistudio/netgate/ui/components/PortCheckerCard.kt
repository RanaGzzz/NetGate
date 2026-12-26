package com.aistudio.netgate.ui.components
import io.eyram.iconsax.R as IconsaxR
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.graphics.vector.ImageVector

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Offset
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
import com.aistudio.netgate.ui.theme.LocalAnimationPolicy
import com.aistudio.netgate.ui.theme.LocalReducedMotion
import com.aistudio.netgate.ui.theme.rememberLifecycleMotionProgress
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
    val portHistory = remember { mutableStateMapOf<Int, PortProbeBadgeState>() }
    LaunchedEffect(state.result) {
        val res = state.result
        if (res != null && res.error == null && res.outcome != null) {
            portHistory[res.port] = PortProbeBadgeState(
                port = res.port,
                outcome = res.outcome,
                rttMs = res.rttMs
            )
        }
    }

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
        iconSlot = {
            PortCheckerAnimatedIconBadge(
                accent = accent,
                isRunning = state.isRunning,
                outcome = state.result?.outcome
            )
        },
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
            horizontalArrangement = Arrangement.spacedBy(4.dp)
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

        PortStatusPillMatrix(
            selectedPort = state.portInput,
            activeCheckingPort = if (state.isRunning) state.portInput.trim().toIntOrNull() else null,
            history = portHistory,
            accent = accent,
            onSelectPort = { port -> viewModel.onPortChanged(port.toString()) }
        )

        if (state.isRunning) {
            NetGateLinearProgressIndicator(
                height = 3.dp,
                modifier = Modifier.fillMaxWidth()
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
        verticalArrangement = Arrangement.spacedBy(0.dp)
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

@Composable
private fun PortCheckerAnimatedIconBadge(
    accent: Color,
    isRunning: Boolean,
    outcome: PortCheckOutcome?
) {
    val isDark = com.aistudio.netgate.ui.theme.LocalIsDarkTheme.current
    val animationPolicy = LocalAnimationPolicy.current
    val neutral = MaterialTheme.colorScheme.onSurfaceVariant
    val duration = if (isRunning) 900 else 3000
    val progress = rememberLifecycleMotionProgress(
        active = animationPolicy.infiniteAnimationsEnabled,
        durationMillis = duration,
        label = "port_checker_icon"
    ).value

    Surface(
        shape = CircleShape,
        color = accent.copy(alpha = if (isDark) 0.18f else 0.12f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.38f)),
        modifier = Modifier.size(38.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val bodyW = size.width * 0.62f
                val bodyH = size.height * 0.52f
                val bodyLeft = (size.width - bodyW) / 2f
                val bodyTop = (size.height - bodyH) / 2f
                val portCount = 4
                val portW = bodyW / (portCount * 2f - 1f)
                val portGap = portW
                val resultColor = when (outcome) {
                    PortCheckOutcome.OPEN -> ToolsNeonEmerald
                    PortCheckOutcome.CLOSED -> BlockedRed
                    PortCheckOutcome.FILTERED -> BlockedRed
                    null -> accent
                }
                for (i in 0 until portCount) {
                    val x = bodyLeft + i * (portW + portGap)
                    val phase = (progress * portCount).toInt().coerceIn(0, portCount)
                    val open = if (outcome == null) {
                        // idle: subtle sequential open/close
                        i < phase
                    } else {
                        outcome == PortCheckOutcome.OPEN
                    }
                    val portH = if (open) bodyH else bodyH * 0.45f
                    val portTop = bodyTop + (bodyH - portH)
                    val color = if (outcome == null) {
                        if (open) accent.copy(alpha = 0.7f) else neutral.copy(alpha = 0.35f)
                    } else {
                        if (open) resultColor else neutral.copy(alpha = 0.35f)
                    }
                    drawRect(
                        color = color,
                        topLeft = Offset(x, portTop),
                        size = androidx.compose.ui.geometry.Size(portW, portH)
                    )
                }
            }
            IconsaxTwoToneIcon(
                imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_wifi_square),
                contentDescription = null,
                iconSize = 20.dp,
                primaryColor = accent, secondaryColor = accent.copy(alpha = 0.5f),
                modifier = Modifier.size(20.dp)
            )
        }
    }
}
