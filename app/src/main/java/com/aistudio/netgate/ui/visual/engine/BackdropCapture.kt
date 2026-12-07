package com.aistudio.netgate.ui.visual.engine

import android.annotation.SuppressLint
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.GraphicsContext
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalGraphicsContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.Velocity
import com.aistudio.netgate.ui.visual.diagnostics.BlurPipelineDiagnostics
import com.aistudio.netgate.ui.visual.diagnostics.BlurPipelineReport
import com.aistudio.netgate.ui.visual.diagnostics.BlurPipelineStage
import com.aistudio.netgate.ui.visual.diagnostics.BlurSamplingPolicy
import com.aistudio.netgate.ui.visual.diagnostics.VisualBlurSurfaceType
import io.github.fletchmckee.liquid.LiquidState
import io.github.fletchmckee.liquid.liquefiable
import io.github.fletchmckee.liquid.rememberLiquidState
import java.util.Collections
import java.util.IdentityHashMap
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.roundToInt

@Composable
fun rememberBackdropCapture(enabled: Boolean): LiquidState? =
    if (enabled) rememberLiquidState() else null

fun Modifier.glassCaptureRoot(state: LiquidState?): Modifier =
    if (state != null) this.liquefiable(state) else this

val LocalNativeBackdropLayer = compositionLocalOf<GraphicsLayer?> { null }
val LocalNativeContentLayer = compositionLocalOf<GraphicsLayer?> { null }
val LocalNativeContentOrigin = compositionLocalOf { mutableStateOf(Offset.Unspecified) }
val LocalNativeBackdropOrigin = compositionLocalOf { mutableStateOf(Offset.Unspecified) }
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
        holder?.notifyBackdropUpdated()
        drawContent()
    }
}

@Composable
fun Modifier.nativeBackdropContentModifier(
    layer: GraphicsLayer?,
    originState: MutableState<Offset>,
    holder: NativeBackdropBlurHolder?
): Modifier {
    if (layer == null) return this
    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current
    val nestedScrollConnection = remember(holder) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (available != Offset.Zero) {
                    holder?.notifyContentNeedsRecapture()
                }
                return Offset.Zero
            }

            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource
            ): Offset {
                if (consumed != Offset.Zero) {
                    holder?.notifyContentNeedsRecapture()
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (available != Velocity.Zero) {
                    holder?.notifyContentNeedsRecapture()
                }
                return Velocity.Zero
            }
        }
    }
    return this
        .onGloballyPositioned { coords -> originState.value = coords.positionInWindow() }
        .nestedScroll(nestedScrollConnection)
        .then(
            NativeContentCaptureElement(
                layer = layer,
                holder = holder,
                density = density,
                layoutDirection = layoutDirection
            )
        )
}

class NativeBackdropBlurHolder(
    val sourceLayer: GraphicsLayer,
    val contentLayer: GraphicsLayer?,
    val density: Density,
    val layoutDirection: LayoutDirection,
    val graphicsContext: GraphicsContext? = null,
    val blurQuality: BlurQuality = BlurProcessing.defaultQuality
) {
    private data class BucketKey(
        val radiusBucketPx: Int,
        val saturationBucket: Int,
        val includeContent: Boolean
    )

    private data class ConsumerRegistration(
        val includeContent: Boolean,
        val invalidate: () -> Unit
    )

    val contentOriginState = mutableStateOf(Offset.Unspecified)
    var backdropOriginState: State<Offset> = mutableStateOf(Offset.Unspecified)
    private val maxBuckets = 16
    // Access-ordered: buckets that are actively read move to the most-recently-used end,
    // so eviction drops the least-recently-used bucket instead of one still in use.
    private val buckets = LinkedHashMap<BucketKey, GraphicsLayer>(16, 0.75f, true)
    private val bucketLock = Any()
    @Volatile
    private var released = false
    private val bucketTouchFrame = mutableMapOf<BucketKey, Long>()
    @Volatile
    private var consumerCount = 0
    private val ownedBuckets = mutableSetOf<BucketKey>()
    // Every owned layer that has not yet been released, including layers deferred by an
    // active lease. This is the strict live-resource budget checked by ensureBucket.
    private val ownedLayerRefs: MutableSet<GraphicsLayer> =
        Collections.newSetFromMap(IdentityHashMap<GraphicsLayer, Boolean>())
    private val activeLeaseCounts = IdentityHashMap<GraphicsLayer, Int>()
    private val pendingOwnedLayers: MutableSet<GraphicsLayer> =
        Collections.newSetFromMap(IdentityHashMap<GraphicsLayer, Boolean>())
    private val effectsSet = mutableSetOf<BucketKey>()
    private val lastFrameToken = mutableMapOf<BucketKey, Long>()
    private val consumerLock = Any()
    private val surfaceConsumers = LinkedHashMap<Any, ConsumerRegistration>()
    private val contentRecorders = LinkedHashMap<Any, () -> Unit>()
    @Volatile
    var currentFrameId: Long = 0L
    @Volatile
    var currentContentFrameId: Long = 0L

    fun registerConsumer(key: Any, includeContent: Boolean, invalidate: () -> Unit) {
        synchronized(consumerLock) {
            if (released) return
            surfaceConsumers[key] = ConsumerRegistration(includeContent, invalidate)
            consumerCount = surfaceConsumers.size
        }
    }

    fun unregisterConsumer(key: Any) {
        synchronized(consumerLock) {
            if (released) return
            surfaceConsumers.remove(key)
            consumerCount = surfaceConsumers.size
        }
    }

    fun registerContentRecorder(key: Any, invalidate: () -> Unit) {
        synchronized(consumerLock) {
            if (released) return
            contentRecorders[key] = invalidate
        }
    }

    fun unregisterContentRecorder(key: Any) {
        synchronized(consumerLock) {
            if (released) return
            contentRecorders.remove(key)
        }
    }

    fun notifyBackdropUpdated() {
        // Keep the released check, snapshot and callback invocation in the same critical
        // section as release()'s consumer clearing. This guarantees release() cannot complete
        // while a notification is still scheduling invalidation work.
        synchronized(consumerLock) {
            if (released) return
            val targets = surfaceConsumers.values.map { it.invalidate }
            targets.forEach { it() }
        }
    }

    fun notifyContentUpdated() {
        synchronized(consumerLock) {
            if (released) return
            val targets = surfaceConsumers.values.filter { it.includeContent }.map { it.invalidate }
            targets.forEach { it() }
        }
    }

    fun notifyContentNeedsRecapture() {
        synchronized(consumerLock) {
            if (released) return
            currentContentFrameId += 1
            val recorders = contentRecorders.values.toList()
            val consumers = surfaceConsumers.values.filter { it.includeContent }.map { it.invalidate }
            recorders.forEach { it() }
            consumers.forEach { it() }
        }
    }

    /** Snapshot of the captured source dimensions; (0,0) means the capture never produced pixels. */
    fun sourceSize(): IntSize = IntSize(sourceLayer.size.width, sourceLayer.size.height)

    /** Whether a GPU blur effect was successfully installed on the bucket for this request. */
    fun hasEffect(radiusPx: Float, includeContent: Boolean = false, saturation: Float = 1f): Boolean {
        if (radiusPx <= 0f) return false
        val key = BucketKey(toBucketPx(radiusPx), toSaturationBucket(saturation), includeContent)
        synchronized(bucketLock) {
            return !released && key in effectsSet && key in buckets
        }
    }

    private fun toBucketPx(radiusPx: Float): Int = (radiusPx / 4f).roundToInt().coerceAtLeast(1) * 4

    private fun toSaturationBucket(saturation: Float): Int = (saturation * 10f).roundToInt().coerceIn(2, 20)

    private fun isLeasedLocked(layer: GraphicsLayer): Boolean =
        (activeLeaseCounts[layer] ?: 0) > 0

    private fun releaseOwnedLayerLocked(layer: GraphicsLayer) {
        if (ownedLayerRefs.remove(layer)) {
            runCatching { graphicsContext?.releaseGraphicsLayer(layer) }
        }
    }

    private fun releaseOrDeferOwnedLayerLocked(layer: GraphicsLayer) {
        if (isLeasedLocked(layer)) {
            pendingOwnedLayers.add(layer)
        } else {
            releaseOwnedLayerLocked(layer)
        }
    }

    fun ensureBucket(
        radiusPx: Float,
        layer: GraphicsLayer? = null,
        includeContent: Boolean = false,
        saturation: Float = 1f
    ) {
        synchronized(bucketLock) {
            if (released) return
            if (radiusPx <= 0f) return
            val key = BucketKey(toBucketPx(radiusPx), toSaturationBucket(saturation), includeContent)
            if (key in buckets) {
                // Touch access order so an in-use bucket is not treated as the oldest.
                buckets[key]
                if (consumerCount > 0) bucketTouchFrame[key] = currentFrameId
                return
            }
            if (buckets.size >= maxBuckets) {
                // With active consumers, only evict buckets that have been inactive for a
                // few frames. This prevents releasing a layer still referenced by a surface.
                // Without consumers, ordinary LRU eviction remains available for cleanup.
                // At frame zero every touched bucket is protected, so a full map simply
                // refuses new keys instead of growing past the limit.
                // A leased layer is never a candidate: freeing it would only defer the free
                // and there would be no owned-layer budget left for the replacement.
                val candidate = if (consumerCount > 0) {
                    buckets.entries.firstOrNull { (candidate, candidateLayer) ->
                        !isLeasedLocked(candidateLayer) &&
                            (bucketTouchFrame[candidate] ?: Long.MIN_VALUE) < currentFrameId - 2
                    }?.key
                } else {
                    buckets.entries.firstOrNull { (_, candidateLayer) ->
                        !isLeasedLocked(candidateLayer)
                    }?.key
                }
                if (candidate == null) {
                    // Capacity is exhausted and every candidate is protected or leased. Skip
                    // allocation and let the caller render without this native blur bucket.
                    return
                }
                val removed = buckets.remove(candidate)
                if (removed != null && ownedBuckets.remove(candidate)) {
                    releaseOrDeferOwnedLayerLocked(removed)
                }
                effectsSet.remove(candidate)
                lastFrameToken.remove(candidate)
                bucketTouchFrame.remove(candidate)
            }
            // Allocate only after a slot is guaranteed, so a saturated map never grows.
            // The owned-layer budget counts both active buckets and pending leased layers.
            val createdLayer = graphicsContext
                ?.takeIf { ownedLayerRefs.size < maxBuckets }
                ?.createGraphicsLayer()
            val resolvedLayer = createdLayer ?: layer ?: return
            buckets[key] = resolvedLayer
            if (createdLayer != null) {
                ownedBuckets.add(key)
                ownedLayerRefs.add(resolvedLayer)
            }
            if (consumerCount > 0) bucketTouchFrame[key] = currentFrameId
        }
    }

    /**
     * Returns the current layer without pinning it. This is suitable for inspection and tests,
     * but callers must not draw it: use [acquireBucketLayer] and close the returned lease in a
     * finally block so eviction or holder release cannot free the layer while it is in use.
     */
    fun bucketLayer(
        radiusPx: Float,
        includeContent: Boolean = false,
        saturation: Float = 1f
    ): GraphicsLayer? {
        if (radiusPx <= 0f) return null
        val key = BucketKey(toBucketPx(radiusPx), toSaturationBucket(saturation), includeContent)
        synchronized(bucketLock) {
            if (released) return null
            if (key in buckets && consumerCount > 0) {
                bucketTouchFrame[key] = currentFrameId
            }
            return buckets[key]
        }
    }

    class BucketLease internal constructor(
        private val holder: NativeBackdropBlurHolder,
        val layer: GraphicsLayer
    ) {
        private val closed = AtomicBoolean(false)

        fun close() {
            if (!closed.compareAndSet(false, true)) return
            holder.releaseLease(layer)
        }
    }

    /**
     * Pins the bucket layer for a draw. The lock is released before the caller draws. If the
     * bucket is evicted or the holder is released while the lease is open, the GraphicsLayer
     * release is deferred until [BucketLease.close].
     */
    fun acquireBucketLayer(
        radiusPx: Float,
        includeContent: Boolean = false,
        saturation: Float = 1f
    ): BucketLease? {
        if (radiusPx <= 0f) return null
        val key = BucketKey(toBucketPx(radiusPx), toSaturationBucket(saturation), includeContent)
        synchronized(bucketLock) {
            if (released) return null
            val layer = buckets[key] ?: return null
            if (consumerCount > 0) bucketTouchFrame[key] = currentFrameId
            activeLeaseCounts[layer] = (activeLeaseCounts[layer] ?: 0) + 1
            return BucketLease(this, layer)
        }
    }

    private fun releaseLease(layer: GraphicsLayer) {
        synchronized(bucketLock) {
            val count = activeLeaseCounts[layer] ?: return
            if (count <= 1) {
                activeLeaseCounts.remove(layer)
                if (pendingOwnedLayers.remove(layer)) {
                    releaseOwnedLayerLocked(layer)
                }
            } else {
                activeLeaseCounts[layer] = count - 1
            }
        }
    }

    @SuppressLint("NewApi")
    fun recordBucketIfNeeded(
        radiusPx: Float,
        size: IntSize,
        includeContent: Boolean = false,
        saturation: Float = 1f
    ) {
        synchronized(bucketLock) {
        if (released) return
        if (radiusPx <= 0f) return
        val bucketPx = toBucketPx(radiusPx)
        val satBucket = toSaturationBucket(saturation)
        val key = BucketKey(bucketPx, satBucket, includeContent)
        if (key !in buckets) {
            ensureBucket(radiusPx, layer = null, includeContent = includeContent, saturation = saturation)
        }
        val layer = buckets[key] ?: return
        // Defensive origin validation: never record using Offset.Unspecified, which would
        // propagate NaN into coordinate math / layer translation. Backdrop-only buckets need
        // a valid backdrop origin; content-inclusive buckets need both. Invalid origins skip
        // recording without consuming/updating the frame token, so a later valid origin can
        // still trigger a recording. Offset.Zero remains a valid origin.
        val backdropOrigin = backdropOriginState.value
        if (backdropOrigin == Offset.Unspecified) return
        val contentOrigin = if (includeContent) contentOriginState.value else null
        if (includeContent && contentOrigin == Offset.Unspecified) return
        // The capture region must be the shared backdrop layer, never the consuming surface.
        // If the backdrop layer has not been sized yet, skip this frame instead of recording
        // a surface-sized bucket that would be misaligned with the backdrop.
        if (sourceLayer.size.width <= 0 || sourceLayer.size.height <= 0) return
        val frameToken = if (includeContent) (currentFrameId * 31L) + currentContentFrameId else currentFrameId
        if (lastFrameToken[key] == frameToken) return
        val recordSize = sourceLayer.size
        // Touch the bucket so LRU eviction protects buckets still being rendered.
        buckets[key]
        // A bucket is recorded from the consumer's draw, which already sits inside the capture's
        // display list. Its block therefore uses the non-nesting layer recorder and only draws the
        // already-recorded capture layer; using the DrawScope recorder here would nest the bucket
        // under the capture and draw the capture back into it, which cycles the RenderNode tree.
        layer.record(density, layoutDirection, recordSize) {
            drawLayer(sourceLayer)
            if (includeContent) {
                contentLayer?.let { cl ->
                    if (cl.size.width > 0 && cl.size.height > 0) {
                        val co = contentOrigin!!
                        val dx = co.x - backdropOrigin.x
                        val dy = co.y - backdropOrigin.y
                        translate(dx, dy) { drawLayer(cl) }
                    }
                }
            }
        }
        if (key !in effectsSet) {
            // Backdrop capture is deliberately separated from blur processing: the shared
            // processor owns the RenderEffect pipeline, quality and downsampling.
            BlurProcessing.apply(
                layer,
                BlurProcessingConfig(
                    radiusPx = bucketPx.toFloat(),
                    saturation = satBucket / 10f,
                    saturationChain = satBucket != 10,
                    quality = blurQuality
                )
            )
            effectsSet.add(key)
        }
        val contentWaitingForFirstFrame = includeContent &&
            contentLayer != null &&
            (contentLayer.size.width <= 0 || contentLayer.size.height <= 0)
        if (!contentWaitingForFirstFrame) {
            lastFrameToken[key] = frameToken
        }
        if (consumerCount > 0) bucketTouchFrame[key] = currentFrameId
        }
    }

    fun release() {
        synchronized(bucketLock) {
            if (released) return
            released = true
            ownedBuckets.toList().forEach { key ->
                val layer = buckets.remove(key)
                if (layer != null) {
                    releaseOrDeferOwnedLayerLocked(layer)
                }
            }
            ownedBuckets.clear()
            buckets.clear()
            effectsSet.clear()
            lastFrameToken.clear()
            bucketTouchFrame.clear()
        }
        synchronized(consumerLock) {
            surfaceConsumers.clear()
            contentRecorders.clear()
            consumerCount = 0
        }
    }
}

private data class NativeContentCaptureElement(
    val layer: GraphicsLayer,
    val holder: NativeBackdropBlurHolder?,
    val density: Density,
    val layoutDirection: LayoutDirection
) : ModifierNodeElement<NativeContentCaptureNode>() {
    override fun create(): NativeContentCaptureNode = NativeContentCaptureNode(
        layer = layer,
        holder = holder,
        composeDensity = density,
        layoutDirection = layoutDirection
    )

    override fun update(node: NativeContentCaptureNode) {
        node.updateState(layer, holder, density, layoutDirection)
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "nativeContentCapture"
    }
}

private class NativeContentCaptureNode(
    private var layer: GraphicsLayer,
    private var holder: NativeBackdropBlurHolder?,
    private var composeDensity: Density,
    private var layoutDirection: LayoutDirection
) : Modifier.Node(), DrawModifierNode {

    override fun onAttach() {
        holder?.registerContentRecorder(this) { invalidateDraw() }
    }

    override fun onDetach() {
        holder?.unregisterContentRecorder(this)
    }

    fun updateState(
        newLayer: GraphicsLayer,
        newHolder: NativeBackdropBlurHolder?,
        newDensity: Density,
        newLayoutDirection: LayoutDirection
    ) {
        if (holder !== newHolder) {
            holder?.unregisterContentRecorder(this)
            holder = newHolder
            if (isAttached) {
                holder?.registerContentRecorder(this) { invalidateDraw() }
            }
        }
        layer = newLayer
        composeDensity = newDensity
        layoutDirection = newLayoutDirection
    }

    override fun ContentDrawScope.draw() {
        val targetSize = IntSize(
            size.width.toInt().coerceAtLeast(1),
            size.height.toInt().coerceAtLeast(1)
        )
        layer.record(composeDensity, layoutDirection, targetSize) {
            this@draw.drawContent()
        }
        holder?.let {
            it.currentContentFrameId += 1
            it.notifyContentUpdated()
        }
        drawContent()
    }
}

private data class NativeBackdropBlurConsumerElement(
    val holder: NativeBackdropBlurHolder,
    val shape: androidx.compose.ui.graphics.Shape,
    val surfaceOffsetState: State<Offset>,
    val backdropOriginState: State<Offset>,
    val radiusPx: Float,
    val includeContent: Boolean,
    val saturation: Float,
    val fallbackLayer: GraphicsLayer?,
    val density: Density,
    val layoutDirection: LayoutDirection,
    val surfaceType: VisualBlurSurfaceType,
    val isCapturePass: () -> Boolean
) : ModifierNodeElement<NativeBackdropBlurConsumerNode>() {
    override fun create(): NativeBackdropBlurConsumerNode = NativeBackdropBlurConsumerNode(
        holder = holder,
        shape = shape,
        surfaceOffsetState = surfaceOffsetState,
        backdropOriginState = backdropOriginState,
        radiusPx = radiusPx,
        includeContent = includeContent,
        saturation = saturation,
        fallbackLayer = fallbackLayer,
        composeDensity = density,
        layoutDirection = layoutDirection,
        surfaceType = surfaceType,
        isCapturePass = isCapturePass
    )

    override fun update(node: NativeBackdropBlurConsumerNode) {
        node.updateState(
            newHolder = holder,
            newShape = shape,
            newSurfaceOffsetState = surfaceOffsetState,
            newBackdropOriginState = backdropOriginState,
            newRadiusPx = radiusPx,
            newIncludeContent = includeContent,
            newSaturation = saturation,
            newFallbackLayer = fallbackLayer,
            newDensity = density,
            newLayoutDirection = layoutDirection,
            newSurfaceType = surfaceType,
            newIsCapturePass = isCapturePass
        )
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "nativeBackdropBlurConsumer"
    }
}

private class NativeBackdropBlurConsumerNode(
    private var holder: NativeBackdropBlurHolder,
    private var shape: androidx.compose.ui.graphics.Shape,
    private var surfaceOffsetState: State<Offset>,
    private var backdropOriginState: State<Offset>,
    private var radiusPx: Float,
    private var includeContent: Boolean,
    private var saturation: Float,
    private var fallbackLayer: GraphicsLayer?,
    private var composeDensity: Density,
    private var layoutDirection: LayoutDirection,
    private var surfaceType: VisualBlurSurfaceType,
    private var isCapturePass: () -> Boolean
) : Modifier.Node(), DrawModifierNode {

    override fun onAttach() {
        holder.registerConsumer(this, includeContent) { invalidateDraw() }
    }

    override fun onDetach() {
        holder.unregisterConsumer(this)
    }

    fun updateState(
        newHolder: NativeBackdropBlurHolder,
        newShape: androidx.compose.ui.graphics.Shape,
        newSurfaceOffsetState: State<Offset>,
        newBackdropOriginState: State<Offset>,
        newRadiusPx: Float,
        newIncludeContent: Boolean,
        newSaturation: Float,
        newFallbackLayer: GraphicsLayer?,
        newDensity: Density,
        newLayoutDirection: LayoutDirection,
        newSurfaceType: VisualBlurSurfaceType,
        newIsCapturePass: () -> Boolean
    ) {
        surfaceType = newSurfaceType
        isCapturePass = newIsCapturePass
        val registrationChanged = holder !== newHolder || includeContent != newIncludeContent
        if (registrationChanged) {
            holder.unregisterConsumer(this)
        }
        holder = newHolder
        shape = newShape
        surfaceOffsetState = newSurfaceOffsetState
        backdropOriginState = newBackdropOriginState
        radiusPx = newRadiusPx
        includeContent = newIncludeContent
        saturation = newSaturation
        fallbackLayer = newFallbackLayer
        composeDensity = newDensity
        layoutDirection = newLayoutDirection
        if (registrationChanged && isAttached) {
            holder.registerConsumer(this, includeContent) { invalidateDraw() }
        }
        invalidateDraw()
    }

    override fun ContentDrawScope.draw() {
        BlurPipelineDiagnostics.record(drawBlurredCapture())
        drawContent()
    }

    private fun ContentDrawScope.drawBlurredCapture(): BlurPipelineReport {
        val capture = holder.sourceSize()
        val base = BlurPipelineReport(
            surfaceType = surfaceType,
            stage = BlurPipelineStage.BLUR_NOT_REQUESTED,
            radiusPx = radiusPx,
            captureWidth = capture.width,
            captureHeight = capture.height,
            includeContent = includeContent
        )
        val surfacePos = surfaceOffsetState.value
        val backdropOrigin = backdropOriginState.value
        val resolvedOffset = BackdropGeometry.offset(surfacePos, backdropOrigin)
        val originsValid = resolvedOffset != null &&
            (!includeContent || BackdropGeometry.isValid(holder.contentOriginState.value))
        // A surface must never sample the shared capture while it is being written into it, so the
        // capture pass is checked before any readiness test.
        BlurSamplingPolicy.preflightStage(
            capturePass = isCapturePass(),
            radiusPx = radiusPx,
            surfaceSizeValid = size.width > 0f && size.height > 0f,
            offsetsValid = originsValid,
            captureWidth = capture.width,
            captureHeight = capture.height
        )?.let { stage ->
            return base.copy(
                stage = stage,
                offsetX = if (resolvedOffset != null) resolvedOffset.x else Float.NaN,
                offsetY = if (resolvedOffset != null) resolvedOffset.y else Float.NaN
            )
        }
        val session = base.copy(offsetX = resolvedOffset!!.x, offsetY = resolvedOffset!!.y)
        val w = size.width.toInt().coerceAtLeast(1)
        val h = size.height.toInt().coerceAtLeast(1)
        holder.ensureBucket(
            radiusPx = radiusPx,
            layer = fallbackLayer,
            includeContent = includeContent,
            saturation = saturation
        )
        holder.recordBucketIfNeeded(
            radiusPx = radiusPx,
            size = IntSize(w, h),
            includeContent = includeContent,
            saturation = saturation
        )
        val bucket = holder.bucketLayer(
            radiusPx = radiusPx,
            includeContent = includeContent,
            saturation = saturation
        ) ?: return session.copy(stage = BlurPipelineStage.BUCKET_UNAVAILABLE)
        val effectApplied = holder.hasEffect(
            radiusPx = radiusPx,
            includeContent = includeContent,
            saturation = saturation
        )
        val withBucket = session.copy(
            bucketWidth = bucket.size.width,
            bucketHeight = bucket.size.height,
            effectApplied = effectApplied
        )
        if (!effectApplied) {
            return withBucket.copy(stage = BlurPipelineStage.EFFECT_UNAVAILABLE)
        }
        val lease = holder.acquireBucketLayer(
            radiusPx = radiusPx,
            includeContent = includeContent,
            saturation = saturation
        ) ?: return withBucket.copy(stage = BlurPipelineStage.BUCKET_UNAVAILABLE)
        return try {
            val outline = shape.createOutline(size, layoutDirection, composeDensity)
            val path = when (outline) {
                is Outline.Generic -> outline.path
                is Outline.Rounded -> Path().apply { addRoundRect(outline.roundRect) }
                is Outline.Rectangle -> Path().apply { addRect(outline.rect) }
            }
            drawContext.canvas.save()
            drawContext.canvas.clipPath(path)
            translate(-session.offsetX, -session.offsetY) {
                drawLayer(lease.layer)
            }
            drawContext.canvas.restore()
            withBucket.copy(stage = BlurPipelineStage.APPLIED)
        } finally {
            lease.close()
        }
    }
}

/** Coordinate/origin validation shared by capture consumers; pure and unit-testable. */
object BackdropGeometry {
    /** Offset.Unspecified and non-finite coordinates are invalid; Offset.Zero is valid. */
    fun isValid(origin: Offset): Boolean =
        origin != Offset.Unspecified && origin.x.isFinite() && origin.y.isFinite()

    /** Surface-relative translation into the backdrop, or null when either origin is invalid. */
    fun offset(surface: Offset, backdrop: Offset): Offset? =
        if (isValid(surface) && isValid(backdrop)) surface - backdrop else null
}

@SuppressLint("NewApi")
fun Modifier.nativeBackdropBlur(
    holder: NativeBackdropBlurHolder?,
    shape: androidx.compose.ui.graphics.Shape,
    surfaceOffsetState: State<Offset>,
    backdropOriginState: State<Offset>,
    radiusPx: Float,
    includeContent: Boolean = false,
    saturation: Float = 1f,
    surfaceType: VisualBlurSurfaceType = VisualBlurSurfaceType.OTHER,
    isCapturePass: () -> Boolean = { false }
): Modifier = if (holder == null || radiusPx <= 0f ||
    android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.S
) this else this.composed {
    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current
    val graphicsContext = LocalGraphicsContext.current
    val currentHolder by rememberUpdatedState(holder)
    val currentShape by rememberUpdatedState(shape)
    val currentRadiusPx by rememberUpdatedState(radiusPx)
    val currentIncludeContent by rememberUpdatedState(includeContent)
    val currentSaturation by rememberUpdatedState(saturation)
    // Allocate a per-surface fallback GraphicsLayer only when the holder has no GraphicsContext of
    // its own. In normal production the holder is constructed with LocalGraphicsContext.current, so
    // no fallback layer is allocated and holder-owned bucket layers are used. When the holder was
    // constructed without a GraphicsContext (e.g. direct/test construction), create the fallback
    // using this composition's LocalGraphicsContext.current and pass it to ensureBucket, restoring
    // the previous fallback contract. The fallback layer is owned by this modifier and released on
    // disposal; it is never added to the holder's ownedBuckets, so there is no double release.
    val fallbackLayer = if (holder?.graphicsContext == null) {
        remember(holder, includeContent) { graphicsContext.createGraphicsLayer() }
    } else {
        null
    }
    if (fallbackLayer != null) {
        androidx.compose.runtime.DisposableEffect(fallbackLayer) {
            onDispose { runCatching { graphicsContext.releaseGraphicsLayer(fallbackLayer) } }
        }
    }
    this.then(
        NativeBackdropBlurConsumerElement(
            holder = currentHolder,
            shape = currentShape,
            surfaceOffsetState = surfaceOffsetState,
            backdropOriginState = backdropOriginState,
            radiusPx = currentRadiusPx,
            includeContent = currentIncludeContent,
            saturation = currentSaturation,
            fallbackLayer = fallbackLayer,
            density = density,
            layoutDirection = layoutDirection,
            surfaceType = surfaceType,
            isCapturePass = isCapturePass
        )
    )
}
