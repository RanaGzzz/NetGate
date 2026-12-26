package com.aistudio.netgate.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SheetState
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.aistudio.netgate.data.model.AppDestination
import com.aistudio.netgate.data.model.BackgroundAnimationStyle
import com.aistudio.netgate.data.model.BlurEngineStyle
import com.aistudio.netgate.data.model.NetGateThemeStyle
import com.aistudio.netgate.data.model.isAuroraBubble
import com.aistudio.netgate.data.model.isFuturisticGlass
import com.aistudio.netgate.data.model.isQuantumPrism
import com.aistudio.netgate.data.model.VisualPerformancePriority
import com.aistudio.netgate.ui.theme.LocalQuantumPrismSection
import com.aistudio.netgate.ui.theme.QuantumPrismCoolIce
import com.aistudio.netgate.ui.theme.QuantumPrismDeepIndigo
import com.aistudio.netgate.ui.theme.QuantumPrismGlacialCyan
import com.aistudio.netgate.ui.theme.QuantumPrismGlacierBlue
import com.aistudio.netgate.ui.theme.QuantumPrismLightCyan
import com.aistudio.netgate.ui.theme.QuantumPrismLightGlacierBlue
import com.aistudio.netgate.ui.theme.QuantumPrismLightViolet
import com.aistudio.netgate.ui.theme.QuantumPrismMidnightInk
import com.aistudio.netgate.ui.theme.QuantumPrismSection
import com.aistudio.netgate.ui.theme.QuantumPrismSurfaceLevel
import com.aistudio.netgate.ui.theme.QuantumPrismViolet
import com.aistudio.netgate.ui.theme.resolveQuantumPrismSection
import com.aistudio.netgate.ui.theme.resolveQuantumPrismSurfaceColors
import com.aistudio.netgate.ui.theme.AuroraMagentaGlow
import com.aistudio.netgate.ui.theme.AuroraTealAccent
import com.aistudio.netgate.ui.theme.AuroraVioletGlow
import com.aistudio.netgate.ui.theme.GlassBackdrop
import com.aistudio.netgate.ui.theme.auroraGlassDispersion
import com.aistudio.netgate.ui.theme.BlurEngine.blurEngineBackdrop
import com.aistudio.netgate.ui.theme.BlurEngine.expressiveLiquidTouch
import com.aistudio.netgate.ui.theme.liquidGlassActive
import com.aistudio.netgate.ui.theme.isBlurAllowedForTheme
import com.aistudio.netgate.ui.theme.BlurEngine.frostedChromaticEdge
import com.aistudio.netgate.ui.theme.LiquidGlassAccentDeep
import com.aistudio.netgate.ui.theme.LiquidGlassActiveGlowPrimary
import com.aistudio.netgate.ui.theme.LiquidGlassActiveGlowSecondary
import com.aistudio.netgate.ui.theme.LiquidGlassActiveSurface
import com.aistudio.netgate.ui.theme.LiquidGlassActiveSurfaceBottom
import com.aistudio.netgate.ui.theme.LiquidGlassActiveSurfaceMid
import com.aistudio.netgate.ui.theme.LiquidGlassAqua
import com.aistudio.netgate.ui.theme.LiquidGlassCyan
import com.aistudio.netgate.ui.theme.LiquidGlassDarkBg
import com.aistudio.netgate.ui.theme.LiquidGlassDarkBgBottom
import com.aistudio.netgate.ui.theme.LiquidGlassDarkBgTop
import com.aistudio.netgate.ui.theme.LiquidGlassDarkSurface
import com.aistudio.netgate.ui.theme.LiquidGlassDarkSurfaceMid
import com.aistudio.netgate.ui.theme.LiquidGlassPrismStops
import com.aistudio.netgate.ui.theme.LiquidGlassSecondaryHighlight
import com.aistudio.netgate.ui.theme.LiquidGlassTextSecondary
import com.aistudio.netgate.ui.theme.LiquidGlassTopLeftSheen
import com.aistudio.netgate.ui.theme.LocalBackdropLiquidState
import com.aistudio.netgate.ui.theme.LocalBlurEngineConfig
import com.aistudio.netgate.ui.theme.LocalDynamicColorEnabled
import com.aistudio.netgate.ui.theme.LocalEffectivePerformancePriority
import com.aistudio.netgate.ui.theme.LocalExpressiveMotion
import com.aistudio.netgate.ui.theme.LocalIsDarkTheme
import com.aistudio.netgate.ui.theme.LocalOverlayLiquidState
import com.aistudio.netgate.ui.theme.LocalPerformanceMode
import com.aistudio.netgate.ui.theme.LocalReducedMotion
import com.aistudio.netgate.ui.theme.LocalThemeStyle
import com.aistudio.netgate.ui.theme.LocalRawThemeStyle
import com.aistudio.netgate.ui.theme.MotionTokens
import com.aistudio.netgate.ui.theme.glassGlow
import com.aistudio.netgate.ui.theme.glassTokensFor
import com.aistudio.netgate.ui.theme.liquidFrostDp
import com.aistudio.netgate.ui.theme.liquidGlassActive
import com.aistudio.netgate.ui.visual.engine.BlurPerformanceController
import com.aistudio.netgate.ui.visual.engine.glassCaptureRoot
import com.aistudio.netgate.ui.visual.engine.glassMaterialSignature
import com.aistudio.netgate.ui.visual.engine.LocalNativeBackdropBlurHolder
import com.aistudio.netgate.ui.visual.engine.LocalNativeBackdropLayer
import com.aistudio.netgate.ui.visual.engine.LocalNativeBackdropOrigin
import com.aistudio.netgate.ui.visual.engine.LocalNativeContentLayer
import com.aistudio.netgate.ui.visual.engine.LocalNativeContentOrigin
import com.aistudio.netgate.ui.visual.diagnostics.VisualBlurBackend
import com.aistudio.netgate.ui.visual.diagnostics.VisualBlurDiagnostics
import com.aistudio.netgate.ui.visual.diagnostics.VisualBlurDiagnosticsRegistry
import com.aistudio.netgate.ui.visual.diagnostics.VisualBlurSurfaceType
import com.aistudio.netgate.ui.visual.diagnostics.visualBlurFallbackReason
import com.aistudio.netgate.ui.visual.engine.NativeBackdropBlurHolder
import com.aistudio.netgate.ui.visual.engine.nativeBackdropBlur
import com.aistudio.netgate.ui.visual.engine.nativeBackdropSourceModifier
import com.aistudio.netgate.ui.visual.engine.rememberBackdropCapture
import com.aistudio.netgate.ui.visual.engine.rememberNativeBackdrop
import com.aistudio.netgate.ui.visual.materials.GlassSignature
import com.aistudio.netgate.ui.visual.materials.LiquidGlassMaterial
import com.aistudio.netgate.ui.visual.materials.liquidGlassSurface
import com.aistudio.netgate.ui.visual.resolver.GlassMaterialResolver
import com.aistudio.netgate.ui.theme.rememberLifecycleMotionProgress
import com.aistudio.netgate.ui.theme.rememberMotionActive
import com.aistudio.netgate.ui.theme.rememberReduceTransparencyState
import io.github.fletchmckee.liquid.LiquidState
import io.github.fletchmckee.liquid.liquefiable
import io.github.fletchmckee.liquid.liquid
import io.github.fletchmckee.liquid.rememberLiquidState
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

internal val sharedDitherNoiseBrush: ShaderBrush by lazy { buildDitherNoiseShaderBrush() }

private fun buildDitherNoiseShaderBrush(): ShaderBrush {
    val size = 64
    val pixels = IntArray(size * size)
    val rng = Random(7331)
    for (i in pixels.indices) {
        val c = 128
        val a = rng.nextInt(4, 11)
        pixels[i] = (a shl 24) or (c shl 16) or (c shl 8) or c
    }
    val bmp = android.graphics.Bitmap.createBitmap(
        pixels,
        size,
        size,
        android.graphics.Bitmap.Config.ARGB_8888
    )
    return ShaderBrush(
        ImageShader(
            image = bmp.asImageBitmap(),
            tileModeX = TileMode.Repeated,
            tileModeY = TileMode.Repeated
        )
    )
}

@Composable
fun frostedSheetScrimColor(): Color {
    val isDark = LocalIsDarkTheme.current
    val blurConfig = LocalBlurEngineConfig.current
    val effectivePriority = LocalEffectivePerformancePriority.current
    val reduceTransparency by rememberReduceTransparencyState()
    if (LocalRawThemeStyle.current.isQuantumPrism) {
        return resolveQuantumPrismSurfaceColors(
            level = QuantumPrismSurfaceLevel.ELEVATED_OVERLAY,
            isDark = isDark,
            batteryEfficiency = effectivePriority == VisualPerformancePriority.BATTERY_EFFICIENCY ||
                blurConfig.style == BlurEngineStyle.OFF,
            reduceTransparency = reduceTransparency
        ).scrimColor
    }
    val alpha = when {
        reduceTransparency -> if (isDark) 0.78f else 0.62f
        effectivePriority == VisualPerformancePriority.BATTERY_EFFICIENCY ||
            blurConfig.style == BlurEngineStyle.OFF -> if (isDark) 0.68f else 0.50f
        blurConfig.style == BlurEngineStyle.ULTRA_FROST ||
            blurConfig.style == BlurEngineStyle.MORPH ||
            blurConfig.style == BlurEngineStyle.LIQUID_GLASS -> if (isDark) 0.62f else 0.44f
        else -> if (isDark) 0.64f else 0.46f
    }
    return Color.Black.copy(alpha = alpha)
}

/**
 * Zero-recomposition adaptive ambient backdrop:
 * - Liquid Glass: Luminous iridescent caustics & dispersion mesh
 * - Material 3 Expressive: High-chroma tonal washes & soft concentric halos
 * - Material You Lite: Lightweight clean tonal scrim with minimal GPU overdraw
 * - Cyber Slate / Morph: Deep blurred ambient glow layers with breathing, shift, & micro-dither
 */
@Composable
fun FrostedBackdrop(
    isFirewallActive: Boolean,
    backgroundAnimation: BackgroundAnimationStyle = BackgroundAnimationStyle.NONE,
    backgroundAnimationSpeed: Float = 1.0f,
    backgroundParallaxEnabled: Boolean = false,
    backgroundSeasonalEnabled: Boolean = false,
    currentDestination: AppDestination? = null,
    isSettingsOpen: Boolean = false,
    isSniDpiSelected: Boolean = false,
    quantumPrismSectionOverride: QuantumPrismSection? = null,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    val blurConfig = LocalBlurEngineConfig.current
    val themeStyle = LocalThemeStyle.current
    val rawThemeStyle = LocalRawThemeStyle.current
    val resolvedQuantumPrismSection = remember(
        quantumPrismSectionOverride,
        currentDestination,
        isSettingsOpen,
        isSniDpiSelected
    ) {
        quantumPrismSectionOverride ?: resolveQuantumPrismSection(
            destination = currentDestination,
            isSettingsOpen = isSettingsOpen,
            isSniDpiSelected = isSniDpiSelected
        )
    }
    val useDynamicColor = LocalDynamicColorEnabled.current
    val effectivePriority = LocalEffectivePerformancePriority.current
    val reducedMotion = LocalReducedMotion.current
    val isPerformanceMode = LocalPerformanceMode.current
    val reduceTransparency by rememberReduceTransparencyState()
    val baseColor = MaterialTheme.colorScheme.background
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val tertiary = MaterialTheme.colorScheme.tertiary

    val primaryGlowState = animateColorAsState(
        targetValue = if (isFirewallActive) primary else secondary,
        animationSpec = MotionTokens.emphasisSpring(
            priority = effectivePriority,
            damping = 0.88f,
            stiffness = Spring.StiffnessLow,
            isReducedMotion = reducedMotion
        ),
        label = "backdropPrimaryGlow"
    )

    val shouldAnimateDrift = false
    val driftProgressState = remember { androidx.compose.runtime.mutableFloatStateOf(0.14f) }

    val intensityScale = (blurConfig.intensity * effectivePriority.blurRadiusScale).coerceIn(0.32f, 1.55f)
    val baseIntensityAlpha = when (themeStyle) {
        NetGateThemeStyle.MATERIAL_YOU_LITE -> 0.10f
        NetGateThemeStyle.LIQUID_OBSIDIAN -> when (blurConfig.style) {
            BlurEngineStyle.OFF -> 0.16f
            BlurEngineStyle.SOFT_GLASS -> 0.28f
            BlurEngineStyle.ACRYLIC_PRO -> 0.36f
            BlurEngineStyle.ULTRA_FROST -> 0.44f
            BlurEngineStyle.FROSTED_GLASS -> 0.47f
            BlurEngineStyle.MORPH -> 0.50f
            BlurEngineStyle.LIQUID_GLASS -> 0.50f
        }
        NetGateThemeStyle.MATERIAL_3_EXPRESSIVE -> when (blurConfig.style) {
            BlurEngineStyle.OFF -> 0.14f
            BlurEngineStyle.SOFT_GLASS -> 0.26f
            BlurEngineStyle.ACRYLIC_PRO -> 0.34f
            BlurEngineStyle.ULTRA_FROST -> 0.40f
            BlurEngineStyle.FROSTED_GLASS -> 0.44f
            BlurEngineStyle.MORPH -> 0.48f
            BlurEngineStyle.LIQUID_GLASS -> 0.48f
        }
        NetGateThemeStyle.NETGATE_DEFAULT -> when (blurConfig.style) {
            BlurEngineStyle.OFF -> 0.08f
            BlurEngineStyle.SOFT_GLASS -> 0.14f
            BlurEngineStyle.ACRYLIC_PRO -> 0.18f
            BlurEngineStyle.ULTRA_FROST -> 0.22f
            BlurEngineStyle.FROSTED_GLASS -> 0.24f
            BlurEngineStyle.MORPH -> 0.26f
            BlurEngineStyle.LIQUID_GLASS -> 0.26f
        }
        NetGateThemeStyle.CYBER_SLATE,
        NetGateThemeStyle.MIDNIGHT_GLASS,
        NetGateThemeStyle.COSMIC_NEBULA,
        NetGateThemeStyle.AURORA_BUBBLE,
        NetGateThemeStyle.QUANTUM_PRISM -> when (blurConfig.style) {
            BlurEngineStyle.OFF -> 0.12f
            BlurEngineStyle.SOFT_GLASS -> 0.22f
            BlurEngineStyle.ACRYLIC_PRO -> 0.30f
            BlurEngineStyle.ULTRA_FROST -> 0.38f
            BlurEngineStyle.FROSTED_GLASS -> 0.42f
            BlurEngineStyle.MORPH -> 0.46f
            BlurEngineStyle.LIQUID_GLASS -> 0.46f
        }
    }
    val priorityAlphaScale = when {
        reduceTransparency -> 0.55f
        effectivePriority == VisualPerformancePriority.BATTERY_EFFICIENCY -> 0.78f
        else -> 1.0f
    }
    val intensityAlpha = (baseIntensityAlpha * (0.70f + 0.30f * intensityScale) * priorityAlphaScale)
        .coerceIn(0.08f, 0.65f)

    val navBlurOverride = LocalBottomNavConfig.current.blurStyleOverride
    val effectiveNavBlurStyle = navBlurOverride ?: blurConfig.style
    val navBlurAllowed = isBlurAllowedForTheme(
        themeStyle = themeStyle,
        blurStyle = effectiveNavBlurStyle,
        hasExplicitOverride = navBlurOverride != null
    )
    val navUsesLiquid = liquidGlassActive(themeStyle, effectiveNavBlurStyle)
    val liquidActive = !reduceTransparency &&
        !isPerformanceMode &&
        effectivePriority.allowRefraction &&
        liquidGlassActive(themeStyle, blurConfig.style)
    val overlayLiquidActive = !reduceTransparency &&
        !isPerformanceMode &&
        effectivePriority.allowRefraction &&
        (liquidGlassActive(themeStyle, blurConfig.style) ||
            (navUsesLiquid && navBlurAllowed))
    val backdropLiquidState = rememberBackdropCapture(liquidActive)
    val overlayLiquidState = rememberBackdropCapture(overlayLiquidActive)
    // Native (non-liquid) backdrop capture for the native materials: capture the shared
    // background into a GraphicsLayer so glass surfaces can blur the real backdrop instead of
    // their own layer. Also capture contentLayer whenever the bottom nav bar uses a native blur.
    val appBlurAllowed = isBlurAllowedForTheme(
        themeStyle = themeStyle,
        blurStyle = blurConfig.style,
        hasExplicitOverride = false
    )
    val appUsesNativeBackdrop = appBlurAllowed &&
        blurConfig.style != BlurEngineStyle.OFF &&
        blurConfig.style != BlurEngineStyle.LIQUID_GLASS
    // Liquid Glass normally renders through Fletch, but keep a native backdrop holder available so
    // surfaces can fall back to native blur when capture state is unavailable.
    val liquidNativeFallbackCandidate = appBlurAllowed &&
        blurConfig.style == BlurEngineStyle.LIQUID_GLASS
    val navUsesNativeBackdrop = navBlurAllowed &&
        effectiveNavBlurStyle != BlurEngineStyle.OFF &&
        !navUsesLiquid
    val nativeBackdropActive = !reduceTransparency && !isPerformanceMode &&
        effectivePriority != VisualPerformancePriority.BATTERY_EFFICIENCY &&
        (appUsesNativeBackdrop || navUsesNativeBackdrop || liquidNativeFallbackCandidate)
    val nativeBackdropLayer = rememberNativeBackdrop(nativeBackdropActive)
    val nativeContentActive = !reduceTransparency && !isPerformanceMode &&
        effectivePriority != VisualPerformancePriority.BATTERY_EFFICIENCY &&
        navUsesNativeBackdrop

    val backdropDiagnosticsId = remember { "FrostedBackdrop-${java.util.UUID.randomUUID()}" }
    val backdropBlurActive = appBlurAllowed &&
        blurConfig.style != BlurEngineStyle.OFF &&
        !reduceTransparency &&
        !isPerformanceMode
    val backdropDiagnostics = VisualBlurDiagnostics(
        surfaceId = backdropDiagnosticsId,
        surfaceType = VisualBlurSurfaceType.BACKGROUND,
        requestedStyle = blurConfig.style,
        material = GlassMaterialResolver.resolve(blurConfig.style, themeStyle)::class.simpleName ?: "Unknown",
        backend = if (blurConfig.style == BlurEngineStyle.OFF) VisualBlurBackend.NONE else VisualBlurBackend.CAPTURE_ROOT,
        fletchLiquidActive = backdropLiquidState != null,
        nativeBackdropBlurActive = nativeBackdropActive,
        captureStateAvailable = backdropLiquidState != null,
        fallbackActive = appBlurAllowed &&
            blurConfig.style == BlurEngineStyle.LIQUID_GLASS &&
            backdropLiquidState == null,
        fallbackReason = visualBlurFallbackReason(
            requestedStyle = blurConfig.style,
            backend = VisualBlurBackend.CAPTURE_ROOT,
            blurActive = backdropBlurActive,
            fletchLiquidActive = backdropLiquidState != null || overlayLiquidState != null,
            captureStateAvailable = backdropLiquidState != null,
            performanceMode = isPerformanceMode,
            batteryEfficiency = effectivePriority == VisualPerformancePriority.BATTERY_EFFICIENCY,
            reduceTransparency = reduceTransparency,
            allowRefraction = effectivePriority.allowRefraction
        ),
        blurActive = backdropBlurActive,
        performanceMode = isPerformanceMode,
        batteryEfficiency = effectivePriority == VisualPerformancePriority.BATTERY_EFFICIENCY,
        reduceTransparency = reduceTransparency,
        allowRefraction = effectivePriority.allowRefraction
    )
    LaunchedEffect(
        blurConfig.style,
        themeStyle,
        appBlurAllowed,
        nativeBackdropActive,
        backdropLiquidState != null,
        overlayLiquidState != null,
        reduceTransparency,
        isPerformanceMode,
        effectivePriority
    ) {
        VisualBlurDiagnosticsRegistry.publish(backdropDiagnostics)
    }
    DisposableEffect(backdropDiagnosticsId) {
        onDispose { VisualBlurDiagnosticsRegistry.clear(backdropDiagnosticsId) }
    }
    val nativeContentLayer = rememberNativeBackdrop(nativeContentActive)
    val nativeDensity = LocalDensity.current
    val nativeLayoutDirection = androidx.compose.ui.platform.LocalLayoutDirection.current
    val nativeGraphicsContext = androidx.compose.ui.platform.LocalGraphicsContext.current
    val backdropOriginState = remember { mutableStateOf(Offset.Unspecified) }
    val nativeBackdropHolder = remember(nativeBackdropLayer, nativeContentLayer, nativeDensity, nativeLayoutDirection, nativeGraphicsContext) {
        nativeBackdropLayer?.let {
            NativeBackdropBlurHolder(it, nativeContentLayer, nativeDensity, nativeLayoutDirection, nativeGraphicsContext)
        }
    }
    if (nativeBackdropHolder != null) nativeBackdropHolder.backdropOriginState = backdropOriginState
    DisposableEffect(nativeBackdropHolder) {
        onDispose { nativeBackdropHolder?.release() }
    }

    CompositionLocalProvider(
        LocalNativeBackdropLayer provides nativeBackdropLayer,
        LocalNativeContentLayer provides nativeContentLayer,
        LocalNativeBackdropOrigin provides backdropOriginState,
        LocalNativeContentOrigin provides (nativeBackdropHolder?.contentOriginState ?: remember { mutableStateOf(Offset.Unspecified) }),
        LocalNativeBackdropBlurHolder provides nativeBackdropHolder,
        LocalQuantumPrismSection provides resolvedQuantumPrismSection
    ) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(baseColor)
    ) {
        Box(
            modifier = Modifier.fillMaxSize()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(baseColor)
                    .then(
                        if (overlayLiquidState != null) {
                            Modifier.glassCaptureRoot(overlayLiquidState)
                        } else {
                            Modifier
                        }
                    )
                    .then(
                        if (backdropLiquidState != null) {
                            Modifier.glassCaptureRoot(backdropLiquidState)
                        } else {
                            Modifier
                        }
                    )
                    .then(nativeBackdropSourceModifier(nativeBackdropLayer, nativeBackdropHolder))
                    .onGloballyPositioned { coords ->
                        backdropOriginState.value = coords.positionInWindow()
                    }
            ) {
                if (rawThemeStyle.isFuturisticGlass) {
                    GlassBackdrop(
                        style = rawThemeStyle,
                        darkTheme = isDark,
                        animate = shouldAnimateDrift ||
                            (rawThemeStyle.isAuroraBubble && blurConfig.animateMotion && !reducedMotion) ||
                            (rawThemeStyle.isQuantumPrism && blurConfig.animateMotion && !reducedMotion),
                        section = resolvedQuantumPrismSection,
                        userAnimation = backgroundAnimation
                    )
                } else if (themeStyle == NetGateThemeStyle.MATERIAL_YOU_LITE) {
                    LiteTonalBackdropCanvas(
                        primary = primaryGlowState.value,
                        secondary = secondary,
                        isDark = isDark
                    )
                } else if (isDark && themeStyle == NetGateThemeStyle.LIQUID_OBSIDIAN) {
                    DarkObsidianLiquidBackdropCanvas(
                        isConnected = isFirewallActive
                    )
                } else if (themeStyle == NetGateThemeStyle.NETGATE_DEFAULT) {
                    PacketMeshBackdropCanvas(
                        progressState = driftProgressState,
                        primary = primary,
                        secondary = secondary,
                        tertiary = tertiary,
                        background = baseColor,
                        isFirewallActive = isFirewallActive,
                        isDark = isDark,
                        intensityAlpha = intensityAlpha
                    )
                } else {
                    AuroraBackdropCanvas(
                        progressState = driftProgressState,
                        primaryGlowState = primaryGlowState,
                        secondary = secondary,
                        tertiary = tertiary,
                        intensityAlpha = intensityAlpha,
                        intensityScale = intensityScale,
                        blurStyle = blurConfig.style,
                        isDark = isDark,
                        showCyberRings = isFirewallActive && blurConfig.style != BlurEngineStyle.OFF,
                        isLiquidGlass = liquidActive,
                        useDynamicColor = useDynamicColor,
                        motionActive = shouldAnimateDrift
                    )
                }

                AnimatedAppBackground(
                    style = backgroundAnimation,
                    speedMultiplier = backgroundAnimationSpeed,
                    parallaxEnabled = backgroundParallaxEnabled,
                    seasonalEnabled = backgroundSeasonalEnabled,
                    modifier = Modifier.matchParentSize()
                )
            }

            // Grain overlay drawn OUTSIDE the captured backdrop Box so surfaces never capture or
            // blur it. Skipped on active Fletch Liquid Glass so optical refraction stays crystal clear.
            if (!liquidActive &&
                blurConfig.style != BlurEngineStyle.OFF &&
                blurConfig.style.grainStrength > 0f &&
                effectivePriority.allowNoiseGrain &&
                !reduceTransparency
            ) {
                val grainAlpha = (0.04f + blurConfig.style.grainStrength * 0.5f).coerceIn(0.04f, 0.14f)
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawRect(brush = sharedDitherNoiseBrush, alpha = grainAlpha)
                }
            }

            // Content shares the overlay capture root, so the bottom navigation and cards sample
            // the real page/backdrop pixels instead of finding no capture root above them.
            CompositionLocalProvider(
                LocalBackdropLiquidState provides backdropLiquidState,
                LocalOverlayLiquidState provides overlayLiquidState
            ) {
                content()
            }
        }
    }
}
}

@Composable
private fun DarkObsidianLiquidBackdropCanvas(
    isConnected: Boolean
) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    LiquidGlassDarkBgTop,
                    LiquidGlassDarkBg,
                    LiquidGlassDarkBgBottom
                )
            )
        )
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(
                    LiquidGlassTopLeftSheen.copy(alpha = 0.16f),
                    Color.Transparent
                ),
                center = Offset(size.width * 0.14f, size.height * 0.08f),
                radius = size.maxDimension * 0.72f
            )
        )
        if (isConnected) {
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(
                        LiquidGlassActiveGlowPrimary.copy(alpha = 0.22f),
                        LiquidGlassActiveGlowSecondary.copy(alpha = 0.08f),
                        Color.Transparent
                    ),
                    center = Offset(size.width * 0.5f, size.height * 0.24f),
                    radius = size.maxDimension * 0.68f
                )
            )
        }
        // Haze/backdrop base + idle/active tint
        drawRect(color = LiquidGlassDarkBg.copy(alpha = 0.18f))
        drawRect(
            color = if (isConnected) {
                LiquidGlassAccentDeep.copy(alpha = 0.045f)
            } else {
                LiquidGlassTextSecondary.copy(alpha = 0.02f)
            }
        )
    }
}

@Composable
private fun LiteTonalBackdropCanvas(
    primary: Color,
    secondary: Color,
    isDark: Boolean
) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val topAlpha = if (isDark) 0.10f else 0.08f
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    primary.copy(alpha = topAlpha),
                    secondary.copy(alpha = topAlpha * 0.45f),
                    Color.Transparent
                )
            )
        )
    }
}

@Composable
private fun PacketMeshBackdropCanvas(
    progressState: State<Float>,
    primary: Color,
    secondary: Color,
    tertiary: Color,
    background: Color,
    isFirewallActive: Boolean,
    isDark: Boolean,
    intensityAlpha: Float
) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val phase = progressState.value * 2.0 * PI
        val dx = sin(phase).toFloat() * size.width * 0.012f
        val dy = cos(phase * 0.9).toFloat() * size.height * 0.010f

        val topGlowAlpha = if (isDark) {
            (intensityAlpha * 0.72f).coerceIn(0.08f, 0.22f)
        } else {
            (intensityAlpha * 0.36f).coerceIn(0.04f, 0.11f)
        }
        val lowerGlowAlpha = topGlowAlpha * 0.65f

        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    background,
                    lerp(background, primary, if (isDark) 0.06f else 0.025f),
                    background
                )
            )
        )

        drawCircle(
            brush = Brush.radialGradient(
                colorStops = arrayOf(
                    0.0f to primary.copy(alpha = topGlowAlpha),
                    0.55f to secondary.copy(alpha = topGlowAlpha * 0.35f),
                    1.0f to Color.Transparent
                ),
                center = Offset(size.width * 0.86f + dx, size.height * 0.10f + dy),
                radius = size.maxDimension * 0.62f
            ),
            radius = size.maxDimension * 0.62f,
            center = Offset(size.width * 0.86f + dx, size.height * 0.10f + dy)
        )

        drawCircle(
            brush = Brush.radialGradient(
                colorStops = arrayOf(
                    0.0f to tertiary.copy(alpha = lowerGlowAlpha),
                    0.60f to secondary.copy(alpha = lowerGlowAlpha * 0.25f),
                    1.0f to Color.Transparent
                ),
                center = Offset(size.width * 0.14f - dx, size.height * 0.88f - dy),
                radius = size.maxDimension * 0.56f
            ),
            radius = size.maxDimension * 0.56f,
            center = Offset(size.width * 0.14f - dx, size.height * 0.88f - dy)
        )

        // Lightweight geometric network mesh constellation
        val nodes = listOf(
            Offset(size.width * 0.62f + dx * 0.4f, size.height * 0.05f + dy * 0.4f),
            Offset(size.width * 0.80f + dx * 0.7f, size.height * 0.08f - dy * 0.3f),
            Offset(size.width * 0.94f + dx * 0.5f, size.height * 0.14f + dy * 0.5f),
            Offset(size.width * 0.72f - dx * 0.3f, size.height * 0.17f + dy * 0.6f),
            Offset(size.width * 0.88f + dx * 0.4f, size.height * 0.24f - dy * 0.4f),
            Offset(size.width * 0.08f - dx * 0.4f, size.height * 0.74f + dy * 0.4f),
            Offset(size.width * 0.24f - dx * 0.6f, size.height * 0.80f - dy * 0.4f),
            Offset(size.width * 0.14f + dx * 0.3f, size.height * 0.90f - dy * 0.5f),
            Offset(size.width * 0.36f - dx * 0.4f, size.height * 0.92f + dy * 0.3f)
        )
        val edges = listOf(
            0 to 1, 1 to 2, 0 to 3, 1 to 3, 3 to 4, 2 to 4,
            5 to 6, 5 to 7, 6 to 7, 6 to 8, 7 to 8
        )
        val lineColor = primary.copy(alpha = if (isDark) 0.13f else 0.08f)
        val strokePx = 1.dp.toPx()
        for ((fromIdx, toIdx) in edges) {
            drawLine(
                color = lineColor,
                start = nodes[fromIdx],
                end = nodes[toIdx],
                strokeWidth = strokePx,
                cap = StrokeCap.Round
            )
        }

        val dotRadius = 2.4.dp.toPx()
        val haloRadius = 7.dp.toPx()
        val nodeColor = secondary.copy(alpha = if (isDark) 0.24f else 0.16f)
        val activeRelayColor = (if (isFirewallActive) primary else secondary).copy(
            alpha = if (isDark) 0.34f else 0.22f
        )
        nodes.forEachIndexed { idx, node ->
            val isRelay = idx == 1 || idx == 3 || idx == 6
            drawCircle(
                color = if (isRelay && isFirewallActive) activeRelayColor else nodeColor,
                radius = if (isRelay) dotRadius * 1.25f else dotRadius,
                center = node
            )
            if (isRelay && isFirewallActive) {
                drawCircle(
                    color = primary.copy(alpha = if (isDark) 0.16f else 0.10f),
                    radius = haloRadius,
                    center = node,
                    style = Stroke(width = 1.dp.toPx())
                )
            }
        }
    }
}

@Composable
private fun AuroraBackdropCanvas(
    progressState: State<Float>,
    primaryGlowState: State<Color>,
    secondary: Color,
    tertiary: Color,
    intensityAlpha: Float,
    intensityScale: Float,
    blurStyle: BlurEngineStyle,
    isDark: Boolean,
    showCyberRings: Boolean,
    isLiquidGlass: Boolean,
    useDynamicColor: Boolean,
    motionActive: Boolean
) {
    val effectivePriority = LocalEffectivePerformancePriority.current
    val reduceTransparency by rememberReduceTransparencyState()
    val isMorph = blurStyle == BlurEngineStyle.MORPH
    val ditherBrush = sharedDitherNoiseBrush

    // Single source of truth: ambient backdrop diffusion uses the preset frost radii.
    val baseBlurDp = if (effectivePriority == VisualPerformancePriority.BATTERY_EFFICIENCY || reduceTransparency) {
        0f
    } else {
        blurStyle.liquidFrostDp(1f).value * intensityScale
    }

    // Morph uses a deeper teal/blue + accent wash layered smoothly under an offscreen blurred canvas
    val currentThemeStyle = LocalThemeStyle.current
    val isClassicOrDefault = currentThemeStyle == NetGateThemeStyle.CYBER_SLATE ||
        currentThemeStyle == NetGateThemeStyle.NETGATE_DEFAULT
    val morphTeal = if (isClassicOrDefault || useDynamicColor) secondary else LiquidGlassAqua
    val morphBlue = if (isClassicOrDefault) tertiary else if (useDynamicColor) tertiary else LiquidGlassCyan

    Box(modifier = Modifier.fillMaxSize()) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (baseBlurDp > 0.5f) {
                        Modifier
                            .graphicsLayer {
                                compositingStrategy = CompositingStrategy.Offscreen
                            }
                            .blurEngineBackdrop(
                                radius = baseBlurDp.dp,
                                saturation = blurStyle.saturationBoost *
                                    effectivePriority.saturationBoostScale *
                                    (0.92f + 0.08f * intensityScale)
                            )
                    } else {
                        Modifier
                    }
                )
        ) {
            val phase = (progressState.value * 2.0 * PI)
            val primaryGlow = primaryGlowState.value

            val driftAmp = when {
                isMorph -> 0.125f
                isLiquidGlass -> 0.095f
                else -> 0.07f
            }
            val driftX = sin(phase).toFloat() * size.width * driftAmp
            val driftY = cos(phase * 0.85).toFloat() * size.height * (driftAmp * 0.9f)
            val breath = 1f + (if (isMorph) 0.12f else 0.07f) * sin(phase * 1.5).toFloat()
            val scaleBoost = if (!isDark) 0.80f else 1.0f

            if (isMorph) {
                val angleCos = cos(phase * 0.5).toFloat()
                val angleSin = sin(phase * 0.5).toFloat()
                val sweepStart = Offset(
                    x = size.width * (0.5f - 0.5f * angleCos),
                    y = size.height * (0.5f - 0.5f * angleSin)
                )
                val sweepEnd = Offset(
                    x = size.width * (0.5f + 0.5f * angleCos),
                    y = size.height * (0.5f + 0.5f * angleSin)
                )
                drawRect(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            morphTeal.copy(alpha = (if (isDark) 0.22f else 0.16f) * intensityScale * 0.85f),
                            primaryGlow.copy(alpha = (if (isDark) 0.14f else 0.10f) * intensityScale * 0.85f),
                            morphBlue.copy(alpha = (if (isDark) 0.20f else 0.14f) * intensityScale * 0.85f)
                        ),
                        start = sweepStart,
                        end = sweepEnd
                    )
                )
            }

            val topLeftCenter = Offset(
                x = size.width * 0.18f + driftX,
                y = size.height * 0.14f + driftY
            )
            val topLeftRadius = size.maxDimension * (if (isMorph) 0.72f else 0.62f) * breath
            val topLeftAlpha = (intensityAlpha * scaleBoost).coerceAtMost(0.75f)
            drawCircle(
                brush = Brush.radialGradient(
                    colorStops = arrayOf(
                        0.0f to (if (isMorph) morphTeal else primaryGlow).copy(alpha = topLeftAlpha),
                        0.45f to primaryGlow.copy(alpha = topLeftAlpha * 0.44f),
                        0.82f to primaryGlow.copy(alpha = topLeftAlpha * 0.09f),
                        1.0f to Color.Transparent
                    ),
                    center = topLeftCenter,
                    radius = topLeftRadius
                ),
                radius = topLeftRadius,
                center = topLeftCenter
            )

            val rightCenter = Offset(
                x = size.width * 0.86f - driftX * 0.9f,
                y = size.height * 0.38f + driftY * 1.1f
            )
            val rightRadius = size.maxDimension * (if (isMorph) 0.64f else 0.54f) * (2f - breath)
            val rightAlpha = (intensityAlpha * 0.86f * scaleBoost).coerceAtMost(0.70f)
            drawCircle(
                brush = Brush.radialGradient(
                    colorStops = arrayOf(
                        0.0f to (if (isMorph) morphBlue else secondary).copy(alpha = rightAlpha),
                        0.48f to secondary.copy(alpha = rightAlpha * 0.40f),
                        0.85f to secondary.copy(alpha = rightAlpha * 0.08f),
                        1.0f to Color.Transparent
                    ),
                    center = rightCenter,
                    radius = rightRadius
                ),
                radius = rightRadius,
                center = rightCenter
            )

            val bottomCenter = Offset(
                x = size.width * 0.30f - driftY * 0.85f,
                y = size.height * 0.86f - driftX * 0.85f
            )
            val bottomRadius = size.maxDimension * (if (isMorph) 0.68f else 0.58f) * breath
            val bottomAlpha = (intensityAlpha * 0.88f * scaleBoost).coerceAtMost(0.70f)
            drawCircle(
                brush = Brush.radialGradient(
                    colorStops = arrayOf(
                        0.0f to tertiary.copy(alpha = bottomAlpha),
                        0.46f to primaryGlow.copy(alpha = bottomAlpha * 0.42f),
                        0.84f to tertiary.copy(alpha = bottomAlpha * 0.08f),
                        1.0f to Color.Transparent
                    ),
                    center = bottomCenter,
                    radius = bottomRadius
                ),
                radius = bottomRadius,
                center = bottomCenter
            )

            if (showCyberRings) {
                val ringCenter = Offset(
                    x = size.width * 0.84f - driftX * 0.2f,
                    y = size.height * 0.12f + driftY * 0.2f
                )
                val pulse = ((sin(phase * 2.0) + 1.0) * 0.5).toFloat()
                val ringRadius = size.minDimension * (0.20f + 0.08f * pulse)
                drawCircle(
                    color = primaryGlow.copy(alpha = (0.10f - 0.05f * pulse).coerceAtLeast(0.015f)),
                    radius = ringRadius,
                    center = ringCenter,
                    style = Stroke(width = 1.2.dp.toPx())
                )
                drawCircle(
                    color = secondary.copy(alpha = 0.05f),
                    radius = size.minDimension * 0.34f,
                    center = ringCenter,
                    style = Stroke(width = 1.dp.toPx())
                )
            }
        }

                // Grain is drawn outside the captured backdrop (see FrostedBackdrop) so surfaces never
        // capture or blur it. AuroraBackdropCanvas no longer emits grain itself.
    }
}

@Composable
fun FrostedSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(20.dp),
    tintColor: Color? = null,
    borderAccent: Color? = null,
    borderBrushOverride: Brush? = null,
    elevation: Dp = 0.dp,
    pressFeedback: Boolean = true,
    enableBackdropBlur: Boolean = true,
    publishDiagnostics: Boolean = true,
    liquidStateOverride: LiquidState? = null,
    glowAccent: Color? = null,
    surfaceLevel: QuantumPrismSurfaceLevel = QuantumPrismSurfaceLevel.CARD,
    diagnosticsSurfaceType: com.aistudio.netgate.ui.visual.diagnostics.VisualBlurSurfaceType =
        com.aistudio.netgate.ui.visual.diagnostics.VisualBlurSurfaceType.CARD,
    content: @Composable BoxScope.() -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    val blurConfig = LocalBlurEngineConfig.current
    val themeStyle = LocalThemeStyle.current
    val rawThemeStyle = LocalRawThemeStyle.current
    val isQuantumPrism = rawThemeStyle.isQuantumPrism
    val isFuturisticGlass = rawThemeStyle.isFuturisticGlass
    val glassTokens = remember(rawThemeStyle, isDark) { glassTokensFor(rawThemeStyle, isDark) }
    val motionSpec = LocalExpressiveMotion.current
    val nativeBackdropHolder = LocalNativeBackdropBlurHolder.current
    val nativeBackdropOriginState = LocalNativeBackdropOrigin.current
    val nativeDensity = LocalDensity.current
    val surfaceOffsetState = remember { mutableStateOf(Offset.Unspecified) }
    val useDynamicColor = LocalDynamicColorEnabled.current
    val effectivePriority = LocalEffectivePerformancePriority.current
    val isPerformanceMode = LocalPerformanceMode.current
    val reduceTransparency by rememberReduceTransparencyState()
    val activeLiquidState = if (enableBackdropBlur) {
        liquidStateOverride ?: LocalBackdropLiquidState.current
    } else {
        null
    }
    val isBatteryEfficiency = effectivePriority == VisualPerformancePriority.BATTERY_EFFICIENCY
    val useFletchLiquid = enableBackdropBlur &&
        !reduceTransparency &&
        !isPerformanceMode &&
        effectivePriority.allowRefraction &&
        liquidGlassActive(themeStyle, blurConfig.style) &&
        activeLiquidState != null
    val isMorph = blurConfig.style == BlurEngineStyle.MORPH
    val reducedMotion = LocalReducedMotion.current
    val shouldAnimateDrift = false
    val driftProgressState = remember { androidx.compose.runtime.mutableFloatStateOf(0.14f) }
    val intensityScale = (blurConfig.intensity * effectivePriority.blurRadiusScale).coerceIn(0.32f, 1.55f)
    val material = GlassMaterialResolver.resolve(blurConfig.style, blurConfig.themeStyle)
    val materialProfile = material.profile
    val nativeBackdropRadiusPx = if (!enableBackdropBlur ||
        nativeBackdropHolder == null ||
        useFletchLiquid ||
        blurConfig.style == BlurEngineStyle.OFF ||
        effectivePriority == VisualPerformancePriority.BATTERY_EFFICIENCY ||
        reduceTransparency || isPerformanceMode
    ) 0f else with(nativeDensity) { (blurConfig.style.modalBlurDp * intensityScale).dp.toPx() }
    if (publishDiagnostics) {
        val diagnosticsSurfaceId = remember { "FrostedSurface-${java.util.UUID.randomUUID()}" }
        val diagnosticsBackend = when {
            blurConfig.style == BlurEngineStyle.OFF -> VisualBlurBackend.NONE
            useFletchLiquid -> VisualBlurBackend.FLETCH_LIQUID
            nativeBackdropRadiusPx > 0f -> VisualBlurBackend.NATIVE_BACKDROP_BLUR
            else -> VisualBlurBackend.TINT_ONLY
        }
        val diagnosticsBlurActive = useFletchLiquid || nativeBackdropRadiusPx > 0f
        val diagnosticsCaptureAvailable = if (blurConfig.style == BlurEngineStyle.LIQUID_GLASS) {
            activeLiquidState != null
        } else null
        val diagnosticsFallbackActive = if (diagnosticsSurfaceType == com.aistudio.netgate.ui.visual.diagnostics.VisualBlurSurfaceType.DIALOG) {
            false
        } else {
            blurConfig.style != BlurEngineStyle.OFF &&
                (diagnosticsBackend == VisualBlurBackend.TINT_ONLY ||
                    (blurConfig.style == BlurEngineStyle.LIQUID_GLASS &&
                        diagnosticsBackend == VisualBlurBackend.NATIVE_BACKDROP_BLUR))
        }
        val diagnostics = VisualBlurDiagnostics(
            surfaceId = diagnosticsSurfaceId,
            surfaceType = diagnosticsSurfaceType,
            requestedStyle = blurConfig.style,
            material = material::class.simpleName ?: "Unknown",
            backend = diagnosticsBackend,
            fletchLiquidActive = useFletchLiquid,
            nativeBackdropBlurActive = nativeBackdropRadiusPx > 0f,
            captureStateAvailable = diagnosticsCaptureAvailable,
            fallbackActive = diagnosticsFallbackActive,
            fallbackReason = if (diagnosticsSurfaceType == com.aistudio.netgate.ui.visual.diagnostics.VisualBlurSurfaceType.DIALOG) {
                if (blurConfig.style == BlurEngineStyle.OFF) "Blur disabled by selected style" else null
            } else {
                visualBlurFallbackReason(
                    requestedStyle = blurConfig.style,
                    backend = diagnosticsBackend,
                    blurActive = diagnosticsBlurActive,
                    fletchLiquidActive = useFletchLiquid,
                    captureStateAvailable = diagnosticsCaptureAvailable,
                    performanceMode = isPerformanceMode,
                    batteryEfficiency = isBatteryEfficiency,
                    reduceTransparency = reduceTransparency,
                    allowRefraction = effectivePriority.allowRefraction
                )
            },
            blurActive = diagnosticsBlurActive,
            performanceMode = isPerformanceMode,
            batteryEfficiency = isBatteryEfficiency,
            reduceTransparency = reduceTransparency,
            allowRefraction = effectivePriority.allowRefraction
        )
        LaunchedEffect(
            blurConfig.style,
            useFletchLiquid,
            nativeBackdropRadiusPx,
            activeLiquidState != null,
            reduceTransparency,
            isPerformanceMode,
            effectivePriority,
            material::class
        ) {
            VisualBlurDiagnosticsRegistry.publish(diagnostics)
        }
        DisposableEffect(diagnosticsSurfaceId) {
            onDispose { VisualBlurDiagnosticsRegistry.clear(diagnosticsSurfaceId) }
        }
    }
    val renderBudget = BlurPerformanceController.resolve(
        intensity = blurConfig.intensity,
        priority = effectivePriority,
        reduceTransparency = reduceTransparency,
        performanceMode = isPerformanceMode
    )

    val baseTargetAlpha = when (themeStyle) {
        NetGateThemeStyle.MATERIAL_YOU_LITE -> if (isDark) 0.90f else 0.94f
        NetGateThemeStyle.MATERIAL_3_EXPRESSIVE -> if (isDark) 0.84f else 0.90f
        NetGateThemeStyle.LIQUID_OBSIDIAN -> if (useFletchLiquid) {
            if (isDark) {
                (blurConfig.style.tintAlphaDark - 0.06f).coerceIn(0.42f, 0.72f)
            } else {
                (blurConfig.style.tintAlphaLight - 0.08f).coerceIn(0.48f, 0.78f)
            }
        } else {
            if (isDark) {
                (blurConfig.style.tintAlphaDark + 0.04f).coerceIn(0.46f, 0.86f)
            } else {
                (blurConfig.style.tintAlphaLight + 0.04f).coerceIn(0.58f, 0.92f)
            }
        }
        NetGateThemeStyle.NETGATE_DEFAULT -> if (isDark) {
            (blurConfig.style.tintAlphaDark + 0.16f).coerceIn(0.84f, 0.94f)
        } else {
            (blurConfig.style.tintAlphaLight + 0.16f).coerceIn(0.88f, 0.96f)
        }
        NetGateThemeStyle.CYBER_SLATE,
        NetGateThemeStyle.MIDNIGHT_GLASS,
        NetGateThemeStyle.COSMIC_NEBULA,
        NetGateThemeStyle.AURORA_BUBBLE,
        NetGateThemeStyle.QUANTUM_PRISM -> if (isDark) {
            blurConfig.style.tintAlphaDark
        } else {
            blurConfig.style.tintAlphaLight
        }
    }
    val targetAlpha = when {
        reduceTransparency -> 0.96f
        isBatteryEfficiency -> (baseTargetAlpha + 0.16f).coerceIn(0.84f, 0.94f)
        else -> baseTargetAlpha
    }

    val isHueTheme = themeStyle == NetGateThemeStyle.CYBER_SLATE ||
        themeStyle == NetGateThemeStyle.LIQUID_OBSIDIAN
    val isSoftAccentTint = tintColor != null && tintColor.alpha <= 0.25f
    val explicitTint = if (tintColor != null && !isSoftAccentTint) tintColor else null
    val resolvedAccent: Color? = borderAccent
        ?: if (!isHueTheme && isSoftAccentTint) tintColor?.copy(alpha = 0.45f) else null
    val washSource: Color? = if (isHueTheme && explicitTint == null) {
        borderAccent ?: if (isSoftAccentTint) tintColor else null
    } else {
        null
    }
    val effectiveQpSurfaceLevel = if (diagnosticsSurfaceType == com.aistudio.netgate.ui.visual.diagnostics.VisualBlurSurfaceType.DIALOG) {
        QuantumPrismSurfaceLevel.ELEVATED_OVERLAY
    } else {
        surfaceLevel
    }
    val qpSurfaceColors = if (isQuantumPrism) {
        resolveQuantumPrismSurfaceColors(
            level = effectiveQpSurfaceLevel,
            isDark = isDark,
            accent = resolvedAccent,
            emphasized = glowAccent != null,
            batteryEfficiency = isBatteryEfficiency,
            reduceTransparency = reduceTransparency
        )
    } else {
        null
    }

    val baseGlassFill = explicitTint ?: when (themeStyle) {
        NetGateThemeStyle.MATERIAL_YOU_LITE ->
            (if (isDark) MaterialTheme.colorScheme.surfaceContainer else MaterialTheme.colorScheme.surfaceContainerLow)
                .copy(alpha = targetAlpha)
        NetGateThemeStyle.MATERIAL_3_EXPRESSIVE ->
            (if (isDark) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.surfaceContainer)
                .copy(alpha = targetAlpha)
        else -> if (isDark) {
            MaterialTheme.colorScheme.surfaceContainer.copy(alpha = targetAlpha)
        } else {
            MaterialTheme.colorScheme.surface.copy(alpha = targetAlpha)
        }
    }

    val glassFill = if (washSource != null) {
        val hue = if (useDynamicColor) {
            lerp(washSource, MaterialTheme.colorScheme.primary, 0.25f)
        } else {
            washSource
        }
        val strength = if (borderAccent != null) (borderAccent.alpha / 0.5f).coerceIn(0.5f, 1f) else 1f
        hue.copy(alpha = (if (isDark) 0.18f else 0.14f) * strength).compositeOver(baseGlassFill)
    } else {
        baseGlassFill
    }

    val priorityHighlightScale = when {
        reduceTransparency -> 0.22f
        effectivePriority == VisualPerformancePriority.VISUAL_QUALITY -> 1.15f
        effectivePriority == VisualPerformancePriority.BATTERY_EFFICIENCY -> 0.65f
        else -> 1.0f
    }
    val sheenStrength = when (themeStyle) {
        NetGateThemeStyle.MATERIAL_YOU_LITE -> 0.15f
        NetGateThemeStyle.MATERIAL_3_EXPRESSIVE -> (blurConfig.style.highlightStrength * 0.85f).coerceIn(0.25f, 1.10f)
        NetGateThemeStyle.LIQUID_OBSIDIAN -> (blurConfig.style.highlightStrength * 0.90f).coerceIn(0.35f, 1.10f)
        NetGateThemeStyle.NETGATE_DEFAULT,
        NetGateThemeStyle.CYBER_SLATE,
        NetGateThemeStyle.MIDNIGHT_GLASS,
        NetGateThemeStyle.COSMIC_NEBULA,
        NetGateThemeStyle.AURORA_BUBBLE,
        NetGateThemeStyle.QUANTUM_PRISM -> blurConfig.style.highlightStrength
    } * priorityHighlightScale

    val isLiquidObsidianDark = isDark && themeStyle == NetGateThemeStyle.LIQUID_OBSIDIAN &&
        blurConfig.style == BlurEngineStyle.LIQUID_GLASS
    val isLiquidObsidianActive = resolvedAccent != null || glowAccent != null

    val outlineColor = MaterialTheme.colorScheme.outline
    val morphAccentPrimary = MaterialTheme.colorScheme.primary
    val morphAccentSecondary = if (
        useDynamicColor ||
        themeStyle == NetGateThemeStyle.NETGATE_DEFAULT ||
        themeStyle == NetGateThemeStyle.CYBER_SLATE
    ) {
        MaterialTheme.colorScheme.secondary
    } else {
        LiquidGlassCyan
    }
    val borderBrush = borderBrushOverride ?: remember(
        isDark,
        resolvedAccent,
        glowAccent,
        sheenStrength,
        outlineColor,
        themeStyle,
        blurConfig.style,
        rawThemeStyle,
        isFuturisticGlass,
        glassTokens,
        isMorph,
        morphAccentPrimary,
        morphAccentSecondary,
        effectivePriority,
        reduceTransparency
    ) {
        when {
            reduceTransparency -> Brush.linearGradient(
                colors = listOf(
                    (resolvedAccent ?: outlineColor).copy(alpha = 0.72f),
                    outlineColor.copy(alpha = 0.45f)
                )
            )
            isLiquidObsidianDark && !isLiquidObsidianActive -> {
                Brush.linearGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.16f),
                        Color.White.copy(alpha = 0.03f),
                        Color.Black.copy(alpha = 0.90f),
                        Color.White.copy(alpha = 0.08f)
                    )
                )
            }
            isLiquidObsidianDark && isLiquidObsidianActive -> {
                Brush.linearGradient(
                    colors = listOf(
                        LiquidGlassSecondaryHighlight.copy(alpha = 0.48f),
                        LiquidGlassCyan.copy(alpha = 0.14f),
                        Color(0xFF020408).copy(alpha = 0.85f),
                        LiquidGlassActiveGlowPrimary.copy(alpha = 0.34f)
                    )
                )
            }
            themeStyle == NetGateThemeStyle.LIQUID_OBSIDIAN &&
                blurConfig.style == BlurEngineStyle.LIQUID_GLASS &&
                resolvedAccent == null -> {
                Brush.linearGradient(
                    colors = LiquidGlassPrismStops.mapIndexed { idx, stop ->
                        val alpha = when {
                            idx == 4 -> if (isDark) 0.42f else 0.95f
                            isDark -> 0.34f
                            else -> 0.58f
                        } * effectivePriority.let { if (it.allowChromaticBorder) 1f else 0.55f }
                        stop.copy(alpha = alpha)
                    }
                )
            }
            themeStyle == NetGateThemeStyle.LIQUID_OBSIDIAN &&
                blurConfig.style == BlurEngineStyle.LIQUID_GLASS &&
                resolvedAccent != null -> {
                Brush.linearGradient(
                    colors = listOf(
                        Color.White.copy(alpha = if (isDark) 0.58f else 0.95f),
                        resolvedAccent.copy(alpha = 0.85f),
                        LiquidGlassPrismStops[2].copy(alpha = 0.48f)
                    )
                )
            }
            rawThemeStyle.isAuroraBubble -> {
                Brush.verticalGradient(
                    colors = listOf(glassTokens.borderTop, glassTokens.borderBottom)
                )
            }
            isQuantumPrism && qpSurfaceColors != null -> {
                Brush.verticalGradient(
                    colors = listOf(qpSurfaceColors.borderTop, qpSurfaceColors.borderBottom)
                )
            }
            isFuturisticGlass && resolvedAccent == null -> {
                Brush.verticalGradient(
                    colors = listOf(glassTokens.borderTop, glassTokens.borderBottom)
                )
            }
            isFuturisticGlass && resolvedAccent != null -> {
                Brush.verticalGradient(
                    colors = listOf(
                        lerp(glassTokens.borderTop, resolvedAccent, 0.45f),
                        lerp(glassTokens.borderBottom, resolvedAccent, 0.20f)
                    )
                )
            }
            resolvedAccent != null -> {
                Brush.linearGradient(
                    colors = listOf(
                        resolvedAccent.copy(alpha = (0.72f * sheenStrength).coerceIn(0.28f, 0.92f)),
                        resolvedAccent.copy(alpha = 0.24f)
                    )
                )
            }
            isMorph && effectivePriority.allowChromaticBorder -> {
                Brush.linearGradient(
                    colors = listOf(
                        Color.White.copy(alpha = if (isDark) 0.34f else 0.88f),
                        morphAccentSecondary.copy(alpha = if (isDark) 0.22f else 0.32f),
                        morphAccentPrimary.copy(alpha = if (isDark) 0.16f else 0.24f),
                        Color.White.copy(alpha = if (isDark) 0.10f else 0.36f)
                    )
                )
            }
            themeStyle == NetGateThemeStyle.MATERIAL_YOU_LITE -> {
                Brush.linearGradient(
                    colors = listOf(
                        outlineColor.copy(alpha = if (isDark) 0.36f else 0.42f),
                        outlineColor.copy(alpha = if (isDark) 0.20f else 0.26f)
                    )
                )
            }
            isDark -> {
                Brush.linearGradient(
                    colors = listOf(
                        Color.White.copy(alpha = (0.28f * sheenStrength).coerceIn(0.10f, 0.46f)),
                        Color.White.copy(alpha = 0.06f)
                    )
                )
            }
            else -> {
                Brush.linearGradient(
                    colors = listOf(
                        Color.White.copy(alpha = if (useFletchLiquid) 0.68f else 0.96f),
                        outlineColor.copy(alpha = if (useFletchLiquid) 0.18f else 0.34f)
                    )
                )
            }
        }
    }

    val liquidObsidianBodyBrush = remember(
        isLiquidObsidianDark,
        isLiquidObsidianActive,
        isQuantumPrism,
        qpSurfaceColors,
        explicitTint,
        isFuturisticGlass,
        glassTokens,
        washSource,
        isDark,
        useFletchLiquid
    ) {
        when {
            isLiquidObsidianDark && isLiquidObsidianActive -> Brush.verticalGradient(
                colors = listOf(
                    LiquidGlassActiveSurface.copy(alpha = if (useFletchLiquid) 0.14f else 0.58f),
                    LiquidGlassActiveSurfaceMid.copy(alpha = if (useFletchLiquid) 0.22f else 0.78f),
                    LiquidGlassActiveSurfaceBottom.copy(alpha = if (useFletchLiquid) 0.28f else 0.92f)
                )
            )
            isLiquidObsidianDark -> Brush.verticalGradient(
                colors = listOf(
                    LiquidGlassDarkSurface.copy(alpha = if (useFletchLiquid) 0.16f else 0.64f),
                    LiquidGlassDarkSurfaceMid.copy(alpha = if (useFletchLiquid) 0.24f else 0.84f),
                    LiquidGlassDarkBg.copy(alpha = if (useFletchLiquid) 0.32f else 0.95f)
                )
            )
            isQuantumPrism && qpSurfaceColors != null && !useFletchLiquid -> {
                if (explicitTint != null) {
                    Brush.verticalGradient(
                        colors = listOf(
                            explicitTint,
                            lerp(explicitTint, qpSurfaceColors.fillBottom, 0.35f)
                        )
                    )
                } else {
                    Brush.verticalGradient(
                        colors = listOf(qpSurfaceColors.fillTop, qpSurfaceColors.fillBottom)
                    )
                }
            }
            isFuturisticGlass && !useFletchLiquid -> {
                val tintTop = if (washSource != null) {
                    washSource.copy(alpha = if (isDark) 0.14f else 0.10f).compositeOver(glassTokens.glassFillTop)
                } else {
                    glassTokens.glassFillTop
                }
                val tintBottom = if (washSource != null) {
                    washSource.copy(alpha = if (isDark) 0.10f else 0.08f).compositeOver(glassTokens.glassFillBottom)
                } else {
                    glassTokens.glassFillBottom
                }
                Brush.verticalGradient(colors = listOf(tintTop, tintBottom))
            }
            else -> null
        }
    }

    val liquidObsidianHazeTint = if (isLiquidObsidianActive) {
        LiquidGlassAccentDeep.copy(alpha = 0.045f).compositeOver(LiquidGlassDarkBg)
    } else {
        LiquidGlassTextSecondary.copy(alpha = 0.02f).compositeOver(LiquidGlassDarkBg)
    }

    val sheenBrush = remember(isDark, sheenStrength, themeStyle, isMorph, isLiquidObsidianDark, isQuantumPrism, qpSurfaceColors) {
        if (isLiquidObsidianDark || (themeStyle == NetGateThemeStyle.MATERIAL_YOU_LITE && !isMorph)) {
            Brush.verticalGradient(colors = listOf(Color.Transparent, Color.Transparent))
        } else if (isQuantumPrism && qpSurfaceColors != null) {
            Brush.verticalGradient(
                colors = listOf(
                    qpSurfaceColors.innerSheenTop,
                    qpSurfaceColors.innerSheenBottom
                )
            )
        } else {
            Brush.verticalGradient(
                colors = if (isDark) {
                    listOf(
                        Color.White.copy(alpha = (0.14f * sheenStrength).coerceIn(0.03f, 0.24f)),
                        Color.White.copy(alpha = 0.025f),
                        Color.Transparent
                    )
                } else {
                    listOf(
                        Color.White.copy(alpha = (0.54f * sheenStrength).coerceIn(0.18f, 0.80f)),
                        Color.White.copy(alpha = 0.14f),
                        Color.Transparent
                    )
                }
            )
        }
    }

    val glintModifier = if (!useFletchLiquid &&
        !isLiquidObsidianDark &&
        !isQuantumPrism &&
        (motionSpec.enableCornerGlints || isMorph) &&
        effectivePriority.allowRefraction &&
        !reduceTransparency
    ) {
        Modifier.drawWithContent {
            drawContent()
            val glintAlpha = (if (isDark) 0.38f else 0.70f) *
                blurConfig.style.highlightStrength.coerceIn(0.4f, 1.25f)
            val cornerClearance = (size.minDimension * 0.22f).coerceIn(10.dp.toPx(), 24.dp.toPx())
            val availableSpan = (size.width - cornerClearance * 2f).coerceAtLeast(0f)
            val glintLen = (availableSpan * 0.46f).coerceAtMost(72.dp.toPx())
            if (glintLen > 10f) {
                val edgeY = 2.dp.toPx()
                drawLine(
                    brush = Brush.linearGradient(
                        colors = listOf(Color.White.copy(alpha = glintAlpha.coerceAtMost(0.85f)), Color.Transparent),
                        start = Offset(cornerClearance, edgeY),
                        end = Offset(cornerClearance + glintLen, edgeY)
                    ),
                    start = Offset(cornerClearance, edgeY),
                    end = Offset(cornerClearance + glintLen, edgeY),
                    strokeWidth = 1.4.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
        }
    } else {
        Modifier
    }

    val cardFrostDp = materialProfile.scaledCardFrost(intensityScale).dp
    val enableOpticalFrostLayer = !isLiquidObsidianDark &&
        blurConfig.style != BlurEngineStyle.OFF &&
        themeStyle != NetGateThemeStyle.MATERIAL_YOU_LITE &&
        !isBatteryEfficiency &&
        !reduceTransparency
    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.secondary
    val tertiaryColor = MaterialTheme.colorScheme.tertiary
    val ditherBrush = sharedDitherNoiseBrush

    val borderWidth = if (reduceTransparency || isLiquidObsidianDark) {
        1.dp
    } else if (isQuantumPrism) {
        0.85.dp
    } else if (useFletchLiquid) {
        0.85.dp
    } else if ((themeStyle == NetGateThemeStyle.LIQUID_OBSIDIAN && blurConfig.style == BlurEngineStyle.LIQUID_GLASS) || isMorph) {
        (blurConfig.style.borderWidthDp * 1.05f).dp
    } else {
        blurConfig.style.borderWidthDp.dp
    }

    Surface(
        modifier = modifier
            .then(
                if (glowAccent != null && !(isQuantumPrism && (isBatteryEfficiency || reducedMotion))) {
                    if (isQuantumPrism) {
                        Modifier.glassGlow(
                            color = glowAccent,
                            shape = shape,
                            intensity = 0.30f,
                            blurRadius = 7.dp
                        )
                    } else {
                        Modifier.glassGlow(color = glowAccent, shape = shape)
                    }
                } else {
                    Modifier
                }
            )
            .then(
                if (pressFeedback && !(isQuantumPrism && (isBatteryEfficiency || reducedMotion))) {
                    Modifier.expressiveLiquidTouch()
                } else {
                    Modifier
                }
            )
            .then(
                if (useFletchLiquid) {
                    // Fletch renders the glass optics itself. Keep only a whisper of tint so refraction
                    // and edge highlights read as clear liquid glass instead of milky frost.
                    val themeLiquidHue = resolvedAccent ?: explicitTint ?: MaterialTheme.colorScheme.primary
                    val fletchTint = when {
                        explicitTint != null -> explicitTint.copy(alpha = (explicitTint.alpha * 0.45f).coerceIn(0.08f, 0.28f))
                        isLiquidObsidianDark -> liquidObsidianHazeTint.copy(alpha = 0.08f)
                        isQuantumPrism -> (if (isDark) QuantumPrismMidnightInk else Color.White)
                            .copy(alpha = if (isDark) 0.42f else 0.34f)
                        rawThemeStyle.isAuroraBubble ->
                            (if (isDark) Color(0xFF191B2B) else Color.White)
                                .copy(alpha = if (isDark) 0.16f else 0.20f)
                        isFuturisticGlass -> glassTokens.ctaGradient.first().copy(alpha = if (isDark) 0.08f else 0.06f)
                        themeStyle == NetGateThemeStyle.NETGATE_DEFAULT ->
                            (if (isDark) MaterialTheme.colorScheme.surfaceContainer else Color.White)
                                .copy(alpha = if (isDark) 0.09f else 0.10f)
                        else -> themeLiquidHue.copy(alpha = if (isDark) 0.05f else 0.04f)
                    }
                    Modifier.liquidGlassSurface(
                        state = activeLiquidState!!,
                        recipe = LiquidGlassMaterial.liquidRecipe(
                            tint = fletchTint,
                            intensityScale = intensityScale,
                            frostDp = cardFrostDp
                        ),
                        shape = shape,
                        saturation = (materialProfile.saturation * effectivePriority.saturationBoostScale)
                            .coerceIn(0.95f, 1.48f)
                    )
                } else {
                    Modifier
                }
            )
            .then(
                // Do not layer the native backdrop blur on top of Fletch's own optics.
                if (useFletchLiquid) {
                    Modifier
                } else {
                    Modifier.nativeBackdropBlur(
                        holder = nativeBackdropHolder,
                        shape = shape,
                        surfaceOffsetState = surfaceOffsetState,
                        backdropOriginState = nativeBackdropOriginState,
                        radiusPx = nativeBackdropRadiusPx,
                        saturation = materialProfile.backdropSaturation
                    )
                }
            )
            .then(
                if (useFletchLiquid || nativeBackdropRadiusPx <= 0f) {
                    Modifier
                } else {
                    Modifier.onGloballyPositioned { coords ->
                        surfaceOffsetState.value = coords.positionInWindow()
                    }
                }
            ),
        shape = shape,
        color = if (useFletchLiquid || isLiquidObsidianDark || isFuturisticGlass) Color.Transparent else glassFill,
        shadowElevation = if (useFletchLiquid) 0.dp else elevation,
        border = BorderStroke(
            width = borderWidth,
            brush = borderBrush
        )
    ) {
        CompositionLocalProvider(
            LocalContentColor provides MaterialTheme.colorScheme.onSurface
        ) {
            Box(
                modifier = Modifier
                    .clip(shape)
                    .then(
                        if (liquidObsidianBodyBrush != null) {
                            Modifier.background(liquidObsidianBodyBrush)
                        } else {
                            Modifier
                        }
                    )
                    .then(
                        if (rawThemeStyle.isAuroraBubble && !isLiquidObsidianDark) {
                            Modifier.auroraGlassDispersion(shape = shape)
                        } else {
                            Modifier
                        }
                    )
                    .then(
                        // Fletch (and obsidian / Aurora Bubble / Quantum Prism) draw their own optical edge; no extra white haze band.
                        if (isLiquidObsidianDark || useFletchLiquid || rawThemeStyle.isAuroraBubble || isQuantumPrism) {
                            Modifier
                        } else {
                            Modifier.frostedChromaticEdge(
                                shape = shape,
                                borderAccent = resolvedAccent
                            )
                        }
                    )
                    .then(
                        // Keep the sheen on non-Fletch paths; Fletch & Aurora dispersion provide their own glossy highlight.
                        if (useFletchLiquid || rawThemeStyle.isAuroraBubble) Modifier else Modifier.background(sheenBrush)
                    )
                    .then(
                        // OFF, active Fletch Liquid, Quantum Prism, and Aurora Bubble skip extra material signature washes.
                        if (blurConfig.style == BlurEngineStyle.OFF || isLiquidObsidianDark || useFletchLiquid || rawThemeStyle.isAuroraBubble || isQuantumPrism) {
                            Modifier
                        } else {
                            Modifier.glassMaterialSignature(
                                material = material,
                                signature = GlassSignature(
                                    isDark = isDark,
                                    accent = resolvedAccent ?: MaterialTheme.colorScheme.primary,
                                    secondary = MaterialTheme.colorScheme.secondary,
                                    motionProgress = { if (blurConfig.style == BlurEngineStyle.MORPH) driftProgressState.value else 0f },
                                    intensityScale = intensityScale
                                )
                            )
                        }
                    )
                    .then(glintModifier)
            ) {
                if (enableOpticalFrostLayer && !useFletchLiquid && !rawThemeStyle.isAuroraBubble) {
                    // highlightStrength is the single authoritative surface-lighting parameter.
                    val glowStrength = (materialProfile.edgeLighting *
                        (if (isDark) 0.16f else 0.11f) * intensityScale).coerceAtMost(0.45f)
                    val veilAlpha = (blurConfig.style.frostVeilStrength *
                        (if (isDark) 0.14f else 0.26f)).coerceIn(0f, 0.24f)
                    val blurRadius = (blurConfig.style.modalBlurDp * 1.15f * intensityScale).dp
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .drawBehind {
                                if (veilAlpha > 0.01f) {
                                    drawRect(
                                        color = Color.White.copy(alpha = veilAlpha)
                                    )
                                }
                                val topSpot = Offset(size.width * 0.14f, size.height * 0.06f)
                                drawRect(
                                    brush = Brush.radialGradient(
                                        colorStops = arrayOf(
                                            0.0f to ((if (isHueTheme) resolvedAccent else null) ?: primaryColor).copy(alpha = glowStrength * 0.78f),
                                            0.50f to ((if (isHueTheme) resolvedAccent else null) ?: primaryColor).copy(alpha = glowStrength * 0.24f),
                                            1.0f to Color.Transparent
                                        ),
                                        center = topSpot,
                                        radius = (size.maxDimension * 0.95f).coerceAtLeast(1f)
                                    )
                                )
                                val bottomSpot = Offset(size.width * 0.90f, size.height * 0.94f)
                                drawRect(
                                    brush = Brush.radialGradient(
                                        colorStops = arrayOf(
                                            0.0f to secondaryColor.copy(alpha = (glowStrength * 0.58f).coerceAtMost(0.28f)),
                                            0.55f to tertiaryColor.copy(alpha = (glowStrength * 0.22f).coerceAtMost(0.14f)),
                                            1.0f to Color.Transparent
                                        ),
                                        center = bottomSpot,
                                        radius = (size.maxDimension * 0.92f).coerceAtLeast(1f)
                                    )
                                )
                                if (renderBudget.allowGrain && materialProfile.grain > 0f) {
                                    drawRect(
                                        brush = ditherBrush,
                                        alpha = (materialProfile.grain * 1.15f).coerceIn(0.08f, 0.34f)
                                    )
                                }
                            }
                    )
                }
                content()
            }
        }
    }
}

/**
 * Provides a frosted/liquid/Morph glass ambient aurora backdrop & [LocalBackdropLiquidState]
 * inside ModalBottomSheets so cards and controls over sheets share the exact app glass style.
 */
@Composable
fun FrostedSheetContainer(
    modifier: Modifier = Modifier,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    content: @Composable BoxScope.() -> Unit
) {
    val themeStyle = LocalThemeStyle.current
    val blurConfig = LocalBlurEngineConfig.current
    val isDark = LocalIsDarkTheme.current
    val effectivePriority = LocalEffectivePerformancePriority.current
    val isPerformanceMode = LocalPerformanceMode.current
    val isBatteryEfficiency = effectivePriority == VisualPerformancePriority.BATTERY_EFFICIENCY
    val reduceTransparency by rememberReduceTransparencyState()
    val isQuantumPrismSheet = LocalRawThemeStyle.current.isQuantumPrism
    val sheetBaseColor = rememberLiquidGlassPanelBaseColor(isDialog = false)
    val qpSheetColors = if (isQuantumPrismSheet) {
        resolveQuantumPrismSurfaceColors(
            level = QuantumPrismSurfaceLevel.ELEVATED_OVERLAY,
            isDark = isDark,
            accent = accentColor,
            emphasized = true,
            batteryEfficiency = isBatteryEfficiency,
            reduceTransparency = reduceTransparency
        )
    } else {
        null
    }
    val primaryColor = accentColor
    val secondaryColor = MaterialTheme.colorScheme.secondary
    val tertiaryColor = MaterialTheme.colorScheme.tertiary
    val intensityScale = (blurConfig.intensity * effectivePriority.blurRadiusScale).coerceIn(0.32f, 1.55f)
    val isMorph = blurConfig.style == BlurEngineStyle.MORPH
    val sheetMaterialProfile = GlassMaterialResolver
        .resolve(blurConfig.style, blurConfig.themeStyle).profile

    val sheetLiquidState = rememberBackdropCapture(
        !reduceTransparency &&
            !isPerformanceMode &&
            effectivePriority.allowRefraction &&
            liquidGlassActive(themeStyle, blurConfig.style) &&
            blurConfig.style != BlurEngineStyle.OFF
    )

    val progressState = remember { androidx.compose.runtime.mutableFloatStateOf(0.22f) }

    val showMesh = themeStyle != NetGateThemeStyle.MATERIAL_YOU_LITE &&
        blurConfig.style != BlurEngineStyle.OFF &&
        !reduceTransparency
    val ditherBrush = sharedDitherNoiseBrush
    val sheetDiagnosticsId = remember { "FrostedSheetContainer-${java.util.UUID.randomUUID()}" }
    val sheetDiagnosticsBackend = VisualBlurBackend.MESH_TINT
    val sheetDiagnostics = VisualBlurDiagnostics(
        surfaceId = sheetDiagnosticsId,
        surfaceType = VisualBlurSurfaceType.SHEET,
        requestedStyle = blurConfig.style,
        material = GlassMaterialResolver.resolve(blurConfig.style, blurConfig.themeStyle)::class.simpleName ?: "Unknown",
        backend = if (blurConfig.style == BlurEngineStyle.OFF) VisualBlurBackend.NONE else sheetDiagnosticsBackend,
        fletchLiquidActive = sheetLiquidState != null,
        nativeBackdropBlurActive = false,
        captureStateAvailable = sheetLiquidState != null,
        fallbackActive = false,
        fallbackReason = if (blurConfig.style == BlurEngineStyle.OFF) "Blur disabled by selected style" else null,
        blurActive = false,
        performanceMode = isPerformanceMode,
        batteryEfficiency = isBatteryEfficiency,
        reduceTransparency = reduceTransparency,
        allowRefraction = effectivePriority.allowRefraction
    )
    LaunchedEffect(
        blurConfig.style,
        sheetLiquidState != null,
        reduceTransparency,
        isPerformanceMode,
        effectivePriority
    ) {
        VisualBlurDiagnosticsRegistry.publish(sheetDiagnostics)
    }
    DisposableEffect(sheetDiagnosticsId) {
        onDispose { VisualBlurDiagnosticsRegistry.clear(sheetDiagnosticsId) }
    }

    // Smoked obsidian / porcelain translucency: deep enough to stop background ghosting,
    // translucent enough with top-rim refraction to read unmistakably as Liquid Glass.
    val basePresetSheetAlpha = (if (isDark) 0.905f else 0.940f + 0.030f * sheetMaterialProfile.tintAlpha(isDark))
        .coerceIn(0.90f, 0.97f)
    val baseSheetAlpha = when {
        reduceTransparency -> 0.99f
        isBatteryEfficiency -> (basePresetSheetAlpha + 0.03f).coerceAtMost(0.985f)
        else -> basePresetSheetAlpha
    }

    val sheetTopShape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp)
    val resolvedSheetFill = qpSheetColors?.fillTop ?: sheetBaseColor.copy(alpha = baseSheetAlpha)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(sheetTopShape)
            .background(resolvedSheetFill)
            .then(
                if (sheetLiquidState != null) {
                    Modifier.glassCaptureRoot(sheetLiquidState)
                } else {
                    Modifier
                }
            )
    ) {
        if (showMesh) {
            val meshAlpha = if (blurConfig.style == BlurEngineStyle.OFF) {
                0f
            } else {
                (sheetMaterialProfile.edgeLighting * (if (isDark) 0.19f else 0.14f) *
                    intensityScale.coerceAtMost(1.25f) * (if (isBatteryEfficiency) 0.65f else 1f))
                    .coerceAtMost(0.24f)
            }
            val isAuroraSheet = LocalRawThemeStyle.current.isAuroraBubble
            val sheetLiquidStyle = blurConfig.style == BlurEngineStyle.LIQUID_GLASS
            val qpCyan = if (isDark) QuantumPrismGlacialCyan else QuantumPrismLightCyan
            val qpBlue = if (isDark) QuantumPrismGlacierBlue else QuantumPrismLightGlacierBlue
            val qpViolet = if (isDark) QuantumPrismViolet else QuantumPrismLightViolet
            val c1 = when {
                isAuroraSheet -> AuroraMagentaGlow
                isQuantumPrismSheet -> lerp(qpCyan, accentColor, 0.25f)
                isMorph -> primaryColor
                sheetLiquidStyle -> primaryColor
                else -> primaryColor
            }
            val c2 = when {
                isAuroraSheet -> AuroraVioletGlow
                isQuantumPrismSheet -> qpBlue
                isMorph -> secondaryColor
                sheetLiquidStyle -> LiquidGlassCyan
                else -> secondaryColor
            }
            val c3 = when {
                isAuroraSheet -> AuroraTealAccent
                isQuantumPrismSheet -> qpViolet
                sheetLiquidStyle -> LiquidGlassAqua
                else -> tertiaryColor
            }

            Canvas(
                modifier = Modifier
                    .matchParentSize()
            ) {
                val p = progressState.value * 2.0 * PI
                val dx = sin(p).toFloat() * size.width * 0.05f
                val dy = cos(p * 0.85).toFloat() * size.height * 0.04f

                drawRect(
                    brush = Brush.verticalGradient(
                        colors = if (qpSheetColors != null) {
                            listOf(qpSheetColors.fillTop, qpSheetColors.fillBottom)
                        } else {
                            listOf(
                                sheetBaseColor.copy(alpha = (baseSheetAlpha * 0.94f).coerceIn(0.88f, 0.97f)),
                                sheetBaseColor.copy(alpha = (baseSheetAlpha * 0.99f).coerceIn(0.93f, 0.99f))
                            )
                        }
                    )
                )
                // Top specular Liquid Glass crown reflection
                val crownHeight = (size.height * 0.14f).coerceIn(36.dp.toPx(), 110.dp.toPx())
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = if (qpSheetColors != null) {
                            listOf(
                                qpSheetColors.innerSheenTop,
                                (if (isDark) QuantumPrismGlacialCyan else QuantumPrismLightCyan).copy(alpha = if (isDark) 0.04f else 0.05f),
                                Color.Transparent
                            )
                        } else {
                            listOf(
                                Color.White.copy(alpha = if (isDark) 0.085f else 0.36f),
                                primaryColor.copy(alpha = if (isDark) 0.055f else 0.08f),
                                Color.Transparent
                            )
                        },
                        startY = 0f,
                        endY = crownHeight
                    )
                )
                val fullRadius = size.maxDimension.coerceAtLeast(1f) * 1.05f
                val center1 = Offset(size.width * 0.16f + dx, size.height * 0.08f + dy)
                drawRect(
                    brush = Brush.radialGradient(
                        colorStops = arrayOf(
                            0.0f to c1.copy(alpha = meshAlpha),
                            0.46f to c1.copy(alpha = meshAlpha * 0.32f),
                            1.0f to Color.Transparent
                        ),
                        center = center1,
                        radius = fullRadius * 0.88f
                    )
                )
                val center2 = Offset(size.width * 0.88f - dx, size.height * 0.32f + dy)
                drawRect(
                    brush = Brush.radialGradient(
                        colorStops = arrayOf(
                            0.0f to c2.copy(alpha = meshAlpha * 0.72f),
                            0.48f to c2.copy(alpha = meshAlpha * 0.22f),
                            1.0f to Color.Transparent
                        ),
                        center = center2,
                        radius = fullRadius * 0.85f
                    )
                )
                val center3 = Offset(size.width * 0.28f - dy, size.height * 0.86f - dx)
                drawRect(
                    brush = Brush.radialGradient(
                        colorStops = arrayOf(
                            0.0f to c3.copy(alpha = meshAlpha * 0.54f),
                            0.48f to c3.copy(alpha = meshAlpha * 0.18f),
                            1.0f to Color.Transparent
                        ),
                        center = center3,
                        radius = fullRadius * 0.90f
                    )
                )
                if (effectivePriority.allowNoiseGrain && blurConfig.style.grainStrength > 0f) {
                    drawRect(
                        brush = ditherBrush,
                        alpha = (blurConfig.style.grainStrength * 0.75f).coerceIn(0.03f, 0.14f)
                    )
                }
            }
        }

        // Luminous top-curve prism rim highlight
        if (isQuantumPrismSheet && qpSheetColors != null) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .clip(sheetTopShape)
                    .drawBehind {
                        val extraBottomPx = 32.dp.toPx()
                        drawRoundRect(
                            brush = Brush.verticalGradient(
                                colors = listOf(qpSheetColors.borderTop, qpSheetColors.borderBottom)
                            ),
                            size = androidx.compose.ui.geometry.Size(size.width, size.height + extraBottomPx),
                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(32.dp.toPx(), 32.dp.toPx()),
                            style = Stroke(width = 1.25.dp.toPx())
                        )
                    }
            )
        } else {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .frostedChromaticEdge(
                        shape = sheetTopShape,
                        borderAccent = accentColor
                    )
            )
        }

        val clearedBackdropOrigin = remember { mutableStateOf(Offset.Unspecified) }
        val clearedContentOrigin = remember { mutableStateOf(Offset.Unspecified) }
        CompositionLocalProvider(
            LocalBackdropLiquidState provides sheetLiquidState,
            LocalOverlayLiquidState provides null,
            LocalNativeBackdropBlurHolder provides null,
            LocalNativeBackdropLayer provides null,
            LocalNativeContentLayer provides null,
            LocalNativeBackdropOrigin provides clearedBackdropOrigin,
            LocalNativeContentOrigin provides clearedContentOrigin,
            LocalContentColor provides MaterialTheme.colorScheme.onSurface
        ) {
            content()
        }
    }
}

@Composable
internal fun ApplyLiquidGlassDialogBackdropBlur() {
    val isDark = LocalIsDarkTheme.current
    val reduceTransparency by rememberReduceTransparencyState()
    val effectivePriority = LocalEffectivePerformancePriority.current
    val dialogView = androidx.compose.ui.platform.LocalView.current

    // Apply native Android 12+ background blur + clean smoked dim behind modal dialogs
    // only when dialog/theme parameters change so recomposing dialog content (e.g. timers)
    // never triggers repeated WindowManager layout updates or SurfaceSyncGroup stalls.
    androidx.compose.runtime.LaunchedEffect(
        dialogView,
        isDark,
        reduceTransparency,
        effectivePriority
    ) {
        val window = (dialogView.parent as? androidx.compose.ui.window.DialogWindowProvider)?.window
            ?: return@LaunchedEffect
        runCatching {
            val targetDim = if (isDark) 0.72f else 0.48f
            val attrs = window.attributes
            if (attrs == null || kotlin.math.abs(attrs.dimAmount - targetDim) > 0.01f) {
                window.setDimAmount(targetDim)
            }
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                val shouldBlurBehind = !reduceTransparency &&
                    effectivePriority != VisualPerformancePriority.BATTERY_EFFICIENCY
                val currentAttrs = window.attributes
                val hasFlag = (currentAttrs.flags and android.view.WindowManager.LayoutParams.FLAG_BLUR_BEHIND) != 0
                if (shouldBlurBehind) {
                    val targetRadius = 32
                    if (!hasFlag || currentAttrs.blurBehindRadius != targetRadius) {
                        window.addFlags(android.view.WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                        window.attributes = currentAttrs.apply {
                            blurBehindRadius = targetRadius
                        }
                        window.setBackgroundBlurRadius(0)
                    }
                } else if (hasFlag || currentAttrs.blurBehindRadius != 0) {
                    window.clearFlags(android.view.WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                    window.attributes = currentAttrs.apply {
                        blurBehindRadius = 0
                    }
                    window.setBackgroundBlurRadius(0)
                }
            }
        }
    }
}

@Composable
fun FrostedAlertDialog(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    dismissButton: (@Composable () -> Unit)? = null,
    icon: (@Composable () -> Unit)? = null,
    title: (@Composable () -> Unit)? = null,
    text: (@Composable () -> Unit)? = null,
    shape: Shape = RoundedCornerShape(28.dp),
    containerColor: Color? = null,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    iconContentColor: Color = MaterialTheme.colorScheme.secondary,
    titleContentColor: Color = MaterialTheme.colorScheme.onSurface,
    textContentColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    properties: DialogProperties = DialogProperties()
) {
    val isQuantumPrismDialog = LocalRawThemeStyle.current.isQuantumPrism
    val overridePlatformWidth = isQuantumPrismDialog && properties.usePlatformDefaultWidth
    val effectiveProperties = if (overridePlatformWidth) {
        DialogProperties(
            dismissOnBackPress = properties.dismissOnBackPress,
            dismissOnClickOutside = properties.dismissOnClickOutside,
            securePolicy = properties.securePolicy,
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = properties.decorFitsSystemWindows
        )
    } else {
        properties
    }
    Dialog(
        onDismissRequest = onDismissRequest,
        properties = effectiveProperties
    ) {
        val isDark = LocalIsDarkTheme.current
        val reduceTransparency by rememberReduceTransparencyState()
        ApplyLiquidGlassDialogBackdropBlur()

        val resolvedDialogFill = containerColor ?: if (isQuantumPrismDialog) {
            null
        } else {
            rememberLiquidGlassPanelBaseColor(isDialog = true)
                .copy(
                    alpha = when {
                        reduceTransparency -> 0.99f
                        isDark -> 0.935f
                        else -> 0.965f
                    }
                )
        }

        val clearedBackdropOrigin = remember { mutableStateOf(Offset.Unspecified) }
        val clearedContentOrigin = remember { mutableStateOf(Offset.Unspecified) }
        // Clear cross-window liquid & native backdrop state so FrostedSurface inside Dialog renders crisp smoked glass
        CompositionLocalProvider(
            LocalBackdropLiquidState provides null,
            LocalOverlayLiquidState provides null,
            LocalNativeBackdropBlurHolder provides null,
            LocalNativeBackdropLayer provides null,
            LocalNativeContentLayer provides null,
            LocalNativeBackdropOrigin provides clearedBackdropOrigin,
            LocalNativeContentOrigin provides clearedContentOrigin
        ) {
            FrostedSurface(
                modifier = modifier
                    .then(if (overridePlatformWidth) Modifier.padding(horizontal = 20.dp) else Modifier)
                    .fillMaxWidth()
                    .widthIn(min = 280.dp, max = 440.dp),
                surfaceLevel = QuantumPrismSurfaceLevel.ELEVATED_OVERLAY,
                diagnosticsSurfaceType = com.aistudio.netgate.ui.visual.diagnostics.VisualBlurSurfaceType.DIALOG,
                shape = shape,
                tintColor = resolvedDialogFill,
                borderAccent = accentColor.copy(alpha = 0.45f),
                glowAccent = accentColor,
                pressFeedback = false,
                elevation = 18.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(22.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (icon != null) {
                        Box(
                            modifier = Modifier.fillMaxWidth(),
                            contentAlignment = Alignment.Center
                        ) {
                            CompositionLocalProvider(LocalContentColor provides iconContentColor) {
                                icon()
                            }
                        }
                    }
                    if (title != null) {
                        CompositionLocalProvider(LocalContentColor provides titleContentColor) {
                            ProvideTextStyle(MaterialTheme.typography.headlineSmall) {
                                title()
                            }
                        }
                    }
                    if (text != null) {
                        CompositionLocalProvider(LocalContentColor provides textContentColor) {
                            ProvideTextStyle(MaterialTheme.typography.bodyMedium) {
                                text()
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (dismissButton != null) {
                            dismissButton()
                        }
                        confirmButton()
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FrostedSheetDragHandle(
    modifier: Modifier = Modifier,
    sheetState: SheetState? = null
) {
    val isDark = LocalIsDarkTheme.current
    val reducedMotion = LocalReducedMotion.current
    val effectivePriority = LocalEffectivePerformancePriority.current
    val scope = rememberCoroutineScope()
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    var activeDetentJob by remember { mutableStateOf<Job?>(null) }

    val isExpanded = sheetState?.currentValue == SheetValue.Expanded
    val targetWidth = when {
        isPressed -> 52.dp
        isExpanded -> 46.dp
        else -> 40.dp
    }
    val handleWidth by animateDpAsState(
        targetValue = targetWidth,
        animationSpec = MotionTokens.emphasisSpring(
            priority = effectivePriority,
            damping = 0.78f,
            stiffness = 460f,
            isReducedMotion = reducedMotion
        ),
        label = "frosted_sheet_handle_width"
    )
    val handleAlpha = if (isPressed) 0.78f else if (isExpanded) 0.62f else 0.48f
    val handleColor = when {
        LocalRawThemeStyle.current.isQuantumPrism -> if (isDark) {
            lerp(QuantumPrismCoolIce, QuantumPrismGlacialCyan, if (isPressed || isExpanded) 0.45f else 0.22f)
                .copy(alpha = handleAlpha)
        } else {
            lerp(QuantumPrismMidnightInk, QuantumPrismLightCyan, if (isPressed || isExpanded) 0.55f else 0.30f)
                .copy(alpha = handleAlpha)
        }
        isDark -> Color.White.copy(alpha = handleAlpha)
        else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = handleAlpha)
    }
    val actionLabel = if (isExpanded) "Collapse sheet to peek height" else "Expand sheet to full height"

    val baseModifier = modifier
        .fillMaxWidth()
        .then(
            if (sheetState != null) {
                Modifier
                    .heightIn(min = 48.dp)
                    .minimumInteractiveComponentSize()
                    .clickable(
                        interactionSource = interactionSource,
                        indication = null,
                        role = Role.Button,
                        onClick = {
                            // Interrupt any in-flight detent animation smoothly without queueing.
                            activeDetentJob?.cancel()
                            activeDetentJob = scope.launch {
                                if (sheetState.currentValue == SheetValue.Expanded) {
                                    sheetState.partialExpand()
                                } else {
                                    sheetState.expand()
                                }
                            }
                        }
                    )
                    .semantics { contentDescription = actionLabel }
            } else {
                Modifier.padding(top = 12.dp, bottom = 10.dp)
            }
        )
        .testTag("frosted_sheet_drag_handle")

    Box(
        modifier = baseModifier,
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(width = handleWidth, height = 4.5.dp)
                .clip(CircleShape)
                .background(handleColor)
        )
    }
}
