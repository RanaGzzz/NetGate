package com.aistudio.netgate.ui.theme

import androidx.compose.ui.graphics.Color

// Core brand & technical palette
val EmeraldPrimary = Color(0xFF10B981)
val EmeraldBright = Color(0xFF34D399)
val EmeraldDeep = Color(0xFF065F46)
val EmeraldContainerDark = Color(0xFF063B2B)
val EmeraldContainerLight = Color(0xFFD1FAE5)

val SlateBackgroundDark = Color(0xFF0A0F1E)
val SlateSurfaceDark = Color(0xFF111827)
val SlateSurfaceElevatedDark = Color(0xFF1E293B)
val SlateSurfaceHighestDark = Color(0xFF273449)
val SlateOutlineDark = Color(0xFF475569)
val TextPrimaryDark = Color(0xFFF1F5F9)
val TextSecondaryDark = Color(0xFF94A3B8)

val SlateBackgroundLight = Color(0xFFF4F7FA)
val SlateSurfaceLight = Color(0xFFFFFFFF)
val SlateSurfaceElevatedLight = Color(0xFFEAF0F6)
val SlateSurfaceHighestLight = Color(0xFFDCE5EF)
val SlateOutlineLight = Color(0xFFCBD5E1)
val TextPrimaryLight = Color(0xFF0F172A)
val TextSecondaryLight = Color(0xFF475569)

// Semantic network & block tokens
val WifiAccent = Color(0xFF38BDF8)
val WifiAccentDeep = Color(0xFF0284C7)
val DataAccent = Color(0xFFA78BFA)
val DataAccentDeep = Color(0xFF7C3AED)
val BlockedRed = Color(0xFFEF4444)
/** Cloudflare brand orange: used wherever Cloudflare (1.1.1.1 / WARP) is shown. */
val CloudflareOrange = Color(0xFFF6821F)
val BlockedRedBright = Color(0xFFF87171)
val BlockedRedContainerDark = Color(0xFF3B1219)
val BlockedRedContainerLight = Color(0xFFFEE2E2)
val WarningAmber = Color(0xFFF59E0B)

// Liquid Glass palette (Dark Obsidian Liquid Glass tokens + chromatic dispersion stops)
val LiquidGlassCyan = Color(0xFF38BDF8)
val LiquidGlassAccentDeep = Color(0xFF0EA5E9)
val LiquidGlassSecondaryHighlight = Color(0xFF7DD3FC)
val LiquidGlassAqua = Color(0xFF2DD4BF)
val LiquidGlassPrismViolet = Color(0xFFC084FC)
val LiquidGlassPrismRose = Color(0xFFF472B6)
val LiquidGlassDarkBgTop = Color(0xFF030407)
val LiquidGlassDarkBg = Color(0xFF020204)
val LiquidGlassDarkBgBottom = Color(0xFF000000)
val LiquidGlassTopLeftSheen = Color(0xFF1E293B)
val LiquidGlassActiveGlowPrimary = Color(0xFF0284C7)
val LiquidGlassActiveGlowSecondary = Color(0xFF1D4ED8)
val LiquidGlassDockTint = Color(0xFF030508)
val LiquidGlassDarkSurface = Color(0xFF0B0E14)
val LiquidGlassDarkSurfaceMid = Color(0xFF05070B)
val LiquidGlassActiveSurface = Color(0xFF0F172A)
val LiquidGlassActiveSurfaceMid = Color(0xFF060911)
val LiquidGlassActiveSurfaceBottom = Color(0xFF020306)
val LiquidGlassTextPrimary = Color(0xFFF8FAFC)
val LiquidGlassTextSecondary = Color(0xFF94A3B8)
val LiquidGlassLightBg = Color(0xFFEEF6FF)
val LiquidGlassLightSurface = Color(0xFFFFFFFF)

val LiquidGlassPrismStops = listOf(
    Color(0xFF67E8F9),
    Color(0xFF818CF8),
    Color(0xFFF472B6),
    Color(0xFF5EEAD4),
    Color(0xFFFFFFFF)
)

// Material 3 Expressive high-chroma tonal palette
val ExpressiveTealDark = Color(0xFF5CEAD6)
val ExpressiveTealLight = Color(0xFF006B5E)
val ExpressiveCobaltDark = Color(0xFF91B8FF)
val ExpressiveCobaltLight = Color(0xFF2855C9)
val ExpressiveCoralDark = Color(0xFFFFB29E)
val ExpressiveCoralLight = Color(0xFFB93815)
val ExpressiveDarkBg = Color(0xFF0C101C)
val ExpressiveDarkSurface = Color(0xFF141A2C)
val ExpressiveLightBg = Color(0xFFF3F7F6)

// Material You Lite serene adaptive fallback palette
val YouLiteSageDark = Color(0xFFA7D8BE)
val YouLiteSageLight = Color(0xFF2C6A4F)
val YouLiteMistDark = Color(0xFFB5C8DB)
val YouLiteMistLight = Color(0xFF4A6278)
val YouLiteSandDark = Color(0xFFE0C38C)
val YouLiteSandLight = Color(0xFF755B27)
val YouLiteDarkBg = Color(0xFF101412)
val YouLiteDarkSurface = Color(0xFF181D1A)
val YouLiteLightBg = Color(0xFFF6F9F6)

// Packet Mesh (new NetGate default): crisp high-contrast network-native Light & Dark palettes
val PacketMeshLightBg = Color(0xFFF4F7FB)
val PacketMeshLightSurface = Color(0xFFFFFFFF)
val PacketMeshLightSurfaceLow = Color(0xFFF8FAFC)
val PacketMeshLightSurfaceContainer = Color(0xFFEEF4FB)
val PacketMeshLightSurfaceHigh = Color(0xFFE3EDF8)
val PacketMeshLightSurfaceHighest = Color(0xFFD8E5F4)
val PacketMeshLightSurfaceVariant = Color(0xFFEAF1F9)
val PacketMeshLightPrimary = Color(0xFF0284C7)
val PacketMeshLightPrimaryContainer = Color(0xFFD9EEFF)
val PacketMeshLightOnPrimaryContainer = Color(0xFF073A5C)
val PacketMeshLightSecondary = Color(0xFF0EA5E9)
val PacketMeshLightSecondaryContainer = Color(0xFFE0F2FE)
val PacketMeshLightOnSecondaryContainer = Color(0xFF075985)
val PacketMeshLightTertiary = Color(0xFF0D9488)
val PacketMeshLightTertiaryContainer = Color(0xFFCCFBF1)
val PacketMeshLightOnTertiaryContainer = Color(0xFF134E4A)
val PacketMeshLightInk = Color(0xFF0B1324)
val PacketMeshLightInkVariant = Color(0xFF3B4963)
val PacketMeshLightOutline = Color(0xFF9FB4CE)
val PacketMeshLightOutlineVariant = Color(0xFFDCE5F2)

val PacketMeshDarkBg = Color(0xFF080E1A)
val PacketMeshDarkSurface = Color(0xFF111B2E)
val PacketMeshDarkSurfaceLowest = Color(0xFF060B15)
val PacketMeshDarkSurfaceLow = Color(0xFF0D1627)
val PacketMeshDarkSurfaceContainer = Color(0xFF152236)
val PacketMeshDarkSurfaceHigh = Color(0xFF1C2C44)
val PacketMeshDarkSurfaceHighest = Color(0xFF253754)
val PacketMeshDarkSurfaceVariant = Color(0xFF18273E)
val PacketMeshDarkPrimary = Color(0xFF38BDF8)
val PacketMeshDarkOnPrimary = Color(0xFF002336)
val PacketMeshDarkPrimaryContainer = Color(0xFF0A3958)
val PacketMeshDarkOnPrimaryContainer = Color(0xFFD0EEFF)
val PacketMeshDarkSecondary = Color(0xFF0EA5E9)
val PacketMeshDarkOnSecondary = Color(0xFF002438)
val PacketMeshDarkSecondaryContainer = Color(0xFF0E3452)
val PacketMeshDarkOnSecondaryContainer = Color(0xFFC8E9FF)
val PacketMeshDarkTertiary = Color(0xFF2DD4BF)
val PacketMeshDarkOnTertiary = Color(0xFF002924)
val PacketMeshDarkTertiaryContainer = Color(0xFF0E453F)
val PacketMeshDarkOnTertiaryContainer = Color(0xFFC4FBF2)
val PacketMeshDarkInk = Color(0xFFF8FAFC)
val PacketMeshDarkInkVariant = Color(0xFFCBD5E1)
val PacketMeshDarkOutline = Color(0xFF3B5273)
val PacketMeshDarkOutlineVariant = Color(0xFF22344F)

// Restored original Cyber Slate dark palette: deep slate navy surfaces with emerald, sky blue, and violet hues
val md_theme_dark_background = SlateBackgroundDark
val md_theme_dark_surface = SlateSurfaceDark
val md_theme_dark_surfaceVariant = SlateSurfaceElevatedDark

val md_theme_dark_primary = EmeraldBright
val md_theme_dark_onPrimary = Color(0xFF002114)
val md_theme_dark_secondary = Color(0xFF0EA5E9)
val md_theme_dark_tertiary = Color(0xFF8B5CF6)

val md_theme_dark_onSurface = TextPrimaryDark
val md_theme_dark_onSurfaceVariant = TextSecondaryDark
val md_theme_dark_outline = SlateOutlineDark

// Obsidian Mercury aliases used by legacy surface references
val ObsidianBackground = md_theme_dark_background
val SmokedTitaniumSurface = md_theme_dark_surface
val SmokedTitaniumSurfaceVariant = md_theme_dark_surfaceVariant
val ObsidianCyanAccent = md_theme_dark_primary
val ObsidianSilverAccent = md_theme_dark_secondary
val ObsidianCoralAlert = BlockedRedBright

// Aurora Bubble + Liquid Glass v2 palette tokens
val AuroraBubbleDarkBg = Color(0xFF0A0B10)
val AuroraBubbleDarkSurface = Color(0xFF141522)
val AuroraBubbleDarkSurfaceElevated = Color(0xFF1E1F2E)
val AuroraBubbleDarkSurfaceHighest = Color(0xFF282A3E)
val AuroraBubbleDarkInk = Color(0xFFF4F5FB)
val AuroraBubbleDarkInkSecondary = Color(0xFFB9BDD1)
val AuroraBubbleDarkOutline = Color(0xFF434760)
val AuroraBubbleDarkOutlineVariant = Color(0xFF2B2E3B)

val AuroraBubbleLightBg = Color(0xFFF6F7FC)
val AuroraBubbleLightSurface = Color(0xFFFFFFFF)
val AuroraBubbleLightSurfaceElevated = Color(0xFFEEF0FA)
val AuroraBubbleLightSurfaceHighest = Color(0xFFE3E6F5)
val AuroraBubbleLightInk = Color(0xFF111322)
val AuroraBubbleLightInkSecondary = Color(0xFF4C516D)
val AuroraBubbleLightOutline = Color(0xFF9EA4C0)
val AuroraBubbleLightOutlineVariant = Color(0xFFD6DAE9)

val AuroraMagentaGlow = Color(0xFFE5499B)
val AuroraVioletGlow = Color(0xFF7B5CFF)
val AuroraTealAccent = Color(0xFF2DD4BF)
val AuroraAmberGlow = Color(0xFFFFB547)
val AuroraAmberSoft = Color(0xFFFFD27A)
val AuroraIceCyan = Color(0xFF7CE7FF)
val AuroraPinkDispersion = Color(0xFFFF7AD9)
val AuroraCoralBlocked = Color(0xFFFF6B8A)
val AuroraOrbRingIce = Color(0xFFCFD8FF)
val AuroraRainbowConicStops = listOf(
    Color(0xFFFF3D6E),
    Color(0xFFFFB340),
    Color(0xFFE6E83A),
    Color(0xFF2DE08A),
    Color(0xFF2DB8FF),
    Color(0xFF7B5CFF),
    Color(0xFFFF3D6E)
)

// Quantum Prism palette tokens (Arctic Signal + Deep Purple Indigo spectrum — isolated additive tokens)
val QuantumPrismMidnightInk = Color(0xFF0B1220)
val QuantumPrismDeepIndigo = Color(0xFF0A0A1A)
val QuantumPrismPurpleIndigo = Color(0xFF11102B)
val QuantumPrismDeepVioletIndigo = Color(0xFF20183F)
val QuantumPrismGlacialCyan = Color(0xFF00D4FF)
val QuantumPrismViolet = Color(0xFF8B5CF6)
val QuantumPrismGlacierBlue = Color(0xFF4DA8FF)
val QuantumPrismCoolIce = Color(0xFFE5F2FF)

val QuantumPrismDarkBg = QuantumPrismDeepIndigo
val QuantumPrismDarkSurface = QuantumPrismPurpleIndigo
val QuantumPrismDarkSurfaceLowest = Color(0xFF080716)
val QuantumPrismDarkSurfaceLow = Color(0xFF0E0D24)
val QuantumPrismDarkSurfaceContainer = QuantumPrismPurpleIndigo
val QuantumPrismDarkSurfaceHigh = Color(0xFF181534)
val QuantumPrismDarkSurfaceHighest = QuantumPrismDeepVioletIndigo
val QuantumPrismDarkInk = QuantumPrismCoolIce
val QuantumPrismDarkInkSecondary = Color(0xFFB3BBD9)
val QuantumPrismDarkOutline = Color(0xFF47416F)
val QuantumPrismDarkOutlineVariant = Color(0xFF28234B)

val QuantumPrismLightBg = Color(0xFFF4F3FF)
val QuantumPrismLightSurface = Color(0xFFFFFFFF)
val QuantumPrismLightSurfaceLow = Color(0xFFF7F6FF)
val QuantumPrismLightSurfaceContainer = Color(0xFFEFEDFC)
val QuantumPrismLightSurfaceHigh = Color(0xFFE5E2F8)
val QuantumPrismLightSurfaceHighest = Color(0xFFDAD5F4)
val QuantumPrismLightInk = QuantumPrismMidnightInk
val QuantumPrismLightInkSecondary = Color(0xFF433F66)
val QuantumPrismLightOutline = Color(0xFF8C86B8)
val QuantumPrismLightOutlineVariant = Color(0xFFD2CDF0)
val QuantumPrismLightCyan = Color(0xFF007EA7)
val QuantumPrismLightViolet = Color(0xFF6D28D9)
val QuantumPrismLightGlacierBlue = Color(0xFF1D6FC9)

// Restrained spectral reflection stops (no harsh rainbow sweep)
val QuantumPrismSpectralStops = listOf(
    QuantumPrismGlacialCyan,
    QuantumPrismGlacierBlue,
    QuantumPrismViolet,
    QuantumPrismCoolIce
)
