package com.aistudio.netgate.ui.theme

import androidx.compose.ui.graphics.Color
import com.aistudio.netgate.data.model.DnsProviderPreset
import com.aistudio.netgate.data.model.UpstreamDnsServer
import com.aistudio.netgate.data.model.VpnGuardProviderType
import com.aistudio.netgate.data.model.VpnGuardUiState

/** Brand-style accent for each VPN provider, used for its icon and card hue. */
fun VpnGuardProviderType.accentColor(): Color = when (this) {
    VpnGuardProviderType.CUSTOM_WIREGUARD -> Color(0xFFE0525F)
    VpnGuardProviderType.CLOUDFLARE_WARP -> CloudflareOrange
    VpnGuardProviderType.PROTON_VPN -> Color(0xFF8B6CFF)
    VpnGuardProviderType.WINDSCRIBE -> Color(0xFF4C8DFF)
    VpnGuardProviderType.MULLVAD_OR_OTHER -> Color(0xFFFFC857)
    VpnGuardProviderType.CUSTOM_OPENVPN -> Color(0xFF2EC4B6)
    VpnGuardProviderType.VPNGATE -> Color(0xFF5CD66B)
}

/** Accent of the profile that is running, else the selected one; null when there is none. */
fun VpnGuardUiState.currentProviderAccent(): Color? {
    val id = runtimeState.activeProfileId ?: selectedProfileId
    return profiles.firstOrNull { it.id == id }?.providerType?.accentColor()
}

val AdGuardGreen = Color(0xFF68BC71)
val Quad9Cyan = Color(0xFF26C6DA)
val GoogleDnsBlue = Color(0xFF4285F4)

/** Brand accent colors for each DNS provider so every card has its own authentic tint. */
fun UpstreamDnsServer.providerAccent(): Color = when (this) {
    UpstreamDnsServer.CLOUDFLARE_STANDARD,
    UpstreamDnsServer.CLOUDFLARE_SECURITY,
    UpstreamDnsServer.CLOUDFLARE_FAMILY -> CloudflareOrange
    UpstreamDnsServer.ADGUARD_DNS -> AdGuardGreen
    UpstreamDnsServer.QUAD9_SECURITY -> Quad9Cyan
    UpstreamDnsServer.GOOGLE_DNS -> GoogleDnsBlue
    UpstreamDnsServer.CUSTOM_DNS -> DataAccent
}

fun DnsProviderPreset.providerAccent(): Color = when (this) {
    DnsProviderPreset.CLOUDFLARE_FAST,
    DnsProviderPreset.CLOUDFLARE_SECURITY,
    DnsProviderPreset.CLOUDFLARE_FAMILY -> CloudflareOrange
    DnsProviderPreset.GOOGLE_DNS -> GoogleDnsBlue
    DnsProviderPreset.QUAD9_DNS -> Quad9Cyan
}
