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
import com.aistudio.netgate.BuildConfig
import com.aistudio.netgate.ui.visual.diagnostics.BackdropCaptureDiagnostics
import io.github.fletchmckee.liquid.LiquidState
import io.github.fletchmckee.liquid.liquefiable
import io.github.fletchmckee.liquid.rememberLiquidState
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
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
    return NativeBackdropSourceElement(
        layer = layer,
        holder = holder,
        density = density,
        layoutDirection = layoutDirection
    )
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

/**
 * Immutable copy of the backdrop capture counters at one moment in time.
 * Safe to read from any thread, safe to keep after later counters change.
 */
data class BackdropCaptureSnapshot(
    val sourceRecordCount: Long,
    val bucketRecordCount: Long,
    val consumerInvalidationCount: Long,
    val contentRecordCount: Long,
    val activeBucketCount: Int,
    val recordingTimeNanos: Long,
    val sourceInvalidationCount: Long = 0L,
    val contentInvalidationCount: Long = 0L,
    val scrollInvalidationCount: Long = 0L,
    /** True after release. The lifetime counters stay readable. */
    val released: Boolean = false
) {
    val recordingTimeMillis: Long get() = recordingTimeNanos / 1_000_000L

    /** False once [released], so a released holder is not read as an idle active holder. */
    val isActive: Boolean get() = !released
}

/**
 * Debug-only, low-overhead counters for one backdrop holder.
 *
 * Counting is off when [enabled] is false, which is the normal case for release builds. When it
 * is off no clock call and no atomic update runs, only a volatile read per instrumented site.
 *
 * This class only observes. It never changes recording, invalidation, caching or rendering.
 */
class BackdropCaptureStats(
    @Volatile var enabled: Boolean = BuildConfig.DEBUG
) {
    private val sourceRecords = AtomicLong(0L)
    private val bucketRecords = AtomicLong(0L)
    private val consumerInvalidations = AtomicLong(0L)
    private val sourceInvalidations = AtomicLong(0L)
    private val contentInvalidations = AtomicLong(0L)
    private val scrollInvalidations = AtomicLong(0L)
    private val contentRecords = AtomicLong(0L)
    private val activeBuckets = AtomicInteger(0)
    private val recordingNanos = AtomicLong(0L)
    @Volatile
    private var released = false

    /**
     * Returns a start stamp for a recording block, or 0 when counting is off.
     * 0 makes the matching note call skip the clock read and the time add.
     */
    fun beginRecording(): Long = if (enabled) System.nanoTime() else 0L

    fun noteSourceRecord(startNanos: Long) {
        if (!enabled) return
        sourceRecords.incrementAndGet()
        addRecordingTime(startNanos)
    }

    fun noteBucketRecord(startNanos: Long) {
        if (!enabled) return
        bucketRecords.incrementAndGet()
        addRecordingTime(startNanos)
    }

    fun noteContentRecord(startNanos: Long) {
        if (!enabled) return
        contentRecords.incrementAndGet()
        addRecordingTime(startNanos)
    }

    /**
     * Adds [count] consumer invalidations caused by a new source record.
     * Non-positive counts are ignored.
     */
    fun noteSourceInvalidations(count: Int) {
        if (!enabled || count <= 0) return
        val n = count.toLong()
        sourceInvalidations.addAndGet(n)
        consumerInvalidations.addAndGet(n)
    }

    /** Adds [count] consumer invalidations caused by a new content record. */
    fun noteContentInvalidations(count: Int) {
        if (!enabled || count <= 0) return
        val n = count.toLong()
        contentInvalidations.addAndGet(n)
        consumerInvalidations.addAndGet(n)
    }

    /** Adds [count] consumer invalidations caused by a scroll or fling recapture request. */
    fun noteScrollInvalidations(count: Int) {
        if (!enabled || count <= 0) return
        val n = count.toLong()
        scrollInvalidations.addAndGet(n)
        consumerInvalidations.addAndGet(n)
    }

    /** Marks this stats object as belonging to a released holder. Counters are kept. */
    fun markReleased() {
        released = true
    }

    fun setActiveBucketCount(count: Int) {
        if (!enabled) return
        activeBuckets.set(count)
    }

    private fun addRecordingTime(startNanos: Long) {
        if (startNanos == 0L) return
        val elapsed = System.nanoTime() - startNanos
        if (elapsed > 0L) recordingNanos.addAndGet(elapsed)
    }

    fun snapshot(): BackdropCaptureSnapshot = BackdropCaptureSnapshot(
        sourceRecordCount = sourceRecords.get(),
        bucketRecordCount = bucketRecords.get(),
        consumerInvalidationCount = consumerInvalidations.get(),
        contentRecordCount = contentRecords.get(),
        activeBucketCount = activeBuckets.get(),
        recordingTimeNanos = recordingNanos.get(),
        sourceInvalidationCount = sourceInvalidations.get(),
        contentInvalidationCount = contentInvalidations.get(),
        scrollInvalidationCount = scrollInvalidations.get(),
        released = released
    )
}

class NativeBackdropBlurHolder(
    val sourceLayer: GraphicsLayer,
    val contentLayer: GraphicsLayer?,
    val density: Density,
    val layoutDirection: LayoutDirection,
    val graphicsContext: GraphicsContext? = null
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

    /** Debug-only counters. Inspect with [BackdropCaptureStats.snapshot]. */
    val stats = BackdropCaptureStats()

    init {
        BackdropCaptureDiagnostics.register(stats)
    }

    val contentOriginState = mutableStateOf(Offset.Unspecified)
    var backdropOriginState: State<Offset> = mutableStateOf(Offset.Unspecified)
    private val maxBuckets = 16
    // Access-ordered: buckets that are actively read move to the most-recently-used end,
    // so eviction drops the least-recently-used bucket instead of one still in use.
    private val buckets = LinkedHashMap<BucketKey, GraphicsLayer>(16, 0.75f, true)
    private val bucketLock = Any()
    private val bucketTouchFrame = mutableMapOf<BucketKey, Long>()
    @Volatile
    private var consumerCount = 0
    private val ownedBuckets = mutableSetOf<BucketKey>()
    private val effectsSet = mutableSetOf<BucketKey>()
    private val lastFrameToken = mutableMapOf<BucketKey, Long>()
    private val consumerLock = Any()
    private val surfaceConsumers = LinkedHashMap<Any, ConsumerRegistration>()
    private val contentRecorders = LinkedHashMap<Any, () -> Unit>()
    private val sourceRecorders = LinkedHashMap<Any, () -> Unit>()
    @Volatile
    var currentFrameId: Long = 0L
    @Volatile
    var currentContentFrameId: Long = 0L

    fun hasConsumers(): Boolean = consumerCount > 0

    fun registerSourceRecorder(key: Any, invalidate: () -> Unit) {
        synchronized(consumerLock) {
            sourceRecorders[key] = invalidate
        }
    }

    fun unregisterSourceRecorder(key: Any) {
        synchronized(consumerLock) {
            sourceRecorders.remove(key)
        }
    }

    fun registerConsumer(key: Any, includeContent: Boolean, invalidate: () -> Unit) {
        val sourcesToInvalidate: List<() -> Unit>
        synchronized(consumerLock) {
            val wasEmpty = surfaceConsumers.isEmpty()
            surfaceConsumers[key] = ConsumerRegistration(includeContent, invalidate)
            consumerCount = surfaceConsumers.size
            sourcesToInvalidate = if (wasEmpty && sourceLayer.size.width <= 0) {
                sourceRecorders.values.toList()
            } else {
                emptyList()
            }
        }
        sourcesToInvalidate.forEach { it() }
    }

    fun unregisterConsumer(key: Any) {
        synchronized(consumerLock) {
            surfaceConsumers.remove(key)
            consumerCount = surfaceConsumers.size
        }
    }

    fun registerContentRecorder(key: Any, invalidate: () -> Unit) {
        synchronized(consumerLock) {
            contentRecorders[key] = invalidate
        }
    }

    fun unregisterContentRecorder(key: Any) {
        synchronized(consumerLock) {
            contentRecorders.remove(key)
        }
    }

    fun notifyBackdropUpdated() {
        val targets = synchronized(consumerLock) {
            if (surfaceConsumers.isEmpty()) emptyList() else surfaceConsumers.values.map { it.invalidate }
        }
        targets.forEach { it() }
        stats.noteSourceInvalidations(targets.size)
    }

    fun notifyContentUpdated() {
        val targets = synchronized(consumerLock) {
            if (surfaceConsumers.isEmpty()) emptyList() else surfaceConsumers.values.filter { it.includeContent }.map { it.invalidate }
        }
        targets.forEach { it() }
        stats.noteContentInvalidations(targets.size)
    }

    fun notifyContentNeedsRecapture() {
        currentContentFrameId += 1
        val recorders: List<() -> Unit>
        val consumers: List<() -> Unit>
        synchronized(consumerLock) {
            if (surfaceConsumers.isEmpty()) return
            recorders = contentRecorders.values.toList()
            consumers = surfaceConsumers.values.filter { it.includeContent }.map { it.invalidate }
        }
        recorders.forEach { it() }
        consumers.forEach { it() }
        stats.noteScrollInvalidations(consumers.size)
    }

    private fun toBucketPx(radiusPx: Float): Int = (radiusPx / 4f).roundToInt().coerceAtLeast(1) * 4

    private fun toSaturationBucket(saturation: Float): Int = (saturation * 10f).roundToInt().coerceIn(2, 20)

    fun ensureBucket(
        radiusPx: Float,
        layer: GraphicsLayer? = null,
        includeContent: Boolean = false,
        saturation: Float = 1f
    ) {
        synchronized(bucketLock) {
            if (radiusPx <= 0f) return
            val key = BucketKey(toBucketPx(radiusPx), toSaturationBucket(saturation), includeContent)
            if (key in buckets) {
                // Touch access order so an in-use bucket is not treated as the oldest.
                buckets[key]
                if (consumerCount > 0) bucketTouchFrame[key] = currentFrameId
                return
            }
            val createdLayer = graphicsContext?.createGraphicsLayer()
            val resolvedLayer = createdLayer ?: layer ?: return
            if (buckets.size >= maxBuckets) {
                // With active consumers, only evict buckets that have been inactive for a
                // few frames. This prevents releasing a layer still referenced by a surface.
                // Without consumers, ordinary LRU eviction remains available for cleanup.
                val candidate = if (consumerCount > 0) {
                    buckets.keys.firstOrNull { candidate ->
                        (bucketTouchFrame[candidate] ?: Long.MIN_VALUE) < currentFrameId - 2
                    }
                } else {
                    buckets.keys.firstOrNull()
                }
                if (candidate != null) {
                    val removed = buckets.remove(candidate)
                    if (ownedBuckets.remove(candidate) && removed != null) {
                        runCatching { graphicsContext?.releaseGraphicsLayer(removed) }
                    }
                    effectsSet.remove(candidate)
                    lastFrameToken.remove(candidate)
                    bucketTouchFrame.remove(candidate)
                }
            }
            buckets[key] = resolvedLayer
            if (createdLayer != null) {
                ownedBuckets.add(key)
            }
            if (consumerCount > 0) bucketTouchFrame[key] = currentFrameId
            stats.setActiveBucketCount(buckets.size)
        }
    }

    fun bucketLayer(
        radiusPx: Float,
        includeContent: Boolean = false,
        saturation: Float = 1f
    ): GraphicsLayer? {
        if (radiusPx <= 0f) return null
        val key = BucketKey(toBucketPx(radiusPx), toSaturationBucket(saturation), includeContent)
        synchronized(bucketLock) {
            if (consumerCount > 0) bucketTouchFrame[key] = currentFrameId
            return buckets[key]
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
        val recordStartNanos = stats.beginRecording()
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
        // Timing stops before effect creation: only the record call is measured.
        stats.noteBucketRecord(recordStartNanos)
        if (key !in effectsSet) {
            val resolvedSat = satBucket / 10f
            layer.renderEffect = if (satBucket != 10) {
                BlurRenderer.createChainedAcrylicRenderEffect(bucketPx.toFloat(), resolvedSat)
            } else {
                BlurRenderer.createBlurRenderEffect(bucketPx.toFloat())
            }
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
            ownedBuckets.toList().forEach { key ->
                val layer = buckets.remove(key)
                if (layer != null) {
                    runCatching { graphicsContext?.releaseGraphicsLayer(layer) }
                }
            }
            ownedBuckets.clear()
            buckets.clear()
            effectsSet.clear()
            lastFrameToken.clear()
            bucketTouchFrame.clear()
            stats.setActiveBucketCount(0)
        }
        synchronized(consumerLock) {
            surfaceConsumers.clear()
            contentRecorders.clear()
            sourceRecorders.clear()
            consumerCount = 0
        }
        stats.markReleased()
        // Remove the released holder from diagnostics after marking it released, so a stale
        // entry cannot outlive the holder. Matching by stats identity ensures only this holder
        // is removed; a newer holder with different stats stays registered.
        BackdropCaptureDiagnostics.unregister(this)
    }
}

private data class NativeBackdropSourceElement(
    val layer: GraphicsLayer,
    val holder: NativeBackdropBlurHolder?,
    val density: Density,
    val layoutDirection: LayoutDirection
) : ModifierNodeElement<NativeBackdropSourceNode>() {
    override fun create(): NativeBackdropSourceNode = NativeBackdropSourceNode(
        layer = layer,
        holder = holder,
        composeDensity = density,
        layoutDirection = layoutDirection
    )

    override fun update(node: NativeBackdropSourceNode) {
        node.updateState(layer, holder, density, layoutDirection)
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "nativeBackdropSource"
    }
}

private class NativeBackdropSourceNode(
    private var layer: GraphicsLayer,
    private var holder: NativeBackdropBlurHolder?,
    private var composeDensity: Density,
    private var layoutDirection: LayoutDirection
) : Modifier.Node(), DrawModifierNode {

    override fun onAttach() {
        holder?.registerSourceRecorder(this) { invalidateDraw() }
    }

    override fun onDetach() {
        holder?.unregisterSourceRecorder(this)
    }

    fun updateState(
        newLayer: GraphicsLayer,
        newHolder: NativeBackdropBlurHolder?,
        newDensity: Density,
        newLayoutDirection: LayoutDirection
    ) {
        if (holder !== newHolder) {
            holder?.unregisterSourceRecorder(this)
            holder = newHolder
            if (isAttached) {
                holder?.registerSourceRecorder(this) { invalidateDraw() }
            }
        }
        layer = newLayer
        composeDensity = newDensity
        layoutDirection = newLayoutDirection
    }

    override fun ContentDrawScope.draw() {
        val currentHolder = holder
        if (currentHolder == null || currentHolder.hasConsumers()) {
            currentHolder?.let { it.currentFrameId = it.currentFrameId + 1 }
            val targetSize = IntSize(
                size.width.toInt().coerceAtLeast(1),
                size.height.toInt().coerceAtLeast(1)
            )
            val stats = currentHolder?.stats
            val recordStartNanos = stats?.beginRecording() ?: 0L
            println("SOURCE_RECORDING size=" + targetSize + " holder=" + (currentHolder != null))
            layer.record(composeDensity, layoutDirection, targetSize) {
                this@draw.drawContent()
            }
            stats?.noteSourceRecord(recordStartNanos)
            currentHolder?.notifyBackdropUpdated()
        }
        drawContent()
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
        val currentHolder = holder
        if (currentHolder == null || currentHolder.hasConsumers()) {
            val targetSize = IntSize(
                size.width.toInt().coerceAtLeast(1),
                size.height.toInt().coerceAtLeast(1)
            )
            val stats = currentHolder?.stats
            val recordStartNanos = stats?.beginRecording() ?: 0L
            layer.record(composeDensity, layoutDirection, targetSize) {
                this@draw.drawContent()
            }
            stats?.noteContentRecord(recordStartNanos)
            currentHolder?.let {
                it.currentContentFrameId += 1
                it.notifyContentUpdated()
            }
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
    val layoutDirection: LayoutDirection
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
        layoutDirection = layoutDirection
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
            newLayoutDirection = layoutDirection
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
    private var layoutDirection: LayoutDirection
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
        newLayoutDirection: LayoutDirection
    ) {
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
        if (size.width > 0f && size.height > 0f && radiusPx > 0f) {
            val surfacePos = surfaceOffsetState.value
            val backdropOrigin = backdropOriginState.value
            val originsValid = surfacePos != Offset.Unspecified &&
                backdropOrigin != Offset.Unspecified &&
                (!includeContent || holder.contentOriginState.value != Offset.Unspecified)
            if (originsValid) {
                val w = size.width.toInt().coerceAtLeast(1)
                val h = size.height.toInt().coerceAtLeast(1)
                val offset = surfacePos - backdropOrigin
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
                )
                if (bucket != null) {
                    val outline = shape.createOutline(size, layoutDirection, composeDensity)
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
        }
        drawContent()
    }
}

@SuppressLint("NewApi")
fun Modifier.nativeBackdropBlur(
    holder: NativeBackdropBlurHolder?,
    shape: androidx.compose.ui.graphics.Shape,
    surfaceOffsetState: State<Offset>,
    backdropOriginState: State<Offset>,
    radiusPx: Float,
    includeContent: Boolean = false,
    saturation: Float = 1f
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
            layoutDirection = layoutDirection
        )
    )
}
