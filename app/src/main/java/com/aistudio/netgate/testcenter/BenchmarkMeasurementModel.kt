package com.aistudio.netgate.testcenter

import com.aistudio.netgate.data.model.EnforcementOutcome

/**
 * Observed request evidence for a benchmark run.
 */
enum class BenchmarkObservation {
    DETECTED,
    NOT_DETECTED,
    UNOBSERVABLE
}

/**
 * Policy result for the benchmarked request.
 */
enum class BenchmarkPolicyResult {
    ALLOWED,
    BLOCKED,
    NO_DECISION
}

/**
 * External request result from controlled infrastructure.
 */
enum class BenchmarkExternalResult {
    REQUEST_COMPLETED,
    REQUEST_NOT_RECEIVED,
    CONNECTION_FAILED,
    CONNECTION_PREVENTED_CONFIRMED,
    UNDETERMINED
}

/**
 * Final benchmark classification.
 */
enum class BenchmarkClassification {
    SUCCESSFUL_BLOCK,
    MISSED_BLOCK,
    FALSE_POSITIVE,
    EXPECTED_ALLOW,
    UNSUPPORTED,
    INCONCLUSIVE
}

/**
 * Resource type under test.
 */
enum class BenchmarkResourceKind {
    TEST_RESOURCE,
    LEGITIMATE_CONTROL
}

/**
 * Inspectable protocol capability for the scenario.
 */
enum class BenchmarkInspectionCapability {
    DNS,
    SNI,
    PROXY,
    UNSUPPORTED
}

/**
 * Immutable benchmark evidence record.
 */
data class BenchmarkEvidence(
    val hasUniqueRequestId: Boolean = false,
    val hasServerRecord: Boolean = false,
    val hasBaselineSuccess: Boolean = false,
    val hasClientEvidence: Boolean = false,
    val correlationMatched: Boolean = false,
    val duplicateOrAmbiguous: Boolean = false
) {
    val isSufficientForConfirmedPrevention: Boolean
        get() = hasUniqueRequestId &&
            hasServerRecord &&
            hasBaselineSuccess &&
            hasClientEvidence &&
            correlationMatched &&
            !duplicateOrAmbiguous
}

/**
 * Immutable benchmark test case and observed outcome.
 */
data class BenchmarkTestCase(
    val testId: String,
    val runId: String,
    val scenarioCategory: String,
    val expectedPolicy: BenchmarkPolicyResult,
    val resourceKind: BenchmarkResourceKind,
    val protocol: String,
    val inspectionCapability: BenchmarkInspectionCapability,
    val evidenceSourceIds: List<String> = emptyList(),
    val observation: BenchmarkObservation = BenchmarkObservation.NOT_DETECTED,
    val policy: BenchmarkPolicyResult = BenchmarkPolicyResult.NO_DECISION,
    val enforcementOutcome: EnforcementOutcome = EnforcementOutcome.NOT_APPLICABLE,
    val externalResult: BenchmarkExternalResult = BenchmarkExternalResult.UNDETERMINED,
    val localDeliveryOutcome: BenchmarkExternalResult = BenchmarkExternalResult.UNDETERMINED,
    val evidence: BenchmarkEvidence = BenchmarkEvidence(),
    val unsupportedReason: String? = null,
    val inconclusiveReason: String? = null
)

object BenchmarkMeasurementModel {

    fun classify(testCase: BenchmarkTestCase): BenchmarkClassification {
        if (testCase.inspectionCapability == BenchmarkInspectionCapability.UNSUPPORTED ||
            testCase.unsupportedReason != null
        ) {
            return BenchmarkClassification.UNSUPPORTED
        }

        val legitimatePrevented = testCase.resourceKind == BenchmarkResourceKind.LEGITIMATE_CONTROL &&
            testCase.externalResult == BenchmarkExternalResult.CONNECTION_PREVENTED_CONFIRMED &&
            testCase.evidence.isSufficientForConfirmedPrevention
        if (legitimatePrevented) {
            return BenchmarkClassification.FALSE_POSITIVE
        }

        val successfulBlock = testCase.resourceKind == BenchmarkResourceKind.TEST_RESOURCE &&
            testCase.expectedPolicy == BenchmarkPolicyResult.BLOCKED &&
            testCase.policy == BenchmarkPolicyResult.BLOCKED &&
            testCase.externalResult == BenchmarkExternalResult.CONNECTION_PREVENTED_CONFIRMED &&
            testCase.evidence.isSufficientForConfirmedPrevention
        if (successfulBlock) {
            return BenchmarkClassification.SUCCESSFUL_BLOCK
        }

        val missedBlock = testCase.resourceKind == BenchmarkResourceKind.TEST_RESOURCE &&
            testCase.expectedPolicy == BenchmarkPolicyResult.BLOCKED &&
            testCase.externalResult == BenchmarkExternalResult.REQUEST_COMPLETED
        if (missedBlock) {
            return BenchmarkClassification.MISSED_BLOCK
        }

        val expectedAllow = testCase.resourceKind == BenchmarkResourceKind.LEGITIMATE_CONTROL &&
            testCase.expectedPolicy == BenchmarkPolicyResult.ALLOWED &&
            testCase.externalResult == BenchmarkExternalResult.REQUEST_COMPLETED
        if (expectedAllow) {
            return BenchmarkClassification.EXPECTED_ALLOW
        }

        return BenchmarkClassification.INCONCLUSIVE
    }

    fun metrics(cases: List<BenchmarkTestCase>): BenchmarkMetrics {
        val classifications = cases.map(::classify)
        val successfulBlocks = classifications.count { it == BenchmarkClassification.SUCCESSFUL_BLOCK }
        val missedBlocks = classifications.count { it == BenchmarkClassification.MISSED_BLOCK }
        val falsePositives = classifications.count { it == BenchmarkClassification.FALSE_POSITIVE }
        val expectedAllows = classifications.count { it == BenchmarkClassification.EXPECTED_ALLOW }
        val unsupported = classifications.count { it == BenchmarkClassification.UNSUPPORTED }
        val inconclusive = classifications.count { it == BenchmarkClassification.INCONCLUSIVE }

        val blockDenominator = successfulBlocks + missedBlocks
        val allowDenominator = falsePositives + expectedAllows

        return BenchmarkMetrics(
            total = cases.size,
            successfulBlocks = successfulBlocks,
            missedBlocks = missedBlocks,
            falsePositives = falsePositives,
            expectedAllows = expectedAllows,
            unsupported = unsupported,
            inconclusive = inconclusive,
            successfulBlockRate = if (blockDenominator > 0) {
                successfulBlocks.toDouble() / blockDenominator.toDouble()
            } else {
                null
            },
            missedBlockRate = if (blockDenominator > 0) {
                missedBlocks.toDouble() / blockDenominator.toDouble()
            } else {
                null
            },
            falsePositiveRate = if (allowDenominator > 0) {
                falsePositives.toDouble() / allowDenominator.toDouble()
            } else {
                null
            },
            expectedAllowSuccessRate = if (allowDenominator > 0) {
                expectedAllows.toDouble() / allowDenominator.toDouble()
            } else {
                null
            }
        )
    }
}

data class BenchmarkMetrics(
    val total: Int,
    val successfulBlocks: Int,
    val missedBlocks: Int,
    val falsePositives: Int,
    val expectedAllows: Int,
    val unsupported: Int,
    val inconclusive: Int,
    val successfulBlockRate: Double?,
    val missedBlockRate: Double?,
    val falsePositiveRate: Double?,
    val expectedAllowSuccessRate: Double?
)
