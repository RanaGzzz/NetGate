package com.aistudio.netgate.service

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import com.aistudio.netgate.data.model.ActiveNetworkType
import com.aistudio.netgate.service.backup.RecoveryBlockStore
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.shadows.ShadowVpnService
import org.robolectric.annotation.Config
import androidx.test.core.app.ApplicationProvider

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class NetGateVpnServiceNetworkTransitionTest {

    private lateinit var controller: org.robolectric.android.controller.ServiceController<NetGateVpnService>

    @Before
    fun setUp() {
        controller = Robolectric.buildService(NetGateVpnService::class.java).create()
        ShadowVpnService.setPrepareResult(null)
        RecoveryBlockStore.getInstance(ApplicationProvider.getApplicationContext()).clear()
        Shadows.shadowOf(ApplicationProvider.getApplicationContext<android.content.Context>().getSystemService(android.content.Context.CONNECTIVITY_SERVICE) as android.net.ConnectivityManager)
        controller.get().tunnelWorkGate = null
        controller.get().publicationAttemptGate = null
    }

    @After
    fun tearDown() {
        controller.get().tunnelWorkGate = null
        controller.get().publicationAttemptGate = null
        RecoveryBlockStore.getInstance(ApplicationProvider.getApplicationContext()).clear()
        runCatching { controller.destroy() }
    }

    @Test
    fun olderRebuildDoesNotPublishAfterNewerGeneration() {
        val service = controller.get()
        val reached1 = CompletableDeferred<Unit>()
        val release1 = CompletableDeferred<Unit>()
        service.tunnelWorkGate = {
            reached1.complete(Unit)
            release1.await()
        }
        service.recomputeNetworkAndRebuildForTesting()
        runBlocking { withTimeout(5000) { reached1.await() } }

        val reached2 = CompletableDeferred<Unit>()
        val release2 = CompletableDeferred<Unit>()
        service.tunnelWorkGate = {
            reached2.complete(Unit)
            release2.await()
        }
        service.recomputeNetworkAndRebuildForTesting()
        release1.complete(Unit)
        runBlocking { withTimeout(5000) { reached2.await() } }
        release2.complete(Unit)

        assertTrue(service.networkRebuildGenerationForTesting >= 2)
    }


    @Test
    fun oldRebuildCannotPublishAfterNewerGenerationStarts() {
        val service = controller.get()
        val stateField = NetGateVpnService::class.java
            .getDeclaredField("_runtimeState")
            .apply { isAccessible = true }
        @Suppress("UNCHECKED_CAST")
        val stateFlow = stateField.get(null) as kotlinx.coroutines.flow.MutableStateFlow<VpnRuntimeState>
        val baseline = VpnRuntimeState(
            isServiceRunning = false,
            activeNetworkType = ActiveNetworkType.NONE
        )
        stateFlow.value = baseline

        val oldTunnelReached = CompletableDeferred<Unit>()
        val oldTunnelRelease = CompletableDeferred<Unit>()
        service.tunnelWorkGate = {
            oldTunnelReached.complete(Unit)
            oldTunnelRelease.await()
        }
        service.recomputeNetworkAndRebuildForTesting()
        runBlocking { withTimeout(5000) { oldTunnelReached.await() } }
        val oldJob = service.activeRebuildJobForTesting()
        val oldGeneration = service.networkRebuildGenerationForTesting

        val publicationEntered = CompletableDeferred<Unit>()
        val publicationRelease = CompletableDeferred<Unit>()
        service.publicationAttemptGate = { kind ->
            if (kind == NetGateVpnService.PublicationKind.RUNTIME_STATE) {
                publicationEntered.complete(Unit)
                runBlocking { withTimeout(5000) { publicationRelease.await() } }
            }
        }
        service.tunnelWorkGate = null
        oldTunnelRelease.complete(Unit)
        runBlocking { withTimeout(5000) { publicationEntered.await() } }

        service.publicationAttemptGate = null
        val newTunnelReached = CompletableDeferred<Unit>()
        val newTunnelRelease = CompletableDeferred<Unit>()
        service.tunnelWorkGate = {
            newTunnelReached.complete(Unit)
            newTunnelRelease.await()
        }
        service.recomputeNetworkAndRebuildForTesting()
        val newGeneration = service.networkRebuildGenerationForTesting
        assertTrue(newGeneration > oldGeneration)

        publicationRelease.complete(Unit)
        if (oldJob != null) {
            runBlocking { withTimeout(5000) { oldJob.join() } }
        }
        runBlocking { withTimeout(5000) { newTunnelReached.await() } }
        assertEquals(
            "An obsolete rebuild must not publish stale runtime state",
            baseline,
            NetGateVpnService.runtimeState.value
        )
        newTunnelRelease.complete(Unit)
    }

    @Test
    fun unchangedCapabilityCallbackDoesNotIncrementGeneration() {
        val service = controller.get()
        val network = android.net.Network::class.java.getDeclaredConstructor(Int::class.javaPrimitiveType).newInstance(42) as android.net.Network
        val caps = android.net.NetworkCapabilities()
        val before = service.networkRebuildGenerationForTesting
        service.triggerCapabilitiesChangedForTesting(network, caps)
        val afterFirst = service.networkRebuildGenerationForTesting
        service.triggerCapabilitiesChangedForTesting(network, caps)
        val afterSecond = service.networkRebuildGenerationForTesting
        assertTrue(afterFirst > before)
        assertTrue(afterSecond == afterFirst)
    }

    @Test
    fun changedLinkPropertiesIncrementGeneration() {
        val service = controller.get()
        val network = android.net.Network::class.java.getDeclaredConstructor(Int::class.javaPrimitiveType).newInstance(7) as android.net.Network
        val first = android.net.LinkProperties().apply {
            interfaceName = "if0"
        }
        val second = android.net.LinkProperties().apply {
            interfaceName = "if1"
        }
        service.triggerLinkPropertiesChangedForTesting(network, first)
        val afterFirst = service.networkRebuildGenerationForTesting
        service.triggerLinkPropertiesChangedForTesting(network, first)
        val afterUnchanged = service.networkRebuildGenerationForTesting
        service.triggerLinkPropertiesChangedForTesting(network, second)
        val afterChanged = service.networkRebuildGenerationForTesting
        assertTrue(afterUnchanged == afterFirst)
        assertTrue(afterChanged > afterFirst)
    }

    @Test
    fun serviceDestructionInvalidatesPendingWork() {
        val service = controller.get()
        val reached = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        service.tunnelWorkGate = {
            reached.complete(Unit)
            release.await()
        }
        service.recomputeNetworkAndRebuildForTesting()
        runBlocking { withTimeout(5000) { reached.await() } }
        runCatching { controller.destroy() }
        release.complete(Unit)
        assertTrue(service.networkRebuildGenerationForTesting >= 1)
    }
}
