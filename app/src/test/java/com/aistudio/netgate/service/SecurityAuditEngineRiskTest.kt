package com.aistudio.netgate.service

import com.aistudio.netgate.data.model.ConnectionRiskLevel
import org.junit.Assert.assertEquals
import org.junit.Test

class SecurityAuditEngineRiskTest {

    @Test
    fun `risk assessment is deterministic and cached results match`() {
        val first = SecurityAuditEngine.assessConnectionRisk(
            domain = "example.com",
            remoteIp = "203.0.113.5",
            remotePort = 443,
            protocol = "HTTPS",
            bytesSent = 1000,
            bytesReceived = 2000,
            actionStatus = "ALLOWED",
            countryCode = "US"
        )
        val second = SecurityAuditEngine.assessConnectionRisk(
            domain = "example.com",
            remoteIp = "203.0.113.5",
            remotePort = 443,
            protocol = "HTTPS",
            bytesSent = 1000,
            bytesReceived = 2000,
            actionStatus = "ALLOWED",
            countryCode = "US"
        )

        assertEquals(ConnectionRiskLevel.SAFE, first.first)
        assertEquals(first, second)
    }

    @Test
    fun `different byte counts produce potentially different risk`() {
        val low = SecurityAuditEngine.assessConnectionRisk(
            domain = "example.com",
            remoteIp = "203.0.113.6",
            remotePort = 443,
            protocol = "HTTPS",
            bytesSent = 1000,
            bytesReceived = 2000,
            actionStatus = "ALLOWED",
            countryCode = "US"
        )
        val highUpload = SecurityAuditEngine.assessConnectionRisk(
            domain = "example.com",
            remoteIp = "203.0.113.6",
            remotePort = 443,
            protocol = "HTTPS",
            bytesSent = 3_000_000,
            bytesReceived = 100,
            actionStatus = "ALLOWED",
            countryCode = "US"
        )

        assertEquals(ConnectionRiskLevel.SAFE, low.first)
        assertEquals(ConnectionRiskLevel.SUSPICIOUS, highUpload.first)
    }
}
