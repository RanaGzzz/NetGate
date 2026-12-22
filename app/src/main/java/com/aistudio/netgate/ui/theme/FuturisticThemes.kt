package com.aistudio.netgate.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import com.aistudio.netgate.data.model.NetGateThemeStyle

/**
 * Colour schemes of the futuristic themes. They are separate palettes: Cyber Slate's own
 * accents and colours are not touched. Dynamic (wallpaper) colour does not recolour them.
 */
internal fun futuristicColorScheme(style: NetGateThemeStyle, dark: Boolean): ColorScheme = when (style) {
    NetGateThemeStyle.MIDNIGHT_GLASS -> if (dark) MidnightGlassDark else MidnightGlassLight
    NetGateThemeStyle.COSMIC_NEBULA -> if (dark) CosmicNebulaDark else CosmicNebulaLight
    NetGateThemeStyle.AURORA_BUBBLE -> if (dark) AuroraBubbleDark else AuroraBubbleLight
    else -> if (dark) MidnightGlassDark else MidnightGlassLight
}

val MidnightGlassDark = darkColorScheme(
    primary = Color(0xFF38BDF8),
    onPrimary = Color(0xFF00354A),
    primaryContainer = Color(0xFF074868),
    onPrimaryContainer = Color(0xFFCBEBFF),
    secondary = Color(0xFF7CC4FA),
    onSecondary = Color(0xFF003353),
    secondaryContainer = Color(0xFF133F60),
    onSecondaryContainer = Color(0xFFCEEAFF),
    tertiary = Color(0xFF5EEAD4),
    onTertiary = Color(0xFF003730),
    tertiaryContainer = Color(0xFF0F4E44),
    onTertiaryContainer = Color(0xFFBAFBF0),
    error = Color(0xFFFF6B7A),
    onError = Color(0xFF3B0609),
    errorContainer = Color(0xFF5A1822),
    onErrorContainer = Color(0xFFFFD9DD),
    background = Color(0xFF0A111A),
    onBackground = Color(0xFFF8FAFC),
    surface = Color(0xFF131F2E),
    onSurface = Color(0xFFF8FAFC),
    surfaceVariant = Color(0xFF18273A),
    onSurfaceVariant = Color(0xFFCBD5E1),
    surfaceContainerLowest = Color(0xFF060B12),
    surfaceContainerLow = Color(0xFF0E1724),
    surfaceContainer = Color(0xFF131F2E),
    surfaceContainerHigh = Color(0xFF18273A),
    surfaceContainerHighest = Color(0xFF22344D),
    outline = Color(0xFF4A627E),
    outlineVariant = Color(0xFF24364D)
)

val MidnightGlassLight = lightColorScheme(
    primary = Color(0xFF0284C7),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD3EEFF),
    onPrimaryContainer = Color(0xFF00354E),
    secondary = Color(0xFF026AA2),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFCEEAFF),
    onSecondaryContainer = Color(0xFF003353),
    tertiary = Color(0xFF0D9488),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFCCFBF1),
    onTertiaryContainer = Color(0xFF003730),
    error = Color(0xFFDC2626),
    onError = Color.White,
    errorContainer = Color(0xFFFEE2E2),
    onErrorContainer = Color(0xFF991B1B),
    background = Color(0xFFF1F6FC),
    onBackground = Color(0xFF0A1420),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF0A1420),
    surfaceVariant = Color(0xFFE2ECF7),
    onSurfaceVariant = Color(0xFF3E5166),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF4F8FD),
    surfaceContainer = Color(0xFFEAF1F9),
    surfaceContainerHigh = Color(0xFFE0EBF5),
    surfaceContainerHighest = Color(0xFFD6E3F0),
    outline = Color(0xFF88A0B8),
    outlineVariant = Color(0xFFC5D7E8)
)

val CosmicNebulaDark = darkColorScheme(
    primary = Color(0xFF38BDF8),
    onPrimary = Color(0xFF00354A),
    primaryContainer = Color(0xFF0A3B58),
    onPrimaryContainer = Color(0xFFC6EBFF),
    secondary = Color(0xFF7C3AED),
    onSecondary = Color(0xFF23005A),
    secondaryContainer = Color(0xFF40137F),
    onSecondaryContainer = Color(0xFFEEDEFF),
    tertiary = Color(0xFFA78BFA),
    onTertiary = Color(0xFF270E63),
    tertiaryContainer = Color(0xFF432884),
    onTertiaryContainer = Color(0xFFEDDEFF),
    error = Color(0xFFFF6B7A),
    onError = Color(0xFF3B0609),
    errorContainer = Color(0xFF5A1822),
    onErrorContainer = Color(0xFFFFD9DD),
    background = Color(0xFF0B0A16),
    onBackground = Color(0xFFF8FAFC),
    surface = Color(0xFF161626),
    onSurface = Color(0xFFF8FAFC),
    surfaceVariant = Color(0xFF1E1D33),
    onSurfaceVariant = Color(0xFFD1D5DB),
    surfaceContainerLowest = Color(0xFF06050E),
    surfaceContainerLow = Color(0xFF100F1E),
    surfaceContainer = Color(0xFF161626),
    surfaceContainerHigh = Color(0xFF1E1D33),
    surfaceContainerHighest = Color(0xFF2A2946),
    outline = Color(0xFF675B88),
    outlineVariant = Color(0xFF2C2849)
)

val CosmicNebulaLight = lightColorScheme(
    primary = Color(0xFF0284C7),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD3EEFF),
    onPrimaryContainer = Color(0xFF00354E),
    secondary = Color(0xFF6D28D9),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFEDE0FF),
    onSecondaryContainer = Color(0xFF320078),
    tertiary = Color(0xFF7C3AED),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFF0E5FF),
    onTertiaryContainer = Color(0xFF3A0088),
    error = Color(0xFFDC2626),
    onError = Color.White,
    errorContainer = Color(0xFFFEE2E2),
    onErrorContainer = Color(0xFF991B1B),
    background = Color(0xFFF7F5FE),
    onBackground = Color(0xFF161224),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF161224),
    surfaceVariant = Color(0xFFEDE8FA),
    onSurfaceVariant = Color(0xFF4A445C),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF9F7FF),
    surfaceContainer = Color(0xFFF2EEFB),
    surfaceContainerHigh = Color(0xFFE9E3F5),
    surfaceContainerHighest = Color(0xFFDFD8EE),
    outline = Color(0xFF857E99),
    outlineVariant = Color(0xFFD4CCE6)
)

val AuroraBubbleDark = darkColorScheme(
    primary = AuroraTealAccent,
    onPrimary = Color(0xFF002621),
    primaryContainer = Color(0xFF11333A),
    onPrimaryContainer = Color(0xFFB5FFF4),
    secondary = AuroraVioletGlow,
    onSecondary = Color(0xFFF4F5FB),
    secondaryContainer = Color(0xFF28224A),
    onSecondaryContainer = Color(0xFFE1DAFF),
    tertiary = AuroraMagentaGlow,
    onTertiary = Color(0xFFFFF5FA),
    tertiaryContainer = Color(0xFF3F1B36),
    onTertiaryContainer = Color(0xFFFFD6EC),
    error = AuroraCoralBlocked,
    onError = Color(0xFF3E0514),
    errorContainer = Color(0xFF4C1726),
    onErrorContainer = Color(0xFFFFD8E2),
    background = AuroraBubbleDarkBg,
    onBackground = AuroraBubbleDarkInk,
    surface = AuroraBubbleDarkSurface,
    onSurface = AuroraBubbleDarkInk,
    surfaceVariant = AuroraBubbleDarkSurfaceElevated,
    onSurfaceVariant = AuroraBubbleDarkInkSecondary,
    surfaceContainerLowest = Color(0xFF07080C),
    surfaceContainerLow = Color(0xFF10111B),
    surfaceContainer = AuroraBubbleDarkSurfaceElevated,
    surfaceContainerHigh = AuroraBubbleDarkSurfaceHighest,
    surfaceContainerHighest = Color(0xFF32354D),
    outline = AuroraBubbleDarkOutline,
    outlineVariant = AuroraBubbleDarkOutlineVariant
)

val AuroraBubbleLight = lightColorScheme(
    primary = Color(0xFF0D9488),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFCCFBF1),
    onPrimaryContainer = Color(0xFF003831),
    secondary = Color(0xFF6242F5),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE8E2FF),
    onSecondaryContainer = Color(0xFF240F73),
    tertiary = Color(0xFFC8287C),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFD9EB),
    onTertiaryContainer = Color(0xFF54052E),
    error = Color(0xFFD92D58),
    onError = Color.White,
    errorContainer = Color(0xFFFFE0E8),
    onErrorContainer = Color(0xFF7A0C27),
    background = AuroraBubbleLightBg,
    onBackground = AuroraBubbleLightInk,
    surface = AuroraBubbleLightSurface,
    onSurface = AuroraBubbleLightInk,
    surfaceVariant = AuroraBubbleLightSurfaceElevated,
    onSurfaceVariant = AuroraBubbleLightInkSecondary,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF8F9FE),
    surfaceContainer = AuroraBubbleLightSurfaceElevated,
    surfaceContainerHigh = Color(0xFFE8EAF6),
    surfaceContainerHighest = AuroraBubbleLightSurfaceHighest,
    outline = AuroraBubbleLightOutline,
    outlineVariant = AuroraBubbleLightOutlineVariant
)
