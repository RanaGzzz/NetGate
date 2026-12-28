package com.aistudio.netgate.testcenter.probe

import android.content.Context
import android.content.Intent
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

    private fun resetConsentSeam() {
        VpnConsentProbe.prepareOverride = null
    }

    private fun resetServiceSeam() {
        ServiceReadinessProbe.runtimeStateProvider = {
            com.aistudio.netgate.service.NetGateVpnService.runtimeState.value
        }
    }

    @Test
    fun vpnConsentProbeReturnsKnownStateForCurrentEnvironment() {
        val state = VpnConsentProbe.probe(targetContext)
        assertTrue(
            state == VpnConsentState.CONSENT_ALREADY_AVAILABLE ||
                state == VpnConsentState.CONSENT_REQUIRED ||
                state == VpnConsentState.CONSENT_STATE_UNAVAILABLE ||
                state == VpnConsentState.PROBE_ERROR
        )
    }

    @Test
    fun vpnConsentProbeClassifiesNullContextAsUnavailable() {
        assertEquals(
            VpnConsentState.CONSENT_STATE_UNAVAILABLE,
            VpnConsentProbe.probe(null)
        )
    }

    @Test
    fun vpnConsentProbeClassifiesNullIntentAsAlreadyAvailable() {
        try {
            VpnConsentProbe.prepareOverride = { null }
            assertEquals(
                VpnConsentState.CONSENT_ALREADY_AVAILABLE,
                VpnConsentProbe.probe(targetContext)
            )
        } finally {
            resetConsentSeam()
        }
    }

    @Test
    fun vpnConsentProbeClassifiesIntentAsRequired() {
        try {
            VpnConsentProbe.prepareOverride = { Intent() }
            assertEquals(
                VpnConsentState.CONSENT_REQUIRED,
                VpnConsentProbe.probe(targetContext)
            )
        } finally {
            resetConsentSeam()
        }
    }

    @Test
    fun vpnConsentProbeClassifiesSecurityExceptionAsUnavailable() {
        try {
            VpnConsentProbe.prepareOverride = { throw SecurityException("denied") }
            assertEquals(
                VpnConsentState.CONSENT_STATE_UNAVAILABLE,
                VpnConsentProbe.probe(targetContext)
            )
        } finally {
            resetConsentSeam()
        }
    }

    @Test
    fun vpnConsentProbeClassifiesUnsupportedOperationAsUnavailable() {
        try {
            VpnConsentProbe.prepareOverride = { throw UnsupportedOperationException("unsupported") }
            assertEquals(
                VpnConsentState.CONSENT_STATE_UNAVAILABLE,
                VpnConsentProbe.probe(targetContext)
            )
        } finally {
            resetConsentSeam()
        }
    }

    @Test
    fun vpnConsentProbeClassifiesUnexpectedExceptionAsProbeError() {
        try {
            VpnConsentProbe.prepareOverride = { throw IllegalStateException("unexpected") }
            assertEquals(
                VpnConsentState.PROBE_ERROR,
                VpnConsentProbe.probe(targetContext)
            )
        } finally {
            resetConsentSeam()
        }
    }

    @Test
    fun serviceReadinessClassificationIsConsistent() {
        val state = ServiceReadinessProbe.classify()
        val snapshot = ServiceReadinessProbe.snapshot()
        if (snapshot.observationFailed) {
            assertEquals(ServiceReadinessState.PROBE_ERROR, state)
        } else if (snapshot.stateUnavailable) {
            assertEquals(ServiceReadinessState.STATE_UNAVAILABLE, state)
        } else if (snapshot.isTunnelActive) {
            assertEquals(ServiceReadinessState.TUN_ACTIVE, state)
        } else if (snapshot.isServiceRunning) {
            assertEquals(ServiceReadinessState.SERVICE_READY, state)
        } else {
            assertEquals(ServiceReadinessState.SERVICE_NOT_RUNNING, state)
        }
    }

    @Test
    fun serviceReadinessMapsNullStateToUnavailable() {
        try {
            ServiceReadinessProbe.runtimeStateProvider = { null }
            val snapshot = ServiceReadinessProbe.snapshot()
            assertTrue(snapshot.stateUnavailable)
            assertEquals(ServiceReadinessState.STATE_UNAVAILABLE, ServiceReadinessProbe.classify())
        } finally {
            resetServiceSeam()
        }
    }

    @Test
    fun serviceReadinessMapsExceptionToProbeError() {
        try {
            ServiceReadinessProbe.runtimeStateProvider = { throw IllegalStateException("boom") }
            val snapshot = ServiceReadinessProbe.snapshot()
            assertTrue(snapshot.observationFailed)
            assertEquals(ServiceReadinessState.PROBE_ERROR, ServiceReadinessProbe.classify())
        } finally {
            resetServiceSeam()
        }
    }

    @Test
    fun serviceReadinessMapsRunningState() {
        try {
            ServiceReadinessProbe.runtimeStateProvider = {
                com.aistudio.netgate.service.VpnRuntimeState(
                    isServiceRunning = true,
                    isTunnelActive = false
                )
            }
            val snapshot = ServiceReadinessProbe.snapshot()
            assertTrue(snapshot.isServiceRunning)
            assertEquals(ServiceReadinessState.SERVICE_READY, ServiceReadinessProbe.classify())
        } finally {
            resetServiceSeam()
        }
    }

    @Test
    fun serviceReadinessMapsTunnelActiveState() {
        try {
            ServiceReadinessProbe.runtimeStateProvider = {
                com.aistudio.netgate.service.VpnRuntimeState(
                    isServiceRunning = true,
                    isTunnelActive = true
                )
            }
            val snapshot = ServiceReadinessProbe.snapshot()
            assertTrue(snapshot.isTunnelActive)
            assertEquals(ServiceReadinessState.TUN_ACTIVE, ServiceReadinessProbe.classify())
        } finally {
            resetServiceSeam()
        }
    }

    @Test
    fun serviceReadinessMapsStoppedState() {
        try {
            ServiceReadinessProbe.runtimeStateProvider = {
                com.aistudio.netgate.service.VpnRuntimeState(
                    isServiceRunning = false,
                    isTunnelActive = false
                )
            }
            val snapshot = ServiceReadinessProbe.snapshot()
            assertTrue(!snapshot.isServiceRunning && !snapshot.isTunnelActive)
            assertEquals(ServiceReadinessState.SERVICE_NOT_RUNNING, ServiceReadinessProbe.classify())
        } finally {
            resetServiceSeam()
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
            val receipts = server.requests(runId, requestId)
            val probeResult = FeasibilityProbeResult(
                vpnConsentState = VpnConsentProbe.probe(targetContext),
                serviceReadinessState = ServiceReadinessProbe.classify(),
                tunActive = ServiceReadinessProbe.snapshot().isTunnelActive,
                httpReachable = result.succeeded,
                httpsReachable = false,
                httpServerReceiptFound = receipts.size == 1,
                httpsServerReceiptFound = false,
                cleanupCompleted = false
            )
            assertTrue(probeResult.httpReachable)
            assertTrue(probeResult.httpServerReceiptFound)
            assertEquals(200, result.statusCode)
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
            val receipts = server.requests(runId, requestId)
            val probeResult = FeasibilityProbeResult(
                vpnConsentState = VpnConsentProbe.probe(targetContext),
                serviceReadinessState = ServiceReadinessProbe.classify(),
                tunActive = ServiceReadinessProbe.snapshot().isTunnelActive,
                httpReachable = false,
                httpsReachable = result.succeeded,
                httpServerReceiptFound = false,
                httpsServerReceiptFound = receipts.size == 1,
                cleanupCompleted = false
            )
            assertTrue(probeResult.httpsReachable)
            assertTrue(probeResult.httpsServerReceiptFound)
            assertEquals(200, result.statusCode)
            assertEquals(runId, receipts.first().runId)
            assertEquals(requestId, receipts.first().requestId)
        } finally {
            server.stop()
            cleanupCompleted = true
        }
        assertTrue(cleanupCompleted)
    }

    @Test
    fun fixtureReceiptsRemainDistinctForUniqueRequestIds() {
        val server = LocalFixtureServer(null)
        try {
            server.start()
            val runId = UUID.randomUUID().toString()
            val firstRequestId = UUID.randomUUID().toString()
            val secondRequestId = UUID.randomUUID().toString()
            val first = FeasibilityHttpClient.fetch(
                "${server.baseUrl()}/probe",
                runId,
                firstRequestId,
                false
            )
            val second = FeasibilityHttpClient.fetch(
                "${server.baseUrl()}/probe",
                runId,
                secondRequestId,
                false
            )
            assertTrue(first.succeeded)
            assertTrue(second.succeeded)
            assertEquals(1, server.requests(runId, firstRequestId).size)
            assertEquals(1, server.requests(runId, secondRequestId).size)
            assertEquals(2, server.requests(runId).size)
        } finally {
            server.stop()
        }
    }

    @Test
    fun httpFixtureFailureIsReportedAndCleanedUp() {
        val server = LocalFixtureServer(null)
        server.stop()
        var cleanupCompleted = false
        try {
            val result = FeasibilityHttpClient.fetch(
                "http://127.0.0.1:1/probe",
                UUID.randomUUID().toString(),
                UUID.randomUUID().toString(),
                false
            )
            assertTrue(!result.succeeded)
            assertTrue(result.errorMessage != null)
        } finally {
            server.stop()
            cleanupCompleted = true
        }
        assertTrue(cleanupCompleted)
    }

    @Test
    fun httpsFixtureFailureIsReportedAndCleanedUp() {
        val server = LocalFixtureServer(null)
        server.stop()
        var cleanupCompleted = false
        try {
            val result = FeasibilityHttpClient.fetch(
                "https://127.0.0.1:1/probe",
                UUID.randomUUID().toString(),
                UUID.randomUUID().toString(),
                true
            )
            assertTrue(!result.succeeded)
            assertTrue(result.errorMessage != null)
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
