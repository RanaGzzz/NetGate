package com.aistudio.netgate

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalGraphicsContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.aistudio.netgate.ui.visual.engine.NativeBackdropBlurHolder
import com.aistudio.netgate.ui.visual.engine.nativeBackdropBlur
import com.aistudio.netgate.ui.visual.engine.rememberNativeBackdrop
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlin.concurrent.thread

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h915dp")
class NativeBackdropBlurFallbackTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `null holder context uses provided fallback layer as bucket`() {
        val sourceHolder = arrayOf<GraphicsLayer?>(null)
        val fallbackHolder = arrayOf<GraphicsLayer?>(null)
        val bucketHolder = arrayOf<GraphicsLayer?>(null)
        composeRule.setContent {
            val source = rememberNativeBackdrop(true)
            val fallback = rememberNativeBackdrop(true)
            sourceHolder[0] = source
            fallbackHolder[0] = fallback
            val density = LocalDensity.current
            val layoutDir = LocalLayoutDirection.current
            if (source != null && fallback != null) {
                val holder = NativeBackdropBlurHolder(source, null, density, layoutDir, null)
                source.record(density, layoutDir, androidx.compose.ui.unit.IntSize(4, 4)) {}
                holder.ensureBucket(10f, layer = fallback, includeContent = false)
                bucketHolder[0] = holder.bucketLayer(10f, includeContent = false)
            }
        }
        composeRule.waitForIdle()
        assertNotNull(sourceHolder[0])
        assertNotNull(fallbackHolder[0])
        assertNotNull(bucketHolder[0])
        assertSame(fallbackHolder[0], bucketHolder[0])
    }

    @Test
    fun `non-null holder context creates and owns its own bucket layer`() {
        val sourceHolder = arrayOf<GraphicsLayer?>(null)
        val bucketHolder = arrayOf<GraphicsLayer?>(null)
        composeRule.setContent {
            val source = rememberNativeBackdrop(true)
            sourceHolder[0] = source
            val density = LocalDensity.current
            val layoutDir = LocalLayoutDirection.current
            val ctx = LocalGraphicsContext.current
            if (source != null) {
                val holder = NativeBackdropBlurHolder(source, null, density, layoutDir, ctx)
                source.record(density, layoutDir, androidx.compose.ui.unit.IntSize(4, 4)) {}
                holder.ensureBucket(10f, includeContent = false)
                bucketHolder[0] = holder.bucketLayer(10f, includeContent = false)
            }
        }
        composeRule.waitForIdle()
        assertNotNull(sourceHolder[0])
        assertNotNull(bucketHolder[0])
        assertTrue(bucketHolder[0] !== sourceHolder[0])
    }

    @Test
    fun `ensureBucket reuses existing bucket for same key`() {
        val sourceHolder = arrayOf<GraphicsLayer?>(null)
        val firstHolder = arrayOf<GraphicsLayer?>(null)
        val secondHolder = arrayOf<GraphicsLayer?>(null)
        composeRule.setContent {
            val source = rememberNativeBackdrop(true)
            val fallback = rememberNativeBackdrop(true)
            sourceHolder[0] = source
            val density = LocalDensity.current
            val layoutDir = LocalLayoutDirection.current
            if (source != null && fallback != null) {
                val holder = NativeBackdropBlurHolder(source, null, density, layoutDir, null)
                source.record(density, layoutDir, androidx.compose.ui.unit.IntSize(4, 4)) {}
                holder.ensureBucket(10f, layer = fallback, includeContent = false)
                firstHolder[0] = holder.bucketLayer(10f, includeContent = false)
                holder.ensureBucket(10f, layer = fallback, includeContent = false)
                secondHolder[0] = holder.bucketLayer(10f, includeContent = false)
            }
        }
        composeRule.waitForIdle()
        assertNotNull(firstHolder[0])
        assertSame(firstHolder[0], secondHolder[0])
    }

    @Test
    fun `fallback layer is released when modifier is disposed`() {
        val createCount = intArrayOf(0)
        val releaseCount = intArrayOf(0)
        val showState = arrayOf<androidx.compose.runtime.MutableState<Boolean>?>(null)
        composeRule.setContent {
            val realCtx = LocalGraphicsContext.current
            val counting = object : androidx.compose.ui.graphics.GraphicsContext {
                override fun createGraphicsLayer(): GraphicsLayer {
                    createCount[0]++
                    return realCtx.createGraphicsLayer()
                }
                override fun releaseGraphicsLayer(layer: GraphicsLayer) {
                    releaseCount[0]++
                    realCtx.releaseGraphicsLayer(layer)
                }
            }
            androidx.compose.runtime.CompositionLocalProvider(LocalGraphicsContext provides counting) {
                val source = rememberNativeBackdrop(true)
                val density = LocalDensity.current
                val layoutDir = LocalLayoutDirection.current
                val offsetState = remember { mutableStateOf(Offset.Unspecified) }
                val backdropOrigin = remember { mutableStateOf(Offset.Unspecified) }
                val holder = remember(source) {
                    source?.let { NativeBackdropBlurHolder(it, null, density, layoutDir, null) }
                }
                val show = remember { mutableStateOf(true) }
                showState[0] = show
                if (show.value && holder != null) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .nativeBackdropBlur(
                                holder = holder,
                                shape = RoundedCornerShape(4.dp),
                                surfaceOffsetState = offsetState,
                                backdropOriginState = backdropOrigin,
                                radiusPx = 8f
                            )
                    )
                }
            }
        }
        composeRule.waitForIdle()
        assertTrue("fallback layer should be created", createCount[0] >= 1)
        val createdBefore = createCount[0]
        val releasedBefore = releaseCount[0]
        showState[0]!!.value = false
        composeRule.waitForIdle()
        assertTrue("fallback layer should be released on disposal", releaseCount[0] > releasedBefore)
        assertTrue(createCount[0] == createdBefore)
    }

    @Test
    fun `eviction releases owned layers and keeps bucket count bounded`() {
        val createCount = intArrayOf(0)
        val releaseCount = intArrayOf(0)
        composeRule.setContent {
            val realCtx = LocalGraphicsContext.current
            val counting = object : androidx.compose.ui.graphics.GraphicsContext {
                override fun createGraphicsLayer(): GraphicsLayer {
                    createCount[0]++
                    return realCtx.createGraphicsLayer()
                }
                override fun releaseGraphicsLayer(layer: GraphicsLayer) {
                    releaseCount[0]++
                    realCtx.releaseGraphicsLayer(layer)
                }
            }
            val source = rememberNativeBackdrop(true)
            val density = LocalDensity.current
            val layoutDir = LocalLayoutDirection.current
            if (source != null) {
                val holder = NativeBackdropBlurHolder(source, null, density, layoutDir, counting)
                source.record(density, layoutDir, androidx.compose.ui.unit.IntSize(4, 4)) {}
                for (i in 0..16) {
                    holder.ensureBucket((i + 1) * 4f, includeContent = false)
                }
            }
        }
        composeRule.waitForIdle()
        assertTrue("should create more than 16 layers", createCount[0] >= 17)
        assertTrue("eviction should release at least one layer", releaseCount[0] >= 1)
    }

    @Test
    fun `recordBucketIfNeeded dedups repeated frames for same key`() {
        composeRule.setContent {
            val source = rememberNativeBackdrop(true)
            val fallback = rememberNativeBackdrop(true)
            val density = LocalDensity.current
            val layoutDir = LocalLayoutDirection.current
            if (source != null && fallback != null) {
                val holder = NativeBackdropBlurHolder(source, null, density, layoutDir, null)
                source.record(density, layoutDir, androidx.compose.ui.unit.IntSize(4, 4)) {}
                holder.backdropOriginState = androidx.compose.runtime.mutableStateOf(Offset.Zero)
                holder.ensureBucket(10f, layer = fallback, includeContent = false)
                val bucketBefore = holder.bucketLayer(10f, includeContent = false)
                assertNotNull(bucketBefore)

                val field = NativeBackdropBlurHolder::class.java.getDeclaredField("lastFrameToken")
                field.isAccessible = true
                @Suppress("UNCHECKED_CAST")
                val tokens = field.get(holder) as MutableMap<Any, Long>

                // First distinct frame: recording proceeds and stores the token.
                holder.currentFrameId = 5L
                holder.recordBucketIfNeeded(10f, androidx.compose.ui.unit.IntSize(4, 4), includeContent = false)
                val key = tokens.keys.first()
                val tokenAfterFirst = tokens[key]

                // Same frame token again: early return, no second recording. Token unchanged.
                holder.recordBucketIfNeeded(10f, androidx.compose.ui.unit.IntSize(4, 4), includeContent = false)
                val tokenAfterDuplicate = tokens[key]
                assertEquals(
                    "duplicate frame must not trigger another recording",
                    tokenAfterFirst,
                    tokenAfterDuplicate
                )

                // New frame token: recording proceeds again and updates the token.
                holder.currentFrameId = 6L
                holder.recordBucketIfNeeded(10f, androidx.compose.ui.unit.IntSize(4, 4), includeContent = false)
                val tokenAfterNewFrame = tokens[key]
                assertNotEquals(
                    "new frame must allow recording again",
                    tokenAfterFirst,
                    tokenAfterNewFrame
                )

                // Bucket remains valid after both operations.
                val bucketAfter = holder.bucketLayer(10f, includeContent = false)
                assertNotNull(bucketAfter)
                assertSame(bucketBefore, bucketAfter)
            }
        }
        composeRule.waitForIdle()
    }

    @Test
    fun `holder defaults both origins to Unspecified`() {
        composeRule.setContent {
            val source = rememberNativeBackdrop(true)
            val density = LocalDensity.current
            val layoutDir = LocalLayoutDirection.current
            if (source != null) {
                val holder = NativeBackdropBlurHolder(source, null, density, layoutDir, null)
                source.record(density, layoutDir, androidx.compose.ui.unit.IntSize(4, 4)) {}
                assertEquals(Offset.Unspecified, holder.contentOriginState.value)
                assertEquals(Offset.Unspecified, holder.backdropOriginState.value)
            }
        }
        composeRule.waitForIdle()
    }

    @Test
    fun `invalid backdrop origin prevents recording`() {
        composeRule.setContent {
            val source = rememberNativeBackdrop(true)
            val fallback = rememberNativeBackdrop(true)
            val density = LocalDensity.current
            val layoutDir = LocalLayoutDirection.current
            if (source != null && fallback != null) {
                val holder = NativeBackdropBlurHolder(source, null, density, layoutDir, null)
                source.record(density, layoutDir, androidx.compose.ui.unit.IntSize(4, 4)) {}
                // backdrop origin stays Unspecified (default after F-12 fix)
                holder.contentOriginState.value = Offset.Zero
                holder.ensureBucket(10f, layer = fallback, includeContent = false)
                val bucket = holder.bucketLayer(10f, includeContent = false)!!
                val sizeBefore = bucket.size

                holder.currentFrameId = 7L
                holder.recordBucketIfNeeded(10f, androidx.compose.ui.unit.IntSize(4, 4), includeContent = false)
                // No recording: token not consumed, size unchanged.
                val field = NativeBackdropBlurHolder::class.java.getDeclaredField("lastFrameToken")
                field.isAccessible = true
                @Suppress("UNCHECKED_CAST")
                val tokens = field.get(holder) as MutableMap<Any, Long>
                assertTrue("token must not be recorded on invalid backdrop origin", tokens.isEmpty())
                assertEquals("bucket must not be recorded", sizeBefore, bucket.size)
            }
        }
        composeRule.waitForIdle()
    }

    @Test
    fun `invalid content origin prevents content-inclusive recording`() {
        composeRule.setContent {
            val source = rememberNativeBackdrop(true)
            val fallback = rememberNativeBackdrop(true)
            val density = LocalDensity.current
            val layoutDir = LocalLayoutDirection.current
            if (source != null && fallback != null) {
                val holder = NativeBackdropBlurHolder(source, null, density, layoutDir, null)
                source.record(density, layoutDir, androidx.compose.ui.unit.IntSize(4, 4)) {}
                holder.backdropOriginState = androidx.compose.runtime.mutableStateOf(Offset.Zero)
                // content origin stays Unspecified
                holder.ensureBucket(10f, layer = fallback, includeContent = true)
                val bucket = holder.bucketLayer(10f, includeContent = true)!!
                val sizeBefore = bucket.size

                holder.currentFrameId = 8L
                holder.currentContentFrameId = 1L
                holder.recordBucketIfNeeded(10f, androidx.compose.ui.unit.IntSize(4, 4), includeContent = true)
                val field = NativeBackdropBlurHolder::class.java.getDeclaredField("lastFrameToken")
                field.isAccessible = true
                @Suppress("UNCHECKED_CAST")
                val tokens = field.get(holder) as MutableMap<Any, Long>
                assertTrue("token must not be recorded on invalid content origin", tokens.isEmpty())
                assertEquals("bucket must not be recorded", sizeBefore, bucket.size)
            }
        }
        composeRule.waitForIdle()
    }

    @Test
    fun `invalid origins do not consume or update dedup token`() {
        composeRule.setContent {
            val source = rememberNativeBackdrop(true)
            val fallback = rememberNativeBackdrop(true)
            val density = LocalDensity.current
            val layoutDir = LocalLayoutDirection.current
            if (source != null && fallback != null) {
                val holder = NativeBackdropBlurHolder(source, null, density, layoutDir, null)
                source.record(density, layoutDir, androidx.compose.ui.unit.IntSize(4, 4)) {}
                holder.ensureBucket(10f, layer = fallback, includeContent = false)

                val field = NativeBackdropBlurHolder::class.java.getDeclaredField("lastFrameToken")
                field.isAccessible = true
                @Suppress("UNCHECKED_CAST")
                val tokens = field.get(holder) as MutableMap<Any, Long>

                // First, a valid recording to establish a token.
                holder.backdropOriginState = androidx.compose.runtime.mutableStateOf(Offset.Zero)
                holder.currentFrameId = 10L
                holder.recordBucketIfNeeded(10f, androidx.compose.ui.unit.IntSize(4, 4), includeContent = false)
                val key = tokens.keys.first()
                val tokenAfterValid = tokens[key]
                assertNotNull(tokenAfterValid)

                // Now invalidate origin and attempt recording on a new frame.
                holder.backdropOriginState = androidx.compose.runtime.mutableStateOf(Offset.Unspecified)
                holder.currentFrameId = 11L
                holder.recordBucketIfNeeded(10f, androidx.compose.ui.unit.IntSize(4, 4), includeContent = false)
                assertEquals("invalid attempt must not update token", tokenAfterValid, tokens[key])
            }
        }
        composeRule.waitForIdle()
    }

    @Test
    fun `transition from Unspecified to valid origin permits recording`() {
        composeRule.setContent {
            val source = rememberNativeBackdrop(true)
            val fallback = rememberNativeBackdrop(true)
            val density = LocalDensity.current
            val layoutDir = LocalLayoutDirection.current
            if (source != null && fallback != null) {
                val holder = NativeBackdropBlurHolder(source, null, density, layoutDir, null)
                source.record(density, layoutDir, androidx.compose.ui.unit.IntSize(4, 4)) {}
                holder.ensureBucket(10f, layer = fallback, includeContent = false)
                val bucket = holder.bucketLayer(10f, includeContent = false)!!

                // Invalid attempt: no recording.
                holder.currentFrameId = 20L
                holder.recordBucketIfNeeded(10f, androidx.compose.ui.unit.IntSize(4, 4), includeContent = false)
                val field = NativeBackdropBlurHolder::class.java.getDeclaredField("lastFrameToken")
                field.isAccessible = true
                @Suppress("UNCHECKED_CAST")
                val tokens = field.get(holder) as MutableMap<Any, Long>
                assertTrue("no token after invalid attempt", tokens.isEmpty())

                // Transition to valid origin on a new frame.
                holder.backdropOriginState = androidx.compose.runtime.mutableStateOf(Offset.Zero)
                holder.currentFrameId = 21L
                holder.recordBucketIfNeeded(10f, androidx.compose.ui.unit.IntSize(4, 4), includeContent = false)
                assertFalse("token must be recorded after transition", tokens.isEmpty())
                assertEquals(androidx.compose.ui.unit.IntSize(4, 4), bucket.size)
            }
        }
        composeRule.waitForIdle()
    }

    @Test
    fun `valid Offset Zero origins are accepted`() {
        composeRule.setContent {
            val source = rememberNativeBackdrop(true)
            val fallback = rememberNativeBackdrop(true)
            val density = LocalDensity.current
            val layoutDir = LocalLayoutDirection.current
            if (source != null && fallback != null) {
                val holder = NativeBackdropBlurHolder(source, null, density, layoutDir, null)
                source.record(density, layoutDir, androidx.compose.ui.unit.IntSize(4, 4)) {}
                holder.backdropOriginState = androidx.compose.runtime.mutableStateOf(Offset.Zero)
                holder.contentOriginState.value = Offset.Zero
                holder.ensureBucket(10f, layer = fallback, includeContent = true)
                val bucket = holder.bucketLayer(10f, includeContent = true)!!

                holder.currentFrameId = 30L
                holder.currentContentFrameId = 2L
                holder.recordBucketIfNeeded(10f, androidx.compose.ui.unit.IntSize(4, 4), includeContent = true)
                val field = NativeBackdropBlurHolder::class.java.getDeclaredField("lastFrameToken")
                field.isAccessible = true
                @Suppress("UNCHECKED_CAST")
                val tokens = field.get(holder) as MutableMap<Any, Long>
                assertFalse("Zero origins must allow recording", tokens.isEmpty())
                assertEquals(androidx.compose.ui.unit.IntSize(4, 4), bucket.size)
            }
        }
        composeRule.waitForIdle()
    }

    @Test
    fun `modal bucket created lazily on first surface use`() {
        composeRule.setContent {
            val realCtx = LocalGraphicsContext.current
            val source = rememberNativeBackdrop(true)
            val density = LocalDensity.current
            val layoutDir = LocalLayoutDirection.current
            if (source != null) {
                val holder = NativeBackdropBlurHolder(source, null, density, layoutDir, realCtx)
                source.record(density, layoutDir, androidx.compose.ui.unit.IntSize(4, 4)) {}
                // No pre-registration (F-09 removal): bucket absent initially.
                assertNull(holder.bucketLayer(12f, includeContent = false))
                // First surface use creates it.
                holder.ensureBucket(12f, includeContent = false)
                assertNotNull(holder.bucketLayer(12f, includeContent = false))
            }
        }
        composeRule.waitForIdle()
    }

    @Test
    fun `multiple surfaces reuse the same bucket`() {
        composeRule.setContent {
            val realCtx = LocalGraphicsContext.current
            val source = rememberNativeBackdrop(true)
            val density = LocalDensity.current
            val layoutDir = LocalLayoutDirection.current
            if (source != null) {
                val holder = NativeBackdropBlurHolder(source, null, density, layoutDir, realCtx)
                source.record(density, layoutDir, androidx.compose.ui.unit.IntSize(4, 4)) {}
                holder.ensureBucket(12f, includeContent = false)
                val first = holder.bucketLayer(12f, includeContent = false)
                // Second surface: ensureBucket is a no-op for existing key.
                holder.ensureBucket(12f, includeContent = false)
                val second = holder.bucketLayer(12f, includeContent = false)
                assertNotNull(first)
                assertSame(first, second)
            }
        }
        composeRule.waitForIdle()
    }

    @Test
    fun `invalid source size prevents recording`() {
        composeRule.setContent {
            val source = rememberNativeBackdrop(true)
            val fallback = rememberNativeBackdrop(true)
            val density = LocalDensity.current
            val layoutDir = LocalLayoutDirection.current
            if (source != null && fallback != null) {
                val holder = NativeBackdropBlurHolder(source, null, density, layoutDir, null)
                holder.backdropOriginState = androidx.compose.runtime.mutableStateOf(Offset.Zero)
                holder.ensureBucket(10f, layer = fallback, includeContent = false)
                val bucket = holder.bucketLayer(10f, includeContent = false)!!
                val sizeBefore = bucket.size

                val field = NativeBackdropBlurHolder::class.java.getDeclaredField("lastFrameToken")
                field.isAccessible = true
                @Suppress("UNCHECKED_CAST")
                val tokens = field.get(holder) as MutableMap<Any, Long>

                holder.currentFrameId = 99L
                holder.recordBucketIfNeeded(10f, androidx.compose.ui.unit.IntSize(4, 4), includeContent = false)
                assertTrue("token must not be recorded when source size is invalid", tokens.isEmpty())
                assertEquals("bucket must not be recorded", sizeBefore, bucket.size)
            }
        }
        composeRule.waitForIdle()
    }

    @Test
    fun `multiple consumers share the same bucket`() {
        composeRule.setContent {
            val source = rememberNativeBackdrop(true)
            val fallback = rememberNativeBackdrop(true)
            val density = LocalDensity.current
            val layoutDir = LocalLayoutDirection.current
            if (source != null && fallback != null) {
                val holder = NativeBackdropBlurHolder(source, null, density, layoutDir, null)
                holder.registerConsumer("consumer-a", false) {}
                holder.registerConsumer("consumer-b", false) {}
                holder.ensureBucket(10f, layer = fallback, includeContent = false)
                val first = holder.bucketLayer(10f, includeContent = false)
                holder.ensureBucket(10f, layer = fallback, includeContent = false)
                val second = holder.bucketLayer(10f, includeContent = false)
                assertNotNull(first)
                assertSame(first, second)
                holder.unregisterConsumer("consumer-a")
                holder.unregisterConsumer("consumer-b")
            }
        }
        composeRule.waitForIdle()
    }

    @Test
    fun `multiple consumers use different bucket keys`() {
        composeRule.setContent {
            val source = rememberNativeBackdrop(true)
            val fallback = rememberNativeBackdrop(true)
            val fallback2 = rememberNativeBackdrop(true)
            val density = LocalDensity.current
            val layoutDir = LocalLayoutDirection.current
            if (source != null && fallback != null && fallback2 != null) {
                val holder = NativeBackdropBlurHolder(source, null, density, layoutDir, null)
                holder.registerConsumer("consumer-a", false) {}
                holder.registerConsumer("consumer-b", false) {}
                holder.ensureBucket(10f, layer = fallback, includeContent = false)
                holder.ensureBucket(20f, layer = fallback2, includeContent = false)
                val first = holder.bucketLayer(10f, includeContent = false)
                val second = holder.bucketLayer(20f, includeContent = false)
                assertNotNull(first)
                assertNotNull(second)
                assertTrue(first !== second)
                holder.unregisterConsumer("consumer-a")
                holder.unregisterConsumer("consumer-b")
            }
        }
        composeRule.waitForIdle()
    }

    @Test
    fun `bucket key changes during a consumer lifecycle`() {
        composeRule.setContent {
            val source = rememberNativeBackdrop(true)
            val fallback = rememberNativeBackdrop(true)
            val density = LocalDensity.current
            val layoutDir = LocalLayoutDirection.current
            if (source != null && fallback != null) {
                val holder = NativeBackdropBlurHolder(source, null, density, layoutDir, null)
                holder.registerConsumer("consumer-a", false) {}
                holder.ensureBucket(10f, layer = fallback, includeContent = false)
                holder.ensureBucket(20f, layer = fallback, includeContent = false)
                assertNotNull(holder.bucketLayer(10f, includeContent = false))
                assertNotNull(holder.bucketLayer(20f, includeContent = false))
                holder.unregisterConsumer("consumer-a")
            }
        }
        composeRule.waitForIdle()
    }

    @Test
    fun `one consumer disposing does not affect another`() {
        composeRule.setContent {
            val source = rememberNativeBackdrop(true)
            val fallback = rememberNativeBackdrop(true)
            val density = LocalDensity.current
            val layoutDir = LocalLayoutDirection.current
            if (source != null && fallback != null) {
                val holder = NativeBackdropBlurHolder(source, null, density, layoutDir, null)
                holder.registerConsumer("consumer-a", false) {}
                holder.registerConsumer("consumer-b", false) {}
                holder.ensureBucket(10f, layer = fallback, includeContent = false)
                holder.unregisterConsumer("consumer-a")
                assertNotNull(holder.bucketLayer(10f, includeContent = false))
                holder.unregisterConsumer("consumer-b")
            }
        }
        composeRule.waitForIdle()
    }

    @Test
    fun `active consumers remain protected under bucket capacity pressure`() {
        composeRule.setContent {
            val source = rememberNativeBackdrop(true)
            val fallback = rememberNativeBackdrop(true)
            val density = LocalDensity.current
            val layoutDir = LocalLayoutDirection.current
            if (source != null && fallback != null) {
                val holder = NativeBackdropBlurHolder(source, null, density, layoutDir, null)
                holder.registerConsumer("consumer-a", false) {}
                holder.ensureBucket(4f, layer = fallback, includeContent = false)
                val protectedBucket = holder.bucketLayer(4f, includeContent = false)
                for (i in 0 until 20) {
                    holder.ensureBucket((i + 2) * 4f, layer = fallback, includeContent = false)
                }
                assertNotNull(protectedBucket)
                assertSame(protectedBucket, holder.bucketLayer(4f, includeContent = false))
                holder.unregisterConsumer("consumer-a")
            }
        }
        composeRule.waitForIdle()
    }

    @Test
    fun `bucket is released and recreated after consumers dispose`() {
        val createCount = intArrayOf(0)
        val releaseCount = intArrayOf(0)
        composeRule.setContent {
            val realCtx = LocalGraphicsContext.current
            val counting = object : androidx.compose.ui.graphics.GraphicsContext {
                override fun createGraphicsLayer(): GraphicsLayer {
                    createCount[0]++
                    return realCtx.createGraphicsLayer()
                }

                override fun releaseGraphicsLayer(layer: GraphicsLayer) {
                    releaseCount[0]++
                    realCtx.releaseGraphicsLayer(layer)
                }
            }
            val source = rememberNativeBackdrop(true)
            val density = LocalDensity.current
            val layoutDir = LocalLayoutDirection.current
            if (source != null) {
                val holder = NativeBackdropBlurHolder(source, null, density, layoutDir, counting)
                holder.registerConsumer("consumer-a", false) {}
                holder.ensureBucket(4f, includeContent = false)
                holder.unregisterConsumer("consumer-a")
                for (i in 0 until 20) {
                    holder.ensureBucket((i + 2) * 4f, includeContent = false)
                }
                val createdBefore = createCount[0]
                val releasedBefore = releaseCount[0]
                holder.ensureBucket(4f, includeContent = false)
                assertNotNull(holder.bucketLayer(4f, includeContent = false))
                assertTrue(createCount[0] > createdBefore)
                assertTrue(releaseCount[0] >= releasedBefore)
            }
        }
        composeRule.waitForIdle()
    }

    @Test
    fun `repeated registration and disposal keep consumer count correct`() {
        composeRule.setContent {
            val source = rememberNativeBackdrop(true)
            val density = LocalDensity.current
            val layoutDir = LocalLayoutDirection.current
            val fallback = rememberNativeBackdrop(true)
            if (source != null && fallback != null) {
                val holder = NativeBackdropBlurHolder(source, null, density, layoutDir, null)
                val field = NativeBackdropBlurHolder::class.java.getDeclaredField("consumerCount")
                field.isAccessible = true
                repeat(5) {
                    holder.registerConsumer("consumer-a", false) {}
                    assertEquals(1, field.get(holder) as Int)
                    holder.ensureBucket(10f, layer = fallback, includeContent = false)
                    holder.unregisterConsumer("consumer-a")
                    assertEquals(0, field.get(holder) as Int)
                }
            }
        }
        composeRule.waitForIdle()
    }

    @Test
    fun `strict cap at frame zero protects all buckets`() {
        composeRule.setContent {
            val source = rememberNativeBackdrop(true)
            val fallback = rememberNativeBackdrop(true)
            val density = LocalDensity.current
            val layoutDir = LocalLayoutDirection.current
            if (source != null && fallback != null) {
                val holder = NativeBackdropBlurHolder(source, null, density, layoutDir, null)
                holder.registerConsumer("consumer-a", false) {}
                // currentFrameId intentionally remains 0.
                for (i in 0 until 20) {
                    holder.ensureBucket((i + 1) * 4f, layer = fallback, includeContent = false)
                }
                assertEquals(16, bucketCount(holder))
                assertNull(holder.bucketLayer(80f, includeContent = false))
                assertEquals(16, bucketCount(holder))
                holder.unregisterConsumer("consumer-a")
            }
        }
        composeRule.waitForIdle()
    }

    @Test
    fun `strict cap under same frame saturation`() {
        composeRule.setContent {
            val source = rememberNativeBackdrop(true)
            val fallback = rememberNativeBackdrop(true)
            val density = LocalDensity.current
            val layoutDir = LocalLayoutDirection.current
            if (source != null && fallback != null) {
                val holder = NativeBackdropBlurHolder(source, null, density, layoutDir, null)
                holder.registerConsumer("consumer-a", false) {}
                holder.currentFrameId = 42L
                for (i in 0 until 21) {
                    holder.ensureBucket((i + 1) * 4f, layer = fallback, includeContent = false)
                }
                assertEquals(16, bucketCount(holder))
                assertNull(holder.bucketLayer(84f, includeContent = false))
                holder.unregisterConsumer("consumer-a")
            }
        }
        composeRule.waitForIdle()
    }

    @Test
    fun `strict cap when all buckets recently touched`() {
        composeRule.setContent {
            val source = rememberNativeBackdrop(true)
            val fallback = rememberNativeBackdrop(true)
            val density = LocalDensity.current
            val layoutDir = LocalLayoutDirection.current
            if (source != null && fallback != null) {
                val holder = NativeBackdropBlurHolder(source, null, density, layoutDir, null)
                holder.registerConsumer("consumer-a", false) {}
                holder.currentFrameId = 10L
                for (i in 0 until 16) {
                    holder.ensureBucket((i + 1) * 4f, layer = fallback, includeContent = false)
                }
                holder.currentFrameId = 11L
                for (i in 0 until 16) {
                    holder.bucketLayer((i + 1) * 4f, includeContent = false)
                }
                holder.ensureBucket(68f, layer = fallback, includeContent = false)
                assertEquals(16, bucketCount(holder))
                assertNull(holder.bucketLayer(68f, includeContent = false))
                holder.unregisterConsumer("consumer-a")
            }
        }
        composeRule.waitForIdle()
    }

    @Test
    fun `active consumer bucket survives capacity pressure`() {
        composeRule.setContent {
            val source = rememberNativeBackdrop(true)
            val fallback = rememberNativeBackdrop(true)
            val density = LocalDensity.current
            val layoutDir = LocalLayoutDirection.current
            if (source != null && fallback != null) {
                val holder = NativeBackdropBlurHolder(source, null, density, layoutDir, null)
                holder.registerConsumer("consumer-a", false) {}
                holder.currentFrameId = 20L
                for (i in 0 until 16) {
                    holder.ensureBucket((i + 1) * 4f, layer = fallback, includeContent = false)
                }
                holder.currentFrameId = 30L
                val protectedLayer = holder.bucketLayer(4f, includeContent = false)
                assertNotNull(protectedLayer)
                holder.ensureBucket(68f, layer = fallback, includeContent = false)
                assertEquals(16, bucketCount(holder))
                assertSame(protectedLayer, holder.bucketLayer(4f, includeContent = false))
                assertNotNull(holder.bucketLayer(68f, includeContent = false))
                holder.unregisterConsumer("consumer-a")
            }
        }
        composeRule.waitForIdle()
    }

    @Test
    fun `eligible inactive bucket is evicted and ownership stays consistent`() {
        composeRule.setContent {
            val realCtx = LocalGraphicsContext.current
            val source = rememberNativeBackdrop(true)
            val density = LocalDensity.current
            val layoutDir = LocalLayoutDirection.current
            if (source != null) {
                val holder = NativeBackdropBlurHolder(source, null, density, layoutDir, realCtx)
                holder.currentFrameId = 100L
                for (i in 0 until 16) {
                    holder.ensureBucket((i + 1) * 4f, includeContent = false)
                }
                assertEquals(16, bucketCount(holder))
                assertEquals(16, ownedBucketCount(holder))
                holder.currentFrameId = 200L
                holder.ensureBucket(68f, includeContent = false)
                assertEquals(16, bucketCount(holder))
                assertEquals(16, ownedBucketCount(holder))
                assertNull(holder.bucketLayer(4f, includeContent = false))
                assertNotNull(holder.bucketLayer(68f, includeContent = false))
            }
        }
        composeRule.waitForIdle()
    }

    @Test
    fun `include content buckets count toward the same cap`() {
        composeRule.setContent {
            val source = rememberNativeBackdrop(true)
            val fallback = rememberNativeBackdrop(true)
            val density = LocalDensity.current
            val layoutDir = LocalLayoutDirection.current
            if (source != null && fallback != null) {
                val holder = NativeBackdropBlurHolder(source, null, density, layoutDir, null)
                holder.registerConsumer("consumer-a", true) {}
                holder.currentFrameId = 50L
                for (i in 0 until 8) {
                    holder.ensureBucket((i + 1) * 4f, layer = fallback, includeContent = false)
                    holder.ensureBucket((i + 1) * 4f, layer = fallback, includeContent = true)
                }
                assertEquals(16, bucketCount(holder))
                holder.ensureBucket(36f, layer = fallback, includeContent = false)
                assertEquals(16, bucketCount(holder))
                assertNull(holder.bucketLayer(36f, includeContent = false))
                assertNotNull(holder.bucketLayer(4f, includeContent = true))
                holder.unregisterConsumer("consumer-a")
            }
        }
        composeRule.waitForIdle()
    }

    @Test
    fun `bucket count never exceeds cap during churn`() {
        composeRule.setContent {
            val source = rememberNativeBackdrop(true)
            val fallback = rememberNativeBackdrop(true)
            val density = LocalDensity.current
            val layoutDir = LocalLayoutDirection.current
            if (source != null && fallback != null) {
                val holder = NativeBackdropBlurHolder(source, null, density, layoutDir, null)
                holder.registerConsumer("consumer-a", false) {}
                for (frame in 0L..30L) {
                    holder.currentFrameId = frame
                    for (i in 0 until 20) {
                        holder.ensureBucket((i + 1) * 4f, layer = fallback, includeContent = false)
                    }
                    assertTrue(
                        "bucket count exceeded 16 at frame $frame",
                        bucketCount(holder) <= 16
                    )
                }
                holder.unregisterConsumer("consumer-a")
            }
        }
        composeRule.waitForIdle()
    }

    @Test
    fun `release prevents ensure bucket allocation`() {
        val createCount = intArrayOf(0)
        val releaseCount = intArrayOf(0)
        composeRule.setContent {
            val realCtx = LocalGraphicsContext.current
            val counting = object : androidx.compose.ui.graphics.GraphicsContext {
                override fun createGraphicsLayer(): GraphicsLayer {
                    createCount[0]++
                    return realCtx.createGraphicsLayer()
                }

                override fun releaseGraphicsLayer(layer: GraphicsLayer) {
                    releaseCount[0]++
                    realCtx.releaseGraphicsLayer(layer)
                }
            }
            val source = rememberNativeBackdrop(true)
            val density = LocalDensity.current
            val layoutDir = LocalLayoutDirection.current
            if (source != null) {
                val holder = NativeBackdropBlurHolder(source, null, density, layoutDir, counting)
                holder.ensureBucket(10f)
                assertEquals(1, bucketCount(holder))
                assertEquals(1, ownedBucketCount(holder))
                holder.release()
                assertEquals(0, bucketCount(holder))
                assertEquals(0, ownedBucketCount(holder))
                val createdBefore = createCount[0]
                holder.ensureBucket(20f)
                holder.ensureBucket(10f)
                assertEquals(createdBefore, createCount[0])
                assertEquals(0, bucketCount(holder))
                assertEquals(0, ownedBucketCount(holder))
                assertNull(holder.bucketLayer(10f))
            }
        }
        composeRule.waitForIdle()
    }

    @Test
    fun `release prevents bucket lookup`() {
        composeRule.setContent {
            val realCtx = LocalGraphicsContext.current
            val source = rememberNativeBackdrop(true)
            val density = LocalDensity.current
            val layoutDir = LocalLayoutDirection.current
            if (source != null) {
                val holder = NativeBackdropBlurHolder(source, null, density, layoutDir, realCtx)
                holder.ensureBucket(10f)
                assertNotNull(holder.bucketLayer(10f))
                holder.release()
                assertNull(holder.bucketLayer(10f))
                assertNull(holder.bucketLayer(20f))
            }
        }
        composeRule.waitForIdle()
    }

    @Test
    fun `release prevents recording`() {
        val createCount = intArrayOf(0)
        val releaseCount = intArrayOf(0)
        composeRule.setContent {
            val realCtx = LocalGraphicsContext.current
            val counting = object : androidx.compose.ui.graphics.GraphicsContext {
                override fun createGraphicsLayer(): GraphicsLayer {
                    createCount[0]++
                    return realCtx.createGraphicsLayer()
                }

                override fun releaseGraphicsLayer(layer: GraphicsLayer) {
                    releaseCount[0]++
                    realCtx.releaseGraphicsLayer(layer)
                }
            }
            val source = rememberNativeBackdrop(true)
            val density = LocalDensity.current
            val layoutDir = LocalLayoutDirection.current
            if (source != null) {
                val holder = NativeBackdropBlurHolder(source, null, density, layoutDir, counting)
                source.record(density, layoutDir, androidx.compose.ui.unit.IntSize(4, 4)) {}
                holder.backdropOriginState = androidx.compose.runtime.mutableStateOf(Offset.Zero)
                holder.currentFrameId = 1L
                holder.ensureBucket(10f)
                holder.recordBucketIfNeeded(10f, androidx.compose.ui.unit.IntSize(4, 4))
                assertNotNull(holder.bucketLayer(10f))
                assertEquals(1, frameTokenCount(holder))

                holder.release()
                val createdBefore = createCount[0]
                val releasedBefore = releaseCount[0]
                holder.currentFrameId = 2L
                holder.recordBucketIfNeeded(10f, androidx.compose.ui.unit.IntSize(4, 4))
                holder.recordBucketIfNeeded(20f, androidx.compose.ui.unit.IntSize(4, 4))
                assertEquals(createdBefore, createCount[0])
                assertEquals(releasedBefore, releaseCount[0])
                assertEquals(0, frameTokenCount(holder))
                assertEquals(0, bucketCount(holder))
                assertNull(holder.bucketLayer(10f))
            }
        }
        composeRule.waitForIdle()
    }

    @Test
    fun `repeated release is idempotent`() {
        val createCount = intArrayOf(0)
        val releaseCount = intArrayOf(0)
        composeRule.setContent {
            val realCtx = LocalGraphicsContext.current
            val counting = object : androidx.compose.ui.graphics.GraphicsContext {
                override fun createGraphicsLayer(): GraphicsLayer {
                    createCount[0]++
                    return realCtx.createGraphicsLayer()
                }

                override fun releaseGraphicsLayer(layer: GraphicsLayer) {
                    releaseCount[0]++
                    realCtx.releaseGraphicsLayer(layer)
                }
            }
            val source = rememberNativeBackdrop(true)
            val density = LocalDensity.current
            val layoutDir = LocalLayoutDirection.current
            if (source != null) {
                val holder = NativeBackdropBlurHolder(source, null, density, layoutDir, counting)
                holder.ensureBucket(10f)
                holder.ensureBucket(20f)
                assertEquals(2, createCount[0])
                holder.release()
                assertEquals(2, releaseCount[0])
                holder.release()
                holder.release()
                assertEquals(2, releaseCount[0])
                assertEquals(0, bucketCount(holder))
                assertEquals(0, ownedBucketCount(holder))
                val createdBefore = createCount[0]
                holder.ensureBucket(30f)
                assertEquals(createdBefore, createCount[0])
            }
        }
        composeRule.waitForIdle()
    }

    @Test
    fun `registration after release does not reactivate the holder`() {
        val createCount = intArrayOf(0)
        composeRule.setContent {
            val realCtx = LocalGraphicsContext.current
            val counting = object : androidx.compose.ui.graphics.GraphicsContext {
                override fun createGraphicsLayer(): GraphicsLayer {
                    createCount[0]++
                    return realCtx.createGraphicsLayer()
                }

                override fun releaseGraphicsLayer(layer: GraphicsLayer) {
                    realCtx.releaseGraphicsLayer(layer)
                }
            }
            val source = rememberNativeBackdrop(true)
            val density = LocalDensity.current
            val layoutDir = LocalLayoutDirection.current
            if (source != null) {
                val holder = NativeBackdropBlurHolder(source, null, density, layoutDir, counting)
                holder.release()
                holder.registerConsumer("consumer-a", false) {}
                holder.registerContentRecorder("recorder-a") {}
                holder.notifyContentNeedsRecapture()
                holder.notifyBackdropUpdated()
                holder.notifyContentUpdated()
                assertEquals(0, consumerCount(holder))
                assertEquals(0L, holder.currentContentFrameId)
                holder.ensureBucket(10f)
                assertEquals(0, createCount[0])
                assertEquals(0, bucketCount(holder))
                assertNull(holder.bucketLayer(10f))
            }
        }
        composeRule.waitForIdle()
    }

    @Test
    fun `normal allocation and recording still work before release`() {
        val createCount = intArrayOf(0)
        val releaseCount = intArrayOf(0)
        composeRule.setContent {
            val realCtx = LocalGraphicsContext.current
            val counting = object : androidx.compose.ui.graphics.GraphicsContext {
                override fun createGraphicsLayer(): GraphicsLayer {
                    createCount[0]++
                    return realCtx.createGraphicsLayer()
                }

                override fun releaseGraphicsLayer(layer: GraphicsLayer) {
                    releaseCount[0]++
                    realCtx.releaseGraphicsLayer(layer)
                }
            }
            val source = rememberNativeBackdrop(true)
            val density = LocalDensity.current
            val layoutDir = LocalLayoutDirection.current
            if (source != null) {
                val holder = NativeBackdropBlurHolder(source, null, density, layoutDir, counting)
                source.record(density, layoutDir, androidx.compose.ui.unit.IntSize(4, 4)) {}
                holder.backdropOriginState = androidx.compose.runtime.mutableStateOf(Offset.Zero)
                holder.currentFrameId = 3L
                holder.ensureBucket(10f)
                holder.recordBucketIfNeeded(10f, androidx.compose.ui.unit.IntSize(4, 4))
                assertEquals(1, createCount[0])
                assertEquals(1, bucketCount(holder))
                assertEquals(1, ownedBucketCount(holder))
                assertEquals(1, frameTokenCount(holder))
                assertNotNull(holder.bucketLayer(10f))

                holder.release()
                assertEquals(1, releaseCount[0])
                assertEquals(0, bucketCount(holder))
                assertEquals(0, ownedBucketCount(holder))
                assertEquals(0, frameTokenCount(holder))
                assertNull(holder.bucketLayer(10f))
            }
        }
        composeRule.waitForIdle()
    }

    @Test
    fun `registration racing with release leaves holder terminal`() {
        val sourceRef = arrayOf<GraphicsLayer?>(null)
        var densityRef: Density? = null
        var layoutRef: LayoutDirection? = null
        composeRule.setContent {
            sourceRef[0] = rememberNativeBackdrop(true)
            densityRef = LocalDensity.current
            layoutRef = LocalLayoutDirection.current
        }
        composeRule.waitForIdle()
        val source = requireNotNull(sourceRef[0])
        val density = requireNotNull(densityRef)
        val layoutDir = requireNotNull(layoutRef)

        repeat(50) { iteration ->
            val holder = NativeBackdropBlurHolder(source, null, density, layoutDir, null)
            val start = CountDownLatch(1)
            val register = thread(start = false) {
                start.await()
                holder.registerConsumer("consumer-$iteration", false) {}
                holder.registerContentRecorder("recorder-$iteration") {}
            }
            val release = thread(start = false) {
                start.await()
                holder.release()
            }
            register.start()
            release.start()
            start.countDown()
            register.join(2_000)
            release.join(2_000)

            assertFalse("registration thread did not finish", register.isAlive)
            assertFalse("release thread did not finish", release.isAlive)
            assertEquals(0, consumerCount(holder))
            assertEquals(0, bucketCount(holder))
            assertNull(holder.bucketLayer(10f))
        }
    }

    @Test
    fun `release waits for in flight notification and blocks later ones`() {
        val holderRef = arrayOf<NativeBackdropBlurHolder?>(null)
        val entered = CountDownLatch(1)
        val unblock = CountDownLatch(1)
        val invalidations = AtomicInteger(0)
        composeRule.setContent {
            val source = rememberNativeBackdrop(true)
            val density = LocalDensity.current
            val layoutDir = LocalLayoutDirection.current
            if (source != null) {
                val holder = NativeBackdropBlurHolder(source, null, density, layoutDir, null)
                holder.registerConsumer("consumer-a", false) {
                    entered.countDown()
                    unblock.await(5, TimeUnit.SECONDS)
                    invalidations.incrementAndGet()
                }
                holderRef[0] = holder
            }
        }
        composeRule.waitForIdle()
        val holder = requireNotNull(holderRef[0])
        val executor = Executors.newFixedThreadPool(2)
        try {
            val notifyFuture = executor.submit { holder.notifyBackdropUpdated() }
            assertTrue("notification callback did not start", entered.await(5, TimeUnit.SECONDS))

            val releaseFuture = executor.submit { holder.release() }
            val deadline = System.currentTimeMillis() + 2_000
            while (!isReleased(holder) && System.currentTimeMillis() < deadline) {
                Thread.sleep(5)
            }
            assertTrue("release should mark the holder released", isReleased(holder))
            assertFalse(
                "release must not complete while a notification is still running",
                releaseFuture.isDone
            )

            unblock.countDown()
            notifyFuture.get(5, TimeUnit.SECONDS)
            releaseFuture.get(5, TimeUnit.SECONDS)
            assertEquals(1, invalidations.get())
            assertEquals(0, consumerCount(holder))

            holder.notifyBackdropUpdated()
            assertEquals("notifications after release must be ignored", 1, invalidations.get())
        } finally {
            unblock.countDown()
            executor.shutdownNow()
        }
    }

    @Test
    fun `release while a lease is active defers the leased layer`() {
        val createCount = intArrayOf(0)
        val releaseCount = intArrayOf(0)
        composeRule.setContent {
            val realCtx = LocalGraphicsContext.current
            val counting = object : androidx.compose.ui.graphics.GraphicsContext {
                override fun createGraphicsLayer(): GraphicsLayer {
                    createCount[0]++
                    return realCtx.createGraphicsLayer()
                }

                override fun releaseGraphicsLayer(layer: GraphicsLayer) {
                    releaseCount[0]++
                    realCtx.releaseGraphicsLayer(layer)
                }
            }
            val source = rememberNativeBackdrop(true)
            val density = LocalDensity.current
            val layoutDir = LocalLayoutDirection.current
            if (source != null) {
                val holder = NativeBackdropBlurHolder(source, null, density, layoutDir, counting)
                holder.ensureBucket(10f)
                holder.ensureBucket(20f)
                assertEquals(2, createCount[0])

                val lease = requireNotNull(holder.acquireBucketLayer(10f))
                holder.release()
                assertEquals(0, bucketCount(holder))
                assertEquals(1, pendingOwnedCount(holder))
                assertEquals(1, liveOwnedCount(holder))
                assertEquals("only the unleased layer may be released", 1, releaseCount[0])

                lease.close()
                assertEquals(0, pendingOwnedCount(holder))
                assertEquals(0, liveOwnedCount(holder))
                assertEquals(2, releaseCount[0])

                holder.release()
                assertEquals("repeated release must not free again", 2, releaseCount[0])
            }
        }
        composeRule.waitForIdle()
    }

    @Test
    fun `eviction while a lease is active skips the leased bucket`() {
        val createCount = intArrayOf(0)
        val releaseCount = intArrayOf(0)
        composeRule.setContent {
            val realCtx = LocalGraphicsContext.current
            val counting = object : androidx.compose.ui.graphics.GraphicsContext {
                override fun createGraphicsLayer(): GraphicsLayer {
                    createCount[0]++
                    return realCtx.createGraphicsLayer()
                }

                override fun releaseGraphicsLayer(layer: GraphicsLayer) {
                    releaseCount[0]++
                    realCtx.releaseGraphicsLayer(layer)
                }
            }
            val source = rememberNativeBackdrop(true)
            val density = LocalDensity.current
            val layoutDir = LocalLayoutDirection.current
            if (source != null) {
                val holder = NativeBackdropBlurHolder(source, null, density, layoutDir, counting)
                holder.currentFrameId = 100L
                for (i in 0 until 16) {
                    holder.ensureBucket((i + 1) * 4f)
                }
                val lease = requireNotNull(holder.acquireBucketLayer(4f))

                holder.currentFrameId = 200L
                holder.ensureBucket(68f)
                assertEquals(16, bucketCount(holder))
                assertEquals(16, liveOwnedCount(holder))
                assertEquals(1, releaseCount[0])
                assertNull(holder.bucketLayer(8f))
                assertNotNull(holder.bucketLayer(68f))
                assertSame(lease.layer, holder.bucketLayer(4f))

                lease.close()
                assertEquals(16, liveOwnedCount(holder))
                assertEquals(1, releaseCount[0])
            }
        }
        composeRule.waitForIdle()
    }

    @Test
    fun `acquire after release returns null`() {
        composeRule.setContent {
            val realCtx = LocalGraphicsContext.current
            val source = rememberNativeBackdrop(true)
            val density = LocalDensity.current
            val layoutDir = LocalLayoutDirection.current
            if (source != null) {
                val holder = NativeBackdropBlurHolder(source, null, density, layoutDir, realCtx)
                holder.ensureBucket(10f)
                holder.release()
                assertNull(holder.acquireBucketLayer(10f))
                assertEquals(0, bucketCount(holder))
            }
        }
        composeRule.waitForIdle()
    }

    @Test
    fun `repeated release with an active lease releases once`() {
        val releaseCount = intArrayOf(0)
        composeRule.setContent {
            val realCtx = LocalGraphicsContext.current
            val counting = object : androidx.compose.ui.graphics.GraphicsContext {
                override fun createGraphicsLayer(): GraphicsLayer = realCtx.createGraphicsLayer()
                override fun releaseGraphicsLayer(layer: GraphicsLayer) {
                    releaseCount[0]++
                    realCtx.releaseGraphicsLayer(layer)
                }
            }
            val source = rememberNativeBackdrop(true)
            val density = LocalDensity.current
            val layoutDir = LocalLayoutDirection.current
            if (source != null) {
                val holder = NativeBackdropBlurHolder(source, null, density, layoutDir, counting)
                holder.ensureBucket(10f)
                val lease = requireNotNull(holder.acquireBucketLayer(10f))
                holder.release()
                holder.release()
                holder.release()
                assertEquals(0, releaseCount[0])
                assertEquals(1, pendingOwnedCount(holder))
                lease.close()
                assertEquals(1, releaseCount[0])
                holder.release()
                assertEquals(1, releaseCount[0])
            }
        }
        composeRule.waitForIdle()
    }

    @Test
    fun `double lease close is idempotent`() {
        val releaseCount = intArrayOf(0)
        composeRule.setContent {
            val realCtx = LocalGraphicsContext.current
            val counting = object : androidx.compose.ui.graphics.GraphicsContext {
                override fun createGraphicsLayer(): GraphicsLayer = realCtx.createGraphicsLayer()
                override fun releaseGraphicsLayer(layer: GraphicsLayer) {
                    releaseCount[0]++
                    realCtx.releaseGraphicsLayer(layer)
                }
            }
            val source = rememberNativeBackdrop(true)
            val density = LocalDensity.current
            val layoutDir = LocalLayoutDirection.current
            if (source != null) {
                val holder = NativeBackdropBlurHolder(source, null, density, layoutDir, counting)
                holder.ensureBucket(10f)
                val lease = requireNotNull(holder.acquireBucketLayer(10f))
                holder.release()
                lease.close()
                lease.close()
                assertEquals(1, releaseCount[0])
                assertEquals(0, pendingOwnedCount(holder))
                assertEquals(0, liveOwnedCount(holder))
            }
        }
        composeRule.waitForIdle()
    }

    @Test
    fun `capacity pressure with all candidates leased rejects allocation`() {
        val createCount = intArrayOf(0)
        val releaseCount = intArrayOf(0)
        composeRule.setContent {
            val realCtx = LocalGraphicsContext.current
            val counting = object : androidx.compose.ui.graphics.GraphicsContext {
                override fun createGraphicsLayer(): GraphicsLayer {
                    createCount[0]++
                    return realCtx.createGraphicsLayer()
                }

                override fun releaseGraphicsLayer(layer: GraphicsLayer) {
                    releaseCount[0]++
                    realCtx.releaseGraphicsLayer(layer)
                }
            }
            val source = rememberNativeBackdrop(true)
            val density = LocalDensity.current
            val layoutDir = LocalLayoutDirection.current
            if (source != null) {
                val holder = NativeBackdropBlurHolder(source, null, density, layoutDir, counting)
                holder.currentFrameId = 100L
                for (i in 0 until 16) {
                    holder.ensureBucket((i + 1) * 4f)
                }
                val leases = (0 until 16).map { i ->
                    requireNotNull(holder.acquireBucketLayer((i + 1) * 4f))
                }
                holder.currentFrameId = 200L
                holder.ensureBucket(68f)

                assertEquals(16, bucketCount(holder))
                assertEquals(16, liveOwnedCount(holder))
                assertEquals(16, createCount[0])
                assertNull(holder.bucketLayer(68f))

                leases.forEach { it.close() }
                holder.ensureBucket(68f)
                assertEquals(16, bucketCount(holder))
                assertEquals(16, liveOwnedCount(holder))
                assertEquals(1, releaseCount[0])
                assertNotNull(holder.bucketLayer(68f))
            }
        }
        composeRule.waitForIdle()
    }

    @Test
    fun `strict maximum counts pending leased layers`() {
        val createCount = intArrayOf(0)
        val releaseCount = intArrayOf(0)
        composeRule.setContent {
            val realCtx = LocalGraphicsContext.current
            val counting = object : androidx.compose.ui.graphics.GraphicsContext {
                override fun createGraphicsLayer(): GraphicsLayer {
                    createCount[0]++
                    return realCtx.createGraphicsLayer()
                }

                override fun releaseGraphicsLayer(layer: GraphicsLayer) {
                    releaseCount[0]++
                    realCtx.releaseGraphicsLayer(layer)
                }
            }
            val source = rememberNativeBackdrop(true)
            val density = LocalDensity.current
            val layoutDir = LocalLayoutDirection.current
            if (source != null) {
                val holder = NativeBackdropBlurHolder(source, null, density, layoutDir, counting)
                for (i in 0 until 16) {
                    holder.ensureBucket((i + 1) * 4f)
                }
                assertEquals(16, liveOwnedCount(holder))
                val leases = (0 until 16).map { i ->
                    requireNotNull(holder.acquireBucketLayer((i + 1) * 4f))
                }
                holder.release()
                assertEquals(0, bucketCount(holder))
                assertEquals(16, pendingOwnedCount(holder))
                assertEquals(16, liveOwnedCount(holder))
                assertEquals(0, releaseCount[0])

                holder.ensureBucket(68f)
                assertEquals(16, liveOwnedCount(holder))
                assertEquals(16, createCount[0])

                leases.forEach { it.close() }
                assertEquals(0, pendingOwnedCount(holder))
                assertEquals(0, liveOwnedCount(holder))
                assertEquals(16, releaseCount[0])
            }
        }
        composeRule.waitForIdle()
    }

    @Test
    fun `normal drawing and recording still works before release`() {
        val releaseCount = intArrayOf(0)
        composeRule.setContent {
            val realCtx = LocalGraphicsContext.current
            val counting = object : androidx.compose.ui.graphics.GraphicsContext {
                override fun createGraphicsLayer(): GraphicsLayer = realCtx.createGraphicsLayer()
                override fun releaseGraphicsLayer(layer: GraphicsLayer) {
                    releaseCount[0]++
                    realCtx.releaseGraphicsLayer(layer)
                }
            }
            val source = rememberNativeBackdrop(true)
            val density = LocalDensity.current
            val layoutDir = LocalLayoutDirection.current
            if (source != null) {
                val holder = NativeBackdropBlurHolder(source, null, density, layoutDir, counting)
                source.record(density, layoutDir, androidx.compose.ui.unit.IntSize(4, 4)) {}
                holder.backdropOriginState = androidx.compose.runtime.mutableStateOf(Offset.Zero)
                holder.currentFrameId = 3L
                holder.ensureBucket(10f)
                holder.recordBucketIfNeeded(10f, androidx.compose.ui.unit.IntSize(4, 4))
                assertEquals(1, frameTokenCount(holder))

                val lease = requireNotNull(holder.acquireBucketLayer(10f))
                lease.close()
                assertEquals(0, releaseCount[0])
                assertEquals(1, liveOwnedCount(holder))

                holder.release()
                assertEquals(1, releaseCount[0])
                assertEquals(0, liveOwnedCount(holder))
                assertEquals(0, frameTokenCount(holder))
            }
        }
        composeRule.waitForIdle()
    }

    @Test
    fun `include content bucket has its own ownership and lease`() {
        val releaseCount = intArrayOf(0)
        composeRule.setContent {
            val realCtx = LocalGraphicsContext.current
            val counting = object : androidx.compose.ui.graphics.GraphicsContext {
                override fun createGraphicsLayer(): GraphicsLayer = realCtx.createGraphicsLayer()
                override fun releaseGraphicsLayer(layer: GraphicsLayer) {
                    releaseCount[0]++
                    realCtx.releaseGraphicsLayer(layer)
                }
            }
            val source = rememberNativeBackdrop(true)
            val density = LocalDensity.current
            val layoutDir = LocalLayoutDirection.current
            if (source != null) {
                val holder = NativeBackdropBlurHolder(source, null, density, layoutDir, counting)
                holder.ensureBucket(10f, includeContent = false)
                holder.ensureBucket(10f, includeContent = true)
                val backdropLease = requireNotNull(holder.acquireBucketLayer(10f, includeContent = false))
                val contentLease = requireNotNull(holder.acquireBucketLayer(10f, includeContent = true))
                assertTrue(backdropLease.layer !== contentLease.layer)

                holder.release()
                assertEquals(2, pendingOwnedCount(holder))
                assertEquals(2, liveOwnedCount(holder))
                assertEquals(0, releaseCount[0])
                backdropLease.close()
                contentLease.close()
                assertEquals(0, pendingOwnedCount(holder))
                assertEquals(0, liveOwnedCount(holder))
                assertEquals(2, releaseCount[0])
            }
        }
        composeRule.waitForIdle()
    }

    @Test
    fun `concurrent acquire and release stress keeps ownership exact`() {
        val releaseCount = intArrayOf(0)
        composeRule.setContent {
            val realCtx = LocalGraphicsContext.current
            val counting = object : androidx.compose.ui.graphics.GraphicsContext {
                override fun createGraphicsLayer(): GraphicsLayer = realCtx.createGraphicsLayer()
                override fun releaseGraphicsLayer(layer: GraphicsLayer) {
                    releaseCount[0]++
                    realCtx.releaseGraphicsLayer(layer)
                }
            }
            val source = rememberNativeBackdrop(true)
            val density = LocalDensity.current
            val layoutDir = LocalLayoutDirection.current
            if (source != null) {
                val holder = NativeBackdropBlurHolder(source, null, density, layoutDir, counting)
                for (i in 0 until 16) {
                    holder.ensureBucket((i + 1) * 4f)
                }
                val acquired = CountDownLatch(8)
                val closeLatch = CountDownLatch(1)
                val executor = Executors.newFixedThreadPool(8)
                val futures = (0 until 8).map { i ->
                    executor.submit {
                        val lease = holder.acquireBucketLayer((i + 1) * 4f)
                        if (lease != null) {
                            acquired.countDown()
                            closeLatch.await(5, TimeUnit.SECONDS)
                            lease.close()
                        }
                    }
                }
                assertTrue("all leases should acquire", acquired.await(5, TimeUnit.SECONDS))
                holder.release()
                assertEquals(8, pendingOwnedCount(holder))
                closeLatch.countDown()
                futures.forEach { it.get(5, TimeUnit.SECONDS) }
                executor.shutdownNow()
                assertEquals(0, pendingOwnedCount(holder))
                assertEquals(0, liveOwnedCount(holder))
                assertEquals(16, releaseCount[0])
            }
        }
        composeRule.waitForIdle()
    }

    private fun bucketCount(holder: NativeBackdropBlurHolder): Int {
        val field = NativeBackdropBlurHolder::class.java.getDeclaredField("buckets")
        field.isAccessible = true
        return (field.get(holder) as Map<*, *>).size
    }

    private fun ownedBucketCount(holder: NativeBackdropBlurHolder): Int {
        val field = NativeBackdropBlurHolder::class.java.getDeclaredField("ownedBuckets")
        field.isAccessible = true
        return (field.get(holder) as Set<*>).size
    }

    private fun frameTokenCount(holder: NativeBackdropBlurHolder): Int {
        val field = NativeBackdropBlurHolder::class.java.getDeclaredField("lastFrameToken")
        field.isAccessible = true
        return (field.get(holder) as Map<*, *>).size
    }

    private fun consumerCount(holder: NativeBackdropBlurHolder): Int {
        val field = NativeBackdropBlurHolder::class.java.getDeclaredField("consumerCount")
        field.isAccessible = true
        return field.get(holder) as Int
    }

    private fun isReleased(holder: NativeBackdropBlurHolder): Boolean {
        val field = NativeBackdropBlurHolder::class.java.getDeclaredField("released")
        field.isAccessible = true
        return field.get(holder) as Boolean
    }

    private fun liveOwnedCount(holder: NativeBackdropBlurHolder): Int {
        val field = NativeBackdropBlurHolder::class.java.getDeclaredField("ownedLayerRefs")
        field.isAccessible = true
        return (field.get(holder) as Set<*>).size
    }

    private fun pendingOwnedCount(holder: NativeBackdropBlurHolder): Int {
        val field = NativeBackdropBlurHolder::class.java.getDeclaredField("pendingOwnedLayers")
        field.isAccessible = true
        return (field.get(holder) as Set<*>).size
    }
}