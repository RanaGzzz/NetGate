package com.aistudio.netgate.service.dns

/**
 * Coalesces identical concurrent upstream resolutions into one.
 *
 * Clients fire the same question several times in a burst — an A and AAAA retry, a browser opening
 * six connections to one host, OS services probing in parallel, and (in hybrid mode) two apps
 * resolving the same name at once. Every duplicate used to run the whole transport chain on its
 * own: its own socket, its own DoH request and, before the pooled client, its own TLS handshake.
 *
 * The first caller for a question ("leader") runs the chain; callers that arrive before it finishes
 * ("followers") wait for its answer and get a copy rebound to their own transaction ID. Nothing is
 * remembered once the leader finishes, so this is not a cache: it only removes work that overlaps
 * in time and it can never serve a stale answer.
 *
 * Two queries are the same question when their payloads match apart from the 2-byte transaction ID
 * at the start of the DNS header. EDNS options, the DO/CD bits, the advertised UDP size and the
 * qtype all stay part of the key, so a differently armed query never shares an answer.
 *
 * The in-flight map is capped at [maxInFlight]; past that callers resolve on their own instead of
 * queueing, and a follower that waits longer than [awaitMs] gives up and retries itself. Both
 * bounds keep a hung upstream from turning into a backlog.
 */
class DnsSingleFlight(
    private val maxInFlight: Int = DEFAULT_MAX_IN_FLIGHT,
    private val awaitMs: Long = DEFAULT_AWAIT_MS
) {

    private class Flight {
        val lock = Object()
        var done = false
        var result: DnsUpstreamResponse? = null
    }

    private class Ticket(val flight: Flight, val isLeader: Boolean, val tracked: Boolean)

    /** Identity of a question: the payload, ignoring the two transaction-ID bytes. */
    private class QueryKey(val payload: ByteArray) {
        private val hash = maskedHash(payload)

        override fun hashCode(): Int = hash

        override fun equals(other: Any?): Boolean {
            if (other !is QueryKey) return false
            if (other.payload.size != payload.size) return false
            for (i in 2 until payload.size) {
                if (payload[i] != other.payload[i]) return false
            }
            return true
        }

        private companion object {
            fun maskedHash(payload: ByteArray): Int {
                var h = 0x811C9DC5.toInt()
                for (i in 2 until payload.size) {
                    h = (h xor (payload[i].toInt() and 0xFF)) * 16777619
                }
                return h
            }
        }
    }

    private val inFlight = HashMap<QueryKey, Flight>()
    private val mapLock = Object()

    /** Number of questions currently being resolved; for tests and diagnostics. */
    fun inFlightCount(): Int = synchronized(mapLock) { inFlight.size }

    /**
     * Returns the answer for [queryPayload], running [resolve] at most once for concurrent callers
     * asking the same question. The leader receives the resolver's own response object; a follower
     * receives a copy whose transaction ID matches [queryPayload].
     */
    fun resolve(queryPayload: ByteArray, resolve: () -> DnsUpstreamResponse): DnsUpstreamResponse {
        if (queryPayload.size < 12) return resolve()

        val key = QueryKey(queryPayload)
        val ticket = synchronized(mapLock) {
            val existing = inFlight[key]
            when {
                existing != null -> Ticket(existing, isLeader = false, tracked = true)
                // Past the bound, do not queue: run independently rather than growing the map.
                inFlight.size >= maxInFlight -> Ticket(Flight(), isLeader = true, tracked = false)
                else -> {
                    val flight = Flight()
                    inFlight[key] = flight
                    Ticket(flight, isLeader = true, tracked = true)
                }
            }
        }

        if (!ticket.isLeader) {
            val shared = await(ticket.flight) ?: return resolve()
            return shared.withTransactionIdOf(queryPayload)
        }

        return try {
            val result = resolve()
            publish(ticket.flight, result)
            result
        } catch (t: Throwable) {
            publish(ticket.flight, null)
            throw t
        } finally {
            if (ticket.tracked) {
                synchronized(mapLock) { inFlight.remove(key, ticket.flight) }
            }
        }
    }

    private fun publish(flight: Flight, result: DnsUpstreamResponse?) {
        synchronized(flight.lock) {
            flight.result = result
            flight.done = true
            flight.lock.notifyAll()
        }
    }

    /** Waits for a leader, or returns null when it took longer than [awaitMs]. */
    private fun await(flight: Flight): DnsUpstreamResponse? {
        val deadline = System.currentTimeMillis() + awaitMs
        synchronized(flight.lock) {
            while (!flight.done) {
                val remaining = deadline - System.currentTimeMillis()
                if (remaining <= 0) return null
                runCatching { flight.lock.wait(remaining) }
            }
            return flight.result
        }
    }

    private fun DnsUpstreamResponse.withTransactionIdOf(queryPayload: ByteArray): DnsUpstreamResponse {
        val source = payload ?: return this
        if (source.size < 2 || queryPayload.size < 2) return this
        val copy = source.copyOf()
        copy[0] = queryPayload[0]
        copy[1] = queryPayload[1]
        return copy(payload = copy)
    }

    companion object {
        const val DEFAULT_MAX_IN_FLIGHT = 128
        const val DEFAULT_AWAIT_MS = 3_000L
    }
}
