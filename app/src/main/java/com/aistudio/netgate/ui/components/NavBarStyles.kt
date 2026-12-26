package com.aistudio.netgate.ui.components

import io.eyram.iconsax.R as IconsaxR
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aistudio.netgate.data.model.BlurEngineStyle
import com.aistudio.netgate.data.model.VisualPerformancePriority
import com.aistudio.netgate.data.model.isAuroraBubble
import com.aistudio.netgate.data.model.isQuantumPrism
import com.aistudio.netgate.ui.haptics.LocalNetGateHaptics
import com.aistudio.netgate.ui.haptics.NetGateHapticCue
import com.aistudio.netgate.ui.theme.AuroraRimVariant
import com.aistudio.netgate.ui.theme.AuroraTealAccent
import com.aistudio.netgate.ui.theme.GlassBlurStyle
import com.aistudio.netgate.ui.theme.LocalAnimationPolicy
import com.aistudio.netgate.ui.theme.LocalEffectivePerformancePriority
import com.aistudio.netgate.ui.theme.LocalRawThemeStyle
import com.aistudio.netgate.ui.theme.MotionTokens
import com.aistudio.netgate.ui.theme.QuantumPrismDarkInkSecondary
import com.aistudio.netgate.ui.theme.QuantumPrismGlacialCyan
import com.aistudio.netgate.ui.theme.QuantumPrismGlacierBlue
import com.aistudio.netgate.ui.theme.QuantumPrismLightCyan
import com.aistudio.netgate.ui.theme.QuantumPrismLightGlacierBlue
import com.aistudio.netgate.ui.theme.QuantumPrismLightInkSecondary
import com.aistudio.netgate.ui.theme.QuantumPrismLightViolet
import com.aistudio.netgate.ui.theme.QuantumPrismMidnightInk
import com.aistudio.netgate.ui.theme.QuantumPrismViolet
import com.aistudio.netgate.ui.theme.auroraConicRim
import com.aistudio.netgate.ui.theme.glassGlow
import com.aistudio.netgate.ui.theme.resolveWcagAccessibleContentColor
import com.aistudio.netgate.ui.theme.useBlurStyle
import kotlin.math.ceil
import kotlin.math.roundToInt

private data class NavIndicatorPalette(
    val orbTopTint: Color,
    val orbMidTint: Color,
    val orbBottomTint: Color,
    val borderBrush: Brush?,
    val borderWidth: Dp,
    val useGlow: Boolean,
    val glowIntensity: Float,
    val activeContentColor: Color
)

@Composable
private fun rememberNavIndicatorPalette(blur: GlassBlurStyle): NavIndicatorPalette {
    val isQuantumPrismTheme = LocalRawThemeStyle.current.isQuantumPrism
    val effectivePriority = LocalEffectivePerformancePriority.current
    val tertiaryMorphColor = MaterialTheme.colorScheme.tertiary
    val surfaceBg = MaterialTheme.colorScheme.background
    val onSurface = MaterialTheme.colorScheme.onSurface
    val orbStrength = if (blur.isBlurActive) 1f else 0.72f

    val orbTopTint: Color
    val orbMidTint: Color
    val orbBottomTint: Color
    val borderBrush: Brush?
    val borderWidth: Dp
    val useGlow: Boolean
    val glowIntensity: Float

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
            borderBrush = Brush.verticalGradient(
                colors = listOf(
                    qpCyan.copy(alpha = if (blur.isDark) 0.38f else 0.34f),
                    qpBlue.copy(alpha = if (blur.isDark) 0.18f else 0.16f),
                    qpViolet.copy(alpha = if (blur.isDark) 0.22f else 0.18f)
                )
            )
            borderWidth = 0.85.dp
            useGlow = effectivePriority != VisualPerformancePriority.BATTERY_EFFICIENCY &&
                !blur.isReducedMotion
            glowIntensity = if (blur.isDark) 0.24f else 0.14f
        } else {
            orbTopTint = lerp(blur.accentColor, Color.White, if (blur.isDark) 0.34f else 0.45f)
                .copy(alpha = (if (blur.isDark) 0.32f else 0.38f) * orbStrength)
            orbMidTint = blur.accentColor
                .copy(alpha = (if (blur.isDark) 0.24f else 0.20f) * orbStrength)
            orbBottomTint = blur.accentColor
                .copy(alpha = (if (blur.isDark) 0.14f else 0.10f) * orbStrength)
            borderBrush = Brush.verticalGradient(
                colors = listOf(
                    Color.White.copy(alpha = if (blur.isDark) 0.62f else 0.88f),
                    blur.accentColor.copy(alpha = if (blur.isDark) 0.38f else 0.34f),
                    Color.White.copy(alpha = if (blur.isDark) 0.22f else 0.44f)
                )
            )
            borderWidth = 1.15.dp
            useGlow = true
            glowIntensity = 0.85f
        }
        BlurEngineStyle.MORPH -> {
            orbTopTint = lerp(blur.accentColor, Color.White, if (blur.isDark) 0.18f else 0.28f)
                .copy(alpha = if (blur.isDark) 0.42f else 0.36f)
            orbMidTint = lerp(blur.accentColor, tertiaryMorphColor, 0.42f)
                .copy(alpha = if (blur.isDark) 0.36f else 0.30f)
            orbBottomTint = tertiaryMorphColor
                .copy(alpha = if (blur.isDark) 0.28f else 0.22f)
            borderBrush = Brush.linearGradient(
                colors = listOf(
                    Color.White.copy(alpha = if (blur.isDark) 0.50f else 0.72f),
                    blur.accentColor.copy(alpha = 0.55f),
                    tertiaryMorphColor.copy(alpha = 0.45f)
                )
            )
            borderWidth = 1.2.dp
            useGlow = false
            glowIntensity = 0f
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
            borderBrush = Brush.verticalGradient(
                colors = listOf(
                    Color.White.copy(alpha = if (blur.isDark) 0.44f else 0.72f),
                    frostWhite.copy(alpha = if (blur.isDark) 0.22f else 0.40f)
                )
            )
            borderWidth = 1.dp
            useGlow = false
            glowIntensity = 0f
        }
        BlurEngineStyle.ACRYLIC_PRO -> {
            orbTopTint = lerp(blur.accentColor, Color.White, 0.20f)
                .copy(alpha = if (blur.isDark) 0.30f else 0.28f)
            orbMidTint = blur.accentColor.copy(alpha = if (blur.isDark) 0.24f else 0.22f)
            orbBottomTint = blur.accentColor.copy(alpha = if (blur.isDark) 0.16f else 0.14f)
            borderBrush = Brush.verticalGradient(
                colors = listOf(
                    Color.White.copy(alpha = if (blur.isDark) 0.36f else 0.58f),
                    blur.accentColor.copy(alpha = 0.28f)
                )
            )
            borderWidth = 1.dp
            useGlow = false
            glowIntensity = 0f
        }
        BlurEngineStyle.SOFT_GLASS -> {
            orbTopTint = Color.White.copy(alpha = if (blur.isDark) 0.16f else 0.32f)
            orbMidTint = blur.accentColor.copy(alpha = if (blur.isDark) 0.16f else 0.14f)
            orbBottomTint = blur.accentColor.copy(alpha = if (blur.isDark) 0.08f else 0.08f)
            borderBrush = Brush.verticalGradient(
                colors = listOf(
                    Color.White.copy(alpha = if (blur.isDark) 0.40f else 0.68f),
                    Color.White.copy(alpha = if (blur.isDark) 0.10f else 0.22f)
                )
            )
            borderWidth = 0.9.dp
            useGlow = false
            glowIntensity = 0f
        }
        BlurEngineStyle.OFF -> {
            val solidIndicator = blur.indicatorColor.copy(alpha = 0.92f)
            orbTopTint = solidIndicator
            orbMidTint = solidIndicator
            orbBottomTint = solidIndicator
            borderBrush = null
            borderWidth = 0.dp
            useGlow = false
            glowIntensity = 0f
        }
    }

    val effectiveContainerBg = blur.containerColor.compositeOver(surfaceBg)
    val effectiveOrbBg = orbMidTint.compositeOver(effectiveContainerBg)
    val activeContentColor = resolveWcagAccessibleContentColor(
        background = effectiveOrbBg,
        preferred = if (blur.blurStyle == BlurEngineStyle.OFF) {
            blur.activeContentColor
        } else if (blur.isDark) {
            Color.White
        } else {
            onSurface
        },
        secondaryFallback = blur.activeContentColor,
        minRatio = 4.5f
    )

    return NavIndicatorPalette(
        orbTopTint = orbTopTint,
        orbMidTint = orbMidTint,
        orbBottomTint = orbBottomTint,
        borderBrush = borderBrush,
        borderWidth = borderWidth,
        useGlow = useGlow,
        glowIntensity = glowIntensity,
        activeContentColor = activeContentColor
    )
}

@Composable
private fun NavOrbBackgroundBox(
    blur: GlassBlurStyle,
    palette: NavIndicatorPalette,
    isAuroraTheme: Boolean,
    shape: Shape,
    glowEnabled: Boolean,
    modifier: Modifier = Modifier
) {
    val isQuantumPrismTheme = LocalRawThemeStyle.current.isQuantumPrism
    Box(
        modifier = modifier
            .then(
                if (isAuroraTheme && glowEnabled) {
                    Modifier.auroraConicRim(
                        shape = shape,
                        variant = AuroraRimVariant.NAV_PILL,
                        strokeWidth = 1.5.dp,
                        glowEnabled = true
                    )
                } else if (palette.useGlow && glowEnabled && blur.isBlurActive) {
                    Modifier.glassGlow(
                        color = blur.accentColor,
                        enabled = true,
                        shape = shape,
                        intensity = palette.glowIntensity,
                        blurRadius = when {
                            isQuantumPrismTheme -> 8.dp
                            blur.blurStyle == BlurEngineStyle.LIQUID_GLASS -> 12.dp
                            else -> 7.dp
                        }
                    )
                } else {
                    Modifier
                }
            )
            .clip(shape)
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
                                colors = listOf(palette.orbTopTint, palette.orbMidTint, palette.orbBottomTint)
                            ),
                            shape = shape
                        )
                        .then(
                            if (palette.borderBrush != null && palette.borderWidth > 0.dp) {
                                Modifier.border(
                                    width = palette.borderWidth,
                                    brush = palette.borderBrush,
                                    shape = shape
                                )
                            } else {
                                Modifier
                            }
                        )
                }
            )
    )
}

/**
 * Style 2: Full-width Edge-to-Edge Dock attached cleanly to the bottom edge with a subtle
 * glowing hairline border, glowing top active bar indicator, and responsive scrolling.
 */
@Composable
internal fun GlassEdgeDockNavBar(
    items: List<GlassTabItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    blur: GlassBlurStyle,
    isDimmed: Boolean,
    modifier: Modifier = Modifier
) {
    if (items.isEmpty()) return
    val navConfig = LocalBottomNavConfig.current
    val effectivePriority = LocalEffectivePerformancePriority.current
    val isAuroraTheme = LocalRawThemeStyle.current.isAuroraBubble
    val isQuantumPrismTheme = LocalRawThemeStyle.current.isQuantumPrism
    val navHaptics = LocalNetGateHaptics.current
    val density = LocalDensity.current

    val hasSelection = selectedIndex in items.indices
    val clampedSelected = if (hasSelection) selectedIndex else 0
    val barHeight = navConfig.heightOption.heightDp.coerceAtLeast(50.dp)
    val iconSize = navConfig.iconScale.iconSize
    val fontSize = navConfig.iconScale.fontSize
    val visibleCount = navConfig.visibleCount.coerceIn(1, items.size)
    val needsScroll = items.size > visibleCount
    val scrollState = rememberScrollState()

    val canScrollBack by remember { derivedStateOf { scrollState.canScrollBackward } }
    val canScrollForward by remember { derivedStateOf { scrollState.canScrollForward } }

    val selectionReducedMotion = blur.isReducedMotion || !LocalAnimationPolicy.current.canAnimate
    val durationMillis = (220f * effectivePriority.motionDurationScale).roundToInt().coerceIn(180, 250)
    val offsetSpec = if (selectionReducedMotion) snap<Dp>() else tween<Dp>(durationMillis, easing = FastOutSlowInEasing)
    val alphaSpec = if (selectionReducedMotion) snap<Float>() else tween<Float>(durationMillis, easing = FastOutSlowInEasing)
    val colorSpec = if (selectionReducedMotion) snap<Color>() else tween<Color>(durationMillis, easing = FastOutSlowInEasing)
    val scrollSpec = MotionTokens.emphasisSpring<Float>(blur.themeStyle, effectivePriority, blur.isReducedMotion)

    val dockShape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 0.dp, bottomEnd = 0.dp)
    val palette = rememberNavIndicatorPalette(blur)
    val secondaryColor = MaterialTheme.colorScheme.secondary
    val tertiaryColor = MaterialTheme.colorScheme.tertiary

    GlassContainerSurface(
        blur = blur,
        shape = dockShape,
        isNavigationBar = true,
        modifier = modifier
            .fillMaxWidth()
            .testTag("floating_frosted_nav_bar")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .drawBehind {
                    drawRect(
                        brush = Brush.horizontalGradient(
                            colors = listOf(
                                Color.Transparent,
                                blur.accentColor.copy(alpha = 0.65f),
                                secondaryColor.copy(alpha = 0.55f),
                                tertiaryColor.copy(alpha = 0.45f),
                                Color.Transparent
                            )
                        ),
                        topLeft = Offset.Zero,
                        size = Size(size.width, 1.5.dp.toPx())
                    )
                }
                .navigationBarsPadding()
                .padding(horizontal = 6.dp, vertical = 6.dp)
        ) {
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val gap = 2.dp
                val edgePad = if (needsScroll) 6.dp else 2.dp
                val tabWidth = if (needsScroll) {
                    ((maxWidth - edgePad - gap * visibleCount) / (visibleCount + 0.4f)).coerceAtLeast(36.dp)
                } else {
                    ((maxWidth - edgePad * 2 - gap * (items.size - 1)) / items.size).coerceAtMost(84.dp)
                }
                val tabsTotalWidth = tabWidth * items.size + gap * (items.size - 1)
                val contentWidth = if (needsScroll) tabsTotalWidth + edgePad * 2 else maxWidth
                val startPad = if (needsScroll) edgePad else ((maxWidth - tabsTotalWidth) / 2).coerceAtLeast(0.dp)
                val targetIndicatorOffset = startPad + (tabWidth + gap) * clampedSelected

                val fadeStartAlpha = animateFloatAsState(
                    targetValue = if (needsScroll && canScrollBack) 1f else 0f,
                    animationSpec = if (blur.isReducedMotion) snap<Float>() else tween(180),
                    label = "edgeDockFadeStart"
                )
                val fadeEndAlpha = animateFloatAsState(
                    targetValue = if (needsScroll && canScrollForward) 1f else 0f,
                    animationSpec = if (blur.isReducedMotion) snap<Float>() else tween(180),
                    label = "edgeDockFadeEnd"
                )

                val indicatorOffset by animateDpAsState(targetIndicatorOffset, offsetSpec, label = "edgeDockOffset")
                val indicatorAlpha by animateFloatAsState(
                    targetValue = when {
                        !hasSelection -> 0f
                        isDimmed -> 0.28f
                        else -> 1f
                    },
                    animationSpec = alphaSpec,
                    label = "edgeDockAlpha"
                )

                LaunchedEffect(clampedSelected, hasSelection, needsScroll, contentWidth) {
                    if (hasSelection && needsScroll && scrollState.maxValue > 0) {
                        val targetPx = with(density) {
                            (edgePad + (tabWidth + gap) * clampedSelected - maxWidth / 2 + tabWidth / 2).toPx()
                        }
                        scrollState.animateScrollTo(
                            value = targetPx.toInt().coerceIn(0, scrollState.maxValue),
                            animationSpec = scrollSpec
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
                                if (fadeStartAlpha.value > 0.01f) {
                                    drawRect(
                                        brush = Brush.horizontalGradient(
                                            colors = listOf(Color.Black.copy(alpha = fadeStartAlpha.value), Color.Transparent),
                                            startX = 0f,
                                            endX = fadePx
                                        ),
                                        topLeft = Offset.Zero,
                                        size = Size(fadePx, size.height),
                                        blendMode = BlendMode.DstOut
                                    )
                                }
                                if (fadeEndAlpha.value > 0.01f) {
                                    drawRect(
                                        brush = Brush.horizontalGradient(
                                            colors = listOf(Color.Transparent, Color.Black.copy(alpha = fadeEndAlpha.value)),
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
                        val qpNavCyan = if (blur.isDark) QuantumPrismGlacialCyan else QuantumPrismLightCyan
                        val qpNavInactive = if (blur.isDark) {
                            QuantumPrismDarkInkSecondary.copy(alpha = 0.72f)
                        } else {
                            QuantumPrismLightInkSecondary.copy(alpha = 0.74f)
                        }
                        if (indicatorAlpha > 0.01f) {
                            if (isQuantumPrismTheme) {
                                val washWidth = (tabWidth - 4.dp).coerceAtLeast(40.dp)
                                Box(
                                    modifier = Modifier
                                        .offset(x = indicatorOffset + (tabWidth - washWidth) / 2f)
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
                                val pillShape = RoundedCornerShape(14.dp)
                                NavOrbBackgroundBox(
                                    blur = blur,
                                    palette = palette,
                                    isAuroraTheme = isAuroraTheme,
                                    shape = pillShape,
                                    glowEnabled = !isDimmed && hasSelection,
                                    modifier = Modifier
                                        .offset(x = indicatorOffset + 2.dp)
                                        .size(width = (tabWidth - 4.dp).coerceAtLeast(36.dp), height = barHeight)
                                        .align(Alignment.CenterStart)
                                        .graphicsLayer { alpha = indicatorAlpha }
                                )
                                val topBarWidth = (tabWidth * 0.44f).coerceIn(18.dp, 30.dp)
                                Box(
                                    modifier = Modifier
                                        .offset(x = indicatorOffset + (tabWidth - topBarWidth) / 2f)
                                        .align(Alignment.TopStart)
                                        .size(width = topBarWidth, height = 3.dp)
                                        .graphicsLayer { alpha = indicatorAlpha }
                                        .clip(CircleShape)
                                        .background(blur.accentColor)
                                )
                            }
                        }

                        val selectedSecondaryTint = twoToneNavSecondaryColor(
                            themeSecondary = secondaryColor,
                            onSurface = MaterialTheme.colorScheme.onSurface,
                            inactiveContentColor = blur.inactiveContentColor,
                            selected = true
                        )
                        val unselectedSecondaryTint = twoToneNavSecondaryColor(
                            themeSecondary = secondaryColor,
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
                                val contentTint by animateColorAsState(
                                    targetValue = when {
                                        isQuantumPrismTheme && isSelected -> qpNavCyan
                                        isQuantumPrismTheme -> qpNavInactive
                                        isSelected -> palette.activeContentColor
                                        else -> blur.inactiveContentColor
                                    },
                                    animationSpec = colorSpec,
                                    label = "edgeDockContentTint"
                                )
                                val iconPrimaryTint by animateColorAsState(
                                    targetValue = when {
                                        isQuantumPrismTheme && isSelected -> qpNavCyan
                                        isQuantumPrismTheme -> qpNavInactive
                                        isSelected -> blur.accentColor
                                        else -> blur.inactiveContentColor
                                    },
                                    animationSpec = colorSpec,
                                    label = "edgeDockIconTint"
                                )
                                val secondaryTint by animateColorAsState(
                                    targetValue = when {
                                        isQuantumPrismTheme && isSelected -> qpNavCyan.copy(alpha = 0.62f)
                                        isQuantumPrismTheme -> qpNavInactive.copy(alpha = 0.50f)
                                        isSelected -> selectedSecondaryTint
                                        else -> unselectedSecondaryTint
                                    },
                                    animationSpec = colorSpec,
                                    label = "edgeDockSecTint"
                                )
                                val iconScale by animateFloatAsState(
                                    targetValue = if (isSelected) 1.08f else 1f,
                                    animationSpec = alphaSpec,
                                    label = "edgeDockIconScale"
                                )
                                val iconVector = if (isSelected) item.activeIcon else (item.inactiveIcon ?: item.activeIcon)

                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center,
                                    modifier = Modifier
                                        .width(tabWidth)
                                        .minimumInteractiveComponentSize()
                                        .heightIn(min = barHeight)
                                        .clip(RoundedCornerShape(14.dp))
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
                                        .padding(horizontal = 3.dp, vertical = 4.dp)
                                        .then(if (item.testTag.isNotEmpty()) Modifier.testTag(item.testTag) else Modifier)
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
    }
}

/**
 * Style 3: Expanding Glow Pill. Inactive tabs appear as sleek icon-only targets while
 * only the active destination smoothly expands horizontally to reveal its glowing pill & label.
 */
@Composable
internal fun GlassExpandingGlowNavBar(
    items: List<GlassTabItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    blur: GlassBlurStyle,
    isDimmed: Boolean,
    showPageIndicatorDots: Boolean,
    modifier: Modifier = Modifier
) {
    if (items.isEmpty()) return
    val navConfig = LocalBottomNavConfig.current
    val effectivePriority = LocalEffectivePerformancePriority.current
    val isAuroraTheme = LocalRawThemeStyle.current.isAuroraBubble
    val navHaptics = LocalNetGateHaptics.current

    val hasSelection = selectedIndex in items.indices
    val clampedSelected = if (hasSelection) selectedIndex else 0
    val barHeight = navConfig.heightOption.heightDp.coerceAtLeast(48.dp)
    val maxContainerWidth = navConfig.widthOption.maxDp
    val iconSize = navConfig.iconScale.iconSize
    val palette = rememberNavIndicatorPalette(blur)
    val scrollState = rememberScrollState()

    val selectionReducedMotion = blur.isReducedMotion || !LocalAnimationPolicy.current.canAnimate
    val durationMillis = (220f * effectivePriority.motionDurationScale).roundToInt().coerceIn(180, 250)
    val colorSpec = if (selectionReducedMotion) snap<Color>() else tween<Color>(durationMillis, easing = FastOutSlowInEasing)
    val floatSpec = if (selectionReducedMotion) snap<Float>() else tween<Float>(durationMillis, easing = FastOutSlowInEasing)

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

    Column(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 14.dp)
            .padding(top = 6.dp, bottom = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        GlassContainerSurface(
            blur = blur,
            shape = CircleShape,
            isNavigationBar = true,
            modifier = Modifier
                .widthIn(max = maxContainerWidth)
                .testTag("floating_frosted_nav_bar")
        ) {
            Row(
                modifier = Modifier
                    .horizontalScroll(scrollState)
                    .padding(horizontal = 6.dp, vertical = 5.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                items.forEachIndexed { index, item ->
                    val isSelected = !isDimmed && hasSelection && index == clampedSelected
                    val contentTint by animateColorAsState(
                        targetValue = if (isSelected) palette.activeContentColor else blur.inactiveContentColor,
                        animationSpec = colorSpec,
                        label = "expandGlowTint"
                    )
                    val iconPrimaryTint by animateColorAsState(
                        targetValue = if (isSelected) blur.accentColor else blur.inactiveContentColor,
                        animationSpec = colorSpec,
                        label = "expandGlowIconTint"
                    )
                    val secondaryTint by animateColorAsState(
                        targetValue = if (isSelected) selectedSecondaryTint else unselectedSecondaryTint,
                        animationSpec = colorSpec,
                        label = "expandGlowSecTint"
                    )
                    val iconScale by animateFloatAsState(
                        targetValue = if (isSelected) 1.06f else 1f,
                        animationSpec = floatSpec,
                        label = "expandGlowScale"
                    )
                    val iconVector = if (isSelected) item.activeIcon else (item.inactiveIcon ?: item.activeIcon)

                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .heightIn(min = barHeight)
                            .then(
                                if (selectionReducedMotion) Modifier
                                else Modifier.animateContentSize(
                                    animationSpec = tween(durationMillis = durationMillis, easing = FastOutSlowInEasing)
                                )
                            )
                            .clip(CircleShape)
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
                            .then(if (item.testTag.isNotEmpty()) Modifier.testTag(item.testTag) else Modifier)
                    ) {
                        if (isSelected) {
                            NavOrbBackgroundBox(
                                blur = blur,
                                palette = palette,
                                isAuroraTheme = isAuroraTheme,
                                shape = CircleShape,
                                glowEnabled = !isDimmed && hasSelection,
                                modifier = Modifier.matchParentSize()
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier.padding(
                                horizontal = if (isSelected) 14.dp else 11.dp,
                                vertical = 6.dp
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
                            }
                            AnimatedVisibility(
                                visible = isSelected,
                                enter = if (selectionReducedMotion) {
                                    androidx.compose.animation.EnterTransition.None
                                } else {
                                    expandHorizontally(
                                        animationSpec = tween(durationMillis, easing = FastOutSlowInEasing)
                                    ) + fadeIn(tween(durationMillis))
                                },
                                exit = if (selectionReducedMotion) {
                                    androidx.compose.animation.ExitTransition.None
                                } else {
                                    shrinkHorizontally(
                                        animationSpec = tween(durationMillis, easing = FastOutSlowInEasing)
                                    ) + fadeOut(tween((durationMillis * 0.7f).toInt()))
                                }
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = item.label,
                                        color = contentTint,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.widthIn(max = 120.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (showPageIndicatorDots && items.size > 1) {
            Spacer(modifier = Modifier.height(5.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.testTag("glass_pill_page_dots")
            ) {
                items.indices.forEach { index ->
                    val isCurrent = !isDimmed && hasSelection && index == clampedSelected
                    val dotWidth by animateDpAsState(
                        targetValue = if (isCurrent) 14.dp else 4.dp,
                        animationSpec = if (selectionReducedMotion) snap() else tween(durationMillis),
                        label = "expandGlowDot_$index"
                    )
                    Box(
                        modifier = Modifier
                            .height(4.dp)
                            .width(dotWidth)
                            .clip(CircleShape)
                            .background(
                                if (isCurrent) blur.accentColor.copy(alpha = 0.90f)
                                else blur.inactiveContentColor.copy(alpha = 0.34f)
                            )
                    )
                }
            }
        }
    }
}

/**
 * Style 4: Split Action Bar. Left frosted glass pill holds primary destinations with smooth sliding
 * orb & horizontal scrolling; right detached circular glowing orb triggers quick VPN switching.
 */
@Composable
internal fun GlassSplitActionNavBar(
    items: List<GlassTabItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    blur: GlassBlurStyle,
    isDimmed: Boolean,
    showPageIndicatorDots: Boolean,
    modifier: Modifier = Modifier
) {
    if (items.isEmpty()) return
    val vpnIndex = items.indexOfFirst { it.auroraTabId == BottomNavTabId.VPN }
    val splitOrbIndex = when {
        items.size <= 1 -> -1
        vpnIndex >= 0 -> vpnIndex
        else -> items.lastIndex
    }
    if (splitOrbIndex < 0) {
        GlassFloatingPillNavBar(
            items = items,
            selectedIndex = selectedIndex,
            onSelect = onSelect,
            blur = blur,
            isDimmed = isDimmed,
            showPageIndicatorDots = showPageIndicatorDots,
            modifier = modifier
        )
        return
    }

    val splitOrbItem = items[splitOrbIndex]
    val pillIndices = items.indices.filter { it != splitOrbIndex }
    val pillItems = pillIndices.map { items[it] }
    val pillSelectedIndex = pillIndices.indexOf(selectedIndex)
    val isSplitOrbSelected = !isDimmed && selectedIndex == splitOrbIndex

    val navConfig = LocalBottomNavConfig.current
    val effectivePriority = LocalEffectivePerformancePriority.current
    val isAuroraTheme = LocalRawThemeStyle.current.isAuroraBubble
    val navHaptics = LocalNetGateHaptics.current
    val barHeight = navConfig.heightOption.heightDp.coerceAtLeast(48.dp)
    val maxContainerWidth = navConfig.widthOption.maxDp
    val palette = rememberNavIndicatorPalette(blur)

    val selectionReducedMotion = blur.isReducedMotion || !LocalAnimationPolicy.current.canAnimate
    val durationMillis = (220f * effectivePriority.motionDurationScale).roundToInt().coerceIn(180, 250)
    val colorSpec = if (selectionReducedMotion) snap<Color>() else tween<Color>(durationMillis, easing = FastOutSlowInEasing)
    val floatSpec = if (selectionReducedMotion) snap<Float>() else tween<Float>(durationMillis, easing = FastOutSlowInEasing)

    val orbDiameter = (barHeight + 8.dp).coerceAtLeast(56.dp)
    val orbAccent = lerp(blur.accentColor, AuroraTealAccent, 0.35f)
    val orbPrimaryTint by animateColorAsState(
        targetValue = if (isSplitOrbSelected) blur.accentColor else orbAccent,
        animationSpec = colorSpec,
        label = "splitOrbIconTint"
    )
    val orbSecondaryTint = twoToneNavSecondaryColor(
        themeSecondary = MaterialTheme.colorScheme.secondary,
        onSurface = MaterialTheme.colorScheme.onSurface,
        inactiveContentColor = blur.inactiveContentColor,
        selected = isSplitOrbSelected
    )
    val orbScale by animateFloatAsState(
        targetValue = if (isSplitOrbSelected) 1.12f else 1f,
        animationSpec = floatSpec,
        label = "splitOrbScale"
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 14.dp)
            .padding(top = 6.dp, bottom = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier.widthIn(max = maxContainerWidth).fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(modifier = Modifier.weight(1f)) {
                GlassFloatingPillNavBar(
                    items = pillItems,
                    selectedIndex = pillSelectedIndex,
                    onSelect = { idx ->
                        val originalIndex = pillIndices.getOrNull(idx)
                        if (originalIndex != null) onSelect(originalIndex)
                    },
                    blur = blur,
                    isDimmed = isDimmed,
                    showPageIndicatorDots = false,
                    includeOuterPadding = false,
                    effectiveVisibleCountOverride = (navConfig.visibleCount - 1).coerceAtLeast(1)
                )
            }

            // Detached Quick-Action VPN / Primary Orb
            val isQuantumPrismSplit = LocalRawThemeStyle.current.isQuantumPrism
            val splitPriority = LocalEffectivePerformancePriority.current
            GlassContainerSurface(
                blur = blur,
                shape = CircleShape,
                isNavigationBar = true,
                modifier = Modifier
                    .size(orbDiameter)
                    .then(
                        if (isAuroraTheme && !isDimmed) {
                            Modifier.auroraConicRim(
                                shape = CircleShape,
                                variant = AuroraRimVariant.NAV_PILL,
                                strokeWidth = if (isSplitOrbSelected) 1.8.dp else 1.2.dp,
                                glowEnabled = isSplitOrbSelected
                            )
                        } else if (!isDimmed && isSplitOrbSelected && blur.isBlurActive &&
                            (!isQuantumPrismSplit ||
                                (splitPriority != VisualPerformancePriority.BATTERY_EFFICIENCY && !blur.isReducedMotion))
                        ) {
                            Modifier.glassGlow(
                                color = blur.accentColor,
                                enabled = true,
                                shape = CircleShape,
                                intensity = if (isQuantumPrismSplit) {
                                    if (blur.isDark) 0.45f else 0.26f
                                } else {
                                    0.85f
                                },
                                blurRadius = if (isQuantumPrismSplit) 8.dp else 12.dp
                            )
                        } else {
                            Modifier
                        }
                    )
                    .testTag("split_action_orb_container")
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxSize()
                        .minimumInteractiveComponentSize()
                        .clip(CircleShape)
                        .semantics {
                            selected = isSplitOrbSelected
                            contentDescription = splitOrbItem.contentDescription
                        }
                        .clickable(
                            enabled = splitOrbItem.enabled,
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            role = Role.Tab,
                            onClick = {
                                navHaptics.perform(NetGateHapticCue.NAV_TAB)
                                splitOrbItem.onClick?.invoke()
                                onSelect(splitOrbIndex)
                            }
                        )
                        .then(
                            if (splitOrbItem.testTag.isNotEmpty()) Modifier.testTag(splitOrbItem.testTag)
                            else Modifier
                        )
                ) {
                    if (isSplitOrbSelected) {
                        NavOrbBackgroundBox(
                            blur = blur,
                            palette = palette,
                            isAuroraTheme = isAuroraTheme,
                            shape = CircleShape,
                            glowEnabled = !isDimmed,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(4.dp)
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(4.dp)
                                .clip(CircleShape)
                                .background(orbAccent.copy(alpha = if (blur.isDark) 0.14f else 0.12f))
                                .border(
                                    width = 1.dp,
                                    color = orbAccent.copy(alpha = 0.35f),
                                    shape = CircleShape
                                )
                        )
                    }

                    val orbIcon = if (isSplitOrbSelected) {
                        splitOrbItem.activeIcon
                    } else {
                        splitOrbItem.inactiveIcon ?: splitOrbItem.activeIcon
                    }
                    if (orbIcon != null) {
                        IconsaxTwoToneIcon(
                            imageVector = orbIcon,
                            contentDescription = splitOrbItem.contentDescription,
                            primaryColor = orbPrimaryTint,
                            secondaryColor = orbSecondaryTint,
                            iconSize = (navConfig.iconScale.iconSize + 2.dp),
                            modifier = Modifier.graphicsLayer {
                                scaleX = orbScale
                                scaleY = orbScale
                            }
                        )
                    }
                }
            }
        }

        val effectiveVisible = (navConfig.visibleCount - 1).coerceIn(1, pillItems.size.coerceAtLeast(1))
        val dotCount = ceil(pillItems.size / effectiveVisible.toFloat()).toInt().coerceAtLeast(1)
        if (showPageIndicatorDots && dotCount > 1) {
            Spacer(modifier = Modifier.height(5.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.testTag("glass_pill_page_dots")
            ) {
                repeat(dotCount) { index ->
                    val isCurrent = if (isSplitOrbSelected) {
                        false
                    } else if (pillSelectedIndex >= 0) {
                        (pillSelectedIndex / effectiveVisible) == index
                    } else {
                        index == 0
                    }
                    val dotWidth by animateDpAsState(
                        targetValue = if (isCurrent) 14.dp else 4.dp,
                        animationSpec = if (selectionReducedMotion) snap() else tween(durationMillis),
                        label = "splitPageDot_$index"
                    )
                    Box(
                        modifier = Modifier
                            .height(4.dp)
                            .width(dotWidth)
                            .clip(CircleShape)
                            .background(
                                if (isCurrent) blur.accentColor.copy(alpha = 0.90f)
                                else blur.inactiveContentColor.copy(alpha = 0.34f)
                            )
                    )
                }
            }
        }
    }
}

/**
 * Style 5: Portrait & Tablet Floating Vertical Glass Rail.
 * Can dock on either the Left or Right side, toggle label visibility, and collapse into a sleek
 * edge pill handle while keeping all touch targets >= 48dp and preserving destination testTags.
 */
@Composable
fun FloatingVerticalGlassRail(
    items: List<GlassTabItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    railSide: VerticalRailSide,
    showLabels: Boolean,
    collapsed: Boolean,
    onToggleCollapse: () -> Unit,
    isDimmed: Boolean = false,
    isAutoHideMode: Boolean = false,
    autoHideVisible: Boolean = true,
    onRevealAutoHide: () -> Unit = {},
    onHideAutoHide: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    if (items.isEmpty()) return
    val navConfig = LocalBottomNavConfig.current
    val blur = useBlurStyle(
        accentColor = items.getOrNull(selectedIndex)?.accentColor ?: MaterialTheme.colorScheme.primary,
        useOverlayLiquid = true,
        styleOverride = navConfig.blurStyleOverride
    )
    val effectivePriority = LocalEffectivePerformancePriority.current
    val isAuroraTheme = LocalRawThemeStyle.current.isAuroraBubble
    val navHaptics = LocalNetGateHaptics.current

    val hasSelection = selectedIndex in items.indices
    val clampedSelected = if (hasSelection) selectedIndex else 0
    val palette = rememberNavIndicatorPalette(blur)
    val selectionReducedMotion = blur.isReducedMotion || !LocalAnimationPolicy.current.canAnimate
    val durationMillis = (220f * effectivePriority.motionDurationScale).roundToInt().coerceIn(180, 250)
    val colorSpec = if (selectionReducedMotion) snap<Color>() else tween<Color>(durationMillis, easing = FastOutSlowInEasing)
    val floatSpec = if (selectionReducedMotion) snap<Float>() else tween<Float>(durationMillis, easing = FastOutSlowInEasing)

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

    val effectiveCollapsed = !isAutoHideMode && collapsed
    val targetRailWidth = when {
        effectiveCollapsed -> 48.dp
        showLabels -> 68.dp
        else -> 56.dp
    }
    val railWidth by animateDpAsState(
        targetValue = targetRailWidth,
        animationSpec = if (selectionReducedMotion) snap() else spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "verticalRailWidth"
    )

    val railCardContent: @Composable () -> Unit = {
        if (effectiveCollapsed) {
            val activeItem = items.getOrNull(clampedSelected)
            val expandRotation = if (railSide == VerticalRailSide.LEFT) 0f else 180f
            GlassContainerSurface(
                blur = blur,
                shape = CircleShape,
                isNavigationBar = true,
                modifier = Modifier
                    .width(railWidth)
                    .testTag("floating_vertical_nav_rail_collapsed")
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.padding(vertical = 8.dp)
                ) {
                    val activeIcon = activeItem?.activeIcon
                    if (activeIcon != null) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(blur.accentColor.copy(alpha = 0.16f))
                                .border(
                                    width = 1.dp,
                                    color = blur.accentColor.copy(alpha = 0.35f),
                                    shape = CircleShape
                                )
                        ) {
                            IconsaxTwoToneIcon(
                                imageVector = activeIcon,
                                contentDescription = activeItem.contentDescription,
                                primaryColor = blur.accentColor,
                                secondaryColor = selectedSecondaryTint,
                                iconSize = 18.dp
                            )
                        }
                    }
                    IconButton(
                        onClick = {
                            navHaptics.perform(NetGateHapticCue.NAV_TAB)
                            onToggleCollapse()
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("vertical_rail_expand_button")
                    ) {
                        IconsaxTwoToneIcon(
                            imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_arrow_right),
                            contentDescription = "Expand navigation rail",
                            primaryColor = blur.activeContentColor,
                            secondaryColor = blur.accentColor.copy(alpha = 0.65f),
                            iconSize = 18.dp,
                            modifier = Modifier.graphicsLayer { rotationZ = expandRotation }
                        )
                    }
                }
            }
        } else {
            val scrollState = rememberScrollState()
            val collapseRotation = if (railSide == VerticalRailSide.LEFT) 180f else 0f
            var swipeAccumulated by remember { mutableFloatStateOf(0f) }
            GlassContainerSurface(
                blur = blur,
                shape = RoundedCornerShape(28.dp),
                isNavigationBar = true,
                modifier = Modifier
                    .width(railWidth)
                    .then(
                        if (isAutoHideMode) {
                            Modifier.pointerInput(railSide) {
                                detectHorizontalDragGestures(
                                    onDragStart = { swipeAccumulated = 0f },
                                    onDragEnd = { swipeAccumulated = 0f },
                                    onDragCancel = { swipeAccumulated = 0f },
                                    onHorizontalDrag = { _, dragAmount ->
                                        swipeAccumulated += dragAmount
                                        val dismissed = (railSide == VerticalRailSide.LEFT && swipeAccumulated < -28f) ||
                                            (railSide == VerticalRailSide.RIGHT && swipeAccumulated > 28f)
                                        if (dismissed) {
                                            swipeAccumulated = 0f
                                            onHideAutoHide()
                                        }
                                    }
                                )
                            }
                        } else {
                            Modifier
                        }
                    )
                    .testTag("floating_vertical_nav_rail")
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp)
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .verticalScroll(scrollState)
                    ) {
                        items.forEachIndexed { index, item ->
                            val isSelected = !isDimmed && hasSelection && index == clampedSelected
                            val contentTint by animateColorAsState(
                                targetValue = if (isSelected) palette.activeContentColor else blur.inactiveContentColor,
                                animationSpec = colorSpec,
                                label = "verticalRailContentTint"
                            )
                            val iconPrimaryTint by animateColorAsState(
                                targetValue = if (isSelected) blur.accentColor else blur.inactiveContentColor,
                                animationSpec = colorSpec,
                                label = "verticalRailIconTint"
                            )
                            val secondaryTint by animateColorAsState(
                                targetValue = if (isSelected) selectedSecondaryTint else unselectedSecondaryTint,
                                animationSpec = colorSpec,
                                label = "verticalRailSecTint"
                            )
                            val iconScale by animateFloatAsState(
                                targetValue = if (isSelected) 1.08f else 1f,
                                animationSpec = floatSpec,
                                label = "verticalRailIconScale"
                            )
                            val iconVector = if (isSelected) item.activeIcon else (item.inactiveIcon ?: item.activeIcon)
                            val itemShape = RoundedCornerShape(18.dp)

                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .heightIn(min = if (showLabels) 52.dp else 48.dp)
                                    .clip(itemShape)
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
                                    .then(if (item.testTag.isNotEmpty()) Modifier.testTag(item.testTag) else Modifier)
                            ) {
                                if (isSelected) {
                                    NavOrbBackgroundBox(
                                        blur = blur,
                                        palette = palette,
                                        isAuroraTheme = isAuroraTheme,
                                        shape = itemShape,
                                        glowEnabled = !isDimmed && hasSelection,
                                        modifier = Modifier.matchParentSize()
                                    )
                                }
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center,
                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 5.dp)
                                ) {
                                    if (iconVector != null) {
                                        IconsaxTwoToneIcon(
                                            imageVector = iconVector,
                                            contentDescription = item.contentDescription,
                                            primaryColor = iconPrimaryTint,
                                            secondaryColor = secondaryTint,
                                            iconSize = navConfig.iconScale.iconSize,
                                            modifier = Modifier.graphicsLayer {
                                                scaleX = iconScale
                                                scaleY = iconScale
                                            }
                                        )
                                    }
                                    if (showLabels) {
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = item.label,
                                            color = contentTint,
                                            fontSize = 8.5.sp,
                                            lineHeight = 10.sp,
                                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                            textAlign = TextAlign.Center,
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .width(24.dp)
                            .height(1.dp)
                            .background(blur.inactiveContentColor.copy(alpha = 0.24f))
                    )

                    IconButton(
                        onClick = {
                            navHaptics.perform(NetGateHapticCue.NAV_TAB)
                            if (isAutoHideMode) onHideAutoHide() else onToggleCollapse()
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("vertical_rail_collapse_button")
                    ) {
                        IconsaxTwoToneIcon(
                            imageVector = ImageVector.vectorResource(id = IconsaxR.drawable.twotone_arrow_right),
                            contentDescription = if (isAutoHideMode) "Hide navigation rail" else "Collapse navigation rail",
                            primaryColor = blur.inactiveContentColor,
                            secondaryColor = blur.accentColor.copy(alpha = 0.55f),
                            iconSize = 18.dp,
                            modifier = Modifier.graphicsLayer { rotationZ = collapseRotation }
                        )
                    }
                }
            }
        }
    }

    val containerAlignment = if (railSide == VerticalRailSide.LEFT) {
        Alignment.CenterStart
    } else {
        Alignment.CenterEnd
    }

    if (isAutoHideMode) {
        Box(
            contentAlignment = containerAlignment,
            modifier = modifier
                .fillMaxHeight()
                .navigationBarsPadding()
                .padding(top = 8.dp, bottom = 12.dp)
        ) {
            AnimatedVisibility(
                visible = !autoHideVisible && !isDimmed,
                enter = if (selectionReducedMotion) {
                    androidx.compose.animation.EnterTransition.None
                } else {
                    fadeIn(tween(durationMillis = 180, easing = FastOutSlowInEasing))
                },
                exit = if (selectionReducedMotion) {
                    androidx.compose.animation.ExitTransition.None
                } else {
                    fadeOut(tween(durationMillis = 140, easing = FastOutSlowInEasing))
                }
            ) {
                GlowingVerticalEdgeHandle(
                    blur = blur,
                    isAuroraTheme = isAuroraTheme,
                    railSide = railSide,
                    onReveal = {
                        navHaptics.perform(NetGateHapticCue.NAV_TAB)
                        onRevealAutoHide()
                    }
                )
            }

            AnimatedVisibility(
                visible = autoHideVisible,
                enter = if (selectionReducedMotion) {
                    androidx.compose.animation.EnterTransition.None
                } else {
                    slideInHorizontally(
                        animationSpec = tween(durationMillis = durationMillis, easing = FastOutSlowInEasing),
                        initialOffsetX = { fullWidth -> if (railSide == VerticalRailSide.LEFT) -fullWidth else fullWidth }
                    ) + fadeIn(tween(durationMillis))
                },
                exit = if (selectionReducedMotion) {
                    androidx.compose.animation.ExitTransition.None
                } else {
                    slideOutHorizontally(
                        animationSpec = tween(durationMillis = durationMillis, easing = FastOutSlowInEasing),
                        targetOffsetX = { fullWidth -> if (railSide == VerticalRailSide.LEFT) -fullWidth else fullWidth }
                    ) + fadeOut(tween((durationMillis * 0.75f).toInt()))
                }
            ) {
                Box(
                    modifier = Modifier.padding(
                        start = if (railSide == VerticalRailSide.LEFT) 8.dp else 4.dp,
                        end = if (railSide == VerticalRailSide.RIGHT) 8.dp else 4.dp
                    )
                ) {
                    railCardContent()
                }
            }
        }
    } else {
        Box(
            contentAlignment = Alignment.Center,
            modifier = modifier
                .fillMaxHeight()
                .navigationBarsPadding()
                .padding(
                    start = if (railSide == VerticalRailSide.LEFT) 8.dp else 4.dp,
                    end = if (railSide == VerticalRailSide.RIGHT) 8.dp else 4.dp,
                    top = 8.dp,
                    bottom = 12.dp
                )
        ) {
            railCardContent()
        }
    }
}

@Composable
private fun GlowingVerticalEdgeHandle(
    blur: GlassBlurStyle,
    isAuroraTheme: Boolean,
    railSide: VerticalRailSide,
    onReveal: () -> Unit,
    modifier: Modifier = Modifier
) {
    val handleAlignment = if (railSide == VerticalRailSide.LEFT) {
        Alignment.CenterStart
    } else {
        Alignment.CenterEnd
    }
    var dragAccumulated by remember { mutableFloatStateOf(0f) }
    val secondaryColor = MaterialTheme.colorScheme.secondary
    val pillBrush = Brush.verticalGradient(
        colors = listOf(
            Color.White.copy(alpha = if (blur.isDark) 0.72f else 0.90f),
            blur.accentColor.copy(alpha = 0.92f),
            secondaryColor.copy(alpha = 0.88f)
        )
    )

    val isQuantumPrismHandle = LocalRawThemeStyle.current.isQuantumPrism
    val handlePriority = LocalEffectivePerformancePriority.current
    Box(
        contentAlignment = handleAlignment,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .size(width = 48.dp, height = 88.dp)
            .semantics { contentDescription = "Show navigation rail" }
            .pointerInput(railSide) {
                detectHorizontalDragGestures(
                    onDragStart = { dragAccumulated = 0f },
                    onDragEnd = { dragAccumulated = 0f },
                    onDragCancel = { dragAccumulated = 0f },
                    onHorizontalDrag = { _, dragAmount ->
                        dragAccumulated += dragAmount
                        val revealed = (railSide == VerticalRailSide.LEFT && dragAccumulated > 14f) ||
                            (railSide == VerticalRailSide.RIGHT && dragAccumulated < -14f)
                        if (revealed) {
                            dragAccumulated = 0f
                            onReveal()
                        }
                    }
                )
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Button,
                onClick = onReveal
            )
            .testTag("vertical_rail_glow_handle")
    ) {
        Box(
            modifier = Modifier
                .padding(
                    start = if (railSide == VerticalRailSide.LEFT) 4.dp else 0.dp,
                    end = if (railSide == VerticalRailSide.RIGHT) 4.dp else 0.dp
                )
                .size(width = 8.dp, height = 58.dp)
                .then(
                    if (isAuroraTheme) {
                        Modifier.auroraConicRim(
                            shape = CircleShape,
                            variant = AuroraRimVariant.NAV_PILL,
                            strokeWidth = 1.5.dp,
                            glowEnabled = true
                        )
                    } else if (isQuantumPrismHandle) {
                        Modifier.glassGlow(
                            color = blur.accentColor,
                            enabled = !blur.isReducedMotion &&
                                handlePriority != VisualPerformancePriority.BATTERY_EFFICIENCY,
                            shape = CircleShape,
                            intensity = if (blur.isDark) 0.48f else 0.28f,
                            blurRadius = 8.dp
                        )
                    } else {
                        Modifier.glassGlow(
                            color = blur.accentColor,
                            enabled = !blur.isReducedMotion,
                            shape = CircleShape,
                            intensity = 0.95f,
                            blurRadius = 11.dp
                        )
                    }
                )
                .clip(CircleShape)
                .background(brush = pillBrush, shape = CircleShape)
                .border(
                    width = 0.9.dp,
                    color = if (isQuantumPrismHandle) {
                        (if (blur.isDark) QuantumPrismGlacialCyan else QuantumPrismLightCyan)
                            .copy(alpha = if (blur.isDark) 0.55f else 0.45f)
                    } else {
                        Color.White.copy(alpha = if (blur.isDark) 0.55f else 0.85f)
                    },
                    shape = CircleShape
                )
        )
    }
}
