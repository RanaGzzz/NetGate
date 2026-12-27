package com.aistudio.netgate.service

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.aistudio.netgate.data.local.AdCustomRuleEntity
import com.aistudio.netgate.data.local.AdCustomRuleValidator
import com.aistudio.netgate.data.local.WebsiteRuleEntity
import com.aistudio.netgate.data.local.WebsiteRuleType
import com.aistudio.netgate.data.model.AdBlockReason
import com.aistudio.netgate.data.model.AdultContentFilterMode
import com.aistudio.netgate.data.model.AdultContentFilteringConfig
import com.aistudio.netgate.data.model.FamilyPolicyExceptions
import com.aistudio.netgate.data.model.FamilyPolicyOverrides
import com.aistudio.netgate.data.model.FamilyPolicyResolver
import com.aistudio.netgate.data.model.FirewallPreferencesState
import com.aistudio.netgate.data.model.SmartProtectionProfile
import com.aistudio.netgate.data.model.WebsiteFilterMode
import com.aistudio.netgate.service.policy.AdultContentFilterDiagnosticsHub
import com.aistudio.netgate.service.policy.NetworkPolicy
import com.aistudio.netgate.service.policy.NetworkPolicyEngine
import com.aistudio.netgate.service.policy.PolicyContext
import com.aistudio.netgate.service.policy.PolicyDecision
import java.io.ByteArrayOutputStream
import java.util.concurrent.atomic.AtomicReference
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Phase 10.5.3.4A regression coverage for rule precedence and cross-path consistency.
 *
 * Tests drive existing production entry points only: [NetworkPolicyEngine.evaluate],
 * [TlsSniInspector.inspectPacket] (the direct TLS path used by the VPN TUN loops), and the real
 * [NetGateVpnService.evaluateProxyRequest] method seeded through the existing `policyRef`.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RulePrecedenceRegressionTest {

    private lateinit var context: Context
    private lateinit var service: NetGateVpnService

    private val dnsContext = PolicyContext.forFirewall(protocol = "DNS")

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        AppAttributionResolver.clearCache()
        TlsSniInspector.clearFlowStates()
        AdultContentFilterDiagnosticsHub.clear()
        service = Robolectric.buildService(NetGateVpnService::class.java).create().get()
    }

    // 1. Essential passthrough versus website BLOCK.
    @Test
    fun `essential passthrough does not override a website BLOCK rule`() {
        val policy = NetworkPolicy.fromPreferencesAndRules(
            prefs = FirewallPreferencesState(
                websiteFilterMode = WebsiteFilterMode.BLOCKLIST,
                isAdBlockerEnabled = true,
                isEssentialPassthroughEnabled = true
            ),
            websiteRules = listOf(
                WebsiteRuleEntity(domain = "accounts.google.com", ruleType = WebsiteRuleType.BLOCK, isEnabled = true)
            ),
            adMatcher = AdBlockMatcherSnapshot.EMPTY
        )

        val decision = NetworkPolicyEngine.evaluate("accounts.google.com", dnsContext, policy)

        assertTrue("Website BLOCK must win over essential passthrough", decision is PolicyDecision.Block)
        assertEquals(PolicyDecision.BlockCategory.WEBSITE_BLOCKLIST, (decision as PolicyDecision.Block).category)
        assertEquals("Website Blocklist", decision.reason)
    }

    // 2. Essential passthrough versus WHITELIST_ONLY lockdown.
    @Test
    fun `essential passthrough does not bypass WHITELIST_ONLY lockdown`() {
        val policy = NetworkPolicy.fromPreferencesAndRules(
            prefs = FirewallPreferencesState(
                websiteFilterMode = WebsiteFilterMode.WHITELIST_ONLY,
                isAdBlockerEnabled = true,
                isEssentialPassthroughEnabled = true
            ),
            websiteRules = listOf(
                WebsiteRuleEntity(domain = "allowed.example.test", ruleType = WebsiteRuleType.ALLOW, isEnabled = true)
            ),
            adMatcher = AdBlockMatcherSnapshot.EMPTY
        )

        val essentialDecision = NetworkPolicyEngine.evaluate("accounts.google.com", dnsContext, policy)
        assertTrue("WHITELIST_ONLY must block a non-allowlisted essential domain", essentialDecision is PolicyDecision.Block)
        assertEquals(PolicyDecision.BlockCategory.WHITELIST_LOCKDOWN, (essentialDecision as PolicyDecision.Block).category)
        assertEquals("Whitelist Lockdown", essentialDecision.reason)

        // Sanity check that the allowlisted host still passes the same lockdown policy.
        assertTrue(NetworkPolicyEngine.evaluate("allowed.example.test", dnsContext, policy).isAllowed)
    }

    // 3. isEssentialPassthroughEnabled=false in direct SNI.
    @Test
    fun `direct SNI must honor isEssentialPassthroughEnabled false`() {
        val snapshot = snapshotFor(
            listOf(customRule("BLOCK", "connectivitycheck.gstatic.com", id = "essential-block"))
        )
        val policy = NetworkPolicy(
            adMatcherSnapshot = snapshot,
            isAdBlockerEnabled = true,
            isEssentialPassthroughEnabled = false
        )

        // The DNS/policy path already honors the flag.
        val dnsDecision = NetworkPolicyEngine.evaluate("connectivitycheck.gstatic.com", dnsContext, policy)
        assertTrue("Policy path must block when essential passthrough is disabled", dnsDecision is PolicyDecision.Block)

        // Direct SNI has no policy flag input and always applies the snapshot's passthrough.
        val packet = tlsPacket("connectivitycheck.gstatic.com")
        val result = TlsSniInspector.inspectPacket(packet, packet.size, snapshot = snapshot)
        assertEquals(
            "Direct SNI must block an essential domain when essential passthrough is disabled",
            TlsSniInspectionStatus.BLOCKED,
            result.status
        )
    }

    // 4a. Direct SNI versus website BLOCK.
    @Test
    fun `direct SNI must apply a website BLOCK rule`() {
        val policy = NetworkPolicy.fromPreferencesAndRules(
            prefs = FirewallPreferencesState(
                websiteFilterMode = WebsiteFilterMode.BLOCKLIST,
                isAdBlockerEnabled = true
            ),
            websiteRules = listOf(
                WebsiteRuleEntity(domain = "website-blocked.example.test", ruleType = WebsiteRuleType.BLOCK, isEnabled = true)
            ),
            adMatcher = AdBlockMatcherSnapshot.EMPTY
        )
        val dnsDecision = NetworkPolicyEngine.evaluate("website-blocked.example.test", dnsContext, policy)
        assertTrue("Policy path must block the website rule", dnsDecision is PolicyDecision.Block)

        // Direct SNI must receive the same website policy as the DNS path.
        val snapshot = snapshotFor(emptyList())
        val packet = tlsPacket("website-blocked.example.test")
        val result = TlsSniInspector.inspectPacket(
            packet,
            packet.size,
            snapshot = snapshot,
            policy = policy
        )
        assertEquals(
            "Direct SNI must honor website BLOCK rules",
            TlsSniInspectionStatus.BLOCKED,
            result.status
        )
    }

    // 4b. Direct SNI versus whitelist lockdown.
    @Test
    fun `direct SNI must apply WHITELIST_ONLY lockdown`() {
        val policy = NetworkPolicy.fromPreferencesAndRules(
            prefs = FirewallPreferencesState(
                websiteFilterMode = WebsiteFilterMode.WHITELIST_ONLY,
                isAdBlockerEnabled = true
            ),
            websiteRules = listOf(
                WebsiteRuleEntity(domain = "allowed.example.test", ruleType = WebsiteRuleType.ALLOW, isEnabled = true)
            ),
            adMatcher = AdBlockMatcherSnapshot.EMPTY
        )
        val dnsDecision = NetworkPolicyEngine.evaluate("not-allowed.example.test", dnsContext, policy)
        assertTrue("Policy path must block under whitelist lockdown", dnsDecision is PolicyDecision.Block)

        val snapshot = snapshotFor(emptyList())
        val packet = tlsPacket("not-allowed.example.test")
        val result = TlsSniInspector.inspectPacket(
            packet,
            packet.size,
            snapshot = snapshot,
            policy = policy
        )
        assertEquals(
            "Direct SNI must honor WHITELIST_ONLY lockdown",
            TlsSniInspectionStatus.BLOCKED,
            result.status
        )
    }

    // 5. Direct SNI versus YouTube ad domains.
    @Test
    fun `direct SNI must apply YouTube ad domain blocking`() {
        val policy = NetworkPolicy(
            adMatcherSnapshot = AdBlockMatcherSnapshot.EMPTY,
            isYoutubeAdBlockEnabled = true
        )
        val dnsDecision = NetworkPolicyEngine.evaluate("ads.youtube.com", dnsContext, policy)
        assertTrue("Policy path must block a YouTube ad domain", dnsDecision is PolicyDecision.Block)
        assertEquals(PolicyDecision.BlockCategory.YOUTUBE_AD, (dnsDecision as PolicyDecision.Block).category)

        // YouTube ad domains live in AdBlockFilterEngine.YOUTUBE_AD_DOMAINS, not the matcher.
        val snapshot = snapshotFor(emptyList())
        val packet = tlsPacket("ads.youtube.com")
        val result = TlsSniInspector.inspectPacket(packet, packet.size, snapshot = snapshot, policy = policy)
        assertEquals(
            "Direct SNI must honor the YouTube ad domain block",
            TlsSniInspectionStatus.BLOCKED,
            result.status
        )
    }

    // 6. Direct SNI versus family adult filtering.
    @Test
    fun `direct SNI must apply family adult filtering`() {
        val adultMeta = AdRuleMatchMeta("netapi_adult_strict", "Adult List", AdBlockReason.ADS)
        val snapshot = AdBlockMatcherSnapshot(
            blockedDomains = emptySet(),
            exceptionDomains = emptySet(),
            adultBlockedDomains = setOf("adult.example.test"),
            adultOwnerListIndex = mapOf("adult.example.test" to 0.toByte()),
            adultOwnerListMeta = listOf(adultMeta),
            adultLoadComplete = true
        )
        val familyPolicy = FamilyPolicyResolver.resolveForProfile(
            profileId = SmartProtectionProfile.BALANCED.name,
            storedPolicy = null,
            overrides = FamilyPolicyOverrides(
                adultContentFiltering = AdultContentFilteringConfig(
                    isEnabled = true,
                    mode = AdultContentFilterMode.FILTER,
                    filterListIds = setOf("netapi_adult_strict")
                ),
                exceptions = FamilyPolicyExceptions()
            )
        ).getOrThrow()
        val policy = NetworkPolicy(
            adMatcherSnapshot = snapshot,
            isAdBlockerEnabled = false,
            familyPolicy = familyPolicy
        )

        val dnsDecision = NetworkPolicyEngine.evaluate("adult.example.test", dnsContext, policy)
        assertTrue("Policy path must block the adult domain", dnsDecision is PolicyDecision.Block)
        assertEquals(PolicyDecision.BlockCategory.ADULT_CONTENT, (dnsDecision as PolicyDecision.Block).category)

        // The adult list is a separate matcher index that direct SNI never consults.
        val packet = tlsPacket("adult.example.test")
        val result = TlsSniInspector.inspectPacket(packet, packet.size, snapshot = snapshot, policy = policy)
        assertEquals(
            "Direct SNI must honor family adult filtering",
            TlsSniInspectionStatus.BLOCKED,
            result.status
        )
    }

    // 7a. App-specific custom BLOCK: DNS versus proxy.
    @Test
    fun `app specific custom BLOCK applies on both DNS and proxy paths`() {
        val snapshot = snapshotFor(
            listOf(customRule("BLOCK", "app-block.example.test", appPackage = "com.example.app", id = "app-block"))
        )
        val policy = NetworkPolicy(adMatcherSnapshot = snapshot, isAdBlockerEnabled = true)

        val dnsDecision = NetworkPolicyEngine.evaluate(
            "app-block.example.test",
            PolicyContext.forFirewall(appPackage = "com.example.app", protocol = "DNS"),
            policy
        )
        assertTrue("DNS path must apply the app-specific BLOCK", dnsDecision is PolicyDecision.Block)

        // The proxy applies app-specific rules only with verified EXACT attribution.
        val proxyDecision = evaluateProxy(
            policy,
            "app-block.example.test",
            null,
            AppAttributionResolver.resolve(10101, arrayOf("com.example.app"))
        )
        assertFalse("Proxy path must apply the app-specific BLOCK", proxyDecision.allow)
    }

    // 7b. App-specific custom ALLOW: DNS versus proxy.
    @Test
    fun `app specific custom ALLOW applies on both DNS and proxy paths`() {
        val snapshot = snapshotFor(
            listOf(
                customRule("BLOCK", "global-block.example.test", id = "global-block"),
                customRule("ALLOW", "global-block.example.test", appPackage = "com.example.app", id = "app-allow")
            )
        )
        val policy = NetworkPolicy(adMatcherSnapshot = snapshot, isAdBlockerEnabled = true)

        val dnsDecision = NetworkPolicyEngine.evaluate(
            "global-block.example.test",
            PolicyContext.forFirewall(appPackage = "com.example.app", protocol = "DNS"),
            policy
        )
        assertTrue("DNS path must apply the app-specific ALLOW over the global block", dnsDecision.isAllowed)

        // With verified EXACT attribution the app-specific ALLOW wins on the proxy path.
        val proxyDecision = evaluateProxy(
            policy,
            "global-block.example.test",
            null,
            AppAttributionResolver.resolve(10101, arrayOf("com.example.app"))
        )
        assertTrue("Proxy path must apply the app-specific ALLOW over the global block", proxyDecision.allow)
    }

    // 8. App-specific rules with EXACT, SHARED_UID, SYSTEM, UNKNOWN and UNRESOLVED attribution.
    @Test
    fun `app specific rules apply only to EXACT attribution`() {
        val snapshot = snapshotFor(
            listOf(
                customRule("BLOCK", "app-only.example.test", appPackage = "com.example.app", id = "app-block"),
                customRule("BLOCK", "global-only.example.test", id = "global-block"),
                customRule("ALLOW", "global-only.example.test", appPackage = "com.example.app", id = "app-allow")
            )
        )
        val policy = NetworkPolicy(adMatcherSnapshot = snapshot, isAdBlockerEnabled = true)

        val exact = AppAttributionResolver.resolve(10101, arrayOf("com.example.app"))
        val shared = AppAttributionResolver.resolve(10201, arrayOf("com.example.one", "com.example.two"))
        val system = AppAttributionResolver.resolve(1000, arrayOf("android"))
        val unknown = AppAttributionResolver.resolve(10003, emptyArray())
        val unresolved = AppAttributionResolver.resolve(0, emptyArray())

        assertEquals(AppAttributionType.EXACT, exact.type)
        assertEquals(AppAttributionType.SHARED_UID, shared.type)
        assertEquals(AppAttributionType.SYSTEM, system.type)
        assertEquals(AppAttributionType.UNKNOWN, unknown.type)
        assertEquals(AppAttributionType.UNRESOLVED, unresolved.type)

        // Production passes an app package only when attribution is EXACT.
        listOf(shared, system, unknown, unresolved).forEach {
            assertNull("Non-EXACT attribution must not expose a primary package: ${it.type}", it.primaryPackage)
        }

        val exactContext = PolicyContext.forFirewall(
            appPackage = exact.primaryPackage,
            appUid = exact.uid,
            protocol = "DNS"
        )
        assertTrue(NetworkPolicyEngine.evaluate("app-only.example.test", exactContext, policy) is PolicyDecision.Block)
        assertTrue(NetworkPolicyEngine.evaluate("global-only.example.test", exactContext, policy).isAllowed)

        listOf(shared, system, unknown, unresolved).forEach { attribution ->
            val context = PolicyContext.forFirewall(
                appPackage = attribution.primaryPackage,
                appUid = attribution.uid,
                protocol = "DNS"
            )
            val appRule = NetworkPolicyEngine.evaluate("app-only.example.test", context, policy)
            assertTrue("${attribution.type} must not match an app-specific BLOCK", appRule.isAllowed)
            val globalRule = NetworkPolicyEngine.evaluate("global-only.example.test", context, policy)
            assertTrue("${attribution.type} must still match the global BLOCK", globalRule is PolicyDecision.Block)
        }
    }

    private fun snapshotFor(rules: List<AdCustomRuleEntity>): AdBlockMatcherSnapshot =
        AdBlockFilterEngine.buildMatcherSnapshot(
            context = context,
            enabledLists = emptyList(),
            customRules = rules,
            activeProfileId = "BALANCED",
            domainBudget = 10_000
        )

    private fun customRule(
        type: String,
        domain: String,
        appPackage: String? = null,
        id: String
    ): AdCustomRuleEntity {
        val validated = AdCustomRuleValidator.validate(
            ruleType = type,
            domainRaw = domain,
            appPackageRaw = appPackage,
            profileId = "BALANCED"
        ).getOrThrow()
        return validated.copy(id = id)
    }

    private fun evaluateProxy(
        policy: NetworkPolicy,
        host: String,
        pathAndQuery: String?,
        appAttribution: AppAttribution? = null
    ): ProxyFilterDecision {
        val policyRefField = NetGateVpnService::class.java.getDeclaredField("policyRef").apply { isAccessible = true }
        @Suppress("UNCHECKED_CAST")
        (policyRefField.get(service) as AtomicReference<NetworkPolicy>).set(policy)
        val method = NetGateVpnService::class.java
            .getDeclaredMethod(
                "evaluateProxyRequest",
                String::class.java,
                String::class.java,
                AppAttribution::class.java
            )
            .apply { isAccessible = true }
        return method.invoke(service, host, pathAndQuery, appAttribution) as ProxyFilterDecision
    }

    private fun tlsPacket(host: String): ByteArray {
        val hello = buildClientHello(host)
        return buildIpv4TcpPacket(hello, 443)
    }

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
