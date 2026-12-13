package com.aistudio.netgate.service.session

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Transition and concurrency regression tests for [VpnSessionCoordinator].
 *
 * These tests use fake endpoints only, so they run on the JVM and exercise the real coordinator
 * logic (mutex, bounded waits, ownership rules and failure handling) without Android or WireGuard.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class VpnSessionCoordinatorTest {

    private val timeouts = VpnTransitionTimeouts(
        firewallStopTimeoutMs = 2_500L,
        firewallStartTimeoutMs = 2_500L,
        tunnelStopTimeoutMs = 3_000L,
        pollIntervalMs = 50L
    )

    private class FakeEndpoints {
        var firewallRunning = false
        var firewallStops = true
        var firewallStarts = true
        var firewallStartDelayMs = 0L
        var tunnelRunning = false
        var tunnelStopClearsState = true
        var tunnelStartFailure: Throwable? = null
        var tunnelStopFailure: Throwable? = null
        var activationDelayMs = 0L
        var activations = 0
        var deactivations = 0
        val events = mutableListOf<String>()

        val ports = VpnSessionPorts(
            firewallRunning = { firewallRunning },
            stopFirewall = {
                events += "stop-firewall"
                if (firewallStops) firewallRunning = false
            },
            startFirewall = {
                events += "start-firewall"
                if (firewallStartDelayMs > 0L) delay(firewallStartDelayMs)
                if (firewallStarts) firewallRunning = true
            },
            tunnelRunning = { tunnelRunning },
            activateTunnel = {
                events += "activate-begin"
                activations++
                if (activationDelayMs > 0L) delay(activationDelayMs)
                tunnelStartFailure?.let { throw it }
                tunnelRunning = true
                events += "activate-end"
            },
            deactivateTunnel = {
                events += "deactivate-tunnel"
                deactivations++
                tunnelStopFailure?.let { throw it }
                if (tunnelStopClearsState) tunnelRunning = false
            }
        )
    }

    private fun newCoordinator() = VpnSessionCoordinator(timeouts)

    @Test
    fun `watchdog recovery clears a stale firewallRestorePending flag`() = runTest {
        val endpoints = FakeEndpoints().apply { firewallRunning = true }
        val coordinator = newCoordinator()

        // Tunnel took the slot and paused the firewall.
        val connect = coordinator.connectTunnel(endpoints.ports, permissionGranted = true)
        assertTrue(connect is VpnTransitionResult.Success)
        assertTrue(coordinator.state.value.firewallRestorePending)

        // Tunnel drops unexpectedly: coordinator releases ownership but keeps the pending flag.
        endpoints.tunnelRunning = false
        val drop = coordinator.handleUnexpectedTunnelDisconnect("unexpected")
        assertTrue(drop is VpnTransitionResult.UnexpectedDisconnect)
        assertEquals(VpnSlotOwner.NONE, coordinator.state.value.owner)
        assertTrue(coordinator.state.value.firewallRestorePending)

        // Watchdog restarts the firewall directly: claiming the slot must clear the stale flag.
        endpoints.firewallRunning = true
        assertTrue(coordinator.claimLocalFirewall())
        assertEquals(VpnSlotOwner.LOCAL_FIREWALL, coordinator.state.value.owner)
        assertFalse(coordinator.state.value.firewallRestorePending)
        assertFalse(coordinator.state.value.firewallWasRunningBeforeTunnel)
    }

    @Test
    fun `after watchdog recovery a later connect does not inherit a stale pending flag`() = runTest {
        val endpoints = FakeEndpoints().apply { firewallRunning = true }
        val coordinator = newCoordinator()
        coordinator.connectTunnel(endpoints.ports, permissionGranted = true)
        endpoints.tunnelRunning = false
        coordinator.handleUnexpectedTunnelDisconnect("unexpected")
        endpoints.firewallRunning = true
        coordinator.claimLocalFirewall()

        // Simulate the firewall being stopped for a fresh tunnel connect.
        endpoints.firewallRunning = true
        val result = coordinator.connectTunnel(endpoints.ports, permissionGranted = true)
        assertTrue(result is VpnTransitionResult.Success)
        // The firewall was running at connect time, so pending reflects this connect only.
        assertTrue(coordinator.state.value.firewallRestorePending)
    }

    @Test
    fun `connect stops the running firewall before activating the tunnel`() = runTest {
        val endpoints = FakeEndpoints().apply { firewallRunning = true }
        val coordinator = newCoordinator()

        val result = coordinator.connectTunnel(endpoints.ports, permissionGranted = true)

        assertTrue(result is VpnTransitionResult.Success)
        assertEquals(
            listOf("stop-firewall", "activate-begin", "activate-end"),
            endpoints.events
        )
        assertEquals(VpnSlotOwner.TUNNEL, coordinator.state.value.owner)
        assertEquals(VpnTransitionPhase.ACTIVE_TUNNEL, coordinator.state.value.phase)
        assertTrue(coordinator.state.value.firewallRestorePending)
        assertTrue(coordinator.state.value.firewallWasRunningBeforeTunnel)
    }

    @Test
    fun `connect never activates the tunnel when the firewall does not stop in time`() = runTest {
        // Regression for the old `repeat(30) { if (!running) return@repeat; delay(50) }` loop,
        // which always slept 1.5 s and then activated the tunnel anyway.
        val endpoints = FakeEndpoints().apply {
            firewallRunning = true
            firewallStops = false
        }
        val coordinator = newCoordinator()

        val result = coordinator.connectTunnel(endpoints.ports, permissionGranted = true)

        assertTrue(result is VpnTransitionResult.Failed)
        val failure = result as VpnTransitionResult.Failed
        assertEquals(VpnTransitionResult.Stage.LOCAL_FIREWALL_STOP, failure.stage)
        assertTrue(failure.timedOut)
        assertEquals(0, endpoints.activations)
        assertEquals(listOf("stop-firewall"), endpoints.events)
        assertEquals(VpnTransitionPhase.ERROR, coordinator.state.value.phase)
        assertEquals(VpnSlotOwner.LOCAL_FIREWALL, coordinator.state.value.owner)
        // The wait is bounded by the configured budget, not by a fixed number of iterations.
        assertEquals(timeouts.firewallStopTimeoutMs, testScheduler.currentTime)
    }

    @Test
    fun `permission denial is rejected before any endpoint is touched`() = runTest {
        val endpoints = FakeEndpoints().apply { firewallRunning = true }
        val coordinator = newCoordinator()

        val result = coordinator.connectTunnel(endpoints.ports, permissionGranted = false)

        assertTrue(result is VpnTransitionResult.Rejected)
        assertEquals(
            VpnTransitionResult.RejectionReason.VPN_PERMISSION_DENIED,
            (result as VpnTransitionResult.Rejected).reason
        )
        assertTrue(endpoints.events.isEmpty())
        assertTrue(endpoints.firewallRunning)
        assertEquals(0, endpoints.activations)
        assertEquals(VpnTransitionPhase.ERROR, coordinator.state.value.phase)
    }

    @Test
    fun `a second connect while the tunnel owns the slot is rejected`() = runTest {
        val endpoints = FakeEndpoints()
        val coordinator = newCoordinator()

        assertTrue(
            coordinator.connectTunnel(endpoints.ports, permissionGranted = true)
                is VpnTransitionResult.Success
        )
        val second = coordinator.connectTunnel(endpoints.ports, permissionGranted = true)

        assertTrue(second is VpnTransitionResult.Rejected)
        assertEquals(
            VpnTransitionResult.RejectionReason.OWNERSHIP_CONFLICT,
            (second as VpnTransitionResult.Rejected).reason
        )
        assertEquals(1, endpoints.activations)
    }

    @Test
    fun `concurrent connects are serialized and only one tunnel is created`() = runTest {
        val endpoints = FakeEndpoints().apply { activationDelayMs = 100L }
        val coordinator = newCoordinator()

        val first = launch { coordinator.connectTunnel(endpoints.ports, permissionGranted = true) }
        val second = launch { coordinator.connectTunnel(endpoints.ports, permissionGranted = true) }
        first.join()
        second.join()

        assertEquals(1, endpoints.activations)
        assertEquals(1, endpoints.events.count { it == "activate-end" })
        assertEquals(VpnSlotOwner.TUNNEL, coordinator.state.value.owner)
    }

    @Test
    fun `connect and disconnect never overlap activation and teardown`() = runTest {
        val endpoints = FakeEndpoints().apply { activationDelayMs = 200L }
        val coordinator = newCoordinator()

        val connect = launch { coordinator.connectTunnel(endpoints.ports, permissionGranted = true) }
        runCurrent()
        val disconnect = launch { coordinator.disconnectTunnel(endpoints.ports) }
        connect.join()
        disconnect.join()

        val activationEnd = endpoints.events.indexOf("activate-end")
        val teardown = endpoints.events.indexOf("deactivate-tunnel")
        assertTrue("activation should finish before teardown", activationEnd >= 0)
        assertTrue("teardown must run after activation", teardown > activationEnd)
        assertEquals(1, endpoints.activations)
        assertEquals(1, endpoints.deactivations)
        assertEquals(VpnSlotOwner.NONE, coordinator.state.value.owner)
    }

    @Test
    fun `disconnect without a restore request leaves the firewall paused`() = runTest {
        val endpoints = FakeEndpoints().apply { firewallRunning = true }
        val coordinator = newCoordinator()
        coordinator.connectTunnel(endpoints.ports, permissionGranted = true)
        endpoints.events.clear()

        val result = coordinator.disconnectTunnel(endpoints.ports, restoreFirewallRequested = false)

        assertTrue(result is VpnTransitionResult.Success)
        assertEquals(listOf("deactivate-tunnel"), endpoints.events)
        assertFalse(endpoints.firewallRunning)
        assertTrue(coordinator.state.value.firewallRestorePending)
        assertEquals(VpnSlotOwner.NONE, coordinator.state.value.owner)
    }

    @Test
    fun `disconnect restores the firewall only after the tunnel reported down`() = runTest {
        val endpoints = FakeEndpoints().apply { firewallRunning = true }
        val coordinator = newCoordinator()
        coordinator.connectTunnel(endpoints.ports, permissionGranted = true)
        endpoints.events.clear()

        val result = coordinator.disconnectTunnel(endpoints.ports, restoreFirewallRequested = true)

        assertTrue(result is VpnTransitionResult.Success)
        assertTrue((result as VpnTransitionResult.Success).restoredFirewall)
        assertEquals(listOf("deactivate-tunnel", "start-firewall"), endpoints.events)
        assertTrue(endpoints.firewallRunning)
        assertEquals(VpnSlotOwner.LOCAL_FIREWALL, coordinator.state.value.owner)
        assertFalse(coordinator.state.value.firewallRestorePending)
    }

    @Test
    fun `disconnect does not restore a firewall that was never paused`() = runTest {
        val endpoints = FakeEndpoints()
        val coordinator = newCoordinator()
        coordinator.connectTunnel(endpoints.ports, permissionGranted = true)
        endpoints.events.clear()

        coordinator.disconnectTunnel(endpoints.ports, restoreFirewallRequested = true)

        assertFalse(endpoints.events.contains("start-firewall"))
        assertFalse(endpoints.firewallRunning)
        assertEquals(VpnSlotOwner.NONE, coordinator.state.value.owner)
    }

    @Test
    fun `tunnel start failure restores the paused firewall and reports the stage`() = runTest {
        val endpoints = FakeEndpoints().apply {
            firewallRunning = true
            tunnelStartFailure = IllegalStateException("TUN_CREATION_ERROR")
        }
        val coordinator = newCoordinator()

        val result = coordinator.connectTunnel(endpoints.ports, permissionGranted = true)

        assertTrue(result is VpnTransitionResult.Failed)
        val failure = result as VpnTransitionResult.Failed
        assertEquals(VpnTransitionResult.Stage.TUNNEL_START, failure.stage)
        assertNotNull(failure.cause)
        assertEquals("TUN_CREATION_ERROR", failure.cause?.message)
        assertEquals(1, endpoints.deactivations)
        assertTrue(endpoints.firewallRunning)
        assertEquals(VpnSlotOwner.LOCAL_FIREWALL, coordinator.state.value.owner)
        assertFalse(coordinator.state.value.firewallRestorePending)
    }

    @Test
    fun `tunnel shutdown failure keeps the slot and never restores the firewall`() = runTest {
        val endpoints = FakeEndpoints().apply { firewallRunning = true }
        val coordinator = newCoordinator()
        coordinator.connectTunnel(endpoints.ports, permissionGranted = true)
        endpoints.tunnelStopFailure = IllegalStateException("GO shutdown failed")
        endpoints.events.clear()

        val result = coordinator.disconnectTunnel(endpoints.ports, restoreFirewallRequested = true)

        assertTrue(result is VpnTransitionResult.Failed)
        assertEquals(
            VpnTransitionResult.Stage.TUNNEL_STOP,
            (result as VpnTransitionResult.Failed).stage
        )
        assertFalse(endpoints.events.contains("start-firewall"))
        assertFalse(endpoints.firewallRunning)
        assertEquals(VpnTransitionPhase.ERROR, coordinator.state.value.phase)
        assertEquals(VpnSlotOwner.TUNNEL, coordinator.state.value.owner)
        assertTrue(coordinator.state.value.firewallRestorePending)
    }

    @Test
    fun `tunnel stop timeout is bounded and the firewall stays down`() = runTest {
        val endpoints = FakeEndpoints().apply {
            firewallRunning = true
            tunnelStopClearsState = false
        }
        val coordinator = newCoordinator()
        coordinator.connectTunnel(endpoints.ports, permissionGranted = true)
        endpoints.events.clear()
        val startedAt = testScheduler.currentTime

        val result = coordinator.disconnectTunnel(endpoints.ports, restoreFirewallRequested = true)

        assertTrue(result is VpnTransitionResult.Failed)
        assertTrue((result as VpnTransitionResult.Failed).timedOut)
        assertEquals(VpnTransitionResult.Stage.TUNNEL_STOP, result.stage)
        assertEquals(timeouts.tunnelStopTimeoutMs, testScheduler.currentTime - startedAt)
        assertFalse(endpoints.events.contains("start-firewall"))
        assertEquals(VpnSlotOwner.TUNNEL, coordinator.state.value.owner)
    }

    @Test
    fun `unexpected disconnect releases ownership without starting the firewall`() = runTest {
        val endpoints = FakeEndpoints().apply { firewallRunning = true }
        val coordinator = newCoordinator()
        coordinator.connectTunnel(endpoints.ports, permissionGranted = true)
        endpoints.tunnelRunning = false
        endpoints.events.clear()

        val result = coordinator.handleUnexpectedTunnelDisconnect()

        assertTrue(result is VpnTransitionResult.UnexpectedDisconnect)
        assertEquals(VpnSlotOwner.NONE, coordinator.state.value.owner)
        assertTrue(coordinator.state.value.unexpectedDisconnect)
        assertTrue(coordinator.state.value.firewallRestorePending)
        assertFalse(endpoints.events.contains("start-firewall"))
        assertFalse(endpoints.firewallRunning)
    }

    @Test
    fun `local firewall cannot claim the slot while the tunnel owns it`() = runTest {
        val endpoints = FakeEndpoints()
        val coordinator = newCoordinator()
        coordinator.connectTunnel(endpoints.ports, permissionGranted = true)

        assertFalse(coordinator.claimLocalFirewall())
        assertEquals(VpnSlotOwner.TUNNEL, coordinator.state.value.owner)
    }

    @Test
    fun `local firewall cannot claim the slot during a transition`() = runTest {
        val endpoints = FakeEndpoints().apply { activationDelayMs = 200L }
        val coordinator = newCoordinator()

        val connect = launch { coordinator.connectTunnel(endpoints.ports, permissionGranted = true) }
        runCurrent()
        advanceTimeBy(50L)
        runCurrent()

        assertFalse(coordinator.claimLocalFirewall())
        assertEquals(VpnTransitionPhase.STARTING_TUNNEL, coordinator.state.value.phase)

        connect.join()
        assertTrue(coordinator.state.value.transitionInFlight.not())
    }

    @Test
    fun `local firewall claim is released when the firewall stops`() = runTest {
        val coordinator = newCoordinator()

        assertTrue(coordinator.claimLocalFirewall())
        assertEquals(VpnSlotOwner.LOCAL_FIREWALL, coordinator.state.value.owner)

        coordinator.releaseLocalFirewall()
        assertEquals(VpnSlotOwner.NONE, coordinator.state.value.owner)
        assertTrue(coordinator.claimLocalFirewall())
    }

    @Test
    fun `restoreLocalFirewall refuses to start while the tunnel is up`() = runTest {
        val endpoints = FakeEndpoints()
        val coordinator = newCoordinator()
        coordinator.connectTunnel(endpoints.ports, permissionGranted = true)
        endpoints.events.clear()

        val restored = coordinator.restoreLocalFirewall(endpoints.ports)

        assertFalse(restored)
        assertTrue(endpoints.events.isEmpty())
        assertEquals(VpnSlotOwner.TUNNEL, coordinator.state.value.owner)
    }

    @Test
    fun `two consecutive connect disconnect cycles restore the firewall`() = runTest {
        val endpoints = FakeEndpoints().apply { firewallRunning = true }
        val coordinator = newCoordinator()

        repeat(2) {
            val connect = coordinator.connectTunnel(endpoints.ports, permissionGranted = true)
            assertTrue(connect is VpnTransitionResult.Success)
            endpoints.tunnelRunning = false
            val disconnect = coordinator.disconnectTunnel(endpoints.ports, restoreFirewallRequested = true)
            assertTrue(disconnect is VpnTransitionResult.Success)
            assertTrue((disconnect as VpnTransitionResult.Success).restoredFirewall)
        }

        assertTrue(endpoints.firewallRunning)
        assertFalse(coordinator.state.value.firewallRestorePending)
        assertEquals(VpnSlotOwner.LOCAL_FIREWALL, coordinator.state.value.owner)
        assertEquals(2, endpoints.events.count { it == "start-firewall" })
    }

    @Test
    fun `second restore can take longer than the old 2_5 second window`() = runTest {
        val endpoints = FakeEndpoints().apply {
            firewallRunning = true
            firewallStartDelayMs = 3_000L
        }
        val coordinator = newCoordinator()

        coordinator.connectTunnel(endpoints.ports, permissionGranted = true)
        endpoints.tunnelRunning = false
        val first = coordinator.disconnectTunnel(endpoints.ports, restoreFirewallRequested = true)
        assertTrue(first is VpnTransitionResult.Success)
        assertTrue((first as VpnTransitionResult.Success).restoredFirewall)

        endpoints.firewallRunning = true
        endpoints.firewallStartDelayMs = 0L
        coordinator.connectTunnel(endpoints.ports, permissionGranted = true)
        endpoints.tunnelRunning = false
        endpoints.firewallRunning = false
        endpoints.firewallStartDelayMs = 3_000L
        val second = coordinator.disconnectTunnel(endpoints.ports, restoreFirewallRequested = true)

        assertTrue(second is VpnTransitionResult.Success)
        assertTrue((second as VpnTransitionResult.Success).restoredFirewall)
        assertTrue(endpoints.firewallRunning)
        assertFalse(coordinator.state.value.firewallRestorePending)
    }

    @Test
    fun `restore timeout keeps pending state for retry`() = runTest {
        val endpoints = FakeEndpoints().apply {
            firewallRunning = true
            firewallStarts = false
        }
        val coordinator = newCoordinator()
        coordinator.connectTunnel(endpoints.ports, permissionGranted = true)
        endpoints.tunnelRunning = false

        val result = coordinator.disconnectTunnel(endpoints.ports, restoreFirewallRequested = true)

        assertTrue(result is VpnTransitionResult.Success)
        assertFalse((result as VpnTransitionResult.Success).restoredFirewall)
        assertFalse(endpoints.firewallRunning)
        assertTrue(coordinator.state.value.firewallRestorePending)
    }

    @Test
    fun `retry after timeout restores and clears pending`() = runTest {
        val endpoints = FakeEndpoints().apply {
            firewallRunning = true
            firewallStarts = false
        }
        val coordinator = newCoordinator()
        coordinator.connectTunnel(endpoints.ports, permissionGranted = true)
        endpoints.tunnelRunning = false
        val failed = coordinator.disconnectTunnel(endpoints.ports, restoreFirewallRequested = true)
        assertFalse((failed as VpnTransitionResult.Success).restoredFirewall)
        assertTrue(coordinator.state.value.firewallRestorePending)

        endpoints.firewallStarts = true
        val retry = coordinator.restoreLocalFirewall(endpoints.ports)
        assertTrue(retry)
        assertTrue(endpoints.firewallRunning)
        assertFalse(coordinator.state.value.firewallRestorePending)
        assertEquals(VpnSlotOwner.LOCAL_FIREWALL, coordinator.state.value.owner)
    }

    @Test
    fun `duplicate disconnect callbacks do not start the firewall twice`() = runTest {
        val endpoints = FakeEndpoints().apply { firewallRunning = true }
        val coordinator = newCoordinator()
        coordinator.connectTunnel(endpoints.ports, permissionGranted = true)
        endpoints.tunnelRunning = false

        val first = coordinator.disconnectTunnel(endpoints.ports, restoreFirewallRequested = true)
        assertTrue(first is VpnTransitionResult.Success)
        val second = coordinator.disconnectTunnel(endpoints.ports, restoreFirewallRequested = true)
        assertTrue(second is VpnTransitionResult.Success)

        assertEquals(1, endpoints.events.count { it == "start-firewall" })
        assertTrue(endpoints.firewallRunning)
    }

    @Test
    fun `connect failure then retry restores the firewall`() = runTest {
        val endpoints = FakeEndpoints().apply {
            firewallRunning = true
            tunnelStartFailure = IllegalStateException("boom")
        }
        val coordinator = newCoordinator()
        val failed = coordinator.connectTunnel(endpoints.ports, permissionGranted = true)
        assertTrue(failed is VpnTransitionResult.Failed)
        assertTrue(endpoints.firewallRunning)
        assertFalse(coordinator.state.value.firewallRestorePending)

        endpoints.tunnelStartFailure = null
        endpoints.firewallRunning = true
        val retried = coordinator.connectTunnel(endpoints.ports, permissionGranted = true)
        assertTrue(retried is VpnTransitionResult.Success)
        assertTrue(coordinator.state.value.firewallRestorePending)
    }

    @Test
    fun `cancellation during restoration keeps pending state`() = runTest {
        val endpoints = FakeEndpoints().apply {
            firewallRunning = true
            firewallStarts = false
            firewallStartDelayMs = 10_000L
        }
        val coordinator = newCoordinator()
        coordinator.connectTunnel(endpoints.ports, permissionGranted = true)
        endpoints.tunnelRunning = false

        val job = launch {
            runCatching {
                coordinator.disconnectTunnel(endpoints.ports, restoreFirewallRequested = true)
            }
        }
        advanceTimeBy(100L)
        job.cancel()
        job.join()

        assertTrue(coordinator.state.value.firewallRestorePending)
    }

    @Test
    fun `two simultaneous disconnects start the firewall at most once`() = runTest {
        val endpoints = FakeEndpoints().apply {
            firewallRunning = true
            firewallStartDelayMs = 100L
        }
        val coordinator = newCoordinator()
        coordinator.connectTunnel(endpoints.ports, permissionGranted = true)
        endpoints.events.clear()

        val first = launch { coordinator.disconnectTunnel(endpoints.ports, restoreFirewallRequested = true) }
        runCurrent()
        val second = launch { coordinator.disconnectTunnel(endpoints.ports, restoreFirewallRequested = true) }
        first.join()
        second.join()

        assertEquals(1, endpoints.events.count { it == "start-firewall" })
        assertFalse(coordinator.state.value.firewallRestorePending)
        assertEquals(VpnSlotOwner.LOCAL_FIREWALL, coordinator.state.value.owner)
    }

    @Test
    fun `connect during restoration is rejected and does not corrupt state`() = runTest {
        val endpoints = FakeEndpoints().apply {
            firewallRunning = true
            firewallStartDelayMs = 1_000L
        }
        val coordinator = newCoordinator()
        coordinator.connectTunnel(endpoints.ports, permissionGranted = true)
        endpoints.events.clear()

        val restoreJob = launch { coordinator.disconnectTunnel(endpoints.ports, restoreFirewallRequested = true) }
        runCurrent()
        assertTrue(coordinator.state.value.restoreOperationId != 0L)

        val connectResult = coordinator.connectTunnel(endpoints.ports, permissionGranted = true)
        assertTrue(connectResult is VpnTransitionResult.Rejected)
        assertEquals(
            VpnTransitionResult.RejectionReason.RESTORATION_IN_PROGRESS,
            (connectResult as VpnTransitionResult.Rejected).reason
        )
        assertTrue(coordinator.state.value.restoreOperationId != 0L)

        restoreJob.join()
        assertEquals(VpnSlotOwner.LOCAL_FIREWALL, coordinator.state.value.owner)
        assertFalse(coordinator.state.value.firewallRestorePending)
    }

    @Test
    fun `cancelled restore leaves a retryable state`() = runTest {
        val endpoints = FakeEndpoints().apply {
            firewallRunning = true
            firewallStartDelayMs = 10_000L
        }
        val coordinator = newCoordinator()
        coordinator.connectTunnel(endpoints.ports, permissionGranted = true)
        endpoints.events.clear()

        val job = launch { coordinator.disconnectTunnel(endpoints.ports, restoreFirewallRequested = true) }
        runCurrent()
        assertTrue(coordinator.state.value.restoreOperationId != 0L)

        job.cancel()
        job.join()

        assertTrue(coordinator.state.value.firewallRestorePending)
        assertEquals(0L, coordinator.state.value.restoreOperationId)
        assertEquals(VpnTransitionPhase.ERROR, coordinator.state.value.phase)
    }

    @Test
    fun `cancelled restore does not prevent a later successful restore`() = runTest {
        val endpoints = FakeEndpoints().apply {
            firewallRunning = true
            firewallStartDelayMs = 10_000L
        }
        val coordinator = newCoordinator()
        coordinator.connectTunnel(endpoints.ports, permissionGranted = true)
        endpoints.events.clear()

        val job = launch { coordinator.disconnectTunnel(endpoints.ports, restoreFirewallRequested = true) }
        runCurrent()
        job.cancel()
        job.join()

        endpoints.firewallStartDelayMs = 0L
        val restored = coordinator.restoreLocalFirewall(endpoints.ports)
        assertTrue(restored)
        assertFalse(coordinator.state.value.firewallRestorePending)
        assertEquals(VpnSlotOwner.LOCAL_FIREWALL, coordinator.state.value.owner)
    }

    @Test
    fun `after cancelled restore the coordinator remains usable`() = runTest {
        val endpoints = FakeEndpoints().apply {
            firewallRunning = true
            firewallStartDelayMs = 10_000L
        }
        val coordinator = newCoordinator()
        coordinator.connectTunnel(endpoints.ports, permissionGranted = true)
        endpoints.events.clear()

        val job = launch { coordinator.disconnectTunnel(endpoints.ports, restoreFirewallRequested = true) }
        runCurrent()
        job.cancel()
        job.join()

        endpoints.firewallStartDelayMs = 0L
        val result = coordinator.connectTunnel(endpoints.ports, permissionGranted = true)
        assertTrue(result is VpnTransitionResult.Success)
        assertEquals(VpnSlotOwner.TUNNEL, coordinator.state.value.owner)
    }

    @Test
    fun `timeout then retry succeeds`() = runTest {
        val endpoints = FakeEndpoints().apply {
            firewallRunning = true
            firewallStarts = false
        }
        val coordinator = newCoordinator()
        coordinator.connectTunnel(endpoints.ports, permissionGranted = true)
        endpoints.events.clear()

        val result = coordinator.disconnectTunnel(endpoints.ports, restoreFirewallRequested = true)
        assertTrue(result is VpnTransitionResult.Success)
        assertFalse((result as VpnTransitionResult.Success).restoredFirewall)
        assertTrue(coordinator.state.value.firewallRestorePending)

        endpoints.firewallStarts = true
        assertTrue(coordinator.restoreLocalFirewall(endpoints.ports))
        assertFalse(coordinator.state.value.firewallRestorePending)
        assertEquals(VpnSlotOwner.LOCAL_FIREWALL, coordinator.state.value.owner)
    }

    @Test
    fun `startup failure preserves pending recovery and permits retry`() = runTest {
        val endpoints = FakeEndpoints().apply {
            firewallRunning = true
            firewallStarts = false
        }
        val coordinator = newCoordinator()
        coordinator.connectTunnel(endpoints.ports, permissionGranted = true)
        endpoints.events.clear()

        val result = coordinator.disconnectTunnel(endpoints.ports, restoreFirewallRequested = true)
        assertTrue(result is VpnTransitionResult.Success)
        assertFalse((result as VpnTransitionResult.Success).restoredFirewall)
        assertTrue(coordinator.state.value.firewallRestorePending)

        endpoints.firewallStarts = true
        assertTrue(coordinator.restoreLocalFirewall(endpoints.ports))
        assertFalse(coordinator.state.value.firewallRestorePending)
    }

    @Test
    fun `two consecutive connect disconnect cycles succeed`() = runTest {
        val endpoints = FakeEndpoints().apply { firewallRunning = true }
        val coordinator = newCoordinator()

        repeat(2) {
            val connect = coordinator.connectTunnel(endpoints.ports, permissionGranted = true)
            assertTrue(connect is VpnTransitionResult.Success)

            val disconnect = coordinator.disconnectTunnel(endpoints.ports, restoreFirewallRequested = true)
            assertTrue(disconnect is VpnTransitionResult.Success)
            assertTrue((disconnect as VpnTransitionResult.Success).restoredFirewall)
        }

        assertEquals(VpnSlotOwner.LOCAL_FIREWALL, coordinator.state.value.owner)
        assertFalse(coordinator.state.value.firewallRestorePending)
    }

}
