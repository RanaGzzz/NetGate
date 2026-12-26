package com.aistudio.netgate

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.aistudio.netgate.data.local.AdFilterListEntity
import com.aistudio.netgate.data.model.AdBlockReason
import com.aistudio.netgate.service.AdBlockFilterEngine
import com.aistudio.netgate.service.AdListCategory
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
 * Stage 2A.1 classification tests: explicit core table, typed filter-list categories, fallbacks,
 * and deterministic duplicate ownership.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AdBlockClassificationTest {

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
    fun `every core domain has an explicit classification and uses it through the matcher`() {
        assertEquals(
            AdBlockFilterEngine.BUILTIN_AD_CORE_DOMAINS,
            AdBlockFilterEngine.CORE_DOMAIN_REASONS.keys
        )
        val snapshot = coreSnapshot()

        for (domain in AdBlockFilterEngine.BUILTIN_AD_CORE_DOMAINS) {
            val expected = AdBlockFilterEngine.CORE_DOMAIN_REASONS.getValue(domain)
            val result = snapshot.matchBlockedRule(domain)
            assertTrue("$domain must stay blocked", result.isBlocked)
            assertEquals(domain, result.matchedRuleDomain)
            assertEquals("wrong classification for $domain", expected, result.blockReason)
            assertEquals("NetGate Core Ad Shield", result.filterListTitle)
        }

        // Subdomains inherit the classification of the core rule that matched.
        val subdomain = snapshot.matchBlockedRule("cdn.doubleclick.net")
        assertTrue(subdomain.isBlocked)
        assertEquals("doubleclick.net", subdomain.matchedRuleDomain)
        assertEquals(AdBlockReason.ADS, subdomain.blockReason)
    }

    @Test
    fun `core classifications come from the explicit table not name substrings`() {
        val expected = mapOf(
            "doubleclick.net" to AdBlockReason.ADS,
            "app-measurement.com" to AdBlockReason.TRACKER,
            "google-analytics.com" to AdBlockReason.TRACKER,
            "graph.facebook.com" to AdBlockReason.TRACKER,
            "events.reddit.com" to AdBlockReason.TRACKER,
            "ads.twitter.com" to AdBlockReason.ADS,
            "analytics.twitter.com" to AdBlockReason.TRACKER,
            "sentry.io" to AdBlockReason.TELEMETRY,
            "firebase-settings.crashlytics.com" to AdBlockReason.TELEMETRY,
            "datadoghq.com" to AdBlockReason.TELEMETRY,
            "mdp-appconf-sg.heytapdl.com" to AdBlockReason.ADS,
            "ads.samsung.com" to AdBlockReason.ADS,
            "samsungads.com" to AdBlockReason.ADS,
            "smetrics.samsung.com" to AdBlockReason.TELEMETRY,
            "ad.xiaomi.com" to AdBlockReason.ADS,
            "sdkconfig.ad.xiaomi.com" to AdBlockReason.ADS,
            "data.mistat.xiaomi.com" to AdBlockReason.TELEMETRY,
            "tracking.miui.com" to AdBlockReason.TELEMETRY
        )
        for ((domain, reason) in expected) {
            assertEquals(domain, reason, AdBlockFilterEngine.CORE_DOMAIN_REASONS[domain])
        }

        // A domain whose name looks like telemetry or analytics is not inferred by substring.
        val list = cacheList(
            id = "test_class_no_heuristic",
            title = "No Heuristic List",
            domains = listOf("my-analytics-telemetry.example.com")
        )
        val snapshot = AdBlockFilterEngine.buildMatcherSnapshot(
            context = context,
            enabledLists = listOf(list),
            domainBudget = 10_000
        )
        val match = snapshot.matchBlockedRule("my-analytics-telemetry.example.com")
        assertTrue(match.isBlocked)
        assertEquals(AdBlockReason.ADS, match.blockReason)
    }

    @Test
    fun `all 21 default filter lists have explicit typed categories`() {
        val expected = mapOf(
            "oisd_big" to AdListCategory.MIXED,
            "adguard_dns" to AdListCategory.MIXED,
            "hagezi_normal" to AdListCategory.MIXED,
            "hagezi_tif" to AdListCategory.MALWARE,
            "easylist_privacy" to AdListCategory.TRACKER,
            "adaway_hosts" to AdListCategory.ADS,
            "urlhaus_malware" to AdListCategory.MALWARE,
            "oem_telemetry" to AdListCategory.TELEMETRY,
            "stevenblack" to AdListCategory.MIXED,
            "peter_lowe" to AdListCategory.TRACKER,
            "phishing_army" to AdListCategory.PHISHING,
            "openphish" to AdListCategory.PHISHING,
            "hagezi_badware" to AdListCategory.MALWARE,
            "hagezi_dyndns" to AdListCategory.MALWARE,
            "notrack_tracker" to AdListCategory.TRACKER,
            "windows_spy_blocker" to AdListCategory.TELEMETRY,
            "samsung_telemetry" to AdListCategory.TELEMETRY,
            "xiaomi_telemetry" to AdListCategory.TELEMETRY,
            "huawei_telemetry" to AdListCategory.TELEMETRY,
            "firebog_advertising" to AdListCategory.ADS,
            "firebog_tracking" to AdListCategory.TRACKER,
            "netapi_adult_strict" to AdListCategory.ADULT
        )
        val defaultIds = AdBlockFilterEngine.DEFAULT_AD_FILTER_LISTS.map { it.id }.toSet()
        assertEquals(22, defaultIds.size)
        assertEquals(expected.keys, defaultIds)
        assertEquals(expected.keys, AdBlockFilterEngine.LIST_CATEGORY_BY_ID.keys)

        for ((id, category) in expected) {
            assertEquals(id, category, AdBlockFilterEngine.listCategoryFor(id))
            assertEquals(id, category.fallbackReason, AdBlockFilterEngine.blockReasonForList(id))
        }

        // Peter Lowe keeps its existing TRACKER classification from its id and "Trackers" metadata.
        assertEquals(AdListCategory.TRACKER, AdBlockFilterEngine.listCategoryFor("peter_lowe"))
        assertEquals(AdBlockReason.TRACKER, AdBlockFilterEngine.blockReasonForList("peter_lowe"))

        // Broad mixed lists and unknown lists keep the documented ADS fallback.
        assertEquals(AdBlockReason.ADS, AdListCategory.MIXED.fallbackReason)
        assertEquals(AdBlockReason.ADS, AdListCategory.UNKNOWN.fallbackReason)
        assertEquals(AdBlockReason.MALWARE, AdListCategory.MALWARE.fallbackReason)
        assertEquals(AdBlockReason.PHISHING, AdListCategory.PHISHING.fallbackReason)
    }

    @Test
    fun `unknown lists stay UNKNOWN and ignore free-text categories`() {
        assertEquals(AdListCategory.UNKNOWN, AdBlockFilterEngine.listCategoryFor("not_a_real_list"))
        assertEquals(AdBlockReason.ADS, AdBlockFilterEngine.blockReasonForList("not_a_real_list"))
        // The free-text catalog category is not parsed for classification.
        assertEquals(
            AdBlockReason.ADS,
            AdBlockFilterEngine.blockReasonForList("not_a_real_list", "Malware & Phishing")
        )
        assertEquals(
            AdBlockReason.ADS,
            AdBlockFilterEngine.blockReasonForList("adaway_hosts", "Telemetry")
        )
        assertEquals(
            AdBlockReason.TRACKER,
            AdBlockFilterEngine.blockReasonForList("easylist_privacy", "Ads")
        )

        val list = cacheList(
            id = "test_class_unknown_list",
            title = "Unknown List",
            domains = listOf("mystery.example.com")
        )
        val snapshot = AdBlockFilterEngine.buildMatcherSnapshot(
            context = context,
            enabledLists = listOf(list),
            domainBudget = 10_000
        )
        val match = snapshot.matchBlockedRule("mystery.example.com")
        assertTrue(match.isBlocked)
        assertEquals("Unknown List", match.filterListTitle)
        assertEquals(AdBlockReason.ADS, match.blockReason)
    }

    @Test
    fun `list categories classify matched domains end to end`() {
        // The snapshot classifies by list id, which is also the cache file key.
        val lists = listOf(
            cacheList("adaway_hosts", "Ads List", listOf("ads.example.test")),
            cacheList("easylist_privacy", "Tracker List", listOf("tracker.example.test")),
            cacheList("oem_telemetry", "Telemetry List", listOf("telemetry.example.test")),
            cacheList("urlhaus_malware", "Malware List", listOf("malware.example.test")),
            cacheList("phishing_army", "Phishing List", listOf("phish.example.test")),
            cacheList("oisd_big", "Mixed List", listOf("mixed.example.test"))
        )
        val snapshot = AdBlockFilterEngine.buildMatcherSnapshot(
            context = context,
            enabledLists = lists,
            domainBudget = 10_000
        )

        assertEquals(AdBlockReason.ADS, snapshot.matchBlockedRule("ads.example.test").blockReason)
        assertEquals(AdBlockReason.TRACKER, snapshot.matchBlockedRule("tracker.example.test").blockReason)
        assertEquals(AdBlockReason.TELEMETRY, snapshot.matchBlockedRule("telemetry.example.test").blockReason)
        assertEquals(AdBlockReason.MALWARE, snapshot.matchBlockedRule("malware.example.test").blockReason)
        assertEquals(AdBlockReason.PHISHING, snapshot.matchBlockedRule("phish.example.test").blockReason)
        assertEquals(AdBlockReason.ADS, snapshot.matchBlockedRule("mixed.example.test").blockReason)
    }

    @Test
    fun `duplicate domains keep first-writer ownership and classification`() {
        val trackerList = AdFilterListEntity(
            id = "easylist_privacy",
            title = "EasyPrivacy",
            description = "Test tracker list",
            sourceUrl = "https://example.test/tracker.hosts",
            category = "Trackers",
            isEnabled = true,
            domainCount = 1
        )
        val adsList = AdFilterListEntity(
            id = "adaway_hosts",
            title = "AdAway Mobile Ads",
            description = "Test ads list",
            sourceUrl = "https://example.test/ads.hosts",
            category = "Mobile Ads",
            isEnabled = true,
            domainCount = 2
        )
        AdBlockFilterEngine.writeCompressedCache(
            context,
            trackerList.id,
            listOf("shared.example.test", "doubleclick.net")
        )
        createdListIds += trackerList.id
        AdBlockFilterEngine.writeCompressedCache(
            context,
            adsList.id,
            listOf("shared.example.test", "second.example.test")
        )
        createdListIds += adsList.id

        val trackerFirst = AdBlockFilterEngine.buildMatcherSnapshot(
            context = context,
            enabledLists = listOf(trackerList, adsList),
            domainBudget = 10_000
        )
        // Core shield loads first, so it keeps the duplicate core domain.
        val core = trackerFirst.matchBlockedRule("doubleclick.net")
        assertTrue(core.isBlocked)
        assertEquals("NetGate Core Ad Shield", core.filterListTitle)
        assertEquals(AdBlockReason.ADS, core.blockReason)
        // The first enabled list keeps a duplicate shared domain.
        val shared = trackerFirst.matchBlockedRule("shared.example.test")
        assertTrue(shared.isBlocked)
        assertEquals("EasyPrivacy", shared.filterListTitle)
        assertEquals(AdBlockReason.TRACKER, shared.blockReason)
        // A domain that only the later list owns uses that list's category.
        val second = trackerFirst.matchBlockedRule("second.example.test")
        assertTrue(second.isBlocked)
        assertEquals("AdAway Mobile Ads", second.filterListTitle)
        assertEquals(AdBlockReason.ADS, second.blockReason)
        assertTrue(trackerFirst.duplicatesRemovedCount >= 1)

        // Reversing list order deterministically reverses ownership for the duplicate domain.
        val adsFirst = AdBlockFilterEngine.buildMatcherSnapshot(
            context = context,
            enabledLists = listOf(adsList, trackerList),
            domainBudget = 10_000
        )
        val sharedAdsFirst = adsFirst.matchBlockedRule("shared.example.test")
        assertTrue(sharedAdsFirst.isBlocked)
        assertEquals("AdAway Mobile Ads", sharedAdsFirst.filterListTitle)
        assertEquals(AdBlockReason.ADS, sharedAdsFirst.blockReason)
        assertEquals(
            "NetGate Core Ad Shield",
            adsFirst.matchBlockedRule("doubleclick.net").filterListTitle
        )

        // Exceptions still win at the same domain specificity.
        val exceptionList = cacheList(
            id = "test_class_exception",
            title = "Exception List",
            domains = listOf("shared.example.test"),
            exceptions = listOf("shared.example.test")
        )
        val withException = AdBlockFilterEngine.buildMatcherSnapshot(
            context = context,
            enabledLists = listOf(trackerList, adsList, exceptionList),
            domainBudget = 10_000
        )
        assertFalse(withException.matchBlockedRule("shared.example.test").isBlocked)
    }

    private fun coreSnapshot() = AdBlockFilterEngine.buildMatcherSnapshot(
        context = context,
        enabledLists = emptyList(),
        domainBudget = AdBlockFilterEngine.BUILTIN_AD_CORE_DOMAINS.size
    )

    private fun cacheList(
        id: String,
        title: String,
        domains: List<String>,
        exceptions: List<String> = emptyList()
    ): AdFilterListEntity {
        AdBlockFilterEngine.writeCompressedCache(context, id, domains, exceptions)
        createdListIds += id
        return AdFilterListEntity(
            id = id,
            title = title,
            description = "Stage 2A.1 test list",
            sourceUrl = "https://example.test/$id.hosts",
            category = "ads",
            isEnabled = true,
            domainCount = domains.size
        )
    }
}
