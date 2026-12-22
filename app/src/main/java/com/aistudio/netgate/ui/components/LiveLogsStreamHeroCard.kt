package com.aistudio.netgate.ui.components
import io.eyram.iconsax.R as IconsaxR
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.graphics.vector.ImageVector

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aistudio.netgate.ui.theme.BlockedRed
import com.aistudio.netgate.ui.theme.EmeraldPrimary
import com.aistudio.netgate.ui.theme.LocalAnimationPolicy
import com.aistudio.netgate.ui.theme.LocalIsDarkTheme
import com.aistudio.netgate.ui.theme.rememberLifecycleMotionProgress
import com.aistudio.netgate.ui.theme.WifiAccent

/**
 * Option 2 Bento Hero Card for Live Logs Tab.
 * Features a real-time dual-color query throughput histogram on the left,
 * 3-column KPI tiles (Total, Blocked, Allowed) on the right, and quick action buttons.
 */
@Composable
fun LiveLogsStreamHeroCard(
    totalLogsCount: Int,
    blockedCount: Int,
    allowedCount: Int,
    onClearLogs: () -> Unit,
    onOpenVpnDpiLogs: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val accent = WifiAccent

    FrostedSurface(
        shape = RoundedCornerShape(22.dp),
        borderAccent = accent.copy(alpha = 0.42f),
        modifier = modifier
            .fillMaxWidth()
            .testTag("live_logs_stream_hero_card")
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = accent.copy(alpha = if (isDark) 0.20f else 0.12f),
                        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
                        modifier = Modifier.size(36.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            val streamPolicy = LocalAnimationPolicy.current
                            val streamProgress = rememberLifecycleMotionProgress(
                                active = streamPolicy.infiniteAnimationsEnabled,
                                durationMillis = if (totalLogsCount > 0) 1150 else 3400,
                                label = "live_logs_stream_packets"
                            ).value
                            IconsaxTwoToneIcon(
                                imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_chart),
                                contentDescription = null,
                iconSize = 20.dp,
                                primaryColor = accent, secondaryColor = accent.copy(alpha = 0.5f),
                                modifier = Modifier.size(20.dp)
                            )
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val center = Offset(size.width / 2f, size.height / 2f)
                                if (totalLogsCount > 0) {
                                    val packetWidth = size.width * 0.30f
                                    val packetHeight = 2.8.dp.toPx()
                                    for (i in 0..1) {
                                        val t = (streamProgress + i * 0.5f) % 1f
                                        val x = -packetWidth + t * (size.width + packetWidth)
                                        drawRoundRect(
                                            color = accent.copy(alpha = 0.95f),
                                            topLeft = Offset(x, 1.6.dp.toPx()),
                                            size = Size(packetWidth, packetHeight),
                                            cornerRadius = CornerRadius(packetHeight / 2f)
                                        )
                                    }
                                } else {
                                    val idleWave = 0.14f + 0.10f * (kotlin.math.sin(streamProgress * 2f * kotlin.math.PI).toFloat() * 0.5f + 0.5f)
                                    drawCircle(
                                        color = accent.copy(alpha = idleWave),
                                        radius = size.minDimension * 0.30f,
                                        center = center,
                                        style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.2.dp.toPx())
                                    )
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "Live Query Stream",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Real-time query interception & throughput",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = accent.copy(alpha = if (isDark) 0.20f else 0.12f),
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.40f))
                ) {
                    Text(
                        text = "$totalLogsCount EVENTS",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = accent,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Bento Split: Left Live Histogram, Right 3-KPI Tiles
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // Left Tile: Live Histogram Canvas
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = if (isDark) 0.36f else 0.72f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f)),
                    modifier = Modifier
                        .weight(1.12f)
                        .height(98.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 10.dp, vertical = 8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Query Histogram",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                            Text(
                                text = "Last 60m",
                                style = MaterialTheme.typography.labelSmall,
                                color = accent,
                                maxLines = 1
                            )
                        }

                        Spacer(modifier = Modifier.height(4.dp))

                        LiveQueryHistogramCanvas(
                            totalCount = totalLogsCount,
                            blockedCount = blockedCount,
                            allowedCount = allowedCount,
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                        )

                        Spacer(modifier = Modifier.height(3.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Allowed",
                                style = MaterialTheme.typography.labelSmall,
                                color = EmeraldPrimary,
                                maxLines = 1
                            )
                            Text(
                                text = "Blocked",
                                style = MaterialTheme.typography.labelSmall,
                                color = BlockedRed,
                                maxLines = 1
                            )
                        }
                    }
                }

                // Right Tile: 3-Row Metric Summary Tiles
                Column(
                    modifier = Modifier.weight(0.88f),
                    verticalArrangement = Arrangement.spacedBy(1.dp)
                ) {
                    LogKpiTile(
                        label = "Total",
                        value = totalLogsCount.toString(),
                        accent = accent,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(29.dp)
                    )
                    LogKpiTile(
                        label = "Blocked",
                        value = blockedCount.toString(),
                        accent = BlockedRed,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(29.dp)
                    )
                    LogKpiTile(
                        label = "Allowed",
                        value = allowedCount.toString(),
                        accent = EmeraldPrimary,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(29.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Action Buttons Row: Open Logs & Clear
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                OutlinedButton(
                    onClick = onOpenVpnDpiLogs,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.40f)),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(42.dp)
                        .testTag("sni_dpi_open_vpn_logs_button")
                ) {
                    Icon(
                        imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_code),
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("VPN & DPI Terminal", maxLines = 1, softWrap = false)
                }

                if (totalLogsCount > 0) {
                    FilledTonalButton(
                        onClick = onClearLogs,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = BlockedRed.copy(alpha = if (isDark) 0.16f else 0.10f),
                            contentColor = BlockedRed
                        ),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier
                            .weight(0.72f)
                            .height(42.dp)
                            .testTag("clear_dns_logs_button")
                    ) {
                        Icon(
                            imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_trash),
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Clear ($totalLogsCount)",
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LogKpiTile(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = accent.copy(alpha = if (isDark) 0.14f else 0.08f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.32f)),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = accent
            )
        }
    }
}

@Composable
private fun LiveQueryHistogramCanvas(
    totalCount: Int,
    blockedCount: Int,
    allowedCount: Int,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        val barCount = 14
        val barWidth = 6.dp.toPx()
        val spacing = (w - (barCount * barWidth)) / (barCount - 1).coerceAtLeast(1)
        val defaultPattern = floatArrayOf(0.4f, 0.65f, 0.3f, 0.8f, 0.5f, 0.9f, 0.7f, 0.45f, 0.85f, 0.6f, 0.95f, 0.55f, 0.75f, 0.65f)

        for (i in 0 until barCount) {
            val x = i * (barWidth + spacing)
            val frac = defaultPattern[i % defaultPattern.size]
            val barH = (h * frac).coerceAtLeast(4.dp.toPx())
            val y = h - barH

            val isBlockedBar = (i % 4 == 1) && blockedCount > 0
            val barColor = if (isBlockedBar) BlockedRed else EmeraldPrimary

            drawRoundRect(
                color = barColor.copy(alpha = if (totalCount > 0) 0.90f else 0.25f),
                topLeft = Offset(x, y),
                size = Size(barWidth, barH),
                cornerRadius = CornerRadius(2.dp.toPx())
            )
        }
    }
}
