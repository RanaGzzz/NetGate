package com.aistudio.netgate.diagnostics

import com.aistudio.netgate.data.model.DiagnosticEvidenceCategory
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
}
