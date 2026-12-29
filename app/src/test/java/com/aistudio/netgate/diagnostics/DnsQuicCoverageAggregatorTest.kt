package com.aistudio.netgate.diagnostics

import com.aistudio.netgate.service.VpnRuntimeState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DnsQuicCoverageAggregatorTest {
    @Test
    fun `null state is unavailable`() {
        val c = DnsQuicCoverageAggregator.aggregate(null)
        assertEquals(false, c.vpnRunning)
        assertNull(c.dnsAllowedQueries)
        assertNull(c.dnsBlockedQueries)
        assertNull(c.dnsObservedQueries)
        assertNull(c.quicStrippedEvents)
    }

    @Test
    fun `stopped vpn is unavailable`() {
        val c = DnsQuicCoverageAggregator.aggregate(VpnRuntimeState(isServiceRunning = false))
        assertEquals(false, c.vpnRunning)
        assertNull(c.dnsAllowedQueries)
    }

    @Test
    fun `running vpn exposes counts and total`() {
        val c = DnsQuicCoverageAggregator.aggregate(
            VpnRuntimeState(
                isServiceRunning = true,
                allowedDnsQueriesCount = 7L,
                blockedDnsQueriesCount = 3L,
                quicStrippedCount = 2L
            )
        )
        assertEquals(true, c.vpnRunning)
        assertEquals(7L, c.dnsAllowedQueries)
        assertEquals(3L, c.dnsBlockedQueries)
        assertEquals(10L, c.dnsObservedQueries)
        assertEquals(2L, c.quicStrippedEvents)
    }

    @Test
    fun `zero counts remain zero when running`() {
        val c = DnsQuicCoverageAggregator.aggregate(VpnRuntimeState(isServiceRunning = true))
        assertEquals(0L, c.dnsAllowedQueries)
        assertEquals(0L, c.dnsBlockedQueries)
        assertEquals(0L, c.dnsObservedQueries)
        assertEquals(0L, c.quicStrippedEvents)
    }
}
