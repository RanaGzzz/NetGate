package com.aistudio.netgate.ui.visual.materials

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import com.aistudio.netgate.ui.visual.config.GlassMaterialKind
import com.aistudio.netgate.ui.visual.config.GlassMaterialProfile

/** Colours and animation state handed to a material's signature drawing. */
@Immutable
data class GlassSignature(
    val isDark: Boolean,
    val accent: Color,
    val secondary: Color,
    val motionProgress: () -> Float,
    val intensityScale: Float,
    // Independent effect knobs. Each defaults to 1 so existing call sites keep their look,
    // while surfaces/tests can scale blur strength, tint, transparency, saturation, lighting
    // and texture separately.
    val tintStrength: Float = 1f,
    val transparency: Float = 1f,
    val saturation: Float = 1f,
    val lighting: Float = 1f,
    val texture: Float = 1f
)

/**
 * A material renderer. All materials share the engine pipeline (backdrop capture, RenderEffect
 * blur, tint compositing, border, budget); a material only adds the optical signature that makes
 * it materially distinct. No material owns its own blur engine.
 */
interface GlassMaterial {
    val kind: GlassMaterialKind
    val profile: GlassMaterialProfile

    /**
     * Draws the material-specific optical signature inside the already clipped glass surface,
     * behind foreground content. Default: no signature (pure diffusion).
     */
    fun DrawScope.drawMaterialSignature(signature: GlassSignature) = Unit
}
