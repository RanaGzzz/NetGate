package com.aistudio.netgate.ui.visual.materials

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import com.aistudio.netgate.ui.visual.config.GlassMaterialKind
import com.aistudio.netgate.ui.visual.config.GlassMaterialProfile
import com.aistudio.netgate.ui.visual.config.GlassMaterialProfiles

/**
 * Frosted Glass: authentic light scattering on top of the shared gaussian diffusion.
 * The material uses a smooth, subtle translucent diffusion wash instead of painted
 * speckle dots, so cards and surfaces stay clean while retaining a frosted identity.
 */
object FrostedGlassMaterial : GlassMaterial {
    override val kind: GlassMaterialKind = GlassMaterialKind.FROSTED
    override val profile: GlassMaterialProfile = GlassMaterialProfiles.FROSTED_GLASS

    override fun DrawScope.drawMaterialSignature(signature: GlassSignature) {
        val grain = profile.grain * signature.intensityScale
        if (grain <= 0f) return
        val baseAlpha = ((if (signature.isDark) 0.05f else 0.08f) * grain).coerceIn(0f, 0.12f)
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color.White.copy(alpha = baseAlpha * 1.35f),
                    Color.White.copy(alpha = baseAlpha),
                    Color.White.copy(alpha = baseAlpha * 0.70f)
                )
            )
        )
        drawRect(
            brush = Brush.radialGradient(
                colorStops = arrayOf(
                    0.0f to Color.White.copy(alpha = baseAlpha * 0.90f),
                    0.60f to Color.White.copy(alpha = baseAlpha * 0.35f),
                    1.0f to Color.Transparent
                ),
                center = Offset(size.width * 0.30f, size.height * 0.08f),
                radius = size.maxDimension * 1.15f
            )
        )
    }
}