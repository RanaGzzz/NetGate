package com.aistudio.netgate.service

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.runBlocking
import kotlin.coroutines.suspendCoroutine
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowVpnService
import androidx.test.core.app.ApplicationProvider
import com.aistudio.netgate.service.backup.RecoveryBlockStore
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import kotlin.coroutines.Continuation

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class NetGateVpnStopGenerationIntegrationTest {

    private lateinit var controller: org.robolectric.android.controller.ServiceController<NetGateVpnService>

    @Before
    fun setUp() {
        controller = Robolectric.buildService(NetGateVpnService::class.java).create()
        ShadowVpnService.setPrepareResult(null)
        RecoveryBlockStore.getInstance(ApplicationProvider.getApplicationContext()).clear()
        Shadows.shadowOf(ApplicationProvider.getApplicationContext<android.content.Context>().getSystemService(android.content.Context.CONNECTIVITY_SERVICE) as android.net.ConnectivityManager)
        val service = controller.get()
        service.tunnelWorkGate = null
        service.publicationAttemptGate = null
        service.stopBeforeTunnelMutexObserver = null
        service.stopTeardownGate = null
        service.stopTeardownObserver = null
        service.stopFinalizeGate = null
    }

    @After
    fun tearDown() {
        val service = controller.get()
        service.tunnelWorkGate = null
        service.publicationAttemptGate = null
        service.stopBeforeTunnelMutexObserver = null
        service.stopTeardownGate = null
        service.stopTeardownObserver = null
        service.stopFinalizeGate = null
        RecoveryBlockStore.getInstance(ApplicationProvider.getApplicationContext()).clear()
        runCatching { controller.destroy() }
    }

    private fun activateGeneration(service: NetGateVpnService, gen: Int) {
        val startField = NetGateVpnService::class.java.getDeclaredField("startGeneration")
        startField.isAccessible = true
        (startField.get(service) as java.util.concurrent.atomic.AtomicInteger).set(gen)
        val currentStartIdField = NetGateVpnService::class.java.getDeclaredField("currentStartId")
        currentStartIdField.isAccessible = true
        (currentStartIdField.get(service) as java.util.concurrent.atomic.AtomicInteger).set(gen)
        val pendingField = NetGateVpnService::class.java.getDeclaredField("pendingGenerationRegistrations")
        pendingField.isAccessible = true
        (pendingField.get(service) as java.util.concurrent.atomic.AtomicInteger).set(0)
        val stoppingStateField = NetGateVpnService::class.java.getDeclaredField("stoppingState")
        stoppingStateField.isAccessible = true
        stoppingStateField.setBoolean(service, false)
        val stoppingGenField = NetGateVpnService::class.java.getDeclaredField("stoppingGeneration")
        stoppingGenField.isAccessible = true
        stoppingGenField.setInt(service, 0)
    }

    private fun setFailedState(service: NetGateVpnService, value: Boolean) {
        val field = NetGateVpnService::class.java.getDeclaredField("shutdownQuiescenceFailed")
        field.isAccessible = true
        (field.get(service) as AtomicBoolean).set(value)
    }

    private fun getFailedState(service: NetGateVpnService): Boolean {
        val field = NetGateVpnService::class.java.getDeclaredField("shutdownQuiescenceFailed")
        field.isAccessible = true
        return (field.get(service) as AtomicBoolean).get()
    }

    private fun callStopFirewall(service: NetGateVpnService, generation: Int, timeoutMs: Long): Boolean {
        val latch = java.util.concurrent.CountDownLatch(1)
        val result = java.util.concurrent.atomic.AtomicReference<kotlin.Result<Unit>?>(null)
        val cont = object : Continuation<Unit> {
            override val context = kotlin.coroutines.EmptyCoroutineContext
            override fun resumeWith(res: kotlin.Result<Unit>) {
                result.set(res)
                latch.countDown()
            }
        }
        val method = NetGateVpnService::class.java.getDeclaredMethod(
            "stopFirewall",
            Int::class.javaPrimitiveType,
            Continuation::class.java
        )
        method.isAccessible = true
        method.invoke(service, generation, cont)
        return latch.await(timeoutMs, java.util.concurrent.TimeUnit.MILLISECONDS)
    }

    @Test
    fun `new generation rebuild resets failed quiescence state`() {
        val service = controller.get()
        activateGeneration(service, 1)

        runBlocking {
            NetGateVpnService.runShutdownQuiescenceOrchestration(
                packetBarrier = { false },
                dnsBarrier = { true },
                proxyBarrier = { true },
                scheduledFlushBarrier = { true },
                onQuiescenceFailed = { _, _, _, _ -> setFailedState(service, true) },
                onQuiescenceSucceeded = { setFailedState(service, false) },
                flush = { Result.success(Unit) }
            )
        }
        assertTrue(getFailedState(service))

        activateGeneration(service, 2)
        val reached = CompletableDeferred<Unit>()
        service.tunnelWorkGate = { reached.complete(Unit) }
        service.recomputeNetworkAndRebuildForTesting()
        runBlocking { withTimeout(5000) { reached.await() } }
        val job = service.activeRebuildJobForTesting()
        if (job != null) {
            runBlocking { withTimeout(5000) { job.join() } }
        }
        assertFalse(getFailedState(service))
    }

    @Test
    fun `duplicate stopFirewall same generation admits exactly one`() {
        val service = controller.get()
        activateGeneration(service, 1)

        val beforeTunnelMutexCalls = AtomicInteger(0)
        val teardownGateCalls = AtomicInteger(0)
        val teardownObserverCalls = AtomicInteger(0)
        val gateReached = CompletableDeferred<Unit>()
        val gateRelease = CompletableDeferred<Unit>()

        service.stopBeforeTunnelMutexObserver = { beforeTunnelMutexCalls.incrementAndGet() }
        service.stopTeardownGate = {
            teardownGateCalls.incrementAndGet()
            gateReached.complete(Unit)
            gateRelease.await()
        }
        service.stopTeardownObserver = { teardownObserverCalls.incrementAndGet() }

        val admittedJob = service.launchStopFirewallForTesting(1)
        runBlocking { withTimeout(5000) { gateReached.await() } }

        val rejectedJob = service.launchStopFirewallForTesting(1)
        runBlocking { withTimeout(5000) { rejectedJob.join() } }

        assertEquals(1, beforeTunnelMutexCalls.get())
        assertEquals(1, teardownGateCalls.get())

        gateRelease.complete(Unit)
        runBlocking { withTimeout(5000) { admittedJob.join() } }

        assertEquals(1, teardownObserverCalls.get())
        assertFalse(getFailedState(service))
    }
}
