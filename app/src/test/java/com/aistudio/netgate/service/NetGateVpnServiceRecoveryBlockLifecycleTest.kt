package com.aistudio.netgate.service

import android.app.Service
import android.content.Context
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import com.aistudio.netgate.service.backup.RecoveryBlockStore
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class NetGateVpnServiceRecoveryBlockLifecycleTest {

    private lateinit var context: Context
    private lateinit var controller: ServiceController<NetGateVpnService>

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        controller = Robolectric.buildService(NetGateVpnService::class.java).create()
        RecoveryBlockStore.getInstance(context).clear()
    }

    @After
    fun tearDown() {
        RecoveryBlockStore.getInstance(context).clear()
        runCatching { controller.destroy() }
    }

    private fun startIntent() = Intent(context, NetGateVpnService::class.java).apply {
        action = NetGateVpnService.ACTION_START
    }

    private fun reloadIntent() = Intent(context, NetGateVpnService::class.java).apply {
        action = NetGateVpnService.ACTION_RELOAD_RULES
    }

    @Test
    fun `blocked start does not leave service running`() {
        ShadowVpnService.setPrepareResult(null)
        RecoveryBlockStore.getInstance(context).activate()

        val result = controller.get().onStartCommand(startIntent(), 0, 1)

        assertEquals(Service.START_STICKY, result)
        kotlinx.coroutines.runBlocking {
            kotlinx.coroutines.withTimeout(2000) {
                while (!shadowOf(controller.get()).isStoppedBySelf) {
                    kotlinx.coroutines.delay(10)
                }
            }
        }
        assertTrue("a blocked start must stop its own request", shadowOf(controller.get()).isStoppedBySelf)
    }

    @Test
    fun `blocked reload does not stop an existing service`() {
        ShadowVpnService.setPrepareResult(null)
        RecoveryBlockStore.getInstance(context).activate()

        val result = controller.get().onStartCommand(reloadIntent(), 0, 1)

        assertEquals(Service.START_STICKY, result)
        assertFalse("a blocked reload must not stop the service", shadowOf(controller.get()).isStoppedBySelf)
    }

    @Test
    fun `blocked start records a deferred tunnel request`() {
        ShadowVpnService.setPrepareResult(null)
        RecoveryBlockStore.getInstance(context).activate()
        val service = controller.get()

        assertEquals(Service.START_STICKY, service.onStartCommand(startIntent(), 0, 1))
        kotlinx.coroutines.runBlocking {
            kotlinx.coroutines.withTimeout(2000) {
                while (!service.hasDeferredTunnelRequest()) {
                    kotlinx.coroutines.delay(10)
                }
            }
        }
        assertTrue("a blocked start must not be forgotten", service.hasDeferredTunnelRequest())
    }

    @Test
    fun `blocked reload records a deferred tunnel request`() {
        ShadowVpnService.setPrepareResult(null)
        RecoveryBlockStore.getInstance(context).activate()
        val service = controller.get()

        assertEquals(Service.START_STICKY, service.onStartCommand(reloadIntent(), 0, 1))
        kotlinx.coroutines.runBlocking {
            kotlinx.coroutines.withTimeout(2000) {
                while (!service.hasDeferredTunnelRequest()) {
                    kotlinx.coroutines.delay(10)
                }
            }
        }
        assertTrue(service.hasDeferredTunnelRequest())
        assertFalse("a blocked reload must not stop the service", shadowOf(service).isStoppedBySelf)
    }

    @Test
    fun `authorized recovery rebuild serves a deferred request`() {
        ShadowVpnService.setPrepareResult(null)
        RecoveryBlockStore.getInstance(context).activate()
        val service = controller.get()

        service.onStartCommand(reloadIntent(), 0, 1)
        kotlinx.coroutines.runBlocking {
            kotlinx.coroutines.withTimeout(2000) {
                while (!service.hasDeferredTunnelRequest()) {
                    kotlinx.coroutines.delay(10)
                }
            }
        }

        val result = kotlinx.coroutines.runBlocking {
            val authorization = com.aistudio.netgate.service.backup.RecoveryAuthorization.issue()
            service.registerRecoveryAuthorization(authorization)
            service.runAuthorizedRecoveryRebuild(authorization)
        }

        assertTrue(result.isSuccess)
        assertFalse("a successful rebuild serves the deferred request", service.hasDeferredTunnelRequest())
    }

    @Test
    fun `marker remains durable after acknowledgement`() {
        RecoveryBlockStore.getInstance(context).activate()
        val service = controller.get()

        kotlinx.coroutines.runBlocking { service.acknowledgeRecoveryBlock() }

        assertTrue(RecoveryBlockStore.getInstance(context).isBlocked())
    }
}