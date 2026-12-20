package com.aistudio.netgate.data.network

import com.aistudio.netgate.data.model.DnsResolverPingResult
import com.aistudio.netgate.data.model.DnsResolverPingStatus
import com.aistudio.netgate.data.model.UpstreamDnsServer
import com.aistudio.netgate.service.dns.DnsRecordType
import com.aistudio.netgate.service.dns.DnsResponseBuilder
import java.io.Closeable
import java.io.InterruptedIOException
import java.net.SocketTimeoutException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume

/** Number of independent DNS requests sent to each provider per user tap. */
const val DNS_BENCHMARK_SAMPLE_COUNT = 3

/** Upper bound for one DoH request (connect, read, write and whole call). */
const val DNS_BENCHMARK_SAMPLE_TIMEOUT_MS = 2_000L

/** Same lookup target for every provider and every sample. */
const val DNS_BENCHMARK_TARGET = "example.com"

const val DNS_BENCHMARK_TRANSACTION_ID = 0x4E47

/**
 * Providers compared by the Ping All DNS action. Each one is queried at its own DoH endpoint
 * with the same wireformat query, so every result is a genuine provider-specific DNS response.
 */
val DNS_BENCHMARK_PROVIDERS: List<UpstreamDnsServer> = listOf(
    UpstreamDnsServer.CLOUDFLARE_STANDARD,
    UpstreamDnsServer.QUAD9_SECURITY,
    UpstreamDnsServer.ADGUARD_DNS,
    UpstreamDnsServer.GOOGLE_DNS,
    UpstreamDnsServer.OPENDNS
)

/** Result of one DNS request. Failures are never converted into a latency. */
sealed interface DnsBenchmarkSample {
    data class Success(val latencyMs: Int) : DnsBenchmarkSample
    data object Timeout : DnsBenchmarkSample
    data class Failed(val message: String) : DnsBenchmarkSample
}

fun interface DnsResolverSampleProbe {
    suspend fun measure(server: UpstreamDnsServer, query: ByteArray): DnsBenchmarkSample
}

/** Median of successful latencies; null when there are no successful samples. */
fun medianLatencyMs(samples: List<Int>): Int? {
    if (samples.isEmpty()) return null
    val sorted = samples.sorted()
    val middle = sorted.size / 2
    return if (sorted.size % 2 == 1) {
        sorted[middle]
    } else {
        ((sorted[middle - 1].toLong() + sorted[middle].toLong()) / 2L).toInt()
    }
}

/** Builds the provider result from genuine samples. A provider with no success is never given a latency. */
fun summarizeBenchmarkSamples(
    server: UpstreamDnsServer,
    samples: List<DnsBenchmarkSample>
): DnsResolverPingResult {
    if (samples.isEmpty()) return DnsResolverPingResult(server)
    val successes = samples.mapNotNull { (it as? DnsBenchmarkSample.Success)?.latencyMs }
    if (successes.isNotEmpty()) {
        return DnsResolverPingResult(
            server = server,
            status = DnsResolverPingStatus.SUCCESS,
            medianLatencyMs = medianLatencyMs(successes),
            sampleCount = samples.size,
            successfulSampleCount = successes.size
        )
    }
    val timedOut = samples.any { it is DnsBenchmarkSample.Timeout }
    val message = (samples.firstOrNull { it is DnsBenchmarkSample.Failed } as? DnsBenchmarkSample.Failed)?.message
    return DnsResolverPingResult(
        server = server,
        status = if (timedOut) DnsResolverPingStatus.TIMEOUT else DnsResolverPingStatus.FAILED,
        medianLatencyMs = null,
        sampleCount = samples.size,
        successfulSampleCount = 0,
        errorMessage = if (timedOut) "Timed out after ${DNS_BENCHMARK_SAMPLE_TIMEOUT_MS} ms" else message
    )
}

/**
 * Returns the fastest successful provider only when at least two providers have comparable
 * successful measurements. Failed, timed-out and missing providers are never selected.
 */
fun selectFastestSuccessfulResolver(
    results: Map<UpstreamDnsServer, DnsResolverPingResult>,
    order: List<UpstreamDnsServer> = DNS_BENCHMARK_PROVIDERS
): UpstreamDnsServer? {
    val measured = order.mapNotNull { server ->
        val result = results[server] ?: return@mapNotNull null
        val latency = result.medianLatencyMs ?: return@mapNotNull null
        if (result.status != DnsResolverPingStatus.SUCCESS) return@mapNotNull null
        server to latency
    }
    if (measured.size < 2) return null
    val orderIndex = order.withIndex().associate { (index, server) -> server to index }
    return measured.minWithOrNull(
        compareBy<Pair<UpstreamDnsServer, Int>>({ it.second }, { orderIndex[it.first] ?: Int.MAX_VALUE })
    )?.first
}

/**
 * Runs one Ping All session sequentially through [probe]. Sequential execution avoids
 * concurrent-test interference, and every provider keeps its own result.
 */
class DnsResolverBenchmarker(
    private val probe: DnsResolverSampleProbe = OkHttpDnsResolverProbe(),
    private val samplesPerProvider: Int = DNS_BENCHMARK_SAMPLE_COUNT
) : Closeable {

    suspend fun benchmarkProvider(server: UpstreamDnsServer): DnsResolverPingResult {
        val query = buildBenchmarkQuery()
        val samples = ArrayList<DnsBenchmarkSample>(samplesPerProvider)
        repeat(samplesPerProvider) {
            currentCoroutineContext().ensureActive()
            samples += probe.measure(server, query)
        }
        return summarizeBenchmarkSamples(server, samples)
    }

    override fun close() {
        (probe as? Closeable)?.close()
    }
}

/** Same query for every provider and sample: example.com A over RFC 8484 POST. */
fun buildBenchmarkQuery(): ByteArray = DnsResponseBuilder.buildQueryPayload(
    domain = DNS_BENCHMARK_TARGET,
    qType = DnsRecordType.A,
    transactionId = DNS_BENCHMARK_TRANSACTION_ID
)

/** Genuine DoH probe against [UpstreamDnsServer.dohUrl]; never uses ICMP ping. */
class OkHttpDnsResolverProbe(
    private val timeoutMs: Long = DNS_BENCHMARK_SAMPLE_TIMEOUT_MS
) : DnsResolverSampleProbe, Closeable {

    private val dnsMediaType = "application/dns-message".toMediaType()

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(timeoutMs, TimeUnit.MILLISECONDS)
            .readTimeout(timeoutMs, TimeUnit.MILLISECONDS)
            .writeTimeout(timeoutMs, TimeUnit.MILLISECONDS)
            .callTimeout(timeoutMs, TimeUnit.MILLISECONDS)
            .retryOnConnectionFailure(false)
            .build()
    }

    override suspend fun measure(server: UpstreamDnsServer, query: ByteArray): DnsBenchmarkSample {
        val endpoint = server.dohUrl.trim()
        if (endpoint.isEmpty()) return DnsBenchmarkSample.Failed("No DoH endpoint configured")
        val request = runCatching {
            Request.Builder()
                .url(endpoint)
                .header("Accept", "application/dns-message")
                .post(query.toRequestBody(dnsMediaType))
                .build()
        }.getOrNull() ?: return DnsBenchmarkSample.Failed("Invalid DoH endpoint: $endpoint")

        val call = client.newCall(request)
        val startNs = System.nanoTime()
        return suspendCancellableCoroutine { continuation ->
            continuation.invokeOnCancellation { runCatching { call.cancel() } }
            call.enqueue(object : Callback {
                override fun onFailure(call: Call, e: java.io.IOException) {
                    if (!continuation.isActive) return
                    continuation.resume(failureSample(e))
                }

                override fun onResponse(call: Call, response: Response) {
                    val outcome = runCatching {
                        response.use { res -> evaluateResponse(res, query, startNs) }
                    }.getOrElse { failureSample(it) }
                    if (continuation.isActive) continuation.resume(outcome)
                }
            })
        }
    }

    private fun evaluateResponse(response: Response, query: ByteArray, startNs: Long): DnsBenchmarkSample {
        if (!response.isSuccessful) return DnsBenchmarkSample.Failed("HTTP ${response.code}")
        val body = response.body ?: return DnsBenchmarkSample.Failed("Empty response")
        val bytes = body.bytes()
        if (!isValidDnsResponse(query, bytes)) return DnsBenchmarkSample.Failed("Invalid DNS response")
        val elapsedMs = ((System.nanoTime() - startNs) / 1_000_000L).toInt().coerceAtLeast(1)
        return DnsBenchmarkSample.Success(elapsedMs)
    }

    private fun failureSample(error: Throwable): DnsBenchmarkSample {
        return if (error.isTimeout()) {
            DnsBenchmarkSample.Timeout
        } else {
            DnsBenchmarkSample.Failed(error.message ?: error.javaClass.simpleName)
        }
    }

    private fun isValidDnsResponse(query: ByteArray, response: ByteArray): Boolean {
        if (response.size < 12) return false
        // Same transaction ID, QR=1 (response), RCODE=0 (NOERROR).
        if (response[0] != query[0] || response[1] != query[1]) return false
        if ((response[2].toInt() and 0x80) == 0) return false
        return (response[3].toInt() and 0x0F) == 0
    }

    override fun close() {
        runCatching { client.dispatcher.cancelAll() }
        runCatching { client.connectionPool.evictAll() }
        runCatching { client.dispatcher.executorService.shutdown() }
    }
}

private fun Throwable.isTimeout(): Boolean =
    this is SocketTimeoutException || this is InterruptedIOException
