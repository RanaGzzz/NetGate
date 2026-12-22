package com.aistudio.netgate.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.vectorResource
import io.eyram.iconsax.R as IconsaxR
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aistudio.netgate.data.model.DpiBypassMode
import com.aistudio.netgate.data.model.VpnGuardConnectionState
import com.aistudio.netgate.data.model.VpnGuardRoutingMode
import com.aistudio.netgate.data.model.formatCountdownTimer
import com.aistudio.netgate.data.model.formatDataBytes
import com.aistudio.netgate.data.model.formatSpeedBytesPerSec
import com.aistudio.netgate.data.model.VpnGuardRuntimeState
import com.aistudio.netgate.data.model.isAuroraBubble
import com.aistudio.netgate.data.model.isFuturisticGlass
import com.aistudio.netgate.ui.theme.AuroraBubbleOrb
import com.aistudio.netgate.ui.theme.AuroraGlowingDot
import com.aistudio.netgate.ui.theme.AuroraRimVariant
import com.aistudio.netgate.ui.theme.BlockedRed
import com.aistudio.netgate.ui.theme.BlurEngine.expressiveLiquidTouch
import com.aistudio.netgate.ui.theme.EmeraldPrimary
import com.aistudio.netgate.ui.theme.LocalIsDarkTheme
import com.aistudio.netgate.ui.theme.LocalRawThemeStyle
import com.aistudio.netgate.ui.theme.LocalReducedMotion
import com.aistudio.netgate.ui.theme.LocalAnimationPolicy
import com.aistudio.netgate.ui.theme.rememberLifecycleMotionProgress
import com.aistudio.netgate.ui.theme.MotionTokens
import com.aistudio.netgate.ui.theme.WarningAmber
import com.aistudio.netgate.ui.theme.auroraConicRim
import com.aistudio.netgate.ui.theme.auroraGlassDispersion
import com.aistudio.netgate.ui.theme.auroraSheenBorder
import com.aistudio.netgate.ui.theme.glassTokensFor
import com.aistudio.netgate.ui.theme.rememberGlassCtaBrush

/**
 * Shared Liquid Glass / Aurora Bubble card container for VPN screens.
 * Automatically adapts to every active NetGate theme style, light/dark mode, and reduced motion.
 */
@Composable
internal fun VpnLiquidCardShell(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 22.dp,
    accent: Color? = null,
    isActive: Boolean = false,
    featured: Boolean = false,
    enableBackdropBlur: Boolean = true,
    pressFeedback: Boolean = true,
    content: @Composable ColumnScope.() -> Unit
) {
    val style = LocalRawThemeStyle.current
    val isDark = LocalIsDarkTheme.current
    val reducedMotion = LocalReducedMotion.current
    val isAurora = style.isAuroraBubble
    val shape = RoundedCornerShape(cornerRadius)
    val resolvedAccent = accent ?: MaterialTheme.colorScheme.primary

    val auroraModifier = if (isAurora) {
        if (featured || isActive) {
            Modifier.auroraConicRim(
                shape = shape,
                variant = AuroraRimVariant.FEATURED_CARD,
                primaryOverride = resolvedAccent
            )
        } else {
            Modifier.auroraSheenBorder(
                shape = shape,
                accentTint = resolvedAccent
            )
        }
    } else {
        Modifier
    }

    FrostedSurface(
        shape = shape,
        borderAccent = if (isAurora) null else resolvedAccent.copy(alpha = if (isActive) 0.78f else 0.42f),
        glowAccent = if (isActive) resolvedAccent else null,
        enableBackdropBlur = enableBackdropBlur,
        publishDiagnostics = enableBackdropBlur,
        pressFeedback = pressFeedback,
        modifier = modifier
            .fillMaxWidth()
            .then(auroraModifier)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (isAurora) Modifier.auroraGlassDispersion(shape = shape) else Modifier)
                .animateContentSize(
                    animationSpec = MotionTokens.emphasisSpring(isReducedMotion = reducedMotion)
                )
                .padding(12.dp),
            content = content
        )
    }
}

@Composable
internal fun VpnThemeIconBadge(
    icon: ImageVector,
    accent: Color,
    isActive: Boolean,
    modifier: Modifier = Modifier,
    diameter: Dp = 44.dp,
    iconSize: Dp = 21.dp
) {
    val style = LocalRawThemeStyle.current
    val isDark = LocalIsDarkTheme.current
    val isAurora = style.isAuroraBubble
    val isFuturisticGlass = style.isFuturisticGlass
    val tokens = remember(style, isDark) { glassTokensFor(style, isDark) }
    val animationPolicy = LocalAnimationPolicy.current

    val vpnIconActive = isActive
    val vpnIconOff = !isActive
    val vpnOffNeutralColor = MaterialTheme.colorScheme.onSurfaceVariant
    val vpnIconProgressState = rememberLifecycleMotionProgress(
        active = vpnIconActive && animationPolicy.infiniteAnimationsEnabled,
        durationMillis = 1900,
        label = "vpn_icon_pulse"
    )
    val vpnIconProgressOffState = rememberLifecycleMotionProgress(
        active = vpnIconOff && animationPolicy.infiniteAnimationsEnabled,
        durationMillis = 3200,
        label = "vpn_icon_pulse_off"
    )
    val vpnIconProgress = if (vpnIconActive) vpnIconProgressState.value else if (vpnIconOff) vpnIconProgressOffState.value else 0f
    val vpnIconScale = if (vpnIconActive) {
        1f + 0.02f * kotlin.math.sin(vpnIconProgress * 2f * Math.PI).toFloat()
    } else if (vpnIconOff) {
        1f + 0.012f * kotlin.math.sin(vpnIconProgress * 2f * Math.PI).toFloat()
    } else {
        1f
    }
    // Mechanical shackle lift: a stepped up-hold-down-hold cycle, not a smooth sine.
    val vpnShackleLift = if (vpnIconActive || vpnIconOff) {
        val p = vpnIconProgress
        val amp = if (vpnIconOff) 0.04f else 0.08f
        when {
            p < 0.2f -> -amp * (p / 0.2f)
            p < 0.5f -> -amp
            p < 0.7f -> -amp * (1f - (p - 0.5f) / 0.2f)
            else -> 0f
        }
    } else {
        0f
    }
    val vpnIconGlowBase by animateFloatAsState(
        targetValue = if (vpnIconActive) 0.30f else if (vpnIconOff) 0.18f else 0f,
        animationSpec = tween(durationMillis = 400),
        label = "vpn_icon_glow"
    )
    val vpnIconGlowAlpha = vpnIconGlowBase * if (vpnIconActive || vpnIconOff) {
        val mid = if (vpnIconOff) 0.62f else 0.75f
        val amp = if (vpnIconOff) 0.16f else 0.25f
        mid + amp * kotlin.math.sin(vpnIconProgress * 2f * Math.PI).toFloat()
    } else {
        1f
    }

    if (isAurora) {
        AuroraBubbleOrb(
            diameter = diameter,
            isActive = isActive,
            accentGlow = accent,
            modifier = modifier
        ) {
            AuroraAnimatedIcon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                animate = true,
                pulseHalo = isActive,
                size = iconSize,
                scaleAmplitude = if (isActive) 0.09f else 0.04f
            )
        }
    } else {
        val innerColor = if (isFuturisticGlass) {
            tokens.glassFillTop
        } else {
            accent.copy(alpha = if (isDark) 0.20f else 0.14f)
        }
        Box(
            contentAlignment = Alignment.Center,
            modifier = modifier
                .size(diameter)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            accent.copy(alpha = if (isActive) 0.36f else 0.22f),
                            innerColor
                        )
                    )
                )
                .border(
                    width = 1.dp,
                    color = accent.copy(alpha = if (isActive) 0.65f else 0.40f),
                    shape = CircleShape
                )
        ) {
            IconsaxTwoToneIcon(
                imageVector = icon,
                contentDescription = null,
                iconSize = 24.dp,
                primaryColor = accent, secondaryColor = accent.copy(alpha = 0.5f),
                modifier = Modifier
                    .size(iconSize)
                    .graphicsLayer {
                        scaleX = vpnIconScale
                        scaleY = vpnIconScale
                        translationY = vpnShackleLift * 22f
                    }
                    .drawWithContent {
                        val vpnGlowColor = if (vpnIconOff) vpnOffNeutralColor else accent
                        if (vpnIconGlowAlpha > 0f) {
                            drawCircle(
                                color = vpnGlowColor.copy(alpha = vpnIconGlowAlpha.coerceIn(0f, 1f)),
                                radius = size.minDimension / 2f * 1.20f
                            )
                        }
                        drawContent()
                        // Connection pulse through the lock body: a horizontal bar at the centre
                        // whose width and alpha pulse (not a travelling scan).
                        val vpnPulseColor = if (vpnIconOff) vpnOffNeutralColor else accent
                        val vpnPulseBase = if (vpnIconOff) 0.16f else 0.26f
                        val vpnPulseAlpha = vpnPulseBase * (0.4f + 0.6f * (0.5f + 0.5f * kotlin.math.sin(vpnIconProgress * 2f * Math.PI).toFloat()))
                        val vpnPulseWidth = size.width * (0.25f + 0.35f * (0.5f + 0.5f * kotlin.math.sin(vpnIconProgress * 2f * Math.PI).toFloat()))
                        if (vpnPulseAlpha > 0f) {
                            drawRect(
                                color = vpnPulseColor.copy(alpha = vpnPulseAlpha.coerceIn(0f, 1f)),
                                topLeft = Offset((size.width - vpnPulseWidth) / 2f, size.height * 0.45f),
                                size = Size(vpnPulseWidth, size.height * 0.12f)
                            )
                        }
                    }
            )
        }
    }
}

@Composable
internal fun VpnLiveTelemetryCard(
    runtime: VpnGuardRuntimeState,
    isLocalFirewallActive: Boolean,
    dpiBypassMode: DpiBypassMode,
    nowMillis: Long,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val colorScheme = MaterialTheme.colorScheme
    val isConnected = runtime.connectionState == VpnGuardConnectionState.CONNECTED
    val isConnecting = runtime.connectionState == VpnGuardConnectionState.CONNECTING
    val isError = runtime.connectionState == VpnGuardConnectionState.ERROR

    val cardAccent by animateColorAsState(
        targetValue = when (runtime.connectionState) {
            VpnGuardConnectionState.CONNECTED -> EmeraldPrimary
            VpnGuardConnectionState.CONNECTING -> colorScheme.primary
            VpnGuardConnectionState.DISCONNECTING -> WarningAmber
            VpnGuardConnectionState.ERROR -> BlockedRed
            VpnGuardConnectionState.DISCONNECTED -> colorScheme.primary
        },
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "vpnTelemetryAccent"
    )

    // Maintain a lightweight rolling UI history of real rx/tx speed ticks for the live chart.
    val rxHistory = remember(runtime.activeProfileId) { mutableStateListOf<Float>() }
    val txHistory = remember(runtime.activeProfileId) { mutableStateListOf<Float>() }
    LaunchedEffect(isConnected, nowMillis, runtime.rxSpeedBytesPerSec, runtime.txSpeedBytesPerSec) {
        if (isConnected) {
            rxHistory.add(runtime.rxSpeedBytesPerSec.toFloat().coerceAtLeast(0f))
            txHistory.add(runtime.txSpeedBytesPerSec.toFloat().coerceAtLeast(0f))
            if (rxHistory.size > 24) rxHistory.removeAt(0)
            if (txHistory.size > 24) txHistory.removeAt(0)
        } else {
            rxHistory.clear()
            txHistory.clear()
        }
    }

    VpnLiquidCardShell(
        accent = cardAccent,
        isActive = isConnected || isConnecting,
        featured = isConnected,
        modifier = modifier.testTag("vpn_live_telemetry_card")
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                VpnThemeIconBadge(
                    icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_shield),
                    accent = cardAccent,
                    isActive = isConnected || isConnecting,
                    diameter = 40.dp,
                    iconSize = 19.dp,
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Live Tunnel Telemetry",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val statusHeading = when (runtime.connectionState) {
                        VpnGuardConnectionState.CONNECTED -> "Connected (${runtime.protocol.label})"
                        VpnGuardConnectionState.CONNECTING -> "Connecting (${runtime.protocol.label})…"
                        VpnGuardConnectionState.DISCONNECTING -> "Disconnecting…"
                        VpnGuardConnectionState.ERROR -> "Error"
                        else -> ""
                    }
                    Text(
                        text = statusHeading,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = cardAccent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Surface(
                    shape = CircleShape,
                    color = cardAccent.copy(alpha = if (isDark) 0.18f else 0.12f),
                    border = BorderStroke(1.dp, cardAccent.copy(alpha = 0.45f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(1.dp)
                    ) {
                        AuroraGlowingDot(color = cardAccent, dotSize = 6.dp)
                        Text(
                            text = when (runtime.connectionState) {
                                VpnGuardConnectionState.CONNECTED -> "LIVE"
                                VpnGuardConnectionState.CONNECTING -> "SYNC"
                                VpnGuardConnectionState.DISCONNECTING -> "CLOSING"
                                VpnGuardConnectionState.ERROR -> "ERR"
                                else -> "IDLE"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = cardAccent
                        )
                    }
                }
            }

            if (runtime.activeProfileName.isNotBlank()) {
                Text(
                    text = runtime.activeProfileName + if (runtime.endpoint.isNotBlank()) " • ${runtime.endpoint}" else "",
                    style = MaterialTheme.typography.bodySmall,
                    color = colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (runtime.errorMessage != null && isError) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = BlockedRed.copy(alpha = if (isDark) 0.16f else 0.10f),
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

            if (isConnected) {
                // Real-time dual RX/TX throughput waveform chart inside frosted well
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

                // 2x2 Frosted Telemetry Stat Pills + Full-width Engine/Uptime Pill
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
                        accent = cardAccent,
                        modifier = Modifier.weight(1f)
                    )
                }

                VpnTelemetryStatPill(
                    text = "Active engine: ${runtime.protocol.label} • Profile: ${runtime.activeProfileName.ifBlank { "—" }} • Uptime: ${formatCountdownTimer((nowMillis - runtime.connectedSinceMs).coerceAtLeast(0L))}",
                    accent = colorScheme.onSurfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (isConnected && dpiBypassMode != DpiBypassMode.OFF) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = WarningAmber.copy(alpha = if (isDark) 0.15f else 0.10f),
                    border = BorderStroke(1.dp, WarningAmber.copy(alpha = 0.36f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "DPI Bypass is disconnected & paused because VPN is active (${dpiBypassMode.title}). It will automatically resume when you disconnect VPN.",
                        style = MaterialTheme.typography.bodySmall,
                        color = WarningAmber,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                    )
                }
            }

            Surface(
                shape = CircleShape,
                color = colorScheme.surfaceContainer.copy(alpha = if (isDark) 0.42f else 0.65f),
                border = BorderStroke(0.75.dp, colorScheme.outlineVariant.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    AuroraGlowingDot(
                        color = if (isLocalFirewallActive) EmeraldPrimary else colorScheme.outline,
                        dotSize = 5.dp
                    )
                    val dpiStatusLabel = when {
                        isConnected && dpiBypassMode != DpiBypassMode.OFF -> "Disconnected (${dpiBypassMode.title} paused)"
                        isConnected -> "Disconnected"
                        dpiBypassMode != DpiBypassMode.OFF -> "Enabled (${dpiBypassMode.title})"
                        else -> "Disabled"
                    }
                    Text(
                        text = "Firewall: ${if (isLocalFirewallActive) "Active" else "Inactive"} • DPI Bypass: $dpiStatusLabel",
                        style = MaterialTheme.typography.labelMedium,
                        color = colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (isLocalFirewallActive && !isConnected && !isConnecting) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = colorScheme.primary.copy(alpha = if (isDark) 0.14f else 0.09f),
                    border = BorderStroke(1.dp, colorScheme.primary.copy(alpha = 0.34f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Android permits one active VPN service at a time — connecting a VPN tunnel will pause NetGate's local firewall TUN until you disconnect.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }
        }
    }
}

@Composable
internal fun VpnTelemetryWaveformWell(
    rxSamples: List<Float>,
    txSamples: List<Float>,
    rxColor: Color,
    txColor: Color,
    isLive: Boolean = true,
    ambientAccent: Color = rxColor
) {
    val isDark = LocalIsDarkTheme.current
    val reducedMotion = LocalReducedMotion.current
    val animationPolicy = LocalAnimationPolicy.current
    val outlineColor = MaterialTheme.colorScheme.outlineVariant
    val ambientPhase = rememberLifecycleMotionProgress(
        active = !isLive && !reducedMotion && animationPolicy.infiniteAnimationsEnabled,
        durationMillis = 3800,
        label = "vpn_ambient_wave_phase"
    ).value

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = if (isDark) 0.50f else 0.70f),
        border = BorderStroke(
            width = 0.85.dp,
            color = if (isLive) rxColor.copy(alpha = 0.42f) else ambientAccent.copy(alpha = 0.28f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .height(if (isLive) 78.dp else 62.dp)
            .testTag(if (isLive) "vpn_waveform_live" else "vpn_waveform_ambient")
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 10.dp, vertical = 10.dp)
            ) {
                val gridAlpha = if (isDark) 0.14f else 0.18f
                for (i in 1..2) {
                    val y = size.height * (i / 3f)
                    drawLine(
                        color = outlineColor.copy(alpha = gridAlpha),
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = 1.dp.toPx()
                    )
                }

                if (!isLive) {
                    // Ambient glowing wave matching the active engine's NetGate icon color
                    val w = size.width
                    val h = size.height
                    val centerY = h * 0.58f
                    val steps = 56
                    val pRad = ambientPhase * (2.0 * Math.PI)
                    val breathe = 0.80f + 0.20f * kotlin.math.sin(pRad).toFloat()

                    fun buildAmbientPath(freq: Float, shift: Double, ampFrac: Float): Path {
                        return Path().apply {
                            for (i in 0..steps) {
                                val norm = i / steps.toFloat()
                                val x = w * norm
                                val env = kotlin.math.sin(norm * Math.PI).toFloat().coerceIn(0f, 1f)
                                val y = centerY - (h * ampFrac * breathe) * env *
                                    kotlin.math.sin(norm * freq * Math.PI + pRad + shift).toFloat()
                                if (i == 0) moveTo(x, y) else lineTo(x, y)
                            }
                        }
                    }

                    val primaryPath = buildAmbientPath(freq = 3.2f, shift = 0.0, ampFrac = 0.34f)
                    val secondaryPath = buildAmbientPath(freq = 2.6f, shift = 1.35, ampFrac = 0.22f)
                    val fillPath = Path().apply {
                        addPath(primaryPath)
                        lineTo(w, h)
                        lineTo(0f, h)
                        close()
                    }

                    drawPath(
                        path = fillPath,
                        brush = Brush.verticalGradient(
                            colors = listOf(ambientAccent.copy(alpha = 0.24f), Color.Transparent)
                        )
                    )
                    // Secondary softer wave
                    drawPath(
                        path = secondaryPath,
                        color = ambientAccent.copy(alpha = 0.36f),
                        style = Stroke(width = 1.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                    // Soft glow halo around primary wave
                    drawPath(
                        path = primaryPath,
                        color = ambientAccent.copy(alpha = 0.28f),
                        style = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                    // Crisp luminous primary wave
                    drawPath(
                        path = primaryPath,
                        color = ambientAccent.copy(alpha = 0.90f),
                        style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                    // Subtle travelling glow node
                    val dotNorm = (0.12f + 0.76f * ambientPhase).coerceIn(0f, 1f)
                    val dotEnv = kotlin.math.sin(dotNorm * Math.PI).toFloat().coerceIn(0f, 1f)
                    val dotX = w * dotNorm
                    val dotY = centerY - (h * 0.34f * breathe) * dotEnv *
                        kotlin.math.sin(dotNorm * 3.2f * Math.PI + pRad).toFloat()
                    drawCircle(
                        color = ambientAccent.copy(alpha = 0.32f),
                        radius = 7.dp.toPx(),
                        center = Offset(dotX, dotY)
                    )
                    drawCircle(
                        color = ambientAccent,
                        radius = 2.6.dp.toPx(),
                        center = Offset(dotX, dotY)
                    )
                } else {
                    val maxVal = maxOf(
                        rxSamples.maxOrNull() ?: 0f,
                        txSamples.maxOrNull() ?: 0f,
                        1024f
                    )

                    fun drawWave(values: List<Float>, strokeColor: Color, withHalo: Boolean) {
                        val padded = if (values.size >= 2) values else listOf(0f, values.firstOrNull() ?: 0f)
                        val stepX = size.width / (padded.size - 1).coerceAtLeast(1)
                        val pts = padded.mapIndexed { idx, v ->
                            val norm = (v / maxVal).coerceIn(0f, 1f)
                            Offset(
                                x = idx * stepX,
                                y = size.height - norm * (size.height * 0.85f) - size.height * 0.06f
                            )
                        }

                        val linePath = Path().apply {
                            moveTo(pts.first().x, pts.first().y)
                            for (i in 1 until pts.size) {
                                val prev = pts[i - 1]
                                val curr = pts[i]
                                val midX = (prev.x + curr.x) * 0.5f
                                cubicTo(midX, prev.y, midX, curr.y, curr.x, curr.y)
                            }
                        }

                        val fillPath = Path().apply {
                            addPath(linePath)
                            lineTo(pts.last().x, size.height)
                            lineTo(pts.first().x, size.height)
                            close()
                        }

                        drawPath(
                            path = fillPath,
                            brush = Brush.verticalGradient(
                                colors = listOf(strokeColor.copy(alpha = 0.30f), Color.Transparent)
                            )
                        )
                        if (withHalo) {
                            drawPath(
                                path = linePath,
                                color = strokeColor.copy(alpha = 0.28f),
                                style = Stroke(
                                    width = 6.dp.toPx(),
                                    cap = StrokeCap.Round,
                                    join = StrokeJoin.Round
                                )
                            )
                        }
                        drawPath(
                            path = linePath,
                            color = strokeColor,
                            style = Stroke(
                                width = 2.dp.toPx(),
                                cap = StrokeCap.Round,
                                join = StrokeJoin.Round
                            )
                        )
                        // Highlight latest live point
                        val tip = pts.last()
                        drawCircle(color = strokeColor.copy(alpha = 0.32f), radius = 6.dp.toPx(), center = tip)
                        drawCircle(color = strokeColor, radius = 2.5.dp.toPx(), center = tip)
                    }

                    drawWave(rxSamples, rxColor, withHalo = true)
                    drawWave(txSamples, txColor, withHalo = false)
                }
            }

            if (isLive) {
                Row(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(rxColor)
                        )
                        Text(
                            text = "RX ↓",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(txColor)
                        )
                        Text(
                            text = "TX ↑",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                Row(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    AuroraGlowingDot(color = ambientAccent, dotSize = 4.5.dp)
                    Text(
                        text = "Standby",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = ambientAccent.copy(alpha = 0.90f)
                    )
                }
            }
        }
    }
}

@Composable
internal fun VpnTelemetryStatPill(
    text: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = if (isDark) 0.45f else 0.72f),
        border = BorderStroke(0.75.dp, accent.copy(alpha = 0.28f)),
        modifier = modifier
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium.copy(fontSize = 11.5.sp),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
        )
    }
}

/**
 * Horizontal Liquid Glass progress bar for throughput, relay load, or split-tunnel scope.
 */
@Composable
internal fun VpnGlassProgressBar(
    label: String,
    valueText: String,
    fraction: Float,
    accent: Color,
    modifier: Modifier = Modifier,
    secondaryAccent: Color = MaterialTheme.colorScheme.secondary
) {
    val isDark = LocalIsDarkTheme.current
    val reducedMotion = LocalReducedMotion.current
    val clamped = fraction.coerceIn(0f, 1f)
    val animatedFraction by animateFloatAsState(
        targetValue = clamped,
        animationSpec = MotionTokens.emphasisSpring(isReducedMotion = reducedMotion),
        label = "vpnGlassBar"
    )

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = if (isDark) 0.44f else 0.68f),
        border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.30f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            verticalArrangement = Arrangement.spacedBy(1.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = valueText,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = if (isDark) 0.16f else 0.12f))
            ) {
                if (animatedFraction > 0f) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(animatedFraction.coerceAtLeast(0.05f))
                            .clip(CircleShape)
                            .background(Brush.horizontalGradient(listOf(accent, secondaryAccent)))
                    )
                }
            }
        }
    }
}

/**
 * 5-bar signal strength meter strictly derived from server latency (`pingMs`).
 */
@Composable
internal fun VpnSignalBars(
    pingMs: Int,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val activeBars = when {
        pingMs <= 0 -> 0
        pingMs <= 40 -> 5
        pingMs <= 80 -> 4
        pingMs <= 140 -> 3
        pingMs <= 220 -> 2
        else -> 1
    }
    val inactiveColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
    Canvas(
        modifier = modifier
            .size(width = 24.dp, height = 16.dp)
            .semantics {
                contentDescription = if (pingMs > 0) "Latency $pingMs milliseconds" else "Latency unavailable"
            }
    ) {
        val barWidth = size.width / 7.5f
        val gap = (size.width - barWidth * 5f) / 4f
        for (i in 0 until 5) {
            val barFraction = 0.30f + i * 0.175f
            val barHeight = size.height * barFraction
            val x = i * (barWidth + gap)
            val y = size.height - barHeight
            drawRoundRect(
                color = if (i < activeBars) accent else inactiveColor,
                topLeft = Offset(x, y),
                size = Size(barWidth, barHeight),
                cornerRadius = CornerRadius(barWidth * 0.5f, barWidth * 0.5f)
            )
        }
    }
}

/**
 * 44dp frosted glass capsule search input paired with circular frosted refresh button.
 */
@Composable
internal fun VpnCapsuleSearchAndRefreshBar(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    isLoading: Boolean,
    onRefresh: () -> Unit,
    searchTestTag: String,
    refreshTestTag: String,
    refreshContentDescription: String,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val accent = MaterialTheme.colorScheme.primary
    var focused by remember { mutableStateOf(false) }

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = if (isDark) 0.50f else 0.75f),
            border = BorderStroke(
                width = 1.dp,
                color = if (focused) accent.copy(alpha = 0.80f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
            ),
            modifier = Modifier
                .weight(1f)
                .height(46.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                IconsaxTwoToneIcon(
                    imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_search_normal),
                    contentDescription = null,
                iconSize = 18.dp,
                    primaryColor = if (focused) accent else MaterialTheme.colorScheme.onSurfaceVariant, secondaryColor = if (focused) accent else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.size(18.dp)
                )
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (query.isEmpty()) {
                        Text(
                            text = placeholder,
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    BasicTextField(
                        value = query,
                        onValueChange = onQueryChange,
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodySmall.copy(
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        ),
                        cursorBrush = SolidColor(accent),
                        modifier = Modifier
                            .fillMaxWidth()
                            .onFocusChanged { focused = it.isFocused }
                            .testTag(searchTestTag)
                    )
                }
                if (query.isNotEmpty()) {
                    IconButton(
                        onClick = { onQueryChange("") },
                        modifier = Modifier.size(28.dp)
                    ) {
                        IconsaxTwoToneIcon(
                            imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_close_circle),
                            contentDescription = "Clear search",
                iconSize = 16.dp,
                            primaryColor = MaterialTheme.colorScheme.onSurfaceVariant, secondaryColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }

        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = if (isDark) 0.56f else 0.80f),
            border = BorderStroke(1.dp, accent.copy(alpha = 0.40f)),
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .size(46.dp)
                .clip(CircleShape)
                .clickable(enabled = !isLoading, onClick = onRefresh)
                .testTag(refreshTestTag)
        ) {
            Box(contentAlignment = Alignment.Center) {
                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = accent
                    )
                } else {
                    IconsaxTwoToneIcon(
                        imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_refresh),
                        contentDescription = refreshContentDescription,
                iconSize = 20.dp,
                        primaryColor = accent, secondaryColor = accent.copy(alpha = 0.5f),
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

/**
 * Liquid Glass capsule action button supporting gradient primary CTAs, destructive active states,
 * and frosted glass secondary actions while maintaining accessible touch targets.
 */
@Composable
internal fun VpnCapsuleActionPill(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    isLoading: Boolean = false,
    enabled: Boolean = true,
    isPrimary: Boolean = false,
    isDestructive: Boolean = false,
    accent: Color = MaterialTheme.colorScheme.primary,
    contentPadding: PaddingValues = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
) {
    val style = LocalRawThemeStyle.current
    val isDark = LocalIsDarkTheme.current
    val reducedMotion = LocalReducedMotion.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.96f else 1f,
        animationSpec = MotionTokens.emphasisSpring(isReducedMotion = reducedMotion),
        label = "vpnCapsuleScale"
    )
    val glassCtaBrush = rememberGlassCtaBrush(style, isDark)
    val primaryBgBrush = remember(isDestructive, style, isDark, glassCtaBrush, accent) {
        when {
            isDestructive -> Brush.horizontalGradient(
                listOf(BlockedRed, lerp(BlockedRed, Color(0xFF991B1B), 0.25f))
            )
            style.isFuturisticGlass -> glassCtaBrush
            else -> Brush.horizontalGradient(
                listOf(accent, lerp(accent, Color.White, if (isDark) 0.12f else 0.0f))
            )
        }
    }
    val secondaryBg = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = if (isDark) 0.50f else 0.78f)
    val borderBrush = if (isPrimary) {
        SolidColor(Color.White.copy(alpha = if (isDark) 0.34f else 0.42f))
    } else {
        SolidColor(accent.copy(alpha = if (isDark) 0.42f else 0.34f))
    }
    val contentColor = when {
        isDestructive -> Color.White
        isPrimary -> if (style.isFuturisticGlass) {
            MaterialTheme.colorScheme.onPrimary
        } else if (accent.luminance() > 0.55f) {
            Color(0xFF04131B)
        } else {
            Color.White
        }
        else -> MaterialTheme.colorScheme.onSurface
    }.copy(alpha = if (enabled) 1f else 0.55f)

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .defaultMinSize(minHeight = 42.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .then(
                if (isPrimary && enabled) {
                    Modifier.shadow(
                        elevation = 8.dp,
                        shape = CircleShape,
                        ambientColor = (if (isDestructive) BlockedRed else accent).copy(alpha = 0.42f),
                        spotColor = (if (isDestructive) BlockedRed else accent).copy(alpha = 0.42f)
                    )
                } else {
                    Modifier
                }
            )
            .clip(CircleShape)
            .then(
                if (isPrimary) {
                    Modifier.background(primaryBgBrush)
                } else {
                    Modifier.background(secondaryBg)
                }
            )
            .border(width = 1.dp, brush = borderBrush, shape = CircleShape)
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                onClick = onClick
            )
            .padding(contentPadding)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(15.dp),
                    strokeWidth = 2.dp,
                    color = contentColor
                )
                Spacer(modifier = Modifier.width(6.dp))
            } else if (icon != null) {
                IconsaxTwoToneIcon(
                    imageVector = icon,
                    contentDescription = null,
                iconSize = 16.dp,
                    primaryColor = contentColor, secondaryColor = contentColor.copy(alpha = 0.5f),
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(5.dp))
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.5.sp),
                fontWeight = if (isPrimary) FontWeight.SemiBold else FontWeight.Medium,
                color = contentColor,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
internal fun VpnCapsuleIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    accent: Color = MaterialTheme.colorScheme.primary
) {
    val isDark = LocalIsDarkTheme.current
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = if (isDark) 0.50f else 0.78f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.36f)),
        modifier = modifier
            .minimumInteractiveComponentSize()
            .expressiveLiquidTouch()
            .size(42.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
    ) {
        Box(contentAlignment = Alignment.Center) {
            IconsaxTwoToneIcon(
                imageVector = icon,
                contentDescription = contentDescription,
                iconSize = 18.dp,
                primaryColor = MaterialTheme.colorScheme.onSurface, secondaryColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

/**
 * Reimagined 2x2 Liquid Glass Bento grid card for "Load or Generate Profiles" in Add Config tab.
 */
@Composable
internal fun VpnAddConfigBentoCard(
    isGeneratingWarp: Boolean,
    onGenerateWarp: () -> Unit,
    onImportConf: () -> Unit,
    onPasteConf: () -> Unit,
    onGenerateKeypair: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    val accent = colorScheme.primary
    val secondary = colorScheme.secondary
    val tertiary = colorScheme.tertiary

    VpnLiquidCardShell(
        accent = accent,
        isActive = isGeneratingWarp,
        featured = true,
        modifier = modifier
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                VpnThemeIconBadge(
                    icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_cloud),
                    accent = accent,
                    isActive = isGeneratingWarp,
                    diameter = 44.dp,
                    iconSize = 22.dp,
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
                    Text(
                        text = "Load or Generate Profiles",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = accent
                    )
                    Text(
                        text = "Create a live Cloudflare WARP config, or import your own WireGuard (.conf) and OpenVPN (.ovpn) files to connect securely.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                VpnAddConfigBentoTile(
                    title = if (isGeneratingWarp) "Registering WARP…" else "Generate WARP .conf",
                    subtitle = "Instant live tunnel",
                    icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_flash),
                    accent = accent,
                    highlighted = true,
                    isLoading = isGeneratingWarp,
                    enabled = !isGeneratingWarp,
                    onClick = onGenerateWarp,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .testTag("vpn_guard_generate_warp_button")
                )
                VpnAddConfigBentoTile(
                    title = "Load .conf / .ovpn File",
                    subtitle = "Browse device files",
                    icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_folder_open),
                    accent = secondary,
                    onClick = onImportConf,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .testTag("vpn_guard_import_conf_button")
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                VpnAddConfigBentoTile(
                    title = "Paste Config Text",
                    subtitle = "Raw WireGuard / OVPN",
                    icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_clipboard),
                    accent = tertiary,
                    onClick = onPasteConf,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .testTag("vpn_guard_paste_conf_button")
                )
                VpnAddConfigBentoTile(
                    title = "New Keypair .conf",
                    subtitle = "Curve25519 template",
                    icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_lock),
                    accent = EmeraldPrimary,
                    onClick = onGenerateKeypair,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .testTag("vpn_guard_keypair_button")
                )
            }
        }
    }
}

@Composable
private fun VpnAddConfigBentoTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    highlighted: Boolean = false,
    isLoading: Boolean = false,
    enabled: Boolean = true
) {
    val isDark = LocalIsDarkTheme.current
    val shape = RoundedCornerShape(16.dp)
    val tileBg = if (highlighted) {
        Brush.linearGradient(
            listOf(
                accent.copy(alpha = if (isDark) 0.24f else 0.16f),
                MaterialTheme.colorScheme.secondary.copy(alpha = if (isDark) 0.16f else 0.10f)
            )
        )
    } else {
        SolidColor(MaterialTheme.colorScheme.surfaceContainer.copy(alpha = if (isDark) 0.46f else 0.72f))
    }

    Box(
        modifier = modifier
            .defaultMinSize(minHeight = 84.dp)
            .expressiveLiquidTouch(enabled = enabled)
            .clip(shape)
            .background(tileBg)
            .border(
                width = 1.dp,
                color = accent.copy(alpha = if (highlighted) 0.55f else 0.30f),
                shape = shape
            )
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = if (isDark) 0.20f else 0.14f))
                    .border(1.dp, accent.copy(alpha = 0.42f), CircleShape)
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = accent
                    )
                } else {
                    IconsaxTwoToneIcon(
                        imageVector = icon,
                        contentDescription = null,
                iconSize = 18.dp,
                        primaryColor = accent, secondaryColor = accent.copy(alpha = 0.5f),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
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
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
