package com.aistudio.netgate.service

import com.aistudio.netgate.data.model.AdBlockDiagnosticDecision
import com.aistudio.netgate.data.model.AdBlockDiagnosticOrigin
import com.aistudio.netgate.data.model.AdBlockProvenance
import com.aistudio.netgate.data.model.AdBlockReason
import com.aistudio.netgate.data.model.AdRuleSource
import com.aistudio.netgate.data.model.EnforcementOutcome
import com.aistudio.netgate.data.model.DiagnosticEvidenceCategory
import com.aistudio.netgate.data.model.DiagnosticEvidenceClassifier
import com.aistudio.netgate.data.model.DnsQueryLogEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.IOException
import java.io.OutputStream
import java.net.Socket
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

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

    private fun newProxy(
        outcomes: MutableList<Boolean>,
        latch: CountDownLatch,
        evaluateRequest: (String, String?) -> ProxyFilterDecision = { _, _ -> blockedDecision() },
        blockResponseWriterOverride: ((OutputStream, String) -> Boolean)? = null
    ): LocalFilteringProxyServer {
        return LocalFilteringProxyServer(
            port = 0,
            stripTrackingParams = false,
            protectSocket = { true },
            evaluateRequest = evaluateRequest,
            onRequestLogged = { _, _ -> },
            onBlockResponseWritten = { _, _, writeAccepted ->
                synchronized(outcomes) { outcomes.add(writeAccepted) }
                latch.countDown()
            },
            blockResponseWriterOverride = blockResponseWriterOverride
        )
    }

    private fun newBasicProxy(): LocalFilteringProxyServer {
        return LocalFilteringProxyServer(
            port = 0,
            stripTrackingParams = false,
            protectSocket = { true },
            evaluateRequest = { _, _ -> blockedDecision() },
            onRequestLogged = { _, _ -> }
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
    fun `failed block response write reports WRITE_FAILED`() {
        val outcomes = mutableListOf<Boolean>()
        val latch = CountDownLatch(1)
        val proxy = newProxy(outcomes, latch) { _, _ ->
            throw IOException("write failed")
        }
        assertTrue(proxy.start())
        try {
            Socket("127.0.0.1", proxy.boundPort).use { client ->
                client.soTimeout = 4_000
                client.getOutputStream().write(
                    "CONNECT tracker.example.test:443 HTTP/1.1\r\nHost: tracker.example.test\r\n\r\n".toByteArray()
                )
                client.getOutputStream().flush()
                val buffer = ByteArray(512)
                client.getInputStream().read(buffer)
            }
            assertTrue(latch.await(5, TimeUnit.SECONDS))
            assertEquals(listOf(false), synchronized(outcomes) { outcomes.toList() })
        } finally {
            proxy.stop()
        }
    }

    @Test
    fun `partial block response write reports WRITE_FAILED`() {
        val outcomes = mutableListOf<Boolean>()
        val latch = CountDownLatch(1)
        val proxy = newProxy(outcomes, latch) { out, _ ->
            out.write("HTTP/1.1 403 Forbidden\r\n".toByteArray())
            out.flush()
            throw IOException("partial write failed")
        }
        assertTrue(proxy.start())
        try {
            Socket("127.0.0.1", proxy.boundPort).use { client ->
                client.soTimeout = 4_000
                client.getOutputStream().write(
                    "CONNECT tracker.example.test:443 HTTP/1.1\r\nHost: tracker.example.test\r\n\r\n".toByteArray()
                )
                client.getOutputStream().flush()
                val buffer = ByteArray(512)
                client.getInputStream().read(buffer)
            }
            assertTrue(latch.await(5, TimeUnit.SECONDS))
            assertEquals(listOf(false), synchronized(outcomes) { outcomes.toList() })
        } finally {
            proxy.stop()
        }
    }

    @Test
    fun `flush failure reports WRITE_FAILED`() {
        val outcomes = mutableListOf<Boolean>()
        val latch = CountDownLatch(1)
        val proxy = newProxy(outcomes, latch) { out, _ ->
            out.write("HTTP/1.1 403 Forbidden\r\n\r\n".toByteArray())
            throw IOException("flush failed")
        }
        assertTrue(proxy.start())
        try {
            Socket("127.0.0.1", proxy.boundPort).use { client ->
                client.soTimeout = 4_000
                client.getOutputStream().write(
                    "CONNECT tracker.example.test:443 HTTP/1.1\r\nHost: tracker.example.test\r\n\r\n".toByteArray()
                )
                client.getOutputStream().flush()
                val buffer = ByteArray(512)
                client.getInputStream().read(buffer)
            }
            assertTrue(latch.await(5, TimeUnit.SECONDS))
            assertEquals(listOf(false), synchronized(outcomes) { outcomes.toList() })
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
    fun `two requests with different write outcomes do not cross contaminate`() {
        val outcomes = mutableListOf<Boolean>()
        val latch = CountDownLatch(2)
        val attempt = AtomicInteger(0)
        val proxy = newProxy(outcomes, latch) { out, _ ->
            val accepted = attempt.getAndIncrement() == 0
            if (accepted) {
                out.write("HTTP/1.1 403 Forbidden\r\nContent-Length: 0\r\n\r\n".toByteArray())
                out.flush()
            } else {
                out.write("HTTP/1.1 403 Forbidden\r\n".toByteArray())
                throw IOException("second write failed")
            }
            accepted
        }
        assertTrue(proxy.start())
        try {
            repeat(2) {
                Socket("127.0.0.1", proxy.boundPort).use { client ->
                    client.soTimeout = 4_000
                    client.getOutputStream().write(
                        "CONNECT tracker.example.test:443 HTTP/1.1\r\nHost: tracker.example.test\r\n\r\n".toByteArray()
                    )
                    client.getOutputStream().flush()
                    val buffer = ByteArray(512)
                    client.getInputStream().read(buffer)
                }
            }
            assertTrue(latch.await(5, TimeUnit.SECONDS))
            assertEquals(2, synchronized(outcomes) { outcomes.size })
            assertEquals(true, synchronized(outcomes) { outcomes[0] })
            assertEquals(false, synchronized(outcomes) { outcomes[1] })
        } finally {
            proxy.stop()
        }
    }

    @Test
    fun `writeForbiddenResponse returns false on immediate write failure`() {
        val proxy = newBasicProxy()
        val method = LocalFilteringProxyServer::class.java.getDeclaredMethod(
            "writeForbiddenResponse",
            OutputStream::class.java,
            String::class.java
        )
        method.isAccessible = true
        val out = object : OutputStream() {
            override fun write(b: Int) {
                throw IOException("boom")
            }
        }
        val result = method.invoke(proxy, out, "reason") as Boolean
        assertFalse(result)
    }

    @Test
    fun `writeForbiddenResponse returns false on partial write`() {
        val proxy = newBasicProxy()
        val method = LocalFilteringProxyServer::class.java.getDeclaredMethod(
            "writeForbiddenResponse",
            OutputStream::class.java,
            String::class.java
        )
        method.isAccessible = true
        val out = object : OutputStream() {
            private var count = 0
            override fun write(b: Int) {
                if (count++ >= 5) throw IOException("partial")
            }
        }
        val result = method.invoke(proxy, out, "reason") as Boolean
        assertFalse(result)
    }

    @Test
    fun `writeForbiddenResponse returns false on flush failure`() {
        val proxy = newBasicProxy()
        val method = LocalFilteringProxyServer::class.java.getDeclaredMethod(
            "writeForbiddenResponse",
            OutputStream::class.java,
            String::class.java
        )
        method.isAccessible = true
        val out = object : OutputStream() {
            override fun write(b: Int) = Unit
            override fun flush() {
                throw IOException("flush boom")
            }
        }
        val result = method.invoke(proxy, out, "reason") as Boolean
        assertFalse(result)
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

    private fun enrichedDecision() = ProxyFilterDecision(
        allow = false,
        reason = "Ad & Tracker Filter",
        isAdBlock = true,
        filterListName = "Enriched List",
        blockReason = AdBlockReason.ADS,
        appPackage = "com.enriched.test.app",
        appName = "Enriched Test App",
        fullUrl = "https://enriched.example.test/path?x=1",
        provenance = AdBlockProvenance(
            source = AdRuleSource.FILTER_LIST,
            sourceListId = "enriched_list",
            sourceListTitle = "Enriched List",
            matchedRuleDomain = "enriched-proxy.example.test"
        )
    )

    private fun dnsLogEntries(domain: String): List<DnsQueryLogEntry> {
        val lockField = NetGateVpnService::class.java.getDeclaredField("dnsLogLock")
        lockField.isAccessible = true
        val queueField = NetGateVpnService::class.java.getDeclaredField("dnsLogQueue")
        queueField.isAccessible = true
        return synchronized(lockField.get(null)) {
            @Suppress("UNCHECKED_CAST")
            (queueField.get(null) as kotlin.collections.ArrayDeque<DnsQueryLogEntry>).toList()
        }.filter { it.domain == domain }
    }

    @Test
    fun `handleProxyBlockResponseWritten diagnostic event retains enriched attribution on WRITE_ACCEPTED`() {
        val controller = Robolectric.buildService(NetGateVpnService::class.java).create()
        try {
            val service = controller.get()
            val domain = "enriched-proxy.example.test"
            com.aistudio.netgate.service.AdBlockDiagnosticsHub.clear()
            val method = NetGateVpnService::class.java.getDeclaredMethod(
                "handleProxyBlockResponseWritten",
                String::class.java,
                ProxyFilterDecision::class.java,
                Boolean::class.javaPrimitiveType
            )
            method.isAccessible = true
            method.invoke(service, domain, enrichedDecision(), true)

            val events = com.aistudio.netgate.service.AdBlockDiagnosticsHub.snapshot()
                .filter { it.domain == domain && it.origin == AdBlockDiagnosticOrigin.HTTPS_PROXY }
            assertEquals(1, events.size)
            val event = events.first()
            assertEquals(AdBlockDiagnosticDecision.BLOCKED, event.decision)
            assertEquals(AdBlockDiagnosticOrigin.HTTPS_PROXY, event.origin)
            assertEquals("com.enriched.test.app", event.appPackage)
            assertEquals("Enriched Test App", event.appName)
            assertEquals(EnforcementOutcome.WRITE_ACCEPTED, event.enforcementOutcome)

            val entries = dnsLogEntries(domain)
            assertEquals(1, entries.size)
            val entry = entries.first()
            assertEquals("https://enriched.example.test/path?x=1", entry.fullUrl)
            assertEquals("com.enriched.test.app", entry.appPackage)
            assertEquals("Enriched Test App", entry.appName)
            assertEquals("enriched_list", entry.provenance.sourceListId)
            assertEquals("Enriched List", entry.filterListName)
        } finally {
            controller.destroy()
        }
    }

    @Test
    fun `handleProxyBlockResponseWritten diagnostic event retains enriched attribution on WRITE_FAILED`() {
        val controller = Robolectric.buildService(NetGateVpnService::class.java).create()
        try {
            val service = controller.get()
            val domain = "enriched-proxy-failed.example.test"
            val decision = enrichedDecision().copy(fullUrl = "https://enriched-failed.example.test/path")
            com.aistudio.netgate.service.AdBlockDiagnosticsHub.clear()
            val method = NetGateVpnService::class.java.getDeclaredMethod(
                "handleProxyBlockResponseWritten",
                String::class.java,
                ProxyFilterDecision::class.java,
                Boolean::class.javaPrimitiveType
            )
            method.isAccessible = true
            method.invoke(service, domain, decision, false)

            val events = com.aistudio.netgate.service.AdBlockDiagnosticsHub.snapshot()
                .filter { it.domain == domain && it.origin == AdBlockDiagnosticOrigin.HTTPS_PROXY }
            assertEquals(1, events.size)
            val event = events.first()
            assertEquals(AdBlockDiagnosticDecision.BLOCKED, event.decision)
            assertEquals(AdBlockDiagnosticOrigin.HTTPS_PROXY, event.origin)
            assertEquals("com.enriched.test.app", event.appPackage)
            assertEquals("Enriched Test App", event.appName)
            assertEquals(EnforcementOutcome.WRITE_FAILED, event.enforcementOutcome)

            val entries = dnsLogEntries(domain)
            assertEquals(1, entries.size)
            val entry = entries.first()
            assertEquals("https://enriched-failed.example.test/path", entry.fullUrl)
        } finally {
            controller.destroy()
        }
    }
}
