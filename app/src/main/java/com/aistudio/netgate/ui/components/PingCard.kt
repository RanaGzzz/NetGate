package com.aistudio.netgate.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aistudio.netgate.data.network.PingProbeOutcome
import com.aistudio.netgate.data.network.PingResult
import com.aistudio.netgate.data.network.TracerouteFamily
import com.aistudio.netgate.ui.PingViewModel
import com.aistudio.netgate.ui.theme.BlockedRed
import com.aistudio.netgate.ui.theme.LocalReducedMotion
import com.aistudio.netgate.ui.theme.MotionTokens
import com.aistudio.netgate.ui.theme.EmeraldPrimary
import com.aistudio.netgate.ui.theme.WarningAmber
import com.aistudio.netgate.ui.theme.WifiAccent
import kotlin.math.sin

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun PingCard(
    viewModel: PingViewModel,
    modifier: Modifier = Modifier
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val hasError = state.inputError != null || state.result?.error != null
    val accent = if (hasError) BlockedRed else WifiAccent
    val reducedMotion = LocalReducedMotion.current

    val statusLabel = when {
        hasError -> "Error"
        state.isRunning -> "Running"
        state.result != null -> "Completed"
        else -> "Ready"
    }
    val statusColor = when {
        hasError -> BlockedRed
        state.isRunning -> accent
        state.result != null -> if (state.result?.lossPercent == 0) EmeraldPrimary else WarningAmber
        else -> WifiAccent
    }

    FrostedSurface(
        shape = RoundedCornerShape(22.dp),
        tintColor = accent.copy(alpha = 0.10f),
        borderAccent = accent.copy(alpha = 0.55f),
        glowAccent = if (state.isRunning) accent else null,
        modifier = modifier
            .fillMaxWidth()
            .testTag("ping_card")
    ) {
        Column(
            modifier = Modifier
                .padding(12.dp)
                .animateContentSize(
                    animationSpec = MotionTokens.emphasisSpring(isReducedMotion = reducedMotion)
                ),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = accent.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, accent.copy(alpha = 0.30f)),
                        modifier = Modifier.size(38.dp)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Speed,
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "Ping",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "ICMP echo round-trip time and loss",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = statusColor.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, statusColor.copy(alpha = 0.35f))
                ) {
                    Text(
                        text = statusLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = statusColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            OutlinedTextField(
                value = state.hostInput,
                onValueChange = viewModel::onHostChanged,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("ping_host_input"),
                singleLine = true,
                label = { Text("Host or IP") },
                placeholder = { Text("example.com") },
                isError = state.inputError != null,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                keyboardActions = KeyboardActions(onGo = { viewModel.ping() })
            )

            state.inputError?.let { message ->
                Text(message, style = MaterialTheme.typography.bodySmall, color = BlockedRed)
            }

            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TracerouteFamily.entries.forEach { family ->
                    FilterChip(
                        selected = state.family == family,
                        onClick = { viewModel.onFamilySelected(family) },
                        label = { Text(family.label) },
                        modifier = Modifier.testTag("ping_family_${family.label}")
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (state.isRunning) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(24.dp),
                        strokeWidth = 2.dp,
                        color = accent
                    )
                } else {
                    CircularProgressIndicator(
                        progress = { 0f },
                        modifier = Modifier.size(24.dp),
                        strokeWidth = 2.dp,
                        color = accent.copy(alpha = 0.35f),
                        trackColor = accent.copy(alpha = 0.10f)
                    )
                }
                DottedWaveform(
                    modifier = Modifier.weight(1f),
                    accent = accent,
                    active = state.isRunning,
                    reducedMotion = reducedMotion
                )
                Button(
                    onClick = { if (state.isRunning) viewModel.cancel() else viewModel.ping() },
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.testTag("ping_action")
                ) {
                    Text(if (state.isRunning) "Cancel" else "Ping")
                }
            }

            val statusText = when {
                state.inputError != null -> state.inputError!!
                state.isRunning -> "Pinging…"
                state.result?.error != null -> state.result!!.error!!
                state.result != null -> "${state.result!!.received}/${state.result!!.sent} received • ${state.result!!.lossPercent}% loss"
                else -> "Ready"
            }
            Text(
                text = statusText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag("ping_status")
            )

            AnimatedVisibility(
                visible = state.result != null,
                enter = fadeIn(MotionTokens.cleanTween(160, isReducedMotion = reducedMotion)) +
                    expandVertically(MotionTokens.emphasisSpring(isReducedMotion = reducedMotion)),
                exit = fadeOut(MotionTokens.cleanTween(100, isReducedMotion = reducedMotion)) +
                    shrinkVertically(MotionTokens.emphasisSpring(isReducedMotion = reducedMotion))
            ) {
                state.result?.let { result -> PingResultBody(result) }
            }
        }
    }
}

@Composable
private fun DottedWaveform(
    modifier: Modifier,
    accent: Color,
    active: Boolean,
    reducedMotion: Boolean
) {
    val transition = rememberInfiniteTransition(label = "pingWave")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (reducedMotion || !active) 8000 else 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "pingWavePhase"
    )
    Canvas(modifier = modifier.height(32.dp)) {
        val w = size.width
        val h = size.height
        val dots = 22
        val step = if (dots > 1) w / (dots - 1) else w
        val mid = h * 0.5f
        val amp = h * 0.32f
        val p = if (active && !reducedMotion) phase else 0f
        for (i in 0 until dots) {
            val x = i * step
            val t = (i.toFloat() / dots.toFloat()) * (2f * Math.PI.toFloat()) + p * (2f * Math.PI.toFloat())
            val y = mid + amp * sin(t.toDouble()).toFloat()
            drawCircle(
                color = accent.copy(alpha = if (active) 0.90f else 0.35f),
                radius = 2.dp.toPx(),
                center = Offset(x, y)
            )
        }
    }
}

@Composable
private fun PingResultBody(result: PingResult) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("ping_result"),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        val error = result.error
        if (error != null) {
            Text(error, style = MaterialTheme.typography.bodySmall, color = BlockedRed)
            return@Column
        }

        Text(
            text = listOfNotNull(
                result.targetAddress,
                result.familyLabel,
                "${result.received}/${result.sent} received",
                "${result.lossPercent}% loss"
            ).joinToString(" • "),
            style = MaterialTheme.typography.labelSmall,
            color = if (result.lossPercent == 0) EmeraldPrimary else MaterialTheme.colorScheme.onSurfaceVariant
        )

        result.probes.forEach { probe ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "seq ${probe.sequence}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.width(64.dp)
                )
                Text(
                    text = when (probe.outcome) {
                        is PingProbeOutcome.Timeout -> "timeout"
                        is PingProbeOutcome.Reply -> "${probe.rttMs} ms"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = when (probe.outcome) {
                        is PingProbeOutcome.Reply -> MaterialTheme.colorScheme.onSurface
                        is PingProbeOutcome.Timeout -> MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.weight(1f)
                )
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
        }

        val stats = listOfNotNull(
            result.minRttMs?.let { "min $it ms" },
            result.avgRttMs?.let { "avg $it ms" },
            result.maxRttMs?.let { "max $it ms" }
        )
        if (stats.isNotEmpty()) {
            Text(
                text = stats.joinToString(" • "),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
