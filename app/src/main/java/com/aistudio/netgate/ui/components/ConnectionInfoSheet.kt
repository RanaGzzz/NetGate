package com.aistudio.netgate.ui.components

import io.eyram.iconsax.R as IconsaxR
import androidx.compose.ui.res.vectorResource
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aistudio.netgate.data.model.ActiveNetworkType
import com.aistudio.netgate.data.model.ConnectionDetails
import com.aistudio.netgate.ui.theme.BlockedRed
import com.aistudio.netgate.ui.theme.DataAccent
import com.aistudio.netgate.ui.theme.EmeraldPrimary
import com.aistudio.netgate.ui.theme.LocalIsDarkTheme
import com.aistudio.netgate.ui.theme.WarningAmber
import com.aistudio.netgate.ui.theme.WifiAccent

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ConnectionInfoSheet(
    details: ConnectionDetails,
    onRefresh: () -> Unit,
    onDismiss: () -> Unit,
    onRunPublicWifiSafety: () -> Unit = {}
) {
    val context = LocalContext.current
    val isDark = LocalIsDarkTheme.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = false)
    val sheetAccent = when (details.activeNetworkType) {
        ActiveNetworkType.WIFI -> WifiAccent
        ActiveNetworkType.MOBILE_DATA -> DataAccent
        ActiveNetworkType.OTHER -> EmeraldPrimary
        ActiveNetworkType.NONE -> WarningAmber
    }
    var copiedIpv6 by remember(details.ipv6Address) { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Color.Transparent,
        scrimColor = frostedSheetScrimColor(),
        tonalElevation = 0.dp,
        dragHandle = null
    ) {
        FrostedSheetContainer(accentColor = sheetAccent) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(horizontal = 18.dp)
                    .padding(bottom = 26.dp)
                    .testTag("connection_info_sheet")
            ) {
                FrostedSheetDragHandle(sheetState = sheetState)

                // Header with glowing orb + title + circular frosted refresh action
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    LiquidGlassIconOrb(
                        icon = ImageVector.vectorResource(
                            id = when (details.activeNetworkType) {
                                ActiveNetworkType.MOBILE_DATA -> IconsaxR.drawable.twotone_mobile
                                else -> IconsaxR.drawable.twotone_wifi
                            }
                        ),
                        contentDescription = null,
                        accent = sheetAccent,
                        size = 44.dp,
                        iconSize = 22.dp
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Connection & Wi-Fi Info",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = when (details.activeNetworkType) {
                                ActiveNetworkType.WIFI -> "Active transport: Wi-Fi"
                                ActiveNetworkType.MOBILE_DATA -> "Active transport: Mobile Data"
                                ActiveNetworkType.OTHER -> "Active transport: Ethernet / Other"
                                ActiveNetworkType.NONE -> "No active internet transport"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    LiquidGlassCircleActionButton(
                        icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_refresh),
                        contentDescription = "Refresh connection info",
                        onClick = onRefresh,
                        accent = sheetAccent,
                        modifier = Modifier.testTag("refresh_connection_info_button")
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Dual Radio Transport Bento Cards
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    RadioStateCard(
                        title = "Wi-Fi",
                        status = when {
                            details.isWifiConnected -> "ON • Connected"
                            details.isWifiRadioEnabled -> "ON • Not Connected"
                            else -> "OFF"
                        },
                        isOn = details.isWifiRadioEnabled,
                        isConnected = details.isWifiConnected,
                        icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_wifi),
                        accent = WifiAccent,
                        modifier = Modifier.weight(1f)
                    )

                    RadioStateCard(
                        title = "Mobile Data",
                        status = when {
                            details.isMobileDataConnected && details.activeNetworkType == ActiveNetworkType.MOBILE_DATA ->
                                "ON • Active"
                            details.isMobileDataConnected -> "ON • Standby"
                            details.isMobileDataEnabled -> "ON • Idle"
                            else -> "OFF"
                        },
                        isOn = details.isMobileDataEnabled || details.isMobileDataConnected,
                        isConnected = details.isMobileDataConnected,
                        icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_mobile),
                        accent = DataAccent,
                        modifier = Modifier.weight(1f)
                    )
                }

                // Featured Wi-Fi Security & Link Card
                if (details.isWifiConnected) {
                    Spacer(modifier = Modifier.height(14.dp))
                    FrostedSurface(
                        shape = RoundedCornerShape(22.dp),
                        borderAccent = WifiAccent.copy(alpha = 0.45f),
                        glowAccent = WifiAccent,
                        pressFeedback = false,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    IconsaxTwoToneIcon(
                                        imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_wifi),
                                        contentDescription = null,
                                        primaryColor = WifiAccent,
                                        secondaryColor = WifiAccent.copy(alpha = 0.5f),
                                        iconSize = 18.dp
                                    )
                                    Text(
                                        text = "Wi-Fi Security & Link",
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                details.wifiStandardLabel?.let { standard ->
                                    GlassBadgeChip(
                                        text = standard,
                                        accent = WifiAccent
                                    )
                                }
                            }

                            // Band / Signal / Speed telemetry pills
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                details.wifiBandLabel?.let { band ->
                                    val freqText = details.wifiFrequencyMhz?.let { "$band • $it MHz" } ?: band
                                    GlassBadgeChip(
                                        text = freqText,
                                        accent = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (details.wifiRssiDbm != null) {
                                    val sigAccent = when {
                                        details.wifiRssiDbm >= -67 -> EmeraldPrimary
                                        details.wifiRssiDbm >= -78 -> WarningAmber
                                        else -> BlockedRed
                                    }
                                    val sigText = "${details.wifiRssiDbm} dBm" +
                                        (details.wifiSignalLabel?.let { " ($it)" } ?: "")
                                    GlassBadgeChip(text = sigText, accent = sigAccent)
                                }
                                if (details.wifiLinkSpeedMbps != null) {
                                    val speedText = buildString {
                                        append("Tx ${details.wifiLinkSpeedMbps}")
                                        details.wifiRxLinkSpeedMbps?.let { append(" / Rx $it") }
                                        append(" Mbps")
                                    }
                                    GlassBadgeChip(text = speedText, accent = WifiAccent)
                                }
                            }

                            // Safety & Exposure Capsule
                            val hasSafetyDetails = details.wifiSafetyLevel != null ||
                                details.networkExposureLevel != null ||
                                details.publicWifiSafetyVerdict != null ||
                                details.publicWifiSafetyReasons.isNotEmpty() ||
                                details.publicWifiSafetyActions.isNotEmpty()

                            if (hasSafetyDetails) {
                                val exposureAccent = when {
                                    details.networkExposureLevel?.contains("SAFE", ignoreCase = true) == true -> EmeraldPrimary
                                    details.networkExposureLevel?.contains("RISK", ignoreCase = true) == true ||
                                        details.networkExposureLevel?.contains("HIGH", ignoreCase = true) == true -> BlockedRed
                                    else -> WarningAmber
                                }
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = if (isDark) Color.White.copy(alpha = 0.055f) else Color.White.copy(alpha = 0.65f),
                                    border = BorderStroke(1.dp, exposureAccent.copy(alpha = 0.28f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        details.wifiSafetyLevel?.let { level ->
                                            SafetyDetailLine(
                                                label = "Wi-Fi safety",
                                                value = listOfNotNull(level, details.wifiSafetyReason).joinToString(": "),
                                                accent = WifiAccent
                                            )
                                        }
                                        details.networkExposureLevel?.let { level ->
                                            SafetyDetailLine(
                                                label = "Network exposure",
                                                value = listOfNotNull(level, details.networkExposureReason).joinToString(": "),
                                                accent = exposureAccent
                                            )
                                        }
                                        details.publicWifiSafetyVerdict?.let { verdict ->
                                            SafetyDetailLine(
                                                label = "Public Wi-Fi safety",
                                                value = verdict,
                                                accent = exposureAccent
                                            )
                                        }
                                        if (details.publicWifiSafetyReasons.isNotEmpty()) {
                                            details.publicWifiSafetyReasons.forEach { reason ->
                                                Text(
                                                    text = "• $reason",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                        if (details.publicWifiSafetyActions.isNotEmpty()) {
                                            Text(
                                                text = "Actions: ${details.publicWifiSafetyActions.joinToString(", ")}",
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                    }
                                }
                            }

                            // Sleek full-width frosted CTA pill button
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("run_public_wifi_safety_check")
                            ) {
                                LiquidGlassPillButton(
                                    text = "Run safety check",
                                    onClick = onRunPublicWifiSafety,
                                    accent = WifiAccent,
                                    isPrimary = true,
                                    icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_security_safe),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("public_wifi_safety_run")
                                )
                            }
                        }
                    }
                }

                // Current Network Details — 2-Column Bento Grid
                Spacer(modifier = Modifier.height(16.dp))
                SectionTitle(
                    icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_wifi_square),
                    title = "Current Network Details"
                )
                Spacer(modifier = Modifier.height(10.dp))

                val privateDnsText = when {
                    details.isCloudflarePrivateDns ->
                        "Cloudflare (${details.privateDnsHostname ?: "1.1.1.1"})"
                    details.isPrivateDnsActive && !details.privateDnsHostname.isNullOrBlank() ->
                        details.privateDnsHostname
                    details.isPrivateDnsActive -> "Automatic (Encrypted)"
                    else -> "Off / ISP Default"
                }
                val bandwidthText = if (details.downstreamKbps > 0 || details.upstreamKbps > 0) {
                    "↓ ${formatKbps(details.downstreamKbps)} / ↑ ${formatKbps(details.upstreamKbps)}"
                } else {
                    "Measuring…"
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        LiquidGlassBentoTile(
                            label = "Interface",
                            value = details.interfaceName ?: "Unavailable",
                            accent = sheetAccent,
                            modifier = Modifier.weight(1f)
                        )
                        LiquidGlassBentoTile(
                            label = "Metered",
                            value = if (details.isMetered) "Yes (Metered)" else "Unmetered",
                            accent = if (details.isMetered) WarningAmber else EmeraldPrimary,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        LiquidGlassBentoTile(
                            label = "IPv4 Address",
                            value = details.ipv4Address ?: "Unavailable",
                            accent = WifiAccent,
                            modifier = Modifier.weight(1f)
                        )
                        LiquidGlassBentoTile(
                            label = "Public IP",
                            value = details.publicIp ?: "Checking…",
                            accent = DataAccent,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        LiquidGlassBentoTile(
                            label = "Gateway / Router",
                            value = details.gatewayAddress ?: "Unavailable",
                            accent = sheetAccent,
                            modifier = Modifier.weight(1f)
                        )
                        LiquidGlassBentoTile(
                            label = "Private DNS",
                            value = privateDnsText,
                            accent = if (details.isPrivateDnsActive) EmeraldPrimary else WarningAmber,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        LiquidGlassBentoTile(
                            label = "Est. Bandwidth",
                            value = bandwidthText,
                            accent = EmeraldPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        LiquidGlassBentoTile(
                            label = "Internet",
                            value = if (details.isValidated) "Reachable" else "Pending / Offline",
                            accent = if (details.isValidated) EmeraldPrimary else WarningAmber,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    LiquidGlassBentoTile(
                        label = "DNS Servers",
                        value = if (details.dnsServers.isNotEmpty()) {
                            details.dnsServers.joinToString(", ")
                        } else {
                            "Unavailable"
                        },
                        accent = WifiAccent,
                        modifier = Modifier.fillMaxWidth()
                    )

                    details.ipv6Address?.let { ipv6 ->
                        LiquidGlassBentoTile(
                            label = if (copiedIpv6) "IPv6 Address • Copied" else "IPv6 Address",
                            value = ipv6,
                            accent = if (copiedIpv6) EmeraldPrimary else DataAccent,
                            emphasized = copiedIpv6,
                            trailing = {
                                IconsaxTwoToneIcon(
                                    imageVector = ImageVector.vectorResource(
                                        id = if (copiedIpv6) IconsaxR.drawable.twotone_tick_circle else IconsaxR.drawable.twotone_copy
                                    ),
                                    contentDescription = "Copy IPv6 address",
                                    primaryColor = if (copiedIpv6) EmeraldPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    secondaryColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                                    iconSize = 18.dp
                                )
                            },
                            onClick = {
                                copyToClipboard(context, "IPv6 Address", ipv6)
                                copiedIpv6 = true
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                // All network interfaces
                if (details.allInterfaces.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(14.dp))
                    SectionTitle(
                        icon = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_wifi_square),
                        title = "All Network Interfaces"
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    FrostedSurface(
                        shape = RoundedCornerShape(18.dp),
                        pressFeedback = false,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            details.allInterfaces.forEach { iface ->
                                Text(
                                    text = iface,
                                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RadioStateCard(
    title: String,
    status: String,
    isOn: Boolean,
    isConnected: Boolean,
    icon: ImageVector,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val activeAccent = when {
        isConnected || isOn -> accent
        else -> MaterialTheme.colorScheme.outline
    }
    val highlighted = isConnected || isOn
    FrostedSurface(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        tintColor = if (highlighted) activeAccent.copy(alpha = 0.16f) else null,
        borderAccent = if (highlighted) activeAccent.copy(alpha = 0.65f) else null,
        glowAccent = if (isConnected) activeAccent else null,
        pressFeedback = false
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                activeAccent.copy(alpha = if (highlighted) 0.28f else 0.10f),
                                Color.Transparent
                            )
                        )
                    )
            ) {
                IconsaxTwoToneIcon(
                    imageVector = icon,
                    contentDescription = null,
                    iconSize = 20.dp,
                    primaryColor = if (highlighted) activeAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                    secondaryColor = (if (highlighted) activeAccent else MaterialTheme.colorScheme.onSurfaceVariant).copy(alpha = 0.45f)
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = status,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                    color = if (highlighted) activeAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun GlassBadgeChip(
    text: String,
    accent: Color
) {
    Surface(
        shape = CircleShape,
        color = accent.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.34f))
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = accent,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun SafetyDetailLine(
    label: String,
    value: String,
    accent: Color
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = label.uppercase(),
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 10.sp,
                letterSpacing = 0.5.sp,
                fontWeight = FontWeight.SemiBold
            ),
            color = accent
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun SectionTitle(icon: ImageVector, title: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconsaxTwoToneIcon(
            imageVector = icon,
            contentDescription = null,
            iconSize = 18.dp,
            primaryColor = WifiAccent,
            secondaryColor = WifiAccent.copy(alpha = 0.5f),
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

private fun formatKbps(kbps: Int): String {
    return if (kbps >= 1000) {
        "${kbps / 1000} Mbps"
    } else {
        "$kbps Kbps"
    }
}
