package com.aistudio.netgate.service

import com.aistudio.netgate.data.model.AdBlockProvenance
import com.aistudio.netgate.data.model.AdBlockReason
import com.aistudio.netgate.data.model.AdRuleSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.IOException
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class LocalProxyCallbackEnrichmentTest {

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

    private fun readResponse(client: Socket): String {
        client.soTimeout = 4_000
        val buf = ByteArray(512)
        val n = runCatching { client.getInputStream().read(buf) }.getOrDefault(-1)
        return if (n <= 0) "" else String(buf, 0, n)
    }

    private fun sendConnect(proxyPort: Int, host: String): Socket {
        val client = Socket("127.0.0.1", proxyPort)
        client.soTimeout = 4_000
        client.getOutputStream().write(
            "CONNECT $host:443 HTTP/1.1\r\nHost: $host\r\n\r\n".toByteArray()
        )
        client.getOutputStream().flush()
        return client
    }

    @Test
    fun `CONNECT blocked callback receives enriched appPackage appName and fullUrl on WRITE_ACCEPTED`() {
        val captured = AtomicReference<Pair<ProxyFilterDecision, Boolean>?>(null)
        val latch = CountDownLatch(1)
        val proxy = LocalFilteringProxyServer(
            port = 0,
            stripTrackingParams = false,
            protectSocket = { true },
            resolveTargetAddresses = { listOf(InetAddress.getByName("127.0.0.1")) },
            resolveClientApp = { _ -> "com.example.app" to "Example App" },
            evaluateRequest = { _, _ -> blockedDecision() },
            onRequestLogged = { _, _ -> },
            onBlockResponseWritten = { _, decision, writeAccepted ->
                captured.set(decision to writeAccepted)
                latch.countDown()
            }
        )
        assertTrue(proxy.start())
        try {
            val client = sendConnect(proxy.boundPort, "tracker.example.test")
            readResponse(client)
            client.close()
            assertTrue(latch.await(5, TimeUnit.SECONDS))
            val (decision, accepted) = captured.get()!!
            assertTrue(accepted)
            assertEquals("com.example.app", decision.appPackage)
            assertEquals("Example App", decision.appName)
            assertEquals("https://tracker.example.test", decision.fullUrl)
        } finally {
            proxy.stop()
        }
    }

    @Test
    fun `CONNECT blocked callback receives enriched fields on WRITE_FAILED`() {
        val captured = AtomicReference<Pair<ProxyFilterDecision, Boolean>?>(null)
        val latch = CountDownLatch(1)
        val proxy = LocalFilteringProxyServer(
            port = 0,
            stripTrackingParams = false,
            protectSocket = { true },
            resolveTargetAddresses = { listOf(InetAddress.getByName("127.0.0.1")) },
            resolveClientApp = { _ -> "com.example.app" to "Example App" },
            evaluateRequest = { _, _ -> blockedDecision() },
            onRequestLogged = { _, _ -> },
            onBlockResponseWritten = { _, decision, writeAccepted ->
                captured.set(decision to writeAccepted)
                latch.countDown()
            },
            blockResponseWriterOverride = { _, _ -> throw IOException("write failed") }
        )
        assertTrue(proxy.start())
        try {
            val client = sendConnect(proxy.boundPort, "tracker.example.test")
            runCatching { readResponse(client) }
            client.close()
            assertTrue(latch.await(5, TimeUnit.SECONDS))
            val (decision, accepted) = captured.get()!!
            assertFalse(accepted)
            assertEquals("com.example.app", decision.appPackage)
            assertEquals("Example App", decision.appName)
            assertEquals("https://tracker.example.test", decision.fullUrl)
        } finally {
            proxy.stop()
        }
    }

    @Test
    fun `plain HTTP blocked callback receives enriched appPackage appName and fullUrl`() {
        val captured = AtomicReference<Pair<ProxyFilterDecision, Boolean>?>(null)
        val latch = CountDownLatch(1)
        val proxy = LocalFilteringProxyServer(
            port = 0,
            stripTrackingParams = false,
            protectSocket = { true },
            resolveTargetAddresses = { listOf(InetAddress.getByName("127.0.0.1")) },
            resolveClientApp = { _ -> "com.example.app" to "Example App" },
            evaluateRequest = { _, _ -> blockedDecision() },
            onRequestLogged = { _, _ -> },
            onBlockResponseWritten = { _, decision, writeAccepted ->
                captured.set(decision to writeAccepted)
                latch.countDown()
            }
        )
        assertTrue(proxy.start())
        try {
            val client = Socket("127.0.0.1", proxy.boundPort)
            client.soTimeout = 4_000
            client.getOutputStream().write(
                "GET /ad.js HTTP/1.1\r\nHost: tracker.example.test\r\n\r\n".toByteArray()
            )
            client.getOutputStream().flush()
            runCatching { readResponse(client) }
            client.close()
            assertTrue(latch.await(5, TimeUnit.SECONDS))
            val (decision, accepted) = captured.get()!!
            assertTrue(accepted)
            assertEquals("com.example.app", decision.appPackage)
            assertEquals("Example App", decision.appName)
            assertEquals("http://tracker.example.test/ad.js", decision.fullUrl)
        } finally {
            proxy.stop()
        }
    }
}
