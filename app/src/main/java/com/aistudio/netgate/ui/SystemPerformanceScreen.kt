package com.aistudio.netgate.ui

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.aistudio.netgate.ui.FirewallUiState
import com.aistudio.netgate.system.SystemPerformanceMonitor
import com.aistudio.netgate.ui.components.FrostedSurface

@Composable
fun SystemPerformanceContent(
    uiState: FirewallUiState,
    onOpenSelfTest: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val monitor = remember { SystemPerformanceMonitor(context) }
    val state by monitor.state.collectAsState()

    DisposableEffect(monitor) {
        monitor.start()
        onDispose { monitor.destroy() }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        SectionTitle("Device Overview")
        FrostedSurface(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                val d = state.deviceInfo
                if (d == null) {
                    Text("Loading…", style = MaterialTheme.typography.bodyMedium)
                } else {
                    InfoRow("Manufacturer", d.manufacturer)
                    InfoRow("Model", d.model)
                    InfoRow("Android", "${d.androidVersion} (API ${d.apiLevel})")
                    InfoRow("Kernel", d.kernelVersion ?: "Unavailable")
                    InfoRow("App version", "${d.appVersion} (${d.appVersionCode})")
                    InfoRow("Device uptime", formatDuration(d.uptimeMs))
                    InfoRow("Total RAM", formatBytes(d.totalRamBytes))
                    InfoRow("Available RAM", formatBytes(d.availableRamBytes))
                    InfoRow("NetGate process memory", formatBytes(d.processMemoryBytes))
                    InfoRow("Java heap used", formatBytes(d.javaHeapUsedBytes))
                    InfoRow("Native heap used", formatBytes(d.nativeHeapUsedBytes))
                    InfoRow("Process CPU time", "${d.processCpuTimeMs} ms")
                    InfoRow("App threads", "${d.threadCount}")
                    InfoRow("Open file descriptors", "${d.openFileDescriptorCount}")
                    InfoRow("App uptime", formatDuration(d.appUptimeMs))
                }
            }
        }

        SectionTitle("Battery Monitor")
        FrostedSurface(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                val b = state.battery
                InfoRow("Battery", b.levelPercent?.let { "$it%" } ?: "Unavailable")
                InfoRow("Temperature", b.temperatureCelsius?.let { String.format("%.1f °C", it) } ?: "Unavailable")
                InfoRow("Voltage", b.voltageMv?.let { "$it mV" } ?: "Unavailable")
                InfoRow("Status", b.chargingStatus)
                InfoRow("Charging source", b.chargingSource ?: "Unavailable")
                InfoRow("Health", b.health ?: "Unavailable")
                InfoRow("Technology", b.technology ?: "Unavailable")
                InfoRow("Current", b.currentMa?.let { "$it mA" } ?: "Unavailable")
                InfoRow("Current (avg)", b.currentAvgMa?.let { "$it mA" } ?: "Unavailable")
                InfoRow(
                    "Estimated power draw",
                    if (b.currentMa != null && b.voltageMv != null) {
                        String.format("%.0f mW (estimate)", (b.currentMa * b.voltageMv) / 1000f)
                    } else "Unavailable"
                )
                Text(
                    "Per-app battery mAh attribution is controlled by Android; only system-level current/voltage estimates are available.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    "Battery temperature is the battery sensor reading only, not CPU/GPU/SoC temperature.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        SectionTitle("Device Thermal Monitor")
        FrostedSurface(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                val t = state.thermal
                InfoRow("Thermal status", t.statusLabel)
                InfoRow(
                    "Thermal headroom",
                    t.headroom?.let { String.format("%.2f", it) } ?: "Unavailable"
                )
                InfoRow("CPU temperature (device-reported)", t.cpuTemperatureCelsius?.let { String.format("%.1f °C", it) } ?: "Unavailable")
                InfoRow("GPU temperature (device-reported)", t.gpuTemperatureCelsius?.let { String.format("%.1f °C", it) } ?: "Unavailable")
                InfoRow("Skin (surface) temperature (device-reported)", t.skinTemperatureCelsius?.let { String.format("%.1f °C", it) } ?: "Unavailable")
                Text(
                    "Skin temperature is the device's surface/skin thermal sensor (not battery temperature). CPU/GPU/skin readings are best-effort from device thermal zones and may be unavailable; thermal headroom is not a temperature in °C.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        SectionTitle("Performance Monitor")
        FrostedSurface(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                val d = state.deviceInfo
                InfoRow("NetGate process memory", d?.let { formatBytes(it.processMemoryBytes) } ?: "Unavailable")
                InfoRow("Java heap used", d?.let { formatBytes(it.javaHeapUsedBytes) } ?: "Unavailable")
                InfoRow("Native heap used", d?.let { formatBytes(it.nativeHeapUsedBytes) } ?: "Unavailable")
                InfoRow("Available system RAM", d?.let { formatBytes(it.availableRamBytes) } ?: "Unavailable")
                InfoRow("Process CPU time", d?.let { "${it.processCpuTimeMs} ms (estimate)" } ?: "Unavailable")
                InfoRow("Application uptime", d?.let { formatDuration(it.appUptimeMs) } ?: "Unavailable")
                InfoRow("Device uptime", d?.let { formatDuration(it.uptimeMs) } ?: "Unavailable")
            }
        }

        SectionTitle("NetGate Runtime Status")
        FrostedSurface(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                InfoRow("VPN service", if (uiState.vpnRuntimeState.isServiceRunning) "Running" else "Stopped")
                InfoRow("Firewall", if (uiState.preferences.isFirewallEnabled) "Enabled" else "Disabled")
                InfoRow("Network monitoring", if (uiState.liveTelemetry.isMonitorServiceRunning) "Running" else "Stopped")
                InfoRow("Hotspot proxy", if (uiState.hotspotProxyState.isProxyRunning) "Running" else "Stopped")
                InfoRow("DNS protection", if (uiState.preferences.useDohUpstream) "DoH enabled" else "Standard")
                InfoRow("DPI engine", uiState.preferences.dpiBypassMode.name)
                InfoRow("Connection monitoring", if (uiState.liveTelemetry.isTrafficStatsSupported) "Supported" else "Unsupported")
                InfoRow("Active monitoring tasks", "${uiState.allManagedApps.size} apps tracked")
            }
        }

        SectionTitle("Network & Protection Statistics")
        FrostedSurface(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                val t = uiState.liveTelemetry
                InfoRow("Download", formatSpeed(t.downloadBytesPerSec))
                InfoRow("Upload", formatSpeed(t.uploadBytesPerSec))
                InfoRow("Session RX", formatBytes(t.sessionRxBytes))
                InfoRow("Session TX", formatBytes(t.sessionTxBytes))
                InfoRow("Today Wi-Fi", formatBytes(t.todayWifiBytes))
                InfoRow("Today mobile", formatBytes(t.todayMobileBytes))
                val v = uiState.vpnRuntimeState
                InfoRow("Active network", t.activeNetworkType.name)
                InfoRow("DNS requests (allowed/blocked)", "${v.allowedDnsQueriesCount} / ${v.blockedDnsQueriesCount}")
                InfoRow("DNS cache (recent)", "${uiState.vpnRuntimeState.recentDnsLogs.size} entries")
                InfoRow("Ads blocked", "${v.blockedAdsCount}")
                InfoRow("Proxy requests (allowed/blocked)", "${v.allowedProxyRequestsCount} / ${v.blockedProxyRequestsCount}")
                InfoRow("Blocked packets", "${v.blockedPacketsCount}")
                InfoRow("DPI bypassed connections", "${v.dpiBypassedConnectionsCount}")
                InfoRow("DPI autopilot learned", "${v.dpiAutopilotLearnedCount}")
                InfoRow("QUIC stripped", "${v.quicStrippedCount}")
                InfoRow("Anti-DNS-poison blocked", "${v.antiDnsPoisonBlockedCount}")
                InfoRow("Hotspot clients", "${uiState.hotspotProxyState.clients.size}")
                InfoRow("Hotspot relayed", formatBytes(uiState.hotspotProxyState.totalRelayedBytes))
            }
        }

        SectionTitle("Optimization & Efficiency")
        FrostedSurface(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                InfoRow("Low power mode", if (uiState.preferences.lowPowerMode) "On" else "Off")
                InfoRow("Deep monitor", if (uiState.preferences.isDeepMonitorEnabled) "On" else "Off")
                InfoRow("Adaptive monitoring", "Active")
                InfoRow("Background monitoring", "Active")
                Text(
                    "Benchmark results are labeled separately from device measurements; no specific battery savings are claimed.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        SectionTitle("History (session)")
        FrostedSurface(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (state.history.isEmpty()) {
                    Text("No samples yet.", style = MaterialTheme.typography.bodyMedium)
                } else {
                    val samples = state.history.takeLast(30)
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(80.dp)
                            .padding(vertical = 4.dp)
                    ) {
                        val w = size.width
                        val h = size.height
                        val n = samples.size.coerceAtLeast(1)
                        val barWidth = w / n
                        samples.forEachIndexed { i, s ->
                            val pct = (s.batteryPercent ?: 0).coerceIn(0, 100) / 100f
                            val barH = h * pct
                            drawRect(
                                color = Color(0xFF4CAF50),
                                topLeft = androidx.compose.ui.geometry.Offset(i * barWidth + 1f, h - barH),
                                size = androidx.compose.ui.geometry.Size((barWidth - 2f).coerceAtLeast(1f), barH.coerceAtLeast(1f))
                            )
                        }
                    }
                    Text(
                        "Battery % over last ${samples.size} samples (green).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    samples.takeLast(5).forEach { s ->
                        Text(
                            "${formatTime(s.timestampMs)} • batt ${s.batteryPercent ?: "?"}% • ${s.batteryTempC?.let { String.format("%.1f", it) } ?: "?"}°C • mem ${formatBytes(s.processMemoryBytes)}",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Button(onClick = { monitor.clearHistory() }) { Text("Clear history") }
            }
        }

        SectionTitle("Battery Usage")
        FrostedSurface(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    "Android controls detailed per-app battery attribution. NetGate cannot read exact mAh consumption.",
                    style = MaterialTheme.typography.bodyMedium
                )
                Button(onClick = {
                    val intent = try {
                        Intent(Intent.ACTION_POWER_USAGE_SUMMARY)
                    } catch (_: Exception) {
                        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                            data = Uri.parse("package:${context.packageName}")
                        }
                    }
                    try { context.startActivity(intent) } catch (_: Exception) { }
                }) {
                    Text("Open battery usage settings")
                }
            }
        }

        SectionTitle("Diagnostics & Self-Test")
        FrostedSurface(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    "Run NetGate's built-in self-test to verify firewall, DNS, DPI, service, and adaptive performance management.",
                    style = MaterialTheme.typography.bodyMedium
                )
                Button(onClick = onOpenSelfTest) { Text("Open self-test") }
            }
        }

        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(top = 4.dp)
    )
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
    }
}

private fun formatDuration(ms: Long): String {
    val s = ms / 1000
    val h = s / 3600
    val m = (s % 3600) / 60
    val sec = s % 60
    return if (h > 0) "${h}h ${m}m" else if (m > 0) "${m}m ${sec}s" else "${sec}s"
}

private fun formatBytes(bytes: Long): String {
    if (bytes <= 0) return "0 B"
    val kb = 1024.0
    val mb = kb * 1024.0
    val gb = mb * 1024.0
    return when {
        bytes >= gb -> String.format("%.2f GB", bytes / gb)
        bytes >= mb -> String.format("%.1f MB", bytes / mb)
        bytes >= kb -> String.format("%.0f KB", bytes / kb)
        else -> "$bytes B"
    }
}

private fun formatSpeed(bytesPerSec: Long): String {
    if (bytesPerSec <= 0) return "0 B/s"
    val kb = 1024.0
    val mb = kb * 1024.0
    return when {
        bytesPerSec >= mb -> String.format("%.2f MB/s", bytesPerSec / mb)
        bytesPerSec >= kb -> String.format("%.1f KB/s", bytesPerSec / kb)
        else -> "$bytesPerSec B/s"
    }
}

private fun formatTime(ms: Long): String {
    val d = java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.US)
    return d.format(java.util.Date(ms))
}
