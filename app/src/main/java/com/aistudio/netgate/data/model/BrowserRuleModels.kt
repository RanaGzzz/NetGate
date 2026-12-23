package com.aistudio.netgate.data.model

/**
 * Browser integration targets supported by the shared rule architecture.
 */
enum class BrowserTarget {
    SAMSUNG_INTERNET,
    FIREFOX_ANDROID
}

/**
 * Normalized rule action. ALLOW is used for exceptions and essential services.
 */
enum class BrowserRuleAction {
    ALLOW,
    BLOCK
}

/**
 * Normalized rule types that NetGate can express today.
 */
enum class BrowserRuleType {
    DOMAIN,
    DOMAIN_EXCEPTION,
    URL_PATH,
    URL_PATH_EXCEPTION,
    YOUTUBE_DOMAIN,
    YOUTUBE_PATH,
    ESSENTIAL_ALLOW
}

/**
 * Resource type condition. ANY means no resource-type restriction.
 */
enum class BrowserResourceType {
    ANY,
    DOCUMENT,
    SCRIPT,
    STYLESHEET,
    IMAGE,
    FONT,
    MEDIA,
    XML_HTTP_REQUEST,
    WEBSOCKET,
    OTHER
}

/**
 * Versioned shared rule contract.
 *
 * This is a normalized description of an existing NetGate rule. It does not
 * change VPN enforcement and does not broaden the original rule.
 */
data class SharedBrowserRule(
    val schemaVersion: Int = SCHEMA_VERSION,
    val id: String = "",
    val sourceListId: String = "",
    val sourceListTitle: String = "",
    val type: BrowserRuleType,
    val action: BrowserRuleAction = BrowserRuleAction.BLOCK,
    val host: String = "",
    val urlPathFragment: String = "",
    val resourceTypes: Set<BrowserResourceType> = setOf(BrowserResourceType.ANY),
    val essential: Boolean = false,
    val provenance: AdBlockProvenance = AdBlockProvenance.UNKNOWN
) {
    companion object {
        const val SCHEMA_VERSION = 1
    }
}

/**
 * Versioned set of shared browser rules.
 */
data class SharedBrowserRuleSet(
    val schemaVersion: Int = SharedBrowserRule.SCHEMA_VERSION,
    val version: String,
    val rules: List<SharedBrowserRule> = emptyList(),
    val generatedAtMs: Long = System.currentTimeMillis()
)

/**
 * One compiled rule for a specific browser target.
 */
data class CompiledBrowserRule(
    val id: String,
    val target: BrowserTarget,
    val schemaVersion: Int = SharedBrowserRule.SCHEMA_VERSION,
    val syntax: String,
    val rule: String,
    val provenance: AdBlockProvenance = AdBlockProvenance.UNKNOWN,
    val unsupportedReason: String = ""
)

/**
 * A rule that could not be represented for a target.
 */
data class BrowserRuleCompilationIssue(
    val ruleId: String,
    val target: BrowserTarget,
    val reason: String
)

/**
 * Result of compiling shared rules for one target.
 */
data class BrowserRuleCompilationResult(
    val target: BrowserTarget,
    val schemaVersion: Int = SharedBrowserRule.SCHEMA_VERSION,
    val rules: List<CompiledBrowserRule> = emptyList(),
    val unsupported: List<BrowserRuleCompilationIssue> = emptyList(),
    val limitations: List<String> = emptyList()
)

/**
 * Browser capabilities reported by an adapter.
 */
data class BrowserCapabilities(
    val target: BrowserTarget,
    val supportsDomainRules: Boolean = false,
    val supportsExceptionRules: Boolean = false,
    val supportsUrlPathRules: Boolean = false,
    val supportsResourceTypeRules: Boolean = false,
    val supportsCosmeticRules: Boolean = false,
    val maxRules: Int = 0
)

/**
 * Result of applying a compiled rule set.
 */
data class BrowserRuleUpdateResult(
    val target: BrowserTarget,
    val appliedVersion: String,
    val ruleCount: Int,
    val success: Boolean,
    val message: String = ""
)

/**
 * Compatibility alias for callers that use browser-rule naming.
 */
typealias BrowserRule = SharedBrowserRule