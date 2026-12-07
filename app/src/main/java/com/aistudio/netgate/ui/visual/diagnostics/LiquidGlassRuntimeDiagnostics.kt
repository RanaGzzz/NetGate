package com.aistudio.netgate.ui.visual.diagnostics

import android.util.Log
import androidx.compose.runtime.staticCompositionLocalOf
import java.util.Collections

/** TEMPORARY DIAGNOSTIC: labels which glass host (provider of the liquid state) a surface sees. */
val LocalLiquidGlassHost = staticCompositionLocalOf { "NONE" }

/**
 * TEMPORARY DIAGNOSTIC — logging only, must not influence rendering.
 *
 * Captures the actual runtime inputs of the `useFletchLiquid` conjunction for one CARD and one
 * BOTTOM_NAVIGATION surface so the disabling predicate can be identified from logcat instead of
 * guessed. Deduplicates by the full value set so a surface logs each distinct state once.
 */
internal object LiquidGlassRuntimeDiagnostics {

    private const val TAG = "NetGateLiquidDiag"
    private val logged = Collections.synchronizedSet(LinkedHashSet<String>())

    fun log(
        surface: String,
        host: String,
        selectedStyle: String,
        themeStyle: String,
        rawThemeStyle: String,
        priority: String,
        blurAllowedForTheme: Boolean,
        isBlurActive: Boolean,
        liquidStyleActive: Boolean,
        useFletchLiquid: Boolean,
        surfaceLiquidState: Boolean,
        localBackdropLiquid: Boolean,
        localOverlayLiquid: Boolean,
        allowRefraction: Boolean,
        reduceTransparency: Boolean,
        isPerformanceMode: Boolean,
        backend: String,
        renderPath: String,
        fallbackReason: String?
    ) {
        val key = listOf(
            surface,
            host,
            selectedStyle,
            themeStyle,
            rawThemeStyle,
            priority,
            blurAllowedForTheme,
            isBlurActive,
            liquidStyleActive,
            useFletchLiquid,
            surfaceLiquidState,
            localBackdropLiquid,
            localOverlayLiquid,
            allowRefraction,
            reduceTransparency,
            isPerformanceMode,
            backend,
            renderPath,
            fallbackReason ?: "none"
        ).joinToString("|")
        if (!logged.add(key) || logged.size > 24) return
        Log.i(
            TAG,
            "surface=$surface host=$host selectedStyle=$selectedStyle themeStyle=$themeStyle " +
                "rawThemeStyle=$rawThemeStyle priority=$priority blurAllowed=$blurAllowedForTheme " +
                "isBlurActive=$isBlurActive liquidStyleActive=$liquidStyleActive " +
                "useFletchLiquid=$useFletchLiquid surfaceLiquidState=$surfaceLiquidState " +
                "localBackdropLiquid=$localBackdropLiquid localOverlayLiquid=$localOverlayLiquid " +
                "allowRefraction=$allowRefraction reduceTransparency=$reduceTransparency " +
                "isPerformanceMode=$isPerformanceMode backend=$backend renderPath=$renderPath " +
                "fallbackReason=${fallbackReason ?: "none"}"
        )
    }
}
