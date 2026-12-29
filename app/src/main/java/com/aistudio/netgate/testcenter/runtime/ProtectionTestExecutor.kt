package com.aistudio.netgate.testcenter.runtime

import com.aistudio.netgate.data.local.WebsiteRuleEntity
import com.aistudio.netgate.data.local.WebsiteRuleType
import com.aistudio.netgate.data.model.AdBlockReason
import com.aistudio.netgate.data.model.AdRuleSource
import com.aistudio.netgate.data.model.DnsTransportMode
import com.aistudio.netgate.data.model.EnforcementOutcome
import com.aistudio.netgate.data.model.FirewallPreferencesState
import com.aistudio.netgate.data.model.RuleScope
import com.aistudio.netgate.data.model.WebsiteFilterMode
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
import com.aistudio.netgate.service.policy.NetworkPolicy
import com.aistudio.netgate.service.policy.NetworkPolicyEngine
import com.aistudio.netgate.service.policy.PolicyContext
import com.aistudio.netgate.service.policy.PolicyDecision
import com.aistudio.netgate.service.policy.PolicyExceptionKind
import com.aistudio.netgate.service.policy.PolicyStage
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
        SNI_FAIL_OPEN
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

    private const val CANNOT_ESTABLISH =
        "Network traffic prevention. A matching policy BLOCKED decision does not prove that network traffic was prevented."
    private const val PARSER_CANNOT_ESTABLISH =
        "Live network traffic, DNS resolution, or remote delivery prevention. Synthetic packet bytes are never sent, and a parser result does not prove live traffic behavior or prevention."
    private const val SYNTHETIC_EXPLANATION =
        "Synthetic policy check with fixed reserved inputs. This is not a live protection test."
    private const val SYNTHETIC_PARSER_EXPLANATION =
        "Synthetic parser check with fixed packet bytes. This is not a live protection test."

    fun isExecutable(scenarioId: String): Boolean = scenarioId in executableIds

    fun execute(scenarioId: String): ProtectionTestRunState {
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
            enforcementOutcome = EnforcementOutcome.DECISION_ONLY,
            tested = tested,
            collected = collected,
            canEstablish = canEstablish,
            cannotEstablish = if (evidenceType == ProtectionTestEvidenceType.SYNTHETIC_PARSER) {
                PARSER_CANNOT_ESTABLISH
            } else {
                CANNOT_ESTABLISH
            },
            explanation = if (evidenceType == ProtectionTestEvidenceType.SYNTHETIC_PARSER) {
                SYNTHETIC_PARSER_EXPLANATION
            } else {
                SYNTHETIC_EXPLANATION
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
    executor: (String) -> ProtectionTestRunState = ProtectionTestExecutor::execute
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
