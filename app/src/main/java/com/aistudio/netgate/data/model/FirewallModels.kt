package com.aistudio.netgate.data.model

import com.aistudio.netgate.service.dns.CnameObservation

enum class ActiveNetworkType {
    WIFI,
    MOBILE_DATA,
    OTHER,
    NONE
}

enum class AppFilterMode(val label: String) {
    ALL("All Apps"),
    BLOCKED("Restricted"),
    WIFI_BLOCKED("Wi-Fi Off"),
    DATA_BLOCKED("Data Off"),
    ALLOWED("Allowed"),
    TIMERS("Timers")
}

enum class BatchAction {
    BLOCK_WIFI,
    BLOCK_DATA,
    BLOCK_BOTH,
    ALLOW_ALL
}

enum class ThemeMode(val label: String) {
    SYSTEM("Auto"),
    LIGHT("Day"),
    DARK("Night")
}

/**
 * Animated backdrop painted behind every NetGate screen. [RANDOM] resolves to one of the concrete
 * styles when the app starts, so it stays stable for the session instead of flickering per frame.
 */
enum class BackgroundAnimationStyle(val title: String) {
    CIRCLES("Circles"),
    RINGS("Rings"),
    MESH("Mesh"),
    SPACE("Space"),
    SHAPES("Shapes"),
    SNOW("Snow"),
    GRID("Grid"),
    PARTICLES("Particles"),
    LAVA_LAMP("Lava lamp"),
    NONE("None"),
    RANDOM("Random")
}

/**
 * Launcher icon variants. Each value maps to an `<activity-alias>` in the manifest that exposes
 * [targetActivity] with this icon, so picking one only toggles which alias the launcher sees.
 */
enum class AppIconStyle(
    val title: String,
    val subtitle: String,
    val aliasName: String
) {
    EMERALD("Lime Shield", "Signature lime shield with verified badge", "com.aistudio.netgate.LauncherEmerald"),
    NEON("Cyber Gate", "Armored network gateway & packet barrier", "com.aistudio.netgate.LauncherNeon"),
    VIOLET("Tunnel Core", "Encrypted shield & bidirectional tunnel", "com.aistudio.netgate.LauncherViolet"),
    AMBER("Packet Bastion", "Octagonal firewall crest & threat deflector", "com.aistudio.netgate.LauncherAmber")
}

enum class NetGateThemeStyle(
    val title: String,
    val subtitle: String,
    val badgeLabel: String,
    val cornerRadiusBoostDp: Float,
    val springDampingRatio: Float,
    val springStiffness: Float
) {
    NETGATE_DEFAULT(
        title = "Packet Mesh",
        subtitle = "Crisp network-mesh light & cobalt dark with fast glass & ultra-clear text",
        badgeLabel = "Default",
        cornerRadiusBoostDp = 2f,
        springDampingRatio = 0.86f,
        springStiffness = 460f
    ),
    CYBER_SLATE(
        title = "Cyber Slate",
        subtitle = "Signature slate-navy & emerald glass with ambient cyber aurora rings",
        badgeLabel = "Classic",
        cornerRadiusBoostDp = 0f,
        springDampingRatio = 0.85f,
        springStiffness = 420f
    ),
    LIQUID_OBSIDIAN(
        title = "Liquid Obsidian",
        subtitle = "Lens refraction sheen, rainbow dispersion rim, corner glints & liquid-stretch springs",
        badgeLabel = "Refractive",
        cornerRadiusBoostDp = 6f,
        springDampingRatio = 0.56f,
        springStiffness = 460f
    ),
    MATERIAL_3_EXPRESSIVE(
        title = "Material 3 Expressive",
        subtitle = "High-chroma tonal containers, sculptural pills & joyful bouncy spring physics",
        badgeLabel = "Bouncy",
        cornerRadiusBoostDp = 8f,
        springDampingRatio = 0.68f,
        springStiffness = 380f
    ),
    MATERIAL_YOU_LITE(
        title = "Material You Lite",
        subtitle = "Wallpaper-adaptive pastel tones, low-overhead surfaces & crisp snappy motion",
        badgeLabel = "Lite",
        cornerRadiusBoostDp = 2f,
        springDampingRatio = 0.96f,
        springStiffness = 620f
    ),
    MIDNIGHT_GLASS(
        title = "Midnight Glass",
        subtitle = "Deep slate liquid glass with cyan-sky refraction and emerald glints",
        badgeLabel = "Futuristic",
        cornerRadiusBoostDp = 4f,
        springDampingRatio = 0.80f,
        springStiffness = 440f
    ),
    COSMIC_NEBULA(
        title = "Cosmic Nebula",
        subtitle = "Deep space indigo-violet liquid glass with vibrant violet & electric cyan glow",
        badgeLabel = "Futuristic",
        cornerRadiusBoostDp = 4f,
        springDampingRatio = 0.80f,
        springStiffness = 440f
    ),
    AURORA_BUBBLE(
        title = "Aurora Bubble",
        subtitle = "Aurora corner glow, cyan-pink liquid dispersion, conic rims & animated icons",
        badgeLabel = "Aurora",
        cornerRadiusBoostDp = 6f,
        springDampingRatio = 0.72f,
        springStiffness = 420f
    ),
    QUANTUM_PRISM(
        title = "Quantum Prism",
        subtitle = "Arctic cyan signal, deep indigo glass & restrained prism violet reflections",
        badgeLabel = "Prism",
        cornerRadiusBoostDp = 5f,
        springDampingRatio = 0.78f,
        springStiffness = 440f
    )
}

/**
 * The futuristic palettes reuse the Cyber Slate behaviour (glass, accent hue rule, motion) and only
 * change colours, so every screen treats them exactly like Cyber Slate. Everything that switches
 * on the theme style reads this behaviour style, never the raw selection.
 */
val NetGateThemeStyle.behavior: NetGateThemeStyle
    get() = when (this) {
        NetGateThemeStyle.MIDNIGHT_GLASS,
        NetGateThemeStyle.COSMIC_NEBULA,
        NetGateThemeStyle.AURORA_BUBBLE,
        NetGateThemeStyle.QUANTUM_PRISM -> NetGateThemeStyle.CYBER_SLATE
        else -> this
    }

val NetGateThemeStyle.isFuturisticPalette: Boolean
    get() = behavior != this

val NetGateThemeStyle.isFuturisticGlass: Boolean
    get() = this == NetGateThemeStyle.MIDNIGHT_GLASS ||
        this == NetGateThemeStyle.COSMIC_NEBULA ||
        this == NetGateThemeStyle.AURORA_BUBBLE ||
        this == NetGateThemeStyle.QUANTUM_PRISM

val NetGateThemeStyle.isAuroraBubble: Boolean
    get() = this == NetGateThemeStyle.AURORA_BUBBLE

val NetGateThemeStyle.isQuantumPrism: Boolean
    get() = this == NetGateThemeStyle.QUANTUM_PRISM

enum class VisualPerformancePriority(
    val title: String,
    val subtitle: String,
    val badgeLabel: String,
    val blurRadiusScale: Float,
    val saturationBoostScale: Float,
    val glowMultiplier: Float,
    val motionDurationScale: Float,
    val allowRefraction: Boolean,
    val allowChromaticBorder: Boolean,
    val allowNoiseGrain: Boolean,
    val allowAnimatedGlows: Boolean,
    val allowContinuousBackgroundMotion: Boolean
) {
    VISUAL_QUALITY(
        title = "Visual Quality",
        subtitle = "Highest glass fidelity, crisp refraction & expressive motion",
        badgeLabel = "High",
        blurRadiusScale = 1.18f,
        saturationBoostScale = 1.06f,
        glowMultiplier = 1.15f,
        motionDurationScale = 1.08f,
        allowRefraction = true,
        allowChromaticBorder = true,
        allowNoiseGrain = true,
        allowAnimatedGlows = true,
        allowContinuousBackgroundMotion = true
    ),
    BALANCED(
        title = "Balanced",
        subtitle = "Rich translucent glass & smooth animations with smart battery balance",
        badgeLabel = "Default",
        blurRadiusScale = 1.0f,
        saturationBoostScale = 1.0f,
        glowMultiplier = 1.00f,
        motionDurationScale = 1.0f,
        allowRefraction = true,
        allowChromaticBorder = true,
        allowNoiseGrain = true,
        allowAnimatedGlows = true,
        allowContinuousBackgroundMotion = true
    ),
    BATTERY_EFFICIENCY(
        title = "Battery Efficiency",
        subtitle = "Lightweight static glass, minimal redraws & reduced GPU workload",
        badgeLabel = "Eco",
        blurRadiusScale = 0.55f,
        saturationBoostScale = 0.90f,
        glowMultiplier = 0.40f,
        motionDurationScale = 0.65f,
        allowRefraction = false,
        allowChromaticBorder = false,
        allowNoiseGrain = false,
        allowAnimatedGlows = false,
        allowContinuousBackgroundMotion = false
    ),
    AUTO(
        title = "Auto (Recommended)",
        subtitle = "Automatically chooses the best profile for this device",
        badgeLabel = "Auto",
        blurRadiusScale = 1.0f,
        saturationBoostScale = 1.0f,
        glowMultiplier = 1.00f,
        motionDurationScale = 1.0f,
        allowRefraction = true,
        allowChromaticBorder = true,
        allowNoiseGrain = true,
        allowAnimatedGlows = true,
        allowContinuousBackgroundMotion = true
    )
}

enum class BlurEngineStyle(
    val title: String,
    val subtitle: String,
    val backdropRadiusDp: Float,
    val modalBlurDp: Float,
    val tintAlphaDark: Float,
    val tintAlphaLight: Float,
    val saturationBoost: Float,
    val frostVeilStrength: Float,
    val grainStrength: Float,
    val refractionFactor: Float,
    val dispersionFactor: Float,
    val highlightStrength: Float,
    val borderWidthDp: Float
) {
    OFF(
        title = "Off",
        subtitle = "Crisp translucent surfaces without hardware blur",
        backdropRadiusDp = 0f,
        modalBlurDp = 0f,
        tintAlphaDark = 0.92f,
        tintAlphaLight = 0.94f,
        saturationBoost = 1.0f,
        frostVeilStrength = 0.00f,
        grainStrength = 0.00f,
        refractionFactor = 0.00f,
        dispersionFactor = 0.00f,
        highlightStrength = 0.00f,
        borderWidthDp = 1.0f
    ),
    SOFT_GLASS(
        title = "Soft Glass",
        subtitle = "Airy light-veil translucency with whisper-thin glass edge",
        backdropRadiusDp = 40f,
        modalBlurDp = 12f,
        tintAlphaDark = 0.78f,
        tintAlphaLight = 0.82f,
        saturationBoost = 1.06f,
        frostVeilStrength = 0.05f,
        grainStrength = 0.03f,
        refractionFactor = 0.00f,
        dispersionFactor = 0.00f,
        highlightStrength = 0.30f,
        borderWidthDp = 1.0f
    ),
    ACRYLIC_PRO(
        title = "Acrylic",
        subtitle = "Crisp RenderEffect blur, vibrant color boost & crystalline rim",
        backdropRadiusDp = 68f,
        modalBlurDp = 24f,
        tintAlphaDark = 0.68f,
        tintAlphaLight = 0.74f,
        saturationBoost = 1.22f,
        frostVeilStrength = 0.10f,
        grainStrength = 0.06f,
        refractionFactor = 0.00f,
        dispersionFactor = 0.00f,
        highlightStrength = 0.55f,
        borderWidthDp = 1.2f
    ),
    ULTRA_FROST(
        title = "Ultra Frost",
        subtitle = "Dense milky frost diffusion, tactile grain & pearlescent rim",
        backdropRadiusDp = 94f,
        modalBlurDp = 38f,
        tintAlphaDark = 0.58f,
        tintAlphaLight = 0.65f,
        saturationBoost = 1.26f,
        frostVeilStrength = 0.22f,
        grainStrength = 0.11f,
        refractionFactor = 0.00f,
        dispersionFactor = 0.00f,
        highlightStrength = 0.75f,
        borderWidthDp = 1.4f
    ),
    FROSTED_GLASS(
        title = "Frosted Glass",
        subtitle = "Deep gaussian frost, milky diffusion & fine dither texture",
        backdropRadiusDp = 88f,
        modalBlurDp = 30f,
        tintAlphaDark = 0.60f,
        tintAlphaLight = 0.68f,
        saturationBoost = 1.26f,
        frostVeilStrength = 0.12f,
        grainStrength = 0.08f,
        refractionFactor = 0.00f,
        dispersionFactor = 0.00f,
        highlightStrength = 0.70f,
        borderWidthDp = 1.4f
    ),
    MORPH(
        title = "Morph Glass",
        subtitle = "Dimensional glass, adaptive gradients & specular depth",
        backdropRadiusDp = 102f,
        modalBlurDp = 32f,
        tintAlphaDark = 0.60f,
        tintAlphaLight = 0.68f,
        saturationBoost = 1.30f,
        frostVeilStrength = 0.12f,
        grainStrength = 0.08f,
        refractionFactor = 0.45f,
        dispersionFactor = 0.50f,
        highlightStrength = 0.85f,
        borderWidthDp = 1.5f
    ),
    // The supplied specification marks Liquid Glass grain/refraction/dispersion/highlight/border
    // as VERIFY. These are the established Liquid Glass optical recipe recovered from source and
    // the Fletch liquid configuration; they are intentionally left above the non-liquid ceiling so
    // the genuine refractive/dispersive identity survives reconciliation.
    LIQUID_GLASS(
        title = "Liquid Glass",
        subtitle = "Refractive lens glass, specular meniscus & iridescent dispersion",
        backdropRadiusDp = 82f,
        modalBlurDp = 34f,
        tintAlphaDark = 0.48f,
        tintAlphaLight = 0.56f,
        saturationBoost = 1.38f,
        frostVeilStrength = 0.04f,
        grainStrength = 0.10f,
        refractionFactor = 1.22f,
        dispersionFactor = 1.25f,
        highlightStrength = 1.35f,
        borderWidthDp = 1.35f
    )
}

enum class DnsProviderPreset(
    val title: String,
    val subtitle: String,
    val hostname: String
) {
    CLOUDFLARE_FAST(
        title = "Cloudflare 1.1.1.1",
        subtitle = "Fastest encrypted DNS to bypass ISP DNS filtering",
        hostname = "one.one.one.one"
    ),
    CLOUDFLARE_SECURITY(
        title = "Cloudflare Malware Block",
        subtitle = "1.1.1.2 — Blocks malware & phishing domains",
        hostname = "security.cloudflare-dns.com"
    ),
    CLOUDFLARE_FAMILY(
        title = "Cloudflare Family",
        subtitle = "1.1.1.3 — Blocks malware & adult content",
        hostname = "family.cloudflare-dns.com"
    ),
    GOOGLE_DNS(
        title = "Google Public DNS",
        subtitle = "8.8.8.8 — Encrypted DNS-over-TLS",
        hostname = "dns.google"
    ),
    QUAD9_DNS(
        title = "Quad9 Security",
        subtitle = "9.9.9.9 — Threat-blocking encrypted DNS",
        hostname = "dns.quad9.net"
    )
}

enum class UpstreamDnsServer(
    val title: String,
    val subtitle: String,
    val dohUrl: String,
    val primaryUdpIp: String,
    val secondaryUdpIp: String,
    val dotHostname: String
) {
    CLOUDFLARE_STANDARD(
        title = "Cloudflare 1.1.1.1",
        subtitle = "Fastest global encrypted DoH & UDP resolver",
        dohUrl = "https://1.1.1.1/dns-query",
        primaryUdpIp = "1.1.1.1",
        secondaryUdpIp = "1.0.0.1",
        dotHostname = "one.one.one.one"
    ),
    CLOUDFLARE_SECURITY(
        title = "Cloudflare Security (1.1.1.2)",
        subtitle = "Blocks malware & phishing domains upstream",
        dohUrl = "https://security.cloudflare-dns.com/dns-query",
        primaryUdpIp = "1.1.1.2",
        secondaryUdpIp = "1.0.0.2",
        dotHostname = "security.cloudflare-dns.com"
    ),
    CLOUDFLARE_FAMILY(
        title = "Cloudflare Family (1.1.1.3)",
        subtitle = "Blocks malware & adult domains upstream",
        dohUrl = "https://family.cloudflare-dns.com/dns-query",
        primaryUdpIp = "1.1.1.3",
        secondaryUdpIp = "1.0.0.3",
        dotHostname = "family.cloudflare-dns.com"
    ),
    ADGUARD_DNS(
        title = "AdGuard DNS",
        subtitle = "Upstream ad, tracker & phishing filtering",
        dohUrl = "https://dns.adguard-dns.com/dns-query",
        primaryUdpIp = "94.140.14.14",
        secondaryUdpIp = "94.140.15.15",
        dotHostname = "dns.adguard-dns.com"
    ),
    QUAD9_SECURITY(
        title = "Quad9 Threat Shield (9.9.9.9)",
        subtitle = "Security-focused DNSSEC threat blocking",
        dohUrl = "https://dns.quad9.net/dns-query",
        primaryUdpIp = "9.9.9.9",
        secondaryUdpIp = "149.112.112.112",
        dotHostname = "dns.quad9.net"
    ),
    GOOGLE_DNS(
        title = "Google Public DNS (8.8.8.8)",
        subtitle = "Anycast global DoH & UDP resolver",
        dohUrl = "https://dns.google/dns-query",
        primaryUdpIp = "8.8.8.8",
        secondaryUdpIp = "8.8.4.4",
        dotHostname = "dns.google"
    ),
    OPENDNS(
        title = "OpenDNS",
        subtitle = "Cisco OpenDNS DoH & UDP resolver",
        dohUrl = "https://doh.opendns.com/dns-query",
        primaryUdpIp = "208.67.222.222",
        secondaryUdpIp = "208.67.220.220",
        dotHostname = "dns.opendns.com"
    ),
    CUSTOM_DNS(
        title = "Custom Upstream DNS",
        subtitle = "Your own DoH URL or custom UDP resolver IP",
        dohUrl = "",
        primaryUdpIp = "1.1.1.1",
        secondaryUdpIp = "8.8.8.8",
        dotHostname = ""
    )
}

enum class DnsLeakVerdict(val title: String) {
    IDLE("Ready to Test"),
    NO_LEAK("No DNS Leaks Detected"),
    PARTIAL_RISK("Partial Leak / Bypass Risk"),
    LEAK_DETECTED("DNS Leak Risk Detected")
}

enum class DnsLeakCheckStatus {
    PASS,
    WARN,
    FAIL
}

data class DnsLeakCheckItem(
    val title: String,
    val detail: String,
    val status: DnsLeakCheckStatus
)

data class DnsLeakTestState(
    val isRunning: Boolean = false,
    val verdict: DnsLeakVerdict = DnsLeakVerdict.IDLE,
    val summary: String = "Run a live diagnostic to verify VPN DNS routing, IPv6 leak guard, DoH encryption, and egress POP.",
    val dohLatencyMs: Int? = null,
    val egressIp: String? = null,
    val egressColo: String? = null,
    val activeSystemDns: List<String> = emptyList(),
    val checks: List<DnsLeakCheckItem> = emptyList(),
    val lastTestedAtMs: Long = 0L,
    val errorMessage: String? = null
)

data class DnsProbeState(
    val isTesting: Boolean = false,
    val latencyMs: Int? = null,
    val errorMessage: String? = null
)

enum class DnsResolverPingStatus {
    NOT_TESTED,
    TESTING,
    SUCCESS,
    TIMEOUT,
    FAILED
}

/** One provider's result from a user-initiated Ping All DNS session. */
data class DnsResolverPingResult(
    val server: UpstreamDnsServer,
    val status: DnsResolverPingStatus = DnsResolverPingStatus.NOT_TESTED,
    val medianLatencyMs: Int? = null,
    val sampleCount: Int = 0,
    val successfulSampleCount: Int = 0,
    val errorMessage: String? = null
)

/** State of the current Ping All DNS session; cleared only by a new user tap. */
data class DnsResolverPingAllState(
    val isRunning: Boolean = false,
    val results: Map<UpstreamDnsServer, DnsResolverPingResult> = emptyMap(),
    val fastestServer: UpstreamDnsServer? = null
)

data class DnsServerIdentity(
    val address: String,
    val providerName: String,
    val roleLabel: String,
    val isEncrypted: Boolean = false
)

enum class DnsCheckProbeStatus {
    IDLE,
    CHECKING,
    SUCCESS,
    TIMEOUT,
    FAILED,
    UNAVAILABLE
}

data class DnsCheckState(
    val isChecking: Boolean = false,
    val probeStatus: DnsCheckProbeStatus = DnsCheckProbeStatus.IDLE,
    val connectedProvider: String = "Checking DNS…",
    val transportLabel: String = "",
    val isEncrypted: Boolean = false,
    val isUsingCustomPrivateDns: Boolean = false,
    val privateDnsHostname: String? = null,
    val resolvedExitDnsIp: String? = null,
    val resolvedExitDnsOrg: String? = null,
    val resolvedExitDnsLocation: String? = null,
    val resolvedExitDnsFlag: String = "",
    val systemDnsServers: List<DnsServerIdentity> = emptyList(),
    val resolutionLatencyMs: Int? = null,
    val checkedAtMs: Long = 0L,
    val summary: String = "Run a live check to verify the exact DNS resolver answering your queries.",
    val errorMessage: String? = null
)

data class InstalledAppInfo(
    val packageName: String,
    val appName: String,
    val isSystemApp: Boolean,
    val hasInternetPermission: Boolean
)

enum class TimerTargetNetwork(
    val label: String,
    val blockWifi: Boolean,
    val blockMobileData: Boolean
) {
    BOTH("Wi-Fi & Data", true, true),
    WIFI_ONLY("Wi-Fi Only", true, false),
    DATA_ONLY("Data Only", false, true)
}

data class AppCountdownTimer(
    val packageName: String,
    val blockWifiOnExpire: Boolean,
    val blockMobileDataOnExpire: Boolean,
    val durationMillis: Long,
    val expiresAtMillis: Long,
    val createdAtMillis: Long
) {
    fun remainingMillis(nowMillis: Long): Long = (expiresAtMillis - nowMillis).coerceAtLeast(0L)

    fun targetLabel(): String = when {
        blockWifiOnExpire && blockMobileDataOnExpire -> "Wi-Fi & Data"
        blockWifiOnExpire -> "Wi-Fi"
        else -> "Data"
    }
}

data class AppUsageToday(
    val wifiBytes: Long,
    val mobileBytes: Long
)

data class ManagedApp(
    val packageName: String,
    val appName: String,
    val isSystemApp: Boolean,
    val hasInternetPermission: Boolean,
    val blockWifi: Boolean,
    val blockMobileData: Boolean,
    val activeTimer: AppCountdownTimer? = null
) {
    val isAnyBlocked: Boolean get() = blockWifi || blockMobileData
    val isFullyBlocked: Boolean get() = blockWifi && blockMobileData

    fun isBlockedOn(networkType: ActiveNetworkType): Boolean = when (networkType) {
        ActiveNetworkType.WIFI -> blockWifi
        ActiveNetworkType.MOBILE_DATA -> blockMobileData
        ActiveNetworkType.OTHER -> blockWifi && blockMobileData
        ActiveNetworkType.NONE -> false
    }
}

data class ConnectionDetails(
    val activeNetworkType: ActiveNetworkType = ActiveNetworkType.NONE,
    val isWifiRadioEnabled: Boolean = false,
    val isWifiConnected: Boolean = false,
    val isMobileDataEnabled: Boolean = false,
    val isMobileDataConnected: Boolean = false,
    val interfaceName: String? = null,
    val ipv4Address: String? = null,
    val ipv6Address: String? = null,
    val publicIp: String? = null,
    val allInterfaces: List<String> = emptyList(),
    val gatewayAddress: String? = null,
    val dnsServers: List<String> = emptyList(),
    val isMetered: Boolean = false,
    val isValidated: Boolean = false,
    val downstreamKbps: Int = 0,
    val upstreamKbps: Int = 0,
    // Private DNS status
    val isPrivateDnsActive: Boolean = false,
    val privateDnsHostname: String? = null,
    val privateDnsMode: String? = null,
    // Wi-Fi specific telemetry
    val wifiSsid: String? = null,
    val wifiBssid: String? = null,
    val wifiRssiDbm: Int? = null,
    val wifiSignalLabel: String? = null,
    val wifiLinkSpeedMbps: Int? = null,
    val wifiRxLinkSpeedMbps: Int? = null,
    val wifiFrequencyMhz: Int? = null,
    val wifiChannel: Int? = null,
    val wifiBandLabel: String? = null,
    val wifiStandardLabel: String? = null,
    val wifiSecurityLabel: String? = null,
    val wifiCaptivePortal: Boolean = false,
    val wifiSafetyLevel: String? = null,
    val wifiSafetyReason: String? = null,
    val publicWifiSafetyVerdict: String? = null,
    val publicWifiSafetyReasons: List<String> = emptyList(),
    val publicWifiSafetyActions: List<String> = emptyList(),
    val networkExposureLevel: String? = null,
    val networkExposureReason: String? = null
) {
    val isCloudflarePrivateDns: Boolean
        get() {
            val host = privateDnsHostname?.lowercase().orEmpty()
            return isPrivateDnsActive && (
                host.contains("one.one.one.one") ||
                    host.contains("cloudflare-dns.com")
                )
        }
}

enum class YouTubeRestrictedMode(
    val title: String,
    val subtitle: String,
    val targetHost: String?
) {
    OFF(
        title = "Off",
        subtitle = "Standard YouTube content without restriction",
        targetHost = null
    ),
    MODERATE(
        title = "Moderate",
        subtitle = "Filters mature videos via restrictmoderate.youtube.com",
        targetHost = "restrictmoderate.youtube.com"
    ),
    STRICT(
        title = "Strict (Kids Safe)",
        subtitle = "Strict family-safe filtering via restrict.youtube.com",
        targetHost = "restrict.youtube.com"
    )
}

enum class SniProxyPreset(
    val title: String,
    val subtitle: String,
    val defaultAdBlocker: Boolean,
    val defaultYoutubeAdBlock: Boolean,
    val defaultSafeSearch: Boolean,
    val defaultYoutubeMode: YouTubeRestrictedMode?,
    val defaultStripTracking: Boolean
) {
    STANDARD_DIRECT(
        title = "Standard Direct",
        subtitle = "Local CONNECT & TLS SNI filter on 127.0.0.1 with tracking cleanup",
        defaultAdBlocker = false,
        defaultYoutubeAdBlock = false,
        defaultSafeSearch = false,
        defaultYoutubeMode = null,
        defaultStripTracking = true
    ),
    AD_TRACKER_SHIELD(
        title = "Ad & YouTube SNI",
        subtitle = "Blocks ad networks, YouTube ad endpoints & strips tracking params",
        defaultAdBlocker = true,
        defaultYoutubeAdBlock = true,
        defaultSafeSearch = false,
        defaultYoutubeMode = null,
        defaultStripTracking = true
    ),
    FAMILY_SAFE(
        title = "Family & Kids Safe",
        subtitle = "Enforces SafeSearch, YouTube Strict Kids Mode & YouTube Ad Block",
        defaultAdBlocker = true,
        defaultYoutubeAdBlock = true,
        defaultSafeSearch = true,
        defaultYoutubeMode = YouTubeRestrictedMode.STRICT,
        defaultStripTracking = true
    ),
    STRICT_PRIVACY(
        title = "Strict Privacy Guard",
        subtitle = "Combines SNI ad/tracker blocking, SafeSearch & URL param stripping",
        defaultAdBlocker = true,
        defaultYoutubeAdBlock = true,
        defaultSafeSearch = true,
        defaultYoutubeMode = null,
        defaultStripTracking = true
    ),
    CUSTOM_UPSTREAM_SNI(
        title = "Custom Upstream SNI",
        subtitle = "Filters SNI locally then forwards CONNECT tunnels to a custom proxy",
        defaultAdBlocker = false,
        defaultYoutubeAdBlock = false,
        defaultSafeSearch = false,
        defaultYoutubeMode = null,
        defaultStripTracking = true
    )
}

enum class DpiBypassMode(
    val title: String,
    val subtitle: String
) {
    OFF(
        title = "Off",
        subtitle = "Standard direct connections without packet reshaping"
    ),
    AUTOPILOT(
        title = "Autopilot",
        subtitle = "Automatically selects & learns the fastest DPI bypass strategy per domain"
    ),
    SNI_SPLIT(
        title = "SNI Split",
        subtitle = "Splits TLS ClientHello across the SNI hostname boundary without VPN relay"
    ),
    SNI_CHUNKS(
        title = "Micro Chunks",
        subtitle = "Fragments ClientHello & Host headers into tiny multi-segment chunks"
    ),
    HTTP_DESYNC(
        title = "HTTP Desync",
        subtitle = "Combines SNI splitting with HTTP Host header split & case desync"
    )
}

enum class DnsTransportMode(
    val title: String,
    val subtitle: String
) {
    DOH_WITH_FALLBACK(
        title = "DoH + DoTCP",
        subtitle = "Encrypted HTTPS DNS first with DNS-over-TCP & UDP fallback"
    ),
    DNS_OVER_TCP(
        title = "DNS over TCP",
        subtitle = "Forces port 53 over TCP to bypass UDP:53 ISP throttling & blocks"
    ),
    UDP_THEN_TCP(
        title = "UDP + DoTCP",
        subtitle = "Fast UDP port 53 with automatic TCP retry on spoof or drop"
    )
}

enum class StatusBarSpeedStyle(
    val title: String,
    val subtitle: String
) {
    DOWNLOAD_UPLOAD(
        title = "↓ DL + ↑ UL",
        subtitle = "Stacked download & upload speed in status bar"
    ),
    COMBINED(
        title = "Total Speed",
        subtitle = "Combined incoming + outgoing speed"
    ),
    DOWNLOAD_ONLY(
        title = "↓ Download",
        subtitle = "Incoming download speed only"
    )
}

enum class HapticFeedbackStrength(
    val title: String,
    val subtitle: String,
    val amplitudeScale: Float
) {
    OFF(
        title = "Off",
        subtitle = "Mute all NetGate tactile pulses",
        amplitudeScale = 0f
    ),
    SUBTLE(
        title = "Subtle",
        subtitle = "Light feather-soft ticks on taps and switches",
        amplitudeScale = 0.85f
    ),
    CRISP(
        title = "Crisp",
        subtitle = "Clean, balanced mechanical detents across controls",
        amplitudeScale = 1.45f
    ),
    DYNAMIC(
        title = "Dynamic",
        subtitle = "Rich layered waveforms and strong shield pulses",
        amplitudeScale = 1.85f
    )
}

data class ThroughputSample(
    val timestampMs: Long,
    val rxBytesPerSec: Long,
    val txBytesPerSec: Long
)

data class LiveNetworkTelemetry(
    val downloadBytesPerSec: Long = 0L,
    val uploadBytesPerSec: Long = 0L,
    val peakDownloadBytesPerSec: Long = 0L,
    val peakUploadBytesPerSec: Long = 0L,
    val sessionRxBytes: Long = 0L,
    val sessionTxBytes: Long = 0L,
    val todayWifiRxBytes: Long = 0L,
    val todayWifiTxBytes: Long = 0L,
    val todayMobileRxBytes: Long = 0L,
    val todayMobileTxBytes: Long = 0L,
    val monthWifiRxBytes: Long = 0L,
    val monthWifiTxBytes: Long = 0L,
    val monthMobileRxBytes: Long = 0L,
    val monthMobileTxBytes: Long = 0L,
    val activeNetworkType: ActiveNetworkType = ActiveNetworkType.NONE,
    val activeInterfaceName: String? = null,
    val historySamples: List<ThroughputSample> = emptyList(),
    val isMonitorServiceRunning: Boolean = false,
    val isTrafficStatsSupported: Boolean = true
) {
    val totalBytesPerSec: Long get() = downloadBytesPerSec + uploadBytesPerSec
    val sessionTotalBytes: Long get() = sessionRxBytes + sessionTxBytes
    val todayTotalRxBytes: Long get() = todayWifiRxBytes + todayMobileRxBytes
    val todayTotalTxBytes: Long get() = todayWifiTxBytes + todayMobileTxBytes
    val todayWifiBytes: Long get() = todayWifiRxBytes + todayWifiTxBytes
    val todayMobileBytes: Long get() = todayMobileRxBytes + todayMobileTxBytes
    val todayTotalBytes: Long get() = todayTotalRxBytes + todayTotalTxBytes
    val monthTotalBytes: Long get() = monthWifiRxBytes + monthWifiTxBytes +
        monthMobileRxBytes + monthMobileTxBytes
}

data class CompactSpeedBadge(
    val valueText: String,
    val unitText: String
)

data class FirewallPreferencesState(
    val isFirewallEnabled: Boolean = false,
    val showOfflineApps: Boolean = false,
    val showSystemApps: Boolean = true,
    val defaultBlockWifiForNewRules: Boolean = false,
    val defaultBlockDataForNewRules: Boolean = false,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val themeStyle: NetGateThemeStyle = NetGateThemeStyle.NETGATE_DEFAULT,
    val useDynamicColor: Boolean = true,
    val websiteFilterMode: WebsiteFilterMode = WebsiteFilterMode.OFF,
    val websiteBypassPackages: Set<String> = emptySet(),
    val isAdBlockerEnabled: Boolean = false,
    val smartProtectionProfile: SmartProtectionProfile = SmartProtectionProfile.BALANCED,
    val isEssentialPassthroughEnabled: Boolean = true,
    val useDohUpstream: Boolean = true,
    val lifetimeAdsBlockedCount: Long = 0L,
    val selectedUpstreamDns: UpstreamDnsServer = UpstreamDnsServer.CLOUDFLARE_STANDARD,
    val customDohUrl: String = "",
    val customUdpDnsIp: String = "",
    val isHttpsProxyEnabled: Boolean = false,
    val httpsProxyPort: Int = 8899,
    val isProxyStripTrackingParams: Boolean = true,
    val isSafeSearchEnabled: Boolean = false,
    val youtubeRestrictedMode: YouTubeRestrictedMode = YouTubeRestrictedMode.OFF,
    val isYoutubeAdBlockEnabled: Boolean = false,
    val sniProxyPreset: SniProxyPreset = SniProxyPreset.STANDARD_DIRECT,
    val customSniProxyHost: String = "",
    val customSniProxyPort: Int = 8080,
    val isStatusBarSpeedEnabled: Boolean = false,
    val statusBarSpeedStyle: StatusBarSpeedStyle = StatusBarSpeedStyle.DOWNLOAD_UPLOAD,
    val showStatusBarDailyUsage: Boolean = true,
    val isDeepMonitorEnabled: Boolean = true,
    val blurEngineStyle: BlurEngineStyle = BlurEngineStyle.LIQUID_GLASS,
    val blurIntensity: Float = 1.0f,
    val isBlurAnimationEnabled: Boolean = true,
    val visualPerformancePriority: VisualPerformancePriority = VisualPerformancePriority.BALANCED,
    val backgroundAnimation: BackgroundAnimationStyle = BackgroundAnimationStyle.NONE,
    val backgroundAnimationSpeed: Float = 1.0f,
    val backgroundParallaxEnabled: Boolean = false,
    val backgroundSeasonalEnabled: Boolean = false,
    val appIconStyle: AppIconStyle = AppIconStyle.EMERALD,
    val hapticFeedbackEnabled: Boolean = true,
    val hapticFeedbackStrength: HapticFeedbackStrength = HapticFeedbackStrength.CRISP,
    val hapticNavEnabled: Boolean = true,
    val hapticControlsEnabled: Boolean = true,
    val hapticAlertsEnabled: Boolean = true,
    val hapticCardTouchEnabled: Boolean = true,
    val hotspotProxyEnabled: Boolean = false,
    val hotspotProxyPort: Int = 8890,
    val hotspotApplyNetGateFilters: Boolean = true,
    val hotspotBlockedClientIps: Set<String> = emptySet(),
    val hotspotClientCaps: Map<String, Long> = emptyMap(),
    val hotspotClientLabels: Map<String, String> = emptyMap(),
    val globalWifiBlocked: Boolean = false,
    val globalWifiTimerExpiresAtMillis: Long = 0L,
    val globalWifiTimerDurationMillis: Long = 0L,
    val autoBlockWifiOnIdleEnabled: Boolean = false,
    val autoBlockWifiIdleMinutes: Int = 10,
    val autoBlockWifiOpenPanelNotify: Boolean = true,
    val dpiBypassMode: DpiBypassMode = DpiBypassMode.OFF,
    val dpiFragmentChunkSize: Int = 4,
    val dpiFragmentDelayMs: Int = 1,
    val dpiIdleKeepAliveEnabled: Boolean = true,
    val blockQuicForDpiBypass: Boolean = true,
    val antiDnsPoisonEnabled: Boolean = true,
    val dnsTransportMode: DnsTransportMode = DnsTransportMode.DOH_WITH_FALLBACK,
    val excludeFromRecents: Boolean = false,
    /** Coarser telemetry cadence for long sessions; enforcement behaviour is unchanged. */
    val lowPowerMode: Boolean = false,
    /** Include pre-release builds when checking GitHub for updates. */
    val includeBetaUpdates: Boolean = false,
    val selfTestScheduleEnabled: Boolean = false,
    /**
     * When true (the default) per-app blocks are enforced by the kernel sinkhole. Android can only
     * route one app set per VPN session, so that takes the tunnel away from the DNS/ad filter; set
     * this to false to keep DNS filtering and block apps through DNS + proxy instead.
     */
    val firewallPriority: Boolean = true,
    /** Remember successful upstream DNS answers for their TTL; off by default. */
    val dnsResponseCacheEnabled: Boolean = false,
    /** User-configured traffic cap with its daily/monthly period and last warned bucket. */
    val dataUsageLimit: DataUsageLimitState = DataUsageLimitState(),
    /** Configurable burst alert; detection reuses the existing monitoring samples. */
    val dataSpikeAlert: DataSpikeAlertState = DataSpikeAlertState(),
    /** Per-SSID behavior, keyed only by SSID (never BSSID). */
    val wifiProfiles: List<WifiProfile> = emptyList(),
    /**
     * SSID whose profile currently holds the global Wi-Fi lock. Empty when the lock (if any) was
     * requested by the user, a timer or idle automation, so profile handling never releases those.
     */
    val wifiProfileLockSsid: String = "",
    /** SSID the user restored by hand; its blocking profile waits until the device leaves. */
    val wifiProfileSuppressedSsid: String = "",
    /** Automatically block Wi-Fi app traffic whenever the active network is Wi-Fi. */
    val autoBlockWifiOnWifiEnabled: Boolean = false,
    /** True when [NetworkAutomationPolicy], not the user, timer or a profile, owns the lock. */
    val wifiAutomationLockActive: Boolean = false
) {
    fun resolvedDohUrl(): String {
        return if (selectedUpstreamDns == UpstreamDnsServer.CUSTOM_DNS) {
            customDohUrl.trim().takeIf { it.startsWith("https://") }
                ?: UpstreamDnsServer.CLOUDFLARE_STANDARD.dohUrl
        } else {
            selectedUpstreamDns.dohUrl
        }
    }

    fun resolvedUdpDnsServers(): List<String> {
        return if (selectedUpstreamDns == UpstreamDnsServer.CUSTOM_DNS) {
            val customIp = customUdpDnsIp.trim()
            if (customIp.isNotEmpty()) {
                listOf(customIp, "1.1.1.1", "8.8.8.8")
            } else {
                listOf("1.1.1.1", "8.8.8.8")
            }
        } else {
            listOf(selectedUpstreamDns.primaryUdpIp, selectedUpstreamDns.secondaryUdpIp, "1.1.1.1").distinct()
        }
    }

    fun resolvedUpstreamSniProxy(): Pair<String, Int>? {
        if (sniProxyPreset != SniProxyPreset.CUSTOM_UPSTREAM_SNI) return null
        val host = customSniProxyHost.trim()
        if (host.isEmpty()) return null
        return host to customSniProxyPort.coerceIn(1, 65535)
    }
}

enum class AppDestination(val label: String) {
    FIREWALL("Firewall"),
    WEBSITES("Websites"),
    DATA_USAGE("Data Usage"),
    DNS("1.1.1.1 DNS"),
    HOTSPOT("Hotspot & Wi-Fi"),
    VPN_GUARD("VPN Guard"),
    SYSTEM_PERFORMANCE("System & Performance"),
    TOOLS("Tools")
}

data class HotspotClientInfo(
    val clientIp: String,
    val label: String = "",
    val isManuallyBlocked: Boolean = false,
    val dataCapBytes: Long = 0L,
    val bytesSent: Long = 0L,
    val bytesReceived: Long = 0L,
    val requestCount: Int = 0,
    val blockedCount: Int = 0,
    val lastHost: String = "",
    val firstSeenAt: Long = 0L,
    val lastSeenAt: Long = 0L,
    val profile: HotspotFilterProfile = HotspotFilterProfile.STANDARD,
    val speedLimitBytesPerSec: Long = 0L,
    val isPendingApproval: Boolean = false,
    val isHotspotConnected: Boolean = false,
    val macAddress: String = ""
) {
    val totalBytes: Long get() = bytesSent + bytesReceived
    val hasProxyTraffic: Boolean get() = requestCount > 0 || totalBytes > 0L
    val isCapExceeded: Boolean get() = dataCapBytes > 0L && totalBytes >= dataCapBytes
    val isEffectivelyBlocked: Boolean get() = isManuallyBlocked || isCapExceeded || isPendingApproval
    val displayName: String get() = label.takeIf { it.isNotBlank() } ?: "Device $clientIp"
    val speedLimitLabel: String
        get() = if (speedLimitBytesPerSec <= 0L) "Unlimited" else formatDataBytes(speedLimitBytesPerSec) + "/s"
}

data class HotspotProxyRuntimeState(
    val isProxyRunning: Boolean = false,
    val isHotspotInterfaceActive: Boolean = false,
    val detectedHotspotIp: String? = null,
    val detectedHotspotInterface: String? = null,
    val isExternalVpnActive: Boolean = false,
    val isNetGateVpnActive: Boolean = false,
    val shareTunnelThroughNetGate: Boolean = false,
    val requireClientApproval: Boolean = false,
    val activePort: Int = 8890,
    val totalRelayedSentBytes: Long = 0L,
    val totalRelayedRecvBytes: Long = 0L,
    val osTetheringBytes: Long = -1L,
    val clients: List<HotspotClientInfo> = emptyList(),
    val errorMessage: String? = null
) {
    val totalRelayedBytes: Long get() = totalRelayedSentBytes + totalRelayedRecvBytes
    val suggestedProxyHost: String get() = detectedHotspotIp ?: "192.168.43.1"
    val shareModeLabel: String
        get() = when {
            !isProxyRunning -> "Stopped"
            shareTunnelThroughNetGate && isNetGateVpnActive -> "Sharing NetGate VPN Tunnel"
            isExternalVpnActive && !isNetGateVpnActive -> "Sharing External VPN"
            isNetGateVpnActive -> "Sharing NetGate Filter"
            else -> "Direct Hotspot Proxy"
        }
}

data class WifiIdleStatus(
    val isTracking: Boolean = false,
    val idleElapsedMillis: Long = 0L,
    val thresholdMillis: Long = 10 * 60_000L
) {
    val progressFraction: Float
        get() = if (thresholdMillis <= 0L) 0f else (idleElapsedMillis.toFloat() / thresholdMillis.toFloat()).coerceIn(0f, 1f)
}

enum class WebsiteFilterMode(val title: String, val subtitle: String) {
    OFF(
        title = "Off",
        subtitle = "Website filter disabled — only per-app rules run"
    ),
    BLOCKLIST(
        title = "Blocklist",
        subtitle = "Block websites in your Blocklist • Allow all other sites"
    ),
    WHITELIST_ONLY(
        title = "Whitelist Only",
        subtitle = "Block ALL internet websites • Only whitelisted sites & selected apps allowed"
    )
}

enum class WebsiteMainTab(val label: String) {
    AD_BLOCKER("Ad Blocker"),
    WEBSITES("Websites"),
    SAFE_SEARCH("Safe & Kids"),
    PROXY_DPI("SNI & DPI"),
    DNS_LOGS("Filter Log")
}

enum class WebsiteTabSection(val label: String) {
    AD_FILTERS("Ad Lists"),
    DNS_LOGS("Filter Log"),
    BLOCKLIST("Blocklist"),
    WHITELIST("Whitelist"),
    ALLOWED_APPS("Allowed Apps")
}

enum class AdBlockReason(val label: String) {
    NONE("Allowed"),
    ADS("Ads"),
    TRACKER("Tracker"),
    MALWARE("Malware"),
    PHISHING("Phishing"),
    TELEMETRY("Telemetry"),
    CUSTOM_RULE("Custom Rule")
}

enum class SmartProtectionProfile(
    val title: String,
    val subtitle: String,
    val badgeLabel: String
) {
    BALANCED(
        title = "Balanced",
        subtitle = "8 fast default lists tuned for speed & near-zero false positives",
        badgeLabel = "Default"
    ),
    MAXIMUM_PROTECTION(
        title = "Maximum Protection",
        subtitle = "Enables all 21 filter subscriptions plus YouTube Ad Blocker",
        badgeLabel = "21 Lists"
    ),
    PRIVACY_FOCUSED(
        title = "Privacy Focused",
        subtitle = "Prioritizes tracker, behavioral analytics, & OEM telemetry lists",
        badgeLabel = "Privacy"
    ),
    FAMILY_SAFE(
        title = "Family Safe",
        subtitle = "Balanced lists + Phishing shields + SafeSearch & Kids Mode",
        badgeLabel = "Family"
    ),
    GAMING_MODE(
        title = "Gaming Mode",
        subtitle = "Ultra-low-latency core ads & malware only — protects game traffic",
        badgeLabel = "<5ms Fast"
    )
}

enum class TempAllowDuration(val label: String, val durationMillis: Long) {
    ONE_HOUR("1 hour", 3_600_000L),
    TWENTY_FOUR_HOURS("24 hours", 86_400_000L),
    SEVEN_DAYS("7 days", 7L * 86_400_000L)
}

data class TopDomainStat(
    val domain: String,
    val hits: Long,
    val blockReason: AdBlockReason = AdBlockReason.ADS,
    val filterListName: String = "",
    val provenance: AdBlockProvenance = AdBlockProvenance.UNKNOWN
)

data class TopAppStat(
    val appPackage: String,
    val appName: String,
    val totalRequests: Long,
    val blockedRequests: Long
)

data class AdAnalyticsSummary(
    val totalRequests: Long = 0L,
    val totalBlockedRequests: Long = 0L,
    val adsBlocked: Long = 0L,
    val trackersBlocked: Long = 0L,
    val malwareBlocked: Long = 0L,
    val phishingBlocked: Long = 0L,
    val telemetryBlocked: Long = 0L,
    val customRuleBlocked: Long = 0L,
    val topBlockedDomains: List<TopDomainStat> = emptyList(),
    val topApps: List<TopAppStat> = emptyList(),
    val requestTimestamps: List<Long> = emptyList(),
    val blockedTimestamps: List<Long> = emptyList()
)

enum class DnsQueryStatus(val label: String) {
    ALLOWED("Allowed"),
    BLOCKED_AD("Ad Blocked"),
    BLOCKED_WEBSITE("Site Blocked"),
    BLOCKED_APP("App Blocked"),
    BLOCKED_HTTPS("HTTPS Proxy Blocked"),
    PASSTHROUGH("Passthrough"),
    SAFE_REWRITE("SafeSearch / Kids")
}

data class DnsQueryLogEntry(
    val id: Long,
    val domain: String,
    val status: DnsQueryStatus,
    val reason: String,
    val timestampMs: Long,
    val fullUrl: String = "",
    val appName: String = "",
    val appPackage: String = "",
    val appAttribution: com.aistudio.netgate.service.AppAttribution? = null,
    val filterListName: String = "",
    val blockReason: AdBlockReason = AdBlockReason.NONE,
    val hitCount: Int = 1,
    val latencyMicros: Long = 0L,
    val provenance: AdBlockProvenance = AdBlockProvenance.UNKNOWN,
    val cnameObservation: CnameObservation = CnameObservation.unavailable("")
)

data class AdFilterListItem(
    val id: String,
    val title: String,
    val description: String,
    val sourceUrl: String,
    val category: String,
    val isEnabled: Boolean,
    val domainCount: Int,
    val lastSyncedAt: Long,
    val status: AdFilterListStatus = AdFilterListStatus.UNAVAILABLE,
    val lastRefreshAttemptAt: Long = 0L,
    val lastRefreshError: String? = null,
    val retryCount: Int = 0,
    val nextRetryAtMs: Long = 0L,
    val lastBackoffMs: Long = 0L
)

data class WebsiteRuleItem(
    val domain: String,
    val isWhitelist: Boolean,
    val isEnabled: Boolean,
    val createdAt: Long,
    val expiresAtMillis: Long = 0L
) {
    val isTemporary: Boolean get() = expiresAtMillis > 0L

    fun isExpired(nowMillis: Long = System.currentTimeMillis()): Boolean =
        expiresAtMillis in 1..nowMillis
}

enum class UsageTimeRange(val label: String, val days: Int) {
    LAST_24H("24h", 1),
    LAST_7D("7 Days", 7),
    LAST_30D("30 Days", 30)
}

enum class UsageChartMode(val label: String) {
    TOTAL("Total"),
    SPLIT("Wi-Fi vs Data")
}

enum class UsageFilterCategory(val label: String) {
    ALL("All"),
    BLOCKED("Blocked"),
    ALLOWED("Allowed")
}

enum class DataUsageLimitPeriod(val label: String) {
    DAILY("Daily"),
    MONTHLY("Monthly")
}

/**
 * A user-configured cap on measured traffic. [lastNotifiedPeriodKey] is the period bucket whose
 * warning was already delivered, so a limit notifies at most once per day or month and survives a
 * process restart through DataStore.
 */
data class DataUsageLimitState(
    val isEnabled: Boolean = false,
    val period: DataUsageLimitPeriod = DataUsageLimitPeriod.DAILY,
    val limitBytes: Long = 0L,
    val lastNotifiedPeriodKey: String = ""
) {
    val isConfigured: Boolean get() = isEnabled && limitBytes > 0L
}

data class DataSpikeAlertState(
    val isEnabled: Boolean = false,
    val thresholdMb: Int = 100
) {
    val thresholdBytes: Long get() = thresholdMb.coerceAtLeast(1).toLong() * 1024L * 1024L
}

data class DataUsageSummary(
    val blockedTotalBytes: Long = 0L,
    val blockedWifiBytes: Long = 0L,
    val blockedMobileBytes: Long = 0L,
    val allowedTotalBytes: Long = 0L,
    val allowedWifiBytes: Long = 0L,
    val allowedMobileBytes: Long = 0L,
    val totalWifiRxBytes: Long = 0L,
    val totalWifiTxBytes: Long = 0L,
    val totalMobileRxBytes: Long = 0L,
    val totalMobileTxBytes: Long = 0L,
    val blockedAppsCount: Int = 0,
    val allowedAppsCount: Int = 0,
    val lastSyncedAt: Long = 0L
) {
    val grandTotalBytes: Long get() = blockedTotalBytes + allowedTotalBytes
    val totalRxBytes: Long get() = totalWifiRxBytes + totalMobileRxBytes
    val totalTxBytes: Long get() = totalWifiTxBytes + totalMobileTxBytes
    val totalWifiBytes: Long get() = totalWifiRxBytes + totalWifiTxBytes
    val totalMobileBytes: Long get() = totalMobileRxBytes + totalMobileTxBytes
}

data class DailyTrafficHistoryPoint(
    val dateEpochDay: Long,
    val wifiRxBytes: Long,
    val wifiTxBytes: Long,
    val mobileRxBytes: Long,
    val mobileTxBytes: Long,
    val appsCount: Int
) {
    val wifiBytes: Long get() = wifiRxBytes + wifiTxBytes
    val mobileBytes: Long get() = mobileRxBytes + mobileTxBytes
    val rxBytes: Long get() = wifiRxBytes + mobileRxBytes
    val txBytes: Long get() = wifiTxBytes + mobileTxBytes
    val totalBytes: Long get() = wifiBytes + mobileBytes
}

data class HistoricalUsageTotals(
    val totalWifiRxBytes: Long = 0L,
    val totalWifiTxBytes: Long = 0L,
    val totalMobileRxBytes: Long = 0L,
    val totalMobileTxBytes: Long = 0L,
    val daysTrackedCount: Int = 0
) {
    val totalRxBytes: Long get() = totalWifiRxBytes + totalMobileRxBytes
    val totalTxBytes: Long get() = totalWifiTxBytes + totalMobileTxBytes
    val totalWifiBytes: Long get() = totalWifiRxBytes + totalWifiTxBytes
    val totalMobileBytes: Long get() = totalMobileRxBytes + totalMobileTxBytes
    val grandTotalBytes: Long get() = totalWifiBytes + totalMobileBytes
}

data class AppUsageBreakdownItem(
    val packageName: String,
    val appName: String,
    val isSystemApp: Boolean,
    val wifiBytes: Long,
    val mobileBytes: Long,
    val wifiRxBytes: Long = 0L,
    val wifiTxBytes: Long = 0L,
    val mobileRxBytes: Long = 0L,
    val mobileTxBytes: Long = 0L,
    val blockWifi: Boolean,
    val blockMobileData: Boolean
) {
    val totalBytes: Long get() = wifiBytes + mobileBytes
    val totalRxBytes: Long get() = wifiRxBytes + mobileRxBytes
    val totalTxBytes: Long get() = wifiTxBytes + mobileTxBytes
    val isBlocked: Boolean get() = blockWifi || blockMobileData
}

fun formatDataBytes(bytes: Long): String {
    if (bytes <= 0L) return "0 B"
    val kb = 1024.0
    val mb = kb * 1024.0
    val gb = mb * 1024.0
    val tb = gb * 1024.0
    return when {
        bytes >= tb -> String.format(java.util.Locale.US, "%.2f TB", bytes / tb)
        bytes >= gb -> String.format(java.util.Locale.US, "%.2f GB", bytes / gb)
        bytes >= mb -> String.format(java.util.Locale.US, "%.1f MB", bytes / mb)
        bytes >= kb -> String.format(java.util.Locale.US, "%.0f KB", bytes / kb)
        else -> "$bytes B"
    }
}

fun formatCountdownTimer(remainingMillis: Long): String {
    val totalSeconds = ((remainingMillis + 999L) / 1000L).coerceAtLeast(0L)
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0L) {
        String.format(java.util.Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(java.util.Locale.US, "%02d:%02d", minutes, seconds)
    }
}

fun formatSpeedBytesPerSec(bytesPerSec: Long): String {
    if (bytesPerSec <= 0L) return "0 B/s"
    val kb = 1024.0
    val mb = kb * 1024.0
    val gb = mb * 1024.0
    return when {
        bytesPerSec >= gb -> String.format(java.util.Locale.US, "%.2f GB/s", bytesPerSec / gb)
        bytesPerSec >= 10.0 * mb -> String.format(java.util.Locale.US, "%.1f MB/s", bytesPerSec / mb)
        bytesPerSec >= mb -> String.format(java.util.Locale.US, "%.2f MB/s", bytesPerSec / mb)
        bytesPerSec >= 10.0 * kb -> String.format(java.util.Locale.US, "%.0f KB/s", bytesPerSec / kb)
        bytesPerSec >= kb -> String.format(java.util.Locale.US, "%.1f KB/s", bytesPerSec / kb)
        else -> "$bytesPerSec B/s"
    }
}

fun formatCompactStatusBarSpeed(bytesPerSec: Long): CompactSpeedBadge {
    if (bytesPerSec <= 0L) return CompactSpeedBadge("0", "B/s")
    val kb = 1024.0
    val mb = kb * 1024.0
    val gb = mb * 1024.0
    return when {
        bytesPerSec >= gb -> CompactSpeedBadge(
            String.format(java.util.Locale.US, "%.1f", bytesPerSec / gb),
            "G/s"
        )
        bytesPerSec >= 100.0 * mb -> CompactSpeedBadge(
            String.format(java.util.Locale.US, "%.0f", bytesPerSec / mb),
            "M/s"
        )
        bytesPerSec >= mb -> CompactSpeedBadge(
            String.format(java.util.Locale.US, "%.1f", bytesPerSec / mb),
            "M/s"
        )
        bytesPerSec >= 10.0 * kb -> CompactSpeedBadge(
            String.format(java.util.Locale.US, "%.0f", bytesPerSec / kb),
            "K/s"
        )
        bytesPerSec >= kb -> CompactSpeedBadge(
            String.format(java.util.Locale.US, "%.1f", bytesPerSec / kb),
            "K/s"
        )
        else -> CompactSpeedBadge(bytesPerSec.toString(), "B/s")
    }
}

fun formatSingleLineCompactSpeed(bytesPerSec: Long): String {
    if (bytesPerSec <= 0L) return "0B"
    val kb = 1024.0
    val mb = kb * 1024.0
    val gb = mb * 1024.0
    return when {
        bytesPerSec >= gb -> String.format(java.util.Locale.US, "%.1fG", bytesPerSec / gb)
        bytesPerSec >= 100.0 * mb -> String.format(java.util.Locale.US, "%.0fM", bytesPerSec / mb)
        bytesPerSec >= mb -> String.format(java.util.Locale.US, "%.1fM", bytesPerSec / mb)
        bytesPerSec >= 10.0 * kb -> String.format(java.util.Locale.US, "%.0fK", bytesPerSec / kb)
        bytesPerSec >= kb -> String.format(java.util.Locale.US, "%.1fK", bytesPerSec / kb)
        else -> "${bytesPerSec}B"
    }
}

enum class DataUsageSubTab(val label: String) {
    OVERVIEW("Live & Usage"),
    WIFI("Wi-Fi"),
    SITES_REGIONS("Sites & Regions"),
    SECURITY_AUDIT("Security Audit"),
    SPEED_TEST("Speed Test")
}

enum class SiteTrafficFilter(val label: String) {
    ALL("All Sites"),
    SENDING("Sending ↑"),
    RECEIVING("Receiving ↓"),
    BLOCKED("Blocked"),
    FLAGGED("Suspicious")
}

enum class ConnectionRiskLevel(val label: String) {
    SAFE("Verified"),
    NOTICE("Notice"),
    SUSPICIOUS("Suspicious"),
    CRITICAL("High Risk")
}

data class SiteConnectionRecord(
    val id: Long = 0L,
    val domain: String,
    val remoteIp: String,
    val remotePort: Int,
    val protocol: String,
    val appPackage: String,
    val appName: String,
    val countryCode: String,
    val countryName: String,
    val regionName: String,
    val ispOrOrg: String,
    val bytesSent: Long,
    val bytesReceived: Long,
    val actionStatus: String,
    val isAdBlocked: Boolean = false,
    val dpiBypassed: Boolean = false,
    val riskLevel: ConnectionRiskLevel,
    val riskReason: String,
    val hitCount: Int,
    val firstSeenAt: Long,
    val lastSeenAt: Long
) {
    val totalBytes: Long get() = bytesSent + bytesReceived

    /** Human tag for the live App-to-Domain inspector. */
    val actionTag: String
        get() = when {
            actionStatus == "BLOCKED" && isAdBlocked -> "AD BLOCKED"
            actionStatus == "BLOCKED" -> "BLOCKED"
            dpiBypassed -> "DPI BYPASSED"
            else -> "VPN TUNNELED"
        }
    val countryFlag: String get() = countryCodeToFlagEmoji(countryCode)
    val locationLabel: String
        get() = when {
            regionName.isNotBlank() && countryName.isNotBlank() -> "$regionName, $countryName"
            countryName.isNotBlank() -> countryName
            else -> "Resolving region…"
        }
}

data class CountryTrafficSummary(
    val countryCode: String,
    val countryName: String,
    val regionSample: String,
    val bytesSent: Long,
    val bytesReceived: Long,
    val sitesCount: Int,
    val hitsCount: Int,
    val suspiciousCount: Int
) {
    val totalBytes: Long get() = bytesSent + bytesReceived
    val countryFlag: String get() = countryCodeToFlagEmoji(countryCode)
}

enum class SecurityAuditStatus {
    SECURE,
    NOTICE,
    WARNING
}

enum class SecurityAuditAction {
    OPEN_ACCESSIBILITY_SETTINGS,
    OPEN_DEVICE_ADMIN_SETTINGS,
    OPEN_DEVELOPER_SETTINGS,
    OPEN_USAGE_ACCESS,
    FILTER_FLAGGED_SITES
}

data class SecurityAuditCheckItem(
    val id: String,
    val title: String,
    val summary: String,
    val detail: String,
    val status: SecurityAuditStatus,
    val actionLabel: String? = null,
    val actionType: SecurityAuditAction? = null
)

data class ActiveSocketInfo(
    val protocol: String,
    val localAddress: String,
    val localPort: Int,
    val remoteAddress: String,
    val remotePort: Int,
    val stateLabel: String,
    val uid: Int,
    val appPackage: String,
    val appName: String,
    val countryCode: String,
    val countryName: String,
    val isListening: Boolean,
    val isSuspicious: Boolean,
    val reason: String
) {
    val countryFlag: String get() = countryCodeToFlagEmoji(countryCode)
}

data class DeviceSecurityAuditReport(
    val isScanning: Boolean = false,
    val securityScore: Int = 100,
    val verdictLabel: String = "Ready to Scan",
    val overallStatus: SecurityAuditStatus = SecurityAuditStatus.SECURE,
    val summaryText: String = "Scan active accessibility hooks, device admins, listening ports, high-risk app permissions, and suspicious site endpoints.",
    val checks: List<SecurityAuditCheckItem> = emptyList(),
    val activeSockets: List<ActiveSocketInfo> = emptyList(),
    val flaggedConnectionsCount: Int = 0,
    val lastScannedAt: Long = 0L
)

fun countryCodeToFlagEmoji(code: String): String {
    val clean = code.trim().uppercase()
    if (clean == "LAN") return "\uD83C\uDFE0" // House emoji
    if (clean.length != 2 || !clean[0].isLetter() || !clean[1].isLetter()) {
        return "\uD83C\uDF10" // Globe emoji
    }
    val first = Character.codePointAt(clean, 0) - 'A'.code + 0x1F1E6
    val second = Character.codePointAt(clean, 1) - 'A'.code + 0x1F1E6
    return String(Character.toChars(first)) + String(Character.toChars(second))
}

enum class VpnGuardSubTab(val label: String) {
    PROFILES("WireGuard & OpenVPN"),
    VPNGATE("VPNGate Live"),
    RISEUP("RiseupVPN"),
    PUBLIC_OPENVPN("Public OpenVPN"),
    PROVIDERS("Open-Source VPNs")
}

enum class VpnGuardProtocol(val label: String, val fileExtension: String) {
    WIREGUARD("WireGuard", "conf"),
    OPENVPN("OpenVPN", "ovpn")
}

enum class VpnGuardRoutingMode(val title: String, val subtitle: String) {
    WHOLE_SYSTEM(
        title = "Whole System",
        subtitle = "Routes all device apps through the VPN tunnel"
    ),
    SELECTED_APPS(
        title = "Selected Apps",
        subtitle = "Split-tunnel: only selected apps (e.g. WhatsApp) use VPN"
    ),
    EXCLUDE_APPS(
        title = "Exclude Apps",
        subtitle = "All apps use VPN except selected local or banking apps"
    )
}

enum class VpnGuardProviderType(val label: String) {
    CUSTOM_WIREGUARD("WireGuard"),
    CLOUDFLARE_WARP("Cloudflare WARP"),
    PROTON_VPN("Proton VPN"),
    WINDSCRIBE("Windscribe"),
    MULLVAD_OR_OTHER("Open-Source VPN"),
    CUSTOM_OPENVPN("OpenVPN"),
    VPNGATE("VPNGate"),
    RISEUP_VPN("RiseupVPN")
}

enum class VpnGuardConnectionState(val label: String) {
    DISCONNECTED("Disconnected"),
    CONNECTING("Connecting…"),
    CONNECTED("Connected"),
    DISCONNECTING("Disconnecting…"),
    ERROR("Error")
}

data class VpnGuardProfile(
    val id: String,
    val name: String,
    val providerType: VpnGuardProviderType = VpnGuardProviderType.CUSTOM_WIREGUARD,
    val rawConfig: String,
    val endpointHost: String = "",
    val interfaceAddresses: String = "",
    val dnsServers: String = "1.1.1.1",
    val mtu: Int = 1280,
    val routingMode: VpnGuardRoutingMode = VpnGuardRoutingMode.WHOLE_SYSTEM,
    val targetPackages: Set<String> = emptySet(),
    val createdAt: Long = System.currentTimeMillis(),
    val lastConnectedAt: Long = 0L
) {
    val protocol: VpnGuardProtocol
        get() = when {
            providerType == VpnGuardProviderType.CUSTOM_OPENVPN ||
                providerType == VpnGuardProviderType.VPNGATE ||
                providerType == VpnGuardProviderType.RISEUP_VPN -> VpnGuardProtocol.OPENVPN
            rawConfig.contains("[Interface]", ignoreCase = true) &&
                rawConfig.contains("[Peer]", ignoreCase = true) -> VpnGuardProtocol.WIREGUARD
            rawConfig.contains("remote ", ignoreCase = true) ||
                rawConfig.contains("<ca>", ignoreCase = true) ||
                rawConfig.contains("dev tun", ignoreCase = true) -> VpnGuardProtocol.OPENVPN
            else -> VpnGuardProtocol.WIREGUARD
        }
}

data class VpnGuardRuntimeState(
    val connectionState: VpnGuardConnectionState = VpnGuardConnectionState.DISCONNECTED,
    val protocol: VpnGuardProtocol = VpnGuardProtocol.WIREGUARD,
    val activeProfileId: String? = null,
    val activeProfileName: String = "",
    val endpoint: String = "",
    val activeServerIp: String = "",
    val tunnelAddresses: String = "",
    val routingMode: VpnGuardRoutingMode = VpnGuardRoutingMode.WHOLE_SYSTEM,
    val routedPackagesCount: Int = 0,
    val rxBytes: Long = 0L,
    val txBytes: Long = 0L,
    val rxSpeedBytesPerSec: Long = 0L,
    val txSpeedBytesPerSec: Long = 0L,
    val connectedSinceMs: Long = 0L,
    val errorMessage: String? = null,
    val pausedLocalFirewallForVpn: Boolean = false
) {
    val isConnectedOrConnecting: Boolean
        get() = connectionState == VpnGuardConnectionState.CONNECTED ||
            connectionState == VpnGuardConnectionState.CONNECTING
}

enum class VpnGateSortMode(val label: String) {
    SCORE("Best Score"),
    SPEED("Fastest"),
    PING("Lowest Ping"),
    SESSIONS("Least Busy")
}

data class VpnGateServer(
    val hostName: String,
    val ip: String,
    val score: Long,
    val pingMs: Int,
    val speedBps: Long,
    val countryLong: String,
    val countryShort: String,
    val numVpnSessions: Int,
    val uptimeMs: Long,
    val totalUsers: Long,
    val totalTrafficBytes: Long,
    val logType: String,
    val operatorName: String,
    val message: String,
    val ovpnConfig: String
) {
    val countryFlag: String get() = countryCodeToFlagEmoji(countryShort)
    val speedMbpsText: String
        get() = if (speedBps <= 0L) "N/A" else String.format(java.util.Locale.US, "%.1f Mbps", speedBps / 1_000_000.0)
}

data class RemoteVpnServer(
    val id: String,
    val title: String,
    val hostOrIp: String,
    val endpointSummary: String,
    val subtitle: String,
    val countryShort: String,
    val badgeLabel: String,
    val ovpnConfig: String,
    val providerType: VpnGuardProviderType
) {
    val countryFlag: String get() = countryCodeToFlagEmoji(countryShort)
}

data class VpnGuardUiState(
    val selectedSubTab: VpnGuardSubTab = VpnGuardSubTab.PROFILES,
    val profiles: List<VpnGuardProfile> = emptyList(),
    val selectedProfileId: String? = null,
    val isGeneratingWarp: Boolean = false,
    val isFetchingRiseup: Boolean = false,
    val isFetchingProton: Boolean = false,
    val isFetchingCommunityOvpn: Boolean = false,
    val warpError: String? = null,
    val riseupFetchError: String? = null,
    val protonFetchError: String? = null,
    val communityOvpnFetchError: String? = null,
    val vpnGateServers: List<VpnGateServer> = emptyList(),
    val isLoadingVpnGate: Boolean = false,
    val vpnGateError: String? = null,
    val vpnGateLastFetchedAt: Long = 0L,
    val vpnGateSearchQuery: String = "",
    val vpnGateSortMode: VpnGateSortMode = VpnGateSortMode.SCORE,
    val riseupServers: List<RemoteVpnServer> = emptyList(),
    val isLoadingRiseup: Boolean = false,
    val riseupError: String? = null,
    val riseupLastFetchedAt: Long = 0L,
    val riseupSearchQuery: String = "",
    val publicOpenVpnServers: List<RemoteVpnServer> = emptyList(),
    val isLoadingPublicOpenVpn: Boolean = false,
    val publicOpenVpnError: String? = null,
    val publicOpenVpnLastFetchedAt: Long = 0L,
    val publicOpenVpnSearchQuery: String = "",
    val runtimeState: VpnGuardRuntimeState = VpnGuardRuntimeState()
)

enum class WifiSignalQuality(
    val label: String,
    val rangeLabel: String,
    val description: String,
    val isGoodOrBetter: Boolean
) {
    EXCELLENT(
        label = "Excellent",
        rangeLabel = "-30 to -55 dBm",
        description = "Peak speed, lowest latency & rock-solid streaming or calls",
        isGoodOrBetter = true
    ),
    GOOD(
        label = "Good",
        rangeLabel = "-56 to -67 dBm",
        description = "Good signal strength — reliable HD video, voice & fast downloads",
        isGoodOrBetter = true
    ),
    FAIR(
        label = "Fair",
        rangeLabel = "-68 to -75 dBm",
        description = "Usable for browsing, but throughput may fluctuate under load",
        isGoodOrBetter = false
    ),
    WEAK(
        label = "Weak",
        rangeLabel = "Below -75 dBm",
        description = "Fringe coverage — expect high packet loss, buffering, or drops",
        isGoodOrBetter = false
    ),
    UNAVAILABLE(
        label = "No Signal",
        rangeLabel = "Disconnected",
        description = "Connect to Wi-Fi to inspect live signal strength & quality",
        isGoodOrBetter = false
    )
}

enum class WifiSavedAccessStatus {
    FULL_OS_LIST,
    SCOPED_ANDROID_10_PLUS,
    PERMISSION_NEEDED
}

/**
 * User-approved behavior for one Wi-Fi network. Only the SSID is stored: BSSIDs identify individual
 * access points and are not needed to decide a per-network rule.
 */
data class WifiProfile(
    val ssid: String,
    val blockWifi: Boolean,
    val updatedAtMs: Long = 0L
)

object WifiProfilePolicy {
    /**
     * Cleans an SSID reported by Android. `"\"Home\""` becomes `Home`, while an empty value or the
     * `<unknown ssid>` placeholder (returned with no location permission or mid-association) counts
     * as "no network" so it can never match a saved profile or keep a lock alive.
     */
    fun normalizeSsid(ssid: String?): String? {
        val clean = ssid?.trim()?.removePrefix("\"")?.removeSuffix("\"")?.trim()
        if (clean.isNullOrEmpty()) return null
        if (clean.equals("<unknown ssid>", ignoreCase = true)) return null
        return clean
    }

    /**
     * Android reports `<unknown ssid>` while associated but without location permission, or mid
     * handover. The network is still the same one, so this is "cannot tell", not "not connected".
     */
    fun isUnknownSsid(ssid: String?): Boolean {
        val clean = ssid?.trim()?.removePrefix("\"")?.removeSuffix("\"")?.trim()
        return clean.equals("<unknown ssid>", ignoreCase = true)
    }

    /** Case-insensitive lookup so Android's SSID casing differences do not lose a profile. */
    fun resolve(profiles: List<WifiProfile>, connectedSsid: String?): WifiProfile? {
        val key = normalizeSsid(connectedSsid)?.lowercase() ?: return null
        return profiles.firstOrNull { normalizeSsid(it.ssid)?.lowercase() == key }
    }

    /**
     * Resolves the profile decision for the current network change.
     *
     * Precedence is deliberate: a pending timer and a lock the user set by hand are never taken
     * over, and only a lock this policy applied earlier ([appliedProfileSsid]) is ever released.
     * [suppressedProfileSsid] is the SSID the user manually restored on: a profile must not fight
     * that decision by re-locking until the device leaves the network.
     */
    fun decide(
        profiles: List<WifiProfile>,
        connectedSsid: String?,
        isGlobalWifiLocked: Boolean,
        hasActiveTimer: Boolean,
        appliedProfileSsid: String?,
        suppressedProfileSsid: String? = null
    ): WifiProfileLockAction {
        val key = normalizeSsid(connectedSsid)
        val applied = normalizeSsid(appliedProfileSsid)
        val suppressed = normalizeSsid(suppressedProfileSsid)

        // A countdown timer owns the lock until it fires: it must not be cleared from here.
        if (hasActiveTimer) return WifiProfileLockAction.NONE

        // The SSID is unreadable right now (no location permission, mid handover). The lock state
        // is kept as-is instead of being released and re-applied on every capability callback.
        if (isUnknownSsid(connectedSsid)) return WifiProfileLockAction.NONE

        val profile = resolve(profiles, key)
        val profileBlocksWifi = profile?.blockWifi == true

        if (profileBlocksWifi) {
            // The user restored Wi-Fi on this network by hand; respect that until they leave.
            if (suppressed != null && suppressed.equals(key, ignoreCase = true)) {
                return WifiProfileLockAction.NONE
            }
            val alreadyApplied = applied != null &&
                applied.equals(profile?.ssid, ignoreCase = true)
            if (alreadyApplied) return WifiProfileLockAction.NONE
            // A lock already in force belongs to the user (or idle automation); don't claim it.
            if (isGlobalWifiLocked) return WifiProfileLockAction.NONE
            return WifiProfileLockAction.APPLY
        }

        // Leaving the profiled network (or the profile no longer blocks) releases only our lock.
        if (applied != null) return WifiProfileLockAction.RELEASE
        return WifiProfileLockAction.NONE
    }
}

enum class WifiProfileLockAction {
    /** Lock Wi-Fi and remember the profile that did it. */
    APPLY,

    /** Release the lock this policy applied and forget it. */
    RELEASE,

    /** Nothing to do: no matching profile, a manual lock, or an active timer. */
    NONE
}

enum class NetworkAutomationAction {
    /** Block Wi-Fi app traffic because the active network is Wi-Fi. */
    LOCK_WIFI,

    /** Restore Wi-Fi app traffic and give back only the automation's own lock. */
    UNLOCK_WIFI,

    /** Nothing to do: rule off, still on Wi-Fi, or an owner with higher precedence. */
    NONE
}

/**
 * Pure network-aware automation: block Wi-Fi app traffic while the device is on Wi-Fi.
 *
 * The rule sits behind every other owner. An active countdown timer, a lock a profile applied and
 * a lock the user set by hand all win, and an unlock only ever happens for a lock this rule took
 * itself ([lockAppliedByAutomation]). A manual restore on the current SSID also keeps the rule
 * dormant until the device leaves the network, and an unreadable SSID is treated as "cannot tell"
 * rather than as a change of network.
 */
object NetworkAutomationPolicy {

    fun decide(
        enabled: Boolean,
        networkType: ActiveNetworkType,
        isGlobalWifiLocked: Boolean,
        lockAppliedByAutomation: Boolean,
        hasActiveTimer: Boolean,
        profileOwnsLock: Boolean,
        suppressedSsid: String?,
        connectedSsid: String?
    ): NetworkAutomationAction {
        if (!enabled) {
            // Turning the rule off gives back only the lock the rule itself applied.
            return if (lockAppliedByAutomation) {
                NetworkAutomationAction.UNLOCK_WIFI
            } else {
                NetworkAutomationAction.NONE
            }
        }

        return when (networkType) {
            ActiveNetworkType.WIFI -> {
                // Higher-precedence owners keep the lock until they are done with it.
                if (hasActiveTimer || profileOwnsLock) return NetworkAutomationAction.NONE
                if (WifiProfilePolicy.isUnknownSsid(connectedSsid)) {
                    return NetworkAutomationAction.NONE
                }
                val key = WifiProfilePolicy.normalizeSsid(connectedSsid)
                val suppressed = WifiProfilePolicy.normalizeSsid(suppressedSsid)
                if (key == null || (suppressed != null && suppressed.equals(key, ignoreCase = true))) {
                    return NetworkAutomationAction.NONE
                }
                // Already locked: either by this rule or by the user; never re-claim it.
                if (isGlobalWifiLocked) NetworkAutomationAction.NONE
                else NetworkAutomationAction.LOCK_WIFI
            }

            // Leaving Wi-Fi restores the rule's own lock; mobile data is never touched otherwise.
            ActiveNetworkType.MOBILE_DATA, ActiveNetworkType.OTHER -> {
                if (lockAppliedByAutomation) NetworkAutomationAction.UNLOCK_WIFI
                else NetworkAutomationAction.NONE
            }

            // No active network (or a transient gap): keep the current state.
            ActiveNetworkType.NONE -> NetworkAutomationAction.NONE
        }
    }
}

data class SavedWifiNetworkInfo(
    val ssid: String,
    val bssid: String = "",
    val standardLabel: String = "Wi-Fi",
    val frequencyMhz: Int? = null,
    val bandLabel: String? = null,
    val channel: Int? = null,
    val rssiDbm: Int? = null,
    val linkSpeedMbps: Int? = null,
    val rxLinkSpeedMbps: Int? = null,
    val quality: WifiSignalQuality = WifiSignalQuality.UNAVAILABLE,
    val securityLabel: String = "",
    val isCurrentlyConnected: Boolean = false,
    val isSavedOnDevice: Boolean = false,
    val sourceLabel: String = "",
    val lastSeenAtMs: Long = 0L
)

data class WifiDiagnosticsUiState(
    val isRefreshing: Boolean = false,
    val isWifiEnabled: Boolean = false,
    val hasLocationPermission: Boolean = false,
    val accessStatus: WifiSavedAccessStatus = WifiSavedAccessStatus.SCOPED_ANDROID_10_PLUS,
    val connectedWifi: SavedWifiNetworkInfo? = null,
    val savedNetworks: List<SavedWifiNetworkInfo> = emptyList(),
    val nearbyNetworks: List<SavedWifiNetworkInfo> = emptyList(),
    val lastUpdatedAtMs: Long = 0L,
    val statusNote: String = ""
)

fun classifyWifiSignalQuality(rssiDbm: Int?): WifiSignalQuality = when {
    rssiDbm == null -> WifiSignalQuality.UNAVAILABLE
    rssiDbm >= -55 -> WifiSignalQuality.EXCELLENT
    rssiDbm >= -67 -> WifiSignalQuality.GOOD
    rssiDbm >= -75 -> WifiSignalQuality.FAIR
    else -> WifiSignalQuality.WEAK
}

fun isGoodWifiSignal(rssiDbm: Int?): Boolean = rssiDbm != null && rssiDbm >= -67

fun rssiToSignalPercent(rssiDbm: Int?): Int {
    if (rssiDbm == null) return 0
    return (((rssiDbm + 100).coerceIn(0, 70)) * 100) / 70
}

fun wifiBandFromFrequency(frequencyMhz: Int?): String? = when {
    frequencyMhz == null || frequencyMhz <= 0 -> null
    frequencyMhz >= 5925 -> "6 GHz"
    frequencyMhz >= 4900 -> "5 GHz"
    frequencyMhz >= 2400 -> "2.4 GHz"
    else -> "$frequencyMhz MHz"
}

fun frequencyToWifiChannel(frequencyMhz: Int?): Int? {
    if (frequencyMhz == null || frequencyMhz <= 0) return null
    return when {
        frequencyMhz == 2484 -> 14
        frequencyMhz in 2412..2472 -> (frequencyMhz - 2407) / 5
        frequencyMhz in 5160..5885 -> (frequencyMhz - 5000) / 5
        frequencyMhz in 5955..7115 -> (frequencyMhz - 5950) / 5
        else -> null
    }
}

fun wifiStandardLabelFromCode(standardCode: Int): String = when (standardCode) {
    8 -> "Wi-Fi 7 (802.11be)"
    7 -> "Wi-Fi 6E / 6 (802.11ax)"
    6 -> "Wi-Fi 6 (802.11ax)"
    5 -> "Wi-Fi 5 (802.11ac)"
    4 -> "Wi-Fi 4 (802.11n)"
    1 -> "Legacy (802.11a/b/g)"
    else -> "Wi-Fi"
}

fun wifiCapabilitiesToSecurityLabel(capabilities: String?): String {
    val caps = capabilities?.uppercase().orEmpty()
    return when {
        caps.contains("SAE") -> "WPA3-SAE"
        caps.contains("PSK") && caps.contains("WPA2") -> "WPA2-PSK"
        caps.contains("EAP") -> "WPA2/3 Enterprise"
        caps.contains("OWE") -> "OWE (Enhanced Open)"
        caps.contains("WEP") -> "WEP (Legacy)"
        caps.contains("WPA") -> "WPA"
        caps.isNotBlank() -> "Open"
        else -> ""
    }
}




