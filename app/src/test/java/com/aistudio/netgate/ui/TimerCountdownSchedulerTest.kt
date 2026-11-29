package com.aistudio.netgate.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Phase B1: the UI countdown no longer runs two 1 Hz loops for the whole life of a timer.
 *
 * These tests pin the scheduling the ticker relies on: one deadline for both timer kinds, 1 s ticks
 * only while the screen is visible, a straight sleep to the deadline while it is not, and no wakeup at
 * all when nothing is pending.
 */
class TimerCountdownSchedulerTest {

    @Test
    fun `no pending timer means no wakeup`() {
        assertNull(
            TimerCountdownScheduler.earliestDeadline(
                timerExpiriesMillis = emptyList(),
                wifiExpiresAtMillis = 0L
            )
        )
    }

    @Test
    fun `the earliest app timer wins over later ones`() {
        val now = 1_000_000L
        assertEquals(
            now + 5_000L,
            TimerCountdownScheduler.earliestDeadline(
                timerExpiriesMillis = listOf(now + 30_000L, now + 5_000L, now + 90_000L),
                wifiExpiresAtMillis = 0L
            )
        )
    }

    @Test
    fun `the global wifi timer competes with app timers`() {
        val now = 1_000_000L
        assertEquals(
            now + 2_000L,
            TimerCountdownScheduler.earliestDeadline(
                timerExpiriesMillis = listOf(now + 10_000L),
                wifiExpiresAtMillis = now + 2_000L
            )
        )
        assertEquals(
            now + 10_000L,
            TimerCountdownScheduler.earliestDeadline(
                timerExpiriesMillis = listOf(now + 10_000L),
                wifiExpiresAtMillis = now + 60_000L
            )
        )
    }

    @Test
    fun `disabled expiries are ignored instead of becoming a deadline`() {
        assertNull(
            TimerCountdownScheduler.earliestDeadline(
                timerExpiriesMillis = listOf(0L, -1L),
                wifiExpiresAtMillis = 0L
            )
        )
    }

    @Test
    fun `a visible countdown ticks once a second`() {
        val now = 1_000_000L
        assertEquals(
            TimerCountdownScheduler.VISIBLE_TICK_MS,
            TimerCountdownScheduler.wakeDelayMs(now, deadlineMillis = now + 600_000L, visible = true)
        )
        // The last partial second must not overshoot the deadline.
        assertEquals(400L, TimerCountdownScheduler.wakeDelayMs(now, now + 400L, visible = true))
    }

    @Test
    fun `a hidden countdown sleeps straight to the deadline`() {
        val now = 1_000_000L
        assertEquals(
            600_000L,
            TimerCountdownScheduler.wakeDelayMs(now, deadlineMillis = now + 600_000L, visible = false)
        )
        assertTrue(
            "a backgrounded screen must not keep waking every second",
            TimerCountdownScheduler.wakeDelayMs(now, now + 600_000L, visible = false) >
                TimerCountdownScheduler.VISIBLE_TICK_MS
        )
    }

    @Test
    fun `a very distant deadline is still bounded for revalidation`() {
        val now = 1_000_000L
        val dayAway = now + 24 * 60 * 60 * 1000L
        assertEquals(
            TimerCountdownScheduler.HIDDEN_SLEEP_CAP_MS,
            TimerCountdownScheduler.wakeDelayMs(now, dayAway, visible = false)
        )
    }

    @Test
    fun `a due deadline asks for an immediate pass`() {
        val now = 1_000_000L
        assertEquals(0L, TimerCountdownScheduler.wakeDelayMs(now, now, visible = true))
        assertEquals(0L, TimerCountdownScheduler.wakeDelayMs(now, now - 5_000L, visible = false))
    }

    @Test
    fun `a hidden sleep wakes the ticker at most once per second of wall clock`() {
        // 10 minutes of countdown: the old loop cost 600 wakeups, the deadline wait costs one.
        val now = 0L
        val deadline = 600_000L
        var wakeups = 0
        var cursor = now
        while (true) {
            val delay = TimerCountdownScheduler.wakeDelayMs(cursor, deadline, visible = false)
            if (delay <= 0L) break
            cursor += delay
            wakeups += 1
        }
        assertEquals(1, wakeups)
    }
}
