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
class TunnelWatchdogOwnershipTimeoutTest {

    @Test
    fun `ownership available before deadline allows recovery`() = runBlocking {
        var owner = VpnSlotOwner.TUNNEL
        var starts = 0
        val result = TunnelWatchdog.recoverFirewallWhenOwnershipAvailable(
            ownerProvider = { owner },
            awaitRelease = { owner = VpnSlotOwner.NONE },
            startFirewall = { starts++; true },
            onKillSwitchEngaged = {},
            ownershipTimeoutMs = 1_000L
        )
        assertTrue(result)
        assertEquals(1, starts)
    }

    @Test
    fun `ownership remains tunnel beyond deadline returns false`() = runBlocking {
        var starts = 0
        val result = TunnelWatchdog.recoverFirewallWhenOwnershipAvailable(
            ownerProvider = { VpnSlotOwner.TUNNEL },
            awaitRelease = { delay(Long.MAX_VALUE) },
            startFirewall = { starts++; true },
            onKillSwitchEngaged = {},
            ownershipTimeoutMs = 50L
        )
        assertFalse(result)
        assertEquals(0, starts)
    }

    @Test
    fun `cancellation during ownership wait propagates`() = runBlocking {
        var starts = 0
        val job = async {
            TunnelWatchdog.recoverFirewallWhenOwnershipAvailable(
                ownerProvider = { VpnSlotOwner.TUNNEL },
                awaitRelease = { delay(Long.MAX_VALUE) },
                startFirewall = { starts++; true },
                onKillSwitchEngaged = {},
                ownershipTimeoutMs = 10_000L
            )
        }
        delay(50)
        job.cancel()
        var cancelled = false
        try {
            job.await()
        } catch (e: CancellationException) {
            cancelled = true
        }
        assertTrue(cancelled)
        assertEquals(0, starts)
    }

    @Test
    fun `no firewall start is attempted while owner still holds slot`() = runBlocking {
        var starts = 0
        val result = TunnelWatchdog.recoverFirewallWhenOwnershipAvailable(
            ownerProvider = { VpnSlotOwner.TUNNEL },
            awaitRelease = { delay(10L) },
            startFirewall = { starts++; true },
            onKillSwitchEngaged = {},
            ownershipTimeoutMs = 30L
        )
        assertFalse(result)
        assertEquals(0, starts)
    }
}
