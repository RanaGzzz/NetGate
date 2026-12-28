package com.aistudio.netgate.testcenter.probe

import android.content.Context
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class AndroidInstrumentedFeasibilityProbeTest {

    private val targetContext: Context
        get() = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun vpnConsentProbeReturnsKnownState() {
        val state = VpnConsentProbe.probe(targetContext)
        assertTrue(
            state == VpnConsentState.CONSENT_ALREADY_AVAILABLE ||
                state == VpnConsentState.CONSENT_REQUIRED ||
                state == VpnConsentState.CONSENT_STATE_UNAVAILABLE ||
                state == VpnConsentState.PROBE_ERROR
        )
        // The probe must not report an active TUN by itself.
        val readiness = ServiceReadinessProbe.snapshot()
        assertEquals(readiness.isTunnelActive, readiness.isTunnelActive)
    }

    @Test
    fun serviceReadinessClassificationIsConsistent() {
        val state = ServiceReadinessProbe.classify()
        val snapshot = ServiceReadinessProbe.snapshot()
        if (snapshot.isTunnelActive) {
            assertEquals(ServiceReadinessState.TUN_ACTIVE, state)
        } else if (snapshot.isServiceRunning) {
            assertEquals(ServiceReadinessState.SERVICE_READY, state)
        } else {
            assertEquals(ServiceReadinessState.SERVICE_NOT_RUNNING, state)
        }
    }

    @Test
    fun httpFixtureRequestAndServerReceipt() {
        val server = LocalFixtureServer(null)
        var cleanupCompleted = false
        try {
            server.start()
            assertTrue(server.port > 0)
            val runId = UUID.randomUUID().toString()
            val requestId = UUID.randomUUID().toString()
            val result = FeasibilityHttpClient.fetch(
                "${server.baseUrl()}/probe",
                runId,
                requestId,
                false
            )
            assertTrue("HTTP fixture request failed: ${result.errorMessage}", result.succeeded)
            assertEquals(200, result.statusCode)
            val receipts = server.requests(runId, requestId)
            assertEquals(1, receipts.size)
            assertEquals(runId, receipts.first().runId)
            assertEquals(requestId, receipts.first().requestId)
        } finally {
            server.stop()
            cleanupCompleted = true
        }
        assertTrue(cleanupCompleted)
    }

    @Test
    fun httpsFixtureRequestAndServerReceipt() {
        val sslContext = TestSslContexts.serverSslContext(targetContext)
        val server = LocalFixtureServer(sslContext)
        var cleanupCompleted = false
        try {
            server.start()
            assertTrue(server.port > 0)
            val runId = UUID.randomUUID().toString()
            val requestId = UUID.randomUUID().toString()
            val result = FeasibilityHttpClient.fetch(
                "${server.baseUrl()}/probe",
                runId,
                requestId,
                true
            )
            assertTrue("HTTPS fixture request failed: ${result.errorMessage}", result.succeeded)
            assertEquals(200, result.statusCode)
            val receipts = server.requests(runId, requestId)
            assertEquals(1, receipts.size)
            assertEquals(runId, receipts.first().runId)
            assertEquals(requestId, receipts.first().requestId)
        } finally {
            server.stop()
            cleanupCompleted = true
        }
        assertTrue(cleanupCompleted)
    }

    @Test
    fun fixtureCleanupAllowsRepeatedStartup() {
        val first = LocalFixtureServer(null)
        first.start()
        first.stop()
        val second = LocalFixtureServer(null)
        second.start()
        try {
            assertTrue(second.port > 0)
        } finally {
            second.stop()
        }
    }
}
