package com.aistudio.netgate

import com.aistudio.netgate.data.model.AdBlockProvenance
import com.aistudio.netgate.data.model.AdRuleSource
import com.aistudio.netgate.data.model.BrowserDiagnosticEvent
import com.aistudio.netgate.data.model.BrowserDiagnosticEventType
import com.aistudio.netgate.data.model.BrowserResourceType
import com.aistudio.netgate.data.model.BrowserTarget
import com.aistudio.netgate.service.BrowserDiagnostics
import com.aistudio.netgate.service.BrowserDiagnosticsHub
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

class BrowserDiagnosticsTest {

    @After
    fun tearDown() {
        BrowserDiagnostics.enabled = false
        BrowserDiagnosticsHub.clear()
    }

    @Test
    fun `all four event types are supported`() {
        assertEquals(4, BrowserDiagnosticEventType.values().size)
        assertTrue(BrowserDiagnosticEventType.values().contains(BrowserDiagnosticEventType.BLOCKED))
        assertTrue(BrowserDiagnosticEventType.values().contains(BrowserDiagnosticEventType.ALLOWED))
        assertTrue(BrowserDiagnosticEventType.values().contains(BrowserDiagnosticEventType.UNSUPPORTED))
        assertTrue(BrowserDiagnosticEventType.values().contains(BrowserDiagnosticEventType.ERROR))
    }

    @Test
    fun `blocked event preserves provenance and rule identity`() {
        BrowserDiagnostics.enabled = true
        val provenance = AdBlockProvenance(
            source = AdRuleSource.FILTER_LIST,
            sourceListId = "list_1",
            sourceListTitle = "List One",
            matchedRuleDomain = "ads.example.com"
        )
        val event = BrowserDiagnosticsHub.recordEvent(
            BrowserDiagnosticEvent(
                id = 0L,
                timestampMs = 10L,
                browser = BrowserTarget.SAMSUNG_INTERNET,
                adapterVersion = 2,
                type = BrowserDiagnosticEventType.BLOCKED,
                hostname = "Ads.Example.com.",
                matchedRuleId = "rule-1",
                filterListId = "list_1",
                filterListTitle = "List One",
                provenance = provenance
            )
        )
        assertEquals(BrowserDiagnosticEventType.BLOCKED, event.type)
        assertEquals("ads.example.com", event.hostname)
        assertEquals("rule-1", event.matchedRuleId)
        assertEquals(provenance, event.provenance)
        assertEquals(BrowserTarget.SAMSUNG_INTERNET, event.browser)
        assertEquals(2, event.adapterVersion)
    }

    @Test
    fun `allowed event records exception semantics`() {
        BrowserDiagnostics.enabled = true
        val event = BrowserDiagnosticsHub.recordEvent(
            BrowserDiagnosticEvent(
                id = 1L,
                timestampMs = 20L,
                browser = BrowserTarget.FIREFOX_ANDROID,
                adapterVersion = 3,
                type = BrowserDiagnosticEventType.ALLOWED,
                hostname = "allowed.example",
                reason = "Exception rule"
            )
        )
        assertEquals(BrowserDiagnosticEventType.ALLOWED, event.type)
        assertEquals(BrowserDiagnosticEventType.ALLOWED, event.eventType)
    }

    @Test
    fun `unsupported is not a successful block`() {
        BrowserDiagnostics.enabled = true
        val event = BrowserDiagnosticsHub.recordEvent(
            BrowserDiagnosticEvent(
                id = 2L,
                timestampMs = 30L,
                browser = BrowserTarget.SAMSUNG_INTERNET,
                adapterVersion = 1,
                type = BrowserDiagnosticEventType.UNSUPPORTED,
                hostname = "path.example",
                unsupportedReason = "URL path rules are not supported."
            )
        )
        assertEquals(BrowserDiagnosticEventType.UNSUPPORTED, event.type)
        assertFalse(event.type == BrowserDiagnosticEventType.BLOCKED)
    }

    @Test
    fun `error event stores explanation`() {
        BrowserDiagnostics.enabled = true
        val event = BrowserDiagnosticsHub.recordEvent(
            BrowserDiagnosticEvent(
                id = 3L,
                timestampMs = 40L,
                browser = BrowserTarget.FIREFOX_ANDROID,
                adapterVersion = 1,
                type = BrowserDiagnosticEventType.ERROR,
                hostname = "broken.example",
                errorReason = "Compilation failed."
            )
        )
        assertEquals(BrowserDiagnosticEventType.ERROR, event.type)
        assertEquals("Compilation failed.", event.errorReason)
    }

    @Test
    fun `hub is disabled by default and avoids storage`() {
        val event = BrowserDiagnosticEvent(
            id = 0L,
            timestampMs = System.currentTimeMillis(),
            type = BrowserDiagnosticEventType.BLOCKED,
            hostname = "disabled.example"
        )
        BrowserDiagnosticsHub.recordEvent(event)
        assertTrue(BrowserDiagnosticsHub.snapshot().isEmpty())
    }

    @Test
    fun `hub enforces capacity`() {
        BrowserDiagnostics.enabled = true
        repeat(BrowserDiagnosticsHub.MAX_EVENTS + 5) { index ->
            BrowserDiagnosticsHub.recordEvent(
                BrowserDiagnosticEvent(
                    id = 0L,
                    timestampMs = System.currentTimeMillis(),
                    type = BrowserDiagnosticEventType.BLOCKED,
                    hostname = "host$index.example"
                )
            )
        }
        val snapshot = BrowserDiagnosticsHub.snapshot()
        assertEquals(BrowserDiagnosticsHub.MAX_EVENTS, snapshot.size)
        assertFalse(snapshot.any { it.hostname == "host0.example" })
    }

    @Test
    fun `hub removes expired events`() {
        BrowserDiagnostics.enabled = true
        val oldTimestamp = System.currentTimeMillis() - BrowserDiagnosticsHub.MAX_AGE_MS - 1_000L
        BrowserDiagnosticsHub.recordEvent(
            BrowserDiagnosticEvent(
                id = 1L,
                timestampMs = oldTimestamp,
                type = BrowserDiagnosticEventType.BLOCKED,
                hostname = "old.example"
            )
        )
        assertTrue(BrowserDiagnosticsHub.snapshot().isEmpty())
    }

    @Test
    fun `hub clear empties state`() {
        BrowserDiagnostics.enabled = true
        BrowserDiagnosticsHub.recordEvent(
            BrowserDiagnosticEvent(
                id = 1L,
                timestampMs = System.currentTimeMillis(),
                type = BrowserDiagnosticEventType.BLOCKED,
                hostname = "clear.example"
            )
        )
        BrowserDiagnosticsHub.clear()
        assertTrue(BrowserDiagnosticsHub.snapshot().isEmpty())
    }

    @Test
    fun `hub is thread safe under concurrent writes`() {
        BrowserDiagnostics.enabled = true
        val threads = 8
        val perThread = 50
        val latch = CountDownLatch(threads)
        val executor = Executors.newFixedThreadPool(threads)
        repeat(threads) { threadIndex ->
            executor.submit {
                try {
                    repeat(perThread) { itemIndex ->
                        BrowserDiagnosticsHub.recordEvent(
                            BrowserDiagnosticEvent(
                                id = 0L,
                                timestampMs = System.currentTimeMillis(),
                                type = BrowserDiagnosticEventType.BLOCKED,
                                hostname = "t$threadIndex-$itemIndex.example"
                            )
                        )
                    }
                } finally {
                    latch.countDown()
                }
            }
        }
        assertTrue(latch.await(30, TimeUnit.SECONDS))
        executor.shutdown()
        assertTrue(executor.awaitTermination(30, TimeUnit.SECONDS))
        assertEquals(BrowserDiagnosticsHub.MAX_EVENTS, BrowserDiagnosticsHub.snapshot().size)
    }

    @Test
    fun `privacy fields exclude urls and headers`() {
        val fieldNames = BrowserDiagnosticEvent::class.java.declaredFields.map { it.name }
        assertFalse(fieldNames.contains("url"))
        assertFalse(fieldNames.contains("fullUrl"))
        assertFalse(fieldNames.contains("headers"))
        assertFalse(fieldNames.contains("cookies"))
        assertFalse(fieldNames.contains("queryString"))
    }
}