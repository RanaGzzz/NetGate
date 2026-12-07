package com.aistudio.netgate.ui.visual.resolver

import android.os.Build
import com.aistudio.netgate.data.model.BlurEngineStyle
import com.aistudio.netgate.ui.visual.diagnostics.VisualBlurBackend

/** The rendering path that actually produced the surface pixels. */
enum class GlassRenderPath {
    /** No glass effects (Off / reduced transparency / performance). */
    NONE,
    /** Fletch Liquid refraction pipeline. */
    FLETCH_LIQUID,
    /** Native capture + RenderEffect blur. */
    NATIVE_BACKDROP,
    /** Blur and material layers unavailable; plain tint only. */
    TINT_ONLY,
    /** Sheet/mesh tint without blur. */
    MESH_TINT,
    /** Background capture root capability. */
    CAPTURE_ROOT
}

data class GlassFallbackResolution(
    val path: GlassRenderPath,
    val backend: VisualBlurBackend,
    val fallbackActive: Boolean,
    val reason: String?
)

/**
 * Resolves the real rendering path after all runtime constraints (API support, GPU effects,
 * missing capture, performance/battery/reduced-transparency modes). Diagnostics report this
 * result instead of the requested style.
 */
object GlassFallbackResolver {

    fun resolve(
        requestedStyle: BlurEngineStyle,
        blurSupported: Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S,
        performanceMode: Boolean = false,
        batteryEfficiency: Boolean = false,
        reduceTransparency: Boolean = false,
        blurAllowedForTheme: Boolean = true,
        fletchLiquidActive: Boolean = false,
        nativeCaptureAvailable: Boolean = false,
        allowRefraction: Boolean = true,
        surfaceCapturesBackdrop: Boolean = true
    ): GlassFallbackResolution {
        fun result(
            path: GlassRenderPath,
            backend: VisualBlurBackend,
            reason: String?
        ) = GlassFallbackResolution(
            path = path,
            backend = backend,
            fallbackActive = reason != null,
            reason = reason
        )

        if (requestedStyle == BlurEngineStyle.OFF) {
            return result(GlassRenderPath.NONE, VisualBlurBackend.NONE, "Blur disabled by selected style")
        }
        if (!blurAllowedForTheme) {
            return result(GlassRenderPath.TINT_ONLY, VisualBlurBackend.TINT_ONLY, "Theme disables blur")
        }
        if (performanceMode) {
            return result(GlassRenderPath.TINT_ONLY, VisualBlurBackend.TINT_ONLY, "Performance mode disables blur")
        }
        if (batteryEfficiency) {
            return result(GlassRenderPath.TINT_ONLY, VisualBlurBackend.TINT_ONLY, "Battery efficiency disables blur")
        }
        if (reduceTransparency) {
            return result(GlassRenderPath.TINT_ONLY, VisualBlurBackend.TINT_ONLY, "Reduced transparency disables blur")
        }
        if (requestedStyle == BlurEngineStyle.LIQUID_GLASS) {
            if (fletchLiquidActive && allowRefraction) {
                return result(GlassRenderPath.FLETCH_LIQUID, VisualBlurBackend.FLETCH_LIQUID, null)
            }
            if (!allowRefraction) {
                return result(
                    if (nativeCaptureAvailable) GlassRenderPath.NATIVE_BACKDROP else GlassRenderPath.TINT_ONLY,
                    if (nativeCaptureAvailable) VisualBlurBackend.NATIVE_BACKDROP_BLUR else VisualBlurBackend.TINT_ONLY,
                    "Refraction not allowed"
                )
            }
            return result(
                if (nativeCaptureAvailable) GlassRenderPath.NATIVE_BACKDROP else GlassRenderPath.TINT_ONLY,
                if (nativeCaptureAvailable) VisualBlurBackend.NATIVE_BACKDROP_BLUR else VisualBlurBackend.TINT_ONLY,
                "Liquid capture state unavailable"
            )
        }
        if (!blurSupported) {
            return result(GlassRenderPath.TINT_ONLY, VisualBlurBackend.TINT_ONLY, "GPU blur requires Android 12+")
        }
        if (!surfaceCapturesBackdrop || !nativeCaptureAvailable) {
            return result(GlassRenderPath.TINT_ONLY, VisualBlurBackend.TINT_ONLY, "Backdrop capture unavailable")
        }
        return result(GlassRenderPath.NATIVE_BACKDROP, VisualBlurBackend.NATIVE_BACKDROP_BLUR, null)
    }
}
