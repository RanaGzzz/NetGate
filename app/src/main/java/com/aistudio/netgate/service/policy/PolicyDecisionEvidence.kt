package com.aistudio.netgate.service.policy

import com.aistudio.netgate.data.model.RuleScope

/**
 * Metadata only. Describes which policy stage produced a decision and every matched exception or
 * explicit allow rule, in evaluation order. It never changes enforcement or precedence.
 *
 * Missing evidence stays null or empty instead of being inferred from reason text or category.
 * The [exceptions] list is an immutable snapshot owned by this value: mutating the list passed to
 * the constructor later does not change this value, and a [MutableList] cast cannot change it.
 */
class PolicyDecisionEvidence(
    val stage: PolicyStage? = null,
    exceptions: List<PolicyExceptionEvidence> = emptyList()
) {
    val exceptions: List<PolicyExceptionEvidence> = when (exceptions.size) {
        0 -> emptyList()
        1 -> java.util.Collections.singletonList(exceptions[0])
        else -> java.util.Collections.unmodifiableList(java.util.ArrayList(exceptions))
    }

    operator fun component1(): PolicyStage? = stage
    operator fun component2(): List<PolicyExceptionEvidence> = exceptions

    fun copy(
        stage: PolicyStage? = this.stage,
        exceptions: List<PolicyExceptionEvidence> = this.exceptions
    ): PolicyDecisionEvidence = PolicyDecisionEvidence(stage = stage, exceptions = exceptions)

    override fun equals(other: Any?): Boolean =
        other is PolicyDecisionEvidence &&
            stage == other.stage &&
            exceptions == other.exceptions

    override fun hashCode(): Int =
        31 * (stage?.hashCode() ?: 0) + exceptions.hashCode()

    override fun toString(): String =
        "PolicyDecisionEvidence(stage=$stage, exceptions=$exceptions)"
}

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
    val matchedRuleDomain: String? = null,
    val ruleScope: RuleScope = RuleScope.UNKNOWN
)
