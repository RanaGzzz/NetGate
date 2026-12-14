package com.aistudio.netgate.service

import com.aistudio.netgate.data.model.VpnGuardConnectionState
import com.aistudio.netgate.service.session.VpnSessionCoordinator
import com.aistudio.netgate.service.session.VpnSessionPorts
import com.aistudio.netgate.service.session.VpnSlotOwner
import com.aistudio.netgate.service.session.VpnTransitionResult
import com.aistudio.netgate.service.vpn.TunnelWatchdog
import com.wireguard.android.backend.Tunnel
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowVpnService

/**
 * Covers the production [Tunnel.State] callback in [VpnGuardManager]: the unexpected-drop recovery
 * path, its suppression during an intentional teardown, and duplicate/stale DOWN events.
 *
 * The tests drive the real callback (including the [Tunnel.onStateChange] delegate), the real
 * process-wide [VpnSessionCoordinator], and the real recovery entry point. Only the recovery hook
 * and the coordinator's endpoints are fakes, so no Android tunnel is needed.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class VpnGuardBackendStateTest {

    private val recoveryCalls = AtomicInteger(0)
    private var tunnelOwned = false

    @Before
    fun setUp() {
        // Gives the manager an app context and a clean DISCONNECTED runtime, as a real session does.
        runBlocking { VpnGuardManager.disconnect(RuntimeEnvironment.getApplication()) }
        recoveryCalls.set(0)
    }

    @After
    fun tearDown() {
        VpnGuardManager.unexpectedDropRecovery = TunnelWatchdog::onUnexpectedDrop
        runBlocking {
            VpnSessionCoordinator.instance.disconnectTunnel(fakePorts())
        }
        tunnelOwned = false
        VpnGuardManager.handleBackendStateChange(Tunnel.State.DOWN, intentional = true)
    }

    @Test
    fun `unexpected DOWN while WireGuard is active invokes recovery once and releases ownership`() {
        countRecovery()
        val tunnel = VpnGuardManager.backendTunnelForTesting
        takeTunnelOwnership()
        tunnel.onStateChange(Tunnel.State.UP)
        assertEquals(
            VpnGuardConnectionState.CONNECTED,
            VpnGuardManager.runtimeState.value.connectionState
        )

        tunnel.onStateChange(Tunnel.State.DOWN)

        // Synchronous part of the callback.
        assertEquals(
            VpnGuardConnectionState.DISCONNECTED,
            VpnGuardManager.runtimeState.value.connectionState
        )
        // Asynchronous part: coordinator release, then the recovery entry point.
        assertTrue(
            "coordinator should release ownership and invoke recovery once",
            awaitTrue {
                VpnSessionCoordinator.instance.state.value.owner == VpnSlotOwner.NONE &&
                    VpnSessionCoordinator.instance.state.value.unexpectedDisconnect &&
                    recoveryCalls.get() == 1
            }
        )
        assertEquals(
            VpnSlotOwner.NONE,
            VpnSessionCoordinator.instance.state.value.owner
        )
        assertTrue(
            VpnSessionCoordinator.instance.state.value.lastResult
                is VpnTransitionResult.UnexpectedDisconnect
        )
    }

    @Test
    fun `intentional disconnect does not trigger unexpected-drop recovery`() {
        countRecovery()
        takeTunnelOwnership()
        VpnGuardManager.handleBackendStateChange(Tunnel.State.UP)

        VpnGuardManager.handleBackendStateChange(Tunnel.State.DOWN, intentional = true)

        assertEquals(
            VpnGuardConnectionState.DISCONNECTED,
            VpnGuardManager.runtimeState.value.connectionState
        )
        // Give any asynchronous work a chance to run before asserting it did not happen.
        Thread.sleep(300)
        assertEquals(0, recoveryCalls.get())
        assertEquals(VpnSlotOwner.TUNNEL, VpnSessionCoordinator.instance.state.value.owner)
        assertFalse(VpnSessionCoordinator.instance.state.value.unexpectedDisconnect)
    }

    @Test
    fun `duplicate DOWN after ownership was released causes no state change or extra recovery`() {
        countRecovery()
        takeTunnelOwnership()
        VpnGuardManager.handleBackendStateChange(Tunnel.State.UP)
        VpnGuardManager.handleBackendStateChange(Tunnel.State.DOWN)
        assertTrue(awaitTrue { recoveryCalls.get() == 1 })
        val resultAfterDrop = VpnSessionCoordinator.instance.state.value.lastResult

        VpnGuardManager.handleBackendStateChange(Tunnel.State.DOWN)

        Thread.sleep(300)
        assertEquals(1, recoveryCalls.get())
        assertEquals(
            VpnSlotOwner.NONE,
            VpnSessionCoordinator.instance.state.value.owner
        )
        assertEquals(
            resultAfterDrop,
            VpnSessionCoordinator.instance.state.value.lastResult
        )
    }

    @Test
    fun `stale DOWN on the coordinator does not change ownership or the last result`() = runBlocking {
        countRecovery()
        takeTunnelOwnership()
        VpnGuardManager.handleBackendStateChange(Tunnel.State.UP)
        VpnGuardManager.handleBackendStateChange(Tunnel.State.DOWN)
        assertTrue(awaitTrue { recoveryCalls.get() == 1 })
        val afterDrop = VpnSessionCoordinator.instance.state.value

        val late = VpnSessionCoordinator.instance.handleUnexpectedTunnelDisconnect("late DOWN")

        assertTrue(late is VpnTransitionResult.UnexpectedDisconnect)
        assertEquals(afterDrop, VpnSessionCoordinator.instance.state.value)
    }

    @Test
    fun `TOGGLE and UP still map to the existing connection states`() {
        countRecovery()
        VpnGuardManager.handleBackendStateChange(Tunnel.State.TOGGLE)
        assertEquals(
            VpnGuardConnectionState.CONNECTING,
            VpnGuardManager.runtimeState.value.connectionState
        )

        VpnGuardManager.handleBackendStateChange(Tunnel.State.UP)
        assertEquals(
            VpnGuardConnectionState.CONNECTED,
            VpnGuardManager.runtimeState.value.connectionState
        )

        VpnGuardManager.handleBackendStateChange(Tunnel.State.DOWN, intentional = true)
        assertEquals(
            VpnGuardConnectionState.DISCONNECTED,
            VpnGuardManager.runtimeState.value.connectionState
        )
        assertEquals(0, recoveryCalls.get())
    }

    /**
     * Uses the untouched production hook. The watchdog is allowed to run only far enough to record
     * the recovery event: VPN consent is denied so the firewall cannot build a TUN, and the watchdog
     * is cancelled before the test ends.
     */
    @Test
    fun `default recovery hook reports the drop to the watchdog`() {
        val context = RuntimeEnvironment.getApplication()
        val recoveriesBefore = ServiceEventLog.counters.value.recoveries
        ShadowVpnService.setPrepareResult(android.content.Intent("android.net.VpnService.PREPARE"))
        try {
            takeTunnelOwnership()
            VpnGuardManager.backendTunnelForTesting.onStateChange(Tunnel.State.UP)
            VpnGuardManager.backendTunnelForTesting.onStateChange(Tunnel.State.DOWN)

            assertTrue(
                "the default hook must reach TunnelWatchdog.onUnexpectedDrop",
                awaitTrue {
                    ServiceEventLog.counters.value.recoveries == recoveriesBefore + 1
                }
            )
            assertTrue(
                VpnSessionCoordinator.instance.state.value.lastResult
                    is VpnTransitionResult.UnexpectedDisconnect
            )
        } finally {
            TunnelWatchdog.onIntentionalDisconnect(context)
            ShadowVpnService.setPrepareResult(null)
        }
        assertEquals(false, TunnelWatchdog.isRecoveryPendingForTesting())
    }

    private fun countRecovery() {
        VpnGuardManager.unexpectedDropRecovery = { recoveryCalls.incrementAndGet() }
    }

    private fun takeTunnelOwnership() {
        runBlocking {
            VpnSessionCoordinator.instance.connectTunnel(fakePorts(), permissionGranted = true)
        }
        tunnelOwned = true
        assertEquals(
            VpnSlotOwner.TUNNEL,
            VpnSessionCoordinator.instance.state.value.owner
        )
    }

    private fun fakePorts(): VpnSessionPorts = VpnSessionPorts(
        firewallRunning = { false },
        stopFirewall = {},
        startFirewall = {},
        tunnelRunning = { tunnelOwned },
        activateTunnel = { tunnelOwned = true },
        deactivateTunnel = { tunnelOwned = false }
    )

    private fun awaitTrue(timeoutMs: Long = 5_000L, condition: () -> Boolean): Boolean {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            if (condition()) return true
            Thread.sleep(10)
        }
        return condition()
    }
}
