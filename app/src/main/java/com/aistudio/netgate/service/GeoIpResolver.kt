package com.aistudio.netgate.service

import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Semaphore

data class GeoLocationResult(
    val ip: String,
    val countryCode: String,
    val countryName: String,
    val regionName: String,
    val ispOrOrg: String,
    val isPrivateOrLan: Boolean = false,
    val isAuthoritative: Boolean = false
)

/**
 * Least-recently-used cache for geolocation answers, bounded by entry count.
 *
 * The resolver used to keep one entry per IP ever contacted for the life of the process, which grows
 * without limit on a device that browses for days. Access order is what gets evicted, so the hosts a
 * user actually keeps visiting survive and one-off CDN edges do not.
 */
internal class GeoIpCache(private val maxEntries: Int = 256, private val ttlMs: Long = 300_000L) {

    private data class CachedEntry(
        val result: GeoLocationResult,
        val expiresAtMs: Long
    )

    private val entries = object : LinkedHashMap<String, CachedEntry>(16, 0.75f, true) {
        override fun removeEldestEntry(
            eldest: MutableMap.MutableEntry<String, CachedEntry>
        ): Boolean = size > maxEntries
    }

    fun get(ip: String, nowMs: Long = System.currentTimeMillis()): GeoLocationResult? =
        synchronized(entries) {
            val cached = entries[ip] ?: return@synchronized null
            if (nowMs >= cached.expiresAtMs) {
                entries.remove(ip)
                null
            } else {
                cached.result
            }
        }

    fun put(ip: String, result: GeoLocationResult, nowMs: Long = System.currentTimeMillis()) {
        synchronized(entries) { entries[ip] = CachedEntry(result, nowMs + ttlMs) }
    }

    fun size(): Int = synchronized(entries) { entries.size }

    fun clear() {
        synchronized(entries) { entries.clear() }
    }
}

/**
 * Short-lived memory of lookups that just failed.
 *
 * A failed (or unparseable) lookup used to be retried by the very next connection to the same address,
 * so a host behind an unreachable edge cost a fresh 3 s HTTP attempt per page. A failure now
 * suppresses repeat attempts for [ttlMs]; the heuristic result stays on the row either way, and a real
 * answer is accepted as soon as the cooldown expires.
 */
internal class GeoIpFailureCache(
    private val maxEntries: Int = 128,
    private val ttlMs: Long = 10 * 60_000L
) {

    private val failedAtMs = object : LinkedHashMap<String, Long>(16, 0.75f, false) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Long>): Boolean =
            size > maxEntries
    }

    fun isCoolingDown(ip: String, nowMs: Long): Boolean {
        return synchronized(failedAtMs) {
            val failedAt = failedAtMs[ip] ?: return@synchronized false
            if (nowMs - failedAt < ttlMs && nowMs >= failedAt) {
                true
            } else {
                // Expired (or the clock moved backwards): forget it so the next attempt is allowed.
                failedAtMs.remove(ip)
                false
            }
        }
    }

    fun record(ip: String, nowMs: Long) {
        synchronized(failedAtMs) { failedAtMs[ip] = nowMs }
    }

    fun forget(ip: String) {
        synchronized(failedAtMs) { failedAtMs.remove(ip) }
    }

    fun size(): Int = synchronized(failedAtMs) { failedAtMs.size }

    fun clear() {
        synchronized(failedAtMs) { failedAtMs.clear() }
    }
}

/**
 * Caps how many online lookups may hold an HTTP connection at once.
 *
 * Every connection event launched its own coroutine with its own `HttpURLConnection`, so a page with
 * 150 first-seen hosts opened as many bounded-timeout sockets on `Dispatchers.IO` and saturated it.
 * The callers are fire-and-forget: when the limit is already reached the lookup is dropped instead of
 * queued, because the row keeps its heuristic country and the next connection to that address retries.
 */
internal class LookupConcurrencyLimiter(private val maxConcurrent: Int = 4) {

    init {
        require(maxConcurrent > 0) { "maxConcurrent must be positive" }
    }

    private val permits = Semaphore(maxConcurrent)

    /** True when a lookup slot was taken; the caller must [release] it in a `finally`. */
    fun tryAcquire(): Boolean = permits.tryAcquire()

    fun release() {
        permits.release()
    }

    val availablePermits: Int
        get() = permits.availablePermits()
}

object GeoIpResolver {

    /** Upper bound on remembered IPs; see [GeoIpCache]. */
    internal const val MAX_CACHE_ENTRIES = 256

    /** Upper bound on simultaneous online lookups; see [LookupConcurrencyLimiter]. */
    internal const val MAX_CONCURRENT_LOOKUPS = 4

    private const val CONNECT_TIMEOUT_MS = 3_000
    private const val READ_TIMEOUT_MS = 3_000

    private val cache = GeoIpCache(MAX_CACHE_ENTRIES)
    private val failures = GeoIpFailureCache()
    private val limiter = LookupConcurrencyLimiter(MAX_CONCURRENT_LOOKUPS)
    private val inFlight = ConcurrentHashMap.newKeySet<String>()

    private val KNOWN_INFRA_IPS: Map<String, GeoLocationResult> = mapOf(
        "1.1.1.1" to GeoLocationResult("1.1.1.1", "US", "United States", "Global Anycast", "Cloudflare, Inc.", isAuthoritative = true),
        "1.0.0.1" to GeoLocationResult("1.0.0.1", "US", "United States", "Global Anycast", "Cloudflare, Inc.", isAuthoritative = true),
        "1.1.1.2" to GeoLocationResult("1.1.1.2", "US", "United States", "Security Anycast", "Cloudflare, Inc.", isAuthoritative = true),
        "1.1.1.3" to GeoLocationResult("1.1.1.3", "US", "United States", "Family Anycast", "Cloudflare, Inc.", isAuthoritative = true),
        "8.8.8.8" to GeoLocationResult("8.8.8.8", "US", "United States", "Mountain View, CA", "Google LLC", isAuthoritative = true),
        "8.8.4.4" to GeoLocationResult("8.8.4.4", "US", "United States", "Mountain View, CA", "Google LLC", isAuthoritative = true),
        "9.9.9.9" to GeoLocationResult("9.9.9.9", "CH", "Switzerland", "Zurich Anycast", "Quad9 Foundation", isAuthoritative = true),
        "149.112.112.112" to GeoLocationResult("149.112.112.112", "CH", "Switzerland", "Zurich Anycast", "Quad9 Foundation", isAuthoritative = true),
        "94.140.14.14" to GeoLocationResult("94.140.14.14", "CY", "Cyprus", "Limassol", "AdGuard Software", isAuthoritative = true),
        "94.140.15.15" to GeoLocationResult("94.140.15.15", "CY", "Cyprus", "Limassol", "AdGuard Software", isAuthoritative = true),
        "208.67.222.222" to GeoLocationResult("208.67.222.222", "US", "United States", "San Francisco, CA", "Cisco OpenDNS", isAuthoritative = true)
    )

    private val CCTLD_HINTS: Map<String, Pair<String, String>> = mapOf(
        "us" to ("US" to "United States"),
        "uk" to ("GB" to "United Kingdom"),
        "de" to ("DE" to "Germany"),
        "fr" to ("FR" to "France"),
        "jp" to ("JP" to "Japan"),
        "ca" to ("CA" to "Canada"),
        "au" to ("AU" to "Australia"),
        "in" to ("IN" to "India"),
        "pk" to ("PK" to "Pakistan"),
        "cn" to ("CN" to "China"),
        "ru" to ("RU" to "Russia"),
        "br" to ("BR" to "Brazil"),
        "nl" to ("NL" to "Netherlands"),
        "sg" to ("SG" to "Singapore"),
        "ae" to ("AE" to "United Arab Emirates"),
        "sa" to ("SA" to "Saudi Arabia"),
        "kr" to ("KR" to "South Korea"),
        "it" to ("IT" to "Italy"),
        "es" to ("ES" to "Spain"),
        "ch" to ("CH" to "Switzerland"),
        "se" to ("SE" to "Sweden"),
        "no" to ("NO" to "Norway"),
        "pl" to ("PL" to "Poland"),
        "tr" to ("TR" to "Turkey"),
        "id" to ("ID" to "Indonesia")
    )

    fun resolveImmediate(remoteIp: String, domain: String = ""): GeoLocationResult {
        val cleanIp = remoteIp.trim()
        if (cleanIp.isNotEmpty()) {
            cache.get(cleanIp)?.let { return it }
            KNOWN_INFRA_IPS[cleanIp]?.let {
                cache.put(cleanIp, it)
                return it
            }
            if (isPrivateOrLocalIp(cleanIp)) {
                val localResult = GeoLocationResult(
                    ip = cleanIp,
                    countryCode = "LAN",
                    countryName = "Local Network",
                    regionName = "Private Subnet",
                    ispOrOrg = "Device / Router",
                    isPrivateOrLan = true,
                    isAuthoritative = true
                )
                cache.put(cleanIp, localResult)
                return localResult
            }
        }

        // Quick heuristic from well-known platform/ccTLD suffixes while live GeoIP loads
        val cleanDomain = domain.trim().lowercase()
        val tld = cleanDomain.substringAfterLast('.', "")
        CCTLD_HINTS[tld]?.let { (code, country) ->
            return GeoLocationResult(
                ip = cleanIp,
                countryCode = code,
                countryName = country,
                regionName = "ccTLD .$tld",
                ispOrOrg = inferOrgHint(cleanDomain),
                isAuthoritative = false
            )
        }

        val orgHint = inferOrgHint(cleanDomain)
        if (orgHint.isNotBlank()) {
            return GeoLocationResult(
                ip = cleanIp,
                countryCode = "US",
                countryName = "United States",
                regionName = "Global CDN / Edge",
                ispOrOrg = orgHint,
                isAuthoritative = false
            )
        }

        return GeoLocationResult(
            ip = cleanIp,
            countryCode = "??",
            countryName = if (cleanIp.isBlank()) "DNS Lookup" else "Resolving…",
            regionName = if (cleanIp.isBlank()) "Pending IP" else cleanIp,
            ispOrOrg = "",
            isAuthoritative = false
        )
    }

    /**
     * Whether [ip] needs a network lookup.
     *
     * False for LAN addresses, for an answer already cached as authoritative, and while a recent
     * failure is still cooling down — so a page that keeps reconnecting to the same unreachable host
     * does not keep re-querying it.
     */
    fun shouldFetchOnline(ip: String, nowMs: Long = System.currentTimeMillis()): Boolean {
        if (ip.isBlank()) return false
        if (isPrivateOrLocalIp(ip)) return false
        val existing = cache.get(ip)
        if (existing != null && existing.isAuthoritative) return false
        if (failures.isCoolingDown(ip, nowMs)) return false
        return true
    }

    fun lookupOnlineBlocking(ip: String): GeoLocationResult? {
        val cleanIp = ip.trim()
        if (cleanIp.isBlank() || isPrivateOrLocalIp(cleanIp)) return null
        cache.get(cleanIp)?.takeIf { it.isAuthoritative }?.let { return it }
        if (failures.isCoolingDown(cleanIp, System.currentTimeMillis())) return null
        // Another thread is already asking about this address; its answer will be cached.
        if (!inFlight.add(cleanIp)) return null
        if (!limiter.tryAcquire()) {
            // Saturated: drop this attempt rather than queue a socket behind the limit. The row keeps
            // its heuristic country and a later connection to the same address retries.
            inFlight.remove(cleanIp)
            return null
        }

        var conn: HttpURLConnection? = null
        return try {
            val url = URL("https://ipwho.is/$cleanIp")
            val connection = (url.openConnection() as HttpURLConnection).apply {
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                requestMethod = "GET"
                setRequestProperty("Accept", "application/json")
                setRequestProperty("User-Agent", "NetGate-Android/1.0")
            }
            conn = connection
            val code = connection.responseCode
            if (code !in 200..299) {
                failures.record(cleanIp, System.currentTimeMillis())
                return null
            }
            val body = connection.inputStream.bufferedReader().use { it.readText() }
            val parsed = parseGeoJson(cleanIp, body)
            if (parsed != null) {
                cache.put(cleanIp, parsed)
                failures.forget(cleanIp)
            } else {
                failures.record(cleanIp, System.currentTimeMillis())
            }
            parsed
        } catch (_: Exception) {
            // Timeout, DNS failure, TLS failure, malformed body: remember it so the next connection
            // does not immediately pay the same 3 s timeout again.
            failures.record(cleanIp, System.currentTimeMillis())
            null
        } finally {
            // The connection used to stay open on any failure path (only the success and non-2xx
            // paths disconnected), leaking a socket until the GC collected it.
            runCatching { conn?.disconnect() }
            limiter.release()
            inFlight.remove(cleanIp)
        }
    }

    /** Drops cached answers and failure cooldowns; in-flight lookups finish normally. */
    fun clearCache() {
        cache.clear()
        failures.clear()
    }

    /** Test seam: forget every cached answer, cooldown and in-flight marker. */
    internal fun clearLookupState() {
        clearCache()
        inFlight.clear()
    }

    /** Test seam: number of cached answers. */
    internal fun cachedEntryCount(): Int = cache.size()

    /** Test seam: number of currently-free lookup slots. */
    internal fun availableLookupSlots(): Int = limiter.availablePermits

    fun parseGeoJson(ip: String, jsonText: String): GeoLocationResult? {
        return runCatching {
            val obj = JSONObject(jsonText)
            if (obj.has("success") && !obj.optBoolean("success", true)) {
                return null
            }
            val countryCode = obj.optString("country_code", "").trim().uppercase()
                .ifBlank { "??" }
            val countryName = obj.optString("country", "").trim()
                .ifBlank { "Unknown Country" }
            val city = obj.optString("city", "").trim()
            val region = obj.optString("region", "").trim()
            val regionDisplay = when {
                city.isNotBlank() && region.isNotBlank() && !city.equals(region, ignoreCase = true) ->
                    "$city, $region"
                region.isNotBlank() -> region
                city.isNotBlank() -> city
                else -> "Network Edge"
            }
            val connectionObj = obj.optJSONObject("connection")
            val org = connectionObj?.optString("org", "")?.trim().orEmpty()
                .ifBlank { connectionObj?.optString("isp", "")?.trim().orEmpty() }
                .ifBlank { obj.optString("org", "").trim() }

            GeoLocationResult(
                ip = ip,
                countryCode = countryCode,
                countryName = countryName,
                regionName = regionDisplay,
                ispOrOrg = org,
                isPrivateOrLan = false,
                isAuthoritative = true
            )
        }.getOrNull()
    }

    fun isPrivateOrLocalIp(ip: String): Boolean {
        val clean = ip.trim().lowercase()
        if (clean.isEmpty()) return false
        if (clean == "0.0.0.0" || clean == "::" || clean == "::1" || clean.startsWith("127.")) return true
        if (clean.startsWith("10.") || clean.startsWith("192.168.") || clean.startsWith("169.254.")) return true
        if (clean.startsWith("172.")) {
            val secondOctet = clean.removePrefix("172.").substringBefore('.').toIntOrNull()
            if (secondOctet != null && secondOctet in 16..31) return true
        }
        if (clean.startsWith("fe80:") || clean.startsWith("fc00:") || clean.startsWith("fd00:")) return true
        return false
    }

    private fun inferOrgHint(domain: String): String {
        return when {
            domain.endsWith("google.com") || domain.endsWith("googleapis.com") || domain.endsWith("gstatic.com") || domain.endsWith("youtube.com") ->
                "Google LLC"
            domain.endsWith("cloudflare.com") || domain.endsWith("cloudflare-dns.com") ->
                "Cloudflare, Inc."
            domain.endsWith("facebook.com") || domain.endsWith("instagram.com") || domain.endsWith("whatsapp.net") || domain.endsWith("fbcdn.net") ->
                "Meta Platforms"
            domain.endsWith("microsoft.com") || domain.endsWith("live.com") || domain.endsWith("bing.com") || domain.endsWith("office.com") ->
                "Microsoft Corp."
            domain.endsWith("amazonaws.com") || domain.endsWith("amazon.com") ->
                "Amazon AWS"
            domain.endsWith("apple.com") || domain.endsWith("icloud.com") ->
                "Apple Inc."
            domain.endsWith("github.com") || domain.endsWith("githubusercontent.com") ->
                "GitHub / Microsoft"
            else -> ""
        }
    }
}
