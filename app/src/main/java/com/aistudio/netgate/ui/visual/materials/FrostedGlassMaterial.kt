package com.aistudio.netgate.ui.visual.materials

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import com.aistudio.netgate.ui.visual.config.GlassMaterialKind
import com.aistudio.netgate.ui.visual.config.GlassMaterialProfile
import com.aistudio.netgate.ui.visual.config.GlassMaterialProfiles
import kotlin.random.Random

/**
 * Frosted Glass: authentic light scattering on top of the shared gaussian diffusion.
 * The scattering texture is a deterministic micro-speckle field (real drawing, no bitmap cost),
 * scaled by the preset grain so it disappears when grain is disabled by the performance budget.
 */
object FrostedGlassMaterial : GlassMaterial {
    override val kind: GlassMaterialKind = GlassMaterialKind.FROSTED
    override val profile: GlassMaterialProfile = GlassMaterialProfiles.FROSTED_GLASS

    private val speckles: List<Offset> = run {
        val rng = Random(0x5EED)
        List(64) { Offset(rng.nextFloat(), rng.nextFloat()) }
    }

    override fun DrawScope.drawMaterialSignature(signature: GlassSignature) {
        val grain = profile.grain * signature.intensityScale
        if (grain <= 0f) return
        val alpha = (if (signature.isDark) 0.10f else 0.16f) * grain
        val dot = size.minDimension * 0.006f
        speckles.forEach { p ->
            drawCircle(
                color = Color.White.copy(alpha = alpha),
                radius = dot,
                center = Offset(p.x * size.width, p.y * size.height)
            )
        }
    }
}
