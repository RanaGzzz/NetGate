package com.aistudio.netgate.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeveloperBoard
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.aistudio.netgate.system.DeviceInfo
import com.aistudio.netgate.system.SystemHistorySample
import com.aistudio.netgate.system.SystemPerformanceState
import com.aistudio.netgate.ui.FirewallUiState
import com.aistudio.netgate.ui.theme.BlockedRed
import com.aistudio.netgate.ui.theme.DataAccent
import com.aistudio.netgate.ui.theme.EmeraldPrimary
import com.aistudio.netgate.ui.theme.WarningAmber
import com.aistudio.netgate.ui.theme.WifiAccent

@Composable
internal fun AppAndRamTabContent(
    perfState: SystemPerformanceState,
    onClearHistory: () -> Unit,
    onOpenSelfTest: () -> Unit,
    modifier: Modifier = Modifier
) {
    val d = perfState.deviceInfo
    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("sysperf_app_ram_content"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. CPU & App Runtime Summary Card (matching reference design)
        FrostedSurface(
            shape = RoundedCornerShape(22.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("sysperf_cpu_app_runtime_card")
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SysPerfCardHeader(
                    title = "CPU & App Runtime",
                    subtitle = "Process memory, CPU & runtime breakdown",
                    icon = Icons.Rounded.DeveloperBoard,
                    accent = DataAccent,
                    trailing = {
                        if (d != null) {
                            SysPerfStatusPill(
                                label = "${d.processCpuTimeMs} ms",
                                accent = DataAccent
                            )
                        }
                    }
                )
                if (d == null) {
                    Text("Loading…", style = MaterialTheme.typography.bodyMedium)
                } else {
                    SysPerfInfoRow("NetGate process memory", formatBytes(d.processMemoryBytes), showDivider = true)
                    SysPerfInfoRow("Java heap used", formatBytes(d.javaHeapUsedBytes), showDivider = true)
                    SysPerfInfoRow("Native heap used", formatBytes(d.nativeHeapUsedBytes), showDivider = true)
                    SysPerfInfoRow("Total RAM / Available RAM", "${formatBytes(d.totalRamBytes)} / ${formatBytes(d.availableRamBytes)}", showDivider = true)
                    SysPerfInfoRow("Process CPU time", "${d.processCpuTimeMs} ms (estimate)", showDivider = true)
                    SysPerfInfoRow("App threads / Open FDs", "${d.threadCount} threads • ${d.openFileDescriptorCount} FDs", showDivider = true)
                    SysPerfInfoRow("App uptime", formatDuration(d.appUptimeMs))
                }
            }
        }

        // 2. NetGate Memory Detail Card
        FrostedSurface(
            shape = RoundedCornerShape(22.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("sysperf_memory_detail_card")
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SysPerfCardHeader(
                    title = "NetGate Memory Detail",
                    subtitle = "Process footprint, Java/Native heap & system RAM",
                    icon = Icons.Rounded.Memory,
                    accent = EmeraldPrimary
                )
                if (d == null) {
                    Text("Loading…", style = MaterialTheme.typography.bodyMedium)
                } else {
                    Text(
                        text = formatBytes(d.processMemoryBytes),
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = WarningAmber
                    )
                    MemorySegmentedBars(deviceInfo = d)
                    SysPerfInfoRow("NetGate process memory", formatBytes(d.processMemoryBytes), showDivider = true)
                    SysPerfInfoRow("Java heap used", formatBytes(d.javaHeapUsedBytes), showDivider = true)
                    SysPerfInfoRow("Native heap used", formatBytes(d.nativeHeapUsedBytes), showDivider = true)
                    SysPerfInfoRow("Available system RAM", formatBytes(d.availableRamBytes), showDivider = true)
                    SysPerfInfoRow("Total RAM", formatBytes(d.totalRamBytes))
                }
            }
        }

        // 2. CPU & Thread Detail Card
        FrostedSurface(
            shape = RoundedCornerShape(22.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("sysperf_cpu_thread_detail_card")
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SysPerfCardHeader(
                    title = "CPU & Thread Detail",
                    subtitle = "Process CPU estimate, threads & descriptor load",
                    icon = Icons.Rounded.DeveloperBoard,
                    accent = WifiAccent
                )
                CpuAndMemoryTrendChart(history = perfState.history)
                if (d == null) {
                    Text("Loading…", style = MaterialTheme.typography.bodyMedium)
                } else {
                    SysPerfInfoRow("Process CPU time", "${d.processCpuTimeMs} ms (estimate)", showDivider = true)
                    SysPerfInfoRow("App threads", "${d.threadCount}", showDivider = true)
                    SysPerfInfoRow("Open file descriptors", "${d.openFileDescriptorCount}", showDivider = true)
                    SysPerfInfoRow("Application uptime", formatDuration(d.appUptimeMs), showDivider = true)
                    SysPerfInfoRow("Device uptime", formatDuration(d.uptimeMs))
                }
            }
        }

        // 3. Hardware & Runtime Spec Card
        FrostedSurface(
            shape = RoundedCornerShape(22.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("sysperf_device_spec_card")
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                SysPerfCardHeader(
                    title = "Device & Build Spec",
                    icon = Icons.Rounded.PhoneAndroid,
                    accent = MaterialTheme.colorScheme.primary
                )
                if (d == null) {
                    Text("Loading…", style = MaterialTheme.typography.bodyMedium)
                } else {
                    SysPerfInfoRow("Manufacturer", d.manufacturer, showDivider = true)
                    SysPerfInfoRow("Model", d.model, showDivider = true)
                    SysPerfInfoRow("Android", "${d.androidVersion} (API ${d.apiLevel})", showDivider = true)
                    SysPerfInfoRow("Kernel", d.kernelVersion ?: "Unavailable", showDivider = true)
                    SysPerfInfoRow("App version", "${d.appVersion} (${d.appVersionCode})")
                }
            }
        }

        // 4. Uptime & Session History Card
        BatteryAndMultiMetricHistoryCard(
            samples = perfState.history,
            onClearHistory = onClearHistory,
            onOpenSelfTest = onOpenSelfTest,
            title = "Uptime & Session History",
            testTagPrefix = "sysperf_app_ram_history"
        )
    }
}

@Composable
private fun MemorySegmentedBars(deviceInfo: DeviceInfo) {
    val javaColor = MaterialTheme.colorScheme.primary
    val nativeColor = WarningAmber
    val otherColor = WifiAccent
    val freeColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)

    val pss = deviceInfo.processMemoryBytes.coerceAtLeast(1L).toFloat()
    val javaFrac = (deviceInfo.javaHeapUsedBytes / pss).coerceIn(0.05f, 0.9f)
    val nativeFrac = (deviceInfo.nativeHeapUsedBytes / pss).coerceIn(0.05f, (0.95f - javaFrac).coerceAtLeast(0.05f))
    val otherFrac = (1f - javaFrac - nativeFrac).coerceAtLeast(0.05f)

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(24.dp)
        ) {
            val gap = 4.dp.toPx()
            val availW = (size.width - gap * 2f).coerceAtLeast(10f)
            val w1 = availW * javaFrac
            val w2 = availW * nativeFrac
            val w3 = availW * otherFrac

            drawRoundRect(color = javaColor, topLeft = Offset.Zero, size = Size(w1, size.height), cornerRadius = CornerRadius(8f, 8f))
            drawRoundRect(color = nativeColor, topLeft = Offset(w1 + gap, 0f), size = Size(w2, size.height), cornerRadius = CornerRadius(8f, 8f))
            drawRoundRect(color = otherColor, topLeft = Offset(w1 + gap + w2 + gap, 0f), size = Size(w3, size.height), cornerRadius = CornerRadius(8f, 8f))
        }

        // System RAM occupancy bar
        val sysUsedColor = MaterialTheme.colorScheme.tertiary
        val sysTotal = deviceInfo.totalRamBytes.coerceAtLeast(1L).toFloat()
        val sysUsedFrac = ((deviceInfo.totalRamBytes - deviceInfo.availableRamBytes).coerceAtLeast(0L) / sysTotal).coerceIn(0.02f, 1f)
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(10.dp)
        ) {
            drawRoundRect(color = freeColor, size = size, cornerRadius = CornerRadius(6f, 6f))
            drawRoundRect(
                color = sysUsedColor,
                size = Size(size.width * sysUsedFrac, size.height),
                cornerRadius = CornerRadius(6f, 6f)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ChartLegendItem("Java ${formatBytes(deviceInfo.javaHeapUsedBytes)}", javaColor)
            ChartLegendItem("Native ${formatBytes(deviceInfo.nativeHeapUsedBytes)}", nativeColor)
            ChartLegendItem("Other", otherColor)
        }
    }
}

@Composable
private fun CpuAndMemoryTrendChart(history: List<SystemHistorySample>) {
    val samples = history.takeLast(30)
    if (samples.size < 2) {
        SysPerfNoteText("Collecting CPU & memory trend samples (updates every 2s)…")
        return
    }
    val cpuDeltas = samples.zipWithNext { a, b -> (b.cpuTimeMs - a.cpuTimeMs).coerceAtLeast(0L).toFloat() }
    val maxCpu = (cpuDeltas.maxOrNull() ?: 1f).coerceAtLeast(10f)
    val minCpu = cpuDeltas.minOrNull() ?: 0f
    val avgCpu = if (cpuDeltas.isNotEmpty()) cpuDeltas.average().toFloat() else 0f

    val cpuColor = EmeraldPrimary
    val memColor = WifiAccent
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "CPU step (ms/2s) & Memory trend",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "Min ${minCpu.toInt()} • Avg ${avgCpu.toInt()} • Max ${maxCpu.toInt()} ms",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(84.dp)
        ) {
            val w = size.width
            val h = size.height
            val dash = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
            listOf(0.25f, 0.5f, 0.75f).forEach { frac ->
                drawLine(
                    color = gridColor,
                    start = Offset(0f, h * frac),
                    end = Offset(w, h * frac),
                    strokeWidth = 1.dp.toPx(),
                    pathEffect = dash
                )
            }
            if (cpuDeltas.size >= 2) {
                val stepX = w / (cpuDeltas.size - 1).coerceAtLeast(1)
                val cpuPath = Path()
                cpuDeltas.forEachIndexed { idx, v ->
                    val x = idx * stepX
                    val y = h - ((v / maxCpu).coerceIn(0f, 1f)) * (h - 10f) - 5f
                    if (idx == 0) cpuPath.moveTo(x, y) else cpuPath.lineTo(x, y)
                }
                drawPath(
                    path = cpuPath,
                    color = cpuColor,
                    style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }
            val mems = samples.map { it.processMemoryBytes.toFloat() }
            val minM = mems.minOrNull() ?: 0f
            val maxM = mems.maxOrNull() ?: 1f
            val rangeM = (maxM - minM).coerceAtLeast(1024f)
            val memStepX = w / (mems.size - 1).coerceAtLeast(1)
            val memPath = Path()
            mems.forEachIndexed { idx, v ->
                val x = idx * memStepX
                val y = h - (((v - minM) / rangeM).coerceIn(0f, 1f)) * (h - 10f) - 5f
                if (idx == 0) memPath.moveTo(x, y) else memPath.lineTo(x, y)
            }
            drawPath(
                path = memPath,
                color = memColor,
                style = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            ChartLegendItem("CPU delta", cpuColor)
            ChartLegendItem("Process RAM", memColor)
        }
    }
}

internal data class RuntimeStatusEntry(
    val number: Int,
    val label: String,
    val status: String,
    val accent: Color,
    val actionLabel: String? = null
)

@Composable
internal fun buildRuntimeStatusEntries(uiState: FirewallUiState): List<RuntimeStatusEntry> {
    val vpnRunning = uiState.vpnRuntimeState.isServiceRunning
    val fwEnabled = uiState.preferences.isFirewallEnabled
    val monRunning = uiState.liveTelemetry.isMonitorServiceRunning
    val hsRunning = uiState.hotspotProxyState.isProxyRunning
    val dohEnabled = uiState.preferences.useDohUpstream
    val dpiMode = uiState.preferences.dpiBypassMode.name
    val dpiActive = dpiMode != "OFF"
    val connSupported = uiState.liveTelemetry.isTrafficStatsSupported

    return listOf(
        RuntimeStatusEntry(
            number = 1,
            label = "VPN service",
            status = if (vpnRunning) "Running" else "Stopped",
            accent = if (vpnRunning) EmeraldPrimary else BlockedRed,
            actionLabel = if (vpnRunning) "Manage" else "Connect"
        ),
        RuntimeStatusEntry(
            number = 2,
            label = "Firewall",
            status = if (fwEnabled) "Enabled" else "Disabled",
            accent = if (fwEnabled) EmeraldPrimary else MaterialTheme.colorScheme.outline,
            actionLabel = if (fwEnabled) "Pause" else "Enable"
        ),
        RuntimeStatusEntry(
            number = 3,
            label = "Network monitoring",
            status = if (monRunning) "Running" else "Stopped",
            accent = if (monRunning) EmeraldPrimary else BlockedRed
        ),
        RuntimeStatusEntry(
            number = 4,
            label = "Hotspot proxy",
            status = if (hsRunning) "Running" else "Stopped",
            accent = if (hsRunning) EmeraldPrimary else BlockedRed
        ),
        RuntimeStatusEntry(
            number = 5,
            label = "DNS protection",
            status = if (dohEnabled) "DoH enabled" else "Standard",
            accent = if (dohEnabled) EmeraldPrimary else WarningAmber,
            actionLabel = "Configure"
        ),
        RuntimeStatusEntry(
            number = 6,
            label = "DPI engine",
            status = dpiMode,
            accent = if (dpiActive) WifiAccent else MaterialTheme.colorScheme.outline,
            actionLabel = "Configure"
        ),
        RuntimeStatusEntry(
            number = 7,
            label = "Connection monitoring",
            status = if (connSupported) "Supported" else "Unsupported",
            accent = if (connSupported) EmeraldPrimary else BlockedRed
        ),
        RuntimeStatusEntry(
            number = 8,
            label = "Active monitoring tasks",
            status = "${uiState.allManagedApps.size} apps tracked",
            accent = WifiAccent
        )
    )
}
