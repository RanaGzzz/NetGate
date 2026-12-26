package com.aistudio.netgate.ui.theme

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.aistudio.netgate.data.model.AppDestination
import com.aistudio.netgate.data.model.BackgroundAnimationStyle
import com.aistudio.netgate.data.model.VisualPerformancePriority
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Section personality for the Quantum Prism ambient background.
 * Atmospheric variations of one unified background system:
 * - [FIREWALL]: Structured network mesh, subtle cyan connections, gentle signal pulses.
 * - [CONNECTIONS]: Flowing cyan and blue signal waves, movement along network paths, violet reflections.
 * - [SECURITY]: Focused cyan illumination, stable structured network geometry, restrained security pulse.
 * - [STATISTICS]: Fine data-flow lines, moving light signals, minimal particle activity.
 * - [SETTINGS]: Quieter, darker ambient atmosphere, minimal movement, subtle spectral reflections.
 * - [NEUTRAL]: Balanced baseline for destinations without a specific personality.
 */
enum class QuantumPrismSection {
    NEUTRAL,
    FIREWALL,
    CONNECTIONS,
    SECURITY,
    STATISTICS,
    SETTINGS
}

/**
 * Performance rendering intensity for Quantum Prism:
 * - [SUBTLE]: Minimal movement, sparse nodes, soft ambient gradients (recommended default).
 * - [DYNAMIC]: Gentle fluid-wave movement, occasional signal pulses, active connections.
 * - [STATIC]: Fixed procedural background, zero continuous animation loop.
 */
enum class QuantumPrismIntensity {
    SUBTLE,
    DYNAMIC,
    STATIC
}

val LocalQuantumPrismSection = compositionLocalOf { QuantumPrismSection.NEUTRAL }

/**
 * Maps the current NetGate screen state and navigation destination to the appropriate
 * [QuantumPrismSection] personality.
 */
fun resolveQuantumPrismSection(
    destination: AppDestination?,
    isSettingsOpen: Boolean = false,
    isSniDpiSelected: Boolean = false
): QuantumPrismSection = when {
    isSettingsOpen -> QuantumPrismSection.SETTINGS
    isSniDpiSelected -> QuantumPrismSection.SECURITY
    destination == AppDestination.FIREWALL -> QuantumPrismSection.FIREWALL
    destination == AppDestination.WEBSITES -> QuantumPrismSection.SECURITY
    destination == AppDestination.VPN_GUARD ||
        destination == AppDestination.DNS ||
        destination == AppDestination.HOTSPOT -> QuantumPrismSection.CONNECTIONS
    destination == AppDestination.DATA_USAGE ||
        destination == AppDestination.SYSTEM_PERFORMANCE ||
        destination == AppDestination.TOOLS -> QuantumPrismSection.STATISTICS
    else -> QuantumPrismSection.NEUTRAL
}

/**
 * Resolves the performance intensity level based on device capability, reduced-motion, and blur settings.
 */
@Composable
fun resolveQuantumPrismIntensity(
    priority: VisualPerformancePriority = LocalEffectivePerformancePriority.current,
    reducedMotion: Boolean = LocalReducedMotion.current,
    animateMotion: Boolean = LocalBlurEngineConfig.current.animateMotion,
    manualIntensity: QuantumPrismIntensity? = null
): QuantumPrismIntensity {
    if (reducedMotion || !animateMotion) return QuantumPrismIntensity.STATIC
    if (manualIntensity != null) return manualIntensity
    return when (priority) {
        VisualPerformancePriority.BATTERY_EFFICIENCY -> QuantumPrismIntensity.STATIC
        VisualPerformancePriority.VISUAL_QUALITY -> QuantumPrismIntensity.DYNAMIC
        VisualPerformancePriority.BALANCED,
        VisualPerformancePriority.AUTO -> QuantumPrismIntensity.SUBTLE
    }
}

@Immutable
private data class QuantumNodeSeed(
    val id: Int,
    val xNorm: Float,
    val yNorm: Float,
    val radiusDp: Float = 2.4f,
    val isAnchor: Boolean = false,
    val spectralShimmer: Boolean = false
)

@Immutable
private data class QuantumEdgeSeed(
    val from: Int,
    val to: Int,
    val primaryInFirewall: Boolean = true,
    val activeInStats: Boolean = false
)

// 14 sparse perimeter/corner network nodes (avoiding the center where cards sit)
private val staticQuantumNodes = listOf(
    QuantumNodeSeed(id = 0, xNorm = 0.08f, yNorm = 0.10f, radiusDp = 2.4f),
    QuantumNodeSeed(id = 1, xNorm = 0.32f, yNorm = 0.07f, radiusDp = 2.2f),
    QuantumNodeSeed(id = 2, xNorm = 0.68f, yNorm = 0.09f, radiusDp = 2.2f),
    QuantumNodeSeed(id = 3, xNorm = 0.92f, yNorm = 0.12f, radiusDp = 2.8f, spectralShimmer = true),
    QuantumNodeSeed(id = 4, xNorm = 0.06f, yNorm = 0.34f, radiusDp = 2.0f),
    QuantumNodeSeed(id = 5, xNorm = 0.94f, yNorm = 0.36f, radiusDp = 2.2f),
    QuantumNodeSeed(id = 6, xNorm = 0.07f, yNorm = 0.62f, radiusDp = 2.2f),
    QuantumNodeSeed(id = 7, xNorm = 0.93f, yNorm = 0.64f, radiusDp = 2.8f, spectralShimmer = true),
    QuantumNodeSeed(id = 8, xNorm = 0.12f, yNorm = 0.88f, radiusDp = 2.4f),
    QuantumNodeSeed(id = 9, xNorm = 0.36f, yNorm = 0.93f, radiusDp = 2.0f),
    QuantumNodeSeed(id = 10, xNorm = 0.66f, yNorm = 0.91f, radiusDp = 2.2f),
    QuantumNodeSeed(id = 11, xNorm = 0.88f, yNorm = 0.86f, radiusDp = 2.4f),
    QuantumNodeSeed(id = 12, xNorm = 0.22f, yNorm = 0.26f, radiusDp = 2.6f, isAnchor = true),
    QuantumNodeSeed(id = 13, xNorm = 0.78f, yNorm = 0.46f, radiusDp = 2.6f, isAnchor = true, spectralShimmer = true)
)

// Fine edges connecting selected neighboring nodes
private val staticQuantumEdges = listOf(
    QuantumEdgeSeed(from = 0, to = 1),
    QuantumEdgeSeed(from = 1, to = 2),
    QuantumEdgeSeed(from = 2, to = 3),
    QuantumEdgeSeed(from = 0, to = 4),
    QuantumEdgeSeed(from = 4, to = 6),
    QuantumEdgeSeed(from = 6, to = 8),
    QuantumEdgeSeed(from = 3, to = 5),
    QuantumEdgeSeed(from = 5, to = 7),
    QuantumEdgeSeed(from = 7, to = 11),
    QuantumEdgeSeed(from = 8, to = 9),
    QuantumEdgeSeed(from = 9, to = 10),
    QuantumEdgeSeed(from = 10, to = 11),
    QuantumEdgeSeed(from = 1, to = 12, primaryInFirewall = true),
    QuantumEdgeSeed(from = 12, to = 4, primaryInFirewall = true),
    QuantumEdgeSeed(from = 12, to = 6, activeInStats = true),
    QuantumEdgeSeed(from = 2, to = 13, primaryInFirewall = true),
    QuantumEdgeSeed(from = 13, to = 5, activeInStats = true),
    QuantumEdgeSeed(from = 13, to = 7, primaryInFirewall = true),
    QuantumEdgeSeed(from = 6, to = 9, activeInStats = true),
    QuantumEdgeSeed(from = 7, to = 10, activeInStats = true)
)

/**
 * Composable rendering the Quantum Prism Adaptive Network Mesh + Fluid Waves ambient background.
 *
 * Integrates directly with [GlassBackdrop] and adapts gracefully to [section] personality and
 * device [intensity].
 */
@Composable
fun QuantumPrismAmbientBackdrop(
    darkTheme: Boolean,
    modifier: Modifier = Modifier,
    section: QuantumPrismSection = LocalQuantumPrismSection.current,
    intensityOverride: QuantumPrismIntensity? = null,
    animate: Boolean = true,
    userAnimation: BackgroundAnimationStyle = BackgroundAnimationStyle.NONE,
    content: @Composable (BoxScope.() -> Unit)? = null
) {
    val resolvedIntensity = if (!animate) {
        QuantumPrismIntensity.STATIC
    } else {
        resolveQuantumPrismIntensity(manualIntensity = intensityOverride)
    }

    // When an explicit user animation (like snow, circles, rings) is chosen in settings,
    // we tone down the wave motion so the two never compete.
    val hasUserAnimationOverlay = userAnimation != BackgroundAnimationStyle.NONE

    val motionDurationMs = when (resolvedIntensity) {
        QuantumPrismIntensity.STATIC -> 1
        QuantumPrismIntensity.DYNAMIC -> 12_000
        QuantumPrismIntensity.SUBTLE -> if (section == QuantumPrismSection.SETTINGS) 22_000 else 17_000
    }

    val motionState: State<Float> = if (resolvedIntensity == QuantumPrismIntensity.STATIC) {
        remember { mutableFloatStateOf(0.22f) }
    } else {
        rememberLifecycleMotionProgress(
            active = true,
            durationMillis = motionDurationMs,
            initialPhase = 0.22f,
            label = "quantumPrismAmbient"
        )
    }

    // Smooth section-to-section atmospheric transitions (snaps immediately in STATIC mode).
    val transitionSpec = if (resolvedIntensity == QuantumPrismIntensity.STATIC) {
        snap<Float>()
    } else {
        tween<Float>(durationMillis = 480, easing = FastOutSlowInEasing)
    }
    val targetGlowMultiplier = when (section) {
        QuantumPrismSection.SETTINGS -> 0.65f
        QuantumPrismSection.SECURITY -> 1.15f
        QuantumPrismSection.CONNECTIONS -> 1.10f
        else -> 1.0f
    }
    val targetWaveAmpScale = when {
        section == QuantumPrismSection.SETTINGS -> 0.25f
        hasUserAnimationOverlay -> 0.45f
        section == QuantumPrismSection.CONNECTIONS -> 1.25f
        else -> 1.0f
    }
    val targetEdgeBaseAlpha = when {
        section == QuantumPrismSection.SETTINGS -> if (darkTheme) 0.012f else 0.008f
        section == QuantumPrismSection.FIREWALL || section == QuantumPrismSection.SECURITY ->
            if (darkTheme) 0.020f else 0.013f
        else -> if (darkTheme) 0.018f else 0.012f
    }
    val animatedGlowMultiplier by animateFloatAsState(
        targetValue = targetGlowMultiplier,
        animationSpec = transitionSpec,
        label = "qpGlowMultiplier"
    )
    val animatedWaveAmpScale by animateFloatAsState(
        targetValue = targetWaveAmpScale,
        animationSpec = transitionSpec,
        label = "qpWaveAmpScale"
    )
    val animatedEdgeBaseAlpha by animateFloatAsState(
        targetValue = targetEdgeBaseAlpha,
        animationSpec = transitionSpec,
        label = "qpEdgeBaseAlpha"
    )

    Box(
        modifier = modifier
            .testTag("qp_ambient_${section.name}")
            .fillMaxSize()
            .drawWithCache {
                val width = size.width
                val height = size.height
                val maxDim = size.maxDimension.coerceAtLeast(1f)

                val wavePath1 = Path()
                val wavePath2 = Path()
                val nodeCoords = Array(staticQuantumNodes.size) { Offset.Zero }

                onDrawBehind {
                    val phase = motionState.value
                    val t = phase * (2.0 * PI)
                    val sinT = sin(t).toFloat()
                    val cosT = cos(t).toFloat()
                    val sin2T = sin(t * 1.4 + 1.2).toFloat()
                    val cos2T = cos(t * 0.8 + 2.1).toFloat()

                    // 1. Foundation Deep Purple Indigo spectrum background
                    drawRect(color = if (darkTheme) QuantumPrismDarkBg else QuantumPrismLightBg)
                    drawRect(
                        brush = Brush.verticalGradient(
                            colorStops = if (darkTheme) {
                                arrayOf(
                                    0.0f to QuantumPrismDeepIndigo,
                                    0.38f to QuantumPrismPurpleIndigo.copy(alpha = 0.72f),
                                    0.72f to QuantumPrismDeepVioletIndigo.copy(alpha = 0.28f),
                                    1.0f to QuantumPrismDeepIndigo
                                )
                            } else {
                                arrayOf(
                                    0.0f to QuantumPrismLightBg,
                                    0.45f to QuantumPrismLightSurfaceContainer.copy(alpha = 0.45f),
                                    1.0f to QuantumPrismLightBg
                                )
                            },
                            startY = 0f,
                            endY = height
                        )
                    )

                    // 2. Subtle ambient illumination near edges & corners (never behind center text)
                    drawAmbientEdgeGlows(
                        darkTheme = darkTheme,
                        section = section,
                        width = width,
                        height = height,
                        maxDim = maxDim,
                        sinT = sinT,
                        cosT = cosT,
                        sin2T = sin2T,
                        alphaMultiplier = animatedGlowMultiplier
                    )

                    // 3. Fluid Waves (toned down if user animation overlay is active or in SETTINGS)
                    drawFluidWaves(
                        darkTheme = darkTheme,
                        section = section,
                        width = width,
                        height = height,
                        t = t,
                        ampScale = animatedWaveAmpScale,
                        hasUserAnimationOverlay = hasUserAnimationOverlay,
                        wavePath1 = wavePath1,
                        wavePath2 = wavePath2
                    )

                    // 4. Adaptive Network Mesh (nodes and fine connection edges)
                    drawNetworkMesh(
                        darkTheme = darkTheme,
                        section = section,
                        width = width,
                        height = height,
                        phase = phase,
                        sinT = sinT,
                        intensity = resolvedIntensity,
                        edgeBaseAlpha = animatedEdgeBaseAlpha,
                        nodeCoords = nodeCoords
                    )
                }
            }
    ) {
        content?.invoke(this)
    }
}

/**
 * Draws soft, large ambient radial glows along the periphery (top-left, top-right, bottom-right).
 */
private fun DrawScope.drawAmbientEdgeGlows(
    darkTheme: Boolean,
    section: QuantumPrismSection,
    width: Float,
    height: Float,
    maxDim: Float,
    sinT: Float,
    cosT: Float,
    sin2T: Float,
    alphaMultiplier: Float
) {

    val cyanBase = if (darkTheme) QuantumPrismGlacialCyan else QuantumPrismLightCyan
    val violetBase = if (darkTheme) QuantumPrismViolet else QuantumPrismLightViolet
    val blueBase = if (darkTheme) QuantumPrismGlacierBlue else QuantumPrismLightGlacierBlue

    // Upper-center/right Deep Violet Indigo atmospheric wash
    val upperVioletCenter = Offset(
        x = width * (0.76f - 0.03f * cosT),
        y = height * (0.12f + 0.03f * sinT)
    )
    val upperVioletRadius = maxDim * 0.74f
    val upperVioletAlpha = (if (darkTheme) 0.072f else 0.036f) * alphaMultiplier
    drawCircle(
        brush = Brush.radialGradient(
            colorStops = arrayOf(
                0.0f to violetBase.copy(alpha = upperVioletAlpha),
                0.42f to (if (darkTheme) QuantumPrismDeepVioletIndigo else violetBase)
                    .copy(alpha = upperVioletAlpha * (if (darkTheme) 0.85f else 0.36f)),
                0.78f to violetBase.copy(alpha = upperVioletAlpha * 0.10f),
                1.0f to Color.Transparent
            ),
            center = upperVioletCenter,
            radius = upperVioletRadius
        ),
        center = upperVioletCenter,
        radius = upperVioletRadius
    )

    // Top-left restrained Glacial Cyan accent glow
    val cyanCenter = Offset(
        x = width * (0.12f + 0.04f * sinT),
        y = height * (0.08f + 0.03f * cosT)
    )
    val cyanRadius = maxDim * (if (section == QuantumPrismSection.SECURITY) 0.68f else 0.60f)
    val cyanAlpha = (if (darkTheme) 0.034f else 0.020f) * alphaMultiplier
    drawCircle(
        brush = Brush.radialGradient(
            colorStops = arrayOf(
                0.0f to cyanBase.copy(alpha = cyanAlpha),
                0.42f to cyanBase.copy(alpha = cyanAlpha * 0.40f),
                0.78f to cyanBase.copy(alpha = cyanAlpha * 0.07f),
                1.0f to Color.Transparent
            ),
            center = cyanCenter,
            radius = cyanRadius
        ),
        center = cyanCenter,
        radius = cyanRadius
    )

    // Bottom-right Prism Violet reflection glow
    val violetCenter = Offset(
        x = width * (0.86f - 0.04f * cosT),
        y = height * (0.86f - 0.04f * sin2T)
    )
    val violetRadius = maxDim * (if (section == QuantumPrismSection.CONNECTIONS) 0.74f else 0.66f)
    val violetAlpha = (if (darkTheme) 0.062f else 0.030f) * alphaMultiplier
    drawCircle(
        brush = Brush.radialGradient(
            colorStops = arrayOf(
                0.0f to violetBase.copy(alpha = violetAlpha),
                0.40f to violetBase.copy(alpha = violetAlpha * 0.42f),
                0.75f to violetBase.copy(alpha = violetAlpha * 0.07f),
                1.0f to Color.Transparent
            ),
            center = violetCenter,
            radius = violetRadius
        ),
        center = violetCenter,
        radius = violetRadius
    )

    // Mid-right subtle Glacier Blue / Prism Violet depth blend
    val depthBlendColor = lerp(blueBase, violetBase, 0.48f)
    val blueCenter = Offset(
        x = width * (0.86f + 0.03f * sin2T),
        y = height * (0.34f + 0.03f * cosT)
    )
    val blueRadius = maxDim * 0.58f
    val blueAlpha = (if (darkTheme) 0.040f else 0.022f) * alphaMultiplier
    drawCircle(
        brush = Brush.radialGradient(
            colorStops = arrayOf(
                0.0f to depthBlendColor.copy(alpha = blueAlpha),
                0.45f to depthBlendColor.copy(alpha = blueAlpha * 0.36f),
                1.0f to Color.Transparent
            ),
            center = blueCenter,
            radius = blueRadius
        ),
        center = blueCenter,
        radius = blueRadius
    )
}

/**
 * Draws flowing fluid waves across the lower third of the display.
 */
private fun DrawScope.drawFluidWaves(
    darkTheme: Boolean,
    section: QuantumPrismSection,
    width: Float,
    height: Float,
    t: Double,
    ampScale: Float,
    hasUserAnimationOverlay: Boolean,
    wavePath1: Path,
    wavePath2: Path
) {
    val isConnections = section == QuantumPrismSection.CONNECTIONS
    val alphaScale = if (hasUserAnimationOverlay) 0.4f else 1.0f

    val strokeCyan = (if (darkTheme) QuantumPrismGlacialCyan else QuantumPrismLightCyan)
        .copy(alpha = (if (darkTheme) 0.028f else 0.018f) * alphaScale)
    val strokeViolet = (if (darkTheme) QuantumPrismViolet else QuantumPrismLightViolet)
        .copy(alpha = (if (darkTheme) 0.036f else 0.022f) * alphaScale)

    // Wave 1: Flowing cyan wave in the lower third
    wavePath1.reset()
    val baseWaveY1 = height * (if (isConnections) 0.70f else 0.74f)
    val amp1 = (16.dp.toPx() * ampScale)
    val steps = 24
    val stepPx = width / steps

    wavePath1.moveTo(0f, baseWaveY1)
    for (i in 0..steps) {
        val x = i * stepPx
        val normX = i.toFloat() / steps
        val y = baseWaveY1 +
            amp1 * sin(normX * 2.8 * PI + t * 0.85).toFloat() +
            (amp1 * 0.45f) * cos(normX * 4.2 * PI - t * 0.45).toFloat()
        if (i == 0) wavePath1.moveTo(x, y) else wavePath1.lineTo(x, y)
    }

    drawPath(
        path = wavePath1,
        brush = Brush.horizontalGradient(
            colors = listOf(
                strokeCyan.copy(alpha = strokeCyan.alpha * 0.5f),
                strokeCyan,
                strokeViolet,
                strokeCyan.copy(alpha = strokeCyan.alpha * 0.4f)
            )
        ),
        style = Stroke(width = 0.9.dp.toPx())
    )

    // Wave 2: Subordinate glacier blue / violet counter-wave
    wavePath2.reset()
    val baseWaveY2 = height * (if (isConnections) 0.82f else 0.84f)
    val amp2 = (12.dp.toPx() * ampScale)

    wavePath2.moveTo(0f, baseWaveY2)
    for (i in 0..steps) {
        val x = i * stepPx
        val normX = i.toFloat() / steps
        val y = baseWaveY2 +
            amp2 * cos(normX * 3.2 * PI - t * 0.75).toFloat() +
            (amp2 * 0.35f) * sin(normX * 1.8 * PI + t * 0.60).toFloat()
        if (i == 0) wavePath2.moveTo(x, y) else wavePath2.lineTo(x, y)
    }

    drawPath(
        path = wavePath2,
        brush = Brush.horizontalGradient(
            colors = listOf(
                strokeViolet.copy(alpha = strokeViolet.alpha * 0.4f),
                strokeViolet,
                strokeCyan.copy(alpha = strokeCyan.alpha * 0.8f),
                strokeViolet.copy(alpha = strokeViolet.alpha * 0.3f)
            )
        ),
        style = Stroke(width = 0.75.dp.toPx())
    )

    // Wave 3 (upper silk accent): subtle violet-led atmospheric ribbon with cool cyan glint
    if (section != QuantumPrismSection.SETTINGS) {
        val topCyan = (if (darkTheme) QuantumPrismGlacialCyan else QuantumPrismLightCyan)
            .copy(alpha = (if (darkTheme) 0.030f else 0.018f) * alphaScale)
        val topBlue = (if (darkTheme) QuantumPrismGlacierBlue else QuantumPrismLightGlacierBlue)
            .copy(alpha = (if (darkTheme) 0.024f else 0.015f) * alphaScale)
        val topViolet = (if (darkTheme) QuantumPrismViolet else QuantumPrismLightViolet)
            .copy(alpha = (if (darkTheme) 0.046f else 0.024f) * alphaScale)
        val ribbonBrush = Brush.horizontalGradient(
            colors = listOf(Color.Transparent, topViolet, topBlue, topCyan, topViolet, Color.Transparent)
        )
        wavePath1.reset()
        val topBaseY = height * 0.11f
        val topAmp = 14.dp.toPx() * ampScale.coerceAtMost(1.05f)
        for (i in 0..steps) {
            val x = i * stepPx
            val normX = i.toFloat() / steps
            val y = topBaseY -
                topAmp * sin(normX * PI * 1.15 + t * 0.35).toFloat() +
                (topAmp * 0.42f) * cos(normX * 2.4 * PI - t * 0.25).toFloat()
            if (i == 0) wavePath1.moveTo(x, y) else wavePath1.lineTo(x, y)
        }
        drawPath(
            path = wavePath1,
            brush = ribbonBrush,
            style = Stroke(width = 1.8.dp.toPx())
        )
        // Secondary fine companion filament for depth
        wavePath2.reset()
        val topBaseY2 = height * 0.135f
        for (i in 0..steps) {
            val x = i * stepPx
            val normX = i.toFloat() / steps
            val y = topBaseY2 -
                (topAmp * 0.72f) * sin(normX * PI * 1.35 + 0.65 + t * 0.28).toFloat()
            if (i == 0) wavePath2.moveTo(x, y) else wavePath2.lineTo(x, y)
        }
        drawPath(
            path = wavePath2,
            brush = Brush.horizontalGradient(
                colors = listOf(
                    Color.Transparent,
                    topViolet.copy(alpha = topViolet.alpha * 0.50f),
                    topCyan.copy(alpha = topCyan.alpha * 0.45f),
                    Color.Transparent
                )
            ),
            style = Stroke(width = 0.75.dp.toPx())
        )
    }
}

/**
 * Draws the sparse network nodes, edge connections, and section-specific telemetry signals.
 */
private fun DrawScope.drawNetworkMesh(
    darkTheme: Boolean,
    section: QuantumPrismSection,
    width: Float,
    height: Float,
    phase: Float,
    sinT: Float,
    intensity: QuantumPrismIntensity,
    edgeBaseAlpha: Float,
    nodeCoords: Array<Offset>
) {
    val cyan = if (darkTheme) QuantumPrismGlacialCyan else QuantumPrismLightCyan
    val violet = if (darkTheme) QuantumPrismViolet else QuantumPrismLightViolet
    val blue = if (darkTheme) QuantumPrismGlacierBlue else QuantumPrismLightGlacierBlue
    val coolIce = if (darkTheme) QuantumPrismCoolIce else Color.White

    val isFirewall = section == QuantumPrismSection.FIREWALL
    val isSecurity = section == QuantumPrismSection.SECURITY
    val isStats = section == QuantumPrismSection.STATISTICS
    val isSettings = section == QuantumPrismSection.SETTINGS
    val isStatic = intensity == QuantumPrismIntensity.STATIC

    // 1. Update preallocated node coordinates in place (no per-frame list allocations)
    val padPx = 4.dp.toPx()
    val driftPx = 3.5.dp.toPx()
    staticQuantumNodes.forEachIndexed { index, node ->
        val driftX = if (isStatic) 0f else sin(phase * 2 * PI + node.id).toFloat() * driftPx
        val driftY = if (isStatic) 0f else cos(phase * 2 * PI + node.id * 1.3).toFloat() * driftPx
        nodeCoords[index] = Offset(
            x = (width * node.xNorm + driftX).coerceIn(padPx, width - padPx),
            y = (height * node.yNorm + driftY).coerceIn(padPx, height - padPx)
        )
    }

    // 2. Draw fine network connection edges
    for (edge in staticQuantumEdges) {
        val p1 = nodeCoords[edge.from]
        val p2 = nodeCoords[edge.to]

        val alphaMultiplier = when {
            isFirewall && edge.primaryInFirewall -> 1.15f
            isStats && edge.activeInStats -> 1.12f
            else -> 1.0f
        }
        val edgeColor = if (edge.primaryInFirewall) cyan else lerp(blue, violet, 0.55f)

        drawLine(
            color = edgeColor.copy(alpha = (edgeBaseAlpha * alphaMultiplier).coerceIn(0.008f, 0.040f)),
            start = p1,
            end = p2,
            strokeWidth = 0.55.dp.toPx()
        )
    }

    // 3. Draw statistics horizontal data-flow line and moving light signal when non-static
    if (isStats) {
        val flowY = height * 0.48f
        val startX = width * 0.08f
        val endX = width * 0.92f
        drawLine(
            brush = Brush.horizontalGradient(
                colors = listOf(
                    Color.Transparent,
                    cyan.copy(alpha = if (darkTheme) 0.045f else 0.028f),
                    blue.copy(alpha = if (darkTheme) 0.055f else 0.035f),
                    Color.Transparent
                )
            ),
            start = Offset(startX, flowY),
            end = Offset(endX, flowY),
            strokeWidth = 0.7.dp.toPx()
        )
        if (!isStatic) {
            val flowT = (phase * 1.5f) % 1f
            val signalX = startX + (endX - startX) * flowT
            val signalAlpha = if (darkTheme) 0.14f else 0.09f
            drawCircle(
                color = cyan.copy(alpha = signalAlpha * 0.28f),
                radius = 3.6.dp.toPx(),
                center = Offset(signalX, flowY)
            )
            drawCircle(
                color = lerp(cyan, blue, 0.3f).copy(alpha = signalAlpha),
                radius = 1.4.dp.toPx(),
                center = Offset(signalX, flowY)
            )
        }
    }

    // 4. Draw nodes with subtle glow halos and spectral shimmer
    staticQuantumNodes.forEachIndexed { index, node ->
        val center = nodeCoords[index]
        val radiusPx = node.radiusDp.dp.toPx()

        // Subtle ambient halo
        val haloAlpha = when {
            isSettings -> 0.018f
            isSecurity && node.isAnchor -> 0.038f
            else -> 0.026f
        }
        drawCircle(
            color = (if (node.spectralShimmer) violet else cyan).copy(alpha = haloAlpha),
            radius = radiusPx * 1.65f,
            center = center
        )

        // Core node dot
        val coreColor = if (node.spectralShimmer) {
            lerp(violet, coolIce, 0.35f)
        } else {
            cyan
        }
        drawCircle(
            color = coreColor.copy(alpha = if (darkTheme) 0.16f else 0.12f),
            radius = radiusPx * 0.72f,
            center = center
        )

        // Security concentric pulse ring around anchor nodes
        if (isSecurity && node.isAnchor) {
            val ringRadius = radiusPx * (2.6f + (if (isStatic) 0f else (sinT * 0.35f).coerceAtLeast(0f)))
            drawCircle(
                color = cyan.copy(alpha = 0.06f),
                radius = ringRadius,
                center = center,
                style = Stroke(width = 0.65.dp.toPx())
            )
        }
    }

    // 5. Signal pulses along active edges (omitted in STATIC or SETTINGS)
    if (!isStatic && !isSettings) {
        val pulseCount = if (intensity == QuantumPrismIntensity.DYNAMIC) 2 else 1
        for (i in 0 until pulseCount) {
            val edgeIndex = (i * 4 + if (isFirewall) 0 else 6) % staticQuantumEdges.size
            val edge = staticQuantumEdges[edgeIndex]
            val p1 = nodeCoords[edge.from]
            val p2 = nodeCoords[edge.to]

            val pulseT = ((phase * (if (isFirewall) 2.2f else 1.6f) + i * 0.33f) % 1f)
            val pulsePos = Offset(
                x = p1.x + (p2.x - p1.x) * pulseT,
                y = p1.y + (p2.y - p1.y) * pulseT
            )

            val pulseColor = if (i % 2 == 0) cyan else violet
            drawCircle(
                color = pulseColor.copy(alpha = if (darkTheme) 0.12f else 0.08f),
                radius = 1.4.dp.toPx(),
                center = pulsePos
            )
        }
    }
}
