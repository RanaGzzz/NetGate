package com.aistudio.netgate.diagnostics

enum class DiagnosticTimelineStage {
    OBSERVED_EVENT,
    POLICY_EVALUATION,
    DECISION,
    ENFORCEMENT_ATTEMPT,
    ENFORCEMENT_RESULT
}

data class DiagnosticTimelineStep(
    val stage: DiagnosticTimelineStage,
    val available: Boolean,
    val detail: String
)

data class DiagnosticDecisionTimeline(
    val event: DiagnosticEvidenceEvent,
    val steps: List<DiagnosticTimelineStep>
) {
    val availableStages: List<DiagnosticTimelineStage>
        get() = steps.filter { it.available }.map { it.stage }
}

object DiagnosticDecisionTimelineBuilder {
    fun build(
        event: DiagnosticEvidenceEvent,
        privacy: DiagnosticPresentationPrivacy = DiagnosticPresentationPrivacy.DEFAULT
    ): DiagnosticDecisionTimeline {
        val steps = mutableListOf<DiagnosticTimelineStep>()

        steps += DiagnosticTimelineStep(
            stage = DiagnosticTimelineStage.OBSERVED_EVENT,
            available = true,
            detail = "Observed ${event.source.name} event ${event.id} at ${event.timestampMs}."
        )

        val hasPolicyEvaluation = !event.decisionSource.isNullOrBlank() ||
            !event.matchedRule.isNullOrBlank() ||
            !event.precedence.isNullOrBlank() ||
            !event.exception.isNullOrBlank() ||
            event.exceptions.isNotEmpty() ||
            event.provenance != null
        if (hasPolicyEvaluation) {
            steps += DiagnosticTimelineStep(
                stage = DiagnosticTimelineStage.POLICY_EVALUATION,
                available = true,
                detail = if (privacy == DiagnosticPresentationPrivacy.DETAILED) {
                "Evaluated by ${event.decisionSource ?: "unknown"}; matched rule ${event.matchedRule ?: "none"}."
            } else {
                "Evaluated by ${event.decisionSource ?: "unknown"}; matched rule ${DiagnosticPresentationRedactor.matchedRule(event.matchedRule, privacy)}."
            }
            )
        }

        val hasDecision = event.decision != DiagnosticDecision.UNKNOWN &&
            event.decision != DiagnosticDecision.UNAVAILABLE
        if (hasDecision) {
            steps += DiagnosticTimelineStep(
                stage = DiagnosticTimelineStage.DECISION,
                available = true,
                detail = "Decision: ${event.decision}."
            )
        }

        val hasAttempt = event.enforcementOutcome == DiagnosticEnforcementOutcome.ENFORCEMENT_ATTEMPTED ||
            event.enforcementOutcome == DiagnosticEnforcementOutcome.ENFORCEMENT_CONFIRMED
        if (hasAttempt) {
            steps += DiagnosticTimelineStep(
                stage = DiagnosticTimelineStage.ENFORCEMENT_ATTEMPT,
                available = true,
                detail = "Enforcement attempted: ${event.enforcementOutcome}."
            )
        }

        val hasResult = event.enforcementOutcome == DiagnosticEnforcementOutcome.ENFORCEMENT_ATTEMPTED ||
            event.enforcementOutcome == DiagnosticEnforcementOutcome.ENFORCEMENT_CONFIRMED
        if (hasResult) {
            steps += DiagnosticTimelineStep(
                stage = DiagnosticTimelineStage.ENFORCEMENT_RESULT,
                available = true,
                detail = if (event.enforcementOutcome == DiagnosticEnforcementOutcome.ENFORCEMENT_CONFIRMED) {
                    "Enforcement confirmed."
                } else {
                    "Enforcement not confirmed."
                }
            )
        }

        return DiagnosticDecisionTimeline(event = event, steps = steps)
    }
}

typealias DiagnosticTimeline = DiagnosticDecisionTimeline
typealias DiagnosticTimelineStepAlias = DiagnosticTimelineStep