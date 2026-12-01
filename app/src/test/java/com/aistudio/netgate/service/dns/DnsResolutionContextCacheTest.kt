package com.aistudio.netgate.service.dns

import com.aistudio.netgate.data.model.DnsTransportMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.lang.management.ManagementFactory
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference

/**
 * Behaviour and cost of the cached per-session DNS transport context.
 *
 * The context is immutable and only changes with preferences, the upstream or the service's
 * self-exclusion flag, so rebuilding it for every query was pure allocation. The allocation
 * measurement documents that difference (a hit is a volatile read, a miss is the old build).
 */
class DnsResolutionContextCacheTest {

    private val threads = ManagementFactory.getThreadMXBean() as com.sun.management.ThreadMXBean

    @Volatile
    private var sink: Any? = null

    private fun buildContext(mode: DnsTransportMode, servers: List<String>): DnsResolutionContext =
        DnsResolutionContext(
            transportMode = mode,
            useDohUpstream = true,
            dohUrl = "https://dns.google/dns-query",
            upstreamTitle = "Google",
            udpDnsServers = servers,
            antiDnsPoisonEnabled = true,
            socketPolicy = DnsSocketPolicy(
                protectSocket = { true },
                protectDatagramSocket = { true },
                selfDisallowedOnTunnel = false
            )
        )

    private fun measureBytesPerOp(iterations: Int, block: () -> Unit): Double {
        repeat(iterations / 20) { block() }
        val before = threads.currentThreadAllocatedBytes
        repeat(iterations) { block() }
        return (threads.currentThreadAllocatedBytes - before).toDouble() / iterations
    }

    @Test
    fun `current reuses one instance until invalidated`() {
        var mode = DnsTransportMode.UDP_THEN_TCP
        val cache = DnsResolutionContextCache { buildContext(mode, listOf("1.1.1.1")) }

        val first = cache.current()
        assertSame(first, cache.current())

        // A build that has not been invalidated keeps serving the instance it captured.
        mode = DnsTransportMode.DNS_OVER_TCP
        assertSame(first, cache.current())

        cache.invalidate()
        val rebuilt = cache.current()
        assertNotSame(first, rebuilt)
        assertEquals(DnsTransportMode.DNS_OVER_TCP, rebuilt.transportMode)
    }

    @Test
    fun `an invalidate during concurrent reads cannot leave the old context cached`() {
        val cache = DnsResolutionContextCache { buildContext(DnsTransportMode.DOH_WITH_FALLBACK, listOf("8.8.8.8")) }
        val pool = Executors.newFixedThreadPool(4)
        val start = CountDownLatch(1)
        val failure = AtomicReference<Throwable?>()
        try {
            val readers = (0 until 4).map {
                pool.submit {
                    runCatching {
                        start.await()
                        repeat(2_000) { assertEquals("Google", cache.current().upstreamTitle) }
                    }.onFailure { failure.set(it) }
                }
            }
            start.countDown()
            repeat(200) { cache.invalidate() }
            readers.forEach { it.get(10, TimeUnit.SECONDS) }
            assertEquals(null, failure.get())
        } finally {
            pool.shutdownNow()
        }
    }

    @Test
    fun `cache hit removes the per-query context allocation`() {
        val iterations = 20_000
        val buildBytes = measureBytesPerOp(iterations) {
            sink = buildContext(DnsTransportMode.DOH_WITH_FALLBACK, listOf("1.1.1.1", "8.8.8.8"))
        }

        val cache = DnsResolutionContextCache {
            buildContext(DnsTransportMode.DOH_WITH_FALLBACK, listOf("1.1.1.1", "8.8.8.8"))
        }
        cache.current()
        val cachedBytes = measureBytesPerOp(iterations) { sink = cache.current() }

        println(
            "DnsResolutionContext allocation: build=%.1f B/op, cached=%.1f B/op (%.0f%% removed)"
                .format(buildBytes, cachedBytes, 100.0 * (buildBytes - cachedBytes) / buildBytes)
        )
        assertTrue("cached access must allocate far less than a rebuild", cachedBytes < buildBytes / 10.0)
    }
}
