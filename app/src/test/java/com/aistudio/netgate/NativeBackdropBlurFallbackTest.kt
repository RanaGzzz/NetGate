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
import org.junit.Assert.assertNotNull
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
}