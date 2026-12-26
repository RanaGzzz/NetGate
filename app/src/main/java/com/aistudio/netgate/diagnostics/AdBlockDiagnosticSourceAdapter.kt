package com.aistudio.netgate.diagnostics

import com.aistudio.netgate.data.model.AdBlockDiagnosticDecision
import com.aistudio.netgate.data.model.AdBlockDiagnosticOrigin
import com.aistudio.netgate.service.AdBlockDiagnosticsHub

class AdBlockDiagnosticSourceAdapter : DiagnosticSourceAdapter {
    override val source: DiagnosticEvidenceSource = DiagnosticEvidenceSource.ADBLOCK

    override fun collect(): List<DiagnosticEvidenceEvent> =
        AdBlockDiagnosticsHub.snapshot()
            .filter { it.origin != AdBlockDiagnosticOrigin.TLS_SNI }
            .map { event ->
                DiagnosticEvidenceEvent(
                    id = event.id,
                    timestampMs = event.timestampMs,
                    source = DiagnosticEvidenceSource.ADBLOCK,
                    category = com.aistudio.netgate.data.model.DiagnosticEvidenceCategory.UNKNOWN_UNAVAILABLE,
                    domain = event.domain.takeIf { it.isNotBlank() },
                    appAttribution = event.appAttribution,
                    decision = when (event.decision) {
                        AdBlockDiagnosticDecision.BLOCKED -> DiagnosticDecision.BLOCKED
                        AdBlockDiagnosticDecision.PASSTHROUGH -> DiagnosticDecision.PASSTHROUGH
                        AdBlockDiagnosticDecision.REWRITTEN -> DiagnosticDecision.REWRITTEN
                        AdBlockDiagnosticDecision.ALLOWED -> DiagnosticDecision.ALLOWED
                    },
                    decisionSource = event.provenance.source.name,
                    matchedRule = event.provenance.matchedRuleDomain.takeIf { it.isNotBlank() },
                    ruleListIdentity = event.filterListName.takeIf { it.isNotBlank() },
                    provenance = event.provenance,
                    enforcementOutcome = if (event.decision == com.aistudio.netgate.data.model.AdBlockDiagnosticDecision.BLOCKED) {
                        when (event.enforcementOutcome) {
                            com.aistudio.netgate.data.model.EnforcementOutcome.DECISION_ONLY -> DiagnosticEnforcementOutcome.BLOCK_DECISION_MADE
                            com.aistudio.netgate.data.model.EnforcementOutcome.WRITE_ACCEPTED -> DiagnosticEnforcementOutcome.ENFORCEMENT_ATTEMPTED
                            com.aistudio.netgate.data.model.EnforcementOutcome.WRITE_FAILED -> DiagnosticEnforcementOutcome.OUTCOME_UNAVAILABLE
                            com.aistudio.netgate.data.model.EnforcementOutcome.NOT_APPLICABLE -> DiagnosticEnforcementOutcome.RULE_MATCHED
                        }
                    } else {
                        DiagnosticEnforcementOutcome.RULE_MATCHED
                    }
                )
            }

    override fun status(): DiagnosticSourceStatus =
        DiagnosticSourceStatus(
            source = DiagnosticEvidenceSource.ADBLOCK,
            configured = true,
            active = true,
            operational = true,
            observing = true,
            enforcing = true
        )
}