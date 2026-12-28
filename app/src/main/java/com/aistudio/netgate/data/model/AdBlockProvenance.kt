package com.aistudio.netgate.data.model

/**
 * Kind of rule that produced an AdBlock decision.
 *
 * [sourceListId] and [sourceListTitle] on [AdBlockProvenance] are only filled for
 * [AdRuleSource.FILTER_LIST]. Core, URL/path, YouTube and custom rules use this kind and
 * [AdBlockProvenance.ruleIdentifier] instead.
 */
enum class AdRuleSource {
    BUILTIN_CORE,
    FILTER_LIST,
    CUSTOM_RULE,
    URL_PATH,
    YOUTUBE_RULE,
    UNKNOWN
}

/**
 * Metadata only. It describes where a blocked rule came from and never changes enforcement.
 * Unknown data stays explicit: use [UNKNOWN] or leave a field empty instead of guessing.
 */
data class AdBlockProvenance(
    val source: AdRuleSource = AdRuleSource.UNKNOWN,
    val sourceListId: String = "",
    val sourceListTitle: String = "",
    val matchedRuleDomain: String = "",
    val ruleIdentifier: String = "",
    val ruleScope: RuleScope = RuleScope.UNKNOWN,
    val adultContent: Boolean = false,
    val isAdultContent: Boolean = false
) {
    val adult: Boolean get() = adultContent || isAdultContent
    val adultFilter: Boolean get() = adult
    // Compatibility aliases for callers that use different property names.
    val scope: RuleScope get() = ruleScope
    val customRuleScope: RuleScope get() = ruleScope

    /**
     * Scope of the rule that produced a decision.
     *
     * This is explicit evidence captured at the policy decision point. It is not inferred later
     * from app attribution, package names, matched domains, or diagnostic event fields.
     */
    enum class RuleScope {
        GLOBAL,
        APP_SPECIFIC,
        NOT_APPLICABLE,
        UNKNOWN
    }

    companion object {
        val UNKNOWN = AdBlockProvenance()
    }
}

// Top-level compatibility alias for callers that import the scope directly.
typealias RuleScope = AdBlockProvenance.RuleScope

// Compatibility aliases for callers that use different names.
typealias AdRuleScope = RuleScope
typealias AdBlockRuleScope = RuleScope
typealias CustomRuleScope = RuleScope