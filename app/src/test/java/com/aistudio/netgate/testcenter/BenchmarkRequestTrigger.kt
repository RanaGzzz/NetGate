package com.aistudio.netgate.testcenter

/**
 * Deterministic, test-only triggers for benchmark requests.
 *
 * These helpers simulate request timing and ordering. They do not execute a
 * browser, render a page, or perform real user interaction.
 *
 * Delayed execution uses an injected scheduler. Tests can replace it with a
 * no-op or latch-based scheduler to remove real-time waits.
 */
object BenchmarkRequestTrigger {
    fun immediate(
        server: ControlledHttpBenchmarkServer,
        scenario: AdTrackerBenchmarkScenario,
        runId: String,
        requestId: String
    ): ClientFetchResult {
        server.registerFixture(scenario.fixturePath, ControlledHttpFixture(scenario.fixtureId, 200, "ok"))
        return ControlledHttpClient.fetch("${server.baseUrl()}${scenario.fixturePath}", runId, requestId)
    }

    fun delayed(
        server: ControlledHttpBenchmarkServer,
        scenario: AdTrackerBenchmarkScenario,
        runId: String,
        requestId: String,
        delayMs: Long,
        scheduler: (Long) -> Unit = { Thread.sleep(it) }
    ): ClientFetchResult {
        // The scheduler is a deterministic seam. It does not represent browser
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
        interaction: () -> Unit
    ): ClientFetchResult {
        // The interaction is a deterministic test callback. It is not a real
        // user action or browser event.
        interaction()
        return immediate(server, scenario, runId, requestId)
    }
}
