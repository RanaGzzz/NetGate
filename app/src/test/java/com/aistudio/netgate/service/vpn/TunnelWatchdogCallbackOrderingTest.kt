package com.aistudio.netgate.service.vpn

import android.net.NetworkCapabilities
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class TunnelWatchdogCallbackOrderingTest {

    @After
    fun cleanup() {
        TunnelWatchdog.cancelPendingJobsForTesting()
        TunnelWatchdog.resetLastTransportForTesting()
        TunnelWatchdog.setRecoveryPendingForTesting(false)
    }

    // NetworkCapabilities is not used inside handleTransportChange (only the transport
    // string matters), so an empty instance is sufficient for deterministic tests.
    private fun emptyCapabilities(): NetworkCapabilities = NetworkCapabilities()

    @Test
    fun `onLost then onCapabilitiesChanged does not cancel transport reconnect job`() = runBlocking {
        val ctx = RuntimeEnvironment.getApplication()

        // Simulate onLost -> handleNetworkChange (starts monitoredWifiJob only)
        TunnelWatchdog.handleNetworkChange(ctx)

        // Simulate onCapabilitiesChanged -> handleTransportChange (starts transportChangeJob)
        TunnelWatchdog.handleTransportChange(ctx, "cell", emptyCapabilities())

        // transportChangeJob must be active: handleNetworkChange must not have cancelled it
        assertTrue(TunnelWatchdog.transportChangeJobForTesting?.isActive == true)

        TunnelWatchdog.cancelPendingJobsForTesting()
    }

    @Test
    fun `onCapabilitiesChanged then onLost does not cancel transport reconnect job`() = runBlocking {
        val ctx = RuntimeEnvironment.getApplication()

        // Simulate onCapabilitiesChanged -> handleTransportChange (starts transportChangeJob)
        TunnelWatchdog.handleTransportChange(ctx, "cell", emptyCapabilities())
        val transportJob = TunnelWatchdog.transportChangeJobForTesting

        // Simulate onLost -> handleNetworkChange (must NOT cancel transportChangeJob)
        TunnelWatchdog.handleNetworkChange(ctx)

        // transportChangeJob must still be active and not cancelled
        assertTrue(transportJob?.isActive == true)
        assertFalse(transportJob?.isCancelled == true)

        TunnelWatchdog.cancelPendingJobsForTesting()
    }

    @Test
    fun `repeated transport events safely replace previous job without overlap`() = runBlocking {
        val ctx = RuntimeEnvironment.getApplication()

        // First transport event
        TunnelWatchdog.handleTransportChange(ctx, "wifi", emptyCapabilities())
        val firstJob = TunnelWatchdog.transportChangeJobForTesting

        // Second transport event (must cancel first and replace)
        TunnelWatchdog.handleTransportChange(ctx, "cell", emptyCapabilities())
        val secondJob = TunnelWatchdog.transportChangeJobForTesting

        // First job must be cancelled
        assertTrue(firstJob?.isCancelled == true)

        // Second job must be active and distinct
        assertTrue(secondJob?.isActive == true)
        assertFalse(firstJob === secondJob)

        TunnelWatchdog.cancelPendingJobsForTesting()
    }

    @Test
    fun `intentional disconnect cancels pending transport reconnect job`() = runBlocking {
        val ctx = RuntimeEnvironment.getApplication()

        // Start a pending transport change (would reconnect if conditions were met)
        TunnelWatchdog.handleTransportChange(ctx, "cell", emptyCapabilities())
        val transportJob = TunnelWatchdog.transportChangeJobForTesting

        // Intentional disconnect must cancel the pending transport job
        TunnelWatchdog.onIntentionalDisconnect(ctx)

        // The transport job must be cancelled, preventing spurious reconnect
        assertTrue(transportJob?.isCancelled == true)

        // Recovery pending must be false after intentional disconnect
        assertFalse(TunnelWatchdog.isRecoveryPendingForTesting())

        TunnelWatchdog.cancelPendingJobsForTesting()
    }
}
