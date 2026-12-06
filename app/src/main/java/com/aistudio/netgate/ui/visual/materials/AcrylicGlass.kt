package com.aistudio.netgate.ui.visual.materials

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import com.aistudio.netgate.ui.visual.config.GlassMaterialKind
import com.aistudio.netgate.ui.visual.config.GlassMaterialProfile
import com.aistudio.netgate.ui.visual.config.GlassMaterialProfiles
import androidx.compose.ui.unit.dp

/**
 * Acrylic: controlled diffusion with a tonal brushed surface. Uses the shared acrylic color-chain
 * (blur + saturation ColorMatrix) plus fine directional streaks and a tonal corner wash, which is
 * what separates it from Frosted Glass rather than a different fill alpha.
 */
object AcrylicGlassMaterial : GlassMaterial {
    override val kind: GlassMaterialKind = GlassMaterialKind.ACRYLIC
    override val profile: GlassMaterialProfile = GlassMaterialProfiles.ACRYLIC_GLASS

    override fun DrawScope.drawMaterialSignature(signature: GlassSignature) {
        val depth = profile.signatureStrength(signature.intensityScale)
        if (depth <= 0f) return

        drawRect(
            brush = Brush.linearGradient(
                colors = listOf(
                    Color.White.copy(alpha = (if (signature.isDark) 0.05f else 0.09f) * depth),
                    Color.Transparent,
                    signature.secondary.copy(alpha = (if (signature.isDark) 0.05f else 0.03f) * depth)
                ),
                start = Offset.Zero,
                end = Offset(size.width, size.height)
            )
        )
        // Subtle brushed streaks and a darker lower edge for acrylic depth.
        val streakAlpha = ((if (signature.isDark) 0.035f else 0.055f) * depth).coerceAtMost(0.08f)
        for (i in 0..2) {
            val y = size.height * (0.18f + i * 0.27f)
            drawLine(
                color = Color.White.copy(alpha = streakAlpha),
                start = Offset(0f, y),
                end = Offset(size.width, y + size.height * 0.06f),
                strokeWidth = 1.dp.toPx()
            )
        }
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color.Transparent,
                    Color.Black.copy(alpha = ((if (signature.isDark) 0.10f else 0.05f) * depth).coerceAtMost(0.12f))
                )
            )
        )
    }
}
