package com.aistudio.netgate.testcenter

/**
 * Immutable per-scenario evidence record for a benchmark run.
 *
 * This is a reporting contract only. It does not change classification or
 * production enforcement behavior.
 */
data class BenchmarkScenarioEvidenceRecord private constructor(
    val runId: String,
    val scenarioId: String,
    val catalogVersion: Int,
    val observation: BenchmarkObservation,
    val policyDecision: BenchmarkPolicyResult,
    /**
     * Local delivery/write outcome. This is separate from external evidence
     * because a local write can be accepted without proving prevention.
     */
    val localDeliveryOutcome: BenchmarkExternalResult,
    /**
     * Independently observed external request outcome.
     */
    val externalResult: BenchmarkExternalResult,
    val classification: BenchmarkClassification,
    val evidence: BenchmarkEvidence,
    val traceIds: List<String>
) {
    constructor(
        runId: String,
        scenarioId: String,
        catalogVersion: Int,
        observation: BenchmarkObservation,
        policyDecision: BenchmarkPolicyResult,
        localDeliveryOutcome: BenchmarkExternalResult,
        externalResult: BenchmarkExternalResult,
        classification: BenchmarkClassification,
        evidence: BenchmarkEvidence,
        traceIds: Iterable<String> = emptyList()
    ) : this(
        runId,
        scenarioId,
        catalogVersion,
        observation,
        policyDecision,
        localDeliveryOutcome,
        externalResult,
        classification,
        evidence,
        listOf(*traceIds.toList().toTypedArray())
    )

    fun observationIdentity(): BenchmarkObservationIdentity {
        return BenchmarkObservationIdentity(
            runId = runId,
            scenarioId = scenarioId,
            catalogVersion = catalogVersion,
            observation = observation,
            policyDecision = policyDecision,
            localDeliveryOutcome = localDeliveryOutcome,
            externalResult = externalResult,
            classification = classification,
            evidence = evidence,
            traceIds = traceIds
        )
    }
}

/**
 * Immutable per-run evidence report.
 */
data class BenchmarkRunEvidenceReport private constructor(
    val runId: String,
    val catalogVersion: Int,
    val records: List<BenchmarkScenarioEvidenceRecord>
) {
    constructor(
        runId: String,
        catalogVersion: Int,
        records: Iterable<BenchmarkScenarioEvidenceRecord> = emptyList()
    ) : this(runId, catalogVersion, listOf(*records.toList().toTypedArray()))

    /**
     * Deduplicates exact duplicate observations only.
     *
     * The current model has no separate attempt or request identity. Records
     * that differ in any field remain distinct. Repeated executions that are
     * identical in every field collapse, even if they represent separate
     * attempts. A future contract should add an attempt identity if distinct
     * attempts must be preserved.
     */
    fun deduplicatedRecords(): List<BenchmarkScenarioEvidenceRecord> {
        val seen = linkedSetOf<BenchmarkObservationIdentity>()
        return listOf(*records.filter { seen.add(it.observationIdentity()) }.toTypedArray())
    }
}

data class BenchmarkObservationIdentity private constructor(
    val runId: String,
    val scenarioId: String,
    val catalogVersion: Int,
    val observation: BenchmarkObservation,
    val policyDecision: BenchmarkPolicyResult,
    val localDeliveryOutcome: BenchmarkExternalResult,
    val externalResult: BenchmarkExternalResult,
    val classification: BenchmarkClassification,
    val evidence: BenchmarkEvidence,
    val traceIds: List<String>
) {
    constructor(
        runId: String,
        scenarioId: String,
        catalogVersion: Int,
        observation: BenchmarkObservation,
        policyDecision: BenchmarkPolicyResult,
        localDeliveryOutcome: BenchmarkExternalResult,
        externalResult: BenchmarkExternalResult,
        classification: BenchmarkClassification,
        evidence: BenchmarkEvidence,
        traceIds: Iterable<String> = emptyList()
    ) : this(
        runId,
        scenarioId,
        catalogVersion,
        observation,
        policyDecision,
        localDeliveryOutcome,
        externalResult,
        classification,
        evidence,
        listOf(*traceIds.toList().toTypedArray())
    )
}

/**
 * Metric boundary rules for benchmark reporting.
 */
object BenchmarkMetricBoundaries {
    val SUCCESSFUL_BLOCK_COUNTED_CLASSIFICATIONS: Set<BenchmarkClassification> =
        setOf(BenchmarkClassification.SUCCESSFUL_BLOCK)

    val MISSED_BLOCK_COUNTED_CLASSIFICATIONS: Set<BenchmarkClassification> =
        setOf(BenchmarkClassification.MISSED_BLOCK)

    val FALSE_POSITIVE_COUNTED_CLASSIFICATIONS: Set<BenchmarkClassification> =
        setOf(BenchmarkClassification.FALSE_POSITIVE)

    val EXCLUDED_FROM_SUCCESSFUL_BLOCK_DENOMINATOR: Set<BenchmarkClassification> =
        setOf(BenchmarkClassification.UNSUPPORTED, BenchmarkClassification.INCONCLUSIVE)

    /**
     * Confirmed prevention includes a confirmed blocked ad/tracker and a
     * confirmed prevented legitimate request. A false positive is therefore
     * confirmed prevention of a legitimate request, not successful ad blocking.
     */
    fun isConfirmedPrevention(record: BenchmarkScenarioEvidenceRecord): Boolean {
        return record.classification == BenchmarkClassification.SUCCESSFUL_BLOCK ||
            record.classification == BenchmarkClassification.FALSE_POSITIVE
    }

    fun successfulBlockDenominator(records: List<BenchmarkScenarioEvidenceRecord>): Int {
        return records.count {
            it.classification == BenchmarkClassification.SUCCESSFUL_BLOCK ||
                it.classification == BenchmarkClassification.MISSED_BLOCK
        }
    }

    fun deduplicatedSuccessfulBlockDenominator(records: List<BenchmarkScenarioEvidenceRecord>): Int {
        return successfulBlockDenominator(
            BenchmarkRunEvidenceReport("dedup", 1, records).deduplicatedRecords()
        )
    }
}


/**
 * Immutable run-level aggregation derived from deduplicated scenario evidence.
 */
data class BenchmarkRunEvidenceAggregate private constructor(
    val runId: String,
    val catalogVersion: Int,
    val totalSourceRecords: Int,
    val totalUniqueRecords: Int,
    val successfulBlocks: Int,
    val missedBlocks: Int,
    val falsePositives: Int,
    val expectedAllows: Int,
    val unsupported: Int,
    val inconclusive: Int,
    val successfulBlockDenominator: Int,
    val falsePositiveDenominator: Int,
    val sourceScenarioIds: List<String>
) {
    constructor(
        runId: String,
        catalogVersion: Int,
        totalSourceRecords: Int,
        totalUniqueRecords: Int,
        successfulBlocks: Int,
        missedBlocks: Int,
        falsePositives: Int,
        expectedAllows: Int,
        unsupported: Int,
        inconclusive: Int,
        successfulBlockDenominator: Int,
        falsePositiveDenominator: Int,
        sourceScenarioIds: Iterable<String> = emptyList()
    ) : this(
        runId,
        catalogVersion,
        totalSourceRecords,
        totalUniqueRecords,
        successfulBlocks,
        missedBlocks,
        falsePositives,
        expectedAllows,
        unsupported,
        inconclusive,
        successfulBlockDenominator,
        falsePositiveDenominator,
        listOf(*sourceScenarioIds.toList().toTypedArray())
    )
}

/**
 * Deterministic aggregation from deduplicated scenario evidence.
 */
object BenchmarkEvidenceAggregator {
    fun aggregate(report: BenchmarkRunEvidenceReport): BenchmarkRunEvidenceAggregate {
        val records = report.deduplicatedRecords()
        val successfulBlocks = records.count { it.classification == BenchmarkClassification.SUCCESSFUL_BLOCK }
        val missedBlocks = records.count { it.classification == BenchmarkClassification.MISSED_BLOCK }
        val falsePositives = records.count { it.classification == BenchmarkClassification.FALSE_POSITIVE }
        val expectedAllows = records.count { it.classification == BenchmarkClassification.EXPECTED_ALLOW }
        val unsupported = records.count { it.classification == BenchmarkClassification.UNSUPPORTED }
        val inconclusive = records.count { it.classification == BenchmarkClassification.INCONCLUSIVE }

        return BenchmarkRunEvidenceAggregate(
            runId = report.runId,
            catalogVersion = report.catalogVersion,
            totalSourceRecords = report.records.size,
            totalUniqueRecords = records.size,
            successfulBlocks = successfulBlocks,
            missedBlocks = missedBlocks,
            falsePositives = falsePositives,
            expectedAllows = expectedAllows,
            unsupported = unsupported,
            inconclusive = inconclusive,
            successfulBlockDenominator = successfulBlocks + missedBlocks,
            falsePositiveDenominator = falsePositives + expectedAllows,
            sourceScenarioIds = records.map { it.scenarioId }
        )
    }
}
