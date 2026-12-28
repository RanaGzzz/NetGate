package com.aistudio.netgate.testcenter

/**
 * Metadata-level validation for scenario evidence requirements.
 *
 * This helper does not replace or duplicate the 10.9.1 classification model.
 * It only reports whether the required evidence fields are present.
 */
object BenchmarkScenarioEvidenceValidator {
    fun hasRequiredEvidence(
        scenario: AdTrackerBenchmarkScenario,
        case: BenchmarkTestCase
    ): Boolean {
        val evidence = case.evidence
        return scenario.requiredEvidence.all { requirement ->
            when (requirement) {
                BenchmarkEvidenceRequirement.CLIENT_OBSERVATION -> evidence.hasClientEvidence
                BenchmarkEvidenceRequirement.SERVER_RECEIPT -> evidence.hasServerRecord
                BenchmarkEvidenceRequirement.POLICY_DECISION -> case.policy != BenchmarkPolicyResult.NO_DECISION
                BenchmarkEvidenceRequirement.LOCAL_DELIVERY_OUTCOME -> case.localDeliveryOutcome != BenchmarkExternalResult.UNDETERMINED
                BenchmarkEvidenceRequirement.EXTERNAL_REQUEST_OUTCOME -> case.externalResult != BenchmarkExternalResult.UNDETERMINED
            }
        }
    }
}
