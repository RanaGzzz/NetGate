package com.aistudio.netgate.service

import com.aistudio.netgate.data.model.AdBlockDiagnosticOrigin
import com.aistudio.netgate.data.model.AdBlockProvenance
import com.aistudio.netgate.data.model.DnsQueryStatus
import com.aistudio.netgate.data.model.EnforcementOutcome
import com.aistudio.netgate.data.model.StreamingEvidenceSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ProxyDiagnosticAttributionTest {

    private fun exactAttribution() = AppAttributionResolver.resolve(10101, arrayOf("com.example.exact"))

    private fun sharedAttribution() = AppAttribution(
        uid = 10201,
        type = AppAttributionType.SHARED_UID,
        packages = listOf("com.example.one", "com.example.two"),
        resolved = true
    )

    private fun systemAttribution() = AppAttribution(
        uid = 1000,
        type = AppAttributionType.SYSTEM,
        packages = listOf("android"),
        resolved = true
    )

    private fun decision(
        appAttribution: AppAttribution? = null,
        appPackage: String = "",
        appName: String = ""
    ) = ProxyFilterDecision(
        allow = false,
        reason = "Ad & Tracker Filter",
        isAdBlock = true,
        filterListName = "EasyPrivacy",
        blockReason = com.aistudio.netgate.data.model.AdBlockReason.ADS,
        appPackage = appPackage,
        appName = appName,
        appAttribution = appAttribution,
        fullUrl = "https://proxy.example.test/path",
        provenance = AdBlockProvenance.UNKNOWN
    )

    @Test
    fun proxyBlockedDiagnosticPreservesExactAttributionOnWriteAccepted() {
        AdBlockDiagnosticsHub.clear()
        val controller = Robolectric.buildService(NetGateVpnService::class.java).create()
        try {
            val service = controller.get()
            val attribution = exactAttribution()
            val method = NetGateVpnService::class.java.getDeclaredMethod(
                "handleProxyBlockResponseWritten",
                String::class.java,
                ProxyFilterDecision::class.java,
                Boolean::class.javaPrimitiveType
            )
            method.isAccessible = true
            method.invoke(service, "proxy-exact.example.test", decision(attribution, "com.example.exact", "Exact"), true)

            val event = AdBlockDiagnosticsHub.snapshot()
                .first { it.domain == "proxy-exact.example.test" }
            assertEquals(AppAttributionType.EXACT, event.appAttribution?.type)
            assertEquals("com.example.exact", event.appAttribution?.primaryPackage)
            assertEquals(EnforcementOutcome.WRITE_ACCEPTED, event.enforcementOutcome)
        } finally {
            controller.destroy()
        }
    }

    @Test
    fun proxyBlockedDiagnosticPreservesExactAttributionOnWriteFailed() {
        AdBlockDiagnosticsHub.clear()
        val controller = Robolectric.buildService(NetGateVpnService::class.java).create()
        try {
            val service = controller.get()
            val attribution = exactAttribution()
            val method = NetGateVpnService::class.java.getDeclaredMethod(
                "handleProxyBlockResponseWritten",
                String::class.java,
                ProxyFilterDecision::class.java,
                Boolean::class.javaPrimitiveType
            )
            method.isAccessible = true
            method.invoke(service, "proxy-exact-failed.example.test", decision(attribution, "com.example.exact", "Exact"), false)

            val event = AdBlockDiagnosticsHub.snapshot()
                .first { it.domain == "proxy-exact-failed.example.test" }
            assertEquals(AppAttributionType.EXACT, event.appAttribution?.type)
            assertEquals(EnforcementOutcome.WRITE_FAILED, event.enforcementOutcome)
        } finally {
            controller.destroy()
        }
    }

    @Test
    fun proxyBlockedDiagnosticPreservesNonExactAttribution() {
        AdBlockDiagnosticsHub.clear()
        val controller = Robolectric.buildService(NetGateVpnService::class.java).create()
        try {
            val service = controller.get()
            val attribution = sharedAttribution()
            val method = NetGateVpnService::class.java.getDeclaredMethod(
                "handleProxyBlockResponseWritten",
                String::class.java,
                ProxyFilterDecision::class.java,
                Boolean::class.javaPrimitiveType
            )
            method.isAccessible = true
            method.invoke(service, "proxy-shared.example.test", decision(attribution), true)

            val event = AdBlockDiagnosticsHub.snapshot()
                .first { it.domain == "proxy-shared.example.test" }
            assertEquals(AppAttributionType.SHARED_UID, event.appAttribution?.type)
            assertNull(event.appAttribution?.primaryPackage)
            assertEquals(listOf("com.example.one", "com.example.two"), event.appAttribution?.packages)
        } finally {
            controller.destroy()
        }
    }

    @Test
    fun proxyBlockedDiagnosticPreservesSystemAttribution() {
        AdBlockDiagnosticsHub.clear()
        val controller = Robolectric.buildService(NetGateVpnService::class.java).create()
        try {
            val service = controller.get()
            val attribution = systemAttribution()
            val method = NetGateVpnService::class.java.getDeclaredMethod(
                "handleProxyBlockResponseWritten",
                String::class.java,
                ProxyFilterDecision::class.java,
                Boolean::class.javaPrimitiveType
            )
            method.isAccessible = true
            method.invoke(service, "proxy-system.example.test", decision(attribution), true)

            val event = AdBlockDiagnosticsHub.snapshot()
                .first { it.domain == "proxy-system.example.test" }
            assertEquals(AppAttributionType.SYSTEM, event.appAttribution?.type)
            assertEquals(listOf("android"), event.appAttribution?.packages)
        } finally {
            controller.destroy()
        }
    }

    @Test
    fun proxyBlockedDiagnosticKeepsMissingAttributionNull() {
        AdBlockDiagnosticsHub.clear()
        val controller = Robolectric.buildService(NetGateVpnService::class.java).create()
        try {
            val service = controller.get()
            val method = NetGateVpnService::class.java.getDeclaredMethod(
                "handleProxyBlockResponseWritten",
                String::class.java,
                ProxyFilterDecision::class.java,
                Boolean::class.javaPrimitiveType
            )
            method.isAccessible = true
            method.invoke(service, "proxy-missing.example.test", decision(null, "com.unverified.app", "Unverified"), true)

            val event = AdBlockDiagnosticsHub.snapshot()
                .first { it.domain == "proxy-missing.example.test" }
            assertNull(event.appAttribution)
            assertEquals("com.unverified.app", event.appPackage)
        } finally {
            controller.destroy()
        }
    }

    @Test
    fun proxyAllowedDiagnosticPreservesAttributionThroughHandleProxyLogged() {
        AdBlockDiagnosticsHub.clear()
        StreamingDiagnosticsHub.clear()
        StreamingDiagnostics.enabled = true
        val controller = Robolectric.buildService(NetGateVpnService::class.java).create()
        try {
            val service = controller.get()
            val attribution = sharedAttribution()
            val method = NetGateVpnService::class.java.getDeclaredMethod(
                "handleProxyLogged",
                String::class.java,
                ProxyFilterDecision::class.java
            )
            method.isAccessible = true
            method.invoke(
                service,
                "proxy-allowed.example.test",
                ProxyFilterDecision(
                    allow = true,
                    reason = "Allowed",
                    fullUrl = "https://proxy-allowed.example.test/path",
                    appAttribution = attribution
                )
            )

            val event = StreamingDiagnosticsHub.snapshot()
                .first { it.domain == "proxy-allowed.example.test" && it.evidenceSource == StreamingEvidenceSource.HTTPS_PROXY }
            assertEquals(AppAttributionType.SHARED_UID, event.appAttribution?.type)
        } finally {
            StreamingDiagnostics.enabled = false
            controller.destroy()
        }
    }

    @Test
    fun legacyProxyEventWithAbsentAttributionStaysNull() {
        AdBlockDiagnosticsHub.clear()
        val event = com.aistudio.netgate.data.model.AdBlockDiagnosticEvent(
            id = 1L,
            timestampMs = System.currentTimeMillis(),
            origin = AdBlockDiagnosticOrigin.HTTPS_PROXY,
            domain = "legacy-proxy.example.test",
            decision = com.aistudio.netgate.data.model.AdBlockDiagnosticDecision.BLOCKED,
            enforcementOutcome = EnforcementOutcome.NOT_APPLICABLE
        )
        AdBlockDiagnosticsHub.recordEvent(event)
        val stored = AdBlockDiagnosticsHub.snapshot().first { it.domain == "legacy-proxy.example.test" }
        assertNull(stored.appAttribution)
    }
}
