package com.aistudio.netgate.testcenter

import com.aistudio.netgate.data.model.EnforcementOutcome
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BenchmarkScenarioEvidenceValidatorTest {

    private val scenario = AdTrackerBenchmarkScenarios.all.first { it.id == "first-party-resource" }

    private fun baseCase(
        localDeliveryOutcome: BenchmarkExternalResult = BenchmarkExternalResult.UNDETERMINED,
        hasBaselineSuccess: Boolean = false,
        hasClientEvidence: Boolean = true,
        hasServerRecord: Boolean = true,
        policy: BenchmarkPolicyResult = BenchmarkPolicyResult.ALLOWED,
        externalResult: BenchmarkExternalResult = BenchmarkExternalResult.REQUEST_COMPLETED
    ) = BenchmarkTestCase(
        testId = scenario.id,
        runId = "validator-run",
        scenarioCategory = scenario.category,
        expectedPolicy = scenario.expectedPolicy,
        resourceKind = scenario.resourceKind,
        protocol = scenario.protocol,
        inspectionCapability = scenario.inspectionCapability,
        observation = BenchmarkObservation.DETECTED,
        policy = policy,
        enforcementOutcome = EnforcementOutcome.NOT_APPLICABLE,
        externalResult = externalResult,
        localDeliveryOutcome = localDeliveryOutcome,
        evidence = BenchmarkEvidence(
            hasUniqueRequestId = true,
            hasServerRecord = hasServerRecord,
            hasBaselineSuccess = hasBaselineSuccess,
            hasClientEvidence = hasClientEvidence,
            correlationMatched = true
        )
    )

    @Test
    fun `local delivery present with baseline success false satisfies local delivery requirement`() {
        val case = baseCase(localDeliveryOutcome = BenchmarkExternalResult.REQUEST_COMPLETED, hasBaselineSuccess = false)
        assertTrue(BenchmarkScenarioEvidenceValidator.hasRequiredEvidence(scenario, case))
    }

    @Test
    fun `baseline success true with local delivery undetermined fails local delivery requirement`() {
        val case = baseCase(localDeliveryOutcome = BenchmarkExternalResult.UNDETERMINED, hasBaselineSuccess = true)
        assertFalse(BenchmarkScenarioEvidenceValidator.hasRequiredEvidence(scenario, case))
    }

    @Test
    fun `local delivery undetermined fails its requirement`() {
        val case = baseCase(localDeliveryOutcome = BenchmarkExternalResult.UNDETERMINED)
        assertFalse(BenchmarkScenarioEvidenceValidator.hasRequiredEvidence(scenario, case))
    }

    @Test
    fun `write accepted alone cannot satisfy local delivery`() {
        val case = baseCase(
            localDeliveryOutcome = BenchmarkExternalResult.UNDETERMINED,
            hasBaselineSuccess = false
        ).copy(enforcementOutcome = EnforcementOutcome.WRITE_ACCEPTED)
        assertFalse(BenchmarkScenarioEvidenceValidator.hasRequiredEvidence(scenario, case))
    }

    @Test
    fun `duplicate server receipts do not create extra evidence`() {
        val case = baseCase(localDeliveryOutcome = BenchmarkExternalResult.REQUEST_COMPLETED, hasServerRecord = true)
        // Boolean evidence stays single-valued regardless of receipt count.
        assertTrue(BenchmarkScenarioEvidenceValidator.hasRequiredEvidence(scenario, case))
        val noReceipt = case.copy(evidence = case.evidence.copy(hasServerRecord = false))
        assertFalse(BenchmarkScenarioEvidenceValidator.hasRequiredEvidence(scenario, noReceipt))
    }

    @Test
    fun `timeout or missing receipt cannot establish confirmed prevention`() {
        val timeoutCase = baseCase(
            localDeliveryOutcome = BenchmarkExternalResult.REQUEST_COMPLETED,
            externalResult = BenchmarkExternalResult.CONNECTION_FAILED
        )
        assertEquals(BenchmarkClassification.INCONCLUSIVE, BenchmarkMeasurementModel.classify(timeoutCase))

        val missingCase = baseCase(
            localDeliveryOutcome = BenchmarkExternalResult.REQUEST_COMPLETED,
            externalResult = BenchmarkExternalResult.REQUEST_NOT_RECEIVED
        )
        assertEquals(BenchmarkClassification.INCONCLUSIVE, BenchmarkMeasurementModel.classify(missingCase))
    }

    @Test
    fun `existing valid compatibility case remains valid`() {
        val compatScenario = AdTrackerBenchmarkScenarios.all.first { it.id == "compat-shared-cdn-first" }
        val case = BenchmarkTestCase(
            testId = compatScenario.id,
            runId = "compat-validator-run",
            scenarioCategory = compatScenario.category,
            expectedPolicy = compatScenario.expectedPolicy,
            resourceKind = compatScenario.resourceKind,
            protocol = compatScenario.protocol,
            inspectionCapability = compatScenario.inspectionCapability,
            observation = BenchmarkObservation.DETECTED,
            policy = compatScenario.expectedPolicy,
            enforcementOutcome = EnforcementOutcome.NOT_APPLICABLE,
            externalResult = BenchmarkExternalResult.REQUEST_COMPLETED,
            localDeliveryOutcome = BenchmarkExternalResult.REQUEST_COMPLETED,
            evidence = BenchmarkEvidence(
                hasUniqueRequestId = true,
                hasServerRecord = true,
                hasBaselineSuccess = true,
                hasClientEvidence = true,
                correlationMatched = true
            )
        )
        assertTrue(BenchmarkScenarioEvidenceValidator.hasRequiredEvidence(compatScenario, case))
        assertEquals(BenchmarkClassification.EXPECTED_ALLOW, BenchmarkMeasurementModel.classify(case))
    }

    @Test
    fun `existing valid false positive case remains valid`() {
        val case = BenchmarkTestCase(
            testId = "collateral-false-positive",
            runId = "fp-validator-run",
            scenarioCategory = "compatibility-shared",
            expectedPolicy = BenchmarkPolicyResult.ALLOWED,
            resourceKind = BenchmarkResourceKind.LEGITIMATE_CONTROL,
            protocol = "http",
            inspectionCapability = BenchmarkInspectionCapability.PROXY,
            observation = BenchmarkObservation.DETECTED,
            policy = BenchmarkPolicyResult.BLOCKED,
            enforcementOutcome = EnforcementOutcome.WRITE_ACCEPTED,
            externalResult = BenchmarkExternalResult.CONNECTION_PREVENTED_CONFIRMED,
            localDeliveryOutcome = BenchmarkExternalResult.REQUEST_COMPLETED,
            evidence = BenchmarkEvidence(
                hasUniqueRequestId = true,
                hasServerRecord = true,
                hasBaselineSuccess = true,
                hasClientEvidence = true,
                correlationMatched = true
            )
        )
        assertEquals(BenchmarkClassification.FALSE_POSITIVE, BenchmarkMeasurementModel.classify(case))
    }
}
