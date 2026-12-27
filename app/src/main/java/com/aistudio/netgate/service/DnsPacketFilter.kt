package com.aistudio.netgate.service

import com.aistudio.netgate.data.local.WebsiteRuleEntity
import com.aistudio.netgate.data.local.WebsiteRuleType
import com.aistudio.netgate.data.model.FamilyProviderCapability
import com.aistudio.netgate.data.model.FamilyProviderRegistry
import com.aistudio.netgate.data.model.WebsiteFilterMode
import com.aistudio.netgate.data.model.YouTubeRestrictedMode
import com.aistudio.netgate.service.dns.DnsPacketParser
import com.aistudio.netgate.service.dns.DnsResponseBuilder
import com.aistudio.netgate.service.policy.DomainNormalizer
import java.net.InetAddress

// The DNS models live in `com.aistudio.netgate.service.dns.DnsModels.kt`. These aliases keep the
// established `com.aistudio.netgate.service.ParsedDnsQuery` / `SafeRewriteResult` names working for
// the VPN service, the policy engine and the existing test suite.
typealias ParsedDnsQuery = com.aistudio.netgate.service.dns.ParsedDnsQuery
typealias SafeRewriteResult = com.aistudio.netgate.service.dns.SafeRewriteResult

/**
 * DNS policy facade.
 *
 * Packet parsing/building and upstream transport now live in the `dns` package
 * ([DnsPacketParser], [DnsResponseBuilder], [DnsTransportManager], [DnsEngine]). This object keeps
 * the domain-level DNS policy that the rest of the app already depends on — SafeSearch alias
 * mapping, browser DoH-bypass canaries and website-rule evaluation — and re-exports the packet
 * helpers for backward source compatibility.
 *
 * There is intentionally **no second filtering implementation** here: the runtime pipeline
 * evaluates rules through [com.aistudio.netgate.service.policy.NetworkPolicyEngine].
 */
object DnsPacketFilter {

    private val VERIFIED_SAFE_SEARCH_PROVIDER_IDS = listOf(
        FamilyProviderRegistry.GOOGLE_SEARCH_ID,
        FamilyProviderRegistry.BING_ID,
        FamilyProviderRegistry.DUCKDUCKGO_ID
    )

    // Canary & DoH bootstrap domains that browsers (Chrome, Firefox, Safari/WebKit) query
    // to enable or auto-upgrade DNS-over-HTTPS bypassing local VPN DNS filtering.
    private val DOH_BYPASS_DOMAINS = setOf(
        "use-application-dns.net", // Firefox official DoH disable canary (requires NXDOMAIN)
        "_dns.resolver.arpa",      // RFC 9462 DDR auto-DoH upgrade discovery
        "dns.google",
        "dns.google.com",
        "8888.google",
        "cloudflare-dns.com",
        "mozilla.cloudflare-dns.com",
        "chrome.cloudflare-dns.com",
        "one.one.one.one",
        "dns.quad9.net",
        "doh.opendns.com",
        "dns.nextdns.io",
        "dns.adguard-dns.com",
        "mask.icloud.com",
        "mask-h2.icloud.com"
    )

    // ---- Policy: SafeSearch / YouTube Restricted Mode aliases -------------------------------

    fun resolveSafeSearchAlias(
        domain: String,
        safeSearchEnabled: Boolean,
        youtubeRestrictedMode: YouTubeRestrictedMode
    ): SafeRewriteResult? {
        val normalized = domain.trim().trimEnd('.').lowercase()
        if (normalized.isEmpty()) return null

        if (youtubeRestrictedMode != YouTubeRestrictedMode.OFF) {
            val youtube = FamilyProviderRegistry.definitions
                .firstOrNull { it.id == FamilyProviderRegistry.YOUTUBE_ID }
            if (youtube != null &&
                youtube.capability == FamilyProviderCapability.SUPPORTED &&
                normalized in youtube.sourceHosts
            ) {
                val alias = youtube.youtubeAliasFor(youtubeRestrictedMode) ?: return null
                return SafeRewriteResult(
                    aliasDomain = alias,
                    label = "YouTube ${youtubeRestrictedMode.title}",
                    providerId = youtube.id,
                    providerName = youtube.displayName,
                    selectedMode = "YouTube ${youtubeRestrictedMode.name}",
                    sourceHostname = normalized,
                    decisionReason = "Verified YouTube mapping"
                )
            }
        }

        if (!safeSearchEnabled) return null

        for (providerId in VERIFIED_SAFE_SEARCH_PROVIDER_IDS) {
            val definition = FamilyProviderRegistry.definitions
                .firstOrNull { it.id == providerId } ?: continue
            if (definition.capability != FamilyProviderCapability.SUPPORTED) continue
            if (normalized !in definition.sourceHosts) continue
            val alias = definition.searchAlias ?: continue
            val label = when (providerId) {
                FamilyProviderRegistry.GOOGLE_SEARCH_ID -> "SafeSearch Google"
                FamilyProviderRegistry.BING_ID -> "SafeSearch Bing"
                FamilyProviderRegistry.DUCKDUCKGO_ID -> "SafeSearch DuckDuckGo"
                else -> "SafeSearch ${definition.displayName}"
            }
            return SafeRewriteResult(
                aliasDomain = alias,
                label = label,
                providerId = definition.id,
                providerName = definition.displayName,
                selectedMode = "Safe Search STRICT",
                sourceHostname = normalized,
                decisionReason = "Verified Safe Search mapping"
            )
        }
        return null
    }

    // ---- Policy: domain rules and DoH-bypass canaries ---------------------------------------

    fun normalizeDomainInput(raw: String): String? {
        return DomainNormalizer.normalize(raw)
    }

    fun matchesDomainRule(queriedDomain: String, ruleDomain: String): Boolean {
        return DomainNormalizer.matchesRule(queriedDomain, ruleDomain)
    }

    fun isEncryptedDnsEndpoint(domain: String?): Boolean =
        EncryptedDnsDetector.isKnownEncryptedDnsHost(domain)

    fun isEncryptedDnsPort(port: Int, host: String? = null): Boolean =
        EncryptedDnsDetector.isEncryptedDnsPort(port, host)

    fun inspectTlsSniPacket(packet: ByteArray, length: Int): TlsSniInspection =
        TlsSniInspector.inspectPacket(packet, length, isEssentialPassthroughEnabled = true)

    fun inspectTlsSniPacket(
        packet: ByteArray,
        length: Int,
        blockedDomains: Set<String>,
        exceptionDomains: Set<String> = emptySet()
    ): TlsSniInspection =
        TlsSniInspector.inspectPacket(
            packet,
            length,
            blockedDomains = blockedDomains,
            exceptionDomains = exceptionDomains,
            isEssentialPassthroughEnabled = true
        )

    fun extractTlsSniHostname(packet: ByteArray, length: Int): String? =
        TlsSniInspector.extractSni(packet, length)

    fun detectEncryptedDns(host: String?, port: Int, protocol: String = "TCP"): EncryptedDnsDetection =
        EncryptedDnsDetector.detect(host, port, protocol)

    fun isInternalBypassCanary(domain: String): Boolean {
        val normalized = DomainNormalizer.normalizeHost(domain)
        if (normalized.isEmpty()) return false
        // The canary list is a fixed handful of names, so a boundary-checked suffix compare per
        // entry beats walking parent domains and allocating one substring per label. Equivalent to
        // "some parent of the host is in the list": the host itself or a dotted suffix of it.
        if ('.' !in normalized) return false
        for (canary in DOH_BYPASS_DOMAINS) {
            if (normalized.length < canary.length) continue
            val offset = normalized.length - canary.length
            if (!normalized.regionMatches(offset, canary, 0, canary.length)) continue
            if (offset == 0 || normalized[offset - 1] == '.') return true
        }
        return false
    }

    fun shouldBlockDomain(
        domain: String,
        mode: WebsiteFilterMode,
        rules: List<WebsiteRuleEntity>,
        nowMillis: Long = System.currentTimeMillis()
    ): Boolean {
        if (mode == WebsiteFilterMode.OFF) return false

        // Always block DoH bypass canaries/endpoints before whitelist checks
        // so browsers fall back to NetGate's DNS filter.
        if (isInternalBypassCanary(domain)) {
            return true
        }

        val normalized = DomainNormalizer.normalizeHost(domain)
        if (normalized.isEmpty()) return false

        val whitelist = HashSet<String>()
        val blocklist = HashSet<String>()
        for (rule in rules) {
            if (!rule.isEnabled) continue
            if (rule.expiresAtMillis in 1..nowMillis) continue
            val cleanRule = DomainNormalizer.normalize(rule.domain)
                ?: DomainNormalizer.normalizeHost(rule.domain)
            if (cleanRule.isEmpty()) continue
            when (rule.ruleType) {
                WebsiteRuleType.ALLOW -> whitelist.add(cleanRule)
                WebsiteRuleType.BLOCK -> blocklist.add(cleanRule)
            }
        }

        for (candidate in DomainNormalizer.parentDomainSequence(normalized)) {
            val isAllow = candidate in whitelist
            val isBlock = candidate in blocklist
            if (isAllow) return false
            if (isBlock) return true
        }

        return mode == WebsiteFilterMode.WHITELIST_ONLY
    }

    // ---- Backward-compatible packet API (delegates to the dns package) -----------------------

    fun parseIpv4UdpDnsQuery(packet: ByteArray, length: Int): ParsedDnsQuery? {
        return DnsPacketParser.parseIpv4UdpDnsQuery(packet, length)
    }

    fun parseUdpDnsQuery(packet: ByteArray, length: Int): ParsedDnsQuery? {
        return DnsPacketParser.parseUdpDnsQuery(packet, length)
    }

    fun extractQueryType(query: ParsedDnsQuery): Int {
        return DnsPacketParser.extractQueryType(query)
    }

    fun extractResolvedIpsFromDnsResponse(dnsPayload: ByteArray): List<String> {
        return DnsPacketParser.extractResolvedIpsFromDnsResponse(dnsPayload)
    }

    fun extractResolvedIpTtls(dnsPayload: ByteArray): List<Pair<String, Long>> {
        return DnsPacketParser.extractResolvedIpTtls(dnsPayload)
    }

    fun ipBytesToInetAddress(ip: ByteArray): InetAddress? {
        return DnsPacketParser.ipBytesToInetAddress(ip)
    }

    fun buildRewrittenQueryPayload(originalQuery: ParsedDnsQuery, aliasDomain: String): ByteArray? {
        return DnsResponseBuilder.buildRewrittenQueryPayload(originalQuery, aliasDomain)
    }

    fun buildRewrittenAnswerPayload(
        originalQuery: ParsedDnsQuery,
        upstreamAliasResponse: ByteArray
    ): ByteArray? {
        return DnsResponseBuilder.buildRewrittenAnswerPayload(originalQuery, upstreamAliasResponse)
    }

    fun buildBlockedDnsResponsePacket(query: ParsedDnsQuery): ByteArray {
        return DnsResponseBuilder.buildBlockedDnsResponsePacket(query)
    }

    fun buildNoDataDnsResponsePacket(query: ParsedDnsQuery): ByteArray {
        return DnsResponseBuilder.buildNoDataDnsResponsePacket(query)
    }

    fun buildDnsResponsePacket(query: ParsedDnsQuery, dnsResponsePayload: ByteArray): ByteArray {
        return DnsResponseBuilder.buildDnsResponsePacket(query, dnsResponsePayload)
    }

    fun buildTcpResetPacket(packet: ByteArray, length: Int): ByteArray? {
        return DnsResponseBuilder.buildTcpResetPacket(packet, length)
    }

    fun buildIcmpUnreachablePacket(packet: ByteArray, length: Int): ByteArray? {
        return DnsResponseBuilder.buildIcmpUnreachablePacket(packet, length)
    }
}
