package com.aistudio.netgate.service.policy

import com.aistudio.netgate.data.local.WebsiteRuleEntity
import com.aistudio.netgate.data.local.WebsiteRuleType
import com.aistudio.netgate.data.model.FirewallPreferencesState
import com.aistudio.netgate.data.model.ResolvedFamilyPolicy
import com.aistudio.netgate.data.model.WebsiteFilterMode
import com.aistudio.netgate.data.model.YouTubeRestrictedMode
import com.aistudio.netgate.service.AdBlockMatcherSnapshot

/**
 * Immutable snapshot of all active filtering rules, preferences, and lists.
 * Allows packet processing loops and proxy servers to perform lock-free, zero-allocation,
 * zero-database evaluations.
 */
data class NetworkPolicy(
    val websiteFilterMode: WebsiteFilterMode = WebsiteFilterMode.OFF,
    val whitelistedDomains: Set<String> = emptySet(),
    val blockedDomains: Set<String> = emptySet(),
    val rawWebsiteRules: List<WebsiteRuleEntity> = emptyList(),
    val adMatcherSnapshot: AdBlockMatcherSnapshot = AdBlockMatcherSnapshot.EMPTY,
    val isAdBlockerEnabled: Boolean = false,
    val isEssentialPassthroughEnabled: Boolean = true,
    val isYoutubeAdBlockEnabled: Boolean = false,
    val isSafeSearchEnabled: Boolean = false,
    val youtubeRestrictedMode: YouTubeRestrictedMode = YouTubeRestrictedMode.OFF,
    val isHttpsProxyEnabled: Boolean = false,
    val sniProxyPresetTitle: String = "Direct",
    val hotspotApplyNetGateFilters: Boolean = true,
    val hotspotBlockedClientIps: Set<String> = emptySet(),
    val hotspotClientCaps: Map<String, Long> = emptyMap(),
    val blockedUids: Set<Int> = emptySet(),
    val blockedPackages: Set<String> = emptySet(),
    /** Resolved family policy for the active profile. Null keeps legacy preference behavior. */
    val familyPolicy: ResolvedFamilyPolicy? = null
) {

    enum class ResolvedRuleAction {
        ALLOW,
        BLOCK
    }

    /** Action plus the exact website rule domain that produced it. */
    data class WebsiteRuleMatch(
        val action: ResolvedRuleAction,
        val matchedDomain: String
    )

    /**
     * Default allow reason for device traffic. Precomputed because it is returned for most
     * requests and building it per request allocated a fresh string.
     */
    val allowReason: String = "SNI Proxy ($sniProxyPresetTitle)"

    private val hasWebsiteRules: Boolean
        get() = whitelistedDomains.isNotEmpty() || blockedDomains.isNotEmpty()

    private val hasValidBlockedWebsiteRule: Boolean =
        blockedDomains.any { DomainNormalizer.normalize(it) != null }

    /**
     * Website-rule answers for hosts already looked up against this snapshot.
     *
     * This can never serve a stale decision: the rule sets are immutable constructor state, every
     * rule or preference change publishes a brand new [NetworkPolicy] (`fromPreferencesAndRules`,
     * `copy`) whose memo starts empty, and the cache is keyed by the exact normalized host. It only
     * spares the second walk a connection performs (policy decision, then SafeSearch target).
     * Bounded and cleared on overflow, so a burst of distinct hosts cannot grow it without limit.
     */
    private val ruleActionMemo = java.util.concurrent.ConcurrentHashMap<String, Any>(MEMO_INITIAL_CAPACITY)

    private object NoRule

    /**
     * Resolves the most-specific enabled website rule matching [domain] by walking from exact host
     * up through parent domains.
     *
     * Security precedence:
     * - A more-specific [WebsiteRuleType.BLOCK] (e.g. `malware.example.com`) overrides a broader
     *   parent [WebsiteRuleType.ALLOW] (`example.com`).
     * - A more-specific [WebsiteRuleType.ALLOW] (e.g. `music.youtube.com`) overrides a broader
     *   parent [WebsiteRuleType.BLOCK] (`youtube.com`).
     * - On an exact same-domain tie, [WebsiteRuleType.ALLOW] wins.
     */
    fun resolveWebsiteRuleAction(domain: String): ResolvedRuleAction? {
        if (!hasWebsiteRules) return null
        return resolveNormalizedAction(DomainNormalizer.normalizeHost(domain))
    }

    /**
     * Same as [resolveWebsiteRuleAction] for a host that is already normalized, so callers that
     * hold a canonical name do not pay for a second normalization.
     *
     * Walks parent domains by index instead of materializing a [Sequence], and returns before
     * touching the sets when the policy carries no website rules at all.
     */
    fun resolveNormalizedAction(cleanDomain: String): ResolvedRuleAction? =
        resolveNormalizedRule(cleanDomain)?.action

    /**
     * Same walk as [resolveNormalizedAction], and also returns the rule domain that matched.
     * Precedence is unchanged: more-specific rule wins, and on a same-domain tie ALLOW wins.
     */
    fun resolveNormalizedRule(cleanDomain: String): WebsiteRuleMatch? {
        if (!hasWebsiteRules) return null
        if (cleanDomain.isEmpty()) return null
        val cached = ruleActionMemo[cleanDomain]
        if (cached != null) return cached as? WebsiteRuleMatch
        val resolved = walkNormalizedRule(cleanDomain)
        if (ruleActionMemo.size >= MAX_MEMO_ENTRIES) ruleActionMemo.clear()
        ruleActionMemo[cleanDomain] = resolved ?: NoRule
        return resolved
    }

    /**
     * True when website policy alone requires direct TLS SNI inspection.
     * WHITELIST_ONLY always applies; BLOCKLIST applies only with a valid enabled BLOCK rule.
     */
    internal fun requiresWebsiteSniInspection(): Boolean = when (websiteFilterMode) {
        WebsiteFilterMode.WHITELIST_ONLY -> true
        WebsiteFilterMode.BLOCKLIST -> hasValidBlockedWebsiteRule
        WebsiteFilterMode.OFF -> false
    }

    private fun walkNormalizedRule(cleanDomain: String): WebsiteRuleMatch? {
        val end = cleanDomain.length
        var start = 0
        while (true) {
            val candidate = if (start == 0) cleanDomain else cleanDomain.substring(start, end)
            // A more-specific rule always wins because the walk starts at the full host and only
            // narrows; on the same domain an ALLOW and a BLOCK tie, and ALLOW wins.
            if (candidate in whitelistedDomains) {
                return WebsiteRuleMatch(ResolvedRuleAction.ALLOW, candidate)
            }
            if (candidate in blockedDomains) {
                return WebsiteRuleMatch(ResolvedRuleAction.BLOCK, candidate)
            }
            val dot = cleanDomain.indexOf('.', start)
            if (dot < 0 || dot == end - 1) return null
            start = dot + 1
        }
    }

    /**
     * Checks if [domain] resolves to an explicit website whitelist rule without being
     * overridden by a more-specific block rule.
     */
    fun isExplicitlyWhitelisted(domain: String): Boolean {
        return resolveWebsiteRuleAction(domain) == ResolvedRuleAction.ALLOW
    }

    /** [isExplicitlyWhitelisted] for an already normalized host. */
    fun isExplicitlyWhitelistedNormalized(cleanDomain: String): Boolean {
        return resolveNormalizedAction(cleanDomain) == ResolvedRuleAction.ALLOW
    }

    /**
     * Checks if [domain] resolves to a custom website block rule.
     */
    fun isBlockedByWebsiteRule(domain: String): Boolean {
        return resolveWebsiteRuleAction(domain) == ResolvedRuleAction.BLOCK
    }

    companion object {
        private const val MAX_MEMO_ENTRIES = 128
        // Room for the whole bound at the map's default load factor, so a cleared memo never pays
        // to grow its table again.
        private const val MEMO_INITIAL_CAPACITY = 192

        val EMPTY = NetworkPolicy()

        /**
         * Builds an immutable [NetworkPolicy] from current preferences, Room rules, and AdBlock snapshot.
         */
        fun fromPreferencesAndRules(
            prefs: FirewallPreferencesState,
            websiteRules: List<WebsiteRuleEntity>,
            adMatcher: AdBlockMatcherSnapshot,
            blockedUids: Set<Int> = emptySet(),
            blockedPackages: Set<String> = emptySet(),
            familyPolicy: ResolvedFamilyPolicy? = null,
            nowMillis: Long = System.currentTimeMillis()
        ): NetworkPolicy {
            val whitelist = HashSet<String>()
            val blocklist = HashSet<String>()

            for (rule in websiteRules) {
                if (!rule.isEnabled) continue
                if (rule.expiresAtMillis in 1..nowMillis) continue
                val clean = DomainNormalizer.normalize(rule.domain) ?: DomainNormalizer.normalizeHost(rule.domain)
                if (clean.isEmpty()) continue
                if (rule.ruleType == WebsiteRuleType.ALLOW) {
                    whitelist.add(clean)
                } else if (rule.ruleType == WebsiteRuleType.BLOCK) {
                    blocklist.add(clean)
                }
            }

            return NetworkPolicy(
                websiteFilterMode = prefs.websiteFilterMode,
                whitelistedDomains = whitelist,
                blockedDomains = blocklist,
                rawWebsiteRules = websiteRules,
                adMatcherSnapshot = adMatcher,
                isAdBlockerEnabled = prefs.isAdBlockerEnabled,
                isEssentialPassthroughEnabled = prefs.isEssentialPassthroughEnabled,
                isYoutubeAdBlockEnabled = prefs.isYoutubeAdBlockEnabled,
                isSafeSearchEnabled = prefs.isSafeSearchEnabled,
                youtubeRestrictedMode = prefs.youtubeRestrictedMode,
                isHttpsProxyEnabled = prefs.isHttpsProxyEnabled,
                sniProxyPresetTitle = prefs.sniProxyPreset.title,
                hotspotApplyNetGateFilters = prefs.hotspotApplyNetGateFilters,
                hotspotBlockedClientIps = prefs.hotspotBlockedClientIps,
                hotspotClientCaps = prefs.hotspotClientCaps,
                blockedUids = blockedUids,
                blockedPackages = blockedPackages,
                familyPolicy = familyPolicy
            )
        }
    }
}
