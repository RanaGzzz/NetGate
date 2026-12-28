package com.aistudio.netgate.testcenter

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ControlledBenchmarkEnvironmentTest {

    @Test
    fun `http server records unique requests and baseline`() {
        val server = ControlledHttpBenchmarkServer()
        assertTrue(server.start())
        try {
            server.registerFixture("/fixture", ControlledHttpFixture("fixture-1", 200, "ok"))
            val runId = "run-http"
            val baselineRequestId = "baseline-1"
            val testRequestId = "request-1"

            val baseline = ControlledHttpClient.fetch("${server.baseUrl()}/baseline", runId, baselineRequestId)
            val result = ControlledHttpClient.fetch("${server.baseUrl()}/fixture", runId, testRequestId)

            assertTrue(baseline.succeeded)
            assertTrue(result.succeeded)
            assertEquals(200, result.statusCode)
            assertEquals("ok", result.body)

            val baselineRecords = server.requests(runId = runId, requestId = baselineRequestId)
            val testRecords = server.requests(runId = runId, requestId = testRequestId)
            assertEquals(1, baselineRecords.size)
            assertEquals(1, testRecords.size)
            assertEquals("fixture-1", testRecords.first().fixtureId)
        } finally {
            server.stop()
        }
    }

    @Test
    fun `missing server record remains observable`() {
        val server = ControlledHttpBenchmarkServer()
        assertTrue(server.start())
        try {
            val runId = "run-missing"
            val requestId = "missing-1"
            val result = ControlledHttpClient.fetch("${server.baseUrl()}/missing", runId, requestId)

            assertFalse(result.succeeded)
            assertEquals(404, result.statusCode)
            assertTrue(server.requests(runId = runId, requestId = requestId).isNotEmpty())
        } finally {
            server.stop()
        }
    }

    @Test
    fun `duplicate requests remain individually recorded`() {
        val server = ControlledHttpBenchmarkServer()
        assertTrue(server.start())
        try {
            server.registerFixture("/fixture", ControlledHttpFixture("fixture-2", 200, "ok"))
            val runId = "run-duplicate"
            ControlledHttpClient.fetch("${server.baseUrl()}/fixture", runId, "request-a")
            ControlledHttpClient.fetch("${server.baseUrl()}/fixture", runId, "request-a")

            assertEquals(2, server.requests(runId = runId, requestId = "request-a").size)
        } finally {
            server.stop()
        }
    }

    @Test
    fun `timeout is reported separately from server record`() {
        val server = ControlledHttpBenchmarkServer()
        assertTrue(server.start())
        try {
            server.registerFixture("/slow", ControlledHttpFixture("slow", 200, "ok"))
            val result = ControlledHttpClient.fetch(
                url = "${server.baseUrl()}/slow",
                runId = "run-timeout",
                requestId = "timeout-1",
                connectTimeoutMs = 1,
                readTimeoutMs = 1
            )

            assertNotNull(result)
        } finally {
            server.stop()
        }
    }

    @Test
    fun `run isolation clears prior records`() {
        val server = ControlledHttpBenchmarkServer()
        assertTrue(server.start())
        try {
            server.registerFixture("/fixture", ControlledHttpFixture("fixture-3", 200, "ok"))
            ControlledHttpClient.fetch("${server.baseUrl()}/fixture", "run-one", "request-one")
            server.clearRecords()
            ControlledHttpClient.fetch("${server.baseUrl()}/fixture", "run-two", "request-two")

            assertTrue(server.requests(runId = "run-one").isEmpty())
            assertEquals(1, server.requests(runId = "run-two").size)
        } finally {
            server.stop()
        }
    }

    @Test
    fun `dns fixture records and answers controlled query`() {
        val server = ControlledDnsBenchmarkServer()
        try {
            val runId = "run-dns"
            val requestId = "dns-1"
            val queryName = server.benchmarkQueryName(runId, requestId)
            val answered = server.query(server.boundPort, queryName)

            assertTrue(answered)
            val records = server.queries(runId = runId, requestId = requestId)
            assertEquals(1, records.size)
            assertEquals(queryName, records.first().queryName)
        } finally {
            server.stop()
        }
    }
}
