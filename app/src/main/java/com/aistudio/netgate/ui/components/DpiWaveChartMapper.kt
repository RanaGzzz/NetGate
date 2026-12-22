package com.aistudio.netgate.ui.components

import com.aistudio.netgate.service.DpiWaveState
import kotlin.math.sqrt

/**
 * One mapped point for the TCP Split Wave chart.
 *
 * [xFraction] is the center of the point's real bucket across the retained time range (0..1).
 * [splitFraction] and [originalFraction] share one square-root visual scale, so ordinary traffic
 * stays visible next to a large spike and both series remain comparable.
 * [startsNewSegment] is true for the first point and after a missing telemetry window, so the
 * chart breaks its line and fill instead of connecting separate traffic periods.
 */
data class DpiWaveChartPoint(
    val xFraction: Float,
    val splitFraction: Float,
    val originalFraction: Float,
    val startMs: Long,
    val splitBytes: Long,
    val originalBytes: Long,
    val startsNewSegment: Boolean
)

/**
 * Chart-ready data derived from a [DpiWaveState]. Empty when there is no real telemetry.
 */
data class DpiWaveChartData(
    val points: List<DpiWaveChartPoint>,
    val maxBytes: Long,
    val startMs: Long,
    val endMs: Long,
    val hasSplit: Boolean,
    val hasOriginal: Boolean,
    val segmentCount: Int,
    val bucketWidthFraction: Float
) {
    val isEmpty: Boolean get() = points.isEmpty()

    companion object {
        val EMPTY = DpiWaveChartData(
            points = emptyList(),
            maxBytes = 0L,
            startMs = 0L,
            endMs = 0L,
            hasSplit = false,
            hasOriginal = false,
            segmentCount = 0,
            bucketWidthFraction = 0f
        )
    }
}

/**
 * Pure mapping from Phase 2 wave state to chart coordinates. It does not invent points, smooth
 * gaps, or generate placeholder activity. The vertical scale is square root of the shared
 * maximum, which the chart labels as "√ scale". Raw byte values remain unchanged in the data.
 */
object DpiWaveChartMapper {

    const val VERTICAL_SCALE_LABEL = "√ scale"

    fun map(state: DpiWaveState): DpiWaveChartData {
        if (state.isEmpty) return DpiWaveChartData.EMPTY

        val source = state.points
        val startMs = source.first().startMs
        val endMs = source.last().startMs
        val windowMs = state.windowMs
        val axisSpanMs = (endMs - startMs + windowMs).coerceAtLeast(1L)
        val bucketWidthFraction = (windowMs.toFloat() / axisSpanMs.toFloat()).coerceIn(0f, 1f)

        var maxBytes = 0L
        var hasSplit = false
        var hasOriginal = false
        for (point in source) {
            if (point.splitBytes > maxBytes) maxBytes = point.splitBytes
            if (point.originalBytes > maxBytes) maxBytes = point.originalBytes
            if (point.splitBytes > 0L) hasSplit = true
            if (point.originalBytes > 0L) hasOriginal = true
        }
        val safeMax = maxBytes.coerceAtLeast(1L)

        val mapped = ArrayList<DpiWaveChartPoint>(source.size)
        var segmentCount = 0
        for (index in source.indices) {
            val point = source[index]
            val startsNewSegment = index == 0 || point.startMs - source[index - 1].startMs > windowMs
            if (startsNewSegment) segmentCount++
            val xFraction = (
                ((point.startMs - startMs).toFloat() + windowMs / 2f) / axisSpanMs.toFloat()
            ).coerceIn(0f, 1f)
            val splitLinear = (point.splitBytes.toFloat() / safeMax.toFloat()).coerceIn(0f, 1f)
            val originalLinear = (point.originalBytes.toFloat() / safeMax.toFloat()).coerceIn(0f, 1f)
            mapped.add(
                DpiWaveChartPoint(
                    xFraction = xFraction,
                    splitFraction = sqrt(splitLinear),
                    originalFraction = sqrt(originalLinear),
                    startMs = point.startMs,
                    splitBytes = point.splitBytes,
                    originalBytes = point.originalBytes,
                    startsNewSegment = startsNewSegment
                )
            )
        }

        return DpiWaveChartData(
            points = mapped,
            maxBytes = maxBytes,
            startMs = startMs,
            endMs = endMs,
            hasSplit = hasSplit,
            hasOriginal = hasOriginal,
            segmentCount = segmentCount,
            bucketWidthFraction = bucketWidthFraction
        )
    }
}
