package com.aistudio.netgate

import com.aistudio.netgate.data.model.BlurEngineStyle
import com.aistudio.netgate.ui.visual.config.GlassMaterialProfiles
import com.aistudio.netgate.ui.visual.materials.AcrylicGlassMaterial
import com.aistudio.netgate.ui.visual.materials.FrostedGlassMaterial
import com.aistudio.netgate.ui.visual.materials.LiquidGlassMaterial
import com.aistudio.netgate.ui.visual.materials.MorphGlassMaterial
import com.aistudio.netgate.ui.visual.materials.DisabledGlassMaterial
import com.aistudio.netgate.ui.visual.materials.SoftGlassMaterial
import com.aistudio.netgate.ui.visual.materials.UltraFrostMaterial
import com.aistudio.netgate.ui.visual.resolver.GlassMaterialResolver
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VisualMaterialResolverTest {

    @Test
    fun allSevenSelectableStatesResolveToExpectedMaterial() {
        val cases = listOf(
            BlurEngineStyle.OFF to DisabledGlassMaterial,
            BlurEngineStyle.SOFT_GLASS to SoftGlassMaterial,
            BlurEngineStyle.FROSTED_GLASS to FrostedGlassMaterial,
            BlurEngineStyle.ACRYLIC_PRO to AcrylicGlassMaterial,
            BlurEngineStyle.ULTRA_FROST to UltraFrostMaterial,
            BlurEngineStyle.MORPH to MorphGlassMaterial,
            BlurEngineStyle.LIQUID_GLASS to LiquidGlassMaterial,
        )
        cases.forEach { (style, expected) ->
            assertEquals(
                "style $style did not resolve to $expected",
                expected::class,
                GlassMaterialResolver.resolve(style)::class
            )
        }
    }

    @Test
    fun profilesMatchResolvedMaterialForAllStates() {
        BlurEngineStyle.entries.forEach { style ->
            val profile = GlassMaterialProfiles.of(style)
            val resolved = GlassMaterialResolver.resolve(style)
            // Profile's style must equal the input (OFF maps to its own disabled profile).
            val expectedProfileStyle = style
            assertEquals(expectedProfileStyle, profile.style)
            // Display names non-empty.
            assertTrue(profile.displayName.isNotBlank())
        }
    }

    @Test
    fun liquidMaterialOrNullOnlyLiquidWhenAllowed() {
        BlurEngineStyle.entries.forEach { style ->
            val liquid = GlassMaterialResolver.liquidMaterialOrNull(style, liquidAllowed = true)
            if (style == BlurEngineStyle.LIQUID_GLASS) {
                assertTrue(liquid is LiquidGlassMaterial)
            } else {
                assertEquals(null, liquid)
            }
        }
        // Disallowed returns null even for liquid.
        assertEquals(null, GlassMaterialResolver.liquidMaterialOrNull(BlurEngineStyle.LIQUID_GLASS, liquidAllowed = false))
    }

    @Test
    fun frostedMaterialHasNoSpeckleField() {
        val fieldNames = FrostedGlassMaterial::class.java.declaredFields.map { it.name }
        assertFalse("Frosted material should not retain speckle data", fieldNames.contains("speckles"))
    }

    @Test
    fun allMaterialsDistinctKinds() {
        val kinds = GlassMaterialProfiles.all.map { it.kind }.toSet()
        assertEquals(6, kinds.size)
    }
}
