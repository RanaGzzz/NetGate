package com.aistudio.netgate.ui.visual.materials

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.dp
import com.aistudio.netgate.ui.components.sharedDitherNoiseBrush
import com.aistudio.netgate.ui.visual.config.GlassMaterialKind
import com.aistudio.netgate.ui.visual.config.GlassMaterialProfile
import com.aistudio.netgate.ui.visual.config.GlassMaterialProfiles

/**
 * Acrylic Glass: fluent translucent acrylic.
 *
 * The captured backdrop is blurred with the shared acrylic colour chain (blur + saturation
 * ColorMatrix). This signature adds background colour blending, a fine static material texture,
 * a directional light band and restrained reflections. It stays deliberately light so content
 * remains readable and the surface never turns into a dark panel.
 */
object AcrylicGlassMaterial : GlassMaterial {
    override val kind: GlassMaterialKind = GlassMaterialKind.ACRYLIC
    override val profile: GlassMaterialProfile = GlassMaterialProfiles.ACRYLIC_GLASS

    override fun DrawScope.drawMaterialSignature(signature: GlassSignature) {
        val depth = (profile.signatureStrength(signature.intensityScale) * signature.tintStrength)
            .coerceIn(0f, 1.1f)
        if (depth <= 0f) return

        // 1. Background colour blending: accent/secondary wash follows the captured colour
        //    rather than replacing it with a flat fill.
        drawRect(
            brush = Brush.linearGradient(
                colors = listOf(
                    signature.accent.copy(alpha = (if (signature.isDark) 0.07f else 0.05f) * depth),
                    Color.Transparent,
                    signature.secondary.copy(alpha = (if (signature.isDark) 0.06f else 0.04f) * depth)
                ),
                start = Offset(0f, size.height),
                end = Offset(size.width, 0f)
            )
        )

        // 2. Fine acrylic texture (cached shader, deterministic, no pixel sampling).
        val textureAlpha = ((if (signature.isDark) 0.035f else 0.045f) * depth *
            signature.texture).coerceIn(0f, 0.06f)
        if (textureAlpha > 0f) {
            drawRect(brush = sharedDitherNoiseBrush, alpha = textureAlpha)
        }

        // 3. Directional light: a soft top-left band with a restrained specular reflection.
        val light = ((if (signature.isDark) 0.06f else 0.09f) * depth * signature.lighting)
            .coerceIn(0f, 0.13f)
        drawRect(
            brush = Brush.linearGradient(
                colors = listOf(
                    Color.White.copy(alpha = light),
                    Color.Transparent
                ),
                start = Offset(0f, 0f),
                end = Offset(size.width * 0.75f, size.height * 0.55f)
            )
        )
        drawLine(
            brush = Brush.horizontalGradient(
                colors = listOf(
                    Color.Transparent,
                    Color.White.copy(alpha = light * 0.8f),
                    Color.Transparent
                ),
                startX = size.width * 0.10f,
                endX = size.width * 0.90f
            ),
            start = Offset(size.width * 0.10f, 1.4.dp.toPx()),
            end = Offset(size.width * 0.90f, 1.4.dp.toPx()),
            strokeWidth = 1.2.dp.toPx()
        )

        // 4. Restrained lower reflection so the material reads as acrylic, not glass.
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color.Transparent,
                    signature.secondary.copy(alpha = (0.045f * depth).coerceAtMost(0.06f))
                ),
                startY = size.height * 0.62f,
                endY = size.height
            )
        )
    }
}
