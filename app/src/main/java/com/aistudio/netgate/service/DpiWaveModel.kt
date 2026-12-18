package com.aistudio.netgate.service

/**
 * One fixed-width time window of real DPI telemetry, used by the future TCP Split Wave chart.
 *
 * [startMs] is the window start. [firstTimestampMs] and [lastTimestampMs] are the real sample
 * timestamps inside the window, so the original timing is not lost when samples are grouped.
 * No values are simulated: every count comes from accepted Phase 1 telemetry samples.
 */
data class DpiWavePoint(
    val startMs: Long,
    val firstTimestampMs: Long,
    val lastTimestampMs: Long,
    val splitBytes: Long,
    val originalBytes: Long,
    val splitSegments: Long,
    val originalSegments: Long,
    val sampleCount: Int
) {
    val totalBytes: Long get() = splitBytes + originalBytes
    val totalSegments: Long get() = splitSegments + originalSegments
}

/**
 * Immutable wave state built from one [DpiTelemetrySnapshot].
 *
 * Points are ordered by time. Each sample belongs to exactly one window:
 * `floor(timestampMs / windowMs) * windowMs`.
 */
data class DpiWaveState(
    val windowMs: Long,
    val maxAgeMs: Long,
    val nowMs: Long,
    val points: List<DpiWavePoint>,
    val ignoredSamples: Int
) {
    val isEmpty: Boolean get() = points.isEmpty()
    val bucketCount: Int get() = points.size
    val earliestTimestampMs: Long? get() = points.firstOrNull()?.firstTimestampMs
    val latestTimestampMs: Long? get() = points.lastOrNull()?.lastTimestampMs

    val sampleCount: Int
        get() = points.fold(0) { total, point -> total + point.sampleCount }
    val splitBytes: Long
        get() = points.fold(0L) { total, point -> total + point.splitBytes }
    val originalBytes: Long
        get() = points.fold(0L) { total, point -> total + point.originalBytes }
    val splitSegments: Long
        get() = points.fold(0L) { total, point -> total + point.splitSegments }
    val originalSegments: Long
        get() = points.fold(0L) { total, point -> total + point.originalSegments }

    companion object {
        val EMPTY = DpiWaveState(
            windowMs = DpiTelemetryBuffer.AGGREGATION_WINDOW_MS,
            maxAgeMs = DpiTelemetryBuffer.DEFAULT_RETENTION_MS,
            nowMs = 0L,
            points = emptyList(),
            ignoredSamples = 0
        )
    }
}

/**
 * Pure mapping from Phase 1 [DpiTelemetrySnapshot] data to [DpiWaveState].
 *
 * The model reads only the snapshot. It has no Android, Compose or chart dependencies and does not
 * change telemetry collection. Samples that are stale, have an invalid timestamp, or have invalid
 * measurements are skipped and counted in [DpiWaveState.ignoredSamples].
 */
object DpiWaveModel {

    fun fromSnapshot(
        snapshot: DpiTelemetrySnapshot,
        nowMs: Long = snapshot.nowMs,
        maxAgeMs: Long = DpiTelemetryBuffer.DEFAULT_RETENTION_MS,
        windowMs: Long = DpiTelemetryBuffer.AGGREGATION_WINDOW_MS
    ): DpiWaveState {
        require(maxAgeMs >= 0L) { "maxAgeMs must be >= 0" }
        require(windowMs > 0L) { "windowMs must be > 0" }
        require(nowMs >= 0L) { "nowMs must be >= 0" }

        val samples = snapshot.samples
        if (samples.isEmpty()) {
            return DpiWaveState(windowMs, maxAgeMs, nowMs, emptyList(), 0)
        }

        val cutoff = if (maxAgeMs >= nowMs) Long.MIN_VALUE else nowMs - maxAgeMs
        val validSamples = ArrayList<DpiTelemetrySample>(samples.size)
        var ignored = 0
        for (sample in samples) {
            val timestamp = sample.timestampMs
            val minSegment = sample.minSegmentBytes
            val maxSegment = sample.maxSegmentBytes
            val valid = timestamp >= 0L &&
                timestamp <= nowMs &&
                timestamp >= cutoff &&
                sample.bytes > 0 &&
                sample.segmentCount > 0 &&
                minSegment > 0 &&
                maxSegment > 0 &&
                minSegment <= maxSegment
            if (valid) {
                validSamples.add(sample)
            } else {
                ignored++
            }
        }

        if (validSamples.isEmpty()) {
            return DpiWaveState(windowMs, maxAgeMs, nowMs, emptyList(), ignored)
        }

        validSamples.sortBy { it.timestampMs }
        val points = ArrayList<DpiWavePoint>()
        var currentStart = Long.MIN_VALUE
        var firstTimestamp = 0L
        var lastTimestamp = 0L
        var splitBytes = 0L
        var originalBytes = 0L
        var splitSegments = 0L
        var originalSegments = 0L
        var sampleCount = 0

        fun flushBucket() {
            if (sampleCount <= 0) return
            points.add(
                DpiWavePoint(
                    startMs = currentStart,
                    firstTimestampMs = firstTimestamp,
                    lastTimestampMs = lastTimestamp,
                    splitBytes = splitBytes,
                    originalBytes = originalBytes,
                    splitSegments = splitSegments,
                    originalSegments = originalSegments,
                    sampleCount = sampleCount
                )
            )
        }

        for (sample in validSamples) {
            val bucketStart = Math.floorDiv(sample.timestampMs, windowMs) * windowMs
            if (bucketStart != currentStart) {
                flushBucket()
                currentStart = bucketStart
                firstTimestamp = sample.timestampMs
                lastTimestamp = sample.timestampMs
                splitBytes = 0L
                originalBytes = 0L
                splitSegments = 0L
                originalSegments = 0L
                sampleCount = 0
            } else if (sample.timestampMs > lastTimestamp) {
                lastTimestamp = sample.timestampMs
            }

            if (sample.traffic == DpiTelemetryTraffic.SPLIT) {
                splitBytes += sample.bytes
                splitSegments += sample.segmentCount
            } else {
                originalBytes += sample.bytes
                originalSegments += sample.segmentCount
            }
            sampleCount++
        }
        flushBucket()

        return DpiWaveState(
            windowMs = windowMs,
            maxAgeMs = maxAgeMs,
            nowMs = nowMs,
            points = points,
            ignoredSamples = ignored
        )
    }
}
