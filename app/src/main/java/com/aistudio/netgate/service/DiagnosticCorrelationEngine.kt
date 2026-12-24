package com.aistudio.netgate.service

import com.aistudio.netgate.data.model.AdBlockDiagnosticEvent
import com.aistudio.netgate.data.model.CorrelationState
import com.aistudio.netgate.data.model.DiagnosticCorrelationObservation
import com.aistudio.netgate.data.model.DiagnosticCorrelationResult
import com.aistudio.netgate.data.model.DiagnosticEvidenceCategory
import com.aistudio.netgate.data.model.DiagnosticEvidenceClassifier
import com.aistudio.netgate.data.model.DiagnosticSource
import com.aistudio.netgate.data.model.DiagnosticSourceStatus
import com.aistudio.netgate.service.dns.CnameObservationStatus
import com.aistudio.netgate.service.BrowserDiagnosticsHub
import com.aistudio.netgate.service.StreamingDiagnosticsHub
import com.aistudio.netgate.service.policy.AdultContentFilterDiagnosticsHub
import com.aistudio.netgate.service.policy.FamilyRewriteDiagnosticsHub

/**
 * Read-only cross-source diagnostic correlation.
 *
 * Correlation labels associations. It never changes an original event.
 */
object DiagnosticCorrelationEngine {

    const val DEFAULT_MAXIMUM_OBSERVATIONS = 50
    const val DEFAULT_MAXIMUM_WINDOW_MS = 5L * 60L * 1000L

    private const val ADBLOCK_WINDOW_MS = 5_000L
    private const val STREAMING_WINDOW_MS = 60_000L
    private const val TLS_WINDOW_MS = 30_000L

    fun correlate(
        primary: AdBlockDiagnosticEvent,
        tlsSniObservation: TlsSniObservation? = null,
        maximumObservations: Int = DEFAULT_MAXIMUM_OBSERVATIONS
    ): DiagnosticCorrelationResult {
        val primaryHost = normalizeHost(primary.domain)
        val primaryCategory = DiagnosticEvidenceClassifier.categoryFor(primary).name
        val observations = mutableListOf<DiagnosticCorrelationObservation>()
        val statuses = mutableListOf<DiagnosticSourceStatus>()

        // CNAME is embedded in the primary AdBlock event.
        evaluateCname(primary, primaryHost, observations, statuses)

        // Family rewrite.
        evaluateFamilyRewrite(primary, primaryHost, observations, statuses)

        // Adult content.
        evaluateAdultContent(primary, primaryHost, observations, statuses)

        // Streaming.
        evaluateStreaming(primary, primaryHost, observations, statuses)

        // Browser.
        evaluateBrowser(primary, primaryHost, observations, statuses)

        // TLS/SNI is caller-supplied only.
        evaluateTls(primary, primaryHost, tlsSniObservation, observations, statuses)

        val ordered = observations
            .distinctBy { it.source to it.eventId }
            .sortedWith(
                compareBy<DiagnosticCorrelationObservation> { if (it.state == CorrelationState.MATCH) 0 else 1 }
                    .thenBy { timestampDistance(it.timestampMs, primary.timestampMs) }
                    .thenBy { it.source.ordinal }
                    .thenBy { it.eventId ?: Long.MAX_VALUE }
            )
            .take(maximumObservations.coerceIn(0, DEFAULT_MAXIMUM_OBSERVATIONS))

        val missing = statuses.filter { it.state == CorrelationState.NO_MATCH || it.state == CorrelationState.UNAVAILABLE }
            .map { it.source }
            .distinct()
        // Keep missing-source reporting limited to sources with no match.
        val noMatchSources = statuses
            .filter { it.state == CorrelationState.NO_MATCH }
            .map { it.source }
            .distinct()
        val unavailableSources = statuses
            .filter { it.state == CorrelationState.UNAVAILABLE || it.state == CorrelationState.DISABLED }
            .map { it.source }
            .distinct()
        val unsupportedSources = statuses
            .filter { it.state == CorrelationState.UNSUPPORTED }
            .map { it.source }
            .distinct()

        return DiagnosticCorrelationResult(
            primaryEventId = primary.id,
            primaryTimestampMs = primary.timestampMs,
            primaryHost = primaryHost,
            primaryDecision = primary.decision.name,
            primaryProvenance = primary.provenance.source.name,
            primaryCompleteness = primary.completeness.name,
            primaryEvidenceCategory = primaryCategory,
            primaryAppAttribution = primary.appAttribution,
            maximumObservations = maximumObservations.coerceIn(0, DEFAULT_MAXIMUM_OBSERVATIONS),
            maximumWindowMs = DEFAULT_MAXIMUM_WINDOW_MS,
            observations = ordered,
            sourceStatuses = statuses,
            missingSources = noMatchSources,
            unavailableSources = unavailableSources,
            unsupportedSources = unsupportedSources
        )
    }

    private fun timestampDistance(candidate: Long?, primary: Long): Long {
        if (candidate == null || candidate <= 0L) return Long.MAX_VALUE
        return kotlin.math.abs(candidate - primary)
    }

    private fun normalizeHost(value: String): String =
        value.trim().trimEnd('.').lowercase()

    private fun hasUsableIdentity(host: String, timestampMs: Long?): Boolean =
        host.isNotBlank() && (timestampMs ?: 0L) > 0L

    private fun evaluateCname(
        primary: AdBlockDiagnosticEvent,
        primaryHost: String,
        observations: MutableList<DiagnosticCorrelationObservation>,
        statuses: MutableList<DiagnosticSourceStatus>
    ) {
        val cname = primary.cnameObservation
        val queriedHost = normalizeHost(cname.queriedHost)
        val observedAt = cname.observedAtMs
        if (cname.status == CnameObservationStatus.UNAVAILABLE) {
            statuses += DiagnosticSourceStatus(
                source = DiagnosticSource.CNAME,
                state = CorrelationState.UNAVAILABLE,
                eventId = null,
                reason = "CNAME observation is unavailable."
            )
            return
        }
        if (cname.status == CnameObservationStatus.NONE) {
            statuses += DiagnosticSourceStatus(
                source = DiagnosticSource.CNAME,
                state = CorrelationState.NO_MATCH,
                eventId = null,
                reason = "No CNAME observation was recorded."
            )
            observations += DiagnosticCorrelationObservation(
                source = DiagnosticSource.CNAME,
                eventId = null,
                timestampMs = if (observedAt > 0L) observedAt else primary.timestampMs,
                host = queriedHost.ifBlank { primaryHost },
                state = CorrelationState.NO_MATCH,
                relationship = "none",
                rationale = "No CNAME observation was recorded."
            )
            return
        }
        val hostMatch = queriedHost == primaryHost ||
            cname.chain.map(::normalizeHost).contains(primaryHost) ||
            normalizeHost(cname.finalTarget.orEmpty()) == primaryHost
        val timeMatch = observedAt <= 0L || kotlin.math.abs(observedAt - primary.timestampMs) <= ADBLOCK_WINDOW_MS
        val state = if (hostMatch && timeMatch) CorrelationState.MATCH else CorrelationState.NO_MATCH
        val rationale = when {
            state == CorrelationState.MATCH -> "CNAME chain explicitly supports the primary host."
            !hostMatch -> "CNAME host does not match the primary host."
            else -> "CNAME observation is outside the time window."
        }
        statuses += DiagnosticSourceStatus(
            source = DiagnosticSource.CNAME,
            state = state,
            eventId = null,
            reason = rationale
        )
        observations += DiagnosticCorrelationObservation(
            source = DiagnosticSource.CNAME,
            eventId = null,
            timestampMs = if (observedAt > 0L) observedAt else primary.timestampMs,
            host = queriedHost.ifBlank { primaryHost },
            state = state,
            relationship = if (state == CorrelationState.MATCH) "cname_chain" else "none",
            rationale = rationale,
            evidenceCategory = DiagnosticEvidenceCategory.INFERRED_CANDIDATE.name
        )
    }

    private fun evaluateFamilyRewrite(
        primary: AdBlockDiagnosticEvent,
        primaryHost: String,
        observations: MutableList<DiagnosticCorrelationObservation>,
        statuses: MutableList<DiagnosticSourceStatus>
    ) {
        if (!FamilyRewriteDiagnosticsHub.enabled) {
            statuses += DiagnosticSourceStatus(DiagnosticSource.FAMILY_REWRITE, CorrelationState.DISABLED, null, "Family rewrite diagnostics are disabled.")
            return
        }
        val events = FamilyRewriteDiagnosticsHub.snapshot()
        if (events.isEmpty()) {
            statuses += DiagnosticSourceStatus(DiagnosticSource.FAMILY_REWRITE, CorrelationState.UNAVAILABLE, null, "No family rewrite diagnostic events are retained.")
            return
        }
        var usableFound = false
        var anyMatch = false
        for (event in events) {
            val host = normalizeHost(event.sourceHostname.ifBlank { event.aliasDomain.orEmpty() })
            val timestamp = event.timestampMs
            if (!hasUsableIdentity(host, timestamp)) continue
            usableFound = true
            val hostMatch = host == primaryHost || normalizeHost(event.aliasDomain.orEmpty()) == primaryHost
            val timeMatch = kotlin.math.abs(timestamp - primary.timestampMs) <= ADBLOCK_WINDOW_MS
            val state = if (hostMatch && timeMatch) CorrelationState.MATCH else CorrelationState.NO_MATCH
            if (state == CorrelationState.MATCH) anyMatch = true
            val rationale = when {
                state == CorrelationState.MATCH -> "Family rewrite host matches the primary host within 5 seconds."
                !hostMatch -> "Family rewrite host does not match the primary host."
                else -> "Family rewrite event is outside the 5-second window."
            }
            observations += DiagnosticCorrelationObservation(
                source = DiagnosticSource.FAMILY_REWRITE,
                eventId = event.id,
                timestampMs = timestamp,
                host = host,
                state = state,
                relationship = if (state == CorrelationState.MATCH) "family_rewrite" else "none",
                rationale = rationale
            )
        }
        if (!usableFound) {
            statuses += DiagnosticSourceStatus(DiagnosticSource.FAMILY_REWRITE, CorrelationState.UNAVAILABLE, null, "Retained family rewrite events lack usable host or timestamp data.")
            return
        }
        statuses += DiagnosticSourceStatus(
            source = DiagnosticSource.FAMILY_REWRITE,
            state = if (anyMatch) CorrelationState.MATCH else CorrelationState.NO_MATCH,
            eventId = null,
            reason = if (anyMatch) "At least one family rewrite event matches." else "No family rewrite event matches."
        )
    }

    private fun evaluateAdultContent(
        primary: AdBlockDiagnosticEvent,
        primaryHost: String,
        observations: MutableList<DiagnosticCorrelationObservation>,
        statuses: MutableList<DiagnosticSourceStatus>
    ) {
        if (!AdultContentFilterDiagnosticsHub.enabled) {
            statuses += DiagnosticSourceStatus(DiagnosticSource.ADULT_CONTENT, CorrelationState.DISABLED, null, "Adult content diagnostics are disabled.")
            return
        }
        val events = AdultContentFilterDiagnosticsHub.snapshot()
        if (events.isEmpty()) {
            statuses += DiagnosticSourceStatus(DiagnosticSource.ADULT_CONTENT, CorrelationState.UNAVAILABLE, null, "No adult content diagnostic events are retained.")
            return
        }
        var usableFound = false
        var anyMatch = false
        for (event in events) {
            val host = normalizeHost(event.sourceHostname.ifBlank { event.matchedRuleDomain })
            val timestamp = event.timestampMs
            if (!hasUsableIdentity(host, timestamp)) continue
            usableFound = true
            val hostMatch = host == primaryHost || normalizeHost(event.matchedRuleDomain) == primaryHost
            val timeMatch = kotlin.math.abs(timestamp - primary.timestampMs) <= ADBLOCK_WINDOW_MS
            val state = if (hostMatch && timeMatch) CorrelationState.MATCH else CorrelationState.NO_MATCH
            if (state == CorrelationState.MATCH) anyMatch = true
            val rationale = when {
                state == CorrelationState.MATCH -> "Adult content host matches the primary host within 5 seconds."
                !hostMatch -> "Adult content host does not match the primary host."
                else -> "Adult content event is outside the 5-second window."
            }
            observations += DiagnosticCorrelationObservation(
                source = DiagnosticSource.ADULT_CONTENT,
                eventId = event.id,
                timestampMs = timestamp,
                host = host,
                state = state,
                relationship = if (state == CorrelationState.MATCH) "adult_content" else "none",
                rationale = rationale
            )
        }
        if (!usableFound) {
            statuses += DiagnosticSourceStatus(DiagnosticSource.ADULT_CONTENT, CorrelationState.UNAVAILABLE, null, "Retained adult content events lack usable host or timestamp data.")
            return
        }
        statuses += DiagnosticSourceStatus(
            source = DiagnosticSource.ADULT_CONTENT,
            state = if (anyMatch) CorrelationState.MATCH else CorrelationState.NO_MATCH,
            eventId = null,
            reason = if (anyMatch) "At least one adult content event matches." else "No adult content event matches."
        )
    }

    private fun evaluateStreaming(
        primary: AdBlockDiagnosticEvent,
        primaryHost: String,
        observations: MutableList<DiagnosticCorrelationObservation>,
        statuses: MutableList<DiagnosticSourceStatus>
    ) {
        if (!StreamingDiagnosticsHub.enabled) {
            statuses += DiagnosticSourceStatus(DiagnosticSource.STREAMING, CorrelationState.DISABLED, null, "Streaming diagnostics are disabled.")
            return
        }
        val events = StreamingDiagnosticsHub.snapshot()
        if (events.isEmpty()) {
            statuses += DiagnosticSourceStatus(DiagnosticSource.STREAMING, CorrelationState.UNAVAILABLE, null, "No streaming diagnostic events are retained.")
            return
        }
        var usableFound = false
        var anyMatch = false
        for (event in events) {
            val host = normalizeHost(event.domain)
            val timestamp = event.timestampMs
            if (!hasUsableIdentity(host, timestamp)) continue
            usableFound = true
            val hostMatch = host == primaryHost
            val timeMatch = kotlin.math.abs(timestamp - primary.timestampMs) <= STREAMING_WINDOW_MS
            val state = if (hostMatch && timeMatch) CorrelationState.MATCH else CorrelationState.NO_MATCH
            if (state == CorrelationState.MATCH) anyMatch = true
            val rationale = when {
                state == CorrelationState.MATCH -> "Streaming host matches the primary host within 60 seconds."
                !hostMatch -> "Streaming host does not match the primary host."
                else -> "Streaming event is outside the 60-second window."
            }
            observations += DiagnosticCorrelationObservation(
                source = DiagnosticSource.STREAMING,
                eventId = event.id,
                timestampMs = timestamp,
                host = host,
                state = state,
                relationship = if (state == CorrelationState.MATCH) "streaming_candidate" else "none",
                rationale = rationale
            )
        }
        if (!usableFound) {
            statuses += DiagnosticSourceStatus(DiagnosticSource.STREAMING, CorrelationState.UNAVAILABLE, null, "Retained streaming events lack usable host or timestamp data.")
            return
        }
        statuses += DiagnosticSourceStatus(
            source = DiagnosticSource.STREAMING,
            state = if (anyMatch) CorrelationState.MATCH else CorrelationState.NO_MATCH,
            eventId = null,
            reason = if (anyMatch) "At least one streaming event matches." else "No streaming event matches."
        )
    }

    private fun evaluateBrowser(
        primary: AdBlockDiagnosticEvent,
        primaryHost: String,
        observations: MutableList<DiagnosticCorrelationObservation>,
        statuses: MutableList<DiagnosticSourceStatus>
    ) {
        if (!BrowserDiagnosticsHub.enabled) {
            statuses += DiagnosticSourceStatus(DiagnosticSource.BROWSER, CorrelationState.DISABLED, null, "Browser diagnostics are disabled.")
            return
        }
        val events = BrowserDiagnosticsHub.snapshot()
        if (events.isEmpty()) {
            statuses += DiagnosticSourceStatus(DiagnosticSource.BROWSER, CorrelationState.UNAVAILABLE, null, "No browser diagnostic events are retained.")
            return
        }
        var usableFound = false
        var anyMatch = false
        for (event in events) {
            val host = normalizeHost(event.hostname)
            val timestamp = event.timestampMs
            if (!hasUsableIdentity(host, timestamp)) continue
            usableFound = true
            val hostMatch = host == primaryHost
            val timeMatch = kotlin.math.abs(timestamp - primary.timestampMs) <= ADBLOCK_WINDOW_MS
            val state = if (hostMatch && timeMatch) CorrelationState.MATCH else CorrelationState.NO_MATCH
            if (state == CorrelationState.MATCH) anyMatch = true
            val rationale = when {
                state == CorrelationState.MATCH -> "Browser host matches the primary host within 5 seconds."
                !hostMatch -> "Browser host does not match the primary host."
                else -> "Browser event is outside the 5-second window."
            }
            observations += DiagnosticCorrelationObservation(
                source = DiagnosticSource.BROWSER,
                eventId = event.id,
                timestampMs = timestamp,
                host = host,
                state = state,
                relationship = if (state == CorrelationState.MATCH) "browser_decision" else "none",
                rationale = rationale
            )
        }
        if (!usableFound) {
            statuses += DiagnosticSourceStatus(DiagnosticSource.BROWSER, CorrelationState.UNAVAILABLE, null, "Retained browser events lack usable host or timestamp data.")
            return
        }
        statuses += DiagnosticSourceStatus(
            source = DiagnosticSource.BROWSER,
            state = if (anyMatch) CorrelationState.MATCH else CorrelationState.NO_MATCH,
            eventId = null,
            reason = if (anyMatch) "At least one browser event matches." else "No browser event matches."
        )
    }

    private fun evaluateTls(
        primary: AdBlockDiagnosticEvent,
        primaryHost: String,
        tlsSniObservation: TlsSniObservation?,
        observations: MutableList<DiagnosticCorrelationObservation>,
        statuses: MutableList<DiagnosticSourceStatus>
    ) {
        if (tlsSniObservation == null) {
            statuses += DiagnosticSourceStatus(DiagnosticSource.TLS_SNI, CorrelationState.UNAVAILABLE, null, "No TLS/SNI observation was supplied.")
            return
        }
        val host = normalizeHost(tlsSniObservation.host.orEmpty())
        val timestamp = tlsSniObservation.timestampMs
        if (!hasUsableIdentity(host, timestamp)) {
            statuses += DiagnosticSourceStatus(DiagnosticSource.TLS_SNI, CorrelationState.UNAVAILABLE, null, "TLS/SNI observation lacks usable host or timestamp data.")
            return
        }
        val hostMatch = host == primaryHost
        val timeMatch = kotlin.math.abs(timestamp - primary.timestampMs) <= TLS_WINDOW_MS
        val state = if (hostMatch && timeMatch) CorrelationState.MATCH else CorrelationState.NO_MATCH
        val rationale = when {
            state == CorrelationState.MATCH -> "TLS/SNI host matches the primary host within 30 seconds."
            !hostMatch -> "TLS/SNI host does not match the primary host."
            else -> "TLS/SNI observation is outside the 30-second window."
        }
        statuses += DiagnosticSourceStatus(
            source = DiagnosticSource.TLS_SNI,
            state = state,
            eventId = null,
            reason = rationale
        )
        observations += DiagnosticCorrelationObservation(
            source = DiagnosticSource.TLS_SNI,
            eventId = null,
            timestampMs = timestamp,
            host = host,
            state = state,
            relationship = if (state == CorrelationState.MATCH) "tls_sni" else "none",
            rationale = rationale
        )
    }
}

/**
 * Caller-supplied TLS/SNI observation. No historical event is created by the engine.
 */
data class TlsSniObservation(
    val host: String?,
    val status: TlsSniInspectionStatus,
    val timestampMs: Long,
    val evidence: String = ""
)
