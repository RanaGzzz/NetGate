package com.aistudio.netgate.diagnostics

import com.aistudio.netgate.data.model.EnforcementOutcome
import org.junit.Assert.assertEquals
import org.junit.Test

class DiagnosticEnforcementMapperTest {

    @Test
    fun `non-blocked decision always maps to RULE_MATCHED`() {
        EnforcementOutcome.values().forEach { outcome ->
            assertEquals(
                DiagnosticEnforcementOutcome.RULE_MATCHED,
                DiagnosticEnforcementMapper.map(outcome, blocked = false)
            )
        }
    }

    @Test
    fun `blocked DECISION_ONLY maps to BLOCK_DECISION_MADE`() {
        assertEquals(
            DiagnosticEnforcementOutcome.BLOCK_DECISION_MADE,
            DiagnosticEnforcementMapper.map(EnforcementOutcome.DECISION_ONLY, blocked = true)
        )
    }

    @Test
    fun `blocked WRITE_ACCEPTED maps to ENFORCEMENT_ATTEMPTED`() {
        assertEquals(
            DiagnosticEnforcementOutcome.ENFORCEMENT_ATTEMPTED,
            DiagnosticEnforcementMapper.map(EnforcementOutcome.WRITE_ACCEPTED, blocked = true)
        )
    }

    @Test
    fun `blocked WRITE_FAILED maps to OUTCOME_UNAVAILABLE`() {
        assertEquals(
            DiagnosticEnforcementOutcome.OUTCOME_UNAVAILABLE,
            DiagnosticEnforcementMapper.map(EnforcementOutcome.WRITE_FAILED, blocked = true)
        )
    }

    @Test
    fun `blocked NOT_APPLICABLE maps to RULE_MATCHED`() {
        assertEquals(
            DiagnosticEnforcementOutcome.RULE_MATCHED,
            DiagnosticEnforcementMapper.map(EnforcementOutcome.NOT_APPLICABLE, blocked = true)
        )
    }
}
