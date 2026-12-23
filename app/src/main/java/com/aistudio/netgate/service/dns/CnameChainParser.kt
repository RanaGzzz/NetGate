package com.aistudio.netgate.service.dns

/**
 * Diagnostic-only CNAME observation.
 *
 * This parser reports alias relationships that were already present in a DNS response.
 * It does not classify aliases as trackers and it does not change DNS policy or enforcement.
 */
object CnameChainParser {

    const val MAX_HOPS = 8

    fun observe(responsePayload: ByteArray?, queriedHost: String): CnameObservation {
        val normalizedHost = normalizeName(queriedHost)
        if (responsePayload == null || responsePayload.size < 12 || normalizedHost.isEmpty()) {
            return CnameObservation.unavailable(normalizedHost)
        }

        val parsed = DnsAnswerParser.parse(responsePayload) ?: return CnameObservation.unavailable(normalizedHost)
        if (parsed.isTruncated) return CnameObservation.unavailable(normalizedHost)
        if (parsed.rcode != 0) return CnameObservation.unavailable(normalizedHost)
        if (parsed.answers.isEmpty()) return CnameObservation.none(normalizedHost)

        val links = DnsAnswerParser.extractCnameLinks(parsed)
        if (links.isEmpty()) return CnameObservation.none(normalizedHost)

        val aliasByOwner = LinkedHashMap<String, CnameLink>()
        links.forEach { link ->
            aliasByOwner.putIfAbsent(link.owner, link)
        }

        val chainLinks = mutableListOf<CnameLink>()
        val chain = mutableListOf(normalizedHost)
        val seen = mutableSetOf(normalizedHost)
        var current = normalizedHost
        var hasCycle = false
        var truncatedByHopLimit = false
        var hops = 0

        while (true) {
            val link = aliasByOwner[current] ?: break
            if (hops >= MAX_HOPS) {
                truncatedByHopLimit = true
                break
            }
            if (link.target in seen) {
                hasCycle = true
                break
            }
            chainLinks += link
            chain += link.target
            seen += link.target
            current = link.target
            hops++
        }

        val status = if (chainLinks.isEmpty()) {
            CnameObservationStatus.NONE
        } else {
            CnameObservationStatus.OBSERVED
        }

        val finalTarget = when {
            chainLinks.isEmpty() -> normalizedHost
            hasCycle || truncatedByHopLimit -> null
            else -> current
        }

        return CnameObservation(
            queriedHost = normalizedHost,
            status = status,
            links = links,
            chain = if (chainLinks.isEmpty()) listOf(normalizedHost) else chain,
            finalTarget = finalTarget,
            hasCycle = hasCycle,
            truncatedByHopLimit = truncatedByHopLimit,
            observedAtMs = System.currentTimeMillis()
        )
    }

    private fun normalizeName(name: String): String =
        name.trim().trimEnd('.').lowercase()
}

// Compatibility aliases for callers that use a different parser name.
val DnsCnameParser = CnameChainParser
val CnameObservationParser = CnameChainParser
