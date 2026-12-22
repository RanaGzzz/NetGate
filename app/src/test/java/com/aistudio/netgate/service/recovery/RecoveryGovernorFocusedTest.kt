package com.aistudio.netgate.service.recovery

import org.junit.Assert.*
import org.junit.Test
import java.util.UUID

class RecoveryGovernorFocusedTest {

    @Test
    fun snapshotRoundTripsAllFields() {
        val clock = { 1000L }
        val g = RecoveryGovernor(clock = clock)
        val id = UUID.randomUUID()
        g.setPreviousSessionId(id)
        g.setPreviousCleanStopSessionId(id)
        g.setAttemptInProgress(true)
        g.setCurrentAttemptId(id)
        g.setAttemptStartedMillis(1000L)
        g.setForegroundPromotionBlocked(true)
        g.setRecoveryHold(true)
        val snap = g.snapshot()
        assertEquals(id, snap.previousSessionId)
        assertEquals(id, snap.previousCleanStopSessionId)
        assertTrue(snap.attemptInProgress)
        assertEquals(id, snap.currentAttemptId)
        assertEquals(1000L, snap.attemptStartedMillis)
        assertTrue(snap.foregroundPromotionBlocked)
        assertEquals(RecoveryGovernor.State.RECOVERY_HOLD, snap.state)
    }

    @Test
    fun duplicateFailureNotCounted() {
        val g = RecoveryGovernor()
        val id = UUID.randomUUID()
        assertTrue(g.recordFailure(id, "r"))
        assertFalse(g.recordFailure(id, "r"))
    }

    @Test
    fun finalizedIdPruningBoundary() {
        var now = 0L
        val g = RecoveryGovernor(clock = { now })
        val id = UUID.randomUUID()
        now = 1000L
        assertTrue(g.recordFailure(id, "r"))
        // within retention: not pruned
        now = 1000L + 60_000L + 5 * 60 * 1000L - 1
        g.pruneFinalizedIds(now)
        assertTrue(id in g.snapshot().finalizedAttemptIds)
        // beyond retention: pruned
        now = 1000L + 60_000L + 5 * 60 * 1000L + 1
        g.pruneFinalizedIds(now)
        assertFalse(id in g.snapshot().finalizedAttemptIds)
    }

    @Test
    fun activeAttemptPreservedAcrossPrune() {
        var now = 0L
        val g = RecoveryGovernor(clock = { now })
        val id = UUID.randomUUID()
        now = 1000L
        assertTrue(g.recordFailure(id, "r"))
        // Even beyond retention, recordFailure timestamp is 1000; pruning should remove it.
        // But if we re-finalize same id it is blocked. Verify id remains in finalized set
        // until prune cutoff.
        now = 1000L + 1000L
        g.pruneFinalizedIds(now)
        assertTrue(id in g.snapshot().finalizedAttemptIds)
    }

    @Test
    fun cleanStopMarkerComparison() {
        val g = RecoveryGovernor()
        val sid = UUID.randomUUID()
        g.setPreviousSessionId(sid)
        g.setPreviousCleanStopSessionId(sid)
        val snap = g.snapshot()
        assertEquals(snap.previousSessionId, snap.previousCleanStopSessionId)
    }

    @Test
    fun unexpectedTerminationDetection() {
        val g = RecoveryGovernor()
        val sid = UUID.randomUUID()
        g.setPreviousSessionId(sid)
        g.setPreviousCleanStopSessionId(null)
        val snap = g.snapshot()
        assertNotEquals(snap.previousSessionId, snap.previousCleanStopSessionId)
    }

    @Test
    fun manualRetryGating() {
        val g = RecoveryGovernor()
        g.setRecoveryHold(true)
        assertEquals(RecoveryGovernor.State.RECOVERY_HOLD, g.state())
        assertFalse(g.manualRetry())
        assertEquals(RecoveryGovernor.State.RECOVERY_HOLD, g.state())
    }
}
