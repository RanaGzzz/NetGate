package com.aistudio.netgate.data.model

import com.aistudio.netgate.service.AppAttribution

/**
 * Source of a diagnostic observation used by cross-source correlation.
 *
 * Correlation is read-only and never changes the original event.
 */
enum class DiagnosticSource {
    ADBLOCK,
    FAMILY_REWRITE,
    ADULT_CONTENT,
    STREAMING,
    BROWSER,
    CNAME,
    TLS_SNI
}

/**
 * Explicit correlation status for one source or candidate observation.
 */
enum class CorrelationState {
    MATCH,
    NO_MATCH,
    DISABLED,
    UNAVAILABLE,
    UNSUPPORTED,
    NOT_APPLICABLE
}

/**
 * One immutable observation evaluated during correlation.
 */
data class DiagnosticCorrelationObservation(
    val source: DiagnosticSource,
    val eventId: Long?,
    val timestampMs: Long?,
    val host: String,
    val state: CorrelationState,
    val relationship: String,
    val rationale: String,
    val evidenceCategory: String? = null,
    val completeness: String? = null,
    val appAttribution: AppAttribution? = null
)

/**
 * Explicit status for a diagnostic source.
 */
data class DiagnosticSourceStatus(
    val source: DiagnosticSource,
    val state: CorrelationState,
    val eventId: Long? = null,
    val reason: String
)

/**
 * Immutable read-only result of cross-source diagnostic correlation.
 */
data class DiagnosticCorrelationResult(
    val primarySource: DiagnosticSource = DiagnosticSource.ADBLOCK,
    val primaryEventId: Long,
    val primaryTimestampMs: Long,
    val primaryHost: String,
    val primaryDecision: String,
    val primaryProvenance: String,
    val primaryCompleteness: String,
    val primaryEvidenceCategory: String,
    val primaryAppAttribution: AppAttribution? = null,
    val maximumObservations: Int,
    val maximumWindowMs: Long,
    val observations: List<DiagnosticCorrelationObservation>,
    val sourceStatuses: List<DiagnosticSourceStatus>,
    val missingSources: List<DiagnosticSource>,
    val unavailableSources: List<DiagnosticSource>,
    val unsupportedSources: List<DiagnosticSource>
)
