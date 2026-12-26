package com.aistudio.netgate.service.policy

import com.aistudio.netgate.data.local.WebsiteRuleEntity
import com.aistudio.netgate.data.local.WebsiteRuleType
import com.aistudio.netgate.data.model.AdBlockReason
import com.aistudio.netgate.data.model.AdRuleSource
import com.aistudio.netgate.data.model.AdultContentFilterMode
import com.aistudio.netgate.data.model.AdultContentFilteringConfig
import com.aistudio.netgate.data.model.FamilyPolicyExceptions
import com.aistudio.netgate.data.model.FamilyPolicyOverrides
import com.aistudio.netgate.data.model.FamilyPolicyResolver
import com.aistudio.netgate.data.model.FamilyProtectionPolicy
import com.aistudio.netgate.data.model.FirewallPreferencesState
import com.aistudio.netgate.data.model.ResolvedFamilyPolicy
import com.aistudio.netgate.data.model.SmartProtectionProfile
import com.aistudio.netgate.data.model.WebsiteFilterMode
import com.aistudio.netgate.service.AdBlockMatcherSnapshot
import com.aistudio.netgate.service.AdRuleMatchMeta
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AdultContentFilterEvaluatorTest {

    private fun adultMeta(listId: String = "netapi_adult_strict", title: String = "Adult List") =
        AdRuleMatchMeta(listId, title, AdBlockReason.ADS)

    private fun snapshotFor(
        vararg owners: Pair<String, AdRuleMatchMeta>,
        exceptionDomains: Set<String> = emptySet(),
        customAllowed: Set<String> = emptySet(),
        customAppAllowed: Map<String, Set<String>> = emptyMap(),
        customBlocked: Map<String, String> = emptyMap()
    ): AdBlockMatcherSnapshot {
        val metas = owners.map { it.second }.distinct()
        return AdBlockMatcherSnapshot(
            blockedDomains = emptySet(),
            exceptionDomains = exceptionDomains,
            customAllowedDomains = customAllowed,
            customBlockedDomains = customBlocked,
            customAppAllowedDomains = customAppAllowed,
            adultBlockedDomains = owners.map { it.first }.toSet(),
            adultOwnerListIndex = owners.associate { (domain, meta) ->
                domain to metas.indexOf(meta).toByte()
            },
            adultOwnerListMeta = metas,
            adultLoadComplete = true
        )
    }

    private fun adultPolicy(
        profile: SmartProtectionProfile = SmartProtectionProfile.BALANCED,
        mode: AdultContentFilterMode = AdultContentFilterMode.FILTER,
        listIds: Set<String> = setOf("netapi_adult_strict"),
        allowedDomains: Set<String> = emptySet()
    ): ResolvedFamilyPolicy = FamilyPolicyResolver.resolveForProfile(
        profileId = profile.name,
        storedPolicy = null,
        overrides = FamilyPolicyOverrides(
            adultContentFiltering = AdultContentFilteringConfig(
                isEnabled = mode != AdultContentFilterMode.OFF,
                mode = mode,
                filterListIds = listIds
            ),
            exceptions = FamilyPolicyExceptions(allowedDomains = allowedDomains)
        )
    ).getOrThrow()

    private fun policy(
        family: ResolvedFamilyPolicy? = null,
        matcher: AdBlockMatcherSnapshot = AdBlockMatcherSnapshot.EMPTY,
        adBlockEnabled: Boolean = false,
        whitelistedDomains: Set<String> = emptySet(),
        isEssentialPassthroughEnabled: Boolean = true
    ): NetworkPolicy = NetworkPolicy(
        whitelistedDomains = whitelistedDomains,
        adMatcherSnapshot = matcher,
        isAdBlockerEnabled = adBlockEnabled,
        isEssentialPassthroughEnabled = isEssentialPassthroughEnabled,
        familyPolicy = family
    )

    private val firewallContext = PolicyContext.forFirewall(protocol = "DNS")

    @Test
    fun `off mode disables adult filtering without changing existing adblock behavior`() {
        AdultContentFilterDiagnosticsHub.clear()
        val matcher = snapshotFor("adult.example" to adultMeta())
        val offPolicy = policy(
            family = adultPolicy(mode = AdultContentFilterMode.OFF),
            matcher = matcher,
            adBlockEnabled = false
        )

        val allowed = NetworkPolicyEngine.evaluate("adult.example", firewallContext, offPolicy)
        assertTrue(allowed is PolicyDecision.Allow)
        val state = AdultContentFilterDiagnosticsHub.policyState()
        assertEquals(AdultContentFilterMode.OFF, state.mode)
        assertFalse(state.policyEnabled)
        assertTrue(AdultContentFilterDiagnosticsHub.snapshot().isEmpty())

        // The isolated adult list does not become an ordinary Ad/Tracker block.
        val existingBlock = NetworkPolicyEngine.evaluate(
            "adult.example",
            firewallContext,
            offPolicy.copy(isAdBlockerEnabled = true)
        )
        assertTrue(existingBlock is PolicyDecision.Allow)
    }

    @Test
    fun `filter mode blocks selected list domains even when adblock is off`() {
        val matcher = snapshotFor(
            "adult.example" to adultMeta(),
            "other.example" to adultMeta("other_list", "Other List")
        )
        val filterPolicy = policy(
            family = adultPolicy(mode = AdultContentFilterMode.FILTER, listIds = setOf("netapi_adult_strict")),
            matcher = matcher,
            adBlockEnabled = false
        )

        val blocked = NetworkPolicyEngine.evaluate("adult.example", firewallContext, filterPolicy)
        assertTrue(blocked is PolicyDecision.Block)
        blocked as PolicyDecision.Block
        assertEquals(PolicyDecision.BlockCategory.ADULT_CONTENT, blocked.category)
        assertEquals("Adult Content Filter", blocked.reason)
        assertEquals("Adult List", blocked.filterListName)
        assertEquals(AdRuleSource.FILTER_LIST, blocked.provenance.source)
        assertEquals("netapi_adult_strict", blocked.provenance.sourceListId)
        assertEquals("Adult List", blocked.provenance.sourceListTitle)
        assertEquals("adult.example", blocked.provenance.matchedRuleDomain)
        assertEquals(AdBlockReason.ADS, blocked.blockReason)

        // Parent-list matches inherit the winning rule domain but use the queried host.
        val subdomain = NetworkPolicyEngine.evaluate("www.adult.example", firewallContext, filterPolicy)
        assertTrue(subdomain is PolicyDecision.Block)
        subdomain as PolicyDecision.Block
        assertEquals(PolicyDecision.BlockCategory.ADULT_CONTENT, subdomain.category)
        assertEquals("adult.example", subdomain.provenance.matchedRuleDomain)

        // A domain owned by an unselected list is not blocked by adult filtering.
        val otherAllowed = NetworkPolicyEngine.evaluate("other.example", firewallContext, filterPolicy)
        assertTrue(otherAllowed is PolicyDecision.Allow)
    }

    @Test
    fun `profile switching and isolation control adult filtering`() {
        val matcher = snapshotFor("adult.example" to adultMeta())
        val storedFamily = FamilyProtectionPolicy(
            profileId = SmartProtectionProfile.FAMILY_SAFE.name,
            adultContentFiltering = AdultContentFilteringConfig(
                isEnabled = true,
                mode = AdultContentFilterMode.FILTER,
                filterListIds = setOf("netapi_adult_strict")
            )
        )
        val family = FamilyPolicyResolver
            .resolveForProfile(SmartProtectionProfile.FAMILY_SAFE.name, storedFamily)
            .getOrThrow()
        val balanced = FamilyPolicyResolver
            .resolveForProfile(SmartProtectionProfile.BALANCED.name)
            .getOrThrow()
        val mismatched = FamilyPolicyResolver
            .resolveForProfile(SmartProtectionProfile.BALANCED.name, storedFamily)
            .getOrThrow()

        assertEquals(AdultContentFilterMode.FILTER, family.adultContentFiltering.mode)
        assertEquals(AdultContentFilterMode.OFF, balanced.adultContentFiltering.mode)
        assertEquals(AdultContentFilterMode.OFF, mismatched.adultContentFiltering.mode)

        val familyDecision = NetworkPolicyEngine.evaluate(
            "adult.example",
            firewallContext,
            policy(family = family, matcher = matcher)
        )
        assertTrue(familyDecision is PolicyDecision.Block)
        assertEquals(
            PolicyDecision.BlockCategory.ADULT_CONTENT,
            (familyDecision as PolicyDecision.Block).category
        )

        assertTrue(
            NetworkPolicyEngine.evaluate(
                "adult.example",
                firewallContext,
                policy(family = balanced, matcher = matcher)
            ) is PolicyDecision.Allow
        )
        assertTrue(
            NetworkPolicyEngine.evaluate(
                "adult.example",
                firewallContext,
                policy(family = mismatched, matcher = matcher)
            ) is PolicyDecision.Allow
        )

        // The policy factory carries the active resolved policy and switching it changes enforcement.
        val switched = NetworkPolicy.fromPreferencesAndRules(
            prefs = FirewallPreferencesState(isAdBlockerEnabled = false),
            websiteRules = emptyList(),
            adMatcher = matcher,
            familyPolicy = family
        )
        assertTrue(
            NetworkPolicyEngine.evaluate("adult.example", firewallContext, switched)
                is PolicyDecision.Block
        )
        assertTrue(
            NetworkPolicyEngine.evaluate(
                "adult.example",
                firewallContext,
                switched.copy(familyPolicy = balanced)
            ) is PolicyDecision.Allow
        )
    }

    @Test
    fun `selected and unselected lists stay separate and missing evidence fails open`() {
        AdultContentFilterDiagnosticsHub.clear()
        val matcher = snapshotFor(
            "adult.example" to adultMeta("other_list", "Other List"),
            "other.example" to adultMeta("netapi_adult_strict", "Adult List")
        )
        val otherSelected = policy(
            family = adultPolicy(listIds = setOf("netapi_adult_strict")),
            matcher = matcher
        )
        assertTrue(
            NetworkPolicyEngine.evaluate("adult.example", firewallContext, otherSelected)
                is PolicyDecision.Allow
        )
        val otherBlock = NetworkPolicyEngine.evaluate("other.example", firewallContext, otherSelected)
        assertTrue(otherBlock is PolicyDecision.Block)
        assertEquals(
            PolicyDecision.BlockCategory.ADULT_CONTENT,
            (otherBlock as PolicyDecision.Block).category
        )

        // Selected list ID not present in matcher evidence fails open.
        AdultContentFilterDiagnosticsHub.clear()
        val missingMatcher = AdBlockMatcherSnapshot(
            blockedDomains = setOf("dummy.example"),
            exceptionDomains = emptySet(),
            adultBlockedDomains = emptySet()
        )
        val missingList = policy(
            family = adultPolicy(listIds = setOf("netapi_adult_strict")),
            matcher = missingMatcher
        )
        assertTrue(
            NetworkPolicyEngine.evaluate("adult.example", firewallContext, missingList)
                is PolicyDecision.Allow
        )
        val missingEvents = AdultContentFilterDiagnosticsHub.snapshot()
        assertEquals(
            AdultFilterDiagnosticState.LIST_EVIDENCE_UNAVAILABLE,
            missingEvents.last().state
        )
        assertTrue(missingEvents.last().matcherAvailable)
        assertFalse(missingEvents.last().blockEnforced)

        // Empty matcher evidence fails open.
        AdultContentFilterDiagnosticsHub.clear()
        val emptyMatcher = policy(family = adultPolicy(), matcher = AdBlockMatcherSnapshot.EMPTY)
        assertTrue(
            NetworkPolicyEngine.evaluate("adult.example", firewallContext, emptyMatcher)
                is PolicyDecision.Allow
        )
        val emptyEvents = AdultContentFilterDiagnosticsHub.snapshot()
        assertEquals(AdultFilterDiagnosticState.MATCHER_UNAVAILABLE, emptyEvents.last().state)
        assertFalse(emptyEvents.last().matcherAvailable)
        assertFalse(emptyEvents.last().blockEnforced)
    }

    @Test
    fun `family exceptions filter-list exceptions and website allow rules skip adult blocks`() {
        val matcher = snapshotFor(
            "adult.example" to adultMeta(),
            "adult2.example" to adultMeta()
        )

        // Family policy exception domain covers the host and its subdomains.
        AdultContentFilterDiagnosticsHub.clear()
        val excepted = policy(
            family = adultPolicy(allowedDomains = setOf("adult.example")),
            matcher = matcher
        )
        assertTrue(
            NetworkPolicyEngine.evaluate("www.adult.example", firewallContext, excepted)
                is PolicyDecision.Allow
        )
        assertEquals(
            AdultFilterDiagnosticState.EXCEPTION_ALLOWED,
            AdultContentFilterDiagnosticsHub.snapshot().last().state
        )
        val stillBlocked = NetworkPolicyEngine.evaluate("adult2.example", firewallContext, excepted)
        assertTrue(stillBlocked is PolicyDecision.Block)
        assertEquals(
            PolicyDecision.BlockCategory.ADULT_CONTENT,
            (stillBlocked as PolicyDecision.Block).category
        )

        // Existing filter-list @@ exception wins over the selected adult list.
        val listException = snapshotFor(
            "adult.example" to adultMeta(),
            exceptionDomains = setOf("adult.example")
        )
        assertTrue(
            NetworkPolicyEngine.evaluate(
                "adult.example",
                firewallContext,
                policy(family = adultPolicy(), matcher = listException)
            ) is PolicyDecision.Allow
        )

        // Website ALLOW rule wins over adult filtering.
        val websiteAllowed = NetworkPolicy.fromPreferencesAndRules(
            prefs = FirewallPreferencesState(
                isAdBlockerEnabled = false,
                websiteFilterMode = WebsiteFilterMode.BLOCKLIST
            ),
            websiteRules = listOf(
                WebsiteRuleEntity(domain = "adult.example", ruleType = WebsiteRuleType.ALLOW)
            ),
            adMatcher = matcher,
            familyPolicy = adultPolicy()
        )
        val allowed = NetworkPolicyEngine.evaluate("adult.example", firewallContext, websiteAllowed)
        assertTrue(allowed is PolicyDecision.Allow)
        assertTrue((allowed as PolicyDecision.Allow).isWhitelisted)
    }

    @Test
    fun `essential service passthrough takes precedence over adult filtering`() {
        val matcher = snapshotFor("accounts.google.com" to adultMeta())
        val enabled = policy(
            family = adultPolicy(),
            matcher = matcher,
            isEssentialPassthroughEnabled = true
        )
        val passthrough = NetworkPolicyEngine.evaluate(
            "accounts.google.com",
            PolicyContext.forFirewall(protocol = "DNS"),
            enabled
        )
        assertTrue(passthrough is PolicyDecision.Allow)
        assertTrue((passthrough as PolicyDecision.Allow).isPassthrough)

        val disabled = enabled.copy(isEssentialPassthroughEnabled = false)
        val blocked = NetworkPolicyEngine.evaluate(
            "accounts.google.com",
            PolicyContext.forFirewall(protocol = "DNS"),
            disabled
        )
        assertTrue(blocked is PolicyDecision.Block)
        assertEquals(
            PolicyDecision.BlockCategory.ADULT_CONTENT,
            (blocked as PolicyDecision.Block).category
        )
    }

    @Test
    fun `custom allow and custom block rules keep their established precedence`() {
        val matcher = snapshotFor(
            "adult.example" to adultMeta(),
            customAllowed = setOf("adult.example")
        )
        assertTrue(
            NetworkPolicyEngine.evaluate(
                "adult.example",
                firewallContext,
                policy(family = adultPolicy(), matcher = matcher)
            ) is PolicyDecision.Allow
        )

        val appAllowedMatcher = snapshotFor(
            "adult.example" to adultMeta(),
            customAppAllowed = mapOf("com.kid.app" to setOf("adult.example"))
        )
        val appPolicy = policy(family = adultPolicy(), matcher = appAllowedMatcher)
        assertTrue(
            NetworkPolicyEngine.evaluate(
                "adult.example",
                PolicyContext.forFirewall(appPackage = "com.kid.app", protocol = "DNS"),
                appPolicy
            ) is PolicyDecision.Allow
        )
        val otherApp = NetworkPolicyEngine.evaluate(
            "adult.example",
            PolicyContext.forFirewall(appPackage = "com.other.app", protocol = "DNS"),
            appPolicy
        )
        assertTrue(otherApp is PolicyDecision.Block)
        assertEquals(
            PolicyDecision.BlockCategory.ADULT_CONTENT,
            (otherApp as PolicyDecision.Block).category
        )

        // With AdBlock on, an existing custom BLOCK rule keeps CUSTOM_RULE provenance and category.
        val customBlockedMatcher = snapshotFor(
            "adult.example" to adultMeta(),
            customBlocked = mapOf("adult.example" to "rule-1")
        )
        val existingBlock = NetworkPolicyEngine.evaluate(
            "adult.example",
            firewallContext,
            policy(
                family = adultPolicy(),
                matcher = customBlockedMatcher,
                adBlockEnabled = true
            )
        )
        assertTrue(existingBlock is PolicyDecision.Block)
        existingBlock as PolicyDecision.Block
        assertEquals(PolicyDecision.BlockCategory.AD_TRACKER, existingBlock.category)
        assertEquals(AdRuleSource.CUSTOM_RULE, existingBlock.provenance.source)
        assertEquals("custom_ad_rule:rule-1", existingBlock.provenance.ruleIdentifier)
    }

    @Test
    fun `adult block reports provenance and privacy-safe lifecycle diagnostics`() {
        AdultContentFilterDiagnosticsHub.clear()
        val matcher = snapshotFor("adult.example" to adultMeta("netapi_adult_strict", "Adult List"))
        val context = PolicyContext.forFirewall(
            appPackage = "com.example.browser",
            pathAndQuery = "/private/path?q=secret-search",
            protocol = "HTTPS"
        )
        val decision = NetworkPolicyEngine.evaluate(
            "adult.example",
            context,
            policy(family = adultPolicy(), matcher = matcher)
        )
        assertTrue(decision is PolicyDecision.Block)
        decision as PolicyDecision.Block
        assertEquals(PolicyDecision.BlockCategory.ADULT_CONTENT, decision.category)
        assertEquals(AdRuleSource.FILTER_LIST, decision.provenance.source)
        assertEquals("netapi_adult_strict", decision.provenance.sourceListId)
        assertEquals("Adult List", decision.provenance.sourceListTitle)
        assertEquals("adult.example", decision.provenance.matchedRuleDomain)

        val state = AdultContentFilterDiagnosticsHub.policyState()
        assertTrue(state.policyEnabled)
        assertEquals(AdultContentFilterMode.FILTER, state.mode)
        assertEquals(listOf("netapi_adult_strict"), state.selectedListIds)

        val events = AdultContentFilterDiagnosticsHub.snapshot()
            .filter { it.sourceHostname == "adult.example" }
        assertEquals(
            listOf(
                AdultFilterDiagnosticState.POLICY_ENABLED,
                AdultFilterDiagnosticState.MATCHER_AVAILABLE,
                AdultFilterDiagnosticState.RULE_MATCHED,
                AdultFilterDiagnosticState.BLOCK_ENFORCED
            ),
            events.map { it.state }
        )
        val enforced = events.last()
        assertTrue(enforced.policyEnabled)
        assertEquals(AdultContentFilterMode.FILTER, enforced.mode)
        assertEquals(listOf("netapi_adult_strict"), enforced.selectedListIds)
        assertEquals("adult.example", enforced.matchedRuleDomain)
        assertEquals("netapi_adult_strict", enforced.sourceListId)
        assertEquals("Adult List", enforced.sourceListTitle)
        assertEquals(AdRuleSource.FILTER_LIST, enforced.provenanceSource)
        assertTrue(enforced.matcherAvailable)
        assertTrue(enforced.ruleMatched)
        assertTrue(enforced.blockEnforced)
        assertEquals("HTTPS", enforced.path)
        assertNotNull(enforced.reason)
        for (event in events) {
            assertFalse(event.sourceHostname.contains("/"))
            assertFalse(event.sourceHostname.contains("?"))
            assertFalse(event.reason.contains("secret"))
            assertFalse(event.reason.contains("/private"))
            assertFalse(event.path.contains("?"))
        }
    }
}
