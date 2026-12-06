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
 * Soft Glass: subtle diffusion, light transparency, minimal colour interference.
 * No texture, no dimensional wash, and the weakest signature so the background stays visible.
 */
object SoftGlassMaterial : GlassMaterial {
    override val kind: GlassMaterialKind = GlassMaterialKind.SOFT
    override val profile: GlassMaterialProfile = GlassMaterialProfiles.SOFT_GLASS

    override fun DrawScope.drawMaterialSignature(signature: GlassSignature) {
        // Soft, edge-free light veil across the full card bounds (no bounded oval perimeter).
        val topAlpha = (if (signature.isDark) 0.045f else 0.085f) * signature.intensityScale
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color.White.copy(alpha = topAlpha),
                    Color.White.copy(alpha = topAlpha * 0.25f),
                    Color.Transparent
                )
            )
        )
        drawRect(
            brush = Brush.radialGradient(
                colorStops = arrayOf(
                    0.0f to Color.White.copy(alpha = topAlpha * 0.55f),
                    0.55f to Color.White.copy(alpha = topAlpha * 0.16f),
                    1.0f to Color.Transparent
                ),
                center = Offset(size.width * 0.5f, 0f),
                radius = size.maxDimension * 1.15f
            )
        )
        // Clean top highlight for Soft Glass.
        drawLine(
            brush = Brush.horizontalGradient(
                colors = listOf(Color.Transparent, Color.White.copy(alpha = topAlpha * 0.70f), Color.Transparent)
            ),
            start = Offset(size.width * 0.12f, 1.dp.toPx()),
            end = Offset(size.width * 0.88f, 1.dp.toPx()),
            strokeWidth = 1.dp.toPx()
        )
    }
}
