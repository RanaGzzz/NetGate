package com.aistudio.netgate.service

import com.aistudio.netgate.data.model.VpnGuardConnectionState
import com.wireguard.android.backend.Tunnel
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class VpnGuardWireGuardGenerationTest {
    @Before
    fun setUp() {
        runBlocking { VpnGuardManager.disconnect(RuntimeEnvironment.getApplication()) }
    }

    @After
    fun tearDown() {
        VpnGuardManager.unexpectedDropRecovery = com.aistudio.netgate.service.vpn.TunnelWatchdog::onUnexpectedDrop
        runBlocking { VpnGuardManager.disconnect(RuntimeEnvironment.getApplication()) }
    }

    @Test
    fun `stale WireGuard DOWN is ignored`() {
        val recoveryCalls = AtomicInteger(0)
        VpnGuardManager.unexpectedDropRecovery = { recoveryCalls.incrementAndGet() }
        val current = VpnGuardManager.incrementWireGuardSessionGenerationForTesting()
        VpnGuardManager.handleBackendStateChange(current, Tunnel.State.UP)
        assertEquals(
            VpnGuardConnectionState.CONNECTED,
            VpnGuardManager.runtimeState.value.connectionState
        )

        VpnGuardManager.handleBackendStateChange(current - 1, Tunnel.State.DOWN)

        Thread.sleep(100)
        assertEquals(0, recoveryCalls.get())
        assertEquals(
            VpnGuardConnectionState.CONNECTED,
            VpnGuardManager.runtimeState.value.connectionState
        )
    }

    @Test
    fun `current WireGuard DOWN triggers recovery`() {
        val recoveryCalls = AtomicInteger(0)
        VpnGuardManager.unexpectedDropRecovery = { recoveryCalls.incrementAndGet() }
        val current = VpnGuardManager.incrementWireGuardSessionGenerationForTesting()
        VpnGuardManager.handleBackendStateChange(current, Tunnel.State.UP)

        VpnGuardManager.handleBackendStateChange(current, Tunnel.State.DOWN)

        assertTrue(
            awaitTrue { recoveryCalls.get() == 1 }
        )
        assertEquals(
            VpnGuardConnectionState.DISCONNECTED,
            VpnGuardManager.runtimeState.value.connectionState
        )
    }

    @Test
    fun `intentional teardown does not trigger recovery`() {
        val recoveryCalls = AtomicInteger(0)
        VpnGuardManager.unexpectedDropRecovery = { recoveryCalls.incrementAndGet() }
        val current = VpnGuardManager.incrementWireGuardSessionGenerationForTesting()
        VpnGuardManager.handleBackendStateChange(current, Tunnel.State.UP)

        VpnGuardManager.handleBackendStateChange(current, Tunnel.State.DOWN, intentional = true)

        Thread.sleep(300)
        assertEquals(0, recoveryCalls.get())
        assertEquals(
            VpnGuardConnectionState.DISCONNECTED,
            VpnGuardManager.runtimeState.value.connectionState
        )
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
