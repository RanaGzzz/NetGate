package com.aistudio.netgate.ui.visual.diagnostics

import android.util.Log

/**
 * Log-only diagnostics for the native backdrop blur pipeline.
 *
 * These reports describe the runtime state of a single blur consumer draw so a capture that never
 * becomes ready can be told apart from one that is ready but empty, from an unavailable RenderEffect
 * and from a genuine applied blur. Reports contain geometry and booleans only; no package names,
 * hosts, addresses or other user data.
 */
enum class BlurPipelineStage {
    /** No capture root/holder above the surface: blur cannot ever be produced. */
    CAPTURE_UNAVAILABLE,

    /** Blur was not requested for this draw (radius 0, e.g. performance fallback). */
    BLUR_NOT_REQUESTED,

    /** Capture exists but the surface/backdrop origins are not known yet. */
    ORIGINS_INVALID,

    /** Capture exists and is positioned, but the captured source layer has no pixels. */
    CAPTURE_EMPTY,

    /** This surface is being recorded into the shared capture, so it must not sample it. */
    CAPTURE_PASS_SUPPRESSED,

    /** Bucket capacity/ownership refused a layer for this request. */
    BUCKET_UNAVAILABLE,

    /** No GPU RenderEffect could be built for this configuration. */
    EFFECT_UNAVAILABLE,

    /** A blurred capture bucket was leased and drawn. */
    APPLIED
}

/**
 * Pure decision for the part of the pipeline that runs before any bucket is leased. Kept separate
 * from the draw node so the ordering (capture pass first, then readiness) is unit-testable.
 */
object BlurSamplingPolicy {

    /**
     * @param capturePass true while the shared backdrop capture is recording this surface. A
     * surface must never sample the capture it is currently being written into.
     */
    fun preflightStage(
        capturePass: Boolean,
        radiusPx: Float,
        surfaceSizeValid: Boolean,
        offsetsValid: Boolean,
        captureWidth: Int,
        captureHeight: Int
    ): BlurPipelineStage? = when {
        capturePass -> BlurPipelineStage.CAPTURE_PASS_SUPPRESSED
        radiusPx <= 0f || !surfaceSizeValid -> BlurPipelineStage.BLUR_NOT_REQUESTED
        !offsetsValid -> BlurPipelineStage.ORIGINS_INVALID
        captureWidth <= 0 || captureHeight <= 0 -> BlurPipelineStage.CAPTURE_EMPTY
        else -> null
    }
}

data class BlurPipelineReport(
    val surfaceType: VisualBlurSurfaceType,
    val stage: BlurPipelineStage,
    val radiusPx: Float,
    val captureWidth: Int,
    val captureHeight: Int,
    val bucketWidth: Int = 0,
    val bucketHeight: Int = 0,
    val offsetX: Float = 0f,
    val offsetY: Float = 0f,
    val effectApplied: Boolean = false,
    val includeContent: Boolean = false
) {
    /** True when the surface rendered tint/material only, without a blurred capture layer. */
    val tintOnly: Boolean get() = stage != BlurPipelineStage.APPLIED

    fun summary(): String = buildString {
        append("stage=").append(stage.name)
        append(" surface=").append(surfaceType.name)
        append(" radiusPx=").append(radiusPx.toInt())
        append(" capture=").append(captureWidth).append('x').append(captureHeight)
        append(" bucket=").append(bucketWidth).append('x').append(bucketHeight)
        append(" offset=").append(offsetX.toInt()).append(',').append(offsetY.toInt())
        append(" includeContent=").append(includeContent)
        append(" effect=").append(effectApplied)
        append(" tintOnly=").append(tintOnly)
    }
}

/** Keeps the latest report per surface type and mirrors stage changes to logcat, rate limited. */
object BlurPipelineDiagnostics {
    const val TAG = "NetGateBlurDiag"

    private val lastLogAtMs = java.util.concurrent.ConcurrentHashMap<VisualBlurSurfaceType, Long>()

    @Volatile
    private var reports: Map<VisualBlurSurfaceType, BlurPipelineReport> = emptyMap()

    @Volatile
    var logThrottleMs: Long = 2_000L

    /** Test hook: disables throttling and logcat output. */
    fun setLoggingEnabled(enabled: Boolean) {
        logThrottleMs = if (enabled) 2_000L else 0L
    }

    fun record(report: BlurPipelineReport) {
        val previous = reports[report.surfaceType]
        // Draw-time hot path: only republish when the outcome actually changes.
        if (previous == report) return
        reports = reports + (report.surfaceType to report)
        val throttle = logThrottleMs
        if (throttle <= 0L) return
        val now = android.os.SystemClock.elapsedRealtime()
        val previousAt = lastLogAtMs[report.surfaceType] ?: 0L
        if (now - previousAt < throttle) return
        lastLogAtMs[report.surfaceType] = now
        runCatching { Log.i(TAG, report.summary()) }
    }

    fun latest(surfaceType: VisualBlurSurfaceType): BlurPipelineReport? = reports[surfaceType]

    fun snapshot(): Map<VisualBlurSurfaceType, BlurPipelineReport> = reports

    fun clear() {
        reports = emptyMap()
    }
}
