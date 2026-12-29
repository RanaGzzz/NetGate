package com.aistudio.netgate

import com.aistudio.netgate.data.model.AdBlockDiagnosticCompleteness
import com.aistudio.netgate.data.model.AdBlockDiagnosticDecision
import com.aistudio.netgate.data.model.AdBlockDiagnosticEvent
import com.aistudio.netgate.data.model.AdBlockDiagnosticOrigin
import com.aistudio.netgate.data.model.AdBlockProvenance
import com.aistudio.netgate.data.model.AdBlockReason
import com.aistudio.netgate.data.model.AdRuleSource
import com.aistudio.netgate.service.AdBlockDiagnosticsHub
import com.aistudio.netgate.service.policy.PolicyDecisionEvidence
import com.aistudio.netgate.service.policy.PolicyExceptionEvidence
import com.aistudio.netgate.service.policy.PolicyExceptionKind
import com.aistudio.netgate.service.policy.PolicyStage
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

class AdBlockDiagnosticsTest {

    @After
    fun tearDown() {
        AdBlockDiagnosticsHub.clear()
    }

    @Test
    fun `diagnostic event keeps schema version and mapped fields`() {
        val event = AdBlockDiagnosticEvent(
            id = 7L,
            timestampMs = 1_000L,
            origin = AdBlockDiagnosticOrigin.HTTPS_PROXY,
            domain = "ads.example.test",
            decision = AdBlockDiagnosticDecision.BLOCKED,
            blockReason = AdBlockReason.ADS,
            provenance = AdBlockProvenance(
                source = AdRuleSource.FILTER_LIST,
                sourceListId = "list_1",
                sourceListTitle = "List One",
                matchedRuleDomain = "ads.example.test"
            ),
            appPackage = "com.example.app",
            appName = "Example",
            filterListName = "List One",
            latencyMicros = 42L
        )

        assertEquals(AdBlockDiagnosticEvent.SCHEMA_VERSION, event.schemaVersion)
        assertEquals(7L, event.id)
        assertEquals(1_000L, event.timestampMs)
        assertEquals(AdBlockDiagnosticOrigin.HTTPS_PROXY, event.origin)
        assertEquals("ads.example.test", event.domain)
        assertEquals(AdBlockDiagnosticDecision.BLOCKED, event.decision)
        assertEquals(AdBlockReason.ADS, event.blockReason)
        assertEquals(AdRuleSource.FILTER_LIST, event.provenance.source)
        assertEquals("com.example.app", event.appPackage)
        assertEquals("Example", event.appName)
        assertEquals("List One", event.filterListName)
        assertEquals(42L, event.latencyMicros)
    }

    @Test
    fun `unknown provenance stays explicit and complete only with evidence`() {
        val unknown = AdBlockDiagnosticEvent(
            id = 1L,
            timestampMs = 1L,
            origin = AdBlockDiagnosticOrigin.DNS,
            domain = "unknown.example",
            decision = AdBlockDiagnosticDecision.BLOCKED,
            provenance = AdBlockProvenance.UNKNOWN
        )
        assertEquals(AdRuleSource.UNKNOWN, unknown.provenance.source)
        assertEquals(AdBlockDiagnosticCompleteness.UNKNOWN, unknown.completeness)

        val known = AdBlockDiagnosticEvent(
            id = 2L,
            timestampMs = 2L,
            origin = AdBlockDiagnosticOrigin.DNS,
            domain = "known.example",
            decision = AdBlockDiagnosticDecision.BLOCKED,
            provenance = AdBlockProvenance(
                source = AdRuleSource.BUILTIN_CORE,
                matchedRuleDomain = "known.example"
            )
        )
        assertEquals(AdBlockDiagnosticCompleteness.COMPLETE, known.completeness)
    }

    @Test
    fun `completeness classifies partial and unknown correctly`() {
        assertEquals(
            AdBlockDiagnosticCompleteness.PARTIAL,
            AdBlockDiagnosticCompleteness.classify(
                decision = AdBlockDiagnosticDecision.BLOCKED,
                blockReason = AdBlockReason.ADS,
                provenance = AdBlockProvenance(source = AdRuleSource.BUILTIN_CORE),
                filterListName = ""
            )
        )
        assertEquals(
            AdBlockDiagnosticCompleteness.UNKNOWN,
            AdBlockDiagnosticCompleteness.classify(
                decision = AdBlockDiagnosticDecision.ALLOWED,
                blockReason = AdBlockReason.NONE,
                provenance = AdBlockProvenance.UNKNOWN,
                filterListName = ""
            )
        )
        assertEquals(
            AdBlockDiagnosticCompleteness.PARTIAL,
            AdBlockDiagnosticCompleteness.classify(
                decision = AdBlockDiagnosticDecision.ALLOWED,
                blockReason = AdBlockReason.NONE,
                provenance = AdBlockProvenance.UNKNOWN,
                filterListName = "Allowed by policy"
            )
        )
    }

    @Test
    fun `hub enforces capacity and removes oldest events`() {
        repeat(AdBlockDiagnosticsHub.MAX_EVENTS + 5) { index ->
            AdBlockDiagnosticsHub.recordEvent(
                AdBlockDiagnosticEvent(
                    id = 0L,
                    timestampMs = System.currentTimeMillis(),
                    origin = AdBlockDiagnosticOrigin.DNS,
                    domain = "domain$index.example",
                    decision = AdBlockDiagnosticDecision.BLOCKED
                )
            )
        }

        val snapshot = AdBlockDiagnosticsHub.snapshot()
        assertEquals(AdBlockDiagnosticsHub.MAX_EVENTS, snapshot.size)
        assertFalse(snapshot.any { it.domain == "domain0.example" })
        assertTrue(snapshot.any { it.domain == "domain${AdBlockDiagnosticsHub.MAX_EVENTS + 4}.example" })
    }

    @Test
    fun `hub removes expired events by age`() {
        val oldTimestamp = System.currentTimeMillis() - AdBlockDiagnosticsHub.MAX_AGE_MS - 1_000L
        AdBlockDiagnosticsHub.recordEvent(
            AdBlockDiagnosticEvent(
                id = 1L,
                timestampMs = oldTimestamp,
                origin = AdBlockDiagnosticOrigin.DNS,
                domain = "old.example",
                decision = AdBlockDiagnosticDecision.BLOCKED
            )
        )

        assertTrue(AdBlockDiagnosticsHub.snapshot().isEmpty())
    }

    @Test
    fun `hub clear empties the buffer`() {
        AdBlockDiagnosticsHub.recordEvent(
            AdBlockDiagnosticEvent(
                id = 1L,
                timestampMs = System.currentTimeMillis(),
                origin = AdBlockDiagnosticOrigin.DNS,
                domain = "clear.example",
                decision = AdBlockDiagnosticDecision.BLOCKED
            )
        )
        AdBlockDiagnosticsHub.clear()
        assertTrue(AdBlockDiagnosticsHub.snapshot().isEmpty())
    }

    @Test
    fun `hub is thread safe under concurrent writes`() {
        val threads = 8
        val perThread = 100
        val latch = CountDownLatch(threads)
        val executor = Executors.newFixedThreadPool(threads)
        repeat(threads) { threadIndex ->
            executor.submit {
                try {
                    repeat(perThread) { itemIndex ->
                        AdBlockDiagnosticsHub.recordEvent(
                            AdBlockDiagnosticEvent(
                                id = 0L,
                                timestampMs = System.currentTimeMillis(),
                                origin = AdBlockDiagnosticOrigin.DNS,
                                domain = "t$threadIndex-$itemIndex.example",
                                decision = AdBlockDiagnosticDecision.BLOCKED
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
        assertEquals(AdBlockDiagnosticsHub.MAX_EVENTS, AdBlockDiagnosticsHub.snapshot().size)
    }

    @Test
    fun `diagnostic event does not retain full urls or query strings`() {
        val properties = AdBlockDiagnosticEvent::class.java.declaredFields.map { it.name }
        assertFalse(properties.contains("fullUrl"))
        assertFalse(properties.contains("remoteIp"))
        assertFalse(properties.contains("packetContent"))
        assertFalse(properties.contains("queryString"))
    }

    @Test
    fun `no allowed diagnostic events are fabricated from blocked-only activity`() {
        AdBlockDiagnosticsHub.recordEvent(
            AdBlockDiagnosticEvent(
                id = 1L,
                timestampMs = System.currentTimeMillis(),
                origin = AdBlockDiagnosticOrigin.DNS,
                domain = "blocked.example",
                decision = AdBlockDiagnosticDecision.BLOCKED
            )
        )
        val snapshot = AdBlockDiagnosticsHub.snapshot()
        assertEquals(1, snapshot.size)
        assertEquals(AdBlockDiagnosticDecision.BLOCKED, snapshot.first().decision)
        assertFalse(snapshot.any { it.decision == AdBlockDiagnosticDecision.ALLOWED })
    }

    @Test
    fun `hub snapshots stay isolated from returned-list and source changes`() {
        AdBlockDiagnosticsHub.recordEvent(
            AdBlockDiagnosticEvent(
                id = 1L,
                timestampMs = System.currentTimeMillis(),
                origin = AdBlockDiagnosticOrigin.DNS,
                domain = "snapshot-isolation.example",
                decision = AdBlockDiagnosticDecision.ALLOWED
            )
        )
        val returnedSnapshot = AdBlockDiagnosticsHub.snapshot()
        assertEquals(1, returnedSnapshot.size)

        try {
            (returnedSnapshot as MutableList<AdBlockDiagnosticEvent>).clear()
        } catch (_: UnsupportedOperationException) {
            // Rejected by a read-only snapshot; the hub must still be unchanged either way.
        }
        assertEquals(1, AdBlockDiagnosticsHub.snapshot().size)

        val secondSnapshot = AdBlockDiagnosticsHub.snapshot()
        AdBlockDiagnosticsHub.recordEvent(
            AdBlockDiagnosticEvent(
                id = 2L,
                timestampMs = System.currentTimeMillis(),
                origin = AdBlockDiagnosticOrigin.DNS,
                domain = "later.example",
                decision = AdBlockDiagnosticDecision.BLOCKED
            )
        )
        AdBlockDiagnosticsHub.clear()

        assertEquals(1, secondSnapshot.size)
        assertEquals("snapshot-isolation.example", secondSnapshot.single().domain)
    }

    @Test
    fun `published event isolates nested evidence exceptions from caller mutation`() {
        val first = PolicyExceptionEvidence(PolicyExceptionKind.AD_FILTER_EXCEPTION, "example.com")
        val second = PolicyExceptionEvidence(PolicyExceptionKind.ADULT_CONTENT_EXCEPTION, "safe.example.com")
        val callerExceptions = mutableListOf(first)
        val evidence = PolicyDecisionEvidence(
            stage = PolicyStage.ADULT_CONTENT,
            exceptions = callerExceptions
        )
        AdBlockDiagnosticsHub.recordEvent(
            AdBlockDiagnosticEvent(
                id = 3L,
                timestampMs = System.currentTimeMillis(),
                origin = AdBlockDiagnosticOrigin.DNS,
                domain = "nested-isolation.example",
                decision = AdBlockDiagnosticDecision.ALLOWED,
                evidence = evidence
            )
        )

        callerExceptions.add(second)
        val stored = AdBlockDiagnosticsHub.snapshot().single()
        assertEquals(listOf(first), stored.evidence?.exceptions)

        var mutationRejected = false
        try {
            (stored.evidence!!.exceptions as MutableList<PolicyExceptionEvidence>).add(second)
        } catch (_: UnsupportedOperationException) {
            mutationRejected = true
        }
        assertTrue(mutationRejected)
        assertEquals(
            listOf(first),
            AdBlockDiagnosticsHub.snapshot().single().evidence?.exceptions
        )
    }
}
