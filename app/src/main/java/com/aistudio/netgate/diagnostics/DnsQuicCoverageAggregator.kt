package com.aistudio.netgate.diagnostics

import com.aistudio.netgate.service.VpnRuntimeState

data class DnsQuicCoverageCounts(
    val vpnRunning: Boolean,
    val dnsAllowedQueries: Long?,
    val dnsBlockedQueries: Long?,
    val dnsObservedQueries: Long?,
    val quicStrippedEvents: Long?
)

object DnsQuicCoverageAggregator {
    fun aggregate(state: VpnRuntimeState?): DnsQuicCoverageCounts {
        if (state == null || !state.isServiceRunning) {
            return DnsQuicCoverageCounts(
                vpnRunning = false,
                dnsAllowedQueries = null,
                dnsBlockedQueries = null,
                dnsObservedQueries = null,
                quicStrippedEvents = null
            )
        }
        val allowed = state.allowedDnsQueriesCount
        val blocked = state.blockedDnsQueriesCount
        return DnsQuicCoverageCounts(
            vpnRunning = true,
            dnsAllowedQueries = allowed,
            dnsBlockedQueries = blocked,
            dnsObservedQueries = allowed + blocked,
            quicStrippedEvents = state.quicStrippedCount
        )
    }
}
