package com.aistudio.netgate.service.dns

import com.aistudio.netgate.service.dns.CnameAliasCache
import com.aistudio.netgate.service.dns.CnameLink
import com.aistudio.netgate.service.dns.CnameObservation
import com.aistudio.netgate.service.dns.CnameObservationStatus
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

class CnameAliasCacheTest {

    @After
    fun tearDown() {
        CnameAliasCache.clear()
    }

    private fun observation(host: String, ttl: Long): CnameObservation =
        CnameObservation(
            queriedHost = host,
            status = CnameObservationStatus.OBSERVED,
            links = listOf(CnameLink(host, "target.$host", ttl)),
            chain = listOf(host, "target.$host"),
            finalTarget = "target.$host"
        )

    @Test
    fun `insert and retrieve an observation`() {
        val now = 1_000L
        val obs = observation("www.example.com", 60)
        assertTrue(CnameAliasCache.put("www.example.com", obs, now * 1_000_000_000L))
        assertEquals(obs, CnameAliasCache.get("www.example.com", now * 1_000_000_000L))
    }

    @Test
    fun `multi hop observation is stored and retrieved`() {
        val now = 1_000L
        val obs = CnameObservation(
            queriedHost = "www.example.com",
            status = CnameObservationStatus.OBSERVED,
            links = listOf(
                CnameLink("www.example.com", "edge.example.com", 300),
                CnameLink("edge.example.com", "origin.example.com", 120)
            ),
            chain = listOf("www.example.com", "edge.example.com", "origin.example.com"),
            finalTarget = "origin.example.com"
        )
        assertTrue(CnameAliasCache.put("www.example.com", obs, now * 1_000_000_000L))
        assertEquals(2, CnameAliasCache.get("www.example.com", now * 1_000_000_000L)!!.links.size)
    }

    @Test
    fun `expired observation is not served`() {
        val now = 1_000L
        val nanos = now * 1_000_000_000L
        assertTrue(CnameAliasCache.put("www.example.com", observation("www.example.com", 10), nanos))
        assertNull(CnameAliasCache.get("www.example.com", nanos + 11_000_000_000L))
    }

    @Test
    fun `entire chain expires when shortest link expires`() {
        val now = 1_000L
        val nanos = now * 1_000_000_000L
        val obs = CnameObservation(
            queriedHost = "www.example.com",
            status = CnameObservationStatus.OBSERVED,
            links = listOf(
                CnameLink("www.example.com", "edge.example.com", 100),
                CnameLink("edge.example.com", "origin.example.com", 5)
            ),
            chain = listOf("www.example.com", "edge.example.com", "origin.example.com"),
            finalTarget = "origin.example.com"
        )
        assertTrue(CnameAliasCache.put("www.example.com", obs, nanos))
        assertNull(CnameAliasCache.get("www.example.com", nanos + 6_000_000_000L))
    }

    @Test
    fun `changed chain replaces older observation`() {
        val now = 1_000L
        val nanos = now * 1_000_000_000L
        val first = observation("www.example.com", 60)
        val second = observation("www.example.com", 120).copy(finalTarget = "changed.example.com")
        assertTrue(CnameAliasCache.put("www.example.com", first, nanos))
        assertTrue(CnameAliasCache.put("www.example.com", second, nanos))
        assertEquals("changed.example.com", CnameAliasCache.get("www.example.com", nanos)!!.finalTarget)
    }

    @Test
    fun `invalidation removes an observation`() {
        val now = 1_000L
        val nanos = now * 1_000_000_000L
        assertTrue(CnameAliasCache.put("www.example.com", observation("www.example.com", 60), nanos))
        CnameAliasCache.invalidate("www.example.com")
        assertNull(CnameAliasCache.get("www.example.com", nanos))
    }

    @Test
    fun `capacity evicts older entries`() {
        val now = 1_000L
        val nanos = now * 1_000_000_000L
        for (index in 0 until CnameAliasCache.MAX_ENTRIES + 1) {
            assertTrue(
                CnameAliasCache.put("host$index.example.com", observation("host$index.example.com", 60), nanos)
            )
        }
        assertNull(CnameAliasCache.get("host0.example.com", nanos))
        assertEquals(CnameAliasCache.MAX_ENTRIES, CnameAliasCache.size())
    }

    @Test
    fun `none and unavailable observations are not cached`() {
        val now = 1_000L
        val nanos = now * 1_000_000_000L
        val none = CnameObservation(
            queriedHost = "none.example.com",
            status = CnameObservationStatus.NONE
        )
        val unavailable = CnameObservation(
            queriedHost = "unavailable.example.com",
            status = CnameObservationStatus.UNAVAILABLE
        )
        assertFalse(CnameAliasCache.put("none.example.com", none, nanos))
        assertFalse(CnameAliasCache.put("unavailable.example.com", unavailable, nanos))
        assertNull(CnameAliasCache.get("none.example.com", nanos))
        assertNull(CnameAliasCache.get("unavailable.example.com", nanos))
    }

    @Test
    fun `zero ttl is not cached`() {
        val now = 1_000L
        val nanos = now * 1_000_000_000L
        assertFalse(CnameAliasCache.put("zero.example.com", observation("zero.example.com", 0), nanos))
        assertNull(CnameAliasCache.get("zero.example.com", nanos))
    }

    @Test
    fun `concurrent reads and writes are safe`() {
        val threads = 8
        val perThread = 50
        val latch = CountDownLatch(threads)
        val executor = Executors.newFixedThreadPool(threads)
        repeat(threads) { threadIndex ->
            executor.submit {
                try {
                    repeat(perThread) { itemIndex ->
                        val host = "t$threadIndex-$itemIndex.example.com"
                        val now = 1_000L * 1_000_000_000L
                        CnameAliasCache.put(host, observation(host, 60), now)
                        CnameAliasCache.get(host, now)
                    }
                } finally {
                    latch.countDown()
                }
            }
        }
        assertTrue(latch.await(30, TimeUnit.SECONDS))
        executor.shutdown()
        assertTrue(executor.awaitTermination(30, TimeUnit.SECONDS))
        assertTrue(CnameAliasCache.size() <= CnameAliasCache.MAX_ENTRIES)
    }

    @Test
    fun `monotonic now value controls expiration`() {
        val host = "monotonic.example.com"
        val obs = observation(host, 10)
        val start = 5_000L * 1_000_000_000L
        assertTrue(CnameAliasCache.put(host, obs, start))
        assertNull(CnameAliasCache.get(host, start + 11_000_000_000L))
        assertTrue(CnameAliasCache.get(host, start + 5_000_000_000L) == null)
    }
}
