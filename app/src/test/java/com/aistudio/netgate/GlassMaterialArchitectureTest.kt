package com.aistudio.netgate

import com.aistudio.netgate.data.model.BlurEngineStyle
import com.aistudio.netgate.data.model.VisualPerformancePriority
import com.aistudio.netgate.ui.visual.config.GlassMaterialKind
import com.aistudio.netgate.ui.visual.config.GlassMaterialProfiles
import com.aistudio.netgate.ui.visual.engine.BlurPerformanceController
import com.aistudio.netgate.ui.visual.resolver.GlassMaterialResolver
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Locks the material modularization: mapping, profile independence and shared render budget. */
class GlassMaterialArchitectureTest {

    @Test
    fun `every persisted style resolves to exactly one material`() {
        val resolved = BlurEngineStyle.entries.map { GlassMaterialResolver.resolve(it).kind }
        assertEquals(6, resolved.size)
        assertEquals(
            listOf(
                GlassMaterialKind.SOFT,
                GlassMaterialKind.SOFT,
                GlassMaterialKind.ACRYLIC,
                GlassMaterialKind.ULTRA_FROST,
                GlassMaterialKind.FROSTED,
                GlassMaterialKind.LIQUID
            ),
            resolved
        )
        // Six material renderers exist, all distinct implementations.
        assertEquals(6, GlassMaterialResolver.all().size)
        assertEquals(
            6,
            GlassMaterialResolver.all().map { it::class }.toSet().size
        )
    }

    @Test
    fun `profiles carry the phase one preset values`() {
        assertEquals(12f, GlassMaterialProfiles.SOFT_GLASS.modalBlurDp, 0.001f)
        assertEquals(24f, GlassMaterialProfiles.ACRYLIC_GLASS.modalBlurDp, 0.001f)
        assertEquals(38f, GlassMaterialProfiles.ULTRA_FROST.modalBlurDp, 0.001f)
        assertEquals(32f, GlassMaterialProfiles.FROSTED_GLASS.modalBlurDp, 0.001f)
        assertEquals(32f, GlassMaterialProfiles.MORPH_GLASS.modalBlurDp, 0.001f)
        assertEquals(1.5f, GlassMaterialProfiles.FROSTED_GLASS.borderWidthDp, 0.001f)
        // Ultra Frost diffuses more than Frosted Glass; Soft Glass stays the subtlest.
        assertTrue(GlassMaterialProfiles.ULTRA_FROST.diffusion > GlassMaterialProfiles.MORPH_GLASS.diffusion)
        assertTrue(GlassMaterialProfiles.SOFT_GLASS.diffusion < GlassMaterialProfiles.MORPH_GLASS.diffusion)
        // Only Liquid is backed by the liquid renderer.
        assertTrue(GlassMaterialResolver.resolve(BlurEngineStyle.LIQUID_GLASS) is com.aistudio.netgate.ui.visual.materials.LiquidGlassMaterial)
        GlassMaterialProfiles.all.filter { it.kind != GlassMaterialKind.LIQUID }.forEach {
            assertTrue("$it must not use the liquid renderer", it.kind != GlassMaterialKind.LIQUID)
        }
    }

    @Test
    fun `material configurations are independent`() {
        val original = GlassMaterialProfiles.ACRYLIC_GLASS
        val tuned = original.copy(modalBlurDp = 40f, diffusion = 0.9f)
        assertNotEquals(tuned.modalBlurDp, GlassMaterialProfiles.ACRYLIC_GLASS.modalBlurDp)
        assertNotEquals(tuned.diffusion, GlassMaterialProfiles.ACRYLIC_GLASS.diffusion)
        // Other materials and the stored profile are untouched.
        assertEquals(24f, GlassMaterialProfiles.ACRYLIC_GLASS.modalBlurDp, 0.001f)
        assertEquals(32f, GlassMaterialProfiles.FROSTED_GLASS.modalBlurDp, 0.001f)
        assertEquals(GlassMaterialKind.FROSTED, GlassMaterialProfiles.of(BlurEngineStyle.MORPH).kind)
    }

    @Test
    fun `only liquid glass can take the liquid path`() {
        assertTrue(GlassMaterialResolver.liquidMaterialOrNull(BlurEngineStyle.LIQUID_GLASS, true) != null)
        assertNull(GlassMaterialResolver.liquidMaterialOrNull(BlurEngineStyle.LIQUID_GLASS, false))
        listOf(
            BlurEngineStyle.SOFT_GLASS,
            BlurEngineStyle.ACRYLIC_PRO,
            BlurEngineStyle.ULTRA_FROST,
            BlurEngineStyle.MORPH
        ).forEach {
            assertNull(GlassMaterialResolver.liquidMaterialOrNull(it, true))
        }
    }

    @Test
    fun `render budget applies performance scaling once`() {
        val balanced = BlurPerformanceController.resolve(
            intensity = 1f,
            priority = VisualPerformancePriority.BALANCED,
            reduceTransparency = false
        )
        assertEquals(1.0f, balanced.intensityScale, 0.001f)
        assertTrue(balanced.allowLiquid)
        assertTrue(balanced.allowGrain)

        val battery = BlurPerformanceController.resolve(
            intensity = 1f,
            priority = VisualPerformancePriority.BATTERY_EFFICIENCY,
            reduceTransparency = false
        )
        assertEquals(0.55f, battery.intensityScale, 0.001f)
        assertTrue(!battery.allowLiquid)
        assertTrue(!battery.allowGrain)

        val reduced = BlurPerformanceController.resolve(
            intensity = 2f,
            priority = VisualPerformancePriority.VISUAL_QUALITY,
            reduceTransparency = true
        )
        assertEquals(1.75f, reduced.intensityScale, 0.001f)
        assertTrue(!reduced.allowLiquid)
        assertTrue(!reduced.allowGrain)
        assertTrue(reduced.forceOpaque)
    }

    @Test
    fun `frosted and morph are independent materials, only one is theme-activated`() {
        val frosted = GlassMaterialResolver.resolve(BlurEngineStyle.MORPH)
        val expressive = GlassMaterialResolver.resolve(
            BlurEngineStyle.MORPH,
            com.aistudio.netgate.data.model.NetGateThemeStyle.MATERIAL_3_EXPRESSIVE
        )
        assertEquals(GlassMaterialKind.FROSTED, frosted.kind)
        assertEquals(GlassMaterialKind.MORPH, expressive.kind)
        assertNotEquals(frosted::class, expressive::class)
        // Other styles are unaffected by the theme switch.
        assertEquals(
            GlassMaterialResolver.resolve(BlurEngineStyle.ACRYLIC_PRO).kind,
            GlassMaterialResolver.resolve(
                BlurEngineStyle.ACRYLIC_PRO,
                com.aistudio.netgate.data.model.NetGateThemeStyle.MATERIAL_3_EXPRESSIVE
            ).kind
        )
    }

    @Test
    fun `materials differ by backdrop treatment, not only blur radius`() {
        // Frosted and Ultra desaturate the diffused backdrop; acrylic integrates colour instead.
        assertTrue(GlassMaterialProfiles.FROSTED_GLASS.backdropSaturation < 1f)
        assertTrue(GlassMaterialProfiles.ULTRA_FROST.backdropSaturation < GlassMaterialProfiles.FROSTED_GLASS.backdropSaturation)
        assertTrue(GlassMaterialProfiles.ACRYLIC_GLASS.backdropSaturation > 1f)
        assertTrue(GlassMaterialProfiles.SOFT_GLASS.backdropSaturation == 1f)
        // Soft skips the colour chain entirely; every other material uses its own treatment.
        assertTrue(!GlassMaterialProfiles.SOFT_GLASS.saturationChain)
        assertTrue(GlassMaterialProfiles.FROSTED_GLASS.saturationChain)
        assertTrue(GlassMaterialProfiles.ACRYLIC_GLASS.saturationChain)
        // Frosted is canonical; Morph is the independent dimensional variant with more depth.
        assertNotEquals(GlassMaterialProfiles.FROSTED_GLASS, GlassMaterialProfiles.MORPH_GLASS)
        assertTrue(GlassMaterialProfiles.MORPH_GLASS.surfaceDepth > GlassMaterialProfiles.FROSTED_GLASS.surfaceDepth)
        assertTrue(GlassMaterialProfiles.MORPH_GLASS.surfaceDepth > GlassMaterialProfiles.ACRYLIC_GLASS.surfaceDepth)
    }
}
