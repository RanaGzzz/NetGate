package com.aistudio.netgate.ui.visual.engine

import android.graphics.RenderEffect as AndroidRenderEffect
import android.graphics.Shader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.layer.GraphicsLayer

/**
 * Phase 1 shared blur processing contract.
 *
 * Backdrop capture (what pixels) is deliberately separate from blur processing (how those pixels
 * are diffused) and from material compositing (tint, transparency, lighting, texture). Materials
 * choose a quality profile; they never construct RenderEffects themselves.
 */
enum class BlurQuality(
    /** Fraction of the captured radius actually processed (downsampling). */
    val radiusScale: Float,
    /** Number of gaussian passes chained together. */
    val passes: Int
) {
    /** Cheapest: one pass at a reduced radius. */
    DRAFT(0.60f, 1),

    /** Default for large surfaces: one pass at a slightly reduced radius. */
    BALANCED(0.85f, 1),

    /** Pixel-exact single pass (preserves the pre-Phase-1 native look). */
    HIGH(1.00f, 1),

    /** Two chained passes for a smoother falloff on wide frost radii. */
    ULTRA(1.00f, 2)
}

/** Immutable description of one blur request. Strength is independent of tint/alpha. */
data class BlurProcessingConfig(
    val radiusPx: Float,
    val saturation: Float = 1f,
    val saturationChain: Boolean = true,
    val quality: BlurQuality = BlurQuality.HIGH
) {
    init {
        require(radiusPx >= 0f) { "radiusPx must be >= 0" }
    }

    /** Radius after quality downsampling, always positive for a non-zero request. */
    fun effectiveRadiusPx(): Float =
        if (radiusPx <= 0f) 0f else (radiusPx * quality.radiusScale).coerceAtLeast(0.5f)
}

/**
 * A real backdrop blur implementation. Implementations must return null when the current runtime
 * cannot create GPU effects so callers can fall back without payload-specific branches.
 */
interface BlurProcessor {
    val id: String

    /** Creates a reusable GPU RenderEffect for [config], or null when unsupported. */
    @RequiresApi(Build.VERSION_CODES.S)
    fun createEffect(config: BlurProcessingConfig): RenderEffect?

    /** Applies the effect to a capture bucket layer. No-op on unsupported APIs. */
    fun apply(layer: GraphicsLayer, config: BlurProcessingConfig)
}

/** Single-pass gaussian using the existing shared [BlurRenderer] implementation. */
object GaussianBlurProcessor : BlurProcessor {
    override val id: String = "gaussian"

    @RequiresApi(Build.VERSION_CODES.S)
    override fun createEffect(config: BlurProcessingConfig): RenderEffect? {
        val radius = config.effectiveRadiusPx()
        if (radius <= 0f) return null
        return if (config.saturationChain && config.saturation != 1f) {
            BlurRenderer.createChainedAcrylicRenderEffect(radius, config.saturation)
        } else {
            BlurRenderer.createBlurRenderEffect(radius)
        }
    }

    override fun apply(layer: GraphicsLayer, config: BlurProcessingConfig) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
        val effect = createEffect(config)
        if (effect != null) layer.renderEffect = effect
    }
}

/** Two-pass gaussian chain used by [BlurQuality.ULTRA]. */
object MultiPassGaussianBlurProcessor : BlurProcessor {
    override val id: String = "gaussian-multipass"

    @RequiresApi(Build.VERSION_CODES.S)
    override fun createEffect(config: BlurProcessingConfig): RenderEffect? {
        val radius = config.effectiveRadiusPx()
        if (radius <= 0f) return null
        // Split the radius across passes so total diffusion stays close to a single pass.
        val passRadius = (radius / config.quality.passes).coerceAtLeast(0.5f)
        val blur = AndroidRenderEffect.createBlurEffect(
            passRadius,
            passRadius,
            Shader.TileMode.CLAMP
        )
        val first = if (config.quality.passes >= 2) {
            AndroidRenderEffect.createChainEffect(
                blur,
                AndroidRenderEffect.createBlurEffect(passRadius, passRadius, Shader.TileMode.CLAMP)
            )
        } else {
            blur
        }
        val normalized = if (config.saturationChain && config.saturation != 1f) {
            val matrix = android.graphics.ColorMatrix().apply { setSaturation(config.saturation) }
            AndroidRenderEffect.createChainEffect(
                first,
                AndroidRenderEffect.createColorFilterEffect(
                    android.graphics.ColorMatrixColorFilter(matrix)
                )
            )
        } else {
            first
        }
        return normalized.asComposeRenderEffect()
    }

    override fun apply(layer: GraphicsLayer, config: BlurProcessingConfig) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
        val effect = createEffect(config)
        if (effect != null) layer.renderEffect = effect
    }
}

/** Selects a processor for a configuration. Kept as one place so all surfaces agree. */
object BlurProcessing {
    val defaultQuality: BlurQuality = BlurQuality.HIGH

    fun processorFor(config: BlurProcessingConfig): BlurProcessor =
        if (config.quality.passes > 1) MultiPassGaussianBlurProcessor else GaussianBlurProcessor

    /** Applies the correct processor; safe to call on any API level. */
    fun apply(layer: GraphicsLayer, config: BlurProcessingConfig) {
        processorFor(config).apply(layer, config)
    }

    /** Reports the real backend id that would process [config] on this device. */
    fun backendId(config: BlurProcessingConfig): String =
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) "cpu-fallback" else processorFor(config).id
}
