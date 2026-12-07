package com.aistudio.netgate.ui.visual.materials

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.dp
import com.aistudio.netgate.ui.visual.config.GlassMaterialKind
import com.aistudio.netgate.ui.visual.config.GlassMaterialProfile
import com.aistudio.netgate.ui.visual.config.GlassMaterialProfiles

/**
 * Frosted Glass: balanced translucent diffusion on top of the shared gaussian backdrop.
 *
 * The material adds a soft milky veil (diffusion), gentle edge scattering along the top/bottom
 * rims, and restrained highlights. It never applies its own blur: the captured backdrop is
 * processed by the shared [com.aistudio.netgate.ui.visual.engine.BlurProcessing] pipeline.
 */
object FrostedGlassMaterial : GlassMaterial {
    override val kind: GlassMaterialKind = GlassMaterialKind.FROSTED
    override val profile: GlassMaterialProfile = GlassMaterialProfiles.FROSTED_GLASS

    override fun DrawScope.drawMaterialSignature(signature: GlassSignature) {
        val scale = signature.intensityScale
        val diffusion = (profile.diffusion * scale * signature.tintStrength).coerceIn(0f, 0.35f)
        val texture = (profile.grain * scale * signature.texture).coerceIn(0f, 0.2f)
        if (diffusion <= 0f && texture <= 0f) return

        // 1. Soft milky diffusion: lightest through the middle so content stays readable.
        val veil = (if (signature.isDark) 0.055f else 0.085f) * diffusion
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color.White.copy(alpha = veil * 0.9f),
                    Color.White.copy(alpha = veil * 1.35f),
                    Color.White.copy(alpha = veil * 1.05f)
                )
            )
        )

        // 2. Gentle edge scattering. Thin horizontal gradients read as light bending at the rim
        //    without adding a full border or changing the surface geometry.
        val scatter = ((if (signature.isDark) 0.07f else 0.11f) * texture *
            signature.lighting).coerceIn(0f, 0.16f)
        if (scatter > 0f) {
            drawLine(
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        Color.Transparent,
                        Color.White.copy(alpha = scatter),
                        Color.Transparent
                    )
                ),
                start = Offset(size.width * 0.08f, 1.dp.toPx()),
                end = Offset(size.width * 0.92f, 1.dp.toPx()),
                strokeWidth = 1.2.dp.toPx()
            )
            drawLine(
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        Color.Transparent,
                        Color.White.copy(alpha = scatter * 0.45f),
                        Color.Transparent
                    )
                ),
                start = Offset(size.width * 0.16f, size.height - 1.dp.toPx()),
                end = Offset(size.width * 0.84f, size.height - 1.dp.toPx()),
                strokeWidth = 1.dp.toPx()
            )
        }

        // 3. Subtle top-left highlight.
        val highlight = ((if (signature.isDark) 0.05f else 0.075f) * texture *
            signature.lighting).coerceIn(0f, 0.12f)
        if (highlight > 0f) {
            drawRect(
                brush = Brush.radialGradient(
                    colorStops = arrayOf(
                        0.0f to Color.White.copy(alpha = highlight),
                        0.60f to Color.White.copy(alpha = highlight * 0.35f),
                        1.0f to Color.Transparent
                    ),
                    center = Offset(size.width * 0.30f, size.height * 0.08f),
                    radius = size.maxDimension * 1.15f
                )
            )
        }
    }
}
