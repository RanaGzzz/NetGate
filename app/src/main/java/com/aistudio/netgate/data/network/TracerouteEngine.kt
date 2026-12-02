package com.aistudio.netgate.data.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.Closeable
import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetAddress
import java.util.Locale

/** Which address family a trace should use; AUTO prefers IPv4, then IPv6. */
enum class TracerouteFamily(val label: String) {
    AUTO("Auto"),
    IPV4("IPv4"),
    IPV6("IPv6")
}

/** What one TTL-limited probe observed. */
enum class TracerouteHopOutcome {
    /** A router answered with ICMP Time Exceeded. */
    HOP,

    /** The destination answered the echo itself. */
    DESTINATION,

    /** Nothing came back within the probe timeout. */
    TIMEOUT
}

data class TracerouteHop(
    val ttl: Int,
    val address: String?,
    val rttMs: Long?,
    val outcome: TracerouteHopOutcome
)

/**
 * Result of a trace.
 *
 * [error] is set only when the trace could not run at all (bad input, unresolvable host, a platform
 * without ICMP sockets or the error-queue API). A path where hops do not answer is a completed
 * result: those hops are [TracerouteHopOutcome.TIMEOUT] and [notes] explains what that means.
 */
data class TracerouteResult(
    val host: String,
    val targetAddress: String?,
    val familyLabel: String,
    val hops: List<TracerouteHop>,
    val totalMs: Long,
    val reached: Boolean,
    val error: String? = null,
    val notes: List<String> = emptyList()
)

/** Outcome of one probe, as reported by a [TracerouteSession]. */
sealed interface TracerouteProbeOutcome {
    /** A router on the path reported Time Exceeded; [address] is that router. */
    data class Hop(val address: String?, val rttMs: Long) : TracerouteProbeOutcome

    /** The destination answered the echo request. */
    data class Destination(val address: String?, val rttMs: Long) : TracerouteProbeOutcome

    /** Nothing answered within the probe timeout. */
    data object Timeout : TracerouteProbeOutcome
}

/** One open ICMP socket used for a whole trace; TTL is set per probe. */
interface TracerouteSession : Closeable {
    fun probe(ttl: Int, sequence: Int, timeoutMs: Int): TracerouteProbeOutcome
}

/** Opens a session, or throws [TracerouteUnsupportedException] with a user-facing reason. */
fun interface TracerouteSessionFactory {
    fun open(address: InetAddress, timeoutMs: Int): TracerouteSession
}

class TracerouteUnsupportedException(message: String) : Exception(message)

/** A validated trace target, or why the typed text cannot be traced. */
sealed interface TracerouteTarget {
    data class Valid(val host: String) : TracerouteTarget
    data class Invalid(val reason: String) : TracerouteTarget
}

/**
 * Traceroute tool engine.
 *
 * Linux lets an unprivileged app open an ICMP "ping socket" (`SOCK_DGRAM` + `IPPROTO_ICMP`) when
 * `net.ipv4.ping_group_range` covers its group, which Android's does. Probes are echo requests with
 * a growing TTL; when a router drops one for TTL expiry it answers ICMP Time Exceeded, and with
 * `IP_RECVERR` that answer is readable from the socket's error queue — including the router's
 * address. The destination answers the echo normally, which ends the walk.
 *
 * All raw-socket work sits behind [TracerouteSession], so the sweep, its budget and its cancellation
 * are testable without a device. [AndroidIcmpTracerouteSessionFactory] is the real one.
 */
class TracerouteEngine(
    private val sessionFactory: TracerouteSessionFactory = AndroidIcmpTracerouteSessionFactory(),
    private val resolve: (String) -> List<InetAddress> = { host -> HostResolver().resolve(host) },
    private val nanoTime: () -> Long = System::nanoTime
) {

    suspend fun trace(
        host: String,
        family: TracerouteFamily = TracerouteFamily.AUTO,
        maxHops: Int = DEFAULT_MAX_HOPS,
        probeTimeoutMs: Int = DEFAULT_PROBE_TIMEOUT_MS,
        totalBudgetMs: Long = DEFAULT_TOTAL_BUDGET_MS
    ): TracerouteResult {
        val address = resolveTarget(host, family)
            ?: return failure(
                host = host,
                family = family,
                message = when (family) {
                    TracerouteFamily.IPV6 -> "No IPv6 address found for $host."
                    TracerouteFamily.IPV4 -> "No IPv4 address found for $host."
                    TracerouteFamily.AUTO -> "Could not resolve $host. DNS may be unreachable from this app " +
                        "while the firewall is on — try the IP address instead."
                }
            )

        val familyLabel = when (address) {
            is Inet4Address -> "IPv4"
            is Inet6Address -> "IPv6"
            else -> "IP"
        }

        val session = try {
            sessionFactory.open(address, probeTimeoutMs)
        } catch (unsupported: TracerouteUnsupportedException) {
            return failure(host = host, family = family, message = unsupported.message ?: "Tracing is unavailable.")
        } catch (error: Throwable) {
            return failure(
                host = host,
                family = family,
                message = "Tracing could not start on this device: ${error.javaClass.simpleName}."
            )
        }

        val startedAtNanos = nanoTime()
        val hops = ArrayList<TracerouteHop>(maxHops)
        var reached = false
        var silentRun = 0
        var longestSilentRun = 0

        try {
            for (ttl in 1..maxHops) {
                currentCoroutineContext().ensureActive()
                if ((nanoTime() - startedAtNanos) / 1_000_000L >= totalBudgetMs) {
                    break
                }

                val outcome = withTimeoutOrNull(probeTimeoutMs.toLong() + SAFETY_MARGIN_MS) {
                    runInterruptible(Dispatchers.IO) {
                        runCatching { session.probe(ttl, ttl, probeTimeoutMs) }.getOrNull()
                    }
                }

                when (outcome) {
                    is TracerouteProbeOutcome.Hop -> {
                        silentRun = 0
                        hops += TracerouteHop(ttl, outcome.address, outcome.rttMs, TracerouteHopOutcome.HOP)
                    }

                    is TracerouteProbeOutcome.Destination -> {
                        silentRun = 0
                        reached = true
                        hops += TracerouteHop(
                            ttl,
                            outcome.address ?: address.hostAddress,
                            outcome.rttMs,
                            TracerouteHopOutcome.DESTINATION
                        )
                    }

                    else -> {
                        silentRun += 1
                        longestSilentRun = maxOf(longestSilentRun, silentRun)
                        hops += TracerouteHop(ttl, null, null, TracerouteHopOutcome.TIMEOUT)
                    }
                }

                if (reached) break
            }
        } finally {
            runCatching { session.close() }
        }

        val notes = buildList {
            if (!reached && hops.isNotEmpty()) {
                add("The destination did not answer within $maxHops hops.")
            }
            if (longestSilentRun >= SILENT_RUN_HINT) {
                add(
                    "Some hops do not answer. Networks often filter ICMP, so gaps in the path are " +
                        "normal even when it works."
                )
            }
            if (hops.isEmpty()) {
                add("No probe could be sent within the time budget.")
            }
        }

        return TracerouteResult(
            host = host,
            targetAddress = address.hostAddress,
            familyLabel = familyLabel,
            hops = hops,
            totalMs = (nanoTime() - startedAtNanos) / 1_000_000L,
            reached = reached,
            notes = notes
        )
    }

    private fun failure(host: String, family: TracerouteFamily, message: String) = TracerouteResult(
        host = host,
        targetAddress = null,
        familyLabel = family.label,
        hops = emptyList(),
        totalMs = 0L,
        reached = false,
        error = message
    )

    private suspend fun resolveTarget(host: String, family: TracerouteFamily): InetAddress? {
        val candidates = withContext(Dispatchers.IO) {
            runCatching { resolve(host) }.getOrDefault(emptyList())
        }
        return when (family) {
            TracerouteFamily.IPV4 -> candidates.firstOrNull { it is Inet4Address }
            TracerouteFamily.IPV6 -> candidates.firstOrNull { it is Inet6Address }
            TracerouteFamily.AUTO ->
                candidates.firstOrNull { it is Inet4Address } ?: candidates.firstOrNull()
        }
    }

    companion object {

        const val DEFAULT_MAX_HOPS = 30
        const val DEFAULT_PROBE_TIMEOUT_MS = 1_200
        const val DEFAULT_TOTAL_BUDGET_MS = 30_000L

        private const val SAFETY_MARGIN_MS = 500L

        /** Silent hops in a row before the result explains that ICMP is often filtered. */
        private const val SILENT_RUN_HINT = 3

        /**
         * Validates a trace target. IP literals are accepted (a trace to an address is normal); a
         * hostname goes through the shared DNS lookup validation, so both tools reject the same
         * malformed input for the same reasons.
         */
        fun parseTarget(raw: String): TracerouteTarget {
            val trimmed = raw.trim()
            if (trimmed.isEmpty()) return TracerouteTarget.Invalid("Enter a host or IP address to trace.")
            if (trimmed.any { it.isWhitespace() }) {
                return TracerouteTarget.Invalid("A host cannot contain spaces.")
            }
            if ("://" in trimmed || '/' in trimmed) {
                return TracerouteTarget.Invalid("Enter a hostname only — no http:// and no path.")
            }
            if (isIpLiteral(trimmed)) return TracerouteTarget.Valid(trimmed.lowercase(Locale.US))

            return when (val parsed = DnsLookupEngine.parseTarget(trimmed)) {
                is DnsLookupTarget.Host -> TracerouteTarget.Valid(parsed.name)
                is DnsLookupTarget.Invalid -> TracerouteTarget.Invalid(parsed.reason)
            }
        }

        private fun isIpLiteral(host: String): Boolean {
            if (':' in host) return true
            val parts = host.split('.')
            return parts.size == 4 && parts.all { part -> part.toIntOrNull()?.let { it in 0..255 } == true }
        }
    }
}
