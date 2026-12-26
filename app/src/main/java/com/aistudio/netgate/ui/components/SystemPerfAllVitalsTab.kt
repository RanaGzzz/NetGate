package com.aistudio.netgate.ui.components
import io.eyram.iconsax.R as IconsaxR
import androidx.compose.ui.res.vectorResource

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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import com.aistudio.netgate.ui.theme.LocalAnimationPolicy
import com.aistudio.netgate.ui.theme.LocalIsDarkTheme
import com.aistudio.netgate.ui.theme.LocalRawThemeStyle
import com.aistudio.netgate.ui.theme.rememberLifecycleMotionProgress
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
                verticalArrangement = Arrangement.spacedBy(6.dp)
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
        verticalArrangement = Arrangement.spacedBy(6.dp)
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
            horizontalArrangement = Arrangement.spacedBy(6.dp)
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
            accentColor = WarningAmber,
            icon = {
                LiquidGlassIconOrb(
                    icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_info_circle),
                    contentDescription = null,
                    accent = WarningAmber,
                    size = 46.dp,
                    iconSize = 22.dp
                )
            },
            confirmButton = {
                LiquidGlassPillButton(
                    text = "OK",
                    accent = WarningAmber,
                    isPrimary = true,
                    onClick = { showBatteryInfo = false }
                )
            },
            title = {
                Text(
                    text = "Battery monitor notes",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Per-app battery mAh attribution is controlled by Android; only system-level current/voltage estimates are available.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        text = "Battery temperature is the battery sensor reading only, not CPU/GPU/SoC temperature.",
                        style = MaterialTheme.typography.bodyMedium
                    )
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
                    imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_setting_2),
                    contentDescription = "Settings",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    animate = true,
                    size = 22.dp
                )
            } else {
                IconsaxTwoToneIcon(
                    imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_setting_2),
                    contentDescription = "Settings",
                iconSize = 22.dp,
                    primaryColor = MaterialTheme.colorScheme.onSurfaceVariant, secondaryColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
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
    val tabs = SystemPerfTab.entries
    val items = remember {
        tabs.map { tab ->
            GlassTabItem(
                label = tab.label,
                testTag = tab.testTag,
                showSelectedCheckmark = false
            )
        }
    }
    LiquidGlassSegmentedTabs(
        items = items,
        selectedIndex = tabs.indexOf(activeTab).coerceAtLeast(0),
        onSelect = { index -> onSelectTab(tabs[index]) },
        minScrollableTabWidth = 82.dp,
        compact = true,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .testTag("sysperf_pill_tabs")
    )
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
            com.aistudio.netgate.service.NotificationCenter.recordMessage("Copied", context)
        } else {
            com.aistudio.netgate.service.NotificationCenter.recordMessage("Clipboard unavailable", context)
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
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (isAurora) {
                AuroraBubbleOrb(
                    diameter = 50.dp,
                    isActive = perfState.monitoringActive,
                    accentGlow = brandAccent
                ) {
                    AuroraAnimatedIcon(
                        imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_mobile),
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
                        IconsaxTwoToneIcon(
                            imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_mobile),
                            contentDescription = null,
                iconSize = 22.dp,
                            primaryColor = brandAccent, secondaryColor = brandAccent.copy(alpha = 0.5f),
                            modifier = Modifier.size(22.dp)
                        )
                        val devicePolicy = LocalAnimationPolicy.current
                        val deviceProgress = rememberLifecycleMotionProgress(
                            active = devicePolicy.infiniteAnimationsEnabled,
                            durationMillis = if (perfState.monitoringActive) 1900 else 3600,
                            label = "device_vitals_scan"
                        ).value
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val strokeWidth = 1.6.dp.toPx()
                            val inset = strokeWidth / 2f + 1.5.dp.toPx()
                            val arcSize = Size(size.width - inset * 2f, size.height - inset * 2f)
                            val startAngle = deviceProgress * 360f
                            val sweep = if (perfState.monitoringActive) 95f else 45f
                            val alpha = if (perfState.monitoringActive) 0.95f else 0.40f
                            drawArc(
                                color = brandAccent.copy(alpha = alpha),
                                startAngle = startAngle,
                                sweepAngle = sweep,
                                useCenter = false,
                                topLeft = Offset(inset, inset),
                                size = arcSize,
                                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                            )
                            drawArc(
                                color = brandAccent.copy(alpha = alpha * 0.45f),
                                startAngle = startAngle + 180f,
                                sweepAngle = sweep * 0.5f,
                                useCenter = false,
                                topLeft = Offset(inset, inset),
                                size = arcSize,
                                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                            )
                        }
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
                verticalArrangement = Arrangement.spacedBy(0.dp)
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
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            DeviceBuildStatTile(
                icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_android),
                label = "Android",
                value = androidText,
                accent = brandAccent,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            )
            DeviceBuildStatTile(
                icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_grid_1),
                label = "App",
                value = appVersion,
                accent = brandAccent,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            )
            DeviceBuildStatTile(
                icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_clock),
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
                icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_code),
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
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            LiveVitalSparkRow(
                icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_cpu),
                label = "CPU",
                tempCelsius = thermal.cpuTemperatureCelsius,
                historySamples = cpuSamples,
                accent = tempColor(thermal.cpuTemperatureCelsius),
                phaseOffset = 0.0f
            )
            LiveVitalSparkRow(
                icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_ram),
                label = "GPU",
                tempCelsius = thermal.gpuTemperatureCelsius,
                historySamples = gpuSamples,
                accent = tempColor(thermal.gpuTemperatureCelsius),
                phaseOffset = 1.6f
            )
            LiveVitalSparkRow(
                icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_sun),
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
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.weight(1f)
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = brandAccent.copy(alpha = if (isDark) 0.14f else 0.10f),
                    border = BorderStroke(1.dp, brandAccent.copy(alpha = 0.30f)),
                    modifier = Modifier.size(32.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        IconsaxTwoToneIcon(
                            imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_shield),
                            contentDescription = null,
                iconSize = 16.dp,
                            primaryColor = brandAccent, secondaryColor = brandAccent.copy(alpha = 0.5f),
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
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = if (isDark) 0.55f else 0.85f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                    modifier = Modifier.size(28.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        IconsaxTwoToneIcon(
                            imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_mobile),
                            contentDescription = null,
                iconSize = 15.dp,
                            primaryColor = MaterialTheme.colorScheme.onSurface, secondaryColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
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
            accentColor = DataAccent,
            icon = {
                LiquidGlassIconOrb(
                    icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_code),
                    contentDescription = null,
                    accent = DataAccent,
                    size = 48.dp,
                    iconSize = 22.dp
                )
            },
            confirmButton = {
                LiquidGlassPillButton(
                    text = "Copy",
                    onClick = { copyToClipboard(copyText) },
                    accent = DataAccent,
                    isPrimary = true
                )
            },
            dismissButton = {
                LiquidGlassPillButton(
                    text = "Close",
                    onClick = { showKernelDialog = false },
                    accent = MaterialTheme.colorScheme.onSurfaceVariant,
                    isPrimary = false
                )
            },
            title = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "Kernel details",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                    Text(
                        text = "$titleText • ${boardLabel}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                }
            },
            text = {
                SelectionContainer {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = if (isDark) Color.White.copy(alpha = 0.055f) else Color.White.copy(alpha = 0.65f),
                        border = BorderStroke(1.dp, DataAccent.copy(alpha = 0.24f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 320.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .verticalScroll(rememberScrollState())
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            rows.forEach { (label, value) ->
                                Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                    Text(
                                        text = label.uppercase(),
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontSize = 10.sp,
                                            letterSpacing = 0.5.sp,
                                            fontWeight = FontWeight.SemiBold
                                        ),
                                        color = DataAccent
                                    )
                                    Text(
                                        text = value,
                                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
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

        val bootDateText = remember(bootTime) {
            java.text.SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(java.util.Date(bootTime))
        }
        val bootClockText = remember(bootTime) {
            java.text.SimpleDateFormat("h:mm:ss a", Locale.getDefault()).format(java.util.Date(bootTime))
        }

        FrostedAlertDialog(
            onDismissRequest = { showUptimeDialog = false },
            accentColor = WifiAccent,
            icon = {
                LiquidGlassIconOrb(
                    icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_clock),
                    contentDescription = null,
                    accent = WifiAccent,
                    size = 48.dp,
                    iconSize = 22.dp
                )
            },
            confirmButton = {
                LiquidGlassPillButton(
                    text = "Copy",
                    onClick = { copyToClipboard(rowsText) },
                    accent = WifiAccent,
                    isPrimary = true
                )
            },
            dismissButton = {
                LiquidGlassPillButton(
                    text = "Close",
                    onClick = { showUptimeDialog = false },
                    accent = MaterialTheme.colorScheme.onSurfaceVariant,
                    isPrimary = false
                )
            },
            title = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "Uptime details",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                    Text(
                        text = "$titleText • ${if (perfState.monitoringActive) "Online" else "Standby"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                }
            },
            text = {
                SelectionContainer {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(IntrinsicSize.Max),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            LiquidGlassBentoTile(
                                label = "Device uptime",
                                value = formatUptimeFull(uptimeNow),
                                subtitle = totalHoursText,
                                accent = WifiAccent,
                                emphasized = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                            )
                            LiquidGlassBentoTile(
                                label = "Awake time",
                                value = "${String.format(Locale.US, "%.1f", awakePct)}%",
                                subtitle = formatUptimeFull(awake),
                                accent = EmeraldPrimary,
                                emphasized = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                            )
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(IntrinsicSize.Max),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            LiquidGlassBentoTile(
                                label = "Deep sleep",
                                value = "${String.format(Locale.US, "%.1f", deepPct)}%",
                                subtitle = formatUptimeFull(deepSleep),
                                accent = DataAccent,
                                emphasized = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                            )
                            LiquidGlassBentoTile(
                                label = "Last boot",
                                value = bootDateText,
                                subtitle = bootClockText,
                                accent = WarningAmber,
                                emphasized = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                            )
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
                IconsaxTwoToneIcon(
                    imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_info_circle),
                    contentDescription = infoContentDescription,
                iconSize = 12.dp,
                    primaryColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f), secondaryColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f).copy(alpha = 0.5f),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(1.dp)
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
                IconsaxTwoToneIcon(
                    imageVector = icon,
                    contentDescription = null,
                iconSize = 18.dp,
                    primaryColor = accent, secondaryColor = accent.copy(alpha = 0.5f),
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
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            IconsaxTwoToneIcon(
                imageVector = icon,
                contentDescription = null,
                iconSize = 21.dp,
                primaryColor = accent, secondaryColor = accent.copy(alpha = 0.5f),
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
internal fun VitalInlineSparklineCanvas(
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
        val hasLine = samples.size >= 2
        val path = Path()
        val fill = Path()
        if (hasLine) {
            val minV = (samples.min() - 4f).coerceAtLeast(0f)
            val maxV = (samples.max() + 4f).coerceAtLeast(minV + 6f)
            val range = (maxV - minV).coerceAtLeast(1f)
            val stepX = w / (samples.size - 1).coerceAtLeast(1)
            fill.moveTo(0f, h)
            samples.forEachIndexed { idx, v ->
                val x = idx * stepX
                val ratio = ((v - minV) / range).coerceIn(0.08f, 0.95f)
                val y = padY + usableH * (1f - ratio)
                if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
                fill.lineTo(x, y)
            }
            fill.lineTo(w, h)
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
        } else if (samples.size == 1) {
            val v = samples[0]
            val minV = (v - 4f).coerceAtLeast(0f)
            val maxV = (v + 4f).coerceAtLeast(minV + 6f)
            val range = (maxV - minV).coerceAtLeast(1f)
            val ratio = ((v - minV) / range).coerceIn(0.08f, 0.95f)
            val y = padY + usableH * (1f - ratio)
            // Show the single real sample as a point; no extra points are invented.
            drawCircle(
                color = accent,
                radius = 2.2.dp.toPx(),
                center = Offset(w / 2f, y)
            )
        } else {
            // Truthful empty state: no fabricated telemetry or synthetic points.
        }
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
private fun RuntimeStatusIconBadge(
    accent: Color,
    healthy: Int,
    total: Int
) {
    val isDark = LocalIsDarkTheme.current
    val policy = LocalAnimationPolicy.current
    val hasRuntimeData = total > 0
    val progress = rememberLifecycleMotionProgress(
        active = policy.infiniteAnimationsEnabled,
        durationMillis = when {
            !hasRuntimeData -> 3600
            healthy == total -> 2400
            healthy >= total - 2 -> 1700
            else -> 1100
        },
        label = "runtime_status_activity"
    ).value

    Surface(
        shape = CircleShape,
        color = accent.copy(alpha = if (isDark) 0.16f else 0.10f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.40f)),
        modifier = Modifier.size(32.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            IconsaxTwoToneIcon(
                imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_setting_2),
                contentDescription = null,
                iconSize = 18.dp,
                primaryColor = accent, secondaryColor = accent.copy(alpha = 0.5f),
                modifier = Modifier.size(18.dp)
            )
            Canvas(modifier = Modifier.fillMaxSize()) {
                val activeIndex = if (hasRuntimeData) (progress * 3f).toInt().coerceIn(0, 2) else -1
                val startX = size.width - 8.dp.toPx()
                val endX = size.width - 2.8.dp.toPx()
                for (i in 0..2) {
                    val y = size.height * (0.28f + i * 0.22f)
                    val isCurrent = i == activeIndex
                    drawLine(
                        color = accent.copy(
                            alpha = when {
                                isCurrent -> 0.98f
                                hasRuntimeData -> 0.30f
                                else -> 0.20f
                            }
                        ),
                        start = Offset(startX, y),
                        end = Offset(if (isCurrent) endX else startX + (endX - startX) * 0.45f, y),
                        strokeWidth = (if (isCurrent) 2.2.dp else 1.5.dp).toPx(),
                        cap = StrokeCap.Round
                    )
                }
            }
        }
    }
}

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
            iconSlot = {
                RuntimeStatusIconBadge(
                    accent = headline,
                    healthy = healthy,
                    total = entries.size
                )
            },
            accent = headline,
            trailing = { SysPerfStatusPill(label = "$healthy/${entries.size}", accent = headline) }
        )

        entries.chunked(4).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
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
        // Switch to the stacked layout earlier when the user scales fonts, so no label or unit is clipped.
        val stacked = fontScale >= 1.25f || (widthPx > 0 && innerWidthDp < 170.dp * fontScale.coerceAtLeast(1f))
        val gaugeCenterAutoSize = TextAutoSize.StepBased(minFontSize = 9.sp, maxFontSize = 16.sp, stepSize = 1.sp)
        val gaugeCaptionAutoSize = TextAutoSize.StepBased(minFontSize = 7.sp, maxFontSize = 10.sp, stepSize = 1.sp)
        val gaugeSize = (84.dp * fontScale.coerceIn(1f, 1.25f))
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
                        Box(modifier = Modifier.fillMaxWidth().padding(end = 24.dp)) {
                            SysPerfCardHeader(
                                title = "Battery Monitor",
                                subtitle = "Power & sensors",
                                icon = null,
                                iconSlot = {
                                    BatteryAnimatedIconBadge(
                                        accent = accent,
                                        chargingStatus = battery.chargingStatus,
                                        levelPercent = battery.levelPercent
                                    )
                                },
                                accent = accent,
                                titleFontSize = 14.sp,
                                titleMaxLines = 2,
                                titleSoftWrap = true,
                                titleOverflow = TextOverflow.Ellipsis,
                                titleAutoSize = TextAutoSize.StepBased(minFontSize = 10.sp, maxFontSize = 14.sp, stepSize = 1.sp),
                                subtitleSoftWrap = true,
                                subtitleOverflow = TextOverflow.Ellipsis,
                                subtitleMaxLines = 2,
                                subtitleAutoSize = TextAutoSize.StepBased(minFontSize = 8.sp, maxFontSize = 11.sp, stepSize = 1.sp)
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Box(
                            modifier = Modifier.fillMaxWidth(),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                PerfRingGauge(
                                    fraction = battery.levelPercent?.let { it / 100f },
                                    accent = accent,
                                    centerText = battery.levelPercent?.let { "$it%" } ?: "—",
                                    caption = fmtTemp(battery.temperatureCelsius),
                                    size = gaugeSize,
                                    strokeWidth = 8.dp,
                                    centerTextAutoSize = gaugeCenterAutoSize,
                                    captionAutoSize = gaugeCaptionAutoSize
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = statusText,
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                                    color = accent,
                                    maxLines = 2,
                                    softWrap = true,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.Center,
                                    autoSize = TextAutoSize.StepBased(minFontSize = 8.sp, maxFontSize = 11.sp, stepSize = 1.sp),
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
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
                        iconSlot = {
                            BatteryAnimatedIconBadge(
                                accent = accent,
                                chargingStatus = battery.chargingStatus,
                                levelPercent = battery.levelPercent
                            )
                        },
                        accent = accent,
                        titleFontSize = 14.sp,
                        titleAutoSize = TextAutoSize.StepBased(minFontSize = 10.sp, maxFontSize = 14.sp, stepSize = 1.sp),
                        subtitleMaxLines = 2,
                        subtitleSoftWrap = true,
                        subtitleAutoSize = TextAutoSize.StepBased(minFontSize = 8.sp, maxFontSize = 11.sp, stepSize = 1.sp),
                        trailing = {
                            IconButton(onClick = onInfoClick, modifier = Modifier.size(20.dp).testTag("sysperf_all_vitals_battery_info_button")) {
                                IconsaxTwoToneIcon(imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_info_circle), contentDescription = "Info", primaryColor = MaterialTheme.colorScheme.onSurfaceVariant, secondaryColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f), iconSize = 16.dp, modifier = Modifier.size(16.dp))
                            }
                        }
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier
                                .width(gaugeSize)
                                .wrapContentHeight(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(0.dp)
                        ) {
                            PerfRingGauge(
                                fraction = battery.levelPercent?.let { it / 100f },
                                accent = accent,
                                centerText = battery.levelPercent?.let { "$it%" } ?: "—",
                                caption = fmtTemp(battery.temperatureCelsius),
                                size = gaugeSize,
                                strokeWidth = 8.dp,
                                centerTextAutoSize = gaugeCenterAutoSize,
                                captionAutoSize = gaugeCaptionAutoSize
                            )
                            Text(
                                text = statusText,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                                color = accent,
                                maxLines = 2,
                                softWrap = true,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center,
                                autoSize = TextAutoSize.StepBased(minFontSize = 8.sp, maxFontSize = 11.sp, stepSize = 1.sp),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .wrapContentHeight(),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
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
                    .padding(2.dp)
                    .size(24.dp)
                    .testTag("sysperf_all_vitals_battery_info_button")
            ) {
                IconsaxTwoToneIcon(
                    imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_info_circle),
                    contentDescription = "Info",
                iconSize = 16.dp,
                    primaryColor = MaterialTheme.colorScheme.onSurfaceVariant, secondaryColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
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
            .heightIn(min = 28.dp)
            .testTag("sysperf_battery_info_row_${label.lowercase()}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                softWrap = true,
                overflow = TextOverflow.Ellipsis,
                autoSize = TextAutoSize.StepBased(minFontSize = 8.sp, maxFontSize = 11.sp, stepSize = 1.sp),
                modifier = Modifier.weight(1f)
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall.copy(fontSize = 12.sp),
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                softWrap = true,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.End,
                autoSize = TextAutoSize.StepBased(minFontSize = 9.sp, maxFontSize = 12.sp, stepSize = 1.sp),
                modifier = Modifier.weight(1.1f)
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
            verticalArrangement = Arrangement.spacedBy(0.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                softWrap = true,
                overflow = TextOverflow.Ellipsis,
                autoSize = TextAutoSize.StepBased(minFontSize = 8.sp, maxFontSize = 10.sp, stepSize = 1.sp)
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = value,
                    style = MaterialTheme.typography.titleSmall.copy(fontSize = 12.sp),
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    softWrap = true,
                    overflow = TextOverflow.Ellipsis,
                    autoSize = TextAutoSize.StepBased(minFontSize = 9.sp, maxFontSize = 12.sp, stepSize = 1.sp),
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (unit != null) {
                    Spacer(modifier = Modifier.width(2.dp))
                    Text(
                        text = unit,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false,
                        autoSize = TextAutoSize.StepBased(minFontSize = 7.sp, maxFontSize = 9.sp, stepSize = 1.sp)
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
                icon = null,
                iconSlot = {
                    RamAnimatedIconBadge(
                        icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_ram),
                        accent = accent,
                        ramFraction = ramFraction
                    )
                },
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
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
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
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    PerfMeterBar(
                        label = "System RAM",
                        valueText = ramFraction?.let { "${(it * 100).toInt()}%" } ?: "—",
                        fraction = ramFraction,
                        accent = ramColor
                    )
                    if (deviceInfo.memoryInfoAvailable) {
                        Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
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
                icon = null,
                iconSlot = {
                    CpuAnimatedIconBadge(
                        icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_cpu),
                        accent = accent,
                        hasData = cpuDeltas.size >= 2
                    )
                },
                accent = accent,
                titleFontSize = 14.sp
            )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .wrapContentHeight(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .wrapContentHeight(),
                verticalArrangement = Arrangement.spacedBy(2.dp)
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
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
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
                verticalArrangement = Arrangement.spacedBy(4.dp)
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
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Button(
            onClick = onOpenSelfTest,
            shape = CircleShape,
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 9.dp),
            modifier = Modifier
                .weight(1.05f)
                .defaultMinSize(minHeight = 48.dp)
                .testTag("sysperf_all_vitals_self_test_button")
        ) {
            Icon(
                imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_shield),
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
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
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

@Composable
private fun CpuAnimatedIconBadge(
    icon: ImageVector,
    accent: Color,
    hasData: Boolean
) {
    val isDark = LocalIsDarkTheme.current
    val animationPolicy = LocalAnimationPolicy.current
    val neutral = MaterialTheme.colorScheme.onSurfaceVariant
    val progress = rememberLifecycleMotionProgress(
        active = animationPolicy.infiniteAnimationsEnabled,
        durationMillis = if (hasData) 1500 else 3200,
        label = "cpu_icon_cores"
    ).value

    Surface(
        shape = CircleShape,
        color = accent.copy(alpha = if (isDark) 0.16f else 0.10f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.40f)),
        modifier = Modifier.size(32.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val coreCount = 4
                val activeIndex = if (hasData) (progress * coreCount).toInt().coerceIn(0, coreCount - 1) else -1
                val cellSize = size.minDimension / 4f
                val gap = 2.dp.toPx()
                val totalGrid = cellSize * 2f + gap
                val startX = (size.width - totalGrid) / 2f
                val startY = (size.height - totalGrid) / 2f
                for (i in 0 until coreCount) {
                    val row = i / 2
                    val col = i % 2
                    val x = startX + col * (cellSize + gap)
                    val y = startY + row * (cellSize + gap)
                    val isActive = hasData && i <= activeIndex
                    val isCurrent = hasData && i == activeIndex
                    val coreColor = if (isActive) accent else neutral
                    val alpha = if (isActive) {
                        if (isCurrent) 0.9f else 0.6f
                    } else {
                        0.35f
                    }
                    drawRect(
                        color = coreColor.copy(alpha = alpha),
                        topLeft = Offset(x, y),
                        size = Size(cellSize, cellSize)
                    )
                }
                // Restrained central processing pulse
                val center = Offset(size.width / 2f, size.height / 2f)
                val pulsePhase = progress * 2f * kotlin.math.PI
                val pulseRadius = 3.dp.toPx() * (1f + 0.35f * kotlin.math.sin(pulsePhase).toFloat())
                val pulseColor = if (hasData) accent else neutral
                drawCircle(
                    color = pulseColor.copy(alpha = 0.45f),
                    radius = pulseRadius,
                    center = center
                )
            }
            IconsaxTwoToneIcon(
                imageVector = icon,
                contentDescription = null,
                iconSize = 18.dp,
                primaryColor = accent, secondaryColor = accent.copy(alpha = 0.5f),
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun RamAnimatedIconBadge(
    icon: ImageVector,
    accent: Color,
    ramFraction: Float?
) {
    val isDark = LocalIsDarkTheme.current
    val animationPolicy = LocalAnimationPolicy.current
    val neutral = MaterialTheme.colorScheme.onSurfaceVariant
    val hasData = ramFraction != null
    val progress = rememberLifecycleMotionProgress(
        active = animationPolicy.infiniteAnimationsEnabled,
        durationMillis = if (hasData) 2000 else 3400,
        label = "ram_icon_blocks"
    ).value

    Surface(
        shape = CircleShape,
        color = accent.copy(alpha = if (isDark) 0.16f else 0.10f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.40f)),
        modifier = Modifier.size(32.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val blockCount = 4
                val blockWidth = size.width / (blockCount + 1.5f)
                val maxHeight = size.height * 0.7f
                val baseY = size.height * 0.85f
                val gap = 2.dp.toPx()
                val totalW = blockCount * blockWidth + (blockCount - 1) * gap
                val startX = (size.width - totalW) / 2f
                val baseLevel = if (hasData) (ramFraction ?: 0.5f) else 0.4f
                for (i in 0 until blockCount) {
                    val x = startX + i * (blockWidth + gap)
                    val phase = ((progress + i * 0.25f) % 1f)
                    val fill = if (phase < 0.5f) phase * 2f else (1f - phase) * 2f
                    val level = (baseLevel * 0.6f + 0.4f * fill).coerceIn(0.1f, 0.95f)
                    val h = maxHeight * level
                    val blockColor = if (hasData) accent else neutral
                    val alpha = if (hasData) 0.7f else 0.45f
                    drawRect(
                        color = blockColor.copy(alpha = alpha),
                        topLeft = Offset(x, baseY - h),
                        size = Size(blockWidth, h)
                    )
                    drawRect(
                        color = blockColor.copy(alpha = 0.3f),
                        topLeft = Offset(x, baseY - maxHeight),
                        size = Size(blockWidth, maxHeight),
                        style = Stroke(width = 1.dp.toPx())
                    )
                }
            }
            IconsaxTwoToneIcon(
                imageVector = icon,
                contentDescription = null,
                iconSize = 18.dp,
                primaryColor = accent, secondaryColor = accent.copy(alpha = 0.5f),
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun BatteryAnimatedIconBadge(
    accent: Color,
    chargingStatus: String,
    levelPercent: Int?
) {
    val isDark = LocalIsDarkTheme.current
    val animationPolicy = LocalAnimationPolicy.current
    val neutral = MaterialTheme.colorScheme.onSurfaceVariant
    val isCharging = chargingStatus.contains("Charging", ignoreCase = true)
    val isFull = (levelPercent ?: 0) >= 100 && !isCharging
    val unavailable = chargingStatus.isBlank() || chargingStatus.equals("Unavailable", ignoreCase = true)
    val duration = when {
        isCharging -> 1200
        isFull -> 2500
        unavailable -> 3400
        else -> 3000
    }
    val progress = rememberLifecycleMotionProgress(
        active = animationPolicy.infiniteAnimationsEnabled,
        durationMillis = duration,
        label = "battery_icon_energy"
    ).value
    val icon = if (isCharging) ImageVector.vectorResource(id = IconsaxR.drawable.twotone_battery_charging) else ImageVector.vectorResource(id = IconsaxR.drawable.twotone_battery_full)

    Surface(
        shape = CircleShape,
        color = accent.copy(alpha = if (isDark) 0.16f else 0.10f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.40f)),
        modifier = Modifier.size(32.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                // Battery outline
                val bodyW = size.width * 0.55f
                val bodyH = size.height * 0.62f
                val bodyLeft = (size.width - bodyW) / 2f
                val bodyTop = (size.height - bodyH) / 2f + 2.dp.toPx()
                val corner = 2.dp.toPx()
                // terminal nub
                val nubW = bodyW * 0.35f
                val nubH = 2.dp.toPx()
                drawRect(
                    color = (if (isCharging) accent else neutral).copy(alpha = 0.5f),
                    topLeft = Offset(bodyLeft + (bodyW - nubW) / 2f, bodyTop - nubH),
                    size = Size(nubW, nubH)
                )
                // body outline
                drawRect(
                    color = (if (isCharging) accent else neutral).copy(alpha = 0.4f),
                    topLeft = Offset(bodyLeft, bodyTop),
                    size = Size(bodyW, bodyH),
                    style = Stroke(width = 1.dp.toPx())
                )
                // segments inside (4 horizontal bars)
                val segCount = 4
                val segGap = 1.dp.toPx()
                val innerLeft = bodyLeft + 2.dp.toPx()
                val innerRight = bodyLeft + bodyW - 2.dp.toPx()
                val innerW = innerRight - innerLeft
                val innerTop = bodyTop + 2.dp.toPx()
                val innerH = bodyH - 4.dp.toPx()
                val segH = (innerH - (segCount - 1) * segGap) / segCount
                val level = (levelPercent ?: 50).coerceIn(0, 100) / 100f
                for (i in 0 until segCount) {
                    val segBottom = innerTop + innerH - i * (segH + segGap) - segGap
                    val segTop = segBottom - segH
                    // fill state
                    val segThreshold = (i + 1).toFloat() / segCount
                    val filled = when {
                        isFull -> true
                        isCharging -> {
                            val phase = (progress * segCount).toInt().coerceIn(0, segCount)
                            i < phase
                        }
                        else -> level >= segThreshold
                    }
                    val segColor = if (filled) {
                        if (isCharging) accent else accent.copy(alpha = 0.7f)
                    } else {
                        neutral.copy(alpha = 0.25f)
                    }
                    if (filled) {
                        drawRect(
                            color = segColor,
                            topLeft = Offset(innerLeft, segTop),
                            size = Size(innerW, segH)
                        )
                    }
                }
                // Energy flow: moving bright bar
                if (isCharging && !isFull) {
                    val flowPhase = progress
                    val flowY = bodyTop + bodyH - (bodyH * flowPhase)
                    drawRect(
                        color = accent.copy(alpha = 0.9f),
                        topLeft = Offset(innerLeft, flowY.coerceIn(innerTop, innerTop + innerH - 2.dp.toPx())),
                        size = Size(innerW, 2.dp.toPx())
                    )
                } else if (!isCharging && !isFull && !unavailable) {
                    // discharging: gentle downward fade, top segment pulses
                    val fade = 0.5f + 0.5f * kotlin.math.sin(progress * 2f * kotlin.math.PI).toFloat()
                    drawRect(
                        color = neutral.copy(alpha = 0.15f * fade),
                        topLeft = Offset(innerLeft, innerTop),
                        size = Size(innerW, segH)
                    )
                }
            }
            IconsaxTwoToneIcon(
                imageVector = icon,
                contentDescription = null,
                iconSize = 18.dp,
                primaryColor = accent, secondaryColor = accent.copy(alpha = 0.5f),
                modifier = Modifier.size(18.dp)
            )
        }
    }
}
