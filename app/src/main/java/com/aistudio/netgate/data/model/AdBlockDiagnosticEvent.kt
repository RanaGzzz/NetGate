package com.aistudio.netgate.data.model

import com.aistudio.netgate.service.TlsSniInspectionStatus
import com.aistudio.netgate.service.dns.CnameObservation

/**
 * Versioned, privacy-conscious diagnostic record for one AdBlock decision.
 *
 * This is metadata only. It explains an observed decision and never changes
 * enforcement or policy precedence.
 */
data class AdBlockDiagnosticEvent(
    val schemaVersion: Int = SCHEMA_VERSION,
    val id: Long,
    val timestampMs: Long,
    val origin: AdBlockDiagnosticOrigin,
    val domain: String,
    val decision: AdBlockDiagnosticDecision,
    val blockReason: AdBlockReason = AdBlockReason.NONE,
    val provenance: AdBlockProvenance = AdBlockProvenance.UNKNOWN,
    val appPackage: String = "",
    val appName: String = "",
    val appAttribution: com.aistudio.netgate.service.AppAttribution? = null,
    val filterListName: String = "",
    val latencyMicros: Long = 0L,
    val cnameObservation: CnameObservation = CnameObservation.unavailable(""),
    val tlsSniStatus: TlsSniInspectionStatus? = null,
    val enforcementOutcome: EnforcementOutcome = EnforcementOutcome.DECISION_ONLY,
    val evidence: com.aistudio.netgate.service.policy.PolicyDecisionEvidence? = null
) {
    val completeness: AdBlockDiagnosticCompleteness
        get() = AdBlockDiagnosticCompleteness.classify(
            decision = decision,
            blockReason = blockReason,
            provenance = provenance,
            filterListName = filterListName
        )

    companion object {
        const val SCHEMA_VERSION = 1
    }
}

enum class AdBlockDiagnosticDecision {
    BLOCKED,
    ALLOWED,
    REWRITTEN,
    PASSTHROUGH
}
