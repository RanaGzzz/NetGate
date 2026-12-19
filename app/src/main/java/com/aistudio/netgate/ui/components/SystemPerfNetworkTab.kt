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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aistudio.netgate.data.model.ActiveNetworkType
import com.aistudio.netgate.data.model.VisualPerformancePriority
import com.aistudio.netgate.ui.FirewallUiState
import com.aistudio.netgate.ui.theme.BlockedRed
import com.aistudio.netgate.ui.theme.DataAccent
import com.aistudio.netgate.ui.theme.EmeraldPrimary
import com.aistudio.netgate.ui.theme.LocalAnimationPolicy
import com.aistudio.netgate.ui.theme.LocalEffectivePerformancePriority
import com.aistudio.netgate.ui.theme.LocalReducedMotion
import com.aistudio.netgate.ui.theme.rememberLifecycleMotionProgress
import com.aistudio.netgate.ui.theme.rememberMotionActive
import com.aistudio.netgate.ui.theme.WarningAmber
import com.aistudio.netgate.ui.theme.WifiAccent
import kotlin.math.PI
import kotlin.math.sin

private data class SpeedSample(
    val downKbPerSec: Float,
    val upKbPerSec: Float
)

@Suppress("UNUSED_PARAMETER")
@Composable
internal fun NetworkStatsTabContent(
    uiState: FirewallUiState,
    onOpenSelfTest: () -> Unit = {},
    onResetNetworkStats: () -> Unit,
    modifier: Modifier = Modifier
) {
    val t = uiState.liveTelemetry
    val v = uiState.vpnRuntimeState
    val hs = uiState.hotspotProxyState

    val speedSamples = remember { mutableStateListOf<SpeedSample>() }
    LaunchedEffect(t.downloadBytesPerSec, t.uploadBytesPerSec) {
        speedSamples += SpeedSample(
            downKbPerSec = t.downloadBytesPerSec.coerceAtLeast(0L) / 1024f,
            upKbPerSec = t.uploadBytesPerSec.coerceAtLeast(0L) / 1024f
        )
        while (speedSamples.size > 24) {
            speedSamples.removeAt(0)
        }
    }

    val reducedMotion = LocalReducedMotion.current
    val effectivePriority = LocalEffectivePerformancePriority.current
    val motionActive by rememberMotionActive(
        !reducedMotion && effectivePriority != VisualPerformancePriority.BATTERY_EFFICIENCY
    )
    val animateMotion = motionActive && !reducedMotion &&
        effectivePriority != VisualPerformancePriority.BATTERY_EFFICIENCY
    val infinite = rememberInfiniteTransition(label = "networkMotion")
    val wavePhase by if (animateMotion) {
        infinite.animateFloat(
            initialValue = 0f,
            targetValue = (2.0 * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1750),
                repeatMode = RepeatMode.Restart
            ),
            label = "networkSparkWave"
        )
    } else {
        remember { mutableFloatStateOf(0f) }
    }
    val ledPulse by if (animateMotion) {
        infinite.animateFloat(
            initialValue = 0.55f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1250),
                repeatMode = RepeatMode.Reverse
            ),
            label = "networkLedPulse"
        )
    } else {
        remember { mutableFloatStateOf(1f) }
    }

    val netBadgeAccent = when (t.activeNetworkType) {
        ActiveNetworkType.WIFI -> EmeraldPrimary
        ActiveNetworkType.MOBILE_DATA -> DataAccent
        ActiveNetworkType.OTHER -> WifiAccent
        ActiveNetworkType.NONE -> WarningAmber
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("sysperf_network_content"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Card 1: Live Throughput & Usage
        FrostedSurface(
            shape = RoundedCornerShape(22.dp),
            borderAccent = WifiAccent.copy(alpha = 0.50f),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("sysperf_network_stats_card")
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SysPerfCardHeader(
                    title = "Live Throughput & Usage",
                    subtitle = "Real-time speed, Wi-Fi / Mobile mix & session bytes",
                    icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_wifi_square),
                    iconSlot = {
                        LiveThroughputAnimatedIconBadge(
                            icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_wifi_square),
                            downloadAccent = WifiAccent,
                            uploadAccent = DataAccent,
                            downloadBytesPerSec = t.downloadBytesPerSec,
                            uploadBytesPerSec = t.uploadBytesPerSec
                        )
                    },
                    accent = WifiAccent,
                    trailing = {
                        Surface(
                            shape = CircleShape,
                            color = netBadgeAccent.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, netBadgeAccent.copy(alpha = 0.42f))
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(netBadgeAccent.copy(alpha = ledPulse))
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = t.activeNetworkType.name,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = netBadgeAccent,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    NetworkSpeedTile(
                        label = "Live down",
                        value = formatSpeed(t.downloadBytesPerSec),
                        bytesPerSec = t.downloadBytesPerSec,
                        accent = WifiAccent,
                        wavePhase = wavePhase,
                        animate = animateMotion,
                        modifier = Modifier.weight(1f)
                    )
                    NetworkSpeedTile(
                        label = "Live up",
                        value = formatSpeed(t.uploadBytesPerSec),
                        bytesPerSec = t.uploadBytesPerSec,
                        accent = DataAccent,
                        wavePhase = wavePhase + 1.1f,
                        animate = animateMotion,
                        modifier = Modifier.weight(1f)
                    )
                }

                if (speedSamples.size >= 2) {
                    val downValues = speedSamples.map { it.downKbPerSec }
                    val upValues = speedSamples.map { it.upKbPerSec }
                    val maxKb = (downValues + upValues).maxOrNull()?.coerceAtLeast(10f) ?: 10f
                    PerfAreaChart(
                        height = 88.dp,
                        series = listOf(
                            PerfSeries(
                                label = "Download (KB/s)",
                                color = WifiAccent,
                                values = downValues,
                                min = 0f,
                                max = maxKb * 1.15f,
                                filled = true
                            ),
                            PerfSeries(
                                label = "Upload (KB/s)",
                                color = DataAccent,
                                values = upValues,
                                min = 0f,
                                max = maxKb * 1.15f,
                                filled = true
                            )
                        )
                    )
                } else {
                    SysPerfNoteText(
                        "Collecting live throughput samples… Download ${formatSpeed(t.downloadBytesPerSec)} • Upload ${formatSpeed(t.uploadBytesPerSec)}"
                    )
                }

                val todayWifi = t.todayWifiBytes.coerceAtLeast(0L).toFloat()
                val todayMobile = t.todayMobileBytes.coerceAtLeast(0L).toFloat()
                val todayTotal = (todayWifi + todayMobile).coerceAtLeast(1f)
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    PerfStackedBar(
                        barHeight = 12.dp,
                        segments = listOf(
                            PerfSegment("Wi-Fi", todayWifi / todayTotal, WifiAccent),
                            PerfSegment("Mobile", todayMobile / todayTotal, DataAccent)
                        )
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        ChartLegendItem("Wi-Fi ${formatBytes(t.todayWifiBytes)}", WifiAccent)
                        ChartLegendItem("Mobile ${formatBytes(t.todayMobileBytes)}", DataAccent)
                    }
                }

                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                    if (maxWidth >= 290.dp) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                PerfStatusChip(
                                    title = "Session RX",
                                    value = formatBytes(t.sessionRxBytes),
                                    accent = WifiAccent,
                                    modifier = Modifier.weight(1f)
                                )
                                PerfStatusChip(
                                    title = "Session TX",
                                    value = formatBytes(t.sessionTxBytes),
                                    accent = DataAccent,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                PerfStatusChip(
                                    title = "Today Wi-Fi",
                                    value = formatBytes(t.todayWifiBytes),
                                    accent = WifiAccent,
                                    modifier = Modifier.weight(1f)
                                )
                                PerfStatusChip(
                                    title = "Today mobile",
                                    value = formatBytes(t.todayMobileBytes),
                                    accent = DataAccent,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            PerfStatusChip("Session RX", formatBytes(t.sessionRxBytes), WifiAccent, Modifier.fillMaxWidth())
                            PerfStatusChip("Session TX", formatBytes(t.sessionTxBytes), DataAccent, Modifier.fillMaxWidth())
                            PerfStatusChip("Today Wi-Fi", formatBytes(t.todayWifiBytes), WifiAccent, Modifier.fillMaxWidth())
                            PerfStatusChip("Today mobile", formatBytes(t.todayMobileBytes), DataAccent, Modifier.fillMaxWidth())
                        }
                    }
                }
            }
        }

        // Card 2: DNS, Filtering & Engine Matrix
        FrostedSurface(
            shape = RoundedCornerShape(22.dp),
            borderAccent = EmeraldPrimary.copy(alpha = 0.50f),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("sysperf_network_protection_card")
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SysPerfCardHeader(
                    title = "DNS, Filtering & Engine Matrix",
                    subtitle = "Resolver enforcement, ad blocking, proxy & DPI shield",
                    icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_security),
                    iconSlot = {
                        DnsInspectionAnimatedIconBadge(
                            icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_security),
                            accent = EmeraldPrimary,
                            allowedDnsQueries = v.allowedDnsQueriesCount,
                            blockedDnsQueries = v.blockedDnsQueriesCount
                        )
                    },
                    accent = EmeraldPrimary
                )

                val dnsAllowed = v.allowedDnsQueriesCount.toFloat()
                val dnsBlocked = v.blockedDnsQueriesCount.toFloat()
                val dnsTotal = (dnsAllowed + dnsBlocked).coerceAtLeast(1f)
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    PerfStackedBar(
                        barHeight = 12.dp,
                        segments = listOf(
                            PerfSegment("Allowed", dnsAllowed / dnsTotal, EmeraldPrimary),
                            PerfSegment("Blocked", dnsBlocked / dnsTotal, BlockedRed)
                        )
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        ChartLegendItem("DNS allowed ${v.allowedDnsQueriesCount}", EmeraldPrimary)
                        ChartLegendItem("DNS blocked ${v.blockedDnsQueriesCount}", BlockedRed)
                    }
                }

                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                    if (maxWidth >= 290.dp) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                PerfMetricTile(
                                    label = "DNS requests",
                                    value = "${v.allowedDnsQueriesCount} / ${v.blockedDnsQueriesCount}",
                                    accent = EmeraldPrimary,
                                    modifier = Modifier.weight(1f)
                                )
                                PerfMetricTile(
                                    label = "Ads blocked",
                                    value = "${v.blockedAdsCount}",
                                    accent = WifiAccent,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                PerfMetricTile(
                                    label = "Blocked packets",
                                    value = "${v.blockedPacketsCount}",
                                    accent = BlockedRed,
                                    modifier = Modifier.weight(1f)
                                )
                                PerfMetricTile(
                                    label = "DPI bypassed",
                                    value = "${v.dpiBypassedConnectionsCount}",
                                    accent = WarningAmber,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            PerfMetricTile("DNS requests", "${v.allowedDnsQueriesCount} / ${v.blockedDnsQueriesCount}", EmeraldPrimary, Modifier.fillMaxWidth())
                            PerfMetricTile("Ads blocked", "${v.blockedAdsCount}", WifiAccent, Modifier.fillMaxWidth())
                            PerfMetricTile("Blocked packets", "${v.blockedPacketsCount}", BlockedRed, Modifier.fillMaxWidth())
                            PerfMetricTile("DPI bypassed", "${v.dpiBypassedConnectionsCount}", WarningAmber, Modifier.fillMaxWidth())
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("sysperf_network_engine_rows"),
                    verticalArrangement = Arrangement.spacedBy(0.dp)
                ) {
                    NetworkEngineSparkRow(
                        label = "DNS cache (recent)",
                        value = "${v.recentDnsLogs.size} entries",
                        isActive = v.recentDnsLogs.isNotEmpty(),
                        accent = WifiAccent,
                        wavePhase = wavePhase,
                        animate = animateMotion,
                        showDivider = true
                    )
                    NetworkEngineSparkRow(
                        label = "Proxy requests (allowed/blocked)",
                        value = "${v.allowedProxyRequestsCount} / ${v.blockedProxyRequestsCount}",
                        isActive = (v.allowedProxyRequestsCount + v.blockedProxyRequestsCount) > 0L,
                        accent = EmeraldPrimary,
                        wavePhase = wavePhase + 0.7f,
                        animate = animateMotion,
                        showDivider = true
                    )
                    NetworkEngineSparkRow(
                        label = "DPI autopilot learned",
                        value = "${v.dpiAutopilotLearnedCount}",
                        isActive = v.dpiAutopilotLearnedCount > 0,
                        accent = DataAccent,
                        wavePhase = wavePhase + 1.4f,
                        animate = animateMotion,
                        showDivider = true
                    )
                    NetworkEngineSparkRow(
                        label = "QUIC stripped",
                        value = "${v.quicStrippedCount}",
                        isActive = v.quicStrippedCount > 0L,
                        accent = WarningAmber,
                        wavePhase = wavePhase + 2.1f,
                        animate = animateMotion,
                        showDivider = true
                    )
                    NetworkEngineSparkRow(
                        label = "Anti-DNS-poison blocked",
                        value = "${v.antiDnsPoisonBlockedCount}",
                        isActive = v.antiDnsPoisonBlockedCount > 0L,
                        accent = BlockedRed,
                        wavePhase = wavePhase + 2.8f,
                        animate = animateMotion,
                        showDivider = false
                    )
                }
            }
        }

        // Card 3: Hotspot Relay & Controls (NO Diagnostics & Self-Test button)
        FrostedSurface(
            shape = RoundedCornerShape(22.dp),
            borderAccent = DataAccent.copy(alpha = 0.45f),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("sysperf_network_hotspot_card")
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SysPerfCardHeader(
                    title = "Hotspot Relay & Controls",
                    subtitle = "Active tethered clients & relayed session bytes",
                    icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_wifi_square),
                    iconSlot = {
                        HotspotRelayAnimatedIconBadge(
                            icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_wifi_square),
                            accent = WifiAccent,
                            proxyRunning = hs.isProxyRunning,
                            clientCount = hs.clients.size
                        )
                    },
                    accent = WifiAccent
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PerfMetricTile(
                        label = "Hotspot clients",
                        value = "${hs.clients.size}",
                        accent = if (hs.clients.isNotEmpty()) EmeraldPrimary else WifiAccent,
                        modifier = Modifier.weight(1f)
                    )
                    PerfMetricTile(
                        label = "Hotspot relayed",
                        value = formatBytes(hs.totalRelayedBytes),
                        accent = DataAccent,
                        modifier = Modifier.weight(1f)
                    )
                }

                OutlinedButton(
                    onClick = onResetNetworkStats,
                    shape = CircleShape,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("sysperf_reset_network_stats_button")
                ) {
                    Icon(
                        imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_refresh),
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Reset Network Stats",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun LiveThroughputAnimatedIconBadge(
    icon: ImageVector,
    downloadAccent: Color,
    uploadAccent: Color,
    downloadBytesPerSec: Long,
    uploadBytesPerSec: Long
) {
    val policy = LocalAnimationPolicy.current
    val downActive = downloadBytesPerSec > 0L
    val upActive = uploadBytesPerSec > 0L
    val maxRate = maxOf(downloadBytesPerSec, uploadBytesPerSec)
    val duration = when {
        maxRate >= 1_048_576L -> 900
        maxRate >= 131_072L -> 1400
        else -> 2100
    }
    val moving = policy.infiniteAnimationsEnabled && (downActive || upActive)
    val progress = rememberLifecycleMotionProgress(
        active = moving,
        durationMillis = duration,
        initialPhase = 0f,
        label = "throughput_direction_motion"
    ).value
    Surface(
        shape = CircleShape,
        color = WifiAccent.copy(alpha = 0.16f),
        border = BorderStroke(1.dp, WifiAccent.copy(alpha = 0.40f)),
        modifier = Modifier.size(32.dp)
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
            IconsaxTwoToneIcon(
                imageVector = icon,
                contentDescription = null,
                iconSize = 18.dp,
                primaryColor = WifiAccent, secondaryColor = WifiAccent.copy(alpha = 0.5f),
                modifier = Modifier.size(18.dp)
            )
            Canvas(
                modifier = Modifier
                    .size(18.dp)
                    .clipToBounds()
            ) {
                val top = size.height * 0.16f
                val bottom = size.height * 0.84f
                val downX = 1.8.dp.toPx()
                val upX = size.width - 1.8.dp.toPx()
                val trail = (bottom - top) * 0.22f

                // Download: left lane, travels downward only when real download rate is above zero.
                if (downActive) {
                    val y = if (moving) {
                        top + (bottom - top) * progress
                    } else {
                        top + (bottom - top) * 0.5f
                    }
                    drawLine(
                        color = downloadAccent.copy(alpha = 0.55f),
                        start = Offset(downX, (y - trail).coerceAtLeast(top)),
                        end = Offset(downX, y),
                        strokeWidth = 1.5.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                    drawCircle(
                        color = downloadAccent.copy(alpha = 0.95f),
                        radius = 1.5.dp.toPx(),
                        center = Offset(downX, y)
                    )
                } else {
                    drawCircle(
                        color = downloadAccent.copy(alpha = 0.22f),
                        radius = 1.2.dp.toPx(),
                        center = Offset(downX, top + (bottom - top) * 0.5f)
                    )
                }

                // Upload: right lane, travels upward only when real upload rate is above zero.
                if (upActive) {
                    val y = if (moving) {
                        bottom - (bottom - top) * progress
                    } else {
                        bottom - (bottom - top) * 0.5f
                    }
                    drawLine(
                        color = uploadAccent.copy(alpha = 0.55f),
                        start = Offset(upX, (y + trail).coerceAtMost(bottom)),
                        end = Offset(upX, y),
                        strokeWidth = 1.5.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                    drawCircle(
                        color = uploadAccent.copy(alpha = 0.95f),
                        radius = 1.5.dp.toPx(),
                        center = Offset(upX, y)
                    )
                } else {
                    drawCircle(
                        color = uploadAccent.copy(alpha = 0.22f),
                        radius = 1.2.dp.toPx(),
                        center = Offset(upX, bottom - (bottom - top) * 0.5f)
                    )
                }
            }
        }
    }
}

@Composable
private fun DnsInspectionAnimatedIconBadge(
    icon: ImageVector,
    accent: Color,
    allowedDnsQueries: Long,
    blockedDnsQueries: Long
) {
    val policy = LocalAnimationPolicy.current
    val allowedActive = allowedDnsQueries > 0L
    val blockedActive = blockedDnsQueries > 0L
    val hasQueries = allowedActive || blockedActive
    val moving = policy.infiniteAnimationsEnabled && hasQueries
    val progress = rememberLifecycleMotionProgress(
        active = moving,
        durationMillis = if (blockedActive) 1500 else 2000,
        initialPhase = 0.5f,
        label = "dns_inspection_gate"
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
                val midY = size.height * 0.50f
                val left = size.width * 0.12f
                val gateX = size.width * 0.50f
                val right = size.width * 0.88f
                val bottom = size.height * 0.86f
                drawLine(
                    color = accent.copy(alpha = if (hasQueries) 0.55f else 0.25f),
                    start = Offset(gateX, size.height * 0.22f),
                    end = Offset(gateX, size.height * 0.78f),
                    strokeWidth = 1.2.dp.toPx(),
                    cap = StrokeCap.Round
                )
                if (!hasQueries) return@Canvas
                if (!moving) {
                    if (allowedActive) {
                        drawCircle(
                            color = accent.copy(alpha = 0.80f),
                            radius = 1.5.dp.toPx(),
                            center = Offset((gateX + right) * 0.5f, midY)
                        )
                    }
                    if (blockedActive) {
                        drawCircle(
                            color = BlockedRed.copy(alpha = 0.85f),
                            radius = 1.5.dp.toPx(),
                            center = Offset(gateX, (midY + bottom) * 0.5f)
                        )
                    }
                    return@Canvas
                }

                // Inspection probe approaches the filter gate, then allowed queries pass
                // through and blocked queries deflect downward, based on real counters.
                if (progress < 0.5f) {
                    val q = progress * 2f
                    drawCircle(
                        color = accent.copy(alpha = 0.95f),
                        radius = 1.5.dp.toPx(),
                        center = Offset(left + (gateX - left) * q, midY)
                    )
                } else {
                    val q = (progress - 0.5f) * 2f
                    if (allowedActive) {
                        drawCircle(
                            color = accent.copy(alpha = 0.95f),
                            radius = 1.5.dp.toPx(),
                            center = Offset(gateX + (right - gateX) * q, midY)
                        )
                    }
                    if (blockedActive) {
                        val y = midY + (bottom - midY) * q
                        drawLine(
                            color = BlockedRed.copy(alpha = 0.50f),
                            start = Offset(gateX, midY),
                            end = Offset(gateX, y),
                            strokeWidth = 1.2.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                        drawCircle(
                            color = BlockedRed.copy(alpha = 0.95f),
                            radius = 1.5.dp.toPx(),
                            center = Offset(gateX, y)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HotspotRelayAnimatedIconBadge(
    icon: ImageVector,
    accent: Color,
    proxyRunning: Boolean,
    clientCount: Int
) {
    val policy = LocalAnimationPolicy.current
    val relayActive = proxyRunning && clientCount > 0
    val moving = policy.infiniteAnimationsEnabled && relayActive
    val progress = rememberLifecycleMotionProgress(
        active = moving,
        durationMillis = if (clientCount > 1) 1500 else 2000,
        initialPhase = 0f,
        label = "hotspot_relay_broadcast"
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
                val left = size.width * 0.10f
                val right = size.width * 0.88f
                val y = size.height * 0.86f
                drawLine(
                    color = accent.copy(alpha = if (relayActive) 0.28f else 0.20f),
                    start = Offset(left, y),
                    end = Offset(right, y),
                    strokeWidth = 1.dp.toPx(),
                    cap = StrokeCap.Round
                )
                // Never show a moving relay packet or client node when the proxy is off
                // or no clients are connected.
                if (!relayActive) return@Canvas
                drawCircle(
                    color = accent.copy(alpha = 0.65f),
                    radius = 1.2.dp.toPx(),
                    center = Offset(right, y)
                )
                if (!moving) {
                    drawCircle(
                        color = accent.copy(alpha = 0.90f),
                        radius = 1.7.dp.toPx(),
                        center = Offset((left + right) * 0.5f, y)
                    )
                    return@Canvas
                }
                val packetX = left + (right - left) * progress
                drawLine(
                    color = accent.copy(alpha = 0.55f),
                    start = Offset((packetX - 3.dp.toPx()).coerceAtLeast(left), y),
                    end = Offset(packetX, y),
                    strokeWidth = 1.5.dp.toPx(),
                    cap = StrokeCap.Round
                )
                drawCircle(
                    color = accent.copy(alpha = 0.98f),
                    radius = 1.7.dp.toPx(),
                    center = Offset(packetX, y)
                )
            }
        }
    }
}

@Composable
private fun NetworkSpeedTile(
    label: String,
    value: String,
    bytesPerSec: Long,
    accent: Color,
    wavePhase: Float,
    animate: Boolean,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = accent.copy(alpha = 0.10f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.30f)),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier.weight(1f).padding(end = 8.dp),
                verticalArrangement = Arrangement.spacedBy(0.dp)
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = value,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            NetworkSignalSparkbar(
                isActive = bytesPerSec > 0L,
                accent = accent,
                wavePhase = wavePhase,
                animate = animate
            )
        }
    }
}

@Composable
private fun NetworkEngineSparkRow(
    label: String,
    value: String,
    isActive: Boolean,
    accent: Color,
    wavePhase: Float,
    animate: Boolean,
    showDivider: Boolean
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f).padding(end = 8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(if (isActive) accent else accent.copy(alpha = 0.45f))
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                NetworkSignalSparkbar(
                    isActive = isActive,
                    accent = accent,
                    wavePhase = wavePhase,
                    animate = animate
                )
                Text(
                    text = value,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (showDivider) {
            HorizontalDivider(
                thickness = 0.5.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.40f)
            )
        }
    }
}

@Composable
private fun NetworkSignalSparkbar(
    isActive: Boolean,
    accent: Color,
    wavePhase: Float,
    animate: Boolean
) {
    val barColor = if (isActive) accent else accent.copy(alpha = 0.35f)
    Canvas(
        modifier = Modifier
            .width(20.dp)
            .height(14.dp)
    ) {
        val count = 5
        val gap = 1.5.dp.toPx()
        val barW = ((size.width - gap * (count - 1)) / count).coerceAtLeast(1.5.dp.toPx())
        for (i in 0 until count) {
            val base = when (i) {
                0 -> 0.40f
                1 -> 0.72f
                2 -> 0.54f
                3 -> 0.90f
                else -> 0.66f
            }
            val hFrac = when {
                !isActive -> 0.20f
                animate -> (base + 0.24f * sin(wavePhase + i * 0.85f)).coerceIn(0.22f, 1f)
                else -> base
            }
            val bh = size.height * hFrac
            drawRoundRect(
                color = barColor,
                topLeft = Offset(i * (barW + gap), size.height - bh),
                size = Size(barW, bh),
                cornerRadius = CornerRadius(barW / 2f, barW / 2f)
            )
        }
    }
}
