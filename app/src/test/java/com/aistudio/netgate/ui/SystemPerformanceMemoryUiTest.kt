package com.aistudio.netgate.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import com.aistudio.netgate.system.DeviceInfo
import com.aistudio.netgate.system.SystemPerformanceState
import com.aistudio.netgate.ui.FirewallUiState
import com.aistudio.netgate.ui.components.AllVitalsTabContent
import com.aistudio.netgate.ui.components.AppAndRamTabContent
import com.aistudio.netgate.ui.theme.NetGateTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class SystemPerformanceMemoryUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun unavailableState() = SystemPerformanceState(
        deviceInfo = DeviceInfo(
            manufacturer = "m",
            model = "m",
            androidVersion = "1",
            apiLevel = 1,
            kernelVersion = null,
            appVersion = "1",
            appVersionCode = 1L,
            uptimeMs = 0L,
            totalRamBytes = 0L,
            availableRamBytes = 0L,
            processMemoryBytes = 100L,
            javaHeapUsedBytes = 10L,
            nativeHeapUsedBytes = 20L,
            processCpuTimeMs = 0L,
            appUptimeMs = 0L,
            memoryInfoAvailable = false
        )
    )

    private fun availableState() = SystemPerformanceState(
        deviceInfo = DeviceInfo(
            manufacturer = "m",
            model = "m",
            androidVersion = "1",
            apiLevel = 1,
            kernelVersion = null,
            appVersion = "1",
            appVersionCode = 1L,
            uptimeMs = 0L,
            totalRamBytes = 1000L,
            availableRamBytes = 400L,
            processMemoryBytes = 100L,
            javaHeapUsedBytes = 10L,
            nativeHeapUsedBytes = 20L,
            processCpuTimeMs = 0L,
            appUptimeMs = 0L,
            memoryInfoAvailable = true
        )
    )

    @Test
    fun `app and ram tab shows Unavailable when memory info unavailable`() {
        composeRule.setContent {
            NetGateTheme {
                AppAndRamTabContent(
                    perfState = unavailableState(),
                    onClearHistory = {},
                    onOpenSelfTest = {}
                )
            }
        }
        org.junit.Assert.assertTrue(composeRule.onAllNodesWithText("System RAM").fetchSemanticsNodes().isNotEmpty())
        org.junit.Assert.assertTrue(composeRule.onAllNodesWithText("Unavailable").fetchSemanticsNodes().isNotEmpty())
    }

    @Test
    fun `all vitals tab shows Unavailable when memory info unavailable`() {
        composeRule.setContent {
            NetGateTheme {
                AllVitalsTabContent(
                    perfState = unavailableState(),
                    uiState = FirewallUiState(),
                    onSelectTab = {},
                    onOpenSelfTest = {}
                )
            }
        }
        composeRule.onNodeWithText("System RAM: Unavailable").assertExists()
    }

    @Test
    fun `available state does not show Unavailable for total ram`() {
        composeRule.setContent {
            NetGateTheme {
                AppAndRamTabContent(
                    perfState = availableState(),
                    onClearHistory = {},
                    onOpenSelfTest = {}
                )
            }
        }
        composeRule.onNodeWithText("1000 B total · 400 B free").assertExists()
    }
}
