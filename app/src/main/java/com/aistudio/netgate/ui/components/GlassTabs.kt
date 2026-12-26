package com.aistudio.netgate.ui.components
import io.eyram.iconsax.R as IconsaxR
import androidx.compose.ui.res.vectorResource

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PointMode
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.aistudio.netgate.data.model.BlurEngineStyle
import com.aistudio.netgate.data.model.NetGateThemeStyle
import com.aistudio.netgate.data.model.isAuroraBubble
import com.aistudio.netgate.ui.theme.AuroraRimVariant
import com.aistudio.netgate.ui.theme.AuroraTealAccent
import com.aistudio.netgate.ui.theme.auroraConicRim
import com.aistudio.netgate.ui.theme.auroraGlassDispersion
import com.aistudio.netgate.ui.theme.auroraPillGlow
import com.aistudio.netgate.ui.theme.auroraSheenBorder
import com.aistudio.netgate.data.model.VisualPerformancePriority
import com.aistudio.netgate.data.model.isFuturisticGlass
import com.aistudio.netgate.data.model.isQuantumPrism
import com.aistudio.netgate.ui.haptics.LocalNetGateHaptics
import com.aistudio.netgate.ui.haptics.NetGateHapticCue
import com.aistudio.netgate.ui.theme.BlurEngine.blurEngineBackdrop
import com.aistudio.netgate.ui.theme.GlassBlurStyle
import com.aistudio.netgate.ui.theme.LocalAnimationPolicy
import com.aistudio.netgate.ui.theme.LocalBlurEngineConfig
import com.aistudio.netgate.ui.theme.LocalEffectivePerformancePriority
import com.aistudio.netgate.ui.theme.LocalIsDarkTheme
import com.aistudio.netgate.ui.theme.LocalRawThemeStyle
import com.aistudio.netgate.ui.theme.MotionTokens
import com.aistudio.netgate.ui.theme.glassGlow
import com.aistudio.netgate.ui.theme.glassPill
import com.aistudio.netgate.ui.theme.glassTokensFor
import com.aistudio.netgate.ui.theme.rememberLifecycleMotionProgress
import com.aistudio.netgate.ui.theme.rememberMotionActive
import com.aistudio.netgate.ui.theme.rememberObsidianGlassTokens
import com.aistudio.netgate.ui.theme.resolveWcagAccessibleContentColor
import com.aistudio.netgate.ui.theme.LocalPerformanceMode
import com.aistudio.netgate.ui.theme.QuantumPrismDarkInkSecondary
import com.aistudio.netgate.ui.theme.QuantumPrismDarkOutlineVariant
import com.aistudio.netgate.ui.theme.QuantumPrismDeepIndigo
import com.aistudio.netgate.ui.theme.QuantumPrismGlacialCyan
import com.aistudio.netgate.ui.theme.QuantumPrismGlacierBlue
import com.aistudio.netgate.ui.theme.QuantumPrismLightCyan
import com.aistudio.netgate.ui.theme.QuantumPrismLightGlacierBlue
import com.aistudio.netgate.ui.theme.QuantumPrismLightInkSecondary
import com.aistudio.netgate.ui.theme.QuantumPrismLightOutlineVariant
import com.aistudio.netgate.ui.theme.QuantumPrismLightViolet
import com.aistudio.netgate.ui.theme.QuantumPrismMidnightInk
import com.aistudio.netgate.ui.theme.QuantumPrismViolet
import com.aistudio.netgate.ui.theme.rememberReduceTransparencyState
import com.aistudio.netgate.ui.theme.useBlurStyle
import com.aistudio.netgate.ui.visual.diagnostics.VisualBlurBackend
import com.aistudio.netgate.ui.visual.diagnostics.VisualBlurSurfaceType
import com.aistudio.netgate.ui.visual.diagnostics.VisualBlurDiagnostics
import com.aistudio.netgate.ui.visual.diagnostics.VisualBlurDiagnosticsRegistry
import com.aistudio.netgate.ui.visual.diagnostics.visualBlurFallbackReason
import com.aistudio.netgate.ui.visual.engine.LocalNativeBackdropBlurHolder
import com.aistudio.netgate.ui.visual.engine.LocalNativeBackdropLayer
import com.aistudio.netgate.ui.visual.engine.LocalNativeBackdropOrigin
import com.aistudio.netgate.ui.visual.engine.glassMaterialSignature
import com.aistudio.netgate.ui.visual.engine.nativeBackdropBlur
import com.aistudio.netgate.ui.visual.materials.GlassSignature
import com.aistudio.netgate.ui.visual.resolver.GlassMaterialResolver
import com.aistudio.netgate.ui.visual.materials.liquidGlassSurface
import io.github.fletchmckee.liquid.liquid
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

enum class GlassTabVariant {
    TOP_SEGMENTED,
    BOTTOM_NAV,
    CHIP,
    MENU
}

data class GlassTabItem(
    val label: String,
    val testTag: String = "",
    val activeIcon: ImageVector? = null,
    val inactiveIcon: ImageVector? = activeIcon,
    val badgeText: String? = null,
    val badgeColor: Color? = null,
    val contentDescription: String = label,
    val enabled: Boolean = true,
    val accentColor: Color? = null,
    val showSelectedCheckmark: Boolean = true,
    val auroraTabId: BottomNavTabId? = null,
    val onClick: (() -> Unit)? = null,
    val twoTone: Boolean = false
)

/**
 * Shared portrait bottom clearance so floating bottom navigation never overlaps the tail
 * of scrollable lists across all user-selected bar heights and system gesture insets.
 */
@Composable
fun rememberBottomNavClearancePadding(extraPadding: Dp = 0.dp): Dp {
    val navInsetBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val config = LocalBottomNavConfig.current
    val barHeight = config.heightOption.heightDp
    return when (config.navStyle) {
        BottomNavStyle.VERTICAL_RAIL -> navInsetBottom + 16.dp + extraPadding
        BottomNavStyle.EDGE_DOCK -> navInsetBottom + barHeight + 24.dp + extraPadding
        BottomNavStyle.FLOATING_PILL,
        BottomNavStyle.EXPANDING_GLOW,
        BottomNavStyle.SPLIT_ACTION -> navInsetBottom + barHeight + 72.dp + extraPadding
    }
}

/**
 * Unified glass tab component covering top segmented tabs, floating bottom navigation,
 * selectable chip strips, and popup menus. All blur, tint, opacity, border, contrast, and
 * transition values come exclusively from [useBlurStyle].
 */
@Composable
fun GlassTabs(
    items: List<GlassTabItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    variant: GlassTabVariant = GlassTabVariant.CHIP,
    minScrollableTabWidth: Dp = 72.dp,
    forceEqualWidth: Boolean = false,
    isDimmed: Boolean = false,
    showPageIndicatorDots: Boolean = true
) {
    if (items.isEmpty()) return

    val selectedAccent = items.getOrNull(selectedIndex)?.accentColor ?: MaterialTheme.colorScheme.primary
    val navBlurOverride = if (variant == GlassTabVariant.BOTTOM_NAV) {
        LocalBottomNavConfig.current.blurStyleOverride
    } else {
        null
    }
    val blur = useBlurStyle(
        accentColor = selectedAccent,
        useOverlayLiquid = variant == GlassTabVariant.BOTTOM_NAV,
        styleOverride = navBlurOverride
    )

    when (variant) {
        GlassTabVariant.BOTTOM_NAV -> GlassBottomNavTabs(
            items = items,
            selectedIndex = selectedIndex,
            onSelect = onSelect,
            blur = blur,
            isDimmed = isDimmed,
            showPageIndicatorDots = showPageIndicatorDots,
            modifier = modifier
        )
        GlassTabVariant.TOP_SEGMENTED -> LiquidGlassSegmentedTabs(
            items = items,
            selectedIndex = selectedIndex,
            onSelect = onSelect,
            minScrollableTabWidth = minScrollableTabWidth,
            forceEqualWidth = forceEqualWidth,
            modifier = modifier
        )
        GlassTabVariant.CHIP -> GlassPillSegmentTabs(
            items = items,
            selectedIndex = selectedIndex,
            onSelect = onSelect,
            blur = blur,
            variant = variant,
            minScrollableTabWidth = minScrollableTabWidth,
            forceEqualWidth = forceEqualWidth,
            modifier = modifier
        )
        GlassTabVariant.MENU -> GlassMenuList(
            items = items,
            selectedIndex = selectedIndex,
            onSelect = onSelect,
            blur = blur,
            modifier = modifier
        )
    }
}

/**
 * Navigation uses the larger navigation blur radius; every other glass container, including
 * settings trays and menus, uses the container radius.
 */
internal fun glassContainerBlurRadiusDp(blur: GlassBlurStyle, isNavigationSurface: Boolean): Dp =
    if (isNavigationSurface) blur.navBlurDp else blur.containerBlurDp

/** The stronger Liquid overlay recipe is navigation-only; trays use the container recipe. */
internal fun usesNavigationLiquidOverlay(isNavigationSurface: Boolean): Boolean =
    isNavigationSurface

/** Classifies the one shared glass container without mislabeling ordinary trays as navigation. */
internal fun glassContainerDiagnosticsSurfaceType(
    isNavigationSurface: Boolean,
    isMenu: Boolean
): VisualBlurSurfaceType = when {
    isNavigationSurface -> VisualBlurSurfaceType.BOTTOM_NAVIGATION
    isMenu -> VisualBlurSurfaceType.MENU
    else -> VisualBlurSurfaceType.TRAY
}

@Composable
internal fun GlassContainerSurface(
    blur: GlassBlurStyle,
    shape: Shape,
    isMenu: Boolean = false,
    isNavigationBar: Boolean = false,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val effectivePriority = LocalEffectivePerformancePriority.current
    val isPerformanceMode = LocalPerformanceMode.current
    val reduceTransparency by rememberReduceTransparencyState()
    val blurConfig = LocalBlurEngineConfig.current
    val rawThemeStyle = LocalRawThemeStyle.current
    val isNavigationSurface = isNavigationBar && !isMenu
    val navOverride = if (isNavigationSurface) LocalBottomNavConfig.current.blurStyleOverride else null
    val isLiquidObsidianDarkDock = isNavigationSurface &&
        navOverride == null &&
        blur.themeStyle == NetGateThemeStyle.LIQUID_OBSIDIAN &&
        blur.blurStyle == BlurEngineStyle.LIQUID_GLASS &&
        blur.isDark
    val isFuturisticGlassDock = isNavigationSurface &&
        navOverride == null &&
        rawThemeStyle.isFuturisticGlass &&
        (blur.blurStyle == BlurEngineStyle.LIQUID_GLASS || blur.blurStyle == BlurEngineStyle.OFF)
    val glassTokens = remember(rawThemeStyle, blur.isDark) { glassTokensFor(rawThemeStyle, blur.isDark) }
    val bgColor = if (isMenu) blur.menuColor else blur.containerColor
    val borderColor = if (isMenu) blur.menuBorderColor else blur.containerBorderColor
    val material = GlassMaterialResolver.resolve(blur.blurStyle, blur.themeStyle)
    val materialProfile = material.profile

    // Sample the shared backdrop (recorded by FrostedBackdrop) so non-liquid materials blur the
    // real content behind the bar instead of their own (empty) surface layer.
    val nativeBackdropHolder = LocalNativeBackdropBlurHolder.current
    val nativeBackdropOriginState = LocalNativeBackdropOrigin.current
    val surfaceOffsetState = remember { mutableStateOf(Offset.Unspecified) }
    val nativeBackdropRadiusPx = if (!blur.isBlurActive ||
        blur.useFletchLiquid ||
        effectivePriority == VisualPerformancePriority.BATTERY_EFFICIENCY
    ) 0f else with(LocalDensity.current) {
        glassContainerBlurRadiusDp(blur, isNavigationSurface).toPx()
    }
    val backdropSaturation = if (blur.isBlurActive) {
        (materialProfile.backdropSaturation * effectivePriority.saturationBoostScale).coerceIn(0.35f, 1.48f)
    } else {
        1f
    }

    val diagnosticsSurfaceId = remember { "GlassContainerSurface-${java.util.UUID.randomUUID()}" }
    val diagnosticsBackend = when {
        blur.blurStyle == BlurEngineStyle.OFF -> VisualBlurBackend.NONE
        blur.useFletchLiquid -> VisualBlurBackend.FLETCH_LIQUID
        nativeBackdropRadiusPx > 0f -> VisualBlurBackend.NATIVE_BACKDROP_BLUR
        else -> VisualBlurBackend.TINT_ONLY
    }
    val diagnosticsBlurActive = blur.isBlurActive && (blur.useFletchLiquid || nativeBackdropRadiusPx > 0f)
    val diagnosticsCaptureAvailable = if (blur.blurStyle == BlurEngineStyle.LIQUID_GLASS) blur.liquidState != null else null
    val diagnostics = VisualBlurDiagnostics(
        surfaceId = diagnosticsSurfaceId,
        surfaceType = glassContainerDiagnosticsSurfaceType(isNavigationSurface, isMenu),
        requestedStyle = blur.blurStyle,
        material = material::class.simpleName ?: "Unknown",
        backend = diagnosticsBackend,
        fletchLiquidActive = blur.useFletchLiquid,
        nativeBackdropBlurActive = nativeBackdropRadiusPx > 0f,
        captureStateAvailable = diagnosticsCaptureAvailable,
        fallbackActive = blur.blurStyle != BlurEngineStyle.OFF &&
            (diagnosticsBackend == VisualBlurBackend.TINT_ONLY ||
                (blur.blurStyle == BlurEngineStyle.LIQUID_GLASS &&
                    diagnosticsBackend == VisualBlurBackend.NATIVE_BACKDROP_BLUR)),
        fallbackReason = visualBlurFallbackReason(
            requestedStyle = blur.blurStyle,
            backend = diagnosticsBackend,
            blurActive = diagnosticsBlurActive,
            fletchLiquidActive = blur.useFletchLiquid,
            captureStateAvailable = diagnosticsCaptureAvailable,
            performanceMode = isPerformanceMode,
            batteryEfficiency = effectivePriority == VisualPerformancePriority.BATTERY_EFFICIENCY,
            reduceTransparency = reduceTransparency,
            allowRefraction = effectivePriority.allowRefraction
        ),
        blurActive = diagnosticsBlurActive,
        performanceMode = isPerformanceMode,
        batteryEfficiency = effectivePriority == VisualPerformancePriority.BATTERY_EFFICIENCY,
        reduceTransparency = reduceTransparency,
        allowRefraction = effectivePriority.allowRefraction
    )
    LaunchedEffect(
        blur.blurStyle,
        blur.useFletchLiquid,
        nativeBackdropRadiusPx,
        blur.liquidState != null,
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

    val motionActive by rememberMotionActive(
        blur.isBlurActive && blur.blurStyle == BlurEngineStyle.MORPH && !blur.isReducedMotion
    )
    val morphMotionProgress = rememberLifecycleMotionProgress(
        active = motionActive && effectivePriority != VisualPerformancePriority.BATTERY_EFFICIENCY,
        durationMillis = 5200,
        initialPhase = 0.25f,
        label = "glassContainerMorphMotion"
    )

    // Only the bottom navigation carries material signatures; ordinary glass containers and
    // settings trays stay clean. Liquid surfaces skip them because Fletch supplies the optics.
    val signatureModifier = if (!isNavigationSurface ||
        blur.useFletchLiquid ||
        blur.blurStyle == BlurEngineStyle.OFF
    ) {
        Modifier
    } else {
        Modifier.glassMaterialSignature(
            material = material,
            signature = GlassSignature(
                isDark = blur.isDark,
                accent = MaterialTheme.colorScheme.primary,
                secondary = MaterialTheme.colorScheme.secondary,
                motionProgress = { if (blur.blurStyle == BlurEngineStyle.MORPH) morphMotionProgress.value else 0f },
                intensityScale = blurConfig.intensity
            )
        )
    }

    val liquidModifier = if (blur.useFletchLiquid && blur.liquidState != null && !isMenu) {
        val whisperTint = if (rawThemeStyle.isAuroraBubble) {
            (if (blur.isDark) Color(0xFF1B1C2B) else Color.White)
                .copy(alpha = if (blur.isDark) 0.16f else 0.14f)
        } else if (rawThemeStyle.isQuantumPrism) {
            val qpBase = if (blur.isDark) QuantumPrismMidnightInk else Color.White
            val qpCyan = if (blur.isDark) QuantumPrismGlacialCyan else QuantumPrismLightCyan
            androidx.compose.ui.graphics.lerp(qpBase, qpCyan, if (blur.isDark) 0.12f else 0.08f)
                .copy(alpha = if (blur.isDark) 0.14f else 0.16f)
        } else {
            val neutralGlassBase = if (blur.isDark) Color(0xFF0B1220) else Color.White
            androidx.compose.ui.graphics.lerp(
                neutralGlassBase,
                MaterialTheme.colorScheme.primary,
                0.18f
            ).copy(alpha = if (blur.isDark) 0.07f else 0.08f)
        }
        Modifier.liquidGlassSurface(
            state = blur.liquidState!!,
            recipe = com.aistudio.netgate.ui.visual.materials.LiquidGlassMaterial.liquidRecipe(
                tint = whisperTint,
                intensityScale = blurConfig.intensity,
                overlay = usesNavigationLiquidOverlay(isNavigationSurface),
                frostDp = blur.liquidFrostDp
            ),
            shape = shape,
            saturation = blur.saturation
        )
    } else {
        Modifier
    }

    val topSheenBrush = remember(blur.isDark, blur.blurStyle, blur.isBlurActive, isMenu, isLiquidObsidianDarkDock) {
        if (!isNavigationSurface || isLiquidObsidianDarkDock || blur.blurStyle == BlurEngineStyle.OFF) {
            Brush.verticalGradient(colors = listOf(Color.Transparent, Color.Transparent))
        } else if (blur.blurStyle == BlurEngineStyle.LIQUID_GLASS) {
            // Fletch supplies its own glossy highlight; a white top veil makes the nav look frosted.
            Brush.verticalGradient(colors = listOf(Color.Transparent, Color.Transparent))
        } else {
            Brush.verticalGradient(colors = listOf(Color.Transparent, Color.Transparent))
        }
    }

    val borderModifier = if (isLiquidObsidianDarkDock) {
        Modifier.border(
            width = 1.dp,
            brush = Brush.linearGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.16f),
                    Color.White.copy(alpha = 0.03f),
                    Color.Black.copy(alpha = 0.90f),
                    Color.White.copy(alpha = 0.08f)
                )
            ),
            shape = shape
        )
    } else if (isFuturisticGlassDock && rawThemeStyle.isQuantumPrism) {
        Modifier.border(
            width = 0.85.dp,
            brush = Brush.verticalGradient(
                colors = listOf(
                    (if (blur.isDark) QuantumPrismDarkOutlineVariant else QuantumPrismLightOutlineVariant)
                        .copy(alpha = if (blur.isDark) 0.72f else 0.80f),
                    glassTokens.borderBottom.copy(alpha = if (blur.isDark) 0.55f else 0.65f)
                )
            ),
            shape = shape
        )
    } else if (isFuturisticGlassDock) {
        Modifier.border(
            width = 1.2.dp,
            brush = Brush.verticalGradient(
                colors = listOf(glassTokens.borderTop, glassTokens.borderBottom)
            ),
            shape = shape
        )
    } else if (isNavigationSurface) {
        when (blur.blurStyle) {
            BlurEngineStyle.OFF -> Modifier.border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (blur.isDark) 0.32f else 0.42f),
                shape = shape
            )
            BlurEngineStyle.SOFT_GLASS -> Modifier.border(
                width = 1.dp,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = if (blur.isDark) 0.35f else 0.45f),
                        Color.White.copy(alpha = if (blur.isDark) 0.08f else 0.15f)
                    )
                ),
                shape = shape
            )
            BlurEngineStyle.ACRYLIC_PRO -> Modifier.border(
                width = 1.3.dp,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = if (blur.isDark) 0.45f else 0.55f),
                        MaterialTheme.colorScheme.primary.copy(alpha = if (blur.isDark) 0.35f else 0.45f),
                        Color.White.copy(alpha = if (blur.isDark) 0.08f else 0.15f)
                    )
                ),
                shape = shape
            )
            BlurEngineStyle.ULTRA_FROST -> Modifier.border(
                width = 1.4.dp,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = if (blur.isDark) 0.55f else 0.65f),
                        Color(0xFFBAE6FD).copy(alpha = if (blur.isDark) 0.45f else 0.55f),
                        Color.White.copy(alpha = if (blur.isDark) 0.14f else 0.22f)
                    )
                ),
                shape = shape
            )
            BlurEngineStyle.FROSTED_GLASS -> Modifier.border(
                width = 1.4.dp,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = if (blur.isDark) 0.42f else 0.50f),
                        Color.White.copy(alpha = if (blur.isDark) 0.10f else 0.18f)
                    )
                ),
                shape = shape
            )
            BlurEngineStyle.MORPH -> Modifier.border(
                width = 1.5.dp,
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color.White.copy(alpha = if (blur.isDark) 0.55f else 0.65f),
                        MaterialTheme.colorScheme.primary.copy(alpha = if (blur.isDark) 0.40f else 0.50f),
                        MaterialTheme.colorScheme.secondary.copy(alpha = if (blur.isDark) 0.30f else 0.40f),
                        Color.White.copy(alpha = 0.10f)
                    ),
                    start = Offset(0f, 0f),
                    end = Offset(1000f, 120f)
                ),
                shape = shape
            )
            BlurEngineStyle.LIQUID_GLASS -> if (blur.useFletchLiquid) {
                Modifier.border(
                    width = 0.85.dp,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = if (blur.isDark) 0.44f else 0.76f),
                            Color.Transparent,
                            Color.White.copy(alpha = if (blur.isDark) 0.16f else 0.30f)
                        )
                    ),
                    shape = shape
                )
            } else if (rawThemeStyle.isQuantumPrism) {
                Modifier.border(
                    width = 0.85.dp,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            (if (blur.isDark) QuantumPrismDarkOutlineVariant else QuantumPrismLightOutlineVariant)
                                .copy(alpha = 0.65f),
                            glassTokens.borderBottom.copy(alpha = 0.55f)
                        )
                    ),
                    shape = shape
                )
            } else {
                Modifier.border(
                    width = 1.35.dp,
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color(0xFF67E8F9).copy(alpha = 0.50f),
                            Color(0xFF818CF8).copy(alpha = 0.40f),
                            Color(0xFFF472B6).copy(alpha = 0.35f),
                            Color(0xFF5EEAD4).copy(alpha = 0.45f),
                            Color.White.copy(alpha = 0.55f)
                        )
                    ),
                    shape = shape
                )
            }
        }
    } else {
        Modifier.border(width = blur.containerBorderWidth, color = borderColor, shape = shape)
    }

    Box(
        modifier = modifier
            .then(liquidModifier)
            .then(
                // Do not layer native backdrop blur on top of Fletch optics.
                if (blur.useFletchLiquid) {
                    Modifier
                } else {
                    Modifier.nativeBackdropBlur(
                        holder = nativeBackdropHolder,
                        shape = shape,
                        surfaceOffsetState = surfaceOffsetState,
                        backdropOriginState = nativeBackdropOriginState,
                        radiusPx = nativeBackdropRadiusPx,
                        includeContent = !isMenu,
                        saturation = backdropSaturation
                    )
                }
            )
            .then(
                if (blur.useFletchLiquid || nativeBackdropRadiusPx <= 0f) {
                    Modifier
                } else {
                    Modifier.onGloballyPositioned { coords -> surfaceOffsetState.value = coords.positionInWindow() }
                }
            )
            .clip(shape)
            .then(
                when {
                    blur.useFletchLiquid && !isMenu -> Modifier.background(Color.Transparent)
                    rawThemeStyle.isAuroraBubble && isNavigationSurface && navOverride == null -> Modifier.background(
                        brush = Brush.linearGradient(
                            colors = if (blur.isDark) {
                                listOf(
                                    Color(0xFF282A3E).copy(alpha = 0.66f),
                                    Color(0xFF10111C).copy(alpha = 0.74f)
                                )
                            } else {
                                listOf(
                                    Color.White.copy(alpha = 0.74f),
                                    Color(0xFFEBEFF9).copy(alpha = 0.64f)
                                )
                            }
                        )
                    )
                    rawThemeStyle.isQuantumPrism && isNavigationSurface && navOverride == null -> Modifier.background(
                        color = if (blur.isDark) {
                            QuantumPrismDeepIndigo.copy(alpha = 0.88f)
                        } else {
                            Color.White.copy(alpha = 0.94f)
                        }
                    )
                    else -> Modifier.background(bgColor)
                }
            )
            .then(
                if (rawThemeStyle.isAuroraBubble && isNavigationSurface && navOverride == null) {
                    Modifier.auroraGlassDispersion(shape = shape)
                } else {
                    Modifier
                }
            )
            .then(signatureModifier)
            .then(borderModifier)
    ) {
        // Redundant self-blur removed: surfaces now sample the shared pre-blurred backdrop layer.
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(topSheenBrush)
        )

        // Distinctive optical signature overlay per blur preset, navigation-only.
        if (isNavigationSurface && !isLiquidObsidianDarkDock) {
            when (blur.blurStyle) {
                BlurEngineStyle.OFF -> Unit
                BlurEngineStyle.ACRYLIC_PRO -> {
                    // Clean acrylic relies on tonal density, saturation boost and its
                    // primary-tinted border; no artificial scanline/streak overlay.
                    Unit
                }
                BlurEngineStyle.SOFT_GLASS -> {
                    // Airy, sheer, nearly clear: crisp top specular hairline so the live backdrop stays clear
                    Canvas(modifier = Modifier.matchParentSize()) {
                        drawLine(
                            brush = Brush.horizontalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    Color.White.copy(alpha = if (blur.isDark) 0.35f else 0.55f),
                                    Color.Transparent
                                )
                            ),
                            start = Offset(0f, 1.dp.toPx()),
                            end = Offset(size.width, 1.dp.toPx()),
                            strokeWidth = 1.dp.toPx()
                        )
                    }
                }
                BlurEngineStyle.ULTRA_FROST -> {
                    // Dense, milky and cool: a visible icy frost diffusion veil with cool sky-blue base
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color.White.copy(alpha = if (blur.isDark) 0.34f else 0.46f),
                                        Color.White.copy(alpha = if (blur.isDark) 0.20f else 0.30f),
                                        Color(0xFFBAE6FD).copy(alpha = if (blur.isDark) 0.26f else 0.36f)
                                    )
                                )
                            )
                    )
                }
                BlurEngineStyle.FROSTED_GLASS -> {
                    // Smooth, velvety matte diffusion only: no painted speckle/noise dots.
                    Canvas(modifier = Modifier.matchParentSize()) {
                        drawRect(Color.White.copy(alpha = if (blur.isDark) 0.08f else 0.14f))
                    }
                }
                BlurEngineStyle.MORPH -> {
                    val primaryMorph = MaterialTheme.colorScheme.primary
                    val tertiaryMorph = MaterialTheme.colorScheme.tertiary
                    Canvas(modifier = Modifier.matchParentSize()) {
                        val phase = morphMotionProgress.value * 2f * PI.toFloat()
                        val angleCos = cos(phase)
                        val angleSin = sin(phase)
                        val cx = size.width * 0.5f
                        val cy = size.height * 0.5f
                        val reach = size.width * 0.65f
                        drawRect(
                            brush = Brush.linearGradient(
                                colors = listOf(
                                    primaryMorph.copy(alpha = if (blur.isDark) 0.24f else 0.22f),
                                    Color.Transparent,
                                    tertiaryMorph.copy(alpha = if (blur.isDark) 0.26f else 0.24f)
                                ),
                                start = Offset(cx - angleCos * reach, cy - angleSin * size.height),
                                end = Offset(cx + angleCos * reach, cy + angleSin * size.height)
                            )
                        )
                        drawRect(
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    Color.Black.copy(alpha = if (blur.isDark) 0.22f else 0.12f)
                                ),
                                startY = size.height * 0.48f,
                                endY = size.height
                            )
                        )
                        drawLine(
                            brush = Brush.horizontalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    Color.White.copy(alpha = if (blur.isDark) 0.48f else 0.70f),
                                    Color.Transparent
                                )
                            ),
                            start = Offset(size.width * 0.08f, 1.2.dp.toPx()),
                            end = Offset(size.width * 0.92f, 1.2.dp.toPx()),
                            strokeWidth = 1.2.dp.toPx()
                        )
                    }
                }
                BlurEngineStyle.LIQUID_GLASS -> {
                    // When Fletch Liquid is active, let real optical refraction and dispersion show
                    // without painting a tinted gradient veil across the glass.
                    if (!blur.useFletchLiquid && !rawThemeStyle.isAuroraBubble && !rawThemeStyle.isQuantumPrism) {
                        Canvas(modifier = Modifier.matchParentSize()) {
                            drawRect(
                                brush = Brush.linearGradient(
                                    colors = listOf(
                                        Color(0xFF67E8F9).copy(alpha = if (blur.isDark) 0.16f else 0.22f),
                                        Color.Transparent,
                                        Color(0xFFF472B6).copy(alpha = if (blur.isDark) 0.12f else 0.16f)
                                    )
                                )
                            )
                        }
                    }
                }
            }
        }

        content()
    }
}

@Composable
private fun GlassPillSegmentTabs(
    items: List<GlassTabItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    blur: GlassBlurStyle,
    variant: GlassTabVariant,
    minScrollableTabWidth: Dp,
    forceEqualWidth: Boolean,
    modifier: Modifier = Modifier
) {
    val hasSelection = selectedIndex in items.indices
    val clampedSelected = if (hasSelection) selectedIndex else 0
    val compact = variant == GlassTabVariant.CHIP
    val isSegmentedTrack = variant == GlassTabVariant.TOP_SEGMENTED
    val isDark = LocalIsDarkTheme.current
    val gap = if (compact) 6.dp else 2.dp

    val innerContent: @Composable () -> Unit = {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val effectiveMinScrollableTabWidth = if (compact) 72.dp else minScrollableTabWidth
            val minRequiredForEqual = if (items.size <= 2 && variant == GlassTabVariant.CHIP) {
                0.dp
            } else {
                effectiveMinScrollableTabWidth * items.size + gap * (items.size - 1)
            }
            // Never crop a label: if any label would not fit its equal-width slot, the strip becomes
            // swipeable and every chip keeps its full text.
            val measurer = rememberTextMeasurer()
            val labelStyle = (if (compact) MaterialTheme.typography.labelSmall else MaterialTheme.typography.labelMedium)
                .copy(fontWeight = FontWeight.SemiBold)
            val badgeStyle = MaterialTheme.typography.labelSmall
            val density = LocalDensity.current
            val widestLabelDp = remember(items, labelStyle, badgeStyle) {
                items.maxOfOrNull { item ->
                    val textPx = measurer.measure(item.label, labelStyle).size.width
                    val badgePx = item.badgeText?.let { measurer.measure(it, badgeStyle).size.width } ?: 0
                    with(density) { (textPx + badgePx).toDp() }
                } ?: 0.dp
            }
            // horizontal padding (24dp) + icon / check slot (22dp)
            val neededChipWidth = widestLabelDp + 46.dp
            val slotWidth = (maxWidth - gap * (items.size - 1)) / items.size
            val labelsTruncate = neededChipWidth > slotWidth
            val useScrollable = labelsTruncate || (!forceEqualWidth && maxWidth < minRequiredForEqual)

            if (!useScrollable) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(gap),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    items.forEachIndexed { index, item ->
                        GlassOptionChip(
                            item = item,
                            selected = hasSelection && index == clampedSelected,
                            blur = blur,
                            compact = compact,
                            inSegmentedTrack = isSegmentedTrack,
                            fillWidth = true,
                            onClick = {
                                item.onClick?.invoke()
                                onSelect(index)
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            } else {
                val scrollState = rememberScrollState()
                val itemLeftsPx = remember(items.size) { mutableStateListOf(*Array(items.size) { 0f }) }
                val itemWidthsPx = remember(items.size) { mutableStateListOf(*Array(items.size) { 0f }) }
                val selectedLeft = itemLeftsPx.getOrElse(clampedSelected) { 0f }
                val selectedWidth = itemWidthsPx.getOrElse(clampedSelected) { 0f }

                LaunchedEffect(clampedSelected, hasSelection, items.size, selectedLeft, selectedWidth) {
                    if (hasSelection && scrollState.maxValue > 0 && selectedWidth > 0f) {
                        val centerPx = selectedLeft + selectedWidth / 2f
                        val viewportPx = with(density) { maxWidth.toPx() }
                        val target = (centerPx - viewportPx / 2f).roundToInt().coerceIn(0, scrollState.maxValue)
                        scrollState.animateScrollTo(target)
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(scrollState),
                    horizontalArrangement = Arrangement.spacedBy(gap),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    items.forEachIndexed { index, item ->
                        GlassOptionChip(
                            item = item,
                            selected = hasSelection && index == clampedSelected,
                            blur = blur,
                            compact = compact,
                            inSegmentedTrack = isSegmentedTrack,
                            fillWidth = false,
                            onClick = {
                                item.onClick?.invoke()
                                onSelect(index)
                            },
                            modifier = Modifier
                                .defaultMinSize(minWidth = if (compact) 72.dp else minScrollableTabWidth)
                                .onGloballyPositioned { coords ->
                                    if (index < itemLeftsPx.size) {
                                        val left = coords.positionInParent().x
                                        val w = coords.size.width.toFloat()
                                        if (itemLeftsPx[index] != left) itemLeftsPx[index] = left
                                        if (itemWidthsPx[index] != w) itemWidthsPx[index] = w
                                    }
                                }
                        )
                    }
                }
            }
        }
    }

    if (isSegmentedTrack) {
        val isQuantumPrism = LocalRawThemeStyle.current.isQuantumPrism
        val trackTokens = if (isQuantumPrism) rememberObsidianGlassTokens() else null
        // Tactical Minimalist recessed smoked-glass track unifying page tabs
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = trackTokens?.trackFill
                ?: if (isDark) Color.White.copy(alpha = 0.055f) else Color.Black.copy(alpha = 0.045f),
            border = BorderStroke(
                1.dp,
                trackTokens?.trackBorder
                    ?: if (isDark) Color.White.copy(alpha = 0.11f) else Color.Black.copy(alpha = 0.08f)
            ),
            modifier = modifier.fillMaxWidth()
        ) {
            Box(modifier = Modifier.padding(3.dp)) {
                innerContent()
            }
        }
    } else {
        Box(modifier = modifier.fillMaxWidth()) {
            innerContent()
        }
    }
}

/**
 * Tactical Minimalist option tab/chip:
 * - Inside TOP_SEGMENTED recessed track: rimless frosted lift + thin glowing underline filament.
 * - As CHIP strip: calm rimless tonal glass capsule with soft border and zero noisy double rims.
 */
@Composable
private fun GlassOptionChip(
    item: GlassTabItem,
    selected: Boolean,
    blur: GlassBlurStyle,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = true,
    inSegmentedTrack: Boolean = false,
    fillWidth: Boolean = false
) {
    val tokens = rememberObsidianGlassTokens(overrideAccent = item.accentColor)
    val effectivePriority = LocalEffectivePerformancePriority.current
    val haptics = LocalNetGateHaptics.current
    val chipShape = if (inSegmentedTrack) RoundedCornerShape(13.dp) else CircleShape

    val colorSpec = MotionTokens.cleanTween<Color>(
        durationMillis = blur.indicatorTransitionMillis,
        priority = effectivePriority,
        isReducedMotion = blur.isReducedMotion
    )
    val fg by animateColorAsState(
        targetValue = if (selected) tokens.chipActiveContentColor else tokens.chipInactiveContentColor,
        animationSpec = colorSpec,
        label = "glassChipFg"
    )
    val isQuantumPrismChip = LocalRawThemeStyle.current.isQuantumPrism
    val displayIcon = if (selected) item.activeIcon else (item.inactiveIcon ?: item.activeIcon)

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .then(if (fillWidth) Modifier.fillMaxWidth() else Modifier)
            .alpha(if (item.enabled) 1f else 0.5f)
            .then(
                if (selected && !inSegmentedTrack &&
                    (!isQuantumPrismChip ||
                        (effectivePriority != VisualPerformancePriority.BATTERY_EFFICIENCY && !blur.isReducedMotion))
                ) {
                    Modifier.glassGlow(
                        color = tokens.chipActiveGlowColor,
                        intensity = if (isQuantumPrismChip) {
                            if (tokens.isDark) 0.36f else 0.20f
                        } else {
                            if (tokens.isDark) 0.55f else 0.28f
                        },
                        blurRadius = if (isQuantumPrismChip) 7.dp else 8.dp,
                        shape = chipShape
                    )
                } else {
                    Modifier
                }
            )
            .clip(chipShape)
            .then(
                when {
                    selected -> Modifier
                        .background(brush = tokens.chipActiveFillBrush, shape = chipShape)
                        .drawWithContent {
                            drawContent()
                            val insetX = size.width * 0.16f
                            drawLine(
                                brush = tokens.activePillSpecularBrush,
                                start = Offset(insetX, 0.9.dp.toPx()),
                                end = Offset(size.width - insetX, 0.9.dp.toPx()),
                                strokeWidth = 0.9.dp.toPx()
                            )
                        }
                        .border(width = 1.dp, brush = tokens.chipActiveRimBrush, shape = chipShape)
                    inSegmentedTrack -> Modifier
                    else -> Modifier
                        .background(color = tokens.chipInactiveFill, shape = chipShape)
                        .border(width = 0.85.dp, color = tokens.chipInactiveBorder, shape = chipShape)
                }
            )
            .semantics(mergeDescendants = true) {
                this.contentDescription = item.label
                this.selected = selected
            }
            .clickable(
                enabled = item.enabled,
                role = Role.Tab,
                onClick = {
                    haptics.perform(NetGateHapticCue.CHIP_SELECT)
                    onClick()
                }
            )
            .then(if (item.testTag.isNotEmpty()) Modifier.testTag(item.testTag) else Modifier)
    ) {
        Row(
            modifier = Modifier
                .then(if (fillWidth) Modifier.fillMaxWidth() else Modifier)
                .heightIn(min = if (compact) 34.dp else 40.dp)
                .padding(horizontal = if (compact) 11.dp else 13.dp, vertical = if (compact) 6.dp else 8.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (displayIcon != null) {
                val tabIconColor = if (selected) tokens.accent else fg
                if (item.twoTone) {
                    IconsaxTwoToneIcon(
                        imageVector = displayIcon,
                        contentDescription = item.contentDescription,
                        primaryColor = tabIconColor,
                        secondaryColor = tabIconColor.copy(alpha = 0.50f),
                        iconSize = if (compact) 14.dp else 16.dp
                    )
                } else {
                    Icon(
                        imageVector = displayIcon,
                        contentDescription = item.contentDescription,
                        tint = tabIconColor,
                        modifier = Modifier.size(if (compact) 14.dp else 16.dp)
                    )
                }
                Spacer(modifier = Modifier.width(if (compact) 5.dp else 6.dp))
            } else if (selected && item.showSelectedCheckmark && !inSegmentedTrack) {
                Box(
                    modifier = Modifier
                        .size(5.dp)
                        .clip(CircleShape)
                        .background(tokens.accent)
                )
                Spacer(modifier = Modifier.width(6.dp))
            }
            Text(
                text = item.label,
                style = (if (compact) MaterialTheme.typography.labelSmall else MaterialTheme.typography.labelMedium).copy(
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                ),
                color = fg,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
            if (!item.badgeText.isNullOrBlank()) {
                Spacer(modifier = Modifier.width(5.dp))
                Surface(
                    shape = CircleShape,
                    color = if (selected) tokens.activeBadgeFill else tokens.inactiveBadgeFill
                ) {
                    Text(
                        text = item.badgeText,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = if (selected) fg else (item.badgeColor ?: tokens.chipInactiveContentColor),
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun GlassBottomNavTabs(
    items: List<GlassTabItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    blur: GlassBlurStyle,
    isDimmed: Boolean,
    showPageIndicatorDots: Boolean,
    modifier: Modifier = Modifier
) {
    when (LocalBottomNavConfig.current.navStyle) {
        BottomNavStyle.EDGE_DOCK -> GlassEdgeDockNavBar(
            items = items,
            selectedIndex = selectedIndex,
            onSelect = onSelect,
            blur = blur,
            isDimmed = isDimmed,
            modifier = modifier
        )
        BottomNavStyle.EXPANDING_GLOW -> GlassExpandingGlowNavBar(
            items = items,
            selectedIndex = selectedIndex,
            onSelect = onSelect,
            blur = blur,
            isDimmed = isDimmed,
            showPageIndicatorDots = showPageIndicatorDots,
            modifier = modifier
        )
        BottomNavStyle.SPLIT_ACTION -> GlassSplitActionNavBar(
            items = items,
            selectedIndex = selectedIndex,
            onSelect = onSelect,
            blur = blur,
            isDimmed = isDimmed,
            showPageIndicatorDots = showPageIndicatorDots,
            modifier = modifier
        )
        BottomNavStyle.FLOATING_PILL,
        BottomNavStyle.VERTICAL_RAIL -> GlassFloatingPillNavBar(
            items = items,
            selectedIndex = selectedIndex,
            onSelect = onSelect,
            blur = blur,
            isDimmed = isDimmed,
            showPageIndicatorDots = showPageIndicatorDots,
            modifier = modifier
        )
    }
}

@Composable
internal fun GlassFloatingPillNavBar(
    items: List<GlassTabItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    blur: GlassBlurStyle,
    isDimmed: Boolean,
    showPageIndicatorDots: Boolean,
    includeOuterPadding: Boolean = true,
    effectiveVisibleCountOverride: Int? = null,
    modifier: Modifier = Modifier
) {
    if (items.isEmpty()) return
    val hasSelection = selectedIndex in items.indices
    val clampedSelected = if (hasSelection) selectedIndex else 0
    val sharedShape = CircleShape

    val navConfig = LocalBottomNavConfig.current
    val barHeight = navConfig.heightOption.heightDp.coerceAtLeast(48.dp)
    val maxContainerWidth = navConfig.widthOption.maxDp
    val iconSize = navConfig.iconScale.iconSize
    val fontSize = navConfig.iconScale.fontSize
    val scrollState = rememberScrollState()

    // "Icons shown at once" setting: exactly this many tabs are fully visible; the rest are
    // reached by swiping the bar. A sliver of the next tab peeks in to signal there is more.
    val visibleCount = (effectiveVisibleCountOverride ?: navConfig.visibleCount).coerceIn(1, items.size)
    val needsScroll = items.size > visibleCount
    val context = LocalContext.current
    val density = LocalDensity.current
    val navHaptics = LocalNetGateHaptics.current

    val canScrollBack by remember { derivedStateOf { scrollState.canScrollBackward } }
    val canScrollForward by remember { derivedStateOf { scrollState.canScrollForward } }
    val scrollPage by remember(items.size, visibleCount) {
        derivedStateOf {
            val pages = ceil(items.size / visibleCount.toFloat()).toInt()
            if (scrollState.maxValue <= 0 || pages <= 1) {
                0
            } else {
                ((scrollState.value.toFloat() / scrollState.maxValue) * (pages - 1)).roundToInt()
            }
        }
    }

    // One-time swipe hint: a short nudge to the right and back, only while the user has never
    // swiped the bar themselves and only for the first few launches.
    LaunchedEffect(needsScroll, blur.isReducedMotion, isDimmed) {
        if (!needsScroll || blur.isReducedMotion || isDimmed) return@LaunchedEffect
        if (BottomNavConfigManager.getNudgeCount(context) >= MAX_NAV_SWIPE_NUDGES) return@LaunchedEffect
        delay(1200)
        snapshotFlow { scrollState.maxValue }.first { it > 0 }
        if (!scrollState.canScrollForward) return@LaunchedEffect
        val start = scrollState.value
        val distancePx = with(density) { 28.dp.toPx() }.roundToInt()
        scrollState.animateScrollTo(
            (start + distancePx).coerceAtMost(scrollState.maxValue),
            tween(durationMillis = 450, easing = FastOutSlowInEasing)
        )
        scrollState.animateScrollTo(
            start,
            spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow)
        )
        BottomNavConfigManager.incrementNudge(context)
    }
    // As soon as the user drags the bar, they know it scrolls: never nudge again.
    LaunchedEffect(scrollState) {
        scrollState.interactionSource.interactions.collect { interaction ->
            if (interaction is DragInteraction.Start) {
                BottomNavConfigManager.markNudgeDone(context)
            }
        }
    }

    val effectivePriority = LocalEffectivePerformancePriority.current
    // Selection transitions stay in the 180-250 ms range at Balanced/Quality and snap
    // when Reduced Motion, lifecycle pause, or disabled motion policy is active.
    val selectionReducedMotion = blur.isReducedMotion || !LocalAnimationPolicy.current.canAnimate
    val selectionDurationMillis = (220f * effectivePriority.motionDurationScale)
        .roundToInt()
        .coerceIn(180, 250)
    val offsetSpec = if (selectionReducedMotion) {
        snap<Dp>()
    } else {
        tween<Dp>(durationMillis = selectionDurationMillis, easing = FastOutSlowInEasing)
    }
    val alphaSpec = if (selectionReducedMotion) {
        snap<Float>()
    } else {
        tween<Float>(durationMillis = selectionDurationMillis, easing = FastOutSlowInEasing)
    }
    val selectionFloatSpec = if (selectionReducedMotion) {
        snap<Float>()
    } else {
        tween<Float>(durationMillis = selectionDurationMillis, easing = FastOutSlowInEasing)
    }

    Column(
        modifier = if (includeOuterPadding) {
            modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 14.dp)
                .padding(top = 6.dp, bottom = 8.dp)
        } else {
            modifier.fillMaxWidth()
        },
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        GlassContainerSurface(
            blur = blur,
            shape = sharedShape,
            isNavigationBar = true,
            modifier = Modifier
                .widthIn(max = maxContainerWidth)
                .fillMaxWidth()
                .testTag("floating_frosted_nav_bar")
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 4.dp)
            ) {
                val isDenseBar = visibleCount >= 7
                val gap = if (isDenseBar) 1.dp else 2.dp
                // Small inset at both ends of the scrolling strip so the first icon is not flush
                // against the rounded edge; the next tab still peeks in as a sliver on the right.
                val edgePad = if (needsScroll) 6.dp else 0.dp
                val tabWidth = if (needsScroll) {
                    // edgePad + visibleCount full tabs + a 0.4 tab sliver of the next one
                    ((maxWidth - edgePad - gap * visibleCount) / (visibleCount + 0.4f)).coerceAtLeast(30.dp)
                } else {
                    ((maxWidth - gap * (items.size - 1)) / items.size).coerceAtMost(72.dp)
                }
                val tabsTotalWidth = tabWidth * items.size + gap * (items.size - 1)
                val contentWidth = if (needsScroll) tabsTotalWidth + edgePad * 2 else maxWidth
                // Scrolling: inset by edgePad. Not scrolling and tabs don't fill the bar: centre them.
                val startPad = if (needsScroll) edgePad else ((maxWidth - tabsTotalWidth) / 2).coerceAtLeast(0.dp)
                val targetIndicatorOffset = startPad + (tabWidth + gap) * clampedSelected
                // Edge fades are a transparency mask on the scrolling strip (no painted overlay), so
                // the frosted glass behind the bar is never tinted or darkened.
                val fadeStartAlpha = animateFloatAsState(
                    targetValue = if (needsScroll && canScrollBack) 1f else 0f,
                    animationSpec = if (blur.isReducedMotion) snap<Float>() else tween<Float>(180),
                    label = "glassBottomNavFadeStart"
                )
                val fadeEndAlpha = animateFloatAsState(
                    targetValue = if (needsScroll && canScrollForward) 1f else 0f,
                    animationSpec = if (blur.isReducedMotion) snap<Float>() else tween<Float>(180),
                    label = "glassBottomNavFadeEnd"
                )

                val indicatorOffset by animateDpAsState(
                    targetValue = targetIndicatorOffset,
                    animationSpec = offsetSpec,
                    label = "glassBottomNavOffset"
                )
                val indicatorAlpha by animateFloatAsState(
                    targetValue = when {
                        !hasSelection -> 0f
                        isDimmed -> 0.28f
                        else -> 1f
                    },
                    animationSpec = alphaSpec,
                    label = "glassBottomNavIndicatorAlpha"
                )

                val scrollAnimSpec = MotionTokens.emphasisSpring<Float>(
                    themeStyle = blur.themeStyle,
                    priority = effectivePriority,
                    isReducedMotion = blur.isReducedMotion
                )
                LaunchedEffect(clampedSelected, hasSelection, needsScroll, contentWidth) {
                    if (hasSelection && needsScroll && scrollState.maxValue > 0) {
                        val targetPx = with(density) {
                            (edgePad + (tabWidth + gap) * clampedSelected - maxWidth / 2 + tabWidth / 2).toPx()
                        }
                        scrollState.animateScrollTo(
                            value = targetPx.toInt().coerceIn(0, scrollState.maxValue),
                            animationSpec = scrollAnimSpec
                        )
                    }
                }

                Box(
                    modifier = if (needsScroll) {
                        Modifier
                            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                            .drawWithContent {
                                drawContent()
                                val fadePx = 18.dp.toPx()
                                val startA = fadeStartAlpha.value
                                val endA = fadeEndAlpha.value
                                if (startA > 0.01f) {
                                    drawRect(
                                        brush = Brush.horizontalGradient(
                                            colors = listOf(Color.Black.copy(alpha = startA), Color.Transparent),
                                            startX = 0f,
                                            endX = fadePx
                                        ),
                                        topLeft = Offset.Zero,
                                        size = Size(fadePx, size.height),
                                        blendMode = BlendMode.DstOut
                                    )
                                }
                                if (endA > 0.01f) {
                                    drawRect(
                                        brush = Brush.horizontalGradient(
                                            colors = listOf(Color.Transparent, Color.Black.copy(alpha = endA)),
                                            startX = size.width - fadePx,
                                            endX = size.width
                                        ),
                                        topLeft = Offset(size.width - fadePx, 0f),
                                        size = Size(fadePx, size.height),
                                        blendMode = BlendMode.DstOut
                                    )
                                }
                            }
                            .horizontalScroll(scrollState)
                    } else {
                        Modifier.fillMaxWidth()
                    }
                ) {
                    Box(modifier = Modifier.width(contentWidth)) {
                        val rawThemeStyle = LocalRawThemeStyle.current
                        val isAuroraTheme = rawThemeStyle.isAuroraBubble
                        val isQuantumPrismTheme = rawThemeStyle.isQuantumPrism
                        val orbDiameter = minOf(tabWidth, barHeight)
                        val indicatorWidth = if (isAuroraTheme) {
                            (tabWidth - 2.dp).coerceAtLeast(barHeight)
                        } else {
                            orbDiameter
                        }
                        val indicatorHeight = if (isAuroraTheme) barHeight else orbDiameter
                        val orbOffsetX = indicatorOffset + (tabWidth - indicatorWidth) / 2f
                        val orbStrength = if (blur.isBlurActive) 1f else 0.72f
                        val tertiaryMorphColor = MaterialTheme.colorScheme.tertiary
                        val indicatorShape = if (isAuroraTheme) {
                            CircleShape
                        } else {
                            when (blur.blurStyle) {
                                BlurEngineStyle.LIQUID_GLASS -> CircleShape
                                BlurEngineStyle.MORPH -> RoundedCornerShape(18.dp)
                                BlurEngineStyle.SOFT_GLASS -> RoundedCornerShape(18.dp)
                                BlurEngineStyle.OFF,
                                BlurEngineStyle.ACRYLIC_PRO,
                                BlurEngineStyle.FROSTED_GLASS,
                                BlurEngineStyle.ULTRA_FROST -> RoundedCornerShape(16.dp)
                            }
                        }
                        val orbTopTint: Color
                        val orbMidTint: Color
                        val orbBottomTint: Color
                        val indicatorBorderBrush: Brush?
                        val indicatorBorderWidth: Dp
                        val useIndicatorGlow: Boolean
                        val indicatorGlowIntensity: Float

                        when (blur.blurStyle) {
                            BlurEngineStyle.LIQUID_GLASS -> if (isQuantumPrismTheme) {
                                val qpCyan = if (blur.isDark) QuantumPrismGlacialCyan else QuantumPrismLightCyan
                                val qpBlue = if (blur.isDark) QuantumPrismGlacierBlue else QuantumPrismLightGlacierBlue
                                val qpViolet = if (blur.isDark) QuantumPrismViolet else QuantumPrismLightViolet
                                val qpBase = if (blur.isDark) QuantumPrismMidnightInk else Color.White
                                orbTopTint = lerp(qpBase, qpCyan, if (blur.isDark) 0.18f else 0.12f)
                                    .copy(alpha = (if (blur.isDark) 0.72f else 0.86f) * orbStrength)
                                orbMidTint = lerp(qpBase, qpBlue, if (blur.isDark) 0.12f else 0.08f)
                                    .copy(alpha = (if (blur.isDark) 0.64f else 0.76f) * orbStrength)
                                orbBottomTint = lerp(qpBase, qpViolet, if (blur.isDark) 0.09f else 0.05f)
                                    .copy(alpha = (if (blur.isDark) 0.58f else 0.70f) * orbStrength)
                                indicatorBorderBrush = Brush.verticalGradient(
                                    colors = listOf(
                                        qpCyan.copy(alpha = if (blur.isDark) 0.38f else 0.34f),
                                        qpBlue.copy(alpha = if (blur.isDark) 0.18f else 0.16f),
                                        qpViolet.copy(alpha = if (blur.isDark) 0.22f else 0.18f)
                                    )
                                )
                                indicatorBorderWidth = 0.85.dp
                                useIndicatorGlow = effectivePriority != VisualPerformancePriority.BATTERY_EFFICIENCY &&
                                    !selectionReducedMotion
                                indicatorGlowIntensity = if (blur.isDark) 0.24f else 0.14f
                            } else {
                                orbTopTint = lerp(blur.accentColor, Color.White, if (blur.isDark) 0.34f else 0.45f)
                                    .copy(alpha = (if (blur.isDark) 0.32f else 0.38f) * orbStrength)
                                orbMidTint = blur.accentColor
                                    .copy(alpha = (if (blur.isDark) 0.24f else 0.20f) * orbStrength)
                                orbBottomTint = blur.accentColor
                                    .copy(alpha = (if (blur.isDark) 0.14f else 0.10f) * orbStrength)
                                indicatorBorderBrush = Brush.verticalGradient(
                                    colors = listOf(
                                        Color.White.copy(alpha = if (blur.isDark) 0.62f else 0.88f),
                                        blur.accentColor.copy(alpha = if (blur.isDark) 0.38f else 0.34f),
                                        Color.White.copy(alpha = if (blur.isDark) 0.22f else 0.44f)
                                    )
                                )
                                indicatorBorderWidth = 1.15.dp
                                useIndicatorGlow = true
                                indicatorGlowIntensity = 0.85f
                            }
                            BlurEngineStyle.MORPH -> {
                                orbTopTint = lerp(blur.accentColor, Color.White, if (blur.isDark) 0.18f else 0.28f)
                                    .copy(alpha = if (blur.isDark) 0.42f else 0.36f)
                                orbMidTint = lerp(blur.accentColor, tertiaryMorphColor, 0.42f)
                                    .copy(alpha = if (blur.isDark) 0.36f else 0.30f)
                                orbBottomTint = tertiaryMorphColor
                                    .copy(alpha = if (blur.isDark) 0.28f else 0.22f)
                                indicatorBorderBrush = Brush.linearGradient(
                                    colors = listOf(
                                        Color.White.copy(alpha = if (blur.isDark) 0.50f else 0.72f),
                                        blur.accentColor.copy(alpha = 0.55f),
                                        tertiaryMorphColor.copy(alpha = 0.45f)
                                    )
                                )
                                indicatorBorderWidth = 1.2.dp
                                useIndicatorGlow = false
                                indicatorGlowIntensity = 0f
                            }
                            BlurEngineStyle.ULTRA_FROST,
                            BlurEngineStyle.FROSTED_GLASS -> {
                                val isUltra = blur.blurStyle == BlurEngineStyle.ULTRA_FROST
                                val frostWhite = if (isUltra) Color(0xFFE0F2FE) else Color.White
                                orbTopTint = lerp(blur.accentColor, frostWhite, if (blur.isDark) 0.36f else 0.56f)
                                    .copy(alpha = if (isUltra) (if (blur.isDark) 0.38f else 0.52f) else (if (blur.isDark) 0.30f else 0.42f))
                                orbMidTint = lerp(blur.accentColor, frostWhite, if (blur.isDark) 0.20f else 0.36f)
                                    .copy(alpha = if (isUltra) 0.30f else 0.24f)
                                orbBottomTint = blur.accentColor.copy(alpha = if (isUltra) 0.24f else 0.18f)
                                indicatorBorderBrush = Brush.verticalGradient(
                                    colors = listOf(
                                        Color.White.copy(alpha = if (blur.isDark) 0.44f else 0.72f),
                                        frostWhite.copy(alpha = if (blur.isDark) 0.22f else 0.40f)
                                    )
                                )
                                indicatorBorderWidth = 1.dp
                                useIndicatorGlow = false
                                indicatorGlowIntensity = 0f
                            }
                            BlurEngineStyle.ACRYLIC_PRO -> {
                                orbTopTint = lerp(blur.accentColor, Color.White, 0.20f)
                                    .copy(alpha = if (blur.isDark) 0.30f else 0.28f)
                                orbMidTint = blur.accentColor.copy(alpha = if (blur.isDark) 0.24f else 0.22f)
                                orbBottomTint = blur.accentColor.copy(alpha = if (blur.isDark) 0.16f else 0.14f)
                                indicatorBorderBrush = Brush.verticalGradient(
                                    colors = listOf(
                                        Color.White.copy(alpha = if (blur.isDark) 0.36f else 0.58f),
                                        blur.accentColor.copy(alpha = 0.28f)
                                    )
                                )
                                indicatorBorderWidth = 1.dp
                                useIndicatorGlow = false
                                indicatorGlowIntensity = 0f
                            }
                            BlurEngineStyle.SOFT_GLASS -> {
                                orbTopTint = Color.White.copy(alpha = if (blur.isDark) 0.16f else 0.32f)
                                orbMidTint = blur.accentColor.copy(alpha = if (blur.isDark) 0.16f else 0.14f)
                                orbBottomTint = blur.accentColor.copy(alpha = if (blur.isDark) 0.08f else 0.08f)
                                indicatorBorderBrush = Brush.verticalGradient(
                                    colors = listOf(
                                        Color.White.copy(alpha = if (blur.isDark) 0.40f else 0.68f),
                                        Color.White.copy(alpha = if (blur.isDark) 0.10f else 0.22f)
                                    )
                                )
                                indicatorBorderWidth = 0.9.dp
                                useIndicatorGlow = false
                                indicatorGlowIntensity = 0f
                            }
                            BlurEngineStyle.OFF -> {
                                val solidIndicator = blur.indicatorColor.copy(alpha = 0.92f)
                                orbTopTint = solidIndicator
                                orbMidTint = solidIndicator
                                orbBottomTint = solidIndicator
                                indicatorBorderBrush = null
                                indicatorBorderWidth = 0.dp
                                useIndicatorGlow = false
                                indicatorGlowIntensity = 0f
                            }
                        }
                        val effectiveContainerBg = blur.containerColor.compositeOver(MaterialTheme.colorScheme.background)
                        val effectiveOrbBg = orbMidTint.compositeOver(effectiveContainerBg)
                        val activeOrbContentColor = resolveWcagAccessibleContentColor(
                            background = effectiveOrbBg,
                            preferred = if (blur.blurStyle == BlurEngineStyle.OFF) {
                                blur.activeContentColor
                            } else if (blur.isDark) {
                                Color.White
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                            secondaryFallback = blur.activeContentColor,
                            minRatio = 4.5f
                        )

                        // Active tab indicator styled per active bottom-bar BlurEngineStyle
                        val qpNavCyan = if (blur.isDark) QuantumPrismGlacialCyan else QuantumPrismLightCyan
                        val qpNavInactive = if (blur.isDark) {
                            QuantumPrismDarkInkSecondary.copy(alpha = 0.72f)
                        } else {
                            QuantumPrismLightInkSecondary.copy(alpha = 0.74f)
                        }
                        if (indicatorAlpha > 0.01f) {
                            if (isQuantumPrismTheme) {
                                val washWidth = (tabWidth - 4.dp).coerceAtLeast(40.dp)
                                val washOffsetX = indicatorOffset + (tabWidth - washWidth) / 2f
                                Box(
                                    modifier = Modifier
                                        .offset(x = washOffsetX)
                                        .size(width = washWidth, height = barHeight)
                                        .align(Alignment.CenterStart)
                                        .graphicsLayer { alpha = indicatorAlpha }
                                        .drawBehind {
                                            drawRect(
                                                brush = Brush.radialGradient(
                                                    colors = listOf(
                                                        qpNavCyan.copy(alpha = if (blur.isDark) 0.14f else 0.10f),
                                                        Color.Transparent
                                                    ),
                                                    center = Offset(size.width / 2f, size.height * 0.62f),
                                                    radius = size.maxDimension * 0.68f
                                                )
                                            )
                                        }
                                )
                                val barWidth = 24.dp
                                Box(
                                    modifier = Modifier
                                        .offset(x = indicatorOffset + (tabWidth - barWidth) / 2f)
                                        .align(Alignment.BottomStart)
                                        .padding(bottom = 1.dp)
                                        .size(width = barWidth, height = 2.5.dp)
                                        .graphicsLayer { alpha = indicatorAlpha }
                                        .clip(CircleShape)
                                        .background(qpNavCyan)
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .offset(x = orbOffsetX)
                                        .size(width = indicatorWidth, height = indicatorHeight)
                                        .align(Alignment.CenterStart)
                                        .graphicsLayer { alpha = indicatorAlpha }
                                        .then(
                                            if (isAuroraTheme && !isDimmed && hasSelection) {
                                                Modifier.auroraConicRim(
                                                    shape = indicatorShape,
                                                    variant = AuroraRimVariant.NAV_PILL,
                                                    strokeWidth = 1.5.dp,
                                                    glowEnabled = true
                                                )
                                            } else if (useIndicatorGlow && !isDimmed && hasSelection && blur.isBlurActive) {
                                                Modifier.glassGlow(
                                                    color = blur.accentColor,
                                                    enabled = true,
                                                    shape = indicatorShape,
                                                    intensity = indicatorGlowIntensity,
                                                    blurRadius = if (blur.blurStyle == BlurEngineStyle.LIQUID_GLASS) 12.dp else 7.dp
                                                )
                                            } else {
                                                Modifier
                                            }
                                        )
                                        .clip(indicatorShape)
                                        .then(
                                            if (isAuroraTheme) {
                                                Modifier.drawBehind {
                                                    drawRect(
                                                        brush = Brush.radialGradient(
                                                            colors = if (blur.isDark) {
                                                                listOf(
                                                                    Color.White.copy(alpha = 0.36f),
                                                                    Color(0xFF3E4266).copy(alpha = 0.80f),
                                                                    Color(0xFF1A1C2C).copy(alpha = 0.94f)
                                                                )
                                                            } else {
                                                                listOf(
                                                                    Color.White.copy(alpha = 0.96f),
                                                                    Color(0xFFE0E6F8).copy(alpha = 0.88f),
                                                                    Color(0xFFCBD4F2).copy(alpha = 0.84f)
                                                                )
                                                            },
                                                            center = Offset(size.width * 0.32f, size.height * 0.22f),
                                                            radius = size.maxDimension * 0.95f
                                                        )
                                                    )
                                                }
                                            } else {
                                                Modifier
                                                    .background(
                                                        brush = Brush.verticalGradient(
                                                            colors = listOf(orbTopTint, orbMidTint, orbBottomTint)
                                                        ),
                                                        shape = indicatorShape
                                                    )
                                                    .then(
                                                        if (indicatorBorderBrush != null && indicatorBorderWidth > 0.dp) {
                                                            Modifier.border(
                                                                width = indicatorBorderWidth,
                                                                brush = indicatorBorderBrush,
                                                                shape = indicatorShape
                                                            )
                                                        } else {
                                                            Modifier
                                                        }
                                                    )
                                            }
                                        )
                                )
                            }
                        }

                        val selectedSecondaryTint = twoToneNavSecondaryColor(
                            themeSecondary = MaterialTheme.colorScheme.secondary,
                            onSurface = MaterialTheme.colorScheme.onSurface,
                            inactiveContentColor = blur.inactiveContentColor,
                            selected = true
                        )
                        val unselectedSecondaryTint = twoToneNavSecondaryColor(
                            themeSecondary = MaterialTheme.colorScheme.secondary,
                            onSurface = MaterialTheme.colorScheme.onSurface,
                            inactiveContentColor = blur.inactiveContentColor,
                            selected = false
                        )

                        Row(
                            modifier = Modifier
                                .width(contentWidth)
                                .padding(start = startPad),
                            horizontalArrangement = Arrangement.spacedBy(gap),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            items.forEachIndexed { index, item ->
                                val isSelected = !isDimmed && hasSelection && index == clampedSelected
                                val colorSpec = if (selectionReducedMotion) {
                                    androidx.compose.animation.core.snap<Color>()
                                } else {
                                    tween<Color>(
                                        durationMillis = selectionDurationMillis,
                                        easing = FastOutSlowInEasing
                                    )
                                }
                                val targetLabelColor = when {
                                    isQuantumPrismTheme && isSelected -> qpNavCyan
                                    isQuantumPrismTheme -> qpNavInactive
                                    isSelected -> activeOrbContentColor
                                    else -> blur.inactiveContentColor
                                }
                                val targetIconColor = when {
                                    isQuantumPrismTheme && isSelected -> qpNavCyan
                                    isQuantumPrismTheme -> qpNavInactive
                                    isSelected -> blur.accentColor
                                    else -> blur.inactiveContentColor
                                }
                                val contentTint by animateColorAsState(
                                    targetValue = targetLabelColor,
                                    animationSpec = colorSpec,
                                    label = "glassBottomNavTabTint"
                                )
                                // Icon primary layer uses the active theme accent at full strength.
                                val iconPrimaryTint by animateColorAsState(
                                    targetValue = targetIconColor,
                                    animationSpec = colorSpec,
                                    label = "glassBottomNavIconPrimaryTint"
                                )
                                val secondaryTint by animateColorAsState(
                                    targetValue = when {
                                        isQuantumPrismTheme && isSelected -> qpNavCyan.copy(alpha = 0.62f)
                                        isQuantumPrismTheme -> qpNavInactive.copy(alpha = 0.50f)
                                        isSelected -> selectedSecondaryTint
                                        else -> unselectedSecondaryTint
                                    },
                                    animationSpec = colorSpec,
                                    label = "glassBottomNavTabSecondaryTint"
                                )
                                val iconScale by animateFloatAsState(
                                    targetValue = if (isSelected) 1.10f else 1f,
                                    animationSpec = selectionFloatSpec,
                                    label = "glassBottomNavIconScale"
                                )
                                val iconVector = if (isSelected) {
                                    item.activeIcon
                                } else {
                                    item.inactiveIcon ?: item.activeIcon
                                }

                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center,
                                    modifier = Modifier
                                        .width(tabWidth)
                                        .minimumInteractiveComponentSize()
                                        .heightIn(min = barHeight)
                                        .clip(sharedShape)
                                        .semantics { selected = isSelected }
                                        .clickable(
                                            enabled = item.enabled,
                                            interactionSource = remember { MutableInteractionSource() },
                                            indication = null,
                                            role = Role.Tab,
                                            onClick = {
                                                navHaptics.perform(NetGateHapticCue.NAV_TAB)
                                                item.onClick?.invoke()
                                                onSelect(index)
                                            }
                                        )
                                        .padding(horizontal = if (isDenseBar) 2.dp else 4.dp, vertical = 4.dp)
                                        .then(
                                            if (item.testTag.isNotEmpty()) Modifier.testTag(item.testTag) else Modifier
                                        )
                                ) {
                                    if (iconVector != null) {
                                        IconsaxTwoToneIcon(
                                            imageVector = iconVector,
                                            contentDescription = item.contentDescription,
                                            primaryColor = iconPrimaryTint,
                                            secondaryColor = secondaryTint,
                                            iconSize = iconSize,
                                            modifier = Modifier.graphicsLayer {
                                                scaleX = iconScale
                                                scaleY = iconScale
                                            }
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                    }
                                    Text(
                                        text = item.label,
                                        color = contentTint,
                                        fontSize = fontSize,
                                        lineHeight = (fontSize.value + 2f).sp,
                                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Dots follow scroll pages when the bar scrolls; otherwise they mirror the selected tab.
        val dotCount = if (needsScroll) ceil(items.size / visibleCount.toFloat()).toInt() else items.size
        if (showPageIndicatorDots && dotCount > 1) {
            Spacer(modifier = Modifier.height(5.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(1.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.testTag("glass_pill_page_dots")
            ) {
                repeat(dotCount) { index ->
                    val isCurrent = if (needsScroll) {
                        index == scrollPage
                    } else {
                        !isDimmed && hasSelection && index == clampedSelected
                    }
                    val dotWidth by animateDpAsState(
                        targetValue = if (isCurrent) 14.dp else 4.dp,
                        animationSpec = offsetSpec,
                        label = "navPageDotWidth_$index"
                    )
                    Box(
                        modifier = Modifier
                            .height(4.dp)
                            .width(dotWidth)
                            .clip(CircleShape)
                            .background(
                                if (isCurrent) {
                                    blur.accentColor.copy(alpha = 0.90f)
                                } else {
                                    blur.inactiveContentColor.copy(alpha = 0.34f)
                                }
                            )
                    )
                }
            }
        }
    }
}

/**
 * Multi-row / FlowRow container matching [GlassTabs] for wrapped chip groups and 2-column grids.
 * Unselected chips sit directly on a completely transparent background with zero stray boxes.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GlassChipFlowGroup(
    items: List<GlassTabItem>,
    selectedIndex: Int?,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    @Suppress("UNUSED_PARAMETER") showContainerTrack: Boolean = true,
    horizontalSpacing: Dp = 8.dp,
    verticalSpacing: Dp = 8.dp
) {
    if (items.isEmpty()) return
    val selectedAccent = selectedIndex?.let { items.getOrNull(it)?.accentColor }
        ?: MaterialTheme.colorScheme.primary
    val blur = useBlurStyle(accentColor = selectedAccent)

    // Wrapping chips, no dark tray behind them: same look as Smart Protection Profiles.
    FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(horizontalSpacing),
        verticalArrangement = Arrangement.spacedBy(verticalSpacing),
        itemVerticalAlignment = Alignment.CenterVertically
    ) {
        items.forEachIndexed { index, item ->
            GlassChipPill(
                item = item,
                selected = selectedIndex == index,
                blur = blur,
                onClick = {
                    item.onClick?.invoke()
                    onSelect(index)
                }
            )
        }
    }
}

/**
 * Single chip / option pill, rendered with the shared [GlassOptionChip] look.
 */
@Composable
fun GlassChipPill(
    item: GlassTabItem,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    blur: GlassBlurStyle = useBlurStyle(accentColor = item.accentColor ?: MaterialTheme.colorScheme.primary),
    fillWidth: Boolean = false
) {
    GlassOptionChip(
        item = item,
        selected = selected,
        blur = blur,
        onClick = onClick,
        modifier = modifier,
        compact = true,
        fillWidth = fillWidth
    )
}

/**
 * Shared glass container tray for 2-column grids or custom chip layouts.
 */
@Composable
fun GlassGroupTrack(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(22.dp),
    content: @Composable BoxScope.() -> Unit
) {
    val blur = useBlurStyle()
    GlassContainerSurface(
        blur = blur,
        shape = shape,
        modifier = modifier
    ) {
        Box(modifier = Modifier.padding(0.dp)) {
            content()
        }
    }
}

/**
 * Unified glass popup menu replacing Material DropdownMenu / DropdownMenuItem.
 */
@Composable
fun GlassDropdownMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    if (!expanded) return
    if (LocalRawThemeStyle.current.isQuantumPrism) {
        QuantumPrismDropdownMenu(
            expanded = true,
            onDismissRequest = onDismissRequest,
            modifier = modifier,
            content = content
        )
        return
    }
    val blur = useBlurStyle(useOverlayLiquid = true)
    val menuShape = RoundedCornerShape(18.dp)
    val density = LocalDensity.current
    val yOffsetPx = with(density) { 4.dp.roundToPx() }

    Popup(
        alignment = Alignment.TopStart,
        offset = IntOffset(0, yOffsetPx),
        onDismissRequest = onDismissRequest,
        properties = PopupProperties(focusable = true)
    ) {
        GlassContainerSurface(
            blur = blur,
            shape = menuShape,
            isMenu = true,
            modifier = modifier
                .widthIn(min = 180.dp, max = 280.dp)
        ) {
            Column(
                modifier = Modifier.padding(0.dp),
                verticalArrangement = Arrangement.spacedBy(0.dp),
                content = content
            )
        }
    }
}

@Composable
fun GlassDropdownMenuItem(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    leadingIconTint: Color? = null,
    selected: Boolean = false,
    enabled: Boolean = true
) {
    if (LocalRawThemeStyle.current.isQuantumPrism) {
        QuantumPrismDropdownMenuItem(
            text = text,
            onClick = onClick,
            modifier = modifier,
            leadingIcon = leadingIcon,
            leadingIconTint = leadingIconTint,
            selected = selected,
            enabled = enabled
        )
        return
    }
    val blur = useBlurStyle(useOverlayLiquid = true)
    val effectivePriority = LocalEffectivePerformancePriority.current
    val haptics = LocalNetGateHaptics.current
    val itemShape = RoundedCornerShape(14.dp)
    val colorSpec = MotionTokens.cleanTween<Color>(
        durationMillis = blur.indicatorTransitionMillis,
        priority = effectivePriority,
        isReducedMotion = blur.isReducedMotion
    )
    val itemBg by animateColorAsState(
        targetValue = if (selected) blur.indicatorColor else Color.Transparent,
        animationSpec = colorSpec,
        label = "glassMenuItemBg"
    )
    val itemFg by animateColorAsState(
        targetValue = if (selected) blur.activeContentColor else blur.inactiveContentColor,
        animationSpec = colorSpec,
        label = "glassMenuItemFg"
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .heightIn(min = 48.dp)
            .clip(itemShape)
            .background(itemBg)
            .clickable(
                enabled = enabled,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {
                    haptics.perform(NetGateHapticCue.CHIP_SELECT)
                    onClick()
                }
            )
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (leadingIcon != null) {
            IconsaxTwoToneIcon(
                imageVector = leadingIcon,
                contentDescription = null,
                iconSize = 18.dp,
                primaryColor = if (selected) itemFg else (leadingIconTint ?: itemFg), secondaryColor = if (selected) itemFg else (leadingIconTint ?: itemFg).copy(alpha = 0.5f),
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge.copy(
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
            ),
            color = itemFg,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun GlassMenuList(
    items: List<GlassTabItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    blur: GlassBlurStyle,
    modifier: Modifier = Modifier
) {
    GlassContainerSurface(
        blur = blur,
        shape = RoundedCornerShape(18.dp),
        isMenu = true,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(0.dp),
            verticalArrangement = Arrangement.spacedBy(0.dp)
        ) {
            items.forEachIndexed { index, item ->
                val isSelected = selectedIndex == index
                val icon = if (isSelected) item.activeIcon else (item.inactiveIcon ?: item.activeIcon)
                GlassDropdownMenuItem(
                    text = item.label,
                    leadingIcon = icon,
                    selected = isSelected,
                    enabled = item.enabled,
                    onClick = {
                        item.onClick?.invoke()
                        onSelect(index)
                    },
                    modifier = if (item.testTag.isNotEmpty()) Modifier.testTag(item.testTag) else Modifier
                )
            }
        }
    }
}
