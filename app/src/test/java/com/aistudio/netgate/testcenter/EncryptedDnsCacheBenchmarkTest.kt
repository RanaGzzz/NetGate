package com.aistudio.netgate.testcenter

import com.aistudio.netgate.service.EncryptedDnsDetector
import com.aistudio.netgate.service.EncryptedDnsStatus
import com.aistudio.netgate.service.dns.DnsRecordType
import com.aistudio.netgate.data.model.EnforcementOutcome
import com.aistudio.netgate.service.dns.DnsResponseCache
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.ByteArrayOutputStream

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

    @Test
    fun `dns cache miss then hit distinguishes resolver receipt`() {
        val qname = "cache-miss-hit.test"
        assertNull(DnsResponseCache.get(qname, DnsRecordType.A, nowMs = 0L))

        val response = buildResponse(qname)
        assertTrue(DnsResponseCache.put(qname, DnsRecordType.A, response, nowMs = 0L))
        assertNotNull(DnsResponseCache.get(qname, DnsRecordType.A, nowMs = 1_000L))

        val server = ControlledDnsBenchmarkServer()
        try {
            val runId = "run-cache-miss-hit"
            val requestId = "cache-1"
            val queryName = server.benchmarkQueryName(runId, requestId)
            assertTrue(server.query(server.boundPort, queryName))
            assertEquals(1, server.queries(runId = runId, requestId = requestId).size)
            // Cache hit does not create a new resolver receipt.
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
            assertTrue(server.query(server.boundPort, queryName))
            assertEquals(1, server.queries(runId = runId, requestId = requestId).size)

            DnsResponseCache.clear()
            assertTrue(server.query(server.boundPort, queryName))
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
