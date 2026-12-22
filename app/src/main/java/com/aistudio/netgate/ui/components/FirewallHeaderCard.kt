package com.aistudio.netgate.ui.components

import com.aistudio.netgate.R
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.material.icons.rounded.SignalCellularOff
import androidx.compose.material.icons.rounded.WifiOff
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
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import io.eyram.iconsax.R as IconsaxR
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aistudio.netgate.data.model.ActiveNetworkType
import com.aistudio.netgate.data.model.BlurEngineStyle
import com.aistudio.netgate.data.model.ConnectionDetails
import com.aistudio.netgate.data.model.VpnGuardConnectionState
import com.aistudio.netgate.data.model.VpnGuardRuntimeState
import com.aistudio.netgate.data.model.VpnGuardUiState
import com.aistudio.netgate.data.model.LiveNetworkTelemetry
import com.aistudio.netgate.data.model.NetGateThemeStyle
import com.aistudio.netgate.data.model.formatDataBytes
import com.aistudio.netgate.data.model.formatSpeedBytesPerSec
import com.aistudio.netgate.data.model.isAuroraBubble
import com.aistudio.netgate.service.VpnGuardManager
import com.aistudio.netgate.service.FirewallTunnelMode
import com.aistudio.netgate.BuildConfig
import com.aistudio.netgate.service.AppLogCollector
import com.aistudio.netgate.ui.haptics.LocalNetGateHaptics
import androidx.compose.runtime.LaunchedEffect
import com.aistudio.netgate.ui.haptics.NetGateHapticCue
import com.aistudio.netgate.ui.theme.AuroraAmberGlow
import com.aistudio.netgate.ui.theme.AuroraAmberSoft
import com.aistudio.netgate.ui.theme.AuroraBubbleOrb
import com.aistudio.netgate.ui.theme.AuroraBubbleSwitch
import com.aistudio.netgate.ui.theme.AuroraCoralBlocked
import com.aistudio.netgate.ui.theme.AuroraGlowingDot
import com.aistudio.netgate.ui.theme.AuroraOrbRingIce
import com.aistudio.netgate.ui.theme.AuroraRimVariant
import com.aistudio.netgate.ui.theme.AuroraTealAccent
import com.aistudio.netgate.ui.theme.BlockedRed
import com.aistudio.netgate.ui.theme.CloudflareOrange
import com.aistudio.netgate.ui.theme.EmeraldPrimary
import com.aistudio.netgate.ui.theme.LocalBlurEngineConfig
import com.aistudio.netgate.ui.theme.LocalAnimationPolicy
import com.aistudio.netgate.ui.theme.LocalEffectivePerformancePriority
import com.aistudio.netgate.ui.theme.LocalExpressiveMotion
import com.aistudio.netgate.ui.theme.LocalIsDarkTheme
import com.aistudio.netgate.ui.theme.LocalRawThemeStyle
import com.aistudio.netgate.ui.theme.LocalReducedMotion
import com.aistudio.netgate.ui.theme.LocalThemeStyle
import com.aistudio.netgate.ui.theme.MotionTokens
import com.aistudio.netgate.ui.theme.NetGateSwitch
import com.aistudio.netgate.ui.theme.ProtectionVisualColors
import com.aistudio.netgate.ui.theme.ProtectionVisualState
import com.aistudio.netgate.ui.theme.rememberFirewallStatusTransition
import com.aistudio.netgate.ui.theme.resolveFirewallVisualState
import com.aistudio.netgate.ui.theme.WarningAmber
import com.aistudio.netgate.ui.theme.WifiAccent
import com.aistudio.netgate.ui.theme.WifiAccentDeep
import com.aistudio.netgate.ui.theme.auroraConicRim
import com.aistudio.netgate.ui.theme.auroraGlassDispersion
import com.aistudio.netgate.ui.theme.auroraPillGlow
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
    isVpnGuardConnecting: Boolean = false,
    isVpnGuardDisconnecting: Boolean = false,
    vpnGuardError: String? = null,
    isFirewallEnabled: Boolean = isFirewallActive,
    isKillSwitchActive: Boolean = false,
    vpnGuardProfileLabel: String = "",
    vpnGuardAccentColor: Color? = null,
    blockedWebsitesCount: Int = 0,
    websiteRulesBadgeText: String = "$blockedWebsitesCount Blocked",
    dnsSummaryLabel: String = "1.1.1.1",
    /** Short self-healing reason when the tunnel failed to establish; null while healthy. */
    tunnelError: String? = null,
    isServiceRunning: Boolean = isFirewallActive || isKillSwitchActive,
    serviceRunning: Boolean = isServiceRunning,
    tunnelMode: FirewallTunnelMode? = null,
    tunnelPlanMode: FirewallTunnelMode? = tunnelMode,
    enforcementMode: FirewallTunnelMode? = tunnelMode,
    firewallTunnelMode: FirewallTunnelMode? = tunnelMode,
    mode: FirewallTunnelMode? = tunnelMode,
    isTunnelActive: Boolean = isFirewallActive,
    tunnelActive: Boolean = isTunnelActive,
    isTunnelEstablished: Boolean = isTunnelActive,
    tunnelEstablished: Boolean = isTunnelActive,
    isTunnelRequired: Boolean? = null,
    tunnelRequired: Boolean? = isTunnelRequired,
    requiresTunnel: Boolean? = isTunnelRequired,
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
    val rawThemeStyle = LocalRawThemeStyle.current
    val isAurora = rawThemeStyle.isAuroraBubble
    val blurConfig = LocalBlurEngineConfig.current
    val motionSpec = LocalExpressiveMotion.current
    val effectivePriority = LocalEffectivePerformancePriority.current
    val reducedMotion = LocalReducedMotion.current
    val animationPolicy = LocalAnimationPolicy.current
    val primaryColor = MaterialTheme.colorScheme.primary

    val collectedVpnGuardRuntimeState by VpnGuardManager.runtimeState.collectAsStateWithLifecycle()
    val effectiveIsVpnGuardActive = isVpnGuardActive ||
        collectedVpnGuardRuntimeState.connectionState == VpnGuardConnectionState.CONNECTED
    val resolvedServiceRunning = isServiceRunning || serviceRunning
    val resolvedTunnelActive = isTunnelActive || tunnelActive || isTunnelEstablished || tunnelEstablished
    val resolvedTunnelMode = tunnelMode ?: tunnelPlanMode ?: enforcementMode ?: firewallTunnelMode ?: mode
    val firewallVisualState = resolveFirewallVisualState(
        isFirewallEnabled = isFirewallEnabled,
        isServiceRunning = resolvedServiceRunning,
        isFirewallActive = isFirewallActive,
        isVpnActive = effectiveIsVpnGuardActive,
        isKillSwitchActive = isKillSwitchActive,
        tunnelMode = resolvedTunnelMode,
        isTunnelActive = resolvedTunnelActive,
        isTunnelRequired = isTunnelRequired ?: tunnelRequired ?: requiresTunnel,
        tunnelError = tunnelError
    )
    LaunchedEffect(firewallVisualState, isFirewallEnabled, collectedVpnGuardRuntimeState.connectionState) {
        AppLogCollector.info(
            tag = "FirewallCard",
            title = "Firewall card state",
            message = "enabled=$isFirewallEnabled vpn=${collectedVpnGuardRuntimeState.connectionState} visual=$firewallVisualState"
        )
    }

    val protectionColors = ProtectionVisualColors(
        off = BlockedRed,
        on = if (isAurora) AuroraTealAccent else EmeraldPrimary,
        paused = WarningAmber
    )
    val protectionTransition = rememberFirewallStatusTransition(
        state = firewallVisualState,
        colors = protectionColors,
        reduceMotion = reducedMotion,
        priority = effectivePriority
    )

    val statusMotionDuration = when (firewallVisualState) {
        ProtectionVisualState.OFF -> 6000
        ProtectionVisualState.PAUSED -> 6000
        ProtectionVisualState.ON -> 3000
    }
    val statusAnimating = animationPolicy.infiniteAnimationsEnabled
    val statusProgress = rememberLifecycleMotionProgress(
        active = statusAnimating,
        durationMillis = statusMotionDuration,
        initialPhase = 0.14f
    )
    val statusRotation = if (statusAnimating) statusProgress.value * 360f else 0f
    val statusBreathAmplitude = when (firewallVisualState) {
        ProtectionVisualState.OFF -> 0.035f
        ProtectionVisualState.PAUSED -> 0.035f
        ProtectionVisualState.ON -> 0.08f
    }
    val statusBreath = if (statusAnimating) {
        1f + statusBreathAmplitude * kotlin.math.sin(statusProgress.value * 2f * Math.PI).toFloat()
    } else {
        1f
    }
    // The card follows the same theme rule as every other card: Cyber Slate / Liquid Glass show a hue
    // wash of the status colour, Material You / Expressive show a plain tonal fill with a status
    // border. Status colour: green while the firewall is on, amber while it is paused.
    val isProtectionActive = firewallVisualState == ProtectionVisualState.ON
    val isKillSwitchStatus = isKillSwitchActive && !isProtectionActive
    val firewallStatusColor = protectionTransition.color

    val panelBorderBrush = Brush.linearGradient(
        colors = listOf(
            firewallStatusColor.copy(alpha = if (isDark) 0.85f else 0.90f),
            firewallStatusColor.copy(alpha = if (isDark) 0.40f else 0.48f),
            firewallStatusColor.copy(alpha = if (isDark) 0.72f else 0.80f)
        )
    )
    val heroShape = RoundedCornerShape((24 + rawThemeStyle.cornerRadiusBoostDp).dp)

    FrostedSurface(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (isAurora) {
                    Modifier.auroraConicRim(
                        shape = heroShape,
                        variant = AuroraRimVariant.HERO,
                        strokeWidth = 1.6.dp,
                        primaryOverride = when {
                            isProtectionActive -> null
                            isKillSwitchStatus -> WarningAmber
                            else -> WarningAmber
                        }
                    )
                } else {
                    Modifier
                }
            )
            .testTag("firewall_header_card"),
        shape = heroShape,
        tintColor = if (isAurora) {
            null
        } else {
            firewallStatusColor.copy(alpha = if (isDark) 0.10f else 0.06f)
        },
        borderAccent = if (isAurora) null else firewallStatusColor,
        borderBrushOverride = if (isAurora) null else panelBorderBrush,
        glowAccent = if (isAurora) null else firewallStatusColor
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
                .padding(12.dp)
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
                    val statusColor = firewallStatusColor

                    val firewallIconOn = firewallVisualState == ProtectionVisualState.ON
                    val firewallIconPaused = firewallVisualState == ProtectionVisualState.PAUSED
                    val firewallIconOff = firewallVisualState == ProtectionVisualState.OFF
                    val firewallIconActive = firewallIconOn || firewallIconPaused
                    val firewallIconAnimating = firewallIconActive || firewallIconOff
                    val firewallOffNeutralColor = MaterialTheme.colorScheme.onSurfaceVariant
                    val firewallIconProgressOn = rememberLifecycleMotionProgress(
                        active = firewallIconOn && statusAnimating,
                        durationMillis = 1800,
                        label = "firewall_shield_pulse_on"
                    )
                    val firewallIconProgressPaused = rememberLifecycleMotionProgress(
                        active = firewallIconPaused && statusAnimating,
                        durationMillis = 2800,
                        label = "firewall_shield_pulse_paused"
                    )
                    val firewallIconProgressOff = rememberLifecycleMotionProgress(
                        active = firewallIconOff && statusAnimating,
                        durationMillis = 3600,
                        label = "firewall_shield_pulse_off"
                    )
                    val firewallIconProgress = when {
                        firewallIconOn -> firewallIconProgressOn.value
                        firewallIconPaused -> firewallIconProgressPaused.value
                        firewallIconOff -> firewallIconProgressOff.value
                        else -> 0f
                    }
                    val firewallIconScale = when {
                        firewallIconOn -> 1f + 0.04f * kotlin.math.sin(firewallIconProgress * 2f * Math.PI).toFloat()
                        firewallIconPaused -> 1f + 0.02f * kotlin.math.sin(firewallIconProgress * 2f * Math.PI).toFloat()
                        firewallIconOff -> 1f + 0.015f * kotlin.math.sin(firewallIconProgress * 2f * Math.PI).toFloat()
                        else -> 1f
                    }
                    val firewallIconGlowBase by animateFloatAsState(
                        targetValue = when {
                            firewallIconOn -> 0.32f
                            firewallIconPaused -> 0.24f
                            firewallIconOff -> 0.18f
                            else -> 0f
                        },
                        animationSpec = tween(durationMillis = 400),
                        label = "firewall_shield_glow"
                    )
                    val firewallIconGlowAlpha = firewallIconGlowBase * if (firewallIconAnimating) {
                        val mid = if (firewallIconOff) 0.62f else 0.72f
                        val amp = if (firewallIconOff) 0.16f else 0.28f
                        mid + amp * kotlin.math.sin(firewallIconProgress * 2f * Math.PI).toFloat()
                    } else {
                        1f
                    }

                    if (isAurora) {
                        AuroraBubbleOrb(
                            diameter = 54.dp,
                            isActive = isProtectionActive,
                            ringColor = when {
                                isProtectionActive -> AuroraOrbRingIce
                                isKillSwitchStatus -> WarningAmber
                                else -> WarningAmber
                            },
                            accentGlow = if (firewallVisualState == ProtectionVisualState.ON) {
                                AuroraTealAccent
                            } else {
                                WarningAmber
                            }
                        ) {
                            AuroraAnimatedIcon(
                                imageVector = when {
                                    isKillSwitchStatus -> ImageVector.vectorResource(id = IconsaxR.drawable.twotone_shield)
                                    firewallVisualState == ProtectionVisualState.ON -> ImageVector.vectorResource(id = IconsaxR.drawable.twotone_shield_tick)
                                    firewallVisualState == ProtectionVisualState.PAUSED -> ImageVector.vectorResource(id = IconsaxR.drawable.twotone_shield)
                                    else -> ImageVector.vectorResource(id = IconsaxR.drawable.twotone_shield)
                                },
                                contentDescription = when {
                                    isKillSwitchStatus -> stringResource(R.string.firewall_header_status_kill_switch)
                                    firewallVisualState == ProtectionVisualState.PAUSED -> stringResource(R.string.firewall_header_status_paused)
                                    firewallVisualState == ProtectionVisualState.ON -> stringResource(R.string.firewall_header_status_active)
                                    else -> stringResource(R.string.firewall_header_status_off)
                                },
                                tint = when {
                                    firewallVisualState == ProtectionVisualState.ON -> if (isDark) Color.White else MaterialTheme.colorScheme.onSurface
                                    else -> WarningAmber
                                },
                                size = 25.dp,
                                animate = true,
                                pulseHalo = false,
                                scaleAmplitude = if (firewallVisualState == ProtectionVisualState.ON) 0.06f else 0.03f
                            )
                        }
                    } else {
                        Surface(
                            shape = CircleShape,
                            color = statusColor.copy(alpha = 0.18f),
                            border = BorderStroke(1.dp, statusColor.copy(alpha = 0.38f)),
                            modifier = Modifier
                                .size(44.dp)
                                .testTag("firewall_status_circle")
                                .glassGlow(
                                    color = statusColor,
                                    enabled = blurConfig.style != BlurEngineStyle.OFF,
                                    shape = CircleShape,
                                    intensity = if (firewallVisualState == ProtectionVisualState.ON) 0.85f else 0.50f,
                                    blurRadius = 10.dp
                                )
                                .drawWithCache {
                                    val pad = 3.dp.toPx()
                                    val arcSize = Size(size.width + pad * 2f, size.height + pad * 2f)
                                    val topLeft = Offset(-pad, -pad)
                                    val ringBrush = Brush.sweepGradient(
                                        colors = listOf(
                                            statusColor.copy(alpha = if (firewallVisualState == ProtectionVisualState.ON) 0.90f else 0.75f),
                                            statusColor.copy(alpha = 0.35f),
                                            Color.Transparent
                                        )
                                    )
                                    val stroke = Stroke(width = 2.dp.toPx() * statusBreath, cap = StrokeCap.Round)
                                    val sweep = if (firewallVisualState == ProtectionVisualState.ON) 125f else 95f
                                    onDrawBehind {
                                        drawArc(
                                            brush = ringBrush,
                                            startAngle = 90f + statusRotation,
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
                                IconsaxTwoToneIcon(
                                    imageVector = when {
                                        isKillSwitchStatus -> ImageVector.vectorResource(id = IconsaxR.drawable.twotone_forbidden)
                                        firewallVisualState == ProtectionVisualState.PAUSED -> ImageVector.vectorResource(id = IconsaxR.drawable.twotone_shield_slash)
                                        firewallVisualState == ProtectionVisualState.ON -> ImageVector.vectorResource(id = IconsaxR.drawable.twotone_shield_tick)
                                        else -> ImageVector.vectorResource(id = IconsaxR.drawable.twotone_shield)
                                    },
                                    contentDescription = when {
                                        isKillSwitchStatus -> stringResource(R.string.firewall_header_status_kill_switch)
                                        firewallVisualState == ProtectionVisualState.PAUSED -> stringResource(R.string.firewall_header_status_paused)
                                        firewallVisualState == ProtectionVisualState.ON -> stringResource(R.string.firewall_header_status_active)
                                        else -> stringResource(R.string.firewall_header_status_off)
                                    },
                                    primaryColor = statusColor,
                                    secondaryColor = statusColor.copy(alpha = 0.5f),
                                    iconSize = 24.dp,
                                    modifier = Modifier
                                        .size(22.dp)
                                        .graphicsLayer {
                                            scaleX = firewallIconScale
                                            scaleY = firewallIconScale
                                        }
                                        .drawWithContent {
                                            val firewallGlowColor = if (firewallIconOff) firewallOffNeutralColor else statusColor
                                            if (firewallIconGlowAlpha > 0f) {
                                                drawCircle(
                                                    color = firewallGlowColor.copy(alpha = firewallIconGlowAlpha.coerceIn(0f, 1f)),
                                                    radius = size.minDimension / 2f * 1.18f
                                                )
                                            }
                                            // Protective shield ripple: an expanding ring that fades out.
                                            val firewallRippleColor = if (firewallIconOff) firewallOffNeutralColor else statusColor
                                            val firewallRippleAlphaBase = if (firewallIconOff) 0.18f else if (firewallIconPaused) 0.22f else 0.30f
                                            val firewallRippleAlpha = (1f - firewallIconProgress).coerceIn(0f, 1f) * firewallRippleAlphaBase
                                            if (firewallRippleAlpha > 0f) {
                                                drawCircle(
                                                    color = firewallRippleColor.copy(alpha = firewallRippleAlpha),
                                                    radius = size.minDimension / 2f * (0.7f + 0.7f * firewallIconProgress),
                                                    style = Stroke(width = 1.5.dp.toPx(), cap = StrokeCap.Round)
                                                )
                                            }
                                            drawContent()
                                            // Scanning beam travelling across the shield.
                                            val firewallBeamAlphaBase = if (firewallIconOff) 0.18f else if (firewallIconPaused) 0.22f else 0.32f
                                            val bandWidth = size.width * 0.34f
                                            val x = firewallIconProgress * (size.width + bandWidth) - bandWidth
                                            val highlightAlpha = (kotlin.math.sin(firewallIconProgress * Math.PI).toFloat())
                                                .coerceIn(0f, 1f) * firewallBeamAlphaBase
                                            if (highlightAlpha > 0f) {
                                                val beamColor = if (firewallIconOff) firewallOffNeutralColor else Color.White
                                                drawRect(
                                                    color = beamColor.copy(alpha = highlightAlpha),
                                                    topLeft = Offset(x, 0f),
                                                    size = Size(bandWidth, size.height)
                                                )
                                            }
                                        }
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Column {
                        Text(
                            text = when {
                                isKillSwitchStatus -> stringResource(R.string.firewall_header_kill_switch_title)
                                firewallVisualState == ProtectionVisualState.PAUSED -> stringResource(R.string.firewall_header_paused_title)
                                firewallVisualState == ProtectionVisualState.ON -> stringResource(R.string.firewall_header_active_title)
                                else -> stringResource(R.string.firewall_header_off_title)
                            },
                            style = if (isAurora) {
                                MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                            } else {
                                MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                            },
                            color = if (isAurora && firewallVisualState == ProtectionVisualState.ON) {
                                MaterialTheme.colorScheme.onSurface
                            } else {
                                statusColor
                            }
                        )
                        Spacer(modifier = Modifier.height(1.dp))
                        Text(
                            text = when {
                                isProtectionActive -> if (activeBlockedNowCount == 1) {
                                    stringResource(
                                        R.string.firewall_header_blocked_one,
                                        activeBlockedNowCount
                                    )
                                } else {
                                    stringResource(
                                        R.string.firewall_header_blocked_many,
                                        activeBlockedNowCount
                                    )
                                }
                                isKillSwitchStatus -> if (isFirewallEnabled) {
                                    stringResource(R.string.firewall_header_kill_switch_subtitle_enabled)
                                } else {
                                    stringResource(R.string.firewall_header_kill_switch_subtitle)
                                }
                                else -> stringResource(R.string.firewall_header_enable_hint)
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
                NetGateSwitch(
                    checked = isFirewallEnabled || isKillSwitchStatus,
                    onCheckedChange = { next ->
                        haptics.perform(NetGateHapticCue.FIREWALL_POWER)
                        onToggleFirewall(next)
                    },
                    compact = false,
                    modifier = Modifier
                        .semantics { contentDescription = masterSwitchLabel }
                        .testTag("master_firewall_switch"),
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                        checkedTrackColor = EmeraldPrimary,
                        uncheckedThumbColor = BlockedRed,
                        uncheckedTrackColor = BlockedRed.copy(alpha = 0.28f),
                        uncheckedBorderColor = BlockedRed.copy(alpha = 0.50f)
                    ),
                    auroraUncheckedBorderColor = BlockedRed.copy(alpha = 0.55f),
                    auroraUncheckedTrackColor = BlockedRed.copy(alpha = 0.24f)
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // 2. Radio Status Pills (Wi-Fi ON / Data OFF)
            val isWifiOn = connectionDetails.isWifiRadioEnabled || connectionDetails.isWifiConnected
            val isDataOn = connectionDetails.isMobileDataEnabled || connectionDetails.isMobileDataConnected
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                RadioStatusChip(
                    label = if (isWifiOn) {
                        stringResource(R.string.firewall_header_wifi_on)
                    } else {
                        stringResource(R.string.firewall_header_wifi_off)
                    },
                    isOn = isWifiOn,
                    icon = when {
                        isAurora -> ImageVector.vectorResource(id = IconsaxR.drawable.twotone_wifi)
                        isWifiOn -> ImageVector.vectorResource(id = IconsaxR.drawable.twotone_wifi)
                        else -> ImageVector.vectorResource(id = IconsaxR.drawable.twotone_wifi)
                    },
                    activeAccent = if (isAurora) AuroraTealAccent else primaryColor,
                    inactiveAccent = if (isAurora) AuroraCoralBlocked else BlockedRed,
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
                    icon = when {
                        isAurora -> ImageVector.vectorResource(id = IconsaxR.drawable.twotone_mobile)
                        isDataOn -> ImageVector.vectorResource(id = IconsaxR.drawable.twotone_mobile)
                        else -> ImageVector.vectorResource(id = IconsaxR.drawable.twotone_mobile)
                    },
                    activeAccent = if (isAurora) AuroraTealAccent else primaryColor,
                    inactiveAccent = if (isAurora) AuroraCoralBlocked else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("data_radio_status_chip")
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            // 3. Three Stacked Metric Tiles (WI-FI OFF / DATA OFF / ADS BLK)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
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

            val wifiHighlightColor = if (isDark) WifiAccent else WifiAccentDeep
            val connectionAccent = when (connectionDetails.activeNetworkType) {
                ActiveNetworkType.WIFI -> wifiHighlightColor
                ActiveNetworkType.MOBILE_DATA -> if (isAurora) AuroraTealAccent else EmeraldPrimary
                ActiveNetworkType.OTHER, ActiveNetworkType.NONE -> primaryColor
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                QuickInfoPill(
                    text = conciseConnectionLabel,
                    showChevron = true,
                    highlighted = connectionDetails.activeNetworkType != ActiveNetworkType.NONE,
                    accent = connectionAccent,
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
                            IconsaxTwoToneIcon(
                                imageVector = if (isGlobalWifiBlocked) {
                                    ImageVector.vectorResource(id = IconsaxR.drawable.twotone_lock)
                                } else {
                                    ImageVector.vectorResource(id = IconsaxR.drawable.twotone_wifi_square)
                                },
                                contentDescription = null,
                                primaryColor = alertColor,
                                secondaryColor = alertColor.copy(alpha = 0.5f),
                                iconSize = 16.dp,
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
                        IconsaxTwoToneIcon(
                            imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_arrow_right),
                            contentDescription = stringResource(R.string.firewall_header_cd_open_hotspot),
                iconSize = 16.dp,
                            primaryColor = alertColor, secondaryColor = alertColor.copy(alpha = 0.5f),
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
                isVpnGuardConnecting || isVpnGuardDisconnecting -> WarningAmber
                else -> MaterialTheme.colorScheme.onSurfaceVariant
            }
            val vpnProfileLabel = vpnGuardProfileLabel.ifBlank {
                stringResource(R.string.firewall_header_vpn_default_profile)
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
                IconsaxTwoToneIcon(
                    imageVector = if (isAurora) {
                        ImageVector.vectorResource(id = IconsaxR.drawable.twotone_shield_tick)
                    } else {
                        ImageVector.vectorResource(id = R.drawable.ic_vpn_tunnel_shield)
                    },
                    contentDescription = stringResource(R.string.firewall_header_cd_open_vpn),
                iconSize = 16.dp,
                    primaryColor = if (isAurora && isDark && vpnGuardAccentColor == null) {
                        Color(0xFFE6E8F4)
                    } else {
                        vpnAccent
                    },
                    secondaryColor = (if (isAurora && isDark && vpnGuardAccentColor == null) {
                        Color(0xFFE6E8F4)
                    } else {
                        vpnAccent
                    }).copy(alpha = 0.5f),
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = when {
                        isVpnGuardActive -> stringResource(R.string.firewall_header_vpn_active, vpnProfileLabel)
                        isVpnGuardConnecting -> stringResource(R.string.firewall_header_vpn_connecting, vpnProfileLabel)
                        isVpnGuardDisconnecting -> stringResource(R.string.firewall_header_vpn_disconnecting, vpnProfileLabel)
                        else -> stringResource(R.string.firewall_header_vpn_idle)
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = when {
                        isAurora && isDark -> Color(0xFFE6E8F4)
                        isVpnGuardActive || isVpnGuardConnecting || isVpnGuardDisconnecting ->
                            MaterialTheme.colorScheme.onSurface
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.width(2.dp))
                IconsaxTwoToneIcon(
                    imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_arrow_right),
                    contentDescription = null,
                iconSize = 14.dp,
                    primaryColor = if (isAurora && isDark && vpnGuardAccentColor == null) {
                        Color(0xFFE6E8F4)
                    } else {
                        vpnAccent
                    },
                    secondaryColor = (if (isAurora && isDark && vpnGuardAccentColor == null) {
                        Color(0xFFE6E8F4)
                    } else {
                        vpnAccent
                    }).copy(alpha = 0.5f),
                    modifier = Modifier.size(14.dp)
                )
            }

            if (!vpnGuardError.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = vpnGuardError,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.error,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .padding(horizontal = 4.dp)
                        .testTag("header_vpn_guard_error")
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

            if (!isProtectionActive && !(isKillSwitchStatus && isFirewallEnabled) &&
                (wifiBlockedCount > 0 || dataBlockedCount > 0)
            ) {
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
    val isAurora = LocalRawThemeStyle.current.isAuroraBubble
    val chipShape = if (isAurora) CircleShape else RoundedCornerShape(14.dp)
    Surface(
        modifier = modifier
            .then(
                if (isAurora && isOn) {
                    Modifier.auroraPillGlow(shape = chipShape, enabled = true, accentColor = activeAccent)
                } else {
                    Modifier
                }
            )
            .then(
                if (isAurora) {
                    Modifier.auroraGlassDispersion(
                        shape = chipShape,
                        topSpecularAlpha = 0.44f,
                        cyanEdgeAlpha = 0.34f,
                        pinkEdgeAlpha = 0.34f
                    )
                } else {
                    Modifier
                }
            ),
        shape = chipShape,
        color = when {
            isAurora && isDark -> Color(0xFF242638).copy(alpha = 0.56f)
            isAurora -> Color.White.copy(alpha = 0.78f)
            isOn -> activeAccent.copy(alpha = if (isDark) 0.16f else 0.14f)
            isDark -> Color.White.copy(alpha = 0.05f)
            else -> MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.75f)
        },
        border = BorderStroke(
            1.dp,
            when {
                isAurora -> Color.White.copy(alpha = if (isDark) 0.16f else 0.72f)
                isOn -> activeAccent.copy(alpha = 0.55f)
                isDark -> Color.White.copy(alpha = 0.10f)
                else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.72f)
            }
        )
    ) {
        if (isAurora) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 36.dp)
                    .padding(start = 11.dp, end = 7.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f, fill = false)
                ) {
                    IconsaxTwoToneIcon(
                        imageVector = icon,
                        contentDescription = label,
                        primaryColor = if (isOn) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                        secondaryColor = (if (isOn) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant).copy(alpha = 0.5f),
                        iconSize = 16.dp,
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
                Spacer(modifier = Modifier.width(6.dp))
                AuroraBubbleSwitch(
                    checked = isOn,
                    onCheckedChange = null,
                    compact = true,
                    uncheckedBorderColor = Color.White.copy(alpha = 0.12f),
                    uncheckedTrackColor = if (isDark) Color(0xFF2B2E3B) else Color(0xFFCBD5E1)
                )
            }
        } else {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                IconsaxTwoToneIcon(
                    imageVector = icon,
                    contentDescription = label,
                iconSize = 16.dp,
                    primaryColor = if (isOn) activeAccent else inactiveAccent, secondaryColor = if (isOn) activeAccent else inactiveAccent.copy(alpha = 0.5f),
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
}

@Composable
private fun StatMetricTile(
    label: String,
    count: Int,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val isAurora = LocalRawThemeStyle.current.isAuroraBubble
    val tileShape = RoundedCornerShape(if (isAurora) 16.dp else 14.dp)
    Surface(
        modifier = modifier.then(
            if (isAurora) {
                Modifier.auroraGlassDispersion(
                    shape = tileShape,
                    topSpecularAlpha = 0.44f,
                    cyanEdgeAlpha = 0.30f,
                    pinkEdgeAlpha = 0.30f
                )
            } else {
                Modifier
            }
        ),
        shape = tileShape,
        color = when {
            isAurora && isDark -> Color(0xFF232538).copy(alpha = 0.50f)
            isAurora -> Color.White.copy(alpha = 0.78f)
            isDark -> Color.Black.copy(alpha = 0.22f)
            else -> MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.80f)
        },
        border = BorderStroke(
            1.dp,
            when {
                isAurora -> Color.White.copy(alpha = if (isDark) 0.15f else 0.72f)
                isDark -> Color.White.copy(alpha = 0.10f)
                else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.72f)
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
                style = (if (isAurora) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleSmall)
                    .copy(fontWeight = FontWeight.Bold),
                color = if (isAurora) MaterialTheme.colorScheme.onSurface else accent,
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
    val isAurora = LocalRawThemeStyle.current.isAuroraBubble
    val haptics = LocalNetGateHaptics.current
    val pillShape = if (isAurora) CircleShape else RoundedCornerShape(14.dp)
    val useAuroraPillAura = isAurora && highlighted && !showChevron
    Surface(
        shape = pillShape,
        color = when {
            isAurora && isDark -> Color(0xFF232538).copy(alpha = 0.54f)
            isAurora -> Color.White.copy(alpha = 0.78f)
            highlighted -> accent.copy(alpha = if (isDark) 0.14f else 0.12f)
            isDark -> Color.Black.copy(alpha = 0.20f)
            else -> MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.80f)
        },
        border = BorderStroke(
            1.dp,
            when {
                isAurora -> Color.White.copy(alpha = if (isDark) 0.16f else 0.72f)
                highlighted -> accent.copy(alpha = 0.55f)
                isDark -> Color.White.copy(alpha = 0.12f)
                else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.72f)
            }
        ),
        modifier = modifier
            .heightIn(min = if (isAurora) 40.dp else 38.dp)
            .then(
                if (useAuroraPillAura) {
                    Modifier.auroraPillGlow(shape = pillShape, enabled = true, accentColor = AuroraTealAccent)
                } else {
                    Modifier
                }
            )
            .then(
                if (isAurora) {
                    Modifier.auroraGlassDispersion(
                        shape = pillShape,
                        topSpecularAlpha = 0.44f,
                        cyanEdgeAlpha = 0.30f,
                        pinkEdgeAlpha = 0.30f
                    )
                } else {
                    Modifier
                }
            )
            .clip(pillShape)
            .clickable(onClick = { haptics.perform(NetGateHapticCue.CARD_TOUCH); onClick() })
    ) {
        val textColor = when {
            isAurora && highlighted && showChevron ->
                if (isDark && accent == CloudflareOrange) AuroraAmberSoft else accent
            isAurora -> MaterialTheme.colorScheme.onSurface
            highlighted -> accent
            else -> MaterialTheme.colorScheme.onSurface
        }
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
                    fontWeight = if (highlighted && !isAurora) FontWeight.SemiBold else FontWeight.Medium
                ),
                color = textColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (showChevron) {
                Spacer(modifier = Modifier.width(2.dp))
                IconsaxTwoToneIcon(
                    imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_arrow_right),
                    contentDescription = null,
                iconSize = 14.dp,
                    primaryColor = if (isAurora) textColor.copy(alpha = 0.85f) else MaterialTheme.colorScheme.onSurfaceVariant, secondaryColor = if (isAurora) textColor.copy(alpha = 0.85f) else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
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
    val isAurora = LocalRawThemeStyle.current.isAuroraBubble
    val liveTelemetry = liveTelemetryFlow?.collectAsStateWithLifecycle()?.value ?: fallbackTelemetry
    val stripShape = if (isAurora) CircleShape else RoundedCornerShape(14.dp)
    val innerTileColor = when {
        isAurora && isDark -> Color(0xFF232538).copy(alpha = 0.50f)
        isAurora -> Color.White.copy(alpha = 0.78f)
        isDark -> Color.Black.copy(alpha = 0.22f)
        else -> MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.80f)
    }
    val innerTileBorder = when {
        isAurora -> Color.White.copy(alpha = if (isDark) 0.15f else 0.72f)
        isDark -> Color.White.copy(alpha = 0.10f)
        else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.72f)
    }
    Surface(
        shape = stripShape,
        color = innerTileColor,
        border = BorderStroke(1.dp, innerTileBorder),
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (isAurora) {
                    Modifier.auroraGlassDispersion(
                        shape = stripShape,
                        topSpecularAlpha = 0.44f,
                        cyanEdgeAlpha = 0.30f,
                        pinkEdgeAlpha = 0.30f
                    )
                } else {
                    Modifier
                }
            )
            .clip(stripShape)
            .clickable(onClick = onClick)
            .testTag("header_live_monitor_strip")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 9.dp),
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
                color = if (isAurora) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = usageText,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = if (isAurora && isDark) AuroraAmberSoft else if (isAurora) AuroraAmberGlow else primaryColor,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}
