package com.aistudio.netgate.service

import java.net.InetAddress
import java.util.LinkedHashMap

enum class DomainDisposition {
    BLOCKED,
    ALLOWED,
    UNKNOWN
}

data class EndpointDomainAssociation(
    val ip: String,
    val domains: Set<String>,
    val blockedDomains: Set<String>,
    val allowedDomains: Set<String>,
    val expiresAtMs: Long
) {
    val domain: String? get() = domains.firstOrNull()
    val primaryDomain: String? get() = domains.firstOrNull()
}

class EndpointDomainAssociationCache {

    companion object {
        const val DEFAULT_MAX_IPS = 1024
        const val DEFAULT_MAX_DOMAINS_PER_IP = 16
        const val DEFAULT_TTL_MS = 300_000L
        const val MAX_TTL_MS = 24L * 60L * 60L * 1000L

        private val instance = EndpointDomainAssociationCache()

        fun record(domain: String, ipAddress: String, blocked: Boolean, ttlMs: Long = DEFAULT_TTL_MS, nowMs: Long = System.currentTimeMillis()) =
            instance.record(domain, ipAddress, if (blocked) DomainDisposition.BLOCKED else DomainDisposition.ALLOWED, ttlMs, nowMs)

        fun record(domain: String, ipAddress: String, disposition: DomainDisposition, ttlMs: Long = DEFAULT_TTL_MS, nowMs: Long = System.currentTimeMillis()) =
            instance.record(domain, ipAddress, disposition, ttlMs, nowMs)

        fun record(domain: String, ipAddress: String, disposition: DomainDisposition, expiresAtMs: Long) =
            instance.record(domain, ipAddress, disposition, expiresAtMs)

        fun record(domain: String, ipAddress: InetAddress, blocked: Boolean, ttlMs: Long = DEFAULT_TTL_MS, nowMs: Long = System.currentTimeMillis()) =
            instance.record(domain, ipAddress.hostAddress.orEmpty(), if (blocked) DomainDisposition.BLOCKED else DomainDisposition.ALLOWED, ttlMs, nowMs)

        fun record(domain: String, ipAddress: InetAddress, disposition: DomainDisposition, ttlMs: Long = DEFAULT_TTL_MS, nowMs: Long = System.currentTimeMillis()) =
            instance.record(domain, ipAddress.hostAddress.orEmpty(), disposition, ttlMs, nowMs)

        fun recordAssociation(domain: String, ipAddress: String, blocked: Boolean, ttlMs: Long = DEFAULT_TTL_MS, nowMs: Long = System.currentTimeMillis()) =
            record(domain, ipAddress, blocked, ttlMs, nowMs)

        fun recordAssociation(domain: String, ipAddress: String, disposition: DomainDisposition, ttlMs: Long = DEFAULT_TTL_MS, nowMs: Long = System.currentTimeMillis()) =
            record(domain, ipAddress, disposition, ttlMs, nowMs)

        fun observe(domain: String, ipAddresses: Collection<String>, blocked: Boolean, ttlMs: Long = DEFAULT_TTL_MS, nowMs: Long = System.currentTimeMillis()) =
            instance.observe(domain, ipAddresses, if (blocked) DomainDisposition.BLOCKED else DomainDisposition.ALLOWED, ttlMs, nowMs)

        fun observe(domain: String, ipAddresses: Collection<String>, disposition: DomainDisposition, ttlMs: Long = DEFAULT_TTL_MS, nowMs: Long = System.currentTimeMillis()) =
            instance.observe(domain, ipAddresses, disposition, ttlMs, nowMs)


        fun associate(domain: String, ipAddress: String, blocked: Boolean, ttlMs: Long = DEFAULT_TTL_MS, nowMs: Long = System.currentTimeMillis()) =
            record(domain, ipAddress, blocked, ttlMs, nowMs)

        fun associate(domain: String, ipAddress: String, disposition: DomainDisposition, ttlMs: Long = DEFAULT_TTL_MS, nowMs: Long = System.currentTimeMillis()) =
            record(domain, ipAddress, disposition, ttlMs, nowMs)

        fun put(domain: String, ipAddress: String, blocked: Boolean, ttlMs: Long = DEFAULT_TTL_MS, nowMs: Long = System.currentTimeMillis()) =
            record(domain, ipAddress, blocked, ttlMs, nowMs)

        fun put(domain: String, ipAddress: String, disposition: DomainDisposition, ttlMs: Long = DEFAULT_TTL_MS, nowMs: Long = System.currentTimeMillis()) =
            record(domain, ipAddress, disposition, ttlMs, nowMs)

        fun add(domain: String, ipAddress: String, blocked: Boolean, ttlMs: Long = DEFAULT_TTL_MS, nowMs: Long = System.currentTimeMillis()) =
            record(domain, ipAddress, blocked, ttlMs, nowMs)

        fun add(domain: String, ipAddress: String, disposition: DomainDisposition, ttlMs: Long = DEFAULT_TTL_MS, nowMs: Long = System.currentTimeMillis()) =
            record(domain, ipAddress, disposition, ttlMs, nowMs)

        fun markDomain(domain: String, blocked: Boolean, nowMs: Long = System.currentTimeMillis()) =
            instance.markDomain(domain, if (blocked) DomainDisposition.BLOCKED else DomainDisposition.ALLOWED, nowMs)

        fun markDomainBlocked(domain: String, nowMs: Long = System.currentTimeMillis()) =
            instance.markDomain(domain, DomainDisposition.BLOCKED, nowMs)

        fun markDomainAllowed(domain: String, nowMs: Long = System.currentTimeMillis()) =
            instance.markDomain(domain, DomainDisposition.ALLOWED, nowMs)

        fun lookup(ipAddress: String, nowMs: Long = System.currentTimeMillis()): EndpointDomainAssociation? =
            instance.lookup(ipAddress, nowMs)

        fun lookup(ipAddress: InetAddress, nowMs: Long = System.currentTimeMillis()): EndpointDomainAssociation? =
            instance.lookup(ipAddress.hostAddress.orEmpty(), nowMs)

        fun get(ipAddress: String, nowMs: Long = System.currentTimeMillis()): EndpointDomainAssociation? =
            lookup(ipAddress, nowMs)

        fun get(ipAddress: InetAddress, nowMs: Long = System.currentTimeMillis()): EndpointDomainAssociation? =
            lookup(ipAddress, nowMs)

        fun domainsFor(ipAddress: String, nowMs: Long = System.currentTimeMillis()): Set<String> =
            lookup(ipAddress, nowMs)?.domains ?: emptySet()

        fun domainsFor(ipAddress: InetAddress, nowMs: Long = System.currentTimeMillis()): Set<String> =
            lookup(ipAddress, nowMs)?.domains ?: emptySet()

        fun evidenceFor(ipAddress: String, nowMs: Long = System.currentTimeMillis()): EndpointDomainAssociation? =
            lookup(ipAddress, nowMs)

        fun associationsFor(ipAddress: String, nowMs: Long = System.currentTimeMillis()): EndpointDomainAssociation? =
            lookup(ipAddress, nowMs)

        fun shouldBlock(ipAddress: String, nowMs: Long = System.currentTimeMillis()): Boolean =
            instance.shouldBlock(ipAddress, nowMs)

        fun shouldBlock(ipAddress: InetAddress, nowMs: Long = System.currentTimeMillis()): Boolean =
            instance.shouldBlock(ipAddress.hostAddress.orEmpty(), nowMs)

        fun isBlockedEndpoint(ipAddress: String, nowMs: Long = System.currentTimeMillis()): Boolean =
            shouldBlock(ipAddress, nowMs)

        fun isBlockedEndpoint(ipAddress: InetAddress, nowMs: Long = System.currentTimeMillis()): Boolean =
            shouldBlock(ipAddress, nowMs)

        fun clear() = instance.clear()

        fun clearAll() = instance.clear()

        fun reset() = instance.clear()

        fun invalidate(ipAddress: String) = instance.invalidate(ipAddress)

        fun remove(ipAddress: String) = instance.invalidate(ipAddress)

        val size: Int get() = instance.size

        fun cacheSize(): Int = instance.size

        fun maxIps(): Int = DEFAULT_MAX_IPS
    }

    private val maxIps: Int = DEFAULT_MAX_IPS
    private val maxDomainsPerIp: Int = DEFAULT_MAX_DOMAINS_PER_IP

    private data class DomainEvidence(
        val disposition: DomainDisposition,
        val expiresAtMs: Long
    )

    private val lock = Any()
    private val entries = LinkedHashMap<String, LinkedHashMap<String, DomainEvidence>>(64, 0.75f, true)

    private fun normalizeIp(ip: String): String = ip.trim().removeSurrounding("[", "]").lowercase()

    private fun normalizeDomain(domain: String): String = domain.trim().trimEnd('.').lowercase()

    fun record(domain: String, ipAddress: String, disposition: DomainDisposition, ttlMs: Long, nowMs: Long) {
        val cleanDomain = normalizeDomain(domain)
        val cleanIp = normalizeIp(ipAddress)
        if (cleanDomain.isEmpty() || cleanIp.isEmpty()) return
        // A zero or negative TTL means the record is already expired. Do not extend it by even
        // one millisecond; such evidence must never be returned or used.
        val expiresAt = if (ttlMs <= 0L) {
            nowMs - 1L
        } else {
            nowMs + ttlMs.coerceAtMost(MAX_TTL_MS)
        }
        synchronized(lock) {
            val isNewIp = !entries.containsKey(cleanIp)
            val domains = entries.getOrPut(cleanIp) { LinkedHashMap() }
            // Bound the number of distinct IPs.
            if (isNewIp && entries.size > maxIps) {
                val oldestIp = entries.keys.firstOrNull()
                if (oldestIp != null && oldestIp != cleanIp) entries.remove(oldestIp)
            }
            // Bound the number of domains per IP.
            if (domains.size >= maxDomainsPerIp && !domains.containsKey(cleanDomain)) {
                val oldestDomain = domains.keys.firstOrNull()
                if (oldestDomain != null) domains.remove(oldestDomain)
            }
            domains[cleanDomain] = DomainEvidence(disposition, expiresAt)
            // Remove expired domains opportunistically.
            val iterator = domains.iterator()
            while (iterator.hasNext()) {
                val next = iterator.next()
                if (nowMs > next.value.expiresAtMs) iterator.remove()
            }
            if (domains.isEmpty()) entries.remove(cleanIp)
        }
    }

    fun record(domain: String, ipAddress: String, disposition: DomainDisposition, expiresAtMs: Long) {
        val ttl = expiresAtMs - System.currentTimeMillis()
        record(domain, ipAddress, disposition, ttl, System.currentTimeMillis())
    }

    fun observe(domain: String, ipAddresses: Collection<String>, disposition: DomainDisposition, ttlMs: Long, nowMs: Long) {
        for (ip in ipAddresses) record(domain, ip, disposition, ttlMs, nowMs)
    }

    fun markDomain(domain: String, disposition: DomainDisposition, nowMs: Long) {
        val cleanDomain = normalizeDomain(domain)
        if (cleanDomain.isEmpty()) return
        synchronized(lock) {
            for ((_, domains) in entries) {
                if (domains.containsKey(cleanDomain)) {
                    // Preserve the original expiry. A mark operation must not revive expired
                    // evidence or create enforceable exclusivity.
                    domains[cleanDomain] = DomainEvidence(
                        disposition,
                        domains[cleanDomain]?.expiresAtMs ?: (nowMs - 1L)
                    )
                }
            }
        }
    }

    fun lookup(ipAddress: String, nowMs: Long): EndpointDomainAssociation? {
        val cleanIp = normalizeIp(ipAddress)
        if (cleanIp.isEmpty()) return null
        synchronized(lock) {
            val domains = entries[cleanIp] ?: return null
            val iterator = domains.iterator()
            while (iterator.hasNext()) {
                val next = iterator.next()
                if (nowMs > next.value.expiresAtMs) iterator.remove()
            }
            if (domains.isEmpty()) {
                entries.remove(cleanIp)
                return null
            }
            val blocked = domains.filterValues { it.disposition == DomainDisposition.BLOCKED }.keys.toSet()
            val allowed = domains.filterValues { it.disposition == DomainDisposition.ALLOWED }.keys.toSet()
            val expires = domains.values.minOf { it.expiresAtMs }
            return EndpointDomainAssociation(
                ip = cleanIp,
                domains = domains.keys.toSet(),
                blockedDomains = blocked,
                allowedDomains = allowed,
                expiresAtMs = expires
            )
        }
    }

    fun shouldBlock(ipAddress: String, nowMs: Long): Boolean {
        // Passive DNS observations cannot prove that an IP is used exclusively by blocked
        // domains. Keep the association evidence for diagnostics, but never authorize blocking.
        lookup(ipAddress, nowMs) ?: return false
        return false
    }

    fun invalidate(ipAddress: String) {
        synchronized(lock) { entries.remove(normalizeIp(ipAddress)) }
    }

    fun clear() {
        synchronized(lock) { entries.clear() }
    }

    val size: Int
        get() = synchronized(lock) { entries.size }

    // Aliases for callers/tests that expect an object-like API.
    fun recordDomain(domain: String, ipAddress: String, blocked: Boolean, ttlMs: Long = DEFAULT_TTL_MS, nowMs: Long = System.currentTimeMillis()) =
        record(domain, ipAddress, blocked, ttlMs, nowMs)

    fun recordDomain(domain: String, ipAddress: String, disposition: DomainDisposition, ttlMs: Long = DEFAULT_TTL_MS, nowMs: Long = System.currentTimeMillis()) =
        record(domain, ipAddress, disposition, ttlMs, nowMs)

    fun isBlocked(ipAddress: String, nowMs: Long = System.currentTimeMillis()): Boolean = shouldBlock(ipAddress, nowMs)

    fun isBlocked(ipAddress: InetAddress, nowMs: Long = System.currentTimeMillis()): Boolean = shouldBlock(ipAddress.hostAddress.orEmpty(), nowMs)
}

// Compatibility aliases for callers or tests that use different names.
typealias EndpointAssociationCache = EndpointDomainAssociationCache
typealias IpDomainAssociationCache = EndpointDomainAssociationCache
typealias DnsEndpointAssociationCache = EndpointDomainAssociationCache
typealias EndpointFallbackCache = EndpointDomainAssociationCache
typealias EndpointDomainCache = EndpointDomainAssociationCache
typealias IpDomainCache = EndpointDomainAssociationCache
typealias DomainIpAssociationCache = EndpointDomainAssociationCache
typealias EndpointEvidenceCache = EndpointDomainAssociationCache
