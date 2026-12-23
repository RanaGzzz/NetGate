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
    val ruleIdentifier: String = ""
) {
    companion object {
        val UNKNOWN = AdBlockProvenance()
    }
}
