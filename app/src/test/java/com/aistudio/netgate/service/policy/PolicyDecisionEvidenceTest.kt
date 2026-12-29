package com.aistudio.netgate.service.policy

import com.aistudio.netgate.data.model.AdBlockReason
import com.aistudio.netgate.data.model.AdultContentFilterMode
import com.aistudio.netgate.data.model.AdultContentFilteringConfig
import com.aistudio.netgate.data.model.FamilyPolicyExceptions
import com.aistudio.netgate.data.model.FamilyPolicyOverrides
import com.aistudio.netgate.data.model.FamilyPolicyResolver
import com.aistudio.netgate.data.model.SmartProtectionProfile
import com.aistudio.netgate.data.model.WebsiteFilterMode
import com.aistudio.netgate.service.AdBlockMatcherSnapshot
import com.aistudio.netgate.service.AdRuleMatchMeta
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PolicyDecisionEvidenceTest {

    private val dnsContext = PolicyContext.forFirewall(protocol = "DNS")

    private fun snapshot(
        blockedDomains: Set<String> = emptySet(),
        exceptionDomains: Set<String> = emptySet(),
        customAllowedDomains: Set<String> = emptySet(),
        adultDomains: Set<String> = emptySet()
    ): AdBlockMatcherSnapshot = AdBlockMatcherSnapshot(
        blockedDomains = blockedDomains,
        exceptionDomains = exceptionDomains,
        customAllowedDomains = customAllowedDomains,
        adultBlockedDomains = adultDomains,
        adultOwnerListIndex = adultDomains.mapIndexed { index, domain -> domain to index.toByte() }.toMap(),
        adultOwnerListMeta = if (adultDomains.isEmpty()) emptyList() else listOf(
            AdRuleMatchMeta("netapi_adult_strict", "Adult List", AdBlockReason.ADS)
        ),
        adultLoadComplete = true,
        adultComplete = true
    )

    private fun adultExceptionFamilyPolicy(domain: String = "safe.example.com") =
        FamilyPolicyResolver.resolveForProfile(
            profileId = SmartProtectionProfile.BALANCED.name,
            overrides = FamilyPolicyOverrides(
                adultContentFiltering = AdultContentFilteringConfig(
                    isEnabled = true,
                    mode = AdultContentFilterMode.FILTER,
                    filterListIds = setOf("netapi_adult_strict")
                ),
                exceptions = FamilyPolicyExceptions(allowedDomains = setOf(domain))
            )
        ).getOrThrow()

    @Test
    fun `website allow rule records website stage and allow rule evidence`() {
        val policy = NetworkPolicy(
            websiteFilterMode = WebsiteFilterMode.BLOCKLIST,
            whitelistedDomains = setOf("example.com"),
            blockedDomains = setOf("ads.example.com")
        )
        val decision = NetworkPolicyEngine.evaluate("www.example.com", dnsContext, policy) as PolicyDecision.Allow
        assertTrue(decision.isWhitelisted)
        assertEquals(PolicyStage.WEBSITE_RULE, decision.evidence?.stage)
        val exception = decision.evidence?.exceptions?.single()
        assertEquals(PolicyExceptionKind.WEBSITE_ALLOW_RULE, exception?.kind)
        assertEquals("example.com", exception?.matchedRuleDomain)
    }

    @Test
    fun `website allow and essential passthrough keep both evidence items in evaluation order`() {
        val policy = NetworkPolicy(
            websiteFilterMode = WebsiteFilterMode.BLOCKLIST,
            whitelistedDomains = setOf("gstatic.com"),
            blockedDomains = setOf("ads.example.com"),
            isEssentialPassthroughEnabled = true
        )
        val first = NetworkPolicyEngine.evaluate("connectivitycheck.gstatic.com", dnsContext, policy) as PolicyDecision.Allow
        val second = NetworkPolicyEngine.evaluate("connectivitycheck.gstatic.com", dnsContext, policy) as PolicyDecision.Allow

        assertTrue(first.isWhitelisted)
        assertTrue(first.isPassthrough)
        assertEquals(PolicyStage.WEBSITE_RULE, first.evidence?.stage)
        assertEquals(
            listOf(
                PolicyExceptionEvidence(PolicyExceptionKind.WEBSITE_ALLOW_RULE, "gstatic.com"),
                PolicyExceptionEvidence(PolicyExceptionKind.ESSENTIAL_PASSTHROUGH)
            ),
            first.evidence?.exceptions
        )
        assertEquals(first.evidence, second.evidence)
    }

    @Test
    fun `website allow without essential passthrough keeps only website evidence`() {
        val policy = NetworkPolicy(
            whitelistedDomains = setOf("gstatic.com"),
            isEssentialPassthroughEnabled = false
        )
        val decision = NetworkPolicyEngine.evaluate("connectivitycheck.gstatic.com", dnsContext, policy) as PolicyDecision.Allow

        assertTrue(decision.isWhitelisted)
        assertTrue(!decision.isPassthrough)
        assertEquals(PolicyStage.WEBSITE_RULE, decision.evidence?.stage)
        assertEquals(
            listOf(
                PolicyExceptionEvidence(PolicyExceptionKind.WEBSITE_ALLOW_RULE, "gstatic.com")
            ),
            decision.evidence?.exceptions
        )
    }

    @Test
    fun `essential passthrough records passthrough stage and evidence`() {
        val policy = NetworkPolicy(
            adMatcherSnapshot = snapshot(blockedDomains = setOf("connectivitycheck.gstatic.com")),
            isEssentialPassthroughEnabled = true
        )
        val decision = NetworkPolicyEngine.evaluate("connectivitycheck.gstatic.com", dnsContext, policy) as PolicyDecision.Allow
        assertTrue(decision.isPassthrough)
        assertEquals(PolicyStage.ESSENTIAL_PASSTHROUGH, decision.evidence?.stage)
        val exception = decision.evidence?.exceptions?.single()
        assertEquals(PolicyExceptionKind.ESSENTIAL_PASSTHROUGH, exception?.kind)
        assertNull(exception?.matchedRuleDomain)
    }

    @Test
    fun `ad filter exception only records ad stage and exception domain`() {
        val policy = NetworkPolicy(
            adMatcherSnapshot = snapshot(exceptionDomains = setOf("example.com")),
            isAdBlockerEnabled = true
        )
        val decision = NetworkPolicyEngine.evaluate("example.com", dnsContext, policy) as PolicyDecision.Allow
        assertEquals(PolicyStage.AD_TRACKER, decision.evidence?.stage)
        val exception = decision.evidence?.exceptions?.single()
        assertEquals(PolicyExceptionKind.AD_FILTER_EXCEPTION, exception?.kind)
        assertEquals("example.com", exception?.matchedRuleDomain)
    }

    @Test
    fun `custom allow rule records ad stage and custom allow evidence`() {
        val policy = NetworkPolicy(
            adMatcherSnapshot = snapshot(customAllowedDomains = setOf("allow.example.com")),
            isAdBlockerEnabled = true
        )
        val decision = NetworkPolicyEngine.evaluate("allow.example.com", dnsContext, policy) as PolicyDecision.Allow
        assertEquals(PolicyStage.AD_TRACKER, decision.evidence?.stage)
        val exception = decision.evidence?.exceptions?.single()
        assertEquals(PolicyExceptionKind.CUSTOM_ALLOW_RULE, exception?.kind)
        assertEquals("allow.example.com", exception?.matchedRuleDomain)
    }

    @Test
    fun `adult content exception only records adult stage and exception domain`() {
        val policy = NetworkPolicy(
            adMatcherSnapshot = snapshot(adultDomains = setOf("safe.example.com")),
            familyPolicy = adultExceptionFamilyPolicy()
        )
        val decision = NetworkPolicyEngine.evaluate("safe.example.com", dnsContext, policy) as PolicyDecision.Allow
        assertEquals(PolicyStage.ADULT_CONTENT, decision.evidence?.stage)
        val exception = decision.evidence?.exceptions?.single()
        assertEquals(PolicyExceptionKind.ADULT_CONTENT_EXCEPTION, exception?.kind)
        assertEquals("safe.example.com", exception?.matchedRuleDomain)
    }

    @Test
    fun `both ad and adult exceptions are preserved in stable evaluation order`() {
        val policy = NetworkPolicy(
            adMatcherSnapshot = snapshot(
                exceptionDomains = setOf("safe.example.com"),
                adultDomains = setOf("safe.example.com")
            ),
            isAdBlockerEnabled = true,
            familyPolicy = adultExceptionFamilyPolicy()
        )
        val first = NetworkPolicyEngine.evaluate("safe.example.com", dnsContext, policy) as PolicyDecision.Allow
        val second = NetworkPolicyEngine.evaluate("safe.example.com", dnsContext, policy) as PolicyDecision.Allow

        assertTrue(first.isAllowed)
        assertEquals(PolicyStage.ADULT_CONTENT, first.evidence?.stage)
        assertEquals(
            listOf(
                PolicyExceptionEvidence(PolicyExceptionKind.AD_FILTER_EXCEPTION, "safe.example.com"),
                PolicyExceptionEvidence(PolicyExceptionKind.ADULT_CONTENT_EXCEPTION, "safe.example.com")
            ),
            first.evidence?.exceptions
        )
        assertEquals(first.evidence, second.evidence)
    }

    @Test
    fun `ad exception is preserved when later adult filter blocks`() {
        val policy = NetworkPolicy(
            adMatcherSnapshot = snapshot(
                exceptionDomains = setOf("example.com"),
                adultDomains = setOf("safe.example.com")
            ),
            isAdBlockerEnabled = true,
            familyPolicy = adultExceptionFamilyPolicy(domain = "other.example.com")
        )
        val decision = NetworkPolicyEngine.evaluate("safe.example.com", dnsContext, policy) as PolicyDecision.Block

        assertEquals(PolicyDecision.BlockCategory.ADULT_CONTENT, decision.category)
        assertEquals(PolicyStage.ADULT_CONTENT, decision.evidence?.stage)
        assertEquals(
            listOf(
                PolicyExceptionEvidence(PolicyExceptionKind.AD_FILTER_EXCEPTION, "example.com")
            ),
            decision.evidence?.exceptions
        )
    }

    @Test
    fun `adult block without an earlier exception keeps exceptions empty`() {
        val policy = NetworkPolicy(
            adMatcherSnapshot = snapshot(adultDomains = setOf("adult.example.com")),
            isAdBlockerEnabled = true,
            familyPolicy = adultExceptionFamilyPolicy(domain = "other.example.com")
        )
        val decision = NetworkPolicyEngine.evaluate("adult.example.com", dnsContext, policy) as PolicyDecision.Block

        assertEquals(PolicyDecision.BlockCategory.ADULT_CONTENT, decision.category)
        assertEquals(PolicyStage.ADULT_CONTENT, decision.evidence?.stage)
        assertTrue(decision.evidence?.exceptions?.isEmpty() == true)
    }

    @Test
    fun `no exception leaves exceptions empty and default stage`() {
        val adPolicy = NetworkPolicy(
            adMatcherSnapshot = snapshot(blockedDomains = setOf("ads.example.com")),
            isAdBlockerEnabled = true
        )
        val decision = NetworkPolicyEngine.evaluate("example.com", dnsContext, adPolicy) as PolicyDecision.Allow
        assertEquals(PolicyStage.DEFAULT_ALLOW, decision.evidence?.stage)
        assertTrue(decision.evidence?.exceptions?.isEmpty() == true)

        val plain = NetworkPolicyEngine.evaluate("example.com", dnsContext, NetworkPolicy()) as PolicyDecision.Allow
        assertEquals(PolicyStage.DEFAULT_ALLOW, plain.evidence?.stage)
        assertTrue(plain.evidence?.exceptions?.isEmpty() == true)
    }

    @Test
    fun `block decision records winning stage with no exceptions`() {
        val adPolicy = NetworkPolicy(
            adMatcherSnapshot = snapshot(blockedDomains = setOf("ads.example.com")),
            isAdBlockerEnabled = true
        )
        val adBlock = NetworkPolicyEngine.evaluate("ads.example.com", dnsContext, adPolicy) as PolicyDecision.Block
        assertEquals(PolicyDecision.BlockCategory.AD_TRACKER, adBlock.category)
        assertEquals(PolicyStage.AD_TRACKER, adBlock.evidence?.stage)
        assertTrue(adBlock.evidence?.exceptions?.isEmpty() == true)

        val sitePolicy = NetworkPolicy(
            websiteFilterMode = WebsiteFilterMode.BLOCKLIST,
            blockedDomains = setOf("evil.example.com")
        )
        val siteBlock = NetworkPolicyEngine.evaluate("evil.example.com", dnsContext, sitePolicy) as PolicyDecision.Block
        assertEquals(PolicyDecision.BlockCategory.WEBSITE_BLOCKLIST, siteBlock.category)
        assertEquals(PolicyStage.WEBSITE_RULE, siteBlock.evidence?.stage)
        assertTrue(siteBlock.evidence?.exceptions?.isEmpty() == true)
    }

    @Test
    fun `evidence owns an immutable snapshot of its exception list`() {
        val first = PolicyExceptionEvidence(PolicyExceptionKind.AD_FILTER_EXCEPTION, "example.com")
        val second = PolicyExceptionEvidence(PolicyExceptionKind.ADULT_CONTENT_EXCEPTION, "safe.example.com")
        val callerExceptions = mutableListOf(first, second)
        val evidence = PolicyDecisionEvidence(
            stage = PolicyStage.ADULT_CONTENT,
            exceptions = callerExceptions
        )

        callerExceptions.clear()
        assertEquals(listOf(first, second), evidence.exceptions)

        var mutationRejected = false
        try {
            (evidence.exceptions as MutableList<PolicyExceptionEvidence>).clear()
        } catch (_: UnsupportedOperationException) {
            mutationRejected = true
        }
        assertTrue(mutationRejected)
        assertEquals(listOf(first, second), evidence.exceptions)

        val copyCallerExceptions = mutableListOf(second)
        val copied = PolicyDecisionEvidence(
            stage = PolicyStage.ADULT_CONTENT,
            exceptions = emptyList()
        ).copy(exceptions = copyCallerExceptions)
        copyCallerExceptions.clear()
        assertEquals(listOf(second), copied.exceptions)
    }

    @Test
    fun `manually built decisions keep evidence absent as null and evidence with no exceptions`() {
        assertNull(PolicyDecision.Allow().evidence)
        assertNull(PolicyDecision.Block(reason = "test").evidence)
        assertTrue(PolicyDecisionEvidence(stage = PolicyStage.DEFAULT_ALLOW).exceptions.isEmpty())
    }
}
