package com.aistudio.netgate.diagnostics

import com.aistudio.netgate.service.AppAttribution
import com.aistudio.netgate.service.AppAttributionType
import java.util.Collections

/**
 * Frequency of one normalized domain in a snapshot.
 */
data class DiagnosticDomainFrequency private constructor(
    val domain: String,
    val eventCount: Int,
) {
    companion object {
        operator fun invoke(domain: String, eventCount: Int): DiagnosticDomainFrequency =
            DiagnosticDomainFrequency(domain = domain, eventCount = eventCount)
    }
}

/**
 * Deterministic intelligence for one source in a snapshot.
 */
data class DiagnosticSourceSummary private constructor(
    val source: DiagnosticEvidenceSource,
    val availability: DiagnosticEvidenceAvailability,
    val collectionSucceeded: Boolean,
    val eventCount: Int,
    val completenessCounts: Map<DiagnosticEvidenceCompleteness, Int>,
) {
    companion object {
        operator fun invoke(
            source: DiagnosticEvidenceSource,
            availability: DiagnosticEvidenceAvailability,
            collectionSucceeded: Boolean,
            eventCount: Int,
            completenessCounts: Map<DiagnosticEvidenceCompleteness, Int>
        ): DiagnosticSourceSummary =
            DiagnosticSourceSummary(
                source = source,
                availability = availability,
                collectionSucceeded = collectionSucceeded,
                eventCount = eventCount,
                completenessCounts = Collections.unmodifiableMap(LinkedHashMap(completenessCounts)),
            )
    }
}

/**
 * Deterministic, read-only intelligence derived from a [DiagnosticEvidenceSnapshot].
 *
 * This model contains counts, distributions, and supported patterns. It does not
 * change evidence, enforcement, policy, or configuration.
 */
data class DiagnosticEvidenceIntelligence private constructor(
    val snapshotCollectedAtMs: Long,
    val totalEventInstances: Int,
    val distinctDomainCount: Int,
    val validTimestampCount: Int,
    val invalidTimestampCount: Int,
    val earliestValidTimestampMs: Long?,
    val latestValidTimestampMs: Long?,
    val decisionCounts: Map<DiagnosticDecision, Int>,
    val sourceCounts: Map<DiagnosticEvidenceSource, Int>,
    val enforcementCounts: Map<DiagnosticEnforcementOutcome, Int>,
    val completenessCounts: Map<DiagnosticEvidenceCompleteness, Int>,
    val attributedEventCount: Int,
    val unknownAttributionEventCount: Int,
    val attributionTypeCounts: Map<AppAttributionType, Int>,
    val filterListCounts: Map<String, Int>,
    val unknownFilterListEventCount: Int,
    val provenanceSourceCounts: Map<String, Int>,
    val unknownProvenanceEventCount: Int,
    val domainFrequencies: List<DiagnosticDomainFrequency>,
    val sourceSummaries: List<DiagnosticSourceSummary>,
) {
    companion object {
        operator fun invoke(
            snapshotCollectedAtMs: Long,
            totalEventInstances: Int,
            distinctDomainCount: Int,
            validTimestampCount: Int,
            invalidTimestampCount: Int,
            earliestValidTimestampMs: Long?,
            latestValidTimestampMs: Long?,
            decisionCounts: Map<DiagnosticDecision, Int>,
            sourceCounts: Map<DiagnosticEvidenceSource, Int>,
            enforcementCounts: Map<DiagnosticEnforcementOutcome, Int>,
            completenessCounts: Map<DiagnosticEvidenceCompleteness, Int>,
            attributedEventCount: Int,
            unknownAttributionEventCount: Int,
            attributionTypeCounts: Map<AppAttributionType, Int>,
            filterListCounts: Map<String, Int>,
            unknownFilterListEventCount: Int,
            provenanceSourceCounts: Map<String, Int>,
            unknownProvenanceEventCount: Int,
            domainFrequencies: List<DiagnosticDomainFrequency>,
            sourceSummaries: List<DiagnosticSourceSummary>
        ): DiagnosticEvidenceIntelligence =
            DiagnosticEvidenceIntelligence(
                snapshotCollectedAtMs = snapshotCollectedAtMs,
                totalEventInstances = totalEventInstances,
                distinctDomainCount = distinctDomainCount,
                validTimestampCount = validTimestampCount,
                invalidTimestampCount = invalidTimestampCount,
                earliestValidTimestampMs = earliestValidTimestampMs,
                latestValidTimestampMs = latestValidTimestampMs,
                decisionCounts = Collections.unmodifiableMap(LinkedHashMap(decisionCounts)),
                sourceCounts = Collections.unmodifiableMap(LinkedHashMap(sourceCounts)),
                enforcementCounts = Collections.unmodifiableMap(LinkedHashMap(enforcementCounts)),
                completenessCounts = Collections.unmodifiableMap(LinkedHashMap(completenessCounts)),
                attributedEventCount = attributedEventCount,
                unknownAttributionEventCount = unknownAttributionEventCount,
                attributionTypeCounts = Collections.unmodifiableMap(LinkedHashMap(attributionTypeCounts)),
                filterListCounts = Collections.unmodifiableMap(LinkedHashMap(filterListCounts.toSortedMap())),
                unknownFilterListEventCount = unknownFilterListEventCount,
                provenanceSourceCounts = Collections.unmodifiableMap(LinkedHashMap(provenanceSourceCounts.toSortedMap())),
                unknownProvenanceEventCount = unknownProvenanceEventCount,
                domainFrequencies = Collections.unmodifiableList(domainFrequencies.toList()),
                sourceSummaries = Collections.unmodifiableList(sourceSummaries.toList()),
            )
    }
}

/**
 * Deterministic intelligence engine.
 *
 * The engine is stateless and read-only. It aggregates an existing snapshot and
 * does not collect, persist, transmit, recommend, or enforce anything.
 */
object DiagnosticEvidenceIntelligenceEngine {

    fun analyze(snapshot: DiagnosticEvidenceSnapshot): DiagnosticEvidenceIntelligence {
        val decisionCounts = LinkedHashMap<DiagnosticDecision, Int>()
        DiagnosticDecision.entries.forEach { decisionCounts[it] = 0 }

        val sourceCounts = LinkedHashMap<DiagnosticEvidenceSource, Int>()
        DiagnosticEvidenceSource.entries.forEach { sourceCounts[it] = 0 }

        val enforcementCounts = LinkedHashMap<DiagnosticEnforcementOutcome, Int>()
        DiagnosticEnforcementOutcome.entries.forEach { enforcementCounts[it] = 0 }

        val completenessCounts = LinkedHashMap<DiagnosticEvidenceCompleteness, Int>()
        DiagnosticEvidenceCompleteness.entries.forEach { completenessCounts[it] = 0 }

        val attributionTypeCounts = LinkedHashMap<AppAttributionType, Int>()
        AppAttributionType.entries.forEach { attributionTypeCounts[it] = 0 }

        val filterListCounts = LinkedHashMap<String, Int>()
        val provenanceSourceCounts = LinkedHashMap<String, Int>()

        val domainCounts = LinkedHashMap<String, Int>()

        var validTimestampCount = 0
        var invalidTimestampCount = 0
        var earliest: Long? = null
        var latest: Long? = null

        var attributedEventCount = 0
        var unknownAttributionEventCount = 0
        var unknownFilterListEventCount = 0
        var unknownProvenanceEventCount = 0

        snapshot.events.forEach { event ->
            decisionCounts[event.decision] = (decisionCounts[event.decision] ?: 0) + 1
            sourceCounts[event.source] = (sourceCounts[event.source] ?: 0) + 1
            enforcementCounts[event.enforcementOutcome] =
                (enforcementCounts[event.enforcementOutcome] ?: 0) + 1
            completenessCounts[event.completeness] =
                (completenessCounts[event.completeness] ?: 0) + 1

            val attribution = event.appAttribution
            if (isValidAttribution(attribution)) {
                attributedEventCount++
                val type = attribution!!.type
                attributionTypeCounts[type] = (attributionTypeCounts[type] ?: 0) + 1
            } else {
                unknownAttributionEventCount++
            }

            val filterList = event.ruleListIdentity?.trim().orEmpty()
            if (filterList.isNotBlank()) {
                filterListCounts[filterList] = (filterListCounts[filterList] ?: 0) + 1
            } else {
                unknownFilterListEventCount++
            }

            val provenance = event.provenance
            val provenanceSource = if (provenance?.source == com.aistudio.netgate.data.model.AdRuleSource.UNKNOWN) {
                ""
            } else {
                provenance?.source?.name?.trim().orEmpty()
            }
            if (provenanceSource.isNotBlank()) {
                provenanceSourceCounts[provenanceSource] =
                    (provenanceSourceCounts[provenanceSource] ?: 0) + 1
            } else {
                unknownProvenanceEventCount++
            }

            val normalizedDomain = normalizeDomain(event.domain)
            if (normalizedDomain.isNotBlank()) {
                domainCounts[normalizedDomain] = (domainCounts[normalizedDomain] ?: 0) + 1
            }

            if (event.timestampMs > 0L) {
                validTimestampCount++
                earliest = minOf(earliest ?: event.timestampMs, event.timestampMs)
                latest = maxOf(latest ?: event.timestampMs, event.timestampMs)
            } else {
                invalidTimestampCount++
            }
        }

        val domainFrequencies = domainCounts.map { (domain, count) ->
            DiagnosticDomainFrequency(domain = domain, eventCount = count)
        }.sortedWith(
            compareByDescending<DiagnosticDomainFrequency> { it.eventCount }
                .thenBy { it.domain }
        )

        val sourceSummaries = snapshot.sourceSnapshots.map { sourceSnapshot ->
            val sourceCompletenessCounts = LinkedHashMap<DiagnosticEvidenceCompleteness, Int>()
            DiagnosticEvidenceCompleteness.entries.forEach { sourceCompletenessCounts[it] = 0 }
            sourceSnapshot.events.forEach { event ->
                sourceCompletenessCounts[event.completeness] =
                    (sourceCompletenessCounts[event.completeness] ?: 0) + 1
            }
            DiagnosticSourceSummary(
                source = sourceSnapshot.source,
                availability = sourceSnapshot.availability,
                collectionSucceeded = sourceSnapshot.collectionSucceeded,
                eventCount = sourceSnapshot.events.size,
                completenessCounts = sourceCompletenessCounts
            )
        }

        return DiagnosticEvidenceIntelligence(
            snapshotCollectedAtMs = snapshot.collectedAtMs,
            totalEventInstances = snapshot.events.size,
            distinctDomainCount = domainCounts.size,
            validTimestampCount = validTimestampCount,
            invalidTimestampCount = invalidTimestampCount,
            earliestValidTimestampMs = earliest,
            latestValidTimestampMs = latest,
            decisionCounts = decisionCounts,
            sourceCounts = sourceCounts,
            enforcementCounts = enforcementCounts,
            completenessCounts = completenessCounts,
            attributedEventCount = attributedEventCount,
            unknownAttributionEventCount = unknownAttributionEventCount,
            attributionTypeCounts = attributionTypeCounts,
            filterListCounts = filterListCounts,
            unknownFilterListEventCount = unknownFilterListEventCount,
            provenanceSourceCounts = provenanceSourceCounts,
            unknownProvenanceEventCount = unknownProvenanceEventCount,
            domainFrequencies = domainFrequencies,
            sourceSummaries = sourceSummaries
        )
    }

    private fun normalizeDomain(value: String?): String =
        value.orEmpty()
            .trim()
            .trimEnd('.')
            .lowercase()

    private fun isValidAttribution(attribution: AppAttribution?): Boolean =
        attribution != null &&
            attribution.resolved &&
            (
                !attribution.primaryPackage.isNullOrBlank() ||
                    attribution.packages.any { it.isNotBlank() }
                )
}