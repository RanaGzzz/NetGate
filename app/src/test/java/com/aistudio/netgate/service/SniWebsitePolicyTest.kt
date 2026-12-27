package com.aistudio.netgate.service

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.aistudio.netgate.data.local.AdCustomRuleEntity
import com.aistudio.netgate.data.local.AdCustomRuleValidator
import com.aistudio.netgate.data.local.WebsiteRuleEntity
import com.aistudio.netgate.data.local.WebsiteRuleType
import com.aistudio.netgate.data.model.AdBlockReason
import com.aistudio.netgate.data.model.AdRuleSource
import com.aistudio.netgate.data.model.FirewallPreferencesState
import com.aistudio.netgate.data.model.WebsiteFilterMode
import com.aistudio.netgate.service.policy.NetworkPolicy
import java.io.ByteArrayOutputStream
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Focused coverage for website-rule and whitelist-lockdown enforcement on direct TLS SNI.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SniWebsitePolicyTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        TlsSniInspector.clearFlowStates()
    }

    @Test
    fun `website block rule blocks direct SNI in blocklist mode`() {
        val policy = policy(
            mode = WebsiteFilterMode.BLOCKLIST,
            rules = listOf(blockRule("website-blocked.example.test"))
        )
        val result = inspect("website-blocked.example.test", policy)

        assertEquals(TlsSniInspectionStatus.BLOCKED, result.status)
        assertEquals(AdBlockReason.CUSTOM_RULE, result.blockReason)
        assertEquals("Custom Website Rule", result.filterListName)
        assertEquals("website-blocked.example.test", result.matchedRuleDomain)
        assertEquals(AdRuleSource.CUSTOM_RULE, result.provenance.source)
        assertEquals("website_block_rule", result.provenance.ruleIdentifier)
    }

    @Test
    fun `website block rule overrides essential passthrough`() {
        val policy = policy(
            mode = WebsiteFilterMode.BLOCKLIST,
            rules = listOf(blockRule("accounts.google.com"))
        )
        val snapshot = snapshotFor(emptyList())
        val packet = tlsPacket("accounts.google.com")
        val result = TlsSniInspector.inspectPacket(
            packet,
            packet.size,
            snapshot = snapshot,
            isEssentialPassthroughEnabled = true,
            policy = policy
        )

        assertEquals(TlsSniInspectionStatus.BLOCKED, result.status)
        assertEquals(AdBlockReason.CUSTOM_RULE, result.blockReason)
        assertEquals("website_block_rule", result.provenance.ruleIdentifier)
    }

    @Test
    fun `whitelist lockdown blocks non allowlisted essential domain`() {
        val policy = policy(
            mode = WebsiteFilterMode.WHITELIST_ONLY,
            rules = listOf(allowRule("allowed.example.test"))
        )
        val snapshot = snapshotFor(emptyList())
        val packet = tlsPacket("accounts.google.com")
        val result = TlsSniInspector.inspectPacket(
            packet,
            packet.size,
            snapshot = snapshot,
            isEssentialPassthroughEnabled = true,
            policy = policy
        )

        assertEquals(TlsSniInspectionStatus.BLOCKED, result.status)
        assertEquals(AdBlockReason.CUSTOM_RULE, result.blockReason)
        assertEquals("Custom Website Rule", result.filterListName)
        assertEquals("whitelist_lockdown", result.provenance.ruleIdentifier)
    }

    @Test
    fun `whitelist lockdown allows allowlisted domain and subdomain`() {
        val policy = policy(
            mode = WebsiteFilterMode.WHITELIST_ONLY,
            rules = listOf(allowRule("allowed.example.test"))
        )

        val exact = inspect("allowed.example.test", policy)
        assertEquals(TlsSniInspectionStatus.ALLOWED, exact.status)
        assertEquals("Website allow rule", exact.allowReason)

        val subdomain = inspect("sub.allowed.example.test", policy)
        assertEquals(TlsSniInspectionStatus.ALLOWED, subdomain.status)
        assertEquals("Website allow rule", subdomain.allowReason)
    }

    @Test
    fun `website allow rule overrides ad matcher block`() {
        val snapshot = snapshotFor(
            listOf(customRule("BLOCK", "allowed-tracker.example.test", id = "tracker-block"))
        )
        val policy = NetworkPolicy.fromPreferencesAndRules(
            prefs = FirewallPreferencesState(
                websiteFilterMode = WebsiteFilterMode.BLOCKLIST,
                isAdBlockerEnabled = true
            ),
            websiteRules = listOf(allowRule("allowed-tracker.example.test")),
            adMatcher = snapshot
        )
        val packet = tlsPacket("allowed-tracker.example.test")
        val result = TlsSniInspector.inspectPacket(
            packet,
            packet.size,
            snapshot = snapshot,
            policy = policy
        )

        assertEquals(TlsSniInspectionStatus.ALLOWED, result.status)
        assertEquals("Website allow rule", result.allowReason)
    }

    @Test
    fun `more specific website block overrides parent allow`() {
        val policy = policy(
            mode = WebsiteFilterMode.BLOCKLIST,
            rules = listOf(
                allowRule("example.test"),
                blockRule("ads.example.test")
            )
        )

        assertEquals(TlsSniInspectionStatus.BLOCKED, inspect("ads.example.test", policy).status)

        val sibling = inspect("docs.example.test", policy)
        assertEquals(TlsSniInspectionStatus.ALLOWED, sibling.status)
        assertEquals("Website allow rule", sibling.allowReason)
    }

    @Test
    fun `website block rule is not enforced when website filter mode is off`() {
        val policy = policy(
            mode = WebsiteFilterMode.OFF,
            rules = listOf(blockRule("website-blocked.example.test"))
        )
        val result = inspect("website-blocked.example.test", policy)
        assertEquals(TlsSniInspectionStatus.ALLOWED, result.status)
    }

    private fun inspect(host: String, policy: NetworkPolicy): TlsSniInspection {
        val packet = tlsPacket(host)
        return TlsSniInspector.inspectPacket(
            packet,
            packet.size,
            snapshot = policy.adMatcherSnapshot,
            isEssentialPassthroughEnabled = policy.isEssentialPassthroughEnabled,
            policy = policy
        )
    }

    private fun policy(
        mode: WebsiteFilterMode,
        rules: List<WebsiteRuleEntity>
    ): NetworkPolicy = NetworkPolicy.fromPreferencesAndRules(
        prefs = FirewallPreferencesState(
            websiteFilterMode = mode,
            isAdBlockerEnabled = true,
            isEssentialPassthroughEnabled = true
        ),
        websiteRules = rules,
        adMatcher = AdBlockMatcherSnapshot.EMPTY
    )

    private fun allowRule(domain: String) =
        WebsiteRuleEntity(domain = domain, ruleType = WebsiteRuleType.ALLOW, isEnabled = true)

    private fun blockRule(domain: String) =
        WebsiteRuleEntity(domain = domain, ruleType = WebsiteRuleType.BLOCK, isEnabled = true)

    private fun snapshotFor(rules: List<AdCustomRuleEntity>): AdBlockMatcherSnapshot =
        AdBlockFilterEngine.buildMatcherSnapshot(
            context = context,
            enabledLists = emptyList(),
            customRules = rules,
            activeProfileId = "BALANCED",
            domainBudget = 10_000
        )

    private fun customRule(type: String, domain: String, id: String): AdCustomRuleEntity {
        val validated = AdCustomRuleValidator.validate(
            ruleType = type,
            domainRaw = domain,
            profileId = "BALANCED"
        ).getOrThrow()
        return validated.copy(id = id)
    }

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
