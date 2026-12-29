package com.aistudio.netgate.ui

import android.app.Application
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import com.aistudio.netgate.data.local.AdvancedPreferences
import com.aistudio.netgate.data.model.DnsResolverPingStatus
import com.aistudio.netgate.data.model.UpstreamDnsServer
import com.aistudio.netgate.data.network.DNS_BENCHMARK_PROVIDERS
import com.aistudio.netgate.data.network.DnsBenchmarkSample
import com.aistudio.netgate.data.network.DnsResolverBenchmarker
import com.aistudio.netgate.data.network.DnsResolverSampleProbe
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class DnsPingAllViewModelTest {

    private lateinit var app: Application
    private lateinit var vm: FirewallViewModel
    private lateinit var uiCollector: Job

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        runCatching {
            androidx.work.WorkManager.initialize(
                app,
                androidx.work.Configuration.Builder().build()
            )
        }
        runBlocking { AdvancedPreferences(app).setAutoCheckUpdates(false) }
        vm = FirewallViewModel(app)
        uiCollector = CoroutineScope(Dispatchers.Default).launch {
            vm.uiState.collect { }
        }
    }

    @After
    fun tearDown() {
        vm.cancelDnsPingAll()
        runCatching { uiCollector.cancel() }
    }

    @Test
    fun `ping all produces provider-specific results and fastest successful provider`() {
        val calls = mutableMapOf<UpstreamDnsServer, Int>()
        val samples = mapOf(
            UpstreamDnsServer.CLOUDFLARE_STANDARD to listOf(
                DnsBenchmarkSample.Success(30),
                DnsBenchmarkSample.Success(20),
                DnsBenchmarkSample.Success(10)
            ),
            UpstreamDnsServer.GOOGLE_DNS to listOf(
                DnsBenchmarkSample.Success(10),
                DnsBenchmarkSample.Success(8),
                DnsBenchmarkSample.Success(12)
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
                DnsBenchmarkSample.Success(14),
                DnsBenchmarkSample.Success(13)
            )
        )
        vm.dnsResolverBenchmarkerForTesting = DnsResolverBenchmarker(
            probe = DnsResolverSampleProbe { server, _ ->
                val index = calls.getOrDefault(server, 0)
                calls[server] = index + 1
                samples.getValue(server)[index]
            }
        )

        vm.pingAllDnsResolvers()
        assertTrue(waitFor { !vm.uiState.value.dnsPingAllState.isRunning && calls.size == samples.size && vm.uiState.value.dnsPingAllState.results.size == samples.size })

        val state = vm.uiState.value.dnsPingAllState
        assertFalse(state.isRunning)
        assertEquals(5, state.results.size)
        assertEquals(20, state.results.getValue(UpstreamDnsServer.CLOUDFLARE_STANDARD).medianLatencyMs)
        assertEquals(10, state.results.getValue(UpstreamDnsServer.GOOGLE_DNS).medianLatencyMs)
        assertEquals(14, state.results.getValue(UpstreamDnsServer.OPENDNS).medianLatencyMs)
        assertEquals(DnsResolverPingStatus.TIMEOUT, state.results.getValue(UpstreamDnsServer.QUAD9_SECURITY).status)
        assertNull(state.results.getValue(UpstreamDnsServer.QUAD9_SECURITY).medianLatencyMs)
        assertEquals(DnsResolverPingStatus.FAILED, state.results.getValue(UpstreamDnsServer.ADGUARD_DNS).status)
        assertNull(state.results.getValue(UpstreamDnsServer.ADGUARD_DNS).medianLatencyMs)
        assertEquals(UpstreamDnsServer.GOOGLE_DNS, state.fastestServer)
        assertEquals(3, calls.getValue(UpstreamDnsServer.CLOUDFLARE_STANDARD))
        assertEquals(3, calls.getValue(UpstreamDnsServer.GOOGLE_DNS))
        assertEquals(3, calls.getValue(UpstreamDnsServer.QUAD9_SECURITY))
        assertEquals(3, calls.getValue(UpstreamDnsServer.ADGUARD_DNS))
        assertEquals(3, calls.getValue(UpstreamDnsServer.OPENDNS))
    }

    @Test
    fun `a thrown provider error does not stop the remaining providers`() {
        val calls = mutableMapOf<UpstreamDnsServer, Int>()
        vm.dnsResolverBenchmarkerForTesting = DnsResolverBenchmarker(
            probe = DnsResolverSampleProbe { server, _ ->
                val index = calls.getOrDefault(server, 0)
                calls[server] = index + 1
                if (server == UpstreamDnsServer.GOOGLE_DNS) {
                    throw IllegalStateException("probe crashed")
                }
                DnsBenchmarkSample.Success(10)
            }
        )

        vm.pingAllDnsResolvers()
        assertTrue(
            waitFor {
                val state = vm.uiState.value.dnsPingAllState
                !state.isRunning && state.results[UpstreamDnsServer.OPENDNS]?.status == DnsResolverPingStatus.SUCCESS
            }
        )

        val state = vm.uiState.value.dnsPingAllState
        assertEquals(5, state.results.size)
        assertEquals(DnsResolverPingStatus.FAILED, state.results.getValue(UpstreamDnsServer.GOOGLE_DNS).status)
        assertNull(state.results.getValue(UpstreamDnsServer.GOOGLE_DNS).medianLatencyMs)
        listOf(
            UpstreamDnsServer.CLOUDFLARE_STANDARD,
            UpstreamDnsServer.QUAD9_SECURITY,
            UpstreamDnsServer.ADGUARD_DNS,
            UpstreamDnsServer.OPENDNS
        ).forEach { server ->
            assertEquals(DnsResolverPingStatus.SUCCESS, state.results.getValue(server).status)
            assertEquals(3, calls[server])
        }
        assertEquals(1, calls[UpstreamDnsServer.GOOGLE_DNS])
        assertFalse(state.results.values.any { it.status == DnsResolverPingStatus.TESTING })
    }

    @Test
    fun `ping all becomes running and shows testing progress before results complete`() {
        val started = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        vm.dnsResolverBenchmarkerForTesting = DnsResolverBenchmarker(
            probe = DnsResolverSampleProbe { _, _ ->
                started.complete(Unit)
                release.await()
                DnsBenchmarkSample.Success(10)
            }
        )

        vm.pingAllDnsResolvers()
        assertTrue(waitFor { started.isCompleted })
        assertTrue(waitFor { vm.uiState.value.dnsPingAllState.isRunning })
        assertTrue(
            waitFor {
                vm.uiState.value.dnsPingAllState.results[UpstreamDnsServer.CLOUDFLARE_STANDARD]?.status ==
                    DnsResolverPingStatus.TESTING
            }
        )
        assertNull(vm.uiState.value.dnsPingAllState.fastestServer)

        release.complete(Unit)
        assertTrue(waitFor { !vm.uiState.value.dnsPingAllState.isRunning })
        assertTrue(
            vm.uiState.value.dnsPingAllState.results.values.all {
                it.status == DnsResolverPingStatus.SUCCESS
            }
        )
    }

    @Test
    fun `repeated taps do not create an overlapping session`() {
        val starts = AtomicInteger(0)
        val release = CompletableDeferred<Unit>()
        vm.dnsResolverBenchmarkerForTesting = DnsResolverBenchmarker(
            probe = DnsResolverSampleProbe { _, _ ->
                starts.incrementAndGet()
                release.await()
                DnsBenchmarkSample.Success(10)
            }
        )

        vm.pingAllDnsResolvers()
        assertTrue(waitFor { vm.uiState.value.dnsPingAllState.isRunning })
        // Several taps while the session runs must be ignored.
        repeat(3) { vm.pingAllDnsResolvers() }
        assertEquals(1, starts.get())
        assertTrue(vm.uiState.value.dnsPingAllState.isRunning)

        release.complete(Unit)
        assertTrue(waitFor { !vm.uiState.value.dnsPingAllState.isRunning })
        assertEquals(DNS_BENCHMARK_PROVIDERS.size * 3, starts.get())
        // A later tap starts a new session.
        vm.pingAllDnsResolvers()
        assertTrue(waitFor { starts.get() > DNS_BENCHMARK_PROVIDERS.size * 3 })
        assertTrue(waitFor { !vm.uiState.value.dnsPingAllState.isRunning })
    }

    @Test
    fun `cancellation clears testing state and later session still works`() {
        val started = CompletableDeferred<Unit>()
        val cancelledFirstRun = AtomicInteger(0)
        vm.dnsResolverBenchmarkerForTesting = DnsResolverBenchmarker(
            probe = DnsResolverSampleProbe { _, _ ->
                if (cancelledFirstRun.getAndIncrement() == 0) {
                    started.complete(Unit)
                    awaitCancellation()
                }
                DnsBenchmarkSample.Success(10)
            }
        )

        vm.pingAllDnsResolvers()
        assertTrue(waitFor { vm.uiState.value.dnsPingAllState.isRunning })
        assertTrue(waitFor { started.isCompleted })
        assertTrue(
            waitFor {
                vm.uiState.value.dnsPingAllState.results[UpstreamDnsServer.CLOUDFLARE_STANDARD]?.status ==
                    DnsResolverPingStatus.TESTING
            }
        )

        vm.cancelDnsPingAll()
        assertTrue(waitFor { !vm.uiState.value.dnsPingAllState.isRunning })
        val cancelled = vm.uiState.value.dnsPingAllState
        assertNull(cancelled.fastestServer)
        assertEquals(
            DnsResolverPingStatus.NOT_TESTED,
            cancelled.results[UpstreamDnsServer.CLOUDFLARE_STANDARD]?.status
        )
        assertTrue(cancelled.results.values.none { it.status == DnsResolverPingStatus.TESTING })
        assertTrue(cancelled.results.values.all { it.medianLatencyMs == null })
    }

    @Test
    fun `benchmarking does not change the selected upstream provider`() {
        vm.selectUpstreamDns(UpstreamDnsServer.GOOGLE_DNS)
        assertTrue(
            waitFor {
                vm.uiState.value.preferences.selectedUpstreamDns == UpstreamDnsServer.GOOGLE_DNS
            }
        )
        val calls = mutableMapOf<UpstreamDnsServer, Int>()
        vm.dnsResolverBenchmarkerForTesting = DnsResolverBenchmarker(
            probe = DnsResolverSampleProbe { server, _ ->
                val index = calls.getOrDefault(server, 0)
                calls[server] = index + 1
                val latency = when {
                    server == UpstreamDnsServer.GOOGLE_DNS -> listOf(6, 4, 5)[index]
                    else -> 10
                }
                DnsBenchmarkSample.Success(latency)
            }
        )

        vm.pingAllDnsResolvers()
        assertTrue(
            waitFor {
                val state = vm.uiState.value.dnsPingAllState
                !state.isRunning && state.results.values.all { it.status == DnsResolverPingStatus.SUCCESS }
            }
        )
        assertEquals(
            UpstreamDnsServer.GOOGLE_DNS,
            vm.uiState.value.preferences.selectedUpstreamDns
        )
        assertEquals(
            UpstreamDnsServer.GOOGLE_DNS,
            vm.uiState.value.dnsPingAllState.fastestServer
        )
        assertEquals(
            UpstreamDnsServer.GOOGLE_DNS,
            vm.uiState.value.preferences.selectedUpstreamDns
        )
    }

    @Test
    fun `leaving the DNS screen cancels an active benchmark`() {
        val started = CompletableDeferred<Unit>()
        vm.dnsResolverBenchmarkerForTesting = DnsResolverBenchmarker(
            probe = DnsResolverSampleProbe { _, _ ->
                started.complete(Unit)
                awaitCancellation()
            }
        )
        vm.selectDestination(com.aistudio.netgate.data.model.AppDestination.DNS)
        vm.pingAllDnsResolvers()
        assertTrue(
            waitFor {
                started.isCompleted && vm.uiState.value.dnsPingAllState.isRunning
            }
        )

        vm.selectDestination(com.aistudio.netgate.data.model.AppDestination.FIREWALL)
        assertTrue(waitFor { !vm.uiState.value.dnsPingAllState.isRunning })
        val state = vm.uiState.value.dnsPingAllState
        assertNull(state.fastestServer)
        assertTrue(state.results.values.none { it.status == DnsResolverPingStatus.TESTING })
    }

    private fun waitFor(timeoutMs: Long = 10_000L, condition: () -> Boolean): Boolean {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            if (condition()) return true
            Thread.sleep(10)
        }
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        return condition()
    }
}
