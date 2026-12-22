package com.aistudio.netgate

import com.aistudio.netgate.service.DpiStrategy
import com.aistudio.netgate.service.DpiTelemetryProtocol
import com.aistudio.netgate.service.DpiTelemetrySample
import com.aistudio.netgate.service.DpiTelemetrySnapshot
import com.aistudio.netgate.service.DpiTelemetryTraffic
import com.aistudio.netgate.service.DpiWaveModel
import com.aistudio.netgate.service.DpiWaveState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DpiWaveModelTest {

    @Test
    fun `empty snapshot produces an empty wave state`() {
        val state = DpiWaveModel.fromSnapshot(snapshot(nowMs = 10_000L))

        assertTrue(state.isEmpty)
        assertEquals(DpiWaveState.EMPTY.points, state.points)
        assertEquals(0, state.points.size)
        assertEquals(0, state.sampleCount)
        assertEquals(0L, state.splitBytes)
        assertEquals(0L, state.originalBytes)
        assertEquals(0L, state.splitSegments)
        assertEquals(0L, state.originalSegments)
        assertEquals(0, state.ignoredSamples)
        assertNull(state.earliestTimestampMs)
        assertNull(state.latestTimestampMs)
    }

    @Test
    fun `valid samples map split and original traffic into one window`() {
        val state = DpiWaveModel.fromSnapshot(
            snapshot(
                nowMs = 10_000L,
                sample(
                    timestampMs = 1_000L,
                    traffic = DpiTelemetryTraffic.SPLIT,
                    bytes = 120,
                    segmentCount = 2,
                    minSegmentBytes = 50,
                    maxSegmentBytes = 70
                ),
                sample(
                    timestampMs = 1_100L,
                    traffic = DpiTelemetryTraffic.ORIGINAL,
                    bytes = 60,
                    segmentCount = 1,
                    minSegmentBytes = 60,
                    maxSegmentBytes = 60
                )
            )
        )

        assertEquals(1, state.bucketCount)
        val point = state.points.single()
        assertEquals(1_000L, point.startMs)
        assertEquals(1_000L, point.firstTimestampMs)
        assertEquals(1_100L, point.lastTimestampMs)
        assertEquals(120L, point.splitBytes)
        assertEquals(60L, point.originalBytes)
        assertEquals(2L, point.splitSegments)
        assertEquals(1L, point.originalSegments)
        assertEquals(2, point.sampleCount)
        assertEquals(180L, point.totalBytes)
        assertEquals(3L, point.totalSegments)

        assertEquals(2, state.sampleCount)
        assertEquals(120L, state.splitBytes)
        assertEquals(60L, state.originalBytes)
        assertEquals(2L, state.splitSegments)
        assertEquals(1L, state.originalSegments)
        assertEquals(1_000L, state.earliestTimestampMs)
        assertEquals(1_100L, state.latestTimestampMs)
    }

    @Test
    fun `samples are ordered by timestamp and grouped into fixed windows`() {
        val state = DpiWaveModel.fromSnapshot(
            snapshot(
                nowMs = 10_000L,
                sample(
                    timestampMs = 1_300L,
                    traffic = DpiTelemetryTraffic.ORIGINAL,
                    bytes = 30,
                    segmentCount = 1,
                    minSegmentBytes = 30,
                    maxSegmentBytes = 30
                ),
                sample(
                    timestampMs = 1_000L,
                    traffic = DpiTelemetryTraffic.SPLIT,
                    bytes = 40,
                    segmentCount = 2,
                    minSegmentBytes = 20,
                    maxSegmentBytes = 20
                ),
                sample(
                    timestampMs = 1_100L,
                    traffic = DpiTelemetryTraffic.SPLIT,
                    bytes = 50,
                    segmentCount = 2,
                    minSegmentBytes = 25,
                    maxSegmentBytes = 25
                )
            )
        )

        assertEquals(listOf(1_000L, 1_250L), state.points.map { it.startMs })
        val first = state.points[0]
        assertEquals(1_000L, first.firstTimestampMs)
        assertEquals(1_100L, first.lastTimestampMs)
        assertEquals(90L, first.splitBytes)
        assertEquals(0L, first.originalBytes)
        assertEquals(2, first.sampleCount)

        val second = state.points[1]
        assertEquals(1_300L, second.firstTimestampMs)
        assertEquals(1_300L, second.lastTimestampMs)
        assertEquals(30L, second.originalBytes)
        assertEquals(1, second.sampleCount)
        assertEquals(30L, state.originalBytes)
        assertEquals(90L, state.splitBytes)
    }

    @Test
    fun `stale samples are dropped at the max age boundary`() {
        val snapshot = snapshot(
            nowMs = 100_000L,
            sample(
                timestampMs = 94_999L,
                traffic = DpiTelemetryTraffic.SPLIT,
                bytes = 10,
                segmentCount = 2,
                minSegmentBytes = 5,
                maxSegmentBytes = 5
            ),
            sample(
                timestampMs = 95_000L,
                traffic = DpiTelemetryTraffic.ORIGINAL,
                bytes = 20,
                segmentCount = 1,
                minSegmentBytes = 20,
                maxSegmentBytes = 20
            ),
            sample(
                timestampMs = 96_000L,
                traffic = DpiTelemetryTraffic.SPLIT,
                bytes = 30,
                segmentCount = 2,
                minSegmentBytes = 15,
                maxSegmentBytes = 15
            )
        )

        val state = DpiWaveModel.fromSnapshot(snapshot, maxAgeMs = 5_000L)
        assertEquals(1, state.ignoredSamples)
        assertEquals(2, state.sampleCount)
        assertEquals(30L, state.splitBytes)
        assertEquals(20L, state.originalBytes)

        val later = DpiWaveModel.fromSnapshot(snapshot, nowMs = 200_000L, maxAgeMs = 5_000L)
        assertTrue(later.isEmpty)
        assertEquals(3, later.ignoredSamples)
    }

    @Test
    fun `state updates when a new snapshot arrives and old state stays unchanged`() {
        val firstState = DpiWaveModel.fromSnapshot(
            snapshot(
                nowMs = 2_000L,
                sample(
                    timestampMs = 1_000L,
                    traffic = DpiTelemetryTraffic.SPLIT,
                    bytes = 10,
                    segmentCount = 2,
                    minSegmentBytes = 5,
                    maxSegmentBytes = 5
                )
            )
        )
        assertEquals(1, firstState.sampleCount)
        assertEquals(10L, firstState.splitBytes)

        val secondState = DpiWaveModel.fromSnapshot(
            snapshot(
                nowMs = 3_000L,
                sample(
                    timestampMs = 2_100L,
                    traffic = DpiTelemetryTraffic.ORIGINAL,
                    bytes = 25,
                    segmentCount = 1,
                    minSegmentBytes = 25,
                    maxSegmentBytes = 25
                ),
                sample(
                    timestampMs = 2_500L,
                    traffic = DpiTelemetryTraffic.SPLIT,
                    bytes = 50,
                    segmentCount = 2,
                    minSegmentBytes = 20,
                    maxSegmentBytes = 30
                )
            )
        )

        assertEquals(listOf(2_000L, 2_500L), secondState.points.map { it.startMs })
        assertEquals(2, secondState.sampleCount)
        assertEquals(25L, secondState.originalBytes)
        assertEquals(50L, secondState.splitBytes)
        assertEquals(1_000L, firstState.points.single().startMs)
        assertEquals(1, firstState.sampleCount)
        assertEquals(10L, firstState.splitBytes)
    }

    @Test
    fun `invalid samples are skipped and invalid only data returns empty state`() {
        val state = DpiWaveModel.fromSnapshot(
            snapshot(
                nowMs = 10_000L,
                sample(
                    timestampMs = 1_000L,
                    traffic = DpiTelemetryTraffic.SPLIT,
                    bytes = 100,
                    segmentCount = 2,
                    minSegmentBytes = 40,
                    maxSegmentBytes = 60
                ),
                sample(
                    timestampMs = 1_100L,
                    traffic = DpiTelemetryTraffic.SPLIT,
                    bytes = -5,
                    segmentCount = 2,
                    minSegmentBytes = 1,
                    maxSegmentBytes = 2
                ),
                sample(
                    timestampMs = 1_200L,
                    traffic = DpiTelemetryTraffic.SPLIT,
                    bytes = 50,
                    segmentCount = 0,
                    minSegmentBytes = 1,
                    maxSegmentBytes = 2
                ),
                sample(
                    timestampMs = 1_300L,
                    traffic = DpiTelemetryTraffic.SPLIT,
                    bytes = 40,
                    segmentCount = 2,
                    minSegmentBytes = 70,
                    maxSegmentBytes = 10
                ),
                sample(
                    timestampMs = 20_000L,
                    traffic = DpiTelemetryTraffic.SPLIT,
                    bytes = 30,
                    segmentCount = 2,
                    minSegmentBytes = 10,
                    maxSegmentBytes = 20
                ),
                sample(
                    timestampMs = -1L,
                    traffic = DpiTelemetryTraffic.ORIGINAL,
                    bytes = 30,
                    segmentCount = 1,
                    minSegmentBytes = 30,
                    maxSegmentBytes = 30
                )
            )
        )

        assertEquals(1, state.sampleCount)
        assertEquals(5, state.ignoredSamples)
        val point = state.points.single()
        assertEquals(1_000L, point.startMs)
        assertEquals(100L, point.splitBytes)
        assertEquals(0L, point.originalBytes)

        val invalidOnly = DpiWaveModel.fromSnapshot(
            snapshot(
                nowMs = 10_000L,
                sample(
                    timestampMs = 1_000L,
                    traffic = DpiTelemetryTraffic.SPLIT,
                    bytes = 0,
                    segmentCount = 2,
                    minSegmentBytes = 1,
                    maxSegmentBytes = 2
                )
            )
        )
        assertTrue(invalidOnly.isEmpty)
        assertEquals(1, invalidOnly.ignoredSamples)
        assertEquals(0, invalidOnly.sampleCount)
    }

    @Test
    fun `invalid window and age values are rejected`() {
        val snapshot = snapshot(nowMs = 1_000L)
        val badWindow = runCatching {
            DpiWaveModel.fromSnapshot(snapshot, windowMs = 0L)
        }
        val badAge = runCatching {
            DpiWaveModel.fromSnapshot(snapshot, maxAgeMs = -1L)
        }
        val badNow = runCatching {
            DpiWaveModel.fromSnapshot(snapshot, nowMs = -1L)
        }

        assertTrue(badWindow.exceptionOrNull() is IllegalArgumentException)
        assertTrue(badAge.exceptionOrNull() is IllegalArgumentException)
        assertTrue(badNow.exceptionOrNull() is IllegalArgumentException)
    }

    private fun sample(
        timestampMs: Long,
        traffic: DpiTelemetryTraffic,
        bytes: Int,
        segmentCount: Int,
        minSegmentBytes: Int,
        maxSegmentBytes: Int
    ) = DpiTelemetrySample(
        timestampMs = timestampMs,
        protocol = DpiTelemetryProtocol.TLS,
        strategy = DpiStrategy.SNI_MIDPOINT_SPLIT,
        traffic = traffic,
        bytes = bytes,
        segmentCount = segmentCount,
        minSegmentBytes = minSegmentBytes,
        maxSegmentBytes = maxSegmentBytes
    )

    private fun snapshot(nowMs: Long, vararg samples: DpiTelemetrySample) =
        DpiTelemetrySnapshot(
            nowMs = nowMs,
            samples = samples.toList(),
            totalRecorded = samples.size.toLong(),
            evictedSamples = 0L,
            capacity = 1024
        )
}
