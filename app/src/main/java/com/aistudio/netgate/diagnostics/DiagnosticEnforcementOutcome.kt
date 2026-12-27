package com.aistudio.netgate.diagnostics

/**
 * Enforcement outcome. A rule match or BLOCK decision is never proof of
 * enforcement. Only ENFORCEMENT_CONFIRMED means the action was observed.
 */
enum class DiagnosticEnforcementOutcome {
    RULE_MATCHED,
    BLOCK_DECISION_MADE,
    ENFORCEMENT_ATTEMPTED,
    ENFORCEMENT_CONFIRMED,
    ENFORCEMENT_FAILED,
    OUTCOME_UNAVAILABLE
}