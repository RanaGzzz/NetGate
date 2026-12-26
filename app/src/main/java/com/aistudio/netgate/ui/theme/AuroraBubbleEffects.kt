package com.aistudio.netgate.ui.theme

import android.graphics.BlurMaskFilter
import android.graphics.Paint as AndroidPaint
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchColors
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.aistudio.netgate.data.model.NetGateThemeStyle
import com.aistudio.netgate.data.model.VisualPerformancePriority
import com.aistudio.netgate.data.model.isAuroraBubble
import com.aistudio.netgate.data.model.isQuantumPrism
import com.aistudio.netgate.ui.components.QuantumPrismSwitch
import kotlin.math.PI
import kotlin.math.sin

enum class AuroraRimVariant {
    HERO,
    ACTIVE_PILL,
    FEATURED_CARD,
    NAV_PILL
}

@Composable
fun rememberAuroraMotionActive(): Boolean {
    val blurConfig = LocalBlurEngineConfig.current
    val reducedMotion = LocalReducedMotion.current
    val effectivePriority = LocalEffectivePerformancePriority.current
    val motionState by rememberMotionActive(
        animateMotion = blurConfig.animateMotion &&
            !reducedMotion &&
            effectivePriority != VisualPerformancePriority.BATTERY_EFFICIENCY
    )
    return motionState
}

@Composable
fun rememberAuroraMotionPhase(
    durationMillis: Int = 5200,
    initialPhase: Float = 0f,
    label: String = "auroraBubbleMotion"
): State<Float> {
    val active = rememberAuroraMotionActive()
    return if (active) {
        rememberLifecycleMotionProgress(
            active = true,
            durationMillis = durationMillis,
            initialPhase = initialPhase,
            label = label
        )
    } else {
        remember(initialPhase) { mutableFloatStateOf(initialPhase) }
    }
}

/**
 * Draws the Aurora Bubble + Liquid Glass v2 diagonal sheen, crisp top white specular highlight,
 * and cyan/pink edge dispersion inside a glass card without touching or blurring text content.
 */
fun Modifier.auroraGlassDispersion(
    shape: Shape = RoundedCornerShape(22.dp),
    topSpecularAlpha: Float = 0.50f,
    cyanEdgeAlpha: Float = 0.40f,
    pinkEdgeAlpha: Float = 0.40f,
    includeDiagonalSheen: Boolean = true
): Modifier = composed {
    val isDark = LocalIsDarkTheme.current
    val reduceTransparency by rememberReduceTransparencyState()
    if (reduceTransparency) return@composed this

    val specScale = if (isDark) 1f else 0.72f
    this
        .clip(shape)
        .drawWithContent {
            drawContent()
            // Subtle 145deg Liquid Glass sheen (.lg): rgba(255,255,255,.15) -> rgba(255,255,255,.04)
            if (includeDiagonalSheen) {
                drawRect(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.14f * specScale),
                            Color.White.copy(alpha = 0.03f * specScale)
                        ),
                        start = Offset.Zero,
                        end = Offset(size.width * 0.85f, size.height)
                    )
                )
            }
            // Crisp inset top 1dp specular hairline + soft upper gloss band
            val hairlinePx = 1.dp.toPx()
            drawLine(
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = (topSpecularAlpha * 0.45f * specScale).coerceIn(0f, 0.50f)),
                        Color.White.copy(alpha = (topSpecularAlpha * specScale).coerceIn(0f, 0.58f)),
                        Color.White.copy(alpha = (topSpecularAlpha * 0.45f * specScale).coerceIn(0f, 0.50f))
                    )
                ),
                start = Offset(0f, hairlinePx * 0.5f),
                end = Offset(size.width, hairlinePx * 0.5f),
                strokeWidth = hairlinePx
            )
            val bandH = (size.height * 0.12f).coerceIn(4.dp.toPx(), 12.dp.toPx())
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = (topSpecularAlpha * 0.24f * specScale).coerceIn(0f, 0.16f)),
                        Color.Transparent
                    ),
                    startY = 0f,
                    endY = bandH
                )
            )
            // Left ice-cyan & right pink chromatic dispersion edge shadows
            val sideSpan = (size.width * 0.12f).coerceIn(8.dp.toPx(), 18.dp.toPx())
            drawRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        AuroraIceCyan.copy(alpha = (cyanEdgeAlpha * 0.68f * specScale).coerceIn(0f, 0.34f)),
                        Color.Transparent
                    ),
                    startX = 0f,
                    endX = sideSpan
                )
            )
            drawRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        Color.Transparent,
                        AuroraPinkDispersion.copy(alpha = (pinkEdgeAlpha * 0.68f * specScale).coerceIn(0f, 0.34f))
                    ),
                    startX = (size.width - sideSpan).coerceAtLeast(0f),
                    endX = size.width
                )
            )
        }
}

/**
 * Rotating conic light rim (`.rim` + `.rim::before` blurred outer halo) matching the HTML mockup's
 * hero card, active segmented pill, featured card, and floating bottom nav capsule.
 */
fun Modifier.auroraConicRim(
    shape: Shape,
    variant: AuroraRimVariant = AuroraRimVariant.HERO,
    strokeWidth: Dp = 1.6.dp,
    primaryOverride: Color? = null,
    glowEnabled: Boolean = true
): Modifier = composed {
    val isDark = LocalIsDarkTheme.current
    val effectivePriority = LocalEffectivePerformancePriority.current
    val reduceTransparency by rememberReduceTransparencyState()
    if (reduceTransparency) return@composed this

    val durationMs = when (variant) {
        AuroraRimVariant.HERO -> 5000
        AuroraRimVariant.ACTIVE_PILL -> 6000
        AuroraRimVariant.FEATURED_CARD -> 4500
        AuroraRimVariant.NAV_PILL -> 4000
    }
    val phaseState = rememberAuroraMotionPhase(
        durationMillis = durationMs,
        label = "auroraConicRim_${variant.name}"
    )

    val colors = remember(variant, primaryOverride, isDark) {
        val alphaBoost = if (isDark) 1f else 0.85f
        when (variant) {
            AuroraRimVariant.HERO -> {
                val p1 = primaryOverride ?: AuroraVioletGlow
                val p2 = primaryOverride?.let { AuroraAmberGlow } ?: AuroraMagentaGlow
                listOf(
                    Color.Transparent,
                    Color.Transparent,
                    p1.copy(alpha = 0.92f * alphaBoost),
                    p2.copy(alpha = 0.95f * alphaBoost),
                    AuroraAmberGlow.copy(alpha = 0.94f * alphaBoost),
                    Color.White.copy(alpha = 0.98f * alphaBoost),
                    Color.Transparent
                )
            }
            AuroraRimVariant.ACTIVE_PILL -> listOf(
                Color.White.copy(alpha = 0.10f),
                Color.White.copy(alpha = 0.10f),
                Color(0xFF9FB4FF).copy(alpha = 0.92f * alphaBoost),
                Color.White.copy(alpha = 0.98f * alphaBoost),
                Color.White.copy(alpha = 0.10f)
            )
            AuroraRimVariant.FEATURED_CARD -> {
                val p1 = primaryOverride ?: AuroraIceCyan
                listOf(
                    Color.White.copy(alpha = 0.08f),
                    Color.White.copy(alpha = 0.08f),
                    p1.copy(alpha = 0.92f * alphaBoost),
                    Color.White.copy(alpha = 0.98f * alphaBoost),
                    Color.White.copy(alpha = 0.08f)
                )
            }
            AuroraRimVariant.NAV_PILL -> listOf(
                Color.White.copy(alpha = 0.12f),
                Color.White.copy(alpha = 0.12f),
                AuroraIceCyan.copy(alpha = 0.92f * alphaBoost),
                AuroraPinkDispersion.copy(alpha = 0.90f * alphaBoost),
                Color.White.copy(alpha = 0.98f * alphaBoost),
                Color.White.copy(alpha = 0.12f)
            )
        }
    }

    val colorStops = remember(variant) {
        when (variant) {
            AuroraRimVariant.HERO -> listOf(0.0f, 0.46f, 0.60f, 0.74f, 0.88f, 0.97f, 1.0f)
            AuroraRimVariant.ACTIVE_PILL -> listOf(0.0f, 0.50f, 0.80f, 0.97f, 1.0f)
            AuroraRimVariant.FEATURED_CARD -> listOf(0.0f, 0.55f, 0.78f, 0.96f, 1.0f)
            AuroraRimVariant.NAV_PILL -> listOf(0.0f, 0.50f, 0.72f, 0.88f, 0.98f, 1.0f)
        }
    }

    val haloPaint = remember {
        AndroidPaint().apply {
            isAntiAlias = true
            style = AndroidPaint.Style.STROKE
        }
    }
    val outlinePath = remember { Path() }

    this
        .then(
            if (glowEnabled && effectivePriority != VisualPerformancePriority.BATTERY_EFFICIENCY) {
                Modifier.drawBehind {
                    val outline = shape.createOutline(size, layoutDirection, this)
                    outlinePath.reset()
                    outlinePath.addOutline(outline)
                    val center = Offset(size.width * 0.5f, size.height * 0.5f)
                    val angleDeg = phaseState.value * 360f
                    val sweepShader = createRotatedSweepShader(
                        center = center,
                        colors = colors,
                        stops = colorStops,
                        angleDeg = angleDeg
                    )
                    val blurDp = if (variant == AuroraRimVariant.HERO) 10.dp else 8.dp
                    haloPaint.shader = sweepShader
                    haloPaint.strokeWidth = if (variant == AuroraRimVariant.HERO) 7.dp.toPx() else 5.5.dp.toPx()
                    haloPaint.alpha = if (isDark) 130 else 86
                    haloPaint.maskFilter = BlurMaskFilter(blurDp.toPx(), BlurMaskFilter.Blur.NORMAL)
                    drawIntoCanvas { canvas ->
                        canvas.nativeCanvas.drawPath(outlinePath.asAndroidPath(), haloPaint)
                    }
                }
            } else {
                Modifier
            }
        )
        .drawWithContent {
            drawContent()
            val outline = shape.createOutline(size, layoutDirection, this)
            val angleDeg = phaseState.value * 360f
            val center = Offset(size.width * 0.5f, size.height * 0.5f)
            val sweepBrush = ShaderBrush(
                createRotatedSweepShader(
                    center = center,
                    colors = colors,
                    stops = colorStops,
                    angleDeg = angleDeg
                )
            )
            drawOutline(
                outline = outline,
                brush = sweepBrush,
                style = Stroke(width = strokeWidth.toPx())
            )
        }
}

private fun createRotatedSweepShader(
    center: Offset,
    colors: List<Color>,
    stops: List<Float>?,
    angleDeg: Float
): android.graphics.SweepGradient {
    val shader = android.graphics.SweepGradient(
        center.x,
        center.y,
        colors.map { it.toArgb() }.toIntArray(),
        stops?.toFloatArray()
    )
    if (angleDeg != 0f) {
        val matrix = android.graphics.Matrix()
        matrix.setRotate(angleDeg, center.x, center.y)
        shader.setLocalMatrix(matrix)
    }
    return shader
}

private fun rotatedSweepBrush(
    center: Offset,
    colors: List<Color>,
    stops: List<Float>?,
    angleDeg: Float
): Brush = ShaderBrush(
    createRotatedSweepShader(
        center = center,
        colors = colors,
        stops = stops,
        angleDeg = angleDeg
    )
)

/**
 * Diagonal soft light sheen border (`.faint`: `110deg`, `6s` sheen sweep) for search inputs,
 * secondary app rows, and supporting glass cards.
 */
fun Modifier.auroraSheenBorder(
    shape: Shape,
    strokeWidth: Dp = 1.dp,
    accentTint: Color? = null
): Modifier = composed {
    val isDark = LocalIsDarkTheme.current
    val phaseState = rememberAuroraMotionPhase(durationMillis = 6000, label = "auroraSheenBorder")

    this.drawWithContent {
        drawContent()
        val outline = shape.createOutline(size, layoutDirection, this)
        // Mirror CSS `@keyframes sheen { from { 220% 0 } to { -120% 0 } }`
        val sweepStart = (1.6f - phaseState.value * 2.6f) * size.width
        val highlight = accentTint ?: if (isDark) Color.White else AuroraVioletGlow
        val baseAlpha = if (isDark) 0.11f else 0.18f
        val peakAlpha = if (isDark) 0.50f else 0.48f

        val brush = Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = baseAlpha),
                highlight.copy(alpha = peakAlpha),
                Color.White.copy(alpha = baseAlpha)
            ),
            start = Offset(sweepStart, 0f),
            end = Offset(sweepStart + size.width * 0.55f, size.height * 0.65f)
        )
        drawOutline(
            outline = outline,
            brush = brush,
            style = Stroke(width = strokeWidth.toPx())
        )
    }
}

/**
 * Animated multi-hue blurred aurora pill aura glow (`.gl::before`: `8s` hue rotation across
 * `#2DD4BF -> #7B5CFF -> #E5499B` with a soft blurred halo).
 */
fun Modifier.auroraPillGlow(
    shape: Shape = CircleShape,
    enabled: Boolean = true,
    accentColor: Color? = null
): Modifier = composed {
    if (!enabled) return@composed this
    val isDark = LocalIsDarkTheme.current
    val effectivePriority = LocalEffectivePerformancePriority.current
    if (effectivePriority == VisualPerformancePriority.BATTERY_EFFICIENCY) return@composed this

    val huePhase = rememberAuroraMotionPhase(durationMillis = 8000, label = "auroraPillGlow")
    val glowPaint = remember {
        AndroidPaint().apply {
            isAntiAlias = true
            style = AndroidPaint.Style.STROKE
        }
    }
    val outlinePath = remember { Path() }
    val c1 = accentColor ?: AuroraTealAccent
    val c2 = AuroraVioletGlow
    val c3 = AuroraMagentaGlow
    val c4 = AuroraIceCyan

    this.drawBehind {
        val outline = shape.createOutline(size, layoutDirection, this)
        outlinePath.reset()
        outlinePath.addOutline(outline)
        val p = huePhase.value
        val s1 = sampleCyclicGradient(listOf(c1, c2, c3, c4), p)
        val s2 = sampleCyclicGradient(listOf(c1, c2, c3, c4), (p + 0.33f) % 1f)
        val s3 = sampleCyclicGradient(listOf(c1, c2, c3, c4), (p + 0.66f) % 1f)
        val aScale = if (isDark) 0.46f else 0.30f

        glowPaint.shader = android.graphics.LinearGradient(
            0f,
            0f,
            size.width,
            0f,
            intArrayOf(
                s1.copy(alpha = aScale).toArgb(),
                s2.copy(alpha = aScale).toArgb(),
                s3.copy(alpha = aScale).toArgb()
            ),
            null,
            android.graphics.Shader.TileMode.CLAMP
        )
        glowPaint.strokeWidth = 6.dp.toPx()
        glowPaint.maskFilter = BlurMaskFilter(9.dp.toPx(), BlurMaskFilter.Blur.NORMAL)
        drawIntoCanvas { canvas ->
            canvas.nativeCanvas.drawPath(outlinePath.asAndroidPath(), glowPaint)
        }
    }
}

private fun sampleCyclicGradient(colors: List<Color>, phase: Float): Color {
    val scaled = (phase.coerceIn(0f, 1f)) * colors.size
    val idx = scaled.toInt() % colors.size
    val nextIdx = (idx + 1) % colors.size
    val fraction = scaled - scaled.toInt()
    return lerp(colors[idx], colors[nextIdx], fraction)
}

/**
 * Glowing 8dp LED dot (`.dotg` / `.dotr`) used inside Wi-Fi / Data status pills.
 */
@Composable
fun AuroraGlowingDot(
    color: Color,
    modifier: Modifier = Modifier,
    dotSize: Dp = 8.dp
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier.size(dotSize * 1.9f)
    ) {
        Canvas(modifier = Modifier.size(dotSize * 1.9f)) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        color.copy(alpha = 0.72f),
                        color.copy(alpha = 0.24f),
                        Color.Transparent
                    )
                ),
                radius = size.minDimension * 0.5f
            )
            drawCircle(
                color = color,
                radius = dotSize.toPx() * 0.5f
            )
        }
    }
}

/**
 * Signature 54dp circular Aurora Bubble Hero Orb (`.orb`) featuring:
 * - Rotating ice-white 2dp conic outer rim (3.5s) + soft blurred halo
 * - Soft breathing ambient aura (3s breathe keyframes)
 * - Metallic radial sphere fill
 * - Diagonal specular light sweep across centered icon (3.2s)
 */
@Composable
fun AuroraBubbleOrb(
    modifier: Modifier = Modifier,
    diameter: Dp = 54.dp,
    isActive: Boolean = true,
    ringColor: Color = AuroraOrbRingIce,
    accentGlow: Color = AuroraTealAccent,
    content: @Composable BoxScope.() -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    val effectivePriority = LocalEffectivePerformancePriority.current
    val ringPhase = rememberAuroraMotionPhase(durationMillis = 3500, label = "auroraBubbleOrbSpin")
    val breathePhase = rememberAuroraMotionPhase(durationMillis = 3000, label = "auroraBubbleOrbBreathe")
    val sweepPhase = rememberAuroraMotionPhase(durationMillis = 3200, label = "auroraBubbleOrbSweep")
    val ringRotation = ringPhase.value * 360f
    val breathe01 = (sin(breathePhase.value * 2.0 * PI) * 0.5 + 0.5).toFloat()
    val haloPaint = remember {
        AndroidPaint().apply {
            isAntiAlias = true
            style = AndroidPaint.Style.STROKE
        }
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(diameter)
            .drawBehind {
                val auraAlpha = if (isActive) {
                    0.34f + 0.34f * breathe01
                } else {
                    0.18f + 0.16f * breathe01
                }
                val auraColor = if (isActive) AuroraOrbRingIce else accentGlow
                if (effectivePriority != VisualPerformancePriority.BATTERY_EFFICIENCY) {
                    haloPaint.color = auraColor.copy(alpha = auraAlpha.coerceIn(0f, 0.72f)).toArgb()
                    haloPaint.strokeWidth = (4.dp.toPx() + 2.dp.toPx() * breathe01)
                    haloPaint.maskFilter = BlurMaskFilter(
                        (10.dp + 6.dp * breathe01).toPx(),
                        BlurMaskFilter.Blur.NORMAL
                    )
                    drawIntoCanvas { canvas ->
                        canvas.nativeCanvas.drawCircle(
                            size.width * 0.5f,
                            size.height * 0.5f,
                            size.minDimension * 0.5f,
                            haloPaint
                        )
                    }
                }
            }
            .clip(CircleShape)
            .drawBehind {
                val r = size.minDimension * 0.5f
                val highlightCenter = Offset(size.width * 0.35f, size.height * 0.25f)
                val sphereColors = if (isDark) {
                    listOf(Color(0xFF5B607A), Color(0xFF282B3E), Color(0xFF181925))
                } else {
                    listOf(Color.White, Color(0xFFE0E5F5), Color(0xFFC3CBE4))
                }
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = sphereColors,
                        center = highlightCenter,
                        radius = r * 1.45f
                    ),
                    radius = r
                )
            }
            .drawWithContent {
                drawContent()
                // Diagonal light sweep sheen inside orb (3.2s)
                val sweepX = (sweepPhase.value * 2.8f - 0.9f) * size.width
                drawRect(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color.White.copy(alpha = if (isDark) 0.44f else 0.48f),
                            Color.Transparent
                        ),
                        start = Offset(sweepX, 0f),
                        end = Offset(sweepX + size.width * 0.42f, size.height)
                    )
                )
                // 2dp rotating conic ring matching mockup (`rgba(255,255,255,0) 0 55%, #cfd8ff 80%, #fff 96%`)
                val center = Offset(size.width * 0.5f, size.height * 0.5f)
                val conicStops = arrayOf(
                    0.0f to Color.Transparent,
                    0.55f to Color.Transparent,
                    0.80f to ringColor.copy(alpha = 0.94f),
                    0.96f to Color.White,
                    1.0f to Color.Transparent
                )
                rotate(degrees = ringRotation, pivot = center) {
                    drawCircle(
                        brush = Brush.sweepGradient(colorStops = conicStops, center = center),
                        radius = size.minDimension * 0.5f - 1.dp.toPx(),
                        style = Stroke(width = 2.dp.toPx())
                    )
                }
            },
        content = content
    )
}

/**
 * Mockup-faithful Conic-Ring Capsule Switch (`.cg` and `.cg.sm`):
 * - ON: 2dp rotating rainbow conic outer ring (3s) + #0B0C11 inner capsule + metallic 3D thumb + glowing white LED dot
 * - OFF: Clean slate capsule (#2B2E3B dark / #CBD5E1 light) + muted LED dot
 * - Preserves Role.Switch accessibility and 48dp minimum touch target whenever interactive (`onCheckedChange != null`).
 */
@Composable
fun AuroraBubbleSwitch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    enabled: Boolean = true,
    uncheckedBorderColor: Color? = null,
    uncheckedTrackColor: Color? = null
) {
    val isDark = LocalIsDarkTheme.current
    val effectivePriority = LocalEffectivePerformancePriority.current
    val reducedMotion = LocalReducedMotion.current
    val phaseState = if (checked) {
        rememberAuroraMotionPhase(durationMillis = 3000, label = "auroraSwitchRing")
    } else {
        remember { mutableFloatStateOf(0f) }
    }

    val capsuleWidth = if (compact) 44.dp else 56.dp
    val capsuleHeight = if (compact) 26.dp else 32.dp
    val thumbDiameter = if (compact) 20.dp else 24.dp
    val ledDiameter = if (compact) 5.dp else 6.dp
    val trackPadding = if (compact) 3.dp else 4.dp
    val travelDist = capsuleWidth - thumbDiameter - trackPadding * 2

    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val targetProgress = if (checked) 1f else 0f
    val leftEdgeProgress by animateFloatAsState(
        targetValue = targetProgress,
        animationSpec = if (reducedMotion) {
            snap()
        } else if (checked) {
            spring(dampingRatio = 0.72f, stiffness = 300f)
        } else {
            spring(dampingRatio = 0.74f, stiffness = 620f)
        },
        label = "auroraSwitchLeftEdge"
    )
    val rightEdgeProgress by animateFloatAsState(
        targetValue = targetProgress,
        animationSpec = if (reducedMotion) {
            snap()
        } else if (checked) {
            spring(dampingRatio = 0.74f, stiffness = 620f)
        } else {
            spring(dampingRatio = 0.72f, stiffness = 300f)
        },
        label = "auroraSwitchRightEdge"
    )
    val pressSwell by animateFloatAsState(
        targetValue = if (isPressed && enabled) 1f else 0f,
        animationSpec = if (reducedMotion) snap() else spring(dampingRatio = 0.65f, stiffness = 520f),
        label = "auroraSwitchPress"
    )
    val ringAlpha by animateFloatAsState(
        targetValue = targetProgress,
        animationSpec = MotionTokens.cleanTween(180, effectivePriority, reducedMotion),
        label = "auroraSwitchRingAlpha"
    )
    val offTrackBase = uncheckedTrackColor ?: if (isDark) Color(0xFF2B2E3B) else Color(0xFFCBD5E1)
    val offBorderBase = uncheckedBorderColor ?: if (isDark) Color(0xFF434760) else Color(0xFF94A3B8)
    val onTrackBase = if (isDark) Color(0xFF0B0C11) else Color(0xFF181A28)
    val innerTrackColor by animateColorAsState(
        targetValue = if (checked) onTrackBase else offTrackBase,
        animationSpec = MotionTokens.cleanTween(180, effectivePriority, reducedMotion),
        label = "auroraSwitchTrack"
    )
    val ledColor by animateColorAsState(
        targetValue = if (checked) Color.White else if (isDark) Color(0xFF6B6F84) else Color(0xFF64748B),
        animationSpec = MotionTokens.cleanTween(160, effectivePriority, reducedMotion),
        label = "auroraSwitchLed"
    )

    val haloPaint = remember {
        AndroidPaint().apply {
            isAntiAlias = true
            style = AndroidPaint.Style.STROKE
        }
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .then(
                if (onCheckedChange != null) {
                    Modifier
                        .minimumInteractiveComponentSize()
                        .clip(CircleShape)
                        .toggleable(
                            value = checked,
                            enabled = enabled,
                            role = Role.Switch,
                            interactionSource = interactionSource,
                            indication = ripple(bounded = false, radius = 26.dp),
                            onValueChange = onCheckedChange
                        )
                        .padding(0.dp)
                } else {
                    Modifier
                }
            )
    ) {
        Box(
            modifier = Modifier
                .width(capsuleWidth)
                .height(capsuleHeight)
                .drawBehind {
                    if (ringAlpha > 0.01f && effectivePriority != VisualPerformancePriority.BATTERY_EFFICIENCY) {
                        val angleDeg = phaseState.value * 360f
                        val center = Offset(size.width * 0.5f, size.height * 0.5f)
                        val r = size.height * 0.5f
                        haloPaint.shader = createRotatedSweepShader(
                            center = center,
                            colors = AuroraRainbowConicStops.map { it.copy(alpha = 0.55f * ringAlpha) },
                            stops = null,
                            angleDeg = angleDeg
                        )
                        haloPaint.strokeWidth = 5.dp.toPx()
                        haloPaint.maskFilter = BlurMaskFilter(7.dp.toPx(), BlurMaskFilter.Blur.NORMAL)
                        drawIntoCanvas { canvas ->
                            canvas.nativeCanvas.drawRoundRect(0f, 0f, size.width, size.height, r, r, haloPaint)
                        }
                    }
                }
                .clip(CircleShape)
                .background(innerTrackColor)
                .drawWithContent {
                    drawContent()
                    val strokePx = 2.dp.toPx()
                    val corner = size.height * 0.5f
                    // Off border under-layer
                    drawRoundRect(
                        color = offBorderBase.copy(alpha = (1f - ringAlpha).coerceIn(0f, 1f) * 0.75f),
                        topLeft = Offset(strokePx * 0.5f, strokePx * 0.5f),
                        size = Size(size.width - strokePx, size.height - strokePx),
                        cornerRadius = CornerRadius(corner, corner),
                        style = Stroke(width = 1.2.dp.toPx())
                    )
                    // Rainbow conic border when ON
                    if (ringAlpha > 0.01f) {
                        val angleDeg = phaseState.value * 360f
                        val center = Offset(size.width * 0.5f, size.height * 0.5f)
                        val sweepBrush = rotatedSweepBrush(
                            center = center,
                            colors = AuroraRainbowConicStops.map { it.copy(alpha = it.alpha * ringAlpha) },
                            stops = null,
                            angleDeg = angleDeg
                        )
                        drawRoundRect(
                            brush = sweepBrush,
                            topLeft = Offset(strokePx * 0.5f, strokePx * 0.5f),
                            size = Size(size.width - strokePx, size.height - strokePx),
                            cornerRadius = CornerRadius(corner, corner),
                            style = Stroke(width = strokePx)
                        )
                    }
                },
            contentAlignment = Alignment.CenterStart
        ) {
            val safeLeft = leftEdgeProgress.coerceIn(-0.08f, 1.08f)
            val safeRight = rightEdgeProgress.coerceIn(-0.08f, 1.08f)
            val minEdge = minOf(safeLeft, safeRight)
            val maxEdge = maxOf(safeLeft, safeRight)
            val swellDp = 3.dp * pressSwell
            val thumbOffsetDp = (trackPadding + travelDist * minEdge - swellDp * 0.5f)
                .coerceAtLeast(trackPadding * 0.6f)
            val thumbWidthDp = (thumbDiameter + travelDist * (maxEdge - minEdge) + swellDp)
                .coerceAtMost(capsuleWidth - trackPadding * 1.2f)
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .offset(x = thumbOffsetDp)
                    .width(thumbWidthDp)
                    .height(thumbDiameter + 1.dp * pressSwell)
                    .clip(CircleShape)
                    .drawBehind {
                        val corner = CornerRadius(size.height * 0.5f, size.height * 0.5f)
                        val colors = if (isDark || checked) {
                            listOf(Color(0xFF5E6278), Color(0xFF282B3A), Color(0xFF15161D))
                        } else {
                            listOf(Color.White, Color(0xFFF1F5F9), Color(0xFFCBD5E1))
                        }
                        drawRoundRect(
                            brush = Brush.radialGradient(
                                colors = colors,
                                center = Offset(size.width * 0.35f, size.height * 0.28f),
                                radius = maxOf(size.width, size.height) * 0.78f
                            ),
                            cornerRadius = corner
                        )
                        // Specular liquid glass edge sheen on droplet thumb
                        drawRoundRect(
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    Color.White.copy(alpha = if (checked || isDark) 0.48f else 0.90f),
                                    Color.Transparent
                                )
                            ),
                            cornerRadius = corner,
                            style = Stroke(width = 0.9.dp.toPx())
                        )
                    }
            ) {
                Canvas(modifier = Modifier.size(ledDiameter * 2.4f)) {
                    if (checked) {
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    Color.White.copy(alpha = 0.75f),
                                    AuroraIceCyan.copy(alpha = 0.28f),
                                    Color.Transparent
                                )
                            ),
                            radius = size.minDimension * 0.5f
                        )
                    }
                    drawCircle(
                        color = ledColor,
                        radius = ledDiameter.toPx() * 0.5f
                    )
                }
            }
        }
    }
}

/**
 * Drop-in unified Switch that renders [AuroraBubbleSwitch] when Aurora Bubble theme is active
 * and standard Material 3 [Switch] for every other theme style.
 */
@Composable
fun NetGateSwitch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    compact: Boolean = false,
    colors: SwitchColors? = null,
    auroraUncheckedBorderColor: Color? = null,
    auroraUncheckedTrackColor: Color? = null
) {
    val rawStyle = LocalRawThemeStyle.current
    when {
        rawStyle.isAuroraBubble -> {
            AuroraBubbleSwitch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                modifier = modifier,
                compact = compact,
                enabled = enabled,
                uncheckedBorderColor = auroraUncheckedBorderColor,
                uncheckedTrackColor = auroraUncheckedTrackColor
            )
        }
        rawStyle.isQuantumPrism -> {
            QuantumPrismSwitch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                modifier = modifier,
                compact = compact,
                enabled = enabled,
                colors = colors
            )
        }
        rawStyle == NetGateThemeStyle.MATERIAL_YOU_LITE -> {
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                modifier = modifier,
                enabled = enabled,
                colors = colors ?: SwitchDefaults.colors()
            )
        }
        else -> {
            LiquidGlassMorphSwitch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                modifier = modifier,
                compact = compact,
                enabled = enabled,
                colors = colors
            )
        }
    }
}
