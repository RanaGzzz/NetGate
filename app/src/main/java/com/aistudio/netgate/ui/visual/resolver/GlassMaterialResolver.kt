package com.aistudio.netgate.ui.visual.resolver

import com.aistudio.netgate.data.model.BlurEngineStyle
import com.aistudio.netgate.data.model.NetGateThemeStyle
import com.aistudio.netgate.ui.visual.config.GlassMaterialKind
import com.aistudio.netgate.ui.visual.materials.AcrylicGlassMaterial
import com.aistudio.netgate.ui.visual.materials.FrostedGlassMaterial
import com.aistudio.netgate.ui.visual.materials.GlassMaterial
import com.aistudio.netgate.ui.visual.materials.LiquidGlassMaterial
import com.aistudio.netgate.ui.visual.materials.MorphGlassMaterial
import com.aistudio.netgate.ui.visual.materials.DisabledGlassMaterial
import com.aistudio.netgate.ui.visual.materials.SoftGlassMaterial
import com.aistudio.netgate.ui.visual.materials.UltraFrostMaterial

/**
 * Maps the persisted [BlurEngineStyle] (the user preference owned by the settings layer) to exactly
 * one material renderer. This is the only mapping in the app: components must not branch on style
 * to pick rendering behaviour themselves.
 *
 * OFF resolves to [DisabledGlassMaterial]: an explicit no-material state. No glass-specific blur,
 * translucency signature, optical frost, grain or refraction is applied; ordinary surface styling
 * is preserved by the component.
 */
object GlassMaterialResolver {

    fun resolve(
        style: BlurEngineStyle,
        themeStyle: NetGateThemeStyle? = null
    ): GlassMaterial = when (style) {
        BlurEngineStyle.OFF -> DisabledGlassMaterial
        BlurEngineStyle.SOFT_GLASS -> SoftGlassMaterial
        BlurEngineStyle.FROSTED_GLASS -> FrostedGlassMaterial
        BlurEngineStyle.ACRYLIC_PRO -> AcrylicGlassMaterial
        BlurEngineStyle.ULTRA_FROST -> UltraFrostMaterial
        BlurEngineStyle.MORPH -> MorphGlassMaterial
        BlurEngineStyle.LIQUID_GLASS -> LiquidGlassMaterial
    }

    fun resolve(kind: GlassMaterialKind): GlassMaterial = when (kind) {
        GlassMaterialKind.NONE -> DisabledGlassMaterial
        GlassMaterialKind.SOFT -> SoftGlassMaterial
        GlassMaterialKind.FROSTED -> FrostedGlassMaterial
        GlassMaterialKind.ACRYLIC -> AcrylicGlassMaterial
        GlassMaterialKind.ULTRA_FROST -> UltraFrostMaterial
        GlassMaterialKind.MORPH -> MorphGlassMaterial
        GlassMaterialKind.LIQUID -> LiquidGlassMaterial
    }

    /** Every material renderer, in settings order. */
    fun all(): List<GlassMaterial> = listOf(
        SoftGlassMaterial,
        FrostedGlassMaterial,
        AcrylicGlassMaterial,
        UltraFrostMaterial,
        MorphGlassMaterial,
        LiquidGlassMaterial
    )

    /**
     * Liquid optics are only valid when the resolved material is Liquid Glass and the runtime budget
     * allows refraction. Other materials never silently receive the liquid pipeline.
     */
    fun liquidMaterialOrNull(style: BlurEngineStyle, liquidAllowed: Boolean): LiquidGlassMaterial? =
        if (liquidAllowed && resolve(style) is LiquidGlassMaterial) LiquidGlassMaterial else null

    /** The Phase 1 renderer + plan for a persisted style. */
    fun rendererFor(style: BlurEngineStyle): com.aistudio.netgate.ui.visual.materials.GlassMaterialRenderer =
        com.aistudio.netgate.ui.visual.materials.GlassMaterialRenderers.forStyle(style)
}
