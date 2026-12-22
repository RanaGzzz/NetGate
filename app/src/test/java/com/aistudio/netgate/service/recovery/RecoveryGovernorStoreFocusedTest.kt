package com.aistudio.netgate.service.recovery

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.UUID

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RecoveryGovernorStoreFocusedTest {

    @Test
    fun roundTripAllFields() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val store = RecoveryGovernorStore.createDefault(ctx)
        val id = UUID.randomUUID()
        val snap = RecoveryGovernor.Snapshot(
            state = RecoveryGovernor.State.COOLDOWN,
            failureRecords = listOf(RecoveryGovernor.FailureRecord(id, 1234L, "boom")),
            cooldownExpiryMillis = 9999L,
            probeCount = 1,
            finalizedAttemptIds = setOf(id),
            foregroundPromotionBlocked = true,
            lastSuccessMillis = 5000L,
            lastFailureReason = "boom",
            previousSessionId = id,
            previousCleanStopSessionId = id,
            attemptInProgress = true,
            currentAttemptId = id,
            attemptStartedMillis = 1234L
        )
        assertTrue(store.save(snap))
        val loaded = store.load()
        assertNotNull(loaded)
        assertEquals(snap.state, loaded!!.state)
        assertEquals(1, loaded.failureRecords.size)
        assertEquals(9999L, loaded.cooldownExpiryMillis)
        assertEquals(1, loaded.probeCount)
        assertEquals(setOf(id), loaded.finalizedAttemptIds)
        assertTrue(loaded.foregroundPromotionBlocked)
        assertEquals(5000L, loaded.lastSuccessMillis)
        assertEquals("boom", loaded.lastFailureReason)
        assertEquals(id, loaded.previousSessionId)
        assertEquals(id, loaded.previousCleanStopSessionId)
        assertTrue(loaded.attemptInProgress)
        assertEquals(id, loaded.currentAttemptId)
        assertEquals(1234L, loaded.attemptStartedMillis)
    }

    @Test
    fun corruptionIsFailClosed() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val store = RecoveryGovernorStore.createDefault(ctx)
        // write garbage
        val f = java.io.File(ctx.noBackupFilesDir, "recovery_governor.json")
        f.writeText("{not json")
        assertNull(store.load())
        assertTrue(store.isCorrupt())
    }
}
