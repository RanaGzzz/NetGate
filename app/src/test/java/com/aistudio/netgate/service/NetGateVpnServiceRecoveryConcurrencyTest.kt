package com.aistudio.netgate.service

import com.aistudio.netgate.service.backup.RecoveryBlockStore
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.shadows.ShadowVpnService
import org.robolectric.annotation.Config
import androidx.test.core.app.ApplicationProvider

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class NetGateVpnServiceRecoveryConcurrencyTest {

    private lateinit var context: android.content.Context
    private lateinit var controller: org.robolectric.android.controller.ServiceController<NetGateVpnService>

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        controller = Robolectric.buildService(NetGateVpnService::class.java).create()
        ShadowVpnService.setPrepareResult(null)
        RecoveryBlockStore.getInstance(context).clear()
        controller.get().tunnelWorkGate = null
    }

    @After
    fun tearDown() {
        controller.get().tunnelWorkGate = null
        RecoveryBlockStore.getInstance(context).clear()
        runCatching { controller.destroy() }
    }

    @Test
    fun `marker published while reload waits prevents rebuild`() {
        val service = controller.get()
        val store = RecoveryBlockStore.getInstance(context)
        store.clear()

        val reached = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        service.tunnelWorkGate = {
            reached.complete(Unit)
            release.await()
        }

        service.onStartCommand(reloadIntent(context), 0, 1)
        runBlocking { reached.await() }

        store.activate()
        release.complete(Unit)

        assertTrue("durable marker must remain active", store.isBlocked())

        val vpnInterfaceField = NetGateVpnService::class.java.getDeclaredField("vpnInterface")
        vpnInterfaceField.isAccessible = true
        org.junit.Assert.assertNull(
            "blocked reload must not establish or replace the TUN",
            vpnInterfaceField.get(service)
        )
    }

    @Test
    fun `acknowledged block remains durable after in-memory clear`() {
        val service = controller.get()
        val store = RecoveryBlockStore.getInstance(context)
        store.activate()

        runBlocking { service.acknowledgeRecoveryBlock() }
        runBlocking { service.clearRecoveryBlockState() }

        assertTrue("durable marker must remain authoritative", store.isBlocked())
    }

    private fun reloadIntent(context: android.content.Context) =
        android.content.Intent(context, NetGateVpnService::class.java).apply {
            action = NetGateVpnService.ACTION_RELOAD_RULES
        }
}