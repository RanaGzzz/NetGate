package com.aistudio.netgate.diagnostics

import com.aistudio.netgate.data.model.EnforcementOutcome

/**
 * Shared mapping from the source-level [EnforcementOutcome] to the diagnostic
 * [DiagnosticEnforcementOutcome].
 *
 * Behavior is identical to the previous inline mappings in the AdBlock and SNI
 * source adapters. A non-blocked decision always maps to [DiagnosticEnforcementOutcome.RULE_MATCHED].
 */
object DiagnosticEnforcementMapper {
    fun map(outcome: EnforcementOutcome, blocked: Boolean): DiagnosticEnforcementOutcome =
        if (!blocked) {
            DiagnosticEnforcementOutcome.RULE_MATCHED
        } else {
            when (outcome) {
                EnforcementOutcome.DECISION_ONLY -> DiagnosticEnforcementOutcome.BLOCK_DECISION_MADE
                EnforcementOutcome.WRITE_ACCEPTED -> DiagnosticEnforcementOutcome.ENFORCEMENT_ATTEMPTED
                EnforcementOutcome.WRITE_FAILED -> DiagnosticEnforcementOutcome.OUTCOME_UNAVAILABLE
                EnforcementOutcome.NOT_APPLICABLE -> DiagnosticEnforcementOutcome.RULE_MATCHED
            }
        }
}
