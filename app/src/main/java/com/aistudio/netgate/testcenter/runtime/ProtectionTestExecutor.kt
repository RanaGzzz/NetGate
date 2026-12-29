package com.aistudio.netgate.testcenter.runtime

import com.aistudio.netgate.data.local.WebsiteRuleEntity
import com.aistudio.netgate.data.local.WebsiteRuleType
import com.aistudio.netgate.data.model.AdBlockReason
import com.aistudio.netgate.data.model.AdRuleSource
import com.aistudio.netgate.data.model.AdultContentFilterMode
import com.aistudio.netgate.data.model.AdultContentFilteringConfig
import com.aistudio.netgate.data.model.DnsTransportMode
import com.aistudio.netgate.data.model.EnforcementOutcome
import com.aistudio.netgate.data.model.FamilyPolicyDecisionCode
import com.aistudio.netgate.data.model.FamilyPolicyExceptions
import com.aistudio.netgate.data.model.FamilyPolicyOverrides
import com.aistudio.netgate.data.model.FamilyPolicyResolver
import com.aistudio.netgate.data.model.FamilyPolicyValidator
import com.aistudio.netgate.data.model.FamilyProtectionPolicy
import com.aistudio.netgate.data.model.FamilyProviderRegistry
import com.aistudio.netgate.data.model.FirewallPreferencesState
import com.aistudio.netgate.data.model.ResolvedFamilyPolicy
import com.aistudio.netgate.data.model.RuleScope
import com.aistudio.netgate.data.model.SafeSearchMode
import com.aistudio.netgate.data.model.SmartProtectionProfile
import com.aistudio.netgate.data.model.WebsiteFilterMode
import com.aistudio.netgate.data.model.YouTubeRestrictedMode
import com.aistudio.netgate.service.AdBlockMatcherSnapshot
import com.aistudio.netgate.service.AdLookupResult
import com.aistudio.netgate.service.AdRuleMatchMeta
import com.aistudio.netgate.service.AppAttribution
import com.aistudio.netgate.service.AppAttributionResolver
import com.aistudio.netgate.service.AppAttributionType
import com.aistudio.netgate.service.TlsSniInspection
import com.aistudio.netgate.service.TlsSniInspectionStatus
import com.aistudio.netgate.service.TlsSniInspector
import com.aistudio.netgate.service.dns.DnsEngine
import com.aistudio.netgate.service.dns.DnsOutcome
import com.aistudio.netgate.service.dns.DnsPacketParser
import com.aistudio.netgate.service.dns.DnsRecordType
import com.aistudio.netgate.service.dns.DnsResolutionContext
import com.aistudio.netgate.service.dns.DnsSocketPolicy
import com.aistudio.netgate.service.dns.ParsedDnsQuery
import com.aistudio.netgate.service.policy.AdultContentFilterEvaluator
import com.aistudio.netgate.service.policy.AdultContentFilterResult
import com.aistudio.netgate.service.policy.AdultFilterOutcome
import com.aistudio.netgate.service.policy.FamilyRewriteDiagnosticState
import com.aistudio.netgate.service.policy.NetworkPolicy
import com.aistudio.netgate.service.policy.NetworkPolicyEngine
import com.aistudio.netgate.service.policy.NetworkPolicyEngine.SafeRewriteEvaluation
import com.aistudio.netgate.service.policy.PolicyContext
import com.aistudio.netgate.service.policy.PolicyDecision
import com.aistudio.netgate.service.policy.PolicyExceptionKind
import com.aistudio.netgate.service.policy.PolicyStage
import com.aistudio.netgate.ui.FamilyProtectionUiState
import com.aistudio.netgate.ui.ProtectionTestEvidence
import com.aistudio.netgate.ui.ProtectionTestEvidenceType
import com.aistudio.netgate.ui.ProtectionTestResult
import com.aistudio.netgate.ui.ProtectionTestRunState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * In-app runner for the synthetic Protection Test Center checks.
 *
 * It only calls existing production policy engines, DNS parsers, and the TLS SNI inspector
 * with fixed, reserved `.test` inputs and inert packet bytes.
 * It never opens a socket, sends network traffic, persists results, or changes production policy.
 */
object ProtectionTestExecutor {

    const val DOMAIN_BLOCK_MATCH = "synthetic_domain_block_match"
    const val ALLOW_BLOCK_PRECEDENCE = "synthetic_allow_block_precedence"
    const val ESSENTIAL_PASSTHROUGH = "synthetic_essential_passthrough"
    const val FILTER_LIST_MATCH = "synthetic_filter_list_match"
    const val GLOBAL_CUSTOM_RULE = "synthetic_global_custom_rule"
    const val APP_ATTRIBUTION_FAILSAFE = "synthetic_app_attribution_failsafe"
    const val DNS_PARSER = "synthetic_dns_parser"
    const val DNS_BLOCK_POLICY = "synthetic_dns_block_policy"
    const val DNS_QUIC_DOWNGRADE = "synthetic_dns_quic_downgrade"
    const val DNS_FAIL_OPEN = "synthetic_dns_fail_open"
    const val SNI_BLOCK_MATCH = "synthetic_sni_block_match"
    const val SNI_ALLOW_MATCH = "synthetic_sni_allow_match"
    const val SNI_FAIL_OPEN = "synthetic_sni_fail_open"
    const val FAMILY_POLICY_VALIDATION = "synthetic_family_policy_validation"
    const val FAMILY_SAFE_SEARCH = "synthetic_family_safe_search_resolution"
    const val FAMILY_YOUTUBE = "synthetic_family_youtube_restriction"
    const val FAMILY_ADULT_CONTENT = "synthetic_family_adult_content_filtering"
    const val FAMILY_READINESS = "family_policy_readiness"

    /** Fixed allowlist. UI input can never add a test, hostname, or package name. */
    val executableIds: Set<String> = setOf(
        DOMAIN_BLOCK_MATCH,
        ALLOW_BLOCK_PRECEDENCE,
        ESSENTIAL_PASSTHROUGH,
        FILTER_LIST_MATCH,
        GLOBAL_CUSTOM_RULE,
        APP_ATTRIBUTION_FAILSAFE,
        DNS_PARSER,
        DNS_BLOCK_POLICY,
        DNS_QUIC_DOWNGRADE,
        DNS_FAIL_OPEN,
        SNI_BLOCK_MATCH,
        SNI_ALLOW_MATCH,
        SNI_FAIL_OPEN,
        FAMILY_POLICY_VALIDATION,
        FAMILY_SAFE_SEARCH,
        FAMILY_YOUTUBE,
        FAMILY_ADULT_CONTENT,
        FAMILY_READINESS
    )

    private const val POLICY_TARGET = "ads.synthetic-policy.test"
    private const val POLICY_PARENT = "synthetic-policy.test"
    private const val TIE_DOMAIN = "tie.synthetic-policy.test"
    private const val ESSENTIAL_HOST = "connectivitycheck.gstatic.com"
    private const val FILTER_TARGET = "tracker.synthetic-filter.test"
    private const val FILTER_LIST_ID = "synthetic_filter_list"
    private const val FILTER_LIST_TITLE = "Synthetic Filter List"
    private const val CUSTOM_TARGET = "custom-rule.synthetic-policy.test"
    private const val CUSTOM_RULE_ID = "synthetic_rule_1"
    private const val APP_TARGET = "app-rule.synthetic-policy.test"
    private const val APP_RULE_ID = "synthetic_app_rule_1"
    private const val SYNTHETIC_PACKAGE = "com.example.syntheticapp"
    private const val DNS_TARGET = "ads.synthetic-dns.test"
    private const val DNS_IPV6_TARGET = "ads.synthetic-dns-v6.test"
    private const val SNI_TARGET = "tracker.synthetic-sni.test"
    private const val SNI_LIST_ID = "synthetic_sni_list"
    private const val SNI_LIST_TITLE = "Synthetic SNI List"
    private const val FAMILY_ADULT_TARGET = "adult.synthetic-family.test"
    private const val FAMILY_ADULT_EXCEPTION = "allowed.synthetic-family.test"
    private const val FAMILY_ADULT_OTHER_TARGET = "other.synthetic-family.test"
    private const val FAMILY_ADULT_NO_MATCH_TARGET = "unlisted.synthetic-family.test"
    private const val FAMILY_ADULT_LIST_ID = "netapi_adult_strict"
    private const val FAMILY_ADULT_LIST_TITLE = "NetAPI Adult Strict"
    private const val FAMILY_SEARCH_GOOGLE_HOST = "google.com"
    private const val FAMILY_SEARCH_BING_HOST = "bing.com"
    private const val FAMILY_SEARCH_DUCKDUCKGO_HOST = "duckduckgo.com"
    private const val FAMILY_YOUTUBE_HOST = "youtube.com"
    private const val FAMILY_READINESS_CANNOT_ESTABLISH =
        "Live service enforcement or network traffic prevention. A configuration readiness check does not prove that live service enforcement is active or that network traffic was prevented."
    private const val FAMILY_READINESS_EXPLANATION =
        "Current configuration readiness check. This reads the resolved family policy state. It does not send traffic or change policy."

    private const val CANNOT_ESTABLISH =
        "Network traffic prevention. A matching policy BLOCKED decision does not prove that network traffic was prevented."
    private const val PARSER_CANNOT_ESTABLISH =
        "Live network traffic, DNS resolution, or remote delivery prevention. Synthetic packet bytes are never sent, and a parser result does not prove live traffic behavior or prevention."
    private const val SYNTHETIC_EXPLANATION =
        "Synthetic policy check with fixed reserved inputs. This is not a live protection test."
    private const val SYNTHETIC_PARSER_EXPLANATION =
        "Synthetic parser check with fixed packet bytes. This is not a live protection test."

    fun isExecutable(scenarioId: String): Boolean = scenarioId in executableIds

    fun execute(
        scenarioId: String,
        familyState: FamilyProtectionUiState? = null
    ): ProtectionTestRunState {
        if (!isExecutable(scenarioId)) {
            return ProtectionTestRunState(
                result = ProtectionTestResult.UNSUPPORTED,
                reason = "This test ID is not in the fixed executable allowlist."
            )
        }
        return try {
            when (scenarioId) {
                DOMAIN_BLOCK_MATCH -> runDomainBlockMatch()
                ALLOW_BLOCK_PRECEDENCE -> runAllowBlockPrecedence()
                ESSENTIAL_PASSTHROUGH -> runEssentialPassthrough()
                FILTER_LIST_MATCH -> runFilterListMatch()
                GLOBAL_CUSTOM_RULE -> runGlobalCustomRule()
                APP_ATTRIBUTION_FAILSAFE -> runAppAttributionFailSafe()
                DNS_PARSER -> runDnsParser()
                DNS_BLOCK_POLICY -> runDnsBlockPolicy()
                DNS_QUIC_DOWNGRADE -> runDnsQuicDowngrade()
                DNS_FAIL_OPEN -> runDnsFailOpen()
                SNI_BLOCK_MATCH -> runSniBlockMatch()
                SNI_ALLOW_MATCH -> runSniAllowMatch()
                SNI_FAIL_OPEN -> runSniFailOpen()
                FAMILY_POLICY_VALIDATION -> runFamilyPolicyValidation()
                FAMILY_SAFE_SEARCH -> runFamilySafeSearchResolution()
                FAMILY_YOUTUBE -> runFamilyYoutubeRestriction()
                FAMILY_ADULT_CONTENT -> runFamilyAdultContentFiltering()
                FAMILY_READINESS -> runFamilyReadiness(familyState)
                else -> ProtectionTestRunState(
                    result = ProtectionTestResult.UNSUPPORTED,
                    reason = "The allowlisted test has no implementation."
                )
            }
        } catch (cancelled: CancellationException) {
            ProtectionTestRunState(result = ProtectionTestResult.CANCELLED, reason = "Test run was cancelled.")
        } catch (failure: Throwable) {
            ProtectionTestRunState(
                result = ProtectionTestResult.ERROR,
                reason = "Test run failed: ${failure.javaClass.simpleName}."
            )
        }
    }

    private fun syntheticPolicy(
        websiteRules: List<WebsiteRuleEntity> = emptyList(),
        adMatcher: AdBlockMatcherSnapshot = AdBlockMatcherSnapshot.EMPTY,
        filterMode: WebsiteFilterMode = WebsiteFilterMode.OFF,
        isAdBlockerEnabled: Boolean = false,
        isEssentialPassthroughEnabled: Boolean = true
    ): NetworkPolicy = NetworkPolicy.fromPreferencesAndRules(
        prefs = FirewallPreferencesState(
            websiteFilterMode = filterMode,
            isAdBlockerEnabled = isAdBlockerEnabled,
            isEssentialPassthroughEnabled = isEssentialPassthroughEnabled
        ),
        websiteRules = websiteRules,
        adMatcher = adMatcher,
        nowMillis = 0L
    )

    private fun rule(
        domain: String,
        type: String
    ): WebsiteRuleEntity = WebsiteRuleEntity(
        domain = domain,
        ruleType = type,
        isEnabled = true,
        createdAt = 0L,
        expiresAtMillis = 0L
    )

    private fun firewallContext(appPackage: String? = null, appUid: Int? = null): PolicyContext =
        PolicyContext.forFirewall(appPackage = appPackage, appUid = appUid, protocol = "DNS")

    private fun runDomainBlockMatch(): ProtectionTestRunState {
        val policy = syntheticPolicy(
            websiteRules = listOf(rule(POLICY_TARGET, WebsiteRuleType.BLOCK)),
            filterMode = WebsiteFilterMode.BLOCKLIST
        )
        val decision = NetworkPolicyEngine.evaluate(POLICY_TARGET, firewallContext(), policy)
        return classifyPolicyDecision(
            decision = decision,
            expectation = PolicyExpectation(
                expectAllowed = false,
                blockCategory = PolicyDecision.BlockCategory.WEBSITE_BLOCKLIST,
                provenanceSource = AdRuleSource.CUSTOM_RULE,
                ruleScope = RuleScope.GLOBAL,
                matchedRuleDomain = POLICY_TARGET,
                ruleIdentifier = "website_block_rule",
                requiredStage = PolicyStage.WEBSITE_RULE,
                requiredReason = "Website Blocklist"
            ),
            tested = "Fixed synthetic host $POLICY_TARGET against a controlled website BLOCK rule in NetworkPolicyEngine.evaluate.",
            canEstablish = "The production policy engine returns the documented BLOCKED decision and rule provenance for the synthetic input."
        )
    }

    private fun runAllowBlockPrecedence(): ProtectionTestRunState {
        val policy = syntheticPolicy(
            websiteRules = listOf(
                rule(POLICY_PARENT, WebsiteRuleType.ALLOW),
                rule(POLICY_TARGET, WebsiteRuleType.BLOCK),
                rule(TIE_DOMAIN, WebsiteRuleType.ALLOW),
                rule(TIE_DOMAIN, WebsiteRuleType.BLOCK)
            ),
            filterMode = WebsiteFilterMode.BLOCKLIST
        )
        val context = firewallContext()

        // A more-specific BLOCK must win over a broader parent ALLOW.
        val specificDecision = NetworkPolicyEngine.evaluate(POLICY_TARGET, context, policy)
        val specific = classifyPolicyDecision(
            decision = specificDecision,
            expectation = PolicyExpectation(
                expectAllowed = false,
                blockCategory = PolicyDecision.BlockCategory.WEBSITE_BLOCKLIST,
                provenanceSource = AdRuleSource.CUSTOM_RULE,
                ruleScope = RuleScope.GLOBAL,
                matchedRuleDomain = POLICY_TARGET,
                requiredStage = PolicyStage.WEBSITE_RULE
            ),
            tested = "Fixed synthetic host $POLICY_TARGET with a parent ALLOW rule and a more-specific BLOCK rule.",
            canEstablish = "A more-specific block rule wins in the production policy engine."
        )
        if (specific.result != ProtectionTestResult.PASSED) return specific

        // On an exact same-domain tie, ALLOW must win.
        val tieDecision = NetworkPolicyEngine.evaluate(TIE_DOMAIN, context, policy)
        val tie = classifyPolicyDecision(
            decision = tieDecision,
            expectation = PolicyExpectation(
                expectAllowed = true,
                requireWhitelisted = true,
                requiredStage = PolicyStage.WEBSITE_RULE,
                requiredReason = policy.allowReason
            ),
            tested = "Fixed synthetic host $TIE_DOMAIN with both an ALLOW and a BLOCK rule on the same domain.",
            canEstablish = "An exact same-domain allow rule wins in the production policy engine."
        )
        if (tie.result != ProtectionTestResult.PASSED) return tie

        val observed = "specific=${describeDecision(specificDecision)}; tie=${describeDecision(tieDecision)}"
        return finalize(
            result = ProtectionTestResult.PASSED,
            observation = observed,
            reason = null,
            tested = "Fixed synthetic allow/block conflicts on $POLICY_TARGET and $TIE_DOMAIN through NetworkPolicyEngine.evaluate.",
            collected = "Observed policy decisions: $observed",
            canEstablish = "More-specific block precedence and same-domain allow tie-breaking in the production policy engine."
        )
    }

    private fun runEssentialPassthrough(): ProtectionTestRunState {
        val matcher = AdBlockMatcherSnapshot(
            blockedDomains = setOf(ESSENTIAL_HOST),
            exceptionDomains = emptySet()
        )
        val policy = syntheticPolicy(
            adMatcher = matcher,
            isAdBlockerEnabled = true,
            isEssentialPassthroughEnabled = true
        )
        val decision = NetworkPolicyEngine.evaluate(ESSENTIAL_HOST, firewallContext(), policy)
        return classifyPolicyDecision(
            decision = decision,
            expectation = PolicyExpectation(
                expectAllowed = true,
                requiredStage = PolicyStage.ESSENTIAL_PASSTHROUGH,
                requirePassthrough = true,
                requiredReason = "Essential Passthrough"
            ),
            tested = "Essential passthrough host $ESSENTIAL_HOST listed in a synthetic block snapshot and evaluated by NetworkPolicyEngine.evaluate.",
            canEstablish = "The production essential passthrough path allows the synthetic blocked host and records passthrough evidence."
        )
    }

    private fun runFilterListMatch(): ProtectionTestRunState {
        val snapshot = AdBlockMatcherSnapshot(
            blockedDomains = setOf(FILTER_TARGET),
            exceptionDomains = emptySet(),
            domainMeta = mapOf(
                FILTER_TARGET to AdRuleMatchMeta(
                    listId = FILTER_LIST_ID,
                    listTitle = FILTER_LIST_TITLE,
                    blockReason = AdBlockReason.TRACKER
                )
            )
        )
        val match = snapshot.matchBlockedRule(FILTER_TARGET)
        return classifyFilterMatch(match)
    }

    private fun runGlobalCustomRule(): ProtectionTestRunState {
        val snapshot = AdBlockMatcherSnapshot(
            blockedDomains = emptySet(),
            exceptionDomains = emptySet(),
            customBlockedDomains = mapOf(CUSTOM_TARGET to CUSTOM_RULE_ID)
        )
        val policy = syntheticPolicy(
            adMatcher = snapshot,
            isAdBlockerEnabled = true
        )
        val decision = NetworkPolicyEngine.evaluate(CUSTOM_TARGET, firewallContext(), policy)
        return classifyPolicyDecision(
            decision = decision,
            expectation = PolicyExpectation(
                expectAllowed = false,
                blockCategory = PolicyDecision.BlockCategory.AD_TRACKER,
                provenanceSource = AdRuleSource.CUSTOM_RULE,
                ruleScope = RuleScope.GLOBAL,
                matchedRuleDomain = CUSTOM_TARGET,
                ruleIdentifier = "custom_ad_rule:$CUSTOM_RULE_ID",
                requiredStage = PolicyStage.AD_TRACKER
            ),
            tested = "Fixed synthetic host $CUSTOM_TARGET with a controlled GLOBAL custom block rule in NetworkPolicyEngine.evaluate.",
            canEstablish = "The production policy engine applies the global custom rule with GLOBAL scope and custom-rule provenance."
        )
    }

    private fun runAppAttributionFailSafe(): ProtectionTestRunState {
        val snapshot = AdBlockMatcherSnapshot(
            blockedDomains = emptySet(),
            exceptionDomains = emptySet(),
            customAppBlockedDomains = mapOf(
                SYNTHETIC_PACKAGE to mapOf(APP_TARGET to APP_RULE_ID)
            )
        )
        val policy = syntheticPolicy(
            adMatcher = snapshot,
            isAdBlockerEnabled = true
        )
        return evaluateAppAttributionFailSafe(policy)
    }

    internal fun evaluateAppAttributionFailSafe(
        policy: NetworkPolicy
    ): ProtectionTestRunState {
        // Synthetic attribution values only. These are not real installed apps.
        val shared = AppAttributionResolver.resolve(10201, arrayOf("com.example.one", "com.example.two"))
        val unknown = AppAttributionResolver.resolve(10003, emptyArray())
        val unresolved = AppAttributionResolver.resolve(0, emptyArray())
        val exact = AppAttributionResolver.resolve(10101, arrayOf(SYNTHETIC_PACKAGE))

        require(shared.type == AppAttributionType.SHARED_UID) { "Synthetic attribution did not classify as SHARED_UID" }
        require(unknown.type == AppAttributionType.UNKNOWN) { "Synthetic attribution did not classify as UNKNOWN" }
        require(unresolved.type == AppAttributionType.UNRESOLVED) { "Synthetic attribution did not classify as UNRESOLVED" }
        require(exact.type == AppAttributionType.EXACT) { "Synthetic attribution did not classify as EXACT" }

        val nonExact = listOf(shared, unknown, unresolved)
        val observations = mutableListOf<String>()

        // Production passes an app package only when attribution is EXACT.
        for (attribution in nonExact) {
            val decision = NetworkPolicyEngine.evaluate(
                APP_TARGET,
                firewallContext(
                    appPackage = attribution.primaryPackage,
                    appUid = attribution.uid
                ),
                policy
            )
            if (!decision.isAllowed) {
                val observed = "${attribution.type}=${describeDecision(decision)}"
                return finalize(
                    result = ProtectionTestResult.FAILED,
                    observation = observed,
                    reason = "${attribution.type} attribution must not apply an app-scoped rule.",
                    tested = "Synthetic app-scoped rule $APP_TARGET evaluated with ${attribution.type} synthetic attribution.",
                    collected = "Observed policy decision: $observed",
                    canEstablish = "App-scoped rules fail safe without EXACT attribution."
                )
            }
            observations += "${attribution.type}=ALLOWED"
        }

        val exactDecision = NetworkPolicyEngine.evaluate(
            APP_TARGET,
            firewallContext(appPackage = exact.primaryPackage, appUid = exact.uid),
            policy
        )
        observations += "EXACT(synthetic)=${describeDecision(exactDecision)}"

        val exactResult = classifyPolicyDecision(
            decision = exactDecision,
            expectation = PolicyExpectation(
                expectAllowed = false,
                blockCategory = PolicyDecision.BlockCategory.AD_TRACKER,
                provenanceSource = AdRuleSource.CUSTOM_RULE,
                ruleScope = RuleScope.APP_SPECIFIC,
                matchedRuleDomain = APP_TARGET,
                ruleIdentifier = "custom_ad_rule:$APP_RULE_ID",
                requiredStage = PolicyStage.AD_TRACKER
            ),
            tested = "Synthetic app-scoped rule $APP_TARGET with EXACT synthetic attribution (not live OS attribution).",
            canEstablish = "An app-scoped rule applies only when synthetic attribution is EXACT."
        )
        if (exactResult.result != ProtectionTestResult.PASSED) {
            return exactResult.copy(
                actualObservation = observations.joinToString("; "),
                evidence = exactResult.evidence.copy(
                    collected = "Observed policy decisions: ${observations.joinToString("; ")}"
                )
            )
        }

        val observed = observations.joinToString("; ")
        return finalize(
            result = ProtectionTestResult.PASSED,
            observation = observed,
            reason = null,
            tested = "Synthetic app-scoped rule $APP_TARGET evaluated with SHARED_UID, UNKNOWN, UNRESOLVED, and EXACT synthetic attribution.",
            collected = "Observed policy decisions: $observed",
            canEstablish = "An app-scoped rule fails safe without EXACT attribution and applies with EXACT synthetic attribution."
        )
    }

    // ---- Synthetic DNS checks ----------------------------------------------------------

    private fun syntheticDnsResolutionContext(): DnsResolutionContext = DnsResolutionContext(
        transportMode = DnsTransportMode.UDP_THEN_TCP,
        useDohUpstream = false,
        dohUrl = "",
        upstreamTitle = "Synthetic disabled",
        udpDnsServers = emptyList(),
        antiDnsPoisonEnabled = false,
        socketPolicy = DnsSocketPolicy(
            protectSocket = { false },
            protectDatagramSocket = { false },
            selfDisallowedOnTunnel = false
        )
    )

    private fun runDnsParser(): ProtectionTestRunState {
        val engine = DnsEngine()
        val ipv4Packet = SyntheticPacketFixtures.buildDnsUdpQueryPacket(DNS_TARGET, DnsRecordType.A, isIpv6 = false)
        val ipv4 = engine.parseUdpQuery(ipv4Packet, ipv4Packet.size)
        val ipv6Packet = SyntheticPacketFixtures.buildDnsUdpQueryPacket(DNS_IPV6_TARGET, DnsRecordType.AAAA, isIpv6 = true)
        val ipv6 = engine.parseUdpQuery(ipv6Packet, ipv6Packet.size)
        return classifyDnsParser(ipv4, ipv6)
    }

    internal fun classifyDnsParser(ipv4: ParsedDnsQuery?, ipv6: ParsedDnsQuery?): ProtectionTestRunState {
        val tested = "Fixed synthetic IPv4 and IPv6 UDP/53 DNS query packets parsed by DnsEngine.parseUdpQuery (DnsPacketParser.parseUdpDnsQuery)."
        val canEstablish = "The production DNS parser extracts the synthetic query domain, query type, address family, and port fields."
        val observed = "${describeDnsParser("ipv4", ipv4)}; ${describeDnsParser("ipv6", ipv6)}"
        val collected = "Observed parser result: $observed"
        if (ipv4 == null || ipv6 == null) {
            val missing = listOfNotNull(
                if (ipv4 == null) "IPv4" else null,
                if (ipv6 == null) "IPv6" else null
            ).joinToString(" and ")
            return finalize(
                ProtectionTestResult.FAILED,
                observed,
                "Expected the production parser to parse the synthetic $missing query, but it returned null.",
                tested, collected, canEstablish, ProtectionTestEvidenceType.SYNTHETIC_PARSER
            )
        }
        if (ipv4.domain.isBlank() || ipv6.domain.isBlank()) {
            return inconclusive(observed, "The parser result has no domain text.", tested, collected, canEstablish, ProtectionTestEvidenceType.SYNTHETIC_PARSER)
        }
        val ipv4Type = DnsPacketParser.extractQueryType(ipv4)
        val ipv6Type = DnsPacketParser.extractQueryType(ipv6)
        if (ipv4.domain != DNS_TARGET || ipv4Type != DnsRecordType.A || ipv4.isIpv6 || ipv4.dstPort != 53) {
            return finalize(
                ProtectionTestResult.FAILED,
                observed,
                "The production parser returned unexpected IPv4 query fields.",
                tested, collected, canEstablish, ProtectionTestEvidenceType.SYNTHETIC_PARSER
            )
        }
        if (ipv6.domain != DNS_IPV6_TARGET || ipv6Type != DnsRecordType.AAAA || !ipv6.isIpv6 || ipv6.dstPort != 53) {
            return finalize(
                ProtectionTestResult.FAILED,
                observed,
                "The production parser returned unexpected IPv6 query fields.",
                tested, collected, canEstablish, ProtectionTestEvidenceType.SYNTHETIC_PARSER
            )
        }
        return finalize(ProtectionTestResult.PASSED, observed, null, tested, collected, canEstablish, ProtectionTestEvidenceType.SYNTHETIC_PARSER)
    }

    private fun describeDnsParser(prefix: String, query: ParsedDnsQuery?): String {
        if (query == null) return "$prefix.domain=rejected"
        return "$prefix.domain=${query.domain} $prefix.qtype=${DnsPacketParser.extractQueryType(query)} " +
            "$prefix.isIpv6=${query.isIpv6} $prefix.dstPort=${query.dstPort}"
    }

    private fun runDnsBlockPolicy(): ProtectionTestRunState {
        val engine = DnsEngine()
        val packet = SyntheticPacketFixtures.buildDnsUdpQueryPacket(DNS_TARGET, DnsRecordType.A)
        val query = engine.parseUdpQuery(packet, packet.size)
            ?: return finalize(
                ProtectionTestResult.INCONCLUSIVE,
                "parser=rejected",
                "The production parser rejected the synthetic DNS query.",
                "Fixed synthetic query $DNS_TARGET parsed by DnsEngine.parseUdpQuery and evaluated by DnsEngine.process with a controlled website BLOCK rule.",
                "Observed parser result: rejected",
                "The production DNS pipeline returns a BLOCKED outcome and builds an NXDOMAIN response without contacting an upstream resolver."
            )
        val policy = syntheticPolicy(
            websiteRules = listOf(rule(DNS_TARGET, WebsiteRuleType.BLOCK)),
            filterMode = WebsiteFilterMode.BLOCKLIST
        )
        val outcome = engine.process(
            query = query,
            policy = policy,
            policyContext = PolicyContext.forFirewall(protocol = "DNS"),
            resolutionContext = syntheticDnsResolutionContext(),
            quicDowngradeEnabled = false,
            dnsCacheEnabled = false
        )
        return classifyDnsBlockOutcome(outcome)
    }

    internal fun classifyDnsBlockOutcome(outcome: DnsOutcome): ProtectionTestRunState {
        val tested = "Fixed synthetic query $DNS_TARGET parsed by DnsEngine.parseUdpQuery and evaluated by DnsEngine.process with a controlled website BLOCK rule."
        val canEstablish = "The production DNS pipeline returns a BLOCKED outcome and builds an NXDOMAIN response for the synthetic query without contacting an upstream resolver."
        val observed = when (outcome) {
            is DnsOutcome.Blocked -> "outcome=BLOCKED category=${outcome.category.name} reason=${outcome.reason.ifBlank { "-" }} source=${outcome.provenance.source.name} scope=${outcome.provenance.ruleScope.name} matchedRule=${outcome.provenance.matchedRuleDomain.ifBlank { "-" }} response=${describeDnsResponse(outcome.responsePacket, isIpv6 = false)}"
            is DnsOutcome.QuicDowngraded -> "outcome=QUIC_DOWNGRADED response=${describeDnsResponse(outcome.responsePacket, isIpv6 = false)}"
            is DnsOutcome.SafeRewrite -> "outcome=SAFE_REWRITE label=${outcome.label.ifBlank { "-" }}"
            is DnsOutcome.Answered -> "outcome=ANSWERED transport=${outcome.transportLabel.ifBlank { "-" }}"
            DnsOutcome.Dropped -> "outcome=DROPPED"
        }
        val collected = "Observed DNS outcome: $observed"
        if (outcome !is DnsOutcome.Blocked) {
            return finalize(
                ProtectionTestResult.FAILED,
                observed,
                "Expected a BLOCKED DNS outcome, but the pipeline returned a different outcome.",
                tested, collected, canEstablish
            )
        }
        if (outcome.provenance.source == AdRuleSource.UNKNOWN) {
            return inconclusive(observed, "The BLOCKED DNS outcome has no rule provenance.", tested, collected, canEstablish)
        }
        if (outcome.responsePacket.size < 32) {
            return inconclusive(observed, "The BLOCKED DNS outcome has no complete response packet.", tested, collected, canEstablish)
        }
        if (outcome.category != PolicyDecision.BlockCategory.WEBSITE_BLOCKLIST ||
            outcome.provenance.source != AdRuleSource.CUSTOM_RULE ||
            outcome.provenance.ruleScope != RuleScope.GLOBAL ||
            outcome.provenance.matchedRuleDomain != DNS_TARGET
        ) {
            return finalize(
                ProtectionTestResult.FAILED,
                observed,
                "The BLOCKED DNS outcome did not carry the expected website block rule provenance.",
                tested, collected, canEstablish
            )
        }
        val response = describeDnsResponse(outcome.responsePacket, isIpv6 = false)
        if (response != "QR:1/RCODE:3/ANCOUNT:0") {
            return finalize(
                ProtectionTestResult.FAILED,
                observed,
                "Expected an NXDOMAIN DNS response, observed $response.",
                tested, collected, canEstablish
            )
        }
        return finalize(ProtectionTestResult.PASSED, observed, null, tested, collected, canEstablish)
    }

    private fun runDnsQuicDowngrade(): ProtectionTestRunState {
        val engine = DnsEngine()
        val packet = SyntheticPacketFixtures.buildDnsUdpQueryPacket(DNS_TARGET, DnsRecordType.SVCB_HTTPS)
        val query = engine.parseUdpQuery(packet, packet.size)
            ?: return finalize(
                ProtectionTestResult.INCONCLUSIVE,
                "parser=rejected",
                "The production parser rejected the synthetic SVCB/HTTPS DNS query.",
                "Fixed synthetic SVCB/HTTPS query $DNS_TARGET parsed by DnsEngine.parseUdpQuery and evaluated by DnsEngine.process with QUIC downgrade enabled.",
                "Observed parser result: rejected",
                "The production DNS pipeline returns a QUIC downgrade outcome and builds a NODATA response."
            )
        val outcome = engine.process(
            query = query,
            policy = NetworkPolicy.EMPTY,
            policyContext = PolicyContext.forFirewall(protocol = "DNS"),
            resolutionContext = syntheticDnsResolutionContext(),
            quicDowngradeEnabled = true,
            dnsCacheEnabled = false
        )
        return classifyQuicDowngrade(outcome)
    }

    internal fun classifyQuicDowngrade(outcome: DnsOutcome): ProtectionTestRunState {
        val tested = "Fixed synthetic SVCB/HTTPS query $DNS_TARGET parsed by DnsEngine.parseUdpQuery and evaluated by DnsEngine.process with QUIC downgrade enabled."
        val canEstablish = "The production DNS pipeline returns a QUIC downgrade outcome and builds a NODATA response without contacting an upstream resolver."
        val observed = when (outcome) {
            is DnsOutcome.QuicDowngraded -> "outcome=QUIC_DOWNGRADED response=${describeDnsResponse(outcome.responsePacket, isIpv6 = false)}"
            is DnsOutcome.Blocked -> "outcome=BLOCKED category=${outcome.category.name} response=${describeDnsResponse(outcome.responsePacket, isIpv6 = false)}"
            is DnsOutcome.SafeRewrite -> "outcome=SAFE_REWRITE label=${outcome.label.ifBlank { "-" }}"
            is DnsOutcome.Answered -> "outcome=ANSWERED transport=${outcome.transportLabel.ifBlank { "-" }}"
            DnsOutcome.Dropped -> "outcome=DROPPED"
        }
        val collected = "Observed DNS outcome: $observed"
        if (outcome !is DnsOutcome.QuicDowngraded) {
            return finalize(
                ProtectionTestResult.FAILED,
                observed,
                "Expected a QUIC downgrade DNS outcome, but the pipeline returned a different outcome.",
                tested, collected, canEstablish
            )
        }
        if (outcome.responsePacket.size < 32) {
            return inconclusive(observed, "The QUIC downgrade outcome has no complete response packet.", tested, collected, canEstablish)
        }
        val response = describeDnsResponse(outcome.responsePacket, isIpv6 = false)
        if (response != "QR:1/RCODE:0/ANCOUNT:0") {
            return finalize(
                ProtectionTestResult.FAILED,
                observed,
                "Expected a NODATA DNS response, observed $response.",
                tested, collected, canEstablish
            )
        }
        return finalize(ProtectionTestResult.PASSED, observed, null, tested, collected, canEstablish)
    }

    private fun describeDnsResponse(packet: ByteArray, isIpv6: Boolean): String {
        val offset = if (isIpv6) 48 else 28
        if (packet.size < offset + 12) return "truncated"
        val qr = (packet[offset + 2].toInt() ushr 7) and 0x01
        val rcode = packet[offset + 3].toInt() and 0x0F
        val ancount = ((packet[offset + 6].toInt() and 0xFF) shl 8) or (packet[offset + 7].toInt() and 0xFF)
        return "QR:$qr/RCODE:$rcode/ANCOUNT:$ancount"
    }

    private fun runDnsFailOpen(): ProtectionTestRunState {
        val valid = SyntheticPacketFixtures.buildDnsUdpQueryPacket(DNS_TARGET)
        val cases = listOf(
            "truncated" to valid.copyOf(24),
            "nonUdp" to valid.copyOf().also { it[9] = 6 },
            "responseQr" to valid.copyOf().also { it[28 + 2] = 0x80.toByte() },
            "compressedPointer" to valid.copyOf().also { it[28 + 12] = 0xC0.toByte() },
            "wrongPort" to SyntheticPacketFixtures.buildDnsUdpQueryPacket(DNS_TARGET, dstPort = 5353)
        )
        val engine = DnsEngine()
        val results = cases.map { (name, packet) -> name to engine.parseUdpQuery(packet, packet.size) }
        return classifyDnsFailOpen(results)
    }

    internal fun classifyDnsFailOpen(results: List<Pair<String, ParsedDnsQuery?>>): ProtectionTestRunState {
        val tested = "Fixed malformed synthetic DNS packets passed to DnsPacketParser.parseUdpDnsQuery through DnsEngine.parseUdpQuery."
        val canEstablish = "The production DNS parser rejects malformed, truncated, non-UDP, response, compressed-question, and wrong-port inputs and returns null so the packet is left alone (fail-open)."
        val observed = results.joinToString("; ") { (name, query) ->
            if (query == null) "$name=rejected" else "$name=parsed(domain=${query.domain})"
        }
        val collected = "Observed fail-open results: $observed"
        if (results.isEmpty()) {
            return inconclusive(observed, "No synthetic malformed packets were evaluated.", tested, collected, canEstablish, ProtectionTestEvidenceType.SYNTHETIC_PARSER)
        }
        val parsed = results.filter { it.second != null }
        if (parsed.isNotEmpty()) {
            return finalize(
                ProtectionTestResult.FAILED,
                observed,
                "Expected the production parser to reject malformed input, but it parsed ${parsed.joinToString(",") { it.first }}.",
                tested, collected, canEstablish, ProtectionTestEvidenceType.SYNTHETIC_PARSER
            )
        }
        return finalize(ProtectionTestResult.PASSED, observed, null, tested, collected, canEstablish, ProtectionTestEvidenceType.SYNTHETIC_PARSER)
    }

    // ---- Synthetic SNI checks ----------------------------------------------------------

    private fun sniMatcherSnapshot(exception: Boolean = false): AdBlockMatcherSnapshot = AdBlockMatcherSnapshot(
        blockedDomains = setOf(SNI_TARGET),
        exceptionDomains = if (exception) setOf(SNI_TARGET) else emptySet(),
        domainMeta = mapOf(
            SNI_TARGET to AdRuleMatchMeta(
                listId = SNI_LIST_ID,
                listTitle = SNI_LIST_TITLE,
                blockReason = AdBlockReason.TRACKER
            )
        )
    )

    private fun runSniBlockMatch(): ProtectionTestRunState {
        val snapshot = sniMatcherSnapshot()
        val policy = syntheticPolicy(
            adMatcher = snapshot,
            isAdBlockerEnabled = true,
            isEssentialPassthroughEnabled = false
        )
        val packet = SyntheticPacketFixtures.buildIpv4TcpPacket(
            SyntheticPacketFixtures.buildClientHello(SNI_TARGET)
        )
        val inspection = TlsSniInspector.inspectPacket(
            packet = packet,
            length = packet.size,
            snapshot = snapshot,
            policy = policy,
            isEssentialPassthroughEnabled = false
        )
        return classifySniBlockMatch(inspection)
    }

    internal fun classifySniBlockMatch(inspection: TlsSniInspection): ProtectionTestRunState {
        val tested = "Fixed synthetic IPv4 TCP TLS ClientHello for $SNI_TARGET inspected by TlsSniInspector.inspectPacket against a controlled matcher snapshot."
        val canEstablish = "The production SNI inspector extracts the synthetic host and returns a BLOCKED decision with filter-list provenance."
        val observed = describeSni(inspection)
        val collected = "Observed SNI inspection: $observed"
        if (inspection.host == null) {
            return inconclusive(observed, "The SNI inspection did not extract a host.", tested, collected, canEstablish)
        }
        if (inspection.status != TlsSniInspectionStatus.BLOCKED) {
            return finalize(
                ProtectionTestResult.FAILED,
                observed,
                "Expected a BLOCKED SNI inspection, observed ${inspection.status.name}.",
                tested, collected, canEstablish
            )
        }
        if (inspection.provenance.source == AdRuleSource.UNKNOWN) {
            return inconclusive(observed, "The BLOCKED SNI inspection has no rule provenance.", tested, collected, canEstablish)
        }
        if (inspection.host != SNI_TARGET || inspection.matchedRuleDomain != SNI_TARGET) {
            return finalize(
                ProtectionTestResult.FAILED,
                observed,
                "The BLOCKED SNI inspection did not match the synthetic host.",
                tested, collected, canEstablish
            )
        }
        if (inspection.provenance.source != AdRuleSource.FILTER_LIST ||
            inspection.provenance.sourceListId != SNI_LIST_ID ||
            inspection.filterListName != SNI_LIST_TITLE ||
            inspection.blockReason != AdBlockReason.TRACKER
        ) {
            return finalize(
                ProtectionTestResult.FAILED,
                observed,
                "The BLOCKED SNI inspection did not carry the expected filter-list provenance.",
                tested, collected, canEstablish
            )
        }
        if (inspection.ipVersion != 4) {
            return finalize(
                ProtectionTestResult.FAILED,
                observed,
                "Expected an IPv4 SNI inspection, observed ipVersion=${inspection.ipVersion}.",
                tested, collected, canEstablish
            )
        }
        return finalize(ProtectionTestResult.PASSED, observed, null, tested, collected, canEstablish)
    }

    private fun runSniAllowMatch(): ProtectionTestRunState {
        val snapshot = sniMatcherSnapshot(exception = true)
        val policy = syntheticPolicy(
            adMatcher = snapshot,
            isAdBlockerEnabled = true,
            isEssentialPassthroughEnabled = false
        )
        val packet = SyntheticPacketFixtures.buildIpv4TcpPacket(
            SyntheticPacketFixtures.buildClientHello(SNI_TARGET)
        )
        val inspection = TlsSniInspector.inspectPacket(
            packet = packet,
            length = packet.size,
            snapshot = snapshot,
            policy = policy,
            isEssentialPassthroughEnabled = false
        )
        return classifySniAllowMatch(inspection)
    }

    internal fun classifySniAllowMatch(inspection: TlsSniInspection): ProtectionTestRunState {
        val tested = "Fixed synthetic IPv4 TCP TLS ClientHello for $SNI_TARGET with both a synthetic block and filter exception, inspected by TlsSniInspector.inspectPacket."
        val canEstablish = "The production SNI inspector extracts the synthetic host and an exception allows it."
        val observed = describeSni(inspection)
        val collected = "Observed SNI inspection: $observed"
        if (inspection.host == null) {
            return inconclusive(observed, "The SNI inspection did not extract a host.", tested, collected, canEstablish)
        }
        if (inspection.status != TlsSniInspectionStatus.ALLOWED) {
            return finalize(
                ProtectionTestResult.FAILED,
                observed,
                "Expected an ALLOWED SNI inspection, observed ${inspection.status.name}.",
                tested, collected, canEstablish
            )
        }
        if (inspection.allowReason.isBlank()) {
            return inconclusive(observed, "The ALLOWED SNI inspection has no allow reason evidence.", tested, collected, canEstablish)
        }
        if (inspection.host != SNI_TARGET || inspection.allowReason != "Filter exception" || inspection.ipVersion != 4) {
            return finalize(
                ProtectionTestResult.FAILED,
                observed,
                "The ALLOWED SNI inspection did not carry the expected host and exception evidence.",
                tested, collected, canEstablish
            )
        }
        return finalize(ProtectionTestResult.PASSED, observed, null, tested, collected, canEstablish)
    }

    private fun runSniFailOpen(): ProtectionTestRunState {
        val snapshot = sniMatcherSnapshot()
        val policy = syntheticPolicy(
            adMatcher = snapshot,
            isAdBlockerEnabled = true,
            isEssentialPassthroughEnabled = false
        )
        val hello = SyntheticPacketFixtures.buildClientHello(SNI_TARGET)
        val cases = listOf(
            "noSni" to SyntheticPacketFixtures.buildIpv4TcpPacket(
                SyntheticPacketFixtures.buildClientHello(null, includeSni = false)
            ),
            "echLike" to SyntheticPacketFixtures.buildIpv4TcpPacket(
                SyntheticPacketFixtures.buildClientHello(null, includeSni = false, echOnly = true)
            ),
            "incomplete" to SyntheticPacketFixtures.buildIpv4TcpPacket(hello.copyOf(20)),
            "fragmented" to SyntheticPacketFixtures.buildIpv4TcpPacket(hello, fragmented = true),
            "udp" to SyntheticPacketFixtures.buildIpv4UdpPacket(protocol = 17, dstPort = 443),
            "nonTls" to SyntheticPacketFixtures.buildIpv4TcpPacket("hello".toByteArray(Charsets.US_ASCII))
        )
        val results = cases.map { (name, packet) ->
            name to TlsSniInspector.inspectPacket(
                packet = packet,
                length = packet.size,
                snapshot = snapshot,
                blockedDomains = setOf(SNI_TARGET),
                policy = policy,
                isEssentialPassthroughEnabled = false
            )
        }
        return classifySniFailOpen(results)
    }

    internal fun classifySniFailOpen(results: List<Pair<String, TlsSniInspection>>): ProtectionTestRunState {
        val expected = mapOf(
            "noSni" to TlsSniInspectionStatus.NO_SNI,
            "echLike" to TlsSniInspectionStatus.NO_SNI,
            "incomplete" to TlsSniInspectionStatus.INCOMPLETE,
            "fragmented" to TlsSniInspectionStatus.UNSUPPORTED,
            "udp" to TlsSniInspectionStatus.UNSUPPORTED,
            "nonTls" to TlsSniInspectionStatus.NOT_TLS
        )
        val tested = "Fixed synthetic ClientHello without SNI, ECH-like ClientHello, incomplete and fragmented ClientHello, UDP packet, and non-TLS TCP payload passed to TlsSniInspector.inspectPacket with a blocking snapshot."
        val canEstablish = "The production SNI inspector fails open for absent SNI, ECH-like, incomplete, fragmented, UDP, and non-TLS inputs and never blocks them."
        val observed = results.joinToString("; ") { (name, inspection) -> "$name=${inspection.status.name}" }
        val collected = "Observed fail-open results: $observed"
        if (results.isEmpty()) {
            return inconclusive(observed, "No synthetic fail-open packets were evaluated.", tested, collected, canEstablish, ProtectionTestEvidenceType.SYNTHETIC_PARSER)
        }
        for ((name, inspection) in results) {
            if (inspection.status == TlsSniInspectionStatus.BLOCKED ||
                inspection.status == TlsSniInspectionStatus.ALLOWED ||
                inspection.host != null
            ) {
                return finalize(
                    ProtectionTestResult.FAILED,
                    observed,
                    "Expected fail-open behavior for $name, observed ${inspection.status.name} host=${inspection.host ?: "-"}.",
                    tested, collected, canEstablish, ProtectionTestEvidenceType.SYNTHETIC_PARSER
                )
            }
            val wanted = expected[name]
            if (wanted == null || inspection.status != wanted) {
                return finalize(
                    ProtectionTestResult.FAILED,
                    observed,
                    "Expected ${wanted?.name ?: "a known fail-open status"} for $name, observed ${inspection.status.name}.",
                    tested, collected, canEstablish, ProtectionTestEvidenceType.SYNTHETIC_PARSER
                )
            }
        }
        return finalize(ProtectionTestResult.PASSED, observed, null, tested, collected, canEstablish, ProtectionTestEvidenceType.SYNTHETIC_PARSER)
    }

    private fun describeSni(inspection: TlsSniInspection): String = buildString {
        append("host=${inspection.host ?: "-"}")
        append(" status=${inspection.status.name}")
        append(" ipVersion=${inspection.ipVersion}")
        append(" protocol=${inspection.protocol.ifBlank { "-" }}")
        append(" source=${inspection.provenance.source.name}")
        append(" listId=${inspection.provenance.sourceListId.ifBlank { "-" }}")
        append(" list=${inspection.filterListName.ifBlank { "-" }}")
        append(" reason=${inspection.blockReason.name}")
        append(" matchedRule=${inspection.matchedRuleDomain.ifBlank { "-" }}")
        append(" allowReason=${inspection.allowReason.ifBlank { "-" }}")
    }

    // ---- Synthetic Family Protection checks ---------------------------------------------

    private fun familyContext(): PolicyContext = PolicyContext.forFirewall(protocol = "DNS")

    private fun familyNetworkPolicy(
        familyPolicy: ResolvedFamilyPolicy,
        snapshot: AdBlockMatcherSnapshot = AdBlockMatcherSnapshot.EMPTY
    ): NetworkPolicy = NetworkPolicy(
        adMatcherSnapshot = snapshot,
        isAdBlockerEnabled = false,
        isEssentialPassthroughEnabled = false,
        familyPolicy = familyPolicy
    )

    private fun runFamilyPolicyValidation(): ProtectionTestRunState {
        val validPolicy = FamilyProtectionPolicy(
            profileId = SmartProtectionProfile.FAMILY_SAFE.name,
            safeSearchEnabled = true,
            safeSearchMode = SafeSearchMode.STRICT,
            youtubeRestrictionMode = YouTubeRestrictedMode.MODERATE,
            enabledProviderIds = FamilyProviderRegistry.DEFAULT_ENABLED_PROVIDER_IDS
        )
        val valid = FamilyPolicyValidator.validate(validPolicy)
        val invalid = listOf(
            "profile" to FamilyPolicyValidator.validate(validPolicy.copy(profileId = "custom")),
            "schema" to FamilyPolicyValidator.validate(validPolicy.copy(schemaVersion = 99)),
            "version" to FamilyPolicyValidator.validate(validPolicy.copy(policyVersion = 0)),
            "safeSearchMismatch" to FamilyPolicyValidator.validate(
                validPolicy.copy(safeSearchEnabled = true, safeSearchMode = SafeSearchMode.OFF)
            ),
            "adultEmptyList" to FamilyPolicyValidator.validate(
                validPolicy.copy(
                    adultContentFiltering = AdultContentFilteringConfig(
                        isEnabled = true,
                        mode = AdultContentFilterMode.FILTER,
                        filterListIds = emptySet()
                    )
                )
            ),
            "adultNonAdultList" to FamilyPolicyValidator.validate(
                validPolicy.copy(
                    adultContentFiltering = AdultContentFilteringConfig(
                        isEnabled = true,
                        mode = AdultContentFilterMode.FILTER,
                        filterListIds = setOf("oisd_big")
                    )
                )
            ),
            "adultBadListId" to FamilyPolicyValidator.validate(
                validPolicy.copy(
                    adultContentFiltering = AdultContentFilteringConfig(
                        isEnabled = true,
                        mode = AdultContentFilterMode.FILTER,
                        filterListIds = setOf("Bad List!")
                    )
                )
            ),
            "unknownProvider" to FamilyPolicyValidator.validate(
                validPolicy.copy(enabledProviderIds = setOf("unknown_provider"))
            ),
            "detectionOnlyProvider" to FamilyPolicyValidator.validate(
                validPolicy.copy(enabledProviderIds = setOf(FamilyProviderRegistry.UNLISTED_SEARCH_ID))
            ),
            "enabledExcludedOverlap" to FamilyPolicyValidator.validate(
                validPolicy.copy(
                    exceptions = FamilyPolicyExceptions(
                        excludedProviderIds = setOf(FamilyProviderRegistry.BING_ID)
                    )
                )
            ),
            "invalidExceptionDomain" to FamilyPolicyValidator.validate(
                validPolicy.copy(
                    exceptions = FamilyPolicyExceptions(allowedDomains = setOf("not a domain"))
                )
            )
        )
        val storedInvalid = FamilyPolicyResolver.resolveForProfile(
            profileId = SmartProtectionProfile.BALANCED.name,
            storedPolicy = validPolicy.copy(
                profileId = SmartProtectionProfile.BALANCED.name,
                safeSearchEnabled = true,
                safeSearchMode = SafeSearchMode.OFF
            )
        )
        val invalidProfile = FamilyPolicyResolver.resolveForProfile("not_a_profile")
        return classifyFamilyPolicyValidation(valid, invalid, storedInvalid, invalidProfile)
    }

    internal fun classifyFamilyPolicyValidation(
        valid: Result<FamilyProtectionPolicy>,
        invalid: List<Pair<String, Result<FamilyProtectionPolicy>>>,
        storedInvalidResolved: Result<ResolvedFamilyPolicy>,
        invalidProfileResolved: Result<ResolvedFamilyPolicy>
    ): ProtectionTestRunState {
        val tested = "Fixed synthetic family policies validated by FamilyPolicyValidator.validate and resolved by FamilyPolicyResolver.resolveForProfile."
        val canEstablish = "The production validator accepts a valid family policy configuration and rejects invalid, incomplete, or contradictory configurations; the resolver falls back to profile defaults for an invalid stored policy."
        val validPolicy = valid.getOrNull()
        val storedResolved = storedInvalidResolved.getOrNull()
        val storedCodes = storedResolved?.decisions?.map { it.code }.orEmpty()
        val rejected = invalid.count { it.second.isFailure }
        val acceptedInvalid = invalid.filter { it.second.isSuccess }.map { it.first }
        val observed = buildString {
            append("valid=").append(if (validPolicy != null) "accepted" else "rejected")
            append(" validProfile=").append(validPolicy?.profileId ?: "-")
            append(" validSafeSearch=").append(validPolicy?.safeSearchMode?.name ?: "-")
            append(" validYoutube=").append(validPolicy?.youtubeRestrictionMode?.name ?: "-")
            append(" invalidRejected=").append(rejected).append("/").append(invalid.size)
            if (acceptedInvalid.isNotEmpty()) {
                append(" unexpectedAccepted=").append(acceptedInvalid.joinToString(","))
            }
            append(" storedInvalid=")
            append(storedCodes.firstOrNull { it == FamilyPolicyDecisionCode.STORED_POLICY_INVALID_DEFAULTED }?.name ?: "not-defaulted")
            append(" storedProfile=").append(storedResolved?.effectivePolicy?.profileId ?: "-")
            append(" storedSafeSearch=").append(storedResolved?.safeSearchMode?.name ?: "-")
            append(" invalidProfile=").append(if (invalidProfileResolved.isFailure) "rejected" else "accepted")
        }
        val collected = "Observed family policy validation: $observed"
        if (invalid.isEmpty()) {
            return inconclusive(observed, "No invalid synthetic family policies were evaluated.", tested, collected, canEstablish)
        }
        if (validPolicy == null) {
            return finalize(
                ProtectionTestResult.FAILED,
                observed,
                "Expected the production validator to accept the valid synthetic family policy.",
                tested, collected, canEstablish
            )
        }
        if (validPolicy.profileId != SmartProtectionProfile.FAMILY_SAFE.name ||
            validPolicy.safeSearchMode != SafeSearchMode.STRICT ||
            validPolicy.youtubeRestrictionMode != YouTubeRestrictedMode.MODERATE
        ) {
            return finalize(
                ProtectionTestResult.FAILED,
                observed,
                "The validated synthetic family policy returned unexpected normalized fields.",
                tested, collected, canEstablish
            )
        }
        if (acceptedInvalid.isNotEmpty()) {
            return finalize(
                ProtectionTestResult.FAILED,
                observed,
                "Expected every invalid synthetic family configuration to fail validation, but accepted ${acceptedInvalid.joinToString(", ")}.",
                tested, collected, canEstablish
            )
        }
        if (storedResolved == null) {
            return finalize(
                ProtectionTestResult.FAILED,
                observed,
                "Expected the resolver to fall back to profile defaults for an invalid stored policy.",
                tested, collected, canEstablish
            )
        }
        if (FamilyPolicyDecisionCode.STORED_POLICY_INVALID_DEFAULTED !in storedCodes ||
            storedResolved.effectivePolicy.profileId != SmartProtectionProfile.BALANCED.name ||
            storedResolved.safeSearchMode != SafeSearchMode.OFF
        ) {
            return finalize(
                ProtectionTestResult.FAILED,
                observed,
                "The resolver did not record the documented default fallback for the invalid stored policy.",
                tested, collected, canEstablish
            )
        }
        if (invalidProfileResolved.isSuccess) {
            return finalize(
                ProtectionTestResult.FAILED,
                observed,
                "Expected an unknown family profile ID to be rejected.",
                tested, collected, canEstablish
            )
        }
        return finalize(ProtectionTestResult.PASSED, observed, null, tested, collected, canEstablish)
    }

    private fun runFamilySafeSearchResolution(): ProtectionTestRunState {
        val active = FamilyPolicyResolver.resolveForProfile(SmartProtectionProfile.FAMILY_SAFE.name)
        val conflict = FamilyPolicyResolver.resolveForProfile(
            profileId = SmartProtectionProfile.BALANCED.name,
            overrides = FamilyPolicyOverrides(
                safeSearchMode = SafeSearchMode.STRICT,
                enabledProviderIds = setOf(
                    FamilyProviderRegistry.GOOGLE_SEARCH_ID,
                    FamilyProviderRegistry.BING_ID,
                    FamilyProviderRegistry.UNLISTED_SEARCH_ID,
                    "unknown_provider"
                ),
                exceptions = FamilyPolicyExceptions(
                    excludedProviderIds = setOf(FamilyProviderRegistry.GOOGLE_SEARCH_ID)
                )
            )
        )
        val noProvider = FamilyPolicyResolver.resolveForProfile(
            profileId = SmartProtectionProfile.BALANCED.name,
            overrides = FamilyPolicyOverrides(
                safeSearchMode = SafeSearchMode.STRICT,
                enabledProviderIds = setOf(FamilyProviderRegistry.YOUTUBE_ID)
            )
        )
        return classifyFamilySafeSearchResolution(active, conflict, noProvider)
    }

    internal fun classifyFamilySafeSearchResolution(
        active: Result<ResolvedFamilyPolicy>,
        conflict: Result<ResolvedFamilyPolicy>,
        noProvider: Result<ResolvedFamilyPolicy>
    ): ProtectionTestRunState {
        val tested = "Fixed synthetic Safe Search policies resolved by FamilyPolicyResolver.resolveForProfile and rewrite targets selected by NetworkPolicyEngine.evaluateSafeRewrite."
        val canEstablish = "Verified search providers resolve to their documented aliases; provider conflicts, unknown or detection-only providers, and missing search providers keep Safe Search off."
        val activePolicy = active.getOrNull()
        val conflictPolicy = conflict.getOrNull()
        val noProviderPolicy = noProvider.getOrNull()
        val context = familyContext()
        val activeGoogle = activePolicy?.let {
            NetworkPolicyEngine.evaluateSafeRewrite(FAMILY_SEARCH_GOOGLE_HOST, context, familyNetworkPolicy(it))
        }
        val activeBing = activePolicy?.let {
            NetworkPolicyEngine.evaluateSafeRewrite(FAMILY_SEARCH_BING_HOST, context, familyNetworkPolicy(it))
        }
        val activeDdg = activePolicy?.let {
            NetworkPolicyEngine.evaluateSafeRewrite(FAMILY_SEARCH_DUCKDUCKGO_HOST, context, familyNetworkPolicy(it))
        }
        val conflictGoogle = conflictPolicy?.let {
            NetworkPolicyEngine.evaluateSafeRewrite(FAMILY_SEARCH_GOOGLE_HOST, context, familyNetworkPolicy(it))
        }
        val conflictBing = conflictPolicy?.let {
            NetworkPolicyEngine.evaluateSafeRewrite(FAMILY_SEARCH_BING_HOST, context, familyNetworkPolicy(it))
        }
        val noProviderGoogle = noProviderPolicy?.let {
            NetworkPolicyEngine.evaluateSafeRewrite(FAMILY_SEARCH_GOOGLE_HOST, context, familyNetworkPolicy(it))
        }
        val observed = "active.mode=${activePolicy?.safeSearchMode?.name ?: "-"} " +
            "active.providers=${activePolicy?.safeSearchTargets?.map { it.providerId }?.sorted()?.joinToString(",") ?: "-"} " +
            "active.google=${activeGoogle?.let(::describeRewrite) ?: "-"} " +
            "active.bing=${activeBing?.let(::describeRewrite) ?: "-"} " +
            "active.duckduckgo=${activeDdg?.let(::describeRewrite) ?: "-"} " +
            "conflict.active=${conflictPolicy?.activeProviderIds?.sorted()?.joinToString(",") ?: "-"} " +
            "conflict.google=${conflictGoogle?.let(::describeRewrite) ?: "-"} " +
            "conflict.bing=${conflictBing?.let(::describeRewrite) ?: "-"} " +
            "noProvider.mode=${noProviderPolicy?.safeSearchMode?.name ?: "-"} " +
            "noProvider.targets=${noProviderPolicy?.safeSearchTargets?.size ?: -1} " +
            "noProvider.decision=${if (noProviderPolicy?.decisions?.any { it.code == FamilyPolicyDecisionCode.SAFE_SEARCH_NO_ACTIVE_PROVIDER } == true) "SAFE_SEARCH_NO_ACTIVE_PROVIDER" else "-"} " +
            "noProvider.google=${noProviderGoogle?.let(::describeRewrite) ?: "-"}"
        val collected = "Observed Safe Search resolution: $observed"
        if (activePolicy == null || conflictPolicy == null || noProviderPolicy == null) {
            return finalize(
                ProtectionTestResult.FAILED,
                observed,
                "Family policy resolution failed for a fixed synthetic Safe Search input.",
                tested, collected, canEstablish
            )
        }
        val expectedAliases = mapOf(
            FamilyProviderRegistry.GOOGLE_SEARCH_ID to "forcesafesearch.google.com",
            FamilyProviderRegistry.BING_ID to "strict.bing.com",
            FamilyProviderRegistry.DUCKDUCKGO_ID to "safe.duckduckgo.com"
        )
        val activeTargets = activePolicy.safeSearchTargets.associate { it.providerId to it.alias }
        if (activePolicy.safeSearchMode != SafeSearchMode.STRICT ||
            activeTargets != expectedAliases ||
            activePolicy.safeSearchTargets.any { it.providerId !in activePolicy.activeProviderIds || it.isBestEffort }
        ) {
            return finalize(
                ProtectionTestResult.FAILED,
                observed,
                "Expected strict Safe Search with the documented verified search provider aliases.",
                tested, collected, canEstablish
            )
        }
        if (activeGoogle == null || activeBing == null || activeDdg == null ||
            rewriteAlias(activeGoogle) != "forcesafesearch.google.com" ||
            rewriteProvider(activeGoogle) != FamilyProviderRegistry.GOOGLE_SEARCH_ID ||
            rewriteAlias(activeBing) != "strict.bing.com" ||
            rewriteAlias(activeDdg) != "safe.duckduckgo.com"
        ) {
            return finalize(
                ProtectionTestResult.FAILED,
                observed,
                "Expected the production policy engine to select the verified Safe Search alias for each active search provider.",
                tested, collected, canEstablish
            )
        }
        val conflictCodes = conflictPolicy.decisions.map { it.code }
        if (conflictPolicy.activeProviderIds != setOf(FamilyProviderRegistry.BING_ID) ||
            FamilyPolicyDecisionCode.CONFLICT_EXCLUSION_WINS !in conflictCodes ||
            FamilyPolicyDecisionCode.UNKNOWN_ENABLED_PROVIDER_DROPPED !in conflictCodes ||
            FamilyPolicyDecisionCode.DETECTION_ONLY_PROVIDER_DROPPED !in conflictCodes ||
            conflictPolicy.safeSearchTargets.map { it.providerId } != listOf(FamilyProviderRegistry.BING_ID) ||
            rewriteSkippedState(conflictGoogle) != FamilyRewriteDiagnosticState.PROVIDER_EXCLUDED_OR_NOT_SELECTED ||
            rewriteAlias(conflictBing) != "strict.bing.com"
        ) {
            return finalize(
                ProtectionTestResult.FAILED,
                observed,
                "Expected the synthetic provider conflict to exclude Google, keep Bing active, and drop unknown or detection-only providers.",
                tested, collected, canEstablish
            )
        }
        if (noProviderPolicy.safeSearchMode != SafeSearchMode.OFF ||
            noProviderPolicy.safeSearchTargets.isNotEmpty() ||
            FamilyPolicyDecisionCode.SAFE_SEARCH_NO_ACTIVE_PROVIDER !in noProviderPolicy.decisions.map { it.code } ||
            noProviderGoogle !is SafeRewriteEvaluation.Skipped
        ) {
            return finalize(
                ProtectionTestResult.FAILED,
                observed,
                "Expected Safe Search to stay off when no search provider is active and to select no rewrite target.",
                tested, collected, canEstablish
            )
        }
        return finalize(ProtectionTestResult.PASSED, observed, null, tested, collected, canEstablish)
    }

    private fun runFamilyYoutubeRestriction(): ProtectionTestRunState {
        val familySafe = FamilyPolicyResolver.resolveForProfile(SmartProtectionProfile.FAMILY_SAFE.name)
        val strict = FamilyPolicyResolver.resolveForProfile(
            profileId = SmartProtectionProfile.BALANCED.name,
            overrides = FamilyPolicyOverrides(youtubeRestrictionMode = YouTubeRestrictedMode.STRICT)
        )
        val off = FamilyPolicyResolver.resolveForProfile(SmartProtectionProfile.BALANCED.name)
        val excluded = FamilyPolicyResolver.resolveForProfile(
            profileId = SmartProtectionProfile.BALANCED.name,
            overrides = FamilyPolicyOverrides(
                youtubeRestrictionMode = YouTubeRestrictedMode.STRICT,
                enabledProviderIds = setOf(
                    FamilyProviderRegistry.YOUTUBE_ID,
                    FamilyProviderRegistry.GOOGLE_SEARCH_ID
                ),
                exceptions = FamilyPolicyExceptions(
                    excludedProviderIds = setOf(FamilyProviderRegistry.YOUTUBE_ID)
                )
            )
        )
        return classifyFamilyYoutubeRestriction(familySafe, strict, off, excluded)
    }

    internal fun classifyFamilyYoutubeRestriction(
        familySafe: Result<ResolvedFamilyPolicy>,
        strict: Result<ResolvedFamilyPolicy>,
        off: Result<ResolvedFamilyPolicy>,
        excluded: Result<ResolvedFamilyPolicy>
    ): ProtectionTestRunState {
        val tested = "Fixed synthetic YouTube restriction policies resolved by FamilyPolicyResolver.resolveForProfile and rewrite targets selected by NetworkPolicyEngine.evaluateSafeRewrite."
        val canEstablish = "Moderate and strict YouTube modes resolve to the documented aliases, while off or excluded YouTube providers select no rewrite target."
        val familySafePolicy = familySafe.getOrNull()
        val strictPolicy = strict.getOrNull()
        val offPolicy = off.getOrNull()
        val excludedPolicy = excluded.getOrNull()
        val context = familyContext()
        val moderateRewrite = familySafePolicy?.let {
            NetworkPolicyEngine.evaluateSafeRewrite(FAMILY_YOUTUBE_HOST, context, familyNetworkPolicy(it))
        }
        val strictRewrite = strictPolicy?.let {
            NetworkPolicyEngine.evaluateSafeRewrite(FAMILY_YOUTUBE_HOST, context, familyNetworkPolicy(it))
        }
        val offRewrite = offPolicy?.let {
            NetworkPolicyEngine.evaluateSafeRewrite(FAMILY_YOUTUBE_HOST, context, familyNetworkPolicy(it))
        }
        val excludedRewrite = excludedPolicy?.let {
            NetworkPolicyEngine.evaluateSafeRewrite(FAMILY_YOUTUBE_HOST, context, familyNetworkPolicy(it))
        }
        val observed = "familySafe.mode=${familySafePolicy?.youtubeRestrictionMode?.name ?: "-"} " +
            "familySafe.alias=${familySafePolicy?.youtubeTarget?.alias ?: "-"} " +
            "familySafe.rewrite=${moderateRewrite?.let(::describeRewrite) ?: "-"} " +
            "strict.mode=${strictPolicy?.youtubeRestrictionMode?.name ?: "-"} " +
            "strict.alias=${strictPolicy?.youtubeTarget?.alias ?: "-"} " +
            "strict.rewrite=${strictRewrite?.let(::describeRewrite) ?: "-"} " +
            "off.mode=${offPolicy?.youtubeRestrictionMode?.name ?: "-"} " +
            "off.target=${offPolicy?.youtubeTarget?.alias ?: "-"} " +
            "off.rewrite=${offRewrite?.let(::describeRewrite) ?: "-"} " +
            "excluded.mode=${excludedPolicy?.youtubeRestrictionMode?.name ?: "-"} " +
            "excluded.active=${excludedPolicy?.activeProviderIds?.sorted()?.joinToString(",") ?: "-"} " +
            "excluded.rewrite=${excludedRewrite?.let(::describeRewrite) ?: "-"}"
        val collected = "Observed YouTube restriction resolution: $observed"
        if (familySafePolicy == null || strictPolicy == null || offPolicy == null || excludedPolicy == null) {
            return finalize(
                ProtectionTestResult.FAILED,
                observed,
                "Family policy resolution failed for a fixed synthetic YouTube restriction input.",
                tested, collected, canEstablish
            )
        }
        val familySafeTarget = familySafePolicy.youtubeTarget
        if (familySafePolicy.youtubeRestrictionMode != YouTubeRestrictedMode.MODERATE ||
            familySafeTarget == null ||
            familySafeTarget.alias != "restrictmoderate.youtube.com" ||
            familySafeTarget.providerId != FamilyProviderRegistry.YOUTUBE_ID ||
            rewriteAlias(moderateRewrite) != "restrictmoderate.youtube.com" ||
            rewriteLabel(moderateRewrite) != "YouTube Moderate"
        ) {
            return finalize(
                ProtectionTestResult.FAILED,
                observed,
                "Expected the family-safe default to resolve and select the moderate YouTube alias.",
                tested, collected, canEstablish
            )
        }
        if (strictPolicy.youtubeRestrictionMode != YouTubeRestrictedMode.STRICT ||
            strictPolicy.youtubeTarget?.alias != "restrict.youtube.com" ||
            rewriteAlias(strictRewrite) != "restrict.youtube.com" ||
            rewriteProvider(strictRewrite) != FamilyProviderRegistry.YOUTUBE_ID
        ) {
            return finalize(
                ProtectionTestResult.FAILED,
                observed,
                "Expected the strict YouTube override to resolve and select the strict alias.",
                tested, collected, canEstablish
            )
        }
        if (offPolicy.youtubeRestrictionMode != YouTubeRestrictedMode.OFF ||
            offPolicy.youtubeTarget != null ||
            FamilyPolicyDecisionCode.YOUTUBE_DISABLED !in offPolicy.decisions.map { it.code } ||
            offRewrite !is SafeRewriteEvaluation.Skipped
        ) {
            return finalize(
                ProtectionTestResult.FAILED,
                observed,
                "Expected YouTube restriction off to have no target and select no rewrite.",
                tested, collected, canEstablish
            )
        }
        val excludedCodes = excludedPolicy.decisions.map { it.code }
        if (excludedPolicy.youtubeRestrictionMode != YouTubeRestrictedMode.OFF ||
            excludedPolicy.youtubeTarget != null ||
            excludedPolicy.activeProviderIds != setOf(FamilyProviderRegistry.GOOGLE_SEARCH_ID) ||
            FamilyPolicyDecisionCode.CONFLICT_EXCLUSION_WINS !in excludedCodes ||
            FamilyPolicyDecisionCode.YOUTUBE_NO_ACTIVE_PROVIDER !in excludedCodes ||
            rewriteSkippedState(excludedRewrite) != FamilyRewriteDiagnosticState.PROVIDER_EXCLUDED_OR_NOT_SELECTED
        ) {
            return finalize(
                ProtectionTestResult.FAILED,
                observed,
                "Expected an excluded YouTube provider to keep restriction off and select no rewrite.",
                tested, collected, canEstablish
            )
        }
        return finalize(ProtectionTestResult.PASSED, observed, null, tested, collected, canEstablish)
    }

    private fun syntheticAdultSnapshot(
        owners: Map<String, AdRuleMatchMeta>,
        adultLoadComplete: Boolean = true
    ): AdBlockMatcherSnapshot {
        val metas = owners.values.distinct()
        return AdBlockMatcherSnapshot(
            blockedDomains = emptySet(),
            exceptionDomains = emptySet(),
            adultBlockedDomains = owners.keys,
            adultOwnerListIndex = owners.mapValues { (_, meta) -> metas.indexOf(meta).toByte() },
            adultOwnerListMeta = metas,
            adultLoadComplete = adultLoadComplete,
            adultComplete = adultLoadComplete
        )
    }

    private fun runFamilyAdultContentFiltering(): ProtectionTestRunState {
        val active = FamilyPolicyResolver.resolveForProfile(
            profileId = SmartProtectionProfile.BALANCED.name,
            overrides = FamilyPolicyOverrides(
                adultContentFiltering = AdultContentFilteringConfig(
                    isEnabled = true,
                    mode = AdultContentFilterMode.FILTER,
                    filterListIds = setOf(FAMILY_ADULT_LIST_ID)
                ),
                exceptions = FamilyPolicyExceptions(
                    allowedDomains = setOf(FAMILY_ADULT_EXCEPTION)
                )
            )
        )
        val emptyConfig = FamilyPolicyResolver.resolveForProfile(
            profileId = SmartProtectionProfile.BALANCED.name,
            overrides = FamilyPolicyOverrides(
                adultContentFiltering = AdultContentFilteringConfig(
                    isEnabled = true,
                    mode = AdultContentFilterMode.FILTER,
                    filterListIds = emptySet()
                )
            )
        )
        val basePolicy = FamilyProtectionPolicy(
            profileId = SmartProtectionProfile.BALANCED.name,
            enabledProviderIds = FamilyProviderRegistry.DEFAULT_ENABLED_PROVIDER_IDS
        )
        val nonAdultListRejected = FamilyPolicyValidator.validate(
            basePolicy.copy(
                adultContentFiltering = AdultContentFilteringConfig(
                    isEnabled = true,
                    mode = AdultContentFilterMode.FILTER,
                    filterListIds = setOf("oisd_big")
                )
            )
        )
        return classifyFamilyAdultContentFiltering(active, emptyConfig, nonAdultListRejected)
    }

    internal fun classifyFamilyAdultContentFiltering(
        active: Result<ResolvedFamilyPolicy>,
        emptyConfig: Result<ResolvedFamilyPolicy>,
        nonAdultListRejected: Result<FamilyProtectionPolicy>
    ): ProtectionTestRunState {
        val tested = "Fixed synthetic adult-content policies resolved by FamilyPolicyResolver and evaluated by AdultContentFilterEvaluator with a controlled matcher snapshot."
        val canEstablish = "A selected adult filter list blocks with provenance, family exceptions allow, and missing, incomplete, or non-matching evidence fails open; empty or non-adult configuration is rejected."
        val activePolicy = active.getOrNull()
        val emptyPolicy = emptyConfig.getOrNull()
        val observedBase = buildString {
            append("active.mode=").append(activePolicy?.adultContentFiltering?.mode?.name ?: "-")
            append(" active.listIds=").append(activePolicy?.adultContentFiltering?.filterListIds?.joinToString(",") ?: "-")
            append(" emptyConfig.mode=").append(emptyPolicy?.adultContentFiltering?.mode?.name ?: "-")
            append(" nonAdultListRejected=").append(nonAdultListRejected.isFailure)
        }
        if (activePolicy == null || emptyPolicy == null) {
            return finalize(
                ProtectionTestResult.FAILED,
                observedBase,
                "Family policy resolution failed for a fixed synthetic adult-content policy.",
                tested,
                "Observed adult-content policy: $observedBase",
                canEstablish
            )
        }
        val selectedMeta = AdRuleMatchMeta(FAMILY_ADULT_LIST_ID, FAMILY_ADULT_LIST_TITLE, AdBlockReason.ADS)
        val otherMeta = AdRuleMatchMeta("other_adult_list", "Other Adult List", AdBlockReason.ADS)
        val mainSnapshot = syntheticAdultSnapshot(
            linkedMapOf(
                FAMILY_ADULT_TARGET to selectedMeta,
                FAMILY_ADULT_EXCEPTION to selectedMeta,
                FAMILY_ADULT_OTHER_TARGET to otherMeta
            )
        )
        val context = familyContext()
        fun evaluate(
            host: String,
            snapshot: AdBlockMatcherSnapshot,
            familyPolicy: ResolvedFamilyPolicy = activePolicy
        ): AdultContentFilterResult = AdultContentFilterEvaluator.evaluate(
            host,
            context,
            familyNetworkPolicy(familyPolicy, snapshot)
        )
        val blocked = evaluate(FAMILY_ADULT_TARGET, mainSnapshot)
        val excepted = evaluate(FAMILY_ADULT_EXCEPTION, mainSnapshot)
        val unselected = evaluate(FAMILY_ADULT_OTHER_TARGET, mainSnapshot)
        val matcherMissing = evaluate(FAMILY_ADULT_TARGET, AdBlockMatcherSnapshot.EMPTY)
        val listMissing = evaluate(
            FAMILY_ADULT_TARGET,
            syntheticAdultSnapshot(mapOf(FAMILY_ADULT_OTHER_TARGET to otherMeta))
        )
        val incompleteLoad = evaluate(
            FAMILY_ADULT_TARGET,
            syntheticAdultSnapshot(mapOf(FAMILY_ADULT_TARGET to selectedMeta), adultLoadComplete = false)
        )
        val noMatch = evaluate(
            FAMILY_ADULT_NO_MATCH_TARGET,
            syntheticAdultSnapshot(mapOf(FAMILY_ADULT_TARGET to selectedMeta))
        )
        val disabledEval = evaluate(FAMILY_ADULT_TARGET, mainSnapshot, emptyPolicy)
        val blockDecision = blocked.blockDecision
        val observed = buildString {
            append("blocked=").append(blocked.outcome.name)
            append(" category=").append(blockDecision?.category?.name ?: "-")
            append(" source=").append(blocked.provenance.source.name)
            append(" listId=").append(blocked.provenance.sourceListId.ifBlank { "-" })
            append(" matchedRule=").append(blocked.provenance.matchedRuleDomain.ifBlank { "-" })
            append("; excepted=").append(excepted.outcome.name)
            append(" exceptionDomain=").append(excepted.matchedExceptionDomain.ifBlank { "-" })
            append("; unselected=").append(unselected.outcome.name)
            append("; matcherMissing=").append(matcherMissing.outcome.name)
            append("; listMissing=").append(listMissing.outcome.name)
            append("; incompleteLoad=").append(incompleteLoad.outcome.name)
            append("; noMatch=").append(noMatch.outcome.name)
            append("; emptyConfig=")
            append(
                if (emptyPolicy.decisions.any { it.code == FamilyPolicyDecisionCode.ADULT_FILTER_DISABLED_MISSING_FILTER_LIST }) {
                    "ADULT_FILTER_DISABLED_MISSING_FILTER_LIST"
                } else {
                    "unexpected"
                }
            )
            append("; disabledEval=").append(disabledEval.outcome.name)
            append("; nonAdultListRejected=").append(nonAdultListRejected.isFailure)
        }
        val collected = "Observed adult-content evaluation: $observed"
        if (activePolicy.adultContentFiltering.mode != AdultContentFilterMode.FILTER ||
            !activePolicy.adultContentFiltering.isEnabled ||
            activePolicy.adultContentFiltering.filterListIds != setOf(FAMILY_ADULT_LIST_ID)
        ) {
            return finalize(
                ProtectionTestResult.FAILED,
                observed,
                "The synthetic adult-content policy did not resolve to the selected filter list.",
                tested, collected, canEstablish
            )
        }
        if (blocked.outcome != AdultFilterOutcome.BLOCK) {
            return finalize(
                ProtectionTestResult.FAILED,
                observed,
                "Expected a BLOCK outcome for the selected adult list, observed ${blocked.outcome.name}.",
                tested, collected, canEstablish
            )
        }
        if (blockDecision == null || blocked.provenance.source == AdRuleSource.UNKNOWN) {
            return inconclusive(
                observed,
                "The BLOCK outcome lacks a block decision or rule provenance.",
                tested, collected, canEstablish
            )
        }
        if (blockDecision.category != PolicyDecision.BlockCategory.ADULT_CONTENT ||
            blockDecision.reason != "Adult Content Filter" ||
            blockDecision.filterListName != FAMILY_ADULT_LIST_TITLE ||
            blocked.provenance.source != AdRuleSource.FILTER_LIST ||
            blocked.provenance.sourceListId != FAMILY_ADULT_LIST_ID ||
            blocked.provenance.sourceListTitle != FAMILY_ADULT_LIST_TITLE ||
            blocked.provenance.matchedRuleDomain != FAMILY_ADULT_TARGET ||
            blocked.blockReason != AdBlockReason.ADS
        ) {
            return finalize(
                ProtectionTestResult.FAILED,
                observed,
                "The adult-content block carried unexpected category, reason, or provenance.",
                tested, collected, canEstablish
            )
        }
        if (excepted.outcome != AdultFilterOutcome.EXCEPTION_ALLOWED ||
            excepted.matchedExceptionDomain != FAMILY_ADULT_EXCEPTION
        ) {
            return finalize(
                ProtectionTestResult.FAILED,
                observed,
                "Expected the family exception domain to allow and report its matched exception.",
                tested, collected, canEstablish
            )
        }
        if (unselected.outcome != AdultFilterOutcome.RULE_NOT_SELECTED ||
            unselected.sourceListId != "other_adult_list" ||
            unselected.matchedRuleDomain != FAMILY_ADULT_OTHER_TARGET
        ) {
            return finalize(
                ProtectionTestResult.FAILED,
                observed,
                "Expected a rule owned by an unselected adult list to stay off with RULE_NOT_SELECTED.",
                tested, collected, canEstablish
            )
        }
        if (matcherMissing.outcome != AdultFilterOutcome.MATCHER_UNAVAILABLE) {
            return finalize(
                ProtectionTestResult.FAILED,
                observed,
                "Expected an empty matcher snapshot to fail open with MATCHER_UNAVAILABLE.",
                tested, collected, canEstablish
            )
        }
        if (listMissing.outcome != AdultFilterOutcome.LIST_EVIDENCE_UNAVAILABLE) {
            return finalize(
                ProtectionTestResult.FAILED,
                observed,
                "Expected missing selected-list evidence to fail open with LIST_EVIDENCE_UNAVAILABLE.",
                tested, collected, canEstablish
            )
        }
        if (incompleteLoad.outcome != AdultFilterOutcome.LIST_EVIDENCE_UNAVAILABLE) {
            return finalize(
                ProtectionTestResult.FAILED,
                observed,
                "Expected an incomplete adult list load to fail open with LIST_EVIDENCE_UNAVAILABLE.",
                tested, collected, canEstablish
            )
        }
        if (noMatch.outcome != AdultFilterOutcome.NO_RULE_MATCH) {
            return finalize(
                ProtectionTestResult.FAILED,
                observed,
                "Expected a host without an adult-list match to return NO_RULE_MATCH.",
                tested, collected, canEstablish
            )
        }
        if (emptyPolicy.adultContentFiltering.mode != AdultContentFilterMode.OFF ||
            emptyPolicy.adultContentFiltering.isEnabled ||
            FamilyPolicyDecisionCode.ADULT_FILTER_DISABLED_MISSING_FILTER_LIST !in emptyPolicy.decisions.map { it.code } ||
            disabledEval.outcome != AdultFilterOutcome.DISABLED
        ) {
            return finalize(
                ProtectionTestResult.FAILED,
                observed,
                "Expected adult-content filtering enabled with no filter list to resolve off and evaluate as DISABLED.",
                tested, collected, canEstablish
            )
        }
        if (nonAdultListRejected.isSuccess) {
            return finalize(
                ProtectionTestResult.FAILED,
                observed,
                "Expected a non-adult filter list to fail adult-content policy validation.",
                tested, collected, canEstablish
            )
        }
        return finalize(ProtectionTestResult.PASSED, observed, null, tested, collected, canEstablish)
    }

    private fun runFamilyReadiness(familyState: FamilyProtectionUiState?): ProtectionTestRunState =
        classifyFamilyReadiness(familyState)

    internal fun classifyFamilyReadiness(familyState: FamilyProtectionUiState?): ProtectionTestRunState {
        val tested = "Current resolved family protection configuration for the active profile."
        val canEstablish = "The active profile has a resolved, valid family policy whose modes, providers, and selected adult filter lists are internally consistent."
        val evidenceType = ProtectionTestEvidenceType.CONFIGURATION_READINESS
        if (familyState == null) {
            return inconclusive(
                "state=absent",
                "Current family protection state is not available to the test runner.",
                tested,
                "Observed state: absent",
                canEstablish,
                evidenceType
            )
        }
        val resolved = familyState.resolvedPolicy
        val observed = "state=${if (familyState.isLoading) "loading" else "loaded"} " +
            "activeProfile=${familyState.activeProfileId} profile=${resolved?.profileId ?: "-"} " +
            "safeSearch=${resolved?.safeSearchMode?.name ?: "-"} " +
            "youtube=${resolved?.youtubeRestrictionMode?.name ?: "-"} " +
            "adult=${resolved?.adultContentFiltering?.mode?.name ?: "-"} " +
            "lists=${resolved?.adultContentFiltering?.filterListIds?.size ?: 0} " +
            "providers=${resolved?.activeProviderIds?.size ?: 0} " +
            "draft=${if (familyState.draftPolicy != null) "pending" else "none"} " +
            "error=${if (familyState.errorMessage != null) "present" else "none"}"
        val collected = "Observed current family protection configuration: $observed"
        if (familyState.isLoading) {
            return inconclusive(observed, "Family protection state is still loading.", tested, collected, canEstablish, evidenceType)
        }
        if (familyState.errorMessage != null) {
            return inconclusive(observed, "The current family protection state reports an error.", tested, collected, canEstablish, evidenceType)
        }
        if (resolved == null) {
            return inconclusive(observed, "No resolved family policy is available for the active profile.", tested, collected, canEstablish, evidenceType)
        }
        if (resolved.profileId != familyState.activeProfileId ||
            resolved.effectivePolicy.profileId != familyState.activeProfileId
        ) {
            return finalize(
                ProtectionTestResult.FAILED,
                observed,
                "The resolved family policy does not match the active profile.",
                tested, collected, canEstablish, evidenceType
            )
        }
        val validated = FamilyPolicyValidator.validate(resolved.effectivePolicy)
        if (validated.isFailure) {
            return finalize(
                ProtectionTestResult.FAILED,
                observed,
                "The current resolved family policy failed production validation.",
                tested, collected, canEstablish, evidenceType
            )
        }
        if (resolved.safeSearchMode != SafeSearchMode.OFF &&
            (resolved.safeSearchTargets.isEmpty() ||
                resolved.safeSearchTargets.any { it.providerId !in resolved.activeProviderIds })
        ) {
            return finalize(
                ProtectionTestResult.FAILED,
                observed,
                "The resolved Safe Search mode has inconsistent provider targets.",
                tested, collected, canEstablish, evidenceType
            )
        }
        if (resolved.youtubeRestrictionMode != YouTubeRestrictedMode.OFF &&
            (resolved.youtubeTarget == null || resolved.youtubeTarget.providerId !in resolved.activeProviderIds)
        ) {
            return finalize(
                ProtectionTestResult.FAILED,
                observed,
                "The resolved YouTube restriction mode has an inconsistent provider target.",
                tested, collected, canEstablish, evidenceType
            )
        }
        if (resolved.adultContentFiltering.mode == AdultContentFilterMode.FILTER &&
            (!resolved.adultContentFiltering.isEnabled || resolved.adultContentFiltering.filterListIds.isEmpty())
        ) {
            return finalize(
                ProtectionTestResult.FAILED,
                observed,
                "The resolved adult-content filter mode is incomplete.",
                tested, collected, canEstablish, evidenceType
            )
        }
        if (resolved.activeProviderIds.any { it in resolved.excludedProviderIds }) {
            return finalize(
                ProtectionTestResult.FAILED,
                observed,
                "The resolved policy enables and excludes the same provider.",
                tested, collected, canEstablish, evidenceType
            )
        }
        if (FamilyProviderRegistry.validationProblems().isNotEmpty()) {
            return finalize(
                ProtectionTestResult.FAILED,
                observed,
                "The production family provider registry failed validation.",
                tested, collected, canEstablish, evidenceType
            )
        }
        return finalize(ProtectionTestResult.PASSED, observed, null, tested, collected, canEstablish, evidenceType)
    }

    private fun describeRewrite(evaluation: SafeRewriteEvaluation): String = when (evaluation) {
        is SafeRewriteEvaluation.Selected ->
            "SELECTED(alias=${evaluation.result.aliasDomain},provider=${evaluation.result.providerId.ifBlank { "-" }},label=${evaluation.result.label.ifBlank { "-" }})"
        is SafeRewriteEvaluation.Skipped ->
            "SKIPPED(state=${evaluation.resolution.state?.name ?: "-"},reason=${evaluation.resolution.reason.ifBlank { "-" }})"
        SafeRewriteEvaluation.None -> "NONE"
    }

    private fun rewriteAlias(evaluation: SafeRewriteEvaluation?): String? =
        (evaluation as? SafeRewriteEvaluation.Selected)?.result?.aliasDomain

    private fun rewriteProvider(evaluation: SafeRewriteEvaluation?): String? =
        (evaluation as? SafeRewriteEvaluation.Selected)?.result?.providerId

    private fun rewriteLabel(evaluation: SafeRewriteEvaluation?): String? =
        (evaluation as? SafeRewriteEvaluation.Selected)?.result?.label

    private fun rewriteSkippedState(evaluation: SafeRewriteEvaluation?): FamilyRewriteDiagnosticState? =
        (evaluation as? SafeRewriteEvaluation.Skipped)?.resolution?.state

    internal data class PolicyExpectation(
        val expectAllowed: Boolean,
        val blockCategory: PolicyDecision.BlockCategory? = null,
        val provenanceSource: AdRuleSource? = null,
        val ruleScope: RuleScope? = null,
        val matchedRuleDomain: String? = null,
        val ruleIdentifier: String? = null,
        val requiredStage: PolicyStage? = null,
        val requirePassthrough: Boolean = false,
        val requireWhitelisted: Boolean = false,
        val requiredReason: String? = null
    )

    private fun describeDecision(decision: PolicyDecision): String = when (decision) {
        is PolicyDecision.Block -> buildString {
            append("BLOCKED")
            append(" category=").append(decision.category.name)
            append(" reason=").append(decision.reason.ifBlank { "-" })
            append(" stage=").append(decision.evidence?.stage?.name ?: "none")
            append(" source=").append(decision.provenance.source.name)
            append(" scope=").append(decision.provenance.ruleScope.name)
            append(" matchedRule=").append(
                decision.provenance.matchedRuleDomain.ifBlank {
                    decision.filterListName.ifBlank { "-" }
                }
            )
            if (decision.provenance.ruleIdentifier.isNotBlank()) {
                append(" ruleId=").append(decision.provenance.ruleIdentifier)
            }
        }
        is PolicyDecision.Allow -> buildString {
            append("ALLOWED")
            append(" reason=").append(decision.reason.ifBlank { "-" })
            append(" stage=").append(decision.evidence?.stage?.name ?: "none")
            append(" passthrough=").append(decision.isPassthrough)
            append(" whitelisted=").append(decision.isWhitelisted)
        }
    }

    internal fun classifyPolicyDecision(
        decision: PolicyDecision,
        expectation: PolicyExpectation,
        tested: String,
        canEstablish: String
    ): ProtectionTestRunState {
        val observed = describeDecision(decision)
        val collected = "Observed policy decision: $observed"

        if (decision.isAllowed != expectation.expectAllowed) {
            val expected = if (expectation.expectAllowed) "ALLOWED" else "BLOCKED"
            val actual = if (decision.isAllowed) "ALLOWED" else "BLOCKED"
            return finalize(
                result = ProtectionTestResult.FAILED,
                observation = observed,
                reason = "Expected a $expected policy decision, but the policy engine returned $actual.",
                tested = tested,
                collected = collected,
                canEstablish = canEstablish
            )
        }

        if (decision is PolicyDecision.Allow) {
            val stage = decision.evidence?.stage
            val exceptions = decision.evidence?.exceptions.orEmpty()
            if (expectation.requiredStage != null) {
                if (decision.evidence == null) {
                    return inconclusive(observed, "The allow decision has no policy stage evidence.", tested, collected, canEstablish)
                }
                val stageMatches = stage == expectation.requiredStage
                val exceptionMatches = expectation.requiredStage == PolicyStage.WEBSITE_RULE &&
                    exceptions.any { it.kind == PolicyExceptionKind.WEBSITE_ALLOW_RULE }
                if (!stageMatches && !exceptionMatches) {
                    return finalize(
                        result = ProtectionTestResult.FAILED,
                        observation = observed,
                        reason = "Expected policy stage ${expectation.requiredStage.name}, observed ${stage?.name ?: "none"}.",
                        tested = tested,
                        collected = collected,
                        canEstablish = canEstablish
                    )
                }
            }
            if (expectation.requirePassthrough) {
                if (!decision.isPassthrough) {
                    return finalize(
                        result = ProtectionTestResult.FAILED,
                        observation = observed,
                        reason = "Expected a passthrough allow decision, but passthrough was not recorded.",
                        tested = tested,
                        collected = collected,
                        canEstablish = canEstablish
                    )
                }
                if (exceptions.none { it.kind == PolicyExceptionKind.ESSENTIAL_PASSTHROUGH }) {
                    return inconclusive(observed, "The passthrough allow decision lacks passthrough exception evidence.", tested, collected, canEstablish)
                }
            }
            if (expectation.requireWhitelisted) {
                if (!decision.isWhitelisted) {
                    return finalize(
                        result = ProtectionTestResult.FAILED,
                        observation = observed,
                        reason = "Expected an explicitly whitelisted allow decision.",
                        tested = tested,
                        collected = collected,
                        canEstablish = canEstablish
                    )
                }
                if (exceptions.none { it.kind == PolicyExceptionKind.WEBSITE_ALLOW_RULE }) {
                    return inconclusive(observed, "The whitelist allow decision lacks allow-rule exception evidence.", tested, collected, canEstablish)
                }
            }
            if (expectation.requiredReason != null) {
                if (decision.reason.isBlank()) {
                    return inconclusive(observed, "The allow decision has no reason text.", tested, collected, canEstablish)
                }
                if (decision.reason != expectation.requiredReason) {
                    return finalize(
                        result = ProtectionTestResult.FAILED,
                        observation = observed,
                        reason = "Expected reason '${expectation.requiredReason}', observed '${decision.reason}'.",
                        tested = tested,
                        collected = collected,
                        canEstablish = canEstablish
                    )
                }
            }
            return finalize(ProtectionTestResult.PASSED, observed, null, tested, collected, canEstablish)
        }

        val block = decision as PolicyDecision.Block
        if (expectation.blockCategory != null) {
            if (block.category == PolicyDecision.BlockCategory.GENERIC &&
                expectation.blockCategory != PolicyDecision.BlockCategory.GENERIC
            ) {
                return inconclusive(observed, "The block decision has only a generic category.", tested, collected, canEstablish)
            }
            if (block.category != expectation.blockCategory) {
                return finalize(
                    result = ProtectionTestResult.FAILED,
                    observation = observed,
                    reason = "Expected block category ${expectation.blockCategory.name}, observed ${block.category.name}.",
                    tested = tested,
                    collected = collected,
                    canEstablish = canEstablish
                )
            }
        }
        if (block.reason.isBlank()) {
            return inconclusive(observed, "The block decision has no reason text.", tested, collected, canEstablish)
        }
        if (expectation.requiredStage != null) {
            if (block.evidence == null) {
                return inconclusive(observed, "The block decision has no policy stage evidence.", tested, collected, canEstablish)
            }
            if (block.evidence.stage != expectation.requiredStage) {
                return finalize(
                    result = ProtectionTestResult.FAILED,
                    observation = observed,
                    reason = "Expected policy stage ${expectation.requiredStage.name}, observed ${block.evidence.stage?.name ?: "none"}.",
                    tested = tested,
                    collected = collected,
                    canEstablish = canEstablish
                )
            }
        }
        if (expectation.provenanceSource != null) {
            if (block.provenance.source == AdRuleSource.UNKNOWN) {
                return inconclusive(observed, "The block decision has no rule provenance.", tested, collected, canEstablish)
            }
            if (block.provenance.source != expectation.provenanceSource) {
                return finalize(
                    result = ProtectionTestResult.FAILED,
                    observation = observed,
                    reason = "Expected rule source ${expectation.provenanceSource.name}, observed ${block.provenance.source.name}.",
                    tested = tested,
                    collected = collected,
                    canEstablish = canEstablish
                )
            }
        }
        if (expectation.ruleScope != null) {
            val scope = block.provenance.ruleScope
            if (expectation.ruleScope != RuleScope.NOT_APPLICABLE &&
                (scope == RuleScope.UNKNOWN || scope == RuleScope.NOT_APPLICABLE)
            ) {
                return inconclusive(observed, "The block decision has no rule scope evidence.", tested, collected, canEstablish)
            }
            if (scope != expectation.ruleScope) {
                return finalize(
                    result = ProtectionTestResult.FAILED,
                    observation = observed,
                    reason = "Expected rule scope ${expectation.ruleScope.name}, observed ${scope.name}.",
                    tested = tested,
                    collected = collected,
                    canEstablish = canEstablish
                )
            }
        }
        if (expectation.matchedRuleDomain != null) {
            if (block.provenance.matchedRuleDomain.isBlank()) {
                return inconclusive(observed, "The block decision has no matched rule domain.", tested, collected, canEstablish)
            }
            if (block.provenance.matchedRuleDomain != expectation.matchedRuleDomain) {
                return finalize(
                    result = ProtectionTestResult.FAILED,
                    observation = observed,
                    reason = "Expected matched rule domain ${expectation.matchedRuleDomain}, observed ${block.provenance.matchedRuleDomain}.",
                    tested = tested,
                    collected = collected,
                    canEstablish = canEstablish
                )
            }
        }
        if (expectation.ruleIdentifier != null) {
            if (block.provenance.ruleIdentifier.isBlank()) {
                return inconclusive(observed, "The block decision has no rule identifier.", tested, collected, canEstablish)
            }
            if (block.provenance.ruleIdentifier != expectation.ruleIdentifier) {
                return finalize(
                    result = ProtectionTestResult.FAILED,
                    observation = observed,
                    reason = "Expected rule identifier ${expectation.ruleIdentifier}, observed ${block.provenance.ruleIdentifier}.",
                    tested = tested,
                    collected = collected,
                    canEstablish = canEstablish
                )
            }
        }
        if (expectation.requiredReason != null && block.reason != expectation.requiredReason) {
            return finalize(
                result = ProtectionTestResult.FAILED,
                observation = observed,
                reason = "Expected reason '${expectation.requiredReason}', observed '${block.reason}'.",
                tested = tested,
                collected = collected,
                canEstablish = canEstablish
            )
        }
        return finalize(ProtectionTestResult.PASSED, observed, null, tested, collected, canEstablish)
    }

    private fun classifyFilterMatch(match: AdLookupResult): ProtectionTestRunState {
        val tested = "Fixed synthetic host $FILTER_TARGET against a minimal filter-list AdBlockMatcherSnapshot via matchBlockedRule."
        val canEstablish = "The production filter matcher returns the synthetic list, reason, and domain provenance."
        val observed = buildString {
            append(if (match.isBlocked) "BLOCKED" else "ALLOWED")
            append(" matchedRule=").append(match.matchedRuleDomain.ifBlank { "-" })
            append(" list=").append(match.filterListTitle.ifBlank { "-" })
            append(" listId=").append(match.provenance.sourceListId.ifBlank { "-" })
            append(" reason=").append(match.blockReason.name)
            append(" source=").append(match.provenance.source.name)
        }
        val collected = "Observed matcher result: $observed"
        if (!match.isBlocked) {
            return finalize(
                ProtectionTestResult.FAILED,
                observed,
                "Expected the filter matcher to block the synthetic host, but it allowed it.",
                tested, collected, canEstablish
            )
        }
        if (match.provenance.source == AdRuleSource.UNKNOWN) {
            return inconclusive(observed, "The matcher returned no list provenance.", tested, collected, canEstablish)
        }
        if (match.provenance.source != AdRuleSource.FILTER_LIST) {
            return finalize(
                ProtectionTestResult.FAILED,
                observed,
                "Expected FILTER_LIST provenance, observed ${match.provenance.source.name}.",
                tested, collected, canEstablish
            )
        }
        if (match.matchedRuleDomain.isBlank() || match.provenance.sourceListId.isBlank()) {
            return inconclusive(observed, "The matcher result is missing the matched domain or list ID.", tested, collected, canEstablish)
        }
        if (match.matchedRuleDomain != FILTER_TARGET || match.provenance.sourceListId != FILTER_LIST_ID) {
            return finalize(
                ProtectionTestResult.FAILED,
                observed,
                "The matcher result did not match the synthetic domain and list.",
                tested, collected, canEstablish
            )
        }
        if (match.blockReason != AdBlockReason.TRACKER || match.filterListTitle != FILTER_LIST_TITLE) {
            return finalize(
                ProtectionTestResult.FAILED,
                observed,
                "Expected the synthetic tracker reason and list title.",
                tested, collected, canEstablish
            )
        }
        return finalize(ProtectionTestResult.PASSED, observed, null, tested, collected, canEstablish)
    }

    private fun inconclusive(
        observed: String,
        reason: String,
        tested: String,
        collected: String,
        canEstablish: String,
        evidenceType: ProtectionTestEvidenceType = ProtectionTestEvidenceType.SYNTHETIC_DECISION
    ): ProtectionTestRunState = finalize(
        result = ProtectionTestResult.INCONCLUSIVE,
        observation = observed,
        reason = reason,
        tested = tested,
        collected = collected,
        canEstablish = canEstablish,
        evidenceType = evidenceType
    )

    private fun finalize(
        result: ProtectionTestResult,
        observation: String,
        reason: String?,
        tested: String,
        collected: String,
        canEstablish: String,
        evidenceType: ProtectionTestEvidenceType = ProtectionTestEvidenceType.SYNTHETIC_DECISION
    ): ProtectionTestRunState = ProtectionTestRunState(
        result = result,
        actualObservation = observation,
        reason = reason,
        evidence = ProtectionTestEvidence(
            type = evidenceType,
            enforcementOutcome = if (evidenceType == ProtectionTestEvidenceType.CONFIGURATION_READINESS) {
                EnforcementOutcome.NOT_APPLICABLE
            } else {
                EnforcementOutcome.DECISION_ONLY
            },
            tested = tested,
            collected = collected,
            canEstablish = canEstablish,
            cannotEstablish = when (evidenceType) {
                ProtectionTestEvidenceType.SYNTHETIC_PARSER -> PARSER_CANNOT_ESTABLISH
                ProtectionTestEvidenceType.CONFIGURATION_READINESS -> FAMILY_READINESS_CANNOT_ESTABLISH
                else -> CANNOT_ESTABLISH
            },
            explanation = when (evidenceType) {
                ProtectionTestEvidenceType.SYNTHETIC_PARSER -> SYNTHETIC_PARSER_EXPLANATION
                ProtectionTestEvidenceType.CONFIGURATION_READINESS -> FAMILY_READINESS_EXPLANATION
                else -> SYNTHETIC_EXPLANATION
            },
            independentConfirmationValidated = false
        )
    )
}

/**
 * Runs one allowlisted scenario and always returns a terminal state.
 * Cancellation and exceptions are captured so the UI never stays in RUNNING.
 */
suspend fun runProtectionTestScenario(
    scenarioId: String,
    familyState: FamilyProtectionUiState? = null,
    executor: (String) -> ProtectionTestRunState = { desiredId ->
        ProtectionTestExecutor.execute(desiredId, familyState)
    }
): ProtectionTestRunState = try {
    withContext(Dispatchers.Default) { executor(scenarioId) }
} catch (cancelled: CancellationException) {
    ProtectionTestRunState(
        result = ProtectionTestResult.CANCELLED,
        reason = "Test run was cancelled."
    )
} catch (failure: Throwable) {
    ProtectionTestRunState(
        result = ProtectionTestResult.ERROR,
        reason = "Test run failed: ${failure.javaClass.simpleName}."
    )
}
