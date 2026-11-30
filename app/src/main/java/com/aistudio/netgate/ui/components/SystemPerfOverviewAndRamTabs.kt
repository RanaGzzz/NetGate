package com.aistudio.netgate.ui.components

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
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Thermostat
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
import com.aistudio.netgate.system.DeviceInfo
import com.aistudio.netgate.system.SystemHistorySample
import com.aistudio.netgate.system.SystemPerformanceState
import com.aistudio.netgate.ui.FirewallUiState
import com.aistudio.netgate.ui.SystemPerfTab
import com.aistudio.netgate.ui.theme.BlockedRed
import com.aistudio.netgate.ui.theme.DataAccent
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

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("sysperf_all_vitals_content"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Device Overview Card (full device & runtime spec)
        FrostedSurface(
            shape = RoundedCornerShape(22.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("sysperf_device_overview_card")
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SysPerfCardHeader(
                    title = "Device Overview",
                    subtitle = if (d != null) {
                        "${d.manufacturer} ${d.model} • Android ${d.androidVersion} (API ${d.apiLevel})"
                    } else {
                        "Gathering hardware & OS telemetry…"
                    },
                    icon = Icons.Rounded.PhoneAndroid,
                    accent = MaterialTheme.colorScheme.primary,
                    trailing = {
                        if (d != null) {
                            SysPerfStatusPill(
                                label = "v${d.appVersion}",
                                accent = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                )

                if (d == null) {
                    Text(
                        text = "Loading…",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Text(
                        text = "Kernel ${d.kernelVersion ?: "Unavailable"} • App ${d.appVersion} (${d.appVersionCode}) • Uptime ${formatDuration(d.uptimeMs)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    SysPerfInfoRow("Manufacturer", d.manufacturer, showDivider = true)
                    SysPerfInfoRow("Model", d.model, showDivider = true)
                    SysPerfInfoRow("Android", "${d.androidVersion} (API ${d.apiLevel})", showDivider = true)
                    SysPerfInfoRow("Kernel", d.kernelVersion ?: "Unavailable", showDivider = true)
                    SysPerfInfoRow("App version", "${d.appVersion} (${d.appVersionCode})", showDivider = true)
                    SysPerfInfoRow("Device uptime", formatDuration(d.uptimeMs), showDivider = true)
                    SysPerfInfoRow("App uptime", formatDuration(d.appUptimeMs))
                }
            }
        }

        // 2. Bento 2-Column Row: Battery & Power (left) + Memory & Thermals (right)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            FrostedSurface(
                shape = RoundedCornerShape(22.dp),
                borderAccent = when {
                    b.isCharging == true -> EmeraldPrimary.copy(alpha = 0.45f)
                    (b.levelPercent ?: 100) <= 20 -> BlockedRed.copy(alpha = 0.45f)
                    else -> null
                },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .testTag("sysperf_bento_battery_card")
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    SysPerfCardHeader(
                        title = "Battery & Power",
                        icon = Icons.Rounded.BatteryChargingFull,
                        accent = EmeraldPrimary
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    BatteryRingGauge(battery = b)
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                FrostedSurface(
                    shape = RoundedCornerShape(22.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .clickable { onSelectTab(SystemPerfTab.APP_AND_RAM) }
                        .testTag("sysperf_bento_memory_card")
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        SysPerfCardHeader(
                            title = "Memory",
                            icon = Icons.Rounded.Memory,
                            accent = WifiAccent
                        )
                        if (d != null) {
                            val usedSys = (d.totalRamBytes - d.availableRamBytes).coerceAtLeast(0L)
                            val sysFrac = if (d.totalRamBytes > 0L) {
                                (usedSys.toFloat() / d.totalRamBytes.toFloat()).coerceIn(0.05f, 1f)
                            } else 0.1f
                            Text(
                                text = "${formatBytes(d.processMemoryBytes)} / ${formatBytes(d.totalRamBytes)}",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "(${formatBytes(d.availableRamBytes)} free)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            RamCompactBar(
                                usedFraction = sysFrac,
                                processFraction = if (d.totalRamBytes > 0L) {
                                    (d.processMemoryBytes.toFloat() / d.totalRamBytes.toFloat()).coerceIn(0.02f, 0.5f)
                                } else 0.05f
                            )
                        } else {
                            Text("Loading…", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }

                FrostedSurface(
                    shape = RoundedCornerShape(22.dp),
                    borderAccent = when (t.status) {
                        in 2..6 -> WarningAmber.copy(alpha = 0.45f)
                        else -> null
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .clickable { onSelectTab(SystemPerfTab.THERMALS) }
                        .testTag("sysperf_bento_thermals_card")
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        SysPerfCardHeader(
                            title = "Thermals",
                            icon = Icons.Rounded.Thermostat,
                            accent = WarningAmber
                        )
                        Text(
                            text = "${t.statusLabel} (${t.headroom?.let { String.format(Locale.US, "%.2f", it) } ?: "—"})",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "CPU ${t.cpuTemperatureCelsius?.let { String.format(Locale.US, "%.1f°C", it) } ?: "Unavailable"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "GPU ${t.gpuTemperatureCelsius?.let { String.format(Locale.US, "%.1f°C", it) } ?: "Unavailable"} • Skin ${t.skinTemperatureCelsius?.let { String.format(Locale.US, "%.1f°C", it) } ?: "Unavailable"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // 3. CPU & App Runtime Summary Card
        FrostedSurface(
            shape = RoundedCornerShape(22.dp),
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onSelectTab(SystemPerfTab.APP_AND_RAM) }
                .testTag("sysperf_bento_cpu_card")
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SysPerfCardHeader(
                    title = "CPU & App Runtime",
                    subtitle = "Tap for App & RAM breakdown",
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

        // 4. NetGate Runtime Status Quick Matrix (All 8 Rows in 2-column pills)
        FrostedSurface(
            shape = RoundedCornerShape(22.dp),
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onSelectTab(SystemPerfTab.SERVICES) }
                .testTag("sysperf_bento_services_card")
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SysPerfCardHeader(
                    title = "NetGate Runtime Status",
                    subtitle = "Tap for Services & Efficiency controls",
                    icon = Icons.Rounded.Shield,
                    accent = EmeraldPrimary
                )
                val rows = buildRuntimeStatusEntries(uiState)
                rows.chunked(2).forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        pair.forEach { entry ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.55f),
                                border = BorderStroke(
                                    0.75.dp,
                                    entry.accent.copy(alpha = 0.35f)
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
                                    Column {
                                        Text(
                                            text = entry.label,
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
                    }
                }
            }
        }

        // 5. Full Battery Monitor Details Card (all 10 rows + both notes + Battery Usage button)
        FrostedSurface(
            shape = RoundedCornerShape(22.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("sysperf_battery_monitor_details_card")
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SysPerfCardHeader(
                    title = "Battery Monitor",
                    subtitle = "System-level power & sensor telemetry",
                    icon = Icons.Rounded.BatteryChargingFull,
                    accent = EmeraldPrimary
                )
                SysPerfInfoRow("Battery", b.levelPercent?.let { "$it%" } ?: "Unavailable", showDivider = true)
                SysPerfInfoRow("Temperature", b.temperatureCelsius?.let { String.format(Locale.US, "%.1f °C", it) } ?: "Unavailable", showDivider = true)
                SysPerfInfoRow("Voltage", b.voltageMv?.let { "$it mV" } ?: "Unavailable", showDivider = true)
                SysPerfInfoRow("Status", b.chargingStatus, showDivider = true)
                SysPerfInfoRow("Charging source", b.chargingSource ?: "Unavailable", showDivider = true)
                SysPerfInfoRow("Health", b.health ?: "Unavailable", showDivider = true)
                SysPerfInfoRow("Technology", b.technology ?: "Unavailable", showDivider = true)
                SysPerfInfoRow("Current", b.currentMa?.let { "$it mA" } ?: "Unavailable", showDivider = true)
                SysPerfInfoRow("Current (avg)", b.currentAvgMa?.let { "$it mA" } ?: "Unavailable", showDivider = true)
                SysPerfInfoRow(
                    "Estimated power draw",
                    if (b.currentMa != null && b.voltageMv != null) {
                        String.format(Locale.US, "%.0f mW (estimate)", (b.currentMa * b.voltageMv) / 1000f)
                    } else "Unavailable"
                )

                SysPerfNoteText("Per-app battery mAh attribution is controlled by Android; only system-level current/voltage estimates are available.")
                SysPerfNoteText("Battery temperature is the battery sensor reading only, not CPU/GPU/SoC temperature.")
            }
        }

        // 6. Action Row (Diagnostics & Self-Test + Open battery usage settings)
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
        // 1. NetGate Memory Detail Card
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
private fun RamCompactBar(
    usedFraction: Float,
    processFraction: Float
) {
    val track = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
    val usedColor = WarningAmber
    val procColor = EmeraldPrimary
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(10.dp)
    ) {
        drawRoundRect(
            color = track,
            size = size,
            cornerRadius = CornerRadius(6f, 6f)
        )
        drawRoundRect(
            color = usedColor.copy(alpha = 0.72f),
            size = Size(size.width * usedFraction.coerceIn(0f, 1f), size.height),
            cornerRadius = CornerRadius(6f, 6f)
        )
        drawRoundRect(
            color = procColor,
            size = Size(size.width * processFraction.coerceIn(0f, 1f), size.height),
            cornerRadius = CornerRadius(6f, 6f)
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
