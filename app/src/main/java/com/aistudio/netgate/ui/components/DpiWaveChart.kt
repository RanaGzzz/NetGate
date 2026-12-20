package com.aistudio.netgate.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.semantics.SemanticsPropertyReceiver
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.aistudio.netgate.data.model.VisualPerformancePriority
import com.aistudio.netgate.service.DpiWaveState
import com.aistudio.netgate.ui.theme.AuroraTealAccent
import com.aistudio.netgate.ui.theme.ExpressiveCobaltLight
import com.aistudio.netgate.ui.theme.GoogleDnsBlue
import com.aistudio.netgate.ui.theme.LocalEffectivePerformancePriority
import com.aistudio.netgate.ui.theme.LocalIsDarkTheme
import com.aistudio.netgate.ui.theme.LocalReducedMotion
import com.aistudio.netgate.ui.theme.MotionTokens
import com.aistudio.netgate.ui.theme.PacketMeshLightTertiary
import com.aistudio.netgate.ui.theme.rememberMotionActive
import kotlin.math.abs

internal data class DpiWaveSeriesNode(
    val xPx: Float,
    val yPx: Float,
    val xFraction: Float,
    val valueFraction: Float,
    val bytes: Long,
    val startMs: Long
)

internal data class DpiWaveSeriesSegment(
    val nodes: List<DpiWaveSeriesNode>
)

internal data class DpiWaveChartLayout(
    val widthPx: Float,
    val heightPx: Float,
    val padXPx: Float,
    val padTopPx: Float,
    val baselineYPx: Float,
    val usableWidthPx: Float,
    val usableHeightPx: Float,
    val splitSegments: List<DpiWaveSeriesSegment>,
    val originalSegments: List<DpiWaveSeriesSegment>,
    val isSinglePoint: Boolean,
    val isEmpty: Boolean
) {
    val allSplitNodes: List<DpiWaveSeriesNode>
        get() = splitSegments.flatMap { it.nodes }

    val allOriginalNodes: List<DpiWaveSeriesNode>
        get() = originalSegments.flatMap { it.nodes }
}

internal val DpiWaveChartLayoutKey =
    SemanticsPropertyKey<DpiWaveChartLayout?>("DpiWaveChartLayout")
internal var SemanticsPropertyReceiver.dpiWaveChartLayout by DpiWaveChartLayoutKey

internal val DpiWaveArrivalPulseKey =
    SemanticsPropertyKey<Float>("DpiWaveArrivalPulse")
internal var SemanticsPropertyReceiver.dpiWaveArrivalPulse by DpiWaveArrivalPulseKey

internal val DpiWaveAnimateMotionKey =
    SemanticsPropertyKey<Boolean>("DpiWaveAnimateMotion")
internal var SemanticsPropertyReceiver.dpiWaveAnimateMotion by DpiWaveAnimateMotionKey

private data class DpiWaveArrivalSignature(
    val latestTimestampMs: Long,
    val latestBucketStartMs: Long,
    val latestBucketSampleCount: Int,
    val latestBucketSplitBytes: Long,
    val latestBucketOriginalBytes: Long
)

private fun hasNewerTelemetry(
    previous: DpiWaveArrivalSignature?,
    current: DpiWaveArrivalSignature
): Boolean {
    if (previous == null) return true
    if (current.latestTimestampMs > previous.latestTimestampMs) return true
    if (current.latestTimestampMs < previous.latestTimestampMs) return false
    if (current.latestBucketStartMs != previous.latestBucketStartMs) {
        return current.latestBucketStartMs > previous.latestBucketStartMs
    }
    return current.latestBucketSampleCount > previous.latestBucketSampleCount ||
        current.latestBucketSplitBytes > previous.latestBucketSplitBytes ||
        current.latestBucketOriginalBytes > previous.latestBucketOriginalBytes
}

internal fun buildDpiWaveChartLayout(
    chartData: DpiWaveChartData,
    widthPx: Float,
    heightPx: Float,
    padXPx: Float = 0f,
    padTopPx: Float = 0f,
    padBottomPx: Float = 0f
): DpiWaveChartLayout {
    val clampedPadTop = padTopPx.coerceIn(0f, (heightPx * 0.3f).coerceAtLeast(0f))
    val clampedPadBottom = padBottomPx.coerceIn(0f, (heightPx * 0.3f).coerceAtLeast(0f))
    val clampedPadX = padXPx.coerceIn(0f, (widthPx * 0.25f).coerceAtLeast(0f))

    if (widthPx <= 0f || heightPx <= 0f || chartData.isEmpty) {
        val safeBaseline = (heightPx - clampedPadBottom).coerceAtLeast(clampedPadTop)
        return DpiWaveChartLayout(
            widthPx = widthPx,
            heightPx = heightPx,
            padXPx = clampedPadX,
            padTopPx = clampedPadTop,
            baselineYPx = safeBaseline,
            usableWidthPx = (widthPx - clampedPadX * 2f).coerceAtLeast(0f),
            usableHeightPx = (safeBaseline - clampedPadTop).coerceAtLeast(0f),
            splitSegments = emptyList(),
            originalSegments = emptyList(),
            isSinglePoint = false,
            isEmpty = true
        )
    }

    val usableW = (widthPx - clampedPadX * 2f).coerceAtLeast(1f)
    val baselineY = (heightPx - clampedPadBottom).coerceAtLeast(clampedPadTop + 1f)
    val usableH = (baselineY - clampedPadTop).coerceAtLeast(1f)

    val rawSegments = ArrayList<MutableList<DpiWaveChartPoint>>()
    for (point in chartData.points) {
        if (point.startsNewSegment || rawSegments.isEmpty()) {
            rawSegments.add(mutableListOf(point))
        } else {
            rawSegments.last().add(point)
        }
    }

    fun buildSeriesSegments(
        includeSeries: Boolean,
        valueFractionSelector: (DpiWaveChartPoint) -> Float,
        bytesSelector: (DpiWaveChartPoint) -> Long
    ): List<DpiWaveSeriesSegment> {
        if (!includeSeries) return emptyList()
        val segments = ArrayList<DpiWaveSeriesSegment>(rawSegments.size)
        for (rawSegment in rawSegments) {
            var activeNodes: MutableList<DpiWaveSeriesNode>? = null
            for (pt in rawSegment) {
                val bytes = bytesSelector(pt)
                if (bytes <= 0L) {
                    activeNodes?.let { nodes ->
                        if (nodes.isNotEmpty()) {
                            segments.add(DpiWaveSeriesSegment(nodes = nodes))
                        }
                    }
                    activeNodes = null
                    continue
                }
                val xFrac = pt.xFraction.coerceIn(0f, 1f)
                val vFrac = valueFractionSelector(pt).coerceIn(0f, 1f)
                val xPx = clampedPadX + xFrac * usableW
                val yPx = (baselineY - vFrac * usableH).coerceIn(clampedPadTop, baselineY)
                val targetList = activeNodes ?: ArrayList<DpiWaveSeriesNode>().also { activeNodes = it }
                targetList.add(
                    DpiWaveSeriesNode(
                        xPx = xPx,
                        yPx = yPx,
                        xFraction = xFrac,
                        valueFraction = vFrac,
                        bytes = bytes,
                        startMs = pt.startMs
                    )
                )
            }
            activeNodes?.let { nodes ->
                if (nodes.isNotEmpty()) {
                    segments.add(DpiWaveSeriesSegment(nodes = nodes))
                }
            }
        }
        return segments
    }

    return DpiWaveChartLayout(
        widthPx = widthPx,
        heightPx = heightPx,
        padXPx = clampedPadX,
        padTopPx = clampedPadTop,
        baselineYPx = baselineY,
        usableWidthPx = usableW,
        usableHeightPx = usableH,
        splitSegments = buildSeriesSegments(
            includeSeries = chartData.hasSplit,
            valueFractionSelector = { it.splitFraction },
            bytesSelector = { it.splitBytes }
        ),
        originalSegments = buildSeriesSegments(
            includeSeries = chartData.hasOriginal,
            valueFractionSelector = { it.originalFraction },
            bytesSelector = { it.originalBytes }
        ),
        isSinglePoint = chartData.points.size == 1,
        isEmpty = false
    )
}

@Composable
internal fun DpiWaveChart(
    waveState: DpiWaveState,
    isEnabled: Boolean,
    isFirewallActive: Boolean,
    isPausedByVpn: Boolean,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val splitColor = if (isDark) AuroraTealAccent else PacketMeshLightTertiary
    val originalColor = if (isDark) GoogleDnsBlue else ExpressiveCobaltLight
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (isDark) 0.28f else 0.48f)

    val effectiveWaveState = if (isEnabled) waveState else DpiWaveState.EMPTY
    val chartData = remember(effectiveWaveState) { DpiWaveChartMapper.map(effectiveWaveState) }

    val reducedMotion = LocalReducedMotion.current
    val effectivePriority = LocalEffectivePerformancePriority.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var isLifecycleResumed by remember(lifecycleOwner) {
        mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
    }
    DisposableEffect(lifecycleOwner) {
        isLifecycleResumed = lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
        val observer = LifecycleEventObserver { source, _ ->
            isLifecycleResumed = source.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val motionActive by rememberMotionActive(
        !reducedMotion &&
            effectivePriority != VisualPerformancePriority.BATTERY_EFFICIENCY &&
            isLifecycleResumed
    )
    val animateMotion = motionActive &&
        isLifecycleResumed &&
        !reducedMotion &&
        effectivePriority != VisualPerformancePriority.BATTERY_EFFICIENCY

    val currentSignature = remember(isEnabled, effectiveWaveState, chartData) {
        val latestPoint = effectiveWaveState.points.lastOrNull()
        val latestTimestampMs = effectiveWaveState.latestTimestampMs
        if (!isEnabled || chartData.isEmpty || latestPoint == null || latestTimestampMs == null) {
            null
        } else {
            DpiWaveArrivalSignature(
                latestTimestampMs = latestTimestampMs,
                latestBucketStartMs = latestPoint.startMs,
                latestBucketSampleCount = latestPoint.sampleCount,
                latestBucketSplitBytes = latestPoint.splitBytes,
                latestBucketOriginalBytes = latestPoint.originalBytes
            )
        }
    }
    var lastSeenSignature by remember { mutableStateOf(currentSignature) }
    val arrivalPulse = remember { Animatable(0f) }

    LaunchedEffect(currentSignature, animateMotion) {
        if (currentSignature == null) {
            lastSeenSignature = null
            arrivalPulse.snapTo(0f)
            return@LaunchedEffect
        }
        val hasNewTelemetry = hasNewerTelemetry(lastSeenSignature, currentSignature)
        lastSeenSignature = currentSignature
        if (!animateMotion) {
            arrivalPulse.snapTo(0f)
        } else if (hasNewTelemetry) {
            arrivalPulse.snapTo(1f)
            arrivalPulse.animateTo(
                targetValue = 0f,
                animationSpec = MotionTokens.cleanTween(
                    durationMillis = 380,
                    priority = effectivePriority,
                    isReducedMotion = reducedMotion
                )
            )
        }
    }

    val density = LocalDensity.current
    val padXPx = with(density) { 4.dp.toPx() }
    val padTopPx = with(density) { 4.dp.toPx() }
    val padBottomPx = with(density) { 4.dp.toPx() }
    var canvasSize by remember { mutableStateOf(IntSize.Zero) }

    val layout = remember(chartData, canvasSize, padXPx, padTopPx, padBottomPx) {
        buildDpiWaveChartLayout(
            chartData = chartData,
            widthPx = canvasSize.width.toFloat(),
            heightPx = canvasSize.height.toFloat(),
            padXPx = padXPx,
            padTopPx = padTopPx,
            padBottomPx = padBottomPx
        )
    }

    val chartContentDesc = remember(isEnabled, isFirewallActive, isPausedByVpn, chartData, effectiveWaveState) {
        if (!isEnabled || chartData.isEmpty) {
            "TCP Split Wave chart. Standby, no telemetry."
        } else {
            "TCP Split Wave chart. ${chartData.points.size} time buckets across ${chartData.segmentCount} segments, " +
                "split ${effectiveWaveState.splitBytes} bytes, original ${effectiveWaveState.originalBytes} bytes."
        }
    }
    val chartStateDesc = remember(chartData) {
        if (chartData.isEmpty) {
            "Standby, no telemetry"
        } else {
            val segmentWord = if (chartData.segmentCount == 1) "segment" else "segments"
            val spanMs = (chartData.endMs - chartData.startMs).coerceAtLeast(0L)
            "${chartData.points.size} buckets, ${chartData.segmentCount} $segmentWord, span $spanMs ms"
        }
    }

    val currentPulse = arrivalPulse.value

    Column(modifier = modifier) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .onSizeChanged { canvasSize = it }
                .semantics {
                    contentDescription = chartContentDesc
                    stateDescription = chartStateDesc
                    dpiWaveChartLayout = layout
                    dpiWaveArrivalPulse = currentPulse
                    dpiWaveAnimateMotion = animateMotion
                }
                .testTag("dpi_wave_chart")
        ) {
            drawDpiWaveChartCanvas(
                chartData = chartData,
                cachedLayout = layout,
                padXPx = padXPx,
                padTopPx = padTopPx,
                padBottomPx = padBottomPx,
                isEnabled = isEnabled,
                isDark = isDark,
                accentColor = accentColor,
                gridColor = gridColor,
                splitColor = splitColor,
                originalColor = originalColor,
                pulse = currentPulse
            )
        }

        Spacer(modifier = Modifier.height(2.dp))

        if (chartData.isEmpty) {
            val statusLabel = when {
                !isEnabled -> "Engine standby"
                isPausedByVpn -> "Paused while VPN active"
                !isFirewallActive -> "Standby • Firewall off"
                else -> "Waiting for TLS/HTTP traffic"
            }
            Text(
                text = statusLabel,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.testTag("dpi_wave_empty_state")
            )
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    if (chartData.hasSplit) {
                        DpiWaveLegendItem(
                            label = "Split",
                            color = splitColor,
                            modifier = Modifier.testTag("dpi_wave_legend_split")
                        )
                    }
                    if (chartData.hasOriginal) {
                        DpiWaveLegendItem(
                            label = "Original",
                            color = originalColor,
                            modifier = Modifier.testTag("dpi_wave_legend_original")
                        )
                    }
                }
                Text(
                    text = DpiWaveChartMapper.VERTICAL_SCALE_LABEL,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.testTag("dpi_wave_scale_label")
                )
            }
        }
    }
}

@Composable
private fun DpiWaveLegendItem(
    label: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 10.sp,
                fontWeight = FontWeight.Medium
            ),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            softWrap = false
        )
    }
}

internal fun DrawScope.drawDpiWaveChartCanvas(
    chartData: DpiWaveChartData,
    cachedLayout: DpiWaveChartLayout?,
    padXPx: Float,
    padTopPx: Float,
    padBottomPx: Float,
    isEnabled: Boolean,
    isDark: Boolean,
    accentColor: Color,
    gridColor: Color,
    splitColor: Color,
    originalColor: Color,
    pulse: Float
) {
    val w = size.width
    val h = size.height
    if (w <= 0f || h <= 0f) return

    val drawLayout = if (
        cachedLayout != null &&
        cachedLayout.widthPx == w &&
        cachedLayout.heightPx == h
    ) {
        cachedLayout
    } else {
        buildDpiWaveChartLayout(
            chartData = chartData,
            widthPx = w,
            heightPx = h,
            padXPx = padXPx,
            padTopPx = padTopPx,
            padBottomPx = padBottomPx
        )
    }

    val midY = drawLayout.padTopPx + drawLayout.usableHeightPx * 0.5f
    val dashEffect = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 3.dp.toPx()))
    drawLine(
        color = gridColor.copy(alpha = gridColor.alpha * 0.65f),
        start = Offset(drawLayout.padXPx, midY),
        end = Offset(w - drawLayout.padXPx, midY),
        strokeWidth = 0.8.dp.toPx(),
        pathEffect = dashEffect
    )

    if (drawLayout.isEmpty) {
        drawLine(
            color = if (isEnabled) accentColor.copy(alpha = 0.35f) else gridColor,
            start = Offset(drawLayout.padXPx, drawLayout.baselineYPx),
            end = Offset(w - drawLayout.padXPx, drawLayout.baselineYPx),
            strokeWidth = 1.25.dp.toPx(),
            pathEffect = dashEffect
        )
        return
    }

    drawLine(
        color = gridColor,
        start = Offset(drawLayout.padXPx, drawLayout.baselineYPx),
        end = Offset(w - drawLayout.padXPx, drawLayout.baselineYPx),
        strokeWidth = 1.dp.toPx()
    )

    val overlapSinglePointRing = drawLayout.isSinglePoint &&
        chartData.hasSplit &&
        chartData.hasOriginal &&
        abs(
            (drawLayout.allSplitNodes.firstOrNull()?.yPx ?: 0f) -
                (drawLayout.allOriginalNodes.firstOrNull()?.yPx ?: 0f)
        ) < 4.dp.toPx()

    drawWaveSeries(
        segments = drawLayout.originalSegments,
        baselineY = drawLayout.baselineYPx,
        padTop = drawLayout.padTopPx,
        color = originalColor,
        strokeWidthPx = 1.75.dp.toPx(),
        fillAlpha = if (isDark) 0.16f else 0.12f,
        dotRadiusPx = 2.dp.toPx(),
        singlePointDotRadiusPx = if (overlapSinglePointRing) 4.8.dp.toPx() else 3.1.dp.toPx(),
        pulse = pulse,
        showPointDots = chartData.points.size <= 28
    )

    drawWaveSeries(
        segments = drawLayout.splitSegments,
        baselineY = drawLayout.baselineYPx,
        padTop = drawLayout.padTopPx,
        color = splitColor,
        strokeWidthPx = 2.dp.toPx(),
        fillAlpha = if (isDark) 0.24f else 0.16f,
        dotRadiusPx = 2.2.dp.toPx(),
        singlePointDotRadiusPx = 3.2.dp.toPx(),
        pulse = pulse,
        showPointDots = chartData.points.size <= 28
    )
}

private fun DrawScope.drawWaveSeries(
    segments: List<DpiWaveSeriesSegment>,
    baselineY: Float,
    padTop: Float,
    color: Color,
    strokeWidthPx: Float,
    fillAlpha: Float,
    dotRadiusPx: Float,
    singlePointDotRadiusPx: Float,
    pulse: Float,
    showPointDots: Boolean
) {
    if (segments.isEmpty()) return

    var latestActiveNode: DpiWaveSeriesNode? = null

    for (segment in segments) {
        val nodes = segment.nodes
        if (nodes.isEmpty()) continue

        for (node in nodes) {
            if (node.bytes > 0L) latestActiveNode = node
        }

        if (nodes.size == 1) {
            val node = nodes[0]
            if (node.bytes > 0L) {
                drawLine(
                    color = color.copy(alpha = 0.55f),
                    start = Offset(node.xPx, baselineY),
                    end = Offset(node.xPx, node.yPx),
                    strokeWidth = 1.75.dp.toPx(),
                    cap = StrokeCap.Round
                )
                drawCircle(
                    color = color,
                    radius = singlePointDotRadiusPx,
                    center = Offset(node.xPx, node.yPx)
                )
            }
            continue
        }

        val fillPath = Path().apply {
            moveTo(nodes.first().xPx, baselineY)
            for (node in nodes) {
                lineTo(node.xPx, node.yPx)
            }
            lineTo(nodes.last().xPx, baselineY)
            close()
        }
        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                colors = listOf(
                    color.copy(alpha = fillAlpha),
                    Color.Transparent
                ),
                startY = padTop,
                endY = baselineY
            )
        )

        val strokePath = Path().apply {
            moveTo(nodes.first().xPx, nodes.first().yPx)
            for (index in 1 until nodes.size) {
                val node = nodes[index]
                lineTo(node.xPx, node.yPx)
            }
        }
        drawPath(
            path = strokePath,
            color = color,
            style = Stroke(
                width = strokeWidthPx,
                cap = StrokeCap.Round,
                join = StrokeJoin.Round
            )
        )

        if (showPointDots) {
            for (node in nodes) {
                if (node.bytes > 0L) {
                    drawCircle(
                        color = color,
                        radius = dotRadiusPx,
                        center = Offset(node.xPx, node.yPx)
                    )
                }
            }
        }
    }

    if (pulse > 0f) {
        val node = latestActiveNode
        if (node != null) {
            drawCircle(
                color = color.copy(alpha = 0.34f * pulse),
                radius = singlePointDotRadiusPx + 4.dp.toPx() * pulse,
                center = Offset(node.xPx, node.yPx)
            )
            drawCircle(
                color = color,
                radius = singlePointDotRadiusPx + 0.6.dp.toPx() * pulse,
                center = Offset(node.xPx, node.yPx)
            )
        }
    }
}
