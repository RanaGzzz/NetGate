package com.aistudio.netgate.testcenter

/**
 * Reporting-only correlation between DNS and SNI observations.
 *
 * This model never changes production DNS or SNI behavior. It only describes
 * relationships between already recorded observations.
 */
enum class DnsSniCorrelationConfidence {
    EXACT,
    STRONG,
    WEAK,
    UNCORRELATED,
    AMBIGUOUS
}

enum class DnsSniIpFamily {
    IPV4,
    IPV6,
    UNKNOWN
}

enum class DnsSniCorrelationReason {
    SHARED_ATTEMPT_ID,
    HOSTNAME_MATCH,
    APP_ATTRIBUTION_MATCH,
    DESTINATION_IP_MATCH,
    IP_FAMILY_MATCH,
    WITHIN_TIME_WINDOW,
    CONFLICTING_APP_ATTRIBUTION,
    MULTIPLE_CANDIDATES
}

data class DnsObservationReference(
    val observationId: String,
    val runId: String,
    val attemptId: String?,
    val hostname: String,
    val appPackage: String?,
    val appUid: Int?,
    val destinationIp: String?,
    val ipFamily: DnsSniIpFamily,
    val timestampMs: Long
) {
    init {
        require(observationId.isNotBlank()) { "observationId must not be blank" }
    }

    companion object {
        fun of(
            observationId: String,
            runId: String = "",
            attemptId: String? = null,
            hostname: String,
            appPackage: String? = null,
            appUid: Int? = null,
            destinationIp: String? = null,
            ipFamily: DnsSniIpFamily = DnsSniIpFamily.UNKNOWN,
            timestampMs: Long
        ): DnsObservationReference = DnsObservationReference(
            observationId = observationId.trim(),
            runId = runId.trim(),
            attemptId = attemptId?.trim()?.takeIf { it.isNotEmpty() },
            hostname = normalizeHostValue(hostname),
            appPackage = appPackage?.trim()?.takeIf { it.isNotEmpty() },
            appUid = appUid,
            destinationIp = destinationIp?.trim()?.takeIf { it.isNotEmpty() },
            ipFamily = ipFamily,
            timestampMs = timestampMs
        )
    }
}

data class SniObservationReference(
    val observationId: String,
    val runId: String,
    val attemptId: String?,
    val hostname: String,
    val appPackage: String?,
    val appUid: Int?,
    val destinationIp: String?,
    val ipFamily: DnsSniIpFamily,
    val timestampMs: Long
) {
    init {
        require(observationId.isNotBlank()) { "observationId must not be blank" }
    }

    companion object {
        fun of(
            observationId: String,
            runId: String = "",
            attemptId: String? = null,
            hostname: String,
            appPackage: String? = null,
            appUid: Int? = null,
            destinationIp: String? = null,
            ipFamily: DnsSniIpFamily = DnsSniIpFamily.UNKNOWN,
            timestampMs: Long
        ): SniObservationReference = SniObservationReference(
            observationId = observationId.trim(),
            runId = runId.trim(),
            attemptId = attemptId?.trim()?.takeIf { it.isNotEmpty() },
            hostname = normalizeHostValue(hostname),
            appPackage = appPackage?.trim()?.takeIf { it.isNotEmpty() },
            appUid = appUid,
            destinationIp = destinationIp?.trim()?.takeIf { it.isNotEmpty() },
            ipFamily = ipFamily,
            timestampMs = timestampMs
        )
    }
}

data class DnsSniCorrelationGroup private constructor(
    val dnsObservationIds: List<String>,
    val sniObservationIds: List<String>,
    val confidence: DnsSniCorrelationConfidence,
    val reasons: List<DnsSniCorrelationReason>
) {
    constructor(
        dnsObservationIds: Iterable<String>,
        sniObservationIds: Iterable<String>,
        confidence: DnsSniCorrelationConfidence,
        reasons: Iterable<DnsSniCorrelationReason> = emptyList()
    ) : this(
        dnsObservationIds = listOf(*dnsObservationIds.map { it.trim() }.filter { it.isNotEmpty() }.distinct().sorted().toTypedArray()),
        sniObservationIds = listOf(*sniObservationIds.map { it.trim() }.filter { it.isNotEmpty() }.distinct().sorted().toTypedArray()),
        confidence = confidence,
        reasons = listOf(*reasons.distinct().sortedBy { it.name }.toTypedArray())
    )
}

data class DnsSniCorrelationResult private constructor(
    val groups: List<DnsSniCorrelationGroup>,
    val uncorrelatedDnsObservationIds: List<String>,
    val uncorrelatedSniObservationIds: List<String>
) {
    constructor(
        groups: Iterable<DnsSniCorrelationGroup> = emptyList(),
        uncorrelatedDnsObservationIds: Iterable<String> = emptyList(),
        uncorrelatedSniObservationIds: Iterable<String> = emptyList()
    ) : this(
        groups = listOf(*groups.toList().toTypedArray()),
        uncorrelatedDnsObservationIds = listOf(*uncorrelatedDnsObservationIds.map { it.trim() }.filter { it.isNotEmpty() }.distinct().sorted().toTypedArray()),
        uncorrelatedSniObservationIds = listOf(*uncorrelatedSniObservationIds.map { it.trim() }.filter { it.isNotEmpty() }.distinct().sorted().toTypedArray())
    )
}

data class DnsSniCorrelationInput private constructor(
    val dnsObservations: List<DnsObservationReference>,
    val sniObservations: List<SniObservationReference>,
    val timeWindowMillis: Long
) {
    constructor(
        dnsObservations: Iterable<DnsObservationReference> = emptyList(),
        sniObservations: Iterable<SniObservationReference> = emptyList(),
        timeWindowMillis: Long = 5_000L
    ) : this(
        dnsObservations = listOf(*dnsObservations.toList().toTypedArray()),
        sniObservations = listOf(*sniObservations.toList().toTypedArray()),
        timeWindowMillis = timeWindowMillis.coerceAtLeast(0L)
    )
}

object DnsSniCorrelationEvaluator {

    fun evaluate(input: DnsSniCorrelationInput): DnsSniCorrelationResult {
        val dnsById = input.dnsObservations.associateBy { it.observationId }
        val sniById = input.sniObservations.associateBy { it.observationId }

        val candidatePairs = linkedSetOf<Pair<String, String>>()
        val pairConfidence = linkedMapOf<Pair<String, String>, DnsSniCorrelationConfidence>()
        val pairReasons = linkedMapOf<Pair<String, String>, MutableSet<DnsSniCorrelationReason>>()

        for (dns in input.dnsObservations) {
            for (sni in input.sniObservations) {
                val confidence = pairConfidence(dns, sni, input.timeWindowMillis)
                if (confidence == null) continue
                val key = dns.observationId to sni.observationId
                candidatePairs.add(key)
                pairConfidence[key] = confidence
                pairReasons.getOrPut(key) { linkedSetOf() }.addAll(pairReasonsFor(dns, sni, input.timeWindowMillis))
            }
        }

        // Build connected components so one-to-many and many-to-many matches become
        // ambiguous instead of being arbitrarily reduced to one pair.
        val dnsToSni = linkedMapOf<String, MutableSet<String>>()
        val sniToDns = linkedMapOf<String, MutableSet<String>>()
        for ((dnsId, sniId) in candidatePairs) {
            dnsToSni.getOrPut(dnsId) { linkedSetOf() }.add(sniId)
            sniToDns.getOrPut(sniId) { linkedSetOf() }.add(dnsId)
        }

        val visitedDns = linkedSetOf<String>()
        val visitedSni = linkedSetOf<String>()
        val groups = mutableListOf<DnsSniCorrelationGroup>()

        fun visitComponent(startDnsId: String) {
            val componentDns = linkedSetOf<String>()
            val componentSni = linkedSetOf<String>()
            val queueDns = ArrayDeque<String>()
            val queueSni = ArrayDeque<String>()
            queueDns.add(startDnsId)
            componentDns.add(startDnsId)

            while (queueDns.isNotEmpty() || queueSni.isNotEmpty()) {
                while (queueDns.isNotEmpty()) {
                    val dnsId = queueDns.removeFirst()
                    for (sniId in dnsToSni[dnsId].orEmpty()) {
                        if (componentSni.add(sniId)) queueSni.add(sniId)
                    }
                }
                while (queueSni.isNotEmpty()) {
                    val sniId = queueSni.removeFirst()
                    for (dnsId in sniToDns[sniId].orEmpty()) {
                        if (componentDns.add(dnsId)) queueDns.add(dnsId)
                    }
                }
            }

            val componentPairs = componentDns.flatMap { dnsId ->
                componentSni.map { sniId -> dnsId to sniId }
            }.filter { it in candidatePairs }

            val exactAttemptIds = componentPairs.mapNotNull { (dnsId, sniId) ->
                val dns = dnsById[dnsId]
                val sni = sniById[sniId]
                if (dns != null && sni != null && dns.attemptId != null && dns.attemptId == sni.attemptId) {
                    dns.attemptId
                } else {
                    null
                }
            }.distinct()

            val ambiguous = componentDns.size > 1 || componentSni.size > 1 || exactAttemptIds.size > 1

            val confidence = if (ambiguous) {
                DnsSniCorrelationConfidence.AMBIGUOUS
            } else {
                componentPairs.firstOrNull()?.let { pairConfidence[it] }
                    ?: DnsSniCorrelationConfidence.UNCORRELATED
            }

            val reasons = if (ambiguous) {
                (componentPairs.flatMap { pairReasons[it].orEmpty() }.toSet() +
                    DnsSniCorrelationReason.MULTIPLE_CANDIDATES).toList()
            } else {
                componentPairs.firstOrNull()?.let { pairReasons[it].orEmpty() }?.toList().orEmpty()
            }

            groups.add(
                DnsSniCorrelationGroup(
                    dnsObservationIds = componentDns,
                    sniObservationIds = componentSni,
                    confidence = confidence,
                    reasons = reasons
                )
            )

            visitedDns.addAll(componentDns)
            visitedSni.addAll(componentSni)
        }

        for (dnsId in input.dnsObservations.map { it.observationId }) {
            if (dnsId !in visitedDns && dnsId in dnsToSni) {
                visitComponent(dnsId)
            }
        }

        // Isolated candidates without a connected component entry point are already handled above.
        // Remaining candidates are grouped by their single pair.
        for ((dnsId, sniId) in candidatePairs) {
            if (dnsId in visitedDns || sniId in visitedSni) continue
            visitComponent(dnsId)
        }

        val groupedDns = groups.flatMap { it.dnsObservationIds }.toSet()
        val groupedSni = groups.flatMap { it.sniObservationIds }.toSet()
        val uncorrelatedDns = input.dnsObservations.map { it.observationId }.filter { it !in groupedDns }
        val uncorrelatedSni = input.sniObservations.map { it.observationId }.filter { it !in groupedSni }

        return DnsSniCorrelationResult(
            groups = groups.sortedWith(compareBy({ it.dnsObservationIds.joinToString() }, { it.sniObservationIds.joinToString() })),
            uncorrelatedDnsObservationIds = uncorrelatedDns,
            uncorrelatedSniObservationIds = uncorrelatedSni
        )
    }

    private fun pairConfidence(
        dns: DnsObservationReference,
        sni: SniObservationReference,
        timeWindowMillis: Long
    ): DnsSniCorrelationConfidence? {
        if (dns.hostname.isEmpty() || dns.hostname != sni.hostname) return null

        val conflictingApp = dns.appPackage != null && sni.appPackage != null && dns.appPackage != sni.appPackage
        if (conflictingApp) return null

        val withinWindow = kotlin.math.abs(dns.timestampMs - sni.timestampMs) <= timeWindowMillis
        val sameApp = dns.appPackage != null && dns.appPackage == sni.appPackage
        val sameUid = dns.appUid != null && dns.appUid == sni.appUid
        val sharedIp = dns.destinationIp != null && dns.destinationIp == sni.destinationIp
        val sameIpFamily = dns.ipFamily != DnsSniIpFamily.UNKNOWN &&
            dns.ipFamily == sni.ipFamily

        val sharedAttempt = dns.attemptId != null && dns.attemptId == sni.attemptId

        if (sharedAttempt) {
            return DnsSniCorrelationConfidence.EXACT
        }

        if (sameApp && (sameUid || sharedIp) && sameIpFamily && withinWindow) {
            return DnsSniCorrelationConfidence.STRONG
        }

        if (withinWindow) {
            return DnsSniCorrelationConfidence.WEAK
        }

        if (sharedIp && sameIpFamily) {
            return DnsSniCorrelationConfidence.WEAK
        }

        return null
    }

    private fun pairReasonsFor(
        dns: DnsObservationReference,
        sni: SniObservationReference,
        timeWindowMillis: Long
    ): Set<DnsSniCorrelationReason> {
        val reasons = linkedSetOf<DnsSniCorrelationReason>()
        if (dns.attemptId != null && dns.attemptId == sni.attemptId) {
            reasons.add(DnsSniCorrelationReason.SHARED_ATTEMPT_ID)
        }
        reasons.add(DnsSniCorrelationReason.HOSTNAME_MATCH)
        if (dns.appPackage != null && dns.appPackage == sni.appPackage) {
            reasons.add(DnsSniCorrelationReason.APP_ATTRIBUTION_MATCH)
        }
        if (dns.destinationIp != null && dns.destinationIp == sni.destinationIp) {
            reasons.add(DnsSniCorrelationReason.DESTINATION_IP_MATCH)
        }
        if (dns.ipFamily != DnsSniIpFamily.UNKNOWN && dns.ipFamily == sni.ipFamily) {
            reasons.add(DnsSniCorrelationReason.IP_FAMILY_MATCH)
        }
        if (kotlin.math.abs(dns.timestampMs - sni.timestampMs) <= timeWindowMillis) {
            reasons.add(DnsSniCorrelationReason.WITHIN_TIME_WINDOW)
        }
        return reasons
    }

}

private fun normalizeHostValue(value: String): String {
    return value.trim().trimEnd('.').lowercase()
}
