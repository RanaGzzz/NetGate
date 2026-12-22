package com.aistudio.netgate.data.network

import com.aistudio.netgate.data.model.DnsResolverPingResult
import com.aistudio.netgate.data.model.DnsResolverPingStatus
import com.aistudio.netgate.data.model.UpstreamDnsServer
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DnsResolverBenchmarkTest {

    @Test
    fun `median uses the middle successful latency`() {
        assertEquals(20, medianLatencyMs(listOf(30, 10, 20)))
        assertEquals(25, medianLatencyMs(listOf(40, 10, 30, 20)))
        assertNull(medianLatencyMs(emptyList()))
    }

    @Test
    fun `benchmark providers use their own genuine resolver endpoints`() {
        val expected = mapOf(
            UpstreamDnsServer.CLOUDFLARE_STANDARD to "https://1.1.1.1/dns-query",
            UpstreamDnsServer.GOOGLE_DNS to "https://dns.google/dns-query",
            UpstreamDnsServer.QUAD9_SECURITY to "https://dns.quad9.net/dns-query",
            UpstreamDnsServer.OPENDNS to "https://doh.opendns.com/dns-query",
            UpstreamDnsServer.ADGUARD_DNS to "https://dns.adguard-dns.com/dns-query"
        )
        expected.forEach { (server, url) ->
            assertTrue("${server.name} must be included in Ping All", server in DNS_BENCHMARK_PROVIDERS)
            assertEquals(url, server.dohUrl)
        }
        // OpenDNS uses its own UDP endpoints as well.
        assertEquals("208.67.222.222", UpstreamDnsServer.OPENDNS.primaryUdpIp)
        assertEquals("208.67.220.220", UpstreamDnsServer.OPENDNS.secondaryUdpIp)
    }

    @Test
    fun `each provider receives its own result through its own endpoint`() = runBlocking {
        val probes = mutableListOf<Pair<UpstreamDnsServer, ByteArray>>()
        val latencies = mapOf(
            UpstreamDnsServer.CLOUDFLARE_STANDARD to listOf(
                DnsBenchmarkSample.Success(30),
                DnsBenchmarkSample.Success(10),
                DnsBenchmarkSample.Success(20)
            ),
            UpstreamDnsServer.GOOGLE_DNS to listOf(
                DnsBenchmarkSample.Success(9),
                DnsBenchmarkSample.Success(5),
                DnsBenchmarkSample.Success(7)
            ),
            UpstreamDnsServer.QUAD9_SECURITY to listOf(
                DnsBenchmarkSample.Timeout,
                DnsBenchmarkSample.Timeout,
                DnsBenchmarkSample.Timeout
            ),
            UpstreamDnsServer.ADGUARD_DNS to listOf(
                DnsBenchmarkSample.Failed("HTTP 503"),
                DnsBenchmarkSample.Failed("HTTP 503"),
                DnsBenchmarkSample.Failed("HTTP 503")
            ),
            UpstreamDnsServer.OPENDNS to listOf(
                DnsBenchmarkSample.Success(15),
                DnsBenchmarkSample.Failed("HTTP 502"),
                DnsBenchmarkSample.Success(13)
            )
        )
        val counts = mutableMapOf<UpstreamDnsServer, Int>()
        val benchmarker = DnsResolverBenchmarker(
            probe = DnsResolverSampleProbe { server, query ->
                probes += server to query
                val index = counts.getOrDefault(server, 0)
                counts[server] = index + 1
                latencies.getValue(server)[index]
            }
        )

        val results = DNS_BENCHMARK_PROVIDERS.associateWith { benchmarker.benchmarkProvider(it) }

        // Every provider got exactly three independent requests.
        DNS_BENCHMARK_PROVIDERS.forEach { server ->
            assertEquals(3, counts[server])
            assertEquals(server, results.getValue(server).server)
        }
        // Same lookup target and query bytes for every provider.
        val firstQuery = probes.first().second
        assertTrue(probes.all { it.second.contentEquals(firstQuery) })
        assertEquals(0x4E, firstQuery[0].toInt() and 0xFF)
        assertEquals(0x47, firstQuery[1].toInt() and 0xFF)
        assertEquals(1, firstQuery[5].toInt() and 0xFF)

        // Whether all samples succeed, some fail, or none succeed, the median is provider-specific.
        assertEquals(
            DnsResolverPingResult(
                server = UpstreamDnsServer.CLOUDFLARE_STANDARD,
                status = DnsResolverPingStatus.SUCCESS,
                medianLatencyMs = 20,
                sampleCount = 3,
                successfulSampleCount = 3
            ),
            results.getValue(UpstreamDnsServer.CLOUDFLARE_STANDARD)
        )
        assertEquals(7, results.getValue(UpstreamDnsServer.GOOGLE_DNS).medianLatencyMs)
        assertEquals(14, results.getValue(UpstreamDnsServer.OPENDNS).medianLatencyMs)
        assertEquals(2, results.getValue(UpstreamDnsServer.OPENDNS).successfulSampleCount)
        assertEquals(DnsResolverPingStatus.TIMEOUT, results.getValue(UpstreamDnsServer.QUAD9_SECURITY).status)
        assertNull(results.getValue(UpstreamDnsServer.QUAD9_SECURITY).medianLatencyMs)
        assertEquals(DnsResolverPingStatus.FAILED, results.getValue(UpstreamDnsServer.ADGUARD_DNS).status)
        assertNull(results.getValue(UpstreamDnsServer.ADGUARD_DNS).medianLatencyMs)

        assertEquals(UpstreamDnsServer.GOOGLE_DNS, selectFastestSuccessfulResolver(results))
    }

    @Test
    fun `failed and timed out providers never become fastest`() {
        val results = mapOf(
            UpstreamDnsServer.CLOUDFLARE_STANDARD to DnsResolverPingResult(
                UpstreamDnsServer.CLOUDFLARE_STANDARD,
                DnsResolverPingStatus.FAILED,
                medianLatencyMs = 1
            ),
            UpstreamDnsServer.GOOGLE_DNS to DnsResolverPingResult(
                UpstreamDnsServer.GOOGLE_DNS,
                DnsResolverPingStatus.TIMEOUT,
                medianLatencyMs = 2
            ),
            UpstreamDnsServer.QUAD9_SECURITY to DnsResolverPingResult(
                UpstreamDnsServer.QUAD9_SECURITY,
                DnsResolverPingStatus.SUCCESS,
                medianLatencyMs = 30
            )
        )
        // Only one successful provider exists, so there is no comparable fastest provider.
        assertNull(selectFastestSuccessfulResolver(results))

        val comparable = results + (
            UpstreamDnsServer.OPENDNS to DnsResolverPingResult(
                UpstreamDnsServer.OPENDNS,
                DnsResolverPingStatus.SUCCESS,
                medianLatencyMs = 40
            )
            )
        assertEquals(UpstreamDnsServer.QUAD9_SECURITY, selectFastestSuccessfulResolver(comparable))
    }

    @Test
    fun `missing results and failures never fabricate latency`() {
        val timeout = summarizeBenchmarkSamples(
            UpstreamDnsServer.CLOUDFLARE_STANDARD,
            listOf(DnsBenchmarkSample.Timeout, DnsBenchmarkSample.Timeout, DnsBenchmarkSample.Timeout)
        )
        assertEquals(DnsResolverPingStatus.TIMEOUT, timeout.status)
        assertNull(timeout.medianLatencyMs)
        assertEquals(0, timeout.successfulSampleCount)

        val failed = summarizeBenchmarkSamples(
            UpstreamDnsServer.GOOGLE_DNS,
            listOf(
                DnsBenchmarkSample.Failed("HTTP 503"),
                DnsBenchmarkSample.Failed("HTTP 503"),
                DnsBenchmarkSample.Failed("HTTP 503")
            )
        )
        assertEquals(DnsResolverPingStatus.FAILED, failed.status)
        assertNull(failed.medianLatencyMs)
        assertNotNull(failed.errorMessage)

        val partial = summarizeBenchmarkSamples(
            UpstreamDnsServer.QUAD9_SECURITY,
            listOf(
                DnsBenchmarkSample.Success(50),
                DnsBenchmarkSample.Timeout,
                DnsBenchmarkSample.Failed("reset")
            )
        )
        assertEquals(DnsResolverPingStatus.SUCCESS, partial.status)
        assertEquals(50, partial.medianLatencyMs)
        assertEquals(1, partial.successfulSampleCount)
        assertEquals(3, partial.sampleCount)

        val untested = summarizeBenchmarkSamples(UpstreamDnsServer.ADGUARD_DNS, emptyList())
        assertEquals(DnsResolverPingStatus.NOT_TESTED, untested.status)
        assertNull(untested.medianLatencyMs)
    }

    @Test
    fun `samples run sequentially without concurrent probes`() = runBlocking {
        val active = AtomicInteger(0)
        val maxActive = AtomicInteger(0)
        val benchmarker = DnsResolverBenchmarker(
            probe = DnsResolverSampleProbe { _, _ ->
                val now = active.incrementAndGet()
                maxActive.updateAndGet { maxOf(it, now) }
                delay(5)
                active.decrementAndGet()
                DnsBenchmarkSample.Success(10)
            }
        )

        val result = benchmarker.benchmarkProvider(UpstreamDnsServer.CLOUDFLARE_STANDARD)

        assertEquals(1, maxActive.get())
        assertEquals(10, result.medianLatencyMs)
        assertEquals(3, result.sampleCount)
    }

    @Test
    fun `cancellation stops the benchmark without a result`() = runBlocking {
        val secondSampleStarted = CompletableDeferred<Unit>()
        val calls = AtomicInteger(0)
        val benchmarker = DnsResolverBenchmarker(
            probe = DnsResolverSampleProbe { _, _ ->
                if (calls.incrementAndGet() == 2) {
                    secondSampleStarted.complete(Unit)
                    awaitCancellation()
                }
                DnsBenchmarkSample.Success(10)
            }
        )

        val job = async { benchmarker.benchmarkProvider(UpstreamDnsServer.CLOUDFLARE_STANDARD) }
        secondSampleStarted.await()
        job.cancelAndJoin()

        assertTrue(job.isCancelled)
        assertFalse(job.isCompleted && !job.isCancelled)
        assertEquals(2, calls.get())
    }
}
