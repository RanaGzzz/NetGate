package com.aistudio.netgate

import com.aistudio.netgate.data.network.CaptivePortalCheckPolicy
import com.aistudio.netgate.data.network.CaptivePortalDetector
import com.aistudio.netgate.data.network.CaptivePortalProbe
import com.aistudio.netgate.data.network.CaptivePortalStatus
import com.aistudio.netgate.data.network.HttpCaptivePortalProbe
import com.aistudio.netgate.data.network.OsValidation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CaptivePortalTest {

    private fun detector(
        probe: () -> CaptivePortalProbe,
        os: () -> OsValidation = { OsValidation.VALIDATED },
        label: String = "Wi-Fi"
    ) = CaptivePortalDetector(
        probe = probe,
        osValidation = os,
        networkLabel = { label },
        nowMs = { 1_000L }
    )

    @Test
    fun `HTTP 204 means online`() {
        val result = detector({ CaptivePortalProbe(statusCode = 204) }).check()

        assertEquals(CaptivePortalStatus.ONLINE, result.status)
        assertEquals(204, result.httpStatus)
        assertNull(result.portalHost)
        assertTrue(result.details.any { it.startsWith("Network: Wi-Fi") })
        assertTrue(result.details.any { it.contains(HttpCaptivePortalProbe.PROBE_URL) })
        assertTrue(result.details.any { it.startsWith("Android: network validated") })
        assertEquals(1_000L, result.checkedAtMs)
    }

    @Test
    fun `redirect is reported as a captive portal with its host`() {
        val result = detector({
            CaptivePortalProbe(
                statusCode = 302,
                location = "https://portal.hotel.example/login?next=1"
            )
        }).check()

        assertEquals(CaptivePortalStatus.CAPTIVE_PORTAL, result.status)
        assertEquals("portal.hotel.example", result.portalHost)
        assertTrue(result.summary.contains("Sign-in required"))
        assertTrue(result.summary.contains("portal.hotel.example"))
        assertTrue(result.details.any { it.startsWith("Redirect: https://portal.hotel.example") })
    }

    @Test
    fun `intercepted 200 is a captive portal without a redirect host`() {
        val result = detector({ CaptivePortalProbe(statusCode = 200) }).check()

        assertEquals(CaptivePortalStatus.CAPTIVE_PORTAL, result.status)
        assertNull(result.portalHost)
        assertEquals(200, result.httpStatus)
        assertTrue(result.summary.contains("intercepting"))
    }

    @Test
    fun `probe failure with android flag stays a portal`() {
        val result = detector(
            probe = { CaptivePortalProbe(error = "timeout") },
            os = { OsValidation.CAPTIVE_PORTAL }
        ).check()

        assertEquals(CaptivePortalStatus.CAPTIVE_PORTAL, result.status)
        assertTrue(result.summary.contains("timeout"))
    }

    @Test
    fun `probe failure without android flag is a connectivity failure`() {
        val result = detector(
            probe = { CaptivePortalProbe(error = "Network is unreachable") },
            os = { OsValidation.UNVALIDATED }
        ).check()

        assertEquals(CaptivePortalStatus.NO_INTERNET, result.status)
        assertTrue(result.summary.contains("No internet"))
        assertTrue(result.summary.contains("Network is unreachable"))
        assertTrue(result.details.any { it.contains("not a sign-in page") })
    }

    @Test
    fun `reachable probe with android portal flag is online but flagged`() {
        val result = detector(
            probe = { CaptivePortalProbe(statusCode = 204) },
            os = { OsValidation.CAPTIVE_PORTAL }
        ).check()

        assertEquals(CaptivePortalStatus.ONLINE, result.status)
        assertTrue(result.summary.contains("still flags a captive portal"))
        assertTrue(result.details.any { it.contains("disagree") })
    }

    @Test
    fun `a redirect location without a scheme keeps the portal without a host`() {
        val result = detector({
            CaptivePortalProbe(statusCode = 302, location = "/login")
        }).check()

        assertEquals(CaptivePortalStatus.CAPTIVE_PORTAL, result.status)
        assertNull(result.portalHost)
    }

    @Test
    fun `checks are throttled per network but not for a network change or a forced check`() {
        val now = 100_000L
        val lastCheck = now - 10_000L

        assertTrue(
            CaptivePortalCheckPolicy.shouldCheck(
                nowMs = now,
                lastCheckedAtMs = 0L,
                lastNetworkKey = null,
                currentNetworkKey = "wifi"
            )
        )
        assertFalse(
            CaptivePortalCheckPolicy.shouldCheck(now, lastCheck, "wifi", "wifi")
        )
        assertTrue(
            CaptivePortalCheckPolicy.shouldCheck(
                now,
                lastCheck,
                "wifi",
                "wifi",
                force = true
            )
        )
        assertTrue(
            CaptivePortalCheckPolicy.shouldCheck(now, lastCheck, "wifi", "cell")
        )
        assertTrue(
            CaptivePortalCheckPolicy.shouldCheck(
                nowMs = lastCheck + CaptivePortalCheckPolicy.MIN_INTERVAL_MS,
                lastCheckedAtMs = lastCheck,
                lastNetworkKey = "wifi",
                currentNetworkKey = "wifi"
            )
        )
    }
}
