package com.aistudio.netgate.service

import android.app.Service
import android.content.Context
import android.content.Intent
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
    }

    @After
    fun tearDown() {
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
    }

    @Test
    fun `rapid start stop start does not stop the service`() {
        ShadowVpnService.setPrepareResult(null)

        controller.get().onStartCommand(startIntent(), 0, 1)
        controller.get().onStartCommand(stopIntent(), 0, 2)
        controller.get().onStartCommand(startIntent(), 0, 3)

        Thread.sleep(100)
        val shadow = shadowOf(controller.get())
        assertFalse("a newer start must survive a stale stop", shadow.isStoppedBySelf)
        assertNotNull(shadow.lastForegroundNotification)
    }

    @Test
    fun `stale stop completion after newer start does not demote or stop`() {
        ShadowVpnService.setPrepareResult(null)
        val service = controller.get()
        service.onStartCommand(startIntent(), 0, 1)
        service.onStartCommand(startIntent(), 0, 2)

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

        assertFalse(service.finalizeStopIfCurrent(2))
        val shadow = shadowOf(service)
        assertFalse("an older stop must not stop the service", shadow.isStoppedBySelf)
        assertFalse("an older stop must not remove the notification", shadow.isForegroundStopped)
        assertNotNull(shadow.lastForegroundNotification)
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

    /** Waits (bounded) for the service's own asynchronous teardown to reach stopSelf(). */
    private fun awaitStopped(timeoutMs: Long = 5_000L): Boolean {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (!shadowOf(controller.get()).isStoppedBySelf && System.currentTimeMillis() < deadline) {
            Thread.sleep(10)
        }
        return shadowOf(controller.get()).isStoppedBySelf
    }
}
