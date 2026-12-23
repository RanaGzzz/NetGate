package com.aistudio.netgate.service

import com.aistudio.netgate.data.model.AdBlockProvenance
import com.aistudio.netgate.data.model.AdRuleSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.Socket

class LocalFilteringProxyProvenanceTest {

    @Test
    fun `blocked proxy request keeps provenance in onRequestLogged`() {
        val provenance = AdBlockProvenance(
            source = AdRuleSource.FILTER_LIST,
            sourceListId = "easylist_privacy",
            sourceListTitle = "EasyPrivacy",
            matchedRuleDomain = "tracker.example.test"
        )
        val logged = mutableListOf<ProxyFilterDecision>()
        val proxy = LocalFilteringProxyServer(
            port = 0,
            stripTrackingParams = false,
            protectSocket = { true },
            evaluateRequest = { _, _ ->
                ProxyFilterDecision(
                    allow = false,
                    reason = "Ad & Tracker Filter",
                    isAdBlock = true,
                    filterListName = "EasyPrivacy",
                    provenance = provenance
                )
            },
            onRequestLogged = { _, decision ->
                synchronized(logged) { logged.add(decision) }
            }
        )
        assertTrue(proxy.start())
        try {
            Socket("127.0.0.1", proxy.boundPort).use { client ->
                client.soTimeout = 4_000
                client.getOutputStream().write(
                    "CONNECT example.com:443 HTTP/1.1\r\nHost: example.com\r\n\r\n".toByteArray()
                )
                client.getOutputStream().flush()
                val buffer = ByteArray(512)
                val read = client.getInputStream().read(buffer)
                assertTrue(read > 0)
                assertTrue(String(buffer, 0, read).contains("403"))
            }
            val captured = synchronized(logged) { logged.toList() }
            assertEquals(1, captured.size)
            assertEquals(provenance, captured.first().provenance)
        } finally {
            proxy.stop()
        }
    }
}
