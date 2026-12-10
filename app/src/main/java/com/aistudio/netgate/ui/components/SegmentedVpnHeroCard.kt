package com.aistudio.netgate.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aistudio.netgate.data.model.NetGateThemeStyle
import com.aistudio.netgate.data.model.isFuturisticGlass
import com.aistudio.netgate.ui.haptics.LocalNetGateHaptics
import com.aistudio.netgate.ui.haptics.NetGateHapticCue
import com.aistudio.netgate.ui.theme.glassPill
import com.aistudio.netgate.ui.theme.glassTokensFor
import com.aistudio.netgate.ui.theme.rememberGlassCtaBrush

enum class VpnEngineTab(val label: String, val ctaLabel: String) {
    WARP("WARP", "1-Tap Connect Cloudflare WARP"),
    WIREGUARD("WireGuard", "Connect WireGuard Profile"),
    OPENVPN("OpenVPN", "Connect OpenVPN Profile"),
    VPNGATE("VPNGate", "Connect VPNGate Relay")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SegmentedVpnHeroCard(
    style: NetGateThemeStyle,
    darkTheme: Boolean,
    isConnected: Boolean,
    selectedTab: VpnEngineTab,
    onSelectTab: (VpnEngineTab) -> Unit,
    onPrimaryActionClick: () -> Unit,
    onOpenLogsClick: () -> Unit,
    killSwitchEnabled: Boolean = false,
    killSwitchEngaged: Boolean = false,
    isVpnServiceRunning: Boolean = false,
    isKillSwitchActive: Boolean = false,
    recoveryPending: Boolean = false,
    onToggleKillSwitch: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    val isFuturisticGlass = style.isFuturisticGlass
    val tokens = remember(style, darkTheme) { glassTokensFor(style, darkTheme) }
    val glassCtaBrush = rememberGlassCtaBrush(style, darkTheme)
    val haptics = LocalNetGateHaptics.current
    var showKillSwitchInfo by remember { mutableStateOf(false) }
    val killSwitchStatus = resolveKillSwitchStatus(
        killSwitchEnabled = killSwitchEnabled,
        killSwitchEngaged = killSwitchEngaged,
        isServiceRunning = isVpnServiceRunning,
        isKillSwitchActive = isKillSwitchActive,
        recoveryPending = recoveryPending
    )

    val statusTitle = if (isConnected) {
        "Protected • ${selectedTab.label}"
    } else {
        "VPN Ready"
    }

    val statusSubtitle = when (selectedTab) {
        VpnEngineTab.WARP -> "Instant Cloudflare WARP tunnel with zero manual setup."
        VpnEngineTab.WIREGUARD -> "Import WireGuard (.conf), inspect peers, or connect fast."
        VpnEngineTab.OPENVPN -> "Load OpenVPN (.ovpn) profiles with custom routing rules."
        VpnEngineTab.VPNGATE -> "Browse and connect directly to community VPNGate relays."
    }

    val orbInnerColor = if (isFuturisticGlass) {
        tokens.glassFillTop
    } else {
        colorScheme.primaryContainer.copy(alpha = if (darkTheme) 0.65f else 0.85f)
    }

    val logsBg = if (isFuturisticGlass) {
        tokens.glassFillBottom.copy(alpha = 0.70f)
    } else {
        colorScheme.surfaceVariant.copy(alpha = if (darkTheme) 0.55f else 0.78f)
    }
    val logsBorder = if (isFuturisticGlass) {
        tokens.borderTop.copy(alpha = 0.25f)
    } else {
        colorScheme.outlineVariant.copy(alpha = 0.65f)
    }

    val trackBg = colorScheme.surfaceContainerLowest.copy(alpha = if (darkTheme) 0.55f else 0.78f)
    val trackBorder = if (isFuturisticGlass) {
        tokens.borderBottom
    } else {
        colorScheme.outlineVariant.copy(alpha = 0.45f)
    }

    val effectiveCtaBrush = remember(isFuturisticGlass, glassCtaBrush, colorScheme.primary, colorScheme.primaryContainer) {
        if (isFuturisticGlass) {
            glassCtaBrush
        } else {
            Brush.horizontalGradient(
                colors = listOf(
                    colorScheme.primary,
                    lerp(colorScheme.primary, colorScheme.primaryContainer, 0.12f)
                )
            )
        }
    }
    val ctaShadowColor = if (isFuturisticGlass) {
        tokens.ctaGradient.lastOrNull() ?: colorScheme.primary
    } else {
        colorScheme.primary
    }
    val ctaBorderColor = if (isFuturisticGlass) {
        Color.White.copy(alpha = 0.35f)
    } else {
        colorScheme.onPrimary.copy(alpha = 0.20f)
    }

    FrostedSurface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        borderAccent = if (isConnected) colorScheme.primary.copy(alpha = 0.55f) else null,
        glowAccent = if (isConnected) colorScheme.primary else null
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Top Header: Shield Orb + Title/Subtitle + Compact Logs Pill
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Glowing Shield Badge
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .shadow(
                            elevation = 10.dp,
                            shape = CircleShape,
                            ambientColor = colorScheme.primary.copy(alpha = 0.4f),
                            spotColor = colorScheme.primary.copy(alpha = 0.4f)
                        )
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                colors = listOf(
                                    colorScheme.primary.copy(alpha = 0.35f),
                                    orbInnerColor
                                )
                            )
                        )
                        .border(
                            width = 1.dp,
                            color = colorScheme.primary.copy(alpha = 0.55f),
                            shape = CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Shield,
                        contentDescription = null,
                        tint = colorScheme.primary,
                        modifier = Modifier.size(24.dp)
                    )
                }

                // Title & Description
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = statusTitle,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = statusSubtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Compact Top-Right Logs Pill
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(logsBg)
                        .border(
                            width = 1.dp,
                            color = logsBorder,
                            shape = RoundedCornerShape(14.dp)
                        )
                        .clickable(onClick = {
                            haptics.perform(NetGateHapticCue.CARD_TOUCH)
                            onOpenLogsClick()
                        })
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Terminal,
                        contentDescription = "Logs",
                        tint = colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = "Logs",
                        style = MaterialTheme.typography.labelMedium,
                        color = colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            // Embedded 4-Engine Segmented Glass Switcher
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(CircleShape)
                    .background(trackBg)
                    .border(
                        width = 1.dp,
                        color = trackBorder,
                        shape = CircleShape
                    )
                    .horizontalScroll(rememberScrollState())
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                VpnEngineTab.entries.forEach { tab ->
                    val isSelected = tab == selectedTab
                    val textColor by animateColorAsState(
                        targetValue = when {
                            !isSelected -> colorScheme.onSurfaceVariant
                            isFuturisticGlass -> colorScheme.onSurface
                            else -> colorScheme.onPrimaryContainer
                        },
                        animationSpec = tween(180),
                        label = "tab_text_color"
                    )

                    Box(
                        modifier = Modifier
                            .then(
                                if (isSelected) {
                                    if (isFuturisticGlass) {
                                        Modifier.glassPill(
                                            style = style,
                                            darkTheme = darkTheme,
                                            selected = true
                                        )
                                    } else {
                                        Modifier
                                            .background(colorScheme.primaryContainer, CircleShape)
                                            .border(
                                                width = 1.dp,
                                                color = colorScheme.primary.copy(alpha = 0.45f),
                                                shape = CircleShape
                                            )
                                    }
                                } else {
                                    Modifier
                                }
                            )
                            .clip(CircleShape)
                            .clickable {
                                haptics.perform(NetGateHapticCue.CHIP_SELECT)
                                onSelectTab(tab)
                            }
                            .padding(horizontal = 13.dp, vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = tab.label,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                            color = textColor,
                            maxLines = 1
                        )
                    }
                }
            }

            // Kill Switch status row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Kill Switch",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                if (killSwitchStatus != KillSwitchStatus.DISABLED &&
                    killSwitchStatus != KillSwitchStatus.READY
                ) {
                    Text(
                        text = killSwitchStatus.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = colorScheme.error,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }
                Switch(
                    checked = killSwitchEnabled,
                    onCheckedChange = onToggleKillSwitch,
                    modifier = Modifier.testTag("vpn_ready_kill_switch")
                )
                IconButton(onClick = { showKillSwitchInfo = true }) {
                    Icon(
                        imageVector = Icons.Rounded.Info,
                        contentDescription = "Kill Switch information",
                        tint = colorScheme.onSurfaceVariant
                    )
                }
            }

            // Primary Full-Width Gradient CTA Pill
            val buttonLabel = if (isConnected) "Disconnect ${selectedTab.label}" else selectedTab.ctaLabel

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .shadow(
                        elevation = 14.dp,
                        shape = CircleShape,
                        ambientColor = ctaShadowColor.copy(alpha = 0.55f),
                        spotColor = ctaShadowColor.copy(alpha = 0.55f)
                    )
                    .clip(CircleShape)
                    .background(effectiveCtaBrush)
                    .border(
                        width = 1.dp,
                        color = ctaBorderColor,
                        shape = CircleShape
                    )
                    .clickable(onClick = {
                        haptics.perform(NetGateHapticCue.CARD_TOUCH)
                        onPrimaryActionClick()
                    })
                    .padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Bolt,
                    contentDescription = null,
                    tint = colorScheme.onPrimary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = buttonLabel,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = colorScheme.onPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }

    if (showKillSwitchInfo) {
        ModalBottomSheet(
            onDismissRequest = { showKillSwitchInfo = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "What is Kill Switch?",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = colorScheme.onSurface
                )
                Text(
                    text = "Kill Switch helps prevent internet traffic from escaping outside the VPN tunnel.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colorScheme.onSurface
                )
                Text(
                    text = "If the VPN disconnects unexpectedly, NetGate attempts to keep traffic blocked until protection is restored.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colorScheme.onSurface
                )
                Text(
                    text = "Protection is only active when the required firewall/TUN enforcement is actually running.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colorScheme.onSurface
                )
                Text(
                    text = "If protection is unavailable, traffic may not be blocked. The status shows the actual protection state.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colorScheme.onSurface
                )
                Text(
                    text = "Android Always-on VPN and Block connections without VPN provide additional system-level safeguards.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colorScheme.onSurface
                )
                Text(
                    text = "Advanced configuration remains in Settings.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
