package com.aistudio.netgate.testcenter.runtime

import com.aistudio.netgate.data.local.WebsiteRuleEntity
import com.aistudio.netgate.data.local.WebsiteRuleType
import com.aistudio.netgate.data.model.AdBlockReason
import com.aistudio.netgate.data.model.AdRuleSource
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
 * In-app runner for the six synthetic AdBlock policy checks.
 *
 * It only calls existing production policy engines with fixed, reserved `.test` inputs.
 * It never opens a socket, downloads data, persists results, or changes production policy.
 */
object ProtectionTestExecutor {

    const val DOMAIN_BLOCK_MATCH = "synthetic_domain_block_match"
    const val ALLOW_BLOCK_PRECEDENCE = "synthetic_allow_block_precedence"
    const val ESSENTIAL_PASSTHROUGH = "synthetic_essential_passthrough"
    const val FILTER_LIST_MATCH = "synthetic_filter_list_match"
    const val GLOBAL_CUSTOM_RULE = "synthetic_global_custom_rule"
    const val APP_ATTRIBUTION_FAILSAFE = "synthetic_app_attribution_failsafe"

    /** Fixed allowlist. UI input can never add a test, hostname, or package name. */
    val executableIds: Set<String> = setOf(
        DOMAIN_BLOCK_MATCH,
        ALLOW_BLOCK_PRECEDENCE,
        ESSENTIAL_PASSTHROUGH,
        FILTER_LIST_MATCH,
        GLOBAL_CUSTOM_RULE,
        APP_ATTRIBUTION_FAILSAFE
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

    private const val CANNOT_ESTABLISH =
        "Network traffic prevention. A matching policy BLOCKED decision does not prove that network traffic was prevented."
    private const val SYNTHETIC_EXPLANATION =
        "Synthetic policy check with fixed reserved inputs. This is not a live protection test."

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
        canEstablish: String
    ): ProtectionTestRunState = finalize(
        result = ProtectionTestResult.INCONCLUSIVE,
        observation = observed,
        reason = reason,
        tested = tested,
        collected = collected,
        canEstablish = canEstablish
    )

    private fun finalize(
        result: ProtectionTestResult,
        observation: String,
        reason: String?,
        tested: String,
        collected: String,
        canEstablish: String
    ): ProtectionTestRunState = ProtectionTestRunState(
        result = result,
        actualObservation = observation,
        reason = reason,
        evidence = ProtectionTestEvidence(
            type = ProtectionTestEvidenceType.SYNTHETIC_DECISION,
            enforcementOutcome = EnforcementOutcome.DECISION_ONLY,
            tested = tested,
            collected = collected,
            canEstablish = canEstablish,
            cannotEstablish = CANNOT_ESTABLISH,
            explanation = SYNTHETIC_EXPLANATION,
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
