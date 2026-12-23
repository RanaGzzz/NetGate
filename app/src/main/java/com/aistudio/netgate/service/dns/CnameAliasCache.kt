package com.aistudio.netgate.service.dns

/**
 * Bounded, in-memory, TTL-aware cache for observed CNAME alias chains.
 *
 * This cache stores diagnostic observations only. It never changes DNS policy,
 * AdBlock matching, allowlists, exceptions, or enforcement.
 */
object CnameAliasCache {

    /**
     * Conservative default. The DNS response cache allows 1024 entries; alias
     * observations are secondary diagnostic data, so this cache uses a smaller bound.
     */
    const val MAX_ENTRIES = 256

    private data class Entry(
        val observation: CnameObservation,
        val expiresAtNanos: Long
    )

    private val entries = object : LinkedHashMap<String, Entry>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Entry>?): Boolean =
            size > MAX_ENTRIES
    }

    @Synchronized
    fun get(host: String, nowNanos: Long = System.nanoTime()): CnameObservation? {
        val key = normalize(host)
        if (key.isEmpty()) return null
        val entry = entries[key] ?: return null
        if (entry.expiresAtNanos <= nowNanos) {
            entries.remove(key)
            return null
        }
        return entry.observation
    }

    @Synchronized
    fun put(
        host: String,
        observation: CnameObservation,
        nowNanos: Long = System.nanoTime()
    ): Boolean {
        val key = normalize(host)
        if (key.isEmpty() || observation.status != CnameObservationStatus.OBSERVED) return false
        val ttlSeconds = observation.links.minOfOrNull { it.ttlSeconds } ?: return false
        if (ttlSeconds <= 0L) return false

        entries[key] = Entry(
            observation = observation,
            expiresAtNanos = nowNanos + ttlSeconds * 1_000_000_000L
        )
        return true
    }

    @Synchronized
    fun invalidate(host: String) {
        entries.remove(normalize(host))
    }

    @Synchronized
    fun clear() {
        entries.clear()
    }

    @Synchronized
    fun size(): Int = entries.size

    val size: Int
        @Synchronized get() = entries.size

    fun lookup(host: String, nowNanos: Long = System.nanoTime()): CnameObservation? =
        get(host, nowNanos)

    fun store(
        host: String,
        observation: CnameObservation,
        nowNanos: Long = System.nanoTime()
    ): Boolean = put(host, observation, nowNanos)

    fun remove(host: String) = invalidate(host)

    private fun normalize(host: String): String =
        host.trim().trimEnd('.').lowercase()
}
