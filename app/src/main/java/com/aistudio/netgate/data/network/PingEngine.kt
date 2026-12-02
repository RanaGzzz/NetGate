package com.aistudio.netgate.data.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.delay
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetAddress
import java.util.Locale

/** Outcome of one ping probe. */
sealed interface PingProbeOutcome {
    data class Reply(val rttMs: Long) : PingProbeOutcome
    data object Timeout : PingProbeOutcome
}

data class PingProbe(
    val sequence: Int,
    val rttMs: Long?,
    val outcome: PingProbeOutcome
)

data class PingResult(
    val host: String,
    val targetAddress: String?,
    val familyLabel: String,
    val probes: List<PingProbe>,
    val sent: Int,
    val received: Int,
    val lossPercent: Int,
    val minRttMs: Long?,
    val avgRttMs: Long?,
    val maxRttMs: Long?,
    val totalMs: Long,
    val error: String? = null
) {
    val isSuccess: Boolean get() = error == null
}

sealed interface PingTarget {
    data class Valid(val host: String) : PingTarget
    data class Invalid(val reason: String) : PingTarget
}

interface PingSession : AutoCloseable {
    fun probe(sequence: Int, timeoutMs: Int): PingProbeOutcome
    override fun close()
}

fun interface PingSessionFactory {
    fun open(address: InetAddress, timeoutMs: Int): PingSession
}

class PingUnsupportedException(message: String) : Exception(message)

class PingEngine(
    private val sessionFactory: PingSessionFactory = AndroidIcmpPingSessionFactory(),
    private val resolve: (String) -> List<InetAddress> = { host -> HostResolver().resolve(host) },
    private val nanoTime: () -> Long = System::nanoTime
) {

    suspend fun ping(
        host: String,
        family: TracerouteFamily = TracerouteFamily.AUTO,
        count: Int = DEFAULT_COUNT,
        intervalMs: Long = DEFAULT_INTERVAL_MS,
        probeTimeoutMs: Int = DEFAULT_PROBE_TIMEOUT_MS,
        totalBudgetMs: Long = DEFAULT_TOTAL_BUDGET_MS
    ): PingResult {
        val candidates = withContext(Dispatchers.IO) {
            runCatching { resolve(host) }.getOrDefault(emptyList())
        }
        val address = when (family) {
            TracerouteFamily.IPV4 -> candidates.firstOrNull { it is Inet4Address }
            TracerouteFamily.IPV6 -> candidates.firstOrNull { it is Inet6Address }
            TracerouteFamily.AUTO -> candidates.firstOrNull { it is Inet4Address } ?: candidates.firstOrNull()
        }
        if (address == null) {
            return failure(host, family, when (family) {
                TracerouteFamily.IPV6 -> "No IPv6 address found for $host."
                TracerouteFamily.IPV4 -> "No IPv4 address found for $host."
                TracerouteFamily.AUTO -> "Could not resolve $host. DNS may be unreachable from this app " +
                    "while the firewall is on — try the IP address instead."
            })
        }

        val familyLabel = when (address) {
            is Inet4Address -> "IPv4"
            is Inet6Address -> "IPv6"
            else -> "IP"
        }

        val session = try {
            sessionFactory.open(address, probeTimeoutMs)
        } catch (unsupported: PingUnsupportedException) {
            return failure(host, family, unsupported.message ?: "Ping is unavailable.")
        } catch (error: Throwable) {
            return failure(host, family, "Ping could not start on this device: ${error.javaClass.simpleName}.")
        }

        val startedAtNanos = nanoTime()
        val probes = ArrayList<PingProbe>(count)
        var received = 0
        val rtts = ArrayList<Long>()

        try {
            for (i in 0 until count) {
                currentCoroutineContext().ensureActive()
                if ((nanoTime() - startedAtNanos) / 1_000_000L >= totalBudgetMs) break

                val outcome = withTimeoutOrNull(probeTimeoutMs.toLong() + SAFETY_MARGIN_MS) {
                    runInterruptible(Dispatchers.IO) {
                        runCatching { session.probe(i + 1, probeTimeoutMs) }.getOrNull()
                            ?: PingProbeOutcome.Timeout
                    }
                } ?: PingProbeOutcome.Timeout

                val rtt = when (outcome) {
                    is PingProbeOutcome.Reply -> outcome.rttMs
                    PingProbeOutcome.Timeout -> null
                }
                probes += PingProbe(i + 1, rtt, outcome)
                if (rtt != null) { received++; rtts += rtt }

                if (i < count - 1) {
                    // interval between probes
                    val waitMs = intervalMs.coerceAtMost(
                        (totalBudgetMs - (nanoTime() - startedAtNanos) / 1_000_000L).coerceAtLeast(0L)
                    )
                    if (waitMs > 0) kotlinx.coroutines.delay(waitMs)
                }
            }
        } finally {
            runCatching { session.close() }
        }

        val sent = probes.size
        val lossPercent = if (sent == 0) 0 else ((sent - received) * 100) / sent
        val minRtt = rtts.minOrNull()
        val maxRtt = rtts.maxOrNull()
        val avgRtt = if (rtts.isEmpty()) null else rtts.sum() / rtts.size

        return PingResult(
            host = host,
            targetAddress = address.hostAddress,
            familyLabel = familyLabel,
            probes = probes,
            sent = sent,
            received = received,
            lossPercent = lossPercent,
            minRttMs = minRtt,
            avgRttMs = avgRtt,
            maxRttMs = maxRtt,
            totalMs = (nanoTime() - startedAtNanos) / 1_000_000L
        )
    }

    private fun failure(host: String, family: TracerouteFamily, message: String) = PingResult(
        host = host,
        targetAddress = null,
        familyLabel = family.label,
        probes = emptyList(),
        sent = 0,
        received = 0,
        lossPercent = 0,
        minRttMs = null,
        avgRttMs = null,
        maxRttMs = null,
        totalMs = 0L,
        error = message
    )

    companion object {
        const val DEFAULT_COUNT = 4
        const val DEFAULT_INTERVAL_MS = 1_000L
        const val DEFAULT_PROBE_TIMEOUT_MS = 1_000
        const val DEFAULT_TOTAL_BUDGET_MS = 30_000L
        private const val SAFETY_MARGIN_MS = 500L

        fun parseTarget(raw: String): PingTarget {
            val trimmed = raw.trim()
            if (trimmed.isEmpty()) return PingTarget.Invalid("Enter a host or IP address to ping.")
            if (trimmed.any { it.isWhitespace() }) return PingTarget.Invalid("A host cannot contain spaces.")
            if ("://" in trimmed || '/' in trimmed) return PingTarget.Invalid("Enter a hostname only — no http:// and no path.")

            val isIp = (':' in trimmed) || run {
                val parts = trimmed.split('.')
                parts.size == 4 && parts.all { p -> p.toIntOrNull()?.let { it in 0..255 } == true }
            }
            if (isIp) return PingTarget.Valid(trimmed.lowercase(Locale.US))

            return when (val parsed = DnsLookupEngine.parseTarget(trimmed)) {
                is DnsLookupTarget.Host -> PingTarget.Valid(parsed.name)
                is DnsLookupTarget.Invalid -> PingTarget.Invalid(parsed.reason)
            }
        }
    }
}
