package com.aistudio.netgate.ui.visual.materials

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import com.aistudio.netgate.ui.visual.config.GlassMaterialKind
import com.aistudio.netgate.ui.visual.config.GlassMaterialProfile
import com.aistudio.netgate.ui.visual.config.GlassMaterialProfiles

/**
 * Soft Glass: subtle diffusion, light transparency, minimal colour interference.
 * No texture, no dimensional wash, and the weakest signature so the background stays visible.
 */
object SoftGlassMaterial : GlassMaterial {
    override val kind: GlassMaterialKind = GlassMaterialKind.SOFT
    override val profile: GlassMaterialProfile = GlassMaterialProfiles.SOFT_GLASS

    override fun DrawScope.drawMaterialSignature(signature: GlassSignature) {
        // A single, very faint top-light ellipse; everything else is engine diffusion.
        val alpha = (if (signature.isDark) 0.045f else 0.075f) * signature.intensityScale
        drawOval(
            brush = Brush.radialGradient(
                colors = listOf(Color.White.copy(alpha = alpha), Color.Transparent),
                center = Offset(size.width * 0.5f, 0f),
                radius = size.maxDimension * 0.62f
            ),
            topLeft = Offset.Zero,
            size = Size(size.width, size.height)
        )
    }
}
