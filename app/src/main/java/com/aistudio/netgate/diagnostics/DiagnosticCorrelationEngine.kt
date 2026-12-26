package com.aistudio.netgate.diagnostics

import com.aistudio.netgate.service.DiagnosticCorrelationEngine as LegacyDiagnosticCorrelationEngine
import com.aistudio.netgate.service.AdBlockDiagnosticsHub
import com.aistudio.netgate.service.TlsSniObservation
import com.aistudio.netgate.service.TlsSniInspectionStatus

object DiagnosticCorrelationEngine {
    const val DEFAULT_WINDOW_MS = 30_000L

    fun correlate(
        primary: DiagnosticEvidenceEvent,
        candidates: List<DiagnosticEvidenceEvent> = DiagnosticSourceAdapters.all().flatMap { it.collect() },
        windowMs: Long = DEFAULT_WINDOW_MS
    ): DiagnosticCorrelation {
        val related = mutableListOf<DiagnosticEvidenceEvent>()
        val relationships = mutableListOf<DiagnosticCorrelationRelationship>()

        val primaryDomain = normalizeDomain(primary.domain)
        val primaryTimestamp = primary.timestampMs
        val seen = mutableSetOf<Pair<DiagnosticEvidenceSource, Long>>()

        // Incomplete identity or time evidence cannot support any relationship.
        if (primaryDomain.isBlank() || primaryTimestamp <= 0L) {
            return DiagnosticCorrelation(
                primaryEvent = primary,
                relatedEvents = emptyList(),
                relationships = emptyList(),
                chronologicalEvents = listOf(primary),
                legacyCorrelation = legacyCorrelationFor(primary),
                unavailableSources = DiagnosticEvidenceSource.entries.filter { source ->
                    source != primary.source
                }
            )
        }

        candidates.forEach { candidate ->
            if (candidate.source == primary.source && candidate.id == primary.id) return@forEach
            if (!seen.add(candidate.source to candidate.id)) return@forEach
            val candidateDomain = normalizeDomain(candidate.domain)
            val candidateTimestamp = candidate.timestampMs
            if (candidateDomain.isBlank() || candidateTimestamp <= 0L) return@forEach
            if (candidateDomain != primaryDomain) return@forEach
            val timeDistance = safeDistance(primaryTimestamp, candidateTimestamp)
            if (timeDistance > windowMs) return@forEach

            // Domain and time proximity are observational evidence only.
            // They do not prove causation, even with an exact timestamp match.
            val kind = DiagnosticCorrelationKind.HEURISTIC
            related += candidate
            relationships += DiagnosticCorrelationRelationship(
                fromSource = primary.source,
                fromEventId = primary.id,
                toSource = candidate.source,
                toEventId = candidate.id,
                kind = kind,
                rationale = "Same normalized domain within ${windowMs} ms; observational only.",
                timestampMs = candidateTimestamp
            )
        }

        val chronological = (listOf(primary) + related)
            .distinctBy { it.source to it.id }
            .sortedWith(compareBy<DiagnosticEvidenceEvent> { it.timestampMs }.thenBy { it.source.ordinal }.thenBy { it.id })

        val legacy = legacyCorrelationFor(primary)

        val unavailableSources = DiagnosticEvidenceSource.entries.filter { source ->
            candidates.none { it.source == source } && source != primary.source
        }

        return DiagnosticCorrelation(
            primaryEvent = primary,
            relatedEvents = related.distinctBy { it.source to it.id },
            relationships = relationships,
            chronologicalEvents = chronological,
            legacyCorrelation = legacy,
            unavailableSources = unavailableSources
        )
    }

    fun correlateAll(
        events: List<DiagnosticEvidenceEvent> = DiagnosticSourceAdapters.all().flatMap { it.collect() },
        windowMs: Long = DEFAULT_WINDOW_MS
    ): List<DiagnosticCorrelation> =
        events.distinctBy { it.source to it.id }.map { correlate(it, events, windowMs) }

    private fun normalizeDomain(value: String?): String =
        value.orEmpty()
            .trim()
            .trimEnd('.')
            .lowercase()

    private fun safeDistance(first: Long, second: Long): Long =
        if (first >= second) first - second else second - first

    private fun legacyCorrelationFor(primary: DiagnosticEvidenceEvent): com.aistudio.netgate.data.model.DiagnosticCorrelationResult? {
        if (primary.source != DiagnosticEvidenceSource.ADBLOCK && primary.source != DiagnosticEvidenceSource.SNI) return null
        val original = AdBlockDiagnosticsHub.snapshot().firstOrNull { it.id == primary.id } ?: return null
        return try {
            val tls = original.tlsSniStatus?.let { status ->
                TlsSniObservation(host = primary.domain, status = status, timestampMs = primary.timestampMs)
            }
            LegacyDiagnosticCorrelationEngine.correlate(original, tlsSniObservation = tls)
        } catch (_: Exception) {
            null
        }
    }
}

typealias DiagnosticEventCorrelator = DiagnosticCorrelationEngine