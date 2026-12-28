package com.aistudio.netgate

import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollToNode
import com.aistudio.netgate.data.model.NetGateThemeStyle
import com.aistudio.netgate.data.model.ThemeMode
import com.aistudio.netgate.ui.ProtectionReadiness
import com.aistudio.netgate.ui.ProtectionTestCapability
import com.aistudio.netgate.ui.ProtectionTestCenterContent
import com.aistudio.netgate.ui.ProtectionTestCenterUiState
import com.aistudio.netgate.ui.ProtectionTestResult
import com.aistudio.netgate.ui.ProtectionTestScenario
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
}
