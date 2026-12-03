package com.aistudio.netgate.ui.visual.materials

import androidx.compose.ui.graphics.drawscope.DrawScope

import com.aistudio.netgate.ui.visual.config.GlassMaterialKind
import com.aistudio.netgate.ui.visual.config.GlassMaterialProfile
import com.aistudio.netgate.ui.visual.config.GlassMaterialProfiles

/**
 * Explicit disabled/no-material state for [com.aistudio.netgate.data.model.BlurEngineStyle.OFF].
 *
 * This is NOT an alias for SoftGlassMaterial: it carries no glass-specific rendering (no blur,
 * no translucency signature, no optical frost, no grain, no refraction). Components still render
 * their ordinary surface styling; only glass-specific effects are suppressed.
 */
object DisabledGlassMaterial : GlassMaterial {
    override val kind: GlassMaterialKind = GlassMaterialKind.NONE
    override val profile: GlassMaterialProfile = GlassMaterialProfiles.DISABLED

    override fun DrawScope.drawMaterialSignature(signature: GlassSignature) = Unit
}