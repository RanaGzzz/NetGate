package com.aistudio.netgate.ui.components

import androidx.compose.ui.res.stringResource
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Terminal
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aistudio.netgate.R
import com.aistudio.netgate.data.model.DnsTransportMode
import com.aistudio.netgate.data.model.DpiBypassMode
import com.aistudio.netgate.ui.theme.BlockedRed
import com.aistudio.netgate.ui.theme.EmeraldPrimary
import com.aistudio.netgate.ui.theme.LocalEffectivePerformancePriority
import com.aistudio.netgate.ui.theme.LocalIsDarkTheme
import com.aistudio.netgate.ui.theme.LocalReducedMotion
import com.aistudio.netgate.ui.theme.MotionTokens
import com.aistudio.netgate.ui.theme.WarningAmber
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
    var tuningExpanded by rememberSaveable { mutableStateOf(initiallyTuningExpanded) }
    val chevronRotation by animateFloatAsState(
        targetValue = if (tuningExpanded) 180f else 0f,
        animationSpec = MotionTokens.emphasisSpring(effectivePriority, 0.85f, Spring.StiffnessMedium, reducedMotion),
        label = "dpi_tuning_chevron"
    )

    FrostedSurface(
        shape = RoundedCornerShape(22.dp),
        tintColor = accent.copy(alpha = 0.08f),
        borderAccent = accent.copy(alpha = if (isEnabled) 0.56f else 0.46f),
        glowAccent = if (isEnabled) accent else null,
        modifier = modifier
            .fillMaxWidth()
            .testTag("dpi_bypass_card")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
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
                            Icon(
                                imageVector = Icons.Rounded.Shield,
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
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
                Switch(
                    checked = isEnabled,
                    onCheckedChange = { checked ->
                        val nextMode = if (checked) DpiBypassMode.AUTOPILOT else DpiBypassMode.OFF
                        onSelectDpiMode(nextMode)
                        if (checked && !isFirewallActive) {
                            onRequestEnableFirewall()
                        }
                    },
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
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Shield,
                            contentDescription = null,
                            tint = WarningAmber,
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

            // 3-Metric Live Telemetry Strip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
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
                    Icon(
                        imageVector = Icons.Rounded.PowerSettingsNew,
                        contentDescription = null,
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
                            Icon(
                                imageVector = Icons.Rounded.AutoFixHigh,
                                contentDescription = null,
                                tint = primaryAccent,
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
                                Icon(
                                    imageVector = Icons.Rounded.ExpandMore,
                                    contentDescription = if (tuningExpanded) "Collapse Bypass Tuning" else "Expand Bypass Tuning",
                                    tint = primaryAccent,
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
                            .padding(12.dp)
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
                            GlassTabs(
                                items = CHUNK_SIZE_OPTIONS.map { size ->
                                    GlassTabItem(
                                        label = "${size}B",
                                        testTag = "dpi_chunk_$size",
                                        showSelectedCheckmark = false
                                    )
                                },
                                selectedIndex = CHUNK_SIZE_OPTIONS.indexOf(dpiFragmentChunkSize),
                                onSelect = { index -> onSelectChunkSize(CHUNK_SIZE_OPTIONS[index]) },
                                variant = GlassTabVariant.CHIP,
                                minScrollableTabWidth = 56.dp,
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
    FrostedSurface(
        shape = RoundedCornerShape(22.dp),
        borderAccent = MaterialTheme.colorScheme.primary.copy(alpha = 0.28f),
        modifier = modifier
            .fillMaxWidth()
            .testTag("dpi_network_guards_card")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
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
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
        Icon(
            imageVector = Icons.Rounded.CleaningServices,
            contentDescription = null,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text("Flush DNS & Reset")
    }

    if (onOpenVpnDpiLogs != null) {
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedButton(
            onClick = onOpenVpnDpiLogs,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("dpi_open_logs_button")
        ) {
            Icon(
                imageVector = Icons.Rounded.Terminal,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text("View DPI Bypass & VPN Logs")
        }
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
    // Shield + row hue: green when the guard is on, red when it is off.
    val stateAccent = if (checked) EmeraldPrimary else BlockedRed
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = stateAccent.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, stateAccent.copy(alpha = if (checked) 0.50f else 0.40f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.Shield,
                contentDescription = null,
                tint = stateAccent,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                    checkedTrackColor = EmeraldPrimary
                ),
                modifier = Modifier.testTag(switchTestTag)
            )
        }
    }
}
