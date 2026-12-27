package com.aistudio.netgate.service.dns

import com.aistudio.netgate.service.policy.FamilyRewriteDiagnosticState
import com.aistudio.netgate.service.policy.FamilyRewriteDiagnosticsHub
import com.aistudio.netgate.service.policy.NetworkPolicy
import com.aistudio.netgate.service.policy.NetworkPolicyEngine
import com.aistudio.netgate.service.policy.NetworkPolicyEngine.SafeRewriteEvaluation
import com.aistudio.netgate.service.policy.PolicyContext
import com.aistudio.netgate.service.policy.PolicyDecision
import java.net.InetAddress

/**
 * The single DNS processing pipeline.
 *
 * ```
 * parse (DnsPacketParser) → policy (NetworkPolicyEngine) → block / QUIC downgrade
 *      → SafeSearch rewrite → transport (DnsTransportManager) → response (DnsResponseBuilder)
 * ```
 *
 * The engine is deliberately side-effect free: it returns a [DnsOutcome] and the owning
 * `NetGateVpnService` applies counters, DNS logs, connection monitoring and the TUN write in
 * the same order as before the refactor. Domain filtering is *not* reimplemented here — every
 * allow/block/rewrite decision comes from the existing policy package.
 */
class DnsEngine(
    private val transportManager: DnsTransportManager = DnsTransportManager(),
    private val responder: DnsResponseBuilder = DnsResponseBuilder,
    private val singleFlight: DnsSingleFlight = DnsSingleFlight()
) {

    /** Follower-wait evidence for [singleFlight]; diagnostics only. */
    fun singleFlightStats(): DnsSingleFlightStats = singleFlight.stats()

    /** Parses an intercepted UDP/53 packet; returns null for non-DNS or malformed traffic. */
    fun parseUdpQuery(packet: ByteArray, length: Int): ParsedDnsQuery? {
        return DnsPacketParser.parseUdpDnsQuery(packet, length)
    }

    /** Builds the immediate RST used to defeat DoH/DoT connections to routed resolver IPs. */
    fun buildTcpReset(packet: ByteArray, length: Int): ByteArray? {
        return DnsResponseBuilder.buildTcpResetPacket(packet, length)
    }

    /** Builds the NXDOMAIN packet returned for blocked queries. */
    fun buildBlockedResponse(query: ParsedDnsQuery): ByteArray {
        return responder.buildBlockedDnsResponsePacket(query)
    }

    /** Builds a single-question A/AAAA query payload with a fresh transaction ID. */
    fun buildQueryPayload(
        domain: String,
        qType: Int,
        transactionId: Int = (System.nanoTime() and 0xFFFFL).toInt()
    ): ByteArray = DnsResponseBuilder.buildQueryPayload(domain, qType, transactionId)

    /**
     * Resolves [domain] to addresses through the standard transport chain, IPv4 first.
     *
     * A numeric literal is returned directly. Otherwise an A query is tried, then AAAA when A
     * yields nothing usable. [isPoisoned] lets the owner reject a forged answer set (the VPN's
     * anti-poison guard) before its records are converted; rejecting it falls through to the next
     * family, and an empty result means the caller's system-resolver fallback should run.
     */
    fun resolveAddresses(
        domain: String,
        resolutionContext: DnsResolutionContext,
        isPoisoned: (List<String>) -> Boolean = { false }
    ): List<InetAddress> {
        val clean = domain.trim().trimEnd('.').removeSurrounding("[", "]")
        if (clean.isEmpty()) return emptyList()
        if (isIpLiteral(clean)) {
            return runCatching { listOf(InetAddress.getByName(clean)) }.getOrDefault(emptyList())
        }
        val ipv4 = resolveRecordAddresses(clean, DnsRecordType.A, resolutionContext, isPoisoned)
        if (ipv4.isNotEmpty()) return ipv4
        return resolveRecordAddresses(clean, DnsRecordType.AAAA, resolutionContext, isPoisoned)
    }

    private fun resolveRecordAddresses(
        domain: String,
        qType: Int,
        resolutionContext: DnsResolutionContext,
        isPoisoned: (List<String>) -> Boolean
    ): List<InetAddress> {
        val payload = buildQueryPayload(domain, qType)
        val response = transportManager.resolve(payload, domain, resolutionContext).payload
            ?: return emptyList()
        val ips = DnsPacketParser.extractResolvedIpsFromDnsResponse(response)
        if (ips.isEmpty() || isPoisoned(ips)) return emptyList()
        return ips.mapNotNull { runCatching { InetAddress.getByName(it) }.getOrNull() }
    }

    private fun isIpLiteral(host: String): Boolean {
        if (':' in host) return true
        val parts = host.split('.')
        return parts.size == 4 && parts.all { part ->
            val n = part.toIntOrNull()
            n != null && n in 0..255
        }
    }

    private fun recordRewriteDiagnostic(
        result: SafeRewriteResult,
        queriedHost: String,
        state: FamilyRewriteDiagnosticState,
        reason: String
    ) {
        FamilyRewriteDiagnosticsHub.record(
            providerId = result.providerId.ifBlank { null },
            providerName = result.providerName.ifBlank { null },
            selectedMode = result.selectedMode.ifBlank { "OFF" },
            sourceHostname = result.sourceHostname.ifBlank { queriedHost },
            aliasDomain = result.aliasDomain,
            state = state,
            reason = reason,
            path = "DNS"
        )
    }

    /**
     * Runs one intercepted query through the pipeline.
     *
     * @param quicDowngradeEnabled true when DPI bypass is active and QUIC blocking is enabled.
     */
    fun process(
        query: ParsedDnsQuery,
        policy: NetworkPolicy,
        policyContext: PolicyContext,
        resolutionContext: DnsResolutionContext,
        quicDowngradeEnabled: Boolean,
        dnsCacheEnabled: Boolean = false
    ): DnsOutcome {
        return runCatching {
            processUnsafe(
                query, policy, policyContext, resolutionContext, quicDowngradeEnabled, dnsCacheEnabled
            )
        }.getOrDefault(DnsOutcome.Dropped)
    }

    private fun processUnsafe(
        query: ParsedDnsQuery,
        policy: NetworkPolicy,
        policyContext: PolicyContext,
        resolutionContext: DnsResolutionContext,
        quicDowngradeEnabled: Boolean,
        dnsCacheEnabled: Boolean
    ): DnsOutcome {
        val decision = NetworkPolicyEngine.evaluate(
            rawDomain = query.domain,
            context = policyContext,
            policy = policy
        )

        if (decision is PolicyDecision.Block) {
            return DnsOutcome.Blocked(
                category = decision.category,
                reason = decision.reason,
                responsePacket = responder.buildBlockedDnsResponsePacket(query),
                filterListName = decision.filterListName,
                blockReason = decision.blockReason,
                latencyMicros = decision.lookupLatencyMicros,
                provenance = decision.provenance,
                evidence = decision.evidence
            )
        }

        val allow = decision as? PolicyDecision.Allow
        val isWhitelisted = allow?.isWhitelisted ?: false
        val isPassthrough = allow?.isPassthrough ?: false
        val lookupLatencyMicros = allow?.lookupLatencyMicros ?: 0L
        val decisionEvidence = allow?.evidence

        // Strip HTTP/3 QUIC SVCB/HTTPS records so browsers downgrade onto TLS/TCP for SNI DPI bypass.
        if (!isWhitelisted &&
            quicDowngradeEnabled &&
            DnsPacketParser.extractQueryType(query) == DnsRecordType.SVCB_HTTPS
        ) {
            return DnsOutcome.QuicDowngraded(
                responsePacket = responder.buildNoDataDnsResponsePacket(query),
                evidence = decisionEvidence
            )
        }

        // The decision above already resolved the website rules for this exact host, so the
        // safe-search rewrite reuses that answer instead of walking them again.
        val rewriteEvaluation = NetworkPolicyEngine.evaluateSafeRewrite(
            rawHost = query.domain,
            context = policyContext,
            policy = policy,
            isWhitelisted = isWhitelisted,
            isPassthrough = isPassthrough
        )
        val safeRewrite = when (rewriteEvaluation) {
            is SafeRewriteEvaluation.Selected -> rewriteEvaluation.result
            is SafeRewriteEvaluation.Skipped -> {
                val skipped = rewriteEvaluation.resolution
                if (skipped.state != null) {
                    FamilyRewriteDiagnosticsHub.record(
                        providerId = skipped.providerId,
                        providerName = skipped.providerName,
                        selectedMode = skipped.selectedMode,
                        sourceHostname = skipped.sourceHostname,
                        aliasDomain = null,
                        state = skipped.state,
                        reason = skipped.reason,
                        path = "DNS"
                    )
                }
                null
            }
            SafeRewriteEvaluation.None -> null
        }

        if (safeRewrite != null) {
            recordRewriteDiagnostic(safeRewrite, query.domain, FamilyRewriteDiagnosticState.POLICY_SELECTED, safeRewrite.decisionReason.ifBlank { "Policy selected rewrite alias" })
            val rewrittenQuery = responder.buildRewrittenQueryPayload(query, safeRewrite.aliasDomain)
            if (rewrittenQuery != null) {
                recordRewriteDiagnostic(safeRewrite, query.domain, FamilyRewriteDiagnosticState.REWRITE_ATTEMPTED, "DNS alias query built")
                val aliasResolution = transportManager.resolve(
                    dnsPayload = rewrittenQuery,
                    domain = safeRewrite.aliasDomain,
                    context = resolutionContext
                )
                val aliasResponse = aliasResolution.payload
                if (aliasResponse != null) {
                    val rewrittenAnswer = responder.buildRewrittenAnswerPayload(query, aliasResponse)
                    if (rewrittenAnswer != null) {
                        recordRewriteDiagnostic(safeRewrite, query.domain, FamilyRewriteDiagnosticState.REWRITE_CONFIRMED, "DNS alias answer rebuilt for the original question")
                        return DnsOutcome.SafeRewrite(
                            responsePacket = responder.buildDnsResponsePacket(query, rewrittenAnswer),
                            label = safeRewrite.label,
                            aliasDomain = safeRewrite.aliasDomain,
                            antiPoisonTrips = aliasResolution.antiPoisonTrips,
                            latencyMicros = lookupLatencyMicros,
                            providerId = safeRewrite.providerId,
                            providerName = safeRewrite.providerName,
                            selectedMode = safeRewrite.selectedMode,
                            sourceHostname = safeRewrite.sourceHostname,
                            decisionReason = safeRewrite.decisionReason,
                            evidence = decisionEvidence
                        )
                    }
                }
            }
            recordRewriteDiagnostic(safeRewrite, query.domain, FamilyRewriteDiagnosticState.REWRITE_FAILED_FALLBACK, "Alias rewrite did not produce an answer; normal DNS path used")
            // A failed rewrite falls through to the normal upstream path, as before.
        }

        // Only the plain upstream-forward path is cacheable: every block, rewrite and QUIC
        // downgrade returned above, so those outcomes can neither fill nor read the cache.
        val queryType = DnsPacketParser.extractQueryType(query)
        val cacheable = dnsCacheEnabled && queryType != DnsRecordType.SVCB_HTTPS
        if (cacheable) {
            // The stored answer carries the transaction ID of the query that filled it.
            val cached = DnsResponseCache.getForQuery(
                qname = query.domain,
                qtype = queryType,
                queryPayload = query.dnsPayload,
                nowMs = System.currentTimeMillis()
            )
            if (cached != null) {
                val rebound = cached
                // Prefer a non-expired alias observation. Parsing the cached payload only
                // reports its records; it does not refresh the alias cache or extend TTLs.
                val aliasObservation = CnameAliasCache.get(query.domain)
                    ?: CnameChainParser.observe(rebound, query.domain)
                return DnsOutcome.Answered(
                    responsePacket = responder.buildDnsResponsePacket(query, rebound),
                    upstreamPayload = rebound,
                    transportLabel = "DNS cache",
                    isPassthrough = isPassthrough,
                    latencyMicros = lookupLatencyMicros,
                    cnameObservation = aliasObservation,
                    evidence = decisionEvidence
                )
            }
        }

        // Duplicate bursts for one question share a single transport-chain run. The answer comes
        // back rebound to this query's transaction ID, so the response below is built per client.
        val upstream = singleFlight.resolve(query.dnsPayload) {
            transportManager.resolve(
                dnsPayload = query.dnsPayload,
                domain = query.domain,
                context = resolutionContext
            )
        }
        val upstreamPayload = upstream.payload ?: return DnsOutcome.Dropped

        // A forged/poisoned answer never taught the cache anything, and a TTL-less answer is
        // skipped by the cache itself.
        if (cacheable && upstream.antiPoisonTrips == 0) {
            DnsResponseCache.put(
                qname = query.domain,
                qtype = queryType,
                responsePayload = upstreamPayload,
                nowMs = System.currentTimeMillis()
            )
        }

        val cnameObservation = CnameChainParser.observe(upstreamPayload, query.domain)
        CnameAliasCache.put(query.domain, cnameObservation)
        return DnsOutcome.Answered(
            responsePacket = responder.buildDnsResponsePacket(query, upstreamPayload),
            upstreamPayload = upstreamPayload,
            transportLabel = upstream.label,
            isPassthrough = isPassthrough,
            antiPoisonTrips = upstream.antiPoisonTrips,
            latencyMicros = lookupLatencyMicros,
            cnameObservation = cnameObservation,
            evidence = decisionEvidence
        )
    }
}
