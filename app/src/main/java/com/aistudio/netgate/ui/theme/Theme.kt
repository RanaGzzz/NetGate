package com.aistudio.netgate.ui.theme

import android.content.ComponentCallbacks
import android.content.res.Configuration
import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.lerp
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.composed
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.aistudio.netgate.data.model.BlurEngineStyle
import com.aistudio.netgate.data.model.NetGateThemeStyle
import com.aistudio.netgate.data.model.VisualPerformancePriority
import com.aistudio.netgate.data.model.behavior
import com.aistudio.netgate.data.model.isAuroraBubble
import com.aistudio.netgate.data.model.isFuturisticPalette
import com.aistudio.netgate.data.model.isQuantumPrism
import com.aistudio.netgate.data.model.ThemeMode
import com.aistudio.netgate.ui.haptics.LocalNetGateHaptics
import com.aistudio.netgate.ui.haptics.NetGateHapticConfig
import com.aistudio.netgate.ui.haptics.rememberNetGateHaptics

val LocalIsDarkTheme = staticCompositionLocalOf { true }
val LocalThemeStyle = staticCompositionLocalOf { NetGateThemeStyle.NETGATE_DEFAULT }
val LocalRawThemeStyle = staticCompositionLocalOf { NetGateThemeStyle.NETGATE_DEFAULT }
val LocalDynamicColorEnabled = staticCompositionLocalOf { true }

private val DarkColorScheme = darkColorScheme(
    primary = EmeraldBright,
    onPrimary = Color(0xFF002114),
    primaryContainer = Color(0xFF064E3B),
    onPrimaryContainer = EmeraldBright,
    secondary = Color(0xFF0EA5E9),
    onSecondary = Color(0xFF002638),
    secondaryContainer = Color(0xFF0C2D42),
    onSecondaryContainer = Color(0xFF0EA5E9),
    tertiary = Color(0xFF8B5CF6),
    onTertiary = Color(0xFF1E103D),
    tertiaryContainer = Color(0xFF2B1C4E),
    onTertiaryContainer = Color(0xFF8B5CF6),
    error = BlockedRedBright,
    onError = Color(0xFF3B0609),
    errorContainer = BlockedRedContainerDark,
    onErrorContainer = BlockedRedBright,
    background = SlateBackgroundDark,
    onBackground = TextPrimaryDark,
    surface = SlateSurfaceDark,
    onSurface = TextPrimaryDark,
    surfaceVariant = SlateSurfaceElevatedDark,
    onSurfaceVariant = TextSecondaryDark,
    surfaceContainerLowest = Color(0xFF070B14),
    surfaceContainerLow = SlateSurfaceDark,
    surfaceContainer = SlateSurfaceElevatedDark,
    surfaceContainerHigh = SlateSurfaceHighestDark,
    surfaceContainerHighest = SlateSurfaceHighestDark,
    outline = SlateOutlineDark,
    outlineVariant = Color(0xFF1E293B)
)

private val LightColorScheme = lightColorScheme(
    primary = EmeraldPrimary,
    onPrimary = Color.White,
    primaryContainer = EmeraldContainerLight,
    onPrimaryContainer = EmeraldDeep,
    secondary = WifiAccentDeep,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE0F2FE),
    onSecondaryContainer = Color(0xFF075985),
    tertiary = DataAccentDeep,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFEDE9FE),
    onTertiaryContainer = Color(0xFF4C1D95),
    error = BlockedRed,
    onError = Color.White,
    errorContainer = BlockedRedContainerLight,
    onErrorContainer = Color(0xFF991B1B),
    background = SlateBackgroundLight,
    onBackground = TextPrimaryLight,
    surface = SlateSurfaceLight,
    onSurface = TextPrimaryLight,
    surfaceVariant = SlateSurfaceElevatedLight,
    onSurfaceVariant = TextSecondaryLight,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF8FAFC),
    surfaceContainer = SlateSurfaceElevatedLight,
    surfaceContainerHigh = SlateSurfaceHighestLight,
    surfaceContainerHighest = SlateSurfaceHighestLight,
    outline = SlateOutlineLight,
    outlineVariant = Color(0xFFE2E8F0)
)

private val PacketMeshDarkColorScheme = darkColorScheme(
    primary = PacketMeshDarkPrimary,
    onPrimary = PacketMeshDarkOnPrimary,
    primaryContainer = PacketMeshDarkPrimaryContainer,
    onPrimaryContainer = PacketMeshDarkOnPrimaryContainer,
    secondary = PacketMeshDarkSecondary,
    onSecondary = PacketMeshDarkOnSecondary,
    secondaryContainer = PacketMeshDarkSecondaryContainer,
    onSecondaryContainer = PacketMeshDarkOnSecondaryContainer,
    tertiary = PacketMeshDarkTertiary,
    onTertiary = PacketMeshDarkOnTertiary,
    tertiaryContainer = PacketMeshDarkTertiaryContainer,
    onTertiaryContainer = PacketMeshDarkOnTertiaryContainer,
    error = BlockedRedBright,
    onError = Color(0xFF3B0609),
    errorContainer = BlockedRedContainerDark,
    onErrorContainer = BlockedRedBright,
    background = PacketMeshDarkBg,
    onBackground = PacketMeshDarkInk,
    surface = PacketMeshDarkSurface,
    onSurface = PacketMeshDarkInk,
    surfaceVariant = PacketMeshDarkSurfaceVariant,
    onSurfaceVariant = PacketMeshDarkInkVariant,
    surfaceContainerLowest = PacketMeshDarkSurfaceLowest,
    surfaceContainerLow = PacketMeshDarkSurfaceLow,
    surfaceContainer = PacketMeshDarkSurfaceContainer,
    surfaceContainerHigh = PacketMeshDarkSurfaceHigh,
    surfaceContainerHighest = PacketMeshDarkSurfaceHighest,
    outline = PacketMeshDarkOutline,
    outlineVariant = PacketMeshDarkOutlineVariant
)

private val PacketMeshLightColorScheme = lightColorScheme(
    primary = PacketMeshLightPrimary,
    onPrimary = Color.White,
    primaryContainer = PacketMeshLightPrimaryContainer,
    onPrimaryContainer = PacketMeshLightOnPrimaryContainer,
    secondary = PacketMeshLightSecondary,
    onSecondary = Color.White,
    secondaryContainer = PacketMeshLightSecondaryContainer,
    onSecondaryContainer = PacketMeshLightOnSecondaryContainer,
    tertiary = PacketMeshLightTertiary,
    onTertiary = Color.White,
    tertiaryContainer = PacketMeshLightTertiaryContainer,
    onTertiaryContainer = PacketMeshLightOnTertiaryContainer,
    error = BlockedRed,
    onError = Color.White,
    errorContainer = BlockedRedContainerLight,
    onErrorContainer = Color(0xFF991B1B),
    background = PacketMeshLightBg,
    onBackground = PacketMeshLightInk,
    surface = PacketMeshLightSurface,
    onSurface = PacketMeshLightInk,
    surfaceVariant = PacketMeshLightSurfaceVariant,
    onSurfaceVariant = PacketMeshLightInkVariant,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = PacketMeshLightSurfaceLow,
    surfaceContainer = PacketMeshLightSurfaceContainer,
    surfaceContainerHigh = PacketMeshLightSurfaceHigh,
    surfaceContainerHighest = PacketMeshLightSurfaceHighest,
    outline = PacketMeshLightOutline,
    outlineVariant = PacketMeshLightOutlineVariant
)

private val LiquidGlassDarkColorScheme = darkColorScheme(
    primary = LiquidGlassCyan,
    onPrimary = Color(0xFF001E2E),
    primaryContainer = LiquidGlassActiveSurface,
    onPrimaryContainer = LiquidGlassSecondaryHighlight,
    secondary = LiquidGlassSecondaryHighlight,
    onSecondary = LiquidGlassActiveSurfaceBottom,
    secondaryContainer = LiquidGlassDarkSurface,
    onSecondaryContainer = LiquidGlassCyan,
    tertiary = LiquidGlassAccentDeep,
    onTertiary = Color(0xFF001E2E),
    tertiaryContainer = LiquidGlassTopLeftSheen,
    onTertiaryContainer = LiquidGlassSecondaryHighlight,
    error = BlockedRedBright,
    onError = Color(0xFF3B0609),
    errorContainer = BlockedRedContainerDark,
    onErrorContainer = BlockedRedBright,
    background = LiquidGlassDarkBg,
    onBackground = LiquidGlassTextPrimary,
    surface = LiquidGlassDarkSurface,
    onSurface = LiquidGlassTextPrimary,
    surfaceVariant = LiquidGlassActiveSurface,
    onSurfaceVariant = LiquidGlassTextSecondary,
    surfaceContainerLowest = LiquidGlassDarkBgBottom,
    surfaceContainerLow = LiquidGlassDarkSurfaceMid,
    surfaceContainer = LiquidGlassDarkSurface,
    surfaceContainerHigh = LiquidGlassActiveSurface,
    outline = LiquidGlassTopLeftSheen,
    outlineVariant = LiquidGlassActiveSurfaceMid
)

private val LiquidGlassLightColorScheme = lightColorScheme(
    primary = Color(0xFF0284C7),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD6EFFF),
    onPrimaryContainer = Color(0xFF073A5C),
    secondary = Color(0xFF0D9488),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFCCFBF1),
    onSecondaryContainer = Color(0xFF134E4A),
    tertiary = Color(0xFF8B5CF6),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFEDE9FE),
    onTertiaryContainer = Color(0xFF4C1D95),
    error = BlockedRed,
    onError = Color.White,
    errorContainer = BlockedRedContainerLight,
    onErrorContainer = Color(0xFF991B1B),
    background = LiquidGlassLightBg,
    onBackground = Color(0xFF0B1528),
    surface = LiquidGlassLightSurface,
    onSurface = Color(0xFF0B1528),
    surfaceVariant = Color(0xFFE1EEFF),
    onSurfaceVariant = Color(0xFF3E526E),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF4F9FF),
    surfaceContainer = Color(0xFFE6F1FE),
    surfaceContainerHigh = Color(0xFFD6E7FC),
    outline = Color(0xFF94B2D6),
    outlineVariant = Color(0xFFC8DCF4)
)

private val ExpressiveDarkColorScheme = darkColorScheme(
    primary = ExpressiveTealDark,
    onPrimary = Color(0xFF002822),
    primaryContainer = Color(0xFF005147),
    onPrimaryContainer = Color(0xFF9EF7E8),
    secondary = ExpressiveCobaltDark,
    onSecondary = Color(0xFF0B2358),
    secondaryContainer = Color(0xFF1D3B82),
    onSecondaryContainer = Color(0xFFD7E3FF),
    tertiary = ExpressiveCoralDark,
    onTertiary = Color(0xFF471204),
    tertiaryContainer = Color(0xFF70240E),
    onTertiaryContainer = Color(0xFFFFDBD1),
    error = BlockedRedBright,
    onError = Color(0xFF3B0609),
    errorContainer = BlockedRedContainerDark,
    onErrorContainer = BlockedRedBright,
    background = ExpressiveDarkBg,
    onBackground = Color(0xFFF5F8FC),
    surface = ExpressiveDarkSurface,
    onSurface = Color(0xFFF5F8FC),
    surfaceVariant = Color(0xFF1E263D),
    onSurfaceVariant = Color(0xFFB4BED6),
    surfaceContainerLowest = Color(0xFF080B14),
    surfaceContainerLow = Color(0xFF121828),
    surfaceContainer = Color(0xFF1A2238),
    surfaceContainerHigh = Color(0xFF252F4D),
    outline = Color(0xFF47557A),
    outlineVariant = Color(0xFF2A3452)
)

private val ExpressiveLightColorScheme = lightColorScheme(
    primary = ExpressiveTealLight,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFA7F3E6),
    onPrimaryContainer = Color(0xFF002620),
    secondary = ExpressiveCobaltLight,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFDCE5FF),
    onSecondaryContainer = Color(0xFF0B2260),
    tertiary = ExpressiveCoralLight,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFDED5),
    onTertiaryContainer = Color(0xFF420D00),
    error = BlockedRed,
    onError = Color.White,
    errorContainer = BlockedRedContainerLight,
    onErrorContainer = Color(0xFF991B1B),
    background = ExpressiveLightBg,
    onBackground = Color(0xFF0F171A),
    surface = Color.White,
    onSurface = Color(0xFF0F171A),
    surfaceVariant = Color(0xFFE3ECEA),
    onSurfaceVariant = Color(0xFF40504E),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF6FAFA),
    surfaceContainer = Color(0xFFE9F2F0),
    surfaceContainerHigh = Color(0xFFDCE9E6),
    outline = Color(0xFF8AA29D),
    outlineVariant = Color(0xFFCFE0DC)
)

private val YouLiteDarkColorScheme = darkColorScheme(
    primary = YouLiteSageDark,
    onPrimary = Color(0xFF0F2B1D),
    primaryContainer = Color(0xFF214533),
    onPrimaryContainer = Color(0xFFD0F2DF),
    secondary = YouLiteMistDark,
    onSecondary = Color(0xFF1E2D3B),
    secondaryContainer = Color(0xFF2E3F4F),
    onSecondaryContainer = Color(0xFFDCE7F2),
    tertiary = YouLiteSandDark,
    onTertiary = Color(0xFF33260E),
    tertiaryContainer = Color(0xFF4A3818),
    onTertiaryContainer = Color(0xFFFCE7BF),
    error = BlockedRedBright,
    onError = Color(0xFF3B0609),
    errorContainer = BlockedRedContainerDark,
    onErrorContainer = BlockedRedBright,
    background = YouLiteDarkBg,
    onBackground = Color(0xFFECF1ED),
    surface = YouLiteDarkSurface,
    onSurface = Color(0xFFECF1ED),
    surfaceVariant = Color(0xFF212824),
    onSurfaceVariant = Color(0xFFA7B4AC),
    surfaceContainerLowest = Color(0xFF0B0E0C),
    surfaceContainerLow = Color(0xFF141916),
    surfaceContainer = Color(0xFF1C231F),
    surfaceContainerHigh = Color(0xFF262F2A),
    outline = Color(0xFF4B5850),
    outlineVariant = Color(0xFF2B352F)
)

private val YouLiteLightColorScheme = lightColorScheme(
    primary = YouLiteSageLight,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD6EFE0),
    onPrimaryContainer = Color(0xFF0E301F),
    secondary = YouLiteMistLight,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFDDE7F0),
    onSecondaryContainer = Color(0xFF1D3042),
    tertiary = YouLiteSandLight,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFF6E7C9),
    onTertiaryContainer = Color(0xFF382707),
    error = BlockedRed,
    onError = Color.White,
    errorContainer = BlockedRedContainerLight,
    onErrorContainer = Color(0xFF991B1B),
    background = YouLiteLightBg,
    onBackground = Color(0xFF161D18),
    surface = Color.White,
    onSurface = Color(0xFF161D18),
    surfaceVariant = Color(0xFFE7EDE8),
    onSurfaceVariant = Color(0xFF4E5B52),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF8FBF8),
    surfaceContainer = Color(0xFFEDF3EE),
    surfaceContainerHigh = Color(0xFFE1EAE2),
    outline = Color(0xFFA4B2A8),
    outlineVariant = Color(0xFFD6E0D8)
)

val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

private fun shapesForStyle(style: NetGateThemeStyle): Shapes {
    return when (style) {
        NetGateThemeStyle.NETGATE_DEFAULT -> Shapes(
            extraSmall = RoundedCornerShape(10.dp),
            small = RoundedCornerShape(14.dp),
            medium = RoundedCornerShape(18.dp),
            large = RoundedCornerShape(22.dp),
            extraLarge = RoundedCornerShape(28.dp)
        )
        NetGateThemeStyle.CYBER_SLATE,
        NetGateThemeStyle.MIDNIGHT_GLASS,
        NetGateThemeStyle.COSMIC_NEBULA -> AppShapes
        NetGateThemeStyle.LIQUID_OBSIDIAN -> Shapes(
            extraSmall = RoundedCornerShape(12.dp),
            small = RoundedCornerShape(16.dp),
            medium = RoundedCornerShape(22.dp),
            large = RoundedCornerShape(26.dp),
            extraLarge = RoundedCornerShape(32.dp)
        )
        NetGateThemeStyle.MATERIAL_3_EXPRESSIVE -> Shapes(
            extraSmall = RoundedCornerShape(12.dp),
            small = RoundedCornerShape(18.dp),
            medium = RoundedCornerShape(24.dp),
            large = RoundedCornerShape(30.dp),
            extraLarge = RoundedCornerShape(36.dp)
        )
        NetGateThemeStyle.MATERIAL_YOU_LITE -> Shapes(
            extraSmall = RoundedCornerShape(8.dp),
            small = RoundedCornerShape(12.dp),
            medium = RoundedCornerShape(16.dp),
            large = RoundedCornerShape(20.dp),
            extraLarge = RoundedCornerShape(26.dp)
        )
        NetGateThemeStyle.AURORA_BUBBLE -> Shapes(
            extraSmall = RoundedCornerShape(12.dp),
            small = RoundedCornerShape(16.dp),
            medium = RoundedCornerShape(22.dp),
            large = RoundedCornerShape(28.dp),
            extraLarge = RoundedCornerShape(30.dp)
        )
        NetGateThemeStyle.QUANTUM_PRISM -> Shapes(
            extraSmall = RoundedCornerShape(10.dp),
            small = RoundedCornerShape(14.dp),
            medium = RoundedCornerShape(20.dp),
            large = RoundedCornerShape(26.dp),
            extraLarge = RoundedCornerShape(30.dp)
        )
    }
}

@Composable
private fun animateColorSchemeCrossFade(
    target: ColorScheme,
    style: NetGateThemeStyle,
    reducedMotion: Boolean = false
): ColorScheme {
    var fromScheme by remember { mutableStateOf(target) }
    var activeTarget by remember { mutableStateOf(target) }
    val progress = remember { Animatable(1f) }

    LaunchedEffect(target, style, reducedMotion) {
        if (colorSchemesEqual(target, activeTarget)) return@LaunchedEffect
        val currentT = progress.value.coerceIn(0f, 1f)
        fromScheme = if (currentT >= 0.999f) activeTarget else lerpColorScheme(fromScheme, activeTarget, currentT)
        activeTarget = target
        if (reducedMotion) {
            progress.snapTo(1f)
        } else {
            progress.snapTo(0f)
            progress.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = if (style == NetGateThemeStyle.MATERIAL_YOU_LITE) Spring.StiffnessMedium else Spring.StiffnessMediumLow
                )
            )
        }
    }

    val t = progress.value.coerceIn(0f, 1f)
    return if (t >= 0.999f || reducedMotion || colorSchemesEqual(fromScheme, activeTarget)) {
        target
    } else {
        lerpColorScheme(fromScheme, activeTarget, t)
    }
}

private fun colorSchemesEqual(a: ColorScheme, b: ColorScheme): Boolean {
    if (a === b) return true
    return a.primary == b.primary &&
        a.onPrimary == b.onPrimary &&
        a.primaryContainer == b.primaryContainer &&
        a.onPrimaryContainer == b.onPrimaryContainer &&
        a.secondary == b.secondary &&
        a.onSecondary == b.onSecondary &&
        a.secondaryContainer == b.secondaryContainer &&
        a.onSecondaryContainer == b.onSecondaryContainer &&
        a.tertiary == b.tertiary &&
        a.onTertiary == b.onTertiary &&
        a.tertiaryContainer == b.tertiaryContainer &&
        a.onTertiaryContainer == b.onTertiaryContainer &&
        a.error == b.error &&
        a.onError == b.onError &&
        a.errorContainer == b.errorContainer &&
        a.onErrorContainer == b.onErrorContainer &&
        a.background == b.background &&
        a.onBackground == b.onBackground &&
        a.surface == b.surface &&
        a.onSurface == b.onSurface &&
        a.surfaceVariant == b.surfaceVariant &&
        a.onSurfaceVariant == b.onSurfaceVariant &&
        a.surfaceContainerLowest == b.surfaceContainerLowest &&
        a.surfaceContainerLow == b.surfaceContainerLow &&
        a.surfaceContainer == b.surfaceContainer &&
        a.surfaceContainerHigh == b.surfaceContainerHigh &&
        a.surfaceContainerHighest == b.surfaceContainerHighest &&
        a.outline == b.outline &&
        a.outlineVariant == b.outlineVariant
}

private fun lerpColorScheme(start: ColorScheme, stop: ColorScheme, fraction: Float): ColorScheme {
    return stop.copy(
        primary = lerp(start.primary, stop.primary, fraction),
        onPrimary = lerp(start.onPrimary, stop.onPrimary, fraction),
        primaryContainer = lerp(start.primaryContainer, stop.primaryContainer, fraction),
        onPrimaryContainer = lerp(start.onPrimaryContainer, stop.onPrimaryContainer, fraction),
        secondary = lerp(start.secondary, stop.secondary, fraction),
        onSecondary = lerp(start.onSecondary, stop.onSecondary, fraction),
        secondaryContainer = lerp(start.secondaryContainer, stop.secondaryContainer, fraction),
        onSecondaryContainer = lerp(start.onSecondaryContainer, stop.onSecondaryContainer, fraction),
        tertiary = lerp(start.tertiary, stop.tertiary, fraction),
        onTertiary = lerp(start.onTertiary, stop.onTertiary, fraction),
        tertiaryContainer = lerp(start.tertiaryContainer, stop.tertiaryContainer, fraction),
        onTertiaryContainer = lerp(start.onTertiaryContainer, stop.onTertiaryContainer, fraction),
        error = lerp(start.error, stop.error, fraction),
        onError = lerp(start.onError, stop.onError, fraction),
        errorContainer = lerp(start.errorContainer, stop.errorContainer, fraction),
        onErrorContainer = lerp(start.onErrorContainer, stop.onErrorContainer, fraction),
        background = lerp(start.background, stop.background, fraction),
        onBackground = lerp(start.onBackground, stop.onBackground, fraction),
        surface = lerp(start.surface, stop.surface, fraction),
        onSurface = lerp(start.onSurface, stop.onSurface, fraction),
        surfaceVariant = lerp(start.surfaceVariant, stop.surfaceVariant, fraction),
        onSurfaceVariant = lerp(start.onSurfaceVariant, stop.onSurfaceVariant, fraction),
        surfaceContainerLowest = lerp(start.surfaceContainerLowest, stop.surfaceContainerLowest, fraction),
        surfaceContainerLow = lerp(start.surfaceContainerLow, stop.surfaceContainerLow, fraction),
        surfaceContainer = lerp(start.surfaceContainer, stop.surfaceContainer, fraction),
        surfaceContainerHigh = lerp(start.surfaceContainerHigh, stop.surfaceContainerHigh, fraction),
        surfaceContainerHighest = lerp(start.surfaceContainerHighest, stop.surfaceContainerHighest, fraction),
        outline = lerp(start.outline, stop.outline, fraction),
        outlineVariant = lerp(start.outlineVariant, stop.outlineVariant, fraction)
    )
}

@Composable
fun NetGateTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    themeStyle: NetGateThemeStyle = NetGateThemeStyle.NETGATE_DEFAULT,
    dynamicColor: Boolean = true,
    blurEngineStyle: BlurEngineStyle = BlurEngineStyle.LIQUID_GLASS,
    blurIntensity: Float = 1.0f,
    blurAnimationEnabled: Boolean = true,
    visualPerformancePriority: VisualPerformancePriority = VisualPerformancePriority.BALANCED,
    recommendedPerformancePriority: VisualPerformancePriority? = null,
    lowPowerMode: Boolean = false,
    hapticConfig: NetGateHapticConfig = NetGateHapticConfig(),
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val liveNightModeBits = remember {
        mutableIntStateOf(configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK)
    }
    LaunchedEffect(configuration.uiMode) {
        val configBits = configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
        if (configBits != liveNightModeBits.intValue) {
            liveNightModeBits.intValue = configBits
        }
    }

    DisposableEffect(context.applicationContext) {
        val appContext = context.applicationContext
        val callbacks = object : ComponentCallbacks {
            override fun onConfigurationChanged(newConfig: Configuration) {
                val nextBits = newConfig.uiMode and Configuration.UI_MODE_NIGHT_MASK
                if (nextBits != liveNightModeBits.intValue) {
                    liveNightModeBits.intValue = nextBits
                }
            }

            override fun onLowMemory() = Unit
        }
        appContext.registerComponentCallbacks(callbacks)
        onDispose {
            runCatching { appContext.unregisterComponentCallbacks(callbacks) }
        }
    }

    val composeSystemDark = isSystemInDarkTheme()
    val systemDark = when (liveNightModeBits.intValue) {
        Configuration.UI_MODE_NIGHT_YES -> true
        Configuration.UI_MODE_NIGHT_NO -> false
        else -> composeSystemDark
    }

    val darkTheme = when (themeMode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val dynamicPalette = remember(context, dynamicColor, darkTheme) {
        if (dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        } else {
            null
        }
    }

    val targetColorScheme = remember(themeStyle, darkTheme, dynamicPalette) {
        when (themeStyle) {
            NetGateThemeStyle.LIQUID_OBSIDIAN -> {
                val base = if (darkTheme) LiquidGlassDarkColorScheme else LiquidGlassLightColorScheme
                if (dynamicPalette != null) {
                    base.copy(
                        primary = dynamicPalette.primary,
                        onPrimary = dynamicPalette.onPrimary,
                        primaryContainer = dynamicPalette.primaryContainer,
                        onPrimaryContainer = dynamicPalette.onPrimaryContainer,
                        secondary = dynamicPalette.secondary,
                        onSecondary = dynamicPalette.onSecondary,
                        secondaryContainer = dynamicPalette.secondaryContainer,
                        onSecondaryContainer = dynamicPalette.onSecondaryContainer,
                        tertiary = dynamicPalette.tertiary,
                        onTertiary = dynamicPalette.onTertiary,
                        tertiaryContainer = dynamicPalette.tertiaryContainer,
                        onTertiaryContainer = dynamicPalette.onTertiaryContainer
                    )
                } else {
                    base
                }
            }
            NetGateThemeStyle.MATERIAL_3_EXPRESSIVE -> {
                dynamicPalette ?: if (darkTheme) ExpressiveDarkColorScheme else ExpressiveLightColorScheme
            }
            NetGateThemeStyle.MATERIAL_YOU_LITE -> {
                dynamicPalette ?: if (darkTheme) YouLiteDarkColorScheme else YouLiteLightColorScheme
            }
            NetGateThemeStyle.NETGATE_DEFAULT -> {
                val base = if (darkTheme) PacketMeshDarkColorScheme else PacketMeshLightColorScheme
                if (dynamicPalette != null) {
                    base.copy(
                        primary = dynamicPalette.primary,
                        onPrimary = dynamicPalette.onPrimary,
                        primaryContainer = dynamicPalette.primaryContainer,
                        onPrimaryContainer = dynamicPalette.onPrimaryContainer,
                        secondary = dynamicPalette.secondary,
                        onSecondary = dynamicPalette.onSecondary,
                        secondaryContainer = dynamicPalette.secondaryContainer,
                        onSecondaryContainer = dynamicPalette.onSecondaryContainer,
                        tertiary = dynamicPalette.tertiary,
                        onTertiary = dynamicPalette.onTertiary,
                        tertiaryContainer = dynamicPalette.tertiaryContainer,
                        onTertiaryContainer = dynamicPalette.onTertiaryContainer
                    )
                } else {
                    base
                }
            }
            NetGateThemeStyle.CYBER_SLATE -> {
                dynamicPalette ?: if (darkTheme) CyberSlateDarkColorScheme else LightColorScheme
            }
            // Futuristic palettes keep their own colours (wallpaper colour does not recolour them).
            NetGateThemeStyle.MIDNIGHT_GLASS,
            NetGateThemeStyle.COSMIC_NEBULA,
            NetGateThemeStyle.AURORA_BUBBLE,
            NetGateThemeStyle.QUANTUM_PRISM -> futuristicColorScheme(themeStyle, darkTheme)
        }
    }

    val reduceTransparencyState = rememberReduceTransparencyState()
    val reduceTransparency by reduceTransparencyState
    val rootMotionActiveState = rememberMotionActive(true)
    val deviceRecommendedPriority = recommendedPerformancePriority ?: remember(context) {
        assessDeviceVisualPerformancePriority(context)
    }
    val effectivePriority = resolveEffectivePerformancePriority(
        savedPriority = visualPerformancePriority,
        reduceTransparency = reduceTransparency,
        blurSupported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S,
        recommendedPriority = deviceRecommendedPriority
    )
    val systemRemoveAnimations = remember(context) { isSystemRemoveAnimationsEnabled(context) }
    val isReducedMotion = !blurAnimationEnabled || systemRemoveAnimations
    val animationPolicy = animationPolicyFor(
        priority = effectivePriority,
        reducedMotion = isReducedMotion,
        motionActive = rootMotionActiveState.value
    )

    // Futuristic palettes behave exactly like Cyber Slate; only the colours differ.
    val behaviorStyle = themeStyle.behavior
    val animatedColorScheme = animateColorSchemeCrossFade(targetColorScheme, behaviorStyle, isReducedMotion)
    val liquidActive = liquidGlassActive(behaviorStyle, blurEngineStyle) &&
        effectivePriority.allowRefraction &&
        !reduceTransparency
    val motionSpec = ExpressiveMotionSpec(
        themeStyle = behaviorStyle,
        blurStyle = blurEngineStyle,
        enableRefractionShader = liquidActive,
        enablePrismEdges = liquidActive && effectivePriority.allowChromaticBorder,
        enableCornerGlints = liquidActive && effectivePriority.allowChromaticBorder,
        enableLiquidTouchPhysics = !isReducedMotion &&
            (behaviorStyle == NetGateThemeStyle.LIQUID_OBSIDIAN ||
                behaviorStyle == NetGateThemeStyle.MATERIAL_3_EXPRESSIVE)
    )

    val netGateHaptics = rememberNetGateHaptics(hapticConfig)

    CompositionLocalProvider(
        LocalIsDarkTheme provides darkTheme,
        LocalThemeStyle provides behaviorStyle,
        LocalRawThemeStyle provides themeStyle,
        LocalDynamicColorEnabled provides (dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S),
        LocalExpressiveMotion provides motionSpec,
        LocalPerformanceMode provides false,
        LocalVisualPerformancePriority provides visualPerformancePriority,
        LocalEffectivePerformancePriority provides effectivePriority,
        LocalReducedMotion provides isReducedMotion,
        LocalReduceTransparencyState provides reduceTransparencyState,
        LocalMotionActiveState provides rootMotionActiveState,
        LocalAnimationPolicy provides animationPolicy,
        LocalSystemRemoveAnimations provides systemRemoveAnimations,
        LocalNetGateHaptics provides netGateHaptics,
        LocalBlurEngineConfig provides BlurEngineConfig(
            style = blurEngineStyle,
            intensity = blurIntensity.coerceIn(0.4f, 1.5f),
            animateMotion = blurAnimationEnabled,
            themeStyle = behaviorStyle,
            useDynamicColor = dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                !themeStyle.isFuturisticPalette,
            performancePriority = effectivePriority
        )
    ) {
        MaterialTheme(
            colorScheme = animatedColorScheme,
            typography = when {
                themeStyle.isAuroraBubble -> AuroraBubbleTypography
                themeStyle.isQuantumPrism -> QuantumPrismTypography
                else -> AppTypography
            },
            shapes = shapesForStyle(themeStyle),
            content = content
        )
    }
}

// Restored original Cyber Slate dark color scheme: deep slate navy surfaces with emerald, sky blue, and violet hues
val CyberSlateDarkColorScheme = darkColorScheme(
    primary = EmeraldBright,
    onPrimary = Color(0xFF002114),
    primaryContainer = Color(0xFF064E3B),
    onPrimaryContainer = EmeraldBright,
    secondary = Color(0xFF0EA5E9),
    onSecondary = Color(0xFF002638),
    secondaryContainer = Color(0xFF0C2D42),
    onSecondaryContainer = Color(0xFF0EA5E9),
    tertiary = Color(0xFF8B5CF6),
    onTertiary = Color(0xFF1E103D),
    tertiaryContainer = Color(0xFF2B1C4E),
    onTertiaryContainer = Color(0xFF8B5CF6),
    error = BlockedRedBright,
    onError = Color(0xFF3B0609),
    errorContainer = BlockedRedContainerDark,
    onErrorContainer = BlockedRedBright,
    background = SlateBackgroundDark,
    onBackground = TextPrimaryDark,
    surface = SlateSurfaceDark,
    onSurface = TextPrimaryDark,
    surfaceVariant = SlateSurfaceElevatedDark,
    onSurfaceVariant = TextSecondaryDark,
    surfaceContainerLowest = Color(0xFF070B14),
    surfaceContainerLow = SlateSurfaceDark,
    surfaceContainer = SlateSurfaceElevatedDark,
    surfaceContainerHigh = SlateSurfaceHighestDark,
    surfaceContainerHighest = SlateSurfaceHighestDark,
    outline = SlateOutlineDark,
    outlineVariant = Color(0xFF1E293B)
)

@Composable
fun NetGateTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    NetGateTheme(
        themeMode = if (darkTheme) ThemeMode.DARK else ThemeMode.LIGHT,
        themeStyle = NetGateThemeStyle.NETGATE_DEFAULT,
        dynamicColor = false,
        content = content
    )
}

fun Modifier.glassCard(
    hazeState: Any? = null,
    shape: androidx.compose.ui.graphics.Shape = androidx.compose.foundation.shape.RoundedCornerShape(24.dp),
    backgroundColor: androidx.compose.ui.graphics.Color = androidx.compose.ui.graphics.Color.Unspecified,
    borderColor: androidx.compose.ui.graphics.Color = androidx.compose.ui.graphics.Color.Unspecified,
    blurRadius: androidx.compose.ui.unit.Dp = 16.dp,
    showGlow: Boolean = false
): Modifier = this.composed {
    val effectiveBgColor = if (backgroundColor == androidx.compose.ui.graphics.Color.Unspecified) {
        androidx.compose.material3.MaterialTheme.colorScheme.surface
    } else {
        backgroundColor
    }
    val effectiveOutlineColor = if (borderColor == androidx.compose.ui.graphics.Color.Unspecified) {
        androidx.compose.material3.MaterialTheme.colorScheme.outline
    } else {
        borderColor
    }
    this
        .background(color = effectiveBgColor.copy(alpha = 0.70f), shape = shape)
        .border(
            width = 1.dp,
            brush = androidx.compose.ui.graphics.Brush.verticalGradient(
                colors = listOf(
                    androidx.compose.ui.graphics.Color.White.copy(alpha = 0.22f),
                    androidx.compose.ui.graphics.Color.Transparent,
                    androidx.compose.ui.graphics.Color.White.copy(alpha = 0.03f)
                )
            ),
            shape = shape
        )
        .then(
            if (showGlow) Modifier.border(width = 1.5.dp, color = androidx.compose.material3.MaterialTheme.colorScheme.primary.copy(alpha = 0.4f), shape = shape)
            else Modifier.border(width = 1.dp, color = effectiveOutlineColor.copy(alpha = 0.15f), shape = shape)
        )
}
