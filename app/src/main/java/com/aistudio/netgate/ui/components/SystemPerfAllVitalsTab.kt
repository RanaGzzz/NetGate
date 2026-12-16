package com.aistudio.netgate.ui.components

import android.content.Context
import android.os.SystemClock
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.offset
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
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.DeveloperBoard
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.MiscellaneousServices
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aistudio.netgate.system.BatteryMetrics
import com.aistudio.netgate.system.DeviceInfo
import com.aistudio.netgate.system.SystemHistorySample
import com.aistudio.netgate.system.SystemPerformanceState
import com.aistudio.netgate.system.ThermalMetrics
import com.aistudio.netgate.ui.FirewallUiState
import com.aistudio.netgate.ui.SystemPerfTab
import com.aistudio.netgate.ui.haptics.LocalNetGateHaptics
import com.aistudio.netgate.ui.haptics.NetGateHapticCue
import com.aistudio.netgate.data.model.isAuroraBubble
import com.aistudio.netgate.ui.theme.AuroraBubbleOrb
import com.aistudio.netgate.ui.theme.AuroraRimVariant
import com.aistudio.netgate.ui.theme.BlockedRed
import com.aistudio.netgate.ui.theme.DataAccent
import com.aistudio.netgate.ui.theme.EmeraldPrimary
import com.aistudio.netgate.ui.theme.LocalIsDarkTheme
import com.aistudio.netgate.ui.theme.LocalRawThemeStyle
import com.aistudio.netgate.ui.theme.WarningAmber
import com.aistudio.netgate.ui.theme.WifiAccent
import com.aistudio.netgate.ui.theme.auroraConicRim
import com.aistudio.netgate.ui.theme.auroraPillGlow
import com.aistudio.netgate.ui.theme.auroraSheenBorder
import java.util.Locale
import kotlin.math.roundToInt
import kotlin.math.sin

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
    val bottomNavPadding = rememberBottomNavClearancePadding(extraPadding = 16.dp)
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
                    .verticalScroll(scrollState)
                    .padding(horizontal = 16.dp)
                    .padding(top = 8.dp, bottom = contentBottomPadding),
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

    val entries = buildRuntimeStatusEntries(uiState, compact = true)
    val healthy = entries.count { it.accent == EmeraldPrimary || it.accent == WifiAccent }

    var showBatteryInfo by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("sysperf_all_vitals_content"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        DeviceAndVitalsHeroCard(
            perfState = perfState,
            onClick = { onSelectTab(SystemPerfTab.APP_AND_RAM) },
            modifier = Modifier.fillMaxWidth()
        )

        RuntimeStatusCard(
            uiState = uiState,
            onOpenServices = { onSelectTab(SystemPerfTab.SERVICES) },
            modifier = Modifier.fillMaxWidth()
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
                .defaultMinSize(minHeight = 220.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            BatteryMonitorCard(
                battery = b,
                onInfoClick = { showBatteryInfo = true },
                modifier = Modifier
                    .weight(0.5f)
                    .fillMaxHeight()
            )
            AppMemoryCard(
                deviceInfo = d,
                ramFraction = ramFraction,
                onClick = { onSelectTab(SystemPerfTab.APP_AND_RAM) },
                modifier = Modifier
                    .weight(0.5f)
                    .fillMaxHeight()
            )
        }

        CpuRuntimeCard(
            deviceInfo = d,
            cpuDeltas = cpuDeltas,
            onClick = { onSelectTab(SystemPerfTab.APP_AND_RAM) },
            modifier = Modifier.fillMaxWidth()
        )

        AllVitalsActionButtons(
            context = context,
            onOpenSelfTest = onOpenSelfTest
        )
    }

    if (showBatteryInfo) {
        FrostedAlertDialog(
            onDismissRequest = { showBatteryInfo = false },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = { showBatteryInfo = false }) {
                    Text("OK")
                }
            },
            title = { Text("Battery monitor notes") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Per-app battery mAh attribution is controlled by Android; only system-level current/voltage estimates are available.")
                    Text("Battery temperature is the battery sensor reading only, not CPU/GPU/SoC temperature.")
                }
            }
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
                modifier = Modifier.fillMaxWidth()
            )
            Text(
                text = "Device, battery, thermal & runtime health",
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth()
            )
        }
        val isAurora = LocalRawThemeStyle.current.isAuroraBubble
        IconButton(
            onClick = onOpenSettings,
            modifier = Modifier
                .size(44.dp)
                .testTag("open_settings_button")
        ) {
            if (isAurora) {
                AuroraAnimatedIcon(
                    imageVector = AuroraBubbleIcons.SlidersTune,
                    contentDescription = "Settings",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    animate = true,
                    size = 22.dp
                )
            } else {
                Icon(
                    imageVector = Icons.Outlined.Tune,
                    contentDescription = "Settings",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(22.dp)
                )
            }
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
    val isAurora = LocalRawThemeStyle.current.isAuroraBubble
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
            val pillShape = RoundedCornerShape(20.dp)
            Surface(
                shape = pillShape,
                color = if (isSelected) primary.copy(alpha = 0.20f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                border = BorderStroke(
                    1.dp,
                    if (isSelected) primary.copy(alpha = 0.70f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                ),
                modifier = Modifier
                    .then(
                        when {
                            isAurora && isSelected -> Modifier
                                .auroraPillGlow(shape = pillShape, enabled = true, accentColor = primary)
                                .auroraConicRim(shape = pillShape, variant = AuroraRimVariant.ACTIVE_PILL)
                            isAurora -> Modifier.auroraSheenBorder(shape = pillShape)
                            else -> Modifier
                        }
                    )
                    .clip(pillShape)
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
// 1. UNIFIED DEVICE & BUILD + LIVE VITALS HERO CARD
// -----------------------------------------------------------------------------

@Composable
private fun DeviceAndVitalsHeroCard(
    perfState: SystemPerformanceState,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val haptics = LocalNetGateHaptics.current
    val isDark = LocalIsDarkTheme.current
    val deviceInfo = perfState.deviceInfo
    val battery = perfState.battery
    val thermal = perfState.thermal

    val copyToClipboard: (String) -> Unit = { text ->
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager
        if (cm != null) {
            cm.setPrimaryClip(android.content.ClipData.newPlainText("NetGate", text))
            android.widget.Toast.makeText(context, "Copied", android.widget.Toast.LENGTH_SHORT).show()
        } else {
            android.widget.Toast.makeText(context, "Clipboard unavailable", android.widget.Toast.LENGTH_SHORT).show()
        }
    }

    val rawManufacturer = (deviceInfo?.manufacturer ?: android.os.Build.MANUFACTURER).orEmpty().trim()
    val manufacturer = rawManufacturer.ifBlank { "Android" }
    val model = (deviceInfo?.model ?: android.os.Build.MODEL).orEmpty().trim()
    val titleText = when {
        model.isBlank() -> manufacturer
        model.startsWith(manufacturer, ignoreCase = true) -> model
        else -> "$manufacturer $model"
    }
    val androidText = (deviceInfo?.androidVersion ?: android.os.Build.VERSION.RELEASE).ifBlank { "—" }
    val apiLevel = deviceInfo?.apiLevel ?: android.os.Build.VERSION.SDK_INT
    val rawKernel = deviceInfo?.kernelVersion ?: System.getProperty("os.version")
    val shortKernel = rawKernel?.substringBefore("-")?.ifBlank { null } ?: "—"
    val appVersion = deviceInfo?.appVersion?.ifBlank { null } ?: "—"
    val uptimeMs = deviceInfo?.uptimeMs ?: SystemClock.elapsedRealtime()
    val uptimeShort = formatUptimeShort(uptimeMs)
    val totalHoursText = formatUptimeHours(uptimeMs)

    val brandAccent = MaterialTheme.colorScheme.primary
    val statusAccent = if (perfState.monitoringActive) EmeraldPrimary else WarningAmber
    val boardLabel = remember {
        android.os.Build.HARDWARE.ifBlank { android.os.Build.BOARD }.ifBlank { "ARM64" }.uppercase(Locale.US)
    }

    var showKernelDialog by remember { mutableStateOf(false) }
    var showUptimeDialog by remember { mutableStateOf(false) }

    @Composable
    fun tempColor(value: Float?): Color = when {
        value == null -> MaterialTheme.colorScheme.outline
        value < 45f -> EmeraldPrimary
        value <= 65f -> WarningAmber
        else -> BlockedRed
    }

    val cpuSamples = remember(perfState.history) {
        perfState.history.takeLast(18).mapNotNull { it.cpuTempC }
    }
    val gpuSamples = remember(perfState.history) {
        perfState.history.takeLast(18).mapNotNull { it.gpuTempC }
    }
    val tempSamples = remember(perfState.history) {
        perfState.history.takeLast(18).mapNotNull { it.batteryTempC }
    }

    val isAurora = LocalRawThemeStyle.current.isAuroraBubble
    PerfSectionCard(
        accent = brandAccent,
        testTag = "sysperf_device_overview_card",
        onClick = onClick,
        modifier = modifier.then(
            if (isAurora) {
                Modifier.auroraConicRim(
                    shape = RoundedCornerShape(22.dp),
                    variant = AuroraRimVariant.HERO,
                    primaryOverride = brandAccent
                )
            } else {
                Modifier
            }
        )
    ) {
        // 1. Top Header Row: Phone Icon Badge + Device Name & Subtitle + Online Pill
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (isAurora) {
                AuroraBubbleOrb(
                    diameter = 50.dp,
                    isActive = perfState.monitoringActive,
                    accentGlow = brandAccent
                ) {
                    AuroraAnimatedIcon(
                        imageVector = AuroraBubbleIcons.SystemPerf,
                        contentDescription = null,
                        tint = brandAccent,
                        animate = perfState.monitoringActive,
                        pulseHalo = perfState.monitoringActive,
                        size = 22.dp
                    )
                }
            } else {
                Surface(
                    shape = CircleShape,
                    color = brandAccent.copy(alpha = if (isDark) 0.16f else 0.10f),
                    border = BorderStroke(1.2.dp, brandAccent.copy(alpha = 0.45f)),
                    modifier = Modifier.size(46.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.PhoneAndroid,
                            contentDescription = null,
                            tint = brandAccent,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = titleText,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    autoSize = TextAutoSize.StepBased(minFontSize = 13.sp, maxFontSize = 18.sp, stepSize = 1.sp)
                )
                Text(
                    text = "Device & Build",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                SysPerfStatusPill(
                    label = if (perfState.monitoringActive) "Online" else "Standby",
                    accent = statusAccent
                )
                Text(
                    text = "API $apiLevel • ${if (perfState.monitoringActive) "Live" else "Paused"}",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }

        // 2. 4-Tile Strip: Android, App, Uptime (with info), Kernel (with info)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Max),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            DeviceBuildStatTile(
                icon = Icons.Rounded.Android,
                label = "Android",
                value = androidText,
                accent = brandAccent,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            )
            DeviceBuildStatTile(
                icon = Icons.Rounded.Apps,
                label = "App",
                value = appVersion,
                accent = brandAccent,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            )
            DeviceBuildStatTile(
                icon = Icons.Rounded.Schedule,
                label = "Uptime",
                value = uptimeShort,
                accent = WifiAccent,
                showInfoIcon = true,
                infoContentDescription = "Uptime details",
                onClick = {
                    haptics.perform(NetGateHapticCue.CARD_TOUCH)
                    showUptimeDialog = true
                },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .semantics { contentDescription = "Uptime tile: $uptimeShort. Tap for details." }
                    .testTag("sysperf_device_uptime_tile")
            )
            DeviceBuildStatTile(
                icon = Icons.Rounded.Terminal,
                label = "Kernel",
                value = shortKernel,
                accent = DataAccent,
                emphasizedTint = true,
                showInfoIcon = true,
                infoContentDescription = "Kernel details",
                onClick = {
                    haptics.perform(NetGateHapticCue.CARD_TOUCH)
                    showKernelDialog = true
                },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .semantics { contentDescription = "Kernel tile: $shortKernel. Tap for details." }
                    .testTag("sysperf_device_kernel_tile")
            )
        }

        // 3. Live Vitals Section Divider
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            HorizontalDivider(
                modifier = Modifier.weight(1f),
                thickness = 0.75.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.48f)
            )
            Text(
                text = "Live Vitals",
                style = MaterialTheme.typography.labelLarge.copy(
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(horizontal = 12.dp)
            )
            HorizontalDivider(
                modifier = Modifier.weight(1f),
                thickness = 0.75.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.48f)
            )
        }

        // 4. Three Live Vitals Capsule Rows (CPU, GPU, TEMP) with Waveforms & %
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            LiveVitalSparkRow(
                icon = Icons.Rounded.DeveloperBoard,
                label = "CPU",
                tempCelsius = thermal.cpuTemperatureCelsius,
                historySamples = cpuSamples,
                accent = tempColor(thermal.cpuTemperatureCelsius),
                phaseOffset = 0.0f
            )
            LiveVitalSparkRow(
                icon = Icons.Rounded.Memory,
                label = "GPU",
                tempCelsius = thermal.gpuTemperatureCelsius,
                historySamples = gpuSamples,
                accent = tempColor(thermal.gpuTemperatureCelsius),
                phaseOffset = 1.6f
            )
            LiveVitalSparkRow(
                icon = Icons.Rounded.Thermostat,
                label = "TEMP",
                tempCelsius = battery.temperatureCelsius,
                historySamples = tempSamples,
                accent = tempColor(battery.temperatureCelsius),
                phaseOffset = 3.1f
            )
        }

        // 5. Footer Row: Dynamic Device Hardware & Telemetry Specs (never hardcoded to one brand)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = brandAccent.copy(alpha = if (isDark) 0.14f else 0.10f),
                    border = BorderStroke(1.dp, brandAccent.copy(alpha = 0.30f)),
                    modifier = Modifier.size(32.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Shield,
                            contentDescription = null,
                            tint = brandAccent,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
                Column {
                    val ramText = deviceInfo?.takeIf { it.totalRamBytes > 0L }?.let {
                        formatBytes(it.totalRamBytes) + " RAM"
                    }
                    Text(
                        text = listOfNotNull(ramText, "${thermal.statusLabel} thermal").joinToString(" • "),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${deviceInfo?.threadCount ?: 0} threads • ${android.os.Build.SUPPORTED_ABIS.firstOrNull() ?: "arm64"}",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = if (isDark) 0.55f else 0.85f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                    modifier = Modifier.size(28.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.PhoneAndroid,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = manufacturer,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1
                    )
                    Text(
                        text = boardLabel,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }
        }
    }

    if (showKernelDialog) {
        val kernelVersion = System.getProperty("os.version").orEmpty()
        val arch = System.getProperty("os.arch").orEmpty()
        val fullKernel = remember(showKernelDialog) {
            runCatching { java.io.File("/proc/version").readText().trim() }.getOrNull().orEmpty()
        }
        val abiList = android.os.Build.SUPPORTED_ABIS?.joinToString(", ").orEmpty()
        val rows = mutableListOf<Pair<String, String>>()
        if (kernelVersion.isNotBlank()) rows += "Kernel version" to kernelVersion
        if (arch.isNotBlank()) rows += "Architecture" to arch
        if (fullKernel.isNotBlank()) rows += "Full kernel string" to fullKernel
        rows += "Android version + API level" to "${android.os.Build.VERSION.RELEASE} (API ${android.os.Build.VERSION.SDK_INT})"
        val secPatch = android.os.Build.VERSION.SECURITY_PATCH
        if (!secPatch.isNullOrBlank()) rows += "Security patch" to secPatch
        val fp = android.os.Build.FINGERPRINT
        if (!fp.isNullOrBlank()) rows += "Build fingerprint" to fp
        if (abiList.isNotBlank()) rows += "Supported ABIs" to abiList
        val copyText = rows.joinToString("\n") { "${it.first}: ${it.second}" }

        FrostedAlertDialog(
            onDismissRequest = { showKernelDialog = false },
            confirmButton = {
                TextButton(onClick = { copyToClipboard(copyText) }) { Text("Copy") }
            },
            dismissButton = {
                TextButton(onClick = { showKernelDialog = false }) { Text("Close") }
            },
            title = { Text("Kernel details") },
            text = {
                SelectionContainer {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        rows.forEach { (label, value) ->
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(text = label, style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(text = value, style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp), color = MaterialTheme.colorScheme.onSurface)
                            }
                        }
                    }
                }
            },
            modifier = Modifier.testTag("sysperf_kernel_dialog")
        )
    }

    if (showUptimeDialog) {
        val lifecycleOwner = LocalLifecycleOwner.current
        val uptimeNow by produceState(
            initialValue = SystemClock.elapsedRealtime(),
            showUptimeDialog,
            lifecycleOwner
        ) {
            lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                while (true) {
                    kotlinx.coroutines.delay(1000)
                    value = SystemClock.elapsedRealtime()
                }
            }
        }
        val now = System.currentTimeMillis()
        val elapsed = uptimeNow
        val awake = SystemClock.uptimeMillis()
        val deepSleep = (elapsed - awake).coerceAtLeast(0L)
        val awakePct = if (uptimeNow > 0) awake.toDouble() / uptimeNow.toDouble() * 100.0 else 0.0
        val deepPct = if (uptimeNow > 0) deepSleep.toDouble() / uptimeNow.toDouble() * 100.0 else 0.0
        val bootTime = now - elapsed
        val bootText = java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.MEDIUM, java.text.DateFormat.MEDIUM, Locale.getDefault()).format(java.util.Date(bootTime))

        val rowsText = buildString {
            append("Device uptime: ${formatUptimeFull(uptimeNow)}\n")
            append("Total: ${formatUptimeHours(uptimeNow)}\n")
            append("Last boot: $bootText\n")
            append("Awake time: ${formatUptimeFull(awake)} (${String.format(Locale.US, "%.1f", awakePct)}%)\n")
            append("Deep sleep: ${formatUptimeFull(deepSleep)} (${String.format(Locale.US, "%.1f", deepPct)}%)")
        }

        FrostedAlertDialog(
            onDismissRequest = { showUptimeDialog = false },
            confirmButton = {
                TextButton(onClick = { copyToClipboard(rowsText) }) { Text("Copy") }
            },
            dismissButton = {
                TextButton(onClick = { showUptimeDialog = false }) { Text("Close") }
            },
            title = { Text("Uptime details") },
            text = {
                SelectionContainer {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(text = "Device uptime", style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(text = formatUptimeFull(uptimeNow), style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp), color = MaterialTheme.colorScheme.onSurface)
                            Text(text = totalHoursText, style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(text = "Last boot", style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(text = bootText, style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp), color = MaterialTheme.colorScheme.onSurface)
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(text = "Awake time", style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(text = "${formatUptimeFull(awake)} (${String.format(Locale.US, "%.1f", awakePct)}%)", style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp), color = MaterialTheme.colorScheme.onSurface)
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(text = "Deep sleep", style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(text = "${formatUptimeFull(deepSleep)} (${String.format(Locale.US, "%.1f", deepPct)}%)", style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp), color = MaterialTheme.colorScheme.onSurface)
                        }
                    }
                }
            },
            modifier = Modifier.testTag("sysperf_uptime_dialog")
        )
    }
}

@Composable
private fun DeviceBuildStatTile(
    icon: ImageVector,
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier,
    emphasizedTint: Boolean = false,
    showInfoIcon: Boolean = false,
    infoContentDescription: String? = null,
    onClick: (() -> Unit)? = null
) {
    val isDark = LocalIsDarkTheme.current
    val shape = RoundedCornerShape(14.dp)
    val bgColor = when {
        emphasizedTint -> accent.copy(alpha = if (isDark) 0.14f else 0.10f)
        else -> MaterialTheme.colorScheme.surfaceContainer.copy(alpha = if (isDark) 0.42f else 0.72f)
    }
    val borderColor = accent.copy(alpha = if (emphasizedTint) 0.48f else 0.28f)

    Surface(
        shape = shape,
        color = bgColor,
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier
            .defaultMinSize(minHeight = 82.dp)
            .clip(shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            if (showInfoIcon) {
                Icon(
                    imageVector = Icons.Rounded.Info,
                    contentDescription = infoContentDescription,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(5.dp)
                        .size(12.dp)
                )
            }
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 6.dp, vertical = 9.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Clip
                )
                Text(
                    text = value,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Clip,
                    autoSize = TextAutoSize.StepBased(minFontSize = 10.sp, maxFontSize = 13.5.sp, stepSize = 0.5.sp)
                )
            }
        }
    }
}

@Composable
private fun LiveVitalSparkRow(
    icon: ImageVector,
    label: String,
    tempCelsius: Float?,
    historySamples: List<Float>,
    accent: Color,
    phaseOffset: Float
) {
    val isDark = LocalIsDarkTheme.current
    val fraction = tempCelsius?.let { (it / 95f).coerceIn(0f, 1f) }
    val tempText = tempCelsius?.let { String.format(Locale.US, "%.1f °C", it) } ?: "—"
    val pctText = fraction?.let { "${(it * 100f).roundToInt()}%" } ?: "—"

    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = if (isDark) 0.42f else 0.72f),
        border = BorderStroke(1.dp, accent.copy(alpha = if (isDark) 0.34f else 0.28f)),
        modifier = Modifier
            .fillMaxWidth()
            .height(50.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(21.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.width(36.dp)
            )
            Text(
                text = tempText,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = accent,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Clip,
                autoSize = TextAutoSize.StepBased(minFontSize = 10.5.sp, maxFontSize = 13.5.sp, stepSize = 0.5.sp),
                modifier = Modifier.width(58.dp)
            )
            VitalInlineSparklineCanvas(
                samples = historySamples,
                fraction = fraction,
                accent = accent,
                phaseOffset = phaseOffset,
                modifier = Modifier
                    .weight(1f)
                    .height(26.dp)
            )
            Text(
                text = pctText,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.End,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.width(34.dp)
            )
        }
    }
}

@Composable
private fun VitalInlineSparklineCanvas(
    samples: List<Float>,
    fraction: Float?,
    accent: Color,
    phaseOffset: Float,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas
        val padY = 3.dp.toPx()
        val usableH = (h - padY * 2f).coerceAtLeast(1f)
        val path = Path()
        val fill = Path()
        fill.moveTo(0f, h)

        if (samples.size >= 2) {
            val minV = (samples.min() - 4f).coerceAtLeast(0f)
            val maxV = (samples.max() + 4f).coerceAtLeast(minV + 6f)
            val range = (maxV - minV).coerceAtLeast(1f)
            val stepX = w / (samples.size - 1).coerceAtLeast(1)
            samples.forEachIndexed { idx, v ->
                val x = idx * stepX
                val ratio = ((v - minV) / range).coerceIn(0.08f, 0.95f)
                val y = padY + usableH * (1f - ratio)
                if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
                fill.lineTo(x, y)
            }
            fill.lineTo(w, h)
        } else {
            val steps = 32
            val level = (fraction ?: 0.25f).coerceIn(0.15f, 0.85f)
            val base = padY + usableH * (1f - level * 0.65f)
            val amp = usableH * if (fraction != null) 0.26f else 0.10f
            for (i in 0..steps) {
                val x = w * i / steps
                val t = (i / steps.toFloat()) * 4.2f * Math.PI.toFloat() + phaseOffset
                val env = 0.45f + 0.55f * sin((i / steps.toFloat()) * Math.PI).toFloat()
                val y = (base - amp * env * sin(t.toDouble()).toFloat()).coerceIn(padY, h - padY)
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                fill.lineTo(x, y)
            }
            fill.lineTo(w, h)
        }
        fill.close()

        drawPath(
            path = fill,
            brush = Brush.verticalGradient(
                colors = listOf(accent.copy(alpha = 0.24f), accent.copy(alpha = 0.0f))
            )
        )
        drawPath(
            path = path,
            color = accent,
            style = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}

private fun formatUptimeShort(ms: Long): String {
    val totalSec = ms / 1000
    val days = totalSec / 86400
    val hours = (totalSec % 86400) / 3600
    val minutes = (totalSec % 3600) / 60
    val seconds = totalSec % 60
    return when {
        days >= 1 -> "${days}d ${hours}h"
        hours >= 1 -> "${hours}h ${minutes}m"
        else -> "${minutes}m ${seconds}s"
    }
}

private fun formatUptimeFull(ms: Long): String {
    val totalSec = ms / 1000
    val days = totalSec / 86400
    val hours = (totalSec % 86400) / 3600
    val minutes = (totalSec % 3600) / 60
    val seconds = totalSec % 60
    val parts = mutableListOf<String>()
    if (days > 0) parts += "${days}d"
    if (hours > 0 || days > 0) parts += "${hours}h"
    if (minutes > 0 || hours > 0 || days > 0) parts += "${minutes}m"
    parts += "${seconds}s"
    return parts.joinToString(" ")
}

private fun formatUptimeHours(ms: Long): String {
    val totalSec = ms / 1000
    val hours = totalSec / 3600
    val minutes = (totalSec % 3600) / 60
    return "${hours}h ${minutes}m"
}

// -----------------------------------------------------------------------------
// 2. RUNTIME STATUS: health strip + status chips
// -----------------------------------------------------------------------------

@Composable
private fun RuntimeStatusCard(
    uiState: FirewallUiState,
    onOpenServices: () -> Unit,
    modifier: Modifier = Modifier
) {
    val entries = buildRuntimeStatusEntries(uiState, compact = true)
    val healthy = entries.count { it.accent == EmeraldPrimary || it.accent == WifiAccent }
    val headline = when {
        healthy == entries.size -> EmeraldPrimary
        healthy >= entries.size - 2 -> WarningAmber
        else -> BlockedRed
    }

    PerfSectionCard(
        accent = headline,
        testTag = "sysperf_bento_services_card",
        onClick = onOpenServices,
        modifier = modifier
    ) {
        SysPerfCardHeader(
            title = "NetGate Runtime Status",
            subtitle = "$healthy of ${entries.size} services healthy",
            icon = Icons.Rounded.MiscellaneousServices,
            accent = headline,
            trailing = { SysPerfStatusPill(label = "$healthy/${entries.size}", accent = headline) }
        )

        entries.chunked(4).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { e ->
                    PerfStatusChip(
                        title = e.label,
                        value = e.status,
                        accent = e.accent,
                        modifier = Modifier.weight(1f).height(56.dp)
                    )
                }
                repeat(4 - row.size) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

// -----------------------------------------------------------------------------
// 3. BATTERY MONITOR
// -----------------------------------------------------------------------------

@Composable
private fun BatteryMonitorCard(
    battery: BatteryMetrics,
    onInfoClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = batteryAccentColor(battery)
    val statusText = if (battery.chargingStatus == "Charging" && battery.chargingSource != null) {
        "Charging (${battery.chargingSource})"
    } else {
        battery.chargingStatus.ifBlank { "Unavailable" }
    }

    val density = LocalDensity.current
    val fontScale = density.fontScale
    var widthPx by remember { mutableStateOf(0) }
    Box(modifier = modifier.onSizeChanged { widthPx = it.width }) {
        val innerWidthDp = with(density) { (widthPx - 32.dp.roundToPx()).coerceAtLeast(0).toDp() }
        val stacked = fontScale >= 1.3f || (widthPx > 0 && innerWidthDp < 150.dp)
        PerfSectionCard(
            accent = accent,
            testTag = "sysperf_bento_battery_card",
            modifier = Modifier.fillMaxWidth()
        ) {
                if (stacked) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(0.dp),
                        horizontalAlignment = Alignment.Start
                    ) {
                        SysPerfCardHeader(
                            title = "Battery Monitor",
                            subtitle = "Power & sensors",
                            icon = null,
                            accent = accent,
                            titleFontSize = 14.sp,
                            titleMaxLines = 1,
                            titleSoftWrap = false,
                            titleOverflow = TextOverflow.Clip,
                            titleAutoSize = TextAutoSize.StepBased(minFontSize = 13.sp, maxFontSize = 14.sp, stepSize = 1.sp),
                            subtitleSoftWrap = false,
                            subtitleOverflow = TextOverflow.Clip
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Box(
                            modifier = Modifier.fillMaxWidth(),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                PerfRingGauge(
                                    fraction = battery.levelPercent?.let { it / 100f },
                                    accent = accent,
                                    centerText = battery.levelPercent?.let { "$it%" } ?: "—",
                                    caption = fmtTemp(battery.temperatureCelsius),
                                    size = 84.dp,
                                    strokeWidth = 8.dp
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = statusText,
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                                    color = accent,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Clip
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            BatteryStackedInfoRow(
                                label = "Voltage",
                                value = if (battery.voltageMv != null) "${battery.voltageMv} mV" else "—",
                                accent = WifiAccent
                            )
                            BatteryStackedInfoRow(
                                label = "Health",
                                value = battery.health ?: "—",
                                accent = DataAccent
                            )
                            BatteryStackedInfoRow(
                                label = "Source",
                                value = battery.chargingSource ?: "Battery",
                                accent = EmeraldPrimary
                            )
                        }
                    }
                } else {
                    SysPerfCardHeader(
                        title = "Battery Monitor",
                        subtitle = "Power & sensors",
                        icon = null,
                        accent = accent,
                        titleFontSize = 14.sp,
                        trailing = {
                            IconButton(onClick = onInfoClick, modifier = Modifier.size(20.dp).testTag("sysperf_all_vitals_battery_info_button")) {
                                Icon(imageVector = Icons.Rounded.Info, contentDescription = "Info", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                            }
                        }
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier
                                .width(84.dp)
                                .wrapContentHeight(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            PerfRingGauge(
                                fraction = battery.levelPercent?.let { it / 100f },
                                accent = accent,
                                centerText = battery.levelPercent?.let { "$it%" } ?: "—",
                                caption = fmtTemp(battery.temperatureCelsius),
                                size = 84.dp,
                                strokeWidth = 8.dp
                            )
                            Text(
                                text = statusText,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                                color = accent,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .wrapContentHeight(),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            BatteryInfoTile(
                                label = "Voltage",
                                value = battery.voltageMv?.toString() ?: "—",
                                unit = if (battery.voltageMv != null) "mV" else null,
                                accent = WifiAccent
                            )
                            BatteryInfoTile(
                                label = "Health",
                                value = battery.health ?: "—",
                                unit = null,
                                accent = DataAccent
                            )
                            BatteryInfoTile(
                                label = "Source",
                                value = battery.chargingSource ?: "Battery",
                                unit = null,
                                accent = EmeraldPrimary
                            )
                        }
                    }
                }
        }
        if (stacked) {
            IconButton(
                onClick = onInfoClick,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp)
                    .size(24.dp)
                    .testTag("sysperf_all_vitals_battery_info_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Info,
                    contentDescription = "Info",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
private fun BatteryStackedInfoRow(
    label: String,
    value: String,
    accent: Color
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = accent.copy(alpha = 0.10f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.30f)),
        modifier = Modifier
            .fillMaxWidth()
            .height(28.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Clip
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall.copy(fontSize = 12.sp),
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Clip
            )
        }
    }
}

@Composable
private fun BatteryInfoTile(
    label: String,
    value: String,
    unit: String?,
    accent: Color
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = accent.copy(alpha = 0.10f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.30f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = value,
                    style = MaterialTheme.typography.titleSmall.copy(fontSize = 12.sp),
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1
                )
                if (unit != null) {
                    Spacer(modifier = Modifier.width(2.dp))
                    Text(
                        text = unit,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

// -----------------------------------------------------------------------------
// 4. APP MEMORY
// -----------------------------------------------------------------------------

@Composable
private fun AppMemoryCard(
    deviceInfo: DeviceInfo?,
    ramFraction: Float?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = WarningAmber
    val ramColor = perfLoadColor(ramFraction)
    val javaColor = EmeraldPrimary
    val nativeColor = WarningAmber
    val otherColor = WifiAccent

    PerfSectionCard(
        accent = accent,
        testTag = "sysperf_bento_memory_card",
        onClick = onClick,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.fillMaxHeight(),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            SysPerfCardHeader(
                title = "App Memory",
                subtitle = null,
                icon = Icons.Rounded.Memory,
                accent = accent,
                titleFontSize = 14.sp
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
                    style = MaterialTheme.typography.headlineSmall.copy(fontSize = 20.sp),
                    fontWeight = FontWeight.Bold,
                    color = accent
                )
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ChartLegendItem("Java", javaColor, dotSize = 8.dp, gap = 4.dp, fontSize = 10.sp, softWrap = false, overflow = TextOverflow.Clip, autoSize = TextAutoSize.StepBased(minFontSize = 10.sp, maxFontSize = 10.sp, stepSize = 1.sp))
                        ChartLegendItem("Native", nativeColor, dotSize = 8.dp, gap = 4.dp, fontSize = 10.sp, softWrap = false, overflow = TextOverflow.Clip, autoSize = TextAutoSize.StepBased(minFontSize = 10.sp, maxFontSize = 10.sp, stepSize = 1.sp))
                        ChartLegendItem("Other", otherColor, dotSize = 8.dp, gap = 4.dp, fontSize = 10.sp, softWrap = false, overflow = TextOverflow.Clip, autoSize = TextAutoSize.StepBased(minFontSize = 10.sp, maxFontSize = 10.sp, stepSize = 1.sp))
                    }
                    PerfStackedBar(
                        segments = listOf(
                            PerfSegment("Java", javaFrac, javaColor),
                            PerfSegment("Native", nativeFrac, nativeColor),
                            PerfSegment("Other", otherFrac, otherColor)
                        ),
                        barHeight = 8.dp
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    PerfMeterBar(
                        label = "System RAM",
                        valueText = ramFraction?.let { "${(it * 100).toInt()}%" } ?: "—",
                        fraction = ramFraction,
                        accent = ramColor
                    )
                    if (deviceInfo.memoryInfoAvailable) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "Total ${formatBytes(deviceInfo.totalRamBytes)}",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Clip,
                                autoSize = TextAutoSize.StepBased(minFontSize = 10.sp, maxFontSize = 11.sp, stepSize = 1.sp)
                            )
                            Text(
                                text = "Available ${formatBytes(deviceInfo.availableRamBytes)}",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Clip,
                                autoSize = TextAutoSize.StepBased(minFontSize = 10.sp, maxFontSize = 11.sp, stepSize = 1.sp)
                            )
                        }
                    } else {
                        Text(
                            text = "System RAM: Unavailable",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Clip
                        )
                    }
                }
            }
        }
    }
}

@Suppress("unused")
@Composable
private fun ThermalMonitorCard(
    thermal: ThermalMetrics,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = thermalAccentColor(thermal)
    val statusLabel = thermal.statusLabel.ifBlank { "Unavailable" }
    val statusText = if (statusLabel == "None") "Not available" else statusLabel
    val hasData = thermal.cpuTemperatureCelsius != null || thermal.gpuTemperatureCelsius != null || thermal.skinTemperatureCelsius != null

    PerfSectionCard(
        accent = accent,
        testTag = "sysperf_bento_thermals_card",
        onClick = onClick,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Device Thermal",
                    style = MaterialTheme.typography.titleSmall.copy(fontSize = 14.sp),
                    fontWeight = FontWeight.SemiBold,
                    color = accent,
                    maxLines = 2,
                    softWrap = true,
                    overflow = TextOverflow.Clip,
                    autoSize = TextAutoSize.StepBased(minFontSize = 10.sp, maxFontSize = 14.sp, stepSize = 1.sp)
                )
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Clip,
                    autoSize = TextAutoSize.StepBased(minFontSize = 10.sp, maxFontSize = 11.sp, stepSize = 1.sp)
                )
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                verticalArrangement = Arrangement.spacedBy(0.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    verticalArrangement = Arrangement.Center
                ) {
                    PerfMeterBar(
                        label = "CPU",
                        valueText = if (hasData) thermal.cpuTemperatureCelsius?.let { String.format(Locale.US, "%.1f°C", it) } ?: "—" else "—",
                        fraction = if (hasData) thermal.cpuTemperatureCelsius?.let { (it / 95f).coerceIn(0.03f, 1f) } else null,
                        accent = BlockedRed,
                        barHeight = 6.dp,
                        valueFontSize = 11.sp
                    )
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    verticalArrangement = Arrangement.Center
                ) {
                    PerfMeterBar(
                        label = "GPU",
                        valueText = if (hasData) thermal.gpuTemperatureCelsius?.let { String.format(Locale.US, "%.1f°C", it) } ?: "—" else "—",
                        fraction = if (hasData) thermal.gpuTemperatureCelsius?.let { (it / 95f).coerceIn(0.03f, 1f) } else null,
                        accent = WarningAmber,
                        barHeight = 6.dp,
                        valueFontSize = 11.sp
                    )
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    verticalArrangement = Arrangement.Center
                ) {
                    PerfMeterBar(
                        label = "Surface",
                        valueText = if (hasData) thermal.skinTemperatureCelsius?.let { String.format(Locale.US, "%.1f°C", it) } ?: "—" else "—",
                        fraction = if (hasData) thermal.skinTemperatureCelsius?.let { (it / 95f).coerceIn(0.03f, 1f) } else null,
                        accent = WifiAccent,
                        barHeight = 6.dp,
                        valueFontSize = 11.sp
                    )
                }
            }
        }
    }
}

// -----------------------------------------------------------------------------
// 6. CPU & APP RUNTIME
// -----------------------------------------------------------------------------

@Composable
private fun CpuRuntimeCard(
    deviceInfo: DeviceInfo?,
    cpuDeltas: List<Float>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = WifiAccent

    PerfSectionCard(
        accent = accent,
        testTag = "sysperf_bento_cpu_card",
        onClick = onClick,
        modifier = modifier
    ) {
        SysPerfCardHeader(
            title = "CPU & App Runtime",
            subtitle = "CPU step per 2 s",
            icon = Icons.Rounded.DeveloperBoard,
            accent = accent,
            titleFontSize = 14.sp
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .wrapContentHeight(),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .wrapContentHeight(),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (cpuDeltas.size >= 2) {
                    PerfAreaChart(
                        series = listOf(
                            PerfSeries(
                                label = "",
                                color = accent,
                                values = cpuDeltas,
                                filled = true
                            )
                        ),
                        height = 80.dp,
                        showLegend = false,
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 80.dp)
                    )
                    val avgMs = cpuDeltas.average()
                    val minMs = cpuDeltas.min()
                    val maxMs = cpuDeltas.max()
                    fun fmtSec(ms: Double): String = String.format(Locale.US, "%.1f s", ms / 1000.0)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Avg ${fmtSec(avgMs)}",
                            style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp, fontWeight = FontWeight.Medium),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                        Text(
                            text = "Range ${String.format(Locale.US, "%.1f", minMs / 1000.0)}–${String.format(Locale.US, "%.1f", maxMs / 1000.0)} s",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                            maxLines = 1
                        )
                    }
                } else {
                    SysPerfNoteText("Collecting CPU samples (updates every 2s)…")
                }
            }
            Column(
                modifier = Modifier
                    .width(130.dp)
                    .wrapContentHeight(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PerfMetricTile(
                    label = "Uptime",
                    value = deviceInfo?.let { formatDuration(it.appUptimeMs) } ?: "—",
                    accent = EmeraldPrimary,
                    horizontalPadding = 12.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 52.dp)
                )
                PerfMetricTile(
                    label = "Open FDs",
                    value = deviceInfo?.openFileDescriptorCount?.toString() ?: "—",
                    accent = WarningAmber,
                    horizontalPadding = 12.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 52.dp)
                )
            }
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
