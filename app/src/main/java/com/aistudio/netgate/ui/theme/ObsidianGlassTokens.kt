package com.aistudio.netgate.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import com.aistudio.netgate.data.model.NetGateThemeStyle
import com.aistudio.netgate.data.model.isFuturisticPalette
import com.aistudio.netgate.data.model.isQuantumPrism

/**
 * Centralized Option 3 "Obsidian Liquid Glass + Theme-Aware Adaptive Glow" visual tokens.
 * Keeps every recessed track, sliding glass pill, specular catch, rim gradient, and chip
 * alpha centralized in the theme layer rather than duplicated across individual screens.
 */
@Immutable
data class ObsidianGlassTokens(
    val isDark: Boolean,
    val isOledBackground: Boolean,
    val accent: Color,
    // Primary segmented track housing
    val trackFill: Color,
    val trackBorder: Color,
    // Active sliding liquid-glass pill inside primary segmented track
    val activePillFillBrush: Brush,
    val activePillRimBrush: Brush,
    val activePillSpecularBrush: Brush,
    val activePillGlowColor: Color,
    val activeContentColor: Color,
    val inactiveContentColor: Color,
    // Secondary subordinate filter chips
    val chipActiveFillBrush: Brush,
    val chipActiveRimBrush: Brush,
    val chipInactiveFill: Color,
    val chipInactiveBorder: Color,
    val chipActiveGlowColor: Color,
    val chipActiveContentColor: Color,
    val chipInactiveContentColor: Color,
    // Badge tokens
    val activeBadgeFill: Color,
    val inactiveBadgeFill: Color
)

/**
 * Resolves the adaptive liquid-glass accent color on every recomposition:
 * - If [overrideAccent] is supplied (e.g. semantic status hue like BlockedRed), returns it
 *   harmonized for glass legibility.
 * - When Material You / Dynamic Color is ON (and the active palette allows wallpaper tinting):
 *   derives the accent from [MaterialTheme.colorScheme.primary], harmonized for dark glass so
 *   wallpaper colors glow crisply instead of looking muddy like raw `primaryContainer`.
 * - When Material You / Dynamic Color is OFF: falls back to NetGate's core non-dynamic brand
 *   accent color for the active theme style (e.g. NetGate Cyan `#38BDF8` on Default / Liquid
 *   Obsidian, Emerald Bright on Cyber Slate).
 */
@Composable
fun resolveGlassAccentColor(overrideAccent: Color? = null): Color {
    val isDark = LocalIsDarkTheme.current
    val dynamicEnabled = LocalDynamicColorEnabled.current
    val rawThemeStyle = LocalRawThemeStyle.current
    val schemePrimary = MaterialTheme.colorScheme.primary

    if (overrideAccent != null) {
        return harmonizeForGlass(overrideAccent, isDark)
    }

    val useDynamic = dynamicEnabled && !rawThemeStyle.isFuturisticPalette
    val rawAccent = if (useDynamic) {
        schemePrimary
    } else {
        coreBrandAccentFor(rawThemeStyle, isDark)
    }
    return harmonizeForGlass(rawAccent, isDark)
}

/**
 * Pure non-dynamic core brand accent for each NetGate theme style.
 * Guarantees Material You OFF never leaks muddy dynamic container tints.
 */
fun coreBrandAccentFor(style: NetGateThemeStyle, isDark: Boolean): Color = when (style) {
    NetGateThemeStyle.NETGATE_DEFAULT -> if (isDark) PacketMeshDarkPrimary else PacketMeshLightPrimary
    NetGateThemeStyle.LIQUID_OBSIDIAN -> if (isDark) LiquidGlassCyan else PacketMeshLightPrimary
    NetGateThemeStyle.CYBER_SLATE -> if (isDark) EmeraldBright else EmeraldPrimary
    NetGateThemeStyle.MATERIAL_3_EXPRESSIVE -> if (isDark) ExpressiveTealDark else ExpressiveTealLight
    NetGateThemeStyle.MATERIAL_YOU_LITE -> if (isDark) YouLiteSageDark else YouLiteSageLight
    NetGateThemeStyle.MIDNIGHT_GLASS -> if (isDark) LiquidGlassCyan else PacketMeshLightPrimary
    NetGateThemeStyle.COSMIC_NEBULA -> if (isDark) DataAccent else DataAccentDeep
    NetGateThemeStyle.AURORA_BUBBLE -> if (isDark) AuroraTealAccent else Color(0xFF0D9488)
    NetGateThemeStyle.QUANTUM_PRISM -> if (isDark) QuantumPrismGlacialCyan else QuantumPrismLightCyan
}

/**
 * Harmonizes an accent color for crisp readability on obsidian dark glass or frosted light glass.
 * On dark glass, lifts overly dim wallpaper primaries gently toward luminous specular white so
 * the rim and inner glow never look muddy or olive-flat.
 */
fun harmonizeForGlass(color: Color, isDark: Boolean): Color {
    val lum = color.luminance()
    return if (isDark) {
        when {
            lum < 0.28f -> lerp(color, Color.White, 0.28f)
            lum < 0.42f -> lerp(color, Color.White, 0.14f)
            lum > 0.86f -> lerp(color, Color(0xFF0A0F14), 0.10f)
            else -> color
        }
    } else {
        when {
            lum > 0.62f -> lerp(color, Color(0xFF0F172A), 0.34f)
            lum > 0.45f -> lerp(color, Color(0xFF0F172A), 0.16f)
            else -> color
        }
    }
}

/**
 * Builds memoized Option 3 Obsidian Liquid Glass tokens adapted for Light, Dark, and pure OLED
 * backgrounds.
 */
@Composable
fun rememberObsidianGlassTokens(
    overrideAccent: Color? = null
): ObsidianGlassTokens {
    val isDark = LocalIsDarkTheme.current
    val rawThemeStyle = LocalRawThemeStyle.current
    val accent = resolveGlassAccentColor(overrideAccent)
    val bgLum = MaterialTheme.colorScheme.background.luminance()
    val isOledBg = isDark && bgLum < 0.015f
    val onSurface = MaterialTheme.colorScheme.onSurface
    val onSurfaceVariant = MaterialTheme.colorScheme.onSurfaceVariant
    val isQuantum = rawThemeStyle.isQuantumPrism
    val secondarySpectralAccent = if (isQuantum && overrideAccent == null) {
        if (isDark) QuantumPrismViolet else QuantumPrismLightViolet
    } else {
        null
    }
    val trackTintOverride = if (isQuantum) {
        if (isDark) QuantumPrismPurpleIndigo.copy(alpha = 0.72f) else QuantumPrismLightSurfaceContainer.copy(alpha = 0.88f)
    } else {
        null
    }

    return remember(isDark, isOledBg, accent, onSurface, onSurfaceVariant, secondarySpectralAccent, trackTintOverride) {
        obsidianGlassTokens(
            accent = accent,
            isDark = isDark,
            isOledBackground = isOledBg,
            lightOnSurface = onSurface,
            lightOnSurfaceVariant = onSurfaceVariant,
            secondarySpectralAccent = secondarySpectralAccent,
            trackTintOverride = trackTintOverride
        )
    }
}

fun obsidianGlassTokens(
    accent: Color,
    isDark: Boolean,
    isOledBackground: Boolean = false,
    lightOnSurface: Color = TextPrimaryLight,
    lightOnSurfaceVariant: Color = TextSecondaryLight,
    secondarySpectralAccent: Color? = null,
    trackTintOverride: Color? = null
): ObsidianGlassTokens {
    // Deep recessed obsidian track (~34–40% alpha dark surface on dark/OLED; cool frosted veil on light)
    val trackFill = trackTintOverride ?: if (isDark) {
        if (isOledBackground) Color(0xFF0D1117).copy(alpha = 0.72f)
        else Color(0xFF070B12).copy(alpha = 0.38f)
    } else {
        Color(0xFFE7EEF6).copy(alpha = 0.78f)
    }
    val isQuantum = secondarySpectralAccent != null
    val trackBorder = when {
        isQuantum && isDark -> QuantumPrismDarkOutlineVariant.copy(alpha = 0.44f)
        isQuantum -> QuantumPrismLightOutlineVariant.copy(alpha = 0.56f)
        isDark -> if (isOledBackground) Color.White.copy(alpha = 0.15f) else Color.White.copy(alpha = 0.11f)
        else -> Color.Black.copy(alpha = 0.09f)
    }

    // Active sliding pill inside primary segmented capsule
    val pillTop = if (isDark) {
        if (isQuantum) {
            lerp(QuantumPrismPurpleIndigo, accent, 0.14f).copy(alpha = 0.90f)
        } else {
            lerp(Color(0xFF1A222E), accent, 0.24f).copy(alpha = 0.78f)
        }
    } else {
        Color.White.copy(alpha = 0.95f)
    }
    val pillBottom = if (isDark) {
        if (isQuantum) {
            lerp(QuantumPrismDeepVioletIndigo, accent, 0.20f).copy(alpha = 0.94f)
        } else {
            lerp(Color(0xFF090D14), secondarySpectralAccent ?: accent, 0.16f).copy(alpha = 0.90f)
        }
    } else {
        lerp(Color(0xFFEAF4FF), accent, 0.12f).copy(alpha = 0.94f)
    }
    val activePillFillBrush = Brush.verticalGradient(colors = listOf(pillTop, pillBottom))

    // Crisp gradient rim (restrained on Quantum Prism so depth and tone lead)
    val rimTop = when {
        isQuantum && isDark -> lerp(accent, QuantumPrismCoolIce, 0.16f).copy(alpha = 0.34f)
        isQuantum -> accent.copy(alpha = 0.30f)
        isDark -> lerp(accent, Color.White, 0.36f).copy(alpha = 0.88f)
        else -> accent.copy(alpha = 0.76f)
    }
    val rimMid = (if (isQuantum) lerp(accent, secondarySpectralAccent ?: accent, 0.28f) else accent).copy(
        alpha = when {
            isQuantum && isDark -> 0.18f
            isQuantum -> 0.15f
            isDark -> 0.56f
            else -> 0.44f
        }
    )
    val rimBottom = when {
        isQuantum && isDark -> lerp(accent, secondarySpectralAccent ?: accent, 0.55f).copy(alpha = 0.28f)
        isQuantum -> lerp(accent, secondarySpectralAccent ?: accent, 0.55f).copy(alpha = 0.19f)
        else -> (secondarySpectralAccent ?: accent).copy(alpha = if (isDark) 0.42f else 0.28f)
    }
    val activePillRimBrush = Brush.verticalGradient(colors = listOf(rimTop, rimMid, rimBottom))

    // Top inner specular light catch / sheen
    val activePillSpecularBrush = Brush.horizontalGradient(
        colors = listOf(
            Color.Transparent,
            lerp(accent, Color.White, if (isDark) 0.55f else 0.75f).copy(
                alpha = when {
                    isQuantum && isDark -> 0.16f
                    isQuantum -> 0.24f
                    isDark -> 0.72f
                    else -> 0.85f
                }
            ),
            Color.Transparent
        )
    )

    val activePillGlowColor = accent.copy(
        alpha = when {
            isQuantum && isDark -> 0.05f
            isQuantum -> 0.035f
            isDark -> 0.32f
            else -> 0.22f
        }
    )
    val activeContentColor = if (isDark) QuantumPrismCoolIce else lightOnSurface
    val inactiveContentColor = if (isDark) QuantumPrismDarkInkSecondary.copy(alpha = 0.82f) else lightOnSurfaceVariant

    // Secondary subordinate filter chips (never raw primaryContainer / secondaryContainer)
    val chipActiveFillBrush = if (isDark) {
        if (isQuantum) {
            Brush.verticalGradient(
                colors = listOf(
                    lerp(QuantumPrismPurpleIndigo, accent, 0.20f).copy(alpha = 0.88f),
                    lerp(QuantumPrismDeepVioletIndigo, accent, 0.26f).copy(alpha = 0.94f)
                )
            )
        } else {
            Brush.verticalGradient(
                colors = listOf(
                    lerp(Color(0xFF17202C), accent, 0.28f).copy(alpha = 0.68f),
                    lerp(Color(0xFF0A0F16), secondarySpectralAccent ?: accent, 0.16f).copy(alpha = 0.80f)
                )
            )
        }
    } else {
        Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.95f),
                lerp(Color(0xFFEBF4FF), accent, 0.14f).copy(alpha = 0.94f)
            )
        )
    }
    val chipActiveRimBrush = Brush.verticalGradient(
        colors = listOf(
            when {
                isQuantum && isDark -> lerp(accent, QuantumPrismCoolIce, 0.14f).copy(alpha = 0.38f)
                isQuantum -> accent.copy(alpha = 0.32f)
                isDark -> lerp(accent, Color.White, 0.28f).copy(alpha = 0.82f)
                else -> accent.copy(alpha = 0.68f)
            },
            when {
                isQuantum && isDark -> lerp(accent, secondarySpectralAccent ?: accent, 0.50f).copy(alpha = 0.26f)
                isQuantum -> lerp(accent, secondarySpectralAccent ?: accent, 0.50f).copy(alpha = 0.18f)
                else -> (secondarySpectralAccent ?: accent).copy(alpha = if (isDark) 0.44f else 0.38f)
            }
        )
    )
    val chipInactiveFill = when {
        isQuantum && isDark -> QuantumPrismPurpleIndigo.copy(alpha = 0.80f)
        isQuantum -> Color.White.copy(alpha = 0.86f)
        isDark -> if (isOledBackground) Color(0xFF12171F).copy(alpha = 0.62f) else Color(0xFF0B1018).copy(alpha = 0.38f)
        else -> Color.White.copy(alpha = 0.66f)
    }
    val chipInactiveBorder = when {
        isQuantum && isDark -> QuantumPrismDarkOutline.copy(alpha = 0.22f)
        isQuantum -> QuantumPrismLightOutlineVariant.copy(alpha = 0.56f)
        isDark -> Color.White.copy(alpha = 0.12f)
        else -> Color.Black.copy(alpha = 0.09f)
    }

    return ObsidianGlassTokens(
        isDark = isDark,
        isOledBackground = isOledBackground,
        accent = accent,
        trackFill = trackFill,
        trackBorder = trackBorder,
        activePillFillBrush = activePillFillBrush,
        activePillRimBrush = activePillRimBrush,
        activePillSpecularBrush = activePillSpecularBrush,
        activePillGlowColor = activePillGlowColor,
        activeContentColor = activeContentColor,
        inactiveContentColor = inactiveContentColor,
        chipActiveFillBrush = chipActiveFillBrush,
        chipActiveRimBrush = chipActiveRimBrush,
        chipInactiveFill = chipInactiveFill,
        chipInactiveBorder = chipInactiveBorder,
        chipActiveGlowColor = accent.copy(
            alpha = when {
                isQuantum && isDark -> 0.045f
                isQuantum -> 0.035f
                isDark -> 0.26f
                else -> 0.16f
            }
        ),
        chipActiveContentColor = if (isDark) Color(0xFFF8FAFC) else lightOnSurface,
        chipInactiveContentColor = if (isDark) Color(0xFF9AA7B8) else lightOnSurfaceVariant,
        activeBadgeFill = accent.copy(alpha = if (isDark) 0.18f else 0.14f),
        inactiveBadgeFill = if (isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.06f)
    )
}
