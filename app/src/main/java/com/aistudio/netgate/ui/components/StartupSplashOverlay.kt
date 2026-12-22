package com.aistudio.netgate.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aistudio.netgate.BuildConfig
import com.aistudio.netgate.ui.theme.LocalEffectivePerformancePriority
import com.aistudio.netgate.ui.theme.LocalIsDarkTheme
import com.aistudio.netgate.ui.theme.LocalReducedMotion
import com.aistudio.netgate.ui.theme.MotionTokens
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private data class TelemetryCheckSpec(
    val id: String,
    val title: String
)

private val StartupTelemetryChecks = listOf(
    TelemetryCheckSpec(id = "firewall", title = "Firewall Rules"),
    TelemetryCheckSpec(id = "dns", title = "DNS Resolver"),
    TelemetryCheckSpec(id = "monitor", title = "Traffic Monitor")
)

/**
 * Combined Packet Mesh Gate + Tactical Telemetry HUD startup splash.
 * Follows the active NetGate theme style and Material You dynamic ColorScheme tokens.
 */
@Composable
fun StartupSplashOverlay(
    isFirewallActive: Boolean,
    onDismissed: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = LocalIsDarkTheme.current
    val effectivePriority = LocalEffectivePerformancePriority.current
    val reducedMotion = LocalReducedMotion.current

    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val tertiary = MaterialTheme.colorScheme.tertiary
    val onPrimary = MaterialTheme.colorScheme.onPrimary
    val primaryContainer = MaterialTheme.colorScheme.primaryContainer
    val onPrimaryContainer = MaterialTheme.colorScheme.onPrimaryContainer
    val backgroundColor = MaterialTheme.colorScheme.background
    val surfaceContainerHigh = MaterialTheme.colorScheme.surfaceContainerHigh
    val surfaceContainerHighest = MaterialTheme.colorScheme.surfaceContainerHighest
    val onSurface = MaterialTheme.colorScheme.onSurface
    val onSurfaceVariant = MaterialTheme.colorScheme.onSurfaceVariant
    val outlineVariant = MaterialTheme.colorScheme.outlineVariant

    val emblemScale = remember { Animatable(if (reducedMotion) 1f else 0.42f) }
    val emblemAlpha = remember { Animatable(if (reducedMotion) 1f else 0f) }
    val pulseProgress = remember { Animatable(if (reducedMotion) 1f else 0f) }
    val sweepAngle = remember { Animatable(0f) }
    val textProgress = remember { Animatable(if (reducedMotion) 1f else 0f) }
    val barProgress = remember { Animatable(if (reducedMotion) 1f else 0.06f) }
    val overlayAlpha = remember { Animatable(1f) }
    val overlayScale = remember { Animatable(1f) }

    // 0: Initializing Mesh Engine -> 1: Firewall armed -> 2: DNS armed -> 3: All telemetry ready
    var bootStage by remember { mutableIntStateOf(if (reducedMotion) 3 else 0) }
    var isExiting by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    val triggerExit: () -> Unit = remember(reducedMotion, effectivePriority) {
        {
            if (!isExiting) {
                isExiting = true
                if (reducedMotion) {
                    onDismissed()
                } else {
                    val exitMs = MotionTokens.screenDurationMillis(effectivePriority, false)
                    scope.launch {
                        launch {
                            overlayScale.animateTo(
                                targetValue = 1.035f,
                                animationSpec = tween(durationMillis = exitMs, easing = FastOutSlowInEasing)
                            )
                        }
                        overlayAlpha.animateTo(
                            targetValue = 0f,
                            animationSpec = tween(durationMillis = exitMs, easing = FastOutSlowInEasing)
                        )
                        onDismissed()
                    }
                }
            }
        }
    }

    LaunchedEffect(reducedMotion) {
        if (reducedMotion) {
            delay(240L)
            triggerExit()
            return@LaunchedEffect
        }
        launch {
            emblemAlpha.animateTo(1f, tween(durationMillis = 320))
        }
        launch {
            emblemScale.animateTo(
                targetValue = 1f,
                animationSpec = MotionTokens.emphasisSpring(
                    priority = effectivePriority,
                    damping = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessLow,
                    isReducedMotion = false
                )
            )
        }
        launch {
            pulseProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 1550, easing = FastOutSlowInEasing)
            )
        }
        launch {
            sweepAngle.animateTo(
                targetValue = 540f,
                animationSpec = tween(durationMillis = 2250, easing = LinearEasing)
            )
        }
        launch {
            delay(180L)
            textProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 480, easing = FastOutSlowInEasing)
            )
        }
        launch {
            delay(200L)
            barProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 1920, easing = FastOutSlowInEasing)
            )
        }

        // Deliberately slightly longer startup cadence (~2.22s hold + exit transition)
        // so the Packet Mesh + Radar sweep and 3 telemetry rows resolve cleanly.
        delay(520L)
        bootStage = 1
        delay(560L)
        bootStage = 2
        delay(560L)
        bootStage = 3
        delay(580L)
        triggerExit()
    }

    val statusText = when (bootStage) {
        0 -> "Initializing Mesh Engine…"
        1 -> "Arming Firewall Rules…"
        2 -> "Syncing DNS & Traffic Monitor…"
        else -> if (isFirewallActive) "NetGate Shield Active" else "NetGate Shield Ready"
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer {
                alpha = overlayAlpha.value
                scaleX = overlayScale.value
                scaleY = overlayScale.value
            }
            .background(backgroundColor)
            .testTag("startup_splash_overlay")
    ) {
        val compactHeight = maxHeight < 640.dp
        val radarSize = if (compactHeight) 148.dp else 212.dp
        val medallionSize = if (compactHeight) 70.dp else 94.dp

        Box(
            modifier = Modifier
                .matchParentSize()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = triggerExit
                )
        )

        // Combined Backdrop: Technical coordinate grid + corner Packet Mesh constellation + theme radial aura
        Canvas(modifier = Modifier.fillMaxSize()) {
            val reveal = emblemAlpha.value
            val secondaryReveal = textProgress.value

            // 1. Subtle radial theme aura (adapts automatically to active theme & Material You colors)
            val auraScale = 0.76f + 0.24f * reveal
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        primary.copy(alpha = (if (isDark) 0.34f else 0.22f) * reveal),
                        Color.Transparent
                    ),
                    center = Offset(size.width * 0.5f, size.height * 0.42f),
                    radius = size.minDimension * 0.72f * auraScale
                ),
                radius = size.minDimension * 0.72f * auraScale,
                center = Offset(size.width * 0.5f, size.height * 0.42f)
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        secondary.copy(alpha = (if (isDark) 0.22f else 0.14f) * secondaryReveal),
                        Color.Transparent
                    ),
                    center = Offset(size.width * 0.16f, size.height * 0.20f),
                    radius = size.maxDimension * 0.45f
                ),
                radius = size.maxDimension * 0.45f,
                center = Offset(size.width * 0.16f, size.height * 0.20f)
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        tertiary.copy(alpha = (if (isDark) 0.18f else 0.12f) * secondaryReveal),
                        Color.Transparent
                    ),
                    center = Offset(size.width * 0.86f, size.height * 0.82f),
                    radius = size.maxDimension * 0.44f
                ),
                radius = size.maxDimension * 0.44f,
                center = Offset(size.width * 0.86f, size.height * 0.82f)
            )

            // 2. Ultra-faint tactical coordinate grid (Concept 3)
            drawCoordinateGrid(
                color = outlineVariant.copy(alpha = (if (isDark) 0.18f else 0.26f) * reveal),
                stepPx = 42.dp.toPx()
            )

            // 3. Geometric Packet Mesh wireframe constellation along outer corners (Concept 1)
            drawPacketMeshConstellation(
                primary = primary,
                secondary = secondary,
                alphaFactor = (if (isDark) 0.30f else 0.24f) * secondaryReveal
            )
        }

        // Top Bar: Version pill (left) + Accessible 48dp Skip button (right)
        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 18.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            FrostedSurface(
                shape = RoundedCornerShape(50),
                tintColor = surfaceContainerHigh.copy(alpha = if (isDark) 0.65f else 0.82f),
                borderAccent = primary.copy(alpha = 0.40f),
                modifier = Modifier.testTag("startup_version_badge")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(primary)
                    )
                    Text(
                        text = "NETGATE v${BuildConfig.VERSION_NAME}",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.9.sp
                        ),
                        color = primary
                    )
                }
            }

            TextButton(
                onClick = triggerExit,
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("startup_skip_button")
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = surfaceContainerHigh.copy(alpha = if (isDark) 0.55f else 0.78f),
                    border = BorderStroke(1.dp, outlineVariant.copy(alpha = 0.45f))
                ) {
                    Text(
                        text = "Skip",
                        style = MaterialTheme.typography.labelLarge,
                        color = onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                    )
                }
            }
        }

        // Main Centered Stack: Radar + Shield Medallion, Title, and Boot Telemetry Card
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = if (compactHeight) 48.dp else 16.dp)
                .statusBarsPadding()
                .navigationBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(if (compactHeight) 8.dp else 16.dp)
        ) {
            // Centerpiece: Precision Degree Radar Dial + Sonar Pulses + NetGate Shield Squircle
            Box(
                modifier = Modifier
                    .size(radarSize)
                    .semantics { contentDescription = "NetGate animated security shield emblem" },
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val maxRadius = size.minDimension / 2f
                    val ring1Fraction = pulseProgress.value
                    val ring2Fraction = ((pulseProgress.value - 0.22f) / 0.78f).coerceIn(0f, 1f)

                    // Outer degree-tick tactical compass ring (Concept 3)
                    val dialRadius = maxRadius * 0.93f
                    val minorTickLen = 4.dp.toPx()
                    val majorTickLen = 8.dp.toPx()
                    drawCircle(
                        color = outlineVariant.copy(alpha = 0.34f * emblemAlpha.value),
                        radius = dialRadius - majorTickLen * 0.5f,
                        style = Stroke(width = 1.dp.toPx())
                    )
                    for (deg in 0 until 360 step 5) {
                        val isMajor = deg % 30 == 0
                        val len = if (isMajor) majorTickLen else minorTickLen
                        val rad = (deg - 90) * (PI / 180.0)
                        val cosA = cos(rad).toFloat()
                        val sinA = sin(rad).toFloat()
                        val startR = dialRadius - len
                        val endR = dialRadius
                        val tickColor = if (isMajor) {
                            primary.copy(alpha = 0.62f * emblemAlpha.value)
                        } else {
                            onSurfaceVariant.copy(alpha = 0.30f * emblemAlpha.value)
                        }
                        drawLine(
                            color = tickColor,
                            start = Offset(center.x + startR * cosA, center.y + startR * sinA),
                            end = Offset(center.x + endR * cosA, center.y + endR * sinA),
                            strokeWidth = if (isMajor) 1.5.dp.toPx() else 0.9.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                    }

                    // Sonar pulse rings (Concept 1)
                    if (ring1Fraction > 0f) {
                        val r1 = maxRadius * (0.46f + 0.48f * ring1Fraction)
                        drawCircle(
                            color = primary.copy(alpha = (1f - ring1Fraction) * 0.46f),
                            radius = r1,
                            style = Stroke(width = 2.dp.toPx())
                        )
                    }
                    if (ring2Fraction > 0f) {
                        val r2 = maxRadius * (0.46f + 0.40f * ring2Fraction)
                        drawCircle(
                            color = secondary.copy(alpha = (1f - ring2Fraction) * 0.36f),
                            radius = r2,
                            style = Stroke(width = 1.6.dp.toPx())
                        )
                    }

                    // Radar sweep beam + glowing dual telemetry arc
                    val innerRingRadius = maxRadius * 0.68f
                    val arcInset = maxRadius - innerRingRadius
                    val arcSize = Size(innerRingRadius * 2f, innerRingRadius * 2f)
                    val arcAlpha = emblemAlpha.value * 0.92f
                    val sweepStart = sweepAngle.value - 90f

                    // Soft trailing scan wedge
                    drawArc(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                primary.copy(alpha = 0.16f * emblemAlpha.value),
                                secondary.copy(alpha = 0.04f * emblemAlpha.value),
                                Color.Transparent
                            ),
                            center = center,
                            radius = dialRadius
                        ),
                        startAngle = sweepStart + 80f,
                        sweepAngle = 70f,
                        useCenter = true,
                        topLeft = Offset(center.x - dialRadius, center.y - dialRadius),
                        size = Size(dialRadius * 2f, dialRadius * 2f)
                    )

                    // Leading scan ray
                    val rayRad = ((sweepStart + 150f) * PI / 180.0)
                    drawLine(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                primary.copy(alpha = 0.08f * emblemAlpha.value),
                                primary.copy(alpha = 0.72f * emblemAlpha.value)
                            ),
                            start = center,
                            end = Offset(
                                center.x + dialRadius * cos(rayRad).toFloat(),
                                center.y + dialRadius * sin(rayRad).toFloat()
                            )
                        ),
                        start = center,
                        end = Offset(
                            center.x + dialRadius * cos(rayRad).toFloat(),
                            center.y + dialRadius * sin(rayRad).toFloat()
                        ),
                        strokeWidth = 1.6.dp.toPx(),
                        cap = StrokeCap.Round
                    )

                    // Primary sweeping arc
                    drawArc(
                        brush = Brush.sweepGradient(
                            colors = listOf(
                                Color.Transparent,
                                secondary.copy(alpha = arcAlpha * 0.72f),
                                primary.copy(alpha = arcAlpha)
                            )
                        ),
                        startAngle = sweepStart,
                        sweepAngle = 155f,
                        useCenter = false,
                        topLeft = Offset(arcInset, arcInset),
                        size = arcSize,
                        style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                    )
                }

                // Signature NetGate Squircle Medallion with custom faceted shield + verified check
                FrostedSurface(
                    shape = RoundedCornerShape(26.dp),
                    tintColor = surfaceContainerHigh.copy(alpha = if (isDark) 0.78f else 0.90f),
                    borderAccent = primary,
                    glowAccent = primary,
                    elevation = 10.dp,
                    modifier = Modifier
                        .size(medallionSize)
                        .graphicsLayer {
                            scaleX = emblemScale.value
                            scaleY = emblemScale.value
                            alpha = emblemAlpha.value
                        }
                ) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(14.dp)
                    ) {
                        drawNetGateBrandShield(
                            primary = primary,
                            secondary = secondary,
                            badgeFill = primaryContainer,
                            badgeInk = onPrimaryContainer,
                            squircleSurface = surfaceContainerHigh,
                            isDark = isDark
                        )
                    }
                }
            }

            // Brand Wordmark & Subtitle
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.graphicsLayer {
                    alpha = textProgress.value
                    translationY = (1f - textProgress.value) * 18.dp.toPx()
                }
            ) {
                Text(
                    text = "NetGate",
                    style = MaterialTheme.typography.displaySmall.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.5).sp
                    ),
                    color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Per-App Firewall • DNS & Ad Shield",
                    style = MaterialTheme.typography.bodyMedium,
                    color = onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }

            // Telemetry Boot Checklist + Glowing Progress Beam Card (Concept 3 + Concept 1)
            FrostedSurface(
                shape = RoundedCornerShape(20.dp),
                tintColor = surfaceContainerHigh.copy(alpha = if (isDark) 0.66f else 0.84f),
                borderAccent = primary.copy(alpha = 0.36f),
                glowAccent = secondary.copy(alpha = 0.25f),
                modifier = Modifier
                    .widthIn(max = 316.dp)
                    .fillMaxWidth()
                    .graphicsLayer {
                        alpha = textProgress.value
                        translationY = (1f - textProgress.value) * 16.dp.toPx()
                    }
                    .testTag("startup_telemetry_card")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    StartupTelemetryChecks.forEachIndexed { index, check ->
                        val isDone = bootStage > index
                        val isCurrent = bootStage == index
                        TelemetryBootRow(
                            check = check,
                            isDone = isDone,
                            isActive = isCurrent,
                            primary = primary,
                            secondary = secondary,
                            onPrimary = onPrimary,
                            primaryContainer = primaryContainer,
                            onSurface = onSurface,
                            onSurfaceVariant = onSurfaceVariant,
                            outlineVariant = outlineVariant
                        )
                        if (index < StartupTelemetryChecks.lastIndex) {
                            HorizontalDivider(
                                color = outlineVariant.copy(alpha = 0.25f),
                                thickness = 0.8.dp
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(2.dp))

                    // Concept 1 glowing gradient progress beam
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(RoundedCornerShape(50))
                            .background(surfaceContainerHighest.copy(alpha = 0.72f))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(barProgress.value.coerceIn(0.06f, 1f))
                                .height(4.dp)
                                .clip(RoundedCornerShape(50))
                                .background(
                                    Brush.horizontalGradient(
                                        colors = listOf(primary, secondary)
                                    )
                                )
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        val dotColor by animateColorAsState(
                            targetValue = if (bootStage >= 3) primary else secondary,
                            label = "startupStatusDotColor"
                        )
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(dotColor)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        AnimatedContent(
                            targetState = statusText,
                            transitionSpec = {
                                val enterMs = MotionTokens.stateDurationMillis(effectivePriority, reducedMotion)
                                val exitMs = (enterMs * 0.75f).toInt()
                                fadeIn(MotionTokens.cleanTween(enterMs, effectivePriority, reducedMotion)) togetherWith
                                    fadeOut(MotionTokens.cleanTween(exitMs, effectivePriority, reducedMotion))
                            },
                            label = "startupStatusLabel"
                        ) { label ->
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                color = onSurface
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TelemetryBootRow(
    check: TelemetryCheckSpec,
    isDone: Boolean,
    isActive: Boolean,
    primary: Color,
    secondary: Color,
    onPrimary: Color,
    primaryContainer: Color,
    onSurface: Color,
    onSurfaceVariant: Color,
    outlineVariant: Color
) {
    val indicatorFill by animateColorAsState(
        targetValue = when {
            isDone -> primary
            isActive -> primaryContainer
            else -> Color.Transparent
        },
        label = "bootRowFill_${check.id}"
    )
    val stateLabel = when {
        isDone -> "READY"
        isActive -> "ARMING"
        else -> "QUEUED"
    }
    val stateColor by animateColorAsState(
        targetValue = when {
            isDone -> primary
            isActive -> secondary
            else -> onSurfaceVariant.copy(alpha = 0.7f)
        },
        label = "bootRowLabelColor_${check.id}"
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("startup_check_${check.id}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(indicatorFill),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    when {
                        isDone -> {
                            val checkPath = Path().apply {
                                moveTo(size.width * 0.28f, size.height * 0.52f)
                                lineTo(size.width * 0.44f, size.height * 0.68f)
                                lineTo(size.width * 0.74f, size.height * 0.34f)
                            }
                            drawPath(
                                path = checkPath,
                                color = onPrimary,
                                style = Stroke(
                                    width = 2.dp.toPx(),
                                    cap = StrokeCap.Round,
                                    join = StrokeJoin.Round
                                )
                            )
                        }
                        isActive -> {
                            drawCircle(
                                color = primary,
                                radius = size.minDimension * 0.20f
                            )
                            drawCircle(
                                color = primary.copy(alpha = 0.55f),
                                radius = size.minDimension * 0.45f,
                                style = Stroke(width = 1.2.dp.toPx())
                            )
                        }
                        else -> {
                            drawCircle(
                                color = outlineVariant.copy(alpha = 0.55f),
                                radius = size.minDimension * 0.44f,
                                style = Stroke(width = 1.2.dp.toPx())
                            )
                        }
                    }
                }
            }
            Text(
                text = check.title,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontWeight = if (isDone || isActive) FontWeight.SemiBold else FontWeight.Normal
                ),
                color = if (isDone || isActive) onSurface else onSurfaceVariant
            )
        }

        Text(
            text = stateLabel,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.8.sp
            ),
            color = stateColor,
            modifier = Modifier.testTag("startup_check_status_${check.id}")
        )
    }
}

private fun DrawScope.drawCoordinateGrid(color: Color, stepPx: Float) {
    if (stepPx <= 4f) return
    var x = stepPx * 0.5f
    while (x < size.width) {
        drawLine(
            color = color,
            start = Offset(x, 0f),
            end = Offset(x, size.height),
            strokeWidth = 0.75.dp.toPx()
        )
        x += stepPx
    }
    var y = stepPx * 0.5f
    while (y < size.height) {
        drawLine(
            color = color,
            start = Offset(0f, y),
            end = Offset(size.width, y),
            strokeWidth = 0.75.dp.toPx()
        )
        y += stepPx
    }
}

private fun DrawScope.drawPacketMeshConstellation(
    primary: Color,
    secondary: Color,
    alphaFactor: Float
) {
    if (alphaFactor <= 0.01f) return
    val w = size.width
    val h = size.height

    val clusters = listOf(
        // Top-left mesh
        listOf(
            Offset(w * 0.04f, h * 0.14f),
            Offset(w * 0.18f, h * 0.10f),
            Offset(w * 0.12f, h * 0.25f),
            Offset(w * 0.26f, h * 0.20f)
        ),
        // Top-right mesh
        listOf(
            Offset(w * 0.74f, h * 0.09f),
            Offset(w * 0.94f, h * 0.15f),
            Offset(w * 0.82f, h * 0.23f),
            Offset(w * 0.96f, h * 0.29f)
        ),
        // Bottom-left mesh
        listOf(
            Offset(w * 0.03f, h * 0.74f),
            Offset(w * 0.17f, h * 0.80f),
            Offset(w * 0.08f, h * 0.90f),
            Offset(w * 0.24f, h * 0.93f)
        ),
        // Bottom-right mesh
        listOf(
            Offset(w * 0.84f, h * 0.72f),
            Offset(w * 0.97f, h * 0.78f),
            Offset(w * 0.76f, h * 0.86f),
            Offset(w * 0.92f, h * 0.93f)
        )
    )

    val lineStroke = 1.dp.toPx()
    val nodeRadius = 2.4.dp.toPx()
    clusters.forEachIndexed { clusterIdx, pts ->
        val edgeColor = (if (clusterIdx % 2 == 0) primary else secondary).copy(alpha = alphaFactor)
        val edges = listOf(0 to 1, 0 to 2, 1 to 2, 1 to 3, 2 to 3)
        edges.forEach { (a, b) ->
            drawLine(
                color = edgeColor,
                start = pts[a],
                end = pts[b],
                strokeWidth = lineStroke
            )
        }
        pts.forEach { pt ->
            drawCircle(
                color = edgeColor.copy(alpha = (alphaFactor * 1.4f).coerceAtMost(0.65f)),
                radius = nodeRadius,
                center = pt
            )
        }
    }
}

private fun DrawScope.drawNetGateBrandShield(
    primary: Color,
    secondary: Color,
    badgeFill: Color,
    badgeInk: Color,
    squircleSurface: Color,
    isDark: Boolean
) {
    val w = size.width
    val h = size.height
    val cx = w * 0.5f

    // Faceted NetGate shield matching app icon silhouette while following theme/Material You colors
    val leftFacetColor = primary
    val rightFacetColor = lerp(primary, secondary, if (isDark) 0.36f else 0.44f)
        .copy(alpha = if (isDark) 0.84f else 0.92f)

    val leftShield = Path().apply {
        moveTo(cx, h * 0.08f)
        lineTo(w * 0.14f, h * 0.24f)
        lineTo(w * 0.14f, h * 0.50f)
        cubicTo(
            w * 0.14f, h * 0.72f,
            w * 0.31f, h * 0.86f,
            cx, h * 0.92f
        )
        close()
    }
    val rightShield = Path().apply {
        moveTo(cx, h * 0.08f)
        lineTo(w * 0.86f, h * 0.24f)
        lineTo(w * 0.86f, h * 0.50f)
        cubicTo(
            w * 0.86f, h * 0.72f,
            w * 0.69f, h * 0.86f,
            cx, h * 0.92f
        )
        close()
    }

    drawPath(leftShield, color = leftFacetColor)
    drawPath(rightShield, color = rightFacetColor)

    // Bottom-right circular verified checkmark badge matching NetGate icon
    val badgeCenter = Offset(w * 0.74f, h * 0.75f)
    val badgeRadius = w * 0.21f
    drawCircle(
        color = squircleSurface,
        radius = badgeRadius + 2.4.dp.toPx(),
        center = badgeCenter
    )
    drawCircle(
        color = badgeFill,
        radius = badgeRadius,
        center = badgeCenter
    )
    drawCircle(
        color = primary.copy(alpha = 0.75f),
        radius = badgeRadius,
        center = badgeCenter,
        style = Stroke(width = 1.2.dp.toPx())
    )
    val checkPath = Path().apply {
        moveTo(badgeCenter.x - badgeRadius * 0.42f, badgeCenter.y + badgeRadius * 0.03f)
        lineTo(badgeCenter.x - badgeRadius * 0.08f, badgeCenter.y + badgeRadius * 0.36f)
        lineTo(badgeCenter.x + badgeRadius * 0.46f, badgeCenter.y - badgeRadius * 0.30f)
    }
    drawPath(
        path = checkPath,
        color = badgeInk,
        style = Stroke(
            width = 2.4.dp.toPx(),
            cap = StrokeCap.Round,
            join = StrokeJoin.Round
        )
    )
}
