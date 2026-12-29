package com.aistudio.netgate

import com.aistudio.netgate.data.model.AdBlockDiagnosticDecision
import com.aistudio.netgate.data.model.AdBlockProvenance
import com.aistudio.netgate.data.model.AdRuleSource
import com.aistudio.netgate.data.model.BrowserDiagnosticEvent
import com.aistudio.netgate.data.model.BrowserDiagnosticEventType
import com.aistudio.netgate.data.model.AdBlockDiagnosticEvent
import com.aistudio.netgate.data.model.AdBlockDiagnosticOrigin
import com.aistudio.netgate.service.dns.CnameObservation
import com.aistudio.netgate.service.dns.CnameObservationStatus
import com.aistudio.netgate.data.model.DiagnosticCompleteness
import com.aistudio.netgate.data.model.DiagnosticEvidenceCategory
import com.aistudio.netgate.data.model.DiagnosticEvidenceClassifier
import com.aistudio.netgate.data.model.StreamingClassification
import com.aistudio.netgate.data.model.StreamingDiagnosticEvent
import com.aistudio.netgate.data.model.StreamingEvidenceSource
import com.aistudio.netgate.service.TlsSniInspectionStatus
import com.aistudio.netgate.service.policy.AdultContentFilterDiagnosticEvent
import com.aistudio.netgate.service.policy.AdultFilterDiagnosticState
import com.aistudio.netgate.service.policy.FamilyRewriteDiagnosticEvent
import com.aistudio.netgate.service.policy.FamilyRewriteDiagnosticState
import org.junit.Assert.assertEquals
import org.junit.Test

class DiagnosticEvidenceClassificationTest {

    @Test
    fun adBlockCompleteness_completePartialUnknown() {
        val complete = DiagnosticCompleteness.classify(
            decision = AdBlockDiagnosticDecision.BLOCKED,
            blockReason = com.aistudio.netgate.data.model.AdBlockReason.ADS,
            provenance = AdBlockProvenance(source = AdRuleSource.FILTER_LIST, matchedRuleDomain = "ads.example"),
            filterListName = "list"
        )
        assertEquals(DiagnosticCompleteness.COMPLETE, complete)

        val partial = DiagnosticCompleteness.classify(
            decision = AdBlockDiagnosticDecision.BLOCKED,
            blockReason = com.aistudio.netgate.data.model.AdBlockReason.ADS,
            provenance = AdBlockProvenance(source = AdRuleSource.FILTER_LIST),
            filterListName = ""
        )
        assertEquals(DiagnosticCompleteness.PARTIAL, partial)

        val unknown = DiagnosticCompleteness.classify(
            decision = AdBlockDiagnosticDecision.BLOCKED,
            blockReason = com.aistudio.netgate.data.model.AdBlockReason.NONE,
            provenance = AdBlockProvenance(source = AdRuleSource.UNKNOWN),
            filterListName = ""
        )
        assertEquals(DiagnosticCompleteness.UNKNOWN, unknown)
    }

    @Test
    fun evidenceCategoriesAcrossSources() {
        assertEquals(
            DiagnosticEvidenceCategory.OBSERVED_BEHAVIOR,
            DiagnosticEvidenceClassifier.categoryFor(
                com.aistudio.netgate.data.model.AdBlockDiagnosticEvent(
                    id = 1L,
                    timestampMs = 1L,
                    origin = com.aistudio.netgate.data.model.AdBlockDiagnosticOrigin.DNS,
                    domain = "example.com",
                    decision = AdBlockDiagnosticDecision.BLOCKED
                )
            )
        )

        assertEquals(
            DiagnosticEvidenceCategory.CONFIRMED_ENFORCEMENT,
            DiagnosticEvidenceClassifier.categoryFor(
                com.aistudio.netgate.data.model.AdBlockDiagnosticEvent(
                    id = 2L,
                    timestampMs = 2L,
                    origin = com.aistudio.netgate.data.model.AdBlockDiagnosticOrigin.DNS,
                    domain = "example.com",
                    decision = AdBlockDiagnosticDecision.BLOCKED,
                    enforcementOutcome = com.aistudio.netgate.data.model.EnforcementOutcome.WRITE_ACCEPTED
                )
            )
        )

        assertEquals(
            DiagnosticEvidenceCategory.CONFIRMED_ENFORCEMENT,
            DiagnosticEvidenceClassifier.categoryFor(
                FamilyRewriteDiagnosticEvent(state = FamilyRewriteDiagnosticState.REWRITE_CONFIRMED, reason = "r")
            )
        )
        assertEquals(
            DiagnosticEvidenceCategory.UNSUPPORTED_PATH,
            DiagnosticEvidenceClassifier.categoryFor(
                FamilyRewriteDiagnosticEvent(state = FamilyRewriteDiagnosticState.PROVIDER_UNSUPPORTED, reason = "r")
            )
        )

        assertEquals(
            DiagnosticEvidenceCategory.CONFIRMED_ENFORCEMENT,
            DiagnosticEvidenceClassifier.categoryFor(
                AdultContentFilterDiagnosticEvent(state = AdultFilterDiagnosticState.BLOCK_ENFORCED, reason = "r")
            )
        )
        assertEquals(
            DiagnosticEvidenceCategory.UNKNOWN_UNAVAILABLE,
            DiagnosticEvidenceClassifier.categoryFor(
                AdultContentFilterDiagnosticEvent(state = AdultFilterDiagnosticState.MATCHER_UNAVAILABLE, reason = "r")
            )
        )

        assertEquals(
            DiagnosticEvidenceCategory.INFERRED_CANDIDATE,
            DiagnosticEvidenceClassifier.categoryFor(
                StreamingDiagnosticEvent(
                    id = 1L,
                    timestampMs = 1L,
                    classification = StreamingClassification.STREAMING_CANDIDATE,
                    evidenceSource = StreamingEvidenceSource.DNS
                )
            )
        )
        assertEquals(
            DiagnosticEvidenceCategory.UNKNOWN_UNAVAILABLE,
            DiagnosticEvidenceClassifier.categoryFor(
                StreamingDiagnosticEvent(
                    id = 1L,
                    timestampMs = 1L,
                    classification = StreamingClassification.UNKNOWN,
                    evidenceSource = StreamingEvidenceSource.DNS
                )
            )
        )

        assertEquals(
            DiagnosticEvidenceCategory.CONFIRMED_ENFORCEMENT,
            DiagnosticEvidenceClassifier.categoryFor(
                BrowserDiagnosticEvent(
                    id = 1L,
                    timestampMs = 1L,
                    type = BrowserDiagnosticEventType.BLOCKED
                )
            )
        )
        assertEquals(
            DiagnosticEvidenceCategory.UNSUPPORTED_PATH,
            DiagnosticEvidenceClassifier.categoryFor(
                BrowserDiagnosticEvent(
                    id = 1L,
                    timestampMs = 1L,
                    type = BrowserDiagnosticEventType.UNSUPPORTED
                )
            )
        )

        assertEquals(
            DiagnosticEvidenceCategory.OBSERVED_BEHAVIOR,
            DiagnosticEvidenceClassifier.categoryFor(
                CnameObservation(status = CnameObservationStatus.OBSERVED, queriedHost = "example.com")
            )
        )
        assertEquals(
            DiagnosticEvidenceCategory.UNKNOWN_UNAVAILABLE,
            DiagnosticEvidenceClassifier.categoryFor(
                CnameObservation(status = CnameObservationStatus.UNAVAILABLE, queriedHost = "example.com")
            )
        )

        assertEquals(
            DiagnosticEvidenceCategory.CONFIRMED_ENFORCEMENT,
            DiagnosticEvidenceClassifier.categoryFor(TlsSniInspectionStatus.BLOCKED)
        )
        assertEquals(
            DiagnosticEvidenceCategory.UNSUPPORTED_PATH,
            DiagnosticEvidenceClassifier.categoryFor(TlsSniInspectionStatus.UNSUPPORTED)
        )
        assertEquals(
            DiagnosticEvidenceCategory.UNKNOWN_UNAVAILABLE,
            DiagnosticEvidenceClassifier.categoryFor(TlsSniInspectionStatus.INCOMPLETE)
        )
    }

    @Test
    fun adBlockDecisionAndCnameCombinations() {
        val blockedNoCname = AdBlockDiagnosticEvent(
            id = 1L, timestampMs = 1L, origin = AdBlockDiagnosticOrigin.DNS,
            domain = "ads.example", decision = AdBlockDiagnosticDecision.BLOCKED,
            cnameObservation = CnameObservation.none("ads.example")
        )
        assertEquals(DiagnosticEvidenceCategory.OBSERVED_BEHAVIOR,
            DiagnosticEvidenceClassifier.categoryFor(blockedNoCname))

        val blockedWithCname = AdBlockDiagnosticEvent(
            id = 2L, timestampMs = 2L, origin = AdBlockDiagnosticOrigin.DNS,
            domain = "ads.example", decision = AdBlockDiagnosticDecision.BLOCKED,
            cnameObservation = CnameObservation(status = CnameObservationStatus.OBSERVED, queriedHost = "ads.example")
        )
        assertEquals(DiagnosticEvidenceCategory.OBSERVED_BEHAVIOR,
            DiagnosticEvidenceClassifier.categoryFor(blockedWithCname))

        val confirmedBlocked = AdBlockDiagnosticEvent(
            id = 5L, timestampMs = 5L, origin = AdBlockDiagnosticOrigin.DNS,
            domain = "ads.example", decision = AdBlockDiagnosticDecision.BLOCKED,
            cnameObservation = CnameObservation.none("ads.example"),
            enforcementOutcome = com.aistudio.netgate.data.model.EnforcementOutcome.WRITE_ACCEPTED
        )
        assertEquals(DiagnosticEvidenceCategory.CONFIRMED_ENFORCEMENT,
            DiagnosticEvidenceClassifier.categoryFor(confirmedBlocked))

        val allowedNoCname = AdBlockDiagnosticEvent(
            id = 3L, timestampMs = 3L, origin = AdBlockDiagnosticOrigin.DNS,
            domain = "example.com", decision = AdBlockDiagnosticDecision.ALLOWED,
            cnameObservation = CnameObservation.none("example.com")
        )
        assertEquals(DiagnosticEvidenceCategory.UNKNOWN_UNAVAILABLE,
            DiagnosticEvidenceClassifier.categoryFor(allowedNoCname))

        val allowedWithCname = AdBlockDiagnosticEvent(
            id = 4L, timestampMs = 4L, origin = AdBlockDiagnosticOrigin.DNS,
            domain = "example.com", decision = AdBlockDiagnosticDecision.ALLOWED,
            cnameObservation = CnameObservation(status = CnameObservationStatus.OBSERVED, queriedHost = "example.com")
        )
        assertEquals(DiagnosticEvidenceCategory.INFERRED_CANDIDATE,
            DiagnosticEvidenceClassifier.categoryFor(allowedWithCname))

        val rewritten = AdBlockDiagnosticEvent(
            id = 5L, timestampMs = 5L, origin = AdBlockDiagnosticOrigin.DNS,
            domain = "example.com", decision = AdBlockDiagnosticDecision.REWRITTEN
        )
        assertEquals(DiagnosticEvidenceCategory.OBSERVED_BEHAVIOR,
            DiagnosticEvidenceClassifier.categoryFor(rewritten))

        val passthrough = AdBlockDiagnosticEvent(
            id = 6L, timestampMs = 6L, origin = AdBlockDiagnosticOrigin.DNS,
            domain = "example.com", decision = AdBlockDiagnosticDecision.PASSTHROUGH
        )
        assertEquals(DiagnosticEvidenceCategory.OBSERVED_BEHAVIOR,
            DiagnosticEvidenceClassifier.categoryFor(passthrough))

        val cnameOnly = AdBlockDiagnosticEvent(
            id = 7L, timestampMs = 7L, origin = AdBlockDiagnosticOrigin.DNS,
            domain = "example.com", decision = AdBlockDiagnosticDecision.ALLOWED,
            cnameObservation = CnameObservation(status = CnameObservationStatus.OBSERVED, queriedHost = "example.com")
        )
        assertEquals(DiagnosticEvidenceCategory.INFERRED_CANDIDATE,
            DiagnosticEvidenceClassifier.categoryFor(cnameOnly))

        val unavailable = AdBlockDiagnosticEvent(
            id = 8L, timestampMs = 8L, origin = AdBlockDiagnosticOrigin.DNS,
            domain = "example.com", decision = AdBlockDiagnosticDecision.ALLOWED,
            cnameObservation = CnameObservation.unavailable("example.com")
        )
        assertEquals(DiagnosticEvidenceCategory.UNKNOWN_UNAVAILABLE,
            DiagnosticEvidenceClassifier.categoryFor(unavailable))
    }
}