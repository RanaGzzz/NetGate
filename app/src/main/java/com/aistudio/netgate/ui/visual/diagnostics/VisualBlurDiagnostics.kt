package com.aistudio.netgate.ui.visual.diagnostics

import com.aistudio.netgate.data.model.BlurEngineStyle
import com.aistudio.netgate.data.model.VisualPerformancePriority
import com.aistudio.netgate.ui.visual.resolver.GlassRenderPath
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class VisualBlurSurfaceType {
    BOTTOM_NAVIGATION,
    CARD,
    WIFI_CARD,
    DIALOG,
    SHEET,
    BACKGROUND,
    FROSTED_SURFACE,
    TRAY,
    MENU,
    OTHER
}

enum class VisualBlurBackend {
    /** Intentionally disabled blur. */
    NONE,
    /** Fletch Liquid renderer is genuinely active. */
    FLETCH_LIQUID,
    /** Native backdrop blur is genuinely active. */
    NATIVE_BACKDROP_BLUR,
    /** Material/tint rendering without an active blur backend. */
    TINT_ONLY,
    /** Sheet mesh/material tint rendering without an active blur backend. */
    MESH_TINT,
    /** Background capture capability/role, not a blur renderer. */
    CAPTURE_ROOT
}

data class VisualBlurDiagnostics(
    val surfaceId: String,
    val surfaceType: VisualBlurSurfaceType,
    /**
     * Blur style selected by configuration. This is not changed by backend fallback; use [backend],
     * [blurActive], and [fallbackActive] to determine what actually rendered.
     */
    val requestedStyle: BlurEngineStyle,
    val material: String,
    val backend: VisualBlurBackend,
    val fletchLiquidActive: Boolean,
    val nativeBackdropBlurActive: Boolean,
    val captureStateAvailable: Boolean?,
    val fallbackActive: Boolean,
    val fallbackReason: String?,
    val blurActive: Boolean,
    val performanceMode: Boolean,
    val batteryEfficiency: Boolean,
    val reduceTransparency: Boolean,
    val allowRefraction: Boolean,
    /** The rendering path actually used after all fallbacks (not the requested style). */
    val renderPath: GlassRenderPath = GlassRenderPath.NONE
)

object VisualBlurDiagnosticsRegistry {
    private val lock = Any()
    private val _diagnostics = MutableStateFlow<Map<String, VisualBlurDiagnostics>>(emptyMap())
    val diagnostics: StateFlow<Map<String, VisualBlurDiagnostics>> = _diagnostics.asStateFlow()

    fun publish(diagnostics: VisualBlurDiagnostics) {
        synchronized(lock) {
            val current = _diagnostics.value
            if (current[diagnostics.surfaceId] == diagnostics) return
            // Reinserting moves the entry to the end so latest() is recency-based.
            _diagnostics.value = (current - diagnostics.surfaceId) + (diagnostics.surfaceId to diagnostics)
        }
    }

    fun clear(surfaceId: String) {
        synchronized(lock) {
            val current = _diagnostics.value
            if (surfaceId !in current) return
            _diagnostics.value = current - surfaceId
        }
    }

    fun clearAll() {
        synchronized(lock) {
            if (_diagnostics.value.isEmpty()) return
            _diagnostics.value = emptyMap()
        }
    }

    fun snapshot(): Map<String, VisualBlurDiagnostics> = synchronized(lock) { _diagnostics.value }

    /**
     * Returns the most recently published matching entry, based on publication order.
     */
    fun latest(surfaceType: VisualBlurSurfaceType): VisualBlurDiagnostics? =
        synchronized(lock) { _diagnostics.value.values.lastOrNull { it.surfaceType == surfaceType } }
}

fun visualBlurFallbackReason(
    requestedStyle: BlurEngineStyle,
    backend: VisualBlurBackend,
    blurActive: Boolean,
    fletchLiquidActive: Boolean,
    captureStateAvailable: Boolean?,
    performanceMode: Boolean,
    batteryEfficiency: Boolean,
    reduceTransparency: Boolean,
    allowRefraction: Boolean
): String? = when {
    requestedStyle == BlurEngineStyle.OFF -> "Blur disabled by selected style"
    !blurActive && performanceMode -> "Performance mode disables blur"
    !blurActive && batteryEfficiency -> "Battery efficiency disables blur"
    !blurActive && reduceTransparency -> "Reduced transparency disables blur"
    requestedStyle == BlurEngineStyle.LIQUID_GLASS && !fletchLiquidActive && captureStateAvailable == false ->
        "Liquid capture state unavailable"
    requestedStyle == BlurEngineStyle.LIQUID_GLASS && !fletchLiquidActive && !allowRefraction ->
        "Refraction not allowed"
        else -> null
}
