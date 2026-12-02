package com.aistudio.netgate.data.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.net.Inet4Address
import java.net.InetAddress
import java.util.Locale

/** Outcome of a single TCP connect probe. */
enum class PortCheckOutcome(val label: String) {
    OPEN("Open"),
    CLOSED("Closed"),
    FILTERED("Filtered")
}

/** Result of one port check. */
data class PortCheckResult(
    val host: String,
    val port: Int,
    val address: String?,
    val outcome: PortCheckOutcome?,
    val rttMs: Long?,
    val error: String? = null,
    val totalMs: Long
) {
    val isSuccess: Boolean get() = error == null
}

/** A validated check target, or the reason the typed input cannot be checked. */
sealed interface PortCheckTarget {
    data class Valid(val host: String, val port: Int) : PortCheckTarget
    data class Invalid(val reason: String) : PortCheckTarget
}

/** One TCP connect attempt; injectable so tests never open a socket. */
fun interface PortCheckerConnector {
    fun connect(address: InetAddress, port: Int, timeoutMs: Int): PortCheckOutcome
}

/**
 * Port checker tool engine.
 *
 * Opens a single TCP connection to one explicit host and port and reports whether it was accepted
 * (open), refused (closed) or timed out (filtered). No port ranges are ever scanned: the caller
 * supplies exactly one port.
 */
class PortCheckerEngine(
    private val connector: PortCheckerConnector = AndroidTcpPortCheckerConnector(),
    private val resolve: (String) -> List<InetAddress> = { host -> HostResolver().resolve(host) },
    private val nanoTime: () -> Long = System::nanoTime
) {

    suspend fun check(
        host: String,
        port: Int,
        timeoutMs: Int = DEFAULT_TIMEOUT_MS
    ): PortCheckResult {
        val candidates = withContext(Dispatchers.IO) {
            runCatching { resolve(host) }.getOrDefault(emptyList())
        }
        val address = candidates.firstOrNull { it is Inet4Address } ?: candidates.firstOrNull()
            ?: return failure(host, port, "Could not resolve $host.")

        val startedAtNanos = nanoTime()
        currentCoroutineContext().ensureActive()

        val outcome = withTimeoutOrNull(timeoutMs.toLong() + SAFETY_MARGIN_MS) {
            runInterruptible(Dispatchers.IO) {
                runCatching { connector.connect(address, port, timeoutMs) }.getOrNull()
            }
        }

        val totalMs = (nanoTime() - startedAtNanos) / 1_000_000L
        val rttMs = if (outcome == PortCheckOutcome.OPEN) totalMs.coerceAtLeast(1L) else null

        return when (outcome) {
            null -> PortCheckResult(
                host = host,
                port = port,
                address = address.hostAddress,
                outcome = PortCheckOutcome.FILTERED,
                rttMs = null,
                totalMs = totalMs
            )

            else -> PortCheckResult(
                host = host,
                port = port,
                address = address.hostAddress,
                outcome = outcome,
                rttMs = rttMs,
                totalMs = totalMs
            )
        }
    }

    private fun failure(host: String, port: Int, message: String) = PortCheckResult(
        host = host,
        port = port,
        address = null,
        outcome = null,
        rttMs = null,
        error = message,
        totalMs = 0L
    )

    companion object {

        const val DEFAULT_TIMEOUT_MS = 4_000
        private const val SAFETY_MARGIN_MS = 500L

        /** Validates a host and an explicit port. */
        fun parseTarget(hostRaw: String, portRaw: String): PortCheckTarget {
            val hostTrimmed = hostRaw.trim()
            if (hostTrimmed.isEmpty()) return PortCheckTarget.Invalid("Enter a host or IP address.")
            if (hostTrimmed.any { it.isWhitespace() }) {
                return PortCheckTarget.Invalid("A host cannot contain spaces.")
            }
            if ("://" in hostTrimmed || '/' in hostTrimmed) {
                return PortCheckTarget.Invalid("Enter a hostname only — no http:// and no path.")
            }

            val portText = portRaw.trim()
            val port = portText.toIntOrNull()
                ?: return PortCheckTarget.Invalid("Enter a port number between 1 and 65535.")
            if (port !in 1..65535) {
                return PortCheckTarget.Invalid("Enter a port number between 1 and 65535.")
            }

            // IP literal: accept directly.
            val isIp = (':' in hostTrimmed) || run {
                val parts = hostTrimmed.split('.')
                parts.size == 4 && parts.all { p -> p.toIntOrNull()?.let { it in 0..255 } == true }
            }
            if (isIp) {
                return PortCheckTarget.Valid(hostTrimmed.lowercase(Locale.US), port)
            }

            // Otherwise validate as a hostname via the shared DNS rules.
            when (val parsed = DnsLookupEngine.parseTarget(hostTrimmed)) {
                is DnsLookupTarget.Host -> return PortCheckTarget.Valid(parsed.name, port)
                is DnsLookupTarget.Invalid -> return PortCheckTarget.Invalid(parsed.reason)
            }
        }
    }
}
