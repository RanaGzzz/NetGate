package com.aistudio.netgate.ui.theme

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.aistudio.netgate.data.model.BackgroundAnimationStyle
import com.aistudio.netgate.data.model.NetGateThemeStyle
import com.aistudio.netgate.data.model.isFuturisticGlass
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Visual tokens for futuristic liquid-glass themes (Midnight Glass & Cosmic Nebula).
 */
data class GlassStyleTokens(
    val glowOrbPrimary: Color,
    val glowOrbSecondary: Color,
    val particleTint: Color,
    val glassFillTop: Color,
    val glassFillBottom: Color,
    val borderTop: Color,
    val borderBottom: Color,
    val ctaGradient: List<Color>,
    val isGlassTheme: Boolean
)

/**
 * Returns the futuristic glass tokens for the specified theme style.
 */
fun glassTokensFor(style: NetGateThemeStyle, dark: Boolean): GlassStyleTokens = when (style) {
    NetGateThemeStyle.MIDNIGHT_GLASS -> if (dark) {
        GlassStyleTokens(
            glowOrbPrimary = Color(0xFF38BDF8),
            glowOrbSecondary = Color(0xFF0284C7),
            particleTint = Color(0xFF7CC4FA),
            glassFillTop = Color(0xFF131F2E).copy(alpha = 0.70f),
            glassFillBottom = Color(0xFF0A111A).copy(alpha = 0.88f),
            borderTop = Color(0xFF7CC4FA).copy(alpha = 0.45f),
            borderBottom = Color(0xFF18273A).copy(alpha = 0.15f),
            ctaGradient = listOf(Color(0xFF38BDF8), Color(0xFF0284C7)),
            isGlassTheme = true
        )
    } else {
        GlassStyleTokens(
            glowOrbPrimary = Color(0xFF7CC4FA).copy(alpha = 0.38f),
            glowOrbSecondary = Color(0xFF38BDF8).copy(alpha = 0.28f),
            particleTint = Color(0xFF0284C7).copy(alpha = 0.40f),
            glassFillTop = Color.White.copy(alpha = 0.85f),
            glassFillBottom = Color(0xFFEAF1F9).copy(alpha = 0.92f),
            borderTop = Color.White.copy(alpha = 0.85f),
            borderBottom = Color(0xFFD6E3F0).copy(alpha = 0.50f),
            ctaGradient = listOf(Color(0xFF0284C7), Color(0xFF0369A1)),
            isGlassTheme = true
        )
    }

    NetGateThemeStyle.COSMIC_NEBULA -> if (dark) {
        GlassStyleTokens(
            glowOrbPrimary = Color(0xFF7C3AED),
            glowOrbSecondary = Color(0xFF38BDF8),
            particleTint = Color(0xFFA78BFA),
            glassFillTop = Color(0xFF161626).copy(alpha = 0.70f),
            glassFillBottom = Color(0xFF0B0A16).copy(alpha = 0.88f),
            borderTop = Color(0xFFA78BFA).copy(alpha = 0.45f),
            borderBottom = Color(0xFF1E1D33).copy(alpha = 0.15f),
            ctaGradient = listOf(Color(0xFF60A5FA), Color(0xFF7C3AED)),
            isGlassTheme = true
        )
    } else {
        GlassStyleTokens(
            glowOrbPrimary = Color(0xFFA78BFA).copy(alpha = 0.38f),
            glowOrbSecondary = Color(0xFF60A5FA).copy(alpha = 0.28f),
            particleTint = Color(0xFF7C3AED).copy(alpha = 0.40f),
            glassFillTop = Color.White.copy(alpha = 0.85f),
            glassFillBottom = Color(0xFFF2EEFB).copy(alpha = 0.92f),
            borderTop = Color.White.copy(alpha = 0.85f),
            borderBottom = Color(0xFFDFD8EE).copy(alpha = 0.50f),
            ctaGradient = listOf(Color(0xFF6D28D9), Color(0xFF4C1D95)),
            isGlassTheme = true
        )
    }

    NetGateThemeStyle.AURORA_BUBBLE -> if (dark) {
        GlassStyleTokens(
            glowOrbPrimary = AuroraMagentaGlow,
            glowOrbSecondary = AuroraVioletGlow,
            particleTint = AuroraIceCyan,
            glassFillTop = Color(0xFF282A3E).copy(alpha = 0.42f),
            glassFillBottom = Color(0xFF11121E).copy(alpha = 0.56f),
            borderTop = Color.White.copy(alpha = 0.30f),
            borderBottom = Color.White.copy(alpha = 0.12f),
            ctaGradient = listOf(AuroraTealAccent, AuroraVioletGlow),
            isGlassTheme = true
        )
    } else {
        GlassStyleTokens(
            glowOrbPrimary = AuroraMagentaGlow.copy(alpha = 0.28f),
            glowOrbSecondary = AuroraVioletGlow.copy(alpha = 0.24f),
            particleTint = AuroraVioletGlow.copy(alpha = 0.30f),
            glassFillTop = Color.White.copy(alpha = 0.84f),
            glassFillBottom = Color(0xFFEEF0FA).copy(alpha = 0.90f),
            borderTop = Color.White.copy(alpha = 0.90f),
            borderBottom = AuroraVioletGlow.copy(alpha = 0.22f),
            ctaGradient = listOf(Color(0xFF0D9488), Color(0xFF6242F5)),
            isGlassTheme = true
        )
    }

    NetGateThemeStyle.QUANTUM_PRISM -> if (dark) {
        GlassStyleTokens(
            glowOrbPrimary = QuantumPrismGlacialCyan.copy(alpha = 0.16f),
            glowOrbSecondary = QuantumPrismViolet.copy(alpha = 0.24f),
            particleTint = androidx.compose.ui.graphics.lerp(
                QuantumPrismGlacierBlue,
                QuantumPrismViolet,
                0.45f
            ).copy(alpha = 0.18f),
            glassFillTop = QuantumPrismMidnightInk.copy(alpha = 0.72f),
            glassFillBottom = QuantumPrismDeepIndigo.copy(alpha = 0.88f),
            borderTop = androidx.compose.ui.graphics.lerp(
                QuantumPrismViolet,
                QuantumPrismGlacialCyan,
                0.38f
            ).copy(alpha = 0.11f),
            borderBottom = QuantumPrismViolet.copy(alpha = 0.055f),
            ctaGradient = listOf(QuantumPrismGlacialCyan, QuantumPrismGlacierBlue),
            isGlassTheme = true
        )
    } else {
        GlassStyleTokens(
            glowOrbPrimary = QuantumPrismGlacialCyan.copy(alpha = 0.09f),
            glowOrbSecondary = QuantumPrismViolet.copy(alpha = 0.14f),
            particleTint = androidx.compose.ui.graphics.lerp(
                QuantumPrismLightGlacierBlue,
                QuantumPrismLightViolet,
                0.42f
            ).copy(alpha = 0.14f),
            glassFillTop = Color.White.copy(alpha = 0.88f),
            glassFillBottom = QuantumPrismLightSurfaceContainer.copy(alpha = 0.92f),
            borderTop = androidx.compose.ui.graphics.lerp(
                QuantumPrismLightViolet,
                QuantumPrismLightCyan,
                0.38f
            ).copy(alpha = 0.10f),
            borderBottom = QuantumPrismLightViolet.copy(alpha = 0.05f),
            ctaGradient = listOf(QuantumPrismLightCyan, QuantumPrismLightGlacierBlue),
            isGlassTheme = true
        )
    }

    else -> GlassStyleTokens(
        glowOrbPrimary = Color(0xFF38BDF8).copy(alpha = 0.25f),
        glowOrbSecondary = Color(0xFF10B981).copy(alpha = 0.25f),
        particleTint = Color(0xFF94A3B8).copy(alpha = 0.20f),
        glassFillTop = Color(0xFF111827).copy(alpha = 0.70f),
        glassFillBottom = Color(0xFF0B1120).copy(alpha = 0.88f),
        borderTop = Color.White.copy(alpha = 0.20f),
        borderBottom = Color.Transparent,
        ctaGradient = listOf(Color(0xFF10B981), Color(0xFF059669)),
        isGlassTheme = false
    )
}

private data class GlassParticleSeed(
    val xNorm: Float,
    val yNorm: Float,
    val radiusDp: Float,
    val alphaScale: Float,
    val speed: Float,
    val phaseOffset: Float
)

private val staticParticleSeeds = listOf(
    GlassParticleSeed(0.12f, 0.25f, 2.0f, 0.70f, 1.0f, 0.2f),
    GlassParticleSeed(0.28f, 0.65f, 2.8f, 0.85f, 1.2f, 0.8f),
    GlassParticleSeed(0.42f, 0.18f, 1.5f, 0.50f, 0.8f, 1.5f),
    GlassParticleSeed(0.68f, 0.40f, 2.4f, 0.75f, 1.1f, 2.3f),
    GlassParticleSeed(0.85f, 0.22f, 3.2f, 0.90f, 1.4f, 0.5f),
    GlassParticleSeed(0.20f, 0.82f, 2.2f, 0.65f, 0.9f, 3.1f),
    GlassParticleSeed(0.55f, 0.78f, 1.8f, 0.60f, 1.0f, 1.9f),
    GlassParticleSeed(0.78f, 0.88f, 2.6f, 0.80f, 1.3f, 2.7f),
    GlassParticleSeed(0.92f, 0.60f, 1.6f, 0.55f, 0.85f, 0.9f),
    GlassParticleSeed(0.35f, 0.45f, 2.0f, 0.60f, 1.05f, 3.7f),
    GlassParticleSeed(0.08f, 0.52f, 2.5f, 0.70f, 1.15f, 1.2f),
    GlassParticleSeed(0.62f, 0.12f, 2.2f, 0.65f, 0.95f, 2.9f),
    GlassParticleSeed(0.48f, 0.92f, 3.0f, 0.85f, 1.35f, 0.4f),
    GlassParticleSeed(0.74f, 0.30f, 1.7f, 0.55f, 0.90f, 1.7f),
    GlassParticleSeed(0.88f, 0.72f, 2.1f, 0.75f, 1.10f, 2.2f)
)

/**
 * Full-screen procedural [Canvas] background rendering soft drifting radial nebula/slate glows
 * and subtle floating particles over [MaterialTheme.colorScheme.background].
 */
@Composable
fun GlassBackdrop(
    style: NetGateThemeStyle,
    darkTheme: Boolean,
    animate: Boolean = true,
    section: QuantumPrismSection = LocalQuantumPrismSection.current,
    userAnimation: BackgroundAnimationStyle = BackgroundAnimationStyle.NONE,
    modifier: Modifier = Modifier,
    content: @Composable (BoxScope.() -> Unit)? = null
) {
    if (style == NetGateThemeStyle.QUANTUM_PRISM) {
        QuantumPrismAmbientBackdrop(
            darkTheme = darkTheme,
            modifier = modifier,
            section = section,
            animate = animate,
            userAnimation = userAnimation,
            content = content
        )
        return
    }

    val tokens = remember(style, darkTheme) { glassTokensFor(style, darkTheme) }

    val isAuroraBubble = style == NetGateThemeStyle.AURORA_BUBBLE
    val auroraMotionActive = isAuroraBubble && animate && rememberAuroraMotionActive()
    val auroraPhaseState = if (auroraMotionActive) {
        rememberAuroraMotionPhase(durationMillis = 11_000, label = "auroraBackdropMesh")
    } else {
        null
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .then(
                if (isAuroraBubble) {
                    Modifier.drawWithCache {
                        val width = size.width
                        val height = size.height
                        val minDim = size.minDimension.coerceAtLeast(1f)
                        val maxDim = size.maxDimension.coerceAtLeast(1f)

                        onDrawBehind {
                            val t = (auroraPhaseState?.value ?: 0.12f) * (2.0 * PI)
                            val sinT = sin(t).toFloat()
                            val cosT = cos(t).toFloat()
                            val sin2T = sin(t * 1.3 + 1.1).toFloat()
                            val cos2T = cos(t * 0.85 + 2.2).toFloat()

                            // 1. Top-left Magenta cloud (#E5499B @ ~6%, 8%)
                            val magentaCenter = Offset(
                                x = width * (0.08f + 0.055f * sinT),
                                y = height * (0.09f + 0.045f * cosT)
                            )
                            val magentaRadius = (minDim * 0.66f + maxDim * 0.06f) * (1f + 0.08f * sin2T)
                            val magentaAlpha = if (darkTheme) 0.42f else 0.20f
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colorStops = arrayOf(
                                        0.0f to AuroraMagentaGlow.copy(alpha = magentaAlpha),
                                        0.38f to AuroraMagentaGlow.copy(alpha = magentaAlpha * 0.62f),
                                        0.72f to AuroraMagentaGlow.copy(alpha = magentaAlpha * 0.16f),
                                        1.0f to Color.Transparent
                                    ),
                                    center = magentaCenter,
                                    radius = magentaRadius
                                ),
                                center = magentaCenter,
                                radius = magentaRadius
                            )

                            // 2. Upper-right Electric Violet cloud (#7B5CFF @ ~98%, 28%)
                            val violetCenter = Offset(
                                x = width * (0.96f - 0.060f * cos2T),
                                y = height * (0.28f + 0.055f * sin2T)
                            )
                            val violetRadius = (minDim * 0.78f + maxDim * 0.06f) * (1f + 0.09f * cosT)
                            val violetAlpha = if (darkTheme) 0.38f else 0.18f
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colorStops = arrayOf(
                                        0.0f to AuroraVioletGlow.copy(alpha = violetAlpha),
                                        0.40f to AuroraVioletGlow.copy(alpha = violetAlpha * 0.58f),
                                        0.74f to AuroraVioletGlow.copy(alpha = violetAlpha * 0.14f),
                                        1.0f to Color.Transparent
                                    ),
                                    center = violetCenter,
                                    radius = violetRadius
                                ),
                                center = violetCenter,
                                radius = violetRadius
                            )

                            // 3. Lower-right Teal cloud (#2DD4BF @ ~88%, 74%)
                            val tealCenter = Offset(
                                x = width * (0.88f - 0.065f * sinT),
                                y = height * (0.74f - 0.050f * cos2T)
                            )
                            val tealRadius = (minDim * 0.74f + maxDim * 0.05f) * (1f + 0.08f * sinT)
                            val tealAlpha = if (darkTheme) 0.28f else 0.15f
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colorStops = arrayOf(
                                        0.0f to AuroraTealAccent.copy(alpha = tealAlpha),
                                        0.40f to AuroraTealAccent.copy(alpha = tealAlpha * 0.55f),
                                        0.74f to AuroraTealAccent.copy(alpha = tealAlpha * 0.13f),
                                        1.0f to Color.Transparent
                                    ),
                                    center = tealCenter,
                                    radius = tealRadius
                                ),
                                center = tealCenter,
                                radius = tealRadius
                            )

                            // 4. Lower-left Warm Amber cloud (#FFB547 @ ~2%, 88%)
                            val amberCenter = Offset(
                                x = width * (0.04f + 0.050f * cosT),
                                y = height * (0.86f - 0.045f * sin2T)
                            )
                            val amberRadius = (minDim * 0.68f + maxDim * 0.05f) * (1f + 0.07f * cos2T)
                            val amberAlpha = if (darkTheme) 0.24f else 0.13f
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colorStops = arrayOf(
                                        0.0f to AuroraAmberGlow.copy(alpha = amberAlpha),
                                        0.38f to AuroraAmberGlow.copy(alpha = amberAlpha * 0.54f),
                                        0.74f to AuroraAmberGlow.copy(alpha = amberAlpha * 0.12f),
                                        1.0f to Color.Transparent
                                    ),
                                    center = amberCenter,
                                    radius = amberRadius
                                ),
                                center = amberCenter,
                                radius = amberRadius
                            )

                            // 5. Soft central Ice-Cyan caustic wash behind cards & dock
                            val iceCenter = Offset(
                                x = width * (0.50f + 0.08f * sin2T),
                                y = height * (0.54f + 0.06f * cosT)
                            )
                            val iceRadius = minDim * 0.65f
                            val iceAlpha = if (darkTheme) 0.11f else 0.06f
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colorStops = arrayOf(
                                        0.0f to AuroraIceCyan.copy(alpha = iceAlpha),
                                        0.55f to AuroraVioletGlow.copy(alpha = iceAlpha * 0.35f),
                                        1.0f to Color.Transparent
                                    ),
                                    center = iceCenter,
                                    radius = iceRadius
                                ),
                                center = iceCenter,
                                radius = iceRadius
                            )
                        }
                    }
                } else {
                    Modifier.drawWithCache {
                        val width = size.width
                        val height = size.height
                        val maxDim = size.maxDimension
                        val orb1Center = Offset(x = width * 0.22f, y = height * 0.20f)
                        val orb1Radius = maxDim * 0.72f
                        val orb1Alpha = if (darkTheme) 0.32f else 0.22f
                        val orb1Brush = Brush.radialGradient(
                            colorStops = arrayOf(
                                0.0f to tokens.glowOrbPrimary.copy(alpha = orb1Alpha),
                                0.45f to tokens.glowOrbPrimary.copy(alpha = orb1Alpha * 0.40f),
                                0.80f to tokens.glowOrbPrimary.copy(alpha = orb1Alpha * 0.08f),
                                1.0f to Color.Transparent
                            ),
                            center = orb1Center,
                            radius = orb1Radius
                        )

                        val orb2Center = Offset(x = width * 0.82f, y = height * 0.75f)
                        val orb2Radius = maxDim * 0.68f
                        val orb2Alpha = if (darkTheme) 0.28f else 0.18f
                        val orb2Brush = Brush.radialGradient(
                            colorStops = arrayOf(
                                0.0f to tokens.glowOrbSecondary.copy(alpha = orb2Alpha),
                                0.48f to tokens.glowOrbSecondary.copy(alpha = orb2Alpha * 0.38f),
                                0.82f to tokens.glowOrbSecondary.copy(alpha = orb2Alpha * 0.06f),
                                1.0f to Color.Transparent
                            ),
                            center = orb2Center,
                            radius = orb2Radius
                        )

                        val particleCenters = staticParticleSeeds.map { seed ->
                            val dy = sin(seed.phaseOffset.toDouble()).toFloat() * 14.dp.toPx()
                            val dx = cos(seed.phaseOffset * 0.8).toFloat() * 10.dp.toPx()
                            val px = (width * seed.xNorm + dx).mod(width.coerceAtLeast(1f))
                            val py = (height * seed.yNorm + dy).mod(height.coerceAtLeast(1f))
                            val pAlpha = ((if (darkTheme) 0.28f else 0.18f) * seed.alphaScale * 0.75f)
                                .coerceIn(0.04f, 0.45f)
                            Triple(
                                Offset(px, py),
                                seed.radiusDp.dp.toPx(),
                                tokens.particleTint.copy(alpha = pAlpha)
                            )
                        }

                        onDrawBehind {
                            drawCircle(brush = orb1Brush, center = orb1Center, radius = orb1Radius)
                            drawCircle(brush = orb2Brush, center = orb2Center, radius = orb2Radius)
                            for ((center, radiusPx, color) in particleCenters) {
                                drawCircle(color = color, radius = radiusPx, center = center)
                            }
                        }
                    }
                }
            )
    ) {
        content?.invoke(this)
    }
}

/**
 * Frosted translucent vertical gradient fill with a luminous top-highlight border
 * when a futuristic glass theme is active.
 */
fun Modifier.glassCard(
    style: NetGateThemeStyle,
    darkTheme: Boolean,
    cornerRadius: Dp = 24.dp,
    elevated: Boolean = false
): Modifier = composed {
    if (!style.isFuturisticGlass) return@composed this

    val tokens = remember(style, darkTheme) { glassTokensFor(style, darkTheme) }
    val shape = RoundedCornerShape(cornerRadius)
    val fillBrush = remember(tokens, elevated) {
        val top = if (elevated) {
            tokens.glassFillTop.copy(alpha = (tokens.glassFillTop.alpha + 0.08f).coerceAtMost(0.96f))
        } else {
            tokens.glassFillTop
        }
        val bottom = if (elevated) {
            tokens.glassFillBottom.copy(alpha = (tokens.glassFillBottom.alpha + 0.06f).coerceAtMost(0.98f))
        } else {
            tokens.glassFillBottom
        }
        Brush.verticalGradient(colors = listOf(top, bottom))
    }
    val borderBrush = remember(tokens) {
        Brush.verticalGradient(colors = listOf(tokens.borderTop, tokens.borderBottom))
    }

    this
        .background(brush = fillBrush, shape = shape)
        .border(width = 1.2.dp, brush = borderBrush, shape = shape)
}

/**
 * Circular pill styling with an active cyan/electric glow shadow and gradient border for filter/action chips.
 */
fun Modifier.glassPill(
    style: NetGateThemeStyle,
    darkTheme: Boolean,
    selected: Boolean = false
): Modifier = composed {
    if (!style.isFuturisticGlass) return@composed this

    val tokens = remember(style, darkTheme) { glassTokensFor(style, darkTheme) }
    val shape = CircleShape

    val fillBrush = remember(tokens, selected, darkTheme) {
        if (selected) {
            Brush.verticalGradient(
                colors = listOf(
                    tokens.glowOrbPrimary.copy(alpha = if (darkTheme) 0.38f else 0.28f),
                    tokens.glowOrbSecondary.copy(alpha = if (darkTheme) 0.24f else 0.16f)
                )
            )
        } else {
            Brush.verticalGradient(
                colors = listOf(
                    tokens.glassFillTop.copy(alpha = if (darkTheme) 0.45f else 0.65f),
                    tokens.glassFillBottom.copy(alpha = if (darkTheme) 0.65f else 0.85f)
                )
            )
        }
    }

    val borderBrush = remember(tokens, selected) {
        if (selected) {
            Brush.horizontalGradient(tokens.ctaGradient)
        } else {
            Brush.verticalGradient(
                colors = listOf(
                    tokens.borderTop.copy(alpha = 0.35f),
                    tokens.borderBottom.copy(alpha = 0.15f)
                )
            )
        }
    }

    this
        .then(
            if (selected) {
                Modifier.glassGlow(
                    color = tokens.glowOrbPrimary,
                    intensity = 0.85f,
                    blurRadius = 12.dp,
                    shape = shape
                )
            } else Modifier
        )
        .background(brush = fillBrush, shape = shape)
        .border(width = if (selected) 1.5.dp else 1.dp, brush = borderBrush, shape = shape)
}

/**
 * Horizontal gradient brush for primary CTA buttons (such as "1-Tap Connect Cloudflare WARP").
 */
@Composable
fun rememberGlassCtaBrush(style: NetGateThemeStyle, darkTheme: Boolean): Brush {
    val tokens = remember(style, darkTheme) { glassTokensFor(style, darkTheme) }
    return remember(tokens) {
        Brush.horizontalGradient(tokens.ctaGradient)
    }
}
