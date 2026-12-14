package com.aistudio.netgate.service

import com.aistudio.netgate.data.model.VpnGuardConnectionState
import com.aistudio.netgate.service.session.VpnSessionCoordinator
import com.aistudio.netgate.service.session.VpnSessionPorts
import com.aistudio.netgate.service.vpn.TunnelWatchdog
import java.util.concurrent.atomic.AtomicInteger
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowVpnService
import kotlinx.coroutines.runBlocking

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class VpnGuardOpenVpnSessionIdentityTest {

    private fun awaitTrue(timeoutMs: Long = 5_000L, condition: () -> Boolean): Boolean {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            if (condition()) return true
            Thread.sleep(10)
        }
        return condition()
    }

    private val sampleOvpn = """
        client
        dev tun
        proto tcp
        remote vpn.example.org 443
        auth-user-pass
        dhcp-option DNS 1.1.1.1
        tun-mtu 1420
        <ca>
        -----BEGIN CERTIFICATE-----
        TEST
        -----END CERTIFICATE-----
        </ca>
    """.trimIndent()

    @Before
    fun setUp() {
        runBlocking { VpnGuardManager.disconnect(RuntimeEnvironment.getApplication()) }
    }

    @After
    fun tearDown() {
        ShadowVpnService.setPrepareResult(null)
        runBlocking { VpnGuardManager.disconnect(RuntimeEnvironment.getApplication(), restoreFirewallIfPaused = false) }
    }

    @Test
    fun `connect with OpenVPN profile increments session generation`() = runBlocking {
        ShadowVpnService.setPrepareResult(null)
        val context = RuntimeEnvironment.getApplication()
        val profile = OpenVpnConfigHelper.parseToProfile(
            rawConfig = sampleOvpn,
            nameHint = "Identity Test",
            username = "alice",
            password = "secret"
        ).getOrThrow()

        val before = VpnGuardManager.openVpnSessionGenerationForTesting()
        VpnGuardManager.connect(context, profile)
        val after = VpnGuardManager.openVpnSessionGenerationForTesting()

        assertTrue("generation should increment on connect", after > before)
    }

    @Test
    fun `failed OpenVPN connect leaves runtime state in ERROR not CONNECTED`() = runBlocking {
        ShadowVpnService.setPrepareResult(null)
        val context = RuntimeEnvironment.getApplication()
        val profile = OpenVpnConfigHelper.parseToProfile(
            rawConfig = sampleOvpn,
            nameHint = "Fail Test",
            username = "alice",
            password = "secret"
        ).getOrThrow()

        val result = VpnGuardManager.connect(context, profile)
        assertTrue(result.isFailure)
        assertEquals(
            VpnGuardConnectionState.ERROR,
            VpnGuardManager.runtimeState.value.connectionState
        )
    }

    @Test
    fun `stale generation is no longer current after reconnect`() = runBlocking {
        ShadowVpnService.setPrepareResult(null)
        val context = RuntimeEnvironment.getApplication()
        val profile = OpenVpnConfigHelper.parseToProfile(
            rawConfig = sampleOvpn,
            nameHint = "Stale Gen Test",
            username = "alice",
            password = "secret"
        ).getOrThrow()

        VpnGuardManager.connect(context, profile)
        val staleGen = VpnGuardManager.openVpnSessionGenerationForTesting()
        assertTrue(VpnGuardManager.isOpenVpnSessionGenerationCurrentForTesting(staleGen))

        VpnGuardManager.connect(context, profile)
        assertFalse(
            "stale generation should no longer be current",
            VpnGuardManager.isOpenVpnSessionGenerationCurrentForTesting(staleGen)
        )
    }

    @Test
    fun `stale onDisconnected does not change state or trigger recovery`() = runBlocking {
        val recoveryCalls = AtomicInteger(0)
        VpnGuardManager.unexpectedDropRecovery = { recoveryCalls.incrementAndGet() }
        ShadowVpnService.setPrepareResult(null)
        val context = RuntimeEnvironment.getApplication()
        val profile = OpenVpnConfigHelper.parseToProfile(
            rawConfig = sampleOvpn,
            nameHint = "Stale Callback Test",
            username = "alice",
            password = "secret"
        ).getOrThrow()

        // Connect to increment generation to 1.
        VpnGuardManager.connect(context, profile)
        val staleGen = 0L // generation before any connect

        // Simulate a stale callback with a generation that is no longer current.
        val stateBefore = VpnGuardManager.runtimeState.value.connectionState
        VpnGuardManager.handleOpenVpnDisconnected(staleGen, "stale disconnect")

        // State should remain unchanged (stale callback ignored).
        assertEquals(stateBefore, VpnGuardManager.runtimeState.value.connectionState)
        // Recovery should not be triggered.
        assertEquals(0, recoveryCalls.get())
    }

    @Test
    fun `active onDisconnected performs disconnect handling`() = runBlocking {
        val recoveryCalls = AtomicInteger(0)
        VpnGuardManager.unexpectedDropRecovery = { recoveryCalls.incrementAndGet() }
        ShadowVpnService.setPrepareResult(null)
        val context = RuntimeEnvironment.getApplication()
        val profile = OpenVpnConfigHelper.parseToProfile(
            rawConfig = sampleOvpn,
            nameHint = "Active Callback Test",
            username = "alice",
            password = "secret"
        ).getOrThrow()

        // Connect to increment generation to 1.
        VpnGuardManager.connect(context, profile)
        val currentGen = VpnGuardManager.openVpnSessionGenerationForTesting()

        // Invoke with current generation — should proceed.
        VpnGuardManager.handleOpenVpnDisconnected(currentGen, "active disconnect")

        // Wait for async state update.
        assertTrue(
            awaitTrue {
                VpnGuardManager.runtimeState.value.connectionState == VpnGuardConnectionState.DISCONNECTED
            }
        )
        // Recovery should be triggered.
        assertTrue(recoveryCalls.get() >= 1)
    }

    @Test
    fun `stale callback does not corrupt profile identity`() = runBlocking {
        val recoveryCalls = AtomicInteger(0)
        VpnGuardManager.unexpectedDropRecovery = { recoveryCalls.incrementAndGet() }
        ShadowVpnService.setPrepareResult(null)
        val context = RuntimeEnvironment.getApplication()
        val profile = OpenVpnConfigHelper.parseToProfile(
            rawConfig = sampleOvpn,
            nameHint = "Identity Preserve Test",
            username = "alice",
            password = "secret"
        ).getOrThrow()

        VpnGuardManager.connect(context, profile)
        val activeProfileBefore = VpnGuardManager.runtimeState.value.activeProfileId
        val staleGen = VpnGuardManager.openVpnSessionGenerationForTesting() - 1

        VpnGuardManager.handleOpenVpnDisconnected(staleGen, "stale")

        // Profile identity should be preserved.
        assertEquals(activeProfileBefore, VpnGuardManager.runtimeState.value.activeProfileId)
        assertEquals(0, recoveryCalls.get())
    }

    @Test
    fun `multiple failed connects increment generation without crashing`() = runBlocking {
        ShadowVpnService.setPrepareResult(null)
        val context = RuntimeEnvironment.getApplication()
        val profile = OpenVpnConfigHelper.parseToProfile(
            rawConfig = sampleOvpn,
            nameHint = "Retry Test",
            username = "alice",
            password = "secret"
        ).getOrThrow()

        val gen0 = VpnGuardManager.openVpnSessionGenerationForTesting()
        VpnGuardManager.connect(context, profile)
        val gen1 = VpnGuardManager.openVpnSessionGenerationForTesting()
        VpnGuardManager.connect(context, profile)
        val gen2 = VpnGuardManager.openVpnSessionGenerationForTesting()

        assertTrue(gen1 > gen0)
        assertTrue(gen2 > gen1)
        // State should be ERROR (connect fails in test env), not crashed.
        assertEquals(
            VpnGuardConnectionState.ERROR,
            VpnGuardManager.runtimeState.value.connectionState
        )
    }

    @Test
    fun `second connect increments generation again`() = runBlocking {
        ShadowVpnService.setPrepareResult(null)
        val context = RuntimeEnvironment.getApplication()
        val profile = OpenVpnConfigHelper.parseToProfile(
            rawConfig = sampleOvpn,
            nameHint = "Gen2 Test",
            username = "alice",
            password = "secret"
        ).getOrThrow()

        VpnGuardManager.connect(context, profile)
        val gen1 = VpnGuardManager.openVpnSessionGenerationForTesting()
        VpnGuardManager.connect(context, profile)
        val gen2 = VpnGuardManager.openVpnSessionGenerationForTesting()

        assertTrue("second connect should increment generation", gen2 > gen1)
    }


}
