package com.aistudio.netgate.service.vpn

import com.aistudio.netgate.service.session.VpnSlotOwner
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class TunnelWatchdogRecoveryTest {

    @Test
    fun `busy slot then release leads to retry success`() = runBlocking {
        var ownerCalls = 0
        var starts = 0
        val result = TunnelWatchdog.runFirewallRecovery(
            maxAttempts = 3,
            delayMs = { 0L },
            ownerProvider = {
                ownerCalls++
                if (ownerCalls == 1) VpnSlotOwner.TUNNEL else VpnSlotOwner.NONE
            },
            startFirewall = {
                starts++
                true
            },
            onKillSwitchEngaged = {}
        )
        assertTrue(result)
        assertEquals(1, starts)
    }

    @Test
    fun `retry exhaustion returns false`() = runBlocking {
        var starts = 0
        val result = TunnelWatchdog.runFirewallRecovery(
            maxAttempts = 3,
            delayMs = { 0L },
            ownerProvider = { VpnSlotOwner.NONE },
            startFirewall = {
                starts++
                false
            },
            onKillSwitchEngaged = {}
        )
        assertFalse(result)
        assertEquals(3, starts)
    }

    @Test
    fun `all attempts blocked by busy slot returns false`() = runBlocking {
        var starts = 0
        val result = TunnelWatchdog.runFirewallRecovery(
            maxAttempts = 3,
            delayMs = { 0L },
            ownerProvider = { VpnSlotOwner.TUNNEL },
            startFirewall = {
                starts++
                true
            },
            onKillSwitchEngaged = {}
        )
        assertFalse(result)
        assertEquals(0, starts)
    }

    @Test
    fun `first attempt success does not retry`() = runBlocking {
        var starts = 0
        val result = TunnelWatchdog.runFirewallRecovery(
            maxAttempts = 3,
            delayMs = { 0L },
            ownerProvider = { VpnSlotOwner.NONE },
            startFirewall = {
                starts++
                true
            },
            onKillSwitchEngaged = {}
        )
        assertTrue(result)
        assertEquals(1, starts)
    }

    @Test
    fun `kill switch engaged callback runs even on exhaustion`() = runBlocking {
        var engaged = false
        TunnelWatchdog.runFirewallRecovery(
            maxAttempts = 1,
            delayMs = { 0L },
            ownerProvider = { VpnSlotOwner.TUNNEL },
            startFirewall = { true },
            onKillSwitchEngaged = { engaged = true }
        )
        assertTrue(engaged)
    }
}