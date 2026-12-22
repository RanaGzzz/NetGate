package com.aistudio.netgate.ui.components
import io.eyram.iconsax.R as IconsaxR
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.graphics.vector.ImageVector

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aistudio.netgate.data.model.ActiveNetworkType
import com.aistudio.netgate.data.model.LiveNetworkTelemetry
import com.aistudio.netgate.data.model.StatusBarSpeedStyle
import com.aistudio.netgate.data.model.ThroughputSample
import com.aistudio.netgate.data.model.formatDataBytes
import com.aistudio.netgate.data.model.formatSpeedBytesPerSec
import com.aistudio.netgate.ui.theme.DataAccent
import com.aistudio.netgate.ui.theme.EmeraldPrimary
import com.aistudio.netgate.ui.theme.LocalIsDarkTheme
import com.aistudio.netgate.ui.theme.WarningAmber
import com.aistudio.netgate.ui.theme.WifiAccent

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SystemNetworkMonitorCard(
    telemetry: LiveNetworkTelemetry,
    isStatusBarSpeedEnabled: Boolean,
    statusBarSpeedStyle: StatusBarSpeedStyle,
    showStatusBarDailyUsage: Boolean,
    onToggleStatusBarSpeed: (Boolean) -> Unit,
    onSelectStatusBarStyle: (StatusBarSpeedStyle) -> Unit,
    onToggleShowDailyUsage: (Boolean) -> Unit,
    onResetSessionStats: () -> Unit,
    onOpenSitesAndSecurity: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val isOnline = telemetry.activeNetworkType != ActiveNetworkType.NONE
    val networkLabel = when (telemetry.activeNetworkType) {
        ActiveNetworkType.WIFI -> "Wi-Fi"
        ActiveNetworkType.MOBILE_DATA -> "Mobile Data"
        ActiveNetworkType.OTHER -> "Ethernet"
        ActiveNetworkType.NONE -> "Offline"
    }
    val ifaceSuffix = telemetry.activeInterfaceName?.takeIf { it.isNotBlank() }?.let { " • $it" }.orEmpty()

    FrostedSurface(
        shape = RoundedCornerShape(24.dp),
        borderAccent = if (isOnline) EmeraldPrimary.copy(alpha = 0.55f) else null,
        tintColor = if (isOnline) {
            EmeraldPrimary.copy(alpha = if (isDark) 0.12f else 0.08f)
        } else {
            null
        },
        modifier = modifier
            .fillMaxWidth()
            .testTag("system_network_monitor_card")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = (if (isOnline) EmeraldPrimary else MaterialTheme.colorScheme.outline)
                            .copy(alpha = 0.18f),
                        modifier = Modifier.size(38.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            val isDarkLocal = isDark
                            val animationPolicy = com.aistudio.netgate.ui.theme.LocalAnimationPolicy.current
                            val progress = com.aistudio.netgate.ui.theme.rememberLifecycleMotionProgress(
                                active = animationPolicy.infiniteAnimationsEnabled,
                                durationMillis = 1600,
                                label = "net_monitor_icon"
                            ).value
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val center = Offset(size.width / 2f, size.height / 2f)
                                val hasDown = telemetry.downloadBytesPerSec > 0
                                val hasUp = telemetry.uploadBytesPerSec > 0
                                // incoming (down) indicator moves downward
                                val downPhase = progress
                                val downY = center.y + (size.height * 0.28f) * kotlin.math.sin(downPhase * 2f * kotlin.math.PI).toFloat()
                                if (hasDown || !isOnline.not()) {
                                    val downAlpha = if (hasDown) 0.75f else 0.25f
                                    drawCircle(
                                        color = EmeraldPrimary.copy(alpha = downAlpha),
                                        radius = 2.4.dp.toPx(),
                                        center = Offset(center.x - 6.dp.toPx(), downY)
                                    )
                                }
                                // outgoing (up) indicator moves upward
                                val upPhase = (progress + 0.5f) % 1f
                                val upY = center.y - (size.height * 0.28f) * kotlin.math.sin(upPhase * 2f * kotlin.math.PI).toFloat()
                                if (hasUp || !isOnline.not()) {
                                    val upAlpha = if (hasUp) 0.75f else 0.25f
                                    drawCircle(
                                        color = WarningAmber.copy(alpha = upAlpha),
                                        radius = 2.4.dp.toPx(),
                                        center = Offset(center.x + 6.dp.toPx(), upY)
                                    )
                                }
                            }
                            IconsaxTwoToneIcon(
                                imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_activity),
                                contentDescription = "Live system network monitor",
                iconSize = 20.dp,
                                primaryColor = if (isOnline) EmeraldPrimary else MaterialTheme.colorScheme.onSurfaceVariant, secondaryColor = if (isOnline) EmeraldPrimary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "System Network Monitor",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        // The LIVE badge lives on the interface line, not next to the title: on narrow
                        // screens it was squeezed beside the long title and rendered as vertical text.
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "$networkLabel$ifaceSuffix",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Surface(
                                shape = CircleShape,
                                color = if (isOnline) {
                                    EmeraldPrimary.copy(alpha = 0.20f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant
                                }
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(
                                                if (isOnline) EmeraldPrimary else MaterialTheme.colorScheme.outline
                                            )
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "LIVE",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = if (isOnline) EmeraldPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }
                    }
                }

                IconButton(
                    onClick = onResetSessionStats,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("reset_live_session_button")
                ) {
                    IconsaxTwoToneIcon(
                        imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_refresh),
                        contentDescription = "Reset live session counters",
                iconSize = 24.dp,
                        primaryColor = MaterialTheme.colorScheme.onSurfaceVariant, secondaryColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Incoming (Download) & Outgoing (Upload) Speed Tiles
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                LiveDirectionTile(
                    label = "Incoming (DL)",
                    speedBytesPerSec = telemetry.downloadBytesPerSec,
                    peakBytesPerSec = telemetry.peakDownloadBytesPerSec,
                    sessionBytes = telemetry.sessionRxBytes,
                    accent = EmeraldPrimary,
                    icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_arrow_down),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("live_incoming_tile")
                )
                LiveDirectionTile(
                    label = "Outgoing (UL)",
                    speedBytesPerSec = telemetry.uploadBytesPerSec,
                    peakBytesPerSec = telemetry.peakUploadBytesPerSec,
                    sessionBytes = telemetry.sessionTxBytes,
                    accent = WarningAmber,
                    icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_arrow_up),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("live_outgoing_tile")
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Real-time Incoming vs Outgoing Throughput Waveform Chart
            LiveThroughputSparkline(
                samples = telemetry.historySamples,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("live_throughput_chart")
            )

            Spacer(modifier = Modifier.height(12.dp))

            // Today's System-Wide Wi-Fi & Mobile Usage (TrafficStats, works without Usage Access)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                TodayTransportPill(
                    title = "Today Wi-Fi",
                    rxBytes = telemetry.todayWifiRxBytes,
                    txBytes = telemetry.todayWifiTxBytes,
                    accent = WifiAccent,
                    icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_wifi),
                    modifier = Modifier.weight(1f)
                )
                TodayTransportPill(
                    title = "Today Mobile",
                    rxBytes = telemetry.todayMobileRxBytes,
                    txBytes = telemetry.todayMobileTxBytes,
                    accent = DataAccent,
                    icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_mobile),
                    modifier = Modifier.weight(1f)
                )
            }

            if (onOpenSitesAndSecurity != null) {
                Spacer(modifier = Modifier.height(10.dp))
                FilledTonalButton(
                    onClick = onOpenSitesAndSecurity,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("open_sites_and_regions_quick_button")
                ) {
                    Icon(
                        imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_global_search),
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Inspect Live Sites, Countries & Security")
                }
            }


        }
    }
}

@Composable
private fun LiveDirectionTile(
    label: String,
    speedBytesPerSec: Long,
    peakBytesPerSec: Long,
    sessionBytes: Long,
    accent: Color,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = accent.copy(alpha = 0.11f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.34f)),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconsaxTwoToneIcon(
                    imageVector = icon,
                    contentDescription = null,
                iconSize = 16.dp,
                    primaryColor = accent, secondaryColor = accent.copy(alpha = 0.5f),
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = formatSpeedBytesPerSec(speedBytesPerSec),
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Peak ${formatSpeedBytesPerSec(peakBytesPerSec)} • ${formatDataBytes(sessionBytes)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun TodayTransportPill(
    title: String,
    rxBytes: Long,
    txBytes: Long,
    accent: Color,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = accent.copy(alpha = 0.10f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.28f)),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconsaxTwoToneIcon(
                    imageVector = icon,
                    contentDescription = null,
                iconSize = 14.dp,
                    primaryColor = accent, secondaryColor = accent.copy(alpha = 0.5f),
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = "↓ ${formatDataBytes(rxBytes)}  •  ↑ ${formatDataBytes(txBytes)}",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun LiveThroughputSparkline(
    samples: List<ThroughputSample>,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val scaleBytes = (samples.maxOfOrNull { maxOf(it.rxBytesPerSec, it.txBytesPerSec) }?.let { maxOf(it, 16_384L) } ?: 16_384L)
        .coerceAtLeast(1L)
    val maxScale = scaleBytes.toFloat()
    val gridColor = if (isDark) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.08f)

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (isDark) Color.Black.copy(alpha = 0.20f) else Color.White.copy(alpha = 0.52f),
        border = BorderStroke(1.dp, gridColor),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LegendDotLabel(color = EmeraldPrimary, text = "↓ Incoming")
                    LegendDotLabel(color = WarningAmber, text = "↑ Outgoing")
                }
                Text(
                    text = "Scale: ${formatSpeedBytesPerSec(scaleBytes)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(84.dp)
            ) {
                val width = size.width
                val height = size.height
                val topPad = 4.dp.toPx()
                val bottomPad = 4.dp.toPx()
                val usableHeight = (height - topPad - bottomPad).coerceAtLeast(1f)

                val dash = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
                listOf(0f, 0.5f, 1f).forEach { frac ->
                    val y = topPad + usableHeight * frac
                    drawLine(
                        color = gridColor,
                        start = Offset(0f, y),
                        end = Offset(width, y),
                        strokeWidth = 1.dp.toPx(),
                        pathEffect = if (frac == 1f) null else dash
                    )
                }

                val slotCount = 45
                val availableCount = samples.size.coerceAtMost(slotCount)
                if (availableCount < 2) {
                    return@Canvas
                }

                val stepX = width / (slotCount - 1).toFloat()
                val startIndex = slotCount - availableCount
                val rxPoints = mutableListOf<Pair<Float, Float>>()
                val txPoints = mutableListOf<Pair<Float, Float>>()

                samples.takeLast(availableCount).forEachIndexed { localIndex, sample ->
                    val slotIndex = startIndex + localIndex
                    val x = slotIndex * stepX
                    val rxRatio = (sample.rxBytesPerSec.toFloat() / maxScale).coerceIn(0f, 1f)
                    val txRatio = (sample.txBytesPerSec.toFloat() / maxScale).coerceIn(0f, 1f)
                    rxPoints += x to (topPad + usableHeight * (1f - rxRatio))
                    txPoints += x to (topPad + usableHeight * (1f - txRatio))
                }

                val rxPath = Path()
                val rxFillPath = Path()
                val txPath = Path()

                rxPoints.forEachIndexed { index, (x, y) ->
                    if (index == 0) {
                        rxPath.moveTo(x, y)
                        rxFillPath.moveTo(x, topPad + usableHeight)
                        rxFillPath.lineTo(x, y)
                    } else {
                        val (prevX, prevY) = rxPoints[index - 1]
                        val midX = (prevX + x) / 2f
                        rxPath.cubicTo(midX, prevY, midX, y, x, y)
                        rxFillPath.lineTo(x, y)
                    }
                    if (index == rxPoints.lastIndex) {
                        rxFillPath.lineTo(x, topPad + usableHeight)
                        rxFillPath.close()
                    }
                }

                txPoints.forEachIndexed { index, (x, y) ->
                    if (index == 0) {
                        txPath.moveTo(x, y)
                    } else {
                        val (prevX, prevY) = txPoints[index - 1]
                        val midX = (prevX + x) / 2f
                        txPath.cubicTo(midX, prevY, midX, y, x, y)
                    }
                }

                drawPath(
                    path = rxFillPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            EmeraldPrimary.copy(alpha = 0.28f),
                            EmeraldPrimary.copy(alpha = 0.02f)
                        )
                    )
                )
                drawPath(
                    path = rxPath,
                    color = EmeraldPrimary,
                    style = Stroke(
                        width = 2.2.dp.toPx(),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round
                    )
                )
                drawPath(
                    path = txPath,
                    color = WarningAmber,
                    style = Stroke(
                        width = 1.8.dp.toPx(),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round
                    )
                )
            }
        }
    }
}

@Composable
private fun LegendDotLabel(color: Color, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(modifier = Modifier.width(5.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
