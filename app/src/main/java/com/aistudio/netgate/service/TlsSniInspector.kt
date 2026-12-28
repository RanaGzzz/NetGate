package com.aistudio.netgate.service

import com.aistudio.netgate.data.model.AdBlockProvenance
import com.aistudio.netgate.data.model.AdBlockReason
import com.aistudio.netgate.data.model.AdRuleSource
import com.aistudio.netgate.data.model.RuleScope
import com.aistudio.netgate.data.model.WebsiteFilterMode
import com.aistudio.netgate.service.policy.AdultContentFilterEvaluator
import com.aistudio.netgate.service.policy.DomainNormalizer
import com.aistudio.netgate.service.policy.NetworkPolicy
import com.aistudio.netgate.service.policy.PolicyContext
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong

enum class TlsSniInspectionStatus {
    NOT_TLS,
    NO_SNI,
    ALLOWED,
    BLOCKED,
    INCOMPLETE,
    UNSUPPORTED
}

data class TlsSniInspection(
    val host: String?,
    val status: TlsSniInspectionStatus,
    val ipVersion: Int = 0,
    val protocol: String = "",
    val evidence: String = "",
    val appPackage: String = "",
    val blockReason: AdBlockReason = AdBlockReason.NONE,
    val provenance: AdBlockProvenance = AdBlockProvenance.UNKNOWN,
    val filterListName: String = "",
    val matchedRuleDomain: String = "",
    val latencyMicros: Long = 0L,
    val allowReason: String = ""
)

data class TlsSniFlowKey(
    val srcIp: String,
    val dstIp: String,
    val srcPort: Int,
    val dstPort: Int
)

data class TlsSniFlowState(
    val host: String?,
    val status: TlsSniInspectionStatus,
    val firstSeenMillis: Long,
    var lastSeenMillis: Long,
    var diagnosticEmitted: Boolean = false,
    var sniDiagnosticEmitted: Boolean = false,
    var sniDiagnosticStatus: TlsSniInspectionStatus? = null,
    // Set when a blocked flow is confirmed for enforcement. Kept across non-SNI packets
    // (for example TCP ACKs) of the same flow so they can be suppressed; cleared on expiry.
    val confirmedBlockedHost: String? = null
)

object TlsSniInspector {

    const val MAX_FLOW_STATES = 1024
    const val FLOW_EXPIRY_MILLIS = 30_000L
    private const val EXPIRE_SWEEP_INTERVAL_MILLIS = 5_000L

    private val flowStates = ConcurrentHashMap<String, TlsSniFlowState>()
    private val flowSequence = AtomicLong(0L)
    private var lastExpireSweepMillis = Long.MIN_VALUE

    fun inspectPacket(
        packet: ByteArray,
        length: Int,
        snapshot: AdBlockMatcherSnapshot? = AdBlockFilterEngine.currentMatcherSnapshot(),
        blockedDomains: Set<String> = emptySet(),
        exceptionDomains: Set<String> = emptySet(),
        appPackage: String? = null,
        isEssentialPassthroughEnabled: Boolean = false,
        policy: NetworkPolicy? = null,
        @Suppress("UNUSED_PARAMETER") nowMillis: Long = System.currentTimeMillis()
    ): TlsSniInspection {
        val parsed = parseSniPacket(packet, length)
        return completeInspection(
            parsed,
            snapshot,
            blockedDomains,
            exceptionDomains,
            appPackage,
            isEssentialPassthroughEnabled,
            policy
        )
    }

    /**
     * Parses one packet without matching a rule. The caller resolves the exact app owner from
     * [TlsSniInspection.host] and then calls [completeInspection] once. This keeps one parse and
     * one host match per packet, also when app-specific rules are present.
     */
    internal fun parseSniPacket(packet: ByteArray, length: Int): TlsSniInspection {
        if (length <= 0 || length > packet.size) {
            return TlsSniInspection(null, TlsSniInspectionStatus.UNSUPPORTED, evidence = "Invalid packet length.")
        }

        val header = IpHeaderView()
        if (!TunPacketInspector.parseIpHeader(packet, length, header)) {
            return TlsSniInspection(null, TlsSniInspectionStatus.UNSUPPORTED, evidence = "Not an IP packet.")
        }
        if (header.version == 4) {
            val flagsAndOffset = ((packet[6].toInt() and 0xFF) shl 8) or (packet[7].toInt() and 0xFF)
            val moreFragments = (flagsAndOffset and 0x2000) != 0
            val fragmentOffset = flagsAndOffset and 0x1FFF
            if (moreFragments || fragmentOffset != 0) {
                return TlsSniInspection(null, TlsSniInspectionStatus.UNSUPPORTED, ipVersion = 4, protocol = TunPacketInspector.protocolName(header.protocol), evidence = "IPv4 fragments are not inspected.")
            }
        }
        if (header.protocol != TunPacketInspector.IPPROTO_TCP) {
            return TlsSniInspection(null, TlsSniInspectionStatus.UNSUPPORTED, ipVersion = header.version, protocol = TunPacketInspector.protocolName(header.protocol), evidence = "Not TCP.")
        }

        val ipHeaderLen = header.headerLength
        val ipTotalLen = header.totalLength.coerceAtMost(length)
        if (ipTotalLen < ipHeaderLen) {
            return TlsSniInspection(null, TlsSniInspectionStatus.INCOMPLETE, ipVersion = header.version, protocol = "TCP", evidence = "Truncated IP packet.")
        }
        // Cheaply reject non-TLS TCP payloads before copying the TCP segment or TLS payload.
        val tcpDataOffset = if (ipHeaderLen + 13 < ipTotalLen) (packet[ipHeaderLen + 12].toInt() ushr 4) and 0x0F else 0
        val tcpHeaderLen = tcpDataOffset * 4
        if (tcpHeaderLen in 20..(ipTotalLen - ipHeaderLen) && ipHeaderLen + tcpHeaderLen < ipTotalLen) {
            val firstPayload = packet[ipHeaderLen + tcpHeaderLen].toInt() and 0xFF
            if (firstPayload != 0x16) {
                return TlsSniInspection(null, TlsSniInspectionStatus.NOT_TLS, ipVersion = header.version, protocol = "TCP", evidence = "Not a TLS ClientHello.")
            }
        }
        val tcpSegment = packet.copyOfRange(ipHeaderLen, ipTotalLen)
        return parseTcpSegment(tcpSegment, header.version)
    }

    /**
     * Matches the host of a parsed inspection once, using [appPackage] for app-specific rule
     * precedence. Non-ClientHello results pass through unchanged.
     */
    internal fun completeInspection(
        parsed: TlsSniInspection,
        snapshot: AdBlockMatcherSnapshot? = AdBlockFilterEngine.currentMatcherSnapshot(),
        blockedDomains: Set<String> = emptySet(),
        exceptionDomains: Set<String> = emptySet(),
        appPackage: String? = null,
        isEssentialPassthroughEnabled: Boolean = false,
        policy: NetworkPolicy? = null
    ): TlsSniInspection {
        val host = parsed.host
        if (host.isNullOrBlank() ||
            (parsed.status != TlsSniInspectionStatus.BLOCKED && parsed.status != TlsSniInspectionStatus.ALLOWED)
        ) {
            return parsed
        }
        val match = matchHost(
            host,
            snapshot,
            blockedDomains,
            exceptionDomains,
            appPackage,
            isEssentialPassthroughEnabled,
            policy
        )
        return parsed.copy(
            status = if (match.isBlocked) TlsSniInspectionStatus.BLOCKED else TlsSniInspectionStatus.ALLOWED,
            evidence = if (match.isBlocked) "Direct TLS SNI matched an AdBlock rule." else "Direct TLS SNI is allowed.",
            appPackage = appPackage.orEmpty(),
            blockReason = match.blockReason,
            provenance = match.provenance,
            filterListName = if (match.isBlocked) match.filterListTitle else "",
            matchedRuleDomain = match.matchedRuleDomain,
            latencyMicros = match.latencyMicros,
            allowReason = match.allowReason
        )
    }

    fun inspectTcpPayload(
        payload: ByteArray,
        length: Int = payload.size,
        snapshot: AdBlockMatcherSnapshot? = AdBlockFilterEngine.currentMatcherSnapshot(),
        blockedDomains: Set<String> = emptySet(),
        exceptionDomains: Set<String> = emptySet(),
        appPackage: String? = null,
        isEssentialPassthroughEnabled: Boolean = false,
        policy: NetworkPolicy? = null
    ): TlsSniInspection {
        val safeLen = length.coerceIn(0, payload.size)
        val tcpSegment = payload.copyOfRange(0, safeLen)
        val parsed = parseTcpSegment(tcpSegment, 0)
        return completeInspection(
            parsed,
            snapshot,
            blockedDomains,
            exceptionDomains,
            appPackage,
            isEssentialPassthroughEnabled,
            policy
        )
    }

    private fun parseTcpSegment(tcpSegment: ByteArray, ipVersion: Int): TlsSniInspection {
        if (tcpSegment.size < 20) {
            return TlsSniInspection(null, TlsSniInspectionStatus.INCOMPLETE, ipVersion = ipVersion, protocol = "TCP", evidence = "TCP header is incomplete.")
        }
        val tcpDataOffset = (tcpSegment[12].toInt() ushr 4) and 0x0F
        val tcpHeaderLen = tcpDataOffset * 4
        if (tcpHeaderLen < 20 || tcpHeaderLen > tcpSegment.size) {
            return TlsSniInspection(null, TlsSniInspectionStatus.INCOMPLETE, ipVersion = ipVersion, protocol = "TCP", evidence = "TCP data offset is invalid.")
        }
        val tlsPayload = tcpSegment.copyOfRange(tcpHeaderLen, tcpSegment.size)
        if (tlsPayload.isEmpty()) {
            return TlsSniInspection(null, TlsSniInspectionStatus.NOT_TLS, ipVersion = ipVersion, protocol = "TCP", evidence = "No TCP payload.")
        }

        val hello = DpiBypassEngine.parseTlsClientHello(tlsPayload, tlsPayload.size)
        if (hello == null) {
            return if (tlsPayload[0].toInt() and 0xFF == 0x16) {
                TlsSniInspection(null, TlsSniInspectionStatus.INCOMPLETE, ipVersion = ipVersion, protocol = "TCP", evidence = "TLS ClientHello is incomplete or fragmented.")
            } else {
                TlsSniInspection(null, TlsSniInspectionStatus.NOT_TLS, ipVersion = ipVersion, protocol = "TCP", evidence = "Not a TLS ClientHello.")
            }
        }

        val host = hello.sniHost?.trim()?.trimEnd('.')?.lowercase()
        if (host.isNullOrEmpty()) {
            return TlsSniInspection(null, TlsSniInspectionStatus.NO_SNI, ipVersion = ipVersion, protocol = "TCP", evidence = "TLS ClientHello has no SNI.")
        }

        // Provisional allowed state until completeInspection matches the host once.
        return TlsSniInspection(
            host = host,
            status = TlsSniInspectionStatus.ALLOWED,
            ipVersion = ipVersion,
            protocol = "TCP",
            evidence = "Direct TLS SNI is allowed."
        )
    }

    /**
     * Applies exact app attribution to an inspection that was already parsed without an app
     * package. Re-runs only the host match (never the packet parse) and only when the snapshot
     * carries app-specific custom rules; otherwise the decision cannot differ and only the
     * attribution field is filled in. Preserves match precedence and provenance.
     */
    fun reEvaluateWithAppPackage(
        inspection: TlsSniInspection,
        appPackage: String?,
        snapshot: AdBlockMatcherSnapshot? = AdBlockFilterEngine.currentMatcherSnapshot(),
        blockedDomains: Set<String> = emptySet(),
        exceptionDomains: Set<String> = emptySet(),
        isEssentialPassthroughEnabled: Boolean = false,
        policy: NetworkPolicy? = null
    ): TlsSniInspection {
        if (appPackage == null) return inspection
        val host = inspection.host
        if (host.isNullOrBlank() ||
            (inspection.status != TlsSniInspectionStatus.BLOCKED && inspection.status != TlsSniInspectionStatus.ALLOWED)
        ) {
            return inspection
        }
        val hasRulesForApp = snapshot?.let {
            it.customAppAllowedDomains.containsKey(appPackage) ||
                it.customAppBlockedDomains.containsKey(appPackage)
        } == true
        if (!hasRulesForApp) return inspection.copy(appPackage = appPackage)
        val match = matchHost(
            host,
            snapshot,
            blockedDomains,
            exceptionDomains,
            appPackage,
            isEssentialPassthroughEnabled,
            policy
        )
        return inspection.copy(
            status = if (match.isBlocked) TlsSniInspectionStatus.BLOCKED else TlsSniInspectionStatus.ALLOWED,
            evidence = if (match.isBlocked) "Direct TLS SNI matched an AdBlock rule." else "Direct TLS SNI is allowed.",
            appPackage = appPackage,
            blockReason = match.blockReason,
            provenance = match.provenance,
            filterListName = if (match.isBlocked) match.filterListTitle else "",
            matchedRuleDomain = match.matchedRuleDomain,
            latencyMicros = match.latencyMicros,
            allowReason = match.allowReason
        )
    }

    fun extractSni(packet: ByteArray, length: Int): String? {
        val inspection = inspectPacket(packet, length, snapshot = null)
        return inspection.host
    }

    fun extractSniFromTcpPayload(payload: ByteArray, length: Int = payload.size): String? {
        val inspection = inspectTcpPayload(payload, length, snapshot = null)
        return inspection.host
    }

    fun isBlockedHost(
        host: String,
        snapshot: AdBlockMatcherSnapshot? = AdBlockFilterEngine.currentMatcherSnapshot(),
        blockedDomains: Set<String> = emptySet(),
        exceptionDomains: Set<String> = emptySet(),
        appPackage: String? = null,
        isEssentialPassthroughEnabled: Boolean = true,
        policy: NetworkPolicy? = null
    ): Boolean = matchHost(
        host,
        snapshot,
        blockedDomains,
        exceptionDomains,
        appPackage,
        isEssentialPassthroughEnabled,
        policy
    ).isBlocked

    fun matchHost(
        host: String,
        snapshot: AdBlockMatcherSnapshot? = AdBlockFilterEngine.currentMatcherSnapshot(),
        blockedDomains: Set<String> = emptySet(),
        exceptionDomains: Set<String> = emptySet(),
        appPackage: String? = null,
        isEssentialPassthroughEnabled: Boolean = true,
        policy: NetworkPolicy? = null
    ): AdLookupResult {
        val normalized = DomainNormalizer.normalizeHost(host)
        if (normalized.isEmpty()) return AdLookupResult(isBlocked = false)
        // Anti-DoH canaries use the DNS classifier and stay ahead of website rules and
        // essential passthrough, matching NetworkPolicyEngine.evaluate.
        if (DnsPacketFilter.isInternalBypassCanary(normalized)) {
            return AdLookupResult(
                isBlocked = true,
                matchedRuleDomain = normalized,
                filterListTitle = "DoH Bypass Canary",
                provenance = AdBlockProvenance(
                    source = AdRuleSource.BUILTIN_CORE,
                    matchedRuleDomain = normalized,
                    ruleIdentifier = "doh_bypass_canary"
                )
            )
        }
        // Website BLOCK and whitelist lockdown take precedence over essential passthrough,
        // matching NetworkPolicyEngine.evaluate. A website ALLOW skips the ad matcher below.
        val websiteRule = policy?.resolveNormalizedRule(normalized)
        val websiteAction = websiteRule?.action
        val isWhitelisted = websiteAction == NetworkPolicy.ResolvedRuleAction.ALLOW
        if (!isWhitelisted && policy != null && policy.websiteFilterMode != WebsiteFilterMode.OFF) {
            val isBlockedByMode = when (policy.websiteFilterMode) {
                WebsiteFilterMode.OFF -> false
                WebsiteFilterMode.BLOCKLIST -> websiteAction == NetworkPolicy.ResolvedRuleAction.BLOCK
                WebsiteFilterMode.WHITELIST_ONLY -> true
            }
            if (isBlockedByMode) {
                val isLockdown = policy.websiteFilterMode == WebsiteFilterMode.WHITELIST_ONLY
                val matchedDomain = websiteRule?.matchedDomain.orEmpty()
                return AdLookupResult(
                    isBlocked = true,
                    matchedRuleDomain = matchedDomain,
                    filterListTitle = "Custom Website Rule",
                    blockReason = AdBlockReason.CUSTOM_RULE,
                    provenance = if (isLockdown) {
                        AdBlockProvenance(
                            source = AdRuleSource.CUSTOM_RULE,
                            ruleIdentifier = "whitelist_lockdown",
                            ruleScope = RuleScope.GLOBAL
                        )
                    } else {
                        AdBlockProvenance(
                            source = AdRuleSource.CUSTOM_RULE,
                            matchedRuleDomain = matchedDomain,
                            ruleIdentifier = "website_block_rule",
                            ruleScope = RuleScope.GLOBAL
                        )
                    },
                    allowReason = ""
                )
            }
        }
        // Essential-service passthrough must win over the optional legacy blockedDomains set
        // only while the policy preference enables it.
        val matcher = snapshot
        if (isEssentialPassthroughEnabled &&
            (matcher ?: AdBlockMatcherSnapshot.EMPTY).isEssentialPassthrough(normalized)
        ) {
            return AdLookupResult(isBlocked = false, allowReason = "Essential passthrough")
        }
        if (isWhitelisted) {
            return AdLookupResult(isBlocked = false, allowReason = "Website allow rule")
        }
        if (policy != null && policy.isYoutubeAdBlockEnabled &&
            AdBlockFilterEngine.isYoutubeAdDomain(normalized)
        ) {
            return AdLookupResult(
                isBlocked = true,
                matchedRuleDomain = normalized,
                filterListTitle = "YouTube Ad Blocker",
                blockReason = AdBlockReason.ADS,
                provenance = AdBlockProvenance(
                    source = AdRuleSource.YOUTUBE_RULE,
                    matchedRuleDomain = normalized,
                    ruleIdentifier = "youtube_domain"
                )
            )
        }
        val normalizedExceptions = exceptionDomains.map { DomainNormalizer.normalizeHost(it) }.toSet()
        val normalizedBlocked = blockedDomains.map { DomainNormalizer.normalizeHost(it) }.toSet()
        var directCandidate = normalized
        while (true) {
            if (directCandidate in normalizedExceptions) {
                return AdLookupResult(isBlocked = false, allowReason = "Filter exception")
            }
            if (directCandidate in normalizedBlocked) {
                return AdLookupResult(
                    isBlocked = true,
                    matchedRuleDomain = directCandidate,
                    filterListTitle = "Direct TLS SNI Rule",
                    blockReason = AdBlockReason.ADS,
                    provenance = AdBlockProvenance.UNKNOWN,
                    allowReason = ""
                )
            }
            val dotIdx = directCandidate.indexOf('.')
            if (dotIdx < 0 || dotIdx == directCandidate.lastIndex) break
            directCandidate = directCandidate.substring(dotIdx + 1)
        }
        val adResult = matcher?.matchBlockedRule(normalized, appPackage)
            ?: AdLookupResult(isBlocked = false)
        if (adResult.isBlocked) return adResult
        if (policy != null) {
            val adultResult = AdultContentFilterEvaluator.evaluate(
                normalized,
                PolicyContext.forFirewall(appPackage = appPackage, protocol = "TLS SNI"),
                policy
            )
            val adultBlock = adultResult.blockDecision
            if (adultBlock != null) {
                return AdLookupResult(
                    isBlocked = true,
                    matchedRuleDomain = adultResult.matchedRuleDomain,
                    filterListTitle = adultResult.filterListName,
                    blockReason = adultResult.blockReason,
                    latencyMicros = adultBlock.lookupLatencyMicros,
                    provenance = adultResult.provenance
                )
            }
        }
        return adResult
    }

    fun flowKey(packet: ByteArray, length: Int): TlsSniFlowKey? {
        val header = IpHeaderView()
        if (!TunPacketInspector.parseIpHeader(packet, length, header)) return null
        return flowKey(packet, length, header)
    }

    /**
     * Flow key using an already parsed [header] so the read loops do not parse the IP header
     * again. Reads the TCP ports and address bytes in place; it never copies the TCP segment.
     */
    internal fun flowKey(packet: ByteArray, length: Int, header: IpHeaderView): TlsSniFlowKey? {
        if (!header.isValid || length < 0 || length > packet.size) return null
        val totalLength = header.totalLength
        if (totalLength > length || header.headerLength > totalLength) return null
        val tcpOffset = header.headerLength
        if (tcpOffset + 4 > totalLength) return null
        val srcPort = ((packet[tcpOffset].toInt() and 0xFF) shl 8) or (packet[tcpOffset + 1].toInt() and 0xFF)
        val dstPort = ((packet[tcpOffset + 2].toInt() and 0xFF) shl 8) or (packet[tcpOffset + 3].toInt() and 0xFF)
        return TlsSniFlowKey(
            srcIp = formatAddress(packet, header.srcIpOffset, header.ipAddressLength),
            dstIp = formatAddress(packet, header.dstIpOffset, header.ipAddressLength),
            srcPort = srcPort,
            dstPort = dstPort
        )
    }

    /**
     * Formats an address the same way the old byte-copy + joinToString path did: dotted decimal
     * for IPv4, and the dotted byte string for IPv6, so the flow identity stays identical.
     */
    private fun formatAddress(packet: ByteArray, offset: Int, addressLength: Int): String {
        val builder = StringBuilder(addressLength * 4)
        for (i in 0 until addressLength) {
            if (i > 0) builder.append('.')
            builder.append(packet[offset + i].toInt() and 0xFF)
        }
        return builder.toString()
    }

    fun recordFlow(
        key: TlsSniFlowKey,
        inspection: TlsSniInspection,
        nowMillis: Long = System.currentTimeMillis()
    ): Boolean {
        synchronized(flowStates) {
            expireFlowsIfDueLocked(nowMillis)
            val flowId = "${key.srcIp}|${key.srcPort}->${key.dstIp}|${key.dstPort}"
            val existing = lookupUnexpiredLocked(flowId, nowMillis)
            if (existing != null && existing.host == inspection.host && existing.diagnosticEmitted) {
                existing.lastSeenMillis = nowMillis
                return false
            }
            evictOldestLocked()
            flowStates[flowId] = TlsSniFlowState(
                host = inspection.host,
                status = inspection.status,
                firstSeenMillis = existing?.firstSeenMillis ?: nowMillis,
                lastSeenMillis = nowMillis,
                diagnosticEmitted = inspection.status == TlsSniInspectionStatus.BLOCKED,
                confirmedBlockedHost = if (inspection.status == TlsSniInspectionStatus.BLOCKED) {
                    inspection.host?.takeIf { it.isNotBlank() }
                } else {
                    null
                }
            )
            flowSequence.incrementAndGet()
            return true
        }
    }

    fun shouldEmitDiagnostic(
        key: TlsSniFlowKey,
        inspection: TlsSniInspection,
        nowMillis: Long = System.currentTimeMillis()
    ): Boolean {
        synchronized(flowStates) {
            expireFlowsIfDueLocked(nowMillis)
            val flowId = "${key.srcIp}|${key.srcPort}->${key.dstIp}|${key.dstPort}"
            val existing = lookupUnexpiredLocked(flowId, nowMillis)
            if (existing != null && existing.host == inspection.host && existing.diagnosticEmitted) {
                existing.lastSeenMillis = nowMillis
                return false
            }
            return inspection.status == TlsSniInspectionStatus.BLOCKED
        }
    }

    /**
     * Atomically checks and marks a blocked flow so only one diagnostic/enforcement event is emitted.
     */
    fun tryEmitDiagnostic(
        key: TlsSniFlowKey,
        inspection: TlsSniInspection,
        nowMillis: Long = System.currentTimeMillis()
    ): Boolean {
        synchronized(flowStates) {
            expireFlowsIfDueLocked(nowMillis)
            val flowId = "${key.srcIp}|${key.srcPort}->${key.dstIp}|${key.dstPort}"
            val existing = lookupUnexpiredLocked(flowId, nowMillis)
            if (existing != null && existing.host == inspection.host && existing.diagnosticEmitted) {
                existing.lastSeenMillis = nowMillis
                return false
            }
            if (inspection.status != TlsSniInspectionStatus.BLOCKED) {
                return false
            }
            evictOldestLocked()
            val sameHost = existing != null && existing.host == inspection.host
            flowStates[flowId] = TlsSniFlowState(
                host = inspection.host,
                status = inspection.status,
                firstSeenMillis = existing?.firstSeenMillis ?: nowMillis,
                lastSeenMillis = nowMillis,
                diagnosticEmitted = true,
                sniDiagnosticEmitted = if (sameHost) existing.sniDiagnosticEmitted else false,
                sniDiagnosticStatus = if (sameHost) existing.sniDiagnosticStatus else null,
                confirmedBlockedHost = inspection.host?.takeIf { it.isNotBlank() }
            )
            flowSequence.incrementAndGet()
            return true
        }
    }

    /**
     * Atomically checks and marks a flow so one SNI diagnostic event is emitted per meaningful
     * inspection outcome. This is independent of enforcement deduplication.
     */
    fun tryEmitSniDiagnostic(
        key: TlsSniFlowKey,
        inspection: TlsSniInspection,
        nowMillis: Long = System.currentTimeMillis()
    ): Boolean {
        synchronized(flowStates) {
            expireFlowsIfDueLocked(nowMillis)
            val flowId = "${key.srcIp}|${key.srcPort}->${key.dstIp}|${key.dstPort}"
            val existing = lookupUnexpiredLocked(flowId, nowMillis)
            if (existing != null && existing.host == inspection.host &&
                existing.sniDiagnosticEmitted && existing.sniDiagnosticStatus == inspection.status
            ) {
                existing.lastSeenMillis = nowMillis
                return false
            }
            val preservesBlockedConfirmation = when (inspection.status) {
                TlsSniInspectionStatus.NOT_TLS,
                TlsSniInspectionStatus.INCOMPLETE,
                TlsSniInspectionStatus.UNSUPPORTED -> true
                else -> false
            }
            // A confirmed blocked flow keeps its blocked state across non-SNI packets, so the
            // suppression check and retransmitted packets see the same flow state.
            if (existing != null && existing.confirmedBlockedHost != null && preservesBlockedConfirmation) {
                existing.lastSeenMillis = nowMillis
                return false
            }
            // Ordinary non-TLS traffic is not an SNI outcome: do not consume a flow-state slot
            // for a new flow. Existing non-blocked flows still update as before.
            if (existing == null && inspection.status == TlsSniInspectionStatus.NOT_TLS) {
                return false
            }
            evictOldestLocked()
            val sameHost = existing != null && existing.host == inspection.host
            val confirmedBlockedHost = when {
                inspection.status == TlsSniInspectionStatus.BLOCKED ->
                    inspection.host?.takeIf { it.isNotBlank() } ?: existing?.confirmedBlockedHost
                preservesBlockedConfirmation -> existing?.confirmedBlockedHost ?: inspection.host?.takeIf { it.isNotBlank() }
                else -> null
            }
            flowStates[flowId] = TlsSniFlowState(
                host = inspection.host,
                status = inspection.status,
                firstSeenMillis = existing?.firstSeenMillis ?: nowMillis,
                lastSeenMillis = nowMillis,
                diagnosticEmitted = if (sameHost) existing.diagnosticEmitted else false,
                sniDiagnosticEmitted = true,
                sniDiagnosticStatus = inspection.status,
                confirmedBlockedHost = confirmedBlockedHost
            )
            flowSequence.incrementAndGet()
            return true
        }
    }

    /**
     * Returns true when this flow has an unexpired confirmed BLOCKED outcome with a valid blocked
     * hostname. Refreshes the last-seen time of the active blocked flow. Non-SNI packets of the
     * flow keep the confirmation; expiry or a later non-blocked SNI outcome clears it.
     */
    fun isConfirmedBlockedFlow(
        key: TlsSniFlowKey,
        nowMillis: Long = System.currentTimeMillis()
    ): Boolean {
        synchronized(flowStates) {
            expireFlowsIfDueLocked(nowMillis)
            val flowId = "${key.srcIp}|${key.srcPort}->${key.dstIp}|${key.dstPort}"
            val existing = lookupUnexpiredLocked(flowId, nowMillis) ?: return false
            val blockedHost = existing.confirmedBlockedHost
            if (blockedHost.isNullOrBlank()) return false
            existing.lastSeenMillis = nowMillis
            return true
        }
    }

    fun expireFlows(nowMillis: Long = System.currentTimeMillis()) {
        synchronized(flowStates) {
            expireFlowsLocked(nowMillis)
            lastExpireSweepMillis = nowMillis
        }
    }

    /**
     * Removes the entry with the smallest last-seen time when the state map is at capacity.
     * Uses a primitive scan instead of `minByOrNull`, which boxes every `Long` last-seen value.
     * The tie order matches the previous iteration-order behavior.
     */
    private fun evictOldestLocked() {
        if (flowStates.size < MAX_FLOW_STATES) return
        var oldestKey: String? = null
        var oldestLastSeen = Long.MAX_VALUE
        // Only the key iterator is used: ConcurrentHashMap entry iteration allocates one entry
        // object per map entry, which made eviction allocate ~24 KB at full capacity.
        val iterator = flowStates.keys.iterator()
        while (iterator.hasNext()) {
            val key = iterator.next()
            val state = flowStates[key] ?: continue
            val lastSeen = state.lastSeenMillis
            if (lastSeen < oldestLastSeen) {
                oldestLastSeen = lastSeen
                oldestKey = key
            }
        }
        if (oldestKey != null) flowStates.remove(oldestKey)
    }

    /**
     * Runs the full-map expiry scan at most once per [EXPIRE_SWEEP_INTERVAL_MILLIS]. Individual
     * lookups still expire their own entry through [lookupUnexpiredLocked], so an expired flow
     * is never treated as active. Memory stays bounded by [MAX_FLOW_STATES] between sweeps.
     */
    private fun expireFlowsIfDueLocked(nowMillis: Long) {
        val lastSweep = lastExpireSweepMillis
        if (lastSweep != Long.MIN_VALUE && nowMillis >= lastSweep &&
            nowMillis - lastSweep < EXPIRE_SWEEP_INTERVAL_MILLIS
        ) {
            return
        }
        expireFlowsLocked(nowMillis)
        lastExpireSweepMillis = nowMillis
    }

    /** Returns the entry for [flowId], removing it first when it has expired. */
    private fun lookupUnexpiredLocked(flowId: String, nowMillis: Long): TlsSniFlowState? {
        val existing = flowStates[flowId] ?: return null
        if (nowMillis - existing.lastSeenMillis > FLOW_EXPIRY_MILLIS) {
            flowStates.remove(flowId)
            return null
        }
        return existing
    }

    private fun expireFlowsLocked(nowMillis: Long) {
        // Key iteration avoids one ConcurrentHashMap entry object per flow.
        val iterator = flowStates.keys.iterator()
        while (iterator.hasNext()) {
            val key = iterator.next()
            val state = flowStates[key] ?: continue
            if (nowMillis - state.lastSeenMillis > FLOW_EXPIRY_MILLIS) {
                iterator.remove()
            }
        }
    }

    fun flowStateCount(): Int = synchronized(flowStates) { flowStates.size }

    fun clearFlowStates() = synchronized(flowStates) {
        flowStates.clear()
        lastExpireSweepMillis = Long.MIN_VALUE
    }
}

// Compatibility aliases for callers that use different names for the same direct SNI inspection.
typealias DirectTlsSniFilter = TlsSniInspector
typealias DirectTlsSniInspector = TlsSniInspector
typealias SniFilter = TlsSniInspector
typealias TlsSniFilter = TlsSniInspector
