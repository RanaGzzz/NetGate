package com.aistudio.netgate.data.network

import com.aistudio.netgate.data.model.FirewallPreferencesState
import com.aistudio.netgate.service.dns.DnsAnswerParser
import com.aistudio.netgate.service.dns.DnsAnswerRecord
import com.aistudio.netgate.service.dns.DnsResolutionContext
import com.aistudio.netgate.service.dns.DnsResponseBuilder
import com.aistudio.netgate.service.dns.DnsSocketPolicy
import com.aistudio.netgate.service.dns.DnsTransportManager
import com.aistudio.netgate.service.dns.DnsUpstreamResponse
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale

/** Record types the lookup tool can ask for; each maps to its DNS wire code. */
enum class DnsLookupType(val label: String, val code: Int) {
    A("A", 1),
    AAAA("AAAA", 28),
    CNAME("CNAME", 5),
    MX("MX", 15),
    TXT("TXT", 16),
    NS("NS", 2),
    SOA("SOA", 6),
    SRV("SRV", 33)
}

/** A validated lookup target, or the reason the typed text cannot be looked up. */
sealed interface DnsLookupTarget {
    data class Host(val name: String) : DnsLookupTarget
    data class Invalid(val reason: String) : DnsLookupTarget
}

/**
 * Result of one lookup.
 *
 * [error] is set only when the lookup failed; a successful answer with no records (for example an
 * AAAA lookup on a v4-only name) keeps [error] null and leaves [records] empty.
 */
data class DnsLookupResult(
    val host: String,
    val type: DnsLookupType,
    val resolver: String,
    val transport: String,
    val elapsedMs: Long,
    val records: List<DnsAnswerRecord> = emptyList(),
    val error: String? = null
) {
    val isSuccess: Boolean get() = error == null
}

/** The one transport call the engine needs, injectable so tests never touch a socket. */
fun interface DnsLookupTransport {
    fun resolve(query: ByteArray, host: String, context: DnsResolutionContext): DnsUpstreamResponse
}

/**
 * DNS lookup tool engine.
 *
 * It reuses the firewall's own DNS stack — [DnsResponseBuilder] builds the query and
 * [DnsTransportManager] runs the configured transport chain (DoH / DoTCP / UDP with the same
 * anti-poison validation) — so a lookup shows what the active configuration actually returns.
 *
 * The transport chain is blocking socket I/O, so it runs on [Dispatchers.IO] inside
 * [runInterruptible] behind [withTimeoutOrNull]: a timeout or a cancelled lookup interrupts the
 * worker thread instead of waiting for the socket to finish, and the resolver's own `finally`
 * closes it. The per-transport timeouts from
 * [com.aistudio.netgate.service.dns.DnsTransportConfig] still apply underneath.
 */
class DnsLookupEngine(
    private val transport: DnsLookupTransport = DnsLookupTransport { query, host, context ->
        SHARED_TRANSPORT.resolve(query, host, context)
    },
    private val nanoTime: () -> Long = System::nanoTime
) {

    suspend fun lookup(
        host: String,
        type: DnsLookupType,
        context: DnsResolutionContext,
        timeoutMs: Long = DEFAULT_TIMEOUT_MS
    ): DnsLookupResult {
        val transactionId = (System.nanoTime() and 0xFFFFL).toInt()
        val query = DnsResponseBuilder.buildQueryPayload(host, type.code, transactionId)
        val startedAtNanos = nanoTime()
        var finished = false

        val response = withTimeoutOrNull(timeoutMs) {
            val answer = runInterruptible(Dispatchers.IO) {
                runCatching { transport.resolve(query, host, context) }.getOrNull()
            }
            finished = true
            answer
        }

        val elapsedMs = ((nanoTime() - startedAtNanos) / 1_000_000L).coerceAtLeast(1L)
        val base = DnsLookupResult(
            host = host,
            type = type,
            resolver = context.upstreamTitle,
            transport = context.transportMode.title,
            elapsedMs = elapsedMs
        )

        if (!finished) {
            return base.copy(
                error = "No response within ${timeoutMs} ms. The resolver did not answer — " +
                    "check the connection or try another DNS provider."
            )
        }
        val payload = response?.payload
            ?: return base.copy(
                error = "No answer from ${context.upstreamTitle}. " +
                    "Check the connection or try another DNS provider."
            )

        val parsed = DnsAnswerParser.parse(payload)
            ?: return base.copy(error = "The resolver sent a response NetGate could not read.")

        if (parsed.rcode != 0) {
            return base.copy(transport = response.label, error = describeRcode(parsed.rcode))
        }

        return base.copy(transport = response.label, records = parsed.answers)
    }

    companion object {

        /** Long enough for the full DoH → DoTCP → UDP fallback chain, short enough to stay usable. */
        const val DEFAULT_TIMEOUT_MS = 6_000L

        private const val MAX_HOST_LENGTH = 253
        private const val MAX_LABEL_LENGTH = 63

        private val SHARED_TRANSPORT = DnsTransportManager()

        /**
         * Resolution context for a lookup made from the app process rather than the VPN service.
         *
         * The sockets belong to NetGate itself, which the tunnel leaves out, so no `protect` hook is
         * needed; only the user's transport mode, provider and anti-poison setting are carried over.
         */
        fun contextFor(preferences: FirewallPreferencesState): DnsResolutionContext =
            DnsResolutionContext(
                transportMode = preferences.dnsTransportMode,
                useDohUpstream = preferences.useDohUpstream,
                dohUrl = preferences.resolvedDohUrl(),
                upstreamTitle = preferences.selectedUpstreamDns.title,
                udpDnsServers = preferences.resolvedUdpDnsServers(),
                antiDnsPoisonEnabled = preferences.antiDnsPoisonEnabled,
                socketPolicy = DnsSocketPolicy(
                    protectSocket = { true },
                    protectDatagramSocket = { true },
                    selfDisallowedOnTunnel = false
                )
            )

        /**
         * Validates and normalizes typed input.
         *
         * Normalization is only lower-casing plus dropping a trailing root dot; the checks reject
         * anything a DNS query cannot carry (scheme, path, spaces, IP literals, bad labels) so the
         * user sees a reason instead of a failed query.
         */
        fun parseTarget(raw: String): DnsLookupTarget {
            val trimmed = raw.trim()
            if (trimmed.isEmpty()) return DnsLookupTarget.Invalid("Enter a domain name to look up.")
            if (trimmed.any { it.isWhitespace() }) {
                return DnsLookupTarget.Invalid("A hostname cannot contain spaces.")
            }
            if ("://" in trimmed || '/' in trimmed) {
                return DnsLookupTarget.Invalid("Enter a hostname only — no http:// and no path.")
            }

            val host = trimmed.trimEnd('.').lowercase(Locale.US)
            if (host.isEmpty()) return DnsLookupTarget.Invalid("Enter a domain name to look up.")
            if (isIpLiteral(host)) {
                return DnsLookupTarget.Invalid("That is an IP address — enter a domain name instead.")
            }
            if (host.length > MAX_HOST_LENGTH) {
                return DnsLookupTarget.Invalid("Hostname is too long (maximum $MAX_HOST_LENGTH characters).")
            }

            val labels = host.split('.')
            if (labels.size < 2) {
                return DnsLookupTarget.Invalid("Enter a full domain name, for example example.com.")
            }
            labels.forEach { label ->
                if (label.isEmpty()) {
                    return DnsLookupTarget.Invalid("A hostname cannot contain two dots in a row.")
                }
                if (label.length > MAX_LABEL_LENGTH) {
                    return DnsLookupTarget.Invalid("Each part of a hostname is limited to $MAX_LABEL_LENGTH characters.")
                }
                if (label.first() == '-' || label.last() == '-') {
                    return DnsLookupTarget.Invalid("A hostname part cannot start or end with a hyphen.")
                }
                if (!label.all { it in 'a'..'z' || it in '0'..'9' || it == '-' || it == '_' }) {
                    return DnsLookupTarget.Invalid(
                        "A hostname can only contain letters, digits, hyphens and underscores."
                    )
                }
            }
            return DnsLookupTarget.Host(host)
        }

        private fun isIpLiteral(host: String): Boolean {
            if (':' in host) return true
            val parts = host.split('.')
            return parts.size == 4 && parts.all { part ->
                part.toIntOrNull()?.let { it in 0..255 } == true
            }
        }

        private fun describeRcode(rcode: Int): String = when (rcode) {
            1 -> "The resolver rejected the query as malformed (FORMERR)."
            2 -> "The resolver reported a server failure (SERVFAIL)."
            3 -> "Domain does not exist (NXDOMAIN) — check the spelling."
            4 -> "The resolver does not support this record type (NOTIMP)."
            5 -> "The resolver refused the query (REFUSED)."
            else -> "The resolver returned error code $rcode."
        }
    }
}
