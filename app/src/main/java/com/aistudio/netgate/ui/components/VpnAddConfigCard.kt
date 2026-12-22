package com.aistudio.netgate.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.animation.core.animateFloatAsState
import com.aistudio.netgate.data.model.VpnGuardProviderType
import com.aistudio.netgate.ui.haptics.LocalNetGateHaptics
import com.aistudio.netgate.ui.haptics.NetGateHapticCue
import com.aistudio.netgate.ui.theme.AuroraGlowingDot
import com.aistudio.netgate.ui.theme.AuroraRimVariant
import com.aistudio.netgate.ui.theme.BlockedRed
import com.aistudio.netgate.ui.theme.CloudflareOrange
import com.aistudio.netgate.ui.theme.LocalIsDarkTheme
import com.aistudio.netgate.ui.theme.LocalRawThemeStyle
import com.aistudio.netgate.ui.theme.LocalReducedMotion
import com.aistudio.netgate.ui.theme.MotionTokens
import com.aistudio.netgate.ui.theme.WifiAccent
import com.aistudio.netgate.ui.theme.accentColor
import com.aistudio.netgate.ui.theme.auroraConicRim
import com.aistudio.netgate.ui.theme.auroraGlassDispersion
import com.aistudio.netgate.data.model.isAuroraBubble
import io.eyram.iconsax.R as IconsaxR

/**
 * Redesigned frosted-glass Add Config card matching the VPN Command Center hero aesthetic:
 * animated cloud badge, protocol dot strip, featured Cloudflare WARP CTA, 2-column import grid,
 * and WireGuard keypair utility row.
 */
@Composable
fun AddVpnConfigCard(
    isGeneratingWarp: Boolean,
    warpError: String?,
    onGenerateWarpClick: () -> Unit,
    onImportFileClick: () -> Unit,
    onPasteConfigClick: () -> Unit,
    onGenerateKeypairClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    val isDark = LocalIsDarkTheme.current
    val isAurora = LocalRawThemeStyle.current.isAuroraBubble
    val reducedMotion = LocalReducedMotion.current
    val haptics = LocalNetGateHaptics.current

    val warpAccent = CloudflareOrange
    val wireGuardAccent = VpnGuardProviderType.CUSTOM_WIREGUARD.accentColor()
    val openVpnAccent = VpnGuardProviderType.CUSTOM_OPENVPN.accentColor()
    val vpnGateAccent = VpnGuardProviderType.VPNGATE.accentColor()
    val badgeAccent = if (isGeneratingWarp) warpAccent else WifiAccent

    val cardShape = RoundedCornerShape(24.dp)
    val warpInteraction = remember { MutableInteractionSource() }
    val warpPressed by warpInteraction.collectIsPressedAsState()
    val warpScale by animateFloatAsState(
        targetValue = if (warpPressed) 0.97f else 1f,
        animationSpec = MotionTokens.emphasisSpring(isReducedMotion = reducedMotion),
        label = "warpAddCtaScale"
    )

    FrostedSurface(
        shape = cardShape,
        borderAccent = if (isAurora) null else badgeAccent.copy(alpha = if (isGeneratingWarp) 0.65f else 0.42f),
        glowAccent = if (isGeneratingWarp) warpAccent else null,
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (isAurora) {
                    Modifier.auroraConicRim(
                        shape = cardShape,
                        variant = AuroraRimVariant.HERO,
                        primaryOverride = badgeAccent
                    )
                } else {
                    Modifier
                }
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (isAurora) Modifier.auroraGlassDispersion(shape = cardShape) else Modifier)
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header with animated NetGate orb badge & protocol support dots
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    VpnThemeIconBadge(
                        icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_cloud),
                        accent = badgeAccent,
                        isActive = isGeneratingWarp,
                        diameter = 48.dp,
                        iconSize = 23.dp
                    )
                    Surface(
                        shape = CircleShape,
                        color = badgeAccent.copy(alpha = if (isDark) 0.20f else 0.12f),
                        border = BorderStroke(0.75.dp, badgeAccent.copy(alpha = 0.50f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            AuroraGlowingDot(color = badgeAccent, dotSize = 4.5.dp)
                            Text(
                                text = if (isGeneratingWarp) "SYNC" else "ADD",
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
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "Add VPN Config",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Generate a live Cloudflare WARP tunnel or import your own config files.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(top = 2.dp)
                    ) {
                        ProtocolSupportDot(label = "WARP", color = warpAccent)
                        ProtocolSupportDot(label = "WG", color = wireGuardAccent)
                        ProtocolSupportDot(label = "OVPN", color = openVpnAccent)
                        ProtocolSupportDot(label = "Gate", color = vpnGateAccent)
                    }
                }
            }

            // Primary featured action: Generate Cloudflare WARP .conf
            val warpBrush = remember(isDark, warpAccent) {
                Brush.horizontalGradient(
                    listOf(
                        warpAccent,
                        lerp(warpAccent, Color.White, if (isDark) 0.16f else 0.08f)
                    )
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .graphicsLayer {
                        scaleX = warpScale
                        scaleY = warpScale
                        alpha = if (isGeneratingWarp) 0.85f else 1f
                    }
                    .shadow(
                        elevation = 10.dp,
                        shape = CircleShape,
                        ambientColor = warpAccent.copy(alpha = 0.45f),
                        spotColor = warpAccent.copy(alpha = 0.45f)
                    )
                    .clip(CircleShape)
                    .background(warpBrush)
                    .border(
                        width = 1.dp,
                        color = Color.White.copy(alpha = if (isDark) 0.34f else 0.42f),
                        shape = CircleShape
                    )
                    .semantics(mergeDescendants = true) {
                        contentDescription = if (isGeneratingWarp) {
                            "Registering Cloudflare WARP configuration"
                        } else {
                            "Generate Cloudflare WARP configuration file"
                        }
                    }
                    .clickable(
                        enabled = !isGeneratingWarp,
                        interactionSource = warpInteraction,
                        onClick = {
                            haptics.perform(NetGateHapticCue.CARD_TOUCH)
                            onGenerateWarpClick()
                        }
                    )
                    .padding(horizontal = 20.dp)
                    .testTag("vpn_guard_generate_warp_button"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                if (isGeneratingWarp) {
                    CircularProgressIndicator(
                        color = Color(0xFF0A1116),
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(18.dp)
                    )
                } else {
                    IconsaxTwoToneIcon(
                        imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_flash),
                        contentDescription = null,
                        iconSize = 19.dp,
                        primaryColor = Color(0xFF0A1116),
                        secondaryColor = Color(0xFF0A1116).copy(alpha = 0.5f),
                        modifier = Modifier.size(19.dp)
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (isGeneratingWarp) "Registering WARP…" else "Generate WARP .conf",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF0A1116),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (!warpError.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = BlockedRed.copy(alpha = if (isDark) 0.16f else 0.10f),
                    border = BorderStroke(0.75.dp, BlockedRed.copy(alpha = 0.42f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("vpn_guard_warp_error")
                ) {
                    Text(
                        text = warpError,
                        style = MaterialTheme.typography.bodySmall,
                        color = BlockedRed,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                    )
                }
            }

            // 2-column Bento import tiles: Load File & Paste Text
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AddConfigBentoTile(
                    icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_folder_open),
                    title = "Load File",
                    subtitle = ".conf / .ovpn",
                    accent = openVpnAccent,
                    darkTheme = isDark,
                    testTag = "vpn_guard_import_conf_button",
                    onClick = {
                        haptics.perform(NetGateHapticCue.CHIP_SELECT)
                        onImportFileClick()
                    },
                    modifier = Modifier.weight(1f)
                )
                AddConfigBentoTile(
                    icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_clipboard),
                    title = "Paste Config",
                    subtitle = "Raw text",
                    accent = WifiAccent,
                    darkTheme = isDark,
                    testTag = "vpn_guard_paste_conf_button",
                    onClick = {
                        haptics.perform(NetGateHapticCue.CHIP_SELECT)
                        onPasteConfigClick()
                    },
                    modifier = Modifier.weight(1f)
                )
            }

            // Bottom utility row: Generate fresh WireGuard Curve25519 keypair template
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = colorScheme.surfaceContainerLowest.copy(alpha = if (isDark) 0.50f else 0.72f),
                border = BorderStroke(0.75.dp, wireGuardAccent.copy(alpha = 0.36f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .semantics(mergeDescendants = true) {
                        contentDescription = "New WireGuard keypair template configuration"
                    }
                    .clickable {
                        haptics.perform(NetGateHapticCue.CHIP_SELECT)
                        onGenerateKeypairClick()
                    }
                    .testTag("vpn_guard_keypair_button")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = wireGuardAccent.copy(alpha = if (isDark) 0.20f else 0.12f),
                        border = BorderStroke(0.75.dp, wireGuardAccent.copy(alpha = 0.42f)),
                        modifier = Modifier.size(36.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            IconsaxTwoToneIcon(
                                imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_lock),
                                contentDescription = null,
                                iconSize = 18.dp,
                                primaryColor = wireGuardAccent,
                                secondaryColor = wireGuardAccent.copy(alpha = 0.5f),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(1.dp)
                    ) {
                        Text(
                            text = "New Keypair .conf",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Fresh Curve25519 WireGuard template",
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                            color = colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    IconsaxTwoToneIcon(
                        imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_arrow_right),
                        contentDescription = null,
                        iconSize = 16.dp,
                        primaryColor = wireGuardAccent,
                        secondaryColor = wireGuardAccent.copy(alpha = 0.5f),
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun AddConfigBentoTile(
    icon: ImageVector,
    title: String,
    subtitle: String,
    accent: Color,
    darkTheme: Boolean,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = colorScheme.surfaceContainerLowest.copy(alpha = if (darkTheme) 0.50f else 0.72f),
        border = BorderStroke(0.75.dp, accent.copy(alpha = 0.36f)),
        modifier = modifier
            .heightIn(min = 84.dp)
            .clip(RoundedCornerShape(16.dp))
            .semantics(mergeDescendants = true) {
                contentDescription = "$title, $subtitle"
            }
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = accent.copy(alpha = if (darkTheme) 0.20f else 0.12f),
                border = BorderStroke(0.75.dp, accent.copy(alpha = 0.42f)),
                modifier = Modifier.size(34.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    IconsaxTwoToneIcon(
                        imageVector = icon,
                        contentDescription = null,
                        iconSize = 17.dp,
                        primaryColor = accent,
                        secondaryColor = accent.copy(alpha = 0.5f),
                        modifier = Modifier.size(17.dp)
                    )
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun ProtocolSupportDot(
    label: String,
    color: Color
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold
            ),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            softWrap = false
        )
    }
}
