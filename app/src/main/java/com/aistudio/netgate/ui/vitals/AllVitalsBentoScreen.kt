package com.aistudio.netgate.ui.vitals

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

data class RuntimeServiceItem(
    val title: String,
    val statusText: String,
    val active: Boolean,
    val accentColor: Color
)

data class BatteryTelemetryUi(
    val percentage: Int = 96,
    val tempCelsius: Float = 38.3f,
    val statusLabel: String = "Charging (AC)",
    val voltageText: String = "4324 mV",
    val currentText: String = "0 mA",
    val powerDrawText: String = "0 mW",
    val avgCurrentText: String = "—",
    val health: String = "Good",
    val technology: String = "7",
    val attributionNote: String = "Per-app battery mAh attribution is controlled by Android; only system-level current/voltage estimates are available.",
    val sensorNote: String = "Battery temperature is the battery sensor reading only, not CPU/GPU/SoC temperature."
)

data class MemoryTelemetryUi(
    val appFootprintText: String = "68.8 MB",
    val javaMb: Float = 19.8f,
    val nativeMb: Float = 37.6f,
    val otherMb: Float = 11.4f,
    val systemRamPercent: Int = 67,
    val systemRamSummary: String = "10.95 GB / Avail: 3.57 GB"
)

data class ThermalTelemetryUi(
    val statusText: String = "Moderate",
    val headroomValue: String = "0.96",
    val headroomProgress: Float = 0.78f,
    val cpuTempText: String = "77.6 °C",
    val cpuProgress: Float = 0.76f,
    val gpuTempText: String = "83.4 °C",
    val gpuProgress: Float = 0.84f,
    val skinTempText: String = "61.6 °C",
    val skinProgress: Float = 0.56f
)

data class CpuRuntimeTelemetryUi(
    val latestStepMs: Int = 2286,
    val samplesMs: List<Float> = listOf(
        120f, 95f, 110f, 80f, 105f, 90f, 130f, 115f, 100f, 125f,
        980f, 1150f, 1220f, 1480f, 1510f, 1690f, 1820f, 1760f, 2286f
    ),
    val minMs: Int = 56,
    val avgMs: Int = 682,
    val maxMs: Int = 2402,
    val processCpuTime: String = "148425 ms",
    val appUptime: String = "4m 7s",
    val appThreads: String = "40",
    val openFds: String = "188"
)

data class AllVitalsBentoUiState(
    val deviceName: String = "OnePlus NE2213",
    val androidVersion: String = "16 (API 36)",
    val appVersion: String = "3.10.0 (24)",
    val deviceUptime: String = "251h 45m",
    val kernelVersion: String = "5.10.236",
    val kernelFull: String? = null,
    val batteryPct: Int = 96,
    val ramPct: Int = 69,
    val lightValue: String = "0.70",
    val healthyCountText: String = "3/8",
    val services: List<RuntimeServiceItem> = emptyList(),
    val battery: BatteryTelemetryUi = BatteryTelemetryUi(),
    val memory: MemoryTelemetryUi = MemoryTelemetryUi(),
    val thermals: ThermalTelemetryUi = ThermalTelemetryUi(),
    val cpuRuntime: CpuRuntimeTelemetryUi = CpuRuntimeTelemetryUi()
)

private val EmeraldAccent = Color(0xFF2ECC71)
private val AmberAccent = Color(0xFFF39C12)
private val CoralAccent = Color(0xFFE74C3C)
private val SkyAccent = Color(0xFF3498DB)
private val GlassSurface = Color(0xFF10241D).copy(alpha = 0.86f)
private val InnerTileSurface = Color(0xFF173329).copy(alpha = 0.72f)
private val GlassBorder = Color(0xFF437A65).copy(alpha = 0.35f)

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
    var showBatteryInfoDialog by remember { mutableStateOf(false) }

    if (showBatteryInfoDialog) {
        AlertDialog(
            onDismissRequest = { showBatteryInfoDialog = false },
            containerColor = Color(0xFF0E1D18),
            title = {
                Text(
                    text = "Battery Telemetry Notes",
                    color = Color.White,
                    style = MaterialTheme.typography.titleMedium
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = state.battery.attributionNote,
                        color = Color(0xFFD6E6DF),
                        style = MaterialTheme.typography.bodySmall
                    )
                    HorizontalDivider(color = GlassBorder)
                    Text(
                        text = state.battery.sensorNote,
                        color = Color(0xFFD6E6DF),
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showBatteryInfoDialog = false }) {
                    Text("Got it", color = EmeraldAccent)
                }
            }
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 12.dp, end = 12.dp, top = 6.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Max),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            DeviceSpecsBentoTile(
                state = state,
                onKernelClick = onKernelClick,
                onDeviceClick = onDeviceClick,
                modifier = Modifier.weight(1.12f).fillMaxHeight()
            )
            TripleRingGaugesBentoTile(
                batteryPct = state.batteryPct,
                ramPct = state.ramPct,
                lightValue = state.lightValue,
                modifier = Modifier.weight(0.88f).fillMaxHeight()
            )
        }

        RuntimeStatusBentoTile(
            healthyCountText = state.healthyCountText,
            services = state.services,
            onClick = onServicesClick,
            modifier = Modifier.fillMaxWidth().testTag("sysperf_bento_services_card")
        )

        Box(modifier = Modifier.testTag("sysperf_battery_monitor_details_card")) {
            Row(
                modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Max),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                BatteryGaugeBentoTile(
                    battery = state.battery,
                    modifier = Modifier.weight(0.95f).fillMaxHeight().testTag("sysperf_bento_battery_card")
                )
                PowerTelemetryBentoTile(
                    battery = state.battery,
                    onInfoClick = { showBatteryInfoDialog = true },
                    modifier = Modifier.weight(1.05f).fillMaxHeight()
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Max),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            AppMemoryBentoTile(
                memory = state.memory,
                onClick = onMemoryClick,
                modifier = Modifier.weight(1f).fillMaxHeight().testTag("sysperf_bento_memory_card")
            )
            DeviceThermalsBentoTile(
                thermals = state.thermals,
                onClick = onThermalsClick,
                modifier = Modifier.weight(1f).fillMaxHeight().testTag("sysperf_bento_thermals_card")
            )
        }

        CpuRuntimeBentoTile(
            cpu = state.cpuRuntime,
            onClick = onCpuClick,
            modifier = Modifier.fillMaxWidth().testTag("sysperf_bento_cpu_card")
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(
                onClick = onDiagnosticsClick,
                shape = RoundedCornerShape(22.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = EmeraldAccent,
                    contentColor = Color(0xFF071A12)
                ),
                modifier = Modifier.weight(1f).height(48.dp).testTag("sysperf_all_vitals_self_test_button")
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
                shape = RoundedCornerShape(22.dp),
                border = BorderStroke(1.dp, EmeraldAccent.copy(alpha = 0.55f)),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = GlassSurface,
                    contentColor = Color.White
                ),
                modifier = Modifier.weight(1f).height(48.dp).testTag("sysperf_all_vitals_battery_usage_button")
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
private fun BentoCard(
    modifier: Modifier = Modifier,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        color = GlassSurface,
        border = BorderStroke(1.dp, GlassBorder)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            content()
        }
    }
}

@Composable
private fun MiniSpecBox(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    val haptics = com.aistudio.netgate.ui.haptics.LocalNetGateHaptics.current
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .then(if (onClick != null) Modifier.clickable(onClick = { haptics.perform(com.aistudio.netgate.ui.haptics.NetGateHapticCue.CARD_TOUCH); onClick() }) else Modifier),
        shape = RoundedCornerShape(12.dp),
        color = InnerTileSurface,
        border = BorderStroke(1.dp, GlassBorder.copy(alpha = 0.25f))
    ) {
        Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp)) {
            Text(
                text = label,
                color = Color(0xFF9DB8AE),
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = value,
                color = Color.White,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun DeviceSpecsBentoTile(
    state: AllVitalsBentoUiState,
    onKernelClick: () -> Unit,
    onDeviceClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = com.aistudio.netgate.ui.haptics.LocalNetGateHaptics.current
    var kernelExpanded by remember { mutableStateOf(false) }
    BentoCard(modifier = modifier.testTag("sysperf_device_overview_card").clickable(onClick = { haptics.perform(com.aistudio.netgate.ui.haptics.NetGateHapticCue.CARD_TOUCH); onDeviceClick() })) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.clickable(onClick = { haptics.perform(com.aistudio.netgate.ui.haptics.NetGateHapticCue.CARD_TOUCH); onDeviceClick() })
        ) {
            Box(
                modifier = Modifier.size(28.dp).clip(CircleShape).background(EmeraldAccent.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center
            ) {
                Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(EmeraldAccent))
            }
            Spacer(modifier = Modifier.width(8.dp))
            Column {
                Text(
                    text = state.deviceName,
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Device & Build Spec \u2022 live health",
                    color = Color(0xFF9DB8AE),
                    fontSize = 11.sp,
                    maxLines = 1
                )
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            MiniSpecBox("Android", state.androidVersion, Modifier.weight(1f))
            MiniSpecBox("App", state.appVersion, Modifier.weight(1f))
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            MiniSpecBox("Uptime", state.deviceUptime, Modifier.weight(1f))
            MiniSpecBox("Kernel", state.kernelVersion, Modifier.weight(1f), onClick = {
                kernelExpanded = !kernelExpanded
                onKernelClick()
            })
        }
        if (kernelExpanded && state.kernelFull != null) {
            Text(
                text = state.kernelFull,
                color = Color(0xFFD6E6DF),
                fontSize = 10.sp,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun TripleRingGaugesBentoTile(
    batteryPct: Int,
    ramPct: Int,
    lightValue: String,
    modifier: Modifier = Modifier
) {
    BentoCard(modifier = modifier) {
        Text(
            text = "Live Gauges",
            color = Color(0xFF9DB8AE),
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold
        )
        Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceEvenly) {
            RingMetricItem((batteryPct / 100f).coerceIn(0f, 1f), "$batteryPct%", "Battery", EmeraldAccent)
            RingMetricItem((ramPct / 100f).coerceIn(0f, 1f), "$ramPct%", "System RAM", AmberAccent)
            RingMetricItem(0.70f, lightValue, "Light", SkyAccent)
        }
    }
}

@Composable
private fun RingMetricItem(
    progress: Float,
    centerText: String,
    label: String,
    color: Color,
    ringSize: Dp = 44.dp
) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(modifier = Modifier.size(ringSize), contentAlignment = Alignment.Center) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val strokeWidth = 5.dp.toPx()
                drawArc(
                    color = color.copy(alpha = 0.20f),
                    startAngle = 135f,
                    sweepAngle = 270f,
                    useCenter = false,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                )
                drawArc(
                    color = color,
                    startAngle = 135f,
                    sweepAngle = 270f * progress,
                    useCenter = false,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                )
            }
            Text(text = centerText, color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        }
        Text(text = label, color = Color(0xFFD6E6DF), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}


@Composable
private fun RuntimeStatusBentoTile(
    healthyCountText: String,
    services: List<RuntimeServiceItem>,
    onClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val haptics = com.aistudio.netgate.ui.haptics.LocalNetGateHaptics.current
    BentoCard(modifier = modifier.clickable(onClick = { haptics.perform(com.aistudio.netgate.ui.haptics.NetGateHapticCue.CARD_TOUCH); onClick() })) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("NetGate Runtime Status", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Text("Core services & monitoring state", color = Color(0xFF9DB8AE), fontSize = 11.sp)
            }
            Surface(
                shape = RoundedCornerShape(99.dp),
                color = CoralAccent.copy(alpha = 0.20f),
                border = BorderStroke(1.dp, CoralAccent.copy(alpha = 0.5f))
            ) {
                Text(
                    text = "\u25CF $healthyCountText",
                    color = Color(0xFFFF8A80),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }
        services.chunked(2).forEach { pair ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                pair.forEach { item ->
                    Surface(
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                        color = InnerTileSurface,
                        border = BorderStroke(1.dp, item.accentColor.copy(alpha = 0.35f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(item.accentColor))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.title, color = Color(0xFFA8C2B8), fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(item.statusText, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BatteryGaugeBentoTile(
    battery: BatteryTelemetryUi,
    modifier: Modifier = Modifier
) {
    BentoCard(modifier = modifier) {
        Text("Battery Monitor", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        Text(battery.statusLabel, color = EmeraldAccent, fontSize = 12.sp, fontWeight = FontWeight.Medium)
        Box(
            modifier = Modifier.size(92.dp).align(Alignment.CenterHorizontally),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val stroke = 8.dp.toPx()
                drawArc(
                    color = EmeraldAccent.copy(alpha = 0.2f),
                    startAngle = 135f,
                    sweepAngle = 270f,
                    useCenter = false,
                    style = Stroke(width = stroke, cap = StrokeCap.Round)
                )
                drawArc(
                    color = EmeraldAccent,
                    startAngle = 135f,
                    sweepAngle = 270f * (battery.percentage / 100f).coerceIn(0f, 1f),
                    useCenter = false,
                    style = Stroke(width = stroke, cap = StrokeCap.Round)
                )
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("${battery.percentage}%", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Text("${battery.tempCelsius} \u00B0C", color = Color(0xFF9DB8AE), fontSize = 11.sp)
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Health: ${battery.health}", color = Color(0xFFD6E6DF), fontSize = 11.sp)
            Text("Tech: ${battery.technology}", color = Color(0xFF9DB8AE), fontSize = 11.sp)
        }
    }
}


@Composable
private fun PowerTelemetryBentoTile(
    battery: BatteryTelemetryUi,
    onInfoClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    BentoCard(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Power Telemetry", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Surface(
                onClick = onInfoClick,
                shape = RoundedCornerShape(99.dp),
                color = InnerTileSurface,
                border = BorderStroke(1.dp, GlassBorder)
            ) {
                Text(
                    text = "\u24D8 Info",
                    color = Color(0xFFD6E6DF),
                    fontSize = 11.sp,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            MiniSpecBox("Voltage", battery.voltageText, Modifier.weight(1f))
            MiniSpecBox("Current", battery.currentText, Modifier.weight(1f))
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            MiniSpecBox("Power Draw", battery.powerDrawText, Modifier.weight(1f))
            MiniSpecBox("Avg Curr", battery.avgCurrentText, Modifier.weight(1f))
        }
        Text(
            text = battery.attributionNote,
            color = Color(0xFFD6E6DF),
            fontSize = 10.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = battery.sensorNote,
            color = Color(0xFFD6E6DF),
            fontSize = 10.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun AppMemoryBentoTile(
    memory: MemoryTelemetryUi,
    onClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val haptics = com.aistudio.netgate.ui.haptics.LocalNetGateHaptics.current
    BentoCard(modifier = modifier.clickable(onClick = { haptics.perform(com.aistudio.netgate.ui.haptics.NetGateHapticCue.CARD_TOUCH); onClick() })) {
        Text("NetGate App Memory", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        Text(memory.appFootprintText, color = AmberAccent, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
        SegmentedAllocationBar(
            segments = listOf(
                memory.javaMb to EmeraldAccent,
                memory.nativeMb to AmberAccent,
                memory.otherMb to SkyAccent
            )
        )
        Text(
            text = "Java ${memory.javaMb} \u2022 Native ${memory.nativeMb} MB",
            color = Color(0xFFB8CFC6),
            fontSize = 10.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        HorizontalDivider(color = GlassBorder.copy(alpha = 0.25f))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("System RAM", color = Color(0xFF9DB8AE), fontSize = 11.sp)
            Text("${memory.systemRamPercent}%", color = AmberAccent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
        Text(memory.systemRamSummary, color = Color(0xFFD6E6DF), fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun SegmentedAllocationBar(segments: List<Pair<Float, Color>>) {
    val total = segments.sumOf { it.first.toDouble() }.toFloat().coerceAtLeast(1f)
    Row(
        modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(99.dp)).background(InnerTileSurface),
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        segments.forEach { (value, color) ->
            Box(
                modifier = Modifier.weight((value / total).coerceAtLeast(0.05f)).fillMaxHeight().background(color)
            )
        }
    }
}

@Composable
private fun DeviceThermalsBentoTile(
    thermals: ThermalTelemetryUi,
    onClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val haptics = com.aistudio.netgate.ui.haptics.LocalNetGateHaptics.current
    BentoCard(modifier = modifier.clickable(onClick = { haptics.perform(com.aistudio.netgate.ui.haptics.NetGateHapticCue.CARD_TOUCH); onClick() })) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Device Thermal Monitor", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Surface(shape = RoundedCornerShape(99.dp), color = AmberAccent.copy(alpha = 0.2f)) {
                Text(
                    text = thermals.statusText,
                    color = AmberAccent,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                )
            }
        }
        ThermalBarRow("Headroom", thermals.headroomValue, thermals.headroomProgress, CoralAccent)
        ThermalBarRow("CPU", thermals.cpuTempText, thermals.cpuProgress, CoralAccent)
        ThermalBarRow("GPU", thermals.gpuTempText, thermals.gpuProgress, AmberAccent)
        ThermalBarRow("Skin", thermals.skinTempText, thermals.skinProgress, SkyAccent)
    }
}

@Composable
private fun ThermalBarRow(label: String, valueText: String, progress: Float, color: Color) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, color = Color(0xFFD6E6DF), fontSize = 11.sp)
            Text(valueText, color = color, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
        Box(modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(99.dp)).background(InnerTileSurface)) {
            Box(modifier = Modifier.fillMaxWidth(progress.coerceIn(0f, 1f)).fillMaxHeight().background(color))
        }
    }
}


@Composable
private fun CpuRuntimeBentoTile(
    cpu: CpuRuntimeTelemetryUi,
    onClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val haptics = com.aistudio.netgate.ui.haptics.LocalNetGateHaptics.current
    BentoCard(modifier = modifier.clickable(onClick = { haptics.perform(com.aistudio.netgate.ui.haptics.NetGateHapticCue.CARD_TOUCH); onClick() })) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("CPU & App Runtime", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Text("Process CPU step per 2s (estimate)", color = Color(0xFF9DB8AE), fontSize = 11.sp)
            }
            Surface(
                shape = RoundedCornerShape(99.dp),
                color = SkyAccent.copy(alpha = 0.2f),
                border = BorderStroke(1.dp, SkyAccent.copy(alpha = 0.45f))
            ) {
                Text(
                    text = "\u25CF ${cpu.latestStepMs} ms",
                    color = Color(0xFF81D4FA),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(
                modifier = Modifier.weight(1.15f).clip(RoundedCornerShape(12.dp)).background(InnerTileSurface).padding(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                SparklineCanvas(samples = cpu.samplesMs, lineColor = SkyAccent, modifier = Modifier.fillMaxWidth().height(74.dp))
                Text(
                    text = "Min ${cpu.minMs} \u2022 Avg ${cpu.avgMs} \u2022 Max ${cpu.maxMs} ms",
                    color = Color(0xFFB8CFC6),
                    fontSize = 10.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Column(modifier = Modifier.weight(0.85f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    MiniSpecBox("CPU Time", cpu.processCpuTime, Modifier.weight(1f))
                    MiniSpecBox("Uptime", cpu.appUptime, Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    MiniSpecBox("Threads", cpu.appThreads, Modifier.weight(1f))
                    MiniSpecBox("Open FDs", cpu.openFds, Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun SparklineCanvas(samples: List<Float>, lineColor: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        if (samples.size < 2) return@Canvas
        val maxVal = (samples.maxOrNull() ?: 1f).coerceAtLeast(1f)
        val stepX = size.width / (samples.size - 1)
        val linePath = Path()
        val fillPath = Path()
        samples.forEachIndexed { idx, value ->
            val x = idx * stepX
            val normalized = (value / maxVal).coerceIn(0f, 1f)
            val y = size.height - (normalized * (size.height - 8.dp.toPx())) - 4.dp.toPx()
            if (idx == 0) {
                linePath.moveTo(x, y)
                fillPath.moveTo(x, size.height)
                fillPath.lineTo(x, y)
            } else {
                linePath.lineTo(x, y)
                fillPath.lineTo(x, y)
            }
        }
        fillPath.lineTo(size.width, size.height)
        fillPath.close()
        drawPath(fillPath, Brush.verticalGradient(listOf(lineColor.copy(alpha = 0.30f), Color.Transparent)))
        drawPath(linePath, lineColor, style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round))
        val lastNorm = (samples.last() / maxVal).coerceIn(0f, 1f)
        drawCircle(
            color = Color.White,
            radius = 3.5.dp.toPx(),
            center = Offset((samples.size - 1) * stepX, size.height - (lastNorm * (size.height - 8.dp.toPx())) - 4.dp.toPx())
        )
    }
}
