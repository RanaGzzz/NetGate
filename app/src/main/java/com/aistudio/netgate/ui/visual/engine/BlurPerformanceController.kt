package com.aistudio.netgate.ui.visual.engine

import androidx.compose.runtime.Immutable
import com.aistudio.netgate.data.model.VisualPerformancePriority

/**
 * Single place that turns the user's rendering preferences into one resolved budget, so materials
 * never apply performance multipliers twice and all components agree on what is allowed.
 */
@Immutable
data class GlassRenderBudget(
    val intensityScale: Float,
    val allowLiquid: Boolean,
    val allowGrain: Boolean,
    val allowChromaticBorder: Boolean,
    val glowScale: Float,
    val forceOpaque: Boolean
)

object BlurPerformanceController {

    fun resolve(
        intensity: Float = 1f,
        priority: VisualPerformancePriority,
        reduceTransparency: Boolean,
        performanceMode: Boolean = false
    ): GlassRenderBudget {
        val battery = priority == VisualPerformancePriority.BATTERY_EFFICIENCY
        return GlassRenderBudget(
            intensityScale = (intensity * priority.blurRadiusScale).coerceIn(0.25f, 1.75f),
            allowLiquid = !reduceTransparency && !performanceMode && priority.allowRefraction,
            allowGrain = !reduceTransparency && priority.allowNoiseGrain,
            allowChromaticBorder = !reduceTransparency && priority.allowChromaticBorder,
            glowScale = priority.glowMultiplier,
            forceOpaque = reduceTransparency || battery
        )
    }
}
