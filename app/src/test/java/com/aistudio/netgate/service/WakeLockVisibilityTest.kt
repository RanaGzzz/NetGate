package com.aistudio.netgate.service

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class WakeLockVisibilityTest {

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val tag = "live-monitor-test"

    @After
    fun tearDown() {
        BackgroundPowerHelper.releaseServiceWakeLock(tag)
    }

    @Test
    fun `an acquired lock is visible until it is released`() {
        BackgroundPowerHelper.acquireServiceWakeLock(context, tag, timeoutMs = 60_000L)

        val held = BackgroundPowerHelper.heldWakeLocks()
        assertTrue(held.any { it.tag == tag })
        assertTrue(held.first { it.tag == tag }.timeoutMs == 60_000L)

        BackgroundPowerHelper.releaseServiceWakeLock(tag)

        assertFalse(BackgroundPowerHelper.heldWakeLocks().any { it.tag == tag })
    }

    @Test
    fun `withServiceWakeLock always releases the lock`() {
        val result = BackgroundPowerHelper.withServiceWakeLock(context, tag, timeoutMs = 60_000L) {
            assertTrue(BackgroundPowerHelper.heldWakeLocks().any { it.tag == tag })
            "done"
        }

        assertTrue(result == "done")
        assertFalse(BackgroundPowerHelper.heldWakeLocks().any { it.tag == tag })
    }

    @Test
    fun `a lock past its timeout is not reported as held`() {
        BackgroundPowerHelper.acquireServiceWakeLock(context, tag, timeoutMs = 1_000L)
        val future = System.currentTimeMillis() + 5_000L

        assertFalse(BackgroundPowerHelper.heldWakeLocks(nowMs = future).any { it.tag == tag })
    }
}
