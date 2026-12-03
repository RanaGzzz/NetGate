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
        val alpha = (if (signature.isDark) 0.22f else 0.34f) * diffusion
        drawOval(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color.White.copy(alpha = alpha),
                    Color.White.copy(alpha = alpha * 0.45f),
                    Color.Transparent
                ),
                center = Offset(size.width * 0.38f, size.height * 0.30f),
                radius = size.maxDimension * 0.85f
            ),
            topLeft = Offset.Zero,
            size = size
        )
    }
}
