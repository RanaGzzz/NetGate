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
        adultLoadComplete = true
    )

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
        assertEquals(PolicyExceptionKind.WEBSITE_ALLOW_RULE, decision.evidence?.exception?.kind)
        assertEquals("example.com", decision.evidence?.exception?.matchedRuleDomain)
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
        assertEquals(PolicyExceptionKind.ESSENTIAL_PASSTHROUGH, decision.evidence?.exception?.kind)
        assertNull(decision.evidence?.exception?.matchedRuleDomain)
    }

    @Test
    fun `ad filter exception records ad stage and exception domain`() {
        val policy = NetworkPolicy(
            adMatcherSnapshot = snapshot(exceptionDomains = setOf("example.com")),
            isAdBlockerEnabled = true
        )
        val decision = NetworkPolicyEngine.evaluate("example.com", dnsContext, policy) as PolicyDecision.Allow
        assertEquals(PolicyStage.AD_TRACKER, decision.evidence?.stage)
        assertEquals(PolicyExceptionKind.AD_FILTER_EXCEPTION, decision.evidence?.exception?.kind)
        assertEquals("example.com", decision.evidence?.exception?.matchedRuleDomain)
    }

    @Test
    fun `custom allow rule records ad stage and custom allow evidence`() {
        val policy = NetworkPolicy(
            adMatcherSnapshot = snapshot(customAllowedDomains = setOf("allow.example.com")),
            isAdBlockerEnabled = true
        )
        val decision = NetworkPolicyEngine.evaluate("allow.example.com", dnsContext, policy) as PolicyDecision.Allow
        assertEquals(PolicyStage.AD_TRACKER, decision.evidence?.stage)
        assertEquals(PolicyExceptionKind.CUSTOM_ALLOW_RULE, decision.evidence?.exception?.kind)
        assertEquals("allow.example.com", decision.evidence?.exception?.matchedRuleDomain)
    }

    @Test
    fun `adult content exception records adult stage and exception domain`() {
        val familyPolicy = FamilyPolicyResolver.resolveForProfile(
            profileId = SmartProtectionProfile.BALANCED.name,
            overrides = FamilyPolicyOverrides(
                adultContentFiltering = AdultContentFilteringConfig(
                    isEnabled = true,
                    mode = AdultContentFilterMode.FILTER,
                    filterListIds = setOf("netapi_adult_strict")
                ),
                exceptions = FamilyPolicyExceptions(allowedDomains = setOf("safe.example.com"))
            )
        ).getOrThrow()
        val policy = NetworkPolicy(
            adMatcherSnapshot = snapshot(adultDomains = setOf("safe.example.com")),
            familyPolicy = familyPolicy
        )
        val decision = NetworkPolicyEngine.evaluate("safe.example.com", dnsContext, policy) as PolicyDecision.Allow
        assertEquals(PolicyStage.ADULT_CONTENT, decision.evidence?.stage)
        assertEquals(PolicyExceptionKind.ADULT_CONTENT_EXCEPTION, decision.evidence?.exception?.kind)
        assertEquals("safe.example.com", decision.evidence?.exception?.matchedRuleDomain)
    }

    @Test
    fun `ordinary default allow records default stage with no exception`() {
        val decision = NetworkPolicyEngine.evaluate("example.com", dnsContext, NetworkPolicy()) as PolicyDecision.Allow
        assertEquals(PolicyStage.DEFAULT_ALLOW, decision.evidence?.stage)
        assertNull(decision.evidence?.exception)
    }

    @Test
    fun `block decision records winning stage without exception`() {
        val adPolicy = NetworkPolicy(
            adMatcherSnapshot = snapshot(blockedDomains = setOf("ads.example.com")),
            isAdBlockerEnabled = true
        )
        val adBlock = NetworkPolicyEngine.evaluate("ads.example.com", dnsContext, adPolicy) as PolicyDecision.Block
        assertEquals(PolicyDecision.BlockCategory.AD_TRACKER, adBlock.category)
        assertEquals(PolicyStage.AD_TRACKER, adBlock.evidence?.stage)
        assertNull(adBlock.evidence?.exception)

        val sitePolicy = NetworkPolicy(
            websiteFilterMode = WebsiteFilterMode.BLOCKLIST,
            blockedDomains = setOf("evil.example.com")
        )
        val siteBlock = NetworkPolicyEngine.evaluate("evil.example.com", dnsContext, sitePolicy) as PolicyDecision.Block
        assertEquals(PolicyDecision.BlockCategory.WEBSITE_BLOCKLIST, siteBlock.category)
        assertEquals(PolicyStage.WEBSITE_RULE, siteBlock.evidence?.stage)
        assertNull(siteBlock.evidence?.exception)
    }

    @Test
    fun `manually built decisions keep evidence absent as null`() {
        assertNull(PolicyDecision.Allow().evidence)
        assertNull(PolicyDecision.Block(reason = "test").evidence)
    }
}
