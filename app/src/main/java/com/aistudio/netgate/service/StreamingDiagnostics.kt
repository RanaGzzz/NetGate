package com.aistudio.netgate.service

import com.aistudio.netgate.data.model.StreamingClassification
import com.aistudio.netgate.data.model.StreamingConfidence
import com.aistudio.netgate.data.model.StreamingDiagnosticEvent
import com.aistudio.netgate.data.model.StreamingEvidenceSource
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong

/**
 * Safe feature control for streaming diagnostics.
 *
 * Disabled mode preserves existing behavior and avoids diagnostic work.
 */
object StreamingDiagnostics {
    @Volatile
    var enabled: Boolean = false

    fun observeDns(
        domain: String,
        protocol: String = "DNS",
        appPackage: String = "",
        appName: String = "",
        appAttribution: AppAttribution? = null,
        encryptedDns: Boolean = false,
        fragmented: Boolean = false,
        unsupported: Boolean = false,
        ambiguous: Boolean = false,
        adRelated: Boolean? = null
    ): StreamingDiagnosticEvent? {
        if (!enabled) return null
        val classification = StreamingTrafficClassifier.classifyDomain(
            domain = domain,
            evidenceSource = StreamingEvidenceSource.DNS,
            protocol = protocol,
            encryptedDns = encryptedDns,
            fragmented = fragmented,
            unsupported = unsupported,
            ambiguous = ambiguous,
            adRelated = adRelated
        )
        return StreamingDiagnosticsHub.recordCandidate(
            classification = classification,
            evidenceSource = StreamingEvidenceSource.DNS,
            domain = domain,
            protocol = protocol,
            appPackage = appPackage,
            appName = appName,
            appAttribution = appAttribution,
            reason = "DNS hostname observation",
            confidence = confidenceFor(classification)
        )
    }

    fun observeTlsSni(
        host: String?,
        status: TlsSniInspectionStatus,
        protocol: String = "TCP/TLS",
        appPackage: String = "",
        appName: String = "",
        appAttribution: AppAttribution? = null,
        encryptedDns: Boolean = false,
        fragmented: Boolean = false,
        unsupported: Boolean = false,
        ambiguous: Boolean = false,
        adRelated: Boolean? = null
    ): StreamingDiagnosticEvent? {
        if (!enabled) return null
        val resolvedHost = host.orEmpty()
        val resolvedUnsupported = unsupported || status == TlsSniInspectionStatus.UNSUPPORTED ||
            status == TlsSniInspectionStatus.INCOMPLETE || status == TlsSniInspectionStatus.NO_SNI ||
            status == TlsSniInspectionStatus.NOT_TLS
        val classification = StreamingTrafficClassifier.classify(
            host = resolvedHost,
            evidenceSource = StreamingEvidenceSource.TLS_SNI,
            protocol = protocol,
            tlsStatus = status,
            encryptedDns = encryptedDns,
            fragmented = fragmented,
            unsupported = resolvedUnsupported,
            ambiguous = ambiguous,
            adRelated = adRelated
        )
        return StreamingDiagnosticsHub.recordCandidate(
            classification = classification,
            evidenceSource = StreamingEvidenceSource.TLS_SNI,
            domain = resolvedHost,
            protocol = protocol,
            appPackage = appPackage,
            appName = appName,
            appAttribution = appAttribution,
            reason = "TLS SNI observation: ${status.name}",
            confidence = confidenceFor(classification)
        )
    }

    fun observeProxy(
        host: String,
        protocol: String = "HTTPS",
        appPackage: String = "",
        appName: String = "",
        appAttribution: AppAttribution? = null,
        encryptedDns: Boolean = false,
        fragmented: Boolean = false,
        unsupported: Boolean = false,
        ambiguous: Boolean = false,
        adRelated: Boolean? = null
    ): StreamingDiagnosticEvent? {
        if (!enabled) return null
        val classification = StreamingTrafficClassifier.classifyDomain(
            domain = host,
            evidenceSource = StreamingEvidenceSource.HTTPS_PROXY,
            protocol = protocol,
            encryptedDns = encryptedDns,
            fragmented = fragmented,
            unsupported = unsupported,
            ambiguous = ambiguous,
            adRelated = adRelated
        )
        return StreamingDiagnosticsHub.recordCandidate(
            classification = classification,
            evidenceSource = StreamingEvidenceSource.HTTPS_PROXY,
            domain = host,
            protocol = protocol,
            appPackage = appPackage,
            appName = appName,
            appAttribution = appAttribution,
            reason = "Proxy hostname observation",
            confidence = confidenceFor(classification)
        )
    }

    fun observeFlow(
        host: String,
        protocol: String = "FLOW",
        appPackage: String = "",
        appName: String = "",
        appAttribution: AppAttribution? = null,
        hasFlowMetadata: Boolean = false,
        encryptedDns: Boolean = false,
        fragmented: Boolean = false,
        unsupported: Boolean = false,
        ambiguous: Boolean = !hasFlowMetadata,
        adRelated: Boolean? = null
    ): StreamingDiagnosticEvent? {
        if (!enabled) return null
        val classification = StreamingTrafficClassifier.classifyDomain(
            domain = host,
            evidenceSource = StreamingEvidenceSource.FLOW_METADATA,
            protocol = protocol,
            encryptedDns = encryptedDns,
            fragmented = fragmented,
            unsupported = unsupported,
            ambiguous = ambiguous,
            adRelated = adRelated
        )
        return StreamingDiagnosticsHub.recordCandidate(
            classification = classification,
            evidenceSource = StreamingEvidenceSource.FLOW_METADATA,
            domain = host,
            protocol = protocol,
            appPackage = appPackage,
            appName = appName,
            appAttribution = appAttribution,
            reason = "Flow metadata observation",
            confidence = confidenceFor(classification)
        )
    }

    fun observe(
        domain: String? = null,
        host: String? = null,
        evidenceSource: StreamingEvidenceSource = StreamingEvidenceSource.DNS,
        protocol: String = "",
        appPackage: String = "",
        appName: String = "",
        appAttribution: AppAttribution? = null,
        tlsStatus: TlsSniInspectionStatus? = null,
        encryptedDns: Boolean = false,
        fragmented: Boolean = false,
        unsupported: Boolean = false,
        ambiguous: Boolean = false,
        adRelated: Boolean? = null
    ): StreamingDiagnosticEvent? {
        val resolvedHost = (host ?: domain).orEmpty()
        return when (evidenceSource) {
            StreamingEvidenceSource.DNS -> observeDns(
                resolvedHost, protocol.ifBlank { "DNS" }, appPackage, appName, appAttribution,
                encryptedDns, fragmented, unsupported, ambiguous, adRelated
            )
            StreamingEvidenceSource.TLS_SNI -> observeTlsSni(
                resolvedHost, tlsStatus ?: TlsSniInspectionStatus.UNSUPPORTED,
                protocol.ifBlank { "TCP/TLS" }, appPackage, appName, appAttribution,
                encryptedDns, fragmented, unsupported, ambiguous, adRelated
            )
            StreamingEvidenceSource.HTTPS_PROXY -> observeProxy(
                resolvedHost, protocol.ifBlank { "HTTPS" }, appPackage, appName, appAttribution,
                encryptedDns, fragmented, unsupported, ambiguous, adRelated
            )
            StreamingEvidenceSource.FLOW_METADATA -> observeFlow(
                resolvedHost, protocol.ifBlank { "FLOW" }, appPackage, appName, appAttribution,
                hasFlowMetadata = true, encryptedDns, fragmented, unsupported, ambiguous, adRelated
            )
            StreamingEvidenceSource.ENDPOINT_ASSOCIATION -> observeDns(
                resolvedHost, protocol.ifBlank { "DNS" }, appPackage, appName, appAttribution,
                encryptedDns, fragmented, unsupported, ambiguous, adRelated
            )
        }
    }

    private fun confidenceFor(classification: StreamingClassification): StreamingConfidence {
        return when (classification) {
            StreamingClassification.STREAMING_CANDIDATE,
            StreamingClassification.AD_RELATED_HOST_CANDIDATE -> StreamingConfidence.LOW
            StreamingClassification.UNKNOWN -> StreamingConfidence.NONE
        }
    }
}

/**
 * Bounded, expiring, in-memory hub for streaming diagnostic candidates.
 *
 * The hub stores metadata only. It never authorizes blocking or changes
 * enforcement decisions.
 */
object StreamingDiagnosticsHub {

    const val MAX_EVENTS = 200
    const val MAX_AGE_MS = 24L * 60L * 60L * 1000L

    var enabled: Boolean
        get() = StreamingDiagnostics.enabled
        set(value) {
            StreamingDiagnostics.enabled = value
        }

    private val idCounter = AtomicLong(0L)
    private val lock = Any()
    private val events = ArrayDeque<StreamingDiagnosticEvent>(MAX_EVENTS)
    private val _eventsFlow = kotlinx.coroutines.flow.MutableStateFlow<List<StreamingDiagnosticEvent>>(emptyList())
    val eventsFlow: kotlinx.coroutines.flow.StateFlow<List<StreamingDiagnosticEvent>> = _eventsFlow.asStateFlow()

    fun recordEvent(event: StreamingDiagnosticEvent): StreamingDiagnosticEvent {
        if (!enabled) return event
        val normalized = if (event.id > 0L) event else event.copy(id = idCounter.incrementAndGet())
        val now = System.currentTimeMillis()
        synchronized(lock) {
            removeExpiredLocked(now)
            while (events.size >= MAX_EVENTS) {
                events.removeFirst()
            }
            events.addLast(normalized)
            _eventsFlow.value = events.toList()
        }
        return normalized
    }

    fun snapshot(): List<StreamingDiagnosticEvent> {
        val now = System.currentTimeMillis()
        synchronized(lock) {
            removeExpiredLocked(now)
            return events.toList()
        }
    }

    fun clear() {
        synchronized(lock) {
            events.clear()
            _eventsFlow.value = emptyList()
        }
    }

    private fun removeExpiredLocked(now: Long) {
        while (events.isNotEmpty() && now - events.first().timestampMs > MAX_AGE_MS) {
            events.removeFirst()
        }
    }

    /**
     * Convenience entry point for detection-only classification. It does not
     * change any enforcement decision.
     */
    fun recordCandidate(
        classification: StreamingClassification,
        evidenceSource: StreamingEvidenceSource,
        domain: String = "",
        protocol: String = "",
        appPackage: String = "",
        appName: String = "",
        appAttribution: AppAttribution? = null,
        reason: String = "",
        confidence: StreamingConfidence = StreamingConfidence.NONE,
        timestampMs: Long = System.currentTimeMillis(),
        id: Long = 0L
    ): StreamingDiagnosticEvent {
        val event = StreamingDiagnosticEvent(
            id = id,
            timestampMs = timestampMs,
            classification = classification,
            evidenceSource = evidenceSource,
            domain = domain,
            protocol = protocol,
            appPackage = appPackage,
            appName = appName,
            appAttribution = appAttribution,
            reason = reason,
            confidence = confidence
        )
        return recordEvent(event)
    }

    fun observeDns(
        domain: String,
        protocol: String = "DNS",
        appPackage: String = "",
        appName: String = "",
        appAttribution: AppAttribution? = null,
        encryptedDns: Boolean = false,
        fragmented: Boolean = false,
        unsupported: Boolean = false,
        ambiguous: Boolean = false,
        adRelated: Boolean? = null
    ): StreamingDiagnosticEvent? =
        StreamingDiagnostics.observeDns(
            domain, protocol, appPackage, appName, appAttribution,
            encryptedDns, fragmented, unsupported, ambiguous, adRelated
        )

    fun observeTlsSni(
        host: String?,
        status: TlsSniInspectionStatus,
        protocol: String = "TCP/TLS",
        appPackage: String = "",
        appName: String = "",
        appAttribution: AppAttribution? = null,
        encryptedDns: Boolean = false,
        fragmented: Boolean = false,
        unsupported: Boolean = false,
        ambiguous: Boolean = false,
        adRelated: Boolean? = null
    ): StreamingDiagnosticEvent? =
        StreamingDiagnostics.observeTlsSni(
            host, status, protocol, appPackage, appName, appAttribution,
            encryptedDns, fragmented, unsupported, ambiguous, adRelated
        )

    fun observeProxy(
        host: String,
        protocol: String = "HTTPS",
        appPackage: String = "",
        appName: String = "",
        appAttribution: AppAttribution? = null,
        encryptedDns: Boolean = false,
        fragmented: Boolean = false,
        unsupported: Boolean = false,
        ambiguous: Boolean = false,
        adRelated: Boolean? = null
    ): StreamingDiagnosticEvent? =
        StreamingDiagnostics.observeProxy(
            host, protocol, appPackage, appName, appAttribution,
            encryptedDns, fragmented, unsupported, ambiguous, adRelated
        )

    fun observeFlow(
        host: String,
        protocol: String = "FLOW",
        appPackage: String = "",
        appName: String = "",
        appAttribution: AppAttribution? = null,
        hasFlowMetadata: Boolean = false,
        encryptedDns: Boolean = false,
        fragmented: Boolean = false,
        unsupported: Boolean = false,
        ambiguous: Boolean = !hasFlowMetadata,
        adRelated: Boolean? = null
    ): StreamingDiagnosticEvent? =
        StreamingDiagnostics.observeFlow(
            host, protocol, appPackage, appName, appAttribution,
            hasFlowMetadata, encryptedDns, fragmented, unsupported, ambiguous, adRelated
        )

    fun observe(
        domain: String? = null,
        host: String? = null,
        evidenceSource: StreamingEvidenceSource = StreamingEvidenceSource.DNS,
        protocol: String = "",
        appPackage: String = "",
        appName: String = "",
        appAttribution: AppAttribution? = null,
        tlsStatus: TlsSniInspectionStatus? = null,
        encryptedDns: Boolean = false,
        fragmented: Boolean = false,
        unsupported: Boolean = false,
        ambiguous: Boolean = false,
        adRelated: Boolean? = null
    ): StreamingDiagnosticEvent? =
        StreamingDiagnostics.observe(
            domain, host, evidenceSource, protocol, appPackage, appName, appAttribution,
            tlsStatus, encryptedDns, fragmented, unsupported, ambiguous, adRelated
        )
}

/**
 * Conservative, detection-only classifier. Unknown or ambiguous evidence stays
 * UNKNOWN. It never authorizes blocking.
 */
object StreamingTrafficClassifier {

    private val streamingHostSuffixes = setOf(
        "youtube.com",
        "googlevideo.com",
        "netflix.com",
        "nflxvideo.net",
        "twitch.tv",
        "ttvnw.net",
        "hulu.com",
        "disneyplus.com",
        "primevideo.com",
        "vimeo.com",
        "spotify.com",
        "scdn.co"
    )

    fun classify(
        domain: String? = null,
        host: String? = null,
        evidenceSource: StreamingEvidenceSource? = null,
        source: StreamingEvidenceSource? = null,
        protocol: String = "",
        tlsStatus: TlsSniInspectionStatus? = null,
        encryptedDns: Boolean = false,
        fragmented: Boolean = false,
        unsupported: Boolean = false,
        ambiguous: Boolean = false,
        adRelated: Boolean? = null
    ): StreamingClassification {
        val resolvedHost = (host ?: domain ?: "").trim().trimEnd('.').lowercase()
        val resolvedSource = evidenceSource ?: source
        if (resolvedHost.isEmpty() || resolvedSource == null) return StreamingClassification.UNKNOWN
        if (encryptedDns || fragmented || unsupported || ambiguous) return StreamingClassification.UNKNOWN
        if (tlsStatus != null && tlsStatus != TlsSniInspectionStatus.ALLOWED && tlsStatus != TlsSniInspectionStatus.BLOCKED) {
            return StreamingClassification.UNKNOWN
        }
        val isAd = adRelated ?: AdBlockFilterEngine.BUILTIN_AD_CORE_DOMAINS.any { suffix ->
            resolvedHost == suffix || resolvedHost.endsWith(".$suffix")
        } || AdBlockFilterEngine.currentMatcherSnapshot()?.isBlockedByAdFilter(resolvedHost) == true
        if (isAd) return StreamingClassification.AD_RELATED_HOST_CANDIDATE
        val isStreaming = streamingHostSuffixes.any { suffix ->
            resolvedHost == suffix || resolvedHost.endsWith(".$suffix")
        }
        return if (isStreaming) StreamingClassification.STREAMING_CANDIDATE else StreamingClassification.UNKNOWN
    }

    fun classifyHost(
        host: String,
        evidenceSource: StreamingEvidenceSource = StreamingEvidenceSource.DNS,
        protocol: String = "",
        tlsStatus: TlsSniInspectionStatus? = null,
        encryptedDns: Boolean = false,
        fragmented: Boolean = false,
        unsupported: Boolean = false,
        ambiguous: Boolean = false,
        adRelated: Boolean? = null
    ): StreamingClassification {
        return classify(
            host = host,
            evidenceSource = evidenceSource,
            protocol = protocol,
            tlsStatus = tlsStatus,
            encryptedDns = encryptedDns,
            fragmented = fragmented,
            unsupported = unsupported,
            ambiguous = ambiguous,
            adRelated = adRelated
        )
    }

    fun classifyDomain(
        domain: String,
        evidenceSource: StreamingEvidenceSource = StreamingEvidenceSource.DNS,
        protocol: String = "",
        tlsStatus: TlsSniInspectionStatus? = null,
        encryptedDns: Boolean = false,
        fragmented: Boolean = false,
        unsupported: Boolean = false,
        ambiguous: Boolean = false,
        adRelated: Boolean? = null
    ): StreamingClassification {
        return classify(
            domain = domain,
            evidenceSource = evidenceSource,
            protocol = protocol,
            tlsStatus = tlsStatus,
            encryptedDns = encryptedDns,
            fragmented = fragmented,
            unsupported = unsupported,
            ambiguous = ambiguous,
            adRelated = adRelated
        )
    }
}

/** Compatibility alias for callers that use diagnostic-oriented naming. */
object StreamingDiagnosticClassifier {
    fun classify(
        domain: String? = null,
        host: String? = null,
        evidenceSource: StreamingEvidenceSource? = null,
        source: StreamingEvidenceSource? = null,
        protocol: String = "",
        tlsStatus: TlsSniInspectionStatus? = null,
        encryptedDns: Boolean = false,
        fragmented: Boolean = false,
        unsupported: Boolean = false,
        ambiguous: Boolean = false,
        adRelated: Boolean? = null
    ): StreamingClassification {
        return StreamingTrafficClassifier.classify(
            domain = domain,
            host = host,
            evidenceSource = evidenceSource,
            source = source,
            protocol = protocol,
            tlsStatus = tlsStatus,
            encryptedDns = encryptedDns,
            fragmented = fragmented,
            unsupported = unsupported,
            ambiguous = ambiguous,
            adRelated = adRelated
        )
    }
}

/** Compatibility alias for callers that use candidate-oriented naming. */
val StreamingCandidateClassifier = StreamingTrafficClassifier


// Compatibility aliases for callers that use service-package imports.
typealias StreamingDiagnosticEvent = com.aistudio.netgate.data.model.StreamingDiagnosticEvent
typealias StreamingClassification = com.aistudio.netgate.data.model.StreamingClassification
typealias StreamingEvidenceSource = com.aistudio.netgate.data.model.StreamingEvidenceSource
typealias StreamingConfidence = com.aistudio.netgate.data.model.StreamingConfidence
typealias StreamingEvidenceQuality = com.aistudio.netgate.data.model.StreamingConfidence
typealias StreamingDiagnosticEventAlias = com.aistudio.netgate.data.model.StreamingDiagnosticEvent
typealias StreamingClassificationAlias = com.aistudio.netgate.data.model.StreamingClassification
typealias StreamingEvidenceSourceAlias = com.aistudio.netgate.data.model.StreamingEvidenceSource
typealias StreamingConfidenceAlias = com.aistudio.netgate.data.model.StreamingConfidence

// Compatibility aliases for callers that use alternative observer names.
val StreamingDiagnosticObserver = StreamingDiagnostics
val StreamingObservationRecorder = StreamingDiagnostics
val StreamingDiagnosticsIntegration = StreamingDiagnostics
val StreamingDiagnosticIntegration = StreamingDiagnostics
