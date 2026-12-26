package com.aistudio.netgate.ui.components
import io.eyram.iconsax.R as IconsaxR
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.graphics.vector.ImageVector

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aistudio.netgate.data.network.LanDevice
import com.aistudio.netgate.data.network.LanScanResult
import com.aistudio.netgate.ui.LanScannerViewModel
import com.aistudio.netgate.ui.theme.BlockedRed
import com.aistudio.netgate.ui.theme.LocalAnimationPolicy
import com.aistudio.netgate.ui.theme.LocalReducedMotion
import com.aistudio.netgate.ui.theme.rememberLifecycleMotionProgress
import com.aistudio.netgate.ui.theme.MotionTokens
import com.aistudio.netgate.ui.theme.WarningAmber

/**
 * User-initiated local network discovery.
 */
@Composable
fun LanScannerCard(
    viewModel: LanScannerViewModel,
    modifier: Modifier = Modifier
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val defaultAccent = MaterialTheme.colorScheme.primary
    val hasError = state.statusMessage != null && state.statusIsError
    val accent = if (hasError) BlockedRed else defaultAccent
    val reducedMotion = LocalReducedMotion.current

    ToolsMockupCardShell(
        title = "LAN Scanner",
        description = "Discover active hosts on your local network",
        accent = accent,
        isActive = state.isScanning,
        hasError = hasError,
        cardTestTag = "lan_scanner_card",
        iconSlot = {
            LanScannerAnimatedIconBadge(
                accent = accent,
                isScanning = state.isScanning,
                discoveredCount = state.result?.devices?.size ?: 0
            )
        },
        modifier = modifier
    ) {
        val localIp = state.network.localIp
        val subnetLabel = if (localIp != null) {
            "$localIp/${state.network.prefixLength} • GW " + (state.network.gatewayIp ?: "unknown")
        } else {
            "No local network address"
        }

        val discoveredCount = state.result?.devices?.size ?: 0
        ToolsTelemetryWell(
            borderColor = if (state.isScanning) accent.copy(alpha = 0.36f)
            else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.24f)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                LanRadarSweepView(
                    devices = state.result?.devices.orEmpty(),
                    isScanning = state.isScanning,
                    accent = accent,
                    reducedMotion = reducedMotion,
                    size = 86.dp
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = if (state.result != null) {
                                "$discoveredCount host${if (discoveredCount == 1) "" else "s"}"
                            } else if (state.isScanning) {
                                "Scanning…"
                            } else {
                                "Ready"
                            },
                            style = MaterialTheme.typography.titleSmall.copy(fontSize = 14.5.sp),
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (state.network.prefixLength > 0 && localIp != null) {
                            Text(
                                text = "/${state.network.prefixLength}",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                                fontWeight = FontWeight.SemiBold,
                                color = accent,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                    Text(
                        text = subnetLabel,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    ToolsVibrantActionPill(
                        label = if (state.isScanning) "Stop" else "Scan",
                        onClick = { if (state.isScanning) viewModel.cancel() else viewModel.scan() },
                        accent = if (state.isScanning) WarningAmber else defaultAccent,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("lan_scanner_action")
                    )
                }
            }
        }

        if (state.isScanning) {
            val total = state.totalHosts.coerceAtLeast(1)
            val progress = (state.scannedHosts.toFloat() / total.toFloat()).coerceIn(0f, 1f)
            NetGateLinearProgressIndicator(
                progress = progress,
                height = 3.dp,
                modifier = Modifier.fillMaxWidth()
            )
        }

        if (state.isScanning || state.statusMessage != null) {
            val statusText = state.statusMessage ?: "Scanned ${state.scannedHosts} / ${state.totalHosts}"
            Text(
                text = statusText,
                style = MaterialTheme.typography.labelSmall,
                color = if (hasError) BlockedRed else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag("lan_scanner_status")
            )
        }

        AnimatedVisibility(
            visible = state.result != null,
            enter = fadeIn(MotionTokens.cleanTween(160, isReducedMotion = reducedMotion)) +
                expandVertically(MotionTokens.emphasisSpring(isReducedMotion = reducedMotion)),
            exit = fadeOut(MotionTokens.cleanTween(100, isReducedMotion = reducedMotion)) +
                shrinkVertically(MotionTokens.emphasisSpring(isReducedMotion = reducedMotion))
        ) {
            state.result?.let { result -> LanScanResultBody(result) }
        }
    }
}

@Composable
private fun LanScanResultBody(result: LanScanResult) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("lan_scanner_result"),
        verticalArrangement = Arrangement.spacedBy(1.dp)
    ) {
        if (result.devices.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = "IP",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(0.32f)
                )
                Text(
                    text = "Status",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(0.24f)
                )
                Text(
                    text = "Hostname",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(0.22f)
                )
                Text(
                    text = "MAC",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.End,
                    modifier = Modifier.weight(0.22f)
                )
            }
            result.devices.forEach { device ->
                LanDeviceTableRow(device)
            }
        } else {
            Text(
                text = "0 devices answered • ${result.probedHosts} probed",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        result.notes.forEach { note ->
            Text(
                text = note,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun LanDeviceTableRow(device: LanDevice) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = device.ip,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp),
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(0.32f)
        )
        Box(modifier = Modifier.weight(0.24f)) {
            val badgeText = if (device.isGateway) "GATEWAY" else if (device.reachable) "ONLINE" else "IDLE"
            val badgeAccent = if (device.isGateway) MaterialTheme.colorScheme.primary else ToolsNeonEmerald
            Surface(
                shape = CircleShape,
                color = badgeAccent.copy(alpha = 0.16f),
                border = BorderStroke(0.75.dp, badgeAccent.copy(alpha = 0.45f))
            ) {
                Text(
                    text = badgeText,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                    fontWeight = FontWeight.Bold,
                    color = badgeAccent,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }
        Text(
            text = device.hostname ?: "unknown",
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(0.22f)
        )
        Text(
            text = device.mac ?: "—",
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.End,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(0.22f)
        )
    }
}

@Composable
private fun LanScannerAnimatedIconBadge(
    accent: Color,
    isScanning: Boolean,
    discoveredCount: Int
) {
    val isDark = com.aistudio.netgate.ui.theme.LocalIsDarkTheme.current
    val animationPolicy = LocalAnimationPolicy.current
    val neutral = MaterialTheme.colorScheme.onSurfaceVariant
    val duration = if (isScanning) 1300 else 3600
    val progress = rememberLifecycleMotionProgress(
        active = animationPolicy.infiniteAnimationsEnabled,
        durationMillis = duration,
        label = "lan_scanner_icon"
    ).value

    Surface(
        shape = CircleShape,
        color = accent.copy(alpha = if (isDark) 0.18f else 0.12f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.38f)),
        modifier = Modifier.size(38.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val center = Offset(size.width / 2f, size.height / 2f)
                val radius = size.minDimension / 2f * 0.62f
                // radar sweep line
                val sweepAngle = (progress * 2f * kotlin.math.PI).toFloat()
                val endX = center.x + radius * kotlin.math.cos(sweepAngle)
                val endY = center.y + radius * kotlin.math.sin(sweepAngle)
                drawLine(
                    color = accent.copy(alpha = 0.75f),
                    start = center,
                    end = Offset(endX, endY),
                    strokeWidth = 1.8.dp.toPx(),
                    cap = androidx.compose.ui.graphics.StrokeCap.Round
                )
                // faint sweep trail
                val trailAngle = sweepAngle - 0.6f
                val trailX = center.x + radius * kotlin.math.cos(trailAngle)
                val trailY = center.y + radius * kotlin.math.sin(trailAngle)
                drawLine(
                    color = accent.copy(alpha = 0.25f),
                    start = center,
                    end = Offset(trailX, trailY),
                    strokeWidth = 4.dp.toPx(),
                    cap = androidx.compose.ui.graphics.StrokeCap.Round
                )
                // device nodes only when discovered
                val nodeCount = discoveredCount.coerceIn(0, 8)
                if (nodeCount > 0) {
                    for (i in 0 until nodeCount) {
                        val angle = (i.toFloat() / nodeCount.coerceAtLeast(1)) * 2f * kotlin.math.PI.toFloat()
                        val nx = center.x + radius * 0.7f * kotlin.math.cos(angle)
                        val ny = center.y + radius * 0.7f * kotlin.math.sin(angle)
                        drawCircle(color = ToolsNeonEmerald, radius = 2.6.dp.toPx(), center = Offset(nx, ny))
                    }
                } else {
                    // idle: faint neutral dots (not discoveries)
                    for (i in 0 until 4) {
                        val angle = (i.toFloat() / 4) * 2f * kotlin.math.PI.toFloat()
                        val nx = center.x + radius * 0.7f * kotlin.math.cos(angle)
                        val ny = center.y + radius * 0.7f * kotlin.math.sin(angle)
                        drawCircle(color = neutral.copy(alpha = 0.25f), radius = 1.8.dp.toPx(), center = Offset(nx, ny))
                    }
                }
            }
            IconsaxTwoToneIcon(
                imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_radar),
                contentDescription = null,
                iconSize = 20.dp,
                primaryColor = accent, secondaryColor = accent.copy(alpha = 0.5f),
                modifier = Modifier.size(20.dp)
            )
        }
    }
}
