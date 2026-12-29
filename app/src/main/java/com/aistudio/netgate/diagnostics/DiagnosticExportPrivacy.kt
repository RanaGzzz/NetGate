package com.aistudio.netgate.diagnostics

import java.util.IdentityHashMap

/**
 * D4.1 privacy profiles for future diagnostic exports.
 *
 * The default profile redacts identifying values. The detailed profile
 * requires explicit user selection and still forbids unsafe fields.
 */
enum class DiagnosticExportPrivacyProfile {
    DEFAULT,
    DETAILED
}

/**
 * Classification of one export field.
 */
enum class DiagnosticExportFieldClassification {
    ALLOWED,
    REDACTED,
    UNAVAILABLE,
    FORBIDDEN
}

/**
 * Explicit representation of an export field value.
 */
data class DiagnosticExportValue<T>(
    val classification: DiagnosticExportFieldClassification,
    val value: T? = null
) {
    companion object {
        fun <T> allowed(value: T): DiagnosticExportValue<T> =
            DiagnosticExportValue(DiagnosticExportFieldClassification.ALLOWED, value)

        fun <T> redacted(): DiagnosticExportValue<T> =
            DiagnosticExportValue(DiagnosticExportFieldClassification.REDACTED, null)

        fun <T> unavailable(): DiagnosticExportValue<T> =
            DiagnosticExportValue(DiagnosticExportFieldClassification.UNAVAILABLE, null)

        fun <T> forbidden(): DiagnosticExportValue<T> =
            DiagnosticExportValue(DiagnosticExportFieldClassification.FORBIDDEN, null)
    }
}

/**
 * Strictly allowlisted structured exception entry. Kind and matched domain keep
 * separate privacy classifications and order is preserved by the containing list.
 */
data class DiagnosticExportException(
    val kind: DiagnosticExportValue<String>,
    val matchedRuleDomain: DiagnosticExportValue<String>
)

/**
 * Strictly allowlisted export event. It cannot carry arbitrary source fields.
 */
data class DiagnosticExportEvent(
    val exportEventId: String,
    val timestampMs: Long,
    val timestampClassification: DiagnosticExportFieldClassification,
    val source: DiagnosticEvidenceSource,
    val decision: DiagnosticDecision,
    val completeness: DiagnosticEvidenceCompleteness,
    val enforcementOutcome: DiagnosticEnforcementOutcome,
    val decisionSource: DiagnosticExportValue<String>,
    val domain: DiagnosticExportValue<String>,
    val matchedRule: DiagnosticExportValue<String>,
    val ruleSupplier: DiagnosticExportValue<String>,
    val exception: DiagnosticExportValue<String>,
    val precedence: DiagnosticExportValue<String>,
    val attributedApp: DiagnosticExportValue<String>,
    val provenanceSource: DiagnosticExportValue<String>,
    val provenanceDetail: DiagnosticExportValue<String>,
    val sourceDetails: Map<String, DiagnosticExportValue<String>>,
    val exceptions: List<DiagnosticExportException> = emptyList()
)

data class DiagnosticExportCorrelationRelationship(
    val fromExportEventId: String,
    val toExportEventId: String,
    val kind: DiagnosticCorrelationKind,
    val rationale: DiagnosticExportValue<String>,
    val timestampMs: Long?
)

data class DiagnosticExportCorrelation(
    val primaryExportEventId: String,
    val relatedExportEventIds: List<String>,
    val relationships: List<DiagnosticExportCorrelationRelationship>,
    val chronologicalExportEventIds: List<String>,
    val unavailableSources: List<DiagnosticEvidenceSource>
)

data class DiagnosticExportTimelineStep(
    val stage: DiagnosticTimelineStage,
    val available: Boolean,
    val detail: DiagnosticExportValue<String>
)

data class DiagnosticExportTimeline(
    val exportEventId: String,
    val steps: List<DiagnosticExportTimelineStep>
)

data class DiagnosticExportBatch(
    val profile: DiagnosticExportPrivacyProfile,
    val events: List<DiagnosticExportEvent>,
    val correlations: List<DiagnosticExportCorrelation>,
    val timelines: List<DiagnosticExportTimeline>,
    val idMap: Map<Pair<DiagnosticEvidenceSource, Long>, String>
)

object DiagnosticExportRedactor {
    private val allowedSourceDetailKeys = setOf("tlsSniStatus")

    fun bucketTimestamp(
        profile: DiagnosticExportPrivacyProfile,
        timestampMs: Long
    ): Long {
        if (timestampMs <= 0L) return 0L
        return if (profile == DiagnosticExportPrivacyProfile.DEFAULT) {
            (timestampMs / 60_000L) * 60_000L
        } else {
            timestampMs
        }
    }

    fun timestampClassification(timestampMs: Long): DiagnosticExportFieldClassification =
        if (timestampMs > 0L) DiagnosticExportFieldClassification.ALLOWED
        else DiagnosticExportFieldClassification.UNAVAILABLE

    fun redactText(
        profile: DiagnosticExportPrivacyProfile,
        value: String?
    ): DiagnosticExportValue<String> {
        if (value.isNullOrBlank()) return DiagnosticExportValue.unavailable()
        return if (profile == DiagnosticExportPrivacyProfile.DETAILED) {
            DiagnosticExportValue.allowed(value)
        } else {
            DiagnosticExportValue.redacted()
        }
    }

    fun redactEvent(
        event: DiagnosticEvidenceEvent,
        profile: DiagnosticExportPrivacyProfile,
        exportEventId: String
    ): DiagnosticExportEvent {
        val detailed = profile == DiagnosticExportPrivacyProfile.DETAILED
        return DiagnosticExportEvent(
            exportEventId = exportEventId,
            timestampMs = bucketTimestamp(profile, event.timestampMs),
            timestampClassification = timestampClassification(event.timestampMs),
            source = event.source,
            decision = event.decision,
            completeness = event.completeness,
            enforcementOutcome = event.enforcementOutcome,
            decisionSource = DiagnosticExportValue.allowed(event.decisionSource ?: "unknown"),
            domain = redactText(profile, event.domain),
            matchedRule = redactText(profile, event.matchedRule),
            ruleSupplier = redactText(profile, event.ruleListIdentity),
            exception = redactText(profile, event.exception),
            precedence = if (event.precedence.isNullOrBlank()) {
                DiagnosticExportValue.unavailable()
            } else {
                DiagnosticExportValue.allowed(event.precedence)
            },
            attributedApp = redactText(profile, event.appAttribution?.primaryPackage),
            provenanceSource = if (event.provenance == null) {
                DiagnosticExportValue.unavailable()
            } else {
                DiagnosticExportValue.allowed(event.provenance.source.name)
            },
            provenanceDetail = run {
                val title = event.provenance?.sourceListTitle
                if (title.isNullOrBlank()) DiagnosticExportValue.unavailable()
                else redactText(profile, title)
            },
            sourceDetails = event.sourceDetails
                .filterKeys { it in allowedSourceDetailKeys }
                .mapValues { (_, value) -> DiagnosticExportValue.allowed(value) },
            exceptions = event.exceptions.map { exception ->
                DiagnosticExportException(
                    kind = redactText(profile, exception.kind.name),
                    matchedRuleDomain = redactText(profile, exception.matchedRuleDomain)
                )
            }
        )
    }

    fun redactEvents(
        events: List<DiagnosticEvidenceEvent>,
        profile: DiagnosticExportPrivacyProfile
    ): List<DiagnosticExportEvent> {
        val idMap = mutableMapOf<Pair<DiagnosticEvidenceSource, Long>, String>()
        return events.mapIndexed { index, event ->
            val exportId = "e${index + 1}"
            idMap[event.source to event.id] = exportId
            redactEvent(event, profile, exportId)
        }
    }

    fun redactCorrelation(
        correlation: DiagnosticCorrelation,
        profile: DiagnosticExportPrivacyProfile,
        idMap: Map<*, String>
    ): DiagnosticExportCorrelation {
        fun lookup(event: DiagnosticEvidenceEvent): String? =
            idMap[event] ?: idMap[event.source to event.id]

        fun lookupRelationship(source: DiagnosticEvidenceSource, eventId: Long): String? =
            idMap.entries
                .sortedBy { it.value }
                .firstOrNull { (key, _) ->
                    when (key) {
                        is DiagnosticEvidenceEvent -> key.source == source && key.id == eventId
                        is Pair<*, *> -> key.first == source && key.second == eventId
                        else -> false
                    }
                }?.value

        val primaryId = lookup(correlation.primaryEvent) ?: "e?"
        val relatedIds = correlation.relatedEvents.mapNotNull(::lookup)
        val chronologicalIds = correlation.chronologicalEvents.mapNotNull(::lookup)
        return DiagnosticExportCorrelation(
            primaryExportEventId = primaryId,
            relatedExportEventIds = relatedIds,
            relationships = correlation.relationships.map { relationship ->
                DiagnosticExportCorrelationRelationship(
                    fromExportEventId = lookupRelationship(relationship.fromSource, relationship.fromEventId) ?: "e?",
                    toExportEventId = lookupRelationship(relationship.toSource, relationship.toEventId) ?: "e?",
                    kind = relationship.kind,
                    rationale = redactText(profile, relationship.rationale),
                    timestampMs = if (relationship.timestampMs != null && relationship.timestampMs > 0L) {
                        bucketTimestamp(profile, relationship.timestampMs)
                    } else {
                        null
                    }
                )
            },
            chronologicalExportEventIds = chronologicalIds,
            unavailableSources = correlation.unavailableSources
        )
    }

    fun redactTimeline(
        timeline: DiagnosticDecisionTimeline,
        profile: DiagnosticExportPrivacyProfile,
        idMap: Map<*, String>
    ): DiagnosticExportTimeline {
        fun lookup(event: DiagnosticEvidenceEvent): String? =
            idMap[event] ?: idMap[event.source to event.id]
        val exportId = lookup(timeline.event) ?: "e?"
        return DiagnosticExportTimeline(
            exportEventId = exportId,
            steps = timeline.steps.map { step ->
                DiagnosticExportTimelineStep(
                    stage = step.stage,
                    available = step.available,
                    detail = redactText(profile, step.detail)
                )
            }
        )
    }

    fun redactBatch(
        events: List<DiagnosticEvidenceEvent>,
        correlations: List<DiagnosticCorrelation>,
        timelines: List<DiagnosticDecisionTimeline>,
        profile: DiagnosticExportPrivacyProfile
    ): DiagnosticExportBatch {
        val exportedEvents = redactEvents(events, profile)
        val identityIdMap = IdentityHashMap<DiagnosticEvidenceEvent, String>().apply {
            events.forEachIndexed { index, event ->
                this[event] = "e${index + 1}"
            }
        }
        val idMap = events.mapIndexed { index, event ->
            (event.source to event.id) to "e${index + 1}"
        }.toMap()
        return DiagnosticExportBatch(
            profile = profile,
            events = exportedEvents,
            correlations = correlations.map { redactCorrelation(it, profile, identityIdMap) },
            timelines = timelines.map { redactTimeline(it, profile, identityIdMap) },
            idMap = idMap
        )
    }
}