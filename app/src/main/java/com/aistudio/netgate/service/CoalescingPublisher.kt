package com.aistudio.netgate.service

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Rate gate for a publish that can be triggered many times per second.
 *
 * The DNS/request counters are republished after every logged event, and each publish copies the whole
 * runtime snapshot plus the 120-entry log list. During a page load that is dozens of identical copies
 * per second for counters the UI only ever renders at frame rate. This gate runs the first publish
 * immediately and collapses the rest of the burst into one trailing publish, so the visible feed is at
 * most [minIntervalMs] behind while the work per burst stays constant.
 *
 * Not internally synchronised on purpose: [request] is called from several packet/proxy threads, so the
 * owner must call it while holding a lock (see [CoalescingPublisher]).
 */
internal class PublishRateGate(
    private val minIntervalMs: Long,
    private val clock: () -> Long
) {

    enum class Decision {
        /** Publish right away; the window has passed. */
        RUN_NOW,

        /** Too soon: the caller must schedule exactly one trailing publish. */
        SCHEDULE_TRAILING,

        /** Too soon and a trailing publish already covers this burst. */
        SKIP
    }

    private var lastRunAtMs: Long? = null
    private var trailingScheduled = false

    fun request(): Decision {
        val now = clock()
        val previous = lastRunAtMs
        if (previous == null || now - previous >= minIntervalMs) {
            // A queued trailing publish reads the state when it runs, so it already carries a newer
            // snapshot than the one available here. Publishing now as well sent the same feed twice
            // within a few milliseconds, once per burst, for every caller.
            if (trailingScheduled) return Decision.SKIP
            lastRunAtMs = now
            return Decision.RUN_NOW
        }
        if (trailingScheduled) return Decision.SKIP
        trailingScheduled = true
        return Decision.SCHEDULE_TRAILING
    }

    /** Records that the scheduled trailing publish ran, reopening the window. */
    fun onTrailingRun() {
        lastRunAtMs = clock()
        trailingScheduled = false
    }
}

/**
 * [PublishRateGate] wired to a coroutine scope: at most one publish per window, one trailing publish
 * per burst, and nothing at all once the scope is cancelled.
 *
 * The trailing publish runs in [scope], so a service teardown that cancels its scope also cancels the
 * pending publish — it must never republish a snapshot captured before the service stopped. [canPublish]
 * is a second guard for callers that start stopping before the scope is cancelled.
 *
 * Safe to call from several threads.
 */
internal class CoalescingPublisher(
    private val minIntervalMs: Long,
    clock: () -> Long,
    private val scope: CoroutineScope,
    private val publish: () -> Unit,
    private val canPublish: () -> Boolean = { true }
) {

    private val lock = Any()
    private val gate = PublishRateGate(minIntervalMs, clock)
    private var trailingJob: Job? = null

    fun request() {
        when (val decision = synchronized(lock) { gate.request() }) {
            PublishRateGate.Decision.RUN_NOW -> {
                if (canPublish()) publish()
            }
            PublishRateGate.Decision.SCHEDULE_TRAILING -> {
                trailingJob = scope.launch {
                    delay(minIntervalMs)
                    if (!isActive) return@launch
                    synchronized(lock) { gate.onTrailingRun() }
                    if (canPublish()) publish()
                }
            }
            PublishRateGate.Decision.SKIP -> Unit
        }
    }
}
