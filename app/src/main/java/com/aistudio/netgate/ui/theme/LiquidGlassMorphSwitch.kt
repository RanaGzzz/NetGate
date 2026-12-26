package com.aistudio.netgate.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SwitchColors
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.aistudio.netgate.data.model.VisualPerformancePriority
import kotlin.math.abs

/**
 * Elastic Liquid Glass morphing switch used across NetGate's non-Aurora themes.
 *
 * Uses dual-rate spring physics on the droplet's leading and trailing edges so the glass thumb
 * stretches into a sleek capsule mid-flight, sweeps a luminous meniscus across the smoked-glass
 * track, and settles smoothly with subtle refractive highlights. Honors custom semantic
 * [SwitchColors] (such as Emerald Allowed / Blocked Red) and preserves Role.Switch + 48.dp touch
 * targets and reduced-motion accessibility.
 */
@Composable
fun LiquidGlassMorphSwitch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    enabled: Boolean = true,
    colors: SwitchColors? = null
) {
    val isDark = LocalIsDarkTheme.current
    val effectivePriority = LocalEffectivePerformancePriority.current
    val reducedMotion = LocalReducedMotion.current
    val allowGlow = !reducedMotion && effectivePriority != VisualPerformancePriority.BATTERY_EFFICIENCY

    val capsuleWidth = if (compact) 46.dp else 54.dp
    val capsuleHeight = if (compact) 26.dp else 30.dp
    val baseThumbSize = if (compact) 20.dp else 22.dp
    val trackPadding = if (compact) 3.dp else 4.dp

    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val target = if (checked) 1f else 0f
    // Dual-rate springs create an authentic liquid stretch between leading & trailing edges.
    val leftEdgeSpec = if (reducedMotion) {
        snap<Float>()
    } else if (checked) {
        spring(dampingRatio = 0.72f, stiffness = 290f)
    } else {
        spring(dampingRatio = 0.74f, stiffness = 620f)
    }
    val rightEdgeSpec = if (reducedMotion) {
        snap<Float>()
    } else if (checked) {
        spring(dampingRatio = 0.74f, stiffness = 620f)
    } else {
        spring(dampingRatio = 0.72f, stiffness = 290f)
    }

    val leftEdge by animateFloatAsState(
        targetValue = target,
        animationSpec = leftEdgeSpec,
        label = "liquidSwitchLeftEdge"
    )
    val rightEdge by animateFloatAsState(
        targetValue = target,
        animationSpec = rightEdgeSpec,
        label = "liquidSwitchRightEdge"
    )
    val pressProgress by animateFloatAsState(
        targetValue = if (isPressed && enabled) 1f else 0f,
        animationSpec = if (reducedMotion) snap() else spring(dampingRatio = 0.65f, stiffness = 520f),
        label = "liquidSwitchPress"
    )
    val fillProgress by animateFloatAsState(
        targetValue = target,
        animationSpec = MotionTokens.cleanTween(240, effectivePriority, reducedMotion),
        label = "liquidSwitchFill"
    )

    // Brief refraction sheen pulse crossing the capsule on every state change.
    val sheenSweep = remember { Animatable(1f) }
    LaunchedEffect(checked) {
        if (!reducedMotion && allowGlow) {
            sheenSweep.snapTo(0f)
            sheenSweep.animateTo(1f, animationSpec = tween(durationMillis = 420))
        } else {
            sheenSweep.snapTo(1f)
        }
    }

    val defaultOnAccent = MaterialTheme.colorScheme.primary
    val customOnTrack = colors?.checkedTrackColor?.takeIf { it != Color.Unspecified && it.alpha > 0.05f }
    val customOffTrack = colors?.uncheckedTrackColor?.takeIf { it != Color.Unspecified && it.alpha > 0.05f }
    val customOffThumb = colors?.uncheckedThumbColor?.takeIf { it != Color.Unspecified && it.alpha > 0.1f }

    val activeAccent = customOnTrack?.copy(alpha = 1f) ?: defaultOnAccent
    val hasSemanticOff = customOffThumb != null &&
        abs(customOffThumb.red - customOffThumb.green) > 0.15f
    val inactiveTint = when {
        customOffTrack != null && hasSemanticOff -> customOffTrack.copy(alpha = if (isDark) 0.34f else 0.24f)
        isDark -> Color.White.copy(alpha = 0.08f)
        else -> Color.Black.copy(alpha = 0.09f)
    }
    val inactiveRim = when {
        customOffThumb != null && hasSemanticOff -> customOffThumb.copy(alpha = 0.56f)
        isDark -> Color.White.copy(alpha = 0.15f)
        else -> Color.Black.copy(alpha = 0.12f)
    }
    val coreTargetColor = when {
        checked -> Color.White
        customOffThumb != null && hasSemanticOff -> customOffThumb
        isDark -> Color.White.copy(alpha = 0.42f)
        else -> Color.Black.copy(alpha = 0.36f)
    }
    val coreColor by animateColorAsState(
        targetValue = coreTargetColor,
        animationSpec = MotionTokens.cleanTween(200, effectivePriority, reducedMotion),
        label = "liquidSwitchCoreColor"
    )
    val rimColor by animateColorAsState(
        targetValue = if (checked) activeAccent.copy(alpha = if (isDark) 0.72f else 0.65f) else inactiveRim,
        animationSpec = MotionTokens.cleanTween(220, effectivePriority, reducedMotion),
        label = "liquidSwitchRimColor"
    )

    val disabledAlpha = if (enabled) 1f else 0.46f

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
                } else {
                    Modifier
                }
            )
    ) {
        Canvas(
            modifier = Modifier
                .width(capsuleWidth)
                .height(capsuleHeight)
        ) {
            val w = size.width
            val h = size.height
            val pad = trackPadding.toPx()
            val radius = h * 0.5f
            val corner = CornerRadius(radius, radius)

            // 1. Subtle outer halo when active
            if (allowGlow && fillProgress > 0.02f) {
                val glowExpand = 2.5.dp.toPx() * fillProgress
                drawRoundRect(
                    color = activeAccent.copy(alpha = 0.16f * fillProgress * disabledAlpha),
                    topLeft = Offset(-glowExpand, -glowExpand),
                    size = Size(w + glowExpand * 2f, h + glowExpand * 2f),
                    cornerRadius = CornerRadius(radius + glowExpand, radius + glowExpand)
                )
            }

            // 2. Smoked glass base track + smoothly morphing fluid meniscus fill
            val baseTrackColor = lerp(
                inactiveTint,
                activeAccent.copy(alpha = if (isDark) 0.46f else 0.34f),
                fillProgress.coerceIn(0f, 1f)
            ).copy(alpha = lerp(inactiveTint, activeAccent.copy(alpha = if (isDark) 0.46f else 0.34f), fillProgress.coerceIn(0f, 1f)).alpha * disabledAlpha)

            drawRoundRect(
                color = baseTrackColor,
                topLeft = Offset.Zero,
                size = Size(w, h),
                cornerRadius = corner
            )

            // Fluid inner top-to-bottom depth sheen
            val trackSheen = Brush.verticalGradient(
                colors = listOf(
                    Color.White.copy(alpha = (if (isDark) 0.13f else 0.42f) * disabledAlpha),
                    Color.Transparent,
                    Color.Black.copy(alpha = (if (isDark) 0.22f else 0.08f) * disabledAlpha)
                )
            )
            drawRoundRect(
                brush = trackSheen,
                topLeft = Offset.Zero,
                size = Size(w, h),
                cornerRadius = corner
            )

            // 3. Refraction sheen sweep on toggle
            val sweep = sheenSweep.value
            if (sweep < 0.99f && allowGlow) {
                val bandX = w * (-0.3f + 1.6f * sweep)
                val bandAlpha = (1f - abs(sweep - 0.5f) * 2f).coerceIn(0f, 1f) * 0.36f * disabledAlpha
                drawRoundRect(
                    brush = Brush.linearGradient(
                        colors = listOf(Color.Transparent, Color.White.copy(alpha = bandAlpha), Color.Transparent),
                        start = Offset(bandX - h, 0f),
                        end = Offset(bandX + h, h)
                    ),
                    topLeft = Offset.Zero,
                    size = Size(w, h),
                    cornerRadius = corner
                )
            }

            // 4. Crisp Tactical Minimalist glass border
            val strokePx = 1.15.dp.toPx()
            val borderBrush = Brush.verticalGradient(
                colors = listOf(
                    Color.White.copy(alpha = (if (isDark) 0.32f else 0.88f) * disabledAlpha),
                    rimColor.copy(alpha = rimColor.alpha * disabledAlpha)
                )
            )
            drawRoundRect(
                brush = borderBrush,
                topLeft = Offset(strokePx * 0.5f, strokePx * 0.5f),
                size = Size(w - strokePx, h - strokePx),
                cornerRadius = CornerRadius(radius - strokePx * 0.5f, radius - strokePx * 0.5f),
                style = Stroke(width = strokePx)
            )

            // 5. Dual-edge elastic Liquid Glass droplet thumb
            val thumbBasePx = baseThumbSize.toPx()
            val travel = (w - thumbBasePx - pad * 2f).coerceAtLeast(0f)
            val safeLeft = leftEdge.coerceIn(-0.08f, 1.08f)
            val safeRight = rightEdge.coerceIn(-0.08f, 1.08f)
            val pressExpandX = 3.5.dp.toPx() * pressProgress
            val pressExpandY = 1.2.dp.toPx() * pressProgress

            val rawLeft = pad + minOf(safeLeft, safeRight) * travel
            val rawRight = pad + thumbBasePx + maxOf(safeLeft, safeRight) * travel
            val clampedLeft = (rawLeft - pressExpandX * 0.5f).coerceAtLeast(pad * 0.65f)
            val clampedRight = (rawRight + pressExpandX * 0.5f).coerceAtMost(w - pad * 0.65f)
            val thumbWidth = (clampedRight - clampedLeft).coerceAtLeast(thumbBasePx)
            val thumbHeight = (thumbBasePx + pressExpandY).coerceAtMost(h - pad * 0.9f)
            val thumbTop = (h - thumbHeight) * 0.5f
            val thumbCorner = CornerRadius(thumbHeight * 0.5f, thumbHeight * 0.5f)
            val thumbCenter = Offset(clampedLeft + thumbWidth * 0.5f, thumbTop + thumbHeight * 0.5f)

            // Drop shadow under droplet
            drawRoundRect(
                color = Color.Black.copy(alpha = (if (isDark) 0.34f else 0.16f) * disabledAlpha),
                topLeft = Offset(clampedLeft, thumbTop + 1.2.dp.toPx()),
                size = Size(thumbWidth, thumbHeight),
                cornerRadius = thumbCorner
            )

            // Frosted glass lens body
            val lensFill = Brush.radialGradient(
                colors = listOf(
                    Color.White.copy(alpha = (if (isDark) 0.96f else 1f) * disabledAlpha),
                    lerp(
                        if (isDark) Color(0xFFD6E0EE) else Color(0xFFF3F7FC),
                        activeAccent,
                        if (checked) 0.22f else 0.04f
                    ).copy(alpha = 0.92f * disabledAlpha)
                ),
                center = Offset(clampedLeft + thumbWidth * 0.34f, thumbTop + thumbHeight * 0.28f),
                radius = maxOf(thumbWidth, thumbHeight) * 0.95f
            )
            drawRoundRect(
                brush = lensFill,
                topLeft = Offset(clampedLeft, thumbTop),
                size = Size(thumbWidth, thumbHeight),
                cornerRadius = thumbCorner
            )

            // Specular inner glass rim on droplet
            val dropletStroke = 0.9.dp.toPx()
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.95f * disabledAlpha),
                        lerp(Color.White, activeAccent, fillProgress.coerceIn(0f, 1f)).copy(alpha = 0.45f * disabledAlpha)
                    )
                ),
                topLeft = Offset(clampedLeft + dropletStroke * 0.5f, thumbTop + dropletStroke * 0.5f),
                size = Size(thumbWidth - dropletStroke, thumbHeight - dropletStroke),
                cornerRadius = thumbCorner,
                style = Stroke(width = dropletStroke)
            )

            // Luminous inner state core (allowed / blocked / on / off)
            val coreRadius = (if (compact) 2.6.dp else 3.dp).toPx() * (0.85f + 0.25f * fillProgress.coerceIn(0f, 1f))
            if (allowGlow && (fillProgress > 0.05f || hasSemanticOff)) {
                val glowColor = if (checked) activeAccent else (customOffThumb ?: activeAccent)
                val glowAlpha = if (checked) 0.38f * fillProgress else 0.30f * (1f - fillProgress)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(glowColor.copy(alpha = glowAlpha * disabledAlpha), Color.Transparent),
                        center = thumbCenter,
                        radius = coreRadius * 2.5f
                    ),
                    radius = coreRadius * 2.5f,
                    center = thumbCenter
                )
            }
            drawCircle(
                color = lerp(coreColor, activeAccent, if (checked) 0.55f else 0f).copy(alpha = coreColor.alpha * disabledAlpha),
                radius = coreRadius,
                center = thumbCenter
            )
        }
    }
}
