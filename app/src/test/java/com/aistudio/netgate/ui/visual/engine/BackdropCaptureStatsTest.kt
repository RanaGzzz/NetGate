package com.aistudio.netgate.ui.visual.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * Focused tests for the debug-only backdrop counters. The stats object only observes, so these
 * tests do not touch GraphicsLayer, Compose or the Android framework.
 */
class BackdropCaptureStatsTest {

    private fun enabledStats() = BackdropCaptureStats(enabled = true)

    @Test
    fun `fresh snapshot is all zeros and not released`() {
        val snapshot = enabledStats().snapshot()

        assertEquals(BackdropCaptureSnapshot(0L, 0L, 0L, 0L, 0, 0L), snapshot)
        assertEquals(0L, snapshot.recordingTimeMillis)
        assertFalse(snapshot.released)
        assertTrue(snapshot.isActive)
    }

    @Test
    fun `each record kind increments only its own counter`() {
        val stats = enabledStats()

        stats.noteSourceRecord(stats.beginRecording())
        stats.noteSourceRecord(stats.beginRecording())
        stats.noteBucketRecord(stats.beginRecording())
        stats.noteContentRecord(stats.beginRecording())

        val snapshot = stats.snapshot()
        assertEquals(2L, snapshot.sourceRecordCount)
        assertEquals(1L, snapshot.bucketRecordCount)
        assertEquals(1L, snapshot.contentRecordCount)
        assertEquals(0L, snapshot.consumerInvalidationCount)
        assertEquals(0L, snapshot.sourceInvalidationCount)
        assertEquals(0L, snapshot.contentInvalidationCount)
        assertEquals(0L, snapshot.scrollInvalidationCount)
    }

    @Test
    fun `source, content and scroll invalidations stay separate and add to the total`() {
        val stats = enabledStats()

        stats.noteSourceInvalidations(3)
        stats.noteSourceInvalidations(1)
        stats.noteContentInvalidations(2)
        stats.noteScrollInvalidations(4)
        stats.noteSourceInvalidations(0)
        stats.noteContentInvalidations(-1)

        val snapshot = stats.snapshot()
        assertEquals(4L, snapshot.sourceInvalidationCount)
        assertEquals(2L, snapshot.contentInvalidationCount)
        assertEquals(4L, snapshot.scrollInvalidationCount)
        assertEquals(10L, snapshot.consumerInvalidationCount)
    }

    @Test
    fun `each invalidation kind only changes its own counter`() {
        val stats = enabledStats()

        stats.noteContentInvalidations(2)

        val snapshot = stats.snapshot()
        assertEquals(0L, snapshot.sourceInvalidationCount)
        assertEquals(2L, snapshot.contentInvalidationCount)
        assertEquals(0L, snapshot.scrollInvalidationCount)
    }

    @Test
    fun `active bucket count reflects the latest value`() {
        val stats = enabledStats()

        stats.setActiveBucketCount(3)
        assertEquals(3, stats.snapshot().activeBucketCount)

        stats.setActiveBucketCount(0)
        assertEquals(0, stats.snapshot().activeBucketCount)
    }

    @Test
    fun `recording time accumulates elapsed nanoseconds`() {
        val stats = enabledStats()
        val start = System.nanoTime() - 2_000_000L

        stats.noteBucketRecord(start)

        val snapshot = stats.snapshot()
        assertEquals(1L, snapshot.bucketRecordCount)
        assertTrue(
            "recording time must include the elapsed span",
            snapshot.recordingTimeNanos >= 2_000_000L
        )
        assertTrue(snapshot.recordingTimeMillis >= 2L)
    }

    @Test
    fun `begin recording returns zero and records no time when disabled`() {
        val stats = BackdropCaptureStats(enabled = false)

        val start = stats.beginRecording()
        stats.noteSourceRecord(start)
        stats.noteBucketRecord(start)
        stats.noteContentRecord(start)
        stats.noteSourceInvalidations(5)
        stats.noteContentInvalidations(5)
        stats.noteScrollInvalidations(5)
        stats.setActiveBucketCount(4)

        assertEquals(0L, start)
        assertEquals(BackdropCaptureSnapshot(0L, 0L, 0L, 0L, 0, 0L), stats.snapshot())
    }

    @Test
    fun `snapshot is a stable copy that later counts do not change`() {
        val stats = enabledStats()
        stats.noteSourceRecord(stats.beginRecording())

        val first = stats.snapshot()
        stats.noteSourceRecord(stats.beginRecording())

        assertEquals(1L, first.sourceRecordCount)
        assertEquals(2L, stats.snapshot().sourceRecordCount)
    }

    @Test
    fun `released stats keep counters and are marked inactive`() {
        val stats = enabledStats()
        stats.noteSourceRecord(stats.beginRecording())
        stats.noteSourceInvalidations(2)
        stats.setActiveBucketCount(3)

        stats.markReleased()

        val snapshot = stats.snapshot()
        assertTrue(snapshot.released)
        assertFalse(snapshot.isActive)
        assertEquals(1L, snapshot.sourceRecordCount)
        assertEquals(2L, snapshot.sourceInvalidationCount)
        assertEquals(3, snapshot.activeBucketCount)
    }

    @Test
    fun `released stats stay marked after later notes`() {
        val stats = enabledStats()
        stats.markReleased()

        stats.noteScrollInvalidations(1)

        val snapshot = stats.snapshot()
        assertTrue(snapshot.released)
        assertEquals(1L, snapshot.scrollInvalidationCount)
    }

    @Test
    fun `counters stay exact under parallel updates`() {
        val stats = enabledStats()
        val workers = 8
        val perWorker = 500
        val start = CountDownLatch(1)
        val done = CountDownLatch(workers)
        val pool = Executors.newFixedThreadPool(workers)
        try {
            repeat(workers) {
                pool.execute {
                    start.await()
                    repeat(perWorker) {
                        stats.noteSourceRecord(0L)
                        stats.noteBucketRecord(0L)
                        stats.noteContentRecord(0L)
                        stats.noteSourceInvalidations(1)
                        stats.noteContentInvalidations(1)
                        stats.noteScrollInvalidations(1)
                    }
                    done.countDown()
                }
            }
            start.countDown()
            assertTrue("workers must finish", done.await(30, TimeUnit.SECONDS))
        } finally {
            pool.shutdownNow()
        }

        val expected = (workers * perWorker).toLong()
        val snapshot = stats.snapshot()
        assertEquals(expected, snapshot.sourceRecordCount)
        assertEquals(expected, snapshot.bucketRecordCount)
        assertEquals(expected, snapshot.contentRecordCount)
        assertEquals(expected, snapshot.sourceInvalidationCount)
        assertEquals(expected, snapshot.contentInvalidationCount)
        assertEquals(expected, snapshot.scrollInvalidationCount)
        assertEquals(expected * 3, snapshot.consumerInvalidationCount)
    }
}
