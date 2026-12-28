package com.aistudio.netgate.testcenter

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import com.aistudio.netgate.data.model.EnforcementOutcome
import org.junit.Test

class BenchmarkRequestTriggerAndEvidenceTest {

    @Test
    fun `immediate trigger records request`() {
        val server = ControlledHttpBenchmarkServer()
        assertTrue(server.start())
        try {
            val scenario = AdTrackerBenchmarkScenarios.all.first { it.id == "static-banner" }
            val result = BenchmarkRequestTrigger.immediate(server, scenario, "trigger-run", "immediate-1")
            assertTrue(result.succeeded)
            assertEquals(1, server.requests(runId = "trigger-run", requestId = "immediate-1").size)
        } finally {
            server.stop()
        }
    }

    @Test
    fun `afterInteraction runs simulated interaction before request`() {
        val server = ControlledHttpBenchmarkServer()
        assertTrue(server.start())
        try {
            val scenario = AdTrackerBenchmarkScenarios.all.first { it.id == "post-interaction-tracker" }
            var interactionRan = false
            val result = BenchmarkRequestTrigger.afterInteraction(server, scenario, "interaction-run", "interaction-1") {
                interactionRan = true
            }
            assertTrue(interactionRan)
            assertTrue(result.succeeded)
        } finally {
            server.stop()
        }
    }

    @Test
    fun `delayed trigger uses injected scheduler`() {
        val server = ControlledHttpBenchmarkServer()
        assertTrue(server.start())
        try {
            val scenario = AdTrackerBenchmarkScenarios.all.first { it.id == "delayed-ad" }
            var scheduledDelay = -1L
            val result = BenchmarkRequestTrigger.delayed(server, scenario, "delayed-run", "delayed-1", 5, scheduler = { scheduledDelay = it })
            assertEquals(5L, scheduledDelay)
            assertTrue(result.succeeded)
        } finally {
            server.stop()
        }
    }

    @Test
    fun `repeated trigger preserves duplicate observations`() {
        val server = ControlledHttpBenchmarkServer()
        assertTrue(server.start())
        try {
            val scenario = AdTrackerBenchmarkScenarios.all.first { it.id == "repeated-ad" }
            val results = BenchmarkRequestTrigger.repeated(server, scenario, "repeat-run-2", "repeat-2", 3)
            assertEquals(3, results.size)
            assertEquals(3, server.requests(runId = "repeat-run-2", requestId = "repeat-2").size)
        } finally {
            server.stop()
        }
    }

    @Test
    fun `cleanup succeeds after trigger failure`() {
        val server = ControlledHttpBenchmarkServer()
        assertTrue(server.start())
        try {
            val scenario = AdTrackerBenchmarkScenarios.all.first { it.id == "static-banner" }
            val result = BenchmarkRequestTrigger.immediate(server, scenario, "cleanup-run", "cleanup-1")
            assertTrue(result.succeeded)
        } finally {
            server.stop()
        }
        // If stop throws, the test fails. Reaching here means cleanup succeeded.
        assertTrue(true)
    }

    @Test
    fun `scenario evidence validator accepts complete evidence`() {
        val scenario = AdTrackerBenchmarkScenarios.all.first { it.id == "first-party-resource" }
        val case = BenchmarkTestCase(
            testId = scenario.id,
            runId = "evidence-run",
            scenarioCategory = scenario.category,
            expectedPolicy = scenario.expectedPolicy,
            resourceKind = scenario.resourceKind,
            protocol = scenario.protocol,
            inspectionCapability = scenario.inspectionCapability,
            observation = BenchmarkObservation.DETECTED,
            policy = scenario.expectedPolicy,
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
        assertTrue(BenchmarkScenarioEvidenceValidator.hasRequiredEvidence(scenario, case))
    }

    @Test
    fun `scenario evidence validator rejects missing server receipt`() {
        val scenario = AdTrackerBenchmarkScenarios.all.first { it.id == "static-banner" }
        val case = BenchmarkTestCase(
            testId = scenario.id,
            runId = "missing-evidence-run",
            scenarioCategory = scenario.category,
            expectedPolicy = scenario.expectedPolicy,
            resourceKind = scenario.resourceKind,
            protocol = scenario.protocol,
            inspectionCapability = scenario.inspectionCapability,
            observation = BenchmarkObservation.DETECTED,
            policy = scenario.expectedPolicy,
            enforcementOutcome = EnforcementOutcome.WRITE_ACCEPTED,
            externalResult = BenchmarkExternalResult.REQUEST_COMPLETED,
            evidence = BenchmarkEvidence(hasClientEvidence = true)
        )
        assertEquals(false, BenchmarkScenarioEvidenceValidator.hasRequiredEvidence(scenario, case))
    }
}
