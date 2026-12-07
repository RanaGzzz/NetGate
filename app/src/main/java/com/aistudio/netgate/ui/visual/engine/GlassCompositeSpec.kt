package com.aistudio.netgate.ui.visual.engine

import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import com.aistudio.netgate.ui.visual.materials.GlassCompositeLayer
import com.aistudio.netgate.ui.visual.materials.GlassMaterial
import com.aistudio.netgate.ui.visual.materials.GlassMaterialRenderer
import com.aistudio.netgate.ui.visual.materials.GlassMaterialRenderers
import com.aistudio.netgate.ui.visual.materials.GlassSignature
import com.aistudio.netgate.ui.visual.materials.MaterialRenderPlan

/**
 * Shared compositor input: every responsibility is independent so a material can enable/disable
 * tint, diffusion, lighting, texture or optical passes without affecting the others.
 */
@Immutable
data class GlassCompositeSpec(
    val layers: Set<GlassCompositeLayer>,
    val plan: MaterialRenderPlan
) {
    fun has(layer: GlassCompositeLayer): Boolean = layer in layers
}

object GlassCompositor {
    /** Builds the spec for a material renderer + profile. */
    fun specFor(renderer: GlassMaterialRenderer): GlassCompositeSpec =
        GlassCompositeSpec(
            layers = renderer.plan().layers,
            plan = renderer.plan()
        )

    fun specFor(material: GlassMaterial): GlassCompositeSpec =
        specFor(GlassMaterialRenderers.forKind(material.kind))
}

/**
 * Composites a material's signature through the shared stage. The signature implementation only
 * draws material-owned optics; engine layers (backdrop, tint, clipping) are applied by the surface
 * that hosts this modifier.
 */
fun Modifier.glassComposite(
    material: GlassMaterial,
    spec: GlassCompositeSpec,
    signature: GlassSignature
): Modifier = this.drawBehind {
    if (spec.has(GlassCompositeLayer.SURFACE_TEXTURE) ||
        spec.has(GlassCompositeLayer.DIFFUSION) ||
        spec.has(GlassCompositeLayer.LIGHTING) ||
        spec.has(GlassCompositeLayer.OPTICAL)
    ) {
        with(material) { drawMaterialSignature(signature) }
    }
}
