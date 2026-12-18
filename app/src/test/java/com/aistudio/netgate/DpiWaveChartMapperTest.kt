package com.aistudio.netgate

import com.aistudio.netgate.service.DpiStrategy
import com.aistudio.netgate.service.DpiTelemetryProtocol
import com.aistudio.netgate.service.DpiTelemetrySample
import com.aistudio.netgate.service.DpiTelemetrySnapshot
import com.aistudio.netgate.service.DpiTelemetryTraffic
import com.aistudio.netgate.service.DpiWaveModel
import com.aistudio.netgate.service.DpiWaveState
import com.aistudio.netgate.ui.components.DpiWaveChartMapper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.sqrt

class DpiWaveChartMapperTest {

    @Test
    fun `empty wave state maps to an empty chart`() {
        val chart = DpiWaveChartMapper.map(DpiWaveState.EMPTY)

        assertTrue(chart.isEmpty)
        assertTrue(chart.points.isEmpty())
        assertEquals(0L, chart.maxBytes)
        assertEquals(0L, chart.startMs)
        assertEquals(0L, chart.endMs)
        assertFalse(chart.hasSplit)
        assertFalse(chart.hasOriginal)
    }

    @Test
    fun `split and original series use one proportional scale and real ordering`() {
        val waveState = DpiWaveModel.fromSnapshot(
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
                    timestampMs = 1_050L,
                    traffic = DpiTelemetryTraffic.ORIGINAL,
                    bytes = 50,
                    segmentCount = 1,
                    minSegmentBytes = 50,
                    maxSegmentBytes = 50
                ),
                sample(
                    timestampMs = 1_500L,
                    traffic = DpiTelemetryTraffic.SPLIT,
                    bytes = 200,
                    segmentCount = 3,
                    minSegmentBytes = 60,
                    maxSegmentBytes = 80
                ),
                sample(
                    timestampMs = 1_750L,
                    traffic = DpiTelemetryTraffic.ORIGINAL,
                    bytes = 100,
                    segmentCount = 1,
                    minSegmentBytes = 100,
                    maxSegmentBytes = 100
                )
            )
        )
        assertEquals(listOf(1_000L, 1_500L, 1_750L), waveState.points.map { it.startMs })

        val chart = DpiWaveChartMapper.map(waveState)

        assertFalse(chart.isEmpty)
        assertTrue(chart.hasSplit)
        assertTrue(chart.hasOriginal)
        assertEquals(200L, chart.maxBytes)
        assertEquals(1_000L, chart.startMs)
        assertEquals(1_750L, chart.endMs)
        assertEquals(listOf(1_000L, 1_500L, 1_750L), chart.points.map { it.startMs })

        assertEquals(0.25f, chart.bucketWidthFraction, 0.0001f)
        val first = chart.points[0]
        assertEquals(125f / 1000f, first.xFraction, 0.0001f)
        assertEquals(sqrt(0.5f), first.splitFraction, 0.0001f)
        assertEquals(sqrt(0.25f), first.originalFraction, 0.0001f)
        assertEquals(100L, first.splitBytes)
        assertEquals(50L, first.originalBytes)

        val middle = chart.points[1]
        assertEquals(625f / 1000f, middle.xFraction, 0.0001f)
        assertEquals(1f, middle.splitFraction, 0.0001f)
        assertEquals(0f, middle.originalFraction, 0.0001f)

        val last = chart.points[2]
        assertEquals(875f / 1000f, last.xFraction, 0.0001f)
        assertEquals(0f, last.splitFraction, 0.0001f)
        assertEquals(sqrt(0.5f), last.originalFraction, 0.0001f)
    }

    @Test
    fun `chart never invents points and preserves real measurements`() {
        val waveState = DpiWaveModel.fromSnapshot(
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
                    timestampMs = 1_250L,
                    traffic = DpiTelemetryTraffic.ORIGINAL,
                    bytes = 80,
                    segmentCount = 1,
                    minSegmentBytes = 80,
                    maxSegmentBytes = 80
                )
            )
        )

        val chart = DpiWaveChartMapper.map(waveState)

        assertEquals(waveState.points.size, chart.points.size)
        assertEquals(waveState.points.map { it.startMs }, chart.points.map { it.startMs })
        assertEquals(waveState.points.map { it.splitBytes }, chart.points.map { it.splitBytes })
        assertEquals(waveState.points.map { it.originalBytes }, chart.points.map { it.originalBytes })
        assertEquals(waveState.splitBytes, chart.points.sumOf { it.splitBytes })
        assertEquals(waveState.originalBytes, chart.points.sumOf { it.originalBytes })
        assertEquals(1, chart.segmentCount)
    }

    @Test
    fun `shared square root scale keeps ordinary traffic visible beside a large spike`() {
        val waveState = DpiWaveModel.fromSnapshot(
            snapshot(
                nowMs = 10_000L,
                sample(
                    timestampMs = 1_000L,
                    traffic = DpiTelemetryTraffic.SPLIT,
                    bytes = 100,
                    segmentCount = 2,
                    minSegmentBytes = 50,
                    maxSegmentBytes = 50
                ),
                sample(
                    timestampMs = 1_000L,
                    traffic = DpiTelemetryTraffic.ORIGINAL,
                    bytes = 10_000,
                    segmentCount = 1,
                    minSegmentBytes = 10_000,
                    maxSegmentBytes = 10_000
                )
            )
        )

        val chart = DpiWaveChartMapper.map(waveState)

        assertEquals(10_000L, chart.maxBytes)
        val point = chart.points.single()
        assertEquals(sqrt(0.01f), point.splitFraction, 0.0001f)
        assertEquals(1f, point.originalFraction, 0.0001f)
        assertTrue(point.splitFraction > 0.05f)
        assertEquals(100L, point.splitBytes)
        assertEquals(10_000L, point.originalBytes)
    }

    @Test
    fun `missing telemetry window starts a new chart segment without fake points`() {
        val waveState = DpiWaveModel.fromSnapshot(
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
                    timestampMs = 1_250L,
                    traffic = DpiTelemetryTraffic.SPLIT,
                    bytes = 100,
                    segmentCount = 2,
                    minSegmentBytes = 40,
                    maxSegmentBytes = 60
                ),
                sample(
                    timestampMs = 2_000L,
                    traffic = DpiTelemetryTraffic.SPLIT,
                    bytes = 100,
                    segmentCount = 2,
                    minSegmentBytes = 40,
                    maxSegmentBytes = 60
                ),
                sample(
                    timestampMs = 2_250L,
                    traffic = DpiTelemetryTraffic.SPLIT,
                    bytes = 100,
                    segmentCount = 2,
                    minSegmentBytes = 40,
                    maxSegmentBytes = 60
                )
            )
        )
        assertEquals(listOf(1_000L, 1_250L, 2_000L, 2_250L), waveState.points.map { it.startMs })

        val chart = DpiWaveChartMapper.map(waveState)

        assertEquals(4, chart.points.size)
        assertEquals(listOf(true, false, true, false), chart.points.map { it.startsNewSegment })
        assertEquals(2, chart.segmentCount)
        assertEquals(
            listOf(125f / 1500f, 375f / 1500f, 1125f / 1500f, 1375f / 1500f),
            chart.points.map { it.xFraction }
        )
        assertEquals(1f / 6f, chart.bucketWidthFraction, 0.0001f)
        assertEquals(listOf(1_000L, 1_250L, 2_000L, 2_250L), chart.points.map { it.startMs })
        assertTrue(chart.points[1].xFraction < chart.points[2].xFraction)
    }

    @Test
    fun `single point is centered horizontally`() {
        val waveState = DpiWaveModel.fromSnapshot(
            snapshot(
                nowMs = 10_000L,
                sample(
                    timestampMs = 1_000L,
                    traffic = DpiTelemetryTraffic.SPLIT,
                    bytes = 80,
                    segmentCount = 2,
                    minSegmentBytes = 40,
                    maxSegmentBytes = 40
                ),
                sample(
                    timestampMs = 1_100L,
                    traffic = DpiTelemetryTraffic.ORIGINAL,
                    bytes = 40,
                    segmentCount = 1,
                    minSegmentBytes = 40,
                    maxSegmentBytes = 40
                )
            )
        )

        val chart = DpiWaveChartMapper.map(waveState)

        assertEquals(1, chart.points.size)
        val point = chart.points.single()
        assertEquals(0.5f, point.xFraction, 0.0001f)
        assertEquals(1f, chart.bucketWidthFraction, 0.0001f)
        assertEquals(1, chart.segmentCount)
        assertEquals(true, point.startsNewSegment)
        assertEquals(1f, point.splitFraction, 0.0001f)
        assertEquals(sqrt(0.5f), point.originalFraction, 0.0001f)
        assertEquals(80L, chart.maxBytes)
    }

    @Test
    fun `single series reports only the series present`() {
        val waveState = DpiWaveModel.fromSnapshot(
            snapshot(
                nowMs = 10_000L,
                sample(
                    timestampMs = 1_000L,
                    traffic = DpiTelemetryTraffic.ORIGINAL,
                    bytes = 30,
                    segmentCount = 1,
                    minSegmentBytes = 30,
                    maxSegmentBytes = 30
                ),
                sample(
                    timestampMs = 1_300L,
                    traffic = DpiTelemetryTraffic.ORIGINAL,
                    bytes = 60,
                    segmentCount = 1,
                    minSegmentBytes = 60,
                    maxSegmentBytes = 60
                )
            )
        )

        val chart = DpiWaveChartMapper.map(waveState)

        assertFalse(chart.hasSplit)
        assertTrue(chart.hasOriginal)
        assertEquals(2, chart.points.size)
        assertTrue(chart.points.all { it.splitFraction == 0f && it.splitBytes == 0L })
        assertEquals(listOf(sqrt(0.5f), 1f), chart.points.map { it.originalFraction })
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
