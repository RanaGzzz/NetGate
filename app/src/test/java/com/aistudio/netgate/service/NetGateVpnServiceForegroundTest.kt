package com.aistudio.netgate.service

import android.app.Service
import android.content.Context
import android.content.Intent
import com.aistudio.netgate.data.local.FirewallPreferences
import com.aistudio.netgate.service.backup.RecoveryBlockStore
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import java.util.concurrent.CopyOnWriteArrayList
import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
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
 * Foreground-service startup contract for [NetGateVpnService].
 *
 * Android kills the process with `RemoteServiceException$ForegroundServiceDidNotStartInTimeException`
 * when a `startForegroundService()` request is not answered by `startForeground()` quickly. These
 * tests pin down that every delivery of a start command promotes the service *before* the consent
 * check, VPN slot claim and tunnel work, and that a teardown superseded by a newer start can no
 * longer demote or stop the service.
 *
 * Robolectric coverage only: it proves which calls this code makes and in what order, not that the
 * platform accepts them. The device check is documented separately.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class NetGateVpnServiceForegroundTest {

    private lateinit var context: Context
    private lateinit var controller: ServiceController<NetGateVpnService>

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        controller = Robolectric.buildService(NetGateVpnService::class.java).create()
        controller.get().stopTeardownGate = null
        controller.get().stopFinalizeGate = null
        controller.get().stopBeforeTunnelMutexObserver = null
        controller.get().stopTeardownObserver = null
        controller.get().firewallPersistenceAttemptGate = null
        controller.get().firewallPersistenceCommitGate = null
        controller.get().firewallPersistenceObserver = null
        controller.get().generationRegistrationAttemptObserver = null
        controller.get().generationRegistrationObserver = null
        RecoveryBlockStore.getInstance(context).clear()
    }

    @After
    fun tearDown() {
        controller.get().stopTeardownGate = null
        controller.get().stopFinalizeGate = null
        controller.get().stopBeforeTunnelMutexObserver = null
        controller.get().stopTeardownObserver = null
        controller.get().firewallPersistenceAttemptGate = null
        controller.get().firewallPersistenceCommitGate = null
        controller.get().firewallPersistenceObserver = null
        controller.get().generationRegistrationAttemptObserver = null
        controller.get().generationRegistrationObserver = null
        RecoveryBlockStore.getInstance(context).clear()
        runCatching { controller.destroy() }
    }

    @Test
    fun `normal start promotes the service to foreground`() {
        ShadowVpnService.setPrepareResult(null)

        val result = controller.get().onStartCommand(startIntent(), 0, 1)

        assertEquals(Service.START_STICKY, result)
        assertNotNull(
            "a consented start must be a foreground service before tunnel setup begins",
            shadowOf(controller.get()).lastForegroundNotification
        )
    }

    @Test
    fun `start without VPN consent still promotes before aborting`() {
        ShadowVpnService.setPrepareResult(Intent("android.net.VpnService.PREPARE"))

        val result = controller.get().onStartCommand(startIntent(), 0, 1)

        assertEquals(Service.START_NOT_STICKY, result)
        assertTrue("the aborted start must still clean the service up", awaitStopped())
        // Assert on the id, not the notification: the teardown removes the notification with
        // STOP_FOREGROUND_REMOVE as soon as it runs, and Robolectric clears the notification object
        // while keeping the id. A recorded id proves startForeground() ran during this very call.
        assertTrue(
            "promotion must not wait for the consent check to succeed",
            shadowOf(controller.get()).lastForegroundNotificationId > 0
        )
    }

    @Test
    fun `reload request promotes before aborting on missing consent`() {
        ShadowVpnService.setPrepareResult(Intent("android.net.VpnService.PREPARE"))

        val result = controller.get().onStartCommand(reloadIntent(), 0, 1)

        assertEquals(Service.START_NOT_STICKY, result)
        assertTrue(awaitStopped())
        assertTrue(
            "promotion must not wait for the consent check to succeed",
            shadowOf(controller.get()).lastForegroundNotificationId > 0
        )
    }

    @Test
    fun `stop request promotes before stopping so a pending start request is answered`() {
        val result = controller.get().onStartCommand(stopIntent(), 0, 1)

        assertEquals(Service.START_NOT_STICKY, result)
        assertTrue("the stop must still complete", awaitStopped())
        assertTrue(
            "a stop command can be delivered while a foreground-service start is pending and must " +
                "answer it with startForeground() first",
            shadowOf(controller.get()).lastForegroundNotificationId > 0
        )
    }

    @Test
    fun `sticky restart with no intent promotes`() {
        ShadowVpnService.setPrepareResult(null)

        val result = controller.get().onStartCommand(null, 0, 1)

        assertEquals(Service.START_STICKY, result)
        assertNotNull(
            "a system restart delivers a null intent and still needs a foreground service",
            shadowOf(controller.get()).lastForegroundNotification
        )
    }

    @Test
    fun `repeated start requests keep one foreground notification and do not stop the service`() {
        ShadowVpnService.setPrepareResult(null)

        controller.get().onStartCommand(startIntent(), 0, 1)
        val firstNotificationId = shadowOf(controller.get()).lastForegroundNotificationId
        repeat(2) { index -> controller.get().onStartCommand(startIntent(), 0, index + 2) }

        val shadow = shadowOf(controller.get())
        assertTrue("a valid notification id must be used", firstNotificationId > 0)
        assertEquals(
            "repeated starts must update the same notification instead of stacking new ones",
            firstNotificationId,
            shadow.lastForegroundNotificationId
        )
        assertNotNull(shadow.lastForegroundNotification)
        assertFalse("repeated starts must not stop the service", shadow.isStoppedBySelf)
    }

    @Test
    fun `a teardown superseded by a newer start does not demote or stop the service`() {
        ShadowVpnService.setPrepareResult(null)
        val service = controller.get()
        service.onStartCommand(startIntent(), 0, 1)
        awaitRegisteredGeneration(service, 1)

        // The stop that was in flight belongs to the request before this start (generation 0).
        assertFalse(service.finalizeStopIfCurrent(0))

        val shadow = shadowOf(service)
        assertFalse("a superseded teardown must not call stopSelf()", shadow.isStoppedBySelf)
        assertFalse("a superseded teardown must not remove the notification", shadow.isForegroundStopped)
        assertNotNull(shadow.lastForegroundNotification)
    }

    @Test
    fun `a teardown that is still current demotes and stops the service`() {
        ShadowVpnService.setPrepareResult(null)
        val service = controller.get()
        service.onStartCommand(startIntent(), 0, 1)
        awaitRegisteredGeneration(service, 1)

        assertTrue(service.finalizeStopIfCurrent(1))

        val shadow = shadowOf(service)
        assertTrue(shadow.isStoppedBySelf)
        assertTrue(shadow.isForegroundStopped)
    }

    @Test
    fun `notification build failure still promotes with a minimal notification`() {
        controller.get().promoteToForeground {
            throw IllegalStateException("synthetic notification failure")
        }

        val shadow = shadowOf(controller.get())
        assertNotNull(
            "a failing notification build must not leave the start request unanswered",
            shadow.lastForegroundNotification
        )
        assertFalse(shadow.isForegroundStopped)
    }

    @Test
    fun `a rejected foreground promotion surfaces instead of being swallowed`() {
        ShadowVpnService.setPrepareResult(null)
        val service = controller.get()
        shadowOf(service).setThrowInStartForeground(SecurityException("synthetic FGS rejection"))

        val failure = runCatching { service.onStartCommand(startIntent(), 0, 1) }

        // A platform refusal is a real defect (missing permission/type); it must reach crash
        // reporting rather than being hidden behind a silent catch.
        assertTrue(
            "the promotion failure must not be swallowed",
            failure.exceptionOrNull() is SecurityException
        )
        assertEquals(
            "a rejected promotion must not leave a pending registration reservation",
            0,
            service.pendingStartGenerationRegistrations
        )
        assertFalse("a rejected promotion must not mark the service as stopping", service.isStopping)
    }

    @Test
    fun `rapid start stop start does not stop the service`() {
        ShadowVpnService.setPrepareResult(null)
        val service = controller.get()
        val stopPaused = CompletableDeferred<Unit>()
        val releaseStop = CompletableDeferred<Unit>()
        val stopFinished = CompletableDeferred<Unit>()
        val newerStartRegistered = CompletableDeferred<Unit>()
        val newerStartCommitted = CompletableDeferred<Boolean>()
        service.stopTeardownGate = {
            stopPaused.complete(Unit)
            releaseStop.await()
        }
        service.stopTeardownObserver = { stopFinished.complete(Unit) }
        service.generationRegistrationObserver = { generation ->
            if (generation == 3) newerStartRegistered.complete(Unit)
        }
        service.firewallPersistenceObserver = { generation, enabled, committed ->
            if (generation == 3 && enabled) newerStartCommitted.complete(committed)
        }

        service.onStartCommand(startIntent(), 0, 1)
        service.onStartCommand(stopIntent(), 0, 2)
        runBlocking { withTimeout(5_000) { stopPaused.await() } }
        service.onStartCommand(startIntent(), 0, 3)
        runBlocking { withTimeout(5_000) { newerStartRegistered.await() } }
        releaseStop.complete(Unit)
        runBlocking { withTimeout(5_000) { stopFinished.await() } }

        val shadow = shadowOf(service)
        assertFalse("a newer start must survive a stale stop", shadow.isStoppedBySelf)
        assertNotNull(shadow.lastForegroundNotification)
        assertTrue(
            "the newer start must persist its enabled state",
            runBlocking { withTimeout(5_000) { newerStartCommitted.await() } }
        )
        val prefs = runBlocking {
            withTimeout(5_000) {
                FirewallPreferences(context).preferencesFlow.first { it.isFirewallEnabled }
            }
        }
        assertTrue("a stale stop must not disable a newer start", prefs.isFirewallEnabled)
    }

    @Test
    fun `stale finalize paused after validation cannot demote a newer start`() {
        ShadowVpnService.setPrepareResult(null)
        val service = controller.get()
        val finalizePaused = CompletableDeferred<Unit>()
        val releaseFinalize = CompletableDeferred<Unit>()
        val stopFinished = CompletableDeferred<Unit>()
        service.stopFinalizeGate = {
            finalizePaused.complete(Unit)
            runBlocking { withTimeout(5_000) { releaseFinalize.await() } }
        }
        service.stopTeardownObserver = { stopFinished.complete(Unit) }

        service.onStartCommand(startIntent(), 0, 1)
        service.onStartCommand(stopIntent(), 0, 2)
        runBlocking { withTimeout(5_000) { finalizePaused.await() } }
        service.onStartCommand(startIntent(), 0, 3)
        releaseFinalize.complete(Unit)
        runBlocking { withTimeout(5_000) { stopFinished.await() } }

        val shadow = shadowOf(service)
        assertFalse("a stale finalize must not stop the service", shadow.isStoppedBySelf)
        assertFalse("a stale finalize must not remove the notification", shadow.isForegroundStopped)
        assertNotNull(shadow.lastForegroundNotification)
    }

    @Test
    fun `stale stop completion after newer start does not demote or stop`() {
        ShadowVpnService.setPrepareResult(null)
        val service = controller.get()
        service.onStartCommand(startIntent(), 0, 1)
        service.onStartCommand(startIntent(), 0, 2)
        awaitRegisteredGeneration(service, 2)

        assertFalse(service.finalizeStopIfCurrent(1))
        val shadow = shadowOf(service)
        assertFalse("a stale stop must not stop the service", shadow.isStoppedBySelf)
        assertFalse("a stale stop must not remove the notification", shadow.isForegroundStopped)
        assertNotNull(shadow.lastForegroundNotification)
    }

    @Test
    fun `a stop from an older start id cannot stop a newer start`() {
        ShadowVpnService.setPrepareResult(null)
        val service = controller.get()
        service.onStartCommand(startIntent(), 0, 1)
        service.onStartCommand(startIntent(), 0, 2)
        service.onStartCommand(startIntent(), 0, 3)
        awaitRegisteredGeneration(service, 3)

        assertFalse(service.finalizeStopIfCurrent(2))
        val shadow = shadowOf(service)
        assertFalse("an older stop must not stop the service", shadow.isStoppedBySelf)
        assertFalse("an older stop must not remove the notification", shadow.isForegroundStopped)
        assertNotNull(shadow.lastForegroundNotification)
    }

    @Test
    fun `stale persistence write cannot commit after newer start registers`() {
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
        assertFalse(
            "the older stop generation must not commit after the newer start registers",
            stopCommitted
        )
        runBlocking { withTimeout(5_000) { newerStartCommitted.await() } }

        val persisted = runBlocking { withTimeout(5_000) { preferences.preferencesFlow.first() } }
        assertTrue("the newer start's enabled state must remain persisted", persisted.isFirewallEnabled)
    }

    @Test
    fun `stale persistence write cannot disable a newer recovery blocked start`() {
        ShadowVpnService.setPrepareResult(null)
        val service = controller.get()
        val preferences = FirewallPreferences(context)
        runBlocking { preferences.setFirewallEnabled(true) }
        val recoveryBlock = RecoveryBlockStore.getInstance(context)

        val firstStartRegistered = CompletableDeferred<Unit>()
        val firstStartCommitted = CompletableDeferred<Unit>()
        val stopWritePaused = CompletableDeferred<Unit>()
        val releaseStopWrite = CompletableDeferred<Unit>()
        val stopWriteResult = CompletableDeferred<Boolean>()
        val newerStartRegistered = CompletableDeferred<Unit>()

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
            }
        }

        service.onStartCommand(startIntent(), 0, 1)
        runBlocking { withTimeout(5_000) { firstStartRegistered.await() } }
        runBlocking { withTimeout(5_000) { firstStartCommitted.await() } }
        assertTrue(recoveryBlock.activate().isSuccess)

        service.onStartCommand(stopIntent(), 0, 2)
        runBlocking { withTimeout(5_000) { stopWritePaused.await() } }

        service.onStartCommand(startIntent(), 0, 3)
        runBlocking { withTimeout(5_000) { newerStartRegistered.await() } }
        releaseStopWrite.complete(Unit)

        val stopCommitted = runBlocking { withTimeout(5_000) { stopWriteResult.await() } }
        assertFalse(
            "the older stop generation must not commit after the recovery blocked start registers",
            stopCommitted
        )
        runBlocking {
            withTimeout(5_000) {
                while (!service.hasDeferredTunnelRequest()) {
                    delay(5)
                }
            }
        }

        val persisted = runBlocking { withTimeout(5_000) { preferences.preferencesFlow.first() } }
        assertTrue("a recovery blocked start must keep the enabled state", persisted.isFirewallEnabled)
    }

    @Test
    fun `newer generation registration waits for an in-flight older write`() {
        ShadowVpnService.setPrepareResult(null)
        val service = controller.get()
        val preferences = FirewallPreferences(context)
        runBlocking { preferences.setFirewallEnabled(true) }
        val events = CopyOnWriteArrayList<String>()

        val firstStartRegistered = CompletableDeferred<Unit>()
        val firstStartCommitted = CompletableDeferred<Unit>()
        val oldWritePaused = CompletableDeferred<Unit>()
        val releaseOldWrite = CompletableDeferred<Unit>()
        val oldWriteFinished = CompletableDeferred<Boolean>()
        val newerRegistrationAttempted = CompletableDeferred<Unit>()
        val newerStartRegistered = CompletableDeferred<Int>()
        val newerStartCommitted = CompletableDeferred<Unit>()

        service.generationRegistrationObserver = { generation ->
            when (generation) {
                1 -> firstStartRegistered.complete(Unit)
                3 -> {
                    events += "newRegistered"
                    newerStartRegistered.complete(generation)
                }
            }
        }
        service.firewallPersistenceCommitGate = { generation, enabled ->
            if (generation == 2 && !enabled) {
                oldWritePaused.complete(Unit)
                releaseOldWrite.await()
            }
        }
        service.firewallPersistenceObserver = { generation, enabled, committed ->
            when {
                generation == 1 && enabled && committed -> firstStartCommitted.complete(Unit)
                generation == 2 && !enabled -> {
                    events += "oldCommitted"
                    oldWriteFinished.complete(committed)
                }
                generation == 3 && enabled && committed -> newerStartCommitted.complete(Unit)
            }
        }

        service.onStartCommand(startIntent(), 0, 1)
        runBlocking { withTimeout(5_000) { firstStartRegistered.await() } }
        runBlocking { withTimeout(5_000) { firstStartCommitted.await() } }

        service.onStartCommand(stopIntent(), 0, 2)
        runBlocking { withTimeout(5_000) { oldWritePaused.await() } }
        service.generationRegistrationAttemptObserver = { newerRegistrationAttempted.complete(Unit) }

        service.onStartCommand(startIntent(), 0, 3)
        runBlocking { withTimeout(5_000) { newerRegistrationAttempted.await() } }
        assertFalse(
            "the newer generation must not register while the old write holds the mutex",
            newerStartRegistered.isCompleted
        )
        assertEquals(2, service.currentStartGeneration)
        assertEquals(1, service.pendingStartGenerationRegistrations)

        releaseOldWrite.complete(Unit)
        val oldCommitted = runBlocking { withTimeout(5_000) { oldWriteFinished.await() } }
        assertTrue("the old generation write must finish before newer registration", oldCommitted)
        runBlocking { withTimeout(5_000) { newerStartRegistered.await() } }
        assertEquals(listOf("oldCommitted", "newRegistered"), events.toList())
        runBlocking { withTimeout(5_000) { newerStartCommitted.await() } }

        val persisted = runBlocking { withTimeout(5_000) { preferences.preferencesFlow.first() } }
        assertTrue("the newer start's enabled state must remain persisted", persisted.isFirewallEnabled)
    }

    @Test
    fun `stop that becomes stale while waiting for tunnel mutex releases its stopping state`() {
        ShadowVpnService.setPrepareResult(null)
        val service = controller.get()
        val preferences = FirewallPreferences(context)
        val firstStartRegistered = CompletableDeferred<Unit>()
        val firstStartCommitted = CompletableDeferred<Unit>()
        val olderStopPaused = CompletableDeferred<Unit>()
        val releaseOlderStop = CompletableDeferred<Unit>()
        val olderStopFinished = CompletableDeferred<Unit>()
        val waitingStopAttempted = CompletableDeferred<Unit>()
        val waitingStopFinished = CompletableDeferred<Unit>()
        val newerStartRegistered = CompletableDeferred<Unit>()
        val newerStartCommitted = CompletableDeferred<Unit>()

        service.generationRegistrationObserver = { generation ->
            when (generation) {
                1 -> firstStartRegistered.complete(Unit)
                4 -> newerStartRegistered.complete(Unit)
            }
        }
        service.firewallPersistenceObserver = { generation, enabled, committed ->
            if (committed && enabled) {
                when (generation) {
                    1 -> firstStartCommitted.complete(Unit)
                    4 -> newerStartCommitted.complete(Unit)
                }
            }
        }
        service.stopTeardownGate = {
            olderStopPaused.complete(Unit)
            releaseOlderStop.await()
        }
        service.stopTeardownObserver = { generation ->
            when (generation) {
                2 -> olderStopFinished.complete(Unit)
                3 -> waitingStopFinished.complete(Unit)
            }
        }
        service.stopBeforeTunnelMutexObserver = { generation ->
            if (generation == 3) waitingStopAttempted.complete(Unit)
        }

        service.onStartCommand(startIntent(), 0, 1)
        runBlocking { withTimeout(5_000) { firstStartRegistered.await() } }
        runBlocking { withTimeout(5_000) { firstStartCommitted.await() } }

        service.onStartCommand(stopIntent(), 0, 2)
        runBlocking { withTimeout(5_000) { olderStopPaused.await() } }
        assertEquals(2, service.stoppingOwnerGeneration)

        service.onStartCommand(stopIntent(), 0, 3)
        runBlocking { withTimeout(5_000) { waitingStopAttempted.await() } }
        assertEquals(3, service.stoppingOwnerGeneration)

        service.onStartCommand(startIntent(), 0, 4)
        runBlocking { withTimeout(5_000) { newerStartRegistered.await() } }
        assertEquals(0, service.stoppingOwnerGeneration)

        releaseOlderStop.complete(Unit)
        runBlocking { withTimeout(5_000) { olderStopFinished.await() } }
        runBlocking { withTimeout(5_000) { waitingStopFinished.await() } }

        assertFalse(
            "a stale stop waiting for tunnelMutex must not keep stopping state",
            service.isStopping
        )
        assertEquals(0, service.stoppingOwnerGeneration)
        assertFalse(
            "a stale stop waiting for tunnelMutex must not stop the service",
            shadowOf(service).isStoppedBySelf
        )
        runBlocking { withTimeout(5_000) { newerStartCommitted.await() } }
        val persisted = runBlocking { withTimeout(5_000) { preferences.preferencesFlow.first() } }
        assertTrue("the newer start must remain enabled", persisted.isFirewallEnabled)
    }

    @Test
    fun `stop that becomes stale at stopTeardownGate releases its stopping state`() {
        ShadowVpnService.setPrepareResult(null)
        val service = controller.get()
        val preferences = FirewallPreferences(context)
        val firstStartRegistered = CompletableDeferred<Unit>()
        val firstStartCommitted = CompletableDeferred<Unit>()
        val stopPaused = CompletableDeferred<Unit>()
        val releaseStop = CompletableDeferred<Unit>()
        val stopFinished = CompletableDeferred<Unit>()
        val newerStartRegistered = CompletableDeferred<Unit>()
        val newerStartCommitted = CompletableDeferred<Unit>()

        service.generationRegistrationObserver = { generation ->
            when (generation) {
                1 -> firstStartRegistered.complete(Unit)
                3 -> newerStartRegistered.complete(Unit)
            }
        }
        service.firewallPersistenceObserver = { generation, enabled, committed ->
            if (committed && enabled) {
                when (generation) {
                    1 -> firstStartCommitted.complete(Unit)
                    3 -> newerStartCommitted.complete(Unit)
                }
            }
        }
        service.stopTeardownGate = {
            stopPaused.complete(Unit)
            releaseStop.await()
        }
        service.stopTeardownObserver = { stopFinished.complete(Unit) }

        service.onStartCommand(startIntent(), 0, 1)
        runBlocking { withTimeout(5_000) { firstStartRegistered.await() } }
        runBlocking { withTimeout(5_000) { firstStartCommitted.await() } }

        service.onStartCommand(stopIntent(), 0, 2)
        runBlocking { withTimeout(5_000) { stopPaused.await() } }
        assertEquals(2, service.stoppingOwnerGeneration)
        assertTrue(service.isStopping)

        service.onStartCommand(startIntent(), 0, 3)
        runBlocking { withTimeout(5_000) { newerStartRegistered.await() } }
        assertFalse(service.isStopping)
        assertEquals(0, service.stoppingOwnerGeneration)

        releaseStop.complete(Unit)
        runBlocking { withTimeout(5_000) { stopFinished.await() } }

        assertFalse("a stale stop at stopTeardownGate must not keep stopping state", service.isStopping)
        assertEquals(0, service.stoppingOwnerGeneration)
        assertFalse(
            "a stale stop at stopTeardownGate must not stop the service",
            shadowOf(service).isStoppedBySelf
        )
        runBlocking { withTimeout(5_000) { newerStartCommitted.await() } }
        val persisted = runBlocking { withTimeout(5_000) { preferences.preferencesFlow.first() } }
        assertTrue("the newer start must remain enabled", persisted.isFirewallEnabled)
    }

    @Test
    fun `older stop cannot clear a newer stop stopping ownership`() {
        ShadowVpnService.setPrepareResult(null)
        val service = controller.get()
        val firstStartRegistered = CompletableDeferred<Unit>()
        val firstStartCommitted = CompletableDeferred<Unit>()
        val olderStopPaused = CompletableDeferred<Unit>()
        val releaseOlderStop = CompletableDeferred<Unit>()
        val olderStopFinished = CompletableDeferred<Unit>()
        val newerStopWaiting = CompletableDeferred<Unit>()
        val newerStopFinalizePaused = CompletableDeferred<Unit>()
        val releaseNewerFinalize = CompletableDeferred<Unit>()
        val newerStopFinished = CompletableDeferred<Unit>()

        service.generationRegistrationObserver = { generation ->
            if (generation == 1) firstStartRegistered.complete(Unit)
        }
        service.firewallPersistenceObserver = { generation, enabled, committed ->
            if (generation == 1 && enabled && committed) firstStartCommitted.complete(Unit)
        }
        service.stopTeardownGate = {
            olderStopPaused.complete(Unit)
            releaseOlderStop.await()
        }
        service.stopTeardownObserver = { generation ->
            when (generation) {
                2 -> olderStopFinished.complete(Unit)
                3 -> newerStopFinished.complete(Unit)
            }
        }
        service.stopBeforeTunnelMutexObserver = { generation ->
            if (generation == 3) newerStopWaiting.complete(Unit)
        }
        service.stopFinalizeGate = {
            newerStopFinalizePaused.complete(Unit)
            runBlocking { withTimeout(5_000) { releaseNewerFinalize.await() } }
        }

        service.onStartCommand(startIntent(), 0, 1)
        runBlocking { withTimeout(5_000) { firstStartRegistered.await() } }
        runBlocking { withTimeout(5_000) { firstStartCommitted.await() } }

        service.onStartCommand(stopIntent(), 0, 2)
        runBlocking { withTimeout(5_000) { olderStopPaused.await() } }
        assertEquals(2, service.stoppingOwnerGeneration)

        service.onStartCommand(stopIntent(), 0, 3)
        runBlocking { withTimeout(5_000) { newerStopWaiting.await() } }
        assertEquals(3, service.stoppingOwnerGeneration)
        assertTrue(service.isStopping)

        releaseOlderStop.complete(Unit)
        runBlocking { withTimeout(5_000) { olderStopFinished.await() } }
        runBlocking { withTimeout(5_000) { newerStopFinalizePaused.await() } }

        assertEquals(
            "the stale older stop must not clear the newer stop's ownership",
            3,
            service.stoppingOwnerGeneration
        )
        assertTrue(service.isStopping)
        assertFalse("the older stop must not stop the service", shadowOf(service).isStoppedBySelf)

        releaseNewerFinalize.complete(Unit)
        runBlocking { withTimeout(5_000) { newerStopFinished.await() } }
        assertTrue(
            "the current newer stop must finish stopping the service",
            shadowOf(service).isStoppedBySelf
        )
    }

    @Test
    fun `service destruction releases a pending generation registration`() {
        ShadowVpnService.setPrepareResult(null)
        val service = controller.get()
        val firstStartRegistered = CompletableDeferred<Unit>()
        val firstStartCommitted = CompletableDeferred<Unit>()
        val stopWritePaused = CompletableDeferred<Unit>()
        val releaseStopWrite = CompletableDeferred<Unit>()
        val registrationAttempted = CompletableDeferred<Unit>()

        service.generationRegistrationObserver = { generation ->
            if (generation == 1) firstStartRegistered.complete(Unit)
        }
        service.firewallPersistenceCommitGate = { generation, enabled ->
            if (generation == 2 && !enabled) {
                stopWritePaused.complete(Unit)
                releaseStopWrite.await()
            }
        }
        service.firewallPersistenceObserver = { generation, enabled, committed ->
            if (generation == 1 && enabled && committed) firstStartCommitted.complete(Unit)
        }

        service.onStartCommand(startIntent(), 0, 1)
        runBlocking { withTimeout(5_000) { firstStartRegistered.await() } }
        runBlocking { withTimeout(5_000) { firstStartCommitted.await() } }

        service.onStartCommand(stopIntent(), 0, 2)
        runBlocking { withTimeout(5_000) { stopWritePaused.await() } }
        service.generationRegistrationAttemptObserver = { registrationAttempted.complete(Unit) }

        service.onStartCommand(startIntent(), 0, 3)
        runBlocking { withTimeout(5_000) { registrationAttempted.await() } }
        assertEquals(1, service.pendingStartGenerationRegistrations)

        runCatching { controller.destroy() }
        runBlocking {
            withTimeout(5_000) {
                while (service.pendingStartGenerationRegistrations != 0) {
                    delay(5)
                }
            }
        }

        assertEquals(
            "service destruction must release a pending registration reservation",
            0,
            service.pendingStartGenerationRegistrations
        )
        assertTrue("the destroyed service must retain stopping state", service.isStopping)
        releaseStopWrite.complete(Unit)
    }

    @Test
    fun `tunnel retry policy is bounded to three attempts`() {
        assertEquals(1_000L, TunnelRetryPolicy.delayBeforeRetry(0))
        assertEquals(3_000L, TunnelRetryPolicy.delayBeforeRetry(1))
        assertEquals(10_000L, TunnelRetryPolicy.delayBeforeRetry(2))
        assertNull(TunnelRetryPolicy.delayBeforeRetry(3))
    }

    private fun startIntent(): Intent =
        Intent(context, NetGateVpnService::class.java).setAction(NetGateVpnService.ACTION_START)

    private fun stopIntent(): Intent =
        Intent(context, NetGateVpnService::class.java).setAction(NetGateVpnService.ACTION_STOP)

    private fun reloadIntent(): Intent =
        Intent(context, NetGateVpnService::class.java).setAction(NetGateVpnService.ACTION_RELOAD_RULES)

    /** Waits (bounded) for serialized generation registration to settle at [expected]. */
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

    /** Waits (bounded) for the service's own asynchronous teardown to reach stopSelf(). */
    private fun awaitStopped(timeoutMs: Long = 5_000L): Boolean {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (!shadowOf(controller.get()).isStoppedBySelf && System.currentTimeMillis() < deadline) {
            Thread.sleep(10)
        }
        return shadowOf(controller.get()).isStoppedBySelf
    }
}
