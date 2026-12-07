package com.aistudio.netgate

import androidx.compose.ui.graphics.Color
import com.aistudio.netgate.data.model.BlurEngineStyle
import com.aistudio.netgate.ui.visual.config.GlassMaterialKind
import com.aistudio.netgate.ui.visual.config.GlassMaterialProfiles
import com.aistudio.netgate.ui.visual.engine.BlurProcessing
import com.aistudio.netgate.ui.visual.engine.BlurQuality
import com.aistudio.netgate.ui.visual.materials.GlassCompositeLayer
import com.aistudio.netgate.ui.visual.materials.GlassMaterialRenderers
import com.aistudio.netgate.ui.visual.materials.GlassSignature
import com.aistudio.netgate.ui.visual.materials.LiquidGlassMaterial
import com.aistudio.netgate.ui.visual.resolver.GlassFallbackResolver
import com.aistudio.netgate.ui.visual.resolver.GlassMaterialResolver
import com.aistudio.netgate.ui.visual.resolver.GlassRenderPath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/** Phase 2: each material renders a materially distinct, independently configurable result. */
class MaterialRenderingPhase2Test {

    private val frosted = GlassMaterialRenderers.forKind(GlassMaterialKind.FROSTED).plan()
    private val ultra = GlassMaterialRenderers.forKind(GlassMaterialKind.ULTRA_FROST).plan()
    private val acrylic = GlassMaterialRenderers.forKind(GlassMaterialKind.ACRYLIC).plan()
    private val morph = GlassMaterialRenderers.forKind(GlassMaterialKind.MORPH).plan()
    private val liquid = GlassMaterialRenderers.forKind(GlassMaterialKind.LIQUID).plan()

    @Test
    fun `frosted and ultra differ in diffusion, texture and opacity`() {
        assertTrue("Ultra must diffuse more", ultra.diffusion > frosted.diffusion)
        assertTrue("Ultra must have more texture", ultra.texture > frosted.texture)
        assertTrue("Ultra must scatter more", ultra.lighting > frosted.lighting)
        assertTrue("Ultra must be wider", ultra.blurRadiusDp > frosted.blurRadiusDp)
        assertTrue("Ultra must desaturate more", ultra.backdropSaturation < frosted.backdropSaturation)
        assertNotEquals(ultra.surfaceOpacity, frosted.surfaceOpacity)
    }

    @Test
    fun `acrylic blends colour and has its own texture and lighting`() {
        assertTrue("Acrylic must boost backdrop colour", acrylic.backdropSaturation > 1f)
        assertTrue(acrylic.saturationChain)
        assertTrue(acrylic.texture > 0f)
        assertTrue(acrylic.lighting > 0f)
        assertNotEquals(acrylic.blurRadiusDp, frosted.blurRadiusDp)
        assertTrue(acrylic.layers.contains(GlassCompositeLayer.TINT))
        assertTrue(acrylic.layers.contains(GlassCompositeLayer.LIGHTING))
    }

    @Test
    fun `morph layers optics on top of dimensional diffusion`() {
        assertTrue(morph.layers.contains(GlassCompositeLayer.OPTICAL))
        assertTrue(morph.layers.contains(GlassCompositeLayer.DIFFUSION))
        assertTrue(morph.lighting > acrylic.lighting)
        assertTrue(morph.blurRadiusDp >= frosted.blurRadiusDp)
        assertFalse(morph.layers.contains(GlassCompositeLayer.SURFACE_TEXTURE).not())
    }

    @Test
    fun `liquid keeps fletch optics and its recipe`() {
        val renderer = GlassMaterialRenderers.forKind(GlassMaterialKind.LIQUID)
        assertSame(LiquidGlassMaterial, renderer.material)
        assertTrue(liquid.layers.contains(GlassCompositeLayer.OPTICAL))
        val recipe = LiquidGlassMaterial.liquidRecipe(
            tint = Color.White,
            intensityScale = 1f
        )
        assertTrue("Fletch refraction must stay active", recipe.refraction > 0f)
        assertTrue("Fletch dispersion must stay active", recipe.dispersion > 0f)
    }

    @Test
    fun `none performs no blur texture or optical work`() {
        val none = GlassMaterialRenderers.forKind(GlassMaterialKind.NONE).plan()
        assertEquals(0f, none.blurRadiusDp, 0.001f)
        assertEquals(0f, none.diffusion, 0.001f)
        assertEquals(0f, none.texture, 0.001f)
        assertEquals(0f, none.lighting, 0.001f)
        assertTrue(none.layers.isEmpty())
        assertEquals(GlassMaterialKind.NONE, none.kind)
    }

    @Test
    fun `soft glass is the lighter frosted preset and aliases frosted renderer`() {
        val softProfile = GlassMaterialProfiles.SOFT_GLASS
        assertTrue(softProfile.modalBlurDp < frosted.blurRadiusDp)
        assertTrue(softProfile.diffusion < GlassMaterialProfiles.FROSTED_GLASS.diffusion)
        assertSame(
            GlassMaterialRenderers.forKind(GlassMaterialKind.FROSTED),
            GlassMaterialRenderers.forKind(GlassMaterialKind.SOFT)
        )
        assertSame(
            GlassMaterialResolver.rendererFor(BlurEngineStyle.FROSTED_GLASS),
            GlassMaterialResolver.rendererFor(BlurEngineStyle.SOFT_GLASS)
        )
    }

    @Test
    fun `blur tint transparency saturation lighting and texture are independent`() {
        val base = frosted
        // Changing one setting must not move the others.
        val warmer = base.copy(tintAlphaDark = 0.9f)
        assertEquals(base.blurRadiusDp, warmer.blurRadiusDp, 0.001f)
        assertEquals(base.blurQuality, warmer.blurQuality)
        assertEquals(base.texture, warmer.texture, 0.001f)

        val stronger = base.copy(blurRadiusDp = 60f, blurQuality = BlurQuality.ULTRA)
        assertEquals(base.tintAlphaDark, stronger.tintAlphaDark, 0.001f)
        assertEquals(base.surfaceOpacity, stronger.surfaceOpacity, 0.001f)

        val textured = base.copy(texture = 0.5f)
        assertEquals(base.lighting, textured.lighting, 0.001f)
        assertEquals(base.diffusion, textured.diffusion, 0.001f)

        val transparent = base.copy(surfaceOpacity = 0.6f)
        assertEquals(base.tintAlphaLight, transparent.tintAlphaLight, 0.001f)
        assertEquals(base.backdropSaturation, transparent.backdropSaturation, 0.001f)
    }

    @Test
    fun `signature effect knobs default to neutral and stay independent`() {
        val signature = GlassSignature(
            isDark = true,
            accent = Color.Red,
            secondary = Color.Blue,
            motionProgress = { 0f },
            intensityScale = 1f
        )
        assertEquals(1f, signature.tintStrength, 0.001f)
        assertEquals(1f, signature.transparency, 0.001f)
        assertEquals(1f, signature.saturation, 0.001f)
        assertEquals(1f, signature.lighting, 0.001f)
        assertEquals(1f, signature.texture, 0.001f)

        val tinted = signature.copy(tintStrength = 0.4f)
        assertEquals(1f, tinted.lighting, 0.001f)
        assertEquals(1f, tinted.texture, 0.001f)
    }

    @Test
    fun `runtime style switching selects six distinct material plans`() {
        val plans = BlurEngineStyle.entries.map { style ->
            GlassMaterialResolver.rendererFor(style).plan()
        }
        assertEquals(7, plans.size)
        assertEquals(6, plans.map { it.kind }.toSet().size)
        // Soft aliases Frosted exactly.
        assertEquals(
            plans[BlurEngineStyle.SOFT_GLASS.ordinal].kind,
            plans[BlurEngineStyle.FROSTED_GLASS.ordinal].kind
        )
    }

    @Test
    fun `blur quality stays compatible with fallback and diagnostics`() {
        listOf(frosted, ultra, acrylic, morph, liquid).forEach { plan ->
            val config = com.aistudio.netgate.ui.visual.engine.BlurProcessingConfig(
                radiusPx = plan.blurRadiusDp,
                saturation = plan.backdropSaturation,
                saturationChain = plan.saturationChain,
                quality = plan.blurQuality
            )
            assertTrue(BlurProcessing.backendId(config).isNotBlank())
        }
        val fallback = GlassFallbackResolver.resolve(
            requestedStyle = BlurEngineStyle.FROSTED_GLASS,
            blurSupported = false,
            nativeCaptureAvailable = true
        )
        assertEquals(GlassRenderPath.TINT_ONLY, fallback.path)
        assertTrue(fallback.fallbackActive)
    }
}
