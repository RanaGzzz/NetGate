package com.aistudio.netgate.service.recovery

import org.junit.Assert.*
import org.junit.Test
import java.util.UUID

class RecoveryGovernorTest {
    @Test
    fun initialStateIsHealthy() {
        val g = RecoveryGovernor()
        assertEquals(RecoveryGovernor.State.HEALTHY, g.state())
    }
    @Test
    fun threeFailuresEnterCooldown() {
        val g = RecoveryGovernor()
        repeat(3) { g.recordFailure(UUID.randomUUID(), "test") }
        assertEquals(RecoveryGovernor.State.COOLDOWN, g.state())
    }
    @Test
    fun duplicateAttemptNotCounted() {
        val g = RecoveryGovernor()
        val id = UUID.randomUUID()
        assertTrue(g.recordFailure(id, "test"))
        assertFalse(g.recordFailure(id, "test"))
    }
    @Test
    fun successResetsToHealthy() {
        val g = RecoveryGovernor()
        g.recordFailure(UUID.randomUUID(), "test")
        g.recordSuccess()
        assertEquals(RecoveryGovernor.State.HEALTHY, g.state())
    }
    @Test
    fun recoveryHoldOverrides() {
        val g = RecoveryGovernor()
        g.setRecoveryHold(true)
        assertEquals(RecoveryGovernor.State.RECOVERY_HOLD, g.state())
        g.setRecoveryHold(false)
        assertEquals(RecoveryGovernor.State.HEALTHY, g.state())
    }
    @Test
    fun foregroundPromotionBlockedDoesNotChangeState() {
        val g = RecoveryGovernor()
        g.setForegroundPromotionBlocked(true)
        assertEquals(RecoveryGovernor.State.HEALTHY, g.state())
        assertTrue(g.isForegroundPromotionBlocked())
    }
}
