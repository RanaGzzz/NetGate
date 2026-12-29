package com.aistudio.netgate.service.policy

import com.aistudio.netgate.data.model.AdBlockProvenance
import com.aistudio.netgate.data.model.RuleScope
import com.aistudio.netgate.data.model.AdBlockReason
import com.aistudio.netgate.data.model.AdRuleSource
import com.aistudio.netgate.data.model.AdultContentFilterMode
import com.aistudio.netgate.data.model.WebsiteFilterMode
import com.aistudio.netgate.data.model.YouTubeRestrictedMode
import com.aistudio.netgate.service.AdAllowEvidence
import com.aistudio.netgate.service.AdBlockFilterEngine
import com.aistudio.netgate.service.DnsPacketFilter

/**
 * Centralized, thread-safe, pure-logic evaluation engine for network traffic policies.
 * Shared by both [com.aistudio.netgate.service.NetGateVpnService] and [com.aistudio.netgate.service.HotspotProxyManager].
 *
 * Implements strict rule precedence, zero-allocation domain checks against immutable [NetworkPolicy]
 * snapshots, and explicit differentiation between device-local firewall and hotspot tethered traffic.
 */
object NetworkPolicyEngine {

    /**
     * Evaluates a domain (and optional URL path/query) against an immutable [NetworkPolicy]
     * within the given [PolicyContext].
     *
     * Precedence Order:
     * 1. Hotspot client IP manual block and data cap evaluation (unconditional hotspot client control)
     * 2. Hotspot Direct Relay bypass check (if Hotspot NetGate filtering is disabled -> Allow)
     * 3. Local firewall UID / package blocking
     * 4. Anti-DoH bypass canary checks (enforced BEFORE whitelist to prevent DoH bypass)
     * 5. Specificity-aware Website Rules (more-specific rules win; BLOCKLIST / WHITELIST_ONLY)
     * 6. Essential OS & service passthrough (FCM, Payment Gateways, Captive Portals)
     * 7. YouTube Ad Blocker (domain + URL path)
     * 8. Ad & Tracker Blocker (hosts/adblock list domains + tracking URL paths)
     * 9. Family Adult-Content Filter (only selected filter lists; existing rules keep precedence)
     * 10. Default Allow (with context-specific reason)
     */
    fun evaluate(
        rawDomain: String,
        context: PolicyContext,
        policy: NetworkPolicy
    ): PolicyDecision {
        AdultContentFilterDiagnosticsHub.updatePolicy(policy.familyPolicy)
        val domain = DomainNormalizer.normalizeHost(rawDomain)
        if (domain.isEmpty()) {
            return PolicyDecision.Allow(reason = "Empty Host")
        }

        // 1. Hotspot Client IP & Quota Evaluation (Enforced even if NetGate content filters are off)
        if (context.isHotspot && !context.clientIp.isNullOrBlank()) {
            val clientBlockReason = evaluateHotspotClientBlock(
                clientIp = context.clientIp,
                bytesSent = context.clientBytesSent,
                bytesReceived = context.clientBytesReceived,
                policy = policy
            )
            if (clientBlockReason != null) {
                val category = if (clientBlockReason.contains("Data Cap", ignoreCase = true)) {
                    PolicyDecision.BlockCategory.HOTSPOT_DATA_CAP
                } else {
                    PolicyDecision.BlockCategory.HOTSPOT_CLIENT_BANNED
                }
                return PolicyDecision.Block(
                    reason = clientBlockReason,
                    isAdBlock = false,
                    category = category,
                    evidence = PolicyDecisionEvidence(stage = PolicyStage.HOTSPOT_CLIENT_CONTROL)
                )
            }
        }

        // 2. Hotspot Direct Relay override (Bypasses DoH canary, website, ad, and SafeSearch filtering when disabled)
        if (context.isHotspot && !policy.hotspotApplyNetGateFilters) {
            return PolicyDecision.Allow(
                reason = "Hotspot Direct Relay",
                evidence = PolicyDecisionEvidence(stage = PolicyStage.HOTSPOT_DIRECT_RELAY)
            )
        }

        // 3. Local Firewall UID / Package Blocking
        if (context.isFirewall && isAppBlocked(policy, context.appUid, context.appPackage)) {
            return PolicyDecision.Block(
                reason = "App Firewall",
                isAdBlock = false,
                category = PolicyDecision.BlockCategory.APP_FIREWALL,
                evidence = PolicyDecisionEvidence(stage = PolicyStage.APP_FIREWALL)
            )
        }

        // 4. Anti-DoH Canary Checks (Enforced before explicit whitelist - Whitelist Security Precedence)
        if (DnsPacketFilter.isInternalBypassCanary(domain)) {
            val reason = if (context.isHotspot) "Hotspot DoH Canary" else "DoH Bypass Canary"
            return PolicyDecision.Block(
                reason = reason,
                isAdBlock = false,
                category = PolicyDecision.BlockCategory.DOH_BYPASS_CANARY,
                evidence = PolicyDecisionEvidence(stage = PolicyStage.DOH_BYPASS_CANARY)
            )
        }

        // 5. Specificity-aware Website Rule Resolution & Filter Mode
        // `domain` is already normalized, so the rule walk does not normalize it again.
        val websiteRule = policy.resolveNormalizedRule(domain)
        val websiteAction = websiteRule?.action
        val isWhitelisted = websiteAction == NetworkPolicy.ResolvedRuleAction.ALLOW
        val websiteAllowEvidence = if (isWhitelisted) {
            PolicyDecisionEvidence(
                stage = PolicyStage.WEBSITE_RULE,
                exceptions = listOf(
                    PolicyExceptionEvidence(
                        kind = PolicyExceptionKind.WEBSITE_ALLOW_RULE,
                        matchedRuleDomain = websiteRule?.matchedDomain?.takeIf { it.isNotBlank() }
                    )
                )
            )
        } else {
            null
        }

        if (!isWhitelisted && policy.websiteFilterMode != WebsiteFilterMode.OFF) {
            val isBlockedByMode = when (policy.websiteFilterMode) {
                WebsiteFilterMode.OFF -> false
                WebsiteFilterMode.BLOCKLIST -> websiteAction == NetworkPolicy.ResolvedRuleAction.BLOCK
                WebsiteFilterMode.WHITELIST_ONLY -> true // Not explicitly whitelisted above
            }

            if (isBlockedByMode) {
                val reason = if (policy.websiteFilterMode == WebsiteFilterMode.WHITELIST_ONLY) {
                    if (context.isHotspot) "Hotspot Whitelist Lockdown" else "Whitelist Lockdown"
                } else {
                    if (context.isHotspot) "Hotspot Website Blocklist" else "Website Blocklist"
                }
                val category = if (policy.websiteFilterMode == WebsiteFilterMode.WHITELIST_ONLY) {
                    PolicyDecision.BlockCategory.WHITELIST_LOCKDOWN
                } else {
                    PolicyDecision.BlockCategory.WEBSITE_BLOCKLIST
                }
                val provenance = if (policy.websiteFilterMode == WebsiteFilterMode.WHITELIST_ONLY) {
                    AdBlockProvenance(
                        source = AdRuleSource.CUSTOM_RULE,
                        ruleIdentifier = "whitelist_lockdown",
                        ruleScope = RuleScope.GLOBAL
                    )
                } else {
                    AdBlockProvenance(
                        source = AdRuleSource.CUSTOM_RULE,
                        matchedRuleDomain = websiteRule?.matchedDomain.orEmpty(),
                        ruleIdentifier = "website_block_rule",
                        ruleScope = RuleScope.GLOBAL
                    )
                }
                return PolicyDecision.Block(
                    reason = reason,
                    isAdBlock = false,
                    category = category,
                    filterListName = "Custom Website Rule",
                    blockReason = AdBlockReason.CUSTOM_RULE,
                    provenance = provenance,
                    evidence = PolicyDecisionEvidence(stage = PolicyStage.WEBSITE_RULE)
                )
            }
        }

        // 7. Essential Passthrough (connectivity checks, payment gateways, push)
        val isPassthrough = policy.isEssentialPassthroughEnabled &&
            policy.adMatcherSnapshot.isEssentialPassthrough(domain)
        if (isPassthrough) {
            val reason = if (context.isHotspot) "Hotspot Passthrough" else "Essential Passthrough"
            val passthroughException = PolicyExceptionEvidence(kind = PolicyExceptionKind.ESSENTIAL_PASSTHROUGH)
            return PolicyDecision.Allow(
                reason = reason,
                isWhitelisted = isWhitelisted,
                isPassthrough = true,
                evidence = if (websiteAllowEvidence != null) {
                    websiteAllowEvidence.copy(
                        exceptions = websiteAllowEvidence.exceptions + passthroughException
                    )
                } else {
                    PolicyDecisionEvidence(
                        stage = PolicyStage.ESSENTIAL_PASSTHROUGH,
                        exceptions = listOf(passthroughException)
                    )
                }
            )
        }

        // 8. YouTube Ad Blocker
        if (!isWhitelisted && policy.isYoutubeAdBlockEnabled) {
            val isYtDomain = AdBlockFilterEngine.isYoutubeAdDomain(domain)
            val isYtPath = AdBlockFilterEngine.isYoutubeAdUrlPath(context.pathAndQuery)
            if (isYtDomain || isYtPath) {
                val reason = if (context.isHotspot) "Hotspot YouTube Ad Block" else "YouTube Ad Blocker"
                val provenance = AdBlockProvenance(
                    source = AdRuleSource.YOUTUBE_RULE,
                    matchedRuleDomain = if (isYtDomain) domain else "",
                    ruleIdentifier = if (isYtDomain) "youtube_domain" else "youtube_path",
                    ruleScope = RuleScope.NOT_APPLICABLE
                )
                return PolicyDecision.Block(
                    reason = reason,
                    isAdBlock = true,
                    category = PolicyDecision.BlockCategory.YOUTUBE_AD,
                    filterListName = "YouTube Ad Blocker",
                    blockReason = AdBlockReason.ADS,
                    provenance = provenance,
                    evidence = PolicyDecisionEvidence(stage = PolicyStage.YOUTUBE_AD)
                )
            }
        }

        // 9. Ad & Tracker Blocker
        val isAdBlockEvaluated = if (context.isHotspot) {
            policy.isAdBlockerEnabled
        } else {
            policy.isAdBlockerEnabled || policy.isHttpsProxyEnabled
        }

        var adLookupLatencyMicros = 0L
        var pendingAllowStage: PolicyStage? = null
        val pendingAllowExceptions = mutableListOf<PolicyExceptionEvidence>()
        if (!isWhitelisted && isAdBlockEvaluated) {
            val adMatch = policy.adMatcherSnapshot.matchBlockedRule(domain, context.appPackage)
            adLookupLatencyMicros = adMatch.latencyMicros
            val isAdDomain = adMatch.isBlocked
            val isAdPath = AdBlockFilterEngine.isAdOrTrackerUrlPath(context.pathAndQuery)
            if (isAdDomain || isAdPath) {
                val reason = when {
                    context.isHotspot -> "Hotspot Ad Blocker"
                    isAdPath -> "HTTPS Ad/Tracker Path"
                    context.protocol == "DNS" -> "Ad & Tracker Filter"
                    else -> "HTTPS Ad/Tracker Domain"
                }
                val listName = if (isAdDomain) {
                    adMatch.filterListTitle.ifBlank { "NetGate Core Ad Shield" }
                } else {
                    "NetGate URL Path Filter"
                }
                val resolvedReason = if (isAdDomain && adMatch.blockReason != AdBlockReason.NONE) {
                    adMatch.blockReason
                } else {
                    AdBlockReason.ADS
                }
                // Domain matches keep the matcher provenance. A path-only match is marked as a
                // URL/path rule; when both match, the domain rule wins and stays deterministic.
                val provenance = if (isAdDomain) {
                    adMatch.provenance
                } else {
                    AdBlockProvenance(
                        source = AdRuleSource.URL_PATH,
                        ruleIdentifier = "ad_tracker_url_path",
                        ruleScope = RuleScope.NOT_APPLICABLE
                    )
                }
                return PolicyDecision.Block(
                    reason = reason,
                    isAdBlock = true,
                    category = PolicyDecision.BlockCategory.AD_TRACKER,
                    filterListName = listName,
                    blockReason = resolvedReason,
                    lookupLatencyMicros = adLookupLatencyMicros,
                    provenance = provenance,
                    evidence = PolicyDecisionEvidence(stage = PolicyStage.AD_TRACKER)
                )
            }
            val adException = when (adMatch.allowEvidence) {
                AdAllowEvidence.FILTER_EXCEPTION -> PolicyExceptionEvidence(
                    kind = PolicyExceptionKind.AD_FILTER_EXCEPTION,
                    matchedRuleDomain = adMatch.allowMatchedDomain.takeIf { it.isNotBlank() }
                )
                AdAllowEvidence.CUSTOM_ALLOW_RULE -> PolicyExceptionEvidence(
                    kind = PolicyExceptionKind.CUSTOM_ALLOW_RULE,
                    matchedRuleDomain = adMatch.allowMatchedDomain.takeIf { it.isNotBlank() },
                    ruleScope = adMatch.allowRuleScope
                )
                else -> null
            }
            if (adException != null) {
                pendingAllowStage = PolicyStage.AD_TRACKER
                pendingAllowExceptions.add(adException)
            }
        }

        // 10. Family Adult-Content Filter
        // Runs after existing website, firewall, YouTube, and Ad/Tracker rules so Group 5
        // precedence and provenance stay unchanged. It only adds a block on an allowed path.
        if (!isWhitelisted) {
            val adultResult = AdultContentFilterEvaluator.evaluate(domain, context, policy)
            recordAdultFilterDiagnostics(adultResult, context)
            adultResult.blockDecision?.let {
                return it.copy(
                    evidence = PolicyDecisionEvidence(
                        stage = PolicyStage.ADULT_CONTENT,
                        exceptions = pendingAllowExceptions.toList()
                    )
                )
            }
            if (adultResult.outcome == AdultFilterOutcome.EXCEPTION_ALLOWED) {
                pendingAllowStage = PolicyStage.ADULT_CONTENT
                pendingAllowExceptions.add(
                    PolicyExceptionEvidence(
                        kind = PolicyExceptionKind.ADULT_CONTENT_EXCEPTION,
                        matchedRuleDomain = adultResult.matchedExceptionDomain.takeIf { it.isNotBlank() }
                    )
                )
            }
        }

        // 11. Default Allow
        val defaultReason = if (context.isHotspot) {
            "Hotspot Proxy Allowed"
        } else {
            policy.allowReason
        }

        return PolicyDecision.Allow(
            reason = defaultReason,
            isWhitelisted = isWhitelisted,
            isPassthrough = false,
            lookupLatencyMicros = adLookupLatencyMicros,
            evidence = websiteAllowEvidence ?: if (pendingAllowExceptions.isNotEmpty()) {
                PolicyDecisionEvidence(
                    stage = pendingAllowStage,
                    exceptions = pendingAllowExceptions.toList()
                )
            } else {
                PolicyDecisionEvidence(stage = PolicyStage.DEFAULT_ALLOW)
            }
        )
    }

    private fun recordAdultFilterDiagnostics(
        result: AdultContentFilterResult,
        context: PolicyContext
    ) {
        if (result.outcome == AdultFilterOutcome.DISABLED) return
        val path = context.protocol
        fun record(
            state: AdultFilterDiagnosticState,
            reason: String,
            matcherAvailable: Boolean,
            ruleMatched: Boolean = false,
            blockEnforced: Boolean = false,
            includeMatch: Boolean = false
        ) {
            AdultContentFilterDiagnosticsHub.record(
                profileId = result.profileId,
                mode = AdultContentFilterMode.FILTER,
                selectedListIds = result.selectedListIds,
                sourceHostname = result.sourceHostname,
                state = state,
                reason = reason,
                path = path,
                matchedRuleDomain = if (includeMatch) result.matchedRuleDomain else "",
                sourceListId = if (includeMatch) result.sourceListId else "",
                sourceListTitle = if (includeMatch) result.sourceListTitle else "",
                provenanceSource = if (includeMatch) result.provenance.source else null,
                matcherAvailable = matcherAvailable,
                ruleMatched = ruleMatched,
                blockEnforced = blockEnforced
            )
        }
        when (result.outcome) {
            AdultFilterOutcome.DISABLED -> Unit
            AdultFilterOutcome.EXCEPTION_ALLOWED -> {
                record(
                    AdultFilterDiagnosticState.POLICY_ENABLED,
                    "Adult filtering enabled for ${result.profileId}",
                    matcherAvailable = false
                )
                record(AdultFilterDiagnosticState.EXCEPTION_ALLOWED, result.reason, matcherAvailable = false)
            }
            AdultFilterOutcome.MATCHER_UNAVAILABLE -> {
                record(
                    AdultFilterDiagnosticState.POLICY_ENABLED,
                    "Adult filtering enabled for ${result.profileId}",
                    matcherAvailable = false
                )
                record(AdultFilterDiagnosticState.MATCHER_UNAVAILABLE, result.reason, matcherAvailable = false)
            }
            AdultFilterOutcome.LIST_EVIDENCE_UNAVAILABLE -> {
                record(
                    AdultFilterDiagnosticState.POLICY_ENABLED,
                    "Adult filtering enabled for ${result.profileId}",
                    matcherAvailable = false
                )
                record(AdultFilterDiagnosticState.MATCHER_AVAILABLE, "Filter-list matcher is available", matcherAvailable = true)
                record(AdultFilterDiagnosticState.LIST_EVIDENCE_UNAVAILABLE, result.reason, matcherAvailable = true)
            }
            AdultFilterOutcome.BLOCK -> {
                record(
                    AdultFilterDiagnosticState.POLICY_ENABLED,
                    "Adult filtering enabled for ${result.profileId}",
                    matcherAvailable = false
                )
                record(AdultFilterDiagnosticState.MATCHER_AVAILABLE, "Filter-list matcher is available", matcherAvailable = true)
                record(
                    AdultFilterDiagnosticState.RULE_MATCHED,
                    result.reason,
                    matcherAvailable = true,
                    ruleMatched = true,
                    includeMatch = true
                )
                record(
                    AdultFilterDiagnosticState.BLOCK_ENFORCED,
                    "Adult-content block returned by policy pipeline",
                    matcherAvailable = true,
                    ruleMatched = true,
                    blockEnforced = true,
                    includeMatch = true
                )
            }
            AdultFilterOutcome.NO_RULE_MATCH,
            AdultFilterOutcome.RULE_NOT_SELECTED -> Unit
        }
    }

    /**
     * Per-app firewall decision: true when [appUid] or any package in [appPackages] is on the
     * snapshot's blocked sets.
     *
     * This is the one place the per-app rule is evaluated; the DNS/TUN path reaches it through
     * [evaluate] and the local proxy asks it directly for an accepted socket's owner, so the two
     * paths can never disagree about which apps the firewall blocks.
     */
    fun isAppBlocked(policy: NetworkPolicy, appUid: Int?, appPackages: Collection<String>): Boolean {
        if (appUid != null && appUid in policy.blockedUids) return true
        return appPackages.any { it in policy.blockedPackages }
    }

    /** [isAppBlocked] for callers that hold a single package name. */
    fun isAppBlocked(policy: NetworkPolicy, appUid: Int?, appPackage: String?): Boolean =
        isAppBlocked(policy, appUid, listOfNotNull(appPackage))

    sealed interface SafeRewriteEvaluation {
        data class Selected(
            val result: com.aistudio.netgate.service.SafeRewriteResult
        ) : SafeRewriteEvaluation

        data class Skipped(
            val resolution: FamilyRewriteResolution.NoRewrite
        ) : SafeRewriteEvaluation

        data object None : SafeRewriteEvaluation
    }

    /**
     * Evaluates SafeSearch or YouTube restricted mode alias selection for [rawHost].
     *
     * When the policy has a resolved family policy, only verified mappings from that policy are
     * used. Otherwise the legacy preference flags keep the previous behavior.
     */
    fun evaluateSafeRewrite(
        rawHost: String,
        context: PolicyContext,
        policy: NetworkPolicy,
        isWhitelisted: Boolean? = null,
        isPassthrough: Boolean? = null
    ): SafeRewriteEvaluation {
        if (context.isHotspot && !policy.hotspotApplyNetGateFilters) {
            return SafeRewriteEvaluation.None
        }
        val clean = DomainNormalizer.normalizeHost(rawHost)
        if (clean.isEmpty()) return SafeRewriteEvaluation.None
        val whitelisted = isWhitelisted ?: policy.isExplicitlyWhitelistedNormalized(clean)
        val passthrough = isPassthrough ?: (
            policy.isEssentialPassthroughEnabled &&
                policy.adMatcherSnapshot.isEssentialPassthrough(clean)
            )
        val familyPolicy = policy.familyPolicy
        if (familyPolicy != null) {
            return when (val resolution = FamilySafeRewriteResolver.resolve(
                rawHost = clean,
                familyPolicy = familyPolicy,
                isWhitelisted = whitelisted,
                essentialPassthrough = passthrough
            )) {
                is FamilyRewriteResolution.Rewrite -> {
                    val match = resolution.match
                    SafeRewriteEvaluation.Selected(
                        com.aistudio.netgate.service.SafeRewriteResult(
                            aliasDomain = match.aliasDomain,
                            label = match.label,
                            providerId = match.providerId,
                            providerName = match.providerName,
                            selectedMode = match.selectedMode,
                            sourceHostname = match.sourceHostname,
                            decisionReason = match.decisionReason
                        )
                    )
                }
                is FamilyRewriteResolution.NoRewrite -> SafeRewriteEvaluation.Skipped(resolution)
                FamilyRewriteResolution.None -> SafeRewriteEvaluation.None
            }
        }
        if (whitelisted || passthrough) return SafeRewriteEvaluation.None
        // With both modes off no alias can apply.
        if (!policy.isSafeSearchEnabled && policy.youtubeRestrictedMode == YouTubeRestrictedMode.OFF) {
            return SafeRewriteEvaluation.None
        }
        val legacy = DnsPacketFilter.resolveSafeSearchAlias(
            domain = clean,
            safeSearchEnabled = policy.isSafeSearchEnabled,
            youtubeRestrictedMode = policy.youtubeRestrictedMode
        ) ?: return SafeRewriteEvaluation.None
        return SafeRewriteEvaluation.Selected(legacy)
    }

    /**
     * Resolves SafeSearch or YouTube restricted mode alias for [rawHost] if configured.
     * Returns the [com.aistudio.netgate.service.SafeRewriteResult] metadata or null if no alias applies or host is whitelisted.
     *
     * [isWhitelisted] lets a caller that already evaluated the same host and policy reuse that
     * answer instead of walking the website rules a second time; null computes it here.
     */
    fun resolveSafeSearchRewrite(
        rawHost: String,
        context: PolicyContext,
        policy: NetworkPolicy,
        isWhitelisted: Boolean? = null,
        isPassthrough: Boolean? = null
    ): com.aistudio.netgate.service.SafeRewriteResult? {
        return (evaluateSafeRewrite(rawHost, context, policy, isWhitelisted, isPassthrough) as?
            SafeRewriteEvaluation.Selected)?.result
    }

    /**
     * Resolves SafeSearch or YouTube restricted mode alias for [rawHost] if configured.
     * Returns rewritten hostname or original [rawHost] if no alias applies.
     */
    fun resolveTargetHost(
        rawHost: String,
        context: PolicyContext,
        policy: NetworkPolicy
    ): String {
        return resolveSafeSearchRewrite(rawHost, context, policy)?.aliasDomain ?: rawHost
    }

    /**
     * Evaluates hotspot client IP against manual blocklist and data cap quotas.
     */
    fun evaluateHotspotClientBlock(
        clientIp: String,
        bytesSent: Long,
        bytesReceived: Long,
        policy: NetworkPolicy
    ): String? {
        val cleanIp = clientIp.trim()
        if (cleanIp in policy.hotspotBlockedClientIps) {
            return "Blocked by NetGate Hotspot Firewall"
        }
        val cap = policy.hotspotClientCaps[cleanIp] ?: 0L
        if (cap > 0L && (bytesSent + bytesReceived) >= cap) {
            return "Hotspot Data Cap Reached"
        }
        return null
    }
}
