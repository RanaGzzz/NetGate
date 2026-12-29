package com.aistudio.netgate

import com.aistudio.netgate.data.model.AdBlockReason
import com.aistudio.netgate.service.AppAttributionResolver
import com.aistudio.netgate.service.policy.NetworkPolicy
import com.aistudio.netgate.service.policy.NetworkPolicyEngine
import com.aistudio.netgate.service.policy.PolicyContext
import com.aistudio.netgate.service.policy.PolicyDecision
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AdBlockAppAttributionSafetyDnsTest {

    private fun snapshot(
        globalBlocked: Set<String> = emptySet(),
        appBlocked: Map<String, Set<String>> = emptyMap(),
        appAllowed: Map<String, Set<String>> = emptyMap()
    ): com.aistudio.netgate.service.AdBlockMatcherSnapshot =
        com.aistudio.netgate.service.AdBlockMatcherSnapshot(
            blockedDomains = emptySet(),
            exceptionDomains = emptySet(),
            customBlockedDomains = globalBlocked.associateWith { "global-block" },
            customAppAllowedDomains = appAllowed,
            customAppBlockedDomains = appBlocked.mapValues { (_, domains) ->
                domains.associateWith { "app-block" }
            }
        )

    private fun exactAttribution() = AppAttributionResolver.resolve(10101, arrayOf("com.example.app"))

    private fun nonExactAttributions() = listOf(
        AppAttributionResolver.resolve(10201, arrayOf("com.example.one", "com.example.two")),
        AppAttributionResolver.resolve(1000, arrayOf("android")),
        AppAttributionResolver.resolve(10003, emptyArray()),
        AppAttributionResolver.resolve(0, emptyArray())
    )

    @Test
    fun exactAttributionAppliesAppSpecificBlockOnDnsPath() {
        val snapshot = snapshot(appBlocked = mapOf("com.example.app" to setOf("app-block.example.test")))
        val policy = NetworkPolicy(adMatcherSnapshot = snapshot, isAdBlockerEnabled = true)
        val exact = exactAttribution()

        val decision = NetworkPolicyEngine.evaluate(
            "app-block.example.test",
            PolicyContext.forFirewall(appPackage = exact.primaryPackage, protocol = "DNS"),
            policy
        )

        assertTrue(decision is PolicyDecision.Block)
        assertEquals(AdBlockReason.CUSTOM_RULE, (decision as PolicyDecision.Block).blockReason)
    }

    @Test
    fun exactAttributionAppliesAppSpecificAllowOnDnsPath() {
        val snapshot = snapshot(
            globalBlocked = setOf("global-block.example.test"),
            appAllowed = mapOf("com.example.app" to setOf("global-block.example.test"))
        )
        val policy = NetworkPolicy(adMatcherSnapshot = snapshot, isAdBlockerEnabled = true)
        val exact = exactAttribution()

        val decision = NetworkPolicyEngine.evaluate(
            "global-block.example.test",
            PolicyContext.forFirewall(appPackage = exact.primaryPackage, protocol = "DNS"),
            policy
        )

        assertTrue(decision is PolicyDecision.Allow)
    }

    @Test
    fun nonExactAttributionCannotApplyAppSpecificBlockOnDnsPath() {
        val snapshot = snapshot(appBlocked = mapOf("com.example.app" to setOf("app-only.example.test")))
        val policy = NetworkPolicy(adMatcherSnapshot = snapshot, isAdBlockerEnabled = true)

        nonExactAttributions().forEach { attribution ->
            val decision = NetworkPolicyEngine.evaluate(
                "app-only.example.test",
                PolicyContext.forFirewall(appPackage = attribution.primaryPackage, protocol = "DNS"),
                policy
            )
            assertTrue("${attribution.type} must not apply an app-specific BLOCK", decision is PolicyDecision.Allow)
        }
    }

    @Test
    fun nonExactAttributionCannotUseAppSpecificAllowToBypassGlobalBlockOnDnsPath() {
        val snapshot = snapshot(
            globalBlocked = setOf("global-only.example.test"),
            appAllowed = mapOf("com.example.app" to setOf("global-only.example.test"))
        )
        val policy = NetworkPolicy(adMatcherSnapshot = snapshot, isAdBlockerEnabled = true)

        nonExactAttributions().forEach { attribution ->
            val decision = NetworkPolicyEngine.evaluate(
                "global-only.example.test",
                PolicyContext.forFirewall(appPackage = attribution.primaryPackage, protocol = "DNS"),
                policy
            )
            assertTrue("${attribution.type} must still hit the global BLOCK", decision is PolicyDecision.Block)
            assertEquals(AdBlockReason.CUSTOM_RULE, (decision as PolicyDecision.Block).blockReason)
        }
    }

    @Test
    fun globalCustomRulesApplyRegardlessOfAttributionOnDnsPath() {
        val snapshot = snapshot(globalBlocked = setOf("global-only.example.test"))
        val policy = NetworkPolicy(adMatcherSnapshot = snapshot, isAdBlockerEnabled = true)

        val exactDecision = NetworkPolicyEngine.evaluate(
            "global-only.example.test",
            PolicyContext.forFirewall(appPackage = exactAttribution().primaryPackage, protocol = "DNS"),
            policy
        )
        val missingDecision = NetworkPolicyEngine.evaluate(
            "global-only.example.test",
            PolicyContext.forFirewall(protocol = "DNS"),
            policy
        )

        assertTrue(exactDecision is PolicyDecision.Block)
        assertTrue(missingDecision is PolicyDecision.Block)
    }

    @Test
    fun appSpecificRulesDoNotBecomeGlobalWhenAttributionIsMissing() {
        val snapshot = snapshot(appBlocked = mapOf("com.example.app" to setOf("app-only.example.test")))
        val policy = NetworkPolicy(adMatcherSnapshot = snapshot, isAdBlockerEnabled = true)

        val decision = NetworkPolicyEngine.evaluate(
            "app-only.example.test",
            PolicyContext.forFirewall(protocol = "DNS"),
            policy
        )

        assertTrue(decision is PolicyDecision.Allow)
    }
}