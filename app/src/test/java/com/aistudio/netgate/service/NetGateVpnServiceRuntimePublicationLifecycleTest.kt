package com.aistudio.netgate.service

import android.app.Service
import android.content.Context
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import com.aistudio.netgate.data.local.FirewallPreferences
import com.aistudio.netgate.service.backup.RecoveryBlockStore
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ServiceController
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowVpnService

/**
 * Focused lifecycle regression tests for Checkpoint 10.5.3.1.
 *
 * These tests use only the existing test seams (gates/observers/entry points) and do not
 * construct a real TUN interface or modify production code.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class NetGateVpnServiceRuntimePublicationLifecycleTest {

    private lateinit var context: Context
    private lateinit var controller: ServiceController<NetGateVpnService>

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        val stateField = NetGateVpnService::class.java
            .getDeclaredField("_runtimeState")
            .apply { isAccessible = true }
        @Suppress("UNCHECKED_CAST")
        (stateField.get(null) as kotlinx.coroutines.flow.MutableStateFlow<VpnRuntimeState>).value = VpnRuntimeState()
        controller = Robolectric.buildService(NetGateVpnService::class.java).create()
        controller.get().tunnelWorkGate = null
        controller.get().publicationAttemptGate = null
        controller.get().stopTeardownGate = null
        controller.get().stopFinalizeGate = null
        controller.get().generationRegistrationAttemptObserver = null
        controller.get().generationRegistrationObserver = null
        RecoveryBlockStore.getInstance(context).clear()
        ShadowVpnService.setPrepareResult(null)
    }

    @After
    fun tearDown() {
        controller.get().tunnelWorkGate = null
        controller.get().publicationAttemptGate = null
        controller.get().stopTeardownGate = null
        controller.get().stopFinalizeGate = null
        controller.get().generationRegistrationAttemptObserver = null
        controller.get().generationRegistrationObserver = null
        RecoveryBlockStore.getInstance(context).clear()
        ShadowVpnService.setPrepareResult(null)
        runCatching { controller.destroy() }
    }

    @Test
    fun successfulRuntimePublicationIsGatedAndPublishedAfterRelease() {
        val service = controller.get()

        val publicationEntered = CompletableDeferred<Unit>()
        val publicationRelease = CompletableDeferred<Unit>()
        service.publicationAttemptGate = { kind ->
            if (kind == NetGateVpnService.PublicationKind.RUNTIME_STATE) {
                publicationEntered.complete(Unit)
                runBlocking { withTimeout(5_000) { publicationRelease.await() } }
            }
        }
        service.tunnelWorkGate = null

        service.onStartCommand(startIntent(), 0, 1)
        awaitRegisteredGeneration(service, 1)

        // Wait until the rebuild reaches the publication gate.
        runBlocking { withTimeout(5_000) { publicationEntered.await() } }

        // While publication is gated, the runtime state must not yet reflect a completed publish.
        assertEquals(
            "runtime state must stay unpublished while the publication gate is held",
            false,
            NetGateVpnService.runtimeState.value.isServiceRunning
        )

        publicationRelease.complete(Unit)

        // After release, the rebuild completes and publishes runtime state.
        runBlocking {
            withTimeout(5_000) {
                while (!NetGateVpnService.runtimeState.value.isServiceRunning) {
                    delay(5)
                }
            }
        }
        assertTrue(
            "runtime state must be published after the publication gate is released",
            NetGateVpnService.runtimeState.value.isServiceRunning
        )
    }

    @Test
    fun teardownFinalizeClearsRuntimeState() {
        val service = controller.get()

        service.onStartCommand(startIntent(), 0, 1)
        awaitRegisteredGeneration(service, 1)

        // Let the startup rebuild publish runtime state before teardown.
        runBlocking {
            withTimeout(5_000) {
                while (!NetGateVpnService.runtimeState.value.isServiceRunning) {
                    delay(5)
                }
            }
        }
        assertTrue(NetGateVpnService.runtimeState.value.isServiceRunning)

        assertTrue(
            "finalizeStopIfCurrent must succeed for the current generation",
            service.finalizeStopIfCurrent(1)
        )

        assertEquals(
            "teardown must reset runtime state to inactive",
            VpnRuntimeState(),
            NetGateVpnService.runtimeState.value
        )
    }

    // Stale-generation non-publication is already covered by
    // NetGateVpnServiceNetworkTransitionTest.oldRebuildCannotPublishAfterNewerGenerationStarts.
    // It is intentionally not duplicated here.

    // Failed replacement after a prior successful tunnel is NOT covered: there is no existing
    // seam to force establishCatchAllWithRetry to return null without consent denial (which
    // stops the service before replacement). This is an explicit remaining coverage limitation.

    private fun startIntent(): Intent =
        Intent(context, NetGateVpnService::class.java).setAction(NetGateVpnService.ACTION_START)

    private fun awaitRegisteredGeneration(service: NetGateVpnService, expected: Int) {
        runBlocking {
            withTimeout(5_000) {
                while (service.currentStartGeneration != expected ||
                    service.pendingStartGenerationRegistrations != 0
                ) {
                    delay(5)
                }
            }
        }
    }
}
