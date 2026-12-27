package com.aistudio.netgate.service

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.aistudio.netgate.data.local.AdCustomRuleEntity
import com.aistudio.netgate.data.local.AdCustomRuleValidator
import com.aistudio.netgate.data.model.AdBlockReason
import com.aistudio.netgate.data.model.AdRuleSource
import com.aistudio.netgate.data.model.AdultContentFilterMode
import com.aistudio.netgate.data.model.AdultContentFilteringConfig
import com.aistudio.netgate.data.model.FamilyPolicyExceptions
import com.aistudio.netgate.data.model.FamilyPolicyOverrides
import com.aistudio.netgate.data.model.FamilyPolicyResolver
import com.aistudio.netgate.data.model.ResolvedFamilyPolicy
import com.aistudio.netgate.data.model.SmartProtectionProfile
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
 * Focused coverage for YouTube ad-domain and family adult-content policy on direct TLS SNI.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SniYoutubeAdultPolicyTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        TlsSniInspector.clearFlowStates()
    }

    @Test
    fun `youtube ad domain blocks direct SNI when policy is enabled`() {
        val policy = NetworkPolicy(
            adMatcherSnapshot = AdBlockMatcherSnapshot.EMPTY,
            isYoutubeAdBlockEnabled = true
        )
        val result = inspect("ads.youtube.com", policy.adMatcherSnapshot, policy)

        assertEquals(TlsSniInspectionStatus.BLOCKED, result.status)
        assertEquals(AdBlockReason.ADS, result.blockReason)
        assertEquals("YouTube Ad Blocker", result.filterListName)
        assertEquals("ads.youtube.com", result.matchedRuleDomain)
        assertEquals(AdRuleSource.YOUTUBE_RULE, result.provenance.source)
        assertEquals("youtube_domain", result.provenance.ruleIdentifier)
    }

    @Test
    fun `youtube ad domain is allowed when policy is disabled`() {
        val policy = NetworkPolicy(
            adMatcherSnapshot = AdBlockMatcherSnapshot.EMPTY,
            isYoutubeAdBlockEnabled = false
        )
        val result = inspect("ads.youtube.com", policy.adMatcherSnapshot, policy)

        assertEquals(TlsSniInspectionStatus.ALLOWED, result.status)
    }

    @Test
    fun `website allow rule overrides youtube ad block`() {
        val policy = NetworkPolicy(
            websiteFilterMode = WebsiteFilterMode.BLOCKLIST,
            whitelistedDomains = setOf("ads.youtube.com"),
            adMatcherSnapshot = AdBlockMatcherSnapshot.EMPTY,
            isYoutubeAdBlockEnabled = true
        )
        val result = inspect("ads.youtube.com", policy.adMatcherSnapshot, policy)

        assertEquals(TlsSniInspectionStatus.ALLOWED, result.status)
        assertEquals("Website allow rule", result.allowReason)
    }

    @Test
    fun `youtube ad block wins over ad matcher allow rule`() {
        val snapshot = snapshotFor(
            listOf(customRule("ALLOW", "ads.youtube.com", id = "yt-allow"))
        )
        val policy = NetworkPolicy(
            adMatcherSnapshot = snapshot,
            isAdBlockerEnabled = true,
            isYoutubeAdBlockEnabled = true
        )
        val result = inspect("ads.youtube.com", snapshot, policy)

        assertEquals(TlsSniInspectionStatus.BLOCKED, result.status)
        assertEquals("YouTube Ad Blocker", result.filterListName)
        assertEquals(AdRuleSource.YOUTUBE_RULE, result.provenance.source)
    }

    @Test
    fun `family adult filter blocks direct SNI when adblocker is off`() {
        val snapshot = adultSnapshot("adult.example.test")
        val policy = NetworkPolicy(
            adMatcherSnapshot = snapshot,
            isAdBlockerEnabled = false,
            familyPolicy = adultFamilyPolicy()
        )
        val result = inspect("adult.example.test", snapshot, policy)

        assertEquals(TlsSniInspectionStatus.BLOCKED, result.status)
        assertEquals("adult.example.test", result.matchedRuleDomain)
        assertEquals("Adult List", result.filterListName)
        assertEquals(AdBlockReason.ADS, result.blockReason)
        assertEquals(AdRuleSource.FILTER_LIST, result.provenance.source)
        assertEquals("netapi_adult_strict", result.provenance.sourceListId)
        assertEquals("Adult List", result.provenance.sourceListTitle)
    }

    @Test
    fun `family adult filter disabled allows adult domain`() {
        val snapshot = adultSnapshot("adult.example.test")
        val policy = NetworkPolicy(
            adMatcherSnapshot = snapshot,
            isAdBlockerEnabled = false,
            familyPolicy = adultFamilyPolicy(mode = AdultContentFilterMode.OFF)
        )
        val result = inspect("adult.example.test", snapshot, policy)

        assertEquals(TlsSniInspectionStatus.ALLOWED, result.status)
    }

    @Test
    fun `family exception allows direct SNI adult domain`() {
        val snapshot = adultSnapshot("adult.example.test")
        val policy = NetworkPolicy(
            adMatcherSnapshot = snapshot,
            isAdBlockerEnabled = false,
            familyPolicy = adultFamilyPolicy(allowedDomains = setOf("adult.example.test"))
        )
        val result = inspect("adult.example.test", snapshot, policy)

        assertEquals(TlsSniInspectionStatus.ALLOWED, result.status)
    }

    @Test
    fun `website allow rule overrides family adult block`() {
        val snapshot = adultSnapshot("adult.example.test")
        val policy = NetworkPolicy(
            websiteFilterMode = WebsiteFilterMode.BLOCKLIST,
            whitelistedDomains = setOf("adult.example.test"),
            adMatcherSnapshot = snapshot,
            isAdBlockerEnabled = false,
            familyPolicy = adultFamilyPolicy()
        )
        val result = inspect("adult.example.test", snapshot, policy)

        assertEquals(TlsSniInspectionStatus.ALLOWED, result.status)
        assertEquals("Website allow rule", result.allowReason)
    }

    @Test
    fun `essential passthrough overrides family adult block`() {
        val snapshot = adultSnapshot("accounts.google.com")
        val policy = NetworkPolicy(
            adMatcherSnapshot = snapshot,
            isAdBlockerEnabled = false,
            isEssentialPassthroughEnabled = true,
            familyPolicy = adultFamilyPolicy()
        )
        val packet = tlsPacket("accounts.google.com")

        val allowed = TlsSniInspector.inspectPacket(
            packet,
            packet.size,
            snapshot = snapshot,
            isEssentialPassthroughEnabled = true,
            policy = policy
        )
        assertEquals(TlsSniInspectionStatus.ALLOWED, allowed.status)
        assertEquals("Essential passthrough", allowed.allowReason)

        val blocked = TlsSniInspector.inspectPacket(
            packet,
            packet.size,
            snapshot = snapshot,
            isEssentialPassthroughEnabled = false,
            policy = policy
        )
        assertEquals(TlsSniInspectionStatus.BLOCKED, blocked.status)
        assertEquals("Adult List", blocked.filterListName)
    }

    @Test
    fun `custom ad block keeps precedence over family adult filter`() {
        val adultMeta = adultMeta()
        val snapshot = AdBlockMatcherSnapshot(
            blockedDomains = emptySet(),
            exceptionDomains = emptySet(),
            customBlockedDomains = mapOf("adult.example.test" to "adult-custom"),
            adultBlockedDomains = setOf("adult.example.test"),
            adultOwnerListIndex = mapOf("adult.example.test" to 0.toByte()),
            adultOwnerListMeta = listOf(adultMeta),
            adultLoadComplete = true
        )
        val policy = NetworkPolicy(
            adMatcherSnapshot = snapshot,
            isAdBlockerEnabled = true,
            familyPolicy = adultFamilyPolicy()
        )
        val result = inspect("adult.example.test", snapshot, policy)

        assertEquals(TlsSniInspectionStatus.BLOCKED, result.status)
        assertEquals(AdBlockReason.CUSTOM_RULE, result.blockReason)
        assertEquals(AdRuleSource.CUSTOM_RULE, result.provenance.source)
    }

    private fun inspect(
        host: String,
        snapshot: AdBlockMatcherSnapshot,
        policy: NetworkPolicy
    ): TlsSniInspection {
        val packet = tlsPacket(host)
        return TlsSniInspector.inspectPacket(
            packet,
            packet.size,
            snapshot = snapshot,
            isEssentialPassthroughEnabled = policy.isEssentialPassthroughEnabled,
            policy = policy
        )
    }

    private fun adultMeta() =
        AdRuleMatchMeta("netapi_adult_strict", "Adult List", AdBlockReason.ADS)

    private fun adultSnapshot(domain: String): AdBlockMatcherSnapshot = AdBlockMatcherSnapshot(
        blockedDomains = emptySet(),
        exceptionDomains = emptySet(),
        adultBlockedDomains = setOf(domain),
        adultOwnerListIndex = mapOf(domain to 0.toByte()),
        adultOwnerListMeta = listOf(adultMeta()),
        adultLoadComplete = true
    )

    private fun adultFamilyPolicy(
        mode: AdultContentFilterMode = AdultContentFilterMode.FILTER,
        allowedDomains: Set<String> = emptySet()
    ): ResolvedFamilyPolicy = FamilyPolicyResolver.resolveForProfile(
        profileId = SmartProtectionProfile.BALANCED.name,
        storedPolicy = null,
        overrides = FamilyPolicyOverrides(
            adultContentFiltering = AdultContentFilteringConfig(
                isEnabled = mode != AdultContentFilterMode.OFF,
                mode = mode,
                filterListIds = setOf("netapi_adult_strict")
            ),
            exceptions = FamilyPolicyExceptions(allowedDomains = allowedDomains)
        )
    ).getOrThrow()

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
