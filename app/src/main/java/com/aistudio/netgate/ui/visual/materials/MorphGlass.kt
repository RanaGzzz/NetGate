package com.aistudio.netgate.ui.visual.materials

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.dp
import com.aistudio.netgate.ui.visual.config.GlassMaterialKind
import com.aistudio.netgate.ui.visual.config.GlassMaterialProfile
import com.aistudio.netgate.ui.visual.config.GlassMaterialProfiles
import kotlin.math.cos
import kotlin.math.sin

/**
 * Morph Glass: layered, dimensional material.
 *
 * Instead of animated colour sweeps, the material stacks independent bands (depth, adaptive
 * spatial tint, displaced inner plane) and only shifts their offsets by a small amount driven by
 * the existing ambient motion clock. All passes are gradient/line draws: no continuous sampling
 * and no full-resolution pixel work.
 */
object MorphGlassMaterial : GlassMaterial {
    override val kind: GlassMaterialKind = GlassMaterialKind.MORPH
    override val profile: GlassMaterialProfile = GlassMaterialProfiles.MORPH_GLASS

    override fun DrawScope.drawMaterialSignature(signature: GlassSignature) {
        val depth = (profile.signatureStrength(signature.intensityScale) * signature.tintStrength)
            .coerceIn(0f, 1.2f)
        if (depth <= 0f) return
        val w = size.width
        val h = size.height
        val phase = signature.motionProgress() * 2f * Math.PI.toFloat()
        // Subtle displacement only: keeps the material organic without visible sweeping.
        val shiftX = cos(phase) * w * 0.012f
        val shiftY = sin(phase * 0.85f) * h * 0.010f

        // 1. Layered depth planes.
        drawRect(
            brush = Brush.linearGradient(
                colors = listOf(
                    signature.accent.copy(alpha = (0.20f * depth).coerceAtMost(0.20f)),
                    Color.Transparent,
                    signature.secondary.copy(alpha = (0.24f * depth).coerceAtMost(0.22f))
                ),
                start = Offset(0f, h),
                end = Offset(w, 0f)
            )
        )

        // 2. Adaptive spatial tint: the accent warms the top-left, secondary cools the
        //    bottom-right, so the tint follows position rather than a global overlay.
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(
                    signature.accent.copy(alpha = (0.10f * depth).coerceAtMost(0.12f)),
                    Color.Transparent
                ),
                center = Offset(w * 0.22f + shiftX, h * 0.20f + shiftY),
                radius = size.maxDimension * 0.7f
            )
        )
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(
                    signature.secondary.copy(alpha = (0.12f * depth).coerceAtMost(0.12f)),
                    Color.Transparent
                ),
                center = Offset(w * 0.80f - shiftX, h * 0.82f - shiftY),
                radius = size.maxDimension * 0.75f
            )
        )

        // 3. Displaced inner plane: a translucent elevated sheet reads as dimensional depth.
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color.White.copy(alpha = (0.05f * depth).coerceAtMost(0.07f)),
                    Color.Transparent
                )
            ),
            topLeft = Offset(shiftX * 2f, shiftY * 2f),
            size = androidx.compose.ui.geometry.Size(
                (w - shiftX * 4f).coerceAtLeast(1f),
                (h * 0.55f).coerceAtLeast(1f)
            )
        )

        // 4. Soft inner shadow at the bottom edge for organic depth.
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color.Transparent,
                    Color.Black.copy(alpha = (0.16f * depth).coerceAtMost(0.18f) * signature.transparency)
                ),
                startY = h * 0.55f,
                endY = h
            )
        )

        // 5. Sculpted bevel highlights.
        drawLine(
            brush = Brush.horizontalGradient(
                colors = listOf(
                    Color.Transparent,
                    Color.White.copy(
                        alpha = (0.42f * depth * signature.lighting).coerceAtMost(0.40f)
                    ),
                    Color.Transparent
                ),
                startX = w * 0.10f,
                endX = w * 0.90f
            ),
            start = Offset(w * 0.10f, 1.5.dp.toPx()),
            end = Offset(w * 0.90f, 1.5.dp.toPx()),
            strokeWidth = 1.4.dp.toPx()
        )
        drawLine(
            brush = Brush.horizontalGradient(
                colors = listOf(
                    Color.Transparent,
                    signature.secondary.copy(
                        alpha = (0.28f * depth * signature.lighting).coerceAtMost(0.26f)
                    ),
                    Color.Transparent
                ),
                startX = w * 0.18f,
                endX = w * 0.82f
            ),
            start = Offset(w * 0.18f, (h - 1.5.dp.toPx()).coerceAtLeast(0f)),
            end = Offset(w * 0.82f, (h - 1.5.dp.toPx()).coerceAtLeast(0f)),
            strokeWidth = 1.1.dp.toPx()
        )
    }
}
