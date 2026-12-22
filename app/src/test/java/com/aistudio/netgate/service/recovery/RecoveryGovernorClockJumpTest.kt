package com.aistudio.netgate.service.recovery

import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.UUID

class RecoveryGovernorClockJumpTest {

    @Test
    fun forwardJumpDoesNotGrantBudget() {
        var now = 1000L
        val gov = RecoveryGovernor(clock = { now })
        val id1 = UUID.randomUUID()
        val id2 = UUID.randomUUID()
        val id3 = UUID.randomUUID()
        assertTrue(gov.recordFailure(id1, "a"))
        assertTrue(gov.recordFailure(id2, "b"))
        assertTrue(gov.recordFailure(id3, "c"))
        // Budget exhausted (3 failures in 60s window).
        assertTrue(gov.retryBudgetRemaining() == 0)
        // Jump forward by 10 minutes.
        now += 10 * 60 * 1000L
        // Budget must not be silently granted.
        assertTrue(gov.retryBudgetRemaining() == 0)
    }

    @Test
    fun rollbackRetainsFailures() {
        var now = 1000L
        val gov = RecoveryGovernor(clock = { now })
        val id1 = UUID.randomUUID()
        assertTrue(gov.recordFailure(id1, "a"))
        // Roll clock backward.
        now = 500L
        // Failure should still be counted (not pruned).
        assertTrue(gov.failureCount() >= 1)
    }
}