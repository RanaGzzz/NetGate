package com.aistudio.netgate.service

import com.aistudio.netgate.data.model.AdBlockDiagnosticDecision
import com.aistudio.netgate.data.model.AdBlockDiagnosticOrigin
import com.aistudio.netgate.data.model.AdBlockProvenance
import com.aistudio.netgate.data.model.AdBlockReason
import com.aistudio.netgate.data.model.AdRuleSource
import com.aistudio.netgate.data.model.EnforcementOutcome
import com.aistudio.netgate.data.model.DiagnosticEvidenceCategory
import com.aistudio.netgate.data.model.DiagnosticEvidenceClassifier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.net.Socket
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class LocalProxyWriteOutcomeTest {

    private fun blockedDecision() = ProxyFilterDecision(
        allow = false,
        reason = "Ad & Tracker Filter",
        isAdBlock = true,
        filterListName = "EasyPrivacy",
        blockReason = AdBlockReason.ADS,
        provenance = AdBlockProvenance(
            source = AdRuleSource.FILTER_LIST,
            sourceListId = "easylist_privacy",
            sourceListTitle = "EasyPrivacy",
            matchedRuleDomain = "tracker.example.test"
        )
    )

    private fun newProxy(outcomes: MutableList<Boolean>, latch: CountDownLatch): LocalFilteringProxyServer {
        return LocalFilteringProxyServer(
            port = 0,
            stripTrackingParams = false,
            protectSocket = { true },
            evaluateRequest = { _, _ -> blockedDecision() },
            onRequestLogged = { _, _ -> },
            onBlockResponseWritten = { _, _, writeAccepted ->
                synchronized(outcomes) { outcomes.add(writeAccepted) }
                latch.countDown()
            }
        )
    }

    @Test
    fun `successful complete block response write reports WRITE_ACCEPTED`() {
        val outcomes = mutableListOf<Boolean>()
        val latch = CountDownLatch(1)
        val proxy = newProxy(outcomes, latch)
        assertTrue(proxy.start())
        try {
            Socket("127.0.0.1", proxy.boundPort).use { client ->
                client.soTimeout = 4_000
                client.getOutputStream().write(
                    "CONNECT tracker.example.test:443 HTTP/1.1\r\nHost: tracker.example.test\r\n\r\n".toByteArray()
                )
                client.getOutputStream().flush()
                val buffer = ByteArray(512)
                val read = client.getInputStream().read(buffer)
                assertTrue(read > 0)
                assertTrue(String(buffer, 0, read).contains("403"))
            }
            assertTrue(latch.await(5, TimeUnit.SECONDS))
            assertEquals(listOf(true), synchronized(outcomes) { outcomes.toList() })
        } finally {
            proxy.stop()
        }
    }

    @Test
    fun `multiple blocked requests retain independent outcomes`() {
        val outcomes = mutableListOf<Boolean>()
        val latch = CountDownLatch(2)
        val proxy = newProxy(outcomes, latch)
        assertTrue(proxy.start())
        try {
            Socket("127.0.0.1", proxy.boundPort).use { client ->
                client.soTimeout = 4_000
                client.getOutputStream().write(
                    "CONNECT tracker.example.test:443 HTTP/1.1\r\nHost: tracker.example.test\r\n\r\n".toByteArray()
                )
                client.getOutputStream().flush()
                val buffer = ByteArray(512)
                assertTrue(client.getInputStream().read(buffer) > 0)
            }
            Socket("127.0.0.1", proxy.boundPort).use { client ->
                client.soTimeout = 4_000
                client.getOutputStream().write(
                    "CONNECT tracker.example.test:443 HTTP/1.1\r\nHost: tracker.example.test\r\n\r\n".toByteArray()
                )
                client.getOutputStream().flush()
                val buffer = ByteArray(512)
                assertTrue(client.getInputStream().read(buffer) > 0)
            }
            assertTrue(latch.await(5, TimeUnit.SECONDS))
            assertEquals(2, synchronized(outcomes) { outcomes.size })
        } finally {
            proxy.stop()
        }
    }

    @Test
    fun `block decision without write result is not confirmed enforcement`() {
        val event = com.aistudio.netgate.data.model.AdBlockDiagnosticEvent(
            id = 1L,
            timestampMs = 1L,
            origin = AdBlockDiagnosticOrigin.HTTPS_PROXY,
            domain = "tracker.example.test",
            decision = AdBlockDiagnosticDecision.BLOCKED,
            enforcementOutcome = EnforcementOutcome.NOT_APPLICABLE
        )
        assertNotEquals(DiagnosticEvidenceCategory.CONFIRMED_ENFORCEMENT, DiagnosticEvidenceClassifier.categoryFor(event))
    }

    @Test
    fun `handleProxyBlockResponseWritten records exactly one diagnostic outcome`() {
        val controller = Robolectric.buildService(NetGateVpnService::class.java).create()
        try {
            val service = controller.get()
            val domain = "proxy-outcome.example.test"
            val decision = blockedDecision()
            com.aistudio.netgate.service.AdBlockDiagnosticsHub.clear()
            val method = NetGateVpnService::class.java.getDeclaredMethod(
                "handleProxyBlockResponseWritten",
                String::class.java,
                ProxyFilterDecision::class.java,
                Boolean::class.javaPrimitiveType
            )
            method.isAccessible = true
            method.invoke(service, domain, decision, true)

            val events = com.aistudio.netgate.service.AdBlockDiagnosticsHub.snapshot()
                .filter { it.domain == domain && it.origin == AdBlockDiagnosticOrigin.HTTPS_PROXY }
            assertEquals(1, events.size)
            assertEquals(EnforcementOutcome.WRITE_ACCEPTED, events.first().enforcementOutcome)
        } finally {
            controller.destroy()
        }
    }

    @Test
    fun `handleProxyBlockResponseWritten records independent outcomes for multiple requests`() {
        val controller = Robolectric.buildService(NetGateVpnService::class.java).create()
        try {
            val service = controller.get()
            val domainA = "proxy-outcome-a.example.test"
            val domainB = "proxy-outcome-b.example.test"
            com.aistudio.netgate.service.AdBlockDiagnosticsHub.clear()
            val method = NetGateVpnService::class.java.getDeclaredMethod(
                "handleProxyBlockResponseWritten",
                String::class.java,
                ProxyFilterDecision::class.java,
                Boolean::class.javaPrimitiveType
            )
            method.isAccessible = true
            method.invoke(service, domainA, blockedDecision(), true)
            method.invoke(service, domainB, blockedDecision(), false)

            val events = com.aistudio.netgate.service.AdBlockDiagnosticsHub.snapshot()
            val eventA = events.first { it.domain == domainA }
            val eventB = events.first { it.domain == domainB }
            assertEquals(EnforcementOutcome.WRITE_ACCEPTED, eventA.enforcementOutcome)
            assertEquals(EnforcementOutcome.WRITE_FAILED, eventB.enforcementOutcome)
        } finally {
            controller.destroy()
        }
    }
}
