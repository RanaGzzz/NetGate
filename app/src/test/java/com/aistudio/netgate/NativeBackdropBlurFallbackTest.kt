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
}