package com.aistudio.netgate.diagnostics

import com.aistudio.netgate.data.model.AdBlockProvenance
import com.aistudio.netgate.service.AppAttribution

/**
 * Versioned, unified diagnostic evidence contract. Read-only projection of
 * existing source evidence. Does not authorize enforcement.
 */
data class DiagnosticEvidenceEvent(
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    val id: Long,
    val timestampMs: Long,
    val source: DiagnosticEvidenceSource,
    val category: com.aistudio.netgate.data.model.DiagnosticEvidenceCategory,
    val domain: String? = null,
    val appAttribution: AppAttribution? = null,
    val adultContent: Boolean = false,
    val confidence: com.aistudio.netgate.data.model.StreamingConfidence? = null,
    val decision: DiagnosticDecision = DiagnosticDecision.UNKNOWN,
    val decisionSource: String? = null,
    val matchedRule: String? = null,
    val ruleListIdentity: String? = null,
    val precedence: String? = null,
    val exception: String? = null,
    val provenance: AdBlockProvenance? = null,
    val completeness: DiagnosticEvidenceCompleteness = DiagnosticEvidenceCompleteness.UNKNOWN,
    val enforcementOutcome: DiagnosticEnforcementOutcome = DiagnosticEnforcementOutcome.OUTCOME_UNAVAILABLE,
    val sourceDetails: Map<String, String> = emptyMap(),
    val exceptions: List<DiagnosticExceptionEvidence> = emptyList()
) {
    companion object {
        const val CURRENT_SCHEMA_VERSION = 1
    }
}