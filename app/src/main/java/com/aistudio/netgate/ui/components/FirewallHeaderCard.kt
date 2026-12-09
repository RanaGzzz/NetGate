package com.aistudio.netgate.ui.components

import com.aistudio.netgate.R
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.ui.draw.drawWithCache
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.StateFlow
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.GppGood
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material.icons.rounded.SignalCellularOff
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiLock
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material.icons.rounded.WifiTethering
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aistudio.netgate.data.model.ActiveNetworkType
import com.aistudio.netgate.data.model.BlurEngineStyle
import com.aistudio.netgate.data.model.ConnectionDetails
import com.aistudio.netgate.data.model.LiveNetworkTelemetry
import com.aistudio.netgate.data.model.NetGateThemeStyle
import com.aistudio.netgate.data.model.formatDataBytes
import com.aistudio.netgate.data.model.formatSpeedBytesPerSec
import com.aistudio.netgate.ui.haptics.LocalNetGateHaptics
import com.aistudio.netgate.ui.haptics.NetGateHapticCue
import com.aistudio.netgate.ui.theme.BlockedRed
import com.aistudio.netgate.ui.theme.CloudflareOrange
import com.aistudio.netgate.ui.theme.EmeraldPrimary
import com.aistudio.netgate.ui.theme.LocalBlurEngineConfig
import com.aistudio.netgate.ui.theme.LocalEffectivePerformancePriority
import com.aistudio.netgate.ui.theme.LocalExpressiveMotion
import com.aistudio.netgate.ui.theme.LocalIsDarkTheme
import com.aistudio.netgate.ui.theme.LocalReducedMotion
import com.aistudio.netgate.ui.theme.LocalThemeStyle
import com.aistudio.netgate.ui.theme.MotionTokens
import com.aistudio.netgate.ui.theme.WifiAccent
import com.aistudio.netgate.ui.theme.glassGlow
import com.aistudio.netgate.ui.theme.rememberLifecycleMotionProgress
import com.aistudio.netgate.ui.theme.rememberMotionActive

@Composable
fun FirewallHeaderCard(
    isFirewallActive: Boolean,
    connectionDetails: ConnectionDetails,
    totalAppsCount: Int,
    wifiBlockedCount: Int,
    dataBlockedCount: Int,
    activeBlockedNowCount: Int,
    isAdBlockerEnabled: Boolean = false,
    blockedAdsCount: Long = 0L,
    liveTelemetry: LiveNetworkTelemetry = LiveNetworkTelemetry(),
    liveTelemetryFlow: StateFlow<LiveNetworkTelemetry>? = null,
    isGlobalWifiBlocked: Boolean = false,
    isHotspotProxyActive: Boolean = false,
    isVpnGuardActive: Boolean = false,
    vpnGuardProfileLabel: String = "",
    vpnGuardAccentColor: Color? = null,
    blockedWebsitesCount: Int = 0,
    websiteRulesBadgeText: String = "$blockedWebsitesCount Blocked",
    dnsSummaryLabel: String = "1.1.1.1",
    /** Short self-healing reason when the tunnel failed to establish; null while healthy. */
    tunnelError: String? = null,
    onToggleFirewall: (Boolean) -> Unit,
    onOpenConnectionInfo: () -> Unit,
    onOpenDnsProtection: () -> Unit,
    onOpenSpeedTest: () -> Unit = {},
    onOpenAdBlocker: () -> Unit = {},
    onOpenWebsitesTab: () -> Unit = {},
    onOpenNetworkMonitor: () -> Unit = {},
    onOpenHotspot: () -> Unit = {},
    onOpenVpnGuard: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val haptics = LocalNetGateHaptics.current
    val themeStyle = LocalThemeStyle.current
    val blurConfig = LocalBlurEngineConfig.current
    val motionSpec = LocalExpressiveMotion.current
    val effectivePriority = LocalEffectivePerformancePriority.current
    val reducedMotion = LocalReducedMotion.current
    val primaryColor = MaterialTheme.colorScheme.primary
    // The card follows the same theme rule as every other card: Cyber Slate / Liquid Glass show a hue
    // wash of the status colour, Material You / Expressive show a plain tonal fill with a status
    // border. Status colour: green while the firewall is on, red while it is paused.
    val firewallStatusColor by animateColorAsState(
        targetValue = if (isFirewallActive) EmeraldPrimary else BlockedRed,
        animationSpec = MotionTokens.emphasisSpring(
            priority = effectivePriority,
            damping = 0.85f,
            stiffness = Spring.StiffnessMediumLow,
            isReducedMotion = reducedMotion
        ),
        label = "firewallStatusAccent"
    )

    val panelBorderBrush = Brush.linearGradient(
        colors = listOf(
            firewallStatusColor.copy(alpha = if (isDark) 0.85f else 0.90f),
            firewallStatusColor.copy(alpha = if (isDark) 0.40f else 0.48f),
            firewallStatusColor.copy(alpha = if (isDark) 0.72f else 0.80f)
        )
    )

    FrostedSurface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("firewall_header_card"),
        shape = RoundedCornerShape((24 + themeStyle.cornerRadiusBoostDp).dp),
        tintColor = firewallStatusColor.copy(alpha = if (isDark) 0.10f else 0.06f),
        borderAccent = firewallStatusColor,
        borderBrushOverride = panelBorderBrush,
        glowAccent = firewallStatusColor
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .animateContentSize(
                    animationSpec = MotionTokens.emphasisSpring(
                        priority = effectivePriority,
                        damping = motionSpec.spatialDampingRatio,
                        stiffness = motionSpec.spatialStiffness,
                        isReducedMotion = reducedMotion
                    )
                )
                .padding(16.dp)
        ) {
            // 1. Header: Shield + Firewall Active + Blocked Apps + Master Switch
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    val statusColor = if (isFirewallActive) EmeraldPrimary else BlockedRed

                    Surface(
                        shape = CircleShape,
                        color = statusColor.copy(alpha = 0.18f),
                        border = BorderStroke(1.dp, statusColor.copy(alpha = 0.38f)),
                        modifier = Modifier
                            .size(44.dp)
                            .glassGlow(
                                color = statusColor,
                                enabled = blurConfig.style != BlurEngineStyle.OFF,
                                shape = CircleShape,
                                intensity = if (isFirewallActive) 0.85f else 0.50f,
                                blurRadius = 10.dp
                            )
                            .drawWithCache {
                                val pad = 3.dp.toPx()
                                val arcSize = Size(size.width + pad * 2f, size.height + pad * 2f)
                                val topLeft = Offset(-pad, -pad)
                                val ringBrush = Brush.sweepGradient(
                                    colors = listOf(
                                        statusColor.copy(alpha = if (isFirewallActive) 0.90f else 0.75f),
                                        statusColor.copy(alpha = 0.35f),
                                        Color.Transparent
                                    )
                                )
                                val stroke = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
                                val sweep = if (isFirewallActive) 125f else 95f
                                onDrawBehind {
                                    drawArc(
                                        brush = ringBrush,
                                        startAngle = 90f,
                                        sweepAngle = sweep,
                                        useCenter = false,
                                        topLeft = topLeft,
                                        size = arcSize,
                                        style = stroke
                                    )
                                }
                            }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (isFirewallActive) {
                                    Icons.Rounded.GppGood
                                } else {
                                    Icons.Rounded.Shield
                                },
                                contentDescription = if (isFirewallActive) {
                                    stringResource(R.string.firewall_header_status_active)
                                } else {
                                    stringResource(R.string.firewall_header_status_paused)
                                },
                                tint = statusColor,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Column {
                        Text(
                            text = if (isFirewallActive) {
                                stringResource(R.string.firewall_header_active_title)
                            } else {
                                stringResource(R.string.firewall_header_paused_title)
                            },
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = statusColor
                        )
                        Spacer(modifier = Modifier.height(1.dp))
                        Text(
                            text = when {
                                !isFirewallActive -> stringResource(R.string.firewall_header_enable_hint)
                                activeBlockedNowCount == 1 -> stringResource(
                                    R.string.firewall_header_blocked_one,
                                    activeBlockedNowCount
                                )
                                else -> stringResource(
                                    R.string.firewall_header_blocked_many,
                                    activeBlockedNowCount
                                )
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.width(12.dp))

                val haptics = LocalNetGateHaptics.current
                val masterSwitchLabel = stringResource(R.string.cd_master_firewall_switch)
                Switch(
                    checked = isFirewallActive,
                    onCheckedChange = { next ->
                        haptics.perform(NetGateHapticCue.FIREWALL_POWER)
                        onToggleFirewall(next)
                    },
                    modifier = Modifier
                        .semantics { contentDescription = masterSwitchLabel }
                        .testTag("master_firewall_switch"),
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                        checkedTrackColor = EmeraldPrimary,
                        uncheckedThumbColor = BlockedRed,
                        uncheckedTrackColor = BlockedRed.copy(alpha = 0.28f),
                        uncheckedBorderColor = BlockedRed.copy(alpha = 0.50f)
                    )
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // 2. Radio Status Pills (Wi-Fi ON / Data OFF)
            val isWifiOn = connectionDetails.isWifiRadioEnabled || connectionDetails.isWifiConnected
            val isDataOn = connectionDetails.isMobileDataEnabled || connectionDetails.isMobileDataConnected
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                RadioStatusChip(
                    label = if (isWifiOn) {
                        stringResource(R.string.firewall_header_wifi_on)
                    } else {
                        stringResource(R.string.firewall_header_wifi_off)
                    },
                    isOn = isWifiOn,
                    icon = if (isWifiOn) Icons.Rounded.Wifi else Icons.Rounded.WifiOff,
                    activeAccent = primaryColor,
                    inactiveAccent = BlockedRed,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("wifi_radio_status_chip")
                )

                RadioStatusChip(
                    label = if (isDataOn) {
                        stringResource(R.string.firewall_header_data_on)
                    } else {
                        stringResource(R.string.firewall_header_data_off)
                    },
                    isOn = isDataOn,
                    icon = if (isDataOn) Icons.Rounded.SignalCellularAlt else Icons.Rounded.SignalCellularOff,
                    activeAccent = primaryColor,
                    inactiveAccent = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("data_radio_status_chip")
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            // 3. Three Stacked Metric Tiles (WI-FI OFF / DATA OFF / ADS BLK)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                StatMetricTile(
                    label = stringResource(R.string.firewall_header_stat_wifi_off),
                    count = wifiBlockedCount,
                    accent = if (wifiBlockedCount > 0) BlockedRed else primaryColor,
                    modifier = Modifier.weight(1f)
                )
                StatMetricTile(
                    label = stringResource(R.string.firewall_header_stat_data_off),
                    count = dataBlockedCount,
                    accent = if (dataBlockedCount > 0) BlockedRed else primaryColor,
                    modifier = Modifier.weight(1f)
                )
                StatMetricTile(
                    label = stringResource(R.string.firewall_header_stat_adblock),
                    count = blockedAdsCount.toInt(),
                    accent = if (isAdBlockerEnabled) primaryColor else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable(onClick = { haptics.perform(NetGateHapticCue.CARD_TOUCH); onOpenAdBlocker() })
                        .testTag("header_ad_guard_pill")
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            // 4. Live Network Speed & Today Usage Strip (isolated so 1 Hz ticks only recompose this strip)
            LiveMonitorStripCard(
                liveTelemetryFlow = liveTelemetryFlow,
                fallbackTelemetry = liveTelemetry,
                isDark = isDark,
                primaryColor = primaryColor,
                onClick = {
                    haptics.perform(NetGateHapticCue.CARD_TOUCH)
                    onOpenNetworkMonitor()
                }
            )

            Spacer(modifier = Modifier.height(8.dp))

            // 5. Three Equal Quick Action Pills: Connection Band | DNS | Website Rules (Blocked)
            val conciseConnectionLabel = when (connectionDetails.activeNetworkType) {
                ActiveNetworkType.WIFI -> connectionDetails.wifiBandLabel
                    ?: stringResource(R.string.firewall_header_connection_wifi)
                ActiveNetworkType.MOBILE_DATA -> stringResource(R.string.firewall_header_connection_mobile)
                ActiveNetworkType.OTHER -> stringResource(R.string.firewall_header_connection_active)
                ActiveNetworkType.NONE -> stringResource(R.string.firewall_header_connection_offline)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                QuickInfoPill(
                    text = conciseConnectionLabel,
                    showChevron = true,
                    highlighted = false,
                    accent = primaryColor,
                    onClick = onOpenConnectionInfo,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("connection_info_button")
                )

                val isCloudflareDns = connectionDetails.isCloudflarePrivateDns ||
                    dnsSummaryLabel.contains("1.1.1.1") ||
                    dnsSummaryLabel.contains("Cloudflare", ignoreCase = true)
                QuickInfoPill(
                    text = dnsSummaryLabel,
                    showChevron = true,
                    highlighted = isCloudflareDns,
                    accent = if (isCloudflareDns) CloudflareOrange else primaryColor,
                    onClick = onOpenDnsProtection,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("dns_protection_button")
                )

                QuickInfoPill(
                    text = websiteRulesBadgeText,
                    showChevron = false,
                    highlighted = true,
                    accent = primaryColor,
                    onClick = onOpenWebsitesTab,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("header_websites_blocked_pill")
                )
            }

            if (isGlobalWifiBlocked || isHotspotProxyActive) {
                Spacer(modifier = Modifier.height(8.dp))
                val alertColor = if (isGlobalWifiBlocked) BlockedRed else WifiAccent
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = alertColor.copy(alpha = if (isDark) 0.18f else 0.12f),
                    border = BorderStroke(1.dp, alertColor.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable(onClick = { haptics.perform(NetGateHapticCue.CARD_TOUCH); onOpenHotspot() })
                        .testTag("header_hotspot_wifi_status_strip")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = if (isGlobalWifiBlocked) {
                                    Icons.Rounded.WifiLock
                                } else {
                                    Icons.Rounded.WifiTethering
                                },
                                contentDescription = null,
                                tint = alertColor,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = when {
                                    isGlobalWifiBlocked && isHotspotProxyActive ->
                                        stringResource(R.string.firewall_header_hotspot_lock_proxy)
                                    isGlobalWifiBlocked ->
                                        stringResource(R.string.firewall_header_hotspot_lock)
                                    else ->
                                        stringResource(R.string.firewall_header_hotspot_proxy)
                                },
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = alertColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = stringResource(R.string.firewall_header_cd_open_hotspot),
                            tint = alertColor,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // 6. Compact Inline VPN Hub Status Link (icon follows the current profile's provider colour)
            val vpnAccent = when {
                vpnGuardAccentColor != null -> vpnGuardAccentColor
                isVpnGuardActive -> primaryColor
                else -> MaterialTheme.colorScheme.onSurfaceVariant
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = { haptics.perform(NetGateHapticCue.CARD_TOUCH); onOpenVpnGuard() })
                    .padding(horizontal = 4.dp, vertical = 4.dp)
                    .testTag("header_vpn_guard_strip"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = ImageVector.vectorResource(id = R.drawable.ic_vpn_tunnel_shield),
                    contentDescription = stringResource(R.string.firewall_header_cd_open_vpn),
                    tint = vpnAccent,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (isVpnGuardActive) {
                        stringResource(
                            R.string.firewall_header_vpn_active,
                            vpnGuardProfileLabel.ifBlank {
                                stringResource(R.string.firewall_header_vpn_default_profile)
                            }
                        )
                    } else {
                        stringResource(R.string.firewall_header_vpn_idle)
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = if (isVpnGuardActive) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.width(2.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = null,
                    tint = vpnAccent,
                    modifier = Modifier.size(14.dp)
                )
            }

            if (!tunnelError.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = tunnelError,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.error,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .padding(horizontal = 4.dp)
                        .testTag("header_tunnel_error")
                )
            }

            if (!isFirewallActive && (wifiBlockedCount > 0 || dataBlockedCount > 0)) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = stringResource(
                        R.string.firewall_header_queued_rules,
                        wifiBlockedCount + dataBlockedCount,
                        totalAppsCount
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = primaryColor
                )
            }
        }
    }
}

@Composable
private fun RadioStatusChip(
    label: String,
    isOn: Boolean,
    icon: ImageVector,
    activeAccent: Color,
    inactiveAccent: Color,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = if (isOn) {
            activeAccent.copy(alpha = if (isDark) 0.16f else 0.14f)
        } else if (isDark) {
            Color.White.copy(alpha = 0.05f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.75f)
        },
        border = BorderStroke(
            1.dp,
            if (isOn) {
                activeAccent.copy(alpha = 0.55f)
            } else if (isDark) {
                Color.White.copy(alpha = 0.10f)
            } else {
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.72f)
            }
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (isOn) activeAccent else inactiveAccent,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = if (isOn) FontWeight.SemiBold else FontWeight.Medium
                ),
                color = if (isOn) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun StatMetricTile(
    label: String,
    count: Int,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = if (isDark) {
            Color.Black.copy(alpha = 0.22f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.80f)
        },
        border = BorderStroke(
            1.dp,
            if (isDark) {
                Color.White.copy(alpha = 0.10f)
            } else {
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.72f)
            }
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = accent,
                maxLines = 1
            )
            Spacer(modifier = Modifier.height(1.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun QuickInfoPill(
    text: String,
    showChevron: Boolean,
    highlighted: Boolean,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val haptics = LocalNetGateHaptics.current
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = when {
            highlighted -> accent.copy(alpha = if (isDark) 0.14f else 0.12f)
            isDark -> Color.Black.copy(alpha = 0.20f)
            else -> MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.80f)
        },
        border = BorderStroke(
            1.dp,
            when {
                highlighted -> accent.copy(alpha = 0.55f)
                isDark -> Color.White.copy(alpha = 0.12f)
                else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.72f)
            }
        ),
        modifier = modifier
            .heightIn(min = 38.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = { haptics.perform(NetGateHapticCue.CARD_TOUCH); onClick() })
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = if (highlighted) FontWeight.SemiBold else FontWeight.Medium
                ),
                color = if (highlighted) accent else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (showChevron) {
                Spacer(modifier = Modifier.width(2.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(14.dp)
                )
            }
        }
    }
}

@Composable
private fun LiveMonitorStripCard(
    liveTelemetryFlow: StateFlow<LiveNetworkTelemetry>?,
    fallbackTelemetry: LiveNetworkTelemetry,
    isDark: Boolean,
    primaryColor: Color,
    onClick: () -> Unit
) {
    val liveTelemetry = liveTelemetryFlow?.collectAsStateWithLifecycle()?.value ?: fallbackTelemetry
    val innerTileColor = if (isDark) {
        Color.Black.copy(alpha = 0.22f)
    } else {
        MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.80f)
    }
    val innerTileBorder = if (isDark) {
        Color.White.copy(alpha = 0.10f)
    } else {
        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.72f)
    }
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = innerTileColor,
        border = BorderStroke(1.dp, innerTileBorder),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag("header_live_monitor_strip")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            val speedText = stringResource(
                R.string.firewall_header_speed,
                formatSpeedBytesPerSec(liveTelemetry.downloadBytesPerSec),
                formatSpeedBytesPerSec(liveTelemetry.uploadBytesPerSec)
            )
            val usageText = stringResource(
                R.string.firewall_header_usage_today,
                formatDataBytes(liveTelemetry.todayTotalBytes)
            )
            Text(
                text = speedText,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = usageText,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = primaryColor,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}
