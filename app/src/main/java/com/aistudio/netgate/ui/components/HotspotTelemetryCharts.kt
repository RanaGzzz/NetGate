package com.aistudio.netgate.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.vectorResource
import io.eyram.iconsax.R as IconsaxR
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aistudio.netgate.data.model.FirewallPreferencesState
import com.aistudio.netgate.data.model.HotspotClientInfo
import com.aistudio.netgate.data.model.HotspotProxyRuntimeState
import com.aistudio.netgate.data.model.formatDataBytes
import com.aistudio.netgate.data.model.isAuroraBubble
import com.aistudio.netgate.ui.theme.AuroraBubbleOrb
import com.aistudio.netgate.ui.theme.AuroraRimVariant
import com.aistudio.netgate.ui.theme.BlockedRed
import com.aistudio.netgate.ui.theme.DataAccent
import com.aistudio.netgate.ui.theme.EmeraldBright
import com.aistudio.netgate.ui.theme.EmeraldPrimary
import com.aistudio.netgate.ui.theme.LocalAnimationPolicy
import com.aistudio.netgate.ui.theme.LocalIsDarkTheme
import com.aistudio.netgate.ui.theme.LocalRawThemeStyle
import com.aistudio.netgate.ui.theme.rememberLifecycleMotionProgress
import com.aistudio.netgate.ui.theme.NetGateSwitch
import com.aistudio.netgate.ui.theme.WarningAmber
import com.aistudio.netgate.ui.theme.WifiAccent
import com.aistudio.netgate.ui.theme.auroraConicRim
import kotlin.math.max

private data class RelayWaveformSample(
    val rxDelta: Long,
    val txDelta: Long
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun HotspotProxyBentoHeroCard(
    preferences: FirewallPreferencesState,
    hotspotState: HotspotProxyRuntimeState,
    onToggleHotspotProxy: (Boolean) -> Unit,
    onSelectHotspotPort: (Int) -> Unit,
    onOpenCustomPortDialog: () -> Unit,
    onToggleApplyNetGateFilters: (Boolean) -> Unit,
    onCopyEndpoint: (String) -> Unit,
    onOpenHotspotSettings: () -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    val active = hotspotState.isProxyRunning
    val accent = when {
        active && hotspotState.isExternalVpnActive -> WifiAccent
        active -> EmeraldPrimary
        else -> BlockedRed
    }
    var showGuide by rememberSaveable { mutableStateOf(false) }

    val samples = remember { mutableStateListOf<RelayWaveformSample>() }
    var prevRx by remember { mutableLongStateOf(-1L) }
    var prevTx by remember { mutableLongStateOf(-1L) }

    LaunchedEffect(hotspotState.totalRelayedRecvBytes, hotspotState.totalRelayedSentBytes, active) {
        val curRx = hotspotState.totalRelayedRecvBytes
        val curTx = hotspotState.totalRelayedSentBytes
        if (prevRx < 0L || prevTx < 0L) {
            prevRx = curRx
            prevTx = curTx
            if (curRx > 0L || curTx > 0L) {
                samples.add(RelayWaveformSample(rxDelta = curRx, txDelta = curTx))
            }
        } else {
            val rxD = (curRx - prevRx).coerceAtLeast(0L)
            val txD = (curTx - prevTx).coerceAtLeast(0L)
            prevRx = curRx
            prevTx = curTx
            if (samples.isEmpty() || rxD > 0L || txD > 0L || active) {
                samples.add(
                    RelayWaveformSample(
                        rxDelta = if (rxD == 0L && txD == 0L && curRx > 0L && samples.isEmpty()) curRx else rxD,
                        txDelta = if (rxD == 0L && txD == 0L && curTx > 0L && samples.isEmpty()) curTx else txD
                    )
                )
                while (samples.size > 16) {
                    samples.removeAt(0)
                }
            }
        }
    }

    val endpointText = "${hotspotState.suggestedProxyHost}:${hotspotState.activePort}"
    val ifaceColor = if (hotspotState.isHotspotInterfaceActive) WifiAccent else MaterialTheme.colorScheme.onSurfaceVariant
    val ifaceLabel = if (hotspotState.isHotspotInterfaceActive) {
        hotspotState.detectedHotspotInterface ?: "SoftAP"
    } else {
        "Standby"
    }

    val isAurora = LocalRawThemeStyle.current.isAuroraBubble
    val animationPolicy = LocalAnimationPolicy.current
    val hotspotIconActive = active
    val hotspotIconOff = !active
    val hotspotOffNeutralColor = MaterialTheme.colorScheme.onSurfaceVariant
    val hotspotIconProgressOn = rememberLifecycleMotionProgress(
        active = hotspotIconActive && animationPolicy.infiniteAnimationsEnabled,
        durationMillis = 2000,
        label = "hotspot_icon_pulse_on"
    )
    val hotspotIconProgressOff = rememberLifecycleMotionProgress(
        active = hotspotIconOff && animationPolicy.infiniteAnimationsEnabled,
        durationMillis = 3600,
        label = "hotspot_icon_pulse_off"
    )
    val hotspotIconProgress = if (hotspotIconActive) hotspotIconProgressOn.value else if (hotspotIconOff) hotspotIconProgressOff.value else 0f
    val hotspotIconScale = if (hotspotIconActive) {
        1f + 0.02f * kotlin.math.sin(hotspotIconProgress * 2f * Math.PI).toFloat()
    } else if (hotspotIconOff) {
        1f + 0.01f * kotlin.math.sin(hotspotIconProgress * 2f * Math.PI).toFloat()
    } else {
        1f
    }
    val hotspotIconGlowBase by animateFloatAsState(
        targetValue = if (hotspotIconActive) 0.30f else 0.18f,
        animationSpec = tween(durationMillis = 400),
        label = "hotspot_icon_glow"
    )
    val hotspotIconGlowAlpha = hotspotIconGlowBase * if (hotspotIconActive || hotspotIconOff) {
        val mid = if (hotspotIconOff) 0.62f else 0.75f
        val amp = if (hotspotIconOff) 0.16f else 0.25f
        mid + amp * kotlin.math.sin(hotspotIconProgress * 2f * Math.PI).toFloat()
    } else {
        1f
    }
    val heroShape = RoundedCornerShape(22.dp)

    FrostedSurface(
        shape = heroShape,
        borderAccent = accent.copy(alpha = if (active) 0.55f else 0.35f),
        glowAccent = if (active) accent else null,
        modifier = Modifier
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
            .testTag("hotspot_proxy_card")
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            // Header Row: Icon Badge + Single-Line Heading
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isAurora) {
                    AuroraBubbleOrb(
                        diameter = 48.dp,
                        isActive = active,
                        accentGlow = accent
                    ) {
                        AuroraAnimatedIcon(
                            imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_wifi_square),
                            contentDescription = null,
                            tint = accent,
                            animate = true,
                            pulseHalo = active,
                            size = 22.dp,
                            scaleAmplitude = if (active) 0.09f else 0.04f
                        )
                    }
                } else {
                    Surface(
                        shape = CircleShape,
                        color = accent.copy(alpha = if (isDark) 0.18f else 0.12f),
                        border = BorderStroke(1.dp, accent.copy(alpha = 0.40f)),
                        modifier = Modifier.size(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            IconsaxTwoToneIcon(
                                imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_wifi_square),
                                contentDescription = null,
                iconSize = 22.dp,
                                primaryColor = accent, secondaryColor = accent.copy(alpha = 0.5f),
                                modifier = Modifier
                                    .size(22.dp)
                                    .graphicsLayer {
                                        scaleX = hotspotIconScale
                                        scaleY = hotspotIconScale
                                    }
                                    .drawWithContent {
                                        val hotspotGlowColor = if (hotspotIconOff) hotspotOffNeutralColor else accent
                                        if (hotspotIconGlowAlpha > 0f) {
                                            drawCircle(
                                                color = hotspotGlowColor.copy(alpha = hotspotIconGlowAlpha.coerceIn(0f, 1f)),
                                                radius = size.minDimension / 2f * 1.20f
                                            )
                                        }
                                        // Broadcast waves: expanding concentric rings, sequentially phased.
                                        val hotspotWaveBase = if (hotspotIconOff) 0.20f else 0.34f
                                        for (i in 0..2) {
                                            val phase = ((hotspotIconProgress + i * 0.33f) % 1f)
                                            val radius = size.minDimension / 2f * (0.35f + 0.85f * phase)
                                            val alpha = (1f - phase).coerceIn(0f, 1f) * hotspotWaveBase
                                            if (alpha > 0f) {
                                                val waveColor = if (hotspotIconOff) hotspotOffNeutralColor else accent
                                                drawCircle(
                                                    color = waveColor.copy(alpha = alpha),
                                                    radius = radius,
                                                    style = Stroke(width = 1.5.dp.toPx(), cap = StrokeCap.Round)
                                                )
                                            }
                                        }
                                        drawContent()
                                    }
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "Hotspot Proxy Sharing",
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontSize = 19.sp,
                        lineHeight = 24.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Controls Row: Stopped/Active pill on left, Interface Standby in middle, Proxy toggle on right
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = accent.copy(alpha = if (isDark) 0.16f else 0.10f),
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
                    modifier = Modifier.weight(1f, fill = false)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(accent)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = if (active) "Active • ${hotspotState.shareModeLabel}" else hotspotState.shareModeLabel,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (active && isDark) EmeraldBright else accent,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.width(6.dp))

                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = if (isDark) 0.35f else 0.70f),
                    border = BorderStroke(1.dp, ifaceColor.copy(alpha = 0.35f))
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(start = 8.dp, end = 4.dp, top = 3.dp, bottom = 3.dp)
                    ) {
                        Text(
                            text = "Interface",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            softWrap = false
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = ifaceColor.copy(alpha = if (isDark) 0.20f else 0.12f)
                        ) {
                            Text(
                                text = ifaceLabel,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = ifaceColor,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.width(6.dp))

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "Proxy",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    NetGateSwitch(
                        checked = preferences.hotspotProxyEnabled,
                        onCheckedChange = onToggleHotspotProxy,
                        compact = true,
                        modifier = Modifier.testTag("hotspot_proxy_switch")
                    )
                }
            }

            hotspotState.errorMessage?.let { err ->
                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = err,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(6.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Option 2 Bento Grid: Left Waveform Card + Right Stacked Endpoint & Port Tiles
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Max),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = if (isDark) 0.35f else 0.70f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f)),
                    modifier = Modifier
                        .weight(1.04f)
                        .fillMaxHeight()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(8.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Rx/Tx Relay Traffic",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                IconsaxTwoToneIcon(
                                    imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_sort),
                                    contentDescription = null,
                iconSize = 16.dp,
                                    primaryColor = MaterialTheme.colorScheme.onSurfaceVariant, secondaryColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "${formatDataBytes(hotspotState.totalRelayedBytes)} shared",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Spacer(modifier = Modifier.height(6.dp))
                        HotspotRelayWaveformCanvas(
                            samples = samples.toList(),
                            rxTotal = hotspotState.totalRelayedRecvBytes,
                            txTotal = hotspotState.totalRelayedSentBytes,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(68.dp)
                                .testTag("hotspot_relay_waveform")
                        )
                        Spacer(modifier = Modifier.height(4.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "↓ ${formatDataBytes(hotspotState.totalRelayedRecvBytes)}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = EmeraldPrimary
                            )
                            Text(
                                text = "↑ ${formatDataBytes(hotspotState.totalRelayedSentBytes)}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = DataAccent
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1.06f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    // Right Top Tile: Proxy Endpoint
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = if (isDark) 0.35f else 0.70f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .clip(RoundedCornerShape(16.dp))
                            .clickable(onClickLabel = "Copy proxy endpoint") { onCopyEndpoint(endpointText) }
                            .testTag("hotspot_endpoint_pill")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Proxy Endpoint:",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                                IconsaxTwoToneIcon(
                                    imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_copy),
                                    contentDescription = "Copy proxy endpoint",
                iconSize = 16.dp,
                                    primaryColor = MaterialTheme.colorScheme.onSurfaceVariant, secondaryColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            Text(
                                text = endpointText,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (hotspotState.clients.isNotEmpty()) {
                                    "${hotspotState.clients.size} device(s) • Tap to copy"
                                } else {
                                    "Tap to copy host:port"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (hotspotState.isHotspotInterfaceActive) EmeraldPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    // Right Bottom Tile: Port Selector inside Bento card
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = if (isDark) 0.35f else 0.70f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 10.dp, vertical = 9.dp),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Port:",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "Active :${hotspotState.activePort}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = WifiAccent,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }

                            val presetPorts = listOf(8890, 8080, 3128)
                            val isCustomPort = preferences.hotspotProxyPort !in presetPorts
                            Spacer(modifier = Modifier.height(6.dp))
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    listOf(8890, 8080).forEach { port ->
                                        val selected = preferences.hotspotProxyPort == port
                                        BentoCompactPill(
                                            label = ":$port",
                                            selected = selected,
                                            accent = accent,
                                            onClick = { onSelectHotspotPort(port) },
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("hotspot_port_$port")
                                        )
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    val selected3128 = preferences.hotspotProxyPort == 3128
                                    BentoCompactPill(
                                        label = ":3128",
                                        selected = selected3128,
                                        accent = accent,
                                        onClick = { onSelectHotspotPort(3128) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("hotspot_port_3128")
                                    )
                                    BentoCompactPill(
                                        label = if (isCustomPort) ":${preferences.hotspotProxyPort}" else "Custom",
                                        selected = isCustomPort,
                                        accent = accent,
                                        onClick = onOpenCustomPortDialog,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("hotspot_port_custom")
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = if (hotspotState.isHotspotInterfaceActive) {
                    "Hotspot interface detected (${hotspotState.detectedHotspotInterface})"
                } else {
                    "Turn on Android Hotspot, then set proxy on connected device"
                },
                style = MaterialTheme.typography.labelSmall,
                color = if (hotspotState.isHotspotInterfaceActive) EmeraldPrimary else MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(10.dp))

            // Bottom Action Controls: Ad & Site Filters full width + Settings & Setup Guide row (uncropped)
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                val filterOn = preferences.hotspotApplyNetGateFilters
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (filterOn) EmeraldPrimary.copy(alpha = if (isDark) 0.16f else 0.10f)
                    else MaterialTheme.colorScheme.surfaceContainer.copy(alpha = if (isDark) 0.35f else 0.70f),
                    border = BorderStroke(
                        1.dp,
                        if (filterOn) EmeraldPrimary.copy(alpha = 0.45f)
                        else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable(role = Role.Switch) {
                            onToggleApplyNetGateFilters(!filterOn)
                        }
                        .testTag("hotspot_filter_toggle")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        IconsaxTwoToneIcon(
                            imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_filter),
                            contentDescription = null,
                iconSize = 16.dp,
                            primaryColor = if (filterOn) EmeraldPrimary else MaterialTheme.colorScheme.onSurfaceVariant, secondaryColor = if (filterOn) EmeraldPrimary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = buildAnnotatedString {
                                append("Ad & Site Filters ")
                                withStyle(
                                    SpanStyle(
                                        fontWeight = FontWeight.Bold,
                                        color = if (filterOn) EmeraldPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                ) {
                                    append(if (filterOn) "ON" else "OFF")
                                }
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = if (isDark) 0.35f else 0.70f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f)),
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable(role = Role.Button, onClick = onOpenHotspotSettings)
                            .testTag("open_hotspot_settings_button")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            IconsaxTwoToneIcon(
                                imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_setting),
                                contentDescription = null,
                iconSize = 15.dp,
                                primaryColor = MaterialTheme.colorScheme.onSurfaceVariant, secondaryColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Hotspot Settings",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (showGuide) WifiAccent.copy(alpha = if (isDark) 0.16f else 0.10f)
                        else MaterialTheme.colorScheme.surfaceContainer.copy(alpha = if (isDark) 0.35f else 0.70f),
                        border = BorderStroke(
                            1.dp,
                            if (showGuide) WifiAccent.copy(alpha = 0.45f)
                            else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f)
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable(role = Role.Button) { showGuide = !showGuide }
                            .testTag("hotspot_guide_toggle")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            IconsaxTwoToneIcon(
                                imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_info_circle),
                                contentDescription = null,
                iconSize = 15.dp,
                                primaryColor = if (showGuide) WifiAccent else MaterialTheme.colorScheme.onSurfaceVariant, secondaryColor = if (showGuide) WifiAccent else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (showGuide) "Hide Guide" else "Setup Guide",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Share NetGate Ad & Site Filters: block ads, blocked sites & enforce SafeSearch for Hotspot clients",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            AnimatedVisibility(visible = showGuide) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.72f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(8.dp),
                        verticalArrangement = Arrangement.spacedBy(0.dp)
                    ) {
                        Text(
                            text = "How VPN & Hotspot Sharing Works (No Root)",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "1. Turn on Android Portable Hotspot and enable NetGate Hotspot Proxy.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "2. On the connected device (laptop/phone/TV), set Wi-Fi Proxy to Manual with Host ${hotspotState.suggestedProxyHost} and Port ${hotspotState.activePort}.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "3. Want to share a 3rd-party VPN app instead? Pause NetGate Firewall (Android allows 1 VPN at a time), connect your VPN app, and keep Hotspot Proxy ON — sockets relay directly through the active VPN.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BentoCompactPill(
    label: String,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .height(34.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(
                if (selected) accent.copy(alpha = if (isDark) 0.24f else 0.16f)
                else MaterialTheme.colorScheme.surfaceContainer.copy(alpha = if (isDark) 0.40f else 0.60f)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp),
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun HotspotRelayWaveformCanvas(
    samples: List<RelayWaveformSample>,
    rxTotal: Long,
    txTotal: Long,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val gridColor = if (isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.07f)

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        val padTop = 4.dp.toPx()
        val padBottom = 4.dp.toPx()
        val usableH = (h - padTop - padBottom).coerceAtLeast(10f)

        drawLine(
            color = gridColor,
            start = Offset(0f, padTop + usableH * 0.5f),
            end = Offset(w, padTop + usableH * 0.5f),
            strokeWidth = 1.dp.toPx()
        )

        val effective = when {
            samples.isNotEmpty() && samples.size >= 2 -> samples
            samples.size == 1 -> listOf(samples[0], samples[0])
            rxTotal > 0L || txTotal > 0L -> listOf(
                RelayWaveformSample(rxTotal / 2L, txTotal / 2L),
                RelayWaveformSample(rxTotal, txTotal)
            )
            else -> listOf(
                RelayWaveformSample(0L, 0L),
                RelayWaveformSample(0L, 0L)
            )
        }

        val maxVal = effective
            .maxOfOrNull { max(it.rxDelta, it.txDelta) }
            ?.coerceAtLeast(1024L)
            ?: 1024L

        fun drawSeries(values: List<Long>, color: Color, strokeWidthDp: Float) {
            val stepX = w / (values.size - 1).coerceAtLeast(1).toFloat()
            val points = values.mapIndexed { idx, v ->
                val ratio = (v.toFloat() / maxVal.toFloat()).coerceIn(0.08f, 0.94f)
                Offset(idx * stepX, padTop + usableH * (1f - ratio))
            }
            val linePath = Path().apply {
                moveTo(points[0].x, points[0].y)
                for (i in 1 until points.size) {
                    val prev = points[i - 1]
                    val cur = points[i]
                    val midX = (prev.x + cur.x) * 0.5f
                    cubicTo(midX, prev.y, midX, cur.y, cur.x, cur.y)
                }
            }
            val fillPath = Path().apply {
                addPath(linePath)
                lineTo(points.last().x, h)
                lineTo(points.first().x, h)
                close()
            }
            drawPath(
                path = fillPath,
                brush = Brush.verticalGradient(
                    colors = listOf(color.copy(alpha = 0.30f), Color.Transparent)
                )
            )
            drawPath(
                path = linePath,
                color = color,
                style = Stroke(width = strokeWidthDp.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
            drawCircle(
                color = color,
                radius = 2.8.dp.toPx(),
                center = points.last()
            )
        }

        drawSeries(effective.map { it.txDelta }, DataAccent, 1.9f)
        drawSeries(effective.map { it.rxDelta }, EmeraldBright, 2.5f)
    }
}

/**
 * Option 2 Bento: Client Data Comparison Bar Chart Card
 * Clean, pure horizontal comparison bars matching mockup without legacy KPI tiles.
 */
@Composable
internal fun HotspotClientComparisonCard(
    hotspotState: HotspotProxyRuntimeState,
    onOpenUsageAccess: () -> Unit,
    onClearAllStats: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val clients = hotspotState.clients
    val rankedClients = remember(clients) {
        clients.sortedWith(
            compareByDescending<HotspotClientInfo> { it.totalBytes }
                .thenByDescending { it.isHotspotConnected }
        ).take(6)
    }
    var selectedIp by remember(rankedClients) {
        mutableStateOf(rankedClients.firstOrNull()?.clientIp)
    }
    val selectedClient = rankedClients.firstOrNull { it.clientIp == selectedIp } ?: rankedClients.firstOrNull()

    val maxScaleBytes = remember(rankedClients) {
        val maxTotal = rankedClients.maxOfOrNull { it.totalBytes } ?: 0L
        val maxCap = rankedClients.mapNotNull { it.dataCapBytes.takeIf { cap -> cap > 0L } }.maxOrNull() ?: 0L
        max(maxTotal, maxCap).coerceAtLeast(1024L)
    }

    FrostedSurface(
        shape = RoundedCornerShape(22.dp),
        borderAccent = WifiAccent.copy(alpha = 0.40f),
        modifier = modifier
            .fillMaxWidth()
            .testTag("hotspot_client_usage_chart_card")
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            // Header matching Option 2 Mockup: "Client Data Comparison Bar Chart"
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
                        color = WifiAccent.copy(alpha = if (isDark) 0.18f else 0.12f),
                        border = BorderStroke(1.dp, WifiAccent.copy(alpha = 0.38f)),
                        modifier = Modifier.size(38.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            val hasClients = rankedClients.isNotEmpty()
                            val animationPolicy = LocalAnimationPolicy.current
                            val progress = rememberLifecycleMotionProgress(
                                active = animationPolicy.infiniteAnimationsEnabled,
                                durationMillis = if (hasClients) 1700 else 3400,
                                label = "hotspot_client_compare_icon"
                            ).value
                            val neutralColor = MaterialTheme.colorScheme.onSurfaceVariant
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val count = rankedClients.size.coerceIn(1, 6)
                                val radius = size.minDimension / 2f * 0.62f
                                val center = Offset(size.width / 2f, size.height / 2f)
                                for (i in 0 until count) {
                                    val angle = (i.toFloat() / count) * 2f * kotlin.math.PI.toFloat()
                                    val nx = center.x + radius * kotlin.math.cos(angle)
                                    val ny = center.y + radius * kotlin.math.sin(angle)
                                    val active = hasClients && (progress * count).toInt().coerceIn(0, count - 1) == i
                                    val alpha = if (active) 0.85f else (if (hasClients) 0.4f else 0.2f)
                                    val color = if (hasClients) WifiAccent else neutralColor
                                    drawCircle(
                                        color = color.copy(alpha = alpha),
                                        radius = 2.4.dp.toPx(),
                                        center = Offset(nx, ny)
                                    )
                                }
                            }
                            IconsaxTwoToneIcon(
                                imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_chart),
                                contentDescription = null,
                iconSize = 20.dp,
                                primaryColor = WifiAccent, secondaryColor = WifiAccent.copy(alpha = 0.5f),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Client Data Comparison Bar Chart",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = if (hotspotState.osTetheringBytes >= 0L) {
                                "${clients.size} tracked/connected device(s) • OS Tethering: ${formatDataBytes(hotspotState.osTetheringBytes)}"
                            } else {
                                "${clients.size} tracked/connected device(s) • Real-time relay ranking"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (hotspotState.osTetheringBytes < 0L) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = WifiAccent.copy(alpha = if (isDark) 0.16f else 0.10f),
                            border = BorderStroke(1.dp, WifiAccent.copy(alpha = 0.35f)),
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .clickable(onClick = onOpenUsageAccess)
                        ) {
                            Text(
                                text = "OS Stats Perm",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = WifiAccent,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                    if (clients.isNotEmpty()) {
                        IconButton(
                            onClick = onClearAllStats,
                            modifier = Modifier.testTag("clear_hotspot_stats_button")
                        ) {
                            IconsaxTwoToneIcon(
                                imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_trash),
                                contentDescription = "Reset Hotspot session stats",
                iconSize = 24.dp,
                                primaryColor = MaterialTheme.colorScheme.onSurfaceVariant, secondaryColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            if (rankedClients.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = if (isDark) 0.35f else 0.70f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        IconsaxTwoToneIcon(
                            imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_setting_2),
                            contentDescription = null,
                iconSize = 28.dp,
                            primaryColor = WifiAccent, secondaryColor = WifiAccent.copy(alpha = 0.5f),
                            modifier = Modifier.size(28.dp)
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "No connected or proxy-routed devices yet",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Devices connected to your Hotspot or using proxy ${hotspotState.suggestedProxyHost}:${hotspotState.activePort} appear here with live comparison bars, pause toggles, and data caps.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            } else {
                val activeCap = rankedClients.firstOrNull { it.dataCapBytes > 0L }?.dataCapBytes
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    rankedClients.forEachIndexed { idx, client ->
                        val targetFraction = if (client.totalBytes > 0L) {
                            (client.totalBytes.toFloat() / maxScaleBytes.toFloat()).coerceIn(0.08f, 1f)
                        } else {
                            0.08f
                        }
                        val animFraction by animateFloatAsState(
                            targetValue = targetFraction,
                            animationSpec = spring(stiffness = Spring.StiffnessLow, dampingRatio = 0.8f),
                            label = "hotspotBar_${client.clientIp}"
                        )
                        val capRatio = client.dataCapBytes.takeIf { it > 0L }?.let {
                            (it.toFloat() / maxScaleBytes.toFloat()).coerceIn(0.06f, 0.96f)
                        }
                        val isSelected = selectedClient?.clientIp == client.clientIp
                        val barGradient = when {
                            client.isManuallyBlocked -> listOf(BlockedRed, BlockedRed.copy(alpha = 0.75f))
                            client.isCapExceeded -> listOf(WarningAmber, BlockedRed)
                            idx == 0 -> listOf(Color(0xFF00E5FF), EmeraldBright)
                            idx == 1 -> listOf(WifiAccent, Color(0xFF0284C7))
                            idx == 2 -> listOf(DataAccent, Color(0xFF7C3AED))
                            else -> listOf(WarningAmber, Color(0xFFEA580C))
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (isSelected) WifiAccent.copy(alpha = if (isDark) 0.14f else 0.08f)
                                    else Color.Transparent
                                )
                                .clickable { selectedIp = client.clientIp }
                                .padding(horizontal = 6.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                horizontalAlignment = Alignment.End,
                                modifier = Modifier.width(96.dp)
                            ) {
                                Text(
                                    text = client.displayName,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (client.totalBytes > 0L) "(${formatDataBytes(client.totalBytes)})" else "(Connected)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Canvas(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(26.dp)
                            ) {
                                val trackRadius = CornerRadius(13.dp.toPx(), 13.dp.toPx())
                                drawRoundRect(
                                    color = (if (isDark) Color.White else Color.Black).copy(alpha = 0.07f),
                                    size = size,
                                    cornerRadius = trackRadius
                                )
                                val barW = (size.width * animFraction).coerceAtLeast(14.dp.toPx())
                                drawRoundRect(
                                    brush = Brush.horizontalGradient(barGradient),
                                    size = Size(barW, size.height),
                                    cornerRadius = trackRadius
                                )
                                if (capRatio != null) {
                                    val capX = size.width * capRatio
                                    drawLine(
                                        color = (if (isDark) Color.White else Color.Black).copy(alpha = 0.72f),
                                        start = Offset(capX, -3.dp.toPx()),
                                        end = Offset(capX, size.height + 3.dp.toPx()),
                                        strokeWidth = 1.4.dp.toPx(),
                                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 5f), 0f)
                                    )
                                }
                            }
                        }
                    }

                    if (activeCap != null) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(end = 6.dp),
                            horizontalArrangement = Arrangement.End
                        ) {
                            Text(
                                text = "┆ Cap ${formatDataBytes(activeCap)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Bottom pill matching mockup: "Interactive selected devices ⇅ summary (840 MB) >"
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = if (isDark) 0.35f else 0.70f),
                    border = BorderStroke(1.dp, WifiAccent.copy(alpha = 0.25f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Interactive selected devices ⇅ summary (${formatDataBytes(selectedClient?.totalBytes ?: 0L)})",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            IconsaxTwoToneIcon(
                                imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_arrow_right),
                                contentDescription = null,
                iconSize = 18.dp,
                                primaryColor = MaterialTheme.colorScheme.onSurfaceVariant, secondaryColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        selectedClient?.let { focus ->
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = buildAnnotatedString {
                                    withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)) {
                                        append("${focus.displayName} ")
                                    }
                                    append("(${focus.clientIp}) • ${focus.profile.label} • ${focus.speedLimitLabel}")
                                    if (focus.lastHost.isNotBlank()) {
                                        append(" • Last: ${focus.lastHost}")
                                    } else if (focus.isHotspotConnected && !focus.hasProxyTraffic) {
                                        append(" • Connected on Hotspot")
                                    }
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun HotspotClientBentoCard(
    client: HotspotClientInfo,
    onToggleBlocked: (Boolean) -> Unit,
    onEdit: () -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    val statusColor = when {
        client.isManuallyBlocked -> BlockedRed
        client.isPendingApproval || client.isCapExceeded -> WarningAmber
        else -> EmeraldPrimary
    }
    val cardAccent = if (client.isEffectivelyBlocked) statusColor else WifiAccent
    val statusLabel = when {
        client.isPendingApproval -> "Pending Approval"
        client.isManuallyBlocked -> "Blocked"
        client.isCapExceeded -> "Cap Reached"
        client.hasProxyTraffic -> "Active • ${client.profile.label}"
        client.isHotspotConnected -> "Connected • Hotspot"
        else -> "Saved • ${client.profile.label}"
    }

    FrostedSurface(
        shape = RoundedCornerShape(22.dp),
        borderAccent = cardAccent.copy(alpha = 0.40f),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("hotspot_client_row_${client.clientIp}")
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
                    Surface(
                        shape = CircleShape,
                        color = cardAccent.copy(alpha = if (isDark) 0.18f else 0.12f),
                        border = BorderStroke(1.dp, cardAccent.copy(alpha = 0.38f)),
                        modifier = Modifier.size(36.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            val isActive = client.isHotspotConnected || client.hasProxyTraffic
                            val animationPolicy = LocalAnimationPolicy.current
                            val progress = rememberLifecycleMotionProgress(
                                active = animationPolicy.infiniteAnimationsEnabled,
                                durationMillis = if (isActive) 1500 else 3400,
                                label = "hotspot_client_bento_icon"
                            ).value
                            val neutralColor = MaterialTheme.colorScheme.onSurfaceVariant
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val center = Offset(size.width / 2f, size.height / 2f)
                                val radius = size.minDimension / 2f * 0.62f
                                // connection pulse between hotspot (center) and client (edge)
                                val travel = progress
                                val px = center.x + radius * kotlin.math.cos((travel * 2f * kotlin.math.PI).toFloat())
                                val py = center.y + radius * kotlin.math.sin((travel * 2f * kotlin.math.PI).toFloat())
                                val dotAlpha = if (isActive) 0.8f else 0.3f
                                val color = if (isActive) cardAccent else neutralColor
                                drawCircle(
                                    color = color.copy(alpha = dotAlpha),
                                    radius = 2.4.dp.toPx(),
                                    center = Offset(px, py)
                                )
                                // client node at edge
                                drawCircle(
                                    color = color.copy(alpha = 0.4f),
                                    radius = 3.0.dp.toPx(),
                                    center = Offset(center.x + radius, center.y)
                                )
                            }
                            IconsaxTwoToneIcon(
                                imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_devices),
                                contentDescription = null,
                iconSize = 18.dp,
                                primaryColor = cardAccent, secondaryColor = cardAccent.copy(alpha = 0.5f),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = client.displayName,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = "(${client.clientIp})",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (client.lastHost.isNotBlank() || client.macAddress.isNotBlank() || (client.isHotspotConnected && !client.hasProxyTraffic)) {
                            Text(
                                text = buildString {
                                    if (client.lastHost.isNotBlank()) append("Last: ${client.lastHost}")
                                    else if (client.isHotspotConnected && !client.hasProxyTraffic) append("Connected on Hotspot • Set proxy to route & filter")
                                    if (client.macAddress.isNotBlank()) {
                                        if (isNotEmpty()) append(" • ")
                                        append(client.macAddress)
                                    }
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = statusColor.copy(alpha = if (isDark) 0.16f else 0.10f),
                    border = BorderStroke(1.dp, statusColor.copy(alpha = 0.45f))
                ) {
                    Text(
                        text = statusLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (statusColor == EmeraldPrimary && isDark) EmeraldBright else statusColor,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Option 2 3-Column Bento Mini-Tiles
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Max),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                HotspotClientMiniTile(
                    icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_arrow_down),
                    label = "Download",
                    primary = formatDataBytes(client.bytesReceived),
                    secondary = "↓ Rx traffic",
                    secondaryColor = EmeraldPrimary,
                    accent = EmeraldPrimary,
                    isDark = isDark,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                )
                HotspotClientMiniTile(
                    icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_arrow_up),
                    label = "Upload",
                    primary = formatDataBytes(client.bytesSent),
                    secondary = "↑ Tx traffic",
                    secondaryColor = DataAccent,
                    accent = DataAccent,
                    isDark = isDark,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                )
                HotspotClientMiniTile(
                    icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_sort),
                    label = "Requests",
                    primary = "${client.requestCount} reqs",
                    secondary = if (client.blockedCount > 0) {
                        "${client.blockedCount} blocked • ${client.speedLimitLabel}"
                    } else {
                        client.speedLimitLabel
                    },
                    secondaryColor = if (client.blockedCount > 0) BlockedRed else WifiAccent,
                    accent = if (client.blockedCount > 0) WarningAmber else WifiAccent,
                    isDark = isDark,
                    modifier = Modifier
                        .weight(1.1f)
                        .fillMaxHeight()
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Option 2 Bottom Row: Data cap progress track + Edit pill + Block label & Switch
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "Data cap",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                        val fraction = if (client.dataCapBytes > 0L) {
                            (client.totalBytes.toFloat() / client.dataCapBytes.toFloat()).coerceIn(0.05f, 1f)
                        } else 0.35f
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(7.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(fraction)
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(
                                        Brush.horizontalGradient(
                                            if (client.isCapExceeded) listOf(WarningAmber, BlockedRed)
                                            else listOf(EmeraldPrimary, WifiAccent)
                                        )
                                    )
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = if (client.dataCapBytes > 0L) {
                            if (client.isCapExceeded) {
                                "Cap reached: ${formatDataBytes(client.totalBytes)} / ${formatDataBytes(client.dataCapBytes)}"
                            } else {
                                "Cap ${formatDataBytes(client.dataCapBytes)} • ${formatDataBytes(client.totalBytes)} used"
                            }
                        } else {
                            "Cap Unlimited • ${client.speedLimitLabel}"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (client.isCapExceeded) BlockedRed else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = if (isDark) 0.35f else 0.70f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f)),
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(role = Role.Button, onClick = onEdit)
                        .testTag("hotspot_client_edit_${client.clientIp}")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        IconsaxTwoToneIcon(
                            imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_edit),
                            contentDescription = "Configure client cap or label",
                iconSize = 14.dp,
                            primaryColor = MaterialTheme.colorScheme.onSurfaceVariant, secondaryColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Edit",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "Block",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (client.isManuallyBlocked) BlockedRed else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    NetGateSwitch(
                        checked = client.isManuallyBlocked,
                        onCheckedChange = { blocked -> onToggleBlocked(blocked) },
                        compact = true,
                        modifier = Modifier.testTag("hotspot_client_toggle_${client.clientIp}")
                    )
                }
            }
        }
    }
}

@Composable
private fun HotspotClientMiniTile(
    icon: ImageVector,
    label: String,
    primary: String,
    secondary: String,
    secondaryColor: Color,
    accent: Color,
    isDark: Boolean,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = if (isDark) 0.35f else 0.70f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.20f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconsaxTwoToneIcon(
                    imageVector = icon,
                    contentDescription = null,
                iconSize = 13.dp,
                    primaryColor = accent, secondaryColor = accent.copy(alpha = 0.5f),
                    modifier = Modifier.size(13.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = primary,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = secondary,
                style = MaterialTheme.typography.labelSmall,
                color = secondaryColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
