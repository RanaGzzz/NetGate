package com.aistudio.netgate.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.vectorResource
import io.eyram.iconsax.R as IconsaxR
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aistudio.netgate.data.model.DnsTransportMode
import com.aistudio.netgate.data.model.DpiBypassMode
import com.aistudio.netgate.ui.theme.BlockedRed
import com.aistudio.netgate.ui.theme.EmeraldPrimary
import com.aistudio.netgate.ui.theme.LocalEffectivePerformancePriority
import com.aistudio.netgate.ui.theme.LocalAnimationPolicy
import com.aistudio.netgate.ui.theme.rememberLifecycleMotionProgress
import com.aistudio.netgate.ui.theme.LocalIsDarkTheme
import com.aistudio.netgate.ui.theme.LocalReducedMotion
import com.aistudio.netgate.ui.theme.MotionTokens
import com.aistudio.netgate.ui.theme.WarningAmber
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import com.aistudio.netgate.data.model.isAuroraBubble
import com.aistudio.netgate.ui.theme.AuroraBubbleOrb
import com.aistudio.netgate.ui.theme.AuroraRimVariant
import com.aistudio.netgate.ui.theme.LocalRawThemeStyle
import com.aistudio.netgate.ui.theme.NetGateSwitch
import com.aistudio.netgate.ui.theme.WifiAccent
import com.aistudio.netgate.ui.theme.auroraConicRim
import kotlin.math.sin
import com.aistudio.netgate.ui.theme.glassGlow

private val CHUNK_SIZE_OPTIONS = listOf(2, 3, 4, 8, 16)

@Composable
fun DpiBypassShieldCard(
    dpiBypassMode: DpiBypassMode,
    dpiFragmentChunkSize: Int,
    dpiIdleKeepAliveEnabled: Boolean,
    blockQuicForDpiBypass: Boolean,
    antiDnsPoisonEnabled: Boolean,
    dnsTransportMode: DnsTransportMode,
    dpiBypassedConnectionsCount: Long,
    dpiAutopilotLearnedCount: Int,
    antiDnsPoisonBlockedCount: Long,
    quicStrippedCount: Long,
    isFirewallActive: Boolean,
    isVpnActive: Boolean = false,
    onSelectDpiMode: (DpiBypassMode) -> Unit,
    onSelectChunkSize: (Int) -> Unit,
    onToggleIdleKeepAlive: (Boolean) -> Unit,
    onToggleBlockQuic: (Boolean) -> Unit,
    onToggleAntiDnsPoison: (Boolean) -> Unit,
    onSelectDnsTransportMode: (DnsTransportMode) -> Unit,
    onFlushCache: () -> Unit,
    onRequestEnableFirewall: () -> Unit,
    onOpenVpnDpiLogs: (() -> Unit)? = null,
    collapsibleTuning: Boolean = false,
    initiallyTuningExpanded: Boolean = false,
    showBottomGuardsInCard: Boolean = true,
    modifier: Modifier = Modifier
) {
    val isEnabled = dpiBypassMode != DpiBypassMode.OFF
    val isPausedByVpn = isEnabled && isVpnActive
    val primaryAccent = MaterialTheme.colorScheme.primary
    val effectivePriority = LocalEffectivePerformancePriority.current
    val reducedMotion = LocalReducedMotion.current
    // Green while the DPI engine runs, amber while it waits for the firewall or VPN, red while off.
    val targetAccent = when {
        !isEnabled -> BlockedRed
        isPausedByVpn -> WarningAmber
        isFirewallActive -> EmeraldPrimary
        else -> WarningAmber
    }
    val accent by animateColorAsState(
        targetValue = targetAccent,
        animationSpec = MotionTokens.cleanTween(240, effectivePriority, reducedMotion),
        label = "dpi_bypass_accent"
    )
    val animationPolicy = LocalAnimationPolicy.current
    val dpiIconOn = isEnabled && isFirewallActive && !isPausedByVpn
    val dpiIconPaused = isEnabled && (isPausedByVpn || !isFirewallActive)
    val dpiIconOff = !isEnabled
    val dpiIconActive = dpiIconOn || dpiIconPaused
    val dpiIconAnimating = dpiIconActive || dpiIconOff
    val dpiOffNeutralColor = MaterialTheme.colorScheme.onSurfaceVariant
    val dpiIconProgressOn = rememberLifecycleMotionProgress(
        active = dpiIconOn && animationPolicy.infiniteAnimationsEnabled,
        durationMillis = 1800,
        label = "dpi_icon_pulse_on"
    )
    val dpiIconProgressPaused = rememberLifecycleMotionProgress(
        active = dpiIconPaused && animationPolicy.infiniteAnimationsEnabled,
        durationMillis = 2800,
        label = "dpi_icon_pulse_paused"
    )
    val dpiIconProgressOff = rememberLifecycleMotionProgress(
        active = dpiIconOff && animationPolicy.infiniteAnimationsEnabled,
        durationMillis = 3600,
        label = "dpi_icon_pulse_off"
    )
    val dpiIconProgress = when {
        dpiIconOn -> dpiIconProgressOn.value
        dpiIconPaused -> dpiIconProgressPaused.value
        dpiIconOff -> dpiIconProgressOff.value
        else -> 0f
    }
    val dpiIconScale = when {
        dpiIconOn -> 1f + 0.03f * kotlin.math.sin(dpiIconProgress * 2f * Math.PI).toFloat()
        dpiIconPaused -> 1f + 0.015f * kotlin.math.sin(dpiIconProgress * 2f * Math.PI).toFloat()
        dpiIconOff -> 1f + 0.012f * kotlin.math.sin(dpiIconProgress * 2f * Math.PI).toFloat()
        else -> 1f
    }
    val dpiIconGlowBase by animateFloatAsState(
        targetValue = when {
            dpiIconOn -> 0.30f
            dpiIconPaused -> 0.22f
            dpiIconOff -> 0.16f
            else -> 0f
        },
        animationSpec = tween(durationMillis = 400),
        label = "dpi_icon_glow"
    )
    val dpiIconGlowAlpha = dpiIconGlowBase * if (dpiIconAnimating) {
        val mid = if (dpiIconOff) 0.62f else 0.75f
        val amp = if (dpiIconOff) 0.16f else 0.25f
        mid + amp * kotlin.math.sin(dpiIconProgress * 2f * Math.PI).toFloat()
    } else {
        1f
    }
    var tuningExpanded by rememberSaveable { mutableStateOf(initiallyTuningExpanded) }
    val chevronRotation by animateFloatAsState(
        targetValue = if (tuningExpanded) 180f else 0f,
        animationSpec = MotionTokens.emphasisSpring(effectivePriority, 0.85f, Spring.StiffnessMedium, reducedMotion),
        label = "dpi_tuning_chevron"
    )

    val isAurora = LocalRawThemeStyle.current.isAuroraBubble
    val heroShape = RoundedCornerShape(22.dp)
    FrostedSurface(
        shape = heroShape,
        tintColor = accent.copy(alpha = 0.08f),
        borderAccent = accent.copy(alpha = if (isEnabled) 0.56f else 0.46f),
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (isAurora) {
                    Modifier.auroraConicRim(
                        shape = heroShape,
                        variant = AuroraRimVariant.HERO,
                        primaryOverride = accent
                    )
                } else {
                    Modifier
                }
            )
            .testTag("dpi_bypass_card")
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    if (isAurora) {
                        AuroraBubbleOrb(
                            diameter = 50.dp,
                            isActive = isEnabled,
                            accentGlow = accent
                        ) {
                            AuroraAnimatedTwoToneIcon(
                                imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_flash),
                                contentDescription = null,
                                primaryColor = accent,
                                secondaryColor = accent.copy(alpha = 0.5f),
                                animate = true,
                                pulseHalo = isEnabled,
                                size = 23.dp,
                                scaleAmplitude = if (isEnabled) 0.09f else 0.04f
                            )
                        }
                    } else {
                        Surface(
                            shape = CircleShape,
                            color = accent.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, accent.copy(alpha = 0.40f)),
                            modifier = Modifier
                                .size(42.dp)
                                .glassGlow(
                                    color = accent,
                                    enabled = isEnabled,
                                    shape = CircleShape,
                                    intensity = 0.75f,
                                    blurRadius = 10.dp
                                )
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                IconsaxTwoToneIcon(
                                    imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_shield),
                                    contentDescription = null,
                                    primaryColor = accent,
                                    secondaryColor = accent.copy(alpha = 0.5f),
                                    iconSize = 22.dp,
                                    modifier = Modifier
                                        .size(22.dp)
                                        .graphicsLayer {
                                            scaleX = dpiIconScale
                                            scaleY = dpiIconScale
                                        }
                                        .drawWithContent {
                                            val glowRadius = size.minDimension / 2f * if (dpiIconOn) {
                                                1.12f + 0.08f * kotlin.math.sin(dpiIconProgress * 2f * Math.PI).toFloat()
                                            } else {
                                                1.12f
                                            }
                                            val dpiGlowColor = if (dpiIconOff) dpiOffNeutralColor else accent
                                            if (dpiIconGlowAlpha > 0f) {
                                                drawCircle(
                                                    color = dpiGlowColor.copy(alpha = dpiIconGlowAlpha.coerceIn(0f, 1f)),
                                                    radius = glowRadius
                                                )
                                            }
                                            // Faint traversal path through the shield.
                                            val pathColor = if (dpiIconOff) dpiOffNeutralColor else if (dpiIconPaused) WarningAmber else accent
                                            drawLine(
                                                color = pathColor.copy(alpha = 0.22f),
                                                start = Offset(size.width / 2f, 0f),
                                                end = Offset(size.width / 2f, size.height),
                                                strokeWidth = 1.dp.toPx()
                                            )
                                            drawContent()
                                            // Packet passage: small indicators travel top->bottom along the path.
                                            val packetBase = if (dpiIconOff) 0.18f else if (dpiIconPaused) 0.22f else 0.32f
                                            val packetColor = if (dpiIconOff) dpiOffNeutralColor else if (dpiIconPaused) WarningAmber else Color.White
                                            for (i in 0..2) {
                                                val phase = ((dpiIconProgress + i * 0.33f) % 1f)
                                                val y = size.height * (0.12f + 0.76f * phase)
                                                val alpha = kotlin.math.sin(phase * Math.PI).toFloat().coerceIn(0f, 1f) * packetBase
                                                if (alpha > 0f) {
                                                    drawCircle(
                                                        color = packetColor.copy(alpha = alpha),
                                                        radius = 2.dp.toPx(),
                                                        center = Offset(size.width / 2f, y)
                                                    )
                                                }
                                            }
                                        }
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = if (collapsibleTuning) "DPI Bypass Strategy" else "DPI Bypass Shield",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            if (!collapsibleTuning) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = accent.copy(alpha = 0.15f)
                                ) {
                                    Text(
                                        text = if (isEnabled) dpiBypassMode.title.uppercase() else "OFF",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = accent,
                                        maxLines = 1,
                                        softWrap = false,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                        Text(
                            text = when {
                                !isEnabled -> "Rootless TLS SNI fragmentation & anti-DPI engine"
                                isPausedByVpn -> "Temporarily Paused"
                                isFirewallActive && collapsibleTuning -> "${dpiBypassMode.title} Active"
                                isFirewallActive -> dpiBypassMode.subtitle
                                else -> "Ready • Activate NetGate Firewall to intercept DPI"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = when {
                                isPausedByVpn || (isEnabled && !isFirewallActive) -> WarningAmber
                                isEnabled && collapsibleTuning -> accent
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))
                NetGateSwitch(
                    checked = isEnabled,
                    onCheckedChange = { checked ->
                        val nextMode = if (checked) DpiBypassMode.AUTOPILOT else DpiBypassMode.OFF
                        onSelectDpiMode(nextMode)
                        if (checked && !isFirewallActive) {
                            onRequestEnableFirewall()
                        }
                    },
                    compact = false,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                        checkedTrackColor = primaryAccent
                    ),
                    modifier = Modifier.testTag("dpi_master_switch")
                )
            }

            if (isPausedByVpn) {
                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = WarningAmber.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, WarningAmber.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconsaxTwoToneIcon(
                            imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_shield),
                            contentDescription = null,
                            primaryColor = WarningAmber,
                            secondaryColor = WarningAmber.copy(alpha = 0.5f),
                            iconSize = 16.dp,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "NetGate VPN is currently active. DPI Bypass cannot run simultaneously with VPN and will automatically resume after VPN disconnects.",
                            style = MaterialTheme.typography.bodySmall,
                            color = WarningAmber,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Bento Hero Split: Left Live TCP Fragmentation Waveform, Right Stacked Status Pills
            val isDarkHero = LocalIsDarkTheme.current
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = if (isDarkHero) 0.36f else 0.72f),
                    border = BorderStroke(1.dp, accent.copy(alpha = if (isEnabled) 0.28f else 0.16f)),
                    modifier = Modifier
                        .weight(1.22f)
                        .height(102.dp)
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
                                text = "TCP Split Waveform",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = accent.copy(alpha = if (isDarkHero) 0.20f else 0.12f)
                            ) {
                                Text(
                                    text = "${dpiFragmentChunkSize}B Chunk",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                                    fontWeight = FontWeight.Bold,
                                    color = accent,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        DpiFragmentationWaveformCanvas(
                            isEnabled = isEnabled,
                            accentColor = accent,
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                        )
                        Text(
                            text = if (isEnabled) "Active TLS SNI fragmentation" else "Engine standby",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(0.85f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = if (isDarkHero) 0.36f else 0.72f),
                        border = BorderStroke(1.dp, accent.copy(alpha = 0.24f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(47.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            IconsaxTwoToneIcon(
                                imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_speedometer),
                                contentDescription = null,
                                primaryColor = accent,
                                secondaryColor = accent.copy(alpha = 0.5f),
                                iconSize = 16.dp,
                                modifier = Modifier.size(16.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Strategy",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                                Text(
                                    text = if (isEnabled) dpiBypassMode.title else "Disabled",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = accent,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = if (isDarkHero) 0.36f else 0.72f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.28f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(47.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            IconsaxTwoToneIcon(
                                imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_link),
                                contentDescription = null,
                                primaryColor = WifiAccent,
                                secondaryColor = WifiAccent.copy(alpha = 0.5f),
                                iconSize = 16.dp,
                                modifier = Modifier.size(16.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Bypassed Stream",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                                Text(
                                    text = "$dpiBypassedConnectionsCount pkts",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            // 3-Metric Live Telemetry Strip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                DpiMetricPill(
                    label = if (collapsibleTuning) "BYPASSED" else "DPI Bypassed",
                    value = dpiBypassedConnectionsCount.toString(),
                    accent = EmeraldPrimary,
                    modifier = Modifier.weight(1f)
                )
                DpiMetricPill(
                    label = if (collapsibleTuning) "LEARNED HOSTS" else "Learned Hosts",
                    value = dpiAutopilotLearnedCount.toString(),
                    accent = primaryAccent,
                    modifier = Modifier.weight(1f)
                )
                DpiMetricPill(
                    label = if (collapsibleTuning) "QUIC" else "Spoof / QUIC",
                    value = "${antiDnsPoisonBlockedCount + quicStrippedCount}",
                    accent = if (antiDnsPoisonBlockedCount > 0L) BlockedRed else WarningAmber,
                    modifier = Modifier.weight(1f)
                )
            }

            if (isEnabled && !isFirewallActive && !isVpnActive) {
                Spacer(modifier = Modifier.height(10.dp))
                Button(
                    onClick = onRequestEnableFirewall,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("dpi_enable_firewall_button")
                ) {
                    IconsaxTwoToneIcon(
                        imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_toggle_on),
                        contentDescription = null,
                        primaryColor = MaterialTheme.colorScheme.onSurface,
                        secondaryColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                        iconSize = 18.dp,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Activate Firewall & DPI Bypass")
                }
            }

            val isDarkMode = LocalIsDarkTheme.current
            if (collapsibleTuning) {
                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = when {
                        tuningExpanded -> primaryAccent.copy(alpha = if (isDarkMode) 0.16f else 0.10f)
                        isDarkMode -> Color.Black.copy(alpha = 0.22f)
                        else -> MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.85f)
                    },
                    border = BorderStroke(
                        1.dp,
                        when {
                            tuningExpanded -> primaryAccent.copy(alpha = 0.48f)
                            isDarkMode -> Color.White.copy(alpha = 0.12f)
                            else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.72f)
                        }
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { tuningExpanded = !tuningExpanded }
                        .testTag("dpi_tuning_accordion_toggle")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            IconsaxTwoToneIcon(
                                imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_magic_star),
                                contentDescription = null,
                                primaryColor = primaryAccent,
                                secondaryColor = primaryAccent.copy(alpha = 0.5f),
                                iconSize = 18.dp,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Bypass Tuning & Chunk Size",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            shape = CircleShape,
                            color = primaryAccent.copy(alpha = 0.16f),
                            modifier = Modifier.size(26.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                IconsaxTwoToneIcon(
                                    imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_arrow_down_1),
                                    contentDescription = if (tuningExpanded) "Collapse Bypass Tuning" else "Expand Bypass Tuning",
                                    primaryColor = primaryAccent,
                                    secondaryColor = primaryAccent.copy(alpha = 0.5f),
                                    iconSize = 18.dp,
                                    modifier = Modifier
                                        .size(18.dp)
                                        .rotate(chevronRotation)
                                )
                            }
                        }
                    }
                }
            } else {
                Spacer(modifier = Modifier.height(12.dp))
            }

            val showTuningBody = !collapsibleTuning || tuningExpanded
            AnimatedVisibility(
                visible = showTuningBody,
                enter = fadeIn(MotionTokens.cleanTween(180, effectivePriority, reducedMotion)) +
                    expandVertically(MotionTokens.cleanTween(220, effectivePriority, reducedMotion)),
                exit = fadeOut(MotionTokens.cleanTween(140, effectivePriority, reducedMotion)) +
                    shrinkVertically(MotionTokens.cleanTween(180, effectivePriority, reducedMotion))
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (isDarkMode) {
                        Color.Black.copy(alpha = 0.20f)
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.78f)
                    },
                    border = BorderStroke(
                        1.dp,
                        primaryAccent.copy(alpha = if (isDarkMode) 0.28f else 0.24f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = if (collapsibleTuning) 8.dp else 0.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(8.dp)
                    ) {
                    Text(
                        text = "DPI Reshaping Mode",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    val dpiModes = DpiBypassMode.entries
                    GlassChipFlowGroup(
                        items = dpiModes.map { mode ->
                            GlassTabItem(
                                label = mode.title,
                                testTag = "dpi_mode_${mode.name.lowercase()}"
                            )
                        },
                        selectedIndex = dpiModes.indexOf(dpiBypassMode).takeIf { it >= 0 },
                        onSelect = { index ->
                            val mode = dpiModes[index]
                            onSelectDpiMode(mode)
                            if (mode != DpiBypassMode.OFF && !isFirewallActive) {
                                onRequestEnableFirewall()
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )

                    AnimatedVisibility(
                        visible = isEnabled,
                        enter = fadeIn(MotionTokens.cleanTween(200, effectivePriority, reducedMotion)) +
                            expandVertically(MotionTokens.cleanTween(220, effectivePriority, reducedMotion)),
                        exit = fadeOut(MotionTokens.cleanTween(150, effectivePriority, reducedMotion)) +
                            shrinkVertically(MotionTokens.cleanTween(180, effectivePriority, reducedMotion))
                    ) {
                        Column {
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "TLS Fragment Chunk Size",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            GlassChipFlowGroup(
                                items = CHUNK_SIZE_OPTIONS.map { size ->
                                    GlassTabItem(
                                        label = "${size}B",
                                        testTag = "dpi_chunk_$size",
                                        showSelectedCheckmark = false
                                    )
                                },
                                selectedIndex = CHUNK_SIZE_OPTIONS.indexOf(dpiFragmentChunkSize).takeIf { it >= 0 },
                                onSelect = { index -> onSelectChunkSize(CHUNK_SIZE_OPTIONS[index]) },
                                horizontalSpacing = 6.dp,
                                verticalSpacing = 6.dp,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        text = "Resilient DNS Transport",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = dnsTransportMode.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    val dnsModes = DnsTransportMode.entries
                    GlassChipFlowGroup(
                        items = dnsModes.map { mode ->
                            GlassTabItem(
                                label = mode.title,
                                testTag = "dns_transport_${mode.name.lowercase()}"
                            )
                        },
                        selectedIndex = dnsModes.indexOf(dnsTransportMode).takeIf { it >= 0 },
                        onSelect = { index -> onSelectDnsTransportMode(dnsModes[index]) },
                        modifier = Modifier.fillMaxWidth()
                    )
                    }
                }
            }

            if (showBottomGuardsInCard) {
                Spacer(modifier = Modifier.height(10.dp))
                DpiGuardsAndActionsBody(
                    blockQuicForDpiBypass = blockQuicForDpiBypass,
                    antiDnsPoisonEnabled = antiDnsPoisonEnabled,
                    dpiIdleKeepAliveEnabled = dpiIdleKeepAliveEnabled,
                    antiDnsPoisonBlockedCount = antiDnsPoisonBlockedCount,
                    quicStrippedCount = quicStrippedCount,
                    onToggleBlockQuic = onToggleBlockQuic,
                    onToggleAntiDnsPoison = onToggleAntiDnsPoison,
                    onToggleIdleKeepAlive = onToggleIdleKeepAlive,
                    onFlushCache = onFlushCache,
                    onOpenVpnDpiLogs = onOpenVpnDpiLogs
                )
            }
        }
    }
}

@Composable
private fun DpiFragmentationWaveformCanvas(
    isEnabled: Boolean,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        val fillPath = Path()
        val primaryPath = Path()
        val secondaryPath = Path()

        val points = 24
        val stepX = w / (points - 1)
        val amp = if (isEnabled) h * 0.28f else h * 0.08f
        val midY = h * 0.5f

        for (i in 0 until points) {
            val x = i * stepX
            val wave1 = sin(i * 0.55f) * amp
            val wave2 = sin(i * 0.40f + 1.4f) * (amp * 0.75f)

            val y1 = (midY + wave1).coerceIn(4f, h - 4f)
            val y2 = (midY + wave2).coerceIn(4f, h - 4f)

            if (i == 0) {
                primaryPath.moveTo(x, y1)
                secondaryPath.moveTo(x, y2)
                fillPath.moveTo(x, h)
                fillPath.lineTo(x, y1)
            } else {
                primaryPath.lineTo(x, y1)
                secondaryPath.lineTo(x, y2)
                fillPath.lineTo(x, y1)
            }
        }
        fillPath.lineTo(w, h)
        fillPath.close()

        val activeLineColor = if (isEnabled) accentColor else Color.Gray.copy(alpha = 0.5f)
        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                colors = listOf(
                    activeLineColor.copy(alpha = if (isEnabled) 0.26f else 0.08f),
                    Color.Transparent
                )
            )
        )
        drawPath(
            path = secondaryPath,
            color = WifiAccent.copy(alpha = if (isDark) 0.38f else 0.28f),
            style = Stroke(width = 1.5.dp.toPx(), cap = StrokeCap.Round)
        )
        drawPath(
            path = primaryPath,
            color = activeLineColor,
            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
        )
    }
}

@Composable
fun DpiNetworkGuardsCard(
    blockQuicForDpiBypass: Boolean,
    antiDnsPoisonEnabled: Boolean,
    dpiIdleKeepAliveEnabled: Boolean,
    antiDnsPoisonBlockedCount: Long,
    quicStrippedCount: Long,
    onToggleBlockQuic: (Boolean) -> Unit,
    onToggleAntiDnsPoison: (Boolean) -> Unit,
    onToggleIdleKeepAlive: (Boolean) -> Unit,
    onFlushCache: () -> Unit,
    onOpenVpnDpiLogs: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val activeGuardsCount = listOf(blockQuicForDpiBypass, antiDnsPoisonEnabled, dpiIdleKeepAliveEnabled).count { it }
    val headerAccent = if (activeGuardsCount > 0) EmeraldPrimary else BlockedRed

    FrostedSurface(
        shape = RoundedCornerShape(22.dp),
        borderAccent = headerAccent.copy(alpha = 0.36f),
        modifier = modifier
            .fillMaxWidth()
            .testTag("dpi_network_guards_card")
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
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
                        color = headerAccent.copy(alpha = if (isDark) 0.18f else 0.12f),
                        border = BorderStroke(1.dp, headerAccent.copy(alpha = 0.38f)),
                        modifier = Modifier.size(38.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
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
                    Column {
                        Text(
                            text = "Protocol Hardening & Guards",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "QUIC downgrade, anti-poison & socket keep-alive",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = headerAccent.copy(alpha = if (isDark) 0.18f else 0.10f),
                    border = BorderStroke(1.dp, headerAccent.copy(alpha = 0.36f))
                ) {
                    Text(
                        text = "$activeGuardsCount/3 ON",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = headerAccent,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            DpiGuardsAndActionsBody(
                blockQuicForDpiBypass = blockQuicForDpiBypass,
                antiDnsPoisonEnabled = antiDnsPoisonEnabled,
                dpiIdleKeepAliveEnabled = dpiIdleKeepAliveEnabled,
                antiDnsPoisonBlockedCount = antiDnsPoisonBlockedCount,
                quicStrippedCount = quicStrippedCount,
                onToggleBlockQuic = onToggleBlockQuic,
                onToggleAntiDnsPoison = onToggleAntiDnsPoison,
                onToggleIdleKeepAlive = onToggleIdleKeepAlive,
                onFlushCache = onFlushCache,
                onOpenVpnDpiLogs = onOpenVpnDpiLogs
            )
        }
    }
}

@Composable
private fun DpiGuardsAndActionsBody(
    blockQuicForDpiBypass: Boolean,
    antiDnsPoisonEnabled: Boolean,
    dpiIdleKeepAliveEnabled: Boolean,
    antiDnsPoisonBlockedCount: Long,
    quicStrippedCount: Long,
    onToggleBlockQuic: (Boolean) -> Unit,
    onToggleAntiDnsPoison: (Boolean) -> Unit,
    onToggleIdleKeepAlive: (Boolean) -> Unit,
    onFlushCache: () -> Unit,
    onOpenVpnDpiLogs: (() -> Unit)?
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        DpiToggleRow(
            title = "Block QUIC (HTTP/3)",
            subtitle = if (quicStrippedCount > 0L) {
                "Forces browsers to fallback to TCP ($quicStrippedCount downgraded)"
            } else {
                "Forces browsers to fallback to TCP"
            },
            checked = blockQuicForDpiBypass,
            onCheckedChange = onToggleBlockQuic,
            switchTestTag = "block_quic_switch"
        )
        DpiToggleRow(
            title = "Anti-DNS Poisoning",
            subtitle = if (antiDnsPoisonBlockedCount > 0L) {
                "Rejects forged loopback DNS IPs ($antiDnsPoisonBlockedCount caught)"
            } else {
                "Rejects forged loopback DNS IPs"
            },
            checked = antiDnsPoisonEnabled,
            onCheckedChange = onToggleAntiDnsPoison,
            switchTestTag = "anti_dns_poison_switch"
        )
        DpiToggleRow(
            title = "Messaging Idle Keep-Alive",
            subtitle = "Keeps chat & social sockets alive (SO_KEEPALIVE) during idle pauses",
            checked = dpiIdleKeepAliveEnabled,
            onCheckedChange = onToggleIdleKeepAlive,
            switchTestTag = "dpi_idle_keep_alive_switch"
        )
    }

    Spacer(modifier = Modifier.height(12.dp))
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f))
    Spacer(modifier = Modifier.height(12.dp))

    FilledTonalButton(
        onClick = onFlushCache,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .testTag("flush_dpi_cache_button")
    ) {
        IconsaxTwoToneIcon(
            imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_broom),
            contentDescription = null,
            primaryColor = MaterialTheme.colorScheme.onSurface,
            secondaryColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
            iconSize = 18.dp,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text("Flush DNS & Reset")
    }
}

@Composable
private fun DpiMetricPill(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = accent.copy(alpha = 0.11f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.30f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 9.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = accent,
                maxLines = 1
            )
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
private fun DpiToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    switchTestTag: String
) {
    val isDark = LocalIsDarkTheme.current
    val stateAccent = if (checked) EmeraldPrimary else BlockedRed
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = if (isDark) 0.34f else 0.72f),
        border = BorderStroke(1.dp, stateAccent.copy(alpha = if (checked) 0.42f else 0.28f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(9.dp),
                color = stateAccent.copy(alpha = if (isDark) 0.18f else 0.12f),
                modifier = Modifier.size(30.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    IconsaxTwoToneIcon(
                        imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_shield),
                        contentDescription = null,
                        primaryColor = stateAccent,
                        secondaryColor = stateAccent.copy(alpha = 0.5f),
                        iconSize = 16.dp,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            NetGateSwitch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                compact = true,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                    checkedTrackColor = EmeraldPrimary
                ),
                modifier = Modifier.testTag(switchTestTag)
            )
        }
    }
}
