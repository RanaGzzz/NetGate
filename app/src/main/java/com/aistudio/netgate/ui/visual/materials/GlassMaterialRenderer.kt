package com.aistudio.netgate.ui.visual.materials

import androidx.compose.runtime.Immutable
import com.aistudio.netgate.data.model.BlurEngineStyle
import com.aistudio.netgate.ui.visual.config.GlassMaterialKind
import com.aistudio.netgate.ui.visual.config.GlassMaterialProfile
import com.aistudio.netgate.ui.visual.config.GlassMaterialProfiles
import com.aistudio.netgate.ui.visual.engine.BlurQuality

/** Independent compositing responsibilities. A material opts into the layers it needs. */
enum class GlassCompositeLayer {
    /** The processed backdrop pixels. */
    BACKDROP,
    /** Material tint washed over the backdrop. */
    TINT,
    /** Surface transparency/opacity. */
    TRANSPARENCY,
    /** Material-specific diffusion (frost veil). */
    DIFFUSION,
    /** Edge/rim lighting and highlights. */
    LIGHTING,
    /** Grain/noise/surface texture. */
    SURFACE_TEXTURE,
    /** Refraction, dispersion and other optical effects. */
    OPTICAL,
    /** Shape clipping and border. */
    CLIP_BORDER
}

/** How a material wants the shared engine to render it. */
@Immutable
data class MaterialRenderPlan(
    val kind: GlassMaterialKind,
    val blurQuality: BlurQuality,
    /** Backdrop blur radius in dp; independent of tint/opacity. */
    val blurRadiusDp: Float,
    val saturationChain: Boolean,
    val backdropSaturation: Float,
    /** Tint/opacity are independent of blur strength. */
    val tintAlphaDark: Float,
    val tintAlphaLight: Float,
    /** Material surface opacity (1 = opaque), derived per material, not a blur stand-in. */
    val surfaceOpacity: Float,
    val diffusion: Float,
    val lighting: Float,
    val texture: Float,
    val layers: Set<GlassCompositeLayer>
) {
    fun tintAlpha(isDark: Boolean): Float = if (isDark) tintAlphaDark else tintAlphaLight

    /**
     * Normalised per-effect multipliers consumed by the shared compositor signature. They are
     * derived from this plan only, so tint, transparency, saturation, lighting and texture stay
     * independently configurable and no material reads another material's values.
     */
    fun signatureKnobs(isDark: Boolean): MaterialSignatureKnobs = MaterialSignatureKnobs(
        tint = (tintAlpha(isDark) / 0.70f).coerceIn(0.5f, 1.4f),
        transparency = surfaceOpacity.coerceIn(0f, 1f),
        saturation = (backdropSaturation / 1.20f).coerceIn(0.3f, 1.4f),
        lighting = (lighting / 0.70f).coerceIn(0f, 1.5f),
        texture = (texture / 0.11f).coerceIn(0f, 1.5f)
    )
}

@Immutable
data class MaterialSignatureKnobs(
    val tint: Float,
    val transparency: Float,
    val saturation: Float,
    val lighting: Float,
    val texture: Float
)

/**
 * A material renderer. The renderer owns only the material's optical signature and its rendering
 * plan; backdrop capture, blur processing and the shared compositor stay engine-owned.
 */
interface GlassMaterialRenderer {
    val kind: GlassMaterialKind
    val material: GlassMaterial

    fun plan(profile: GlassMaterialProfile = material.profile): MaterialRenderPlan
}

private fun plan(
    kind: GlassMaterialKind,
    quality: BlurQuality,
    profile: GlassMaterialProfile,
    includeBackdrop: Boolean = true,
    includeOptical: Boolean = false,
    includeTexture: Boolean = true
): MaterialRenderPlan {
    val layers = buildSet {
        if (includeBackdrop) add(GlassCompositeLayer.BACKDROP)
        add(GlassCompositeLayer.TINT)
        add(GlassCompositeLayer.TRANSPARENCY)
        if (profile.diffusion > 0f) add(GlassCompositeLayer.DIFFUSION)
        if (profile.edgeLighting > 0f) add(GlassCompositeLayer.LIGHTING)
        if (includeTexture && profile.grain > 0f) add(GlassCompositeLayer.SURFACE_TEXTURE)
        if (includeOptical) add(GlassCompositeLayer.OPTICAL)
        add(GlassCompositeLayer.CLIP_BORDER)
    }
    return MaterialRenderPlan(
        kind = kind,
        blurQuality = quality,
        blurRadiusDp = profile.modalBlurDp,
        saturationChain = profile.saturationChain,
        backdropSaturation = profile.backdropSaturation,
        tintAlphaDark = profile.tintAlphaDark,
        tintAlphaLight = profile.tintAlphaLight,
        surfaceOpacity = (1f - profile.tintAlphaDark * 0.5f).coerceIn(0.5f, 1f),
        diffusion = profile.diffusion,
        lighting = profile.edgeLighting,
        texture = profile.grain,
        layers = layers
    )
}

object NoneMaterialRenderer : GlassMaterialRenderer {
    override val kind: GlassMaterialKind = GlassMaterialKind.NONE
    override val material: GlassMaterial = DisabledGlassMaterial

    override fun plan(profile: GlassMaterialProfile): MaterialRenderPlan = MaterialRenderPlan(
        kind = kind,
        blurQuality = BlurQuality.DRAFT,
        blurRadiusDp = 0f,
        saturationChain = false,
        backdropSaturation = 1f,
        tintAlphaDark = profile.tintAlphaDark,
        tintAlphaLight = profile.tintAlphaLight,
        surfaceOpacity = 1f,
        diffusion = 0f,
        lighting = 0f,
        texture = 0f,
        layers = emptySet()
    )
}

object FrostedGlassRenderer : GlassMaterialRenderer {
    override val kind: GlassMaterialKind = GlassMaterialKind.FROSTED
    override val material: GlassMaterial = FrostedGlassMaterial

    override fun plan(profile: GlassMaterialProfile): MaterialRenderPlan =
        plan(kind, BlurQuality.BALANCED, profile)
}

object UltraFrostRenderer : GlassMaterialRenderer {
    override val kind: GlassMaterialKind = GlassMaterialKind.ULTRA_FROST
    override val material: GlassMaterial = UltraFrostMaterial

    override fun plan(profile: GlassMaterialProfile): MaterialRenderPlan =
        plan(kind, BlurQuality.ULTRA, profile)
}

object AcrylicGlassRenderer : GlassMaterialRenderer {
    override val kind: GlassMaterialKind = GlassMaterialKind.ACRYLIC
    override val material: GlassMaterial = AcrylicGlassMaterial

    override fun plan(profile: GlassMaterialProfile): MaterialRenderPlan =
        plan(kind, BlurQuality.HIGH, profile)
}

object MorphGlassRenderer : GlassMaterialRenderer {
    override val kind: GlassMaterialKind = GlassMaterialKind.MORPH
    override val material: GlassMaterial = MorphGlassMaterial

    override fun plan(profile: GlassMaterialProfile): MaterialRenderPlan =
        plan(kind, BlurQuality.HIGH, profile, includeOptical = true)
}

object LiquidGlassRenderer : GlassMaterialRenderer {
    override val kind: GlassMaterialKind = GlassMaterialKind.LIQUID
    override val material: GlassMaterial = LiquidGlassMaterial

    override fun plan(profile: GlassMaterialProfile): MaterialRenderPlan = MaterialRenderPlan(
        kind = kind,
        blurQuality = BlurQuality.HIGH,
        blurRadiusDp = profile.modalBlurDp,
        saturationChain = profile.saturationChain,
        backdropSaturation = profile.backdropSaturation,
        tintAlphaDark = profile.tintAlphaDark,
        tintAlphaLight = profile.tintAlphaLight,
        surfaceOpacity = (1f - profile.tintAlphaDark * 0.5f).coerceIn(0.5f, 1f),
        diffusion = profile.diffusion,
        lighting = profile.edgeLighting,
        texture = profile.grain,
        layers = setOf(
            GlassCompositeLayer.BACKDROP,
            GlassCompositeLayer.TINT,
            GlassCompositeLayer.TRANSPARENCY,
            GlassCompositeLayer.DIFFUSION,
            GlassCompositeLayer.LIGHTING,
            GlassCompositeLayer.SURFACE_TEXTURE,
            GlassCompositeLayer.OPTICAL,
            GlassCompositeLayer.CLIP_BORDER
        )
    )
}

/**
 * Single registry mapping material kind -> renderer for the six selectable materials:
 * None, Frosted Glass, Ultra Frost, Acrylic Glass, Morph Glass and Liquid Glass.
 *
 * Soft Glass is deliberately NOT an independent material. It is the legacy lighter-intensity
 * preset of Frosted Glass kept for saved-preference migration, so it aliases the Frosted
 * renderer instead of owning a separate renderer.
 */
object GlassMaterialRenderers {
    private val renderers = listOf(
        NoneMaterialRenderer,
        FrostedGlassRenderer,
        AcrylicGlassRenderer,
        UltraFrostRenderer,
        MorphGlassRenderer,
        LiquidGlassRenderer
    )

    fun forKind(kind: GlassMaterialKind): GlassMaterialRenderer =
        if (kind == GlassMaterialKind.SOFT) {
            FrostedGlassRenderer
        } else {
            renderers.first { it.kind == kind }
        }

    fun forStyle(style: BlurEngineStyle): GlassMaterialRenderer =
        forKind(GlassMaterialProfiles.of(style).kind)

    fun all(): List<GlassMaterialRenderer> = renderers
}
