package com.aistudio.netgate.diagnostics

import com.aistudio.netgate.data.model.RuleScope
import com.aistudio.netgate.service.policy.PolicyExceptionKind

/**
 * Immutable projection of one matched policy exception or explicit allow rule.
 *
 * Kind and matched domain stay together. [matchedRuleDomain] is null when the policy
 * evaluation point did not compute a matched domain. It is never inferred.
 */
data class DiagnosticExceptionEvidence(
    val kind: PolicyExceptionKind,
    val matchedRuleDomain: String? = null,
    val ruleScope: RuleScope = RuleScope.UNKNOWN
)
