package com.aistudio.netgate.service

import android.content.Context
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import com.aistudio.netgate.service.session.VpnSessionCoordinator
import com.aistudio.netgate.data.model.VpnGuardRoutingMode
import com.aistudio.netgate.service.VpnGuardManager
import com.aistudio.netgate.service.WireGuardConfigHelper
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowVpnService

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class VpnGuardFirewallRestoreRegressionTest {

    @Test
    fun `failed connection restores the firewall`() = runBlocking {
        ShadowVpnService.setPrepareResult(null)
        val context = ApplicationProvider.getApplicationContext<Context>()
        val controller = Robolectric.buildService(NetGateVpnService::class.java).create()
        controller.get().onStartCommand(
            Intent(context, NetGateVpnService::class.java).apply { action = NetGateVpnService.ACTION_START },
            0, 1
        )
        var i = 0
        while (i < 100 && !NetGateVpnService.runtimeState.value.isServiceRunning) {
            delay(50); i++
        }
        assertTrue(NetGateVpnService.runtimeState.value.isServiceRunning)

        val (conf, _) = WireGuardConfigHelper.generateTemplateConfig("162.159.192.1:2408")
        val profile = WireGuardConfigHelper.parseToProfile(conf, "FW Restore Test").getOrThrow()

        val result = VpnGuardManager.connect(context, profile)
        println("CONNECT_RESULT=" + result.isSuccess)
        i = 0
        while (i < 100 && !NetGateVpnService.runtimeState.value.isServiceRunning) {
            delay(50); i++
        }
        assertTrue(
            "firewall must be running after a failed connection",
            NetGateVpnService.runtimeState.value.isServiceRunning
        )

        // Cleanup
        runCatching { VpnGuardManager.disconnect(context) }
        controller.destroy()
        ShadowVpnService.setPrepareResult(null)
    }

    @Test
    fun `successful connection then disconnect restores the firewall`() = runBlocking {
        ShadowVpnService.setPrepareResult(null)
        val context = ApplicationProvider.getApplicationContext<Context>()
        val controller = Robolectric.buildService(NetGateVpnService::class.java).create()
        controller.get().onStartCommand(
            Intent(context, NetGateVpnService::class.java).apply { action = NetGateVpnService.ACTION_START },
            0, 1
        )
        var i = 0
        while (i < 100 && !NetGateVpnService.runtimeState.value.isServiceRunning) {
            delay(50); i++
        }
        assertTrue(NetGateVpnService.runtimeState.value.isServiceRunning)

        // Mirror the firewall stop that a real successful VPN connection performs.
        NetGateVpnService.stop(context)
        i = 0
        while (i < 100 && NetGateVpnService.runtimeState.value.isServiceRunning) {
            delay(50); i++
        }

        // Simulate a VPN tunnel that successfully took the slot while the firewall was running.
        var firewallRunning = false
        var tunnelOwned = false
        val fakePorts = com.aistudio.netgate.service.session.VpnSessionPorts(
            firewallRunning = { firewallRunning },
            stopFirewall = { firewallRunning = false },
            startFirewall = { firewallRunning = true },
            tunnelRunning = { tunnelOwned },
            activateTunnel = { tunnelOwned = true },
            deactivateTunnel = { tunnelOwned = false }
        )
        firewallRunning = true
        val connectResult = VpnSessionCoordinator.instance.connectTunnel(fakePorts, permissionGranted = true)
        firewallRunning = false
        assertTrue(connectResult is com.aistudio.netgate.service.session.VpnTransitionResult.Success)
        assertTrue(VpnSessionCoordinator.instance.state.value.firewallRestorePending)

        // Mirror the manager's tunnel-up flag so its real ports can tear the tunnel down.
        VpnGuardManager.handleBackendStateChange(
            com.wireguard.android.backend.Tunnel.State.UP
        )

        val result = VpnGuardManager.disconnect(context)
        assertTrue(result.isSuccess)

        i = 0
        while (i < 200 && !NetGateVpnService.runtimeState.value.isServiceRunning) {
            delay(50); i++
        }
        assertTrue(
            "firewall must be running after a normal disconnect",
            NetGateVpnService.runtimeState.value.isServiceRunning
        )

        // Cleanup
        runCatching { VpnGuardManager.disconnect(context) }
        runCatching { VpnSessionCoordinator.instance.disconnectTunnel(fakePorts) }
        controller.destroy()
        ShadowVpnService.setPrepareResult(null)
    }
}