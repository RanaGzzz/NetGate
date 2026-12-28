package com.aistudio.netgate.testcenter

/**
 * Immutable per-scenario evidence record for a benchmark run.
 *
 * This is a reporting contract only. It does not change classification or
 * production enforcement behavior.
 */
data class BenchmarkScenarioEvidenceRecord(
    val runId: String,
    val scenarioId: String,
    val catalogVersion: Int,
    val observation: BenchmarkObservation,
    val policyDecision: BenchmarkPolicyResult,
    val localDeliveryOutcome: BenchmarkExternalResult,
    val externalResult: BenchmarkExternalResult,
    val classification: BenchmarkClassification,
    val evidence: BenchmarkEvidence,
    val traceIds: List<String> = emptyList()
)

/**
 * Immutable per-run evidence report.
 */
data class BenchmarkRunEvidenceReport(
    val runId: String,
    val catalogVersion: Int,
    val records: List<BenchmarkScenarioEvidenceRecord>
)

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

    fun successfulBlockDenominator(records: List<BenchmarkScenarioEvidenceRecord>): Int {
        return records.count {
            it.classification == BenchmarkClassification.SUCCESSFUL_BLOCK ||
                it.classification == BenchmarkClassification.MISSED_BLOCK
        }
    }

    fun isConfirmedPrevention(record: BenchmarkScenarioEvidenceRecord): Boolean {
        return record.classification == BenchmarkClassification.SUCCESSFUL_BLOCK ||
            record.classification == BenchmarkClassification.FALSE_POSITIVE
    }
}
