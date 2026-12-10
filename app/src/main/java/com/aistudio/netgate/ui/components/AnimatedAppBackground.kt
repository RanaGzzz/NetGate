package com.aistudio.netgate.ui.components

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.aistudio.netgate.data.model.BackgroundAnimationStyle
import com.aistudio.netgate.ui.theme.LocalBlurEngineConfig
import com.aistudio.netgate.ui.theme.LocalEffectivePerformancePriority
import com.aistudio.netgate.ui.theme.LocalIsDarkTheme
import com.aistudio.netgate.ui.theme.LocalReducedMotion
import com.aistudio.netgate.ui.theme.rememberLifecycleMotionProgress
import com.aistudio.netgate.ui.theme.rememberMotionActive
import java.util.Calendar
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

private class BackgroundClockAccumulator(
    private var initialized: Boolean = false,
    private var lastPhase: Float = 0f,
    private var elapsedSeconds: Float = 1.25f
) {
    fun sample(currentPhase: Float, active: Boolean, speedMultiplier: Float): Float {
        if (!initialized) {
            initialized = true
            lastPhase = currentPhase
            return elapsedSeconds
        }
        if (active) {
            var deltaPhase = currentPhase - lastPhase
            if (deltaPhase < -0.5f) {
                deltaPhase += 1f
            } else if (deltaPhase < 0f) {
                deltaPhase = 0f
            }
            elapsedSeconds += deltaPhase * 10f * speedMultiplier
        }
        lastPhase = currentPhase
        return elapsedSeconds
    }
}

/**
 * Ambient animation painted behind every NetGate screen, above the aurora backdrop and below all
 * content. Uses an unwrapped continuous clock backed by [rememberLifecycleMotionProgress] and scaled
 * by [speedMultiplier], so presets never suffer wrap-around seam jumps and pause cleanly when
 * backgrounded or when reduced-motion / battery mode is active.
 */
@Composable
fun AnimatedAppBackground(
    style: BackgroundAnimationStyle,
    parallaxEnabled: Boolean,
    seasonalEnabled: Boolean,
    modifier: Modifier = Modifier,
    speedMultiplier: Float = 1.0f
) {
    if (style == BackgroundAnimationStyle.NONE) return

    val blurConfig = LocalBlurEngineConfig.current
    val effectivePriority = LocalEffectivePerformancePriority.current
    val reducedMotion = LocalReducedMotion.current
    val motionActive by rememberMotionActive(blurConfig.animateMotion)
    val animateAllowed = motionActive &&
        !reducedMotion &&
        effectivePriority.allowContinuousBackgroundMotion

    // "Random" is resolved once per selection lifetime, not per frame.
    val resolved = remember(style) {
        if (style == BackgroundAnimationStyle.RANDOM) {
            BackgroundAnimationStyle.entries
                .filter { it != BackgroundAnimationStyle.RANDOM && it != BackgroundAnimationStyle.NONE }
                .random()
        } else {
            style
        }
    }

    val safeSpeed = speedMultiplier.coerceIn(0.25f, 2.5f)
    val phase = rememberLifecycleMotionProgress(
        active = animateAllowed,
        durationMillis = 10_000,
        initialPhase = 0.125f,
        label = "appBackground"
    )
    val clockAccumulator = remember { BackgroundClockAccumulator() }

    val parallax = rememberParallaxOffset(enabled = parallaxEnabled && animateAllowed)
    val isDark = LocalIsDarkTheme.current
    val primary = MaterialTheme.colorScheme.primary
    val secondary = seasonalAccent(seasonalEnabled, MaterialTheme.colorScheme.secondary)
    val tertiary = MaterialTheme.colorScheme.tertiary
    val alphaScale = if (isDark) 1f else 0.85f
    val lineWidth = 1.6.dp

    val reusablePath = remember { Path() }
    // Static per-theme collections: keyed on the colours so a theme change rebuilds them.
    val palette = remember(primary, secondary, tertiary) { listOf(primary, secondary, tertiary) }
    val meshOrbs = remember(primary, secondary, tertiary) {
        listOf(
            MeshOrb(primary, 0.24f, 0.22f, 0.34f, 0.27f, 0.58f),
            MeshOrb(secondary, 0.78f, 0.36f, 0.26f, 0.35f, 0.56f),
            MeshOrb(tertiary, 0.32f, 0.76f, 0.31f, 0.23f, 0.58f),
            MeshOrb(primary, 0.74f, 0.80f, 0.24f, 0.30f, 0.48f)
        )
    }
    val lavaBlobs = remember(primary, secondary, tertiary) {
        listOf(
            LavaBlob(primary, 0.24f, 0.15f, 0.065f, 0.85f, 0.24f),
            LavaBlob(secondary, 0.72f, 0.42f, 0.052f, 0.72f, 0.27f),
            LavaBlob(tertiary, 0.46f, 0.72f, 0.078f, 0.94f, 0.22f),
            LavaBlob(primary, 0.80f, 0.88f, 0.058f, 0.68f, 0.20f),
            LavaBlob(secondary, 0.18f, 0.60f, 0.048f, 0.80f, 0.25f),
            LavaBlob(tertiary, 0.56f, 0.25f, 0.070f, 0.88f, 0.19f)
        )
    }
    val particleXs = remember { FloatArray(PARTICLE_COUNT) }
    val particleYs = remember { FloatArray(PARTICLE_COUNT) }
    Canvas(
        modifier = modifier.fillMaxSize()
    ) {
        val t = clockAccumulator.sample(
            currentPhase = phase.value,
            active = animateAllowed,
            speedMultiplier = safeSpeed
        )
        translate(parallax.x.dp.toPx(), parallax.y.dp.toPx()) {
            when (resolved) {
                BackgroundAnimationStyle.CIRCLES -> drawCircles(t, palette, alphaScale, lineWidth.toPx())
                BackgroundAnimationStyle.RINGS -> drawRings(t, primary, secondary, tertiary, alphaScale, lineWidth.toPx())
                BackgroundAnimationStyle.MESH -> drawMesh(t, palette, alphaScale, reusablePath, meshOrbs)
                BackgroundAnimationStyle.SPACE -> drawSpace(t, primary, secondary, tertiary, alphaScale)
                BackgroundAnimationStyle.SHAPES -> drawShapes(t, palette, alphaScale, lineWidth.toPx(), reusablePath)
                BackgroundAnimationStyle.SNOW -> drawSnow(t, primary, secondary, alphaScale)
                BackgroundAnimationStyle.GRID -> drawGrid(t, primary, secondary, alphaScale, lineWidth.toPx())
                BackgroundAnimationStyle.PARTICLES -> drawParticles(t, primary, secondary, alphaScale, lineWidth.toPx(), particleXs, particleYs)
                BackgroundAnimationStyle.LAVA_LAMP -> drawLavaLamp(t, alphaScale, lavaBlobs)
                BackgroundAnimationStyle.NONE, BackgroundAnimationStyle.RANDOM -> Unit
            }
        }
    }
}

/** Device tilt used by the parallax toggle; values are in dp so the draw scope can scale them. */
@Composable
private fun rememberParallaxOffset(enabled: Boolean): Offset {
    var offset by remember { mutableStateOf(Offset.Zero) }
    val context = LocalContext.current
    DisposableEffect(context, enabled) {
        if (!enabled) {
            offset = Offset.Zero
            return@DisposableEffect onDispose { }
        }
        val manager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val sensor = manager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        if (manager == null || sensor == null) {
            return@DisposableEffect onDispose { }
        }
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val maxDp = 11f
                offset = Offset(
                    x = (-event.values[0] / SensorManager.GRAVITY_EARTH * maxDp).coerceIn(-maxDp, maxDp),
                    y = (event.values[1] / SensorManager.GRAVITY_EARTH * maxDp).coerceIn(-maxDp, maxDp)
                )
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        manager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)
        onDispose { manager.unregisterListener(listener) }
    }
    return offset
}

private const val PARTICLE_COUNT = 28

private data class MeshOrb(
    val color: Color,
    val baseX: Float,
    val baseY: Float,
    val freqX: Float,
    val freqY: Float,
    val radius: Float
)

private data class LavaBlob(
    val color: Color,
    val baseX: Float,
    val startY: Float,
    val riseSpeed: Float,
    val wobbleFreq: Float,
    val radiusScale: Float
)

private fun DrawScope.drawCircles(
    t: Float,
    palette: List<Color>,
    alphaScale: Float,
    strokeWidth: Float
) {
    repeat(10) { index ->
        val seed = index * 1.37f
        val freqX = 0.22f + (index % 3) * 0.08f
        val freqY = 0.18f + ((index + 1) % 3) * 0.07f
        val x = size.width * (0.10f + 0.80f * (0.5f + 0.5f * sin(t * freqX + seed)))
        val y = size.height * (0.10f + 0.80f * (0.5f + 0.5f * cos(t * freqY + seed * 0.8f)))
        val breath = 0.5f + 0.5f * sin(t * 0.9f + index)
        val radius = size.minDimension * (0.045f + (index % 4) * 0.024f + 0.022f * breath)
        val color = palette[index % palette.size]
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    color.copy(alpha = 0.28f * alphaScale),
                    color.copy(alpha = 0.12f * alphaScale),
                    Color.Transparent
                ),
                center = Offset(x, y),
                radius = radius * 1.15f
            ),
            radius = radius * 1.15f,
            center = Offset(x, y)
        )
        drawCircle(
            color = color.copy(alpha = (0.28f + 0.14f * breath) * alphaScale),
            radius = radius * 1.15f,
            center = Offset(x, y),
            style = Stroke(width = strokeWidth)
        )
    }
}

private fun DrawScope.drawRings(
    t: Float,
    primary: Color,
    secondary: Color,
    tertiary: Color,
    alphaScale: Float,
    strokeWidth: Float
) {
    val centerA = Offset(
        x = size.width * (0.50f + 0.20f * sin(t * 0.28f)),
        y = size.height * (0.38f + 0.14f * cos(t * 0.22f))
    )
    val centerB = Offset(
        x = size.width * (0.48f - 0.18f * cos(t * 0.21f)),
        y = size.height * (0.68f + 0.12f * sin(t * 0.26f))
    )

    val ringCount = 5
    repeat(ringCount) { index ->
        val progress = ((t * 0.24f + index.toFloat() / ringCount) % 1f)
        val envelope = sin(PI * progress).toFloat().coerceIn(0f, 1f)
        val radius = size.minDimension * (0.08f + progress * 0.56f)
        val color = if (index % 2 == 0) primary else secondary
        drawCircle(
            color = color.copy(alpha = 0.44f * envelope * alphaScale),
            radius = radius,
            center = centerA,
            style = Stroke(width = strokeWidth * (0.9f + (1f - progress) * 0.8f))
        )
    }
    repeat(4) { index ->
        val progress = ((t * 0.20f + index.toFloat() / 4f + 0.35f) % 1f)
        val envelope = sin(PI * progress).toFloat().coerceIn(0f, 1f)
        val radius = size.minDimension * (0.06f + progress * 0.46f)
        drawCircle(
            color = tertiary.copy(alpha = 0.36f * envelope * alphaScale),
            radius = radius,
            center = centerB,
            style = Stroke(width = strokeWidth)
        )
    }

    drawCircle(
        color = primary.copy(alpha = 0.30f * alphaScale),
        radius = size.minDimension * 0.032f,
        center = centerA
    )
    drawCircle(
        color = secondary.copy(alpha = 0.24f * alphaScale),
        radius = size.minDimension * 0.026f,
        center = centerB
    )
}

private fun DrawScope.drawMesh(
    t: Float,
    ribbonColors: List<Color>,
    alphaScale: Float,
    path: Path,
    orbs: List<MeshOrb>
) {
    orbs.forEachIndexed { index, orb ->
        val px = size.width * (orb.baseX + 0.16f * sin(t * orb.freqX + index * 1.4f))
        val py = size.height * (orb.baseY + 0.14f * cos(t * orb.freqY + index * 1.1f))
        val radius = size.minDimension * orb.radius
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    orb.color.copy(alpha = 0.34f * alphaScale),
                    orb.color.copy(alpha = 0.14f * alphaScale),
                    Color.Transparent
                ),
                center = Offset(px, py),
                radius = radius
            ),
            radius = radius,
            center = Offset(px, py)
        )
    }

    // Flowing mesh wave ribbons spanning full screen width so color interference visibly undulates.
    repeat(3) { band ->
        val bandY = size.height * (0.28f + band * 0.24f)
        val amplitude = size.height * 0.075f
        path.reset()
        val steps = 16
        for (step in 0..steps) {
            val fraction = step / steps.toFloat()
            val x = fraction * size.width
            val wave1 = sin(fraction * 2.4f * PI.toFloat() + t * (0.65f + band * 0.18f) + band * 1.7f)
            val wave2 = cos(fraction * 1.5f * PI.toFloat() - t * 0.48f + band)
            val y = bandY + amplitude * (wave1 * 0.65f + wave2 * 0.35f)
            if (step == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(
            path = path,
            brush = Brush.horizontalGradient(
                colors = listOf(
                    Color.Transparent,
                    ribbonColors[band].copy(alpha = 0.36f * alphaScale),
                    ribbonColors[(band + 1) % ribbonColors.size].copy(alpha = 0.36f * alphaScale),
                    Color.Transparent
                )
            ),
            style = Stroke(width = 3.2.dp.toPx(), cap = StrokeCap.Round)
        )
    }
}

private val spaceStarBaseX = FloatArray(85).also { arr ->
    val r = Random(2026)
    for (i in arr.indices) arr[i] = r.nextFloat()
}
private val spaceStarBaseY = FloatArray(85).also { arr ->
    val r = Random(2027)
    for (i in arr.indices) arr[i] = r.nextFloat()
}

private fun DrawScope.drawSpace(
    t: Float,
    primary: Color,
    secondary: Color,
    tertiary: Color,
    alphaScale: Float
) {
    repeat(85) { index ->
        val baseX = spaceStarBaseX[index]
        val baseY = spaceStarBaseY[index]
        val depth = 0.35f + (index % 4) * 0.25f
        // Continuous diagonal starfield drift with clean wrap-around (no jump).
        val normX = (baseX - t * 0.022f * depth).mod(1f)
        val normY = (baseY + t * 0.030f * depth).mod(1f)
        val x = normX * size.width
        val y = normY * size.height
        val twinkle = 0.28f + 0.72f * (0.5f + 0.5f * sin(t * (2.2f + (index % 3) * 0.8f) + index * 1.9f))
        val radius = (0.9f + (index % 4) * 0.65f).dp.toPx()
        val starColor = when {
            index % 7 == 0 -> tertiary
            index % 3 == 0 -> secondary
            else -> primary
        }
        drawCircle(
            color = starColor.copy(alpha = 0.75f * twinkle * alphaScale),
            radius = radius,
            center = Offset(x, y)
        )
        if (index % 13 == 0) {
            val sparkle = (4.5f + 2.5f * twinkle).dp.toPx()
            val flareColor = starColor.copy(alpha = 0.50f * twinkle * alphaScale)
            drawLine(
                color = flareColor,
                start = Offset(x - sparkle, y),
                end = Offset(x + sparkle, y),
                strokeWidth = 1.2.dp.toPx(),
                cap = StrokeCap.Round
            )
            drawLine(
                color = flareColor,
                start = Offset(x, y - sparkle),
                end = Offset(x, y + sparkle),
                strokeWidth = 1.2.dp.toPx(),
                cap = StrokeCap.Round
            )
        }
    }

    // Smooth periodic shooting star meteor streaks across the sky.
    repeat(2) { meteorIndex ->
        val cycle = ((t * 0.32f + meteorIndex * 0.5f) % 1f)
        if (cycle < 0.38f) {
            val p = cycle / 0.38f
            val alpha = sin(PI * p).toFloat() * 0.70f * alphaScale
            val startX = size.width * (0.25f + meteorIndex * 0.45f + p * 0.48f)
            val startY = size.height * (0.10f + meteorIndex * 0.28f + p * 0.26f)
            val tailLen = size.minDimension * 0.16f
            val tailEnd = Offset(startX - tailLen, startY - tailLen * 0.54f)
            drawLine(
                brush = Brush.linearGradient(
                    colors = listOf(Color.Transparent, secondary.copy(alpha = alpha)),
                    start = tailEnd,
                    end = Offset(startX, startY)
                ),
                start = tailEnd,
                end = Offset(startX, startY),
                strokeWidth = 2.dp.toPx(),
                cap = StrokeCap.Round
            )
            drawCircle(
                color = Color.White.copy(alpha = alpha),
                radius = 2.2.dp.toPx(),
                center = Offset(startX, startY)
            )
        }
    }
}

private fun DrawScope.drawShapes(
    t: Float,
    colors: List<Color>,
    alphaScale: Float,
    strokeWidth: Float,
    path: Path
) {
    val twoPi = (2.0 * PI).toFloat()
    val count = 9
    repeat(count) { index ->
        val sides = 3 + (index % 4)
        val radius = size.minDimension * (0.055f + (index % 3) * 0.025f)
        val col = index % 3
        val row = index / 3
        val baseX = 0.18f + col * 0.32f + (row % 2) * 0.06f
        val baseY = (0.16f + row * 0.30f - t * (0.032f + (index % 3) * 0.012f)).mod(1.16f) - 0.08f
        val cx = size.width * (baseX + 0.07f * cos(t * 0.55f + index * 1.1f))
        val cy = size.height * baseY
        path.reset()
        repeat(sides) { corner ->
            val angle = twoPi * corner / sides - (PI / 2).toFloat()
            val px = cx + radius * cos(angle)
            val py = cy + radius * sin(angle)
            if (corner == 0) path.moveTo(px, py) else path.lineTo(px, py)
        }
        path.close()
        val color = colors[index % colors.size]
        rotate(
            degrees = t * (28f + (index % 3) * 14f) * (if (index % 2 == 0) 1f else -1f),
            pivot = Offset(cx, cy)
        ) {
            drawPath(
                path = path,
                color = color.copy(alpha = 0.13f * alphaScale)
            )
            drawPath(
                path = path,
                color = color.copy(alpha = 0.44f * alphaScale),
                style = Stroke(width = strokeWidth)
            )
        }
    }
}

private val snowBaseX = FloatArray(75)
private val snowBaseY = FloatArray(75)
private val snowDepth = FloatArray(75)
private val initSnowSeeds = run {
    val r = Random(1201)
    for (i in 0 until 75) {
        snowBaseX[i] = r.nextFloat()
        snowBaseY[i] = r.nextFloat()
        snowDepth[i] = 0.4f + r.nextFloat() * 0.8f
    }
}

private fun DrawScope.drawSnow(
    t: Float,
    primary: Color,
    secondary: Color,
    alphaScale: Float
) {
    repeat(75) { index ->
        val startX = snowBaseX[index]
        val startY = snowBaseY[index]
        val depth = snowDepth[index]
        // Full viewport fall in ~5-12 seconds at 1.0x speed, smoothly wrapping top/bottom.
        val fallSpeed = 0.08f + depth * 0.11f
        val normY = (startY + t * fallSpeed).mod(1.08f) - 0.04f
        val sway = 0.035f * depth * sin(t * (1.2f + (index % 3) * 0.35f) + index * 0.9f)
        val x = ((startX + sway).mod(1f)) * size.width
        val y = normY * size.height
        val radius = (1.3f + depth * 1.6f).dp.toPx()
        val color = if (index % 5 == 0) secondary else primary
        drawCircle(
            color = color.copy(alpha = (0.22f + 0.14f * depth) * alphaScale),
            radius = radius * 1.9f,
            center = Offset(x, y)
        )
        drawCircle(
            color = Color.White.copy(alpha = (0.40f + 0.25f * depth) * alphaScale),
            radius = radius,
            center = Offset(x, y)
        )
    }
}

private fun DrawScope.drawGrid(
    t: Float,
    primary: Color,
    secondary: Color,
    alphaScale: Float,
    strokeWidth: Float
) {
    val spacing = 34.dp.toPx()
    val columns = (size.width / spacing).toInt().coerceAtLeast(1) + 1
    val rows = (size.height / spacing).toInt().coerceAtLeast(1) + 1
    val center = Offset(size.width / 2f, size.height / 2f)

    // Subtle cyber grid lines so the lattice reads clearly at a glance.
    for (column in 0 until columns) {
        val x = column * spacing
        drawLine(
            color = primary.copy(alpha = 0.085f * alphaScale),
            start = Offset(x, 0f),
            end = Offset(x, size.height),
            strokeWidth = strokeWidth * 0.45f
        )
    }
    for (row in 0 until rows) {
        val y = row * spacing
        drawLine(
            color = primary.copy(alpha = 0.085f * alphaScale),
            start = Offset(0f, y),
            end = Offset(size.width, y),
            strokeWidth = strokeWidth * 0.45f
        )
    }

    for (column in 0 until columns) {
        for (row in 0 until rows) {
            val x = column * spacing
            val y = row * spacing
            val distance = hypot(x - center.x, y - center.y) / size.minDimension.coerceAtLeast(1f)
            val radialPulse = 0.5f + 0.5f * sin(t * 2.4f - distance * 9.5f)
            val scanWave = 0.5f + 0.5f * sin(t * 1.6f - (x / size.width.coerceAtLeast(1f) + y / size.height.coerceAtLeast(1f)) * 4.5f)
            val pulse = (radialPulse * 0.65f + scanWave * 0.35f).pow(1.4f)
            val dotColor = if (pulse > 0.68f) secondary else primary
            drawCircle(
                color = dotColor.copy(alpha = (0.14f + 0.46f * pulse) * alphaScale),
                radius = (1.3f + 2.1f * pulse).dp.toPx(),
                center = Offset(x, y)
            )
        }
    }
}

private val particleBaseX = FloatArray(28)
private val particleBaseY = FloatArray(28)
private val initParticleSeeds = run {
    val r = Random(4049)
    for (i in 0 until 28) {
        particleBaseX[i] = r.nextFloat()
        particleBaseY[i] = r.nextFloat()
    }
}

private fun DrawScope.drawParticles(
    t: Float,
    primary: Color,
    secondary: Color,
    alphaScale: Float,
    strokeWidth: Float,
    xs: FloatArray,
    ys: FloatArray
) {
    for (index in xs.indices) {
        val baseX = particleBaseX[index]
        val baseY = particleBaseY[index]
        val fx = 0.42f + (index % 4) * 0.14f
        val fy = 0.36f + ((index + 2) % 4) * 0.12f
        xs[index] = size.width * ((baseX + 0.075f * sin(t * fx + index * 0.9f)).coerceIn(0.02f, 0.98f))
        ys[index] = size.height * ((baseY + 0.065f * cos(t * fy + index * 1.3f)).coerceIn(0.02f, 0.98f))
    }
    for (index in xs.indices) {
        val point = Offset(xs[index], ys[index])
        val color = if (index % 3 == 0) secondary else primary
        drawCircle(
            color = color.copy(alpha = 0.22f * alphaScale),
            radius = 4.2.dp.toPx(),
            center = point
        )
        drawCircle(
            color = color.copy(alpha = 0.68f * alphaScale),
            radius = 2.1.dp.toPx(),
            center = point
        )
    }
    val maxDistance = size.minDimension * 0.19f
    for (first in xs.indices) {
        for (second in first + 1 until xs.size) {
            val dx = xs[first] - xs[second]
            val dy = ys[first] - ys[second]
            val distance = hypot(dx, dy)
            if (distance < maxDistance) {
                drawLine(
                    color = primary.copy(alpha = 0.28f * (1f - distance / maxDistance) * alphaScale),
                    start = Offset(xs[first], ys[first]),
                    end = Offset(xs[second], ys[second]),
                    strokeWidth = strokeWidth * 0.65f
                )
            }
        }
    }
}

private fun DrawScope.drawLavaLamp(
    t: Float,
    alphaScale: Float,
    blobs: List<LavaBlob>
) {
    blobs.forEachIndexed { index, blob ->
        val normY = 1.24f - ((blob.startY + t * blob.riseSpeed).mod(1.48f))
        val x = size.width * (blob.baseX + 0.085f * sin(t * blob.wobbleFreq + index * 1.7f))
        val y = size.height * normY
        val radius = size.minDimension * (blob.radiusScale + 0.045f * sin(t * 0.9f + index))
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    blob.color.copy(alpha = 0.44f * alphaScale),
                    blob.color.copy(alpha = 0.22f * alphaScale),
                    Color.Transparent
                ),
                center = Offset(x, y),
                radius = radius
            ),
            radius = radius,
            center = Offset(x, y)
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.18f * alphaScale),
                    Color.Transparent
                ),
                center = Offset(x - radius * 0.22f, y - radius * 0.22f),
                radius = radius * 0.48f
            ),
            radius = radius * 0.48f,
            center = Offset(x - radius * 0.22f, y - radius * 0.22f)
        )
    }
}

/** Seasonal tint applied to the animation when the toggle is on: spring, summer, autumn, winter. */
@Composable
private fun seasonalAccent(enabled: Boolean, fallback: Color): Color {
    if (!enabled) return fallback
    return remember {
        when (Calendar.getInstance().get(Calendar.MONTH)) {
            Calendar.DECEMBER, Calendar.JANUARY, Calendar.FEBRUARY -> Color(0xFF7DD3FC)
            Calendar.MARCH, Calendar.APRIL, Calendar.MAY -> Color(0xFF86EFAC)
            Calendar.JUNE, Calendar.JULY, Calendar.AUGUST -> Color(0xFFFDE68A)
            else -> Color(0xFFFDBA74)
        }
    }
}
