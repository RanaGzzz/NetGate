package com.aistudio.netgate

import com.aistudio.netgate.data.model.AdRuleSource
import com.aistudio.netgate.data.model.EnforcementOutcome
import com.aistudio.netgate.data.model.FamilyPolicyResolver
import com.aistudio.netgate.data.model.RuleScope
import com.aistudio.netgate.data.model.SmartProtectionProfile
import com.aistudio.netgate.service.AdBlockMatcherSnapshot
import com.aistudio.netgate.service.AppAttributionResolver
import com.aistudio.netgate.service.AppAttributionType
import com.aistudio.netgate.service.policy.NetworkPolicy
import com.aistudio.netgate.service.policy.NetworkPolicyEngine
import com.aistudio.netgate.service.policy.PolicyContext
import com.aistudio.netgate.service.policy.PolicyDecision
import com.aistudio.netgate.service.policy.PolicyDecisionEvidence
import com.aistudio.netgate.service.policy.PolicyStage
import com.aistudio.netgate.testcenter.runtime.ProtectionTestExecutor
import com.aistudio.netgate.testcenter.runtime.ProtectionTestExecutor.PolicyExpectation
import com.aistudio.netgate.testcenter.runtime.ProtectionTestExecutor.classifyPolicyDecision
import com.aistudio.netgate.testcenter.runtime.runProtectionTestScenario
import com.aistudio.netgate.ui.FamilyProtectionUiState
import com.aistudio.netgate.ui.ProtectionTestEvidenceType
import com.aistudio.netgate.ui.ProtectionTestResult
import com.aistudio.netgate.ui.ProtectionTestRunState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProtectionTestExecutorTest {

    private val expectedObservation = mapOf(
        ProtectionTestExecutor.DOMAIN_BLOCK_MATCH to listOf(
            "BLOCKED",
            "category=WEBSITE_BLOCKLIST",
            "stage=WEBSITE_RULE",
            "source=CUSTOM_RULE",
            "scope=GLOBAL",
            "matchedRule=ads.synthetic-policy.test",
            "reason=Website Blocklist"
        ),
        ProtectionTestExecutor.ALLOW_BLOCK_PRECEDENCE to listOf(
            "specific=BLOCKED",
            "tie=ALLOWED",
            "stage=WEBSITE_RULE",
            "whitelisted=true"
        ),
        ProtectionTestExecutor.ESSENTIAL_PASSTHROUGH to listOf(
            "ALLOWED",
            "stage=ESSENTIAL_PASSTHROUGH",
            "passthrough=true",
            "reason=Essential Passthrough"
        ),
        ProtectionTestExecutor.FILTER_LIST_MATCH to listOf(
            "BLOCKED",
            "matchedRule=tracker.synthetic-filter.test",
            "list=Synthetic Filter List",
            "listId=synthetic_filter_list",
            "reason=TRACKER",
            "source=FILTER_LIST"
        ),
        ProtectionTestExecutor.GLOBAL_CUSTOM_RULE to listOf(
            "BLOCKED",
            "category=AD_TRACKER",
            "stage=AD_TRACKER",
            "source=CUSTOM_RULE",
            "scope=GLOBAL",
            "ruleId=custom_ad_rule:synthetic_rule_1"
        ),
        ProtectionTestExecutor.APP_ATTRIBUTION_FAILSAFE to listOf(
            "SHARED_UID=ALLOWED",
            "UNKNOWN=ALLOWED",
            "UNRESOLVED=ALLOWED",
            "EXACT(synthetic)=BLOCKED",
            "source=CUSTOM_RULE",
            "scope=APP_SPECIFIC",
            "ruleId=custom_ad_rule:synthetic_app_rule_1"
        ),
        ProtectionTestExecutor.DNS_PARSER to listOf(
            "ipv4.domain=ads.synthetic-dns.test",
            "ipv4.qtype=1",
            "ipv4.isIpv6=false",
            "ipv4.dstPort=53",
            "ipv6.domain=ads.synthetic-dns-v6.test",
            "ipv6.qtype=28",
            "ipv6.isIpv6=true",
            "ipv6.dstPort=53"
        ),
        ProtectionTestExecutor.DNS_BLOCK_POLICY to listOf(
            "outcome=BLOCKED",
            "category=WEBSITE_BLOCKLIST",
            "source=CUSTOM_RULE",
            "scope=GLOBAL",
            "matchedRule=ads.synthetic-dns.test",
            "response=QR:1/RCODE:3/ANCOUNT:0"
        ),
        ProtectionTestExecutor.DNS_QUIC_DOWNGRADE to listOf(
            "outcome=QUIC_DOWNGRADED",
            "response=QR:1/RCODE:0/ANCOUNT:0"
        ),
        ProtectionTestExecutor.DNS_FAIL_OPEN to listOf(
            "truncated=rejected",
            "nonUdp=rejected",
            "responseQr=rejected",
            "compressedPointer=rejected",
            "wrongPort=rejected"
        ),
        ProtectionTestExecutor.SNI_BLOCK_MATCH to listOf(
            "host=tracker.synthetic-sni.test",
            "status=BLOCKED",
            "ipVersion=4",
            "source=FILTER_LIST",
            "listId=synthetic_sni_list",
            "list=Synthetic SNI List",
            "reason=TRACKER",
            "matchedRule=tracker.synthetic-sni.test"
        ),
        ProtectionTestExecutor.SNI_ALLOW_MATCH to listOf(
            "host=tracker.synthetic-sni.test",
            "status=ALLOWED",
            "ipVersion=4",
            "allowReason=Filter exception"
        ),
        ProtectionTestExecutor.SNI_FAIL_OPEN to listOf(
            "noSni=NO_SNI",
            "echLike=NO_SNI",
            "incomplete=INCOMPLETE",
            "fragmented=UNSUPPORTED",
            "udp=UNSUPPORTED",
            "nonTls=NOT_TLS"
        ),
        ProtectionTestExecutor.FAMILY_POLICY_VALIDATION to listOf(
            "valid=accepted",
            "invalidRejected=11/11",
            "storedInvalid=STORED_POLICY_INVALID_DEFAULTED",
            "invalidProfile=rejected"
        ),
        ProtectionTestExecutor.FAMILY_SAFE_SEARCH to listOf(
            "active.mode=STRICT",
            "active.providers=bing,duckduckgo,google_search",
            "active.google=SELECTED(alias=forcesafesearch.google.com",
            "conflict.active=bing",
            "conflict.google=SKIPPED(state=PROVIDER_EXCLUDED_OR_NOT_SELECTED",
            "noProvider.mode=OFF",
            "noProvider.decision=SAFE_SEARCH_NO_ACTIVE_PROVIDER"
        ),
        ProtectionTestExecutor.FAMILY_YOUTUBE to listOf(
            "familySafe.mode=MODERATE",
            "familySafe.alias=restrictmoderate.youtube.com",
            "familySafe.rewrite=SELECTED(alias=restrictmoderate.youtube.com",
            "strict.mode=STRICT",
            "strict.alias=restrict.youtube.com",
            "strict.rewrite=SELECTED(alias=restrict.youtube.com",
            "off.mode=OFF",
            "excluded.mode=OFF",
            "excluded.rewrite=SKIPPED(state=PROVIDER_EXCLUDED_OR_NOT_SELECTED"
        ),
        ProtectionTestExecutor.FAMILY_ADULT_CONTENT to listOf(
            "blocked=BLOCK category=ADULT_CONTENT source=FILTER_LIST listId=netapi_adult_strict",
            "excepted=EXCEPTION_ALLOWED",
            "unselected=RULE_NOT_SELECTED",
            "matcherMissing=MATCHER_UNAVAILABLE",
            "listMissing=LIST_EVIDENCE_UNAVAILABLE",
            "incompleteLoad=LIST_EVIDENCE_UNAVAILABLE",
            "noMatch=NO_RULE_MATCH",
            "emptyConfig=ADULT_FILTER_DISABLED_MISSING_FILTER_LIST",
            "disabledEval=DISABLED",
            "nonAdultListRejected=true"
        ),
        ProtectionTestExecutor.FAMILY_READINESS to listOf(
            "activeProfile=FAMILY_SAFE",
            "profile=FAMILY_SAFE",
            "safeSearch=STRICT",
            "youtube=MODERATE",
            "adult=OFF",
            "draft=none"
        )
    )

    private val familyState: FamilyProtectionUiState = FamilyProtectionUiState(
        activeProfileId = SmartProtectionProfile.FAMILY_SAFE.name,
        resolvedPolicy = FamilyPolicyResolver
            .resolveForProfile(SmartProtectionProfile.FAMILY_SAFE.name)
            .getOrThrow(),
        isLoading = false
    )

    private fun executeWithInput(id: String): ProtectionTestRunState =
        ProtectionTestExecutor.execute(
            id,
            if (id == ProtectionTestExecutor.FAMILY_READINESS) familyState else null
        )

    @Test
    fun `all allowlisted ids are executable and pass through production paths`() {
        assertEquals(expectedObservation.keys, ProtectionTestExecutor.executableIds)
        for ((id, tokens) in expectedObservation) {
            assertTrue("$id should be executable", ProtectionTestExecutor.isExecutable(id))
            val state = executeWithInput(id)
            assertEquals("$id should pass: ${state.reason}", ProtectionTestResult.PASSED, state.result)
            val observation = state.actualObservation.orEmpty()
            for (token in tokens) {
                assertTrue("$id observation '$observation' should contain '$token'", observation.contains(token))
            }
        }
    }

    @Test
    fun `every result carries synthetic decision evidence and never claims prevention`() {
        for (id in ProtectionTestExecutor.executableIds) {
            val state = executeWithInput(id)
            val evidence = state.evidence
            if (id == ProtectionTestExecutor.FAMILY_READINESS) {
                assertEquals(ProtectionTestEvidenceType.CONFIGURATION_READINESS, evidence.type)
                assertEquals(EnforcementOutcome.NOT_APPLICABLE, evidence.enforcementOutcome)
                assertFalse(evidence.isSynthetic)
                assertFalse(evidence.establishesConfirmedPrevention)
                assertFalse(evidence.independentConfirmationValidated)
                assertTrue(evidence.tested.isNotBlank())
                assertTrue(evidence.collected.startsWith("Observed "))
                assertTrue(evidence.canEstablish.isNotBlank())
                assertTrue(evidence.cannotEstablish.contains("does not prove"))
                assertTrue(evidence.explanation.orEmpty().contains("does not send traffic"))
                assertEquals(ProtectionTestResult.PASSED, state.result)
                assertNull(state.reason)
                continue
            }
            assertTrue(
                "$id evidence type ${evidence.type} should be synthetic",
                evidence.type == ProtectionTestEvidenceType.SYNTHETIC_DECISION ||
                    evidence.type == ProtectionTestEvidenceType.SYNTHETIC_PARSER
            )
            assertEquals(EnforcementOutcome.DECISION_ONLY, evidence.enforcementOutcome)
            assertTrue(evidence.isSynthetic)
            assertFalse(evidence.establishesConfirmedPrevention)
            assertFalse(evidence.independentConfirmationValidated)
            assertTrue(evidence.tested.isNotBlank())
            assertTrue(evidence.collected.startsWith("Observed "))
            assertTrue(evidence.canEstablish.isNotBlank())
            assertTrue(evidence.cannotEstablish.contains("does not prove"))
            assertTrue(evidence.explanation.orEmpty().contains("Synthetic"))
            assertEquals(ProtectionTestResult.PASSED, state.result)
            assertNull(state.reason)
        }
    }

    @Test
    fun `inputs are bounded and deterministic across repeated runs`() {
        for (id in ProtectionTestExecutor.executableIds) {
            val first = executeWithInput(id)
            val second = executeWithInput(id)
            assertEquals(first.result, second.result)
            assertEquals(first.actualObservation, second.actualObservation)
            assertEquals(first.evidence, second.evidence)
        }
    }

    @Test
    fun `unsupported ids cannot execute`() {
        listOf(
            "unknown_test",
            "https://example.org/",
            "synthetic_domain_block_match ",
            "com.example.syntheticapp"
        ).forEach { id ->
            assertFalse(id, ProtectionTestExecutor.isExecutable(id))
            val state = ProtectionTestExecutor.execute(id)
            assertEquals(ProtectionTestResult.UNSUPPORTED, state.result)
            assertNull(state.actualObservation)
            assertEquals(ProtectionTestEvidenceType.NOT_APPLICABLE, state.evidence.type)
            assertEquals(EnforcementOutcome.NOT_APPLICABLE, state.evidence.enforcementOutcome)
        }
    }

    @Test
    fun `unexpected policy decisions fail`() {
        val allow = PolicyDecision.Allow(
            reason = "Allowed",
            evidence = PolicyDecisionEvidence(stage = PolicyStage.DEFAULT_ALLOW)
        )
        val failedAllow = classifyPolicyDecision(
            decision = allow,
            expectation = PolicyExpectation(expectAllowed = false),
            tested = "synthetic test",
            canEstablish = "nothing"
        )
        assertEquals(ProtectionTestResult.FAILED, failedAllow.result)
        assertTrue(failedAllow.reason.orEmpty().contains("Expected a BLOCKED"))

        val block = PolicyDecision.Block(
            reason = "Blocked",
            category = PolicyDecision.BlockCategory.AD_TRACKER,
            evidence = PolicyDecisionEvidence(stage = PolicyStage.AD_TRACKER)
        )
        val failedBlock = classifyPolicyDecision(
            decision = block,
            expectation = PolicyExpectation(
                expectAllowed = false,
                blockCategory = PolicyDecision.BlockCategory.WEBSITE_BLOCKLIST
            ),
            tested = "synthetic test",
            canEstablish = "nothing"
        )
        assertEquals(ProtectionTestResult.FAILED, failedBlock.result)

        val wrongReason = classifyPolicyDecision(
            decision = PolicyDecision.Block(
                reason = "Different",
                category = PolicyDecision.BlockCategory.AD_TRACKER,
                evidence = PolicyDecisionEvidence(stage = PolicyStage.AD_TRACKER)
            ),
            expectation = PolicyExpectation(
                expectAllowed = false,
                requiredReason = "Website Blocklist"
            ),
            tested = "synthetic test",
            canEstablish = "nothing"
        )
        assertEquals(ProtectionTestResult.FAILED, wrongReason.result)
    }

    @Test
    fun `missing or ambiguous evidence becomes inconclusive`() {
        // A block without provenance cannot establish a rule match.
        val missingProvenance = classifyPolicyDecision(
            decision = PolicyDecision.Block(
                reason = "Blocked",
                category = PolicyDecision.BlockCategory.AD_TRACKER,
                evidence = PolicyDecisionEvidence(stage = PolicyStage.AD_TRACKER)
            ),
            expectation = PolicyExpectation(
                expectAllowed = false,
                provenanceSource = AdRuleSource.CUSTOM_RULE,
                ruleScope = RuleScope.GLOBAL
            ),
            tested = "synthetic test",
            canEstablish = "nothing"
        )
        assertEquals(ProtectionTestResult.INCONCLUSIVE, missingProvenance.result)

        // An allow without stage evidence is ambiguous.
        val missingStage = classifyPolicyDecision(
            decision = PolicyDecision.Allow(reason = "Allowed"),
            expectation = PolicyExpectation(
                expectAllowed = true,
                requiredStage = PolicyStage.WEBSITE_RULE
            ),
            tested = "synthetic test",
            canEstablish = "nothing"
        )
        assertEquals(ProtectionTestResult.INCONCLUSIVE, missingStage.result)

        // A passthrough flag without passthrough exception evidence is incomplete.
        val missingException = classifyPolicyDecision(
            decision = PolicyDecision.Allow(
                reason = "Essential Passthrough",
                isPassthrough = true,
                evidence = PolicyDecisionEvidence(stage = PolicyStage.ESSENTIAL_PASSTHROUGH)
            ),
            expectation = PolicyExpectation(
                expectAllowed = true,
                requiredStage = PolicyStage.ESSENTIAL_PASSTHROUGH,
                requirePassthrough = true
            ),
            tested = "synthetic test",
            canEstablish = "nothing"
        )
        assertEquals(ProtectionTestResult.INCONCLUSIVE, missingException.result)
    }

    @Test
    fun `attribution fail-safe prevents app rule application without exact attribution`() {
        val appPackage = "com.example.syntheticapp"
        val appDomain = "app-rule.synthetic-policy.test"
        val snapshot = AdBlockMatcherSnapshot(
            blockedDomains = emptySet(),
            exceptionDomains = emptySet(),
            customAppBlockedDomains = mapOf(appPackage to mapOf(appDomain to "synthetic_app_rule_1"))
        )
        val policy = NetworkPolicy(adMatcherSnapshot = snapshot, isAdBlockerEnabled = true)

        val shared = AppAttributionResolver.resolve(10201, arrayOf("com.example.one", "com.example.two"))
        val unknown = AppAttributionResolver.resolve(10003, emptyArray())
        val unresolved = AppAttributionResolver.resolve(0, emptyArray())
        val exact = AppAttributionResolver.resolve(10101, arrayOf(appPackage))

        assertEquals(AppAttributionType.SHARED_UID, shared.type)
        assertEquals(AppAttributionType.UNKNOWN, unknown.type)
        assertEquals(AppAttributionType.UNRESOLVED, unresolved.type)
        assertEquals(AppAttributionType.EXACT, exact.type)

        listOf(shared, unknown, unresolved).forEach { attribution ->
            assertNull(attribution.primaryPackage)
            val decision = NetworkPolicyEngine.evaluate(
                appDomain,
                PolicyContext.forFirewall(
                    appPackage = attribution.primaryPackage,
                    appUid = attribution.uid,
                    protocol = "DNS"
                ),
                policy
            )
            assertTrue("${attribution.type} must not apply an app-scoped rule", decision.isAllowed)
        }

        assertEquals(appPackage, exact.primaryPackage)
        val exactDecision = NetworkPolicyEngine.evaluate(
            appDomain,
            PolicyContext.forFirewall(
                appPackage = exact.primaryPackage,
                appUid = exact.uid,
                protocol = "DNS"
            ),
            policy
        )
        assertTrue(exactDecision is PolicyDecision.Block)
        assertEquals(RuleScope.APP_SPECIFIC, (exactDecision as PolicyDecision.Block).provenance.ruleScope)

        val result = ProtectionTestExecutor.evaluateAppAttributionFailSafe(policy)
        assertEquals(ProtectionTestResult.PASSED, result.result)
    }

    @Test
    fun `global rules stay distinguishable from app-scoped rules`() {
        val appPackage = "com.example.syntheticapp"
        val snapshot = AdBlockMatcherSnapshot(
            blockedDomains = emptySet(),
            exceptionDomains = emptySet(),
            customBlockedDomains = mapOf("global-rule.synthetic-policy.test" to "global_rule"),
            customAppBlockedDomains = mapOf(
                appPackage to mapOf("app-rule.synthetic-policy.test" to "app_rule")
            )
        )
        val policy = NetworkPolicy(adMatcherSnapshot = snapshot, isAdBlockerEnabled = true)
        val shared = AppAttributionResolver.resolve(10201, arrayOf("com.example.one", "com.example.two"))
        val context = PolicyContext.forFirewall(
            appPackage = shared.primaryPackage,
            appUid = shared.uid,
            protocol = "DNS"
        )

        val globalDecision = NetworkPolicyEngine.evaluate("global-rule.synthetic-policy.test", context, policy)
        assertTrue(globalDecision is PolicyDecision.Block)
        val globalBlock = globalDecision as PolicyDecision.Block
        assertEquals(AdRuleSource.CUSTOM_RULE, globalBlock.provenance.source)
        assertEquals(RuleScope.GLOBAL, globalBlock.provenance.ruleScope)

        val appDecision = NetworkPolicyEngine.evaluate("app-rule.synthetic-policy.test", context, policy)
        assertTrue("App-scoped rule must not apply without EXACT attribution", appDecision.isAllowed)

        val globalResult = ProtectionTestExecutor.execute(ProtectionTestExecutor.GLOBAL_CUSTOM_RULE)
        val appResult = ProtectionTestExecutor.execute(ProtectionTestExecutor.APP_ATTRIBUTION_FAILSAFE)
        assertTrue(globalResult.actualObservation.orEmpty().contains("scope=GLOBAL"))
        assertTrue(appResult.actualObservation.orEmpty().contains("scope=APP_SPECIFIC"))
        assertFalse(globalResult.actualObservation.orEmpty().contains("scope=APP_SPECIFIC"))
    }

    @Test
    fun `cancellation and exceptions return terminal states`() = runBlocking {
        val cancelled = runProtectionTestScenario("synthetic_domain_block_match") {
            throw CancellationException("synthetic cancellation")
        }
        assertEquals(ProtectionTestResult.CANCELLED, cancelled.result)

        val errored = runProtectionTestScenario("synthetic_domain_block_match") {
            throw IllegalStateException("synthetic failure")
        }
        assertEquals(ProtectionTestResult.ERROR, errored.result)
        assertTrue(errored.reason.orEmpty().contains("IllegalStateException"))

        for (state in listOf(cancelled, errored)) {
            assertTrue(state.result != ProtectionTestResult.RUNNING)
            assertTrue(state.result != ProtectionTestResult.PASSED)
            assertTrue(state.evidence.type != ProtectionTestEvidenceType.LIVE_OBSERVATION)
            assertFalse(state.evidence.establishesConfirmedPrevention)
        }
    }

    @Test
    fun `execute never returns a running state`() {
        for (id in ProtectionTestExecutor.executableIds + "unknown") {
            val state: ProtectionTestRunState = ProtectionTestExecutor.execute(id)
            assertTrue(state.result != ProtectionTestResult.RUNNING)
        }
    }
}
