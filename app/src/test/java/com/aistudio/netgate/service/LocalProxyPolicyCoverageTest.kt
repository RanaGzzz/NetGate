package com.aistudio.netgate.service

import com.aistudio.netgate.data.local.WebsiteRuleEntity
import com.aistudio.netgate.data.local.WebsiteRuleType
import com.aistudio.netgate.data.model.AdBlockProvenance
import com.aistudio.netgate.data.model.AdBlockReason
import com.aistudio.netgate.data.model.AdRuleSource
import com.aistudio.netgate.data.model.AdultContentFilterMode
import com.aistudio.netgate.data.model.AdultContentFilteringConfig

import com.aistudio.netgate.data.model.FamilyPolicyExceptions
import com.aistudio.netgate.data.model.FamilyPolicyOverrides
import com.aistudio.netgate.data.model.FirewallPreferencesState
import com.aistudio.netgate.data.model.ResolvedFamilyPolicy
import com.aistudio.netgate.data.model.SmartProtectionProfile
import com.aistudio.netgate.data.model.WebsiteFilterMode
import com.aistudio.netgate.service.policy.NetworkPolicy
import com.aistudio.netgate.service.policy.NetworkPolicyEngine
import com.aistudio.netgate.service.policy.PolicyContext
import com.aistudio.netgate.service.policy.PolicyDecision
import java.io.IOException
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.atomic.AtomicReference
import kotlin.concurrent.thread
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Focused coverage for policy-evaluated decisions through real LocalFilteringProxyServer socket
 * requests. Decisions are produced by NetworkPolicyEngine (firewall context, HTTPS protocol),
 * mirroring NetGateVpnService.evaluateProxyRequest. Response outcomes (403/200) and logged
 * decisions are asserted.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class LocalProxyPolicyCoverageTest {

    // ---------- helpers ----------

    private fun upstreamServer(): ServerSocket =
        ServerSocket(0, 8, InetAddress.getByName("127.0.0.1")).also { ss ->
            thread(isDaemon = true) {
                while (!ss.isClosed) {
                    val c = runCatching { ss.accept() }.getOrNull() ?: break
                    thread(isDaemon = true) { runCatching { c.getInputStream().read() } }
                }
            }
        }

    private fun readResponse(client: Socket): String {
        client.soTimeout = 4_000
        val buf = ByteArray(512)
        val n = runCatching { client.getInputStream().read(buf) }.getOrDefault(-1)
        return if (n <= 0) "" else String(buf, 0, n)
    }

    private fun sendConnect(proxyPort: Int, host: String, port: Int = 443): Socket {
        val client = Socket("127.0.0.1", proxyPort)
        client.soTimeout = 4_000
        client.getOutputStream().write(
            "CONNECT $host:$port HTTP/1.1\r\nHost: $host\r\n\r\n".toByteArray()
        )
        client.getOutputStream().flush()
        return client
    }

    private fun policyProxy(
        policy: NetworkPolicy,
        logged: MutableList<ProxyFilterDecision>,
        attribution: AppAttribution? = null,
        upstream: ServerSocket? = null
    ): LocalFilteringProxyServer {
        val resolveAttribution: ((Socket) -> AppAttribution?)? = if (attribution == null) null else ({ attribution })
        val evaluateForAttribution: ((AppAttribution?, String, String?) -> ProxyFilterDecision)? =
            { appAttr, host, pathAndQuery ->
                val exactPackage = appAttr?.takeIf { it.type == AppAttributionType.EXACT }
                    ?.primaryPackage?.takeIf { it.isNotBlank() }
                NetworkPolicyEngine.evaluate(
                    host,
                    PolicyContext.forFirewall(
                        appPackage = exactPackage,
                        pathAndQuery = pathAndQuery,
                        protocol = "HTTPS"
                    ),
                    policy
                ).toProxyFilterDecision()
            }
        return LocalFilteringProxyServer(
            port = 0,
            stripTrackingParams = false,
            protectSocket = { true },
            resolveTargetAddresses = { listOf(InetAddress.getByName("127.0.0.1")) },
            resolveClientAttribution = resolveAttribution,
            evaluateRequest = { host, pathAndQuery ->
                NetworkPolicyEngine.evaluate(
                    host,
                    PolicyContext.forFirewall(pathAndQuery = pathAndQuery, protocol = "HTTPS"),
                    policy
                ).toProxyFilterDecision()
            },
            evaluateRequestForAttribution = evaluateForAttribution,
            onRequestLogged = { _, d -> synchronized(logged) { logged.add(d) } }
        )
    }

    private fun snapshotWithOwner(domain: String, listId: String, listTitle: String): AdBlockMatcherSnapshot {
        val meta = com.aistudio.netgate.service.AdRuleMatchMeta(listId, listTitle, AdBlockReason.TRACKER)
        return com.aistudio.netgate.service.AdBlockMatcherSnapshot(
            blockedDomains = setOf(domain),
            exceptionDomains = emptySet(),
            ownerListIndex = mapOf(domain to 0.toByte()),
            ownerListMeta = listOf(meta)
        )
    }

    private fun adultMeta() = com.aistudio.netgate.service.AdRuleMatchMeta(
        "netapi_adult_strict", "Adult List", AdBlockReason.ADS
    )

    private fun adultSnapshot(domain: String): com.aistudio.netgate.service.AdBlockMatcherSnapshot =
        com.aistudio.netgate.service.AdBlockMatcherSnapshot(
            blockedDomains = emptySet(),
            exceptionDomains = emptySet(),
            adultBlockedDomains = setOf(domain),
            adultOwnerListIndex = mapOf(domain to 0.toByte()),
            adultOwnerListMeta = listOf(adultMeta()),
            adultLoadComplete = true
        )

    private fun adultFamilyPolicy(): ResolvedFamilyPolicy =
        com.aistudio.netgate.data.model.FamilyPolicyResolver.resolveForProfile(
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

    // ---------- tests ----------

    @Test
    fun `website block rule blocks real proxy request`() {
        val policy = NetworkPolicy.fromPreferencesAndRules(
            prefs = FirewallPreferencesState(
                websiteFilterMode = WebsiteFilterMode.BLOCKLIST,
                isAdBlockerEnabled = true
            ),
            websiteRules = listOf(
                WebsiteRuleEntity(domain = "website-blocked.example.test", ruleType = WebsiteRuleType.BLOCK, isEnabled = true)
            ),
            adMatcher = com.aistudio.netgate.service.AdBlockMatcherSnapshot.EMPTY
        )
        val logged = mutableListOf<ProxyFilterDecision>()
        val proxy = policyProxy(policy, logged)
        assertTrue(proxy.start())
        try {
            val client = sendConnect(proxy.boundPort, "website-blocked.example.test")
            val resp = readResponse(client)
            client.close()
            assertTrue("expected 403, got '$resp'", resp.contains("403"))
            val d = synchronized(logged) { logged.toList() }.firstOrNull()
            assertNotNull(d)
            assertFalse(d!!.allow)
        } finally {
            proxy.stop()
        }
    }

    @Test
    fun `website allow rule allows real proxy request despite ad match`() {
        val snapshot = com.aistudio.netgate.service.AdBlockMatcherSnapshot(
            blockedDomains = setOf("allowed-tracker.example.test"),
            exceptionDomains = emptySet()
        )
        val policy = NetworkPolicy.fromPreferencesAndRules(
            prefs = FirewallPreferencesState(
                websiteFilterMode = WebsiteFilterMode.BLOCKLIST,
                isAdBlockerEnabled = true
            ),
            websiteRules = listOf(
                WebsiteRuleEntity(domain = "allowed-tracker.example.test", ruleType = WebsiteRuleType.ALLOW, isEnabled = true)
            ),
            adMatcher = snapshot
        )
        val logged = mutableListOf<ProxyFilterDecision>()
        val upstream = upstreamServer()
        val proxy = policyProxy(policy, logged)
        assertTrue(proxy.start())
        try {
            val client = sendConnect(proxy.boundPort, "allowed-tracker.example.test", upstream.localPort)
            val resp = readResponse(client)
            client.close()
            assertTrue("expected 200, got '$resp'", resp.contains("200"))
        } finally {
            proxy.stop()
            upstream.close()
        }
    }

    @Test
    fun `website rule specificity blocks child while allowing sibling on real proxy`() {
        val policy = NetworkPolicy.fromPreferencesAndRules(
            prefs = FirewallPreferencesState(
                websiteFilterMode = WebsiteFilterMode.BLOCKLIST,
                isAdBlockerEnabled = true
            ),
            websiteRules = listOf(
                WebsiteRuleEntity(domain = "example.test", ruleType = WebsiteRuleType.ALLOW, isEnabled = true),
                WebsiteRuleEntity(domain = "ads.example.test", ruleType = WebsiteRuleType.BLOCK, isEnabled = true)
            ),
            adMatcher = com.aistudio.netgate.service.AdBlockMatcherSnapshot.EMPTY
        )
        val logged = mutableListOf<ProxyFilterDecision>()
        val upstream = upstreamServer()
        val proxy = policyProxy(policy, logged)
        assertTrue(proxy.start())
        try {
            val c1 = sendConnect(proxy.boundPort, "ads.example.test")
            val r1 = readResponse(c1); c1.close()
            assertTrue("expected 403 for ads, got '$r1'", r1.contains("403"))

            val c2 = sendConnect(proxy.boundPort, "docs.example.test", upstream.localPort)
            val r2 = readResponse(c2); c2.close()
            assertTrue("expected 200 for docs, got '$r2'", r2.contains("200"))
        } finally {
            proxy.stop()
            upstream.close()
        }
    }

    @Test
    fun `whitelist lockdown blocks non-allowlisted real proxy request`() {
        val policy = NetworkPolicy.fromPreferencesAndRules(
            prefs = FirewallPreferencesState(
                websiteFilterMode = WebsiteFilterMode.WHITELIST_ONLY,
                isAdBlockerEnabled = true
            ),
            websiteRules = listOf(
                WebsiteRuleEntity(domain = "allowed.example.test", ruleType = WebsiteRuleType.ALLOW, isEnabled = true)
            ),
            adMatcher = com.aistudio.netgate.service.AdBlockMatcherSnapshot.EMPTY
        )
        val logged = mutableListOf<ProxyFilterDecision>()
        val proxy = policyProxy(policy, logged)
        assertTrue(proxy.start())
        try {
            val client = sendConnect(proxy.boundPort, "other.example.test")
            val resp = readResponse(client)
            client.close()
            assertTrue("expected 403, got '$resp'", resp.contains("403"))
            val d = synchronized(logged) { logged.toList() }.firstOrNull()
            assertNotNull(d)
            assertTrue(resp.lowercase().contains("whitelist") || (d!!.reason.contains("Whitelist")))
        } finally {
            proxy.stop()
        }
    }

    @Test
    fun `essential passthrough allows real proxy request despite ad rule`() {
        val snapshot = com.aistudio.netgate.service.AdBlockMatcherSnapshot(
            blockedDomains = setOf("connectivitycheck.gstatic.com"),
            exceptionDomains = emptySet()
        )
        val policy = NetworkPolicy(
            adMatcherSnapshot = snapshot,
            isAdBlockerEnabled = true,
            isEssentialPassthroughEnabled = true
        )
        val logged = mutableListOf<ProxyFilterDecision>()
        val upstream = upstreamServer()
        val proxy = policyProxy(policy, logged)
        assertTrue(proxy.start())
        try {
            val client = sendConnect(proxy.boundPort, "connectivitycheck.gstatic.com", upstream.localPort)
            val resp = readResponse(client)
            client.close()
            assertTrue("expected 200, got '$resp'", resp.contains("200"))
        } finally {
            proxy.stop()
            upstream.close()
        }
    }

    @Test
    fun `youtube ad domain blocks real proxy request`() {
        val policy = NetworkPolicy(
            adMatcherSnapshot = com.aistudio.netgate.service.AdBlockMatcherSnapshot.EMPTY,
            isYoutubeAdBlockEnabled = true
        )
        val logged = mutableListOf<ProxyFilterDecision>()
        val proxy = policyProxy(policy, logged)
        assertTrue(proxy.start())
        try {
            val client = sendConnect(proxy.boundPort, "ads.youtube.com")
            val resp = readResponse(client)
            client.close()
            assertTrue("expected 403, got '$resp'", resp.contains("403"))
            val d = synchronized(logged) { logged.toList() }.firstOrNull()
            assertNotNull(d)
            assertTrue(d!!.isAdBlock)
        } finally {
            proxy.stop()
        }
    }

    @Test
    fun `family adult filter blocks real proxy request`() {
        val snapshot = adultSnapshot("adult.example.test")
        val policy = NetworkPolicy(
            adMatcherSnapshot = snapshot,
            isAdBlockerEnabled = false,
            familyPolicy = adultFamilyPolicy()
        )
        val logged = mutableListOf<ProxyFilterDecision>()
        val proxy = policyProxy(policy, logged)
        assertTrue(proxy.start())
        try {
            val client = sendConnect(proxy.boundPort, "adult.example.test")
            val resp = readResponse(client)
            client.close()
            assertTrue("expected 403, got '$resp'", resp.contains("403"))
        } finally {
            proxy.stop()
        }
    }

    @Test
    fun `filter list blocking keeps provenance on real proxy path`() {
        val domain = "tracker.example.test"
        val snapshot = snapshotWithOwner(domain, "easylist_privacy", "EasyPrivacy")
        val policy = NetworkPolicy(
            adMatcherSnapshot = snapshot,
            isAdBlockerEnabled = true
        )
        val logged = mutableListOf<ProxyFilterDecision>()
        val proxy = policyProxy(policy, logged)
        assertTrue(proxy.start())
        try {
            val client = sendConnect(proxy.boundPort, domain)
            val resp = readResponse(client)
            client.close()
            assertTrue("expected 403, got '$resp'", resp.contains("403"))
            val d = synchronized(logged) { logged.toList() }.firstOrNull()
            assertNotNull(d)
            assertFalse(d!!.allow)
            assertEquals(com.aistudio.netgate.data.model.AdRuleSource.FILTER_LIST, d.provenance.source)
            assertEquals("easylist_privacy", d.provenance.sourceListId)
            assertEquals("EasyPrivacy", d.provenance.sourceListTitle)
        } finally {
            proxy.stop()
        }
    }

    @Test
    fun `exact attribution applies app-specific custom block on real proxy path`() {
        val snapshot = com.aistudio.netgate.service.AdBlockMatcherSnapshot(
            blockedDomains = emptySet(),
            exceptionDomains = emptySet(),
            customBlockedDomains = emptyMap(),
            customAppBlockedDomains = mapOf(
                "com.example.app" to mapOf("app-block.example.test" to "app-block")
            )
        )
        val policy = NetworkPolicy(adMatcherSnapshot = snapshot, isAdBlockerEnabled = true)
        val exactAttr = com.aistudio.netgate.service.AppAttributionResolver.resolve(10101, arrayOf("com.example.app"))
        assertEquals(AppAttributionType.EXACT, exactAttr.type)

        // Blocked app-specific domain
        val logged1 = mutableListOf<ProxyFilterDecision>()
        val proxy1 = policyProxy(policy, logged1, attribution = exactAttr)
        assertTrue(proxy1.start())
        try {
            val client = sendConnect(proxy1.boundPort, "app-block.example.test")
            val resp = readResponse(client)
            client.close()
            assertTrue("expected 403, got '$resp'", resp.contains("403"))
        } finally {
            proxy1.stop()
        }

        // App-specific allow over global block
        val snapshot2 = com.aistudio.netgate.service.AdBlockMatcherSnapshot(
            blockedDomains = emptySet(),
            exceptionDomains = emptySet(),
            customBlockedDomains = mapOf("global-block.example.test" to "global-block"),
            customAppAllowedDomains = mapOf(
                "com.example.app" to setOf("global-block.example.test")
            )
        )
        val policy2 = NetworkPolicy(adMatcherSnapshot = snapshot2, isAdBlockerEnabled = true)
        val logged2 = mutableListOf<ProxyFilterDecision>()
        val upstream = upstreamServer()
        val proxy2 = policyProxy(policy2, logged2, attribution = exactAttr)
        assertTrue(proxy2.start())
        try {
            val client = sendConnect(proxy2.boundPort, "global-block.example.test", upstream.localPort)
            val resp = readResponse(client)
            client.close()
            assertTrue("expected 200, got '$resp'", resp.contains("200"))
        } finally {
            proxy2.stop()
            upstream.close()
        }
    }

    @Test
    fun `non-exact attribution does not receive app-specific rules on real proxy path`() {
        val snapshot = com.aistudio.netgate.service.AdBlockMatcherSnapshot(
            blockedDomains = emptySet(),
            exceptionDomains = emptySet(),
            customBlockedDomains = mapOf("global-only.example.test" to "global-block"),
            customAppBlockedDomains = mapOf(
                "com.example.app" to mapOf("app-only.example.test" to "app-block")
            )
        )
        val policy = NetworkPolicy(adMatcherSnapshot = snapshot, isAdBlockerEnabled = true)

        // Shared UID attribution -> resolveClientAttribution returns null (production behavior)
        val sharedAttr = com.aistudio.netgate.service.AppAttributionResolver.resolve(10201, arrayOf("com.example.one", "com.example.two"))
        // Confirm non-exact
        assertFalse(sharedAttr.type == AppAttributionType.EXACT)

        // App-specific block must not apply -> allowed (needs upstream)
        val logged1 = mutableListOf<ProxyFilterDecision>()
        val upstream1 = upstreamServer()
        val proxy1 = policyProxy(policy, logged1, attribution = null) // null => non-exact path
        assertTrue(proxy1.start())
        try {
            val client = sendConnect(proxy1.boundPort, "app-only.example.test", upstream1.localPort)
            val resp = readResponse(client)
            client.close()
            assertTrue("expected 200 (app-specific block not applied), got '$resp'", resp.contains("200"))
        } finally {
            proxy1.stop()
            upstream1.close()
        }

        // Global block still applies -> 403
        val logged2 = mutableListOf<ProxyFilterDecision>()
        val proxy2 = policyProxy(policy, logged2, attribution = null)
        assertTrue(proxy2.start())
        try {
            val client = sendConnect(proxy2.boundPort, "global-only.example.test")
            val resp = readResponse(client)
            client.close()
            assertTrue("expected 403 (global block applies), got '$resp'", resp.contains("403"))
        } finally {
            proxy2.stop()
        }
    }
}
