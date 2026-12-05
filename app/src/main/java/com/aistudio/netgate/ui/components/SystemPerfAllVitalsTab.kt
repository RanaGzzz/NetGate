package com.aistudio.netgate.ui.components

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.DeveloperBoard
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.MiscellaneousServices
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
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
import com.aistudio.netgate.ui.theme.DataAccent
import com.aistudio.netgate.ui.theme.EmeraldPrimary
import com.aistudio.netgate.ui.theme.WarningAmber
import com.aistudio.netgate.ui.theme.WifiAccent
import java.util.Locale

/**
 * Complete, standalone screen implementation for the "All Vitals" dashboard tab
 * of NetGate's System & Performance screen.
 */
@Composable
fun AllVitalsScreen(
    perfState: SystemPerformanceState,
    uiState: FirewallUiState,
    onSelectTab: (SystemPerfTab) -> Unit = {},
    onOpenSelfTest: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val scrollState = rememberScrollState()
    val bottomNavPadding = rememberBottomNavClearancePadding()
    val contentBottomPadding = if (bottomNavPadding > 0.dp) bottomNavPadding else 110.dp

    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("sysperf_all_vitals_screen")
    ) {
        // 1. Top Header
        AllVitalsTopHeader(onOpenSettings = onOpenSettings)

        // 2. Horizontal Pill Tabs Navigation
        AllVitalsPillTabs(
            activeTab = SystemPerfTab.ALL_VITALS,
            onSelectTab = onSelectTab
        )

        // 3. Scrollable Bento Dashboard Content
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp)
                    .padding(top = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                AllVitalsTabContent(
                    perfState = perfState,
                    uiState = uiState,
                    onSelectTab = onSelectTab,
                    onOpenSelfTest = onOpenSelfTest
                )
            }
        }
    }
}

/**
 * All Vitals tab content, used inside [SystemPerformanceScreen] and [AllVitalsScreen].
 * Layout: device hero with live gauges, runtime health strip, battery, memory + thermals, CPU chart.
 * Every card passes its accent as `borderAccent` only (the shared FrostedSurface decides the hue).
 */
@Composable
internal fun AllVitalsTabContent(
    perfState: SystemPerformanceState,
    uiState: FirewallUiState,
    onSelectTab: (SystemPerfTab) -> Unit,
    onOpenSelfTest: () -> Unit,
    modifier: Modifier = Modifier
) {
    val d = perfState.deviceInfo
    val b = perfState.battery
    val t = perfState.thermal
    val context = androidx.compose.ui.platform.LocalContext.current

    val ramFraction = d?.let {
        if (!it.memoryInfoAvailable) null
        else ((it.totalRamBytes - it.availableRamBytes).coerceAtLeast(0L).toFloat() /
            it.totalRamBytes.coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f)
    }

    val cpuDeltas = perfState.history.takeLast(30).let { samples ->
        if (samples.size >= 2) {
            samples.zipWithNext { a, b -> (b.cpuTimeMs - a.cpuTimeMs).coerceAtLeast(0L).toFloat() }
        } else {
            emptyList()
        }
    }

    val entries = buildRuntimeStatusEntries(uiState)
    val healthy = entries.count { it.accent == EmeraldPrimary || it.accent == WifiAccent }

    val bentoState = com.aistudio.netgate.ui.vitals.AllVitalsBentoUiState(
        deviceName = d?.let { "${it.manufacturer} ${it.model}".trim() } ?: "Android",
        androidVersion = d?.let { "${it.androidVersion} (API ${it.apiLevel})" }
            ?: "${android.os.Build.VERSION.RELEASE} (API ${android.os.Build.VERSION.SDK_INT})",
        appVersion = d?.let { "${it.appVersion} (${it.appVersionCode})" } ?: "—",
        deviceUptime = d?.uptimeMs?.let { formatDuration(it) } ?: "—",
        kernelVersion = d?.kernelVersion?.substringBefore("-")?.ifBlank { null } ?: "—",
        kernelFull = d?.kernelVersion,
        batteryPct = b.levelPercent ?: 0,
        ramPct = ramFraction?.let { (it * 100).toInt() } ?: 0,
        lightValue = t.headroom?.let { String.format(java.util.Locale.US, "%.2f", it) } ?: "—",
        healthyCountText = "$healthy/${entries.size}",
        services = entries.map { entry ->
            com.aistudio.netgate.ui.vitals.RuntimeServiceItem(
                title = entry.label,
                statusText = entry.status,
                active = entry.accent == EmeraldPrimary || entry.accent == WifiAccent,
                accentColor = entry.accent
            )
        },
        battery = com.aistudio.netgate.ui.vitals.BatteryTelemetryUi(
            percentage = b.levelPercent ?: 0,
            tempCelsius = b.temperatureCelsius ?: 0f,
            statusLabel = b.chargingStatus.ifBlank { "Unavailable" },
            voltageText = b.voltageMv?.let { "$it mV" } ?: "—",
            currentText = b.currentMa?.let { "$it mA" } ?: "—",
            powerDrawText = if (b.currentMa != null && b.voltageMv != null) {
                String.format(java.util.Locale.US, "%.0f mW", (b.currentMa * b.voltageMv) / 1000f)
            } else {
                "—"
            },
            avgCurrentText = b.currentAvgMa?.let { "$it mA" } ?: "—",
            health = b.health ?: "—",
            technology = b.technology ?: "—",
            attributionNote = "Per-app battery mAh attribution is controlled by Android; only system-level current/voltage estimates are available.",
            sensorNote = "Battery temperature is the battery sensor reading only, not CPU/GPU/SoC temperature."
        ),
        memory = com.aistudio.netgate.ui.vitals.MemoryTelemetryUi(
            appFootprintText = d?.let { formatBytes(it.processMemoryBytes) } ?: "—",
            javaMb = d?.let { it.javaHeapUsedBytes / (1024f * 1024f) } ?: 0f,
            nativeMb = d?.let { it.nativeHeapUsedBytes / (1024f * 1024f) } ?: 0f,
            otherMb = d?.let {
                val process = it.processMemoryBytes.coerceAtLeast(1L).toFloat()
                val java = it.javaHeapUsedBytes.toFloat()
                val native = it.nativeHeapUsedBytes.toFloat()
                ((process - java - native).coerceAtLeast(0f)) / (1024f * 1024f)
            } ?: 0f,
            systemRamPercent = ramFraction?.let { (it * 100).toInt() } ?: 0,
            systemRamSummary = if (d?.memoryInfoAvailable == true) {
                "Total: ${formatBytes(d.totalRamBytes)} / Avail: ${formatBytes(d.availableRamBytes)}"
            } else {
                "System RAM: Unavailable"
            }
        ),
        thermals = com.aistudio.netgate.ui.vitals.ThermalTelemetryUi(
            statusText = t.statusLabel.ifBlank { "Unavailable" },
            headroomValue = t.headroom?.let { String.format(java.util.Locale.US, "%.2f", it) } ?: "Unavailable",
            headroomProgress = t.headroom?.coerceIn(0f, 1f) ?: 0f,
            cpuTempText = fmtTemp(t.cpuTemperatureCelsius),
            cpuProgress = t.cpuTemperatureCelsius?.let { (it / 95f).coerceIn(0.03f, 1f) } ?: 0f,
            gpuTempText = fmtTemp(t.gpuTemperatureCelsius),
            gpuProgress = t.gpuTemperatureCelsius?.let { (it / 95f).coerceIn(0.03f, 1f) } ?: 0f,
            skinTempText = fmtTemp(t.skinTemperatureCelsius),
            skinProgress = t.skinTemperatureCelsius?.let { (it / 95f).coerceIn(0.03f, 1f) } ?: 0f
        ),
        cpuRuntime = com.aistudio.netgate.ui.vitals.CpuRuntimeTelemetryUi(
            latestStepMs = cpuDeltas.lastOrNull()?.toInt() ?: 0,
            samplesMs = cpuDeltas,
            minMs = cpuDeltas.minOrNull()?.toInt() ?: 0,
            avgMs = if (cpuDeltas.isNotEmpty()) cpuDeltas.average().toInt() else 0,
            maxMs = cpuDeltas.maxOrNull()?.toInt() ?: 0,
            processCpuTime = d?.let { "${it.processCpuTimeMs} ms" } ?: "—",
            appUptime = d?.let { formatDuration(it.appUptimeMs) } ?: "—",
            appThreads = d?.threadCount?.toString() ?: "—",
            openFds = d?.openFileDescriptorCount?.toString() ?: "—"
        )
    )

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .testTag("sysperf_all_vitals_content")
    ) {
        val gridModifier = if (maxHeight.value.isFinite()) {
            Modifier.fillMaxSize()
        } else {
            Modifier.fillMaxWidth().heightIn(max = 10000.dp)
        }
        com.aistudio.netgate.ui.vitals.AllVitalsBentoGrid(
            state = bentoState,
            onDiagnosticsClick = onOpenSelfTest,
            onBatteryUsageClick = { openBatteryUsageSettings(context) },
            onKernelClick = {},
            onDeviceClick = { onSelectTab(SystemPerfTab.APP_AND_RAM) },
            onServicesClick = { onSelectTab(SystemPerfTab.SERVICES) },
            onMemoryClick = { onSelectTab(SystemPerfTab.APP_AND_RAM) },
            onThermalsClick = { onSelectTab(SystemPerfTab.THERMALS) },
            onCpuClick = { onSelectTab(SystemPerfTab.APP_AND_RAM) },
            modifier = gridModifier
        )
    }
}

// -----------------------------------------------------------------------------
// HEADER & PILL TABS
// -----------------------------------------------------------------------------

@Composable
private fun AllVitalsTopHeader(
    onOpenSettings: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Spacer(modifier = Modifier.size(44.dp))
        Column(
            modifier = Modifier.weight(1f),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "System & Performance",
                style = MaterialTheme.typography.titleLarge.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 20.sp
                ),
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth().autoMarquee()
            )
            Text(
                text = "Device, battery, thermal & runtime health",
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth().autoMarquee()
            )
        }
        IconButton(
            onClick = onOpenSettings,
            modifier = Modifier
                .size(44.dp)
                .testTag("open_settings_button")
        ) {
            Icon(
                imageVector = Icons.Outlined.Tune,
                contentDescription = "Settings",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

@Composable
private fun AllVitalsPillTabs(
    activeTab: SystemPerfTab,
    onSelectTab: (SystemPerfTab) -> Unit
) {
    val scrollState = rememberScrollState()
    val primary = MaterialTheme.colorScheme.primary
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(scrollState)
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .testTag("sysperf_pill_tabs"),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SystemPerfTab.entries.forEach { tab ->
            val isSelected = tab == activeTab
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = if (isSelected) primary.copy(alpha = 0.20f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                border = BorderStroke(
                    1.dp,
                    if (isSelected) primary.copy(alpha = 0.70f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                ),
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .clickable { onSelectTab(tab) }
                    .testTag(tab.testTag)
            ) {
                Text(
                    text = tab.label,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                    ),
                    color = if (isSelected) primary else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

// -----------------------------------------------------------------------------
// ACCENT HELPERS
// -----------------------------------------------------------------------------

@Composable
internal fun batteryAccentColor(battery: BatteryMetrics): Color {
    val pct = battery.levelPercent
    return when {
        battery.isCharging == true -> EmeraldPrimary
        pct == null -> MaterialTheme.colorScheme.outline
        pct <= 20 -> BlockedRed
        pct <= 40 -> WarningAmber
        else -> EmeraldPrimary
    }
}

@Composable
internal fun thermalAccentColor(thermal: ThermalMetrics): Color = when (thermal.status) {
    0 -> EmeraldPrimary
    1, 2 -> WarningAmber
    in 3..6 -> BlockedRed
    else -> MaterialTheme.colorScheme.outline
}

private fun fmtTemp(value: Float?): String =
    value?.let { String.format(Locale.US, "%.1f °C", it) } ?: "—"

// -----------------------------------------------------------------------------
// 1. DEVICE HERO CARD: three live gauges + build facts
// -----------------------------------------------------------------------------

@Composable
private fun DeviceHeroCard(
    deviceInfo: DeviceInfo?,
    battery: BatteryMetrics,
    thermal: ThermalMetrics,
    onClick: () -> Unit
) {
    var kernelExpanded by remember { mutableStateOf(false) }

    val manufacturer = deviceInfo?.manufacturer ?: android.os.Build.MANUFACTURER.orEmpty().ifBlank { "Android" }
    val model = deviceInfo?.model ?: android.os.Build.MODEL.orEmpty()
    val androidText = deviceInfo?.let { "${it.androidVersion} (API ${it.apiLevel})" }
        ?: "${android.os.Build.VERSION.RELEASE} (API ${android.os.Build.VERSION.SDK_INT})"
    val rawKernel = deviceInfo?.kernelVersion
    val shortKernel = rawKernel?.substringBefore("-")?.ifBlank { null } ?: "—"
    val appVersion = deviceInfo?.let { "${it.appVersion} (${it.appVersionCode})" } ?: "—"
    val uptime = deviceInfo?.uptimeMs?.let { formatDuration(it) } ?: "—"

    val brandLower = manufacturer.lowercase(Locale.US)
    val brandAccent = when {
        brandLower.contains("pixel") || brandLower.contains("google") -> Color(0xFF4285F4)
        brandLower.contains("oneplus") -> Color(0xFFEB0029)
        brandLower.contains("samsung") -> Color(0xFF3D5AFE)
        else -> MaterialTheme.colorScheme.primary
    }

    val batteryColor = batteryAccentColor(battery)
    val ramFraction = deviceInfo?.let {
        if (!it.memoryInfoAvailable) null
        else ((it.totalRamBytes - it.availableRamBytes).coerceAtLeast(0L).toFloat() /
            it.totalRamBytes.coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f)
    }
    val ramColor = perfLoadColor(ramFraction)
    val headroom = thermal.headroom?.coerceIn(0f, 1f)
    val thermalColor = if (headroom != null) perfLoadColor(headroom) else thermalAccentColor(thermal)

    PerfSectionCard(
        accent = MaterialTheme.colorScheme.primary,
        testTag = "sysperf_device_overview_card",
        onClick = onClick
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Surface(
                shape = CircleShape,
                color = brandAccent.copy(alpha = 0.18f),
                border = BorderStroke(1.dp, brandAccent.copy(alpha = 0.45f)),
                modifier = Modifier.size(42.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = manufacturer.take(1).uppercase(Locale.US),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = brandAccent
                    )
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "$manufacturer $model".trim(),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth().autoMarquee()
                )
                Text(
                    text = "Device & Build Spec • live health",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.Top
        ) {
            HeroGauge(
                fraction = battery.levelPercent?.let { it / 100f },
                accent = batteryColor,
                centerText = battery.levelPercent?.let { "$it%" } ?: "—",
                caption = "Battery"
            )
            HeroGauge(
                fraction = ramFraction,
                accent = ramColor,
                centerText = ramFraction?.let { "${(it * 100).toInt()}%" } ?: "—",
                caption = "System RAM"
            )
            HeroGauge(
                fraction = headroom,
                accent = thermalColor,
                centerText = headroom?.let { String.format(Locale.US, "%.2f", it) } ?: "—",
                caption = thermal.statusLabel.takeIf { it.isNotBlank() && it != "Unavailable" } ?: "Thermal"
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PerfMetricTile(label = "Android", value = androidText, accent = brandAccent, modifier = Modifier.weight(1f))
            PerfMetricTile(label = "App version", value = appVersion, accent = MaterialTheme.colorScheme.primary, modifier = Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PerfMetricTile(label = "Device uptime", value = uptime, accent = WifiAccent, modifier = Modifier.weight(1f))
            PerfMetricTile(
                label = "Kernel (tap)",
                value = shortKernel,
                accent = DataAccent,
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(16.dp))
                    .clickable { kernelExpanded = !kernelExpanded }
            )
        }
        if (kernelExpanded && rawKernel != null) {
            SysPerfNoteText(rawKernel)
        }
    }
}

@Composable
private fun HeroGauge(
    fraction: Float?,
    accent: Color,
    centerText: String,
    caption: String
) {
    PerfRingGauge(
        fraction = fraction,
        accent = accent,
        centerText = centerText,
        caption = caption,
        size = 92.dp,
        strokeWidth = 9.dp
    )
}

// -----------------------------------------------------------------------------
// 2. RUNTIME STATUS: health strip + status chips
// -----------------------------------------------------------------------------

@Composable
private fun RuntimeStatusCard(
    uiState: FirewallUiState,
    onOpenServices: () -> Unit
) {
    val entries = buildRuntimeStatusEntries(uiState)
    val healthy = entries.count { it.accent == EmeraldPrimary || it.accent == WifiAccent }
    val headline = when {
        healthy == entries.size -> EmeraldPrimary
        healthy >= entries.size - 2 -> WarningAmber
        else -> BlockedRed
    }

    PerfSectionCard(
        accent = headline,
        testTag = "sysperf_bento_services_card",
        onClick = onOpenServices
    ) {
        SysPerfCardHeader(
            title = "NetGate Runtime Status",
            subtitle = "$healthy of ${entries.size} services healthy",
            icon = Icons.Rounded.MiscellaneousServices,
            accent = headline,
            trailing = { SysPerfStatusPill(label = "$healthy/${entries.size}", accent = headline) }
        )

        // One segment per service, coloured by its state.
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
        ) {
            val gap = 4.dp.toPx()
            val segW = (size.width - gap * (entries.size - 1)) / entries.size
            entries.forEachIndexed { i, e ->
                drawRoundRect(
                    color = e.accent,
                    topLeft = Offset(i * (segW + gap), 0f),
                    size = Size(segW, size.height),
                    cornerRadius = CornerRadius(size.height / 2f, size.height / 2f)
                )
            }
        }

        entries.chunked(2).forEach { pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                pair.forEach { e ->
                    PerfStatusChip(
                        title = e.label,
                        value = e.status,
                        accent = e.accent,
                        modifier = Modifier.weight(1f)
                    )
                }
                if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
            }
        }
    }
}

// -----------------------------------------------------------------------------
// 3. BATTERY MONITOR
// -----------------------------------------------------------------------------

@Composable
private fun BatteryMonitorCard(battery: BatteryMetrics) {
    val accent = batteryAccentColor(battery)
    val power = if (battery.currentMa != null && battery.voltageMv != null) {
        String.format(Locale.US, "%.0f mW", (battery.currentMa * battery.voltageMv) / 1000f)
    } else {
        "—"
    }

    PerfSectionCard(
        accent = accent,
        testTag = "sysperf_bento_battery_card"
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("sysperf_battery_monitor_details_card"),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SysPerfCardHeader(
                title = "Battery Monitor",
                subtitle = "System-level power & sensor telemetry",
                icon = Icons.Rounded.BatteryChargingFull,
                accent = accent,
                trailing = {
                    SysPerfStatusPill(
                        label = battery.chargingStatus.ifBlank { "Unavailable" },
                        accent = accent
                    )
                }
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PerfRingGauge(
                    fraction = battery.levelPercent?.let { it / 100f },
                    accent = accent,
                    centerText = battery.levelPercent?.let { "$it%" } ?: "—",
                    caption = fmtTemp(battery.temperatureCelsius),
                    size = 108.dp
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PerfMetricTile(
                        label = "Voltage",
                        value = battery.voltageMv?.let { "$it mV" } ?: "—",
                        accent = WifiAccent,
                        modifier = Modifier.fillMaxWidth()
                    )
                    PerfMetricTile(
                        label = "Current",
                        value = battery.currentMa?.let { "$it mA" } ?: "—",
                        accent = DataAccent,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PerfMetricTile(
                    label = "Temperature",
                    value = fmtTemp(battery.temperatureCelsius),
                    accent = WarningAmber,
                    modifier = Modifier.weight(1f)
                )
                PerfMetricTile(
                    label = "Est. power draw",
                    value = power,
                    accent = accent,
                    modifier = Modifier.weight(1f)
                )
            }

            SysPerfInfoRow("Charging source", battery.chargingSource ?: "—", showDivider = true)
            SysPerfInfoRow("Health", battery.health ?: "—", showDivider = true)
            SysPerfInfoRow("Technology", battery.technology ?: "—", showDivider = true)
            SysPerfInfoRow("Current (avg)", battery.currentAvgMa?.let { "$it mA" } ?: "—")

            SysPerfNoteText(
                "Per-app battery mAh attribution is controlled by Android; only system-level current/voltage estimates are available."
            )
            SysPerfNoteText(
                "Battery temperature is the battery sensor reading only, not CPU/GPU/SoC temperature."
            )
        }
    }
}

// -----------------------------------------------------------------------------
// 4. APP MEMORY
// -----------------------------------------------------------------------------

@Composable
private fun AppMemoryCard(
    deviceInfo: DeviceInfo?,
    onClick: () -> Unit
) {
    val ramFraction = deviceInfo?.let {
        if (!it.memoryInfoAvailable) null
        else ((it.totalRamBytes - it.availableRamBytes).coerceAtLeast(0L).toFloat() /
            it.totalRamBytes.coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f)
    }
    val accent = perfLoadColor(ramFraction)
    val javaColor = MaterialTheme.colorScheme.primary
    val nativeColor = WarningAmber
    val otherColor = WifiAccent

    PerfSectionCard(
        accent = accent,
        testTag = "sysperf_bento_memory_card",
        onClick = onClick
    ) {
        SysPerfCardHeader(
            title = "NetGate App Memory",
            subtitle = "Process footprint, heaps & system RAM",
            icon = Icons.Rounded.Memory,
            accent = accent
        )
        if (deviceInfo == null) {
            Text(
                text = "Loading…",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            val process = deviceInfo.processMemoryBytes.coerceAtLeast(1L).toFloat()
            val javaFrac = (deviceInfo.javaHeapUsedBytes / process).coerceIn(0f, 1f)
            val nativeFrac = (deviceInfo.nativeHeapUsedBytes / process).coerceIn(0f, (1f - javaFrac).coerceAtLeast(0f))
            val otherFrac = (1f - javaFrac - nativeFrac).coerceAtLeast(0f)

            Text(
                text = formatBytes(deviceInfo.processMemoryBytes),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = accent
            )
            PerfStackedBar(
                segments = listOf(
                    PerfSegment("Java", javaFrac, javaColor),
                    PerfSegment("Native", nativeFrac, nativeColor),
                    PerfSegment("Other", otherFrac, otherColor)
                )
            )
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                ChartLegendItem("Java ${formatBytes(deviceInfo.javaHeapUsedBytes)}", javaColor)
                ChartLegendItem("Native ${formatBytes(deviceInfo.nativeHeapUsedBytes)}", nativeColor)
                ChartLegendItem("Other", otherColor)
            }
            PerfMeterBar(
                label = "System RAM in use",
                valueText = ramFraction?.let { "${(it * 100).toInt()}%" } ?: "—",
                fraction = ramFraction,
                accent = accent
            )
            Text(
                text = if (deviceInfo.memoryInfoAvailable) "Total: ${formatBytes(deviceInfo.totalRamBytes)} / Avail: ${formatBytes(deviceInfo.availableRamBytes)}" else "System RAM: Unavailable",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

// -----------------------------------------------------------------------------
// 5. THERMAL MONITOR
// -----------------------------------------------------------------------------

@Composable
private fun ThermalMonitorCard(
    thermal: ThermalMetrics,
    onClick: () -> Unit
) {
    val accent = thermalAccentColor(thermal)
    val headroom = thermal.headroom
    val headroomText = headroom?.let { String.format(Locale.US, "%.2f", it) } ?: "Unavailable"
    val statusText = thermal.statusLabel.ifBlank { "Unavailable" }

    PerfSectionCard(
        accent = accent,
        testTag = "sysperf_bento_thermals_card",
        onClick = onClick
    ) {
        SysPerfCardHeader(
            title = "Device Thermal Monitor",
            subtitle = "Thermal headroom: $headroomText (Status: $statusText)",
            icon = Icons.Rounded.Thermostat,
            accent = accent,
            trailing = { SysPerfStatusPill(label = statusText, accent = accent) }
        )
        PerfMeterBar(
            label = "Headroom",
            valueText = headroomText,
            fraction = headroom?.coerceIn(0f, 1f),
            accent = if (headroom != null) perfLoadColor(headroom.coerceIn(0f, 1f)) else accent
        )
        listOf(
            Triple("CPU", thermal.cpuTemperatureCelsius, BlockedRed),
            Triple("GPU", thermal.gpuTemperatureCelsius, WarningAmber),
            Triple("Skin", thermal.skinTemperatureCelsius, WifiAccent)
        ).forEach { (label, temp, color) ->
            PerfMeterBar(
                label = label,
                valueText = fmtTemp(temp),
                fraction = temp?.let { (it / 95f).coerceIn(0.03f, 1f) },
                accent = color
            )
        }
    }
}

// -----------------------------------------------------------------------------
// 6. CPU & APP RUNTIME
// -----------------------------------------------------------------------------

@Composable
private fun CpuRuntimeCard(
    deviceInfo: DeviceInfo?,
    history: List<SystemHistorySample>,
    onClick: () -> Unit
) {
    val accent = WifiAccent
    val samples = history.takeLast(30)
    val deltas = if (samples.size >= 2) {
        samples.zipWithNext { a, b -> (b.cpuTimeMs - a.cpuTimeMs).coerceAtLeast(0L).toFloat() }
    } else {
        emptyList()
    }

    PerfSectionCard(
        accent = accent,
        testTag = "sysperf_bento_cpu_card",
        onClick = onClick
    ) {
        SysPerfCardHeader(
            title = "CPU & App Runtime",
            subtitle = "Process CPU step per 2 s (estimate)",
            icon = Icons.Rounded.DeveloperBoard,
            accent = accent,
            trailing = {
                deltas.lastOrNull()?.let {
                    SysPerfStatusPill(label = "${it.toInt()} ms", accent = accent)
                }
            }
        )
        if (deltas.size >= 2) {
            PerfAreaChart(
                series = listOf(
                    PerfSeries(
                        label = "CPU step (ms / 2 s)",
                        color = accent,
                        values = deltas,
                        min = 0f,
                        filled = true
                    )
                ),
                height = 104.dp
            )
            Text(
                text = "Min ${deltas.min().toInt()} • Avg ${deltas.average().toInt()} • Max ${deltas.max().toInt()} ms",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            SysPerfNoteText("Collecting CPU samples (updates every 2s)…")
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PerfMetricTile(
                label = "Process CPU time",
                value = deviceInfo?.let { "${it.processCpuTimeMs} ms" } ?: "—",
                accent = accent,
                modifier = Modifier.weight(1f)
            )
            PerfMetricTile(
                label = "App uptime",
                value = deviceInfo?.let { formatDuration(it.appUptimeMs) } ?: "—",
                accent = EmeraldPrimary,
                modifier = Modifier.weight(1f)
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PerfMetricTile(
                label = "App threads",
                value = deviceInfo?.threadCount?.toString() ?: "—",
                accent = DataAccent,
                modifier = Modifier.weight(1f)
            )
            PerfMetricTile(
                label = "Open FDs",
                value = deviceInfo?.openFileDescriptorCount?.toString() ?: "—",
                accent = WarningAmber,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

// -----------------------------------------------------------------------------
// 7. ACTIONS
// -----------------------------------------------------------------------------

@Composable
private fun AllVitalsActionButtons(
    context: Context,
    onOpenSelfTest: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Button(
            onClick = onOpenSelfTest,
            shape = CircleShape,
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 11.dp),
            modifier = Modifier
                .weight(1.05f)
                .defaultMinSize(minHeight = 48.dp)
                .testTag("sysperf_all_vitals_self_test_button")
        ) {
            Icon(
                imageVector = Icons.Rounded.Shield,
                contentDescription = null,
                modifier = Modifier.size(17.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "Diagnostics & Self-Test",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        OutlinedButton(
            onClick = { openBatteryUsageSettings(context) },
            shape = CircleShape,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
            modifier = Modifier
                .weight(0.95f)
                .defaultMinSize(minHeight = 48.dp)
                .testTag("sysperf_all_vitals_battery_usage_button")
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = "Battery Usage",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1
                )
                Text(
                    text = "Open battery usage settings",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
