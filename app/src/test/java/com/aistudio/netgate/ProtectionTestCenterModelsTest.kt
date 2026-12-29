package com.aistudio.netgate

import com.aistudio.netgate.data.model.EnforcementOutcome
import com.aistudio.netgate.ui.ProtectionTestCapability
import com.aistudio.netgate.ui.ProtectionTestEvidence
import com.aistudio.netgate.ui.ProtectionTestEvidenceType
import com.aistudio.netgate.ui.ProtectionTestResult
import com.aistudio.netgate.ui.ProtectionTestScenario
import com.aistudio.netgate.ui.protectionTestEvidenceLabel
import com.aistudio.netgate.ui.protectionTestEvidenceNote
import com.aistudio.netgate.ui.protectionTestResultLabel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ProtectionTestCenterModelsTest {

    @Test
    fun `every result classification has a distinct display label`() {
        val labels = ProtectionTestResult.entries.map(::protectionTestResultLabel)
        assertEquals(ProtectionTestResult.entries.size, labels.toSet().size)
        assertEquals("Not run", protectionTestResultLabel(ProtectionTestResult.NOT_RUN))
        assertEquals("Running", protectionTestResultLabel(ProtectionTestResult.RUNNING))
        assertEquals("Passed", protectionTestResultLabel(ProtectionTestResult.PASSED))
        assertEquals("Failed", protectionTestResultLabel(ProtectionTestResult.FAILED))
        assertEquals("Inconclusive", protectionTestResultLabel(ProtectionTestResult.INCONCLUSIVE))
        assertEquals("Unsupported", protectionTestResultLabel(ProtectionTestResult.UNSUPPORTED))
        assertEquals("Blocked by precondition", protectionTestResultLabel(ProtectionTestResult.BLOCKED_BY_PRECONDITION))
        assertEquals("Cancelled", protectionTestResultLabel(ProtectionTestResult.CANCELLED))
        assertEquals("Error", protectionTestResultLabel(ProtectionTestResult.ERROR))
        assertTrue(labels.all { it.isNotBlank() })
    }

    @Test
    fun `every evidence type has a distinct display label`() {
        val labels = ProtectionTestEvidenceType.entries.map(::protectionTestEvidenceLabel)
        assertEquals(ProtectionTestEvidenceType.entries.size, labels.toSet().size)
        assertEquals("Synthetic decision", protectionTestEvidenceLabel(ProtectionTestEvidenceType.SYNTHETIC_DECISION))
        assertEquals("Synthetic parser", protectionTestEvidenceLabel(ProtectionTestEvidenceType.SYNTHETIC_PARSER))
        assertEquals("Configuration readiness", protectionTestEvidenceLabel(ProtectionTestEvidenceType.CONFIGURATION_READINESS))
        assertEquals("Local write accepted", protectionTestEvidenceLabel(ProtectionTestEvidenceType.LOCAL_WRITE_ACCEPTED))
        assertEquals("Local write failed", protectionTestEvidenceLabel(ProtectionTestEvidenceType.LOCAL_WRITE_FAILED))
        assertEquals("Live observation", protectionTestEvidenceLabel(ProtectionTestEvidenceType.LIVE_OBSERVATION))
        assertEquals("Independent confirmation", protectionTestEvidenceLabel(ProtectionTestEvidenceType.INDEPENDENT_CONFIRMATION))
        assertEquals("Not applicable", protectionTestEvidenceLabel(ProtectionTestEvidenceType.NOT_APPLICABLE))
        assertTrue(labels.all { it.isNotBlank() })
    }

    @Test
    fun `synthetic evidence is never presented as live protection`() {
        for (type in listOf(ProtectionTestEvidenceType.SYNTHETIC_DECISION, ProtectionTestEvidenceType.SYNTHETIC_PARSER)) {
            val evidence = ProtectionTestEvidence(type = type)
            assertTrue(evidence.isSynthetic)
            assertFalse(evidence.establishesConfirmedPrevention)
            val label = protectionTestEvidenceLabel(type)
            assertTrue(label.startsWith("Synthetic"))
            assertFalse(label.contains("Live", ignoreCase = true))
            val note = protectionTestEvidenceNote(evidence)
            assertTrue(note.contains("not a live protection test"))
            assertFalse(note.contains("confirmed prevention"))
        }
    }

    @Test
    fun `blocked decision with decision only is not confirmed prevention`() {
        val evidence = ProtectionTestEvidence(
            type = ProtectionTestEvidenceType.SYNTHETIC_DECISION,
            enforcementOutcome = EnforcementOutcome.DECISION_ONLY,
            tested = "Reserved synthetic test domain against the policy engine.",
            collected = "Policy returned BLOCKED.",
            canEstablish = "The policy decision matched the expectation.",
            cannotEstablish = "Remote prevention."
        )
        assertEquals(EnforcementOutcome.DECISION_ONLY, evidence.enforcementOutcome)
        assertFalse(evidence.establishesConfirmedPrevention)
        assertTrue(protectionTestEvidenceNote(evidence).contains("not a live protection test"))
    }

    @Test
    fun `write accepted never means confirmed prevention`() {
        val evidence = ProtectionTestEvidence(
            type = ProtectionTestEvidenceType.LOCAL_WRITE_ACCEPTED,
            enforcementOutcome = EnforcementOutcome.WRITE_ACCEPTED,
            collected = "Local packet write was accepted.",
            cannotEstablish = "Remote delivery prevention."
        )
        assertEquals(EnforcementOutcome.WRITE_ACCEPTED, evidence.enforcementOutcome)
        assertFalse(evidence.establishesConfirmedPrevention)
        assertTrue(protectionTestEvidenceNote(evidence).contains("does not prove remote prevention"))
    }

    @Test
    fun `write failed is represented accurately`() {
        val evidence = ProtectionTestEvidence(
            type = ProtectionTestEvidenceType.LOCAL_WRITE_FAILED,
            enforcementOutcome = EnforcementOutcome.WRITE_FAILED,
            collected = "Local packet write failed.",
            cannotEstablish = "Remote prevention."
        )
        assertEquals(EnforcementOutcome.WRITE_FAILED, evidence.enforcementOutcome)
        assertEquals("Local write failed", protectionTestEvidenceLabel(evidence.type))
        assertFalse(evidence.establishesConfirmedPrevention)
        assertTrue(protectionTestEvidenceNote(evidence).contains("local write failed"))
    }

    @Test
    fun `independent confirmation requires validated supporting evidence`() {
        val unvalidated = ProtectionTestEvidence(
            type = ProtectionTestEvidenceType.INDEPENDENT_CONFIRMATION,
            collected = "An observation was recorded."
        )
        assertFalse(unvalidated.establishesConfirmedPrevention)
        assertTrue(protectionTestEvidenceNote(unvalidated).contains("not validated"))

        val missingEvidence = ProtectionTestEvidence(
            type = ProtectionTestEvidenceType.INDEPENDENT_CONFIRMATION,
            independentConfirmationValidated = true
        )
        assertFalse(missingEvidence.establishesConfirmedPrevention)

        val validated = ProtectionTestEvidence(
            type = ProtectionTestEvidenceType.INDEPENDENT_CONFIRMATION,
            collected = "Independent receipt validated.",
            canEstablish = "Confirmed prevention.",
            independentConfirmationValidated = true
        )
        assertTrue(validated.establishesConfirmedPrevention)
        assertEquals("Independently confirmed prevention.", protectionTestEvidenceNote(validated))

        val wrongType = ProtectionTestEvidence(
            type = ProtectionTestEvidenceType.LIVE_OBSERVATION,
            collected = "Live observation.",
            independentConfirmationValidated = true
        )
        assertFalse(wrongType.establishesConfirmedPrevention)
    }

    @Test
    fun `unsupported and precondition blocked states remain distinct`() {
        assertNotEquals(ProtectionTestResult.UNSUPPORTED, ProtectionTestResult.BLOCKED_BY_PRECONDITION)
        assertNotEquals(
            protectionTestResultLabel(ProtectionTestResult.UNSUPPORTED),
            protectionTestResultLabel(ProtectionTestResult.BLOCKED_BY_PRECONDITION)
        )
        val unsupported = ProtectionTestScenario(
            id = "unsupported",
            category = "Threat detection",
            title = "Malware detection",
            description = "No detector exists.",
            capability = ProtectionTestCapability.UNSUPPORTED,
            expectedOutcome = "Not supported.",
            limitation = "No production detector.",
            result = ProtectionTestResult.UNSUPPORTED,
            evidence = ProtectionTestEvidence(type = ProtectionTestEvidenceType.NOT_APPLICABLE)
        )
        val blocked = ProtectionTestScenario(
            id = "blocked",
            category = "Live checks",
            title = "Live traffic check",
            description = "Needs active VPN.",
            capability = ProtectionTestCapability.REQUIRES_VPN_PERMISSION,
            expectedOutcome = "Runs only with VPN active.",
            limitation = "VPN is inactive.",
            result = ProtectionTestResult.BLOCKED_BY_PRECONDITION
        )
        assertEquals("Unsupported", protectionTestResultLabel(unsupported.result))
        assertEquals("Blocked by precondition", protectionTestResultLabel(blocked.result))
        assertEquals(ProtectionTestEvidenceType.NOT_APPLICABLE, unsupported.evidence.type)
        assertFalse(blocked.evidence.hasDetails)
    }

    private fun buildState(
        runStates: Map<String, com.aistudio.netgate.ui.ProtectionTestRunState> = emptyMap(),
        isRunning: Boolean = false,
        runningScenarioId: String? = null,
        progressLabel: String? = null
    ) = com.aistudio.netgate.ui.buildProtectionTestCenterState(
        state = com.aistudio.netgate.ui.WebsiteBlockerUiState(),
        isFirewallActive = false,
        vpnRuntimeState = null,
        familyProtectionState = com.aistudio.netgate.ui.FamilyProtectionUiState(),
        customAdRules = emptyList(),
        runStates = runStates,
        isRunning = isRunning,
        runningScenarioId = runningScenarioId,
        progressLabel = progressLabel
    )

    @Test
    fun `catalog exposes executable synthetic checks and keeps unsupported checks disabled`() {
        val state = buildState()
        assertEquals(19, state.scenarios.size)
        val executable = state.scenarios.filter { it.executable }
        assertEquals(18, executable.size)
        assertEquals(
            com.aistudio.netgate.testcenter.runtime.ProtectionTestExecutor.executableIds,
            executable.map { it.id }.toSet()
        )
        assertTrue(executable.all { it.capability == ProtectionTestCapability.RUNNABLE_IN_APP })
        assertTrue(executable.all {
            it.limitation.contains("Synthetic") ||
                it.id == com.aistudio.netgate.testcenter.runtime.ProtectionTestExecutor.FAMILY_READINESS
        })
        val readiness = executable.first {
            it.id == com.aistudio.netgate.testcenter.runtime.ProtectionTestExecutor.FAMILY_READINESS
        }
        assertTrue(readiness.limitation.contains("current configuration"))
        val disabled = state.scenarios.filterNot { it.executable }
        assertEquals(1, disabled.size)
        assertEquals(setOf("per_app_attribution"), disabled.map { it.id }.toSet())
        assertEquals(ProtectionTestCapability.REQUIRES_LIVE_TRAFFIC, disabled.single().capability)
        assertTrue(state.scenarios.none { it.result != ProtectionTestResult.NOT_RUN })
        assertTrue(state.results.isEmpty())
        assertTrue(state.hasRunnableScenarios)
        assertTrue(state.scenarios.all { it.evidence.type == ProtectionTestEvidenceType.NOT_APPLICABLE })
    }

    @Test
    fun `run states apply to matching scenarios and running replaces stale results`() {
        val id = com.aistudio.netgate.testcenter.runtime.ProtectionTestExecutor.DOMAIN_BLOCK_MATCH
        val failed = com.aistudio.netgate.ui.ProtectionTestRunState(
            result = ProtectionTestResult.FAILED,
            reason = "First run failed."
        )
        val withFailure = buildState(runStates = mapOf(id to failed))
        val failedScenario = withFailure.scenarios.first { it.id == id }
        assertEquals(ProtectionTestResult.FAILED, failedScenario.result)
        assertEquals("First run failed.", failedScenario.reason)

        val passed = com.aistudio.netgate.testcenter.runtime.ProtectionTestExecutor.execute(id)
        val withPass = buildState(runStates = mapOf(id to passed))
        val passedScenario = withPass.scenarios.first { it.id == id }
        assertEquals(ProtectionTestResult.PASSED, passedScenario.result)
        assertEquals(passed.actualObservation, passedScenario.actualObservation)
        assertEquals(passed.evidence, passedScenario.evidence)

        val running = buildState(
            runStates = mapOf(id to passed),
            isRunning = true,
            runningScenarioId = id,
            progressLabel = "Running synthetic policy check..."
        )
        assertEquals(ProtectionTestResult.RUNNING, running.scenarios.first { it.id == id }.result)
        assertTrue(running.isRunning)
        assertEquals(id, running.runningScenarioId)
        assertEquals(ProtectionTestResult.NOT_RUN, running.scenarios.first { it.id != id }.result)
    }

    @Test
    fun `error state is terminal and does not stay running`() {
        val id = com.aistudio.netgate.testcenter.runtime.ProtectionTestExecutor.ALLOW_BLOCK_PRECEDENCE
        val state = buildState(
            runStates = mapOf(
                id to com.aistudio.netgate.ui.ProtectionTestRunState(
                    result = ProtectionTestResult.ERROR,
                    reason = "Test run failed: IllegalStateException."
                )
            )
        )
        val scenario = state.scenarios.first { it.id == id }
        assertEquals(ProtectionTestResult.ERROR, scenario.result)
        assertFalse(state.isRunning)
        assertTrue(scenario.executable)
    }
}
