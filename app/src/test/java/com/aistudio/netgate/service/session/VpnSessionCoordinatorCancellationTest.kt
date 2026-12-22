package com.aistudio.netgate.service.session

import com.aistudio.netgate.service.session.VpnSessionPorts
import com.aistudio.netgate.service.session.VpnSlotOwner
import com.aistudio.netgate.service.session.VpnTransitionPhase
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class VpnSessionCoordinatorCancellationTest {

    private fun baseState() = VpnSessionState()

    @Test
    fun `cancellation during activateTunnel leaves tunnel ownership uncertain`() = runTest {
        val coordinator = VpnSessionCoordinator()
        val tunnelStarted = CompletableDeferred<Unit>()
        val neverFinishes = CompletableDeferred<Unit>()
        val tunnelOwned = java.util.concurrent.atomic.AtomicBoolean(false)
        val ports = VpnSessionPorts(
            firewallRunning = { false },
            stopFirewall = {},
            startFirewall = {},
            tunnelRunning = { tunnelOwned.get() },
            activateTunnel = {
                tunnelOwned.set(true)
                tunnelStarted.complete(Unit)
                neverFinishes.await()
            },
            deactivateTunnel = { tunnelOwned.set(false) }
        )

        val job = launch {
            coordinator.connectTunnel(ports, permissionGranted = true)
        }
        tunnelStarted.await()
        job.cancel()
        job.join()

        assertEquals(VpnSlotOwner.TUNNEL, coordinator.state.value.owner)
        assertEquals(VpnTransitionPhase.ERROR, coordinator.state.value.phase)
        assertFalse(coordinator.state.value.transitionInFlight)
        assertFalse(coordinator.state.value.firewallRestorePending)
    }

    @Test
    fun `cancellation during firewall stop wait preserves pending restoration`() = runTest {
        val coordinator = VpnSessionCoordinator()
        var firewallRunning = true
        val ports = VpnSessionPorts(
            firewallRunning = { firewallRunning },
            stopFirewall = {},
            startFirewall = {},
            tunnelRunning = { false },
            activateTunnel = { firewallRunning = false },
            deactivateTunnel = {}
        )

        val job = launch {
            coordinator.connectTunnel(ports, permissionGranted = true)
        }
        // Give the coordinator time to enter the firewall-stop wait.
        kotlinx.coroutines.delay(100)
        job.cancel()
        job.join()

        assertEquals(VpnSlotOwner.LOCAL_FIREWALL, coordinator.state.value.owner)
        assertEquals(VpnTransitionPhase.ERROR, coordinator.state.value.phase)
        assertFalse(coordinator.state.value.transitionInFlight)
        assertTrue(coordinator.state.value.firewallRestorePending)
    }

    @Test
    fun `cancellation during deactivateTunnel keeps tunnel as owner`() = runTest {
        val coordinator = VpnSessionCoordinator()
        // Establish tunnel ownership first.
        var tunnelOwned = false
        val setupPorts = VpnSessionPorts(
            firewallRunning = { false },
            stopFirewall = {},
            startFirewall = {},
            tunnelRunning = { tunnelOwned },
            activateTunnel = { tunnelOwned = true },
            deactivateTunnel = {}
        )
        coordinator.connectTunnel(setupPorts, permissionGranted = true)
        assertEquals(VpnSlotOwner.TUNNEL, coordinator.state.value.owner)

        val teardownStarted = CompletableDeferred<Unit>()
        val neverFinishes = CompletableDeferred<Unit>()
        val ports = VpnSessionPorts(
            firewallRunning = { false },
            stopFirewall = {},
            startFirewall = {},
            tunnelRunning = { true },
            activateTunnel = {},
            deactivateTunnel = {
                teardownStarted.complete(Unit)
                neverFinishes.await()
            }
        )

        val job = launch {
            coordinator.disconnectTunnel(ports, restoreFirewallRequested = false)
        }
        teardownStarted.await()
        job.cancel()
        job.join()

        assertEquals(VpnSlotOwner.TUNNEL, coordinator.state.value.owner)
        assertEquals(VpnTransitionPhase.ERROR, coordinator.state.value.phase)
        assertFalse(coordinator.state.value.transitionInFlight)
    }

    @Test
    fun `cancellation during tunnel stop wait keeps tunnel as owner`() = runTest {
        val coordinator = VpnSessionCoordinator()
        val tunnelOwned = java.util.concurrent.atomic.AtomicBoolean(true)
        val setupPorts = VpnSessionPorts(
            firewallRunning = { false },
            stopFirewall = {},
            startFirewall = {},
            tunnelRunning = { tunnelOwned.get() },
            activateTunnel = { tunnelOwned.set(true) },
            deactivateTunnel = {}
        )
        coordinator.connectTunnel(setupPorts, permissionGranted = true)

        val ports = VpnSessionPorts(
            firewallRunning = { false },
            stopFirewall = {},
            startFirewall = {},
            tunnelRunning = { true },
            activateTunnel = {},
            deactivateTunnel = {}
        )

        val job = launch {
            coordinator.disconnectTunnel(ports, restoreFirewallRequested = false)
        }
        kotlinx.coroutines.delay(100)
        job.cancel()
        job.join()

        assertEquals(VpnSlotOwner.TUNNEL, coordinator.state.value.owner)
        assertEquals(VpnTransitionPhase.ERROR, coordinator.state.value.phase)
        assertFalse(coordinator.state.value.transitionInFlight)
    }
}
