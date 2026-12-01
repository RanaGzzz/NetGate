package com.aistudio.netgate.service.dns

/**
 * Caches the session's [DnsResolutionContext].
 *
 * The context (transport mode, DoH endpoint, resolver list, anti-poison flag and socket policy)
 * only changes when preferences, the selected upstream or the service's self-exclusion flag
 * change. It used to be rebuilt for every intercepted query and every proxy A/AAAA lookup — a
 * context object, a socket-policy object and two lambdas each time. The owner calls [invalidate]
 * on those changes; [current] then rebuilds once and serves the same instance, so the per-query
 * cost is one volatile read.
 *
 * Invalidation cannot be lost to a concurrent build: both paths take the same monitor, so a
 * builder that started before an invalidation stores its result before the cache is cleared.
 */
class DnsResolutionContextCache(
    private val builder: () -> DnsResolutionContext
) {

    @Volatile
    private var cached: DnsResolutionContext? = null

    fun current(): DnsResolutionContext {
        cached?.let { return it }
        synchronized(this) {
            cached?.let { return it }
            return builder().also { cached = it }
        }
    }

    /** Drops the cached context; the next [current] call rebuilds it. */
    fun invalidate() {
        synchronized(this) { cached = null }
    }
}
