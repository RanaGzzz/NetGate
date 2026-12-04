package com.aistudio.netgate.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aistudio.netgate.data.model.AdvancedPreferencesState
import com.aistudio.netgate.health.HealthAction
import com.aistudio.netgate.service.LiveServiceId
import com.aistudio.netgate.health.HealthCheckCollector
import com.aistudio.netgate.health.HealthReport
import com.aistudio.netgate.health.HealthSummaryHolder
import com.aistudio.netgate.service.ServiceEventLog
import com.aistudio.netgate.system.CpuEstimate
import com.aistudio.netgate.system.NetGateResourceSnapshot
import com.aistudio.netgate.system.ResourceWarningInput
import com.aistudio.netgate.system.ResourceWarningPolicy
import com.aistudio.netgate.system.SystemHistorySample
import com.aistudio.netgate.system.SystemPerformanceState
import com.aistudio.netgate.system.ThermalMetrics
import com.aistudio.netgate.ui.FirewallUiState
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
    advancedPreferences: AdvancedPreferencesState = AdvancedPreferencesState(),
    onHealthAction: (HealthAction) -> Unit = {},
    perfState: SystemPerformanceState = SystemPerformanceState(),
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val runtimeRows = buildRuntimeStatusEntries(uiState)
    val eventCounters by ServiceEventLog.counters.collectAsStateWithLifecycle()
    val cpuEstimatePercent = remember(perfState.history) { CpuEstimate.percent(perfState.history) }
    val cpuWindowMs = remember(perfState.history) { CpuEstimate.windowMs(perfState.history) }
    val resourceSnapshot = remember(perfState.deviceInfo, cpuEstimatePercent, cpuWindowMs) {
        NetGateResourceSnapshot(
            processMemoryBytes = perfState.deviceInfo?.processMemoryBytes ?: 0L,
            cpuEstimatePercent = cpuEstimatePercent,
            cpuWindowMs = cpuWindowMs,
            threadCount = perfState.deviceInfo?.threadCount ?: 0,
            openFileDescriptorCount = perfState.deviceInfo?.openFileDescriptorCount ?: 0
        )
    }
    val resourceWarnings = remember(resourceSnapshot, eventCounters) {
        ResourceWarningPolicy.evaluate(
            ResourceWarningInput(
                processMemoryBytes = resourceSnapshot.processMemoryBytes,
                cpuEstimatePercent = resourceSnapshot.cpuEstimatePercent,
                openFileDescriptorCount = resourceSnapshot.openFileDescriptorCount,
                recoveries = eventCounters.recoveries
            )
        )
    }
    var healthRecheckTick by remember { mutableIntStateOf(0) }
    // Only re-evaluate when an input the policy reads changes: the runtime counters update on every
    // DNS query, and re-opening the database for each of those would be wasteful.
    val healthVpn = uiState.vpnRuntimeState
    val healthGuard = uiState.vpnGuardState.runtimeState
    val healthHotspot = uiState.hotspotProxyState
    val healthPrefs = uiState.preferences
    val dnsObserved = healthVpn.allowedDnsQueriesCount + healthVpn.blockedDnsQueriesCount > 0L
    var detailServiceId by rememberSaveable { mutableStateOf<String?>(null) }
    val healthReport by produceState<HealthReport?>(
        initialValue = null,
        healthRecheckTick,
        healthVpn.isServiceRunning,
        healthVpn.isTunnelActive,
        healthVpn.tunnelError,
        healthVpn.loadedAdDomainsCount,
        healthVpn.isHttpsProxyActive,
        dnsObserved,
        healthGuard.connectionState,
        healthGuard.pausedLocalFirewallForVpn,
        healthGuard.errorMessage,
        healthHotspot.isProxyRunning,
        healthHotspot.errorMessage,
        healthPrefs.isFirewallEnabled,
        healthPrefs.websiteFilterMode,
        healthPrefs.isAdBlockerEnabled,
        healthPrefs.useDohUpstream,
        healthPrefs.dpiBypassMode,
        healthPrefs.hotspotProxyEnabled,
        healthPrefs.globalWifiTimerExpiresAtMillis,
        healthPrefs.globalWifiBlocked,
        healthPrefs.wifiProfileLockSsid,
        healthPrefs.wifiProfiles,
        healthPrefs.autoBlockWifiOnWifiEnabled,
        healthPrefs.wifiAutomationLockActive,
        healthPrefs.isDeepMonitorEnabled,
        advancedPreferences.killSwitchEnabled,
        advancedPreferences.killSwitchEngaged
    ) {
        value = HealthCheckCollector(context).collect(uiState, advancedPreferences)
    }
    androidx.compose.runtime.LaunchedEffect(healthReport) { HealthSummaryHolder.update(healthReport) }
    val healthyCount = runtimeRows.count { it.accent == EmeraldPrimary || it.accent == WifiAccent }
    val matrixAccent = when {
        healthyCount == runtimeRows.size -> EmeraldPrimary
        healthyCount >= runtimeRows.size - 2 -> WarningAmber
        else -> BlockedRed
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("sysperf_services_content"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 0. NetGate Health (positive runtime signals only)
        HealthCheckCard(
            report = healthReport,
            onRecheck = { healthRecheckTick++ },
            onAction = onHealthAction
        )

        // 0b. Unusually high resource use, from measured values only.
        ResourceWarningCard(warnings = resourceWarnings)

        // 1. NetGate Runtime Status Matrix (All 8 Rows)
        FrostedSurface(
            shape = RoundedCornerShape(22.dp),
            borderAccent = matrixAccent.copy(alpha = 0.50f),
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
                    accent = matrixAccent
                )

                PerfMeterBar(
                    label = "Services healthy",
                    valueText = "$healthyCount of ${runtimeRows.size}",
                    fraction = healthyCount / runtimeRows.size.coerceAtLeast(1).toFloat(),
                    accent = matrixAccent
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
                            .clickable { detailServiceId = row.id.name }
                            .padding(vertical = 5.dp)
                            .testTag("sysperf_service_row_${row.number}"),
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
            borderAccent = WarningAmber.copy(alpha = 0.50f),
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
                    value = if (perfState.monitoringActive) "Active" else "Inactive",
                    valueColor = if (perfState.monitoringActive) EmeraldPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                    showDivider = true
                )
                SysPerfInfoRow(
                    label = "Background monitoring",
                    value = "Foreground only",
                    valueColor = MaterialTheme.colorScheme.onSurfaceVariant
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

    detailServiceId?.let { encoded ->
        runCatching { LiveServiceId.valueOf(encoded) }.getOrNull()?.let { service ->
            ServiceDetailSheet(
                service = service,
                uiState = uiState,
                advanced = advancedPreferences,
                resources = resourceSnapshot,
                onDismiss = { detailServiceId = null }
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
            borderAccent = thermalAccent.copy(alpha = 0.50f),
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

                ThermalZoneMeters(
                    thermal = thermal,
                    batteryTemperatureCelsius = perfState.battery.temperatureCelsius
                )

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
                    thermal.skinTemperatureCelsius?.let { String.format(Locale.US, "%.1f °C", it) } ?: "Unavailable",
                    showDivider = true
                )
                SysPerfInfoRow(
                    "Battery temperature (device-reported)",
                    perfState.battery.temperatureCelsius?.let { String.format(Locale.US, "%.1f °C", it) } ?: "Unavailable"
                )

                SysPerfNoteText("Skin temperature is the device's surface/skin thermal sensor (not battery temperature). Battery temperature is reported separately by the battery sensor. CPU/GPU/skin readings are best-effort from device thermal zones and may be unavailable; thermal headroom is not a temperature in °C.")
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
    val cpuColor = BlockedRed
    val gpuColor = WarningAmber
    val skinColor = WifiAccent
    val battColor = EmeraldPrimary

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
        PerfAreaChart(
            height = 124.dp,
            series = listOf(
                PerfSeries("CPU", cpuColor, last30.map { it.cpuTempC }, minT, maxT),
                PerfSeries("GPU", gpuColor, last30.map { it.gpuTempC }, minT, maxT),
                PerfSeries("Skin", skinColor, last30.map { it.skinTempC }, minT, maxT),
                PerfSeries("Battery", battColor, last30.map { it.batteryTempC }, minT, maxT)
            )
        )
    }
}

@Composable
private fun ThermalZoneMeters(
    thermal: ThermalMetrics,
    batteryTemperatureCelsius: Float?
) {
    val headroom = thermal.headroom?.coerceIn(0f, 1f)
    val ringAccent = if (headroom != null) perfLoadColor(headroom) else thermalAccentColor(thermal)
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        PerfRingGauge(
            fraction = headroom,
            accent = ringAccent,
            centerText = headroom?.let { String.format(Locale.US, "%.2f", it) } ?: "—",
            caption = thermal.statusLabel.takeIf { it.isNotBlank() && it != "Unavailable" },
            size = 100.dp
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            listOf(
                Triple("CPU", thermal.cpuTemperatureCelsius, BlockedRed),
                Triple("GPU", thermal.gpuTemperatureCelsius, WarningAmber),
                Triple("Skin", thermal.skinTemperatureCelsius, WifiAccent),
                Triple("Battery", batteryTemperatureCelsius, EmeraldPrimary)
            ).forEach { (label, temp, accent) ->
                PerfMeterBar(
                    label = label,
                    valueText = temp?.let { String.format(Locale.US, "%.1f°C", it) } ?: "—",
                    fraction = temp?.let { (it / 95f).coerceIn(0.03f, 1f) },
                    accent = accent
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

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("sysperf_network_content"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        FrostedSurface(
            shape = RoundedCornerShape(22.dp),
            borderAccent = WifiAccent.copy(alpha = 0.50f),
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

                // Live overview: speed tiles + usage / DNS split bars (details stay in the list below).
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    PerfMetricTile(
                        label = "Live down",
                        value = formatSpeed(t.downloadBytesPerSec),
                        accent = WifiAccent,
                        modifier = Modifier.weight(1f)
                    )
                    PerfMetricTile(
                        label = "Live up",
                        value = formatSpeed(t.uploadBytesPerSec),
                        accent = DataAccent,
                        modifier = Modifier.weight(1f)
                    )
                }
                val todayWifi = t.todayWifiBytes.coerceAtLeast(0L).toFloat()
                val todayMobile = t.todayMobileBytes.coerceAtLeast(0L).toFloat()
                val todayTotal = (todayWifi + todayMobile).coerceAtLeast(1f)
                PerfStackedBar(
                    segments = listOf(
                        PerfSegment("Wi-Fi", todayWifi / todayTotal, WifiAccent),
                        PerfSegment("Mobile", todayMobile / todayTotal, DataAccent)
                    )
                )
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    ChartLegendItem("Wi-Fi ${formatBytes(t.todayWifiBytes)}", WifiAccent)
                    ChartLegendItem("Mobile ${formatBytes(t.todayMobileBytes)}", DataAccent)
                }
                val dnsAllowed = v.allowedDnsQueriesCount.toFloat()
                val dnsBlocked = v.blockedDnsQueriesCount.toFloat()
                val dnsTotal = (dnsAllowed + dnsBlocked).coerceAtLeast(1f)
                PerfStackedBar(
                    segments = listOf(
                        PerfSegment("Allowed", dnsAllowed / dnsTotal, EmeraldPrimary),
                        PerfSegment("Blocked", dnsBlocked / dnsTotal, BlockedRed)
                    )
                )
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    ChartLegendItem("DNS allowed ${v.allowedDnsQueriesCount}", EmeraldPrimary)
                    ChartLegendItem("DNS blocked ${v.blockedDnsQueriesCount}", BlockedRed)
                }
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
