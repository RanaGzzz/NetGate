package com.aistudio.netgate.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateContentSize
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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Waves
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aistudio.netgate.data.network.BufferbloatGrade
import com.aistudio.netgate.data.network.BufferbloatPhase
import com.aistudio.netgate.ui.BufferbloatViewModel
import com.aistudio.netgate.ui.theme.BlockedRed
import com.aistudio.netgate.ui.theme.EmeraldPrimary
import com.aistudio.netgate.ui.theme.LocalReducedMotion
import com.aistudio.netgate.ui.theme.MotionTokens
import com.aistudio.netgate.ui.theme.WarningAmber
import com.aistudio.netgate.ui.theme.WifiAccent

private val BufferbloatEmerald = Color(0xFF34D399)

private enum class BufferbloatGraphMode { IDLE, RUNNING, RESULT }

@Composable
fun BufferbloatCard(
    viewModel: BufferbloatViewModel,
    modifier: Modifier = Modifier
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val reducedMotion = LocalReducedMotion.current

    val gradeColor = when (state.result?.grade) {
        BufferbloatGrade.A, BufferbloatGrade.B -> BufferbloatEmerald
        BufferbloatGrade.C, BufferbloatGrade.D -> WarningAmber
        BufferbloatGrade.F -> BlockedRed
        else -> BufferbloatEmerald
    }

    // Existing NetGate theme/accent token for the surrounding card (grade-aware).
    val cardAccent = when (state.result?.grade) {
        BufferbloatGrade.A, BufferbloatGrade.B -> EmeraldPrimary
        BufferbloatGrade.C, BufferbloatGrade.D -> WarningAmber
        BufferbloatGrade.F -> BlockedRed
        else -> WifiAccent
    }

    val resultOrNull = state.result
    val graphMode = when {
        resultOrNull != null && (resultOrNull.loadedSamplesMs.isNotEmpty() || resultOrNull.idleSamplesMs.isNotEmpty()) ->
            BufferbloatGraphMode.RESULT
        state.isRunning -> BufferbloatGraphMode.RUNNING
        else -> BufferbloatGraphMode.IDLE
    }

    // Retain final progress briefly after completion, then fade it away.
    var progressVisible by remember { mutableStateOf(false) }
    LaunchedEffect(state.isRunning, state.result) {
        if (state.isRunning) {
            progressVisible = true
        } else if (state.result != null) {
            progressVisible = true
            kotlinx.coroutines.delay(1400)
            progressVisible = false
        } else {
            progressVisible = false
        }
    }

    FrostedSurface(
        shape = RoundedCornerShape(22.dp),
        tintColor = cardAccent.copy(alpha = 0.10f),
        borderAccent = cardAccent.copy(alpha = 0.55f),
        modifier = modifier
            .fillMaxWidth()
            .testTag("bufferbloat_card")
    ) {
        Column(
            modifier = Modifier
                .padding(12.dp)
                .animateContentSize(
                    animationSpec = MotionTokens.emphasisSpring(isReducedMotion = reducedMotion)
                ),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // 1. Header
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = CircleShape,
                    color = BufferbloatEmerald.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, BufferbloatEmerald.copy(alpha = 0.30f)),
                    modifier = Modifier.size(38.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Waves,
                            contentDescription = null,
                            tint = BufferbloatEmerald,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = "Bufferbloat",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Latency while the link is busy (+12 MB cap)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // 2. Graph
            Crossfade(
                targetState = graphMode,
                animationSpec = MotionTokens.cleanTween(220, isReducedMotion = reducedMotion),
                label = "bufferbloat_graph"
            ) { mode ->
                BufferbloatGraph(mode = mode, state = state, reducedMotion = reducedMotion)
            }

            // 3. Progress
            AnimatedVisibility(
                visible = progressVisible,
                enter = fadeIn(MotionTokens.cleanTween(160, isReducedMotion = reducedMotion)) +
                    expandVertically(MotionTokens.emphasisSpring(isReducedMotion = reducedMotion)),
                exit = fadeOut(MotionTokens.cleanTween(100, isReducedMotion = reducedMotion)) +
                    shrinkVertically(MotionTokens.emphasisSpring(isReducedMotion = reducedMotion))
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    val total = state.totalSamples.coerceAtLeast(1)
                    val fraction = (state.completedSamples.toFloat() / total.toFloat()).coerceIn(0f, 1f)
                    LinearProgressIndicator(
                        progress = { fraction },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp),
                        color = BufferbloatEmerald,
                        trackColor = BufferbloatEmerald.copy(alpha = 0.16f)
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = when (state.phase) {
                                BufferbloatPhase.IDLE_LATENCY -> "Idle latency"
                                BufferbloatPhase.UNDER_LOAD -> "Under load"
                                BufferbloatPhase.DONE -> "Complete"
                                else -> "Preparing"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "${state.completedSamples}/${state.totalSamples.coerceAtLeast(1)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // 4. Action (right-aligned emerald pill)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                Button(
                    onClick = { if (state.isRunning) viewModel.cancel() else viewModel.start() },
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = BufferbloatEmerald,
                        contentColor = Color.White
                    ),
                    modifier = Modifier.testTag("bufferbloat_action")
                ) {
                    Crossfade(
                        targetState = state.isRunning,
                        animationSpec = MotionTokens.cleanTween(120, isReducedMotion = reducedMotion),
                        label = "bufferbloat_run_stop"
                    ) { running ->
                        Text(if (running) "Stop" else "Run test")
                    }
                }
            }

            if (state.isRunning) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = BufferbloatEmerald
                    )
                    Text(
                        text = when (state.phase) {
                            BufferbloatPhase.IDLE_LATENCY -> "Idle latency"
                            BufferbloatPhase.UNDER_LOAD -> "Under load"
                            else -> "Preparing"
                        } + " • ${state.completedSamples}/${state.totalSamples.coerceAtLeast(1)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            state.message?.let { message ->
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodySmall,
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
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "Grade ${result.grade.label} — ${result.grade.detail}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = gradeColor
                        )
                        Text(
                            text = result.summary,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        val samples = listOfNotNull(
                            result.idleMedianMs?.let { "idle ${it} ms" },
                            result.loadedMedianMs?.let { "loaded ${it} ms" },
                            result.increaseMs?.let { "+$it ms" },
                            "${result.downloadedBytes / 1024} KB loaded"
                        )
                        Text(
                            text = samples.joinToString(" • "),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        result.error?.let { error ->
                            Text(error, style = MaterialTheme.typography.bodySmall, color = BlockedRed)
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

            Text(
                text = "This measures added latency only (TCP handshakes to 1.1.1.1 while a capped " +
                    "download runs). It is not a speed test and can be stopped at any time.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun BufferbloatGraph(
    mode: BufferbloatGraphMode,
    state: com.aistudio.netgate.ui.BufferbloatUiState,
    reducedMotion: Boolean
) {
    val isDark = androidx.compose.material3.MaterialTheme.colorScheme.background.luminance() < 0.5f
    val gridColor = if (isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.06f)

    val infinite = rememberInfiniteTransition(label = "bb_wave_phase")
    val phase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "bb_phase"
    )

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(64.dp)
    ) {
        val width = size.width
        val height = size.height
        val topPad = 4.dp.toPx()
        val bottomPad = 4.dp.toPx()
        val usable = (height - topPad - bottomPad).coerceAtLeast(1f)

        // subtle grid
        listOf(0f, 0.5f, 1f).forEach { frac ->
            val y = topPad + usable * frac
            drawLine(
                color = gridColor,
                start = Offset(0f, y),
                end = Offset(width, y),
                strokeWidth = 1.dp.toPx(),
                pathEffect = if (frac == 1f) null else
                    androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(4f, 6f), 0f)
            )
        }

        when (mode) {
            BufferbloatGraphMode.IDLE -> {
                val path = Path()
                val steps = 60
                val amp = usable * 0.16f
                val base = topPad + usable * 0.5f
                for (i in 0..steps) {
                    val x = width * i / steps
                    val t = (i / steps.toFloat()) * 4f * Math.PI.toFloat()
                    val y = base + amp * kotlin.math.sin(t.toDouble()).toFloat()
                    if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                drawPath(
                    path = path,
                    color = (if (isDark) Color.White else Color.Black).copy(alpha = 0.22f),
                    style = Stroke(width = 1.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }
            BufferbloatGraphMode.RUNNING -> {
                val scrollPhase = if (reducedMotion) 0f else phase
                val path = Path()
                val fill = Path()
                val steps = 80
                val amp = usable * 0.22f
                val base = topPad + usable * 0.5f
                fill.moveTo(0f, topPad + usable)
                for (i in 0..steps) {
                    val x = width * i / steps
                    val t = (i / steps.toFloat()) * 5f * Math.PI.toFloat() + scrollPhase * 2f * Math.PI.toFloat()
                    val y = base + amp * kotlin.math.sin(t.toDouble()).toFloat()
                    if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                    fill.lineTo(x, y)
                }
                fill.lineTo(width, topPad + usable)
                fill.close()
                drawPath(
                    path = fill,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            BufferbloatEmerald.copy(alpha = 0.22f),
                            BufferbloatEmerald.copy(alpha = 0.02f)
                        )
                    )
                )
                drawPath(
                    path = path,
                    color = BufferbloatEmerald,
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
                        if (index == 0) {
                            path.moveTo(x, y)
                        } else {
                            path.lineTo(x, y)
                        }
                        fill.lineTo(x, y)
                    }
                    val lastX = (count - 1) * stepX
                    fill.lineTo(lastX, topPad + usable)
                    fill.close()
                    drawPath(
                        path = fill,
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                BufferbloatEmerald.copy(alpha = 0.20f),
                                BufferbloatEmerald.copy(alpha = 0.02f)
                            )
                        )
                    )
                    drawPath(
                        path = path,
                        color = BufferbloatEmerald,
                        style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                } else {
                    // fallback idle wave
                    val path = Path()
                    val steps = 60
                    val amp = usable * 0.16f
                    val base = topPad + usable * 0.5f
                    for (i in 0..steps) {
                        val x = width * i / steps
                        val t = (i / steps.toFloat()) * 4f * Math.PI.toFloat()
                        val y = base + amp * kotlin.math.sin(t.toDouble()).toFloat()
                        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                    }
                    drawPath(
                        path = path,
                        color = (if (isDark) Color.White else Color.Black).copy(alpha = 0.22f),
                        style = Stroke(width = 1.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                }
            }
        }
    }
}

private fun Color.luminance(): Float {
    return 0.299f * red + 0.587f * green + 0.114f * blue
}
