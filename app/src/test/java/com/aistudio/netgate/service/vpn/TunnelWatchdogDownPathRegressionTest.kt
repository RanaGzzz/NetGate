package com.aistudio.netgate.service.vpn

import com.aistudio.netgate.service.session.VpnSlotOwner
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class TunnelWatchdogDownPathRegressionTest {

    @Test
    fun `recovery engages kill switch callback before attempting firewall start`() = runBlocking {
        var engaged = false
        var starts = 0
        val result = TunnelWatchdog.recoverFirewallWhenOwnershipAvailable(
            ownerProvider = { VpnSlotOwner.NONE },
            awaitRelease = {},
            startFirewall = { starts++; true },
            onKillSwitchEngaged = { engaged = true }
        )
        assertTrue(result)
        assertTrue(engaged)
        assertTrue(starts == 1)
    }
}