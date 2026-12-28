package com.aistudio.netgate.testcenter

import com.aistudio.netgate.data.model.EnforcementOutcome
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CompatibilityFalsePositiveBenchmarkTest {

    private val newScenarioIds = listOf(
        "compat-first-party-page", "compat-first-party-script", "compat-first-party-style", "compat-first-party-image",
        "compat-essential-bootstrap", "compat-essential-function", "compat-essential-with-ad-blocked",
        "compat-third-party-content", "compat-third-party-dependency",
        "compat-shared-cdn-first", "compat-shared-cdn-second", "compat-shared-host-first", "compat-shared-host-second",
        "false-positive-legitimate-with-ad"
    )

    @Test
    fun `new compatibility scenarios are registered with unique metadata`() {
        val scenarios = AdTrackerBenchmarkScenarios.all.filter { it.id in newScenarioIds }
        assertEquals(newScenarioIds.size, scenarios.size)
        assertEquals(scenarios.size, scenarios.map { it.id }.toSet().size)
        assertTrue(scenarios.all { it.catalogVersion == AD_TRACKER_SCENARIO_CATALOG_VERSION })
        assertTrue(scenarios.all { it.requiredEvidence.isNotEmpty() })
    }

    @Test
    fun `compatibility scenarios complete successfully as expected allow`() {
        val server = ControlledHttpBenchmarkServer()
        assertTrue(server.start())
        try {
            val scenarios = AdTrackerBenchmarkScenarios.all.filter { it.id in newScenarioIds }
            val runId = "compat-run"
            for (scenario in scenarios) {
                val requestId = "request-${scenario.id}"
                val result = BenchmarkRequestTrigger.immediate(server, scenario, runId, requestId)
                assertTrue(result.succeeded)
                assertEquals(1, server.requests(runId = runId, requestId = requestId).size)

                val case = BenchmarkTestCase(
                    testId = scenario.id,
                    runId = runId,
                    scenarioCategory = scenario.category,
                    expectedPolicy = scenario.expectedPolicy,
                    resourceKind = scenario.resourceKind,
                    protocol = scenario.protocol,
                    inspectionCapability = scenario.inspectionCapability,
                    observation = BenchmarkObservation.DETECTED,
                    policy = scenario.expectedPolicy,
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
                assertEquals(BenchmarkClassification.EXPECTED_ALLOW, BenchmarkMeasurementModel.classify(case))
                assertTrue(BenchmarkScenarioEvidenceValidator.hasRequiredEvidence(scenario, case))
            }
        } finally {
            server.stop()
        }
    }

    @Test
    fun `collateral blocking of legitimate resource is false positive when independently confirmed`() {
        val case = BenchmarkTestCase(
            testId = "collateral-false-positive",
            runId = "collateral-run",
            scenarioCategory = "compatibility-shared",
            expectedPolicy = BenchmarkPolicyResult.ALLOWED,
            resourceKind = BenchmarkResourceKind.LEGITIMATE_CONTROL,
            protocol = "http",
            inspectionCapability = BenchmarkInspectionCapability.PROXY,
            observation = BenchmarkObservation.DETECTED,
            policy = BenchmarkPolicyResult.BLOCKED,
            enforcementOutcome = EnforcementOutcome.WRITE_ACCEPTED,
            externalResult = BenchmarkExternalResult.CONNECTION_PREVENTED_CONFIRMED,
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

    @Test
    fun `blocked legitimate request without confirmed prevention is not false positive`() {
        val case = BenchmarkTestCase(
            testId = "unconfirmed-legitimate-block",
            runId = "unconfirmed-run",
            scenarioCategory = "compatibility-shared",
            expectedPolicy = BenchmarkPolicyResult.ALLOWED,
            resourceKind = BenchmarkResourceKind.LEGITIMATE_CONTROL,
            protocol = "http",
            inspectionCapability = BenchmarkInspectionCapability.PROXY,
            observation = BenchmarkObservation.DETECTED,
            policy = BenchmarkPolicyResult.BLOCKED,
            enforcementOutcome = EnforcementOutcome.WRITE_ACCEPTED,
            externalResult = BenchmarkExternalResult.UNDETERMINED,
            evidence = BenchmarkEvidence()
        )
        assertEquals(BenchmarkClassification.INCONCLUSIVE, BenchmarkMeasurementModel.classify(case))
    }

    @Test
    fun `mixed legitimate and ad tracker requests classify independently`() {
        val server = ControlledHttpBenchmarkServer()
        assertTrue(server.start())
        try {
            val legitimate = AdTrackerBenchmarkScenarios.all.first { it.id == "compat-first-party-page" }
            val ad = AdTrackerBenchmarkScenarios.all.first { it.id == "static-banner" }
            server.registerFixture(legitimate.fixturePath, ControlledHttpFixture(legitimate.fixtureId, 200, "ok"))
            server.registerFixture(ad.fixturePath, ControlledHttpFixture(ad.fixtureId, 200, "ok"))

            val runId = "mixed-run"
            val legResult = ControlledHttpClient.fetch("${server.baseUrl()}${legitimate.fixturePath}", runId, "leg-1")
            val adResult = ControlledHttpClient.fetch("${server.baseUrl()}${ad.fixturePath}", runId, "ad-1")
            assertTrue(legResult.succeeded)
            assertTrue(adResult.succeeded)

            val legCase = BenchmarkTestCase(
                testId = legitimate.id,
                runId = runId,
                scenarioCategory = legitimate.category,
                expectedPolicy = legitimate.expectedPolicy,
                resourceKind = legitimate.resourceKind,
                protocol = legitimate.protocol,
                inspectionCapability = legitimate.inspectionCapability,
                observation = BenchmarkObservation.DETECTED,
                policy = legitimate.expectedPolicy,
                enforcementOutcome = EnforcementOutcome.NOT_APPLICABLE,
                externalResult = BenchmarkExternalResult.REQUEST_COMPLETED,
                evidence = BenchmarkEvidence(
                    hasUniqueRequestId = true,
                    hasServerRecord = true,
                    hasBaselineSuccess = true,
                    hasClientEvidence = true,
                    correlationMatched = true
                )
            )
            val adCase = BenchmarkTestCase(
                testId = ad.id,
                runId = runId,
                scenarioCategory = ad.category,
                expectedPolicy = ad.expectedPolicy,
                resourceKind = ad.resourceKind,
                protocol = ad.protocol,
                inspectionCapability = ad.inspectionCapability,
                observation = BenchmarkObservation.DETECTED,
                policy = ad.expectedPolicy,
                enforcementOutcome = EnforcementOutcome.WRITE_ACCEPTED,
                externalResult = BenchmarkExternalResult.REQUEST_COMPLETED,
                evidence = BenchmarkEvidence()
            )
            assertEquals(BenchmarkClassification.EXPECTED_ALLOW, BenchmarkMeasurementModel.classify(legCase))
            assertEquals(BenchmarkClassification.MISSED_BLOCK, BenchmarkMeasurementModel.classify(adCase))
        } finally {
            server.stop()
        }
    }

    @Test
    fun `shared infrastructure scenarios are not automatically advertising`() {
        val shared = AdTrackerBenchmarkScenarios.all.filter { it.category == "compatibility-shared" }
        assertTrue(shared.isNotEmpty())
        assertTrue(shared.all { it.expectedPolicy == BenchmarkPolicyResult.ALLOWED })
        assertTrue(shared.all { it.resourceKind == BenchmarkResourceKind.LEGITIMATE_CONTROL })
    }

    @Test
    fun `missing server receipt remains inconclusive for compatibility scenario`() {
        val scenario = AdTrackerBenchmarkScenarios.all.first { it.id == "compat-shared-cdn-first" }
        val case = BenchmarkTestCase(
            testId = scenario.id,
            runId = "missing-compat-run",
            scenarioCategory = scenario.category,
            expectedPolicy = scenario.expectedPolicy,
            resourceKind = scenario.resourceKind,
            protocol = scenario.protocol,
            inspectionCapability = scenario.inspectionCapability,
            observation = BenchmarkObservation.NOT_DETECTED,
            policy = scenario.expectedPolicy,
            enforcementOutcome = EnforcementOutcome.WRITE_ACCEPTED,
            externalResult = BenchmarkExternalResult.REQUEST_NOT_RECEIVED,
            evidence = BenchmarkEvidence(hasUniqueRequestId = true)
        )
        assertEquals(BenchmarkClassification.INCONCLUSIVE, BenchmarkMeasurementModel.classify(case))
    }

    @Test
    fun `compatibility scenarios are repeatable and clean up`() {
        val server = ControlledHttpBenchmarkServer()
        assertTrue(server.start())
        try {
            val scenario = AdTrackerBenchmarkScenarios.all.first { it.id == "compat-essential-with-ad-blocked" }
            val result1 = BenchmarkRequestTrigger.immediate(server, scenario, "repeat-compat-run", "compat-1")
            val result2 = BenchmarkRequestTrigger.immediate(server, scenario, "repeat-compat-run", "compat-1")
            assertTrue(result1.succeeded)
            assertTrue(result2.succeeded)
            assertEquals(2, server.requests(runId = "repeat-compat-run", requestId = "compat-1").size)
        } finally {
            server.stop()
        }
    }
}
