package com.aistudio.netgate.service.vpn

import android.Manifest
import android.content.Context
import android.net.NetworkCapabilities
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class TunnelWatchdogSsidTest {

    @Test
    fun `cleanSsid removes quotes`() {
        assertEquals("MyWifi", TunnelWatchdog.cleanSsid("\"MyWifi\""))
    }

    @Test
    fun `cleanSsid returns null for unknown`() {
        assertNull(TunnelWatchdog.cleanSsid("<unknown ssid>"))
        assertNull(TunnelWatchdog.cleanSsid(""))
        assertNull(TunnelWatchdog.cleanSsid(null))
    }

    @Test
    fun `ssidFromCapabilities returns null when null`() {
        assertNull(TunnelWatchdog.ssidFromCapabilities(null))
    }

    @Test
    fun `ssidFromCapabilities returns null without wifi transport`() {
        val caps = NetworkCapabilities()
        assertNull(TunnelWatchdog.ssidFromCapabilities(caps))
    }

    @Test
    fun `hasLocationPermission false by default`() {
        val ctx = RuntimeEnvironment.getApplication()
        assertFalse(TunnelWatchdog.hasLocationPermission(ctx))
    }

    @Test
    fun `hasLocationPermission true when granted`() {
        val ctx = RuntimeEnvironment.getApplication()
        Shadows.shadowOf(ctx).grantPermissions(Manifest.permission.ACCESS_FINE_LOCATION)
        assertTrue(TunnelWatchdog.hasLocationPermission(ctx))
    }

    @Test
    fun `currentSsid returns null without permission`() {
        val ctx = RuntimeEnvironment.getApplication()
        assertNull(TunnelWatchdog.currentSsid(ctx))
    }
}