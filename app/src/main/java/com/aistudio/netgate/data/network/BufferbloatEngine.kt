package com.aistudio.netgate.data.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.cancelAndJoin
import okhttp3.Dns
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.util.concurrent.TimeUnit

enum class BufferbloatPhase { IDLE, IDLE_LATENCY, UNDER_LOAD, DONE }

enum class BufferbloatGrade(val label: String, val detail: String) {
    A("A", "No meaningful added latency"),
    B("B", "Slight added latency (≤30 ms)"),
    C("C", "Moderate added latency (≤60 ms)"),
    D("D", "Heavy added latency (≤200 ms)"),
    F("F", "Severe added latency (>200 ms)"),
    UNKNOWN("—", "Not enough latency samples")
}

data class BufferbloatResult(
    val idleSamplesMs: List<Long>,
    val loadedSamplesMs: List<Long>,
    val idleMedianMs: Long?,
    val loadedMedianMs: Long?,
    val increaseMs: Long?,
    val grade: BufferbloatGrade,
    val summary: String,
    val limitations: List<String>,
    val downloadedBytes: Long,
    val durationMs: Long,
    val error: String? = null
) {
    val isSuccess: Boolean get() = error == null
}

/**
 * Latency-under-load measurement.
 *
 * Idle latency is sampled first, then the same probe is repeated while a bounded download keeps the
 * link busy. The result reports both medians and their difference, which is what "bufferbloat"
 * describes; it is not a general throughput test.
 *
 * Both the probe and the loader are injected, so the sampling, the median maths, the grade and the
 * cancellation behaviour are testable without touching the network.
 */
class BufferbloatEngine(
    private val latencySample: suspend () -> Long?,
    private val loader: suspend (onBytes: (Long) -> Unit) -> Unit,
    private val nowMs: () -> Long = System::currentTimeMillis
) {

    suspend fun run(
        idleSampleCount: Int = DEFAULT_IDLE_SAMPLES,
        loadedSampleCount: Int = DEFAULT_LOADED_SAMPLES,
        intervalMs: Long = DEFAULT_INTERVAL_MS,
        onPhase: (BufferbloatPhase) -> Unit = {},
        onProgress: (BufferbloatPhase, Int, Int) -> Unit = { _, _, _ -> }
    ): BufferbloatResult {
        val startedAt = nowMs()

        onPhase(BufferbloatPhase.IDLE_LATENCY)
        val idle = ArrayList<Long>(idleSampleCount)
        for (index in 1..idleSampleCount) {
            currentCoroutineContext().ensureActive()
            latencySample()?.let { idle += it }
            onProgress(BufferbloatPhase.IDLE_LATENCY, index, idleSampleCount)
            delay(intervalMs)
        }

        if (idle.isEmpty()) {
            onPhase(BufferbloatPhase.DONE)
            return BufferbloatResult(
                idleSamplesMs = idle,
                loadedSamplesMs = emptyList(),
                idleMedianMs = null,
                loadedMedianMs = null,
                increaseMs = null,
                grade = BufferbloatGrade.UNKNOWN,
                summary = "No latency samples could be measured.",
                limitations = limitations(downloadedBytes = 0L),
                downloadedBytes = 0L,
                durationMs = (nowMs() - startedAt).coerceAtLeast(0L),
                error = "The latency probe never answered. Check the connection and try again."
            )
        }

        onPhase(BufferbloatPhase.UNDER_LOAD)
        val loaded = ArrayList<Long>(loadedSampleCount)
        var downloadedBytes = 0L

        coroutineScope {
            val loadJob = launch {
                runCatching { loader { total -> downloadedBytes = total } }
            }
            try {
                // Let the download reach its stride before sampling, otherwise the first samples
                // measure the ramp-up rather than the loaded link.
                delay(WARMUP_MS)
                for (index in 1..loadedSampleCount) {
                    currentCoroutineContext().ensureActive()
                    latencySample()?.let { loaded += it }
                    onProgress(BufferbloatPhase.UNDER_LOAD, index, loadedSampleCount)
                    delay(intervalMs)
                }
            } finally {
                // One pass only: the download never outlives the measurement.
                loadJob.cancelAndJoin()
            }
        }

        onPhase(BufferbloatPhase.DONE)

        val idleMedian = median(idle)
        val loadedMedian = median(loaded)
        val increase = if (idleMedian != null && loadedMedian != null) {
            (loadedMedian - idleMedian).coerceAtLeast(0L)
        } else {
            null
        }
        val grade = gradeFor(increase)
        val summary = when {
            idleMedian == null || loadedMedian == null ->
                "Latency under load could not be measured."
            increase == null || increase <= 0L ->
                "Idle ${idleMedian} ms → loaded ${loadedMedian} ms. No added latency under load."
            else ->
                "Idle ${idleMedian} ms → loaded ${loadedMedian} ms — +${increase} ms under load."
        }

        return BufferbloatResult(
            idleSamplesMs = idle,
            loadedSamplesMs = loaded,
            idleMedianMs = idleMedian,
            loadedMedianMs = loadedMedian,
            increaseMs = increase,
            grade = grade,
            summary = summary,
            limitations = limitations(downloadedBytes),
            downloadedBytes = downloadedBytes,
            durationMs = (nowMs() - startedAt).coerceAtLeast(0L)
        )
    }

    private fun limitations(downloadedBytes: Long): List<String> = buildList {
        add("Latency is measured with short TCP connects to 1.1.1.1:443, not ICMP; a VPN or proxy on the path adds its own latency.")
        add("The download is capped at ${BoundedDownloadLoader.DEFAULT_MAX_BYTES / 1_000_000} MB for about " +
            "${BoundedDownloadLoader.DEFAULT_MAX_DURATION_MS / 1_000} s, so a very fast link may not be fully saturated.")
        if (downloadedBytes > 0L) {
            add("Load used ${downloadedBytes / 1024} KB in this run.")
        }
        add("One server and a short run: read the grade as an indication of responsiveness, not a benchmark.")
    }

    companion object {
        const val DEFAULT_IDLE_SAMPLES = 8
        const val DEFAULT_LOADED_SAMPLES = 12
        const val DEFAULT_INTERVAL_MS = 120L
        private const val WARMUP_MS = 1_200L

        fun gradeFor(increaseMs: Long?): BufferbloatGrade = when {
            increaseMs == null -> BufferbloatGrade.UNKNOWN
            increaseMs <= 5L -> BufferbloatGrade.A
            increaseMs <= 30L -> BufferbloatGrade.B
            increaseMs <= 60L -> BufferbloatGrade.C
            increaseMs <= 200L -> BufferbloatGrade.D
            else -> BufferbloatGrade.F
        }

        fun median(values: List<Long>): Long? {
            if (values.isEmpty()) return null
            val sorted = values.sorted()
            val middle = sorted.size / 2
            return if (sorted.size % 2 == 0) {
                (sorted[middle - 1] + sorted[middle]) / 2
            } else {
                sorted[middle]
            }
        }
    }
}

/** Short TCP handshake RTT against a fixed IP literal, so the probe never needs DNS. */
class TcpLatencySampler(
    private val host: String = "1.1.1.1",
    private val port: Int = 443,
    private val timeoutMs: Int = 1_000
) {
    suspend fun sample(): Long? = runInterruptible(Dispatchers.IO) {
        runCatching {
            val startedAt = System.nanoTime()
            Socket().use { socket -> socket.connect(InetSocketAddress(host, port), timeoutMs) }
            (System.nanoTime() - startedAt) / 1_000_000L
        }.getOrNull()
    }
}

/**
 * Bounded download used only to put the link under load.
 *
 * It goes through OkHttp with the tool's own resolver (DoH fallback) so it still works while the
 * firewall owns the default DNS path, and it stops at [maxBytes] or [maxDurationMs] — whichever
 * comes first. Cancelling the calling coroutine cancels the HTTP call and closes the connection.
 */
class BoundedDownloadLoader(
    private val resolver: HostResolver = HostResolver(),
    private val url: String = DEFAULT_URL,
    private val maxBytes: Long = DEFAULT_MAX_BYTES,
    private val maxDurationMs: Long = DEFAULT_MAX_DURATION_MS
) {
    suspend fun load(onBytes: (Long) -> Unit) {
        runInterruptible(Dispatchers.IO) {
            val client = OkHttpClient.Builder()
                .connectTimeout(3, TimeUnit.SECONDS)
                .readTimeout(3, TimeUnit.SECONDS)
                .dns(object : Dns {
                    override fun lookup(hostname: String): List<InetAddress> = resolver.resolve(hostname)
                })
                .build()
            val call = client.newCall(
                Request.Builder()
                    .url(url)
                    .header("Accept-Encoding", "identity")
                    .get()
                    .build()
            )
            try {
                call.execute().use { response ->
                    if (response.isSuccessful) {
                        response.body?.byteStream()?.use { input ->
                            val buffer = ByteArray(32 * 1024)
                            var total = 0L
                            val startedAt = System.currentTimeMillis()
                            while (total < maxBytes &&
                                System.currentTimeMillis() - startedAt < maxDurationMs
                            ) {
                                val read = input.read(buffer)
                                if (read <= 0) break
                                total += read
                                onBytes(total)
                            }
                        }
                    }
                }
            } catch (_: Throwable) {
                // A failed or cancelled download simply ends the load phase.
            } finally {
                call.cancel()
                client.connectionPool.evictAll()
                client.dispatcher.executorService.shutdown()
            }
        }
    }

    companion object {
        const val DEFAULT_URL = "https://speed.cloudflare.com/__down?bytes=12000000"
        const val DEFAULT_MAX_BYTES = 12_000_000L
        const val DEFAULT_MAX_DURATION_MS = 6_000L
    }
}
