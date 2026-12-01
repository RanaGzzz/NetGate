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
    NetGateThemeStyle.NEON_AURORA -> if (dark) NeonAuroraDark else NeonAuroraLight
    NetGateThemeStyle.SOLAR_FLARE -> if (dark) SolarFlareDark else SolarFlareLight
    NetGateThemeStyle.QUANTUM_ICE -> if (dark) QuantumIceDark else QuantumIceLight
    else -> if (dark) NeonAuroraDark else NeonAuroraLight
}

private val NeonAuroraDark = darkColorScheme(
    primary = Color(0xFFB794FF),
    onPrimary = Color(0xFF1D0A45),
    primaryContainer = Color(0xFF38206B),
    onPrimaryContainer = Color(0xFFE6D9FF),
    secondary = Color(0xFFFF5CD8),
    onSecondary = Color(0xFF3F0033),
    secondaryContainer = Color(0xFF4F1346),
    onSecondaryContainer = Color(0xFFFFD1F4),
    tertiary = Color(0xFF4DE1FF),
    onTertiary = Color(0xFF00232E),
    tertiaryContainer = Color(0xFF0B3A4A),
    onTertiaryContainer = Color(0xFFC2F3FF),
    error = Color(0xFFFF6B7A),
    onError = Color(0xFF3B0609),
    errorContainer = Color(0xFF5A1822),
    onErrorContainer = Color(0xFFFFD9DD),
    background = Color(0xFF09051A),
    onBackground = Color(0xFFF1EBFF),
    surface = Color(0xFF110A26),
    onSurface = Color(0xFFF1EBFF),
    surfaceVariant = Color(0xFF1C1238),
    onSurfaceVariant = Color(0xFFC3B6E0),
    surfaceContainerLowest = Color(0xFF060312),
    surfaceContainerLow = Color(0xFF110A26),
    surfaceContainer = Color(0xFF1A1135),
    surfaceContainerHigh = Color(0xFF251A48),
    surfaceContainerHighest = Color(0xFF30225A),
    outline = Color(0xFF6E5AA6),
    outlineVariant = Color(0xFF2E2250)
)

private val NeonAuroraLight = lightColorScheme(
    primary = Color(0xFF6A3DF0),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE9DDFF),
    onPrimaryContainer = Color(0xFF260A6B),
    secondary = Color(0xFFC2189D),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFD9F4),
    onSecondaryContainer = Color(0xFF5B0049),
    tertiary = Color(0xFF0A86A6),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFC9F1FF),
    onTertiaryContainer = Color(0xFF00394A),
    error = Color(0xFFDC2626),
    onError = Color.White,
    errorContainer = Color(0xFFFEE2E2),
    onErrorContainer = Color(0xFF991B1B),
    background = Color(0xFFF8F4FF),
    onBackground = Color(0xFF1D1330),
    surface = Color(0xFFFFFBFF),
    onSurface = Color(0xFF1D1330),
    surfaceVariant = Color(0xFFEFE7FB),
    onSurfaceVariant = Color(0xFF51456B),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF6F0FF),
    surfaceContainer = Color(0xFFEFE7FB),
    surfaceContainerHigh = Color(0xFFE7DDF7),
    surfaceContainerHighest = Color(0xFFDFD3F2),
    outline = Color(0xFF857A9B),
    outlineVariant = Color(0xFFD9CFEA)
)

private val SolarFlareDark = darkColorScheme(
    primary = Color(0xFFFFA83D),
    onPrimary = Color(0xFF3A1D00),
    primaryContainer = Color(0xFF5E3300),
    onPrimaryContainer = Color(0xFFFFDDB3),
    secondary = Color(0xFFFF6B63),
    onSecondary = Color(0xFF410004),
    secondaryContainer = Color(0xFF5E1A1A),
    onSecondaryContainer = Color(0xFFFFD6D2),
    tertiary = Color(0xFFFFD66B),
    onTertiary = Color(0xFF3A2C00),
    tertiaryContainer = Color(0xFF584400),
    onTertiaryContainer = Color(0xFFFFEFB8),
    error = Color(0xFFFF6B7A),
    onError = Color(0xFF3B0609),
    errorContainer = Color(0xFF5A1822),
    onErrorContainer = Color(0xFFFFD9DD),
    background = Color(0xFF140A05),
    onBackground = Color(0xFFFFEFE3),
    surface = Color(0xFF1D1008),
    onSurface = Color(0xFFFFEFE3),
    surfaceVariant = Color(0xFF2B180C),
    onSurfaceVariant = Color(0xFFE0C2A8),
    surfaceContainerLowest = Color(0xFF0E0603),
    surfaceContainerLow = Color(0xFF1D1008),
    surfaceContainer = Color(0xFF281609),
    surfaceContainerHigh = Color(0xFF361F0F),
    surfaceContainerHighest = Color(0xFF452917),
    outline = Color(0xFF9C7452),
    outlineVariant = Color(0xFF47301D)
)

private val SolarFlareLight = lightColorScheme(
    primary = Color(0xFFC25E00),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFE0B8),
    onPrimaryContainer = Color(0xFF4A2300),
    secondary = Color(0xFFD13A33),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFDAD6),
    onSecondaryContainer = Color(0xFF5C0A0A),
    tertiary = Color(0xFF8A6A00),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFEDB0),
    onTertiaryContainer = Color(0xFF3E2F00),
    error = Color(0xFFDC2626),
    onError = Color.White,
    errorContainer = Color(0xFFFEE2E2),
    onErrorContainer = Color(0xFF991B1B),
    background = Color(0xFFFFF8F1),
    onBackground = Color(0xFF2A1708),
    surface = Color(0xFFFFFBF7),
    onSurface = Color(0xFF2A1708),
    surfaceVariant = Color(0xFFFBEADB),
    onSurfaceVariant = Color(0xFF65503F),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFFFF3E8),
    surfaceContainer = Color(0xFFFBEADB),
    surfaceContainerHigh = Color(0xFFF4E0CC),
    surfaceContainerHighest = Color(0xFFEDD5BE),
    outline = Color(0xFF9B8670),
    outlineVariant = Color(0xFFE6D3C1)
)

private val QuantumIceDark = darkColorScheme(
    primary = Color(0xFF7DF3FF),
    onPrimary = Color(0xFF00343B),
    primaryContainer = Color(0xFF0B4F5B),
    onPrimaryContainer = Color(0xFFC4F9FF),
    secondary = Color(0xFF5BA8FF),
    onSecondary = Color(0xFF00264D),
    secondaryContainer = Color(0xFF0E3A6B),
    onSecondaryContainer = Color(0xFFD1E6FF),
    tertiary = Color(0xFFB4F5E6),
    onTertiary = Color(0xFF00382F),
    tertiaryContainer = Color(0xFF0D4A3E),
    onTertiaryContainer = Color(0xFFD3FFF3),
    error = Color(0xFFFF6B7A),
    onError = Color(0xFF3B0609),
    errorContainer = Color(0xFF5A1822),
    onErrorContainer = Color(0xFFFFD9DD),
    background = Color(0xFF030E17),
    onBackground = Color(0xFFE6F6FF),
    surface = Color(0xFF07182A),
    onSurface = Color(0xFFE6F6FF),
    surfaceVariant = Color(0xFF0E2840),
    onSurfaceVariant = Color(0xFFA9C8DE),
    surfaceContainerLowest = Color(0xFF020A12),
    surfaceContainerLow = Color(0xFF07182A),
    surfaceContainer = Color(0xFF0C2338),
    surfaceContainerHigh = Color(0xFF133150),
    surfaceContainerHighest = Color(0xFF1B4166),
    outline = Color(0xFF4F7FA6),
    outlineVariant = Color(0xFF1B3B58)
)

private val QuantumIceLight = lightColorScheme(
    primary = Color(0xFF007C95),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFC2F1FF),
    onPrimaryContainer = Color(0xFF00313C),
    secondary = Color(0xFF1B63C9),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD4E5FF),
    onSecondaryContainer = Color(0xFF00255A),
    tertiary = Color(0xFF00816B),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFC0F5E8),
    onTertiaryContainer = Color(0xFF00382F),
    error = Color(0xFFDC2626),
    onError = Color.White,
    errorContainer = Color(0xFFFEE2E2),
    onErrorContainer = Color(0xFF991B1B),
    background = Color(0xFFF0FAFF),
    onBackground = Color(0xFF0A2233),
    surface = Color(0xFFFAFDFF),
    onSurface = Color(0xFF0A2233),
    surfaceVariant = Color(0xFFE2F1FA),
    onSurfaceVariant = Color(0xFF41596A),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFEDF7FD),
    surfaceContainer = Color(0xFFE2F1FA),
    surfaceContainerHigh = Color(0xFFD7EAF6),
    surfaceContainerHighest = Color(0xFFCCE3F1),
    outline = Color(0xFF6F8A9C),
    outlineVariant = Color(0xFFCADDEA)
)
