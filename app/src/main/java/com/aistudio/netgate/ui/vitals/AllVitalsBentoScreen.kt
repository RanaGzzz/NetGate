package com.aistudio.netgate.ui.vitals

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.rounded.MiscellaneousServices
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aistudio.netgate.ui.components.PerfMetricTile
import com.aistudio.netgate.ui.components.PerfRingGauge
import com.aistudio.netgate.ui.components.SysPerfCardHeader
import com.aistudio.netgate.ui.components.SysPerfNoteText
import com.aistudio.netgate.ui.components.SysPerfStatusPill
import com.aistudio.netgate.ui.haptics.LocalNetGateHaptics
import com.aistudio.netgate.ui.haptics.NetGateHapticCue
import com.aistudio.netgate.ui.theme.BlockedRed
import com.aistudio.netgate.ui.theme.DataAccent
import com.aistudio.netgate.ui.theme.EmeraldPrimary
import com.aistudio.netgate.ui.theme.WarningAmber
import com.aistudio.netgate.ui.theme.WifiAccent
import com.aistudio.netgate.ui.components.FrostedSurface

data class RuntimeServiceItem(
    val title: String,
    val statusText: String,
    val active: Boolean,
    val accentColor: Color
)

data class BatteryTelemetryUi(
    val percentage: Int? = null,
    val tempCelsius: Float? = null,
    val statusLabel: String = "Unavailable",
    val voltageText: String = "—",
    val currentText: String = "—",
    val powerDrawText: String = "—",
    val avgCurrentText: String = "—",
    val health: String = "—",
    val technology: String = "—",
    val attributionNote: String = "Per-app battery mAh attribution is controlled by Android; only system-level current/voltage estimates are available.",
    val sensorNote: String = "Battery temperature is the battery sensor reading only, not CPU/GPU/SoC temperature."
)

data class MemoryTelemetryUi(
    val appFootprintText: String = "—",
    val javaMb: Float = 0f,
    val nativeMb: Float = 0f,
    val otherMb: Float = 0f,
    val systemRamPercent: Int? = null,
    val systemRamSummary: String = "System RAM: Unavailable"
)

data class ThermalTelemetryUi(
    val statusText: String = "Unavailable",
    val headroomValue: String = "Unavailable",
    val headroomProgress: Float = 0f,
    val cpuTempText: String = "—",
    val cpuProgress: Float = 0f,
    val gpuTempText: String = "—",
    val gpuProgress: Float = 0f,
    val skinTempText: String = "—",
    val skinProgress: Float = 0f
)

data class CpuRuntimeTelemetryUi(
    val latestStepMs: Int = 0,
    val samplesMs: List<Float> = emptyList(),
    val minMs: Int = 0,
    val avgMs: Int = 0,
    val maxMs: Int = 0,
    val processCpuTime: String = "—",
    val appUptime: String = "—",
    val appThreads: String = "—",
    val openFds: String = "—"
)

data class AllVitalsBentoUiState(
    val deviceName: String = "Android",
    val androidVersion: String = "—",
    val appVersion: String = "—",
    val deviceUptime: String = "—",
    val kernelVersion: String = "—",
    val kernelFull: String? = null,
    val batteryPct: Int? = null,
    val ramPct: Int? = null,
    val lightValue: String = "—",
    val healthyCountText: String = "0/0",
    val services: List<RuntimeServiceItem> = emptyList(),
    val battery: BatteryTelemetryUi = BatteryTelemetryUi(),
    val memory: MemoryTelemetryUi = MemoryTelemetryUi(),
    val thermals: ThermalTelemetryUi = ThermalTelemetryUi(),
    val cpuRuntime: CpuRuntimeTelemetryUi = CpuRuntimeTelemetryUi()
)

@Composable
fun AllVitalsBentoGrid(
    state: AllVitalsBentoUiState,
    onDiagnosticsClick: () -> Unit,
    onBatteryUsageClick: () -> Unit,
    onKernelClick: () -> Unit = {},
    onDeviceClick: () -> Unit = {},
    onServicesClick: () -> Unit = {},
    onMemoryClick: () -> Unit = {},
    onThermalsClick: () -> Unit = {},
    onCpuClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val haptics = LocalNetGateHaptics.current
    var showBatteryInfoDialog by remember { mutableStateOf(false) }
    var kernelExpanded by remember { mutableStateOf(false) }

    if (showBatteryInfoDialog) {
        AlertDialog(
            onDismissRequest = { showBatteryInfoDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = {
                Text(
                    text = "Battery Telemetry Notes",
                    color = MaterialTheme.colorScheme.onSurface,
                    style = MaterialTheme.typography.titleMedium
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = state.battery.attributionNote,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall
                    )
                    androidx.compose.material3.HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                    )
                    Text(
                        text = state.battery.sensorNote,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showBatteryInfoDialog = false }) {
                    Text("Got it", color = EmeraldPrimary)
                }
            }
        )
    }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Max),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            FrostedSurface(
                shape = RoundedCornerShape(24.dp),
                borderAccent = EmeraldPrimary.copy(alpha = 0.50f),
                modifier = Modifier
                    .weight(0.55f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(24.dp))
                    .clickable {
                        haptics.perform(NetGateHapticCue.CARD_TOUCH)
                        onDeviceClick()
                    }
                    .testTag("sysperf_device_overview_card")
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            shape = CircleShape,
                            color = EmeraldPrimary.copy(alpha = 0.18f),
                            border = BorderStroke(1.dp, EmeraldPrimary.copy(alpha = 0.45f)),
                            modifier = Modifier.size(40.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = state.deviceName.take(1).uppercase(),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = EmeraldPrimary
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = state.deviceName,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = EmeraldPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Device & Build Spec \u2022 live health",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        PerfMetricTile(
                            label = "Android",
                            value = state.androidVersion,
                            accent = EmeraldPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        PerfMetricTile(
                            label = "App version",
                            value = state.appVersion,
                            accent = EmeraldPrimary,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        PerfMetricTile(
                            label = "Device uptime",
                            value = state.deviceUptime,
                            accent = WifiAccent,
                            modifier = Modifier.weight(1f)
                        )
                        PerfMetricTile(
                            label = "Kernel (tap)",
                            value = state.kernelVersion,
                            accent = DataAccent,
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(16.dp))
                                .clickable {
                                    haptics.perform(NetGateHapticCue.CARD_TOUCH)
                                    kernelExpanded = !kernelExpanded
                                    onKernelClick()
                                }
                        )
                    }
                    if (kernelExpanded && state.kernelFull != null) {
                        SysPerfNoteText(state.kernelFull)
                    }
                }
            }

            FrostedSurface(
                shape = RoundedCornerShape(24.dp),
                borderAccent = EmeraldPrimary.copy(alpha = 0.50f),
                modifier = Modifier
                    .weight(0.45f)
                    .fillMaxHeight()
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RingGaugeWithLabel(
                            fraction = state.batteryPct?.let { it / 100f },
                            centerText = state.batteryPct?.let { "$it%" } ?: "\u2014",
                            label = "Battery",
                            color = EmeraldPrimary
                        )
                        RingGaugeWithLabel(
                            fraction = state.ramPct?.let { it / 100f },
                            centerText = state.ramPct?.let { "$it%" } ?: "\u2014",
                            label = "System RAM",
                            color = WarningAmber
                        )
                        RingGaugeWithLabel(
                            fraction = state.lightValue.toFloatOrNull()?.coerceIn(0f, 1f),
                            centerText = state.lightValue,
                            label = "Light",
                            color = WarningAmber
                        )
                    }
                }
            }
        }

        val healthy = state.services.count { it.active }
        val headline = when {
            state.services.isNotEmpty() && healthy == state.services.size -> EmeraldPrimary
            state.services.isNotEmpty() && healthy >= state.services.size - 2 -> WarningAmber
            else -> BlockedRed
        }

        FrostedSurface(
            shape = RoundedCornerShape(24.dp),
            borderAccent = headline.copy(alpha = 0.50f),
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .clickable {
                    haptics.perform(NetGateHapticCue.CARD_TOUCH)
                    onServicesClick()
                }
                .testTag("sysperf_bento_services_card")
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SysPerfCardHeader(
                    title = "NetGate Runtime Status",
                    subtitle = "$healthy of ${state.services.size} services healthy",
                    icon = Icons.Rounded.MiscellaneousServices,
                    accent = headline,
                    trailing = {
                        SysPerfStatusPill(
                            label = "$healthy/${state.services.size}",
                            accent = headline
                        )
                    }
                )
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                ) {
                    val gap = 4.dp.toPx()
                    val count = state.services.size.coerceAtLeast(1)
                    val segW = (size.width - gap * (count - 1)) / count
                    state.services.forEachIndexed { i, item ->
                        drawRoundRect(
                            color = item.accentColor,
                            topLeft = Offset(i * (segW + gap), 0f),
                            size = Size(segW, size.height),
                            cornerRadius = CornerRadius(size.height / 2f, size.height / 2f)
                        )
                    }
                }
                state.services.chunked(2).forEach { pair ->
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        pair.forEach { item ->
                            RuntimeStatusTile(
                                title = item.title,
                                value = item.statusText,
                                accent = item.accentColor,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }

        Box(modifier = Modifier.testTag("sysperf_battery_monitor_details_card")) {
            Row(
                modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Max),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FrostedSurface(
                    shape = RoundedCornerShape(24.dp),
                    borderAccent = EmeraldPrimary.copy(alpha = 0.50f),
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(24.dp))
                        .testTag("sysperf_bento_battery_card")
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            SysPerfCardHeader(
                                title = "Battery Monitor",
                                subtitle = "System-level power & sensor telemetry",
                                icon = Icons.Rounded.BatteryChargingFull,
                                accent = EmeraldPrimary
                            )
                            Surface(
                                onClick = { showBatteryInfoDialog = true },
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                Text(
                                    text = "\u24D8 Info",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontSize = 11.sp,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                PerfRingGauge(
                                    fraction = state.battery.percentage?.let { it / 100f },
                                    accent = EmeraldPrimary,
                                    centerText = state.battery.percentage?.let { "$it%" } ?: "\u2014",
                                    caption = state.battery.tempCelsius?.let {
                                        String.format(java.util.Locale.US, "%.1f \u00B0C", it)
                                    } ?: "\u2014",
                                    size = 96.dp,
                                    strokeWidth = 9.dp
                                )
                                Text(
                                    text = state.battery.statusLabel,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = EmeraldPrimary,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                PerfMetricTile(
                                    label = "Voltage",
                                    value = state.battery.voltageText,
                                    accent = WifiAccent,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                PerfMetricTile(
                                    label = "Current",
                                    value = state.battery.currentText,
                                    accent = DataAccent,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                        SysPerfNoteText(state.battery.attributionNote)
                        SysPerfNoteText(state.battery.sensorNote)
                    }
                }

                FrostedSurface(
                    shape = RoundedCornerShape(24.dp),
                    borderAccent = WarningAmber.copy(alpha = 0.50f),
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(24.dp))
                        .clickable {
                            haptics.perform(NetGateHapticCue.CARD_TOUCH)
                            onMemoryClick()
                        }
                        .testTag("sysperf_bento_memory_card")
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        SysPerfCardHeader(
                            title = "NetGate App Memory",
                            subtitle = "Process footprint, heaps & system RAM",
                            icon = Icons.Rounded.Memory,
                            accent = WarningAmber
                        )
                        Text(
                            text = state.memory.appFootprintText,
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            color = WarningAmber
                        )
                        // Labels above each segment.
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            ChartLegendLabel("Java", BlockedRed)
                            ChartLegendLabel("Native", WarningAmber)
                            ChartLegendLabel("Other", MaterialTheme.colorScheme.outline)
                        }
                        SegmentedBar(
                            java = state.memory.javaMb,
                            native = state.memory.nativeMb,
                            other = state.memory.otherMb
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "System RAM",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = state.memory.systemRamPercent?.let { "$it%" } ?: "\u2014",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = WarningAmber
                            )
                        }
                        Text(
                            text = state.memory.systemRamSummary,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Max),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            FrostedSurface(
                shape = RoundedCornerShape(24.dp),
                borderAccent = WarningAmber.copy(alpha = 0.50f),
                modifier = Modifier
                    .weight(0.38f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(24.dp))
                    .clickable {
                        haptics.perform(NetGateHapticCue.CARD_TOUCH)
                        onThermalsClick()
                    }
                    .testTag("sysperf_bento_thermals_card")
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Device Thermal",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = WarningAmber
                        )
                        Surface(shape = RoundedCornerShape(99.dp), color = WarningAmber.copy(alpha = 0.20f)) {
                            Text(
                                text = state.thermals.statusText,
                                color = WarningAmber,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                    ThermalBarRow("CPU", state.thermals.cpuTempText, state.thermals.cpuProgress, BlockedRed)
                    ThermalBarRow("GPU", state.thermals.gpuTempText, state.thermals.gpuProgress, WarningAmber)
                    ThermalBarRow("Skin", state.thermals.skinTempText, state.thermals.skinProgress, WifiAccent)
                }
            }

            FrostedSurface(
                shape = RoundedCornerShape(24.dp),
                borderAccent = WifiAccent.copy(alpha = 0.50f),
                modifier = Modifier
                    .weight(0.62f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(24.dp))
                    .clickable {
                        haptics.perform(NetGateHapticCue.CARD_TOUCH)
                        onCpuClick()
                    }
                    .testTag("sysperf_bento_cpu_card")
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                shape = CircleShape,
                                color = WifiAccent.copy(alpha = 0.16f),
                                border = BorderStroke(1.dp, WifiAccent.copy(alpha = 0.40f)),
                                modifier = Modifier.size(36.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    androidx.compose.material3.Icon(
                                        imageVector = Icons.Rounded.DeveloperBoard,
                                        contentDescription = null,
                                        tint = WifiAccent,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "CPU & App Runtime",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = WifiAccent
                                )
                                Text(
                                    text = "Process CPU step per 2 s",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        if (state.cpuRuntime.samplesMs.isNotEmpty()) {
                            Surface(shape = CircleShape, color = WifiAccent.copy(alpha = 0.16f), border = BorderStroke(1.dp, WifiAccent.copy(alpha = 0.40f))) {
                                Text(
                                    text = "\u25CF ${state.cpuRuntime.latestStepMs} ms",
                                    color = WifiAccent,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }
                    FrostedSurface(
                        shape = RoundedCornerShape(16.dp),
                        borderAccent = WifiAccent.copy(alpha = 0.30f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (state.cpuRuntime.samplesMs.size >= 2) {
                                Canvas(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(64.dp)
                                ) {
                                    val samples = state.cpuRuntime.samplesMs
                                    val maxVal = (samples.maxOrNull() ?: 1f).coerceAtLeast(1f)
                                    val stepX = size.width / (samples.size - 1)
                                    val path = androidx.compose.ui.graphics.Path()
                                    samples.forEachIndexed { idx, value ->
                                        val x = idx * stepX
                                        val normalized = (value / maxVal).coerceIn(0f, 1f)
                                        val y = size.height - normalized * (size.height - 6.dp.toPx()) - 3.dp.toPx()
                                        if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
                                    }
                                    drawPath(
                                        path = path,
                                        color = WifiAccent,
                                        style = androidx.compose.ui.graphics.drawscope.Stroke(
                                            width = 2.dp.toPx(),
                                            cap = androidx.compose.ui.graphics.StrokeCap.Round
                                        )
                                    )
                                }
                                Text(
                                    text = "Min ${state.cpuRuntime.minMs} \u2022 Avg ${state.cpuRuntime.avgMs} \u2022 Max ${state.cpuRuntime.maxMs} ms",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            } else {
                                Text(
                                    text = "Collecting CPU samples (updates every 2s)\u2026",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PerfMetricTile(
                            label = "CPU Time",
                            value = state.cpuRuntime.processCpuTime,
                            accent = WifiAccent,
                            modifier = Modifier.weight(1f)
                        )
                        PerfMetricTile(
                            label = "App uptime",
                            value = state.cpuRuntime.appUptime,
                            accent = EmeraldPrimary,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PerfMetricTile(
                            label = "Threads",
                            value = state.cpuRuntime.appThreads,
                            accent = DataAccent,
                            modifier = Modifier.weight(1f)
                        )
                        PerfMetricTile(
                            label = "Open FDs",
                            value = state.cpuRuntime.openFds,
                            accent = WarningAmber,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(
                onClick = onDiagnosticsClick,
                shape = RoundedCornerShape(28.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = EmeraldPrimary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier
                    .weight(1f)
                    .height(52.dp)
                    .testTag("sysperf_all_vitals_self_test_button")
            ) {
                Text(
                    text = "Diagnostics & Self-Test",
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            OutlinedButton(
                onClick = onBatteryUsageClick,
                shape = RoundedCornerShape(28.dp),
                border = BorderStroke(1.dp, EmeraldPrimary.copy(alpha = 0.55f)),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = MaterialTheme.colorScheme.onSurface
                ),
                modifier = Modifier
                    .weight(1f)
                    .height(52.dp)
                    .testTag("sysperf_all_vitals_battery_usage_button")
            ) {
                Text(
                    text = "Battery Usage",
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun RingGaugeWithLabel(
    fraction: Float?,
    centerText: String,
    label: String,
    color: Color
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        PerfRingGauge(
            fraction = fraction,
            accent = color,
            centerText = centerText,
            size = 76.dp,
            strokeWidth = 8.dp
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun RuntimeStatusTile(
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
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(9.dp)
                    .clip(CircleShape)
                    .background(accent)
            )
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = value,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun ThermalBarRow(label: String, valueText: String, progress: Float, color: Color) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = valueText,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = color
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(99.dp))
                .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(progress.coerceIn(0f, 1f))
                    .fillMaxHeight()
                    .background(color)
            )
        }
    }
}

@Composable
private fun ChartLegendLabel(label: String, color: Color) {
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

@Composable
private fun SegmentedBar(java: Float, native: Float, other: Float) {
    val total = (java + native + other).coerceAtLeast(1f)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(8.dp)
            .clip(RoundedCornerShape(99.dp))
            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f)),
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        listOf(java to BlockedRed, native to WarningAmber, other to MaterialTheme.colorScheme.outline).forEach { (value, color) ->
            Box(
                modifier = Modifier
                    .weight((value / total).coerceAtLeast(0.05f))
                    .fillMaxHeight()
                    .background(color)
            )
        }
    }
}
