package com.aistudio.netgate.service.vpn

import com.aistudio.netgate.service.session.VpnSlotOwner
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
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
class TunnelWatchdogOwnershipRecoveryTest {

    @Test
    fun `ownership held then released triggers recovery`() = runBlocking {
        var owner = VpnSlotOwner.TUNNEL
        var starts = 0
        val result = TunnelWatchdog.recoverFirewallWhenOwnershipAvailable(
            ownerProvider = { owner },
            awaitRelease = { owner = VpnSlotOwner.NONE },
            startFirewall = { starts++; true },
            onKillSwitchEngaged = {}
        )
        assertTrue(result)
        assertEquals(1, starts)
    }

    @Test
    fun `ownership already available recovers immediately`() = runBlocking {
        var starts = 0
        val result = TunnelWatchdog.recoverFirewallWhenOwnershipAvailable(
            ownerProvider = { VpnSlotOwner.NONE },
            awaitRelease = { error("should not wait") },
            startFirewall = { starts++; true },
            onKillSwitchEngaged = {}
        )
        assertTrue(result)
        assertEquals(1, starts)
    }

    @Test
    fun `intentional cancellation stops pending recovery`() = runBlocking {
        var starts = 0
        val job = async {
            TunnelWatchdog.recoverFirewallWhenOwnershipAvailable(
                ownerProvider = { VpnSlotOwner.TUNNEL },
                awaitRelease = { delay(Long.MAX_VALUE) },
                startFirewall = { starts++; true },
                onKillSwitchEngaged = {}
            )
        }
        delay(50)
        job.cancel()
        try { job.await() } catch (e: CancellationException) { /* expected */ }
        assertEquals(0, starts)
    }

    @Test
    fun `duplicate release events do not duplicate firewall starts`() = runBlocking {
        var owner = VpnSlotOwner.TUNNEL
        var releases = 0
        var starts = 0
        val result = TunnelWatchdog.recoverFirewallWhenOwnershipAvailable(
            ownerProvider = { owner },
            awaitRelease = {
                releases++
                owner = VpnSlotOwner.NONE
            },
            startFirewall = { starts++; true },
            onKillSwitchEngaged = {}
        )
        assertTrue(result)
        assertEquals(1, releases)
        assertEquals(1, starts)
    }

    @Test
    fun `kill switch engaged callback runs`() = runBlocking {
        var engaged = false
        TunnelWatchdog.recoverFirewallWhenOwnershipAvailable(
            ownerProvider = { VpnSlotOwner.NONE },
            awaitRelease = {},
            startFirewall = { true },
            onKillSwitchEngaged = { engaged = true }
        )
        assertTrue(engaged)
    }

    @Test
    fun `transient startup failure retries once when ownership available`() = runBlocking {
        var starts = 0
        val result = TunnelWatchdog.recoverFirewallWhenOwnershipAvailable(
            ownerProvider = { VpnSlotOwner.NONE },
            awaitRelease = { error("should not wait") },
            startFirewall = {
                starts++
                starts == 2
            },
            onKillSwitchEngaged = {},
            maxStartupAttempts = 2
        )
        assertTrue(result)
        assertEquals(2, starts)
    }

    @Test
    fun `recovery failure returns false`() = runBlocking {
        val result = TunnelWatchdog.recoverFirewallWhenOwnershipAvailable(
            ownerProvider = { VpnSlotOwner.NONE },
            awaitRelease = {},
            startFirewall = { false },
            onKillSwitchEngaged = {}
        )
        assertFalse(result)
    }
}