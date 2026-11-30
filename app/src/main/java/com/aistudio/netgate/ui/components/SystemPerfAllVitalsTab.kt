package com.aistudio.netgate.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.DeveloperBoard
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aistudio.netgate.system.BatteryMetrics
import com.aistudio.netgate.system.DeviceInfo
import com.aistudio.netgate.system.SystemHistorySample
import com.aistudio.netgate.system.SystemPerformanceState
import com.aistudio.netgate.system.ThermalMetrics
import com.aistudio.netgate.ui.FirewallUiState
import com.aistudio.netgate.ui.SystemPerfTab
import com.aistudio.netgate.ui.theme.BlockedRed
import com.aistudio.netgate.ui.theme.EmeraldPrimary
import com.aistudio.netgate.ui.theme.WarningAmber
import com.aistudio.netgate.ui.theme.WifiAccent
import java.util.Locale

@Composable
internal fun AllVitalsTabContent(
    perfState: SystemPerformanceState,
    uiState: FirewallUiState,
    onSelectTab: (SystemPerfTab) -> Unit,
    onOpenSelfTest: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val d = perfState.deviceInfo
    val b = perfState.battery
    val t = perfState.thermal

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .testTag("sysperf_all_vitals_content")
    ) {
        val isUltraNarrow = maxWidth < 340.dp
        val isWideMatrix = maxWidth >= 600.dp

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // 1. Compact Device Overview Banner (matches 2-line sleek summary header)
            CompactDeviceOverviewBanner(
                deviceInfo = d,
                onClick = { onSelectTab(SystemPerfTab.APP_AND_RAM) }
            )

            // 2. 2x2 Bento Vitals Grid
            if (isUltraNarrow) {
                BentoBatteryCard(
                    battery = b,
                    modifier = Modifier.fillMaxWidth()
                )
                BentoMemoryCard(
                    deviceInfo = d,
                    onClick = { onSelectTab(SystemPerfTab.APP_AND_RAM) },
                    modifier = Modifier.fillMaxWidth()
                )
                BentoCpuCard(
                    deviceInfo = d,
                    history = perfState.history,
                    onClick = { onSelectTab(SystemPerfTab.APP_AND_RAM) },
                    modifier = Modifier.fillMaxWidth()
                )
                BentoThermalCard(
                    thermal = t,
                    onClick = { onSelectTab(SystemPerfTab.THERMALS) },
                    modifier = Modifier.fillMaxWidth()
                )
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Min),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    BentoBatteryCard(
                        battery = b,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    )
                    BentoMemoryCard(
                        deviceInfo = d,
                        onClick = { onSelectTab(SystemPerfTab.APP_AND_RAM) },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Min),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    BentoCpuCard(
                        deviceInfo = d,
                        history = perfState.history,
                        onClick = { onSelectTab(SystemPerfTab.APP_AND_RAM) },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    )
                    BentoThermalCard(
                        thermal = t,
                        onClick = { onSelectTab(SystemPerfTab.THERMALS) },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    )
                }
            }

            // 3. Compact NetGate Runtime Status Matrix
            CompactRuntimeStatusMatrixSection(
                uiState = uiState,
                columns = if (isWideMatrix) 4 else 2,
                onOpenServices = { onSelectTab(SystemPerfTab.SERVICES) }
            )

            // 4. Compact Battery Monitor Sensor Details + Required Notes
            CompactBatteryDetailsCard(battery = b)

            // 5. Primary Action Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                DiagnosticsSelfTestActionButton(
                    onClick = onOpenSelfTest,
                    modifier = Modifier.weight(1f),
                    testTag = "sysperf_all_vitals_self_test_button"
                )
                BatteryUsageSettingsButton(
                    context = context,
                    modifier = Modifier.weight(1f),
                    testTag = "sysperf_all_vitals_battery_usage_button"
                )
            }
        }
    }
}

@Composable
private fun CompactDeviceOverviewBanner(
    deviceInfo: DeviceInfo?,
    onClick: () -> Unit
) {
    FrostedSurface(
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("sysperf_device_overview_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            if (deviceInfo == null) {
                Text(
                    text = "Gathering hardware & OS telemetry…",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            } else {
                Text(
                    text = "Manufacturer ${deviceInfo.manufacturer} • Model ${deviceInfo.model} • Android ${deviceInfo.androidVersion} (API ${deviceInfo.apiLevel})",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Kernel ${deviceInfo.kernelVersion ?: "Unavailable"} • App v${deviceInfo.appVersion} (${deviceInfo.appVersionCode}) • Device Uptime ${formatDuration(deviceInfo.uptimeMs)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun BentoMiniHeader(
    title: String,
    icon: ImageVector,
    accent: Color
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = accent,
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun BentoBatteryCard(
    battery: BatteryMetrics,
    modifier: Modifier = Modifier
) {
    val pct = (battery.levelPercent ?: 0).coerceIn(0, 100)
    val accent = when {
        battery.isCharging == true -> EmeraldPrimary
        battery.levelPercent == null -> MaterialTheme.colorScheme.outline
        pct <= 20 -> BlockedRed
        pct <= 40 -> WarningAmber
        else -> EmeraldPrimary
    }
    val tempStr = battery.temperatureCelsius?.let { String.format(Locale.US, "%.1f°C", it) } ?: "—°C"
    val voltStr = battery.voltageMv?.let { "$it mV" } ?: "— mV"
    val healthStr = battery.health ?: "Unavailable"
    val techStr = battery.technology ?: "Unavailable"
    val currStr = battery.currentMa?.let { "$it mA" } ?: "— mA"
    val powerStr = if (battery.currentMa != null && battery.voltageMv != null) {
        String.format(Locale.US, "%.0f mW (est.)", (battery.currentMa * battery.voltageMv) / 1000f)
    } else {
        "— mW"
    }

    FrostedSurface(
        shape = RoundedCornerShape(20.dp),
        borderAccent = accent.copy(alpha = 0.42f),
        modifier = modifier.testTag("sysperf_bento_battery_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(accent.copy(alpha = 0.06f))
                .padding(12.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            BentoMiniHeader(
                title = "Battery & Power",
                icon = Icons.Rounded.BatteryChargingFull,
                accent = accent
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                CompactBatteryArc(
                    levelPercent = battery.levelPercent,
                    ringColor = accent
                )
                Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Text(
                        text = "Status",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = battery.chargingStatus,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    battery.chargingSource?.takeIf { it.isNotBlank() }?.let { src ->
                        Text(
                            text = src,
                            style = MaterialTheme.typography.labelSmall,
                            color = accent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "$tempStr • $voltStr • Health $healthStr\n$techStr • $currStr • $powerStr",
                style = MaterialTheme.typography.labelSmall.copy(lineHeight = 14.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun CompactBatteryArc(
    levelPercent: Int?,
    ringColor: Color
) {
    val pct = (levelPercent ?: 0).coerceIn(0, 100)
    val trackColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.40f)
    Box(
        modifier = Modifier.size(64.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val stroke = 6.5.dp.toPx()
            val arcSize = Size(size.width - stroke, size.height - stroke)
            val topLeft = Offset(stroke / 2f, stroke / 2f)
            drawArc(
                color = trackColor,
                startAngle = 135f,
                sweepAngle = 270f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
            if (levelPercent != null) {
                drawArc(
                    brush = Brush.sweepGradient(listOf(ringColor, ringColor.copy(alpha = 0.72f), ringColor)),
                    startAngle = 135f,
                    sweepAngle = (pct / 100f) * 270f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = stroke, cap = StrokeCap.Round)
                )
            }
        }
        Text(
            text = levelPercent?.let { "$it%" } ?: "—",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun BentoMemoryCard(
    deviceInfo: DeviceInfo?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = EmeraldPrimary
    val trackColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)

    FrostedSurface(
        shape = RoundedCornerShape(20.dp),
        borderAccent = accent.copy(alpha = 0.30f),
        modifier = modifier
            .clickable(onClick = onClick)
            .testTag("sysperf_bento_memory_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(accent.copy(alpha = 0.05f))
                .padding(12.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            BentoMiniHeader(
                title = "NetGate App Memory",
                icon = Icons.Rounded.Memory,
                accent = accent
            )
            Spacer(modifier = Modifier.height(6.dp))
            if (deviceInfo == null) {
                Text(
                    text = "Loading…",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                val usedSys = (deviceInfo.totalRamBytes - deviceInfo.availableRamBytes).coerceAtLeast(0L)
                val sysUsedFrac = if (deviceInfo.totalRamBytes > 0L) {
                    (usedSys.toFloat() / deviceInfo.totalRamBytes.toFloat()).coerceIn(0.08f, 1f)
                } else {
                    0.2f
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = formatBytes(deviceInfo.processMemoryBytes),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = accent,
                        maxLines = 1
                    )
                    Canvas(
                        modifier = Modifier
                            .weight(1f)
                            .height(14.dp)
                    ) {
                        drawRoundRect(
                            color = trackColor,
                            size = size,
                            cornerRadius = CornerRadius(6f, 6f)
                        )
                        drawRoundRect(
                            color = accent,
                            size = Size(size.width * sysUsedFrac, size.height),
                            cornerRadius = CornerRadius(6f, 6f)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "(${formatBytes(deviceInfo.totalRamBytes)} Total / ${formatBytes(deviceInfo.availableRamBytes)} Available)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Sub-stats:",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "Java heap used ${formatBytes(deviceInfo.javaHeapUsedBytes)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Native heap used ${formatBytes(deviceInfo.nativeHeapUsedBytes)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun BentoCpuCard(
    deviceInfo: DeviceInfo?,
    history: List<SystemHistorySample>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = WarningAmber

    FrostedSurface(
        shape = RoundedCornerShape(20.dp),
        borderAccent = accent.copy(alpha = 0.34f),
        modifier = modifier
            .clickable(onClick = onClick)
            .testTag("sysperf_bento_cpu_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(accent.copy(alpha = 0.05f))
                .padding(12.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            BentoMiniHeader(
                title = "CPU & Performance",
                icon = Icons.Rounded.DeveloperBoard,
                accent = accent
            )
            Spacer(modifier = Modifier.height(8.dp))
            CpuMiniSparkline(
                history = history,
                lineColor = EmeraldPrimary,
                axisColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
            )
            Spacer(modifier = Modifier.height(8.dp))
            if (deviceInfo == null) {
                Text(
                    text = "Loading…",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "App Uptime",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                        Text(
                            text = formatDuration(deviceInfo.appUptimeMs),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "Process CPU time",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${deviceInfo.processCpuTimeMs} ms",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1
                        )
                    }
                }
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = "${deviceInfo.threadCount} threads • ${deviceInfo.openFileDescriptorCount} FDs",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun CpuMiniSparkline(
    history: List<SystemHistorySample>,
    lineColor: Color,
    axisColor: Color
) {
    val samples = history.takeLast(24)
    val deltas = if (samples.size >= 2) {
        samples.zipWithNext { a, b -> (b.cpuTimeMs - a.cpuTimeMs).coerceAtLeast(0L).toFloat() }
    } else {
        emptyList()
    }
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(36.dp)
    ) {
        val w = size.width
        val h = size.height
        val baseY = h - 3.dp.toPx()
        drawLine(
            color = axisColor,
            start = Offset(0f, baseY),
            end = Offset(w, baseY),
            strokeWidth = 1.dp.toPx()
        )
        if (deltas.size >= 2) {
            val maxVal = (deltas.maxOrNull() ?: 1f).coerceAtLeast(10f)
            val stepX = w / (deltas.size - 1).coerceAtLeast(1)
            val strokePath = Path()
            val fillPath = Path()
            deltas.forEachIndexed { idx, v ->
                val x = idx * stepX
                val y = baseY - ((v / maxVal).coerceIn(0f, 1f)) * (h - 8.dp.toPx())
                if (idx == 0) {
                    strokePath.moveTo(x, y)
                    fillPath.moveTo(x, baseY)
                    fillPath.lineTo(x, y)
                } else {
                    strokePath.lineTo(x, y)
                    fillPath.lineTo(x, y)
                }
            }
            fillPath.lineTo(w, baseY)
            fillPath.close()
            drawPath(
                path = fillPath,
                brush = Brush.verticalGradient(
                    colors = listOf(lineColor.copy(alpha = 0.25f), Color.Transparent)
                )
            )
            drawPath(
                path = strokePath,
                color = lineColor,
                style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
        } else {
            drawLine(
                color = lineColor.copy(alpha = 0.65f),
                start = Offset(0f, baseY - 2.dp.toPx()),
                end = Offset(w, baseY - 2.dp.toPx()),
                strokeWidth = 1.8.dp.toPx(),
                cap = StrokeCap.Round
            )
        }
    }
}

@Composable
private fun BentoThermalCard(
    thermal: ThermalMetrics,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val thermalAccent = when (thermal.status) {
        0 -> EmeraldPrimary
        1, 2 -> WarningAmber
        in 3..6 -> BlockedRed
        else -> MaterialTheme.colorScheme.outline
    }
    val barColor = if (thermal.status <= 0) EmeraldPrimary else thermalAccent
    val trackColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
    val headroomFrac = (thermal.headroom ?: 0f).coerceIn(0.08f, 1f)
    val headroomStr = thermal.headroom?.let { String.format(Locale.US, "%.2f", it) } ?: "Unavailable"
    val cpuStr = thermal.cpuTemperatureCelsius?.let { String.format(Locale.US, "%.1f°C", it) } ?: "—"
    val gpuStr = thermal.gpuTemperatureCelsius?.let { String.format(Locale.US, "%.1f°C", it) } ?: "—"
    val skinStr = thermal.skinTemperatureCelsius?.let { String.format(Locale.US, "%.1f°C", it) } ?: "—"

    FrostedSurface(
        shape = RoundedCornerShape(20.dp),
        borderAccent = thermalAccent.copy(alpha = 0.38f),
        modifier = modifier
            .clickable(onClick = onClick)
            .testTag("sysperf_bento_thermals_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(WarningAmber.copy(alpha = 0.05f))
                .padding(12.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            BentoMiniHeader(
                title = "Device Thermal Monitor",
                icon = Icons.Rounded.Thermostat,
                accent = WarningAmber
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Thermal headroom: $headroomStr (Status: ${thermal.statusLabel})",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(8.dp))
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(14.dp)
            ) {
                val radius = size.height / 2f
                drawRoundRect(
                    color = trackColor,
                    size = size,
                    cornerRadius = CornerRadius(radius, radius)
                )
                drawRoundRect(
                    color = barColor,
                    size = Size(size.width * headroomFrac, size.height),
                    cornerRadius = CornerRadius(radius, radius)
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "CPU $cpuStr • GPU $gpuStr • Skin $skinStr",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun CompactRuntimeStatusMatrixSection(
    uiState: FirewallUiState,
    columns: Int,
    onOpenServices: () -> Unit
) {
    val rows = buildRuntimeStatusEntries(uiState)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpenServices)
            .testTag("sysperf_bento_services_card"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = buildAnnotatedString {
                withStyle(
                    SpanStyle(
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                ) {
                    append("NetGate Runtime Status ")
                }
                withStyle(
                    SpanStyle(
                        fontWeight = FontWeight.Normal,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                ) {
                    append("(In-Depth Background Services Matrix)")
                }
            },
            style = MaterialTheme.typography.titleSmall,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )

        rows.chunked(columns.coerceIn(1, 4)).forEach { rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                rowItems.forEach { entry ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.62f),
                        border = BorderStroke(
                            0.75.dp,
                            entry.accent.copy(alpha = 0.34f)
                        ),
                        modifier = Modifier.weight(1f)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(entry.accent)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${entry.label}:",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = entry.status,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
                repeat((columns - rowItems.size).coerceAtLeast(0)) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun CompactBatteryDetailsCard(battery: BatteryMetrics) {
    val powerStr = if (battery.currentMa != null && battery.voltageMv != null) {
        String.format(Locale.US, "%.0f mW (estimate)", (battery.currentMa * battery.voltageMv) / 1000f)
    } else {
        "Unavailable"
    }
    val metricPairs = listOf(
        ("Battery" to (battery.levelPercent?.let { "$it%" } ?: "Unavailable")) to
            ("Temperature" to (battery.temperatureCelsius?.let { String.format(Locale.US, "%.1f °C", it) } ?: "Unavailable")),
        ("Voltage" to (battery.voltageMv?.let { "$it mV" } ?: "Unavailable")) to
            ("Status" to battery.chargingStatus),
        ("Charging source" to (battery.chargingSource ?: "Unavailable")) to
            ("Health" to (battery.health ?: "Unavailable")),
        ("Technology" to (battery.technology ?: "Unavailable")) to
            ("Current" to (battery.currentMa?.let { "$it mA" } ?: "Unavailable")),
        ("Current (avg)" to (battery.currentAvgMa?.let { "$it mA" } ?: "Unavailable")) to
            ("Est. power draw" to powerStr)
    )

    FrostedSurface(
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("sysperf_battery_monitor_details_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SysPerfCardHeader(
                title = "Battery Monitor",
                subtitle = "System-level power & sensor telemetry",
                icon = Icons.Rounded.BatteryChargingFull,
                accent = EmeraldPrimary
            )

            metricPairs.forEachIndexed { idx, (left, right) ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CompactMetricCell(
                        label = left.first,
                        value = left.second,
                        modifier = Modifier.weight(1f)
                    )
                    CompactMetricCell(
                        label = right.first,
                        value = right.second,
                        modifier = Modifier.weight(1f)
                    )
                }
                if (idx < metricPairs.lastIndex) {
                    HorizontalDivider(
                        thickness = 0.5.dp,
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.40f)
                    )
                }
            }

            SysPerfNoteText("Per-app battery mAh attribution is controlled by Android; only system-level current/voltage estimates are available.")
            SysPerfNoteText("Battery temperature is the battery sensor reading only, not CPU/GPU/SoC temperature.")
        }
    }
}

@Composable
private fun CompactMetricCell(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.padding(vertical = 2.dp),
        verticalArrangement = Arrangement.spacedBy(1.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
