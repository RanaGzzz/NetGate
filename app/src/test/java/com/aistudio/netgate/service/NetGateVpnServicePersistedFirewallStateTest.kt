package com.aistudio.netgate.service

import android.app.Service
import android.content.Context
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import com.aistudio.netgate.data.local.FirewallPreferences
import com.aistudio.netgate.service.backup.RecoveryBlockStore
import java.io.IOException
import com.aistudio.netgate.service.VpnRuntimeState
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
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
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ServiceController
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowVpnService

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class NetGateVpnServicePersistedFirewallStateTest {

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
    }

    @After
    fun tearDown() {
        runCatching { controller.destroy() }
        ShadowVpnService.setPrepareResult(null)
    }

    private fun persistedEnabled(): Boolean = runBlocking {
        FirewallPreferences(context).preferencesFlow.first().isFirewallEnabled
    }

    private fun setPersisted(enabled: Boolean) {
        runBlocking { FirewallPreferences(context).setFirewallEnabled(enabled) }
    }

    private fun awaitPersisted(expected: Boolean, timeoutMs: Long = 5_000L): Boolean {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            if (persistedEnabled() == expected) return true
            Thread.sleep(10)
        }
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        return persistedEnabled() == expected
    }

    private fun awaitStopped(timeoutMs: Long = 5_000L): Boolean {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (!shadowOf(controller.get()).isStoppedBySelf && System.currentTimeMillis() < deadline) {
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            Thread.sleep(10)
        }
        return shadowOf(controller.get()).isStoppedBySelf
    }

    private fun startIntent(): Intent =
        Intent(context, NetGateVpnService::class.java).setAction(NetGateVpnService.ACTION_START)

    private fun stopIntent(): Intent =
        Intent(context, NetGateVpnService::class.java).setAction(NetGateVpnService.ACTION_STOP)

    @Test
    fun `a start refused for missing consent does not persist enabled`() {
        setPersisted(true)
        ShadowVpnService.setPrepareResult(Intent("android.net.VpnService.PREPARE"))

        val result = controller.get().onStartCommand(startIntent(), 0, 1)

        assertEquals(Service.START_NOT_STICKY, result)
        assertTrue(awaitStopped())
        assertFalse(
            "a refused start must not leave persisted state claiming enabled",
            persistedEnabled()
        )
    }

    @Test
    fun `a successful start persists enabled`() {
        setPersisted(false)
        ShadowVpnService.setPrepareResult(null)

        val result = controller.get().onStartCommand(startIntent(), 0, 1)

        assertEquals(Service.START_STICKY, result)
        assertTrue(awaitPersisted(true))
    }

    @Test
    fun `a successful stop persists disabled`() {
        setPersisted(false)
        ShadowVpnService.setPrepareResult(null)
        controller.get().onStartCommand(startIntent(), 0, 1)
        assertTrue(awaitPersisted(true))

        controller.get().onStartCommand(stopIntent(), 0, 2)
        assertTrue(awaitStopped())
        assertTrue(awaitPersisted(false))
    }

    @Test
    fun `a refused start from a disabled baseline stays disabled`() {
        setPersisted(false)
        ShadowVpnService.setPrepareResult(Intent("android.net.VpnService.PREPARE"))

        controller.get().onStartCommand(startIntent(), 0, 1)
        assertTrue(awaitStopped())
        assertFalse(persistedEnabled())
    }

    @Test
    fun `a deferred start during a recovery block does not persist enabled`() {
        val store = RecoveryBlockStore.getInstance(context)
        store.activate()
        try {
            setPersisted(false)
            ShadowVpnService.setPrepareResult(null)

            val result = controller.get().onStartCommand(startIntent(), 0, 1)

            assertEquals(Service.START_STICKY, result)
            assertTrue(awaitStopped())
            assertFalse(persistedEnabled())
        } finally {
            store.clear()
        }
    }

    @Test
    fun `a superseded stop does not persist disabled`() {
        ShadowVpnService.setPrepareResult(null)
        val service = controller.get()
        val preferences = FirewallPreferences(context)
        runBlocking { preferences.setFirewallEnabled(true) }

        val firstStartRegistered = CompletableDeferred<Unit>()
        val firstStartCommitted = CompletableDeferred<Unit>()
        val stopWritePaused = CompletableDeferred<Unit>()
        val releaseStopWrite = CompletableDeferred<Unit>()
        val stopWriteResult = CompletableDeferred<Boolean>()
        val newerStartRegistered = CompletableDeferred<Unit>()
        val newerStartCommitted = CompletableDeferred<Unit>()

        service.generationRegistrationObserver = { generation ->
            when (generation) {
                1 -> firstStartRegistered.complete(Unit)
                3 -> newerStartRegistered.complete(Unit)
            }
        }
        service.firewallPersistenceAttemptGate = { generation, enabled ->
            if (generation == 2 && !enabled) {
                stopWritePaused.complete(Unit)
                releaseStopWrite.await()
            }
        }
        service.firewallPersistenceObserver = { generation, enabled, committed ->
            when {
                generation == 1 && enabled && committed -> firstStartCommitted.complete(Unit)
                generation == 2 && !enabled -> stopWriteResult.complete(committed)
                generation == 3 && enabled && committed -> newerStartCommitted.complete(Unit)
            }
        }

        service.onStartCommand(startIntent(), 0, 1)
        runBlocking { withTimeout(5_000) { firstStartRegistered.await() } }
        runBlocking { withTimeout(5_000) { firstStartCommitted.await() } }

        service.onStartCommand(stopIntent(), 0, 2)
        runBlocking { withTimeout(5_000) { stopWritePaused.await() } }

        service.onStartCommand(startIntent(), 0, 3)
        runBlocking { withTimeout(5_000) { newerStartRegistered.await() } }
        releaseStopWrite.complete(Unit)

        val stopCommitted = runBlocking { withTimeout(5_000) { stopWriteResult.await() } }
        assertFalse("the older stop generation must not commit", stopCommitted)
        runBlocking { withTimeout(5_000) { newerStartCommitted.await() } }

        assertTrue("persisted state must remain enabled", persistedEnabled())
    }

    @Test
    fun `an accepted start with a blocked tunnel does not persist enabled`() {
        val store = RecoveryBlockStore.getInstance(context)
        store.activate()
        try {
            setPersisted(false)
            ShadowVpnService.setPrepareResult(null)

            val result = controller.get().onStartCommand(startIntent(), 0, 1)

            assertEquals(Service.START_STICKY, result)
            assertTrue(awaitStopped())
            assertFalse(persistedEnabled())
            assertFalse(NetGateVpnService.runtimeState.value.isServiceRunning)
        } finally {
            store.clear()
        }
    }

    @Test
    fun `a stop refused by a newer generation does not persist disabled`() {
        ShadowVpnService.setPrepareResult(null)
        val service = controller.get()
        setPersisted(true)

        service.onStartCommand(startIntent(), 0, 1)
        assertFalse(service.finalizeStopIfCurrent(0))
        assertTrue(persistedEnabled())
    }

    @Test
    fun `a failed stop persistence write keeps enabled state`() {
        ShadowVpnService.setPrepareResult(null)
        val service = controller.get()
        setPersisted(true)
        service.firewallPersistenceCommitGate = { generation, enabled ->
            if (!enabled) throw IOException("forced stop persistence failure")
        }

        runCatching { service.onStartCommand(stopIntent(), 0, 1) }

        assertTrue(persistedEnabled())
    }
}