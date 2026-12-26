package com.aistudio.netgate

import androidx.compose.ui.graphics.Color
import com.aistudio.netgate.data.model.BlurEngineStyle
import com.aistudio.netgate.data.model.NetGateThemeStyle
import com.aistudio.netgate.data.model.behavior
import com.aistudio.netgate.data.model.isFuturisticPalette
import com.aistudio.netgate.ui.theme.countryAccent
import com.aistudio.netgate.ui.theme.liquidGlassActive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AccentAndThemeRulesTest {

    @Test
    fun `futuristic themes behave like Cyber Slate and the originals are unchanged`() {
        listOf(
            NetGateThemeStyle.MIDNIGHT_GLASS,
            NetGateThemeStyle.COSMIC_NEBULA,
            NetGateThemeStyle.AURORA_BUBBLE,
            NetGateThemeStyle.QUANTUM_PRISM
        ).forEach { style ->
            assertEquals(NetGateThemeStyle.CYBER_SLATE, style.behavior)
            assertTrue(style.isFuturisticPalette)
        }
        listOf(
            NetGateThemeStyle.NETGATE_DEFAULT,
            NetGateThemeStyle.CYBER_SLATE,
            NetGateThemeStyle.LIQUID_OBSIDIAN,
            NetGateThemeStyle.MATERIAL_3_EXPRESSIVE,
            NetGateThemeStyle.MATERIAL_YOU_LITE
        ).forEach { style ->
            assertEquals(style, style.behavior)
            assertFalse(style.isFuturisticPalette)
        }
    }

    @Test
    fun `liquid glass blur style enables liquid rendering except in Material You Lite`() {
        // The Liquid Glass theme must NOT force liquid optics onto other blur styles.
        BlurEngineStyle.values().filter { it != BlurEngineStyle.LIQUID_GLASS }.forEach {
            assertFalse(liquidGlassActive(NetGateThemeStyle.LIQUID_OBSIDIAN, it))
        }
        assertTrue(liquidGlassActive(NetGateThemeStyle.LIQUID_OBSIDIAN, BlurEngineStyle.LIQUID_GLASS))
        assertTrue(liquidGlassActive(NetGateThemeStyle.NETGATE_DEFAULT, BlurEngineStyle.LIQUID_GLASS))
        assertTrue(liquidGlassActive(NetGateThemeStyle.CYBER_SLATE, BlurEngineStyle.LIQUID_GLASS))
        assertFalse(liquidGlassActive(NetGateThemeStyle.NETGATE_DEFAULT, BlurEngineStyle.MORPH))
        assertFalse(liquidGlassActive(NetGateThemeStyle.CYBER_SLATE, BlurEngineStyle.MORPH))
        assertFalse(liquidGlassActive(NetGateThemeStyle.MATERIAL_YOU_LITE, BlurEngineStyle.LIQUID_GLASS))
        assertEquals("Liquid Glass", BlurEngineStyle.LIQUID_GLASS.title)
        assertEquals("Morph Glass", BlurEngineStyle.MORPH.title)
    }

    @Test
    fun `country accent resolves by ISO code or name and is null for unknown countries`() {
        val byCode: Color? = countryAccent("JP")
        assertNotNull(byCode)
        assertEquals(byCode, countryAccent("Japan"))
        assertEquals(byCode, countryAccent(" japan "))
        assertNotNull(countryAccent("Saudi Arabia"))
        assertNull(countryAccent("Atlantis"))
        assertNull(countryAccent(null))
    }
}
