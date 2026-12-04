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
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aistudio.netgate.data.model.NetGateThemeStyle
import com.aistudio.netgate.ui.haptics.LocalNetGateHaptics
import com.aistudio.netgate.ui.haptics.NetGateHapticCue
import com.aistudio.netgate.ui.theme.glassCard
import com.aistudio.netgate.ui.theme.glassPill
import com.aistudio.netgate.ui.theme.glassTokensFor
import com.aistudio.netgate.ui.theme.rememberGlassCtaBrush

enum class VpnEngineTab(val label: String, val ctaLabel: String) {
    WARP("WARP", "1-Tap Connect Cloudflare WARP"),
    WIREGUARD("WireGuard", "Connect WireGuard Profile"),
    OPENVPN("OpenVPN", "Connect OpenVPN Profile"),
    VPNGATE("VPNGate", "Connect VPNGate Relay")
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
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    val tokens = glassTokensFor(style, darkTheme)
    val ctaBrush = rememberGlassCtaBrush(style, darkTheme)
    val haptics = LocalNetGateHaptics.current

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

    Column(
        modifier = modifier
            .fillMaxWidth()
            .glassCard(style = style, darkTheme = darkTheme, cornerRadius = 24.dp, elevated = true)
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
                                tokens.glassFillTop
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
                    .background(tokens.glassFillBottom.copy(alpha = 0.7f))
                    .border(
                        width = 1.dp,
                        color = tokens.borderTop.copy(alpha = 0.25f),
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
                .background(colorScheme.surfaceContainerLowest.copy(alpha = 0.55f))
                .border(
                    width = 1.dp,
                    color = tokens.borderBottom,
                    shape = CircleShape
                )
                .horizontalScroll(rememberScrollState())
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            VpnEngineTab.entries.forEach { tab ->
                val isSelected = tab == selectedTab
                val textColor by animateColorAsState(
                    targetValue = if (isSelected) colorScheme.onSurface else colorScheme.onSurfaceVariant,
                    animationSpec = tween(180),
                    label = "tab_text_color"
                )

                Box(
                    modifier = Modifier
                        .then(
                            if (isSelected) {
                                Modifier.glassPill(
                                    style = style,
                                    darkTheme = darkTheme,
                                    selected = true
                                )
                            } else {
                                Modifier
                                    .clip(CircleShape)
                                    .clickable { onSelectTab(tab) }
                            }
                        )
                        .clickable { onSelectTab(tab) }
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

        // Primary Full-Width Gradient CTA Pill
        val buttonLabel = if (isConnected) "Disconnect ${selectedTab.label}" else selectedTab.ctaLabel

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .shadow(
                    elevation = 14.dp,
                    shape = CircleShape,
                    ambientColor = (tokens.ctaGradient.lastOrNull() ?: colorScheme.primary).copy(alpha = 0.55f),
                    spotColor = (tokens.ctaGradient.lastOrNull() ?: colorScheme.primary).copy(alpha = 0.55f)
                )
                .clip(CircleShape)
                .background(ctaBrush)
                .border(
                    width = 1.dp,
                    color = Color.White.copy(alpha = 0.35f),
                    shape = CircleShape
                )
                .clickable(onClick = onPrimaryActionClick)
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
