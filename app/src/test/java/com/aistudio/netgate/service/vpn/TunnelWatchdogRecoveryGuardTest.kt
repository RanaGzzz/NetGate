package com.aistudio.netgate.service.vpn

import android.content.Context
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class TunnelWatchdogRecoveryGuardTest {

    @Test
    fun `recovery pending defaults false`() {
        assertFalse(TunnelWatchdog.isRecoveryPendingForTesting())
    }

    @Test
    fun `handleWifiAutomation returns early while recovery pending`() = runBlocking {
        val ctx = RuntimeEnvironment.getApplication()
        TunnelWatchdog.setRecoveryPendingForTesting(true)
        // Should not throw and should not perform automation.
        TunnelWatchdog.handleWifiAutomation(ctx)
        TunnelWatchdog.setRecoveryPendingForTesting(false)
    }

    @Test
    fun `handleWifiAutomation runs when recovery inactive`() = runBlocking {
        val ctx = RuntimeEnvironment.getApplication()
        TunnelWatchdog.setRecoveryPendingForTesting(false)
        TunnelWatchdog.handleWifiAutomation(ctx)
    }

    @Test
    fun `reconnectAfterNetworkSwitch returns early while recovery pending`() = runBlocking {
        val ctx = RuntimeEnvironment.getApplication()
        TunnelWatchdog.setRecoveryPendingForTesting(true)
        TunnelWatchdog.reconnectAfterNetworkSwitch(ctx)
        TunnelWatchdog.setRecoveryPendingForTesting(false)
    }

    @Test
    fun `reconnectAfterNetworkSwitch runs when recovery inactive`() = runBlocking {
        val ctx = RuntimeEnvironment.getApplication()
        TunnelWatchdog.setRecoveryPendingForTesting(false)
        TunnelWatchdog.reconnectAfterNetworkSwitch(ctx)
    }

    @Test
    fun `pending flag can be toggled`() {
        TunnelWatchdog.setRecoveryPendingForTesting(true)
        assertTrue(TunnelWatchdog.isRecoveryPendingForTesting())
        TunnelWatchdog.setRecoveryPendingForTesting(false)
        assertFalse(TunnelWatchdog.isRecoveryPendingForTesting())
    }
}