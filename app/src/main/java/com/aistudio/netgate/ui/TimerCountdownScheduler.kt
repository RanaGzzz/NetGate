package com.aistudio.netgate.ui

/**
 * Deadline math for the UI countdown ticker.
 *
 * The screen needs two different things from the same timers: a live "12:41 left" label while it is
 * on screen, and the expiry itself at the exact deadline. Recomputing both from a 1 Hz loop costs a
 * full UI-state rebuild every second even when nothing is visible, so the loop now asks this object
 * when it actually has to wake up. Pure Kotlin, so the math is unit-tested without Android.
 */
internal object TimerCountdownScheduler {

    /** Countdown labels are rendered to the second; ticking faster only costs recompositions. */
    const val VISIBLE_TICK_MS = 1_000L

    /**
     * Upper bound for one hidden sleep. Purely a safety net: the deadline is recomputed from the
     * focused flows on every emission, and the repository alarms remain the backstop.
     */
    const val HIDDEN_SLEEP_CAP_MS = 60 * 60 * 1000L

    /**
     * The next moment something has to happen, or `null` when no timer is pending. App timers and the
     * global Wi-Fi timer share one deadline so a single coroutine covers both.
     */
    fun earliestDeadline(
        timerExpiriesMillis: List<Long>,
        wifiExpiresAtMillis: Long
    ): Long? {
        var earliest: Long? = null
        for (expiry in timerExpiriesMillis) {
            if (expiry <= 0L) continue
            if (earliest == null || expiry < earliest) earliest = expiry
        }
        if (wifiExpiresAtMillis > 0L && (earliest == null || wifiExpiresAtMillis < earliest)) {
            earliest = wifiExpiresAtMillis
        }
        return earliest
    }

    /**
     * How long to sleep before the next wakeup, given the current wall clock.
     *
     * While the UI is visible this is the 1 s countdown tick; while it is not, the loop sleeps
     * straight to the deadline (bounded by [HIDDEN_SLEEP_CAP_MS]) instead of waking every second for
     * a screen nobody can see. Returns 0 when the deadline is already due.
     */
    fun wakeDelayMs(nowMillis: Long, deadlineMillis: Long, visible: Boolean): Long {
        val remaining = deadlineMillis - nowMillis
        if (remaining <= 0L) return 0L
        return if (visible) {
            minOf(remaining, VISIBLE_TICK_MS)
        } else {
            minOf(remaining, HIDDEN_SLEEP_CAP_MS)
        }
    }
}
