package com.aistudio.netgate

import com.aistudio.netgate.data.model.BlurEngineStyle
import com.aistudio.netgate.ui.visual.diagnostics.BlurPipelineDiagnostics
import com.aistudio.netgate.ui.visual.diagnostics.BlurPipelineReport
import com.aistudio.netgate.ui.visual.diagnostics.BlurPipelineStage
import com.aistudio.netgate.ui.visual.diagnostics.BlurSamplingPolicy
import com.aistudio.netgate.ui.visual.diagnostics.VisualBlurBackend
import com.aistudio.netgate.ui.visual.diagnostics.VisualBlurSurfaceType
import com.aistudio.netgate.ui.visual.resolver.GlassFallbackResolver
import com.aistudio.netgate.ui.visual.resolver.GlassRenderPath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Regression coverage for the Phase 2 capture defect.
 *
 * The blur chain reported a live bucket and effect while every surface still showed sharp content,
 * because the shared capture pass skipped each glass surface's whole draw. The capture therefore
 * contained no page pixels and the blur sampled an empty layer. The rules that keep that from
 * coming back live in [BlurSamplingPolicy], so they are asserted here directly.
 */
class BackdropCapturePipelineTest {

    private fun preflight(
        capturePass: Boolean = false,
        radiusPx: Float = 78f,
        surfaceSizeValid: Boolean = true,
        offsetsValid: Boolean = true,
        captureWidth: Int = 1080,
        captureHeight: Int = 2400
    ) = BlurSamplingPolicy.preflightStage(
        capturePass = capturePass,
        radiusPx = radiusPx,
        surfaceSizeValid = surfaceSizeValid,
        offsetsValid = offsetsValid,
        captureWidth = captureWidth,
        captureHeight = captureHeight
    )

    @Test
    fun `capture pass suppresses sampling before any readiness check`() {
        // The surface writing the capture must never sample it, even when everything else is ready.
        assertEquals(
            BlurPipelineStage.CAPTURE_PASS_SUPPRESSED,
            preflight(capturePass = true)
        )
        // Ordering matters: a pass being recorded must not be misreported as an empty capture.
        assertEquals(
            BlurPipelineStage.CAPTURE_PASS_SUPPRESSED,
            preflight(capturePass = true, captureWidth = 0, captureHeight = 0)
        )
    }

    @Test
    fun `ready capture with valid geometry proceeds to blur`() {
        assertNull(preflight())
    }

    @Test
    fun `empty capture is distinguished from valid capture`() {
        assertEquals(
            BlurPipelineStage.CAPTURE_EMPTY,
            preflight(captureWidth = 0, captureHeight = 0)
        )
        assertEquals(
            BlurPipelineStage.CAPTURE_EMPTY,
            preflight(captureWidth = 1080, captureHeight = 0)
        )
    }

    @Test
    fun `disabled blur and invalid geometry are reported separately`() {
        assertEquals(BlurPipelineStage.BLUR_NOT_REQUESTED, preflight(radiusPx = 0f))
        assertEquals(BlurPipelineStage.BLUR_NOT_REQUESTED, preflight(surfaceSizeValid = false))
        assertEquals(BlurPipelineStage.ORIGINS_INVALID, preflight(offsetsValid = false))
    }

    @Test
    fun `diagnostics record the latest stage per surface and flag tint only surfaces`() {
        BlurPipelineDiagnostics.setLoggingEnabled(false)
        try {
            BlurPipelineDiagnostics.clear()
            val applied = BlurPipelineReport(
                surfaceType = VisualBlurSurfaceType.BOTTOM_NAVIGATION,
                stage = BlurPipelineStage.APPLIED,
                radiusPx = 39f,
                captureWidth = 1080,
                captureHeight = 2400,
                bucketWidth = 1080,
                bucketHeight = 2400,
                effectApplied = true
            )
            BlurPipelineDiagnostics.record(applied)
            assertEquals(
                BlurPipelineStage.APPLIED,
                BlurPipelineDiagnostics.latest(VisualBlurSurfaceType.BOTTOM_NAVIGATION)?.stage
            )
            assertFalse(BlurPipelineDiagnostics.latest(VisualBlurSurfaceType.BOTTOM_NAVIGATION)!!.tintOnly)

            val tintOnly = applied.copy(
                surfaceType = VisualBlurSurfaceType.CARD,
                stage = BlurPipelineStage.CAPTURE_EMPTY,
                effectApplied = false
            )
            BlurPipelineDiagnostics.record(tintOnly)
            assertTrue(BlurPipelineDiagnostics.latest(VisualBlurSurfaceType.CARD)!!.tintOnly)
            // The nav outcome is untouched by another surface's report.
            assertEquals(
                BlurPipelineStage.APPLIED,
                BlurPipelineDiagnostics.latest(VisualBlurSurfaceType.BOTTOM_NAVIGATION)?.stage
            )
        } finally {
            BlurPipelineDiagnostics.clear()
            BlurPipelineDiagnostics.setLoggingEnabled(true)
        }
    }

    @Test
    fun `fallback resolver reports tint only when the capture is unavailable`() {
        val resolution = GlassFallbackResolver.resolve(
            requestedStyle = BlurEngineStyle.FROSTED_GLASS,
            blurSupported = true,
            nativeCaptureAvailable = false
        )
        assertEquals(GlassRenderPath.TINT_ONLY, resolution.path)
        assertEquals(VisualBlurBackend.TINT_ONLY, resolution.backend)
        assertTrue(resolution.fallbackActive)
        assertEquals("Backdrop capture unavailable", resolution.reason)
    }

    @Test
    fun `fallback resolver reports the native blurred path when the capture is available`() {
        val resolution = GlassFallbackResolver.resolve(
            requestedStyle = BlurEngineStyle.FROSTED_GLASS,
            blurSupported = true,
            nativeCaptureAvailable = true
        )
        assertEquals(GlassRenderPath.NATIVE_BACKDROP, resolution.path)
        assertEquals(VisualBlurBackend.NATIVE_BACKDROP_BLUR, resolution.backend)
    }
}
