package com.aistudio.netgate

import com.aistudio.netgate.service.AppAttribution
import com.aistudio.netgate.service.AppAttributionType
import com.aistudio.netgate.data.model.StreamingClassification
import com.aistudio.netgate.data.model.StreamingConfidence
import com.aistudio.netgate.data.model.StreamingDiagnosticEvent
import com.aistudio.netgate.data.model.StreamingEvidenceSource
import com.aistudio.netgate.service.StreamingDiagnostics
import com.aistudio.netgate.service.StreamingDiagnosticsHub
import com.aistudio.netgate.service.StreamingTrafficClassifier
import com.aistudio.netgate.service.TlsSniInspectionStatus
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StreamingDiagnosticsTest {

    @After
    fun tearDown() {
        StreamingDiagnostics.enabled = false
        StreamingDiagnosticsHub.clear()
    }

    @Test
    fun `classifications are candidate values only`() {
        assertEquals("STREAMING_CANDIDATE", StreamingClassification.STREAMING_CANDIDATE.name)
        assertEquals("AD_RELATED_HOST_CANDIDATE", StreamingClassification.AD_RELATED_HOST_CANDIDATE.name)
        assertEquals("UNKNOWN", StreamingClassification.UNKNOWN.name)
    }

    @Test
    fun `classifier returns streaming candidate for known streaming host`() {
        StreamingDiagnostics.enabled = true
        assertEquals(
            StreamingClassification.STREAMING_CANDIDATE,
            StreamingTrafficClassifier.classifyDomain("www.youtube.com", StreamingEvidenceSource.DNS)
        )
    }

    @Test
    fun `classifier returns ad related candidate for known ad host`() {
        assertEquals(
            StreamingClassification.AD_RELATED_HOST_CANDIDATE,
            StreamingTrafficClassifier.classifyDomain("doubleclick.net", StreamingEvidenceSource.TLS_SNI)
        )
    }

    @Test
    fun `classifier returns unknown for missing or unsupported evidence`() {
        assertEquals(StreamingClassification.UNKNOWN, StreamingTrafficClassifier.classifyDomain("", StreamingEvidenceSource.DNS))
        assertEquals(
            StreamingClassification.UNKNOWN,
            StreamingTrafficClassifier.classifyDomain(
                "youtube.com",
                StreamingEvidenceSource.DNS,
                encryptedDns = true
            )
        )
        assertEquals(
            StreamingClassification.UNKNOWN,
            StreamingTrafficClassifier.classifyDomain(
                "youtube.com",
                StreamingEvidenceSource.DNS,
                fragmented = true
            )
        )
        assertEquals(
            StreamingClassification.UNKNOWN,
            StreamingTrafficClassifier.classifyDomain(
                "youtube.com",
                StreamingEvidenceSource.DNS,
                tlsStatus = TlsSniInspectionStatus.INCOMPLETE
            )
        )
        assertEquals(
            StreamingClassification.UNKNOWN,
            StreamingTrafficClassifier.classifyDomain("example.com", StreamingEvidenceSource.DNS)
        )
    }

    @Test
    fun `diagnostic event retains app attribution`() {
        val attribution = AppAttribution(
            uid = 1234,
            type = AppAttributionType.EXACT,
            packages = listOf("com.example.app"),
            primaryPackage = "com.example.app",
            resolved = true
        )
        val event = StreamingDiagnosticEvent(
            id = 1L,
            timestampMs = 10L,
            classification = StreamingClassification.STREAMING_CANDIDATE,
            evidenceSource = StreamingEvidenceSource.HTTPS_PROXY,
            domain = "video.example",
            appPackage = "com.example.app",
            appName = "Example",
            appAttribution = attribution,
            confidence = StreamingConfidence.LOW
        )
        assertEquals(attribution, event.appAttribution)
        assertEquals("video.example", event.domain)
        assertEquals("video.example", event.host)
        assertEquals(StreamingEvidenceSource.HTTPS_PROXY, event.source)
    }

    @Test
    fun `hub is disabled by default and avoids storage`() {
        val event = StreamingDiagnosticEvent(
            id = 0L,
            timestampMs = System.currentTimeMillis(),
            classification = StreamingClassification.UNKNOWN,
            evidenceSource = StreamingEvidenceSource.DNS,
            domain = "disabled.example"
        )
        StreamingDiagnosticsHub.recordEvent(event)
        assertTrue(StreamingDiagnosticsHub.snapshot().isEmpty())
    }

    @Test
    fun `hub stores bounded candidate events when enabled`() {
        StreamingDiagnostics.enabled = true
        repeat(StreamingDiagnosticsHub.MAX_EVENTS + 5) { index ->
            StreamingDiagnosticsHub.recordEvent(
                StreamingDiagnosticEvent(
                    id = 0L,
                    timestampMs = System.currentTimeMillis(),
                    classification = StreamingClassification.STREAMING_CANDIDATE,
                    evidenceSource = StreamingEvidenceSource.DNS,
                    domain = "stream$index.example"
                )
            )
        }
        val snapshot = StreamingDiagnosticsHub.snapshot()
        assertEquals(StreamingDiagnosticsHub.MAX_EVENTS, snapshot.size)
        assertFalse(snapshot.any { it.domain == "stream0.example" })
        assertTrue(snapshot.any { it.domain == "stream${StreamingDiagnosticsHub.MAX_EVENTS + 4}.example" })
    }

    @Test
    fun `hub removes expired events`() {
        StreamingDiagnostics.enabled = true
        val oldTimestamp = System.currentTimeMillis() - StreamingDiagnosticsHub.MAX_AGE_MS - 1_000L
        StreamingDiagnosticsHub.recordEvent(
            StreamingDiagnosticEvent(
                id = 1L,
                timestampMs = oldTimestamp,
                classification = StreamingClassification.UNKNOWN,
                evidenceSource = StreamingEvidenceSource.DNS,
                domain = "old.example"
            )
        )
        assertTrue(StreamingDiagnosticsHub.snapshot().isEmpty())
    }

    @Test
    fun `hub clear empties state`() {
        StreamingDiagnostics.enabled = true
        StreamingDiagnosticsHub.recordEvent(
            StreamingDiagnosticEvent(
                id = 1L,
                timestampMs = System.currentTimeMillis(),
                classification = StreamingClassification.UNKNOWN,
                evidenceSource = StreamingEvidenceSource.DNS,
                domain = "clear.example"
            )
        )
        StreamingDiagnosticsHub.clear()
        assertTrue(StreamingDiagnosticsHub.snapshot().isEmpty())
    }

    @Test
    fun `record candidate propagates attribution and confidence`() {
        StreamingDiagnostics.enabled = true
        val attribution = AppAttribution(
            uid = 99,
            type = AppAttributionType.SHARED_UID,
            packages = listOf("a", "b"),
            resolved = true
        )
        val event = StreamingDiagnosticsHub.recordCandidate(
            classification = StreamingClassification.AD_RELATED_HOST_CANDIDATE,
            evidenceSource = StreamingEvidenceSource.FLOW_METADATA,
            domain = "ads.example",
            appPackage = "a",
            appName = "A",
            appAttribution = attribution,
            confidence = StreamingConfidence.MEDIUM
        )
        assertEquals(attribution, event.appAttribution)
        assertEquals(StreamingConfidence.MEDIUM, event.confidence)
        assertEquals(StreamingConfidence.MEDIUM, event.evidenceQuality)
    }

    @Test
    fun `DNS integration records DNS evidence and preserves attribution`() {
        StreamingDiagnostics.enabled = true
        val attribution = AppAttribution(
            uid = 2001,
            type = AppAttributionType.EXACT,
            packages = listOf("com.example.dns"),
            primaryPackage = "com.example.dns",
            resolved = true
        )
        val event = StreamingDiagnostics.observeDns(
            domain = "www.youtube.com",
            appPackage = "com.example.dns",
            appName = "DNS App",
            appAttribution = attribution
        )
        assertEquals(StreamingClassification.STREAMING_CANDIDATE, event?.classification)
        assertEquals(StreamingEvidenceSource.DNS, event?.evidenceSource)
        assertEquals(attribution, event?.appAttribution)
        assertEquals("com.example.dns", event?.appPackage)
    }

    @Test
    fun `TLS integration records TLS SNI evidence and preserves attribution`() {
        StreamingDiagnostics.enabled = true
        val attribution = AppAttribution(
            uid = 2002,
            type = AppAttributionType.SHARED_UID,
            packages = listOf("com.example.one", "com.example.two"),
            resolved = true
        )
        val event = StreamingDiagnostics.observeTlsSni(
            host = "doubleclick.net",
            status = TlsSniInspectionStatus.BLOCKED,
            appPackage = "com.example.one",
            appAttribution = attribution
        )
        assertEquals(StreamingClassification.AD_RELATED_HOST_CANDIDATE, event?.classification)
        assertEquals(StreamingEvidenceSource.TLS_SNI, event?.evidenceSource)
        assertEquals(attribution, event?.appAttribution)
    }

    @Test
    fun `proxy integration records HTTPS proxy evidence and preserves package`() {
        StreamingDiagnostics.enabled = true
        val event = StreamingDiagnostics.observeProxy(
            host = "www.youtube.com",
            appPackage = "com.example.proxy",
            appName = "Proxy App"
        )
        assertEquals(StreamingClassification.STREAMING_CANDIDATE, event?.classification)
        assertEquals(StreamingEvidenceSource.HTTPS_PROXY, event?.evidenceSource)
        assertEquals("com.example.proxy", event?.appPackage)
        assertEquals("Proxy App", event?.appName)
    }

    @Test
    fun `disabled integration does not classify or store events`() {
        StreamingDiagnostics.enabled = false
        StreamingDiagnosticsHub.clear()
        val event = StreamingDiagnostics.observeDns("www.youtube.com")
        assertNull(event)
        assertTrue(StreamingDiagnosticsHub.snapshot().isEmpty())
    }

    @Test
    fun `unsupported integration evidence remains unknown`() {
        StreamingDiagnostics.enabled = true
        val event = StreamingDiagnostics.observeTlsSni(
            host = null,
            status = TlsSniInspectionStatus.INCOMPLETE
        )
        assertEquals(StreamingClassification.UNKNOWN, event?.classification)
        assertEquals(StreamingEvidenceSource.TLS_SNI, event?.evidenceSource)
    }
}
