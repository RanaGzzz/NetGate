package com.aistudio.netgate.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Spacer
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
import com.aistudio.netgate.service.LiveServiceId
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
    trendSamples: List<com.aistudio.netgate.system.TrendSample> = emptyList(),
    onClearHistory: () -> Unit,
    onOpenSelfTest: () -> Unit,
    modifier: Modifier = Modifier
) {
    val d = perfState.deviceInfo
    val deviceRamFraction = d?.let {
        if (!it.memoryInfoAvailable) null
        else ((it.totalRamBytes - it.availableRamBytes).coerceAtLeast(0L).toFloat() /
            it.totalRamBytes.coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f)
    }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("sysperf_app_ram_content"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. CPU & App Runtime Summary Card (matching reference design)
        FrostedSurface(
            shape = RoundedCornerShape(22.dp),
            borderAccent = DataAccent.copy(alpha = 0.50f),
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
                    SysPerfInfoRow("Total RAM / Available RAM", if (d.memoryInfoAvailable) "${formatBytes(d.totalRamBytes)} / ${formatBytes(d.availableRamBytes)}" else "Unavailable", showDivider = true)
                    SysPerfInfoRow("Process CPU time", "${d.processCpuTimeMs} ms (estimate)", showDivider = true)
                    SysPerfInfoRow("App threads / Open FDs", "${d.threadCount} threads • ${d.openFileDescriptorCount} FDs", showDivider = true)
                    SysPerfInfoRow("App uptime", formatDuration(d.appUptimeMs))
                }
            }
        }

        // 2. NetGate Memory Detail Card
        FrostedSurface(
            shape = RoundedCornerShape(22.dp),
            borderAccent = perfLoadColor(deviceRamFraction).copy(alpha = 0.50f),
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
                        color = perfLoadColor(deviceRamFraction)
                    )
                    MemorySegmentedBars(deviceInfo = d)
                    SysPerfInfoRow("NetGate process memory", formatBytes(d.processMemoryBytes), showDivider = true)
                    SysPerfInfoRow("Java heap used", formatBytes(d.javaHeapUsedBytes), showDivider = true)
                    SysPerfInfoRow("Native heap used", formatBytes(d.nativeHeapUsedBytes), showDivider = true)
                    SysPerfInfoRow("Available system RAM", if (d.memoryInfoAvailable) formatBytes(d.availableRamBytes) else "Unavailable", showDivider = true)
                    SysPerfInfoRow("Total RAM", if (d.memoryInfoAvailable) formatBytes(d.totalRamBytes) else "Unavailable")
                }
            }
        }

        // 2. CPU & Thread Detail Card
        FrostedSurface(
            shape = RoundedCornerShape(22.dp),
            borderAccent = WifiAccent.copy(alpha = 0.50f),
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

        // 3. Persisted long-term trend (low-frequency, survives sessions)
        FrostedSurface(
            shape = RoundedCornerShape(22.dp),
            borderAccent = DataAccent.copy(alpha = 0.50f),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("sysperf_persisted_trend_card")
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SysPerfCardHeader(
                    title = "Persisted trend",
                    subtitle = "Low-frequency samples (1/min, capped)",
                    icon = Icons.Rounded.DeveloperBoard,
                    accent = DataAccent
                )
                if (trendSamples.size < 2) {
                    SysPerfNoteText("Collecting persisted trend samples (one per minute)…")
                } else {
                    val mems = trendSamples.map { it.processMemoryBytes.toFloat() }
                    val cpuDeltas = trendSamples.zipWithNext { a, b ->
                        (b.processCpuTimeMs - a.processCpuTimeMs).coerceAtLeast(0L).toFloat()
                    }
                    val rxs = trendSamples.map { it.trafficRxBytes?.toFloat() }
                    val txs = trendSamples.map { it.trafficTxBytes?.toFloat() }
                    val restarts = trendSamples.map { it.restartCount.toFloat() }
                    Text(
                        text = "Memory & CPU (cumulative process CPU delta per sample)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    PerfAreaChart(
                        height = 118.dp,
                        series = listOf(
                            PerfSeries(
                                label = "Process RAM",
                                color = WifiAccent,
                                values = mems,
                                filled = true
                            ),
                            PerfSeries(
                                label = "CPU delta",
                                color = EmeraldPrimary,
                                values = cpuDeltas
                            )
                        )
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Traffic & restarts (restarts from watchdog recoveries)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    PerfAreaChart(
                        height = 118.dp,
                        series = listOf(
                            PerfSeries(
                                label = "RX bytes",
                                color = EmeraldPrimary,
                                values = rxs,
                                filled = true
                            ),
                            PerfSeries(
                                label = "TX bytes",
                                color = WifiAccent,
                                values = txs
                            ),
                            PerfSeries(
                                label = "Restarts",
                                color = WarningAmber,
                                values = restarts
                            )
                        )
                    )
                }
            }
        }

        // 4. Hardware & Runtime Spec Card
        FrostedSurface(
            shape = RoundedCornerShape(22.dp),
            borderAccent = MaterialTheme.colorScheme.primary.copy(alpha = 0.50f),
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

    val process = deviceInfo.processMemoryBytes.coerceAtLeast(1L).toFloat()
    val javaFrac = (deviceInfo.javaHeapUsedBytes / process).coerceIn(0f, 1f)
    val nativeFrac = (deviceInfo.nativeHeapUsedBytes / process).coerceIn(0f, (1f - javaFrac).coerceAtLeast(0f))
    val otherFrac = (1f - javaFrac - nativeFrac).coerceAtLeast(0f)
    val sysUsedFrac: Float? = if (deviceInfo.memoryInfoAvailable) {
        val sysTotal = deviceInfo.totalRamBytes.coerceAtLeast(1L).toFloat()
        ((deviceInfo.totalRamBytes - deviceInfo.availableRamBytes).coerceAtLeast(0L) / sysTotal).coerceIn(0f, 1f)
    } else null

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        PerfStackedBar(
            segments = listOf(
                PerfSegment("Java", javaFrac, javaColor),
                PerfSegment("Native", nativeFrac, nativeColor),
                PerfSegment("Other", otherFrac, otherColor)
            ),
            barHeight = 18.dp
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ChartLegendItem("Java ${formatBytes(deviceInfo.javaHeapUsedBytes)}", javaColor)
            ChartLegendItem("Native ${formatBytes(deviceInfo.nativeHeapUsedBytes)}", nativeColor)
            ChartLegendItem("Other", otherColor)
        }
        PerfMeterBar(
            label = "System RAM in use",
            valueText = sysUsedFrac?.let { "${(it * 100).toInt()}%" } ?: "Unavailable",
            fraction = sysUsedFrac,
            accent = perfLoadColor(sysUsedFrac)
        )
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
    val mems = samples.map { it.processMemoryBytes.toFloat() }
    val minM = mems.minOrNull() ?: 0f
    val maxM = mems.maxOrNull() ?: 1f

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
        PerfAreaChart(
            height = 118.dp,
            series = listOf(
                PerfSeries(
                    label = "CPU delta",
                    color = EmeraldPrimary,
                    values = cpuDeltas,
                    min = 0f,
                    max = maxCpu,
                    filled = true
                ),
                PerfSeries(
                    label = "Process RAM",
                    color = WifiAccent,
                    values = mems,
                    min = minM,
                    max = (maxM).coerceAtLeast(minM + 1024f)
                )
            )
        )
    }
}

internal data class RuntimeStatusEntry(
    val number: Int,
    val id: LiveServiceId,
    val label: String,
    val status: String,
    val accent: Color,
    val actionLabel: String? = null
)

@Composable
internal fun buildRuntimeStatusEntries(uiState: FirewallUiState, compact: Boolean = false): List<RuntimeStatusEntry> {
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
            id = LiveServiceId.VPN_SERVICE,
            label = if (compact) "VPN" else "VPN service",
            status = if (vpnRunning) "Running" else "Stopped",
            accent = if (vpnRunning) EmeraldPrimary else BlockedRed,
            actionLabel = if (vpnRunning) "Manage" else "Connect"
        ),
        RuntimeStatusEntry(
            number = 2,
            id = LiveServiceId.FIREWALL,
            label = "Firewall",
            status = if (fwEnabled) "Enabled" else "Disabled",
            accent = if (fwEnabled) EmeraldPrimary else MaterialTheme.colorScheme.outline,
            actionLabel = if (fwEnabled) "Pause" else "Enable"
        ),
        RuntimeStatusEntry(
            number = 3,
            id = LiveServiceId.NETWORK_MONITOR,
            label = if (compact) "Network" else "Network monitoring",
            status = if (monRunning) "Running" else "Stopped",
            accent = if (monRunning) EmeraldPrimary else BlockedRed
        ),
        RuntimeStatusEntry(
            number = 4,
            id = LiveServiceId.HOTSPOT,
            label = if (compact) "Hotspot" else "Hotspot proxy",
            status = if (hsRunning) "Running" else "Stopped",
            accent = if (hsRunning) EmeraldPrimary else BlockedRed
        ),
        RuntimeStatusEntry(
            number = 5,
            id = LiveServiceId.DNS,
            label = if (compact) "DNS" else "DNS protection",
            status = if (compact) { if (dohEnabled) "DoH on" else "DoH off" } else if (dohEnabled) "DoH enabled" else "Standard",
            accent = if (dohEnabled) EmeraldPrimary else WarningAmber,
            actionLabel = "Configure"
        ),
        RuntimeStatusEntry(
            number = 6,
            id = LiveServiceId.DPI,
            label = if (compact) "DPI" else "DPI engine",
            status = if (compact) { if (dpiActive) "On" else "Off" } else dpiMode,
            accent = if (dpiActive) WifiAccent else MaterialTheme.colorScheme.outline,
            actionLabel = "Configure"
        ),
        RuntimeStatusEntry(
            number = 7,
            id = LiveServiceId.NETWORK_MONITOR,
            label = if (compact) "Conn mon" else "Connection monitoring",
            status = if (connSupported) "Supported" else "Unsupported",
            accent = if (connSupported) EmeraldPrimary else BlockedRed
        ),
        RuntimeStatusEntry(
            number = 8,
            id = LiveServiceId.AUTOMATION,
            label = if (compact) "Tracked" else "Active monitoring tasks",
            status = if (compact) "${uiState.allManagedApps.size} apps" else "${uiState.allManagedApps.size} apps tracked",
            accent = WifiAccent
        )
    )
}
