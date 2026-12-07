package com.aistudio.netgate.ui.visual.engine

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import com.aistudio.netgate.ui.visual.materials.GlassMaterial
import com.aistudio.netgate.ui.visual.materials.GlassSignature

/**
 * Composites a material's optical signature into a clipped glass surface, behind foreground
 * content. Shared by every material; each material supplies only [GlassMaterial.drawMaterialSignature].
 */
fun Modifier.glassMaterialSignature(
    material: GlassMaterial,
    signature: GlassSignature
): Modifier {
    // Route every material through the shared compositor spec so layer responsibilities stay
    // independent (texture, diffusion, lighting, optics each opt-in per material).
    val spec = GlassCompositor.specFor(material)
    return this.glassComposite(material, spec, signature)
}
