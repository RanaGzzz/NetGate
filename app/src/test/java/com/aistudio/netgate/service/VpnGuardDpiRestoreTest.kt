package com.aistudio.netgate.service

import com.aistudio.netgate.data.model.DpiBypassMode
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class VpnGuardDpiRestoreTest {

    @Test
    fun `restore when caller requests it`() {
        assertTrue(
            VpnGuardManager.shouldRestoreFirewallForDpi(
                restoreFirewallIfPaused = true,
                capturedDpiMode = DpiBypassMode.OFF,
                currentDpiMode = DpiBypassMode.OFF
            )
        )
    }

    @Test
    fun `restore when DPI captured before VPN`() {
        assertTrue(
            VpnGuardManager.shouldRestoreFirewallForDpi(
                restoreFirewallIfPaused = false,
                capturedDpiMode = DpiBypassMode.AUTOPILOT,
                currentDpiMode = DpiBypassMode.OFF
            )
        )
    }

    @Test
    fun `restore when DPI enabled during VPN session`() {
        assertTrue(
            VpnGuardManager.shouldRestoreFirewallForDpi(
                restoreFirewallIfPaused = false,
                capturedDpiMode = DpiBypassMode.OFF,
                currentDpiMode = DpiBypassMode.SNI_SPLIT
            )
        )
    }

    @Test
    fun `do not restore when DPI off in both captured and current`() {
        assertFalse(
            VpnGuardManager.shouldRestoreFirewallForDpi(
                restoreFirewallIfPaused = false,
                capturedDpiMode = DpiBypassMode.OFF,
                currentDpiMode = DpiBypassMode.OFF
            )
        )
    }

    @Test
    fun `null DPI modes do not force restore`() {
        assertFalse(
            VpnGuardManager.shouldRestoreFirewallForDpi(
                restoreFirewallIfPaused = false,
                capturedDpiMode = null,
                currentDpiMode = null
            )
        )
    }
}