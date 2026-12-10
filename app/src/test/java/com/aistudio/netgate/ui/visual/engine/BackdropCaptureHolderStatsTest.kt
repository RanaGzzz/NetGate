package com.aistudio.netgate.ui.visual.engine

import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.IntSize
import com.aistudio.netgate.ui.visual.diagnostics.BackdropCaptureDiagnostics
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Checks the counter call sites on a real holder: which notification feeds which invalidation
 * counter, and what a released holder reports.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h915dp")
class BackdropCaptureHolderStatsTest {

    @Before
    fun clearDiagnostics() {
        BackdropCaptureDiagnostics.clearAll()
    }

    @get:Rule
    val composeRule = createComposeRule()

    private class HolderRef(
        val holder: NativeBackdropBlurHolder,
        val fallback: GraphicsLayer
    )

    private fun createHolder(): HolderRef {
        val ref = arrayOfNulls<HolderRef>(1)
        composeRule.setContent {
            val source = rememberNativeBackdrop(true)
            val fallback = rememberNativeBackdrop(true)
            val density = LocalDensity.current
            val layoutDir = LocalLayoutDirection.current
            if (source != null && fallback != null) {
                val holder = remember {
                    NativeBackdropBlurHolder(source, null, density, layoutDir, null)
                }
                holder.stats.enabled = true
                source.record(density, layoutDir, IntSize(4, 4)) {}
                ref[0] = HolderRef(holder, fallback)
            }
        }
        composeRule.waitForIdle()
        return requireNotNull(ref[0]) { "holder was not created" }
    }

    @Test
    fun `backdrop updates count one source invalidation per consumer`() {
        val holder = createHolder().holder
        holder.registerConsumer("consumer-a", false) {}
        holder.registerConsumer("consumer-b", false) {}

        holder.notifyBackdropUpdated()

        val snapshot = holder.stats.snapshot()
        assertEquals(2L, snapshot.sourceInvalidationCount)
        assertEquals(0L, snapshot.contentInvalidationCount)
        assertEquals(0L, snapshot.scrollInvalidationCount)
        assertEquals(2L, snapshot.consumerInvalidationCount)
    }

    @Test
    fun `content updates count only content consumers`() {
        val holder = createHolder().holder
        holder.registerConsumer("content", true) {}
        holder.registerConsumer("backdrop", false) {}

        holder.notifyContentUpdated()

        val snapshot = holder.stats.snapshot()
        assertEquals(0L, snapshot.sourceInvalidationCount)
        assertEquals(1L, snapshot.contentInvalidationCount)
        assertEquals(0L, snapshot.scrollInvalidationCount)
        assertEquals(1L, snapshot.consumerInvalidationCount)
    }

    @Test
    fun `scroll recapture counts only content consumers as scroll invalidations`() {
        val holder = createHolder().holder
        holder.registerConsumer("content", true) {}
        holder.registerConsumer("backdrop", false) {}

        holder.notifyContentNeedsRecapture()

        val snapshot = holder.stats.snapshot()
        assertEquals(0L, snapshot.sourceInvalidationCount)
        assertEquals(0L, snapshot.contentInvalidationCount)
        assertEquals(1L, snapshot.scrollInvalidationCount)
        assertEquals(1L, snapshot.consumerInvalidationCount)
    }

    @Test
    fun `notifications without consumers count nothing`() {
        val holder = createHolder().holder

        holder.notifyBackdropUpdated()
        holder.notifyContentUpdated()
        holder.notifyContentNeedsRecapture()

        assertEquals(0L, holder.stats.snapshot().consumerInvalidationCount)
    }

    @Test
    fun `release keeps lifetime counts and marks the snapshot released`() {
        val ref = createHolder()
        val holder = ref.holder
        holder.registerConsumer("consumer-a", false) {}
        holder.ensureBucket(10f, layer = ref.fallback, includeContent = false)
        holder.notifyBackdropUpdated()

        val active = holder.stats.snapshot()
        assertEquals(1, active.activeBucketCount)
        assertEquals(1L, active.sourceInvalidationCount)
        assertFalse(active.released)
        assertTrue(active.isActive)

        holder.release()

        val released = holder.stats.snapshot()
        assertTrue(released.released)
        assertFalse(released.isActive)
        assertEquals(0, released.activeBucketCount)
        assertEquals(1L, released.sourceInvalidationCount)
        assertEquals(1L, released.consumerInvalidationCount)
        assertNotNull(holder.stats.snapshot())
    }

    @Test
    fun `bucket record count moves only on an actual record`() {
        val ref = createHolder()
        val holder = ref.holder
        holder.ensureBucket(10f, layer = ref.fallback, includeContent = false)
        holder.backdropOriginState = androidx.compose.runtime.mutableStateOf(
            androidx.compose.ui.geometry.Offset.Zero
        )
        holder.currentFrameId = 3L

        holder.recordBucketIfNeeded(10f, IntSize(4, 4), includeContent = false)
        assertEquals(1L, holder.stats.snapshot().bucketRecordCount)

        // Same frame token: no record, so no new count.
        holder.recordBucketIfNeeded(10f, IntSize(4, 4), includeContent = false)
        assertEquals(1L, holder.stats.snapshot().bucketRecordCount)
    }
    @Test
    fun `release unregisters holder from diagnostics registry`() {
        val holder = createHolder().holder
        assertEquals(1, BackdropCaptureDiagnostics.snapshotNow().size)

        holder.release()

        assertTrue(BackdropCaptureDiagnostics.snapshotNow().isEmpty())
    }

    @Test
    fun `releasing one holder does not unregister another`() {
        val first = createHolder().holder
        // Register a second stats entry to simulate a newer holder without recreating composition.
        val newerStats = com.aistudio.netgate.ui.visual.engine.BackdropCaptureStats(enabled = true)
        BackdropCaptureDiagnostics.register(newerStats)

        assertEquals(2, BackdropCaptureDiagnostics.snapshotNow().size)

        first.release()

        val remaining = BackdropCaptureDiagnostics.snapshotNow()
        assertEquals(1, remaining.size)
        assertFalse(remaining.first().snapshot.released)
    }

}
