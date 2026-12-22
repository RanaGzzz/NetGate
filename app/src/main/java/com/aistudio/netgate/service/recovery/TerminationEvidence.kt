package com.aistudio.netgate.service.recovery

/**
 * Evidence supporting a [TerminationClassification].
 *
 * This is an immutable data model. It carries no recovery policy or
 * enforcement behavior.
 */
enum class TerminationConfidence {
    LOW,
    MEDIUM,
    HIGH
}

data class TerminationEvidence(
    val classification: TerminationClassification,
    val confidence: TerminationConfidence,
    val reason: String,
    /** Unix epoch milliseconds; wall-clock value, not normalized. */
    val timestampMillis: Long,
    val bootIdentity: String? = null
)