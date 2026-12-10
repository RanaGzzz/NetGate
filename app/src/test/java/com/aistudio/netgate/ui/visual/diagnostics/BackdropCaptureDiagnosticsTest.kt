package com.aistudio.netgate.ui.visual.diagnostics

import com.aistudio.netgate.ui.visual.engine.BackdropCaptureStats
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class BackdropCaptureDiagnosticsTest {

    @Before
    fun clear() {
        BackdropCaptureDiagnostics.clearAll()
    }

    @Test
    fun `registering stats makes them visible in snapshotNow`() {
        val stats = BackdropCaptureStats(enabled = true)
        stats.noteSourceRecord(stats.beginRecording())

        BackdropCaptureDiagnostics.register(stats)

        val entries = BackdropCaptureDiagnostics.snapshotNow()
        assertEquals(1, entries.size)
        assertEquals(1L, entries.first().snapshot.sourceRecordCount)
    }

    @Test
    fun `snapshotNow is empty after clearAll`() {
        BackdropCaptureDiagnostics.register(BackdropCaptureStats(enabled = true))
        BackdropCaptureDiagnostics.clearAll()

        assertTrue(BackdropCaptureDiagnostics.snapshotNow().isEmpty())
        assertNull(BackdropCaptureDiagnostics.summaryText())
    }

    @Test
    fun `registry keeps at most eight entries`() {
        repeat(10) {
            BackdropCaptureDiagnostics.register(BackdropCaptureStats(enabled = true))
        }

        assertEquals(8, BackdropCaptureDiagnostics.snapshotNow().size)
    }

    @Test
    fun `released entries are removed before active ones when over capacity`() {
        val released = BackdropCaptureStats(enabled = true)
        released.markReleased()
        BackdropCaptureDiagnostics.register(released)

        repeat(8) {
            BackdropCaptureDiagnostics.register(BackdropCaptureStats(enabled = true))
        }

        val snapshots = BackdropCaptureDiagnostics.snapshotNow()
        assertEquals(8, snapshots.size)
        assertTrue(snapshots.none { it.snapshot.released })
    }

    @Test
    fun `summaryText is non null when entries exist`() {
        BackdropCaptureDiagnostics.register(BackdropCaptureStats(enabled = true))

        val summary = BackdropCaptureDiagnostics.summaryText()
        assertNotNull(summary)
        assertTrue(summary!!.contains("Backdrop capture"))
    }
    @Test
    fun `unregister by stats removes only the matching entry`() {
        val oldStats = BackdropCaptureStats(enabled = true)
        val newStats = BackdropCaptureStats(enabled = true)
        BackdropCaptureDiagnostics.register(oldStats)
        BackdropCaptureDiagnostics.register(newStats)

        assertEquals(2, BackdropCaptureDiagnostics.snapshotNow().size)

        BackdropCaptureDiagnostics.unregister(oldStats)

        val remaining = BackdropCaptureDiagnostics.snapshotNow()
        assertEquals(1, remaining.size)
        assertEquals(newStats.snapshot().sourceRecordCount, remaining.first().snapshot.sourceRecordCount)
    }

    @Test
    fun `releasing an old holder cannot remove a newer holder`() {
        val oldStats = BackdropCaptureStats(enabled = true)
        val newStats = BackdropCaptureStats(enabled = true)
        BackdropCaptureDiagnostics.register(oldStats)
        BackdropCaptureDiagnostics.register(newStats)

        oldStats.markReleased()
        BackdropCaptureDiagnostics.unregister(oldStats)

        val remaining = BackdropCaptureDiagnostics.snapshotNow()
        assertEquals(1, remaining.size)
        assertFalse(remaining.first().snapshot.released)
    }

    @Test
    fun `unregister by unknown stats leaves registry unchanged`() {
        val stats = BackdropCaptureStats(enabled = true)
        BackdropCaptureDiagnostics.register(stats)

        BackdropCaptureDiagnostics.unregister(BackdropCaptureStats(enabled = true))

        assertEquals(1, BackdropCaptureDiagnostics.snapshotNow().size)
    }

    @Test
    fun `unregister by holder id removes only that id`() {
        val first = BackdropCaptureDiagnostics.register(BackdropCaptureStats(enabled = true))
        val second = BackdropCaptureDiagnostics.register(BackdropCaptureStats(enabled = true))

        assertTrue(first.isNotEmpty())
        assertTrue(second.isNotEmpty())

        BackdropCaptureDiagnostics.unregister(first)

        val ids = BackdropCaptureDiagnostics.snapshotNow().map { it.holderId }
        assertFalse(ids.contains(first))
        assertTrue(ids.contains(second))
    }

}