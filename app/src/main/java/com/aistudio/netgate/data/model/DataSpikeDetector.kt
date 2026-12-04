package com.aistudio.netgate.data.model

/**
 * Detects a burst of traffic without adding a polling loop: the caller feeds the byte delta from the
 * samples it already takes. The detector keeps a short rolling window and fires at most once per
 * cooldown so a sustained transfer does not produce a notification on every sample.
 */
class DataSpikeDetector(
    private val windowMs: Long = DEFAULT_WINDOW_MS,
    private val cooldownMs: Long = DEFAULT_COOLDOWN_MS
) {

    private data class Sample(val timestampMs: Long, val bytes: Long)

    private val samples = ArrayDeque<Sample>()
    private var windowBytes = 0L
    private var lastAlertAtMs = Long.MIN_VALUE

    fun record(nowMs: Long, bytesDelta: Long) {
        if (bytesDelta > 0L) {
            samples.addLast(Sample(nowMs, bytesDelta))
            windowBytes += bytesDelta
        }
        prune(nowMs)
    }

    /** Returns true exactly when the rolling window crosses [thresholdBytes] and the cooldown elapsed. */
    fun shouldAlert(nowMs: Long, thresholdBytes: Long): Boolean {
        prune(nowMs)
        if (thresholdBytes <= 0L || windowBytes < thresholdBytes) return false
        val canAlert = lastAlertAtMs == Long.MIN_VALUE || nowMs - lastAlertAtMs >= cooldownMs
        if (!canAlert) return false
        lastAlertAtMs = nowMs
        return true
    }

    fun currentWindowBytes(nowMs: Long): Long {
        prune(nowMs)
        return windowBytes
    }

    private fun prune(nowMs: Long) {
        val cutoff = nowMs - windowMs
        while (samples.isNotEmpty() && samples.first().timestampMs < cutoff) {
            windowBytes -= samples.removeFirst().bytes
        }
    }

    companion object {
        const val DEFAULT_WINDOW_MS = 60_000L
        const val DEFAULT_COOLDOWN_MS = 5 * 60_000L
    }
}
