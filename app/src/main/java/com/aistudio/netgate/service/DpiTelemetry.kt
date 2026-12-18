package com.aistudio.netgate.service

import android.os.SystemClock
import com.aistudio.netgate.data.model.DpiBypassMode

/**
 * Which DPI write path produced a sample.
 */
enum class DpiTelemetryProtocol {
    TLS,
    HTTP
}

/**
 * Traffic is classified by what the DPI writer actually emitted for one operation.
 *
 * - [SPLIT]: the operation emitted two or more write segments.
 * - [ORIGINAL]: the operation emitted one unsplit segment (including DIRECT fallback).
 */
enum class DpiTelemetryTraffic {
    SPLIT,
    ORIGINAL
}

/**
 * One completed DPI write operation.
 *
 * [bytes] is the number of bytes accepted by the upstream stream across [segmentCount] writes.
 * [minSegmentBytes] and [maxSegmentBytes] describe the smallest and largest emitted segment.
 * No payload, hostname, URL or destination address is stored.
 */
data class DpiTelemetrySample(
    val timestampMs: Long,
    val protocol: DpiTelemetryProtocol,
    val strategy: DpiStrategy,
    val traffic: DpiTelemetryTraffic,
    val bytes: Int,
    val segmentCount: Int,
    val minSegmentBytes: Int,
    val maxSegmentBytes: Int
)

/**
 * Aggregated traffic for one fixed-width time bucket.
 */
data class DpiTelemetryBucket(
    val startMs: Long,
    val splitBytes: Long,
    val originalBytes: Long,
    val splitSegments: Long,
    val originalSegments: Long,
    val sampleCount: Int
)

/**
 * Immutable read model for the future TCP Split Wave chart.
 *
 * The buffer writes only primitive ring entries. Snapshots and buckets allocate on the reader
 * side and must be taken at UI cadence, never per write.
 */
data class DpiTelemetrySnapshot(
    val nowMs: Long,
    val samples: List<DpiTelemetrySample>,
    val totalRecorded: Long,
    val evictedSamples: Long,
    val capacity: Int
) {
    val sampleCount: Int get() = samples.size
    val isEmpty: Boolean get() = samples.isEmpty()
    val latestSampleTimestampMs: Long? get() = samples.lastOrNull()?.timestampMs

    val splitBytes: Long
        get() = samples.sumOf { if (it.traffic == DpiTelemetryTraffic.SPLIT) it.bytes.toLong() else 0L }
    val originalBytes: Long
        get() = samples.sumOf { if (it.traffic == DpiTelemetryTraffic.ORIGINAL) it.bytes.toLong() else 0L }
    val splitSegments: Long
        get() = samples.sumOf { if (it.traffic == DpiTelemetryTraffic.SPLIT) it.segmentCount.toLong() else 0L }
    val originalSegments: Long
        get() = samples.sumOf { if (it.traffic == DpiTelemetryTraffic.ORIGINAL) it.segmentCount.toLong() else 0L }

    /**
     * Groups samples into fixed-width buckets for the chart. Empty buckets are omitted.
     * One sample belongs to exactly one bucket: floor(timestamp / windowMs) * windowMs.
     */
    fun aggregate(windowMs: Long = DpiTelemetryBuffer.AGGREGATION_WINDOW_MS): List<DpiTelemetryBucket> {
        require(windowMs > 0L) { "windowMs must be > 0" }
        if (samples.isEmpty()) return emptyList()

        val buckets = ArrayList<DpiTelemetryBucket>()
        var currentStart = Long.MIN_VALUE
        var splitBytes = 0L
        var originalBytes = 0L
        var splitSegments = 0L
        var originalSegments = 0L
        var sampleCount = 0

        for (sample in samples) {
            val bucketStart = Math.floorDiv(sample.timestampMs, windowMs) * windowMs
            if (bucketStart != currentStart) {
                if (currentStart != Long.MIN_VALUE) {
                    buckets.add(
                        DpiTelemetryBucket(
                            startMs = currentStart,
                            splitBytes = splitBytes,
                            originalBytes = originalBytes,
                            splitSegments = splitSegments,
                            originalSegments = originalSegments,
                            sampleCount = sampleCount
                        )
                    )
                }
                currentStart = bucketStart
                splitBytes = 0L
                originalBytes = 0L
                splitSegments = 0L
                originalSegments = 0L
                sampleCount = 0
            }

            if (sample.traffic == DpiTelemetryTraffic.SPLIT) {
                splitBytes += sample.bytes.toLong()
                splitSegments += sample.segmentCount.toLong()
            } else {
                originalBytes += sample.bytes.toLong()
                originalSegments += sample.segmentCount.toLong()
            }
            sampleCount++
        }

        buckets.add(
            DpiTelemetryBucket(
                startMs = currentStart,
                splitBytes = splitBytes,
                originalBytes = originalBytes,
                splitSegments = splitSegments,
                originalSegments = originalSegments,
                sampleCount = sampleCount
            )
        )
        return buckets
    }
}

/**
 * Passive sink for real DPI write measurements.
 */
interface DpiTelemetrySink {
    fun record(
        protocol: DpiTelemetryProtocol,
        strategy: DpiStrategy,
        traffic: DpiTelemetryTraffic,
        bytes: Int,
        segmentCount: Int,
        minSegmentBytes: Int,
        maxSegmentBytes: Int
    )
}

/**
 * Bounded, concurrency-safe ring of DPI write samples.
 *
 * Recording uses preallocated primitive arrays and one short lock. It does not allocate on the
 * write path. When the ring is full the oldest sample is overwritten. Samples older than
 * [retentionMs] expire on record or read.
 *
 * The default clock is monotonic process time for plain JVM tests. The production [DpiTelemetry]
 * singleton injects Android's elapsed-realtime clock.
 */
class DpiTelemetryBuffer(
    val capacity: Int = DEFAULT_CAPACITY,
    val retentionMs: Long = DEFAULT_RETENTION_MS,
    private val clockMs: () -> Long = { System.nanoTime() / 1_000_000L }
) : DpiTelemetrySink {

    init {
        require(capacity > 0) { "capacity must be > 0" }
        require(retentionMs > 0L) { "retentionMs must be > 0" }
    }

    private val lock = Any()
    private val timestamps = LongArray(capacity)
    private val protocols = arrayOfNulls<DpiTelemetryProtocol>(capacity)
    private val strategies = arrayOfNulls<DpiStrategy>(capacity)
    private val trafficClasses = arrayOfNulls<DpiTelemetryTraffic>(capacity)
    private val bytes = IntArray(capacity)
    private val segmentCounts = IntArray(capacity)
    private val minSegmentBytes = IntArray(capacity)
    private val maxSegmentBytes = IntArray(capacity)

    private var head = 0
    private var count = 0
    private var totalRecorded = 0L
    private var evictedSamples = 0L

    val size: Int
        get() = synchronized(lock) { count }

    override fun record(
        protocol: DpiTelemetryProtocol,
        strategy: DpiStrategy,
        traffic: DpiTelemetryTraffic,
        bytes: Int,
        segmentCount: Int,
        minSegmentBytes: Int,
        maxSegmentBytes: Int
    ) {
        if (bytes <= 0 || segmentCount <= 0 || minSegmentBytes <= 0 || maxSegmentBytes <= 0) return
        synchronized(lock) {
            val now = clockMs()
            pruneExpiredLocked(now, retentionMs)
            if (count == capacity) {
                head = (head + 1) % capacity
                count--
                evictedSamples++
            }
            val index = (head + count) % capacity
            timestamps[index] = now
            protocols[index] = protocol
            strategies[index] = strategy
            trafficClasses[index] = traffic
            this.bytes[index] = bytes
            segmentCounts[index] = segmentCount
            this.minSegmentBytes[index] = minSegmentBytes
            this.maxSegmentBytes[index] = maxSegmentBytes
            count++
            totalRecorded++
        }
    }

    fun snapshot(): DpiTelemetrySnapshot = snapshot(retentionMs)

    fun snapshot(maxAgeMs: Long): DpiTelemetrySnapshot {
        val effectiveMaxAge = maxAgeMs.coerceAtLeast(0L)
        synchronized(lock) {
            val now = clockMs()
            pruneExpiredLocked(now, retentionMs)
            val cutoff = now - effectiveMaxAge
            val list = ArrayList<DpiTelemetrySample>(count)
            for (i in 0 until count) {
                val index = (head + i) % capacity
                if (timestamps[index] < cutoff) continue
                val protocol = protocols[index] ?: continue
                val strategy = strategies[index] ?: continue
                val traffic = trafficClasses[index] ?: continue
                list.add(
                    DpiTelemetrySample(
                        timestampMs = timestamps[index],
                        protocol = protocol,
                        strategy = strategy,
                        traffic = traffic,
                        bytes = bytes[index],
                        segmentCount = segmentCounts[index],
                        minSegmentBytes = minSegmentBytes[index],
                        maxSegmentBytes = maxSegmentBytes[index]
                    )
                )
            }
            return DpiTelemetrySnapshot(
                nowMs = now,
                samples = list,
                totalRecorded = totalRecorded,
                evictedSamples = evictedSamples,
                capacity = capacity
            )
        }
    }

    fun clear() {
        synchronized(lock) {
            head = 0
            count = 0
            totalRecorded = 0L
            evictedSamples = 0L
        }
    }

    private fun pruneExpiredLocked(nowMs: Long, maxAgeMs: Long) {
        val cutoff = nowMs - maxAgeMs
        while (count > 0 && timestamps[head] < cutoff) {
            head = (head + 1) % capacity
            count--
        }
    }

    companion object {
        /** Bounded raw sample capacity. Oldest samples are evicted when full. */
        const val DEFAULT_CAPACITY = 1024

        /** Samples older than this are stale and expire. */
        const val DEFAULT_RETENTION_MS = 60_000L

        /** Fixed aggregation bucket for the future chart. */
        const val AGGREGATION_WINDOW_MS = 250L
    }
}

/**
 * Enable/reset wrapper around a [DpiTelemetryBuffer]. Used by the service lifecycle and tests.
 */
class DpiTelemetryRecorder(
    val buffer: DpiTelemetryBuffer = DpiTelemetryBuffer(),
    initiallyEnabled: Boolean = false
) : DpiTelemetrySink {
    private val lock = Any()

    @Volatile
    private var enabled = initiallyEnabled

    override fun record(
        protocol: DpiTelemetryProtocol,
        strategy: DpiStrategy,
        traffic: DpiTelemetryTraffic,
        bytes: Int,
        segmentCount: Int,
        minSegmentBytes: Int,
        maxSegmentBytes: Int
    ) {
        synchronized(lock) {
            if (!enabled) return
            buffer.record(
                protocol = protocol,
                strategy = strategy,
                traffic = traffic,
                bytes = bytes,
                segmentCount = segmentCount,
                minSegmentBytes = minSegmentBytes,
                maxSegmentBytes = maxSegmentBytes
            )
        }
    }

    fun setEnabled(enabled: Boolean) {
        synchronized(lock) {
            this.enabled = enabled
        }
    }

    fun reset() {
        synchronized(lock) {
            buffer.clear()
        }
    }

    fun disableAndReset() {
        synchronized(lock) {
            enabled = false
            buffer.clear()
        }
    }

    /** Clears any stale samples and sets the enabled state in one atomic step. */
    fun resetAndSetEnabled(enabled: Boolean) {
        synchronized(lock) {
            this.enabled = enabled
            buffer.clear()
        }
    }

    fun snapshot(): DpiTelemetrySnapshot = buffer.snapshot()

    fun snapshot(maxAgeMs: Long): DpiTelemetrySnapshot = buffer.snapshot(maxAgeMs)
}

/**
 * Process-wide DPI telemetry owner used by the VPN service and the local filtering proxy.
 *
 * Lifecycle:
 * - DPI OFF: stop recording and clear the ring.
 * - DPI enabled: start recording; do not clear on repeated preference updates or DNS flushes.
 * - Fresh service start: clear stale samples, then enable recording for the current mode.
 * - Service stop/restart: stop recording and clear the ring.
 */
object DpiTelemetry : DpiTelemetrySink {
    private val recorder = DpiTelemetryRecorder(
        buffer = DpiTelemetryBuffer(clockMs = { SystemClock.elapsedRealtime() }),
        initiallyEnabled = false
    )

    override fun record(
        protocol: DpiTelemetryProtocol,
        strategy: DpiStrategy,
        traffic: DpiTelemetryTraffic,
        bytes: Int,
        segmentCount: Int,
        minSegmentBytes: Int,
        maxSegmentBytes: Int
    ) {
        recorder.record(
            protocol = protocol,
            strategy = strategy,
            traffic = traffic,
            bytes = bytes,
            segmentCount = segmentCount,
            minSegmentBytes = minSegmentBytes,
            maxSegmentBytes = maxSegmentBytes
        )
    }

    fun onDpiModeChanged(mode: DpiBypassMode) {
        if (mode == DpiBypassMode.OFF) {
            recorder.disableAndReset()
        } else {
            recorder.setEnabled(true)
        }
    }

    fun onServiceStarted(mode: DpiBypassMode) {
        recorder.resetAndSetEnabled(mode != DpiBypassMode.OFF)
    }

    fun onServiceStopped() {
        recorder.disableAndReset()
    }

    fun snapshot(): DpiTelemetrySnapshot = recorder.snapshot()

    fun snapshot(maxAgeMs: Long): DpiTelemetrySnapshot = recorder.snapshot(maxAgeMs)

    internal fun resetForTest() {
        recorder.disableAndReset()
    }
}
