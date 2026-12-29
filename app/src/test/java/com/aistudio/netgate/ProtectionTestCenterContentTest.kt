package com.aistudio.netgate

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollToNode
import com.aistudio.netgate.data.model.NetGateThemeStyle
import com.aistudio.netgate.data.model.ThemeMode
import com.aistudio.netgate.testcenter.runtime.ProtectionTestExecutor
import com.aistudio.netgate.ui.FamilyProtectionUiState
import com.aistudio.netgate.ui.ProtectionReadiness
import com.aistudio.netgate.ui.ProtectionTestCapability
import com.aistudio.netgate.ui.ProtectionTestCenterContent
import com.aistudio.netgate.ui.ProtectionTestCenterUiState
import com.aistudio.netgate.ui.ProtectionTestResult
import com.aistudio.netgate.ui.ProtectionTestRunState
import com.aistudio.netgate.ui.ProtectionTestScenario
import com.aistudio.netgate.ui.WebsiteBlockerUiState
import com.aistudio.netgate.ui.buildProtectionTestCenterState
import com.aistudio.netgate.ui.theme.NetGateTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ProtectionTestCenterContentTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun setContent(state: ProtectionTestCenterUiState) {
        composeRule.setContent {
            NetGateTheme(themeMode = ThemeMode.DARK, themeStyle = NetGateThemeStyle.NETGATE_DEFAULT) {
                ProtectionTestCenterContent(
                    state = state,
                    onRunScenario = {},
                    onBack = {}
                )
            }
        }
    }

    @Test
    fun `empty catalog shows empty states and readiness`() {
        setContent(
            ProtectionTestCenterUiState(
                readiness = ProtectionReadiness(
                    vpnRunning = false,
                    adBlockConfigured = true,
                    adBlockActive = false,
                    filterListsAvailable = 3,
                    filterListsEnabled = 2
                ),
                scenarios = emptyList()
            )
        )

        composeRule.onNodeWithTag("protection_test_center").performScrollToNode(hasText("No tests are available yet."))
        composeRule.onNodeWithText("No tests are available yet.").assertExists()
        composeRule.onNodeWithTag("protection_test_center").performScrollToNode(hasText("No test catalog is available."))
        composeRule.onNodeWithText("No test catalog is available.").assertExists()
        composeRule.onNodeWithText("2 of 3 enabled").assertExists()
    }

    @Test
    fun `available and unavailable tests render correctly`() {
        setContent(
            ProtectionTestCenterUiState(
                scenarios = listOf(
                    ProtectionTestScenario(
                        id = "runnable",
                        category = "Custom rules",
                        title = "Runnable check",
                        description = "A safe in-app check.",
                        capability = ProtectionTestCapability.RUNNABLE_IN_APP,
                        expectedOutcome = "Passes.",
                        limitation = "None.",
                        executable = true
                    ),
                    ProtectionTestScenario(
                        id = "unavailable",
                        category = "SNI protection",
                        title = "Harness-only check",
                        description = "Needs the test harness.",
                        capability = ProtectionTestCapability.TEST_HARNESS_ONLY,
                        expectedOutcome = "Decision matches.",
                        limitation = "No runner.",
                        executable = false
                    )
                )
            )
        )

        composeRule.onNodeWithTag("protection_test_center").performScrollToNode(hasText("Runnable check"))
        composeRule.onNodeWithTag("run_test_runnable").assertIsEnabled()
        composeRule.onNodeWithTag("protection_test_center").performScrollToNode(hasText("Harness-only check"))
        composeRule.onNodeWithTag("run_test_unavailable").assertIsNotEnabled()
        composeRule.onNodeWithText("Not executable in app").assertExists()
    }

    @Test
    fun `running state shows progress`() {
        setContent(
            ProtectionTestCenterUiState(
                scenarios = listOf(
                    ProtectionTestScenario(
                        id = "running",
                        category = "DNS protection",
                        title = "Running check",
                        description = "In progress.",
                        capability = ProtectionTestCapability.RUNNABLE_IN_APP,
                        expectedOutcome = "Passes.",
                        limitation = "None.",
                        executable = true,
                        result = ProtectionTestResult.RUNNING
                    )
                ),
                isRunning = true,
                runningScenarioId = "running",
                progressLabel = "Running DNS check..."
            )
        )

        composeRule.onNodeWithTag("protection_test_center").performScrollToNode(hasText("Running DNS check..."))
        composeRule.onNodeWithText("Running DNS check...").assertExists()
    }

    @Test
    fun `result classifications render without treating inconclusive as passed`() {
        setContent(
            ProtectionTestCenterUiState(
                scenarios = listOf(
                    ProtectionTestScenario(
                        id = "passed",
                        category = "Tests",
                        title = "Passed case",
                        description = "Passed.",
                        capability = ProtectionTestCapability.RUNNABLE_IN_APP,
                        expectedOutcome = "Pass.",
                        limitation = "None.",
                        result = ProtectionTestResult.PASSED
                    ),
                    ProtectionTestScenario(
                        id = "failed",
                        category = "Tests",
                        title = "Failed case",
                        description = "Failed.",
                        capability = ProtectionTestCapability.RUNNABLE_IN_APP,
                        expectedOutcome = "Pass.",
                        limitation = "None.",
                        result = ProtectionTestResult.FAILED
                    ),
                    ProtectionTestScenario(
                        id = "inconclusive",
                        category = "Tests",
                        title = "Inconclusive case",
                        description = "Inconclusive.",
                        capability = ProtectionTestCapability.REQUIRES_LIVE_TRAFFIC,
                        expectedOutcome = "Pass.",
                        limitation = "None.",
                        result = ProtectionTestResult.INCONCLUSIVE
                    ),
                    ProtectionTestScenario(
                        id = "unsupported",
                        category = "Tests",
                        title = "Unsupported case",
                        description = "Unsupported.",
                        capability = ProtectionTestCapability.UNSUPPORTED,
                        expectedOutcome = "Pass.",
                        limitation = "None.",
                        result = ProtectionTestResult.UNSUPPORTED
                    )
                )
            )
        )

        composeRule.onNodeWithTag("protection_test_center").performScrollToNode(hasText("Unsupported case"))
        composeRule.onAllNodesWithText("Passed")[0].assertExists()
        composeRule.onAllNodesWithText("Failed")[0].assertExists()
        composeRule.onAllNodesWithText("Inconclusive")[0].assertExists()
        composeRule.onAllNodesWithText("Unsupported")[0].assertExists()
        composeRule.onNodeWithTag("protection_test_center").performScrollToNode(hasText("Unsupported and inconclusive results never count as passed", substring = true))
        composeRule.onNodeWithText("Unsupported and inconclusive results never count as passed", substring = true).assertExists()
    }

    private fun buildState(
        runStates: Map<String, ProtectionTestRunState> = emptyMap(),
        isRunning: Boolean = false,
        runningScenarioId: String? = null,
        progressLabel: String? = null
    ) = buildProtectionTestCenterState(
        state = WebsiteBlockerUiState(),
        isFirewallActive = false,
        vpnRuntimeState = null,
        familyProtectionState = FamilyProtectionUiState(),
        customAdRules = emptyList(),
        runStates = runStates,
        isRunning = isRunning,
        runningScenarioId = runningScenarioId,
        progressLabel = progressLabel
    )

    @Test
    fun `executable checks enable run and other capabilities stay disabled`() {
        setContent(buildState())

        for (id in ProtectionTestExecutor.executableIds) {
            composeRule.onNodeWithTag("protection_test_center")
                .performScrollToNode(hasTestTag("run_test_$id"))
            composeRule.onNodeWithTag("run_test_$id").assertIsEnabled()
        }
        for (id in listOf("per_app_attribution")) {
            composeRule.onNodeWithTag("protection_test_center")
                .performScrollToNode(hasTestTag("run_test_$id"))
            composeRule.onNodeWithTag("run_test_$id").assertIsNotEnabled()
        }
        composeRule.onNodeWithText("Not executable in app").assertExists()
    }

    @Test
    fun `completed synthetic run shows result evidence and synthetic limitation`() {
        val id = ProtectionTestExecutor.DOMAIN_BLOCK_MATCH
        val runState = ProtectionTestExecutor.execute(id)
        setContent(buildState(runStates = mapOf(id to runState)))

        composeRule.onNodeWithTag("protection_test_center")
            .performScrollToNode(hasTestTag("test_scenario_$id"))
        composeRule.onAllNodesWithText("Passed")[0].assertExists()
        composeRule.onNodeWithText("Evidence: Synthetic decision").assertExists()
        composeRule.onNodeWithText("Synthetic inputs only. This is not a live protection test.").assertExists()
        composeRule.onNodeWithText("Observed policy decision: BLOCKED", substring = true).assertExists()
        composeRule.onNodeWithText("Network traffic prevention", substring = true).assertExists()
        composeRule.onNodeWithText("Synthetic policy check with fixed reserved inputs", substring = true).assertExists()
        composeRule.onNodeWithTag("run_test_$id").assertIsEnabled()
    }

    @Test
    fun `running state shows progress and disables duplicate runs`() {
        val id = ProtectionTestExecutor.DOMAIN_BLOCK_MATCH
        setContent(
            buildState(
                isRunning = true,
                runningScenarioId = id,
                progressLabel = "Running synthetic policy check..."
            )
        )

        composeRule.onNodeWithTag("protection_test_center")
            .performScrollToNode(hasText("Running synthetic policy check..."))
        composeRule.onNodeWithText("Running synthetic policy check...").assertExists()
        composeRule.onNodeWithTag("protection_test_center")
            .performScrollToNode(hasTestTag("run_test_$id"))
        composeRule.onAllNodesWithText("Running")[0].assertExists()
        composeRule.onNodeWithTag("run_test_$id").assertIsNotEnabled()
        composeRule.onNodeWithTag("protection_test_center")
            .performScrollToNode(hasTestTag("run_test_${ProtectionTestExecutor.GLOBAL_CUSTOM_RULE}"))
        composeRule.onNodeWithTag("run_test_${ProtectionTestExecutor.GLOBAL_CUSTOM_RULE}").assertIsNotEnabled()
    }

    @Test
    fun `family readiness result shows configuration evidence and no prevention claim`() {
        val id = ProtectionTestExecutor.FAMILY_READINESS
        val runState = ProtectionTestExecutor.execute(
            id,
            com.aistudio.netgate.ui.FamilyProtectionUiState(
                activeProfileId = com.aistudio.netgate.data.model.SmartProtectionProfile.FAMILY_SAFE.name,
                resolvedPolicy = com.aistudio.netgate.data.model.FamilyPolicyResolver
                    .resolveForProfile(com.aistudio.netgate.data.model.SmartProtectionProfile.FAMILY_SAFE.name)
                    .getOrThrow(),
                isLoading = false
            )
        )
        setContent(buildState(runStates = mapOf(id to runState)))

        composeRule.onNodeWithTag("protection_test_center")
            .performScrollToNode(hasTestTag("test_scenario_$id"))
        composeRule.onAllNodesWithText("Passed")[0].assertExists()
        composeRule.onNodeWithText("Evidence: Configuration readiness").assertExists()
        composeRule.onNodeWithText("Current configuration only. This does not prove live service enforcement or network prevention.").assertExists()
        composeRule.onNodeWithText("Observed current family protection configuration", substring = true).assertExists()
        composeRule.onAllNodesWithText("profile=FAMILY_SAFE", substring = true)[0].assertExists()
        composeRule.onNodeWithTag("run_test_$id").assertIsEnabled()
    }

    @Test
    fun `repeated runs replace the previous result safely`() {
        val id = ProtectionTestExecutor.DOMAIN_BLOCK_MATCH
        val holder = mutableStateOf(
            buildState(
                runStates = mapOf(
                    id to ProtectionTestRunState(
                        result = ProtectionTestResult.FAILED,
                        reason = "First run failed."
                    )
                )
            )
        )
        composeRule.setContent {
            NetGateTheme(themeMode = ThemeMode.DARK, themeStyle = NetGateThemeStyle.NETGATE_DEFAULT) {
                ProtectionTestCenterContent(
                    state = holder.value,
                    onRunScenario = {},
                    onBack = {}
                )
            }
        }

        composeRule.onNodeWithTag("protection_test_center")
            .performScrollToNode(hasText("First run failed.", substring = true))
        composeRule.onNodeWithText("First run failed.", substring = true).assertExists()

        holder.value = buildState(runStates = mapOf(id to ProtectionTestExecutor.execute(id)))
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("protection_test_center")
            .performScrollToNode(hasTestTag("test_scenario_$id"))
        composeRule.onAllNodesWithText("First run failed.", substring = true).assertCountEquals(0)
        composeRule.onNodeWithText("Evidence: Synthetic decision").assertExists()
    }

    @Test
    fun `failure result is terminal and run stays available`() {
        val id = ProtectionTestExecutor.ALLOW_BLOCK_PRECEDENCE
        setContent(
            buildState(
                runStates = mapOf(
                    id to ProtectionTestRunState(
                        result = ProtectionTestResult.ERROR,
                        reason = "Test run failed: IllegalStateException."
                    )
                )
            )
        )

        composeRule.onAllNodesWithTag("test_center_progress").assertCountEquals(0)
        composeRule.onNodeWithTag("protection_test_center")
            .performScrollToNode(hasTestTag("test_scenario_$id"))
        composeRule.onAllNodesWithText("Error")[0].assertExists()
        composeRule.onNodeWithText("Test run failed: IllegalStateException.", substring = true).assertExists()
        composeRule.onNodeWithTag("run_test_$id").assertIsEnabled()
    }
}
