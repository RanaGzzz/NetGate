package com.aistudio.netgate

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.aistudio.netgate.data.local.AdFilterListEntity
import com.aistudio.netgate.data.model.AdBlockProvenance
import com.aistudio.netgate.data.model.AdBlockReason
import com.aistudio.netgate.data.model.AdRuleSource
import com.aistudio.netgate.data.model.DnsQueryLogEntry
import com.aistudio.netgate.data.model.DnsQueryStatus
import com.aistudio.netgate.data.model.WebsiteFilterMode
import com.aistudio.netgate.service.AdBlockAnalyticsHub
import com.aistudio.netgate.service.AdBlockFilterEngine
import com.aistudio.netgate.service.AdBlockMatcherSnapshot
import com.aistudio.netgate.service.AdRuleMatchMeta
import com.aistudio.netgate.service.NetGateVpnService
import com.aistudio.netgate.service.ProxyFilterDecision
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
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Stage 2A.2 provenance tests: matcher attribution, ownerless domains, duplicate ownership,
 * domain-versus-path precedence, YouTube/custom rules, proxy/DNS propagation and VPN logging.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AdBlockProvenanceTest {

    private lateinit var context: Context
    private val createdListIds = mutableListOf<String>()

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        AdBlockAnalyticsHub.clear()
    }

    @After
    fun tearDown() {
        createdListIds.forEach { AdBlockFilterEngine.deleteCacheFiles(context, it) }
        createdListIds.clear()
        AdBlockAnalyticsHub.clear()
    }

    @Test
    fun `matcher provenance distinguishes core and downloaded list rules`() {
        val coreSnapshot = AdBlockFilterEngine.buildMatcherSnapshot(
            context = context,
            enabledLists = emptyList(),
            domainBudget = AdBlockFilterEngine.BUILTIN_AD_CORE_DOMAINS.size
        )
        val core = coreSnapshot.matchBlockedRule("cdn.doubleclick.net")
        assertTrue(core.isBlocked)
        assertEquals(AdRuleSource.BUILTIN_CORE, core.provenance.source)
        assertEquals("doubleclick.net", core.provenance.matchedRuleDomain)
        assertEquals("", core.provenance.sourceListId)
        assertEquals("", core.provenance.sourceListTitle)
        assertEquals("", core.provenance.ruleIdentifier)
        // Display fields stay unchanged for compatibility.
        assertEquals("doubleclick.net", core.matchedRuleDomain)
        assertEquals("NetGate Core Ad Shield", core.filterListTitle)
        assertEquals(AdBlockReason.ADS, core.blockReason)

        val trackerList = cacheList(
            id = "easylist_privacy",
            title = "EasyPrivacy",
            domains = listOf("tracker.example.test")
        )
        val listSnapshot = AdBlockFilterEngine.buildMatcherSnapshot(
            context = context,
            enabledLists = listOf(trackerList),
            domainBudget = 10_000
        )
        val listMatch = listSnapshot.matchBlockedRule("sub.tracker.example.test")
        assertTrue(listMatch.isBlocked)
        assertEquals(AdRuleSource.FILTER_LIST, listMatch.provenance.source)
        assertEquals("easylist_privacy", listMatch.provenance.sourceListId)
        assertEquals("EasyPrivacy", listMatch.provenance.sourceListTitle)
        assertEquals("tracker.example.test", listMatch.provenance.matchedRuleDomain)
        assertEquals("", listMatch.provenance.ruleIdentifier)
        assertEquals("EasyPrivacy", listMatch.filterListTitle)
        assertEquals(AdBlockReason.TRACKER, listMatch.blockReason)

        // A list with an unknown id still keeps its real entity provenance.
        val unknownIdList = cacheList(
            id = "mystery_list",
            title = "Mystery List",
            domains = listOf("mystery.example.test")
        )
        val unknownIdSnapshot = AdBlockFilterEngine.buildMatcherSnapshot(
            context = context,
            enabledLists = listOf(unknownIdList),
            domainBudget = 10_000
        )
        val unknownIdMatch = unknownIdSnapshot.matchBlockedRule("mystery.example.test")
        assertEquals(AdRuleSource.FILTER_LIST, unknownIdMatch.provenance.source)
        assertEquals("mystery_list", unknownIdMatch.provenance.sourceListId)
        assertEquals("Mystery List", unknownIdMatch.provenance.sourceListTitle)
        assertEquals(AdBlockReason.ADS, unknownIdMatch.blockReason)
    }

    @Test
    fun `ownerless domains stay explicitly unknown and keep the display fallback`() {
        val snapshot = AdBlockMatcherSnapshot(
            blockedDomains = setOf("orphan.example", "exception.example"),
            exceptionDomains = setOf("exception.example")
        )
        val orphan = snapshot.matchBlockedRule("orphan.example")
        assertTrue(orphan.isBlocked)
        assertEquals(AdRuleSource.UNKNOWN, orphan.provenance.source)
        assertEquals("orphan.example", orphan.provenance.matchedRuleDomain)
        assertEquals("", orphan.provenance.sourceListId)
        assertEquals("", orphan.provenance.sourceListTitle)
        assertEquals("", orphan.provenance.ruleIdentifier)
        // Existing display fields are unchanged.
        assertEquals("NetGate Core Ad Shield", orphan.filterListTitle)
        assertEquals(AdBlockReason.ADS, orphan.blockReason)

        assertFalse(snapshot.matchBlockedRule("exception.example").isBlocked)
        assertEquals(
            AdBlockProvenance.UNKNOWN,
            snapshot.matchBlockedRule("exception.example").provenance
        )
    }

    @Test
    fun `duplicate ownership keeps core and first list provenance`() {
        val trackerList = cacheList(
            id = "easylist_privacy",
            title = "EasyPrivacy",
            domains = listOf("shared.example.test", "doubleclick.net")
        )
        val adsList = cacheList(
            id = "adaway_hosts",
            title = "AdAway Mobile Ads",
            domains = listOf("shared.example.test", "second.example.test")
        )

        val trackerFirst = AdBlockFilterEngine.buildMatcherSnapshot(
            context = context,
            enabledLists = listOf(trackerList, adsList),
            domainBudget = 10_000
        )
        val coreDup = trackerFirst.matchBlockedRule("doubleclick.net")
        assertEquals(AdRuleSource.BUILTIN_CORE, coreDup.provenance.source)
        assertEquals(AdBlockReason.ADS, coreDup.blockReason)

        val shared = trackerFirst.matchBlockedRule("shared.example.test")
        assertEquals(AdRuleSource.FILTER_LIST, shared.provenance.source)
        assertEquals("easylist_privacy", shared.provenance.sourceListId)
        assertEquals("EasyPrivacy", shared.provenance.sourceListTitle)
        assertEquals(AdBlockReason.TRACKER, shared.blockReason)

        val second = trackerFirst.matchBlockedRule("second.example.test")
        assertEquals("adaway_hosts", second.provenance.sourceListId)
        assertEquals("AdAway Mobile Ads", second.provenance.sourceListTitle)
        assertEquals(AdBlockReason.ADS, second.blockReason)

        // Reversing list order deterministically reverses ownership and provenance.
        val adsFirst = AdBlockFilterEngine.buildMatcherSnapshot(
            context = context,
            enabledLists = listOf(adsList, trackerList),
            domainBudget = 10_000
        )
        val sharedAdsFirst = adsFirst.matchBlockedRule("shared.example.test")
        assertEquals("adaway_hosts", sharedAdsFirst.provenance.sourceListId)
        assertEquals("AdAway Mobile Ads", sharedAdsFirst.provenance.sourceListTitle)
        assertEquals(AdBlockReason.ADS, sharedAdsFirst.blockReason)
        assertEquals(
            AdRuleSource.BUILTIN_CORE,
            adsFirst.matchBlockedRule("doubleclick.net").provenance.source
        )
    }

    @Test
    fun `policy provenance distinguishes domain path youtube and custom rules`() {
        val listSnapshot = snapshotFor(
            "tracker.example.test" to AdRuleMatchMeta(
                "easylist_privacy",
                "EasyPrivacy",
                AdBlockReason.TRACKER
            )
        )
        val policy = NetworkPolicy(
            adMatcherSnapshot = listSnapshot,
            isAdBlockerEnabled = true
        )
        val dnsContext = PolicyContext.forFirewall(protocol = "DNS")

        val domainBlock = NetworkPolicyEngine.evaluate(
            "sub.tracker.example.test",
            dnsContext,
            policy
        ) as PolicyDecision.Block
        assertEquals(PolicyDecision.BlockCategory.AD_TRACKER, domainBlock.category)
        assertEquals(AdRuleSource.FILTER_LIST, domainBlock.provenance.source)
        assertEquals("easylist_privacy", domainBlock.provenance.sourceListId)
        assertEquals("tracker.example.test", domainBlock.provenance.matchedRuleDomain)

        // When both the domain and the path match, the domain provenance wins.
        val both = NetworkPolicyEngine.evaluate(
            rawDomain = "sub.tracker.example.test",
            context = PolicyContext.forFirewall(pathAndQuery = "/pagead/ads.js", protocol = "HTTPS"),
            policy = policy
        ) as PolicyDecision.Block
        assertEquals(AdRuleSource.FILTER_LIST, both.provenance.source)
        assertEquals("easylist_privacy", both.provenance.sourceListId)

        // A path-only block is a URL_PATH rule and does not claim a list origin.
        val pathOnly = NetworkPolicyEngine.evaluate(
            rawDomain = "cdn.clean.example.org",
            context = PolicyContext.forFirewall(pathAndQuery = "/pagead/ads.js", protocol = "HTTPS"),
            policy = policy
        ) as PolicyDecision.Block
        assertEquals(PolicyDecision.BlockCategory.AD_TRACKER, pathOnly.category)
        assertEquals(AdRuleSource.URL_PATH, pathOnly.provenance.source)
        assertEquals("ad_tracker_url_path", pathOnly.provenance.ruleIdentifier)
        assertEquals("", pathOnly.provenance.matchedRuleDomain)
        assertEquals("", pathOnly.provenance.sourceListId)
        assertEquals("", pathOnly.provenance.sourceListTitle)

        val youtubePolicy = NetworkPolicy(isYoutubeAdBlockEnabled = true)
        val ytDomain = NetworkPolicyEngine.evaluate("ads.youtube.com", dnsContext, youtubePolicy) as PolicyDecision.Block
        assertEquals(PolicyDecision.BlockCategory.YOUTUBE_AD, ytDomain.category)
        assertEquals(AdRuleSource.YOUTUBE_RULE, ytDomain.provenance.source)
        assertEquals("youtube_domain", ytDomain.provenance.ruleIdentifier)
        assertEquals("ads.youtube.com", ytDomain.provenance.matchedRuleDomain)
        assertEquals("", ytDomain.provenance.sourceListId)

        val ytPath = NetworkPolicyEngine.evaluate(
            rawDomain = "www.youtube.com",
            context = PolicyContext.forFirewall(
                pathAndQuery = "/youtubei/v1/player/ad_break",
                protocol = "HTTPS"
            ),
            policy = youtubePolicy
        ) as PolicyDecision.Block
        assertEquals(AdRuleSource.YOUTUBE_RULE, ytPath.provenance.source)
        assertEquals("youtube_path", ytPath.provenance.ruleIdentifier)
        assertEquals("", ytPath.provenance.matchedRuleDomain)
        assertEquals("", ytPath.provenance.sourceListId)

        val customPolicy = NetworkPolicy(
            websiteFilterMode = WebsiteFilterMode.BLOCKLIST,
            blockedDomains = setOf("example.com")
        )
        val custom = NetworkPolicyEngine.evaluate("ads.example.com", dnsContext, customPolicy) as PolicyDecision.Block
        assertEquals(PolicyDecision.BlockCategory.WEBSITE_BLOCKLIST, custom.category)
        assertEquals(AdRuleSource.CUSTOM_RULE, custom.provenance.source)
        assertEquals("website_block_rule", custom.provenance.ruleIdentifier)
        assertEquals("example.com", custom.provenance.matchedRuleDomain)
        assertEquals("", custom.provenance.sourceListId)
        assertEquals("", custom.provenance.sourceListTitle)

        val lockdownPolicy = NetworkPolicy(websiteFilterMode = WebsiteFilterMode.WHITELIST_ONLY)
        val lockdown = NetworkPolicyEngine.evaluate("other.example", dnsContext, lockdownPolicy) as PolicyDecision.Block
        assertEquals(PolicyDecision.BlockCategory.WHITELIST_LOCKDOWN, lockdown.category)
        assertEquals(AdRuleSource.CUSTOM_RULE, lockdown.provenance.source)
        assertEquals("whitelist_lockdown", lockdown.provenance.ruleIdentifier)
        assertEquals("", lockdown.provenance.matchedRuleDomain)

        val firewallPolicy = NetworkPolicy(blockedUids = setOf(10123))
        val firewall = NetworkPolicyEngine.evaluate(
            "app.example",
            PolicyContext.forFirewall(appUid = 10123, protocol = "DNS"),
            firewallPolicy
        ) as PolicyDecision.Block
        assertEquals(PolicyDecision.BlockCategory.APP_FIREWALL, firewall.category)
        assertEquals(AdBlockProvenance.UNKNOWN, firewall.provenance)
    }

    @Test
    fun `provenance survives the proxy decision adapter and log enrichment copy`() {
        val block = PolicyDecision.Block(
            reason = "Ad & Tracker Filter",
            isAdBlock = true,
            category = PolicyDecision.BlockCategory.AD_TRACKER,
            filterListName = "EasyPrivacy",
            blockReason = AdBlockReason.TRACKER,
            provenance = AdBlockProvenance(
                source = AdRuleSource.FILTER_LIST,
                sourceListId = "easylist_privacy",
                sourceListTitle = "EasyPrivacy",
                matchedRuleDomain = "tracker.example.test"
            )
        )
        val proxy: ProxyFilterDecision = block.toProxyFilterDecision()
        assertFalse(proxy.allow)
        assertEquals(block.provenance, proxy.provenance)

        // LocalFilteringProxyServer.enrichDecisionForLog uses copy(); provenance must survive it.
        val enriched = proxy.copy(
            fullUrl = "https://tracker.example.test/ad.js",
            appPackage = "com.example.app",
            appName = "Example"
        )
        assertEquals(block.provenance, enriched.provenance)
    }

    @Test
    fun `VPN DNS logging and analytics keep provenance for the blocked domain`() {
        val controller = Robolectric.buildService(NetGateVpnService::class.java).create()
        try {
            val service = controller.get()
            val domain = "provenance-log.example.test"
            val provenance = AdBlockProvenance(
                source = AdRuleSource.FILTER_LIST,
                sourceListId = "adaway_hosts",
                sourceListTitle = "AdAway Mobile Ads",
                matchedRuleDomain = "provenance-log.example.test"
            )
            val record = NetGateVpnService::class.java.getDeclaredMethod(
                "recordDnsLog",
                String::class.java,
                DnsQueryStatus::class.java,
                String::class.java,
                String::class.java,
                String::class.java,
                String::class.java,
                String::class.java,
                AdBlockReason::class.java,
                Long::class.javaPrimitiveType,
                AdBlockProvenance::class.java,
                com.aistudio.netgate.data.model.AdBlockDiagnosticOrigin::class.java,
                com.aistudio.netgate.service.dns.CnameObservation::class.java,
                com.aistudio.netgate.service.AppAttribution::class.java,
                com.aistudio.netgate.data.model.EnforcementOutcome::class.java
            )
            record.isAccessible = true
            record.invoke(
                service,
                domain,
                DnsQueryStatus.BLOCKED_AD,
                "Ad & Tracker Filter",
                "",
                "Example",
                "com.example.app",
                "AdAway Mobile Ads",
                AdBlockReason.ADS,
                0L,
                provenance,
                com.aistudio.netgate.data.model.AdBlockDiagnosticOrigin.DNS,
                com.aistudio.netgate.service.dns.CnameObservation.unavailable(""),
                null,
                com.aistudio.netgate.data.model.EnforcementOutcome.NOT_APPLICABLE
            )

            val lockField = NetGateVpnService::class.java.getDeclaredField("dnsLogLock")
            lockField.isAccessible = true
            val queueField = NetGateVpnService::class.java.getDeclaredField("dnsLogQueue")
            queueField.isAccessible = true
            val entries = synchronized(lockField.get(null)) {
                @Suppress("UNCHECKED_CAST")
                (queueField.get(null) as kotlin.collections.ArrayDeque<DnsQueryLogEntry>).toList()
            }
            val entry = entries.first { it.domain == domain }
            assertEquals(provenance, entry.provenance)
            assertEquals("AdAway Mobile Ads", entry.filterListName)
            assertEquals(AdBlockReason.ADS, entry.blockReason)

            AdBlockAnalyticsHub.flushSnapshot()
            val stat = AdBlockAnalyticsHub.summaryFlow.value.topBlockedDomains
                .first { it.domain == domain }
            assertEquals(provenance, stat.provenance)
            assertEquals("AdAway Mobile Ads", stat.filterListName)
            assertEquals(AdBlockReason.ADS, stat.blockReason)
        } finally {
            controller.destroy()
        }
    }

    @Test
    fun `handleProxyBlockResponseWritten passes blocked decision provenance to DNS log and analytics`() {
        val controller = Robolectric.buildService(NetGateVpnService::class.java).create()
        try {
            val service = controller.get()
            val domain = "proxy-logged.example.test"
            val provenance = AdBlockProvenance(
                source = AdRuleSource.FILTER_LIST,
                sourceListId = "adaway_hosts",
                sourceListTitle = "AdAway Mobile Ads",
                matchedRuleDomain = domain
            )
            val decision = ProxyFilterDecision(
                allow = false,
                reason = "Ad & Tracker Filter",
                isAdBlock = true,
                filterListName = "AdAway Mobile Ads",
                blockReason = AdBlockReason.ADS,
                provenance = provenance
            )

            val method = NetGateVpnService::class.java.getDeclaredMethod(
                "handleProxyBlockResponseWritten",
                String::class.java,
                ProxyFilterDecision::class.java,
                Boolean::class.javaPrimitiveType
            )
            method.isAccessible = true
            method.invoke(service, domain, decision, true)

            val lockField = NetGateVpnService::class.java.getDeclaredField("dnsLogLock")
            lockField.isAccessible = true
            val queueField = NetGateVpnService::class.java.getDeclaredField("dnsLogQueue")
            queueField.isAccessible = true
            val entries = synchronized(lockField.get(null)) {
                @Suppress("UNCHECKED_CAST")
                (queueField.get(null) as kotlin.collections.ArrayDeque<DnsQueryLogEntry>).toList()
            }
            val entry = entries.first { it.domain == domain }
            assertEquals(provenance, entry.provenance)
            assertEquals("AdAway Mobile Ads", entry.filterListName)
            assertEquals(AdBlockReason.ADS, entry.blockReason)

            AdBlockAnalyticsHub.flushSnapshot()
            val stat = AdBlockAnalyticsHub.summaryFlow.value.topBlockedDomains
                .first { it.domain == domain }
            assertEquals(provenance, stat.provenance)
        } finally {
            controller.destroy()
        }
    }

    @Test
    fun `hotspot client and DoH canary blocks retain unknown provenance`() {
        val hotspotPolicy = NetworkPolicy(
            hotspotBlockedClientIps = setOf("10.0.0.5")
        )
        val hotspot = NetworkPolicyEngine.evaluate(
            "example.com",
            PolicyContext.forHotspot(clientIp = "10.0.0.5", protocol = "DNS"),
            hotspotPolicy
        ) as PolicyDecision.Block
        assertEquals(PolicyDecision.BlockCategory.HOTSPOT_CLIENT_BANNED, hotspot.category)
        assertEquals(AdBlockProvenance.UNKNOWN, hotspot.provenance)

        val canary = NetworkPolicyEngine.evaluate(
            "dns.google",
            PolicyContext.forFirewall(protocol = "DNS"),
            NetworkPolicy()
        ) as PolicyDecision.Block
        assertEquals(PolicyDecision.BlockCategory.DOH_BYPASS_CANARY, canary.category)
        assertEquals(AdBlockProvenance.UNKNOWN, canary.provenance)
    }

    @Test
    fun `list beyond tracked owner cap has unknown provenance`() {
        val lists = (1..125).map { index ->
            cacheList(
                id = "overflow_owner_list_$index",
                title = "Overflow Owner List $index",
                domains = listOf("overflow-owner-$index.example.test")
            )
        }
        val snapshot = AdBlockFilterEngine.buildMatcherSnapshot(
            context = context,
            enabledLists = lists,
            domainBudget = 100_000
        )
        val match = snapshot.matchBlockedRule("overflow-owner-125.example.test")
        assertTrue(match.isBlocked)
        assertEquals(AdRuleSource.UNKNOWN, match.provenance.source)
        assertEquals("", match.provenance.sourceListId)
        assertEquals("", match.provenance.sourceListTitle)
        assertEquals("", match.provenance.ruleIdentifier)
        assertEquals("NetGate Core Ad Shield", match.filterListTitle)
    }


    private fun snapshotFor(vararg owners: Pair<String, AdRuleMatchMeta>): AdBlockMatcherSnapshot {
        val metas = owners.map { it.second }.distinct()
        return AdBlockMatcherSnapshot(
            blockedDomains = owners.map { it.first }.toSet(),
            exceptionDomains = emptySet(),
            ownerListIndex = owners.associate { (domain, meta) ->
                domain to metas.indexOf(meta).toByte()
            },
            ownerListMeta = metas
        )
    }

    private fun cacheList(
        id: String,
        title: String,
        domains: List<String>
    ): AdFilterListEntity {
        AdBlockFilterEngine.writeCompressedCache(context, id, domains)
        createdListIds += id
        return AdFilterListEntity(
            id = id,
            title = title,
            description = "Stage 2A.2 test list",
            sourceUrl = "https://example.test/$id.hosts",
            category = "ads",
            isEnabled = true,
            domainCount = domains.size
        )
    }
}
