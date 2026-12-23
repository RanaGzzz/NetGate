package com.aistudio.netgate

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.aistudio.netgate.data.local.AdFilterListEntity
import com.aistudio.netgate.data.model.AdBlockReason
import com.aistudio.netgate.service.AdBlockFilterEngine
import com.aistudio.netgate.service.AdBlockMatcherSnapshot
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

/**
 * Stage 1B coverage tests for ordinary browser and in-app ad/tracker blocking through the
 * core shield and downloaded lists.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AdBlockCoverageTest {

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
    fun `core shield blocks browser ad and tracker domains and allows clean browsing`() {
        val policy = corePolicy()
        val context = PolicyContext.forFirewall(protocol = "DNS")

        for (domain in listOf(
            "securepubads.g.doubleclick.net",
            "www.google-analytics.com",
            "analytics.google.com"
        )) {
            val decision = NetworkPolicyEngine.evaluate(domain, context, policy)
            assertTrue("$domain must be blocked", decision is PolicyDecision.Block)
            assertEquals(
                PolicyDecision.BlockCategory.AD_TRACKER,
                (decision as PolicyDecision.Block).category
            )
            assertTrue(decision.isAdBlock)
        }

        for (domain in listOf("en.wikipedia.org", "www.google.com")) {
            assertTrue(
                "$domain must stay allowed",
                NetworkPolicyEngine.evaluate(domain, context, policy) is PolicyDecision.Allow
            )
        }
    }

    @Test
    fun `core shield blocks in-app ad and tracker domains including HeyTap telemetry`() {
        val policy = corePolicy()
        val context = PolicyContext.forFirewall(
            appPackage = "com.oplus.bds",
            protocol = "DNS"
        )

        for (domain in listOf(
            "api.applovin.com",
            "app-measurement.com",
            "mdp-appconf-sg.heytapdl.com"
        )) {
            val decision = NetworkPolicyEngine.evaluate(domain, context, policy)
            assertTrue("$domain must be blocked in apps", decision is PolicyDecision.Block)
            val block = decision as PolicyDecision.Block
            assertEquals(PolicyDecision.BlockCategory.AD_TRACKER, block.category)
            assertEquals("NetGate Core Ad Shield", block.filterListName)
        }

        val heyTap = policy.adMatcherSnapshot.matchBlockedRule("mdp-appconf-sg.heytapdl.com")
        assertTrue(heyTap.isBlocked)
        assertEquals("mdp-appconf-sg.heytapdl.com", heyTap.matchedRuleDomain)
        assertEquals(AdBlockReason.ADS, heyTap.blockReason)

        // Subdomains of the evidenced host inherit the rule.
        assertTrue(
            policy.adMatcherSnapshot.matchBlockedRule("sub.mdp-appconf-sg.heytapdl.com").isBlocked
        )
        assertTrue(
            NetworkPolicyEngine.evaluate("sub.mdp-appconf-sg.heytapdl.com", context, policy)
                is PolicyDecision.Block
        )

        // Unrelated sibling hosts under heytapdl.com are not blocked by this narrow rule.
        for (sibling in listOf("mdp-appconf-eu.heytapdl.com", "other.heytapdl.com", "heytapdl.com")) {
            assertFalse(
                "$sibling must not be blocked by the narrow HeyTap rule",
                policy.adMatcherSnapshot.matchBlockedRule(sibling).isBlocked
            )
        }
    }

    @Test
    fun `user allowlist and filter exceptions override blocked domains`() {
        val blockedList = cacheList(
            id = "test_stage1b_allow",
            domains = listOf("allow.example.com", "tracker.example.com", "example.org")
        )
        val exceptionList = cacheList(
            id = "test_stage1b_exception",
            domains = emptyList(),
            exceptions = listOf("safe.example.org")
        )
        val snapshot = AdBlockFilterEngine.buildMatcherSnapshot(
            context = context,
            enabledLists = listOf(blockedList, exceptionList),
            domainBudget = 10_000
        )
        val policy = NetworkPolicy(
            adMatcherSnapshot = snapshot,
            isAdBlockerEnabled = true,
            whitelistedDomains = setOf("allow.example.com")
        )
        val context = PolicyContext.forFirewall(protocol = "DNS")

        val allowlisted = NetworkPolicyEngine.evaluate("allow.example.com", context, policy)
        assertTrue(allowlisted is PolicyDecision.Allow)
        assertTrue((allowlisted as PolicyDecision.Allow).isWhitelisted)
        assertTrue(NetworkPolicyEngine.evaluate("sub.allow.example.com", context, policy) is PolicyDecision.Allow)

        assertTrue(NetworkPolicyEngine.evaluate("tracker.example.com", context, policy) is PolicyDecision.Block)
        assertTrue(NetworkPolicyEngine.evaluate("other.example.org", context, policy) is PolicyDecision.Block)
        assertTrue(NetworkPolicyEngine.evaluate("safe.example.org", context, policy) is PolicyDecision.Allow)
    }

    @Test
    fun `duplicate and conflicting rules are deterministic`() {
        val listA = cacheList(
            id = "test_stage1b_dup_a",
            domains = listOf("doubleclick.net", "dup.example.com", "conflict.example.com"),
            exceptions = listOf("conflict.example.com")
        )
        val listB = cacheList(
            id = "test_stage1b_dup_b",
            domains = listOf("doubleclick.net", "dup.example.com"),
            exceptions = listOf("conflict.example.com")
        )

        val snapshot = AdBlockFilterEngine.buildMatcherSnapshot(
            context = context,
            enabledLists = listOf(listA, listB),
            domainBudget = 10_000
        )

        assertTrue(snapshot.blockedDomains.contains("doubleclick.net"))
        assertTrue(snapshot.blockedDomains.contains("dup.example.com"))
        assertTrue(snapshot.duplicatesRemovedCount >= 3)
        // The core shield loads first and keeps ownership of a duplicated core domain.
        assertEquals("doubleclick.net", snapshot.matchBlockedRule("doubleclick.net").matchedRuleDomain)
        assertEquals(
            "NetGate Core Ad Shield",
            snapshot.matchBlockedRule("doubleclick.net").filterListTitle
        )
        // A duplicate block rule still blocks once per unique domain.
        assertEquals("dup.example.com", snapshot.matchBlockedRule("dup.example.com").matchedRuleDomain)
        // A block and an exception on the same domain resolve to the exception.
        assertFalse(snapshot.matchBlockedRule("conflict.example.com").isBlocked)
    }

    @Test
    fun `invalid and malformed filter entries are ignored`() {
        val list = cacheList(
            id = "test_stage1b_invalid",
            domains = listOf(
                "valid-coverage.example.com",
                "||bad host^",
                "0.0.0.0 localhost",
                "example.com##.ad-banner",
                "javascript:alert(1)",
                "https://"
            ),
            exceptions = listOf("@@not a host", "safe.example.com")
        )

        val snapshot = AdBlockFilterEngine.buildMatcherSnapshot(
            context = context,
            enabledLists = listOf(list),
            domainBudget = 10_000
        )

        assertEquals(
            AdBlockFilterEngine.BUILTIN_AD_CORE_DOMAINS.size + 1,
            snapshot.blockedDomains.size
        )
        assertTrue(snapshot.blockedDomains.contains("valid-coverage.example.com"))
        assertTrue(snapshot.exceptionDomains.contains("safe.example.com"))
        assertEquals(1, snapshot.exceptionDomains.size)
    }

    @Test
    fun `core shield respects the memory budget and keeps lookup fast`() {
        val coreOnly = AdBlockFilterEngine.buildMatcherSnapshot(
            context = context,
            enabledLists = emptyList(),
            domainBudget = AdBlockFilterEngine.BUILTIN_AD_CORE_DOMAINS.size
        )
        assertEquals(
            AdBlockFilterEngine.BUILTIN_AD_CORE_DOMAINS.size,
            coreOnly.totalBlockedCount
        )

        val list = cacheList(
            id = "test_stage1b_budget",
            domains = (1..50).map { "budget$it.example.com" }
        )
        val budget = AdBlockFilterEngine.BUILTIN_AD_CORE_DOMAINS.size + 10
        val limited = AdBlockFilterEngine.buildMatcherSnapshot(
            context = context,
            enabledLists = listOf(list),
            domainBudget = budget
        )
        assertEquals(budget, limited.totalBlockedCount)
        assertTrue(limited.blockedDomains.contains("budget1.example.com"))
        assertFalse(limited.blockedDomains.contains("budget50.example.com"))

        val startNs = System.nanoTime()
        var blockedHits = 0
        for (index in 0 until 5_000) {
            val probe = if (index % 2 == 0) {
                "mdp-appconf-sg.heytapdl.com"
            } else {
                "clean$index.example.net"
            }
            if (coreOnly.isBlockedByAdFilter(probe)) blockedHits++
        }
        val elapsedMs = (System.nanoTime() - startNs) / 1_000_000L
        assertEquals(2_500, blockedHits)
        assertTrue("5000 lookups took ${elapsedMs}ms", elapsedMs < 5_000L)
    }

    private fun corePolicy(): NetworkPolicy = NetworkPolicy(
        adMatcherSnapshot = AdBlockMatcherSnapshot(
            blockedDomains = AdBlockFilterEngine.BUILTIN_AD_CORE_DOMAINS,
            exceptionDomains = emptySet()
        ),
        isAdBlockerEnabled = true
    )

    private fun cacheList(
        id: String,
        domains: List<String>,
        exceptions: List<String> = emptyList()
    ): AdFilterListEntity {
        AdBlockFilterEngine.writeCompressedCache(context, id, domains, exceptions)
        createdListIds += id
        return AdFilterListEntity(
            id = id,
            title = "Test $id",
            description = "Stage 1B test list",
            sourceUrl = "https://example.test/$id.hosts",
            category = "ads",
            isEnabled = true,
            domainCount = domains.size
        )
    }
}
