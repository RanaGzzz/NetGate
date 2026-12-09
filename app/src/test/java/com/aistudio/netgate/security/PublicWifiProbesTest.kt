package com.aistudio.netgate.security

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class PublicWifiProbesTest {

    @Test
    fun parseDohAnswersExtractsIpData() {
        val json = """
            {
              "Answer": [
                {"data": "93.184.216.34"},
                {"data": "93.184.216.35"}
              ]
            }
        """.trimIndent()
        val result = PublicWifiProbes.parseDohAnswers(json)
        assertEquals(setOf("93.184.216.34", "93.184.216.35"), result)
    }

    @Test
    fun parseDohAnswersReturnsNullWhenNoAnswers() {
        val json = """{"Answer": []}"""
        assertNull(PublicWifiProbes.parseDohAnswers(json))
    }

    @Test
    fun parseDohAnswersReturnsNullOnMalformedJson() {
        assertNull(PublicWifiProbes.parseDohAnswers("not json"))
    }

    @Test
    fun analyzerReasonsDoNotContainRawNetworkIdentifiers() {
        val result = PublicWifiSafetyAnalyzer.evaluate(
            PublicWifiSafetyAnalyzer.Input(
                securityType = "WPA2",
                openNetwork = false,
                captivePortal = true,
                dnsHijacked = true,
                certState = PublicWifiSafetyAnalyzer.CertState.VALIDATION_FAILED
            )
        )
        val combined = (result.reasons + result.actions).joinToString(" ")
        // Reasons/actions must be static status words, not hostnames, IPs or SSIDs.
        assertTrue(!combined.contains(Regex("""\d{1,3}\.\d{1,3}\.\d{1,3}\.\d{1,3}""")))
    }
}
