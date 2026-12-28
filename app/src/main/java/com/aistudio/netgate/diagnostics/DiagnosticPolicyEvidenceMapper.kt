package com.aistudio.netgate.diagnostics

import com.aistudio.netgate.data.model.RuleScope
import com.aistudio.netgate.service.policy.PolicyDecisionEvidence
import com.aistudio.netgate.service.policy.PolicyStage

/**
 * Maps explicit policy decision evidence to fixed diagnostic identifiers.
 * It never infers a stage or exception from reason strings, categories, or provenance.
 */
object DiagnosticPolicyEvidenceMapper {

    fun precedenceId(stage: PolicyStage?): String? = when (stage) {
        null -> null
        PolicyStage.HOTSPOT_CLIENT_CONTROL -> "POLICY_STAGE_HOTSPOT_CLIENT_CONTROL"
        PolicyStage.HOTSPOT_DIRECT_RELAY -> "POLICY_STAGE_HOTSPOT_DIRECT_RELAY"
        PolicyStage.APP_FIREWALL -> "POLICY_STAGE_APP_FIREWALL"
        PolicyStage.DOH_BYPASS_CANARY -> "POLICY_STAGE_DOH_BYPASS_CANARY"
        PolicyStage.WEBSITE_RULE -> "POLICY_STAGE_WEBSITE_RULE"
        PolicyStage.ESSENTIAL_PASSTHROUGH -> "POLICY_STAGE_ESSENTIAL_PASSTHROUGH"
        PolicyStage.YOUTUBE_AD -> "POLICY_STAGE_YOUTUBE_AD"
        PolicyStage.AD_TRACKER -> "POLICY_STAGE_AD_TRACKER"
        PolicyStage.ADULT_CONTENT -> "POLICY_STAGE_ADULT_CONTENT"
        PolicyStage.DEFAULT_ALLOW -> "POLICY_STAGE_DEFAULT_ALLOW"
    }

    fun exceptions(evidence: PolicyDecisionEvidence?): List<DiagnosticExceptionEvidence> =
        evidence?.exceptions
            ?.map { exception ->
                DiagnosticExceptionEvidence(
                    kind = exception.kind,
                    matchedRuleDomain = exception.matchedRuleDomain?.takeIf { it.isNotBlank() },
                    ruleScope = exception.ruleScope
                )
            }
            ?: emptyList()
}
