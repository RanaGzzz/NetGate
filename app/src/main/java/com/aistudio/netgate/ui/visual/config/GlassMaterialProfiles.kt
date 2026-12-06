package com.aistudio.netgate.ui.visual.config

import androidx.compose.runtime.Immutable
import com.aistudio.netgate.data.model.BlurEngineStyle
import com.aistudio.netgate.ui.theme.liquidFrostDp
import com.aistudio.netgate.ui.theme.navLiquidFrostDp

/**
 * Identity of a rendering material. One material == one renderer implementation, not a preset
 * opacity: the type decides which optical pipeline (plain diffusion, acrylic color chain,
 * dimensional gradients, Fletch liquid optics) is applied on top of the shared engine.
 */
enum class GlassMaterialKind { NONE, SOFT, FROSTED, ACRYLIC, ULTRA_FROST, MORPH, LIQUID }

/**
 * Resolved optical configuration for one material.
 *
 * The shared Phase 1 preset table ([BlurEngineStyle]) remains the single authoritative source for
 * radii / tint / frost / grain / refraction / dispersion / highlight / border. Every value below is
 * copied out of exactly one preset, so no material can silently affect another one; the remaining
 * fields are material-only rendering switches and depth, which presets intentionally do not own.
 *
 * Only properties actually consumed by the material's renderer are exposed here.
 */
@Immutable
data class GlassMaterialProfile(
    val kind: GlassMaterialKind,
    val style: BlurEngineStyle,
    val displayName: String,
    val modalBlurDp: Float,
    val cardFrostDp: Float,
    val navFrostDp: Float,
    val ambientBlurDp: Float,
    val tintAlphaDark: Float,
    val tintAlphaLight: Float,
    val saturation: Float,
    val diffusion: Float,
    val grain: Float,
    val refraction: Float,
    val dispersion: Float,
    val edgeLighting: Float,
    val borderWidthDp: Float,
    val surfaceDepth: Float,
    val saturationChain: Boolean,
    /** Material-specific saturation treatment of the diffused backdrop (not the preset value). */
    val backdropSaturation: Float,
    val globalDepthTintDark: Float,
    val globalDepthTintLight: Float,
) {
    fun tintAlpha(isDark: Boolean): Float = if (isDark) tintAlphaDark else tintAlphaLight

    fun globalDepthTintAlpha(isDark: Boolean): Float = if (isDark) globalDepthTintDark else globalDepthTintLight

    /** Compatibility alias for callers that request a single (dark) depth-tint value. */
    val globalDepthTintAlpha: Float get() = globalDepthTintDark

    /** Card/backdrop diffusion scaled by the user intensity and the performance budget. */
    fun scaledCardFrost(intensityScale: Float): Float = (cardFrostDp * intensityScale).coerceAtLeast(0f)

    /** Foreground layering strength for the material's own signature drawing. */
    fun signatureStrength(intensityScale: Float): Float =
        (surfaceDepth * intensityScale).coerceIn(0f, 1.2f)
}

/**
 * The six independent material configurations. Each entry derives from its own preset; changing one
 * entry (or one preset) cannot modify another material.
 */
object GlassMaterialProfiles {

    private fun profile(
        kind: GlassMaterialKind,
        style: BlurEngineStyle,
        displayName: String,
        surfaceDepth: Float,
        saturationChain: Boolean,
        backdropSaturation: Float,
        globalDepthTintDark: Float = 0f,
        globalDepthTintLight: Float = 0f,
        cardFrostOverride: Float? = null,
        navFrostOverride: Float? = null,
        ambientBlurOverride: Float? = null,
    ) = GlassMaterialProfile(
        kind = kind,
        style = style,
        displayName = displayName,
        modalBlurDp = style.modalBlurDp,
        cardFrostDp = cardFrostOverride ?: style.liquidFrostDp(1f).value,
        navFrostDp = navFrostOverride ?: style.navLiquidFrostDp(1f).value,
        ambientBlurDp = ambientBlurOverride ?: style.liquidFrostDp(1f).value,
        tintAlphaDark = style.tintAlphaDark,
        tintAlphaLight = style.tintAlphaLight,
        saturation = style.saturationBoost,
        diffusion = style.frostVeilStrength,
        grain = style.grainStrength,
        refraction = style.refractionFactor,
        dispersion = style.dispersionFactor,
        edgeLighting = style.highlightStrength,
        borderWidthDp = style.borderWidthDp,
        surfaceDepth = surfaceDepth,
        saturationChain = saturationChain,
        backdropSaturation = backdropSaturation,
        globalDepthTintDark = globalDepthTintDark,
        globalDepthTintLight = globalDepthTintLight,
    )

    val SOFT_GLASS = profile(
        kind = GlassMaterialKind.SOFT,
        style = BlurEngineStyle.SOFT_GLASS,
        displayName = "Soft Glass",
        surfaceDepth = 0.05f,
        saturationChain = false,
        backdropSaturation = 1.00f,
        globalDepthTintDark = 0.080f,
        globalDepthTintLight = 0.055f,
    )

    val FROSTED_GLASS = profile(
        kind = GlassMaterialKind.FROSTED,
        style = BlurEngineStyle.FROSTED_GLASS,
        displayName = "Frosted Glass",
        surfaceDepth = 0.18f,
        saturationChain = true,
        backdropSaturation = 0.62f,
        globalDepthTintDark = 0.080f,
        globalDepthTintLight = 0.055f,
    )

    val ACRYLIC_GLASS = profile(
        kind = GlassMaterialKind.ACRYLIC,
        style = BlurEngineStyle.ACRYLIC_PRO,
        displayName = "Acrylic",
        surfaceDepth = 0.12f,
        saturationChain = true,
        backdropSaturation = BlurEngineStyle.ACRYLIC_PRO.saturationBoost,
        globalDepthTintDark = 0.080f,
        globalDepthTintLight = 0.055f,
    )

    val ULTRA_FROST = profile(
        kind = GlassMaterialKind.ULTRA_FROST,
        style = BlurEngineStyle.ULTRA_FROST,
        displayName = "Ultra Frost",
        surfaceDepth = 0.08f,
        saturationChain = true,
        backdropSaturation = 0.42f,
        globalDepthTintDark = 0.080f,
        globalDepthTintLight = 0.055f,
    )

    val MORPH_GLASS = profile(
        kind = GlassMaterialKind.MORPH,
        style = BlurEngineStyle.MORPH,
        displayName = "Morph Glass",
        surfaceDepth = 0.28f,
        saturationChain = true,
        backdropSaturation = 0.90f,
        globalDepthTintDark = 0.080f,
        globalDepthTintLight = 0.055f,
    )

    val LIQUID_GLASS = profile(
        kind = GlassMaterialKind.LIQUID,
        style = BlurEngineStyle.LIQUID_GLASS,
        displayName = "Liquid Glass",
        surfaceDepth = 0.34f,
        saturationChain = true,
        backdropSaturation = 1.38f,
        globalDepthTintDark = 0.030f,
        globalDepthTintLight = 0.040f,
        cardFrostOverride = 8f,
        navFrostOverride = 6f,
        ambientBlurOverride = 8f,
    )

    val DISABLED = profile(
        kind = GlassMaterialKind.NONE,
        style = BlurEngineStyle.OFF,
        displayName = "Disabled",
        surfaceDepth = 0f,
        saturationChain = false,
        backdropSaturation = 1.00f,
        globalDepthTintDark = 0f,
        globalDepthTintLight = 0f,
    )

    val all: List<GlassMaterialProfile> = listOf(
        SOFT_GLASS,
        FROSTED_GLASS,
        ACRYLIC_GLASS,
        ULTRA_FROST,
        MORPH_GLASS,
        LIQUID_GLASS
    )

    fun of(kind: GlassMaterialKind): GlassMaterialProfile = when (kind) {
        GlassMaterialKind.NONE -> DISABLED
        GlassMaterialKind.SOFT -> SOFT_GLASS
        GlassMaterialKind.FROSTED -> FROSTED_GLASS
        GlassMaterialKind.ACRYLIC -> ACRYLIC_GLASS
        GlassMaterialKind.ULTRA_FROST -> ULTRA_FROST
        GlassMaterialKind.MORPH -> MORPH_GLASS
        GlassMaterialKind.LIQUID -> LIQUID_GLASS
    }

    fun of(style: BlurEngineStyle): GlassMaterialProfile = when (style) {
        BlurEngineStyle.OFF -> DISABLED
        BlurEngineStyle.SOFT_GLASS -> SOFT_GLASS
        BlurEngineStyle.FROSTED_GLASS -> FROSTED_GLASS
        BlurEngineStyle.ACRYLIC_PRO -> ACRYLIC_GLASS
        BlurEngineStyle.ULTRA_FROST -> ULTRA_FROST
        BlurEngineStyle.MORPH -> MORPH_GLASS
        BlurEngineStyle.LIQUID_GLASS -> LIQUID_GLASS
    }
}
