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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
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
import com.aistudio.netgate.data.model.VpnGuardProviderType
import com.aistudio.netgate.ui.theme.AuroraGlowingDot
import com.aistudio.netgate.ui.theme.AuroraRimVariant
import com.aistudio.netgate.ui.theme.BlockedRed
import com.aistudio.netgate.ui.theme.CloudflareOrange
import com.aistudio.netgate.ui.theme.DataAccent
import com.aistudio.netgate.ui.theme.EmeraldPrimary
import com.aistudio.netgate.ui.theme.LocalReducedMotion
import com.aistudio.netgate.ui.theme.MotionTokens
import com.aistudio.netgate.ui.theme.WarningAmber
import com.aistudio.netgate.ui.theme.WifiAccent
import com.aistudio.netgate.ui.theme.accentColor
import com.aistudio.netgate.ui.theme.auroraConicRim
import com.aistudio.netgate.ui.theme.auroraGlassDispersion
import com.aistudio.netgate.ui.theme.glassPill
import com.aistudio.netgate.ui.theme.glassTokensFor
import com.aistudio.netgate.ui.theme.rememberGlassCtaBrush

enum class VpnEngineTab(val label: String, val ctaLabel: String) {
    WARP("WARP", "1-Tap Connect Cloudflare WARP"),
    WIREGUARD("WireGuard", "Connect WireGuard Profile"),
    OPENVPN("OpenVPN", "Connect OpenVPN Profile"),
    VPNGATE("VPNGate", "Connect VPNGate Relay");

    /** Exact NetGate icon accent color matching ProviderAccents.kt. */
    fun accentColor(): Color = when (this) {
        WARP -> CloudflareOrange
        WIREGUARD -> VpnGuardProviderType.CUSTOM_WIREGUARD.accentColor()
        OPENVPN -> VpnGuardProviderType.CUSTOM_OPENVPN.accentColor()
        VPNGATE -> VpnGuardProviderType.VPNGATE.accentColor()
    }
}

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
    isSplitTunnelingActive: Boolean = false,
    routingMode: VpnGuardRoutingMode = VpnGuardRoutingMode.WHOLE_SYSTEM,
    routedPackagesCount: Int = 0,
    hasActiveOrSelectedProfile: Boolean = false,
    showSplitTunnelingPill: Boolean = true,
    runtime: VpnGuardRuntimeState = VpnGuardRuntimeState(),
    nowMillis: Long = System.currentTimeMillis(),
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    val reducedMotion = LocalReducedMotion.current
    val isFuturisticGlass = style.isFuturisticGlass
    val isAurora = style.isAuroraBubble
    val tokens = remember(style, darkTheme) { glassTokensFor(style, darkTheme) }
    val haptics = LocalNetGateHaptics.current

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

    val engineAccent = selectedTab.accentColor()
    val heroAccent by animateColorAsState(
        targetValue = when {
            isError -> BlockedRed
            isDisconnecting || (isConnecting && recoveryPending) -> WarningAmber
            else -> engineAccent
        },
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "vpnHeroAccent"
    )
    val badgeAccent = if (effectiveConnected) EmeraldPrimary else heroAccent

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
    val effectiveCtaBrush = remember(showDisconnectCta, heroAccent, darkTheme) {
        if (showDisconnectCta) {
            Brush.horizontalGradient(
                colors = listOf(BlockedRed, lerp(BlockedRed, Color(0xFF991B1B), 0.28f))
            )
        } else {
            Brush.horizontalGradient(
                colors = listOf(
                    heroAccent,
                    lerp(heroAccent, Color.White, if (darkTheme) 0.16f else 0.08f)
                )
            )
        }
    }
    val ctaShadowColor = if (showDisconnectCta) BlockedRed else heroAccent
    val ctaBorderColor = if (isFuturisticGlass || showDisconnectCta) {
        Color.White.copy(alpha = if (darkTheme) 0.34f else 0.42f)
    } else {
        heroAccent.copy(alpha = 0.55f)
    }
    val ctaContentColor = when {
        showDisconnectCta -> Color.White
        heroAccent.luminance() > 0.45f -> Color(0xFF0A1116)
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
            // Always-visible Split Tunneling status pill (hidden when hoisted above tabs by VpnGuardScreen)
            if (showSplitTunnelingPill) {
                val effectiveRoutingMode = if (effectiveConnected) runtime.routingMode else routingMode
                val effectiveRoutedCount = if (effectiveConnected) runtime.routedPackagesCount else routedPackagesCount
                SplitTunnelingStatusPill(
                    darkTheme = darkTheme,
                    isSplitTunnelingActive = isSplitTunnelingActive,
                    routingMode = effectiveRoutingMode,
                    routedPackagesCount = effectiveRoutedCount,
                    hasActiveOrSelectedProfile = effectiveConnected || hasActiveOrSelectedProfile
                )
            }

            // Top Header: Original Animated NetGate Shield Orb + READY/LIVE Pill tucked underneath + Status Title + Logs Pill
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    VpnThemeIconBadge(
                        icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_shield),
                        accent = heroAccent,
                        isActive = effectiveConnected || isConnecting,
                        diameter = 48.dp,
                        iconSize = 23.dp,
                    )
                    Surface(
                        shape = CircleShape,
                        color = badgeAccent.copy(alpha = if (darkTheme) 0.20f else 0.12f),
                        border = BorderStroke(0.75.dp, badgeAccent.copy(alpha = 0.50f)),
                        modifier = Modifier.testTag("vpn_shield_status_pill")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            AuroraGlowingDot(color = badgeAccent, dotSize = 4.5.dp)
                            Text(
                                text = statusBadgeText,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                                fontWeight = FontWeight.Bold,
                                color = badgeAccent,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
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
                    val tabAccent = tab.accentColor()
                    val textColor by animateColorAsState(
                        targetValue = when {
                            !isSelected -> colorScheme.onSurfaceVariant
                            tabAccent.luminance() > 0.45f -> Color(0xFF0A1116)
                            else -> Color.White
                        },
                        animationSpec = tween(180),
                        label = "tab_text_color"
                    )

                    Box(
                        modifier = Modifier
                            .then(
                                if (isSelected) {
                                    Modifier
                                        .background(
                                            brush = Brush.horizontalGradient(
                                                listOf(
                                                    tabAccent,
                                                    lerp(tabAccent, Color.White, if (darkTheme) 0.14f else 0.06f)
                                                )
                                            ),
                                            shape = CircleShape
                                        )
                                        .border(
                                            width = 1.dp,
                                            color = Color.White.copy(alpha = if (darkTheme) 0.28f else 0.36f),
                                            shape = CircleShape
                                        )
                                } else {
                                    Modifier
                                }
                            )
                            .clip(CircleShape)
                            .clickable {
                                haptics.perform(NetGateHapticCue.CHIP_SELECT)
                                onSelectTab(tab)
                            }
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                            .testTag("vpn_engine_tab_${tab.name.lowercase()}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            if (!isSelected) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(tabAccent.copy(alpha = 0.85f))
                                )
                            }
                            Text(
                                text = tab.label,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = textColor,
                                maxLines = 1
                            )
                        }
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

            // Glowing Wavy Well: Ambient breathing wave when OFF, live RX/TX data-flow waves when ON
            VpnTelemetryWaveformWell(
                rxSamples = rxHistory,
                txSamples = txHistory,
                rxColor = heroAccent,
                txColor = colorScheme.tertiary,
                isLive = effectiveConnected,
                ambientAccent = heroAccent
            )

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
                            accent = heroAccent,
                            modifier = Modifier.weight(1f)
                        )
                        VpnTelemetryStatPill(
                            text = "↑ ${formatDataBytes(runtime.txBytes)} (${formatSpeedBytesPerSec(runtime.txSpeedBytesPerSec)})",
                            accent = colorScheme.tertiary,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        VpnTelemetryStatPill(
                            text = "Scope: $scopeBadge",
                            accent = colorScheme.secondary,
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

            // Compact Single-Line Protection Pills (color communicates active / paused / off state)
            val hasDpiEnabled = dpiBypassMode != DpiBypassMode.OFF
            val dpiAccent = resolveDpiPillAccent(
                isVpnConnected = effectiveConnected,
                isDpiEnabled = hasDpiEnabled
            )
            val dpiContentDescription = when {
                effectiveConnected && hasDpiEnabled -> "DPI Bypass paused while VPN is connected (${dpiBypassMode.title})"
                effectiveConnected -> "DPI Bypass disabled while VPN is connected"
                hasDpiEnabled -> "DPI Bypass enabled (${dpiBypassMode.title})"
                else -> "DPI Bypass disabled"
            }
            val firewallBypassEnabled = isFirewallEnabled || isLocalFirewallActive
            val firewallBypassAccent = when {
                effectiveConnected && firewallBypassEnabled -> WarningAmber
                !effectiveConnected && firewallBypassEnabled -> EmeraldPrimary
                else -> BlockedRed
            }
            val firewallContentDescription = when {
                effectiveConnected && firewallBypassEnabled -> "Firewall paused while VPN is connected"
                !effectiveConnected && firewallBypassEnabled -> "Firewall active"
                else -> "Firewall disabled"
            }
            val killChipAccent = resolveKillSwitchPillAccent(killSwitchEnabled)
            val killSwitchDescription = if (killSwitchEnabled) {
                "Kill Switch ON. Tap to turn off."
            } else {
                "Kill Switch OFF. Tap to turn on."
            }
            val unifiedNoticeMessage = when {
                effectiveConnected && hasDpiEnabled ->
                    "${dpiBypassMode.title} and NetGate's local firewall TUN remain paused while VPN holds Android's single-VPN slot, and resume on disconnect."
                effectiveConnected ->
                    "Android permits one active VPN service at a time, so DPI Bypass cannot run alongside an active VPN tunnel."
                hasDpiEnabled && isLocalFirewallActive ->
                    "Running with NetGate Firewall. Connecting VPN pauses both DPI Bypass and the firewall TUN until disconnect."
                hasDpiEnabled ->
                    "Enabled in settings (${dpiBypassMode.title}). Connecting VPN pauses DPI Bypass until disconnect."
                isLocalFirewallActive ->
                    "Android permits one active VPN service at a time — connecting VPN pauses NetGate's local firewall TUN until disconnect."
                else ->
                    "Tap Kill Switch to toggle leak protection. Pill colors show active, paused, or off status."
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = colorScheme.surfaceContainerLowest.copy(alpha = if (darkTheme) 0.44f else 0.68f),
                border = BorderStroke(
                    width = 0.75.dp,
                    color = when {
                        killSwitchEnabled -> EmeraldPrimary.copy(alpha = 0.40f)
                        effectiveConnected && hasDpiEnabled -> WarningAmber.copy(alpha = 0.36f)
                        !effectiveConnected && hasDpiEnabled -> EmeraldPrimary.copy(alpha = 0.36f)
                        else -> colorScheme.outlineVariant.copy(alpha = 0.34f)
                    }
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("vpn_hero_dpi_status_banner")
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // 1. Toggleable Kill Switch pill (48.dp touch target wrapping a sleek 34.dp capsule)
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .clip(CircleShape)
                                .semantics(mergeDescendants = true) {
                                    contentDescription = killSwitchDescription
                                }
                                .clickable {
                                    haptics.perform(NetGateHapticCue.CHIP_SELECT)
                                    onToggleKillSwitch(!killSwitchEnabled)
                                }
                                .testTag("vpn_ready_kill_switch"),
                            contentAlignment = Alignment.Center
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = killChipAccent.copy(alpha = if (darkTheme) 0.18f else 0.12f),
                                border = BorderStroke(
                                    width = if (killSwitchEnabled) 1.dp else 0.75.dp,
                                    color = killChipAccent.copy(alpha = if (killSwitchEnabled) 0.56f else 0.48f)
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(34.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally)
                                ) {
                                    IconsaxTwoToneIcon(
                                        imageVector = ImageVector.vectorResource(
                                            id = if (killSwitchEnabled) IconsaxR.drawable.twotone_lock else IconsaxR.drawable.twotone_unlock
                                        ),
                                        contentDescription = null,
                                        iconSize = 13.dp,
                                        primaryColor = killChipAccent,
                                        secondaryColor = killChipAccent.copy(alpha = 0.5f),
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = "Kill Switch",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = killChipAccent,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }

                        // 2. DPI Bypass status pill (color-coded: Emerald=on, Amber=paused, Red=off)
                        Surface(
                            shape = CircleShape,
                            color = dpiAccent.copy(alpha = if (darkTheme) 0.16f else 0.10f),
                            border = BorderStroke(0.75.dp, dpiAccent.copy(alpha = 0.48f)),
                            modifier = Modifier
                                .weight(1f)
                                .height(34.dp)
                                .semantics(mergeDescendants = true) {
                                    contentDescription = dpiContentDescription
                                }
                                .testTag("vpn_dpi_status_pill")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally)
                            ) {
                                AuroraGlowingDot(color = dpiAccent, dotSize = 5.dp)
                                Text(
                                    text = "DPI Bypass",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = dpiAccent,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        // 3. Firewall status pill (color-coded: Emerald=on, Amber=paused, Red=off)
                        Surface(
                            shape = CircleShape,
                            color = firewallBypassAccent.copy(alpha = if (darkTheme) 0.16f else 0.10f),
                            border = BorderStroke(0.75.dp, firewallBypassAccent.copy(alpha = 0.48f)),
                            modifier = Modifier
                                .weight(1f)
                                .height(34.dp)
                                .semantics(mergeDescendants = true) {
                                    contentDescription = firewallContentDescription
                                }
                                .testTag("vpn_firewall_status_pill")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally)
                            ) {
                                AuroraGlowingDot(color = firewallBypassAccent, dotSize = 5.dp)
                                Text(
                                    text = "Firewall",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = firewallBypassAccent,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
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
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 2.dp)
                        )
                    }

                    Text(
                        text = unifiedNoticeMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 2.dp)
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

}

internal data class SplitTunnelStatusStyle(
    val label: String,
    val contentDescription: String,
    val accent: Color
)

/**
 * Resolves the Split Tunneling pill label and semantic dot color:
 * - Green ([EmeraldPrimary]): split tunneling ON (selected apps)
 * - Purple ([DataAccent]): all apps routed with exclusions
 * - Blue ([WifiAccent]): whole system active/selected
 * - Red ([BlockedRed]): split tunneling OFF (no active/selected profile)
 */
internal fun resolveSplitTunnelStatus(
    isSplitTunnelingActive: Boolean,
    routingMode: VpnGuardRoutingMode,
    routedPackagesCount: Int,
    hasActiveOrSelectedProfile: Boolean
): SplitTunnelStatusStyle = when {
    routingMode == VpnGuardRoutingMode.SELECTED_APPS -> {
        val label = if (routedPackagesCount > 0) {
            "SPLIT TUNNELING • $routedPackagesCount APP${if (routedPackagesCount == 1) "" else "S"}"
        } else {
            "SPLIT TUNNELING ACTIVE"
        }
        val description = if (routedPackagesCount > 0) {
            "Split tunneling on: $routedPackagesCount selected app${if (routedPackagesCount == 1) "" else "s"} routed through VPN"
        } else {
            "Split tunneling on"
        }
        SplitTunnelStatusStyle(label = label, contentDescription = description, accent = EmeraldPrimary)
    }
    routingMode == VpnGuardRoutingMode.EXCLUDE_APPS -> {
        val label = if (routedPackagesCount > 0) {
            "ALL APPS • EXCL. $routedPackagesCount"
        } else {
            "ALL APPS • SPLIT"
        }
        val description = if (routedPackagesCount > 0) {
            "All apps routed through VPN except $routedPackagesCount excluded app${if (routedPackagesCount == 1) "" else "s"}"
        } else {
            "All apps routed with split exclusions"
        }
        SplitTunnelStatusStyle(label = label, contentDescription = description, accent = DataAccent)
    }
    isSplitTunnelingActive -> SplitTunnelStatusStyle(
        label = "SPLIT TUNNELING ACTIVE",
        contentDescription = "Split tunneling on",
        accent = EmeraldPrimary
    )
    hasActiveOrSelectedProfile -> SplitTunnelStatusStyle(
        label = "WHOLE SYSTEM",
        contentDescription = "Whole system routing selected",
        accent = WifiAccent
    )
    else -> SplitTunnelStatusStyle(
        label = "SPLIT TUNNELING OFF",
        contentDescription = "Split tunneling off",
        accent = BlockedRed
    )
}

/**
 * Centered status pill showing whether VPN split tunneling is active (and routed/excluded app count),
 * all apps with exclusions, whole system mode, or off. Rendered directly beneath the VPN Command Center
 * description in [VpnGuardContent] and inside standalone [SegmentedVpnHeroCard] instances.
 */
@Composable
fun SplitTunnelingStatusPill(
    darkTheme: Boolean,
    isSplitTunnelingActive: Boolean = false,
    routingMode: VpnGuardRoutingMode = VpnGuardRoutingMode.WHOLE_SYSTEM,
    routedPackagesCount: Int = 0,
    hasActiveOrSelectedProfile: Boolean = false,
    modifier: Modifier = Modifier
) {
    val status = resolveSplitTunnelStatus(
        isSplitTunnelingActive = isSplitTunnelingActive,
        routingMode = routingMode,
        routedPackagesCount = routedPackagesCount,
        hasActiveOrSelectedProfile = hasActiveOrSelectedProfile
    )

    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = CircleShape,
            color = status.accent.copy(alpha = if (darkTheme) 0.16f else 0.12f),
            border = BorderStroke(
                width = 0.75.dp,
                color = status.accent.copy(alpha = 0.50f)
            ),
            modifier = Modifier
                .semantics(mergeDescendants = true) {
                    contentDescription = status.contentDescription
                }
                .testTag("vpn_split_tunneling_pill")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                AuroraGlowingDot(color = status.accent, dotSize = 5.dp)
                Text(
                    text = status.label,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.5.sp
                    ),
                    color = status.accent,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

internal fun resolveDpiPillAccent(
    isVpnConnected: Boolean,
    isDpiEnabled: Boolean
): Color = when {
    isVpnConnected && isDpiEnabled -> WarningAmber
    isDpiEnabled -> EmeraldPrimary
    else -> BlockedRed
}

internal fun resolveKillSwitchPillAccent(killSwitchEnabled: Boolean): Color =
    if (killSwitchEnabled) EmeraldPrimary else BlockedRed

