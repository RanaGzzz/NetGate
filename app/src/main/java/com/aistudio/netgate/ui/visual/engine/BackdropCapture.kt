package com.aistudio.netgate.ui.visual.engine

import android.annotation.SuppressLint
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import io.github.fletchmckee.liquid.LiquidState
import io.github.fletchmckee.liquid.liquefiable
import io.github.fletchmckee.liquid.rememberLiquidState
import kotlin.math.roundToInt

@Composable
fun rememberBackdropCapture(enabled: Boolean): LiquidState? =
    if (enabled) rememberLiquidState() else null

fun Modifier.glassCaptureRoot(state: LiquidState?): Modifier =
    if (state != null) this.liquefiable(state) else this

val LocalNativeBackdropLayer = compositionLocalOf<GraphicsLayer?> { null }
val LocalNativeContentLayer = compositionLocalOf<GraphicsLayer?> { null }
val LocalNativeContentOrigin = compositionLocalOf { mutableStateOf(Offset.Zero) }
val LocalNativeBackdropOrigin = compositionLocalOf { mutableStateOf(Offset.Zero) }
val LocalNativeBackdropBlurHolder = compositionLocalOf<NativeBackdropBlurHolder?> { null }

@Composable
fun rememberNativeBackdrop(enabled: Boolean): GraphicsLayer? =
    if (enabled) androidx.compose.ui.graphics.rememberGraphicsLayer() else null

@Composable
fun nativeBackdropSourceModifier(layer: GraphicsLayer?, holder: NativeBackdropBlurHolder? = null): Modifier {
    if (layer == null) return Modifier
    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current
    return Modifier.drawWithContent {
        holder?.currentFrameId = (holder.currentFrameId + 1)
        layer.record(density, layoutDirection, IntSize(size.width.toInt().coerceAtLeast(1), size.height.toInt().coerceAtLeast(1))) {
            this@drawWithContent.drawContent()
        }
        drawContent()
    }
}

class NativeBackdropBlurHolder(
    val sourceLayer: GraphicsLayer,
    val contentLayer: GraphicsLayer?,
    val density: Density,
    val layoutDirection: LayoutDirection
) {
    val contentOriginState = mutableStateOf(Offset.Zero)
    var backdropOriginState: State<Offset> = mutableStateOf(Offset.Zero)
    private val maxBuckets = 3
    private val buckets = LinkedHashMap<Int, GraphicsLayer>()
    private val effectsSet = mutableSetOf<Int>()
    private val lastFrameId = mutableMapOf<Int, Long>()
    @Volatile
    var currentFrameId: Long = 0L

    fun ensureBucket(radiusPx: Float, layer: GraphicsLayer) {
        if (radiusPx <= 0f) return
        val bucket = (radiusPx / 4f).roundToInt().coerceAtLeast(1) * 4
        if (buckets.size >= maxBuckets && bucket !in buckets) {
            val oldest = buckets.keys.first()
            buckets.remove(oldest)
            effectsSet.remove(oldest)
            lastFrameId.remove(oldest)
        }
        buckets.getOrPut(bucket) { layer }
    }

    fun bucketLayer(radiusPx: Float): GraphicsLayer? {
        if (radiusPx <= 0f) return null
        val bucket = (radiusPx / 4f).roundToInt().coerceAtLeast(1) * 4
        return buckets[bucket]
    }

    @SuppressLint("NewApi")
    fun recordBucketIfNeeded(radiusPx: Float, size: IntSize) {
        if (radiusPx <= 0f) return
        val bucket = (radiusPx / 4f).roundToInt().coerceAtLeast(1) * 4
        val layer = buckets[bucket] ?: return
        if (lastFrameId[bucket] == currentFrameId) return
        val recordSize = if (sourceLayer.size.width > 0 && sourceLayer.size.height > 0) sourceLayer.size else size
        layer.record(density, layoutDirection, recordSize) {
            drawLayer(sourceLayer)
            contentLayer?.let { cl ->
                val backdropOrigin = backdropOriginState.value
                val contentOrigin = contentOriginState.value
                val dx = contentOrigin.x - backdropOrigin.x
                val dy = contentOrigin.y - backdropOrigin.y
                translate(dx, dy) { drawLayer(cl) }
            }
        }
        if (bucket !in effectsSet) {
            layer.renderEffect = BlurRenderer.createBlurRenderEffect(bucket.toFloat())
            effectsSet.add(bucket)
        }
        lastFrameId[bucket] = currentFrameId
    }

    fun release() = Unit
}

@SuppressLint("NewApi")
fun Modifier.nativeBackdropBlur(
    holder: NativeBackdropBlurHolder?,
    shape: androidx.compose.ui.graphics.Shape,
    surfaceOffsetState: State<Offset>,
    backdropOriginState: State<Offset>,
    radiusPx: Float
): Modifier = if (holder == null || radiusPx <= 0f ||
    android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.S
) this else this.composed {
    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current
    this.drawBehind {
        if (size.width <= 0f || size.height <= 0f) return@drawBehind
        val w = size.width.toInt().coerceAtLeast(1)
        val h = size.height.toInt().coerceAtLeast(1)
        val offset = surfaceOffsetState.value - backdropOriginState.value
        holder.recordBucketIfNeeded(radiusPx, IntSize(w, h))
        val bucket = holder.bucketLayer(radiusPx) ?: return@drawBehind
        val outline = shape.createOutline(size, layoutDirection, density)
        val path = when (outline) {
            is Outline.Generic -> outline.path
            is Outline.Rounded -> Path().apply { addRoundRect(outline.roundRect) }
            is Outline.Rectangle -> Path().apply { addRect(outline.rect) }
        }
        drawContext.canvas.save()
        drawContext.canvas.clipPath(path)
        translate(-offset.x, -offset.y) {
            drawLayer(bucket)
        }
        drawContext.canvas.restore()
    }
}
