package com.aistudio.netgate.ui.visual.materials

import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.aistudio.netgate.ui.visual.config.GlassMaterialKind
import com.aistudio.netgate.ui.visual.config.GlassMaterialProfile
import com.aistudio.netgate.ui.visual.config.GlassMaterialProfiles
import io.github.fletchmckee.liquid.LiquidState
import io.github.fletchmckee.liquid.liquid

/**
 * Liquid Glass: the only material backed by FletchMcKee Liquid as its primary optical renderer.
 *
 * `Modifier.liquid(state)` samples the captured backdrop through a RuntimeShader (API 33+ on the
 * library's side), producing genuine refraction, edge lighting and dispersion. `Modifier.liquefiable`
 * marks the capture root; the shared [com.aistudio.netgate.ui.visual.engine.BackdropCapture] supplies
 * it, so Liquid Glass shares the engine's capture/lifecycle instead of capturing on its own.
 */
@Immutable
data class LiquidGlassRecipe(
    val frost: Dp,
    val refraction: Float,
    val curve: Float,
    val edge: Float,
    val dispersion: Float,
    val tint: Color
)

object LiquidGlassMaterial : GlassMaterial {
    override val kind: GlassMaterialKind = GlassMaterialKind.LIQUID
    override val profile: GlassMaterialProfile = GlassMaterialProfiles.LIQUID_GLASS

    /**
     * Fletch liquid recipe. Multipliers are the established NetGate liquid recipe; the optical
     * magnitudes come from the material profile so Liquid Glass stays separately tunable.
     * `overlay = true` is used by the bottom navigation, which samples the page overlay.
     */
    fun liquidRecipe(
        tint: Color,
        intensityScale: Float,
        overlay: Boolean = false,
        frostDp: Dp? = null
    ): LiquidGlassRecipe = LiquidGlassRecipe(
        frost = frostDp ?: ((if (overlay) profile.navFrostDp else profile.cardFrostDp) * intensityScale)
            .coerceAtLeast(0f).dp,
        refraction = (if (overlay) 0.34f else 0.24f) * profile.refraction,
        curve = if (overlay) 0.36f else 0.30f,
        edge = if (overlay) 0.11f else 0.08f,
        dispersion = (if (overlay) 0.045f else 0.030f) * profile.dispersion,
        tint = tint
    )
}

/** Applies the Fletch liquid optical pass for [LiquidGlassRecipe] to a glass surface. */
fun Modifier.liquidGlassSurface(
    state: LiquidState,
    recipe: LiquidGlassRecipe,
    shape: Shape,
    saturation: Float
): Modifier = this.liquid(state) {
    this.shape = shape
    this.frost = recipe.frost
    this.refraction = recipe.refraction
    this.curve = recipe.curve
    this.edge = recipe.edge
    this.dispersion = recipe.dispersion
    this.saturation = saturation
    this.tint = recipe.tint
}
