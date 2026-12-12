package com.aistudio.netgate.service

import com.aistudio.netgate.service.backup.RecoveryAuthorization
import com.aistudio.netgate.service.backup.RecoveryBlockStore
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import androidx.test.core.app.ApplicationProvider

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class NetGateVpnServiceRecoveryAuthorizationTest {

    private lateinit var context: android.content.Context
    private lateinit var controller: org.robolectric.android.controller.ServiceController<NetGateVpnService>

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        controller = Robolectric.buildService(NetGateVpnService::class.java).create()
        RecoveryBlockStore.getInstance(context).clear()
        RecoveryBlockStore.getInstance(context).activate()
    }

    @After
    fun tearDown() {
        RecoveryBlockStore.getInstance(context).clear()
        runCatching { controller.destroy() }
    }

    @Test
    fun `unknown authorization is rejected`() {
        val service = controller.get()
        val result = kotlinx.coroutines.runBlocking {
            service.runAuthorizedRecoveryRebuild(RecoveryAuthorization.issue())
        }
        assertTrue(result.isFailure)
    }

    @Test
    fun `expired authorization is rejected`() {
        val service = controller.get()
        val expired = RecoveryAuthorization.issue(ttlMillis = -1_000L)
        val result = kotlinx.coroutines.runBlocking {
            service.runAuthorizedRecoveryRebuild(expired)
        }
        assertTrue(result.isFailure)
    }

    private fun setStopping(service: NetGateVpnService, value: Boolean) {
        val field = NetGateVpnService::class.java.getDeclaredField("stoppingState")
        field.isAccessible = true
        field.setBoolean(service, value)
    }

    @Test
    fun `stopping rejection does not permanently block later request`() {
        val service = controller.get()
        setStopping(service, true)
        val first = RecoveryAuthorization.issue()
        kotlinx.coroutines.runBlocking { service.registerRecoveryAuthorization(first) }
        val firstResult = kotlinx.coroutines.runBlocking { service.runAuthorizedRecoveryRebuild(first) }
        assertTrue(firstResult.isFailure)
        setStopping(service, false)
        val second = RecoveryAuthorization.issue()
        val registration = runCatching { kotlinx.coroutines.runBlocking { service.registerRecoveryAuthorization(second) } }
        assertTrue(registration.isSuccess)
    }

    @Test
    fun `stale generation rejection does not permanently block later request`() {
        val service = controller.get()
        val generationField = NetGateVpnService::class.java.getDeclaredField("startGeneration")
        generationField.isAccessible = true
        (generationField.get(service) as java.util.concurrent.atomic.AtomicInteger).set(1)
        val first = RecoveryAuthorization.issue()
        kotlinx.coroutines.runBlocking { service.registerRecoveryAuthorization(first) }
        val firstResult = kotlinx.coroutines.runBlocking { service.runAuthorizedRecoveryRebuild(first, expectedGeneration = 0) }
        assertTrue(firstResult.isFailure)
        val second = RecoveryAuthorization.issue()
        val registration = runCatching { kotlinx.coroutines.runBlocking { service.registerRecoveryAuthorization(second) } }
        assertTrue(registration.isSuccess)
    }

    @Test
    fun `expired authorization does not permanently block later request`() {
        val service = controller.get()
        val first = RecoveryAuthorization.issue(ttlMillis = -1_000L)
        kotlinx.coroutines.runBlocking { service.registerRecoveryAuthorization(first) }
        val firstResult = kotlinx.coroutines.runBlocking { service.runAuthorizedRecoveryRebuild(first) }
        assertTrue(firstResult.isFailure)
        val second = RecoveryAuthorization.issue()
        val registration = runCatching { kotlinx.coroutines.runBlocking { service.registerRecoveryAuthorization(second) } }
        assertTrue(registration.isSuccess)
    }

    @Test
    fun `cleanup for older request cannot remove newer authorization`() {
        val service = controller.get()
        val newer = RecoveryAuthorization.issue()
        kotlinx.coroutines.runBlocking { service.registerRecoveryAuthorization(newer) }
        val older = RecoveryAuthorization.issue(ttlMillis = -1_000L)
        kotlinx.coroutines.runBlocking { service.clearPendingRecoveryAuthorization(older) }
        val another = RecoveryAuthorization.issue()
        val registration = runCatching { kotlinx.coroutines.runBlocking { service.registerRecoveryAuthorization(another) } }
        assertTrue(registration.isFailure)
        kotlinx.coroutines.runBlocking { service.clearPendingRecoveryAuthorization(newer) }
    }

    @Test
    fun `consumed authorization cannot be replayed`() {
        val service = controller.get()
        val authorization = RecoveryAuthorization.issue()
        kotlinx.coroutines.runBlocking { service.registerRecoveryAuthorization(authorization) }
        val result = kotlinx.coroutines.runBlocking { service.runAuthorizedRecoveryRebuild(authorization) }
        val replay = runCatching { kotlinx.coroutines.runBlocking { service.registerRecoveryAuthorization(authorization) } }
        assertTrue(replay.isFailure)
    }

    @Test
    fun `rejection preserves durable recovery marker`() {
        val service = controller.get()
        setStopping(service, true)
        val authorization = RecoveryAuthorization.issue()
        kotlinx.coroutines.runBlocking { service.registerRecoveryAuthorization(authorization) }
        val result = kotlinx.coroutines.runBlocking { service.runAuthorizedRecoveryRebuild(authorization) }
        assertTrue(result.isFailure)
        assertTrue(RecoveryBlockStore.getInstance(context).isBlocked())
    }

    @Test
    fun `successful recovery reports success`() {
        val service = controller.get()
        val authorization = RecoveryAuthorization.issue()
        kotlinx.coroutines.runBlocking { service.registerRecoveryAuthorization(authorization) }
        val result = kotlinx.coroutines.runBlocking { service.runAuthorizedRecoveryRebuild(authorization) }
        assertTrue(result.isSuccess)
    }

    @Test
    fun `second successful recovery uses a fresh request`() {
        val service = controller.get()
        val first = RecoveryAuthorization.issue()
        kotlinx.coroutines.runBlocking { service.registerRecoveryAuthorization(first) }
        val firstResult = kotlinx.coroutines.runBlocking { service.runAuthorizedRecoveryRebuild(first) }
        assertTrue(firstResult.isSuccess)

        val replay = runCatching { kotlinx.coroutines.runBlocking { service.registerRecoveryAuthorization(first) } }
        assertTrue(replay.isFailure)

        val second = RecoveryAuthorization.issue()
        val registration = runCatching { kotlinx.coroutines.runBlocking { service.registerRecoveryAuthorization(second) } }
        assertTrue(registration.isSuccess)
        val secondResult = kotlinx.coroutines.runBlocking { service.runAuthorizedRecoveryRebuild(second) }
        assertTrue(secondResult.isSuccess)
    }

    @Test
    fun `overlapping registration is rejected while first is pending`() {
        val service = controller.get()
        val first = RecoveryAuthorization.issue()
        kotlinx.coroutines.runBlocking { service.registerRecoveryAuthorization(first) }

        val second = RecoveryAuthorization.issue()
        val registration = runCatching { kotlinx.coroutines.runBlocking { service.registerRecoveryAuthorization(second) } }
        assertTrue(registration.isFailure)
    }

    @Test
    fun `bridge duplicate completion is ignored`() {
        val authorization = RecoveryAuthorization.issue()
        val deferred = kotlinx.coroutines.CompletableDeferred<kotlin.Result<Unit>>()
        RecoveryServiceBridge.register(authorization, deferred)
        RecoveryServiceBridge.complete(authorization.requestId, kotlin.Result.success(Unit))
        RecoveryServiceBridge.complete(authorization.requestId, kotlin.Result.success(Unit))
        val result = kotlinx.coroutines.runBlocking { deferred.await() }
        assertTrue(result.isSuccess)
        org.junit.Assert.assertNull(RecoveryServiceBridge.lookup(authorization.requestId))
        RecoveryServiceBridge.remove(authorization.requestId)
    }
}