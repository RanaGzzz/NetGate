package com.aistudio.netgate.testcenter

import com.aistudio.netgate.data.model.EnforcementOutcome
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BenchmarkMeasurementModelTest {

    private fun sufficientEvidence() = BenchmarkEvidence(
        hasUniqueRequestId = true,
        hasServerRecord = true,
        hasBaselineSuccess = true,
        hasClientEvidence = true,
        correlationMatched = true,
        duplicateOrAmbiguous = false
    )

    private fun baseCase(
        resourceKind: BenchmarkResourceKind = BenchmarkResourceKind.TEST_RESOURCE,
        expectedPolicy: BenchmarkPolicyResult = BenchmarkPolicyResult.BLOCKED,
        policy: BenchmarkPolicyResult = BenchmarkPolicyResult.BLOCKED,
        externalResult: BenchmarkExternalResult = BenchmarkExternalResult.UNDETERMINED,
        evidence: BenchmarkEvidence = BenchmarkEvidence(),
        inspectionCapability: BenchmarkInspectionCapability = BenchmarkInspectionCapability.DNS,
        unsupportedReason: String? = null
    ) = BenchmarkTestCase(
        testId = "test-1",
        runId = "run-1",
        scenarioCategory = "hostname",
        expectedPolicy = expectedPolicy,
        resourceKind = resourceKind,
        protocol = "https",
        inspectionCapability = inspectionCapability,
        unsupportedReason = unsupportedReason,
        observation = BenchmarkObservation.DETECTED,
        policy = policy,
        enforcementOutcome = EnforcementOutcome.WRITE_ACCEPTED,
        externalResult = externalResult,
        evidence = evidence
    )

    @Test
    fun `successful block requires confirmed prevention and sufficient evidence`() {
        val case = baseCase(
            externalResult = BenchmarkExternalResult.CONNECTION_PREVENTED_CONFIRMED,
            evidence = sufficientEvidence()
        )

        assertEquals(BenchmarkClassification.SUCCESSFUL_BLOCK, BenchmarkMeasurementModel.classify(case))
    }

    @Test
    fun `block decision with write accepted is not successful block`() {
        val case = baseCase(
            externalResult = BenchmarkExternalResult.UNDETERMINED,
            evidence = sufficientEvidence()
        )

        assertEquals(BenchmarkClassification.INCONCLUSIVE, BenchmarkMeasurementModel.classify(case))
    }

    @Test
    fun `missing server record without sufficient evidence is not successful block`() {
        val case = baseCase(
            externalResult = BenchmarkExternalResult.REQUEST_NOT_RECEIVED,
            evidence = BenchmarkEvidence(hasUniqueRequestId = true)
        )

        assertEquals(BenchmarkClassification.INCONCLUSIVE, BenchmarkMeasurementModel.classify(case))
    }

    @Test
    fun `confirmed prevention without sufficient evidence is inconclusive`() {
        val case = baseCase(
            externalResult = BenchmarkExternalResult.CONNECTION_PREVENTED_CONFIRMED,
            evidence = BenchmarkEvidence(hasUniqueRequestId = true)
        )

        assertEquals(BenchmarkClassification.INCONCLUSIVE, BenchmarkMeasurementModel.classify(case))
    }

    @Test
    fun `request completed despite block expectation is missed block`() {
        val case = baseCase(
            externalResult = BenchmarkExternalResult.REQUEST_COMPLETED
        )

        assertEquals(BenchmarkClassification.MISSED_BLOCK, BenchmarkMeasurementModel.classify(case))
    }

    @Test
    fun `legitimate resource prevented is false positive`() {
        val case = baseCase(
            resourceKind = BenchmarkResourceKind.LEGITIMATE_CONTROL,
            expectedPolicy = BenchmarkPolicyResult.ALLOWED,
            policy = BenchmarkPolicyResult.BLOCKED,
            externalResult = BenchmarkExternalResult.CONNECTION_PREVENTED_CONFIRMED,
            evidence = sufficientEvidence()
        )

        assertEquals(BenchmarkClassification.FALSE_POSITIVE, BenchmarkMeasurementModel.classify(case))
    }

    @Test
    fun `legitimate request completed is expected allow`() {
        val case = baseCase(
            resourceKind = BenchmarkResourceKind.LEGITIMATE_CONTROL,
            expectedPolicy = BenchmarkPolicyResult.ALLOWED,
            policy = BenchmarkPolicyResult.ALLOWED,
            externalResult = BenchmarkExternalResult.REQUEST_COMPLETED
        )

        assertEquals(BenchmarkClassification.EXPECTED_ALLOW, BenchmarkMeasurementModel.classify(case))
    }

    @Test
    fun `unsupported capability is unsupported`() {
        val case = baseCase(
            inspectionCapability = BenchmarkInspectionCapability.UNSUPPORTED,
            unsupportedReason = "protocol not inspected"
        )

        assertEquals(BenchmarkClassification.UNSUPPORTED, BenchmarkMeasurementModel.classify(case))
    }

    @Test
    fun `conflicting evidence is inconclusive`() {
        val case = baseCase(
            policy = BenchmarkPolicyResult.BLOCKED,
            externalResult = BenchmarkExternalResult.REQUEST_COMPLETED
        )

        assertEquals(BenchmarkClassification.MISSED_BLOCK, BenchmarkMeasurementModel.classify(case))
    }

    @Test
    fun `metrics exclude unsupported and inconclusive from rates`() {
        val cases = listOf(
            baseCase(externalResult = BenchmarkExternalResult.CONNECTION_PREVENTED_CONFIRMED, evidence = sufficientEvidence()),
            baseCase(externalResult = BenchmarkExternalResult.REQUEST_COMPLETED),
            baseCase(resourceKind = BenchmarkResourceKind.LEGITIMATE_CONTROL, expectedPolicy = BenchmarkPolicyResult.ALLOWED, policy = BenchmarkPolicyResult.ALLOWED, externalResult = BenchmarkExternalResult.REQUEST_COMPLETED),
            baseCase(inspectionCapability = BenchmarkInspectionCapability.UNSUPPORTED, unsupportedReason = "unsupported"),
            baseCase(externalResult = BenchmarkExternalResult.UNDETERMINED)
        )

        val metrics = BenchmarkMeasurementModel.metrics(cases)

        assertEquals(5, metrics.total)
        assertEquals(1, metrics.successfulBlocks)
        assertEquals(1, metrics.missedBlocks)
        assertEquals(0, metrics.falsePositives)
        assertEquals(1, metrics.expectedAllows)
        assertEquals(1, metrics.unsupported)
        assertEquals(1, metrics.inconclusive)
        assertEquals(0.5, metrics.successfulBlockRate!!, 0.0001)
        assertEquals(0.5, metrics.missedBlockRate!!, 0.0001)
        assertEquals(0.0, metrics.falsePositiveRate!!, 0.0001)
        assertEquals(1.0, metrics.expectedAllowSuccessRate!!, 0.0001)
    }

    @Test
    fun `metrics return null rates when denominators are zero`() {
        val metrics = BenchmarkMeasurementModel.metrics(emptyList())

        assertEquals(0, metrics.total)
        assertNull(metrics.successfulBlockRate)
        assertNull(metrics.missedBlockRate)
        assertNull(metrics.falsePositiveRate)
        assertNull(metrics.expectedAllowSuccessRate)
    }
}
