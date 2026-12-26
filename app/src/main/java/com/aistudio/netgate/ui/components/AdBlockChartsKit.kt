package com.aistudio.netgate.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aistudio.netgate.data.model.AdAnalyticsSummary
import com.aistudio.netgate.ui.theme.BlockedRed
import com.aistudio.netgate.ui.theme.DataAccent
import com.aistudio.netgate.ui.theme.EmeraldPrimary
import com.aistudio.netgate.ui.theme.LocalEffectivePerformancePriority
import com.aistudio.netgate.ui.theme.LocalIsDarkTheme
import com.aistudio.netgate.ui.theme.LocalReducedMotion
import com.aistudio.netgate.data.model.VisualPerformancePriority
import com.aistudio.netgate.ui.theme.WarningAmber
import com.aistudio.netgate.ui.theme.WifiAccent
import com.aistudio.netgate.ui.theme.WifiAccentDeep
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.roundToInt

/** Harmonized threat category slice used by the Analytics donut chart and legend. */
data class ThreatCategorySlice(
    val id: String,
    val label: String,
    val count: Long,
    val share: Float,
    val colorRole: ThreatSliceColorRole
)

enum class ThreatSliceColorRole {
    ADS,
    TRACKERS,
    MALWARE,
    PHISHING,
    TELEMETRY,
    CUSTOM
}

/** Layer item used by the Advanced tab's horizontal stacked Protection Coverage Matrix bar. */
data class CoverageLayer(
    val id: String,
    val label: String,
    val active: Boolean,
    val color: Color
)

/** Computes honest block-rate percentage in [0f, 100f] without division by zero. */
fun computeBlockRatePercent(totalRequests: Long, totalBlocked: Long): Float {
    if (totalRequests <= 0L) return if (totalBlocked > 0L) 100f else 0f
    return ((totalBlocked.toFloat() / totalRequests.toFloat()) * 100f).coerceIn(0f, 100f)
}

/** Formats block-rate percentage cleanly (e.g., "0%", "42.9%", "100%"). */
fun formatBlockRatePercent(percent: Float): String {
    val clamped = percent.coerceIn(0f, 100f)
    return if (clamped == 0f || clamped >= 99.95f) {
        "${clamped.roundToInt()}%"
    } else {
        String.format(Locale.US, "%.1f%%", clamped)
    }
}

/** Builds real threat category slices from [AdAnalyticsSummary] counts only. */
fun buildThreatCategorySlices(analytics: AdAnalyticsSummary): List<ThreatCategorySlice> {
    val raw = listOf(
        Triple("ads", "Ads", analytics.adsBlocked) to ThreatSliceColorRole.ADS,
        Triple("trackers", "Trackers", analytics.trackersBlocked) to ThreatSliceColorRole.TRACKERS,
        Triple("malware", "Malware", analytics.malwareBlocked) to ThreatSliceColorRole.MALWARE,
        Triple("phishing", "Phishing", analytics.phishingBlocked) to ThreatSliceColorRole.PHISHING,
        Triple("telemetry", "Telemetry", analytics.telemetryBlocked) to ThreatSliceColorRole.TELEMETRY,
        Triple("custom", "Custom", analytics.customRuleBlocked) to ThreatSliceColorRole.CUSTOM
    )
    val sum = raw.sumOf { it.first.third.coerceAtLeast(0L) }
    return raw.map { (meta, role) ->
        val safeCount = meta.third.coerceAtLeast(0L)
        ThreatCategorySlice(
            id = meta.first,
            label = meta.second,
            count = safeCount,
            share = if (sum > 0L) (safeCount.toFloat() / sum.toFloat()).coerceIn(0f, 1f) else 0f,
            colorRole = role
        )
    }
}

/** Resolves a slice's semantic theme-adaptive accent color. */
@Composable
fun ThreatSliceColorRole.resolveColor(): Color {
    val isDark = LocalIsDarkTheme.current
    return when (this) {
        ThreatSliceColorRole.ADS -> BlockedRed
        ThreatSliceColorRole.TRACKERS -> if (isDark) WifiAccent else WifiAccentDeep
        ThreatSliceColorRole.MALWARE -> WarningAmber
        ThreatSliceColorRole.PHISHING -> MaterialTheme.colorScheme.tertiary
        ThreatSliceColorRole.TELEMETRY -> DataAccent
        ThreatSliceColorRole.CUSTOM -> EmeraldPrimary
    }
}

/**
 * Buckets recent blocked timestamps into [barCount] evenly spaced intervals over the last 24h.
 * Returns normalized values in [0f, 1f], keeping all zeros when no events have occurred.
 */
fun buildSparklineSeries(
    blockedTimestamps: List<Long>,
    nowMs: Long = System.currentTimeMillis(),
    barCount: Int = 14,
    windowMs: Long = 24L * 3_600_000L
): List<Float> {
    if (barCount <= 0) return emptyList()
    val counts = LongArray(barCount)
    val start = nowMs - windowMs
    val bucketSize = (windowMs / barCount).coerceAtLeast(1L)
    for (ts in blockedTimestamps) {
        if (ts < start || ts > nowMs) continue
        val idx = ((ts - start) / bucketSize).toInt().coerceIn(0, barCount - 1)
        counts[idx] += 1L
    }
    val maxCount = counts.maxOrNull() ?: 0L
    if (maxCount == 0L) return List(barCount) { 0f }
    return counts.map { (it.toFloat() / maxCount.toFloat()).coerceIn(0f, 1f) }
}

/** Generates short axis labels for the selected range's start, middle, and end buckets. */
fun buildBucketAxisLabels(
    bucketCount: Int,
    rangeDays: Int,
    nowMs: Long = System.currentTimeMillis()
): Triple<String, String, String> {
    val totalMs = rangeDays * 86_400_000L
    val fmt = if (rangeDays <= 1) {
        SimpleDateFormat("h a", Locale.getDefault())
    } else {
        SimpleDateFormat("MMM d", Locale.getDefault())
    }
    val startLabel = fmt.format(Date(nowMs - totalMs))
    val midLabel = fmt.format(Date(nowMs - totalMs / 2L))
    val endLabel = if (rangeDays <= 1) "Now" else "Today"
    return Triple(startLabel, midLabel, endLabel)
}

/** Returns true when spring/sweep motion should be skipped in favor of instant updates. */
@Composable
fun shouldDisableAdChartMotion(): Boolean {
    val reducedMotion = LocalReducedMotion.current
    val priority = LocalEffectivePerformancePriority.current
    return reducedMotion || priority == VisualPerformancePriority.BATTERY_EFFICIENCY
}

/** Spring-animated float that snaps instantly under reduced motion or battery-efficiency mode. */
@Composable
fun rememberAdChartFloat(
    targetValue: Float,
    label: String,
    dampingRatio: Float = 0.80f,
    stiffness: Float = Spring.StiffnessMediumLow
): Float {
    val disableMotion = shouldDisableAdChartMotion()
    val state by animateFloatAsState(
        targetValue = targetValue,
        animationSpec = if (disableMotion) snap() else spring(
            dampingRatio = dampingRatio,
            stiffness = stiffness
        ),
        label = label
    )
    return state
}

/** Animated horizontal meter bar used for block rate, filter health, memory budget, and diagnostics. */
@Composable
fun ProportionalMeterBar(
    fraction: Float,
    startColor: Color,
    endColor: Color = startColor,
    height: Dp = 6.dp,
    trackColor: Color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (LocalIsDarkTheme.current) 0.16f else 0.14f),
    modifier: Modifier = Modifier
) {
    val clamped = fraction.coerceIn(0f, 1f)
    val animated by animateFloatAsState(
        targetValue = clamped,
        animationSpec = if (shouldDisableAdChartMotion()) snap() else spring(
            dampingRatio = 0.82f,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "proportional_meter_bar"
    )
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(CircleShape)
    ) {
        val corner = CornerRadius(size.height / 2f, size.height / 2f)
        drawRoundRect(color = trackColor, size = size, cornerRadius = corner)
        val fillW = (size.width * animated).coerceAtLeast(if (clamped > 0f) size.height else 0f)
        if (fillW > 0f) {
            drawRoundRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(startColor, endColor),
                    startX = 0f,
                    endX = fillW.coerceAtLeast(1f)
                ),
                size = Size(fillW.coerceAtMost(size.width), size.height),
                cornerRadius = corner
            )
        }
    }
}

/** Compact glowing bar sparkline for the Dashboard KPI bento card. */
@Composable
fun MiniBarSparkline(
    values: List<Float>,
    primaryColor: Color = if (LocalIsDarkTheme.current) WifiAccent else WifiAccentDeep,
    secondaryColor: Color = MaterialTheme.colorScheme.tertiary,
    modifier: Modifier = Modifier
) {
    val disableMotion = shouldDisableAdChartMotion()
    var revealed by remember(values) { mutableStateOf(disableMotion) }
    LaunchedEffect(values, disableMotion) {
        revealed = true
    }
    val progress = rememberAdChartFloat(
        targetValue = if (revealed) 1f else 0.12f,
        label = "mini_bar_sparkline_reveal"
    )
    val trackColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (LocalIsDarkTheme.current) 0.20f else 0.18f)
    Canvas(modifier = modifier) {
        if (values.isEmpty()) return@Canvas
        val slotW = size.width / values.size.toFloat()
        val barW = (slotW * 0.50f).coerceIn(2.dp.toPx(), 6.dp.toPx())
        val minDotH = 3.dp.toPx()
        val maxBarH = (size.height - 2.dp.toPx()).coerceAtLeast(minDotH)
        val corner = CornerRadius(barW / 2f, barW / 2f)

        values.forEachIndexed { idx, raw ->
            val v = raw.coerceIn(0f, 1f)
            val barH = if (v <= 0f) minDotH else (minDotH + (maxBarH - minDotH) * v * progress)
            val x = idx * slotW + (slotW - barW) / 2f
            val y = size.height - barH
            if (v <= 0f) {
                drawRoundRect(
                    color = trackColor,
                    topLeft = Offset(x, y),
                    size = Size(barW, barH),
                    cornerRadius = corner
                )
            } else {
                val blend = idx.toFloat() / (values.size - 1).coerceAtLeast(1)
                val barColor = Color(
                    red = primaryColor.red * (1f - blend) + secondaryColor.red * blend,
                    green = primaryColor.green * (1f - blend) + secondaryColor.green * blend,
                    blue = primaryColor.blue * (1f - blend) + secondaryColor.blue * blend,
                    alpha = 0.45f + 0.50f * v
                )
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(barColor.copy(alpha = 0.95f), barColor.copy(alpha = 0.48f)),
                        startY = y,
                        endY = size.height
                    ),
                    topLeft = Offset(x, y),
                    size = Size(barW, barH),
                    cornerRadius = corner
                )
            }
        }
    }
}

/**
 * Interactive dual spline area chart comparing total requests and blocked counts per bucket.
 * Supports drag scrubbing with haptic ticks, bounds-safe tooltip, and accessible tap columns.
 */
@Composable
fun DualSplineAreaChart(
    buckets: List<AnalyticsTimeBucket>,
    rangeDays: Int,
    selectedBucket: Int?,
    onSelectBucket: (Int?) -> Unit,
    requestsColor: Color = if (LocalIsDarkTheme.current) WifiAccent else WifiAccentDeep,
    blockedColor: Color = BlockedRed,
    showInlineLegend: Boolean = true,
    chartHeight: Dp = 118.dp,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val disableMotion = shouldDisableAdChartMotion()
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current

    var chartWidthPx by remember { mutableStateOf(0) }
    var triggered by remember(buckets, rangeDays) { mutableStateOf(disableMotion) }
    LaunchedEffect(buckets, rangeDays, disableMotion) {
        triggered = true
    }
    val reveal = rememberAdChartFloat(
        targetValue = if (triggered) 1f else 0.08f,
        label = "dual_spline_reveal"
    )

    val maxValue = remember(buckets) {
        buckets.maxOfOrNull { maxOf(it.requestCount, it.blockedCount) }?.coerceAtLeast(1L) ?: 1L
    }
    val axisLabels = remember(buckets.size, rangeDays) {
        buildBucketAxisLabels(buckets.size, rangeDays)
    }
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (isDark) 0.28f else 0.42f)
    val crosshairColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)

    Column(modifier = modifier.fillMaxWidth()) {
        if (showInlineLegend) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                LegendDot(color = requestsColor, label = "Requests")
                LegendDot(color = blockedColor, label = "Blocked")
                Spacer(modifier = Modifier.weight(1f))
                Text(
                    text = "Peak: ${formatWithCommas(maxValue)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
        }

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(chartHeight)
        ) {
            val topPadPx = with(density) { 12.dp.toPx() }
            val bottomPadPx = with(density) { 6.dp.toPx() }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .onSizeChanged { chartWidthPx = it.width }
                    .pointerInput(buckets.size) {
                        if (buckets.isEmpty()) return@pointerInput
                        detectHorizontalDragGestures(
                            onDragStart = { offset ->
                                val idx = ((offset.x / size.width.coerceAtLeast(1)) * buckets.size)
                                    .toInt()
                                    .coerceIn(0, buckets.lastIndex)
                                if (idx != selectedBucket) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSelectBucket(idx)
                                }
                            },
                            onHorizontalDrag = { change, _ ->
                                change.consume()
                                val idx = ((change.position.x / size.width.coerceAtLeast(1)) * buckets.size)
                                    .toInt()
                                    .coerceIn(0, buckets.lastIndex)
                                if (idx != selectedBucket) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSelectBucket(idx)
                                }
                            }
                        )
                    }
                    .pointerInput(buckets.size) {
                        if (buckets.isEmpty()) return@pointerInput
                        detectTapGestures { offset ->
                            val idx = ((offset.x / size.width.coerceAtLeast(1)) * buckets.size)
                                .toInt()
                                .coerceIn(0, buckets.lastIndex)
                            onSelectBucket(if (selectedBucket == idx) null else idx)
                        }
                    }
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height
                    val plotH = (h - topPadPx - bottomPadPx).coerceAtLeast(1f)
                    val baseY = h - bottomPadPx

                    // Dashed horizontal gridlines
                    val dashEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
                    for (step in 0..3) {
                        val y = topPadPx + (plotH * step / 3f)
                        drawLine(
                            color = gridColor,
                            start = Offset(0f, y),
                            end = Offset(w, y),
                            strokeWidth = 1.dp.toPx(),
                            pathEffect = if (step < 3) dashEffect else null
                        )
                    }

                    if (buckets.isEmpty()) return@Canvas

                    val count = buckets.size
                    val reqPoints = buckets.mapIndexed { i, b ->
                        val x = if (count == 1) w / 2f else (i.toFloat() / (count - 1)) * w
                        val ratio = (b.requestCount.toFloat() / maxValue.toFloat()).coerceIn(0f, 1f) * reveal
                        Offset(x, baseY - ratio * plotH)
                    }
                    val blkPoints = buckets.mapIndexed { i, b ->
                        val x = if (count == 1) w / 2f else (i.toFloat() / (count - 1)) * w
                        val ratio = (b.blockedCount.toFloat() / maxValue.toFloat()).coerceIn(0f, 1f) * reveal
                        Offset(x, baseY - ratio * plotH)
                    }

                    fun buildSmoothPaths(points: List<Offset>): Pair<Path, Path> {
                        val line = Path()
                        val area = Path()
                        if (points.isEmpty()) return line to area
                        line.moveTo(points.first().x, points.first().y)
                        area.moveTo(points.first().x, baseY)
                        area.lineTo(points.first().x, points.first().y)
                        for (i in 0 until points.lastIndex) {
                            val p0 = points[i]
                            val p1 = points[i + 1]
                            val cx = (p0.x + p1.x) / 2f
                            line.cubicTo(cx, p0.y, cx, p1.y, p1.x, p1.y)
                            area.cubicTo(cx, p0.y, cx, p1.y, p1.x, p1.y)
                        }
                        area.lineTo(points.last().x, baseY)
                        area.close()
                        return line to area
                    }

                    val (reqLine, reqArea) = buildSmoothPaths(reqPoints)
                    val (blkLine, blkArea) = buildSmoothPaths(blkPoints)

                    // Area fills
                    drawPath(
                        path = reqArea,
                        brush = Brush.verticalGradient(
                            colors = listOf(requestsColor.copy(alpha = if (isDark) 0.28f else 0.20f), Color.Transparent),
                            startY = topPadPx,
                            endY = baseY
                        )
                    )
                    drawPath(
                        path = blkArea,
                        brush = Brush.verticalGradient(
                            colors = listOf(blockedColor.copy(alpha = if (isDark) 0.30f else 0.22f), Color.Transparent),
                            startY = topPadPx,
                            endY = baseY
                        )
                    )

                    // Spline strokes
                    drawPath(
                        path = reqLine,
                        color = requestsColor,
                        style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                    drawPath(
                        path = blkLine,
                        color = blockedColor,
                        style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )

                    // Scrubbed crosshair & highlighted nodes
                    val activeIdx = selectedBucket?.takeIf { it in buckets.indices }
                    if (activeIdx != null) {
                        val rp = reqPoints[activeIdx]
                        val bp = blkPoints[activeIdx]
                        drawLine(
                            color = crosshairColor,
                            start = Offset(rp.x, topPadPx * 0.4f),
                            end = Offset(rp.x, baseY),
                            strokeWidth = 1.2.dp.toPx(),
                            pathEffect = dashEffect
                        )
                        drawCircle(
                            color = requestsColor.copy(alpha = 0.28f),
                            radius = 7.dp.toPx(),
                            center = rp
                        )
                        drawCircle(
                            color = requestsColor,
                            radius = 3.5.dp.toPx(),
                            center = rp
                        )
                        drawCircle(
                            color = blockedColor.copy(alpha = 0.28f),
                            radius = 7.dp.toPx(),
                            center = bp
                        )
                        drawCircle(
                            color = blockedColor,
                            radius = 3.5.dp.toPx(),
                            center = bp
                        )
                    }
                }

                // Accessible invisible tap columns for TalkBack and exact bucket selection
                Row(modifier = Modifier.fillMaxSize()) {
                    buckets.forEachIndexed { index, bucket ->
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clickable {
                                    onSelectBucket(if (selectedBucket == index) null else index)
                                }
                                .semantics {
                                    contentDescription = "Bucket ${index + 1}: ${bucket.requestCount} requests, ${bucket.blockedCount} blocked"
                                }
                        )
                    }
                }

                // Bounds-safe floating scrub tooltip anchored above crosshair
                val activeIdx = selectedBucket?.takeIf { it in buckets.indices }
                if (activeIdx != null && chartWidthPx > 0) {
                    val bucket = buckets[activeIdx]
                    val fractionX = if (buckets.size <= 1) 0.5f else activeIdx.toFloat() / (buckets.size - 1)
                    val tipWidthPx = with(density) { 164.dp.toPx() }.roundToInt()
                    val xPx = ((fractionX * chartWidthPx) - tipWidthPx / 2f)
                        .roundToInt()
                        .coerceIn(0, (chartWidthPx - tipWidthPx).coerceAtLeast(0))
                    val rateText = formatBlockRatePercent(
                        computeBlockRatePercent(bucket.requestCount, bucket.blockedCount)
                    )
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = if (isDark) 0.94f else 0.97f),
                        border = BorderStroke(1.dp, requestsColor.copy(alpha = 0.45f)),
                        shadowElevation = 4.dp,
                        modifier = Modifier
                            .offset { IntOffset(xPx, 0) }
                            .padding(top = 2.dp)
                            .testTag("analytics_spline_tooltip")
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)) {
                            Text(
                                text = "Bucket ${activeIdx + 1}: ${bucket.requestCount} requests, ${bucket.blockedCount} blocked",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Block rate: $rateText",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                color = blockedColor,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(4.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = axisLabels.first,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = axisLabels.second,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = axisLabels.third,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/** Tappable threat category breakdown donut ring paired with proportional legend bars. */
@Composable
fun ThreatCategoryDonutChart(
    slices: List<ThreatCategorySlice>,
    blockRatePercent: Float,
    selectedSliceId: String?,
    onSelectSlice: (String?) -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val disableMotion = shouldDisableAdChartMotion()
    var triggered by remember(slices) { mutableStateOf(disableMotion) }
    LaunchedEffect(slices, disableMotion) {
        triggered = true
    }
    val sweepReveal = rememberAdChartFloat(
        targetValue = if (triggered) 1f else 0.05f,
        label = "threat_donut_sweep"
    )
    val resolvedColors = slices.map { it.colorRole.resolveColor() }
    val nonZeroTotal = slices.sumOf { it.count }
    val activeSlice = slices.firstOrNull { it.id == selectedSliceId }
    val activeColor = activeSlice?.colorRole?.resolveColor() ?: MaterialTheme.colorScheme.primary
    val trackColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (isDark) 0.16f else 0.14f)

    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val stackVertically = maxWidth < 330.dp

        val donutCanvas: @Composable () -> Unit = {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(144.dp)
                    .pointerInput(slices, nonZeroTotal) {
                        if (nonZeroTotal <= 0L) return@pointerInput
                        detectTapGestures { offset ->
                            val cx = size.width / 2f
                            val cy = size.height / 2f
                            val dx = offset.x - cx
                            val dy = offset.y - cy
                            val dist = hypot(dx, dy)
                            val radius = minOf(size.width, size.height) / 2f
                            if (dist < radius * 0.42f || dist > radius * 1.05f) {
                                onSelectSlice(null)
                                return@detectTapGestures
                            }
                            var angle = (atan2(dy, dx) * 180f / PI.toFloat()) + 90f
                            if (angle < 0f) angle += 360f
                            var cursor = 0f
                            val hit = slices.firstOrNull { slice ->
                                if (slice.share <= 0f) return@firstOrNull false
                                val span = slice.share * 360f
                                val matched = angle >= cursor && angle <= cursor + span
                                cursor += span
                                matched
                            }
                            onSelectSlice(if (hit?.id == selectedSliceId) null else hit?.id)
                        }
                    }
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val baseStroke = 20.dp.toPx()
                    val selectedExtra = 4.dp.toPx()
                    val inset = baseStroke / 2f + selectedExtra
                    val arcSize = Size(size.width - inset * 2f, size.height - inset * 2f)
                    val topLeft = Offset(inset, inset)

                    drawArc(
                        color = trackColor,
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = baseStroke, cap = StrokeCap.Butt)
                    )

                    if (nonZeroTotal > 0L) {
                        var startAngle = -90f
                        val gapDegrees = 2.5f
                        slices.forEachIndexed { idx, slice ->
                            if (slice.share <= 0f) return@forEachIndexed
                            val fullSweep = slice.share * 360f * sweepReveal
                            val drawSweep = (fullSweep - gapDegrees).coerceAtLeast(if (fullSweep > 0.5f) 1.5f else 0f)
                            val isSelected = slice.id == selectedSliceId
                            val dimOther = selectedSliceId != null && !isSelected
                            val sliceColor = resolvedColors[idx].copy(alpha = if (dimOther) 0.28f else 0.95f)
                            drawArc(
                                color = sliceColor,
                                startAngle = startAngle + gapDegrees / 2f,
                                sweepAngle = drawSweep,
                                useCenter = false,
                                topLeft = topLeft,
                                size = arcSize,
                                style = Stroke(
                                    width = if (isSelected) baseStroke + selectedExtra else baseStroke,
                                    cap = StrokeCap.Butt
                                )
                            )
                            startAngle += fullSweep
                        }
                    }
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    if (activeSlice != null) {
                        Text(
                            text = formatCompactAnalyticsCount(activeSlice.count),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                            color = activeColor,
                            maxLines = 1
                        )
                        Text(
                            text = "${activeSlice.label} (${formatBlockRatePercent(activeSlice.share * 100f)})",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    } else {
                        Text(
                            text = formatBlockRatePercent(blockRatePercent),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1
                        )
                        Text(
                            text = if (nonZeroTotal > 0L) "Block Rate" else "No Data",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        val legendList: @Composable (Modifier) -> Unit = { listMod ->
            Column(
                modifier = listMod,
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                slices.forEachIndexed { idx, slice ->
                    val sliceColor = resolvedColors[idx]
                    val isSelected = slice.id == selectedSliceId
                    val pctText = if (nonZeroTotal > 0L) "${(slice.share * 100f).roundToInt()}%" else "0%"
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(
                                if (isSelected) sliceColor.copy(alpha = if (isDark) 0.16f else 0.12f)
                                else Color.Transparent
                            )
                            .clickable {
                                onSelectSlice(if (isSelected) null else slice.id)
                            }
                            .padding(horizontal = 6.dp, vertical = 3.dp)
                            .testTag("threat_donut_legend_${slice.id}"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(sliceColor)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = slice.label,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = if (isSelected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = pctText,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = androidx.compose.ui.text.style.TextAlign.End,
                            maxLines = 1,
                            modifier = Modifier.width(34.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        ProportionalMeterBar(
                            fraction = slice.share,
                            startColor = sliceColor,
                            height = 5.dp,
                            modifier = Modifier.width(38.dp)
                        )
                    }
                }
            }
        }

        if (stackVertically) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                donutCanvas()
                legendList(Modifier.fillMaxWidth())
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                donutCanvas()
                legendList(Modifier.weight(1f))
            }
        }
    }
}

/** Multi-segment horizontal stacked composition bar for the Advanced tab coverage matrix. */
@Composable
fun StackedCoverageBar(
    layers: List<CoverageLayer>,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val inactiveColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (isDark) 0.16f else 0.14f)
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(11.dp)
                .clip(CircleShape),
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            layers.forEach { layer ->
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .background(if (layer.active) layer.color else inactiveColor)
                )
            }
        }
        Spacer(modifier = Modifier.height(9.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            layers.forEach { layer ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(if (layer.active) layer.color else inactiveColor)
                    )
                    Text(
                        text = layer.label,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = if (layer.active) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(modifier = Modifier.width(5.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/**
 * Sleek theme-adaptive capsule segmented selector used for Analytics timeframes,
 * Safe Search / YouTube Restricted Mode, Adult Content mode, and Custom Rule filters.
 * Draws a crisp compact 28.dp visual capsule inside a 48.dp-tall accessible tap zone.
 */
@Composable
fun SegmentedPillSelector(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    activeColor: Color = MaterialTheme.colorScheme.primary,
    equalWidth: Boolean = false,
    horizontalItemPadding: Dp = 10.dp,
    testTagPrefix: String? = null
) {
    val isDark = LocalIsDarkTheme.current
    val disableMotion = shouldDisableAdChartMotion()
    val trackColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (isDark) 0.42f else 0.62f)
    val trackBorder = MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (isDark) 0.36f else 0.50f)
    val onActiveColor = if (activeColor.luminance() > 0.45f) Color(0xFF0A1420) else Color.White

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Surface(
            shape = CircleShape,
            color = trackColor,
            border = BorderStroke(0.8.dp, trackBorder),
            modifier = Modifier
                .then(if (equalWidth) Modifier.fillMaxWidth() else Modifier)
                .height(30.dp)
        ) {
            Row(
                modifier = Modifier.padding(2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                options.forEachIndexed { index, label ->
                    val isSelected = index == selectedIndex
                    val pillBg by animateColorAsState(
                        targetValue = if (isSelected) activeColor else Color.Transparent,
                        animationSpec = if (disableMotion) snap() else tween(durationMillis = 180),
                        label = "segmented_pill_bg_$index"
                    )
                    val textColor by animateColorAsState(
                        targetValue = if (isSelected) onActiveColor else MaterialTheme.colorScheme.onSurfaceVariant,
                        animationSpec = if (disableMotion) snap() else tween(durationMillis = 160),
                        label = "segmented_pill_text_$index"
                    )
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .then(if (equalWidth) Modifier.weight(1f) else Modifier)
                            .fillMaxHeight()
                            .clip(CircleShape)
                            .background(pillBg)
                            .clickable { onSelect(index) }
                            .then(
                                if (testTagPrefix != null) {
                                    Modifier.testTag("${testTagPrefix}_${index}")
                                } else {
                                    Modifier
                                }
                            )
                            .padding(horizontal = horizontalItemPadding)
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                fontSize = 11.sp
                            ),
                            color = textColor,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

/** Compact selectable pill chip with crisp 28.dp visual height inside a 48.dp-accessible tap zone. */
@Composable
fun TogglePillChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    accent: Color = MaterialTheme.colorScheme.primary,
    leadingDot: Boolean = false,
    leadingCheck: Boolean = false,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val disableMotion = shouldDisableAdChartMotion()
    val bg by animateColorAsState(
        targetValue = if (selected) {
            accent.copy(alpha = if (isDark) 0.22f else 0.14f)
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (isDark) 0.34f else 0.52f)
        },
        animationSpec = if (disableMotion) snap() else tween(durationMillis = 160),
        label = "toggle_pill_bg"
    )
    val border by animateColorAsState(
        targetValue = if (selected) {
            accent.copy(alpha = if (isDark) 0.65f else 0.52f)
        } else {
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.38f)
        },
        animationSpec = if (disableMotion) snap() else tween(durationMillis = 160),
        label = "toggle_pill_border"
    )
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(CircleShape)
            .clickable(onClick = onClick)
    ) {
        Surface(
            shape = CircleShape,
            color = bg,
            border = BorderStroke(if (selected) 1.dp else 0.8.dp, border),
            modifier = Modifier.height(28.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier.padding(horizontal = 10.dp)
            ) {
                if (leadingCheck && selected) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(13.dp)
                            .clip(CircleShape)
                            .background(accent.copy(alpha = 0.28f))
                    ) {
                        Canvas(modifier = Modifier.size(7.dp)) {
                            val p = Path().apply {
                                moveTo(size.width * 0.15f, size.height * 0.55f)
                                lineTo(size.width * 0.42f, size.height * 0.82f)
                                lineTo(size.width * 0.88f, size.height * 0.22f)
                            }
                            drawPath(
                                path = p,
                                color = accent,
                                style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                            )
                        }
                    }
                } else if (leadingDot) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(if (selected) accent else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f))
                    )
                }
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        fontSize = 11.sp
                    ),
                    color = if (selected) {
                        if (isDark) MaterialTheme.colorScheme.onSurface else accent
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

private fun formatCompactAnalyticsCount(value: Long): String {
    return when {
        value >= 1_000_000L -> String.format(Locale.US, "%.1fM", value / 1_000_000.0)
        value >= 1_000L -> String.format(Locale.US, "%.1fK", value / 1_000.0)
        else -> value.toString()
    }
}
