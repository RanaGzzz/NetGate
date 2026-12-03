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
 * reuse compiled effects instead of re-uploading the pipeline every frame.
 * API < 31: Modifier.blur fallback (no saturation chain available).
 */
object BlurRenderer {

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
            val quantizedRadius = (radiusPx * 2f).roundToInt() / 2f
            val quantizedSat = (saturation * 50f).roundToInt() / 50f
            val cachedEffect = remember(quantizedRadius, quantizedSat, saturationChain) {
                if (saturationChain) {
                    createChainedAcrylicRenderEffect(quantizedRadius, quantizedSat)
                } else {
                    createBlurRenderEffect(quantizedRadius)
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
            Shader.TileMode.MIRROR
        ).asComposeRenderEffect()

    @RequiresApi(Build.VERSION_CODES.S)
    fun createChainedAcrylicRenderEffect(radiusPx: Float, saturation: Float): RenderEffect {
        val blurNode = AndroidRenderEffect.createBlurEffect(
            radiusPx,
            radiusPx,
            Shader.TileMode.MIRROR
        )
        val matrix = ColorMatrix().apply { setSaturation(saturation) }
        val colorNode = AndroidRenderEffect.createColorFilterEffect(
            ColorMatrixColorFilter(matrix)
        )
        return AndroidRenderEffect.createChainEffect(blurNode, colorNode).asComposeRenderEffect()
    }
}
