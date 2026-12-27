package com.aistudio.netgate.service

import com.aistudio.netgate.data.model.AdBlockReason
import com.aistudio.netgate.data.model.AdRuleSource
import com.aistudio.netgate.service.policy.NetworkPolicy
import java.net.Socket
import java.util.concurrent.atomic.AtomicBoolean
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
 * Focused coverage for verified app attribution on the local filtering proxy path.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ProxyAppAttributionPolicyTest {

    private lateinit var service: NetGateVpnService

    @Before
    fun setUp() {
        AppAttributionResolver.clearCache()
        service = Robolectric.buildService(NetGateVpnService::class.java).create().get()
    }

    @Test
    fun `exact attribution applies app-specific custom block on proxy path`() {
        val snapshot = snapshot(
            appBlocked = mapOf("com.example.app" to setOf("app-block.example.test"))
        )
        val policy = NetworkPolicy(adMatcherSnapshot = snapshot, isAdBlockerEnabled = true)

        val decision = evaluateProxy(policy, "app-block.example.test", exactAttribution())

        assertFalse(decision.allow)
        assertEquals(AdBlockReason.CUSTOM_RULE, decision.blockReason)
        assertEquals(AdRuleSource.CUSTOM_RULE, decision.provenance.source)
    }

    @Test
    fun `exact attribution applies app-specific allow over global custom block`() {
        val snapshot = snapshot(
            globalBlocked = setOf("global-block.example.test"),
            appAllowed = mapOf("com.example.app" to setOf("global-block.example.test"))
        )
        val policy = NetworkPolicy(adMatcherSnapshot = snapshot, isAdBlockerEnabled = true)

        val exactDecision = evaluateProxy(policy, "global-block.example.test", exactAttribution())
        assertTrue(exactDecision.allow)

        val sharedDecision = evaluateProxy(policy, "global-block.example.test", sharedAttribution())
        assertFalse(sharedDecision.allow)
        assertEquals(AdBlockReason.CUSTOM_RULE, sharedDecision.blockReason)
    }

    @Test
    fun `global custom block still applies to exact attribution`() {
        val snapshot = snapshot(
            globalBlocked = setOf("global-only.example.test")
        )
        val policy = NetworkPolicy(adMatcherSnapshot = snapshot, isAdBlockerEnabled = true)

        val decision = evaluateProxy(policy, "global-only.example.test", exactAttribution())

        assertFalse(decision.allow)
        assertEquals(AdBlockReason.CUSTOM_RULE, decision.blockReason)
    }

    @Test
    fun `non-exact attribution never applies app-specific block or allow rules`() {
        val snapshot = snapshot(
            globalBlocked = setOf("global-only.example.test"),
            appBlocked = mapOf("com.example.app" to setOf("app-only.example.test")),
            appAllowed = mapOf("com.example.app" to setOf("global-only.example.test"))
        )
        val policy = NetworkPolicy(adMatcherSnapshot = snapshot, isAdBlockerEnabled = true)

        val exact = exactAttribution()
        val shared = sharedAttribution()
        val system = AppAttributionResolver.resolve(1000, arrayOf("android"))
        val unknown = AppAttributionResolver.resolve(10003, emptyArray())
        val unresolved = AppAttributionResolver.resolve(0, emptyArray())

        assertEquals(AppAttributionType.EXACT, exact.type)
        assertEquals(AppAttributionType.SHARED_UID, shared.type)
        assertEquals(AppAttributionType.SYSTEM, system.type)
        assertEquals(AppAttributionType.UNKNOWN, unknown.type)
        assertEquals(AppAttributionType.UNRESOLVED, unresolved.type)

        listOf(shared, system, unknown, unresolved).forEach { attribution ->
            val appRule = evaluateProxy(policy, "app-only.example.test", attribution)
            assertTrue("${attribution.type} must not match an app-specific BLOCK", appRule.allow)

            val globalRule = evaluateProxy(policy, "global-only.example.test", attribution)
            assertFalse("${attribution.type} must still match the global BLOCK", globalRule.allow)
            assertEquals(AdBlockReason.CUSTOM_RULE, globalRule.blockReason)
        }

        assertFalse("EXACT must match the app-specific BLOCK", evaluateProxy(policy, "app-only.example.test", exact).allow)
    }

    @Test
    fun `local proxy passes only verified exact attribution into evaluation`() {
        val exact = exactAttribution()
        val captured = capturedProxyAttribution(exact)
        assertEquals(exact, captured)
    }

    @Test
    fun `local proxy strips shared UID attribution before evaluation`() {
        val shared = sharedAttribution()
        val captured = capturedProxyAttribution(shared)
        assertNull(captured)
    }

    private fun capturedProxyAttribution(
        attribution: AppAttribution
    ): AppAttribution? {
        val captured = AtomicReference<AppAttribution?>(null)
        val called = AtomicBoolean(false)
        val proxy = LocalFilteringProxyServer(
            port = 0,
            stripTrackingParams = false,
            protectSocket = { true },
            evaluateRequest = { _, _ -> ProxyFilterDecision(allow = false, reason = "fallback") },
            evaluateRequestForAttribution = { appAttribution, _, _ ->
                called.set(true)
                captured.set(appAttribution)
                ProxyFilterDecision(allow = false, reason = "attribution test block")
            },
            resolveClientAttribution = { attribution },
            onRequestLogged = { _, _ -> }
        )
        assertTrue(proxy.start())
        try {
            Socket("127.0.0.1", proxy.boundPort).use { client ->
                client.soTimeout = 4_000
                client.getOutputStream().write(
                    "CONNECT example.test:443 HTTP/1.1\r\nHost: example.test\r\n\r\n".toByteArray()
                )
                client.getOutputStream().flush()
                val buffer = ByteArray(256)
                val read = client.getInputStream().read(buffer)
                assertTrue(read > 0)
                assertTrue(String(buffer, 0, read).contains("403"))
            }
        } finally {
            proxy.stop()
        }
        assertTrue(called.get())
        return captured.get()
    }

    private fun evaluateProxy(
        policy: NetworkPolicy,
        host: String,
        appAttribution: AppAttribution?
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
        return method.invoke(service, host, null, appAttribution) as ProxyFilterDecision
    }

    private fun exactAttribution(): AppAttribution =
        AppAttributionResolver.resolve(10101, arrayOf("com.example.app"))

    private fun sharedAttribution(): AppAttribution =
        AppAttributionResolver.resolve(10201, arrayOf("com.example.one", "com.example.two"))

    private fun snapshot(
        globalBlocked: Set<String> = emptySet(),
        appBlocked: Map<String, Set<String>> = emptyMap(),
        appAllowed: Map<String, Set<String>> = emptyMap()
    ): AdBlockMatcherSnapshot = AdBlockMatcherSnapshot(
        blockedDomains = emptySet(),
        exceptionDomains = emptySet(),
        customBlockedDomains = globalBlocked.associateWith { "global-block" },
        customAppAllowedDomains = appAllowed,
        customAppBlockedDomains = appBlocked.mapValues { (_, domains) ->
            domains.associateWith { "app-block" }
        }
    )
}
