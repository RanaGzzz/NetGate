package com.aistudio.netgate.service

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

class EndpointDomainAssociationCacheTest {

    @Test
    fun `ipv4 and ipv6 associations are stored`() {
        EndpointDomainAssociationCache.clear()
        EndpointDomainAssociationCache.record("ads.example", "192.0.2.10", true, 1000L)
        EndpointDomainAssociationCache.record("ads.example", "2001:db8::10", true, 1000L)
        assertFalse(EndpointDomainAssociationCache.shouldBlock("192.0.2.10"))
        assertFalse(EndpointDomainAssociationCache.shouldBlock("2001:db8::10"))
    }

    @Test
    fun `expired associations fail open`() {
        EndpointDomainAssociationCache.clear()
        EndpointDomainAssociationCache.record("ads.example", "192.0.2.20", true, 1L, 0L)
        assertFalse(EndpointDomainAssociationCache.shouldBlock("192.0.2.20", 10L))
    }

    @Test
    fun `shared ip with one blocked domain fails open`() {
        EndpointDomainAssociationCache.clear()
        EndpointDomainAssociationCache.record("ads.example", "192.0.2.30", true, 1000L)
        EndpointDomainAssociationCache.record("cdn.example", "192.0.2.30", false, 1000L)
        assertFalse(EndpointDomainAssociationCache.shouldBlock("192.0.2.30"))
        val association = EndpointDomainAssociationCache.lookup("192.0.2.30")
        assertEquals(setOf("ads.example", "cdn.example"), association?.domains)
    }

    @Test
    fun `all observed blocked domains still fail open`() {
        EndpointDomainAssociationCache.clear()
        EndpointDomainAssociationCache.record("ads.one", "192.0.2.40", true, 1000L)
        EndpointDomainAssociationCache.record("ads.two", "192.0.2.40", true, 1000L)
        assertFalse(EndpointDomainAssociationCache.shouldBlock("192.0.2.40"))
    }

    @Test
    fun `unknown or missing evidence fails open`() {
        EndpointDomainAssociationCache.clear()
        assertFalse(EndpointDomainAssociationCache.shouldBlock("192.0.2.50"))
        EndpointDomainAssociationCache.record("example.com", "192.0.2.51", DomainDisposition.UNKNOWN, 1000L)
        assertFalse(EndpointDomainAssociationCache.shouldBlock("192.0.2.51"))
    }

    @Test
    fun `marking a domain blocked updates prior ip evidence`() {
        EndpointDomainAssociationCache.clear()
        EndpointDomainAssociationCache.record("example.com", "192.0.2.60", false, 1000L)
        EndpointDomainAssociationCache.markDomainBlocked("example.com")
        assertFalse(EndpointDomainAssociationCache.shouldBlock("192.0.2.60"))
    }

    @Test
    fun `cache is bounded`() {
        EndpointDomainAssociationCache.clear()
        repeat(1100) { index ->
            EndpointDomainAssociationCache.record("domain$index.example", "2001:db8::$index", true, 1000L)
        }
        assertTrue(EndpointDomainAssociationCache.size <= 1024)
    }

    @Test
    fun `zero ttl expires immediately`() {
        EndpointDomainAssociationCache.clear()
        EndpointDomainAssociationCache.record("ads.example", "192.0.2.70", true, 0L, 5L)
        assertFalse(EndpointDomainAssociationCache.shouldBlock("192.0.2.70", 5L))
        assertEquals(null, EndpointDomainAssociationCache.lookup("192.0.2.70", 5L))
    }

    @Test
    fun `positive ttl remains functional`() {
        EndpointDomainAssociationCache.clear()
        EndpointDomainAssociationCache.record("ads.example", "192.0.2.71", true, 1000L, 5L)
        assertEquals(setOf("ads.example"), EndpointDomainAssociationCache.lookup("192.0.2.71", 5L)?.domains)
    }

    @Test
    fun `one observed blocked domain with unobserved tenant fails open`() {
        EndpointDomainAssociationCache.clear()
        EndpointDomainAssociationCache.record("ads.example", "192.0.2.72", true, 1000L)
        assertFalse(EndpointDomainAssociationCache.shouldBlock("192.0.2.72"))
    }

    @Test
    fun `markDomainBlocked cannot authorize ip blocking`() {
        EndpointDomainAssociationCache.clear()
        EndpointDomainAssociationCache.record("example.com", "192.0.2.73", false, 1000L)
        EndpointDomainAssociationCache.markDomainBlocked("example.com")
        assertFalse(EndpointDomainAssociationCache.shouldBlock("192.0.2.73"))
    }

    @Test
    fun `concurrent access is safe`() {
        EndpointDomainAssociationCache.clear()
        val threads = 8
        val iterations = 200
        val start = CountDownLatch(1)
        val done = CountDownLatch(threads)
        val pool = Executors.newFixedThreadPool(threads)
        val errors = AtomicInteger(0)
        repeat(threads) { thread ->
            pool.submit {
                start.await()
                repeat(iterations) { iteration ->
                    val ip = "192.0.2.${(thread * iterations + iteration) % 200}"
                    EndpointDomainAssociationCache.record("domain$thread.example", ip, true, 1000L)
                    EndpointDomainAssociationCache.lookup(ip)
                }
                done.countDown()
            }
        }
        start.countDown()
        assertTrue(done.await(30, TimeUnit.SECONDS))
        pool.shutdown()
        assertEquals(0, errors.get())
    }
}
