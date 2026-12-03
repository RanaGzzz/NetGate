package com.aistudio.netgate.ui.theme

import androidx.compose.ui.graphics.Color

// Core brand & technical palette
val EmeraldPrimary = Color(0xFF10B981)
val EmeraldBright = Color(0xFF34D399)
val EmeraldDeep = Color(0xFF065F46)
val EmeraldContainerDark = Color(0xFF063B2B)
val EmeraldContainerLight = Color(0xFFD1FAE5)

val SlateBackgroundDark = Color(0xFF0B1120)
val SlateSurfaceDark = Color(0xFF111827)
val SlateSurfaceElevatedDark = Color(0xFF1E293B)
val SlateSurfaceHighestDark = Color(0xFF273449)
val SlateOutlineDark = Color(0xFF334155)
val TextPrimaryDark = Color(0xFFF8FAFC)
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

// Cyber Slate dark palette: obsidian dark surfaces with emerald green, emerald dark, and red hues
val md_theme_dark_background = Color(0xFF050507)
val md_theme_dark_surface = Color(0xFF141416)
val md_theme_dark_surfaceVariant = Color(0xFF1F1F21)

val md_theme_dark_primary = EmeraldBright
val md_theme_dark_onPrimary = Color(0xFF002114)
val md_theme_dark_secondary = EmeraldDeep
val md_theme_dark_tertiary = BlockedRedBright

val md_theme_dark_onSurface = Color(0xFFF1F5F9)
val md_theme_dark_onSurfaceVariant = Color(0xFF94A3B8)
val md_theme_dark_outline = Color(0xFF475569)

// Obsidian Mercury aliases used by the liquid-glass surfaces
val ObsidianBackground = md_theme_dark_background
val SmokedTitaniumSurface = md_theme_dark_surface
val SmokedTitaniumSurfaceVariant = md_theme_dark_surfaceVariant
val ObsidianCyanAccent = md_theme_dark_primary
val ObsidianSilverAccent = EmeraldDeep
val ObsidianCoralAlert = BlockedRedBright
