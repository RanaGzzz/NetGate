package com.aistudio.netgate.data.model

import com.aistudio.netgate.service.AppAttribution

/**
 * Candidate classification for observed streaming traffic.
 *
 * These values are candidates only. They are never proof that a flow contains
 * an advertisement or that a destination should be blocked.
 */
enum class StreamingClassification {
    STREAMING_CANDIDATE,
    AD_RELATED_HOST_CANDIDATE,
    UNKNOWN
}

/**
 * Where the streaming diagnostic evidence came from.
 */
enum class StreamingEvidenceSource {
    DNS,
    TLS_SNI,
    HTTPS_PROXY,
    FLOW_METADATA,
    ENDPOINT_ASSOCIATION
}

/**
 * Explicit confidence/evidence-quality semantics for a streaming diagnostic.
 *
 * NONE means the observation is insufficient for any candidate classification.
 */
enum class StreamingConfidence {
    HIGH,
    MEDIUM,
    LOW,
    NONE
}

/** Compatibility alias for callers that use evidence-quality naming. */
typealias StreamingEvidenceQuality = StreamingConfidence

/**
 * Versioned, privacy-conscious diagnostic record for one observed streaming candidate.
 *
 * This is metadata only. It explains observed evidence and never changes
 * enforcement, policy precedence, DNS, TLS, proxy, or firewall behavior.
 */
data class StreamingDiagnosticEvent(
    val schemaVersion: Int = SCHEMA_VERSION,
    val id: Long,
    val timestampMs: Long,
    val classification: StreamingClassification,
    val evidenceSource: StreamingEvidenceSource,
    val domain: String = "",
    val protocol: String = "",
    val appPackage: String = "",
    val appName: String = "",
    val appAttribution: AppAttribution? = null,
    val reason: String = "",
    val confidence: StreamingConfidence = StreamingConfidence.NONE,
    val evidenceQuality: StreamingConfidence = confidence
) {
    /** Alias for callers that use hostname-oriented naming. */
    val host: String get() = domain

    /** Alias for callers that use source-oriented naming. */
    val source: StreamingEvidenceSource get() = evidenceSource

    /** Alias for callers that use observed-at naming. */
    val observedAtMs: Long get() = timestampMs

    companion object {
        const val SCHEMA_VERSION = 1
    }
}