package com.aistudio.netgate.service

import com.aistudio.netgate.data.local.WebsiteRuleEntity
import com.aistudio.netgate.data.local.WebsiteRuleType
import com.aistudio.netgate.data.model.FirewallPreferencesState
import com.aistudio.netgate.data.model.WebsiteFilterMode
import com.aistudio.netgate.service.policy.NetworkPolicy
import java.io.ByteArrayOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Focused coverage for website-only direct TLS SNI activation.
 */
class WebsiteOnlySniActivationTest {

    @Test
    fun `blocklist with an enabled block rule activates inspection`() {
        val policy = policy(
            mode = WebsiteFilterMode.BLOCKLIST,
            rules = listOf(blockRule("blocked.example.test"))
        )

        assertTrue(policy.requiresWebsiteSniInspection())
        assertTrue(shouldInspectDirectTlsSni(false, policy))
    }

    @Test
    fun `blocklist without a block rule does not activate inspection`() {
        val policy = policy(
            mode = WebsiteFilterMode.BLOCKLIST,
            rules = listOf(allowRule("allowed.example.test"))
        )

        assertFalse(policy.requiresWebsiteSniInspection())
        assertFalse(shouldInspectDirectTlsSni(false, policy))
    }

    @Test
    fun `disabled invalid and expired block rules do not activate inspection`() {
        val policy = policy(
            mode = WebsiteFilterMode.BLOCKLIST,
            rules = listOf(
                blockRule("disabled.example.test", isEnabled = false),
                blockRule("not a valid domain"),
                blockRule("expired.example.test", expiresAtMillis = 500L)
            ),
            nowMillis = 1_000L
        )

        assertFalse(policy.requiresWebsiteSniInspection())
        assertFalse(shouldInspectDirectTlsSni(false, policy))
    }

    @Test
    fun `whitelist only activates even with an empty allowlist`() {
        val policy = policy(
            mode = WebsiteFilterMode.WHITELIST_ONLY,
            rules = emptyList()
        )

        assertTrue(policy.requiresWebsiteSniInspection())
        assertTrue(shouldInspectDirectTlsSni(false, policy))
    }

    @Test
    fun `off does not activate inspection even with an enabled block rule`() {
        val policy = policy(
            mode = WebsiteFilterMode.OFF,
            rules = listOf(blockRule("blocked.example.test"))
        )

        assertFalse(policy.requiresWebsiteSniInspection())
        assertFalse(shouldInspectDirectTlsSni(false, policy))
    }

    @Test
    fun `website only sni blocks with adblock youtube and family filtering disabled`() {
        val blocklistPolicy = policy(
            mode = WebsiteFilterMode.BLOCKLIST,
            rules = listOf(blockRule("blocked.example.test"))
        )
        assertFalse(blocklistPolicy.isAdBlockerEnabled)
        assertFalse(blocklistPolicy.isYoutubeAdBlockEnabled)
        assertNull(blocklistPolicy.familyPolicy)

        val blocked = inspect("blocked.example.test", blocklistPolicy)
        assertEquals(TlsSniInspectionStatus.BLOCKED, blocked.status)
        assertEquals("website_block_rule", blocked.provenance.ruleIdentifier)

        val lockdownPolicy = policy(
            mode = WebsiteFilterMode.WHITELIST_ONLY,
            rules = listOf(allowRule("allowed.example.test"))
        )
        val lockedDown = inspect("blocked.example.test", lockdownPolicy)
        assertEquals(TlsSniInspectionStatus.BLOCKED, lockedDown.status)
        assertEquals("whitelist_lockdown", lockedDown.provenance.ruleIdentifier)

        val allowed = inspect("allowed.example.test", lockdownPolicy)
        assertEquals(TlsSniInspectionStatus.ALLOWED, allowed.status)
        assertEquals("Website allow rule", allowed.allowReason)
    }

    @Test
    fun `website allow and block precedence remains unchanged`() {
        val policy = policy(
            mode = WebsiteFilterMode.BLOCKLIST,
            rules = listOf(
                allowRule("example.test"),
                blockRule("ads.example.test")
            )
        )

        assertEquals(
            TlsSniInspectionStatus.BLOCKED,
            inspect("ads.example.test", policy).status
        )
        val sibling = inspect("docs.example.test", policy)
        assertEquals(TlsSniInspectionStatus.ALLOWED, sibling.status)
        assertEquals("Website allow rule", sibling.allowReason)
    }

    private fun inspect(host: String, policy: NetworkPolicy): TlsSniInspection {
        val packet = tlsPacket(host)
        return TlsSniInspector.inspectPacket(
            packet,
            packet.size,
            snapshot = policy.adMatcherSnapshot,
            policy = policy
        )
    }

    private fun policy(
        mode: WebsiteFilterMode,
        rules: List<WebsiteRuleEntity>,
        nowMillis: Long = 1_000L
    ): NetworkPolicy = NetworkPolicy.fromPreferencesAndRules(
        prefs = FirewallPreferencesState(
            websiteFilterMode = mode,
            isAdBlockerEnabled = false,
            isYoutubeAdBlockEnabled = false,
            isEssentialPassthroughEnabled = true
        ),
        websiteRules = rules,
        adMatcher = AdBlockMatcherSnapshot.EMPTY,
        familyPolicy = null,
        nowMillis = nowMillis
    )

    private fun allowRule(domain: String) =
        WebsiteRuleEntity(domain = domain, ruleType = WebsiteRuleType.ALLOW, isEnabled = true)

    private fun blockRule(
        domain: String,
        isEnabled: Boolean = true,
        expiresAtMillis: Long = 0L
    ) = WebsiteRuleEntity(
        domain = domain,
        ruleType = WebsiteRuleType.BLOCK,
        isEnabled = isEnabled,
        expiresAtMillis = expiresAtMillis
    )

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
