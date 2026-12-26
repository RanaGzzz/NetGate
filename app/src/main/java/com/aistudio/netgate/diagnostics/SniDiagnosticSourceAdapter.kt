package com.aistudio.netgate.diagnostics

import com.aistudio.netgate.data.model.AdBlockDiagnosticDecision
import com.aistudio.netgate.data.model.AdBlockDiagnosticOrigin
import com.aistudio.netgate.service.AdBlockDiagnosticsHub

class SniDiagnosticSourceAdapter : DiagnosticSourceAdapter {
    override val source: DiagnosticEvidenceSource = DiagnosticEvidenceSource.SNI

    override fun collect(): List<DiagnosticEvidenceEvent> =
        AdBlockDiagnosticsHub.snapshot()
            .filter { it.origin == AdBlockDiagnosticOrigin.TLS_SNI }
            .map { event ->
                DiagnosticEvidenceEvent(
                    id = event.id,
                    timestampMs = event.timestampMs,
                    source = DiagnosticEvidenceSource.SNI,
                    category = com.aistudio.netgate.data.model.DiagnosticEvidenceClassifier.categoryFor(event),
                    domain = event.domain.takeIf { it.isNotBlank() },
                    appAttribution = event.appAttribution,
                    decision = when (event.decision) {
                        AdBlockDiagnosticDecision.BLOCKED -> DiagnosticDecision.BLOCKED
                        AdBlockDiagnosticDecision.PASSTHROUGH -> DiagnosticDecision.PASSTHROUGH
                        AdBlockDiagnosticDecision.ALLOWED -> DiagnosticDecision.ALLOWED
                        else -> DiagnosticDecision.UNKNOWN
                    },
                    decisionSource = event.provenance.source.name,
                    matchedRule = event.provenance.matchedRuleDomain.takeIf { it.isNotBlank() },
                    ruleListIdentity = event.filterListName.takeIf { it.isNotBlank() },
                    provenance = event.provenance,
                    completeness = com.aistudio.netgate.data.model.DiagnosticCompleteness.classify(
                        event.decision, event.blockReason, event.provenance, event.filterListName
                    ).let {
                        when (it) {
                            com.aistudio.netgate.data.model.DiagnosticCompleteness.COMPLETE -> DiagnosticEvidenceCompleteness.COMPLETE
                            com.aistudio.netgate.data.model.DiagnosticCompleteness.PARTIAL -> DiagnosticEvidenceCompleteness.PARTIAL
                            else -> DiagnosticEvidenceCompleteness.UNKNOWN
                        }
                    },
                    enforcementOutcome = if (event.decision == AdBlockDiagnosticDecision.BLOCKED) {
                        when (event.enforcementOutcome) {
                            com.aistudio.netgate.data.model.EnforcementOutcome.DECISION_ONLY -> DiagnosticEnforcementOutcome.BLOCK_DECISION_MADE
                            com.aistudio.netgate.data.model.EnforcementOutcome.WRITE_ACCEPTED -> DiagnosticEnforcementOutcome.ENFORCEMENT_ATTEMPTED
                            com.aistudio.netgate.data.model.EnforcementOutcome.WRITE_FAILED -> DiagnosticEnforcementOutcome.OUTCOME_UNAVAILABLE
                            com.aistudio.netgate.data.model.EnforcementOutcome.NOT_APPLICABLE -> DiagnosticEnforcementOutcome.RULE_MATCHED
                        }
                    } else {
                        DiagnosticEnforcementOutcome.RULE_MATCHED
                    },
                    sourceDetails = event.tlsSniStatus?.let { mapOf("tlsSniStatus" to it.name) } ?: emptyMap()
                )
            }

    override fun status(): DiagnosticSourceStatus =
        DiagnosticSourceStatus(
            source = DiagnosticEvidenceSource.SNI,
            configured = true,
            active = true,
            operational = true,
            observing = true,
            enforcing = true
        )
}