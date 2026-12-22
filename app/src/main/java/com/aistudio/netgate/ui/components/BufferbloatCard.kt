package com.aistudio.netgate.ui.components
import io.eyram.iconsax.R as IconsaxR
import androidx.compose.ui.res.vectorResource

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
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
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aistudio.netgate.data.network.BufferbloatGrade
import com.aistudio.netgate.data.network.BufferbloatPhase
import com.aistudio.netgate.ui.BufferbloatUiState
import com.aistudio.netgate.ui.BufferbloatViewModel
import com.aistudio.netgate.ui.theme.BlockedRed
import com.aistudio.netgate.ui.theme.LocalAnimationPolicy
import com.aistudio.netgate.ui.theme.LocalIsDarkTheme
import com.aistudio.netgate.ui.theme.LocalReducedMotion
import com.aistudio.netgate.ui.theme.rememberLifecycleMotionProgress
import com.aistudio.netgate.ui.theme.rememberLifecycleMotionProgress
import com.aistudio.netgate.ui.theme.rememberMotionActive
import com.aistudio.netgate.ui.theme.MotionTokens
import com.aistudio.netgate.ui.theme.WarningAmber
import kotlin.math.sin

private enum class BufferbloatGraphMode { IDLE, RUNNING, RESULT }

@Composable
fun BufferbloatCard(
    viewModel: BufferbloatViewModel,
    modifier: Modifier = Modifier
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val reducedMotion = LocalReducedMotion.current

    val defaultAccent = MaterialTheme.colorScheme.primary
    val gradeAccent = when (state.result?.grade) {
        BufferbloatGrade.A, BufferbloatGrade.B -> ToolsNeonEmerald
        BufferbloatGrade.C, BufferbloatGrade.D -> WarningAmber
        BufferbloatGrade.F -> BlockedRed
        else -> defaultAccent
    }

    val gradeLabel = when {
        state.isRunning -> "Testing"
        state.result != null -> "Grade ${state.result!!.grade.label}"
        else -> "Ready"
    }

    val resultOrNull = state.result
    val graphMode = when {
        resultOrNull != null && (resultOrNull.loadedSamplesMs.isNotEmpty() || resultOrNull.idleSamplesMs.isNotEmpty()) ->
            BufferbloatGraphMode.RESULT
        state.isRunning -> BufferbloatGraphMode.RUNNING
        else -> BufferbloatGraphMode.IDLE
    }

    ToolsMockupCardShell(
        title = "Bufferbloat",
        description = "Measure latency spike under active load",
        accent = gradeAccent,
        isActive = state.isRunning,
        hasError = state.result?.error != null || state.result?.grade == BufferbloatGrade.F,
        cardTestTag = "bufferbloat_card",
        iconSlot = {
            BufferbloatAnimatedIconBadge(
                icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_speedometer),
                accent = gradeAccent,
                isRunning = state.isRunning
            )
        },
        headerTrailing = {
            ToolsMockupStatusChip(
                label = gradeLabel,
                accent = gradeAccent
            )
        },
        modifier = modifier
    ) {
        Crossfade(
            targetState = graphMode,
            animationSpec = MotionTokens.cleanTween(220, isReducedMotion = reducedMotion),
            label = "bufferbloat_graph"
        ) { mode ->
            BufferbloatGraph(mode = mode, state = state, reducedMotion = reducedMotion)
        }

        if (state.isRunning) {
            val total = state.totalSamples.coerceAtLeast(1)
            val fraction = (state.completedSamples.toFloat() / total.toFloat()).coerceIn(0f, 1f)
            LinearProgressIndicator(
                progress = { fraction },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .clip(CircleShape),
                color = defaultAccent,
                trackColor = defaultAccent.copy(alpha = 0.16f)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            val res = state.result
            val metricsPillText = when {
                state.isRunning -> {
                    val phaseText = when (state.phase) {
                        BufferbloatPhase.IDLE_LATENCY -> "Idle latency"
                        BufferbloatPhase.UNDER_LOAD -> "Under load"
                        else -> "Preparing"
                    }
                    "$phaseText • ${state.completedSamples}/${state.totalSamples.coerceAtLeast(1)}"
                }
                res != null -> {
                    val idle = res.idleMedianMs?.let { "Idle ${it}ms" } ?: "Idle —"
                    val loaded = res.loadedMedianMs?.let { "Loaded ${it}ms" } ?: "Loaded —"
                    val delta = res.increaseMs?.let { "+${it}ms" } ?: "—"
                    "$idle • $loaded • $delta"
                }
                else -> "Idle — • Loaded — • +12 MB cap"
            }

            Surface(
                shape = CircleShape,
                color = toolsPillSurfaceColor(),
                border = BorderStroke(0.85.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.42f)),
                modifier = Modifier
                    .weight(1f)
                    .height(44.dp)
            ) {
                Box(
                    contentAlignment = Alignment.CenterStart,
                    modifier = Modifier.padding(horizontal = 12.dp)
                ) {
                    Text(
                        text = metricsPillText,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp),
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            ToolsVibrantActionPill(
                label = if (state.isRunning) "Stop" else "Run test",
                onClick = { if (state.isRunning) viewModel.cancel() else viewModel.start() },
                accent = if (state.isRunning) WarningAmber else defaultAccent,
                modifier = Modifier.testTag("bufferbloat_action")
            )
        }

        state.message?.let { message ->
            Text(
                text = message,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag("bufferbloat_message")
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
                        .testTag("bufferbloat_result"),
                    verticalArrangement = Arrangement.spacedBy(0.dp)
                ) {
                    Text(
                        text = "Grade ${result.grade.label} — ${result.grade.detail} • ${result.downloadedBytes / 1024} KB loaded",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = gradeAccent
                    )
                    Text(
                        text = result.summary,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    result.error?.let { error ->
                        Text(error, style = MaterialTheme.typography.labelSmall, color = BlockedRed)
                    }
                    result.limitations.forEach { note ->
                        Text(
                            text = note,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BufferbloatAnimatedIconBadge(
    icon: ImageVector,
    accent: Color,
    isRunning: Boolean
) {
    val isDark = LocalIsDarkTheme.current
    val animationPolicy = LocalAnimationPolicy.current
    // Bufferbloat network waveform: changing peaks/troughs with recovery/settling.
    val bbProgress = rememberLifecycleMotionProgress(
        active = animationPolicy.infiniteAnimationsEnabled,
        durationMillis = if (isRunning) 1600 else 3000,
        label = "bufferbloat_icon_wave"
    ).value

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
                        drawContent()
                        // Waveform behind icon: peaks and troughs that change, then settle.
                        val waveColor = accent
                        val baseAlpha = if (isRunning) 0.30f else 0.18f
                        val steps = 24
                        val path = Path()
                        val amplitude = size.height * (if (isRunning) 0.28f else 0.16f)
                        for (i in 0..steps) {
                            val x = size.width * i / steps
                            // varying peaks/troughs via combined sines; recovery settles amplitude over cycle
                            val phase = bbProgress * 2f * Math.PI
                            val t = i / steps.toFloat()
                            val settle = 1f - kotlin.math.abs(0.5f - (bbProgress % 1f)) * 0.8f
                            val y = size.height / 2f + amplitude * settle *
                                kotlin.math.sin(t * 4f * Math.PI + phase).toFloat() *
                                kotlin.math.sin(t * Math.PI).toFloat()
                            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                        }
                        drawPath(
                            path = path,
                            color = waveColor.copy(alpha = baseAlpha),
                            style = Stroke(width = 1.4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                        )
                    }
            )
        }
    }
}

@Composable
private fun BufferbloatGraph(
    mode: BufferbloatGraphMode,
    state: BufferbloatUiState,
    reducedMotion: Boolean
) {
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.22f)

    val motionActive by rememberMotionActive(!reducedMotion)
    val shouldAnimate = mode == BufferbloatGraphMode.RUNNING && !reducedMotion && motionActive
    val phase by if (shouldAnimate) {
        val infinite = rememberInfiniteTransition(label = "bb_wave_phase")
        infinite.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(1600, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "bb_phase"
        )
    } else {
        remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    }

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(54.dp)
    ) {
        val width = size.width
        val height = size.height
        val topPad = 4.dp.toPx()
        val bottomPad = 4.dp.toPx()
        val usable = (height - topPad - bottomPad).coerceAtLeast(1f)

        listOf(0.5f, 1f).forEach { frac ->
            val y = topPad + usable * frac
            drawLine(
                color = gridColor,
                start = Offset(0f, y),
                end = Offset(width, y),
                strokeWidth = 1.dp.toPx(),
                pathEffect = if (frac == 1f) null else
                    PathEffect.dashPathEffect(floatArrayOf(4f, 6f), 0f)
            )
        }

        when (mode) {
            BufferbloatGraphMode.IDLE -> {
                val path = Path()
                val fill = Path()
                val steps = 64
                val amp = usable * 0.22f
                val base = topPad + usable * 0.56f
                fill.moveTo(0f, topPad + usable)
                for (i in 0..steps) {
                    val x = width * i / steps
                    val norm = i / steps.toFloat()
                    val t = norm * 4f * Math.PI.toFloat()
                    val envelope = sin(norm * Math.PI).toFloat()
                    val y = base - amp * envelope * sin(t.toDouble()).toFloat()
                    if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                    fill.lineTo(x, y)
                }
                fill.lineTo(width, topPad + usable)
                fill.close()
                drawPath(
                    path = fill,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            ToolsNeonEmerald.copy(alpha = 0.26f),
                            ToolsNeonEmerald.copy(alpha = 0.0f)
                        )
                    )
                )
                drawPath(
                    path = path,
                    color = ToolsNeonEmerald,
                    style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }
            BufferbloatGraphMode.RUNNING -> {
                val scrollPhase = if (reducedMotion) 0f else phase
                val path = Path()
                val fill = Path()
                val steps = 80
                val amp = usable * 0.28f
                val base = topPad + usable * 0.55f
                fill.moveTo(0f, topPad + usable)
                for (i in 0..steps) {
                    val x = width * i / steps
                    val t = (i / steps.toFloat()) * 5f * Math.PI.toFloat() + scrollPhase * 2f * Math.PI.toFloat()
                    val y = base + amp * sin(t.toDouble()).toFloat()
                    if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                    fill.lineTo(x, y)
                }
                fill.lineTo(width, topPad + usable)
                fill.close()
                drawPath(
                    path = fill,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            ToolsNeonEmerald.copy(alpha = 0.30f),
                            ToolsNeonEmerald.copy(alpha = 0.02f)
                        )
                    )
                )
                drawPath(
                    path = path,
                    color = ToolsNeonEmerald,
                    style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }
            BufferbloatGraphMode.RESULT -> {
                val samples = state.result?.let { r ->
                    if (r.loadedSamplesMs.isNotEmpty()) r.loadedSamplesMs else r.idleSamplesMs
                } ?: emptyList()
                if (samples.size >= 2) {
                    val minV = samples.min().toFloat()
                    val maxV = samples.max().toFloat()
                    val range = (maxV - minV).coerceAtLeast(1f)
                    val path = Path()
                    val fill = Path()
                    val count = samples.size
                    val stepX = width / (count - 1).coerceAtLeast(1).toFloat()
                    fill.moveTo(0f, topPad + usable)
                    samples.forEachIndexed { index, v ->
                        val x = index * stepX
                        val ratio = ((v - minV) / range).coerceIn(0f, 1f)
                        val y = topPad + usable * (1f - ratio)
                        if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
                        fill.lineTo(x, y)
                    }
                    val lastX = (count - 1) * stepX
                    fill.lineTo(lastX, topPad + usable)
                    fill.close()
                    drawPath(
                        path = fill,
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                ToolsNeonEmerald.copy(alpha = 0.28f),
                                ToolsNeonEmerald.copy(alpha = 0.02f)
                            )
                        )
                    )
                    drawPath(
                        path = path,
                        color = ToolsNeonEmerald,
                        style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                }
            }
        }
    }
}
