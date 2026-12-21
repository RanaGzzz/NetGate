package com.aistudio.netgate.service.vpn

import android.app.Application
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import com.aistudio.netgate.data.local.AdvancedPreferences
import com.aistudio.netgate.service.NetGateVpnService
import com.aistudio.netgate.service.VpnGuardService
import com.aistudio.netgate.service.VpnRuntimeState
import com.aistudio.netgate.service.session.VpnSessionCoordinator
import com.aistudio.netgate.service.session.VpnSessionPorts
import com.aistudio.netgate.service.session.VpnSlotOwner
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.android.controller.ServiceController
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowVpnService

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class TunnelWatchdogRecoveryFlowTest {

    private lateinit var context: Application
    private var tunnelOwned = false
    private var serviceController: ServiceController<NetGateVpnService>? = null

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        resetRuntimeState()
        runBlocking {
            AdvancedPreferences(context).setKillSwitchEnabled(false)
            AdvancedPreferences(context).setAutoReconnectEnabled(false)
        }
        TunnelWatchdog.ensureStarted(context)
        TunnelWatchdog.onIntentionalDisconnect(context)
        runBlocking { VpnSessionCoordinator.instance.disconnectTunnel(fakePorts()) }
        tunnelOwned = false
        TunnelWatchdog.setRecoveryPendingForTesting(false)
    }

    @After
    fun tearDown() {
        TunnelWatchdog.onIntentionalDisconnect(context)
        serviceController?.let { runCatching { it.destroy() } }
        serviceController = null
        runCatching { runBlocking { VpnSessionCoordinator.instance.disconnectTunnel(fakePorts()) } }
        tunnelOwned = false
        resetRuntimeState()
        TunnelWatchdog.setRecoveryPendingForTesting(false)
        ShadowVpnService.setPrepareResult(null)
    }

    @Test
    fun `recovery pending is true while recovery runs and false after failure`() {
        holdTunnelSlot()
        TunnelWatchdog.onUnexpectedDrop(context)

        assertTrue(
            "recovery pending should become true when recovery starts",
            awaitTrue { TunnelWatchdog.recoveryPendingFlow.value && TunnelWatchdog.isRecoveryPending }
        )

        releaseTunnelSlot()

        assertTrue(
            "recovery pending should clear after recovery failure",
            awaitTrue(15_000L) { !TunnelWatchdog.recoveryPendingFlow.value && !TunnelWatchdog.isRecoveryPending }
        )
        assertFalse(NetGateVpnService.runtimeState.value.isServiceRunning)
    }

    @Test
    fun `recovery pending is false after successful completion`() {
        ShadowVpnService.setPrepareResult(null)
        val controller = Robolectric.buildService(NetGateVpnService::class.java).create()
        serviceController = controller
        controller.get().onStartCommand(
            Intent(context, NetGateVpnService::class.java).apply {
                action = NetGateVpnService.ACTION_START
            },
            0,
            1
        )
        assertTrue(
            "firewall service should be running before recovery starts",
            awaitTrue(10_000L) { NetGateVpnService.runtimeState.value.isServiceRunning }
        )

        holdTunnelSlot()
        TunnelWatchdog.onUnexpectedDrop(context)
        assertTrue(
            "recovery pending should become true when recovery starts",
            awaitTrue { TunnelWatchdog.recoveryPendingFlow.value && TunnelWatchdog.isRecoveryPending }
        )

        releaseTunnelSlot()

        assertTrue(
            "recovery pending should clear after successful recovery",
            awaitTrue(15_000L) { !TunnelWatchdog.recoveryPendingFlow.value && !TunnelWatchdog.isRecoveryPending }
        )
        assertTrue(NetGateVpnService.runtimeState.value.isServiceRunning)
    }

    @Test
    fun `intentional disconnect cancels recovery and clears pending state`() {
        holdTunnelSlot()
        TunnelWatchdog.onUnexpectedDrop(context)
        assertTrue(
            "recovery pending should become true when recovery starts",
            awaitTrue { TunnelWatchdog.recoveryPendingFlow.value && TunnelWatchdog.isRecoveryPending }
        )

        TunnelWatchdog.onIntentionalDisconnect(context)
        assertFalse(TunnelWatchdog.recoveryPendingFlow.value)
        assertFalse(TunnelWatchdog.isRecoveryPending)

        // A cancelled recovery job's finally block must not flip the state back later.
        Thread.sleep(200)
        assertFalse(TunnelWatchdog.recoveryPendingFlow.value)
        assertFalse(TunnelWatchdog.isRecoveryPending)
    }

    @Test
    fun `older recovery generation cannot clear newer pending state`() {
        holdTunnelSlot()
        TunnelWatchdog.onUnexpectedDrop(context)
        assertTrue(
            "first recovery should become pending",
            awaitTrue { TunnelWatchdog.recoveryPendingFlow.value && TunnelWatchdog.isRecoveryPending }
        )

        // Supersede the first recovery job while both are blocked on VPN ownership.
        TunnelWatchdog.onUnexpectedDrop(context)
        Thread.sleep(250)
        assertTrue(
            "older recovery job must not clear the newer job's pending state",
            TunnelWatchdog.recoveryPendingFlow.value && TunnelWatchdog.isRecoveryPending
        )

        releaseTunnelSlot()

        assertTrue(
            "newer recovery should clear pending after failure completes",
            awaitTrue(15_000L) { !TunnelWatchdog.recoveryPendingFlow.value && !TunnelWatchdog.isRecoveryPending }
        )
    }

    private fun holdTunnelSlot() {
        tunnelOwned = false
        runBlocking {
            VpnSessionCoordinator.instance.connectTunnel(fakePorts(), permissionGranted = true)
        }
        tunnelOwned = true
        assertTrue(VpnSessionCoordinator.instance.state.value.owner == VpnSlotOwner.TUNNEL)
    }

    @Test
    fun `destroying VpnGuardService does not cancel pending recovery`() {
        holdTunnelSlot()
        TunnelWatchdog.onUnexpectedDrop(context)
        assertTrue(
            "recovery pending should become true when recovery starts",
            awaitTrue { TunnelWatchdog.recoveryPendingFlow.value && TunnelWatchdog.isRecoveryPending }
        )

        val controller = Robolectric.buildService(VpnGuardService::class.java).create()
        controller.destroy()

        releaseTunnelSlot()
        assertTrue(
            "recovery should still complete after VpnGuardService destruction",
            awaitTrue(15_000L) { !TunnelWatchdog.recoveryPendingFlow.value && !TunnelWatchdog.isRecoveryPending }
        )
    }

    private fun releaseTunnelSlot() {
        runBlocking { VpnSessionCoordinator.instance.disconnectTunnel(fakePorts()) }
    }

    private fun fakePorts(): VpnSessionPorts = VpnSessionPorts(
        firewallRunning = { false },
        stopFirewall = {},
        startFirewall = {},
        tunnelRunning = { tunnelOwned },
        activateTunnel = { tunnelOwned = true },
        deactivateTunnel = { tunnelOwned = false }
    )

    private fun resetRuntimeState() {
        val stateField = NetGateVpnService::class.java
            .getDeclaredField("_runtimeState")
            .apply { isAccessible = true }
        @Suppress("UNCHECKED_CAST")
        (stateField.get(null) as MutableStateFlow<VpnRuntimeState>).value = VpnRuntimeState()
    }

    private fun awaitTrue(timeoutMs: Long = 5_000L, condition: () -> Boolean): Boolean {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            if (condition()) return true
            Thread.sleep(10)
        }
        return condition()
    }
}
