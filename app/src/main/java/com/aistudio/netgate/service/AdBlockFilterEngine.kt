package com.aistudio.netgate.service

import android.content.Context
import com.aistudio.netgate.data.local.AdCustomRuleEntity
import com.aistudio.netgate.data.local.AdCustomRuleType
import com.aistudio.netgate.data.local.AdCustomRuleValidator
import com.aistudio.netgate.data.local.AdFilterListEntity
import com.aistudio.netgate.data.model.AdBlockProvenance
import com.aistudio.netgate.data.model.AdBlockReason
import com.aistudio.netgate.data.model.AdRuleSource
import com.aistudio.netgate.data.model.RuleScope
import com.aistudio.netgate.data.model.SmartProtectionProfile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.ConnectionPool
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.BufferedReader
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.ByteArrayInputStream
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.io.InputStreamReader
import java.net.URL
import java.net.URLEncoder
import java.util.Collections
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream
import javax.net.ssl.HttpsURLConnection

data class ParsedFilterRule(
    val domain: String,
    val isException: Boolean
)

data class AdRuleMatchMeta(
    val listId: String,
    val listTitle: String,
    val blockReason: AdBlockReason
)

/**
 * Typed category for a filter source. Broad lists that mix several purposes are [MIXED], and
 * sources without an explicit mapping are [UNKNOWN]. Both use the documented ADS fallback, because
 * the sources do not provide reliable per-domain tags.
 */
enum class AdListCategory(val fallbackReason: AdBlockReason) {
    ADS(AdBlockReason.ADS),
    TRACKER(AdBlockReason.TRACKER),
    TELEMETRY(AdBlockReason.TELEMETRY),
    MALWARE(AdBlockReason.MALWARE),
    PHISHING(AdBlockReason.PHISHING),
    ADULT(AdBlockReason.ADS),
    MIXED(AdBlockReason.ADS),
    UNKNOWN(AdBlockReason.ADS)
}

enum class AdAllowEvidence {
    NONE,
    NO_MATCHING_RULE,
    CUSTOM_ALLOW_RULE,
    FILTER_EXCEPTION
}

data class AdLookupResult(
    val isBlocked: Boolean,
    val matchedRuleDomain: String = "",
    val filterListTitle: String = "",
    val blockReason: AdBlockReason = AdBlockReason.NONE,
    val latencyMicros: Long = 0L,
    val provenance: AdBlockProvenance = AdBlockProvenance.UNKNOWN,
    val allowReason: String = "",
    val allowEvidence: AdAllowEvidence = AdAllowEvidence.NONE,
    val allowMatchedDomain: String = "",
    val allowRuleScope: RuleScope = RuleScope.UNKNOWN
)

data class AdEnginePerfStats(
    val totalDomains: Int = 0,
    val duplicatesRemovedCount: Int = 0,
    val compressedCacheBytes: Long = 0L,
    val avgLookupLatencyMicros: Long = 0L,
    val lastBuildDurationMs: Long = 0L,
    /** Enabled lists that were skipped because the in-memory domain budget was reached. */
    val truncatedListCount: Int = 0
)

class AdBlockMatcherSnapshot(
    val blockedDomains: Set<String>,
    val exceptionDomains: Set<String>,
    val customAllowedDomains: Set<String> = emptySet(),
    val customBlockedDomains: Map<String, String> = emptyMap(),
    val customAppAllowedDomains: Map<String, Set<String>> = emptyMap(),
    val customAppBlockedDomains: Map<String, Map<String, String>> = emptyMap(),
    val domainMeta: Map<String, AdRuleMatchMeta> = emptyMap(),
    val duplicatesRemovedCount: Int = 0,
    val buildDurationMs: Long = 0L,
    /**
     * Compact owner index for the list a domain came from. One cached [Byte] per domain instead of
     * a full [AdRuleMatchMeta] object, which used to cost ~80 extra bytes for every blocked domain
     * and got large filter sets killed by the low-memory killer.
     */
    private val ownerListIndex: Map<String, Byte> = emptyMap(),
    private val ownerListMeta: List<AdRuleMatchMeta> = emptyList(),
    /** Lists that were skipped because the in-memory domain budget was reached. */
    val truncatedListCount: Int = 0,
    /** Secondary adult-content index. It is separate from the primary AdBlock matcher. */
    val adultBlockedDomains: Set<String> = HashedDomainSet.EMPTY,
    private val adultOwnerListIndex: Map<String, Byte> = emptyMap(),
    private val adultOwnerListMeta: List<AdRuleMatchMeta> = emptyList(),
    /** Adult lists skipped because the shared memory/domain budget was reached. */
    val adultTruncatedListCount: Int = 0,
    /** True only when every selected adult list loaded completely. */
    val adultLoadComplete: Boolean = true,
    /** Compatibility alias for [adultLoadComplete]. */
    val adultComplete: Boolean = true
) {
    private val lookupCache = ConcurrentHashMap<String, AdLookupResult>(512)
    private val lookupCount = AtomicLong(0L)
    private val totalLatencyNanos = AtomicLong(0L)

    val totalBlockedCount: Int get() = blockedDomains.size

    val averageLookupMicros: Long
        get() {
            val count = lookupCount.get()
            return if (count <= 0L) 0L else (totalLatencyNanos.get() / count) / 1_000L
        }

    /**
     * Connectivity checks, payment gateways and push services stay reachable regardless of the
     * active lists. The set is a fixed handful of names, so a boundary-checked suffix compare per
     * entry replaces the parent-domain walk (one substring per label, on every request).
     */
    fun isEssentialPassthrough(domain: String): Boolean {
        val normalized = cleanQueriedDomain(domain) ?: return false
        for (essential in ESSENTIAL_PASSTHROUGH_DOMAINS) {
            if (normalized.length < essential.length) continue
            val offset = normalized.length - essential.length
            if (!normalized.regionMatches(offset, essential, 0, essential.length)) continue
            if (offset == 0 || normalized[offset - 1] == '.') return true
        }
        return false
    }

    /**
     * True when this snapshot carries owner metadata for at least one of [listIds].
     *
     * Policy-specific filtering (for example adult-content filtering) uses this to check that
     * the selected list was loaded before it tries to block. Missing evidence fails open.
     */
    fun hasListEvidence(listIds: Set<String>): Boolean {
        if (listIds.isEmpty()) return false
        if (ownerListMeta.any { it.listId in listIds }) return true
        return domainMeta.values.any { it.listId in listIds }
    }

    /**
     * Evidence check for the isolated adult-content index. A selected adult list must have loaded
     * completely; partial or failed loads fail open instead of silently truncating.
     */
    fun hasAdultListEvidence(listIds: Set<String>): Boolean {
        if (listIds.isEmpty() || !adultLoadComplete || !adultComplete || adultTruncatedListCount > 0) return false
        return adultOwnerListMeta.any { it.listId in listIds }
    }

    /**
     * Matches a domain against the secondary adult-content index only. Custom allow, exceptions,
     * and custom block rules keep their existing precedence; ordinary primary AdBlock ownership
     * is not consulted.
     */
    fun matchAdultRule(domain: String, appPackage: String? = null): AdLookupResult {
        val startNs = System.nanoTime()
        val normalized = cleanQueriedDomain(domain) ?: return AdLookupResult(isBlocked = false)
        val normalizedApp = appPackage?.trim()?.takeIf { it.isNotEmpty() }

        var candidate = normalized
        while (true) {
            val appSpecificAllowed = normalizedApp != null && customAppAllowedDomains[normalizedApp]?.contains(candidate) == true
            val globalAllowed = candidate in customAllowedDomains
            val customAllowed = globalAllowed || appSpecificAllowed
            if (customAllowed) {
                val elapsedNs = (System.nanoTime() - startNs).coerceAtLeast(1_000L)
                return AdLookupResult(
                    isBlocked = false,
                    latencyMicros = elapsedNs / 1_000L,
                    allowEvidence = AdAllowEvidence.CUSTOM_ALLOW_RULE,
                    allowMatchedDomain = candidate,
                    allowRuleScope = if (appSpecificAllowed) RuleScope.APP_SPECIFIC else RuleScope.GLOBAL
                )
            }
            if (candidate in exceptionDomains) {
                val elapsedNs = (System.nanoTime() - startNs).coerceAtLeast(1_000L)
                return AdLookupResult(
                    isBlocked = false,
                    latencyMicros = elapsedNs / 1_000L,
                    allowEvidence = AdAllowEvidence.FILTER_EXCEPTION,
                    allowMatchedDomain = candidate
                )
            }
            val appSpecificBlockedRuleId = if (normalizedApp != null) {
                customAppBlockedDomains[normalizedApp]?.get(candidate)
            } else {
                null
            }
            val globalBlockedRuleId = customBlockedDomains[candidate]
            val customBlockedRuleId = appSpecificBlockedRuleId ?: globalBlockedRuleId
            if (customBlockedRuleId != null) {
                val elapsedNs = (System.nanoTime() - startNs).coerceAtLeast(1_000L)
                return AdLookupResult(
                    isBlocked = true,
                    matchedRuleDomain = candidate,
                    filterListTitle = CUSTOM_RULE_LIST_TITLE,
                    blockReason = AdBlockReason.CUSTOM_RULE,
                    latencyMicros = elapsedNs / 1_000L,
                    provenance = AdBlockProvenance(
                        source = AdRuleSource.CUSTOM_RULE,
                        matchedRuleDomain = candidate,
                        ruleIdentifier = "$CUSTOM_RULE_ID_PREFIX$customBlockedRuleId",
                        ruleScope = if (appSpecificBlockedRuleId != null) RuleScope.APP_SPECIFIC else RuleScope.GLOBAL
                    )
                )
            }
            if (candidate in adultBlockedDomains) {
                val hashed = adultBlockedDomains as? HashedDomainSet
                val index = hashed?.ownerOf(candidate) ?: HashedDomainSet.NO_OWNER
                val meta = if (index != HashedDomainSet.NO_OWNER) {
                    adultOwnerListMeta.getOrNull(index)
                } else {
                    adultOwnerListIndex[candidate]?.toInt()?.let { adultOwnerListMeta.getOrNull(it) }
                }
                val elapsedNs = (System.nanoTime() - startNs).coerceAtLeast(1_000L)
                return AdLookupResult(
                    isBlocked = true,
                    matchedRuleDomain = candidate,
                    filterListTitle = meta?.listTitle ?: "Adult Content Filter",
                    blockReason = meta?.blockReason ?: AdBlockReason.ADS,
                    latencyMicros = elapsedNs / 1_000L,
                    provenance = AdBlockProvenance(
                        source = AdRuleSource.FILTER_LIST,
                        sourceListId = meta?.listId.orEmpty(),
                        sourceListTitle = meta?.listTitle.orEmpty(),
                        matchedRuleDomain = candidate,
                        ruleScope = RuleScope.NOT_APPLICABLE,
                        adultContent = true,
                        isAdultContent = true
                    )
                )
            }
            val dotIdx = candidate.indexOf('.')
            if (dotIdx < 0 || dotIdx == candidate.lastIndex) break
            candidate = candidate.substring(dotIdx + 1)
        }
        val elapsedNs = (System.nanoTime() - startNs).coerceAtLeast(1_000L)
        return AdLookupResult(isBlocked = false, latencyMicros = elapsedNs / 1_000L)
    }

    fun isBlockedByAdFilter(domain: String): Boolean {
        return matchBlockedRule(domain).isBlocked
    }

    fun matchBlockedRule(domain: String, appPackage: String? = null): AdLookupResult {
        val startNs = System.nanoTime()
        val normalized = cleanQueriedDomain(domain) ?: return AdLookupResult(isBlocked = false)
        val normalizedApp = appPackage?.trim()?.takeIf { it.isNotEmpty() }
        val cacheKey = if (normalizedApp == null) normalized else "$normalized|$normalizedApp"

        val cached = lookupCache[cacheKey]
        if (cached != null) {
            val elapsedNs = (System.nanoTime() - startNs).coerceAtLeast(1_000L)
            recordLatency(elapsedNs)
            return cached.copy(latencyMicros = elapsedNs / 1_000L)
        }

        val computed = findMostSpecificMatch(normalized, normalizedApp)

        val elapsedNs = (System.nanoTime() - startNs).coerceAtLeast(1_000L)
        val resultWithTiming = computed.copy(latencyMicros = elapsedNs / 1_000L)
        if (lookupCache.size >= MAX_LOOKUP_CACHE_ENTRIES) {
            lookupCache.clear()
        }
        lookupCache[cacheKey] = resultWithTiming
        recordLatency(elapsedNs)
        return resultWithTiming
    }

    private fun recordLatency(elapsedNs: Long) {
        val count = lookupCount.incrementAndGet()
        totalLatencyNanos.addAndGet(elapsedNs)
        AdBlockFilterEngine.reportLookupLatencyMicros((totalLatencyNanos.get() / count) / 1_000L)
    }

    /**
     * Walks suffixes from most specific to least specific. When a domain is both blocked and
     * excepted at the same specificity, the exception wins.
     */
    private fun findMostSpecificMatch(normalized: String, appPackage: String? = null): AdLookupResult {
        if (blockedDomains.isEmpty() && exceptionDomains.isEmpty() &&
            customAllowedDomains.isEmpty() && customBlockedDomains.isEmpty() &&
            customAppAllowedDomains.isEmpty() && customAppBlockedDomains.isEmpty()
        ) {
            return AdLookupResult(
                isBlocked = false,
                allowReason = "No matching rule",
                allowEvidence = AdAllowEvidence.NO_MATCHING_RULE
            )
        }
        var candidate = normalized
        while (true) {
            val appSpecificAllowed = appPackage != null && customAppAllowedDomains[appPackage]?.contains(candidate) == true
            val globalAllowed = candidate in customAllowedDomains
            val customAllowed = globalAllowed || appSpecificAllowed
            if (customAllowed) return AdLookupResult(
                isBlocked = false,
                allowReason = "Custom allow rule",
                allowEvidence = AdAllowEvidence.CUSTOM_ALLOW_RULE,
                allowMatchedDomain = candidate,
                allowRuleScope = if (appSpecificAllowed) RuleScope.APP_SPECIFIC else RuleScope.GLOBAL
            )
            if (candidate in exceptionDomains) return AdLookupResult(
                isBlocked = false,
                allowReason = "Filter exception",
                allowEvidence = AdAllowEvidence.FILTER_EXCEPTION,
                allowMatchedDomain = candidate
            )
            val appSpecificBlockedRuleId = if (appPackage != null) {
                customAppBlockedDomains[appPackage]?.get(candidate)
            } else {
                null
            }
            val globalBlockedRuleId = customBlockedDomains[candidate]
            val customBlockedRuleId = appSpecificBlockedRuleId ?: globalBlockedRuleId
            if (customBlockedRuleId != null) {
                return AdLookupResult(
                    isBlocked = true,
                    matchedRuleDomain = candidate,
                    filterListTitle = CUSTOM_RULE_LIST_TITLE,
                    blockReason = AdBlockReason.CUSTOM_RULE,
                    provenance = AdBlockProvenance(
                        source = AdRuleSource.CUSTOM_RULE,
                        matchedRuleDomain = candidate,
                        ruleIdentifier = "$CUSTOM_RULE_ID_PREFIX$customBlockedRuleId",
                        ruleScope = if (appSpecificBlockedRuleId != null) RuleScope.APP_SPECIFIC else RuleScope.GLOBAL
                    )
                )
            }
            if (candidate in blockedDomains) {
                val meta = resolveOwnerMeta(candidate)
                return AdLookupResult(
                    isBlocked = true,
                    matchedRuleDomain = candidate,
                    filterListTitle = meta?.listTitle ?: AdBlockFilterEngine.CORE_LIST_TITLE,
                    blockReason = meta?.blockReason ?: AdBlockReason.ADS,
                    provenance = buildProvenance(candidate, meta)
                )
            }
            val dotIdx = candidate.indexOf('.')
            if (dotIdx < 0 || dotIdx == candidate.lastIndex) break
            candidate = candidate.substring(dotIdx + 1)
        }
        return AdLookupResult(
            isBlocked = false,
            allowReason = "No matching rule",
            allowEvidence = AdAllowEvidence.NO_MATCHING_RULE
        )
    }

    /**
     * Builds rule provenance from the resolved owner metadata. A blocked domain with no owner
     * metadata stays explicitly [AdRuleSource.UNKNOWN]; the display title fallback is kept for
     * compatibility, but the rule is not claimed to be a core rule.
     */
    private fun buildProvenance(domain: String, meta: AdRuleMatchMeta?): AdBlockProvenance {
        if (meta == null) {
            return AdBlockProvenance(
                source = AdRuleSource.UNKNOWN,
                matchedRuleDomain = domain,
                ruleScope = RuleScope.NOT_APPLICABLE
            )
        }
        if (meta.listId == AdBlockFilterEngine.CORE_LIST_ID) {
            return AdBlockProvenance(
                source = AdRuleSource.BUILTIN_CORE,
                matchedRuleDomain = domain,
                ruleScope = RuleScope.NOT_APPLICABLE
            )
        }
        return AdBlockProvenance(
            source = AdRuleSource.FILTER_LIST,
            sourceListId = meta.listId,
            sourceListTitle = meta.listTitle,
            matchedRuleDomain = domain,
            ruleScope = RuleScope.NOT_APPLICABLE
        )
    }

    private fun resolveOwnerMeta(domain: String): AdRuleMatchMeta? {
        if (domainMeta.isNotEmpty()) return domainMeta[domain]
        val hashed = blockedDomains as? HashedDomainSet
        if (hashed != null) {
            val index = hashed.ownerOf(domain)
            if (index != HashedDomainSet.NO_OWNER) return ownerListMeta.getOrNull(index)
        }
        val index = ownerListIndex[domain]?.toInt() ?: return null
        return ownerListMeta.getOrNull(index)
    }

    private fun cleanQueriedDomain(raw: String): String? {
        val cleaned = raw.trim().trimEnd('.').lowercase()
        if (cleaned.isEmpty() || '.' !in cleaned) return null
        return cleaned
    }

    companion object {
        private const val MAX_LOOKUP_CACHE_ENTRIES = 4096
        private const val CUSTOM_RULE_LIST_TITLE = "Custom AdBlock Rule"
        private const val CUSTOM_RULE_ID_PREFIX = "custom_ad_rule:"
        val EMPTY = AdBlockMatcherSnapshot(emptySet(), emptySet())

        val ESSENTIAL_PASSTHROUGH_DOMAINS: Set<String> = setOf(
            // Android connectivity checks & captive portal detection
            "connectivitycheck.gstatic.com",
            "connectivitycheck.android.com",
            "clients3.google.com",
            "clients4.google.com",
            "captive.apple.com",
            "www.msftconnecttest.com",
            "detectportal.firefox.com",
            // Push notifications, OAuth, Play & carrier services
            "mtalk.google.com",
            "alt1-mtalk.google.com",
            "alt2-mtalk.google.com",
            "fcm.googleapis.com",
            "firebaseinstallations.googleapis.com",
            "android.clients.google.com",
            "play.googleapis.com",
            "accounts.google.com",
            "oauth2.googleapis.com",
            // Payment gateways, 3DS & banking authentication
            "checkout.stripe.com",
            "js.stripe.com",
            "api.stripe.com",
            "www.paypal.com",
            "api-m.paypal.com",
            "pay.google.com",
            "wallet.google.com",
            "verifiedbyvisa.com",
            "mastercard.com",
            "npci.org.in",
            // Time sync & emergency/OS CRL/OCSP
            "time.android.com",
            "time.google.com",
            "pool.ntp.org",
            "ocsp.pki.goog",
            "crl.pki.goog"
        )
    }
}

object AdBlockFilterEngine {

    internal const val CORE_LIST_ID = "builtin_core"
    internal const val CORE_LIST_TITLE = "NetGate Core Ad Shield"
    private const val AD_CACHE_DIR = "adblock"
    private const val MAX_DOMAINS_PER_LIST = 350_000

    /** Hard ceiling on domains held in RAM, scaled down on small-heap devices. */
    private const val MAX_TOTAL_DOMAINS = 450_000
    private const val MAX_TRACKED_LISTS = 120
    private const val MIN_DOMAIN_BUDGET = 120_000
    private const val LATENCY_PUBLISH_INTERVAL_MS = 2_000L
    private const val MAX_FILTER_DOWNLOAD_BYTES = 50L * 1024L * 1024L

    @Volatile
    private var lastLatencyPublishAtMs = 0L

    internal val buildLock = java.util.concurrent.locks.ReentrantLock()
    private val IPV4_LITERAL_REGEX = Regex("^\\d{1,3}(?:\\.\\d{1,3}){3}$")
    private val HOSTNAME_REGEX = Regex("^[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?(?:\\.[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?)+$")

    private val cachedMatcherRef = AtomicReference<AdBlockMatcherSnapshot?>(null)

    /** Read-only access to the currently published matcher snapshot, if one exists. */
    fun currentMatcherSnapshot(): AdBlockMatcherSnapshot? = cachedMatcherRef.get()
    private val _perfStatsFlow = MutableStateFlow(AdEnginePerfStats())
    val perfStatsFlow: StateFlow<AdEnginePerfStats> = _perfStatsFlow.asStateFlow()

    val LEGACY_REMOVED_LIST_IDS: Set<String> = setOf("hagezi_pro")

    val BALANCED_DEFAULT_LIST_IDS: Set<String> = setOf(
        "oisd_big",
        "adguard_dns",
        "hagezi_normal",
        "hagezi_tif",
        "easylist_privacy",
        "adaway_hosts",
        "urlhaus_malware",
        "oem_telemetry"
    )

    val DEFAULT_AD_FILTER_LISTS: List<AdFilterListEntity> = listOf(
        AdFilterListEntity(
            id = "oisd_big",
            title = "OISD Big",
            description = "High-coverage anti-ad & tracker list tuned for near-zero false positives.",
            sourceUrl = "https://big.oisd.nl/domainswild",
            category = "Ads & Trackers",
            isEnabled = true,
            domainCount = 0,
            lastSyncedAt = 0L
        ),
        AdFilterListEntity(
            id = "adguard_dns",
            title = "AdGuard DNS Filter",
            description = "Comprehensive mobile ad, banner, telemetry, and tracking filter in Adblock syntax.",
            sourceUrl = "https://adguardteam.github.io/AdGuardSDNSFilter/Filters/filter.txt",
            category = "Ads & Trackers",
            isEnabled = true,
            domainCount = 0,
            lastSyncedAt = 0L
        ),
        AdFilterListEntity(
            id = "hagezi_normal",
            title = "HaGeZi Multi NORMAL",
            description = "Balanced multi-source filter against ads, affiliate links, tracking & telemetry.",
            sourceUrl = "https://cdn.jsdelivr.net/gh/hagezi/dns-blocklists@latest/adblock/multi.txt",
            category = "Ads & Trackers",
            isEnabled = true,
            domainCount = 0,
            lastSyncedAt = 0L
        ),
        AdFilterListEntity(
            id = "hagezi_tif",
            title = "HaGeZi Threat Intelligence",
            description = "Blocks malware, phishing, scam links, crypto drainers, spyware & C2 infrastructure.",
            sourceUrl = "https://cdn.jsdelivr.net/gh/hagezi/dns-blocklists@latest/adblock/tif.txt",
            category = "Malware & Threat",
            isEnabled = true,
            domainCount = 0,
            lastSyncedAt = 0L
        ),
        AdFilterListEntity(
            id = "easylist_privacy",
            title = "EasyPrivacy",
            description = "Blocks invasive behavioral analytics, ad pixels, and cross-site trackers.",
            sourceUrl = "https://v.firebog.net/hosts/Easyprivacy.txt",
            category = "Trackers",
            isEnabled = true,
            domainCount = 0,
            lastSyncedAt = 0L
        ),
        AdFilterListEntity(
            id = "adaway_hosts",
            title = "AdAway Mobile Ads",
            description = "Targets in-app mobile ad SDK banners, video interstitials, and SDK beacons.",
            sourceUrl = "https://adaway.org/hosts.txt",
            category = "Mobile Ads",
            isEnabled = true,
            domainCount = 0,
            lastSyncedAt = 0L
        ),
        AdFilterListEntity(
            id = "urlhaus_malware",
            title = "URLHaus Malware",
            description = "Abuse.ch curated threat feed blocking active malware distribution domains.",
            sourceUrl = "https://malware-filter.gitlab.io/urlhaus-filter/urlhaus-filter-hosts-online.txt",
            category = "Malware",
            isEnabled = true,
            domainCount = 0,
            lastSyncedAt = 0L
        ),
        AdFilterListEntity(
            id = "oem_telemetry",
            title = "OEM & Device Telemetry",
            description = "Blocks vendor diagnostics, Android SDK metrics, and background device telemetry.",
            sourceUrl = "https://raw.githubusercontent.com/Perflyst/PiHoleBlocklist/master/android-tracking.txt",
            category = "Telemetry",
            isEnabled = true,
            domainCount = 0,
            lastSyncedAt = 0L
        ),
        AdFilterListEntity(
            id = "stevenblack",
            title = "StevenBlack Unified Hosts",
            description = "Consolidates adware, malvertising, and tracking hosts across major curated lists.",
            sourceUrl = "https://raw.githubusercontent.com/StevenBlack/hosts/master/hosts",
            category = "Ads & Malware",
            isEnabled = false,
            domainCount = 0,
            lastSyncedAt = 0L
        ),
        AdFilterListEntity(
            id = "peter_lowe",
            title = "Peter Lowe's Ad & Tracking Servers",
            description = "Lightweight, zero-bloat list targeting major ad networks and analytics beacons.",
            sourceUrl = "https://pgl.yoyo.org/adservers/serverlist.php?hostformat=hosts&showintro=0&mimetype=plaintext",
            category = "Trackers",
            isEnabled = false,
            domainCount = 0,
            lastSyncedAt = 0L
        ),
        AdFilterListEntity(
            id = "phishing_army",
            title = "Phishing Army",
            description = "Curated real-time feed of verified phishing & credential-harvesting domains.",
            sourceUrl = "https://phishing.army/download/phishing_army_blocklist.txt",
            category = "Phishing",
            isEnabled = false,
            domainCount = 0,
            lastSyncedAt = 0L
        ),
        AdFilterListEntity(
            id = "openphish",
            title = "OpenPhish",
            description = "Live phishing URL feed automatically extracted into blocked threat hostnames.",
            sourceUrl = "https://openphish.com/feed.txt",
            category = "Phishing",
            isEnabled = false,
            domainCount = 0,
            lastSyncedAt = 0L
        ),
        AdFilterListEntity(
            id = "hagezi_badware",
            title = "HaGeZi Badware Hoster",
            description = "Blocks abusive hosting providers & compromised free hosts serving payloads.",
            sourceUrl = "https://cdn.jsdelivr.net/gh/hagezi/dns-blocklists@latest/adblock/hoster.txt",
            category = "Malware",
            isEnabled = false,
            domainCount = 0,
            lastSyncedAt = 0L
        ),
        AdFilterListEntity(
            id = "hagezi_dyndns",
            title = "HaGeZi Dynamic DNS",
            description = "Blocks abused dynamic DNS subdomains frequently used for phishing & RATs.",
            sourceUrl = "https://cdn.jsdelivr.net/gh/hagezi/dns-blocklists@latest/adblock/dyndns.txt",
            category = "Malware & Threat",
            isEnabled = false,
            domainCount = 0,
            lastSyncedAt = 0L
        ),
        AdFilterListEntity(
            id = "notrack_tracker",
            title = "NoTrack Tracker Blocklist",
            description = "Dedicated tracker list stopping cross-site profiling & telemetry beacons.",
            sourceUrl = "https://gitlab.com/quidsup/notrack-blocklists/raw/master/notrack-blocklist.txt",
            category = "Trackers",
            isEnabled = false,
            domainCount = 0,
            lastSyncedAt = 0L
        ),
        AdFilterListEntity(
            id = "windows_spy_blocker",
            title = "WindowsSpyBlocker",
            description = "Blocks Microsoft Windows diagnostic, telemetry, and tracking endpoints.",
            sourceUrl = "https://raw.githubusercontent.com/crazy-max/WindowsSpyBlocker/master/data/hosts/spy.txt",
            category = "Telemetry",
            isEnabled = false,
            domainCount = 0,
            lastSyncedAt = 0L
        ),
        AdFilterListEntity(
            id = "samsung_telemetry",
            title = "Samsung Telemetry Blocklist",
            description = "HaGeZi native shield blocking Samsung smart-device telemetry & ad beacons.",
            sourceUrl = "https://cdn.jsdelivr.net/gh/hagezi/dns-blocklists@latest/adblock/native.samsung.txt",
            category = "Telemetry",
            isEnabled = false,
            domainCount = 0,
            lastSyncedAt = 0L
        ),
        AdFilterListEntity(
            id = "xiaomi_telemetry",
            title = "Xiaomi Telemetry Blocklist",
            description = "HaGeZi native shield blocking Xiaomi MIUI telemetry & system analytics.",
            sourceUrl = "https://cdn.jsdelivr.net/gh/hagezi/dns-blocklists@latest/adblock/native.xiaomi.txt",
            category = "Telemetry",
            isEnabled = false,
            domainCount = 0,
            lastSyncedAt = 0L
        ),
        AdFilterListEntity(
            id = "huawei_telemetry",
            title = "Huawei Telemetry Blocklist",
            description = "HaGeZi native shield blocking Huawei device analytics & background reporting.",
            sourceUrl = "https://cdn.jsdelivr.net/gh/hagezi/dns-blocklists@latest/adblock/native.huawei.txt",
            category = "Telemetry",
            isEnabled = false,
            domainCount = 0,
            lastSyncedAt = 0L
        ),
        AdFilterListEntity(
            id = "firebog_advertising",
            title = "Firebog Advertising",
            description = "Firebog ticked advertising list filtering web & in-app display ads.",
            sourceUrl = "https://v.firebog.net/hosts/Easylist.txt",
            category = "Ads",
            isEnabled = false,
            domainCount = 0,
            lastSyncedAt = 0L
        ),
        AdFilterListEntity(
            id = "firebog_tracking",
            title = "Firebog Tracking & Telemetry",
            description = "Firebog ticked tracking list covering analytics & behavioral scripts.",
            sourceUrl = "https://v.firebog.net/hosts/static/w3kbl.txt",
            category = "Trackers",
            isEnabled = false,
            domainCount = 0,
            lastSyncedAt = 0L
        ),
        AdFilterListEntity(
            id = "netapi_adult_strict",
            title = "NetAPI Adult Strict",
            description = "Strict adult-content domain list from NetAPI; disabled by default and used only for Family Protection adult filtering. Attribution required: CC BY 4.0, https://netapi.com/list-of-adult-websites/",
            sourceUrl = "https://netapi.com/api2/netapi-adult-strict-adblock.txt",
            category = "Adult",
            isEnabled = false,
            domainCount = 0,
            lastSyncedAt = 0L
        )
    )

    /**
     * Explicit category for every default filter source. Broad sources that mix ads, trackers,
     * telemetry and threats are [AdListCategory.MIXED] and keep the ADS fallback. Their upstream
     * feeds do not carry reliable per-domain categories.
     */
    val LIST_CATEGORY_BY_ID: Map<String, AdListCategory> = mapOf(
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

    /** Typed category for a filter source id. Unknown ids stay [AdListCategory.UNKNOWN]. */
    fun listCategoryFor(listId: String): AdListCategory =
        LIST_CATEGORY_BY_ID[listId] ?: AdListCategory.UNKNOWN

    /**
     * Ad reason for a filter source. The mapping is keyed only by list id; the free-text catalog
     * `category` string is not parsed. Unknown ids and mixed lists use the ADS fallback.
     */
    @Suppress("UNUSED_PARAMETER")
    fun blockReasonForList(listId: String, category: String = ""): AdBlockReason =
        listCategoryFor(listId).fallbackReason

    fun enabledListIdsForProfile(
        profile: SmartProtectionProfile,
        availableListIds: Collection<String>
    ): Set<String> {
        val availableSet = availableListIds.toSet()
        return when (profile) {
            SmartProtectionProfile.BALANCED -> BALANCED_DEFAULT_LIST_IDS intersect availableSet
            SmartProtectionProfile.MAXIMUM_PROTECTION -> availableSet
            SmartProtectionProfile.PRIVACY_FOCUSED -> setOf(
                "oisd_big",
                "adguard_dns",
                "hagezi_normal",
                "stevenblack",
                "easylist_privacy",
                "peter_lowe",
                "notrack_tracker",
                "windows_spy_blocker",
                "oem_telemetry",
                "samsung_telemetry",
                "xiaomi_telemetry",
                "huawei_telemetry",
                "firebog_tracking"
            ) intersect availableSet
            SmartProtectionProfile.FAMILY_SAFE -> (BALANCED_DEFAULT_LIST_IDS + setOf(
                "phishing_army",
                "openphish"
            )) intersect availableSet
            SmartProtectionProfile.GAMING_MODE -> setOf(
                "oisd_big",
                "adaway_hosts",
                "hagezi_tif",
                "urlhaus_malware"
            ) intersect availableSet
        }
    }

    /**
     * Publishes the rolling lookup latency at most every [LATENCY_PUBLISH_INTERVAL_MS].
     *
     * This used to publish on every single DNS lookup. The UI collects [perfStatsFlow], so a busy
     * tunnel produced hundreds of state emissions per second and recomposed the whole dashboard,
     * which made the app crawl while the filter was working.
     */
    internal fun reportLookupLatencyMicros(avgMicros: Long) {
        val now = System.currentTimeMillis()
        if (now - lastLatencyPublishAtMs < LATENCY_PUBLISH_INTERVAL_MS) return
        lastLatencyPublishAtMs = now
        val current = _perfStatsFlow.value
        if (current.avgLookupLatencyMicros != avgMicros) {
            _perfStatsFlow.value = current.copy(avgLookupLatencyMicros = avgMicros)
        }
    }

    val BUILTIN_AD_CORE_DOMAINS: Set<String> = setOf(
        // Major ad networks & SSPs
        "doubleclick.net",
        "adservice.google.com",
        "pagead2.googlesyndication.com",
        "googleadservices.com",
        "tpc.googlesyndication.com",
        "ads.google.com",
        "afs.googlesyndication.com",
        "admob.com",
        "app-measurement.com",
        "ads.yahoo.com",
        "advertising.com",
        "adnxs.com",
        "adsrvr.org",
        "adform.net",
        "adroll.com",
        "adcolony.com",
        "applovin.com",
        "applvn.com",
        "vungle.com",
        "unityads.unity3d.com",
        "ironsrc.com",
        "inmobi.com",
        "chartboost.com",
        "mopub.com",
        "pubmatic.com",
        "rubiconproject.com",
        "openx.net",
        "criteo.com",
        "criteo.net",
        "taboola.com",
        "outbrain.com",
        "revcontent.com",
        "mgid.com",
        "smartadserver.com",
        "casalemedia.com",
        "indexww.com",
        "bidswitch.net",
        "spotxchange.com",
        "fyber.com",
        "smaato.net",
        "tapjoy.com",
        "startappservice.com",
        "pangle.io",
        "byteoversea.com",
        "pangolin-dsp-toutiao.com",
        "liftoff.io",
        "kargo.com",
        "sharethrough.com",
        "triplelift.com",
        "33across.com",
        "undertone.com",
        "yieldmo.com",
        "mediavine.com",
        "raptive.com",
        "cafemedia.com",
        "ezoic.net",
        "buysellads.com",
        "carbonads.net",
        // Mobile & web analytics / telemetry / attribution SDKs
        "google-analytics.com",
        "ssl.google-analytics.com",
        "analytics.google.com",
        "firebase-settings.crashlytics.com",
        "crashlyticsreports-pa.googleapis.com",
        "adjust.com",
        "app.adjust.com",
        "appsflyer.com",
        "launches.appsflyer.com",
        "branch.io",
        "api2.branch.io",
        "kochava.com",
        "singular.net",
        "mixpanel.com",
        "api.mixpanel.com",
        "amplitude.com",
        "api.amplitude.com",
        "segment.io",
        "api.segment.io",
        "segment.com",
        "cdn.segment.com",
        "flurry.com",
        "data.flurry.com",
        "bugsnag.com",
        "sentry.io",
        "hotjar.com",
        "script.hotjar.com",
        "fullstory.com",
        "mouseflow.com",
        "crazyegg.com",
        "clarity.ms",
        "heap.io",
        "heapanalytics.com",
        "kissmetrics.com",
        "optimizely.com",
        "quantserve.com",
        "scorecardresearch.com",
        "comscore.com",
        "omtrdc.net",
        "2o7.net",
        "demdex.net",
        "bluekai.com",
        "krxd.net",
        "exelator.com",
        "eyeota.net",
        "lotame.com",
        "crwdcntrl.net",
        "rlcdn.com",
        "adsafeprotected.com",
        "moatads.com",
        "doubleverify.com",
        "imrworldwide.com",
        "chartbeat.com",
        "parsely.com",
        "newrelic.com",
        "bam.nr-data.net",
        "datadoghq.com",
        // Social & platform ad trackers
        "an.facebook.com",
        "pixel.facebook.com",
        "graph.facebook.com",
        "ads.twitter.com",
        "analytics.twitter.com",
        "ads-api.twitter.com",
        "ads.linkedin.com",
        "px.ads.linkedin.com",
        "analytics.tiktok.com",
        "ads.tiktok.com",
        "log-va.tiktokv.com",
        "ads.pinterest.com",
        "trk.pinterest.com",
        "sc-analytics.snapchat.com",
        "tr.snapchat.com",
        "events.reddit.com",
        "alb.reddit.com",
        // OEM & OS telemetry / ad SDKs
        "ads.samsung.com",
        "samsungads.com",
        "smetrics.samsung.com",
        "nmetrics.samsung.com",
        // HeyTap/OPPO app-store configuration and ad telemetry (seen from com.oplus.bds)
        // Narrow host from the analytics fixture; do not block the whole heytapdl.com parent.
        "mdp-appconf-sg.heytapdl.com",
        "data.mistat.xiaomi.com",
        "ad.xiaomi.com",
        "sdkconfig.ad.xiaomi.com",
        "tracking.miui.com",
        "metrics.icloud.com",
        "iadsdk.apple.com",
        "metrics.mzstatic.com",
        "telemetry.microsoft.com",
        "vortex.data.microsoft.com",
        "settings-win.data.microsoft.com",
        "watson.telemetry.microsoft.com",
        "aax-us-east.amazon-adsystem.com",
        "z-na.amazon-adsystem.com",
        "amazon-adsystem.com",
        "mads.amazon.com",
        "adtago.s3.amazonaws.com",
        // Adblock telemetry/popups
        "popads.net",
        "popcash.net",
        "propellerads.com",
        "exoclick.com",
        "juicyads.com",
        "trafficjunky.net",
        "adsterra.com",
        "hilltopads.net",
        "clickadu.com",
        "monetag.com"
    )

    /**
     * Explicit, auditable classification for every domain in [BUILTIN_AD_CORE_DOMAINS].
     * No substring heuristics are used. A domain not listed here is treated as ADS fallback, and
     * a test enforces that the table covers the full core shield exactly.
     */
    internal val CORE_DOMAIN_REASONS: Map<String, AdBlockReason> = mapOf(
        // Major ad networks & SSPs
        "doubleclick.net" to AdBlockReason.ADS,
        "adservice.google.com" to AdBlockReason.ADS,
        "pagead2.googlesyndication.com" to AdBlockReason.ADS,
        "googleadservices.com" to AdBlockReason.ADS,
        "tpc.googlesyndication.com" to AdBlockReason.ADS,
        "ads.google.com" to AdBlockReason.ADS,
        "afs.googlesyndication.com" to AdBlockReason.ADS,
        "admob.com" to AdBlockReason.ADS,
        "app-measurement.com" to AdBlockReason.TRACKER,
        "ads.yahoo.com" to AdBlockReason.ADS,
        "advertising.com" to AdBlockReason.ADS,
        "adnxs.com" to AdBlockReason.ADS,
        "adsrvr.org" to AdBlockReason.ADS,
        "adform.net" to AdBlockReason.ADS,
        "adroll.com" to AdBlockReason.ADS,
        "adcolony.com" to AdBlockReason.ADS,
        "applovin.com" to AdBlockReason.ADS,
        "applvn.com" to AdBlockReason.ADS,
        "vungle.com" to AdBlockReason.ADS,
        "unityads.unity3d.com" to AdBlockReason.ADS,
        "ironsrc.com" to AdBlockReason.ADS,
        "inmobi.com" to AdBlockReason.ADS,
        "chartboost.com" to AdBlockReason.ADS,
        "mopub.com" to AdBlockReason.ADS,
        "pubmatic.com" to AdBlockReason.ADS,
        "rubiconproject.com" to AdBlockReason.ADS,
        "openx.net" to AdBlockReason.ADS,
        "criteo.com" to AdBlockReason.ADS,
        "criteo.net" to AdBlockReason.ADS,
        "taboola.com" to AdBlockReason.ADS,
        "outbrain.com" to AdBlockReason.ADS,
        "revcontent.com" to AdBlockReason.ADS,
        "mgid.com" to AdBlockReason.ADS,
        "smartadserver.com" to AdBlockReason.ADS,
        "casalemedia.com" to AdBlockReason.ADS,
        "indexww.com" to AdBlockReason.ADS,
        "bidswitch.net" to AdBlockReason.ADS,
        "spotxchange.com" to AdBlockReason.ADS,
        "fyber.com" to AdBlockReason.ADS,
        "smaato.net" to AdBlockReason.ADS,
        "tapjoy.com" to AdBlockReason.ADS,
        "startappservice.com" to AdBlockReason.ADS,
        "pangle.io" to AdBlockReason.ADS,
        "byteoversea.com" to AdBlockReason.ADS,
        "pangolin-dsp-toutiao.com" to AdBlockReason.ADS,
        "liftoff.io" to AdBlockReason.ADS,
        "kargo.com" to AdBlockReason.ADS,
        "sharethrough.com" to AdBlockReason.ADS,
        "triplelift.com" to AdBlockReason.ADS,
        "33across.com" to AdBlockReason.ADS,
        "undertone.com" to AdBlockReason.ADS,
        "yieldmo.com" to AdBlockReason.ADS,
        "mediavine.com" to AdBlockReason.ADS,
        "raptive.com" to AdBlockReason.ADS,
        "cafemedia.com" to AdBlockReason.ADS,
        "ezoic.net" to AdBlockReason.ADS,
        "buysellads.com" to AdBlockReason.ADS,
        "carbonads.net" to AdBlockReason.ADS,
        // Mobile & web analytics / telemetry / attribution SDKs
        "google-analytics.com" to AdBlockReason.TRACKER,
        "ssl.google-analytics.com" to AdBlockReason.TRACKER,
        "analytics.google.com" to AdBlockReason.TRACKER,
        "firebase-settings.crashlytics.com" to AdBlockReason.TELEMETRY,
        "crashlyticsreports-pa.googleapis.com" to AdBlockReason.TELEMETRY,
        "adjust.com" to AdBlockReason.TRACKER,
        "app.adjust.com" to AdBlockReason.TRACKER,
        "appsflyer.com" to AdBlockReason.TRACKER,
        "launches.appsflyer.com" to AdBlockReason.TRACKER,
        "branch.io" to AdBlockReason.TRACKER,
        "api2.branch.io" to AdBlockReason.TRACKER,
        "kochava.com" to AdBlockReason.TRACKER,
        "singular.net" to AdBlockReason.TRACKER,
        "mixpanel.com" to AdBlockReason.TRACKER,
        "api.mixpanel.com" to AdBlockReason.TRACKER,
        "amplitude.com" to AdBlockReason.TRACKER,
        "api.amplitude.com" to AdBlockReason.TRACKER,
        "segment.io" to AdBlockReason.TRACKER,
        "api.segment.io" to AdBlockReason.TRACKER,
        "segment.com" to AdBlockReason.TRACKER,
        "cdn.segment.com" to AdBlockReason.TRACKER,
        "flurry.com" to AdBlockReason.TRACKER,
        "data.flurry.com" to AdBlockReason.TRACKER,
        "bugsnag.com" to AdBlockReason.TELEMETRY,
        "sentry.io" to AdBlockReason.TELEMETRY,
        "hotjar.com" to AdBlockReason.TRACKER,
        "script.hotjar.com" to AdBlockReason.TRACKER,
        "fullstory.com" to AdBlockReason.TRACKER,
        "mouseflow.com" to AdBlockReason.TRACKER,
        "crazyegg.com" to AdBlockReason.TRACKER,
        "clarity.ms" to AdBlockReason.TRACKER,
        "heap.io" to AdBlockReason.TRACKER,
        "heapanalytics.com" to AdBlockReason.TRACKER,
        "kissmetrics.com" to AdBlockReason.TRACKER,
        "optimizely.com" to AdBlockReason.TRACKER,
        "quantserve.com" to AdBlockReason.TRACKER,
        "scorecardresearch.com" to AdBlockReason.TRACKER,
        "comscore.com" to AdBlockReason.TRACKER,
        "omtrdc.net" to AdBlockReason.TRACKER,
        "2o7.net" to AdBlockReason.TRACKER,
        "demdex.net" to AdBlockReason.TRACKER,
        "bluekai.com" to AdBlockReason.TRACKER,
        "krxd.net" to AdBlockReason.TRACKER,
        "exelator.com" to AdBlockReason.TRACKER,
        "eyeota.net" to AdBlockReason.TRACKER,
        "lotame.com" to AdBlockReason.TRACKER,
        "crwdcntrl.net" to AdBlockReason.TRACKER,
        "rlcdn.com" to AdBlockReason.TRACKER,
        "adsafeprotected.com" to AdBlockReason.ADS,
        "moatads.com" to AdBlockReason.ADS,
        "doubleverify.com" to AdBlockReason.ADS,
        "imrworldwide.com" to AdBlockReason.ADS,
        "chartbeat.com" to AdBlockReason.TRACKER,
        "parsely.com" to AdBlockReason.TRACKER,
        "newrelic.com" to AdBlockReason.TELEMETRY,
        "bam.nr-data.net" to AdBlockReason.TELEMETRY,
        "datadoghq.com" to AdBlockReason.TELEMETRY,
        // Social & platform ad trackers
        "an.facebook.com" to AdBlockReason.TRACKER,
        "pixel.facebook.com" to AdBlockReason.TRACKER,
        "graph.facebook.com" to AdBlockReason.TRACKER,
        "ads.twitter.com" to AdBlockReason.ADS,
        "analytics.twitter.com" to AdBlockReason.TRACKER,
        "ads-api.twitter.com" to AdBlockReason.ADS,
        "ads.linkedin.com" to AdBlockReason.ADS,
        "px.ads.linkedin.com" to AdBlockReason.TRACKER,
        "analytics.tiktok.com" to AdBlockReason.TRACKER,
        "ads.tiktok.com" to AdBlockReason.ADS,
        "log-va.tiktokv.com" to AdBlockReason.TRACKER,
        "ads.pinterest.com" to AdBlockReason.ADS,
        "trk.pinterest.com" to AdBlockReason.TRACKER,
        "sc-analytics.snapchat.com" to AdBlockReason.TRACKER,
        "tr.snapchat.com" to AdBlockReason.TRACKER,
        "events.reddit.com" to AdBlockReason.TRACKER,
        "alb.reddit.com" to AdBlockReason.TRACKER,
        // OEM & OS telemetry / ad SDKs
        "ads.samsung.com" to AdBlockReason.ADS,
        "samsungads.com" to AdBlockReason.ADS,
        "smetrics.samsung.com" to AdBlockReason.TELEMETRY,
        "nmetrics.samsung.com" to AdBlockReason.TELEMETRY,
        "mdp-appconf-sg.heytapdl.com" to AdBlockReason.ADS,
        "data.mistat.xiaomi.com" to AdBlockReason.TELEMETRY,
        "ad.xiaomi.com" to AdBlockReason.ADS,
        "sdkconfig.ad.xiaomi.com" to AdBlockReason.ADS,
        "tracking.miui.com" to AdBlockReason.TELEMETRY,
        "metrics.icloud.com" to AdBlockReason.TELEMETRY,
        "iadsdk.apple.com" to AdBlockReason.ADS,
        "metrics.mzstatic.com" to AdBlockReason.TELEMETRY,
        "telemetry.microsoft.com" to AdBlockReason.TELEMETRY,
        "vortex.data.microsoft.com" to AdBlockReason.TELEMETRY,
        "settings-win.data.microsoft.com" to AdBlockReason.TELEMETRY,
        "watson.telemetry.microsoft.com" to AdBlockReason.TELEMETRY,
        "aax-us-east.amazon-adsystem.com" to AdBlockReason.ADS,
        "z-na.amazon-adsystem.com" to AdBlockReason.ADS,
        "amazon-adsystem.com" to AdBlockReason.ADS,
        "mads.amazon.com" to AdBlockReason.ADS,
        "adtago.s3.amazonaws.com" to AdBlockReason.ADS,
        // Adblock telemetry/popups
        "popads.net" to AdBlockReason.ADS,
        "popcash.net" to AdBlockReason.ADS,
        "propellerads.com" to AdBlockReason.ADS,
        "exoclick.com" to AdBlockReason.ADS,
        "juicyads.com" to AdBlockReason.ADS,
        "trafficjunky.net" to AdBlockReason.ADS,
        "adsterra.com" to AdBlockReason.ADS,
        "hilltopads.net" to AdBlockReason.ADS,
        "clickadu.com" to AdBlockReason.ADS,
        "monetag.com" to AdBlockReason.ADS
    )

    private val LOCAL_HOST_ENTRIES = setOf(
        "localhost",
        "localhost.localdomain",
        "local",
        "broadcasthost",
        "ip6-localhost",
        "ip6-loopback",
        "ip6-localnet",
        "ip6-mcastprefix",
        "ip6-allnodes",
        "ip6-allrouters",
        "ip6-allhosts",
        "0.0.0.0"
    )

    data class AdFilterParseMetrics(
        val acceptedRuleCount: Int = 0,
        val duplicateRuleCount: Int = 0,
        val unsupportedRuleCount: Int = 0,
        val malformedRuleCount: Int = 0,
        val uniqueDomainCount: Int = 0
    )

    data class AdFilterParseResult(
        val rules: List<ParsedFilterRule>,
        val metrics: AdFilterParseMetrics
    )

    data class AdFilterLineParseResult(
        val rules: List<ParsedFilterRule>,
        val acceptedCount: Int = 0,
        val unsupportedCount: Int = 0,
        val malformedCount: Int = 0
    )

    fun parseFilterLine(rawLine: String): ParsedFilterRule? = parseFilterRules(rawLine).firstOrNull()

    /**
     * Parses a filter line into every valid rule it contains. Hosts-file lines can list more
     * than one hostname after the IP address, and each valid hostname becomes its own rule.
     */
    fun parseFilterRules(rawLine: String): List<ParsedFilterRule> =
        parseFilterRulesDetailed(rawLine).rules

    /**
     * Parses one filter line and reports accepted, unsupported and malformed counts. Cosmetic
     * rules are counted as unsupported so they stay distinct from malformed input.
     */
    fun parseFilterRulesDetailed(rawLine: String): AdFilterLineParseResult {
        var line = rawLine.trim()
        if (line.isEmpty()) return AdFilterLineParseResult(emptyList())
        if (line.startsWith("#") || line.startsWith("!") || line.startsWith("[")) return AdFilterLineParseResult(emptyList())
        // Cosmetic/HTML rules are unsupported syntax, not malformed input.
        if ("##" in line || "#@#" in line || "#?#" in line || "$$" in line) {
            return AdFilterLineParseResult(emptyList(), unsupportedCount = 1)
        }

        // Strip inline comments
        val hashCommentIdx = line.indexOf(" #")
        if (hashCommentIdx >= 0) {
            line = line.substring(0, hashCommentIdx).trim()
        }
        if (line.isEmpty()) return AdFilterLineParseResult(emptyList())

        var isException = false
        if (line.startsWith("@@")) {
            isException = true
            line = line.removePrefix("@@").trim()
        }

        // Adblock syntax: ||example.com^ or ||example.com^$important
        if (line.startsWith("||")) {
            line = line.removePrefix("||")
            val caretIdx = line.indexOf('^')
            if (caretIdx >= 0) {
                val modifier = line.substring(caretIdx + 1)
                // Path-specific rules are unsupported syntax.
                if (modifier.isNotEmpty() && !modifier.startsWith("$")) {
                    return AdFilterLineParseResult(emptyList(), unsupportedCount = 1)
                }
                line = line.substring(0, caretIdx)
            } else {
                val dollarIdx = line.indexOf('$')
                if (dollarIdx >= 0) {
                    line = line.substring(0, dollarIdx)
                }
            }
            if ('/' in line || '*' in line) {
                return AdFilterLineParseResult(emptyList(), unsupportedCount = 1)
            }
            val domain = validateNormalizedDomain(line)
            if (domain == null) {
                return AdFilterLineParseResult(emptyList(), malformedCount = 1)
            }
            return AdFilterLineParseResult(listOf(ParsedFilterRule(domain = domain, isException = isException)), acceptedCount = 1)
        }

        // Wildcard domains format (e.g. OISD domainswild "*.doubleclick.net")
        if (line.startsWith("*.")) {
            val domain = validateNormalizedDomain(line.removePrefix("*."))
            if (domain == null) {
                return AdFilterLineParseResult(emptyList(), malformedCount = 1)
            }
            return AdFilterLineParseResult(listOf(ParsedFilterRule(domain = domain, isException = isException)), acceptedCount = 1)
        }

        // Full URL feeds (e.g. OpenPhish feed lines "https://bad.site/login")
        if (line.startsWith("http://", ignoreCase = true) || line.startsWith("https://", ignoreCase = true)) {
            val host = runCatching { URL(line).host }.getOrNull().orEmpty()
            val domain = validateNormalizedDomain(host)
            if (domain == null) {
                return AdFilterLineParseResult(emptyList(), malformedCount = 1)
            }
            return AdFilterLineParseResult(listOf(ParsedFilterRule(domain = domain, isException = isException)), acceptedCount = 1)
        }

        // Standard hosts file format: "0.0.0.0 example.com" or "127.0.0.1 example.com"
        val parts = line.split(Regex("\\s+"))
        if (parts.size >= 2 && (
                parts[0] == "0.0.0.0" ||
                    parts[0] == "127.0.0.1" ||
                    parts[0] == "::" ||
                    parts[0] == "::0" ||
                    parts[0] == "::1"
                )
        ) {
            val rules = ArrayList<ParsedFilterRule>(parts.size - 1)
            var accepted = 0
            var malformed = 0
            for (index in 1 until parts.size) {
                val domain = validateNormalizedDomain(parts[index].removePrefix("*."))
                if (domain == null) {
                    malformed++
                    continue
                }
                rules.add(ParsedFilterRule(domain = domain, isException = isException))
                accepted++
            }
            return AdFilterLineParseResult(rules, acceptedCount = accepted, malformedCount = malformed)
        }
        if (parts.size == 1) {
            val domain = validateNormalizedDomain(parts[0].removePrefix("*."))
            if (domain == null) {
                return AdFilterLineParseResult(emptyList(), malformedCount = 1)
            }
            return AdFilterLineParseResult(listOf(ParsedFilterRule(domain = domain, isException = isException)), acceptedCount = 1)
        }
        return AdFilterLineParseResult(emptyList(), malformedCount = 1)
    }

    /** Parses multiple filter lines and aggregates parser metrics, including duplicates. */
    fun parseFilterList(lines: Iterable<String>): AdFilterParseResult {
        var accepted = 0
        var unsupported = 0
        var malformed = 0
        val seenDomains = LinkedHashSet<String>()
        var duplicates = 0
        val rules = ArrayList<ParsedFilterRule>()
        for (rawLine in lines) {
            val lineResult = parseFilterRulesDetailed(rawLine)
            accepted += lineResult.acceptedCount
            unsupported += lineResult.unsupportedCount
            malformed += lineResult.malformedCount
            for (rule in lineResult.rules) {
                if (!seenDomains.add(rule.domain)) {
                    duplicates++
                }
                rules.add(rule)
            }
        }
        return AdFilterParseResult(
            rules = rules,
            metrics = AdFilterParseMetrics(
                acceptedRuleCount = accepted,
                duplicateRuleCount = duplicates,
                unsupportedRuleCount = unsupported,
                malformedRuleCount = malformed,
                uniqueDomainCount = seenDomains.size
            )
        )
    }

    private fun validateNormalizedDomain(raw: String): String? {
        val cleaned = raw.trim().trimEnd('.').lowercase()
        if (cleaned.length !in 3..253) return null
        if (cleaned in LOCAL_HOST_ENTRIES) return null
        if (IPV4_LITERAL_REGEX.matches(cleaned)) return null
        if (!HOSTNAME_REGEX.matches(cleaned)) return null
        return cleaned
    }

    private fun adCacheDir(context: Context): File {
        val dir = File(context.filesDir, AD_CACHE_DIR)
        if (!dir.exists()) {
            dir.mkdirs()
        }
        return dir
    }

    fun getCacheFile(context: Context, listId: String): File {
        return File(adCacheDir(context), "$listId.hosts.gz")
    }

    fun getLegacyCacheFile(context: Context, listId: String): File {
        return File(adCacheDir(context), "$listId.hosts")
    }

    fun getCacheHashFile(context: Context, listId: String): File {
        return File(adCacheDir(context), "$listId.hosts.gz.sha256")
    }

    fun getValidatorMetadataFile(context: Context, listId: String): File {
        return File(adCacheDir(context), "$listId.hosts.gz.meta")
    }

    internal data class ValidatorMetadata(
        val etag: String?,
        val lastModified: String?,
        val cacheSha256: String
    )

    internal fun readValidatorMetadata(context: Context, listId: String): ValidatorMetadata? {
        val file = getValidatorMetadataFile(context, listId)
        if (!file.exists() || !file.canRead()) return null
        return runCatching {
            val props = java.util.Properties()
            file.inputStream().use { props.load(it) }
            val sha = props.getProperty("sha256")?.trim().orEmpty()
            if (sha.length != 64 || sha.any { it !in "0123456789abcdefABCDEF" }) return null
            val etag = props.getProperty("etag")?.trim()?.takeIf { it.isNotEmpty() }
            val lastModified = props.getProperty("lastModified")?.trim()?.takeIf { it.isNotEmpty() }
            if (etag == null && lastModified == null) return null
            ValidatorMetadata(etag, lastModified, sha.lowercase(java.util.Locale.ROOT))
        }.getOrNull()
    }

    internal fun writeValidatorMetadata(
        context: Context,
        listId: String,
        etag: String?,
        lastModified: String?,
        cacheFile: File
    ) {
        val metaFile = getValidatorMetadataFile(context, listId)
        val tempFile = File(metaFile.parentFile, "${metaFile.name}.tmp")
        try {
            if (!cacheFile.exists() || !cacheFile.canRead()) {
                deleteValidatorMetadata(context, listId)
                return
            }
            val sha = sha256File(cacheFile)
            val props = java.util.Properties()
            if (!etag.isNullOrBlank()) props.setProperty("etag", etag.trim())
            if (!lastModified.isNullOrBlank()) props.setProperty("lastModified", lastModified.trim())
            props.setProperty("sha256", sha)
            tempFile.outputStream().use { props.store(it, "NetGate filter validator metadata") }
            if (!tempFile.renameTo(metaFile)) {
                runCatching { metaFile.delete() }
                if (!tempFile.renameTo(metaFile)) {
                    runCatching { tempFile.delete() }
                    deleteValidatorMetadata(context, listId)
                }
            }
        } catch (e: Exception) {
            runCatching { tempFile.delete() }
            deleteValidatorMetadata(context, listId)
        }
    }

    internal fun deleteValidatorMetadata(context: Context, listId: String) {
        runCatching { getValidatorMetadataFile(context, listId).delete() }
        runCatching { File(adCacheDir(context), "$listId.hosts.gz.meta.tmp").delete() }
    }

    private fun countCachedDomains(context: Context, listId: String): Int {
        val file = getCacheFile(context, listId)
        if (!file.exists() || !file.canRead()) return 0
        return runCatching {
            var count = 0
            GZIPInputStream(FileInputStream(file)).bufferedReader(Charsets.UTF_8).useLines { lines ->
                for (line in lines) {
                    val trimmed = line.trim()
                    if (trimmed.isEmpty() || trimmed.startsWith("@@")) continue
                    count++
                }
            }
            count
        }.getOrDefault(0)
    }

    fun sha256File(file: File): String {
        val digest = java.security.MessageDigest.getInstance("SHA-256")
        FileInputStream(file).use { input ->
            val buffer = ByteArray(8192)
            var read: Int
            while (input.read(buffer).also { read = it } != -1) {
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    /** Absolute paths of temp files that an in-progress cache write currently owns. */
    internal val activeCacheTempFiles: MutableSet<String> = java.util.concurrent.ConcurrentHashMap.newKeySet()

    /** Serializes cache writes for the same list id. */
    private val cacheWriteLocks: MutableMap<String, java.util.concurrent.locks.ReentrantLock> =
        java.util.concurrent.ConcurrentHashMap()

    private fun cacheWriteLockFor(listId: String): java.util.concurrent.locks.ReentrantLock =
        cacheWriteLocks.getOrPut(listId) { java.util.concurrent.locks.ReentrantLock() }

    fun cleanupOrphanedCacheTempFiles(context: Context) {
        val dir = adCacheDir(context)
        dir.listFiles()?.forEach { file ->
            if (file.isFile &&
                (file.name.endsWith(".tmp") || file.name.endsWith(".bak") || file.name.endsWith(".sha256.tmp")) &&
                file.absolutePath !in activeCacheTempFiles
            ) {
                runCatching { file.delete() }
            }
        }
    }

    fun validateCacheFile(file: File): Boolean {
        if (!file.exists() || !file.canRead() || file.length() < 10L) {
            return false
        }

        val rawBytes = try {
            file.readBytes()
        } catch (e: Exception) {
            return false
        }

        val decompressed = try {
            GZIPInputStream(ByteArrayInputStream(rawBytes)).use { it.readBytes() }
        } catch (e: Exception) {
            return false
        }

        if (decompressed.isEmpty() || decompressed.none { it.toInt().toChar().isWhitespace().not() }) {
            return false
        }

        if (rawBytes.size < 8) {
            return false
        }
        val footerCrc = java.nio.ByteBuffer.wrap(rawBytes, rawBytes.size - 8, 4)
            .order(java.nio.ByteOrder.LITTLE_ENDIAN).int
        val footerSize = java.nio.ByteBuffer.wrap(rawBytes, rawBytes.size - 4, 4)
            .order(java.nio.ByteOrder.LITTLE_ENDIAN).int
        val computedCrc = java.util.zip.CRC32()
        computedCrc.update(decompressed)
        if (footerCrc != computedCrc.value.toInt() || footerSize != (decompressed.size and 0xFFFFFFFF.toInt())) {
            return false
        }
        return true
    }

    fun validateCachedList(context: Context, listId: String): Boolean {
        val cacheFile = getCacheFile(context, listId)
        val valid = validateCacheFile(cacheFile)
        if (!valid) {
            runCatching { cacheFile.delete() }
            runCatching { getCacheHashFile(context, listId).delete() }
            deleteValidatorMetadata(context, listId)
            return false
        }

        val hashFile = getCacheHashFile(context, listId)
        if (hashFile.exists() && hashFile.canRead()) {
            val expected = runCatching { hashFile.readText().trim() }.getOrDefault("")
            val actual = runCatching { sha256File(cacheFile) }.getOrDefault("")
            if (expected.isBlank() || actual.isBlank() || expected != actual) {
                runCatching { cacheFile.delete() }
                runCatching { hashFile.delete() }
                deleteValidatorMetadata(context, listId)
                return false
            }
        }
        return true
    }

    fun deleteCacheFiles(context: Context, listId: String) {
        runCatching { getCacheFile(context, listId).delete() }
        runCatching { getLegacyCacheFile(context, listId).delete() }
        deleteValidatorMetadata(context, listId)
    }

    fun getCompressedCacheBytes(context: Context, lists: List<AdFilterListEntity>): Long {
        var total = 0L
        for (list in lists) {
            if (!list.isEnabled) continue
            val gz = getCacheFile(context, list.id)
            if (gz.exists()) {
                total += gz.length()
            } else {
                val legacy = getLegacyCacheFile(context, list.id)
                if (legacy.exists()) total += legacy.length()
            }
        }
        return total
    }

    fun writeCompressedCache(
        context: Context,
        listId: String,
        blockedDomains: Collection<String>,
        exceptionDomains: Collection<String> = emptyList(),
        shouldAbort: () -> Boolean = { false }
    ): File {
        val writeLock = cacheWriteLockFor(listId)
        writeLock.lock()
        try {
            cleanupOrphanedCacheTempFiles(context)
            deleteValidatorMetadata(context, listId)
            val cacheFile = getCacheFile(context, listId)
            val tempFile = File(cacheFile.parentFile, "$listId.hosts.gz.tmp")
            val hashTemp = File(cacheFile.parentFile, "$listId.hosts.gz.sha256.tmp")
            val backup = File(cacheFile.parentFile, "${cacheFile.name}.bak")
            val tracked = listOf(tempFile.absolutePath, hashTemp.absolutePath, backup.absolutePath)
            activeCacheTempFiles.addAll(tracked)
            try {
                if (shouldAbort()) {
                    throw kotlinx.coroutines.CancellationException("Filter cache write cancelled: $listId")
                }
                GZIPOutputStream(FileOutputStream(tempFile)).bufferedWriter(Charsets.UTF_8).use { writer ->
                    for (ex in exceptionDomains) {
                        writer.write("@@")
                        writer.write(ex)
                        writer.newLine()
                    }
                    for (domain in blockedDomains) {
                        writer.write(domain)
                        writer.newLine()
                    }
                }
                if (!validateCacheFile(tempFile)) {
                    runCatching { tempFile.delete() }
                    throw java.io.IOException("Invalid filter cache content: $listId")
                }
                // Commit boundary: abort only before this check. After it, replacement completes.
                if (shouldAbort()) {
                    runCatching { tempFile.delete() }
                    throw kotlinx.coroutines.CancellationException("Filter cache write cancelled: $listId")
                }
                runCatching { getCacheHashFile(context, listId).delete() }
                replaceCacheFile(tempFile, cacheFile)
                try {
                    hashTemp.writeText(sha256File(cacheFile))
                    if (!hashTemp.renameTo(getCacheHashFile(context, listId))) {
                        runCatching { hashTemp.delete() }
                    }
                } catch (e: Exception) {
                    runCatching { hashTemp.delete() }
                }
            } catch (failure: Throwable) {
                // Never leave a half-written temp file behind, and keep any previous cache file.
                runCatching { tempFile.delete() }
                throw failure
            } finally {
                activeCacheTempFiles.removeAll(tracked.toSet())
            }
            val legacy = getLegacyCacheFile(context, listId)
            if (legacy.exists()) {
                runCatching { legacy.delete() }
            }
            return cacheFile
        } finally {
            writeLock.unlock()
        }
    }

    /**
     * Owns the active connection for one download so cancellation can close it from another
     * thread without racing the download thread's assignment.
     */
    internal class DownloadConnectionCloser {
        private val lock = Any()
        private var connection: java.net.HttpURLConnection? = null
        private var stream: InputStream? = null
        private var closed = false

        /** Returns false when cancellation already happened. */
        fun attach(conn: java.net.HttpURLConnection): Boolean {
            val alreadyClosed: Boolean
            synchronized(lock) {
                alreadyClosed = closed
                if (!alreadyClosed) connection = conn
            }
            if (alreadyClosed) {
                runCatching { conn.disconnect() }
            }
            return !alreadyClosed
        }

        /** Returns false when cancellation already happened. */
        fun attachStream(input: InputStream): Boolean {
            val alreadyClosed: Boolean
            synchronized(lock) {
                alreadyClosed = closed
                if (!alreadyClosed) stream = input
            }
            if (alreadyClosed) {
                runCatching { input.close() }
            }
            return !alreadyClosed
        }

        fun close() {
            val conn: java.net.HttpURLConnection?
            val input: InputStream?
            synchronized(lock) {
                closed = true
                conn = connection
                input = stream
                connection = null
                stream = null
            }
            runCatching { input?.close() }
            runCatching { conn?.disconnect() }
        }
    }

    private fun isLoopbackHost(host: String): Boolean {
        val normalized = host.trim().trim('[', ']').lowercase(java.util.Locale.ROOT)
        return normalized == "localhost" || normalized == "127.0.0.1" || normalized == "::1"
    }

    /**
     * Replaces [cacheFile] with [tempFile] without deleting the old cache first. On Android,
     * renameTo replaces an existing file atomically in the same directory. On platforms where
     * renameTo cannot replace an existing target, the old file is moved aside and restored if the
     * new file cannot be put in place.
     */
    private fun replaceCacheFile(tempFile: File, cacheFile: File) {
        if (tempFile.renameTo(cacheFile)) return
        if (!cacheFile.exists()) {
            throw java.io.IOException("Could not move cache file into place: ${cacheFile.name}")
        }
        val backup = File(cacheFile.parentFile, "${cacheFile.name}.bak")
        if (backup.exists()) runCatching { backup.delete() }
        if (!cacheFile.renameTo(backup)) {
            throw java.io.IOException("Could not replace cache file: ${cacheFile.name}")
        }
        if (tempFile.renameTo(cacheFile)) {
            runCatching { backup.delete() }
            return
        }
        backup.renameTo(cacheFile)
        throw java.io.IOException("Could not replace cache file: ${cacheFile.name}")
    }

    private const val MAX_FILTER_REDIRECTS = 5

    suspend fun downloadAndCacheFilterList(
        context: Context,
        list: AdFilterListEntity,
        maxDownloadBytes: Long = MAX_FILTER_DOWNLOAD_BYTES
    ): Result<Int> {
        val limit = maxDownloadBytes.coerceAtLeast(1L)
        val job = kotlin.coroutines.coroutineContext[kotlinx.coroutines.Job] ?: throw IllegalStateException("No coroutine job")
        if (!job.isActive) {
            throw kotlinx.coroutines.CancellationException("${list.title}: download cancelled")
        }
        return kotlinx.coroutines.runInterruptible(kotlinx.coroutines.Dispatchers.IO) {
            val closer = DownloadConnectionCloser()
            val cancellationWatcher = Thread({
                try {
                    while (job.isActive) {
                        Thread.sleep(25L)
                    }
                } catch (ignored: InterruptedException) {
                    // Interrupted from the download finally block.
                } finally {
                    closer.close()
                }
            }, "adblock-download-watcher-${list.id}").apply {
                isDaemon = true
                start()
            }
            try {
                if (!job.isActive) {
                    throw kotlinx.coroutines.CancellationException("${list.title}: download cancelled")
                }

                val metadata = readValidatorMetadata(context, list.id)
                val cacheValid = validateCachedList(context, list.id)
                val metadataUsable = metadata != null && cacheValid && metadata.cacheSha256 == runCatching { sha256File(getCacheFile(context, list.id)) }.getOrNull()
                var conditional = metadataUsable && (metadata?.etag != null || metadata?.lastModified != null)
                var attemptUnconditionalAfter304 = false

                while (true) {
                    if (!job.isActive) {
                        throw kotlinx.coroutines.CancellationException("${list.title}: download cancelled")
                    }

                    var currentUrl = URL(list.sourceUrl)
                    var redirectCount = 0
                    var connection: java.net.HttpURLConnection? = null
                    var statusCode = 0

                    while (true) {
                        if (!job.isActive) {
                            throw kotlinx.coroutines.CancellationException("${list.title}: download cancelled")
                        }
                        if (currentUrl.protocol != "https" && !isLoopbackHost(currentUrl.host)) {
                            return@runInterruptible Result.failure(
                                IllegalArgumentException("${list.title}: HTTPS source URL is required")
                            )
                        }

                        val opened = (currentUrl.openConnection() as java.net.HttpURLConnection).apply {
                            instanceFollowRedirects = false
                            requestMethod = "GET"
                            connectTimeout = 12_000
                            readTimeout = 20_000
                            useCaches = false
                            setRequestProperty("User-Agent", "NetGate-AdBlock/2.0")
                            setRequestProperty("Accept", "text/plain,*/*")
                            setRequestProperty("Accept-Encoding", "gzip")
                            if (redirectCount == 0 && conditional && !attemptUnconditionalAfter304) {
                                metadata?.etag?.let { setRequestProperty("If-None-Match", it) }
                                metadata?.lastModified?.let { setRequestProperty("If-Modified-Since", it) }
                            }
                        }
                        if (!closer.attach(opened)) {
                            throw kotlinx.coroutines.CancellationException("${list.title}: download cancelled")
                        }
                        runCatching { connection?.disconnect() }
                        connection = opened

                        statusCode = opened.responseCode
                        if (statusCode in 300..399 && statusCode != 304) {
                            val location = opened.getHeaderField("Location")
                            opened.disconnect()
                            if (location.isNullOrBlank()) {
                                return@runInterruptible Result.failure(
                                    IllegalStateException("${list.title}: redirect without location")
                                )
                            }
                            val nextUrl = URL(currentUrl, location)
                            if (nextUrl.protocol != "https" && !isLoopbackHost(nextUrl.host)) {
                                return@runInterruptible Result.failure(
                                    IllegalArgumentException("${list.title}: redirect must use HTTPS")
                                )
                            }
                            if (currentUrl.protocol == "https" && nextUrl.protocol != "https" && !isLoopbackHost(nextUrl.host)) {
                                return@runInterruptible Result.failure(
                                    IllegalArgumentException("${list.title}: HTTPS downgrade is not allowed")
                                )
                            }
                            redirectCount++
                            if (redirectCount > MAX_FILTER_REDIRECTS) {
                                return@runInterruptible Result.failure(
                                    IllegalStateException("${list.title}: too many redirects")
                                )
                            }
                            currentUrl = nextUrl
                            continue
                        }
                        break
                    }

                    if (statusCode == 304) {
                        runCatching { connection?.disconnect() }
                        if (cacheValid && metadataUsable) {
                            val count = countCachedDomains(context, list.id)
                            return@runInterruptible Result.success(count)
                        }
                        if (!attemptUnconditionalAfter304) {
                            attemptUnconditionalAfter304 = true
                            conditional = false
                            continue
                        }
                        return@runInterruptible Result.failure(
                            IllegalStateException("${list.title}: 304 without valid cache")
                        )
                    }

                    if (statusCode !in 200..299) {
                        runCatching { connection?.disconnect() }
                        return@runInterruptible Result.failure(IllegalStateException("${list.title}: HTTP $statusCode"))
                    }

                    val opened = connection!!
                    val contentType = opened.contentType
                    if (!isAcceptableFilterContentType(contentType)) {
                        runCatching { opened.disconnect() }
                        return@runInterruptible Result.failure(
                            IllegalStateException("${list.title}: unsupported content type ${contentType ?: "<none>"}")
                        )
                    }

                    val declaredLength = opened.contentLengthLong
                    if (declaredLength in 1..Long.MAX_VALUE && declaredLength > limit) {
                        runCatching { opened.disconnect() }
                        return@runInterruptible Result.failure(
                            IllegalStateException("${list.title}: response too large (${declaredLength} bytes)")
                        )
                    }

                    cleanupOrphanedCacheTempFiles(context)
                    val blocked = LinkedHashSet<String>(8192)
                    val exceptions = LinkedHashSet<String>(512)

                    val rawInput = opened.inputStream
                    if (!closer.attachStream(rawInput)) {
                        throw kotlinx.coroutines.CancellationException("${list.title}: download cancelled")
                    }
                    val rawCounting = CountingInputStream(rawInput, limit)
                    val contentEncoding = opened.contentEncoding
                        ?.split(',')
                        ?.map { it.trim().lowercase(java.util.Locale.ROOT) }
                        .orEmpty()
                    val gzipEncoded = contentEncoding.any { it == "gzip" || it == "x-gzip" }
                    val parsedCounting = if (gzipEncoded) {
                        CountingInputStream(GZIPInputStream(rawCounting), limit)
                    } else {
                        rawCounting
                    }

                    BufferedReader(InputStreamReader(parsedCounting, Charsets.UTF_8), 16_384).use { reader ->
                        var line: String? = reader.readLine()
                        while (line != null) {
                            for (parsed in parseFilterRules(line)) {
                                if (parsed.isException) {
                                    exceptions.add(parsed.domain)
                                } else if (blocked.size < MAX_DOMAINS_PER_LIST) {
                                    blocked.add(parsed.domain)
                                }
                            }
                            line = reader.readLine()
                        }
                    }

                    if (parsedCounting.bytesRead == 0L) {
                        runCatching { opened.disconnect() }
                        return@runInterruptible Result.failure(
                            IllegalStateException("${list.title}: empty response")
                        )
                    }
                    if (declaredLength >= 0 && rawCounting.bytesRead != declaredLength) {
                        runCatching { opened.disconnect() }
                        return@runInterruptible Result.failure(
                            IllegalStateException("${list.title}: incomplete response")
                        )
                    }

                    if (blocked.isEmpty()) {
                        runCatching { opened.disconnect() }
                        return@runInterruptible Result.failure(
                            IllegalStateException("${list.title}: empty or invalid filter content")
                        )
                    }

                    if (!job.isActive) {
                        throw kotlinx.coroutines.CancellationException("${list.title}: download cancelled")
                    }
                    writeCompressedCache(context, list.id, blocked, exceptions) { !job.isActive }

                    val newEtag = opened.getHeaderField("ETag")
                    val newLastModified = opened.getHeaderField("Last-Modified")
                    if (newEtag.isNullOrBlank() && newLastModified.isNullOrBlank()) {
                        deleteValidatorMetadata(context, list.id)
                    } else {
                        writeValidatorMetadata(
                            context,
                            list.id,
                            newEtag?.trim(),
                            newLastModified?.trim(),
                            getCacheFile(context, list.id)
                        )
                    }

                    runCatching { opened.disconnect() }
                    // Keep the previous ruleset live during a sync; the caller rebuilds once at the end.
                    return@runInterruptible Result.success(blocked.size)
                }
                throw IllegalStateException("${list.title}: download did not complete")
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (e: Exception) {
                if (!job.isActive) {
                    throw kotlinx.coroutines.CancellationException("${list.title}: download cancelled")
                }
                Result.failure(e)
            } finally {
                runCatching { cancellationWatcher.interrupt() }
                runCatching { closer.close() }
                runCatching { cancellationWatcher.join(500L) }
            }
        }
    }

    private fun isAcceptableFilterContentType(contentType: String?): Boolean {
        if (contentType.isNullOrBlank()) return true
        val mime = contentType.substringBefore(';').trim().lowercase(java.util.Locale.ROOT)
        if (mime.isEmpty()) return true
        if (mime == "text/html" || mime == "application/xhtml+xml") return false
        if (mime.startsWith("text/")) return true
        return mime in setOf(
            "application/octet-stream",
            "application/x-gzip",
            "application/gzip"
        )
    }

    private class CountingInputStream(
        private val delegate: java.io.InputStream,
        private val maxBytes: Long
    ) : java.io.InputStream() {
        var bytesRead: Long = 0L
            private set

        override fun read(): Int {
            if (bytesRead >= maxBytes) {
                throw java.io.IOException("Filter list response exceeds $maxBytes bytes")
            }
            val value = delegate.read()
            if (value >= 0) {
                bytesRead++
                if (bytesRead > maxBytes) {
                    throw java.io.IOException("Filter list response exceeds $maxBytes bytes")
                }
            }
            return value
        }

        override fun read(b: ByteArray, off: Int, len: Int): Int {
            if (len == 0) return 0
            if (bytesRead >= maxBytes) {
                throw java.io.IOException("Filter list response exceeds $maxBytes bytes")
            }
            val remaining = minOf(len.toLong(), maxBytes - bytesRead).coerceAtLeast(1L).toInt()
            val read = delegate.read(b, off, remaining)
            if (read > 0) {
                bytesRead += read
                if (bytesRead > maxBytes) {
                    throw java.io.IOException("Filter list response exceeds $maxBytes bytes")
                }
            }
            return read
        }
    }

    suspend fun buildMatcherSnapshotAsync(
        context: Context,
        enabledLists: List<AdFilterListEntity>,
        customRules: List<AdCustomRuleEntity> = emptyList(),
        activeProfileId: String? = null
    ): AdBlockMatcherSnapshot = withContext(Dispatchers.IO) {
        buildMatcherSnapshot(context, enabledLists, customRules, activeProfileId)
    }

    /**
     * Domains that fit in RAM for this device. Each blocked domain costs roughly 150 bytes across
     * the domain set and the owner index, so the budget is derived from the Java heap size instead
     * of assuming a modern flagship. "Maximum protection" used to load every list at once (~1.5M
     * domains / >200 MB) and was killed by the OS on mid-range phones.
     */
    internal fun domainBudgetForHeap(maxHeapBytes: Long = Runtime.getRuntime().maxMemory()): Int {
        val heapMb = (maxHeapBytes / (1024L * 1024L)).coerceAtLeast(64L)
        // Clamp in Long space: converting an arbitrarily large heap straight to Int overflowed.
        val scaled = heapMb * 700L
        return when {
            scaled >= MAX_TOTAL_DOMAINS.toLong() -> MAX_TOTAL_DOMAINS
            scaled <= MIN_DOMAIN_BUDGET.toLong() -> MIN_DOMAIN_BUDGET
            else -> scaled.toInt()
        }
    }

    fun buildMatcherSnapshot(
        context: Context,
        enabledLists: List<AdFilterListEntity>,
        customRules: List<AdCustomRuleEntity> = emptyList(),
        activeProfileId: String? = null,
        /** Test/seam override; production always uses [domainBudgetForHeap]. */
        domainBudget: Int = domainBudgetForHeap()
    ): AdBlockMatcherSnapshot {
        val previous = cachedMatcherRef.get()
        if (Thread.currentThread().isInterrupted) {
            return previous ?: AdBlockMatcherSnapshot.EMPTY
        }
        if (!buildLock.tryLock()) {
            // Never allow two matcher builds at once: the second copy doubles peak memory, which is
            // what turned rapid filter syncs / profile switches into crashes. Readers keep using
            // the last good snapshot while the other build runs.
            return previous ?: AdBlockMatcherSnapshot.EMPTY
        }
        try {
            if (Thread.currentThread().isInterrupted) {
                return previous ?: AdBlockMatcherSnapshot.EMPTY
            }
            // Keep cachedMatcherRef pointing at the last good snapshot until the new one is fully
            // built and published at the end of buildMatcherSnapshotLocked.
            return buildMatcherSnapshotLocked(context, enabledLists, customRules, activeProfileId, domainBudget)
        } catch (oom: OutOfMemoryError) {
            // Keep whatever was working instead of taking the whole tunnel down.
            android.util.Log.e(
                "AdBlockFilterEngine",
                "Matcher build ran out of memory; keeping the previous ruleset",
                oom
            )
            return previous ?: AdBlockMatcherSnapshot.EMPTY
        } catch (failure: Exception) {
            android.util.Log.e(
                "AdBlockFilterEngine",
                "Matcher build failed; keeping the previous ruleset",
                failure
            )
            return previous ?: AdBlockMatcherSnapshot.EMPTY
        } finally {
            buildLock.unlock()
        }
    }

    private fun buildMatcherSnapshotLocked(
        context: Context,
        enabledLists: List<AdFilterListEntity>,
        customRules: List<AdCustomRuleEntity>,
        activeProfileId: String?,
        domainBudget: Int
    ): AdBlockMatcherSnapshot {
        if (Thread.currentThread().isInterrupted) {
            throw InterruptedException("Matcher build interrupted")
        }
        val startMs = System.currentTimeMillis()
        val budget = domainBudget.coerceAtLeast(1)
        // A compact hashed set instead of HashSet<String>: the domain strings are the bulk of the
        // matcher's heap, and dropping them is what lets the full ruleset load on smaller devices.
        val blocked = HashedDomainSet.Builder(minOf(BUILTIN_AD_CORE_DOMAINS.size + 4096, budget))
        val ownerMeta = ArrayList<AdRuleMatchMeta>(8)
        var rawEntriesCount = 0

        val coreMetaIndexByReason = LinkedHashMap<AdBlockReason, Byte>()
        for (reason in listOf(
            AdBlockReason.ADS,
            AdBlockReason.TRACKER,
            AdBlockReason.TELEMETRY,
            AdBlockReason.MALWARE,
            AdBlockReason.PHISHING
        )) {
            coreMetaIndexByReason[reason] = ownerMeta.size.toByte()
            ownerMeta.add(AdRuleMatchMeta(CORE_LIST_ID, CORE_LIST_TITLE, reason))
        }

        // Core shield loads first, so it keeps first-writer ownership of any duplicate domain.
        for (coreDomain in BUILTIN_AD_CORE_DOMAINS) {
            rawEntriesCount++
            val coreReason = CORE_DOMAIN_REASONS[coreDomain] ?: AdBlockReason.ADS
            val coreOwner = coreMetaIndexByReason[coreReason] ?: coreMetaIndexByReason.getValue(AdBlockReason.ADS)
            blocked.add(coreDomain, coreOwner.toInt())
        }
        val exceptions = HashSet<String>(256)
        var truncatedListCount = 0
        var adultTruncatedListCount = 0
        val adultOwnerMeta = ArrayList<AdRuleMatchMeta>(4)
        val adult = HashedDomainSet.Builder(minOf(4096, budget))

        for (list in enabledLists) {
            if (Thread.currentThread().isInterrupted) {
                throw InterruptedException("Matcher build interrupted")
            }
            if (!list.isEnabled) continue
            if (listCategoryFor(list.id) == AdListCategory.ADULT) continue
            if (!validateCachedList(context, list.id)) {
                continue
            }
            val gzFile = getCacheFile(context, list.id)
            val legacyFile = getLegacyCacheFile(context, list.id)
            val useGzip = gzFile.exists() && gzFile.canRead()
            val targetFile = when {
                useGzip -> gzFile
                legacyFile.exists() && legacyFile.canRead() -> legacyFile
                else -> null
            } ?: continue

            val listStartedFull = blocked.uniqueSize >= budget
            if (listStartedFull) {
                truncatedListCount++
            }

            // Enabled lists load in caller order. A duplicate domain that is already owned by the
            // core shield or an earlier list keeps that first owner and its classification.
            val meta = AdRuleMatchMeta(
                listId = list.id,
                listTitle = list.title,
                blockReason = blockReasonForList(list.id)
            )
            val trackOwner = ownerMeta.size < MAX_TRACKED_LISTS
            val metaIndex = if (trackOwner) ownerMeta.size.toByte() else null
            if (trackOwner) ownerMeta.add(meta)

            runCatching {
                val inputStream = if (useGzip) {
                    val rawInput = FileInputStream(targetFile)
                    try {
                        GZIPInputStream(rawInput)
                    } catch (e: Exception) {
                        rawInput.close()
                        throw e
                    }
                } else {
                    FileInputStream(targetFile)
                }
                BufferedReader(InputStreamReader(inputStream, Charsets.UTF_8), 16_384).useLines { lines ->
                    for (raw in lines) {
                        val line = raw.trim()
                        if (line.isEmpty()) continue
                        // Validate and normalize cached rules. Keep reading after the blocked-domain
                        // budget is full so exception rules still load.
                        for (parsed in parseFilterRules(line)) {
                            if (parsed.isException) {
                                exceptions.add(parsed.domain)
                            } else if (blocked.uniqueSize < budget) {
                                rawEntriesCount++
                                blocked.add(parsed.domain, metaIndex?.toInt() ?: HashedDomainSet.NO_OWNER)
                            }
                        }
                    }
                }
            }
        }

        // Adult lists load into a separate index. They are never added to the primary blocked set,
        // so downloading an adult list cannot turn its domains into ordinary AdBlock blocks.
        if (Thread.currentThread().isInterrupted) {
            throw InterruptedException("Matcher build interrupted")
        }
        for (list in enabledLists) {
            if (Thread.currentThread().isInterrupted) {
                throw InterruptedException("Matcher build interrupted")
            }
            if (!list.isEnabled) continue
            if (listCategoryFor(list.id) != AdListCategory.ADULT) continue
            if (!validateCachedList(context, list.id)) {
                adultTruncatedListCount++
                continue
            }
            val gzFile = getCacheFile(context, list.id)
            val legacyFile = getLegacyCacheFile(context, list.id)
            val useGzip = gzFile.exists() && gzFile.canRead()
            val targetFile = when {
                useGzip -> gzFile
                legacyFile.exists() && legacyFile.canRead() -> legacyFile
                else -> null
            }
            if (targetFile == null) {
                adultTruncatedListCount++
                continue
            }

            val listStartedFull = blocked.uniqueSize + adult.uniqueSize >= budget
            if (listStartedFull) {
                adultTruncatedListCount++
                continue
            }

            val meta = AdRuleMatchMeta(
                listId = list.id,
                listTitle = list.title,
                blockReason = blockReasonForList(list.id)
            )
            val trackOwner = adultOwnerMeta.size < MAX_TRACKED_LISTS
            val metaIndex = if (trackOwner) adultOwnerMeta.size.toByte() else null
            if (trackOwner) adultOwnerMeta.add(meta)

            var listComplete = true
            runCatching {
                val inputStream = if (useGzip) {
                    val rawInput = FileInputStream(targetFile)
                    try {
                        GZIPInputStream(rawInput)
                    } catch (e: Exception) {
                        rawInput.close()
                        throw e
                    }
                } else {
                    FileInputStream(targetFile)
                }
                BufferedReader(InputStreamReader(inputStream, Charsets.UTF_8), 16_384).useLines { lines ->
                    for (raw in lines) {
                        val line = raw.trim()
                        if (line.isEmpty()) continue
                        for (parsed in parseFilterRules(line)) {
                            if (parsed.isException) {
                                exceptions.add(parsed.domain)
                            } else if (blocked.uniqueSize + adult.uniqueSize < budget) {
                                adult.add(parsed.domain, metaIndex?.toInt() ?: HashedDomainSet.NO_OWNER)
                            } else {
                                listComplete = false
                            }
                        }
                    }
                }
            }.onFailure {
                listComplete = false
            }
            if (!listComplete) adultTruncatedListCount++
        }

        val customAllowed = HashSet<String>()
        val customBlocked = HashMap<String, String>()
        val customAppAllowed = HashMap<String, MutableSet<String>>()
        val customAppBlocked = HashMap<String, MutableMap<String, String>>()
        val effectiveCustomRules = customRules
            .asSequence()
            .filter { it.isEnabled }
            .filter { activeProfileId == null || it.profileId == activeProfileId }
            .sortedBy { it.id }
        for (rule in effectiveCustomRules) {
            val domain = AdCustomRuleValidator.normalizeDomain(rule.domain) ?: continue
            val ruleId = rule.id.trim()
            if (ruleId.isEmpty()) continue
            val appPackage = rule.appPackage?.trim()?.takeIf { it.isNotEmpty() }
            when (rule.ruleType) {
                AdCustomRuleType.ALLOW -> {
                    if (appPackage == null) {
                        customAllowed.add(domain)
                    } else {
                        customAppAllowed.getOrPut(appPackage) { HashSet() }.add(domain)
                    }
                }
                AdCustomRuleType.BLOCK -> {
                    if (appPackage == null) {
                        if (domain !in customBlocked) customBlocked[domain] = ruleId
                    } else {
                        val appBlocked = customAppBlocked.getOrPut(appPackage) { HashMap() }
                        if (domain !in appBlocked) appBlocked[domain] = ruleId
                    }
                }
            }
        }

        if (Thread.currentThread().isInterrupted) {
            throw InterruptedException("Matcher build interrupted")
        }
        val duplicatesRemoved = (rawEntriesCount - blocked.uniqueSize).coerceAtLeast(0)
        val buildDurationMs = (System.currentTimeMillis() - startMs).coerceAtLeast(0L)
        val snapshot = AdBlockMatcherSnapshot(
            blockedDomains = blocked.build(),
            exceptionDomains = exceptions,
            customAllowedDomains = customAllowed,
            customBlockedDomains = customBlocked,
            customAppAllowedDomains = customAppAllowed.mapValues { it.value.toSet() },
            customAppBlockedDomains = customAppBlocked,
            domainMeta = emptyMap(),
            duplicatesRemovedCount = duplicatesRemoved,
            buildDurationMs = buildDurationMs,
            ownerListIndex = emptyMap(),
            ownerListMeta = ownerMeta,
            truncatedListCount = truncatedListCount,
            adultBlockedDomains = adult.build(),
            adultOwnerListMeta = adultOwnerMeta,
            adultTruncatedListCount = adultTruncatedListCount,
            adultLoadComplete = adultTruncatedListCount == 0
        )
        cachedMatcherRef.set(snapshot)
        val compressedBytes = getCompressedCacheBytes(context, enabledLists)
        _perfStatsFlow.value = _perfStatsFlow.value.copy(
            totalDomains = snapshot.totalBlockedCount,
            duplicatesRemovedCount = duplicatesRemoved,
            compressedCacheBytes = compressedBytes,
            lastBuildDurationMs = buildDurationMs,
            truncatedListCount = truncatedListCount
        )
        return snapshot
    }

    fun getLastLoadedDomainsCount(context: Context, enabledLists: List<AdFilterListEntity>): Int {
        val cached = cachedMatcherRef.get()
        if (cached != null) return cached.totalBlockedCount
        var total = BUILTIN_AD_CORE_DOMAINS.size
        for (list in enabledLists) {
            if (list.isEnabled) {
                total += list.domainCount
            }
        }
        return total
    }

    /**
     * Forwards a wireformat DNS query over RFC 8484 DNS-over-HTTPS to the chosen upstream server.
     * Because NetGateVpnService excludes itself via addDisallowedApplication(packageName),
     * HTTPS traffic bypasses the local TUN cleanly without packet loops.
     *
     * Returns null when the endpoint failed, answered with a non-2xx status, or returned something
     * that is not a DNS message.
     */
    fun forwardDnsOverHttps(
        dnsPayload: ByteArray,
        dohEndpointUrl: String = DEFAULT_DOH_ENDPOINT
    ): ByteArray? {
        if (dnsPayload.size < 12 || dnsPayload.size > MAX_DOH_PAYLOAD_BYTES) return null
        val targetUrl = dohEndpointUrl.trim().ifEmpty { DEFAULT_DOH_ENDPOINT }
        val request = runCatching {
            Request.Builder()
                .url(targetUrl)
                .header("Accept", "application/dns-message")
                .post(dnsPayload.toRequestBody(DOH_MEDIA_TYPE))
                .build()
        }.getOrNull() ?: return null
        val resp = runCatching { executeDohCall(request) }.getOrNull() ?: return null
        return if (resp.size >= 12) resp else null
    }

    /**
     * Runs one pooled DoH call and returns at most [MAX_DOH_RESPONSE_BYTES] of a successful body.
     *
     * The call is registered while it runs because [OkHttpClient.dispatcher] only knows about
     * asynchronous calls: without this bookkeeping a network change could not abort a synchronous
     * lookup, and it would keep running on a dead interface until its own timeout.
     */
    private fun executeDohCall(request: Request): ByteArray? {
        val call = dohClient.newCall(request)
        inFlightDohCalls.add(call)
        try {
            call.execute().use { response ->
                if (!response.isSuccessful) return null
                val body = response.body ?: return null
                if (body.contentLength() > MAX_DOH_RESPONSE_BYTES) return null
                return readCapped(body.byteStream(), MAX_DOH_RESPONSE_BYTES)
            }
        } finally {
            inFlightDohCalls.remove(call)
        }
    }

    /**
     * Shared DNS-over-HTTPS client (RFC 8484 POST).
     *
     * This used to open `HttpsURLConnection` per query with `Connection: close`, so every DNS
     * lookup paid a new TCP connection, a full TLS handshake and a fresh file descriptor. One
     * pooled OkHttp client is now shared by the tunnel, the DoH speed test and the self-test:
     * keep-alive connections are reused (HTTP/2 multiplexing when the endpoint offers it), stale
     * pooled connections are retried transparently, and the pool is drained when the tunnel stops
     * or the network changes so nothing lingers on a dead interface.
     *
     * TLS validation is untouched: default platform socket factory, trust manager and hostname
     * verifier, exactly like the previous `HttpsURLConnection` path. Per-socket timeouts keep the
     * original 1600 ms bounds, and the 4 s call timeout also bounds the retry a stale pooled
     * connection costs. Concurrency is bounded upstream of this client by the DNS pipeline's
     * 64-permit semaphore; calls here block the caller rather than queueing.
     */
    private val dohClient: OkHttpClient by lazy {
        val client = OkHttpClient.Builder()
            .connectionPool(ConnectionPool(DOH_MAX_IDLE_CONNECTIONS, DOH_KEEP_ALIVE_SECONDS, TimeUnit.SECONDS))
            .connectTimeout(DOH_CONNECT_TIMEOUT_MS.toLong(), TimeUnit.MILLISECONDS)
            .readTimeout(DOH_READ_TIMEOUT_MS.toLong(), TimeUnit.MILLISECONDS)
            .writeTimeout(DOH_WRITE_TIMEOUT_MS.toLong(), TimeUnit.MILLISECONDS)
            .callTimeout(DOH_CALL_TIMEOUT_MS.toLong(), TimeUnit.MILLISECONDS)
            .retryOnConnectionFailure(true)
            .build()
        dohClientCreated = true
        client
    }

    @Volatile
    private var dohClientCreated = false

    /** Synchronous DoH calls currently on the wire, so a network change can abort them. */
    private val inFlightDohCalls: MutableSet<Call> =
        Collections.newSetFromMap(ConcurrentHashMap<Call, Boolean>())

    /**
     * Drops pooled keep-alive connections and aborts in-flight DoH calls.
     *
     * Called when the tunnel stops and when the underlying network changes: a connection bound to
     * the old interface would otherwise be reused and fail once before OkHttp retries it.
     */
    fun closeDohConnections() {
        if (!dohClientCreated) return
        // Synchronous calls are not tracked by the dispatcher, so they are cancelled explicitly.
        for (call in ArrayList(inFlightDohCalls)) {
            runCatching { call.cancel() }
        }
        inFlightDohCalls.clear()
        runCatching { dohClient.dispatcher.cancelAll() }
        runCatching { dohClient.connectionPool.evictAll() }
    }

    /** Reads at most [cap] bytes, returning null when the response is larger. */
    private fun readCapped(stream: InputStream, cap: Int): ByteArray? {
        val out = ByteArrayOutputStream(512)
        val buffer = ByteArray(2048)
        var total = 0
        while (true) {
            val read = stream.read(buffer)
            if (read < 0) break
            total += read
            if (total > cap) return null
            out.write(buffer, 0, read)
        }
        return out.toByteArray()
    }

    /**
     * Resolves A records via Cloudflare/upstream DoH JSON API as a fallback when ISP DNS fails or poisons.
     */
    fun resolveViaDoh(
        domain: String,
        dohUrl: String = "https://1.1.1.1/dns-query"
    ): List<String> {
        val cleanDomain = domain.trim().trimEnd('.')
        if (cleanDomain.isEmpty()) return emptyList()
        val encoded = URLEncoder.encode(cleanDomain, "UTF-8")
        val endpoint = dohUrl.trim().ifEmpty { "https://1.1.1.1/dns-query" }
        val separator = if ('?' in endpoint) '&' else '?'
        // The JSON lookup now shares the pooled client instead of opening a fresh
        // HttpsURLConnection with `Connection: close` for every call.
        val request = runCatching {
            Request.Builder()
                .url("$endpoint${separator}name=$encoded&type=A")
                .header("Accept", "application/dns-json")
                .get()
                .build()
        }.getOrNull() ?: return emptyList()
        val body = runCatching { executeDohCall(request) }.getOrNull() ?: return emptyList()
        return parseDohJsonAnswers(body)
    }

    /** Extracts the IPv4 A answers from a Cloudflare-style `application/dns-json` body. */
    private fun parseDohJsonAnswers(body: ByteArray): List<String> {
        val answers = runCatching {
            JSONObject(String(body, Charsets.UTF_8)).optJSONArray("Answer")
        }.getOrNull() ?: return emptyList()
        val ips = mutableListOf<String>()
        for (i in 0 until answers.length()) {
            val obj = answers.optJSONObject(i) ?: continue
            if (obj.optInt("type", -1) != 1) continue
            val data = obj.optString("data", "").trim()
            if (IPV4_LITERAL_REGEX.matches(data)) ips.add(data)
        }
        return ips.distinct()
    }

    private const val DEFAULT_DOH_ENDPOINT = "https://1.1.1.1/dns-query"
    private const val DOH_CONNECT_TIMEOUT_MS = 1600
    private const val DOH_READ_TIMEOUT_MS = 1600
    private const val DOH_WRITE_TIMEOUT_MS = 1600
    private const val DOH_CALL_TIMEOUT_MS = 4000
    private const val DOH_MAX_IDLE_CONNECTIONS = 4
    private const val DOH_KEEP_ALIVE_SECONDS = 300L
    private const val MAX_DOH_PAYLOAD_BYTES = 65_535
    private const val MAX_DOH_RESPONSE_BYTES = 65_535
    private val DOH_MEDIA_TYPE = "application/dns-message".toMediaType()

    private val YOUTUBE_AD_DOMAINS: Set<String> = setOf(
        "ads.youtube.com",
        "ad.youtube.com",
        "ads-api.youtube.com",
        "s.youtube.com",
        "s2.youtube.com",
        "video-stats.l.google.com",
        "video-stats.video.google.com",
        "googleads.g.doubleclick.net",
        "pubads.g.doubleclick.net",
        "securepubads.g.doubleclick.net",
        "ad.doubleclick.net",
        "m.doubleclick.net",
        "stats.g.doubleclick.net",
        "cm.g.doubleclick.net",
        "pagead2.googlesyndication.com",
        "tpc.googlesyndication.com",
        "adservice.google.com",
        "pagead-googlehosted.l.google.com"
    )

    private val YOUTUBE_AD_URL_FRAGMENTS = listOf(
        "/youtubei/v1/player/ad_break",
        "/api/stats/ads",
        "/api/stats/atr",
        "/ptracking",
        "/pagead/",
        "&adformat=",
        "?adformat=",
        "&oad=",
        "ctier=l"
    )

    private val AD_URL_PATH_FRAGMENTS = listOf(
        "/pagead/",
        "/doubleclick/",
        "/adservice/",
        "/adserver/",
        "/adsense/",
        "/adsystem/",
        "/gtag/js",
        "/analytics.js",
        "/gtm.js",
        "/fbevents.js",
        "/openx/",
        "/pubads",
        "/prebid"
    )

    private val TRACKING_QUERY_PARAMS = setOf(
        "utm_source",
        "utm_medium",
        "utm_campaign",
        "utm_term",
        "utm_content",
        "utm_id",
        "fbclid",
        "gclid",
        "dclid",
        "msclkid",
        "mc_eid",
        "igshid",
        "yclid",
        "_hsenc",
        "_hsmi"
    )

    fun isYoutubeAdDomain(domain: String): Boolean {
        var candidate = domain.trim().trimEnd('.').lowercase()
        if (candidate.isEmpty() || '.' !in candidate) return false
        while (true) {
            if (candidate in YOUTUBE_AD_DOMAINS) return true
            val dotIdx = candidate.indexOf('.')
            if (dotIdx < 0 || dotIdx == candidate.lastIndex) break
            candidate = candidate.substring(dotIdx + 1)
        }
        return false
    }

    fun isYoutubeAdUrlPath(pathAndQuery: String?): Boolean {
        if (pathAndQuery.isNullOrBlank()) return false
        val lower = pathAndQuery.lowercase()
        return YOUTUBE_AD_URL_FRAGMENTS.any { it in lower }
    }

    fun isAdOrTrackerUrlPath(pathAndQuery: String?): Boolean {
        if (pathAndQuery.isNullOrBlank()) return false
        val lower = pathAndQuery.lowercase()
        return AD_URL_PATH_FRAGMENTS.any { it in lower }
    }

    fun stripTrackingQueryParams(requestTarget: String): String {
        val qIdx = requestTarget.indexOf('?')
        if (qIdx < 0 || qIdx == requestTarget.lastIndex) return requestTarget

        val base = requestTarget.substring(0, qIdx)
        val rawQuery = requestTarget.substring(qIdx + 1)
        val kept = rawQuery.split('&').filter { param ->
            val key = param.substringBefore('=').lowercase()
            key.isNotEmpty() && key !in TRACKING_QUERY_PARAMS
        }
        return if (kept.isEmpty()) base else "$base?${kept.joinToString("&")}"
    }
}
