package com.aistudio.netgate.diagnostics

/**
 * D3 cross-source correlation for unified diagnostic evidence.
 *
 * Correlation is read-only. It never changes or fabricates an original event.
 */
enum class DiagnosticCorrelationKind {
    CONFIRMED,
    HEURISTIC
}

data class DiagnosticCorrelationRelationship(
    val fromSource: DiagnosticEvidenceSource,
    val fromEventId: Long,
    val toSource: DiagnosticEvidenceSource,
    val toEventId: Long,
    val kind: DiagnosticCorrelationKind,
    val rationale: String,
    val timestampMs: Long? = null
)

data class DiagnosticCorrelation(
    val primaryEvent: DiagnosticEvidenceEvent,
    val relatedEvents: List<DiagnosticEvidenceEvent> = emptyList(),
    val relationships: List<DiagnosticCorrelationRelationship> = emptyList(),
    val chronologicalEvents: List<DiagnosticEvidenceEvent> = emptyList(),
    val legacyCorrelation: com.aistudio.netgate.data.model.DiagnosticCorrelationResult? = null,
    val unavailableSources: List<DiagnosticEvidenceSource> = emptyList()
) {
    val isHeuristic: Boolean
        get() = relationships.any { it.kind == DiagnosticCorrelationKind.HEURISTIC }
}

typealias DiagnosticEventCorrelation = DiagnosticCorrelation
typealias DiagnosticEventCorrelationRelationship = DiagnosticCorrelationRelationship