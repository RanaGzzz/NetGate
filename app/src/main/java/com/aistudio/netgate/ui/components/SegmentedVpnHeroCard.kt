package com.aistudio.netgate.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.vectorResource
import io.eyram.iconsax.R as IconsaxR
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aistudio.netgate.data.model.DpiBypassMode
import com.aistudio.netgate.data.model.NetGateThemeStyle
import com.aistudio.netgate.data.model.VpnGuardConnectionState
import com.aistudio.netgate.data.model.VpnGuardRoutingMode
import com.aistudio.netgate.data.model.VpnGuardRuntimeState
import com.aistudio.netgate.data.model.formatCountdownTimer
import com.aistudio.netgate.data.model.formatDataBytes
import com.aistudio.netgate.data.model.formatSpeedBytesPerSec
import com.aistudio.netgate.data.model.isAuroraBubble
import com.aistudio.netgate.data.model.isFuturisticGlass
import com.aistudio.netgate.ui.haptics.LocalNetGateHaptics
import com.aistudio.netgate.ui.haptics.NetGateHapticCue
import com.aistudio.netgate.ui.theme.AuroraGlowingDot
import com.aistudio.netgate.ui.theme.AuroraRimVariant
import com.aistudio.netgate.ui.theme.BlockedRed
import com.aistudio.netgate.ui.theme.EmeraldPrimary
import com.aistudio.netgate.ui.theme.LocalReducedMotion
import com.aistudio.netgate.ui.theme.MotionTokens
import com.aistudio.netgate.ui.theme.NetGateSwitch
import com.aistudio.netgate.ui.theme.WarningAmber
import com.aistudio.netgate.ui.theme.auroraConicRim
import com.aistudio.netgate.ui.theme.auroraGlassDispersion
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
    dpiBypassMode: DpiBypassMode = DpiBypassMode.OFF,
    isFirewallEnabled: Boolean = false,
    isLocalFirewallActive: Boolean = false,
    runtime: VpnGuardRuntimeState = VpnGuardRuntimeState(),
    nowMillis: Long = System.currentTimeMillis(),
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    val reducedMotion = LocalReducedMotion.current
    val isFuturisticGlass = style.isFuturisticGlass
    val isAurora = style.isAuroraBubble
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

    val effectiveConnected = isConnected || runtime.connectionState == VpnGuardConnectionState.CONNECTED
    val isConnecting = runtime.connectionState == VpnGuardConnectionState.CONNECTING
    val isDisconnecting = runtime.connectionState == VpnGuardConnectionState.DISCONNECTING
    val isError = runtime.connectionState == VpnGuardConnectionState.ERROR

    val heroAccent by animateColorAsState(
        targetValue = when {
            effectiveConnected -> EmeraldPrimary
            isError -> BlockedRed
            isDisconnecting || (isConnecting && recoveryPending) -> WarningAmber
            else -> colorScheme.primary
        },
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "vpnHeroAccent"
    )

    // Maintain a lightweight rolling UI buffer of real RX/TX speed ticks for the live chart.
    val rxHistory = remember(runtime.activeProfileId) { mutableStateListOf<Float>() }
    val txHistory = remember(runtime.activeProfileId) { mutableStateListOf<Float>() }
    LaunchedEffect(effectiveConnected, nowMillis, runtime.rxSpeedBytesPerSec, runtime.txSpeedBytesPerSec) {
        if (effectiveConnected) {
            rxHistory.add(runtime.rxSpeedBytesPerSec.toFloat().coerceAtLeast(0f))
            txHistory.add(runtime.txSpeedBytesPerSec.toFloat().coerceAtLeast(0f))
            if (rxHistory.size > 24) rxHistory.removeAt(0)
            if (txHistory.size > 24) txHistory.removeAt(0)
        } else {
            rxHistory.clear()
            txHistory.clear()
        }
    }

    val statusTitle = when {
        effectiveConnected -> "VPN Connected"
        isConnecting && recoveryPending -> "VPN Reconnecting"
        isConnecting -> "Connecting • ${selectedTab.label}"
        isDisconnecting -> "Disconnecting…"
        isError -> "Tunnel Error"
        else -> "VPN Ready"
    }

    val statusBadgeText = when {
        effectiveConnected -> "LIVE"
        isConnecting -> "SYNC"
        isDisconnecting -> "CLOSING"
        isError -> "ERR"
        else -> "READY"
    }

    val statusSubtitle = when {
        (effectiveConnected || isConnecting || isError) && runtime.activeProfileName.isNotBlank() ->
            runtime.activeProfileName + if (runtime.endpoint.isNotBlank()) " • ${runtime.endpoint}" else ""
        effectiveConnected -> "Protected • ${selectedTab.label}"
        else -> when (selectedTab) {
            VpnEngineTab.WARP -> "Instant Cloudflare WARP tunnel with zero manual setup."
            VpnEngineTab.WIREGUARD -> "Import WireGuard (.conf), inspect peers, or connect fast."
            VpnEngineTab.OPENVPN -> "Load OpenVPN (.ovpn) profiles with custom routing rules."
            VpnEngineTab.VPNGATE -> "Browse and connect directly to community VPNGate relays."
        }
    }

    val trackBg = colorScheme.surfaceContainerLowest.copy(alpha = if (darkTheme) 0.50f else 0.74f)
    val trackBorder = if (isFuturisticGlass) {
        tokens.borderBottom
    } else {
        colorScheme.outlineVariant.copy(alpha = 0.42f)
    }

    val showDisconnectCta = effectiveConnected || isConnecting
    val effectiveCtaBrush = remember(showDisconnectCta, isFuturisticGlass, glassCtaBrush, colorScheme.primary, colorScheme.primaryContainer, darkTheme) {
        when {
            showDisconnectCta -> Brush.horizontalGradient(
                colors = listOf(BlockedRed, lerp(BlockedRed, Color(0xFF991B1B), 0.28f))
            )
            isFuturisticGlass -> glassCtaBrush
            else -> Brush.horizontalGradient(
                colors = listOf(
                    colorScheme.primary,
                    lerp(colorScheme.primary, colorScheme.primaryContainer, 0.14f)
                )
            )
        }
    }
    val ctaShadowColor = when {
        showDisconnectCta -> BlockedRed
        isFuturisticGlass -> tokens.ctaGradient.lastOrNull() ?: colorScheme.primary
        else -> colorScheme.primary
    }
    val ctaBorderColor = if (isFuturisticGlass || showDisconnectCta) {
        Color.White.copy(alpha = if (darkTheme) 0.34f else 0.42f)
    } else {
        colorScheme.onPrimary.copy(alpha = 0.24f)
    }
    val ctaContentColor = when {
        showDisconnectCta -> Color.White
        isFuturisticGlass -> colorScheme.onPrimary
        colorScheme.primary.luminance() > 0.55f -> Color(0xFF04131B)
        else -> Color.White
    }

    val ctaInteraction = remember { MutableInteractionSource() }
    val ctaPressed by ctaInteraction.collectIsPressedAsState()
    val ctaScale by animateFloatAsState(
        targetValue = if (ctaPressed) 0.97f else 1f,
        animationSpec = MotionTokens.emphasisSpring(isReducedMotion = reducedMotion),
        label = "vpnHeroCtaScale"
    )

    val heroShape = RoundedCornerShape(24.dp)

    FrostedSurface(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (isAurora) {
                    Modifier.auroraConicRim(
                        shape = heroShape,
                        variant = AuroraRimVariant.HERO,
                        primaryOverride = heroAccent
                    )
                } else {
                    Modifier
                }
            ),
        shape = heroShape,
        borderAccent = if (isAurora) null else heroAccent.copy(alpha = if (effectiveConnected || isError) 0.65f else 0.40f),
        glowAccent = if (effectiveConnected || isError) heroAccent else null
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (isAurora) Modifier.auroraGlassDispersion(shape = heroShape) else Modifier)
                .animateContentSize(animationSpec = MotionTokens.emphasisSpring(isReducedMotion = reducedMotion))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Top Header: Animated Theme Shield Orb + Status Title & LIVE/READY Pill + Logs Pill
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                VpnThemeIconBadge(
                    icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_shield),
                    accent = heroAccent,
                    isActive = effectiveConnected || isConnecting,
                    diameter = 48.dp,
                    iconSize = 23.dp,
                )

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(0.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = statusTitle,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Surface(
                            shape = CircleShape,
                            color = heroAccent.copy(alpha = if (darkTheme) 0.18f else 0.12f),
                            border = BorderStroke(0.75.dp, heroAccent.copy(alpha = 0.45f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(0.dp)
                            ) {
                                AuroraGlowingDot(color = heroAccent, dotSize = 5.dp)
                                Text(
                                    text = statusBadgeText,
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                    fontWeight = FontWeight.Bold,
                                    color = heroAccent,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                    Text(
                        text = statusSubtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Compact Frosted Capsule Logs Pill
                Surface(
                    shape = CircleShape,
                    color = colorScheme.surfaceContainer.copy(alpha = if (darkTheme) 0.52f else 0.78f),
                    border = BorderStroke(1.dp, colorScheme.outlineVariant.copy(alpha = 0.42f)),
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable {
                            haptics.perform(NetGateHapticCue.CARD_TOUCH)
                            onOpenLogsClick()
                        }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(0.dp)
                    ) {
                        IconsaxTwoToneIcon(
                            imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_monitor),
                            contentDescription = "Logs",
                iconSize = 14.dp,
                            primaryColor = colorScheme.onSurfaceVariant, secondaryColor = colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "Logs",
                            style = MaterialTheme.typography.labelMedium,
                            color = colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }

            // Embedded 4-Engine Frosted Glass Switcher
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
                    .padding(0.dp),
                horizontalArrangement = Arrangement.spacedBy(0.dp)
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
                                    if (isAurora) {
                                        Modifier
                                            .glassPill(
                                                style = style,
                                                darkTheme = darkTheme,
                                                selected = true
                                            )
                                            .auroraConicRim(
                                                shape = CircleShape,
                                                variant = AuroraRimVariant.ACTIVE_PILL,
                                                primaryOverride = heroAccent
                                            )
                                    } else if (isFuturisticGlass) {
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
                                                color = heroAccent.copy(alpha = 0.45f),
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

            // Unified Live Tunnel Telemetry / Error Banners
            if (isError && runtime.errorMessage != null) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = BlockedRed.copy(alpha = if (darkTheme) 0.16f else 0.10f),
                    border = BorderStroke(1.dp, BlockedRed.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = runtime.errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = BlockedRed,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                    )
                }
            }

            AnimatedVisibility(
                visible = effectiveConnected,
                enter = fadeIn(tween(220)) + expandVertically(
                    animationSpec = MotionTokens.emphasisSpring(isReducedMotion = reducedMotion)
                ),
                exit = fadeOut(tween(160)) + shrinkVertically(
                    animationSpec = MotionTokens.emphasisSpring(isReducedMotion = reducedMotion)
                )
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("vpn_live_telemetry_card")
                ) {
                    VpnTelemetryWaveformWell(
                        rxSamples = rxHistory,
                        txSamples = txHistory,
                        rxColor = colorScheme.primary,
                        txColor = colorScheme.secondary
                    )

                    val scopeBadge = when (runtime.routingMode) {
                        VpnGuardRoutingMode.WHOLE_SYSTEM -> "Whole System"
                        VpnGuardRoutingMode.SELECTED_APPS -> "${runtime.routedPackagesCount} Selected App(s)"
                        VpnGuardRoutingMode.EXCLUDE_APPS -> "All Except ${runtime.routedPackagesCount} App(s)"
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        VpnTelemetryStatPill(
                            text = "↓ ${formatDataBytes(runtime.rxBytes)} (${formatSpeedBytesPerSec(runtime.rxSpeedBytesPerSec)})",
                            accent = colorScheme.primary,
                            modifier = Modifier.weight(1f)
                        )
                        VpnTelemetryStatPill(
                            text = "↑ ${formatDataBytes(runtime.txBytes)} (${formatSpeedBytesPerSec(runtime.txSpeedBytesPerSec)})",
                            accent = colorScheme.secondary,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        VpnTelemetryStatPill(
                            text = "Scope: $scopeBadge",
                            accent = colorScheme.tertiary,
                            modifier = Modifier.weight(1f)
                        )
                        VpnTelemetryStatPill(
                            text = "Tunnel IP: ${runtime.tunnelAddresses.ifBlank { "Assigned" }}",
                            accent = heroAccent,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    val uptimeMs = if (runtime.connectedSinceMs > 0L) {
                        (nowMillis - runtime.connectedSinceMs).coerceAtLeast(0L)
                    } else {
                        0L
                    }
                    VpnTelemetryStatPill(
                        text = "Engine: ${runtime.protocol.label} • Profile: ${runtime.activeProfileName.ifBlank { selectedTab.label }} • Uptime: ${formatCountdownTimer(uptimeMs)}",
                        accent = colorScheme.onSurfaceVariant,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // Frosted Kill Switch Bento Tile
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = colorScheme.surfaceContainerLowest.copy(alpha = if (darkTheme) 0.44f else 0.68f),
                border = BorderStroke(
                    width = 0.75.dp,
                    color = if (killSwitchEnabled) {
                        heroAccent.copy(alpha = 0.42f)
                    } else {
                        colorScheme.outlineVariant.copy(alpha = 0.34f)
                    }
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(0.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        AuroraGlowingDot(
                            color = if (killSwitchEnabled) heroAccent else colorScheme.outline,
                            dotSize = 5.dp
                        )
                        Text(
                            text = "Kill Switch",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        NetGateSwitch(
                            checked = killSwitchEnabled,
                            onCheckedChange = onToggleKillSwitch,
                            compact = false,
                            modifier = Modifier.testTag("vpn_ready_kill_switch")
                        )
                        IconButton(
                            onClick = { showKillSwitchInfo = true },
                            modifier = Modifier.size(36.dp)
                        ) {
                            IconsaxTwoToneIcon(
                                imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_info_circle),
                                contentDescription = "Kill Switch information",
                iconSize = 18.dp,
                                primaryColor = colorScheme.onSurfaceVariant, secondaryColor = colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    if (killSwitchStatus != KillSwitchStatus.DISABLED &&
                        killSwitchStatus != KillSwitchStatus.READY
                    ) {
                        Text(
                            text = killSwitchStatus.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = colorScheme.error,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Unified DPI Bypass & Firewall Status Card inside the VPN Hero Card
            val hasDpiEnabled = dpiBypassMode != DpiBypassMode.OFF
            val dpiAccent = when {
                effectiveConnected && hasDpiEnabled -> WarningAmber
                effectiveConnected -> colorScheme.outline
                hasDpiEnabled -> EmeraldPrimary
                else -> BlockedRed
            }
            val dpiTitle = when {
                effectiveConnected -> "DPI Bypass Paused"
                hasDpiEnabled -> "DPI Bypass Enabled (${dpiBypassMode.title})"
                else -> "DPI Bypass Disabled"
            }
            val dpiBadgeLabel = when {
                effectiveConnected -> "PAUSED"
                hasDpiEnabled -> "ON"
                else -> "OFF"
            }
            val firewallBypassEnabled = isFirewallEnabled || isLocalFirewallActive
            val firewallBypassAccent = when {
                effectiveConnected && firewallBypassEnabled -> WarningAmber
                !effectiveConnected && firewallBypassEnabled -> EmeraldPrimary
                else -> BlockedRed
            }
            val firewallBypassTitle = when {
                effectiveConnected && firewallBypassEnabled -> "Firewall Bypass Paused"
                !effectiveConnected && firewallBypassEnabled -> "Firewall Bypass ON"
                else -> "Firewall Bypass OFF"
            }
            val firewallBypassBadge = when {
                effectiveConnected && firewallBypassEnabled -> "PAUSED"
                !effectiveConnected && firewallBypassEnabled -> "ON"
                else -> "OFF"
            }
            val unifiedNoticeMessage = when {
                effectiveConnected && hasDpiEnabled ->
                    "${dpiBypassMode.title} and NetGate's local firewall TUN remain paused while VPN holds Android's single-VPN slot, and resume on disconnect."
                effectiveConnected ->
                    "Android permits one active VPN service at a time, so DPI Bypass cannot run alongside an active VPN tunnel."
                hasDpiEnabled && isLocalFirewallActive ->
                    "Running with NetGate Firewall. Android allows one active VPN service at a time — connecting VPN pauses both DPI Bypass and the firewall TUN until disconnect."
                hasDpiEnabled ->
                    "Enabled in settings (${dpiBypassMode.title}). Android allows one active VPN service at a time — connecting VPN pauses DPI Bypass until disconnect."
                isLocalFirewallActive ->
                    "Android permits one active VPN service at a time — connecting VPN pauses NetGate's local firewall TUN until disconnect. Enable DPI Bypass in its tab."
                else ->
                    "Turn on DPI Bypass in the DPI Bypass tab or enable the Firewall while VPN is disconnected."
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = when {
                    effectiveConnected && hasDpiEnabled -> WarningAmber.copy(alpha = if (darkTheme) 0.14f else 0.10f)
                    !effectiveConnected && hasDpiEnabled -> EmeraldPrimary.copy(alpha = if (darkTheme) 0.14f else 0.10f)
                    isLocalFirewallActive && !effectiveConnected -> colorScheme.primary.copy(alpha = if (darkTheme) 0.14f else 0.09f)
                    else -> colorScheme.surfaceContainerLowest.copy(alpha = if (darkTheme) 0.42f else 0.65f)
                },
                border = BorderStroke(
                    width = 0.75.dp,
                    color = when {
                        effectiveConnected && hasDpiEnabled -> WarningAmber.copy(alpha = 0.42f)
                        !effectiveConnected && hasDpiEnabled -> EmeraldPrimary.copy(alpha = 0.42f)
                        isLocalFirewallActive && !effectiveConnected -> colorScheme.primary.copy(alpha = 0.34f)
                        else -> colorScheme.outlineVariant.copy(alpha = 0.34f)
                    }
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("vpn_hero_dpi_status_banner")
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(1.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        AuroraGlowingDot(color = dpiAccent, dotSize = 6.dp)
                        Text(
                            text = dpiTitle,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = if (hasDpiEnabled) dpiAccent else colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Surface(
                            shape = CircleShape,
                            color = dpiAccent.copy(alpha = if (darkTheme) 0.20f else 0.12f),
                            border = BorderStroke(0.75.dp, dpiAccent.copy(alpha = 0.42f))
                        ) {
                            Text(
                                text = dpiBadgeLabel,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = dpiAccent,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        AuroraGlowingDot(color = firewallBypassAccent, dotSize = 6.dp)
                        Text(
                            text = firewallBypassTitle,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = if (firewallBypassEnabled) firewallBypassAccent else colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Surface(
                            shape = CircleShape,
                            color = firewallBypassAccent.copy(alpha = if (darkTheme) 0.20f else 0.12f),
                            border = BorderStroke(0.75.dp, firewallBypassAccent.copy(alpha = 0.42f))
                        ) {
                            Text(
                                text = firewallBypassBadge,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = firewallBypassAccent,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Text(
                        text = unifiedNoticeMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (hasDpiEnabled || isLocalFirewallActive) colorScheme.onSurface else colorScheme.onSurfaceVariant,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Primary Full-Width Liquid Glass Gradient CTA Pill
            val buttonLabel = when {
                effectiveConnected -> "Disconnect ${selectedTab.label}"
                isDisconnecting -> "Disconnecting…"
                isConnecting -> "Cancel Connecting…"
                else -> selectedTab.ctaLabel
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .graphicsLayer {
                        scaleX = ctaScale
                        scaleY = ctaScale
                        alpha = if (isDisconnecting) 0.7f else 1f
                    }
                    .shadow(
                        elevation = 12.dp,
                        shape = CircleShape,
                        ambientColor = ctaShadowColor.copy(alpha = 0.50f),
                        spotColor = ctaShadowColor.copy(alpha = 0.50f)
                    )
                    .clip(CircleShape)
                    .background(effectiveCtaBrush)
                    .border(
                        width = 1.dp,
                        color = ctaBorderColor,
                        shape = CircleShape
                    )
                    .testTag("vpn_hero_primary_cta")
                    .clickable(
                        enabled = !isDisconnecting,
                        interactionSource = ctaInteraction,
                        onClick = {
                            haptics.perform(NetGateHapticCue.CARD_TOUCH)
                            onPrimaryActionClick()
                        }
                    )
                    .padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                IconsaxTwoToneIcon(
                    imageVector = if (showDisconnectCta || isDisconnecting) ImageVector.vectorResource(id = IconsaxR.drawable.twotone_logout) else ImageVector.vectorResource(id = IconsaxR.drawable.twotone_flash),
                    contentDescription = null,
                iconSize = 20.dp,
                    primaryColor = ctaContentColor, secondaryColor = ctaContentColor.copy(alpha = 0.5f),
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = buttonLabel,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = ctaContentColor,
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
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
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
