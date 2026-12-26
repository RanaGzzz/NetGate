package com.aistudio.netgate.data.model

import com.aistudio.netgate.service.TlsSniInspectionStatus
import com.aistudio.netgate.service.dns.CnameObservation
import com.aistudio.netgate.service.dns.CnameObservationStatus
import com.aistudio.netgate.service.policy.AdultContentFilterDiagnosticEvent
import com.aistudio.netgate.service.policy.AdultFilterDiagnosticState
import com.aistudio.netgate.service.policy.FamilyRewriteDiagnosticEvent
import com.aistudio.netgate.service.policy.FamilyRewriteDiagnosticState

/**
 * Shared evidence category for all AdBlock diagnostic sources.
 *
 * This describes the kind of evidence a diagnostic represents. It does not
 * change the diagnostic's completeness, confidence, or truth.
 */
enum class DiagnosticEvidenceCategory {
    CONFIRMED_ENFORCEMENT,
    OBSERVED_BEHAVIOR,
    INFERRED_CANDIDATE,
    UNKNOWN_UNAVAILABLE,
    UNSUPPORTED_PATH
}

/**
 * Shared completeness semantics for diagnostic claims.
 *
 * COMPLETE means the required evidence for that specific claim is available.
 * PARTIAL means some relevant evidence exists but required context is missing.
 * UNKNOWN means evidence is insufficient to classify the claim.
 */
enum class DiagnosticCompleteness {
    COMPLETE,
    PARTIAL,
    UNKNOWN;

    companion object {
        fun classify(
            decision: AdBlockDiagnosticDecision,
            blockReason: AdBlockReason,
            provenance: AdBlockProvenance,
            filterListName: String
        ): DiagnosticCompleteness {
            if (decision != AdBlockDiagnosticDecision.BLOCKED) {
                return if (blockReason != AdBlockReason.NONE || filterListName.isNotBlank()) {
                    PARTIAL
                } else {
                    UNKNOWN
                }
            }

            if (provenance.source == AdRuleSource.UNKNOWN) {
                return UNKNOWN
            }

            val hasEvidence = provenance.matchedRuleDomain.isNotBlank() ||
                provenance.ruleIdentifier.isNotBlank() ||
                (provenance.source == AdRuleSource.FILTER_LIST &&
                    (provenance.sourceListId.isNotBlank() || provenance.sourceListTitle.isNotBlank())) ||
                filterListName.isNotBlank()

            return if (hasEvidence) COMPLETE else PARTIAL
        }
    }
}

/**
 * Maps each existing diagnostic source to the shared evidence category without
 * changing that source's own state or semantics.
 */
object DiagnosticEvidenceClassifier {

    fun categoryFor(event: AdBlockDiagnosticEvent): DiagnosticEvidenceCategory {
        // Confirmed enforcement takes precedence over any observation attached to
        // the same event, including a CNAME chain.
        if (event.decision == AdBlockDiagnosticDecision.BLOCKED) {
            return when (event.enforcementOutcome) {
                EnforcementOutcome.WRITE_ACCEPTED -> DiagnosticEvidenceCategory.CONFIRMED_ENFORCEMENT
                EnforcementOutcome.WRITE_FAILED -> DiagnosticEvidenceCategory.UNKNOWN_UNAVAILABLE
                else -> DiagnosticEvidenceCategory.OBSERVED_BEHAVIOR
            }
        }
        if (event.decision == AdBlockDiagnosticDecision.REWRITTEN ||
            event.decision == AdBlockDiagnosticDecision.PASSTHROUGH
        ) {
            return DiagnosticEvidenceCategory.OBSERVED_BEHAVIOR
        }
        if (event.cnameObservation.status == CnameObservationStatus.OBSERVED) {
            return DiagnosticEvidenceCategory.INFERRED_CANDIDATE
        }
        if (event.cnameObservation.status == CnameObservationStatus.UNAVAILABLE) {
            return DiagnosticEvidenceCategory.UNKNOWN_UNAVAILABLE
        }
        return DiagnosticEvidenceCategory.UNKNOWN_UNAVAILABLE
    }

    fun categoryFor(event: FamilyRewriteDiagnosticEvent): DiagnosticEvidenceCategory =
        when (event.state) {
            FamilyRewriteDiagnosticState.REWRITE_CONFIRMED -> DiagnosticEvidenceCategory.CONFIRMED_ENFORCEMENT
            FamilyRewriteDiagnosticState.REWRITE_ATTEMPTED,
            FamilyRewriteDiagnosticState.POLICY_SELECTED -> DiagnosticEvidenceCategory.OBSERVED_BEHAVIOR
            FamilyRewriteDiagnosticState.PROVIDER_UNSUPPORTED,
            FamilyRewriteDiagnosticState.PROVIDER_BEST_EFFORT_INACTIVE -> DiagnosticEvidenceCategory.UNSUPPORTED_PATH
            FamilyRewriteDiagnosticState.REWRITE_FAILED_FALLBACK -> DiagnosticEvidenceCategory.UNKNOWN_UNAVAILABLE
            FamilyRewriteDiagnosticState.EXCEPTION_ALLOWED,
            FamilyRewriteDiagnosticState.RULE_ALLOWED,
            FamilyRewriteDiagnosticState.ESSENTIAL_PASSTHROUGH,
            FamilyRewriteDiagnosticState.PROVIDER_EXCLUDED_OR_NOT_SELECTED -> DiagnosticEvidenceCategory.CONFIRMED_ENFORCEMENT
        }

    fun categoryFor(event: AdultContentFilterDiagnosticEvent): DiagnosticEvidenceCategory =
        when (event.state) {
            AdultFilterDiagnosticState.BLOCK_ENFORCED,
            AdultFilterDiagnosticState.EXCEPTION_ALLOWED -> DiagnosticEvidenceCategory.CONFIRMED_ENFORCEMENT
            AdultFilterDiagnosticState.MATCHER_UNAVAILABLE,
            AdultFilterDiagnosticState.LIST_EVIDENCE_UNAVAILABLE -> DiagnosticEvidenceCategory.UNKNOWN_UNAVAILABLE
            AdultFilterDiagnosticState.POLICY_ENABLED,
            AdultFilterDiagnosticState.MATCHER_AVAILABLE,
            AdultFilterDiagnosticState.RULE_MATCHED -> DiagnosticEvidenceCategory.OBSERVED_BEHAVIOR
        }

    fun categoryFor(event: StreamingDiagnosticEvent): DiagnosticEvidenceCategory =
        when (event.classification) {
            StreamingClassification.STREAMING_CANDIDATE,
            StreamingClassification.AD_RELATED_HOST_CANDIDATE -> DiagnosticEvidenceCategory.INFERRED_CANDIDATE
            StreamingClassification.UNKNOWN -> DiagnosticEvidenceCategory.UNKNOWN_UNAVAILABLE
        }

    fun categoryFor(event: BrowserDiagnosticEvent): DiagnosticEvidenceCategory =
        when (event.type) {
            BrowserDiagnosticEventType.BLOCKED,
            BrowserDiagnosticEventType.ALLOWED -> DiagnosticEvidenceCategory.CONFIRMED_ENFORCEMENT
            BrowserDiagnosticEventType.UNSUPPORTED -> DiagnosticEvidenceCategory.UNSUPPORTED_PATH
            BrowserDiagnosticEventType.ERROR -> DiagnosticEvidenceCategory.UNKNOWN_UNAVAILABLE
        }

    fun categoryFor(observation: CnameObservation): DiagnosticEvidenceCategory =
        when (observation.status) {
            CnameObservationStatus.OBSERVED -> DiagnosticEvidenceCategory.OBSERVED_BEHAVIOR
            CnameObservationStatus.NONE,
            CnameObservationStatus.UNAVAILABLE -> DiagnosticEvidenceCategory.UNKNOWN_UNAVAILABLE
        }

    fun categoryFor(status: TlsSniInspectionStatus): DiagnosticEvidenceCategory =
        when (status) {
            TlsSniInspectionStatus.BLOCKED,
            TlsSniInspectionStatus.ALLOWED -> DiagnosticEvidenceCategory.CONFIRMED_ENFORCEMENT
            TlsSniInspectionStatus.UNSUPPORTED -> DiagnosticEvidenceCategory.UNSUPPORTED_PATH
            TlsSniInspectionStatus.NOT_TLS,
            TlsSniInspectionStatus.NO_SNI,
            TlsSniInspectionStatus.INCOMPLETE -> DiagnosticEvidenceCategory.UNKNOWN_UNAVAILABLE
        }
}