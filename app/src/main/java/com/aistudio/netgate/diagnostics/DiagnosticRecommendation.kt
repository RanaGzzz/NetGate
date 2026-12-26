package com.aistudio.netgate.diagnostics

import java.util.Collections

/**
 * Evidence classification for one deterministic recommendation.
 *
 * An insufficient-evidence statement is different from a suggestion that asks
 * the user to review or verify a setting.
 */
enum class DiagnosticRecommendationKind {
    CONFIRMED_OBSERVATION,
    EVIDENCE_BACKED_INTERPRETATION,
    USER_VERIFICATION_SUGGESTION,
    INSUFFICIENT_EVIDENCE
}

enum class DiagnosticRecommendationCategory {
    SOURCE_HEALTH,
    EVIDENCE_QUALITY,
    ENFORCEMENT_VERIFICATION,
    COVERAGE,
    ATTRIBUTION_QUALITY
}

enum class DiagnosticRecommendationId {
    SOURCE_COLLECTION_FAILED,
    INCOMPLETE_STRUCTURED_EVIDENCE,
    ENFORCEMENT_OUTCOMES_NOT_CONFIRMED,
    INSUFFICIENT_STRUCTURED_EVIDENCE,
    UNKNOWN_ATTRIBUTION_OR_RULE_INFORMATION
}

/**
 * Typed reason why a report contains no recommendations.
 *
 * A report with a non-null reason is withheld because its inputs could not be
 * trusted. This is different from a genuinely empty report.
 */
enum class DiagnosticRecommendationWithholdingReason {
    INVALID_COLLECTION_TIMESTAMP,
    INCONSISTENT_COUNTERS
}

/**
 * Aggregate evidence supporting one recommendation.
 *
 * The description is fixed safe text. Raw event identities and raw
 * [DiagnosticEvidenceEvent.sourceDetails] values are never stored here.
 */
data class DiagnosticRecommendationEvidence private constructor(
    val source: DiagnosticEvidenceSource?,
    val observedCount: Int,
    val denominatorCount: Int?,
    val description: String
) {
    companion object {
        operator fun invoke(
            source: DiagnosticEvidenceSource?,
            observedCount: Int,
            denominatorCount: Int?,
            description: String
        ): DiagnosticRecommendationEvidence {
            require(observedCount >= 0) { "observedCount must not be negative" }
            require(denominatorCount == null || denominatorCount >= 0) {
                "denominatorCount must not be negative"
            }
            return DiagnosticRecommendationEvidence(
                source = source,
                observedCount = observedCount,
                denominatorCount = denominatorCount,
                description = description
            )
        }
    }
}

/**
 * Read-only, privacy-safe recommendation for one stable condition.
 *
 * This model never changes policy, settings, or enforcement.
 */
data class DiagnosticRecommendation private constructor(
    val id: DiagnosticRecommendationId,
    val category: DiagnosticRecommendationCategory,
    val kind: DiagnosticRecommendationKind,
    val title: String,
    val explanation: String,
    val supportingEvidence: List<DiagnosticRecommendationEvidence>,
    val limitations: List<String>,
    val requiresUserVerification: Boolean,
    val actionable: Boolean
) {
    companion object {
        operator fun invoke(
            id: DiagnosticRecommendationId,
            category: DiagnosticRecommendationCategory,
            kind: DiagnosticRecommendationKind,
            title: String,
            explanation: String,
            supportingEvidence: List<DiagnosticRecommendationEvidence>,
            limitations: List<String>,
            requiresUserVerification: Boolean
        ): DiagnosticRecommendation =
            DiagnosticRecommendation(
                id = id,
                category = category,
                kind = kind,
                title = title,
                explanation = explanation,
                supportingEvidence = Collections.unmodifiableList(
                    ArrayList(supportingEvidence)
                ),
                limitations = Collections.unmodifiableList(ArrayList(limitations)),
                requiresUserVerification = requiresUserVerification,
                actionable = false
            )
    }
}

/**
 * Deterministic report derived from one evidence snapshot.
 */
data class DiagnosticRecommendationReport private constructor(
    val snapshotCollectedAtMs: Long,
    val recommendations: List<DiagnosticRecommendation>,
    val limitations: List<String>,
    val withholdingReason: DiagnosticRecommendationWithholdingReason?
) {
    val isWithheld: Boolean
        get() = withholdingReason != null

    companion object {
        operator fun invoke(
            snapshotCollectedAtMs: Long,
            recommendations: List<DiagnosticRecommendation>,
            limitations: List<String>,
            withholdingReason: DiagnosticRecommendationWithholdingReason? = null
        ): DiagnosticRecommendationReport =
            DiagnosticRecommendationReport(
                snapshotCollectedAtMs = snapshotCollectedAtMs,
                recommendations = Collections.unmodifiableList(ArrayList(recommendations)),
                limitations = Collections.unmodifiableList(ArrayList(limitations)),
                withholdingReason = withholdingReason
            )
    }
}
