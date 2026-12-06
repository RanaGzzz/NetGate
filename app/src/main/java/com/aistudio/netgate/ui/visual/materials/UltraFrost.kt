package com.aistudio.netgate.ui.visual.materials

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import com.aistudio.netgate.ui.visual.config.GlassMaterialKind
import com.aistudio.netgate.ui.visual.config.GlassMaterialProfile
import com.aistudio.netgate.ui.visual.config.GlassMaterialProfiles

/**
 * Ultra Frost: deepest diffusion of the frosted family. Adds a milky radial veil so background
 * detail is noticeably reduced while foreground text keeps full contrast (drawn behind content).
 */
object UltraFrostMaterial : GlassMaterial {
    override val kind: GlassMaterialKind = GlassMaterialKind.ULTRA_FROST
    override val profile: GlassMaterialProfile = GlassMaterialProfiles.ULTRA_FROST

    override fun DrawScope.drawMaterialSignature(signature: GlassSignature) {
        val diffusion = (profile.diffusion * signature.intensityScale).coerceIn(0f, 0.5f)
        if (diffusion <= 0f) return
        val baseVeilAlpha = (if (signature.isDark) 0.09f else 0.16f) * diffusion
        val sheenAlpha = (if (signature.isDark) 0.14f else 0.22f) * diffusion
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color.White.copy(alpha = sheenAlpha),
                    Color.White.copy(alpha = baseVeilAlpha),
                    Color.White.copy(alpha = baseVeilAlpha * 0.65f)
                )
            )
        )
        drawRect(
            brush = Brush.radialGradient(
                colorStops = arrayOf(
                    0.0f to Color.White.copy(alpha = sheenAlpha * 0.65f),
                    0.55f to Color.White.copy(alpha = baseVeilAlpha * 0.40f),
                    1.0f to Color.Transparent
                ),
                center = Offset(size.width * 0.28f, size.height * 0.12f),
                radius = size.maxDimension * 1.25f
            )
        )
        // Deterministic static frost grain so Ultra Frost reads denser without animation.
        val grainAlpha = (0.018f * diffusion).coerceIn(0f, 0.05f)
        drawRect(color = Color.White.copy(alpha = grainAlpha))
    }
}
