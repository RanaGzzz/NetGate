package com.aistudio.netgate.ui.visual.resolver

import com.aistudio.netgate.data.model.BlurEngineStyle
import com.aistudio.netgate.data.model.NetGateThemeStyle
import com.aistudio.netgate.ui.visual.config.GlassMaterialKind
import com.aistudio.netgate.ui.visual.materials.AcrylicGlassMaterial
import com.aistudio.netgate.ui.visual.materials.FrostedGlassMaterial
import com.aistudio.netgate.ui.visual.materials.GlassMaterial
import com.aistudio.netgate.ui.visual.materials.LiquidGlassMaterial
import com.aistudio.netgate.ui.visual.materials.MorphGlassMaterial
import com.aistudio.netgate.ui.visual.materials.SoftGlassMaterial
import com.aistudio.netgate.ui.visual.materials.UltraFrostMaterial

/**
 * Maps the persisted [BlurEngineStyle] (the user preference owned by the settings layer) to exactly
 * one material renderer. This is the only mapping in the app: components must not branch on style
 * to pick rendering behaviour themselves.
 *
 * OFF keeps rendering non-blurred glass through [SoftGlassMaterial]'s pipeline (the engine disables
 * blur for OFF), so no material is ever missing or silently remapped.
 */
object GlassMaterialResolver {

    fun resolve(
        style: BlurEngineStyle,
        themeStyle: NetGateThemeStyle? = null
    ): GlassMaterial = when (style) {
        BlurEngineStyle.OFF,
        BlurEngineStyle.SOFT_GLASS -> SoftGlassMaterial
        BlurEngineStyle.ACRYLIC_PRO -> AcrylicGlassMaterial
        BlurEngineStyle.ULTRA_FROST -> UltraFrostMaterial
        // The persisted "Frosted Glass" preset is canonical frosted glass. Under the expressive
        // theme the same preset renders as its dimensional Morph variant, so both materials are
        // reachable without inventing a new glass style or changing saved preferences.
        BlurEngineStyle.MORPH ->
            if (themeStyle == NetGateThemeStyle.MATERIAL_3_EXPRESSIVE) MorphGlassMaterial
            else FrostedGlassMaterial
        BlurEngineStyle.LIQUID_GLASS -> LiquidGlassMaterial
    }

    fun resolve(kind: GlassMaterialKind): GlassMaterial = when (kind) {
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
}
