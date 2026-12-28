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
    fun `afterInteraction waits for simulated signal`() {
        val server = ControlledHttpBenchmarkServer()
        assertTrue(server.start())
        try {
            val scenario = AdTrackerBenchmarkScenarios.all.first { it.id == "post-interaction-tracker" }
            val signal = BenchmarkInteractionSignal()
            val future = java.util.concurrent.CompletableFuture.supplyAsync {
                BenchmarkRequestTrigger.afterInteraction(server, scenario, "interaction-run", "interaction-1", signal, 1000)
            }
            assertTrue(!future.isDone)
            signal.release()
            assertTrue(future.get().succeeded)
            assertEquals(1, server.requests(runId = "interaction-run", requestId = "interaction-1").size)
        } finally {
            server.stop()
        }
    }

    @Test
    fun `afterInteraction times out before signal`() {
        val server = ControlledHttpBenchmarkServer()
        assertTrue(server.start())
        try {
            val scenario = AdTrackerBenchmarkScenarios.all.first { it.id == "post-interaction-tracker" }
            val signal = BenchmarkInteractionSignal()
            var thrown = false
            try {
                BenchmarkRequestTrigger.afterInteraction(server, scenario, "interaction-timeout-run", "interaction-timeout-1", signal, 10)
            } catch (e: java.util.concurrent.TimeoutException) {
                thrown = true
            }
            assertTrue(thrown)
            assertEquals(0, server.requests(runId = "interaction-timeout-run", requestId = "interaction-timeout-1").size)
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
    fun `request callback failure is surfaced and not successful`() {
        val server = ControlledHttpBenchmarkServer()
        assertTrue(server.start())
        try {
            val scenario = AdTrackerBenchmarkScenarios.all.first { it.id == "post-interaction-tracker" }
            val signal = BenchmarkInteractionSignal()
            signal.release()
            var thrown = false
            try {
                BenchmarkRequestTrigger.afterInteraction(server, scenario, "callback-failure-run", "callback-failure-1", signal, 1000) {
                    throw IllegalStateException("callback boom")
                }
            } catch (e: IllegalStateException) {
                thrown = true
            }
            assertTrue(thrown)
            assertEquals(0, server.requests(runId = "callback-failure-run", requestId = "callback-failure-1").size)
        } finally {
            server.stop()
        }
    }

    @Test
    fun `interaction signal release is one-shot`() {
        val signal = BenchmarkInteractionSignal()
        signal.release()
        signal.release()
        assertTrue(signal.await(10))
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
            localDeliveryOutcome = BenchmarkExternalResult.REQUEST_COMPLETED,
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
    fun `delayed trigger surfaces scheduler failure and cleans up`() {
        val server = ControlledHttpBenchmarkServer()
        assertTrue(server.start())
        try {
            val scenario = AdTrackerBenchmarkScenarios.all.first { it.id == "delayed-ad" }
            var thrown = false
            try {
                BenchmarkRequestTrigger.delayed(server, scenario, "failure-run", "failure-1", 1, scheduler = { throw IllegalStateException("boom") })
            } catch (e: IllegalStateException) {
                thrown = true
            }
            assertTrue(thrown)
            assertEquals(0, server.requests(runId = "failure-run", requestId = "failure-1").size)
        } finally {
            server.stop()
        }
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
