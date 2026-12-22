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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.HorizontalDivider
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Icon
import androidx.compose.foundation.BorderStroke
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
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
import com.aistudio.netgate.ui.theme.LocalAnimationPolicy
import com.aistudio.netgate.ui.theme.LocalIsDarkTheme
import com.aistudio.netgate.ui.theme.LocalReducedMotion
import com.aistudio.netgate.ui.theme.rememberLifecycleMotionProgress
import com.aistudio.netgate.ui.theme.rememberMotionActive
import com.aistudio.netgate.ui.theme.MotionTokens
import com.aistudio.netgate.ui.theme.WarningAmber
import kotlin.math.sin

/**
 * Traceroute tool card matching the PingCard layout: header family segmented capsule,
 * full-width host pill input, hop-RTT waveform sparkline, inline hop metrics alongside
 * the Trace action pill, and expandable per-hop timeline results.
 */
@Composable
fun TracerouteCard(
    viewModel: TracerouteViewModel,
    modifier: Modifier = Modifier
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val defaultAccent = MaterialTheme.colorScheme.primary
    val hasError = state.inputError != null || state.result?.error != null
    val accent = if (hasError) BlockedRed else defaultAccent
    val reducedMotion = LocalReducedMotion.current

    ToolsMockupCardShell(
        title = "Traceroute",
        description = "Trace network hops with growing TTL",
        accent = accent,
        isActive = state.isRunning,
        hasError = hasError,
        cardTestTag = "traceroute_card",
        iconSlot = {
            TracerouteAnimatedIconBadge(
                icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_route_square),
                accent = accent,
                isRunning = state.isRunning,
                hopCount = state.result?.hops?.size ?: 0,
                hasResult = state.result != null,
                reached = state.result?.reached == true
            )
        },
        headerTrailing = {
            ToolsCompactSegmentedCapsule(
                options = TracerouteFamily.entries,
                selected = state.family,
                labelFor = { it.label },
                testTagFor = { "traceroute_family_${it.label}" },
                accent = accent,
                onSelect = viewModel::onFamilySelected
            )
        },
        modifier = modifier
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
            modifier = Modifier.fillMaxWidth()
        )

        TracerouteMiniWave(
            result = state.result,
            isRunning = state.isRunning,
            accent = accent,
            reducedMotion = reducedMotion,
            modifier = Modifier
                .fillMaxWidth()
                .height(46.dp)
        )

        val inlineError = state.inputError ?: state.result?.error
        if (inlineError != null) {
            Text(inlineError, style = MaterialTheme.typography.labelSmall, color = BlockedRed)
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            val res = state.result
            val hopRtts = remember(res) { res?.hops?.mapNotNull { it.rttMs } ?: emptyList() }
            val avgRtt = remember(hopRtts) {
                if (hopRtts.isEmpty()) null else hopRtts.average().toInt()
            }
            val maxRtt = remember(hopRtts) { hopRtts.maxOrNull() }

            Row(
                modifier = Modifier
                    .weight(1f)
                    .testTag("traceroute_status"),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TracerouteInlineMetric(
                    label = "Hops",
                    value = res?.hops?.size?.toString()
                        ?: if (state.isRunning) "..." else "--"
                )
                TracerouteInlineMetric(
                    label = "Avg",
                    value = avgRtt?.let { "$it ms" } ?: "--"
                )
                TracerouteInlineMetric(
                    label = "Max",
                    value = maxRtt?.let { "$it ms" } ?: "--"
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            ToolsVibrantActionPill(
                label = if (state.isRunning) "Cancel" else "Trace",
                onClick = { if (state.isRunning) viewModel.cancel() else viewModel.trace() },
                accent = if (state.isRunning) WarningAmber else defaultAccent,
                modifier = Modifier.testTag("traceroute_action")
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
private fun TracerouteInlineMetric(label: String, value: String) {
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
private fun TracerouteMiniWave(
    result: TracerouteResult?,
    isRunning: Boolean,
    accent: Color,
    reducedMotion: Boolean,
    modifier: Modifier = Modifier
) {
    val hopRtts = result?.hops
        ?.mapNotNull { it.rttMs?.toFloat() }
        ?: emptyList()

    val motionActive by rememberMotionActive(!reducedMotion)
    val shouldAnimate = isRunning && !reducedMotion && hopRtts.size < 2 && motionActive
    val phase by if (shouldAnimate) {
        val infinite = rememberInfiniteTransition(label = "tracerouteWaveTransition")
        infinite.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1100, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "tracerouteWavePhase"
        )
    } else {
        remember { mutableFloatStateOf(0f) }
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

        if (hopRtts.size >= 2) {
            val minV = hopRtts.min()
            val maxV = hopRtts.max()
            val range = (maxV - minV).coerceAtLeast(1f)
            val stepX = w / (hopRtts.size - 1).coerceAtLeast(1)
            hopRtts.forEachIndexed { idx, v ->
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
private fun TracerouteResultBody(result: TracerouteResult) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("traceroute_result"),
        verticalArrangement = Arrangement.spacedBy(0.dp)
    ) {
        val error = result.error
        if (error != null) {
            Text(error, style = MaterialTheme.typography.bodySmall, color = BlockedRed)
            return@Column
        }

        Text(
            text = listOfNotNull(
                result.targetAddress ?: result.host,
                result.familyLabel,
                if (result.reached) "Destination reached" else "Destination not reached"
            ).joinToString(" • "),
            style = MaterialTheme.typography.labelSmall,
            color = if (result.reached) ToolsNeonEmerald else MaterialTheme.colorScheme.onSurfaceVariant
        )

        result.hops.forEachIndexed { index, hop ->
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
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(dotColor)
                )
                Text(
                    text = "Hop ${hop.ttl}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.width(44.dp)
                )
                Text(
                    text = when (hop.outcome) {
                        TracerouteHopOutcome.TIMEOUT -> "*"
                        else -> hop.address ?: result.targetAddress ?: "*"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = hop.rttMs?.let { "$it ms" } ?: "--",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = rttColor
                )
            }
            if (index < result.hops.lastIndex) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f))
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

@Composable
private fun TracerouteAnimatedIconBadge(
    icon: ImageVector,
    accent: Color,
    isRunning: Boolean,
    hopCount: Int,
    hasResult: Boolean,
    reached: Boolean
) {
    val isDark = LocalIsDarkTheme.current
    val animationPolicy = LocalAnimationPolicy.current
    val neutral = MaterialTheme.colorScheme.onSurfaceVariant
    val activeState = isRunning || hasResult
    val nodeCount = if (hopCount > 0) hopCount.coerceIn(2, 5) else 3
    val progress = rememberLifecycleMotionProgress(
        active = animationPolicy.infiniteAnimationsEnabled,
        durationMillis = if (isRunning) 1300 else 3000,
        label = "traceroute_icon_route"
    ).value
    val badgeColor = if (!activeState) neutral else if (reached) ToolsNeonEmerald else accent

    Surface(
        shape = CircleShape,
        color = accent.copy(alpha = if (isDark) 0.18f else 0.12f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.38f)),
        modifier = Modifier.size(38.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val pad = 4.dp.toPx()
                val usableW = size.width - 2f * pad
                val cy = size.height / 2f
                val stepX = if (nodeCount > 1) usableW / (nodeCount - 1) else 0f
                val positions = (0 until nodeCount).map { i ->
                    val x = pad + i * stepX
                    val y = cy + (if (i % 2 == 0) -3.dp.toPx() else 3.dp.toPx())
                    Offset(x, y)
                }
                for (i in 0 until nodeCount - 1) {
                    drawLine(
                        color = neutral.copy(alpha = 0.35f),
                        start = positions[i],
                        end = positions[i + 1],
                        strokeWidth = 1.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }
                val nodeActiveIndex = if (activeState) {
                    (progress * nodeCount).toInt().coerceIn(0, nodeCount - 1)
                } else {
                    -1
                }
                for (i in 0 until nodeCount) {
                    val isActive = i <= nodeActiveIndex && nodeActiveIndex >= 0
                    val r = if (isActive) 3.dp.toPx() else 2.dp.toPx()
                    val col = if (isActive) badgeColor else neutral.copy(alpha = 0.5f)
                    drawCircle(color = col, radius = r, center = positions[i])
                }
                if (activeState && nodeCount > 1) {
                    val segProgress = (progress * (nodeCount - 1)).coerceIn(0f, (nodeCount - 1).toFloat())
                    val seg = segProgress.toInt().coerceIn(0, nodeCount - 2)
                    val frac = segProgress - seg
                    val p0 = positions[seg]
                    val p1 = positions.getOrElse(seg + 1) { positions.last() }
                    val tx = p0.x + (p1.x - p0.x) * frac
                    val ty = p0.y + (p1.y - p0.y) * frac
                    drawCircle(color = badgeColor, radius = 2.5.dp.toPx(), center = Offset(tx, ty))
                }
            }
            IconsaxTwoToneIcon(
                imageVector = icon,
                contentDescription = null,
                iconSize = 20.dp,
                primaryColor = accent, secondaryColor = accent.copy(alpha = 0.5f),
                modifier = Modifier.size(20.dp)
            )
        }
    }
}
