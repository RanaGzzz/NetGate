package com.aistudio.netgate.ui.visual.materials

import androidx.compose.ui.geometry.Offset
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
        val alpha = ((if (signature.isDark) 0.05f else 0.08f) * grain).coerceIn(0f, 0.12f)
        drawRect(color = Color.White.copy(alpha = alpha))
    }
}