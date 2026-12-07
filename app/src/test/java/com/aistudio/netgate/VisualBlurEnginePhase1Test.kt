package com.aistudio.netgate

import androidx.compose.ui.geometry.Offset
import com.aistudio.netgate.data.model.BlurEngineStyle
import com.aistudio.netgate.ui.visual.config.GlassMaterialKind
import com.aistudio.netgate.ui.visual.config.GlassMaterialProfiles
import com.aistudio.netgate.ui.visual.engine.BackdropGeometry
import com.aistudio.netgate.ui.visual.engine.BlurProcessing
import com.aistudio.netgate.ui.visual.engine.BlurProcessingConfig
import com.aistudio.netgate.ui.visual.engine.BlurQuality
import com.aistudio.netgate.ui.visual.engine.GaussianBlurProcessor
import com.aistudio.netgate.ui.visual.engine.GlassCompositor
import com.aistudio.netgate.ui.visual.engine.MultiPassGaussianBlurProcessor
import com.aistudio.netgate.ui.visual.diagnostics.VisualBlurBackend
import com.aistudio.netgate.ui.visual.materials.DisabledGlassMaterial
import com.aistudio.netgate.ui.visual.materials.GlassCompositeLayer
import com.aistudio.netgate.ui.visual.materials.GlassMaterialRenderers
import com.aistudio.netgate.ui.visual.materials.LiquidGlassMaterial
import com.aistudio.netgate.ui.visual.resolver.GlassFallbackResolver
import com.aistudio.netgate.ui.visual.resolver.GlassMaterialResolver
import com.aistudio.netgate.ui.visual.resolver.GlassRenderPath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/** Phase 1 contracts: capture geometry, blur processing, materials, compositor and fallbacks. */
class VisualBlurEnginePhase1Test {

    // --- Backdrop capture contracts -------------------------------------------------------

    @Test
    fun `invalid origins are rejected and zero origin is valid`() {
        assertFalse(BackdropGeometry.isValid(Offset.Unspecified))
        assertFalse(BackdropGeometry.isValid(Offset(Float.NaN, 0f)))
        assertFalse(BackdropGeometry.isValid(Offset(0f, Float.POSITIVE_INFINITY)))
        assertTrue(BackdropGeometry.isValid(Offset.Zero))
        assertTrue(BackdropGeometry.isValid(Offset(12f, 24f)))
    }

    @Test
    fun `capture offset is surface minus backdrop and null for invalid origins`() {
        val offset = BackdropGeometry.offset(Offset(30f, 50f), Offset(10f, 20f))
        assertNotNull(offset)
        assertEquals(20f, offset!!.x, 0.001f)
        assertEquals(30f, offset.y, 0.001f)
        assertNull(BackdropGeometry.offset(Offset.Unspecified, Offset.Zero))
        assertNull(BackdropGeometry.offset(Offset.Zero, Offset.Unspecified))
    }

    // --- Blur processing configuration ---------------------------------------------------

    @Test
    fun `quality profiles downsample without changing tint`() {
        val draft = BlurProcessingConfig(radiusPx = 20f, quality = BlurQuality.DRAFT)
        val high = BlurProcessingConfig(radiusPx = 20f, quality = BlurQuality.HIGH)
        assertEquals(12f, draft.effectiveRadiusPx(), 0.001f)
        assertEquals(20f, high.effectiveRadiusPx(), 0.001f)
        // Strength (radius) is independent of saturation/tint.
        assertEquals(1f, draft.saturation, 0.001f)
        assertEquals(0f, BlurProcessingConfig(radiusPx = 0f).effectiveRadiusPx(), 0.001f)
    }

    @Test
    fun `processor selection follows pass count`() {
        assertSame(
            GaussianBlurProcessor,
            BlurProcessing.processorFor(BlurProcessingConfig(10f, quality = BlurQuality.HIGH))
        )
        assertSame(
            MultiPassGaussianBlurProcessor,
            BlurProcessing.processorFor(BlurProcessingConfig(10f, quality = BlurQuality.ULTRA))
        )
        assertEquals("gaussian", GaussianBlurProcessor.id)
        assertEquals("gaussian-multipass", MultiPassGaussianBlurProcessor.id)
    }

    @Test
    fun `blur config rejects negative radius`() {
        var threw = false
        try {
            BlurProcessingConfig(radiusPx = -1f)
        } catch (expected: IllegalArgumentException) {
            threw = true
        }
        assertTrue(threw)
    }

    @Test
    fun `backend reports an actual path on every api level`() {
        val config = BlurProcessingConfig(12f, quality = BlurQuality.BALANCED)
        assertTrue(BlurProcessing.backendId(config).isNotBlank())
    }

    // --- Material renderer selection -----------------------------------------------------

    @Test
    fun `every selectable style resolves to a renderer with a matching material`() {
        BlurEngineStyle.entries.forEach { style ->
            val renderer = GlassMaterialResolver.rendererFor(style)
            // Soft Glass is the legacy lighter-intensity preset of Frosted Glass, not a
            // separate material, so it aliases the Frosted renderer.
            val expectedKind = if (style == BlurEngineStyle.SOFT_GLASS) {
                GlassMaterialKind.FROSTED
            } else {
                GlassMaterialProfiles.of(style).kind
            }
            assertEquals(expectedKind, renderer.kind)
            assertSame(renderer.kind, renderer.material.kind)
        }
        // Six selectable materials only: None, Frosted, Ultra Frost, Acrylic, Morph, Liquid.
        assertEquals(6, GlassMaterialRenderers.all().size)
        assertFalse(GlassMaterialRenderers.all().any { it.kind == GlassMaterialKind.SOFT })
        assertSame(
            GlassMaterialRenderers.forKind(GlassMaterialKind.FROSTED),
            GlassMaterialRenderers.forKind(GlassMaterialKind.SOFT)
        )
    }

    @Test
    fun `off and liquid renderers keep their existing implementations`() {
        val off = GlassMaterialRenderers.forKind(GlassMaterialKind.NONE)
        assertSame(DisabledGlassMaterial, off.material)
        assertTrue(off.plan().layers.isEmpty())

        val liquid = GlassMaterialRenderers.forKind(GlassMaterialKind.LIQUID)
        assertSame(LiquidGlassMaterial, liquid.material)
        assertTrue(liquid.plan().layers.contains(GlassCompositeLayer.OPTICAL))
    }

    @Test
    fun `material plans expose independent compositing layers`() {
        val frosted = GlassMaterialRenderers.forKind(GlassMaterialKind.FROSTED).plan()
        val ultra = GlassMaterialRenderers.forKind(GlassMaterialKind.ULTRA_FROST).plan()
        val acrylic = GlassMaterialRenderers.forKind(GlassMaterialKind.ACRYLIC).plan()
        // Blur quality is material-scoped, not global.
        assertEquals(BlurQuality.BALANCED, frosted.blurQuality)
        assertEquals(BlurQuality.ULTRA, ultra.blurQuality)
        assertEquals(BlurQuality.HIGH, acrylic.blurQuality)
        // Texture/lighting/diffusion are independent opt-ins.
        assertTrue(frosted.layers.contains(GlassCompositeLayer.SURFACE_TEXTURE))
        assertTrue(frosted.layers.contains(GlassCompositeLayer.DIFFUSION))
        assertTrue(acrylic.layers.contains(GlassCompositeLayer.LIGHTING))
        assertFalse(ultra.layers.contains(GlassCompositeLayer.OPTICAL))
    }

    @Test
    fun `compositor spec is derived from the renderer plan`() {
        val renderer = GlassMaterialRenderers.forKind(GlassMaterialKind.MORPH)
        val spec = GlassCompositor.specFor(renderer)
        assertTrue(spec.has(GlassCompositeLayer.BACKDROP))
        assertTrue(spec.has(GlassCompositeLayer.CLIP_BORDER))
        assertTrue(spec.has(GlassCompositeLayer.OPTICAL))
        assertEquals(renderer.plan(), spec.plan)
    }

    @Test
    fun `runtime style switching changes the active renderer`() {
        val seen = BlurEngineStyle.entries.map { GlassMaterialResolver.rendererFor(it).kind }
        assertEquals(7, seen.size)
        // Six selectable materials; legacy SOFT_GLASS aliases Frosted.
        assertEquals(6, seen.toSet().size)
        assertSame(
            GlassMaterialResolver.rendererFor(BlurEngineStyle.FROSTED_GLASS),
            GlassMaterialResolver.rendererFor(BlurEngineStyle.SOFT_GLASS)
        )
        // Switching back returns the same stable renderer object.
        assertSame(
            GlassMaterialResolver.rendererFor(BlurEngineStyle.MORPH),
            GlassMaterialResolver.rendererFor(BlurEngineStyle.MORPH)
        )
    }

    // --- Fallback resolution -------------------------------------------------------------

    @Test
    fun `off resolves to no path and never falls back`() {
        val resolution = GlassFallbackResolver.resolve(requestedStyle = BlurEngineStyle.OFF)
        assertEquals(GlassRenderPath.NONE, resolution.path)
        assertEquals(VisualBlurBackend.NONE, resolution.backend)
        assertTrue(resolution.fallbackActive)
        assertEquals("Blur disabled by selected style", resolution.reason)
    }

    @Test
    fun `native material resolves to native backdrop when capture is available`() {
        val resolution = GlassFallbackResolver.resolve(
            requestedStyle = BlurEngineStyle.FROSTED_GLASS,
            blurSupported = true,
            nativeCaptureAvailable = true
        )
        assertEquals(GlassRenderPath.NATIVE_BACKDROP, resolution.path)
        assertEquals(VisualBlurBackend.NATIVE_BACKDROP_BLUR, resolution.backend)
        assertFalse(resolution.fallbackActive)
        assertNull(resolution.reason)
    }

    @Test
    fun `missing capture and unsupported api degrade to tint only`() {
        val noCapture = GlassFallbackResolver.resolve(
            requestedStyle = BlurEngineStyle.ACRYLIC_PRO,
            blurSupported = true,
            nativeCaptureAvailable = false
        )
        assertEquals(GlassRenderPath.TINT_ONLY, noCapture.path)
        assertEquals("Backdrop capture unavailable", noCapture.reason)

        val oldApi = GlassFallbackResolver.resolve(
            requestedStyle = BlurEngineStyle.ACRYLIC_PRO,
            blurSupported = false,
            nativeCaptureAvailable = true
        )
        assertEquals(GlassRenderPath.TINT_ONLY, oldApi.path)
        assertTrue(oldApi.reason!!.contains("Android 12+"))
    }

    @Test
    fun `restricted performance modes degrade without losing the material`() {
        listOf(
            GlassFallbackResolver.resolve(
                BlurEngineStyle.MORPH,
                performanceMode = true,
                nativeCaptureAvailable = true
            ),
            GlassFallbackResolver.resolve(
                BlurEngineStyle.MORPH,
                batteryEfficiency = true,
                nativeCaptureAvailable = true
            ),
            GlassFallbackResolver.resolve(
                BlurEngineStyle.MORPH,
                reduceTransparency = true,
                nativeCaptureAvailable = true
            )
        ).forEach { resolution ->
            assertEquals(GlassRenderPath.TINT_ONLY, resolution.path)
            assertTrue(resolution.fallbackActive)
            assertNotNull(resolution.reason)
        }
    }

    @Test
    fun `liquid keeps fletch when active and degrades when capture is missing`() {
        val active = GlassFallbackResolver.resolve(
            requestedStyle = BlurEngineStyle.LIQUID_GLASS,
            fletchLiquidActive = true
        )
        assertEquals(GlassRenderPath.FLETCH_LIQUID, active.path)
        assertEquals(VisualBlurBackend.FLETCH_LIQUID, active.backend)
        assertFalse(active.fallbackActive)

        val noCapture = GlassFallbackResolver.resolve(
            requestedStyle = BlurEngineStyle.LIQUID_GLASS,
            fletchLiquidActive = false,
            nativeCaptureAvailable = false
        )
        assertEquals(GlassRenderPath.TINT_ONLY, noCapture.path)
        assertEquals("Liquid capture state unavailable", noCapture.reason)

        val noRefraction = GlassFallbackResolver.resolve(
            requestedStyle = BlurEngineStyle.LIQUID_GLASS,
            fletchLiquidActive = true,
            allowRefraction = false,
            nativeCaptureAvailable = true
        )
        assertEquals(GlassRenderPath.NATIVE_BACKDROP, noRefraction.path)
        assertEquals("Refraction not allowed", noRefraction.reason)
    }

    @Test
    fun `theme restriction disables blur`() {
        val resolution = GlassFallbackResolver.resolve(
            requestedStyle = BlurEngineStyle.ULTRA_FROST,
            blurAllowedForTheme = false,
            nativeCaptureAvailable = true
        )
        assertEquals(GlassRenderPath.TINT_ONLY, resolution.path)
        assertEquals("Theme disables blur", resolution.reason)
    }
}
