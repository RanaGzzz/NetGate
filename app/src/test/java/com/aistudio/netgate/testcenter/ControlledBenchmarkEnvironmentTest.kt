package com.aistudio.netgate.testcenter

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import com.aistudio.netgate.data.model.EnforcementOutcome
import com.aistudio.netgate.testcenter.BenchmarkClassification
import com.aistudio.netgate.testcenter.BenchmarkEvidence
import com.aistudio.netgate.testcenter.BenchmarkInspectionCapability
import com.aistudio.netgate.testcenter.BenchmarkMeasurementModel
import com.aistudio.netgate.testcenter.BenchmarkObservation
import com.aistudio.netgate.testcenter.BenchmarkPolicyResult
import com.aistudio.netgate.testcenter.BenchmarkResourceKind
import com.aistudio.netgate.testcenter.BenchmarkTestCase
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

class ControlledBenchmarkEnvironmentHardeningTest {

    @Test
    fun `https fixture succeeds with trusted context`() {
        val server = ControlledHttpsBenchmarkServer()
        assertTrue(server.start())
        try {
            server.registerFixture("/secure", ControlledHttpFixture("secure-1", 200, "secure-ok"))
            val runId = "run-https"
            val requestId = "https-1"
            val result = ControlledHttpsClient.fetch(
                url = "${server.baseUrl()}/secure",
                sslContext = server.sslContext(),
                runId = runId,
                requestId = requestId
            )

            assertTrue(result.succeeded)
            assertEquals(200, result.statusCode)
            assertEquals("secure-ok", result.body)
            assertEquals(1, server.requests(runId = runId, requestId = requestId).size)
        } finally {
            server.stop()
        }
    }

    @Test
    fun `https fixture rejects untrusted client context`() {
        val server = ControlledHttpsBenchmarkServer()
        assertTrue(server.start())
        try {
            val untrustedContext = javax.net.ssl.SSLContext.getInstance("TLS")
            val emptyTrust = javax.net.ssl.TrustManagerFactory.getInstance(
                javax.net.ssl.TrustManagerFactory.getDefaultAlgorithm()
            )
            emptyTrust.init(null as java.security.KeyStore?)
            untrustedContext.init(null, emptyTrust.trustManagers, java.security.SecureRandom())

            val result = ControlledHttpsClient.fetch(
                url = "${server.baseUrl()}/baseline",
                sslContext = untrustedContext,
                runId = "run-untrusted",
                requestId = "untrusted-1"
            )

            assertFalse(result.succeeded)
        } finally {
            server.stop()
        }
    }

    @Test
    fun `http concurrent requests remain independently recorded`() {
        val server = ControlledHttpBenchmarkServer()
        assertTrue(server.start())
        try {
            server.registerFixture("/concurrent", ControlledHttpFixture("concurrent-1", 200, "ok"))
            val runId = "run-concurrent"
            val executor = java.util.concurrent.Executors.newFixedThreadPool(4)
            val futures = (1..8).map { index ->
                executor.submit(java.util.concurrent.Callable {
                    ControlledHttpClient.fetch("${server.baseUrl()}/concurrent", runId, "request-$index")
                })
            }
            futures.forEach { it.get() }
            executor.shutdown()

            assertEquals(8, server.requests(runId = runId).size)
            for (index in 1..8) {
                assertEquals(1, server.requests(runId = runId, requestId = "request-$index").size)
            }
        } finally {
            server.stop()
        }
    }

    @Test
    fun `dns repeated queries remain individually recorded`() {
        val server = ControlledDnsBenchmarkServer()
        try {
            val runId = "run-dns-repeat"
            val requestId = "dns-repeat"
            val queryName = server.benchmarkQueryName(runId, requestId)
            assertTrue(server.query(server.boundPort, queryName))
            assertTrue(server.query(server.boundPort, queryName))

            assertEquals(2, server.queries(runId = runId, requestId = requestId).size)
        } finally {
            server.stop()
        }
    }

    @Test
    fun `dns server survives malformed packet`() {
        val server = ControlledDnsBenchmarkServer()
        try {
            val socket = java.net.DatagramSocket()
            try {
                val malformed = byteArrayOf(1, 2, 3, 4)
                socket.send(java.net.DatagramPacket(malformed, malformed.size, java.net.InetAddress.getByName("127.0.0.1"), server.boundPort))
            } finally {
                socket.close()
            }

            val runId = "run-dns-after-malformed"
            val requestId = "dns-after"
            val queryName = server.benchmarkQueryName(runId, requestId)
            assertTrue(server.query(server.boundPort, queryName))
            assertEquals(1, server.queries(runId = runId, requestId = requestId).size)
        } finally {
            server.stop()
        }
    }

    @Test
    fun `dns query with unsupported type is recorded`() {
        val server = ControlledDnsBenchmarkServer()
        try {
            val socket = java.net.DatagramSocket()
            try {
                socket.soTimeout = 2_000
                val query = buildDnsQueryWithType(server.benchmarkQueryName("run-dns-type", "dns-type"), 28)
                socket.send(java.net.DatagramPacket(query, query.size, java.net.InetAddress.getByName("127.0.0.1"), server.boundPort))
                val responseBuffer = ByteArray(512)
                val responsePacket = java.net.DatagramPacket(responseBuffer, responseBuffer.size)
                socket.receive(responsePacket)
            } finally {
                socket.close()
            }

            assertEquals(1, server.queries(runId = "run-dns-type", requestId = "dns-type").size)
        } finally {
            server.stop()
        }
    }

    @Test
    fun `https fixture request is not automatically confirmed prevention`() {
        val server = ControlledHttpsBenchmarkServer()
        assertTrue(server.start())
        try {
            server.registerFixture("/secure", ControlledHttpFixture("secure-2", 200, "secure-ok"))
            val runId = "run-https-model"
            val requestId = "https-model-1"
            val result = ControlledHttpsClient.fetch(
                url = "${server.baseUrl()}/secure",
                sslContext = server.sslContext(),
                runId = runId,
                requestId = requestId
            )
            assertTrue(result.succeeded)

            val case = BenchmarkTestCase(
                testId = "https-sni",
                runId = runId,
                scenarioCategory = "sni",
                expectedPolicy = BenchmarkPolicyResult.BLOCKED,
                resourceKind = BenchmarkResourceKind.TEST_RESOURCE,
                protocol = "https",
                inspectionCapability = BenchmarkInspectionCapability.SNI,
                observation = BenchmarkObservation.DETECTED,
                policy = BenchmarkPolicyResult.BLOCKED,
                enforcementOutcome = EnforcementOutcome.WRITE_ACCEPTED,
                externalResult = BenchmarkExternalResult.REQUEST_COMPLETED,
                evidence = BenchmarkEvidence()
            )
            assertEquals(BenchmarkClassification.MISSED_BLOCK, BenchmarkMeasurementModel.classify(case))
        } finally {
            server.stop()
        }
    }

    private fun buildDnsQueryWithType(queryName: String, queryType: Int): ByteArray {
        val output = java.io.ByteArrayOutputStream()
        output.write(byteArrayOf(0x12, 0x34))
        output.write(byteArrayOf(0x01, 0x00))
        output.write(byteArrayOf(0x00, 0x01))
        output.write(byteArrayOf(0x00, 0x00, 0x00, 0x00, 0x00, 0x00))
        for (label in queryName.split(".")) {
            output.write(label.length)
            output.write(label.toByteArray(Charsets.US_ASCII))
        }
        output.write(0)
        output.write(byteArrayOf((queryType ushr 8).toByte(), queryType.toByte()))
        output.write(byteArrayOf(0x00, 0x01))
        return output.toByteArray()
    }
}
