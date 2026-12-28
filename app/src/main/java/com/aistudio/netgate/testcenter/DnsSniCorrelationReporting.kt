package com.aistudio.netgate.testcenter

/**
 * Optional, in-memory DNS/SNI correlation reporting for one benchmark run.
 *
 * This reporting layer does not change existing measurement, classification,
 * or aggregation behavior.
 */
data class BenchmarkDnsSniCorrelationEvidence(
    val observationId: String,
    val runId: String = "",
    val scenarioId: String = "",
    val engine: String,
    val hostname: String = "",
    val attemptId: String? = null,
    val appPackage: String? = null,
    val appUid: Int? = null,
    val destinationIp: String? = null,
    val ipFamily: DnsSniIpFamily = DnsSniIpFamily.UNKNOWN,
    val timestampMs: Long? = null,
    val unsupported: Boolean = false,
    val evidenceId: String = ""
)

data class BenchmarkDnsSniCorrelationReport private constructor(
    val runId: String,
    val dnsObservationIds: List<String>,
    val sniObservationIds: List<String>,
    val groups: List<DnsSniCorrelationGroup>,
    val uncorrelatedDnsObservationIds: List<String>,
    val uncorrelatedSniObservationIds: List<String>,
    val unevaluatedObservationIds: List<String>,
    val limitations: List<String>
) {
    constructor(
        runId: String = "",
        dnsObservationIds: Iterable<String> = emptyList(),
        sniObservationIds: Iterable<String> = emptyList(),
        groups: Iterable<DnsSniCorrelationGroup> = emptyList(),
        uncorrelatedDnsObservationIds: Iterable<String> = emptyList(),
        uncorrelatedSniObservationIds: Iterable<String> = emptyList(),
        unevaluatedObservationIds: Iterable<String> = emptyList(),
        limitations: Iterable<String> = emptyList()
    ) : this(
        runId = runId.trim(),
        dnsObservationIds = listOf(*dnsObservationIds.map { it.trim() }.filter { it.isNotEmpty() }.distinct().sorted().toTypedArray()),
        sniObservationIds = listOf(*sniObservationIds.map { it.trim() }.filter { it.isNotEmpty() }.distinct().sorted().toTypedArray()),
        groups = listOf(*groups.toList().toTypedArray()),
        uncorrelatedDnsObservationIds = listOf(*uncorrelatedDnsObservationIds.map { it.trim() }.filter { it.isNotEmpty() }.distinct().sorted().toTypedArray()),
        uncorrelatedSniObservationIds = listOf(*uncorrelatedSniObservationIds.map { it.trim() }.filter { it.isNotEmpty() }.distinct().sorted().toTypedArray()),
        unevaluatedObservationIds = listOf(*unevaluatedObservationIds.map { it.trim() }.filter { it.isNotEmpty() }.distinct().sorted().toTypedArray()),
        limitations = listOf(*limitations.map { it.trim() }.filter { it.isNotEmpty() }.distinct().toTypedArray())
    )
}

object BenchmarkDnsSniCorrelationAdapter {

    fun toDnsReference(evidence: BenchmarkDnsSniCorrelationEvidence): DnsObservationReference? {
        if (evidence.engine.trim().uppercase() != "DNS") return null
        if (evidence.unsupported) return null
        if (evidence.hostname.isBlank()) return null
        val timestamp = evidence.timestampMs ?: return null
        val observationId = evidence.observationId.trim().ifBlank { evidence.evidenceId.trim() }
        if (observationId.isBlank()) return null
        return DnsObservationReference.of(
            observationId = observationId,
            runId = evidence.runId,
            attemptId = evidence.attemptId,
            hostname = evidence.hostname,
            appPackage = evidence.appPackage,
            appUid = evidence.appUid,
            destinationIp = evidence.destinationIp,
            ipFamily = evidence.ipFamily,
            timestampMs = timestamp
        )
    }

    fun toSniReference(evidence: BenchmarkDnsSniCorrelationEvidence): SniObservationReference? {
        if (evidence.engine.trim().uppercase() != "SNI") return null
        if (evidence.unsupported) return null
        if (evidence.hostname.isBlank()) return null
        val timestamp = evidence.timestampMs ?: return null
        val observationId = evidence.observationId.trim().ifBlank { evidence.evidenceId.trim() }
        if (observationId.isBlank()) return null
        return SniObservationReference.of(
            observationId = observationId,
            runId = evidence.runId,
            attemptId = evidence.attemptId,
            hostname = evidence.hostname,
            appPackage = evidence.appPackage,
            appUid = evidence.appUid,
            destinationIp = evidence.destinationIp,
            ipFamily = evidence.ipFamily,
            timestampMs = timestamp
        )
    }
}

object BenchmarkDnsSniCorrelationReporter {

    fun build(
        runId: String = "",
        evidence: Iterable<BenchmarkDnsSniCorrelationEvidence> = emptyList(),
        timeWindowMillis: Long = 5_000L
    ): BenchmarkDnsSniCorrelationReport {
        val dnsReferences = mutableListOf<DnsObservationReference>()
        val sniReferences = mutableListOf<SniObservationReference>()
        val unevaluated = mutableListOf<String>()
        val inputEvidence = evidence.toList()

        for (item in inputEvidence) {
            val dnsReference = BenchmarkDnsSniCorrelationAdapter.toDnsReference(item)
            val sniReference = BenchmarkDnsSniCorrelationAdapter.toSniReference(item)
            when {
                dnsReference != null -> dnsReferences.add(dnsReference)
                sniReference != null -> sniReferences.add(sniReference)
                else -> {
                    val id = item.observationId.trim().ifBlank { item.evidenceId.trim() }
                    if (id.isNotBlank()) unevaluated.add(id)
                }
            }
        }

        val correlationResult = DnsSniCorrelationEvaluator.evaluate(
            DnsSniCorrelationInput(
                dnsObservations = dnsReferences,
                sniObservations = sniReferences,
                timeWindowMillis = timeWindowMillis
            )
        )

        val limitations = mutableListOf(
            "Correlation is reporting-only and does not change measurement results.",
            "Correlation does not prove that a connection was prevented.",
            "Unsupported or incomplete evidence is not correlated."
        )
        if (unevaluated.isNotEmpty()) {
            limitations.add("Some evidence lacked sufficient fields and was not evaluated.")
        }

        val resolvedRunId = runId.trim().ifBlank {
            inputEvidence
                .map { it.runId.trim() }
                .filter { it.isNotEmpty() }
                .minOrNull()
                .orEmpty()
        }

        return BenchmarkDnsSniCorrelationReport(
            runId = resolvedRunId,
            dnsObservationIds = dnsReferences.map { it.observationId },
            sniObservationIds = sniReferences.map { it.observationId },
            groups = correlationResult.groups,
            uncorrelatedDnsObservationIds = correlationResult.uncorrelatedDnsObservationIds,
            uncorrelatedSniObservationIds = correlationResult.uncorrelatedSniObservationIds,
            unevaluatedObservationIds = unevaluated,
            limitations = limitations
        )
    }
}
