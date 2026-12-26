@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.aistudio.netgate.ui.components
import io.eyram.iconsax.R as IconsaxR
import androidx.compose.ui.res.vectorResource

import android.content.Context
import android.content.Intent
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aistudio.netgate.service.ServiceEvent
import com.aistudio.netgate.service.ServiceEventLog
import com.aistudio.netgate.system.DeviceInfo
import com.aistudio.netgate.system.SystemPerformanceState
import com.aistudio.netgate.system.TrendSample
import com.aistudio.netgate.system.HourlyRollup
import com.aistudio.netgate.ui.theme.BlockedRed
import com.aistudio.netgate.ui.theme.DataAccent
import com.aistudio.netgate.ui.theme.EmeraldPrimary
import com.aistudio.netgate.ui.theme.LocalIsDarkTheme
import com.aistudio.netgate.ui.theme.LocalAnimationPolicy
import com.aistudio.netgate.ui.theme.rememberLifecycleMotionProgress
import com.aistudio.netgate.ui.theme.WarningAmber
import com.aistudio.netgate.ui.theme.WifiAccent
import com.aistudio.netgate.ui.theme.LocalReducedMotion
import com.aistudio.netgate.ui.theme.rememberMotionActive
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.sqrt

internal data class ChartSeries(
    val label: String,
    val color: Color,
    val values: List<Float?>,
    val axis: ChartAxis = ChartAxis.LEFT,
    val minFixed: Float? = null,
    val maxFixed: Float? = null,
    val filled: Boolean = false,
    val unit: String? = null
)

internal enum class ChartAxis { LEFT, RIGHT, HIDDEN }

@Composable
internal fun AppAndRamTabContent(
    perfState: SystemPerformanceState,
    trendSamples: List<TrendSample> = emptyList(),
    hourlyRollups: List<HourlyRollup> = emptyList(),
    events: List<com.aistudio.netgate.service.ServiceEvent>? = null,
    onClearHistory: () -> Unit,
    onOpenSelfTest: () -> Unit,
    modifier: Modifier = Modifier
) {
    val d = perfState.deviceInfo
    val context = LocalContext.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("sysperf_app_ram_content"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        CpuProcessHealthCard(perfState = perfState, trendSamples = trendSamples)
        HistoricalAnalyticsCard(trendSamples = trendSamples, hourlyRollups = hourlyRollups)
        DeviceHealthTimelineCard(
            perfState = perfState,
            trendSamples = trendSamples,
            events = events,
            onClearHistory = onClearHistory,
            onOpenSelfTest = onOpenSelfTest,
            context = context
        )
    }
}

@Composable
private fun CpuProcessHealthCard(
    perfState: SystemPerformanceState,
    trendSamples: List<TrendSample>
) {
    val d = perfState.deviceInfo
    FrostedSurface(
        shape = RoundedCornerShape(24.dp),
        borderAccent = DataAccent.copy(alpha = 0.50f),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("sysperf_cpu_process_health_card")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Surface(
                    shape = CircleShape,
                    color = DataAccent.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, DataAccent.copy(alpha = 0.40f)),
                    modifier = Modifier.size(36.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        IconsaxTwoToneIcon(imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_ram), contentDescription = null, primaryColor = DataAccent, secondaryColor = DataAccent.copy(alpha = 0.5f), iconSize = 18.dp, modifier = Modifier.size(18.dp))
                        val processPolicy = LocalAnimationPolicy.current
                        val processProgress = rememberLifecycleMotionProgress(
                            active = processPolicy.infiniteAnimationsEnabled,
                            durationMillis = when {
                                d == null -> 3600
                                d.threadCount > 24 -> 1200
                                else -> 1600
                            },
                            label = "cpu_process_core_dots"
                        ).value
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val center = Offset(size.width / 2f, size.height / 2f)
                            val orbit = size.minDimension * 0.40f
                            val activeIndex = if (d != null) (processProgress * 4f).toInt().coerceIn(0, 3) else -1
                            for (i in 0..3) {
                                val angle = (-90f + i * 90f) * (kotlin.math.PI / 180f).toFloat()
                                val point = Offset(
                                    center.x + orbit * kotlin.math.cos(angle),
                                    center.y + orbit * kotlin.math.sin(angle)
                                )
                                val isCurrent = i == activeIndex
                                drawCircle(
                                    color = DataAccent.copy(
                                        alpha = when {
                                            isCurrent -> 0.98f
                                            d != null -> 0.32f
                                            else -> 0.22f
                                        }
                                    ),
                                    radius = (if (isCurrent) 2.2.dp else 1.4.dp).toPx(),
                                    center = point
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "CPU & Process Health",
                        style = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp),
                        fontWeight = FontWeight.SemiBold,
                        color = DataAccent,
                        maxLines = 1,
                        overflow = TextOverflow.Clip,
                        softWrap = false
                    )
                    Text(
                        text = "Process & runtime",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
                LivePillAndUpdated(perfState = perfState)
            }

            if (d == null) {
                Text("Loading…", style = MaterialTheme.typography.bodyMedium)
            } else {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally)) {
                    KpiTile(
                        label = "CPU Time (est.)",
                        value = String.format(Locale.US, "%,d ms", d.processCpuTimeMs),
                        icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_speedometer),
                        accent = DataAccent,
                        modifier = Modifier.width(144.dp)
                    )
                    KpiTile(
                        label = "Process RAM",
                        value = formatBytes(d.processMemoryBytes),
                        icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_ram),
                        accent = WifiAccent,
                        modifier = Modifier.width(144.dp)
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally)) {
                    KpiTile(
                        label = "Threads",
                        value = String.format(Locale.US, "%,d", d.threadCount),
                        icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_layer),
                        accent = EmeraldPrimary,
                        modifier = Modifier.width(144.dp)
                    )
                    KpiTile(
                        label = "Open FDs",
                        value = String.format(Locale.US, "%,d", d.openFileDescriptorCount),
                        icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_document_text),
                        accent = WarningAmber,
                        modifier = Modifier.width(144.dp)
                    )
                }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.35f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("CPU & Memory Trend", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                            Text("Last 2 minutes", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        val samples = perfState.history.takeLast(60)
                        val cpuVals: List<Float?> = buildList {
                            add(null)
                            for (i in 1 until samples.size) {
                                val delta = (samples[i].cpuTimeMs - samples[i - 1].cpuTimeMs).coerceAtLeast(0L).toFloat()
                                add(delta)
                            }
                        }
                        val memVals: List<Float?> = samples.map { it.processMemoryBytes.toFloat() / 1048576f }
                        val (ramMinFixed, ramMaxFixed) = processRamChartRange(memVals)
                        if (samples.size < 2) {
                            SysPerfNoteText("Collecting data…")
                        } else {
                            NetChart(
                                height = 118.dp,
                                series = listOf(
                                    ChartSeries("CPU delta", EmeraldPrimary, cpuVals, ChartAxis.LEFT, minFixed = 0f, filled = true, unit = "ms/2s"),
                                    ChartSeries("Process RAM", WifiAccent, memVals, ChartAxis.RIGHT, minFixed = ramMinFixed, maxFixed = ramMaxFixed, unit = "MB")
                                ),
                                leftUnit = "ms/2s",
                                rightUnit = "MB",
                                xLabels = listOf("−120s", "−90s", "−60s", "−30s", "now")
                            )
                        }
                        ChartLegend(listOf("CPU delta (ms/2s)" to EmeraldPrimary, "Process RAM (MB)" to WifiAccent))
                    }
                }

                SectionHeader(icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_chart), title = "Memory Breakdown", accent = WifiAccent)
                MemoryBreakdownTile(d = d)
                SectionHeader(icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_ram), title = "System RAM", accent = DataAccent)
                SystemRamTile(d = d)
                SectionHeader(icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_clock), title = "Runtime Information", accent = EmeraldPrimary)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally)) {
                    PerfMetricTile(
                        label = "App Uptime",
                        value = formatDuration(d.appUptimeMs),
                        accent = EmeraldPrimary,
                        modifier = Modifier.width(144.dp).height(52.dp)
                    )
                    PerfMetricTile(
                        label = "Device Uptime",
                        value = formatDuration(d.uptimeMs),
                        accent = WifiAccent,
                        modifier = Modifier.width(144.dp).height(52.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun LivePillAndUpdated(perfState: SystemPerformanceState) {
    val reduced = LocalReducedMotion.current
    val motionActive by rememberMotionActive(!reduced)
    val dotAlpha = if (reduced || !motionActive) {
        1f
    } else {
        val infinite = rememberInfiniteTransition(label = "livePill")
        val pulse by infinite.animateFloat(
            initialValue = 0.5f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
            label = "livePulse"
        )
        pulse
    }
    var now by remember { mutableStateOf(System.currentTimeMillis()) }
    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(lifecycleOwner) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                kotlinx.coroutines.delay(1000)
                now = System.currentTimeMillis()
            }
        }
    }
    val last = perfState.history.lastOrNull()?.timestampMs
    val ago = if (last == null) 0 else ((now - last) / 1000L).coerceAtLeast(0L)
    Column(horizontalAlignment = Alignment.End) {
        Surface(
            shape = RoundedCornerShape(11.dp),
            color = EmeraldPrimary.copy(alpha = 0.16f),
            border = BorderStroke(1.dp, EmeraldPrimary.copy(alpha = 0.40f)),
            modifier = Modifier
                .width(62.dp)
                .height(22.dp)
                .testTag("sysperf_live_pill")
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 8.dp)) {
                Box(Modifier.size(7.dp).clip(CircleShape).background(EmeraldPrimary.copy(alpha = dotAlpha)))
                Spacer(Modifier.width(4.dp))
                Text("Live", style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp), color = EmeraldPrimary, fontWeight = FontWeight.SemiBold)
            }
        }
        Text(
            text = "Updated ${ago}s ago",
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.testTag("sysperf_updated_ago")
        )
    }
}

@Composable
private fun KpiTile(
    label: String,
    value: String,
    icon: ImageVector,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = accent.copy(alpha = 0.10f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.30f)),
        modifier = modifier.height(56.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(shape = CircleShape, color = accent.copy(alpha = 0.15f), border = BorderStroke(1.dp, accent.copy(alpha = 0.30f)), modifier = Modifier.size(36.dp)) {
                Box(contentAlignment = Alignment.Center) {
                    IconsaxTwoToneIcon(icon, contentDescription = null,
                iconSize = 28.dp, primaryColor = accent, secondaryColor = accent.copy(alpha = 0.5f), modifier = Modifier.size(28.dp))
                }
            }
            Spacer(Modifier.width(8.dp))
            Column {
                Text(label, style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp), color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                Text(
                    value,
                    style = MaterialTheme.typography.titleSmall.copy(fontSize = 14.sp),
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    autoSize = androidx.compose.foundation.text.TextAutoSize.StepBased(
                        minFontSize = 10.sp,
                        maxFontSize = 14.sp,
                        stepSize = 1.sp
                    )
                )
            }
        }
    }
}

@Composable
private fun MemoryBreakdownTile(d: DeviceInfo) {
    val process = d.processMemoryBytes.coerceAtLeast(1L).toFloat()
    val java = d.javaHeapUsedBytes.toFloat().coerceIn(0f, process)
    val native = d.nativeHeapUsedBytes.toFloat().coerceIn(0f, (process - java).coerceAtLeast(0f))
    val other = (process - java - native).coerceAtLeast(0f)
    val totalMb = process / (1024f * 1024f)
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.35f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(modifier = Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(96.dp), contentAlignment = Alignment.Center) {
                Canvas(Modifier.matchParentSize()) {
                    val stroke = 14.dp.toPx()
                    val sizePx = Size(this.size.width - stroke, this.size.height - stroke)
                    val topLeft = Offset(stroke / 2f, stroke / 2f)
                    var start = -90f
                    val segments = listOf(
                        Triple(java / process, EmeraldPrimary, "Java Heap"),
                        Triple(native / process, WarningAmber, "Native Heap"),
                        Triple(other / process, WifiAccent, "Other")
                    )
                    segments.forEach { (frac, color, _) ->
                        if (frac > 0f) {
                            drawArc(color = color, startAngle = start, sweepAngle = frac * 360f, useCenter = false, topLeft = topLeft, size = sizePx, style = Stroke(width = stroke, cap = StrokeCap.Round))
                            start += frac * 360f
                        }
                    }
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(String.format(Locale.US, "%.1f", totalMb), style = MaterialTheme.typography.titleMedium.copy(fontSize = 16.sp), fontWeight = FontWeight.Bold)
                    Text("MB", style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp))
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
                MemoryBreakdownRow("Java Heap", java, process, EmeraldPrimary)
                MemoryBreakdownRow("Native Heap", native, process, WarningAmber)
                MemoryBreakdownRow("Other", other, process, WifiAccent)
            }
        }
    }
}

@Composable
private fun MemoryBreakdownRow(label: String, value: Float, total: Float, color: Color) {
    val pct = if (total > 0f) (value / total * 100f) else 0f
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(8.dp).clip(CircleShape).background(color))
            Spacer(Modifier.width(6.dp))
            Text(label, style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp), maxLines = 1)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(formatBytes(value.toLong()), style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp), fontWeight = FontWeight.SemiBold)
            Text(String.format(Locale.US, "%.0f%%", pct), style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp), color = color, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun SystemRamTile(d: DeviceInfo) {
    val frac = if (d.memoryInfoAvailable) {
        ((d.totalRamBytes - d.availableRamBytes).coerceAtLeast(0L).toFloat() / d.totalRamBytes.coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f)
    } else null
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.35f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconsaxTwoToneIcon(imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_ram), contentDescription = null, primaryColor = DataAccent, secondaryColor = DataAccent.copy(alpha = 0.5f), iconSize = 14.dp, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("System RAM", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                }
                Text(frac?.let { "${(it * 100).toInt()}% used" } ?: "Unavailable", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
            }
            val trackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)
            Box(Modifier.fillMaxWidth().height(8.dp)) {
                Canvas(Modifier.matchParentSize()) {
                    val r = 4.dp.toPx()
                    drawRoundRect(color = trackColor, cornerRadius = androidx.compose.ui.geometry.CornerRadius(r, r))
                    if (frac != null) {
                        drawRoundRect(
                            brush = Brush.horizontalGradient(listOf(DataAccent, WifiAccent)),
                            size = Size(size.width * frac, size.height),
                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(r, r)
                        )
                    }
                }
            }
            Text(
                text = "${formatBytes(d.totalRamBytes)} total · ${formatBytes(d.availableRamBytes)} free",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun HistoricalAnalyticsIconBadge(
    accent: Color,
    hasAnalyticsData: Boolean
) {
    val isDark = LocalIsDarkTheme.current
    val policy = LocalAnimationPolicy.current
    val progress = rememberLifecycleMotionProgress(
        active = policy.infiniteAnimationsEnabled,
        durationMillis = if (hasAnalyticsData) 2200 else 3600,
        label = "historical_analytics_orbit"
    ).value

    Surface(
        shape = CircleShape,
        color = accent.copy(alpha = if (isDark) 0.16f else 0.10f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.40f)),
        modifier = Modifier.size(32.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            IconsaxTwoToneIcon(
                imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_chart),
                contentDescription = null,
                iconSize = 18.dp,
                primaryColor = accent, secondaryColor = accent.copy(alpha = 0.5f),
                modifier = Modifier.size(18.dp)
            )
            Canvas(modifier = Modifier.fillMaxSize()) {
                val center = Offset(size.width / 2f, size.height / 2f)
                val orbit = size.minDimension * 0.40f
                val baseAngle = progress * 2f * kotlin.math.PI.toFloat()
                for (i in 0..2) {
                    val angle = baseAngle + i * (2f * kotlin.math.PI.toFloat() / 3f)
                    val point = Offset(
                        center.x + orbit * kotlin.math.cos(angle),
                        center.y + orbit * kotlin.math.sin(angle)
                    )
                    drawCircle(
                        color = accent.copy(alpha = if (hasAnalyticsData) 0.95f else 0.35f),
                        radius = (if (i == 0) 2.0.dp else 1.4.dp).toPx(),
                        center = point
                    )
                }
            }
        }
    }
}

@Composable
internal fun HistoricalAnalyticsCard(trendSamples: List<TrendSample>, hourlyRollups: List<HourlyRollup>) {
    var range by remember { mutableStateOf("1H") }
    var metric by remember { mutableStateOf("CPU") }
    val ranges = listOf("1H", "6H", "24H", "7D")
    val metrics = listOf("CPU", "Memory", "Traffic", "Restarts")
    val metricIcons = mapOf(
        "CPU" to ImageVector.vectorResource(id = IconsaxR.drawable.twotone_ram),
        "Memory" to ImageVector.vectorResource(id = IconsaxR.drawable.twotone_archive),
        "Traffic" to ImageVector.vectorResource(id = IconsaxR.drawable.twotone_arrow_swap_horizontal),
        "Restarts" to ImageVector.vectorResource(id = IconsaxR.drawable.twotone_refresh)
    )
    val metricAccents = mapOf(
        "CPU" to EmeraldPrimary,
        "Memory" to DataAccent,
        "Traffic" to EmeraldPrimary,
        "Restarts" to WarningAmber
    )
    val is7D = range == "7D"
    val samples = when (range) {
        "1H" -> trendSamples.takeLast(60)
        "6H" -> trendSamples.takeLast(360)
        "24H" -> trendSamples.takeLast(1440)
        else -> emptyList()
    }
    val cpuValues: List<Float?> = if (is7D) {
        hourlyRollups.map { it.avgCpuMs?.let { v -> v / 30f } }
    } else {
        buildList {
            add(null)
            for (i in 1 until samples.size) {
                val delta = (samples[i].processCpuTimeMs - samples[i - 1].processCpuTimeMs).coerceAtLeast(0L).toFloat()
                add(delta / 30f)
            }
        }
    }
    val memValues: List<Float?> = if (is7D) {
        hourlyRollups.map { it.lastMemoryBytes.toFloat() / 1048576f }
    } else {
        samples.map { it.processMemoryBytes.toFloat() / 1048576f }
    }
    val (ramMinFixed, ramMaxFixed) = processRamChartRange(memValues)
    val rxValues: List<Float?> = if (is7D) {
        hourlyRollups.map { it.rxBytes?.toFloat()?.let { v -> v / 1048576f } }
    } else {
        buildList {
            add(null)
            for (i in 1 until samples.size) {
                val delta = (samples[i].trafficRxBytes ?: 0L) - (samples[i - 1].trafficRxBytes ?: 0L)
                add(if (delta < 0) 0f else delta.toFloat() / 1048576f)
            }
        }
    }
    val txValues: List<Float?> = if (is7D) {
        hourlyRollups.map { it.txBytes?.toFloat()?.let { v -> v / 1048576f } }
    } else {
        buildList {
            add(null)
            for (i in 1 until samples.size) {
                val delta = (samples[i].trafficTxBytes ?: 0L) - (samples[i - 1].trafficTxBytes ?: 0L)
                add(if (delta < 0) 0f else delta.toFloat() / 1048576f)
            }
        }
    }
    val restartValues: List<Float?> = if (is7D) {
        hourlyRollups.map { it.restarts.toFloat() }
    } else {
        buildList {
            add(null)
            for (i in 1 until samples.size) {
                val delta = samples[i].restartCount - samples[i - 1].restartCount
                add(delta.coerceAtLeast(0).toFloat())
            }
        }
    }
    val avgCpu = cpuValues.filterNotNull().let { if (it.isEmpty()) null else it.average().toFloat() }
    val peakCpu = cpuValues.filterNotNull().maxOrNull()
    val totalRxBytes = if (is7D) {
        hourlyRollups.mapNotNull { it.rxBytes }.sum()
    } else {
        var s = 0L
        for (i in 1 until samples.size) {
            val delta = (samples[i].trafficRxBytes ?: 0L) - (samples[i - 1].trafficRxBytes ?: 0L)
            if (delta > 0) s += delta
        }
        s
    }
    val totalTxBytes = if (is7D) {
        hourlyRollups.mapNotNull { it.txBytes }.sum()
    } else {
        var s = 0L
        for (i in 1 until samples.size) {
            val delta = (samples[i].trafficTxBytes ?: 0L) - (samples[i - 1].trafficTxBytes ?: 0L)
            if (delta > 0) s += delta
        }
        s
    }
    val trafficAvailable = trendSamples.any { it.trafficRxBytes != null || it.trafficTxBytes != null } || hourlyRollups.any { it.rxBytes != null }

    val chartSeries = when (metric) {
        "CPU" -> listOf(ChartSeries("CPU delta", EmeraldPrimary, cpuValues, ChartAxis.LEFT, minFixed = 0f, filled = true, unit = "ms/2s"))
        "Memory" -> listOf(ChartSeries("Process RAM", DataAccent, memValues, ChartAxis.LEFT, minFixed = ramMinFixed, maxFixed = ramMaxFixed, filled = true, unit = "MB"))
        "Traffic" -> listOf(
            ChartSeries("RX", EmeraldPrimary, rxValues, ChartAxis.LEFT, minFixed = 0f, filled = true, unit = "MB"),
            ChartSeries("TX", WifiAccent, txValues, ChartAxis.LEFT, minFixed = 0f, unit = "MB")
        )
        else -> listOf(ChartSeries("Restarts", WarningAmber, restartValues, ChartAxis.LEFT, minFixed = 0f, filled = true, unit = "count"))
    }
    val unit = when (metric) {
        "CPU" -> "ms/2s"
        "Memory" -> "MB"
        "Traffic" -> "MB"
        else -> "count"
    }
    val xLabels = when (range) {
        "1H" -> listOf("-60m", "-45m", "-30m", "-15m", "now")
        "6H" -> listOf("-6h", "-4.5h", "-3h", "-1.5h", "now")
        "24H" -> buildHistoricalAnalyticsXLabels(samples)
        else -> listOf("Mon", "Tue", "Wed", "Thu", "Sun")
    }

    FrostedSurface(
        shape = RoundedCornerShape(24.dp),
        borderAccent = WifiAccent.copy(alpha = 0.50f),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("sysperf_historical_analytics_card")
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            SysPerfCardHeader(
                title = "Historical Analytics",
                subtitle = "Long-term trends",
                iconSlot = {
                    HistoricalAnalyticsIconBadge(
                        accent = WifiAccent,
                        hasAnalyticsData = chartSeries.first().values.filterNotNull().isNotEmpty()
                    )
                },
                accent = WifiAccent
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                ranges.forEach { r ->
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (r == range) WifiAccent.copy(alpha = 0.20f) else MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.4f),
                        border = BorderStroke(1.dp, if (r == range) WifiAccent else MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.weight(1f).height(32.dp).clickable { range = r }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(r, style = MaterialTheme.typography.labelSmall, fontWeight = if (r == range) FontWeight.Bold else FontWeight.Normal, color = if (r == range) WifiAccent else MaterialTheme.colorScheme.onSurface)
                        }
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                metrics.forEach { m ->
                    val mAccent = metricAccents[m]!!
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (m == metric) mAccent.copy(alpha = 0.18f) else MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.4f),
                        border = BorderStroke(1.dp, if (m == metric) mAccent else MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.weight(1f).height(36.dp).clickable { metric = m }
                    ) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                            IconsaxTwoToneIcon(metricIcons[m]!!, contentDescription = null,
                iconSize = 12.dp, primaryColor = mAccent, secondaryColor = mAccent.copy(alpha = 0.5f), modifier = Modifier.size(12.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(
                                m,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                                fontWeight = if (m == metric) FontWeight.Bold else FontWeight.Normal,
                                color = if (m == metric) mAccent else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Clip,
                                autoSize = if (m == "Restarts") androidx.compose.foundation.text.TextAutoSize.StepBased(minFontSize = 10.sp, maxFontSize = 11.sp, stepSize = 1.sp) else null
                            )
                        }
                    }
                }
            }
            if (chartSeries.first().values.filterNotNull().isEmpty()) {
                SysPerfNoteText("Collecting data…")
            } else {
                NetChart(
                    height = 150.dp,
                    series = chartSeries,
                    leftUnit = unit,
                    xLabels = xLabels,
                    bubble = true
                )
            }
            when (metric) {
                "CPU" -> ChartLegend(listOf("CPU delta (ms/2s)" to EmeraldPrimary))
                "Memory" -> ChartLegend(listOf("Process RAM (MB)" to DataAccent))
                "Traffic" -> ChartLegend(listOf("RX (MB)" to EmeraldPrimary, "TX (MB)" to WifiAccent))
                else -> ChartLegend(listOf("Restarts (count)" to WarningAmber))
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally)) {
                KpiTile(label = "Avg CPU", value = avgCpu?.let { String.format(Locale.US, "%,.0f ms", it) } ?: "—", icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_speedometer), accent = EmeraldPrimary, modifier = Modifier.width(144.dp))
                KpiTile(label = "Peak CPU", value = peakCpu?.let { String.format(Locale.US, "%,.0f ms", it) } ?: "—", icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_chart), accent = DataAccent, modifier = Modifier.width(144.dp))
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally)) {
                KpiTile(label = "Total RX", value = if (trafficAvailable) formatBytes(totalRxBytes) else "Not available", icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_arrow_down), accent = EmeraldPrimary, modifier = Modifier.width(144.dp))
                KpiTile(label = "Total TX", value = if (trafficAvailable) formatBytes(totalTxBytes) else "Not available", icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_arrow_up), accent = WifiAccent, modifier = Modifier.width(144.dp))
            }
        }
    }
}

@Composable
private fun DeviceHealthTimelineIconBadge(
    accent: Color,
    hasTimelineData: Boolean
) {
    val isDark = LocalIsDarkTheme.current
    val policy = LocalAnimationPolicy.current
    val progress = rememberLifecycleMotionProgress(
        active = policy.infiniteAnimationsEnabled,
        durationMillis = if (hasTimelineData) 1700 else 3600,
        label = "health_timeline_marker"
    ).value

    Surface(
        shape = CircleShape,
        color = accent.copy(alpha = if (isDark) 0.16f else 0.10f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.40f)),
        modifier = Modifier.size(32.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            IconsaxTwoToneIcon(
                imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_heart),
                contentDescription = null,
                iconSize = 18.dp,
                primaryColor = accent, secondaryColor = accent.copy(alpha = 0.5f),
                modifier = Modifier.size(18.dp)
            )
            Canvas(modifier = Modifier.fillMaxSize()) {
                val startX = 7.dp.toPx()
                val endX = size.width - 7.dp.toPx()
                val baselineY = size.height - 5.5.dp.toPx()
                drawLine(
                    color = accent.copy(alpha = if (hasTimelineData) 0.35f else 0.20f),
                    start = Offset(startX, baselineY),
                    end = Offset(endX, baselineY),
                    strokeWidth = 1.2.dp.toPx(),
                    cap = StrokeCap.Round
                )
                val markerX = startX + progress * (endX - startX)
                drawCircle(
                    color = accent.copy(alpha = if (hasTimelineData) 0.98f else 0.40f),
                    radius = 2.0.dp.toPx(),
                    center = Offset(markerX, baselineY)
                )
            }
        }
    }
}

@Composable
private fun DeviceHealthTimelineCard(
    perfState: SystemPerformanceState,
    trendSamples: List<TrendSample>,
    events: List<com.aistudio.netgate.service.ServiceEvent>? = null,
    onClearHistory: () -> Unit,
    onOpenSelfTest: () -> Unit,
    context: Context
) {
    val d = perfState.deviceInfo
    val battery = perfState.battery
    val collectedEvents by ServiceEventLog.events.collectAsStateWithLifecycle()
    val resolvedEvents = events ?: collectedEvents
    var showAllEvents by remember { mutableStateOf(false) }
    var showClearDialog by remember { mutableStateOf(false) }
    val sheetState = rememberModalBottomSheetState()

    val trendPoints = trendSamples.map {
        HealthPoint(it.timestampMs, it.batteryPercent?.toFloat(), it.batteryTempC, it.processMemoryBytes.toFloat() / 1048576f)
    }
    val lastTrend = trendPoints.lastOrNull()?.t ?: 0L
    val recentPoints = perfState.history
        .filter { it.timestampMs > lastTrend }
        .map { HealthPoint(it.timestampMs, it.batteryPercent?.toFloat(), it.batteryTempC, it.processMemoryBytes.toFloat() / 1048576f) }
    val points = (trendPoints + recentPoints).sortedBy { it.t }
    val batteryVals = points.map { it.battery }
    val tempVals = points.map { it.temp }
    val memVals = points.map { it.mem }
    val hasEnough = points.size >= 2

    FrostedSurface(
        shape = RoundedCornerShape(24.dp),
        borderAccent = EmeraldPrimary.copy(alpha = 0.50f),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("sysperf_device_health_timeline_card")
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            SysPerfCardHeader(
                title = "Device Health Timeline",
                subtitle = "Battery, temperature & memory",
                iconSlot = {
                    DeviceHealthTimelineIconBadge(
                        accent = EmeraldPrimary,
                        hasTimelineData = hasEnough
                    )
                },
                accent = EmeraldPrimary
            )

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterHorizontally)) {
                HealthTile(label = "Battery %", value = battery.levelPercent?.let { "$it%" } ?: "—", icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_battery_full), accent = EmeraldPrimary, modifier = Modifier.width(93.dp).height(52.dp))
                HealthTile(label = "Temp", value = battery.temperatureCelsius?.let { String.format(Locale.US, "%.1f °C", it) } ?: "—", icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_sun), accent = WarningAmber, modifier = Modifier.width(93.dp).height(52.dp))
                HealthTile(label = "Status", value = battery.chargingStatus, icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_flash), accent = DataAccent, modifier = Modifier.width(93.dp).height(52.dp), valueSize = 12.sp)
            }

            if (!hasEnough) {
                SysPerfNoteText("Collecting data…")
            } else {
                val memMax = memVals.filterNotNull().maxOrNull() ?: 0f
                val memMin = memVals.filterNotNull().minOrNull() ?: 0f
                val memRangeFrac = if (memMax > 0f) (memMax - memMin) / memMax else 0f
                val memMaxFixed = (memMax * 1.15f).coerceAtLeast(1f)
                val memMinFixed = if (memRangeFrac < 0.02f) memMax * 0.85f else 0f
                NetChart(
                    height = 150.dp,
                    series = listOf(
                        ChartSeries("Battery %", EmeraldPrimary, batteryVals, ChartAxis.LEFT, minFixed = 0f, maxFixed = 100f, filled = true, unit = "%"),
                        ChartSeries("Temperature", WarningAmber, tempVals, ChartAxis.RIGHT, minFixed = 0f, maxFixed = 60f, unit = "°C"),
                        ChartSeries("Process memory", WifiAccent, memVals, ChartAxis.HIDDEN, minFixed = memMinFixed, maxFixed = memMaxFixed, unit = "MB")
                    ),
                    leftUnit = "%",
                    rightUnit = "°C",
                    xLabels = buildHealthXLabels(points),
                    bubble = true
                )
                ChartLegend(listOf("Battery %" to EmeraldPrimary, "Temperature" to WarningAmber, "Process memory (MB)" to WifiAccent))
            }
            if (points.size in 2..9) {
                Text("History builds up every minute", style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Recent Events", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                Text("View all", style = MaterialTheme.typography.labelSmall, color = DataAccent, modifier = Modifier.clickable { showAllEvents = true })
            }
            if (resolvedEvents.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
                    resolvedEvents.takeLast(3).reversed().forEachIndexed { index, e ->
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.height(28.dp)) {
                            val color = when (e.kind) {
                                com.aistudio.netgate.service.ServiceEventKind.ERROR -> BlockedRed
                                com.aistudio.netgate.service.ServiceEventKind.RECOVERY -> WarningAmber
                                else -> DataAccent
                            }
                            Box(Modifier.size(8.dp).clip(CircleShape).background(color))
                            Spacer(Modifier.width(8.dp))
                            Text(SimpleDateFormat("HH:mm", Locale.US).format(Date(e.timestampMs)), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.width(8.dp))
                            Text(e.message, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                        }
                        if (index < 2) {
                            Box(Modifier.padding(start = 3.dp).width(2.dp).height(4.dp).background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)))
                        }
                    }
                }
            } else {
                SysPerfNoteText("No events yet")
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterHorizontally)) {
                ActionTile(label = "Diagnostics", icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_shield), accent = WarningAmber, modifier = Modifier.width(93.dp).height(56.dp).testTag("sysperf_diagnostics_button"), onClick = onOpenSelfTest)
                ActionTile(label = "Export Report", icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_document_text), accent = DataAccent, modifier = Modifier.width(93.dp).height(56.dp).testTag("sysperf_export_report_button"), onClick = {
                    val report = buildString {
                        appendLine("NetGate Diagnostics Report")
                        appendLine("Device: ${d?.manufacturer} ${d?.model}")
                        appendLine("Android: ${d?.androidVersion} (API ${d?.apiLevel})")
                        appendLine("Process RAM: ${d?.let { formatBytes(it.processMemoryBytes) } ?: "—"}")
                        appendLine("CPU time: ${d?.let { String.format(Locale.US, "%,d", it.processCpuTimeMs) } ?: 0} ms")
                        appendLine("Threads: ${d?.threadCount ?: 0}")
                        appendLine("Open FDs: ${d?.openFileDescriptorCount ?: 0}")
                        appendLine("Last 3 events:")
                        resolvedEvents.takeLast(3).forEach { appendLine("  ${it.message}") }
                    }
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, report)
                    }
                    context.startActivity(Intent.createChooser(intent, "Export Report"))
                })
                ActionTile(label = "Clear History", icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_trash), accent = BlockedRed, modifier = Modifier.width(93.dp).height(56.dp).testTag("sysperf_app_ram_history_clear_button"), onClick = { showClearDialog = true })
            }
        }
    }

    if (showClearDialog) {
        FrostedAlertDialog(
            onDismissRequest = { showClearDialog = false },
            accentColor = BlockedRed,
            icon = {
                LiquidGlassIconOrb(
                    icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_trash),
                    contentDescription = null,
                    accent = BlockedRed,
                    size = 46.dp,
                    iconSize = 22.dp
                )
            },
            title = {
                Text(
                    text = "Clear history?",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            text = {
                Text(
                    text = "This will clear persisted trend history.",
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                LiquidGlassPillButton(
                    text = "Clear",
                    accent = BlockedRed,
                    isPrimary = true,
                    onClick = { showClearDialog = false; onClearHistory() }
                )
            },
            dismissButton = {
                LiquidGlassPillButton(
                    text = "Cancel",
                    accent = MaterialTheme.colorScheme.onSurfaceVariant,
                    isPrimary = false,
                    onClick = { showClearDialog = false }
                )
            }
        )
    }

    if (showAllEvents) {
        ModalBottomSheet(
            onDismissRequest = { showAllEvents = false },
            sheetState = sheetState,
            containerColor = Color.Transparent,
            scrimColor = frostedSheetScrimColor(),
            tonalElevation = 0.dp,
            dragHandle = null
        ) {
            FrostedSheetContainer(accentColor = DataAccent) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 18.dp)
                        .padding(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FrostedSheetDragHandle(sheetState = sheetState)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        LiquidGlassIconOrb(
                            icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_clock),
                            contentDescription = null,
                            accent = DataAccent,
                            size = 42.dp,
                            iconSize = 20.dp
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "All Events",
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${resolvedEvents.size.coerceAtMost(100)} recent system events",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    val recentEvents = remember(resolvedEvents) {
                        resolvedEvents.takeLast(100).reversed()
                    }
                    val timeFormatter = remember { SimpleDateFormat("HH:mm", Locale.US) }
                    androidx.compose.foundation.lazy.LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 420.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(recentEvents.size) { index ->
                            val e = recentEvents[index]
                            LiquidGlassAccentCard(
                                accent = DataAccent,
                                shape = RoundedCornerShape(14.dp),
                                showLeftGlowBar = true,
                                enableBackdropBlur = false,
                                publishDiagnostics = false
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        text = timeFormatter.format(Date(e.timestampMs)),
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = DataAccent
                                    )
                                    Text(
                                        text = e.message,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.weight(1f)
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

@Composable
private fun ActionTile(label: String, icon: ImageVector, accent: Color, modifier: Modifier, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = accent.copy(alpha = 0.10f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.30f)),
        modifier = modifier.clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            IconsaxTwoToneIcon(icon, contentDescription = null,
                iconSize = 18.dp, primaryColor = accent, secondaryColor = accent.copy(alpha = 0.5f), modifier = Modifier.size(18.dp))
            Spacer(Modifier.height(4.dp))
            Text(label, style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp), maxLines = 1, overflow = TextOverflow.Clip, autoSize = androidx.compose.foundation.text.TextAutoSize.StepBased(minFontSize = 10.sp, maxFontSize = 11.sp, stepSize = 1.sp))
        }
    }
}

@Composable
private fun SectionHeader(icon: ImageVector, title: String, accent: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
        IconsaxTwoToneIcon(icon, contentDescription = null,
                iconSize = 14.dp, primaryColor = accent, secondaryColor = accent.copy(alpha = 0.5f), modifier = Modifier.size(14.dp))
        Spacer(Modifier.width(6.dp))
        Text(title, style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp), fontWeight = FontWeight.SemiBold, color = accent)
    }
}

@Composable
private fun HealthTile(label: String, value: String, icon: ImageVector, accent: Color, modifier: Modifier, valueSize: androidx.compose.ui.unit.TextUnit = 13.sp) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = accent.copy(alpha = 0.10f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.30f)),
        modifier = modifier.height(52.dp)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconsaxTwoToneIcon(icon, contentDescription = null,
                iconSize = 12.dp, primaryColor = accent, secondaryColor = accent.copy(alpha = 0.5f), modifier = Modifier.size(12.dp))
                Spacer(Modifier.width(4.dp))
                Text(label, style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            }
            Text(value, style = MaterialTheme.typography.titleSmall.copy(fontSize = valueSize), fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Clip, autoSize = androidx.compose.foundation.text.TextAutoSize.StepBased(minFontSize = 10.sp, maxFontSize = valueSize, stepSize = 1.sp))
        }
    }
}

private data class HealthPoint(val t: Long, val battery: Float?, val temp: Float?, val mem: Float)

private fun buildHealthXLabels(points: List<HealthPoint>): List<String> {
    if (points.isEmpty()) return listOf("00:00", "06:00", "12:00", "18:00", "now")
    val fmt = SimpleDateFormat("HH:mm", Locale.US)
    val first = points.first().t
    val last = points.last().t
    return listOf(
        fmt.format(Date(first)),
        fmt.format(Date(first + (last - first) / 4)),
        fmt.format(Date(first + (last - first) / 2)),
        fmt.format(Date(first + (last - first) * 3 / 4)),
        "now"
    )
}

internal fun buildHistoricalAnalyticsXLabels(samples: List<TrendSample>): List<String> {
    if (samples.isEmpty()) return emptyList()
    val fmt = SimpleDateFormat("HH:mm", Locale.US)
    val n = samples.size
    val indices = linkedSetOf(0, n / 4, n / 2, n * 3 / 4).filter { it in samples.indices }
    val labels = indices.map { i ->
        val ts = samples[i].timestampMs
        if (ts <= 0L) "" else fmt.format(Date(ts))
    }
    if (labels.none { it.isNotBlank() }) return emptyList()
    return labels + "now"
}

internal fun buildHistoricalXLabels(samples: List<TrendSample>): List<String> =
    buildHistoricalAnalyticsXLabels(samples)

internal fun buildHistoricalAnalytics24HXLabels(samples: List<TrendSample>): List<String> =
    buildHistoricalAnalyticsXLabels(samples)

internal fun build24HXLabels(samples: List<TrendSample>): List<String> =
    buildHistoricalAnalyticsXLabels(samples)

internal fun historicalAnalyticsXLabels(samples: List<TrendSample>): List<String> =
    buildHistoricalAnalyticsXLabels(samples)

internal fun historicalAnalytics24HXLabels(samples: List<TrendSample>): List<String> =
    buildHistoricalAnalyticsXLabels(samples)

@Composable
private fun ChartLegend(items: List<Pair<String, Color>>) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        items.forEach { (label, color) ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                Box(Modifier.size(8.dp).clip(CircleShape).background(color))
                Text(label, style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp), color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            }
        }
    }
}

internal fun netChartRange(series: List<ChartSeries>, axis: ChartAxis): Pair<Float, Float> {
    val relevant = series.filter { it.axis == axis }
    val fixedMin = relevant.mapNotNull { it.minFixed }.firstOrNull()
    val fixedMax = relevant.mapNotNull { it.maxFixed }.firstOrNull()
    val vals = relevant.flatMap { it.values }.filterNotNull()
    val rawMin = fixedMin ?: (vals.minOrNull() ?: 0f)
    val rawMax = fixedMax ?: (vals.maxOrNull() ?: 0f)
    val minV = fixedMin ?: if (vals.all { it == vals.firstOrNull() } && vals.isNotEmpty()) {
        vals.first() - 1f
    } else rawMin
    val maxV = fixedMax ?: if (vals.all { it == vals.firstOrNull() } && vals.isNotEmpty()) {
        vals.first() + 1f
    } else niceCeil((rawMax * 1.15f).coerceAtLeast(rawMin + 1f))
    val lo = if (fixedMin != null) (fixedMin) else minV.coerceAtMost(maxV - 0.001f)
    val hi = maxV.coerceAtLeast(lo + 0.001f)
    return lo to hi
}

internal fun netChartAxisRange(series: List<ChartSeries>, axis: ChartAxis): Pair<Float, Float> =
    netChartRange(series, axis)

internal fun chartAxisRange(series: List<ChartSeries>, axis: ChartAxis): Pair<Float, Float> =
    netChartRange(series, axis)

internal fun processRamChartRange(values: List<Float?>): Pair<Float, Float> {
    val max = values.filterNotNull().maxOrNull() ?: 0f
    val min = values.filterNotNull().minOrNull() ?: 0f
    val frac = if (max > 0f) (max - min) / max else 0f
    val minFixed = if (frac < 0.02f) max * 0.85f else 0f
    val maxFixed = (max * 1.15f).coerceAtLeast(1f)
    return minFixed to maxFixed
}

internal fun buildProcessRamChartRange(values: List<Float?>): Pair<Float, Float> =
    processRamChartRange(values)

internal fun buildRamChartRange(values: List<Float?>): Pair<Float, Float> =
    processRamChartRange(values)

internal fun processRamChartAxisRange(values: List<Float?>): Pair<Float, Float> {
    val (minFixed, maxFixed) = processRamChartRange(values)
    return netChartRange(
        listOf(ChartSeries("Process RAM", Color.Gray, values, ChartAxis.LEFT, minFixed = minFixed, maxFixed = maxFixed, unit = "MB")),
        ChartAxis.LEFT
    )
}

internal fun buildProcessRamChartAxisRange(values: List<Float?>): Pair<Float, Float> =
    processRamChartAxisRange(values)

@Composable
private fun NetChart(
    height: Dp,
    series: List<ChartSeries>,
    leftUnit: String? = null,
    rightUnit: String? = null,
    xLabels: List<String>,
    bubble: Boolean = false,
    modifier: Modifier = Modifier
) {
    val textMeasurer = rememberTextMeasurer()
    val colorScheme = MaterialTheme.colorScheme
    var scrub by remember { mutableStateOf<Int?>(null) }
    val hasData = series.any { it.values.any { v -> v != null } }
    val n = (series.maxOfOrNull { it.values.size } ?: 0).coerceAtLeast(2)

    if (!hasData) {
        Box(Modifier.fillMaxWidth().height(height), contentAlignment = Alignment.Center) {
            Text("Collecting data…", style = MaterialTheme.typography.bodySmall, color = colorScheme.onSurfaceVariant)
        }
        return
    }

    // axis ranges
    fun rangeFor(axis: ChartAxis): Pair<Float, Float> = netChartRange(series, axis)
    val leftRange = rangeFor(ChartAxis.LEFT)
    val rightRange = rangeFor(ChartAxis.RIGHT)

    fun mapY(v: Float, axis: ChartAxis): Float {
        val (lo, hi) = if (axis == ChartAxis.RIGHT) rightRange else leftRange
        val span = (hi - lo).coerceAtLeast(1e-3f)
        return ((v - lo) / span).coerceIn(0f, 1f)
    }

    val firstDataIndex = (0 until n).firstOrNull { i -> series.any { s -> s.values.getOrElse(i) { null } != null } } ?: 0
    val lastDataIndex = (n - 1 downTo 0).firstOrNull { i -> series.any { s -> s.values.getOrElse(i) { null } != null } } ?: (n - 1)
    val dataSpan = (lastDataIndex - firstDataIndex).coerceAtLeast(1)

    Column(Modifier.fillMaxWidth()) {
        if (leftUnit != null || rightUnit != null) {
            Row(Modifier.fillMaxWidth().height(14.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                if (leftUnit != null) Text(leftUnit, style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.Medium)
                if (rightUnit != null && series.any { it.axis == ChartAxis.RIGHT }) Text(rightUnit, style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp), color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.Medium)
            }
        }
        if (scrub != null) {
            val idx = scrub!!
            val parts = series.map { s ->
                val v = s.values.getOrElse(idx) { null }
                "${s.label}: ${v?.let { formatChartValue(it) } ?: "—"}"
            }
            Text(parts.joinToString("   "), style = MaterialTheme.typography.labelSmall, color = colorScheme.onSurface)
        }
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(height)
                .pointerInput(n) {
                    detectDragGestures(
                        onDragStart = { scrub = indexFromX(it.x, n, size.width) },
                        onDrag = { change, _ -> scrub = indexFromX(change.position.x, n, size.width) },
                        onDragEnd = { scrub = null },
                        onDragCancel = { scrub = null }
                    )
                }
        ) {
            val w = size.width
            val h = size.height
            val leftPad = 28.dp.toPx()
            val rightPad = 36.dp.toPx()
            val topPad = 16.dp.toPx()
            val bottomPad = 16.dp.toPx()
            val plotW = (w - leftPad - rightPad).coerceAtLeast(1f)
            val plotH = (h - topPad - bottomPad).coerceAtLeast(1f)
            fun x(i: Int): Float {
                if (n <= 1) return leftPad
                val rel = ((i - firstDataIndex).coerceIn(0, dataSpan)).toFloat() / dataSpan.toFloat()
                return leftPad + rel * plotW
            }
            fun y(v: Float, axis: ChartAxis) = topPad + plotH * (1f - mapY(v, axis))

            // grid
            for (k in 0..2) {
                val gy = topPad + plotH * (k / 2f)
                drawLine(color = colorScheme.outlineVariant.copy(alpha = 0.08f), start = Offset(leftPad, gy), end = Offset(w - rightPad, gy), strokeWidth = 1.dp.toPx())
            }
            // left axis labels
            val (lLo, lHi) = leftRange
            listOf(lLo, (lLo + lHi) / 2f, lHi).forEach { v ->
                val ty = y(v, ChartAxis.LEFT)
                val txt = formatChartValue(v)
                val res = textMeasurer.measure(txt, style = TextStyle(fontSize = 10.sp, color = colorScheme.onSurfaceVariant))
                drawText(res, topLeft = Offset(2.dp.toPx(), ty - res.size.height / 2f))
            }

            // right axis labels
            val hasRight = series.any { it.axis == ChartAxis.RIGHT }
            if (hasRight) {
                val (rLo, rHi) = rightRange
                listOf(rLo, (rLo + rHi) / 2f, rHi).forEach { v ->
                    val ty = y(v, ChartAxis.RIGHT)
                    val txt = formatChartValue(v)
                    val res = textMeasurer.measure(txt, style = TextStyle(fontSize = 10.sp, color = colorScheme.onSurfaceVariant))
                    drawText(res, topLeft = Offset(w - rightPad + 4.dp.toPx(), ty - res.size.height / 2f))
                }

            }
            // x labels (spaced evenly across plotW with collision guard)
            val labelCount = xLabels.size.coerceAtLeast(2)
            var prevRight = Float.NEGATIVE_INFINITY
            xLabels.forEachIndexed { li, lab ->
                val frac = li.toFloat() / (labelCount - 1).toFloat()
                val tx = leftPad + frac * plotW
                val res = textMeasurer.measure(lab, style = TextStyle(fontSize = 10.sp, color = colorScheme.onSurfaceVariant))
                val drawX = (tx - res.size.width / 2f)
                    .coerceIn(leftPad, (w - rightPad - res.size.width).coerceAtLeast(leftPad))
                if (drawX >= prevRight + 4.dp.toPx()) {
                    drawText(res, topLeft = Offset(drawX, h - bottomPad + 2.dp.toPx()))
                    prevRight = drawX + res.size.width
                }
            }

            // series
            series.forEach { s ->
                val pts = s.values.mapIndexedNotNull { i, v -> v?.let { i to it } }
                if (pts.size < 2) return@forEach
                val xy = pts.map { (i, v) -> Offset(x(i), y(v, s.axis)) }
                val path = monotoneCubicPath(xy)
                if (s.filled) {
                    val fill = Path().apply {
                        addPath(path)
                        lineTo(xy.last().x, topPad + plotH)
                        lineTo(xy.first().x, topPad + plotH)
                        close()
                    }
                    val lineTopY = xy.minOf { it.y }
                    drawPath(fill, brush = Brush.verticalGradient(colors = listOf(s.color.copy(alpha = 0.18f), s.color.copy(alpha = 0f)), startY = lineTopY, endY = topPad + plotH))
                }
                drawPath(path, color = s.color, style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                val last = xy.last()
                drawCircle(color = s.color.copy(alpha = 0.25f), radius = 7.dp.toPx(), center = last)
                drawCircle(color = s.color, radius = 3.6.dp.toPx(), center = last)
                drawCircle(color = Color.White.copy(alpha = 0.9f), radius = 1.4.dp.toPx(), center = last)
                if (bubble) {
                    val v = pts.last().second
                    val bubbleUnit = s.unit ?: (if (s.axis == ChartAxis.RIGHT) (rightUnit ?: "") else (leftUnit ?: ""))
                    val bubbleText = formatChartValue(v) + " " + bubbleUnit.trim()
                    val res = textMeasurer.measure(bubbleText, style = TextStyle(fontSize = 10.sp, color = s.color, fontWeight = FontWeight.Bold))
                    // Keep the tooltip clear of the left axis labels: when the peak sits on the
                    // left side, place the tooltip to the right of the point instead of
                    // centering it over the axis labels.
                    val desiredBx = last.x - res.size.width / 2f
                    val bx = if (desiredBx < leftPad + 4.dp.toPx()) {
                        (last.x + 4.dp.toPx()).coerceIn(leftPad, w - rightPad - res.size.width)
                    } else {
                        desiredBx.coerceAtMost(w - rightPad - res.size.width)
                    }
                    val by = (last.y - res.size.height - 6.dp.toPx()).coerceIn(topPad, topPad + plotH - res.size.height)
                    drawRoundRect(color = colorScheme.surface.copy(alpha = 0.9f), topLeft = Offset(bx - 4.dp.toPx(), by - 2.dp.toPx()), size = Size(res.size.width + 8.dp.toPx(), res.size.height + 4.dp.toPx()), cornerRadius = androidx.compose.ui.geometry.CornerRadius(4.dp.toPx(), 4.dp.toPx()))
                    drawText(res, topLeft = Offset(bx, by))
                }
            }

            // scrub vertical line
            scrub?.let { idx ->
                val sx = x(idx.coerceIn(0, n - 1))
                drawLine(color = colorScheme.onSurface.copy(alpha = 0.3f), start = Offset(sx, topPad), end = Offset(sx, topPad + plotH), strokeWidth = 1.dp.toPx())
            }
        }
    }
}

private fun indexFromX(x: Float, n: Int, width: Int): Int {
    val leftPad = 28.dp.value * 3f // approximate
    val plotW = width - (leftPad + 36.dp.value * 3f)
    val rel = ((x - leftPad) / plotW).coerceIn(0f, 1f)
    return (rel * (n - 1)).toInt().coerceIn(0, n - 1)
}

private fun monotoneCubicPath(points: List<Offset>): Path {
    val path = Path()
    if (points.size < 2) return path
    if (points.size < 4) {
        path.moveTo(points.first().x, points.first().y)
        points.drop(1).forEach { path.lineTo(it.x, it.y) }
        return path
    }
    val xs = points.map { it.x }
    val ys = points.map { it.y }
    val n = points.size
    val dx = (0 until n - 1).map { xs[it + 1] - xs[it] }
    val dy = (0 until n - 1).map { ys[it + 1] - ys[it] }
    val m = (0 until n - 1).map { if (dx[it] != 0f) dy[it] / dx[it] else 0f }
    val tangents = FloatArray(n)
    for (i in 1 until n - 1) {
        tangents[i] = if (m[i - 1] == 0f || m[i] == 0f || (m[i - 1] > 0) != (m[i] > 0)) 0f else (m[i - 1] + m[i]) / 2f
    }
    tangents[0] = m[0]
    tangents[n - 1] = m[n - 2]
    for (i in 0 until n - 1) {
        if (m[i] == 0f) {
            tangents[i] = 0f
            tangents[i + 1] = 0f
        } else {
            val a = tangents[i] / m[i]
            val b = tangents[i + 1] / m[i]
            val s = a * a + b * b
            if (s > 9f) {
                val t = 3f / sqrt(s)
                tangents[i] = t * a * m[i]
                tangents[i + 1] = t * b * m[i]
            }
        }
    }
    path.moveTo(xs[0], ys[0])
    for (i in 0 until n - 1) {
        val h = dx[i]
        val cp1x = xs[i] + h / 3f
        val cp1y = ys[i] + tangents[i] * h / 3f
        val cp2x = xs[i + 1] - h / 3f
        val cp2y = ys[i + 1] - tangents[i + 1] * h / 3f
        path.cubicTo(cp1x, cp1y, cp2x, cp2y, xs[i + 1], ys[i + 1])
    }
    return path
}

private fun niceCeil(value: Float): Float {
    if (value <= 0f) return 1f
    val exp = floor(log10(value.toDouble())).toFloat()
    val frac = value / 10f.pow(exp)
    val nice = when {
        frac <= 1f -> 1f
        frac <= 2f -> 2f
        frac <= 2.5f -> 2.5f
        frac <= 5f -> 5f
        else -> 10f
    }
    return nice * 10f.pow(exp)
}

private fun formatChartValue(v: Float): String {
    val av = kotlin.math.abs(v)
    return when {
        av >= 1000f -> {
            val k = v / 1000f
            if (k == k.toInt().toFloat()) String.format(Locale.US, "%dK", k.toInt()) else String.format(Locale.US, "%.1fK", k)
        }
        v == v.toInt().toFloat() -> String.format(Locale.US, "%d", v.toInt())
        else -> String.format(Locale.US, "%.1f", v)
    }
}

internal data class RuntimeStatusEntry(
    val number: Int,
    val id: com.aistudio.netgate.service.LiveServiceId,
    val label: String,
    val status: String,
    val accent: Color,
    val actionLabel: String? = null
)

@Composable
internal fun buildRuntimeStatusEntries(uiState: com.aistudio.netgate.ui.FirewallUiState, compact: Boolean = false): List<RuntimeStatusEntry> {
    val vpnRunning = uiState.vpnRuntimeState.isServiceRunning
    val fwEnabled = uiState.preferences.isFirewallEnabled
    val monRunning = uiState.liveTelemetry.isMonitorServiceRunning
    val hsRunning = uiState.hotspotProxyState.isProxyRunning
    val dohEnabled = uiState.preferences.useDohUpstream
    val dpiMode = uiState.preferences.dpiBypassMode.name
    val dpiActive = dpiMode != "OFF"
    val connSupported = uiState.liveTelemetry.isTrafficStatsSupported

    return listOf(
        RuntimeStatusEntry(1, com.aistudio.netgate.service.LiveServiceId.VPN_SERVICE, if (compact) "VPN" else "VPN service", if (vpnRunning) "Running" else "Stopped", if (vpnRunning) EmeraldPrimary else BlockedRed, if (vpnRunning) "Manage" else "Connect"),
        RuntimeStatusEntry(2, com.aistudio.netgate.service.LiveServiceId.FIREWALL, "Firewall", if (fwEnabled) "Enabled" else "Disabled", if (fwEnabled) EmeraldPrimary else MaterialTheme.colorScheme.outline, if (fwEnabled) "Pause" else "Enable"),
        RuntimeStatusEntry(3, com.aistudio.netgate.service.LiveServiceId.NETWORK_MONITOR, if (compact) "Network" else "Network monitoring", if (monRunning) "Running" else "Stopped", if (monRunning) EmeraldPrimary else BlockedRed),
        RuntimeStatusEntry(4, com.aistudio.netgate.service.LiveServiceId.HOTSPOT, if (compact) "Hotspot" else "Hotspot proxy", if (hsRunning) "Running" else "Stopped", if (hsRunning) EmeraldPrimary else BlockedRed),
        RuntimeStatusEntry(5, com.aistudio.netgate.service.LiveServiceId.DNS, if (compact) "DNS" else "DNS protection", if (compact) { if (dohEnabled) "DoH on" else "DoH off" } else if (dohEnabled) "DoH enabled" else "Standard", if (dohEnabled) EmeraldPrimary else WarningAmber, "Configure"),
        RuntimeStatusEntry(6, com.aistudio.netgate.service.LiveServiceId.DPI, if (compact) "DPI" else "DPI engine", if (compact) { if (dpiActive) "On" else "Off" } else dpiMode, if (dpiActive) WifiAccent else MaterialTheme.colorScheme.outline, "Configure"),
        RuntimeStatusEntry(7, com.aistudio.netgate.service.LiveServiceId.NETWORK_MONITOR, if (compact) "Conn" else "Connection monitoring", if (connSupported) "Supported" else "Unsupported", if (connSupported) EmeraldPrimary else BlockedRed),
        RuntimeStatusEntry(8, com.aistudio.netgate.service.LiveServiceId.AUTOMATION, if (compact) "Tracked" else "Active monitoring tasks", if (compact) "${uiState.allManagedApps.size} apps" else "${uiState.allManagedApps.size} apps tracked", WifiAccent)
    )
}
