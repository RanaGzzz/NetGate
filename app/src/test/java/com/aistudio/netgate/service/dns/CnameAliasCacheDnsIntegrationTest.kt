package com.aistudio.netgate.service.dns

import com.aistudio.netgate.data.model.DnsTransportMode
import com.aistudio.netgate.data.model.WebsiteFilterMode
import com.aistudio.netgate.service.policy.NetworkPolicy
import com.aistudio.netgate.service.policy.PolicyContext
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream

class CnameAliasCacheDnsIntegrationTest {

    @After
    fun tearDown() {
        DnsResponseCache.clear()
        CnameAliasCache.clear()
    }

    @Test
    fun `dns cache hit uses a non expired alias observation`() {
        val query = parseQuery("www.example.com")
        val cachedAnswer = cnameAnswer(query.dnsPayload)
        assertTrue(DnsResponseCache.put("www.example.com", DnsRecordType.A, cachedAnswer, nowMs = System.currentTimeMillis()))

        val cachedObservation = CnameObservation(
            queriedHost = "www.example.com",
            status = CnameObservationStatus.OBSERVED,
            links = listOf(CnameLink("www.example.com", "cached-alias.example.com", 300)),
            chain = listOf("www.example.com", "cached-alias.example.com"),
            finalTarget = "cached-alias.example.com"
        )
        assertTrue(
            CnameAliasCache.put(
                "www.example.com",
                cachedObservation,
                nowNanos = System.nanoTime()
            )
        )

        val outcome = DnsEngine().process(
            query = query,
            policy = NetworkPolicy(),
            policyContext = PolicyContext.forFirewall(protocol = "DNS"),
            resolutionContext = context(),
            quicDowngradeEnabled = false,
            dnsCacheEnabled = true
        )

        assertTrue(outcome is DnsOutcome.Answered)
        val answered = outcome as DnsOutcome.Answered
        assertEquals("DNS cache", answered.transportLabel)
        assertEquals("cached-alias.example.com", answered.cnameObservation.finalTarget)
    }

    @Test
    fun `dns cache hit parses payload when alias cache is expired`() {
        val query = parseQuery("www.example.com")
        val cachedAnswer = cnameAnswer(query.dnsPayload)
        assertTrue(DnsResponseCache.put("www.example.com", DnsRecordType.A, cachedAnswer, nowMs = System.currentTimeMillis()))

        val outcome = DnsEngine().process(
            query = query,
            policy = NetworkPolicy(),
            policyContext = PolicyContext.forFirewall(protocol = "DNS"),
            resolutionContext = context(),
            quicDowngradeEnabled = false,
            dnsCacheEnabled = true
        )

        assertTrue(outcome is DnsOutcome.Answered)
        val answered = outcome as DnsOutcome.Answered
        assertEquals("DNS cache", answered.transportLabel)
        assertEquals("edge.example.com", answered.cnameObservation.finalTarget)
    }

    private fun context() = DnsResolutionContext(
        transportMode = DnsTransportMode.DOH_WITH_FALLBACK,
        useDohUpstream = true,
        dohUrl = "https://dns.google/dns-query",
        upstreamTitle = "Google",
        udpDnsServers = listOf("1.1.1.1"),
        antiDnsPoisonEnabled = true,
        socketPolicy = DnsSocketPolicy(
            protectSocket = { true },
            protectDatagramSocket = { true },
            selfDisallowedOnTunnel = false
        )
    )

    private fun parseQuery(domain: String): ParsedDnsQuery {
        val packet = buildDnsQuery(domain)
        return requireNotNull(DnsPacketParser.parseUdpDnsQuery(packet, packet.size))
    }

    private fun buildDnsQuery(domain: String): ByteArray {
        val dns = ByteArrayOutputStream()
        dns.write(0x12); dns.write(0x34)
        dns.write(0x01); dns.write(0x00)
        dns.write(0x00); dns.write(0x01)
        dns.write(ByteArray(6))
        for (label in domain.split('.').filter { it.isNotEmpty() }) {
            val bytes = label.toByteArray(Charsets.US_ASCII)
            dns.write(bytes.size)
            dns.write(bytes)
        }
        dns.write(0x00)
        dns.write(0x00); dns.write(0x01)
        dns.write(0x00); dns.write(0x01)
        val query = dns.toByteArray()

        val packet = ByteArray(20 + 8 + query.size)
        packet[0] = 0x45
        val total = packet.size
        packet[2] = ((total ushr 8) and 0xFF).toByte()
        packet[3] = (total and 0xFF).toByte()
        packet[9] = 17
        packet[12] = 10; packet[13] = 0; packet[14] = 0; packet[15] = 1
        packet[16] = 10; packet[17] = 0; packet[18] = 0; packet[19] = 2
        packet[20] = 0x00; packet[21] = 0x35
        packet[22] = 0x00; packet[23] = 0x35
        val udpLen = 8 + query.size
        packet[24] = ((udpLen ushr 8) and 0xFF).toByte()
        packet[25] = (udpLen and 0xFF).toByte()
        System.arraycopy(query, 0, packet, 28, query.size)
        return packet
    }

    private fun cnameAnswer(queryPayload: ByteArray): ByteArray {
        val out = queryPayload.copyOf()
        out[2] = (out[2].toInt() or 0x80).toByte()
        out[3] = 0x80.toByte()
        out[6] = 0; out[7] = 2
        val rr = ByteArrayOutputStream()
        // CNAME www.example.com -> edge.example.com
        rr.write(0xC0); rr.write(0x0C)
        rr.write(0x00); rr.write(0x05)
        rr.write(0x00); rr.write(0x01)
        rr.write(0x00); rr.write(0x00); rr.write(0x01); rr.write(0x2C)
        val target = "edge.example.com".toByteArray()
        var rdata = ByteArrayOutputStream()
        "edge".toByteArray().let { rdata.write(it.size); rdata.write(it) }
        "example".toByteArray().let { rdata.write(it.size); rdata.write(it) }
        "com".toByteArray().let { rdata.write(it.size); rdata.write(it) }
        rdata.write(0)
        val rdataBytes = rdata.toByteArray()
        rr.write((rdataBytes.size ushr 8) and 0xFF); rr.write(rdataBytes.size and 0xFF)
        rr.write(rdataBytes)
        // A edge.example.com
        rr.write(0xC0); rr.write(0x2D)
        rr.write(0x00); rr.write(0x01)
        rr.write(0x00); rr.write(0x01)
        rr.write(0x00); rr.write(0x00); rr.write(0x01); rr.write(0x2C)
        rr.write(0x00); rr.write(0x04)
        rr.write(93); rr.write(184); rr.write(216); rr.write(34)
        return out + rr.toByteArray()
    }
}
