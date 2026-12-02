package com.aistudio.netgate.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.MiscellaneousServices
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Router
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.aistudio.netgate.system.SystemHistorySample
import com.aistudio.netgate.system.SystemPerformanceState
import com.aistudio.netgate.system.ThermalMetrics
import com.aistudio.netgate.ui.FirewallUiState
import com.aistudio.netgate.ui.ConnectivityDiagnosticsViewModel
import com.aistudio.netgate.ui.PingViewModel
import com.aistudio.netgate.ui.PortCheckerViewModel
import com.aistudio.netgate.ui.TracerouteViewModel
import com.aistudio.netgate.ui.theme.BlockedRed
import com.aistudio.netgate.ui.theme.DataAccent
import com.aistudio.netgate.ui.theme.EmeraldPrimary
import com.aistudio.netgate.ui.theme.WarningAmber
import com.aistudio.netgate.ui.theme.WifiAccent
import java.util.Locale

@Composable
internal fun ServicesTabContent(
    uiState: FirewallUiState,
    onRequestEnableFirewall: () -> Unit,
    onDisableFirewall: () -> Unit,
    onOpenDnsProtection: () -> Unit,
    onOpenVpnHub: () -> Unit,
    onOpenSniDpi: () -> Unit,
    onToggleLowPowerMode: (Boolean) -> Unit,
    onToggleDeepMonitor: (Boolean) -> Unit,
    onClearHistory: () -> Unit,
    onOpenSelfTest: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val runtimeRows = buildRuntimeStatusEntries(uiState)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("sysperf_services_content"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. NetGate Runtime Status Matrix (All 8 Rows)
        FrostedSurface(
            shape = RoundedCornerShape(22.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("sysperf_runtime_matrix_card")
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                SysPerfCardHeader(
                    title = "NetGate Runtime Status Matrix",
                    subtitle = "Background engines, tunnel & active protection tasks",
                    icon = Icons.Rounded.MiscellaneousServices,
                    accent = EmeraldPrimary
                )

                Spacer(modifier = Modifier.height(4.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Service",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1.3f)
                    )
                    Text(
                        text = "Status",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "Action",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                HorizontalDivider(
                    thickness = 0.75.dp,
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                )

                runtimeRows.forEachIndexed { idx, row ->
                    val onRowAction: (() -> Unit)? = when (row.number) {
                        1 -> onOpenVpnHub
                        2 -> if (uiState.preferences.isFirewallEnabled) onDisableFirewall else onRequestEnableFirewall
                        5 -> onOpenDnsProtection
                        6 -> onOpenSniDpi
                        else -> null
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "${row.number}. ${row.label}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1.3f)
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(row.accent)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = row.status,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (row.actionLabel != null && onRowAction != null) {
                            FilledTonalButton(
                                onClick = onRowAction,
                                shape = CircleShape,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 40.dp)
                                    .testTag("sysperf_service_action_${row.number}")
                            ) {
                                Text(
                                    text = row.actionLabel,
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1
                                )
                            }
                        } else {
                            Spacer(modifier = Modifier.width(8.dp))
                        }
                    }
                    if (idx < runtimeRows.lastIndex) {
                        HorizontalDivider(
                            thickness = 0.5.dp,
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.40f)
                        )
                    }
                }
            }
        }

        // 2. Optimization & Efficiency Card
        FrostedSurface(
            shape = RoundedCornerShape(22.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("sysperf_optimization_card")
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SysPerfCardHeader(
                    title = "Optimization & Efficiency",
                    subtitle = "Adaptive telemetry pacing & power profile",
                    icon = Icons.Rounded.Bolt,
                    accent = WarningAmber
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(
                            text = "Low power mode",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (uiState.preferences.lowPowerMode) "On" else "Off",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (uiState.preferences.lowPowerMode) EmeraldPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = uiState.preferences.lowPowerMode,
                        onCheckedChange = onToggleLowPowerMode,
                        modifier = Modifier.testTag("sysperf_low_power_switch")
                    )
                }

                HorizontalDivider(
                    thickness = 0.5.dp,
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(
                            text = "Deep monitor",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (uiState.preferences.isDeepMonitorEnabled) "On" else "Off",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (uiState.preferences.isDeepMonitorEnabled) EmeraldPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = uiState.preferences.isDeepMonitorEnabled,
                        onCheckedChange = onToggleDeepMonitor,
                        modifier = Modifier.testTag("sysperf_deep_monitor_switch")
                    )
                }

                HorizontalDivider(
                    thickness = 0.5.dp,
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                )

                SysPerfInfoRow(
                    label = "Adaptive monitoring",
                    value = "Active",
                    valueColor = EmeraldPrimary,
                    showDivider = true
                )
                SysPerfInfoRow(
                    label = "Background monitoring",
                    value = "Active",
                    valueColor = EmeraldPrimary
                )

                SysPerfNoteText("Benchmark results are labeled separately from device measurements; no specific battery savings are claimed.")
            }
        }

        // 3. Solid Yellow Diagnostics & Self-Test + Secondary Actions
        DiagnosticsSelfTestActionButton(
            onClick = onOpenSelfTest,
            modifier = Modifier.fillMaxWidth(),
            testTag = "sysperf_services_self_test_button"
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = onClearHistory,
                shape = CircleShape,
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("sysperf_services_clear_history_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.DeleteSweep,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Clear history", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            BatteryUsageSettingsButton(
                context = context,
                label = "Battery Usage",
                modifier = Modifier.weight(1f),
                testTag = "sysperf_services_battery_usage_button"
            )
        }
    }
}

@Composable
internal fun ThermalsTabContent(
    perfState: SystemPerformanceState,
    onClearHistory: () -> Unit,
    onOpenSelfTest: () -> Unit,
    modifier: Modifier = Modifier
) {
    val thermal = perfState.thermal
    val thermalAccent = when (thermal.status) {
        0 -> EmeraldPrimary
        1, 2 -> WarningAmber
        in 3..6 -> BlockedRed
        else -> MaterialTheme.colorScheme.outline
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("sysperf_thermals_content"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Device Thermal Monitor Card
        FrostedSurface(
            shape = RoundedCornerShape(22.dp),
            borderAccent = if (thermal.status >= 2) thermalAccent.copy(alpha = 0.45f) else null,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("sysperf_thermal_monitor_card")
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SysPerfCardHeader(
                    title = "Device Thermal Monitor",
                    subtitle = "Hardware thermal zones & headroom",
                    icon = Icons.Rounded.Thermostat,
                    accent = thermalAccent,
                    trailing = {
                        SysPerfStatusPill(
                            label = thermal.statusLabel,
                            accent = thermalAccent
                        )
                    }
                )

                ThermalHistoryMultiLineChart(
                    samples = perfState.history,
                    thermal = thermal
                )

                ThermalZoneMeters(thermal = thermal)

                SysPerfInfoRow("Thermal status", thermal.statusLabel, valueColor = thermalAccent, showDivider = true)
                SysPerfInfoRow(
                    "Thermal headroom",
                    thermal.headroom?.let { String.format(Locale.US, "%.2f", it) } ?: "Unavailable",
                    showDivider = true
                )
                SysPerfInfoRow(
                    "CPU temperature (device-reported)",
                    thermal.cpuTemperatureCelsius?.let { String.format(Locale.US, "%.1f °C", it) } ?: "Unavailable",
                    showDivider = true
                )
                SysPerfInfoRow(
                    "GPU temperature (device-reported)",
                    thermal.gpuTemperatureCelsius?.let { String.format(Locale.US, "%.1f °C", it) } ?: "Unavailable",
                    showDivider = true
                )
                SysPerfInfoRow(
                    "Skin (surface) temperature (device-reported)",
                    thermal.skinTemperatureCelsius?.let { String.format(Locale.US, "%.1f °C", it) } ?: "Unavailable"
                )

                SysPerfNoteText("Skin temperature is the device's surface/skin thermal sensor (not battery temperature). CPU/GPU/skin readings are best-effort from device thermal zones and may be unavailable; thermal headroom is not a temperature in °C.")
            }
        }

        // 2. History Timeline Card
        BatteryAndMultiMetricHistoryCard(
            samples = perfState.history,
            onClearHistory = onClearHistory,
            onOpenSelfTest = onOpenSelfTest,
            title = "History Timeline",
            testTagPrefix = "sysperf_thermals_history"
        )
    }
}

@Composable
private fun ThermalHistoryMultiLineChart(
    samples: List<SystemHistorySample>,
    thermal: ThermalMetrics
) {
    val last30 = samples.takeLast(30)
    val allTemps = last30.flatMap { listOfNotNull(it.cpuTempC, it.gpuTempC, it.skinTempC, it.batteryTempC) }

    if (last30.size < 2 || allTemps.isEmpty()) {
        SysPerfNoteText(
            "Collecting thermal sensor samples… Current: CPU ${
                thermal.cpuTemperatureCelsius?.let { String.format(Locale.US, "%.1f°C", it) } ?: "Unavailable"
            }, GPU ${
                thermal.gpuTemperatureCelsius?.let { String.format(Locale.US, "%.1f°C", it) } ?: "Unavailable"
            }, Skin ${
                thermal.skinTemperatureCelsius?.let { String.format(Locale.US, "%.1f°C", it) } ?: "Unavailable"
            }."
        )
        return
    }

    val minT = (allTemps.min() - 4f).coerceAtLeast(15f)
    val maxT = (allTemps.max() + 4f).coerceAtLeast(minT + 10f)
    val rangeT = (maxT - minT).coerceAtLeast(1f)
    val cpuColor = BlockedRed
    val gpuColor = WarningAmber
    val skinColor = WifiAccent
    val battColor = EmeraldPrimary
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = String.format(Locale.US, "%.0f°C – %.0f°C range", minT, maxT),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "Last ${last30.size} samples",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(100.dp)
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
            val stepX = w / (last30.size - 1).coerceAtLeast(1)

            fun plotTempSeries(extractor: (SystemHistorySample) -> Float?, color: Color) {
                val path = Path()
                var started = false
                last30.forEachIndexed { idx, s ->
                    val v = extractor(s)
                    if (v != null) {
                        val x = idx * stepX
                        val norm = ((v - minT) / rangeT).coerceIn(0f, 1f)
                        val y = h - norm * (h - 10f) - 5f
                        if (!started) {
                            path.moveTo(x, y)
                            started = true
                        } else {
                            path.lineTo(x, y)
                        }
                    }
                }
                if (started) {
                    drawPath(
                        path = path,
                        color = color,
                        style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                }
            }

            plotTempSeries({ it.cpuTempC }, cpuColor)
            plotTempSeries({ it.gpuTempC }, gpuColor)
            plotTempSeries({ it.skinTempC }, skinColor)
            plotTempSeries({ it.batteryTempC }, battColor)
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            ChartLegendItem("CPU", cpuColor)
            ChartLegendItem("GPU", gpuColor)
            ChartLegendItem("Skin", skinColor)
            ChartLegendItem("Battery", battColor)
        }
    }
}

@Composable
private fun ThermalZoneMeters(thermal: ThermalMetrics) {
    val meters = listOf(
        Triple("CPU", thermal.cpuTemperatureCelsius, BlockedRed),
        Triple("GPU", thermal.gpuTemperatureCelsius, WarningAmber),
        Triple("Skin", thermal.skinTemperatureCelsius, WifiAccent)
    )
    val track = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        meters.forEach { (label, temp, accent) ->
            val frac = if (temp != null) (temp / 95f).coerceIn(0.05f, 1f) else 0f
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.width(36.dp)
                )
                Canvas(
                    modifier = Modifier
                        .weight(1f)
                        .height(8.dp)
                ) {
                    drawRoundRect(color = track, size = size, cornerRadius = CornerRadius(4f, 4f))
                    if (frac > 0f) {
                        drawRoundRect(
                            color = accent,
                            size = Size(size.width * frac, size.height),
                            cornerRadius = CornerRadius(4f, 4f)
                        )
                    }
                }
                Text(
                    text = temp?.let { String.format(Locale.US, "%.1f°C", it) } ?: "—",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.width(48.dp)
                )
            }
        }
    }
}

@Composable
internal fun NetworkStatsTabContent(
    uiState: FirewallUiState,
    onOpenSelfTest: () -> Unit,
    onResetNetworkStats: () -> Unit,
    modifier: Modifier = Modifier
) {
    val t = uiState.liveTelemetry
    val v = uiState.vpnRuntimeState
    val hs = uiState.hotspotProxyState
    val tracerouteViewModel: TracerouteViewModel = viewModel()
    val portCheckerViewModel: PortCheckerViewModel = viewModel()
    val pingViewModel: PingViewModel = viewModel()
    val connectivityDiagnosticsViewModel: ConnectivityDiagnosticsViewModel = viewModel()

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("sysperf_network_content"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        FrostedSurface(
            shape = RoundedCornerShape(22.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("sysperf_network_stats_card")
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                SysPerfCardHeader(
                    title = "Network & Protection Statistics",
                    subtitle = "Live speed, DNS, ad filter, DPI & hotspot counters",
                    icon = Icons.Rounded.Router,
                    accent = WifiAccent
                )
                Spacer(modifier = Modifier.height(6.dp))

                SysPerfInfoRow("Download", formatSpeed(t.downloadBytesPerSec), valueColor = WifiAccent, showDivider = true)
                SysPerfInfoRow("Upload", formatSpeed(t.uploadBytesPerSec), valueColor = DataAccent, showDivider = true)
                SysPerfInfoRow("Session RX", formatBytes(t.sessionRxBytes), showDivider = true)
                SysPerfInfoRow("Session TX", formatBytes(t.sessionTxBytes), showDivider = true)
                SysPerfInfoRow("Today Wi-Fi", formatBytes(t.todayWifiBytes), showDivider = true)
                SysPerfInfoRow("Today mobile", formatBytes(t.todayMobileBytes), showDivider = true)
                SysPerfInfoRow("Active network", t.activeNetworkType.name, valueColor = EmeraldPrimary, showDivider = true)
                SysPerfInfoRow("DNS requests (allowed/blocked)", "${v.allowedDnsQueriesCount} / ${v.blockedDnsQueriesCount}", showDivider = true)
                SysPerfInfoRow("DNS cache (recent)", "${v.recentDnsLogs.size} entries", showDivider = true)
                SysPerfInfoRow("Ads blocked", "${v.blockedAdsCount}", showDivider = true)
                SysPerfInfoRow("Proxy requests (allowed/blocked)", "${v.allowedProxyRequestsCount} / ${v.blockedProxyRequestsCount}", showDivider = true)
                SysPerfInfoRow("Blocked packets", "${v.blockedPacketsCount}", showDivider = true)
                SysPerfInfoRow("DPI bypassed connections", "${v.dpiBypassedConnectionsCount}", showDivider = true)
                SysPerfInfoRow("DPI autopilot learned", "${v.dpiAutopilotLearnedCount}", showDivider = true)
                SysPerfInfoRow("QUIC stripped", "${v.quicStrippedCount}", showDivider = true)
                SysPerfInfoRow("Anti-DNS-poison blocked", "${v.antiDnsPoisonBlockedCount}", showDivider = true)
                SysPerfInfoRow("Hotspot clients", "${hs.clients.size}", showDivider = true)
                SysPerfInfoRow("Hotspot relayed", formatBytes(hs.totalRelayedBytes))
            }
        }

        DiagnosticsSelfTestActionButton(
            onClick = onOpenSelfTest,
            modifier = Modifier.fillMaxWidth(),
            testTag = "sysperf_network_self_test_button"
        )

        TracerouteCard(viewModel = tracerouteViewModel)

        PingCard(viewModel = pingViewModel)

        ConnectivityDiagnosticsCard(viewModel = connectivityDiagnosticsViewModel)

        PortCheckerCard(viewModel = portCheckerViewModel)

        OutlinedButton(
            onClick = onResetNetworkStats,
            shape = CircleShape,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 48.dp)
                .testTag("sysperf_reset_network_stats_button")
        ) {
            Icon(
                imageVector = Icons.Rounded.RestartAlt,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "Reset Network Stats",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}
