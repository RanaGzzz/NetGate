package com.aistudio.netgate.service

import com.aistudio.netgate.data.local.WebsiteRuleEntity
import com.aistudio.netgate.data.local.WebsiteRuleType
import com.aistudio.netgate.data.model.AdRuleSource
import com.aistudio.netgate.data.model.FirewallPreferencesState
import com.aistudio.netgate.data.model.WebsiteFilterMode
import com.aistudio.netgate.service.policy.NetworkPolicy
import java.io.ByteArrayOutputStream
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Packet-level coverage for DoH bypass-canary parity on direct TLS SNI.
 */
class SniDohCanaryPolicyTest {

    @Test
    fun `known canary hostname is blocked by direct SNI`() {
        val policy = policy()

        listOf("use-application-dns.net", "dns.google").forEach { host ->
            val result = inspect(host, policy)
            assertEquals(TlsSniInspectionStatus.BLOCKED, result.status)
            assertEquals("DoH Bypass Canary", result.filterListName)
            assertEquals(host, result.matchedRuleDomain)
            assertEquals(AdRuleSource.BUILTIN_CORE, result.provenance.source)
            assertEquals("doh_bypass_canary", result.provenance.ruleIdentifier)
        }
    }

    @Test
    fun `website ALLOW cannot bypass a canary block`() {
        val policy = policy(
            mode = WebsiteFilterMode.BLOCKLIST,
            rules = listOf(allowRule("use-application-dns.net"))
        )

        val result = inspect("use-application-dns.net", policy)

        assertEquals(TlsSniInspectionStatus.BLOCKED, result.status)
        assertEquals("DoH Bypass Canary", result.filterListName)
        assertEquals("doh_bypass_canary", result.provenance.ruleIdentifier)
    }

    @Test
    fun `WHITELIST_ONLY cannot bypass a canary block`() {
        val policy = policy(
            mode = WebsiteFilterMode.WHITELIST_ONLY,
            rules = listOf(allowRule("dns.google"))
        )

        val result = inspect("dns.google", policy)

        assertEquals(TlsSniInspectionStatus.BLOCKED, result.status)
        assertEquals("DoH Bypass Canary", result.filterListName)
        assertEquals("doh_bypass_canary", result.provenance.ruleIdentifier)
    }

    @Test
    fun `ordinary non canary hostname retains existing behavior`() {
        val defaultResult = inspect("example.test", policy())
        assertEquals(TlsSniInspectionStatus.ALLOWED, defaultResult.status)

        val blockedPolicy = policy(
            mode = WebsiteFilterMode.BLOCKLIST,
            rules = listOf(blockRule("blocked.example.test"))
        )
        val blockedResult = inspect("blocked.example.test", blockedPolicy)
        assertEquals(TlsSniInspectionStatus.BLOCKED, blockedResult.status)
        assertEquals("website_block_rule", blockedResult.provenance.ruleIdentifier)
    }

    @Test
    fun `existing essential passthrough behavior remains correct`() {
        val snapshot = AdBlockMatcherSnapshot(
            blockedDomains = emptySet(),
            exceptionDomains = emptySet(),
            customBlockedDomains = mapOf("connectivitycheck.gstatic.com" to "essential-block")
        )
        val enabledPolicy = NetworkPolicy(
            adMatcherSnapshot = snapshot,
            isAdBlockerEnabled = true,
            isEssentialPassthroughEnabled = true
        )
        val enabled = inspect(
            "connectivitycheck.gstatic.com",
            enabledPolicy,
            isEssentialPassthroughEnabled = true
        )
        assertEquals(TlsSniInspectionStatus.ALLOWED, enabled.status)
        assertEquals("Essential passthrough", enabled.allowReason)

        val disabledPolicy = enabledPolicy.copy(isEssentialPassthroughEnabled = false)
        val disabled = inspect(
            "connectivitycheck.gstatic.com",
            disabledPolicy,
            isEssentialPassthroughEnabled = false
        )
        assertEquals(TlsSniInspectionStatus.BLOCKED, disabled.status)
        assertEquals("custom_ad_rule:essential-block", disabled.provenance.ruleIdentifier)
    }

    private fun inspect(
        host: String,
        policy: NetworkPolicy,
        isEssentialPassthroughEnabled: Boolean = policy.isEssentialPassthroughEnabled
    ): TlsSniInspection {
        val packet = tlsPacket(host)
        return TlsSniInspector.inspectPacket(
            packet,
            packet.size,
            snapshot = policy.adMatcherSnapshot,
            isEssentialPassthroughEnabled = isEssentialPassthroughEnabled,
            policy = policy
        )
    }

    private fun policy(
        mode: WebsiteFilterMode = WebsiteFilterMode.OFF,
        rules: List<WebsiteRuleEntity> = emptyList()
    ): NetworkPolicy = NetworkPolicy.fromPreferencesAndRules(
        prefs = FirewallPreferencesState(
            websiteFilterMode = mode,
            isAdBlockerEnabled = false,
            isYoutubeAdBlockEnabled = false,
            isEssentialPassthroughEnabled = true
        ),
        websiteRules = rules,
        adMatcher = AdBlockMatcherSnapshot.EMPTY
    )

    private fun allowRule(domain: String) =
        WebsiteRuleEntity(domain = domain, ruleType = WebsiteRuleType.ALLOW, isEnabled = true)

    private fun blockRule(domain: String) =
        WebsiteRuleEntity(domain = domain, ruleType = WebsiteRuleType.BLOCK, isEnabled = true)

    private fun tlsPacket(host: String): ByteArray = buildIpv4TcpPacket(buildClientHello(host), 443)

    private fun buildClientHello(host: String): ByteArray {
        val hostBytes = host.toByteArray(Charsets.US_ASCII)
        val sniEntryLen = 1 + 2 + hostBytes.size
        val sniExtData = ByteArrayOutputStream().apply {
            write((sniEntryLen shr 8) and 0xFF)
            write(sniEntryLen and 0xFF)
            write(0x00)
            write((hostBytes.size shr 8) and 0xFF)
            write(hostBytes.size and 0xFF)
            write(hostBytes)
        }.toByteArray()
        val extensions = ByteArrayOutputStream().apply {
            write(0x00); write(0x00)
            write((sniExtData.size shr 8) and 0xFF)
            write(sniExtData.size and 0xFF)
            write(sniExtData)
        }.toByteArray()
        val body = ByteArrayOutputStream().apply {
            write(0x03); write(0x03)
            repeat(32) { write(0x11) }
            write(0x00)
            write(0x00); write(0x02); write(0x13); write(0x01)
            write(0x01); write(0x00)
            write((extensions.size shr 8) and 0xFF)
            write(extensions.size and 0xFF)
            write(extensions)
        }.toByteArray()
        val handshake = ByteArrayOutputStream().apply {
            write(0x01)
            write((body.size shr 16) and 0xFF)
            write((body.size shr 8) and 0xFF)
            write(body.size and 0xFF)
            write(body)
        }.toByteArray()
        return ByteArrayOutputStream().apply {
            write(0x16); write(0x03); write(0x01)
            write((handshake.size shr 8) and 0xFF)
            write(handshake.size and 0xFF)
            write(handshake)
        }.toByteArray()
    }

    private fun buildIpv4TcpPacket(payload: ByteArray, dstPort: Int): ByteArray {
        val tcpHeaderLen = 20
        val ipHeaderLen = 20
        val total = ipHeaderLen + tcpHeaderLen + payload.size
        val packet = ByteArray(total)
        packet[0] = 0x45
        packet[2] = (total ushr 8).toByte()
        packet[3] = total.toByte()
        packet[6] = 0x40; packet[8] = 64; packet[9] = 6
        System.arraycopy(byteArrayOf(10, 0, 0, 1), 0, packet, 12, 4)
        System.arraycopy(byteArrayOf(93.toByte(), 184.toByte(), 216.toByte(), 34), 0, packet, 16, 4)
        val tcp = ipHeaderLen
        packet[tcp] = 0x12; packet[tcp + 1] = 0x34
        packet[tcp + 2] = (dstPort ushr 8).toByte(); packet[tcp + 3] = dstPort.toByte()
        packet[tcp + 12] = 0x50; packet[tcp + 13] = 0x02
        System.arraycopy(payload, 0, packet, tcp + tcpHeaderLen, payload.size)
        return packet
    }
}
