package com.aistudio.netgate

import com.aistudio.netgate.data.model.BlurEngineStyle
import com.aistudio.netgate.data.model.VisualPerformancePriority
import com.aistudio.netgate.ui.theme.BlurEngineConfig
import com.aistudio.netgate.ui.theme.liquidFrostDp
import com.aistudio.netgate.ui.theme.navLiquidFrostDp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Locks the resolved optical preset table (the single authoritative configuration consumed by
 * BlurEngine, FrostedSurface/FrostedGlass, GlassTabs and the bottom navigation) and the
 * visual-performance scaling factors.
 */
class OpticalSpecificationTest {

    private data class Preset(
        val blurDp: Float,
        val tintDark: Float,
        val tintLight: Float,
        val frost: Float,
        val grain: Float,
        val refraction: Float,
        val dispersion: Float,
        val highlight: Float,
        val borderDp: Float
    )

    private fun assertPreset(style: BlurEngineStyle, p: Preset) {
        assertEquals("$style modal blur", p.blurDp, style.modalBlurDp, 0.001f)
        assertEquals("$style tint dark", p.tintDark, style.tintAlphaDark, 0.001f)
        assertEquals("$style tint light", p.tintLight, style.tintAlphaLight, 0.001f)
        assertEquals("$style frost", p.frost, style.frostVeilStrength, 0.001f)
        assertEquals("$style grain", p.grain, style.grainStrength, 0.001f)
        assertEquals("$style refraction", p.refraction, style.refractionFactor, 0.001f)
        assertEquals("$style dispersion", p.dispersion, style.dispersionFactor, 0.001f)
        assertEquals("$style highlight", p.highlight, style.highlightStrength, 0.001f)
        assertEquals("$style border", p.borderDp, style.borderWidthDp, 0.001f)
    }

    @Test
    fun `presets match the reconciled optical specification`() {
        assertPreset(BlurEngineStyle.OFF, Preset(0f, 0.92f, 0.94f, 0f, 0f, 0f, 0f, 0f, 1.0f))
        assertPreset(BlurEngineStyle.SOFT_GLASS, Preset(12f, 0.78f, 0.82f, 0.05f, 0.03f, 0f, 0f, 0.30f, 1.0f))
        assertPreset(BlurEngineStyle.ACRYLIC_PRO, Preset(24f, 0.68f, 0.74f, 0.10f, 0.06f, 0f, 0f, 0.55f, 1.2f))
        assertPreset(BlurEngineStyle.ULTRA_FROST, Preset(38f, 0.58f, 0.65f, 0.22f, 0.11f, 0f, 0f, 0.75f, 1.4f))
        assertPreset(BlurEngineStyle.MORPH, Preset(32f, 0.60f, 0.68f, 0.12f, 0.08f, 0.45f, 0.50f, 0.85f, 1.5f))
    }

    @Test
    fun `liquid glass keeps its recovered refractive recipe and never leaks into other presets`() {
        val liquid = BlurEngineStyle.LIQUID_GLASS
        // VERIFY cells recovered from the established Liquid Glass / Fletch liquid recipe.
        assertEquals(34f, liquid.modalBlurDp, 0.001f)
        assertEquals(0.48f, liquid.tintAlphaDark, 0.001f)
        assertEquals(0.56f, liquid.tintAlphaLight, 0.001f)
        assertEquals(0.04f, liquid.frostVeilStrength, 0.001f)
        assertEquals(0.10f, liquid.grainStrength, 0.001f)
        assertEquals(1.22f, liquid.refractionFactor, 0.001f)
        assertEquals(1.25f, liquid.dispersionFactor, 0.001f)
        assertEquals(1.35f, liquid.highlightStrength, 0.001f)
        assertEquals(1.35f, liquid.borderWidthDp, 0.001f)

        // Genuine optics remain exclusive to Liquid Glass; Morph is the only other refractive preset.
        BlurEngineStyle.entries.filter { it != BlurEngineStyle.LIQUID_GLASS && it != BlurEngineStyle.MORPH }
            .forEach {
                assertEquals("$it must not refract", 0f, it.refractionFactor, 0.001f)
                assertEquals("$it must not disperse", 0f, it.dispersionFactor, 0.001f)
            }
        assertTrue(liquid.refractionFactor > BlurEngineStyle.MORPH.refractionFactor)
        assertTrue(liquid.dispersionFactor > BlurEngineStyle.MORPH.dispersionFactor)
    }

    @Test
    fun `material identities survive reconciliation`() {
        // Subtle -> acrylic -> heavy diffusion ordering on modal blur and frost.
        assertTrue(BlurEngineStyle.SOFT_GLASS.modalBlurDp < BlurEngineStyle.ACRYLIC_PRO.modalBlurDp)
        assertTrue(BlurEngineStyle.ACRYLIC_PRO.modalBlurDp < BlurEngineStyle.ULTRA_FROST.modalBlurDp)
        assertTrue(BlurEngineStyle.SOFT_GLASS.frostVeilStrength < BlurEngineStyle.ACRYLIC_PRO.frostVeilStrength)
        assertTrue(BlurEngineStyle.ACRYLIC_PRO.frostVeilStrength < BlurEngineStyle.ULTRA_FROST.frostVeilStrength)
        assertTrue(BlurEngineStyle.ULTRA_FROST.grainStrength > BlurEngineStyle.SOFT_GLASS.grainStrength)
        assertTrue(BlurEngineStyle.MORPH.saturationBoost > BlurEngineStyle.ACRYLIC_PRO.saturationBoost)
        assertEquals(0f, BlurEngineStyle.OFF.modalBlurDp, 0.001f)
        assertEquals(0f, BlurEngineStyle.OFF.grainStrength, 0.001f)
        assertEquals(0f, BlurEngineStyle.OFF.highlightStrength, 0.001f)

        val signatures = BlurEngineStyle.entries.map {
            "${it.modalBlurDp}_${it.tintAlphaDark}_${it.tintAlphaLight}_${it.frostVeilStrength}_" +
                "${it.grainStrength}_${it.refractionFactor}_${it.dispersionFactor}_" +
                "${it.highlightStrength}_${it.borderWidthDp}"
        }
        assertEquals(7, signatures.toSet().size)
    }

    @Test
    fun `performance priorities match the reconciled scaling table`() {
        VisualPerformancePriority.BALANCED.let {
            assertEquals(1.0f, it.blurRadiusScale, 0.001f)
            assertEquals(1.0f, it.saturationBoostScale, 0.001f)
            assertEquals(1.00f, it.glowMultiplier, 0.001f)
        }
        VisualPerformancePriority.BATTERY_EFFICIENCY.let {
            assertEquals(0.55f, it.blurRadiusScale, 0.001f)
            assertEquals(0.90f, it.saturationBoostScale, 0.001f)
            assertEquals(0.40f, it.glowMultiplier, 0.001f)
        }
        VisualPerformancePriority.VISUAL_QUALITY.let {
            assertEquals(1.18f, it.blurRadiusScale, 0.001f)
            assertEquals(1.06f, it.saturationBoostScale, 0.001f)
            assertEquals(1.15f, it.glowMultiplier, 0.001f)
        }
        // Defaults stay BALANCED / Fletch Liquid Glass; persisted choices are never overridden here.
        assertEquals(VisualPerformancePriority.BALANCED, BlurEngineConfig().performancePriority)
        assertEquals(BlurEngineStyle.LIQUID_GLASS, BlurEngineConfig().style)
    }

    @Test
    fun `nav and liquid frost radii stay derived from the preset`() {
        assertEquals(0f, BlurEngineStyle.OFF.navLiquidFrostDp(1f).value, 0.001f)
        assertEquals(0f, BlurEngineStyle.OFF.liquidFrostDp(1f).value, 0.001f)
        BlurEngineStyle.entries.filter { it != BlurEngineStyle.OFF }.forEach {
            assertTrue("$it nav frost must stay below card frost",
                it.navLiquidFrostDp(1f).value < it.liquidFrostDp(1f).value)
        }
        assertEquals(24f * 1.4f, BlurEngineStyle.MORPH.liquidFrostDp(1.4f).value, 0.1f)
    }
}
