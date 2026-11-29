package com.aistudio.netgate.service

/**
 * Bounded, exact-key cache for "which app owns this socket?" lookups.
 *
 * `ConnectivityManager.getConnectionOwnerUid` is a binder round trip to netd, and the TUN read loop
 * asked it for every intercepted packet and every DNS query. A 4-tuple's owner cannot change while
 * the socket exists, so repeating the lookup for a flow only burns CPU on the packet thread.
 *
 * The key is hashed into a `Long` (no allocation per lookup) but every hit is verified against the
 * stored addresses, ports and protocol, so a hash collision is a miss, never a wrong answer. Entries
 * are capped (LRU, oldest access evicted) and expire after [ttlMs], which keeps the memory footprint
 * fixed and bounds how long a closed-and-reused 4-tuple can be attributed to its previous owner.
 *
 * Not thread-safe; the owner guards it.
 */
internal class BoundedFlowCache<V>(
    private val maxEntries: Int = DEFAULT_MAX_ENTRIES,
    private val ttlMs: Long = DEFAULT_TTL_MS,
    private val clock: () -> Long = { android.os.SystemClock.elapsedRealtime() }
) {

    private class Entry<V>(
        val protocol: Int,
        val srcIp: ByteArray,
        val srcPort: Int,
        val dstIp: ByteArray,
        val dstPort: Int,
        val value: V,
        val expiresAtMs: Long
    )

    private val entries = object : LinkedHashMap<Long, Entry<V>>(maxEntries, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Long, Entry<V>>?): Boolean =
            size > maxEntries
    }

    var hits: Long = 0L
        private set
    var misses: Long = 0L
        private set

    fun get(protocol: Int, srcIp: ByteArray, srcPort: Int, dstIp: ByteArray, dstPort: Int): V? {
        val key = key(protocol, srcIp, srcPort, dstIp, dstPort)
        val entry = entries[key] ?: run {
            misses++
            return null
        }
        if (entry.expiresAtMs <= clock()) {
            entries.remove(key)
            misses++
            return null
        }
        val matches = entry.protocol == protocol &&
            entry.srcPort == srcPort &&
            entry.dstPort == dstPort &&
            entry.srcIp.contentEquals(srcIp) &&
            entry.dstIp.contentEquals(dstIp)
        if (!matches) {
            misses++
            return null
        }
        hits++
        return entry.value
    }

    fun put(protocol: Int, srcIp: ByteArray, srcPort: Int, dstIp: ByteArray, dstPort: Int, value: V) {
        entries[key(protocol, srcIp, srcPort, dstIp, dstPort)] = Entry(
            protocol = protocol,
            srcIp = srcIp.copyOf(),
            srcPort = srcPort,
            dstIp = dstIp.copyOf(),
            dstPort = dstPort,
            value = value,
            expiresAtMs = clock() + ttlMs
        )
    }

    fun clear() {
        entries.clear()
    }

    val size: Int get() = entries.size

    private fun key(protocol: Int, srcIp: ByteArray, srcPort: Int, dstIp: ByteArray, dstPort: Int): Long {
        // FNV-1a over the tuple. Allocation-free; collisions are resolved by the exact comparison above.
        var hash = -0x340d631b7bdddcdbL // 14695981039346656037
        hash = (hash xor protocol.toLong()) * 1099511628211L
        for (b in srcIp) hash = (hash xor (b.toLong() and 0xFF)) * 1099511628211L
        hash = (hash xor srcPort.toLong()) * 1099511628211L
        for (b in dstIp) hash = (hash xor (b.toLong() and 0xFF)) * 1099511628211L
        hash = (hash xor dstPort.toLong()) * 1099511628211L
        return hash
    }

    companion object {
        const val DEFAULT_MAX_ENTRIES = 128
        const val DEFAULT_TTL_MS = 10_000L
    }
}
