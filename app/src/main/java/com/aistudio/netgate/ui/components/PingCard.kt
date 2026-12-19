package com.aistudio.netgate.ui.components
import io.eyram.iconsax.R as IconsaxR
import androidx.compose.ui.res.vectorResource

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aistudio.netgate.R
import com.aistudio.netgate.data.network.PingProbeOutcome
import com.aistudio.netgate.data.network.PingResult
import com.aistudio.netgate.data.network.TracerouteFamily
import com.aistudio.netgate.ui.PingViewModel
import com.aistudio.netgate.ui.theme.BlockedRed
import com.aistudio.netgate.ui.theme.LocalAnimationPolicy
import com.aistudio.netgate.ui.theme.LocalIsDarkTheme
import com.aistudio.netgate.ui.theme.LocalRawThemeStyle
import com.aistudio.netgate.ui.theme.LocalReducedMotion
import com.aistudio.netgate.ui.theme.rememberLifecycleMotionProgress
import com.aistudio.netgate.ui.theme.rememberMotionActive
import com.aistudio.netgate.ui.theme.MotionTokens
import com.aistudio.netgate.ui.theme.WarningAmber
import kotlin.math.sin

@Composable
fun PingCard(
    viewModel: PingViewModel,
    modifier: Modifier = Modifier
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val defaultAccent = MaterialTheme.colorScheme.primary
    val hasError = state.inputError != null || state.result?.error != null
    val accent = if (hasError) BlockedRed else defaultAccent
    val reducedMotion = LocalReducedMotion.current

    ToolsMockupCardShell(
        title = stringResource(R.string.pingcard_title),
        description = stringResource(R.string.pingcard_description),
        accent = accent,
        isActive = state.isRunning,
        hasError = hasError,
        cardTestTag = "ping_card",
        iconSlot = {
            PingAnimatedIconBadge(
                icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_activity),
                accent = accent,
                isRunning = state.isRunning
            )
        },
        headerTrailing = {
            ToolsCompactSegmentedCapsule(
                options = TracerouteFamily.entries,
                selected = state.family,
                labelFor = { it.label },
                testTagFor = { "ping_family_${it.label}" },
                accent = accent,
                onSelect = viewModel::onFamilySelected
            )
        },
        modifier = modifier
    ) {
        ToolsCompactInputPill(
            value = state.hostInput,
            onValueChange = viewModel::onHostChanged,
            prefix = stringResource(R.string.pingcard_host_prefix),
            placeholder = stringResource(R.string.pingcard_host_placeholder),
            accent = accent,
            inputTestTag = "ping_host_input",
            isError = state.inputError != null,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
            keyboardActions = KeyboardActions(onGo = { viewModel.ping() }),
            modifier = Modifier.fillMaxWidth()
        )
        PingMiniWave(
            result = state.result,
            isRunning = state.isRunning,
            accent = accent,
            reducedMotion = reducedMotion,
            modifier = Modifier
                .fillMaxWidth()
                .height(46.dp)
        )

        state.inputError?.let { message ->
            Text(message, style = MaterialTheme.typography.labelSmall, color = BlockedRed)
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            val res = state.result
            Row(
                modifier = Modifier
                    .weight(1f)
                    .testTag("ping_status"),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PingInlineMetric(
                    label = stringResource(R.string.pingcard_metric_min),
                    value = res?.minRttMs?.let { stringResource(R.string.pingcard_rtt_ms, it) }
                        ?: if (state.isRunning) {
                            stringResource(R.string.pingcard_running_placeholder)
                        } else {
                            stringResource(R.string.pingcard_empty_placeholder)
                        }
                )
                PingInlineMetric(
                    label = stringResource(R.string.pingcard_metric_avg),
                    value = res?.avgRttMs?.let { stringResource(R.string.pingcard_rtt_ms, it) }
                        ?: stringResource(R.string.pingcard_empty_placeholder)
                )
                PingInlineMetric(
                    label = stringResource(R.string.pingcard_metric_max),
                    value = res?.maxRttMs?.let { stringResource(R.string.pingcard_rtt_ms, it) }
                        ?: stringResource(R.string.pingcard_empty_placeholder)
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            ToolsVibrantActionPill(
                label = if (state.isRunning) {
                    stringResource(R.string.pingcard_cancel)
                } else {
                    stringResource(R.string.pingcard_title)
                },
                onClick = { if (state.isRunning) viewModel.cancel() else viewModel.ping() },
                accent = if (state.isRunning) WarningAmber else defaultAccent,
                modifier = Modifier.testTag("ping_action")
            )
        }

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

@Composable
private fun PingAnimatedIconBadge(
    icon: ImageVector,
    accent: Color,
    isRunning: Boolean
) {
    val isDark = LocalIsDarkTheme.current
    val animationPolicy = LocalAnimationPolicy.current
    // Ping radar echo: central signal + expanding rings with echo/return rhythm.
    val pingIconProgress = rememberLifecycleMotionProgress(
        active = animationPolicy.infiniteAnimationsEnabled,
        durationMillis = if (isRunning) 1400 else 2600,
        label = "ping_icon_radar"
    ).value
    val pingOffNeutralColor = MaterialTheme.colorScheme.onSurfaceVariant

    Surface(
        shape = CircleShape,
        color = accent.copy(alpha = if (isDark) 0.18f else 0.12f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.38f)),
        modifier = Modifier.size(38.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            IconsaxTwoToneIcon(
                imageVector = icon,
                contentDescription = null,
                iconSize = 20.dp,
                primaryColor = accent, secondaryColor = accent.copy(alpha = 0.5f),
                modifier = Modifier
                    .size(20.dp)
                    .drawWithContent {
                        val glowColor = accent
                        // Central signal pulse.
                        val centerPulse = 0.5f + 0.5f * kotlin.math.sin(pingIconProgress * 2f * Math.PI).toFloat()
                        drawCircle(
                            color = glowColor.copy(alpha = 0.18f * centerPulse),
                            radius = size.minDimension / 2f * (0.6f + 0.2f * centerPulse)
                        )
                        drawContent()
                        // Expanding radar rings with echo/return rhythm.
                        val baseAlpha = if (isRunning) 0.34f else 0.20f
                        for (i in 0..2) {
                            val phase = ((pingIconProgress + i * 0.33f) % 1f)
                            // echo out then return: triangle wave
                            val t = if (phase < 0.5f) phase * 2f else (1f - phase) * 2f
                            val radius = size.minDimension / 2f * (0.7f + 0.6f * t)
                            val alpha = (1f - t).coerceIn(0f, 1f) * baseAlpha
                            if (alpha > 0f) {
                                drawCircle(
                                    color = accent.copy(alpha = alpha),
                                    radius = radius,
                                    center = Offset(size.width / 2f, size.height / 2f),
                                    style = Stroke(width = 1.2.dp.toPx(), cap = StrokeCap.Round)
                                )
                            }
                        }
                    }
            )
        }
    }
}

@Composable
private fun PingInlineMetric(label: String, value: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(0.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp),
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun PingMiniWave(
    result: PingResult?,
    isRunning: Boolean,
    accent: Color,
    reducedMotion: Boolean,
    modifier: Modifier = Modifier
) {
    val replyRtts = result?.probes
        ?.mapNotNull { (it.outcome as? PingProbeOutcome.Reply)?.let { _ -> it.rttMs?.toFloat() } }
        ?: emptyList()

    val motionActive by rememberMotionActive(!reducedMotion)
    val shouldAnimate = isRunning && !reducedMotion && replyRtts.size < 2 && motionActive
    val phase by if (shouldAnimate) {
        val infinite = rememberInfiniteTransition(label = "pingWaveTransition")
        infinite.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1100, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "pingWavePhase"
        )
    } else {
        remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    }

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val topPad = 4.dp.toPx()
        val bottomPad = 4.dp.toPx()
        val usable = (h - topPad - bottomPad).coerceAtLeast(1f)
        val path = Path()
        val fill = Path()
        fill.moveTo(0f, h)

        if (replyRtts.size >= 2) {
            val minV = replyRtts.min()
            val maxV = replyRtts.max()
            val range = (maxV - minV).coerceAtLeast(1f)
            val stepX = w / (replyRtts.size - 1).coerceAtLeast(1)
            replyRtts.forEachIndexed { idx, v ->
                val x = idx * stepX
                val ratio = ((v - minV) / range).coerceIn(0f, 1f)
                val y = topPad + usable * (1f - ratio)
                if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
                fill.lineTo(x, y)
            }
            fill.lineTo(w, h)
        } else {
            val steps = 40
            val p = if (reducedMotion) 0f else phase
            val amp = usable * if (isRunning) 0.36f else 0.22f
            val base = topPad + usable * 0.55f
            for (i in 0..steps) {
                val x = w * i / steps
                val t = (i / steps.toFloat()) * 4.5f * Math.PI.toFloat() + p * 2f * Math.PI.toFloat()
                val mod = 0.55f + 0.45f * sin((i / steps.toFloat()) * Math.PI).toFloat()
                val y = base - amp * mod * sin(t.toDouble()).toFloat()
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                fill.lineTo(x, y)
            }
            fill.lineTo(w, h)
        }
        fill.close()

        drawPath(
            path = fill,
            brush = Brush.verticalGradient(
                colors = listOf(accent.copy(alpha = 0.28f), accent.copy(alpha = 0.0f))
            )
        )
        drawPath(
            path = path,
            color = accent,
            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}

@Composable
private fun PingResultBody(result: PingResult) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("ping_result"),
        verticalArrangement = Arrangement.spacedBy(0.dp)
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
                stringResource(
                    R.string.pingcard_summary,
                    result.received,
                    result.sent,
                    result.lossPercent
                )
            ).joinToString(" • "),
            style = MaterialTheme.typography.labelSmall,
            color = if (result.lossPercent == 0) ToolsNeonEmerald else MaterialTheme.colorScheme.onSurfaceVariant
        )

        result.probes.forEachIndexed { index, probe ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(R.string.pingcard_seq, probe.sequence),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = when (probe.outcome) {
                        is PingProbeOutcome.Timeout -> stringResource(R.string.pingcard_timeout)
                        is PingProbeOutcome.Reply -> stringResource(
                            R.string.pingcard_reply_ms,
                            (probe.outcome as PingProbeOutcome.Reply).rttMs
                        )
                    },
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = when (probe.outcome) {
                        is PingProbeOutcome.Reply -> ToolsNeonEmerald
                        is PingProbeOutcome.Timeout -> BlockedRed
                    }
                )
            }
            if (index < result.probes.lastIndex) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f))
            }
        }
    }
}
