package com.aistudio.netgate.diagnostics

import com.aistudio.netgate.data.model.DiagnosticEvidenceCategory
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
}
