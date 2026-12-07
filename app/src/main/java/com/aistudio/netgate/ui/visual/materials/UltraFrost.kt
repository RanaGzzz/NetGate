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
 * Ultra Frost: the deepest diffusion of the frosted family.
 *
 * Differences from Frosted Glass are technical, not just "more white":
 * - the shared blur already runs at a wider radius with reduced backdrop saturation;
 * - a denser milky veil reduces background detail;
 * - a deterministic, cached noise shader supplies fine frost grain (no per-frame sampling);
 * - stronger rim scattering and highlights read as a denser, more opaque material.
 */
object UltraFrostMaterial : GlassMaterial {
    override val kind: GlassMaterialKind = GlassMaterialKind.ULTRA_FROST
    override val profile: GlassMaterialProfile = GlassMaterialProfiles.ULTRA_FROST

    override fun DrawScope.drawMaterialSignature(signature: GlassSignature) {
        val scale = signature.intensityScale
        val diffusion = (profile.diffusion * scale).coerceIn(0f, 0.55f)
        if (diffusion <= 0f) return

        // 1. Dense milky veil (higher opacity than Frosted Glass).
        val baseVeilAlpha = (if (signature.isDark) 0.10f else 0.18f) * diffusion * signature.tintStrength
        val sheenAlpha = (if (signature.isDark) 0.15f else 0.24f) * diffusion * signature.tintStrength
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color.White.copy(alpha = sheenAlpha),
                    Color.White.copy(alpha = baseVeilAlpha),
                    Color.White.copy(alpha = baseVeilAlpha * 0.8f)
                )
            )
        )

        // 2. Fine deterministic frost texture. Reuses the shared cached noise shader; the
        //    pattern is stable across frames and cheap to tile.
        val textureAlpha = (0.055f * diffusion * signature.texture).coerceIn(0f, 0.07f)
        if (textureAlpha > 0f) {
            drawRect(brush = sharedDitherNoiseBrush, alpha = textureAlpha)
        }

        // 3. Pronounced edge scattering.
        val scatter = ((if (signature.isDark) 0.13f else 0.18f) * diffusion *
            signature.lighting).coerceIn(0f, 0.24f)
        drawLine(
            brush = Brush.horizontalGradient(
                colors = listOf(
                    Color.Transparent,
                    Color.White.copy(alpha = scatter),
                    Color.Transparent
                )
            ),
            start = Offset(size.width * 0.05f, 1.4.dp.toPx()),
            end = Offset(size.width * 0.95f, 1.4.dp.toPx()),
            strokeWidth = 1.6.dp.toPx()
        )
        drawLine(
            brush = Brush.horizontalGradient(
                colors = listOf(
                    Color.Transparent,
                    Color.White.copy(alpha = scatter * 0.55f),
                    Color.Transparent
                )
            ),
            start = Offset(size.width * 0.12f, size.height - 1.2.dp.toPx()),
            end = Offset(size.width * 0.88f, size.height - 1.2.dp.toPx()),
            strokeWidth = 1.2.dp.toPx()
        )

        // 4. Pearlescent corner sheen.
        drawRect(
            brush = Brush.radialGradient(
                colorStops = arrayOf(
                    0.0f to Color.White.copy(alpha = sheenAlpha * 0.55f),
                    0.55f to Color.White.copy(alpha = baseVeilAlpha * 0.35f),
                    1.0f to Color.Transparent
                ),
                center = Offset(size.width * 0.28f, size.height * 0.12f),
                radius = size.maxDimension * 1.25f
            )
        )
    }
}
