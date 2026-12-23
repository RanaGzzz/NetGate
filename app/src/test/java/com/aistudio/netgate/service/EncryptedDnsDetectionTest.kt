package com.aistudio.netgate.service

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EncryptedDnsDetectionTest {

    @Test
    fun `DoT port is mitigated`() {
        val result = EncryptedDnsDetector.detect("resolver.example", 853, "TCP")
        assertEquals(EncryptedDnsStatus.MITIGATED, result.status)
    }

    @Test
    fun `DoH discovery canary is blocked`() {
        val result = EncryptedDnsDetector.detect("use-application-dns.net", 443, "TCP")
        assertEquals(EncryptedDnsStatus.BLOCKED, result.status)
    }

    @Test
    fun `unknown resolver on 443 is unknown`() {
        val result = EncryptedDnsDetector.detect("resolver.example", 443, "TCP")
        assertEquals(EncryptedDnsStatus.UNKNOWN, result.status)
        assertFalse(result.knownEndpoint)
    }

    @Test
    fun `port 53 is unsupported as encrypted DNS`() {
        val result = EncryptedDnsDetector.detect("example.com", 53, "UDP")
        assertEquals(EncryptedDnsStatus.UNSUPPORTED, result.status)
    }

    @Test
    fun `unknown host on 443 is unknown`() {
        val result = EncryptedDnsDetector.detect("example.com", 443, "TCP")
        assertEquals(EncryptedDnsStatus.UNKNOWN, result.status)
    }

    @Test
    fun `delegation through DnsPacketFilter works`() {
        assertTrue(DnsPacketFilter.isEncryptedDnsEndpoint("cloudflare-dns.com"))
        assertEquals(
            EncryptedDnsStatus.BLOCKED,
            DnsPacketFilter.detectEncryptedDns("cloudflare-dns.com", 443).status
        )
    }
}
