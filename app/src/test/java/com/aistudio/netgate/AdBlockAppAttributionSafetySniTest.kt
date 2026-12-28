package com.aistudio.netgate

import com.aistudio.netgate.service.AppAttributionResolver
import com.aistudio.netgate.service.TlsSniInspector
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AdBlockAppAttributionSafetySniTest {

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
    fun exactAttributionAppliesAppSpecificBlockOnSniPath() {
        val snapshot = snapshot(appBlocked = mapOf("com.example.app" to setOf("app-block.example.test")))

        assertTrue(
            TlsSniInspector.isBlockedHost(
                "app-block.example.test",
                snapshot = snapshot,
                appPackage = exactAttribution().primaryPackage
            )
        )
    }

    @Test
    fun exactAttributionAppliesAppSpecificAllowOnSniPath() {
        val snapshot = snapshot(
            globalBlocked = setOf("global-block.example.test"),
            appAllowed = mapOf("com.example.app" to setOf("global-block.example.test"))
        )

        assertFalse(
            TlsSniInspector.isBlockedHost(
                "global-block.example.test",
                snapshot = snapshot,
                appPackage = exactAttribution().primaryPackage
            )
        )
    }

    @Test
    fun nonExactAttributionCannotApplyAppSpecificBlockOnSniPath() {
        val snapshot = snapshot(appBlocked = mapOf("com.example.app" to setOf("app-only.example.test")))

        nonExactAttributions().forEach { attribution ->
            assertFalse(
                "${attribution.type} must not apply an app-specific BLOCK",
                TlsSniInspector.isBlockedHost(
                    "app-only.example.test",
                    snapshot = snapshot,
                    appPackage = attribution.primaryPackage
                )
            )
        }
    }

    @Test
    fun nonExactAttributionCannotUseAppSpecificAllowToBypassGlobalBlockOnSniPath() {
        val snapshot = snapshot(
            globalBlocked = setOf("global-only.example.test"),
            appAllowed = mapOf("com.example.app" to setOf("global-only.example.test"))
        )

        nonExactAttributions().forEach { attribution ->
            assertTrue(
                "${attribution.type} must still hit the global BLOCK",
                TlsSniInspector.isBlockedHost(
                    "global-only.example.test",
                    snapshot = snapshot,
                    appPackage = attribution.primaryPackage
                )
            )
        }
    }

    @Test
    fun globalCustomRulesApplyRegardlessOfAttributionOnSniPath() {
        val snapshot = snapshot(globalBlocked = setOf("global-only.example.test"))

        assertTrue(
            TlsSniInspector.isBlockedHost(
                "global-only.example.test",
                snapshot = snapshot,
                appPackage = exactAttribution().primaryPackage
            )
        )
        assertTrue(
            TlsSniInspector.isBlockedHost(
                "global-only.example.test",
                snapshot = snapshot,
                appPackage = null
            )
        )
    }

    @Test
    fun appSpecificRulesDoNotBecomeGlobalWhenAttributionIsMissing() {
        val snapshot = snapshot(appBlocked = mapOf("com.example.app" to setOf("app-only.example.test")))

        assertFalse(
            TlsSniInspector.isBlockedHost(
                "app-only.example.test",
                snapshot = snapshot,
                appPackage = null
            )
        )
    }
}