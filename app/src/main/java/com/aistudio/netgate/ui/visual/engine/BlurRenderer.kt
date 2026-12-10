package com.aistudio.netgate.ui.visual.engine

import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.RenderEffect as AndroidRenderEffect
import android.graphics.Shader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/**
 * The one shared blur renderer. All materials call this; none owns a private RenderEffect path.
 *
 * API 31+: HWUI RenderEffect, cached per quantized radius/saturation bucket so animated surfaces
 * reuse compiled effects instead of re-uploading the pipeline every frame. Identical buckets share
 * one immutable effect across composition nodes through a bounded process-wide LRU cache.
 * API < 31: Modifier.blur fallback (no saturation chain available).
 */
object BlurRenderer {

    /** Quantized radius in pixels: existing 0.5-pixel buckets. */
    internal fun quantizeBlurRadius(radiusPx: Float): Float =
        (radiusPx * 2f).roundToInt() / 2f

    /** Quantized saturation: existing 0.02 buckets. */
    internal fun quantizeBlurSaturation(saturation: Float): Float =
        (saturation * 50f).roundToInt() / 50f

    internal data class RenderEffectKey(
        val quantizedRadius: Float,
        val quantizedSaturation: Float,
        val saturationChain: Boolean
    )

    internal class BoundedLruCache<K : Any, V : Any>(private val maxEntries: Int) {
        init {
            require(maxEntries > 0) { "maxEntries must be positive" }
        }

        private val entries = object : LinkedHashMap<K, V>(16, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<K, V>): Boolean =
                size > maxEntries
        }

        /** Serializes both lookup and creation so each key maps to exactly one instance. */
        fun getOrCreate(key: K, create: () -> V): V = synchronized(entries) {
            entries.getOrPut(key) { create() }
        }

        internal fun size(): Int = synchronized(entries) { entries.size }

        internal fun contains(key: K): Boolean = synchronized(entries) { entries.containsKey(key) }
    }

    private const val MAX_RENDER_EFFECT_CACHE_ENTRIES = 32

    private val renderEffectCache =
        BoundedLruCache<RenderEffectKey, RenderEffect>(MAX_RENDER_EFFECT_CACHE_ENTRIES)

    fun Modifier.glassBackdropBlur(
        radius: Dp,
        saturation: Float,
        saturationChain: Boolean = true
    ): Modifier = composed {
        if (radius <= 0.5.dp) {
            this
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val density = LocalDensity.current
            val radiusPx = with(density) { radius.toPx().coerceIn(1f, 96f) }
            val quantizedRadius = quantizeBlurRadius(radiusPx)
            val quantizedSat = quantizeBlurSaturation(saturation)
            val cachedEffect = remember(quantizedRadius, quantizedSat, saturationChain) {
                renderEffectCache.getOrCreate(
                    RenderEffectKey(quantizedRadius, quantizedSat, saturationChain)
                ) {
                    if (saturationChain) {
                        createChainedAcrylicRenderEffect(quantizedRadius, quantizedSat)
                    } else {
                        createBlurRenderEffect(quantizedRadius)
                    }
                }
            }
            this.graphicsLayer {
                renderEffect = cachedEffect
            }
        } else {
            this.blur(
                radius = radius,
                edgeTreatment = BlurredEdgeTreatment.Unbounded
            )
        }
    }

    @RequiresApi(Build.VERSION_CODES.S)
    fun createBlurRenderEffect(radiusPx: Float): RenderEffect =
        AndroidRenderEffect.createBlurEffect(
            radiusPx,
            radiusPx,
            Shader.TileMode.CLAMP
        ).asComposeRenderEffect()

    @RequiresApi(Build.VERSION_CODES.S)
    fun createChainedAcrylicRenderEffect(radiusPx: Float, saturation: Float): RenderEffect {
        val blurNode = AndroidRenderEffect.createBlurEffect(
            radiusPx,
            radiusPx,
            Shader.TileMode.CLAMP
        )
        val matrix = ColorMatrix().apply { setSaturation(saturation) }
        val colorNode = AndroidRenderEffect.createColorFilterEffect(
            ColorMatrixColorFilter(matrix)
        )
        return AndroidRenderEffect.createChainEffect(blurNode, colorNode).asComposeRenderEffect()
    }
}
