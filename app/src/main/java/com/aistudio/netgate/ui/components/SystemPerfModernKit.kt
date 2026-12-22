package com.aistudio.netgate.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aistudio.netgate.ui.theme.BlockedRed
import com.aistudio.netgate.ui.theme.LocalAnimationPolicy
import com.aistudio.netgate.ui.theme.LocalReducedMotion
import com.aistudio.netgate.ui.theme.EmeraldPrimary
import com.aistudio.netgate.ui.theme.WarningAmber
import com.aistudio.netgate.ui.haptics.LocalNetGateHaptics
import com.aistudio.netgate.ui.haptics.NetGateHapticCue
import kotlin.math.cos
import kotlin.math.sin

/**
 * Modern chart / gauge / bar kit for the System & Performance screen.
 * Every card goes through [PerfSectionCard], which follows the app's card accent rule:
 * the accent is passed as `borderAccent` only (Cyber Slate adds the hue wash, Material You /
 * Expressive show the border only).
 */

/** green < 60 %, amber < 85 %, red above; neutral when there is no reading. */
@Composable
internal fun perfLoadColor(fraction: Float?): Color = when {
    fraction == null -> MaterialTheme.colorScheme.outline
    fraction < 0.60f -> EmeraldPrimary
    fraction < 0.85f -> WarningAmber
    else -> BlockedRed
}

@Composable
internal fun PerfSectionCard(
    accent: Color,
    modifier: Modifier = Modifier,
    testTag: String? = null,
    onClick: (() -> Unit)? = null,
    contentPadding: Dp = 16.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(22.dp)
    val haptics = LocalNetGateHaptics.current
    FrostedSurface(
        shape = shape,
        borderAccent = accent.copy(alpha = 0.50f),
        modifier = modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clip(shape).clickable(onClick = {
            haptics.perform(NetGateHapticCue.CARD_TOUCH)
            onClick()
        }) else Modifier)
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(contentPadding),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = content
        )
    }
}

/** Animated ring gauge with a gradient sweep, a glowing end cap and a centred value. */
@Composable
internal fun PerfRingGauge(
    fraction: Float?,
    accent: Color,
    centerText: String,
    modifier: Modifier = Modifier,
    caption: String? = null,
    size: Dp = 104.dp,
    strokeWidth: Dp = 10.dp,
    centerTextAutoSize: androidx.compose.foundation.text.TextAutoSize? = null,
    captionAutoSize: androidx.compose.foundation.text.TextAutoSize? = null
) {
    val reducedMotion = LocalReducedMotion.current
    val animationPolicy = LocalAnimationPolicy.current
    val canAnimate = !reducedMotion && animationPolicy.canAnimate
    val animated by animateFloatAsState(
        targetValue = (fraction ?: 0f).coerceIn(0f, 1f),
        animationSpec = if (canAnimate) spring(stiffness = Spring.StiffnessLow) else snap(),
        label = "perfRingSweep"
    )
    val track = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f)
    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val sw = strokeWidth.toPx()
            val arcSize = Size(this.size.width - sw, this.size.height - sw)
            val topLeft = Offset(sw / 2f, sw / 2f)
            val sweepTotal = 270f
            drawArc(
                color = track,
                startAngle = 135f,
                sweepAngle = sweepTotal,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = sw, cap = StrokeCap.Round)
            )
            if (fraction != null && animated > 0.001f) {
                rotate(degrees = 135f, pivot = center) {
                    drawArc(
                        brush = Brush.sweepGradient(
                            0f to accent.copy(alpha = 0.45f),
                            0.75f to accent,
                            1f to accent,
                            center = center
                        ),
                        startAngle = 0f,
                        sweepAngle = sweepTotal * animated,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = sw, cap = StrokeCap.Round)
                    )
                }
                val angle = Math.toRadians((135f + sweepTotal * animated).toDouble())
                val radius = arcSize.width / 2f
                val end = Offset(
                    x = center.x + (radius * cos(angle)).toFloat(),
                    y = center.y + (radius * sin(angle)).toFloat()
                )
                drawCircle(color = Color.White.copy(alpha = 0.92f), radius = sw * 0.20f, center = end)
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = centerText,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                softWrap = false,
                autoSize = centerTextAutoSize
            )
            if (caption != null) {
                Text(
                    text = caption,
                    style = MaterialTheme.typography.labelSmall,
                    color = accent,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    autoSize = captionAutoSize
                )
            }
        }
    }
}

internal data class PerfSeries(
    val label: String,
    val color: Color,
    val values: List<Float?>,
    val min: Float? = null,
    val max: Float? = null,
    val filled: Boolean = false
)

/**
 * Smooth multi-series line / area chart. Each series is normalised on its own (or with the given
 * min / max), draws with a Bezier curve, an optional gradient fill, dashed grid lines and a
 * highlighted last point. The chart reveals itself left to right.
 */
@Composable
internal fun PerfAreaChart(
    series: List<PerfSeries>,
    modifier: Modifier = Modifier,
    height: Dp = 110.dp,
    showLegend: Boolean = true
) {
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.40f)
    val reducedMotion = LocalReducedMotion.current
    val reveal = remember { Animatable(if (reducedMotion) 1f else 0f) }
    LaunchedEffect(reducedMotion) {
        if (reducedMotion) {
            reveal.snapTo(1f)
        } else {
            reveal.animateTo(1f, tween(durationMillis = 800))
        }
    }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(height)
        ) {
            val w = size.width
            val h = size.height
            val padV = 8.dp.toPx()
            val dash = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
            listOf(0.25f, 0.5f, 0.75f).forEach { frac ->
                drawLine(
                    color = gridColor,
                    start = Offset(0f, h * frac),
                    end = Offset(w, h * frac),
                    strokeWidth = 1.dp.toPx(),
                    pathEffect = dash
                )
            }

            clipRect(right = w * reveal.value) {
                series.forEach { s ->
                    val indexed = s.values.mapIndexedNotNull { i, v -> v?.let { i to it } }
                    if (indexed.isEmpty()) return@forEach
                    val rawMin = s.min ?: indexed.minOf { it.second }
                    val rawMax = s.max ?: indexed.maxOf { it.second }
                    val range = (rawMax - rawMin).let { if (it < 1e-3f) 1f else it }
                    val lo = if (s.min == null) rawMin - range * 0.15f else rawMin
                    val hi = if (s.max == null) rawMax + range * 0.15f else rawMax
                    val span = (hi - lo).coerceAtLeast(1e-3f)
                    val n = s.values.size.coerceAtLeast(2)
                    val stepX = w / (n - 1)

                    fun px(i: Int) = i * stepX
                    fun py(v: Float) = (h - padV) - ((v - lo) / span).coerceIn(0f, 1f) * (h - padV * 2f)

                    val line = Path()
                    var prev: Pair<Float, Float>? = null
                    var prevIndex = -2
                    indexed.forEach { (i, v) ->
                        val x = px(i)
                        val y = py(v)
                        if (prev == null || i != prevIndex + 1) {
                            line.moveTo(x, y)
                        } else {
                            val (x0, y0) = prev!!
                            val mid = (x0 + x) / 2f
                            line.cubicTo(mid, y0, mid, y, x, y)
                        }
                        prev = x to y
                        prevIndex = i
                    }

                    if (s.filled && indexed.size >= 2) {
                        val fill = Path().apply {
                            addPath(line)
                            lineTo(px(indexed.last().first), h)
                            lineTo(px(indexed.first().first), h)
                            close()
                        }
                        drawPath(
                            path = fill,
                            brush = Brush.verticalGradient(
                                colors = listOf(s.color.copy(alpha = 0.12f), s.color.copy(alpha = 0f)),
                                startY = 0f,
                                endY = h
                            )
                        )
                    }
                    drawPath(
                        path = line,
                        color = s.color,
                        style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                    val last = indexed.last()
                    val lx = px(last.first)
                    val ly = py(last.second)
                    drawCircle(color = s.color.copy(alpha = 0.25f), radius = 7.dp.toPx(), center = Offset(lx, ly))
                    drawCircle(color = s.color, radius = 3.6.dp.toPx(), center = Offset(lx, ly))
                    drawCircle(color = Color.White.copy(alpha = 0.9f), radius = 1.4.dp.toPx(), center = Offset(lx, ly))
                }
            }
        }
        if (showLegend) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                series.filter { it.label.isNotBlank() }.forEach { ChartLegendItem(label = it.label, color = it.color) }
            }
        }
    }
}

internal data class PerfSegment(val label: String, val fraction: Float, val color: Color)

/** Rounded, gapped stacked bar (animated). Fractions are used as given; any remainder stays empty. */
@Composable
internal fun PerfStackedBar(
    segments: List<PerfSegment>,
    modifier: Modifier = Modifier,
    barHeight: Dp = 16.dp
) {
    val reducedMotion = LocalReducedMotion.current
    val animationPolicy = LocalAnimationPolicy.current
    val canAnimate = !reducedMotion && animationPolicy.canAnimate
    var started by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { started = true }
    val progress by animateFloatAsState(
        targetValue = if (started) 1f else 0f,
        animationSpec = if (canAnimate) tween(durationMillis = 700) else snap(),
        label = "perfStackedBar"
    )
    val track = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f)
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(barHeight)
    ) {
        val r = size.height / 2f
        drawRoundRect(color = track, size = size, cornerRadius = CornerRadius(r, r))
        val gap = 3.dp.toPx()
        val visible = segments.filter { it.fraction > 0.002f }
        val minSeg = 6.dp.toPx()
        val totalMin = minSeg * visible.size + gap * (visible.size - 1).coerceAtLeast(0)
        val usable = (size.width - totalMin).coerceAtLeast(0f)
        val totalFraction = visible.sumOf { it.fraction.toDouble() }.toFloat().coerceAtLeast(0.001f)
        var x = 0f
        visible.forEach { seg ->
            val segW = (minSeg + usable * (seg.fraction / totalFraction)) * progress
            if (segW > 1f) {
                drawRoundRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(seg.color.copy(alpha = 0.78f), seg.color),
                        startX = x,
                        endX = x + segW
                    ),
                    topLeft = Offset(x, 0f),
                    size = Size(segW, size.height),
                    cornerRadius = CornerRadius(r, r)
                )
            }
            x += segW + gap
        }
    }
}

/** Label + value above a thin animated gradient meter. */
@Composable
internal fun PerfMeterBar(
    label: String,
    valueText: String,
    fraction: Float?,
    accent: Color,
    modifier: Modifier = Modifier,
    barHeight: Dp = 8.dp,
    valueFontSize: TextUnit = 13.sp
) {
    val reducedMotion = LocalReducedMotion.current
    val animationPolicy = LocalAnimationPolicy.current
    val canAnimate = !reducedMotion && animationPolicy.canAnimate
    val animated by animateFloatAsState(
        targetValue = (fraction ?: 0f).coerceIn(0f, 1f),
        animationSpec = if (canAnimate) spring(stiffness = Spring.StiffnessLow) else snap(),
        label = "perfMeter"
    )
    val track = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f)
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Clip,
                autoSize = TextAutoSize.StepBased(minFontSize = 10.sp, maxFontSize = 11.sp, stepSize = 1.sp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = valueText,
                style = MaterialTheme.typography.labelMedium.copy(fontSize = valueFontSize),
                fontWeight = FontWeight.Bold,
                color = if (fraction != null) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Clip,
                autoSize = TextAutoSize.StepBased(minFontSize = 10.sp, maxFontSize = valueFontSize, stepSize = 1.sp),
                textAlign = TextAlign.End,
                modifier = Modifier.weight(1f)
            )
        }
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(barHeight)
        ) {
            val r = size.height / 2f
            drawRoundRect(color = track, size = size, cornerRadius = CornerRadius(r, r))
            if (fraction != null && animated > 0.004f) {
                val fillW = (size.width * animated).coerceAtLeast(size.height)
                drawRoundRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(accent.copy(alpha = 0.55f), accent),
                        endX = fillW
                    ),
                    size = Size(fillW, size.height),
                    cornerRadius = CornerRadius(r, r)
                )
            }
        }
    }
}

/** Small stat tile: icon badge, big value and a caption. */
@Composable
internal fun PerfMetricTile(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    horizontalPadding: Dp = 12.dp,
    labelSoftWrap: Boolean = true,
    labelOverflow: TextOverflow = TextOverflow.Ellipsis,
    labelAutoSize: TextAutoSize? = null,
    valueSoftWrap: Boolean = true,
    valueOverflow: TextOverflow = TextOverflow.Ellipsis,
    valueAutoSize: TextAutoSize? = null
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = accent.copy(alpha = 0.10f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.30f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = horizontalPadding, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (icon != null) {
                    IconsaxTwoToneIcon(
                        imageVector = icon,
                        contentDescription = null,
                iconSize = 15.dp,
                        primaryColor = accent, secondaryColor = accent.copy(alpha = 0.5f),
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                }
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = labelSoftWrap,
                    overflow = labelOverflow,
                    autoSize = labelAutoSize
                )
            }
                            Text(
                    text = value,
                    style = MaterialTheme.typography.titleSmall.copy(fontSize = 13.sp),
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                    softWrap = valueSoftWrap,
                    overflow = valueOverflow,
                    autoSize = valueAutoSize,
                    textAlign = TextAlign.Start
            )
        }
    }
}

/** Compact "dot + title + value" chip used by the runtime status grid. */
@Composable
internal fun PerfStatusChip(
    title: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = accent.copy(alpha = 0.10f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.32f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(accent)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Clip,
                    autoSize = TextAutoSize.StepBased(minFontSize = 9.sp, maxFontSize = 10.sp, stepSize = 1.sp),
                    modifier = Modifier.weight(1f)
                )
            }
            Text(
                text = value,
                style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp),
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Clip,
                autoSize = TextAutoSize.StepBased(minFontSize = 9.sp, maxFontSize = 12.sp, stepSize = 1.sp),
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
