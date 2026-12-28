package com.aistudio.netgate.testcenter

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
                BenchmarkEvidenceRequirement.LOCAL_DELIVERY_OUTCOME -> evidence.hasBaselineSuccess
                BenchmarkEvidenceRequirement.EXTERNAL_REQUEST_OUTCOME -> case.externalResult != BenchmarkExternalResult.UNDETERMINED
            }
        }
    }
}
