package com.aistudio.netgate.ui.visual.materials

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import com.aistudio.netgate.ui.visual.config.GlassMaterialKind
import com.aistudio.netgate.ui.visual.config.GlassMaterialProfile
import com.aistudio.netgate.ui.visual.config.GlassMaterialProfiles
import androidx.compose.ui.unit.dp
import kotlin.math.cos
import kotlin.math.sin

/**
 * Morph Glass: dimensional, animated material. A slowly rotating accent/secondary light sweep is
 * layered under the surface, so lighting appears to move across the material as the ambient
 * backdrop drifts. Distinct from Acrylic (static brushed texture) and Frosted (speckle scattering).
 */
object MorphGlassMaterial : GlassMaterial {
    override val kind: GlassMaterialKind = GlassMaterialKind.MORPH
    override val profile: GlassMaterialProfile = GlassMaterialProfiles.MORPH_GLASS

    override fun DrawScope.drawMaterialSignature(signature: GlassSignature) {
        val depth = profile.signatureStrength(signature.intensityScale)
        if (depth <= 0f) return
        val w = size.width
        val h = size.height

        // 1. Dimensional base: offset accent/secondary planes read as material thickness, with a
        //    soft inner shadow at the bottom edge instead of a flat colour fill.
        drawRect(
            brush = Brush.linearGradient(
                colors = listOf(
                    signature.accent.copy(alpha = 0.10f * depth),
                    Color.Transparent,
                    signature.secondary.copy(alpha = 0.12f * depth)
                ),
                start = Offset(0f, h),
                end = Offset(w, 0f)
            )
        )
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.10f * depth)),
                startY = h * 0.55f,
                endY = h
            )
        )

        // 2. Adaptive specular sweep that responds to ambient motion.
        val angle = signature.motionProgress() * 2f * Math.PI.toFloat()
        val dx = cos(angle)
        val dy = sin(angle)
        val center = Offset(w * 0.5f, h * 0.5f)
        val reach = size.maxDimension * 0.75f
        drawRect(
            brush = Brush.linearGradient(
                colors = listOf(
                    Color.Transparent,
                    Color.White.copy(alpha = 0.13f * depth),
                    Color.Transparent
                ),
                start = Offset(center.x - dx * reach, center.y - dy * reach),
                end = Offset(center.x + dx * reach, center.y + dy * reach)
            )
        )

        // 3. Bevel edge lighting along the top inset: dimensional, not a full-surface gradient.
        drawLine(
            brush = Brush.horizontalGradient(
                colors = listOf(
                    Color.Transparent,
                    Color.White.copy(alpha = 0.26f * depth),
                    Color.Transparent
                ),
                startX = w * 0.12f,
                endX = w * 0.88f
            ),
            start = Offset(w * 0.12f, 1.5.dp.toPx()),
            end = Offset(w * 0.88f, 1.5.dp.toPx()),
            strokeWidth = 1.2.dp.toPx()
        )
    }
}
