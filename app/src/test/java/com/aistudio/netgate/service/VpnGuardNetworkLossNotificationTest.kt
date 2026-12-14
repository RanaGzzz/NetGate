package com.aistudio.netgate.service

import android.app.Notification
import android.app.NotificationManager
import com.aistudio.netgate.data.model.VpnGuardConnectionState
import com.wireguard.android.backend.Tunnel
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class VpnGuardNetworkLossNotificationTest {

    private val ctx get() = RuntimeEnvironment.getApplication()

    @Before
    fun setUp() {
        runBlocking { VpnGuardManager.disconnect(ctx) }
        Robolectric.buildService(VpnGuardService::class.java).create().get()
    }

    @After
    fun tearDown() {
        VpnGuardManager.handleBackendStateChange(Tunnel.State.DOWN, intentional = true)
    }

    private fun notifications(): List<Notification> {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        return Shadows.shadowOf(nm).allNotifications
    }

    private fun lastTitle(): String? {
        val list = notifications()
        if (list.isEmpty()) return null
        return list.last().extras.getString(Notification.EXTRA_TITLE)
    }

    @Test
    fun `network loss shows paused notification`() = runBlocking {
        VpnGuardManager.handleBackendStateChange(Tunnel.State.UP)
        assertEquals(VpnGuardConnectionState.CONNECTED, VpnGuardManager.runtimeState.value.connectionState)

        VpnGuardManager.onUnderlyingNetworkLost(ctx)

        assertEquals(VpnGuardConnectionState.CONNECTING, VpnGuardManager.runtimeState.value.connectionState)
        assertEquals("VPN Paused — Wi-Fi disconnected", lastTitle())
    }

    @Test
    fun `repeated network loss callbacks do not duplicate notification`() = runBlocking {
        VpnGuardManager.handleBackendStateChange(Tunnel.State.UP)

        VpnGuardManager.onUnderlyingNetworkLost(ctx)
        val countAfterFirst = notifications().size
        VpnGuardManager.onUnderlyingNetworkLost(ctx)
        val countAfterSecond = notifications().size

        assertEquals(countAfterFirst, countAfterSecond)
    }

    @Test
    fun `recovery updates notification to connected only when tunnel restored`() = runBlocking {
        VpnGuardManager.handleBackendStateChange(Tunnel.State.UP)
        VpnGuardManager.onUnderlyingNetworkLost(ctx)
        assertEquals("VPN Paused — Wi-Fi disconnected", lastTitle())

        // tunnelUp remains true -> confirmed connected
        VpnGuardManager.onUnderlyingNetworkRestored(ctx)

        assertEquals(VpnGuardConnectionState.CONNECTED, VpnGuardManager.runtimeState.value.connectionState)
        assertEquals("VPN Connected", lastTitle())
    }
}
