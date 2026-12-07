package com.aistudio.netgate.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.staticCompositionLocalOf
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
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.aistudio.netgate.data.model.BackgroundAnimationStyle
import com.aistudio.netgate.data.model.BlurEngineStyle
import com.aistudio.netgate.data.model.NetGateThemeStyle
import com.aistudio.netgate.data.model.isFuturisticGlass
import com.aistudio.netgate.data.model.VisualPerformancePriority
import com.aistudio.netgate.ui.theme.GlassBackdrop
import com.aistudio.netgate.ui.theme.BlurEngine.blurEngineBackdrop
import com.aistudio.netgate.ui.theme.BlurEngine.expressiveLiquidTouch
import com.aistudio.netgate.ui.theme.liquidGlassActive
import com.aistudio.netgate.ui.theme.isBlurAllowedForTheme
import com.aistudio.netgate.ui.theme.BlurEngine.frostedChromaticEdge
import com.aistudio.netgate.ui.theme.BlurEngine.liquidGlassRefractionEdge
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
import com.aistudio.netgate.ui.visual.diagnostics.LiquidGlassRuntimeDiagnostics
import com.aistudio.netgate.ui.visual.diagnostics.LocalLiquidGlassHost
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

/**
 * Draw-time capture marker. A host flips this while recording its underlay; glass surfaces keep
 * drawing their own visuals into the capture, and only their backdrop-blur sampling is suppressed
 * for that pass, so the captured content is the page as rendered. This is deliberately not
 * snapshot state: it must not trigger recomposition or duplicate composition.
 */
internal class GlassCapturePass {
    var isCapturingUnderlay: Boolean = false
}

// Reversible prototype gate: set false to fall back to corrected ambient-backdrop cards without
// removing the underlay implementation.
private const val MainScreenUnderlayEnabled = true

internal val LocalGlassCapturePass = staticCompositionLocalOf { GlassCapturePass() }

/**
 * Omits a glass surface from the shared capture pass. The capture is drawn back inside the glass
 * surfaces, so including them would make a surface's live display list contain the very layer it
 * samples (RenderNode recursion). Skipping only the surface's own draw leaves the page content
 * behind it in the capture, which is exactly what its blur should sample.
 */
internal fun Modifier.glassCaptureSkipOverlay(pass: GlassCapturePass): Modifier = drawWithContent {
    if (!pass.isCapturingUnderlay) drawContent()
}

internal fun nativeCardTintAlpha(style: BlurEngineStyle, isDark: Boolean): Float = when (style) {
    BlurEngineStyle.OFF -> if (isDark) style.tintAlphaDark else style.tintAlphaLight
    BlurEngineStyle.SOFT_GLASS -> if (isDark) 0.38f else 0.46f
    BlurEngineStyle.ACRYLIC_PRO -> if (isDark) 0.34f else 0.42f
    BlurEngineStyle.ULTRA_FROST -> if (isDark) 0.40f else 0.48f
    BlurEngineStyle.FROSTED_GLASS -> if (isDark) 0.32f else 0.40f
    BlurEngineStyle.MORPH -> if (isDark) 0.30f else 0.38f
    BlurEngineStyle.LIQUID_GLASS -> if (isDark) 0.34f else 0.42f
}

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
    val alpha = when {
        reduceTransparency -> if (isDark) 0.72f else 0.56f
        effectivePriority == VisualPerformancePriority.BATTERY_EFFICIENCY ||
            blurConfig.style == BlurEngineStyle.OFF -> if (isDark) 0.62f else 0.44f
        blurConfig.style == BlurEngineStyle.ULTRA_FROST ||
            blurConfig.style == BlurEngineStyle.MORPH ||
            blurConfig.style == BlurEngineStyle.LIQUID_GLASS -> if (isDark) 0.50f else 0.34f
        else -> if (isDark) 0.56f else 0.38f
    }
    return Color.Black.copy(alpha = alpha)
}

/**
 * Main-screen underlay prototype.
 *
 * The screen is composed exactly once. During the host's draw pass the content is recorded once
 * into an underlay layer while [GlassCapturePass] suppresses card/container visuals, then the same
 * content is drawn normally. Cards therefore see real content behind them without a second
 * composition, ViewModel, effect tree, or animation clock.
 *
 * The underlay starts with the existing ambient backdrop layer and reuses the existing
 * [NativeBackdropBlurHolder] bucket/lease ownership. No G4 lifecycle rules are changed.
 */
@Composable
private fun GlassUnderlayHost(
    enabled: Boolean,
    backgroundLayer: GraphicsLayer?,
    content: @Composable BoxScope.() -> Unit
) {
    if (!enabled || backgroundLayer == null) {
        Box(modifier = Modifier.fillMaxSize()) { content() }
        return
    }
    val underlayLayer = rememberNativeBackdrop(true)
    val density = LocalDensity.current
    val layoutDirection = androidx.compose.ui.platform.LocalLayoutDirection.current
    val graphicsContext = androidx.compose.ui.platform.LocalGraphicsContext.current
    val holder = remember(underlayLayer, density, layoutDirection, graphicsContext) {
        underlayLayer?.let {
            NativeBackdropBlurHolder(it, null, density, layoutDirection, graphicsContext)
        }
    }
    val originState = remember { mutableStateOf(Offset.Unspecified) }
    val clearedContentOrigin = remember { mutableStateOf(Offset.Unspecified) }
    if (holder != null) holder.backdropOriginState = originState
    DisposableEffect(holder) {
        onDispose { holder?.release() }
    }
    val capturePass = remember { GlassCapturePass() }
    if (underlayLayer == null || holder == null) {
        Box(modifier = Modifier.fillMaxSize()) { content() }
        return
    }

    CompositionLocalProvider(
        LocalGlassCapturePass provides capturePass,
        LocalNativeBackdropLayer provides underlayLayer,
        LocalNativeContentLayer provides null,
        LocalNativeBackdropOrigin provides originState,
        LocalNativeContentOrigin provides clearedContentOrigin,
        LocalNativeBackdropBlurHolder provides holder
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .onGloballyPositioned { coords -> originState.value = coords.positionInWindow() }
                .drawWithContent {
                    val width = size.width.toInt().coerceAtLeast(1)
                    val height = size.height.toInt().coerceAtLeast(1)
                    holder.currentFrameId += 1
                    // Records the underlay with the non-nesting layer recorder: the block only
                    // replays already-recorded layers and content, and must not redirect child
                    // draws (that experiment cycled the RenderNode tree and was reverted).
                    underlayLayer.record(
                        density,
                        layoutDirection,
                        IntSize(width, height)
                    ) {
                        drawLayer(backgroundLayer)
                        capturePass.isCapturingUnderlay = true
                        try {
                            this@drawWithContent.drawContent()
                        } finally {
                            capturePass.isCapturingUnderlay = false
                        }
                    }
                    holder.notifyBackdropUpdated()
                    drawContent()
                }
        ) {
            content()
        }
    }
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
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    val blurConfig = LocalBlurEngineConfig.current
    val themeStyle = LocalThemeStyle.current
    val rawThemeStyle = LocalRawThemeStyle.current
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

    val motionActive by rememberMotionActive(blurConfig.animateMotion)
    val shouldAnimateDrift = motionActive &&
        !reducedMotion &&
        effectivePriority.allowContinuousBackgroundMotion &&
        blurConfig.style != BlurEngineStyle.OFF &&
        themeStyle != NetGateThemeStyle.MATERIAL_YOU_LITE

    val driftProgressState = rememberLifecycleMotionProgress(
        active = shouldAnimateDrift,
        durationMillis = when {
            blurConfig.style == BlurEngineStyle.MORPH -> 13_000
            blurConfig.style == BlurEngineStyle.LIQUID_GLASS -> 11_000
            themeStyle == NetGateThemeStyle.LIQUID_GLASS -> 14_000
            else -> 18_000
        },
        initialPhase = 0.14f,
        label = "cyberAuroraDrift"
    )

    val intensityScale = (blurConfig.intensity * effectivePriority.blurRadiusScale).coerceIn(0.32f, 1.55f)
    val baseIntensityAlpha = when (themeStyle) {
        NetGateThemeStyle.MATERIAL_YOU_LITE -> 0.10f
        NetGateThemeStyle.LIQUID_GLASS -> when (blurConfig.style) {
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
        NetGateThemeStyle.NETGATE_DEFAULT,
        NetGateThemeStyle.NEON_AURORA,
        NetGateThemeStyle.SOLAR_FLARE,
        NetGateThemeStyle.QUANTUM_ICE,
        NetGateThemeStyle.MIDNIGHT_GLASS,
        NetGateThemeStyle.COSMIC_NEBULA -> when (blurConfig.style) {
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
    // The underlay is intentionally limited to the main non-liquid content path. It records real
    // page content behind cards and is skipped in restricted/battery modes. Liquid Glass keeps its
    // existing Fletch path; Off keeps its opaque path.
    val nativeCardUnderlayActive = MainScreenUnderlayEnabled &&
        nativeBackdropActive &&
        appUsesNativeBackdrop &&
        nativeBackdropLayer != null &&
        !reduceTransparency &&
        !isPerformanceMode &&
        effectivePriority != VisualPerformancePriority.BATTERY_EFFICIENCY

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
        LocalNativeBackdropBlurHolder provides nativeBackdropHolder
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
                        animate = shouldAnimateDrift
                    )
                } else if (themeStyle == NetGateThemeStyle.MATERIAL_YOU_LITE) {
                    LiteTonalBackdropCanvas(
                        primary = primaryGlowState.value,
                        secondary = secondary,
                        isDark = isDark
                    )
                } else if (isDark && themeStyle == NetGateThemeStyle.LIQUID_GLASS) {
                    DarkObsidianLiquidBackdropCanvas(
                        isConnected = isFirewallActive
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
            // blur it. Static (no jitter), low alpha, mid-grey noise to break banding.
            if (blurConfig.style != BlurEngineStyle.OFF &&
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
                LocalOverlayLiquidState provides overlayLiquidState,
                LocalLiquidGlassHost provides "BACKDROP"
            ) {
                GlassUnderlayHost(
                    enabled = nativeCardUnderlayActive,
                    backgroundLayer = nativeBackdropLayer
                ) {
                    content()
                }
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
    val morphTeal = if (currentThemeStyle == NetGateThemeStyle.NETGATE_DEFAULT || useDynamicColor) secondary else LiquidGlassAqua
    val morphBlue = if (currentThemeStyle == NetGateThemeStyle.NETGATE_DEFAULT) tertiary else if (useDynamicColor) tertiary else LiquidGlassCyan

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
    liquidStateOverride: LiquidState? = null,
    glowAccent: Color? = null,
    diagnosticsSurfaceType: com.aistudio.netgate.ui.visual.diagnostics.VisualBlurSurfaceType =
        com.aistudio.netgate.ui.visual.diagnostics.VisualBlurSurfaceType.CARD,
    content: @Composable BoxScope.() -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    val blurConfig = LocalBlurEngineConfig.current
    val themeStyle = LocalThemeStyle.current
    val rawThemeStyle = LocalRawThemeStyle.current
    val isFuturisticGlass = rawThemeStyle.isFuturisticGlass
    val glassTokens = remember(rawThemeStyle, isDark) { glassTokensFor(rawThemeStyle, isDark) }
    val motionSpec = LocalExpressiveMotion.current
    val nativeBackdropHolder = LocalNativeBackdropBlurHolder.current
    val nativeBackdropOriginState = LocalNativeBackdropOrigin.current
    val capturePass = LocalGlassCapturePass.current
    val nativeDensity = LocalDensity.current
    val surfaceOffsetState = remember { mutableStateOf(Offset.Unspecified) }
    val useDynamicColor = LocalDynamicColorEnabled.current
    val effectivePriority = LocalEffectivePerformancePriority.current
    val isPerformanceMode = LocalPerformanceMode.current
    val reduceTransparency by rememberReduceTransparencyState()
    val activeLiquidState = liquidStateOverride ?: LocalBackdropLiquidState.current
    val isBatteryEfficiency = effectivePriority == VisualPerformancePriority.BATTERY_EFFICIENCY
    val useFletchLiquid = !reduceTransparency &&
        !isPerformanceMode &&
        effectivePriority.allowRefraction &&
        liquidGlassActive(themeStyle, blurConfig.style) &&
        activeLiquidState != null
    val isMorph = blurConfig.style == BlurEngineStyle.MORPH
    val reducedMotion = LocalReducedMotion.current
    val motionActive by rememberMotionActive(blurConfig.animateMotion)
    val shouldAnimateDrift = motionActive && !reducedMotion &&
        !isPerformanceMode &&
        effectivePriority.allowContinuousBackgroundMotion &&
        blurConfig.style != BlurEngineStyle.OFF &&
        themeStyle != NetGateThemeStyle.MATERIAL_YOU_LITE
    val driftProgressState = rememberLifecycleMotionProgress(
        active = shouldAnimateDrift,
        durationMillis = when {
            blurConfig.style == BlurEngineStyle.MORPH -> 13_000
            blurConfig.style == BlurEngineStyle.LIQUID_GLASS -> 11_000
            themeStyle == NetGateThemeStyle.LIQUID_GLASS -> 14_000
            else -> 18_000
        },
        initialPhase = 0.14f,
        label = "frostedSurfaceDrift"
    )
    val intensityScale = (blurConfig.intensity * effectivePriority.blurRadiusScale).coerceIn(0.32f, 1.55f)
    val material = GlassMaterialResolver.resolve(blurConfig.style, blurConfig.themeStyle)
    val materialProfile = material.profile
    // The material plan is the single source for effect strengths consumed below; this keeps
    // tint/transparency/saturation/lighting/texture independently configurable per material.
    val materialPlan = com.aistudio.netgate.ui.visual.materials.GlassMaterialRenderers
        .forKind(material.kind)
        .plan(materialProfile)
    val materialKnobs = materialPlan.signatureKnobs(isDark)
    val nativeBackdropRadiusPx = if (nativeBackdropHolder == null ||
        useFletchLiquid ||
        blurConfig.style == BlurEngineStyle.OFF ||
        effectivePriority == VisualPerformancePriority.BATTERY_EFFICIENCY ||
        reduceTransparency || isPerformanceMode
    ) 0f else with(nativeDensity) { (blurConfig.style.modalBlurDp * intensityScale).dp.toPx() }
    val diagnosticsSurfaceId = remember { "FrostedSurface-${java.util.UUID.randomUUID()}" }
    val surfaceOffset = surfaceOffsetState.value
    val backdropOrigin = nativeBackdropOriginState.value
    val nativeBackdropReady = nativeBackdropRadiusPx > 0f &&
        nativeBackdropHolder != null &&
        surfaceOffset != Offset.Unspecified &&
        backdropOrigin != Offset.Unspecified
    val diagnosticsBackend = when {
        blurConfig.style == BlurEngineStyle.OFF -> VisualBlurBackend.NONE
        useFletchLiquid -> VisualBlurBackend.FLETCH_LIQUID
        nativeBackdropReady -> VisualBlurBackend.NATIVE_BACKDROP_BLUR
        else -> VisualBlurBackend.TINT_ONLY
    }
    val diagnosticsBlurActive = useFletchLiquid || nativeBackdropReady
    val diagnosticsCaptureAvailable = if (blurConfig.style == BlurEngineStyle.LIQUID_GLASS) {
        activeLiquidState != null
    } else null
    val diagnosticsRenderPath = com.aistudio.netgate.ui.visual.resolver.GlassFallbackResolver.resolve(
        requestedStyle = blurConfig.style,
        performanceMode = isPerformanceMode,
        batteryEfficiency = isBatteryEfficiency,
        reduceTransparency = reduceTransparency,
        blurAllowedForTheme = isBlurAllowedForTheme(themeStyle, blurConfig.style, false),
        fletchLiquidActive = useFletchLiquid,
        nativeCaptureAvailable = nativeBackdropReady,
        allowRefraction = effectivePriority.allowRefraction
    ).path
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
        allowRefraction = effectivePriority.allowRefraction,
        renderPath = diagnosticsRenderPath
    )
    LaunchedEffect(
        blurConfig.style,
        useFletchLiquid,
        nativeBackdropReady,
        surfaceOffset,
        backdropOrigin,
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
    // TEMPORARY DIAGNOSTIC (log only; rendering behaviour is untouched).
    val liquidDiagBackdrop = LocalBackdropLiquidState.current
    val liquidDiagOverlay = LocalOverlayLiquidState.current
    val liquidDiagHost = LocalLiquidGlassHost.current
    LaunchedEffect(
        blurConfig.style,
        themeStyle,
        rawThemeStyle,
        useFletchLiquid,
        activeLiquidState != null,
        reduceTransparency,
        isPerformanceMode,
        effectivePriority
    ) {
        if (diagnosticsSurfaceType == VisualBlurSurfaceType.CARD) {
            val liquidBlurAllowed = isBlurAllowedForTheme(themeStyle, blurConfig.style, false)
            LiquidGlassRuntimeDiagnostics.log(
                surface = "CARD",
                host = liquidDiagHost,
                selectedStyle = blurConfig.style.name,
                themeStyle = themeStyle.name,
                rawThemeStyle = rawThemeStyle.name,
                priority = effectivePriority.name,
                blurAllowedForTheme = liquidBlurAllowed,
                isBlurActive = liquidBlurAllowed &&
                    blurConfig.style != BlurEngineStyle.OFF &&
                    !isPerformanceMode &&
                    !reduceTransparency,
                liquidStyleActive = liquidGlassActive(themeStyle, blurConfig.style),
                useFletchLiquid = useFletchLiquid,
                surfaceLiquidState = activeLiquidState != null,
                localBackdropLiquid = liquidDiagBackdrop != null,
                localOverlayLiquid = liquidDiagOverlay != null,
                allowRefraction = effectivePriority.allowRefraction,
                reduceTransparency = reduceTransparency,
                isPerformanceMode = isPerformanceMode,
                backend = diagnosticsBackend.name,
                renderPath = diagnosticsRenderPath.name,
                fallbackReason = visualBlurFallbackReason(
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
            )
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
        NetGateThemeStyle.LIQUID_GLASS -> if (useFletchLiquid) {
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
        NetGateThemeStyle.NETGATE_DEFAULT,
        NetGateThemeStyle.NEON_AURORA,
        NetGateThemeStyle.SOLAR_FLARE,
        NetGateThemeStyle.QUANTUM_ICE,
        NetGateThemeStyle.MIDNIGHT_GLASS,
        NetGateThemeStyle.COSMIC_NEBULA -> if (isDark) {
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

    val isHueTheme = themeStyle == NetGateThemeStyle.NETGATE_DEFAULT ||
        themeStyle == NetGateThemeStyle.LIQUID_GLASS
    val isSoftAccentTint = tintColor != null && tintColor.alpha <= 0.25f
    val explicitTint = if (tintColor != null && !isSoftAccentTint) tintColor else null
    val resolvedAccent: Color? = borderAccent
        ?: if (!isHueTheme && isSoftAccentTint) tintColor?.copy(alpha = 0.45f) else null
    val washSource: Color? = if (isHueTheme && explicitTint == null) {
        borderAccent ?: if (isSoftAccentTint) tintColor else null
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
    // Native-blurred cards get a style-specific tint over the real backdrop instead of the old
    // 0.60-0.74 opaque Surface fill that hid the blur. Liquid Fletch and Off keep their paths.
    val nativeCardTintFill = glassFill.copy(
        alpha = if (blurConfig.style == BlurEngineStyle.OFF) targetAlpha else nativeCardTintAlpha(blurConfig.style, isDark)
    )

    val priorityHighlightScale = when {
        reduceTransparency -> 0.22f
        effectivePriority == VisualPerformancePriority.VISUAL_QUALITY -> 1.15f
        effectivePriority == VisualPerformancePriority.BATTERY_EFFICIENCY -> 0.65f
        else -> 1.0f
    }
    val sheenStrength = when (themeStyle) {
        NetGateThemeStyle.MATERIAL_YOU_LITE -> 0.15f
        NetGateThemeStyle.MATERIAL_3_EXPRESSIVE -> (blurConfig.style.highlightStrength * 0.85f).coerceIn(0.25f, 1.10f)
        NetGateThemeStyle.LIQUID_GLASS -> (blurConfig.style.highlightStrength * 0.90f).coerceIn(0.35f, 1.10f)
        NetGateThemeStyle.NETGATE_DEFAULT,
        NetGateThemeStyle.NEON_AURORA,
        NetGateThemeStyle.SOLAR_FLARE,
        NetGateThemeStyle.QUANTUM_ICE,
        NetGateThemeStyle.MIDNIGHT_GLASS,
        NetGateThemeStyle.COSMIC_NEBULA -> blurConfig.style.highlightStrength
    } * priorityHighlightScale

    val isLiquidObsidianDark = isDark && themeStyle == NetGateThemeStyle.LIQUID_GLASS &&
        blurConfig.style == BlurEngineStyle.LIQUID_GLASS
    val isLiquidObsidianActive = resolvedAccent != null || glowAccent != null

    val outlineColor = MaterialTheme.colorScheme.outline
    val morphAccentPrimary = MaterialTheme.colorScheme.primary
    val morphAccentSecondary = if (useDynamicColor || themeStyle == NetGateThemeStyle.NETGATE_DEFAULT) {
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
            themeStyle == NetGateThemeStyle.LIQUID_GLASS &&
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
            themeStyle == NetGateThemeStyle.LIQUID_GLASS &&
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
                        Color.White.copy(alpha = 0.96f),
                        outlineColor.copy(alpha = 0.34f)
                    )
                )
            }
        }
    }

    val liquidObsidianBodyBrush = remember(
        isLiquidObsidianDark,
        isLiquidObsidianActive,
        isFuturisticGlass,
        glassTokens,
        washSource,
        isDark,
        useFletchLiquid
    ) {
        when {
            isLiquidObsidianDark && isLiquidObsidianActive -> Brush.verticalGradient(
                colors = listOf(
                    LiquidGlassActiveSurface.copy(alpha = 0.58f),
                    LiquidGlassActiveSurfaceMid.copy(alpha = 0.78f),
                    LiquidGlassActiveSurfaceBottom.copy(alpha = 0.92f)
                )
            )
            isLiquidObsidianDark -> Brush.verticalGradient(
                colors = listOf(
                    LiquidGlassDarkSurface.copy(alpha = 0.64f),
                    LiquidGlassDarkSurfaceMid.copy(alpha = 0.84f),
                    LiquidGlassDarkBg.copy(alpha = 0.95f)
                )
            )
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

    val sheenBrush = remember(isDark, sheenStrength, themeStyle, isMorph, isLiquidObsidianDark) {
        if (isLiquidObsidianDark || (themeStyle == NetGateThemeStyle.MATERIAL_YOU_LITE && !isMorph)) {
            Brush.verticalGradient(colors = listOf(Color.Transparent, Color.Transparent))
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

    val glintModifier = if (!isLiquidObsidianDark &&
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
    } else if ((themeStyle == NetGateThemeStyle.LIQUID_GLASS && blurConfig.style == BlurEngineStyle.LIQUID_GLASS) || isMorph) {
        (blurConfig.style.borderWidthDp * 1.05f).dp
    } else {
        blurConfig.style.borderWidthDp.dp
    }

    Surface(
        modifier = Modifier
            .glassCaptureSkipOverlay(capturePass)
            .then(modifier)
            .then(
                if (glowAccent != null) {
                    Modifier.glassGlow(color = glowAccent, shape = shape)
                } else {
                    Modifier
                }
            )
            .then(
                                    if (pressFeedback) {
                        Modifier.expressiveLiquidTouch()
                    } else {
                    Modifier
                }
            )
            .then(
                if (useFletchLiquid) {
                    val fletchTint = when {
                        isLiquidObsidianDark -> liquidObsidianHazeTint.copy(alpha = 0.22f)
                        isFuturisticGlass -> glassTokens.glassFillTop.copy(alpha = if (isDark) 0.52f else 0.68f)
                        else -> glassFill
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
                Modifier.nativeBackdropBlur(
                    holder = nativeBackdropHolder,
                    shape = shape,
                    surfaceOffsetState = surfaceOffsetState,
                    backdropOriginState = nativeBackdropOriginState,
                    radiusPx = nativeBackdropRadiusPx,
                    saturation = materialProfile.backdropSaturation,
                    surfaceType = diagnosticsSurfaceType,
                    isCapturePass = { capturePass.isCapturingUnderlay }
                )
            )
            .onGloballyPositioned { coords ->
                surfaceOffsetState.value = coords.positionInWindow()
            },
        shape = shape,
        color = if (useFletchLiquid || isLiquidObsidianDark || isFuturisticGlass || nativeBackdropRadiusPx > 0f) {
            Color.Transparent
        } else {
            glassFill
        },
        shadowElevation = elevation,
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
                        if (nativeBackdropRadiusPx > 0f) {
                            Modifier.background(nativeCardTintFill)
                        } else {
                            Modifier
                        }
                    )
                    .then(
                        if (isLiquidObsidianDark) {
                            Modifier
                        } else if (useFletchLiquid &&
                            effectivePriority.allowRefraction &&
                            !reduceTransparency &&
                            !isPerformanceMode
                        ) {
                            Modifier.liquidGlassRefractionEdge(
                                enabled = true,
                                shape = shape
                            )
                        } else {
                            Modifier.frostedChromaticEdge(
                                shape = shape,
                                borderAccent = resolvedAccent
                            )
                        }
                    )
                    .background(sheenBrush)
                    .then(
                        // OFF stays genuinely non-blurred: no material signature is drawn for it.
                        if (blurConfig.style == BlurEngineStyle.OFF || isLiquidObsidianDark) {
                            Modifier
                        } else {
                            Modifier.glassMaterialSignature(
                                material = material,
                                signature = GlassSignature(
                                    isDark = isDark,
                                    accent = resolvedAccent ?: MaterialTheme.colorScheme.primary,
                                    secondary = MaterialTheme.colorScheme.secondary,
                                    motionProgress = { if (blurConfig.style == BlurEngineStyle.MORPH) driftProgressState.value else 0f },
                                    intensityScale = intensityScale,
                                    tintStrength = materialKnobs.tint,
                                    transparency = materialKnobs.transparency,
                                    saturation = materialKnobs.saturation,
                                    lighting = materialKnobs.lighting,
                                    texture = materialKnobs.texture
                                )
                            )
                        }
                    )
                    .then(glintModifier)
            ) {
                if (enableOpticalFrostLayer && !useFletchLiquid && blurConfig.style == BlurEngineStyle.LIQUID_GLASS) {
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
    content: @Composable BoxScope.() -> Unit
) {
    val themeStyle = LocalThemeStyle.current
    val blurConfig = LocalBlurEngineConfig.current
    val isDark = LocalIsDarkTheme.current
    val useDynamicColor = LocalDynamicColorEnabled.current
    val effectivePriority = LocalEffectivePerformancePriority.current
    val reducedMotion = LocalReducedMotion.current
    val isPerformanceMode = LocalPerformanceMode.current
    val reduceTransparency by rememberReduceTransparencyState()
    val sheetSurfaceColor = MaterialTheme.colorScheme.surfaceContainerLow
    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.secondary
    val tertiaryColor = MaterialTheme.colorScheme.tertiary
    val intensityScale = (blurConfig.intensity * effectivePriority.blurRadiusScale).coerceIn(0.32f, 1.55f)
    val isMorph = blurConfig.style == BlurEngineStyle.MORPH
    val isBatteryEfficiency = effectivePriority == VisualPerformancePriority.BATTERY_EFFICIENCY
    val sheetMaterialProfile = GlassMaterialResolver
        .resolve(blurConfig.style, blurConfig.themeStyle).profile
    val sheetMaterial = GlassMaterialResolver.resolve(blurConfig.style, blurConfig.themeStyle)

    val sheetLiquidState = rememberBackdropCapture(
        !reduceTransparency &&
            !isPerformanceMode &&
            effectivePriority.allowRefraction &&
            liquidGlassActive(themeStyle, blurConfig.style) &&
            blurConfig.style != BlurEngineStyle.OFF
    )

    val motionActive by rememberMotionActive(blurConfig.animateMotion)
    val sheetMotionActive = motionActive &&
        !reducedMotion &&
        !isPerformanceMode &&
        effectivePriority.allowContinuousBackgroundMotion &&
        blurConfig.style != BlurEngineStyle.OFF &&
        themeStyle != NetGateThemeStyle.MATERIAL_YOU_LITE
    val progressState = rememberLifecycleMotionProgress(
        active = sheetMotionActive,
        durationMillis = if (isMorph) 14_000 else 18_000,
        initialPhase = 0.22f,
        label = "frostedSheetDrift"
    )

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

    // Keep sheet scrim solid enough that main-screen animations/cards never ghost through Soft Glass or Ultra Frost.
    val basePresetSheetAlpha = (0.955f + 0.038f * sheetMaterialProfile.tintAlpha(isDark))
        .coerceIn(0.955f, 0.992f)
    val baseSheetAlpha = when {
        reduceTransparency -> 0.99f
        isBatteryEfficiency -> (basePresetSheetAlpha + 0.02f).coerceAtMost(0.99f)
        else -> basePresetSheetAlpha
    }

    val sheetTopShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(sheetTopShape)
            .background(sheetSurfaceColor.copy(alpha = baseSheetAlpha))
            .then(
                if (sheetLiquidState != null) {
                    Modifier.glassCaptureRoot(sheetLiquidState)
                } else {
                    Modifier
                }
            )
            .then(
                if (blurConfig.style == BlurEngineStyle.OFF) {
                    Modifier
                } else {
                    Modifier.glassMaterialSignature(
                        material = sheetMaterial,
                        signature = GlassSignature(
                            isDark = isDark,
                            accent = primaryColor,
                            secondary = secondaryColor,
                            motionProgress = { if (blurConfig.style == BlurEngineStyle.MORPH) progressState.value else 0f },
                            intensityScale = intensityScale
                        )
                    )
                }
            )
    ) {
        if (showMesh) {
            val meshAlpha = if (blurConfig.style == BlurEngineStyle.OFF) {
                0f
            } else {
                (sheetMaterialProfile.edgeLighting * (if (isDark) 0.16f else 0.14f) *
                    intensityScale.coerceAtMost(1.20f) * (if (isBatteryEfficiency) 0.65f else 1f))
                    .coerceAtMost(0.22f)
            }
            val sheetLiquidStyle = themeStyle == NetGateThemeStyle.LIQUID_GLASS &&
                blurConfig.style == BlurEngineStyle.LIQUID_GLASS
            val isLiquidObsidianSheet = isDark && sheetLiquidStyle
            val c1 = when {
                isLiquidObsidianSheet -> LiquidGlassActiveGlowPrimary
                isMorph -> primaryColor
                sheetLiquidStyle -> LiquidGlassCyan
                else -> primaryColor
            }
            val c2 = when {
                isLiquidObsidianSheet -> LiquidGlassCyan
                isMorph -> secondaryColor
                sheetLiquidStyle -> LiquidGlassAqua
                else -> secondaryColor
            }
            val c3 = when {
                isLiquidObsidianSheet -> LiquidGlassTopLeftSheen
                sheetLiquidStyle -> com.aistudio.netgate.ui.theme.LiquidGlassPrismViolet
                else -> tertiaryColor
            }

            Canvas(
                modifier = Modifier
                    .matchParentSize()
            ) {
                val p = progressState.value * 2.0 * PI
                val dx = sin(p).toFloat() * size.width * 0.06f
                val dy = cos(p * 0.85).toFloat() * size.height * 0.05f

                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            sheetSurfaceColor.copy(alpha = (baseSheetAlpha * 0.94f).coerceIn(0.90f, 0.98f)),
                            sheetSurfaceColor.copy(alpha = (baseSheetAlpha * 0.98f).coerceIn(0.94f, 0.99f))
                        )
                    )
                )
                val fullRadius = size.maxDimension.coerceAtLeast(1f) * 1.05f
                val center1 = Offset(size.width * 0.16f + dx, size.height * 0.14f + dy)
                drawRect(
                    brush = Brush.radialGradient(
                        colorStops = arrayOf(
                            0.0f to c1.copy(alpha = meshAlpha),
                            0.48f to c1.copy(alpha = meshAlpha * 0.35f),
                            1.0f to Color.Transparent
                        ),
                        center = center1,
                        radius = fullRadius
                    )
                )
                val center2 = Offset(size.width * 0.88f - dx, size.height * 0.44f + dy)
                drawRect(
                    brush = Brush.radialGradient(
                        colorStops = arrayOf(
                            0.0f to c2.copy(alpha = meshAlpha * 0.82f),
                            0.48f to c2.copy(alpha = meshAlpha * 0.28f),
                            1.0f to Color.Transparent
                        ),
                        center = center2,
                        radius = fullRadius * 0.95f
                    )
                )
                val center3 = Offset(size.width * 0.28f - dy, size.height * 0.84f - dx)
                drawRect(
                    brush = Brush.radialGradient(
                        colorStops = arrayOf(
                            0.0f to c3.copy(alpha = meshAlpha * 0.70f),
                            0.48f to c3.copy(alpha = meshAlpha * 0.22f),
                            1.0f to Color.Transparent
                        ),
                        center = center3,
                        radius = fullRadius * 0.95f
                    )
                )
                if (effectivePriority.allowNoiseGrain && blurConfig.style.grainStrength > 0f) {
                    drawRect(
                        brush = ditherBrush,
                        alpha = (blurConfig.style.grainStrength * 0.85f).coerceIn(0.04f, 0.18f)
                    )
                }
            }
        }

        // Subtle glass rim highlight along sheet top curve
        Box(
            modifier = Modifier
                .matchParentSize()
                .frostedChromaticEdge(shape = sheetTopShape)
        )

        val clearedBackdropOrigin = remember { mutableStateOf(Offset.Unspecified) }
        val clearedContentOrigin = remember { mutableStateOf(Offset.Unspecified) }
        CompositionLocalProvider(
            LocalBackdropLiquidState provides sheetLiquidState,
            LocalOverlayLiquidState provides null,
            LocalLiquidGlassHost provides "SHEET",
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
fun FrostedAlertDialog(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    dismissButton: (@Composable () -> Unit)? = null,
    icon: (@Composable () -> Unit)? = null,
    title: (@Composable () -> Unit)? = null,
    text: (@Composable () -> Unit)? = null,
    shape: Shape = RoundedCornerShape(26.dp),
    containerColor: Color? = null,
    iconContentColor: Color = MaterialTheme.colorScheme.secondary,
    titleContentColor: Color = MaterialTheme.colorScheme.onSurface,
    textContentColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    properties: DialogProperties = DialogProperties()
) {
    Dialog(
        onDismissRequest = onDismissRequest,
        properties = properties
    ) {
        val clearedBackdropOrigin = remember { mutableStateOf(Offset.Unspecified) }
        val clearedContentOrigin = remember { mutableStateOf(Offset.Unspecified) }
        // Clear cross-window liquid & native backdrop state so FrostedSurface inside Dialog renders crisp optical glass
        CompositionLocalProvider(
            LocalBackdropLiquidState provides null,
            LocalOverlayLiquidState provides null,
            LocalLiquidGlassHost provides "DIALOG",
            LocalNativeBackdropBlurHolder provides null,
            LocalNativeBackdropLayer provides null,
            LocalNativeContentLayer provides null,
            LocalNativeBackdropOrigin provides clearedBackdropOrigin,
            LocalNativeContentOrigin provides clearedContentOrigin
        ) {
                            FrostedSurface(
                    modifier = modifier
                        .fillMaxWidth()
                        .widthIn(min = 280.dp, max = 440.dp),
                    diagnosticsSurfaceType = com.aistudio.netgate.ui.visual.diagnostics.VisualBlurSurfaceType.DIALOG,
                shape = shape,
                tintColor = containerColor,
                elevation = 16.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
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
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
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

@Composable
fun FrostedSheetDragHandle(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 12.dp, bottom = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(width = 36.dp, height = 4.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f))
        )
    }
}
