package com.aistudio.netgate.security

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PublicWifiSafetyAnalyzerTest {

    @Test
    fun `fake trust model with user-installed CA is not marked compromised`() {
        val result = PublicWifiSafetyAnalyzer.evaluate(
            PublicWifiSafetyAnalyzer.Input(
                securityType = "WPA3",
                openNetwork = false,
                captivePortal = false,
                dnsHijacked = false,
                certState = PublicWifiSafetyAnalyzer.CertState.USER_INSTALLED_CA_PRESENT
            )
        )
        assertEquals(PublicWifiSafetyAnalyzer.Verdict.CAUTION, result.verdict)
        assertTrue(result.reasons.any { it.contains("does not mean the network is compromised") })
    }

    @Test
    fun `system trusted certificate on secure network is safe`() {
        val result = PublicWifiSafetyAnalyzer.evaluate(
            PublicWifiSafetyAnalyzer.Input(
                securityType = "WPA3",
                openNetwork = false,
                captivePortal = false,
                dnsHijacked = false,
                certState = PublicWifiSafetyAnalyzer.CertState.SYSTEM_TRUSTED
            )
        )
        assertEquals(PublicWifiSafetyAnalyzer.Verdict.SAFE, result.verdict)
    }

    @Test
    fun `certificate validation failure is risky`() {
        val result = PublicWifiSafetyAnalyzer.evaluate(
            PublicWifiSafetyAnalyzer.Input(
                securityType = "WPA2",
                openNetwork = false,
                captivePortal = false,
                dnsHijacked = false,
                certState = PublicWifiSafetyAnalyzer.CertState.VALIDATION_FAILED
            )
        )
        assertEquals(PublicWifiSafetyAnalyzer.Verdict.RISKY, result.verdict)
    }

    @Test
    fun `open network with dns hijack is risky`() {
        val result = PublicWifiSafetyAnalyzer.evaluate(
            PublicWifiSafetyAnalyzer.Input(
                securityType = null,
                openNetwork = true,
                captivePortal = true,
                dnsHijacked = true,
                certState = PublicWifiSafetyAnalyzer.CertState.UNSUPPORTED_OR_INCONCLUSIVE
            )
        )
        assertEquals(PublicWifiSafetyAnalyzer.Verdict.RISKY, result.verdict)
        assertTrue(result.reasons.size >= 4)
    }
}
