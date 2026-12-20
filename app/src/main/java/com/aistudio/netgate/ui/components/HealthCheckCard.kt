package com.aistudio.netgate.ui.components
import io.eyram.iconsax.R as IconsaxR
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.graphics.vector.ImageVector

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aistudio.netgate.data.model.VisualPerformancePriority
import com.aistudio.netgate.health.HealthAction
import com.aistudio.netgate.health.HealthCheckItem
import com.aistudio.netgate.health.HealthReport
import com.aistudio.netgate.health.HealthSeverity
import com.aistudio.netgate.system.CpuDiagnosticEngine
import com.aistudio.netgate.system.NetGateResourceSnapshot
import com.aistudio.netgate.system.ResourceWarning
import com.aistudio.netgate.system.ResourceWarningPolicy
import com.aistudio.netgate.system.ResourceWarningSeverity
import com.aistudio.netgate.system.SystemHistorySample
import com.aistudio.netgate.system.totalCpuCapacityPercent
import com.aistudio.netgate.ui.theme.BlockedRed
import com.aistudio.netgate.ui.theme.EmeraldPrimary
import com.aistudio.netgate.ui.theme.LocalAnimationPolicy
import com.aistudio.netgate.ui.theme.LocalEffectivePerformancePriority
import com.aistudio.netgate.ui.theme.LocalReducedMotion
import com.aistudio.netgate.ui.theme.rememberLifecycleMotionProgress
import com.aistudio.netgate.ui.theme.rememberMotionActive
import com.aistudio.netgate.ui.theme.WarningAmber
import com.aistudio.netgate.ui.theme.WifiAccent
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.sin

/**
 * Combined Card 1 on the Services tab: NetGate Health verdict, segmented health breakdown,
 * live CPU & memory wave chart, complete Resource Warnings panel with threshold meters, and all
 * visible NetGate Health check rows with inline actions.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun HealthCheckCard(
    report: HealthReport?,
    onRecheck: () -> Unit,
    onAction: (HealthAction) -> Unit,
    modifier: Modifier = Modifier,
    resourceSnapshot: NetGateResourceSnapshot = NetGateResourceSnapshot(),
    warnings: List<ResourceWarning> = emptyList(),
    recoveries: Int = 0,
    history: List<SystemHistorySample> = emptyList(),
    diagnosticReport: CpuDiagnosticEngine.CpuDiagnosticReport = CpuDiagnosticEngine.generateReport()
) {
    val overall = report?.overall ?: HealthSeverity.NOT_CHECKED
    val baseAccent = severityColor(overall)
    val cardAccent = when {
        warnings.any { it.severity == ResourceWarningSeverity.CRITICAL } -> BlockedRed
        overall == HealthSeverity.CRITICAL -> BlockedRed
        warnings.isNotEmpty() || overall == HealthSeverity.WARNING -> WarningAmber
        else -> baseAccent
    }
    val ordered = remember(report) {
        report?.items?.sortedBy { severityRank(it.severity) }.orEmpty()
    }
    val reducedMotion = LocalReducedMotion.current
    val effectivePriority = LocalEffectivePerformancePriority.current
    val motionActive by rememberMotionActive(
        !reducedMotion && effectivePriority != VisualPerformancePriority.BATTERY_EFFICIENCY
    )
    val animatePulse = motionActive && !reducedMotion &&
        effectivePriority != VisualPerformancePriority.BATTERY_EFFICIENCY

    val infinite = rememberInfiniteTransition(label = "healthPulseTransition")
    val pulseFraction by if (animatePulse) {
        infinite.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1500),
                repeatMode = RepeatMode.Reverse
            ),
            label = "healthPulse"
        )
    } else {
        remember { androidx.compose.runtime.mutableFloatStateOf(0.5f) }
    }
    val healthPolicy = LocalAnimationPolicy.current
    val healthCheckAvailable = report != null &&
        overall != HealthSeverity.NOT_CHECKED &&
        overall != HealthSeverity.NOT_SUPPORTED
    val healthScanProgress = rememberLifecycleMotionProgress(
        active = healthPolicy.infiniteAnimationsEnabled && healthCheckAvailable,
        durationMillis = when (overall) {
            HealthSeverity.CRITICAL -> 1400
            HealthSeverity.WARNING -> 1800
            else -> 2600
        },
        initialPhase = 0f,
        label = "health_diagnostic_scan"
    ).value
    val healthScanAngle = if (healthPolicy.infiniteAnimationsEnabled && healthCheckAvailable) {
        healthScanProgress * 360f - 90f
    } else {
        -90f
    }

    FrostedSurface(
        shape = RoundedCornerShape(22.dp),
        borderAccent = cardAccent.copy(alpha = 0.55f),
        modifier = modifier
            .fillMaxWidth()
            .testTag("sysperf_health_card")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Top Header: Icon + Title + Action Summary + Verdict Pill
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f).padding(end = 8.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = baseAccent.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, baseAccent.copy(alpha = 0.42f)),
                        modifier = Modifier.size(34.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.size(18.dp)
                            ) {
                                IconsaxTwoToneIcon(
                                    imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_heart),
                                    contentDescription = null,
                iconSize = 24.dp,
                                    primaryColor = baseAccent, secondaryColor = baseAccent.copy(alpha = 0.5f),
                                    modifier = Modifier.fillMaxSize()
                                )
                                Canvas(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clipToBounds()
                                ) {
                                    val stroke = 1.6.dp.toPx()
                                    val inset = stroke / 2f + 0.4.dp.toPx()
                                    drawArc(
                                        color = baseAccent.copy(alpha = if (healthCheckAvailable) 0.95f else 0.28f),
                                        startAngle = healthScanAngle,
                                        sweepAngle = when (overall) {
                                            HealthSeverity.CRITICAL -> 80f
                                            HealthSeverity.WARNING -> 100f
                                            else -> 120f
                                        },
                                        useCenter = false,
                                        topLeft = Offset(inset, inset),
                                        size = Size(size.width - inset * 2f, size.height - inset * 2f),
                                        style = Stroke(width = stroke, cap = StrokeCap.Round)
                                    )
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "NetGate Health",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = when {
                                report == null -> "Evaluating runtime checks…"
                                else -> "${report.actionRequiredCount} action(s) needed • ${ordered.size} checks"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                SysPerfStatusPill(label = overall.label, accent = baseAccent)
            }

            // Segmented Health Breakdown Bar & Wrapping Legend
            if (report != null) {
                val healthy = report.count(HealthSeverity.HEALTHY)
                val warningCount = report.count(HealthSeverity.WARNING)
                val critical = report.count(HealthSeverity.CRITICAL)
                val unchecked = report.count(HealthSeverity.NOT_CHECKED)
                val unsupported = report.count(HealthSeverity.NOT_SUPPORTED)
                val totalChecks = report.items.size.coerceAtLeast(1).toFloat()
                val neutralColor = MaterialTheme.colorScheme.outline

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    PerfStackedBar(
                        barHeight = 11.dp,
                        segments = listOf(
                            PerfSegment("Healthy", healthy / totalChecks, EmeraldPrimary),
                            PerfSegment("Warning", warningCount / totalChecks, WarningAmber),
                            PerfSegment("Critical", critical / totalChecks, BlockedRed),
                            PerfSegment("Not checked", unchecked / totalChecks, WifiAccent),
                            PerfSegment("Not supported", unsupported / totalChecks, neutralColor.copy(alpha = 0.7f))
                        )
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(0.dp)
                    ) {
                        ChartLegendItem("$healthy healthy", EmeraldPrimary)
                        ChartLegendItem("$warningCount warning", WarningAmber)
                        ChartLegendItem("$critical critical", BlockedRed)
                        ChartLegendItem("$unchecked not checked", WifiAccent)
                        ChartLegendItem("$unsupported not supported", neutralColor)
                    }
                }
            }

            // Live CPU & Memory Telemetry Dual-Line Wave Chart (real measured samples only)
            LiveResourceWavePanel(
                snapshot = resourceSnapshot,
                history = history
            )

            // Complete Resource Warnings Sub-Panel (always shows measured meters + full warning details)
            IntegratedResourceWarningsPanel(
                snapshot = resourceSnapshot,
                warnings = warnings,
                recoveries = recoveries,
                diagnosticReport = diagnosticReport
            )

            // Health Check Items Section Header + Re-check Button
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(
                        text = if (report == null) "All Health Checks" else "All Health Checks (${ordered.size})",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (report != null) {
                        Text(
                            text = "Checked ${formatCheckedAt(report.checkedAtMs)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                TextButton(
                    onClick = onRecheck,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("sysperf_health_recheck")
                ) {
                    Icon(
                        imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_refresh),
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Re-check", style = MaterialTheme.typography.labelMedium)
                }
            }

            // All Health Check Options & Statuses (every check always visible)
            if (report == null) {
                Text(
                    text = "Collecting runtime state, permissions and database access…",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    ordered.forEach { item ->
                        HealthRow(
                            item = item,
                            pulseAlpha = if (animatePulse) 0.55f + (pulseFraction * 0.45f) else 1f,
                            onAction = onAction
                        )
                    }
                }
            }

            SysPerfNoteText(
                "Healthy means a runtime signal was observed (tunnel active, engine counters " +
                    "moving, proxy listening or database read). A preference being on is never counted."
            )
        }
    }
}

@Composable
private fun LiveResourceWavePanel(
    snapshot: NetGateResourceSnapshot,
    history: List<SystemHistorySample>
) {
    val recent = remember(history) { history.takeLast(24) }
    val chartData = remember(recent) {
        if (recent.size < 2) {
            emptyList<Float?>() to emptyList<Float?>()
        } else {
                            val cpus = ArrayList<Float?>(recent.size - 1)
                val mems = ArrayList<Float?>(recent.size - 1)
                for (i in 1 until recent.size) {
                    val curr = recent[i]
                    // Use the same last-valid-pair selection as CpuEstimate when the
                    // immediately preceding sample is unusable.
                    val prev = run {
                        if (recent[i - 1].cpuTimeMs > 0L) recent[i - 1]
                        else recent.subList(0, i).lastOrNull { it.cpuTimeMs > 0L }
                    }
                    val cores = Runtime.getRuntime().availableProcessors().coerceAtLeast(1)
                    val cpu = if (prev != null && curr.cpuTimeMs > 0L) {
                        val dt = curr.timestampMs - prev.timestampMs
                        val dCpu = curr.cpuTimeMs - prev.cpuTimeMs
                        if (dt > 0L && dCpu >= 0L) {
                            totalCpuCapacityPercent(dCpu, dt, cores)
                        } else {
                            null
                        }
                    } else {
                        null
                    }
                val memMb = if (curr.processMemoryBytes > 0L) {
                    curr.processMemoryBytes.toFloat() / (1024f * 1024f)
                } else {
                    null
                }
                cpus += cpu
                mems += memMb
            }
            cpus to mems
        }
    }
    val cpuSeries = chartData.first
    val memSeries = chartData.second
    val hasChartPoints = cpuSeries.count { it != null } >= 2 || memSeries.count { it != null } >= 2

    val cpuNow = snapshot.cpuEstimatePercent?.let { "${it.toInt()}%" } ?: "—"
    val memNow = if (snapshot.processMemoryBytes > 0L) formatBytes(snapshot.processMemoryBytes) else "—"

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.45f),
        border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.50f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Live CPU & Memory",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ChartLegendItem(label = "CPU $cpuNow", color = WarningAmber)
                    ChartLegendItem(label = "Mem $memNow", color = WifiAccent)
                }
            }

            if (hasChartPoints) {
                val cpuMax = (cpuSeries.filterNotNull().maxOrNull() ?: 35f).coerceAtLeast(35f) * 1.15f
                val memKnown = memSeries.filterNotNull()
                val memMin = memKnown.minOrNull()?.let { (it * 0.85f).coerceAtLeast(0f) }
                val memMax = memKnown.maxOrNull()?.let { (it * 1.15f).coerceAtLeast((memMin ?: 0f) + 32f) }
                PerfAreaChart(
                    height = 84.dp,
                    showLegend = false,
                    series = listOf(
                        PerfSeries(
                            label = "CPU %",
                            color = WarningAmber,
                            values = cpuSeries,
                            min = 0f,
                            max = cpuMax,
                            filled = true
                        ),
                        PerfSeries(
                            label = "Memory MB",
                            color = WifiAccent,
                            values = memSeries,
                            min = memMin,
                            max = memMax,
                            filled = true
                        )
                    )
                )
            } else {
                Text(
                    text = "Collecting live CPU & memory samples… Current: Mem $memNow, CPU $cpuNow.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun IntegratedResourceWarningsPanel(
    snapshot: NetGateResourceSnapshot,
    warnings: List<ResourceWarning>,
    recoveries: Int,
    diagnosticReport: CpuDiagnosticEngine.CpuDiagnosticReport = CpuDiagnosticEngine.generateReport()
) {
    val accent = when {
        warnings.any { it.severity == ResourceWarningSeverity.CRITICAL } -> BlockedRed
        warnings.isNotEmpty() -> WarningAmber
        else -> EmeraldPrimary
    }
    val criticalCount = warnings.count { it.severity == ResourceWarningSeverity.CRITICAL }
    val warningCount = warnings.count { it.severity == ResourceWarningSeverity.WARNING }
    val pressureFraction = listOfNotNull(
        snapshot.processMemoryBytes.takeIf { it > 0L }?.let {
            (it.toFloat() / ResourceWarningPolicy.MEMORY_CRITICAL_BYTES.toFloat()).coerceIn(0f, 1f)
        },
        snapshot.cpuEstimatePercent?.let {
            (it / ResourceWarningPolicy.CPU_CRITICAL_PERCENT).coerceIn(0f, 1f)
        },
        snapshot.openFileDescriptorCount.takeIf { it > 0 }?.let {
            (it.toFloat() / ResourceWarningPolicy.FD_CRITICAL_COUNT.toFloat()).coerceIn(0f, 1f)
        }
    ).maxOrNull()
    val resourcePolicy = LocalAnimationPolicy.current
    val resourceMotionActive = resourcePolicy.infiniteAnimationsEnabled && pressureFraction != null
    val resourceProgress = rememberLifecycleMotionProgress(
        active = resourceMotionActive,
        durationMillis = 2200,
        initialPhase = 0f,
        label = "resource_pressure_indicator"
    ).value
    var showDiagnostics by remember { mutableStateOf(false) }
    val diagnosticSession by CpuDiagnosticEngine.diagnosticSession.collectAsStateWithLifecycle()
    DisposableEffect(Unit) {
        onDispose { CpuDiagnosticEngine.cancelDiagnosticSession() }
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = accent.copy(alpha = 0.08f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.30f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("sysperf_resource_warnings_card")
    ) {
        Column(
            modifier = Modifier.padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f).padding(end = 8.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.size(18.dp)
                    ) {
                        IconsaxTwoToneIcon(
                            imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_speedometer),
                            contentDescription = null,
                iconSize = 24.dp,
                            primaryColor = accent, secondaryColor = accent.copy(alpha = 0.5f),
                            modifier = Modifier.fillMaxSize()
                        )
                        Canvas(
                            modifier = Modifier
                                .fillMaxSize()
                                .clipToBounds()
                        ) {
                            val railX = size.width * 0.10f
                            val topY = size.height * 0.16f
                            val bottomY = size.height * 0.88f
                            drawLine(
                                color = accent.copy(alpha = 0.28f),
                                start = Offset(railX, topY),
                                end = Offset(railX, bottomY),
                                strokeWidth = 1.dp.toPx(),
                                cap = StrokeCap.Round
                            )
                            val pressure = pressureFraction
                            if (pressure == null) {
                                drawCircle(
                                    color = accent.copy(alpha = 0.28f),
                                    radius = 1.4.dp.toPx(),
                                    center = Offset(railX, bottomY)
                                )
                            } else {
                                val baseY = bottomY - (bottomY - topY) * pressure
                                val amplitude = (bottomY - topY) * 0.16f
                                val y = if (resourceMotionActive) {
                                    (baseY + amplitude * sin(resourceProgress * 2f * PI.toFloat()))
                                        .coerceIn(topY, bottomY)
                                } else {
                                    baseY
                                }
                                drawCircle(
                                    color = accent.copy(alpha = 0.95f),
                                    radius = 1.8.dp.toPx(),
                                    center = Offset(railX, y)
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "Resource warnings",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (warnings.isEmpty()) {
                                "No unusual memory, CPU, descriptor or restart behaviour"
                            } else {
                                "$criticalCount critical, $warningCount warning"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                SysPerfStatusPill(
                    label = when {
                        criticalCount > 0 -> "Critical"
                        warningCount > 0 -> "Warning"
                        else -> "Nominal"
                    },
                    accent = accent
                )
            }

            // Live measured resource thresholds (never fabricated when unavailable)
            val memBytes = snapshot.processMemoryBytes
            val memValue = if (memBytes > 0L) formatBytes(memBytes) else "—"
            val memFraction = if (memBytes > 0L) {
                (memBytes.toFloat() / ResourceWarningPolicy.MEMORY_CRITICAL_BYTES.toFloat()).coerceIn(0.03f, 1f)
            } else {
                null
            }
            val memAccent = when {
                memBytes >= ResourceWarningPolicy.MEMORY_CRITICAL_BYTES -> BlockedRed
                memBytes >= ResourceWarningPolicy.MEMORY_WARNING_BYTES -> WarningAmber
                else -> EmeraldPrimary
            }

            val cpuPct = snapshot.cpuEstimatePercent
            val cpuValue = cpuPct?.let { "${it.toInt()}%" } ?: "—"
            val cpuFraction = cpuPct?.let {
                (it / ResourceWarningPolicy.CPU_CRITICAL_PERCENT).coerceIn(0.03f, 1f)
            }
            val cpuAccent = when {
                cpuPct == null -> MaterialTheme.colorScheme.outline
                cpuPct >= ResourceWarningPolicy.CPU_CRITICAL_PERCENT -> BlockedRed
                cpuPct >= ResourceWarningPolicy.CPU_WARNING_PERCENT -> WarningAmber
                else -> EmeraldPrimary
            }

            val fdCount = snapshot.openFileDescriptorCount
            val fdValue = if (fdCount > 0) "$fdCount" else "—"
            val fdFraction = if (fdCount > 0) {
                (fdCount.toFloat() / ResourceWarningPolicy.FD_CRITICAL_COUNT.toFloat()).coerceIn(0.03f, 1f)
            } else {
                null
            }
            val fdAccent = when {
                fdCount >= ResourceWarningPolicy.FD_CRITICAL_COUNT -> BlockedRed
                fdCount >= ResourceWarningPolicy.FD_WARNING_COUNT -> WarningAmber
                else -> EmeraldPrimary
            }

            val recFraction = if (recoveries > 0) {
                (recoveries.toFloat() / ResourceWarningPolicy.RECOVERY_CRITICAL_COUNT.toFloat()).coerceIn(0.06f, 1f)
            } else {
                0f
            }
            val recAccent = when {
                recoveries >= ResourceWarningPolicy.RECOVERY_CRITICAL_COUNT -> BlockedRed
                recoveries >= ResourceWarningPolicy.RECOVERY_WARNING_COUNT -> WarningAmber
                else -> EmeraldPrimary
            }

            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                if (maxWidth >= 280.dp) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            PerfMeterBar(
                                label = "Memory (400/700M)",
                                valueText = memValue,
                                fraction = memFraction,
                                accent = memAccent,
                                barHeight = 6.dp,
                                valueFontSize = 12.sp,
                                modifier = Modifier.weight(1f)
                            )
                            PerfMeterBar(
                                label = "CPU (35/70%)",
                                valueText = cpuValue,
                                fraction = cpuFraction,
                                accent = cpuAccent,
                                barHeight = 6.dp,
                                valueFontSize = 12.sp,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            PerfMeterBar(
                                label = "Open FDs (700/950)",
                                valueText = fdValue,
                                fraction = fdFraction,
                                accent = fdAccent,
                                barHeight = 6.dp,
                                valueFontSize = 12.sp,
                                modifier = Modifier.weight(1f)
                            )
                            PerfMeterBar(
                                label = "Recoveries (3/6)",
                                valueText = "$recoveries",
                                fraction = recFraction,
                                accent = recAccent,
                                barHeight = 6.dp,
                                valueFontSize = 12.sp,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        PerfMeterBar("Memory (400/700M)", memValue, memFraction, memAccent, barHeight = 6.dp)
                        PerfMeterBar("CPU (35/70%)", cpuValue, cpuFraction, cpuAccent, barHeight = 6.dp)
                        PerfMeterBar("Open FDs (700/950)", fdValue, fdFraction, fdAccent, barHeight = 6.dp)
                        PerfMeterBar("Recoveries (3/6)", "$recoveries", recFraction, recAccent, barHeight = 6.dp)
                    }
                }
            }

            if (warnings.isNotEmpty()) {
                HorizontalDivider(
                    thickness = 0.5.dp,
                    color = accent.copy(alpha = 0.25f)
                )
                warnings.forEach { warning ->
                    val color = if (warning.severity == ResourceWarningSeverity.CRITICAL) BlockedRed else WarningAmber
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = color.copy(alpha = 0.12f),
                        border = BorderStroke(0.75.dp, color.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(0.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f).padding(end = 8.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(color)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = warning.title,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                Text(
                                    text = if (warning.severity == ResourceWarningSeverity.CRITICAL) "Critical" else "Warning",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = color
                                )
                            }
                            Text(
                                text = warning.detail,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                Text(
                    text = "Thresholds are NetGate's own; a missing measurement never raises a warning.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            HorizontalDivider(
                thickness = 0.5.dp,
                color = accent.copy(alpha = 0.20f)
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "CPU diagnostics",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                IconButton(
                    onClick = { showDiagnostics = !showDiagnostics },
                    modifier = Modifier.testTag("sysperf_cpu_diagnostic_toggle")
                ) {
                    IconsaxTwoToneIcon(
                        imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_info_circle),
                        contentDescription = "CPU diagnostic details",
                iconSize = 24.dp,
                        primaryColor = accent, secondaryColor = accent.copy(alpha = 0.5f)
                    )
                }
            }
            if (showDiagnostics) {
                val processCpu = diagnosticReport.processCpuPercent
                val oneCoreCpu = processCpu?.times(diagnosticReport.coreCount.toFloat())
                val sustainedSeconds = diagnosticReport.sustainedCpuDurationMs / 1000L
                Text(
                    text = "Measured process CPU: ${processCpu?.let { "${it.toInt()}% of total capacity" } ?: "—"}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "One-core equivalent: ${oneCoreCpu?.let { "${it.toInt()}%" } ?: "—"}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "Sustained CPU: ${if (sustainedSeconds > 0) "${sustainedSeconds}s at/above ${CpuDiagnosticEngine.SUSTAINED_CPU_THRESHOLD_PERCENT.toInt()}%" else "No sustained high-CPU run"}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (processCpu == null) {
                    Text(
                        text = "CPU data unavailable: waiting for the first valid sample or insufficient samples.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = "Diagnostic status: measured process CPU only; component rows are activity counts and elapsed time, not CPU consumption.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                diagnosticReport.components
                    .filter { component ->
                        component.component in setOf(
                            CpuDiagnosticEngine.Component.TUN_PACKET_PROCESSING.name,
                            CpuDiagnosticEngine.Component.TUN_PACKETS.name,
                            CpuDiagnosticEngine.Component.PACKET_PROCESSING.name,
                            CpuDiagnosticEngine.Component.CONNECTION_OWNER_UID.name,
                            CpuDiagnosticEngine.Component.GET_CONNECTION_OWNER_UID.name,
                            CpuDiagnosticEngine.Component.ADBLOCK_RECORD_EVENT.name,
                            CpuDiagnosticEngine.Component.ADBLOCK_ANALYTICS.name,
                            CpuDiagnosticEngine.Component.CONNECTION_MONITOR_GEOIP.name,
                            CpuDiagnosticEngine.Component.GEO_IP_RESOLUTION.name,
                            CpuDiagnosticEngine.Component.SECURITY_AUDIT_RISK.name,
                            CpuDiagnosticEngine.Component.SECURITY_RISK_ASSESSMENT.name,
                            CpuDiagnosticEngine.Component.WIFI_AUTOMATION_SAMPLING.name,
                            CpuDiagnosticEngine.Component.WIFI_AUTOMATION.name,
                            CpuDiagnosticEngine.Component.OWNER_CACHE_HIT.name,
                            CpuDiagnosticEngine.Component.OWNER_CACHE_MISS.name,
                            CpuDiagnosticEngine.Component.NEGATIVE_OWNER_LOOKUP.name,
                            CpuDiagnosticEngine.Component.NEGATIVE_OWNER_RESULT.name
                        )
                    }
                    .forEach { component ->
                        val label = when (component.component) {
                            CpuDiagnosticEngine.Component.TUN_PACKET_PROCESSING.name,
                            CpuDiagnosticEngine.Component.TUN_PACKETS.name,
                            CpuDiagnosticEngine.Component.PACKET_PROCESSING.name -> "TUN processing"
                            CpuDiagnosticEngine.Component.CONNECTION_OWNER_UID.name,
                            CpuDiagnosticEngine.Component.GET_CONNECTION_OWNER_UID.name,
                            CpuDiagnosticEngine.Component.OWNER_CACHE_HIT.name,
                            CpuDiagnosticEngine.Component.OWNER_CACHE_MISS.name,
                            CpuDiagnosticEngine.Component.NEGATIVE_OWNER_LOOKUP.name,
                            CpuDiagnosticEngine.Component.NEGATIVE_OWNER_RESULT.name -> "Owner lookups"
                            CpuDiagnosticEngine.Component.ADBLOCK_RECORD_EVENT.name,
                            CpuDiagnosticEngine.Component.ADBLOCK_ANALYTICS.name -> "AdBlock analytics"
                            CpuDiagnosticEngine.Component.CONNECTION_MONITOR_GEOIP.name,
                            CpuDiagnosticEngine.Component.GEO_IP_RESOLUTION.name -> "GeoIP"
                            CpuDiagnosticEngine.Component.SECURITY_AUDIT_RISK.name,
                            CpuDiagnosticEngine.Component.SECURITY_RISK_ASSESSMENT.name -> "Security-risk assessment"
                            CpuDiagnosticEngine.Component.WIFI_AUTOMATION_SAMPLING.name,
                            CpuDiagnosticEngine.Component.WIFI_AUTOMATION.name -> "Wi-Fi automation"
                            else -> component.component
                        }
                        Text(
                            text = "$label: ${component.count} invocations, ${component.totalElapsedNanos / 1_000_000} ms elapsed (${component.classification})",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    OutlinedButton(
                        onClick = {
                            if (diagnosticSession.isRunning) {
                                CpuDiagnosticEngine.cancelDiagnosticSession()
                            } else {
                                CpuDiagnosticEngine.startDiagnosticSession()
                            }
                        },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                        modifier = Modifier.testTag("sysperf_cpu_diagnostic_run")
                    ) {
                        Text(
                            text = if (diagnosticSession.isRunning) "Cancel diagnostic" else "Run Diagnostic",
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                    Text(
                        text = if (diagnosticSession.isRunning) {
                            "Running diagnostic… ${(diagnosticSession.progress * 100).toInt()}%"
                        } else if (diagnosticSession.completedAtMs != null) {
                            "Diagnostic complete"
                        } else {
                            diagnosticSession.status
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (diagnosticSession.isRunning) {
                    LinearProgressIndicator(
                        progress = { diagnosticSession.progress },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                diagnosticSession.averageCpuPercent?.let { avg ->
                    Text(
                        text = "Average CPU: ${avg.toInt()}% of total capacity",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                diagnosticSession.peakCpuPercent?.let { peak ->
                    Text(
                        text = "Peak CPU: ${peak.toInt()}% of total capacity",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                diagnosticSession.oneCoreEquivalentPercent?.let { oneCore ->
                    Text(
                        text = "One-core equivalent: ${oneCore.toInt()}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (diagnosticSession.completedAtMs != null) {
                    Text(
                        text = "Sustained CPU: ${if (diagnosticSession.sustained) "${diagnosticSession.sustainedDurationMs / 1000}s at/above ${CpuDiagnosticEngine.SUSTAINED_CPU_THRESHOLD_PERCENT.toInt()}%" else "No sustained high-CPU run"}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = "Privacy-safe diagnostics only: no domains, IPs, SSIDs, package names or user targets are included.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun HealthRow(
    item: HealthCheckItem,
    pulseAlpha: Float,
    onAction: (HealthAction) -> Unit
) {
    val itemAccent = severityColor(item.severity)
    val isAttention = item.severity == HealthSeverity.CRITICAL || item.severity == HealthSeverity.WARNING
    val containerColor = if (isAttention) {
        itemAccent.copy(alpha = 0.08f)
    } else {
        MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.34f)
    }
    val borderColor = if (isAttention) {
        itemAccent.copy(alpha = 0.32f)
    } else {
        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.38f)
    }
    val dotAlpha = if (item.severity == HealthSeverity.CRITICAL || item.severity == HealthSeverity.WARNING || item.severity == HealthSeverity.HEALTHY) {
        pulseAlpha
    } else {
        1f
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = containerColor,
        border = BorderStroke(0.75.dp, borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("sysperf_health_item_${item.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 11.dp, vertical = 9.dp),
            verticalAlignment = Alignment.Top
        ) {
            Box(
                modifier = Modifier
                    .padding(top = 5.dp)
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(itemAccent.copy(alpha = dotAlpha))
            )
            Spacer(modifier = Modifier.width(9.dp))
            Column(modifier = Modifier.weight(1f)) {
                val displayTitle = if (item.id == "vpn-guard") {
                    item.title.replace("VPN Guard", "VPN")
                } else {
                    item.title
                }
                val displayExplanation = if (item.id == "vpn-guard") {
                    item.explanation.replace("VPN Guard", "VPN")
                } else {
                    item.explanation
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = displayTitle,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f).padding(end = 8.dp)
                    )
                    Text(
                        text = item.severity.label,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = itemAccent
                    )
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = displayExplanation,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                item.action?.let { action ->
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedButton(
                        onClick = { onAction(action) },
                        shape = CircleShape,
                        border = BorderStroke(1.dp, itemAccent.copy(alpha = 0.45f)),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                        modifier = Modifier
                            .defaultMinSize(minHeight = 36.dp)
                            .minimumInteractiveComponentSize()
                            .testTag("sysperf_health_action_${item.id}")
                    ) {
                        Text(
                            text = action.label,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = itemAccent
                        )
                    }
                }
            }
        }
    }
}

private fun severityRank(severity: HealthSeverity): Int = when (severity) {
    HealthSeverity.CRITICAL -> 0
    HealthSeverity.WARNING -> 1
    HealthSeverity.NOT_SUPPORTED -> 2
    HealthSeverity.NOT_CHECKED -> 3
    HealthSeverity.HEALTHY -> 4
}

internal fun severityColor(severity: HealthSeverity): Color = when (severity) {
    HealthSeverity.HEALTHY -> EmeraldPrimary
    HealthSeverity.WARNING -> WarningAmber
    HealthSeverity.CRITICAL -> BlockedRed
    HealthSeverity.NOT_CHECKED -> WifiAccent
    HealthSeverity.NOT_SUPPORTED -> WifiAccent
}

private fun formatCheckedAt(timestampMs: Long): String =
    runCatching {
        SimpleDateFormat("HH:mm:ss", Locale.US).format(Date(timestampMs))
    }.getOrDefault("just now")
