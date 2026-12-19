package com.aistudio.netgate.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.vectorResource
import io.eyram.iconsax.R as IconsaxR
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aistudio.netgate.data.model.AdvancedPreferencesState
import com.aistudio.netgate.data.model.HotspotClientInfo
import com.aistudio.netgate.data.model.HotspotFilterProfile
import com.aistudio.netgate.data.model.HotspotProxyRuntimeState
import com.aistudio.netgate.data.model.formatDataBytes
import com.aistudio.netgate.ui.theme.BlockedRed
import com.aistudio.netgate.ui.theme.DataAccent
import com.aistudio.netgate.ui.theme.EmeraldPrimary
import com.aistudio.netgate.ui.theme.LocalAnimationPolicy
import com.aistudio.netgate.ui.theme.LocalIsDarkTheme
import com.aistudio.netgate.ui.theme.rememberLifecycleMotionProgress
import com.aistudio.netgate.ui.theme.NetGateSwitch
import com.aistudio.netgate.ui.theme.WarningAmber
import com.aistudio.netgate.ui.theme.WifiAccent

/**
 * Option 2 Violet Bento Hotspot Security & QR card:
 * Side-by-side QR quick setup & VPN/Approval toggles, PAC URL copy bar,
 * clear connected-device description, and per-device approval/profile/speed rules.
 */
@Composable
fun HotspotSecurityCard(
    hotspotState: HotspotProxyRuntimeState,
    advanced: AdvancedPreferencesState,
    onToggleShareActiveTunnel: (Boolean) -> Unit,
    onToggleRequireApproval: (Boolean) -> Unit,
    onApproveClient: (String) -> Unit,
    onBlockClient: (String) -> Unit,
    onSetClientProfile: (String, HotspotFilterProfile) -> Unit,
    onSetClientSpeedLimit: (String, Long) -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    val context = LocalContext.current
    val pacUrl = "http://${hotspotState.suggestedProxyHost}:${hotspotState.activePort}/proxy.pac"
    val headerAccent = if (advanced.hotspotRequireApproval) WarningAmber else DataAccent
    var qrExpanded by rememberSaveable { mutableStateOf(false) }

    FrostedSurface(
        shape = RoundedCornerShape(22.dp),
        borderAccent = DataAccent.copy(alpha = 0.65f),
        glowAccent = DataAccent,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("hotspot_security_card")
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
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
                        color = headerAccent.copy(alpha = if (isDark) 0.18f else 0.12f),
                        border = BorderStroke(1.dp, headerAccent.copy(alpha = 0.38f)),
                        modifier = Modifier.size(38.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            val requireApproval = advanced.hotspotRequireApproval
                            val animationPolicy = LocalAnimationPolicy.current
                            val progress = rememberLifecycleMotionProgress(
                                active = animationPolicy.infiniteAnimationsEnabled,
                                durationMillis = if (requireApproval) 1700 else 2600,
                                label = "hotspot_security_icon"
                            ).value
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val center = Offset(size.width / 2f, size.height / 2f)
                                val radius = size.minDimension / 2f * 0.62f
                                // shield inspection ring
                                val ringPhase = progress
                                val ringRadius = radius * (0.5f + 0.5f * ringPhase)
                                val ringAlpha = (1f - ringPhase).coerceIn(0f, 1f) * 0.45f
                                if (ringAlpha > 0f) {
                                    drawCircle(
                                        color = headerAccent.copy(alpha = ringAlpha),
                                        radius = ringRadius,
                                        center = center,
                                        style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.4.dp.toPx())
                                    )
                                }
                                // deflection indicator only when approval (protection) enabled
                                if (requireApproval) {
                                    val deflectionPhase = (progress * 2f) % 1f
                                    val dx = center.x + radius * 0.5f * kotlin.math.cos(deflectionPhase * 2f * kotlin.math.PI).toFloat()
                                    val dy = center.y + radius * 0.5f * kotlin.math.sin(deflectionPhase * 2f * kotlin.math.PI).toFloat()
                                    drawCircle(
                                        color = WarningAmber.copy(alpha = 0.7f),
                                        radius = 2.2.dp.toPx(),
                                        center = Offset(dx, dy)
                                    )
                                }
                            }
                            IconsaxTwoToneIcon(
                                imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_security),
                                contentDescription = null,
                                primaryColor = headerAccent,
                                secondaryColor = headerAccent.copy(alpha = 0.5f),
                                iconSize = 20.dp,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Hotspot Security & Device Rules",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "QR quick setup, VPN tunnel & per-device rules",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = headerAccent.copy(alpha = if (isDark) 0.20f else 0.12f),
                    border = BorderStroke(1.dp, headerAccent.copy(alpha = 0.45f))
                ) {
                    Text(
                        text = if (advanced.hotspotRequireApproval) "Approval ON" else "Open Join",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = headerAccent,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            var qrRefreshCount by remember { mutableStateOf(0) }

            // Option 2 Side-by-Side QR + Security Toggles (expands cleanly when user taps QR to enlarge)
            if (qrExpanded) {
                QrCodeCard(
                    title = "Quick setup QR",
                    subtitle = "Scan from a phone or add the PAC URL on a laptop/TV",
                    content = pacUrl,
                    compactVertical = false,
                    expanded = true,
                    onExpandedChange = { qrExpanded = it },
                    onRefresh = { qrRefreshCount++ },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(10.dp))
                BentoSecurityToggleRow(
                    icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_wifi),
                    title = "Share VPN Tunnel",
                    subtitle = if (hotspotState.isNetGateVpnActive) {
                        "Tethered traffic exits through NetGate VPN"
                    } else {
                        "Route tethered traffic via VPN Hub"
                    },
                    accent = if (advanced.hotspotShareActiveTunnel) DataAccent else MaterialTheme.colorScheme.primary,
                    checked = advanced.hotspotShareActiveTunnel,
                    onCheckedChange = onToggleShareActiveTunnel,
                    testTag = "hotspot_share_tunnel_toggle"
                )
                Spacer(modifier = Modifier.height(8.dp))
                BentoSecurityToggleRow(
                    icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_mobile),
                    title = "New-Device Approval",
                    subtitle = "Hold unknown devices until you allow them",
                    accent = if (advanced.hotspotRequireApproval) WarningAmber else DataAccent,
                    checked = advanced.hotspotRequireApproval,
                    onCheckedChange = onToggleRequireApproval,
                    testTag = "hotspot_require_approval_toggle"
                )
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Max),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    QrCodeCard(
                        title = "Quick setup QR",
                        subtitle = "Scan or tap to enlarge",
                        content = pacUrl,
                        compactVertical = true,
                        expanded = false,
                        onExpandedChange = { qrExpanded = it },
                        onRefresh = { qrRefreshCount++ },
                        modifier = Modifier
                            .width(142.dp)
                            .fillMaxHeight()
                    )

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        BentoSecurityToggleRow(
                            icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_wifi),
                            title = "Share VPN Tunnel",
                            subtitle = if (hotspotState.isNetGateVpnActive) {
                                "Exit via active VPN Hub"
                            } else {
                                "Requires VPN Hub active"
                            },
                            accent = if (advanced.hotspotShareActiveTunnel) DataAccent else MaterialTheme.colorScheme.primary,
                            checked = advanced.hotspotShareActiveTunnel,
                            onCheckedChange = onToggleShareActiveTunnel,
                            testTag = "hotspot_share_tunnel_toggle",
                            compactBento = true,
                            modifier = Modifier.weight(1f)
                        )
                        BentoSecurityToggleRow(
                            icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_mobile),
                            title = "New-Device Approval",
                            subtitle = if (advanced.hotspotRequireApproval) {
                                "Hold unknown joins"
                            } else {
                                "Auto-allow joins"
                            },
                            accent = if (advanced.hotspotRequireApproval) WarningAmber else DataAccent,
                            checked = advanced.hotspotRequireApproval,
                            onCheckedChange = onToggleRequireApproval,
                            testTag = "hotspot_require_approval_toggle",
                            compactBento = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                PacUrlCopyRow(
                    content = pacUrl,
                    onCopy = { copyPacUrl(context, pacUrl) }
                )
            }

            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
            Spacer(modifier = Modifier.height(10.dp))

            // Connected Device Rules Header & Small Description (always visible)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Connected Device Rules",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                val countAccent = if (hotspotState.clients.isNotEmpty()) EmeraldPrimary else WifiAccent
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = countAccent.copy(alpha = if (isDark) 0.18f else 0.12f),
                    border = BorderStroke(1.dp, countAccent.copy(alpha = 0.38f))
                ) {
                    Text(
                        text = "${hotspotState.clients.size} connected",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = countAccent,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Connected devices show here with approval status, filter profile (Standard, Kids, Strict), and speed limit controls.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(8.dp))

            if (hotspotState.clients.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    hotspotState.clients.forEach { client ->
                        HotspotClientRuleRow(
                            client = client,
                            requireApproval = advanced.hotspotRequireApproval,
                            isApproved = client.clientIp in advanced.hotspotApprovedClientIps,
                            onApprove = { onApproveClient(client.clientIp) },
                            onBlock = { onBlockClient(client.clientIp) },
                            onProfileChange = { profile -> onSetClientProfile(client.clientIp, profile) },
                            onSpeedChange = { limit -> onSetClientSpeedLimit(client.clientIp, limit) }
                        )
                    }
                }
            } else {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.45f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp)
                    ) {
                        IconsaxTwoToneIcon(
                            imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_info_circle),
                            contentDescription = null,
                            primaryColor = WifiAccent,
                            secondaryColor = WifiAccent.copy(alpha = 0.5f),
                            iconSize = 16.dp,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "No connected devices detected yet. Connect a device to your hotspot or configure proxy ${hotspotState.suggestedProxyHost}:${hotspotState.activePort} to manage it here.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BentoSecurityToggleRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    accent: Color,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String,
    compactBento: Boolean = false,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.58f),
        border = BorderStroke(
            1.dp,
            if (checked) accent.copy(alpha = 0.48f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.30f)
        ),
        modifier = modifier.fillMaxWidth()
    ) {
        if (compactBento) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 11.dp, vertical = 9.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Surface(
                        shape = CircleShape,
                        color = accent.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
                        modifier = Modifier.size(34.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            IconsaxTwoToneIcon(
                                imageVector = icon,
                                contentDescription = null,
                                primaryColor = accent,
                                secondaryColor = accent.copy(alpha = 0.5f),
                                iconSize = 22.dp,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    NetGateSwitch(
                        checked = checked,
                        onCheckedChange = onCheckedChange,
                        compact = true,
                        modifier = Modifier.testTag(testTag)
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge.copy(lineHeight = 16.sp),
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall.copy(lineHeight = 14.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 6.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = accent.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
                        modifier = Modifier.size(36.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            IconsaxTwoToneIcon(
                                imageVector = icon,
                                contentDescription = null,
                                primaryColor = accent,
                                secondaryColor = accent.copy(alpha = 0.5f),
                                iconSize = 22.dp,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                NetGateSwitch(
                    checked = checked,
                    onCheckedChange = onCheckedChange,
                    compact = true,
                    modifier = Modifier.testTag(testTag)
                )
            }
        }
    }
}

@Composable
private fun HotspotClientRuleRow(
    client: HotspotClientInfo,
    requireApproval: Boolean,
    isApproved: Boolean,
    onApprove: () -> Unit,
    onBlock: () -> Unit,
    onProfileChange: (HotspotFilterProfile) -> Unit,
    onSpeedChange: (Long) -> Unit
) {
    val pending = requireApproval && !isApproved
    val borderTint = when {
        pending -> WarningAmber.copy(alpha = 0.6f)
        client.isManuallyBlocked -> BlockedRed.copy(alpha = 0.55f)
        client.hasProxyTraffic || client.isHotspotConnected -> EmeraldPrimary.copy(alpha = 0.42f)
        else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
    }
    val connectionHint = when {
        pending -> "Pending approval"
        client.isManuallyBlocked -> "Blocked"
        client.hasProxyTraffic -> "Proxy active"
        client.isHotspotConnected -> "Hotspot connected (no proxy traffic yet)"
        else -> "Saved rule"
    }
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.6f),
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(1.dp, borderTint),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = client.displayName,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = buildString {
                            append(client.clientIp)
                            append(" • ")
                            append(connectionHint)
                            append(" • ")
                            append(client.profile.label)
                            append(" • ")
                            append(client.speedLimitLabel)
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                if (pending) {
                    FilledTonalButton(
                        onClick = onApprove,
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                    ) {
                        Text("Allow")
                    }
                } else if (client.isManuallyBlocked) {
                    FilledTonalButton(
                        onClick = onApprove,
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                    ) {
                        Text("Unblock")
                    }
                } else {
                    FilledTonalButton(
                        onClick = onBlock,
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                    ) {
                        Text("Block")
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            val profiles = HotspotFilterProfile.entries
            GlassChipFlowGroup(
                items = profiles.map { profile ->
                    GlassTabItem(label = profile.label)
                },
                selectedIndex = profiles.indexOf(client.profile).takeIf { it >= 0 },
                onSelect = { index -> onProfileChange(profiles[index]) }
            )
            Spacer(modifier = Modifier.height(6.dp))
            val speedOptions = listOf(0L, 2L * 1024 * 1024, 5L * 1024 * 1024, 10L * 1024 * 1024)
            GlassChipFlowGroup(
                items = speedOptions.map { limit ->
                    GlassTabItem(
                        label = if (limit <= 0L) "Unlimited" else formatDataBytes(limit) + "/s"
                    )
                },
                selectedIndex = speedOptions.indexOf(client.speedLimitBytesPerSec).takeIf { it >= 0 },
                onSelect = { index -> onSpeedChange(speedOptions[index]) }
            )
        }
    }
}
