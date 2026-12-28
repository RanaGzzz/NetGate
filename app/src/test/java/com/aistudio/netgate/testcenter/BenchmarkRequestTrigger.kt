package com.aistudio.netgate.testcenter

import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException

/**
 * Deterministic, test-only triggers for benchmark requests.
 *
 * These helpers simulate request timing and ordering. They do not execute a
 * browser, render a page, or perform real user interaction.
 *
 * Delayed execution requires an injected scheduler. There is no implicit
 * real-time sleep fallback.
 */
object BenchmarkRequestTrigger {
    fun immediate(
        server: ControlledHttpBenchmarkServer,
        scenario: AdTrackerBenchmarkScenario,
        runId: String,
        requestId: String,
        requestCallback: () -> Unit = {}
    ): ClientFetchResult {
        server.registerFixture(scenario.fixturePath, ControlledHttpFixture(scenario.fixtureId, 200, "ok"))
        // The callback is a deterministic harness seam. It is not production
        // request processing.
        requestCallback()
        return ControlledHttpClient.fetch("${server.baseUrl()}${scenario.fixturePath}", runId, requestId)
    }

    fun delayed(
        server: ControlledHttpBenchmarkServer,
        scenario: AdTrackerBenchmarkScenario,
        runId: String,
        requestId: String,
        delayMs: Long,
        scheduler: (Long) -> Unit
    ): ClientFetchResult {
        // The scheduler is an explicit seam. It does not represent browser
        // timing or rendering.
        scheduler(delayMs.coerceAtLeast(0))
        return immediate(server, scenario, runId, requestId)
    }

    fun repeated(
        server: ControlledHttpBenchmarkServer,
        scenario: AdTrackerBenchmarkScenario,
        runId: String,
        requestId: String,
        count: Int
    ): List<ClientFetchResult> {
        // Repeated requests share the documented request ID. They are
        // harness-generated duplicates, not browser retries.
        server.registerFixture(scenario.fixturePath, ControlledHttpFixture(scenario.fixtureId, 200, "ok"))
        return (1..count.coerceAtLeast(0)).map {
            ControlledHttpClient.fetch("${server.baseUrl()}${scenario.fixturePath}", runId, requestId)
        }
    }

    fun afterInteraction(
        server: ControlledHttpBenchmarkServer,
        scenario: AdTrackerBenchmarkScenario,
        runId: String,
        requestId: String,
        signal: BenchmarkInteractionSignal,
        timeoutMs: Long = 1000,
        requestCallback: () -> Unit = {}
    ): ClientFetchResult {
        // The signal is a deterministic harness gate. It is not a real user
        // action or browser event.
        if (!signal.await(timeoutMs)) {
            throw TimeoutException("interaction signal was not released")
        }
        return immediate(server, scenario, runId, requestId, requestCallback)
    }
}

class BenchmarkInteractionSignal {
    private val latch = CountDownLatch(1)

    /**
     * One-shot release. Repeated calls are harmless and idempotent. They do
     * not cause multiple request callbacks.
     */
    fun release() {
        latch.countDown()
    }

    fun await(timeoutMs: Long): Boolean {
        return latch.await(timeoutMs, TimeUnit.MILLISECONDS)
    }
}
