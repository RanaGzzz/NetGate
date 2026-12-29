package com.aistudio.netgate.testcenter

import com.aistudio.netgate.service.EncryptedDnsDetector
import com.aistudio.netgate.service.EncryptedDnsStatus
import com.aistudio.netgate.service.dns.DnsRecordType
import com.aistudio.netgate.data.model.EnforcementOutcome
import com.aistudio.netgate.service.dns.DnsResponseCache
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress

class EncryptedDnsCacheBenchmarkTest {

    @Before
    fun clearCache() {
        DnsResponseCache.clear()
    }

    private fun buildResponse(qname: String, ttlSeconds: Long = 300L): ByteArray {
        val out = ByteArrayOutputStream()
        out.write(byteArrayOf(0x12, 0x34))
        out.write(byteArrayOf(0x81.toByte(), 0x80.toByte()))
        out.write(byteArrayOf(0x00, 0x01))
        out.write(byteArrayOf(0x00, 0x01))
        out.write(byteArrayOf(0x00, 0x00))
        out.write(byteArrayOf(0x00, 0x00))
        for (label in qname.split('.').filter { it.isNotEmpty() }) {
            val bytes = label.toByteArray(Charsets.US_ASCII)
            out.write(bytes.size)
            out.write(bytes)
        }
        out.write(0)
        out.write(byteArrayOf(0x00, 0x01))
        out.write(byteArrayOf(0x00, 0x01))
        out.write(byteArrayOf(0xC0.toByte(), 0x0C))
        out.write(byteArrayOf(0x00, 0x01))
        out.write(byteArrayOf(0x00, 0x01))
        out.write(((ttlSeconds ushr 24) and 0xFF).toInt())
        out.write(((ttlSeconds ushr 16) and 0xFF).toInt())
        out.write(((ttlSeconds ushr 8) and 0xFF).toInt())
        out.write((ttlSeconds and 0xFF).toInt())
        out.write(byteArrayOf(0x00, 0x04))
        out.write(byteArrayOf(93, 184.toByte(), 216.toByte(), 34))
        return out.toByteArray()
    }

    private fun buildQuery(queryName: String): ByteArray {
        val output = ByteArrayOutputStream()
        output.write(byteArrayOf(0x12, 0x34))
        output.write(byteArrayOf(0x01, 0x00))
        output.write(byteArrayOf(0x00, 0x01))
        output.write(byteArrayOf(0x00, 0x00, 0x00, 0x00, 0x00, 0x00))
        for (label in queryName.split(".")) {
            output.write(label.length)
            output.write(label.toByteArray(Charsets.US_ASCII))
        }
        output.write(0)
        output.write(byteArrayOf(0x00, 0x01))
        output.write(byteArrayOf(0x00, 0x01))
        return output.toByteArray()
    }

    private fun queryServer(server: ControlledDnsBenchmarkServer, queryName: String, timeoutMs: Int = 2_000): ByteArray? {
        val socket = DatagramSocket()
        return try {
            socket.soTimeout = timeoutMs
            val query = buildQuery(queryName)
            val address = InetAddress.getByName("127.0.0.1")
            socket.send(DatagramPacket(query, query.size, address, server.boundPort))
            val buffer = ByteArray(512)
            val responsePacket = DatagramPacket(buffer, buffer.size)
            socket.receive(responsePacket)
            responsePacket.data.copyOf(responsePacket.length)
        } catch (_: Throwable) {
            null
        } finally {
            socket.close()
        }
    }

    @Test
    fun `dns cache miss then hit distinguishes resolver receipt`() {
        val server = ControlledDnsBenchmarkServer()
        try {
            val runId = "run-cache-miss-hit"
            val requestId = "cache-1"
            val queryName = server.benchmarkQueryName(runId, requestId)

            // Initial miss: cache is empty for this query name and cache key.
            assertNull(DnsResponseCache.get(queryName, DnsRecordType.A, nowMs = 0L))

            // First query misses the cache, reaches the resolver fixture, and receives a response.
            val response = queryServer(server, queryName)
            assertNotNull(response)
            assertEquals(1, server.queries(runId = runId, requestId = requestId).size)

            // Populate the cache with the resolver response using the same query name as cache key.
            assertTrue(DnsResponseCache.put(queryName, DnsRecordType.A, response!!, nowMs = 0L))

            // Second identical query hits the cache: no server query is issued.
            val receiptsBeforeHit = server.queries(runId = runId, requestId = requestId).size
            val cached = DnsResponseCache.get(queryName, DnsRecordType.A, nowMs = 1_000L)
            assertNotNull(cached)
            assertArrayEquals(response, cached)

            // Resolver receipt count stays unchanged because the hit avoids a resolver query.
            assertEquals(receiptsBeforeHit, server.queries(runId = runId, requestId = requestId).size)
            assertEquals(1, server.queries(runId = runId, requestId = requestId).size)
        } finally {
            server.stop()
        }
    }

    @Test
    fun `dns cache bypass after clear creates a new resolver receipt`() {
        val server = ControlledDnsBenchmarkServer()
        try {
            val runId = "run-cache-bypass"
            val requestId = "bypass-1"
            val queryName = server.benchmarkQueryName(runId, requestId)

            // Populate the cache first via a real resolver query.
            val firstResponse = queryServer(server, queryName)
            assertNotNull(firstResponse)
            assertTrue(DnsResponseCache.put(queryName, DnsRecordType.A, firstResponse!!, nowMs = 0L))
            assertEquals(1, server.queries(runId = runId, requestId = requestId).size)

            // A normal repeated query hits the cache and does not add a resolver receipt.
            val cachedHit = DnsResponseCache.get(queryName, DnsRecordType.A, nowMs = 1_000L)
            assertNotNull(cachedHit)
            assertArrayEquals(firstResponse, cachedHit)
            assertEquals(1, server.queries(runId = runId, requestId = requestId).size)

            // Clear the cache to force a genuine miss.
            DnsResponseCache.clear()
            assertNull(DnsResponseCache.get(queryName, DnsRecordType.A, nowMs = 1_000L))

            // Repeat the same query: a new resolver receipt is independently recorded.
            val secondResponse = queryServer(server, queryName)
            assertNotNull(secondResponse)
            assertEquals(2, server.queries(runId = runId, requestId = requestId).size)
        } finally {
            server.stop()
        }
    }

    @Test
    fun `encrypted dns known doh host on 443 is blocked`() {
        val result = EncryptedDnsDetector.detect("cloudflare-dns.com", 443, "TCP")
        assertEquals(EncryptedDnsStatus.BLOCKED, result.status)
        assertTrue(result.knownEndpoint)
    }

    @Test
    fun `encrypted dns dot udp is detected not mitigated`() {
        val result = EncryptedDnsDetector.detect("resolver.example", 853, "UDP")
        assertEquals(EncryptedDnsStatus.DETECTED, result.status)
    }

    @Test
    fun `encrypted dns dot tcp is mitigated`() {
        val result = EncryptedDnsDetector.detect("resolver.example", 853, "TCP")
        assertEquals(EncryptedDnsStatus.MITIGATED, result.status)
    }

    @Test
    fun `encrypted dns unknown host on 443 is unknown`() {
        val result = EncryptedDnsDetector.detect("example.com", 443, "TCP")
        assertEquals(EncryptedDnsStatus.UNKNOWN, result.status)
        assertFalse(result.knownEndpoint)
    }

    @Test
    fun `encrypted dns port 53 is unsupported`() {
        val result = EncryptedDnsDetector.detect("example.com", 53, "UDP")
        assertEquals(EncryptedDnsStatus.UNSUPPORTED, result.status)
    }

    @Test
    fun `encrypted dns endpoint observation alone is inconclusive`() {
        val case = BenchmarkTestCase(
            testId = "encrypted-dns-endpoint",
            runId = "encrypted-dns-run",
            scenarioCategory = "dns",
            expectedPolicy = BenchmarkPolicyResult.BLOCKED,
            resourceKind = BenchmarkResourceKind.TEST_RESOURCE,
            protocol = "https",
            inspectionCapability = BenchmarkInspectionCapability.DNS,
            observation = BenchmarkObservation.DETECTED,
            policy = BenchmarkPolicyResult.BLOCKED,
            enforcementOutcome = EnforcementOutcome.WRITE_ACCEPTED,
            externalResult = BenchmarkExternalResult.UNDETERMINED,
            evidence = BenchmarkEvidence()
        )
        assertEquals(BenchmarkClassification.INCONCLUSIVE, BenchmarkMeasurementModel.classify(case))
    }
}
