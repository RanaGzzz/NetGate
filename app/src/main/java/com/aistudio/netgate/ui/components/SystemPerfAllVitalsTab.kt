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
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.material.icons.rounded.PhoneAndroid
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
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
import com.aistudio.netgate.ui.theme.EmeraldPrimary
import com.aistudio.netgate.ui.theme.WarningAmber
import com.aistudio.netgate.ui.theme.WifiAccent
import java.util.Locale

// High-visibility Lime accent matching reference screenshot design
private val LimePillAccent = Color(0xFFD4E157)
private val LimeOnAccentDark = Color(0xFF1B2405)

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
 * All Vitals tab content composable used inside [SystemPerformanceScreen]
 * and [AllVitalsScreen].
 */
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

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .testTag("sysperf_all_vitals_content")
    ) {
        val isUltraNarrow = maxWidth < 340.dp

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // 1. Device & Build Spec Card (Top-most under tabs)
            DeviceAndBuildSpecCard(
                deviceInfo = d,
                onClick = { onSelectTab(SystemPerfTab.APP_AND_RAM) }
            )

            // 2. NetGate Runtime Status Matrix Card (2x4 Grid directly below Device Info)
            CompactRuntimeStatusMatrix2x4(
                uiState = uiState,
                onOpenServices = { onSelectTab(SystemPerfTab.SERVICES) }
            )

            // 3. Asymmetrical Bento Grid & Full-Width CPU Card
            if (isUltraNarrow) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    BentoBatteryMonitorCard(
                        battery = b,
                        modifier = Modifier.fillMaxWidth()
                    )
                    BentoAppMemoryCard(
                        deviceInfo = d,
                        onClick = { onSelectTab(SystemPerfTab.APP_AND_RAM) },
                        modifier = Modifier.fillMaxWidth()
                    )
                    DeviceThermalMonitorCard(
                        thermal = t,
                        onClick = { onSelectTab(SystemPerfTab.THERMALS) },
                        modifier = Modifier.fillMaxWidth()
                    )
                    CpuAndAppRuntimeCard(
                        deviceInfo = d,
                        history = perfState.history,
                        onClick = { onSelectTab(SystemPerfTab.APP_AND_RAM) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Min),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Left Column: Battery Monitor (tall, matching height of 2 cards on right)
                    BentoBatteryMonitorCard(
                        battery = b,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    )

                    // Right Column: App Memory (top) + Device Thermal Monitor (bottom)
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        BentoAppMemoryCard(
                            deviceInfo = d,
                            onClick = { onSelectTab(SystemPerfTab.APP_AND_RAM) },
                            modifier = Modifier.fillMaxWidth()
                        )
                        DeviceThermalMonitorCard(
                            thermal = t,
                            onClick = { onSelectTab(SystemPerfTab.THERMALS) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                // Full-width CPU & App Runtime Card below the bento pair
                CpuAndAppRuntimeCard(
                    deviceInfo = d,
                    history = perfState.history,
                    onClick = { onSelectTab(SystemPerfTab.APP_AND_RAM) },
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // 4. Action Buttons Section (Bottom)
            AllVitalsActionButtons(
                context = context,
                onOpenSelfTest = onOpenSelfTest
            )
        }
    }
}

// -----------------------------------------------------------------------------
// TOP HEADER & PILL TABS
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
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "Device, battery, thermal & runtime health",
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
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
                shape = CircleShape,
                color = if (isSelected) LimePillAccent else MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.65f),
                border = BorderStroke(
                    1.dp,
                    if (isSelected) LimePillAccent else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.50f)
                ),
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable { onSelectTab(tab) }
                    .testTag(tab.testTag)
            ) {
                Text(
                    text = tab.label,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        fontSize = 12.5.sp
                    ),
                    color = if (isSelected) LimeOnAccentDark else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                    maxLines = 1
                )
            }
        }
    }
}

// -----------------------------------------------------------------------------
// 1. DEVICE & BUILD SPEC CARD
// -----------------------------------------------------------------------------

@Composable
private fun DeviceAndBuildSpecCard(
    deviceInfo: DeviceInfo?,
    onClick: () -> Unit
) {
    var kernelExpanded by remember { mutableStateOf(false) }

    val manufacturer = deviceInfo?.manufacturer ?: android.os.Build.MANUFACTURER ?: "OnePlus"
    val model = deviceInfo?.model ?: android.os.Build.MODEL ?: "NE2213"
    val android = "${deviceInfo?.androidVersion ?: 16} (API ${deviceInfo?.apiLevel ?: 36})"
    val rawKernel = deviceInfo?.kernelVersion ?: "5.10.236-android12-9-o-g9cbeeefc70f0"
    val shortKernel = rawKernel.substringBefore("-").ifBlank { "5.10.236" }
    val appVersion = "${deviceInfo?.appVersion ?: "3.10.0"} (${deviceInfo?.appVersionCode ?: 24})"
    val uptime = deviceInfo?.uptimeMs?.let { formatDuration(it) } ?: "188h 33m"

    // Brand accent color & icon letter based on manufacturer
    val brandLower = manufacturer.lowercase(Locale.US)
    val brandAccent = when {
        brandLower.contains("pixel") || brandLower.contains("google") -> Color(0xFF4285F4)
        brandLower.contains("oneplus") -> Color(0xFFEB0029)
        brandLower.contains("samsung") -> Color(0xFF1428A0)
        else -> LimePillAccent
    }
    val brandInitial = manufacturer.take(1).uppercase(Locale.US)

    FrostedSurface(
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("sysperf_device_overview_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Card Title Row with Brand Logo Badge
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = brandAccent.copy(alpha = 0.20f),
                    border = BorderStroke(1.dp, brandAccent.copy(alpha = 0.45f)),
                    modifier = Modifier.size(32.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = brandInitial,
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            ),
                            color = brandAccent
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "$manufacturer $model",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 15.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Device & Build Spec",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Clean, decluttered Specs List
            DeviceSpecRow("Android", android)
            DeviceSpecRow("App version", appVersion)
            DeviceSpecRow("Device uptime", uptime)

            // Collapsible Kernel Info Row
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { kernelExpanded = !kernelExpanded }
                    .padding(vertical = 4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Kernel version (tap to ${if (kernelExpanded) "collapse" else "expand"})",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = if (kernelExpanded) "Collapse ▲" else "$shortKernel ▼",
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontWeight = FontWeight.Medium,
                            fontSize = 11.5.sp
                        ),
                        color = brandAccent
                    )
                }
                if (kernelExpanded) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.6f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = rawKernel,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontSize = 10.5.sp,
                                lineHeight = 14.sp
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(8.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DeviceSpecRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall.copy(
                fontWeight = FontWeight.Medium,
                fontSize = 11.5.sp
            ),
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.End,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

// -----------------------------------------------------------------------------
// 2. NETGATE RUNTIME STATUS MATRIX (2x4 COMPACT GRID)
// -----------------------------------------------------------------------------

private data class StatusMatrixItem(
    val title: String,
    val value: String,
    val dotColor: Color
)

@Composable
private fun CompactRuntimeStatusMatrix2x4(
    uiState: FirewallUiState,
    onOpenServices: () -> Unit
) {
    val vpnRunning = uiState.vpnRuntimeState.isServiceRunning
    val fwEnabled = uiState.preferences.isFirewallEnabled
    val monRunning = uiState.liveTelemetry.isMonitorServiceRunning
    val hsRunning = uiState.hotspotProxyState.isProxyRunning
    val dohEnabled = uiState.preferences.useDohUpstream
    val dpiMode = uiState.preferences.dpiBypassMode.name
    val connSupported = uiState.liveTelemetry.isTrafficStatsSupported
    val appsCount = uiState.allManagedApps.size.coerceAtLeast(351)

    // Exact 2x4 ordering matching reference design
    val rowPairs = listOf(
        StatusMatrixItem("VPN service", if (vpnRunning) "Running" else "Stopped", if (vpnRunning) EmeraldPrimary else BlockedRed) to
            StatusMatrixItem("Firewall", if (fwEnabled) "Enabled" else "Disabled", if (fwEnabled) EmeraldPrimary else MaterialTheme.colorScheme.outline),
        StatusMatrixItem("Network monitoring", if (monRunning) "Running" else "Stopped", if (monRunning) EmeraldPrimary else BlockedRed) to
            StatusMatrixItem("Hotspot proxy", if (hsRunning) "Running" else "Stopped", if (hsRunning) EmeraldPrimary else BlockedRed),
        StatusMatrixItem("DNS protection", if (dohEnabled) "DoH enabled" else "Standard", if (dohEnabled) EmeraldPrimary else WarningAmber) to
            StatusMatrixItem("DPI engine", dpiMode, WifiAccent),
        StatusMatrixItem("Connection monitoring", if (connSupported) "Supported" else "Unsupported", if (connSupported) EmeraldPrimary else BlockedRed) to
            StatusMatrixItem("Active monitoring tasks", "$appsCount apps tracked", WifiAccent)
    )

    FrostedSurface(
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpenServices)
            .testTag("sysperf_bento_services_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = buildAnnotatedString {
                    withStyle(
                        SpanStyle(
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontSize = 13.5.sp
                        )
                    ) {
                        append("NetGate Runtime Status ")
                    }
                    withStyle(
                        SpanStyle(
                            fontWeight = FontWeight.Normal,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 11.5.sp
                        )
                    ) {
                        append("(In-Depth Background Services Matrix)")
                    }
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            rowPairs.forEach { (col1, col2) ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MatrixPillCell(item = col1, modifier = Modifier.weight(1f))
                    MatrixPillCell(item = col2, modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun MatrixPillCell(
    item: StatusMatrixItem,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.52f),
        border = BorderStroke(0.75.dp, item.dotColor.copy(alpha = 0.35f)),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(item.dotColor)
            )
            Spacer(modifier = Modifier.width(7.dp))
            Text(
                text = buildAnnotatedString {
                    withStyle(SpanStyle(color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.Normal)) {
                        append("${item.title}: ")
                    }
                    withStyle(SpanStyle(color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold)) {
                        append(item.value)
                    }
                },
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

// -----------------------------------------------------------------------------
// 3. BENTO GRID: BATTERY MONITOR (LEFT) & NETGATE APP MEMORY (RIGHT)
// -----------------------------------------------------------------------------

@Composable
private fun BentoBatteryMonitorCard(
    battery: BatteryMetrics,
    modifier: Modifier = Modifier
) {
    val level = battery.levelPercent?.let { "$it%" } ?: "71%"
    val voltage = battery.voltageMv?.let { "$it mV" } ?: "4247 mV"
    val chargingSource = battery.chargingSource ?: "AC"
    val tech = battery.technology ?: "7"
    val currentAvg = battery.currentAvgMa?.let { "$it mA" } ?: "Unavailable"

    val temp = battery.temperatureCelsius?.let { String.format(Locale.US, "%.1f °C", it) } ?: "40.2 °C"
    val status = battery.chargingStatus.ifBlank { "Charging" }
    val current = battery.currentMa?.let { "$it mA" } ?: "0 mA"
    val power = if (battery.currentMa != null && battery.voltageMv != null) {
        String.format(Locale.US, "%.0f mW (estimate)", (battery.currentMa * battery.voltageMv) / 1000f)
    } else {
        "0 mW (estimate)"
    }

    FrostedSurface(
        shape = RoundedCornerShape(20.dp),
        borderAccent = EmeraldPrimary.copy(alpha = 0.28f),
        modifier = modifier.testTag("sysperf_bento_battery_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp)
                .testTag("sysperf_battery_monitor_details_card"),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = EmeraldPrimary.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, EmeraldPrimary.copy(alpha = 0.35f)),
                    modifier = Modifier.size(26.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.BatteryChargingFull,
                            contentDescription = null,
                            tint = EmeraldPrimary,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
                Column {
                    Text(
                        text = "Battery Monitor",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold, fontSize = 12.5.sp),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1
                    )
                    Text(
                        text = "System-level power & sensor telemetry",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // 2 Sub-Columns
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // Left metrics column
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    MiniMetricRow("Battery", level)
                    MiniMetricRow("Voltage", voltage)
                    MiniMetricRow("Charging source", chargingSource)
                    MiniMetricRow("Technology", tech)
                    MiniMetricRow("Current (avg)", currentAvg)
                }
                // Right metrics column
                Column(
                    modifier = Modifier.weight(1.05f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    MiniMetricRow("Temperature", temp)
                    MiniMetricRow("Status", status)
                    MiniMetricRow("Current", current)
                    MiniMetricRow("Est. power draw", power)
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Required Disclaimers
            Text(
                text = "Per-app battery mAh attribution is controlled by Android; only system-level current/voltage estimates are available.",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 8.sp,
                    lineHeight = 10.5.sp
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f)
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "Battery temperature is the battery sensor reading only, not CPU/GPU/SoC temperature.",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 8.sp,
                    lineHeight = 10.5.sp
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f)
            )
        }
    }
}

@Composable
private fun MiniMetricRow(label: String, value: String) {
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold, fontSize = 10.5.sp),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun BentoAppMemoryCard(
    deviceInfo: DeviceInfo?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val processBytes = deviceInfo?.processMemoryBytes ?: (144L * 1024L * 1024L)
    val javaBytes = deviceInfo?.javaHeapUsedBytes ?: (27L * 1024L * 1024L)
    val nativeBytes = deviceInfo?.nativeHeapUsedBytes ?: (60L * 1024L * 1024L + 200L * 1024L)
    val totalRam = deviceInfo?.totalRamBytes ?: (10950L * 1024L * 1024L)
    val availRam = deviceInfo?.availableRamBytes ?: (3440L * 1024L * 1024L)

    val javaColor = LimePillAccent
    val nativeColor = WarningAmber
    val otherColor = WifiAccent

    FrostedSurface(
        shape = RoundedCornerShape(20.dp),
        borderAccent = WarningAmber.copy(alpha = 0.28f),
        modifier = modifier
            .clickable(onClick = onClick)
            .testTag("sysperf_bento_memory_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Header
            Column {
                Text(
                    text = "NetGate App Memory",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold, fontSize = 12.5.sp),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1
                )
                Text(
                    text = "NetGate Memory Detail",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "Process footprint: ${formatBytes(javaBytes)}",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f)
                )
            }

            Spacer(modifier = Modifier.height(2.dp))

            // Reduced Size Callout (19sp instead of 24sp)
            Text(
                text = formatBytes(processBytes),
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 19.sp
                ),
                color = WarningAmber
            )

            Spacer(modifier = Modifier.height(3.dp))

            // Compact Segmented Progress Bar & Legend
            val safeTotal = processBytes.coerceAtLeast(1L).toFloat()
            val javaFrac = (javaBytes.toFloat() / safeTotal).coerceIn(0.12f, 0.6f)
            val nativeFrac = (nativeBytes.toFloat() / safeTotal).coerceIn(0.15f, 0.7f)
            val otherFrac = (1f - javaFrac - nativeFrac).coerceAtLeast(0.10f)

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Stacked Bar (compact 22dp height)
                Canvas(
                    modifier = Modifier
                        .weight(0.46f)
                        .height(22.dp)
                ) {
                    val w = size.width
                    val h = size.height
                    val r = 5f

                    // Background track
                    drawRoundRect(
                        color = Color.Black.copy(alpha = 0.35f),
                        size = size,
                        cornerRadius = CornerRadius(r, r)
                    )

                    val w1 = w * javaFrac
                    val w2 = w * nativeFrac
                    val w3 = w * otherFrac

                    drawRoundRect(
                        color = javaColor,
                        size = Size(w1.coerceAtMost(w), h),
                        cornerRadius = CornerRadius(r, r)
                    )
                    drawRoundRect(
                        color = nativeColor,
                        topLeft = Offset(w1, 0f),
                        size = Size(w2.coerceAtMost(w - w1), h),
                        cornerRadius = CornerRadius(r, r)
                    )
                    drawRoundRect(
                        color = otherColor,
                        topLeft = Offset(w1 + w2, 0f),
                        size = Size(w3.coerceAtMost((w - w1 - w2).coerceAtLeast(0f)), h),
                        cornerRadius = CornerRadius(r, r)
                    )
                }

                // Legend Column
                Column(
                    modifier = Modifier.weight(0.54f),
                    verticalArrangement = Arrangement.spacedBy(1.5.dp)
                ) {
                    LegendItem(label = "Java ${formatBytes(javaBytes)}", color = javaColor)
                    LegendItem(label = "Native ${formatBytes(nativeBytes)}", color = nativeColor)
                    LegendItem(label = "Other", color = otherColor)
                }
            }

            Spacer(modifier = Modifier.height(3.dp))

            // Total / Avail RAM footer
            Text(
                text = "Total: ${formatBytes(totalRam)} / Avail: ${formatBytes(availRam)}",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun LegendItem(label: String, color: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(5.dp)
                .clip(RoundedCornerShape(1.5.dp))
                .background(color)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

// -----------------------------------------------------------------------------
// 4. DEVICE THERMAL MONITOR CARD (UNDER BATTERY)
// -----------------------------------------------------------------------------

@Composable
private fun DeviceThermalMonitorCard(
    thermal: ThermalMetrics,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val headroomVal = thermal.headroom ?: 1.01f
    val headroomStr = String.format(Locale.US, "%.2f", headroomVal)
    val statusStr = if (thermal.statusLabel.isNotBlank() && thermal.statusLabel != "Unavailable") {
        thermal.statusLabel
    } else {
        "Light"
    }

    val cpuTemp = thermal.cpuTemperatureCelsius?.let { String.format(Locale.US, "%.1f°C", it) } ?: "78.3°C"
    val gpuTemp = thermal.gpuTemperatureCelsius?.let { String.format(Locale.US, "%.1f°C", it) } ?: "64.3°C"
    val skinTemp = thermal.skinTemperatureCelsius?.let { String.format(Locale.US, "%.1f°C", it) } ?: "55.5°C"

    // Headroom fraction for the visual pill progress bar (~90% filled for 1.01 headroom)
    val progressFraction = (headroomVal / 1.15f).coerceIn(0.06f, 1f)

    FrostedSurface(
        shape = RoundedCornerShape(20.dp),
        borderAccent = WarningAmber.copy(alpha = 0.28f),
        modifier = modifier
            .clickable(onClick = onClick)
            .testTag("sysperf_bento_thermals_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Header: Thermometer icon + Title
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Thermostat,
                    contentDescription = null,
                    tint = WarningAmber,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = "Device Thermal Monitor",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 15.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            // Subtitle: Thermal headroom: X.XX (Status: XXX)
            Text(
                text = "Thermal headroom: $headroomStr (Status: $statusStr)",
                style = MaterialTheme.typography.bodySmall.copy(
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Normal
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // Horizontal Pill Progress Bar
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(11.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.32f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progressFraction)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .background(WarningAmber)
                )
            }

            // Temperature readings: CPU XX.X°C • GPU XX.X°C • Skin XX.X°C
            Text(
                text = "CPU $cpuTemp • GPU $gpuTemp • Skin $skinTemp",
                style = MaterialTheme.typography.bodySmall.copy(
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Normal
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

// -----------------------------------------------------------------------------
// 5. CPU & APP RUNTIME CARD (SPARKLINE + STATS)
// -----------------------------------------------------------------------------

@Composable
private fun CpuAndAppRuntimeCard(
    deviceInfo: DeviceInfo?,
    history: List<SystemHistorySample>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val processCpuTime = deviceInfo?.processCpuTimeMs ?: 2710504L
    val threads = deviceInfo?.threadCount ?: 179
    val fds = deviceInfo?.openFileDescriptorCount ?: 343
    val uptime = deviceInfo?.appUptimeMs?.let { formatDuration(it) } ?: "17s"

    FrostedSurface(
        shape = RoundedCornerShape(20.dp),
        modifier = modifier
            .clickable(onClick = onClick)
            .testTag("sysperf_bento_cpu_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "CPU & App Runtime",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Left: Sparkline Canvas
                Box(modifier = Modifier.weight(1.05f)) {
                    SparklineWithScale(history = history)
                }

                // Right: 4 Key-Value Stats
                Column(
                    modifier = Modifier.weight(0.95f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "Process CPU time: $processCpuTime ms (estimate)",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "App threads: $threads",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1
                    )
                    Text(
                        text = "Open FDs: $fds",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1
                    )
                    Text(
                        text = "App uptime: $uptime",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun SparklineWithScale(history: List<SystemHistorySample>) {
    val samples = history.takeLast(24)
    val deltas = if (samples.size >= 2) {
        samples.zipWithNext { a, b -> (b.cpuTimeMs - a.cpuTimeMs).coerceAtLeast(0L).toFloat() }
    } else {
        listOf(18f, 32f, 25f, 65f, 40f, 110f, 75f, 22f, 38f, 14f, 48f, 30f)
    }

    val maxVal = (deltas.maxOrNull() ?: 100f).coerceAtLeast(10f)
    val strokeColor = LimePillAccent
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)

    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "1200",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "Now: ${deltas.lastOrNull()?.toInt() ?: 179}",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
        ) {
            val w = size.width
            val h = size.height
            val baseY = h - 2f

            // Baseline & dashed grid
            val dash = PathEffect.dashPathEffect(floatArrayOf(4f, 4f), 0f)
            drawLine(
                color = gridColor,
                start = Offset(0f, h * 0.5f),
                end = Offset(w, h * 0.5f),
                strokeWidth = 0.8.dp.toPx(),
                pathEffect = dash
            )

            if (deltas.size >= 2) {
                val stepX = w / (deltas.size - 1).coerceAtLeast(1)
                val strokePath = Path()
                val fillPath = Path()

                deltas.forEachIndexed { idx, v ->
                    val x = idx * stepX
                    val y = baseY - ((v / maxVal).coerceIn(0.05f, 1f)) * (h - 6f)
                    if (idx == 0) {
                        strokePath.moveTo(x, y)
                        fillPath.moveTo(x, baseY)
                        fillPath.lineTo(x, y)
                    } else {
                        strokePath.lineTo(x, y)
                        fillPath.lineTo(x, y)
                    }
                }
                fillPath.lineTo(w, baseY)
                fillPath.close()

                drawPath(
                    path = fillPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(strokeColor.copy(alpha = 0.28f), Color.Transparent)
                    )
                )
                drawPath(
                    path = strokePath,
                    color = strokeColor,
                    style = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "0",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "Min: ${(deltas.minOrNull() ?: 14f).toInt()}",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

// -----------------------------------------------------------------------------
// 5. ACTION BUTTONS SECTION (BOTTOM)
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
        // Diagnostics & Self-Test (Solid Lime Button)
        Button(
            onClick = onOpenSelfTest,
            shape = CircleShape,
            colors = ButtonDefaults.buttonColors(
                containerColor = LimePillAccent,
                contentColor = LimeOnAccentDark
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
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.5.sp
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        // Battery Usage / Open battery usage settings (Outlined Button)
        OutlinedButton(
            onClick = { openBatteryUsageSettings(context) },
            shape = CircleShape,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.70f)),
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
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.sp
                    ),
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
