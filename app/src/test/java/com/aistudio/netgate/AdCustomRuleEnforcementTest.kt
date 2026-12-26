package com.aistudio.netgate

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.aistudio.netgate.data.local.AdCustomRuleEntity
import com.aistudio.netgate.data.local.AdCustomRuleType
import com.aistudio.netgate.data.local.AdCustomRuleValidator
import com.aistudio.netgate.data.local.AdFilterListEntity
import com.aistudio.netgate.data.model.AdBlockReason
import com.aistudio.netgate.data.model.AdRuleSource
import com.aistudio.netgate.service.AdBlockFilterEngine
import com.aistudio.netgate.service.policy.NetworkPolicy
import com.aistudio.netgate.service.policy.NetworkPolicyEngine
import com.aistudio.netgate.service.policy.PolicyContext
import com.aistudio.netgate.service.policy.PolicyDecision
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AdCustomRuleEnforcementTest {

    private lateinit var context: Context
    private val createdListIds = mutableListOf<String>()

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
    }

    @After
    fun tearDown() {
        createdListIds.forEach { AdBlockFilterEngine.deleteCacheFiles(context, it) }
        createdListIds.clear()
    }

    @Test
    fun `custom allow wins over custom block and built-in block`() {
        val rules = listOf(
            rule("BLOCK", "conflict.example.test", profile = "BALANCED"),
            rule("ALLOW", "conflict.example.test", profile = "BALANCED"),
            rule("ALLOW", "doubleclick.net", profile = "BALANCED")
        )
        val snapshot = AdBlockFilterEngine.buildMatcherSnapshot(
            context = context,
            enabledLists = emptyList(),
            customRules = rules,
            activeProfileId = "BALANCED",
            domainBudget = 10_000
        )

        assertFalse(snapshot.matchBlockedRule("conflict.example.test").isBlocked)
        assertFalse(snapshot.matchBlockedRule("doubleclick.net").isBlocked)
        assertFalse(snapshot.matchBlockedRule("ads.doubleclick.net").isBlocked)
    }

    @Test
    fun `custom block wins over built-in list block and keeps identity provenance`() {
        val list = cacheList(
            id = "test_custom_enforcement_list",
            title = "Test List",
            domains = listOf("list-block.example.test")
        )
        createdListIds += list.id
        val custom = rule("BLOCK", "list-block.example.test", profile = "BALANCED", id = "rule-123")
        val snapshot = AdBlockFilterEngine.buildMatcherSnapshot(
            context = context,
            enabledLists = listOf(list),
            customRules = listOf(custom),
            activeProfileId = "BALANCED",
            domainBudget = 10_000
        )

        val match = snapshot.matchBlockedRule("list-block.example.test")
        assertTrue(match.isBlocked)
        assertEquals(AdBlockReason.CUSTOM_RULE, match.blockReason)
        assertEquals("Custom AdBlock Rule", match.filterListTitle)
        assertEquals(AdRuleSource.CUSTOM_RULE, match.provenance.source)
        assertEquals("list-block.example.test", match.provenance.matchedRuleDomain)
        assertEquals("custom_ad_rule:rule-123", match.provenance.ruleIdentifier)
        assertEquals("", match.provenance.sourceListId)
        assertEquals("", match.provenance.sourceListTitle)
    }

    @Test
    fun `filter exception wins over custom block`() {
        val list = cacheList(
            id = "test_custom_enforcement_exception",
            title = "Test Exception List",
            domains = emptyList(),
            exceptions = listOf("exception-wins.example.test")
        )
        createdListIds += list.id
        val custom = rule("BLOCK", "exception-wins.example.test", profile = "BALANCED")
        val snapshot = AdBlockFilterEngine.buildMatcherSnapshot(
            context = context,
            enabledLists = listOf(list),
            customRules = listOf(custom),
            activeProfileId = "BALANCED",
            domainBudget = 10_000
        )

        assertFalse(snapshot.matchBlockedRule("exception-wins.example.test").isBlocked)
    }

    @Test
    fun `only active profile rules affect enforcement`() {
        val balanced = rule("BLOCK", "profile-only.example.test", profile = "BALANCED")
        val maximum = rule("BLOCK", "profile-only.example.test", profile = "MAXIMUM_PROTECTION", id = "rule-max")

        val balancedSnapshot = AdBlockFilterEngine.buildMatcherSnapshot(
            context = context,
            enabledLists = emptyList(),
            customRules = listOf(balanced, maximum),
            activeProfileId = "BALANCED",
            domainBudget = 10_000
        )
        val maximumSnapshot = AdBlockFilterEngine.buildMatcherSnapshot(
            context = context,
            enabledLists = emptyList(),
            customRules = listOf(maximum),
            activeProfileId = "MAXIMUM_PROTECTION",
            domainBudget = 10_000
        )

        assertTrue(balancedSnapshot.matchBlockedRule("profile-only.example.test").isBlocked)
        assertTrue(maximumSnapshot.matchBlockedRule("profile-only.example.test").isBlocked)
        assertEquals(
            "custom_ad_rule:rule-max",
            maximumSnapshot.matchBlockedRule("profile-only.example.test").provenance.ruleIdentifier
        )

        val otherProfileSnapshot = AdBlockFilterEngine.buildMatcherSnapshot(
            context = context,
            enabledLists = emptyList(),
            customRules = listOf(balanced),
            activeProfileId = "GAMING_MODE",
            domainBudget = 10_000
        )
        assertFalse(otherProfileSnapshot.matchBlockedRule("profile-only.example.test").isBlocked)
    }

    @Test
    fun `invalid persisted rules are ignored`() {
        val invalidRules = listOf(
            AdCustomRuleEntity(id = "bad-domain", ruleType = AdCustomRuleType.BLOCK, domain = "not a domain"),
            AdCustomRuleEntity(id = "bad-type", ruleType = "MAYBE", domain = "bad-type.example.test"),
            AdCustomRuleEntity(id = " ", ruleType = AdCustomRuleType.BLOCK, domain = "blank-id.example.test")
        )
        val rules = invalidRules + AdCustomRuleEntity(
            id = "disabled-rule",
            ruleType = AdCustomRuleType.BLOCK,
            domain = "disabled-rule.example.test",
            isEnabled = false
        )
        val snapshot = AdBlockFilterEngine.buildMatcherSnapshot(
            context = context,
            enabledLists = emptyList(),
            customRules = rules,
            activeProfileId = "BALANCED",
            domainBudget = 10_000
        )

        assertFalse(snapshot.matchBlockedRule("not a domain").isBlocked)
        assertFalse(snapshot.matchBlockedRule("bad-type.example.test").isBlocked)
        assertFalse(snapshot.matchBlockedRule("blank-id.example.test").isBlocked)
        assertFalse(snapshot.matchBlockedRule("disabled-rule.example.test").isBlocked)
    }

    @Test
    fun `policy exposes custom provenance and keeps safety precedence`() {
        val rule = rule("BLOCK", "policy-custom.example.test", profile = "BALANCED", id = "rule-policy")
        val snapshot = AdBlockFilterEngine.buildMatcherSnapshot(
            context = context,
            enabledLists = emptyList(),
            customRules = listOf(rule, rule("BLOCK", "accounts.google.com", profile = "BALANCED", id = "rule-essential")),
            activeProfileId = "BALANCED",
            domainBudget = 10_000
        )
        val policy = NetworkPolicy(
            adMatcherSnapshot = snapshot,
            isAdBlockerEnabled = true,
            whitelistedDomains = setOf("website-allow.example.test")
        )
        val dnsContext = PolicyContext.forFirewall(protocol = "DNS")

        val blocked = NetworkPolicyEngine.evaluate("policy-custom.example.test", dnsContext, policy)
        assertTrue(blocked is PolicyDecision.Block)
        val block = blocked as PolicyDecision.Block
        assertEquals(PolicyDecision.BlockCategory.AD_TRACKER, block.category)
        assertEquals(AdRuleSource.CUSTOM_RULE, block.provenance.source)
        assertEquals("custom_ad_rule:rule-policy", block.provenance.ruleIdentifier)
        assertEquals("policy-custom.example.test", block.provenance.matchedRuleDomain)

        val essential = NetworkPolicyEngine.evaluate("accounts.google.com", dnsContext, policy)
        assertTrue(essential is PolicyDecision.Allow)
        assertTrue((essential as PolicyDecision.Allow).isPassthrough)

        val websiteAllowed = NetworkPolicyEngine.evaluate("website-allow.example.test", dnsContext, policy)
        assertTrue(websiteAllowed is PolicyDecision.Allow)
        assertTrue((websiteAllowed as PolicyDecision.Allow).isWhitelisted)
    }

    @Test
    fun `app scoped custom rule applies only to the matching app`() {
        val custom = AdCustomRuleValidator.validate(
            ruleType = AdCustomRuleType.BLOCK,
            domainRaw = "app-custom.example.test",
            appPackageRaw = "com.example.app",
            profileId = "BALANCED"
        ).getOrThrow()
        val snapshot = AdBlockFilterEngine.buildMatcherSnapshot(
            context = context,
            enabledLists = emptyList(),
            customRules = listOf(custom),
            activeProfileId = "BALANCED",
            domainBudget = 10_000
        )

        assertTrue(snapshot.matchBlockedRule("app-custom.example.test", "com.example.app").isBlocked)
        assertFalse(snapshot.matchBlockedRule("app-custom.example.test", "com.other.app").isBlocked)
        assertFalse(snapshot.matchBlockedRule("app-custom.example.test").isBlocked)

        val policy = NetworkPolicy(adMatcherSnapshot = snapshot, isAdBlockerEnabled = true)
        val matching = NetworkPolicyEngine.evaluate(
            "app-custom.example.test",
            PolicyContext.forFirewall(appPackage = "com.example.app", protocol = "DNS"),
            policy
        )
        assertTrue(matching is PolicyDecision.Block)
    }

    private fun cacheList(
        id: String,
        title: String,
        domains: List<String>,
        exceptions: List<String> = emptyList()
    ): AdFilterListEntity {
        AdBlockFilterEngine.writeCompressedCache(context, id, domains, exceptions)
        return AdFilterListEntity(
            id = id,
            title = title,
            description = "Group 5.3 test list",
            sourceUrl = "https://example.test/$id.hosts",
            category = "ads",
            isEnabled = true,
            domainCount = domains.size
        )
    }

    private fun rule(
        type: String,
        domain: String,
        profile: String,
        id: String? = null
    ): AdCustomRuleEntity {
        val validated = AdCustomRuleValidator.validate(
            ruleType = type,
            domainRaw = domain,
            profileId = profile
        ).getOrThrow()
        return if (id == null) validated else validated.copy(id = id)
    }
}
