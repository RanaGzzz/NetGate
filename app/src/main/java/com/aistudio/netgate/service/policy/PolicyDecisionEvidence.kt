package com.aistudio.netgate.service.policy

/**
 * Metadata only. Describes which policy stage produced a decision and every matched exception or
 * explicit allow rule, in evaluation order. It never changes enforcement or precedence.
 *
 * Missing evidence stays null or empty instead of being inferred from reason text or category.
 */
data class PolicyDecisionEvidence(
    val stage: PolicyStage? = null,
    val exceptions: List<PolicyExceptionEvidence> = emptyList()
)

/** Fixed policy stages in evaluation order. These are typed identifiers, not display strings. */
enum class PolicyStage {
    HOTSPOT_CLIENT_CONTROL,
    HOTSPOT_DIRECT_RELAY,
    APP_FIREWALL,
    DOH_BYPASS_CANARY,
    WEBSITE_RULE,
    ESSENTIAL_PASSTHROUGH,
    YOUTUBE_AD,
    AD_TRACKER,
    ADULT_CONTENT,
    DEFAULT_ALLOW
}

/** Fixed kinds of matched exception or explicit allow rule. */
enum class PolicyExceptionKind {
    WEBSITE_ALLOW_RULE,
    AD_FILTER_EXCEPTION,
    CUSTOM_ALLOW_RULE,
    ADULT_CONTENT_EXCEPTION,
    ESSENTIAL_PASSTHROUGH
}

/**
 * One matched exception or explicit allow rule. Kind and matched domain stay together.
 * [matchedRuleDomain] is filled only when the evaluation point already computed that
 * rule/exception domain; otherwise it stays null.
 */
data class PolicyExceptionEvidence(
    val kind: PolicyExceptionKind,
    val matchedRuleDomain: String? = null
)
