package com.aistudio.netgate.diagnostics

import com.aistudio.netgate.data.model.AdBlockDiagnosticDecision
import com.aistudio.netgate.data.model.AdBlockDiagnosticOrigin
import com.aistudio.netgate.service.AdBlockDiagnosticsHub

class DnsDiagnosticSourceAdapter : DiagnosticSourceAdapter {
    override val source: DiagnosticEvidenceSource = DiagnosticEvidenceSource.DNS

    override fun collect(): List<DiagnosticEvidenceEvent> =
        AdBlockDiagnosticsHub.snapshot()
            .filter { it.origin == AdBlockDiagnosticOrigin.DNS }
            .map { event ->
                DiagnosticEvidenceEvent(
                    id = event.id,
                    timestampMs = event.timestampMs,
                    source = DiagnosticEvidenceSource.DNS,
                    category = com.aistudio.netgate.data.model.DiagnosticEvidenceClassifier.categoryFor(event),
                    domain = event.domain.takeIf { it.isNotBlank() },
                    appAttribution = event.appAttribution,
                    adultContent = event.provenance?.adult == true,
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
                    enforcementOutcome = DiagnosticEnforcementMapper.map(
                        outcome = event.enforcementOutcome,
                        blocked = event.decision == AdBlockDiagnosticDecision.BLOCKED
                    ),
                    precedence = DiagnosticPolicyEvidenceMapper.precedenceId(event.evidence?.stage),
                    exceptions = DiagnosticPolicyEvidenceMapper.exceptions(event.evidence)
                )
            }

    override fun status(): DiagnosticSourceStatus =
        DiagnosticSourceStatus(
            source = DiagnosticEvidenceSource.DNS,
            configured = true,
            active = true,
            operational = true,
            observing = true,
            enforcing = true
        )
}
