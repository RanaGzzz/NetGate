package com.aistudio.netgate.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aistudio.netgate.data.network.BufferbloatGrade
import com.aistudio.netgate.data.network.BufferbloatPhase
import com.aistudio.netgate.data.network.BufferbloatResult
import com.aistudio.netgate.data.network.CaptivePortalStatus
import com.aistudio.netgate.data.network.ConnectivityCheck
import com.aistudio.netgate.data.network.LanDevice
import com.aistudio.netgate.data.network.OsValidation
import com.aistudio.netgate.data.network.PingProbeOutcome
import com.aistudio.netgate.data.network.PingResult
import com.aistudio.netgate.data.network.PortCheckOutcome
import com.aistudio.netgate.data.network.TracerouteHopOutcome
import com.aistudio.netgate.data.network.TracerouteResult
import com.aistudio.netgate.ui.theme.BlockedRed
import com.aistudio.netgate.ui.theme.LocalIsDarkTheme
import com.aistudio.netgate.ui.theme.LocalReducedMotion
import com.aistudio.netgate.ui.theme.MotionTokens
import com.aistudio.netgate.ui.theme.WarningAmber
import com.aistudio.netgate.ui.theme.rememberMotionActive
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Compact frosted well container framing live telemetry charts inside Tools cards.
 */
@Composable
internal fun ToolsTelemetryWell(
    modifier: Modifier = Modifier,
    borderColor: Color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.24f),
    content: @Composable () -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = if (isDark) 0.42f else 0.58f),
        border = BorderStroke(0.75.dp, borderColor),
        modifier = modifier.fillMaxWidth()
    ) {
        content()
    }
}

/**
 * Hop-by-hop latency bar chart with connected route nodes for TracerouteCard.
 * Displays real hop latencies when available, or a calm scanning rail when idle/running.
 */
@Composable
internal fun TracerouteHopBarChart(
    result: TracerouteResult?,
    isRunning: Boolean,
    accent: Color,
    reducedMotion: Boolean,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (isDark) 0.18f else 0.28f)
    val trackColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (isDark) 0.14f else 0.12f)
    val motionActive by rememberMotionActive(!reducedMotion)
    val shouldAnimate = isRunning && !reducedMotion && motionActive
    val scanPhase by if (shouldAnimate) {
        val infinite = rememberInfiniteTransition(label = "traceroute_bar_scan")
        infinite.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1200, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "traceroute_bar_phase"
        )
    } else {
        remember { mutableFloatStateOf(0f) }
    }

    val hops = result?.hops.orEmpty()

    ToolsTelemetryWell(
        modifier = modifier,
        borderColor = if (isRunning) accent.copy(alpha = 0.34f) else gridColor
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .padding(horizontal = 10.dp, vertical = 7.dp)
        ) {
            val w = size.width
            val h = size.height
            val baseY = h - 2.dp.toPx()

            // Subtle baseline & mid dashed guide
            drawLine(
                color = gridColor,
                start = Offset(0f, baseY),
                end = Offset(w, baseY),
                strokeWidth = 1.dp.toPx()
            )
            drawLine(
                color = gridColor.copy(alpha = 0.6f),
                start = Offset(0f, h * 0.45f),
                end = Offset(w, h * 0.45f),
                strokeWidth = 0.8.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
            )

            if (hops.isEmpty()) {
                // Calm slot bars indicating waiting / active TTL probing (no fabricated ms labels)
                val slots = 6
                val gap = 8.dp.toPx()
                val barW = ((w - gap * (slots - 1)) / slots).coerceAtLeast(6.dp.toPx())
                val activeSlot = if (isRunning) (scanPhase * slots).toInt().coerceIn(0, slots - 1) else -1
                val nodePoints = ArrayList<Offset>(slots)
                for (i in 0 until slots) {
                    val x = i * (barW + gap)
                    val pulse = if (isRunning) {
                        val dist = abs(i - scanPhase * (slots - 1))
                        (1f - dist * 0.42f).coerceIn(0.18f, 1f)
                    } else {
                        0.22f
                    }
                    val barH = (h - 10.dp.toPx()) * (if (isRunning) 0.28f + 0.50f * pulse else 0.24f)
                    val topY = baseY - barH
                    val color = if (i == activeSlot) accent.copy(alpha = 0.80f)
                    else if (isRunning) accent.copy(alpha = 0.24f + 0.30f * pulse)
                    else trackColor
                    drawRoundRect(
                        color = color,
                        topLeft = Offset(x, topY),
                        size = Size(barW, barH),
                        cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                    )
                    nodePoints.add(Offset(x + barW / 2f, topY))
                }
                for (i in 0 until nodePoints.lastIndex) {
                    drawLine(
                        color = (if (isRunning) accent else gridColor).copy(alpha = if (isRunning) 0.42f else 0.5f),
                        start = nodePoints[i],
                        end = nodePoints[i + 1],
                        strokeWidth = 1.2.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }
                nodePoints.forEachIndexed { idx, pt ->
                    val isLit = idx == activeSlot
                    drawCircle(
                        color = if (isLit) accent else (if (isRunning) accent.copy(alpha = 0.55f) else trackColor),
                        radius = if (isLit) 3.4.dp.toPx() else 2.2.dp.toPx(),
                        center = pt
                    )
                }
            } else {
                val visibleHops = hops.takeLast(10)
                val maxRtt = (visibleHops.mapNotNull { it.rttMs }.maxOrNull() ?: 20L).coerceAtLeast(10L).toFloat()
                val count = visibleHops.size
                val gap = if (count <= 5) 10.dp.toPx() else 6.dp.toPx()
                val barW = ((w - gap * (count - 1)) / count).coerceAtLeast(6.dp.toPx())
                val routePath = Path()
                val nodeCenters = ArrayList<Offset>(count)

                visibleHops.forEachIndexed { idx, hop ->
                    val x = idx * (barW + gap)
                    val cx = x + barW / 2f
                    val rtt = hop.rttMs?.toFloat()
                    val ratio = if (rtt != null) (rtt / maxRtt).coerceIn(0.14f, 1f) else 0.14f
                    val barH = (h - 10.dp.toPx()) * ratio
                    val topY = baseY - barH
                    val barColor = when (hop.outcome) {
                        TracerouteHopOutcome.DESTINATION -> ToolsNeonEmerald
                        TracerouteHopOutcome.HOP -> accent
                        TracerouteHopOutcome.TIMEOUT -> WarningAmber
                    }
                    drawRoundRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(barColor.copy(alpha = 0.92f), barColor.copy(alpha = 0.24f)),
                            startY = topY,
                            endY = baseY
                        ),
                        topLeft = Offset(x, topY),
                        size = Size(barW, barH),
                        cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                    )
                    val pt = Offset(cx, topY)
                    nodeCenters.add(pt)
                    if (idx == 0) routePath.moveTo(pt.x, pt.y) else routePath.lineTo(pt.x, pt.y)
                }

                if (nodeCenters.size >= 2) {
                    drawPath(
                        path = routePath,
                        color = ToolsNeonEmerald.copy(alpha = 0.70f),
                        style = Stroke(width = 1.4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                }
                nodeCenters.forEachIndexed { idx, pt ->
                    val hop = visibleHops[idx]
                    val nodeColor = when (hop.outcome) {
                        TracerouteHopOutcome.DESTINATION -> ToolsNeonEmerald
                        TracerouteHopOutcome.HOP -> accent
                        TracerouteHopOutcome.TIMEOUT -> WarningAmber
                    }
                    drawCircle(color = nodeColor.copy(alpha = 0.28f), radius = 5.dp.toPx(), center = pt)
                    drawCircle(color = nodeColor, radius = 2.6.dp.toPx(), center = pt)
                }
            }
        }
    }
}

/**
 * Smooth cubic-bezier RTT waveform area chart for PingCard with subtle dot-grid backdrop.
 */
@Composable
internal fun PingRttWaveformChart(
    result: PingResult?,
    isRunning: Boolean,
    accent: Color,
    reducedMotion: Boolean,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (isDark) 0.18f else 0.26f)
    val replyRtts = remember(result) {
        result?.probes
            ?.mapNotNull { probe -> (probe.outcome as? PingProbeOutcome.Reply)?.rttMs?.toFloat() }
            ?: emptyList()
    }
    val hasReplies = replyRtts.size >= 2
    val motionActive by rememberMotionActive(!reducedMotion)
    val shouldAnimate = isRunning && !reducedMotion && !hasReplies && motionActive
    val phase by if (shouldAnimate) {
        val infinite = rememberInfiniteTransition(label = "ping_wave_transition")
        infinite.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1200, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "ping_wave_phase"
        )
    } else {
        remember { mutableFloatStateOf(0f) }
    }

    val lineAccent = if (hasReplies && (result?.lossPercent ?: 0) == 0) ToolsNeonEmerald else accent

    ToolsTelemetryWell(
        modifier = modifier,
        borderColor = if (isRunning) lineAccent.copy(alpha = 0.34f) else gridColor
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .padding(horizontal = 8.dp, vertical = 6.dp)
        ) {
            val w = size.width
            val h = size.height
            val topPad = 4.dp.toPx()
            val bottomPad = 3.dp.toPx()
            val usable = (h - topPad - bottomPad).coerceAtLeast(1f)

            // Subtle telemetry dot grid
            val cols = 10
            val rows = 3
            for (r in 0..rows) {
                val gy = topPad + usable * (r.toFloat() / rows)
                for (c in 0..cols) {
                    val gx = w * (c.toFloat() / cols)
                    drawCircle(
                        color = gridColor.copy(alpha = 0.65f),
                        radius = 0.9.dp.toPx(),
                        center = Offset(gx, gy)
                    )
                }
            }

            val linePath = Path()
            val fillPath = Path()
            fillPath.moveTo(0f, h)

            if (hasReplies) {
                val minV = replyRtts.min()
                val maxV = replyRtts.max()
                val range = (maxV - minV).coerceAtLeast(2f)
                val stepX = w / (replyRtts.size - 1).coerceAtLeast(1)
                val pts = replyRtts.mapIndexed { idx, v ->
                    val x = idx * stepX
                    val norm = ((v - minV) / range).coerceIn(0f, 1f)
                    Offset(x, topPad + usable * (1f - norm))
                }

                linePath.moveTo(pts.first().x, pts.first().y)
                fillPath.lineTo(pts.first().x, pts.first().y)
                for (i in 0 until pts.lastIndex) {
                    val p0 = pts[i]
                    val p1 = pts[i + 1]
                    val midX = (p0.x + p1.x) / 2f
                    linePath.cubicTo(midX, p0.y, midX, p1.y, p1.x, p1.y)
                    fillPath.cubicTo(midX, p0.y, midX, p1.y, p1.x, p1.y)
                }
                fillPath.lineTo(pts.last().x, h)
                fillPath.close()

                drawPath(
                    path = fillPath,
                    brush = Brush.verticalGradient(
                        listOf(lineAccent.copy(alpha = 0.30f), lineAccent.copy(alpha = 0.0f))
                    )
                )
                drawPath(
                    path = linePath,
                    color = lineAccent,
                    style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
                pts.forEachIndexed { idx, pt ->
                    val isLast = idx == pts.lastIndex
                    if (isLast) {
                        drawCircle(color = lineAccent.copy(alpha = 0.28f), radius = 6.dp.toPx(), center = pt)
                    }
                    drawCircle(color = lineAccent, radius = if (isLast) 3.dp.toPx() else 2.dp.toPx(), center = pt)
                }
            } else {
                // Idle / awaiting samples smooth baseline shimmer
                val steps = 48
                val baseY = topPad + usable * 0.58f
                val amp = usable * if (isRunning) 0.28f else 0.14f
                for (i in 0..steps) {
                    val norm = i / steps.toFloat()
                    val x = w * norm
                    val t = norm * 4f * PI.toFloat() + phase * 2f * PI.toFloat()
                    val envelope = sin(norm * PI).toFloat()
                    val y = baseY - amp * envelope * sin(t.toDouble()).toFloat()
                    if (i == 0) linePath.moveTo(x, y) else linePath.lineTo(x, y)
                    fillPath.lineTo(x, y)
                }
                fillPath.lineTo(w, h)
                fillPath.close()

                drawPath(
                    path = fillPath,
                    brush = Brush.verticalGradient(
                        listOf(
                            lineAccent.copy(alpha = if (isRunning) 0.26f else 0.12f),
                            Color.Transparent
                        )
                    )
                )
                drawPath(
                    path = linePath,
                    color = lineAccent.copy(alpha = if (isRunning) 0.90f else 0.48f),
                    style = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }
        }
    }
}

/**
 * Real port status record tracked across checks within the current session.
 */
internal data class PortProbeBadgeState(
    val port: Int,
    val outcome: PortCheckOutcome?,
    val rttMs: Long?
)

/**
 * Visual quick-select port pill matrix showing real checked statuses (`OPEN`, `CLOSED`, `FILT`)
 * for ports the user has tested, plus quick one-tap selection for common ports.
 */
@Composable
internal fun PortStatusPillMatrix(
    selectedPort: String,
    activeCheckingPort: Int?,
    history: Map<Int, PortProbeBadgeState>,
    accent: Color,
    onSelectPort: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val quickPorts = remember { listOf(443, 53, 80, 22) }
    val isDark = LocalIsDarkTheme.current

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        quickPorts.forEach { port ->
            val recorded = history[port]
            val isSelected = selectedPort.trim() == port.toString()
            val isCheckingThis = activeCheckingPort == port
            val stateColor = when {
                isCheckingThis -> WarningAmber
                recorded?.outcome == PortCheckOutcome.OPEN -> ToolsNeonEmerald
                recorded?.outcome == PortCheckOutcome.CLOSED -> BlockedRed
                recorded?.outcome == PortCheckOutcome.FILTERED -> WarningAmber
                isSelected -> accent
                else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
            }
            val badgeLabel = when {
                isCheckingThis -> "WAIT"
                recorded?.outcome == PortCheckOutcome.OPEN -> "OPEN"
                recorded?.outcome == PortCheckOutcome.CLOSED -> "CLOSED"
                recorded?.outcome == PortCheckOutcome.FILTERED -> "FILT"
                else -> if (isSelected) "SET" else "TAP"
            }

            Surface(
                shape = RoundedCornerShape(10.dp),
                color = stateColor.copy(
                    alpha = when {
                        isCheckingThis || recorded != null -> if (isDark) 0.16f else 0.12f
                        isSelected -> if (isDark) 0.14f else 0.10f
                        else -> if (isDark) 0.06f else 0.05f
                    }
                ),
                border = BorderStroke(
                    width = if (isSelected || recorded != null) 0.9.dp else 0.7.dp,
                    color = stateColor.copy(
                        alpha = if (isSelected || recorded != null || isCheckingThis) 0.48f else 0.22f
                    )
                ),
                modifier = Modifier
                    .weight(1f)
                    .height(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .semantics(mergeDescendants = true) {
                        contentDescription = "Port $port $badgeLabel"
                    }
                    .clickable(role = Role.Button) { onSelectPort(port) }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(stateColor)
                        )
                        Text(
                            text = port.toString(),
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                    Text(
                        text = badgeLabel,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp),
                        fontWeight = FontWeight.Bold,
                        color = stateColor,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}

/**
 * Horizontal mini health bars for ConnectivityDiagnosticsCard.
 */
@Composable
internal fun ConnectivityHealthBars(
    labels: List<String>,
    resolvedChecks: List<ConnectivityCheck>,
    isRunning: Boolean,
    accent: Color,
    reducedMotion: Boolean,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val motionActive by rememberMotionActive(!reducedMotion)
    val shouldAnimate = isRunning && !reducedMotion && motionActive
    val sweep by if (shouldAnimate) {
        val infinite = rememberInfiniteTransition(label = "conn_bar_sweep")
        infinite.animateFloat(
            initialValue = 0.15f,
            targetValue = 0.85f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1000, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "conn_bar_progress"
        )
    } else {
        remember { mutableFloatStateOf(0f) }
    }

    val half = (labels.size + 1) / 2
    val columns = listOf(labels.take(half), labels.drop(half))

    ToolsTelemetryWell(modifier = modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            columns.forEach { colLabels ->
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    colLabels.forEach { label ->
                        val matched = resolvedChecks.firstOrNull {
                            it.name.equals(label, ignoreCase = true) ||
                                it.name.contains(label, ignoreCase = true)
                        }
                        val barColor by animateColorAsState(
                            targetValue = when {
                                matched?.passed == true -> ToolsNeonEmerald
                                matched?.passed == false -> BlockedRed
                                isRunning -> accent
                                else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.42f)
                            },
                            animationSpec = MotionTokens.cleanTween(200, isReducedMotion = reducedMotion),
                            label = "conn_bar_color_$label"
                        )
                        val fillFraction by animateFloatAsState(
                            targetValue = when {
                                matched?.passed == true -> 1f
                                matched?.passed == false -> 0.36f
                                isRunning -> sweep
                                else -> 0f
                            },
                            animationSpec = MotionTokens.cleanTween(320, isReducedMotion = reducedMotion),
                            label = "conn_bar_fill_$label"
                        )
                        val statusText = when {
                            matched?.passed == true -> "OK"
                            matched?.passed == false -> "FAIL"
                            isRunning -> "..."
                            else -> "--"
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(barColor)
                                    )
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    text = statusText,
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                                    fontWeight = FontWeight.Bold,
                                    color = barColor,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(4.dp)
                                    .clip(CircleShape)
                                    .background(
                                        MaterialTheme.colorScheme.onSurfaceVariant.copy(
                                            alpha = if (isDark) 0.16f else 0.14f
                                        )
                                    )
                            ) {
                                if (fillFraction > 0f) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(fillFraction.coerceIn(0f, 1f))
                                            .height(4.dp)
                                            .clip(CircleShape)
                                            .background(barColor)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Luminous circular radar sweep visual for LanScannerCard.
 * Plots real discovered devices deterministically around the rings.
 */
@Composable
internal fun LanRadarSweepView(
    devices: List<LanDevice>,
    isScanning: Boolean,
    accent: Color,
    reducedMotion: Boolean,
    size: Dp = 84.dp,
    modifier: Modifier = Modifier
) {
    val motionActive by rememberMotionActive(!reducedMotion)
    val shouldSpin = !reducedMotion && motionActive
    val sweepAngle by if (shouldSpin) {
        val infinite = rememberInfiniteTransition(label = "lan_radar_sweep_anim")
        infinite.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(
                    durationMillis = if (isScanning) 1900 else 6800,
                    easing = LinearEasing
                ),
                repeatMode = RepeatMode.Restart
            ),
            label = "lan_radar_sweep_deg"
        )
    } else {
        remember { mutableFloatStateOf(45f) }
    }

    val ringColor = accent.copy(alpha = if (isScanning) 0.34f else 0.20f)
    val crosshairColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.22f)

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        accent.copy(alpha = if (isScanning) 0.16f else 0.08f),
                        Color.Transparent
                    )
                )
            )
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val c = Offset(this.size.width / 2f, this.size.height / 2f)
            val r = this.size.minDimension / 2f - 2.dp.toPx()

            // Concentric range rings
            listOf(0.35f, 0.68f, 1f).forEach { frac ->
                drawCircle(
                    color = ringColor,
                    radius = r * frac,
                    center = c,
                    style = Stroke(width = 0.9.dp.toPx())
                )
            }

            // Crosshair axes
            drawLine(crosshairColor, Offset(c.x - r, c.y), Offset(c.x + r, c.y), strokeWidth = 0.7.dp.toPx())
            drawLine(crosshairColor, Offset(c.x, c.y - r), Offset(c.x, c.y + r), strokeWidth = 0.7.dp.toPx())

            // Rotating sweep wedge
            rotate(degrees = sweepAngle, pivot = c) {
                drawArc(
                    brush = Brush.sweepGradient(
                        0.0f to Color.Transparent,
                        0.76f to Color.Transparent,
                        0.98f to accent.copy(alpha = if (isScanning) 0.42f else 0.18f),
                        1.0f to Color.Transparent,
                        center = c
                    ),
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = true,
                    topLeft = Offset(c.x - r, c.y - r),
                    size = Size(r * 2f, r * 2f)
                )
                drawLine(
                    color = accent.copy(alpha = if (isScanning) 0.90f else 0.45f),
                    start = c,
                    end = Offset(c.x + r, c.y),
                    strokeWidth = 1.5.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }

            // Center self-node
            drawCircle(color = accent.copy(alpha = 0.30f), radius = 4.5.dp.toPx(), center = c)
            drawCircle(color = accent, radius = 2.4.dp.toPx(), center = c)

            // Real discovered devices plotted deterministically from IP address
            devices.take(16).forEach { dev ->
                val hash = abs(dev.ip.hashCode())
                val angleRad = ((hash % 360) * PI / 180.0).toFloat()
                val ringFrac = if (dev.isGateway) 0.35f else 0.48f + ((hash / 360) % 44) / 100f
                val bx = c.x + r * ringFrac * cos(angleRad)
                val by = c.y + r * ringFrac * sin(angleRad)
                val blipColor = if (dev.isGateway) accent else ToolsNeonEmerald
                drawCircle(color = blipColor.copy(alpha = 0.34f), radius = 5.dp.toPx(), center = Offset(bx, by))
                drawCircle(color = blipColor, radius = 2.5.dp.toPx(), center = Offset(bx, by))
            }
        }
    }
}

/**
 * Semi-circular radial grade gauge paired with horizontal latency bars for BufferbloatCard.
 */
@Composable
internal fun BufferbloatGaugePanel(
    result: BufferbloatResult?,
    isRunning: Boolean,
    phase: BufferbloatPhase,
    completedSamples: Int,
    totalSamples: Int,
    gradeAccent: Color,
    reducedMotion: Boolean,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val motionActive by rememberMotionActive(!reducedMotion)
    val shouldPulse = isRunning && !reducedMotion && motionActive
    val scanFrac by if (shouldPulse) {
        val infinite = rememberInfiniteTransition(label = "bb_gauge_pulse")
        infinite.animateFloat(
            initialValue = 0.18f,
            targetValue = 0.78f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1300, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "bb_gauge_frac"
        )
    } else {
        remember { mutableFloatStateOf(0f) }
    }

    val targetScore = when {
        isRunning -> {
            if (totalSamples > 0) (completedSamples.toFloat() / totalSamples.toFloat()).coerceIn(0.08f, 1f)
            else scanFrac
        }
        result?.grade == BufferbloatGrade.A -> 0.96f
        result?.grade == BufferbloatGrade.B -> 0.80f
        result?.grade == BufferbloatGrade.C -> 0.60f
        result?.grade == BufferbloatGrade.D -> 0.38f
        result?.grade == BufferbloatGrade.F -> 0.18f
        else -> 0f
    }

    val animatedSweep by animateFloatAsState(
        targetValue = targetScore,
        animationSpec = MotionTokens.emphasisSpring(isReducedMotion = reducedMotion),
        label = "bb_gauge_sweep"
    )

    val trackColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (isDark) 0.18f else 0.14f)

    ToolsTelemetryWell(modifier = modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Semi-circular radial grade gauge
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .width(96.dp)
                    .height(62.dp)
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val strokeW = 7.dp.toPx()
                    val diameter = (minOf(size.width, size.height * 1.68f) - strokeW).coerceAtLeast(24.dp.toPx())
                    val topLeft = Offset((size.width - diameter) / 2f, size.height - diameter / 2f - 4.dp.toPx())
                    val arcSize = Size(diameter, diameter)

                    drawArc(
                        color = trackColor,
                        startAngle = 180f,
                        sweepAngle = 180f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokeW, cap = StrokeCap.Round)
                    )
                    if (animatedSweep > 0.01f) {
                        drawArc(
                            brush = Brush.horizontalGradient(
                                listOf(gradeAccent.copy(alpha = 0.55f), gradeAccent)
                            ),
                            startAngle = 180f,
                            sweepAngle = 180f * animatedSweep,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = strokeW, cap = StrokeCap.Round)
                        )
                        val tipAngleRad = ((180f + 180f * animatedSweep) * PI / 180.0).toFloat()
                        val r = diameter / 2f
                        val cx = topLeft.x + r
                        val cy = topLeft.y + r
                        val tip = Offset(cx + r * cos(tipAngleRad), cy + r * sin(tipAngleRad))
                        drawCircle(color = gradeAccent.copy(alpha = 0.34f), radius = 6.dp.toPx(), center = tip)
                        drawCircle(color = gradeAccent, radius = 3.2.dp.toPx(), center = tip)
                    }
                }
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(top = 18.dp)
                ) {
                    Text(
                        text = when {
                            isRunning -> if (totalSamples > 0) "$completedSamples/$totalSamples" else "..."
                            result != null -> result.grade.label
                            else -> "—"
                        },
                        style = MaterialTheme.typography.titleLarge.copy(fontSize = 20.sp),
                        fontWeight = FontWeight.Bold,
                        color = if (result != null || isRunning) gradeAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false
                    )
                    Text(
                        text = when {
                            isRunning -> when (phase) {
                                BufferbloatPhase.IDLE_LATENCY -> "Idle"
                                BufferbloatPhase.UNDER_LOAD -> "Loaded"
                                else -> "Prep"
                            }
                            result != null -> "Grade"
                            else -> "Ready"
                        },
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            // Real horizontal latency comparison bars (Idle, Loaded, Added Δ)
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                val maxMs = maxOf(
                    result?.idleMedianMs ?: 0L,
                    result?.loadedMedianMs ?: 0L,
                    result?.increaseMs ?: 0L,
                    40L
                ).toFloat()
                LatencyComparisonBar(
                    label = "Idle",
                    valueText = result?.idleMedianMs?.let { "${it}ms" } ?: "—",
                    fraction = result?.idleMedianMs?.let { (it / maxMs).coerceIn(0.08f, 1f) } ?: 0f,
                    color = ToolsNeonEmerald,
                    reducedMotion = reducedMotion
                )
                LatencyComparisonBar(
                    label = "Loaded",
                    valueText = result?.loadedMedianMs?.let { "${it}ms" } ?: "—",
                    fraction = result?.loadedMedianMs?.let { (it / maxMs).coerceIn(0.08f, 1f) } ?: 0f,
                    color = if (result != null) gradeAccent else MaterialTheme.colorScheme.primary,
                    reducedMotion = reducedMotion
                )
                LatencyComparisonBar(
                    label = "Added",
                    valueText = result?.increaseMs?.let { "+${it}ms" } ?: "—",
                    fraction = result?.increaseMs?.let { (it.coerceAtLeast(0L) / maxMs).coerceIn(0.08f, 1f) } ?: 0f,
                    color = when (result?.grade) {
                        BufferbloatGrade.A, BufferbloatGrade.B -> ToolsNeonEmerald
                        BufferbloatGrade.C, BufferbloatGrade.D -> WarningAmber
                        BufferbloatGrade.F -> BlockedRed
                        else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                    },
                    reducedMotion = reducedMotion
                )
            }
        }
    }
}

@Composable
private fun LatencyComparisonBar(
    label: String,
    valueText: String,
    fraction: Float,
    color: Color,
    reducedMotion: Boolean
) {
    val isDark = LocalIsDarkTheme.current
    val animated by animateFloatAsState(
        targetValue = fraction,
        animationSpec = MotionTokens.emphasisSpring(isReducedMotion = reducedMotion),
        label = "bb_bar_$label"
    )
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(42.dp),
            maxLines = 1,
            softWrap = false
        )
        Box(
            modifier = Modifier
                .weight(1f)
                .height(5.dp)
                .clip(CircleShape)
                .background(
                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (isDark) 0.16f else 0.14f)
                )
        ) {
            if (animated > 0.01f) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(animated.coerceIn(0f, 1f))
                        .height(5.dp)
                        .clip(CircleShape)
                        .background(color)
                )
            }
        }
        Text(
            text = valueText,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.width(42.dp),
            maxLines = 1,
            softWrap = false,
            textAlign = androidx.compose.ui.text.style.TextAlign.End
        )
    }
}

/**
 * Concentric pulsing magic-packet wave strip for WakeOnLanCard.
 */
@Composable
internal fun WolPacketPulseBanner(
    savedCount: Int,
    activeMac: String,
    isSending: Boolean,
    lastSuccess: Boolean?,
    accent: Color,
    reducedMotion: Boolean,
    modifier: Modifier = Modifier
) {
    val motionActive by rememberMotionActive(!reducedMotion)
    val shouldPulse = !reducedMotion && motionActive
    val pulseProgress by if (shouldPulse) {
        val infinite = rememberInfiniteTransition(label = "wol_packet_waves")
        infinite.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = if (isSending) 950 else 2800, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "wol_wave_phase"
        )
    } else {
        remember { mutableFloatStateOf(0.45f) }
    }

    val waveColor = when {
        isSending -> accent
        lastSuccess == true -> ToolsNeonEmerald
        lastSuccess == false -> BlockedRed
        else -> accent
    }

    ToolsTelemetryWell(modifier = modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Canvas(
                modifier = Modifier
                    .width(68.dp)
                    .height(34.dp)
            ) {
                val c = Offset(size.width / 2f, size.height / 2f)
                val maxR = size.width / 2f - 2.dp.toPx()
                for (i in 0..2) {
                    val p = (pulseProgress + i / 3f) % 1f
                    val r = 5.dp.toPx() + (maxR - 5.dp.toPx()) * p
                    val alpha = (1f - p).coerceIn(0f, 1f) * if (isSending) 0.72f else 0.34f
                    drawCircle(
                        color = waveColor.copy(alpha = alpha),
                        radius = r,
                        center = c,
                        style = Stroke(width = if (isSending) 1.6.dp.toPx() else 1.2.dp.toPx())
                    )
                }
                drawCircle(color = waveColor.copy(alpha = 0.25f), radius = 5.5.dp.toPx(), center = c)
                drawCircle(color = waveColor, radius = 2.6.dp.toPx(), center = c)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = when {
                        isSending -> "Sending Magic Packet…"
                        activeMac.isNotBlank() -> activeMac.uppercase()
                        savedCount > 0 -> "$savedCount saved target${if (savedCount == 1) "" else "s"}"
                        else -> "UDP Magic Packet Broadcast"
                    },
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp),
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = when {
                        lastSuccess == true -> "Packet dispatched"
                        lastSuccess == false -> "Send failed — check details"
                        else -> "Ready for LAN wake broadcast"
                    },
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = if (lastSuccess == true) ToolsNeonEmerald
                    else if (lastSuccess == false) BlockedRed
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * 3-node horizontal probe bar pipeline (`Gateway -> DNS -> Internet`) for CaptivePortalCard.
 */
@Composable
internal fun CaptivePortalPipeline(
    osValidation: OsValidation,
    status: CaptivePortalStatus?,
    isChecking: Boolean,
    accent: Color,
    reducedMotion: Boolean,
    modifier: Modifier = Modifier
) {
    val motionActive by rememberMotionActive(!reducedMotion)
    val shouldAnimate = isChecking && !reducedMotion && motionActive
    val phase by if (shouldAnimate) {
        val infinite = rememberInfiniteTransition(label = "portal_pipe_anim")
        infinite.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1200, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "portal_pipe_phase"
        )
    } else {
        remember { mutableFloatStateOf(0f) }
    }

    val gatewayColor = when {
        status != null -> ToolsNeonEmerald
        osValidation == OsValidation.VALIDATED -> ToolsNeonEmerald
        isChecking -> accent
        else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
    }
    val dnsColor = when (status) {
        CaptivePortalStatus.ONLINE -> ToolsNeonEmerald
        CaptivePortalStatus.CAPTIVE_PORTAL -> WarningAmber
        CaptivePortalStatus.NO_INTERNET -> BlockedRed
        else -> if (osValidation == OsValidation.VALIDATED) ToolsNeonEmerald
        else if (isChecking) accent
        else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
    }
    val internetColor = when (status) {
        CaptivePortalStatus.ONLINE -> ToolsNeonEmerald
        CaptivePortalStatus.CAPTIVE_PORTAL -> WarningAmber
        CaptivePortalStatus.NO_INTERNET -> BlockedRed
        else -> if (osValidation == OsValidation.VALIDATED) ToolsNeonEmerald
        else if (osValidation == OsValidation.CAPTIVE_PORTAL) WarningAmber
        else if (isChecking) accent
        else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
    }

    ToolsTelemetryWell(modifier = modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PipelineNode(label = "Gateway", dotColor = gatewayColor)
            PipelineConnector(
                color = dnsColor,
                isActive = isChecking,
                phase = phase,
                modifier = Modifier.weight(1f)
            )
            PipelineNode(label = "DNS", dotColor = dnsColor)
            PipelineConnector(
                color = internetColor,
                isActive = isChecking,
                phase = (phase + 0.5f) % 1f,
                modifier = Modifier.weight(1f)
            )
            PipelineNode(label = "Internet", dotColor = internetColor)
        }
    }
}

@Composable
private fun PipelineNode(
    label: String,
    dotColor: Color
) {
    Surface(
        shape = CircleShape,
        color = dotColor.copy(alpha = 0.14f),
        border = BorderStroke(0.85.dp, dotColor.copy(alpha = 0.45f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
private fun PipelineConnector(
    color: Color,
    isActive: Boolean,
    phase: Float,
    modifier: Modifier = Modifier
) {
    Canvas(
        modifier = modifier
            .height(12.dp)
            .padding(horizontal = 4.dp)
    ) {
        val cy = size.height / 2f
        drawLine(
            color = color.copy(alpha = 0.35f),
            start = Offset(0f, cy),
            end = Offset(size.width, cy),
            strokeWidth = 1.6.dp.toPx(),
            cap = StrokeCap.Round
        )
        if (isActive) {
            val px = size.width * phase
            drawCircle(color = color, radius = 3.dp.toPx(), center = Offset(px, cy))
        }
    }
}
