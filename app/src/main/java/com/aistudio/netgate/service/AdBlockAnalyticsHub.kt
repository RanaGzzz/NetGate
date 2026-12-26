package com.aistudio.netgate.service

import com.aistudio.netgate.system.CpuDiagnosticEngine

import com.aistudio.netgate.data.model.AdAnalyticsSummary
import com.aistudio.netgate.data.model.AdBlockProvenance
import com.aistudio.netgate.data.model.AdBlockReason
import com.aistudio.netgate.data.model.DnsQueryStatus
import com.aistudio.netgate.data.model.TopAppStat
import com.aistudio.netgate.data.model.TopDomainStat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.atomic.AtomicLong

/**
 * Thread-safe, lock-free-friendly telemetry hub tracking per-session Ad & Filter Log analytics:
 * total requests, total blocked, category breakdown (Ads, Tracker, Malware, Phishing, Telemetry,
 * Custom Rule), top blocked domains, top apps generating requests, and per-domain hit counts.
 */
object AdBlockAnalyticsHub {

    private const val PUBLISH_INTERVAL_MS = 1_000L
    private const val HIT_MAP_MAX_ENTRIES = 4096
    private const val TOP_DOMAINS = 10
    private const val TOP_APPS = 10
    private const val HIT_MAP_EVICT_COUNT = 512

    private data class DomainCounter(
        val domain: String,
        val hits: AtomicLong = AtomicLong(0L),
        /** Reason, display title and provenance captured together from one qualifying event. */
        @Volatile var reason: AdBlockReason = AdBlockReason.NONE,
        @Volatile var filterListName: String = "",
        @Volatile var provenance: AdBlockProvenance = AdBlockProvenance.UNKNOWN,
        @Volatile var classificationEstablished: Boolean = false
    )

    private data class AppCounter(
        val appPackage: String,
        @Volatile var appName: String,
        val totalRequests: AtomicLong = AtomicLong(0L),
        val blockedRequests: AtomicLong = AtomicLong(0L)
    )

    private val totalRequests = AtomicLong(0L)
    private val totalBlockedRequests = AtomicLong(0L)
    private val adsBlocked = AtomicLong(0L)
    private val trackersBlocked = AtomicLong(0L)
    private val malwareBlocked = AtomicLong(0L)
    private val phishingBlocked = AtomicLong(0L)
    private val telemetryBlocked = AtomicLong(0L)
    private val customRuleBlocked = AtomicLong(0L)

    private val blockedDomainMap = ConcurrentHashMap<String, DomainCounter>(256)
    private val appStatMap = ConcurrentHashMap<String, AppCounter>(64)
    private val entryHitMap = ConcurrentHashMap<String, AtomicLong>(512)
    private val requestTimestampQueue = ConcurrentLinkedQueue<Long>()
    private val blockedTimestampQueue = ConcurrentLinkedQueue<Long>()
    private const val MAX_TIMESTAMPS = 20000

    private val _summaryFlow = MutableStateFlow(AdAnalyticsSummary())
    val summaryFlow: StateFlow<AdAnalyticsSummary> = _summaryFlow.asStateFlow()

    /**
     * Records a single DNS / HTTP / HTTPS request and returns its running hit count for the Filter Log.
     */
    fun recordEvent(
        domain: String,
        status: DnsQueryStatus,
        blockReason: AdBlockReason,
        filterListName: String,
        appPackage: String,
        appName: String,
        provenance: AdBlockProvenance = AdBlockProvenance.UNKNOWN
    ): Int {
        val diagnosticStart = System.nanoTime()
        CpuDiagnosticEngine.recordInvocation(CpuDiagnosticEngine.Component.ADBLOCK_RECORD_EVENT)
        totalRequests.incrementAndGet()
        val nowMs = System.currentTimeMillis()
        requestTimestampQueue.offer(nowMs)
        while (requestTimestampQueue.size > MAX_TIMESTAMPS) requestTimestampQueue.poll()

        val isBlocked = status == DnsQueryStatus.BLOCKED_AD ||
            status == DnsQueryStatus.BLOCKED_WEBSITE ||
            status == DnsQueryStatus.BLOCKED_HTTPS ||
            status == DnsQueryStatus.BLOCKED_APP

        val cleanDomain = domain.trim().trimEnd('.').lowercase()
        val hitKey = "$cleanDomain|${status.name}"
        val hitCounter = entryHitMap.computeIfAbsent(hitKey) { AtomicLong(0L) }
        val currentHitCount = hitCounter.incrementAndGet().toInt()
        if (entryHitMap.size > HIT_MAP_MAX_ENTRIES) {
            trimColdestHits()
        }

        if (isBlocked) {
            totalBlockedRequests.incrementAndGet()
            blockedTimestampQueue.offer(nowMs)
            while (blockedTimestampQueue.size > MAX_TIMESTAMPS) blockedTimestampQueue.poll()
            when (blockReason) {
                AdBlockReason.ADS -> adsBlocked.incrementAndGet()
                AdBlockReason.TRACKER -> trackersBlocked.incrementAndGet()
                AdBlockReason.MALWARE -> malwareBlocked.incrementAndGet()
                AdBlockReason.PHISHING -> phishingBlocked.incrementAndGet()
                AdBlockReason.TELEMETRY -> telemetryBlocked.incrementAndGet()
                AdBlockReason.CUSTOM_RULE -> customRuleBlocked.incrementAndGet()
                AdBlockReason.NONE -> {
                    if (status == DnsQueryStatus.BLOCKED_AD || status == DnsQueryStatus.BLOCKED_HTTPS) {
                        adsBlocked.incrementAndGet()
                    } else {
                        customRuleBlocked.incrementAndGet()
                    }
                }
            }

            if (cleanDomain.isNotEmpty()) {
                val counter = blockedDomainMap.computeIfAbsent(cleanDomain) {
                    DomainCounter(domain = cleanDomain)
                }
                counter.hits.incrementAndGet()
                // Capture reason, display title and provenance atomically from the first
                // qualifying event. A later event (different list, path block, custom rule)
                // cannot replace any of the three.
                val qualifies = blockReason != AdBlockReason.NONE &&
                    (filterListName.isNotBlank() || provenance != AdBlockProvenance.UNKNOWN)
                if (!counter.classificationEstablished && qualifies) {
                    synchronized(counter) {
                        if (!counter.classificationEstablished) {
                            counter.reason = blockReason
                            counter.filterListName = filterListName
                            counter.provenance = provenance
                            counter.classificationEstablished = true
                        }
                    }
                }
                if (blockedDomainMap.size > 2048) {
                    trimLowestDomains()
                }
            }
        }

        val resolvedPkg = appPackage.trim().ifEmpty { "system" }
        val resolvedName = appName.trim().ifEmpty {
            if (resolvedPkg == "system") "System / VPN" else resolvedPkg
        }
        val appCounter = appStatMap.computeIfAbsent(resolvedPkg) {
            AppCounter(appPackage = resolvedPkg, appName = resolvedName)
        }
        if (appName.isNotBlank()) {
            appCounter.appName = appName
        }
        appCounter.totalRequests.incrementAndGet()
        if (isBlocked) {
            appCounter.blockedRequests.incrementAndGet()
        }

        // Publishing used to sort every domain and app on every single DNS packet, on the packet
        // loop's thread. It is now coalesced to at most one snapshot per PUBLISH_INTERVAL_MS with a
        // trailing flush, so counters still settle as soon as traffic pauses.
        requestSnapshotPublish()
        CpuDiagnosticEngine.recordTiming(CpuDiagnosticEngine.Component.ADBLOCK_RECORD_EVENT, System.nanoTime() - diagnosticStart)
        return currentHitCount
    }

    fun clear() {
        totalRequests.set(0L)
        totalBlockedRequests.set(0L)
        adsBlocked.set(0L)
        trackersBlocked.set(0L)
        malwareBlocked.set(0L)
        phishingBlocked.set(0L)
        telemetryBlocked.set(0L)
        customRuleBlocked.set(0L)
        blockedDomainMap.clear()
        appStatMap.clear()
        entryHitMap.clear()
        requestTimestampQueue.clear()
        blockedTimestampQueue.clear()
        _summaryFlow.value = AdAnalyticsSummary()
        _uiSummaryFlow.value = AdAnalyticsSummary()
        lastSnapshotPublishAtMs = System.currentTimeMillis()
    }

    /**
     * Publishes any coalesced snapshot immediately. Call before the tunnel stops so the dashboard
     * shows final numbers instead of the last tick.
     */
    fun flushSnapshot() {
        snapshotPublishPending.set(false)
        publishSnapshot()
    }

    /** Evicts the coldest filter-log entries without sorting the entire hit map. */
    private fun trimColdestHits() {
        // A min-heap keeps the 512 lowest-hit entries in O(n + k log k) time instead of sorting
        // every remembered entry on the event path.
        val coldest = selectLowest(
            items = ArrayList(entryHitMap.entries),
            count = HIT_MAP_EVICT_COUNT,
            comparator = compareBy { it.value.get() }
        )
        for (entry in coldest) {
            entryHitMap.remove(entry.key, entry.value)
        }
    }

    private fun trimLowestDomains() {
        val toRemove = selectLowest(
            items = ArrayList(blockedDomainMap.values),
            count = 512,
            comparator = compareBy { it.hits.get() }
        )
        for (item in toRemove) {
            blockedDomainMap.remove(item.domain)
        }
    }

    /** Returns the [count] smallest items using a bounded min-heap. */
    private fun <T> selectLowest(
        items: Collection<T>,
        count: Int,
        comparator: Comparator<T>
    ): List<T> {
        if (count <= 0 || items.isEmpty()) return emptyList()
        val heap = java.util.PriorityQueue(comparator.reversed())
        for (item in items) {
            if (heap.size < count) {
                heap.offer(item)
            } else if (comparator.compare(item, heap.peek()) < 0) {
                heap.poll()
                heap.offer(item)
            }
        }
        return heap.toList()
    }

    /** Returns the [count] largest items using a bounded min-heap. */
    private fun <T> selectHighest(
        items: Collection<T>,
        count: Int,
        comparator: Comparator<T>
    ): List<T> {
        if (count <= 0 || items.isEmpty()) return emptyList()
        val heap = java.util.PriorityQueue(comparator)
        for (item in items) {
            if (heap.size < count) {
                heap.offer(item)
            } else if (comparator.compare(item, heap.peek()) > 0) {
                heap.poll()
                heap.offer(item)
            }
        }
        return heap.toList()
    }

    /**
     * Coalesced copy of [summaryFlow] for the dashboard.
     *
     * Both flows are refreshed at most once per [PUBLISH_INTERVAL_MS] (with a trailing flush), so
     * counts settle accurately when traffic stops without recomposing the whole UI per packet.
     */
    private val _uiSummaryFlow = MutableStateFlow(AdAnalyticsSummary())
    val uiSummaryFlow: StateFlow<AdAnalyticsSummary> = _uiSummaryFlow.asStateFlow()

    @Volatile
    private var lastSnapshotPublishAtMs = 0L

    private val snapshotPublishPending = java.util.concurrent.atomic.AtomicBoolean(false)

    private val uiPublishExecutor = java.util.concurrent.Executors.newSingleThreadScheduledExecutor { r ->
        Thread(r, "ad-analytics-ui-publisher").apply { isDaemon = true }
    }

    private fun requestSnapshotPublish() {
        val now = System.currentTimeMillis()
        val elapsed = now - lastSnapshotPublishAtMs
        if (elapsed >= PUBLISH_INTERVAL_MS) {
            publishSnapshot(now)
            return
        }
        if (!snapshotPublishPending.compareAndSet(false, true)) return
        runCatching {
            uiPublishExecutor.schedule(
                {
                    snapshotPublishPending.set(false)
                    publishSnapshot(System.currentTimeMillis())
                },
                (PUBLISH_INTERVAL_MS - elapsed).coerceAtLeast(16L),
                java.util.concurrent.TimeUnit.MILLISECONDS
            )
        }
    }

    private fun publishSnapshot(nowMs: Long = System.currentTimeMillis()) {
        lastSnapshotPublishAtMs = nowMs
        // Select the published ten before building their view objects. Mapping first allocated a
        // TopDomainStat/TopAppStat for every remembered domain (up to 2048) once per second, only
        // to discard all but ten of them.
        val topDomains = selectHighest(
            items = blockedDomainMap.values,
            count = TOP_DOMAINS,
            comparator = compareBy { it.hits.get() }
        )
            .sortedByDescending { it.hits.get() }
            .map {
                TopDomainStat(
                    domain = it.domain,
                    hits = it.hits.get(),
                    blockReason = if (it.reason == AdBlockReason.NONE) AdBlockReason.ADS else it.reason,
                    filterListName = it.filterListName,
                    provenance = it.provenance
                )
            }

        val topApps = selectHighest(
            items = appStatMap.values,
            count = TOP_APPS,
            comparator = compareBy { it.totalRequests.get() }
        )
            .sortedByDescending { it.totalRequests.get() }
            .map {
                TopAppStat(
                    appPackage = it.appPackage,
                    appName = it.appName,
                    totalRequests = it.totalRequests.get(),
                    blockedRequests = it.blockedRequests.get()
                )
            }

        val summary = AdAnalyticsSummary(
            totalRequests = totalRequests.get(),
            totalBlockedRequests = totalBlockedRequests.get(),
            adsBlocked = adsBlocked.get(),
            trackersBlocked = trackersBlocked.get(),
            malwareBlocked = malwareBlocked.get(),
            phishingBlocked = phishingBlocked.get(),
            telemetryBlocked = telemetryBlocked.get(),
            customRuleBlocked = customRuleBlocked.get(),
            topBlockedDomains = topDomains,
            topApps = topApps,
            requestTimestamps = ArrayList(requestTimestampQueue),
            blockedTimestamps = ArrayList(blockedTimestampQueue)
        )
        _summaryFlow.value = summary
        _uiSummaryFlow.value = summary
    }
}
