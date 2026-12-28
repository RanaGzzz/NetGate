package com.aistudio.netgate.testcenter

import com.aistudio.netgate.data.model.EnforcementOutcome
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AdTrackerBenchmarkScenariosTest {

    @Test
    fun `scenario catalog has stable unique ids and version`() {
        val ids = AdTrackerBenchmarkScenarios.all.map { it.id }
        assertEquals(ids.size, ids.toSet().size)
        assertTrue(AdTrackerBenchmarkScenarios.all.isNotEmpty())
        assertTrue(AdTrackerBenchmarkScenarios.all.all { it.catalogVersion == AD_TRACKER_SCENARIO_CATALOG_VERSION })
        assertEquals(1, AD_TRACKER_SCENARIO_CATALOG_VERSION)
    }

    @Test
    fun `missing server record classifies conservatively`() {
        val case = BenchmarkTestCase(
            testId = "missing-server-record",
            runId = "missing-server-run",
            scenarioCategory = "compatibility",
            expectedPolicy = BenchmarkPolicyResult.BLOCKED,
            resourceKind = BenchmarkResourceKind.TEST_RESOURCE,
            protocol = "http",
            inspectionCapability = BenchmarkInspectionCapability.PROXY,
            observation = BenchmarkObservation.NOT_DETECTED,
            policy = BenchmarkPolicyResult.BLOCKED,
            enforcementOutcome = EnforcementOutcome.WRITE_ACCEPTED,
            externalResult = BenchmarkExternalResult.REQUEST_NOT_RECEIVED,
            evidence = BenchmarkEvidence(hasUniqueRequestId = true)
        )
        assertEquals(BenchmarkClassification.INCONCLUSIVE, BenchmarkMeasurementModel.classify(case))
    }

    @Test
    fun `static and dynamic scenarios record requests and classify correctly`() {
        val server = ControlledHttpBenchmarkServer()
        assertTrue(server.start())
        try {
            for (scenario in AdTrackerBenchmarkScenarios.all) {
                server.registerFixture(scenario.fixturePath, ControlledHttpFixture(scenario.fixtureId, 200, "ok"))
            }
            val runId = "ad-run"
            for (scenario in AdTrackerBenchmarkScenarios.all) {
                val requestId = "request-${scenario.id}"
                val result = ControlledHttpClient.fetch("${server.baseUrl()}${scenario.fixturePath}", runId, requestId)
                assertTrue(result.succeeded)

                val records = server.requests(runId = runId, requestId = requestId)
                assertEquals(1, records.size)
                assertEquals(scenario.fixtureId, records.first().fixtureId)

                val expectedClassification = if (scenario.expectedPolicy == BenchmarkPolicyResult.BLOCKED) {
                    BenchmarkClassification.MISSED_BLOCK
                } else {
                    BenchmarkClassification.EXPECTED_ALLOW
                }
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
                    enforcementOutcome = if (scenario.expectedPolicy == BenchmarkPolicyResult.BLOCKED) {
                        EnforcementOutcome.WRITE_ACCEPTED
                    } else {
                        EnforcementOutcome.NOT_APPLICABLE
                    },
                    externalResult = BenchmarkExternalResult.REQUEST_COMPLETED,
                    evidence = if (scenario.expectedPolicy == BenchmarkPolicyResult.ALLOWED) {
                        BenchmarkEvidence(
                            hasUniqueRequestId = true,
                            hasServerRecord = true,
                            hasBaselineSuccess = true,
                            hasClientEvidence = true,
                            correlationMatched = true
                        )
                    } else {
                        BenchmarkEvidence()
                    }
                )
                assertEquals(expectedClassification, BenchmarkMeasurementModel.classify(case))
            }
        } finally {
            server.stop()
        }
    }

    @Test
    fun `repeated ad requests remain individually recorded`() {
        val server = ControlledHttpBenchmarkServer()
        assertTrue(server.start())
        try {
            val scenario = AdTrackerBenchmarkScenarios.all.first { it.id == "repeated-ad" }
            val runId = "repeat-run"
            val results = BenchmarkRequestTrigger.repeated(server, scenario, runId, "repeat-1", 2)
            assertEquals(2, results.size)
            assertEquals(2, server.requests(runId = runId, requestId = "repeat-1").size)
        } finally {
            server.stop()
        }
    }

    @Test
    fun `delayed ad request completes after deterministic delay`() {
        val server = ControlledHttpBenchmarkServer()
        assertTrue(server.start())
        try {
            val scenario = AdTrackerBenchmarkScenarios.all.first { it.id == "delayed-ad" }
            server.registerFixture(scenario.fixturePath, ControlledHttpFixture(scenario.fixtureId, 200, "ok"))
            Thread.sleep(20)
            val result = ControlledHttpClient.fetch("${server.baseUrl()}${scenario.fixturePath}", "delay-run", "delay-1")
            assertTrue(result.succeeded)
        } finally {
            server.stop()
        }
    }

    @Test
    fun `unsupported protocol scenario is not a successful block`() {
        val case = BenchmarkTestCase(
            testId = "unsupported-protocol",
            runId = "unsupported-run",
            scenarioCategory = "compatibility",
            expectedPolicy = BenchmarkPolicyResult.BLOCKED,
            resourceKind = BenchmarkResourceKind.TEST_RESOURCE,
            protocol = "quic",
            inspectionCapability = BenchmarkInspectionCapability.UNSUPPORTED,
            unsupportedReason = "protocol not benchmarked",
            observation = BenchmarkObservation.UNOBSERVABLE,
            policy = BenchmarkPolicyResult.NO_DECISION,
            externalResult = BenchmarkExternalResult.UNDETERMINED
        )
        assertEquals(BenchmarkClassification.UNSUPPORTED, BenchmarkMeasurementModel.classify(case))
    }
}
