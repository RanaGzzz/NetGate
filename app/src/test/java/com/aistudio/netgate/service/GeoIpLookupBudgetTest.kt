package com.aistudio.netgate.service

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

private fun geo(
    ip: String,
    isAuthoritative: Boolean = true
) = GeoLocationResult(
    ip = ip,
    countryCode = "US",
    countryName = "United States",
    regionName = "Region",
    ispOrOrg = "Org",
    isAuthoritative = isAuthoritative
)

/**
 * Bounded Geo-IP work: the cache cannot grow without limit, a failed lookup is not retried by the very
 * next connection, and only a fixed number of online lookups may run at once.
 */
class GeoIpCacheTest {

    @Test
    fun `the cache never grows past its bound`() {
        val cache = GeoIpCache(maxEntries = 4)
        (1..50).forEach { cache.put("203.0.113.$it", geo("203.0.113.$it")) }
        assertEquals("a long browsing session must not accumulate one entry per IP", 4, cache.size())
    }

    @Test
    fun `the least recently used entry is evicted first`() {
        val cache = GeoIpCache(maxEntries = 3)
        listOf("a", "b", "c").forEach { cache.put(it, geo(it)) }

        // Touching "a" must protect it; "b" is now the oldest access.
        assertNotNull(cache.get("a"))
        cache.put("d", geo("d"))

        assertNull("the least recently used entry goes first", cache.get("b"))
        assertNotNull(cache.get("a"))
        assertNotNull(cache.get("c"))
        assertNotNull(cache.get("d"))
        assertEquals(3, cache.size())
    }

    @Test
    fun `an unknown address misses and a stored one hits`() {
        val cache = GeoIpCache(maxEntries = 8)
        assertNull(cache.get("198.51.100.7"))
        cache.put("198.51.100.7", geo("198.51.100.7"))
        assertEquals("198.51.100.7", cache.get("198.51.100.7")?.ip)
    }

    @Test
    fun `clear empties the cache`() {
        val cache = GeoIpCache(maxEntries = 8)
        cache.put("a", geo("a"))
        cache.clear()
        assertEquals(0, cache.size())
    }
}

class GeoIpFailureCacheTest {

    private val ttlMs = 10 * 60_000L

    @Test
    fun `a fresh failure suppresses a repeat lookup`() {
        val failures = GeoIpFailureCache(ttlMs = ttlMs)
        failures.record("203.0.113.9", 1_000L)
        assertTrue(failures.isCoolingDown("203.0.113.9", 1_000L))
        assertTrue(failures.isCoolingDown("203.0.113.9", 1_000L + ttlMs - 1))
        assertFalse("an unrelated address is not affected", failures.isCoolingDown("203.0.113.10", 1_000L))
    }

    @Test
    fun `the cooldown expires`() {
        val failures = GeoIpFailureCache(ttlMs = ttlMs)
        failures.record("203.0.113.9", 1_000L)
        assertFalse(failures.isCoolingDown("203.0.113.9", 1_000L + ttlMs))
        assertFalse("the expired entry is dropped, not remembered", failures.isCoolingDown("203.0.113.9", 1_000L + ttlMs + 1))
    }

    @Test
    fun `a success forgets the failure immediately`() {
        val failures = GeoIpFailureCache(ttlMs = ttlMs)
        failures.record("203.0.113.9", 1_000L)
        failures.forget("203.0.113.9")
        assertFalse(failures.isCoolingDown("203.0.113.9", 1_001L))
    }

    @Test
    fun `a backwards clock does not pin the cooldown`() {
        val failures = GeoIpFailureCache(ttlMs = ttlMs)
        failures.record("203.0.113.9", 5_000L)
        assertFalse(
            "a restored clock must not disable lookups until the timestamp is reached",
            failures.isCoolingDown("203.0.113.9", 1_000L)
        )
    }

    @Test
    fun `the failure cache stays bounded`() {
        val failures = GeoIpFailureCache(maxEntries = 4, ttlMs = ttlMs)
        (1..50).forEach { failures.record("203.0.113.$it", 1_000L) }
        assertEquals(4, failures.size())
    }
}

class LookupConcurrencyLimiterTest {

    @Test
    fun `permits cap concurrent lookups and are returned`() {
        val limiter = LookupConcurrencyLimiter(maxConcurrent = 3)
        assertEquals(3, limiter.availablePermits)

        repeat(3) { assertTrue("permit ${it + 1} must be granted", limiter.tryAcquire()) }
        assertFalse("a fourth concurrent lookup is refused, not queued", limiter.tryAcquire())
        assertEquals(0, limiter.availablePermits)

        limiter.release()
        assertTrue("a returned permit admits the next lookup", limiter.tryAcquire())
        assertEquals(0, limiter.availablePermits)
    }

    @Test
    fun `the cap is shared across callers`() {
        val limiter = LookupConcurrencyLimiter(maxConcurrent = 4)
        val granted = java.util.concurrent.atomic.AtomicInteger(0)
        val threads = (1..8).map {
            Thread { if (limiter.tryAcquire()) granted.incrementAndGet() }
        }
        threads.forEach { it.start() }
        threads.forEach { it.join() }
        assertEquals("exactly the configured number of callers may proceed", 4, granted.get())
    }

    @Test(expected = IllegalArgumentException::class)
    fun `a zero limit is rejected`() {
        LookupConcurrencyLimiter(maxConcurrent = 0)
    }
}

class GeoIpResolverBudgetTest {

    @Before
    fun setUp() {
        GeoIpResolver.clearLookupState()
    }

    @After
    fun tearDown() {
        GeoIpResolver.clearLookupState()
    }

    @Test
    fun `a LAN address never needs a lookup`() {
        assertFalse(GeoIpResolver.shouldFetchOnline("192.168.1.10"))
        assertFalse(GeoIpResolver.shouldFetchOnline("10.0.0.2"))
        assertFalse(GeoIpResolver.shouldFetchOnline("127.0.0.1"))
        assertFalse(GeoIpResolver.shouldFetchOnline(""))
        assertNull(GeoIpResolver.lookupOnlineBlocking("192.168.1.10"))
    }

    @Test
    fun `an authoritative answer is not fetched again`() {
        val known = GeoIpResolver.resolveImmediate("9.9.9.9")
        assertTrue(known.isAuthoritative)
        assertFalse(
            "a cached authoritative answer must suppress the online lookup",
            GeoIpResolver.shouldFetchOnline("9.9.9.9")
        )
    }

    @Test
    fun `a heuristic answer still wants one lookup`() {
        val heuristic = GeoIpResolver.resolveImmediate("198.51.100.7", "example.de")
        assertFalse(heuristic.isAuthoritative)
        assertTrue(GeoIpResolver.shouldFetchOnline("198.51.100.7"))
        // The heuristic result is not cached, so repeated connections still see the pending state.
        assertEquals("DE", GeoIpResolver.resolveImmediate("198.51.100.7", "example.de").countryCode)
        assertEquals("a guess must never be cached as an answer", 0, GeoIpResolver.cachedEntryCount())
    }

    @Test
    fun `a refused lookup consumes no permit`() {
        assertEquals(GeoIpResolver.MAX_CONCURRENT_LOOKUPS, GeoIpResolver.availableLookupSlots())
        GeoIpResolver.lookupOnlineBlocking("192.168.1.10")
        assertEquals(
            "skipping a LAN address must not hold or leak a lookup slot",
            GeoIpResolver.MAX_CONCURRENT_LOOKUPS,
            GeoIpResolver.availableLookupSlots()
        )
    }
}
