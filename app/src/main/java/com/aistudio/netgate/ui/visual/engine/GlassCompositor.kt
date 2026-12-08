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
): Modifier = this.drawBehind {
    with(material) { drawMaterialSignature(signature) }
}
