package com.aistudio.netgate.ui.components
import io.eyram.iconsax.R as IconsaxR
import androidx.compose.ui.res.vectorResource

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aistudio.netgate.R
import com.aistudio.netgate.data.model.AdvancedPreferencesState
import com.aistudio.netgate.data.model.VisualPerformancePriority
import com.aistudio.netgate.health.HealthAction
import com.aistudio.netgate.service.LiveServiceId
import com.aistudio.netgate.health.HealthCheckCollector
import com.aistudio.netgate.health.HealthReport
import com.aistudio.netgate.health.HealthSummaryHolder
import com.aistudio.netgate.service.ServiceEventLog
import com.aistudio.netgate.system.CpuDiagnosticEngine
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import com.aistudio.netgate.system.CpuEstimate
import com.aistudio.netgate.system.NetGateResourceSnapshot
import com.aistudio.netgate.system.ResourceWarningInput
import com.aistudio.netgate.system.ResourceWarningPolicy
import com.aistudio.netgate.system.SystemPerformanceState
import com.aistudio.netgate.ui.FirewallUiState
import com.aistudio.netgate.ui.theme.BlockedRed
import com.aistudio.netgate.ui.theme.EmeraldPrimary
import com.aistudio.netgate.ui.theme.LocalAnimationPolicy
import com.aistudio.netgate.ui.theme.LocalEffectivePerformancePriority
import com.aistudio.netgate.ui.theme.LocalReducedMotion
import com.aistudio.netgate.ui.theme.NetGateSwitch
import com.aistudio.netgate.ui.theme.rememberLifecycleMotionProgress
import com.aistudio.netgate.ui.theme.rememberMotionActive
import com.aistudio.netgate.ui.theme.WarningAmber
import com.aistudio.netgate.ui.theme.WifiAccent
import java.util.Locale
import kotlin.math.PI
import kotlin.math.sin

@Suppress("UNUSED_PARAMETER")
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
    onOpenSelfTest: () -> Unit = {},
    advancedPreferences: AdvancedPreferencesState = AdvancedPreferencesState(),
    onHealthAction: (HealthAction) -> Unit = {},
    perfState: SystemPerformanceState = SystemPerformanceState(),
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val runtimeRows = buildRuntimeStatusEntries(uiState)
    LaunchedEffect(Unit) { CpuDiagnosticEngine.start() }
    DisposableEffect(Unit) { onDispose { CpuDiagnosticEngine.stop() } }
    val diagnosticReport by produceState(initialValue = CpuDiagnosticEngine.generateReport()) {
        while (isActive) {
            value = CpuDiagnosticEngine.generateReport()
            delay(2000L)
        }
    }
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

    val reducedMotion = LocalReducedMotion.current
    val effectivePriority = LocalEffectivePerformancePriority.current
    val motionActive by rememberMotionActive(
        !reducedMotion && effectivePriority != VisualPerformancePriority.BATTERY_EFFICIENCY
    )
    val animateMotion = motionActive && !reducedMotion &&
        effectivePriority != VisualPerformancePriority.BATTERY_EFFICIENCY
    val infinite = rememberInfiniteTransition(label = "servicesMotion")
    val wavePhase by if (animateMotion) {
        infinite.animateFloat(
            initialValue = 0f,
            targetValue = (2.0 * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1800),
                repeatMode = RepeatMode.Restart
            ),
            label = "serviceSparkWave"
        )
    } else {
        remember { mutableFloatStateOf(0f) }
    }
    val ledPulse by if (animateMotion) {
        infinite.animateFloat(
            initialValue = 0.55f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1200),
                repeatMode = RepeatMode.Reverse
            ),
            label = "serviceLedPulse"
        )
    } else {
        remember { mutableFloatStateOf(1f) }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("sysperf_services_content"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Card 1: NetGate Health, Live CPU/RAM Telemetry & Complete Resource Warnings
        HealthCheckCard(
            report = healthReport,
            onRecheck = { healthRecheckTick++ },
            onAction = onHealthAction,
            resourceSnapshot = resourceSnapshot,
            warnings = resourceWarnings,
            recoveries = eventCounters.recoveries,
            history = perfState.history,
            diagnosticReport = diagnosticReport
        )

        // Card 2: Active Services Matrix (All 8 Rows with Activity Sparkbars)
        FrostedSurface(
            shape = RoundedCornerShape(22.dp),
            borderAccent = matrixAccent.copy(alpha = 0.50f),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("sysperf_runtime_matrix_card")
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                SysPerfCardHeader(
                    title = "Active Services Matrix",
                    subtitle = "Background engines, tunnel & active protection tasks",
                    icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_setting_2),
                    iconSlot = {
                        ServicesMatrixAnimatedIconBadge(
                            icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_setting_2),
                            accent = matrixAccent,
                            activeCount = healthyCount,
                            totalCount = runtimeRows.size
                        )
                    },
                    accent = matrixAccent,
                    trailing = {
                        SysPerfStatusPill(
                            label = "$healthyCount/${runtimeRows.size} ok",
                            accent = matrixAccent
                        )
                    }
                )

                PerfMeterBar(
                    label = "Services healthy",
                    valueText = "$healthyCount of ${runtimeRows.size}",
                    fraction = healthyCount / runtimeRows.size.coerceAtLeast(1).toFloat(),
                    accent = matrixAccent
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "Service",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1.35f)
                    )
                    Text(
                        text = "Status",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(0.95f)
                    )
                    Text(
                        text = "Action",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.width(78.dp)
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
                    val isServiceActive = row.accent == EmeraldPrimary || row.accent == WifiAccent
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { detailServiceId = row.id.name }
                            .defaultMinSize(minHeight = 48.dp)
                            .padding(vertical = 4.dp, horizontal = 2.dp)
                            .testTag("sysperf_service_row_${row.number}"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1.35f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (isServiceActive || row.accent == BlockedRed) {
                                            row.accent.copy(alpha = ledPulse)
                                        } else {
                                            row.accent
                                        }
                                    )
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "${row.number}. ${row.label}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                            modifier = Modifier.weight(0.95f)
                        ) {
                            ServiceActivitySparkbar(
                                isActive = isServiceActive,
                                accent = row.accent,
                                wavePhase = wavePhase + idx * 0.7f,
                                animate = animateMotion
                            )
                            Text(
                                text = row.status,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Box(
                            modifier = Modifier.width(78.dp),
                            contentAlignment = Alignment.CenterEnd
                        ) {
                            if (row.actionLabel != null && onRowAction != null) {
                                FilledTonalButton(
                                    onClick = onRowAction,
                                    shape = CircleShape,
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                    modifier = Modifier
                                        .defaultMinSize(minHeight = 36.dp)
                                        .widthIn(min = 72.dp)
                                        .minimumInteractiveComponentSize()
                                        .testTag("sysperf_service_action_${row.number}")
                                ) {
                                    Text(
                                        text = row.actionLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            } else {
                                IconsaxTwoToneIcon(
                                    imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_arrow_right),
                                    contentDescription = "Inspect ${row.label}",
                iconSize = 18.dp,
                                    primaryColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f), secondaryColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f).copy(alpha = 0.5f),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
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

        // Card 3: Optimization & Diagnostics (Responsive Controls + Clear History & Battery Usage)
        FrostedSurface(
            shape = RoundedCornerShape(22.dp),
            borderAccent = WarningAmber.copy(alpha = 0.50f),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("sysperf_optimization_card")
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SysPerfCardHeader(
                    title = "Optimization & Diagnostics",
                    subtitle = "Adaptive telemetry pacing, power profile & logs",
                    icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_flash),
                    iconSlot = {
                        OptimizationDiagnosticAnimatedIconBadge(
                            icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_flash),
                            accent = WarningAmber,
                            monitoringActive = perfState.monitoringActive,
                            processCpuPercent = diagnosticReport.processCpuPercent
                        )
                    },
                    accent = WarningAmber
                )

                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                    if (maxWidth >= 290.dp) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            OptimizationSwitchTile(
                                title = "Low power mode",
                                checked = uiState.preferences.lowPowerMode,
                                onCheckedChange = onToggleLowPowerMode,
                                switchTag = "sysperf_low_power_switch",
                                modifier = Modifier.weight(1f)
                            )
                            OptimizationSwitchTile(
                                title = "Deep monitor",
                                checked = uiState.preferences.isDeepMonitorEnabled,
                                onCheckedChange = onToggleDeepMonitor,
                                switchTag = "sysperf_deep_monitor_switch",
                                modifier = Modifier.weight(1f)
                            )
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            OptimizationSwitchTile(
                                title = "Low power mode",
                                checked = uiState.preferences.lowPowerMode,
                                onCheckedChange = onToggleLowPowerMode,
                                switchTag = "sysperf_low_power_switch",
                                modifier = Modifier.fillMaxWidth()
                            )
                            OptimizationSwitchTile(
                                title = "Deep monitor",
                                checked = uiState.preferences.isDeepMonitorEnabled,
                                onCheckedChange = onToggleDeepMonitor,
                                switchTag = "sysperf_deep_monitor_switch",
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PerfStatusChip(
                        title = "Adaptive monitoring",
                        value = if (perfState.monitoringActive) "Active" else "Inactive",
                        accent = if (perfState.monitoringActive) EmeraldPrimary else MaterialTheme.colorScheme.outline,
                        modifier = Modifier.weight(1f)
                    )
                    PerfStatusChip(
                        title = "Background monitoring",
                        value = "Foreground only",
                        accent = WifiAccent,
                        modifier = Modifier.weight(1f)
                    )
                }

                SysPerfNoteText("Benchmark results are labeled separately from device measurements; no specific battery savings are claimed.")

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OutlinedButton(
                        onClick = onClearHistory,
                        shape = CircleShape,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("sysperf_services_clear_history_button")
                    ) {
                        Icon(
                            imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_trash),
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Clear history",
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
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
private fun ServicesMatrixAnimatedIconBadge(
    icon: ImageVector,
    accent: Color,
    activeCount: Int,
    totalCount: Int
) {
    val policy = LocalAnimationPolicy.current
    val safeTotal = totalCount.coerceAtLeast(1)
    val safeActive = activeCount.coerceIn(0, safeTotal)
    val progress = rememberLifecycleMotionProgress(
        active = policy.infiniteAnimationsEnabled && safeActive > 0,
        durationMillis = 1800,
        initialPhase = 0f,
        label = "services_matrix_nodes"
    ).value
    val current = if (policy.infiniteAnimationsEnabled && safeActive > 0) {
        (progress * safeActive).toInt().coerceIn(0, safeActive - 1)
    } else {
        -1
    }
    Surface(
        shape = CircleShape,
        color = accent.copy(alpha = 0.16f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.40f)),
        modifier = Modifier.size(32.dp)
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
            IconsaxTwoToneIcon(
                imageVector = icon,
                contentDescription = null,
                iconSize = 18.dp,
                primaryColor = accent, secondaryColor = accent.copy(alpha = 0.5f),
                modifier = Modifier.size(18.dp)
            )
            Canvas(
                modifier = Modifier
                    .size(18.dp)
                    .clipToBounds()
            ) {
                val left = size.width * 0.10f
                val right = size.width * 0.90f
                val y = size.height * 0.86f
                for (i in 0 until safeTotal) {
                    val x = if (safeTotal == 1) {
                        size.width * 0.5f
                    } else {
                        left + (right - left) * (i.toFloat() / (safeTotal - 1).toFloat())
                    }
                    val active = i < safeActive
                    val isCurrent = i == current
                    drawCircle(
                        color = accent.copy(
                            alpha = when {
                                isCurrent -> 0.98f
                                active -> 0.62f
                                else -> 0.24f
                            }
                        ),
                        radius = (if (isCurrent) 1.5f else if (active) 1.0f else 0.8f).dp.toPx(),
                        center = Offset(x, y)
                    )
                }
            }
        }
    }
}

@Composable
private fun OptimizationDiagnosticAnimatedIconBadge(
    icon: ImageVector,
    accent: Color,
    monitoringActive: Boolean,
    processCpuPercent: Float?
) {
    val policy = LocalAnimationPolicy.current
    val scanning = policy.infiniteAnimationsEnabled && monitoringActive
    val load = processCpuPercent?.let { (it / 100f).coerceIn(0f, 1f) }
    val duration = when {
        load == null -> 2000
        load >= 0.70f -> 1000
        load >= 0.35f -> 1500
        else -> 2000
    }
    val progress = rememberLifecycleMotionProgress(
        active = scanning,
        durationMillis = duration,
        initialPhase = 0f,
        label = "optimization_diagnostic_scan"
    ).value
    Surface(
        shape = CircleShape,
        color = accent.copy(alpha = 0.16f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.40f)),
        modifier = Modifier.size(32.dp)
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
            IconsaxTwoToneIcon(
                imageVector = icon,
                contentDescription = null,
                iconSize = 18.dp,
                primaryColor = accent, secondaryColor = accent.copy(alpha = 0.5f),
                modifier = Modifier.size(18.dp)
            )
            Canvas(
                modifier = Modifier
                    .size(18.dp)
                    .clipToBounds()
            ) {
                val x0 = size.width * 0.12f
                val x1 = size.width * 0.88f
                val scanY = if (scanning) {
                    size.height * (0.14f + 0.72f * progress)
                } else {
                    size.height * 0.50f
                }
                if (scanning) {
                    val trailY = (scanY - 2.2.dp.toPx()).coerceAtLeast(0f)
                    drawLine(
                        color = accent.copy(alpha = 0.38f),
                        start = Offset(x0, trailY),
                        end = Offset(x1, trailY),
                        strokeWidth = 1.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }
                drawLine(
                    color = accent.copy(alpha = if (monitoringActive) 0.95f else 0.28f),
                    start = Offset(x0, scanY),
                    end = Offset(x1, scanY),
                    strokeWidth = 1.6.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
        }
    }
}

@Composable
private fun ServiceActivitySparkbar(
    isActive: Boolean,
    accent: Color,
    wavePhase: Float,
    animate: Boolean
) {
    val barColor = if (isActive) accent else accent.copy(alpha = 0.45f)
    Canvas(
        modifier = Modifier
            .width(20.dp)
            .height(14.dp)
    ) {
        val barCount = 5
        val gap = 1.5.dp.toPx()
        val barW = ((size.width - gap * (barCount - 1)) / barCount).coerceAtLeast(1.5.dp.toPx())
        for (i in 0 until barCount) {
            val baseProfile = when (i) {
                0 -> 0.42f
                1 -> 0.78f
                2 -> 0.56f
                3 -> 0.92f
                else -> 0.64f
            }
            val heightFrac = when {
                !isActive -> 0.22f
                animate -> {
                    val osc = 0.25f * sin(wavePhase + i * 0.9f)
                    (baseProfile + osc).coerceIn(0.24f, 1f)
                }
                else -> baseProfile
            }
            val bh = size.height * heightFrac
            drawRoundRect(
                color = barColor,
                topLeft = Offset(i * (barW + gap), size.height - bh),
                size = Size(barW, bh),
                cornerRadius = CornerRadius(barW / 2f, barW / 2f)
            )
        }
    }
}

@Composable
private fun OptimizationSwitchTile(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    switchTag: String,
    modifier: Modifier = Modifier
) {
    val accent = if (checked) EmeraldPrimary else BlockedRed
    val switchLabel = stringResource(R.string.cd_sysperf_optimization_switch, title)
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = accent.copy(alpha = if (checked) 0.11f else 0.09f),
        border = BorderStroke(1.dp, accent.copy(alpha = if (checked) 0.35f else 0.48f)),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 6.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodySmall.copy(lineHeight = 14.sp),
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (checked) "On" else "Off",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = accent,
                    maxLines = 1
                )
            }
            NetGateSwitch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                compact = true,
                colors = SwitchDefaults.colors(
                    uncheckedThumbColor = BlockedRed,
                    uncheckedTrackColor = BlockedRed.copy(alpha = 0.20f),
                    uncheckedBorderColor = BlockedRed.copy(alpha = 0.65f)
                ),
                auroraUncheckedBorderColor = BlockedRed.copy(alpha = 0.65f),
                auroraUncheckedTrackColor = BlockedRed.copy(alpha = 0.20f),
                modifier = Modifier
                    .semantics { contentDescription = switchLabel }
                    .testTag(switchTag)
            )
        }
    }
}

