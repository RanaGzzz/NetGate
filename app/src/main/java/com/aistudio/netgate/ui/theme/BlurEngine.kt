package com.aistudio.netgate.ui.theme

import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.RenderEffect as AndroidRenderEffect
import android.graphics.Shader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.lerp as lerpDp
import androidx.compose.ui.util.lerp as lerpFloat
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.aistudio.netgate.data.model.BlurEngineStyle
import com.aistudio.netgate.data.model.NetGateThemeStyle
import com.aistudio.netgate.data.model.isQuantumPrism
import io.github.fletchmckee.liquid.LiquidState
import kotlin.math.roundToInt

import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner

import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.withInfiniteAnimationFrameNanos
import com.aistudio.netgate.data.model.VisualPerformancePriority
import com.aistudio.netgate.ui.visual.engine.BlurRenderer.glassBackdropBlur
import kotlinx.coroutines.isActive

data class BlurEngineConfig(
    val style: BlurEngineStyle = BlurEngineStyle.LIQUID_GLASS,
    val intensity: Float = 1.0f,
    val animateMotion: Boolean = true,
    val themeStyle: NetGateThemeStyle = NetGateThemeStyle.NETGATE_DEFAULT,
    val useDynamicColor: Boolean = false,
    val performancePriority: VisualPerformancePriority = VisualPerformancePriority.BALANCED
)

data class ExpressiveMotionSpec(
    val themeStyle: NetGateThemeStyle = NetGateThemeStyle.NETGATE_DEFAULT,
    val blurStyle: BlurEngineStyle = BlurEngineStyle.OFF,
    val spatialDampingRatio: Float = themeStyle.springDampingRatio,
    val spatialStiffness: Float = themeStyle.springStiffness,
    val enableRefractionShader: Boolean = liquidGlassActive(themeStyle, blurStyle),
    val enablePrismEdges: Boolean = themeStyle == NetGateThemeStyle.LIQUID_OBSIDIAN && blurStyle == BlurEngineStyle.LIQUID_GLASS,
    val enableCornerGlints: Boolean = themeStyle == NetGateThemeStyle.LIQUID_OBSIDIAN && blurStyle == BlurEngineStyle.LIQUID_GLASS,
    val enableLiquidTouchPhysics: Boolean =
        themeStyle == NetGateThemeStyle.LIQUID_OBSIDIAN ||
            themeStyle == NetGateThemeStyle.MATERIAL_3_EXPRESSIVE
)

/**
 * Refractive "liquid" rendering is driven ONLY by the selected blur engine style. The theme (colours,
 * palette) must never force the liquid pipeline onto Soft/Frosted/Acrylic/Ultra Frost/Morph, otherwise
 * every blur choice looks identical. Material You Lite never uses blur.
 */
fun liquidGlassActive(themeStyle: NetGateThemeStyle, blurStyle: BlurEngineStyle): Boolean =
    blurStyle == BlurEngineStyle.LIQUID_GLASS && themeStyle != NetGateThemeStyle.MATERIAL_YOU_LITE

/**
 * Material You Lite disables blur unless an explicit non-Liquid override asks for a native material.
 * Liquid Glass is never allowed there, even through an explicit navigation override.
 */
fun isBlurAllowedForTheme(
    themeStyle: NetGateThemeStyle,
    blurStyle: BlurEngineStyle,
    hasExplicitOverride: Boolean
): Boolean = themeStyle != NetGateThemeStyle.MATERIAL_YOU_LITE ||
    (hasExplicitOverride && blurStyle != BlurEngineStyle.LIQUID_GLASS)

val LocalBlurEngineConfig = staticCompositionLocalOf { BlurEngineConfig() }
val LocalExpressiveMotion = staticCompositionLocalOf { ExpressiveMotionSpec() }
val LocalBackdropLiquidState = staticCompositionLocalOf<LiquidState?> { null }
val LocalOverlayLiquidState = staticCompositionLocalOf<LiquidState?> { null }
val LocalPerformanceMode = staticCompositionLocalOf { false }
val LocalVisualPerformancePriority = staticCompositionLocalOf { VisualPerformancePriority.BALANCED }
val LocalEffectivePerformancePriority = staticCompositionLocalOf { VisualPerformancePriority.BALANCED }
val LocalReducedMotion = staticCompositionLocalOf { false }
internal val LocalReduceTransparencyState = staticCompositionLocalOf<State<Boolean>?> { null }
internal val LocalMotionActiveState = staticCompositionLocalOf<State<Boolean>?> { null }
val LocalAnimationPolicy = staticCompositionLocalOf { animationPolicyFor(VisualPerformancePriority.BALANCED, false, true) }
internal val LocalSystemRemoveAnimations = staticCompositionLocalOf<Boolean?> { null }

fun resolveEffectivePerformancePriority(
    savedPriority: VisualPerformancePriority,
    reduceTransparency: Boolean,
    blurSupported: Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S,
    recommendedPriority: VisualPerformancePriority = VisualPerformancePriority.BALANCED
): VisualPerformancePriority = when {
    reduceTransparency -> VisualPerformancePriority.BATTERY_EFFICIENCY
    !blurSupported && savedPriority == VisualPerformancePriority.VISUAL_QUALITY ->
        VisualPerformancePriority.BALANCED
    savedPriority == VisualPerformancePriority.AUTO ->
        resolveEffectivePerformancePriority(
            savedPriority = recommendedPriority,
            reduceTransparency = reduceTransparency,
            blurSupported = blurSupported
        )
    else -> savedPriority
}

data class AnimationPolicy(
    val priority: VisualPerformancePriority,
    val reducedMotion: Boolean,
    val motionActive: Boolean,
    val durationScale: Float,
    val glowMultiplier: Float,
    val allowDecorativeGlow: Boolean,
    val allowContinuousMotion: Boolean,
    val allowInfiniteAnimations: Boolean
) {
    val canAnimate: Boolean get() = motionActive && !reducedMotion
    val decorativeGlowEnabled: Boolean get() = canAnimate && allowDecorativeGlow
    val continuousMotionEnabled: Boolean get() = canAnimate && allowContinuousMotion
    val infiniteAnimationsEnabled: Boolean get() = canAnimate && allowInfiniteAnimations
}

fun resolveEffectiveVisualPerformancePriority(
    savedPriority: VisualPerformancePriority,
    reduceTransparency: Boolean,
    blurSupported: Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S,
    recommendedPriority: VisualPerformancePriority = VisualPerformancePriority.BALANCED
): VisualPerformancePriority =
    resolveEffectivePerformancePriority(savedPriority, reduceTransparency, blurSupported, recommendedPriority)

fun animationPolicyFor(
    priority: VisualPerformancePriority,
    reducedMotion: Boolean,
    motionActive: Boolean
): AnimationPolicy {
    val canAnimate = motionActive && !reducedMotion
    return AnimationPolicy(
        priority = priority,
        reducedMotion = reducedMotion,
        motionActive = motionActive,
        durationScale = priority.motionDurationScale,
        glowMultiplier = priority.glowMultiplier,
        allowDecorativeGlow = priority.allowAnimatedGlows && canAnimate,
        allowContinuousMotion = priority.allowContinuousBackgroundMotion && canAnimate,
        allowInfiniteAnimations = priority != VisualPerformancePriority.BATTERY_EFFICIENCY && canAnimate
    )
}

object MotionTokens {
    fun screenDurationMillis(
        priority: VisualPerformancePriority = VisualPerformancePriority.BALANCED,
        isReducedMotion: Boolean = false
    ): Int {
        if (isReducedMotion) return 0
        return (260f * priority.motionDurationScale).roundToInt().coerceIn(140, 320)
    }

    fun stateDurationMillis(
        priority: VisualPerformancePriority = VisualPerformancePriority.BALANCED,
        isReducedMotion: Boolean = false
    ): Int {
        if (isReducedMotion) return 0
        return (180f * priority.motionDurationScale).roundToInt().coerceIn(90, 220)
    }

    fun <T> emphasisSpring(
        priority: VisualPerformancePriority = VisualPerformancePriority.BALANCED,
        damping: Float = 0.72f,
        stiffness: Float = 420f,
        isReducedMotion: Boolean = false
    ): FiniteAnimationSpec<T> {
        if (isReducedMotion) return snap()
        return when (priority) {
            VisualPerformancePriority.BATTERY_EFFICIENCY -> tween(
                durationMillis = 120,
                easing = FastOutSlowInEasing
            )
            VisualPerformancePriority.BALANCED -> spring(
                dampingRatio = damping.coerceAtLeast(0.76f),
                stiffness = (stiffness * 1.05f).coerceIn(320f, 650f)
            )
            VisualPerformancePriority.VISUAL_QUALITY -> spring(
                dampingRatio = damping,
                stiffness = stiffness
            )
            VisualPerformancePriority.AUTO -> spring(
                dampingRatio = damping.coerceAtLeast(0.76f),
                stiffness = (stiffness * 1.05f).coerceIn(320f, 650f)
            )
        }
    }

    fun <T> emphasisSpring(
        themeStyle: NetGateThemeStyle,
        priority: VisualPerformancePriority = VisualPerformancePriority.BALANCED,
        isReducedMotion: Boolean = false
    ): FiniteAnimationSpec<T> = emphasisSpring(
        priority = priority,
        damping = 0.72f,
        stiffness = 420f,
        isReducedMotion = isReducedMotion
    )

    fun <T> cleanTween(
        durationMillis: Int,
        priority: VisualPerformancePriority = VisualPerformancePriority.BALANCED,
        isReducedMotion: Boolean = false
    ): FiniteAnimationSpec<T> {
        if (isReducedMotion || durationMillis <= 0) return snap()
        val scaled = (durationMillis * priority.motionDurationScale).roundToInt().coerceAtLeast(60)
        return tween(durationMillis = scaled, easing = FastOutSlowInEasing)
    }
}

@Immutable
data class GlassBlurStyle(
    val blurStyle: BlurEngineStyle,
    val themeStyle: NetGateThemeStyle,
    val isDark: Boolean,
    val blurSupported: Boolean,
    val isBlurActive: Boolean,
    val isReducedMotion: Boolean,
    val isPerformanceFallback: Boolean,
    val useFletchLiquid: Boolean,
    val liquidState: LiquidState?,
    val containerBlurDp: Dp,
    val navBlurDp: Dp,
    val liquidFrostDp: Dp,
    val saturation: Float,
    val containerColor: Color,
    val containerBorderColor: Color,
    val containerBorderWidth: Dp,
    val menuColor: Color,
    val menuBorderColor: Color,
    val indicatorColor: Color,
    val activeContentColor: Color,
    val inactiveContentColor: Color,
    val activeBadgeBgColor: Color,
    val activeBadgeTextColor: Color,
    val inactiveBadgeBgColor: Color,
    val inactiveBadgeTextColor: Color,
    val accentColor: Color,
    val styleTransitionMillis: Int,
    val indicatorTransitionMillis: Int
)

fun BlurEngineStyle.liquidFrostDp(intensity: Float = 1f): Dp = when (this) {
    BlurEngineStyle.OFF -> 0.dp
    BlurEngineStyle.SOFT_GLASS -> (8f * intensity).dp
    BlurEngineStyle.ACRYLIC_PRO -> (14f * intensity).dp
    BlurEngineStyle.ULTRA_FROST -> (20f * intensity).dp
    BlurEngineStyle.FROSTED_GLASS -> (22f * intensity).dp
    BlurEngineStyle.MORPH -> (24f * intensity).dp
    BlurEngineStyle.LIQUID_GLASS -> (4.5f * intensity).dp
}

fun BlurEngineStyle.navLiquidFrostDp(intensity: Float = 1f): Dp = when (this) {
    BlurEngineStyle.OFF -> 0.dp
    BlurEngineStyle.SOFT_GLASS -> (6f * intensity).dp
    BlurEngineStyle.ACRYLIC_PRO -> (10f * intensity).dp
    BlurEngineStyle.ULTRA_FROST -> (15f * intensity).dp
    BlurEngineStyle.FROSTED_GLASS -> (16f * intensity).dp
    BlurEngineStyle.MORPH -> (18f * intensity).dp
    BlurEngineStyle.LIQUID_GLASS -> (3.0f * intensity).dp
}

/**
 * Observes both Lifecycle resumed state and Android's "Remove animations" accessibility setting
 * (`ANIMATOR_DURATION_SCALE == 0f`) so ambient background & glass animations pause when backgrounded
 * and fall back to a static composition when animations are disabled.
 */
@Composable
fun rememberMotionActive(animateMotion: Boolean): State<Boolean> {
    if (!animateMotion) {
        return remember { mutableStateOf(false) }
    }
    LocalMotionActiveState.current?.let { return it }
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val initialReduced = remember(context) { isSystemRemoveAnimationsEnabled(context) }

    // Lifecycle.currentState must not be read during composition: doing so never observes later
    // changes. The DisposableEffect below seeds the real value, and it runs before the first frame.
    val isResumed = remember { mutableStateOf(false) }
    val isReducedMotion = remember { mutableStateOf(initialReduced) }
    val activeState = remember { mutableStateOf(false) }

    DisposableEffect(lifecycleOwner, animateMotion) {
        isResumed.value = lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
        activeState.value = animateMotion && isResumed.value && !isReducedMotion.value
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> isResumed.value = true
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> isResumed.value = false
                else -> Unit
            }
            activeState.value = animateMotion && isResumed.value && !isReducedMotion.value
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    DisposableEffect(context, animateMotion) {
        val resolver = context.contentResolver
        val contentObserver = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                isReducedMotion.value = isSystemRemoveAnimationsEnabled(context)
                activeState.value = animateMotion && isResumed.value && !isReducedMotion.value
            }
        }
        runCatching {
            resolver.registerContentObserver(
                Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE),
                false,
                contentObserver
            )
        }
        onDispose {
            runCatching { resolver.unregisterContentObserver(contentObserver) }
        }
    }

    return activeState
}

fun isSystemRemoveAnimationsEnabled(context: android.content.Context): Boolean {
    return runCatching {
        Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f
        ) == 0f
    }.getOrDefault(false)
}

fun isSystemReduceTransparencyEnabled(context: android.content.Context): Boolean {
    return runCatching {
        Settings.Secure.getInt(context.contentResolver, "reduce_transparency", 0) == 1 ||
            Settings.Secure.getInt(context.contentResolver, "high_text_contrast_enabled", 0) == 1
    }.getOrDefault(false)
}

@Composable
fun rememberReduceTransparencyState(): State<Boolean> {
    LocalReduceTransparencyState.current?.let { return it }
    val context = LocalContext.current
    val state = remember(context) { mutableStateOf(isSystemReduceTransparencyEnabled(context)) }
    DisposableEffect(context) {
        val resolver = context.contentResolver
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                state.value = isSystemReduceTransparencyEnabled(context)
            }
        }
        runCatching {
            resolver.registerContentObserver(
                Settings.Secure.getUriFor("reduce_transparency"),
                false,
                observer
            )
            resolver.registerContentObserver(
                Settings.Secure.getUriFor("high_text_contrast_enabled"),
                false,
                observer
            )
        }
        onDispose {
            runCatching { resolver.unregisterContentObserver(observer) }
        }
    }
    return state
}

/**
 * Coherent, restrained outer/ambient luminous accent halo for key interactive anchors
 * (hero shields, active nav pill, selected pills). Adapts cleanly to Light/Dark,
 * VisualPerformancePriority, and OS Reduce Transparency.
 */
fun Modifier.glassGlow(
    color: Color,
    enabled: Boolean = true,
    shape: Shape = RoundedCornerShape(20.dp),
    intensity: Float = 0.75f,
    blurRadius: Dp = 14.dp
): Modifier = composed {
    if (!enabled) return@composed this
    val effectivePriority = LocalEffectivePerformancePriority.current
    val isDark = LocalIsDarkTheme.current
    val reduceTransparency by rememberReduceTransparencyState()
    if (reduceTransparency) return@composed this

    val isQuantumPrism = LocalRawThemeStyle.current.isQuantumPrism
    val qpAlphaScale = if (isQuantumPrism) 0.30f else 1.0f
    val qpRadiusScale = if (isQuantumPrism) 0.52f else 1.0f
    val priorityMult = effectivePriority.glowMultiplier
    val resolvedAlpha = ((if (isDark) 0.24f else 0.16f) * intensity * priorityMult * qpAlphaScale)
        .coerceIn(0f, if (isDark) 0.36f else 0.24f)
    if (resolvedAlpha <= 0.02f) return@composed this

    val shadowDp = if (effectivePriority == VisualPerformancePriority.BATTERY_EFFICIENCY) {
        (blurRadius * 0.4f * qpRadiusScale).coerceAtMost(6.dp)
    } else {
        (blurRadius * priorityMult * qpRadiusScale).coerceIn(if (isQuantumPrism) 2.dp else 4.dp, 22.dp)
    }

    this.drawWithContent {
        val outline = shape.createOutline(
            size = Size(size.width, size.height),
            layoutDirection = layoutDirection,
            density = this
        )
        drawOutline(
            outline = outline,
            brush = Brush.radialGradient(
                colors = listOf(
                    color.copy(alpha = resolvedAlpha),
                    color.copy(alpha = resolvedAlpha * 0.32f),
                    Color.Transparent
                ),
                center = androidx.compose.ui.geometry.Offset(size.width * 0.5f, size.height * 0.5f),
                radius = (size.maxDimension * 0.65f + shadowDp.toPx()).coerceAtLeast(16f)
            ),
            style = Stroke(width = shadowDp.toPx() * 0.75f)
        )
        drawContent()
    }
}

fun wcagContrastRatio(foreground: Color, background: Color): Float {
    val fg = if (foreground.alpha < 1f) foreground.compositeOver(background) else foreground
    val l1 = fg.luminance()
    val l2 = background.luminance()
    val lighter = maxOf(l1, l2)
    val darker = minOf(l1, l2)
    return (lighter + 0.05f) / (darker + 0.05f)
}

fun resolveWcagAccessibleContentColor(
    background: Color,
    preferred: Color,
    secondaryFallback: Color? = null,
    minRatio: Float = 4.5f
): Color {
    if (wcagContrastRatio(preferred, background) >= minRatio) {
        return preferred
    }
    if (secondaryFallback != null && wcagContrastRatio(secondaryFallback, background) >= minRatio) {
        return secondaryFallback
    }
    val darkInk = Color(0xFF0A1018)
    val lightInk = Color(0xFFF8FAFC)
    val darkRatio = wcagContrastRatio(darkInk, background)
    val lightRatio = wcagContrastRatio(lightInk, background)
    return if (lightRatio >= darkRatio) lightInk else darkInk
}

@Composable
fun useBlurStyle(
    accentColor: Color = MaterialTheme.colorScheme.primary,
    useOverlayLiquid: Boolean = false,
    styleOverride: BlurEngineStyle? = null
): GlassBlurStyle {
    val context = LocalContext.current
    val isDark = LocalIsDarkTheme.current
    val config = LocalBlurEngineConfig.current
    val effectiveStyle = styleOverride ?: config.style
    val themeStyle = LocalThemeStyle.current
    val isPerformanceMode = LocalPerformanceMode.current
    val effectivePriority = LocalEffectivePerformancePriority.current
    val reducedMotionLocal = LocalReducedMotion.current
    val backdropLiquid = LocalBackdropLiquidState.current
    val overlayLiquid = LocalOverlayLiquidState.current
    val resolvedLiquidState = if (useOverlayLiquid) overlayLiquid ?: backdropLiquid else backdropLiquid

    val systemRemovedAnimations = LocalSystemRemoveAnimations.current ?: remember(context) {
        isSystemRemoveAnimationsEnabled(context)
    }
    val isReducedMotion = reducedMotionLocal || !config.animateMotion || systemRemovedAnimations
    val reduceTransparency by rememberReduceTransparencyState()

    val hasExplicitStyleOverride = styleOverride != null
    val blurSupported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val isBatteryEfficiency = effectivePriority == VisualPerformancePriority.BATTERY_EFFICIENCY
    val isPerformanceFallback = !blurSupported ||
        isPerformanceMode ||
        reduceTransparency ||
        effectiveStyle == BlurEngineStyle.OFF
    val isBlurActive = !isPerformanceFallback &&
        isBlurAllowedForTheme(themeStyle, effectiveStyle, hasExplicitStyleOverride)

    val useFletchLiquid = isBlurActive &&
        effectivePriority.allowRefraction &&
        liquidGlassActive(themeStyle, effectiveStyle) &&
        resolvedLiquidState != null

    val intensityScale = (config.intensity * effectivePriority.blurRadiusScale).coerceIn(0.25f, 1.75f)
    val styleTransitionMillis = MotionTokens.stateDurationMillis(effectivePriority, isReducedMotion)
    val indicatorTransitionMillis = MotionTokens.screenDurationMillis(effectivePriority, isReducedMotion)

    val basePresetAlpha = if (isDark) effectiveStyle.tintAlphaDark else effectiveStyle.tintAlphaLight
    val fallbackPresetAlpha = when {
        reduceTransparency -> 0.96f
        isBatteryEfficiency -> (basePresetAlpha + 0.22f).coerceIn(0.84f, 0.94f)
        isDark -> BlurEngineStyle.OFF.tintAlphaDark
        else -> BlurEngineStyle.OFF.tintAlphaLight
    }

    val isLiquidThemeDarkDock = useOverlayLiquid &&
        themeStyle == NetGateThemeStyle.LIQUID_OBSIDIAN &&
        effectiveStyle == BlurEngineStyle.LIQUID_GLASS &&
        isDark &&
        isBlurActive &&
        !isBatteryEfficiency

    val targetContainerAlpha = when {
        !isBlurActive -> fallbackPresetAlpha
        isBatteryEfficiency -> (basePresetAlpha + 0.20f).coerceIn(0.76f, 0.92f)
        isLiquidThemeDarkDock && !hasExplicitStyleOverride -> 0.72f
        useOverlayLiquid && useFletchLiquid -> (basePresetAlpha * 0.42f).coerceIn(0.18f, 0.36f)
        useOverlayLiquid -> when (effectiveStyle) {
            BlurEngineStyle.OFF -> fallbackPresetAlpha
            BlurEngineStyle.SOFT_GLASS -> if (isDark) 0.18f else 0.26f
            BlurEngineStyle.ACRYLIC_PRO -> if (isDark) 0.30f else 0.40f
            BlurEngineStyle.ULTRA_FROST -> if (isDark) 0.52f else 0.64f
            BlurEngineStyle.FROSTED_GLASS -> if (isDark) 0.36f else 0.48f
            BlurEngineStyle.MORPH -> if (isDark) 0.28f else 0.38f
            BlurEngineStyle.LIQUID_GLASS -> if (isDark) 0.20f else 0.30f
        }
        useFletchLiquid -> (basePresetAlpha * 0.78f).coerceIn(0.28f, 0.78f)
        else -> basePresetAlpha
    }

    val targetContainerBlur = if (isBlurActive) {
        (effectiveStyle.modalBlurDp * intensityScale).dp
    } else {
        0.dp
    }
    val navRenderRadiusDp = when (effectiveStyle) {
        BlurEngineStyle.OFF -> 0f
        BlurEngineStyle.SOFT_GLASS -> 4.0f
        BlurEngineStyle.ACRYLIC_PRO -> 8.5f
        BlurEngineStyle.MORPH -> 12.0f
        BlurEngineStyle.FROSTED_GLASS -> 15.0f
        BlurEngineStyle.ULTRA_FROST -> 19.0f
        BlurEngineStyle.LIQUID_GLASS -> 14.0f
    }
    val targetNavBlur = if (isBlurActive) {
        (navRenderRadiusDp * config.intensity.coerceIn(0.4f, 1.5f) * effectivePriority.blurRadiusScale).dp
    } else {
        0.dp
    }
    val targetLiquidFrost = if (useFletchLiquid) {
        val scaledIntensity = (config.intensity * effectivePriority.blurRadiusScale).coerceIn(0.4f, 1.65f)
        if (useOverlayLiquid) {
            effectiveStyle.navLiquidFrostDp(scaledIntensity)
        } else {
            effectiveStyle.liquidFrostDp(scaledIntensity)
        }
    } else {
        0.dp
    }

    val colorScheme = MaterialTheme.colorScheme
    val tintWeight = (((effectiveStyle.saturationBoost - 1.0f) * 0.45f) +
        effectiveStyle.frostVeilStrength * 0.08f).coerceIn(0.03f, 0.20f)
    val baseContainerSurface = if (isDark) colorScheme.surfaceContainerHigh else colorScheme.surfaceContainerLow
    val targetContainerBase = when {
        isLiquidThemeDarkDock && !hasExplicitStyleOverride -> LiquidGlassDockTint
        useOverlayLiquid -> when (effectiveStyle) {
            BlurEngineStyle.OFF -> baseContainerSurface
            BlurEngineStyle.SOFT_GLASS -> baseContainerSurface
            BlurEngineStyle.ACRYLIC_PRO -> lerp(baseContainerSurface, colorScheme.surfaceVariant, 0.30f)
            BlurEngineStyle.ULTRA_FROST -> lerp(baseContainerSurface, Color(0xFFBAE6FD), if (isDark) 0.24f else 0.36f)
            BlurEngineStyle.FROSTED_GLASS -> lerp(baseContainerSurface, Color.White, if (isDark) 0.12f else 0.20f)
            BlurEngineStyle.MORPH -> lerp(baseContainerSurface, lerp(colorScheme.primary, colorScheme.tertiary, 0.5f), if (isDark) 0.18f else 0.24f)
            BlurEngineStyle.LIQUID_GLASS -> lerp(baseContainerSurface, Color(0xFF67E8F9), if (isDark) 0.12f else 0.18f)
        }
        else -> lerp(baseContainerSurface, colorScheme.primaryContainer, tintWeight)
    }
    val targetContainerColor = targetContainerBase.copy(alpha = targetContainerAlpha)

    val menuAlpha = if (isBlurActive && !isBatteryEfficiency) {
        (basePresetAlpha + 0.24f).coerceIn(0.78f, 0.96f)
    } else {
        fallbackPresetAlpha.coerceAtLeast(0.92f)
    }
    val targetMenuColor = lerp(
        if (isDark) colorScheme.surfaceContainer else colorScheme.surface,
        colorScheme.primaryContainer,
        tintWeight * 0.75f
    ).copy(alpha = menuAlpha)

    val borderStrength = when {
        reduceTransparency -> 0.52f
        !isBlurActive -> 0.34f
        else -> (0.18f + (1f - basePresetAlpha) * 0.30f + effectiveStyle.highlightStrength * 0.08f)
            .coerceIn(0.18f, 0.52f)
    }
    val targetBorderBase = if (isDark) {
        lerp(colorScheme.outlineVariant, Color.White, 0.16f + effectiveStyle.highlightStrength * 0.08f)
    } else {
        lerp(colorScheme.outline, Color.White, 0.24f + effectiveStyle.highlightStrength * 0.10f)
    }
    val targetContainerBorderColor = targetBorderBase.copy(alpha = borderStrength)
    val targetMenuBorderColor = targetBorderBase.copy(alpha = (borderStrength * 1.15f).coerceAtMost(0.58f))

    val indicatorTint = if (accentColor.luminance() > 0.56f && !isDark) {
        lerp(accentColor, colorScheme.primaryContainer, 0.18f)
    } else {
        accentColor
    }
    val indicatorAlpha = if (isBlurActive) {
        (basePresetAlpha + 0.36f).coerceIn(0.88f, 0.98f)
    } else {
        0.96f
    }
    val targetIndicatorColor = indicatorTint.copy(alpha = indicatorAlpha)

    val effectiveContainerBg = targetContainerColor.compositeOver(colorScheme.background)
    val effectiveIndicatorBg = targetIndicatorColor.compositeOver(effectiveContainerBg)

    val targetActiveContentColor = resolveWcagAccessibleContentColor(
        background = effectiveIndicatorBg,
        preferred = colorScheme.onPrimary,
        secondaryFallback = colorScheme.onPrimaryContainer,
        minRatio = 4.5f
    )
    val targetInactiveContentColor = resolveWcagAccessibleContentColor(
        background = effectiveContainerBg,
        preferred = colorScheme.onSurfaceVariant,
        secondaryFallback = colorScheme.onSurface,
        minRatio = 4.5f
    )

    val targetSaturation = if (isBlurActive) {
        (effectiveStyle.saturationBoost * effectivePriority.saturationBoostScale).coerceIn(0.95f, 1.48f)
    } else {
        1f
    }
    val targetInactiveBadgeTextColor = resolveWcagAccessibleContentColor(
        background = accentColor.copy(alpha = 0.16f).compositeOver(effectiveContainerBg),
        preferred = accentColor,
        secondaryFallback = targetInactiveContentColor,
        minRatio = 4.5f
    )

    val targetGlassStyle = GlassBlurStyle(
        blurStyle = effectiveStyle,
        themeStyle = themeStyle,
        isDark = isDark,
        blurSupported = blurSupported,
        isBlurActive = isBlurActive,
        isReducedMotion = isReducedMotion,
        isPerformanceFallback = isPerformanceFallback,
        useFletchLiquid = useFletchLiquid,
        liquidState = resolvedLiquidState,
        containerBlurDp = targetContainerBlur,
        navBlurDp = targetNavBlur,
        liquidFrostDp = targetLiquidFrost,
        saturation = targetSaturation,
        containerColor = targetContainerColor,
        containerBorderColor = targetContainerBorderColor,
        containerBorderWidth = effectiveStyle.borderWidthDp.dp,
        menuColor = targetMenuColor,
        menuBorderColor = targetMenuBorderColor,
        indicatorColor = targetIndicatorColor,
        activeContentColor = targetActiveContentColor,
        inactiveContentColor = targetInactiveContentColor,
        activeBadgeBgColor = targetActiveContentColor.copy(alpha = 0.20f),
        activeBadgeTextColor = targetActiveContentColor,
        inactiveBadgeBgColor = accentColor.copy(alpha = 0.16f),
        inactiveBadgeTextColor = targetInactiveBadgeTextColor,
        accentColor = accentColor,
        styleTransitionMillis = styleTransitionMillis,
        indicatorTransitionMillis = indicatorTransitionMillis
    )

    var fromStyle by remember { mutableStateOf(targetGlassStyle) }
    var activeTarget by remember { mutableStateOf(targetGlassStyle) }
    val progress = remember { Animatable(1f) }

    LaunchedEffect(
        targetContainerBlur,
        targetNavBlur,
        targetLiquidFrost,
        targetSaturation,
        targetContainerColor,
        targetContainerBorderColor,
        targetMenuColor,
        targetMenuBorderColor,
        targetIndicatorColor,
        targetActiveContentColor,
        targetInactiveContentColor,
        effectiveStyle,
        themeStyle,
        isDark,
        isBlurActive,
        useFletchLiquid,
        resolvedLiquidState,
        accentColor,
        isReducedMotion
    ) {
        if (targetGlassStyle == activeTarget) return@LaunchedEffect
        val t = progress.value.coerceIn(0f, 1f)
        fromStyle = if (t >= 0.999f) activeTarget else lerpGlassBlurStyle(fromStyle, activeTarget, t)
        activeTarget = targetGlassStyle
        if (isReducedMotion) {
            progress.snapTo(1f)
        } else {
            progress.snapTo(0f)
            progress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = styleTransitionMillis, easing = FastOutSlowInEasing)
            )
        }
    }

    val t = progress.value.coerceIn(0f, 1f)
    return if (t >= 0.999f || isReducedMotion || fromStyle == activeTarget) {
        targetGlassStyle
    } else {
        lerpGlassBlurStyle(fromStyle, activeTarget, t)
    }
}

private fun lerpGlassBlurStyle(start: GlassBlurStyle, stop: GlassBlurStyle, fraction: Float): GlassBlurStyle {
    val activeFg = lerp(start.activeContentColor, stop.activeContentColor, fraction)
    return stop.copy(
        containerBlurDp = lerpDp(start.containerBlurDp, stop.containerBlurDp, fraction),
        navBlurDp = lerpDp(start.navBlurDp, stop.navBlurDp, fraction),
        liquidFrostDp = lerpDp(start.liquidFrostDp, stop.liquidFrostDp, fraction),
        saturation = lerpFloat(start.saturation, stop.saturation, fraction),
        containerColor = lerp(start.containerColor, stop.containerColor, fraction),
        containerBorderColor = lerp(start.containerBorderColor, stop.containerBorderColor, fraction),
        menuColor = lerp(start.menuColor, stop.menuColor, fraction),
        menuBorderColor = lerp(start.menuBorderColor, stop.menuBorderColor, fraction),
        indicatorColor = lerp(start.indicatorColor, stop.indicatorColor, fraction),
        activeContentColor = activeFg,
        inactiveContentColor = lerp(start.inactiveContentColor, stop.inactiveContentColor, fraction),
        activeBadgeBgColor = activeFg.copy(alpha = 0.20f),
        activeBadgeTextColor = activeFg
    )
}

/**
 * Provides a normalized 0f..1f cyclic progress [State] that:
 * - Runs a `withFrameNanos` loop only while [active] is true, so no frames are requested while
 *   backgrounded or when "Remove animations" is enabled.
 * - Holds the exact last phase while inactive and resumes from it, excluding inactive time.
 * - Uses the duration captured when the active session starts, so a live duration change does not
 *   alter the rate or reset the phase.
 */
@Composable
fun rememberLifecycleMotionProgress(
    active: Boolean,
    durationMillis: Int = 18_000,
    initialPhase: Float = 0.14f,
    label: String = "lifecycleMotion"
): State<Float> {
    val phase = remember { mutableFloatStateOf(initialPhase.coerceIn(0f, 1f)) }

    LaunchedEffect(active) {
        if (!active) return@LaunchedEffect
        val sessionDurationMs = durationMillis.coerceAtLeast(1)
        var lastFrameNanos = -1L
        while (isActive) {
            withInfiniteAnimationFrameNanos { frameNanos ->
                if (lastFrameNanos >= 0L) {
                    val elapsedNanos = (frameNanos - lastFrameNanos).coerceAtLeast(0L)
                    if (elapsedNanos > 0L) {
                        val delta = elapsedNanos / (sessionDurationMs * 1_000_000f)
                        val next = (phase.floatValue + delta) % 1f
                        if (next != phase.floatValue) phase.floatValue = next
                    }
                }
                lastFrameNanos = frameNanos
            }
        }
    }

    return phase
}

/**
 * Hardware-accelerated RenderEffect + spring-driven blur/tint & Liquid Glass optical rim compositor.
 * Caches RenderEffect instances across frames using quantized radius/saturation buckets
 * to eliminate GPU pipeline re-uploads and frame drops during animations.
 */
object BlurEngine {

    fun Modifier.blurEngineBackdrop(
        radius: Dp,
        saturation: Float,
        saturationChain: Boolean = true
    ): Modifier = glassBackdropBlur(radius, saturation, saturationChain)

    fun Modifier.blurEngineModalDepth(active: Boolean): Modifier = composed {
        val config = LocalBlurEngineConfig.current
        val effectivePriority = LocalEffectivePerformancePriority.current
        val reducedMotion = LocalReducedMotion.current
        val isPerformanceMode = LocalPerformanceMode.current
        val reduceTransparency by rememberReduceTransparencyState()
        val isLite = config.themeStyle == NetGateThemeStyle.MATERIAL_YOU_LITE
        val isBattery = effectivePriority == VisualPerformancePriority.BATTERY_EFFICIENCY
        val targetBlur = if (active &&
            config.style != BlurEngineStyle.OFF &&
            !isLite &&
            !isBattery &&
            !isPerformanceMode &&
            !reduceTransparency
        ) {
            (config.style.modalBlurDp * effectivePriority.blurRadiusScale)
                .coerceAtMost(14f)
                .dp
        } else {
            0.dp
        }
        val springyBlur = (config.style == BlurEngineStyle.LIQUID_GLASS || config.style == BlurEngineStyle.MORPH) &&
            config.animateMotion &&
            !reducedMotion
        val animatedBlurState = animateDpAsState(
            targetValue = targetBlur,
            animationSpec = if (reducedMotion) {
                snap()
            } else {
                spring(
                    dampingRatio = if (springyBlur) 0.72f else Spring.DampingRatioNoBouncy,
                    stiffness = if (springyBlur) Spring.StiffnessMedium else Spring.StiffnessMediumLow
                )
            },
            label = "blurEngineModalDepth"
        )

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val density = LocalDensity.current
            val maxRadiusPx = with(density) { 14.dp.toPx().coerceIn(8f, 40f) }
            val cachedEffects = remember { HashMap<Float, RenderEffect>(8) }
            this.graphicsLayer {
                val radiusPx = with(density) { animatedBlurState.value.toPx() }.coerceAtMost(maxRadiusPx)
                if (radiusPx <= 1.5f) {
                    renderEffect = null
                } else {
                    val stepPx = 6f
                    val quantizedRadius = ((radiusPx / stepPx).roundToInt() * stepPx)
                        .coerceIn(stepPx, maxRadiusPx)
                    renderEffect = cachedEffects.getOrPut(quantizedRadius) {
                        AndroidRenderEffect.createBlurEffect(
                            quantizedRadius,
                            quantizedRadius,
                            Shader.TileMode.CLAMP
                        ).asComposeRenderEffect()
                    }
                }
            }
        } else {
            val animatedBlur = animatedBlurState.value
            if (animatedBlur <= 0.5.dp) {
                this
            } else {
                this.blur(
                    radius = animatedBlur,
                    edgeTreatment = BlurredEdgeTreatment.Rectangle
                )
            }
        }
    }


    /**
     * Adds an optical frosted glass top specular sheen and subtle chromatic edge rim highlight
     * across Cyber Slate, Liquid Glass, and Material 3 Expressive cards when blur is enabled.
     * Foreground content stays razor-sharp with zero text blurring.
     */
    fun Modifier.frostedChromaticEdge(
        shape: Shape = RoundedCornerShape(20.dp),
        borderAccent: Color? = null
    ): Modifier = composed {
        val blurConfig = LocalBlurEngineConfig.current
        val effectivePriority = LocalEffectivePerformancePriority.current
        val reduceTransparency by rememberReduceTransparencyState()
        if (blurConfig.style == BlurEngineStyle.OFF ||
            blurConfig.themeStyle == NetGateThemeStyle.MATERIAL_YOU_LITE ||
            reduceTransparency
        ) {
            return@composed this
        }
        val isDark = LocalIsDarkTheme.current
        val isLiquid = liquidGlassActive(blurConfig.themeStyle, blurConfig.style)
        val frostScale = blurConfig.style.highlightStrength
        val chromaticScale = if (effectivePriority.allowChromaticBorder) {
            blurConfig.style.dispersionFactor.coerceIn(0f, 1.25f)
        } else {
            0.15f
        }
        val primaryEdge = borderAccent ?: if (isLiquid) LiquidGlassCyan else MaterialTheme.colorScheme.primary
        val secondaryEdge = if (isLiquid) LiquidGlassPrismViolet else MaterialTheme.colorScheme.secondary

        this
            .clip(shape)
            .drawWithContent {
                drawContent()
                val bandHeight = (size.height * 0.28f).coerceIn(8.dp.toPx(), 32.dp.toPx())
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = ((if (isDark) 0.08f else 0.24f) * frostScale).coerceAtMost(0.36f)),
                            Color.Transparent
                        ),
                        startY = 0f,
                        endY = bandHeight
                    )
                )
                val outline = shape.createOutline(
                    size = Size(size.width, size.height),
                    layoutDirection = layoutDirection,
                    density = this
                )
                drawOutline(
                    outline = outline,
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color.White.copy(alpha = ((if (isDark) 0.20f else 0.56f) * frostScale).coerceAtMost(0.76f)),
                            primaryEdge.copy(alpha = ((if (isDark) 0.16f else 0.22f) * frostScale * chromaticScale).coerceAtMost(0.38f)),
                            secondaryEdge.copy(alpha = ((if (isDark) 0.12f else 0.16f) * frostScale * chromaticScale).coerceAtMost(0.30f)),
                            Color.White.copy(alpha = ((if (isDark) 0.08f else 0.24f) * frostScale).coerceAtMost(0.36f))
                        )
                    ),
                    style = Stroke(width = blurConfig.style.borderWidthDp.dp.toPx())
                )
            }
    }

    /**
     * Physics-driven spring touch feedback adapted to VisualPerformancePriority and Reduced Motion.
     */
    fun Modifier.expressiveLiquidTouch(
        enabled: Boolean = true
    ): Modifier = composed {
        val motion = LocalExpressiveMotion.current
        val blurConfig = LocalBlurEngineConfig.current
        val effectivePriority = LocalEffectivePerformancePriority.current
        val reducedMotion = LocalReducedMotion.current
        if (!enabled || !blurConfig.animateMotion || reducedMotion) {
            return@composed this
        }

        var isPressed by remember { mutableStateOf(false) }

        val targetScaleX = if (isPressed) 0.97f else 1f
        val targetScaleY = if (isPressed) 0.97f else 1f

        val scaleSpec: FiniteAnimationSpec<Float> = MotionTokens.emphasisSpring(
            priority = effectivePriority,
            damping = motion.spatialDampingRatio,
            stiffness = motion.spatialStiffness,
            isReducedMotion = reducedMotion
        )
        val scaleX by animateFloatAsState(
            targetValue = targetScaleX,
            animationSpec = scaleSpec,
            label = "expressiveTouchScaleX"
        )
        val scaleY by animateFloatAsState(
            targetValue = targetScaleY,
            animationSpec = scaleSpec,
            label = "expressiveTouchScaleY"
        )

        this
            .pointerInput(motion.themeStyle) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    isPressed = true
                    try {
                        waitForUpOrCancellation(pass = PointerEventPass.Initial)
                    } finally {
                        isPressed = false
                    }
                }
            }
            .graphicsLayer {
                this.scaleX = scaleX
                this.scaleY = scaleY
            }
    }

}
