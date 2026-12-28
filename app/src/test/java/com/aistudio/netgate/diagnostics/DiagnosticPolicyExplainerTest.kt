package com.aistudio.netgate.diagnostics

import com.aistudio.netgate.data.model.DiagnosticEvidenceCategory
import com.aistudio.netgate.service.policy.PolicyExceptionKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DiagnosticPolicyExplainerTest {

    private fun event(outcome: DiagnosticEnforcementOutcome) = DiagnosticEvidenceEvent(
        id = 1L,
        timestampMs = 1L,
        source = DiagnosticEvidenceSource.ADBLOCK,
        category = DiagnosticEvidenceCategory.UNKNOWN_UNAVAILABLE,
        enforcementOutcome = outcome
    )

    @Test
    fun `failed enforcement uses explicit failure language`() {
        val explanation = DiagnosticPolicyExplainer.explain(event(DiagnosticEnforcementOutcome.ENFORCEMENT_FAILED))
        assertTrue(explanation.plainLanguage.contains("local enforcement operation failed"))
        assertFalse(explanation.plainLanguage.contains("successfully blocked"))
        assertFalse(explanation.enforcementConfirmed)
    }

    @Test
    fun `attempted enforcement is not confirmation`() {
        val explanation = DiagnosticPolicyExplainer.explain(event(DiagnosticEnforcementOutcome.ENFORCEMENT_ATTEMPTED))
        assertTrue(explanation.plainLanguage.contains("local write acceptance only"))
        assertFalse(explanation.enforcementConfirmed)
    }

    @Test
    fun `decision only is not confirmed enforcement`() {
        val explanation = DiagnosticPolicyExplainer.explain(event(DiagnosticEnforcementOutcome.BLOCK_DECISION_MADE))
        assertTrue(explanation.plainLanguage.contains("policy decision, not confirmed enforcement"))
        assertFalse(explanation.enforcementConfirmed)
    }

    @Test
    fun `missing evidence stays separate from failure`() {
        val unavailable = DiagnosticPolicyExplainer.explain(event(DiagnosticEnforcementOutcome.OUTCOME_UNAVAILABLE))
        assertTrue(unavailable.unavailable.contains("enforcement result"))
    }

    private val sentinelDomain = "secret-domain.example"
    private val sentinelRule = "secret-rule-id"
    private val sentinelList = "secret-list-name"
    private val sentinelApp = "com.secret.app"
    private val sentinelException = "secret-exception-value"

    private fun sensitiveEvent() = DiagnosticEvidenceEvent(
        id = 99L,
        timestampMs = 1L,
        source = DiagnosticEvidenceSource.ADBLOCK,
        category = com.aistudio.netgate.data.model.DiagnosticEvidenceCategory.UNKNOWN_UNAVAILABLE,
        domain = sentinelDomain,
        matchedRule = sentinelRule,
        ruleListIdentity = sentinelList,
        exception = sentinelException,
        appAttribution = com.aistudio.netgate.service.AppAttribution(
            uid = 1,
            type = com.aistudio.netgate.service.AppAttributionType.EXACT,
            primaryPackage = sentinelApp,
            resolved = true
        ),
        enforcementOutcome = DiagnosticEnforcementOutcome.BLOCK_DECISION_MADE
    )

    @Test
    fun `default explanation hides identifying sentinels`() {
        val ev = sensitiveEvent()
        val before = ev.copy()
        val explanation = DiagnosticPolicyExplainer.explain(ev, DiagnosticPresentationPrivacy.DEFAULT)
        listOf(sentinelDomain, sentinelRule, sentinelList, sentinelApp, sentinelException).forEach { sentinel ->
            assertFalse(explanation.plainLanguage.contains(sentinel))
        }
        assertEquals(before, ev)
    }

    @Test
    fun `detailed explanation reveals identifying sentinels`() {
        val explanation = DiagnosticPolicyExplainer.explain(sensitiveEvent(), DiagnosticPresentationPrivacy.DETAILED)
        assertTrue(explanation.plainLanguage.contains(sentinelDomain))
        assertTrue(explanation.plainLanguage.contains(sentinelRule))
        assertTrue(explanation.plainLanguage.contains(sentinelList))
        assertTrue(explanation.plainLanguage.contains(sentinelApp))
        assertTrue(explanation.plainLanguage.contains(sentinelException))
    }

    @Test
    fun `default timeline hides matched rule sentinel`() {
        val ev = sensitiveEvent()
        val timeline = DiagnosticDecisionTimelineBuilder.build(ev, DiagnosticPresentationPrivacy.DEFAULT)
        timeline.steps.forEach { step ->
            assertFalse(step.detail.contains(sentinelRule))
        }
    }

    @Test
    fun `detailed timeline reveals matched rule sentinel`() {
        val ev = sensitiveEvent()
        val timeline = DiagnosticDecisionTimelineBuilder.build(ev, DiagnosticPresentationPrivacy.DETAILED)
        assertTrue(timeline.steps.any { it.detail.contains(sentinelRule) })
    }

    private val structuredDomainOne = "structured-one.example"
    private val structuredDomainTwo = "structured-two.example"

    private fun structuredExceptions() = listOf(
        DiagnosticExceptionEvidence(PolicyExceptionKind.AD_FILTER_EXCEPTION, structuredDomainOne),
        DiagnosticExceptionEvidence(PolicyExceptionKind.ADULT_CONTENT_EXCEPTION, structuredDomainTwo)
    )

    @Test
    fun `structured only exception is count in default and hidden identifiers`() {
        val ev = DiagnosticEvidenceEvent(
            id = 100L,
            timestampMs = 1L,
            source = DiagnosticEvidenceSource.DNS,
            category = DiagnosticEvidenceCategory.UNKNOWN_UNAVAILABLE,
            exceptions = structuredExceptions()
        )
        val explanation = DiagnosticPolicyExplainer.explain(ev, DiagnosticPresentationPrivacy.DEFAULT)
        assertTrue(explanation.plainLanguage.contains("Exceptions or overrides recorded: 2"))
        assertFalse(explanation.plainLanguage.contains(structuredDomainOne))
        assertFalse(explanation.plainLanguage.contains(structuredDomainTwo))
        assertFalse(explanation.plainLanguage.contains("AD_FILTER_EXCEPTION"))
        assertTrue(explanation.structuredExceptions.isEmpty())
        assertEquals(2, explanation.exceptionCount)
    }

    @Test
    fun `structured only exception reveals kind and domain in detailed`() {
        val ev = DiagnosticEvidenceEvent(
            id = 101L,
            timestampMs = 1L,
            source = DiagnosticEvidenceSource.DNS,
            category = DiagnosticEvidenceCategory.UNKNOWN_UNAVAILABLE,
            exceptions = structuredExceptions()
        )
        val explanation = DiagnosticPolicyExplainer.explain(ev, DiagnosticPresentationPrivacy.DETAILED)
        assertTrue(explanation.plainLanguage.contains("AD_FILTER_EXCEPTION"))
        assertTrue(explanation.plainLanguage.contains(structuredDomainOne))
        assertTrue(explanation.plainLanguage.contains("ADULT_CONTENT_EXCEPTION"))
        assertTrue(explanation.plainLanguage.contains(structuredDomainTwo))
        assertEquals(structuredExceptions(), explanation.structuredExceptions)
    }

    @Test
    fun `legacy only exception keeps legacy wording in detailed`() {
        val ev = DiagnosticEvidenceEvent(
            id = 102L,
            timestampMs = 1L,
            source = DiagnosticEvidenceSource.DNS,
            category = DiagnosticEvidenceCategory.UNKNOWN_UNAVAILABLE,
            exception = sentinelException
        )
        val default = DiagnosticPolicyExplainer.explain(ev, DiagnosticPresentationPrivacy.DEFAULT)
        assertFalse(default.plainLanguage.contains(sentinelException))
        assertTrue(default.plainLanguage.contains("Exceptions or overrides recorded: 1"))
        assertTrue(default.structuredExceptions.isEmpty())
        assertTrue(default.exceptionApplied == null)
        val detailed = DiagnosticPolicyExplainer.explain(ev, DiagnosticPresentationPrivacy.DETAILED)
        assertTrue(detailed.plainLanguage.contains("Exception or override: $sentinelException"))
        assertTrue(detailed.structuredExceptions.isEmpty())
        assertEquals(sentinelException, detailed.exceptionApplied)
    }

    @Test
    fun `combined legacy and structured exceptions hide identifiers in default and show both in detailed`() {
        val ev = DiagnosticEvidenceEvent(
            id = 103L,
            timestampMs = 1L,
            source = DiagnosticEvidenceSource.DNS,
            category = DiagnosticEvidenceCategory.UNKNOWN_UNAVAILABLE,
            exception = sentinelException,
            exceptions = listOf(
                DiagnosticExceptionEvidence(PolicyExceptionKind.CUSTOM_ALLOW_RULE, structuredDomainOne)
            )
        )
        val default = DiagnosticPolicyExplainer.explain(ev, DiagnosticPresentationPrivacy.DEFAULT)
        assertTrue(default.plainLanguage.contains("Exceptions or overrides recorded: 2"))
        assertFalse(default.plainLanguage.contains(sentinelException))
        assertFalse(default.plainLanguage.contains(structuredDomainOne))
        assertFalse(default.plainLanguage.contains("CUSTOM_ALLOW_RULE"))
        assertTrue(default.structuredExceptions.isEmpty())
        assertTrue(default.exceptionApplied == null)
        val detailed = DiagnosticPolicyExplainer.explain(ev, DiagnosticPresentationPrivacy.DETAILED)
        assertTrue(detailed.plainLanguage.contains(sentinelException))
        assertTrue(detailed.plainLanguage.contains("CUSTOM_ALLOW_RULE"))
        assertTrue(detailed.plainLanguage.contains(structuredDomainOne))
        assertEquals(1, detailed.structuredExceptions.size)
        assertEquals(sentinelException, detailed.exceptionApplied)
    }

    @Test
    fun `timeline recognizes structured exception presence without exposing identifiers in default`() {
        val ev = DiagnosticEvidenceEvent(
            id = 104L,
            timestampMs = 1L,
            source = DiagnosticEvidenceSource.DNS,
            category = DiagnosticEvidenceCategory.UNKNOWN_UNAVAILABLE,
            exceptions = structuredExceptions()
        )
        val timeline = DiagnosticDecisionTimelineBuilder.build(ev, DiagnosticPresentationPrivacy.DEFAULT)
        assertTrue(timeline.steps.any { it.stage == DiagnosticTimelineStage.POLICY_EVALUATION })
        timeline.steps.forEach { step ->
            assertFalse(step.detail.contains(structuredDomainOne))
            assertFalse(step.detail.contains(structuredDomainTwo))
            assertFalse(step.detail.contains("AD_FILTER_EXCEPTION"))
        }
    }
}
