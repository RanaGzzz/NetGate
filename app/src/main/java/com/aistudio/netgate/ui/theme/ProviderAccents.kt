package com.aistudio.netgate.ui.theme

import androidx.compose.ui.graphics.Color
import com.aistudio.netgate.data.model.DnsProviderPreset
import com.aistudio.netgate.data.model.SmartProtectionProfile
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
    VpnGuardProviderType.RISEUP_VPN -> Color(0xFFE53935)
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
    UpstreamDnsServer.OPENDNS -> Color(0xFF049FD9)
    UpstreamDnsServer.CUSTOM_DNS -> DataAccent
}

fun DnsProviderPreset.providerAccent(): Color = when (this) {
    DnsProviderPreset.CLOUDFLARE_FAST,
    DnsProviderPreset.CLOUDFLARE_SECURITY,
    DnsProviderPreset.CLOUDFLARE_FAMILY -> CloudflareOrange
    DnsProviderPreset.GOOGLE_DNS -> GoogleDnsBlue
    DnsProviderPreset.QUAD9_DNS -> Quad9Cyan
}

/** Each smart protection profile has its own accent (chip, card border and hue). */
fun SmartProtectionProfile.accentColor(): Color = when (this) {
    SmartProtectionProfile.BALANCED -> EmeraldPrimary
    SmartProtectionProfile.MAXIMUM_PROTECTION -> BlockedRed
    SmartProtectionProfile.PRIVACY_FOCUSED -> DataAccent
    SmartProtectionProfile.FAMILY_SAFE -> Color(0xFFF472B6)
    SmartProtectionProfile.GAMING_MODE -> WifiAccent
}

private data class CountryAccent(val code: String, val name: String, val color: Color)

private val countryAccents = listOf(
    CountryAccent("JP", "Japan", Color(0xFFE5242F)),
    CountryAccent("US", "United States", Color(0xFF4A7BFF)),
    CountryAccent("CA", "Canada", Color(0xFFE8112D)),
    CountryAccent("MX", "Mexico", Color(0xFF00A859)),
    CountryAccent("BR", "Brazil", Color(0xFF00A63C)),
    CountryAccent("AR", "Argentina", Color(0xFF4FB3E8)),
    CountryAccent("CL", "Chile", Color(0xFFD52B1E)),
    CountryAccent("CO", "Colombia", Color(0xFFFCD116)),
    CountryAccent("GB", "United Kingdom", Color(0xFFCF142B)),
    CountryAccent("IE", "Ireland", Color(0xFF169B62)),
    CountryAccent("FR", "France", Color(0xFF3D6FD6)),
    CountryAccent("DE", "Germany", Color(0xFFFFCE00)),
    CountryAccent("NL", "Netherlands", Color(0xFFF36C21)),
    CountryAccent("BE", "Belgium", Color(0xFFFAD201)),
    CountryAccent("CH", "Switzerland", Color(0xFFE8312B)),
    CountryAccent("AT", "Austria", Color(0xFFED2939)),
    CountryAccent("IT", "Italy", Color(0xFF009246)),
    CountryAccent("ES", "Spain", Color(0xFFE0312B)),
    CountryAccent("PT", "Portugal", Color(0xFF2E9E5B)),
    CountryAccent("SE", "Sweden", Color(0xFF3D7BE0)),
    CountryAccent("NO", "Norway", Color(0xFFEF2B2D)),
    CountryAccent("FI", "Finland", Color(0xFF3D6FD6)),
    CountryAccent("DK", "Denmark", Color(0xFFE8403C)),
    CountryAccent("PL", "Poland", Color(0xFFDC143C)),
    CountryAccent("CZ", "Czech Republic", Color(0xFF3D6FD6)),
    CountryAccent("HU", "Hungary", Color(0xFFCE2939)),
    CountryAccent("RO", "Romania", Color(0xFF3D6FD6)),
    CountryAccent("GR", "Greece", Color(0xFF3D7BE0)),
    CountryAccent("UA", "Ukraine", Color(0xFF3D7BE0)),
    CountryAccent("RU", "Russia", Color(0xFF3D6FD6)),
    CountryAccent("TR", "Turkey", Color(0xFFE30A17)),
    CountryAccent("IL", "Israel", Color(0xFF3D7BE0)),
    CountryAccent("SA", "Saudi Arabia", Color(0xFF1E9E5A)),
    CountryAccent("AE", "United Arab Emirates", Color(0xFFE4312B)),
    CountryAccent("QA", "Qatar", Color(0xFFB5314F)),
    CountryAccent("KW", "Kuwait", Color(0xFF00A651)),
    CountryAccent("OM", "Oman", Color(0xFFDB161B)),
    CountryAccent("BH", "Bahrain", Color(0xFFCE1126)),
    CountryAccent("JO", "Jordan", Color(0xFF2E9E5B)),
    CountryAccent("IQ", "Iraq", Color(0xFFCE1126)),
    CountryAccent("IR", "Iran", Color(0xFF2BA84A)),
    CountryAccent("PK", "Pakistan", Color(0xFF2E9E5B)),
    CountryAccent("IN", "India", Color(0xFFFF9933)),
    CountryAccent("BD", "Bangladesh", Color(0xFF1E9E5A)),
    CountryAccent("LK", "Sri Lanka", Color(0xFFE8A317)),
    CountryAccent("CN", "China", Color(0xFFDE2910)),
    CountryAccent("HK", "Hong Kong", Color(0xFFDE2910)),
    CountryAccent("TW", "Taiwan", Color(0xFF3D6FD6)),
    CountryAccent("KR", "South Korea", Color(0xFF3D7BE0)),
    CountryAccent("TH", "Thailand", Color(0xFF4A6FD0)),
    CountryAccent("VN", "Vietnam", Color(0xFFDA251D)),
    CountryAccent("ID", "Indonesia", Color(0xFFE0322C)),
    CountryAccent("MY", "Malaysia", Color(0xFF3C5DB5)),
    CountryAccent("SG", "Singapore", Color(0xFFEF3340)),
    CountryAccent("PH", "Philippines", Color(0xFF2F5FD0)),
    CountryAccent("AU", "Australia", Color(0xFF2B5BD7)),
    CountryAccent("NZ", "New Zealand", Color(0xFF2B5BD7)),
    CountryAccent("EG", "Egypt", Color(0xFFCE1126)),
    CountryAccent("MA", "Morocco", Color(0xFFC1272D)),
    CountryAccent("DZ", "Algeria", Color(0xFF2BA84A)),
    CountryAccent("TN", "Tunisia", Color(0xFFE70013)),
    CountryAccent("NG", "Nigeria", Color(0xFF1E9E5A)),
    CountryAccent("KE", "Kenya", Color(0xFFC8102E)),
    CountryAccent("ZA", "South Africa", Color(0xFF2BA84A))
)

/**
 * Dominant flag colour for a country, from its ISO code ("JP") or English name ("Japan").
 * Returns null for unknown countries so callers keep their default accent.
 */
fun countryAccent(codeOrName: String?): Color? {
    val key = codeOrName?.trim().orEmpty()
    if (key.isEmpty()) return null
    return countryAccents.firstOrNull {
        it.code.equals(key, ignoreCase = true) || it.name.equals(key, ignoreCase = true)
    }?.color
}
